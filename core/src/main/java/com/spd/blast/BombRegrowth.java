package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Regrowth;

/** Bomb Regrowth honors Bombproof while preserving its healing effects. */
public final class BombRegrowth extends Regrowth {

    @Override
    protected boolean shouldRoot(Char target) {
        return !BlastBombSafety.protects(target);
    }
}
