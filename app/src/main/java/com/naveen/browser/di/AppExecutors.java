package com.naveen.browser.di;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Application-wide thread pool provider for Clean Architecture repositories and controllers.
 * Ensures zero SQLite, file, or network I/O runs on the Android main thread.
 */
public final class AppExecutors {

    private static volatile AppExecutors instance;

    private final ExecutorService diskIO;
    private final ExecutorService networkIO;
    private final Executor mainThread;

    private AppExecutors() {
        this.diskIO = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "DeerOne-DiskIO");
            t.setPriority(Thread.NORM_PRIORITY);
            return t;
        });
        this.networkIO = Executors.newFixedThreadPool(4, r -> {
            Thread t = new Thread(r, "DeerOne-NetIO");
            t.setPriority(Thread.NORM_PRIORITY);
            return t;
        });
        this.mainThread = new MainThreadExecutor();
    }

    /** Returns the singleton {@link AppExecutors} instance. */
    public static AppExecutors getInstance() {
        if (instance == null) {
            synchronized (AppExecutors.class) {
                if (instance == null) {
                    instance = new AppExecutors();
                }
            }
        }
        return instance;
    }

    /** Single-thread executor for serialized SQLite and disk operations. */
    public ExecutorService diskIO() {
        return diskIO;
    }

    /** Fixed thread pool for network requests (suggestions, DoH, downloads). */
    public ExecutorService networkIO() {
        return networkIO;
    }

    /** Main (UI) thread executor. */
    public Executor mainThread() {
        return mainThread;
    }

    private static final class MainThreadExecutor implements Executor {
        private final Handler mainHandler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(Runnable command) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                command.run();
            } else {
                mainHandler.post(command);
            }
        }
    }
}
