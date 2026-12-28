package com.mrfloris.exportbook;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Owned by the server thread. Only the single active callable is given to a
 * worker. Permission/session checks and delivery always run on the owner.
 */
final class WorkflowQueue {
    private static final int CAPACITY = 32;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("BookExport-workflow").factory()
    );
    private final Deque<Job<?>> waiting = new ArrayDeque<>();
    private Job<?> active;
    private boolean closed;

    <T> boolean submit(BooleanSupplier valid, Callable<T> operation,
                       Consumer<T> success, Consumer<Throwable> failure) {
        if (closed || waiting.size() >= CAPACITY) {
            return false;
        }
        waiting.addLast(new Job<>(valid, new FutureTask<>(operation), success, failure));
        return true;
    }

    boolean idle() {
        return active == null && waiting.isEmpty();
    }

    void tick() {
        if (active != null && active.task().isDone()) {
            Job<?> finished = active;
            active = null;
            finished.deliver();
        }
        while (!closed && active == null && !waiting.isEmpty()) {
            Job<?> next = waiting.removeFirst();
            if (next.valid().getAsBoolean()) {
                active = next;
                worker.execute(next.task());
            }
        }
    }

    // Reject pending work. Give a write already inside the publication lock
    // a bounded window to leave a durable checkpoint before Paper unloads us.
    boolean shutdown(Duration grace) {
        closed = true;
        waiting.clear();
        active = null;
        worker.shutdown();
        try {
            if (worker.awaitTermination(grace.toMillis(), TimeUnit.MILLISECONDS)) {
                return true;
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        worker.shutdownNow();
        return false;
    }

    private record Job<T>(BooleanSupplier valid, FutureTask<T> task,
                          Consumer<T> success, Consumer<Throwable> failure) {
        void deliver() {
            if (!valid.getAsBoolean()) {
                return;
            }
            if (task.state() == Future.State.SUCCESS) {
                success.accept(task.resultNow());
            } else {
                failure.accept(task.exceptionNow());
            }
        }
    }
}
