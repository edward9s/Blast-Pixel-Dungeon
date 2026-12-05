package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroAction;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Stylus;
import com.shatteredpixel.shatteredpixeldungeon.items.Torch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.MasterThievesArmband;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.MasterThievesArmband.Thievery;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.MagicalHolster;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.Potion;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfExperience;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfLevitation;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfStrength;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.brews.Brew;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.elixirs.Elixir;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.exotic.ExoticPotion;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.spells.Alchemize;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.Runestone;
import com.shatteredpixel.shatteredpixeldungeon.items.stones.StoneOfAugmentation;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.missiles.MissileWeapon;
import com.shatteredpixel.shatteredpixeldungeon.levels.CityBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.ShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.ImpShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTradeItem;
import com.watabou.utils.Bundle;
import com.watabou.utils.Point;

import java.util.Locale;

/** Trades during idle auto-play once the hero enters a shop. */
final class BlastAutoShop {
    private static final int MAX_ARMBAND_LEVEL = 10;
    private static final int POTION_RESERVE = 2;

    enum Result { NONE, ACTION, BLOCKED }
    private enum Priority {
        BAG, AUGMENTATION, ACCESSORY, ARTIFACT, ARTIFACT_UPGRADE, ALCHEMIZE, BOMB, TORCH, SUPPLY, STYLUS;

