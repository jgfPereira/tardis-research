package pt.unl.fct.di.novasys;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.junit.jupiter.api.Test;
import pt.unl.fct.di.novasys.constellation.state.SatelliteState;
import pt.unl.fct.di.novasys.visibility.SyntheticVisibilityMatrix;
import pt.unl.fct.di.novasys.visibility.VisibilityCalculator;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class VisibilityTest {
    @Test
    void earthBlocksOppositeSatellites() {
        var a = new SatelliteState("A", new Vector3D(7000000, 0, 0), Vector3D.ZERO);
        var b = new SatelliteState("B", new Vector3D(-7000000, 0, 0), Vector3D.ZERO);
        assertFalse(new VisibilityCalculator(new Properties()).areSatellitesVisible(a, b));
    }

    @Test
    void everyReplicaBuildsTheSameUndirectedGraph() {
        var a = new SyntheticVisibilityMatrix(12, 4, 0.6, true);
        var b = new SyntheticVisibilityMatrix(12, 4, 0.6, true);
        int edges = 0;
        for (int i = 0; i < 12; i++) {
            assertFalse(a.areVisible(i, i));
            for (int j = i + 1; j < 12; j++) {
                assertEquals(a.areVisible(i, j), b.areVisible(j, i));
                if (a.areVisible(i, j)) edges++;
            }
        }
        assertEquals(40, edges);
    }

    @Test
    void connectedModeKeepsAPathEvenAtZeroDensity() {
        var matrix = new SyntheticVisibilityMatrix(6, 1, 0, true);
        for (int i = 0; i < 5; i++) assertTrue(matrix.areVisible(i, i + 1));
        assertFalse(matrix.areVisible(0, 5));
    }
}
