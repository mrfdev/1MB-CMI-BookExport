#!/usr/bin/env python3
"""Print synthetic console commands for a disposable Paper 26.4.1 test server. No I/O to a server."""
import argparse
import json
import re

BOOKS = {
    "one": ("One page", ["First page"]),
    "three": ("Three pages", ["Page one", "Page two", "Page three"]),
    "unicode": ("Unicode", ["雪 • naïve • 🐝 • e\u0301 • مرحبا"]),
    "formatted": ("Formatted", [{"text": "Blue", "color": "#12abef", "bold": True,
                                "extra": [{"text": " and italic", "bold": False, "italic": True}]}]),
    "placeholder": ("Placeholder", ["Hello %cmi_user_display_name%", "Page two"]),
    "malformed": (None, ["&z &x&1&2 {#xyz} &#12zz34"]),
    "empty": (None, ["First\n\n", "", "Third"]),
    "near-limit": (None, ["x" * 1024] + ["Page " + str(i) for i in range(2, 101)]),
    "literal": ("Literal tags", ["<NextPage>\n<Hidden>", "Second"]),
    "actions": ("Interactive", [{"text": "Hover and copy", "click_event": {
        "action": "copy_to_clipboard", "value": "Synthetic example"},
        "hover_event": {"action": "show_text", "value": "Test hover"}}]),
}


def stack(name):
    title, pages = BOOKS[name]
    if title is None:
        kind, data = "writable_book", {"pages": pages}
    else:
        kind = "written_book"
        data = {"title": title, "author": "BookQa", "pages": pages}
    payload = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
    return f"minecraft:{kind}[{kind}_content={payload}]"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("player", type=str, help="Name of the local test player")
    parser.add_argument("fixture", nargs="?", choices=[*BOOKS, "all"], default="all")
    args = parser.parse_args()
    if not re.fullmatch(r"[.]?[A-Za-z0-9_]{1,16}", args.player):
        parser.error("Use a single tester name, without selectors, spaces or commands.")
    for name in (BOOKS if args.fixture == "all" else [args.fixture]):
        print(f"minecraft:give {args.player} {stack(name)}")


if __name__ == "__main__":
    main()
