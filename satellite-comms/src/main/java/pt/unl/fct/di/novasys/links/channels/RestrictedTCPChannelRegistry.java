package pt.unl.fct.di.novasys.links.channels;

import pt.unl.fct.di.novasys.babel.internal.BabelMessage;
import pt.unl.fct.di.novasys.channel.ChannelListener;
import pt.unl.fct.di.novasys.network.ISerializer;

import java.io.IOException;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe singleton registry for {@link RestrictedTCPChannel} instances.
 *
 * <p>Because the Babel framework may call the channel initializer multiple times (once per
 * protocol that shares the channel), this registry ensures that only one
 * {@link RestrictedTCPChannel} is ever created per message-type class. Subsequent calls
 * with the same class return the already-created instance without re-binding the socket
 * or restarting the orbit simulation.
 *
 * <p>The convenience overload {@link #getInstance()} returns the
 * {@code BabelMessage}-typed instance, which is the instance used in normal operation.
 */
public final class RestrictedTCPChannelRegistry {
    private static final ConcurrentMap<Class<?>, RestrictedTCPChannel<?>> INSTANCES = new ConcurrentHashMap<>();

    private RestrictedTCPChannelRegistry() {
    }

    /**
     * Returns the {@link RestrictedTCPChannel} for the given message type, creating it
     * on first call.
     *
     * @param <T>        the message type.
     * @param clazz      the {@code Class} object used as the registry key.
     * @param serializer message serialiser/deserialiser passed to the channel constructor.
     * @param listener   Babel channel listener passed to the channel constructor.
     * @param properties channel configuration properties.
     * @return the singleton {@link RestrictedTCPChannel} for {@code clazz}.
     * @throws RuntimeException wrapping any {@link java.io.IOException} thrown during
     *                          channel construction.
     */
    public static <T> RestrictedTCPChannel<T> getInstance(Class<T> clazz, ISerializer<T> serializer, ChannelListener<T> listener, Properties properties) {
        return (RestrictedTCPChannel<T>) INSTANCES.computeIfAbsent(
                clazz,
                c -> {
                    try {
                        return new RestrictedTCPChannel<>(serializer, listener, properties);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }
        );
    }

    /**
     * Returns the already-created {@link RestrictedTCPChannel} for the given message
     * type, or throws if no instance has been created yet.
     *
     * @param <T>   the message type.
     * @param clazz the {@code Class} object used as the registry key.
     * @return the existing singleton instance.
     * @throws IllegalStateException if {@link #getInstance(Class, ISerializer, ChannelListener, Properties)}
     *                               has not yet been called for {@code clazz}.
     */
    public static <T> RestrictedTCPChannel<T> getInstance(Class<T> clazz) {
        final RestrictedTCPChannel<?> instance = INSTANCES.get(clazz);
        if (instance == null) {
            throw new IllegalStateException("Instance for " + clazz.getName() + " not yet initialized. " +
                                            "Call getInstance(clazz, serializer, listener, properties) first."
            );
        }
        return (RestrictedTCPChannel<T>) instance;
    }

    /**
     * Convenience method that returns the singleton {@link RestrictedTCPChannel} typed
     * for {@link BabelMessage}, which is the instance used in normal Babel operation.
     *
     * @return the {@code BabelMessage}-typed channel singleton.
     * @throws IllegalStateException if the channel has not yet been initialised.
     */
    public static RestrictedTCPChannel<BabelMessage> getInstance() {
        return getInstance(BabelMessage.class);
    }
}