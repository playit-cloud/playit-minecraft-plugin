package gg.playit.services;

import gg.playit.api.ApiClient;
import gg.playit.api.model.ApiFail;
import gg.playit.api.model.ApiResultNoFail;
import gg.playit.api.model.ApiSuccess;
import gg.playit.api.model.ApiSuccessNoFail;
import gg.playit.api.model.enums.PlayitNetwork;
import gg.playit.api.model.enums.TunnelCreateErrorV1;
import gg.playit.api.model.request.AccountTunnelOriginCreate;
import gg.playit.api.model.request.AgentOrigin;
import gg.playit.api.model.request.CreateTunnelEndpoint;
import gg.playit.api.model.request.ReqTunnelsCreateV1;
import gg.playit.api.model.request.TunnelProtocol;
import gg.playit.api.model.request.UseAllocRegion;
import gg.playit.api.model.response.AccountTunnelOrigin;
import gg.playit.api.model.response.AccountTunnelV1;
import gg.playit.api.model.response.AccountTunnelsV1;
import gg.playit.api.model.response.AgentPendingTunnelV1;
import gg.playit.api.model.response.AgentRunDataV1;
import gg.playit.api.model.response.AgentTunnelConfig;
import gg.playit.api.model.response.AgentTunnelV1;
import gg.playit.api.model.response.ConnectAddress;
import gg.playit.api.model.response.ObjectId;
import gg.playit.https.CertificateManager;
import gg.playit.minecraft.PlayitBukkit;
import gg.playit.services.TunnelAssigner.Tunnel;
import gg.playit.tunnel.TunnelRoute;
import gg.playit.tunnel.UdpEndpoint;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Creates tunnels for the other plugins on this server, except HTTPS and voting tunnels, and keeps track of where each tunnel's traffic goes.
 * The local address of a tunnel always comes from the detected plugin.
 */
public class ServiceTunnels implements Runnable {
    private static final Logger log = Logger.getLogger(ServiceTunnels.class.getName());

    private static final long REFRESH_MS = 60_000;
    private static final long REFRESH_PENDING_MS = 15_000;
    private static final long ON_DEMAND_REFRESH_MS = 10_000;
    private static final long CREATE_RETRY_MS = 60_000;
    private static final long CREATE_REFUSED_RETRY_MS = 30 * 60_000;
    private static final Pattern DOMAIN = Pattern.compile("[a-z0-9-]+(\\.[a-z0-9-]+)+");
    private static final String MINECRAFT_JAVA = "minecraft-java";

    /* Geyser reads these settings only when the server starts, so this outlives a connection restart */
    private static volatile boolean geyserNeedsRestart;

    private final PlayitBukkit plugin;
    private final ApiClient api;
    private final String agentId;
    private final ServiceDetector detector;
    private final CertificateManager certificates;
    private final File savedIdsFile;

    private final Map<Service, String> savedIds = new EnumMap<>(Service.class);
    private final Map<Service, Long> nextCreate = new ConcurrentHashMap<>();
    private final Map<Service, String> lastLogged = new EnumMap<>(Service.class);

    private volatile Map<Long, TunnelRoute> routes = Map.of();
    private volatile Map<Service, Status> statuses = Map.of();
    private volatile boolean closed;

    private final Object wakeLock = new Object();
    private boolean refreshRequested;
    private long lastRefresh;

    public record Status(String message, String address) {
    }

    public ServiceTunnels(PlayitBukkit plugin, String secretKey, String agentId, CertificateManager certificates) {
        this.plugin = plugin;
        this.api = new ApiClient(secretKey);
        this.agentId = agentId;
        this.detector = new ServiceDetector(plugin.getServer());
        this.certificates = certificates;
        this.savedIdsFile = new File(plugin.getDataFolder(), "service-tunnels.yml");

        var saved = YamlConfiguration.loadConfiguration(savedIdsFile);
        for (var service : Service.values()) {
            var id = saved.getString(service.id);
            if (id != null) {
                savedIds.put(service, id);
            }
        }
    }

    /** Where traffic of a tunnel goes, or null when the tunnel is not known (yet). */
    public TunnelRoute route(long tunnelId) {
        return routes.get(tunnelId);
    }

    public boolean hasUdpRoute() {
        return routes.values().stream().anyMatch(route -> route.type() == TunnelRoute.Type.UDP);
    }

