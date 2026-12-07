package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;

/** The destination of the current ordinary auto-clear task. */
final class BlastAutoGoal {
    enum Kind { PICKUP, CHEST, FRONTIER }

    final Kind kind;
    final int cell;
    final Heap heap;
    final Item item;

    private BlastAutoGoal(Kind kind, int cell, Heap heap, Item item) {
        this.kind = kind;
        this.cell = cell;
        this.heap = heap;
        this.item = item;
    }

    static BlastAutoGoal pickup(Heap heap, Item item) {
        return new BlastAutoGoal(Kind.PICKUP, heap.pos, heap, item);
    }

    static BlastAutoGoal chest(Heap heap) {
        return new BlastAutoGoal(Kind.CHEST, heap.pos, heap, null);
    }

    static BlastAutoGoal frontier(int cell) {
        return new BlastAutoGoal(Kind.FRONTIER, cell, null, null);
    }
}
