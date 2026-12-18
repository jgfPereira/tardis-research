package pt.unl.fct.di.novasys.protocols.membership.timers;

import pt.unl.fct.di.novasys.babel.generic.ProtoTimer;

/**
 * Periodic Babel timer that triggers stale-host eviction in
 * {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}.
 *
 * <p>Fires at the interval configured by the {@code ttl_timeout} property (default
 * 30000 ms). On each firing the membership protocol queries
 * {@link pt.unl.fct.di.novasys.protocols.membership.ttl.TTLManager#getStaleHosts()} and
 * removes from membership any host whose last-seen timestamp exceeds the configured
 * {@code ttl} window.
 */
public class TTLTimer extends ProtoTimer {
    /** Babel timer type identifier for the TTL eviction timer. */
    public static final short TIMER_ID = 113;

    public TTLTimer() {
        super(TIMER_ID);
    }

    @Override
    public ProtoTimer clone() {
        return this;
    }

    @Override
    public String toString() {
        return "TTLTimer{}";
    }
}