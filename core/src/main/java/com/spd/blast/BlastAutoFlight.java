package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Levitation;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretChestChasmRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.TrapsRoom;
import com.watabou.utils.Bundle;
import com.watabou.utils.PathFinder;

/** Auto-clear crossings over chasms and ground traps. */
public final class BlastAutoFlight {
    private BlastAutoFlight() {}

    static boolean available(Hero hero) {
        return BlastSettings.autoClear()
                && ((Dungeon.branch == 0 && Dungeon.level instanceof RegularLevel)
                    || (BlastAutoQuests.automaticTransition(hero) && !BlastAutoClear.returning(hero)
                        && BlastAutoQuests.miningFinished(hero)))
                && !Dungeon.level.locked && !hero.rooted && !hero.flying && !hero.belongings.lostInventory();
    }

    static boolean ground(Level level, int cell) {
        return level.insideMap(cell) && level.passable[cell] && (!level.solid[cell] || level.map[cell] == Terrain.DOOR)
                && !level.pit[cell] && level.map[cell] != Terrain.SECRET_TRAP
                && BlastAutoPlay.isTrapSafe(level.traps.get(cell))
                && !AutoPlayPlantSafety.isHarmful(level.plants.get(cell));
    }

    static boolean[] flightMap(Hero hero, boolean[] safe, Blob[] hazards, boolean[] barriers,
                               SecretChestChasmRoom room) {
        return flightMap(hero, safe, hazards, barriers, room, null);
    }

    private static boolean[] flightMap(Hero hero, boolean[] safe, Blob[] hazards, boolean[] barriers,
                                       SecretChestChasmRoom room, TrapsRoom trapsRoom) {
        Level level = Dungeon.level;
        boolean[] flight = safe.clone();
        boolean[] electricity = BlastAutoEnvironment.electricityDanger(level, hazards);
        for (int cell = 0; cell < flight.length; cell++) {
            // Do not turn wall phasing, unopened locks or unknown ground into flight.
            if (flight[cell] && (!level.solid[cell] || level.map[cell] == Terrain.DOOR)
                    && !level.pit[cell]
                    && (level.passable[cell] || level.avoid[cell])) continue;
            flight[cell] = false;
            // Discovered chasm and trap puzzles may contain unseen isolated landings.
            // Only their strict interiors are eligible; ordinary unknown terrain stays excluded.
            int x = cell % level.width(), y = cell / level.width();
            boolean trapInterior = trapsRoom != null && x > trapsRoom.left && x < trapsRoom.right
                    && y > trapsRoom.top && y < trapsRoom.bottom;
            boolean crossingTerrain = BlastAutoSpecialRooms.flightTerrain(level.map[cell]);
            if (!level.insideMap(cell) || level.solid[cell]
                    || !(crossingTerrain && (BlastAutoSpecialRooms.knownCell(level, hero, cell)
                        || BlastAutoChasmRoom.flightTile(level, room, cell) || trapInterior)
                        || (trapInterior || BlastAutoChasmRoom.interior(level, room, cell))
                            && !BlastAutoSpecialRooms.knownCell(level, hero, cell)
                            && ground(level, cell))
                    || barriers[cell] || (electricity != null && electricity[cell])
                    || BlastAutoEnvironment.hazardousAt(cell, hazards)
                    || BlastAutoPlay.attackWarningAt(cell)
                    || AutoPlayPlantSafety.isHarmful(level.plants.get(cell))) continue;
            Char occupant = Actor.findChar(cell);
            flight[cell] = occupant == null || occupant == hero;
        }
        flight[hero.pos] = true;
        return flight;
    }

    private static int[] reach(Hero hero, boolean[] flight) {
        PathFinder.buildDistanceMap(hero.pos, flight);
        return PathFinder.distance.clone();
    }

    static boolean landing(Level level, boolean[] safe, int cell) {
        return ground(level, cell) && safe[cell];
    }

    static boolean start(Hero hero, int goal, boolean[] safe, int[] walking,
                         Blob[] hazards, boolean[] barriers) {
        if (!available(hero) || !landing(Dungeon.level, safe, goal)
                || walking[goal] != Integer.MAX_VALUE) return false;
        boolean[] flight = flightMap(hero, safe, hazards, barriers, null);
        return begin(hero, goal, flight, reach(hero, flight));
    }

    private static boolean begin(Hero hero, int goal, boolean[] flight, int[] distances) {
        return begin(hero, goal, flight, distances, false, false);
    }

    static boolean startChasm(Hero hero, int goal, boolean[] flight, int[] distances) {
        return begin(hero, goal, flight, distances, true, false);
    }

