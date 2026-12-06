package com.spd.blast;

import com.badlogic.gdx.Preferences;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.SkeletonKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.CrystalKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.Key;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.WornKey;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.watabou.noosa.Game;
import com.watabou.utils.GameSettings;
import com.watabou.utils.SparseArray;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

/** Key eligibility and container classification for auto-opening. */
public final class BlastAutoInteractTest {
    private static class TestSkeletonKey extends SkeletonKey {
        int opened = -1;

        @Override
        public boolean blastOpen(Hero hero, int cell) {
            if (!Dungeon.level.adjacent(hero.pos, cell) || !blastCanOpen(hero, cell)) return false;
            opened = cell;
            return true;
        }
    }

    private static void check(boolean expected, boolean actual, String label) {
        if (expected != actual) throw new AssertionError(label);
    }

    private static void doorEntry() {
        Game.version = "test";
        boolean[] autoClear = {false};
        GameSettings.set((Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(),
                new Class<?>[]{Preferences.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getBoolean") && "blast_test_auto_play".equals(args[0])) return true;
                    if (method.getName().equals("getBoolean") && "blast_test_auto_clear".equals(args[0])) return autoClear[0];
                    if (method.getName().startsWith("get") && args.length == 2) return args[1];
                    throw new AssertionError("Unexpected preference operation " + method.getName());
                }));
        Actor.clear();
        Notes.reset();
        BlastAutoInteract.clearDoorEntry();
        Dungeon.branch = 0;
        Dungeon.depth = 1;

        Level floor = Dungeon.level = new Level() {
            @Override protected boolean build() { return true; }
            @Override protected void createMobs() {}
            @Override protected void createItems() {}
        };
        floor.setSize(9, 9);
        floor.heaps = new SparseArray<>();
        floor.plants = new SparseArray<>();
        floor.traps = new SparseArray<>();
        floor.mobs = new HashSet<>();
        floor.blobs = new HashMap<>();
        Hero hero = Dungeon.hero = new Hero();
        hero.pos = 40;
        hero.fieldOfView = floor.heroFOV;
        int door = hero.pos + 1;
        hero.fieldOfView[door] = true;

        boolean[] safe = new boolean[floor.length()];
        safe[hero.pos] = true;
        int[] distances = new int[floor.length()];
        Arrays.fill(distances, Integer.MAX_VALUE);
        distances[hero.pos] = 0;
        Notes.add(new IronKey(Dungeon.depth));
        Notes.add(new CrystalKey(Dungeon.depth));
        Notes.add(new WornKey(Dungeon.depth));

        floor.map[door] = Terrain.LOCKED_DOOR;
        check(true, BlastAutoInteract.chooseAction(hero, safe, distances)
                        && hero.curAction instanceof HeroAction.Unlock && hero.curAction.dst == door,
                "adjacent keyed door uses the native unlock action");
        hero.onOperateComplete();
        check(true, floor.map[door] == Terrain.DOOR, "the native callback unlocks the door");
        safe[door] = true;
        check(true, BlastAutoInteract.enterUnlockedDoor(hero, safe)
                        && hero.curAction instanceof HeroAction.Move && hero.curAction.dst == door,
                "after unlocking, the next idle action enters the doorway");
        check(false, BlastAutoInteract.enterUnlockedDoor(hero, safe), "door entry is consumed once");

        floor.map[door] = Terrain.CRYSTAL_DOOR;
        check(true, BlastAutoInteract.chooseAction(hero, safe, distances), "select crystal door");
        check(false, BlastAutoInteract.enterUnlockedDoor(hero, safe), "failed unlock stays blocked");
        floor.map[door] = Terrain.EMPTY;
        BlastAutoInteract.planDoorEntry(hero, door);
        check(true, BlastAutoInteract.enterUnlockedDoor(hero, safe), "unlocked crystal door is traversable");

        safe[door] = false;
        BlastAutoInteract.planDoorEntry(hero, door);
        check(false, BlastAutoInteract.enterUnlockedDoor(hero, safe), "unsafe doorway stays blocked");

        safe[door] = true;
        Rat occupant = new Rat();
        occupant.pos = door;
        Actor.add(occupant);
        BlastAutoInteract.planDoorEntry(hero, door);
        check(false, BlastAutoInteract.enterUnlockedDoor(hero, safe), "occupied doorway stays blocked");
        Actor.remove(occupant);

        floor.map[door] = Terrain.LOCKED_EXIT;
        check(true, BlastAutoInteract.chooseAction(hero, safe, distances), "select keyed exit");
        hero.onOperateComplete();
        check(true, floor.map[door] == Terrain.UNLOCKED_EXIT, "native callback unlocks the exit");
        check(false, BlastAutoInteract.enterUnlockedDoor(hero, safe), "unlocked exits keep their own flow");

        TestSkeletonKey key = new TestSkeletonKey();
        hero.curAction = null;
        hero.belongings.artifact = key;
        floor.map[door] = Terrain.LOCKED_DOOR;
        check(false, BlastAutoInteract.chooseAction(hero, safe, distances),
                "the artifact needs a discovered lock");
        floor.visited[door] = true;
        Dungeon.branch = 1;
        check(false, BlastAutoInteract.chooseAction(hero, safe, distances),
                "the artifact cannot open an iron lock on a subfloor");
        Dungeon.branch = 0;
        floor.map[door] = Terrain.CRYSTAL_DOOR;
        check(false, key.blastCanOpen(hero, door), "three charges are insufficient for a crystal lock");
        floor.map[door] = Terrain.LOCKED_DOOR;
        check(true, BlastAutoInteract.chooseAction(hero, safe, distances) && key.opened == door
                        && hero.curAction == null,
                "the artifact opens a discovered iron lock without a journal key");
        floor.map[door] = Terrain.DOOR;
        check(true, BlastAutoInteract.enterUnlockedDoor(hero, safe),
                "auto-play enters the door after the artifact unlocks it");

        autoClear[0] = true;
        Notes.add(new IronKey(Dungeon.depth));
        floor.map[door] = Terrain.LOCKED_DOOR;
        hero.curAction = null;
        key.opened = -1;
        check(true, BlastAutoInteract.chooseAction(hero, safe, distances)
                        && hero.curAction instanceof HeroAction.Unlock && key.opened == -1,
                "auto-clear spends a journal key before using the artifact");
        floor.map[door] = Terrain.DOOR;
        autoClear[0] = false;

        Notes.reset();
        check(false, BlastAutoClear.pendingKeys(floor, Dungeon.depth), "no outstanding keys");
        Notes.add(new IronKey(Dungeon.depth + 1));
        check(false, BlastAutoClear.pendingKeys(floor, Dungeon.depth),
                "journal keys from other depths do not block descent");
        for (Key pending : new Key[]{new IronKey(Dungeon.depth), new GoldenKey(Dungeon.depth),
                new CrystalKey(Dungeon.depth), new WornKey(Dungeon.depth)}) {
            Notes.add(pending);
            check(true, BlastAutoClear.pendingKeys(floor, Dungeon.depth),
                    "every native journal key type blocks descent");
            Notes.remove(pending);
            check(false, BlastAutoClear.pendingKeys(floor, Dungeon.depth),
                    "consumed key no longer blocks descent");
        }
        Heap hiddenKeys = new Heap();
        hiddenKeys.pos = 10;
        hiddenKeys.type = Heap.Type.LOCKED_CHEST;
        hiddenKeys.items.add(new GoldenKey(Dungeon.depth));
        floor.heaps.put(hiddenKeys.pos, hiddenKeys);
        check(true, BlastAutoClear.pendingKeys(floor, Dungeon.depth),
                "even unseen keys inside a container block descent");
        hiddenKeys.type = Heap.Type.HEAP;
        check(true, BlastAutoClear.pendingKeys(floor, Dungeon.depth),
                "uncollected loose keys block descent");
        floor.heaps.remove(hiddenKeys.pos);
        check(false, BlastAutoClear.pendingKeys(floor, Dungeon.depth),
                "all local keys have been collected and used");
        Notes.reset();

        check(true, BlastAutoClear.keyTargetDepth(5) == -1, "no cross-floor key target");
        Notes.add(new IronKey(5));
        check(true, BlastAutoClear.keyTargetDepth(5) == -1, "local keys handled by local gate");
        Notes.add(new GoldenKey(2));
        Notes.add(new CrystalKey(8));
        check(true, BlastAutoClear.keyTargetDepth(5) == 2, "equal-distance targets favor ascending");
        Notes.add(new WornKey(6));
        check(true, BlastAutoClear.keyTargetDepth(5) == 6, "prefer nearest pending floor");
        Notes.remove(new WornKey(6));
        check(true, BlastAutoClear.keyTargetDepth(4) == 5, "can return downward to a closer pending floor");
        Notes.remove(new GoldenKey(2));
        Notes.remove(new IronKey(5));
        check(true, BlastAutoClear.keyTargetDepth(5) == 8, "continue toward deeper pending floor");
        Notes.remove(new CrystalKey(8));
        check(true, BlastAutoClear.keyTargetDepth(5) == -1, "resume normal progression after keys are spent");
        Notes.reset();

        int north = hero.pos - floor.width();
        for (int cell = north - 1; cell <= north + 1; cell++) {
            Level.set(cell, Terrain.EMPTY, floor);
            safe[cell] = true;
        }
        floor.visited[north] = true;
        check(true, BlastAutoArtifacts.canRaiseKeyWall(floor, hero.pos, 1, safe, door),
                "no lock is needed to raise a wall on open floor");
        check(false, BlastAutoArtifacts.canRaiseKeyWall(floor, hero.pos, 1, safe, north + 1),
                "a wall must leave the chosen walking step open");
        Heap loot = new Heap();
        floor.heaps.put(north + 1, loot);
        check(false, BlastAutoArtifacts.canRaiseKeyWall(floor, hero.pos, 1, safe, door),
                "the edge of a wall must avoid floor loot");
        floor.heaps.remove(north + 1);
        occupant.pos = north - 1;
        Actor.add(occupant);
        check(false, BlastAutoArtifacts.canRaiseKeyWall(floor, hero.pos, 1, safe, door),
                "the edge of a wall must avoid characters");
        Actor.remove(occupant);
    }

