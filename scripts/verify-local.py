#!/usr/bin/env python3
"""Serialize one offline build across this Git repository's worktrees, then test both local Paper fixtures."""
import argparse
import fcntl
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
COUNTER = Path("gradle/build-number.txt")
ATTEMPTS = Path(".gradle/bookexport/attempts")


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def worktrees():
    data = subprocess.check_output(["git", "worktree", "list", "--porcelain", "-z"], cwd=ROOT)
    paths = [Path(os.fsdecode(field[9:])).resolve() for field in data.split(b"\0") if field.startswith(b"worktree ")]
    require(ROOT in paths, "Run this from a registered BookExport worktree.")
    return paths


def number(path):
    value = path.read_text().strip()
    require(re.fullmatch(r"[0-9]{3,}", value), f"Invalid build number in {path}")
    return int(value)


def highest(tree):
    require(tree.is_dir(), f"Reconcile unavailable worktree {tree} before compiling.")
    numbers = [number(tree / COUNTER)]
    receipt = tree / "build/bookexport/compiled-number.txt"
    if receipt.exists():
        numbers.append(number(receipt))
    for directory, pattern in [(ATTEMPTS, r"([0-9]{3,})"), ("docs/verification", r"build-([0-9]{3,})\.md"),
                               ("build/libs", r"1MB-BookExport-v[\d.]+-([0-9]{3,})-j\d+-.+\.jar")]:
        for path in (tree / directory).glob("*"):
            match = re.fullmatch(pattern, path.name)
            if match:
                numbers.append(int(match[1]))
    return max(numbers)


def check_suites():
    suites = [ET.parse(xml).getroot() for xml in (ROOT / "build/test-results/test").glob("TEST-*.xml")]
    require(suites and sum(int(s.attrib["tests"]) for s in suites) > 0, "No test results.")
    for suite in suites:
        require(all(int(suite.attrib[key]) == 0 for key in ("errors", "failures", "skipped")),
                f"Suite {suite.attrib['name']} has incomplete results. Check the case-sensitive test volume.")


def build(trees, expected):
    highest_seen = max(highest(tree) for tree in trees)
    selected = f"{highest_seen + 1:03d}"
    if expected is None:
        print(f"Next local number {selected}. Reconcile external evidence before using --number.")
        return
    require(expected == selected, f"Expected the next unused number {selected}. No build started.")
    scratch = ROOT / ".scratch"
    scratch.mkdir(exist_ok=True)
    require(scratch.resolve() == scratch, "Use a local .scratch directory without symbolic links.")
    save = Path(tempfile.mkdtemp(prefix=f"before-{selected}-", dir=scratch))
    for name in ("libs", "bookexport", "reports", "test-results"):
        source = ROOT / "build" / name
        if source.exists():
            shutil.copytree(source, save / name, symlinks=True)
    print(f"Previous build evidence saved in {save}", flush=True)

    # Gradle reserves the current checkout's receipt itself. Mirror the reservation so
    # maintenance worktrees cannot reuse a failed or successful attempt here.
    counter = ROOT / COUNTER
    if number(counter) < highest_seen:
        counter.write_text(f"{highest_seen:03d}\n")
    try:
        for tree in trees:
            if tree != ROOT:
                (tree / ATTEMPTS).mkdir(parents=True, exist_ok=True)
                (tree / ATTEMPTS / selected).touch(exist_ok=False)
        subprocess.run(["./gradlew", "clean", "build", "--warning-mode", "all", "--offline"], cwd=ROOT, check=True)
    finally:
        if number(counter) < int(selected):
            counter.write_text(selected + "\n")
            print(f"Retired attempt {selected} before Gradle reservation. No new artifact is assumed.", flush=True)
    require(number(counter) == int(selected), "Unexpected candidate number. Reconcile all worktrees.")
    check_suites()
    subprocess.run(["./gradlew", "verifyPaperFixtures", "--offline", "--warning-mode", "all"], cwd=ROOT, check=True)
    subprocess.run([sys.executable, "scripts/paper-smoke.py", "--candidate"], cwd=ROOT, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--number", help="Next reconciled build number, including padding. Omit for a dry run.")
    args = parser.parse_args()
    os.umask(0o077)
    trees = worktrees()
    if args.number is None:
        build(trees, None)
        return
    lock = trees[0] / ATTEMPTS.parent / "sequence.lock"
    lock.parent.mkdir(parents=True, exist_ok=True)
    with lock.open("a") as handle:
        fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
        subprocess.run(["git", "worktree", "list"], cwd=ROOT, check=True)
        require(trees == worktrees(), "Worktree list changed. Reconcile before compiling.")
        build(trees, args.number)


if __name__ == "__main__":
    main()
