package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultTokenDoor;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.VaultMirror;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.quest.vault.VaultBossElemental;
import com.shatteredpixel.shatteredpixeldungeon.items.Dewdrop;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DwarfToken;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.EscapeCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.ImpStatue;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Pickaxe;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfSharpshooting;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfWealth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLightning;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfDisintegration;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFireblast;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfFrost;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfCorrosion;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfMagicMissile;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfBlastWave;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfPrismaticLight;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfLivingEarth;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.WandOfWarding;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.MiningLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.quest.vault.VaultFinalRoom;
import com.watabou.utils.PathFinder;

import java.util.Set;

/** Quest orchestration only; combat, mining, pickup and timed hazards remain auto-play tasks. */
public final class BlastAutoQuests {
    enum Action { NONE, MOVE, USE }

    private BlastAutoQuests() {}

    public static boolean automaticTransition(Hero hero) {
        return Dungeon.hero == hero && BlastSettings.testAutoPlay() && BlastSettings.autoClear()
                && !BlastAutoPlay.isPaused() && !BlastAutoPlay.manualActionActive(hero);
    }

    private static boolean ready(Mob mob) {
        if (mob instanceof Ghost) return ((Ghost) mob).blastQuestReady();
        if (mob instanceof Wandmaker) return ((Wandmaker) mob).blastQuestReady();
        if (mob instanceof Blacksmith) return ((Blacksmith) mob).blastQuestReady();
        return mob instanceof Imp && ((Imp) mob).blastQuestReady();
    }

    private static boolean talk(Hero hero, Mob mob) {
        if (mob instanceof Ghost) return ((Ghost) mob).blastQuest(hero);
        if (mob instanceof Wandmaker) return ((Wandmaker) mob).blastQuest(hero);
        if (mob instanceof Blacksmith) return ((Blacksmith) mob).blastQuest(hero);
        if (mob instanceof Imp) return ((Imp) mob).blastQuest(hero);
        throw new IllegalArgumentException("Not a quest NPC");
    }

    static Action chooseTalk(Hero hero, boolean[] safe, int[] distances) {
        if (!automaticTransition(hero) || Dungeon.branch != 0 || BlastAutoClear.returning(hero)
                || hero.rooted || hero.belongings.lostInventory()) return Action.NONE;
        Level level = Dungeon.level;
        BlastAutoGoal.Task task = BlastAutoGoal.Task.QUEST_NPC;
        Mob target = null;
        int stand = -1;
        int shortest = Integer.MAX_VALUE;
        for (Mob mob : level.mobs) {
            if (!mob.isAlive() || !ready(mob)
                    || !(hero.fieldOfView[mob.pos] || level.visited[mob.pos])) continue;
            if (mob.canInteract(hero)) {
                int best = target == null ? -1 : target.pos;
                if (BlastAutoPlay.preferTask(task, mob.pos, 0, best, shortest)) {
                    target = mob;
                    stand = hero.pos;
                    shortest = 0;
                }
                continue;
            }
            for (int offset : PathFinder.NEIGHBOURS8) {
                int cell = mob.pos + offset;
                int best = target == null ? -1 : target.pos;
                if (!level.insideMap(cell) || !safe[cell]
                        || !BlastAutoPlay.preferTask(task, mob.pos, distances[cell], best, shortest)) continue;
                target = mob;
                stand = cell;
                shortest = distances[cell];
            }
        }
        if (target == null) return Action.NONE;
        if (stand == hero.pos) {
            BlastLog.debug("auto-quest action=talk npc=" + target.getClass().getSimpleName());
            if (!talk(hero, target)) return Action.NONE;
            BlastAutoPlay.completedTask(task, target.pos, "quest-interaction");
            return Action.USE;
        }
        Mob recipient = target;
        BlastAutoGoal objective = BlastAutoGoal.objective(task, recipient.pos, 1,
                () -> recipient.isAlive() && level.mobs.contains(recipient) && ready(recipient));
        return BlastAutoPlay.moveTask(hero, objective, stand, safe, distances) ? Action.MOVE : Action.NONE;
    }

    /** High-damage wands first, then other attack wands, with magic missile last among attack wands. */
    static int wandPriority(Wand wand) {
        if (wand instanceof WandOfLightning || wand instanceof WandOfDisintegration
                || wand instanceof WandOfFireblast || wand instanceof WandOfFrost
                || wand instanceof WandOfCorrosion) return 4;
        if (wand instanceof WandOfBlastWave || wand instanceof WandOfPrismaticLight
                || wand instanceof WandOfLivingEarth || wand instanceof WandOfWarding) return 3;
        if (wand instanceof WandOfMagicMissile) return 2;
        return BlastAutoCombat.supportsWand(wand) ? 1 : 0;
    }

