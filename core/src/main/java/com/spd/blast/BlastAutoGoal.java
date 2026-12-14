package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;

import java.util.function.BooleanSupplier;

/** The destination of the current auto-clear task. */
final class BlastAutoGoal {
    enum Kind { PICKUP, CHEST, FRONTIER, OBJECTIVE }
    enum Task { LOCK, QUEST_NPC, CANDLE, OFFERING, ORE, VEIN, GUARDIAN, VAULT, REWARD, BRANCH, WELL, STAIRS, KEY_RETURN, AQUA }

    final Kind kind;
    final int cell;
    final Heap heap;
    final Item item;
    final Task task;
    final int radius;
    private final BooleanSupplier pending;

    private BlastAutoGoal(Kind kind, int cell, Heap heap, Item item) {
        this(kind, cell, heap, item, null, kind == Kind.CHEST ? 1 : 0, null);
    }

    private BlastAutoGoal(Kind kind, int cell, Heap heap, Item item,
                          Task task, int radius, BooleanSupplier pending) {
        this.kind = kind;
        this.cell = cell;
        this.heap = heap;
        this.item = item;
        this.task = task;
        this.radius = radius;
        this.pending = pending;
    }

    static BlastAutoGoal objective(Task task, int cell, int radius, BooleanSupplier pending) {
        return new BlastAutoGoal(Kind.OBJECTIVE, cell, null, null, task, radius, pending);
    }

    static long key(Task task, int cell) {
        return ((long) task.ordinal() << 32) | (cell & 0xffffffffL);
    }

    Object key() {
        switch (kind) {
            case PICKUP: return item;
            case CHEST: return heap;
            case OBJECTIVE: return key(task, cell);
            default: return cell;
        }
    }

    boolean present() {
        if (kind == Kind.FRONTIER) return true;
        if (kind == Kind.OBJECTIVE) return pending.getAsBoolean();
        if (Dungeon.level.heaps.get(cell) != heap || heap.pos != cell) return false;
        return kind == Kind.CHEST ? heap.type == Heap.Type.CHEST
                : heap.type == Heap.Type.HEAP && heap.items.contains(item);
    }

    String description() {
        return (task == null ? kind.name() : task.name()) + "@" + cell + (item == null ? "" : "/" + item.getClass().getSimpleName());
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
