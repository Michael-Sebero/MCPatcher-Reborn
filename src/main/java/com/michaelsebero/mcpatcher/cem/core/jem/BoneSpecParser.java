package com.michaelsebero.mcpatcher.cem.core.jem;

import com.michaelsebero.mcpatcher.cem.core.ContentLog;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Turns a bone description JSON object (model entry, JPM content, submodel) into a {@link BoneSpec}. */
public final class BoneSpecParser {

    private static final float[] ZERO3 = {0.0F, 0.0F, 0.0F};
    private static final int[] ZERO2 = {0, 0};

    private final ContentLog log;
    private final String file;

    public BoneSpecParser(ContentLog log, String file) {
        this.log = log;
        this.file = file;
    }

    /**
     * @throws ContentException if any array-valued key has the wrong shape, anywhere in the tree
     */
    public BoneSpec parse(JsonObject json) throws ContentException {
        String id = JsonValues.getString(json, "id", null);
        String invertAxis = JsonValues.getString(json, "invertAxis", "");
        boolean[] inverted = {
            invertAxis.indexOf('x') >= 0,
            invertAxis.indexOf('y') >= 0,
            invertAxis.indexOf('z') >= 0
        };
        boolean mirror = JsonValues.getString(json, "mirrorTexture", "").indexOf('u') >= 0;

        float[] pivot = JsonValues.getFloats(json, "translate", 3, ZERO3).clone();
        float[] rotation = JsonValues.getFloats(json, "rotate", 3, ZERO3).clone();
        for (int axis = 0; axis < 3; axis++) {
            if (inverted[axis]) {
                pivot[axis] = -pivot[axis];
                rotation[axis] = -rotation[axis];
            }
            rotation[axis] = (float) Math.toRadians(rotation[axis]);
        }
        float scale = JsonValues.getFloat(json, "scale", 1.0F);

        int[] textureOffset = JsonValues.getInts(json, "textureOffset", 2, ZERO2);
        List<BoxSpec> boxes = new ArrayList<>();
        float[] coordinates = JsonValues.getFloats(json, "coordinates", 6, null);
        if (coordinates != null) {
            boxes.add(box(textureOffset, null, coordinates, JsonValues.getFloat(json, "sizeAdd", 0.0F), inverted));
        }
        for (JsonObject boxJson : objects(json, "boxes")) {
            float[] boxCoordinates = JsonValues.getFloats(boxJson, "coordinates", 6, null);
            if (boxCoordinates == null) {
                log.warn(file, "Box without 'coordinates' skipped" + describe(id));
                continue;
            }
            int[] boxTexture = JsonValues.getInts(boxJson, "textureOffset", 2, textureOffset);
            float sizeAdd = JsonValues.getFloat(boxJson, "sizeAdd", 0.0F);
            boxes.add(box(boxTexture, faceUvs(boxJson), boxCoordinates, sizeAdd, inverted));
        }

        List<BoneSpec> children = new ArrayList<>();
        JsonElement submodel = json.get("submodel");
        if (submodel != null && !submodel.isJsonNull()) {
            if (!submodel.isJsonObject()) {
                throw new ContentException("'submodel' must be an object");
            }
            children.add(parse(submodel.getAsJsonObject()));
        }
        for (JsonObject child : objects(json, "submodels")) {
            children.add(parse(child));
        }
        return new BoneSpec(id, mirror, pivot, rotation, scale, boxes, children);
    }

    private static final String[] FACE_KEYS = {"uvDown", "uvUp", "uvNorth", "uvSouth", "uvWest", "uvEast"};

    /** The box's per-face UV rectangles, or {@code null} if it names none. */
    private static float[][] faceUvs(JsonObject box) throws ContentException {
        float[][] faces = null;
        for (int i = 0; i < FACE_KEYS.length; i++) {
            float[] uv = JsonValues.getFloats(box, FACE_KEYS[i], 4, null);
            if (uv != null) {
                if (faces == null) {
                    faces = new float[FACE_KEYS.length][];
                }
                faces[i] = uv;
            }
        }
        return faces;
    }

    private static BoxSpec box(int[] texture, float[][] faceUvs, float[] c, float sizeAdd, boolean[] inverted) {
        // sizes stay fractional, as in OptiFine 1.17+ and Entity Model Features
        float[] origin = {c[0], c[1], c[2]};
        for (int axis = 0; axis < 3; axis++) {
            if (inverted[axis]) {
                origin[axis] = -(origin[axis] + c[axis + 3]);
            }
        }
        return new BoxSpec(texture[0], texture[1], origin[0], origin[1], origin[2],
                c[3], c[4], c[5], sizeAdd, faceUvs);
    }

    private static List<JsonObject> objects(JsonObject json, String key) throws ContentException {
        JsonElement element = json.get(key);
        List<JsonObject> result = new ArrayList<>();
        if (element == null || element.isJsonNull()) {
            return result;
        }
        if (!element.isJsonArray()) {
            throw new ContentException("'" + key + "' must be an array of objects");
        }
        JsonArray array = element.getAsJsonArray();
        for (JsonElement item : array) {
            if (!item.isJsonObject()) {
                throw new ContentException("'" + key + "' must contain only objects");
            }
            result.add(item.getAsJsonObject());
        }
        return result;
    }

    private static String describe(String id) {
        return id == null ? "" : " (bone '" + id + "')";
    }
}
