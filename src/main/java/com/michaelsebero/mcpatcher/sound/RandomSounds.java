package com.michaelsebero.mcpatcher.sound;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.random.RandomProperties;
import com.michaelsebero.mcpatcher.random.RandomRule;
import com.michaelsebero.mcpatcher.random.SpawnData;
import com.michaelsebero.mcpatcher.random.Subject;
import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.ISoundEventAccessor;
import net.minecraft.client.audio.ITickableSound;
import net.minecraft.client.audio.Sound;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;

/**
 * Random entity sounds, in the Entity Sound Features layout: for the sound event
 * {@code <ns>:entity.chicken.ambient}, {@code assets/<ns>/esf/entity/chicken/ambient.properties}
 * chooses a variant per entity with the random-entity rules ({@code sounds.N=...}, biomes,
 * names, heights, ...). Variant {@code N} is {@code ambientN.json} (one sounds.json entry) or
 * {@code ambientN.ogg}; variants 0 and 1 are the vanilla sound.
 * <p>
 * Entity sounds arrive from the server as positioned sounds, so the entity is found by the
 * sound's position.
 */
public final class RandomSounds {

    private static final FieldRef REGISTRY = new FieldRef(SoundHandler.class, "soundRegistry", "field_147697_e");

    private static final class Variants {
        final ResourceLocation event;
        final RandomProperties properties;
        final Map<Integer, ResourceLocation> accessors;

        Variants(ResourceLocation event, RandomProperties properties, Map<Integer, ResourceLocation> accessors) {
            this.event = event;
            this.properties = properties;
            this.accessors = accessors;
        }
    }

    private static volatile Map<ResourceLocation, Variants> variants = Collections.emptyMap();

    private RandomSounds() {
    }

    public static void reload() {
        variants = Collections.emptyMap();
        if (!MCPConfig.randomSounds) {
            return;
        }
        SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
        Object registryObject = handler == null ? null : REGISTRY.get(handler);
        if (!(registryObject instanceof SoundRegistry)) {
            return;
        }
        SoundRegistry registry = (SoundRegistry) registryObject;
        Map<ResourceLocation, Variants> found = new HashMap<>();
        for (ResourceLocation file : Resources.list("esf", ".properties")) {
            try {
                Variants v = load(file, registry);
                if (v != null) {
                    found.put(v.event, v);
                }
            } catch (RuntimeException e) {
                MCPLog.warn("{}: {}", file, e.toString());
            }
        }
        if (!found.isEmpty()) {
            MCPLog.info("Loaded random sounds for {} sound events", found.size());
        }
        variants = found;
    }

    @Nullable
    private static Variants load(ResourceLocation file, SoundRegistry registry) {
        String path = file.getPath();
        String prefix = path.substring(0, path.length() - ".properties".length());
        String eventPath = prefix.substring("esf/".length()).replace('/', '.');
        ResourceLocation event = new ResourceLocation(file.getNamespace(), eventPath);
        Properties p = Resources.properties(file);
        if (p == null) {
            return null;
        }
        RandomProperties properties = RandomProperties.parse(p, RandomProperties.SOUND_KEYS, file.toString());
        if (properties == null) {
            return null;
        }
        TreeSet<Integer> suffixes = new TreeSet<>();
        for (RandomRule rule : properties.getRules()) {
            for (int v : rule.getVariants()) {
                if (v > 1) {
                    suffixes.add(v);
                }
            }
        }
        Map<Integer, ResourceLocation> accessors = new HashMap<>();
        for (int suffix : suffixes) {
            ResourceLocation id = new ResourceLocation("mcpatcher", "esf/" + event.getNamespace() + "/" + eventPath + "/" + suffix);
            SoundEventAccessor accessor = new SoundEventAccessor(id, null);
            ResourceLocation json = new ResourceLocation(file.getNamespace(), prefix + suffix + ".json");
            ResourceLocation ogg = new ResourceLocation(file.getNamespace(), prefix + suffix + ".ogg");
            String text = Resources.text(json);
            if (text != null) {
                addFromJson(accessor, json, text, registry);
            } else if (Resources.exists(ogg)) {
                accessor.addSound(new PathSound(ogg, 1.0F, 1.0F, 1, false));
            } else {
                MCPLog.warn("{}: sound variant {} not found ({} or {})", file, suffix, json, ogg);
                continue;
            }
            if (accessor.getWeight() <= 0 && text != null) {
                MCPLog.warn("{}: {} has no usable sounds", file, json);
                continue;
            }
            registry.add(accessor);
            accessors.put(suffix, id);
        }
        if (accessors.isEmpty()) {
            return null;
        }
        MCPLog.debug("Random sounds for {}: variants {}", event, accessors.keySet());
        return new Variants(event, properties, accessors);
    }

