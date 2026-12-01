package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.AllyBuff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Bless;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.LostInventory;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.PowerOfMany;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfMagicMapping;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfRecharging;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ScrollOfForesight;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ScrollOfMysticalEnergy;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator;
import com.watabou.utils.BArray;
import com.watabou.utils.PathFinder;

import java.util.List;

/** Uses the Holy Tome's actual Action Indicator assignment. */
final class BlastAutoCleric {
    private BlastAutoCleric() {}

    static ClericSpell readySpell(HolyTome tome, Hero hero) {
        ClericSpell spell = tome.blastQuickSpell();
        return spell != null && !tome.cursed && tome.canCast(hero, spell) ? spell : null;
    }

    static boolean cast(HolyTome tome, Hero hero, List<Mob> enemies, boolean[] safe) {
        ClericSpell spell = readySpell(tome, hero);
        if (spell == null) return false;
        if (spell instanceof InventoryClericSpell) {
            if (!enemies.isEmpty()) return false;
            for (Item item : hero.belongings) {
                if (hero.belongings.contains(item)
                        && ((InventoryClericSpell) spell).blastCastOn(tome, hero, item)) return true;
            }
            return false;
        }
        if (spell instanceof TargetedClericSpell) {
            int target = target(spell, hero, enemies, safe);
            if (target < 0) return false;
            ((TargetedClericSpell) spell).blastCastAt(tome, hero, target);
            return true;
        }
        if (!shouldCast(spell, hero, enemies)) return false;
        hero.busy();
        spell.onCast(tome, hero);
        return true;
    }

    private static boolean shouldCast(ClericSpell spell, Hero hero, List<Mob> enemies) {
        if (spell == HolyWard.INSTANCE) return hero.buff(HolyWard.HolyArmBuff.class) == null;
        if (spell == HolyWeapon.INSTANCE) return hero.buff(HolyWeapon.HolyWepBuff.class) == null;
        if (spell == DivineSense.INSTANCE) return hero.buff(DivineSense.DivineSenseTracker.class) == null;
        if (spell == AuraOfProtection.INSTANCE) return hero.buff(AuraOfProtection.AuraBuff.class) == null;
        if (spell == Radiance.INSTANCE || spell == Judgement.INSTANCE) {
            return !enemies.isEmpty() && areaTargetsSafe(hero, enemies, null);
        }
        if (spell == Cleanse.INSTANCE) {
            for (Buff buff : hero.buffs()) {
                if (buff.type == Buff.buffType.NEGATIVE
                        && !(buff instanceof LostInventory) && !(buff instanceof AllyBuff)) return true;
            }
            return false;
        }
        if (spell == DivineIntervention.INSTANCE) return !enemies.isEmpty() || hero.HP < hero.HT;
        if (spell == RecallInscription.INSTANCE) {
            Class<? extends Item> item = hero.buff(RecallInscription.UsedItemTracker.class).item;
            return item == ScrollOfMagicMapping.class || item == ScrollOfForesight.class
                    || item == ScrollOfRecharging.class || item == ScrollOfMysticalEnergy.class;
        }
        Char ally = PowerOfMany.getPoweredAlly();
        if (spell == LifeLinkSpell.INSTANCE) {
            if (ally == null) ally = Stasis.getStasisAlly();
            return ally != null && ally.buff(LifeLinkSpell.LifeLinkSpellBuff.class) == null;
        }
        if (spell == Stasis.INSTANCE) {
            return ally != null && ally.isAlive() && ally.HP * 3 <= ally.HT
                    && !enemies.isEmpty() && Stasis.getStasisAlly() == null;
        }
        // Trinity forms require a second choice of item effect.
        return false;
    }

    private static int target(ClericSpell spell, Hero hero, List<Mob> enemies, boolean[] safe) {
        if (spell == BlessSpell.INSTANCE) {
            return hero.fieldOfView[hero.pos] && hero.buff(Bless.class) == null ? hero.pos : -1;
        }
        if (spell == LayOnHands.INSTANCE) {
            return hero.HP < hero.HT || (!enemies.isEmpty() && hero.shielding() == 0) ? hero.pos : -1;
        }
        if (spell == MnemonicPrayer.INSTANCE) {
            for (Buff buff : hero.buffs()) {
                if (buff.type == Buff.buffType.POSITIVE && !buff.mnemonicExtended
                        && buff.icon() != BuffIndicator.NONE) return hero.pos;
            }
            return -1;
        }
        if (spell == HallowedGround.INSTANCE) return hallowedGround(hero, enemies);
        if (spell == WallOfLight.INSTANCE) return lightWall(hero, safe);
        if (enemies.isEmpty()) return -1;
        if (spell == Flash.INSTANCE || spell == BeamingRay.INSTANCE) {
            return movementTarget(spell, hero, enemies.get(0), safe);
        }
        for (Mob enemy : enemies) {
            if (Actor.findChar(enemy.pos) != enemy) continue;
            if (spell == Smite.INSTANCE && hero.canAttack(enemy)
                    && BlastAutoCombat.meleeCollateralSafe(hero, enemy)) return enemy.pos;
            if (spell == ShieldOfLight.INSTANCE && hero.buff(ShieldOfLight.ShieldOfLightTracker.class) == null) {
                return enemy.pos;
            }
            if ((spell == GuidingLight.INSTANCE || spell == Sunray.INSTANCE || spell == HolyLance.INSTANCE)
                    && new Ballistica(hero.pos, enemy.pos, spell.targetingFlags()).collisionPos == enemy.pos) {
                return enemy.pos;
            }
        }
        return -1;
    }