    /** Approach a discovered trap room normally, then cross to its safe landing for free. */
    static boolean startTrapRoom(Hero hero, TrapsRoom room, int goal, boolean[] safe,
                                 int[] walking, Blob[] hazards, boolean[] barriers) {
        Level level = Dungeon.level;
        if (!available(hero) || !BlastAutoSpecialRooms.knownEntrance(level, hero, room)
                || walking[goal] != Integer.MAX_VALUE) return false;
        int entrance = level.pointToCell(room.entrance());
        boolean inside = room.inside(level.cellToPoint(hero.pos));
        if (!inside && (!safe[entrance] || walking[entrance] == Integer.MAX_VALUE)) return false;
        boolean[] flight = flightMap(hero, safe, hazards, barriers, null, room);
        if (!landing(level, flight, goal) || !landing(level, flight, entrance)) return false;
        int origin = inside ? hero.pos : entrance;
        PathFinder.buildDistanceMap(origin, flight);
        int[] distances = PathFinder.distance.clone();
        if (distances[goal] == Integer.MAX_VALUE || distances[entrance] == Integer.MAX_VALUE) return false;
        if (hero.pos != origin) {
            return BlastAutoSpecialRooms.approachEntrance(hero, goal, origin, safe, walking)
                    == BlastAutoSpecialRooms.Action.MOVE;
        }
        return begin(hero, goal, flight, distances, false, true);
    }