    public static void main(String[] args) {
        check(true, BlastAutoInteract.canOpen(Heap.Type.CHEST, 0, 0), "ordinary chest");
        check(true, BlastAutoInteract.canOpen(Heap.Type.SKELETON, 0, 0), "skeleton");
        check(true, BlastAutoInteract.canOpen(Heap.Type.REMAINS, 0, 0), "remains");
        check(false, BlastAutoInteract.canOpen(Heap.Type.TOMB, 0, 0), "tomb excluded");
        check(false, BlastAutoInteract.canOpen(Heap.Type.FOR_SALE, 0, 0), "shop excluded");
        check(false, BlastAutoInteract.canOpen(Heap.Type.HEAP, 0, 0), "loose items excluded");
        check(false, BlastAutoInteract.canOpen(Heap.Type.LOCKED_CHEST, 0, 0), "no gold key");
        check(true, BlastAutoInteract.canOpen(Heap.Type.LOCKED_CHEST, 1, 0), "gold key");
        check(false, BlastAutoInteract.canOpen(Heap.Type.CRYSTAL_CHEST, 1, 0),
                "gold cannot open crystal chest");
        check(true, BlastAutoInteract.canOpen(Heap.Type.CRYSTAL_CHEST, 0, 1),
                "crystal key opens crystal chest");

        check(false, BlastAutoInteract.canUnlock(Terrain.LOCKED_DOOR, 0, 0, 0),
                "ordinary door without key");
        check(true, BlastAutoInteract.canUnlock(Terrain.LOCKED_DOOR, 1, 0, 0),
                "iron key opens locked door");
        check(false, BlastAutoInteract.canUnlock(Terrain.CRYSTAL_DOOR, 1, 0, 0),
                "iron key cannot open crystal door");
        check(true, BlastAutoInteract.canUnlock(Terrain.CRYSTAL_DOOR, 0, 1, 0),
                "crystal key opens crystal door");
        check(false, BlastAutoInteract.canUnlock(Terrain.LOCKED_EXIT, 1, 1, 0),
                "locked exit needs worn key");
        check(true, BlastAutoInteract.canUnlock(Terrain.LOCKED_EXIT, 0, 0, 1),
                "worn key opens locked exit");
        check(false, BlastAutoInteract.canUnlock(Terrain.HERO_LKD_DR, 1, 1, 1),
                "special door stays native");

        doorEntry();
        System.out.println("BlastAutoInteractTest passed");
    }
}
