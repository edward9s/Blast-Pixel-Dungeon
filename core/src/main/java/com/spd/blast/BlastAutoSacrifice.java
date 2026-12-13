package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SacrificialFire;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.ChampionEnemy;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalSpire;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalWisp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM100;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM200;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DM300;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Elemental;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Eye;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.FungalSentry;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollGeomancer;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollSapper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollTrickster;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Necromancer;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Scorpio;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Shaman;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Tengu;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Thief;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Warlock;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Wraith;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.YogDzewa;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.YogFist;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.SacrificeRoom;
import com.watabou.utils.Point;
import com.watabou.utils.PathFinder;

/** Keep the sacrifice objective active while recruiting and luring melee enemies. */
public final class BlastAutoSacrifice {

    enum Action { NONE, QUEUED, WAIT, PATROL }

    private static final int MAX_LURE_GAP = 2;
    private static final int MAX_STALLED_TURNS = 3;
    private static final float MAX_WAIT_TICKS = 12f;
    private static final float REPOSITION_TICKS = 8f;
    private static final BlastAutoRoaming outsideRoaming = new BlastAutoRoaming(
            cell -> !BlastAutoPlay.taskAvailable(BlastAutoGoal.Task.OFFERING, cell, 1));

    private static Hero currentHero;
    private static Level currentLevel;
    private static Mob trackedEnemy;
    private static int trackedCell = -1;
    private static int previousDistance;
    private static int stalledTurns;
    private static float repositionUntil;
    private static float waitingSince = Float.NaN;
    private static boolean patrollingOutside;

    private BlastAutoSacrifice() {}

    public static void reset() {
        currentHero = null;
        currentLevel = null;
        trackedEnemy = null;
        trackedCell = -1;
        previousDistance = Integer.MAX_VALUE;
        stalledTurns = 0;
        repositionUntil = 0f;
        waitingSince = Float.NaN;
        patrollingOutside = false;
        outsideRoaming.reset();
    }

