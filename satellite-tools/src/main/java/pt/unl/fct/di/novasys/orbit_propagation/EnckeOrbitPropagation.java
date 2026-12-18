package pt.unl.fct.di.novasys.orbit_propagation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.ode.nonstiff.DormandPrince853Integrator;
import org.orekit.bodies.CelestialBodyFactory;
import org.orekit.forces.gravity.potential.GravityFieldFactory;
import org.orekit.forces.gravity.potential.NormalizedSphericalHarmonicsProvider;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.CartesianOrbit;
import org.orekit.orbits.KeplerianOrbit;
import org.orekit.orbits.Orbit;
import org.orekit.orbits.OrbitType;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.numerical.NumericalPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.PVCoordinates;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;
import pt.unl.fct.di.novasys.utils.CSVRecord;
import pt.unl.fct.di.novasys.utils.CSVUtils;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class EnckeOrbitPropagation implements IOrbitPropagation {
    private static final String GEOPHYSICAL_DATA_PATH_PROP = "geophysical_data_path";
    private static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";
    private static final String ORBIT_RESULTS_PATH_PROP = "orbit_results_path";
    private static final String ORBIT_RESULTS_PATH_DEFAULT = "./orbit_data.csv";
    private static final String INPUT_ORBIT_DATA_PATH_PROP = "encke_input_orbit_data_path";
    private static final String INPUT_ORBIT_DATA_PATH_DEFAULT = "./orbit_data.csv";
    private static final String VELOCITY_X_PROP = "encke_velocity_x";
    private static final String VELOCITY_X_DEFAULT = "0.001";
    private static final String VELOCITY_Y_PROP = "encke_velocity_y";
    private static final String VELOCITY_Y_DEFAULT = "0.002";
    private static final String VELOCITY_Z_PROP = "encke_velocity_z";
    private static final String VELOCITY_Z_DEFAULT = "-0.003";
    private static final String PROPAGATION_TIME_STEP_PROP = "propagation_time_step";
    private static final String PROPAGATION_TIME_STEP_DEFAULT = "10";
    private static final String INTEGRATION_MIN_STEP_PROP = "encke_integration_min_step";
    private static final String INTEGRATION_MIN_STEP_DEFAULT = "0.001";
    private static final String INTEGRATION_MAX_STEP_PROP = "encke_integration_max_step";
    private static final String INTEGRATION_MAX_STEP_DEFAULT = "500.0";
    private static final String POSITION_TOLERANCE_PROP = "encke_position_tolerance";
    private static final String POSITION_TOLERANCE_DEFAULT = "1.0";
    private static final String GRAVITY_FIELD_DEGREE_PROP = "encke_gravity_field_degree";
    private static final String GRAVITY_FIELD_DEGREE_DEFAULT = "20";
    private static final String GRAVITY_FIELD_ORDER_PROP = "encke_gravity_field_order";
    private static final String GRAVITY_FIELD_ORDER_DEFAULT = "20";
    private static final Lock INITIALIZATION_LOCK = new ReentrantLock();
    private static boolean isGeophysicalDataInitialized = false;
    private final List<SpacecraftState> inputStates;
    private final String orbitResultsPath;
    private final String inputOrbitDataPath;
    private final Vector3D velocity;
    private final Frame inertialFrame;
    private final int propagationTimeStep;
    private final double minStep;
    private final double maxStep;
    private final double positionTolerance;
    private final int gravityFieldDegree;
    private final int gravityFieldOrder;

    public EnckeOrbitPropagation(Properties props) {
        inertialFrame = FramesFactory.getEME2000();
        inputOrbitDataPath = props.getProperty(INPUT_ORBIT_DATA_PATH_PROP, INPUT_ORBIT_DATA_PATH_DEFAULT);

        propagationTimeStep = Integer.parseInt(props.getProperty(PROPAGATION_TIME_STEP_PROP, PROPAGATION_TIME_STEP_DEFAULT));
        minStep = Double.parseDouble(props.getProperty(INTEGRATION_MIN_STEP_PROP, INTEGRATION_MIN_STEP_DEFAULT));
        maxStep = Double.parseDouble(props.getProperty(INTEGRATION_MAX_STEP_PROP, INTEGRATION_MAX_STEP_DEFAULT));
        positionTolerance = Double.parseDouble(props.getProperty(POSITION_TOLERANCE_PROP, POSITION_TOLERANCE_DEFAULT));
        gravityFieldDegree = Integer.parseInt(props.getProperty(GRAVITY_FIELD_DEGREE_PROP, GRAVITY_FIELD_DEGREE_DEFAULT));
        gravityFieldOrder = Integer.parseInt(props.getProperty(GRAVITY_FIELD_ORDER_PROP, GRAVITY_FIELD_ORDER_DEFAULT));

        final double velocityX = Double.parseDouble(props.getProperty(VELOCITY_X_PROP, VELOCITY_X_DEFAULT));
        final double velocityY = Double.parseDouble(props.getProperty(VELOCITY_Y_PROP, VELOCITY_Y_DEFAULT));
        final double velocityZ = Double.parseDouble(props.getProperty(VELOCITY_Z_PROP, VELOCITY_Z_DEFAULT));
        velocity = new Vector3D(velocityX, velocityY, velocityZ);

        inputStates = getInputStates();
        orbitResultsPath = props.getProperty(ORBIT_RESULTS_PATH_PROP, ORBIT_RESULTS_PATH_DEFAULT);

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

    private List<SpacecraftState> getInputStates() {
        final List<CSVRecord> records = CSVUtils.readOrbitData(inputOrbitDataPath);
        final List<SpacecraftState> states = new ArrayList<>();
        for (final CSVRecord csvRecord : records) {
            final PVCoordinates pvCoordinates = new PVCoordinates(new Vector3D(csvRecord.getX(), csvRecord.getY(), csvRecord.getZ()), velocity);
            final AbsoluteDate currentDate = AbsoluteDate.J2000_EPOCH.shiftedBy(csvRecord.getTime());
            final Orbit orbit = new CartesianOrbit(pvCoordinates, FramesFactory.getEME2000(), currentDate, CelestialBodyFactory.getEarth().getGM());
            states.add(new SpacecraftState(orbit));
        }
        return states;
    }

    @Override
    public void propagateOrbitToFile() {
        if (inputStates.isEmpty()) {
            System.err.println("No input states found!");
            System.exit(1);
        }
        try (final FileWriter fileWriter = new FileWriter(orbitResultsPath)) {
            fileWriter.write("Time,X,Y,Z\n");
            for (final SpacecraftState state : inputStates) {
                final SpacecraftState finalState = propagateWithEncke(state);
                final Vector3D position = finalState.getPVCoordinates().getPosition();
                fileWriter.write(Math.round(finalState.getDate().durationFrom(AbsoluteDate.J2000_EPOCH)) + "," +
                                 position.getX() + "," +
                                 position.getY() + "," +
                                 position.getZ() + "\n");
            }
            System.out.println("Orbit data saved to '" + orbitResultsPath + "' successfully!");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private SpacecraftState propagateWithEncke(SpacecraftState initialState) {
        final KeplerianOrbit referenceOrbit = new KeplerianOrbit(initialState.getOrbit().getPVCoordinates(),
                inertialFrame, initialState.getDate(), CelestialBodyFactory.getEarth().getGM());
        final double[][] tolerances = NumericalPropagator.tolerances(positionTolerance, referenceOrbit, OrbitType.CARTESIAN);
        final DormandPrince853Integrator integrator = new DormandPrince853Integrator(minStep, maxStep, tolerances[0], tolerances[1]);

        final NumericalPropagator propagator = new NumericalPropagator(integrator);
        propagator.setOrbitType(OrbitType.CARTESIAN);
        propagator.setInitialState(initialState);

        final NormalizedSphericalHarmonicsProvider gravityField = GravityFieldFactory.getNormalizedProvider(gravityFieldDegree, gravityFieldOrder);
        propagator.addForceModel(new org.orekit.forces.gravity.HolmesFeatherstoneAttractionModel(inertialFrame, gravityField));
        return propagator.propagate(initialState.getDate().shiftedBy(propagationTimeStep));
    }

    @Override
    public List<Vector3D> propagateOrbit() {
        final List<Vector3D> orbitData = new ArrayList<>();
        for (final SpacecraftState state : inputStates) {
            propagateWithEncke(state);
            orbitData.add(state.getPVCoordinates().getPosition());
        }
        return orbitData;
    }
}