package pt.unl.fct.di.novasys.integration;

import org.hipparchus.ode.AbstractIntegrator;
import org.hipparchus.ode.nonstiff.AdamsBashforthIntegrator;
import org.hipparchus.ode.nonstiff.AdamsMoultonIntegrator;

/**
 * Factory utility for creating Hipparchus Adams-family ODE integrators used by the
 * {@link pt.unl.fct.di.novasys.orbit_propagation.AdamsBasedOrbitPropagation} propagator.
 *
 * <p>The factory dispatches to either {@code AdamsBashforthIntegrator} or
 * {@code AdamsMoultonIntegrator} based on the requested {@link AdamsAlgorithms} value.
 *
 * <p>This class is non-instantiable.
 */
public final class AdamsMethodsUtils {

    private AdamsMethodsUtils() {
    }

    /**
     * Creates a configured Adams-family ODE integrator for use with an Orekit numerical
     * propagator.
     *
     * @param identifier string key identifying the desired algorithm (case-insensitive);
     *                   must match one of the values in {@link AdamsAlgorithms}
     * @param numSteps   number of steps for the Adams method (order of the method)
     * @param minStep    minimum allowed integration step size (seconds)
     * @param maxStep    maximum allowed integration step size (seconds)
     * @param tolerances two-row tolerance matrix as produced by
     *                   {@link org.orekit.propagation.numerical.NumericalPropagator#tolerances};
     *                   {@code tolerances[0]} are absolute tolerances and
     *                   {@code tolerances[1]} are relative tolerances
     * @return a fully configured {@link AbstractIntegrator} instance
     * @throws NullPointerException if {@code identifier} is not a recognised Adams algorithm;
     *                              the process also exits with code&nbsp;1 after printing an error
     */
    public static AbstractIntegrator createIntegrator(String identifier, int numSteps, double minStep, double maxStep, double[][] tolerances) {
        final AdamsAlgorithms algorithm = AdamsAlgorithms.fromString(identifier);
        if (algorithm == null) {
            System.err.println("Invalid Adams-based integrator: " + identifier);
            System.exit(1);
        }
        return switch (algorithm) {
            case ADAMS_BASHFORTH ->
                    new AdamsBashforthIntegrator(numSteps, minStep, maxStep, tolerances[0], tolerances[1]);
            case ADAMS_MOULTON -> new AdamsMoultonIntegrator(numSteps, minStep, maxStep, tolerances[0], tolerances[1]);
        };
    }
}