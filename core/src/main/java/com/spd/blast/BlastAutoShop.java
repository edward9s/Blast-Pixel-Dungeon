package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Stylus;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.MasterThievesArmband;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.MasterThievesArmband.Thievery;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.MagicalHolster;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.Runestone;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.ShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTradeItem;
import com.watabou.utils.Point;

/** Trades during idle auto-play once the hero enters a shop. */
final class BlastAutoShop {
    private static final int MAX_ARMBAND_LEVEL = 10;

    private enum Priority { BAG, ALCHEMIZE, SUPPLY, STYLUS }
    private enum Payment {
        GOLD, STEAL, ARMBAND_INACTIVE, ARMBAND_CURSED, STEAL_UNCERTAIN,
        ARMBAND_NEEDS_CHARGE, INSUFFICIENT_GOLD;

        boolean available() {
            return this == GOLD || this == STEAL;
        }
    }

    private static String lastTrace;

    private BlastAutoShop() {}

    static void resetTrace() {
        lastTrace = null;
    }

    static void logControl(Hero hero, String reason) {
        if (!BlastSettings.debugLog() || !(Dungeon.level instanceof RegularLevel)) return;
        RegularLevel level = (RegularLevel) Dungeon.level;
        if (!level.insideMap(hero.pos)) return;
        Room shop = level.room(ShopRoom.class);
        if (shop == null) return;
        Point cell = level.cellToPoint(hero.pos);
        if (cell.x < shop.left || cell.x > shop.right
                || cell.y < shop.top || cell.y > shop.bottom) return;
        logTrace(hero, "reason=" + reason + " inside=" + shop.inside(cell));
    }

    static boolean chooseAction(Hero hero, boolean[] safe, int[] distances) {
        Level level = Dungeon.level;
        if (!(level instanceof RegularLevel)) return false;
        Room room = ((RegularLevel) level).room(hero.pos);
        if (!(room instanceof ShopRoom)) {
            logControl(hero, "outside-shop");
            return false;
        }
        if (hero.belongings.lostInventory()) {
            logTrace(hero, "reason=lost-inventory");
            return false;
        }
        Shopkeeper shop = null;
        for (Mob mob : level.mobs) {
            if (mob instanceof Shopkeeper && mob.isAlive() && room.inside(level.cellToPoint(mob.pos))) {
                shop = (Shopkeeper) mob;
                break;
            }
        }
        if (shop == null) {
            logTrace(hero, "reason=no-shopkeeper");
            return false;
        }

        MasterThievesArmband armband = equippedArmband(hero);
        Thievery thievery = hero.buff(Thievery.class);
        StringBuilder trace = BlastSettings.debugLog() ? new StringBuilder() : null;
        if (trace != null) {
            trace.append("gold=").append(Dungeon.gold);
            if (armband != null) trace.append(" armband-level=").append(armband.level());
        }
        boolean hasHolster = hero.belongings.getItem(MagicalHolster.class) != null;
        Heap target = null;
        Payment payment = null;
        Priority targetPriority = null;
        int nearest = Integer.MAX_VALUE;
        for (Heap heap : level.heaps.valueList()) {
            int cell = heap.pos;
            if (heap.type != Heap.Type.FOR_SALE || !room.inside(level.cellToPoint(cell))) continue;
            if (heap.size() != 1) {
                logOffer(trace, heap, "mixed-pile");
                continue;
            }
            if (!safe[cell] || distances[cell] == Integer.MAX_VALUE || (hero.rooted && cell != hero.pos)) {
                logOffer(trace, heap, !safe[cell] ? "unsafe" :
                        distances[cell] == Integer.MAX_VALUE ? "no-path" : "rooted");
                continue;
            }

            Item item = heap.peek();
            Priority priority = priorityFor(hero, item, hasHolster);
            if (priority == null) {
                logOffer(trace, heap, "not-requested");
                continue;
            }
            if (targetPriority != null && (priority.compareTo(targetPriority) > 0
                    || (priority == targetPriority && distances[cell] >= nearest))) {
                logOffer(trace, heap, "lower-priority");
                continue;
            }
            if (!BlastAutoPickup.canCollect(hero, item, BlastAutoPickupPolicy::isInstantPickup)) {
                logOffer(trace, heap, "cannot-collect");
                continue;
            }
            Payment offered = paymentFor(item, armband, thievery);
            logOffer(trace, heap, offered.name());
            if (!offered.available()) continue;

            target = heap;
            payment = offered;
            targetPriority = priority;
            nearest = distances[cell];
        }

        if (targetPriority != Priority.BAG && BlastAutoEquipment.sellSpares(hero, shop)) {
            logDecision(hero, trace, "sell-spares", target);
            return true;
        }
        if (target == null) {
            logDecision(hero, trace, "no-eligible-offer", null);
            return false;
        }
        if (hero.pos != target.pos) {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(target.pos, safe, distances));
            logDecision(hero, trace, "approach", target);
            return true;
        }
        logDecision(hero, trace, "trade", target);

