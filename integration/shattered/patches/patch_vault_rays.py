#!/usr/bin/env python3
"""Let vault forecasts build only the part of a ray up to its first collision."""
from pathlib import Path
import sys


def replace_once(source: str, anchor: str, replacement: str) -> str:
    if source.count(anchor) != 1:
        raise ValueError(f"Expected one ray patch anchor for {anchor}")
    return source.replace(anchor, replacement, 1)


def patch(root: Path) -> None:
    ballistica = root / "Ballistica.java"
    ray = ballistica.read_text(encoding="utf-8")
    ray = replace_once(ray, "\t\tsourcePos = from;\n",
                       "\t\tthis(from, to, params, false);\n"
                       "\t}\n\n"
                       "\tpublic Ballistica(int from, int to, int params, boolean stopAtCollision) {\n"
                       "\t\tsourcePos = from;\n")
    ray = replace_once(ray, "(params & IGNORE_SOFT_SOLID) > 0);",
                       "(params & IGNORE_SOFT_SOLID) > 0, stopAtCollision);")
    ray = replace_once(ray, "boolean ignoreSoftSolid ) {",
                       "boolean ignoreSoftSolid, boolean stopAtCollision ) {")
    ray = replace_once(ray, "\t\t\tcell += stepA;",
                       "\t\t\tif (stopAtCollision && collisionPos != null) break;\n\n"
                       "\t\t\tcell += stepA;")
    cone_path = root / "ConeAOE.java"
    cone = cone_path.read_text(encoding="utf-8")
    cone = replace_once(cone, "\t\tcoreRay = core;\n",
                        "\t\tthis(core, maxDist, degrees, ballisticaParams, false);\n"
                        "\t}\n\n"
                        "\tpublic ConeAOE(Ballistica core, float maxDist, float degrees,\n"
                        "\t\t\t\t   int ballisticaParams, boolean stopAtCollision) {\n"
                        "\t\tcoreRay = core;\n")
    cone = replace_once(cone, "new Ballistica(core.sourcePos, c, ballisticaParams)",
                        "new Ballistica(core.sourcePos, c, ballisticaParams, stopAtCollision)")
    ballistica.write_text(ray, encoding="utf-8")
    cone_path.write_text(cone, encoding="utf-8")


if __name__ == "__main__":
    patch(Path(sys.argv[1]))
