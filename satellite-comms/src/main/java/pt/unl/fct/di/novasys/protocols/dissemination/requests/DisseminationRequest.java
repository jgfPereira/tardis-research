package pt.unl.fct.di.novasys.protocols.dissemination.requests;

import org.apache.commons.codec.binary.Hex;
import pt.unl.fct.di.novasys.babel.generic.ProtoRequest;
import pt.unl.fct.di.novasys.network.data.Host;

import java.util.UUID;

/**
 * Babel request sent to {@link pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination}
 * to initiate the dissemination of a locally originated application message.
 *
 * <p>Emitted by {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp} on each
 * tick of its {@link pt.unl.fct.di.novasys.protocols.app.timers.DisseminationTimer}.
 * The dissemination protocol wraps the payload in a
 * {@link pt.unl.fct.di.novasys.protocols.dissemination.messages.DisseminationMessage}
 * and forwards it to a configurable subset of current neighbours.
 */
public class DisseminationRequest extends ProtoRequest {
    /** Babel request type identifier. */
    public static final short REQUEST_ID = 203;
    private final Host sender;
    private final UUID msgId;
    private final byte[] msg;

    /**
     * Constructs a dissemination request.
     *
     * @param msgId  a freshly generated UUID that uniquely identifies this message and
     *               is used for duplicate suppression across the network.
     * @param sender the host originating the message (typically the local node).
     * @param msg    the serialised application payload to disseminate.
     */
    public DisseminationRequest(UUID msgId, Host sender, byte[] msg) {
        super(REQUEST_ID);
        this.msgId = msgId;
        this.sender = sender;
        this.msg = msg;
    }

    /**
     * Returns the original sender host.
     *
     * @return the host that originated this message.
     */
    public Host getSender() {
        return sender;
    }

    /**
     * Returns the unique message identifier.
     *
     * @return the UUID used to track and deduplicate this message across the network.
     */
    public UUID getMsgId() {
        return msgId;
    }

    /**
     * Returns the serialised application payload.
     *
     * @return the raw bytes to be wrapped in a
     *         {@link pt.unl.fct.di.novasys.protocols.dissemination.messages.DisseminationMessage}.
     */
    public byte[] getMsg() {
        return msg;
    }

    @Override
    public String toString() {
        return "DisseminationRequest{" +
               "sender=" + sender +
               ", msgId=" + msgId +
               ", msg=" + Hex.encodeHexString(msg) +
               '}';
    }
}