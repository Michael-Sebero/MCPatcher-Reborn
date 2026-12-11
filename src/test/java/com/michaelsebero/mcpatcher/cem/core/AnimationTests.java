package com.michaelsebero.mcpatcher.cem.core;

import com.michaelsebero.mcpatcher.cem.core.anim.AnimationCompiler;
import com.michaelsebero.mcpatcher.cem.core.anim.AnimationProgram;
import com.michaelsebero.mcpatcher.cem.core.anim.BoneAttribute;
import com.michaelsebero.mcpatcher.cem.core.anim.EntityDataSource;
import com.michaelsebero.mcpatcher.cem.core.anim.EntityVariable;
import com.michaelsebero.mcpatcher.cem.core.anim.RenderParameter;
import com.michaelsebero.mcpatcher.cem.core.jem.AssignmentSource;

import java.util.ArrayList;
import java.util.List;

import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertEquals;
import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertFloat;
import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertTrue;

/** Animation binding (6.2, 6.3), execution order (6.4) and variable lookup (7.4). */
final class AnimationTests {

    private static final String FILE = "minecraft:optifine/cem/test.jem";

    private AnimationTests() {
    }

    /** Fake entity data: every entity variable reads 2, limb_swing reads 0.5, other parameters 3. */
    private static final EntityDataSource FAKE_DATA = new EntityDataSource() {
        @Override
        public float getEntityVariable(EntityVariable variable) {
            return variable == EntityVariable.HEALTH ? 20F : 2F;
        }

        @Override
        public float getRenderParameter(RenderParameter parameter) {
            return parameter == RenderParameter.LIMB_SWING ? 0.5F : 3F;
        }
    };

