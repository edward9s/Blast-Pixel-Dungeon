package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;

/** Share the hero's protection from harmful bomb effects with allies. */
public final class BlastBombSafety {
    private BlastBombSafety() {}

    public static boolean protects(Char target) {
        Hero hero = Dungeon.hero;
        return hero != null && target != null && (target == hero || target.alignment == Char.Alignment.ALLY)
                && (hero.buff(BlastIndestructible.class) != null
                    || hero.buff(BlastTestBuffs.Indestructible.class) != null);
    }
}
