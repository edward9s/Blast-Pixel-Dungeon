package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;

import java.util.HashMap;
import java.util.function.IntUnaryOperator;

/** Reuse only deterministic ray geometry during one target's attack evaluation. */
public final class BlastAutoAim {
    private static final ThreadLocal<BlastAutoAim> ACTIVE = new ThreadLocal<>();
    private final Hero hero;
    private final Mob target;
    private final Level level;
    private final int origin;
    private final int targetCell;
    private HashMap<Long, Integer> collisions;

    BlastAutoAim(Hero hero, Mob target) {
        this.hero = hero;
        this.target = target;
        level = Dungeon.level;
        origin = hero.pos;
        targetCell = target.pos;
    }

    /** Invalidate before any attempted action, including one that returns false. */
    void clear() {
        if (collisions != null) collisions.clear();
    }

    int find(Item item) {
        if (Dungeon.hero != hero || Dungeon.level != level || hero.pos != origin
                || target.pos != targetCell || ACTIVE.get() != null) {
            throw new IllegalStateException("Invalid auto-aim evaluation scope");
        }
        long started = BlastPerformance.start();
        ACTIVE.set(this);
        try {
            // Preserve the native virtual targeting method, including projecting
            // enchantments and any RNG draws. Cache the underlying ray only.
            return findCell(level.width(), level.length() / level.width(), targetCell,
                    cell -> item.targetingPos(hero, cell));
        } finally {
            ACTIVE.remove();
            BlastPerformance.end("combat-aim", started);
        }
    }

    /** Native autoAim tries the target first, then all cells at Chebyshev
     * distance <= 2 in ascending map-index order (including the target again).
     * No full-map distance buffer or scan is required on an all-passable grid.
     */
    static int findCell(int width, int height, int target, IntUnaryOperator targetingPos) {
        if (targetingPos.applyAsInt(target) == target) return target;
        int x = target % width, y = target / width;
        for (int row = Math.max(0, y - 2); row <= Math.min(height - 1, y + 2); row++) {
            for (int col = Math.max(0, x - 2); col <= Math.min(width - 1, x + 2); col++) {
                int cell = row * width + col;
                if (targetingPos.applyAsInt(cell) == target) return cell;
            }
        }
        return -1;
    }

    /** Called by the two upstream collision-only targeting methods.
     * Outside automatic scoring their original ray behavior is unchanged.
     */
    public static int collision(int from, int to, int params) {
        BlastAutoAim aim = ACTIVE.get();
        if (aim == null) return new Ballistica(from, to, params).collisionPos;
        if (aim.level != Dungeon.level || aim.origin != from) {
            throw new IllegalStateException("Auto-aim ray changed its origin or floor");
        }
        if (aim.collisions == null) aim.collisions = new HashMap<>();
        long key = ((long) to << 32) | (params & 0xffffffffL);
        Integer cached = aim.collisions.get(key);
        if (cached != null) return cached;
        long started = BlastPerformance.start();
        try {
            int collision = new Ballistica(from, to, params, true).collisionPos;
            aim.collisions.put(key, collision);
            return collision;
        } finally {
            BlastPerformance.end("combat-aim-ray", started);
        }
    }
}
