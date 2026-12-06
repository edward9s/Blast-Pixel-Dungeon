#!/usr/bin/env python3
"""Give the auto-clear buff the same status protection as native Cleansing."""
from pathlib import Path
import sys


if __name__ == "__main__":
    path = Path(sys.argv[1])
    source = path.read_text(encoding="utf-8")
    anchor = "if (buff(PotionOfCleansing.Cleanse.class) != null) { //cleansing buff"
    replacement = (
        "if (buff(PotionOfCleansing.Cleanse.class) != null\n"
        "\t\t\t\t|| (buff(com.spd.blast.BlastTestBuffs.Cleansing.class) != null\n"
        "\t\t\t\t\t\t&& com.spd.blast.BlastTestBuffs.autoClearPurification())) { //cleansing buff"
    )
    if source.count(anchor) != 1:
        raise SystemExit(f"{path}: expected one Cleansing buff check")
    path.write_text(source.replace(anchor, replacement, 1), encoding="utf-8")
