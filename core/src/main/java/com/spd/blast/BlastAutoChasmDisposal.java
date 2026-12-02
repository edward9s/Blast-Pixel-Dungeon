package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.utils.PathFinder;

/** Use the native chasm drop to move one spare to the next dungeon floor. */
final class BlastAutoChasmDisposal {
    enum Action { NONE, MOVE, THROW }

    private BlastAutoChasmDisposal() {}

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances) {
        Bag backpack = hero.belongings.backpack;
        Level level = Dungeon.level;
        // Chasm drops are saved by depth and can be collected through floor 26.
        if (backpack.items.size() < backpack.capacity() || hero.belongings.lostInventory()
                || Dungeon.branch != 0 || Dungeon.depth >= 26 || hero.flying
                || level.pit[hero.pos]) return Action.NONE;

        Item spare = BlastAutoEquipment.spareForChasm(hero,
                BlastAutoShop.hasReachableShop(hero, distances));
        if (spare == null) return Action.NONE;

        int nearestStand = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < level.length(); cell++) {
            if (level.map[cell] != Terrain.CHASM || !level.insideMap(cell)
                    || !(hero.fieldOfView[cell] || level.visited[cell] || level.mapped[cell])
                    || level.solid[cell] || level.heaps.get(cell) != null
                    || level.plants.get(cell) != null || level.traps.get(cell) != null
                    || Actor.findChar(cell) != null) continue;
            if (spare.throwPos(hero, cell) == cell) {
                BlastLog.debug("auto-gear action=throw-chasm item="
                        + spare.getClass().getSimpleName() + " target=" + cell);
                spare.setCurrent(hero);
                spare.cast(hero, cell);
                return Action.THROW;
            }
            if (hero.rooted) continue;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int stand = cell + offset;
                if (level.insideMap(stand) && safe[stand] && !level.pit[stand]
                        && stand != hero.pos && distances[stand] < shortest) {
                    nearestStand = stand;
                    shortest = distances[stand];
                }
            }
        }

        if (nearestStand == -1) return Action.NONE;
        hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(nearestStand, safe, distances));
        return Action.MOVE;
    }
}
