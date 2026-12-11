package com.michaelsebero.mcpatcher.cem.core;

import com.michaelsebero.mcpatcher.cem.core.anim.BoneNode;
import com.michaelsebero.mcpatcher.cem.core.anim.BoneResolver;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static com.michaelsebero.mcpatcher.cem.core.TestSupport.assertSame;

/** Bone reference resolution of spec 6.2 on a neutral in-memory tree. */
final class BoneResolverTests {

    private BoneResolverTests() {
    }

    /**
     * Tree:
     * <pre>
     * vanilla head ─┬─ custom "hat" ─┬─ "brim" ─ "feather"
     *               │                └─ "band"
     *               └─ vanilla jaw (addressable part "jaw")
     * vanilla body ─── custom "torso" ─┬─ "arm" ─ "hand"
     *                                  └─ "feather"   (second "feather")
     * </pre>
     */
    static final class Fixture {
        final TestBone feather1 = TestBone.custom("feather");
        final TestBone brim = TestBone.custom("brim", feather1);
        final TestBone band = TestBone.custom("band");
        final TestBone hat = TestBone.custom("hat", brim, band);
        final TestBone jaw = TestBone.vanilla("jaw");
        final TestBone head = TestBone.vanilla("head", hat, jaw);
        final TestBone hand = TestBone.custom("hand");
        final TestBone arm = TestBone.custom("arm", hand);
        final TestBone feather2 = TestBone.custom("feather");
        final TestBone torso = TestBone.custom("torso", arm, feather2);
        final TestBone body = TestBone.vanilla("body", torso);
        final Map<String, BoneNode> parts = new HashMap<>();
        final BoneResolver resolver;

        Fixture() {
            parts.put("head", head);
            parts.put("jaw", jaw);
            parts.put("body", body);
            resolver = new BoneResolver(parts::get, Arrays.asList(hat, torso));
        }

        BoneNode resolveForTorso(String reference) {
            return resolver.resolve(reference, torso, body);
        }
    }

    static void register(TestSupport suite) {
        suite.test("bones: this and part", () -> {
            Fixture f = new Fixture();
            assertSame(f.torso, f.resolveForTorso("this"), "this");
            assertSame(f.body, f.resolveForTorso("part"), "part");
            assertSame(f.hat, f.resolver.resolve("this", f.hat, f.head), "this for another entry");
        });

        suite.test("bones: vanilla part names", () -> {
            Fixture f = new Fixture();
            assertSame(f.head, f.resolveForTorso("head"), "head");
            assertSame(f.jaw, f.resolveForTorso("jaw"), "jaw");
        });

        suite.test("bones: custom ids across entries in file order, depth-first", () -> {
            Fixture f = new Fixture();
            assertSame(f.hat, f.resolveForTorso("hat"), "top bone of other entry");
            assertSame(f.band, f.resolveForTorso("band"), "descendant of other entry");
            assertSame(f.hand, f.resolveForTorso("hand"), "descendant of own entry");
            assertSame(f.feather1, f.resolveForTorso("feather"), "first entry wins");
            assertSame(null, f.resolveForTorso("missing"), "unknown");
        });

        suite.test("bones: paths", () -> {
            Fixture f = new Fixture();
            assertSame(f.feather2, f.resolveForTorso("this:feather"), "path from this");
            assertSame(f.hand, f.resolveForTorso("torso:arm:hand"), "multi-step path");
            assertSame(f.hand, f.resolveForTorso("body:hand"), "path below vanilla part, any depth");
            assertSame(f.feather1, f.resolveForTorso("head:brim:feather"), "path from part name");
            assertSame(f.feather2, f.resolveForTorso("part:feather"), "path from part");
            assertSame(null, f.resolveForTorso("torso:hand:arm"), "wrong order fails");
            assertSame(null, f.resolveForTorso("nothing:arm"), "unresolved first step");
            assertSame(null, f.resolveForTorso("torso:torso"), "root itself is not below itself");
            assertSame(null, f.resolveForTorso("torso::arm"), "empty segment");
        });
    }
}
