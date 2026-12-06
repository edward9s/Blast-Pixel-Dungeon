package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

/** A per-save JSON array, included by the existing save export. */
public final class BlastLog {
    static final String FILE_NAME = "blast-debug.json";
    private static final String LEGACY_FILE_NAME = "blast-debug.txt";
    private static final int EMPTY_ARRAY_BYTES = 2;
    private static final int SCHEMA_VERSION = 1;
    private static final long MAX_BYTES = 1024 * 1024;

    private static int slot = -1;
    private static RandomAccessFile writer;
    private static long size;
    private static long sequence;
    private static boolean opened;
    private static boolean failed;

    private BlastLog() {}

    /** A new entry into a save replaces its previous diagnostic file. */
    public static synchronized void beginGame(int saveSlot) {
        if (saveSlot <= 0) throw new IllegalArgumentException("Invalid save slot: " + saveSlot);
        BlastPerformance.beginGame(saveSlot);
        close();
        slot = saveSlot;
        sequence = 0;
        opened = false;
        failed = false;
        try {
            if (BlastSettings.debugLog()) {
                open(false);
                Bundle data = new Bundle();
                data.put("game_version", Game.version);
                debug("session-start", data);
            } else {
                // Do not export a stale log from a previous visit to this save.
                FileUtils.deleteFile(GamesInProgress.gameFolder(slot) + "/" + FILE_NAME);
            }
            if (!failed) {
                FileUtils.deleteFile(GamesInProgress.gameFolder(slot) + "/" + LEGACY_FILE_NAME);
            }
        } catch (IOException | RuntimeException error) {
            report(error);
        }
    }

    /** The setting may be toggled off without losing the current session. */
    public static synchronized void stop() {
        close();
    }

    public static synchronized void debug(String message) {
        if (!BlastSettings.debugLog() || slot < 0 || failed) return;
        int space = message.indexOf(' ');
        String event = space < 0 ? message : message.substring(0, space);
        Bundle data = new Bundle();
        data.put("message", message);
        debug(event, data);
    }

    static synchronized void debug(String event, Bundle data) {
        if (!BlastSettings.debugLog() || slot < 0 || failed) return;
        try {
            if (writer == null) open(opened);
            Bundle record = new Bundle();
            record.put("schema", SCHEMA_VERSION);
            record.put("seq", ++sequence);
            record.put("event", event);
            record.put("blast_version", BlastVersion.VERSION);
            if (Dungeon.level != null && Dungeon.hero != null) {
                record.put("depth", Dungeon.depth);
                record.put("branch", Dungeon.branch);
                record.put("hero_cell", Dungeon.hero.pos);
                record.put("auto_play", BlastSettings.testAutoPlay());
                record.put("paused", BlastAutoPlay.isPaused());
            }
            record.put("data", data);
            append(record.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException error) {
            report(error);
        }
    }

    private static void append(byte[] record) throws IOException {
        if (size + record.length + 2 > MAX_BYTES && size > EMPTY_ARRAY_BYTES) {
            close();
            open(false);
        }

        // Replace the closing bracket and keep the file readable after every record.
        boolean hasRecords = size > EMPTY_ARRAY_BYTES;
        writer.seek(size - (hasRecords ? 2 : 1));
        if (hasRecords) writer.writeByte(',');
        writer.writeByte('\n');
        writer.write(record);
        writer.writeBytes("\n]");
        size = writer.getFilePointer();
    }

    private static void open(boolean append) throws IOException {
        String path = GamesInProgress.gameFolder(slot) + "/" + FILE_NAME;
        com.badlogic.gdx.files.FileHandle file = FileUtils.getFileHandle(path);
        file.parent().mkdirs();
        writer = new RandomAccessFile(file.file(), "rw");
        if (!append || writer.length() == 0) {
            writer.setLength(0);
            writer.writeBytes("[]");
        }
        size = writer.length();
        opened = true;
    }

    private static void close() {
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException error) {
                System.err.println("Blast debug close failed: " + error);
            }
        }
        writer = null;
    }

    private static void report(Exception error) {
        close();
        failed = true;
        System.err.println("Blast debug write failed: " + error);
    }
}
