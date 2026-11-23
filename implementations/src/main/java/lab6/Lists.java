package lab6;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.IntFunction;

class Node {
    final Object value;
    Node next;
    final ReentrantLock lock = new ReentrantLock();

    Node(Object value) {
        this.value = value;
    }
}

interface ConcurrentList {
    boolean contains(Object o);
    boolean remove(Object o);
    boolean add(Object o);
}

class Work {
    static void cost(int micros) {
        long end = System.nanoTime() + micros * 1000L;
        while (System.nanoTime() < end) Thread.onSpinWait();
    }
}

class FineGrainedList implements ConcurrentList {
    private final Node head = new Node(null);
    private final int cost;

    public FineGrainedList(int cost) {
        this.cost = cost;
    }

    @Override
    public boolean contains(Object o) {
        Node prev = head;
        prev.lock.lock();
        try {
            Node curr = prev.next;
            while (curr != null) {
                curr.lock.lock();
                prev.lock.unlock();
                prev = curr;
                Work.cost(cost);
                if (curr.value.equals(o)) return true;
                curr = curr.next;
            }
            return false;
        } finally {
            prev.lock.unlock();
        }
    }

    @Override
    public boolean remove(Object o) {
        Node prev = head;
        prev.lock.lock();
        try {
            Node curr = prev.next;
            while (curr != null) {
                curr.lock.lock();
                Work.cost(cost);
                if (curr.value.equals(o)) {
                    prev.next = curr.next;
                    curr.lock.unlock();
                    return true;
                }
                prev.lock.unlock();
                prev = curr;
                curr = curr.next;
            }
            return false;
        } finally {
            prev.lock.unlock();
        }
    }

    @Override
    public boolean add(Object o) {
        Node prev = head;
        prev.lock.lock();
        try {
            Node curr = prev.next;
            while (curr != null) {
                curr.lock.lock();
                prev.lock.unlock();
                prev = curr;
                Work.cost(cost);
                curr = curr.next;
            }
            Work.cost(cost);
            prev.next = new Node(o);
            return true;
        } finally {
            prev.lock.unlock();
        }
    }
}

class CoarseGrainedList implements ConcurrentList {
    private final Node head = new Node(null);
    private final ReentrantLock lock = new ReentrantLock();
    private final int cost;

    public CoarseGrainedList(int cost) {
        this.cost = cost;
    }

    @Override
    public boolean contains(Object o) {
        lock.lock();
        try {
            Node curr = head.next;
            while (curr != null) {
                Work.cost(cost);
                if (curr.value.equals(o)) return true;
                curr = curr.next;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean remove(Object o) {
        lock.lock();
        try {
            Node prev = head;
            Node curr = head.next;
            while (curr != null) {
                Work.cost(cost);
                if (curr.value.equals(o)) {
                    prev.next = curr.next;
                    return true;
                }
                prev = curr;
                curr = curr.next;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public boolean add(Object o) {
        lock.lock();
        try {
            Node prev = head;
            while (prev.next != null) {
                Work.cost(cost);
                prev = prev.next;
            }
            Work.cost(cost);
            prev.next = new Node(o);
            return true;
        } finally {
            lock.unlock();
        }
    }
}

public class Lists {
    private static final int THREADS = 4;
    private static final int OPS = 200;
    private static final int INITIAL_SIZE = 50;
    private static final int VALUES = 100;
    private static final int REPEATS = 3;
    private static final int[] COSTS = {0, 1, 2, 5, 10, 20, 50};

    private static double runTest(IntFunction<ConcurrentList> factory, int cost) throws InterruptedException {
        double sum = 0;
        for (int i = 0; i < REPEATS; i++) {
            ConcurrentList list = factory.apply(cost);
            Random r = new Random();
            for (int j = 0; j < INITIAL_SIZE; j++) list.add(r.nextInt(VALUES));

            List<Thread> threads = new ArrayList<>();
            for (int j = 0; j < THREADS; j++) {
                threads.add(new Thread(() -> {
                    Random rand = new Random();
                    for (int k = 0; k < OPS; k++) {
                        int value = rand.nextInt(VALUES);
                        switch (rand.nextInt(3)) {
                            case 0 -> list.contains(value);
                            case 1 -> list.add(value);
                            case 2 -> list.remove(value);
                        }
                    }
                }));
            }

            long start = System.nanoTime();
            for (Thread t : threads) t.start();
            for (Thread t : threads) t.join();
            sum += (System.nanoTime() - start) / 1e6;
        }
        return sum / REPEATS;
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
        Path path = Paths.get("../list_results.txt");
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            e.printStackTrace();
        }

        for (int cost : COSTS) {
            double fine = runTest(FineGrainedList::new, cost);
            double coarse = runTest(CoarseGrainedList::new, cost);
            System.out.println("cost=%dus fine=%.2fms coarse=%.2fms".formatted(cost, fine, coarse));
            append(path, "%d,%.2f,%.2f".formatted(cost, fine, coarse));
        }
    }
}
