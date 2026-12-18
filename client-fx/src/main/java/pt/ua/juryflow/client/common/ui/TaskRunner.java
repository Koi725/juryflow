package pt.ua.juryflow.client.common.ui;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Background threads for server calls, so the JavaFX thread never waits on the network. */
public final class TaskRunner {

    private static final AtomicInteger COUNTER = new AtomicInteger();
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(work -> {
        Thread thread = new Thread(work, "juryflow-task-" + COUNTER.incrementAndGet());
        thread.setDaemon(true);
        return thread;
    });

    private TaskRunner() {
    }

    public static void submit(Runnable task) {
        EXECUTOR.execute(task);
    }
}
