#!/usr/bin/env python3
"""Pause automatic progression during the native ascension confirmation."""
from pathlib import Path
import sys


def replace_once(source: str, old: str, new: str) -> str:
    if source.count(old) != 1:
        raise ValueError(f"expected exactly one ascension anchor: {old.strip()}")
    return source.replace(old, new, 1)


def patch(source: str) -> str:
    anchor = "\t\t\t\t&& hero.buff(AscensionChallenge.class) == null) {"
    source = replace_once(source, anchor, anchor + """

            boolean autoClear = com.spd.blast.BlastSettings.testAutoPlay()
                    && com.spd.blast.BlastSettings.autoClear()
                    && !com.spd.blast.BlastAutoPlay.isPaused()
                    && !com.spd.blast.BlastAutoPlay.manualActionActive(hero);
            if (autoClear) com.spd.blast.BlastAutoPlay.restorePause(hero, true);""")
    anchor = "\t\t\t\t\t\t\t\tHallsBossLevel.super.activateTransition(hero, transition);"
    return replace_once(source, anchor,
                        "\t\t\t\t\t\t\t\tif (autoClear) com.spd.blast.BlastAutoPlay.restorePause(hero, false);\n"
                        + anchor)


if __name__ == "__main__":
    path = Path(sys.argv[1])
    path.write_text(patch(path.read_text(encoding="utf-8")), encoding="utf-8")
