package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ConfusionGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.CorrosiveGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ToxicGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Fire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Freezing;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.BlobImmunity;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfPurity;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Stylus;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose.GhostHero;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.food.MeatPie;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfFrost;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.brews.AquaBrew;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.ForceCube;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.HeavyBoomerang;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.Dart;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.darts.TippedDart;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MagesStaff;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfCorrosion;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.AlarmTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.BlazingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.BurningTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ChillingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ConfusionTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.CorrosionTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.CursingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.DisarmingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.DisintegrationTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.DistortionTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ExplosiveTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.FlashingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.FlockTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.FrostTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GatewayTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GeyserTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GnollRockfallTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GrimTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GrippingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.GuardianTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.OozeTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.PitfallTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.PoisonDartTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.RockfallTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ShockingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.StormTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.SummoningTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.TeleportationTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.TenguDartTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.ToxicTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.WarpingTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.WeakeningTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.WornDartTrap;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.watabou.utils.PathFinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.function.Predicate;

/** Safely trigger supported traps using ordinary inventory throws. */
final class BlastAutoTrapClearer {
    private static final int MAX_THROW_DISTANCE = 8;
    private static final int GAS_MIN_DISTANCE = 2;
    private static final int CORROSION_MIN_DISTANCE = 4;
    private static final int GAS_ESCAPE_DISTANCE = 4;
    private static final int MAX_ESCAPE_STEPS = 8;
    private static final int LOG_REPEAT_INTERVAL = 10;
    private static String lastRejection;
    private static int repeatedRejections;
    private static int gasOrigin = -1;
    private static Class<? extends Blob> gasType;
    private static int heldDoor = -1;
    private static int heldDoorTrap = -1;

    enum Action { NONE, MOVE, THROW, DRINK }

    private BlastAutoTrapClearer() {}

    static void reset() {
        lastRejection = null;
        repeatedRejections = 0;
        gasOrigin = -1;
        gasType = null;
        heldDoor = -1;
        heldDoorTrap = -1;
    }

    /** Prevent automatic pickup from undoing a door-opening throw mid-clearance. */
    static boolean holdingDoorOpen(int cell) {
        if (cell != heldDoor) return false;
        Level level = Dungeon.level;
        Trap trap = level.insideMap(heldDoorTrap) ? level.traps.get(heldDoorTrap) : null;
        if (trap == null || !trap.active || level.map[cell] != Terrain.OPEN_DOOR
                || level.heaps.get(cell) == null) {
            heldDoor = -1;
            heldDoorTrap = -1;
            return false;
        }
        return true;
    }

    /** A rejected trap is logged only when near the hero; suppress repeated reasons. */
    private static void logRejection(Hero hero, Trap trap, String reason) {
        if (!BlastSettings.debugLog() || trap == null
                || Dungeon.level.distance(hero.pos, trap.pos) > MAX_THROW_DISTANCE) return;
        String key = trap.pos + ":" + trap.getClass().getName() + ":" + reason;
        if (key.equals(lastRejection)) {
            if (++repeatedRejections < LOG_REPEAT_INTERVAL) return;
            repeatedRejections = 0;
        } else {
            lastRejection = key;
            repeatedRejections = 0;
        }
        BlastLog.debug("auto-trap pos=" + hero.pos + " trap="
                + trap.getClass().getSimpleName() + "@" + trap.pos
                + " hidden=" + !trap.visible + " status=" + reason);
    }

    /** Minimum throwing distances based on each trap's effect. */
    static int minimumThrowDistance(Trap trap) {
        Class<?> type = trap.getClass();
        if (type == CursingTrap.class || type == WeakeningTrap.class
                || type == DisarmingTrap.class) return 1;
        // Alarm alerts the floor without directly damaging or moving characters.
        if (type == AlarmTrap.class) return 2;
        // Both summoning effects place mobs on the eight adjacent cells.
        if (type == SummoningTrap.class || type == DistortionTrap.class) return 3;
        // Rockfall affects the entire containing room, checked separately at each stand.
        if (type == RockfallTrap.class) return 3;
        if (type == TeleportationTrap.class || type == WarpingTrap.class
                || type == GeyserTrap.class) return 2;
        if (type == ShockingTrap.class || type == FlockTrap.class) return 3;
        // Storm seeds electricity two steps from the trap; keep an extra tile of clearance.
        if (type == StormTrap.class) return 4;
        // Guardian traps summon hostile statues and alert mobs, but have no impact radius.
        if (type == GuardianTrap.class) return 1;
        // Ooze is applied to the trap and eight adjoining cells, without a lingering blob.
        if (type == OozeTrap.class || type == ChillingTrap.class) return 2;
        // A pitfall drops characters on the trap and its eight neighbors.
        if (type == PitfallTrap.class) return 2;
        // Frost seeds freezing blobs as far as two connected floor cells from the trap.
        // A three-cell stand-off keeps the hero outside the initial frost area.
        if (type == FrostTrap.class) return 3;
        // Flames cover one neighboring cell or two reachable path steps.
        if (type == BurningTrap.class) return 2;
        if (type == BlazingTrap.class) return 3;
        if (type == ToxicTrap.class || type == ConfusionTrap.class) return GAS_MIN_DISTANCE;
        if (type == CorrosionTrap.class) return 3;
        if (type == ExplosiveTrap.class) return new Bomb().blastExplosionRange() + 1;
        // These native traps select the closest line-of-fire character.
        if (aimedTrap(trap)) return 2;
        return -1;
    }

    /** Persistent, destructive or boss-specific effects need non-activating removal. */
    static boolean requiresAqua(Trap trap) {
        Class<?> type = trap.getClass();
        return type == FlashingTrap.class || type == GrippingTrap.class
                || type == GatewayTrap.class
                || type == GnollRockfallTrap.class || type == TenguDartTrap.class;
    }

    /** Prefer non-activating removal of especially disruptive single-use traps too. */
    static boolean preferAqua(Trap trap) {
        Class<?> type = trap.getClass();
        return requiresAqua(trap) || type == ExplosiveTrap.class || type == RockfallTrap.class
                || type == SummoningTrap.class || type == DistortionTrap.class;
    }

    private static boolean aimedTrap(Trap trap) {
        Class<?> type = trap.getClass();
        return type == WornDartTrap.class || type == PoisonDartTrap.class
                || type == DisintegrationTrap.class || type == GrimTrap.class;
    }

    /**
     * Closest-character prediction. An equally close hero or protected character
     * always vetoes the throw, independent of Actor.chars() iteration order.
     */
    static final class AimedTargets {
        private float closest = Float.POSITIVE_INFINITY;
        private boolean allClosestHostile;

        void consider(float distance, boolean hostile) {
            if (Float.isNaN(distance) || distance < 0) {
                throw new IllegalArgumentException("Invalid aimed trap target distance");
            }
            if (distance < closest) {
                closest = distance;
                allClosestHostile = hostile;
            } else if (distance == closest && !hostile) {
                allClosestHostile = false;
            }
        }

        boolean safeToFire(float range, float heroDistance) {
            if (Float.isNaN(range) || range <= 0 || Float.isNaN(heroDistance)
                    || heroDistance < 0) {
                throw new IllegalArgumentException("Invalid aimed trap range");
            }
            return allClosestHostile && closest <= range && heroDistance > closest;
        }
    }

