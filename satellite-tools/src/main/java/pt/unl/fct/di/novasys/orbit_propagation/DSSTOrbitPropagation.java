package pt.unl.fct.di.novasys.orbit_propagation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.ode.ODEIntegrator;
import org.hipparchus.ode.nonstiff.DormandPrince54Integrator;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.KeplerianOrbit;
import org.orekit.orbits.OrbitType;
import org.orekit.orbits.PositionAngleType;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.numerical.NumericalPropagator;
import org.orekit.propagation.semianalytical.dsst.DSSTPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class DSSTOrbitPropagation implements IOrbitPropagation {
    private static final double MU = Constants.EIGEN5C_EARTH_MU; // earth's gravitational parameter (m^3/s^2)
    private static final String GEOPHYSICAL_DATA_PATH_PROP = "geophysical_data_path";
    private static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";
    private static final String INITIAL_YEAR_PROP = "dsst_initial_year";
    private static final String INITIAL_YEAR_DEFAULT = "2025";
    private static final String INITIAL_MONTH_PROP = "dsst_initial_month";
    private static final String INITIAL_MONTH_DEFAULT = "1";
    private static final String INITIAL_DAY_PROP = "dsst_initial_day";
    private static final String INITIAL_DAY_DEFAULT = "1";
    private static final String INITIAL_HOUR_PROP = "dsst_initial_hour";
    private static final String INITIAL_HOUR_DEFAULT = "0";
    private static final String INITIAL_MINUTE_PROP = "dsst_initial_minute";
    private static final String INITIAL_MINUTE_DEFAULT = "0";
    private static final String INITIAL_SECOND_PROP = "dsst_initial_second";
    private static final String INITIAL_SECOND_DEFAULT = "0.0";
    private static final String SEMI_MAJOR_AXIS_PROP = "dsst_semi_major_axis";
    private static final String SEMI_MAJOR_AXIS_DEFAULT = "7000e3";
    private static final String ECCENTRICITY_PROP = "dsst_eccentricity";
    private static final String ECCENTRICITY_DEFAULT = "0.01";
    private static final String INCLINATION_PROP = "dsst_inclination";
    private static final String INCLINATION_DEFAULT = "45";
    private static final String OMEGA_PROP = "dsst_omega";
    private static final String OMEGA_DEFAULT = "30";
    private static final String RAAN_PROP = "dsst_raan";
    private static final String RAAN_DEFAULT = "60";
    private static final String ANOMALY_PROP = "dsst_anomaly";
    private static final String ANOMALY_DEFAULT = "0";
    private static final String ORBIT_RESULTS_PATH_PROP = "orbit_results_path";
    private static final String ORBIT_RESULTS_PATH_DEFAULT = "./orbit_data.csv";
    private static final String PROPAGATION_DURATION_PROP = "propagation_duration";
    private static final String PROPAGATION_DURATION_DEFAULT = "6000";
    private static final String PROPAGATION_TIME_STEP_PROP = "propagation_time_step";
    private static final String PROPAGATION_TIME_STEP_DEFAULT = "10";
    private static final String INTEGRATION_MIN_STEP_PROP = "dsst_integration_min_step";
    private static final String INTEGRATION_MIN_STEP_DEFAULT = "0.001";
    private static final String INTEGRATION_MAX_STEP_PROP = "dsst_integration_max_step";
    private static final String INTEGRATION_MAX_STEP_DEFAULT = "500.0";
    private static final String POSITION_TOLERANCE_PROP = "dsst_position_tolerance";
    private static final String POSITION_TOLERANCE_DEFAULT = "1.0";
    private static final Lock INITIALIZATION_LOCK = new ReentrantLock();
    private static boolean isGeophysicalDataInitialized = false;
    private final Frame inertialFrame;
    private final AbsoluteDate initialDate;
    private final DSSTPropagator propagator;
    private final String orbitResultsPath;
    private final int propagationTimeStep;
    private final int propagationDuration;
    private final double minStep;
    private final double maxStep;
    private final double positionTolerance;

    public DSSTOrbitPropagation(Properties props) {
        inertialFrame = FramesFactory.getEME2000();

        final int initialYear = Integer.parseInt(props.getProperty(INITIAL_YEAR_PROP, INITIAL_YEAR_DEFAULT));
        final int initialMonth = Integer.parseInt(props.getProperty(INITIAL_MONTH_PROP, INITIAL_MONTH_DEFAULT));
        final int initialDay = Integer.parseInt(props.getProperty(INITIAL_DAY_PROP, INITIAL_DAY_DEFAULT));
        final int initialHour = Integer.parseInt(props.getProperty(INITIAL_HOUR_PROP, INITIAL_HOUR_DEFAULT));
        final int initialMinute = Integer.parseInt(props.getProperty(INITIAL_MINUTE_PROP, INITIAL_MINUTE_DEFAULT));
        final double initialSecond = Double.parseDouble(props.getProperty(INITIAL_SECOND_PROP, INITIAL_SECOND_DEFAULT));
        initialDate = new AbsoluteDate(initialYear, initialMonth, initialDay, initialHour, initialMinute, initialSecond, TimeScalesFactory.getUTC());

        final double semiMajorAxis = Double.parseDouble(props.getProperty(SEMI_MAJOR_AXIS_PROP, SEMI_MAJOR_AXIS_DEFAULT));
        final double eccentricity = Double.parseDouble(props.getProperty(ECCENTRICITY_PROP, ECCENTRICITY_DEFAULT));
        final double inclination = Math.toRadians(Double.parseDouble(props.getProperty(INCLINATION_PROP, INCLINATION_DEFAULT)));
        final double omega = Math.toRadians(Double.parseDouble(props.getProperty(OMEGA_PROP, OMEGA_DEFAULT)));
        final double raan = Math.toRadians(Double.parseDouble(props.getProperty(RAAN_PROP, RAAN_DEFAULT)));
        final double anomaly = Math.toRadians(Double.parseDouble(props.getProperty(ANOMALY_PROP, ANOMALY_DEFAULT)));
        final KeplerianOrbit initialOrbit = new KeplerianOrbit(semiMajorAxis, eccentricity, inclination, omega, raan, anomaly, PositionAngleType.TRUE, inertialFrame, initialDate, MU);

        minStep = Double.parseDouble(props.getProperty(INTEGRATION_MIN_STEP_PROP, INTEGRATION_MIN_STEP_DEFAULT));
        maxStep = Double.parseDouble(props.getProperty(INTEGRATION_MAX_STEP_PROP, INTEGRATION_MAX_STEP_DEFAULT));
        positionTolerance = Double.parseDouble(props.getProperty(POSITION_TOLERANCE_PROP, POSITION_TOLERANCE_DEFAULT));
        final double[][] tolerances = NumericalPropagator.tolerances(positionTolerance, initialOrbit, OrbitType.CARTESIAN);
        final ODEIntegrator integrator = new DormandPrince54Integrator(minStep, maxStep, tolerances[0], tolerances[1]);
        integrator.addStepHandler(odeStateInterpolator -> {
        });
        propagator = new DSSTPropagator(integrator);
        propagator.setInitialState(new SpacecraftState(initialOrbit));

        orbitResultsPath = props.getProperty(ORBIT_RESULTS_PATH_PROP, ORBIT_RESULTS_PATH_DEFAULT);
        propagationDuration = Integer.parseInt(props.getProperty(PROPAGATION_DURATION_PROP, PROPAGATION_DURATION_DEFAULT));
        propagationTimeStep = Integer.parseInt(props.getProperty(PROPAGATION_TIME_STEP_PROP, PROPAGATION_TIME_STEP_DEFAULT));
    }

    public static void initializeGeophysicalData(Properties props) {
        INITIALIZATION_LOCK.lock();
        try {
            if (!isGeophysicalDataInitialized) {
                new DirectoryDataLoader(props.getProperty(GEOPHYSICAL_DATA_PATH_PROP, GEOPHYSICAL_DATA_PATH_DEFAULT)).loadData();
                isGeophysicalDataInitialized = true;
            }
        } finally {
            INITIALIZATION_LOCK.unlock();
        }
    }

    @Override
    public void propagateOrbitToFile() {
        try (final FileWriter fileWriter = new FileWriter(orbitResultsPath)) {
            fileWriter.write("Time,X,Y,Z\n");
            for (int t = 0; t <= propagationDuration; t += propagationTimeStep) {
                final AbsoluteDate currentDate = initialDate.shiftedBy(t);
                final SpacecraftState state = propagator.propagate(currentDate);
                final double x = state.getPVCoordinates().getPosition().getX();
                final double y = state.getPVCoordinates().getPosition().getY();
                final double z = state.getPVCoordinates().getPosition().getZ();
                fileWriter.write(t + "," + x + "," + y + "," + z + "\n");
            }
            System.out.println("Orbit data saved to '" + orbitResultsPath + "' successfully!");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public List<Vector3D> propagateOrbit() {
        final List<Vector3D> orbitData = new ArrayList<>();
        for (int t = 0; t <= propagationDuration; t += propagationTimeStep) {
            final AbsoluteDate currentDate = initialDate.shiftedBy(t);
            final SpacecraftState state = propagator.propagate(currentDate);
            orbitData.add(state.getPVCoordinates().getPosition());
        }
        return orbitData;
    }
}