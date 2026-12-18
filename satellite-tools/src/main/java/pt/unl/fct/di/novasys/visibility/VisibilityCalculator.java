package pt.unl.fct.di.novasys.visibility;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.utils.Constants;
import pt.unl.fct.di.novasys.constellation.state.SatelliteState;

import java.util.Properties;

public class VisibilityCalculator {
    private static final double EARTH_RADIUS = Constants.WGS84_EARTH_EQUATORIAL_RADIUS;
    private static final double SPEED_OF_LIGHT = Constants.SPEED_OF_LIGHT;
    private static final double BOLTZMANN_CONSTANT = 1.38064852e-23;
    private static final double SPEED_OF_LIGHT_CONSTANT_TERM = 147.55;
    private static final double LINE_SEGMENT_START = 0.0;
    private static final double LINE_SEGMENT_END = 1.0;
    private static final double LOS_NORM_SQ_MIN_THRESHOLD = 1e-6;
    private static final String TRANSMIT_POWER_DBW_PROP = "transmit_power_dbw";
    private static final String TRANSMIT_POWER_DBW_DEFAULT = "10.0";
    private static final String TX_GAIN_DB_PROP = "tx_gain_db";
    private static final String TX_GAIN_DB_DEFAULT = "30.0";
    private static final String RX_GAIN_DB_PROP = "rx_gain_db";
    private static final String RX_GAIN_DB_DEFAULT = "30.0";
    private static final String SYSTEM_LOSS_DB_PROP = "system_loss_db";
    private static final String SYSTEM_LOSS_DB_DEFAULT = "2.0";
    private static final String SYSTEM_NOISE_TEMP_K_PROP = "system_noise_temp_k";
    private static final String SYSTEM_NOISE_TEMP_K_DEFAULT = "500.0";
    private static final String BANDWIDTH_HZ_PROP = "bandwidth_hz";
    private static final String BANDWIDTH_HZ_DEFAULT = "20e6";
    private static final String CARRIER_FREQUENCY_HZ_PROP = "carrier_frequency_hz";
    private static final String CARRIER_FREQUENCY_HZ_DEFAULT = "10e9";
    private static final String MAX_DOPPLER_SHIFT_HZ_PROP = "max_doppler_shift_hz";
    private static final String MAX_DOPPLER_SHIFT_HZ_DEFAULT = "50e4";
    private static final String MIN_ELEVATION_ANGLE_DEG_PROP = "min_elevation_angle_deg";
    private static final String MIN_ELEVATION_ANGLE_DEG_DEFAULT = "5.0";
    private static final String SNR_THRESHOLD_DB_PROP = "snr_threshold_db";
    private static final String SNR_THRESHOLD_DB_DEFAULT = "3.0";
    private static final String HALF_BEAM_WIDTH_DEG_PROP = "half_beam_width_deg";
    private static final String HALF_BEAM_WIDTH_DEG_DEFAULT = "143.5";
    private final double transmitPowerDbw;
    private final double txGainDb;
    private final double rxGainDb;
    private final double systemLossDb;
    private final double systemNoiseTempK;
    private final double bandwidthHz;
    private final double carrierFrequencyHz;
    private final double maxDopplerShiftHz;
    private final double minElevationAngleRad;
    private final double snrThresholdDb;
    private final double halfBeamWidthRad;

    public VisibilityCalculator(Properties props) {
        this.transmitPowerDbw = Double.parseDouble(props.getProperty(TRANSMIT_POWER_DBW_PROP, TRANSMIT_POWER_DBW_DEFAULT));
        this.txGainDb = Double.parseDouble(props.getProperty(TX_GAIN_DB_PROP, TX_GAIN_DB_DEFAULT));
        this.rxGainDb = Double.parseDouble(props.getProperty(RX_GAIN_DB_PROP, RX_GAIN_DB_DEFAULT));
        this.systemLossDb = Double.parseDouble(props.getProperty(SYSTEM_LOSS_DB_PROP, SYSTEM_LOSS_DB_DEFAULT));
        this.systemNoiseTempK = Double.parseDouble(props.getProperty(SYSTEM_NOISE_TEMP_K_PROP, SYSTEM_NOISE_TEMP_K_DEFAULT));
        this.bandwidthHz = Double.parseDouble(props.getProperty(BANDWIDTH_HZ_PROP, BANDWIDTH_HZ_DEFAULT));
        this.carrierFrequencyHz = Double.parseDouble(props.getProperty(CARRIER_FREQUENCY_HZ_PROP, CARRIER_FREQUENCY_HZ_DEFAULT));
        this.maxDopplerShiftHz = Double.parseDouble(props.getProperty(MAX_DOPPLER_SHIFT_HZ_PROP, MAX_DOPPLER_SHIFT_HZ_DEFAULT));
        this.minElevationAngleRad = Math.toRadians(Double.parseDouble(props.getProperty(MIN_ELEVATION_ANGLE_DEG_PROP, MIN_ELEVATION_ANGLE_DEG_DEFAULT)));
        this.snrThresholdDb = Double.parseDouble(props.getProperty(SNR_THRESHOLD_DB_PROP, SNR_THRESHOLD_DB_DEFAULT));
        this.halfBeamWidthRad = Math.toRadians(Double.parseDouble(props.getProperty(HALF_BEAM_WIDTH_DEG_PROP, HALF_BEAM_WIDTH_DEG_DEFAULT)));
    }

