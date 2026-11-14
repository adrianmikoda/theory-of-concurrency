package lab5;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

class Fork {
    private final ReentrantLock lock = new ReentrantLock();

    public void pickUp() throws InterruptedException {
        lock.lockInterruptibly();
    }

    public boolean tryPickUp() {
        return lock.tryLock();
    }

    public void putDown() {
        if (lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }
}

class PhilosopherSymmetric implements Runnable {
    protected static final int N = 5;
    protected final Random r = new Random();
    protected final Fork[] forks;
    protected final int id;
    protected final int[] counters;

    public PhilosopherSymmetric(int id, Fork[] forks, int[] counters) {
        this.forks = forks;
        this.id = id;
        this.counters = counters;
    }

    protected Fork right() { return forks[(id + 1) % N]; }
    protected Fork left()  { return forks[(id - 1 + N) % N]; }

    protected void acquireForks() throws InterruptedException {
        right().pickUp();
        left().pickUp();
    }

    protected void releaseForks() {
        right().putDown();
        left().putDown();
    }

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                acquireForks();
                counters[id]++;
                System.out.println("Philosopher %d ate %d times".formatted(id, counters[id]));
                Thread.sleep(1 + r.nextInt(100));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } finally {
                releaseForks();
            }
        }
    }
}

class PhilosopherAcquireBoth extends PhilosopherSymmetric {
    public PhilosopherAcquireBoth(int id, Fork[] forks, int[] counters) {
        super(id, forks, counters);
    }

    @Override
    protected void acquireForks() throws InterruptedException{
        while (true) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            if (right().tryPickUp()) {
                if (left().tryPickUp()) {
                    return;
                }
                right().putDown();
            }
        }
    }
}

class PhilosopherAsymmetric extends PhilosopherSymmetric {
    public PhilosopherAsymmetric(int id, Fork[] forks, int[] counters) {
        super(id, forks, counters);
    }

    @Override
    protected void acquireForks() throws InterruptedException {
        if (id % 2 == 0) {
            right().pickUp();
            left().pickUp();
        } else {
            left().pickUp();
            right().pickUp();
        }
    }
}

class PhilosopherButler extends PhilosopherSymmetric {
    private final Semaphore butler;
    private boolean hasPermit = false;

    public PhilosopherButler(int id, Fork[] forks, int[] counters, Semaphore butler) {
        super(id, forks, counters);
        this.butler = butler;
    }

    @Override
    protected void acquireForks() throws InterruptedException {
        butler.acquire();
        hasPermit = true;
        super.acquireForks();
    }

    @Override
    protected void releaseForks() {
        super.releaseForks();
        if (hasPermit) {
            hasPermit = false;
            butler.release();
        }
    }
}

public class Philosophers {
    private static final int N = 5;
    private static final int MEASURE_MS = 5000;
    private static final int REPEATS = 1;

    private static String runTest(IntFunction<Runnable> factory, int[] counters) throws InterruptedException {
        double[] sum = new double[N];
        for (int i = 0; i < REPEATS; i++) {
            ExecutorService executor = Executors.newFixedThreadPool(N);
            for (int j = 0; j < N; j++) executor.submit(factory.apply(j));
            Thread.sleep(MEASURE_MS);
            executor.shutdownNow();
            if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                System.err.println("Warning: threads did not terminate");
            }
            for (int j = 0; j < N; j++) {
                sum[j] += counters[j];
                counters[j] = 0;
            }
        }
        return Arrays.stream(sum)
                     .boxed()
                     .map(v -> String.format("%.2f", v/REPEATS))
                     .collect(Collectors.joining(", "));
    }

    private static Fork[] newForks() {
        Fork[] forks = new Fork[N];
        for (int j = 0; j < N; j++) forks[j] = new Fork();
        return forks;
    }

    private static String testSymmetric() throws InterruptedException {
        Fork[] forks = newForks();
        int[] counters = new int[N];
        return runTest(j -> new PhilosopherSymmetric(j, forks, counters), counters);
    }

    private static String testAcquireBoth() throws InterruptedException {
        Fork[] forks = newForks();
        int[] counters = new int[N];
        return runTest(j -> new PhilosopherAcquireBoth(j, forks, counters), counters);
    }

    private static String testAsymmetric() throws InterruptedException {
        Fork[] forks = newForks();
        int[] counters = new int[N];
        return runTest(j -> new PhilosopherAsymmetric(j, forks, counters), counters);
    }

    private static String testButler() throws InterruptedException {
        Fork[] forks = newForks();
        int[] counters = new int[N];
        Semaphore butler = new Semaphore(N - 1);
        return runTest(j -> new PhilosopherButler(j, forks, counters, butler), counters);
    }

    private static void append(Path path, String title, String result) {
        String content = title + System.lineSeparator() + result + System.lineSeparator();
        try {
            Files.write(path, content.getBytes(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) throws InterruptedException {
        Path path = Paths.get("../results.txt");
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            e.printStackTrace();
        }

        append(path, "Symmetric philosophers", testSymmetric());
        append(path, "Acquire both philosophers", testAcquireBoth());
        append(path, "Asymmetric philosophers", testAsymmetric());
        append(path, "Butler philosophers", testButler());
    }
}