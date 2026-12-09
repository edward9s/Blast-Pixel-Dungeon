package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Stylus;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.ClothArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.PlateArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.food.MeatPie;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Pasty;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfAccuracy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEvasion;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.WornShortsword;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.ForceCube;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.HeavyBoomerang;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.ThrowingStone;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart;
import com.shatteredpixel.shatteredpixeldungeon.levels.CavesLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.connection.RingTunnelRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.AlarmTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.DistortionTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GatewayTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GnollRockfallTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.RockfallTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.SummoningTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GuardianTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.WeakeningTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.BlazingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.BurningTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ChillingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.CursingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ExplosiveTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.FlashingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.FrostTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.OozeTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.PitfallTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.PoisonDartTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ToxicTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ConfusionTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.CorrosionTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.DisarmingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.DisintegrationTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.FlockTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GeyserTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GrimTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GrippingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ShockingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.StormTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.TeleportationTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.TenguDartTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.WarpingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.WornDartTrap;
import com.watabou.utils.PathFinder;
import com.watabou.utils.SparseArray;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

/** Narrow-corridor topology, sacrifice eligibility, and conservative trap safety. */
public final class BlastAutoTrapClearerTest {
    private static void equal(int expected, int actual, String name) {
        if (expected != actual) throw new AssertionError(name + ": " + expected + " != " + actual);
    }

    private static void same(Object expected, Object actual, String name) {
        if (expected != actual) throw new AssertionError(name);
    }

