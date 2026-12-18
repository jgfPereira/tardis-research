package pt.unl.fct.di.novasys.visibility;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import pt.unl.fct.di.novasys.constellation.ConstellationType;
import pt.unl.fct.di.novasys.constellation.SatelliteNetwork;
import pt.unl.fct.di.novasys.constellation.state.SatellitePropagationData;
import pt.unl.fct.di.novasys.constellation.state.SatelliteState;
import pt.unl.fct.di.novasys.orbit_propagation.RungeKuttaOrbitPropagation;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public class VisibilityCalculatorMain {

    public static void main(String[] args) {
        final Properties props = PropertiesLoader.load("./config.properties");
        RungeKuttaOrbitPropagation.initializeGeophysicalData(props);
        final List<SatellitePropagationData> satelliteNetwork = SatelliteNetwork.createSatelliteNetwork(2, ConstellationType.LEO_GLOBAL, props);

        System.out.println("Created satellite network with " + satelliteNetwork.size() + " satellites:");
        for (final SatellitePropagationData data : satelliteNetwork) {
            System.out.println("- " + data.getState().getId());
        }

        final List<List<Vector3D>> propagatedPositions = new ArrayList<>();
        System.out.println("\nPropagating orbits...");
        for (final SatellitePropagationData data : satelliteNetwork) {
            System.out.println("Propagating " + data.getState().getId() + "...");
            propagatedPositions.add(data.getPropagator().propagateOrbit());
        }

        System.out.println("Visibility between satellites:");
        final List<Vector3D> sat1Positions = propagatedPositions.get(0);
        final List<Vector3D> sat2Positions = propagatedPositions.get(1);
        final SatelliteState sat1Initial = satelliteNetwork.get(0).getState();
        final SatelliteState sat2Initial = satelliteNetwork.get(1).getState();

        assert sat1Positions.size() == sat2Positions.size();

        final VisibilityCalculator visibilityCalculator = new VisibilityCalculator(props);
        for (int i = 0; i < sat1Positions.size(); i++) {
            sat1Initial.setPosition(sat1Positions.get(i));
            sat2Initial.setPosition(sat2Positions.get(i));
            boolean visible = visibilityCalculator.areSatellitesVisible(sat1Initial, sat2Initial);
            System.out.println("Time step " + i + ": " + sat1Initial.getId() + " and " + sat2Initial.getId() + " are " + (visible ? "visible" : "not visible"));
        }

        System.out.println("\nRepropagating orbit of satellites");
        final List<Vector3D> sat1Repropagated = repropagateOrbit(props, sat1Positions.get(sat1Positions.size() - 1));
        final List<Vector3D> sat2Repropagated = repropagateOrbit(props, sat2Positions.get(sat2Positions.size() - 1));

        assert sat1Repropagated.size() == sat1Positions.size();
        for (int i = 0; i < sat1Repropagated.size(); i++) {
            sat1Initial.setPosition(sat1Repropagated.get(i));
            sat2Initial.setPosition(sat2Repropagated.get(i));
            boolean visible = visibilityCalculator.areSatellitesVisible(sat1Initial, sat2Initial);
            System.out.println("Time step " + i + ": " + sat1Initial.getId() + " and " + sat2Initial.getId() + " are " + (visible ? "visible" : "not visible"));
        }
    }

    private static List<Vector3D> repropagateOrbit(Properties orbitProperties, Vector3D lastOrbitData) {
        final Properties props = PropertiesLoader.overwritePosition(orbitProperties,
                lastOrbitData.getX(), lastOrbitData.getY(), lastOrbitData.getZ());
        return new RungeKuttaOrbitPropagation(props).propagateOrbit();
    }
}