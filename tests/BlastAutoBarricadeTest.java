package com.spd.blast;

import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.GoldenKey;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.WornKey;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;

/** Headless checks for barricade explosion targeting and hero safety. */
public final class BlastAutoBarricadeTest {
    private static void check(boolean expected, boolean actual, String label) {
        if (expected != actual) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        com.watabou.utils.PathFinder.setMapSize(5, 5);
        boolean[] ground = new boolean[25];
        int[] distances = new int[25];
        java.util.Arrays.fill(distances, Integer.MAX_VALUE);
        ground[11] = ground[13] = true;
        distances[11] = 1;
        check(true, BlastAutoBarricade.connectsBlockedGround(12, distances, ground),
                "breachable wall connects reachable and blocked ground");
        distances[13] = 3;
        check(false, BlastAutoBarricade.connectsBlockedGround(12, distances, ground),
                "no blast if both sides already reachable");
        distances[13] = Integer.MAX_VALUE;
        ground[13] = false;
        check(false, BlastAutoBarricade.connectsBlockedGround(12, distances, ground),
                "no blast into solid or hazardous ground");
        check(true, BlastAutoBarricade.demolitionTarget(Terrain.BARRICADE, false, false),
                "ordinary barricade remains an auto-demolition objective");
        check(true, BlastAutoBarricade.demolitionTarget(Terrain.BOOKSHELF, true, false),
                "runestone-room bookshelf can be demolished");
        check(false, BlastAutoBarricade.demolitionTarget(Terrain.BOOKSHELF, false, false),
                "ordinary library bookshelves must be preserved");
        check(false, BlastAutoBarricade.demolitionTarget(Terrain.WALL, true, false),
                "stone wall is not a wooden demolition objective");
        check(false, BlastAutoBarricade.demolitionTarget(Terrain.DOOR, true, false),
                "normal doors remain outside the barricade task");
        check(true, BlastAutoBarricade.demolitionTarget(Terrain.EMPTY, false, true),
                "web on ordinary floor is a demolition objective");
        check(false, BlastAutoBarricade.demolitionTarget(Terrain.EMPTY, false, false),
                "bare floor is not a demolition objective");
        check(true, BlastAutoBarricade.demolitionTarget(Terrain.BOOKSHELF, false, true),
                "a web overlay is removable even on otherwise protected terrain");
        check(true, (Terrain.flags[Terrain.BOOKSHELF] & Terrain.FLAMABLE) != 0,
                "native ordinary bombs can destroy bookshelf terrain");

        Heap loot = new Heap();
        loot.items.add(new LeatherArmor());
        check(false, BlastAutoBarricade.risksLoot(loot, false),
                "blast-proof armor does not prevent clearing webs");
        loot.items.add(new BlastHastePickup());
        check(true, BlastAutoBarricade.risksLoot(loot, false),
                "ground haste pickup must be protected");
        loot.type = Heap.Type.CHEST;
        check(false, BlastAutoBarricade.risksLoot(loot, false),
                "a single explosion opens a chest without destroying its contents");
        loot.items.add(new GoldenKey(1));
        check(true, BlastAutoBarricade.risksLoot(loot, true),
                "demolition can destroy ordinary keys even inside containers");
        loot.items.clear();
        loot.items.add(new WornKey(5));
        check(false, BlastAutoBarricade.risksLoot(loot, true),
                "boss progression keys remain protected");

        boolean[] footprint = {false, true, true, false};
        check(true, BlastAutoBarricade.reachesSafely(footprint, 2, 0, false),
                "distant throw outside blast");
        check(false, BlastAutoBarricade.reachesSafely(footprint, 2, 1, false),
                "unprotected hero inside blast");
        check(true, BlastAutoBarricade.reachesSafely(footprint, 2, 1, true),
                "protected hero inside blast");
        check(false, BlastAutoBarricade.reachesSafely(footprint, 3, 0, true),
                "blast must reach barricade");
        try {
            BlastAutoBarricade.reachesSafely(footprint, 4, 0, true);
            throw new AssertionError("Out-of-map barricade should fail fast");
        } catch (IllegalArgumentException expected) {
            // Invalid cells must not be passed to a bomb.
        }
        System.out.println("BlastAutoBarricadeTest passed");
    }
}
