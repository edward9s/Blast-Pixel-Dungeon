#!/usr/bin/env python3
"""Persist whether a journal key has no remaining corresponding lock."""
from pathlib import Path
import sys


def replace_once(source: str, before: str, after: str) -> str:
    if source.count(before) != 1:
        raise SystemExit(f"Notes: expected one seam: {before!r}")
    return source.replace(before, after, 1)


def patch(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    source = replace_once(source, "\t\tprotected Key key;",
        "\t\tprotected Key key;\n"
        "\t\tpublic boolean blastNoLock;")
    source = replace_once(source, "\t\t\tkey = (Key) bundle.get(KEY);",
        "\t\t\tkey = (Key) bundle.get(KEY);\n"
        "\t\t\tblastNoLock = bundle.getBoolean(\"blast_no_lock\");")
    source = replace_once(source, "\t\t\tbundle.put( KEY, key );",
        "\t\t\tbundle.put( KEY, key );\n"
        "\t\t\tbundle.put(\"blast_no_lock\", blastNoLock);")
    source = replace_once(source, "\t\t\tk.quantity(k.quantity() + key.quantity());",
        "\t\t\tk.quantity(k.quantity() + key.quantity());\n"
        "\t\t\tk.blastNoLock = false;")
    path.write_text(source, encoding="utf-8")
    print(f"patched {path}: journal key lock obligation")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_notes.py <Notes.java>")
    patch(Path(sys.argv[1]))
