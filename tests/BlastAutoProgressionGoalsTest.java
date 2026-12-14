package com.spd.blast;

import com.badlogic.gdx.Preferences;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.effects.TargetedCell;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.brews.AquaBrew;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ExplosiveTrap;
import com.watabou.noosa.Game;
import com.watabou.utils.GameSettings;
import com.watabou.utils.PathFinder;
import com.watabou.utils.SparseArray;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

public final class BlastAutoProgressionGoalsTest {
    private static final int WIDTH = 9;
    private static final int UP = 37;
    private static final int START = 38;
    private static final int DOOR = 41;
    private static final int DOWN = 43;

    private static final class Floor extends SewerLevel {
        Floor(int depth, boolean lockedDoor) {
            Dungeon.depth = depth;
            Dungeon.branch = 0;
            Dungeon.level = this;
            rooms = new ArrayList<>();
            setSize(WIDTH, WIDTH);
            heaps = new SparseArray<>();
            plants = new SparseArray<>();
            traps = new SparseArray<>();
            blobs = new HashMap<>();
            mobs = new HashSet<>();
            transitions = new ArrayList<>();
            Arrays.fill(map, Terrain.WALL);
            Arrays.fill(map, UP, DOWN + 1, Terrain.EMPTY);
            map[UP] = Terrain.ENTRANCE;
            map[DOWN] = Terrain.EXIT;
            if (lockedDoor) map[DOOR] = Terrain.LOCKED_DOOR;
            transitions.add(new LevelTransition(this, UP, LevelTransition.Type.REGULAR_ENTRANCE));
            transitions.add(new LevelTransition(this, DOWN, LevelTransition.Type.REGULAR_EXIT));
            buildFlagMaps();
            discoverable = new boolean[length()];
            Arrays.fill(discoverable, true);
            Arrays.fill(visited, true);
            Arrays.fill(heroFOV, true);
        }

        void drop(int cell, Item item, boolean seen) {
            Heap heap = new Heap();
            heap.pos = cell;
            heap.seen = seen;
            heap.items.add(item);
            heaps.put(cell, heap);
        }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static Hero reset() {
        Actor.clear();
        Notes.reset();
        Dungeon.generatedLevels.clear();
        Dungeon.generatedLevels.add(3);
        Dungeon.generatedLevels.add(4);
        Dungeon.generatedLevels.add(5);
        TargetedCell.cells.clear();
        return new Hero();
    }

    private static void place(Hero hero, Floor floor, int cell) {
        Dungeon.hero = hero;
        hero.pos = cell;
        hero.fieldOfView = floor.heroFOV;
    }

    private static HeroAction decide(Hero hero) {
        BlastAutoPlay.chooseAction(hero);
        return hero.curAction;
    }

    private static void warning(int cell) {
        TargetedCell hazard = new TargetedCell();
        hazard.pos = cell;
        hazard.time = Actor.now() + 100;
        TargetedCell.cells.put(cell, hazard);
    }

    private static void keysAndRevisit() {
        Hero hero = reset();
        Floor floor = new Floor(4, true);
        place(hero, floor, START);
        IronKey key = new IronKey(4);
        floor.drop(START, key, false);
        check(BlastAutoKeys.pending(floor), "an undiscovered floor key blocks automatic descent");
        boolean[] safe = floor.passable.clone();
        PathFinder.buildDistanceMap(hero.pos, safe);
        check(BlastAutoClear.chooseAction(hero, safe, PathFinder.distance, true) == BlastAutoClear.Action.NONE,
                "exhausted exploration cannot skip a floor key");
        check(decide(hero) instanceof HeroAction.PickUp, "the available key is collected first");

        // The native key pickup places the key in Notes and removes its floor heap.
        Notes.add(key);
        floor.heaps.remove(START);
        check(BlastAutoKeys.pending(floor), "a held key also keeps the hero on the floor");
        HeroAction step = decide(hero);
        check(step instanceof HeroAction.Move && step.dst == START + 1,
                "holding the key creates an approach to its lock");
        hero.pos = step.dst;
        floor.drop(UP, new Gold(), true);
        warning(DOOR - 1);
        step = decide(hero);
        check(step instanceof HeroAction.Move && step.dst == START,
                "a blocked lock yields to reachable work on the same floor");
        check(BlastAutoKeys.pending(floor), "the blocked lock does not satisfy the key obligation");
        hero.pos = step.dst;
        TargetedCell.cells.clear();
        step = decide(hero);
        check(step instanceof HeroAction.Move && step.dst == START + 1, "reopening the route resumes the lock");
        hero.pos = DOOR - 1;
        step = decide(hero);
        check(step instanceof HeroAction.Unlock && step.dst == DOOR, "dispatch the native unlock action");
        hero.onOperateComplete();
        check(floor.map[DOOR] == Terrain.DOOR && !BlastAutoKeys.pending(floor),
                "native opening consumes the key and releases descent");

        Notes.add(new IronKey(4));
        check(!BlastAutoKeys.pending(floor), "a key with no remaining lock does not block descent");
        check(Notes.keyCount(new IronKey(4)) == 1, "orphan key remains in the journal");
        Notes.add(new IronKey(3));
        Floor revisiting = new Floor(5, false);
        place(hero, revisiting, START);
        check(BlastAutoKeys.returnDepth() == 3, "orphan on floor four does not cause repeated revisits");
        step = decide(hero);
        check(step instanceof HeroAction.Move && step.dst == UP,
                "the new floor chooses its own up stair for the outstanding key");
        hero.pos = UP;
        step = decide(hero);
        check(step instanceof HeroAction.LvlTransition && step.dst == UP,
                "backtracking uses a native transition to the previously visited floor");
        Floor intermediate = new Floor(4, false);
        place(hero, intermediate, START);
        check(decide(hero).dst == UP, "the next visited floor reselects its doorway toward the key");
        Floor old = new Floor(3, true);
        place(hero, old, DOOR - 1);
        step = decide(hero);
        check(step instanceof HeroAction.Unlock && step.dst == DOOR,
                "backtracking ends at the recorded floor and uses that key");
    }

