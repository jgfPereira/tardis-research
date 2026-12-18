package pt.unl.fct.di.novasys.protocols.app.timers;

import pt.unl.fct.di.novasys.babel.generic.ProtoTimer;

/**
 * One-shot Babel timer that fires after the cooldown period in
 * {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp}.
 *
 * <p>When triggered, the application protocol exports all accumulated metrics to CSV
 * files and calls {@link System#exit(int)} to terminate the process. The cooldown window
 * allows in-flight messages that were transmitted before the
 * {@link StopTimer} fired to arrive and be recorded.
 */
public class ExitTimer extends ProtoTimer {
    /** Babel timer type identifier for the exit/shutdown timer. */
    public static final short TIMER_ID = 302;

    public ExitTimer() {
        super(TIMER_ID);
    }

    @Override
    public ProtoTimer clone() {
        return this;
    }

    @Override
    public String toString() {
        return "ExitTimer{}";
    }
}