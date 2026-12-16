package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SacrificialFire;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Burning;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Vertigo;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalGuardian;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.CrystalSpire;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DemonSpawner;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollGeomancer;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GnollSapper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Necromancer;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Pylon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Thief;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Wraith;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.NPC;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Sheep;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.effects.TargetedCell;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose.GhostHero;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.MiningLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.PitfallTrap;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.Trap;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.watabou.utils.PathFinder;

import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntPredicate;

/** Autonomous testing, one ordinary HeroAction per actor turn. */
public final class BlastAutoPlay {

    private static final int ATTACKER_MEMORY_TURNS = 8;
    private static final int LOST_TARGET_TURNS = 8;
    private static final int BLOCKED_TRAVEL_TURNS = 8;

    private static Hero currentHero;
    private static Level currentLevel;
    private static BlastAutoGoal goal;
    private static boolean[] objectiveSafe;
    private static int[] objectiveDistances;
    private static int digging = -1;
    private static int dugTerrain;
    private static final BlastAutoGoalProgress goalProgress = new BlastAutoGoalProgress();
    private static final BlastAutoRoaming roaming = new BlastAutoRoaming(goalProgress::deferred);
    private static final BlastAutoProgressGuard progress = new BlastAutoProgressGuard();
    private static final BlastAutoHarvest harvesting = new BlastAutoHarvest();
    private static final BlastAutoArtifacts artifacts = new BlastAutoArtifacts();
    private static final BlastAutoChasmDisposal chasmDisposal = new BlastAutoChasmDisposal();
    private static Char lastAttacker;
    private static int attackerCell = -1;
    private static int attackerTurns;
    private static Mob combatTarget;
    private static int combatTargetCell = -1;
    private static int lostTargetTurns;
    private static Mob suspendedTarget;
    private static int suspendedTargetCell = -1;
    private static int suspendedTargetTurns;
    private static Mob ignoredTarget;
    private static int ignoredTargetCell = -1;
    private static int lastRetryCell = -1;
    private static String debugDecision;
    private static Pylon crossingPylon;
    private static boolean checkedShop;
    private static String nearbyDebugLoot;
    private static String lastLootTrace;
    private static int repeatedLootTrace;
    private static volatile boolean manualAction;
    private static int pausedVaultDestination = -1;
    private static volatile int interruptedDestination = -1;
    private static int blockedTravelTurns;
    private static volatile Hero manualConfirmationHero;
    private static final AtomicReference<ManualInput> pendingManualInput = new AtomicReference<>();
    private static volatile boolean waitingForInput;
    private static volatile Hero pausedHero;
    // Timed throws stay on the Hero's turn; free commands can preempt mob turns.
    private static final ConcurrentLinkedQueue<BombInput> pendingBombInputs = new ConcurrentLinkedQueue<>();
    private static final Object freeBombLock = new Object();
    private static final ArrayDeque<BombInput> pendingFreeBombInputs = new ArrayDeque<>();
    private static FreeBombActor freeBombActor;

    private abstract static class ManualInput {
        final Hero hero;
        final Level level;

        ManualInput(Hero hero, Level level) {
            this.hero = hero;
            this.level = level;
        }
    }

    private static final class ManualCell extends ManualInput {
        final int destination;

        ManualCell(Hero hero, Level level, int destination) {
            super(hero, level);
            this.destination = destination;
        }
    }

    private static final class ManualRest extends ManualInput {
        final boolean fullRest;

        ManualRest(Hero hero, Level level, boolean fullRest) {
            super(hero, level);
            this.fullRest = fullRest;
        }
    }

    private static final class ManualZap extends ManualInput {
        final Wand wand;
        final Item source;
        final int target;

        ManualZap(Hero hero, Level level, Wand wand, Item source, int target) {
            super(hero, level);
            this.wand = wand;
            this.source = source;
            this.target = target;
        }
    }

    private enum BombAction { PLACE, THROW, DETONATE, TOGGLE }

    private static final class BombInput {
        final BombAction action;
        final int destination;

        BombInput(BombAction action, int destination) {
            this.action = action;
            this.destination = destination;
        }
    }

    /** A single high-priority actor preserves the click order of free bomb commands. */
    private static final class FreeBombActor extends Actor {
        private final Hero hero;
        private final Level level;

        private FreeBombActor(Hero hero, Level level) {
            this.hero = hero;
            this.level = level;
            actPriority = VFX_PRIO;
        }

        @Override
        protected boolean act() {
            BombInput input;
            synchronized (freeBombLock) {
                if (freeBombActor != this) {
                    Actor.remove(this);
                    return true;
                }
                if (!BlastSettings.testAutoPlay()
                        || hero != Dungeon.hero || level != Dungeon.level) {
                    clearFreeBombInputs();
                    return true;
                }
                input = pendingFreeBombInputs.pollFirst();
                if (input == null) {
                    clearFreeBombInputs();
                    return true;
                }
            }

            switch (input.action) {
                case PLACE:
                    BlastBombManiac maniac = BlastBombManiac.current();
                    if (maniac != null) maniac.place();
                    break;
                case DETONATE:
                    BlastRemoteBomb.detonateNext();
                    break;
                case TOGGLE:
                    BlastRemoteBomb.toggleMode();
                    break;
                default:
                    throw new IllegalStateException("Unexpected free bomb action: " + input.action);
            }

            synchronized (freeBombLock) {
                if (freeBombActor == this && pendingFreeBombInputs.isEmpty()) {
                    Actor.remove(this);
                    freeBombActor = null;
                }
            }
            return true;
        }
    }

    private static void clearFreeBombInputs() {
        synchronized (freeBombLock) {
            pendingFreeBombInputs.clear();
            if (freeBombActor != null) {
                Actor.remove(freeBombActor);
                freeBombActor = null;
            }
        }
    }

    private BlastAutoPlay() {}

    public static void onSettingChanged() {
        currentHero = null;
        currentLevel = null;
        goal = null;
        digging = -1;
        goalProgress.reset();
        roaming.reset();
        progress.reset();
        harvesting.reset();
        artifacts.reset();
        chasmDisposal.reset();
        lastAttacker = null;
        attackerCell = -1;
        attackerTurns = 0;
        resetPursuitMemory();
        ignoredTarget = null;
        ignoredTargetCell = -1;
        lastRetryCell = -1;
        lastLootTrace = null;
        repeatedLootTrace = 0;
        BlastAutoShop.resetTrace();
        manualAction = false;
        manualConfirmationHero = null;
        pausedVaultDestination = -1;
        clearInterruptedTravel();
        pendingManualInput.set(null);
        waitingForInput = false;
        if (!BlastSettings.testAutoPlay()) pausedHero = null;
        pendingBombInputs.clear();
        clearFreeBombInputs();
        BlastAutoPickup.reset();
        BlastAutoInteract.clearDoorEntry();
        BlastAutoEquipment.reset();
        BlastAutoTrapClearer.reset();
        BlastAutoSpecialRooms.reset();
        BlastAutoCrystalRooms.resetPhase();
        BlastAutoSacrifice.reset();
        BlastAutoFood.stopFeeding();

        Hero hero = Dungeon.hero;
        BlastTestBuffs.syncHero();
        if (hero == null || Dungeon.level == null) return;
        if (BlastSettings.testAutoPlay()) {
            if (hero.ready) hero.next();
        } else {
            hero.curAction = null;
            hero.lastAction = null;
        }
    }

    public static void onDamage(Hero hero, Object source) {
        if (!BlastSettings.testAutoPlay() || !(source instanceof Char)) return;
        Char attacker = (Char) source;
        if (attacker == hero || attacker.alignment == Char.Alignment.ALLY
                || attacker instanceof NPC
                || (attacker instanceof Mob && avoidEvasiveNeutral(hero, (Mob) attacker))) return;
        resetForLevel(hero);
        if (ignoredTarget == attacker) {
            ignoredTarget = null;
            ignoredTargetCell = -1;
        }
        lastAttacker = attacker;
        attackerCell = attacker.pos;
        attackerTurns = ATTACKER_MEMORY_TURNS;
    }

    /** Preserve player control until a complete multi-turn HeroAction finishes. */
    public static void beginManualAction(Hero hero) {
        if (!BlastSettings.testAutoPlay()) return;
        resetForLevel(hero);
        BlastAutoFood.stopFeeding();
        // Only a new movement order or explicit resume supersedes retained AI travel.
        // Native Hero.handle() keeps lastAction for attacks and interactions.
        if (hero.curAction instanceof HeroAction.Move
                || hero.lastAction instanceof HeroAction.Move) clearInterruptedTravel();
        crossingPylon = null;
        manualAction = true;
        manualConfirmationHero = null;
        resetPursuitMemory();
        roaming.reset();
        progress.reset();
        lastRetryCell = -1;
    }

    /** A newly seen enemy interrupts a manual route; let combat AI run first. */
    public static void interruptManualTravelForCombat(Hero hero) {
        if (!BlastSettings.testAutoPlay() || isPaused() || !manualActionActive(hero)
                || hero.curAction != null || !(hero.lastAction instanceof HeroAction.Move)
                || hero.visibleEnemies() == 0) return;

        int destination = ((HeroAction.Move) hero.lastAction).dst;
        if (!Dungeon.level.insideMap(destination)) {
            throw new IllegalStateException("Interrupted travel destination outside level: " + destination);
        }
        interruptedDestination = destination;
        blockedTravelTurns = 0;
        manualAction = false;
        hero.lastAction = null;
    }

    private static void clearInterruptedTravel() {
        interruptedDestination = -1;
        blockedTravelTurns = 0;
    }

