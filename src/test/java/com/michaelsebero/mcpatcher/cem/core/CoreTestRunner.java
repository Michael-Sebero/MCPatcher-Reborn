package com.michaelsebero.mcpatcher.cem.core;

/** Runs all core tests; exits with status 1 if any test fails. */
public final class CoreTestRunner {

    private CoreTestRunner() {
    }

    public static void main(String[] args) {
        TestSupport suite = new TestSupport();
        ExpressionTests.register(suite);
        PathResolverTests.register(suite);
        JemLoaderTests.register(suite);
        BoneResolverTests.register(suite);
        AnimationTests.register(suite);

        int passed = 0;
        int failed = 0;
        for (TestSupport.TestCase test : suite.getTests()) {
            try {
                test.body.run();
                passed++;
            } catch (Throwable error) {
                failed++;
                System.out.println("FAIL " + test.name + ": " + error);
            }
        }
        System.out.println("Tests run: " + (passed + failed) + ", passed: " + passed + ", failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }
}
