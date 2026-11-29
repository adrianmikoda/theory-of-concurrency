package lab7;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

class Servant {
    private final LinkedList<Integer> buffer = new LinkedList<>();
    private final int capacity;

    public Servant(int capacity) {
        this.capacity = capacity;
    }

    public void add(int value) {
        buffer.addLast(value);
    }

    public int remove() {
        return buffer.removeFirst();
    }

    public boolean isEmpty() {
        return buffer.isEmpty();
    }

    public boolean isFull() {
        return buffer.size() == capacity;
    }
}

class Future<T> {
    private T result;
    private boolean done = false;

    public synchronized void set(T result) {
        this.result = result;
        this.done = true;
        notifyAll();
    }

    public synchronized boolean isDone() {
        return done;
    }

    public synchronized T get() throws InterruptedException {
        while (!done) wait();
        return result;
    }
}

interface MethodRequest {
    boolean guard();
    void execute();
}

class ProduceRequest implements MethodRequest {
    private final Servant servant;
    private final int value;
    private final Future<Void> future;

    public ProduceRequest(Servant servant, int value, Future<Void> future) {
        this.servant = servant;
        this.value = value;
        this.future = future;
    }

    @Override
    public boolean guard() {
        return !servant.isFull();
    }

    @Override
    public void execute() {
        servant.add(value);
        future.set(null);
    }
}

class ConsumeRequest implements MethodRequest {
    private final Servant servant;
    private final Future<Integer> future;

    public ConsumeRequest(Servant servant, Future<Integer> future) {
        this.servant = servant;
        this.future = future;
    }

    @Override
    public boolean guard() {
        return !servant.isEmpty();
    }

    @Override
    public void execute() {
        future.set(servant.remove());
    }
}

class ActivationQueue {
    private final BlockingQueue<MethodRequest> queue = new LinkedBlockingQueue<>();

    public void enqueue(MethodRequest request) {
        queue.add(request);
    }

    public MethodRequest dequeue() throws InterruptedException {
        return queue.take();
    }
}

class Scheduler implements Runnable {
    private final ActivationQueue queue;
    private final List<MethodRequest> waiting = new LinkedList<>();

    public Scheduler(ActivationQueue queue) {
        this.queue = queue;
    }

    public void enqueue(MethodRequest request) {
        queue.enqueue(request);
    }

    private boolean executeWaiting() {
        Iterator<MethodRequest> it = waiting.iterator();
        while (it.hasNext()) {
            MethodRequest request = it.next();
            if (request.guard()) {
                it.remove();
                request.execute();
                return true;
            }
        }
        return false;
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                if (executeWaiting()) continue;

                MethodRequest request = queue.dequeue();
                if (request.guard()) {
                    request.execute();
                } else {
                    waiting.add(request);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Proxy {
    private final Servant servant;
    private final Scheduler scheduler;
    private final Thread schedulerThread;

    public Proxy(int capacity) {
        servant = new Servant(capacity);
        scheduler = new Scheduler(new ActivationQueue());
        schedulerThread = new Thread(scheduler);
        schedulerThread.start();
    }

    public Future<Void> produce(int value) {
        Future<Void> future = new Future<>();
        scheduler.enqueue(new ProduceRequest(servant, value, future));
        return future;
    }

    public Future<Integer> consume() {
        Future<Integer> future = new Future<>();
        scheduler.enqueue(new ConsumeRequest(servant, future));
        return future;
    }

    public void stop() throws InterruptedException {
        schedulerThread.interrupt();
        schedulerThread.join();
    }
}

class Producer implements Runnable {
    private final Proxy proxy;
    private final int id;
    private final int ops;

    public Producer(Proxy proxy, int id, int ops) {
        this.proxy = proxy;
        this.id = id;
        this.ops = ops;
    }

    @Override
    public void run() {
        for (int i = 0; i < ops; i++) {
            int value = id * 100 + i;
            Future<Void> future = proxy.produce(value);
            int otherWork = 0;
            while (!future.isDone()) otherWork++;
            ActiveObject.log("Producer %d put %d (other work while waiting: %d)".formatted(id, value, otherWork));
        }
    }
}

class Consumer implements Runnable {
    private final Proxy proxy;
    private final int id;
    private final int ops;

    public Consumer(Proxy proxy, int id, int ops) {
        this.proxy = proxy;
        this.id = id;
        this.ops = ops;
    }

    @Override
    public void run() {
        try {
            for (int i = 0; i < ops; i++) {
                Future<Integer> future = proxy.consume();
                int value = future.get();
                ActiveObject.log("Consumer %d took %d".formatted(id, value));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

public class ActiveObject {
    private static final int CAPACITY = 5;
    private static final int PRODUCERS = 3;
    private static final int CONSUMERS = 3;
    private static final int OPS = 5;
    private static final StringBuilder output = new StringBuilder();

    public static synchronized void log(String line) {
        System.out.println(line);
        output.append(line).append(System.lineSeparator());
    }

    public static void main(String[] args) throws InterruptedException {
        Proxy proxy = new Proxy(CAPACITY);

        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < PRODUCERS; i++) threads.add(new Thread(new Producer(proxy, i, OPS)));
        for (int i = 0; i < CONSUMERS; i++) threads.add(new Thread(new Consumer(proxy, i, OPS)));

        for (Thread t : threads) t.start();
        for (Thread t : threads) t.join();
        proxy.stop();

        try {
            Files.writeString(Paths.get("../output.txt"), output.toString());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