    /** Predict targets from native trueDistance, invisibility and projectile rules. */
    private static AimedTargets predictAimedTargets(Hero hero, Level level, int trapCell) {
        float range = Math.max(6, level.viewDistance) + 0.5f;
        AimedTargets targets = new AimedTargets();
        for (Char character : Actor.chars()) {
            if (character == hero || !character.isAlive()
                    || !level.insideMap(character.pos)) continue;
            if (new Ballistica(trapCell, character.pos, Ballistica.PROJECTILE).collisionPos
                    != character.pos) continue;
            float distance = level.trueDistance(trapCell, character.pos);
            if (character.invisible > 0) distance = Math.max(distance, range);
            boolean hostile = character instanceof Mob
                    && character.alignment == Char.Alignment.ENEMY;
            if (hostile) {
                Mob mob = (Mob) character;
                hostile = hero.fieldOfView[mob.pos] && mob.invisible == 0
                        && !BlastAutoPlay.isAutoAttackExcluded(mob)
                        && !BlastAutoPlay.ignored(mob)
                        && !hero.isCharmedBy(mob)
                        && !mob.isInvulnerable(Hero.class);
            }
            targets.consider(distance, hostile);
        }
        return targets;
    }

    private static boolean safeAimedStand(Hero hero, Level level, int trapCell,
                                          int stand, AimedTargets targets) {
        if (targets == null) return true;
        float range = Math.max(6, level.viewDistance) + 0.5f;
        float heroDistance = Float.POSITIVE_INFINITY;
        if (new Ballistica(trapCell, stand, Ballistica.PROJECTILE).collisionPos == stand) {
            heroDistance = level.trueDistance(trapCell, stand);
            if (hero.invisible > 0) heroDistance = Math.max(heroDistance, range);
        }
        return targets.safeToFire(range, heroDistance);
    }

    private static Class<? extends Blob> spreadingGas(Trap trap) {
        Class<?> type = trap.getClass();
        if (type == ToxicTrap.class) return ToxicGas.class;
        if (type == ConfusionTrap.class) return ConfusionGas.class;
        if (type == CorrosionTrap.class) return CorrosiveGas.class;
        return null;
    }

    private static boolean safeToActivate(Hero hero, Level level, Trap trap) {
        if (trap.getClass() == PitfallTrap.class) return safePitfall(hero, level, trap.pos);
        Class<?> type = trap.getClass();
        if (type == RockfallTrap.class) {
            for (Char character : Actor.chars()) {
                if (character != hero && character.isAlive()
                        && character.alignment != Char.Alignment.ENEMY
                        && rockfallHits(level, trap.pos, character.pos)) return false;
            }
        }
        int spawnRadius = type == FlockTrap.class ? 2
                : type == SummoningTrap.class || type == DistortionTrap.class ? 1 : 0;
        if (spawnRadius == 0) return true;
        // Spawned mobs may immediately press even hidden adjacent traps.
        for (Trap nearby : level.traps.valueList()) {
            if (nearby != trap && nearby.active && level.distance(nearby.pos, trap.pos) <= spawnRadius) {
                return false;
            }
        }
        if (type != FlockTrap.class) {
            for (int offset : PathFinder.NEIGHBOURS8) {
                int cell = trap.pos + offset;
                if (level.insideMap(cell) && level.plants.get(cell) != null) return false;
            }
        }
        return true;
    }

    private static boolean safeExplosion(Hero hero, Level level, int cell) {
        Heap landing = level.heaps.get(cell);
        if (landing != null && landing.type != Heap.Type.HEAP) return false;

        // ExplosiveTrap uses the ordinary Bomb, including Blast's radius upgrades.
        boolean[] blast = new Bomb().blastWarningCells(cell);
        boolean demolition = BlastSettings.testDemolition();
        for (Heap heap : level.heaps.valueList()) {
            if (blast[heap.pos] && BlastAutoBarricade.risksLoot(heap, demolition)) return false;
        }
        for (Char character : Actor.chars()) {
            if (character == hero || !character.isAlive() || !level.insideMap(character.pos)
                    || !blast[character.pos]) continue;
            if (character.alignment != Char.Alignment.ENEMY
                    || (character instanceof Mob
                        && BlastAutoPlay.isAutoAttackExcluded((Mob) character))) return false;
        }
        return true;
    }

    private static boolean safePitfall(Hero hero, Level level, int trapCell) {
        for (int offset : PathFinder.NEIGHBOURS9) {
            int cell = trapCell + offset;
            if (!level.insideMap(cell) || (level.solid[cell] && !level.passable[cell])) continue;
            Char character = Actor.findChar(cell);
            if (character != null && character != hero && !character.flying
                    && character.alignment != Char.Alignment.ENEMY
                    && !(character.alignment == Char.Alignment.NEUTRAL
                            && Char.hasProp(character, Char.Property.IMMOVABLE))) return false;
            Heap heap = level.heaps.get(cell);
            if (heap != null && heap.type != Heap.Type.FOR_SALE
                    && heap.type != Heap.Type.LOCKED_CHEST && heap.type != Heap.Type.CRYSTAL_CHEST
                    && !(cell == heldDoor && trapCell == heldDoorTrap)) return false;
        }
        return true;
    }

    private static boolean standSafeForEffect(Level level, Trap trap, int stand) {
        if (trap == null) return true;
        if (electricTrap(trap) && level.water[stand]) return false;
        return trap.getClass() != RockfallTrap.class || !rockfallHits(level, trap.pos, stand);
    }

    /** Room-wide native Rockfall includes the door tiles on the room boundary. */
    private static boolean rockfallHits(Level level, int trapCell, int cell) {
        Room room = level instanceof RegularLevel ? ((RegularLevel) level).room(trapCell) : null;
        return rockfallHits(level, trapCell, cell, room);
    }

    private static boolean rockfallHits(Level level, int trapCell, int cell, Room room) {
        if (!level.insideMap(cell)) return false;
        // A closed door becomes non-solid as soon as the hero steps onto it.
        // Evaluate that future standing position, not the current terrain flags.
        if (level.solid[cell] && level.map[cell] != Terrain.DOOR) return false;
        if (room == null) return level.distance(trapCell, cell) <= 2;
        return withinRockfallRoom(cell % level.width(), cell / level.width(),
                room.left, room.top, room.right, room.bottom);
    }

    private static boolean[] rockfallApproach(Hero hero, Level level, int trapCell, boolean[] safe) {
        for (Char character : Actor.chars()) {
            if (!(character instanceof GhostHero) || !character.isAlive()
                    || character.alignment != Char.Alignment.ALLY) continue;
            // A rose ghost follows the hero. Going through the affected room to reach
            // a safe stand can bring the ghost into the room and cancel the throw.
            Room room = level instanceof RegularLevel ? ((RegularLevel) level).room(trapCell) : null;
            boolean[] approach = safe.clone();
            for (int cell = 0; cell < approach.length; cell++) {
                if (cell != hero.pos && approach[cell] && rockfallHits(level, trapCell, cell, room)) {
                    approach[cell] = false;
                }
            }
            return approach;
        }
        return safe;
    }

    static boolean withinRockfallRoom(int x, int y, int left, int top, int right, int bottom) {
        return x >= left && x <= right && y >= top && y <= bottom;
    }

    private static boolean electricTrap(Trap trap) {
        return trap.getClass() == ShockingTrap.class || trap.getClass() == StormTrap.class;
    }

    private static boolean fireTrap(Trap trap) {
        return trap.getClass() == BurningTrap.class || trap.getClass() == BlazingTrap.class;
    }

