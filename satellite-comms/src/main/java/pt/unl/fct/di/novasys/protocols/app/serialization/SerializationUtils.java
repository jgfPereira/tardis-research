package pt.unl.fct.di.novasys.protocols.app.serialization;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.hipparchus.geometry.euclidean.threed.Vector3D;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Stateless utility class for JSON serialisation and deserialisation of application-layer
 * objects using Jackson.
 *
 * <p>A shared, pre-configured {@link com.fasterxml.jackson.databind.ObjectMapper} instance
 * registers custom {@link Vector3DSerializer} and {@link Vector3DDeserializer} modules so
 * that {@link org.hipparchus.geometry.euclidean.threed.Vector3D} fields in objects such as
 * {@link pt.unl.fct.di.novasys.protocols.app.state.SatelliteState} are correctly
 * serialised as {@code {"x": ..., "y": ..., "z": ...}} JSON objects.
 *
 * <p>All methods are thread-safe because the underlying {@link com.fasterxml.jackson.databind.ObjectMapper}
 * is fully configured at class-load time and not subsequently modified.
 */
public final class SerializationUtils {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    static {
        final SimpleModule module = new SimpleModule();
        module.addSerializer(Vector3D.class, new Vector3DSerializer());
        module.addDeserializer(Vector3D.class, new Vector3DDeserializer());
        OBJECT_MAPPER.registerModule(module);
        OBJECT_MAPPER.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    private SerializationUtils() {
    }

    /**
     * Serialises an object to a JSON string.
     *
     * @param <T>    the type of the object.
     * @param object the object to serialise; must not be {@code null}.
     * @return a JSON string representation of {@code object}.
     * @throws IOException if the object cannot be serialised.
     */
    public static <T> String serialize(T object) throws IOException {
        return OBJECT_MAPPER.writeValueAsString(object);
    }

    /**
     * Deserialises a JSON string into an instance of the given class.
     *
     * @param <T>   the target type.
     * @param json  the JSON string to deserialise.
     * @param clazz the target class; unknown JSON fields are ignored.
     * @return a new instance of {@code clazz} populated from the JSON.
     * @throws IOException if the JSON cannot be deserialised.
     */
    public static <T> T deserialize(String json, Class<T> clazz) throws IOException {
        return OBJECT_MAPPER.readValue(json, clazz);
    }

    /**
     * Serialises an object to a UTF-8 encoded JSON byte array.
     *
     * @param <T>    the type of the object.
     * @param object the object to serialise.
     * @return a UTF-8 byte array containing the JSON representation.
     * @throws IOException if the object cannot be serialised.
     */
    public static <T> byte[] serializeToByteArray(T object) throws IOException {
        final String json = serialize(object);
        return json.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Deserialises a UTF-8 encoded JSON byte array into an instance of the given class.
     *
     * @param <T>   the target type.
     * @param data  the UTF-8 byte array to deserialise.
     * @param clazz the target class.
     * @return a new instance of {@code clazz} populated from the byte array.
     * @throws IOException if the byte array cannot be deserialised.
     */
    public static <T> T deserializeFromByteArray(byte[] data, Class<T> clazz) throws IOException {
        final String json = new String(data, StandardCharsets.UTF_8);
        return deserialize(json, clazz);
    }

    /**
     * Serialises an object to a JSON string.
     *
     * <p>This is an alias for {@link #serialize(Object)} provided for readability.
     *
     * @param <T>    the type of the object.
     * @param object the object to serialise.
     * @return a JSON string representation of {@code object}.
     * @throws IOException if the object cannot be serialised.
     */
    public static <T> String serializeToJSON(T object) throws IOException {
        final String json = serialize(object);
        return json;
    }
}