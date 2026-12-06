package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.watabou.utils.FileUtils;
import com.watabou.utils.PathFinder;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.TreeMap;

/** Bounded, opt-in wall-clock profiling. No file writes during gameplay. */
public final class BlastPerformance {
    static final String FILE_NAME = "blast-performance.json";
    private static final long WINDOW_NS = 5_000_000_000L;
    private static final long SLOW_NS = 50_000_000L;
    private static final int MAX_WINDOWS = 120;
    private static volatile boolean enabled;
    private static int slot = -1;
    private static long epoch;
    private static long windowStart;
    private static long lastFrame;
    private static int depth, branch, cells;
    private static final TreeMap<String, Metric> metrics = new TreeMap<>();
    private static final ArrayDeque<String> windows = new ArrayDeque<>();
    private static final ThreadLocal<Decision> decision = new ThreadLocal<>();

    private BlastPerformance() {}

    private static final class Metric {
        long calls, total, max, slow;
        void add(long nanos) {
            calls++;
            total += nanos;
            max = Math.max(max, nanos);
            if (nanos >= SLOW_NS) slow++;
        }
    }

    private static final class Decision {
        String phase = "setup";
        long since;
        Decision(long since) { this.since = since; }
    }

    public static synchronized void beginGame(int saveSlot) {
        enabled = false;
        slot = saveSlot;
        metrics.clear();
        windows.clear();
        lastFrame = 0;
        windowStart = 0;
        epoch = System.nanoTime();
        try {
            FileUtils.deleteFile(GamesInProgress.gameFolder(slot) + "/" + FILE_NAME);
        } catch (RuntimeException error) {
            System.err.println("Blast performance cleanup failed: " + error);
        }
        enabled = BlastSettings.performanceProfile();
    }

    public static synchronized void setEnabled(boolean value) {
        if (enabled == value) return;
        if (enabled && !metrics.isEmpty()) rotate(System.nanoTime());
        epoch = System.nanoTime();
        windowStart = 0;
        lastFrame = 0;
        enabled = value;
    }

    public static long start() {
        return enabled ? System.nanoTime() : 0L;
    }

    public static void end(String name, long started) {
        if (started != 0L && enabled) record(name, started, System.nanoTime());
    }

    public static long beginDecision() {
        long started = start();
        if (started != 0L) decision.set(new Decision(started));
        return started;
    }

    public static void phase(String name) {
        if (!enabled) return;
        Decision sample = decision.get();
        if (sample == null) return;
        long now = System.nanoTime();
        record("phase-" + sample.phase, sample.since, now);
        sample.phase = name;
        sample.since = now;
    }

    public static void finishDecision(long started) {
        if (started == 0L) return;
        Decision sample = decision.get();
        decision.remove();
        if (!enabled) return;
        long now = System.nanoTime();
        if (sample != null) record("phase-" + sample.phase, sample.since, now);
        record("auto-decision", started, now);
    }

    public static void buildDistanceMap(int origin, boolean[] passable) {
        long started = start();
        try {
            PathFinder.buildDistanceMap(origin, passable);
        } finally {
            end("auto-play-distance-map", started);
        }
    }

    /** Wall-clock interval between GameScene updates, not GPU execution time. */
    public static void frame() {
        if (!enabled) return;
        frameEnabled();
    }

    private static synchronized void frameEnabled() {
        if (!enabled || slot <= 0) return;
        long now = System.nanoTime();
        if (lastFrame != 0L) record("frame-interval", lastFrame, now);
        lastFrame = now;
    }

    public static synchronized void resetFrame() {
        lastFrame = 0;
    }

    private static synchronized void record(String name, long started, long now) {
        if (!enabled || slot <= 0 || started - epoch < 0 || now - started < 0) return;
        if (windowStart == 0L) beginWindow(started);
        if (now - windowStart >= WINDOW_NS || depth != Dungeon.depth || branch != Dungeon.branch) {
            rotate(now);
        }
        Metric metric = metrics.get(name);
        if (metric == null) {
            metric = new Metric();
            metrics.put(name, metric);
        }
        metric.add(now - started);
    }

    private static void beginWindow(long now) {
        windowStart = now;
        depth = Dungeon.depth;
        branch = Dungeon.branch;
        cells = Dungeon.level == null ? 0 : Dungeon.level.length();
    }

    private static void rotate(long now) {
        if (!metrics.isEmpty()) {
            if (windows.size() == MAX_WINDOWS) windows.removeFirst();
            windows.addLast(windowJson(now));
            metrics.clear();
        }
        beginWindow(now);
    }

    private static String windowJson(long now) {
        Runtime runtime = Runtime.getRuntime();
        StringBuilder json = new StringBuilder("{\"duration_ns\":");
        json.append(Math.max(0L, now - windowStart))
            .append(",\"depth\":").append(depth)
            .append(",\"branch\":").append(branch)
            .append(",\"map_cells\":").append(cells)
            .append(",\"heap_used_bytes\":").append(runtime.totalMemory() - runtime.freeMemory())
            .append(",\"heap_allocated_bytes\":").append(runtime.totalMemory())
            .append(",\"metrics\":{");
        boolean first = true;
        for (Map.Entry<String, Metric> entry : metrics.entrySet()) {
            if (!first) json.append(',');
            first = false;
            Metric m = entry.getValue();
            json.append('"').append(entry.getKey()).append("\":{\"calls\":").append(m.calls)
                .append(",\"total_ns\":").append(m.total)
                .append(",\"mean_ns\":").append(m.total / m.calls)
                .append(",\"max_ns\":").append(m.max)
                .append(",\"slow_calls\":").append(m.slow).append('}');
        }
        return json.append("}}").toString();
    }

    /** Only called at explicit save export; capture the unfinished window too. */
    public static void export() {
        final String path, content;
        synchronized (BlastPerformance.class) {
            if (slot <= 0 || (windows.isEmpty() && metrics.isEmpty())) return;
            path = GamesInProgress.gameFolder(slot) + "/" + FILE_NAME;
            StringBuilder json = new StringBuilder("{\"schema\":1,\"slow_threshold_ns\":")
                    .append(SLOW_NS).append(",\"windows\":[");
            boolean first = true;
            for (String window : windows) {
                if (!first) json.append(',');
                first = false;
                json.append(window);
            }
            if (!metrics.isEmpty()) {
                if (!first) json.append(',');
                json.append(windowJson(System.nanoTime()));
            }
            content = json.append("]}").toString();
        }
        try {
            com.badlogic.gdx.files.FileHandle file = FileUtils.getFileHandle(path);
            file.parent().mkdirs();
            file.writeString(content, false, "UTF-8");
        } catch (RuntimeException error) {
            // Surface diagnostic failure without preventing the normal save export.
            System.err.println("Blast performance export failed: " + error);
        }
    }
}
