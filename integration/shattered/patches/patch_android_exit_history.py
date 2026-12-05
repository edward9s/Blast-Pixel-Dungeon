#!/usr/bin/env python3
"""Write Android's recent process exit records to the game's Logcat UID."""
from pathlib import Path
import sys


def patch(path: Path) -> None:
    source = path.read_text(encoding="utf-8")
    replacements = (
        (
            "import android.annotation.SuppressLint;\n",
            "import android.annotation.SuppressLint;\n"
            "import android.annotation.TargetApi;\n"
            "import android.app.ActivityManager;\n"
            "import android.app.ApplicationExitInfo;\n",
        ),
        (
            "import android.os.Bundle;\n",
            "import android.os.Bundle;\n"
            "import android.util.Log;\n",
        ),
        (
            "\t\tif (instance == null) {\n\n\t\t\tinstance = this;\n",
            "\t\tif (instance == null) {\n\n\t\t\tinstance = this;\n"
            "\t\t\tif (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {\n"
            "\t\t\t\tnew Thread(this::logExitHistory, \"Blast exit history\").start();\n"
            "\t\t\t}\n",
        ),
        (
            "\t@Override\n\tpublic AndroidAudio createAudio(",
            "\t@TargetApi(Build.VERSION_CODES.R)\n"
            "\tprivate void logExitHistory() {\n"
            "\t\tString tag = \"BlastExit\";\n"
            "\t\ttry {\n"
            "\t\t\tActivityManager manager = getSystemService(ActivityManager.class);\n"
            "\t\t\tif (manager == null) {\n"
            "\t\t\t\tLog.w(tag, \"ActivityManager unavailable\");\n"
            "\t\t\t\treturn;\n"
            "\t\t\t}\n"
            "\t\t\tLog.i(tag, \"Recent process exits for \" + getPackageName());\n"
            "\t\t\tfor (ApplicationExitInfo exit : manager.getHistoricalProcessExitReasons(\n"
            "\t\t\t\t\tgetPackageName(), 0, 5)) {\n"
            "\t\t\t\tLog.i(tag, exit.toString());\n"
            "\t\t\t}\n"
            "\t\t} catch (RuntimeException e) {\n"
            "\t\t\tLog.w(tag, \"Could not read process exit history\", e);\n"
            "\t\t}\n"
            "\t}\n\n"
            "\t@Override\n\tpublic AndroidAudio createAudio(",
        ),
    )
    for anchor, replacement in replacements:
        if source.count(anchor) != 1:
            raise SystemExit(f"{path}: expected one Android launcher anchor {anchor!r}")
        source = source.replace(anchor, replacement, 1)
    path.write_text(source, encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: patch_android_exit_history.py <AndroidLauncher.java>")
    patch(Path(sys.argv[1]))
