#!/usr/bin/env python3
"""Use scoped ray reuse for native collision-only targeting during auto combat."""
from pathlib import Path
import sys


def replace_once(source: str, old: str, new: str) -> str:
    if source.count(old) != 1:
        raise SystemExit(f"Expected one auto-aim anchor: {old}")
    return source.replace(old, new, 1)


def patch(item_path: Path, wand_path: Path) -> None:
    item = item_path.read_text(encoding="utf-8")
    wand = wand_path.read_text(encoding="utf-8")
    item = replace_once(item,
        "return new Ballistica( user.pos, dst, Ballistica.PROJECTILE ).collisionPos;",
        "return com.spd.blast.BlastAutoAim.collision(user.pos, dst, Ballistica.PROJECTILE);")
    for flag in ("Ballistica.MAGIC_BOLT", "collisionProperties"):
        wand = replace_once(wand,
            f"return new Ballistica(user.pos, dst, {flag}).collisionPos;",
            f"return com.spd.blast.BlastAutoAim.collision(user.pos, dst, {flag});")
    item_path.write_text(item, encoding="utf-8")
    wand_path.write_text(wand, encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: patch_auto_aim.py <Item.java> <Wand.java>")
    patch(Path(sys.argv[1]), Path(sys.argv[2]))
