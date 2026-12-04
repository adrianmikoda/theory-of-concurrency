package lab8;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.imageio.ImageIO;

class MandelbrotTask implements Callable<int[]> {
    private final int startY;
    private final int endY;

    public MandelbrotTask(int startY, int endY) {
        this.startY = startY;
        this.endY = endY;
    }

    @Override
    public int[] call() {
        int[] result = new int[(endY - startY) * Mandelbrot.WIDTH];
        for (int y = startY; y < endY; y++) {
            for (int x = 0; x < Mandelbrot.WIDTH; x++) {
                double zx = 0;
                double zy = 0;
                double cX = (x - 400) / Mandelbrot.ZOOM;
                double cY = (y - 300) / Mandelbrot.ZOOM;
                int iter = Mandelbrot.MAX_ITER;
                while (zx * zx + zy * zy < 4 && iter > 0) {
                    double tmp = zx * zx - zy * zy + cX;
                    zy = 2.0 * zx * zy + cY;
                    zx = tmp;
                    iter--;
                }
                int c = 255 * (Mandelbrot.MAX_ITER - iter) / Mandelbrot.MAX_ITER;
                result[(y - startY) * Mandelbrot.WIDTH + x] = (c << 16) | (c << 8) | c;
            }
        }
        return result;
    }
}

public class Mandelbrot {
    public static final int WIDTH = 800;
    public static final int HEIGHT = 600;
    public static final double ZOOM = 150;
    public static final int MAX_ITER = 1000;

    private static final int REPEATS = 3;
    private static final int[] TASKS = {1, 10, 100, 600};

    private static final String[] NAMES = {
            "SingleThread", "Fixed(2)", "Fixed(4)", "Fixed(8)", "Fixed(12)", "Cached", "WorkStealing"
    };
    private static final List<Supplier<ExecutorService>> FACTORIES = List.of(
            Executors::newSingleThreadExecutor,
            () -> Executors.newFixedThreadPool(2),
            () -> Executors.newFixedThreadPool(4),
            () -> Executors.newFixedThreadPool(8),
            () -> Executors.newFixedThreadPool(12),
            Executors::newCachedThreadPool,
            Executors::newWorkStealingPool
    );

    private static BufferedImage compute(ExecutorService executor, int tasks) throws Exception {
        List<Future<int[]>> futures = new ArrayList<>();
        for (int i = 0; i < tasks; i++) {
            int startY = i * HEIGHT / tasks;
            int endY = (i + 1) * HEIGHT / tasks;
            futures.add(executor.submit(new MandelbrotTask(startY, endY)));
        }

        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < tasks; i++) {
            int startY = i * HEIGHT / tasks;
            int endY = (i + 1) * HEIGHT / tasks;
            int[] rows = futures.get(i).get();
            image.setRGB(0, startY, WIDTH, endY - startY, rows, 0, WIDTH);
        }
        return image;
    }

    private static double runTest(Supplier<ExecutorService> factory, int tasks) throws Exception {
        double sum = 0;
        for (int i = 0; i < REPEATS; i++) {
            ExecutorService executor = factory.get();
            long start = System.nanoTime();
            compute(executor, tasks);
            sum += (System.nanoTime() - start) / 1e6;
            executor.shutdown();
            executor.awaitTermination(10, TimeUnit.SECONDS);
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

    public static void main(String[] args) throws Exception {
        Path path = Paths.get("../results.txt");
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            e.printStackTrace();
        }

        for (int i = 0; i < NAMES.length; i++) {
            for (int tasks : TASKS) {
                double time = runTest(FACTORIES.get(i), tasks);
                System.out.println("%s tasks=%d time=%.2fms".formatted(NAMES[i], tasks, time));
                append(path, "%s,%d,%.2f".formatted(NAMES[i], tasks, time));
            }
        }

        ExecutorService executor = Executors.newFixedThreadPool(12);
        ImageIO.write(compute(executor, 600), "png", new File("../mandelbrot.png"));
        executor.shutdown();
    }
}
