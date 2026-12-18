package pt.unl.fct.di.novasys.clocks;

import org.apache.commons.net.ntp.NTPUDPClient;
import org.apache.commons.net.ntp.TimeInfo;

import java.net.InetAddress;
import java.time.Duration;

public final class NTPClock {
    private static final int CLIENT_TIMEOUT_SECONDS = 3;
    private static final String DEFAULT_NTP_SERVER = "pool.ntp.org";

    private NTPClock() {
    }

    public static long getCurrentTimeMillis(String ntpServerAddress) {
        try (final NTPUDPClient ntpClient = new NTPUDPClient()) {
            ntpClient.setDefaultTimeout(Duration.ofSeconds(CLIENT_TIMEOUT_SECONDS));
            final InetAddress ntpServer = InetAddress.getByName(ntpServerAddress);
            final TimeInfo info = ntpClient.getTime(ntpServer);
            info.computeDetails();
            final Long offset = info.getOffset();
            long now = System.currentTimeMillis();
            if (offset != null) {
                now += offset;
            }
            return now;
        } catch (Exception e) {
            System.err.println("Failed to get NTP time: " + e.getMessage());
            return System.currentTimeMillis();
        }
    }

    public static long getCurrentTimeMillis() {
        return getCurrentTimeMillis(DEFAULT_NTP_SERVER);
    }
}