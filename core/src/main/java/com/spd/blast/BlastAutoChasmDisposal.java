package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.PotionBandolier;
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
    private boolean earlyClearing;
    private String lastSkipReason;

    void reset() {
        clearing = false;
        earlyClearing = false;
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

    static boolean earlyInventory(Hero hero) {
        return BlastSettings.autoClear() && Dungeon.branch == 0 && Dungeon.depth < 26
                && !BlastAutoClear.returning(hero)
                && (hero.belongings.getItem(PotionBandolier.class) == null
                    || hero.belongings.getItem(ScrollHolder.class) == null);
    }

    boolean needsEarlyGear(Hero hero) {
        Bag backpack = hero.belongings.backpack;
        if (!earlyClearing && backpack.items.size() < backpack.capacity()) return false;
        if (!earlyInventory(hero)) {
            earlyClearing = false;
            return false;
        }
        return true;
    }

    Action chooseEarlyGear(Hero hero, boolean[] safe, int[] distances) {
        if (!needsEarlyGear(hero) || !canThrow(hero)) return Action.NONE;
        Item spare = BlastAutoEquipment.earlySpareForChasm(hero);
        if (spare == null) {
            earlyClearing = false;
            return Action.NONE;
        }
        Action action = throwOrMove(hero, safe, distances, spare, false);
        if (action == Action.NONE) action = sendDown(hero, spare);
        earlyClearing = action != Action.NONE;
        return action;
    }

    static Item earlyUpgrade(Hero hero) {
        if (!earlyInventory(hero) || hero.belongings.getItem(ScrollHolder.class) != null) return null;
        for (Item item : hero.belongings.backpack.items) {
            if (item instanceof ScrollOfUpgrade && item.quantity() > 0
                    && !Dungeon.quickslot.contains(item)) return item;
        }
        return null;
    }

    static Item earlyFood(Hero hero) {
        if (!earlyInventory(hero)) return null;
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
        if (!earlyInventory(hero) || !canThrow(hero)) return Action.NONE;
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
                && !hero.flying && !Dungeon.level.pit[hero.pos];
    }

    Action chooseAction(Hero hero, boolean[] safe, int[] distances) {
        Bag backpack = hero.belongings.backpack;
        // Chasm drops are saved by depth and can be collected through floor 26.
        boolean full = backpack.items.size() >= backpack.capacity();
        if ((!clearing && !full) || !canThrow(hero)) return Action.NONE;

        Item spare = full ? earlyUpgrade(hero) : null;
        if (spare != null) {
            Action action = throwOrMove(hero, safe, distances, spare, false);
            return action == Action.NONE ? sendDown(hero, spare) : action;
        }
        spare = BlastAutoEquipment.spareForChasm(hero);
        if (spare != null) {
            Action action = throwOrMove(hero, safe, distances, spare, true);
            if (action == Action.NONE && full && earlyInventory(hero))
                action = sendDown(hero, spare);
            if (action == Action.THROW) clearing = true;
            if (action != Action.NONE) return action;
        }
        spare = full ? earlyFood(hero) : null;
        if (spare == null) return skip("no-eligible-spare");
        Action action = throwOrMove(hero, safe, distances, spare, true);
        if (action == Action.NONE) {
            if (BlastAutoEquipment.sellSpares(hero, null)) return Action.SELL;
            action = sendDown(hero, spare);
        }
        return action;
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
