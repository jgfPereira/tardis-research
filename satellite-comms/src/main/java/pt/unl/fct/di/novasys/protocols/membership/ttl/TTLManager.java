package pt.unl.fct.di.novasys.protocols.membership.ttl;

import pt.unl.fct.di.novasys.network.data.Host;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Time-to-live tracker for satellite membership entries.
 *
 * <p>Records the last wall-clock time at which each peer was observed (via a received
 * {@link pt.unl.fct.di.novasys.protocols.membership.messages.SampleMessage} or an
 * established outbound connection), and identifies hosts that have exceeded the
 * configured inactivity threshold. The membership protocol uses this class to evict
 * peers that have gone silent, which is particularly important in satellite networks
 * where inter-satellite links are intermittent by nature.
 */
public class TTLManager {
    private final Map<Host, Long> lastSeenMap;
    private final long ttl;
    private final int ttlTimeout;

    /**
     * Constructs a TTL manager with the given inactivity threshold and check interval.
     *
     * @param ttl        inactivity duration in milliseconds after which a host is
     *                   considered stale.
     * @param ttlTimeout the period in milliseconds at which the membership protocol
     *                   schedules its {@link pt.unl.fct.di.novasys.protocols.membership.timers.TTLTimer}.
     */
    public TTLManager(long ttl, int ttlTimeout) {
        this.lastSeenMap = new HashMap<>();
        this.ttl = ttl;
        this.ttlTimeout = ttlTimeout;
    }

    /**
     * Returns the configured inactivity threshold.
     *
     * @return the TTL duration in milliseconds; hosts silent for longer than this are
     *         considered stale.
     */
    public long getTTL() {
        return ttl;
    }

    /**
     * Returns the check interval at which the TTL timer should be scheduled.
     *
     * @return the timer period in milliseconds.
     */
    public int getTTLTimeout() {
        return ttlTimeout;
    }

    /**
     * Records that {@code host} was seen at the current wall-clock time.
     *
     * <p>Should be called whenever a message is received from, or a connection is
     * established with, the given host.
     *
     * @param host the peer that was observed.
     */
    public void updateLastSeen(Host host) {
        lastSeenMap.put(host, System.currentTimeMillis());
    }

    /**
     * Returns the set of hosts whose last-seen timestamp has exceeded the TTL threshold.
     *
     * @return a set of stale hosts; may be empty if all tracked hosts are still active.
     */
    public Set<Host> getStaleHosts() {
        final long now = System.currentTimeMillis();
        final Set<Host> stale = new HashSet<>();
        for (final Map.Entry<Host, Long> entry : lastSeenMap.entrySet()) {
            if ((now - entry.getValue()) > ttl) {
                stale.add(entry.getKey());
            }
        }
        return stale;
    }

    /**
     * Removes the tracking entry for the given host, typically after it has been evicted
     * from membership.
     *
     * @param host the host whose tracking entry should be deleted.
     */
    public void remove(Host host) {
        lastSeenMap.remove(host);
    }
}