    /** Reuse the native wand zap, including a staff's imbued wand. */
    private static WandOfCorrosion readyCorrosionWand(Hero hero) {
        if (hero.belongings.weapon() instanceof MagesStaff) {
            Wand staff = ((MagesStaff) hero.belongings.weapon()).blastAutoPlayWand();
            if (staff instanceof WandOfCorrosion && staff.blastAutoCanZap(hero)) {
                return (WandOfCorrosion) staff;
            }
        }
        if (!hero.belongings.lostInventory()) {
            for (Item item : hero.belongings) {
                if (item instanceof WandOfCorrosion
                        && ((WandOfCorrosion) item).blastAutoCanZap(hero)) {
                    return (WandOfCorrosion) item;
                }
            }
        }
        return null;
    }

    private static boolean corrosionSafeForTrap(Hero hero, Level level, int trapCell) {
        if (Blob.volumeAt(hero.pos, CorrosiveGas.class) > 0
                || Blob.volumeAt(trapCell, CorrosiveGas.class) > 0) return false;
        // The cloud spreads over time; keep it away from protected characters.
        for (Char character : Actor.chars()) {
            if (character != hero && character.isAlive()
                    && character.alignment != Char.Alignment.ENEMY
                    && level.distance(trapCell, character.pos) <= 6) return false;
        }
        return true;
    }

    /** Both revealed and secret terrain can activate a trap when an item lands. */
    static boolean canTrigger(Trap trap, int terrain) {
        return trap.active && trap.disarmedByActivation
                && minimumThrowDistance(trap) >= 0
                && (terrain == Terrain.TRAP || terrain == Terrain.SECRET_TRAP);
    }

    /** Aqua Brew converts trap terrain to water without pressing the trap. */
    static boolean canDouse(Trap trap, int terrain) {
        return trap.active && (terrain == Terrain.TRAP || terrain == Terrain.SECRET_TRAP);
    }

    /** Shared landing planner also covers ordinary non-special-room traps. */
    private static Action douseWithAqua(Hero hero, boolean[] safe, int[] distances,
                                       Predicate<Trap> targets, boolean[] looted,
                                       Iterable<Trap> traps, AquaBrew aqua,
                                       Blob[] hazards, boolean[] barriers) {
        if (aqua == null || aqua.quantity() <= 0) return Action.NONE;
        BlastAutoAqua.Action action = BlastAutoAqua.chooseAction(
                hero, safe, distances, null, -1, hazards, barriers, false,
                targets, looted, traps, aqua);
        if (action == BlastAutoAqua.Action.MOVE) return Action.MOVE;
        if (action == BlastAutoAqua.Action.THROW) return Action.THROW;
        return Action.NONE;
    }

    /** Return a preferred corridor approach; zero allows an off-axis stand. */
    static int reachableSide(int cell, int width, boolean[] solid, boolean[] passable,
                             boolean[] pit, boolean[] safe, boolean[] visited,
                             boolean[] mapped, boolean[] visible, int[] distances) {
        if (width < 3 || solid.length != passable.length || passable.length != pit.length
                || pit.length != safe.length || safe.length != visited.length
                || visited.length != mapped.length || mapped.length != visible.length
                || visible.length != distances.length || solid.length % width != 0
                || cell <= width || cell >= solid.length - width
                || cell % width == 0 || cell % width == width - 1) {
            throw new IllegalArgumentException("Invalid trap corridor map");
        }
        // Exactly two walkable cardinal openings also includes L-shaped corridors.
        // The other two sides must be walls, not unseen pits or other hazards.
        int first = -1;
        int second = -1;
        for (int offset : new int[] {-width, 1, width, -1}) {
            int adjacent = cell + offset;
            if (passable[adjacent] && !pit[adjacent]) {
                if (first < 0) first = adjacent;
                else if (second < 0) second = adjacent;
                else return 0;
            } else if (!solid[adjacent]) {
                return 0;
            }
        }
        return second < 0 ? 0 : separatedSide(first, second, cell, passable, pit,
                safe, visited, mapped, visible, distances);
    }

    private static int separatedSide(int first, int second, int trap,
                                     boolean[] passable, boolean[] pit, boolean[] safe,
                                     boolean[] visited, boolean[] mapped, boolean[] visible,
                                     int[] distances) {
        // The exit may be unexplored. Requiring it to be "safe" would make
        // a frontier corridor trap impossible to clear before discovering the exit.
        boolean firstKnown = visited[first] || mapped[first] || visible[first];
        boolean secondKnown = visited[second] || mapped[second] || visible[second];
        boolean firstReached = firstKnown && safe[first] && distances[first] != Integer.MAX_VALUE;
        boolean secondReached = secondKnown && safe[second] && distances[second] != Integer.MAX_VALUE;
        if (firstReached == secondReached) return 0;

        int approach = firstReached ? first : second;
        int exit = firstReached ? second : first;
        boolean exitKnown = firstReached ? secondKnown : firstKnown;
        if (!passable[exit] || pit[exit] || distances[exit] != Integer.MAX_VALUE
                || (exitKnown && !safe[exit])) return 0;
        return approach - trap;
    }

    /** Throw ordinary, reusable missiles before sacrificing gear or spare food. */
    static boolean safeTrapMissile(MissileWeapon missile) {
        if (missile == null) throw new IllegalArgumentException("Missing trap missile");
        // These projectiles explode, return without landing, or carry special effects.
        // Upgraded, enchanted, or cursed ammunition is reserved for combat.
        return missile.quantity() > 0 && !missile.spawnedForEffect
                && !(missile instanceof ForceCube)
                && !(missile instanceof HeavyBoomerang)
                && !(missile instanceof TippedDart)
                && missile.trueLevel() == 0 && !missile.cursed
                && !missile.hasGoodEnchant() && !missile.hasCurseEnchant();
    }

    /** Prefer an ordinary dart, then inexpensive missiles, spare gear, and spare food. */
    static Item chooseThrowItem(Iterable<Item> inventory, Predicate<Item> equipped) {
        if (inventory == null || equipped == null) {
            throw new IllegalArgumentException("Inventory and equipment policy are required");
        }
        MissileWeapon missile = null;
        Item spareGear = null;
        Ring spareRing = null;
        ArrayList<Food> foods = new ArrayList<>();
        for (Item item : inventory) {
            if (item.quantity() <= 0 || item.unique || equipped.test(item)) continue;
            if (item instanceof MissileWeapon) {
                MissileWeapon candidate = (MissileWeapon) item;
                if (safeTrapMissile(candidate)
                        && (missile == null
                            || (candidate.getClass() == Dart.class
                                && missile.getClass() != Dart.class)
                            || (candidate.getClass() != Dart.class
                                && missile.getClass() != Dart.class
                                && candidate.tier < missile.tier))) {
                    missile = candidate;
                }
            } else if (item instanceof Weapon || item instanceof Armor) {
                if (spareGear == null) spareGear = item;
            } else if (item instanceof Ring) {
                if (spareRing == null || item.trueLevel() < spareRing.trueLevel()) spareRing = (Ring) item;
            } else if (item instanceof Food && !(item instanceof MeatPie)) {
                foods.add((Food) item);
            }
        }
        return missile != null ? missile
                : spareGear != null ? spareGear
                : spareRing != null ? spareRing : BlastAutoFood.mostAbundant(foods);
    }

    /** Ordinary melee weapons, armor and rings survive the native heap explosion. */
    static Item chooseExplosiveThrowItem(Iterable<Item> inventory, Predicate<Item> reserved) {
        Item spare = null;
        Ring spareRing = null;
        int lowestTier = Integer.MAX_VALUE;
        for (Item item : inventory) {
            if (!(item instanceof MeleeWeapon || item instanceof Armor || item instanceof Ring)
                    || item.quantity() <= 0 || item.unique || item.trueLevel() > 0
                    || BlastAutoEquipment.isProtectedEquipment(item) || reserved.test(item)) continue;
            if (item instanceof Ring) {
                if (spareRing == null || item.trueLevel() < spareRing.trueLevel()) spareRing = (Ring) item;
                continue;
            }
            int tier = item instanceof Armor ? ((Armor) item).tier : ((MeleeWeapon) item).tier;
            if (tier < lowestTier) {
                spare = item;
                lowestTier = tier;
            }
        }
        return spare != null ? spare : spareRing;
    }

