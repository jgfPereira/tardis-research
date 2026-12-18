package pt.unl.fct.di.novasys.protocols.app.timers;

import pt.unl.fct.di.novasys.babel.generic.ProtoTimer;

/**
 * One-shot Babel timer that stops the dissemination phase in
 * {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp}.
 *
 * <p>Fires after the {@code run_time} seconds have elapsed from the experiment start.
 * On firing the application protocol cancels the {@link DisseminationTimer} and
 * schedules the {@link ExitTimer} for after the cooldown period.
 */
public class StopTimer extends ProtoTimer {
    /** Babel timer type identifier for the experiment-stop one-shot timer. */
    public static final short TIMER_ID = 304;

    public StopTimer() {
        super(TIMER_ID);
    }

    @Override
    public ProtoTimer clone() {
        return this;
    }

    @Override
    public String toString() {
        return "StopTimer{}";
    }
}