        boolean required() {
            return this == BAG || this == AUGMENTATION || this == ACCESSORY || this == ARTIFACT;
        }
    }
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
        if (!BlastSettings.debugLog()) return;
        Level level = Dungeon.level;
        ShopRoom shop = shopRoom(level);
        if (shop == null || !level.insideMap(hero.pos)) return;
        Point cell = level.cellToPoint(hero.pos);
        if (cell.x < shop.left || cell.x > shop.right
                || cell.y < shop.top || cell.y > shop.bottom) return;
        Bundle data = new Bundle();
        data.put("reason", reason);
        data.put("inside_shop", shop.inside(cell));
        logTrace(hero, data);
    }

    static boolean chooseAction(Hero hero, boolean[] safe, int[] distances) {
        boolean autoDescent = BlastSettings.autoClear() && Dungeon.branch == 0
                && !BlastAutoClear.returning(hero);
        return chooseAction(hero, safe, distances, false, autoDescent) == Result.ACTION;
    }

    /** Check live shop stock before automatic descent. */
    static Result finishShopping(Hero hero, boolean[] safe, int[] distances) {
        return chooseAction(hero, safe, distances, true, true);
    }

    private static Result chooseAction(Hero hero, boolean[] safe, int[] distances,
                                       boolean revisit, boolean autoDescent) {
        Level level = Dungeon.level;
        ShopRoom room = shopRoom(level);
        if (room == null) return Result.NONE;
        boolean inside = room.inside(level.cellToPoint(hero.pos));
        if (!inside && !revisit) {
            logControl(hero, "outside-shop");
            return Result.NONE;
        }
        if (hero.belongings.lostInventory()) {
            logReason(hero, "lost-inventory");
            return Result.NONE;
        }
        Shopkeeper shop = null;
        for (Mob mob : level.mobs) {
            if (mob instanceof Shopkeeper && mob.isAlive() && room.inside(level.cellToPoint(mob.pos))) {
                shop = (Shopkeeper) mob;
                break;
            }
        }
        if (shop == null) {
            logReason(hero, "no-shopkeeper");
            return Result.NONE;
        }

        MasterThievesArmband armband = equippedArmband(hero);
        Thievery thievery = hero.buff(Thievery.class);
        Bundle trace = null;
        Bundle offers = null;
        if (BlastSettings.debugLog()) {
            trace = new Bundle();
            trace.put("gold", Dungeon.gold);
            if (armband != null) trace.put("armband_level", armband.level());
            offers = new Bundle();
            trace.put("offers", offers);
        }
        boolean hasHolster = hero.belongings.getItem(MagicalHolster.class) != null;
        boolean impShop = room instanceof ImpShopRoom;
        Heap unaffordableBag = null;
        boolean requiredStock = false;
        boolean needsGold = false;
        int[] requiredReserve = new int[Priority.values().length];
        Heap target = null;
        Payment payment = null;
        Priority targetPriority = null;
        int nearest = Integer.MAX_VALUE;
        for (Heap heap : level.heaps.valueList()) {
            int cell = heap.pos;
            if (heap.type != Heap.Type.FOR_SALE || !room.inside(level.cellToPoint(cell))) continue;
            // In a mixed pile, the original shop item is below any dropped loot.
            Item item = heap.items.peekLast();
            Priority priority = item == null ? null : priorityFor(hero, item, hasHolster, impShop, autoDescent);
            boolean required = autoDescent && priority != null && priority.required();
            Payment offered = null;
            if (required) {
                requiredStock = true;
                offered = paymentFor(item, armband, thievery);
                if (offered != Payment.STEAL) {
                    requiredReserve[priority.ordinal()] += Shopkeeper.sellPrice(item);
                }
            }
            if (heap.size() != 1) {
                logOffer(offers, heap, "mixed-pile");
                continue;
            }
            if (!safe[cell] || distances[cell] == Integer.MAX_VALUE || (hero.rooted && cell != hero.pos)) {
                logOffer(offers, heap, !safe[cell] ? "unsafe" :
                        distances[cell] == Integer.MAX_VALUE ? "no-path" : "rooted");
                continue;
            }

            if (priority == null) {
                logOffer(offers, heap, "not-requested");
                continue;
            }
            if (targetPriority != null && (priority.compareTo(targetPriority) > 0
                    || (priority == targetPriority && distances[cell] >= nearest))) {
                logOffer(offers, heap, "lower-priority");
                continue;
            }
            if (!BlastAutoPickup.canCollect(hero, item, BlastAutoPickupPolicy::isInstantPickup)) {
                logOffer(offers, heap, "cannot-collect");
                continue;
            }
            if (offered == null) offered = paymentFor(item, armband, thievery);
            if (!offered.available() && (autoDescent || priority == Priority.ARTIFACT || priority == Priority.ARTIFACT_UPGRADE)
                    && Shopkeeper.sellPrice(item) <= Dungeon.gold) offered = Payment.GOLD;
            if (offers != null) {
                logOffer(offers, heap, offered.name().toLowerCase(Locale.ROOT).replace('_', '-'));
            }
            if (!autoDescent && priority == Priority.BAG && offered == Payment.INSUFFICIENT_GOLD) {
                unaffordableBag = heap;
            }
            if (!offered.available()) {
                needsGold |= required;
                continue;
            }

            target = heap;
            payment = offered;
            targetPriority = priority;
            nearest = distances[cell];
        }

        boolean blocked = requiredStock && (targetPriority == null || !targetPriority.required()
                || (payment == Payment.GOLD
                    && Dungeon.gold - Shopkeeper.sellPrice(target.peek())
                        < higherPriorityReserve(requiredReserve, targetPriority)));
        Potion surplus = blocked && needsGold ? surplusPotion(hero) : null;
        if (targetPriority != Priority.BAG) {
            if (inside && BlastAutoEquipment.sellSpares(hero, shop)) {
                logDecision(hero, trace, "sell-spares", target);
                return Result.ACTION;
            }
            if (inside && surplus != null) {
                int gold = Dungeon.gold;
                WndTradeItem.sellOne(surplus, shop);
                if (trace != null) {
                    trace.put("sold_item", surplus.getClass().getSimpleName());
                    trace.put("gold_received", Dungeon.gold - gold);
                }
                logDecision(hero, trace, "sell-surplus-potion", null);
                return Result.ACTION;
            }
            if (!inside && (surplus != null || BlastAutoEquipment.hasSellableSpares(hero))) {
                int stand = -1;
                int shortest = Integer.MAX_VALUE;
                for (int cell = 0; cell < level.length(); cell++) {
                    if (!level.insideMap(cell) || !safe[cell] || !level.passable[cell]
                            || level.pit[cell] || distances[cell] >= shortest
                            || !room.inside(level.cellToPoint(cell))) continue;
                    stand = cell;
                    shortest = distances[cell];
                }
                if (stand >= 0 && !hero.rooted) {
                    hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(stand, safe, distances));
                    logDecision(hero, trace, "return-to-sell", null);
                    return Result.ACTION;
                }
            }
        }
        if (blocked) {
            logDecision(hero, trace, "required-stock-pending", null);
            return Result.BLOCKED;
        }
        if (unaffordableBag != null && targetPriority != Priority.BAG && payment != Payment.STEAL) {
            logDecision(hero, trace, "reserve-gold-for-bag", unaffordableBag);
            return Result.NONE;
        }
        if (target == null) {
            logDecision(hero, trace, "no-eligible-offer", null);
            return Result.NONE;
        }
        if (hero.pos != target.pos) {
            hero.curAction = new HeroAction.Move(BlastAutoPlay.firstStep(target.pos, safe, distances));
            logDecision(hero, trace, inside ? "approach" : "return-to-buy", target);
            return Result.ACTION;
        }
        logDecision(hero, trace, "trade", target);
        if (trade(hero, level, target, payment, thievery)) return Result.ACTION;
        return autoDescent && targetPriority.required() ? Result.BLOCKED : Result.NONE;
    }

    private static Potion surplusPotion(Hero hero) {
        boolean noHealing = Dungeon.isChallenged(Challenges.NO_HEALING);
        Potion mostSurplus = null;
        for (Potion potion : hero.belongings.getAllItems(Potion.class)) {
            if (potion.quantity() <= 0 || Dungeon.quickslot.contains(potion) || !Shopkeeper.canSell(potion)) continue;
            if (BlastAutoAlchemy.pharmacophobiaPotion(potion)) {
                if (noHealing) return potion;
                continue;
            }
            if (potion.quantity() <= POTION_RESERVE || potion instanceof PotionOfStrength
                    || potion instanceof PotionOfExperience || potion instanceof PotionOfLevitation
                    || potion instanceof BlastPhasePotion || potion instanceof Brew
                    || potion instanceof Elixir || potion instanceof ExoticPotion) continue;
            if (mostSurplus == null || potion.quantity() > mostSurplus.quantity()) mostSurplus = potion;
        }
        return mostSurplus;
    }

    private static int higherPriorityReserve(int[] reserves, Priority priority) {
        int total = 0;
        for (int index = 0; index < priority.ordinal(); index++) total += reserves[index];
        return total;
    }

    private static boolean trade(Hero hero, Level level, Heap target, Payment payment, Thievery thievery) {
        Item item = target.peek();
        int quantity = item.quantity();
        if (payment == Payment.STEAL) {
            int charges = thievery.chargesToUse(item);
            if (!thievery.steal(item)) throw new IllegalStateException("Guaranteed shop theft failed");
            Item stolen = target.pickUp();
            boolean pickedUp = stolen.doPickUp(hero);
            logTransaction("steal", item, quantity, pickedUp, "charges_used", charges);
            if (!pickedUp) level.drop(stolen, target.pos).sprite.drop();
            return pickedUp;
        }

        int price = Shopkeeper.sellPrice(item);
        boolean pickedUp = WndTradeItem.buy(target);
        logTransaction("buy", item, quantity, pickedUp, "price_gold", price);
        return pickedUp;
    }

    private static ShopRoom shopRoom(Level level) {
        if (level instanceof CityBossLevel) return ((CityBossLevel) level).blastImpShopRoom();
        return level instanceof RegularLevel
                ? (ShopRoom) ((RegularLevel) level).room(ShopRoom.class) : null;
    }

    private static void logOffer(Bundle offers, Heap heap, String status) {
        if (offers == null) return;
        Item item = heap.peek();
        Bundle offer = new Bundle();
        if (item != null) {
            offer.put("item", item.getClass().getSimpleName());
            offer.put("quantity", item.quantity());
        }
        offer.put("status", status);
        offers.put(Integer.toString(heap.pos), offer);
    }

    private static void logDecision(Hero hero, Bundle trace, String action, Heap target) {
        if (trace == null) return;
        trace.put("decision", action);
        if (target != null) trace.put("target_cell", target.pos);
        logTrace(hero, trace);
    }

    private static void logReason(Hero hero, String reason) {
        if (!BlastSettings.debugLog()) return;
        Bundle data = new Bundle();
        data.put("reason", reason);
        logTrace(hero, data);
    }

    private static void logTrace(Hero hero, Bundle data) {
        String trace = Dungeon.depth + ":" + hero.pos + ":" + data;
        if (trace.equals(lastTrace)) return;
        lastTrace = trace;
        BlastLog.debug("auto-shop", data);
    }

    private static void logTransaction(String action, Item item, int quantity, boolean collected,
                                       String costField, int cost) {
        if (!BlastSettings.debugLog()) return;
        Bundle data = new Bundle();
        data.put("action", action);
        data.put("item", item.getClass().getSimpleName());
        data.put("quantity", quantity);
        data.put("collected", collected);
        data.put(costField, cost);
        BlastLog.debug("auto-shop", data);
    }

    private static Priority priorityFor(Hero hero, Item item, boolean hasHolster, boolean impShop,
                                        boolean autoDescent) {
        if (item instanceof Bag) {
            return hero.belongings.getItem(item.getClass()) == null ? Priority.BAG : null;
        }
        if (autoDescent && item instanceof StoneOfAugmentation) return Priority.AUGMENTATION;
        if (item instanceof Artifact
                && (autoDescent || (impShop && item instanceof HornOfPlenty && !item.cursed))
                && hero.belongings.getItem(item.getClass()) == null) {
            return autoDescent && BlastAutoClearGear.artifactTypePriority((Artifact) item) > 1
                    ? Priority.ACCESSORY : Priority.ARTIFACT;
        }
        if (autoDescent && BlastAutoClearGear.ringPriority(item) > 0) return Priority.ACCESSORY;
        if (item instanceof Alchemize) return Priority.ALCHEMIZE;
        if (item instanceof Bomb) return Priority.BOMB;
        if (item instanceof Torch) return Priority.TORCH;
        if (item instanceof TimekeepersHourglass.sandBag && BlastAutoArtifacts.canUseSand(hero)) {
            return impShop ? Priority.ARTIFACT_UPGRADE : Priority.SUPPLY;
        }
        if (item instanceof Stylus) return Priority.STYLUS;
        return isSupply(item, hasHolster) ? Priority.SUPPLY : null;
    }

    private static boolean isSupply(Item item, boolean hasHolster) {
        if (item instanceof Wand) return BlastAutoCombat.supportsWand((Wand) item);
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
