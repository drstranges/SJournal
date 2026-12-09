package com.drprog.sjournal.e2e;

import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.idling.CountingIdlingResource;

import com.drprog.sjournal.utils.BackgroundTasks;

import org.junit.rules.ExternalResource;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The app's background work (loading the journal, saving, backups) runs on a real thread as in
 * the release, and Espresso waits for it before each step, as a teacher waits for the screen.
 */
final class BackgroundTasksIdling extends ExternalResource {

    private final CountingIdlingResource idling = new CountingIdlingResource("BackgroundTasks");
    private ExecutorService thread;

    @Override
    protected void before() {
        thread = Executors.newSingleThreadExecutor();
        BackgroundTasks.setExecutor(task -> {
            idling.increment();
            thread.execute(() -> {
                try {
                    task.run();
                } finally {
                    idling.decrement();
                }
            });
        });
        IdlingRegistry.getInstance().register(idling);
    }

    @Override
    protected void after() {
        IdlingRegistry.getInstance().unregister(idling);
        BackgroundTasks.setExecutor(null);
        thread.shutdown();
    }
}
