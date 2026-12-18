package pt.unl.fct.di.novasys;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import pt.unl.fct.di.novasys.protocols.dissemination.messages.DisseminationMessage;
import pt.unl.fct.di.novasys.protocols.membership.messages.SampleMessage;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static pt.unl.fct.di.novasys.links.manager.parser.HostsConfigParser.*;

class ProtocolTest {
    private static final String A = "127.0.0.1:12345";
    private static final String B = "127.0.0.1:12346";

    @Test
    void hostIndicesAgreeAcrossReplicas() {
        assertEquals(List.of(A, B), normalizeHosts(List.of(B, B), parseHost(A)));
        assertEquals(List.of(A, B), normalizeHosts(List.of(B, A), parseHost(B)));
    }

    @Test
    void missingPortIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> parseHost("127.0.0.1"));
    }

    @Test
    void sampleRoundTripPreservesPeers() throws IOException {
        var peers = Set.of(parseHost(A), parseHost(B));
        var buffer = Unpooled.buffer();
        try {
            SampleMessage.serializer.serialize(new SampleMessage(peers), buffer);
            assertEquals(peers, SampleMessage.serializer.deserialize(buffer).getSample());
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test
    void forwardingPreservesIdentityAndPayload() throws IOException {
        var id = UUID.randomUUID();
        byte[] body = {0, 12, -1};
        var msg = new DisseminationMessage(id, parseHost(A), (short) 42, body, 3);
        msg.incrementHopCount();
        var buffer = Unpooled.buffer();
        try {
            DisseminationMessage.serializer.serialize(msg, buffer);
            var decoded = DisseminationMessage.serializer.deserialize(buffer);
            assertEquals(id, decoded.getMid());
            assertEquals(parseHost(A), decoded.getSender());
            assertEquals(42, decoded.getToDeliver());
            assertEquals(4, decoded.getHopCount());
            assertArrayEquals(body, decoded.getContent());
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }
}