    private static void optionalLoot() {
        Hero hero = reset();
        Floor floor = new Floor(4, false);
        place(hero, floor, START);
        Item loot = new Gold();
        int lootCell = DOOR - WIDTH;
        Level.set(lootCell, Terrain.EMPTY, floor);
        floor.drop(lootCell, loot, true);
        HeroAction step = decide(hero);
        check(step instanceof HeroAction.Move && step.dst == START + 1, "first target is the optional loot");
        hero.pos = step.dst;
        warning(lootCell);
        for (int attempt = 0; attempt < 3; attempt++) {
            step = decide(hero);
            if (step instanceof HeroAction.Move) hero.pos = step.dst;
        }
        check(BlastAutoPlay.goalDeferred(loot), "optional unreachable item is deferred");
        check(step instanceof HeroAction.Move && step.dst > START, "after deferral pursue the exit");
        hero.pos = DOWN;
        step = decide(hero);
        check(step instanceof HeroAction.LvlTransition && step.dst == DOWN,
                "an optional deferred item never prevents native descent");
    }

    private static void returnBeforeTrapClearance() {
        Hero hero = reset();
        Floor floor = new Floor(2, false);
        place(hero, floor, START);
        hero.belongings.backpack.items.add(new Amulet());
        hero.belongings.backpack.items.add(new AquaBrew());
        Level.set(DOOR, Terrain.TRAP, floor);
        floor.traps.put(DOOR, new ExplosiveTrap().set(DOOR).reveal());

        check(BlastAutoClear.returning(hero), "the amulet enables return travel");
        HeroAction step = decide(hero);
        check(step instanceof HeroAction.Move && step.dst == UP,
                "reachable up stair takes precedence over off-route explosive trap clearance");
        hero.pos = step.dst;
        step = decide(hero);
        check(step instanceof HeroAction.LvlTransition && step.dst == UP,
                "remaining traps do not prevent the native upward transition");
    }

    private static void descentBeforeTrapClearance() {
        Hero hero = reset();
        Floor floor = new Floor(2, false);
        place(hero, floor, DOOR);
        hero.belongings.backpack.items.add(new AquaBrew());
        int sideTrap = UP - 2 * WIDTH;
        Level.set(UP - WIDTH, Terrain.EMPTY, floor);
        Level.set(sideTrap, Terrain.TRAP, floor);
        floor.traps.put(sideTrap, new ExplosiveTrap().set(sideTrap).reveal());

        HeroAction step = decide(hero);
        check(step instanceof HeroAction.Move && step.dst == DOOR + 1,
                "a completed floor chooses the down stair before an off-route Aqua approach");
        hero.pos = step.dst;
        step = decide(hero);
        check(step instanceof HeroAction.Move && step.dst == DOWN,
                "the stair approach continues despite the unrelated trap");
        hero.pos = DOWN;
        step = decide(hero);
        check(step instanceof HeroAction.LvlTransition && step.dst == DOWN,
                "native descent does not require clearing the unrelated trap");
    }

    private static void incompleteDescentStillBlocked() {
        Hero hero = reset();
        Floor floor = new Floor(2, false);
        place(hero, floor, START);
        floor.visited[DOOR] = false;
        hero.fieldOfView[DOOR] = false;
        boolean[] safe = floor.passable.clone();
        PathFinder.buildDistanceMap(hero.pos, safe);
        check(BlastAutoClear.chooseAction(hero, safe, PathFinder.distance) == BlastAutoClear.Action.NONE,
                "unexplored ordinary floor still blocks early descent");

        floor.visited[DOOR] = true;
        safe[DOOR] = false;
        PathFinder.buildDistanceMap(hero.pos, safe);
        check(BlastAutoClear.chooseAction(hero, safe, PathFinder.distance) == BlastAutoClear.Action.NONE,
                "a physically blocked stair remains unavailable for obstacle recovery");
    }

    public static void main(String[] args) {
        Game.version = "test";
        GameSettings.set((Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(),
                new Class<?>[]{Preferences.class}, (proxy, method, parameters) -> {
                    if ("getBoolean".equals(method.getName())
                            && ("blast_test_auto_clear".equals(parameters[0])
                                || "blast_test_auto_play".equals(parameters[0]))) return true;
                    return parameters[1];
                }));
        keysAndRevisit();
        optionalLoot();
        returnBeforeTrapClearance();
        descentBeforeTrapClearance();
        incompleteDescentStillBlocked();
        System.out.println("BlastAutoProgressionGoalsTest passed");
    }
}
