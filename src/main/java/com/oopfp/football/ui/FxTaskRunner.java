package com.oopfp.football.ui;

import javafx.concurrent.Task;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** The app's TaskRunner: a JavaFX Task on a background thread; results come back on the JavaFX thread. */
public class FxTaskRunner implements TaskRunner {

    @Override
    public <T> void run(Supplier<T> work, Consumer<T> onDone, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() {
                return work.get();
            }
        };
        task.setOnSucceeded(e -> onDone.accept(task.getValue()));
        task.setOnFailed(e -> onError.accept(task.getException()));
        Thread t = new Thread(task, "background-work");
        t.setDaemon(true);      // never keeps the app alive after the window closes
        t.start();
    }
}