    /** The status of every service whose plugin is installed. */
    public Map<Service, Status> statuses() {
        return statuses;
    }

    public void close() {
        closed = true;
        requestRefresh();
    }

    /** Applies changed settings, and tries again to create tunnels that were refused before. */
    public void settingsChanged() {
        nextCreate.clear();
        requestRefresh();
    }

    /** Refreshes soon, for example because a client arrived for a tunnel that is not known. */
    public void requestRefresh() {
        synchronized (wakeLock) {
            refreshRequested = true;
            wakeLock.notifyAll();
        }
    }

    @Override
    public void run() {
        while (!closed) {
            boolean pending = false;
            lastRefresh = System.currentTimeMillis();
            try {
                pending = refresh();
            } catch (IOException e) {
                log.warning("failed to update service tunnels: " + e.getMessage());
            } catch (RuntimeException e) {
                log.log(Level.WARNING, "failed to update service tunnels", e);
            }

            try {
                waitForRefresh(pending ? REFRESH_PENDING_MS : REFRESH_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void waitForRefresh(long interval) throws InterruptedException {
        synchronized (wakeLock) {
            while (!closed) {
                long elapsed = System.currentTimeMillis() - lastRefresh;
                long wait = (refreshRequested ? ON_DEMAND_REFRESH_MS : interval) - elapsed;
                if (wait <= 0) {
                    break;
                }
                wakeLock.wait(wait);
            }
            refreshRequested = false;
        }
    }

    /** Returns true when a tunnel is still being set up. */
    private boolean refresh() throws IOException {
        var tunnels = loadTunnels();

        var installed = EnumSet.noneOf(Service.class);
        for (var service : Service.values()) {
            if (detector.isInstalled(service)) {
                installed.add(service);
            }
        }

        var enabled = EnumSet.noneOf(Service.class);
        for (var service : Service.values()) {
            if (isEnabled(service)) {
                enabled.add(service);
            }
        }

        var assigned = TunnelAssigner.assign(tunnels, savedIds, installed, enabled);
        assigned.forEach((service, tunnel) -> save(service, tunnel.id()));
        var nextRoutes = new HashMap<Long, TunnelRoute>();
        var nextStatuses = new EnumMap<Service, Status>(Service.class);
        var domains = new ArrayList<String>();
        String nextVoiceChatAddress = null;
        boolean pending = false;

        for (var tunnel : tunnels) {
            nextRoutes.put(tunnel.internalId(), MINECRAFT_JAVA.equals(tunnel.tunnelType()) ? TunnelRoute.MINECRAFT_JAVA : TunnelRoute.BLOCKED);
        }

        for (var service : installed) {
            var tunnel = assigned.get(service);
            var detected = detector.detect(service);
            if (detected == null) {
                continue;
            }

            if (!isEnabled(service)) {
                nextStatuses.put(service, new Status("disabled in config.yml", null));
                continue;
            }
            if (detected.address() == null) {
                nextStatuses.put(service, new Status("not available: " + detected.problem(), null));
                continue;
            }
            if (tunnel == null) {
                if (service.isCreatedOnWebsite()) {
                    nextStatuses.put(service, new Status(missingTunnel(service, tunnels), null));
                    continue;
                }
                var message = create(service);
                pending |= message == null;
                nextStatuses.put(service, new Status(message == null ? "creating tunnel" : message, null));
                continue;
            }
            if (tunnel.pending() != null) {
                pending = true;
                nextStatuses.put(service, new Status(
                        service.isHttps()
                                ? "waiting for a domain, add one to the gateway at https://playit.gg/account/details/gateways/list"
                                : "waiting for an address: " + tunnel.pending(),
                        null
                ));
                continue;
            }
            if (tunnel.disabledReason() != null) {
                nextStatuses.put(service, new Status("tunnel is " + tunnel.disabledReason(), null));
                continue;
            }

            nextRoutes.put(tunnel.internalId(), route(service, detected, tunnel));
            nextStatuses.put(service, switch (service) {
                case SIMPLE_VOICE_CHAT -> {
                    nextVoiceChatAddress = tunnel.addresses().get(0);
                    yield new Status("online", tunnel.addresses().get(0));
                }
                case GEYSER -> geyserStatus(tunnel);
                case VOTIFIER, VOTIFIER_PLUS, VOTE_SPEED, JEX_VOTE -> {
                    for (var other : tunnels) {
                        if (other != tunnel && service.uses(other.tunnelType(), other.agentTunnelType()) && other.pending() == null && other.disabledReason() == null) {
                            nextRoutes.put(other.internalId(), route(service, detected, other));
                        }
                    }
                    yield votingStatus(service, tunnel);
                }
                case DYNMAP, BLUEMAP -> {
                    var serviceDomains = new ArrayList<>(tunnel.addresses());
                    for (var other : tunnels) {
                        /* several tunnels can be pointed at the same service on the website */
                        if (other != tunnel && other.chosen() == service && other.pending() == null && other.disabledReason() == null) {
                            nextRoutes.put(other.internalId(), route(service, detected, other));
                            serviceDomains.addAll(other.addresses());
                        }
                    }
                    if (plugin.getConfig().getBoolean("service-tunnels.https-certificates", true)) {
                        domains.addAll(serviceDomains);
                        certificates.loadStored(serviceDomains);
                    }
                    var domain = tunnel.addresses().get(0);
                    yield certificates.hasCertificate(domain)
                            ? new Status("online", "https://" + domain)
                            : new Status("online without HTTPS certificate", "http://" + domain);
                }
            });
        }

        routes = Map.copyOf(nextRoutes);
        statuses = nextStatuses;
        if (closed) {
            return false;
        }
        plugin.setVoiceChatAddress(nextVoiceChatAddress);
        certificates.update(domains);
        pending |= domains.stream().anyMatch(domain -> !certificates.hasCertificate(domain));

        nextStatuses.forEach((service, status) -> {
            var message = service.label + ": " + status.message + (status.address == null ? "" : " at " + status.address);
            if (!message.equals(lastLogged.put(service, message))) {
                log.info(message);
                plugin.messageOperators(message);
            }
        });

        return pending;
    }

    private static TunnelRoute route(Service service, ServiceDetector.Detected detected, Tunnel tunnel) {
        if (service.isHttps()) {
            return TunnelRoute.https(detected.address(), tunnel.addresses(), detected.trustsLoopback());
        }
        if (service.isTcp()) {
            return TunnelRoute.tcp(detected.address(), detected.proxyProtocol());
        }
        UdpEndpoint endpoint = null;
        if (service == Service.SIMPLE_VOICE_CHAT) {
            try {
                endpoint = VoiceChatHook.endpoint();
            } catch (LinkageError ignore) {
                /* a version without this API, players keep a loopback address */
            }
        }
        return TunnelRoute.udp(detected.address(), endpoint);
    }

    private boolean isEnabled(Service service) {
        var config = plugin.getConfig();
        return config.getBoolean("service-tunnels.enabled", true)
                && config.getBoolean("service-tunnels." + service.id + ".enabled", true);
    }

    private List<Tunnel> loadTunnels() throws IOException {
        ApiResultNoFail<AgentRunDataV1> result = api.v1AgentsRundata();
        if (!(result instanceof ApiSuccessNoFail<AgentRunDataV1> success)) {
            throw new IOException("agents rundata failed: " + result);
        }

        /* a tunnel whose gateway has several domains is listed once for each */
        var tunnels = new HashMap<String, Tunnel>();
        for (AgentTunnelV1 tunnel : success.data().tunnels()) {
            var addresses = new LinkedHashSet<String>();
            var previous = tunnels.get(tunnel.id());
            if (previous != null) {
                addresses.addAll(previous.addresses());
            }
            var address = tunnel.display_address();
            if (!Service.DYNMAP.uses(tunnel.tunnel_type(), tunnel.agent_tunnel_type()) || DOMAIN.matcher(address).matches()) {
                addresses.add(address);
            }
            if (!addresses.isEmpty()) {
                tunnels.put(tunnel.id(), new Tunnel(
                        tunnel.id(),
                        tunnel.internal_id(),
                        tunnel.name(),
                        tunnel.tunnel_type(),
                        tunnel.agent_tunnel_type(),
                        List.copyOf(addresses),
                        tunnel.disabled_reason(),
                        null,
                        TunnelAssigner.chosenService(tunnel.agent_config())
                ));
            }
        }

        var all = new ArrayList<>(tunnels.values());
        var pending = success.data().pending();
        /* pending HTTPS tunnels come without their config, so their selected service is read from the tunnel list */
        var details = new HashMap<String, Service>();
        if (pending.stream().anyMatch(tunnel -> Service.DYNMAP.uses(tunnel.tunnel_type(), tunnel.agent_tunnel_type()))) {
            listTunnels().forEach(tunnel -> details.put(tunnel.id(), chosenService(tunnel)));
        }
        for (AgentPendingTunnelV1 tunnel : pending) {
            all.add(new Tunnel(
                    tunnel.id(),
                    0,
                    tunnel.name(),
                    tunnel.tunnel_type(),
                    tunnel.agent_tunnel_type(),
                    List.of(),
                    null,
                    tunnel.status_msg(),
                    details.get(tunnel.id())
            ));
        }
        return all;
    }

    private void save(Service service, String tunnelId) {
        if (tunnelId.equals(savedIds.put(service, tunnelId))) {
            return;
        }
        var yaml = new YamlConfiguration();
        savedIds.forEach((key, id) -> yaml.set(key.id, id));
        try {
            yaml.save(savedIdsFile);
        } catch (IOException e) {
            log.warning("failed to save " + savedIdsFile + ": " + e);
        }
    }

    /** HTTPS and voting tunnels are made on the website. */
    private static String missingTunnel(Service service, List<Tunnel> tunnels) {
        if (service.isHttps()) {
            for (var tunnel : tunnels) {
                if (service.uses(tunnel.tunnelType(), tunnel.agentTunnelType()) && tunnel.chosen() == null) {
                    return "tunnel \"" + tunnel.name() + "\" has no service selected, choose one at https://playit.gg/account/tunnels/" + tunnel.id() + "/origin";
                }
            }
            return "needs an HTTPS tunnel (requires Playit Premium). Create one for this agent at https://playit.gg/account/setup/new-tunnel and select "
                    + service.label;
        }
        return "needs a " + service.label + " tunnel (requires Playit Premium). Create one for this agent at https://playit.gg/account/setup/new-tunnel";
    }

    /** Returns null when a tunnel exists or was created, otherwise why there is none. */
    private String create(Service service) throws IOException {
        /* run data is cached by the API, so a tunnel that was just created can be missing from it */
        for (var tunnel : listTunnels()) {
            if (tunnel.tunnel_type() != service.tunnelType) {
                continue;
            }
            boolean belongsToOther = savedIds.entrySet().stream()
                    .anyMatch(entry -> entry.getKey() != service && entry.getValue().equals(tunnel.id()));
            if (!belongsToOther) {
                save(service, tunnel.id());
                return null;
            }
        }

        long now = System.currentTimeMillis();
        if (now < nextCreate.getOrDefault(service, 0L)) {
            var status = statuses.get(service);
            return status == null ? null : status.message;
        }
        nextCreate.put(service, now + CREATE_RETRY_MS);

        log.info("creating tunnel for " + service.label);
        var result = api.v1TunnelsCreate(new ReqTunnelsCreateV1(
                service.label,
                new TunnelProtocol.TunnelTypeDetail(service.tunnelType),
                new AccountTunnelOriginCreate.Agent(new AgentOrigin(agentId, new AgentTunnelConfig())),
                new CreateTunnelEndpoint.Region(new UseAllocRegion(PlayitNetwork.Global, null)),
                true,
                null
        ));

        if (result instanceof ApiSuccess<?, ?> success && success.data() instanceof ObjectId created) {
            save(service, created.id());
            return null;
        }

        nextCreate.put(service, now + CREATE_REFUSED_RETRY_MS);
        if (result instanceof ApiFail<?, ?> fail) {
            return "could not create tunnel: " + describe(fail.data() instanceof TunnelCreateErrorV1 error ? error : null);
        }
        return "could not create tunnel: " + result;
    }

    private static Service chosenService(AccountTunnelV1 tunnel) {
        return tunnel.origin() instanceof AccountTunnelOrigin.Agent origin
                ? TunnelAssigner.chosenService(origin.details().config_data()) : null;
    }

    private static String describe(TunnelCreateErrorV1 error) {
        if (error == null) {
            return "refused by playit.gg";
        }
        return switch (error) {
            case RequiresPlayitPremium, RegionRequiresPlayitPremium, PublicPortRequiresPlayitPremium ->
                    "this tunnel requires Playit Premium, see https://playit.gg/premium";
            case RequiresVerifiedAccount -> "verify the email of your playit.gg account first";
            case InvalidTunnelConfig, AgentVersionTooOld, AgentVersionNeedsNewRelease, AgentTunnelTypeNotFound ->
                    "this version of the plugin does not support the tunnel type, update the playit plugin";
            case AccountTunnelLimitReached, AccountUnassignedTunnelLimitReached -> "your playit.gg account has too many tunnels";
            default -> error.getValue();
        };
    }

    private List<AccountTunnelV1> listTunnels() throws IOException {
        if (!(api.v1TunnelsList() instanceof ApiSuccessNoFail<AccountTunnelsV1> success)) {
            throw new IOException("failed to list tunnels");
        }
        return success.data().tunnels();
    }

    private Status votingStatus(Service service, Tunnel tunnel) {
        var address = tunnel.addresses().get(0);
        if (service != Service.VOTIFIER_PLUS || !plugin.getConfig().getBoolean("service-tunnels.votifierplus.configure-votifierplus", true)) {
            return new Status("online", address);
        }
        try {
            if (VotifierPlusConfig.addTrust(detector.dataFolder(service).resolve("config.yml"))) {
                return new Status("online, restart the server so VotifierPlus sees the addresses of voting sites", address);
            }
        } catch (IOException e) {
            log.warning("could not configure VotifierPlus: " + e);
        }
        return new Status("online", address);
    }

    private Status geyserStatus(Tunnel tunnel) {
        /* players always join on 19132, where the signaling service listens */
        var publicAddress = tunnel.addresses().get(0).replaceAll(":\\d+$", "");
        try {
            String token = null;
            for (var details : listTunnels()) {
                if (details.id().equals(tunnel.id())) {
                    token = details.nethernet_token();
                    var domain = hostname(details);
                    publicAddress = domain == null ? publicAddress : domain;
                }
            }
            publicAddress += ":19132";

            if (token == null) {
                return new Status("waiting for the NetherNet token", null);
            }

            var file = detector.dataFolder(Service.GEYSER).resolve("config.yml");
            var config = new GeyserConfig(file);
            if (config.isConfiguredFor(token)) {
                if (GeyserRegistration.isStale(file.getParent(), token)) {
                    /* a reload recovers the old registration too, only playit can drop it while the server starts */
                    return new Status("restart the server to connect Geyser to its new tunnel", publicAddress);
                }
                if (geyserNeedsRestart) {
                    return reloadGeyser(publicAddress);
                }
                return new Status("online", publicAddress);
            }
            if (!plugin.getConfig().getBoolean("service-tunnels.geyser.configure-geyser", true)) {
                return new Status("tunnel is ready, add its NetherNet token from playit.gg to Geyser's config.yml", publicAddress);
            }

            config.configure(token);
            config.save();
            geyserNeedsRestart = true;
            if (GeyserRegistration.isStale(file.getParent(), token)) {
                return new Status("restart the server to connect Geyser to its new tunnel", publicAddress);
            }
            return reloadGeyser(publicAddress);
        } catch (IOException e) {
            return new Status("could not configure Geyser: " + e.getMessage(), null);
        }
    }

    /* A reload disconnects every Bedrock player, so it waits until none are online. This is tried again on every refresh. */
    private Status reloadGeyser(String publicAddress) {
        int players = plugin.bedrockPlayers();
        if (players < 0) {
            return new Status("restart the server to connect Geyser to its tunnel", publicAddress);
        }
        if (players > 0) {
            return new Status("Geyser connects to its tunnel when no Bedrock players are online,"
                    + " or run \"/geyser reload\" to disconnect them now", publicAddress);
        }
        plugin.reloadGeyser(() -> {
            geyserNeedsRestart = false;
            requestRefresh();
        });
        return new Status("reloading Geyser to connect it to its tunnel", publicAddress);
    }

    /** The hostname of a tunnel without a port. Custom domains are preferred over generated names. */
    private static String hostname(AccountTunnelV1 tunnel) {
        if (tunnel.connect_addresses() == null) {
            return null;
        }

        String hostname = null;
        for (var address : tunnel.connect_addresses()) {
            if (address instanceof ConnectAddress.Domain domain) {
                return domain.value().domain();
            }
            /* the tunnel's own name comes before the names of its raw IP */
            if (hostname == null && address instanceof ConnectAddress.Auto auto) {
                hostname = auto.value().address().replaceAll(":\\d+$", "");
            }
        }
        return hostname;
    }
}
