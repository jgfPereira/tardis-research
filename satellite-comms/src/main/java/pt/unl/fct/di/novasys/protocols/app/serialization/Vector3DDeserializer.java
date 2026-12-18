package pt.unl.fct.di.novasys.protocols.app.serialization;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.node.DoubleNode;
import org.hipparchus.geometry.euclidean.threed.Vector3D;


import java.io.IOException;

public class Vector3DDeserializer extends JsonDeserializer<Vector3D> {
    private static final String X_FIELD = "x";
    private static final String Y_FIELD = "y";
    private static final String Z_FIELD = "z";

    @Override
    public Vector3D deserialize(JsonParser p, DeserializationContext ctx) throws IOException {
        var node = p.getCodec().readTree(p);

        double x = ((DoubleNode) node.get(X_FIELD)).doubleValue();
        double y = ((DoubleNode) node.get(Y_FIELD)).doubleValue();
        double z = ((DoubleNode) node.get(Z_FIELD)).doubleValue();
        return new Vector3D(x, y, z);
    }
}