package com.michaelsebero.mcpatcher.cem.core.jem;

import com.michaelsebero.mcpatcher.cem.core.ContentLog;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads {@code .jem} files, including {@code baseId} / {@code model} merging and {@code id}
 * registration (spec 4, 4.1), into neutral {@link JemFile} objects.
 */
public final class JemLoader {

    private final ResourceReader reader;
    private final ContentLog log;

    public JemLoader(ResourceReader reader, ContentLog log) {
        this.reader = reader;
        this.log = log;
    }

    /**
     * @return the loaded file, or {@code null} if the resource does not exist
     * @throws ContentException if the file as a whole is unusable (unreadable, not a JSON object,
     *                          missing {@code models}, bad {@code textureSize})
     */
    public JemFile load(ResourceId location) throws ContentException {
        String file = location.toString();
        String text;
        try {
            text = reader.read(location);
        } catch (IOException e) {
            throw new ContentException("Cannot read: " + e.getMessage(), e);
        }
        if (text == null) {
            return null;
        }
        JsonObject root = JsonValues.parseObject(text);
        String basePath = location.getDirectory();

        String texturePath = JsonValues.getString(root, "texture", null);
        ResourceId texture = texturePath == null ? null : PathResolver.resolve(basePath, texturePath, ".png");
        int[] textureSize = JsonValues.getInts(root, "textureSize", 2, null);
        float shadowSize = JsonValues.getFloat(root, "shadowSize", -1.0F);
        if (shadowSize < 0.0F) {
            shadowSize = -1.0F;
        }

        JsonElement models = root.get("models");
        if (models == null || !models.isJsonArray()) {
            throw new ContentException("Missing or invalid 'models' array");
        }

        BoneSpecParser boneParser = new BoneSpecParser(log, file);
        Map<String, JsonObject> idMap = new HashMap<>();
        List<ModelEntry> entries = new ArrayList<>();
        int index = 0;
        for (JsonElement element : models.getAsJsonArray()) {
            index++;
            if (!element.isJsonObject()) {
                log.warn(file, "Model entry #" + index + " is not an object, skipped");
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            preprocess(entry, idMap, basePath, file);
            ModelEntry parsed = parseEntry(entry, boneParser, file, index);
            if (parsed != null) {
                entries.add(parsed);
            }
        }
        return new JemFile(location, texture, textureSize, shadowSize, entries);
    }

    /** Applies {@code baseId}, then {@code model}, then {@code id} registration, in that order. */
    private void preprocess(JsonObject entry, Map<String, JsonObject> idMap, String basePath, String file) {
        String baseId = optionalString(entry, "baseId", file);
        if (baseId != null) {
            JsonObject base = idMap.get(baseId);
            if (base == null) {
                log.warn(file, "BaseID not found: " + baseId);
            } else {
                JsonValues.copyMissing(base, entry);
            }
        }

        String modelPath = optionalString(entry, "model", file);
        if (modelPath != null) {
            ResourceId modelId = PathResolver.resolve(basePath, modelPath, ".jpm");
            JsonObject model = loadModelFile(modelId, file);
            if (model != null) {
                JsonValues.copyMissing(model, entry);
            }
        }

        String id = optionalString(entry, "id", file);
        if (id != null) {
            if (id.isEmpty()) {
                log.warn(file, "Empty model ID");
            } else if (idMap.containsKey(id)) {
                log.warn(file, "Duplicate model ID: " + id);
            } else {
                idMap.put(id, entry);
            }
        }
    }

    private JsonObject loadModelFile(ResourceId modelId, String file) {
        try {
            String text = reader.read(modelId);
            if (text == null) {
                log.warn(file, "Model not found: " + modelId);
                return null;
            }
            return JsonValues.parseObject(text);
        } catch (IOException e) {
            log.warn(file, "Cannot read model " + modelId + ": " + e.getMessage());
        } catch (ContentException e) {
            log.warn(file, "Invalid model " + modelId + ": " + e.getMessage());
        }
        return null;
    }

    private ModelEntry parseEntry(JsonObject entry, BoneSpecParser boneParser, String file, int index) {
        try {
            String part = JsonValues.getString(entry, "part", null);
            if (part == null) {
                log.warn(file, "Model entry #" + index + " has no 'part', skipped");
                return null;
            }
            boolean attach = JsonValues.getBoolean(entry, "attach", false);
            BoneSpec bone = boneParser.parse(entry);
            return new ModelEntry(part, attach, bone, parseAnimations(entry, file, part));
        } catch (ContentException e) {
            log.warn(file, "Model entry #" + index + " skipped: " + e.getMessage());
            return null;
        }
    }

    private List<AssignmentSource> parseAnimations(JsonObject entry, String file, String part) {
        List<AssignmentSource> assignments = new ArrayList<>();
        JsonElement animations = entry.get("animations");
        if (animations == null || animations.isJsonNull()) {
            return assignments;
        }
        if (!animations.isJsonArray()) {
            log.warn(file, "'animations' of part " + part + " is not an array, ignored");
            return assignments;
        }
        for (JsonElement group : animations.getAsJsonArray()) {
            if (!group.isJsonObject()) {
                log.warn(file, "Animation of part " + part + " is not an object, ignored");
                continue;
            }
            for (Map.Entry<String, JsonElement> member : group.getAsJsonObject().entrySet()) {
                JsonElement value = member.getValue();
                if (value.isJsonPrimitive()) {
                    // numbers and booleans are accepted as constant expressions, as in EMF
                    assignments.add(new AssignmentSource(member.getKey(), value.getAsString()));
                } else {
                    log.warn(file, "Animation '" + member.getKey() + "': expression must be a string, skipped");
                }
            }
        }
        return assignments;
    }

    /** Reads an optional string key used during pre-processing; a wrong type is warned and ignored. */
    private String optionalString(JsonObject entry, String key, String file) {
        try {
            return JsonValues.getString(entry, key, null);
        } catch (ContentException e) {
            log.warn(file, e.getMessage());
            return null;
        }
    }
}
