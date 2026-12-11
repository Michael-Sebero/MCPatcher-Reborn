package com.michaelsebero.mcpatcher.cem;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Swaps renderers in one class-to-renderer map ({@code RenderManager.entityRenderMap} or
 * {@code TileEntityRendererDispatcher.renderers}) and puts the originals back (spec 3.3).
 *
 * <p>The original of a key is remembered the first time the key is replaced and kept across
 * reloads. Both vanilla maps also cache renderer lookups for subclasses under the subclass key;
 * such cache entries pointing at a replaced original or at one of our renderers are dropped so
 * that the next lookup resolves them again.
 */
final class RendererSwapper {

    private final Map<Class<?>, Object> originals = new HashMap<>();
    private final Set<Class<?>> installedKeys = new HashSet<>();
    private final Set<Object> installedRenderers = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * Restores every key replaced by the last load.
     *
     * @return the original renderers that were put back
     */
    Set<Object> restore(Map<Class<?>, Object> map) {
        Set<Object> restored = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Class<?> key : installedKeys) {
            Object original = originals.get(key);
            if (original == null) {
                map.remove(key);
            } else {
                map.put(key, original);
                restored.add(original);
            }
        }
        removeValues(map, installedRenderers, null);
        installedKeys.clear();
        installedRenderers.clear();
        return restored;
    }

    void install(Map<Class<?>, Object> map, Class<?> key, Object renderer) {
        if (!originals.containsKey(key)) {
            originals.put(key, map.get(key));
        }
        Object original = originals.get(key);
        map.put(key, renderer);
        if (original != null) {
            removeValues(map, Collections.singleton(original), key);
        }
        installedKeys.add(key);
        installedRenderers.add(renderer);
    }

    /**
     * Removes cache entries whose value is one of {@code values}; with a {@code superKey}, only
     * entries for strict subclasses of it.
     */
    private static void removeValues(Map<Class<?>, Object> map, Set<Object> values, Class<?> superKey) {
        if (values.isEmpty()) {
            return;
        }
        Set<Object> identities = Collections.newSetFromMap(new IdentityHashMap<>());
        identities.addAll(values);
        Iterator<Map.Entry<Class<?>, Object>> entries = map.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<Class<?>, Object> entry = entries.next();
            Class<?> key = entry.getKey();
            if (!identities.contains(entry.getValue())) {
                continue;
            }
            if (superKey == null || (key != superKey && superKey.isAssignableFrom(key))) {
                entries.remove();
            }
        }
    }
}
