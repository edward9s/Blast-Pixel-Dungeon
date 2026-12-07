package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.MeleeWeapon;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.ScrollHolder;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.utils.PathFinder;

/** Clear spare gear one throw per turn after the backpack fills up. */
final class BlastAutoChasmDisposal {
    enum Action { NONE, MOVE, THROW, SELL }

    private boolean clearing;
    private String lastSkipReason;

    void reset() {
        clearing = false;
        lastSkipReason = null;
    }

    private Action skip(String reason) {
        clearing = false;
        if (BlastSettings.debugLog() && !reason.equals(lastSkipReason)) {
            BlastLog.debug("auto-gear action=skip-chasm reason=" + reason);
            lastSkipReason = reason;
        }
        return Action.NONE;
    }

    boolean needsGearCleanup(Hero hero) {
        Bag backpack = hero.belongings.backpack;
        return canThrow(hero) && (clearing || backpack.items.size() >= backpack.capacity());
    }

    static Item upgradeForSpace(Hero hero) {
        if (!BlastSettings.autoClear() || hero.belongings.getItem(ScrollHolder.class) != null) return null;
        for (Item item : hero.belongings.backpack.items) {
            if (item instanceof ScrollOfUpgrade && item.quantity() > 0
                    && !Dungeon.quickslot.contains(item)) return item;
        }
        return null;
    }

    static Item foodForSpace(Hero hero) {
        if (!BlastSettings.autoClear()) return null;
        Item best = null;
        for (Item item : hero.belongings.backpack.items) {
            if (item instanceof Food && !item.unique && item.quantity() > 0
                    && !Dungeon.quickslot.contains(item)
                    && (best == null || item.quantity() < best.quantity())) best = item;
        }
        return best;
    }

    /** Use the same saved next-floor queue as native chasm drops. */
    private static Action sendDown(Hero hero, Item item) {
        if (!BlastSettings.autoClear() || !canThrow(hero)) return Action.NONE;
        Bag backpack = hero.belongings.backpack;
        if (!backpack.items.contains(item) || item.quantity() <= 0 || item.isEquipped(hero)
                || Dungeon.quickslot.contains(item)) throw new IllegalStateException("Invalid deferred item");
        Dungeon.dropToChasm(item.detachAll(backpack));
        logTransfer(item, item.quantity());
        BlastLog.debug("auto-gear action=send-next-floor item=" + item.getClass().getSimpleName()
                + " quantity=" + item.quantity() + " depth=" + (Dungeon.depth + 1));
        hero.spendAndNext(Actor.TICK);
        return Action.THROW;
    }

    private static void logTransfer(Item item, int quantity) {
        GLog.i(BlastMessages.get("inventory.sent_down", item.name(), quantity, Dungeon.depth + 1));
    }

    private static boolean canThrow(Hero hero) {
        return !hero.belongings.lostInventory() && Dungeon.branch == 0 && Dungeon.depth < 26
                && !BlastAutoClear.returning(hero) && !hero.flying && !Dungeon.level.pit[hero.pos];
    }

    /** Select once per turn; the caller places weapons/armor before alchemy and accessories after. */
    Item selectGear(Hero hero) {
        if (!needsGearCleanup(hero)) return null;
        Item spare = BlastAutoEquipment.spareForChasm(hero);
        if (spare == null) skip("no-eligible-spare");
        return spare;
    }

    Action chooseAction(Hero hero, boolean[] safe, int[] distances, Item spare) {
        if (spare == null) return Action.NONE;
        Action action = transfer(hero, safe, distances, spare, true);
        clearing = action == Action.THROW || (clearing && action == Action.MOVE);
        return action;
    }

    private enum Priority {
        NONE, FOOD, UPGRADE, ACCESSORY, EQUIPMENT
    }

    private static Priority priority(Hero hero, Item item) {
        if (item.quantity() <= 0 || Dungeon.quickslot.contains(item)) return Priority.NONE;
        // Upgrade scrolls are unique in native SPD, but explicitly eligible before the holder.
        if (item instanceof ScrollOfUpgrade)
            return hero.belongings.getItem(ScrollHolder.class) == null ? Priority.UPGRADE : Priority.NONE;
        if (item.unique) return Priority.NONE;
        if (item instanceof MeleeWeapon || item instanceof Armor) return Priority.EQUIPMENT;
        if (item instanceof Ring || item instanceof Artifact || item instanceof Wand) return Priority.ACCESSORY;
        return item instanceof Food ? Priority.FOOD : Priority.NONE;
    }

