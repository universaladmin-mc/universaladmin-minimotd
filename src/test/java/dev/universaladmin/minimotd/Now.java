package dev.universaladmin.minimotd;

import dev.universaladmin.scheduler.TaskScheduler;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Does everything at once, on the test's own thread. */
class Now implements TaskScheduler {

    @Override
    public <T> CompletableFuture<T> supplyAsync(Supplier<T> task) {
        return CompletableFuture.completedFuture(task.get());
    }

    @Override
    public CompletableFuture<Void> runAsync(Runnable task) {
        task.run();
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void runOnMainThread(Runnable task) {
        task.run();
    }

    @Override
    public void close() {
    }
}
