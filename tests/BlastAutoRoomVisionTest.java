package com.spd.blast;

import com.badlogic.gdx.Preferences;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SacrificialFire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.VaultFlameTraps;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.BlobImmunity;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Levitation;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Light;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Poison;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Speed;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Guard;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Wraith;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultLaser;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultSentry;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Torch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.MagicalHolster;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.brews.AquaBrew;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DwarfToken;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.EscapeCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.ImpStatue;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfSharpshooting;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfWealth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFrost;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Whip;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart;
import com.shatteredpixel.shatteredpixeldungeon.journal.Notes;
import com.shatteredpixel.shatteredpixeldungeon.levels.HallsLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.VaultFinalRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.treasure.VaultFlamesTreasureRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.treasure.VaultLaserTreasureRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretChestChasmRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretHoardRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretSummoningRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.CrystalChoiceRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.MagicalFireRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SacrificeRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SentryRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.TrapsRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.EmptyRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.DisintegrationTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.FrostTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GrippingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.PitfallTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.SummoningTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.TeleportationTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.WornDartTrap;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.ConeAOE;
import com.shatteredpixel.shatteredpixeldungeon.sprites.CharSprite;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose.GhostHero;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.GameSettings;
import com.watabou.utils.PathFinder;
import com.watabou.utils.SparseArray;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

public final class BlastAutoRoomVisionTest {
    private static final int WIDTH = 13;
    private static final int START = 5 * WIDTH + 2;
    private static final int DOOR = START + 1;
    private static final int TREASURE = START + 7;
    private static final Blob[] NO_HAZARDS = new Blob[0];

    private static class Hall extends HallsLevel {
        Hall(Room room) {
            rooms = new ArrayList<>();
            rooms.add(room);
            setup(this, room);
        }
    }

    private static final class Vault extends VaultLevel {
        Vault(Room room) {
            rooms = new ArrayList<>();
            rooms.add(room);
            setup(this, room);
        }
    }

    private static final class Brew extends AquaBrew {
        int landing = -1;

        @Override
        public void cast(Hero user, int dst) {
            landing = dst;
        }
    }

    private static final class TestLevitation extends PotionOfLevitation {
        boolean drank;

        @Override
        public void execute(Hero hero, String action) {
            drank = true;
        }
    }

    private static void setup(Level level, Room room) {
        Actor.clear();
        BlastAutoSpecialRooms.reset();
        Dungeon.level = level;
        room.set(3, 2, 10, 8);
        room.connected.put(new EmptyRoom(), new Room.Door(3, 5));
        level.mobs = new HashSet<>();
        level.heaps = new SparseArray<>();
        level.blobs = new HashMap<>();
        level.plants = new SparseArray<>();
        level.traps = new SparseArray<>();
        level.customTiles = new ArrayList<>();
        level.customTerrain = new ArrayList<>();
        level.customWalls = new ArrayList<>();
        level.setSize(WIDTH, 11);
        Arrays.fill(level.map, Terrain.WALL);
        Arrays.fill(level.map, START - 1, TREASURE + 1, Terrain.EMPTY);
        level.map[DOOR] = Terrain.OPEN_DOOR;
        level.map[TREASURE] = Terrain.PEDESTAL;
        level.buildFlagMaps();
    }

    private static Hero hero(Level level, int position) {
        return hero(level, position, 1f);
    }

    private static Hero hero(Level level, int position, float speed) {
        Hero hero = new Hero() {
            @Override public float speed() { return speed; }
        };
        Dungeon.hero = hero;
        hero.pos = position;
        hero.fieldOfView = level.heroFOV;
        hero.fieldOfView[position] = true;
        level.visited[DOOR] = true;
        return hero;
    }

    private static Heap treasure(Level level, Heap.Type type) {
        Heap heap = new Heap();
        heap.pos = TREASURE;
        heap.type = type;
        level.heaps.put(TREASURE, heap);
        return heap;
    }

    private static boolean[] safe(Hero hero) {
        boolean[] path = hero.fieldOfView.clone();
        path[DOOR] = Dungeon.level.passable[DOOR]
                && BlastAutoSpecialRooms.knownCell(Dungeon.level, hero, DOOR);
        return path;
    }

