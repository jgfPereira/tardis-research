package pt.unl.fct.di.novasys.protocols.membership.timers;

import pt.unl.fct.di.novasys.babel.generic.ProtoTimer;

/**
 * Periodic Babel timer that drives the gossip sampling loop in
 * {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}.
 *
 * <p>Fires at the interval configured by the {@code sample_timeout} property (default
 * 2000 ms). On each firing the membership protocol selects a random subset of current
 * neighbours and sends them a {@link pt.unl.fct.di.novasys.protocols.membership.messages.SampleMessage}.
 */
public class SampleTimer extends ProtoTimer {
    /** Babel timer type identifier for the gossip sample timer. */
    public static final short TIMER_ID = 112;

    public SampleTimer() {
        super(TIMER_ID);
    }

    @Override
    public ProtoTimer clone() {
        return this;
    }

    @Override
    public String toString() {
        return "SampleTimer{}";
    }
}