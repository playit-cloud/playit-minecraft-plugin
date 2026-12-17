package gg.playit.minecraft;

import gg.playit.api.ApiClient;
import gg.playit.api.ApiClientException;
import gg.playit.api.model.ApiFail;
import gg.playit.api.model.ApiResult;
import gg.playit.api.model.ApiSuccess;
import gg.playit.api.model.enums.AgentLinkSubmitError;
import gg.playit.api.model.enums.Platform;
import gg.playit.api.model.request.ReqAgentsLinkSubmitV1;
import gg.playit.api.model.response.AgentLinkSubmitted;
import gg.playit.api.model.response.AgentNotice;
import gg.playit.api.model.response.WebSession;
import gg.playit.services.GeyserHook;
import gg.playit.services.GeyserRegistration;
import gg.playit.services.Service;
import gg.playit.services.VoiceChatHook;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Server;
import org.bukkit.command.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Logger;

public final class PlayitBukkit extends JavaPlugin implements Listener {
    public static final String CFG_AGENT_SECRET_KEY = "agent-secret";
    /* set while the secret waits for the user to approve the agent on playit.gg */
    public static final String CFG_AGENT_APPROVAL_URL = "agent-approval-url";
    public static final String CFG_CONNECTION_TIMEOUT_SECONDS = "mc-timeout-sec";

    static Logger log = Logger.getLogger(PlayitBukkit.class.getName());
    final EventLoopGroup eventGroup = new NioEventLoopGroup();

    private final Object managerSync = new Object();
    private volatile PlayitManager playitManager;
    private volatile PlayitPipelineInjector pipelineInjector;
    private GeyserHook geyserHook;
    private volatile String voiceChatAddress;
    private Consumer<String> voiceChatAddressListener = address -> { };

    Server server;

    @Override
    public void onEnable() {
        server = Bukkit.getServer();

        var command = getCommand("playit");
        if (command != null) {
            command.setExecutor(this);
            command.setTabCompleter(this);
        } else {
            log.severe("failed to setup command /playit");
        }

        getConfig().addDefault("agent-secret", "");
        saveDefaultConfig();
        /* adds settings that are newer than the server's config.yml */
        getConfig().options().copyDefaults(true);
        saveConfig();

        /* Geyser starts NetherNet once every plugin is enabled, after this */
        var geyser = server.getPluginManager().getPlugin(Service.GEYSER.pluginName);
        if (geyser != null) {
            GeyserRegistration.forgetStale(geyser.getDataFolder().toPath());
        }

        resetConnection();

        try {
            PluginManager pm = Bukkit.getServer().getPluginManager();
            pm.registerEvents(this, this);
        } catch (Exception e) {
        }

        if (server.getPluginManager().getPlugin(Service.SIMPLE_VOICE_CHAT.pluginName) != null) {
            try {
                var listener = VoiceChatHook.register(this, () -> voiceChatAddress);
                if (listener != null) {
                    voiceChatAddressListener = listener;
                } else {
                    log.warning("Simple Voice Chat is not running, its tunnel address cannot be announced to players");
                }
            } catch (LinkageError e) {
                log.warning("this version of Simple Voice Chat is not supported, set voice_host to the tunnel address: " + e);
            }
        }

        Bukkit.getScheduler().runTaskLater(this, () -> {
            registerGeyserHook();

            try {
                pipelineInjector = PlayitPipelineInjector.inject(server);
                log.info("playit header decoder injected into server pipeline");
            } catch (Exception e) {
                log.warning("failed to inject playit header decoder into server pipeline: " + e);
            }
        }, 1L);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        var player = event.getPlayer();
        var manager = playitManager;

        if (player.isOp()) {
            if (manager.isGuest()) {
                player.sendMessage(ChatColor.RED + "WARNING:" + ChatColor.RESET + " playit.gg is running with a guest account");
            } else if (!manager.emailVerified()) {
                player.sendMessage(ChatColor.RED + "WARNING:" + ChatColor.RESET + " your email on playit.gg is not verified");
            }

            AgentNotice notice = manager.getNotice();
            if (notice != null) {
                player.sendMessage(ChatColor.RED + "NOTICE:" + ChatColor.RESET + " " + notice.message());
                if (notice.resolve_link() != null) {
                    player.sendMessage(ChatColor.RED + "URL:" + ChatColor.RESET + " " + notice.resolve_link());
                }
            }
        }
    }

