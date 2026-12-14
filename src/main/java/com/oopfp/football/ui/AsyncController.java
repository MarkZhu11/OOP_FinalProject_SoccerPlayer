package com.oopfp.football.ui;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Base of the controllers whose work may be slow. {@link #runLatest} keeps only the newest answer: when the user
 * picks another season while the previous one is still loading, the late (old) result is thrown away instead of
 * overwriting the new one.
 */
public abstract class AsyncController {

    private final TaskRunner runner;
    private long generation;

    protected AsyncController(TaskRunner runner) {
        this.runner = Objects.requireNonNull(runner, "runner");
    }

    protected <T> void runLatest(Supplier<T> work, Consumer<T> onDone, Consumer<Throwable> onError) {
        long mine = ++generation;
        runner.run(work,
                r -> { if (mine == generation) onDone.accept(r); },
                e -> { if (mine == generation) onError.accept(e); });
    }

    /** A short, user-friendly text for an error. */
    protected static String describe(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
    }
}
