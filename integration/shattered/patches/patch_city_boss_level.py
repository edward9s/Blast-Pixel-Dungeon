#!/usr/bin/env python3
"""Expose the city boss floor's existing Imp shop to automatic trading."""
from pathlib import Path
import sys


def patch(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    field = "\tprivate ImpShopRoom impShop;"
    accessor = "\tpublic ImpShopRoom blastImpShopRoom() {"
    if source.count(field) != 1 or accessor in source:
        raise SystemExit(f"{path}: expected one unpatched Imp shop field")
    source = source.replace(
        field, field + "\n\n" + accessor + "\n\t\treturn impShop;\n\t}", 1
    )
    path.write_text(source, encoding="utf-8")
    print(f"patched {path}: Imp shop accessor")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_city_boss_level.py <CityBossLevel.java>")
    patch(Path(sys.argv[1]))
