package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.Key;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.CrystalKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.WornKey;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;

/** Native key ownership and the main-floor obligation it represents. */
final class BlastAutoKeys {
    private BlastAutoKeys() {}

    static boolean pending(Level level) {
        if (Dungeon.branch != 0) return false;
        boolean pending = uncollected(level, Key.class);
        for (Notes.KeyRecord record : Notes.getRecords(Notes.KeyRecord.class)) {
            if (record.depth() != Dungeon.depth) continue;
            boolean orphan = !hasLock(level, record.type());
            if (orphan && !record.blastNoLock) {
                BlastLog.debug("auto-clear orphan-key depth=" + Dungeon.depth
                        + " type=" + record.type().getSimpleName() + " quantity=" + record.quantity());
            }
            record.blastNoLock = orphan;
            if (!orphan) pending = true;
        }
        return pending;
    }

    static boolean uncollected(Level level, Class<? extends Key> type) {
        for (Heap heap : level.heaps.valueList()) {
            if (heap.type == Heap.Type.FOR_SALE) continue;
            for (Item item : heap.items) {
                if (type.isInstance(item) && ((Key) item).depth == Dungeon.depth) return true;
            }
        }
        return false;
    }

    private static boolean hasLock(Level level, Class<? extends Key> type) {
        if (type != IronKey.class && type != CrystalKey.class
                && type != GoldenKey.class && type != WornKey.class) return true;
        for (int terrain : level.map) {
            if (type == IronKey.class && terrain == Terrain.LOCKED_DOOR
                    || type == CrystalKey.class && terrain == Terrain.CRYSTAL_DOOR
                    || type == WornKey.class && terrain == Terrain.LOCKED_EXIT) return true;
        }
        for (Heap heap : level.heaps.valueList()) {
            if (type == CrystalKey.class && heap.type == Heap.Type.CRYSTAL_CHEST
                    || type == GoldenKey.class && heap.type == Heap.Type.LOCKED_CHEST) return true;
        }
        return false;
    }

    static boolean held(int depth) {
        for (Notes.KeyRecord record : Notes.getRecords(Notes.KeyRecord.class)) {
            if (record.depth() == depth && !record.blastNoLock) return true;
        }
        return false;
    }

    static int returnDepth() {
        if (Dungeon.branch != 0) return -1;
        int destination = -1;
        int closest = Integer.MAX_VALUE;
        for (Notes.KeyRecord record : Notes.getRecords(Notes.KeyRecord.class)) {
            if (record.blastNoLock) continue;
            int depth = record.depth();
            int distance = Math.abs(Dungeon.depth - depth);
            if (distance == 0 || distance > closest || distance == closest && depth >= destination
                    || !Dungeon.levelHasBeenGenerated(depth, 0)) continue;
            destination = depth;
            closest = distance;
        }
        return destination;
    }
}
