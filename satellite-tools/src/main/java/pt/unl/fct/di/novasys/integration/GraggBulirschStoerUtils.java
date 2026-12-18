package pt.unl.fct.di.novasys.integration;

import org.hipparchus.ode.nonstiff.GraggBulirschStoerIntegrator;

import java.util.Properties;

/**
 * Factory utility for creating and configuring a
 * {@link org.hipparchus.ode.nonstiff.GraggBulirschStoerIntegrator} (GBS) ODE integrator
 * used by
 * {@link pt.unl.fct.di.novasys.orbit_propagation.GraggBulirschStoerOrbitPropagation}.
 *
 * <p>All tuning parameters are read from a {@link java.util.Properties} object using the
 * {@code gbs_*} key prefix.  Defaults are tuned for typical LEO orbit propagation.
 *
 * <p>Key configuration properties:
 * <ul>
 *   <li>{@code gbs_step_size_control1..4} — step-size safety and scaling factors</li>
 *   <li>{@code gbs_use_interpolation_error} / {@code gbs_interpolation_order} — dense
 *       output error control</li>
 *   <li>{@code gbs_max_order} / {@code gbs_order_control1..2} — extrapolation order
 *       management</li>
 *   <li>{@code gbs_perform_stability_check} / {@code gbs_max_num_iter} /
 *       {@code gbs_max_num_checks} / {@code gbs_step_size_reduction_factor} — numerical
 *       stability monitoring</li>
 * </ul>
 *
 * <p>This class is non-instantiable.
 */
public final class GraggBulirschStoerUtils {
    private static final String STEP_SIZE_CONTROL1_PROP = "gbs_step_size_control1";
    private static final String STEP_SIZE_CONTROL1_DEFAULT = "0.65";
    private static final String STEP_SIZE_CONTROL2_PROP = "gbs_step_size_control2";
    private static final String STEP_SIZE_CONTROL2_DEFAULT = "0.94";
    private static final String STEP_SIZE_CONTROL3_PROP = "gbs_step_size_control3";
    private static final String STEP_SIZE_CONTROL3_DEFAULT = "0.02";
    private static final String STEP_SIZE_CONTROL4_PROP = "gbs_step_size_control4";
    private static final String STEP_SIZE_CONTROL4_DEFAULT = "4.0";
    private static final String USE_INTERPOLATION_ERROR_PROP = "gbs_use_interpolation_error";
    private static final String USE_INTERPOLATION_ERROR_DEFAULT = "true";
    private static final String INTERPOLATION_ORDER_PROP = "gbs_interpolation_order";
    private static final String INTERPOLATION_ORDER_DEFAULT = "4";
    private static final String MAX_ORDER_PROP = "gbs_max_order";
    private static final String MAX_ORDER_DEFAULT = "18";
    private static final String ORDER_CONTROL1_PROP = "gbs_order_control1";
    private static final String ORDER_CONTROL1_DEFAULT = "0.8";
    private static final String ORDER_CONTROL2_PROP = "gbs_order_control2";
    private static final String ORDER_CONTROL2_DEFAULT = "0.9";
    private static final String PERFORM_STABILITY_CHECK_PROP = "gbs_perform_stability_check";
    private static final String PERFORM_STABILITY_CHECK_DEFAULT = "true";
    private static final String MAX_NUM_ITERATION_PROP = "gbs_max_num_iter";
    private static final String MAX_NUM_ITERATION_DEFAULT = "2";
    private static final String MAX_NUM_CHECKS_PROP = "gbs_max_num_checks";
    private static final String MAX_NUM_CHECKS_DEFAULT = "1";
    private static final String STEP_SIZE_REDUCTION_FACTOR_PROP = "gbs_step_size_reduction_factor";
    private static final String STEP_SIZE_REDUCTION_FACTOR_DEFAULT = "0.5";

    private GraggBulirschStoerUtils() {
    }

    /**
     * Reads GBS tuning parameters from {@code props} and constructs a fully configured
     * {@link org.hipparchus.ode.nonstiff.GraggBulirschStoerIntegrator}.
     *
     * @param props      property set containing optional {@code gbs_*} keys; missing keys
     *                   fall back to the built-in defaults
     * @param minStep    minimum allowed integration step size (seconds)
     * @param maxStep    maximum allowed integration step size (seconds)
     * @param tolerances two-row tolerance matrix ({@code [0]} absolute, {@code [1]}
     *                   relative) as produced by
     *                   {@link org.orekit.propagation.numerical.NumericalPropagator#tolerances}
     * @return a fully configured {@link org.hipparchus.ode.nonstiff.GraggBulirschStoerIntegrator}
     */
    public static GraggBulirschStoerIntegrator createIntegrator(Properties props, double minStep, double maxStep, double[][] tolerances) {
        final double stepSizeControl1 = Double.parseDouble(props.getProperty(STEP_SIZE_CONTROL1_PROP, STEP_SIZE_CONTROL1_DEFAULT));
        final double stepSizeControl2 = Double.parseDouble(props.getProperty(STEP_SIZE_CONTROL2_PROP, STEP_SIZE_CONTROL2_DEFAULT));
        final double stepSizeControl3 = Double.parseDouble(props.getProperty(STEP_SIZE_CONTROL3_PROP, STEP_SIZE_CONTROL3_DEFAULT));
        final double stepSizeControl4 = Double.parseDouble(props.getProperty(STEP_SIZE_CONTROL4_PROP, STEP_SIZE_CONTROL4_DEFAULT));

        final boolean useInterpolationError = Boolean.parseBoolean(props.getProperty(USE_INTERPOLATION_ERROR_PROP, USE_INTERPOLATION_ERROR_DEFAULT));
        final int interpolationOrder = Integer.parseInt(props.getProperty(INTERPOLATION_ORDER_PROP, INTERPOLATION_ORDER_DEFAULT));

        final int maxOrder = Integer.parseInt(props.getProperty(MAX_ORDER_PROP, MAX_ORDER_DEFAULT));
        final double orderControl1 = Double.parseDouble(props.getProperty(ORDER_CONTROL1_PROP, ORDER_CONTROL1_DEFAULT));
        final double orderControl2 = Double.parseDouble(props.getProperty(ORDER_CONTROL2_PROP, ORDER_CONTROL2_DEFAULT));

        final boolean performStabilityCheck = Boolean.parseBoolean(props.getProperty(PERFORM_STABILITY_CHECK_PROP, PERFORM_STABILITY_CHECK_DEFAULT));
        final int maxNumIter = Integer.parseInt(props.getProperty(MAX_NUM_ITERATION_PROP, MAX_NUM_ITERATION_DEFAULT));
        final int maxNumChecks = Integer.parseInt(props.getProperty(MAX_NUM_CHECKS_PROP, MAX_NUM_CHECKS_DEFAULT));
        final double stepSizeReductionFactor = Double.parseDouble(props.getProperty(STEP_SIZE_REDUCTION_FACTOR_PROP, STEP_SIZE_REDUCTION_FACTOR_DEFAULT));

        final GraggBulirschStoerIntegrator integrator = new GraggBulirschStoerIntegrator(minStep, maxStep, tolerances[0], tolerances[1]);
        integrator.setControlFactors(stepSizeControl1, stepSizeControl2, stepSizeControl3, stepSizeControl4);
        integrator.setInterpolationControl(useInterpolationError, interpolationOrder);
        integrator.setOrderControl(maxOrder, orderControl1, orderControl2);
        integrator.setStabilityCheck(performStabilityCheck, maxNumIter, maxNumChecks, stepSizeReductionFactor);
        return integrator;
    }
}