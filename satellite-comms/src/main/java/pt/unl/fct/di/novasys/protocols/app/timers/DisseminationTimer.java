package pt.unl.fct.di.novasys.protocols.app.timers;

import pt.unl.fct.di.novasys.babel.generic.ProtoTimer;

/**
 * Periodic Babel timer that drives satellite-state dissemination in
 * {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp}.
 *
 * <p>Fires at the interval configured by the {@code dissemination_interval} property
 * (default 3000 ms). On each firing the application protocol serialises the current
 * local {@link pt.unl.fct.di.novasys.protocols.app.state.SatelliteState} and injects it
 * into the dissemination layer via a
 * {@link pt.unl.fct.di.novasys.protocols.dissemination.requests.DisseminationRequest}.
 */
public class DisseminationTimer extends ProtoTimer {
    /** Babel timer type identifier for the dissemination periodic timer. */
    public static final short TIMER_ID = 301;

    public DisseminationTimer() {
        super(TIMER_ID);
    }

    @Override
    public ProtoTimer clone() {
        return this;
    }

    @Override
    public String toString() {
        return "DisseminationTimer{}";
    }
}