    private static List<AssignmentSource> assignments(String... pairs) {
        List<AssignmentSource> list = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            list.add(new AssignmentSource(pairs[i], pairs[i + 1]));
        }
        return list;
    }

    private static AnimationCompiler compiler(BoneResolverTests.Fixture f, TestSupport.RecordingLog log,
                                              boolean entityAdapter) {
        return new AnimationCompiler(f.resolver, FAKE_DATA, () -> 100F, entityAdapter, log, FILE);
    }

    static void register(TestSupport suite) {
        suite.test("anim: var.* values persist per entity and are assignable", () -> {
            BoneResolverTests.Fixture f = new BoneResolverTests.Fixture();
            Object[] scope = {"a"};
            EntityDataSource data = new EntityDataSource() {
                @Override
                public float getEntityVariable(EntityVariable variable) {
                    return 0F;
                }

                @Override
                public float getRenderParameter(RenderParameter parameter) {
                    return 0F;
                }

                @Override
                public Object variableScope() {
                    return scope[0];
                }
            };
            AnimationProgram program = new AnimationCompiler(f.resolver, data, () -> 0F, true,
                    new TestSupport.RecordingLog(), FILE).compile(assignments(
                    "var.count", "var.count + 1",
                    "varb.odd", "fmod(var.count, 2) == 1",
                    "global_var.total", "global_var.total + 1",
                    "render.shadow_size", "0.5",
                    "this.tx", "var.count + varb.odd * 10 + render.shadow_size"), f.torso, f.body);
            assertEquals(5, program.size(), "all compiled");
            program.run();
            program.run();
            assertFloat(2.5F, f.torso.get(BoneAttribute.TX), 0F, "entity a after two frames");
            scope[0] = "b";
            program.run();
            assertFloat(11.5F, f.torso.get(BoneAttribute.TX), 0F, "entity b has its own values");
            scope[0] = "a";
            program.run();
            assertFloat(13.5F, f.torso.get(BoneAttribute.TX), 0F, "entity a resumes");
        });

        suite.test("anim: assignments run in order with immediate writes", () -> {
            BoneResolverTests.Fixture f = new BoneResolverTests.Fixture();
            AnimationProgram program = compiler(f, new TestSupport.RecordingLog(), true).compile(assignments(
                    "this.tx", "5",
                    "this.ty", "this.tx * 2",
                    "arm.rx", "this.ty + time",
                    "head:brim.sz", "0.5",
                    "this.tx", "this.tx + 1",
                    "this.oz", "this.oz + 1"), f.torso, f.body);
            assertEquals(6, program.size(), "all compiled");
            program.run();
            assertFloat(6F, f.torso.get(BoneAttribute.TX), 0F, "tx re-assigned");
            assertFloat(10F, f.torso.get(BoneAttribute.TY), 0F, "sees earlier write");
            assertFloat(110F, f.arm.get(BoneAttribute.RX), 0F, "other bone + time");
            assertFloat(0.5F, f.brim.get(BoneAttribute.SZ), 0F, "custom scale written");
            program.run();
            assertFloat(6F, f.torso.get(BoneAttribute.TX), 0F, "same result next frame");
            assertFloat(2F, f.torso.get(BoneAttribute.OZ), 0F, "runs again each frame");
        });

        suite.test("anim: entity variables and render parameters", () -> {
            BoneResolverTests.Fixture f = new BoneResolverTests.Fixture();
            AnimationProgram program = compiler(f, new TestSupport.RecordingLog(), true).compile(assignments(
                    "this.rx", "is_on_ground + health",
                    "this.ry", "limb_swing + age + scale"), f.torso, f.body);
            program.run();
            assertFloat(22F, f.torso.get(BoneAttribute.RX), 0F, "entity variables");
            assertFloat(6.5F, f.torso.get(BoneAttribute.RY), 0F, "render parameters");
        });

        suite.test("anim: render parameters are unknown for block-entity adapters", () -> {
            BoneResolverTests.Fixture f = new BoneResolverTests.Fixture();
            TestSupport.RecordingLog log = new TestSupport.RecordingLog();
            AnimationProgram program = compiler(f, log, false).compile(assignments(
                    "this.rx", "limb_swing",
                    "this.ry", "is_child + 1"), f.torso, f.body);
            assertEquals(1, program.size(), "only the entity-variable assignment survives");
            assertTrue(log.contains("limb_swing"), "warned: " + log);
        });

        suite.test("anim: failing assignments are dropped individually with warnings", () -> {
            BoneResolverTests.Fixture f = new BoneResolverTests.Fixture();
            TestSupport.RecordingLog log = new TestSupport.RecordingLog();
            AnimationProgram program = compiler(f, log, true).compile(assignments(
                    "this.qq", "1",
                    "nobody.rx", "1",
                    "this.rx", "1 +",
                    "this.ry", "nobody.rx",
                    "torso", "1",
                    "this.rz", "3"), f.torso, f.body);
            assertEquals(1, program.size(), "one survivor");
            assertEquals(5, log.messages.size(), "one warning each: " + log);
            for (String message : log.messages) {
                assertTrue(message.startsWith(FILE), "message names the file: " + message);
            }
            assertTrue(log.contains("'nobody.rx'"), "message names the target");
            program.run();
            assertFloat(3F, f.torso.get(BoneAttribute.RZ), 0F, "survivor runs");
        });

        suite.test("anim: all assignments failing yields no program", () -> {
            BoneResolverTests.Fixture f = new BoneResolverTests.Fixture();
            assertEquals(null, compiler(f, new TestSupport.RecordingLog(), true)
                    .compile(assignments("this.rx", "bogus"), f.torso, f.body), "no program");
            assertEquals(null, compiler(f, new TestSupport.RecordingLog(), true)
                    .compile(assignments(), f.torso, f.body), "empty");
        });

        suite.test("anim: vanilla scale reads 1 and writes are ignored with one warning", () -> {
            BoneResolverTests.Fixture f = new BoneResolverTests.Fixture();
            TestSupport.RecordingLog log = new TestSupport.RecordingLog();
            AnimationProgram program = compiler(f, log, true).compile(assignments(
                    "part.sx", "5",
                    "part.sy", "5",
                    "this.tx", "part.sx + head.sz",
                    "part.rx", "0.25"), f.torso, f.body);
            assertEquals(2, program.size(), "scale writes dropped");
            assertEquals(1, log.messages.size(), "warned once: " + log);
            program.run();
            assertFloat(2F, f.torso.get(BoneAttribute.TX), 0F, "vanilla scale reads 1");
            assertFloat(0.25F, f.body.get(BoneAttribute.RX), 0F, "vanilla rotation written");
        });

        suite.test("anim: references to later entries and paths", () -> {
            BoneResolverTests.Fixture f = new BoneResolverTests.Fixture();
            AnimationProgram program = compiler(f, new TestSupport.RecordingLog(), true).compile(assignments(
                    "torso:arm:hand.oy", "1.5",
                    "jaw.rx", "this.rx - 1"), f.hat, f.head);
            program.run();
            assertFloat(1.5F, f.hand.get(BoneAttribute.OY), 0F, "path target in later entry");
            assertFloat(-1F, f.jaw.get(BoneAttribute.RX), 0F, "vanilla part target");
        });
    }
}