    private void registerGeyserHook() {
        if (!server.getPluginManager().isPluginEnabled(Service.GEYSER.pluginName)) {
            return;
        }
        try {
            var geyser = server.getPluginManager().getPlugin(Service.GEYSER.pluginName);
            geyserHook = new GeyserHook(this, geyser.getClass().getClassLoader());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log.warning("cannot give Geyser the real address of Bedrock players: " + e);
        }
    }

    /**
     * Runs "/geyser reload" so Geyser reads its changed config.yml, when that disconnects no Bedrock player.
     * Calls done once the reload is started. Scheduled tasks run only after the server started, so Geyser is running by then.
     */
    public void reloadGeyser(Runnable done) {
        Bukkit.getScheduler().runTask(this, () -> {
            if (!server.getPluginManager().isPluginEnabled(Service.GEYSER.pluginName) || bedrockPlayers() != 0) {
                return;
            }
            log.info("reloading Geyser to connect it to its tunnel");
            if (server.dispatchCommand(server.getConsoleSender(), "geyser reload")) {
                done.run();
            } else {
                log.warning("failed to reload Geyser, restart the server to connect Geyser to its tunnel");
            }
        });
    }

    /** The number of players connected to Geyser, or -1 when it is not known. */
    public int bedrockPlayers() {
        var geyser = server.getPluginManager().getPlugin(Service.GEYSER.pluginName);
        if (geyser == null || !geyser.isEnabled()) {
            return -1;
        }
        try {
            var apiType = geyser.getClass().getClassLoader().loadClass("org.geysermc.geyser.api.GeyserApi");
            var api = apiType.getMethod("api").invoke(null);
            return ((List<?>) apiType.getMethod("onlineConnections").invoke(api)).size();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log.fine("cannot count Bedrock players: " + e);
            return -1;
        }
    }

    /** Keeps its value while the connection restarts, players who join in that time need the address too. */
    public void setVoiceChatAddress(String address) {
        voiceChatAddress = address;
        voiceChatAddressListener.accept(address);
    }

    public void messageOperators(String message) {
        for (var player : server.getOnlinePlayers()) {
            if (player.isOp()) {
                player.sendMessage(ChatColor.BOLD + "" + ChatColor.UNDERLINE + "playit.gg:" + ChatColor.RESET + " " + message);
            }
        }
    }

    public void broadcast(String message) {
        Bukkit.broadcastMessage(ChatColor.BOLD + "" + ChatColor.UNDERLINE + "playit.gg:" + ChatColor.RESET + " " + message);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage("OP required");
            return true;
        }

