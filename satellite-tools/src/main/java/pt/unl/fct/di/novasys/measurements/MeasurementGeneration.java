package pt.unl.fct.di.novasys.measurements;

import org.orekit.bodies.GeodeticPoint;
import org.orekit.bodies.OneAxisEllipsoid;
import org.orekit.estimation.measurements.*;
import org.orekit.estimation.measurements.gnss.AmbiguityCache;
import org.orekit.estimation.measurements.gnss.Phase;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.TopocentricFrame;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Random;

public class MeasurementGeneration {
    private static final String GEOPHYSICAL_DATA_PATH_PROP = "geophysical_data_path";
    private static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";
    private static final String TLE_LINE1_PROP = "measurements_tle_line1";
    private static final String TLE_LINE2_PROP = "measurements_tle_line2";
    private static final String MEASUREMENTS_RESULTS_PATH_PROP = "measurements_results_path";
    private static final String MEASUREMENTS_RESULTS_PATH_DEFAULT = "./measurements_data.csv";
    private static final String MEASUREMENTS_DURATION_PROP = "measurements_duration";
    private static final String MEASUREMENTS_DURATION_DEFAULT = "6000";
    private static final String MEASUREMENTS_TIME_STEP_PROP = "measurements_time_step";
    private static final String MEASUREMENTS_TIME_STEP_DEFAULT = "10";
    private static final String GROUND_STATION_ID_PROP = "measurements_ground_station_id";
    private static final String GROUND_STATION_ID_DEFAULT = "SMA-AZORES";
    private static final String RANGE_NOISE_PROP = "measurements_range_noise";
    private static final String RANGE_NOISE_DEFAULT = "10.0";
    private static final String ANGLE_NOISE_PROP = "measurements_angle_noise";
    private static final double ANGLE_NOISE_DEFAULT_VALUE = 0.1 * Math.toRadians(1);
    private static final String ANGLE_NOISE_DEFAULT = Double.toString(ANGLE_NOISE_DEFAULT_VALUE);
    private static final String RANGE_RATE_NOISE_PROP = "measurements_range_rate_noise";
    private static final String RANGE_RATE_NOISE_DEFAULT = "0.1";
    private static final String POSITION_NOISE_PROP = "measurements_position_noise";
    private static final String POSITION_NOISE_DEFAULT = "1.0";
    private static final String VELOCITY_NOISE_PROP = "measurements_velocity_noise";
    private static final String VELOCITY_NOISE_DEFAULT = "0.1";
    private static final String BASE_WEIGHT_PROP = "measurements_base_weight";
    private static final String BASE_WEIGHT_DEFAULT = "1.0";
    private static final String PHASE_SIGMA_PROP = "measurements_phase_sigma";
    private static final String PHASE_SIGMA_DEFAULT = "0.001";
    private static final String PHASE_WAVELENGTH_PROP = "measurements_phase_wavelength";
    private static final String PHASE_WAVELENGTH_DEFAULT = "0.3";
    private final Frame inertialFrame;
    private final AbsoluteDate initialDate;
    private final TLEPropagator propagator;
    private final String measurementsResultsPath;
    private final int measurementsDuration;
    private final int measurementsTimeStep;
    private final OneAxisEllipsoid earth;
    private final GroundStation station;
    private final double rangeNoise;
    private final double angleNoise;
    private final double rangeRateNoise;
    private final double positionNoise;
    private final double velocityNoise;
    private final double baseWeight;
    private final double phaseSigma;
    private final double phaseWavelength;