    /**
     * Uses the existing safe-cell and distance maps. WAIT has already advanced
     * the actor, QUEUED has queued a normal HeroAction; NONE keeps original combat.
     */
    static Action chooseAction(Hero hero, boolean[] safe, int[] distances, boolean cycling) {
        Level level = Dungeon.level;
        if (currentHero != hero || currentLevel != level) {
            reset();
            currentHero = hero;
            currentLevel = level;
        }
        if (hero.rooted) return Action.NONE;

        SacrificialFire fire = knownFire(hero);
        if (fire == null) return Action.NONE;
        if (safe.length != level.length() || distances.length != level.length()) {
            throw new IllegalStateException("Invalid sacrificial fire navigation state");
        }
        if (!(level instanceof RegularLevel)) return Action.NONE;
        SacrificeRoom room = (SacrificeRoom) ((RegularLevel) level).room(SacrificeRoom.class);
        if (room == null || room.entrance() == null) return Action.NONE;

        // Visible ranged opponents, projecting enemies outside the aura, and thieves
        // remain urgent combat exceptions.
        boolean visibleThief = false;
        boolean immediateMeleeThreat = false;
        for (Mob mob : level.mobs) {
            if (!mob.isAlive() || mob.alignment != Char.Alignment.ENEMY
                    || BlastAutoPlay.isProtectedMob(mob)
                    || mob.invisible > 0 || !hero.fieldOfView[mob.pos]
                    || hero.isCharmedBy(mob)) continue;
            if (isRangedEnemy(mob.getClass()) || projectingOutsideFlame(mob, fire.cur)) {
                trackedEnemy = null;
                waitingSince = Float.NaN;
                stalledTurns = 0;
                return Action.NONE;
            }
            if (mob instanceof Thief) visibleThief = true;
            if (level.adjacent(hero.pos, mob.pos)
                    && mob.state == mob.HUNTING && mob.isTargeting(hero)) {
                immediateMeleeThreat = true;
            }
        }
        if (visibleThief && !immediateMeleeThreat) {
            trackedEnemy = null;
            waitingSince = Float.NaN;
            stalledTurns = 0;
            return Action.NONE;
        }

        // Once a marked enemy reaches the flame, prefer a safe bomb blast.
        // WAIT means the bomb action has already advanced the hero's turn.
        if (BlastAutoBombAI.actAgainstSacrifice(hero, fire.cur)) {
            trackedEnemy = null;
            waitingSince = Float.NaN;
            patrollingOutside = false;
            outsideRoaming.clearDestination();
            return Action.WAIT;
        }

        // Attack only when the enemy has been marked within the flame aura.
        Mob attackable = null;
        int attackDistance = Integer.MAX_VALUE;
        for (Mob mob : level.mobs) {
            if (!hero.fieldOfView[mob.pos] || !eligible(hero, mob) || !readyToSacrifice(
                        nearFlame(fire.cur, level.width(), mob.pos),
                        mob.buff(SacrificialFire.Marked.class) != null)
                    || !hero.canAttack(mob)) continue;
            int distance = level.distance(hero.pos, mob.pos);
            if (distance < attackDistance) {
                attackable = mob;
                attackDistance = distance;
            }
        }
        if (attackable != null && BlastAutoCombat.meleeCollateralSafe(hero, attackable)) {
            hero.curAction = new HeroAction.Attack(attackable);
            trackedEnemy = null;
            waitingSince = Float.NaN;
            patrollingOutside = false;
            outsideRoaming.clearDestination();
            return Action.QUEUED;
        }

        boolean paceLure = BlastSettings.autoClear();
        // Give the pursuer time to close the gap before retrying a repeated route.
        if (cycling && paceLure) return Action.PATROL;
        if (Actor.now() < repositionUntil) {
            return searchOutside(hero, room, safe, distances);
        }

        // A following enemy must be brought back regardless of its distance.
        int site = -1;
        Mob target = null;
        int targetCell = -1;
        int bestScore = Integer.MAX_VALUE;
        for (int cell = 0; cell < fire.cur.length; cell++) {
            if (fire.cur[cell] <= 0 || !safe[cell]
                    || distances[cell] == Integer.MAX_VALUE
                    || !knownCell(level.visited, level.mapped, hero.fieldOfView, cell)) continue;
            for (Mob mob : level.mobs) {
                if (!eligible(hero, mob)) continue;
                boolean hunting = mob.state == mob.HUNTING && mob.isTargeting(hero);
                boolean visible = hero.fieldOfView[mob.pos];
                boolean tracked = mob == trackedEnemy;
                if (!visible && !(tracked && (hunting || paceLure))) continue;
                int enemyCell = visible ? mob.pos : trackedCell;
                if (!shouldLure(hunting || (paceLure && tracked),
                        visible && nearFlame(fire.cur, level.width(), enemyCell))) continue;
                if (paceLure && target == trackedEnemy && target != null && !tracked) continue;
                if (!canLure(mob, fire.cur)) continue;
                int score = distances[cell] + level.distance(cell, enemyCell);
                if (score < bestScore || (paceLure && tracked && target != trackedEnemy)) {
                    bestScore = score;
                    site = cell;
                    target = mob;
                    targetCell = enemyCell;
                }
            }
        }

        if (site < 0) {
            trackedEnemy = null;
            waitingSince = Float.NaN;
            // If the altar cannot be reached, leave urgent combat to the normal planner.
            if (immediateMeleeThreat) return Action.NONE;
            Action approach = approachUnengagedEnemy(hero, fire.cur, safe, distances);
            // Without a lure target, let ordinary pickup and interaction run
            // before wandering around the sacrifice room's exterior.
            return approach != Action.NONE ? approach : Action.PATROL;
        }

        int distance = level.distance(hero.pos, targetCell);
        if (hero.pos != site) {
            int step = BlastAutoPlay.firstStep(site, safe, distances);
            if ((!paceLure || canLead(hero, target, fire.cur, distance, step))
                    && BlastAutoPlay.stepTask(hero, offering(hero, site),
                            new HeroAction.Move(step), distances[site])) {
                trackedEnemy = target;
                trackedCell = targetCell;
                stalledTurns = 0;
                waitingSince = Float.NaN;
                patrollingOutside = false;
                outsideRoaming.clearDestination();
                return Action.QUEUED;
            }
        }

        if (trackedEnemy != target || Float.isNaN(waitingSince)) {
            waitingSince = Actor.now();
            stalledTurns = 0;
        } else if (distance < previousDistance) {
            stalledTurns = 0;
        } else {
            stalledTurns++;
        }
        trackedEnemy = target;
        trackedCell = targetCell;
        previousDistance = distance;
        if (shouldReposition(Actor.now() - waitingSince, stalledTurns)) {
            trackedEnemy = null;
            waitingSince = Float.NaN;
            repositionUntil = Actor.now() + REPOSITION_TICKS;
            patrollingOutside = false;
            outsideRoaming.clearDestination();
            return searchOutside(hero, room, safe, distances);
        }

        if (paceLure) hero.spendAndNextConstant(Actor.TICK);
        else hero.spendAndNext(Actor.TICK);
        return Action.WAIT;
    }