    private static boolean begin(Hero hero, int goal, boolean[] flight, int[] distances,
                                 boolean chasm, boolean trapRoom) {
        if (goal < 0 || distances[goal] == Integer.MAX_VALUE || distances[goal] == 0) return false;
        Crossing crossing = Buff.affect(hero, Crossing.class);
        crossing.goal = goal;
        crossing.depth = Dungeon.depth;
        crossing.branch = Dungeon.branch;
        crossing.chasm = chasm;
        crossing.trapRoom = trapRoom;
        Buff.prolong(hero, Levitation.class, Levitation.DURATION);
        BlastLog.debug("auto-flight start from=" + hero.pos + " goal=" + goal);
        hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(goal, flight, distances));
        return true;
    }

    static boolean explore(Hero hero, boolean[] safe, int[] walking,
                           Blob[] hazards, boolean[] barriers, BlastAutoRoaming roaming) {
        if (!available(hero)) return false;
        Level level = Dungeon.level;
        boolean[] flight = flightMap(hero, safe, hazards, barriers, null);
        int[] distances = reach(hero, flight);
        boolean[] goals = new boolean[safe.length];
        for (int cell = 0; cell < goals.length; cell++)
            goals[cell] = walking[cell] == Integer.MAX_VALUE && landing(level, safe, cell);
        int goal = roaming.chooseFrontier(hero.pos, level.width(), goals, distances,
                level.visited, level.visited, hero.fieldOfView, level.solid);
        return begin(hero, goal, flight, distances);
    }

    /** Reuse the bounded crossing planner only for the completed mining quest's return stair. */
    static boolean miningExit(Hero hero, boolean[] safe, int[] walking,
                              Blob[] hazards, boolean[] barriers) {
        if (!BlastAutoQuests.miningFinished(hero)) return false;
        for (LevelTransition transition : Dungeon.level.transitions) {
            if (BlastAutoQuests.miningReturnTransition(transition)
                    && start(hero, transition.cell(), safe, walking, hazards, barriers)) return true;
        }
        return false;
    }

    static boolean stairs(Hero hero, boolean[] safe, int[] walking,
                          Blob[] hazards, boolean[] barriers, boolean returning) {
        Level level = Dungeon.level;
        if (!available(hero) || !returning && (BlastAutoKeys.pending(level)
                || BlastAutoSacrifice.knownFire(hero) != null)) return false;
        int revisit = returning ? -1 : BlastAutoKeys.returnDepth();
        boolean upward = revisit < 0 ? returning : revisit < Dungeon.depth;
        if (revisit < 0 && !returning && BlastAutoPlay.finishingOrdinaryGoal()) return false;
        BlastAutoGoal.Task task = revisit >= 0 ? BlastAutoGoal.Task.KEY_RETURN : BlastAutoGoal.Task.STAIRS;
        int goal = -1, shortest = Integer.MAX_VALUE;
        boolean[] flight = null;
        int[] distances = null;
        for (LevelTransition transition : level.transitions) {
            if (!BlastAutoClear.matches(transition, Dungeon.depth, upward)
                    || revisit >= 0 && !Dungeon.levelHasBeenGenerated(transition.destDepth, 0)) continue;
            for (int cell = 0; cell < safe.length; cell++) {
                if (!transition.inside(cell) || !landing(level, safe, cell)) continue;
                int terrain = level.map[cell];
                if (terrain != Terrain.EXIT && terrain != Terrain.UNLOCKED_EXIT
                        && terrain != Terrain.ENTRANCE && terrain != Terrain.ENTRANCE_SP) continue;
                if (walking[cell] != Integer.MAX_VALUE) return false;
                if (flight == null) {
                    flight = flightMap(hero, safe, hazards, barriers, null);
                    distances = reach(hero, flight);
                }
                if (BlastAutoPlay.preferTask(task, cell, distances[cell], goal, shortest)) {
                    goal = cell;
                    shortest = distances[cell];
                }
            }
        }
        if (goal < 0 || !begin(hero, goal, flight, distances)) return false;
        final int target = goal;
        BlastAutoPlay.actOnTask(hero, BlastAutoGoal.objective(task, target, 0,
                () -> level.getTransition(target) != null && (upward || !BlastAutoKeys.pending(level))
                        && (revisit < 0 || BlastAutoKeys.held(revisit))));
        return true;
    }

    static BlastAutoSpecialRooms.Action continueCrossing(Hero hero, boolean[] safe,
                                                         Blob[] hazards, boolean[] barriers) {
        Crossing crossing = hero.buff(Crossing.class);
        if (crossing == null) return BlastAutoSpecialRooms.Action.NONE;
        Level level = Dungeon.level;
        boolean onGround = ground(level, hero.pos);
        if (onGround && (hero.pos == crossing.goal || !crossing.sameLevel()
                || !BlastSettings.autoClear())) {
            boolean trapRoom = crossing.trapRoom;
            crossing.finish();
            if (trapRoom) {
                // The caller's safe map was built while floating. Rebuild it before looting.
                hero.spendAndNext(Actor.TICK);
                return BlastAutoSpecialRooms.Action.USE;
            }
            return BlastAutoSpecialRooms.Action.NONE;
        }

        SecretChestChasmRoom room = crossing.chasm && crossing.sameLevel()
                ? BlastAutoChasmRoom.knownRoom(level, hero) : null;
        TrapsRoom trapsRoom = crossing.trapRoom && crossing.sameLevel() && level instanceof RegularLevel
                ? (TrapsRoom) ((RegularLevel) level).room(TrapsRoom.class) : null;
        if (!BlastAutoSpecialRooms.knownEntrance(level, hero, trapsRoom)) trapsRoom = null;
        boolean[] flight = flightMap(hero, safe, hazards, barriers, room, trapsRoom);
        boolean[] landings = room == null && trapsRoom == null ? safe : flight;
        int[] distances = reach(hero, flight);
        int goal = crossing.goal;
        if (!crossing.sameLevel() || goal < 0 || goal >= safe.length
                || !landing(level, landings, goal) || distances[goal] == Integer.MAX_VALUE) {
            if (onGround) {
                crossing.finish();
                return BlastAutoSpecialRooms.Action.NONE;
            }
            goal = -1;
            int shortest = Integer.MAX_VALUE;
            for (int cell = 0; cell < safe.length; cell++) {
                if (landing(level, landings, cell) && distances[cell] < shortest) {
                    goal = cell;
                    shortest = distances[cell];
                }
            }
            crossing.goal = goal;
            crossing.depth = Dungeon.depth;
            crossing.branch = Dungeon.branch;
        }
        Buff.prolong(hero, Levitation.class, Levitation.DURATION);
        if (goal < 0 || hero.rooted) {
            // No safe landing this turn. Keep the hero airborne while hazards clear.
            hero.spendAndNext(Actor.TICK);
            return BlastAutoSpecialRooms.Action.USE;
        }
        hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(goal, flight, distances));
        return BlastAutoSpecialRooms.Action.MOVE;
    }

    /** Separate saved ownership marker so normal potion buffs are never cancelled. */
    public static final class Crossing extends Buff {
        private int goal = -1;
        private int depth = -1;
        private int branch = -1;
        private boolean chasm;
        private boolean trapRoom;

        private boolean sameLevel() {
            return depth == Dungeon.depth && branch == Dungeon.branch;
        }

        @Override
        public boolean act() {
            if (target instanceof Hero && Dungeon.level != null) {
                // Pausing or reloading midair must not expire the crossing over a pit.
                if (ground(Dungeon.level, target.pos)
                        && (!sameLevel() || target.pos == goal || !BlastSettings.autoClear()
                            || !BlastSettings.testAutoPlay() || BlastAutoPlay.isPaused())) {
                    finish();
                    return true;
                }
                Buff.prolong(target, Levitation.class, Levitation.DURATION);
            }
            spend(TICK);
            return true;
        }

        private void finish() {
            Levitation levitation = target.buff(Levitation.class);
            detach();
            if (levitation != null) levitation.detach();
            BlastLog.debug("auto-flight landed");
        }

        @Override
        public void storeInBundle(Bundle bundle) {
            super.storeInBundle(bundle);
            bundle.put("goal", goal);
            bundle.put("depth", depth);
            bundle.put("branch", branch);
            bundle.put("chasm", chasm);
            bundle.put("trapRoom", trapRoom);
        }

        @Override
        public void restoreFromBundle(Bundle bundle) {
            super.restoreFromBundle(bundle);
            goal = bundle.getInt("goal");
            depth = bundle.getInt("depth");
            branch = bundle.getInt("branch");
            chasm = bundle.getBoolean("chasm");
            trapRoom = bundle.getBoolean("trapRoom");
        }
    }
}
