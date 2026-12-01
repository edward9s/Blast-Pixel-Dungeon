#!/usr/bin/env python3
"""Expose native artifact actions without opening player targeting windows."""
from pathlib import Path
import sys
from textwrap import dedent, indent


def replace(source: str, before: str, after: str) -> str:
    if source.count(before) != 1:
        raise ValueError(f"expected exactly one anchor: {before.strip()[:120]}")
    return source.replace(before, after, 1)


def insert(source: str, anchor: str, method: str) -> str:
    return replace(source, anchor, indent(dedent(method).strip("\n"), "\t") + "\n\n" + anchor)


def patch_talisman(source: str) -> str:
    start = "\t\t\t\t//enforces at least 2 tiles of distance\n"
    end = "\t\t\t\tfloat discoveredTiles = 0;"
    if source.count(start) != 1 or source.count(end) != 1:
        raise ValueError("expected the native scry targeting and discovery code")
    first = source.index(start)
    last = source.index(end, first)
    aim, cone = source[first:last].split("\t\t\t\t//starts at ", 1)
    aim = dedent(aim).replace("curUser.pos", "hero.pos")
    cone = dedent("\t\t\t\t//starts at " + cone).replace("curUser.pos", "hero.pos")
    cone = cone.replace("ConeAOE cone = ", "return ")
    source = source[:first] + (
        "\t\t\t\ttarget = scryTarget(curUser, target);\n"
        "\t\t\t\tfloat dist = Dungeon.level.trueDistance(curUser.pos, target);\n"
        "\t\t\t\tConeAOE cone = scryCone(curUser, target);\n\n"
    ) + source[last:]
    methods = (
        "\tprivate int scryTarget(Hero hero, int target) {\n"
        + indent(aim.rstrip(), "\t\t") + "\n\t\treturn target;\n\t}\n\n"
        "\tprivate ConeAOE scryCone(Hero hero, int target) {\n"
        "\t\tfloat dist = Dungeon.level.trueDistance(hero.pos, target);\n"
        + indent(cone.rstrip(), "\t\t") + "\n\t}\n\n"
    )
    # Distance is recalculated by the caller after normalizing the target.
    methods = methods.replace("\n\t\t\tdist = Dungeon.level.trueDistance(hero.pos, target);", "")
    source = insert(source, "\tpublic CellSelector.Listener scry", r"""
        public boolean blastCanScry(Hero hero) {
            return charge >= 5 && actions(hero).contains(AC_SCRY);
        }

        public ConeAOE blastScryPreview(Hero hero, int target) {
            int aim = scryTarget(hero, target);
            return aim == hero.pos ? null : scryCone(hero, aim);
        }

        public void blastScry(Hero hero, int target) {
            super.execute(hero, AC_SCRY);
            scry.onSelect(target);
        }
    """)
    return replace(source, "\tpublic boolean blastCanScry", methods + "\tpublic boolean blastCanScry")


