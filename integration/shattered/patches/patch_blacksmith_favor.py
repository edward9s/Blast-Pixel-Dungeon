#!/usr/bin/env python3
"""Unlimited favor for blacksmith services, without altering saved favor."""
from pathlib import Path
import sys

SETTING = "com.spd.blast.BlastSettings.infiniteBlacksmithFavor()"


def replace_once(source: str, old: str, new: str) -> str:
    if source.count(old) != 1:
        raise ValueError(f"expected exactly one blacksmith anchor: {old.strip()}")
    return source.replace(old, new, 1)


def patch_quest(source: str) -> str:
    anchor = "\t\tpublic static boolean rewardsAvailable(){"
    source = replace_once(source, anchor, """\t\tpublic static boolean canSpendFavor(int cost) {
            return """ + SETTING + """ || favor >= cost;
        }

        public static void spendFavor(int cost) {
            if (!""" + SETTING + """) favor -= cost;
        }

""" + anchor)
    return replace_once(source, "\t\t\treturn favor > 0",
                        "\t\t\treturn (completed && " + SETTING + ") || favor > 0")


def patch_window(source: str) -> str:
    quest = "Blacksmith.Quest."
    source = replace_once(
        source, 'Messages.get(this, "prompt", Blacksmith.Quest.favor)',
        SETTING + ' ? com.spd.blast.BlastMessages.get("blacksmith.infinite_favor")'
        + ' : Messages.get(this, "prompt", Blacksmith.Quest.favor)')
    for cost in ("pickaxeCost", "reforgecost", "hardenCost", "upgradeCost", "2000"):
        source = replace_once(source, quest + "favor >= " + cost,
                              quest + "canSpendFavor(" + cost + ")")
    for cost in ("pickaxeCost", "2000", "500 + 1000*Blacksmith.Quest.reforges",
                 "500 + 1000*Blacksmith.Quest.hardens", "upgradeCost"):
        source = replace_once(source, quest + "favor -= " + cost + ";",
                              quest + "spendFavor(" + cost + ");")
    # Cash-out intentionally continues to use actual earned favor.
    return source


def patch(root: Path) -> None:
    quest = root / "actors/mobs/npcs/Blacksmith.java"
    window = root / "windows/WndBlacksmith.java"
    updates = {
        quest: patch_quest(quest.read_text(encoding="utf-8")),
        window: patch_window(window.read_text(encoding="utf-8")),
    }
    for path, source in updates.items():
        path.write_text(source, encoding="utf-8")
        print(f"patched {path}: unlimited blacksmith favor")


if __name__ == "__main__":
    patch(Path(sys.argv[1]))
