package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalGuardian;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalSpire;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM300;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollGeomancer;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollSapper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Pylon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.YogDzewa;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.YogFist;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DarkGold;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Pickaxe;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.CavesBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.HallsBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.MiningLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.PathFinder;
import com.watabou.utils.SparseArray;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

public final class BlastAutoBossTargetsTest {
    private static final int WIDTH = 15;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Hero heroOn(Level floor, int depth, int branch, int start) {
        Actor.clear();
        Notes.reset();
        Dungeon.depth = depth;
        Dungeon.branch = branch;
        Dungeon.level = floor;
        floor.setSize(WIDTH, 11);
        floor.mobs = new HashSet<>();
        floor.heaps = new SparseArray<>();
        floor.plants = new SparseArray<>();
        floor.traps = new SparseArray<>();
        floor.blobs = new HashMap<>();
        Arrays.fill(floor.map, Terrain.WALL);
        floor.locked = true;

        Hero hero = Dungeon.hero = new Hero();
        hero.pos = start;
        hero.fieldOfView = floor.heroFOV;
        Actor.add(hero);
        return hero;
    }

    private static <T extends Mob> T add(Level floor, T mob, int pos) {
        mob.pos = pos;
        mob.state = mob.HUNTING;
        floor.mobs.add(mob);
        Actor.add(mob);
        return mob;
    }

    private static boolean attacks(Hero hero, Mob mob) {
        return hero.curAction instanceof HeroAction.Attack && ((HeroAction.Attack) hero.curAction).target == mob;
    }

