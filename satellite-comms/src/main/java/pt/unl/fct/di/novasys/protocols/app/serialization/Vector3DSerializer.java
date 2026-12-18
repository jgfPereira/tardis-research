package pt.unl.fct.di.novasys.protocols.app.serialization;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import org.hipparchus.geometry.euclidean.threed.Vector3D;

import java.io.IOException;

public class Vector3DSerializer extends JsonSerializer<Vector3D> {
    private static final String X_FIELD = "x";
    private static final String Y_FIELD = "y";
    private static final String Z_FIELD = "z";

    @Override
    public void serialize(Vector3D value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        gen.writeStartObject();
        gen.writeFieldName(X_FIELD);
        gen.writeNumber(value.getX());
        gen.writeFieldName(Y_FIELD);
        gen.writeNumber(value.getY());
        gen.writeFieldName(Z_FIELD);
        gen.writeNumber(value.getZ());
        gen.writeEndObject();
    }
}