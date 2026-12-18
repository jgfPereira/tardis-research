package pt.unl.fct.di.novasys.integration;

import org.hipparchus.ode.AbstractIntegrator;
import org.hipparchus.ode.nonstiff.*;

public final class RungeKuttaMethodsUtils {

    private RungeKuttaMethodsUtils() {
    }

    private static boolean isValidIntegrator(String identifier) {
        return RungeKuttaAlgorithms.fromString(identifier) != null;
    }

    public static AbstractIntegrator createIntegrator(String identifier, double minStep, double maxStep, double[][] tolerances) {
        final RungeKuttaAlgorithms algorithm = RungeKuttaAlgorithms.fromString(identifier);
        if (algorithm == null) {
            System.err.println("Invalid Runge-Kutta integrator: " + identifier);
            System.exit(1);
        }
        return switch (algorithm) {
            case RK4 -> new ClassicalRungeKuttaIntegrator(minStep);
            case RK38 -> new ThreeEighthesIntegrator(minStep);
            case DP54 -> new DormandPrince54Integrator(minStep, maxStep, tolerances[0], tolerances[1]);
            case DP853 -> new DormandPrince853Integrator(minStep, maxStep, tolerances[0], tolerances[1]);
            case HH54 -> new HighamHall54Integrator(minStep, maxStep, tolerances[0], tolerances[1]);
            case EULER -> new EulerIntegrator(minStep);
            case GILL -> new GillIntegrator(minStep);
            case MIDPOINT -> new MidpointIntegrator(minStep);
            case LUTHER -> new LutherIntegrator(minStep);
        };
    }
}