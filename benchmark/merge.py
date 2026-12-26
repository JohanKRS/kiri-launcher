"""Merge the entries ART observed for Kiri, with one union of flags per method."""
import argparse
from pathlib import Path
import re
import sys

OWNER = "Lio/github/johankrs/kiri/"
FLAGS = "HSP"
ENTRY = re.compile(r"([HSP]*)(Lio/github/johankrs/kiri/[^;\s]+;)(->[^\s(]+\(.*\)\S+)?")


def parse(lines):
    rules = {}
    for line in lines:
        text = line.strip()
        if not text or text.startswith("#"):
            continue
        owner = text.partition("->")[0].lstrip(FLAGS)
        if not owner.startswith(OWNER) or owner.startswith(OWNER + "benchmark/"):
            continue
        match = ENTRY.fullmatch(text)
        if not match or any(symbol in text for symbol in ("*", "?", " ", "\t")):
            raise ValueError(f"Invalid Kiri rule {text!r}")
        flags, name, method = match.groups()
        if bool(flags) != bool(method):
            raise ValueError(f"Expected flags only on methods {text!r}")
        rules.setdefault(name + (method or ""), set()).update(flags)
    if not rules:
        raise ValueError("No first-party Kiri rules in this profile")
    return rules


def merge(sources):
    result = {}
    for lines in sources:
        for key, flags in parse(lines).items():
            result.setdefault(key, set()).update(flags)
    return "".join(
        "".join(flag for flag in FLAGS if flag in result[key]) + key + "\n"
        for key in sorted(result)
    )


def check_journeys(rules):
    # Both paths have to come from the devices. A sorted phone-only profile is incomplete.
    for marker in ("MainActivity;->onCreate(", "ui/DrawerWindowKt;->DrawerWindow(", "ui/tv/TvHomeKt;->TvAllApps("):
        if not any(key.startswith(OWNER + marker) for key in rules):
            raise ValueError(f"Missing launcher path in ART profile: {marker}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("profiles", nargs="+", type=Path)
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--output", type=Path, help="Write the merged baseline profile")
    group.add_argument("--check", action="store_true", help="Check the committed profile in place")
    args = parser.parse_args()
    sources = [file.read_text(encoding="utf-8") for file in args.profiles]
    try:
        profile = merge(source.splitlines() for source in sources)
        check_journeys(parse(profile.splitlines()))
    except ValueError as error:
        parser.error(str(error))
    if args.check:
        if sources != [profile]:
            parser.error("Profile contains unexpected, repeated or out-of-order entries")
    else:
        args.output.write_text(profile, encoding="utf-8")
    methods = profile.count("->")
    print(f"{profile.count(chr(10)) - methods} Kiri classes, {methods} Kiri methods", file=sys.stderr)


if __name__ == "__main__":
    main()
