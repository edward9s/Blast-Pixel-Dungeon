package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFireblast;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfRegrowth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfWarding;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfWarding.Ward;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.watabou.utils.PathFinder;

import java.util.ArrayList;
import java.util.Set;

final class BlastAutoWands {
    private BlastAutoWands() {}

    static ArrayList<Wand> carried(Hero hero) {
        ArrayList<Wand> wands = new ArrayList<>();
        if (hero.belongings.weapon() instanceof MagesStaff) {
            Wand wand = ((MagesStaff) hero.belongings.weapon()).blastAutoPlayWand();
            if (wand != null) wands.add(wand);
        }
        if (!hero.belongings.lostInventory()) {
            for (Item item : hero.belongings) {
                if (item instanceof Wand) wands.add((Wand) item);
            }
        }
        return wands;
    }

    static boolean fireSafe(Hero hero, Mob target, WandOfFireblast wand) {
        Level level = Dungeon.level;
        Ballistica shot = new Ballistica(hero.pos, target.pos, wand.collisionProperties(target.pos));
        if (shot.collisionPos == hero.pos || target.isImmune(WandOfFireblast.class)) return false;
        Set<Integer> cone = wand.blastAutoCone(shot).cells;
        if (!cone.contains(target.pos)) return false;

        for (int cell : cone) {
            if (cell == hero.pos) continue;
            if (!level.insideMap(cell) || !hero.fieldOfView[cell] || level.heaps.get(cell) != null) {
                return false;
            }
            Char occupant = Actor.findChar(cell);
            if (occupant != null && occupant != target && !BlastAutoPlay.canSummonAttack(occupant)) {
                return false;
            }
            Trap trap = level.traps.get(cell);
            if (trap != null && trap.active) return false;

            if (!dryFireCell(level, cell)) return false;
        }

        // A burning monster can start a second fire after walking onto flammable terrain.
        for (Heap heap : level.heaps.valueList()) {
            if (!level.flamable[heap.pos]) continue;
            for (Item item : heap.items) {
                if (heap.type == Heap.Type.HEAP && fireSensitive(item)) return false;
                if (BlastBombHeap.isContainer(heap) && BlastBombHeap.isExposedBomb(item)) return false;
            }
        }
        return true;
    }

    static boolean fireSensitive(Item item) {
        return item instanceof BlastPickup || item instanceof Bomb || (item instanceof Scroll && !item.unique);
    }

    // Fire can enter flammable neighbors, and short casts can ignite them directly.
    static boolean dryFireCell(Level level, int cell) {
        if (level.flamable[cell]) return false;
        for (int offset : PathFinder.NEIGHBOURS8) {
            int neighbor = cell + offset;
            if (!level.insideMap(neighbor) || level.flamable[neighbor]) return false;
        }
        return true;
    }

    static int wardCell(Hero hero, Mob target, WandOfWarding wand) {
        if (!BlastAutoPlay.canSummonAttack(target)) return -1;
        Level level = Dungeon.level;
        boolean hasWard = false;
        for (Mob mob : level.mobs) {
            if (!(mob instanceof Ward) || !mob.isAlive()
                    || !wardCanShoot(level, mob.pos, target, mob.viewDistance)) continue;
            hasWard = true;
            if (wardAim(hero, mob.pos, wand) && wand.blastAutoCanWard(hero, mob.pos)) {
                return mob.pos;
            }
        }
        if (hasWard) return -1;

        Blob[] hazards = BlastAutoEnvironment.activeHazards(level);
        int best = -1;
        int nearest = Integer.MAX_VALUE;
        for (int cell = 0; cell < level.length(); cell++) {
            if (!hero.fieldOfView[cell] || !wardCanShoot(level, cell, target, 4)
                    || !openWardCell(level, cell, hazards)) continue;
            int distance = level.distance(hero.pos, cell);
            if (distance < nearest && wardAim(hero, cell, wand)
                    && wand.blastAutoCanWard(hero, cell)) {
                best = cell;
                nearest = distance;
            }
        }
        return best;
    }

    private static boolean wardCanShoot(Level level, int cell, Mob target, int range) {
        return cell != target.pos && level.distance(cell, target.pos) <= range
                && new Ballistica(cell, target.pos, Ballistica.MAGIC_BOLT).collisionPos == target.pos;
    }

    private static boolean wardAim(Hero hero, int cell, WandOfWarding wand) {
        return cell != hero.pos && hero.fieldOfView[cell]
                && new Ballistica(hero.pos, cell, wand.collisionProperties(cell)).collisionPos == cell
                && new Ballistica(hero.pos, cell, Ballistica.PROJECTILE).collisionPos == cell;
    }

    private static boolean openWardCell(Level level, int cell, Blob[] hazards) {
        if (!level.insideMap(cell) || !level.passable[cell] || level.solid[cell] || level.pit[cell]
                || level.avoid[cell] || Actor.findChar(cell) != null || level.heaps.get(cell) != null
                || level.plants.get(cell) != null || level.traps.get(cell) != null
                || BlastAutoEnvironment.hazardousAt(cell, hazards)) return false;
        // Keep wards in open rooms so their immovable bodies cannot seal passageways.
        for (int offset : PathFinder.NEIGHBOURS8) {
            int neighbor = cell + offset;
            if (!level.insideMap(neighbor) || !level.passable[neighbor] || level.solid[neighbor]
                    || level.pit[neighbor] || level.map[neighbor] == Terrain.OPEN_DOOR) return false;
        }
        return true;
    }

    static boolean grow(Hero hero, boolean[] safe, int[] distances) {
        if (hero.rooted || hero.buff(MagicImmune.class) != null) return false;
        for (Wand wand : carried(hero)) {
            if (!(wand instanceof WandOfRegrowth)) continue;
            WandOfRegrowth regrowth = (WandOfRegrowth) wand;
            if (!regrowth.blastAutoCanGrow(hero)) continue;
            int aim = growthCell(hero, safe, distances, regrowth);
            if (aim >= 0 && regrowth.blastAutoZap(hero, aim)) return true;
        }
        return false;
    }

    private static int growthCell(Hero hero, boolean[] safe, int[] distances, WandOfRegrowth wand) {
        Level level = Dungeon.level;
        int best = -1;
        int bestCount = 2;
        for (int cell = 0; cell < level.length(); cell++) {
            if (cell == hero.pos || !safe[cell] || !hero.fieldOfView[cell]
                    || level.distance(hero.pos, cell) > 8 || distances[cell] == Integer.MAX_VALUE) continue;
            Ballistica shot = new Ballistica(hero.pos, cell, wand.collisionProperties(cell));
            if (shot.collisionPos != cell) continue;
            int count = plantable(hero, level, safe, distances, wand.blastAutoCone(shot).cells);
            if (count > bestCount) {
                best = cell;
                bestCount = count;
            }
        }
        return best;
    }

    private static int plantable(Hero hero, Level level, boolean[] safe,
                                 int[] distances, Set<Integer> footprint) {
        int count = 0;
        for (int cell : footprint) {
            if (cell == hero.pos) continue;
            if (!level.insideMap(cell) || !hero.fieldOfView[cell] || Actor.findChar(cell) != null) {
                return 0;
            }
            if (safe[cell] && distances[cell] < Integer.MAX_VALUE
                    && level.map[cell] != Terrain.HIGH_GRASS
                    && BlastAutoFarming.canHostRegrowth(level.map[cell]) && level.plants.get(cell) == null) {
                count++;
            }
        }
        return count;
    }
}