    /** Toxic gas does not damage these items. Only use them for a direct trap throw. */
    static Item chooseToxicThrowItem(Iterable<Item> inventory, Predicate<Item> equipped) {
        Item artifact = null;
        Item waterskin = null;
        for (Item item : inventory) {
            if (item.quantity() <= 0 || equipped.test(item)) continue;
            if (item instanceof Stylus) return item;
            if (item instanceof Artifact && !item.unique && artifact == null) artifact = item;
            if (item instanceof Waterskin) waterskin = item;
        }
        return artifact != null ? artifact : waterskin;
    }

    /** Cold traps do not destroy the waterskin. Preserve meal ingredients and equipment. */
    static boolean coldTrap(Trap trap) {
        return trap != null && (trap.getClass() == ChillingTrap.class
                || trap.getClass() == FrostTrap.class);
    }

    static Item chooseColdThrowItem(Trap trap, Waterskin skin, Predicate<Item> reserved) {
        return coldTrap(trap) && skin != null && skin.quantity() > 0
                && !reserved.test(skin) ? skin : null;
    }

    /** The disarmed native trap persists in the level, including across save/reload. */
    static boolean recoverTrapItem(Trap trap, Item item) {
        if (trap == null || trap.active) return false;
        return (trap.getClass() == ToxicTrap.class
                    && (item instanceof Artifact || item instanceof Waterskin))
                || (coldTrap(trap) && item instanceof Waterskin);
    }

    // Actor and test callers each own scratch storage. No search result survives a call.
    private static final ThreadLocal<GasSearch> gasSearch = ThreadLocal.withInitial(GasSearch::new);

    private static final class GasSearch {
        private static final int SIDE = 2 * MAX_ESCAPE_STEPS + 1;
        final int[] firstSteps = new int[SIDE * SIDE];
        final int[] routeSteps = new int[SIDE * SIDE];
        final int[] queue = new int[SIDE * SIDE];

        GasSearch() {
            Arrays.fill(firstSteps, -1);
        }
    }