    public MeasurementGeneration(Properties props) {
        new DirectoryDataLoader(props.getProperty(GEOPHYSICAL_DATA_PATH_PROP, GEOPHYSICAL_DATA_PATH_DEFAULT)).loadData();
        inertialFrame = FramesFactory.getEME2000();

        final String tle1 = props.getProperty(TLE_LINE1_PROP);
        final String tle2 = props.getProperty(TLE_LINE2_PROP);
        if (tle1 == null || tle2 == null) {
            System.err.println("TLE lines must be provided in the configuration file.");
            System.exit(1);
        }
        final TLE tle = new TLE(tle1, tle2);
        propagator = TLEPropagator.selectExtrapolator(tle);
        initialDate = tle.getDate();

        rangeNoise = Double.parseDouble(props.getProperty(RANGE_NOISE_PROP, RANGE_NOISE_DEFAULT));
        angleNoise = Double.parseDouble(props.getProperty(ANGLE_NOISE_PROP, ANGLE_NOISE_DEFAULT));
        rangeRateNoise = Double.parseDouble(props.getProperty(RANGE_RATE_NOISE_PROP, RANGE_RATE_NOISE_DEFAULT));
        positionNoise = Double.parseDouble(props.getProperty(POSITION_NOISE_PROP, POSITION_NOISE_DEFAULT));
        velocityNoise = Double.parseDouble(props.getProperty(VELOCITY_NOISE_PROP, VELOCITY_NOISE_DEFAULT));
        baseWeight = Double.parseDouble(props.getProperty(BASE_WEIGHT_PROP, BASE_WEIGHT_DEFAULT));
        phaseSigma = Double.parseDouble(props.getProperty(PHASE_SIGMA_PROP, PHASE_SIGMA_DEFAULT));
        phaseWavelength = Double.parseDouble(props.getProperty(PHASE_WAVELENGTH_PROP, PHASE_WAVELENGTH_DEFAULT));

        earth = generateEarth();
        final String groundStationId = props.getProperty(GROUND_STATION_ID_PROP, GROUND_STATION_ID_DEFAULT);
        station = generateStation(earth, 37.7419, -25.6756, 0.0); // TODO create enum for ground stations

        measurementsResultsPath = props.getProperty(MEASUREMENTS_RESULTS_PATH_PROP, MEASUREMENTS_RESULTS_PATH_DEFAULT);
        measurementsDuration = Integer.parseInt(props.getProperty(MEASUREMENTS_DURATION_PROP, MEASUREMENTS_DURATION_DEFAULT));
        measurementsTimeStep = Integer.parseInt(props.getProperty(MEASUREMENTS_TIME_STEP_PROP, MEASUREMENTS_TIME_STEP_DEFAULT));
    }

    private OneAxisEllipsoid generateEarth() {
        final Frame earthFrame = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
        return new OneAxisEllipsoid(Constants.WGS84_EARTH_EQUATORIAL_RADIUS, Constants.WGS84_EARTH_FLATTENING, earthFrame);
    }

    private GroundStation generateStation(OneAxisEllipsoid earth, double latitude, double longitude, double altitude) {
        final GeodeticPoint stationPoint = new GeodeticPoint(Math.toRadians(latitude), Math.toRadians(longitude), altitude);
        final TopocentricFrame stationFrame = new TopocentricFrame(earth, stationPoint, "GS1");
        return new GroundStation(stationFrame);
    }

