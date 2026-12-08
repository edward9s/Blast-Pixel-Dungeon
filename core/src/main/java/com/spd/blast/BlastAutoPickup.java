package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Barrier;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.LostInventory;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.items.Amulet;
import com.shatteredpixel.shatteredpixeldungeon.items.Dewdrop;
import com.shatteredpixel.shatteredpixeldungeon.items.EnergyCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KingsCrown;
import com.shatteredpixel.shatteredpixeldungeon.items.LostBackpack;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.Key;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CeremonialCandle;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.CorpseDust;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Embers;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.EscapeCrystal;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.ImpStatue;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DarkGold;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.DwarfToken;
import com.shatteredpixel.shatteredpixeldungeon.items.quest.Pickaxe;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.TrinketCatalyst;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.SpiritBow;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;

import java.util.IdentityHashMap;
import java.util.function.Predicate;

/** Portable SPD floor-loot policy; Blast-specific bombs live elsewhere. */
public final class BlastAutoPickup {
    private static final int RETRY_TURNS = 20;
    // DriedRose's native petal upgrade cap.
    private static final int MAX_ROSE_LEVEL = 10;
    private static Hero currentHero;
    private static Level currentLevel;
    private static Item attemptedItem;
    private static HeroAction.PickUp attemptedAction;
    private static final IdentityHashMap<Item, Integer> retries = new IdentityHashMap<>();

    private BlastAutoPickup() {}

    public static void reset() {
        currentHero = null;
        currentLevel = null;
        attemptedItem = null;
        attemptedAction = null;
        retries.clear();
    }

    /** Combine automatic gear sales with native pickup after reaching the selected item. */
    public static boolean pickUp(Hero hero, Item item, int cell) {
        return isAttempt(hero, item, cell) ? BlastAutoEquipment.pickUp(hero, item) : item.doPickUp(hero);
    }

    /** Clear the automatic action after a successful native pickup. */
    public static void onPickupSuccess(Hero hero, Item item, int cell) {
        if (isAttempt(hero, item, cell)) {
            attemptedItem = null;
            attemptedAction = null;
            BlastAutoPlay.onPickupProgress(item);
        }
    }

    /** Only native pickup failure starts a retry cooldown. */
    public static void onPickupFailure(Hero hero, Item item, int cell) {
        if (isAttempt(hero, item, cell)) {
            attemptedItem = null;
            attemptedAction = null;
            retries.put(item, RETRY_TURNS);
        }
    }

    private static boolean isAttempt(Hero hero, Item item, int cell) {
        return attemptedAction != null && hero.curAction == attemptedAction
                && hero == currentHero && Dungeon.level == currentLevel
                && item == attemptedItem && cell == attemptedAction.dst;
    }

    static void advanceRetries() {
        retries.replaceAll((item, turns) -> turns - 1);
        retries.values().removeIf(turns -> turns <= 0);
    }

    static boolean waitingForRetry(Item item) {
        return retries.containsKey(item);
    }

    static boolean knownLoot(boolean seen, boolean visible) {
        return seen || visible;
    }

    /** One action at a time, using the existing distance map and native pickup. */
    public static boolean chooseAction(Hero hero, boolean[] safe, int[] distances,
                                       Predicate<Item> instantPickup) {
        BlastAutoGoal goal = findGoal(hero, safe, distances, instantPickup, null, null);
        if (goal == null) return false;
        act(hero, goal, safe, distances);
        return true;
    }

