package pt.unl.fct.di.novasys.protocols.metrics;

import java.util.UUID;

public class MessageMetricEntry {
    private final UUID msgId;
    private final String origin;
    private final long timestamp;
    private final MessageDirection direction;
    private final String localhost;
    private final int hopCount;

    public MessageMetricEntry(UUID msgId, String origin, long timestamp, String localhost, MessageDirection direction, int hopCount) {
        this.msgId = msgId;
        this.origin = origin;
        this.timestamp = timestamp;
        this.localhost = localhost;
        this.direction = direction;
        this.hopCount = hopCount;
    }

    public UUID getMsgId() {
        return msgId;
    }

    public String getOrigin() {
        return origin;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getLocalhost() {
        return localhost;
    }

    public MessageDirection getDirection() {
        return direction;
    }

    public int getHopCount() {
        return hopCount;
    }

    public String toCSVLine() {
        return String.format("%s,%s,%s,%s,%d,%d", localhost, direction.name(), msgId, origin, timestamp, hopCount);
    }

    @Override
    public String toString() {
        return "MessageMetricEntry{" +
               "msgId=" + msgId +
               ", origin='" + origin + '\'' +
               ", timestamp=" + timestamp +
               ", direction=" + direction +
               ", localhost='" + localhost + '\'' +
               ", hopCount=" + hopCount +
               '}';
    }
}