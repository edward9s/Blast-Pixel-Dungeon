package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.Key;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;

/** Native key ownership and the main-floor obligation it represents. */
final class BlastAutoKeys {
    private BlastAutoKeys() {}

    static boolean pending(Level level) {
        if (Dungeon.branch != 0) return false;
        int depth = Dungeon.depth;
        if (held(depth)) return true;
        for (Heap heap : level.heaps.valueList()) {
            if (heap.type == Heap.Type.FOR_SALE) continue;
            for (Item item : heap.items) {
                if (item instanceof Key && ((Key) item).depth == depth) return true;
            }
        }
        return false;
    }

    static boolean held(int depth) {
        for (Notes.KeyRecord record : Notes.getRecords(Notes.KeyRecord.class)) {
            if (record.depth() == depth) return true;
        }
        return false;
    }

    static int returnDepth() {
        if (Dungeon.branch != 0) return -1;
        int destination = -1;
        int closest = Integer.MAX_VALUE;
        for (Notes.KeyRecord record : Notes.getRecords(Notes.KeyRecord.class)) {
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
