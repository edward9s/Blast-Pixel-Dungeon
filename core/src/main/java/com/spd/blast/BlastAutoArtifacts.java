package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Bleeding;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Bless;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Blindness;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Cripple;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Healing;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Poison;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Slow;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Vertigo;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.AlchemistsToolkit;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChaliceOfBlood;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.CloakOfShadows;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.DriedRose;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HornOfPlenty;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.MasterThievesArmband;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.SandalsOfNature;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.SkeletonKey;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TalismanOfForesight;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.UnstableSpellbook;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.Scroll;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfUpgrade;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.TenguDartTrap;
import com.shatteredpixel.shatteredpixeldungeon.mechanics.ConeAOE;
import com.shatteredpixel.shatteredpixeldungeon.plants.Plant.Seed;
import com.shatteredpixel.shatteredpixeldungeon.plants.Rotberry;
import com.shatteredpixel.shatteredpixeldungeon.plants.Blindweed;
import com.shatteredpixel.shatteredpixeldungeon.plants.Mageroyal;
import com.shatteredpixel.shatteredpixeldungeon.plants.Sorrowmoss;
import com.shatteredpixel.shatteredpixeldungeon.plants.Starflower;
import com.shatteredpixel.shatteredpixeldungeon.plants.Stormvine;
import com.shatteredpixel.shatteredpixeldungeon.plants.Sungrass;
import com.shatteredpixel.shatteredpixeldungeon.plants.Swiftthistle;
import com.watabou.utils.PathFinder;
import com.watabou.utils.Point;

import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashSet;

/** Spend renewable artifact charges on native actions that train the equipped artifact. */
final class BlastAutoArtifacts {
    private final BitSet scanned = new BitSet();

    void reset() {
        scanned.clear();
    }

    static boolean trainStealth(Hero hero) {
        CloakOfShadows cloak = usable(hero, CloakOfShadows.class);
        return hero.invisible == 0 && cloak != null && cloak.blastStartStealth(hero);
    }

    static boolean trainInCombat(Hero hero, boolean[] safe) {
        return trainInCombat(hero, safe, null);
    }

    static boolean trainInCombat(Hero hero, boolean[] safe, Mob target) {
        MasterThievesArmband armband = usable(hero, MasterThievesArmband.class);
        HolyTome tome = usable(hero, HolyTome.class);
        TimekeepersHourglass hourglass = usable(hero, TimekeepersHourglass.class);
        SandalsOfNature sandals = usable(hero, SandalsOfNature.class);
        DriedRose rose = usable(hero, DriedRose.class);
        if (armband == null && tome == null && hourglass == null && sandals == null && rose == null) return false;
        List<Mob> targets;
        if (target == null) {
            targets = BlastAutoCombat.enemies(hero);
            targets.removeIf(mob -> !hero.fieldOfView[mob.pos]);
        } else {
            if (!hero.fieldOfView[target.pos]) return false;
            targets = Collections.singletonList(target);
        }
        if (!targets.isEmpty() && hero.invisible == 0 && safe[hero.pos]
                && hourglass != null && hourglass.blastFreeze(hero)) return true;
        if (!targets.isEmpty() && hero.invisible == 0 && safe[hero.pos]) {
            if (rose != null) {
                BlastAutoEquipment.outfitRoseWeapon(hero, rose);
                if (rose.blastSummon(hero, safe)) return true;
            }
            if (sandals != null && activateSandals(hero, sandals, targets)) return true;
        }
        for (Mob enemy : targets) {
            if (armband != null && armband.blastSteal(hero, enemy)) return true;
        }
        return tome != null && !targets.isEmpty() && BlastAutoCleric.cast(tome, hero, targets, safe);
    }

