package pt.unl.fct.di.novasys.links.channels;

import pt.unl.fct.di.novasys.babel.initializers.ChannelInitializer;
import pt.unl.fct.di.novasys.babel.internal.BabelMessage;
import pt.unl.fct.di.novasys.channel.ChannelListener;
import pt.unl.fct.di.novasys.network.ISerializer;

import java.io.IOException;
import java.util.Properties;

/**
 * Babel {@code ChannelInitializer} for the {@link RestrictedTCPChannel}.
 *
 * <p>Registered with the Babel runtime under the name {@link RestrictedTCPChannel#NAME}
 * in {@link pt.unl.fct.di.novasys.Main}. Delegates instance creation to
 * {@link RestrictedTCPChannelRegistry} so that multiple protocols sharing the channel
 * always receive the same underlying TCP socket and orbit simulation.
 */
public class RestrictedTCPChannelInitializer implements ChannelInitializer<RestrictedTCPChannel<BabelMessage>> {

    /**
     * Creates or retrieves the singleton {@link RestrictedTCPChannel} for {@link BabelMessage}.
     *
     * @param serializer the Babel internal message serializer.
     * @param list       the channel event listener provided by the Babel core.
     * @param properties channel configuration properties forwarded from the protocol.
     * @param protoId    the protocol identifier of the registering protocol (unused here).
     * @return the singleton {@link RestrictedTCPChannel} instance.
     * @throws IOException if the channel cannot bind its server socket on first creation.
     */
    @Override
    public RestrictedTCPChannel<BabelMessage> initialize(ISerializer<BabelMessage> serializer,
                                                         ChannelListener<BabelMessage> list,
                                                         Properties properties, short protoId) throws IOException {
        return RestrictedTCPChannelRegistry.getInstance(BabelMessage.class, serializer, list, properties);
    }
}