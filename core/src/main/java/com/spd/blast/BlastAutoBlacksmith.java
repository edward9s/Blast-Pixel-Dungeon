package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalSpire;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalGuardian;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollGeomancer;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollSapper;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DarkGold;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Pickaxe;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.MiningLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.utils.PathFinder;

import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;

/** Native mining actions and scoped movement for the troll blacksmith quest. */
final class BlastAutoBlacksmith {
    // The blacksmith awards 50 favor per piece, capped at 2,000.
    private static final int GOLD_FOR_FULL_REWARD = 40;

    private BlastAutoBlacksmith() {}

    static boolean active() {
        return Dungeon.branch == 1 && Dungeon.level instanceof MiningLevel
                && Blacksmith.Quest.given() && !Blacksmith.Quest.completed();
    }

    static boolean phase() {
        return active() && BlastSettings.testAutoPlay() && !BlastAutoPlay.isPaused();
    }

    static boolean guardianDemolition() {
        return phase() && Blacksmith.Quest.Type() == Blacksmith.Quest.CRYSTAL
                && !Blacksmith.Quest.bossBeaten();
    }

    static boolean isQuestGuardian(Mob mob) {
        return mob instanceof CrystalGuardian && guardianDemolition();
    }

    static void finishDownedGuardians(Hero hero) {
        if (!guardianDemolition()) return;
        for (Mob mob : Dungeon.level.mobs.toArray(new Mob[0])) {
            if (mob instanceof CrystalGuardian && ((CrystalGuardian) mob).recovering()) {
                mob.die(hero);
            }
        }
    }

