package pt.unl.fct.di.novasys.protocols.app.timers;

import pt.unl.fct.di.novasys.babel.generic.ProtoTimer;

/**
 * One-shot Babel timer that marks the beginning of the experiment run in
 * {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp}.
 *
 * <p>Fires either after the {@code prepare_time} delay or at an absolute
 * NTP-synchronised timestamp ({@code start_time}). On firing the application
 * protocol activates the periodic {@link DisseminationTimer} and schedules the
 * {@link StopTimer}.
 */
public class StartTimer extends ProtoTimer {
    /** Babel timer type identifier for the experiment-start one-shot timer. */
    public static final short TIMER_ID = 303;

    public StartTimer() {
        super(TIMER_ID);
    }

    @Override
    public ProtoTimer clone() {
        return this;
    }

    @Override
    public String toString() {
        return "StartTimer{}";
    }
}