    private static int hallowedGround(Hero hero, List<Mob> enemies) {
        Level level = Dungeon.level;
        if (!hero.fieldOfView[hero.pos] || level.solid[hero.pos] || hero.shielding() >= 15
                || Blob.volumeAt(hero.pos, HallowedGround.HallowedTerrain.class) > 0) return -1;
        PathFinder.buildDistanceMap(hero.pos, BArray.not(level.solid, null),
                hero.pointsInTalent(Talent.HALLOWED_GROUND));
        return areaTargetsSafe(hero, enemies, PathFinder.distance) ? hero.pos : -1;
    }

    private static boolean areaTargetsSafe(Hero hero, List<Mob> enemies, int[] distances) {
        for (Char ch : Actor.chars()) {
            boolean affected = distances == null ? hero.fieldOfView[ch.pos]
                    : distances[ch.pos] != Integer.MAX_VALUE;
            if (affected && ch.alignment != hero.alignment && !enemies.contains(ch)) return false;
        }
        return true;
    }

    private static int movementTarget(ClericSpell spell, Hero hero, Mob enemy, boolean[] safe) {
        Level level = Dungeon.level;
        boolean flash = spell == Flash.INSTANCE;
        if (flash && !level.passable[hero.pos]) return -1;
        Char mover = flash ? hero : PowerOfMany.getPoweredAlly();
        if (mover == null) mover = Stasis.getStasisAlly();
        if (mover == null) return -1;
        int origin = mover == Stasis.getStasisAlly() ? hero.pos : mover.pos;
        int range = flash ? 2 + hero.pointsInTalent(Talent.FLASH) : 4 * hero.pointsInTalent(Talent.BEAMING_RAY);
        if (Char.hasProp(mover, Char.Property.IMMOVABLE)) range /= 2;
        if (flash) PathFinder.buildDistanceMap(origin, BArray.or(level.passable, level.avoid, null));
        int distance = level.distance(origin, enemy.pos);
        int best = -1;
        for (int cell = 0; cell < safe.length; cell++) {
            if (cell == origin || !safe[cell] || !level.passable[cell] || !hero.fieldOfView[cell]
                    || !level.visited[cell] && !level.mapped[cell]
                    || level.distance(origin, cell) > range || Actor.findChar(cell) != null
                    || flash && PathFinder.distance[cell] == Integer.MAX_VALUE) continue;
            int remaining = level.distance(cell, enemy.pos);
            if (remaining + 1 < distance) {
                best = cell;
                distance = remaining + 1;
            }
        }
        return best;
    }

    private static int lightWall(Hero hero, boolean[] safe) {
        Level level = Dungeon.level;
        Blob wall = level.blobs.get(WallOfLight.LightWall.class);
        if (level.locked || wall != null && wall.volume > 0) return -1;
        int length = hero.pointsInTalent(Talent.WALL_OF_LIGHT);
        for (int direction : new int[]{1, 3, 5, 7}) {
            int target = hero.pos + PathFinder.CIRCLE8[direction];
            int escape = hero.pos + PathFinder.CIRCLE8[(direction + 4) % 8];
            if (!level.insideMap(target) || !BlastAutoArtifacts.wallTileSafe(level, target, safe)
                    || !level.insideMap(escape) || !safe[escape] || !level.passable[escape]) continue;
            int sideways = direction % 4 == 1 ? 1 : level.width();
            boolean clear = true;
            for (int sign : new int[]{-1, 1}) {
                for (int i = 1; i <= length; i++) {
                    int cell = target + sign * i * sideways;
                    if (!level.insideMap(cell)) break;
                    if (!level.solid[cell] && !BlastAutoArtifacts.wallTileSafe(level, cell, safe)) clear = false;
                }
            }
            if (clear) return target;
        }
        return -1;
    }
}