    static BlastAutoGoal findGoal(Hero hero, boolean[] safe, int[] distances,
                                  Predicate<Item> instantPickup, BlastAutoGoal current, Room room) {
        Level level = Dungeon.level;
        if (currentHero != hero || currentLevel != level) {
            reset();
            currentHero = hero;
            currentLevel = level;
        }
        if (instantPickup == null) {
            throw new IllegalArgumentException("Instant-pickup policy is required");
        }
        if (safe.length != level.length() || distances.length != level.length()) {
            throw new IllegalArgumentException("Invalid auto-pickup distance map");
        }

        int shortest = Integer.MAX_VALUE;
        // Only a higher-priority pickup preempts a chest or exploration.
        boolean objective = current != null && current.kind == BlastAutoGoal.Kind.OBJECTIVE;
        int bestPriority = current != null && current.kind != BlastAutoGoal.Kind.PICKUP && !objective ? 1 : 0;
        Bag backpack = hero.belongings.backpack;
        boolean lastSlot = backpack.capacity() - backpack.items.size() == 1;
        Item nearestItem = null;
        Heap nearestHeap = null;
        boolean retained = false;
        if (current != null && current.kind == BlastAutoGoal.Kind.PICKUP
                && validGoal(hero, current, instantPickup)) {
            int cell = current.cell;
            boolean recovery = BlastAutoTrapClearer.recoverTrapItem(level.traps.get(cell), current.item);
            bestPriority = recovery ? 2 : pickupPriority(current.item);
            retained = true;
            if (canApproach(hero, current.heap, safe, distances)) {
                nearestHeap = current.heap;
                nearestItem = current.item;
                shortest = distances[cell];
            }
        }

        for (Heap heap : level.heaps.valueList()) {
            if (!canApproach(hero, heap, safe, distances)) continue;
            int cell = heap.pos;
            boolean outsideRoom = room != null && !room.inside(level.cellToPoint(cell));
            for (Item item : heap.items) {
                boolean recovery = BlastAutoTrapClearer.recoverTrapItem(level.traps.get(cell), item);
                int priority = recovery ? 2 : pickupPriority(item);
                if ((outsideRoom && priority == 0) || (objective && !required(item))
                        || priority < bestPriority
                        || (priority == bestPriority && (retained || distances[cell] >= shortest))
                        || BlastAutoPlay.goalDeferred(item)
                        || !eligible(hero, cell, item, recovery, lastSlot, instantPickup)) continue;
                shortest = distances[cell];
                bestPriority = priority;
                nearestItem = item;
                nearestHeap = heap;
                retained = false;
            }
        }

        if (retained) return nearestHeap == null ? null : current;
        return nearestHeap == null ? null : BlastAutoGoal.pickup(nearestHeap, nearestItem);
    }

    static boolean validGoal(Hero hero, BlastAutoGoal goal, Predicate<Item> instantPickup) {
        return goal.present() && canTarget(hero, goal.cell, goal.item, instantPickup);
    }

    static boolean canTarget(Hero hero, int cell, Item item, Predicate<Item> instantPickup) {
        Bag pack = hero.belongings.backpack;
        boolean recovery = BlastAutoTrapClearer.recoverTrapItem(Dungeon.level.traps.get(cell), item);
        return eligible(hero, cell, item, recovery,
                pack.capacity() - pack.items.size() == 1, instantPickup);
    }

    private static boolean canApproach(Hero hero, Heap heap, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        int cell = heap.pos;
        return heap.type == Heap.Type.HEAP && !heap.isEmpty() && level.insideMap(cell)
                && !BlastAutoTrapClearer.holdingDoorOpen(cell)
                && !BlastAutoToxicRoom.holdingDoorOpen(cell)
                && knownLoot(heap.seen, hero.fieldOfView[cell])
                && safe[cell] && distances[cell] != Integer.MAX_VALUE;
    }

    private static boolean eligible(Hero hero, int cell, Item item, boolean recovery,
                                    boolean lastSlot, Predicate<Item> instantPickup) {
        return !BlastAutoCrystalRooms.isStaged(item)
                && !BlastAutoWandmaker.isPlacedCandle(Dungeon.level, cell, item)
                && (recovery || isPickupType(item, instantPickup)
                    || BlastAutoEquipment.canPickup(hero, item))
                && canCollectFromHeap(hero, item, instantPickup)
                && (!lastSlot || BlastAutoEquipment.useLastSlot(hero, item));
    }

