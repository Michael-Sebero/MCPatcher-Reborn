package com.michaelsebero.mcpatcher.cem.core;

import com.michaelsebero.mcpatcher.cem.core.jem.PathResolver;
import com.michaelsebero.mcpatcher.cem.core.jem.ResourceId;

import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertEquals;

/** Path resolution examples of spec 4.3. */
final class PathResolverTests {

    private PathResolverTests() {
    }

    static void register(TestSupport suite) {
        String[][] examples = {
            {"creeper_tex", ".png", "minecraft:optifine/cem/creeper_tex.png"},
            {"./sub/wing.jpm", ".jpm", "minecraft:optifine/cem/sub/wing.jpm"},
            {"~/cem/shared/head", ".jpm", "minecraft:optifine/cem/shared/head.jpm"},
            {"textures/entity/pig/pig.png", ".png", "minecraft:textures/entity/pig/pig.png"},
            {"mymod:textures/x", ".png", "mymod:textures/x.png"},
        };
        for (String[] example : examples) {
            suite.test("path: " + example[0], () -> assertEquals(example[2],
                    PathResolver.resolve("optifine/cem", example[0], example[1]).toString(), example[0]));
        }
        suite.test("path: resource id directory", () -> {
            ResourceId id = ResourceId.parse("minecraft:optifine/cem/pig.jem");
            assertEquals("optifine/cem", id.getDirectory(), "directory");
            assertEquals("minecraft", ResourceId.parse("optifine/cem/x.png").getNamespace(), "default namespace");
        });
    }
}
