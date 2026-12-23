#!/usr/bin/env python3
"""Pick a tap target from a uiautomator dump.

argv: <dump.xml> <guest|track> <display height>

Prints "x y" on stdout, and what it picked on stderr so the CI log names it.

Compose puts clickable on the card and the title on a child inside it, so a tap has to go to the
card: the selector walks up from the labelled node to the first clickable ancestor. A previous
version demanded a node that was both clickable and labelled, matched nothing on a fully loaded
home screen, and failed the job with the app sitting right there.
"""
import re
import sys
import xml.etree.ElementTree as ET

path, mode, height = sys.argv[1], sys.argv[2], float(sys.argv[3])
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(0)

parent = {c: p for p in root.iter() for c in p}
nav = {"home", "search", "library", "saved", "profile", "settings", "menu", "back"}


def bounds(node):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds") or "")
    return tuple(map(int, m.groups())) if m else None


def centre(node):
    b = bounds(node)
    return ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2) if b else None


def label(node):
    return ((node.get("text") or "") + " " + (node.get("content-desc") or "")).strip()


def clickable_ancestor(node):
    hops = 0
    while node is not None and hops < 8:
        if node.get("clickable") == "true":
            return node
        node = parent.get(node)
        hops += 1
    return None


if mode == "guest":
    for n in root.iter("node"):
        if "guest" in label(n).lower():
            c = centre(n)
            if c:
                print(*c)
                print("PICKED guest: " + label(n), file=sys.stderr)
                sys.exit(0)
    sys.exit(0)

fallback = None
for n in root.iter("node"):
    text = label(n)
    if not text or text.lower().strip() in nav:
        continue
    c = centre(n)
    if not c or not (0.20 * height < c[1] < 0.80 * height):
        continue
    card = clickable_ancestor(n)
    if card is not None:
        cc = centre(card)
        if cc:
            print(*cc)
            print("PICKED track: " + text, file=sys.stderr)
            sys.exit(0)
    if fallback is None:
        fallback = (c, text)
if fallback:
    print(*fallback[0])
    print("PICKED track (no clickable card, the title itself): " + fallback[1], file=sys.stderr)
