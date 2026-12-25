#!/usr/bin/env python3
"""Writes core/src/commonMain/composeResources/files/lookalike-shapes.txt.

Compares the drawn shape of every kanji the dictionary gives a level, grade or list, stroke by
stroke, and keeps the closest ones. Run it from the repository root after the dictionary changes:

    python3 tools/make_lookalikes.py        (needs numpy and scipy)

How close two kanji are:
- their strokes are drawn into four 32x32 grids, one per direction, blurred, and compared, also with
  one kanji moved up to two cells, so that the same part in a slightly different place still counts;
- plus 0.4 x the share of their components they have in common;
- minus 0.015 per stroke of difference, and 0.1 if the other kanji isn't a joyo kanji.
"""
import collections
import re
import sqlite3

import numpy as np
from scipy.ndimage import gaussian_filter

FILES = "core/src/commonMain/composeResources/files/"
GRID, CANVAS, BLUR, SHIFT = 32, 109, 1.5, 2
SHIFT_COST, COMPONENTS_WEIGHT, STROKE_COST, RARE_COST = 0.015, 0.4, 0.015, 0.1
KEEP, THRESHOLD = 8, 0.73
JOYO_CLASSES = ("g1", "g2", "g3", "g4", "g5", "g6", "g8")
TOKEN = re.compile(r"([MmCcSsLl])|(-?\d*\.?\d+)")


def outline(path):
    """Points along an SVG path made of M, L, C and S commands."""
    tokens = [m.groups() for m in TOKEN.finditer(path)]
    points, position, handle, command, i = [], np.zeros(2), None, None, 0
    while i < len(tokens):
        if tokens[i][0]:
            command = tokens[i][0]
            i += 1
        kind = command.upper()
        count = {"M": 2, "L": 2, "S": 4, "C": 6}[kind]
        values = np.array([float(t[1]) for t in tokens[i:i + count]]).reshape(-1, 2)
        i += count
        if command.islower():
            values = values + position
        end = values[-1]
        if kind == "M":
            points.append(end[None])
            command, handle = "l" if command == "m" else "L", None
        elif kind == "L":
            t = np.linspace(0, 1, 12)[:, None]
            points.append(position * (1 - t) + end * t)
            handle = None
        else:
            second = values[-2]
            if kind == "C":
                first = values[0]
            else:
                first = 2 * position - handle if handle is not None else position
            t = np.linspace(0, 1, 14)[:, None]
            points.append((1 - t) ** 3 * position + 3 * (1 - t) ** 2 * t * first
                          + 3 * (1 - t) * t * t * second + t ** 3 * end)
            handle = second
        position = end
    return np.concatenate(points)


def draw(paths):
    grid = np.zeros((4, GRID, GRID), np.float32)
    for path in paths:
        line = outline(path)
        length = np.r_[0, np.cumsum(np.hypot(*np.diff(line, axis=0).T))]
        steps = np.linspace(0, length[-1], max(3, int(length[-1] / 1.5)))
        x, y = np.interp(steps, length, line[:, 0]), np.interp(steps, length, line[:, 1])
        direction = (np.arctan2(np.gradient(y), np.gradient(x)) % np.pi) / (np.pi / 4)
        low = np.floor(direction).astype(int) % 4
        part = direction - np.floor(direction)
        row = np.clip((y / CANVAS * GRID).astype(int), 0, GRID - 1)
        column = np.clip((x / CANVAS * GRID).astype(int), 0, GRID - 1)
        np.add.at(grid, (low, row, column), 1 - part)
        np.add.at(grid, ((low + 1) % 4, row, column), part)
    return gaussian_filter(np.minimum(grid, 2.5), (0, BLUR, BLUR))


def unit(shapes):
    flat = shapes.reshape(len(shapes), -1)
    return flat / np.linalg.norm(flat, axis=1, keepdims=True)


def main():
    db = sqlite3.connect(f"file:{FILES}kanji-dojo-data-base-v15.sql?mode=ro", uri=True)
    classes = collections.defaultdict(set)
    for kanji, name in db.execute("SELECT kanji, class FROM kanji_classification"):
        classes[kanji].add(name)
    paths = collections.defaultdict(list)
    for kanji, path in db.execute(
            "SELECT character, stroke_path FROM character_stroke ORDER BY character, stroke_number"):
        if kanji in classes:
            paths[kanji].append(path)
    components = collections.defaultdict(set)
    for kanji, part in db.execute("SELECT kanji, radical FROM kanji_radical"):
        if kanji in paths:
            components[kanji].add(part)

    kanji = sorted(paths)
    shapes = np.stack([draw(paths[k]) for k in kanji])
    base = unit(shapes)
    close = base @ base.T
    for dx in range(-SHIFT, SHIFT + 1):
        for dy in range(-SHIFT, SHIFT + 1):
            if dx or dy:
                moved = unit(np.roll(shapes, (dy, dx), (2, 3)))
                close = np.maximum(close, moved @ base.T - SHIFT_COST * np.hypot(dx, dy))
    close = np.maximum(close, close.T)

    parts = sorted({p for k in kanji for p in components[k]})
    column = {p: i for i, p in enumerate(parts)}
    has = np.zeros((len(kanji), len(parts)), np.float32)
    for i, k in enumerate(kanji):
        has[i, [column[p] for p in components[k]]] = 1
    both, counts = has @ has.T, has.sum(1)
    close += COMPONENTS_WEIGHT * both / np.maximum(counts[:, None] + counts[None] - both, 1)

    strokes = np.array([len(paths[k]) for k in kanji])
    close -= STROKE_COST * np.abs(strokes[:, None] - strokes[None])
    close -= RARE_COST * np.array([not classes[k].intersection(JOYO_CLASSES) for k in kanji])[None]
    np.fill_diagonal(close, -9)

    with open(FILES + "lookalike-shapes.txt", "w", encoding="utf-8", newline="\n") as out:
        out.write("# Kanji of a similar shape, closest first, up to eight. Made by tools/make_lookalikes.py\n"
                  "# from KanjiVG's strokes and components (CC BY-SA 3.0), so don't edit it by hand:\n"
                  "# your own pairs go in lookalike-kanji.txt, which comes first.\n")
        for i, k in enumerate(kanji):
            best = [j for j in np.argsort(-close[i], kind="stable")[:KEEP] if close[i, j] >= THRESHOLD]
            out.write(k + ":" + "".join(kanji[j] for j in best) + "\n")


main()
