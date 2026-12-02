package gg.playit.services;

import gg.playit.tunnel.TrueAddresses;

import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Gives Geyser the real address of players that come through the tunnel, before they log in to the Java server.
 * Uses reflection with Geyser's class loader, since Floodgate ships its own copies of some of these classes.
 */
public final class GeyserHook {
    private static final Logger log = Logger.getLogger(GeyserHook.class.getName());

    private final Object events;
    private final Object registrar;
    private final Method unregisterAll;
    private boolean warned;

    /** Registers with the Geyser plugin that the class loader belongs to. */
    public GeyserHook(Object plugin, ClassLoader geyser) throws ReflectiveOperationException {
        var apiType = geyser.loadClass("org.geysermc.geyser.api.GeyserApi");
        var registrarType = geyser.loadClass("org.geysermc.geyser.api.event.EventRegistrar");
        var eventType = geyser.loadClass("org.geysermc.geyser.api.event.bedrock.SessionInitializeEvent");
        var connection = eventType.getMethod("connection");

        var eventBus = apiType.getMethod("eventBus");
        events = eventBus.invoke(apiType.getMethod("api").invoke(null));
        registrar = registrarType.getMethod("of", Object.class).invoke(null, plugin);

        var methods = eventBus.getReturnType().getMethods();
        unregisterAll = find(methods, "unregisterAll", 1);
        var subscribe = Arrays.stream(methods)
                .filter(method -> method.getName().equals("subscribe") && method.getParameterCount() == 4
                        && method.getParameterTypes()[2] == Consumer.class && method.getParameterTypes()[3].isEnum())
                .findFirst().orElseThrow(() -> new NoSuchMethodException("subscribe"));
        /* before other plugins read the address */
        var first = Arrays.stream(subscribe.getParameterTypes()[3].getEnumConstants())
                .filter(order -> order.toString().equals("FIRST")).findFirst().orElseThrow(() -> new NoSuchFieldException("FIRST"));

        Consumer<Object> listener = event -> {
            try {
                apply(connection.invoke(event));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                if (!warned) {
                    warned = true;
                    log.warning("this version of Geyser does not let playit set the real address of Bedrock players: " + e);
                }
            }
        };
        subscribe.invoke(events, registrar, eventType, listener, first);
    }

    public void unregister() {
        try {
            unregisterAll.invoke(events, registrar);
        } catch (ReflectiveOperationException e) {
            log.fine("failed to unregister from Geyser: " + e);
        }
    }

    /** Not part of Geyser's API, these are the calls it uses for players forwarded by WaterdogPE. */
    private static void apply(Object connection) throws ReflectiveOperationException {
        var upstream = connection.getClass().getMethod("getUpstream").invoke(connection);
        var address = (InetSocketAddress) upstream.getClass().getMethod("getAddress").invoke(upstream);
        var player = TrueAddresses.lookup(address);
        if (player != null) {
            upstream.getClass().getMethod("setInetAddress", InetSocketAddress.class).invoke(upstream, player);
        }
    }

    private static Method find(Method[] methods, String name, int parameters) throws NoSuchMethodException {
        return Arrays.stream(methods)
                .filter(method -> method.getName().equals(name) && method.getParameterCount() == parameters)
                .findFirst().orElseThrow(() -> new NoSuchMethodException(name));
    }
}
