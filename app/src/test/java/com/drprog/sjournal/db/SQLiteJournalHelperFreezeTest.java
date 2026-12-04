package com.drprog.sjournal.db;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.prefs.SQLiteProfileHelper;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SQLiteJournalHelperFreezeTest {

    private static final int THREADS = 8;
    private static final int ROUNDS = 20_000;

    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void closeWhileFrozen_isDoneWhenLastSenderUnfreezes() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        dbHelper.setFrozenOn("loader");
        dbHelper.setFrozenOn("import");

        dbHelper.close();
        assertTrue(db.isOpen());
        dbHelper.setFrozenOff("loader");
        assertTrue(db.isOpen());
        dbHelper.setFrozenOff("import");

        assertFalse(db.isOpen());
    }

    @Test
    public void journalHelper_freezeFromManyThreads_keepsCountRight() throws Exception {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        dbHelper.setFrozenOn("main");

        assertNull(runConcurrently(sender -> {
            dbHelper.setFrozenOn(sender);
            dbHelper.isFrozen();
            dbHelper.setFrozenOff(sender);
        }));

        assertTrue(dbHelper.isFrozen());
        dbHelper.close();
        assertTrue("a sender is still working with the DB", db.isOpen());
        dbHelper.setFrozenOff("main");
        assertFalse(dbHelper.isFrozen());
        assertFalse(db.isOpen());
    }

    @Test
    public void profileHelper_freezeFromManyThreads_keepsCountRight() throws Exception {
        SQLiteProfileHelper dbHelper = SQLiteProfileHelper.getInstance(context, true);
        dbHelper.setFrozenOn("main");

        assertNull(runConcurrently(sender -> {
            dbHelper.setFrozenOn(sender);
            dbHelper.isFrozen();
            dbHelper.setFrozenOff(sender);
        }));

        assertTrue(dbHelper.isFrozen());
        dbHelper.setFrozenOff("main");
        assertFalse(dbHelper.isFrozen());
    }

    private interface Round {
        void run(String sender);
    }

    /** @return the first error thrown by any thread, or null */
    private static Throwable runConcurrently(Round round) throws InterruptedException {
        AtomicReference<Throwable> error = new AtomicReference<Throwable>();
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<Thread>();
        for (int t = 0; t < THREADS; t++) {
            final String sender = "sender" + t;
            Thread thread = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < ROUNDS; i++) round.run(sender);
                } catch (Throwable e) {
                    error.compareAndSet(null, e);
                }
            });
            threads.add(thread);
            thread.start();
        }
        start.countDown();
        for (Thread thread : threads) thread.join();
        return error.get();
    }
}