    public boolean areSatellitesVisible(SatelliteState sat1, SatelliteState sat2) {
        final Vector3D p1 = sat1.getPosition();
        final Vector3D p2 = sat2.getPosition();
        final double distance = Vector3D.distance(p1, p2);

        if (isEarthBlocking(p1, p2)) return false;

        if (!isElevationAboveMask(p1, p2)) return false;

        if (!isDopplerShiftAcceptable(sat1, sat2)) return false;

        if (!isWithinBeam(sat1, sat2) || !isWithinBeam(sat2, sat1)) return false;

        return isLinkBudgetEnough(distance);
    }

    private boolean isEarthBlocking(Vector3D p1, Vector3D p2) {
        final Vector3D d = p2.subtract(p1);
        final double t = clamp(-p1.dotProduct(d) / d.dotProduct(d), LINE_SEGMENT_START, LINE_SEGMENT_END);
        final Vector3D closest = p1.add(d.scalarMultiply(t));
        return closest.getNorm() < EARTH_RADIUS;
    }

    private boolean isElevationAboveMask(Vector3D p1, Vector3D p2) {
        final Vector3D lineOfSight = p2.subtract(p1);
        if (lineOfSight.getNormSq() <= LOS_NORM_SQ_MIN_THRESHOLD) {
            return true;
        }
        final double cosTheta = p1.normalize().dotProduct(lineOfSight.normalize());
        final double theta = Math.acos(cosTheta);
        return theta >= minElevationAngleRad;
    }

    private boolean isDopplerShiftAcceptable(SatelliteState sat1, SatelliteState sat2) {
        final Vector3D relativeVelocity = sat2.getVelocity().subtract(sat1.getVelocity());
        final Vector3D lineOfSight = sat2.getPosition().subtract(sat1.getPosition());
        if (lineOfSight.getNormSq() <= LOS_NORM_SQ_MIN_THRESHOLD) {
            return true;
        }
        final double radialVelocity = relativeVelocity.dotProduct(lineOfSight.normalize());
        final double dopplerShift = carrierFrequencyHz * (radialVelocity / SPEED_OF_LIGHT);
        return Math.abs(dopplerShift) <= maxDopplerShiftHz;
    }

    private boolean isWithinBeam(SatelliteState txSat, SatelliteState rxSat) {
        final Vector3D boresight = txSat.computeBoresight();
        if (boresight == null) return true;
        final Vector3D lineOfSight = rxSat.getPosition().subtract(txSat.getPosition());
        if (lineOfSight.getNormSq() <= LOS_NORM_SQ_MIN_THRESHOLD) {
            return true;
        }
        final double angle = Math.acos(boresight.dotProduct(lineOfSight.normalize()));
        return angle <= halfBeamWidthRad;
    }

    private boolean isLinkBudgetEnough(double distanceMeters) {
        final double lfs = 20 * Math.log10(distanceMeters) + 20 * Math.log10(carrierFrequencyHz) - SPEED_OF_LIGHT_CONSTANT_TERM;
        final double pr = transmitPowerDbw + txGainDb + rxGainDb - lfs - systemLossDb;
        final double noisePowerDbw = 10 * Math.log10(BOLTZMANN_CONSTANT * systemNoiseTempK * bandwidthHz);
        final double snrDb = pr - noisePowerDbw;
        return snrDb >= snrThresholdDb;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}