    boolean trainWhileIdle(Hero hero, boolean[] safe) {
        AlchemistsToolkit toolkit = trainable(hero, AlchemistsToolkit.class);
        if (toolkit != null && toolkit.blastEnergize(hero)) return true;

        ChaliceOfBlood chalice = trainable(hero, ChaliceOfBlood.class);
        if (chalice != null && chalice.blastPrick(hero)) return true;
        // Scrying and spells dispel existing stealth before it can train the cloak.
        if (hero.invisible > 0) return false;

        DriedRose rose = usable(hero, DriedRose.class);
        if (rose != null && !Dungeon.level.locked && rose.blastSummon(hero, safe)) return true;
        SandalsOfNature sandals = usable(hero, SandalsOfNature.class);
        if (sandals != null && activateSandals(hero, sandals, Collections.emptyList())) return true;

        TalismanOfForesight talisman = usable(hero, TalismanOfForesight.class);
        if (talisman != null && talisman.blastCanScry(hero) && scry(hero, talisman)) return true;

        HolyTome tome = usable(hero, HolyTome.class);
        return tome != null && BlastAutoCleric.cast(tome, hero, Collections.emptyList(), safe);
    }

    /** Only use plant effects whose target and consequences are predictable. */
    private static boolean activateSandals(Hero hero, SandalsOfNature sandals, List<Mob> targets) {
        Class<?> seed = sandals.curSeedEffect;
        int cell = hero.pos;
        if (seed == Mageroyal.Seed.class) {
            if (hero.buff(Poison.class) == null && hero.buff(Bleeding.class) == null
                    && hero.buff(Blindness.class) == null && hero.buff(Cripple.class) == null
                    && hero.buff(Slow.class) == null && hero.buff(Vertigo.class) == null) return false;
        } else if (seed == Sungrass.Seed.class) {
            // Ordinary sungrass requires standing still; the warden can heal while moving.
            if (hero.subClass != HeroSubClass.WARDEN || hero.HP * 2 > hero.HT
                    || hero.buff(Healing.class) != null) return false;
        } else if (seed == Starflower.Seed.class) {
            if (targets.isEmpty() || hero.buff(Bless.class) != null) return false;
        } else if (seed == Swiftthistle.Seed.class) {
            if (targets.isEmpty() || hero.buff(Swiftthistle.TimeBubble.class) != null
                    || hero.buff(TimekeepersHourglass.timeFreeze.class) != null) return false;
        } else if (seed == Sorrowmoss.Seed.class || seed == Blindweed.Seed.class
                || seed == Stormvine.Seed.class) {
            cell = -1;
            for (Mob target : targets) {
                if (Dungeon.level.distance(hero.pos, target.pos) > 3
                        || Actor.findChar(target.pos) != target) continue;
                if (seed == Sorrowmoss.Seed.class
                        && (target.buff(Poison.class) != null || target.isImmune(Poison.class))) continue;
                if (seed == Blindweed.Seed.class
                        && (target.buff(Blindness.class) != null || target.isImmune(Blindness.class))) continue;
                if (seed == Stormvine.Seed.class
                        && (target.buff(Vertigo.class) != null || target.isImmune(Vertigo.class))) continue;
                cell = target.pos;
                break;
            }
            if (cell < 0) return false;
        } else {
            return false;
        }
        if (!sandals.blastActivate(hero, cell)) return false;
        BlastLog.debug("auto-artifact item=SandalsOfNature action=activate seed="
                + seed.getSimpleName() + " target=" + cell);
        return true;
    }

