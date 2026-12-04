package com.drprog.sjournal.utils;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Runs DB and file work off the main thread.
 * <p>
 * All tasks run one at a time on a single thread, so a restore never replaces the DB under a
 * running load. Results are delivered on the main thread; the caller checks that its UI is
 * still there.
 */
public final class BackgroundTasks {

    public interface Task<T> {
        T run() throws Exception;
    }

    public interface Callback<T> {
        void onResult(T result);
    }

    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static Executor executor = Executors.newSingleThreadExecutor();

    private BackgroundTasks() {
    }

    /**
     * Runs {@code task} in the background, then {@code onResult} or {@code onError} on the main
     * thread. {@code onError} may be null: the error is only logged then.
     */
    public static <T> void execute(final Task<T> task, final Callback<T> onResult,
            final Callback<Exception> onError) {
        executor.execute(() -> {
            try {
                final T result = task.run();
                mainHandler.post(() -> onResult.onResult(result));
            } catch (final Exception e) {
                e.printStackTrace();
                if (onError != null) mainHandler.post(() -> onError.onResult(e));
            }
        });
    }

    /** Runs {@code runnable} on the main thread, e.g. to show progress from a task. */
    public static void postToMain(Runnable runnable) {
        mainHandler.post(runnable);
    }

    /** For tests: runs the tasks with {@code testExecutor}; null restores the default one. */
    public static void setExecutor(Executor testExecutor) {
        executor = testExecutor != null ? testExecutor : Executors.newSingleThreadExecutor();
    }
}