    private static boolean canLead(Hero hero, Mob target, int[] flames, int distance, int step) {
        Level level = Dungeon.level;
        if (!hero.fieldOfView[target.pos]) return false;
        if (!shouldLure(target.state == target.HUNTING && target.isTargeting(hero),
                nearFlame(flames, level.width(), target.pos))) return false;
        int nextDistance = level.distance(step, target.pos);
        return nextDistance <= MAX_LURE_GAP || nextDistance < distance;
    }

    /** Execute a deferred patrol after ordinary floor pickup and interaction. */
    static Action patrol(Hero hero, boolean[] safe, int[] distances, boolean cycling) {
        if (currentHero != hero || currentLevel != Dungeon.level) {
            throw new IllegalStateException("Sacrifice patrol without an active level");
        }
        if (BlastSettings.autoClear()) {
            boolean empty = currentLevel.mobCount() == 0;
            // Floor one has no normal respawns before the amulet. Use the
            // altar's usual spawn distance, with one living offering at a time.
            if (empty ? Dungeon.depth != 1 || currentLevel.spawnMob(4) : cycling) {
                hero.spendAndNextConstant(Actor.TICK);
                return Action.WAIT;
            }
        }
        SacrificeRoom room = (SacrificeRoom) ((RegularLevel) currentLevel).room(SacrificeRoom.class);
        return searchOutside(hero, room, safe, distances);
    }

    /** Return through the room entrance, then patrol known exterior terrain. */
    private static Action searchOutside(Hero hero, SacrificeRoom room,
                                        boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        boolean[] patrolRoute = BlastAutoToxicRoom.patrolRoute(hero, level, safe);
        if (patrolRoute != safe) {
            safe = patrolRoute;
            PathFinder.buildDistanceMap(hero.pos, safe);
            distances = PathFinder.distance.clone();
        }
        Point entrance = room.entrance();
        int exitCell = outsideEntrance(entrance.x, entrance.y,
                room.left, room.top, room.right, room.bottom,
                level.width(), level.height());
        if (exitCell < 0 || !safe[exitCell]
                || distances[exitCell] == Integer.MAX_VALUE) return Action.NONE;

        if (!patrollingOutside) {
            if (hero.pos != exitCell) {
                return BlastAutoPlay.moveTask(hero, offering(hero, exitCell), exitCell, safe, distances)
                        ? Action.QUEUED : Action.NONE;
            }
            patrollingOutside = true;
            outsideRoaming.clearDestination();
        }

        boolean[] exterior = safe.clone();
        for (int cell = 0; cell < exterior.length; cell++) {
            if (insideRoom(cell, level.width(), room.left, room.top, room.right, room.bottom)) {
                exterior[cell] = false;
            }
        }
        int destination = outsideRoaming.chooseDestination(hero.pos, level.width(), exterior,
                distances, level.visited, level.mapped, hero.fieldOfView, level.solid);
        if (destination >= 0) {
            return BlastAutoPlay.moveTask(hero, offering(hero, destination), destination, safe, distances)
                    ? Action.QUEUED : Action.NONE;
        }
        hero.spendAndNext(Actor.TICK);
        return Action.WAIT;
    }

    /** A fire position is known when its tile is visible, visited, or mapped. */
    static int knownFireCell(int[] flames, boolean[] visited, boolean[] mapped,
                             boolean[] visible) {
        if (flames == null || visited == null || mapped == null || visible == null
                || flames.length != visited.length || flames.length != mapped.length
                || flames.length != visible.length) {
            throw new IllegalArgumentException("Invalid sacrificial fire discovery map");
        }
        for (int cell = 0; cell < flames.length; cell++) {
            if (flames[cell] > 0 && knownCell(visited, mapped, visible, cell)) return cell;
        }
        return -1;
    }

