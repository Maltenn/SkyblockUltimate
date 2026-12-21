#!/usr/bin/env python3
"""Works out an order for the Hub's fairy souls from docs/game/guides/fairy-souls.md.

Run: python3 docs/design/ghost-guide/order.py   (writes mock/souls.js, about 1 minute)

Distances are straight lines between souls, so they rank orders; they are not walking distances.
Going up counts 2.5 times and going down half, because climbing is what takes time in the Hub.
"""
import json
import math
import random
import re
from multiprocessing import Pool
from pathlib import Path

HERE = Path(__file__).resolve().parent
GUIDE = HERE.parents[1] / "game/guides/fairy-souls.md"
START = (0, -3, 70, -70)  # about the Hub spawn; check in game


def souls():
    table = GUIDE.read_text(encoding="utf-8").split("### Hub (81)")[1].split("###")[0]
    rows = re.findall(r"^\| (\d+) \| (-?\d+) (-?\d+) (-?\d+) \| (.*?) \|$", table, re.M)
    found = [(int(n), int(x), int(y), int(z), where) for n, x, y, z, where in rows]
    assert len(found) == 81, len(found)
    return found


def cost(a, b):
    up = b[2] - a[2]
    return math.hypot(a[1] - b[1], a[3] - b[3]) + (2.5 * up if up > 0 else -0.5 * up)


def total(order, f=cost):
    return sum(f(a, b) for a, b in zip(order, order[1:]))


def blocks(order):
    return round(total(order, lambda a, b: math.dist(a[1:4], b[1:4])))


def climb(order):
    return sum(max(0, b[2] - a[2]) for a, b in zip(order, order[1:]))


def nearest(rest):
    order, rest = [START], list(rest)
    while rest:
        rest.sort(key=lambda s: cost(order[-1], s))
        order.append(rest.pop(0))
    return order


def improve(order):
    """Moves runs of one to three souls and reverses stretches until nothing helps."""
    best, better = total(order), True
    while better:
        better = False
        for i in range(1, len(order)):
            for k in (1, 2, 3):
                run, rest = order[i:i + k], order[:i] + order[i + k:]
                for j in range(1, len(rest) + 1):
                    before, after = rest[j - 1], rest[j] if j < len(rest) else None
                    if j == i:
                        continue
                    for piece in (run, run[::-1]):
                        edge = cost(before, piece[0]) + (cost(piece[-1], after) - cost(before, after) if after else 0)
                        if edge > 400:
                            continue
                        old = cost(order[i - 1], run[0]) + (cost(run[-1], order[i + k]) - cost(order[i - 1], order[i + k])
                                                            if i + k < len(order) else 0)
                        inner = total(piece) - total(run)
                        if edge + inner < old - 1e-6:
                            order, better = rest[:j] + piece + rest[j:], True
                            break
                    if better:
                        break
                if better:
                    break
            if better:
                break
        if better:
            best = total(order)
            continue
        for i in range(1, len(order) - 1):
            for j in range(i + 1, len(order)):
                turned = order[:i] + order[i:j + 1][::-1] + order[j + 1:]
                value = total(turned)
                if value < best - 1e-6:
                    order, best, better = turned, value, True
    return order


def main():
    all_souls = souls()
    near = nearest(all_souls)
    random.seed(1)
    starts = [near] + [[START] + random.sample(all_souls, 81) for _ in range(59)]
    with Pool() as pool:
        ours = min(pool.map(improve, starts, chunksize=1), key=total)
    orders = {"ours": ours, "nearest": near, "list": [START] + all_souls}
    out = {"start": START[1:], "souls": all_souls, "orders": {}}
    for name, order in orders.items():
        out["orders"][name] = {"blocks": blocks(order), "climb": climb(order), "order": [s[0] for s in order[1:]]}
        print(f"{name:8} {blocks(order):5} blocks, {climb(order):4} up, cost {total(order):.0f}")
    print(out["orders"]["ours"]["order"])
    (HERE / "mock/souls.js").write_text(
        "/* Written by ../order.py from docs/game/guides/fairy-souls.md. */\nconst HUB = " + json.dumps(out, ensure_ascii=False) + ";\n",
        encoding="utf-8")


if __name__ == "__main__":
    main()