    private static void addFromJson(SoundEventAccessor accessor, ResourceLocation json, String text, SoundRegistry registry) {
        JsonElement root = new JsonParser().parse(text);
        JsonArray sounds = root.isJsonObject() ? JsonUtils.getJsonArray(root.getAsJsonObject(), "sounds", new JsonArray())
                : root.isJsonArray() ? root.getAsJsonArray() : new JsonArray();
        for (JsonElement element : sounds) {
            String name;
            float volume = 1.0F;
            float pitch = 1.0F;
            int weight = 1;
            boolean stream = false;
            boolean isEvent = false;
            if (element.isJsonPrimitive()) {
                name = element.getAsString();
            } else if (element.isJsonObject()) {
                JsonObject o = element.getAsJsonObject();
                name = JsonUtils.getString(o, "name");
                volume = JsonUtils.getFloat(o, "volume", 1.0F);
                pitch = JsonUtils.getFloat(o, "pitch", 1.0F);
                weight = JsonUtils.getInt(o, "weight", 1);
                stream = JsonUtils.getBoolean(o, "stream", false);
                isEvent = "event".equals(JsonUtils.getString(o, "type", "file"));
            } else {
                continue;
            }
            ResourceLocation location = new ResourceLocation(name.contains(":") ? name : json.getNamespace() + ":" + name);
            if (isEvent) {
                accessor.addSound(new EventReference(registry, location, weight));
                continue;
            }
            ResourceLocation esf = new ResourceLocation(location.getNamespace(), "esf/" + location.getPath() + ".ogg");
            ResourceLocation vanilla = new ResourceLocation(location.getNamespace(), "sounds/" + location.getPath() + ".ogg");
            if (Resources.exists(esf)) {
                accessor.addSound(new PathSound(esf, volume, pitch, weight, stream));
            } else if (Resources.exists(vanilla)) {
                accessor.addSound(new Sound(location.toString(), volume, pitch, weight, Sound.Type.FILE, stream));
            } else {
                MCPLog.warn("{}: sound file {} not found", json, location);
            }
        }
    }

    /** A sound entry of type "event": plays a random sound of another sound event. */
    private static final class EventReference implements ISoundEventAccessor<Sound> {
        private final SoundRegistry registry;
        private final ResourceLocation event;
        private final int weight;

        EventReference(SoundRegistry registry, ResourceLocation event, int weight) {
            this.registry = registry;
            this.event = event;
            this.weight = weight;
        }

        @Override
        public int getWeight() {
            SoundEventAccessor accessor = registry.getObject(event);
            return accessor == null ? 0 : weight;
        }

        @Override
        public Sound cloneEntry() {
            SoundEventAccessor accessor = registry.getObject(event);
            return accessor == null ? SoundHandler.MISSING_SOUND : accessor.cloneEntry();
        }
    }

    /**
     * Swaps a sound about to play for the variant chosen for the entity that made it.
     *
     * @return the sound to play (the same instance when nothing changes)
     */
    public static ISound onPlay(ISound sound) {
        Map<ResourceLocation, Variants> map = variants;
        if (map.isEmpty() || sound == null || sound instanceof ITickableSound || sound instanceof VariantSound) {
            return sound;
        }
        Variants v = map.get(sound.getSoundLocation());
        if (v == null) {
            return sound;
        }
        Entity entity = findEntity(sound);
        if (entity == null) {
            return sound;
        }
        int variant = v.properties.select(Subject.of(entity));
        if (entity instanceof SpawnData) {
            ((SpawnData) entity).mcpatcher$setSoundSuffix(variant);
        }
        ResourceLocation accessor = v.accessors.get(variant);
        return accessor == null ? sound : new VariantSound(sound, accessor);
    }

    @Nullable
    private static Entity findEntity(ISound sound) {
        World world = Minecraft.getMinecraft().world;
        if (world == null) {
            return null;
        }
        double x = sound.getXPosF();
        double y = sound.getYPosF();
        double z = sound.getZPosF();
        // server sound packets keep positions to 1/8 block
        double r = 0.25;
        Entity best = null;
        double bestDistance = r * r * 3.0;
        for (Entity e : world.getEntitiesWithinAABB(Entity.class, new AxisAlignedBB(x - r, y - r, z - r, x + r, y + r, z + r))) {
            double dx = e.posX - x;
            double dy = e.posY - y;
            double dz = e.posZ - z;
            double d = dx * dx + dy * dy + dz * dz;
            if (d <= bestDistance) {
                bestDistance = d;
                best = e;
            }
        }
        return best;
    }
}
