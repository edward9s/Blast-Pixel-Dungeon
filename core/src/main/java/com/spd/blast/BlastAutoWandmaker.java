package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CeremonialCandle;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.RitualSiteRoom;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.watabou.utils.PathFinder;

/** Automation for the Wandmaker's quest items. */
final class BlastAutoWandmaker {
    private BlastAutoWandmaker() {}

    private static boolean returningDust(Hero hero) {
        return BlastAutoQuests.automaticTransition(hero) && Dungeon.branch == 0
                && !hero.belongings.lostInventory()
                && hero.belongings.getItem(CorpseDust.class) != null
                && !BlastAutoClear.returning(hero);
    }

    static Wandmaker dustRecipient(Hero hero) {
        if (hero.rooted || !returningDust(hero)) return null;
        Level level = Dungeon.level;
        for (Mob mob : level.mobs) {
            if (mob instanceof Wandmaker && mob.isAlive()
                    && (hero.fieldOfView[mob.pos] || level.visited[mob.pos])
                    && ((Wandmaker) mob).blastQuestReady()) return (Wandmaker) mob;
        }
        return null;
    }

    /** Killing distant dust wraiths speeds up the next spawn; fight them at melee range. */
    static boolean deferWraith(Hero hero, Mob mob) {
        return mob instanceof CorpseDust.DustWraith
                && !Dungeon.level.adjacent(hero.pos, mob.pos) && returningDust(hero);
    }

    private static RitualSiteRoom ritualRoom(Level level) {
        int center = CeremonialCandle.ritualPos;
        if (Dungeon.branch != 0 || !(level instanceof RegularLevel) || !level.insideMap(center)) return null;
        Room room = ((RegularLevel) level).room(center);
        return room instanceof RitualSiteRoom ? (RitualSiteRoom) room : null;
    }

    static boolean isPlacedCandle(Level level, int cell, Item item) {
        if (!(item instanceof CeremonialCandle) || !((CeremonialCandle) item).aflame
                || ritualRoom(level) == null) return false;
        int center = CeremonialCandle.ritualPos;
        for (int offset : PathFinder.NEIGHBOURS4) {
            if (cell == center + offset) return true;
        }
        return false;
    }

    static boolean placeCandles(Hero hero, boolean[] safe, int[] distances) {
        if (hero.rooted || hero.belongings.lostInventory()) return false;
        CeremonialCandle candle = hero.belongings.getItem(CeremonialCandle.class);
        if (candle == null || candle.quantity() <= 0) return false;
        Level level = Dungeon.level;
        RitualSiteRoom room = ritualRoom(level);
        if (room == null) return false;
        int center = CeremonialCandle.ritualPos;
        if (!(hero.fieldOfView[center] || level.visited[center] || level.mapped[center])
                || BlastAutoPlay.hasVisibleEnemy(hero)) return false;

        BlastAutoGoal.Task task = BlastAutoGoal.Task.CANDLE;
        int missing = 0;
        int destination = -1;
        int stand = -1;
        int shortest = Integer.MAX_VALUE;
        for (int offset : PathFinder.NEIGHBOURS4) {
            int cell = center + offset;
            Heap heap = level.heaps.get(cell);
            if (heap != null && heap.type == Heap.Type.HEAP
                    && BlastAutoPickup.firstEligibleItem(heap, item -> item instanceof CeremonialCandle) != null) {
                continue;
            }
            missing++;
            if (!safe[cell] || (heap != null && heap.type != Heap.Type.HEAP)) continue;
            for (int adjacent : PathFinder.NEIGHBOURS8) {
                int candidate = cell + adjacent;
                if (!level.insideMap(candidate) || candidate == center || !safe[candidate]
                        || !BlastAutoPlay.preferTask(task, cell, distances[candidate], destination, shortest)
                        || !room.inside(level.cellToPoint(candidate))
                        || new Ballistica(candidate, cell, Ballistica.PROJECTILE).collisionPos != cell) continue;
                destination = cell;
                stand = candidate;
                shortest = distances[candidate];
            }
        }

        if (destination < 0 || candle.quantity() < missing) return false;
        final int target = destination;
        BlastAutoGoal objective = BlastAutoGoal.objective(task, target, 1, () -> {
            Heap heap = level.heaps.get(target);
            return ritualRoom(level) != null && (heap == null
                    || BlastAutoPickup.firstEligibleItem(heap, item -> item instanceof CeremonialCandle) == null);
        });
        if (stand != hero.pos) return BlastAutoPlay.moveTask(hero, objective, stand, safe, distances);
        if (candle.throwPos(hero, destination) != destination) return false;
        BlastAutoPlay.actOnTask(hero, objective);
        BlastLog.debug("auto-wandmaker action=throw-candle target=" + destination + " missing=" + missing);
        candle.setCurrent(hero);
        candle.cast(hero, destination);
        return true;
    }
}
