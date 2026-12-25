package com.michaelsebero.mcpatcher.sky;

import com.michaelsebero.mcpatcher.cem.core.TestSupport.TestBody;

import java.util.Collections;

import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertEquals;
import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertFloat;
import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertTrue;

/** Runs the custom sky tests; exits with status 1 if any test fails. */
public final class SkyTestRunner {

    private static int passed;
    private static int failed;

    private SkyTestRunner() {
    }

    public static void main(String[] args) {
        test("keyframes interpolate between times", () -> {
            Keyframes k = Keyframes.parse("06:00=0 07:00=1 18:00=1 19:00=0", 1, 24000);
            assertFloat(0.0F, k.at(0)[0], 1.0E-5F, "06:00");
            assertFloat(0.5F, k.at(500)[0], 1.0E-5F, "06:30");
            assertFloat(1.0F, k.at(6000)[0], 1.0E-5F, "noon");
            assertFloat(0.25F, k.at(12750)[0], 1.0E-5F, "18:45");
            assertFloat(0.0F, k.at(18000)[0], 1.0E-5F, "midnight");
        });
        test("keyframes wrap around the end of the cycle", () -> {
            Keyframes k = Keyframes.parse("23000=0 1000=1", 1, 24000);
            assertFloat(0.25F, k.at(23500)[0], 1.0E-5F, "before the wrap");
            assertFloat(0.75F, k.at(500)[0], 1.0E-5F, "after the wrap");
            assertFloat(0.75F, k.at(24500)[0], 1.0E-5F, "next cycle");
            assertFloat(0.25F, k.at(-500)[0], 1.0E-5F, "negative time");
        });
        test("a single keyframe is constant", () -> {
            Keyframes k = Keyframes.parse("6000=0.4", 1, 24000);
            assertFloat(0.4F, k.at(0)[0], 1.0E-5F, "before");
            assertFloat(0.4F, k.at(6000)[0], 1.0E-5F, "at");
            assertFloat(0.4F, k.at(20000)[0], 1.0E-5F, "after");
            assertFloat(3.0F, Keyframes.constant(1, 2, 3).at(123.4)[2], 1.0E-5F, "constant");
        });
        test("keyframes hold vectors and use their duration", () -> {
            Keyframes k = Keyframes.parse("0=0,0,-90 50=0,180,90", 3, 100);
            float[] v = k.at(125);
            assertFloat(90.0F, v[1], 1.0E-4F, "y");
            assertFloat(0.0F, v[2], 1.0E-4F, "z");
        });
        test("invalid keyframes are rejected", () -> {
            rejects(() -> Keyframes.parse("06:00", 1, 24000));
            rejects(() -> Keyframes.parse("noon=1", 1, 24000));
            rejects(() -> Keyframes.parse("24000=1", 1, 24000));
            rejects(() -> Keyframes.parse("0=x", 1, 24000));
            rejects(() -> Keyframes.parse("0=1,2", 3, 24000));
        });
        test("frames follow their durations", () -> {
            SpriteSheet s = new SpriteSheet(2, 2, 50, Collections.singletonMap(2, 100L), false);
            assertEquals(0, s.at(49).frame, "first");
            assertEquals(1, s.at(50).frame, "second starts");
            assertEquals(1, s.at(149).frame, "second lasts longer");
            assertEquals(3, s.at(200).frame, "last");
            assertEquals(0, s.at(200).next, "wraps");
            assertEquals(0, s.at(250).frame, "repeats");
            assertFloat(0.0F, s.at(25).blend, 0.0F, "no interpolation");
        });
        test("interpolated frames blend", () -> {
            SpriteSheet s = new SpriteSheet(1, 2, 100, Collections.emptyMap(), true);
            assertFloat(0.25F, s.at(125).blend, 1.0E-5F, "blend");
            assertEquals(1, s.at(125).frame, "frame");
            assertFloat(0.0F, SpriteSheet.STILL.at(125).blend, 0.0F, "still");
        });
        test("frames run down the columns", () -> {
            SpriteSheet s = new SpriteSheet(2, 4, 50, Collections.emptyMap(), false);
            assertFloat(0.0F, (float) s.u(3, 0), 1.0E-6F, "u of frame 4");
            assertFloat(0.75F, (float) s.v(3, 0), 1.0E-6F, "v of frame 4");
            assertFloat(0.5F, (float) s.u(4, 0), 1.0E-6F, "u of frame 5");
            assertFloat(0.25F, (float) s.v(4, 1), 1.0E-6F, "v of frame 5");
        });
        test("the full region gives OptiFine's texture coordinates", () -> {
            for (int face = 0; face < 6; face++) {
                SkyRegion.Patch p = SkyRegion.FULL.onFace(face);
                assertFloat(0.0F, (float) p.x0, 1.0E-6F, "x0");
                assertFloat(1.0F, (float) p.x1, 1.0E-6F, "x1");
                assertFloat(0.0F, (float) p.y0, 1.0E-6F, "y0");
                assertFloat(1.0F, (float) p.y1, 1.0E-6F, "y1");
                assertFloat(face % 3 / 3.0F, (float) p.s0, 1.0E-6F, "s0");
                assertFloat((face % 3 + 1) / 3.0F, (float) p.s1, 1.0E-6F, "s1");
                assertFloat(face / 3 / 2.0F, (float) p.t0, 1.0E-6F, "t0");
                assertFloat((face / 3 + 1) / 2.0F, (float) p.t1, 1.0E-6F, "t1");
            }
        });
        test("a region covers only its part of the faces", () -> {
            SkyRegion r = SkyRegion.parse("0.3333 0 0.6667 0.25");
            assertTrue(r.onFace(0) == null && r.onFace(2) == null && r.onFace(4) == null, "other faces");
            SkyRegion.Patch p = r.onFace(1);
            assertFloat(0.5F, (float) p.y1, 1.0E-4F, "half of the face");
            assertFloat(1.0F, (float) p.t1, 1.0E-4F, "whole texture");
            rejects(() -> SkyRegion.parse("0 0 1"));
            rejects(() -> SkyRegion.parse("0.5 0 0.5 1"));
            rejects(() -> SkyRegion.parse("0 0 1 2"));
        });
        test("layer colors mix over the base color", () -> {
            CustomSky.Tint tint = new CustomSky.Tint();
            tint.mix(-1, 1.0F);
            assertTrue(!tint.isSet(), "no color");
            tint.mix(0xFF0000, 0.5F);
            tint.mix(0x0000FF, 0.5F);
            assertFloat(0.5F, tint.red(1.0F), 1.0E-5F, "red");
            assertFloat(0.25F, tint.green(1.0F), 1.0E-5F, "green");
            assertFloat(0.5F, tint.blue(0.0F), 1.0E-5F, "blue");
        });

        System.out.println("Sky tests run: " + (passed + failed) + ", passed: " + passed + ", failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void test(String name, TestBody body) {
        try {
            body.run();
            passed++;
        } catch (Throwable error) {
            failed++;
            System.out.println("FAIL " + name + ": " + error);
        }
    }

    private static void rejects(Runnable parse) {
        try {
            parse.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("invalid text was accepted");
    }
}