    public static Wand wandReward(Wand first, Wand second) {
        int a = wandPriority(first);
        int b = wandPriority(second);
        if (a != b) return a > b ? first : second;
        return first.trueLevel() >= second.trueLevel() ? first : second;
    }

    /** A main-floor quest must not be abandoned by automatic normal descent. */
    static boolean pending(Hero hero) {
        if (Dungeon.branch != 0 || BlastAutoClear.returning(hero)) return false;
        for (Mob mob : Dungeon.level.mobs) {
            if (!mob.isAlive()) continue;
            if (mob instanceof Ghost && ((Ghost) mob).blastQuestPending()) return true;
            if (mob instanceof Wandmaker && ((Wandmaker) mob).blastQuestPending()) return true;
            if (mob instanceof Blacksmith && !Blacksmith.Quest.completed()) return true;
            if (mob instanceof Imp && !Imp.Quest.isOld() && !Imp.Quest.isCompleted()) return true;
        }
        return false;
    }

    public static boolean miningFinished(Hero hero) {
        return BlastAutoBlacksmith.active() && Blacksmith.Quest.bossBeaten()
                && hero.belongings.getItem(Pickaxe.class) != null
                && BlastAutoBlacksmith.goldGoalMet(hero);
    }

    static boolean miningReturnTransition(LevelTransition transition) {
        return transition.destDepth == Dungeon.depth && transition.destBranch == 0
                && transition.type == LevelTransition.Type.BRANCH_ENTRANCE;
    }

    static Action chooseTravel(Hero hero, boolean[] safe, int[] distances) {
        if (!automaticTransition(hero) || hero.rooted || hero.flying
                || hero.belongings.lostInventory() || BlastAutoClear.returning(hero)) return Action.NONE;
        Level level = Dungeon.level;
        if (level instanceof VaultLevel) return finishVault(hero, safe, distances);
        if (level.locked) return Action.NONE;
        boolean mining = level instanceof MiningLevel;
        if (mining ? !miningFinished(hero) : Dungeon.branch != 0) return Action.NONE;
        if (!mining) {
            boolean accepted = false;
            for (Mob mob : level.mobs) {
                if (mob instanceof Blacksmith && Blacksmith.Quest.given()
                        && !Blacksmith.Quest.completed()
                        && hero.belongings.getItem(Pickaxe.class) != null) accepted = true;
                if (mob instanceof Imp && Imp.Quest.given() && !Imp.Quest.isOld()
                        && !Imp.Quest.isCompleted()) accepted = true;
            }
            if (!accepted) return Action.NONE;
        }
        BlastAutoGoal.Task task = BlastAutoGoal.Task.BRANCH;
        int goal = -1;
        int shortest = Integer.MAX_VALUE;
        LevelTransition selected = null;
        for (LevelTransition transition : level.transitions) {
            if (mining ? !miningReturnTransition(transition)
                    : transition.destDepth != Dungeon.depth || transition.destBranch != 1
                        || transition.type != LevelTransition.Type.BRANCH_EXIT) continue;
            int cell = transition.cell();
            if (level.insideMap(cell) && level.passable[cell] && safe[cell]
                    && BlastAutoPlay.preferTask(task, cell, distances[cell], goal, shortest)) {
                goal = cell;
                shortest = distances[cell];
                selected = transition;
            }
        }
        if (goal < 0) return Action.NONE;
        LevelTransition entry = selected;
        BlastAutoGoal objective = BlastAutoGoal.objective(task, goal, 0,
                () -> level.transitions.contains(entry) && (!mining || miningFinished(hero)));
        BlastLog.debug("auto-quest action=" + (mining ? "mining-return" : "branch-enter") + " cell=" + goal);
        if (hero.pos != goal) {
            return BlastAutoPlay.moveTask(hero, objective, goal, safe, distances) ? Action.MOVE : Action.NONE;
        }
        BlastAutoPlay.actOnTask(hero, objective);
        hero.curAction = new HeroAction.LvlTransition(goal);
        return Action.MOVE;
    }

    static boolean vaultActive() {
        return Dungeon.hero != null && automaticTransition(Dungeon.hero)
                && Dungeon.level instanceof VaultLevel;
    }

    /** Native vault milestones; combat and collection still own their actions. */
    static final class VaultObjective {
        final int cell;
        final int radius;

        VaultObjective(int cell, int radius) {
            this.cell = cell;
            this.radius = radius;
        }