        Item item = target.peek();
        if (payment == Payment.STEAL) {
            int charges = thievery.chargesToUse(item);
            if (!thievery.steal(item)) throw new IllegalStateException("Guaranteed shop theft failed");
            Item stolen = target.pickUp();
            boolean pickedUp = stolen.doPickUp(hero);
            BlastLog.debug("auto-shop action=steal item=" + item.getClass().getSimpleName()
                    + " charges=" + charges + " collected=" + pickedUp);
            if (pickedUp) return true;
            level.drop(stolen, target.pos).sprite.drop();
            return false;
        }

        int price = Shopkeeper.sellPrice(item);
        boolean pickedUp = WndTradeItem.buy(target);
        BlastLog.debug("auto-shop action=buy item=" + item.getClass().getSimpleName()
                + " price=" + price + " collected=" + pickedUp);
        return pickedUp;
    }

    private static void logOffer(StringBuilder trace, Heap heap, String status) {
        if (trace == null) return;
        Item item = heap.peek();
        trace.append(" offer=").append(item == null ? "empty" : item.getClass().getSimpleName())
                .append('@').append(heap.pos);
        if (item != null) trace.append('x').append(item.quantity());
        trace.append(':').append(status);
    }

    private static void logDecision(Hero hero, StringBuilder trace, String action, Heap target) {
        if (trace == null) return;
        trace.append(" decision=").append(action);
        if (target != null) trace.append(" target=").append(target.pos);
        logTrace(hero, trace.toString());
    }

    private static void logTrace(Hero hero, String reason) {
        if (!BlastSettings.debugLog()) return;
        String trace = "auto-shop depth=" + Dungeon.depth + " pos=" + hero.pos + " " + reason;
        if (trace.equals(lastTrace)) return;
        lastTrace = trace;
        BlastLog.debug(trace);
    }

    private static Priority priorityFor(Hero hero, Item item, boolean hasHolster) {
        if (item instanceof Bag) {
            return hero.belongings.getItem(item.getClass()) == null ? Priority.BAG : null;
        }
        if (item instanceof Alchemize) return Priority.ALCHEMIZE;
        if (item instanceof Stylus) return Priority.STYLUS;
        return isSupply(item, hasHolster) ? Priority.SUPPLY : null;
    }

    private static boolean isSupply(Item item, boolean hasHolster) {
        return item instanceof Runestone || item instanceof Scroll || item instanceof Potion
                || item instanceof Food || (hasHolster && item instanceof MissileWeapon);
    }

    private static MasterThievesArmband equippedArmband(Hero hero) {
        if (hero.belongings.artifact() instanceof MasterThievesArmband) {
            return (MasterThievesArmband) hero.belongings.artifact();
        }
        if (hero.belongings.misc() instanceof MasterThievesArmband) {
            return (MasterThievesArmband) hero.belongings.misc();
        }
        return null;
    }

    private static Payment paymentFor(Item item, MasterThievesArmband armband, Thievery thievery) {
        if (armband != null) {
            if (thievery == null) return Payment.ARMBAND_INACTIVE;
            if (thievery.chargesToUse(item) > 0) {
                // A failed theft closes the shop and removes its stock.
                if (thievery.isCursed()) return Payment.ARMBAND_CURSED;
                return thievery.stealChance(item) >= 1f ? Payment.STEAL : Payment.STEAL_UNCERTAIN;
            }
            if (armband.level() < MAX_ARMBAND_LEVEL) return Payment.ARMBAND_NEEDS_CHARGE;
        }
        return Shopkeeper.sellPrice(item) <= Dungeon.gold ? Payment.GOLD : Payment.INSUFFICIENT_GOLD;
    }
}
