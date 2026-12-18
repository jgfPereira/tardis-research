package pt.unl.fct.di.novasys.orbit_propagation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.ode.AbstractIntegrator;
import org.orekit.bodies.CelestialBody;
import org.orekit.bodies.CelestialBodyFactory;
import org.orekit.bodies.OneAxisEllipsoid;
import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.forces.drag.DragForce;
import org.orekit.forces.drag.IsotropicDrag;
import org.orekit.forces.gravity.HolmesFeatherstoneAttractionModel;
import org.orekit.forces.gravity.ThirdBodyAttraction;
import org.orekit.forces.gravity.potential.GravityFieldFactory;
import org.orekit.forces.gravity.potential.NormalizedSphericalHarmonicsProvider;
import org.orekit.forces.radiation.IsotropicRadiationSingleCoefficient;
import org.orekit.forces.radiation.SolarRadiationPressure;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.models.earth.atmosphere.NRLMSISE00;
import org.orekit.models.earth.atmosphere.data.MarshallSolarActivityFutureEstimation;
import org.orekit.models.earth.atmosphere.data.MarshallSolarActivityFutureEstimationLoader;
import org.orekit.orbits.CartesianOrbit;
import org.orekit.orbits.Orbit;
import org.orekit.orbits.OrbitType;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.numerical.NumericalPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.PVCoordinates;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;
import pt.unl.fct.di.novasys.integration.AdamsMethodsUtils;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class AdamsBasedOrbitPropagation implements IOrbitPropagation {
    private static final String GEOPHYSICAL_DATA_PATH_PROP = "geophysical_data_path";
    private static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";
    private static final String INTEGRATION_ALGORITHM_PROP = "adams_algorithm";
    private static final String INTEGRATION_ALGORITHM_DEFAULT = "adams-bashforth";
    private static final String INITIAL_YEAR_PROP = "adams_initial_year";
    private static final String INITIAL_YEAR_DEFAULT = "2025";
    private static final String INITIAL_MONTH_PROP = "adams_initial_month";
    private static final String INITIAL_MONTH_DEFAULT = "1";
    private static final String INITIAL_DAY_PROP = "adams_initial_day";
    private static final String INITIAL_DAY_DEFAULT = "1";
    private static final String INITIAL_HOUR_PROP = "adams_initial_hour";
    private static final String INITIAL_HOUR_DEFAULT = "0";
    private static final String INITIAL_MINUTE_PROP = "adams_initial_minute";
    private static final String INITIAL_MINUTE_DEFAULT = "0";
    private static final String INITIAL_SECOND_PROP = "adams_initial_second";
    private static final String INITIAL_SECOND_DEFAULT = "0.0";
    private static final String ORBIT_RESULTS_PATH_PROP = "orbit_results_path";
    private static final String ORBIT_RESULTS_PATH_DEFAULT = "./orbit_data.csv";
    private static final String PROPAGATION_DURATION_PROP = "propagation_duration";
    private static final String PROPAGATION_DURATION_DEFAULT = "6000";
    private static final String INITIAL_POSITION_X_PROP = "adams_initial_position_x";
    private static final String INITIAL_POSITION_X_DEFAULT = "7000e3";
    private static final String INITIAL_POSITION_Y_PROP = "adams_initial_position_y";
    private static final String INITIAL_POSITION_Y_DEFAULT = "0";
    private static final String INITIAL_POSITION_Z_PROP = "adams_initial_position_z";
    private static final String INITIAL_POSITION_Z_DEFAULT = "0";
    private static final String INITIAL_VELOCITY_X_PROP = "adams_initial_velocity_x";
    private static final String INITIAL_VELOCITY_X_DEFAULT = "0";
    private static final String INITIAL_VELOCITY_Y_PROP = "adams_initial_velocity_y";
    private static final String INITIAL_VELOCITY_Y_DEFAULT = "7.5e3";
    private static final String INITIAL_VELOCITY_Z_PROP = "adams_initial_velocity_z";
    private static final String INITIAL_VELOCITY_Z_DEFAULT = "0";
    private static final String PROPAGATION_TIME_STEP_PROP = "propagation_time_step";
    private static final String PROPAGATION_TIME_STEP_DEFAULT = "10";
    private static final String INTEGRATION_NUM_STEPS_PROP = "adams_integration_num_steps";
    private static final String INTEGRATION_NUM_STEPS_DEFAULT = "4";
    private static final String INTEGRATION_MIN_STEP_PROP = "adams_integration_min_step";
    private static final String INTEGRATION_MIN_STEP_DEFAULT = "0.001";
    private static final String INTEGRATION_MAX_STEP_PROP = "adams_integration_max_step";
    private static final String INTEGRATION_MAX_STEP_DEFAULT = "500.0";
    private static final String POSITION_TOLERANCE_PROP = "adams_position_tolerance";
    private static final String POSITION_TOLERANCE_DEFAULT = "1.0";
    private static final String GRAVITY_FIELD_DEGREE_PROP = "adams_gravity_field_degree";
    private static final String GRAVITY_FIELD_DEGREE_DEFAULT = "20";
    private static final String GRAVITY_FIELD_ORDER_PROP = "adams_gravity_field_order";
    private static final String GRAVITY_FIELD_ORDER_DEFAULT = "20";
    private static final String DRAG_COEFF_PROP = "adams_drag_coeff";
    private static final String DRAG_COEFF_DEFAULT = "2.2";
    private static final String CROSS_SECTION_DRAG_PROP = "adams_cross_section_drag";
    private static final String CROSS_SECTION_DRAG_DEFAULT = "10.0";
    private static final String CROSS_SECTION_RADIATION_PROP = "adams_cross_section_radiation";
    private static final String CROSS_SECTION_RADIATION_DEFAULT = "20.0";
    private static final String RADIATION_REFLECTIVITY_PROP = "adams_radiation_reflectivity";
    private static final String RADIATION_REFLECTIVITY_DEFAULT = "1.3";
    private static final Lock INITIALIZATION_LOCK = new ReentrantLock();
    private static boolean isGeophysicalDataInitialized = false;
    private final Frame inertialFrame;
    private final AbsoluteDate initialDate;
    private final NumericalPropagator propagator;
    private final String orbitResultsPath;
    private final int propagationTimeStep;
    private final int propagationDuration;
    private final Orbit initialOrbit;
    private final int numSteps;
    private final double minStep;
    private final double maxStep;
    private final double positionTolerance;
    private final int gravityFieldDegree;
    private final int gravityFieldOrder;
    private final double dragCoeff;
    private final double crossSectionDrag;
    private final double crossSectionRadiation;
    private final double radiationReflectivity;

    public AdamsBasedOrbitPropagation(Properties props) {
        inertialFrame = FramesFactory.getEME2000();

        final String integrationAlgorithm = props.getProperty(INTEGRATION_ALGORITHM_PROP, INTEGRATION_ALGORITHM_DEFAULT);

        final int initialYear = Integer.parseInt(props.getProperty(INITIAL_YEAR_PROP, INITIAL_YEAR_DEFAULT));
        final int initialMonth = Integer.parseInt(props.getProperty(INITIAL_MONTH_PROP, INITIAL_MONTH_DEFAULT));
        final int initialDay = Integer.parseInt(props.getProperty(INITIAL_DAY_PROP, INITIAL_DAY_DEFAULT));
        final int initialHour = Integer.parseInt(props.getProperty(INITIAL_HOUR_PROP, INITIAL_HOUR_DEFAULT));
        final int initialMinute = Integer.parseInt(props.getProperty(INITIAL_MINUTE_PROP, INITIAL_MINUTE_DEFAULT));
        final double initialSecond = Double.parseDouble(props.getProperty(INITIAL_SECOND_PROP, INITIAL_SECOND_DEFAULT));
        initialDate = new AbsoluteDate(initialYear, initialMonth, initialDay, initialHour, initialMinute, initialSecond, TimeScalesFactory.getUTC());

        final double initialPositionX = Double.parseDouble(props.getProperty(INITIAL_POSITION_X_PROP, INITIAL_POSITION_X_DEFAULT));
        final double initialPositionY = Double.parseDouble(props.getProperty(INITIAL_POSITION_Y_PROP, INITIAL_POSITION_Y_DEFAULT));
        final double initialPositionZ = Double.parseDouble(props.getProperty(INITIAL_POSITION_Z_PROP, INITIAL_POSITION_Z_DEFAULT));
        final Vector3D initialPosition = new Vector3D(initialPositionX, initialPositionY, initialPositionZ);

        final double initialVelocityX = Double.parseDouble(props.getProperty(INITIAL_VELOCITY_X_PROP, INITIAL_VELOCITY_X_DEFAULT));
        final double initialVelocityY = Double.parseDouble(props.getProperty(INITIAL_VELOCITY_Y_PROP, INITIAL_VELOCITY_Y_DEFAULT));
        final double initialVelocityZ = Double.parseDouble(props.getProperty(INITIAL_VELOCITY_Z_PROP, INITIAL_VELOCITY_Z_DEFAULT));
        final Vector3D initialVelocity = new Vector3D(initialVelocityX, initialVelocityY, initialVelocityZ);

        initialOrbit = new CartesianOrbit(new PVCoordinates(initialPosition, initialVelocity), inertialFrame, initialDate, CelestialBodyFactory.getEarth().getGM());

        numSteps = Integer.parseInt(props.getProperty(INTEGRATION_NUM_STEPS_PROP, INTEGRATION_NUM_STEPS_DEFAULT));
        minStep = Double.parseDouble(props.getProperty(INTEGRATION_MIN_STEP_PROP, INTEGRATION_MIN_STEP_DEFAULT));
        maxStep = Double.parseDouble(props.getProperty(INTEGRATION_MAX_STEP_PROP, INTEGRATION_MAX_STEP_DEFAULT));
        positionTolerance = Double.parseDouble(props.getProperty(POSITION_TOLERANCE_PROP, POSITION_TOLERANCE_DEFAULT));
        final double[][] tolerances = NumericalPropagator.tolerances(positionTolerance, initialOrbit, OrbitType.CARTESIAN);

        gravityFieldDegree = Integer.parseInt(props.getProperty(GRAVITY_FIELD_DEGREE_PROP, GRAVITY_FIELD_DEGREE_DEFAULT));
        gravityFieldOrder = Integer.parseInt(props.getProperty(GRAVITY_FIELD_ORDER_PROP, GRAVITY_FIELD_ORDER_DEFAULT));
        final NormalizedSphericalHarmonicsProvider gravityField = GravityFieldFactory.getNormalizedProvider(gravityFieldDegree, gravityFieldOrder);

        dragCoeff = Double.parseDouble(props.getProperty(DRAG_COEFF_PROP, DRAG_COEFF_DEFAULT));
        crossSectionDrag = Double.parseDouble(props.getProperty(CROSS_SECTION_DRAG_PROP, CROSS_SECTION_DRAG_DEFAULT));
        crossSectionRadiation = Double.parseDouble(props.getProperty(CROSS_SECTION_RADIATION_PROP, CROSS_SECTION_RADIATION_DEFAULT));
        radiationReflectivity = Double.parseDouble(props.getProperty(RADIATION_REFLECTIVITY_PROP, RADIATION_REFLECTIVITY_DEFAULT));

        final AbstractIntegrator integrator = AdamsMethodsUtils.createIntegrator(integrationAlgorithm, numSteps, minStep, maxStep, tolerances);
        propagator = new NumericalPropagator(integrator);
        propagator.setOrbitType(OrbitType.CARTESIAN);
        propagator.setInitialState(new SpacecraftState(initialOrbit));
        propagator.addForceModel(new HolmesFeatherstoneAttractionModel(FramesFactory.getITRF(IERSConventions.IERS_2010, true), gravityField));

        final MarshallSolarActivityFutureEstimation msafe = loadAtmosphericData();
        final OneAxisEllipsoid earth = new OneAxisEllipsoid(Constants.WGS84_EARTH_EQUATORIAL_RADIUS, Constants.WGS84_EARTH_FLATTENING,
                FramesFactory.getITRF(IERSConventions.IERS_2010, true));
        final CelestialBody sun = CelestialBodyFactory.getSun();
        final CelestialBody moon = CelestialBodyFactory.getMoon();
        final NRLMSISE00 atmosphere = new NRLMSISE00(msafe, sun, earth);

        propagator.addForceModel(new DragForce(atmosphere, new IsotropicDrag(crossSectionDrag, dragCoeff)));
        propagator.addForceModel(new ThirdBodyAttraction(sun));
        propagator.addForceModel(new ThirdBodyAttraction(moon));
        propagator.addForceModel(new SolarRadiationPressure(sun, earth, new IsotropicRadiationSingleCoefficient(crossSectionRadiation, radiationReflectivity)));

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

    private MarshallSolarActivityFutureEstimation loadAtmosphericData() {
        final MarshallSolarActivityFutureEstimation msafe = new MarshallSolarActivityFutureEstimation(MarshallSolarActivityFutureEstimation.DEFAULT_SUPPORTED_NAMES,
                MarshallSolarActivityFutureEstimation.StrengthLevel.AVERAGE);
        final MarshallSolarActivityFutureEstimationLoader msafeLoader = new MarshallSolarActivityFutureEstimationLoader(msafe.getStrengthLevel());
        final DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
        manager.feed(msafe.getSupportedNames(), msafeLoader);
        return msafe;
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