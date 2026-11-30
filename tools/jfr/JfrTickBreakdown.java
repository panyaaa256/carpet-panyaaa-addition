import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Splits the Server thread samples of a JFR recording into tick phases and prints each phase's share and its
 * estimated cost in ms per tick (share × average tick).
 *
 * <pre>
 * java tools/jfr/JfrTickBreakdown.java recording.jfr [--mspt 28.9] [--thread "Server thread"] [--frame Class.method ...]
 * </pre>
 *
 * <ul>
 *   <li>Each sample goes to the first phase in {@link #PHASES} whose frame appears anywhere on its stack, so
 *       explosions are counted apart from the rest of the TNT tick.</li>
 *   <li>The average tick comes from the {@code minecraft.ServerTickTime} events written by {@code /jfr}, unless
 *       {@code --mspt} is given.</li>
 *   <li>{@code --frame} adds a cross-cutting row: the share of samples with that frame anywhere on the stack.</li>
 * </ul>
 */
public class JfrTickBreakdown {

    /** Phase name and the frames that put a sample into it, checked in this order. */
    private static final String[][] PHASES = {
            {"TNT explosion", "ServerExplosion.explode"},
            {"Items", "ItemEntity.tick"},
            {"TNT other (movement etc.)", "PrimedTnt.tick"},
            {"Block events", "ServerLevel.runBlockEvents"},
            {"Block entities", "Level.tickBlockEntities"},
            {"Chunk tick", "ServerChunkCache.tickChunks"},
            {"Scheduled ticks", "LevelTicks.tick"},
    };

    /** Cross-cutting frames reported by default, on top of the ones given with --frame. */
    private static final String[] DEFAULT_FRAMES = {
            "SimulationChunkTracker.getLevel",
            "ChunkMap.tick",
            "PistonMovingBlockEntity.tick",
            "PistonBaseBlock.triggerEvent",
    };

    public static void main(String[] args) throws IOException {
        Path file = null;
        Double mspt = null;
        String threadName = "Server thread";
        List<String> frames = new ArrayList<>(List.of(DEFAULT_FRAMES));
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--mspt" -> mspt = Double.parseDouble(args[++i]);
                case "--thread" -> threadName = args[++i];
                case "--frame" -> frames.add(args[++i]);
                default -> file = Path.of(args[i]);
            }
        }
        if (file == null) {
            System.err.println("usage: java JfrTickBreakdown.java <recording.jfr> [--mspt ms] [--thread name] [--frame Class.method]...");
            System.exit(2);
        }

        long total = 0;
        long[] phaseCounts = new long[PHASES.length + 1];
        long[] frameCounts = new long[frames.size()];
        double tickSum = 0;
        long tickEvents = 0;
        List<Double> ticks = new ArrayList<>();

        try (RecordingFile recording = new RecordingFile(file)) {
            while (recording.hasMoreEvents()) {
                RecordedEvent event = recording.readEvent();
                String type = event.getEventType().getName();
                if (type.equals("minecraft.ServerTickTime")) {
                    double ms = event.getLong("averageTickDuration") / 1_000_000.0;
                    tickSum += ms;
                    tickEvents++;
                    ticks.add(ms);
                    continue;
                }
                if (!type.equals("jdk.ExecutionSample")) {
                    continue;
                }
                RecordedThread thread = event.getThread("sampledThread");
                if (thread == null || !threadName.equals(thread.getJavaName())) {
                    continue;
                }
                RecordedStackTrace stack = event.getStackTrace();
                if (stack == null) {
                    continue;
                }
                total++;
                List<String> names = frameNames(stack);
                phaseCounts[classify(names)]++;
                for (int i = 0; i < frames.size(); i++) {
                    if (names.contains(frames.get(i))) {
                        frameCounts[i]++;
                    }
                }
            }
        }

        if (total == 0) {
            System.err.println("No samples on thread \"" + threadName + "\"");
            System.exit(1);
        }
        if (mspt == null) {
            if (tickEvents == 0) {
                System.err.println("No minecraft.ServerTickTime events; pass --mspt");
                System.exit(1);
            }
            mspt = tickSum / tickEvents;
        }

        System.out.printf(Locale.ROOT, "samples: %d (%s)%n", total, threadName);
        if (!ticks.isEmpty()) {
            ticks.sort(null);
            System.out.printf(Locale.ROOT, "tick: avg %.1f ms, p50 %.1f ms, p99 %.1f ms (%d ServerTickTime events)%n",
                    tickSum / tickEvents, percentile(ticks, 0.50), percentile(ticks, 0.99), tickEvents);
        }
        System.out.printf(Locale.ROOT, "ms/tick below = share × %.1f ms%n%n", mspt);

        Map<String, Long> rows = new LinkedHashMap<>();
        for (int i = 0; i < PHASES.length; i++) {
            rows.put(PHASES[i][0], phaseCounts[i]);
        }
        rows.put("Other", phaseCounts[PHASES.length]);
        printTable("phase", rows, total, mspt);

        System.out.println();
        Map<String, Long> frameRows = new LinkedHashMap<>();
        for (int i = 0; i < frames.size(); i++) {
            frameRows.put(frames.get(i), frameCounts[i]);
        }
        printTable("frame (anywhere on stack)", frameRows, total, mspt);
    }

    private static List<String> frameNames(RecordedStackTrace stack) {
        List<RecordedFrame> frames = stack.getFrames();
        List<String> names = new ArrayList<>(frames.size());
        for (RecordedFrame frame : frames) {
            if (!frame.isJavaFrame()) {
                continue;
            }
            String className = frame.getMethod().getType().getName();
            String simple = className.substring(className.lastIndexOf('.') + 1);
            int inner = simple.lastIndexOf('$');
            if (inner >= 0 && inner + 1 < simple.length() && !Character.isDigit(simple.charAt(inner + 1))) {
                simple = simple.substring(inner + 1);
            }
            names.add(simple + "." + frame.getMethod().getName());
        }
        return names;
    }

    private static int classify(List<String> names) {
        for (int i = 0; i < PHASES.length; i++) {
            for (int j = 1; j < PHASES[i].length; j++) {
                if (names.contains(PHASES[i][j])) {
                    return i;
                }
            }
        }
        return PHASES.length;
    }

    private static double percentile(List<Double> sorted, double p) {
        int index = (int) Math.ceil(p * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, index)));
    }

    private static void printTable(String title, Map<String, Long> rows, long total, double mspt) {
        int width = title.length();
        for (String name : rows.keySet()) {
            width = Math.max(width, name.length());
        }
        String format = "%-" + width + "s  %8s  %7s  %8s%n";
        System.out.printf(Locale.ROOT, format, title, "samples", "share", "ms/tick");
        for (Map.Entry<String, Long> row : rows.entrySet()) {
            double share = (double) row.getValue() / total;
            System.out.printf(Locale.ROOT, format, row.getKey(), row.getValue(),
                    String.format(Locale.ROOT, "%.1f%%", share * 100), String.format(Locale.ROOT, "%.2f", share * mspt));
        }
    }
}