    static boolean mine(Hero hero, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (!active() || hero.belongings.getItem(Pickaxe.class) == null
                || (BlastSettings.autoClear() && fullReward(hero))) return false;
        BlastAutoGoal.Task task = BlastAutoGoal.Task.VEIN;
        int target = -1;
        int stand = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < level.length(); cell++) {
            if (level.map[cell] != Terrain.WALL_DECO
                    || !(level.visited[cell] || level.mapped[cell]
                        || hero.fieldOfView[cell])) continue;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int next = cell + offset;
                if (!level.insideMap(next) || !safe[next]
                        || !BlastAutoPlay.preferTask(task, cell, distances[next], target, shortest)) continue;
                target = cell;
                stand = next;
                shortest = distances[next];
            }
        }
        if (target < 0) return false;
        BlastAutoGoal objective = vein(level, target);
        if (hero.pos == stand) {
            return BlastAutoPlay.stepTask(hero, objective, new HeroAction.Mine(target), 0);
        }
        return !hero.rooted && BlastAutoPlay.moveTask(hero, objective, stand, safe, distances);
    }

    private static BlastAutoGoal vein(Level level, int cell) {
        return BlastAutoGoal.objective(BlastAutoGoal.Task.VEIN, cell, 1,
                () -> level.map[cell] == Terrain.WALL_DECO);
    }

    static boolean canSeekGold(Hero hero) {
        return BlastSettings.autoClear() && phase() && !hero.rooted && !fullReward(hero)
                && hero.belongings.getItem(Pickaxe.class) != null;
    }

    static boolean excavatable(int terrain) {
        return terrain == Terrain.WALL || terrain == Terrain.MINE_BOULDER
                || terrain == Terrain.MINE_CRYSTAL;
    }

    /** Recover quest ore beyond the fog using the same safety map as normal auto-play. */
    static boolean seekGold(Hero hero, boolean[] safe) {
        Level level = Dungeon.level;
        int length = level.length();
        boolean[] floor = new boolean[length];
        int[] veins = new int[length];
        Arrays.fill(veins, -1);
        boolean hasGoal = false;
        int retainedVein = -1;
        for (int cell = 0; cell < length; cell++) {
            floor[cell] = safe[cell] && level.passable[cell];
            if (level.map[cell] != Terrain.WALL_DECO || !level.insideMap(cell)) continue;
            if (BlastAutoPlay.retainedTask(BlastAutoGoal.Task.VEIN, cell)) retainedVein = cell;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int stand = cell + offset;
                if (!safe[stand] || !BlastAutoPlay.taskAvailable(BlastAutoGoal.Task.VEIN,
                        cell, stand == hero.pos ? 0 : 1)) continue;
                if (veins[stand] == retainedVein && retainedVein >= 0) continue;
                veins[stand] = cell;
                hasGoal = true;
            }
        }

        Heap[] loot = new Heap[length];
        for (Heap heap : level.heaps.valueList()) {
            if (!floor[heap.pos] || !BlastAutoPlay.taskAvailable(BlastAutoGoal.Task.ORE,
                    heap.pos, heap.pos == hero.pos ? 0 : 1)) continue;
            DarkGold gold = goldIn(heap);
            if (gold == null) continue;
            if (BlastAutoInteract.canOpen(heap.type, 0, 0)
                    || (heap.type == Heap.Type.HEAP
                        && BlastAutoPickup.canCollectFromHeap(hero, gold, BlastAutoPickupPolicy::isInstantPickup))) {
                loot[heap.pos] = heap;
                hasGoal = true;
            }
        }
        if (!hasGoal) return false;

        int[] entryCost = new int[length];
        // A passage that needs the pickaxe costs more than any route with fewer excavations.
        int excavation = 2 * length;
        for (int cell = 0; cell < length; cell++) {
            if (!safe[cell] || !level.insideMap(cell)) continue;
            if (floor[cell]) entryCost[cell] = 1;
            // Only phase when a safe floor tile is available immediately.
            else if (besideFloor(cell, floor)) entryCost[cell] = 2;
            else if (excavatable(level.map[cell])) entryCost[cell] = excavation;
        }

        int[] costs = new int[length];
        int[] firstSteps = new int[length];
        Arrays.fill(costs, Integer.MAX_VALUE);
        costs[hero.pos] = 0;
        PriorityQueue<MineNode> queue = new PriorityQueue<>(
                Comparator.comparingInt((MineNode node) -> node.cost).thenComparingInt(node -> node.cell));
        queue.add(new MineNode(hero.pos, 0));
        boolean retaining = BlastAutoPlay.retainingTask(BlastAutoGoal.Task.VEIN)
                || BlastAutoPlay.retainingTask(BlastAutoGoal.Task.ORE);
        int destination = -1;
        while (!queue.isEmpty()) {
            MineNode node = queue.remove();
            int cell = node.cell;
            if (node.cost != costs[cell]) continue;
            if (loot[cell] != null || veins[cell] >= 0) {
                if (BlastAutoPlay.retainedTask(BlastAutoGoal.Task.ORE, cell)
                        || BlastAutoPlay.retainedTask(BlastAutoGoal.Task.VEIN, veins[cell])) {
                    destination = cell;
                    break;
                }
                if (destination < 0) destination = cell;
                if (!retaining) break;
            }
            for (int offset : PathFinder.NEIGHBOURS8) {
                int next = cell + offset;
                if (entryCost[next] == 0) continue;
                int cost = node.cost + entryCost[next];
                if (cost >= costs[next]) continue;
                costs[next] = cost;
                firstSteps[next] = cell == hero.pos ? next : firstSteps[cell];
                queue.add(new MineNode(next, cost));
            }
        }
        if (destination < 0) return false;
        Heap heap = loot[destination];
        int target = heap == null ? veins[destination] : destination;
        BlastAutoGoal objective = heap == null ? vein(level, target)
                : BlastAutoGoal.objective(BlastAutoGoal.Task.ORE, target, 0,
                        () -> level.heaps.get(target) == heap && goldIn(heap) != null);
        if (destination != hero.pos) {
            int step = firstSteps[destination];
            HeroAction action = entryCost[step] == excavation
                    ? new HeroAction.Mine(step) : new HeroAction.Move(step);
            if (!BlastAutoPlay.stepTask(hero, objective, action, costs[destination])) return false;
        } else if (heap == null) {
            if (!BlastAutoPlay.stepTask(hero, objective, new HeroAction.Mine(target), 0)) return false;
        } else if (heap.type == Heap.Type.HEAP) {
            BlastAutoPickup.preparePickup(hero, heap, goldIn(heap));
        } else {
            BlastAutoPlay.actOnTask(hero, objective);
            BlastAutoPlay.openingTaskChest(heap);
            hero.curAction = new HeroAction.OpenChest(target);
        }
        BlastLog.debug("auto-mine gold=" + target + " step=" + hero.curAction.dst
                + " action=" + hero.curAction.getClass().getSimpleName());
        return true;
    }

    private static boolean besideFloor(int cell, boolean[] floor) {
        for (int offset : PathFinder.NEIGHBOURS8) {
            if (floor[cell + offset]) return true;
        }
        return false;
    }

    private static final class MineNode {
        final int cell;
        final int cost;

        MineNode(int cell, int cost) {
            this.cell = cell;
            this.cost = cost;
        }
    }

    /** The crystal spire is damaged only by its native pickaxe interaction. */
    static boolean attackBoss(Hero hero, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (!active() || Blacksmith.Quest.Type() != Blacksmith.Quest.CRYSTAL
                || Blacksmith.Quest.bossBeaten() || hero.belongings.getItem(Pickaxe.class) == null
                || (!(BlastSettings.autoClear() && fullReward(hero)) && !goldCollected())) return false;
        for (Mob mob : level.mobs) {
            if (mob instanceof CrystalGuardian && mob.isAlive()) return false;
        }
        for (Mob mob : level.mobs) {
            if (!(mob instanceof CrystalSpire) || !mob.isAlive()
                    || !(hero.fieldOfView[mob.pos] || level.visited[mob.pos]
                        || level.mapped[mob.pos])) continue;
            int stand = -1;
            int steps = Integer.MAX_VALUE;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int cell = mob.pos + offset;
                if (!level.insideMap(cell) || !safe[cell]
                        || distances[cell] >= steps) continue;
                stand = cell;
                steps = distances[cell];
            }
            if (stand < 0 || (hero.rooted && hero.pos != stand)) return false;
            BlastAutoGoal objective = BlastAutoGoal.objective(BlastAutoGoal.Task.GUARDIAN, mob.pos, 1,
                    () -> mob.isAlive() && level.mobs.contains(mob) && !Blacksmith.Quest.bossBeaten());
            if (hero.pos != stand) return BlastAutoPlay.moveTask(hero, objective, stand, safe, distances);
            BlastAutoPlay.actOnTask(hero, objective);
            hero.curAction = new HeroAction.Interact(mob);
            return true;
        }
        return false;
    }

    static Mob geomancerTarget(Hero hero) {
        if (!active() || Blacksmith.Quest.Type() != Blacksmith.Quest.GNOLL
                || !goldGoalMet(hero)) return null;
        for (Mob mob : Dungeon.level.mobs) {
            if (!(mob instanceof GnollGeomancer) || !mob.isAlive() || mob.invisible > 0
                    || hero.isCharmedBy(mob)) continue;
            GnollGeomancer geomancer = (GnollGeomancer) mob;
            if (geomancer.hasSapper()) {
                for (Mob sapper : Dungeon.level.mobs) {
                    if (sapper instanceof GnollSapper && ((GnollSapper) sapper).getPartner() == geomancer
                            && BlastAutoCombat.canFight(hero, sapper)) return sapper;
                }
                return null;
            }
            if (geomancer.heroShouldInteract()) {
                return hero.belongings.getItem(Pickaxe.class) != null
                        && !geomancer.isInvulnerable(Pickaxe.class) ? geomancer : null;
            }
            return BlastAutoCombat.canFight(hero, geomancer) ? geomancer : null;
        }
        return null;
    }

    /** Special pickaxe strike for the geomancer's rock armor. */
    static boolean attackArmoredGeomancer(Hero hero, GnollGeomancer geomancer,
                                          boolean[] safe, int[] distances) {
        if (Dungeon.level.adjacent(hero.pos, geomancer.pos) && hero.fieldOfView[geomancer.pos]) {
            hero.curAction = new HeroAction.Interact(geomancer);
            return true;
        }
        if (hero.rooted) return false;
        int stand = BlastAutoPlay.nearCell(hero.pos, geomancer.pos, safe, distances);
        if (stand < 0) return false;
        BlastAutoGoal objective = BlastAutoGoal.objective(BlastAutoGoal.Task.GUARDIAN, geomancer.pos, 1,
                () -> geomancer.isAlive() && geomancer.heroShouldInteract());
        return BlastAutoPlay.moveTask(hero, objective, stand, safe, distances);
    }

    static boolean fullReward(Hero hero) {
        DarkGold gold = hero.belongings.getItem(DarkGold.class);
        return gold != null && gold.quantity() >= GOLD_FOR_FULL_REWARD;
    }

    static boolean goldGoalMet(Hero hero) {
        return fullReward(hero) || goldCollected();
    }

    static boolean goldCollected() {
        if (!active()) return false;
        for (int cell = 0; cell < Dungeon.level.length(); cell++) {
            if (Dungeon.level.map[cell] == Terrain.WALL_DECO) return false;
        }
        for (Heap heap : Dungeon.level.heaps.valueList()) {
            if (goldIn(heap) != null) return false;
        }
        return true;
    }

    private static DarkGold goldIn(Heap heap) {
        for (Item item : heap.items) {
            if (item instanceof DarkGold) return (DarkGold) item;
        }
        return null;
    }
}
