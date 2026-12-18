package pt.unl.fct.di.novasys.protocols.metrics;

import pt.unl.fct.di.novasys.protocols.app.state.SwarmData;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class MetricsCollector {
    private static final String FILENAME_REGEX = "[^a-zA-Z0-9.-]";
    private static final String FILENAME_REPLACEMENT = "_";
    private static final String MESSAGE_METRICS_FILENAME_FORMAT = "/message_metrics_%s.csv";
    private static final String STATE_METRICS_FILENAME_FORMAT = "/state_metrics_%s.csv";
    private static final String ERROR_METRICS_FILENAME_FORMAT = "/error_metrics_%s.csv";
    private static final String MESSAGE_METRICS_CSV_HEADER = "localhost,direction,msgId,origin,timestamp,hopCount";
    private static final String ERROR_METRICS_CSV_HEADER = "localhost,origin,timestamp,error,propagationDelay";
    private static final int SENT_MESSAGE_HOP_COUNT = 0;
    private final List<MessageMetricEntry> messageMetrics;
    private final List<ErrorMetricEntry> errorMetrics;
    private final String localhost;
    private final String metricsPath;

    public MetricsCollector(String localhost, String metricsPath) {
        this.localhost = localhost;
        this.messageMetrics = new ArrayList<>();
        this.errorMetrics = new ArrayList<>();
        this.metricsPath = metricsPath;
    }

    public String getMetricsPath() {
        return metricsPath;
    }

    public void logSent(UUID msgId, String origin, long timestamp) {
        messageMetrics.add(new MessageMetricEntry(msgId, origin, timestamp, localhost, MessageDirection.SENT, SENT_MESSAGE_HOP_COUNT));
    }

    public void logReceived(UUID msgId, String origin, long timestamp, int hopCount) {
        messageMetrics.add(new MessageMetricEntry(msgId, origin, timestamp, localhost, MessageDirection.RECEIVED, hopCount));
    }

    public void logError(String origin, long timestamp, double error, long propagationDelay) {
        errorMetrics.add(new ErrorMetricEntry(localhost, origin, timestamp, error, propagationDelay));
    }

    public void exportMessageMetricsToFile() throws IOException {
        final File dir = new File(metricsPath);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Failed to create output directory: " + metricsPath);
        }
        final String filename = metricsPath + String.format(MESSAGE_METRICS_FILENAME_FORMAT, localhost.replaceAll(FILENAME_REGEX, FILENAME_REPLACEMENT));
        try (final PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println(MESSAGE_METRICS_CSV_HEADER);
            for (final MessageMetricEntry entry : messageMetrics) {
                writer.println(entry.toCSVLine());
            }
        }
    }

    public void exportStateMetricsToFile(SwarmData swarmData) throws IOException {
        final File dir = new File(metricsPath);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Failed to create output directory: " + metricsPath);
        }
        final String filename = metricsPath + String.format(STATE_METRICS_FILENAME_FORMAT, localhost.replaceAll(FILENAME_REGEX, FILENAME_REPLACEMENT));
        final String csvData = swarmData.exportAsCSV(localhost);
        try (final PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println(csvData);
        }
    }

    public void exportErrorMetricsToFile() throws IOException {
        final File dir = new File(metricsPath);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Failed to create output directory: " + metricsPath);
        }
        final String filename = metricsPath + String.format(ERROR_METRICS_FILENAME_FORMAT, localhost.replaceAll(FILENAME_REGEX, FILENAME_REPLACEMENT));
        try (final PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println(ERROR_METRICS_CSV_HEADER);
            for (final ErrorMetricEntry entry : errorMetrics) {
                writer.println(entry.toCSVLine());
            }
        }
    }
}