package com.michaelsebero.mcpatcher.cem.core;

import com.michaelsebero.mcpatcher.cem.core.jem.BoneSpec;
import com.michaelsebero.mcpatcher.cem.core.jem.BoxSpec;
import com.michaelsebero.mcpatcher.cem.core.jem.ContentException;
import com.michaelsebero.mcpatcher.cem.core.jem.JemFile;
import com.michaelsebero.mcpatcher.cem.core.jem.JemLoader;
import com.michaelsebero.mcpatcher.cem.core.jem.ModelEntry;
import com.michaelsebero.mcpatcher.cem.core.jem.ResourceId;

import java.util.HashMap;
import java.util.Map;

import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertEquals;
import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertFloat;
import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertTrue;

/** JEM/JPM loading: merge rules (4.1), file-level failures, bone geometry (5), animations (6). */
final class JemLoaderTests {

    private static final ResourceId JEM = ResourceId.parse("minecraft:optifine/cem/test.jem");
    private static final float HALF_PI = (float) (Math.PI / 2);

    private JemLoaderTests() {
    }

    /** In-memory resources; JSON may use single quotes for readability. */
    private static final class Resources {
        final Map<String, String> files = new HashMap<>();
        final TestSupport.RecordingLog log = new TestSupport.RecordingLog();

        Resources put(String location, String json) {
            files.put(location, json.replace('\'', '"'));
            return this;
        }

        JemFile load() throws ContentException {
            return new JemLoader(id -> files.get(id.toString()), log).load(JEM);
        }

        JemFile loadJem(String json) throws ContentException {
            put(JEM.toString(), json);
            return load();
        }
    }