    private static void verifyTrapCoverage() {
        Trap[] throwable = {
            new AlarmTrap(), new BlazingTrap(), new BurningTrap(), new ChillingTrap(),
            new ConfusionTrap(), new CorrosionTrap(), new CursingTrap(), new DisarmingTrap(),
            new DisintegrationTrap(), new DistortionTrap(), new ExplosiveTrap(), new FlockTrap(), new FrostTrap(),
            new GeyserTrap(), new GrimTrap(), new GuardianTrap(), new OozeTrap(),
            new PitfallTrap(), new PoisonDartTrap(), new RockfallTrap(), new ShockingTrap(),
            new StormTrap(), new SummoningTrap(), new TeleportationTrap(), new ToxicTrap(),
            new WarpingTrap(), new WeakeningTrap(), new WornDartTrap()
        };
        Trap[] nonactivating = {
            new FlashingTrap(), new GatewayTrap(),
            new GnollRockfallTrap(), new GrippingTrap(), new TenguDartTrap()
        };
        // All 33 concrete trap classes in SPD v4.0.2.
        equal(33, throwable.length + nonactivating.length, "native trap count");
        for (Trap trap : throwable) {
            String name = trap.getClass().getSimpleName();
            equal(1, BlastAutoTrapClearer.canTrigger(trap, Terrain.TRAP) ? 1 : 0, name);
            equal(0, BlastAutoTrapClearer.requiresAqua(trap) ? 1 : 0, name);
        }
        for (Trap trap : nonactivating) {
            String name = trap.getClass().getSimpleName();
            equal(0, BlastAutoTrapClearer.canTrigger(trap, Terrain.TRAP) ? 1 : 0, name);
            equal(1, BlastAutoTrapClearer.requiresAqua(trap) ? 1 : 0, name);
            equal(1, BlastAutoTrapClearer.canDouse(trap, Terrain.TRAP) ? 1 : 0, name);
            equal(1, BlastAutoTrapClearer.preferAqua(trap) ? 1 : 0, name);
        }
        equal(3, BlastAutoTrapClearer.minimumThrowDistance(new RockfallTrap()), "rockfall radius");
        equal(3, BlastAutoTrapClearer.minimumThrowDistance(new SummoningTrap()), "summoning radius");
        equal(3, BlastAutoTrapClearer.minimumThrowDistance(new DistortionTrap()), "distortion radius");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new AlarmTrap()), "alarm distance");
        equal(1, BlastAutoTrapClearer.withinRockfallRoom(9, 3, 2, 2, 9, 7) ? 1 : 0,
                "room boundary door is unsafe even far from trap");
        equal(0, BlastAutoTrapClearer.withinRockfallRoom(10, 3, 2, 2, 9, 7) ? 1 : 0,
                "outside room is safe from room rockfall");
    }

    // Compare the bounded scratch search with the previous full-map algorithm.
    private static int referenceGasEscapeStep(int trapCell, int origin, int width,
                               boolean[] safe, int minimumDistance) {
        if (width < 3 || safe == null || safe.length % width != 0
                || trapCell < 0 || trapCell >= safe.length
                || origin < 0 || origin >= safe.length || !safe[origin]
                || minimumDistance < 1) {
            throw new IllegalArgumentException("Invalid gas escape map");
        }
        int originDistance = gridDistance(origin, trapCell, width);
        int[] firstSteps = new int[safe.length];
        Arrays.fill(firstSteps, -1);
        int[] routeSteps = new int[safe.length];
        int[] queue = new int[safe.length];
        int head = 0;
        int tail = 1;
        queue[0] = origin;
        firstSteps[origin] = origin;
        while (head < tail) {
            int cell = queue[head++];
            int distance = gridDistance(cell, trapCell, width);
            // Breadth-first search gives the shortest escape; no full-floor scan.
            if (distance >= minimumDistance && distance > originDistance) {
                return firstSteps[cell];
            }
            if (routeSteps[cell] >= 8) continue;
            int x = cell % width;
            int y = cell / width;
            for (int dy = -1; dy <= 1; dy++) {
                int nextY = y + dy;
                if (nextY < 0 || nextY >= safe.length / width) continue;
                for (int dx = -1; dx <= 1; dx++) {
                    int nextX = x + dx;
                    if ((dx == 0 && dy == 0) || nextX < 0 || nextX >= width) continue;
                    int next = nextX + nextY * width;
                    if (!safe[next] || firstSteps[next] >= 0
                            || gridDistance(next, trapCell, width) < originDistance
                            || (dx != 0 && dy != 0 && !safe[cell + dx]
                                    && !safe[cell + dy * width])) continue;
                    firstSteps[next] = cell == origin ? next : firstSteps[cell];
                    routeSteps[next] = routeSteps[cell] + 1;
                    queue[tail++] = next;
                }
            }
        }
        return -1;
    }

    private static int gridDistance(int a, int b, int width) {
        return Math.max(Math.abs(a % width - b % width),
                Math.abs(a / width - b / width));
    }


    private static void verifyGasSearchEquivalence() {
        java.util.Random random = new java.util.Random(228);
        for (int trial = 0; trial < 1500; trial++) {
            int width = 3 + random.nextInt(38);
            int height = 3 + random.nextInt(38);
            boolean[] safe = new boolean[width * height];
            for (int cell = 0; cell < safe.length; cell++)
                safe[cell] = random.nextInt(5) != 0;
            int origin = random.nextInt(safe.length);
            int trap = random.nextInt(safe.length);
            safe[origin] = true;
            int minimum = 1 + random.nextInt(12);
            equal(referenceGasEscapeStep(trap, origin, width, safe, minimum),
                    BlastAutoTrapClearer.gasEscapeStep(trap, origin, width, safe, minimum),
                    "bounded gas search trial " + trial);
        }
    }

    private static void verifyRockfallDoorRay() {
        equal(1, BlastAutoTrapClearer.reachesThroughDoor(
                Arrays.asList(30, 31, 32, 33, 34), 33, 31, cell -> false) ? 1 : 0,
                "opening the selected door exposes the trap");
        equal(0, BlastAutoTrapClearer.reachesThroughDoor(
                Arrays.asList(30, 31, 32, 33), 33, 31, cell -> cell == 32) ? 1 : 0,
                "wall behind door still blocks the trap");
        equal(0, BlastAutoTrapClearer.reachesThroughDoor(
                Arrays.asList(30, 31, 32, 33), 33, 31, cell -> cell == 31) ? 1 : 0,
                "occupied door still blocks the ray");
        equal(0, BlastAutoTrapClearer.reachesThroughDoor(
                Arrays.asList(30, 32, 33), 33, 31, cell -> false) ? 1 : 0,
                "opening an unrelated door cannot help");
        equal(0, BlastAutoTrapClearer.reachesThroughDoor(
                Arrays.asList(30, 31, 32), 33, 31, cell -> false) ? 1 : 0,
                "ray ending before the trap does not qualify");
    }

    private static void verifyRockfallApproachWithGhost() {
        int width = 13;
        CavesLevel level = new CavesLevel() {{
            rooms = new ArrayList<>();
            RingTunnelRoom room = new RingTunnelRoom();
            room.set(4, 2, 8, 6);
            rooms.add(room);
        }};
        level.blobs = new HashMap<>();
        level.heaps = new SparseArray<>();
        level.plants = new SparseArray<>();
        level.traps = new SparseArray<>();
        level.setSize(width, 9);
        // The only clear throw is from the west. The east entrance is offset.
        Arrays.fill(level.map, 4 * width + 2, 4 * width + 8, Terrain.EMPTY);
        Arrays.fill(level.map, 5 * width + 2, 5 * width + 12, Terrain.EMPTY);
        level.map[5 * width + 8] = Terrain.OPEN_DOOR;
        int trapCell = 4 * width + 7;
        level.map[trapCell] = Terrain.TRAP;
        level.traps.put(trapCell, new RockfallTrap().set(trapCell).reveal());
        level.buildFlagMaps();
        Arrays.fill(level.visited, true);

        Dungeon.level = level;
        Hero hero = Dungeon.hero = new Hero();
        hero.pos = 5 * width + 10;
        hero.fieldOfView = level.heroFOV;
        hero.belongings.backpack.items.add(new Dart());
        Actor.clear();
        PathFinder.buildDistanceMap(hero.pos, level.passable);
        int[] distances = PathFinder.distance.clone();
        same(BlastAutoTrapClearer.Action.MOVE,
                BlastAutoTrapClearer.chooseAction(hero, level.passable, distances),
                "detour through the room is possible without a ghost");

        DriedRose.GhostHero ghost = new DriedRose.GhostHero();
        ghost.pos = hero.pos + 1;
        ghost.HP = 20;
        Actor.add(ghost);
        hero.curAction = null;
        same(BlastAutoTrapClearer.Action.NONE,
                BlastAutoTrapClearer.chooseAction(hero, level.passable, distances),
                "do not draw the ghost into rockfall just to reach a throwing stand");
        same(null, hero.curAction, "leave navigation free to pursue another objective");

        for (int y = 5; y <= 7; y++) {
            level.map[y * width + 2] = Terrain.EMPTY;
            level.map[y * width + 10] = Terrain.EMPTY;
        }
        Arrays.fill(level.map, 7 * width + 2, 7 * width + 11, Terrain.EMPTY);
        level.buildFlagMaps();
        PathFinder.buildDistanceMap(hero.pos, level.passable);
        same(BlastAutoTrapClearer.Action.MOVE,
                BlastAutoTrapClearer.chooseAction(hero, level.passable, PathFinder.distance.clone()),
                "allow an approach around the room with a ghost");
        equal(hero.pos + width, hero.curAction.dst, "start on the path around the room");
        Actor.clear();
        Dungeon.hero = null;
        Dungeon.level = null;
    }

    private static void verifyReusableToxicItems() {
        Stylus stylus = new Stylus();
        stylus.quantity(2);
        DriedRose rose = new DriedRose();
        TimekeepersHourglass hourglass = new TimekeepersHourglass();
        Waterskin skin = new Waterskin();
        same(stylus, BlastAutoTrapClearer.chooseToxicThrowItem(
                Arrays.asList(rose, skin, stylus, hourglass), item -> false),
                "ordinary stylus takes priority over artifacts");
        stylus.quantity(0);
        same(hourglass, BlastAutoTrapClearer.chooseToxicThrowItem(
                Arrays.asList(stylus, rose, skin, hourglass), item -> item == rose),
                "skip equipped artifact and prefer spare artifact");
        same(skin, BlastAutoTrapClearer.chooseToxicThrowItem(
                Arrays.asList(rose, skin), item -> item == rose),
                "waterskin fallback");
        same(null, BlastAutoTrapClearer.chooseToxicThrowItem(
                Arrays.asList(rose, new Food()), item -> item == rose),
                "no reusable unequipped candidate");
        ToxicTrap toxic = new ToxicTrap();
        equal(0, BlastAutoTrapClearer.recoverTrapItem(toxic, rose) ? 1 : 0,
                "armed trap does not qualify for recovery");
        toxic.active = false;
        equal(1, BlastAutoTrapClearer.recoverTrapItem(toxic, rose) ? 1 : 0,
                "recover the spare artifact from a disarmed toxic trap");
        equal(1, BlastAutoTrapClearer.recoverTrapItem(toxic, skin) ? 1 : 0,
                "recover the waterskin from a disarmed toxic trap");
        equal(0, BlastAutoTrapClearer.recoverTrapItem(null, rose) ? 1 : 0,
                "ordinary artifact loot policy is unchanged");
    }

    public static void main(String[] args) {
        verifyReusableToxicItems();
        Waterskin skin = new Waterskin();
        ChillingTrap cold = new ChillingTrap();
        equal(1, BlastAutoTrapClearer.lastResortTrap(cold) ? 1 : 0, "last resort can step on cold trap");
        equal(1, BlastAutoTrapClearer.lastResortTrap(new ExplosiveTrap()) ? 1 : 0,
                "last resort can trigger ordinary explosive trap");
        equal(0, BlastAutoTrapClearer.lastResortTrap(new GrimTrap()) ? 1 : 0,
                "do not deliberately trigger instant death");
        equal(0, BlastAutoTrapClearer.lastResortTrap(new PitfallTrap()) ? 1 : 0,
                "do not deliberately collapse the floor");
        same(com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Freezing.class,
                BlastAutoTrapClearer.purityEffect(cold), "Purity covers cold traps");
        same(com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Freezing.class,
                BlastAutoTrapClearer.purityEffect(new FrostTrap()), "Purity covers frost traps");
        same(com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Fire.class,
                BlastAutoTrapClearer.purityEffect(new BurningTrap()), "Purity covers fire traps");
        same(com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ToxicGas.class,
                BlastAutoTrapClearer.purityEffect(new ToxicTrap()), "Purity covers toxic traps");
        same(null, BlastAutoTrapClearer.purityEffect(new ExplosiveTrap()), "Purity never covers explosions");
        same(skin, BlastAutoTrapClearer.chooseColdThrowItem(cold, skin, item -> false),
                "cold trap can use a waterskin when food is reserved");
        same(null, BlastAutoTrapClearer.chooseColdThrowItem(cold, skin, item -> true),
                "reserved waterskin is not thrown");
        same(null, BlastAutoTrapClearer.chooseColdThrowItem(new ExplosiveTrap(), skin, item -> false),
                "waterskin must not be used for an explosive trap");
        equal(0, BlastAutoTrapClearer.recoverTrapItem(cold, skin) ? 1 : 0, "armed cold trap");
        cold.active = false;
        equal(1, BlastAutoTrapClearer.recoverTrapItem(cold, skin) ? 1 : 0, "recover cold trap waterskin");
        verifyRockfallDoorRay();
        verifyRockfallApproachWithGhost();
        verifyGasSearchEquivalence();
        verifyTrapCoverage();
        equal(-1, BlastAutoTrapClearer.minimumThrowDistance(new FlashingTrap()),
                "persistent flashing trap cannot be cleared");
        equal(-1, BlastAutoTrapClearer.minimumThrowDistance(new GrippingTrap()),
                "persistent gripping trap cannot be cleared");
        equal(1, BlastAutoTrapClearer.minimumThrowDistance(new CursingTrap()), "item curse");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new OozeTrap()), "adjacent ooze");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new ChillingTrap()),
                "one-cell freezing aura");
        equal(3, BlastAutoTrapClearer.minimumThrowDistance(new FrostTrap()),
                "two-cell freezing aura");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new ToxicTrap()), "escape-capable toxic gas");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new ConfusionTrap()), "confusion gas");
        equal(3, BlastAutoTrapClearer.minimumThrowDistance(new CorrosionTrap()), "corrosive gas");
        equal(1, BlastAutoTrapClearer.minimumThrowDistance(new DisarmingTrap()), "floor disarming");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new GeyserTrap()), "geyser knockback");
        equal(3, BlastAutoTrapClearer.minimumThrowDistance(new ShockingTrap()), "adjacent electricity");
        StormTrap storm = new StormTrap();
        equal(4, BlastAutoTrapClearer.minimumThrowDistance(storm), "storm stand-off");
        equal(1, BlastAutoTrapClearer.canTrigger(storm, Terrain.TRAP) ? 1 : 0, "storm trigger");
        equal(1, BlastAutoTrapClearer.canDouse(storm, Terrain.TRAP) ? 1 : 0, "storm douse");
        boolean[] water = new boolean[25];
        int[] charge = new int[25];
        charge[6] = 20;
        water[7] = water[8] = water[13] = water[19] = true;
        boolean[] electricDanger = BlastAutoEnvironment.electricityDanger(5, water, charge);
        equal(1, electricDanger[6] ? 1 : 0, "seeded dry tile");
        equal(1, electricDanger[13] ? 1 : 0, "connected water conducts before blob tick");
        equal(0, electricDanger[19] ? 1 : 0, "diagonal-only water does not conduct");
        equal(0, electricDanger[12] ? 1 : 0, "unseeded dry tile is safe");
        equal(3, BlastAutoTrapClearer.minimumThrowDistance(new FlockTrap()), "sheep chain");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new TeleportationTrap()), "teleport");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new WarpingTrap()), "warping teleport");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new BurningTrap()), "adjacent fire");
        equal(3, BlastAutoTrapClearer.minimumThrowDistance(new BlazingTrap()), "two-step fire");
        ExplosiveTrap explosive = new ExplosiveTrap();
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(explosive), "ordinary blast");
        Dungeon.hero = new Hero();
        BlastRadius.setTestBoost(Dungeon.hero, 3);
        equal(5, BlastAutoTrapClearer.minimumThrowDistance(explosive), "expanded blast");
        Dungeon.hero = null;
        equal(1, BlastAutoTrapClearer.preferAqua(explosive) ? 1 : 0, "aqua still takes priority");
        PitfallTrap pitfall = new PitfallTrap();
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(pitfall),
                "pitfall throws start outside the entire collapse area");
        equal(1, BlastAutoTrapClearer.canTrigger(pitfall, Terrain.TRAP) ? 1 : 0,
                "revealed pitfall can be triggered from a safe stand");
        equal(1, BlastAutoTrapClearer.canTrigger(pitfall, Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden pitfall uses the same safety radius");
        equal(1, BlastAutoTrapClearer.canDouse(pitfall, Terrain.TRAP) ? 1 : 0,
                "aqua can disarm pitfall without dropping nearby objects");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new WornDartTrap()),
                "aimed dart permits predicted hostile");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new PoisonDartTrap()),
                "aimed poison dart permits predicted hostile");
        equal(-1, BlastAutoTrapClearer.minimumThrowDistance(new TenguDartTrap()),
                "boss-specialized dart uses a different target eligibility rule");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new DisintegrationTrap()),
                "aimed disintegration permits predicted hostile");
        equal(2, BlastAutoTrapClearer.minimumThrowDistance(new GrimTrap()),
                "aimed grim permits predicted hostile");
        CursingTrap hidden = new CursingTrap();
        hidden.visible = false;
        equal(1, BlastAutoTrapClearer.canTrigger(hidden, Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden active trap is eligible");
        equal(1, BlastAutoTrapClearer.canTrigger(hidden, Terrain.TRAP) ? 1 : 0,
                "revealed active trap is eligible");
        equal(0, BlastAutoTrapClearer.canTrigger(hidden, Terrain.EMPTY) ? 1 : 0,
                "non-trap terrain cannot be triggered");
        hidden.active = false;
        equal(0, BlastAutoTrapClearer.canTrigger(hidden, Terrain.SECRET_TRAP) ? 1 : 0,
                "disarmed hidden trap");
        equal(1, BlastAutoTrapClearer.canTrigger(explosive, Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden explosive trap has the same equipment fallback");

        // Aqua Brew changes trap terrain to water without activating the trap.
        equal(1, BlastAutoTrapClearer.canDouse(new ExplosiveTrap(), Terrain.TRAP) ? 1 : 0,
                "aqua disarms explosion without detonating it");
        equal(1, BlastAutoTrapClearer.canDouse(new ExplosiveTrap(), Terrain.SECRET_TRAP) ? 1 : 0,
                "aqua disarms hidden unsupported traps");
        equal(1, BlastAutoTrapClearer.canDouse(new FlashingTrap(), Terrain.TRAP) ? 1 : 0,
                "aqua removes persistent traps that cannot be activated away");
        equal(1, BlastAutoTrapClearer.canDouse(new GrippingTrap(), Terrain.SECRET_TRAP) ? 1 : 0,
                "aqua removes hidden persistent traps");
        equal(1, BlastAutoTrapClearer.canDouse(new TenguDartTrap(), Terrain.TRAP) ? 1 : 0,
                "aqua removes specialized boss traps without firing them");
        equal(0, BlastAutoTrapClearer.canDouse(new ExplosiveTrap(), Terrain.EMPTY) ? 1 : 0,
                "aqua does not spend on a non-trap tile");
        ExplosiveTrap inactive = new ExplosiveTrap();
        inactive.active = false;
        equal(0, BlastAutoTrapClearer.canDouse(inactive, Terrain.TRAP) ? 1 : 0,
                "aqua does not spend on inactive traps");
        equal(1, BlastAutoTrapClearer.canTrigger(new WornDartTrap(), Terrain.TRAP) ? 1 : 0,
                "dart is conditionally supported");
        equal(1, BlastAutoTrapClearer.canTrigger(new PoisonDartTrap(), Terrain.TRAP) ? 1 : 0,
                "poison dart is conditionally supported");
        equal(1, BlastAutoTrapClearer.canTrigger(new DisintegrationTrap(), Terrain.TRAP) ? 1 : 0,
                "disintegration is conditionally supported");
        equal(1, BlastAutoTrapClearer.canTrigger(new GrimTrap(), Terrain.TRAP) ? 1 : 0,
                "grim is conditionally supported");
        equal(0, BlastAutoTrapClearer.canTrigger(new FlashingTrap(), Terrain.TRAP) ? 1 : 0,
                "flashing trap does not disarm");
        equal(0, BlastAutoTrapClearer.canTrigger(new GrippingTrap(), Terrain.TRAP) ? 1 : 0,
                "gripping trap does not disarm");
        equal(1, BlastAutoTrapClearer.canTrigger(new CorrosionTrap(), Terrain.TRAP) ? 1 : 0,
                "corrosion trap remotely cleared");
        equal(1, BlastAutoTrapClearer.canTrigger(new TeleportationTrap(), Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden teleportation trap remotely cleared");
        BurningTrap hiddenFire = new BurningTrap();
        hiddenFire.visible = false;
        equal(1, BlastAutoTrapClearer.canTrigger(hiddenFire, Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden burning trap eligible");
        equal(1, BlastAutoTrapClearer.canTrigger(hiddenFire, Terrain.TRAP) ? 1 : 0,
                "revealed burning trap eligible");
        BlazingTrap hiddenBlaze = new BlazingTrap();
        hiddenBlaze.visible = false;
        equal(1, BlastAutoTrapClearer.canTrigger(hiddenBlaze, Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden blazing trap eligible");
        hiddenBlaze.active = false;
        equal(0, BlastAutoTrapClearer.canTrigger(hiddenBlaze, Terrain.SECRET_TRAP) ? 1 : 0,
                "inactive blazing trap remains excluded");
        ToxicTrap hiddenGas = new ToxicTrap();
        hiddenGas.visible = false;
        equal(1, BlastAutoTrapClearer.canTrigger(hiddenGas, Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden gas trap eligible with a safe retreat");
        hiddenGas.active = false;
        equal(0, BlastAutoTrapClearer.canTrigger(hiddenGas, Terrain.SECRET_TRAP) ? 1 : 0,
                "inactive gas trap remains excluded");

        ChillingTrap hiddenChill = new ChillingTrap();
        hiddenChill.visible = false;
        equal(1, BlastAutoTrapClearer.canTrigger(hiddenChill, Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden chilling trap eligible");
        equal(1, BlastAutoTrapClearer.canTrigger(hiddenChill, Terrain.TRAP) ? 1 : 0,
                "revealed chilling trap eligible");
        hiddenChill.active = false;
        equal(0, BlastAutoTrapClearer.canTrigger(hiddenChill, Terrain.SECRET_TRAP) ? 1 : 0,
                "inactive chilling trap excluded");
        FrostTrap hiddenFrost = new FrostTrap();
        hiddenFrost.visible = false;
        equal(1, BlastAutoTrapClearer.canTrigger(hiddenFrost, Terrain.SECRET_TRAP) ? 1 : 0,
                "hidden frost trap eligible");
        equal(1, BlastAutoTrapClearer.canTrigger(hiddenFrost, Terrain.TRAP) ? 1 : 0,
                "revealed frost trap eligible");
        hiddenFrost.active = false;
        equal(0, BlastAutoTrapClearer.canTrigger(hiddenFrost, Terrain.SECRET_TRAP) ? 1 : 0,
                "inactive frost trap excluded");

        int width = 7;
        int trap = 3 + 3 * width;
        boolean[] solid = new boolean[width * width];
        boolean[] passable = new boolean[width * width];
        boolean[] pit = new boolean[width * width];
        boolean[] safe = new boolean[width * width];
        boolean[] visible = new boolean[width * width];
        boolean[] visited = new boolean[width * width];
        boolean[] mapped = new boolean[width * width];
        int[] distances = new int[width * width];
        Arrays.fill(solid, true);
        Arrays.fill(distances, Integer.MAX_VALUE);
        for (int y = 1; y < width - 1; y++) {
            int cell = 3 + y * width;
            solid[cell] = false;
            passable[cell] = true;
            safe[cell] = true;
            visible[cell] = true;
        }
        safe[trap] = false;
        distances[trap - width] = 1;
        equal(-width, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "blocking corridor");
        distances[trap + width] = 3;
        equal(0, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "alternate access");
        distances[trap + width] = Integer.MAX_VALUE;
        safe[trap + width] = false;
        equal(0, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "hazard on far side");
        safe[trap + width] = false;
        visible[trap + width] = false;
        equal(-width, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "unexplored exit allows trap clearance");
        passable[trap + width] = false;
        equal(0, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "exit wall cannot be cleared");
        passable[trap + width] = true;
        pit[trap + width] = true;
        equal(0, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "unexplored chasm is not an exit");
        pit[trap + width] = false;
        // A known dangerous exit remains excluded.
        mapped[trap + width] = true;
        equal(0, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "known hazardous exit");
        safe[trap + width] = true;
        visited[trap - width] = true;
        visible[trap - width] = false;
        equal(-width, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "remembered corridor sides");
        visible[trap + width] = true;
        solid[trap - 1] = false;
        equal(0, BlastAutoTrapClearer.reachableSide(trap, width, solid, passable, pit, safe,
                visited, mapped, visible, distances), "room instead of corridor");

        // A true elbow has two perpendicular open sides and two blocking walls.
        boolean[] elbowSolid = new boolean[width * width];
        boolean[] elbowPassable = new boolean[width * width];
        boolean[] elbowPit = new boolean[width * width];
        boolean[] elbowSafe = new boolean[width * width];
        boolean[] elbowVisited = new boolean[width * width];
        boolean[] elbowMapped = new boolean[width * width];
        boolean[] elbowVisible = new boolean[width * width];
        int[] elbowDistance = new int[width * width];
        Arrays.fill(elbowSolid, true);
        Arrays.fill(elbowDistance, Integer.MAX_VALUE);
        int approach = trap - width;
        int exit = trap + 1;
        elbowSolid[approach] = elbowSolid[trap] = elbowSolid[exit] = false;
        elbowPassable[approach] = elbowPassable[exit] = true;
        elbowSafe[approach] = elbowVisible[approach] = true;
        elbowDistance[approach] = 1;
        equal(-width, BlastAutoTrapClearer.reachableSide(trap, width, elbowSolid,
                elbowPassable, elbowPit, elbowSafe, elbowVisited, elbowMapped,
                elbowVisible, elbowDistance), "unknown exit after right-angle bend");
        elbowDistance[exit] = 3;
        equal(0, BlastAutoTrapClearer.reachableSide(trap, width, elbowSolid,
                elbowPassable, elbowPit, elbowSafe, elbowVisited, elbowMapped,
                elbowVisible, elbowDistance), "elbow with alternate route");
        elbowDistance[exit] = Integer.MAX_VALUE;
        elbowPassable[trap - 1] = true;
        elbowSolid[trap - 1] = false;
        equal(0, BlastAutoTrapClearer.reachableSide(trap, width, elbowSolid,
                elbowPassable, elbowPit, elbowSafe, elbowVisited, elbowMapped,
                elbowVisible, elbowDistance), "three-way junction is not a choke point");

        // A bend after the throwing cell must still allow a sideways first escape step.
        int gasWidth = 11;
        int gasTrap = 5 + 5 * gasWidth;
        int gasStand = 5 + 7 * gasWidth;
        boolean[] gasSafe = new boolean[gasWidth * gasWidth];
        gasSafe[gasStand] = true;
        gasSafe[6 + 7 * gasWidth] = true;
        gasSafe[7 + 7 * gasWidth] = true;
        gasSafe[8 + 7 * gasWidth] = true;
        equal(-1, BlastAutoTrapClearer.gasEscapeStep(gasTrap, gasStand,
                gasWidth, gasSafe, 4), "short dead-end cannot outrun gas");
        gasSafe[9 + 7 * gasWidth] = true;
        equal(6 + 7 * gasWidth, BlastAutoTrapClearer.gasEscapeStep(gasTrap, gasStand,
                gasWidth, gasSafe, 4), "retreat may begin sideways around an elbow");
        // From the adjacent throwing cell, the open corner permits a shorter diagonal retreat.
        int closeStand = 5 + 6 * gasWidth;
        gasSafe[closeStand] = true;
        equal(gasStand + 1, BlastAutoTrapClearer.gasEscapeStep(gasTrap, closeStand,
                gasWidth, gasSafe, 4), "close toxic throw has an immediate escape step");
        // No diagonal escape through two impassable orthogonal neighbors.
        boolean[] blockedCorner = new boolean[gasWidth * gasWidth];
        blockedCorner[gasStand] = true;
        blockedCorner[6 + 8 * gasWidth] = true;
        blockedCorner[7 + 9 * gasWidth] = true;
        equal(-1, BlastAutoTrapClearer.gasEscapeStep(gasTrap, gasStand,
                gasWidth, blockedCorner, 4), "blocked diagonal corner is not an exit");

        // Exclude tied protected characters, out-of-range shots, and closer heroes.
        BlastAutoTrapClearer.AimedTargets aim = new BlastAutoTrapClearer.AimedTargets();
        equal(0, aim.safeToFire(6.5f, Float.POSITIVE_INFINITY) ? 1 : 0,
                "no valid target");
        aim.consider(2f, true);
        equal(1, aim.safeToFire(6.5f, 3f) ? 1 : 0,
                "closest hostile selected");
        equal(0, aim.safeToFire(6.5f, 2f) ? 1 : 0,
                "hero at equal distance must not be shot");
        equal(0, aim.safeToFire(6.5f, 1.5f) ? 1 : 0,
                "hero closer than hostile must not be shot");
        aim.consider(2f, true);
        equal(1, aim.safeToFire(6.5f, 3f) ? 1 : 0,
                "multiple equally close hostiles are safe");
        aim.consider(2f, false);
        equal(0, aim.safeToFire(6.5f, 3f) ? 1 : 0,
                "tied protected character vetoes firing regardless of order");
        aim.consider(1f, true);
        equal(1, aim.safeToFire(6.5f, 3f) ? 1 : 0,
                "strictly closer hostile overrides previously tied characters");
        aim.consider(0.5f, false);
        equal(0, aim.safeToFire(6.5f, 3f) ? 1 : 0,
                "nearest protected character vetoes firing");

        BlastAutoTrapClearer.AimedTargets distant = new BlastAutoTrapClearer.AimedTargets();
        distant.consider(7f, true);
        equal(0, distant.safeToFire(6.5f, 10f) ? 1 : 0,
                "no ranged shot beyond native targeting distance");
        distant.consider(6.5f, true);
        equal(1, distant.safeToFire(6.5f, Float.POSITIVE_INFINITY) ? 1 : 0,
                "invisible hero outside line of fire cannot be hit");
        distant.consider(6.5f, false);
        equal(0, distant.safeToFire(6.5f, Float.POSITIVE_INFINITY) ? 1 : 0,
                "invisible or protected character at maximum range vetoes tie");

        ClothArmor armor = new ClothArmor();
        WornShortsword sword = new WornShortsword();
        Food small = new Food();
        Food large = new Food();
        small.quantity(2);
        large.quantity(7);
        Item[] inventory = {small, armor, large, sword};
        same(armor, BlastAutoTrapClearer.chooseThrowItem(Arrays.asList(inventory),
                item -> false), "spare armor selected before food");
        same(sword, BlastAutoTrapClearer.chooseThrowItem(Arrays.asList(inventory),
                item -> item == armor), "equipped armor excluded");
        same(large, BlastAutoTrapClearer.chooseThrowItem(Arrays.asList(inventory),
                item -> item == armor || item == sword), "largest food stack");
        same(null, BlastAutoTrapClearer.chooseThrowItem(Arrays.asList(inventory),
                item -> true), "no permitted inventory");

        // Reusable ordinary missiles should trigger traps before wasting spare gear.
        ThrowingStone stone = new ThrowingStone();
        Dart dart = new Dart();
        PlateArmor plate = new PlateArmor();
        ClothArmor upgradedArmor = new ClothArmor();
        upgradedArmor.level(1);
        same(armor, BlastAutoTrapClearer.chooseExplosiveThrowItem(
                Arrays.asList(dart, upgradedArmor, plate, armor), item -> false),
                "use the lowest-tier eligible gear before consumables");
        same(sword, BlastAutoTrapClearer.chooseExplosiveThrowItem(
                Arrays.asList(armor, sword, large), item -> item == armor),
                "reserve equipped or quickslotted equipment");
        same(null, BlastAutoTrapClearer.chooseExplosiveThrowItem(
                Arrays.asList(dart, upgradedArmor, large), item -> false),
                "no throwable when only consumables or upgrades are available");
        same(dart, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(armor, stone, large, dart), item -> false),
                "plain infinite-durability dart is preferred");
        same(stone, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(armor, stone, large, dart), item -> item == dart),
                "ordinary throwing stone preferred over sacrificing armor");
        same(armor, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(armor, stone, large, dart),
                item -> item == dart || item == stone), "equipped missiles are protected");

        RingOfAccuracy ring = new RingOfAccuracy();
        RingOfEvasion upgradedRing = new RingOfEvasion();
        upgradedRing.level(1);
        same(ring, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(large, ring), item -> false), "spare ring before food");
        same(armor, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(ring, armor), item -> false), "preserve existing gear preference");
        same(ring, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(upgradedRing, ring), item -> false), "prefer lower-level ring");
        same(null, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(ring), item -> item == ring), "reserved ring excluded");
        same(ring, BlastAutoTrapClearer.chooseExplosiveThrowItem(
                Arrays.asList(dart, ring, large), item -> false), "ring survives explosion");
        same(armor, BlastAutoTrapClearer.chooseExplosiveThrowItem(
                Arrays.asList(ring, armor), item -> false), "existing explosive gear preference");
        same(null, BlastAutoTrapClearer.chooseExplosiveThrowItem(
                Arrays.asList(ring, upgradedRing), item -> item == ring),
                "equipped or quickslotted ring and upgraded ring protected");
        if (BlastBombHeap.destroysLooseItem(ring)) {
            throw new AssertionError("ring must survive the native heap explosion");
        }

        ForceCube cube = new ForceCube();
        HeavyBoomerang boomerang = new HeavyBoomerang();
        same(armor, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(cube, boomerang, armor), item -> false),
                "special projectile effects must not be triggered");
        ThrowingStone upgraded = new ThrowingStone();
        upgraded.level(1);
        same(armor, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(upgraded, armor), item -> false),
                "upgraded missiles reserved for combat");

        Pasty pasty = new Pasty();
        MeatPie pie = new MeatPie();
        Food reservedRation = new Food();
        reservedRation.quantity(1);
        same(null, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(pasty, pie, reservedRation), item -> false),
                "preserve meat pie and matching ration for cooking");
        reservedRation.quantity(3);
        same(reservedRation, BlastAutoTrapClearer.chooseThrowItem(
                Arrays.asList(pasty, pie, reservedRation), item -> false),
                "spare ration may be sacrificed after pie reserve");
        System.out.println("BlastAutoTrapClearerTest passed");
    }
}
