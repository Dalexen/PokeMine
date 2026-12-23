#!/usr/bin/env python3
"""Draws the PokeMine icon: a poke hole in a stone wall with a diamond at its end. Usage: icon.py OUT.png [SIZE]"""
import random
import struct
import sys
import zlib

STONE = [(104, 107, 114), (116, 119, 126), (127, 130, 137), (138, 141, 148)]
rng = random.Random(11)
N = 16
px = [[STONE[rng.choice([1, 1, 2, 2, 2, 3])] for _ in range(N)] for _ in range(N)]
# Short dark cracks, so that it reads as rock.
for x, y, w in [(1, 2, 3), (10, 1, 4), (0, 13, 3), (12, 14, 3), (6, 15, 3), (14, 6, 2), (0, 7, 2)]:
    for i in range(w):
        px[y][min(N - 1, x + i)] = STONE[0]

def box(x1, y1, x2, y2, color):
    for y in range(y1, y2 + 1):
        for x in range(x1, x2 + 1):
            px[y][x] = color

# The hole: every ring further in is darker, lit from the lower left by a torch.
box(3, 3, 12, 12, (62, 64, 71))
box(4, 4, 12, 11, (45, 46, 52))
box(4, 4, 11, 11, (33, 34, 39))
box(5, 5, 11, 10, (22, 23, 27))
for i in range(3, 13):
    px[12][i] = (154, 157, 163)
    px[i][3] = (88, 90, 97) if i < 12 else (154, 157, 163)
# The diamond.
C = {"a": (232, 255, 252), "b": (126, 240, 226), "c": (62, 207, 192), "d": (28, 146, 137)}
for y, row in enumerate(["..bb..", ".babc.", "babbcd", "bbbccd", ".bccd.", "..cd.."]):
    for x, c in enumerate(row):
        if c != ".":
            px[5 + y][5 + x] = C[c]

size = int(sys.argv[2]) if len(sys.argv) > 2 else 512
scale = size // N
raw = b"".join((b"\0" + b"".join(bytes(px[y][x]) * scale for x in range(N))) * scale for y in range(N))
def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
with open(sys.argv[1], "wb") as out:
    out.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", N * scale, N * scale, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
