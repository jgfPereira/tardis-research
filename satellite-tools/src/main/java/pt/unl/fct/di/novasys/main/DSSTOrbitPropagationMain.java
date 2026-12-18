package pt.unl.fct.di.novasys.main;

import pt.unl.fct.di.novasys.orbit_propagation.DSSTOrbitPropagation;
import pt.unl.fct.di.novasys.utils.ArgsChecker;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.Properties;

public class DSSTOrbitPropagationMain {

    public static void main(String[] args) {
        if (!ArgsChecker.check(args, 1)) {
            System.err.println("Usage: java " + DSSTOrbitPropagationMain.class.getSimpleName() + " <path-to-config-file>");
            System.exit(1);
        }
        final Properties properties = PropertiesLoader.load(args[0]);
        DSSTOrbitPropagation.initializeGeophysicalData(properties);
        new DSSTOrbitPropagation(properties).propagateOrbitToFile();
    }
}