    private static void escapeElectrifiedWater() {
        CavesBossLevel floor = new CavesBossLevel();
        int start = 4 + 5 * WIDTH;
        int water = start + 1;
        int dry = start + 2;
        Hero hero = heroOn(floor, 15, 0, start);
        floor.map[start] = Terrain.WATER;
        floor.map[water] = Terrain.WATER;
        floor.map[dry] = Terrain.EMPTY;
        floor.buildFlagMaps();
        Arrays.fill(hero.fieldOfView, true);
        Arrays.fill(floor.visited, true);

        CavesBossLevel.PylonEnergy energy = new CavesBossLevel.PylonEnergy();
        energy.cur = new int[floor.length()];
        energy.cur[start] = 1;
        energy.volume = 1;
        floor.blobs.put(CavesBossLevel.PylonEnergy.class, energy);

        check(!BlastMovement.blocksPylonStep(start, water, null), "Allow a step within live water to escape");
        PathFinder.Path route = BlastMovement.findPath(dry, floor.passable, hero.fieldOfView);
        check(route != null && route.size() == 2 && route.getFirst() == water,
                "A manual tap on dry ground finds a path through the surrounding live water");
        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == water,
                "Auto-play takes the first step through live water to dry ground");
        hero.pos = water;
        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == dry,
                "Auto-play steps onto dry ground as soon as it is adjacent");

        hero.pos = dry;
        check(BlastMovement.blocksPylonStep(dry, water, null)
                        && BlastMovement.findPath(start, floor.passable, hero.fieldOfView) == null,
                "Ordinary routes from dry ground still avoid live water");
        hero.curAction = new HeroAction.Move(water);
        BlastAutoPlay.beginManualAction(hero);
        check(!BlastMovement.blocksPylonStep(dry, water, hero.curAction),
                "A player can deliberately step into adjacent live water");
    }

    private static void crossWaterToPylon() {
        CavesBossLevel floor = new CavesBossLevel() {
            @Override public boolean invalidHeroPos(int cell) { return !passable[cell]; }
        };
        int start = 4 + 5 * WIDTH;
        int first = start + 1;
        int second = start + 2;
        int dry = start + 3;
        int target = start + 5;
        Hero hero = heroOn(floor, 15, 0, start);
        Arrays.fill(floor.map, start - 1, target + 1, Terrain.EMPTY);
        floor.map[first] = floor.map[second] = Terrain.WATER;
        floor.buildFlagMaps();
        Arrays.fill(hero.fieldOfView, true);

        DM300 boss = add(floor, new DM300(), start - 1);
        boss.supercharged = true;
        add(floor, new Pylon(), target).alignment = Char.Alignment.ENEMY;
        CavesBossLevel.PylonEnergy energy = new CavesBossLevel.PylonEnergy();
        energy.cur = new int[floor.length()];
        energy.cur[first] = energy.cur[second] = 1;
        energy.volume = 2;
        floor.blobs.put(CavesBossLevel.PylonEnergy.class, energy);

        for (int cell : new int[]{first, second, dry}) {
            check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Move
                            && hero.curAction.dst == cell
                            && !BlastMovement.blocksPylonStep(hero.pos, cell, hero.curAction),
                    "A blocked safe route permits the crossing and avoids retreating on the second step");
            hero.pos = cell;
        }
    }

    private static void yogResumesAfterFist() {
        int yogCell = 10 + 5 * WIDTH;
        HallsBossLevel floor = new HallsBossLevel() {
            @Override public int exit() { return yogCell - 3 * WIDTH; }
        };
        Hero hero = heroOn(floor, 25, 0, 4 + 5 * WIDTH);
        for (int cell = hero.pos - 1; cell <= yogCell; cell++) floor.map[cell] = Terrain.EMPTY;
        floor.map[hero.pos - WIDTH] = Terrain.EMPTY;
        floor.buildFlagMaps();
        Arrays.fill(hero.fieldOfView, true);

        YogDzewa yog = new YogDzewa();
        Bundle state = new Bundle();
        yog.storeInBundle(state);
        state.put("phase", 2);
        yog.restoreFromBundle(state);
        add(floor, yog, yogCell);
        Rat minion = add(floor, new Rat(), hero.pos - WIDTH);
        YogFist fist = add(floor, new YogFist.BurningFist(), hero.pos - 1);
        check(yog.isInvulnerable(Hero.class) && !fist.isInvulnerable(Hero.class),
                "A living fist protects Yog");
        check(!BlastAutoPlay.chooseAction(hero) && attacks(hero, fist),
                "Attack a vulnerable fist while Yog is protected");

        floor.mobs.remove(fist);
        Actor.remove(fist);
        check(!yog.isInvulnerable(Hero.class) && !BlastAutoPlay.chooseAction(hero)
                        && hero.curAction instanceof HeroAction.Move && hero.curAction.dst == hero.pos + 1,
                "Advance toward the vulnerable Yog instead of fighting the adjacent minion");

        minion.pos = hero.pos + 1;
        check(!BlastAutoPlay.chooseAction(hero) && attacks(hero, minion),
                "Clear a minion when it physically blocks the only route to Yog");

        hero.pos = yog.pos - 1;
        minion.pos = hero.pos - 1;
        check(!BlastAutoPlay.chooseAction(hero) && attacks(hero, yog),
                "Attack Yog even when the minion is still adjacent");
    }

    private static void geomancerRetreat() {
        MiningLevel floor = new MiningLevel() {
            { rooms = new ArrayList<>(); }
        };
        Hero hero = heroOn(floor, 13, 1, 4 + 5 * WIDTH);
        startMiningQuest(Blacksmith.Quest.GNOLL);
        hero.belongings.backpack.items.add(new Pickaxe());
        hero.belongings.backpack.items.add(new DarkGold().quantity(40));
        for (int cell = hero.pos - 1; cell <= hero.pos + 5; cell++) floor.map[cell] = Terrain.EMPTY;
        int boulder = hero.pos + 1;
        floor.map[boulder] = Terrain.MINE_BOULDER;
        floor.buildFlagMaps();
        hero.fieldOfView[hero.pos] = hero.fieldOfView[hero.pos - 1] = true;

        add(floor, new Rat(), hero.pos - 1);
        GnollGeomancer geomancer = add(floor, new GnollGeomancer(), hero.pos + 5);
        GnollGeomancer.RockArmor armor = new GnollGeomancer.RockArmor();
        check(armor.attachTo(geomancer), "Attach the native rock armor");
        armor.setShield(25);
        GnollSapper sapper = add(floor, new GnollSapper(), geomancer.pos - 1);
        sapper.linkPartner(geomancer);
        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == boulder,
                "Pursue the retreating boss's sapper through the known mining rules outside vision");
        hero.pos = sapper.pos - 1;
        hero.fieldOfView[sapper.pos] = hero.fieldOfView[geomancer.pos] = true;
        check(!BlastAutoPlay.chooseAction(hero) && attacks(hero, sapper),
                "Defeat the sapper before trying to break the armor");

        sapper.losePartner();
        floor.mobs.remove(sapper);
        Actor.remove(sapper);
        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == geomancer.pos - 1,
                "Close the distance once the sapper no longer protects the geomancer");
        hero.pos = geomancer.pos - 1;
        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Interact
                        && ((HeroAction.Interact) hero.curAction).ch == geomancer,
                "Use the native pickaxe interaction at melee range");
        armor.detach();
        check(!BlastAutoPlay.chooseAction(hero) && attacks(hero, geomancer),
                "Use ordinary attacks once rock armor is gone");
    }

    private static void startMiningQuest(int type) {
        Bundle quest = new Bundle();
        Bundle saved = new Bundle();
        quest.put("spawned", true);
        quest.put("given", true);
        quest.put("started", true);
        quest.put("type", type);
        saved.put("blacksmith", quest);
        Blacksmith.Quest.restoreFromBundle(saved);
    }

    private static void recoverDarkGold() {
        MiningLevel floor = new MiningLevel() {
            { rooms = new ArrayList<>(); }
        };
        Hero hero = heroOn(floor, 12, 1, 3 + 5 * WIDTH);
        startMiningQuest(Blacksmith.Quest.GNOLL);
        hero.belongings.backpack.items.add(new Pickaxe());
        DarkGold carried = (DarkGold) new DarkGold().quantity(39);
        hero.belongings.backpack.items.add(carried);
        int start = hero.pos;
        int landing = start + 4;
        int vein = landing + 1;
        floor.map[start] = floor.map[landing] = Terrain.EMPTY;
        floor.map[vein] = Terrain.WALL_DECO;
        floor.buildFlagMaps();
        floor.visited[start] = true;
        boolean[] route = new boolean[floor.length()];
        Arrays.fill(route, start, landing + 1, true);

        check(BlastAutoBlacksmith.canSeekGold(hero) && !BlastAutoBlacksmith.goldGoalMet(hero),
                "A hidden vein keeps the goal open at 39 gold");
        check(BlastAutoBlacksmith.seekGold(hero, route) && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == start + 1,
                "Phase into rock while still beside a safe floor tile");
        hero.pos = start + 1;
        check(BlastAutoBlacksmith.seekGold(hero, route) && hero.curAction instanceof HeroAction.Mine
                        && hero.curAction.dst == start + 2,
                "Excavate the middle rock rather than phasing beyond a safe exit");
        floor.map[start + 2] = Terrain.EMPTY_DECO;
        floor.buildFlagMaps();
        check(BlastAutoBlacksmith.seekGold(hero, route) && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == start + 2,
                "Traverse the excavated passage");

        route[start + 3] = false;
        check(!BlastAutoBlacksmith.seekGold(hero, route),
                "A blocked safety cell cannot be used to reach the last vein");
        hero.pos = landing;
        route[start + 3] = true;
        check(BlastAutoBlacksmith.seekGold(hero, route) && hero.curAction instanceof HeroAction.Mine
                        && hero.curAction.dst == vein,
                "Use the native mining action on the last ore needed");
        carried.quantity(40);
        check(!BlastAutoBlacksmith.canSeekGold(hero) && BlastAutoBlacksmith.goldGoalMet(hero),
                "Stop seeking ore at the reward cap, even when veins remain");

        carried.quantity(39);
        floor.map[vein] = Terrain.EMPTY_DECO;
        floor.buildFlagMaps();
        Heap chest = new Heap();
        chest.pos = landing;
        chest.type = Heap.Type.CHEST;
        chest.items.add(new DarkGold());
        floor.heaps.put(landing, chest);
        Blacksmith.Quest.beatBoss();
        check(!BlastAutoQuests.miningFinished(hero)
                        && BlastAutoBlacksmith.seekGold(hero, route)
                        && hero.curAction instanceof HeroAction.OpenChest,
                "Remaining gold in an unopened chest prevents early exit");
        floor.heaps.remove(landing);
        check(BlastAutoQuests.miningFinished(hero), "Exhausted gold permits the actual reward after the boss");
    }

    private static void clearSleepingGuardian() {
        MiningLevel floor = new MiningLevel() {
            { rooms = new ArrayList<>(); }
        };
        Hero hero = heroOn(floor, 14, 1, 4 + 5 * WIDTH);
        startMiningQuest(Blacksmith.Quest.CRYSTAL);
        hero.belongings.backpack.items.add(new Pickaxe());
        int gate = hero.pos + 1;
        for (int cell = hero.pos - 1; cell <= hero.pos + 4; cell++) {
            floor.map[cell] = Terrain.EMPTY;
            floor.visited[cell] = true;
        }
        floor.map[gate] = Terrain.MINE_CRYSTAL;
        floor.buildFlagMaps();
        CrystalGuardian guardian = add(floor, new CrystalGuardian(), hero.pos + 3);
        guardian.state = guardian.SLEEPING;
        CrystalSpire spire = add(floor, new CrystalSpire(), hero.pos + 4);

        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == gate,
                "Approach the hidden sleeping guardian through a known mining crystal");

        hero.pos = guardian.pos - 1;
        hero.fieldOfView[guardian.pos] = true;
        check(!BlastAutoPlay.chooseAction(hero) && attacks(hero, guardian),
                "Attack the guardian while it is still asleep");
        guardian.state = guardian.HUNTING;
        check(!BlastAutoPlay.chooseAction(hero) && attacks(hero, guardian),
                "Keep attacking the guardian after it wakes");

        floor.mobs.remove(guardian);
        Actor.remove(guardian);
        hero.pos = spire.pos - 1;
        hero.fieldOfView[spire.pos] = true;
        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Interact
                        && ((HeroAction.Interact) hero.curAction).ch == spire,
                "Use the pickaxe interaction on the spire after the last guardian is cleared");
    }

    public static void main(String[] args) {
        new Game(GameScene.class, null);
        BlastSettings.setTestAutoPlay(true);
        try {
            escapeElectrifiedWater();
            crossWaterToPylon();
            yogResumesAfterFist();
            geomancerRetreat();
            clearSleepingGuardian();
            BlastSettings.setAutoClear(true);
            recoverDarkGold();
        } finally {
            BlastSettings.setAutoClear(false);
            BlastSettings.setTestAutoPlay(false);
            Blacksmith.Quest.reset();
        }
        System.out.println("BlastAutoBossTargetsTest passed");
    }
}