def patch(root: Path) -> None:
    artifacts = root / "items/artifacts"
    spells = root / "actors/hero/spells"
    methods = [
        (artifacts / "Artifact.java", "\t//transfers upgrades", r"""
            public boolean blastCanGainLevels() {
                return level() < levelCap && exp >= 0;
            }
        """),
        (artifacts / "CloakOfShadows.java", "\t@Override\n\tpublic void activate", r"""
            public boolean blastStartStealth(Hero hero) {
                if (activeBuff != null || !actions(hero).contains(AC_STEALTH)) return false;
                execute(hero, AC_STEALTH);
                return true;
            }
        """),
        (artifacts / "MasterThievesArmband.java", "\tpublic CellSelector.Listener targeter", r"""
            public boolean blastSteal(Hero hero, Mob target) {
                if (!actions(hero).contains(AC_STEAL)
                        || !Dungeon.level.adjacent(hero.pos, target.pos)
                        || Actor.findChar(target.pos) != target
                        || target.buff(StolenTracker.class) != null
                        || target.buff(Blindness.class) != null) return false;
                super.execute(hero, AC_STEAL);
                targeter.onSelect(target.pos);
                return true;
            }
        """),
        (artifacts / "SkeletonKey.java", "\tpublic CellSelector.Listener targeter", r"""
            public boolean blastCanOpen(Hero hero, int cell) {
                if (!actions(hero).contains(AC_INSERT)
                        || !Dungeon.level.visited[cell] && !Dungeon.level.mapped[cell]) return false;
                switch (Dungeon.level.map[cell]) {
                    case Terrain.LOCKED_DOOR:
                        return !Dungeon.level.locked && Dungeon.branch == 0 && charge >= 1;
                    case Terrain.CRYSTAL_DOOR:
                        return charge >= 5;
                    case Terrain.DOOR:
                    case Terrain.OPEN_DOOR:
                    case Terrain.HERO_LKD_DR:
                    case Terrain.LOCKED_EXIT:
                        return false;
                    default:
                        Heap heap = Dungeon.level.heaps.get(cell);
                        return heap != null && (heap.type == Heap.Type.LOCKED_CHEST && charge >= 2
                                || heap.type == Heap.Type.CRYSTAL_CHEST && charge >= 5);
                }
            }

            public boolean blastOpen(Hero hero, int cell) {
                if (!Dungeon.level.adjacent(hero.pos, cell) || !blastCanOpen(hero, cell)) return false;
                super.execute(hero, AC_INSERT);
                targeter.onSelect(cell);
                return true;
            }
        """),
        (artifacts / "ChaliceOfBlood.java", "\tprivate int minPrickDmg", r"""
            public boolean blastPrick(Hero hero) {
                // Even the maximum roll must leave at least half the hero's health.
                if (!actions(hero).contains(AC_PRICK) || hero.buff(Doom.class) != null) return false;
                double multiplier = Math.max(1, RingOfTenacity.effectiveDamageMultiplier(hero));
                int maxLoss = Math.max(1, (int)Math.ceil(maxPrickDmg() * multiplier) - hero.shielding());
                if (hero.HP - maxLoss < (hero.HT + 1) / 2) return false;
                prick(hero);
                return true;
            }
        """),
        (artifacts / "HornOfPlenty.java", "\tpublic void doEatEffect", r"""
            public boolean blastFeed(Hero hero, Food food) {
                if (!actions(hero).contains(AC_STORE)) return false;
                super.execute(hero, AC_STORE);
                itemSelector.onSelect(food);
                return true;
            }
        """),
        (artifacts / "SandalsOfNature.java", "\tprotected WndBag.ItemSelector itemSelector", r"""
            public boolean blastFeed(Hero hero, Plant.Seed seed) {
                if (!actions(hero).contains(AC_FEED) || !canUseSeed(seed)) return false;
                super.execute(hero, AC_FEED);
                itemSelector.onSelect(seed);
                return true;
            }
        """),
        (artifacts / "UnstableSpellbook.java", "\tprotected WndBag.ItemSelector itemSelector", r"""
            public boolean blastFeed(Hero hero, Scroll scroll) {
                int index = scrolls.indexOf(scroll.getClass());
                if (!actions(hero).contains(AC_ADD) || !scroll.isIdentified()
                        || index < 0 || index > 1) return false;
                super.execute(hero, AC_ADD);
                itemSelector.onSelect(scroll);
                return true;
            }
        """),
        (spells / "GuidingLight.java", "\t@Override\n\tpublic float chargeUse", r"""
            public boolean blastCast(HolyTome tome, Hero hero, Char target) {
                if (!tome.canCast(hero, this)
                        || Actor.findChar(new Ballistica(hero.pos, target.pos, targetingFlags()).collisionPos)
                            != target) return false;
                onTargetSelected(tome, hero, target.pos);
                return true;
            }
        """),
    ]
    updates = {}
    for path, anchor, method in methods:
        updates[path] = insert(path.read_text(encoding="utf-8"), anchor, method)
    chalice = artifacts / "ChaliceOfBlood.java"
    updates[chalice] = replace(updates[chalice],
                              "import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;",
                              "import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Doom;\n"
                              "import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;")
    updates[chalice] = replace(updates[chalice],
                              "import com.shatteredpixel.shatteredpixeldungeon.items.Item;",
                              "import com.shatteredpixel.shatteredpixeldungeon.items.Item;\n"
                              "import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfTenacity;")
    talisman = artifacts / "TalismanOfForesight.java"
    updates[talisman] = patch_talisman(talisman.read_text(encoding="utf-8"))
    for path, source in updates.items():
        path.write_text(source, encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_auto_artifacts.py <spd-java-root>")
    patch(Path(sys.argv[1]))