    static void act(Hero hero, BlastAutoGoal goal, boolean[] safe, int[] distances) {
        if (goal.cell == hero.pos) {
            preparePickup(hero, goal.heap, goal.item);
        } else {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(goal.cell, safe, distances));
        }
    }

    static boolean required(Item item) {
        return item instanceof Key || isProgressionItem(item) || item instanceof LostBackpack
                || item instanceof DarkGold || item instanceof Pickaxe || item instanceof DwarfToken
                || item instanceof ImpStatue || item instanceof CeremonialCandle
                || item instanceof CorpseDust || item instanceof Embers;
    }

    private static int pickupPriority(Item item) {
        if (BlastAutoQuests.vaultActive()) {
            if (item instanceof ImpStatue) return 8;
            if (item instanceof DwarfToken) return 7;
            if (BlastAutoQuests.rewardPriority(item) > 1) return 6;
        }
        if (item instanceof LostBackpack) return 6;
        if (isProgressionItem(item)) return 5;
        if (item instanceof SpiritBow) return 4;
        if (item instanceof Key) return 3;
        if (item instanceof PotionOfStrength || item instanceof ScrollOfUpgrade
                || item instanceof CeremonialCandle) return 2;
        return item instanceof Bomb ? 1 : 0;
    }

    /**
     * Explain the closest currently visible floor item without altering pickup state.
     * Debug-only: prioritizes nearby gold, so a missed coin is easy to identify.
     */
    static String nearbyDiagnostic(Hero hero, boolean[] safe, int[] distances,
                                   boolean[] pickupSafe, Predicate<Item> instantPickup) {
        Level level = Dungeon.level;
        if (safe.length != level.length() || distances.length != level.length()
                || pickupSafe.length != level.length()) {
            throw new IllegalArgumentException("Invalid pickup diagnostic map");
        }
        Heap selected = null;
        Item selectedItem = null;
        int nearest = 3;
        for (Heap heap : level.heaps.valueList()) {
            int cell = heap.pos;
            if (heap.type != Heap.Type.HEAP || heap.isEmpty()
                    || !level.insideMap(cell) || !hero.fieldOfView[cell]) continue;
            int distance = level.distance(hero.pos, cell);
            if (distance > 2) continue;
            Item candidate = firstEligibleItem(heap, item ->
                    !BlastAutoWandmaker.isPlacedCandle(level, cell, item)
                    && (BlastAutoTrapClearer.recoverTrapItem(level.traps.get(cell), item)
                            || isPickupType(item, instantPickup)
                            || BlastAutoEquipment.canPickup(hero, item))
                    && canCollectFromHeap(hero, item, instantPickup));
            if (candidate == null) candidate = heap.peek();
            if (selected == null
                    || (candidate instanceof Gold && !(selectedItem instanceof Gold))
                    || ((candidate instanceof Gold) == (selectedItem instanceof Gold)
                        && distance < nearest)) {
                selected = heap;
                selectedItem = candidate;
                nearest = distance;
            }
        }
        if (selected == null) return null;

        int cell = selected.pos;
        Item item = selectedItem;
        String status;
        if (BlastAutoTrapClearer.holdingDoorOpen(cell)
                || BlastAutoToxicRoom.holdingDoorOpen(cell)) status = "door-held";
        else if (BlastAutoWandmaker.isPlacedCandle(level, cell, item)) status = "ritual-candle-placed";
        else if (uncollectibleBomb(item)) status = "lit-bomb";
        else if (!allowsCursedWand(item)) status = "cursed-wand";
        else if (!BlastSettings.autoClear() && item instanceof Wand
                && !BlastAutoCombat.supportsWand((Wand) item))
            status = "unsupported-wand";
        else if (BlastAutoEquipment.blocksCursedPickup(hero, item)) status = "cursed";
        else if (!BlastAutoTrapClearer.recoverTrapItem(level.traps.get(cell), item)
                && !isPickupType(item, instantPickup)
                && !BlastAutoEquipment.canPickup(hero, item)) status = "type";
        else if (retries.containsKey(item)) status = "cooldown";
        else if (!canCollectFromHeap(hero, item, instantPickup)) {
            if (item instanceof DriedRose.Petal) status = "rose-unavailable";
            else if (item instanceof Dewdrop) status = "dew-full";
            else if (hero.buff(LostInventory.class) != null
                    && !item.keptThroughLostInventory()) status = "lost-inventory";
            else status = "full";
        }
        else if (hero.belongings.backpack.capacity() - hero.belongings.backpack.items.size() == 1
                && !BlastAutoEquipment.useLastSlot(hero, item)) status = "reserved-slot";
        else if (!safe[cell]) status = "unsafe";
        else if (!pickupSafe[cell]) status = "blocked";
        else if (distances[cell] == Integer.MAX_VALUE) status = "unreachable";
        else status = "ready";
        String type = item instanceof Gold ? "Gold" : item.getClass().getSimpleName();
        String result = type + "@" + cell + " status=" + status;
        if ("type".equals(status) || "cursed".equals(status)) {
            String reason = BlastAutoEquipment.pickupRejection(hero, item);
            if (reason != null) return result + " " + reason + " " + inventoryCapacity(hero);
        }
        if ("full".equals(status) || "lost-inventory".equals(status)) {
            return result + " " + inventoryCapacity(hero);
        }
        return result;
    }

    /** Inspect capacity only for a rejected pickup while Debug Log is enabled. */
    private static String inventoryCapacity(Hero hero) {
        Bag backpack = hero.belongings.backpack;
        StringBuilder result = new StringBuilder("backpack=")
                .append(backpack.items.size()).append('/').append(backpack.capacity());
        for (Item item : backpack) {
            if (item instanceof Bag) {
                Bag bag = (Bag) item;
                result.append(' ').append(item.getClass().getSimpleName())
                        .append('=').append(bag.items.size()).append('/').append(bag.capacity());
            }
        }
        return result.toString();
    }

    /** Pick the first eligible item, even when an ineligible item covers it. */
    static Item firstEligibleItem(Heap heap, Predicate<Item> eligible) {
        for (Item item : heap.items) {
            if (eligible.test(item)) return item;
        }
        return null;
    }

    /** Keep native pickup callbacks consistent across ordinary and room looting. */
    static void preparePickup(Hero hero, Heap heap, Item item) {
        if (currentHero != hero || currentLevel != Dungeon.level) {
            reset();
            currentHero = hero;
            currentLevel = Dungeon.level;
        }
        exposeForPickup(heap, item);
        attemptedItem = item;
        attemptedAction = new HeroAction.PickUp(heap.pos);
        hero.curAction = attemptedAction;
    }

    /** Reorder only during automatic pickup; native doPickUp still owns the result. */
    static void exposeForPickup(Heap heap, Item item) {
        if (heap.peek() == item) return;
        if (!heap.items.remove(item)) {
            throw new IllegalStateException("Automatic pickup item missing from heap");
        }
        heap.items.addFirst(item);
        if (heap.sprite != null) heap.sprite.view(heap).place(heap.pos);
    }

    private static boolean uncollectibleBomb(Item item) {
        return item instanceof BlastDeathBomb || (item instanceof Bomb && ((Bomb) item).fuse != null);
    }

    private static boolean isProgressionItem(Item item) {
        return item instanceof TengusMask || item instanceof KingsCrown
                || item instanceof Amulet || item instanceof EscapeCrystal;
    }

    static boolean isPickupType(Item item, Predicate<Item> instantPickup) {
        if (isProgressionItem(item) || (BlastSettings.autoClear() && item instanceof Pickaxe)
                || item instanceof LostBackpack
                || item instanceof SpiritBow || item instanceof CorpseDust || item instanceof Embers) return true;
        if (item instanceof Bomb || item instanceof BlastDeathBomb) return !uncollectibleBomb(item);
        if (item instanceof Wand) {
            return BlastSettings.autoClear() || (!item.cursed && BlastAutoCombat.supportsWand((Wand) item));
        }
        if (item instanceof Artifact) return BlastSettings.autoClear() || !item.cursed;
        if (item instanceof Ring) return BlastSettings.autoClear() || BlastAutoClearGear.ringPriority(item) > 0;
        return item instanceof TrinketCatalyst || item.stackable || instantPickup.test(item);
    }

    private static boolean canCarryProgression(Hero hero, Item item) {
        return BlastSettings.autoClear() && isProgressionItem(item) && !hero.belongings.lostInventory();
    }

    /** Allow overflow only while the native pickup is collecting the selected progression item. */
    public static boolean canOverflow(Bag bag, Item item) {
        return attemptedAction != null && currentHero != null
                && bag == currentHero.belongings.backpack
                && isAttempt(currentHero, item, attemptedAction.dst)
                && canCarryProgression(currentHero, item);
    }

    /** These items are consumed on pickup without entering the backpack. */
    static boolean bypassesBackpack(Item item, Predicate<Item> instantPickup) {
        return item instanceof LostBackpack || item instanceof Key || item instanceof Gold
                || item instanceof EnergyCrystal || item instanceof DriedRose.Petal
                || item instanceof TimekeepersHourglass.sandBag
                || instantPickup.test(item);
    }

    static boolean canUpgradeRose(DriedRose rose) {
        return rose != null && rose.level() < MAX_ROSE_LEVEL;
    }

    static boolean canCollectFromHeap(Hero hero, Item item, Predicate<Item> instantPickup) {
        return canCollect(hero, item, instantPickup, true);
    }

    static boolean canCollect(Hero hero, Item item, Predicate<Item> instantPickup) {
        return canCollect(hero, item, instantPickup, false);
    }

    static boolean allowsCursedWand(Item item) {
        return !(item instanceof Wand && item.cursed) || BlastSettings.autoClear();
    }

    private static boolean canCollect(Hero hero, Item item, Predicate<Item> instantPickup,
                                      boolean fromHeap) {
        if (waitingForRetry(item) || uncollectibleBomb(item)
                || !allowsCursedWand(item)
                || BlastAutoEquipment.blocksCursedPickup(hero, item)) return false;
        if (item instanceof DriedRose.Petal) {
            return canUpgradeRose(hero.belongings.getItem(DriedRose.class));
        }
        if (item instanceof TimekeepersHourglass.sandBag) return BlastAutoArtifacts.canUseSand(hero);
        if (bypassesBackpack(item, instantPickup)) return true;
        if (item instanceof Dewdrop) {
            Waterskin waterskin = hero.belongings.getItem(Waterskin.class);
            if (waterskin != null && !waterskin.isFull()) return true;
            if (hero.HP < hero.HT) return true;

            int shieldCap = Math.round(hero.HT * 0.2f
                    * hero.pointsInTalent(Talent.SHIELDING_DEW));
            Barrier barrier = hero.buff(Barrier.class);
            return shieldCap > 0 && (barrier == null || barrier.shielding() < shieldCap);
        }

        if (item instanceof Bomb.DoubleBomb) {
            // The native pickup gives ordinary Bomb items, not a DoubleBomb stack.
            Bomb bomb = new Bomb();
            bomb.blastSetManiacCharge(((Bomb) item).blastManiacCharge());
            item = bomb;
        }
        if (BlastAutoQuests.reserveVaultSpace(hero, item)) return false;
        Bag backpack = hero.belongings.backpack;
        if (backpack.canHold(item)) return true;
        for (Item held : backpack) {
            if (held instanceof Bag && ((Bag) held).canHold(item)) return true;
        }
        return fromHeap && (canCarryProgression(hero, item) || BlastAutoEquipment.canMakeRoom(hero, item)
                || BlastAutoQuests.vaultQuestSpare(hero, item) != null);
    }
}
