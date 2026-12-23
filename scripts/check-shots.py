#!/usr/bin/env python3
"""Fail the screenshot job when a shot is missing or shows nothing.

A green job that uploads a blank frame is worse than a red one: it hands a picture
labelled as a page to someone who will trust it. So every shot this job promises is
listed here, decoded, and checked for actual content.
"""
import sys
import os
import zlib
import struct

EXPECTED = [
    "shot-entry-en-light.png", "shot-entry-ar-light.png",
    "shot-profile-en-light.png", "shot-profile-ar-light.png",
    "shot-home-en-light.png", "shot-album-en-light.png",
    "shot-artist-en-light.png", "shot-genre-en-light.png",
    "shot-entry-en-dark.png", "shot-entry-ar-dark.png",
    "shot-profile-en-dark.png", "shot-profile-ar-dark.png",
    "shot-home-en-dark.png", "shot-album-en-dark.png",
    "shot-artist-en-dark.png", "shot-genre-en-dark.png",
    "shot-search-en-light.png", "shot-results-en-light.png", "shot-results-ar-light.png",
    "shot-library-list-en-light.png", "shot-library-grid-en-light.png", "shot-share-en-light.png",
    "shot-search-en-dark.png", "shot-results-en-dark.png", "shot-results-ar-dark.png",
    "shot-library-list-en-dark.png", "shot-library-grid-en-dark.png", "shot-share-en-dark.png",
    "shot-notification-shade-playing.png", "shot-notification-shade-paused.png",
]

# A page carries hundreds of colours; a blank frame or a crash dialog over a flat field
# carries a handful. These thresholds are deliberately loose: they catch nothing, not near misses.
MIN_DISTINCT = 24
MAX_SHARE_OF_ONE_COLOUR = 0.985


def read_png(path):
    with open(path, "rb") as f:
        data = f.read()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("not a PNG")
    pos, width, height, depth, ctype, idat = 8, 0, 0, 0, 0, b""
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        kind = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        if kind == b"IHDR":
            width, height, depth, ctype = struct.unpack(">IIBB", body[:10])
        elif kind == b"IDAT":
            idat += body
        elif kind == b"IEND":
            break
        pos += 12 + length
    if depth != 8 or ctype not in (2, 6):
        raise ValueError("unsupported PNG (depth %s, colour type %s)" % (depth, ctype))
    channels = 3 if ctype == 2 else 4
    raw = zlib.decompress(idat)
    stride = width * channels
    out = bytearray(height * stride)
    prev = bytearray(stride)
    p = 0
    for y in range(height):
        f = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if f == 1:
            for i in range(channels, stride):
                line[i] = (line[i] + line[i - channels]) & 0xFF
        elif f == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif f == 3:
            for i in range(stride):
                left = line[i - channels] if i >= channels else 0
                line[i] = (line[i] + ((left + prev[i]) >> 1)) & 0xFF
        elif f == 4:
            for i in range(stride):
                a = line[i - channels] if i >= channels else 0
                b = prev[i]
                c = prev[i - channels] if i >= channels else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        elif f != 0:
            raise ValueError("bad filter %d" % f)
        out[y * stride:(y + 1) * stride] = line
        prev = line
    return width, height, channels, bytes(out)


def describe(path):
    width, height, channels, pixels = read_png(path)
    counts = {}
    step = max(1, (width * height) // 40000)
    sampled = 0
    for i in range(0, width * height, step):
        o = i * channels
        key = pixels[o:o + 3]
        counts[key] = counts.get(key, 0) + 1
        sampled += 1
    top = max(counts.values()) / sampled
    return width, height, len(counts), top


def main(out_dir):
    failures = []
    for name in EXPECTED:
        path = os.path.join(out_dir, name)
        if not os.path.exists(path):
            failures.append("%s: missing" % name)
            continue
        if os.path.getsize(path) < 8000:
            failures.append("%s: %d bytes, too small to be a screen" % (name, os.path.getsize(path)))
            continue
        try:
            width, height, distinct, top = describe(path)
        except Exception as exc:  # noqa: BLE001 - any decode problem is a failure to report
            failures.append("%s: %s" % (name, exc))
            continue
        line = "%s: %dx%d, %d distinct colours, top colour %.1f%%" % (
            name, width, height, distinct, top * 100)
        if distinct < MIN_DISTINCT:
            failures.append(line + " - flat, the page did not render")
        elif top > MAX_SHARE_OF_ONE_COLOUR:
            failures.append(line + " - nearly one colour, the page did not render")
        else:
            print("ok   " + line)
    if failures:
        for f in failures:
            print("FAIL " + f)
        print("%d of %d shots failed" % (len(failures), len(EXPECTED)))
        return 1
    print("all %d shots carry a rendered page" % len(EXPECTED))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "out"))
