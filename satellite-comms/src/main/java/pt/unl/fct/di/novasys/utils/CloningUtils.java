package pt.unl.fct.di.novasys.utils;

import com.google.gson.Gson;

public final class CloningUtils {
    private static final Gson GSON = new Gson();

    private CloningUtils() {
    }

    public static <T> T deepCopy(T object, Class<T> clazz) {
        return GSON.fromJson(GSON.toJson(object), clazz);
    }
}