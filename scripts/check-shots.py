#!/usr/bin/env python3
"""Fail the screenshot job when a shot is missing or shows nothing.

A green job that uploads a blank frame is worse than a red one: it hands a picture
labelled as a page to someone who will trust it. So every shot this job promises is
listed here, decoded, and checked for actual content.
"""
import sys
import hashlib
import os
import zlib
import struct

EXPECTED = [
    "shot-entry-en-light.png", "shot-entry-ar-light.png",
    "shot-profile-en-light.png", "shot-profile-ar-light.png",
    "shot-profile-actions-en-light.png", "shot-profile-actions-ar-light.png",
    "shot-profile-brightcover-en-light.png",
    "shot-profile-grid-en-light.png",
    # Not the dark one: the populated grid needs a catalog read to seed it, and the runner's IP is
    # bot-gated out of that catalog about as often as not. When it fails, the frame comes out
    # identical to the plain profile and the duplicate check below catches it - which is the right
    # behaviour, but it is not a defect in the app, so the shot is taken on a device instead. The
    # light one stays because it seeds on the first pass and has been reliable.
    "shot-home-en-light.png", "shot-album-en-light.png",
    "shot-artist-en-light.png", "shot-genre-en-light.png",
    "shot-entry-en-dark.png", "shot-entry-ar-dark.png",
    "shot-profile-en-dark.png", "shot-profile-ar-dark.png",
    "shot-home-en-dark.png", "shot-album-en-dark.png",
    "shot-artist-en-dark.png", "shot-genre-en-dark.png",
    "shot-search-en-light.png", "shot-results-en-light.png", "shot-results-ar-light.png",
    "shot-library-list-en-light.png", "shot-share-en-light.png",
    "shot-search-en-dark.png", "shot-results-en-dark.png", "shot-results-ar-dark.png",
    "shot-library-list-en-dark.png", "shot-share-en-dark.png",
    # No library-grid shots: the Library screen takes a `grid` parameter and never draws with it,
    # and there is no grid toggle anywhere in the UI, so those two shots were photographing the
    # list twice and the duplicate check was right to fail them. Recorded in PARITY; a Library grid
    # would be a feature, not a fix.
    # Added when these screens got a device shot for the first time. The player and the left menu
    # had never been photographed at all, and the album was only ever shot at the top of the page.
    "shot-menu-en-light.png", "shot-menu-en-dark.png",
    "shot-player-en-light.png", "shot-player-en-dark.png",
    "shot-album-scrolled-en-light.png", "shot-album-scrolled-en-dark.png",
    "shot-profile-brightcover-ar-light.png", "shot-profile-brightcover-en-dark.png",
    # The two sheets that had never been photographed: the edit-profile sheet he found untouched
    # by the sweep, and the language sheet.
    "shot-edit-en-light.png", "shot-edit-en-dark.png", "shot-edit-art-en-light.png",
    "shot-edit-art-en-dark.png", "shot-edit-art-pale-en-light.png", "shot-edit-art-pale-en-dark.png",
    "shot-edit-badge-en-light.png",
    # The order of badge, emoji and name, which the preview account cannot show without a fixture.
    "shot-profile-badge-en-light.png", "shot-profile-badge-ar-light.png",
    "shot-language-en-light.png", "shot-language-en-dark.png",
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
    return width, height, channels, len(counts), top, pixels


def main(out_dir):
    failures = []
    # A screen that never opened is photographed as whatever was on screen before it, so two
    # shots that are byte-identical mean one of them is not the screen it claims to be. That is
    # what the launcher video was earlier tonight: a file that existed and proved nothing.
    digests = {}
    for name in EXPECTED:
        path = os.path.join(out_dir, name)
        if not os.path.exists(path):
            failures.append("%s: missing" % name)
            continue
        try:
            with open(path, "rb") as f:
                digest = hashlib.sha256(f.read()).hexdigest()
        except Exception as exc:  # noqa: BLE001
            failures.append("%s: unreadable (%s)" % (name, exc))
            continue
        if digest in digests:
            failures.append(
                "%s: byte-identical to %s - one of them is not the screen it claims to be"
                % (name, digests[digest]))
            continue
        digests[digest] = name
        if os.path.getsize(path) < 8000:
            failures.append("%s: %d bytes, too small to be a screen" % (name, os.path.getsize(path)))
            continue
        try:
            width, height, channels, distinct, top, pixels = describe(path)
        except Exception as exc:  # noqa: BLE001 - any decode problem is a failure to report
            failures.append("%s: %s" % (name, exc))
            continue
        line = "%s: %dx%d, %d distinct colours, top colour %.1f%%" % (
            name, width, height, distinct, top * 100)
        if distinct < MIN_DISTINCT:
            failures.append(line + " - flat, the page did not render")
            continue
        if top > MAX_SHARE_OF_ONE_COLOUR:
            failures.append(line + " - nearly one colour, the page did not render")
            continue
        if name in PAGE_SHOTS:
            magenta = magenta_pixels(width, height, channels, pixels)
            if magenta > MAGENTA_MAX_PIXELS:
                failures.append(line + " - %d magenta pixels: the page is not opaque" % magenta)
                continue
        ratio = banding_ratio(width, height, channels, pixels)
        if ratio < BANDING_RATIO:
            failures.append(
                line + " - row luminance repeats every %d rows (ratio %.2f): that is veil banding"
                % (BAND_LAG, ratio))
            continue
        print("ok   " + line + ", banding ratio %.2f" % ratio)
    if failures:
        for f in failures:
            print("FAIL " + f)
        print("%d of %d shots failed" % (len(failures), len(EXPECTED)))
        return 1
    print("all %d shots carry a rendered page" % len(EXPECTED))
    return 0


# Pages are shot over the leak sentinel: the tab screens are a flat magenta field, so any
# magenta in a page shot means the page let the screen underneath through.
PAGE_SHOTS = [
    "shot-album-scrolled-en-light.png", "shot-album-scrolled-en-dark.png",
    "shot-profile-grid-en-light.png", "shot-profile-grid-en-dark.png",
    "shot-album-en-light.png", "shot-album-en-dark.png",
    "shot-artist-en-light.png", "shot-artist-en-dark.png",
    "shot-genre-en-light.png", "shot-genre-en-dark.png",
    "shot-profile-en-light.png", "shot-profile-en-dark.png",
    "shot-profile-ar-light.png", "shot-profile-ar-dark.png",
]
MAGENTA = (255, 0, 255)
MAGENTA_TOLERANCE = 40
BAND_LAG = 7
# The sentinel is a flat magenta field, so a page that is not opaque leaks thousands of its
# pixels. Zero was the wrong threshold: cover art contains near-magenta of its own, and the
# profile grid's poster measured 81 such pixels inside its own gradient. A leak is a field, not a
# handful, so the threshold is a quarter of one percent of the shot.
MAGENTA_MAX_PIXELS = 512

# The veil was once drawn as 96 overlapping bands of band + 1f height, which striped every
# screen with a seam about every 6.67 rows. A seam repeats, so the rows repeat with it: the mean
# luminance of row y is close to that of row y+7 and far from row y+1. Clean content does not do
# that, so the ratio below is high on a clean page and low on a banded one. Measured on the last
# banded build: 1.74-1.93 on the dark shots, 3.4-4.4 on the same build's unbanded screens.
BANDING_RATIO = 2.5

def magenta_pixels(width, height, channels, pixels):
    count = 0
    step = max(1, (width * height) // 200000)
    for i in range(0, width * height, step):
        o = i * channels
        if (abs(pixels[o] - MAGENTA[0]) <= MAGENTA_TOLERANCE and
                abs(pixels[o + 1] - MAGENTA[1]) <= MAGENTA_TOLERANCE and
                abs(pixels[o + 2] - MAGENTA[2]) <= MAGENTA_TOLERANCE):
            count += 1
    return count


def row_means(width, height, channels, pixels):
    columns = list(range(0, width, 6))
    means = []
    for y in range(height):
        total = 0.0
        for x in columns:
            o = (y * width + x) * channels
            total += 0.2126 * pixels[o] + 0.7152 * pixels[o + 1] + 0.0722 * pixels[o + 2]
        means.append(total / len(columns))
    return means


def banding_ratio(width, height, channels, pixels):
    """How strongly row luminance repeats every BAND_LAG rows, against row-to-row change.

    What this guards, exactly: the veil as it was drawn before b1b79f4, 96 bands of band+1
    pixels, which is a 7-row repeat on a 640-tall shot. It is a one-period check. A search over
    every period from 4 to 40 rows was tried and does not work on these shots: the row means are
    dominated by the artwork, so a general detector scores content, not banding, and either fires
    on clean screens or never fires. So the guard stays at one lag and says so here instead of
    pretending to be general. A veil banded at another period needs BAND_LAG changed with it.
    """
    means = row_means(width, height, channels, pixels)

    def mean_difference(lag):
        total = sum(abs(means[i] - means[i + lag]) for i in range(len(means) - lag))
        return total / max(1, len(means) - lag)

    return mean_difference(BAND_LAG) / max(mean_difference(1), 1e-6)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "out"))
