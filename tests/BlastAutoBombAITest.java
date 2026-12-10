package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.DemonSpawner;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Warlock;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Ghost;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.ImpShopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.MirrorImage;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.RatKing;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Shopkeeper;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Wandmaker;
import com.shatteredpixel.shatteredpixeldungeon.items.bombs.Bomb;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerLevel;
import com.watabou.noosa.Game;

import java.util.Arrays;
import java.util.HashSet;

/** Headless checks for automatic bomb targeting and collateral safety. */
public final class BlastAutoBombAITest {
    private static void regrowth(boolean expected, boolean rooted, boolean effectAtTarget) {
        if (BlastAutoBombAI.regrowthReady(rooted, effectAtTarget) != expected) {
            throw new AssertionError("Unexpected Regrowth targeting policy");
        }
    }

    private static void collateral(boolean expected, Mob mob, String label) {
        if (BlastAutoBombAI.ignoresBombCollateral(mob) != expected) {
            throw new AssertionError("Unexpected bomb collateral policy: " + label);
        }
    }

    private static void outsideVisionBombs() {
        Actor.clear();
        Level floor = Dungeon.level = new SewerLevel();
        floor.setSize(15, 15);
        floor.mobs = new HashSet<>();
        Arrays.fill(floor.passable, true);
        Hero hero = Dungeon.hero = new Hero();
        hero.pos = 7 * floor.width() + 4;
        hero.fieldOfView = floor.heroFOV;
        Actor.add(hero);

        Rat target = new Rat();
        target.state = target.SLEEPING;
        target.pos = hero.pos + 6;
        floor.mobs.add(target);
        Actor.add(target);
        Bomb bomb = new Bomb();
        if (BlastAutoBombAI.findTarget(hero, bomb, true, false, false) != target
                || BlastAutoBombAI.findTarget(hero, bomb, false, false, false) != null) {
            throw new AssertionError("An unseen sleeping enemy may be reached by a throw but out of placement range");
        }
        int wall = hero.pos + 2;
        floor.passable[wall] = false;
        floor.solid[wall] = true;
        if (BlastAutoBombAI.findTarget(hero, bomb, true, false, false) != null) {
            throw new AssertionError("A blocked throw must still reach its target with the blast");
        }
        floor.passable[wall] = true;
        floor.solid[wall] = false;

        target.pos = hero.pos + 1;
        if (BlastAutoBombAI.findTarget(hero, bomb, false, false, false) != target) {
            throw new AssertionError("A bomb may be placed beside an unseen sleeping enemy");
        }
        Warlock warlock = new Warlock();
        warlock.pos = hero.pos + floor.width();
        warlock.state = warlock.SLEEPING;
        floor.mobs.add(warlock);
        Actor.add(warlock);
        if (BlastAutoBombAI.findTarget(hero, bomb, false, false, true) != warlock
                || !BlastAutoBarricade.canDetonate(bomb.blastWarningCells(hero.pos),
                    target.pos, hero.pos, true)) {
            throw new AssertionError("Ranged targeting and terrain blasts must allow sleeping enemies");
        }

        Shopkeeper shopkeeper = new Shopkeeper();
        shopkeeper.pos = hero.pos - 1;
        floor.mobs.add(shopkeeper);
        if (BlastAutoBombAI.findTarget(hero, bomb, false, false, false) != null) {
            throw new AssertionError("Unseen targets must still respect bomb collateral protection");
        }
    }

    private static void terrainBlastAllies() {
        Actor.clear();
        Level floor = Dungeon.level = new SewerLevel();
        floor.setSize(15, 15);
        floor.mobs = new HashSet<>();
        Hero hero = Dungeon.hero = new Hero();
        hero.pos = 7 * floor.width() + 7;
        hero.fieldOfView = floor.heroFOV;
        Actor.add(hero);

        Rat ally = new Rat();
        ally.alignment = Char.Alignment.ALLY;
        ally.pos = hero.pos + 1;
        floor.mobs.add(ally);
        boolean[] blast = new boolean[floor.length()];
        int target = hero.pos + 2;
        blast[target] = blast[ally.pos] = true;

        if (BlastAutoBarricade.canDetonate(blast, target, hero.pos, false)) {
            throw new AssertionError("Unprotected allies must block terrain blasts");
        }
        BlastIndestructible temporary = BlastIndestructible.grant(hero);
        if (!BlastAutoBarricade.canDetonate(blast, target, hero.pos, true)) {
            throw new AssertionError("Temporary bomb immunity protects allies in terrain blasts");
        }
        temporary.detach();
        if (BlastAutoBarricade.canDetonate(blast, target, hero.pos, false)) {
            throw new AssertionError("Allies must block terrain blasts again after immunity expires");
        }
        BlastTestBuffs.Indestructible permanent =
                Buff.affect(hero, BlastTestBuffs.Indestructible.class);
        try {
            if (!BlastAutoBarricade.canDetonate(blast, target, hero.pos, true)) {
                throw new AssertionError("Test-mode bomb immunity protects allies in terrain blasts");
            }
            Shopkeeper shopkeeper = new Shopkeeper();
            shopkeeper.pos = target;
            floor.mobs.add(shopkeeper);
            if (BlastAutoBarricade.canDetonate(blast, target, hero.pos, true)) {
                throw new AssertionError("Bomb immunity must not remove shopkeeper protection");
            }
        } finally {
            permanent.detach();
        }
    }

    public static void main(String[] args) {
        Game.version = "test";
        // Neither rooted nor under Regrowth: the target is eligible immediately.
        regrowth(true, false, false);
        regrowth(false, true, false);
        regrowth(false, false, true);
        regrowth(false, true, true);

        // A bomb can hit an enemy within the blast even if the throw landed
        // short of the enemy because of a wall or another obstruction.
        boolean[] blast = {false, true, true, false};
        if (!BlastAutoBombAI.blastReachesTarget(blast, 2)
                || BlastAutoBombAI.blastReachesTarget(blast, 3)) {
            throw new AssertionError("Bomb targeting must use the blast footprint");
        }
        try {
            BlastAutoBombAI.blastReachesTarget(blast, 4);
            throw new AssertionError("Invalid target should fail fast");
        } catch (IllegalArgumentException expected) {
            // The blast map must cover the queried cell.
        }
        // SPD quest NPCs ignore damage and harmful buffs, so they can be in a blast.
        collateral(true, new Ghost(), "sad ghost");
        collateral(true, new Wandmaker(), "wandmaker");
        collateral(true, new Blacksmith(), "blacksmith");
        collateral(true, new Imp(), "quest imp");
        // These extra cases guard the common NPC rule against a name whitelist.
        collateral(true, new RatKing(), "rat king");
        // Shopkeepers react to harm and flee; allied summons can be damaged.
        collateral(false, new Shopkeeper(), "shopkeeper");
        collateral(false, new ImpShopkeeper(), "imp shopkeeper");
        collateral(false, new MirrorImage(), "ally NPC");
        collateral(false, new DemonSpawner(), "demon spawner");
        collateral(false, new Rat(), "ordinary monster");

        outsideVisionBombs();
        terrainBlastAllies();

        System.out.println("BlastAutoBombAITest passed");
    }
}
