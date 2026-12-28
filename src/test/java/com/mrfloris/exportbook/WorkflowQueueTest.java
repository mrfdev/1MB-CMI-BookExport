package com.mrfloris.exportbook;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class WorkflowQueueTest {
    private final WorkflowQueue queue = new WorkflowQueue();

    @AfterEach
    void closeQueue() {
        assertTrue(queue.shutdown(Duration.ofSeconds(3)));
    }

    @Test
    void orderedWorkerChecksPermissionAndDeliversOnOwnerEvenAfterFailure() throws Exception {
        Thread owner = Thread.currentThread();
        List<Integer> deliveries = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int value = i;
            assertTrue(queue.submit(() -> {
                assertSame(owner, Thread.currentThread());
                return true;
            }, () -> {
                assertFalse(Thread.currentThread() == owner);
                if (value == 1) {
                    throw new IOException("expected");
                }
                return value;
            }, result -> {
                assertSame(owner, Thread.currentThread());
                deliveries.add(result);
            }, failure -> {
                assertSame(owner, Thread.currentThread());
                assertEquals("expected", failure.getMessage());
                deliveries.add(-1);
            }));
        }
        drain();
        assertEquals(List.of(0, -1, 2), deliveries);
    }

    @Test
    void invalidSessionDropsAQueuedMutationAndAnAlreadyComputedReply() throws Exception {
        AtomicBoolean valid = new AtomicBoolean(true);
        AtomicInteger writes = new AtomicInteger();
        CountDownLatch started = new CountDownLatch(1);
        assertTrue(queue.submit(valid::get, () -> {
            started.countDown();
            return writes.incrementAndGet();
        }, ignored -> fail("stale reply"), failure -> fail(failure)));
        assertTrue(queue.submit(valid::get, writes::incrementAndGet,
                ignored -> fail("stale write"), failure -> fail(failure)));
        queue.tick();
        assertTrue(started.await(3, TimeUnit.SECONDS));
        valid.set(false);
        drain();
        assertEquals(1, writes.get());
    }

    @Test
    void backpressureAndDisableDropPendingCommandsAndAllCallbacks() throws Exception {
        AtomicInteger writes = new AtomicInteger();
        CountDownLatch started = new CountDownLatch(1);
        assertTrue(queue.submit(() -> true, () -> {
            started.countDown();
            return writes.incrementAndGet();
        }, ignored -> fail("late reply"), failure -> fail(failure)));
        queue.tick();
        assertTrue(started.await(3, TimeUnit.SECONDS));
        int rejected = 0;
        for (int i = 0; i < 100; i++) {
            if (!queue.submit(() -> true, writes::incrementAndGet, ignored -> fail(), error -> fail(error))) {
                rejected++;
            }
        }
        assertEquals(68, rejected, "Only 32 requests may wait behind the active operation.");
        assertTrue(queue.shutdown(Duration.ofSeconds(3)));
        assertFalse(queue.submit(() -> true, writes::incrementAndGet, ignored -> fail(), error -> fail(error)));
        queue.tick();
        assertEquals(1, writes.get());
    }

    @Test
    void expiredShutdownGraceInterruptsTheWorkerAndSuppressesLateDelivery() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        assertTrue(queue.submit(() -> true, () -> {
            started.countDown();
            try {
                release.await();
                return "finished";
            } catch (InterruptedException stopped) {
                interrupted.countDown();
                throw stopped;
            }
        }, ignored -> fail("late reply"), error -> fail("late error", error)));
        queue.tick();
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            assertFalse(queue.shutdown(Duration.ZERO));
            assertTrue(interrupted.await(5, TimeUnit.SECONDS));
            assertTrue(queue.shutdown(Duration.ofSeconds(5)));
            queue.tick();
            assertTrue(queue.idle());
        } finally {
            release.countDown();
        }
    }

    private void drain() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!queue.idle() && System.nanoTime() < deadline) {
            queue.tick();
            Thread.sleep(1);
        }
        assertTrue(queue.idle());
    }
}
