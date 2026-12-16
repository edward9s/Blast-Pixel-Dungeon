#!/usr/bin/env python3
"""Reuse native divination without opening a blocking results window in auto-play."""
from pathlib import Path
import sys


def replace_once(source: str, old: str, new: str) -> str:
    if source.count(old) != 1:
        raise SystemExit(f"ScrollOfDivination.java: expected one anchor: {old!r}")
    return source.replace(old, new, 1)


def patch(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    source = replace_once(
        source,
        "\t@Override\n\tpublic void doRead() {",
        """\tprivate boolean blastAutomaticRead;

\tpublic boolean blastRead(com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero hero) {
\t\tint before = quantity();
\t\tblastAutomaticRead = true;
\t\ttry {
\t\t\texecute(hero, AC_READ);
\t\t\treturn quantity() < before || !hero.belongings.contains(this);
\t\t} finally {
\t\t\tblastAutomaticRead = false;
\t\t}
\t}

\t@Override
\tpublic void doRead() {""",
    )
    source = replace_once(
        source,
        "\t\t} else {\n\t\t\tGameScene.show(new WndDivination(IDed));",
        "\t\t} else if (!blastAutomaticRead) {\n\t\t\tGameScene.show(new WndDivination(IDed));",
    )
    path.write_text(source, encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_auto_divination.py <ScrollOfDivination.java>")
    patch(Path(sys.argv[1]))
