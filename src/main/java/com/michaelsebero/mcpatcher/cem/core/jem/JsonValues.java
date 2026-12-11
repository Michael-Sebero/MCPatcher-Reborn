package com.michaelsebero.mcpatcher.cem.core.jem;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.Map;

/** Typed accessors for JEM/JPM JSON that turn type errors into {@link ContentException}s. */
final class JsonValues {

    private JsonValues() {
    }

    static JsonObject parseObject(String text) throws ContentException {
        JsonElement element;
        try {
            element = new JsonParser().parse(text);
        } catch (JsonParseException e) {
            throw new ContentException("Invalid JSON: " + rootMessage(e), e);
        }
        if (element == null || !element.isJsonObject()) {
            throw new ContentException("Not a JSON object");
        }
        return element.getAsJsonObject();
    }

    /**
     * Copies every member of {@code source} into {@code target} except {@code id} and except
     * members {@code target} already has (existing keys always win; no deep merge).
     */
    static void copyMissing(JsonObject source, JsonObject target) {
        for (Map.Entry<String, JsonElement> member : source.entrySet()) {
            String key = member.getKey();
            if (!"id".equals(key) && !target.has(key)) {
                target.add(key, member.getValue());
            }
        }
    }

    static String getString(JsonObject object, String key, String fallback) throws ContentException {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        if (!element.isJsonPrimitive()) {
            throw new ContentException("'" + key + "' must be a string");
        }
        return element.getAsString();
    }

    static boolean getBoolean(JsonObject object, String key, boolean fallback) throws ContentException {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        if (!element.isJsonPrimitive()) {
            throw new ContentException("'" + key + "' must be a boolean");
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        String text = primitive.getAsString();
        if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
            return Boolean.parseBoolean(text);
        }
        throw new ContentException("'" + key + "' must be a boolean");
    }

    static float getFloat(JsonObject object, String key, float fallback) throws ContentException {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        return toFloat(element, key);
    }

    /** @return the array, or {@code fallback} when absent; wrong length is a content error */
    static float[] getFloats(JsonObject object, String key, int length, float[] fallback)
            throws ContentException {
        JsonArray array = getArray(object, key, length);
        if (array == null) {
            return fallback;
        }
        float[] values = new float[length];
        for (int i = 0; i < length; i++) {
            values[i] = toFloat(array.get(i), key);
        }
        return values;
    }

    /** Like {@link #getFloats} but truncates each value toward zero. */
    static int[] getInts(JsonObject object, String key, int length, int[] fallback) throws ContentException {
        float[] values = getFloats(object, key, length, null);
        if (values == null) {
            return fallback;
        }
        int[] ints = new int[length];
        for (int i = 0; i < length; i++) {
            ints[i] = (int) values[i];
        }
        return ints;
    }

    private static JsonArray getArray(JsonObject object, String key, int length) throws ContentException {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonArray()) {
            throw new ContentException("'" + key + "' must be an array of " + length + " numbers");
        }
        JsonArray array = element.getAsJsonArray();
        if (array.size() != length) {
            throw new ContentException("'" + key + "' must have " + length + " elements but has "
                    + array.size());
        }
        return array;
    }

    private static float toFloat(JsonElement element, String key) throws ContentException {
        if (element == null || !element.isJsonPrimitive()) {
            throw new ContentException("'" + key + "' must contain numbers");
        }
        try {
            return element.getAsFloat();
        } catch (NumberFormatException e) {
            throw new ContentException("'" + key + "' contains an invalid number: " + element);
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage() != null ? root.getMessage() : root.toString();
    }
}
