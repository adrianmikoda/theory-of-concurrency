package lab6;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

interface Library {
    void startRead() throws InterruptedException;
    void endRead() throws InterruptedException;
    void startWrite() throws InterruptedException;
    void endWrite() throws InterruptedException;
}

class SemaphoreLibrary implements Library {
    private final Semaphore resource = new Semaphore(1, true);
    private final Semaphore queue = new Semaphore(1, true);
    private final Semaphore mutex = new Semaphore(1);
    private int readers = 0;

    @Override
    public void startRead() throws InterruptedException {
        queue.acquire();
        mutex.acquire();
        readers++;
        if (readers == 1) resource.acquire();
        mutex.release();
        queue.release();
    }

    @Override
    public void endRead() throws InterruptedException {
        mutex.acquire();
        readers--;
        if (readers == 0) resource.release();
        mutex.release();
    }

    @Override
    public void startWrite() throws InterruptedException {
        queue.acquire();
        resource.acquire();
        queue.release();
    }

    @Override
    public void endWrite() {
        resource.release();
    }
}

class ConditionLibrary implements Library {
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition canRead = lock.newCondition();
    private final Condition canWrite = lock.newCondition();
    private int readers = 0;
    private int waitingWriters = 0;
    private boolean writing = false;

    @Override
    public void startRead() throws InterruptedException {
        lock.lock();
        try {
            while (writing || waitingWriters > 0) canRead.await();
            readers++;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void endRead() {
        lock.lock();
        try {
            readers--;
            if (readers == 0) canWrite.signal();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void startWrite() throws InterruptedException {
        lock.lock();
        try {
            waitingWriters++;
            while (writing || readers > 0) canWrite.await();
            waitingWriters--;
            writing = true;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void endWrite() {
        lock.lock();
        try {
            writing = false;
            canWrite.signal();
            canRead.signalAll();
        } finally {
            lock.unlock();
        }
    }
}

class Reader implements Runnable {
    private final Library library;
    private final int ops;

    public Reader(Library library, int ops) {
        this.library = library;
        this.ops = ops;
    }

    @Override
    public void run() {
        try {
            for (int i = 0; i < ops; i++) {
                library.startRead();
                Thread.sleep(1);
                library.endRead();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

class Writer implements Runnable {
    private final Library library;
    private final int ops;

    public Writer(Library library, int ops) {
        this.library = library;
        this.ops = ops;
    }

    @Override
    public void run() {
        try {
            for (int i = 0; i < ops; i++) {
                library.startWrite();
                Thread.sleep(1);
                library.endWrite();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

public class ReadersWriters {
    private static final int OPS = 10;
    private static final int REPEATS = 1;

    private static double runTest(Supplier<Library> factory, int readers, int writers) throws InterruptedException {
        double sum = 0;
        for (int i = 0; i < REPEATS; i++) {
            Library library = factory.get();
            List<Thread> threads = new ArrayList<>();
            for (int j = 0; j < readers; j++) threads.add(new Thread(new Reader(library, OPS)));
            for (int j = 0; j < writers; j++) threads.add(new Thread(new Writer(library, OPS)));

            long start = System.nanoTime();
            for (Thread t : threads) t.start();
            for (Thread t : threads) t.join();
            sum += (System.nanoTime() - start) / 1e6;
        }
        return sum / REPEATS;
    }

    private static void test(Path path, Supplier<Library> factory) throws InterruptedException {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            e.printStackTrace();
        }

        for (int readers = 10; readers <= 100; readers += 10) {
            for (int writers = 1; writers <= 10; writers++) {
                double time = runTest(factory, readers, writers);
                System.out.println("%s: readers=%d writers=%d time=%.2fms".formatted(path, readers, writers, time));
                append(path, "%d,%d,%.2f".formatted(readers, writers, time));
            }
        }
    }

    private static void append(Path path, String line) {
        String content = line + System.lineSeparator();
        try {
            Files.write(path, content.getBytes(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) throws InterruptedException {
        test(Paths.get("../rw_semaphores.txt"), SemaphoreLibrary::new);
        test(Paths.get("../rw_conditions.txt"), ConditionLibrary::new);
    }
}
