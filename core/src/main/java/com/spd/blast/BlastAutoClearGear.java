package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Blindness;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.KindofMisc;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.EtherealChains;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfArcana;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfEnergy;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfForce;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfMight;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfSharpshooting;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfWealth;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRemoveCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.wands.Wand;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.levels.VaultLevel;

/** Cleansing and accessory choices made during safe auto-clear turns. */
final class BlastAutoClearGear {
    private BlastAutoClearGear() {}

    static boolean manage(Hero hero) {
        if (hero.belongings.lostInventory()) return false;
        return cleanse(hero) || equipArtifact(hero) || equipRing(hero);
    }

    static int ringPriority(Item item) {
        if (item instanceof RingOfWealth) return 4;
        if (item instanceof RingOfSharpshooting) return 3;
        if (item instanceof RingOfHaste) return 2;
        if (item instanceof RingOfEnergy) return 1;
        return 0;
    }

    static boolean deferRing(Item item) {
        return item instanceof RingOfForce || item instanceof RingOfArcana;
    }

    static int cleansePriority(Hero hero, Item item) {
        if (!item.cursed || (item instanceof Ring && ringPriority(item) == 0)) return 0;
        if (item instanceof Artifact || item instanceof Ring || item instanceof Wand) {
            if (item.isEquipped(hero)) return 4;
            if (item instanceof Artifact || item instanceof Ring) return 3;
            return valuableCursedGear(hero, item) ? 2 : 1;
        }
        return BlastAutoEquipment.canCleanseUpgrade(hero, item) ? 2 : 0;
    }

    static ScrollOfRemoveCurse removeCurseScroll(Hero hero) {
        ScrollOfRemoveCurse scroll = hero.belongings.getItem(ScrollOfRemoveCurse.class);
        return scroll != null && scroll.quantity() > 0 ? scroll : null;
    }

    static boolean valuableCursedGear(Hero hero, Item item) {
        return item instanceof Artifact || ringPriority(item) > 0
                || (item instanceof Wand
                    && (item.trueLevel() > 0 || BlastAutoCombat.supportsWand((Wand) item)))
                || BlastAutoEquipment.canCleanseUpgrade(hero, item);
    }

    private static boolean cleanse(Hero hero) {
        if (hero.buff(Blindness.class) != null || hero.buff(MagicImmune.class) != null) return false;
        ScrollOfRemoveCurse scroll = removeCurseScroll(hero);
        if (scroll == null) return false;

        Item target = null;
        int bestPriority = 0;
        for (Item item : hero.belongings) {
            int priority = cleansePriority(hero, item);
            if (priority > bestPriority) {
                target = item;
                bestPriority = priority;
            }
        }
        if (target == null) return false;
        Item selected = target;
        if (!BlastAutoEquipment.useAutomatically(() -> scroll.blastReadOn(hero, selected))) {
            return false;
        }
        BlastLog.debug("auto-gear action=cleanse item=" + selected.getClass().getSimpleName());
        return true;
    }

    static int artifactPriority(Hero hero, Artifact artifact) {
        if (chargesInBackpack(hero, artifact)) return 0;
        int priority = 1;
        if (artifact instanceof AlchemistsToolkit) priority = 4;
        else if (artifact instanceof EtherealChains) priority = 3;
        else if (artifact instanceof HornOfPlenty) priority = 2;
        if (!(artifact instanceof TimekeepersHourglass) && artifact.blastCanGainLevels()) priority += 4;
        return priority;
    }

    private static boolean chargesInBackpack(Hero hero, Artifact artifact) {
        return (artifact instanceof CloakOfShadows && hero.hasTalent(Talent.LIGHT_CLOAK))
                || (artifact instanceof HolyTome && hero.hasTalent(Talent.LIGHT_READING));
    }

    static boolean canReplaceArtifact(Hero hero, Artifact artifact) {
        return !artifact.cursed && (!(artifact instanceof CloakOfShadows || artifact instanceof HolyTome)
                || chargesInBackpack(hero, artifact));
    }

