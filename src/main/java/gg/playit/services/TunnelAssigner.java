package gg.playit.services;

import gg.playit.api.model.response.AgentTunnelConfig;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Decides which tunnel belongs to which service. */
final class TunnelAssigner {
    /** Config field of HTTPS tunnels that names the service, set on the website. */
    static final String SERVICE_FIELD = "service";

    private TunnelAssigner() {}

    /** A tunnel as both the run data and the pending list describe it. A chosen service is null when the field is not set. */
    record Tunnel(
            String id,
            long internalId,
            String name,
            String tunnelType,
            String agentTunnelType,
            List<String> addresses,
            String disabledReason,
            String pending,
            Service chosen
    ) {
    }

    static Service chosenService(AgentTunnelConfig config) {
        if (config == null || config.fields() == null) {
            return null;
        }
        for (var field : config.fields()) {
            if (SERVICE_FIELD.equals(field.name())) {
                var service = Service.fromId(field.value());
                return service != null && service.isHttps() ? service : null;
            }
        }
        return null;
    }

    /**
     * HTTPS tunnels only belong to the service that was chosen for them. Agent-defined TCP tunnels belong to the
     * service matching their agent tunnel type. Other tunnels are found by the saved id, then the name, and last by
     * their type.
     */
    static Map<Service, Tunnel> assign(List<Tunnel> tunnels, Map<Service, String> savedIds, Set<Service> installed, Set<Service> enabled) {
        var assigned = new EnumMap<Service, Tunnel>(Service.class);
        Set<String> taken = new HashSet<>();

        for (int pass = 0; pass < 5; pass++) {
            for (var service : Service.values()) {
                /* a service that was removed keeps its tunnel, so no other service takes it over */
                if (assigned.containsKey(service) || 2 < pass && !installed.contains(service)) {
                    continue;
                }
                for (var tunnel : tunnels) {
                    if (!service.uses(tunnel.tunnelType, tunnel.agentTunnelType) || taken.contains(tunnel.id)) {
                        continue;
                    }
                    boolean saved = tunnel.id.equals(savedIds.get(service));
                    boolean match = service.isHttps()
                            ? tunnel.chosen == service && (pass != 0 || saved)
                            : service.isTcp()
                                    ? (pass == 0 && saved) || pass == 1
                                    : switch (pass) {
                                        case 0, 1 -> false;
                                        case 2 -> saved;
                                        case 3 -> tunnel.name.equalsIgnoreCase(service.label);
                                        default -> enabled.contains(service) && !isNamedAfterService(tunnel);
                                    };
                    if (match) {
                        assigned.put(service, tunnel);
                        taken.add(tunnel.id);
                        break;
                    }
                }
            }
        }

        return assigned;
    }

    private static boolean isNamedAfterService(Tunnel tunnel) {
        return Arrays.stream(Service.values()).anyMatch(service -> service.label.equalsIgnoreCase(tunnel.name));
    }
}