        if (args.length > 0 && args[0].equals("agent")) {
            if (args.length > 1 && args[1].equals("status")) {
                var manager = playitManager;

                if (manager == null) {
                    String currentSecret = getConfig().getString(CFG_AGENT_SECRET_KEY);
                    if (currentSecret == null || currentSecret.length() == 0) {
                        sender.sendMessage(CFG_AGENT_SECRET_KEY + " is not set");
                    } else {
                        sender.sendMessage("playit status: offline (or shutting down)");
                    }
                } else {
                    String message = switch (manager.state()) {
                        case PlayitKeysSetup.STATE_INIT -> "preparing secret";
                        case PlayitKeysSetup.STATE_MISSING_SECRET -> "not linked, " + PlayitKeysSetup.LINK_INSTRUCTIONS;
                        case PlayitKeysSetup.STATE_WAITING_FOR_APPROVAL -> "waiting for approval at " + manager.getApprovalUrl();
                        case PlayitKeysSetup.STATE_CHECKING_SECRET -> "checking secret";
                        case PlayitKeysSetup.STATE_CREATING_TUNNEL -> "preparing tunnel";

                        case PlayitManager.STATE_CONNECTING -> "connecting";
                        case PlayitManager.STATE_ONLINE -> "connected";
                        case PlayitManager.STATE_OFFLINE -> "offline";
                        case PlayitManager.STATE_ERROR_WAITING -> "got error, retrying";
                        case PlayitManager.STATE_INVALID_AUTH -> "invalid secret key";

                        case PlayitManager.STATE_SHUTDOWN -> "shutdown";
                        default -> "unknown";
                    };

                    sender.sendMessage(ChatColor.BLUE + "" + ChatColor.UNDERLINE + "playit status:" + ChatColor.RESET + " " + message);
                }

                return true;
            }

            if (args.length > 1 && args[1].equals("restart")) {
                reloadConfig();
                resetConnection();
                broadcast("restarting connection as requested by: " + sender.getName());
                return true;
            }

            if (args.length > 1 && args[1].equals("reset")) {
                setAgent("", null);
                resetConnection();
                return true;
            }

            if (args.length > 1 && args[1].equals("shutdown")) {
                synchronized (managerSync) {
                    if (playitManager != null) {
                        playitManager.shutdown();
                        playitManager = null;
                    }
                }
                setVoiceChatAddress(null);
                broadcast("shutting down connection as requested by: " + sender.getName());
                return true;
            }

            if (args.length > 2 && args[1].equals("set-secret")) {
                String secretKey = args[2];
                if (secretKey.length() < 32) {
                    sender.sendMessage("invalid secret key");
                    return true;
                }
                setAgent(secretKey, null);
                resetConnection();
                sender.sendMessage("updated secret key, connecting to new tunnel server");
                return true;
            }

            if (args.length > 2 && args[1].equals("link")) {
                /* codes are often typed with a space, as in "ABCD EFGH" */
                var code = String.join("", Arrays.copyOfRange(args, 2, args.length));
                sender.sendMessage("linking with playit.gg");
                new Thread(() -> linkAgent(sender, code), "playit-link").start();
                return true;
            }

            return false;
        }

        if (args.length > 0 && args[0].equals("prop")) {
            if (args.length > 1 && args[1].equals("get")) {
                {
                    int current = 30;
                    var p = playitManager;
                    if (p != null) {
                        current = playitManager.connectionTimeoutSeconds;
                    }

                    int settings = 30;
                    try {
                        settings = getConfig().getInt(CFG_CONNECTION_TIMEOUT_SECONDS);
                    } catch (Exception ignore) {
                    }

                    sender.sendMessage("prop: " + CFG_CONNECTION_TIMEOUT_SECONDS + ", current: " + current + ", setting: " + settings);
                }

                return true;
            }

            if (args.length > 2 && args[1].equals("set")) {
                if (args[2].equals(CFG_CONNECTION_TIMEOUT_SECONDS)) {
                    try {
                        var value = Integer.parseInt(args[3]);
                        getConfig().set(CFG_CONNECTION_TIMEOUT_SECONDS, value);
                        saveConfig();

                        sender.sendMessage("configuration set, run \"/playit agent restart\" to apply");
                    } catch (Exception ignore) {
                        sender.sendMessage("invalid integer");
                    }

                    return true;
                }
            }

            return false;
        }

        if (args.length > 0 && args[0].equals("tunnel")) {
            if (args.length > 1 && args[1].equals("get-address")) {
                var m = playitManager;
                if (m != null) {
                    var a = m.getAddress();
                    if (a != null) {
                        broadcast(a);
                        return true;
                    }
                }

                sender.sendMessage("playit.gg is still setting up");
                return true;
            }

            if (args.length > 1 && args[1].equals("list")) {
                listTunnels(sender);
                return true;
            }

            if (args.length > 2 && (args[1].equals("enable") || args[1].equals("disable"))) {
                setTunnelEnabled(sender, args[2], args[1].equals("enable"));
                return true;
            }
        }