    private static BlastAutoSpecialRooms.Action plan(Level level, Hero hero) {
        boolean[] path = safe(hero);
        PathFinder.buildDistanceMap(hero.pos, path);
        return BlastAutoSpecialRooms.chooseAction(hero, path, PathFinder.distance.clone(),
                NO_HAZARDS, BlastAutoEnvironment.activeSpecialBarriers(level));
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void trappedChest() {
        Hall level = new Hall(new TrapsRoom());
        Hero hero = hero(level, START);
        Heap chest = treasure(level, Heap.Type.CHEST);
        int trap = DOOR + 3;
        level.map[trap] = Terrain.TRAP;
        level.traps.put(trap, new FrostTrap().set(trap));
        level.buildFlagMaps();
        Brew brew = new Brew();
        TestLevitation levitation = new TestLevitation();
        hero.belongings.backpack.items.add(brew);
        hero.belongings.backpack.items.add(levitation);
        level.visited[DOOR] = false;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "do not solve the puzzle before its entrance is discovered");
        level.visited[DOOR] = true;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.USE && brew.landing >= 0
                        && !levitation.drank,
                "douse the trap before using levitation when Aqua Brew opens the chest route");
        chest.type = Heap.Type.HEAP;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "opened chest releases the trapped room");

        hero.fieldOfView[trap] = true;
        boolean[] walk = safe(hero);
        walk[trap] = false;
        PathFinder.buildDistanceMap(hero.pos, walk);
        check(BlastAutoAqua.chooseAction(hero, walk, PathFinder.distance.clone(), null, -1,
                NO_HAZARDS, new boolean[level.length()]) == BlastAutoAqua.Action.NONE,
                "generic trap clearing must not spend Aqua Brew on an empty treasure room");
    }

    private static void requiredChasmKey() {
        Hall level = new Hall(new SecretChestChasmRoom());
        Hero hero = hero(level, START);
        BlastAutoPlay.restorePause(hero, false);
        Arrays.fill(level.map, DOOR + 1, TREASURE, Terrain.CHASM);
        Heap key = new Heap();
        key.pos = DOOR + 3;
        GoldenKey goldenKey = new GoldenKey(Dungeon.depth);
        key.items.add(goldenKey);
        level.map[key.pos] = Terrain.EMPTY_SP;
        level.heaps.put(key.pos, key);
        Heap chest = treasure(level, Heap.Type.LOCKED_CHEST);
        chest.seen = true;
        level.buildFlagMaps();
        hero.fieldOfView[key.pos] = true;
        hero.fieldOfView[chest.pos] = true;

        key.seen = true;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "ordinary auto-play cannot fly without a potion");
        BlastSettings.setAutoClear(true);
        level.visited[DOOR] = false;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "an undiscovered room must not claim the entrance");
        level.visited[DOOR] = true;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.curAction.dst == DOOR
                        && !hero.flying,
                "approach the known key's room on foot without a levitation potion");
        hero.pos = DOOR;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.flying,
                "start floating at the door for the key");
        hero.pos = hero.curAction.dst;
        check(level.pit[hero.pos], "the route must cross the chasm");

        BlastAutoFlight.Crossing crossing = hero.buff(BlastAutoFlight.Crossing.class);
        Bundle saved = new Bundle();
        saved.put("crossing", crossing);
        crossing.detach();
        ((BlastAutoFlight.Crossing) saved.get("crossing")).attachTo(hero);
        finishChasmCrossing(level, hero, key.pos);

        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                        && hero.curAction instanceof HeroAction.PickUp,
                "pick up the last key on the island");
        level.heaps.remove(key.pos);
        Notes.add(goldenKey);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.flying,
                "cross directly to the locked chest while holding the key");
        finishChasmCrossing(level, hero, chest.pos);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                        && hero.curAction instanceof HeroAction.OpenChest,
                "use the key before returning to the door");
        Notes.remove(goldenKey);
        level.heaps.remove(chest.pos);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.flying,
                "allow a return flight after the obligations are complete");
        finishChasmCrossing(level, hero, DOOR);
        check(!BlastAutoKeys.pending(level) && plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "release the floor and stop revisiting the room once the key is used");
        BlastSettings.setAutoClear(false);
    }

    private static void finishChasmCrossing(Level level, Hero hero, int goal) {
        boolean[] barriers = new boolean[level.length()];
        for (int step = 0; step < WIDTH && hero.pos != goal; step++) {
            check(BlastAutoFlight.continueCrossing(hero, safe(hero), NO_HAZARDS, barriers)
                            == BlastAutoSpecialRooms.Action.MOVE,
                    "continue flying toward the reachable platform");
            check(level.adjacent(hero.pos, hero.curAction.dst), "crossing queues one step at a time");
            hero.pos = hero.curAction.dst;
        }
        hero.fieldOfView[goal] = true;
        level.visited[goal] = true;
        check(hero.pos == goal && BlastAutoFlight.continueCrossing(hero, safe(hero), NO_HAZARDS, barriers)
                        == BlastAutoSpecialRooms.Action.NONE && !hero.flying,
                "finish the crossing grounded at its destination");
    }

    private static void unseenChasmKey() {
        Hall level = new Hall(new SecretChestChasmRoom());
        Hero hero = hero(level, START);
        BlastAutoPlay.restorePause(hero, false);
        Arrays.fill(level.map, DOOR + 1, TREASURE, Terrain.CHASM);
        Heap key = new Heap();
        key.pos = DOOR + 3;
        GoldenKey goldenKey = new GoldenKey(Dungeon.depth);
        key.items.add(goldenKey);
        level.map[key.pos] = Terrain.EMPTY_SP;
        level.heaps.put(key.pos, key);
        Heap chest = treasure(level, Heap.Type.LOCKED_CHEST);
        chest.seen = true;
        level.buildFlagMaps();
        hero.fieldOfView[chest.pos] = true;
        level.visited[chest.pos] = true;
        check(!key.seen && !hero.fieldOfView[key.pos] && !level.visited[key.pos],
                "The last golden key starts on an unrevealed island");
        check(BlastAutoKeys.pending(level), "The hidden key still prevents descent");
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "ordinary auto-play still requires a potion");

        BlastSettings.setAutoClear(true);
        boolean[] barriers = new boolean[level.length()];
        barriers[key.pos] = true;
        boolean[] walk = safe(hero);
        PathFinder.buildDistanceMap(hero.pos, walk);
        check(BlastAutoChasmRoom.chooseAction(hero, walk, PathFinder.distance.clone(),
                        NO_HAZARDS, barriers) == BlastAutoSpecialRooms.Action.NONE,
                "An unsafe unrevealed island is not a free-flight objective");
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                        && hero.curAction.dst == DOOR && !hero.flying,
                "Approach the discovered room for its unrevealed island");
        hero.pos = DOOR;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.flying,
                "Fly to an unseen landing without a levitation potion");
        hero.pos = hero.curAction.dst;
        check(level.pit[hero.pos], "Cross unseen chasm on the way to the island");
        BlastAutoFlight.Crossing crossing = hero.buff(BlastAutoFlight.Crossing.class);
        Bundle saved = new Bundle();
        saved.put("crossing", crossing);
        crossing.detach();
        ((BlastAutoFlight.Crossing) saved.get("crossing")).attachTo(hero);
        finishChasmCrossing(level, hero, key.pos);
        key.seen = true;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                        && hero.curAction instanceof HeroAction.PickUp,
                "Pick up the discovered key");
        level.heaps.remove(key.pos);
        Notes.add(goldenKey);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.flying,
                "Fly directly to the locked chest with the key");
        finishChasmCrossing(level, hero, chest.pos);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                        && hero.curAction instanceof HeroAction.OpenChest,
                "Use the last key");
        Notes.remove(goldenKey);
        level.heaps.remove(chest.pos);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.flying,
                "Return to the entrance once the islands are explored");
        finishChasmCrossing(level, hero, DOOR);
        check(!BlastAutoKeys.pending(level) && plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "Release the room without revisiting explored islands");
        BlastSettings.setAutoClear(false);
    }

    private static void freeTrapRoomCrossing() {
        Hall level = new Hall(new TrapsRoom());
        Hero hero = hero(level, START);
        BlastAutoPlay.restorePause(hero, false);
        Arrays.fill(level.map, DOOR + 1, TREASURE, Terrain.CHASM);
        Heap chest = treasure(level, Heap.Type.CHEST);
        GoldenKey loot = new GoldenKey(Dungeon.depth);
        chest.items.add(loot);
        level.buildFlagMaps();

        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "ordinary auto-play still requires a potion");
        BlastSettings.setAutoClear(true);
        level.visited[DOOR] = false;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "free flight cannot discover a hidden room");
        level.visited[DOOR] = true;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                        && hero.curAction.dst == DOOR && !hero.flying,
                "approach the known trap room on foot");
        hero.pos = DOOR;
        check(!hero.fieldOfView[TREASURE] && !level.visited[TREASURE],
                "the treasure landing starts unexplored");
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.flying,
                "auto-clear starts free flight without a levitation potion");
        hero.pos = hero.curAction.dst;
        check(level.pit[hero.pos], "cross the chasm");
        BlastAutoFlight.Crossing crossing = hero.buff(BlastAutoFlight.Crossing.class);
        Bundle saved = new Bundle();
        saved.put("crossing", crossing);
        crossing.detach();
        ((BlastAutoFlight.Crossing) saved.get("crossing")).attachTo(hero);
        finishTrapRoomCrossing(level, hero, TREASURE);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                        && hero.curAction instanceof HeroAction.OpenChest,
                "open the chest on the isolated landing");
        chest.type = Heap.Type.HEAP;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                        && hero.curAction instanceof HeroAction.PickUp,
                "collect the opened chest's treasure");
        level.heaps.remove(TREASURE);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE && hero.flying,
                "fly back to the doorway without a potion");
        finishTrapRoomCrossing(level, hero, DOOR);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "release the completed room");
        BlastSettings.setAutoClear(false);
    }

    private static void finishTrapRoomCrossing(Level level, Hero hero, int goal) {
        boolean[] barriers = new boolean[level.length()];
        for (int step = 0; step < WIDTH && hero.pos != goal; step++) {
            check(BlastAutoFlight.continueCrossing(hero, safe(hero), NO_HAZARDS, barriers)
                            == BlastAutoSpecialRooms.Action.MOVE,
                    "continue the saved trap room crossing");
            check(level.adjacent(hero.pos, hero.curAction.dst), "move one tile at a time");
            hero.pos = hero.curAction.dst;
        }
        check(hero.pos == goal, "reach the intended landing");
        hero.fieldOfView[goal] = true;
        level.visited[goal] = true;
        hero.buff(BlastAutoFlight.Crossing.class).act();
        check(!hero.flying, "finish grounded on safe terrain");
    }

    private static void trapRoomStillNeedsLevitation() {
        Hall level = new Hall(new TrapsRoom());
        Hero hero = hero(level, DOOR);
        treasure(level, Heap.Type.CHEST);
        Arrays.fill(level.map, DOOR + 1, TREASURE, Terrain.CHASM);
        int trap = DOOR + 1;
        level.map[trap] = Terrain.TRAP;
        level.traps.put(trap, new FrostTrap().set(trap));
        level.buildFlagMaps();
        hero.fieldOfView[START] = true;
        Brew brew = new Brew();
        TestLevitation levitation = new TestLevitation();
        hero.belongings.backpack.items.add(brew);
        hero.belongings.backpack.items.add(levitation);

        check(plan(level, hero) == BlastAutoSpecialRooms.Action.USE && levitation.drank && brew.landing < 0,
                "use levitation when flooding one trap would still leave a chasm crossing");
    }

    private static void flight(Room room, boolean secret) {
        Hall level = new Hall(room);
        Hero hero = hero(level, DOOR + 1);
        Heap heap = treasure(level, secret ? Heap.Type.HEAP : Heap.Type.CHEST);
        if (secret) heap.items.add(new GoldenKey(Dungeon.depth));
        Arrays.fill(level.map, DOOR + 2, TREASURE, Terrain.CHASM);
        level.buildFlagMaps();
        Buff.affect(hero, Levitation.class, Levitation.DURATION);
        boolean[] path = safe(hero);
        PathFinder.buildDistanceMap(hero.pos, path);
        check(BlastAutoSpecialRooms.continueFlight(hero, path, PathFinder.distance.clone(),
                NO_HAZARDS, new boolean[level.length()]) == BlastAutoSpecialRooms.Action.MOVE
                && hero.curAction instanceof HeroAction.Move && hero.curAction.dst == DOOR + 2,
                "continue floating toward unseen treasure and its solid landing tile");
    }

    private static void eternalFire() {
        Hall level = new Hall(new MagicalFireRoom());
        Hero hero = hero(level, START);
        MagicalFireRoom.EternalFire fire = new MagicalFireRoom.EternalFire();
        fire.seed(level, DOOR + 3, 1);
        level.blobs.put(MagicalFireRoom.EternalFire.class, fire);
        Brew brew = new Brew();
        hero.belongings.backpack.items.add(brew);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.USE && brew.landing >= 0,
                "douse a discovered room's fire from beyond the hero's current vision");
    }

    private static void summoning() {
        Hall level = new Hall(new SecretSummoningRoom());
        Hero hero = hero(level, START);
        treasure(level, Heap.Type.SKELETON);
        int trap = DOOR + 3;
        level.map[trap] = Terrain.SECRET_TRAP;
        SummoningTrap summoning = new SummoningTrap();
        level.traps.put(trap, summoning.set(trap));
        level.buildFlagMaps();
        Buff.affect(hero, BlastBombManiac.class).setInfiniteBombTypes(true);
        Buff.affect(hero, BlastTestBuffs.Indestructible.class);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.MOVE
                && hero.curAction.dst == DOOR, "approach a room with an unseen active summoning trap");
        summoning.active = false;
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "do not approach a summoning room without active traps");
        summoning.active = true;
        level.heaps.remove(TREASURE);
        check(plan(level, hero) == BlastAutoSpecialRooms.Action.NONE,
                "leave remaining summoning traps when the loot has been collected");
    }

    private static void lootedSentryExploration() {
        Level level = new Hall(new SentryRoom());
        Hero hero = hero(level, START);
        int red = DOOR + 3;
        int ordinary = DOOR + 4;
        level.map[red] = Terrain.EMPTY_SP;
        level.buildFlagMaps();
        SentryRoom.Sentry sentry = new SentryRoom.Sentry();
        sentry.pos = DOOR + 2;
        sentry.HP = sentry.HT = 1;
        level.mobs.add(sentry);
        Arrays.fill(level.visited, true);
        level.visited[red] = false;
        Heap chest = treasure(level, Heap.Type.CHEST);

        check(BlastAutoSentryRoom.explorationExemptions(hero, level, null) == null,
                "An unopened chest prevents skipping red floors");
        chest.type = Heap.Type.HEAP;
        chest.items.add(new Gold());
        check(BlastAutoSentryRoom.explorationExemptions(hero, level, null) == null,
                "Uncollected treasure prevents skipping red floors");
        level.heaps.remove(TREASURE);

        check(!BlastAutoClear.explored(level, hero.fieldOfView, null),
                "The remaining unvisited red floor blocks descent without the exemption");
        boolean[] exempt = BlastAutoSentryRoom.explorationExemptions(hero, level, null);
        check(exempt != null && exempt[red] && !exempt[ordinary] && !exempt[DOOR],
                "Only the looted room's red floors are exempt");
        check(BlastAutoClear.explored(level, hero.fieldOfView, exempt),
                "Allow descent once only the looted red floor remains");
        level.visited[ordinary] = false;
        check(!BlastAutoClear.explored(level, hero.fieldOfView, exempt),
                "Ordinary unexplored ground still prevents descent");

        hero.pos = ordinary;
        check(BlastAutoSentryRoom.explorationExemptions(hero, level, null) == null,
                "Do not skip the room while the hero is inside");
        hero.pos = START;
        level.visited[DOOR] = false;
        check(BlastAutoSentryRoom.explorationExemptions(hero, level, null) == null,
                "Do not skip an undiscovered room");
        level.visited[DOOR] = true;
        level.mobs.remove(sentry);
        check(BlastAutoSentryRoom.explorationExemptions(hero, level, null) == null,
                "Explore normally when the sentry no longer guards the red floors");
    }

    private static void lootedRoomTrapClearing() {
        Level level = new Hall(new SecretHoardRoom());
        Hero hero = hero(level, START);
        Heap chest = treasure(level, Heap.Type.LOCKED_CHEST);
        int cell = DOOR + 3;
        level.map[cell] = Terrain.TRAP;
        level.traps.put(cell, new FrostTrap().reveal().set(cell));
        level.buildFlagMaps();
        hero.fieldOfView[cell] = true;
        hero.belongings.backpack.items.add(new Brew());
        hero.belongings.backpack.items.add(new Dart() {
            @Override
            public void cast(Hero user, int target) {}
        });
        boolean[] path = safe(hero);
        path[cell] = false;
        PathFinder.buildDistanceMap(hero.pos, path);
        int[] distances = PathFinder.distance.clone();

        check(BlastAutoTrapClearer.chooseAction(hero, path, distances) == BlastAutoTrapClearer.Action.THROW,
                "a sealed chest keeps the secret room's traps eligible");
        chest.type = Heap.Type.HEAP;
        chest.items.add(new Gold());
        check(!BlastAutoSpecialRooms.lootedRoomCells(level, hero, distances)[cell],
                "an open chest with uncollected loot still needs access");
        level.heaps.remove(TREASURE);
        boolean[] looted = BlastAutoSpecialRooms.lootedRoomCells(level, hero, distances);
        check(looted[cell] && !looted[DOOR], "exclude the room interior and keep its entrance eligible");
        check(BlastAutoTrapClearer.chooseAction(hero, path, distances) == BlastAutoTrapClearer.Action.NONE,
                "ordinary trap triggering must skip a looted secret room");
        check(BlastAutoAqua.chooseAction(hero, path, distances, null, -1,
                NO_HAZARDS, new boolean[level.length()]) == BlastAutoAqua.Action.NONE,
                "generic water must skip a looted secret room");

        hero.pos = DOOR + 2;
        Arrays.fill(path, false);
        path[hero.pos] = true;
        PathFinder.buildDistanceMap(hero.pos, path);
        check(!BlastAutoSpecialRooms.lootedRoomCells(level, hero, PathFinder.distance)[cell],
                "allow necessary trap clearing to leave a looted room");
    }

    private static void vault() throws ReflectiveOperationException {
        Vault level = new Vault(new VaultLaserTreasureRoom());
        Hero hero = hero(level, DOOR);
        Heap chest = treasure(level, Heap.Type.CHEST);
        boolean[] path = safe(hero);
        check(BlastAutoVault.timedTreasureGoal(hero, level, path) == -1,
                "unreachable unresolved treasure does not select the exit");
        path[TREASURE] = true;
        check(BlastAutoVault.timedTreasureGoal(hero, level, path) == TREASURE,
                "an unseen vault chest is a route goal at the entrance");
        Method timedStep = BlastAutoPlay.class.getDeclaredMethod("vaultTimedStep",
                Hero.class, int.class);
        timedStep.setAccessible(true);
        check((int) timedStep.invoke(null, hero, -1) == DOOR + 1,
                "auto-play begins the timed route without seeing inside from the doorway");
        chest.type = Heap.Type.HEAP;
        check(BlastAutoVault.timedTreasureGoal(hero, level, path) == DOOR,
                "a cleared vault room can finish at the exit");
        check((int) timedStep.invoke(null, hero, -1) == -1,
                "a completed room does not claim the doorway again");
    }

    private static void vaultOpenedChest() {
        Vault level = new Vault(new VaultLaserTreasureRoom());
        Hero hero = hero(level, DOOR + 1);
        hero.STR = 20;
        BlastAutoPlay.restorePause(hero, false);
        Heap chest = treasure(level, Heap.Type.CHEST);
        Whip whip = new Whip();
        chest.items.add(whip);
        chest.seen = true;
        while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity() - 2)
            hero.belongings.backpack.items.add(new Item());
        BlastSettings.setAutoClear(true);
        try {
            BlastAutoGoal closed = BlastAutoVault.timedTreasure(hero, level, level.passable);
            check(closed != null && closed.kind == BlastAutoGoal.Kind.CHEST,
                    "Retain the unopened chest as a timed goal");
            chest.type = Heap.Type.HEAP;
            check(!closed.present() && BlastAutoVault.timedTreasure(hero, level, level.passable) == null,
                    "An opened chest is finished even when the reserved slots prevent taking its loot");
            check(chest.items.contains(whip), "An ineligible item stays in the heap");
            hero.belongings.backpack.items.remove(0);
            BlastAutoGoal pickup = BlastAutoVault.timedTreasure(hero, level, level.passable);
            check(pickup != null && pickup.kind == BlastAutoGoal.Kind.PICKUP && pickup.item == whip,
                    "The same floor item becomes a pickup goal once space is available");
        } finally {
            BlastSettings.setAutoClear(false);
        }
    }

    private static void vaultQuestPickupWhenFull() {
        new Game(null, null);
        Dungeon.branch = 1;
        BlastSettings.setAutoClear(true);
        try {
            for (Item questItem : new Item[]{new DwarfToken(), new ImpStatue()}) {
                Vault level = new Vault(new VaultLaserTreasureRoom());
                Hero hero = hero(level, TREASURE);
                BlastAutoPlay.restorePause(hero, false);
                Item spare = new Item();
                hero.belongings.backpack.items.add(spare);
                while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity())
                    hero.belongings.backpack.items.add(new EscapeCrystal());
                Heap heap = treasure(level, Heap.Type.HEAP);
                heap.seen = true;
                heap.items.add(questItem);
                heap.sprite = new ItemSprite() {
                    @Override public ItemSprite view(Heap heap) { return this; }
                    @Override public void place(int cell) {}
                    @Override public void drop(int from) {}
                };
                check(BlastAutoPlay.chooseAction(hero)
                                && heap.items.contains(spare) && heap.items.contains(questItem)
                                && hero.belongings.backpack.items.size() == hero.belongings.backpack.capacity() - 1,
                        "An immediate quest pickup frees exactly one slot by dropping a spare on the floor");
                BlastAutoPlay.chooseAction(hero);
                check(hero.curAction instanceof HeroAction.PickUp && heap.peek() == questItem,
                        "Pick up the quest item before considering the dropped spare again");
            }
        } finally {
            Dungeon.branch = 0;
            BlastSettings.setAutoClear(false);
        }
    }

    private static void vaultForecastRays() {
        Vault level = new Vault(new VaultLaserTreasureRoom());
        hero(level, START);
        Level.set(DOOR + 1, Terrain.WALL, level);
        Ballistica nativeBeam = new Ballistica(START, TREASURE, Ballistica.STOP_SOLID);
        Ballistica forecastBeam = new Ballistica(START, TREASURE, Ballistica.STOP_SOLID, true);
        check(nativeBeam.collisionPos.equals(forecastBeam.collisionPos)
                        && nativeBeam.subPath(1, nativeBeam.dist)
                        .equals(forecastBeam.subPath(1, forecastBeam.dist))
                        && forecastBeam.path.size() < nativeBeam.path.size(),
                "stop the forecast ray at the first wall without changing the hit cells");

        int flags = Ballistica.STOP_SOLID | Ballistica.STOP_TARGET;
        Ballistica aim = new Ballistica(START, TREASURE, Ballistica.WONT_STOP);
        ConeAOE nativeScan = new ConeAOE(aim, 5, 90, flags);
        ConeAOE forecastScan = new ConeAOE(aim, 5, 90, flags, true);
        check(!nativeScan.cells.isEmpty() && nativeScan.cells.equals(forecastScan.cells),
                "shortening the component rays preserves all sentry scan cells");
    }

    private static void vaultRewardBeforeExit() {
        Vault level = new Vault(new VaultFinalRoom() {
            @Override public boolean elementalWasSummoned() { return true; }
        });
        Hero hero = hero(level, START);
        Item[] preserved = {null};
        EscapeCrystal crystal = new EscapeCrystal() {
            @Override public boolean blastEscape(Hero user, Item reward) {
                preserved[0] = reward;
                return true;
            }
        };
        Bundle original = new Bundle();
        hero.belongings.ring = new RingOfWealth();
        MagicalHolster holster = new MagicalHolster();
        holster.items.add(new WandOfFrost());
        hero.belongings.backpack.items.add(holster);
        hero.belongings.storeInBundle(original);
        crystal.storedItems = new Bundle();
        crystal.storedItems.put(EscapeCrystal.BELONGINGS, original);
        hero.belongings.clear();
        check(crystal.blastOriginalItemTypes().containsAll(Arrays.asList(RingOfWealth.class, WandOfFrost.class)),
                "look up original equipped and nested items without restoring them");
        check(hero.belongings.ring() == null && hero.belongings.backpack.items.isEmpty(),
                "reading the saved types leaves the vault inventory alone");

        RingOfHaste held = new RingOfHaste();
        hero.belongings.backpack.items.add(crystal);
        hero.belongings.backpack.items.add(new ImpStatue());
        hero.belongings.backpack.items.add(held);

        Heap discovered = new Heap();
        discovered.pos = START - 1;
        discovered.seen = true;
        Item toolkit = new AlchemistsToolkit();
        discovered.items.add(toolkit);
        discovered.items.add(new RingOfWealth().level(9));
        level.heaps.put(discovered.pos, discovered);
        Heap hidden = new Heap();
        hidden.pos = START - WIDTH;
        hidden.items.add(new HornOfPlenty().level(6));
        level.heaps.put(hidden.pos, hidden);
        Heap blocked = new Heap();
        blocked.pos = START + WIDTH;
        blocked.seen = true;
        blocked.items.add(new HornOfPlenty().level(8));
        level.heaps.put(blocked.pos, blocked);
        boolean[] safe = new boolean[level.length()];
        safe[START] = safe[discovered.pos] = safe[hidden.pos] = true;
        Heap finalReward = treasure(level, Heap.Type.HEAP);
        finalReward.items.add(new Gold());

        BlastSettings.setAutoClear(true);
        try {
            PathFinder.buildDistanceMap(hero.pos, safe);
            check(BlastAutoQuests.chooseTravel(hero, safe, PathFinder.distance)
                            == BlastAutoQuests.Action.NONE && preserved[0] == null,
                    "unseen final-room rewards are still checked before departure");
            finalReward.seen = true;
            check(BlastAutoQuests.chooseTravel(hero, safe, PathFinder.distance)
                            == BlastAutoQuests.Action.MOVE && hero.curAction.dst == discovered.pos,
                    "take a safe route to the discovered better reward outside the final room");
            hero.pos = discovered.pos;
            PathFinder.buildDistanceMap(hero.pos, safe);
            check(BlastAutoQuests.chooseTravel(hero, safe, PathFinder.distance)
                            == BlastAutoQuests.Action.MOVE && hero.curAction instanceof HeroAction.PickUp,
                    "use the native pickup action upon reaching the better reward");

            BlastAutoPickup.onPickupFailure(hero, toolkit, discovered.pos);
            check(BlastAutoQuests.chooseTravel(hero, safe, PathFinder.distance)
                            == BlastAutoQuests.Action.USE && preserved[0] == held,
                    "a blocked, unseen or failed optional pickup cannot prevent evacuation");
            BlastAutoPickup.reset();
            while (hero.belongings.backpack.items.size() < hero.belongings.backpack.capacity()) {
                Food protectedFood = new Food();
                protectedFood.unique = true;
                hero.belongings.backpack.items.add(protectedFood);
            }
            check(BlastAutoQuests.chooseTravel(hero, safe, PathFinder.distance)
                            == BlastAutoQuests.Action.USE && preserved[0] == held,
                    "a full pack with no disposable item cannot prevent evacuation");
            Item spare = new Food() {
                @Override public void execute(Hero user, String action) {
                    check(Item.AC_DROP.equals(action), "free space using the drop action");
                    user.belongings.backpack.items.remove(this);
                }
            };
            int lastSlot = hero.belongings.backpack.items.size() - 1;
            hero.belongings.backpack.items.set(lastSlot, spare);
            preserved[0] = null;
            check(BlastAutoQuests.chooseTravel(hero, safe, PathFinder.distance)
                            == BlastAutoQuests.Action.USE && preserved[0] == null
                            && !hero.belongings.backpack.items.contains(spare),
                    "make room for the reachable upgrade using a lower-priority spare");
            level.heaps.remove(discovered.pos);
            hero.belongings.backpack.items.add(toolkit);
            check(BlastAutoQuests.chooseTravel(hero, safe, PathFinder.distance)
                            == BlastAutoQuests.Action.USE && preserved[0] == toolkit,
                    "preserve the newly collected reward over the original candidate");

            hero.belongings.backpack.items.remove(toolkit);
            hero.belongings.backpack.items.remove(held);
            finalReward.items.add(new RingOfWealth().level(10));
            check(BlastAutoQuests.chooseTravel(hero, safe, PathFinder.distance)
                            == BlastAutoQuests.Action.USE && preserved[0] == null,
                    "leave at full score when the only remaining reward duplicates original gear");
        } finally {
            BlastSettings.setAutoClear(false);
            BlastAutoPickup.reset();
        }
    }

    private static void vaultRewardOrder() {
        Item[] rewards = {new RingOfWealth(), new AlchemistsToolkit(), new HornOfPlenty(),
                new RingOfSharpshooting(), new RingOfEnergy(), new RingOfHaste(), new WandOfFrost()};
        for (int i = 1; i < rewards.length; i++) {
            check(BlastAutoQuests.rewardPriority(rewards[i - 1]) > BlastAutoQuests.rewardPriority(rewards[i]),
                    "the six preferred vault rewards retain their specified order");
        }
    }

    private static void permanentPurification() throws ReflectiveOperationException {
        Vault level = new Vault(new VaultFlamesTreasureRoom());
        Hero hero = hero(level, START);
        Arrays.fill(hero.fieldOfView, true);
        int flameCell = DOOR + 1;
        int frostCell = DOOR + 2;
        int grippingCell = DOOR + 3;
        VaultLevel.VaultFlameTrap.setupTrap(level, flameCell, 1, 1, 1);
        VaultFlameTraps flames = (VaultFlameTraps) level.blobs.get(VaultFlameTraps.class);
        flames.cur[flameCell] = 1;
        flames.volume = 1;
        Trap[] traps = {new FrostTrap().set(frostCell), new GrippingTrap().set(grippingCell),
                new WornDartTrap().set(START - WIDTH), new DisintegrationTrap().set(DOOR - WIDTH),
                new PitfallTrap().set(START + WIDTH), new TeleportationTrap().set(DOOR + WIDTH)};
        for (Trap trap : traps) {
            level.map[trap.pos] = Terrain.TRAP;
            level.traps.put(trap.pos, trap);
        }
        level.buildFlagMaps();
        Method safeCells = BlastAutoPlay.class.getDeclaredMethod("safeCells", Hero.class,
                Blob[].class, boolean[].class);
        safeCells.setAccessible(true);
        boolean[] barriers = BlastAutoEnvironment.activeSpecialBarriers(level);
        BlastTestBuffs.syncHero();
        boolean[] before = (boolean[]) safeCells.invoke(hero, hero,
                BlastAutoEnvironment.activeHazards(level), barriers);
        check(!before[flameCell] && !before[frostCell] && !before[grippingCell],
                "ordinary auto-play avoids the fire and armed traps");

        BlastSettings.setAutoClear(true);
        try {
            BlastTestBuffs.syncHero();
            check(hero.buff(BlastTestBuffs.Purity.class) != null
                            && hero.buff(BlastTestBuffs.Cleansing.class) != null,
                    "auto-clear attaches both permanent buffs");
            Buff.affect(hero, Poison.class);
            check(hero.buff(Poison.class) == null, "Cleansing blocks a new negative buff");
            boolean[] path = (boolean[]) safeCells.invoke(hero, hero,
                    BlastAutoEnvironment.activeHazards(level), barriers);
            PathFinder.buildDistanceMap(hero.pos, path);
            check(path[flameCell] && path[frostCell] && path[grippingCell]
                            && PathFinder.distance[TREASURE] < Integer.MAX_VALUE,
                    "the route crosses continuous fire, frost and a status-only trap");
            for (int i = 2; i < traps.length; i++) {
                check(!path[traps[i].pos], "unsafe trap still blocks the route: " + traps[i].getClass());
            }
            Buff.affect(hero, BlobImmunity.class, 10f);
        } finally {
            BlastSettings.setAutoClear(false);
            BlastTestBuffs.syncHero();
        }
        check(hero.buff(BlastTestBuffs.Purity.class) == null
                        && hero.buff(BlastTestBuffs.Cleansing.class) == null
                        && hero.buff(BlobImmunity.class) != null,
                "turning auto-clear off preserves a normal Purity potion buff");
        Buff.affect(hero, Poison.class);
        check(hero.buff(Poison.class) != null, "ordinary auto-play can be poisoned again");
    }

    private static void pausedVaultInteraction() {
        Vault level = new Vault(new VaultLaserTreasureRoom());
        Hero hero = hero(level, DOOR);
        Arrays.fill(hero.fieldOfView, DOOR, TREASURE + 1, true);
        Heap chest = treasure(level, Heap.Type.CHEST);
        BlastAutoPlay.restorePause(hero, true);

        BlastAutoPlay.requestManualCell(TREASURE);
        check(!BlastAutoPlay.performManualInput(hero)
                && !BlastAutoPlay.performPausedVaultTravel(hero)
                && hero.curAction instanceof HeroAction.Move && hero.curAction.dst == DOOR + 1,
                "a manual chest tap should keep the paused vault's safe route");

        hero.pos = TREASURE;
        check(!BlastAutoPlay.performPausedVaultTravel(hero)
                && hero.curAction instanceof HeroAction.OpenChest && hero.curAction.dst == TREASURE
                && chest.type == Heap.Type.CHEST && BlastAutoPlay.isPaused(),
                "vault arrival should dispatch native chest opening while still paused");

        chest.type = Heap.Type.HEAP;
        hero.pos = DOOR;
        BlastAutoPlay.requestManualCell(TREASURE);
        BlastAutoPlay.performManualInput(hero);
        hero.pos = TREASURE;
        check(!BlastAutoPlay.performPausedVaultTravel(hero)
                && hero.curAction instanceof HeroAction.PickUp && hero.curAction.dst == TREASURE,
                "ordinary floor loot should still be picked up on arrival");
        BlastAutoPlay.restorePause(hero, false);
    }

    private static <T extends Mob> T device(Vault level, T mob, int pos) {
        mob.pos = pos;
        mob.sprite = new CharSprite() {
            @Override public void die() {}
        };
        level.mobs.add(mob);
        Actor.add(mob);
        Level.set(pos, Terrain.PEDESTAL, level);
        return mob;
    }

    private static void retainedGoalWaitsForLaser() {
        Vault level = new Vault(new VaultLaserTreasureRoom());
        Hero hero = hero(level, DOOR);
        Dungeon.branch = 1;
        Arrays.fill(hero.fieldOfView, true);
        BlastSettings.setAutoClear(true);
        try {
            int crossing = DOOR + 1;
            Heap loot = new Heap();
            loot.pos = crossing;
            loot.seen = true;
            loot.items.add(new Gold());
            level.heaps.put(crossing, loot);

            BlastAutoPlay.chooseAction(hero);
            check(hero.curAction instanceof HeroAction.Move && hero.curAction.dst == crossing,
                    "select the floor loot before a laser cuts its route");

            VaultLaser laser = device(level, new VaultLaser(), crossing - WIDTH);
            laser.laserDirs = new int[]{crossing};
            laser.afterShotCooldown = 3;
            laser.curCooldown = 1;
            check(BlastAutoPlay.chooseAction(hero) && hero.curAction == null,
                    "the retained loot goal waits while the laser crosses its only route");

            laser.curCooldown = 3;
            check(!BlastAutoPlay.chooseAction(hero)
                            && hero.curAction instanceof HeroAction.Move && hero.curAction.dst == crossing,
                    "the same loot goal resumes as soon as there is a safe window");
        } finally {
            Dungeon.branch = 0;
            BlastSettings.setAutoClear(false);
        }
    }

    private static void directVaultSentries() throws ReflectiveOperationException {
        new Game(null, null);
        Method autoAction = BlastAutoPlay.class.getDeclaredMethod("chooseTimedVaultAction", Hero.class);
        autoAction.setAccessible(true);
        for (boolean demolition : new boolean[]{false, true}) {
            Vault level = new Vault(new VaultLaserTreasureRoom());
            Hero hero = hero(level, DOOR);
            Actor.add(hero);
            Buff.affect(hero, BlastRemoteBomb.class);
            BlastBombManiac maniac = Buff.affect(hero, BlastBombManiac.class);
            BlastBombVisuals.reset();
            new BlastBombVisuals();
            BlastSettings.setAutoClear(true);
            BlastSettings.setTestDemolition(demolition);
            Heap chest = treasure(level, Heap.Type.CHEST);
            chest.items.add(new Gold());
            Heap ground = new Heap();
            ground.pos = hero.pos;
            ground.sprite = new ItemSprite() {
                @Override public ItemSprite view(Heap heap) { return this; }
                @Override public void place(int cell) {}
                @Override public void drop(int cell) {}
            };
            DwarfToken token = new DwarfToken();
            ground.items.add(token);
            level.heaps.put(hero.pos, ground);

            int crossing = DOOR + 1;
            Heap nearChest = new Heap();
            nearChest.pos = crossing;
            nearChest.type = Heap.Type.CRYSTAL_CHEST;
            nearChest.items.add(new Gold());
            level.heaps.put(crossing, nearChest);
            VaultLaser red = device(level, new VaultLaser(), crossing - WIDTH);
            red.laserDirs = new int[]{crossing};
            red.afterShotCooldown = 1;
            red.shotsAfterCooldown = 1;
            VaultSentry blue = device(level, new VaultSentry(), crossing + WIDTH);
            blue.scanDirs = new int[][]{{crossing}};
            blue.scanWidth = 10;
            blue.scanLength = 1;
            blue.viewDistance = 5;
            Arrays.fill(hero.fieldOfView, true);

            red.curCooldown = blue.curCooldown = 2;
            BlastSettings.setAutoClear(false);
            check(!BlastAutoVault.demolishVisibleSentry(hero, level)
                    && (boolean) autoAction.invoke(null, hero) && hero.curAction.dst == crossing
                    && level.mobs.contains(red) && level.mobs.contains(blue),
                    "ordinary auto-play uses the available timing window without demolishing sentries");

            BlastSettings.setAutoClear(true);
            hero.curAction = null;
            int health = hero.HP;
            check(BlastAutoVault.demolishVisibleSentry(hero, level)
                            && level.mobs.contains(red) != level.mobs.contains(blue),
                    "auto-clear demolishes a visible sentry even when a timing window exists");
            check(BlastAutoVault.demolishVisibleSentry(hero, level)
                            && !level.mobs.contains(red) && !level.mobs.contains(blue),
                    "auto-clear directly demolishes both kinds of vault sentry");
            check(!BlastAutoVault.demolishVisibleSentry(hero, level),
                    "no repeated action after both devices are destroyed");
            check(chest.type == Heap.Type.CHEST && nearChest.type == Heap.Type.CRYSTAL_CHEST
                            && nearChest.size() == 1 && ground.items.contains(token)
                            && hero.HP == health && BlastSettings.testDemolition() == demolition
                            && maniac.deployed() == 0,
                    "sentry bombs preserve quest loot, hero health, settings and bomb slots");
            check((boolean) autoAction.invoke(null, hero) && hero.curAction instanceof HeroAction.Move
                            && level.distance(hero.curAction.dst, TREASURE) < level.distance(hero.pos, TREASURE),
                    "auto-clear walks through the opened route to the treasure");
        }
        BlastSettings.setAutoClear(false);
        BlastSettings.setTestDemolition(false);
        BlastBombVisuals.reset();
    }

    private static void lightTorch() {
        Level level = new Hall(new EmptyRoom());
        Hero hero = hero(level, START);
        Torch torch = new Torch() {
            @Override
            public void execute(Hero user, String action) {
                check(user == hero && AC_LIGHT.equals(action) && BlastAutoEquipment.isUsingAutomatically(),
                        "light torches through the native automatic item action");
                quantity(quantity() - 1);
            }
        };
        hero.belongings.backpack.items.add(torch);

        level.viewDistance = hero.viewDistance = Light.DISTANCE;
        check(!BlastAutoEquipment.lightTorch(hero, true), "save torches on sufficiently bright floors");
        level.viewDistance = hero.viewDistance = Light.DISTANCE - 1;
        check(!BlastAutoEquipment.lightTorch(hero, false), "save torches until the hero is safe");
        check(BlastAutoEquipment.lightTorch(hero, true) && torch.quantity() == 0,
                "light one torch while idle on a dark floor");
        check(!BlastAutoEquipment.isUsingAutomatically(), "the automatic item-use flag must be cleared");
    }

    private static void crystalRetreat() throws ReflectiveOperationException {
        Hall level = new Hall(new CrystalChoiceRoom());
        int crystal = 5 * WIDTH + 5;
        int outside = DOOR - 1;
        int pocket = 8 * WIDTH + 6;
        int start = pocket - WIDTH;
        Hero hero = hero(level, start);
        Arrays.fill(level.map, Terrain.WALL);
        for (int cell : new int[] {outside, crystal - 1, crystal + 1, start - WIDTH, start, pocket}) {
            level.map[cell] = Terrain.EMPTY;
        }
        level.map[DOOR] = Terrain.LOCKED_DOOR;
        level.map[crystal] = Terrain.CRYSTAL_DOOR;
        level.visited[outside] = false;
        level.visited[pocket] = true;
        level.buildFlagMaps();

        Method safeCells = BlastAutoPlay.class.getDeclaredMethod("safeCells", Hero.class,
                Blob[].class, boolean[].class, boolean.class, boolean.class);
        safeCells.setAccessible(true);
        boolean reachedDoor = false;
        for (int step = 0; step < 7 && hero.pos != outside; step++) {
            BlastAutoCrystalRooms.updatePhase(hero);
            check(BlastAutoCrystalRooms.retreatExit() == outside,
                    "keep the escape active until reaching the true exterior");
            boolean[] safe = (boolean[]) safeCells.invoke(null, hero, NO_HAZARDS,
                    new boolean[level.length()], false, true);
            PathFinder.buildDistanceMap(hero.pos, safe);
            check(BlastAutoCrystalRooms.collect(hero, safe, PathFinder.distance.clone()),
                    "a trapped hero should have an escape step");
            int next = hero.curAction.dst;
            check(next != pocket, "a passable tile on the perimeter is not the exit");
            if (next == DOOR) {
                reachedDoor = true;
                check(BlastMovement.canPhase(next), "the planned retreat can cross its locked door");
                check(!BlastMovement.shouldUnlock(next), "escape can continue without an iron key");
                Notes.add(new IronKey(Dungeon.depth));
                check(BlastMovement.shouldUnlock(next), "use the iron key when it is available");
            }
            hero.pos = next;
        }
        check(reachedDoor && hero.pos == outside,
                "the hero should go past the door to the exterior, including after reloading inside");
        BlastAutoCrystalRooms.updatePhase(hero);
        check(!BlastAutoCrystalRooms.hasRoute(), "the route ends outside the room");
    }

    private static void roseGhostSwap() throws ReflectiveOperationException {
        Hall level = new Hall(new TrapsRoom());
        Hero hero = hero(level, START);
        level.heroFOV[DOOR] = true;
        level.visited[DOOR + 1] = true;
        GhostHero ghost = new GhostHero();
        ghost.pos = DOOR;
        ghost.sprite = new CharSprite() {
            @Override public void turnTo(int from, int to) {}
            @Override public void place(int cell) {}
        };
        hero.sprite = new CharSprite() {
            @Override public void move(int from, int to) {}
        };
        Actor.add(hero);
        Actor.add(ghost);
        level.mobs.add(ghost);

        Method map = BlastAutoPlay.class.getDeclaredMethod("safeCells", Hero.class, Blob[].class, boolean[].class);
        map.setAccessible(true);
        boolean[] barriers = new boolean[level.length()];
        boolean[] passable = (boolean[]) map.invoke(null, hero, NO_HAZARDS, barriers);
        PathFinder.buildDistanceMap(hero.pos, passable);
        check(passable[DOOR] && BlastAutoPlay.firstStep(DOOR + 1, passable, PathFinder.distance) == DOOR,
                "Plan a route through a friendly ghost in a one-tile corridor");
        ghost.rooted = true;
        passable = (boolean[]) map.invoke(null, hero, NO_HAZARDS, barriers);
        check(!passable[DOOR] && !BlastAutoPlay.tryRoseGhostSwap(hero, DOOR),
                "A rooted ghost cannot be swapped");
        ghost.rooted = false;
        barriers[DOOR] = true;
        passable = (boolean[]) map.invoke(null, hero, NO_HAZARDS, barriers);
        check(!passable[DOOR], "Keep a hazardous ghost tile out of the route");

        Method move = Hero.class.getDeclaredMethod("actMove", HeroAction.Move.class);
        move.setAccessible(true);
        float time = hero.cooldown();
        check((boolean) move.invoke(hero, new HeroAction.Move(DOOR))
                        && hero.pos == DOOR && ghost.pos == START && hero.cooldown() > time,
                "The native movement action swaps positions and spends a step");
    }

    private static void returnCorpseDust() {
        Dungeon.depth = 7;
        Dungeon.branch = 0;
        Level level = new Hall(new EmptyRoom());
        Hero hero = hero(level, START);
        CorpseDust dust = new CorpseDust();
        hero.belongings.backpack.items.add(dust);
        BlastAutoPlay.restorePause(hero, false);

        Wandmaker wandmaker = new Wandmaker() {
            @Override public boolean blastQuestReady() { return true; }
            @Override public boolean blastQuest(Hero user) {
                return user.belongings.backpack.items.remove(dust);
            }
        };
        wandmaker.pos = TREASURE;
        level.visited[TREASURE] = true;
        level.mobs.add(wandmaker);
        Actor.add(wandmaker);

        CorpseDust.DustWraith dustWraith = new CorpseDust.DustWraith();
        dustWraith.pos = START - 3 * WIDTH;
        Level.set(dustWraith.pos, Terrain.EMPTY, level);
        hero.fieldOfView[dustWraith.pos] = true;
        level.mobs.add(dustWraith);
        Actor.add(dustWraith);

        check(!BlastAutoWandmaker.deferWraith(hero, dustWraith),
                "Auto-play alone retains ordinary dust wraith combat");
        BlastSettings.setAutoClear(true);
        check(BlastAutoCombat.enemies(hero).isEmpty(),
                "A distant dust wraith is deferred during automatic delivery");
        check(!BlastAutoWandmaker.deferWraith(hero, new Wraith()),
                "Ordinary wraiths are still combat targets");
        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.Move
                        && hero.curAction.dst == DOOR,
                "Take the first step to the known Wandmaker across an unexplored corridor");

        dustWraith.pos = START + 1;
        check(!BlastAutoWandmaker.deferWraith(hero, dustWraith),
                "Adjacent dust wraiths can be fought if the route is blocked");
        hero.pos = TREASURE - 1;
        dustWraith.pos = hero.pos - 1;
        hero.fieldOfView[dustWraith.pos] = true;
        check(BlastAutoPlay.chooseAction(hero) && hero.belongings.getItem(CorpseDust.class) == null,
                "Hand over the dust while a summoned wraith is still visible");
        BlastSettings.setAutoClear(false);
    }

    private static void sacrificePreservesOfferings() {
        Dungeon.depth = 8;
        Dungeon.branch = 0;
        int[] spawnAttempts = {0};
        Level level = new Hall(new SacrificeRoom()) {
            @Override public int randomRespawnCell(Char mob) {
                spawnAttempts[0]++;
                return START;
            }
        };
        Hero hero = hero(level, TREASURE, 4f);
        BlastAutoPlay.restorePause(hero, false);
        Actor.add(hero);
        Arrays.fill(level.visited, true);
        Level.set(TREASURE, Terrain.EXIT, level);
        level.cleanWalls();
        level.transitions = new ArrayList<>();
        level.transitions.add(new LevelTransition(level, TREASURE, LevelTransition.Type.REGULAR_EXIT,
                9, 0, LevelTransition.Type.REGULAR_ENTRANCE));
        SacrificialFire fire = new SacrificialFire();
        int flame = START + 3;
        fire.seed(level, flame, 14);
        level.blobs.put(SacrificialFire.class, fire);

        boolean[] passable = level.passable.clone();
        PathFinder.buildDistanceMap(hero.pos, passable);
        check(BlastAutoSacrifice.chooseAction(hero, passable, PathFinder.distance, false)
                        == BlastAutoSacrifice.Action.PATROL,
                "Ordinary auto-play can still patrol for sacrificial targets");
        BlastSettings.setAutoClear(true);
        check(BlastAutoClear.chooseAction(hero, passable, PathFinder.distance) == BlastAutoClear.Action.NONE,
                "Wait on the floor while the known altar still needs offerings");
        check(BlastAutoSacrifice.patrol(hero, passable, PathFinder.distance, false)
                        == BlastAutoSacrifice.Action.WAIT && spawnAttempts[0] == 0,
                "Give native respawning time when the floor has no enemies");
        Dungeon.depth = 1;
        check(BlastAutoSacrifice.patrol(hero, passable, PathFinder.distance, false)
                        == BlastAutoSacrifice.Action.WAIT && spawnAttempts[0] == 1
                            && level.mobs.size() == 1,
                "Spawn one offering through the native API when floor one is empty");
        Mob offering = level.mobs.iterator().next();
        check(offering.pos == START && BlastAutoPlay.isAutoAttackExcluded(offering),
                "Preserve the floor-one monster until it reaches the altar");
        level.mobs.remove(offering);

        hero.pos = START;
        Buff.affect(hero, Speed.class);
        Guard enemy = new Guard();
        enemy.pos = START - 1;
        enemy.aggro(hero);
        enemy.state = enemy.HUNTING;
        level.mobs.add(enemy);
        Actor.add(enemy);
        hero.fieldOfView[enemy.pos] = true;
        passable[enemy.pos] = false;
        PathFinder.buildDistanceMap(hero.pos, passable);
        check(!BlastAutoCombat.enemies(hero).contains(enemy) && !BlastAutoPlay.canSummonAttack(enemy),
                "Ordinary combat and summoned allies leave the offering alive");
        check(BlastAutoBombAI.findTarget(hero, new Bomb(), false, false, false) == null,
                "Ordinary bombs do not kill an offering outside the flame");
        check(BlastAutoSacrifice.chooseAction(hero, passable, PathFinder.distance, false)
                        == BlastAutoSacrifice.Action.QUEUED && hero.curAction.dst == DOOR,
                "Take the first step while the pursuer is close enough");
        hero.pos = hero.curAction.dst;
        hero.spendAndNext(1f / hero.speed());
        hero.curAction = null;
        PathFinder.buildDistanceMap(hero.pos, passable);
        float beforeWait = hero.cooldown();
        check(BlastAutoSacrifice.chooseAction(hero, passable, PathFinder.distance, false)
                        == BlastAutoSacrifice.Action.WAIT && hero.curAction == null
                            && hero.cooldown() == beforeWait + Actor.TICK,
                "A fast hero waits a full game tick before getting too far ahead");

        hero.fieldOfView[enemy.pos] = false;
        enemy.clearEnemy();
        Guard other = new Guard();
        other.pos = flame + WIDTH;
        Level.set(other.pos, Terrain.EMPTY, level);
        hero.fieldOfView[other.pos] = true;
        other.aggro(hero);
        level.mobs.add(other);
        check(BlastAutoSacrifice.chooseAction(hero, passable, PathFinder.distance, false)
                        == BlastAutoSacrifice.Action.WAIT && hero.curAction == null,
                "Wait for the same pursuer through a brief loss of sight and aggro");
        level.mobs.remove(other);
        passable[enemy.pos] = true;
        enemy.pos = START;
        enemy.aggro(hero);
        hero.fieldOfView[enemy.pos] = true;
        passable[enemy.pos] = false;
        PathFinder.buildDistanceMap(hero.pos, passable);
        check(BlastAutoSacrifice.chooseAction(hero, passable, PathFinder.distance, false)
                        == BlastAutoSacrifice.Action.QUEUED && hero.curAction.dst == START + 2,
                "Resume leading when the same enemy closes the gap");
        check(BlastAutoSacrifice.chooseAction(hero, passable, PathFinder.distance, true)
                        == BlastAutoSacrifice.Action.PATROL
                        && BlastAutoSacrifice.patrol(hero, passable, PathFinder.distance, true)
                            == BlastAutoSacrifice.Action.WAIT && spawnAttempts[0] == 1,
                "A movement cycle gives the enemy time to reach the hero");

        enemy.pos = flame - 1;
        hero.fieldOfView[enemy.pos] = true;
        check(BlastAutoPlay.isAutoAttackExcluded(enemy), "Wait for the flame to mark the offering");
        Buff.affect(enemy, SacrificialFire.Marked.class);
        check(!BlastAutoPlay.isAutoAttackExcluded(enemy), "A marked offering can be killed at the altar");
        Actor.remove(enemy);
        level.mobs.remove(enemy);
        fire.fullyClear();
        Dungeon.depth = 8;
        hero.pos = TREASURE;
        check(!BlastAutoPlay.chooseAction(hero) && hero.curAction instanceof HeroAction.LvlTransition
                        && hero.curAction.dst == TREASURE,
                "Automatic descent resumes after the sacrifice");
        BlastSettings.setAutoClear(false);
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        new Game(null, null);
        Game.version = "test";
        HashMap<String, Object> preferences = new HashMap<>();
        preferences.put("blast_test_auto_play", true);
        GameSettings.set((Preferences) Proxy.newProxyInstance(Preferences.class.getClassLoader(),
                new Class<?>[] {Preferences.class}, (proxy, method, params) -> {
                    if (method.getName().startsWith("put")) {
                        preferences.put((String) params[0], params[1]);
                        return proxy;
                    }
                    if (method.getName().equals("flush")) return null;
                    return preferences.getOrDefault(params[0], params[1]);
                }));
        Dungeon.depth = 24;
        Notes.reset();
        requiredChasmKey();
        unseenChasmKey();
        vaultForecastRays();
        vaultRewardOrder();
        vaultRewardBeforeExit();
        vaultOpenedChest();
        vaultQuestPickupWhenFull();
        permanentPurification();
        trappedChest();
        trapRoomStillNeedsLevitation();
        freeTrapRoomCrossing();
        flight(new TrapsRoom(), false);
        flight(new SecretChestChasmRoom(), true);
        eternalFire();
        summoning();
        lootedRoomTrapClearing();
        lootedSentryExploration();
        vault();
        pausedVaultInteraction();
        retainedGoalWaitsForLaser();
        directVaultSentries();
        lightTorch();
        crystalRetreat();
        roseGhostSwap();
        returnCorpseDust();
        sacrificePreservesOfferings();
        System.out.println("BlastAutoRoomVisionTest passed");
    }
}
