package com.oopfp.football.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs slow work (the first shot map reads the shot file; a ranking rates thousands of seasons) away from the
 * screen thread. The app passes {@link FxTaskRunner}; tests pass {@link #DIRECT}.
 */
public interface TaskRunner {

    /** Runs {@code work}, then gives its result to {@code onDone} (or the error to {@code onError}) on the UI thread. */
    <T> void run(Supplier<T> work, Consumer<T> onDone, Consumer<Throwable> onError);

    /** Runs the work at once on the calling thread (tests, scripted checks). */
    TaskRunner DIRECT = new TaskRunner() {
        @Override
        public <T> void run(Supplier<T> work, Consumer<T> onDone, Consumer<Throwable> onError) {
            T result;
            try {
                result = work.get();
            } catch (RuntimeException e) {
                onError.accept(e);
                return;
            }
            onDone.accept(result);
        }
    };
}