    /** Reuse the auto-play safe path map, never the now-stale native move route. */
    private static boolean resumeInterruptedTravel(Hero hero, boolean[] safe, int[] distances) {
        if (interruptedDestination < 0) return false;
        if (!Dungeon.level.insideMap(interruptedDestination)) {
            throw new IllegalStateException("Retained destination outside level: " + interruptedDestination);
        }
        if (hero.pos == interruptedDestination) {
            clearInterruptedTravel();
            return false;
        }
        int timedStep = vaultTimedStep(hero, interruptedDestination);
        if (timedStep >= 0) {
            blockedTravelTurns = 0;
            queueTimedVaultStep(hero, timedStep);
            return true;
        }
        boolean vault = Dungeon.level instanceof com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
        boolean[] route = vault
                ? progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.VAULT) : safe;
        int[] routeDistances = navigationDistances(hero.pos, safe, distances, route);
        if (route[interruptedDestination] && routeDistances[interruptedDestination] != Integer.MAX_VALUE) {
            blockedTravelTurns = 0;
            progress.intent(vault ? BlastAutoProgressGuard.Intent.VAULT : BlastAutoProgressGuard.Intent.TRAVEL);
            hero.curAction = new HeroAction.Move(firstStep(interruptedDestination, route, routeDistances));
            return true;
        }
        // Allow transient enemies, doors or hazards to clear; never wait indefinitely.
        if (++blockedTravelTurns >= BLOCKED_TRAVEL_TURNS) clearInterruptedTravel();
        return false;
    }

    public static boolean manualActionActive(Hero hero) {
        return currentHero == hero && manualAction;
    }

    /** Keep native suspended manual travel when control returns to auto-play. */
    private static void retainNativeManualTravel(Hero hero) {
        if (!manualActionActive(hero) || isPaused()
                || !(hero.lastAction instanceof HeroAction.Move)) return;
        int destination = ((HeroAction.Move) hero.lastAction).dst;
        if (!Dungeon.level.insideMap(destination)) {
            throw new IllegalStateException("Suspended manual destination outside level: " + destination);
        }
        interruptedDestination = destination;
        blockedTravelTurns = 0;
        hero.lastAction = null;
    }

    public static boolean finishManualAction(Hero hero) {
        if (!manualActionActive(hero) || hero.curAction != null
                || manualConfirmationHero == hero) return false;
        retainNativeManualTravel(hero);
        manualAction = false;
        BlastAutoShop.logControl(hero, isPaused() ? "manual-finished-paused" : "manual-finished");
        return true;
    }

    /** Retain an interrupted manual action until a confirmation window finishes. */
    public static void beginManualConfirmation(Hero hero) {
        if (manualActionActive(hero)) manualConfirmationHero = hero;
    }

    /** Accepting a confirmation lets the native callback resume the saved action. */
    public static void acceptManualConfirmation(Hero hero) {
        if (manualConfirmationHero == hero) manualConfirmationHero = null;
    }

    /** Cancelling the prompt discards the saved action and wakes the hero. */
    public static void cancelManualConfirmation(Hero hero) {
        if (manualConfirmationHero != hero) return;
        manualConfirmationHero = null;
        manualAction = false;
        hero.lastAction = null;
        if (hero == Dungeon.hero && BlastSettings.testAutoPlay()) hero.next();
    }

    /**
     * Map clicks arrive on the render thread. The latest click wins and is
     * interpreted on the actor thread before another automated action.
     */
    public static void requestManualCell(int cell) {
        Hero hero = Dungeon.hero;
        Level level = Dungeon.level;
        if (!BlastSettings.testAutoPlay() || hero == null || level == null) {
            throw new IllegalStateException("Cannot request manual movement without auto-play");
        }
        // Map taps and directional controls may select the unplayable border.
        // Ignore those inputs before they reach the actor thread.
        if (!level.insideMap(cell)) return;
        pendingManualInput.set(new ManualCell(hero, level, cell));
        if (hero.ready) hero.next();
    }

    /** Rest and map clicks share the same latest-input slot. */
    public static void requestManualRest(boolean fullRest) {
        Hero hero = Dungeon.hero;
        Level level = Dungeon.level;
        if (!BlastSettings.testAutoPlay() || hero == null || level == null) {
            throw new IllegalStateException("Cannot request manual rest without auto-play");
        }
        pendingManualInput.set(new ManualRest(hero, level, fullRest));
        if (hero.ready) hero.next();
    }

    /** The render loop wakes the hero once the targeting UI has closed. */
    public static void requestManualZap(Hero hero, Wand wand, Item source, int target) {
        pendingManualInput.set(new ManualZap(hero, Dungeon.level, wand, source, target));
    }

    /** Returns true when native rest or a wand cast owns this turn. */
    public static boolean performManualInput(Hero hero) {
        if (!BlastSettings.testAutoPlay()) return false;
        ManualInput input = pendingManualInput.get();
        if (input instanceof ManualZap && GameScene.manualInputPending()) return false;
        if (!pendingManualInput.compareAndSet(input, null)) return false;
        resetForLevel(hero);
        if (input == null || input.hero != hero || input.level != Dungeon.level) return false;
        BlastAutoInteract.clearDoorEntry();
        if (input instanceof ManualZap) {
            ManualZap zap = (ManualZap) input;
            if (!hero.belongings.contains(zap.source)) return false;
            interruptForItemAction(hero);
            return zap.wand.blastManualZap(hero, zap.source, zap.target);
        }
        progress.reset();
        // Hero.handle() alone decides when a native lastAction is superseded.
        hero.resting = false;
        if (input instanceof ManualRest) {
            retainNativeManualTravel(hero);
            hero.curAction = null;
            manualAction = false;
            manualConfirmationHero = null;
            resetPursuitMemory();
            roaming.reset();
            lastRetryCell = -1;
            hero.rest(((ManualRest) input).fullRest);
            return true;
        }
        ManualCell cell = (ManualCell) input;
        pausedVaultDestination = -1;
        // Route map-click travel through the same one-step hazard checks as auto-play.
        // Native Hero.getCloser() otherwise caches an unsafe path across flame cycles.
        if (Dungeon.level instanceof com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel
                && cell.destination != hero.pos
                && com.shatteredpixel.shatteredpixeldungeon.actors.Actor.findChar(cell.destination) == null
                && Dungeon.level.passable[cell.destination]) {
            if (isPaused()) {
                pausedVaultDestination = cell.destination;
            } else {
                interruptedDestination = cell.destination;
                blockedTravelTurns = 0;
            }
            manualAction = false;
            manualConfirmationHero = null;
            hero.curAction = null;
            hero.lastAction = null;
            return false;
        }
        if (!hero.handle(cell.destination)) {
            throw new IllegalStateException("Queued manual destination was rejected: " + cell.destination);
        }
        return false;
    }

    /** An explicit item action supersedes the last AI movement order. */
    public static void beginItemAction(Hero hero) {
        if (!BlastSettings.testAutoPlay() || BlastAutoFood.isEatingAutomatically()
                || BlastAutoEquipment.isUsingAutomatically()) return;
        interruptForItemAction(hero);
        pendingManualInput.set(null);
    }

    private static void interruptForItemAction(Hero hero) {
        resetForLevel(hero);
        BlastAutoFood.stopFeeding();
        retainNativeManualTravel(hero);
        progress.reset();
        manualAction = false;
        manualConfirmationHero = null;
        hero.curAction = null;
        // Item use may interrupt a current action but must retain saved movement.
        hero.resting = false;
        resetPursuitMemory();
        roaming.reset();
    }

    /** Apply the initial or saved pause state to this run's hero. */
    public static void restorePause(Hero hero, boolean paused) {
        if (paused && hero == null) {
            throw new IllegalArgumentException("Cannot restore pause without a hero");
        }
        pausedHero = paused ? hero : null;
    }

    /** Execute only a player-requested vault route while auto-play is paused. */
    public static boolean performPausedVaultTravel(Hero hero) {
        if (!isPaused() || pausedVaultDestination < 0) return false;
        Level level = Dungeon.level;
        if (!(level instanceof com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel)
                || !level.insideMap(pausedVaultDestination)) {
            pausedVaultDestination = -1;
            return false;
        }
        progress.observe(hero.pos);
        if (hero.pos == pausedVaultDestination) {
            int destination = pausedVaultDestination;
            pausedVaultDestination = -1;
            if (level.heaps.get(destination) != null && !hero.handle(destination)) {
                throw new IllegalStateException("Vault interaction was rejected: " + destination);
            }
            return false;
        }
        int timedStep = vaultTimedStep(hero, pausedVaultDestination);
        if (timedStep >= 0) {
            queueTimedVaultStep(hero, timedStep);
            if (hero.curAction != null) progress.record(hero.pos, timedStep);
            return hero.curAction == null;
        }
        Blob[] hazards = BlastAutoEnvironment.activeHazards(level);
        boolean[] safe = safeCells(hero, hazards,
                BlastAutoEnvironment.activeSpecialBarriers(level));
        safe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.VAULT);
        BlastPerformance.buildDistanceMap(hero.pos, safe);
        int[] distances = PathFinder.distance.clone();
        if (safe[pausedVaultDestination]
                && distances[pausedVaultDestination] != Integer.MAX_VALUE) {
            int step = firstStep(pausedVaultDestination, safe, distances);
            progress.intent(BlastAutoProgressGuard.Intent.VAULT);
            hero.curAction = new HeroAction.Move(step);
            progress.record(hero.pos, step);
            return false;
        }
        pausedVaultDestination = -1;
        return false;
    }

    /** Pause is scoped to the current hero and does not change the enabled setting. */
    public static boolean isPaused() {
        return BlastSettings.testAutoPlay() && pausedHero != null && pausedHero == Dungeon.hero;
    }

    public static void togglePause() {
        if (!BlastSettings.testAutoPlay() || Dungeon.hero == null) {
            throw new IllegalStateException("Cannot toggle disabled auto play");
        }
        boolean resume = isPaused();
        Hero hero = Dungeon.hero;
        if (resume) {
            // Transfer the manual route before autonomous turns may start again.
            if (hero.lastAction instanceof HeroAction.Move) {
                interruptedDestination = ((HeroAction.Move) hero.lastAction).dst;
                blockedTravelTurns = 0;
                hero.lastAction = null;
            }
            pausedHero = null;
        } else {
            // Stop autonomous turns before exposing their destination to the UI.
            BlastAutoFood.stopFeeding();
            pausedHero = hero;
            if (interruptedDestination >= 0) {
                hero.lastAction = new HeroAction.Move(interruptedDestination);
                clearInterruptedTravel();
            }
        }
        BlastLog.debug(resume ? "auto-play-resumed" : "auto-play-paused");
        if (resume && hero.ready && !GameScene.manualInputPending()) {
            hero.next();
        }
    }

    /** The Hero.act caller enters native ready() so its map listener is restored. */
    public static boolean pauseForUser(Hero hero) {
        boolean paused = isPaused() && pausedVaultDestination < 0 && hero.curAction == null
                && !manualActionActive(hero) && pendingBombInputs.isEmpty();
        if (paused) BlastAutoShop.logControl(hero, "paused");
        return paused;
    }

    /** Manual targeting pauses auto play; the game menu no longer does. */
    public static boolean pauseForManualInput(Hero hero) {
        if (!GameScene.manualInputPending()) return false;
        hero.ready = true;
        waitingForInput = true;
        BlastAutoShop.logControl(hero, "waiting-for-input");
        return true;
    }

    /** The render loop wakes the actor after a selection ends or is cancelled. */
    public static void resumeIfInputFinished() {
        if ((!waitingForInput && !(pendingManualInput.get() instanceof ManualZap))
                || GameScene.manualInputPending()) return;
        waitingForInput = false;
        Hero hero = Dungeon.hero;
        if (BlastSettings.testAutoPlay() && hero != null && hero.ready
                && (!isPaused() || !pendingBombInputs.isEmpty()
                || hero.resting || pendingManualInput.get() != null)) hero.next();
    }

    /** Queue tag commands on the actor thread; free actions need not wait for Hero.act. */
    private static void requestBombInput(BombAction action, int destination) {
        Hero hero = Dungeon.hero;
        Level level = Dungeon.level;
        if (hero == null || level == null || !BlastSettings.testAutoPlay()) return;
        resetForLevel(hero);

        // A targeting window must finish before its queued commands can run.
        if (action == BombAction.THROW || GameScene.manualInputPending()) {
            pendingBombInputs.add(new BombInput(action, destination));
        } else {
            synchronized (freeBombLock) {
                pendingFreeBombInputs.addLast(new BombInput(action, destination));
                if (freeBombActor == null) {
                    freeBombActor = new FreeBombActor(hero, level);
                    Actor.add(freeBombActor);
                }
            }
        }
        if (hero.ready && !GameScene.manualInputPending()) hero.next();
    }

    public static void requestBombPlacement() {
        requestBombInput(BombAction.PLACE, -1);
    }

    public static void requestBombThrow(int destination) {
        if (Dungeon.level == null || !Dungeon.level.insideMap(destination)) {
            throw new IllegalArgumentException("Invalid bomb destination: " + destination);
        }
        requestBombInput(BombAction.THROW, destination);
    }

    public static void requestBombDetonation() {
        requestBombInput(BombAction.DETONATE, -1);
    }

    public static void requestBombModeToggle() {
        requestBombInput(BombAction.TOGGLE, -1);
    }

    /** Returns true only for an asynchronous throw that owns the actor turn. */
    public static boolean performBombInput(Hero hero) {
        if (!BlastSettings.testAutoPlay()) return false;
        resetForLevel(hero);
        BombInput input = pendingBombInputs.poll();
        if (input == null) return false;
        manualAction = false;
        manualConfirmationHero = null;
        hero.curAction = null;
        // Bomb actions do not supersede a native interrupted travel destination.
        hero.resting = false;
        switch (input.action) {
            case PLACE:
                BlastBombManiac maniac = BlastBombManiac.current();
                if (maniac != null) maniac.place();
                return false;
            case THROW:
                BlastBombManiac thrower = BlastBombManiac.current();
                return thrower != null && thrower.blastAutoThrow(input.destination);
            case DETONATE:
                BlastRemoteBomb.detonateNext();
                return false;
            case TOGGLE:
                BlastRemoteBomb.toggleMode();
                return false;
            default:
                throw new IllegalStateException("Unknown bomb input: " + input.action);
        }
    }

    /** Retry a blocked action once at the same location, then stop idle looping. */
    public static boolean retryBlockedAction(Hero hero) {
        if (hero.pos == lastRetryCell) return false;
        lastRetryCell = hero.pos;
        return true;
    }

    /** Returns true when auto-play has already started an action's turn. */
    public static boolean chooseAction(Hero hero) {
        long profileStart = BlastPerformance.beginDecision();
        try {
        resetForLevel(hero);
        progress.observe(hero.pos);
        goalProgress.observe(hero.pos);
        if (digging >= 0 && Dungeon.level.map[digging] != dugTerrain) {
            goalProgress.clear();
            goalProgress.completed("terrain-excavated");
        }
        digging = -1;
        BlastAutoPickup.advanceRetries();
        validateGoal(hero, Dungeon.level);
        checkedShop = false;
        boolean started = chooseActionOnce(hero);
        if (!checkedShop && BlastSettings.debugLog()) {
            BlastAutoShop.logControl(hero, "deferred-by-" + debugDecision);
        }
        HeroAction action = hero.curAction;
        if (!(action instanceof HeroAction.PickUp) && !"vault-timed-wait".equals(debugDecision)
                && !"vault-wait".equals(debugDecision)
                && !"movement-cycle-wait".equals(debugDecision)
                && !"auto-goal-wait".equals(debugDecision)) {
            progress.record(hero.pos, action instanceof HeroAction.Move ? action.dst : -1, debugDecision);
        } else {
            progress.preserveHistory();
        }
        if (action instanceof HeroAction.Move && BlastSettings.debugLog()) {
            BlastAutoToxicRoom.logDoorMove(hero.pos, action.dst, debugDecision);
        }
        logNearbyLoot(hero, action, started);
        return started;
    } finally {
            objectiveSafe = null;
            objectiveDistances = null;
            BlastPerformance.finishDecision(profileStart);
        }
    }

    static void onPickupProgress(Item item) {
        progress.clearHistory();
        goalProgress.completed("item-collected");
        if (goal != null && goal.item == item) finishGoal("item-collected");
    }

    static boolean goalDeferred(Object key) {
        return goalProgress.deferred(key);
    }

    static void trackChest(Hero hero, Heap chest, boolean opensNow) {
        if (!BlastAutoQuests.automaticTransition(hero)) return;
        goal = BlastAutoGoal.chest(chest);
        if (opensNow) goalProgress.opening(chest);
    }

    static boolean finishingOrdinaryGoal() {
        return currentLevel == Dungeon.level && currentHero == Dungeon.hero
                && goal != null && goal.kind != BlastAutoGoal.Kind.OBJECTIVE;
    }

    static boolean retainedTask(BlastAutoGoal.Task task, int cell) {
        return currentLevel == Dungeon.level && currentHero == Dungeon.hero
                && goal != null && goal.task == task && goal.cell == cell;
    }

    static boolean retainingTask(BlastAutoGoal.Task task) {
        return currentLevel == Dungeon.level && currentHero == Dungeon.hero
                && goal != null && goal.task == task;
    }

    static boolean taskAvailable(BlastAutoGoal.Task task, int cell, int distance) {
        return distance != Integer.MAX_VALUE
                && (distance == 0 || currentLevel != Dungeon.level || currentHero != Dungeon.hero
                    || !goalDeferred(BlastAutoGoal.key(task, cell)));
    }

    static boolean preferTask(BlastAutoGoal.Task task, int cell, int distance,
                              int best, int bestDistance) {
        if (!taskAvailable(task, cell, distance)) return false;
        boolean retained = retainedTask(task, cell);
        boolean bestRetained = retainedTask(task, best);
        return retained != bestRetained ? retained : distance < bestDistance;
    }

    private static void selectTask(BlastAutoGoal task) {
        if (retainedTask(task.task, task.cell)) return;
        clearGoal();
        goal = task;
    }

    static boolean moveTask(Hero hero, BlastAutoGoal task, int stand, boolean[] safe, int[] distances) {
        return stepTask(hero, task, new HeroAction.Move(firstStep(stand, safe, distances)), distances[stand]);
    }

    static boolean stepTask(Hero hero, BlastAutoGoal task, HeroAction action, int remaining) {
        if (objectiveSafe != null && BlastAutoQuests.automaticTransition(hero)) {
            if (!taskAvailable(task.task, task.cell, remaining)) return false;
            selectTask(task);
            if (!goalMove(hero, action.dst, remaining, objectiveSafe, objectiveDistances)) return false;
            if (action instanceof HeroAction.Mine) {
                digging = action.dst;
                dugTerrain = Dungeon.level.map[digging];
            }
        }
        hero.curAction = action;
        return true;
    }

    static void actOnTask(Hero hero, BlastAutoGoal task) {
        if (objectiveSafe != null && BlastAutoQuests.automaticTransition(hero)) selectTask(task);
    }

    static void completedTask(BlastAutoGoal.Task task, int cell, String reason) {
        goalProgress.completed(reason);
        if (retainedTask(task, cell)) finishGoal(reason);
    }

    static void openingTaskChest(Heap heap) {
        goalProgress.opening(heap);
    }

    private static void clearGoal() {
        if (goal != null && goal.kind == BlastAutoGoal.Kind.FRONTIER) roaming.clearDestination();
        goal = null;
        goalProgress.clear();
    }

    private static void finishGoal(String reason) {
        BlastLog.debug("auto-goal target=" + goal.description() + " state=cleared reason=" + reason);
        clearGoal();
    }

    private static boolean chooseActionOnce(Hero hero) {
        BlastPerformance.phase("hazard");
        debugDecision = "hazard";
        nearbyDebugLoot = null;
        hero.curAction = null;
        hero.lastAction = null;
        hero.resting = false;

        BlastAutoCrystalRooms.updatePhase(hero);
        BlastAutoBlacksmith.finishDownedGuardians(hero);
        Blob[] hazards = BlastAutoEnvironment.activeHazards(Dungeon.level);
        boolean[] specialBarriers = BlastAutoEnvironment.activeSpecialBarriers(Dungeon.level);
        boolean[] safe = safeCells(hero, hazards, specialBarriers);
        progress.refreshHazards(Dungeon.level.length(),
                cell -> BlastAutoEnvironment.hazardousAt(cell, hazards)
                        || specialBarriers[cell]);

        boolean[] pitfall = pendingPitfallCells(hero);
        boolean collapsing = pitfall != null && pitfall[hero.pos];
        // Telegraphs take priority over combat, loot, and other ordinary actions.
        // Preserve the dedicated timing planner for vault machinery.
        if (!hero.rooted && (collapsing || (attackWarningAt(hero.pos)
                && !BlastAutoVault.imminentAttackAt(hero, Dungeon.level)))) {
            for (int offset : PathFinder.NEIGHBOURS8) {
                int cell = hero.pos + offset;
                if (Dungeon.level.insideMap(cell) && safe[cell]
                        && !BlastMovement.shouldUnlock(cell)) {
                    debugDecision = collapsing ? "pitfall-dodge" : "attack-warning-dodge";
                    progress.intent(BlastAutoProgressGuard.Intent.RETREAT);
                    hero.curAction = new HeroAction.Move(cell);
                    BlastLog.debug("auto-dodge " + (collapsing ? "pitfall" : "warning")
                            + " from=" + hero.pos + " to=" + cell);
                    return false;
                }
            }
            if (BlastAutoMobility.escapeHazard(hero, safe)) {
                debugDecision = "artifact-warning-escape";
                progress.hazardousRetreat(hero.pos);
                return true;
            }
        }

        // Vault devices must be destroyed before their warnings trigger a retreat
        // or the timed crossing planner tries to find a safe window.
        if (!collapsing && BlastAutoVault.demolishVisibleSentry(hero, Dungeon.level)) {
            debugDecision = "vault-sentry-demolition";
            return true;
        }

        // Finish toxic-room loot even without protection; generic gas retreat
        // must not interrupt a deliberate crossing.
        BlastAutoSpecialRooms.Action toxicLoot = BlastAutoToxicRoom.continueLoot(
                hero, safe, hazards, specialBarriers);
        if (toxicLoot != BlastAutoSpecialRooms.Action.NONE) {
            debugDecision = "toxic-room-loot";
            return toxicLoot == BlastAutoSpecialRooms.Action.USE;
        }

        int toxicRetreat = BlastAutoTrapClearer.gasRetreatStep(hero, safe);

        // Persistent test invulnerability allows attacking before leaving gas.
        // Only attack from the current tile; failed attacks retain normal retreat.
        // Temporary bomb protection is insufficient for this exception.
        if (hero.buff(BlastTestBuffs.Indestructible.class) != null
                && hero.buff(Burning.class) == null
                && !specialBarriers[hero.pos]
                && (!BlastAutoEnvironment.hazardousAt(hero.pos, hazards)
                        || BlastAutoEnvironment.gasOnlyAt(hero.pos, hazards))
                && (toxicRetreat >= 0 || BlastAutoEnvironment.gasOnlyAt(hero.pos, hazards))) {
            debugDecision = "gas-ranged-bomb";
            if (BlastAutoBombAI.actAgainstRanged(hero)) return true;

            // Do not bypass the sacrificial-fire requirement for melee targets.
            Blob fire = Dungeon.level.blobs.get(SacrificialFire.class);
            boolean sacrificeActive = fire != null && fire.volume > 0
                    && BlastAutoSacrifice.knownFireCell(fire.cur, Dungeon.level.visited,
                            Dungeon.level.mapped, hero.fieldOfView) >= 0;
            if (sacrificeActive) {
                debugDecision = "gas-sacrifice";
                if (BlastAutoBombAI.actAgainstSacrifice(hero, fire.cur)) return true;
            } else {
                debugDecision = "gas-bomb";
                if (BlastAutoBombAI.actAgainstOtherEnemies(hero)) return true;
                debugDecision = "gas-combat";
                BlastAutoCombat.Action attack = BlastAutoCombat.attackIfPossible(hero);
                if (attack != BlastAutoCombat.Action.NONE) {
                    return attack == BlastAutoCombat.Action.STARTED;
                }
            }
        }
        if (toxicRetreat >= 0) {
            debugDecision = "trap-retreat";
            progress.intent(BlastAutoProgressGuard.Intent.RETREAT);
            hero.curAction = new HeroAction.Move(toxicRetreat);
            return false;
        }
        BlastAutoTrapClearer.avoidGasReturn(hero, safe);
        // Compute reachability once, rather than doing up to nine searches per mob.
        BlastPerformance.buildDistanceMap(hero.pos, safe);
        int[] distances = PathFinder.distance.clone();
        if (BlastSettings.debugLog()) {
            nearbyDebugLoot = BlastAutoPickup.nearbyDiagnostic(hero, safe, distances,
                    progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.PICKUP),
                    BlastAutoPickupPolicy::isInstantPickup);
        }
        if (lastRetryCell != hero.pos) lastRetryCell = -1;
        // A suspended pursuit expires while the hero handles another threat.
        if (suspendedTarget != null && ++suspendedTargetTurns > LOST_TARGET_TURNS) {
            suspendedTarget = null;
            suspendedTargetCell = -1;
            suspendedTargetTurns = 0;
        }

        // Extinguish burning in reachable water, but never detour more than four steps.
        if (!hero.rooted && hero.buff(Burning.class) != null && !hero.flying) {
            int waterCell = BlastAutoEnvironment.nearbyWater(hero.pos, Dungeon.level.water, safe, distances);
            if (waterCell >= 0) {
                debugDecision = "burning-water-retreat";
                progress.intent(BlastAutoProgressGuard.Intent.RETREAT);
                hero.curAction = new HeroAction.Move(firstStep(waterCell, safe, distances));
                return false;
            }
        }

        boolean hazardous = BlastAutoEnvironment.hazardousAt(hero.pos, hazards);
        // Finish a planned pylon crossing before the generic retreat can turn it back.
        if (crossingPylon != null && specialBarriers[hero.pos] && !hazardous
                && !hero.rooted && !collapsing && !attackWarningAt(hero.pos)
                && BlastAutoCombat.cavesBossTarget(hero) == crossingPylon
                && crossPylonEnergy(hero, crossingPylon, hazards, specialBarriers)) return false;
        crossingPylon = null;
        // An active sprint deliberately crosses the red floor before the generic retreat check.
        if (!hazardous) {
            BlastAutoSpecialRooms.Action sprint = BlastAutoSentryRoom.continueRun(
                    hero, safe, hazards, specialBarriers);
            if (sprint != BlastAutoSpecialRooms.Action.NONE) {
                debugDecision = "sentry-run";
                return sprint == BlastAutoSpecialRooms.Action.USE;
            }
        }

        // Leave any other environmental hazard before fighting or collecting loot.
        if (!hero.rooted) {
            Level level = Dungeon.level;
            boolean sentryAttack = BlastAutoVault.imminentAttackAt(hero, level);
            if (sentryAttack || hazardous || specialBarriers[hero.pos]) {
                if (!specialBarriers[hero.pos] && BlastAutoVault.nearTimedHazard(hero, level)
                        && !BlastAutoEnvironment.hazardousAt(hero.pos,
                                BlastAutoEnvironment.activeHazards(level, true))) {
                    int step = vaultTimedStep(hero, interruptedDestination);
                    if (step >= 0 && step != hero.pos) {
                        queueTimedVaultStep(hero, step);
                        return false;
                    }
                }
                debugDecision = sentryAttack ? "vault-sentry-retreat" : "hazard-retreat";
                for (int offset : PathFinder.NEIGHBOURS8) {
                    int cell = hero.pos + offset;
                    if (Dungeon.level.insideMap(cell) && safe[cell] && distances[cell] == 1) {
                        progress.hazardousRetreat(hero.pos);
                        progress.intent(BlastAutoProgressGuard.Intent.RETREAT);
                        hero.curAction = new HeroAction.Move(cell);
                        return false;
                    }
                }
                if (specialBarriers[hero.pos] && escapePylonEnergy(hero, hazards, safe)) return false;
                if (!sentryAttack && !specialBarriers[hero.pos]
                        && BlastAutoMobility.escapeHazard(hero, safe)) {
                    debugDecision = "artifact-hazard-escape";
                    progress.hazardousRetreat(hero.pos);
                    return true;
                }
                // With no clean adjacent tile, walk through gas to the nearest
                // reachable clean tile. Other hazards and terrain rules stay blocked.
                if (BlastAutoEnvironment.gasOnlyAt(hero.pos, hazards)) {
                    boolean[] gasEscape = safeCells(hero, hazards, specialBarriers, true);
                    BlastPerformance.buildDistanceMap(hero.pos, gasEscape);
                    int exit = BlastAutoEnvironment.nearestSafeExit(
                            hero.pos, safe, PathFinder.distance);
                    if (exit >= 0) {
                        if (BlastAutoMobility.freezeEscape(hero, PathFinder.distance[exit])) {
                            debugDecision = "artifact-gas-escape";
                            return true;
                        }
                        int step = firstStep(exit, gasEscape, PathFinder.distance);
                        progress.hazardousRetreat(hero.pos);
                        progress.intent(BlastAutoProgressGuard.Intent.RETREAT);
                        hero.curAction = new HeroAction.Move(step);
                        return false;
                    }
                }
            }
        }

        // Cleanse the rare red wraith before any bomb or weapon attack.
        BlastPerformance.phase("grave-spirit");
        debugDecision = "grave-spirit";
        BlastAutoSpecialRooms.Action spirit = BlastAutoGraves.cleanse(hero, safe, distances);
        if (spirit != BlastAutoSpecialRooms.Action.NONE)
            return spirit == BlastAutoSpecialRooms.Action.USE;

        // Finish a dedicated automatic crossing before the room or idle planners.
        BlastAutoSpecialRooms.Action recovery =
                BlastAutoFlight.continueCrossing(hero, safe, hazards, specialBarriers);
        if (recovery != BlastAutoSpecialRooms.Action.NONE) {
            debugDecision = "auto-flight";
            return recovery == BlastAutoSpecialRooms.Action.USE;
        }

        // Finish a levitating crossing before ordinary idle tasks consume its duration.
        BlastPerformance.phase("special-flight");
        debugDecision = "special-flight";
        BlastAutoSpecialRooms.Action flightAction =
                BlastAutoSpecialRooms.continueFlight(
                        hero, safe, distances, hazards, specialBarriers);
        if (flightAction != BlastAutoSpecialRooms.Action.NONE) {
            roaming.clearDestination();
            return flightAction == BlastAutoSpecialRooms.Action.USE;
        }

        // Keep emergency/flight navigation unfiltered. Ordinary tasks share the
        // confirmed cycle exclusion, including combat and optional exploration.
        boolean[] tacticalSafe = safe;
        int[] tacticalDistances = distances;
        objectiveSafe = tacticalSafe;
        objectiveDistances = tacticalDistances;
        boolean trackGoal = BlastAutoQuests.automaticTransition(hero);
        boolean vaultProgress = trackGoal && Dungeon.level instanceof VaultLevel;
        if (trackGoal) goalProgress.refresh(hero.pos, tacticalSafe, tacticalDistances);
        // Vault objectives share doorways. Defer their targets without cutting the doorway.
        if (!vaultProgress) safe = progress.avoidCycle(safe, hero.pos);
        distances = navigationDistances(hero.pos, tacticalSafe, tacticalDistances, safe);

        // Wait for delayed summons, then let existing indestructible combat handle them.
        BlastPerformance.phase("summoning-wait");
        debugDecision = "summoning-wait";
        if (BlastAutoSummoningRoom.awaitWave(hero)) return true;

        BlastPerformance.phase("boss-focus");
        debugDecision = "boss-focus";
        BlastAutoCombat.Action bossAction = focusBoss(hero, safe, distances, hazards, specialBarriers);
        if (bossAction != BlastAutoCombat.Action.NONE) {
            return bossAction == BlastAutoCombat.Action.STARTED;
        }

        // Bombard ranged enemies before sacrificial-fire luring or melee pursuit.
        // The trajectory and blast radius determine whether unseen targets can be hit.
        BlastPerformance.phase("ranged-bomb");
        debugDecision = "ranged-bomb";
        if (BlastAutoBombAI.actAgainstRanged(hero)) return true;

        BlastAutoQuests.Action dust = returnCorpseDust(hero, safe, distances, hazards, specialBarriers);
        if (dust != BlastAutoQuests.Action.NONE) {
            debugDecision = "wandmaker-dust";
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            roaming.clearDestination();
            return dust == BlastAutoQuests.Action.USE;
        }

        // Keep sacrificial-fire luring ahead of bomb attacks on other enemies.
        BlastPerformance.phase("sacrifice");
        debugDecision = "sacrifice";
        BlastAutoSacrifice.Action sacrifice = BlastAutoSacrifice.chooseAction(hero,
                safe, distances, progress.cycleActive(hero.pos));
        if (sacrifice == BlastAutoSacrifice.Action.WAIT) return true;
        if (sacrifice == BlastAutoSacrifice.Action.QUEUED) return false;

        // The crystal mimic can disappear shortly after it takes the first hit.
        BlastPerformance.phase("crystal-mimic");
        debugDecision = "crystal-mimic";
        BlastAutoCombat.Action intercept = BlastAutoCombat.interceptCrystalMimic(hero, safe, distances);
        if (intercept != BlastAutoCombat.Action.NONE) {
            return intercept == BlastAutoCombat.Action.STARTED;
        }

        // Blast-specific tactics are isolated from the portable AI policy.
        BlastPerformance.phase("artifact-combat");
        debugDecision = "artifact-combat";
        if (BlastAutoArtifacts.trainInCombat(hero, safe)) return true;

        BlastPerformance.phase("bomb");
        debugDecision = "bomb";
        if (BlastAutoBombAI.actAgainstOtherEnemies(hero)) return true;

        // A safe, immediately throwable ranged trap can hit a hostile target
        // before ordinary combat consumes the opportunity. Never detour for it.
        BlastPerformance.phase("aimed-trap");
        debugDecision = "aimed-trap";
        if (BlastAutoTrapClearer.chooseAimedAction(hero, safe, distances)
                == BlastAutoTrapClearer.Action.THROW) return true;

        BlastPerformance.phase("artifact-stealth");
        debugDecision = "artifact-stealth";
        if (!hazardous && !specialBarriers[hero.pos] && BlastAutoArtifacts.trainStealth(hero)) return true;

        BlastPerformance.phase("combat");
        debugDecision = "combat";
        BlastAutoCombat.Action combat = BlastAutoCombat.chooseAction(hero, safe, distances);
        if (combat != BlastAutoCombat.Action.NONE) {
            return combat == BlastAutoCombat.Action.STARTED;
        }

        BlastPerformance.phase("combat-fallback");
        if (pursueCavesBoss(hero, hazards, specialBarriers)) return false;

        Mob invulnerable = null;
        Mob hiddenNecromancer = null;
        int hiddenNecromancerGoal = -1;
        int hiddenNecromancerSteps = Integer.MAX_VALUE;
        Mob selected = null;
        int selectedGoal = -1;
        boolean selectedCanMelee = false;
        int selectedPriority = Integer.MAX_VALUE;
        int selectedSteps = Integer.MAX_VALUE;
        int selectedDistance = Integer.MAX_VALUE;

        for (Mob mob : Dungeon.level.mobs) {
            if (!mob.isAlive() || mob.alignment == Char.Alignment.ALLY
                    || isAutoAttackExcluded(mob)
                    || (mob instanceof Pylon && mob.alignment == Char.Alignment.NEUTRAL)
                    || (mob.alignment == Char.Alignment.NEUTRAL && !isAwake(mob))
                    || mob.invisible > 0 || ignored(mob)
                    || hero.isCharmedBy(mob)) continue;

            boolean visible = hero.fieldOfView[mob.pos];
            if (mob.isInvulnerable(Hero.class)) {
                if (visible && isAwake(mob) && (invulnerable == null
                        || Dungeon.level.distance(hero.pos, mob.pos)
                                < Dungeon.level.distance(hero.pos, invulnerable.pos))) {
                    invulnerable = mob;
                }
                continue;
            }
            if (avoidEvasiveNeutral(hero, mob)) continue;

            // Preserve the pre-existing hidden-necromancer fallback without
            // letting an unseen target override any visible threat.
            if (!visible) {
                if (mob instanceof Necromancer && !hero.rooted) {
                    int goal = nearCell(hero.pos, mob.pos, safe, distances);
                    if (goal >= 0 && distances[goal] < hiddenNecromancerSteps) {
                        hiddenNecromancer = mob;
                        hiddenNecromancerGoal = goal;
                        hiddenNecromancerSteps = distances[goal];
                    }
                }
                continue;
            }

            // Visible hostile combat belongs exclusively to BlastAutoCombat.
            // Ordinary neutral creatures retain their previous melee behavior.
            if (mob.alignment == Char.Alignment.ENEMY) continue;
            boolean ranged = BlastAutoSacrifice.isRangedEnemy(mob.getClass());
            boolean adjacent = Dungeon.level.adjacent(hero.pos, mob.pos);
            boolean canMelee = hero.canAttack(mob) && (!ranged || adjacent);
            int goal = canMelee ? -1 : nearCell(hero.pos, mob.pos, safe, distances);
            if (!canMelee && (goal < 0 || hero.rooted)) continue;

            int priority = combatPriority(mob,
                    !ranged && adjacent && mob.state == mob.HUNTING
                            && mob.isTargeting(hero));
            int steps = canMelee ? 0 : distances[goal];
            int distance = Dungeon.level.distance(hero.pos, mob.pos);
            if (betterTarget(priority, steps, distance,
                    selectedPriority, selectedSteps, selectedDistance)) {
                selected = mob;
                selectedGoal = goal;
                selectedCanMelee = canMelee;
                selectedPriority = priority;
                selectedSteps = steps;
                selectedDistance = distance;
            }
        }

        // Rooted heroes cannot chase. Hostile ranged attacks were tried above.
        BlastPerformance.phase("rooted");
        debugDecision = "rooted";
        if (hero.rooted) {
            if (selected != null) {
                rememberCombatTarget(selected);
                if (selectedCanMelee && BlastAutoCombat.meleeCollateralSafe(hero, selected)) {
                    hero.curAction = new HeroAction.Attack(selected);
                    return false;
                }
            }
            // Normal demolition is an idle task; rooted heroes cannot reach it.
            if (BlastAutoBarricade.clearAdjacentWeb(hero)
                    == BlastAutoBarricade.Action.DETONATE) {
                debugDecision = "web";
                return true;
            }
            hero.spendAndNext(Actor.TICK);
            return true;
        }

        BlastPerformance.phase("retreat");
        debugDecision = "retreat";
        if (attackerTurns > 0 && lastAttacker != null
                && lastAttacker.isAlive() && lastAttacker.isInvulnerable(Hero.class)
                && !(lastAttacker instanceof NPC)
                && (!(lastAttacker instanceof Mob) || isAwake((Mob) lastAttacker))) {
            int step = retreatStep(hero, lastAttacker.pos, tacticalSafe, tacticalDistances);
            if (BlastAutoMobility.escapeThreat(hero, lastAttacker.pos, step, tacticalSafe)) {
                debugDecision = "artifact-enemy-escape";
                return true;
            }
            if (step >= 0) {
                progress.intent(BlastAutoProgressGuard.Intent.RETREAT);
                hero.curAction = new HeroAction.Move(step);
            }
            return false;
        }

        // Avoid an adjacent invulnerable foe; a distant one cannot pre-empt combat.
        if (invulnerable != null && Dungeon.level.adjacent(hero.pos, invulnerable.pos)) {
            int step = retreatStep(hero, invulnerable.pos, tacticalSafe, tacticalDistances);
            if (BlastAutoMobility.escapeThreat(hero, invulnerable.pos, step, tacticalSafe)) {
                debugDecision = "artifact-enemy-escape";
                return true;
            }
            if (step >= 0) {
                progress.intent(BlastAutoProgressGuard.Intent.RETREAT);
                hero.curAction = new HeroAction.Move(step);
            }
            return false;
        }

        BlastPerformance.phase("neutral");
        debugDecision = "neutral";
        if (selected != null) {
            rememberCombatTarget(selected);
            if (selectedCanMelee && BlastAutoCombat.meleeCollateralSafe(hero, selected)) {
                hero.curAction = new HeroAction.Attack(selected);
            } else {
                hero.curAction = new HeroAction.Move(firstStep(selectedGoal, safe, distances));
            }
            return false;
        }

        // Native intentional search reveals a visible adjacent secret door in one turn.
        BlastPerformance.phase("secret-search");
        debugDecision = "secret-search";
        if (searchNearbySecretDoor(hero)) return true;

        // Keep pursuing the last observed position before switching to floor loot.
        BlastPerformance.phase("pursuit");
        debugDecision = "pursuit";
        if (pursueLastSeenTarget(hero, safe, distances)) return false;

        BlastPerformance.phase("necromancer");
        debugDecision = "necromancer";
        if (hiddenNecromancer != null) {
            hero.curAction = new HeroAction.Move(
                    firstStep(hiddenNecromancerGoal, safe, distances));
            return false;
        }

        // Each idle task sees only its own failed steps; hazardous retreats affect all.
        // Complete the crystal-path room before ordinary pickup or roaming.
        boolean[] crystalSafe = BlastAutoCrystalRooms.hasRoute()
                ? progress.avoidCycle(safeCells(hero, hazards, specialBarriers, false, true), hero.pos) : safe;
        boolean[] idleSafe = progress.safeFor(
                crystalSafe, hero.pos, BlastAutoProgressGuard.Intent.CRYSTAL);
        int[] idleDistances = navigationDistances(hero.pos, safe, distances, idleSafe);
        BlastPerformance.phase("crystal-path");
        debugDecision = "crystal-path";
        if (BlastAutoCrystalRooms.collect(hero, idleSafe, idleDistances)) {
            progress.intent(BlastAutoProgressGuard.Intent.CRYSTAL);
            return hero.curAction == null;
        }

        // Prepare at the entrance before manual travel can steer back from the fire.
        idleSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.TRAVEL);
        idleDistances = navigationDistances(hero.pos, safe, distances, idleSafe);
        BlastPerformance.phase("vault-purity");
        debugDecision = "vault-purity";
        if (BlastAutoVault.prepareForContinuousFlames(hero, Dungeon.level, idleSafe, idleDistances,
                interruptedDestination)) {
            progress.intent(BlastAutoProgressGuard.Intent.TRAVEL);
            return hero.curAction == null;
        }

        // Resume interrupted player travel after tactical combat and before idle tasks.
        BlastPerformance.phase("manual-route");
        debugDecision = "manual-route";
        if (resumeInterruptedTravel(hero, idleSafe, idleDistances)) return hero.curAction == null;

        boolean safePosition = !hazardous && !specialBarriers[hero.pos]
                && !collapsing && !attackWarningAt(hero.pos);
        boolean safeToUseItem = safePosition && !hasVisibleEnemy(hero);
        // When the mining goals are complete, return before optional loot.
        if (safeToUseItem && BlastAutoQuests.automaticTransition(hero)
                && BlastAutoQuests.miningFinished(hero)) {
            BlastAutoQuests.Action quest = BlastAutoQuests.chooseTravel(hero, idleSafe, idleDistances);
            if (quest != BlastAutoQuests.Action.NONE) {
                roaming.clearDestination();
                debugDecision = "auto-mining-return";
                progress.intent(BlastAutoProgressGuard.Intent.TRAVEL);
                return quest == BlastAutoQuests.Action.USE;
            }
            // Do not mistake a temporary cycle exclusion for a blocked physical route.
            if (BlastAutoFlight.miningExit(hero, tacticalSafe, tacticalDistances, hazards, specialBarriers)) {
                roaming.clearDestination();
                debugDecision = "auto-mining-flight";
                progress.intent(BlastAutoProgressGuard.Intent.TRAVEL);
                return false;
            }
        }

        if (BlastAutoInteract.enterUnlockedDoor(hero,
                progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.INTERACT))) {
            debugDecision = "enter-unlocked-door";
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return false;
        }

        // Use strength potions and equip upgrades before selling spare gear.
        BlastPerformance.phase("equipment");
        debugDecision = "equipment";
        if (BlastAutoEquipment.manage(hero)) return true;

        // Feed only during idle auto-play, after combat and interrupted manual travel.
        // Food.execute owns the animated eating turn and its native time cost.
        BlastPerformance.phase("food");
        debugDecision = "food";
        if (BlastAutoFood.eatIfNeeded(hero)) return true;

        BlastPerformance.phase("torch");
        debugDecision = "torch";
        if (BlastAutoEquipment.lightTorch(hero,
                !BlastAutoEnvironment.hazardousAt(hero.pos, hazards) && !specialBarriers[hero.pos])) return true;

        if (safeToUseItem) {
            BlastPerformance.phase("auto-clear-cleanse");
            debugDecision = "auto-clear-cleanse";
            if (BlastSettings.autoClear() ? BlastAutoClearGear.cleanse(hero)
                    : BlastAutoClearGear.cleanseArtifacts(hero)) return true;
        }
        if (safeToUseItem && BlastSettings.autoClear()) {
            BlastPerformance.phase("progression");
            debugDecision = "auto-progression";
            if (BlastAutoProgression.chooseAction(hero)) return true;
        }
        if (safeToUseItem && BlastSettings.autoClear()) {
            boolean[] questSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.INTERACT);
            int[] questDistances = navigationDistances(hero.pos, safe, distances, questSafe);
            BlastPerformance.phase("quests");
            BlastAutoQuests.Action quest = BlastAutoQuests.chooseTalk(hero, questSafe, questDistances);
            if (quest == BlastAutoQuests.Action.NONE && BlastAutoQuests.vaultActive())
                quest = BlastAutoQuests.chooseTravel(hero, questSafe, questDistances);
            if (quest != BlastAutoQuests.Action.NONE) {
                debugDecision = "auto-quest";
                progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
                roaming.clearDestination();
                return quest == BlastAutoQuests.Action.USE;
            }
        }
        BlastPerformance.phase("divination");
        debugDecision = "divination";
        if (safeToUseItem && safe[hero.pos]
                && BlastAutoAlchemy.divineIfPossible(hero, BlastSettings.autoClear())) return true;

        BlastPerformance.phase("artifact-feed");
        debugDecision = "artifact-feed";
        if (safeToUseItem && BlastAutoArtifacts.feed(hero)) return true;

        // Select spare gear once. Weapons and armor precede alchemy; accessories follow it.
        Item spareGear = null;
        boolean[] gearSafe = null;
        int[] gearDistances = null;
        if (safeToUseItem && chasmDisposal.needsGearCleanup(hero)) {
            gearSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.INTERACT);
            gearDistances = navigationDistances(hero.pos, safe, distances, gearSafe);
            // Preserve the existing auto-clear preference for a reachable shop.
            if (BlastSettings.autoClear()
                    && hero.belongings.backpack.items.size() >= hero.belongings.backpack.capacity()
                    && BlastAutoEquipment.hasSellableSpares(hero)
                    && BlastAutoShop.finishShopping(hero, gearSafe, gearDistances) == BlastAutoShop.Result.ACTION) {
                debugDecision = "auto-clear-shop";
                progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
                roaming.clearDestination();
                return hero.curAction == null;
            }
            spareGear = chasmDisposal.selectGear(hero);
            if (spareGear instanceof MeleeWeapon || spareGear instanceof Armor) {
                BlastAutoChasmDisposal.Action disposal = chasmDisposal.chooseAction(hero, gearSafe, gearDistances, spareGear);
                spareGear = null;
                if (disposal != BlastAutoChasmDisposal.Action.NONE) {
                    debugDecision = disposal == BlastAutoChasmDisposal.Action.SELL ? "sell-gear" : "throw-spare-chasm";
                    roaming.clearDestination();
                    progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
                    return disposal != BlastAutoChasmDisposal.Action.MOVE;
                }
            }
        }

        // Resolve recipe demand before replacing a toolkit in the accessory loadout.
        boolean allowToolkitSwap = safeToUseItem && BlastSettings.autoClear();
        BlastPerformance.phase("alchemy");
        debugDecision = "alchemy";
        if (BlastAutoAlchemy.brewIfPossible(hero, safe[hero.pos], allowToolkitSwap)) return true;
        if (allowToolkitSwap) {
            debugDecision = "auto-clear-gear";
            if (BlastAutoClearGear.equipAccessories(hero)) return true;
        }

        if (spareGear != null) {
            BlastAutoChasmDisposal.Action disposal = chasmDisposal.chooseAction(hero, gearSafe, gearDistances, spareGear);
            if (disposal != BlastAutoChasmDisposal.Action.NONE) {
                debugDecision = disposal == BlastAutoChasmDisposal.Action.SELL ? "sell-gear" : "throw-spare-chasm";
                roaming.clearDestination();
                progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
                return disposal != BlastAutoChasmDisposal.Action.MOVE;
            }
        }

        BlastPerformance.phase("artifact-training");
        debugDecision = "artifact-training";
        if (safeToUseItem && artifacts.trainWhileIdle(hero, safe)) return true;

        // Finish quenching toxic vents before unrelated loot or crystal-door
        // interactions can draw the hero away from the gas room.
        BlastPerformance.phase("toxic-vents");
        debugDecision = "toxic-vents";
        BlastAutoSpecialRooms.Action toxicVents = BlastAutoToxicRoom.chooseAction(
                hero, safe, distances, hazards, specialBarriers);
        if (toxicVents != BlastAutoSpecialRooms.Action.NONE) {
            roaming.clearDestination();
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return toxicVents == BlastAutoSpecialRooms.Action.USE;
        }

        idleSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.INTERACT);
        idleDistances = navigationDistances(hero.pos, safe, distances, idleSafe);
        BlastPerformance.phase("wandmaker-ritual");
        debugDecision = "wandmaker-ritual";
        if (BlastAutoWandmaker.placeCandles(hero, idleSafe, idleDistances)) {
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return hero.curAction == null;
        }

        // Finish local shop transactions before pickups can lead away from the shop.
        BlastPerformance.phase("shop");
        debugDecision = "shop";
        checkedShop = true;
        if (BlastAutoShop.chooseAction(hero, idleSafe, idleDistances)) {
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return hero.curAction == null;
        }

        if (trackGoal && Dungeon.branch == 0 && BlastAutoKeys.held(Dungeon.depth)
                && BlastAutoInteract.chooseKeys(hero, idleSafe, idleDistances)) {
            debugDecision = "auto-key";
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return hero.curAction == null;
        }
        boolean[] pickupSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.PICKUP);
        int[] pickupDistances = navigationDistances(hero.pos, safe, distances, pickupSafe);
        BlastPerformance.phase("pickup");
        debugDecision = "pickup";
        if (trackGoal) {
            if (chooseOrdinaryGoal(hero, pickupSafe, pickupDistances, idleSafe, idleDistances,
                    safe, distances, tacticalSafe, tacticalDistances)) return hero.curAction == null;
        } else if (BlastAutoPickup.chooseAction(hero, pickupSafe, pickupDistances,
                BlastAutoPickupPolicy::isInstantPickup)) {
            progress.intent(BlastAutoProgressGuard.Intent.PICKUP);
            return false;
        }
        idleSafe = pickupSafe;
        idleDistances = pickupDistances;

        // Give reachable resale loot a chance to join the backpack's sale before deferring food.
        BlastPerformance.phase("sell-gear");
        debugDecision = "sell-gear";
        if (BlastAutoEquipment.sellSpares(hero, null)) return true;

        // All normal inventory actions failed. Choose one overflow item by type, not distance alone.
        if (safeToUseItem && BlastSettings.autoClear()) {
            BlastAutoChasmDisposal.Action transfer = chasmDisposal.chooseOverflow(hero, idleSafe, idleDistances);
            if (transfer != BlastAutoChasmDisposal.Action.NONE) {
                debugDecision = transfer == BlastAutoChasmDisposal.Action.SELL ? "sell-gear" : "inventory-overflow";
                roaming.clearDestination();
                progress.intent(BlastAutoProgressGuard.Intent.PICKUP);
                return transfer != BlastAutoChasmDisposal.Action.MOVE;
            }
        }

        idleSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.INTERACT);
        idleDistances = navigationDistances(hero.pos, safe, distances, idleSafe);
        // Mine known dark-gold veins after ordinary pickups, before roaming.
        BlastPerformance.phase("blacksmith-mine");
        debugDecision = "blacksmith-mine";
        if (BlastAutoBlacksmith.mine(hero, idleSafe, idleDistances)) {
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return false;
        }

        if (BlastAutoBlacksmith.attackBoss(hero, idleSafe, idleDistances)) {
            debugDecision = "blacksmith-boss";
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return false;
        }

        // Reuse INTERACT navigation from the unsuccessful mining/boss checks.
        BlastPerformance.phase("interact");
        debugDecision = "interact";
        if (BlastAutoInteract.chooseAction(hero, idleSafe, idleDistances,
                !trackGoal || goal == null)) {
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return hero.curAction == null;
        }

        if (safePosition && BlastAutoBlacksmith.canSeekGold(hero)) {
            Level level = Dungeon.level;
            boolean[] mineSafe = safeCells(hero, hazards, specialBarriers, false, false, false,
                    cell -> level.passable[cell] || BlastAutoBlacksmith.excavatable(level.map[cell]));
            for (Trap trap : level.traps.valueList()) {
                if (!isTrapSafe(trap) && trap.pos != hero.pos) mineSafe[trap.pos] = false;
            }
            mineSafe = progress.safeFor(mineSafe, hero.pos, BlastAutoProgressGuard.Intent.INTERACT);
            if (BlastAutoBlacksmith.seekGold(hero, mineSafe)) {
                roaming.clearDestination();
                debugDecision = "blacksmith-seek-gold";
                progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
                return false;
            }
        }

        // Advance explicit vault milestones before incidental exploration.
        if (chooseVaultProgress(hero, safe, distances, specialBarriers))
            return hero.curAction == null;

        // Open discovered tombs; spawned wraiths go to the existing combat AI.
        BlastPerformance.phase("grave");
        debugDecision = "grave";
        BlastAutoSpecialRooms.Action grave =
                BlastAutoGraves.openTomb(hero, idleSafe, idleDistances);
        if (grave != BlastAutoSpecialRooms.Action.NONE) {
            roaming.clearDestination();
            progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
            return grave == BlastAutoSpecialRooms.Action.USE;
        }

        // Previously seen hidden doors remain investigation targets even after
        // a short corridor stops qualifying as an unexplored roaming frontier.
        // The native introduction forbids finding secrets, so do not approach them.
        if (!SPDSettings.intro()) {
            idleSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.ROAM);
            idleDistances = navigationDistances(hero.pos, safe, distances, idleSafe);
            int secretStand = BlastAutoSecretDoors.nearestStand(hero.pos, Dungeon.level.width(),
                    Dungeon.level.map, Dungeon.level.visited, Dungeon.level.mapped,
                    hero.fieldOfView, idleSafe, idleDistances);
            if (secretStand >= 0) {
                debugDecision = "secret-approach";
                progress.intent(BlastAutoProgressGuard.Intent.ROAM);
                roaming.clearDestination();
                hero.curAction = new HeroAction.Move(firstStep(secretStand, idleSafe, idleDistances));
                return false;
            }
        }

        // Sacrifice patrol is only an idle task. Picking up known loot and
        // opening reachable containers must not be starved by its roaming.
        if (sacrifice == BlastAutoSacrifice.Action.PATROL) {
            debugDecision = "sacrifice-patrol";
            boolean[] patrolSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.ROAM);
            int[] patrolDistances = navigationDistances(hero.pos, safe, distances, patrolSafe);
            BlastAutoSacrifice.Action patrol = BlastAutoSacrifice.patrol(hero,
                    patrolSafe, patrolDistances, progress.cycleActive(hero.pos));
            if (patrol == BlastAutoSacrifice.Action.WAIT) return true;
            if (patrol == BlastAutoSacrifice.Action.QUEUED) {
                progress.intent(BlastAutoProgressGuard.Intent.ROAM);
                return false;
            }
        }

        BlastPerformance.phase("attacker");
        debugDecision = "attacker";
        if (attackerTurns > 0) {
            attackerTurns--;
            if (lastAttacker != null && lastAttacker.isAlive()
                    && lastAttacker.alignment != Char.Alignment.ALLY
                    && !(lastAttacker instanceof NPC)
                    && (!(lastAttacker instanceof Mob)
                        || (!BlastAutoSacrifice.reserve((Mob) lastAttacker)
                            && !BlastAutoWandmaker.deferWraith(hero, (Mob) lastAttacker)
                            && (lastAttacker.alignment != Char.Alignment.NEUTRAL
                                || isAwake((Mob) lastAttacker))
                            && !avoidEvasiveNeutral(hero, (Mob) lastAttacker)))) {
                int goal = nearCell(hero.pos, attackerCell, safe, distances);
                if (goal >= 0) {
                    hero.curAction = new HeroAction.Move(firstStep(goal, safe, distances));
                    return false;
                }
            }
        }

        // Finish crossing timed vault hazards before optional harvesting can reverse course.
        if (chooseTimedVaultAction(hero)) return hero.curAction == null;

        // When the treasure route is clear, use ordinary walking within the room.
        int treasureGoal = vaultProgress ? -1 : BlastAutoVault.timedTreasureGoal(hero, Dungeon.level, safe);
        if (goal == null && treasureGoal >= 0 && treasureGoal != hero.pos && !hero.rooted) {
            boolean[] route = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.VAULT);
            int[] routeDistances = navigationDistances(hero.pos, safe, distances, route);
            if (route[treasureGoal] && routeDistances[treasureGoal] != Integer.MAX_VALUE) {
                debugDecision = "vault-treasure";
                progress.intent(BlastAutoProgressGuard.Intent.VAULT);
                hero.curAction = new HeroAction.Move(firstStep(treasureGoal, route, routeDistances));
                return false;
            }
        }

        // Return travel takes precedence over optional harvesting and trap clearance.
        // If no safe stair action is available, retain the normal obstacle recovery below.
        if (safeToUseItem && BlastSettings.autoClear() && BlastAutoClear.returning(hero)) {
            boolean[] travelSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.TRAVEL);
            int[] travelDistances = navigationDistances(hero.pos, safe, distances, travelSafe);
            if (BlastAutoClear.chooseAction(hero, travelSafe, travelDistances) == BlastAutoClear.Action.MOVE) {
                roaming.clearDestination();
                debugDecision = "auto-clear-return";
                progress.intent(BlastAutoProgressGuard.Intent.TRAVEL);
                return false;
            }
        }

        // Harvesting belongs to ordinary auto-play even when auto-farming is disabled.
        idleSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.HARVEST);
        idleDistances = navigationDistances(hero.pos, safe, distances, idleSafe);
        BlastPerformance.phase("harvest");
        debugDecision = "harvest";
        if (harvest(hero, idleSafe, idleDistances)) {
            progress.intent(BlastAutoProgressGuard.Intent.HARVEST);
            return false;
        }

        // Approach solvable fire and trap rooms before ordinary trap clearing.
        boolean[] roamSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.ROAM);
        int[] roamDistances = navigationDistances(hero.pos, safe, distances, roamSafe);
        idleSafe = roamSafe;
        idleDistances = roamDistances;
        BlastPerformance.phase("special-room");
        debugDecision = "special-room";
        BlastAutoSpecialRooms.Action roomAction =
                BlastAutoSpecialRooms.chooseAction(hero, idleSafe, idleDistances,
                        hazards, specialBarriers);
        if (roomAction != BlastAutoSpecialRooms.Action.NONE) {
            roaming.clearDestination();
            if (roomAction == BlastAutoSpecialRooms.Action.MOVE) {
                progress.intent(BlastAutoProgressGuard.Intent.ROAM);
            }
            return roomAction == BlastAutoSpecialRooms.Action.USE;
        }

        // After finite special-room work, advance a completed floor before optional
        // trap clearance or demolition can repeatedly interrupt travel.
        if (BlastSettings.autoClear() && safeToUseItem) {
            boolean[] travelSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.TRAVEL);
            int[] travelDistances = navigationDistances(hero.pos, safe, distances, travelSafe);
            BlastAutoQuests.Action quest = BlastAutoQuests.chooseTravel(hero, travelSafe, travelDistances);
            if (quest != BlastAutoQuests.Action.NONE) {
                roaming.clearDestination();
                debugDecision = "auto-quest-travel";
                progress.intent(BlastAutoProgressGuard.Intent.TRAVEL);
                return quest == BlastAutoQuests.Action.USE;
            }
            // A temporary cycle exclusion must not make a floor look exhausted.
            BlastAutoClear.Action clearAction = !progress.cycleActive(hero.pos)
                    ? BlastAutoClear.chooseAction(hero, travelSafe, travelDistances)
                    : BlastAutoClear.Action.NONE;
            // Keep the current patrol route while the next required trade is blocked.
            if (clearAction != BlastAutoClear.Action.NONE && clearAction != BlastAutoClear.Action.SHOP_BLOCKED) {
                roaming.clearDestination();
                debugDecision = clearAction == BlastAutoClear.Action.FALL ? "auto-clear-fall" : "auto-clear";
                progress.intent(BlastAutoProgressGuard.Intent.TRAVEL);
                if (clearAction == BlastAutoClear.Action.SHOP) {
                    debugDecision = "auto-clear-shop";
                    return hero.curAction == null;
                }
                return clearAction == BlastAutoClear.Action.FALL;
            }
        }

        // Clear reachable traps using the same ROAM navigation as the special-room check.
        BlastPerformance.phase("trap");
        debugDecision = "trap";
        BlastAutoTrapClearer.Action trapAction = BlastAutoTrapClearer.Action.NONE;
        // Once protected, finish the deliberate step before planning another throw.
        boolean tryPurityFirst = safeToUseItem && BlastSettings.autoClear()
                && hero.buff(com.shatteredpixel.shatteredpixeldungeon.actors.buffs.BlobImmunity.class) != null;
        if (tryPurityFirst) {
            trapAction = BlastAutoTrapClearer.choosePurityAction(hero, idleSafe, idleDistances,
                    hazards, specialBarriers);
        }
        if (trapAction == BlastAutoTrapClearer.Action.NONE) {
            trapAction = BlastAutoTrapClearer.chooseAction(hero, idleSafe, idleDistances);
        }
        if (trapAction == BlastAutoTrapClearer.Action.NONE && safeToUseItem && !tryPurityFirst) {
            trapAction = BlastAutoTrapClearer.choosePurityAction(hero, idleSafe, idleDistances,
                    hazards, specialBarriers);
        }
        if (trapAction != BlastAutoTrapClearer.Action.NONE) {
            roaming.clearDestination();
            if (trapAction == BlastAutoTrapClearer.Action.MOVE) {
                progress.intent(BlastAutoProgressGuard.Intent.ROAM);
            }
            return trapAction == BlastAutoTrapClearer.Action.THROW
                    || trapAction == BlastAutoTrapClearer.Action.DRINK;
        }

        // Barricades and webs block navigation but can be destroyed by ordinary bombs.
        // Keep trap clearance and manual travel above optional demolition.
        BlastPerformance.phase("demolition");
        debugDecision = "demolition";
        BlastAutoBarricade.Action barricadeAction =
                BlastAutoBarricade.chooseAction(hero, idleSafe, idleDistances);
        if (barricadeAction != BlastAutoBarricade.Action.NONE) {
            roaming.clearDestination();
            if (barricadeAction == BlastAutoBarricade.Action.MOVE) {
                progress.intent(BlastAutoProgressGuard.Intent.ROAM);
            }
            return barricadeAction == BlastAutoBarricade.Action.DETONATE;
        }

        // Only planting new grass depends on the separate farming setting.
        BlastPerformance.phase("farm");
        debugDecision = "farm";
        if (BlastSettings.autoFarming() && !BlastSettings.autoClear()) {
            idleSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.FARM);
            idleDistances = navigationDistances(hero.pos, safe, distances, idleSafe);
            BlastAutoFarming.Action farmingAction =
                    BlastAutoFarming.chooseAction(hero, idleSafe, idleDistances);
            if (farmingAction != BlastAutoFarming.Action.NONE) {
                // Farming takes priority and cancels the former wandering target.
                roaming.clearDestination();
                if (farmingAction == BlastAutoFarming.Action.MOVE) {
                    progress.intent(BlastAutoProgressGuard.Intent.FARM);
                }
                return farmingAction != BlastAutoFarming.Action.MOVE;
            }
        }

        // A required task's native completion rule remains pending while its route is suspended.
        if (trackGoal && goal != null && goal.kind == BlastAutoGoal.Kind.OBJECTIVE) {
            goalProgress.suspend(goal, hero.pos, tacticalSafe, tacticalDistances);
            clearGoal();
            boolean[] interactSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.INTERACT);
            int[] interactDistances = navigationDistances(hero.pos, safe, distances, interactSafe);
            if (chooseOrdinaryGoal(hero, pickupSafe, pickupDistances, interactSafe, interactDistances,
                    safe, distances, tacticalSafe, tacticalDistances)) return hero.curAction == null;
        }
        idleSafe = vaultRoamingMap(hero, roamSafe);
        idleDistances = navigationDistances(hero.pos, roamSafe, roamDistances, idleSafe);
        BlastPerformance.phase("roam");
        debugDecision = "roam";
        int step = -1;
        if (trackGoal && goal != null && goal.kind == BlastAutoGoal.Kind.FRONTIER
                && !hero.rooted && idleDistances[goal.cell] != Integer.MAX_VALUE) {
            int next = firstStep(goal.cell, idleSafe, idleDistances);
            if (goalMove(hero, next, idleDistances[goal.cell], tacticalSafe, tacticalDistances)) step = next;
        }
        // An active goal owns ordinary navigation while its route is retried.
        boolean chooseFrontier = step < 0 && (!trackGoal || goal == null);
        if (chooseFrontier && BlastSettings.autoClear() && safeToUseItem && Dungeon.branch == 0
                && Dungeon.level instanceof com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel
                && !Dungeon.level.locked && !BlastAutoClear.returning(hero)) {
            Level level = Dungeon.level;
            int frontier = roaming.chooseFrontier(hero.pos, level.width(), idleSafe, idleDistances,
                    level.visited, level.visited, hero.fieldOfView, level.solid);
            if (frontier >= 0) {
                step = firstStep(frontier, idleSafe, idleDistances);
            } else {
                // Check the unfiltered navigation map too: a temporary progress-guard
                // exclusion must not be mistaken for exhausted exploration.
                int rawFrontier = idleSafe == tacticalSafe && !goalProgress.hasDeferredFrontier() ? frontier
                        : roaming.chooseUnfilteredFrontier(hero.pos, level.width(), tacticalSafe,
                                tacticalDistances, level.visited, level.visited, hero.fieldOfView, level.solid);
                boolean activeHazard = false;
                for (Blob hazard : hazards) {
                    if (hazard != null) {
                        activeHazard = true;
                        break;
                    }
                }
                if (rawFrontier < 0 && BlastAutoEnvironment.activeTrapFreezing(hazards)) {
                    roaming.clearDestination();
                    debugDecision = "cold-trap-wait";
                    hero.spendAndNext(Actor.TICK);
                    return true;
                }
                if (rawFrontier < 0) {
                    // Before abandoning unexplored ground, exhaust the physical crossing options.
                    BlastAutoBarricade.Action breach = BlastAutoBarricade.openBlockedRoute(
                            hero, safe, distances, hazards, specialBarriers);
                    if (breach != BlastAutoBarricade.Action.NONE) {
                        roaming.clearDestination();
                        debugDecision = "blocked-route-breach";
                        progress.intent(BlastAutoProgressGuard.Intent.ROAM);
                        return breach == BlastAutoBarricade.Action.DETONATE;
                    }
                    if (BlastAutoFlight.explore(hero, tacticalSafe, tacticalDistances,
                            hazards, specialBarriers, roaming)) {
                        debugDecision = "auto-flight-explore";
                        roaming.clearDestination();
                        return false;
                    }
                    BlastAutoTrapClearer.Action crossing = BlastAutoTrapClearer.chooseLastResortStep(
                            hero, safe, distances, hazards, specialBarriers);
                    if (crossing != BlastAutoTrapClearer.Action.NONE) {
                        roaming.clearDestination();
                        debugDecision = "trap-last-resort";
                        progress.intent(BlastAutoProgressGuard.Intent.ROAM);
                        return false;
                    }
                }
                if (rawFrontier < 0 && !activeHazard && !progress.cycleActive(hero.pos)) {
                    boolean[] travelSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.TRAVEL);
                    int[] travelDistances = navigationDistances(hero.pos, safe, distances, travelSafe);
                    BlastAutoClear.Action action = BlastAutoClear.chooseAction(hero,
                            travelSafe, travelDistances, true);
                    if (action != BlastAutoClear.Action.NONE && action != BlastAutoClear.Action.SHOP_BLOCKED) {
                        roaming.clearDestination();
                        debugDecision = action == BlastAutoClear.Action.FALL ? "auto-clear-fall"
                                : action == BlastAutoClear.Action.SHOP ? "auto-clear-shop" : "auto-clear-exhausted";
                        progress.intent(BlastAutoProgressGuard.Intent.TRAVEL);
                        return action == BlastAutoClear.Action.FALL
                                || (action == BlastAutoClear.Action.SHOP && hero.curAction == null);
                    }
                }
                if (rawFrontier < 0 && !activeHazard && !progress.cycleActive(hero.pos)
                        && BlastAutoFlight.stairs(hero, tacticalSafe, tacticalDistances,
                                hazards, specialBarriers, false)) {
                    debugDecision = "auto-flight-stairs";
                    roaming.clearDestination();
                    return false;
                }
                step = roamStep(hero, idleSafe, idleDistances);
            }
        } else if (chooseFrontier) {
            if (safeToUseItem && BlastSettings.autoClear() && BlastAutoClear.returning(hero)
                    && BlastAutoFlight.stairs(hero, tacticalSafe, tacticalDistances,
                            hazards, specialBarriers, true)) {
                debugDecision = "auto-flight-return";
                roaming.clearDestination();
                return false;
            }
            step = roamStep(hero, idleSafe, idleDistances);
        }
        if (trackGoal && goal == null && step >= 0 && roaming.hasFrontier()
                && !(Dungeon.level instanceof MiningLevel)) {
            goal = BlastAutoGoal.frontier(roaming.destination());
            if (!goalMove(hero, step, idleDistances[goal.cell], tacticalSafe, tacticalDistances)) step = -1;
        }
        int destination = trackGoal && goal != null && goal.kind == BlastAutoGoal.Kind.FRONTIER
                ? goal.cell : roaming.destination();
        if (safeToUseItem && step >= 0
                && BlastAutoMobility.shortcut(hero, destination, idleSafe, idleDistances)) {
            debugDecision = "artifact-shortcut";
            progress.intent(BlastAutoProgressGuard.Intent.ROAM);
            return true;
        }
        if (safeToUseItem && !hero.flying && !Dungeon.level.locked
                && !(Dungeon.level instanceof com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel)
                && BlastAutoArtifacts.raiseKeyWall(hero, safe, step)) {
            debugDecision = "artifact-key-wall";
            return true;
        }
        if (step >= 0) {
            progress.intent(BlastAutoProgressGuard.Intent.ROAM);
            hero.curAction = new HeroAction.Move(step);
        } else {
            boolean[] stagingSafe = Dungeon.level instanceof VaultLevel
                    ? progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.VAULT) : safe;
            int[] stagingDistances = navigationDistances(hero.pos, safe, distances, stagingSafe);
            int staging = BlastAutoVault.stagingCell(hero, Dungeon.level, stagingSafe, stagingDistances);
            if (staging >= 0 && !hero.rooted) {
                roaming.clearDestination();
                if (staging == hero.pos) {
                    debugDecision = "vault-wait";
                    hero.spendAndNext(Actor.TICK);
                    return true;
                }
                debugDecision = "vault-stage";
                progress.intent(BlastAutoProgressGuard.Intent.VAULT);
                hero.curAction = new HeroAction.Move(firstStep(staging, stagingSafe, stagingDistances));
                return false;
            }
            // If electricity blocks all remaining exploration, let the field expire.
            if (BlastAutoEnvironment.activeElectricity(hazards) != null) {
                debugDecision = "electricity-wait";
                hero.spendAndNext(Actor.TICK);
                return true;
            }
            // The exclusion is temporary. If it cuts the only route, wait for
            // the bounded retry rather than stopping auto-play or leaving the floor.
            if (progress.cycleActive(hero.pos)) {
                debugDecision = "movement-cycle-wait";
                hero.spendAndNext(Actor.TICK);
                return true;
            }
            if (trackGoal && goal != null && !hero.rooted && safePosition) {
                debugDecision = "auto-goal-wait";
                hero.spendAndNext(Actor.TICK);
                return true;
            }
            debugDecision = "idle";
        }
        return false;
    }

    private static boolean chooseOrdinaryGoal(Hero hero, boolean[] pickupSafe, int[] pickupDistances,
                                              boolean[] interactSafe, int[] interactDistances,
                                              boolean[] safe, int[] distances,
                                              boolean[] tacticalSafe, int[] tacticalDistances) {
        Level level = Dungeon.level;
        Heap localChest = null;
        Room room = null;
        if ((goal == null || goal.kind == BlastAutoGoal.Kind.PICKUP) && level instanceof VaultLevel) {
            room = ((VaultLevel) level).room(hero.pos);
            if (room != null) localChest = BlastAutoInteract.localChest(hero, room, interactSafe, interactDistances);
        }

        BlastAutoGoal pickup = BlastAutoPickup.findGoal(hero, pickupSafe, pickupDistances,
                BlastAutoPickupPolicy::isInstantPickup, goal, localChest == null ? null : room);
        if (pickup != null) {
            if (goal != pickup) clearGoal();
            goal = pickup;
            int remaining = pickupDistances[goal.cell];
            if (remaining == 0) {
                if (BlastAutoQuests.makeVaultQuestSpace(hero, goal.item)) return true;
                BlastAutoPickup.preparePickup(hero, goal.heap, goal.item);
                return true;
            }
            if (!hero.rooted) {
                int step = firstStep(goal.cell, pickupSafe, pickupDistances);
                if (goalMove(hero, step, remaining, tacticalSafe, tacticalDistances)) {
                    progress.intent(BlastAutoProgressGuard.Intent.PICKUP);
                    hero.curAction = new HeroAction.Move(step);
                    return true;
                }
            }
        }

        if (goal == null && localChest != null) goal = BlastAutoGoal.chest(localChest);
        if (goal == null || goal.kind == BlastAutoGoal.Kind.OBJECTIVE) return false;

        if (goal.kind == BlastAutoGoal.Kind.CHEST) {
            HeroAction action = BlastAutoInteract.chestAction(hero, goal.heap, interactSafe, interactDistances);
            if (action != null) {
                if (action instanceof HeroAction.OpenChest) goalProgress.opening(goal.heap);
                else {
                    int stand = BlastAutoInteract.nearestStand(level, goal.cell, true, interactSafe, interactDistances);
                    if (!goalMove(hero, action.dst, interactDistances[stand], tacticalSafe, tacticalDistances))
                        return false;
                }
                debugDecision = "auto-chest";
                progress.intent(BlastAutoProgressGuard.Intent.INTERACT);
                hero.curAction = action;
                return true;
            }
        }
        if (goal.kind == BlastAutoGoal.Kind.FRONTIER && !hero.rooted) {
            boolean[] roamSafe = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.ROAM);
            boolean[] route = vaultRoamingMap(hero, roamSafe);
            int[] remaining = navigationDistances(hero.pos, safe, distances, route);
            if (remaining[goal.cell] != Integer.MAX_VALUE) return false;
        }
        if (tryTimedGoal(hero, tacticalSafe, tacticalDistances)) return true;
        if (goal != null && goalProgress.blocked(goal, hero.pos, tacticalSafe, tacticalDistances)) {
            clearGoal();
        }
        return false;
    }

    private static void validateGoal(Hero hero, Level level) {
        if (goal == null) return;
        if (goal.kind == BlastAutoGoal.Kind.FRONTIER) {
            boolean[] mapped = explorationMemory(hero, level);
            if (roaming.pendingFrontier(goal.cell, hero.pos, level.width(), level.visited,
                    mapped, hero.fieldOfView, level.solid)) return;
            if (roaming.frontierRevealed(goal.cell, level.width(), level.visited, mapped, hero.fieldOfView)) {
                goalProgress.completed("frontier-revealed");
                finishGoal("frontier-revealed");
            } else {
                finishGoal("frontier-exhausted");
            }
        } else if (goal.kind == BlastAutoGoal.Kind.PICKUP) {
            if (!BlastAutoPickup.validGoal(hero, goal, BlastAutoPickupPolicy::isInstantPickup))
                finishGoal("target-invalid");
        } else if (goal.kind == BlastAutoGoal.Kind.OBJECTIVE) {
            if (!goal.present()) {
                goalProgress.completed("objective-updated");
                finishGoal("objective-updated");
            }
        } else if (!goal.present()) {
            finishGoal(goal.heap == level.heaps.get(goal.cell) && goal.heap.type == Heap.Type.HEAP
                    ? "chest-opened" : "target-invalid");
        }
    }

    private static boolean goalMove(Hero hero, int step, int remaining, boolean[] safe, int[] distances) {
        if (goalProgress.move(goal, hero.pos, step, remaining, safe, distances)) return true;
        clearGoal();
        return false;
    }

    private static boolean tryTimedGoal(Hero hero, boolean[] safe, int[] distances) {
        if (!(Dungeon.level instanceof VaultLevel) || hero.rooted) return false;
        boolean[] planned = vaultTimedPassable(hero, -1);
        if (planned == null) return false;
        BlastAutoVault.TimedRoutes routes = BlastAutoVault.timedRoutes(hero, Dungeon.level, planned);
        return tryTimedGoal(hero, safe, distances, planned, routes);
    }

    private static boolean tryTimedGoal(Hero hero, boolean[] safe, int[] distances,
                                       boolean[] planned, BlastAutoVault.TimedRoutes routes) {
        Level level = Dungeon.level;
        BlastPerformance.buildDistanceMap(hero.pos, planned);
        int stand = goal.kind == BlastAutoGoal.Kind.CHEST
                ? BlastAutoInteract.nearestStand(level, goal.cell, true, planned, PathFinder.distance)
                : goal.cell;
        if (stand < 0 || stand == hero.pos || PathFinder.distance[stand] == Integer.MAX_VALUE) return false;
        int remaining = PathFinder.distance[stand];
        return followTimedGoal(hero, routes.toward(hero.pos, stand, planned), remaining, safe, distances);
    }

    private static boolean followTimedGoal(Hero hero, int step, int remaining, boolean[] safe, int[] distances) {
        if (step < 0 || step != hero.pos && attackWarningAt(step)) return false;
        if (step == hero.pos) {
            if (!goalProgress.waitForWindow(goal, hero.pos, remaining, safe, distances)) {
                clearGoal();
                return false;
            }
        } else if (!goalMove(hero, step, remaining, safe, distances)) return false;
        BlastAutoProgressGuard.Intent intent = goal.kind == BlastAutoGoal.Kind.CHEST
                ? BlastAutoProgressGuard.Intent.INTERACT : goal.kind == BlastAutoGoal.Kind.PICKUP
                ? BlastAutoProgressGuard.Intent.PICKUP : BlastAutoProgressGuard.Intent.ROAM;
        queueTimedVaultStep(hero, step, intent);
        return true;
    }

    /** Long-press magnifier behavior, only when an adjacent secret door is in view. */
    private static boolean searchNearbySecretDoor(Hero hero) {
        // Native intentional searches cannot reveal secrets during the introduction.
        if (SPDSettings.intro()) return false;
        Level level = Dungeon.level;
        for (int offset : PathFinder.NEIGHBOURS8) {
            int cell = hero.pos + offset;
            if (level.insideMap(cell) && hero.fieldOfView[cell]
                    && level.map[cell] == Terrain.SECRET_DOOR) {
                // search() reports discovery, not whether it consumed a turn.
                hero.search(true);
                return true;
            }
        }
        return false;
    }

    /** Only the existing Debug Log switch enables nearby-loot decision traces. */
    private static void logNearbyLoot(Hero hero, HeroAction action, boolean started) {
        if (!BlastSettings.debugLog() || nearbyDebugLoot == null) {
            lastLootTrace = null;
            repeatedLootTrace = 0;
            return;
        }
        String command;
        if (action instanceof HeroAction.Move) {
            command = "move@" + ((HeroAction.Move) action).dst;
        } else if (action instanceof HeroAction.PickUp) {
            command = "pickup@" + ((HeroAction.PickUp) action).dst;
        } else {
            command = action == null ? (started ? "turn" : "wait")
                    : action.getClass().getSimpleName();
        }
        String trace = "auto-loot pos=" + hero.pos + " "
                + nearbyDebugLoot + " chosen=" + debugDecision + " action=" + command;
        if (trace.equals(lastLootTrace)) {
            if (++repeatedLootTrace < 10) return;
            repeatedLootTrace = 0;
        } else {
            lastLootTrace = trace;
            repeatedLootTrace = 0;
        }
        BlastLog.debug(trace);
    }

    /** Wraiths and targets with at least twice the hero's accuracy qualify. */
    static boolean highEvasion(boolean wraith, int defenseSkill, int attackSkill) {
        return wraith || defenseSkill >= 2L * attackSkill;
    }

    static boolean highEvasion(Hero hero, Mob mob) {
        return highEvasion(mob instanceof Wraith, mob.defenseSkill(hero),
                Math.max(1, Math.round(BlastAutoCombat.estimatedAccuracy(hero, mob,
                        hero.belongings.attackingWeapon(), false))));
    }

    static boolean avoidEvasiveNeutral(Char.Alignment alignment, boolean evasive) {
        return alignment == Char.Alignment.NEUTRAL && evasive;
    }

    private static boolean avoidEvasiveNeutral(Hero hero, Mob mob) {
        return avoidEvasiveNeutral(mob.alignment, highEvasion(hero, mob));
    }

    private static void resetForLevel(Hero hero) {
        if (currentHero == hero && currentLevel == Dungeon.level) return;
        currentHero = hero;
        currentLevel = Dungeon.level;
        crossingPylon = null;
        goal = null;
        digging = -1;
        goalProgress.reset();
        roaming.reset();
        progress.reset();
        harvesting.reset();
        artifacts.reset();
        chasmDisposal.reset();
        lastAttacker = null;
        attackerCell = -1;
        attackerTurns = 0;
        resetPursuitMemory();
        ignoredTarget = null;
        ignoredTargetCell = -1;
        lastRetryCell = -1;
        lastLootTrace = null;
        repeatedLootTrace = 0;
        BlastAutoShop.resetTrace();
        manualAction = false;
        manualConfirmationHero = null;
        clearInterruptedTravel();
        pendingManualInput.set(null);
        waitingForInput = false;
        pendingBombInputs.clear();
        clearFreeBombInputs();
        BlastAutoPickup.reset();
        BlastAutoInteract.clearDoorEntry();
        BlastAutoEquipment.reset();
        BlastAutoTrapClearer.reset();
        BlastAutoSpecialRooms.reset();
        BlastAutoSacrifice.reset();
        BlastAutoFood.stopFeeding();
    }

    /** Priority tiers are independent of distance; route length breaks ties. */
    static int combatPriority(Mob mob, boolean immediateMeleeThreat) {
        if (immediateMeleeThreat) return 0;
        return mob instanceof Thief || BlastAutoSacrifice.isRangedEnemy(mob.getClass())
                ? 1 : 2;
    }

    static boolean betterTarget(int priority, int steps, int distance,
                                int otherPriority, int otherSteps, int otherDistance) {
        return priority < otherPriority
                || (priority == otherPriority && (steps < otherSteps
                || (steps == otherSteps && distance < otherDistance)));
    }

    /** Automatically summoned allies keep the same targeting constraints as the hero. */
    public static boolean canSummonAttack(Char enemy) {
        return enemy instanceof Mob && enemy.alignment == Char.Alignment.ENEMY
                && !isAutoAttackExcluded((Mob) enemy);
    }

    static boolean isAutoAttackExcluded(Mob mob) {
        return isProtectedMob(mob) || BlastAutoSacrifice.reserve(mob);
    }

    /** Service NPCs and scripted targets are protected even during a sacrifice. */
    static boolean isProtectedMob(Mob mob) {
        return mob instanceof NPC || mob instanceof DemonSpawner
                || (BlastAutoBlacksmith.active()
                    && (mob instanceof CrystalSpire
                        || (mob instanceof CrystalGuardian && ((CrystalGuardian) mob).recovering())
                        || (mob instanceof GnollGeomancer
                            && (!BlastAutoBlacksmith.goldGoalMet(Dungeon.hero)
                                || mob.heroShouldInteract()))));
    }

    private static boolean isAwake(Mob mob) {
        return mob.state != mob.SLEEPING;
    }

    static boolean ignored(Mob mob) {
        if (mob != ignoredTarget) return false;
        // A stationary target becomes urgent again when it actively threatens
        // the hero at melee range, even if an earlier chase was abandoned.
        if (mob.pos == ignoredTargetCell) {
            Hero hero = Dungeon.hero;
            if (hero == null || mob.state != mob.HUNTING || !mob.isTargeting(hero)
                    || !Dungeon.level.adjacent(hero.pos, mob.pos)) return true;
        }
        ignoredTarget = null;
        ignoredTargetCell = -1;
        return false;
    }

    static void rememberCombatTarget(Mob mob) {
        rememberCombatTarget(mob, mob.pos);
    }

    static void rememberCombatTarget(Mob mob, int observedCell) {
        if (observedCell < 0 || !Dungeon.level.insideMap(observedCell)) {
            throw new IllegalArgumentException("Invalid last-seen combat cell: " + observedCell);
        }
        // Keep one hidden target in reserve when combat is interrupted.
        if (combatTarget != null && combatTarget != mob && suspendedTarget == null
                && combatTarget.isAlive() && Dungeon.hero != null
                && !Dungeon.hero.fieldOfView[combatTarget.pos]) {
            suspendedTarget = combatTarget;
            suspendedTargetCell = combatTargetCell;
            suspendedTargetTurns = lostTargetTurns;
        }
        combatTarget = mob;
        combatTargetCell = observedCell;
        lostTargetTurns = 0;
    }

    private static void forgetCombatTarget() {
        combatTarget = null;
        combatTargetCell = -1;
        lostTargetTurns = 0;
    }

    private static void resetPursuitMemory() {
        forgetCombatTarget();
        suspendedTarget = null;
        suspendedTargetCell = -1;
        suspendedTargetTurns = 0;
    }

    private static void abandonCombatTarget() {
        ignoredTarget = combatTarget;
        ignoredTargetCell = combatTargetCell;
        forgetCombatTarget();
    }

    /** Short, bounded pursuit of the last *visible* position, with no hidden-position lookup. */
    private static boolean pursueLastSeenTarget(Hero hero, boolean[] safe, int[] distances) {
        if (combatTarget == null && suspendedTarget != null) {
            combatTarget = suspendedTarget;
            combatTargetCell = suspendedTargetCell;
            lostTargetTurns = suspendedTargetTurns;
            suspendedTarget = null;
            suspendedTargetCell = -1;
            suspendedTargetTurns = 0;
        }
        if (combatTarget == null) return false;
        if (!combatTarget.isAlive() || combatTarget.alignment == Char.Alignment.ALLY
                || (combatTarget.alignment == Char.Alignment.NEUTRAL && !isAwake(combatTarget))
                || isAutoAttackExcluded(combatTarget)
                || BlastAutoWandmaker.deferWraith(hero, combatTarget)
                || combatTarget.invisible > 0
                || hero.isCharmedBy(combatTarget)
                || combatTarget.isInvulnerable(Hero.class)
                || avoidEvasiveNeutral(hero, combatTarget)) {
            forgetCombatTarget();
            return false;
        }
        if (hero.fieldOfView[combatTarget.pos]) {
            // A visible but unapproachable enemy is handled by normal targeting.
            forgetCombatTarget();
            return false;
        }

        int goal = nearCell(hero.pos, combatTargetCell, safe, distances);
        lostTargetTurns++;
        if (!canPursue(lostTargetTurns,
                Dungeon.level.distance(hero.pos, combatTargetCell), goal >= 0)) {
            // Avoid a repeated enemy/loot oscillation until this enemy moves or hits us.
            abandonCombatTarget();
            return false;
        }

        hero.curAction = new HeroAction.Move(firstStep(goal, safe, distances));
        return true;
    }

    static boolean canPursue(int unseenTurns, int distance, boolean reachable) {
        return reachable && distance > 1 && unseenTurns <= LOST_TARGET_TURNS;
    }

    static boolean isTrapSafe(Trap trap) {
        return trap == null || !trap.active;
    }

    /** Use native actor-time expiry, not the render-thread fade of a warning icon. */
    static boolean attackWarningAt(int cell) {
        synchronized (TargetedCell.cells) {
            TargetedCell warning = TargetedCell.cells.get(cell);
            return warning != null && warning.time >= Actor.now();
        }
    }

    private static void excludeAttackWarnings(boolean[] safe) {
        synchronized (TargetedCell.cells) {
            float now = Actor.now();
            for (TargetedCell warning : TargetedCell.cells.valueList()) {
                if (warning.time >= now) {
                    safe[warning.pos] = false;
                }
            }
        }
    }

    /** Native delayed pits remain dangerous after their trap tile is disarmed. */
    private static boolean[] pendingPitfallCells(Hero hero) {
        if (hero.flying) return null;
        Level level = Dungeon.level;
        boolean[] danger = null;
        for (PitfallTrap.DelayedPit pit : hero.buffs(PitfallTrap.DelayedPit.class)) {
            if (pit.depth != Dungeon.depth || pit.branch != Dungeon.branch || pit.positions == null)
                continue;
            for (int cell : pit.positions) {
                if (!level.insideMap(cell) || (level.solid[cell] && !level.passable[cell])) continue;
                if (danger == null) danger = new boolean[level.length()];
                danger[cell] = true;
            }
        }
        return danger;
    }

    private static boolean[] safeCells(Hero hero, Blob[] hazards, boolean[] specialBarriers) {
        return safeCells(hero, hazards, specialBarriers, false);
    }

    private static boolean[] safeCells(Hero hero, Blob[] hazards, boolean[] specialBarriers,
                                       boolean allowGas) {
        return safeCells(hero, hazards, specialBarriers, allowGas, false);
    }

    private static boolean[] safeCells(Hero hero, Blob[] hazards, boolean[] specialBarriers,
                                       boolean allowGas, boolean crystalRoute) {
        return safeCells(hero, hazards, specialBarriers, allowGas, crystalRoute, false);
    }

    private static boolean[] safeCells(Hero hero, Blob[] hazards, boolean[] specialBarriers,
                                       boolean allowGas, boolean crystalRoute, boolean planTimedHazards) {
        return safeCells(hero, hazards, specialBarriers, allowGas, crystalRoute, planTimedHazards, null);
    }

    private static boolean[] safeCells(Hero hero, Blob[] hazards, boolean[] specialBarriers,
                                       boolean allowGas, boolean crystalRoute, boolean planTimedHazards,
                                       IntPredicate plannedGround) {
        long profileStart = BlastPerformance.start();
        try {
        Level level = Dungeon.level;
        boolean[] safe = Dungeon.findPassable(hero, level.passable, hero.fieldOfView, false, true).clone();
        boolean phaseEnabled = BlastMovement.enabled();
        boolean purified = hero.buff(BlastTestBuffs.Purity.class) != null;
        boolean cleansed = hero.buff(BlastTestBuffs.Cleansing.class) != null;
        com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.TrapsRoom flightRoom =
                BlastAutoSpecialRooms.flightRoom(level, hero);
        com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretChestChasmRoom chasmRoom =
                BlastAutoChasmRoom.flightRoom(level, hero);

        boolean[] vaultDanger = level instanceof VaultLevel
                ? BlastAutoVault.imminent(hero, level, planTimedHazards) : null;
        boolean[] electricity = BlastAutoEnvironment.electricityDanger(level, hazards);
        int crystalExit = crystalRoute ? BlastAutoCrystalRooms.retreatExit() : -1;
        int crystalDoor = crystalRoute ? BlastAutoCrystalRooms.retreatDoor() : -1;
        for (int cell = 0; cell < safe.length; cell++) {
            boolean crystal = crystalRoute && BlastAutoCrystalRooms.containsActive(cell);
            boolean known = level.visited[cell] || level.mapped[cell] || hero.fieldOfView[cell]
                    || crystal || cell == crystalDoor || cell == crystalExit;
            boolean planned = plannedGround != null && plannedGround.test(cell);
            boolean airborne = known && flightRoom != null
                    && BlastAutoSpecialRooms.flightTile(level, flightRoom, cell);
            airborne |= chasmRoom != null && BlastAutoChasmRoom.flightTile(level, chasmRoom, cell);
            boolean traversable = safe[cell]
                    || (phaseEnabled && (known || planned) && BlastMovement.canPhase(cell))
                    || (crystalRoute && BlastAutoCrystalRooms.mayPhaseDoor(cell))
                    || airborne;
            boolean protectedAvoid = (purified || cleansed) && level.avoid[cell];
            if (!(known || airborne || planned) || !level.insideMap(cell)
                    || (!traversable && !protectedAvoid)) {
                safe[cell] = false;
                continue;
            }
            Trap trap = level.traps.get(cell);
            boolean protectedTrap = (purified || cleansed)
                    && BlastAutoTrapClearer.protectedTrap(trap, purified, cleansed);
            safe[cell] = (traversable || (protectedTrap && protectedAvoid))
                    && (!level.pit[cell] || airborne)
                    && (isTrapSafe(trap) || protectedTrap || airborne)
                    && !AutoPlayPlantSafety.isHarmful(level.plants.get(cell))
                    && (!BlastAutoEnvironment.hazardousAt(cell, hazards)
                        || (allowGas && BlastAutoEnvironment.gasOnlyAt(cell, hazards)))
                    && (electricity == null || !electricity[cell])
                    && !specialBarriers[cell]
                    && (vaultDanger == null || !vaultDanger[cell]);
        }

        // Inspect occupied cells only; per-cell Actor.findChar() is unnecessary.
        boolean allowGhostSwap = safe[hero.pos] && autoRoseGhostSwap(hero);
        for (Char character : Actor.chars()) {
            if (character == hero) continue;
            int cell = character.pos;
            if (allowGhostSwap && safe[cell] && canSwapRoseGhost(hero, character)) continue;
            if (phaseEnabled && character instanceof Sheep && level.passable[cell]
                    && level.insideMap(cell)
                    && (level.visited[cell] || level.mapped[cell] || hero.fieldOfView[cell])
                    && !level.pit[cell] && isTrapSafe(level.traps.get(cell))
                    && !AutoPlayPlantSafety.isHarmful(level.plants.get(cell))
                    && (!BlastAutoEnvironment.hazardousAt(cell, hazards)
                        || (allowGas && BlastAutoEnvironment.gasOnlyAt(cell, hazards)))
                    && (electricity == null || !electricity[cell])
                    && !specialBarriers[cell] && (vaultDanger == null || !vaultDanger[cell])) {
                safe[cell] = true;
            } else {
                safe[cell] = false;
            }
        }
        // Timed vault routes already forecast machinery on each future turn.
        // Do not turn their transient warning icons into permanent route barriers.
        if (!planTimedHazards) excludeAttackWarnings(safe);
        boolean[] pitfall = pendingPitfallCells(hero);
        if (pitfall != null) {
            for (int cell = 0; cell < safe.length; cell++) {
                if (pitfall[cell]) safe[cell] = false;
            }
        }
        safe[hero.pos] = true;
        return safe;
    } finally {
            BlastPerformance.end("safe-cells", profileStart);
        }
    }

    private static boolean autoRoseGhostSwap(Hero hero) {
        return BlastSettings.testAutoPlay() && !isPaused() && !manualActionActive(hero)
                && !hero.rooted && hero.paralysed == 0 && hero.buff(Vertigo.class) == null
                && !Char.hasProp(hero, Char.Property.IMMOVABLE);
    }

    private static boolean canSwapRoseGhost(Hero hero, Char occupant) {
        Level level = Dungeon.level;
        return occupant instanceof GhostHero && occupant.isAlive() && occupant.alignment == Char.Alignment.ALLY
                && !occupant.rooted && occupant.paralysed == 0 && occupant.buff(Vertigo.class) == null
                && !Char.hasProp(occupant, Char.Property.IMMOVABLE) && level.passable[occupant.pos]
                && (!Char.hasProp(occupant, Char.Property.LARGE) || level.openSpace[hero.pos]);
    }

    public static boolean tryRoseGhostSwap(Hero hero, int destination) {
        if (!Dungeon.level.adjacent(hero.pos, destination) || !autoRoseGhostSwap(hero)) return false;
        Char occupant = Actor.findChar(destination);
        return canSwapRoseGhost(hero, occupant) && ((GhostHero) occupant).blastSwap(hero);
    }

    private static BlastAutoCombat.Action focusBoss(Hero hero, boolean[] safe, int[] distances,
                                                    Blob[] hazards, boolean[] specialBarriers) {
        Mob target = BlastAutoCombat.hallsBossTarget(hero);
        if (target == null) target = BlastAutoBlacksmith.geomancerTarget(hero);
        if (target == null) return BlastAutoCombat.Action.NONE;

        GnollGeomancer armored = target instanceof GnollGeomancer && target.heroShouldInteract()
                ? (GnollGeomancer) target : null;
        if (armored == null) {
            if (BlastAutoArtifacts.trainInCombat(hero, safe, target)) return BlastAutoCombat.Action.STARTED;
            BlastAutoCombat.Action attack = BlastAutoCombat.attackBossTarget(hero, target);
            if (attack != BlastAutoCombat.Action.NONE || hero.rooted) return attack;
        }
        BlastAutoCombat.Action approach = approachBoss(hero, target, armored, safe, distances);
        if (approach != BlastAutoCombat.Action.NONE || hero.rooted) return approach;

        // Boss phases can move their objective beyond the lit or explored tiles.
        Level level = Dungeon.level;
        boolean mining = target instanceof GnollGeomancer || target instanceof GnollSapper;
        boolean[] route = safeCells(hero, hazards, specialBarriers, false, false, false,
                cell -> (level.passable[cell] && !level.invalidHeroPos(cell))
                        || (mining && level.map[cell] == Terrain.MINE_BOULDER));
        route = progress.avoidCycle(route, hero.pos);
        BlastPerformance.buildDistanceMap(hero.pos, route);
        return approachBoss(hero, target, armored, route, PathFinder.distance.clone());
    }

    private static BlastAutoCombat.Action approachBoss(Hero hero, Mob target, GnollGeomancer armored,
                                                       boolean[] safe, int[] distances) {
        if (armored == null) return BlastAutoCombat.approachTarget(hero, target, safe, distances);
        return BlastAutoBlacksmith.attackArmoredGeomancer(hero, armored, safe, distances)
                ? BlastAutoCombat.Action.QUEUED : BlastAutoCombat.Action.NONE;
    }

    private static boolean pursueCavesBoss(Hero hero, Blob[] hazards, boolean[] specialBarriers) {
        if (hero.rooted) return false;
        Mob target = BlastAutoCombat.cavesBossTarget(hero);
        if (target == null) return false;

        // The sparks point to the active pylon even when the hero cannot see it.
        // Plan through unexplored floor using the same hazard and occupancy checks.
        Level level = Dungeon.level;
        boolean[] route = safeCells(hero, hazards, specialBarriers, false, false, false,
                cell -> level.passable[cell] && !level.invalidHeroPos(cell));
        route = progress.avoidCycle(route, hero.pos);
        BlastPerformance.buildDistanceMap(hero.pos, route);
        int[] distances = PathFinder.distance;
        int goal = nearCell(hero.pos, target.pos, route, distances);
        if (goal < 0) {
            return target instanceof Pylon && crossPylonEnergy(hero, (Pylon) target, hazards, specialBarriers);
        }

        debugDecision = target instanceof Pylon ? "caves-pylon" : "caves-boss";
        hero.curAction = new HeroAction.Move(firstStep(goal, route, distances));
        return true;
    }

    private static boolean crossPylonEnergy(Hero hero, Pylon pylon, Blob[] hazards, boolean[] charged) {
        Level level = Dungeon.level;
        Blob energy = BlastAutoEnvironment.pylonEnergy(level);
        if (energy == null || energy.volume <= 0) return false;

        boolean[] route = safeCells(hero, hazards, new boolean[level.length()], false, false, false,
                cell -> level.passable[cell] && !level.invalidHeroPos(cell));
        int step = BlastAutoEnvironment.pylonCrossingStep(level, hero.pos, pylon.pos, route, charged);
        if (step < 0) return false;

        crossingPylon = pylon;
        debugDecision = "caves-pylon-crossing";
        hero.curAction = new BlastMovement.PylonStep(step);
        BlastLog.debug("auto-dodge pylon-crossing from=" + hero.pos + " to=" + step + " pylon=" + pylon.pos);
        return true;
    }

    private static boolean escapePylonEnergy(Hero hero, Blob[] hazards, boolean[] safe) {
        Level level = Dungeon.level;
        Blob energy = BlastAutoEnvironment.pylonEnergy(level);
        if (!BlastAutoEnvironment.pylonDanger(energy, level.water[hero.pos], hero.pos)) return false;

        // In the caves arena the special barriers are all from the pylons.
        // Keep terrain, occupancy and all other hazards in the escape map.
        boolean[] escape = safeCells(hero, hazards, new boolean[level.length()]);
        BlastPerformance.buildDistanceMap(hero.pos, escape);
        int exit = BlastAutoEnvironment.nearestSafeExit(hero.pos, safe, PathFinder.distance);
        if (exit < 0) return false;

        int step = firstStep(exit, escape, PathFinder.distance);
        debugDecision = "pylon-escape";
        progress.hazardousRetreat(hero.pos);
        progress.intent(BlastAutoProgressGuard.Intent.RETREAT);
        hero.curAction = new HeroAction.Move(step);
        BlastLog.debug("auto-dodge pylon-escape from=" + hero.pos + " to=" + step + " exit=" + exit);
        return true;
    }

    /** Find a shortest reachable destination at or beside an occupied target. */
    static int nearCell(int origin, int target, boolean[] safe, int[] distances) {
        int goal = -1;
        int shortest = Integer.MAX_VALUE;
        if (target != origin && safe[target] && distances[target] < shortest) {
            goal = target;
            shortest = distances[target];
        }
        for (int offset : PathFinder.NEIGHBOURS8) {
            int cell = target + offset;
            if (!Dungeon.level.insideMap(cell) || cell == origin || !safe[cell]) continue;
            if (distances[cell] < shortest) {
                goal = cell;
                shortest = distances[cell];
            }
        }
        return goal;
    }

    /** Recompute reachability only for tasks with an active step exclusion. */
    private static int[] navigationDistances(int origin, boolean[] safe, int[] distances,
                                             boolean[] taskSafe) {
        long profileStart = BlastPerformance.start();
        try {
        if (taskSafe == safe) return distances;
        BlastPerformance.buildDistanceMap(origin, taskSafe);
        return PathFinder.distance.clone();
    } finally {
            BlastPerformance.end("navigation", profileStart);
        }
    }

    /** Follow the existing distance map backwards instead of running another search. */
    static int firstStep(int goal, boolean[] safe, int[] distances) {
        int cell = goal;
        if (distances[cell] == Integer.MAX_VALUE || distances[cell] == 0) {
            throw new IllegalArgumentException("Unreachable or current auto-play destination: " + goal);
        }
        while (distances[cell] > 1) {
            int previous = -1;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int adjacent = cell + offset;
                if (Dungeon.level.insideMap(adjacent) && safe[adjacent]
                        && distances[adjacent] == distances[cell] - 1) {
                    previous = adjacent;
                    break;
                }
            }
            if (previous < 0) {
                throw new IllegalStateException("Inconsistent auto-play distance map at " + cell);
            }
            cell = previous;
        }
        return cell;
    }

    /** Retreat without entering traps, chasms or non-grass plants. */
    static int retreatStep(Hero hero, int threat, boolean[] safe, int[] distances) {
        int distance = Dungeon.level.distance(hero.pos, threat);
        int step = -1;
        for (int offset : PathFinder.NEIGHBOURS8) {
            int cell = hero.pos + offset;
            if (!Dungeon.level.insideMap(cell) || !safe[cell]) continue;
            int nextDistance = Dungeon.level.distance(cell, threat);
            if (nextDistance > distance) {
                distance = nextDistance;
                step = cell;
            }
        }
        if (step >= 0) return step;

        // If the first escape step must be sideways, use the same distance map.
        int goal = -1;
        int farthest = Dungeon.level.distance(hero.pos, threat);
        for (int cell = 0; cell < safe.length; cell++) {
            if (!safe[cell] || distances[cell] == Integer.MAX_VALUE) continue;
            int nextDistance = Dungeon.level.distance(cell, threat);
            if (nextDistance > farthest) {
                farthest = nextDistance;
                goal = cell;
            }
        }
        return goal < 0 ? -1 : firstStep(goal, safe, distances);
    }

    /** Target safe high grass and beneficial plants before farming or roaming. */
    private static boolean harvest(Hero hero, boolean[] safe, int[] distances) {
        if (hero.flying || hero.rooted || hasVisibleEnemy(hero)) return false;

        Level level = Dungeon.level;
        int crop = harvesting.chooseDestination(hero.pos, safe, distances,
                hero.fieldOfView, hero.canSelfTrample(),
                cell -> BlastAutoHarvest.harvestable(level.map[cell], level.plants.get(cell)));
        if (crop < 0) return false;

        int next = crop == hero.pos ? hero.pos : firstStep(crop, safe, distances);
        hero.curAction = new HeroAction.Move(next);
        roaming.clearDestination();
        return true;
    }

    static boolean hasVisibleEnemy(Hero hero) {
        for (Mob mob : Dungeon.level.mobs) {
            if (mob.isAlive() && mob.alignment == Char.Alignment.ENEMY
                    && mob.invisible <= 0 && hero.fieldOfView[mob.pos]
                    && !isAutoAttackExcluded(mob)
                    && !BlastAutoWandmaker.deferWraith(hero, mob)) return true;
        }
        return false;
    }

    private static BlastAutoQuests.Action returnCorpseDust(Hero hero, boolean[] safe, int[] distances,
                                                           Blob[] hazards, boolean[] barriers) {
        Wandmaker recipient = BlastAutoWandmaker.dustRecipient(hero);
        if (recipient == null) return BlastAutoQuests.Action.NONE;
        if (recipient.canInteract(hero)) {
            if (!recipient.blastQuest(hero)) return BlastAutoQuests.Action.NONE;
            completedTask(BlastAutoGoal.Task.QUEST_NPC, recipient.pos, "corpse-dust-returned");
            return BlastAutoQuests.Action.USE;
        }
        if (goalDeferred(BlastAutoGoal.key(BlastAutoGoal.Task.QUEST_NPC, recipient.pos)))
            return BlastAutoQuests.Action.NONE;

        boolean[] route = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.INTERACT);
        int[] routeDistances = navigationDistances(hero.pos, safe, distances, route);
        int goal = nearCell(hero.pos, recipient.pos, route, routeDistances);
        if (goal < 0) {
            // A known NPC can be across a gap in the explored map. Check each
            // step again on the next turn with current hazards and occupants.
            Level level = Dungeon.level;
            route = safeCells(hero, hazards, barriers, false, false, false,
                    cell -> level.passable[cell] || level.avoid[cell]);
            route = progress.avoidCycle(route, hero.pos);
            route = progress.safeFor(route, hero.pos, BlastAutoProgressGuard.Intent.INTERACT);
            BlastPerformance.buildDistanceMap(hero.pos, route);
            routeDistances = PathFinder.distance;
            goal = nearCell(hero.pos, recipient.pos, route, routeDistances);
            if (goal < 0) return BlastAutoQuests.Action.NONE;
        }
        BlastAutoGoal objective = BlastAutoGoal.objective(BlastAutoGoal.Task.QUEST_NPC, recipient.pos, 1,
                () -> BlastAutoWandmaker.dustRecipient(hero) == recipient);
        return moveTask(hero, objective, goal, route, routeDistances)
                ? BlastAutoQuests.Action.MOVE : BlastAutoQuests.Action.NONE;
    }

    private static boolean chooseVaultProgress(Hero hero, boolean[] safe, int[] distances,
                                               boolean[] specialBarriers) {
        BlastAutoQuests.VaultObjective objective = BlastAutoQuests.vaultObjective(hero);
        if (objective == null || goalDeferred(BlastAutoGoal.key(BlastAutoGoal.Task.VAULT, objective.cell)))
            return false;
        BlastAutoGoal task = BlastAutoGoal.objective(BlastAutoGoal.Task.VAULT, objective.cell, objective.radius,
                () -> {
                    BlastAutoQuests.VaultObjective pending = BlastAutoQuests.vaultObjective(hero);
                    return pending != null && pending.cell == objective.cell && pending.radius == objective.radius;
                });
        Level level = Dungeon.level;
        boolean[] route = progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.VAULT);
        int[] routeDistances = navigationDistances(hero.pos, safe, distances, route);
        int goal = objective.goal(hero, level, route, routeDistances);
        if (goal == hero.pos) return false;
        if (goal >= 0) {
            roaming.clearDestination();
            debugDecision = "vault-objective";
            progress.intent(BlastAutoProgressGuard.Intent.VAULT);
            return moveTask(hero, task, goal, route, routeDistances);
        }

        // Only the active quest may plan through unexplored floor. Reuse the
        // existing hazard forecast and execute only the next checked step.
        boolean[] planned = safeCells(hero, BlastAutoEnvironment.activeHazards(level, true),
                specialBarriers, false, false, true, cell -> level.passable[cell]);
        for (int cell = 0; cell < planned.length; cell++) {
            if (cell != hero.pos && !level.passable[cell]) planned[cell] = false;
        }
        planned = progress.safeFor(planned, hero.pos, BlastAutoProgressGuard.Intent.VAULT);
        BlastPerformance.buildDistanceMap(hero.pos, planned);
        goal = objective.goal(hero, level, planned, PathFinder.distance);
        if (goal < 0 || goal == hero.pos) return false;
        int remaining = PathFinder.distance[goal];
        BlastAutoVault.TimedRoutes routes = BlastAutoVault.timedRoutes(hero, level, planned);
        int step = BlastAutoVault.sentryApproachStep(hero, level, planned, routes);
        if (step < 0) step = routes.toward(hero.pos, goal, planned);
        if (step < 0) return false;
        if (objectiveSafe != null && BlastAutoQuests.automaticTransition(hero)) {
            selectTask(task);
            if (step == hero.pos) {
                if (!goalProgress.waitForWindow(task, hero.pos, remaining, objectiveSafe, objectiveDistances)) {
                    clearGoal();
                    return false;
                }
            } else if (!goalMove(hero, step, remaining, objectiveSafe, objectiveDistances)) return false;
        }
        roaming.clearDestination();
        queueTimedVaultStep(hero, step);
        return true;
    }

    private static int vaultTimedStep(Hero hero, int goal) {
        boolean[] passable = vaultTimedPassable(hero, goal);
        if (passable == null) return -1;
        Level level = Dungeon.level;
        BlastAutoVault.TimedRoutes routes = BlastAutoVault.timedRoutes(hero, level, passable);
        if (goal >= 0 && goal != hero.pos) return routes.toward(hero.pos, goal, passable);
        int treasure = BlastAutoVault.timedTreasureGoal(hero, level, passable);
        int step = treasure < 0 || treasure == hero.pos ? -1 : routes.toward(hero.pos, treasure, passable);
        if (step >= 0) return step;
        int destination = vaultTimedDestination(hero, passable, routes, false);
        return destination < 0 ? -1 : routes.firstStep[destination];
    }

    private static boolean chooseTimedVaultAction(Hero hero) {
        long profileStart = BlastPerformance.start();
        try {
        boolean[] passable = vaultTimedPassable(hero, -1);
        if (passable == null) return false;
        boolean tracked = objectiveSafe != null && BlastAutoQuests.vaultActive();
        if (!tracked) passable = progress.avoidCycle(passable, hero.pos);
        Level level = Dungeon.level;
        BlastAutoVault.TimedRoutes routes = BlastAutoVault.timedRoutes(hero, level, passable);
        int step = BlastAutoVault.sentryApproachStep(hero, level, passable, routes);
        if (step < 0 && goal == null && tracked) {
            BlastAutoGoal treasure = BlastAutoVault.timedTreasure(hero, level, passable);
            if (treasure != null) {
                goal = treasure;
                if (tryTimedGoal(hero, objectiveSafe, objectiveDistances, passable, routes)) return true;
                if (goal == treasure && goalProgress.blocked(goal, hero.pos, objectiveSafe, objectiveDistances))
                    clearGoal();
            }
        } else if (step < 0 && goal == null) {
            int goal = BlastAutoVault.timedTreasureGoal(hero, level, passable);
            if (goal >= 0 && goal != hero.pos) step = routes.toward(hero.pos, goal, passable);
        }
        if (step < 0 && goal == null) {
            int destination = vaultTimedDestination(hero, passable, routes, tracked);
            if (destination >= 0) {
                step = routes.firstStep[destination];
                if (step >= 0 && tracked) {
                    goal = BlastAutoGoal.frontier(destination);
                    return followTimedGoal(hero, step, routes.turns[destination], objectiveSafe, objectiveDistances);
                }
            }
        }
        if (step < 0) return false;
        queueTimedVaultStep(hero, step);
        return true;
    } finally {
            BlastPerformance.end("vault-action", profileStart);
        }
    }

    private static boolean[] vaultTimedPassable(Hero hero, int goal) {
        Level level = Dungeon.level;
        if (hero.rooted) return null;
        Room room = goal < 0 ? BlastAutoVault.timedTreasureRoom(hero, level) : null;
        boolean treasure = room != null && BlastAutoVault.hasTimedTreasure(hero, level, room);
        if (!treasure && !BlastAutoVault.nearTimedHazard(hero, level)) return null;
        boolean[] passable = safeCells(hero, BlastAutoEnvironment.activeHazards(level, true),
                BlastAutoEnvironment.activeSpecialBarriers(level), false, false, true,
                treasure ? cell -> room.inside(level.cellToPoint(cell)) : null);
        return progress.safeFor(passable, hero.pos, BlastAutoProgressGuard.Intent.VAULT);
    }

    private static int vaultTimedDestination(Hero hero, boolean[] passable,
                                             BlastAutoVault.TimedRoutes routes, boolean frontierOnly) {
        Level level = Dungeon.level;
        BlastAutoVault.excludeVentDestinations(hero, level, routes.turns);
        return frontierOnly
                ? roaming.chooseFrontier(hero.pos, level.width(), passable, routes.turns,
                        level.visited, level.visited, hero.fieldOfView, level.solid)
                : roaming.chooseDestination(hero.pos, level.width(), passable, routes.turns,
                        level.visited, level.mapped, hero.fieldOfView, level.solid);
    }

    static void queueTimedVaultStep(Hero hero, int step) {
        queueTimedVaultStep(hero, step, BlastAutoProgressGuard.Intent.VAULT);
    }

    private static void queueTimedVaultStep(Hero hero, int step, BlastAutoProgressGuard.Intent intent) {
        if (step == hero.pos) {
            debugDecision = "vault-timed-wait";
            BlastLog.debug("auto-vault action=wait-timed pos=" + hero.pos);
            hero.spendAndNext(Actor.TICK);
        } else {
            debugDecision = "vault-timed-move";
            progress.intent(intent);
            hero.curAction = new HeroAction.Move(step);
            BlastLog.debug("auto-vault action=move-timed from=" + hero.pos + " to=" + step);
        }
    }

    private static boolean[] vaultRoamingMap(Hero hero, boolean[] safe) {
        return Dungeon.level instanceof VaultLevel && !BlastAutoQuests.vaultActive()
                ? progress.safeFor(safe, hero.pos, BlastAutoProgressGuard.Intent.VAULT) : safe;
    }

    private static boolean[] explorationMemory(Hero hero, Level level) {
        // Auto-clear must actually investigate magically mapped areas, too.
        return BlastSettings.autoClear() && !BlastAutoClear.returning(hero) ? level.visited : level.mapped;
    }

    private static int roamStep(Hero hero, boolean[] safe, int[] distances) {
        long profileStart = BlastPerformance.start();
        try {
        Level level = Dungeon.level;
        if (level instanceof MiningLevel && BlastMovement.enabled()) {
            return roaming.miningStep(hero.pos, level.width(), safe, distances,
                    level.visited, level.mapped, hero.fieldOfView, level.passable, level.solid);
        }
        int goal = roaming.chooseDestination(hero.pos, level.width(), safe, distances,
                level.visited, explorationMemory(hero, level), hero.fieldOfView, level.solid);
        return goal < 0 ? -1 : firstStep(goal, safe, distances);
    } finally {
            BlastPerformance.end("roaming", profileStart);
        }
    }
}
