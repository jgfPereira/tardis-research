package pt.unl.fct.di.novasys.utils;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

public final class PropertiesLoader {

    private static final String INITIAL_POSITION_X_PROP = "rk_initial_position_x";
    private static final String INITIAL_POSITION_Y_PROP = "rk_initial_position_y";
    private static final String INITIAL_POSITION_Z_PROP = "rk_initial_position_z";
    private static final String INITIAL_VELOCITY_X_PROP = "rk_initial_velocity_x";
    private static final String INITIAL_VELOCITY_Y_PROP = "rk_initial_velocity_y";
    private static final String INITIAL_VELOCITY_Z_PROP = "rk_initial_velocity_z";

    private PropertiesLoader() {
    }

    public static Properties load(String configPath) {
        final Properties props = new Properties();
        try (final FileInputStream fileInputStream = new FileInputStream(configPath)) {
            props.load(fileInputStream);
        } catch (IOException e) {
            System.err.println("Failed to load configuration file: " + configPath);
            e.printStackTrace();
            System.exit(1);
        }
        return props;
    }

    public static Properties overwritePosition(Properties props, double x, double y, double z) {
        props.setProperty(INITIAL_POSITION_X_PROP, String.valueOf(x));
        props.setProperty(INITIAL_POSITION_Y_PROP, String.valueOf(y));
        props.setProperty(INITIAL_POSITION_Z_PROP, String.valueOf(z));
        return props;
    }

    public static Properties overwriteVelocity(Properties props, double vx, double vy, double vz) {
        props.setProperty(INITIAL_VELOCITY_X_PROP, String.valueOf(vx));
        props.setProperty(INITIAL_VELOCITY_Y_PROP, String.valueOf(vy));
        props.setProperty(INITIAL_VELOCITY_Z_PROP, String.valueOf(vz));
        return props;
    }
}