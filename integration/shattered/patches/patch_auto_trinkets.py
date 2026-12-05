#!/usr/bin/env python3
"""Share the native catalyst offers between manual and automatic alchemy."""
from pathlib import Path
import sys


def patch(source: str) -> str:
    roll = (
        "\t\t\t//roll new trinkets if trinkets were not already rolled\n"
        "\t\t\twhile (cata.rolledTrinkets.size() < NUM_TRINKETS){\n"
        "\t\t\t\tcata.rolledTrinkets.add((Trinket) Generator.random(Generator.Category.TRINKET));\n"
        "\t\t\t}\n"
    )
    anchor = "\tprivate static final String ROLLED_TRINKETS"
    if source.count(roll) != 1 or source.count(anchor) != 1:
        raise ValueError("Expected native trinket offer roll and persistence")
    source = source.replace(roll, "\t\t\tcata.rollTrinkets();\n", 1)
    methods = (
        "\tpublic ArrayList<Trinket> blastOffers() {\n"
        "\t\trollTrinkets();\n"
        "\t\treturn new ArrayList<>(rolledTrinkets);\n"
        "\t}\n\n"
        "\tprivate void rollTrinkets() {\n"
        "\t\twhile (rolledTrinkets.size() < WndTrinket.NUM_TRINKETS) {\n"
        "\t\t\trolledTrinkets.add((Trinket) Generator.random(Generator.Category.TRINKET));\n"
        "\t\t}\n"
        "\t}\n\n"
    )
    return source.replace(anchor, methods + anchor, 1)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_auto_trinkets.py <TrinketCatalyst.java>")
    path = Path(sys.argv[1])
    path.write_text(patch(path.read_text(encoding="utf-8")), encoding="utf-8")