    private static boolean equipArtifact(Hero hero) {
        Artifact equipped = hero.belongings.artifact();
        KindofMisc misc = hero.belongings.misc();
        boolean open = equipped == null || misc == null
                || (misc instanceof Ring && hero.belongings.ring() == null);
        KindofMisc replace = null;
        int threshold = -1;
        if (!open) {
            if (canReplaceArtifact(hero, equipped)) {
                replace = equipped;
                threshold = artifactPriority(hero, equipped);
            }
            if (misc instanceof Artifact && canReplaceArtifact(hero, (Artifact) misc)) {
                int priority = artifactPriority(hero, (Artifact) misc);
                if (replace == null || priority < threshold) {
                    replace = misc;
                    threshold = priority;
                }
            } else if (misc instanceof Ring && canReplaceRing(hero, (Ring) misc)) {
                replace = misc;
                threshold = -1;
            }
            if (replace == null) return false;
        }

        Artifact best = null;
        for (Item item : hero.belongings.backpack.items) {
            if (!(item instanceof Artifact) || item.cursed
                    || (Dungeon.level instanceof VaultLevel && !item.unique)
                    || (equipped != null && item.getClass() == equipped.getClass())
                    || (misc != null && item.getClass() == misc.getClass())) continue;
            Artifact candidate = (Artifact) item;
            int priority = artifactPriority(hero, candidate);
            if (priority > threshold) {
                best = candidate;
                threshold = priority;
            }
        }
        return best != null && equip(hero, best, replace);
    }

    private static int ringEquipPriority(Ring ring) {
        int priority = ringPriority(ring);
        if (priority > 0) return priority + 1;
        return deferRing(ring) ? 1 : 0;
    }

    private static boolean betterRing(Ring candidate, Ring current) {
        int a = ringEquipPriority(candidate);
        int b = ringEquipPriority(current);
        return a > b || (a == b && candidate.trueLevel() > current.trueLevel());
    }

    private static boolean canReplaceRing(Hero hero, Ring ring) {
        if (ring.cursed) return false;
        if (!(ring instanceof RingOfMight) || hero.buff(RingOfMight.Might.class) == null) return true;
        int strength = hero.STR();
        int withoutRing = strength - RingOfMight.strengthBonus(ring.soloBonus());
        if (hero.belongings.weapon() instanceof Weapon) {
            Weapon weapon = (Weapon) hero.belongings.weapon();
            int required = weapon.STRReq(weapon.trueLevel());
            if (required <= strength && required > withoutRing) return false;
        }
        Armor armor = hero.belongings.armor();
        if (armor == null) return true;
        int required = armor.STRReq(armor.trueLevel());
        return required > strength || required <= withoutRing;
    }

    private static boolean equipRing(Hero hero) {
        Ring equipped = hero.belongings.ring();
        KindofMisc misc = hero.belongings.misc();
        boolean open = equipped == null || misc == null
                || (misc instanceof Artifact && hero.belongings.artifact() == null);
        Ring replace = null;
        if (!open) {
            if (canReplaceRing(hero, equipped)) replace = equipped;
            if (misc instanceof Ring && canReplaceRing(hero, (Ring) misc)
                    && (replace == null || betterRing(replace, (Ring) misc))) {
                replace = (Ring) misc;
            }
            if (replace == null) return false;
        }

        Ring best = replace;
        for (Item item : hero.belongings.backpack.items) {
            if (!(item instanceof Ring) || item.cursed || (!open && ringPriority(item) == 0)) continue;
            Ring candidate = (Ring) item;
            if (best == null || betterRing(candidate, best)) best = candidate;
        }
        return best != replace && equip(hero, best, replace);
    }

    private static boolean equip(Hero hero, KindofMisc item, KindofMisc replace) {
        if (replace == null) {
            BlastAutoEquipment.useAutomatically(hero, item, EquipableItem.AC_EQUIP);
        } else {
            item.blastEquipReplacing(hero, replace);
        }
        if (!item.isEquipped(hero)) {
            throw new IllegalStateException("Eligible accessory failed to equip");
        }
        BlastLog.debug("auto-gear action=equip item=" + item.getClass().getSimpleName());
        return true;
    }
}