    /** Find a route around corners without stepping closer to the gas. */
    static int gasEscapeStep(int trapCell, int origin, int width,
                               boolean[] safe, int minimumDistance) {
        if (width < 3 || safe == null || safe.length % width != 0
                || trapCell < 0 || trapCell >= safe.length
                || origin < 0 || origin >= safe.length || !safe[origin]
                || minimumDistance < 1) {
            throw new IllegalArgumentException("Invalid gas escape map");
        }
        int originDistance = gridDistance(origin, trapCell, width);
        GasSearch search = gasSearch.get();
        int[] firstSteps = search.firstSteps;
        int[] routeSteps = search.routeSteps;
        int[] queue = search.queue;
        int left = origin % width - MAX_ESCAPE_STEPS;
        int top = origin / width - MAX_ESCAPE_STEPS;
        int side = GasSearch.SIDE;
        int start = MAX_ESCAPE_STEPS * side + MAX_ESCAPE_STEPS;
        int head = 0;
        int tail = 1;
        queue[0] = start;
        firstSteps[start] = origin;
        routeSteps[start] = 0;
        try {
            while (head < tail) {
                int local = queue[head++];
                int x = left + local % side;
                int y = top + local / side;
                int cell = x + y * width;
                int distance = gridDistance(cell, trapCell, width);
                // Breadth-first search gives the shortest escape; no full-floor scan.
                if (distance >= minimumDistance && distance > originDistance) {
                    return firstSteps[local];
                }
                if (routeSteps[local] >= MAX_ESCAPE_STEPS) continue;
                for (int dy = -1; dy <= 1; dy++) {
                    int nextY = y + dy;
                    if (nextY < 0 || nextY >= safe.length / width) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nextX = x + dx;
                        if ((dx == 0 && dy == 0) || nextX < 0 || nextX >= width) continue;
                        int next = nextX + nextY * width;
                        int nextLocal = local + dx + dy * side;
                        if (!safe[next] || firstSteps[nextLocal] >= 0
                                || gridDistance(next, trapCell, width) < originDistance
                                || (dx != 0 && dy != 0 && !safe[cell + dx]
                                        && !safe[cell + dy * width])) continue;
                        firstSteps[nextLocal] = cell == origin ? next : firstSteps[local];
                        routeSteps[nextLocal] = routeSteps[local] + 1;
                        queue[tail++] = nextLocal;
                    }
                }
            }
            return -1;
        } finally {
            // Clear only visited cells, including when a route is found early.
            for (int i = 0; i < tail; i++) firstSteps[queue[i]] = -1;
        }
    }

    private static int gridDistance(int a, int b, int width) {
        return Math.max(Math.abs(a % width - b % width),
                Math.abs(a / width - b / width));
    }

    private static boolean hasGasRetreat(Level level, int trapCell, int stand,
                                           boolean[] safe) {
        int distance = level.distance(stand, trapCell);
        return distance >= MAX_THROW_DISTANCE
                || gasEscapeStep(trapCell, stand, level.width(), safe,
                        Math.max(GAS_ESCAPE_DISTANCE, distance + 1)) >= 0;
    }

    private static boolean throwReaches(Level level, Hero hero, Trap trap, int stand, int target) {
        Ballistica shot = new Ballistica(stand, target, Ballistica.PROJECTILE);
        if (shot.collisionPos == target) return true;
        if (trap == null || trap.getClass() != ExplosiveTrap.class || shot.collisionPos != hero.pos) {
            return false;
        }
        // The hero can step backwards along the future projectile's path in a narrow corridor.
        for (int i = shot.dist; i < shot.path.size(); i++) {
            int cell = shot.path.get(i);
            if (level.solid[cell] || (!level.passable[cell] && !level.avoid[cell])) return false;
            if (cell == target) return true;
            if (cell != hero.pos && Actor.findChar(cell) != null) return false;
        }
        return false;
    }

    /** Find a reachable throwing cell with a true line of fire, even around a bend. */
    private static int nearbyStand(Level level, int trapCell, int target, int minimum,
                                   boolean gas, Trap trap, boolean[] safe, int[] distances,
                                   Hero hero, AimedTargets aimed) {
        int width = level.width();
        int centerX = trapCell % width;
        int centerY = trapCell / width;
        int best = -1;
        int shortest = Integer.MAX_VALUE;
        for (int dy = -MAX_THROW_DISTANCE; dy <= MAX_THROW_DISTANCE; dy++) {
            int y = centerY + dy;
            if (y < 1 || y >= level.length() / width - 1) continue;
            for (int dx = -MAX_THROW_DISTANCE; dx <= MAX_THROW_DISTANCE; dx++) {
                int x = centerX + dx;
                if (x < 1 || x >= width - 1) continue;
                int stand = x + y * width;
                if (level.distance(stand, trapCell) < minimum
                        || !level.passable[stand] || !safe[stand]
                        || distances[stand] == Integer.MAX_VALUE || distances[stand] >= shortest
                        || (target != trapCell && stand == target)) continue;
                if (!throwReaches(level, hero, trap, stand, target)
                        || !standSafeForEffect(level, trap, stand)
                        || !safeAimedStand(hero, level, trapCell, stand, aimed)
                        || (gas && !hasGasRetreat(level, trapCell, stand, safe))) {
                    continue;
                }
                best = stand;
                shortest = distances[stand];
            }
        }
        return best;
    }

    private static int throwingStand(Level level, int trapCell, int side, int minimum,
                                     boolean gas, Trap trap, boolean[] safe, int[] distances,
                                     Hero hero, AimedTargets aimed) {
        int best = -1;
        int shortest = Integer.MAX_VALUE;
        for (int steps = 1; steps <= MAX_THROW_DISTANCE; steps++) {
            int stand = trapCell + side * steps;
            if (!level.insideMap(stand) || !level.passable[stand] || !safe[stand]) break;
            if (steps < minimum || distances[stand] == Integer.MAX_VALUE
                    || distances[stand] >= shortest
                    || !standSafeForEffect(level, trap, stand)
                    || !safeAimedStand(hero, level, trapCell, stand, aimed)
                    || (gas && !hasGasRetreat(level, trapCell, stand, safe))) continue;
            // Terrain and characters may stop an item before it presses the trap.
            if (!throwReaches(level, hero, trap, stand, trapCell)) {
                continue;
            }
            best = stand;
            shortest = distances[stand];
        }
        return best >= 0 ? best
                : nearbyStand(level, trapCell, trapCell, minimum, gas, trap, safe, distances,
                        hero, aimed);
    }

    /** A thrown item lands on the closed door and keeps it open as a floor heap. */
    private static int doorStand(Level level, int trapCell, int side, int minimum,
                                 boolean[] safe, int[] distances) {
        int door = -1;
        for (int steps = 1; steps <= MAX_THROW_DISTANCE; steps++) {
            int cell = trapCell + side * steps;
            if (!level.insideMap(cell)) break;
            if (level.map[cell] == Terrain.DOOR) {
                door = cell;
                break;
            }
            if (!level.passable[cell] || !safe[cell]) break;
        }
        if (door < 0) return -1;

        int best = -1;
        int shortest = Integer.MAX_VALUE;
        for (int steps = minimum; steps <= MAX_THROW_DISTANCE; steps++) {
            int stand = trapCell + side * steps;
            if (!level.insideMap(stand)) break;
            if (stand == door) continue;
            if (!level.passable[stand] || !safe[stand]) break;
            if (level.map[stand] == Terrain.DOOR
                    || distances[stand] == Integer.MAX_VALUE || distances[stand] >= shortest) continue;
            if (new Ballistica(stand, door, Ballistica.PROJECTILE).collisionPos != door) {
                continue;
            }
            best = stand;
            shortest = distances[stand];
        }
        return best >= 0 ? best
                : nearbyStand(level, trapCell, door, minimum, false, null, safe, distances,
                        Dungeon.hero, null);
    }

    /**
     * Native Ballistica exposes the entire ray, including cells after a collision.
     * Test the same ray with just the chosen door treated as open; never mutate the level.
     */
    static boolean reachesThroughDoor(Iterable<Integer> path, int target, int door,
                                      java.util.function.IntPredicate blocked) {
        boolean throughDoor = false;
        boolean source = true;
        for (int cell : path) {
            if (source) {
                source = false;
                continue;
            }
            if (blocked.test(cell)) return false;
            if (cell == door) throughDoor = true;
            if (cell == target) return throughDoor;
        }
        return false;
    }

    private static int rockfallDoorStand(Level level, Trap trap, int door,
                                         boolean[] safe, int[] distances) {
        int width = level.width();
        int x = trap.pos % width, y = trap.pos / width;
        int best = -1, shortest = Integer.MAX_VALUE;
        for (int row = Math.max(1, y - MAX_THROW_DISTANCE);
                row <= Math.min(level.height() - 2, y + MAX_THROW_DISTANCE); row++) {
            for (int col = Math.max(1, x - MAX_THROW_DISTANCE);
                    col <= Math.min(width - 2, x + MAX_THROW_DISTANCE); col++) {
                int stand = col + row * width;
                if (stand == door || !safe[stand] || !level.passable[stand]
                        || level.solid[stand] || distances[stand] >= shortest
                        || level.distance(stand, trap.pos) < minimumThrowDistance(trap)
                        || !standSafeForEffect(level, trap, stand)) continue;
                if (new Ballistica(stand, door, Ballistica.PROJECTILE).collisionPos != door) continue;
                if (!reachesThroughDoor(new Ballistica(stand, trap.pos, Ballistica.PROJECTILE).path,
                        trap.pos, door, cell -> Actor.findChar(cell) != null
                                || (cell != door && (level.solid[cell]
                                    || (!level.passable[cell] && !level.avoid[cell]))))) continue;
                best = stand;
                shortest = distances[stand];
            }
        }
        return best;
    }

    /**
     * Prepare a door-side throw even when corridor detection returns no preferred side.
     * The item holds the door open so later projectiles can reach the near-door trap.
     */
    private static int[] doorPreparation(Level level, Trap trap,
                                         boolean[] safe, int[] distances) {
        int trapCell = trap.pos;
        int[] directions = {-level.width(), 1, level.width(), -1};
        int bestStand = -1;
        int bestDoor = -1;
        for (int side : directions) {
            int door = closedDoor(level, trapCell, side);
            if (door < 0 || level.distance(door, trapCell) > 2) continue;
            int stand = trap.getClass() == RockfallTrap.class
                    ? rockfallDoorStand(level, trap, door, safe, distances)
                    : doorStand(level, trapCell, side, 1, safe, distances);
            if (stand >= 0 && (bestStand < 0
                    || distances[stand] < distances[bestStand])) {
                bestStand = stand;
                bestDoor = door;
            }
        }
        return new int[] {bestStand, bestDoor};
    }

    private static int closedDoor(Level level, int trapCell, int side) {
        for (int steps = 1; steps <= MAX_THROW_DISTANCE; steps++) {
            int cell = trapCell + side * steps;
            if (!level.insideMap(cell)) break;
            if (level.map[cell] == Terrain.DOOR) return cell;
            if (!level.passable[cell]) break;
        }
        return -1;
    }

    private static boolean gasNear(Level level, Blob gas, int cell) {
        if (gas.cur == null || gas.cur.length != level.length()) {
            throw new IllegalStateException("Invalid toxic gas state");
        }
        for (int offset : PathFinder.NEIGHBOURS9) {
            int adjacent = cell + offset;
            if (level.insideMap(adjacent) && gas.cur[adjacent] > 0) return true;
        }
        return false;
    }

    private static Blob activeTriggeredGas(Level level) {
        if (gasOrigin < 0) return null;
        if (gasType == null) throw new IllegalStateException("Gas origin without gas type");
        Blob gas = level.blobs.get(gasType);
        if (gas == null || gas.volume <= 0) {
            gasOrigin = -1;
            gasType = null;
            return null;
        }
        return gas;
    }

    /** Retreat before gas expands onto the hero's current tile. */
    static int gasRetreatStep(Hero hero, boolean[] safe) {
        long profileStart = BlastPerformance.start();
        try {
        Level level = Dungeon.level;
        Blob gas = activeTriggeredGas(level);
        if (gas == null || hero.rooted) return -1;
        int distance = level.distance(hero.pos, gasOrigin);
        if (distance >= MAX_THROW_DISTANCE && !gasNear(level, gas, hero.pos)) return -1;
        return gasEscapeStep(gasOrigin, hero.pos, level.width(), safe, distance + 1);
    } finally {
            BlastPerformance.end("gas-retreat", profileStart);
        }
    }

    /** Keep later auto-play tasks from immediately returning toward active gas. */
    static void avoidGasReturn(Hero hero, boolean[] safe) {
        Level level = Dungeon.level;
        if (activeTriggeredGas(level) == null) return;
        int minimumDistance = Math.min(MAX_THROW_DISTANCE,
                level.distance(hero.pos, gasOrigin));
        for (int cell = 0; cell < safe.length; cell++) {
            if (cell != hero.pos && level.distance(cell, gasOrigin) < minimumDistance) {
                safe[cell] = false;
            }
        }
    }

    /** Only traps whose native activation creates a Purity-immune blob. */
    static Class<? extends Blob> purityEffect(Trap trap) {
        if (coldTrap(trap)) return Freezing.class;
        if (fireTrap(trap)) return Fire.class;
        return spreadingGas(trap);
    }

    /** Only traps whose hero effects are fully covered by the active protections. */
    static boolean protectedTrap(Trap trap, boolean purified, boolean cleansed) {
        if (trap == null || !trap.active) return false;
        if (purified && (purityEffect(trap) != null || electricTrap(trap))) return true;
        Class<?> type = trap.getClass();
        return cleansed && (type == OozeTrap.class || type == WeakeningTrap.class
                || type == FlashingTrap.class || type == GrippingTrap.class);
    }

    /** Approach on ordinary safe terrain, drink next to the trap, then use native movement. */
    static Action choosePurityAction(Hero hero, boolean[] safe, int[] distances,
                                     Blob[] hazards, boolean[] barriers) {
        if (!BlastSettings.autoClear() || hero.rooted || hero.flying
                || hero.belongings.lostInventory()
                || hero.buff(BlastTestBuffs.Purity.class) != null) return Action.NONE;
        Level level = Dungeon.level;
        BlobImmunity immunity = hero.buff(BlobImmunity.class);
        PotionOfPurity purity = hero.belongings.getItem(PotionOfPurity.class);
        if ((immunity == null || immunity.cooldown() <= 2f)
                && (purity == null || purity.quantity() <= 0)) return Action.NONE;

        boolean[] looted = BlastAutoSpecialRooms.lootedRoomCells(level, hero, distances);
        int bestStand = -1;
        Trap bestTrap = null;
        int shortest = Integer.MAX_VALUE;
        for (Trap trap : level.traps.valueList()) {
            int cell = trap.pos;
            Class<? extends Blob> effect = purityEffect(trap);
            if (effect == null || !level.insideMap(cell) || !canTrigger(trap, level.map[cell])
                    || (looted != null && looted[cell])
                    || !(level.visited[cell] || level.mapped[cell] || hero.fieldOfView[cell])
                    || !(level.passable[cell] || level.avoid[cell]) || level.solid[cell]
                    || level.pit[cell] || barriers[cell] || Actor.findChar(cell) != null
                    || level.plants.get(cell) != null || BlastAutoPlay.attackWarningAt(cell)) continue;
            if (immunity != null && !hero.isImmune(effect)) continue;
            // Do not override unrelated hazards or a warning on the landing tile.
            boolean blocked = false;
            for (Blob hazard : hazards) {
                if (hazard == null) break;
                if (hazard.cur[cell] > 0
                        && !BlastAutoEnvironment.purityHazard(hazard.getClass())) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) continue;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int stand = cell + offset;
                if (!level.insideMap(stand) || !safe[stand] || distances[stand] >= shortest) continue;
                if (stand != hero.pos && !level.passable[stand]) continue;
                bestTrap = trap;
                bestStand = stand;
                shortest = distances[stand];
            }
        }
        if (bestTrap == null) return Action.NONE;
        if (bestStand != hero.pos) {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(bestStand, safe, distances));
            return Action.MOVE;
        }
        // Recheck the actual buff and its duration on the turn before stepping.
        if (immunity == null || immunity.cooldown() <= 2f) {
            if (purity == null || purity.quantity() <= 0) return Action.NONE;
            BlastLog.debug("auto-trap action=drink-purity trap=" + bestTrap.pos);
            purity.execute(hero, Potion.AC_DRINK);
            return Action.DRINK;
        }
        if (!hero.isImmune(purityEffect(bestTrap))) return Action.NONE;
        hero.curAction = new HeroAction.Move(bestTrap.pos);
        BlastLog.debug("auto-trap action=purity-step trap=" + bestTrap.pos);
        return Action.MOVE;
    }

    /** A last-resort ground step cannot deliberately trigger an instant-death or collapse trap. */
    static boolean lastResortTrap(Trap trap) {
        return trap != null && trap.active && trap.disarmedByActivation
                && !(trap instanceof GrimTrap || trap instanceof PitfallTrap
                        || trap instanceof TenguDartTrap || trap instanceof GnollRockfallTrap);
    }

    private static boolean crossingCell(Hero hero, Level level, int cell,
                                        Blob[] hazards, boolean[] barriers) {
        return level.insideMap(cell) && !level.solid[cell] && !level.pit[cell]
                && (level.passable[cell] || level.avoid[cell])
                && !barriers[cell] && !BlastAutoPlay.attackWarningAt(cell)
                && !BlastAutoEnvironment.hazardousAt(cell, hazards)
                && level.plants.get(cell) == null
                && (Actor.findChar(cell) == null || cell == hero.pos);
    }

    private static boolean landingCell(Hero hero, Level level, int cell,
                                       Blob[] hazards, boolean[] barriers) {
        Trap trap = level.traps.get(cell);
        return crossingCell(hero, level, cell, hazards, barriers)
                && level.passable[cell] && (trap == null || !trap.active);
    }

    /** Test whether the trapped route leads to currently inaccessible ground. */
    private static boolean opensBlockedGround(Hero hero, Level level, int trapCell,
                                               int[] distances, Blob[] hazards, boolean[] barriers,
                                               boolean[] seen, int[] queue) {
        Arrays.fill(seen, false);
        int head = 0, tail = 1;
        queue[0] = trapCell;
        seen[trapCell] = true;
        while (head < tail) {
            int cell = queue[head++];
            for (int offset : PathFinder.NEIGHBOURS8) {
                int next = cell + offset;
                if (!level.insideMap(next) || seen[next]
                        || !crossingCell(hero, level, next, hazards, barriers)) continue;
                seen[next] = true;
                if (landingCell(hero, level, next, hazards, barriers)) {
                    if (distances[next] == Integer.MAX_VALUE) return true;
                    continue;
                }
                Trap trap = level.traps.get(next);
                if (lastResortTrap(trap) && canDouse(trap, level.map[next])) queue[tail++] = next;
            }
        }
        return false;
    }

    /** Run only when ordinary exploration and safe route recovery are exhausted. */
    static Action chooseLastResortStep(Hero hero, boolean[] safe, int[] distances,
                                       Blob[] hazards, boolean[] barriers) {
        if (!BlastSettings.autoClear() || hero.rooted || hero.flying) return Action.NONE;
        Level level = Dungeon.level;
        int bestStand = -1, bestTrap = -1, shortest = Integer.MAX_VALUE;
        boolean[] seen = null;
        int[] queue = null;
        for (Trap trap : level.traps.valueList()) {
            int cell = trap.pos;
            if (!lastResortTrap(trap) || !canDouse(trap, level.map[cell])
                    || !(level.visited[cell] || level.mapped[cell] || hero.fieldOfView[cell])
                    || !crossingCell(hero, level, cell, hazards, barriers)) continue;
            int approach = -1;
            int approachDistance = shortest;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int stand = cell + offset;
                if (!level.insideMap(stand) || !safe[stand] || distances[stand] >= approachDistance
                        || !landingCell(hero, level, stand, hazards, barriers)) continue;
                approach = stand;
                approachDistance = distances[stand];
            }
            if (approach < 0) continue;
            // All valid approach cells are already reachable. The blocked-ground
            // result is independent of which approach is selected.
            if (seen == null) {
                seen = new boolean[level.length()];
                queue = new int[level.length()];
            }
            if (!opensBlockedGround(hero, level, cell, distances, hazards, barriers, seen, queue)) continue;
            bestStand = approach;
            bestTrap = cell;
            shortest = approachDistance;
        }
        if (bestStand < 0) return Action.NONE;
        if (bestStand != hero.pos) {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(bestStand, safe, distances));
            return Action.MOVE;
        }
        hero.curAction = new HeroAction.Move(bestTrap);
        BlastLog.debug("auto-trap action=last-resort-step cell=" + bestTrap);
        return Action.MOVE;
    }

    static Action chooseAction(Hero hero, boolean[] safe, int[] distances) {
        return chooseAction(hero, safe, distances, false);
    }

    /** Use opportunistic offensive traps without detouring away from combat. */
    static Action chooseAimedAction(Hero hero, boolean[] safe, int[] distances) {
        long profileStart = BlastPerformance.start();
        try {
        return chooseAction(hero, safe, distances, true);
    } finally {
            BlastPerformance.end("aimed-trap", profileStart);
        }
    }

    private static Action chooseAction(Hero hero, boolean[] walking, int[] walkingDistances,
                                       boolean aimedOnly) {
        long profileStart = BlastPerformance.start();
        try {
        Level level = Dungeon.level;
        if (walking.length != level.length() || walkingDistances.length != level.length()) {
            throw new IllegalArgumentException("Invalid trap clearance navigation map");
        }
        // All scans in this decision use the same snapshot; no action has been taken.
        Iterable<Trap> traps = level.traps.valueList();
        boolean[] looted = aimedOnly ? null
                : BlastAutoSpecialRooms.lootedRoomCells(level, hero, walkingDistances);
        AquaBrew brew = aimedOnly || hero.belongings.lostInventory() ? null
                : hero.belongings.getItem(AquaBrew.class);
        Blob[] hazards = brew == null ? null : BlastAutoEnvironment.activeHazards(level);
        boolean[] barriers = brew == null ? null : BlastAutoEnvironment.activeSpecialBarriers(level);
        // Remove traps that cannot be safely triggered before choosing ordinary throws.
        if (!aimedOnly) {
            Action aqua = douseWithAqua(hero, walking, walkingDistances, BlastAutoTrapClearer::preferAqua,
                    looted, traps, brew, hazards, barriers);
            if (aqua != Action.NONE) return aqua;
        }
        WandOfCorrosion corrosionWand = readyCorrosionWand(hero);
        Trap chosen = null;
        int bestStand = -1;
        int bestTarget = -1;
        boolean[] bestApproach = walking;
        int[] bestDistances = walkingDistances;
        boolean bestFrost = false;
        boolean bestCorrosion = false;
        int shortest = Integer.MAX_VALUE;
        Trap rejectedTrap = null;
        String rejectedReason = null;
        int rejectedDistance = MAX_THROW_DISTANCE + 1;
        Item explosiveItem = null;
        for (Trap trap : traps) {
            if (aimedOnly && !aimedTrap(trap)) continue;
            int cell = trap.pos;
            if (!level.insideMap(cell) || (looted != null && looted[cell]) || !trap.active
                    || !(level.visited[cell] || level.mapped[cell] || hero.fieldOfView[cell])) {
                continue;
            }
            boolean explosive = trap.getClass() == ExplosiveTrap.class;
            String reason = null;
            if (!canTrigger(trap, level.map[cell]))
                reason = requiresAqua(trap) ? "requires-aqua" : "unsupported";
            else if (!safeToActivate(hero, level, trap))
                reason = trap.getClass() == PitfallTrap.class ? "unsafe-collapse" : "chain-reaction";
            else if (walking[cell]) reason = "traversable";
            else if (Actor.findChar(cell) != null) reason = "occupied";
            else if (level.plants.get(cell) != null) reason = "plant";
            else {
                if (explosive && explosiveItem == null && !hero.belongings.lostInventory()) {
                    explosiveItem = chooseExplosiveThrowItem(hero.belongings.backpack,
                            item -> item.isEquipped(hero) || Dungeon.quickslot.contains(item));
                }
                AimedTargets aimed = aimedTrap(trap)
                        ? predictAimedTargets(hero, level, cell) : null;
                if (explosive && explosiveItem == null) {
                    reason = "no-throwable-item";
                } else if (explosive && !safeExplosion(hero, level, cell)) {
                    reason = "unsafe-explosion";
                } else if (aimed != null && !aimed.safeToFire(
                        Math.max(6, level.viewDistance) + 0.5f,
                        Float.POSITIVE_INFINITY)) {
                    reason = "unsafe-target";
                } else {
                    boolean[] safe = trap.getClass() == RockfallTrap.class
                            ? rockfallApproach(hero, level, cell, walking) : walking;
                    int[] distances = walkingDistances;
                    if (safe != walking) {
                        BlastPerformance.buildDistanceMap(hero.pos, safe);
                        distances = PathFinder.distance.clone();
                    }
                    int side = reachableSide(cell, level.width(), level.solid, level.passable,
                            level.pit, safe, level.visited, level.mapped,
                            hero.fieldOfView, distances);
                    int minimum = minimumThrowDistance(trap);
                    boolean gas = spreadingGas(trap) != null;
                    int stand = side == 0
                            ? nearbyStand(level, cell, cell, minimum, gas, trap, safe, distances,
                                    hero, aimed)
                            : throwingStand(level, cell, side, minimum, gas, trap, safe, distances,
                                    hero, aimed);
                    // A short-range gas throw still needs a verified escape route.
                    if (stand < 0 && gas) {
                        int fallback = trap.getClass() == CorrosionTrap.class ? 2 : 1;
                        stand = side == 0
                                ? nearbyStand(level, cell, cell, fallback, true, trap,
                                        safe, distances, hero, aimed)
                                : throwingStand(level, cell, side, fallback, true, trap,
                                        safe, distances, hero, aimed);
                    }
                    int target = cell;
                    boolean frost = false;
                    boolean corrosion = false;
                    if (!hero.rooted && corrosionWand != null && !preferAqua(trap)
                            && corrosionSafeForTrap(hero, level, cell)) {
                        // Corrosion presses the unoccupied impact tile, but seeds gas.
                        int wandMinimum = Math.max(CORROSION_MIN_DISTANCE, minimum);
                        int wandStand = side == 0
                                ? nearbyStand(level, cell, cell, wandMinimum, true, trap,
                                        safe, distances, hero, aimed)
                                : throwingStand(level, cell, side, wandMinimum, true, trap,
                                        safe, distances, hero, aimed);
                        if (wandStand >= 0 && new Ballistica(wandStand, cell,
                                corrosionWand.collisionProperties(cell)).collisionPos == cell) {
                            stand = wandStand;
                            corrosion = true;
                        }
                    }
                    if (stand < 0 && fireTrap(trap)) {
                        PotionOfFrost potion = hero.belongings.getItem(PotionOfFrost.class);
                        if (potion != null && potion.quantity() > 0) {
                            stand = side == 0
                                    ? nearbyStand(level, cell, cell, 1, false, trap,
                                            safe, distances, hero, aimed)
                                    : throwingStand(level, cell, side, 1, false, trap,
                                            safe, distances, hero, aimed);
                            frost = stand >= 0;
                        }
                    }
                    if (stand < 0 && !explosive) {
                        // A near-door trap may have no safe direct throw position.
                        // Place a disposable item on the door first, from outside.
                        int[] preparation = doorPreparation(level, trap, safe, distances);
                        if (preparation[0] >= 0) {
                            stand = preparation[0];
                            target = preparation[1];
                            frost = false;
                            corrosion = false;
                        }
                    }
                    if (stand < 0) reason = "no-safe-stand";
                    else if (aimedOnly && (stand != hero.pos || target != cell))
                        reason = "not-in-range";
                    else if (hero.rooted && (stand != hero.pos || gas || corrosion)) reason = "rooted";
                    else if (distances[stand] < shortest
                            || (distances[stand] == shortest && corrosion && !bestCorrosion)) {
                        chosen = trap;
                        bestStand = stand;
                        bestTarget = target;
                        bestApproach = safe;
                        bestDistances = distances;
                        bestFrost = frost;
                        bestCorrosion = corrosion;
                        shortest = distances[stand];
                    }
                }
            }
            if (reason != null) {
                int near = level.distance(hero.pos, cell);
                if (near < rejectedDistance) {
                    rejectedDistance = near;
                    rejectedTrap = trap;
                    rejectedReason = reason;
                }
            }
        }
        if (chosen == null) {
            if (!aimedOnly) {
                Action aqua = douseWithAqua(hero, walking, walkingDistances, trap -> true,
                        looted, traps, brew, hazards, barriers);
                if (aqua != Action.NONE) return aqua;
            }
            logRejection(hero, rejectedTrap, rejectedReason);
            return Action.NONE;
        }
        if (!bestCorrosion && hero.belongings.lostInventory()) {
            logRejection(hero, chosen, "lost-inventory");
            return Action.NONE;
        }
        Item item = null;
        if (!bestCorrosion) {
            if (chosen.getClass() == ExplosiveTrap.class) {
                item = explosiveItem;
            } else if (bestFrost) {
                item = hero.belongings.getItem(PotionOfFrost.class);
            } else {
                Heap heap = level.heaps.get(bestTarget);
                if (chosen.getClass() == ToxicTrap.class && bestTarget == chosen.pos
                        && (heap == null || heap.type == Heap.Type.HEAP)) {
                    item = chooseToxicThrowItem(hero.belongings.backpack,
                            candidate -> candidate.isEquipped(hero));
                }
                if (item == null) {
                    item = chooseThrowItem(hero.belongings.backpack,
                            candidate -> candidate.isEquipped(hero)
                                    || (candidate instanceof Ring && Dungeon.quickslot.contains(candidate)));
                }
            }
        }
        // If no spare item exists, a frost potion can still clear a fire trap.
        if (!bestCorrosion && item == null && bestTarget == chosen.pos && fireTrap(chosen)) {
            item = hero.belongings.getItem(PotionOfFrost.class);
        }
        // A corridor can be blocked when all food is reserved for a meat pie.
        // Only use the waterskin for a direct, non-destructive cold trap throw.
        if (!bestCorrosion && !aimedOnly && item == null && bestTarget == chosen.pos
                && !hero.belongings.lostInventory()) {
            Heap heap = level.heaps.get(bestTarget);
            if (heap == null || heap.type == Heap.Type.HEAP) {
                item = chooseColdThrowItem(chosen, hero.belongings.getItem(Waterskin.class),
                        candidate -> candidate.isEquipped(hero) || Dungeon.quickslot.contains(candidate));
            }
        }
        // Cold does not destroy a stylus, and it can also hold a nearby door open.
        if (!bestCorrosion && !aimedOnly && item == null && coldTrap(chosen)
                && !hero.belongings.lostInventory()) {
            Heap heap = level.heaps.get(bestTarget);
            Stylus stylus = hero.belongings.getItem(Stylus.class);
            if ((heap == null || heap.type == Heap.Type.HEAP) && stylus != null
                    && stylus.quantity() > 0 && !Dungeon.quickslot.contains(stylus)) item = stylus;
        }
        boolean noThrowable = !bestCorrosion && (item == null || item.quantity() <= 0);
        if (!aimedOnly && (noThrowable || chosen.getClass() == PitfallTrap.class
                || chosen.getClass() == StormTrap.class)) {
            // Dousing avoids collapse or a long-lived storm and preserves the triggering item.
            Action aqua = douseWithAqua(hero, walking, walkingDistances, trap -> true,
                        looted, traps, brew, hazards, barriers);
            if (aqua != Action.NONE) return aqua;
        }
        if (noThrowable) {
            logRejection(hero, chosen, "no-throwable-item");
            return Action.NONE;
        }
        if (bestStand != hero.pos) {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(bestStand, bestApproach, bestDistances));
            BlastLog.debug("auto-trap pos=" + hero.pos + " trap=" + chosen.getClass().getSimpleName()
                    + "@" + chosen.pos + " stand=" + bestStand + " action=move");
            return Action.MOVE;
        }
        // A target can move while the hero approaches; verify again at launch.
        if (bestTarget == chosen.pos && aimedTrap(chosen)
                && !safeAimedStand(hero, level, chosen.pos, hero.pos,
                        predictAimedTargets(hero, level, chosen.pos))) {
            logRejection(hero, chosen, "unsafe-target");
            return Action.NONE;
        }
        if (bestCorrosion) {
            // Recheck the actual wand collision cell; another character may
            // have entered the trajectory during the approach.
            if (!corrosionWand.blastAutoCanZap(hero)
                    || !canTrigger(chosen, level.map[chosen.pos])
                    || Actor.findChar(chosen.pos) != null
                    || !corrosionSafeForTrap(hero, level, chosen.pos)
                    || level.distance(hero.pos, chosen.pos) < CORROSION_MIN_DISTANCE
                    || !hasGasRetreat(level, chosen.pos, hero.pos, walking)
                    || new Ballistica(hero.pos, chosen.pos,
                            corrosionWand.collisionProperties(chosen.pos)).collisionPos
                            != chosen.pos) {
                logRejection(hero, chosen, "unsafe-corrosion");
                return Action.NONE;
            }
            if (!corrosionWand.blastAutoZap(hero, chosen.pos)) return Action.NONE;
            gasOrigin = chosen.pos;
            gasType = spreadingGas(chosen) == null ? CorrosiveGas.class : spreadingGas(chosen);
            BlastLog.debug("auto-trap pos=" + hero.pos + " trap="
                    + chosen.getClass().getSimpleName() + "@" + chosen.pos
                    + " wand=corrosion action=zap");
            return Action.THROW;
        }
        // A cast must use the item's real trajectory for both door and trap.
        if (bestTarget == chosen.pos && !standSafeForEffect(level, chosen, hero.pos)) {
            logRejection(hero, chosen, "unsafe-stand");
            return Action.NONE;
        }
        if (item.throwPos(hero, bestTarget) != bestTarget) {
            logRejection(hero, chosen, "blocked-trajectory");
            return Action.NONE;
        }
        boolean openDoor = bestTarget != chosen.pos;
        BlastLog.debug("auto-trap pos=" + hero.pos + " trap=" + chosen.getClass().getSimpleName()
                + "@" + chosen.pos + " item=" + item.getClass().getSimpleName()
                + " target=" + bestTarget + " action="
                + (openDoor ? "open-door" : item instanceof PotionOfFrost ? "frost" : "throw"));
        if (openDoor) {
            heldDoor = bestTarget;
            heldDoorTrap = chosen.pos;
        } else if (spreadingGas(chosen) != null) {
            gasOrigin = chosen.pos;
            gasType = spreadingGas(chosen);
        }
        item.setCurrent(hero);
        item.cast(hero, bestTarget);
        return Action.THROW;
    } finally {
            BlastPerformance.end("trap-planning", profileStart);
        }
    }
}
