package pt.unl.fct.di.novasys.protocols.metrics;

import java.util.Locale;

public class ErrorMetricEntry {
    private final String localhost;
    private final String origin;
    private final long timestamp;
    private final double error;
    private final long propagationDelay;

    public ErrorMetricEntry(String localhost, String origin, long timestamp, double error, long propagationDelay) {
        this.localhost = localhost;
        this.origin = origin;
        this.timestamp = timestamp;
        this.error = error;
        this.propagationDelay = propagationDelay;
    }

    public String getLocalhost() {
        return localhost;
    }

    public String getOrigin() {
        return origin;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public double getError() {
        return error;
    }

    public long getPropagationDelay() {
        return propagationDelay;
    }

    public String toCSVLine() {
        return String.format(Locale.US, "%s,%s,%d,%f,%d", localhost, origin, timestamp, error, propagationDelay);
    }

    @Override
    public String toString() {
        return "ErrorMetricEntry{" +
               "localhost='" + localhost + '\'' +
               ", origin='" + origin + '\'' +
               ", timestamp=" + timestamp +
               ", error=" + error +
               ", propagationDelay=" + propagationDelay +
               '}';
    }
}