    private static boolean knownCell(boolean[] visited, boolean[] mapped,
                                     boolean[] visible, int cell) {
        return visited[cell] || mapped[cell] || visible[cell];
    }

    /** Draw the attention of a visible wandering melee enemy without striking it. */
    private static Action approachUnengagedEnemy(Hero hero, int[] flames,
                                                  boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        Mob target = null;
        int nearest = Integer.MAX_VALUE;
        for (Mob mob : level.mobs) {
            if (!hero.fieldOfView[mob.pos] || !eligible(hero, mob) || shouldLure(
                    mob.state == mob.HUNTING && mob.isTargeting(hero),
                    nearFlame(flames, level.width(), mob.pos))) continue;
            int distance = level.distance(hero.pos, mob.pos);
            if (distance > 2 && distance < nearest && canLure(mob, flames)) {
                nearest = distance;
                target = mob;
            }
        }
        if (target == null) return Action.NONE;
        int destination = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < safe.length; cell++) {
            if (!safe[cell] || distances[cell] <= 0
                    || distances[cell] == Integer.MAX_VALUE
                    || level.distance(cell, target.pos) != 2) continue;
            if (distances[cell] < shortest) {
                destination = cell;
                shortest = distances[cell];
            }
        }
        if (destination < 0) return Action.NONE;
        return BlastAutoPlay.moveTask(hero, offering(hero, destination), destination, safe, distances)
                ? Action.QUEUED : Action.NONE;
    }

    private static BlastAutoGoal offering(Hero hero, int cell) {
        return BlastAutoGoal.objective(BlastAutoGoal.Task.OFFERING, cell, 0,
                () -> knownFire(hero) != null);
    }

    /** Return the cell immediately outside the single generated room entrance. */
    static int outsideEntrance(int x, int y, int left, int top, int right, int bottom,
                                int width, int height) {
        if (width <= 0 || height <= 0 || left >= right || top >= bottom) {
            throw new IllegalArgumentException("Invalid sacrifice room bounds");
        }
        if (x == left && y > top && y < bottom) x--;
        else if (x == right && y > top && y < bottom) x++;
        else if (y == top && x > left && x < right) y--;
        else if (y == bottom && x > left && x < right) y++;
        else throw new IllegalArgumentException("Invalid sacrifice room entrance");
        return x >= 0 && x < width && y >= 0 && y < height ? x + y * width : -1;
    }

    static boolean insideRoom(int cell, int width, int left, int top, int right, int bottom) {
        int x = cell % width;
        int y = cell / width;
        return x > left && x < right && y > top && y < bottom;
    }

    private static boolean eligible(Hero hero, Mob mob) {
        return mob.isAlive() && mob.alignment == Char.Alignment.ENEMY
                && !BlastAutoPlay.isProtectedMob(mob)
                && mob.invisible <= 0
                && !hero.isCharmedBy(mob) && !mob.isInvulnerable(Hero.class);
    }

    static SacrificialFire knownFire(Hero hero) {
        Level level = Dungeon.level;
        if (hero == null || hero.fieldOfView == null || level == null || level.blobs == null) return null;
        SacrificialFire fire = (SacrificialFire) level.blobs.get(SacrificialFire.class);
        if (fire == null || fire.volume <= 0) return null;
        // Immediately after loading, the blob may not have rebuilt its bounds yet.
        if (fire.area.isEmpty()) {
            return knownFireCell(fire.cur, level.visited, level.mapped, hero.fieldOfView) >= 0 ? fire : null;
        }
        int width = level.width();
        for (int y = fire.area.top; y < fire.area.bottom; y++) {
            for (int x = fire.area.left; x < fire.area.right; x++) {
                int cell = y * width + x;
                if (fire.cur[cell] > 0 && knownCell(level.visited, level.mapped, hero.fieldOfView, cell)) return fire;
            }
        }
        return null;
    }

    /** Give monsters at the altar time to be marked and keep mobile melee offerings alive. */
    static boolean reserve(Mob mob) {
        if (mob.alignment != Char.Alignment.ENEMY || !mob.isAlive()
                || (mob.EXP <= 0 && !(mob instanceof Wraith))) return false;
        Hero hero = Dungeon.hero;
        SacrificialFire fire = knownFire(hero);
        if (fire == null || !BlastAutoQuests.automaticTransition(hero)) return false;
        if (nearFlame(fire.cur, Dungeon.level.width(), mob.pos)) {
            return mob.buff(SacrificialFire.Marked.class) == null;
        }
        return mob.state != mob.PASSIVE && !Char.hasProp(mob, Char.Property.IMMOVABLE)
                && !(mob instanceof Thief) && !isRangedEnemy(mob.getClass())
                && canLure(mob, fire.cur);
    }

    private static boolean projectingOutsideFlame(Mob mob, int[] flames) {
        return mob.buff(ChampionEnemy.Projecting.class) != null
                && !nearFlame(flames, Dungeon.level.width(), mob.pos);
    }

    /** Projecting enemies can stop to attack before reaching the altar. */
    static boolean canLure(Mob mob, int[] flames) {
        return !projectingOutsideFlame(mob, flames) && canReachFire(mob, flames);
    }

    static boolean canReachFire(Mob mob, int[] flames) {
        if (!Char.hasProp(mob, Char.Property.LARGE)) return true;
        Level level = Dungeon.level;
        // Use the mob's native terrain rules, ignoring temporary blockers such as other actors.
        // Keep the hero's PathFinder distances intact during combat target selection.
        boolean[] remaining = Dungeon.findPassable(mob, level.passable, null, false, true).clone();
        int[] queue = new int[level.length()];
        int head = 0, tail = 1;
        queue[0] = mob.pos;
        remaining[mob.pos] = false;
        while (head < tail) {
            int cell = queue[head++];
            if (nearFlame(flames, level.width(), cell)) return true;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int next = cell + offset;
                if (level.insideMap(next) && remaining[next]) {
                    remaining[next] = false;
                    queue[tail++] = next;
                }
            }
        }
        return false;
    }

    /** Native SPD enemy types with ranged spells, projectiles, or area attacks. */
    static boolean isRangedEnemy(Class<? extends Mob> type) {
        return DM100.class.isAssignableFrom(type)
                || DM200.class.isAssignableFrom(type)
                || DM300.class.isAssignableFrom(type)
                || Warlock.class.isAssignableFrom(type)
                || Shaman.class.isAssignableFrom(type)
                || GnollTrickster.class.isAssignableFrom(type)
                || Scorpio.class.isAssignableFrom(type)
                || Eye.class.isAssignableFrom(type)
                || Elemental.class.isAssignableFrom(type)
                || CrystalWisp.class.isAssignableFrom(type)
                || FungalSentry.class.isAssignableFrom(type)
                || GnollGeomancer.class.isAssignableFrom(type)
                || GnollSapper.class.isAssignableFrom(type)
                || CrystalSpire.class.isAssignableFrom(type)
                || Necromancer.class.isAssignableFrom(type)
                || Tengu.class.isAssignableFrom(type)
                || YogFist.class.isAssignableFrom(type)
                || YogDzewa.class.isAssignableFrom(type);
    }

    static boolean shouldReposition(float waited, int stalledTurns) {
        return waited >= MAX_WAIT_TICKS || stalledTurns >= MAX_STALLED_TURNS;
    }

    static boolean readyToSacrifice(boolean inFireArea, boolean marked) {
        return inFireArea && marked;
    }

    static boolean shouldLure(boolean huntingHero, boolean inFireArea) {
        return huntingHero || inFireArea;
    }

    /** The Marked aura covers the flame and its eight neighbors, without row wrapping. */
    static boolean nearFlame(int[] flame, int width, int cell) {
        if (width <= 0 || flame.length % width != 0 || cell < 0 || cell >= flame.length) {
            throw new IllegalArgumentException("Invalid sacrificial fire grid");
        }
        int x = cell % width;
        int y = cell / width;
        int height = flame.length / width;
        for (int dy = -1; dy <= 1; dy++) {
            int yy = y + dy;
            if (yy < 0 || yy >= height) continue;
            for (int dx = -1; dx <= 1; dx++) {
                int xx = x + dx;
                if (xx >= 0 && xx < width && flame[yy * width + xx] > 0) return true;
            }
        }
        return false;
    }
}