    private List<ObservedMeasurement<?>> generateMeasurements() {
        final Random random = new Random();
        final List<ObservedMeasurement<?>> measurements = new ArrayList<>();
        final ObservableSatellite satellite = new ObservableSatellite(0);
        try (final FileWriter fileWriter = new FileWriter(measurementsResultsPath)) {
            fileWriter.write("Time,Station ID,Type,Value,Sigma\n");
            for (int t = 0; t <= measurementsDuration; t += measurementsTimeStep) {
                final AbsoluteDate currentDate = initialDate.shiftedBy(t);
                final SpacecraftState state = propagator.propagate(currentDate);
                if (isSatelliteVisible(state, currentDate)) {
                    final double trueRange = station.getBaseFrame().getRange(state.getPVCoordinates().getPosition(), state.getFrame(), currentDate);
                    final double noisyRange = trueRange + (rangeNoise * random.nextGaussian());
                    measurements.add(new Range(station, true, currentDate, noisyRange, rangeNoise, baseWeight, satellite));

                    final double trueRangeRate = station.getBaseFrame().getRangeRate(state.getPVCoordinates(), state.getFrame(), currentDate);
                    final double noisyRangeRate = trueRangeRate + (rangeRateNoise * random.nextGaussian());
                    measurements.add(new RangeRate(station, currentDate, noisyRangeRate, rangeRateNoise, baseWeight, true, satellite));

                    measurements.add(new AngularRaDec(station, FramesFactory.getICRF(), currentDate,
                            new double[]{angleNoise * random.nextGaussian(), angleNoise * random.nextGaussian()},
                            new double[]{angleNoise, angleNoise}, new double[]{baseWeight, baseWeight}, satellite));

                    measurements.add(new Position(currentDate, state.getPVCoordinates().getPosition(),
                            new double[]{positionNoise, positionNoise, positionNoise}, baseWeight, satellite));

                    measurements.add(new PV(currentDate, state.getPVCoordinates().getPosition(), state.getPVCoordinates().getVelocity(),
                            new double[]{positionNoise, positionNoise, positionNoise}, new double[]{velocityNoise, velocityNoise, velocityNoise},
                            1.0, satellite));

                    measurements.add(new Phase(station, currentDate,
                            random.nextDouble() * 2 * Math.PI, phaseWavelength,
                            phaseSigma, baseWeight, satellite, new AmbiguityCache()));
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return measurements;
    }

    private double computeElevation(SpacecraftState state, AbsoluteDate currentDate) {
        return station.getBaseFrame().getElevation(state.getPosition(), state.getFrame(), currentDate);
    }

    private boolean isSatelliteVisible(SpacecraftState state, AbsoluteDate currentDate) {
        return computeElevation(state, currentDate) > 0;
    }

    public void measure() {
        try (final FileWriter fileWriter = new FileWriter(measurementsResultsPath)) {
            fileWriter.write("Time,Station ID,Type,Value,Sigma\n");
            for (int t = 0; t <= measurementsDuration; t += measurementsTimeStep) {
                final AbsoluteDate currentDate = initialDate.shiftedBy(t);
                final SpacecraftState state = propagator.propagate(currentDate);
                final double x = state.getPVCoordinates().getPosition().getX();
                final double y = state.getPVCoordinates().getPosition().getY();
                final double z = state.getPVCoordinates().getPosition().getZ();
                fileWriter.write(t + "," + x + "," + y + "," + z + "\n");
            }
            System.out.println("Orbit data saved to '" + measurementsResultsPath + "' successfully!");
        } catch (IOException e) {
            e.printStackTrace();
        }

//        try (PrintWriter writer = new PrintWriter(new File("measurements.csv")) {
//            writer.println("Time (s),Station ID,Type,Value,Sigma");
//            for(
//            ObservedMeasurement<?> m :measurements)
//
//            {
//                AbsoluteDate date = m.getDate();
//                double secondsFromEpoch = date.durationFrom(initialDate);
//                m.getMeasurementType();
//                String type = m instanceof Range ? "RANGE" :
//                        m instanceof AngularRaDec ? "RA_DEC" :
//                                m instanceof Position ? "POSITION" :
//                                        m instanceof PV ? "PV" :
//                                                m instanceof BistaticRange ? "BISTATIC_RANGE" :
//                                                        m instanceof BistaticRangeRate ? "BISTATIC_RANGE_RATE" :
//                                                                m instanceof TDOA ? "TDOA" :
//                                                                        m instanceof TurnAroundRange ? "TURNAROUND_RANGE" :
//                                                                                m instanceof Phase ? "PHASE" : "UNKNOWN";
//                double value = m.getObservedValue()[0];
//                double sigma = m.getTheoreticalStandardDeviation()[0];
//                writer.printf("%.2f,%s,%s,%.6f,%.6f%n", secondsFromEpoch, "SMA-AZORES", type, value, sigma);
//            }
//        }
//
//        System.out.println("Measurement file generated successfully.")
    }
}