    /**
     * Final overflow pass, after carried gear, alchemy, ordinary pickup and sales.
     * Rank ground and carried candidates together; distance only breaks equal-priority ground ties.
     * Prefer a carried stack at equal priority because that actually frees a backpack slot.
     */
    Action chooseOverflow(Hero hero, boolean[] safe, int[] distances) {
        Bag backpack = hero.belongings.backpack;
        if (!BlastSettings.autoClear() || !canThrow(hero)
                || backpack.items.size() < backpack.capacity()) return Action.NONE;
        Item carried = upgradeForSpace(hero);
        if (carried == null) carried = foodForSpace(hero);
        Priority best = carried == null ? Priority.NONE : priority(hero, carried);

        Level level = Dungeon.level;
        Heap selectedHeap = null;
        Item selectedItem = null;
        int shortest = Integer.MAX_VALUE;
        for (Heap heap : level.heaps.valueList()) {
            int cell = heap.pos;
            if (heap.type != Heap.Type.HEAP || !level.insideMap(cell)
                    || !BlastAutoPickup.knownLoot(heap.seen, hero.fieldOfView[cell])
                    || !safe[cell] || distances[cell] == Integer.MAX_VALUE
                    || level.traps.get(cell) != null
                    || BlastAutoTrapClearer.holdingDoorOpen(cell)
                    || BlastAutoToxicRoom.holdingDoorOpen(cell)) continue;
            for (Item item : heap.items) {
                Priority rank = priority(hero, item);
                if (rank == Priority.NONE || rank.ordinal() < best.ordinal()
                        || (rank == best && (selectedHeap == null || distances[cell] >= shortest))
                        || BlastAutoCrystalRooms.isStaged(item)
                        || BlastAutoPickup.waitingForRetry(item)
                        || BlastAutoPickup.canCollectFromHeap(hero, item, BlastAutoPickupPolicy::isInstantPickup))
                    continue;
                selectedHeap = heap;
                selectedItem = item;
                best = rank;
                shortest = distances[cell];
            }
        }
        if (selectedItem == null) {
            if (carried == null) return Action.NONE;
            return transfer(hero, safe, distances, carried, carried instanceof Food);
        }
        if (hero.pos != selectedHeap.pos) {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(selectedHeap.pos, safe, distances));
            return Action.MOVE;
        }
        selectedHeap.remove(selectedItem);
        Dungeon.dropToChasm(selectedItem);
        logTransfer(selectedItem, selectedItem.quantity());
        BlastLog.debug("auto-gear action=forward-floor-item item=" + selectedItem.getClass().getSimpleName()
                + " quantity=" + selectedItem.quantity() + " depth=" + (Dungeon.depth + 1));
        hero.spendAndNext(Actor.TICK);
        return Action.THROW;
    }

    private Action transfer(Hero hero, boolean[] safe, int[] distances, Item spare, boolean allowSale) {
        Action action = throwOrMove(hero, safe, distances, spare, allowSale);
        if (action != Action.NONE || !BlastSettings.autoClear()) return action;
        if (allowSale && BlastAutoEquipment.sellSpares(hero, null, spare)) return Action.SELL;
        return sendDown(hero, spare);
    }

    private Action throwOrMove(Hero hero, boolean[] safe, int[] distances,
                               Item spare, boolean allowSale) {
        Level level = Dungeon.level;
        int target = -1;
        int nearestStand = -1;
        int shortest = Integer.MAX_VALUE;
        for (int cell = 0; cell < level.length(); cell++) {
            if (level.map[cell] != Terrain.CHASM || !level.insideMap(cell)
                    || !(hero.fieldOfView[cell] || level.visited[cell] || level.mapped[cell])
                    || level.solid[cell] || level.heaps.get(cell) != null
                    || level.plants.get(cell) != null || level.traps.get(cell) != null
                    || Actor.findChar(cell) != null) continue;
            if (spare.throwPos(hero, cell) == cell) {
                target = cell;
                break;
            }
            if (hero.rooted) continue;
            for (int offset : PathFinder.NEIGHBOURS8) {
                int stand = cell + offset;
                if (level.insideMap(stand) && safe[stand] && !level.pit[stand]
                        && stand != hero.pos && distances[stand] < shortest) {
                    nearestStand = stand;
                    shortest = distances[stand];
                }
            }
        }

        if (target == -1 && nearestStand == -1) return skip("no-safe-chasm");
        lastSkipReason = null;
        if (allowSale && BlastAutoEquipment.sellSpares(hero, null, spare)) return Action.SELL;
        if (target != -1) {
            BlastLog.debug("auto-gear action=throw-chasm item="
                    + spare.getClass().getSimpleName() + " target=" + target);
            // Native Item.cast throws exactly one unit, even from a stack.
            logTransfer(spare, 1);
            spare.setCurrent(hero);
            spare.cast(hero, target);
            return Action.THROW;
        }
        hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(nearestStand, safe, distances));
        return Action.MOVE;
    }
}