        int goal(Hero hero, Level level, boolean[] safe, int[] distances) {
            int best = -1;
            int shortest = Integer.MAX_VALUE;
            int width = level.width();
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int x = cell % width + dx;
                    if (x <= 0 || x >= width - 1) continue;
                    int candidate = cell + dy * width + dx;
                    if (!level.insideMap(candidate) || !level.passable[candidate]
                            || !safe[candidate] || (radius == 3 && candidate == hero.pos)
                            || (radius == 1 && candidate == cell)
                            || distances[candidate] >= shortest) continue;
                    best = candidate;
                    shortest = distances[candidate];
                }
            }
            return best;
        }
    }

    static VaultObjective vaultObjective(Hero hero) {
        if (!vaultActive() || hero.rooted || hero.flying
                || hero.belongings.lostInventory() || BlastAutoClear.returning(hero)) return null;
        VaultLevel level = (VaultLevel) Dungeon.level;
        if (level.locked) return null;
        VaultFinalRoom room = (VaultFinalRoom) level.room(VaultFinalRoom.class);
        if (room == null) throw new IllegalStateException("Vault has no final room");

        if (hero.belongings.getItem(ImpStatue.class) != null) {
            // Reveal the final rewards before finishVault chooses one and exits.
            for (Heap heap : level.heaps.valueList()) {
                if (heap.type == Heap.Type.HEAP && room.inside(level.cellToPoint(heap.pos))
                        && !(heap.seen || hero.fieldOfView[heap.pos]))
                    return new VaultObjective(heap.pos, 0);
            }
            return null;
        }

        for (Mob mob : level.mobs) {
            if (!mob.isAlive() || !(mob instanceof VaultTokenDoor)) continue;
            DwarfToken tokens = hero.belongings.getItem(DwarfToken.class);
            // Before the threshold, ordinary exploration and pickup collect tokens.
            return tokens != null && tokens.quantity() >= 10
                    ? new VaultObjective(mob.pos, 1) : null;
        }
        for (Mob mob : level.mobs) {
            if (mob.isAlive() && mob instanceof VaultMirror && ((VaultMirror) mob).reward != null)
                return new VaultObjective(mob.pos, 1);
        }
        // Native processHeroStep summons the elemental within three cells of
        // the treasure door. Never unlock that door or skip the boss.
        if (!room.elementalWasSummoned())
            return new VaultObjective(level.pointToCell(room.lockedDoor), 3);

        for (Heap heap : level.heaps.valueList()) {
            if (!room.inside(level.cellToPoint(heap.pos))) continue;
            for (Item item : heap.items) {
                if (item instanceof ImpStatue) return new VaultObjective(heap.pos, 0);
            }
        }
        return null;
    }

    static int rewardPriority(Item item) {
        if (item.unique || item.cursed) return 0;
        if (item instanceof RingOfWealth) return 7;
        if (item instanceof AlchemistsToolkit) return 6;
        if (item instanceof HornOfPlenty) return 5;
        if (item instanceof RingOfSharpshooting) return 4;
        if (item instanceof RingOfEnergy) return 3;
        if (item instanceof RingOfHaste) return 2;
        return 1;
    }

    private static boolean canKeepReward(EscapeCrystal crystal, Set<Class<?>> owned, Item item) {
        return !owned.contains(item.getClass()) && rewardPriority(item) > 0 && crystal.blastCanPreserve(item)
                && !(item instanceof Dewdrop)
                && !BlastAutoPickup.bypassesBackpack(item, BlastAutoPickupPolicy::isInstantPickup);
    }

    private static boolean betterReward(Item candidate, Item current) {
        if (current == null) return true;
        int a = rewardPriority(candidate), b = rewardPriority(current);
        return a > b || (a == b && candidate.trueLevel() > current.trueLevel());
    }

    /** Preserve room for the statue and a high-value reward instead of filling with consumables. */
    static boolean reserveVaultSpace(Hero hero, Item item) {
        if (!vaultActive() || item instanceof ImpStatue || item instanceof DwarfToken) return false;
        int free = hero.belongings.backpack.capacity() - hero.belongings.backpack.items.size();
        if (item.stackable) {
            for (Item held : hero.belongings) {
                if (held.isSimilar(item)) return false;
            }
        }
        if (hero.belongings.getItem(ImpStatue.class) == null) {
            return free <= (rewardPriority(item) > 1 ? 1 : 2);
        }
        return false;
    }

    static Item vaultQuestSpare(Hero hero, Item item) {
        if (!(item instanceof ImpStatue || item instanceof DwarfToken) || !vaultActive()
                || hero.belongings.lostInventory()) return null;
        Item spare = null;
        for (Item held : hero.belongings.backpack.items) {
            if (canDropVaultSpare(hero, held) && (spare == null || betterReward(spare, held)))
                spare = held;
        }
        return spare;
    }

    static boolean makeVaultQuestSpace(Hero hero, Item item) {
        if (!(item instanceof ImpStatue || item instanceof DwarfToken)
                || hero.belongings.backpack.canHold(item)) return false;
        Item spare = vaultQuestSpare(hero, item);
        if (spare == null) return false;
        spare.doDrop(hero);
        return true;
    }

    private static Action finishVault(Hero hero, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        // Statue is the native full-score (4000) condition and guarantees the shop.
        if (level.locked || hero.belongings.getItem(ImpStatue.class) == null) return Action.NONE;
        VaultFinalRoom room = (VaultFinalRoom) ((VaultLevel) level).room(VaultFinalRoom.class);
        if (room == null || !room.elementalWasSummoned()) return Action.NONE;
        for (Mob mob : level.mobs) {
            if (mob.isAlive() && mob instanceof VaultBossElemental) return Action.NONE;
        }
        EscapeCrystal crystal = hero.belongings.getItem(EscapeCrystal.class);
        if (crystal == null) return Action.NONE;
        Set<Class<?>> owned = crystal.blastOriginalItemTypes();
        Item best = null;
        for (Item item : hero.belongings) {
            if (canKeepReward(crystal, owned, item) && betterReward(item, best)) best = item;
        }
        Heap targetHeap = null;
        Item target = best;
        Item targetSpare = null;
        boolean targetCollectible = false;
        for (Heap heap : level.heaps.valueList()) {
            if (heap.type != Heap.Type.HEAP) continue;
            int cell = heap.pos;
            boolean finalReward = room.inside(level.cellToPoint(cell));
            if (!BlastAutoPickup.knownLoot(heap.seen, hero.fieldOfView[cell])) {
                // Inspect the whole reward chamber before committing to an irreversible exit.
                if (finalReward) return Action.NONE;
                continue;
            }
            if (!finalReward && (!safe[cell] || distances[cell] == Integer.MAX_VALUE)) continue;
            for (Item item : heap.items) {
                if (!canKeepReward(crystal, owned, item) || !betterReward(item, target)) continue;
                boolean collectible = BlastAutoPickup.canCollectFromHeap(
                        hero, item, BlastAutoPickupPolicy::isInstantPickup);
                Item spare = collectible ? null : vaultRewardSpare(hero, owned, best, item);
                if (!finalReward && !collectible && spare == null) continue;
                target = item;
                targetHeap = heap;
                targetSpare = spare;
                targetCollectible = collectible;
            }
        }
        if (targetHeap != null) {
            int cell = targetHeap.pos;
            if (!safe[cell] || distances[cell] == Integer.MAX_VALUE) return Action.NONE;
            if (hero.pos != cell) {
                Heap rewardHeap = targetHeap;
                Item reward = target;
                BlastAutoGoal objective = BlastAutoGoal.objective(BlastAutoGoal.Task.REWARD, cell, 0,
                        () -> level.heaps.get(cell) == rewardHeap && rewardHeap.items.contains(reward));
                return BlastAutoPlay.moveTask(hero, objective, cell, safe, distances)
                        ? Action.MOVE : Action.NONE;
            }
            if (!targetCollectible) {
                if (targetSpare != null) {
                    targetSpare.execute(hero, Item.AC_DROP);
                    return Action.USE;
                }
                BlastLog.debug("auto-quest action=vault-reward-blocked cell=" + cell);
                return Action.NONE;
            }
            BlastAutoPickup.preparePickup(hero, targetHeap, target);
            return Action.MOVE;
        }
        BlastLog.debug("auto-quest action=vault-return score=4000 reward="
                + (best == null ? "none" : best.getClass().getSimpleName()));
        return crystal.blastEscape(hero, best) ? Action.USE : Action.NONE;
    }

    private static Item vaultRewardSpare(Hero hero, Set<Class<?>> owned, Item best, Item reward) {
        Bag backpack = hero.belongings.backpack;
        if (backpack.items.size() < backpack.capacity() || BlastAutoPickup.waitingForRetry(reward))
            return null;
        for (Item spare : backpack.items) {
            if (spare != best && canDropVaultSpare(hero, spare)
                    && (owned.contains(spare.getClass()) || rewardPriority(spare) < rewardPriority(reward)))
                return spare;
        }
        return null;
    }

    private static boolean canDropVaultSpare(Hero hero, Item item) {
        return !item.unique && !(item instanceof Bag) && !item.isEquipped(hero)
                && !Dungeon.quickslot.contains(item);
    }
}
