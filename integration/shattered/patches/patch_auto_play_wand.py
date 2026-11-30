#!/usr/bin/env python3
"""Expose the native wand zap flow to Blast's actor-driven auto-play test."""
from pathlib import Path
import sys


def replace_once(source: str, old: str, new: str, path: Path) -> str:
    if source.count(old) != 1:
        raise SystemExit(f"{path}: expected one {old!r}")
    return source.replace(old, new, 1)


def patch(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    anchor = "\tpublic boolean tryToZap( Hero owner, int target ){"

    addition = (
        "\t/** Side-effect-free eligibility for automatic wand selection. */\n"
        "\tpublic boolean blastAutoCanZap(Hero hero) {\n"
        "\t\treturn curCharges >= chargesPerCast() && !cursed\n"
        "\t\t\t\t&& hero.buff(MagicImmune.class) == null;\n"
        "\t}\n\n"
        "\t/** Fire an aim cell already validated by Blast's combat policy. */\n"
        "\tpublic boolean blastAutoZap(Hero hero, int target) {\n"
        "\t\tif (!blastAutoCanZap(hero) || target == hero.pos) return false;\n"
        "\t\tif (new Ballistica(hero.pos, target, collisionProperties(target)).collisionPos == hero.pos) return false;\n"
        "\t\tcurUser = hero;\n"
        "\t\tcurItem = this;\n"
        "\t\treturn blastZapper.cast(target, true);\n"
        "\t}\n\n"
        "\tpublic void blastSelectZap(Hero hero, Item source) {\n"
        "\t\tGameScene.selectCell(new CellSelector.Listener() {\n"
        "\t\t\t@Override\n"
        "\t\t\tpublic void onSelect(Integer target) {\n"
        "\t\t\t\tif (target != null) {\n"
        "\t\t\t\t\tcom.spd.blast.BlastAutoPlay.requestManualZap(hero, Wand.this, source, target);\n"
        "\t\t\t\t}\n"
        "\t\t\t}\n\n"
        "\t\t\t@Override\n"
        "\t\t\tpublic String prompt() {\n"
        "\t\t\t\treturn blastZapper.prompt();\n"
        "\t\t\t}\n"
        "\t\t});\n"
        "\t}\n\n"
        "\tpublic boolean blastManualZap(Hero hero, Item source, int target) {\n"
        "\t\tif (source instanceof MagesStaff) {\n"
        "\t\t\tMagesStaff staff = (MagesStaff) source;\n"
        "\t\t\tcursed = staff.cursed || staff.hasCurseEnchant();\n"
        "\t\t}\n"
        "\t\tcurUser = hero;\n"
        "\t\tcurItem = this;\n"
        "\t\treturn blastZapper.cast(target, false);\n"
        "\t}\n\n"
    )
    source = replace_once(source, anchor, addition + anchor, path)
    execute = "\tpublic void execute( Hero hero, String action ) {\n"
    source = replace_once(
        source, execute,
        execute + "\t\tif (action.equals(AC_ZAP) && com.spd.blast.BlastSettings.testAutoPlay()) {\n"
        "\t\t\tblastSelectZap(hero, this);\n"
        "\t\t\treturn;\n"
        "\t\t}\n", path,
    )
    declaration = "\tprotected static CellSelector.Listener zapper = new  CellSelector.Listener() {"
    zapper = (
        "\t/** True only while executing the effects of an automatic cast. */\n"
        "\tprotected boolean blastAutomatic;\n\n"
        "\tprivate static final WandZapper blastZapper = new WandZapper();\n"
        "\tprotected static CellSelector.Listener zapper = blastZapper;\n\n"
        "\tprivate static class WandZapper extends CellSelector.Listener {"
    )
    listener = "\t\tpublic void onSelect( Integer target ) {"
    selector = (
        "\t\tpublic void onSelect( Integer target ) {\n"
        "\t\t\tcast(target, false);\n"
        "\t\t}\n\n"
        "\t\tboolean cast(Integer target, boolean automatic) {"
    )
    effect = "\t\t\t\t\t\t\tcurWand.onZap(shot);"
    flagged = (
        "\t\t\t\t\t\t\tcurWand.blastAutomatic = automatic;\n"
        "\t\t\t\t\t\t\ttry {\n"
        "\t\t\t\t\t\t\t\tcurWand.onZap(shot);\n"
        "\t\t\t\t\t\t\t} finally {\n"
        "\t\t\t\t\t\t\t\tcurWand.blastAutomatic = false;\n"
        "\t\t\t\t\t\t\t}"
    )
    end = "\n\t};\n\t\n\tpublic class Charger"
    for old, new in (
        (declaration, zapper), (listener, selector), (effect, flagged),
        (end, "\n\t}\n\t\n\tpublic class Charger"),
    ):
        source = replace_once(source, old, new, path)

    # A rejected target must leave the hero's turn available to auto-play.
    start = "\t\tboolean cast(Integer target, boolean automatic) {"
    end = "\n\t\t}\n\t\t\n\t\t@Override\n\t\tpublic String prompt()"
    before, cast = source.split(start, 1)
    cast, after = cast.split(end, 1)
    if cast.count("return;") != 5:
        raise SystemExit(f"{path}: unexpected native wand cast exits")
    cast = replace_once(cast, "curUser.spendAndNext(Actor.TICK);\n\t\t\t\t\t\treturn;",
                        "curUser.spendAndNext(Actor.TICK);\n\t\t\t\t\t\treturn true;", path)
    cast = cast.replace("return;", "return false;")
    cast = replace_once(cast, "\t\t\t\t\tcurWand.cursedKnown = true;",
                        "\t\t\t\t\tcurWand.cursedKnown = true;\n\t\t\t\t\treturn true;", path)
    source = before + start + cast + "\n\t\t\treturn false;" + end + after
    path.write_text(source, encoding="utf-8")
    print(f"patched {path}: automatic wand targeting")


def patch_staff(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    anchor = "\tpublic MagesStaff() {"
    addition = (
        "\t/** Expose the imbued wand while preserving the staff's curse restriction. */\n"
        "\tpublic Wand blastAutoPlayWand() {\n"
        "\t\treturn cursed || hasCurseEnchant() ? null : wand;\n"
        "\t}\n\n"
    )
    source = replace_once(source, anchor, addition + anchor, path)
    execute = "\tpublic void execute(Hero hero, String action) {\n"
    source = replace_once(
        source, execute,
        execute + "\t\tif (action.equals(AC_ZAP) && wand != null && com.spd.blast.BlastSettings.testAutoPlay()) {\n"
        "\t\t\twand.blastSelectZap(hero, this);\n"
        "\t\t\treturn;\n"
        "\t\t}\n", path,
    )
    path.write_text(source, encoding="utf-8")
    print(f"patched {path}: imbued wand access for auto-play")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: patch_auto_play_wand.py <Wand.java> <MagesStaff.java>")
    patch(Path(sys.argv[1]))
    patch_staff(Path(sys.argv[2]))