    static void register(TestSupport suite) {
        suite.test("jem: geometry example of spec 5", () -> {
            JemFile file = new Resources().loadJem("{'models':[{'part':'body','invertAxis':'xy',"
                    + "'coordinates':[-4,0,-2,8,12,4],'translate':[1,24,3],'rotate':[90,0,0]}]}");
            BoneSpec bone = only(file).getBone();
            BoxSpec box = bone.getBoxes().get(0);
            assertFloat(-4F, box.getX(), 0F, "x");
            assertFloat(-12F, box.getY(), 0F, "y");
            assertFloat(-2F, box.getZ(), 0F, "z");
            assertFloat(8F, box.getWidth(), 0F, "w");
            assertFloat(12F, box.getHeight(), 0F, "h");
            assertFloat(4F, box.getDepth(), 0F, "d");
            assertFloat(-1F, bone.getPivotX(), 0F, "pivot x");
            assertFloat(-24F, bone.getPivotY(), 0F, "pivot y");
            assertFloat(3F, bone.getPivotZ(), 0F, "pivot z");
            assertFloat(-HALF_PI, bone.getRotationX(), 1e-6F, "rx");
        });

        suite.test("jem: bone keys, box order, submodels, defaults", () -> {
            JemFile file = new Resources().loadJem("{'models':[{'part':'head','id':'top','mirrorTexture':'u',"
                    + "'scale':0.5,'textureOffset':[2,3],'coordinates':[0,0,0,1.9,2,3],'sizeAdd':0.25,"
                    + "'boxes':[{'coordinates':[1,1,1,1,1,1]},{'textureOffset':[7,8],'coordinates':[2,2,2,1,1,1],"
                    + "'sizeAdd':0.5},{'textureOffset':[9,9]}],"
                    + "'submodel':{'id':'a'},'submodels':[{'id':'b','submodels':[{'id':'c'}]}]}]}");
            BoneSpec bone = only(file).getBone();
            assertEquals("top", bone.getId(), "id");
            assertTrue(bone.isMirrorTexture(), "mirror");
            assertFloat(0.5F, bone.getScale(), 0F, "scale");
            assertEquals(3, bone.getBoxes().size(), "box without coordinates skipped");
            BoxSpec shorthand = bone.getBoxes().get(0);
            assertFloat(1.9F, shorthand.getWidth(), 0F, "fractional size kept");
            assertEquals(null, shorthand.getFaceUvs(), "no face uvs");
            assertFloat(0.25F, shorthand.getSizeAdd(), 0F, "shorthand sizeAdd");
            assertEquals(2, shorthand.getTextureU(), "shorthand u");
            BoxSpec inherited = bone.getBoxes().get(1);
            assertEquals(3, inherited.getTextureV(), "box falls back to bone texture offset");
            assertFloat(0F, inherited.getSizeAdd(), 0F, "box sizeAdd default");
            BoxSpec own = bone.getBoxes().get(2);
            assertEquals(7, own.getTextureU(), "own u");
            assertFloat(0.5F, own.getSizeAdd(), 0F, "own sizeAdd");
            assertEquals(2, bone.getChildren().size(), "children");
            assertEquals("a", bone.getChildren().get(0).getId(), "submodel first");
            assertEquals("b", bone.getChildren().get(1).getId(), "then submodels");
            assertEquals("c", bone.getChildren().get(1).getChildren().get(0).getId(), "nested");
            assertFloat(1F, bone.getChildren().get(0).getScale(), 0F, "default scale");
        });

        suite.test("jem: per-face uvs", () -> {
            JemFile file = new Resources().loadJem("{'models':[{'part':'head','boxes':[{'coordinates':[0,0,0,2,1,0],"
                    + "'uvNorth':[14,22,16,23],'uvEast':[0.3,1,1,2]}]}]}");
            BoxSpec box = only(file).getBone().getBoxes().get(0);
            float[][] faces = box.getFaceUvs();
            assertEquals(6, faces.length, "six faces");
            assertEquals(null, faces[0], "no down face");
            assertFloat(16F, faces[2][2], 0F, "north u2");
            assertFloat(0.3F, faces[5][0], 0F, "east u1 fractional");
            assertFloat(0F, box.getDepth(), 0F, "flat box");
        });

        suite.test("jem: invertAxis is not inherited by submodels", () -> {
            JemFile file = new Resources().loadJem("{'models':[{'part':'head','invertAxis':'x',"
                    + "'translate':[1,0,0],'submodel':{'translate':[1,0,0],'coordinates':[1,0,0,2,1,1]}}]}");
            BoneSpec bone = only(file).getBone();
            BoneSpec child = bone.getChildren().get(0);
            assertFloat(-1F, bone.getPivotX(), 0F, "parent inverted");
            assertFloat(1F, child.getPivotX(), 0F, "child not inverted");
            assertFloat(1F, child.getBoxes().get(0).getX(), 0F, "child box not inverted");
        });

        suite.test("jem: baseId copies missing keys except id, existing keys win", () -> {
            Resources resources = new Resources();
            JemFile file = resources.loadJem("{'models':["
                    + "{'part':'head','id':'base','translate':[1,2,3],'scale':2,'coordinates':[0,0,0,1,1,1]},"
                    + "{'part':'body','baseId':'base','scale':3}]}");
            assertEquals(2, file.getEntries().size(), "entries");
            ModelEntry derived = file.getEntries().get(1);
            assertEquals("body", derived.getPart(), "own part kept");
            assertEquals(null, derived.getBone().getId(), "id not copied");
            assertFloat(3F, derived.getBone().getScale(), 0F, "own scale wins");
            assertFloat(2F, derived.getBone().getPivotY(), 0F, "translate inherited");
            assertEquals(1, derived.getBone().getBoxes().size(), "coordinates inherited");
            assertTrue(resources.log.messages.isEmpty(), "no warnings: " + resources.log);
        });

        suite.test("jem: baseId only sees earlier entries", () -> {
            Resources resources = new Resources();
            JemFile file = resources.loadJem("{'models':[{'part':'body','baseId':'later'},"
                    + "{'part':'head','id':'later','scale':2}]}");
            assertTrue(resources.log.contains("BaseID not found"), "warned: " + resources.log);
            assertFloat(1F, file.getEntries().get(0).getBone().getScale(), 0F, "nothing inherited");
            assertEquals(2, file.getEntries().size(), "both entries load");
        });

        suite.test("jem: model (.jpm) merge, id not copied, entry keys win", () -> {
            Resources resources = new Resources()
                    .put("minecraft:optifine/cem/wing.jpm", "{'id':'jpmId','scale':4,'translate':[5,6,7],"
                            + "'textureSize':[64,64],'submodels':[{'id':'tip'}]}");
            JemFile file = resources.loadJem("{'models':[{'part':'body','id':'w','model':'wing','scale':2}]}");
            BoneSpec bone = only(file).getBone();
            assertEquals("w", bone.getId(), "entry id kept");
            assertFloat(2F, bone.getScale(), 0F, "entry key wins");
            assertFloat(6F, bone.getPivotY(), 0F, "jpm key copied");
            assertEquals("tip", bone.getChildren().get(0).getId(), "jpm submodels copied");
        });

        suite.test("jem: model paths resolve relative to the jem directory", () -> {
            Resources resources = new Resources()
                    .put("minecraft:optifine/cem/sub/a.jpm", "{'scale':5}")
                    .put("minecraft:optifine/shared/b.jpm", "{'scale':6}");
            JemFile file = resources.loadJem("{'models':[{'part':'head','model':'./sub/a.jpm'},"
                    + "{'part':'body','model':'~/shared/b'}]}");
            assertFloat(5F, file.getEntries().get(0).getBone().getScale(), 0F, "./ path");
            assertFloat(6F, file.getEntries().get(1).getBone().getScale(), 0F, "~/ path");
        });

        suite.test("jem: baseId is applied before model", () -> {
            Resources resources = new Resources().put("minecraft:optifine/cem/m.jpm", "{'scale':9,'rotate':[0,90,0]}");
            JemFile file = resources.loadJem("{'models':[{'part':'head','id':'b','scale':2},"
                    + "{'part':'body','baseId':'b','model':'m'}]}");
            BoneSpec bone = file.getEntries().get(1).getBone();
            assertFloat(2F, bone.getScale(), 0F, "base value wins over jpm");
            assertFloat(HALF_PI, bone.getRotationY(), 1e-6F, "jpm fills the rest");
        });

        suite.test("jem: missing and malformed model files warn and continue", () -> {
            Resources resources = new Resources().put("minecraft:optifine/cem/bad.jpm", "{not json");
            JemFile file = resources.loadJem("{'models':[{'part':'head','model':'missing'},"
                    + "{'part':'body','model':'bad'}]}");
            assertTrue(resources.log.contains("Model not found"), "missing warned: " + resources.log);
            assertTrue(resources.log.contains("bad.jpm"), "malformed warned: " + resources.log);
            assertEquals(2, file.getEntries().size(), "entries still load");
        });

        suite.test("jem: empty and duplicate ids", () -> {
            Resources resources = new Resources();
            JemFile file = resources.loadJem("{'models':[{'part':'head','id':'','scale':7},"
                    + "{'part':'head','id':'dup','scale':2},{'part':'body','id':'dup','scale':3},"
                    + "{'part':'leg1','baseId':'dup'}]}");
            assertTrue(resources.log.contains("Empty model ID"), "empty warned");
            assertTrue(resources.log.contains("Duplicate model ID"), "duplicate warned");
            assertFloat(2F, file.getEntries().get(3).getBone().getScale(), 0F, "first registration kept");
            assertEquals(4, file.getEntries().size(), "all entries load");
        });

        suite.test("jem: broken entries are skipped, others load", () -> {
            Resources resources = new Resources();
            JemFile file = resources.loadJem("{'models':[{'id':'nopart'},{'part':'head','translate':[1,2]},"
                    + "{'part':'body','submodels':[{'rotate':[1]}]},{'part':'leg1'}, 5]}");
            assertEquals(1, file.getEntries().size(), "only the valid entry");
            assertEquals("leg1", file.getEntries().get(0).getPart(), "valid entry");
            assertEquals(4, resources.log.messages.size(), "one warning per broken entry: " + resources.log);
        });

        suite.test("jem: file-level properties", () -> {
            JemFile file = new Resources().loadJem("{'texture':'tex','textureSize':[128,64],'shadowSize':0.4,"
                    + "'unknown':true,'models':[]}");
            assertEquals("minecraft:optifine/cem/tex.png", String.valueOf(file.getTexture()), "texture");
            assertEquals(128, file.getTextureWidth(), "width");
            assertEquals(64, file.getTextureHeight(), "height");
            assertFloat(0.4F, file.getShadowSize(), 1e-6F, "shadow");
            JemFile defaults = new Resources().loadJem("{'shadowSize':-3,'models':[]}");
            assertTrue(defaults.getShadowSize() < 0, "negative shadow means default");
            assertTrue(!defaults.hasTextureSize(), "no texture size");
            assertEquals(null, defaults.getTexture(), "no texture");
        });

        suite.test("jem: file-level failures", () -> {
            expectFileError("{'textureSize':[64],'models':[]}");
            expectFileError("{'texture':'x'}");
            expectFileError("{'models':{}}");
            expectFileError("[1,2]");
            expectFileError("{broken");
            assertEquals(null, new Resources().load(), "missing resource yields null");
        });

        suite.test("jem: animations collected in order, numbers accepted, objects skipped", () -> {
            Resources resources = new Resources();
            JemFile file = resources.loadJem("{'models':[{'part':'head','animations':["
                    + "{'this.rx':'1','this.ry':2,'this.sx':{},'this.rz':'3'},{'head.tx':'4'}]}]}");
            ModelEntry entry = only(file);
            assertEquals(4, entry.getAssignments().size(), "assignments");
            assertEquals("this.rx", entry.getAssignments().get(0).getTarget(), "first");
            assertEquals("2", entry.getAssignments().get(1).getExpression(), "number as constant");
            assertEquals("this.rz", entry.getAssignments().get(2).getTarget(), "third");
            assertEquals("4", entry.getAssignments().get(3).getExpression(), "fourth");
            assertTrue(resources.log.contains("this.sx"), "warned about object: " + resources.log);
        });

        suite.test("jem: attach flag", () -> {
            JemFile file = new Resources().loadJem("{'models':[{'part':'head','attach':true},{'part':'body'}]}");
            assertTrue(file.getEntries().get(0).isAttach(), "attach true");
            assertTrue(!file.getEntries().get(1).isAttach(), "attach default false");
        });
    }

    private static ModelEntry only(JemFile file) {
        assertEquals(1, file.getEntries().size(), "entry count");
        return file.getEntries().get(0);
    }

    private static void expectFileError(String json) {
        try {
            new Resources().loadJem(json);
            throw new AssertionError("expected file failure for " + json);
        } catch (ContentException expected) {
            // expected
        }
    }
}