    static boolean feed(Hero hero) {
        HornOfPlenty horn = trainable(hero, HornOfPlenty.class);
        if (horn != null && horn.isEquipped(hero)) {
            Food food = BlastAutoFood.foodForHorn(
                    hero.belongings.getAllItems(Food.class), BlastSettings.testAutoPlay());
            if (food != null && horn.blastFeed(hero, food)) return true;
        }

        SandalsOfNature sandals = trainable(hero, SandalsOfNature.class);
        if (sandals != null && sandals.isEquipped(hero)) {
            Seed seed = null;
            for (Seed candidate : hero.belongings.getAllItems(Seed.class)) {
                if (!(candidate instanceof Rotberry.Seed) && candidate.quantity() > 0
                        && sandals.canUseSeed(candidate)
                        && (seed == null || candidate.quantity() > seed.quantity())) {
                    seed = candidate;
                }
            }
            if (seed != null && sandals.blastFeed(hero, seed)) return true;
        }

        UnstableSpellbook spellbook = trainable(hero, UnstableSpellbook.class);
        if (spellbook != null && spellbook.isEquipped(hero)) {
            List<Scroll> scrolls = hero.belongings.getAllItems(Scroll.class);
            for (Scroll scroll : scrolls) {
                if (scroll.quantity() <= 0 || scroll instanceof ScrollOfUpgrade
                        || BlastAutoAlchemy.reserveForDivination(hero, scroll)) continue;
                if (spellbook.blastFeed(hero, scroll)) return true;
            }
        }

        return false;
    }

    static int secretExperience(int terrain, boolean tenguTrap) {
        if (terrain == Terrain.SECRET_DOOR) return 100;
        if (terrain == Terrain.SECRET_TRAP) return tenguTrap ? 2 : 5;
        return 0;
    }

    static boolean worthwhileScry(int secretExp, int awarenessExp, int mapExp, boolean fullCharge) {
        return secretExp > 0 || awarenessExp > 0 || (fullCharge && mapExp > 0);
    }

    private boolean scry(Hero hero, TalismanOfForesight talisman) {
        Level level = Dungeon.level;
        Point from = level.cellToPoint(hero.pos);
        LinkedHashSet<Integer> targets = new LinkedHashSet<>();
        float range = talisman.blastScryRange();
        // Aim at actual secrets as well as the eight exploration directions.
        // A narrow long-range cone may otherwise miss an off-axis hidden door.
        for (int cell = 0; cell < level.length(); cell++) {
            if (level.secret[cell] && secretExperience(level.map[cell], false) > 0
                    && cell != hero.pos && level.trueDistance(hero.pos, cell) <= Math.max(2, range)) {
                if (!level.adjacent(hero.pos, cell)
                        || level.insideMap(cell + (cell - hero.pos))) targets.add(cell);
            }
        }
        for (int offset : PathFinder.NEIGHBOURS8) {
            Point direction = level.cellToPoint(hero.pos + offset);
            int dx = direction.x - from.x;
            int dy = direction.y - from.y;
            int horizontal = dx == 0 ? level.width() + level.height()
                    : dx < 0 ? from.x : level.width() - 1 - from.x;
            int vertical = dy == 0 ? level.width() + level.height()
                    : dy < 0 ? from.y : level.height() - 1 - from.y;
            int target = hero.pos + Math.min(horizontal, vertical) * offset;
            if (target != hero.pos && !level.adjacent(hero.pos, target)) targets.add(target);
        }

        int best = -1;
        int bestSecretExp = 0;
        int bestExp = 0;
        ConeAOE bestCone = null;
        boolean fullCharge = talisman.blastScryFullCharge();
        for (int target : targets) {
            ConeAOE cone = talisman.blastScryPreview(hero, target);
            if (cone == null) continue;

            int secretExp = 0;
            int awarenessExp = 0;
            int mapExp = 0;
            for (int cell : cone.cells) {
                // Secrets may be newly created even in an earlier scanned area.
                if (level.secret[cell]) secretExp += secretExperience(level.map[cell],
                        level.traps.get(cell) instanceof TenguDartTrap);
                if (scanned.get(cell)) continue;
                if (level.discoverable[cell] && !level.visited[cell] && !level.mapped[cell]) mapExp++;
                Char character = Actor.findChar(cell);
                if (character != null && !hero.fieldOfView[cell]
                        && (character.alignment != Char.Alignment.NEUTRAL || character instanceof Mimic)
                        && character.alignment != hero.alignment
                        && character.buff(TalismanOfForesight.CharDetectTracker.class) == null) awarenessExp += 20;
                Heap heap = level.heaps.get(cell);
                if (heap != null && !heap.seen) awarenessExp += 10;
            }
            // SPD v4.0.3 caps mapping experience at twice the actual scry distance.
            mapExp = Math.min(mapExp, (int)(2 * level.trueDistance(hero.pos, cone.coreRay.collisionPos)));
            if (!worthwhileScry(secretExp, awarenessExp, mapExp, fullCharge)) continue;
            int exp = secretExp + awarenessExp + mapExp;
            if (secretExp > bestSecretExp || (secretExp == bestSecretExp && exp > bestExp)) {
                best = target;
                bestSecretExp = secretExp;
                bestExp = exp;
                bestCone = cone;
            }
        }
        if (bestCone == null) return false;
        for (int cell : bestCone.cells) scanned.set(cell);
        talisman.blastScry(hero, best);
        return true;
    }