        if (args.length > 0 && args[0].equals("account")) {
            if (args.length > 1 && args[1].equals("guest-login-link")) {
                var secret = getConfig().getString(CFG_AGENT_SECRET_KEY);
                if (secret == null) {
                    sender.sendMessage("ERROR: secret not set");
                    return true;
                }

                sender.sendMessage("preparing login link");

                new Thread(() -> {
                    try {
                        var api = new ApiClient(secret);
                        var result = api.loginGuest();
                        String session = result instanceof ApiSuccess<WebSession, ?> success ? success.data().session_key() : null;

                        if (session != null) {
                            var url = "https://playit.gg/login/guest-account/" + session;
                            log.info("generated login url: " + url);

                            sender.sendMessage("generated login url");
                            sender.sendMessage("URL: " + url);
                        } else {
                            sender.sendMessage("error: failed to create guest login link");
                        }
                    } catch (ApiClientException e) {
                        log.warning("failed to create guest secret: " + e);
                        sender.sendMessage("error: " + e.getMessage());
                    }
                }).start();

                return true;
            }
        }

        return false;
    }

    private void listTunnels(CommandSender sender) {
        var manager = playitManager;
        var services = manager == null ? null : manager.getServiceTunnels();
        if (services == null) {
            sender.sendMessage("playit.gg is still setting up");
            return;
        }

        var javaAddress = manager.getAddress();
        sender.sendMessage("Minecraft Java: " + (javaAddress == null ? "still setting up" : javaAddress));

        var statuses = services.statuses();
        for (var service : Service.values()) {
            var status = statuses.get(service);
            if (status != null) {
                sender.sendMessage(service.label + ": " + status.message() + (status.address() == null ? "" : ", " + status.address()));
            }
        }
    }

    private void setTunnelEnabled(CommandSender sender, String id, boolean enabled) {
        /* keeps edits that were made to the file while the server is running */
        reloadConfig();

        if (id.equals("all")) {
            getConfig().set("service-tunnels.enabled", enabled);
        } else if (Service.fromId(id) != null) {
            getConfig().set("service-tunnels." + id + ".enabled", enabled);
        } else {
            sender.sendMessage("unknown service: " + id);
            return;
        }
        saveConfig();

        var manager = playitManager;
        var services = manager == null ? null : manager.getServiceTunnels();
        if (services != null) {
            services.settingsChanged();
        }

        sender.sendMessage("tunnels for " + id + " are now " + (enabled ? "enabled" : "disabled"));
        if (enabled && !getConfig().getBoolean("service-tunnels.enabled")) {
            sender.sendMessage("all service tunnels are disabled, run \"/playit tunnel enable all\" to turn them on");
        }
        if (!enabled) {
            sender.sendMessage("the tunnel still exists and can be deleted on playit.gg");
        }
    }

    /** Submits a link code from playit.gg, then restarts the connection to wait for the user to approve the new agent. */
    private void linkAgent(CommandSender sender, String code) {
        ApiResult<AgentLinkSubmitted, AgentLinkSubmitError> result;
        try {
            result = new ApiClient(null).v1AgentsLinkSubmit(new ReqAgentsLinkSubmitV1(code, PlayitConstants.MINECRAFT_AGENT_VERSION, Platform.MinecraftPlugin));
        } catch (ApiClientException e) {
            log.warning("failed to submit the link code: " + e.reason());
            sender.sendMessage("failed to reach playit.gg, try again");
            return;
        }

        if (result instanceof ApiFail<?, AgentLinkSubmitError> fail) {
            var error = fail.data();
            if (error == AgentLinkSubmitError.CodeExpired || error == AgentLinkSubmitError.CodeAlreadyUsed) {
                sender.sendMessage("that code has expired or was already used, get a new one at " + PlayitKeysSetup.LINK_CODE_URL);
            } else if (error == AgentLinkSubmitError.AgentVersionNotFound) {
                sender.sendMessage("playit.gg does not accept this version of the plugin, update it");
            } else {
                sender.sendMessage("playit.gg did not find that code, check it and try again");
            }
            return;
        }
        if (!(result instanceof ApiSuccess<AgentLinkSubmitted, ?> success)) {
            log.warning("failed to submit the link code: " + result);
            sender.sendMessage("playit.gg returned an error, try again");
            return;
        }

        var linked = success.data();
        Bukkit.getScheduler().runTask(this, () -> {
            setAgent(linked.agent_secret_key(), linked.approval_url());
            resetConnection();
            sender.sendMessage("To finish setting up playit.gg, approve the agent at " + linked.approval_url());
        });
    }

    /** Must run on the server thread. A null approvalUrl means the secret is approved. */
    private void setAgent(String secretKey, String approvalUrl) {
        getConfig().set(CFG_AGENT_SECRET_KEY, secretKey);
        getConfig().set(CFG_AGENT_APPROVAL_URL, approvalUrl);
        saveConfig();
    }

    /**
     * Saves a change to the agent made by its connection. Only the current connection saves, so one that is shutting
     * down can't overwrite an agent linked after it.
     */
    void saveAgent(PlayitManager from, String secretKey, String approvalUrl) {
        if (!isEnabled()) {
            return;
        }
        var secret = secretKey == null ? "" : secretKey;
        Bukkit.getScheduler().runTask(this, () -> {
            if (playitManager != from) {
                return;
            }
            var config = getConfig();
            if (!secret.equals(config.getString(CFG_AGENT_SECRET_KEY)) || !Objects.equals(approvalUrl, config.getString(CFG_AGENT_APPROVAL_URL))) {
                setAgent(secret, approvalUrl);
            }
        });
    }

    private void resetConnection() {
        synchronized (managerSync) {
            if (playitManager != null) {
                playitManager.shutdown();
            }

            playitManager = new PlayitManager(this);
            try {
                int waitSeconds = getConfig().getInt(CFG_CONNECTION_TIMEOUT_SECONDS);
                if (waitSeconds != 0) {
                    playitManager.connectionTimeoutSeconds = waitSeconds;
                }
            } catch (Exception ignore) {
            }

            new Thread(playitManager).start();
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.isOp()) {
            return null;
        }

        int argCount = args.length;
        if (argCount != 0 && args[argCount - 1].length() == 0) {
            argCount -= 1;
        }

        if (argCount == 0) {
            return List.of("agent", "tunnel", "prop", "account");
        }

        if (args[0].equals("account")) {
            if (argCount == 1) {
                return List.of("guest-login-link");
            }
        }

        if (args[0].equals("agent")) {
            if (argCount == 1) {
                return List.of("link", "set-secret", "shutdown", "status", "restart", "reset");
            }
        }

        if (args[0].equals("prop")) {
            if (argCount == 1) {
                return List.of("set", "get");
            }

            if (argCount == 2) {
                if (!args[1].equals("set") && !args[1].equals("get")) {
                    return null;
                }

                return List.of(CFG_CONNECTION_TIMEOUT_SECONDS);
            }
        }

        if (args[0].equals("tunnel")) {
            if (argCount == 1) {
                return List.of("get-address", "list", "enable", "disable");
            }

            if (argCount == 2 && (args[1].equals("enable") || args[1].equals("disable"))) {
                var ids = new ArrayList<String>();
                ids.add("all");
                for (var service : Service.values()) {
                    ids.add(service.id);
                }
                return ids;
            }
        }

        return null;
    }

    @Override
    public void onDisable() {
        if (geyserHook != null) {
            geyserHook.unregister();
            geyserHook = null;
        }
        if (pipelineInjector != null) {
            pipelineInjector.remove();
            pipelineInjector = null;
        }
        if (playitManager != null) {
            playitManager.shutdown();
            playitManager = null;
        }
    }
}
