#!/usr/bin/env python3
"""Expose native Alchemist's Toolkit readiness to automatic alchemy."""
from pathlib import Path
import sys


def patch(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    anchor = (
        "\tpublic int availableEnergy(){\n"
        "\t\treturn charge;\n"
        "\t}\n"
    )
    replacement = (
        "\tpublic boolean blastIsMaxLevel() {\n"
        "\t\treturn level() >= levelCap;\n"
        "\t}\n\n"
        "\t/** Same readiness requirements as the native BREW action. */\n"
        "\tpublic boolean canBrewNow(Hero hero) {\n"
        "\t\treturn isEquipped(hero) && !cursed && hero.buff(MagicImmune.class) == null\n"
        "\t\t\t\t&& warmUpDelay <= 0;\n"
        "\t}\n"
        "\n"
        + anchor
    )
    if "public boolean canBrewNow(Hero hero)" in source:
        raise SystemExit(f"{path}: native AlchemistsToolkit is already patched")
    if source.count(anchor) != 1:
        raise SystemExit(f"{path}: expected one native AlchemistsToolkit.availableEnergy anchor")
    manual_one = (
        "\t\t\t\t\t\t\tDungeon.energy -= 6;\n"
        "\t\t\t\t\t\t\tSample.INSTANCE.play(Assets.Sounds.DRINK);\n"
        "\t\t\t\t\t\t\tSample.INSTANCE.playDelayed(Assets.Sounds.PUFF, 0.5f);\n"
        "\t\t\t\t\t\t\tDungeon.hero.sprite.operate(Dungeon.hero.pos);\n"
        "\t\t\t\t\t\t\tupgrade();\n"
        "\t\t\t\t\t\t\tCatalog.countUse(AlchemistsToolkit.class);"
    )
    if source.count(manual_one) != 1:
        raise SystemExit(f"{path}: expected one native single-level energize action")
    auto_energize = """
\tpublic boolean blastEnergize(Hero hero) {
\t\tif (Dungeon.energy < 6 || !actions(hero).contains(AC_ENERGIZE)) return false;
\t\thero.busy();
\t\tenergizeOnce(hero);
\t\treturn true;
\t}

\tprivate void energizeOnce(Hero hero) {
""" + manual_one.replace("\t" * 7, "\t" * 2).replace("Dungeon.hero", "hero") + """
\t}

"""
    source = source.replace(manual_one, "\t\t\t\t\t\t\tenergizeOnce(Dungeon.hero);", 1)
    path.write_text(source.replace(anchor, auto_energize + replacement, 1), encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_auto_alchemists_toolkit.py <AlchemistsToolkit.java>")
    patch(Path(sys.argv[1]))