    static SkeletonKey skeletonKey(Hero hero) {
        SkeletonKey key = usable(hero, SkeletonKey.class);
        return key != null && key.isEquipped(hero) ? key : null;
    }

    static boolean raiseKeyWall(Hero hero, boolean[] safe, int nextStep) {
        SkeletonKey key = skeletonKey(hero);
        if (key == null || !key.blastCanGainLevels() || !key.blastCanRaiseWall(hero)) return false;

        Level level = Dungeon.level;
        Blob wall = level.blobs.get(SkeletonKey.KeyWall.class);
        if (wall != null && wall.volume > 0) return false;

        int exit = nextStep;
        if (exit < 0) {
            for (int offset : PathFinder.CIRCLE8) {
                int cell = hero.pos + offset;
                if (level.insideMap(cell) && safe[cell] && level.passable[cell]) {
                    exit = cell;
                    break;
                }
            }
        }
        if (exit < 0) return false;

        // Try the three-cell walls first and use a diagonal when it is the only safe choice.
        for (int direction : new int[]{1, 3, 5, 7, 0, 2, 4, 6}) {
            int target = hero.pos + PathFinder.CIRCLE8[direction];
            if (canRaiseKeyWall(level, hero.pos, direction, safe, exit)) {
                if (!key.blastRaiseWall(hero, target)) return false;
                BlastLog.debug("auto-artifact item=SkeletonKey action=wall target=" + target);
                return true;
            }
        }
        return false;
    }

    static boolean canRaiseKeyWall(Level level, int origin, int direction, boolean[] safe, int exit) {
        int[] cells = SkeletonKey.blastWallCells(origin, direction);
        int target = cells[0];
        if (!level.insideMap(target) || !level.passable[target]
                || !(level.visited[target] || level.mapped[target])) return false;

        for (int cell : cells) {
            if (cell < 0 || cell >= level.length() || level.distance(origin, cell) > 2) return false;
            if (level.solid[cell]) continue;
            if (cell == exit || !wallTileSafe(level, cell, safe)) return false;
        }
        return true;
    }

    static boolean wallTileSafe(Level level, int cell, boolean[] safe) {
        return level.insideMap(cell) && safe[cell] && Actor.findChar(cell) == null
                && level.heaps.get(cell) == null && level.plants.get(cell) == null
                && level.traps.get(cell) == null && SkeletonKey.blastWallGround(level.map[cell]);
    }

    static boolean canUseSand(Hero hero) {
        return trainable(hero, TimekeepersHourglass.class) != null;
    }

    private static <T extends Artifact> T usable(Hero hero, Class<T> type) {
        T artifact = hero.belongings.getItem(type);
        return artifact != null && !artifact.cursed ? artifact : null;
    }

    private static <T extends Artifact> T trainable(Hero hero, Class<T> type) {
        T artifact = usable(hero, type);
        return artifact != null && artifact.blastCanGainLevels() ? artifact : null;
    }
}
