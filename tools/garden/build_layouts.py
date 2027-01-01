#!/usr/bin/env python3
"""Works out our own Greenhouse layouts: greenhouse_layouts.txt, one for each mutation that grows from plants.

Needs `pip install ortools`. Reads mutations.csv and greenhouse_crops.csv. A solver looks for the most growing spots,
then the fewest plants, and puts ten different base crops in the cells that are left, which is what the full unique
bonus asks for. Usage: build_layouts.py [seconds for each mutation]. Results can differ a little from run to run.
"""
import pathlib
import string
import sys

from ortools.sat.python import cp_model

HERE = pathlib.Path(__file__).resolve().parents[2] / "features/garden/src/main/resources/data/garden"
N = 10
BASE = {"Wheat Seeds", "Carrot", "Potato", "Pumpkin Seeds", "Melon Seeds", "Sugar Cane", "Cocoa Beans", "Sunflower",
        "Moonflower", "Wild Rose", "Cactus", "Nether Wart", "Red Mushroom", "Brown Mushroom"}
# These grow on farmland, so nobody has to lay other ground for the bonus.
BONUS = ["Wheat Seeds", "Carrot", "Potato", "Pumpkin Seeds", "Melon Seeds", "Sugar Cane", "Cocoa Beans", "Sunflower",
         "Moonflower", "Wild Rose"]
RENAMED = {"WHEAT": "SEEDS", "PUMPKIN": "PUMPKIN_SEEDS", "MELON": "MELON_SEEDS", "FIRE": "FLINT_AND_STEEL"}
# The bonus roll of a pumpkin or a Gloomgourd passes to the four sides only, and is worth more than the crops.
BESIDE = {"GLOOMGOURD": "Pumpkin Seeds", "SOGGYBUD": "Gloomgourd"}
# Soggybuds take water from each other.
APART = {"SOGGYBUD"}


def rows(name):
    lines = (HERE / name).read_text().splitlines()
    lines = [line for line in lines if line and not line.startswith("#")]
    head = lines[0].split(",")
    return [dict(zip(head, line.split(",", len(head) - 1))) for line in lines[1:]]


CROPS = {row["item"]: (row["name"], int(row["size"])) for row in rows("greenhouse_crops.csv")}
MUTATIONS = {}
for row in rows("mutations.csv"):
    needs = {}
    for need in filter(None, row["needs"].split(";")):
        count, item, _, _ = need.split("*")
        needs[CROPS[RENAMED.get(item, item)][0]] = int(count)
    if needs:
        MUTATIONS[row["id"]] = (row["name"], int(row["size"]), needs)
SIZES = dict(CROPS.values())


def cells(x, z, size):
    return [(x + i, z + j) for i in range(size) for j in range(size)]


def ring(x, z, size):
    return [(i, j) for i in range(x - 1, x + size + 1) for j in range(z - 1, z + size + 1)
            if 0 <= i < N and 0 <= j < N and not (x <= i < x + size and z <= j < z + size)]


def solve(key, seconds):
    name, size, needs = MUTATIONS[key]
    model = cp_model.CpModel()
    covers = {(x, z): [] for x in range(N) for z in range(N)}
    of = {}
    plants = {}
    for crop in list(needs) + [c for c in BONUS if c not in needs]:
        wide = SIZES[crop]
        for x in range(N - wide + 1):
            for z in range(N - wide + 1):
                var = model.new_bool_var("")
                plants[crop, x, z] = var
                for cell in cells(x, z, wide):
                    covers[cell].append(var)
                    of.setdefault((crop, cell), []).append(var)
    for crop in BONUS:
        here = [v for (c, _, _), v in plants.items() if c == crop]
        if crop in needs:
            model.add(sum(here) >= 1)
        else:
            model.add(sum(here) == 1)
    spots = {}
    taken = {cell: [] for cell in covers}
    for x in range(N - size + 1):
        for z in range(N - size + 1):
            var = model.new_bool_var("")
            spots[x, z] = var
            around = ring(x, z, size)
            for cell in cells(x, z, size):
                taken[cell].append(var)
            for crop, count in needs.items():
                model.add(sum(v for c in around for v in of[crop, c]) >= count).only_enforce_if(var)
            # Nothing else may be able to take the spot, or one block of a big one.
            for other, (_, wide, recipe) in MUTATIONS.items():
                if other == key or wide > size or not all((crop, (0, 0)) in of for crop in recipe):
                    continue
                if all(needs.get(crop, 0) >= count for crop, count in recipe.items()):
                    continue  # It is part of the recipe: Witherbloom in Zombud
                for dx in range(size - wide + 1):
                    for dz in range(size - wide + 1):
                        short = []
                        near = ring(x + dx, z + dz, wide)
                        for crop, count in recipe.items():
                            few = model.new_bool_var("")
                            model.add(sum(v for c in near for v in of[crop, c]) < count).only_enforce_if(few)
                            short.append(few)
                        model.add_bool_or(short).only_enforce_if(var)
            if key in BESIDE:
                sides = [c for c in around if x <= c[0] < x + size or z <= c[1] < z + size]
                model.add(sum(v for c in sides for v in of[BESIDE[key], c]) >= 1).only_enforce_if(var)
            if key in APART:
                for dx, dz in ((1, 0), (0, 1)):
                    if (x - dx, z - dz) in spots:
                        model.add_bool_or([~var, ~spots[x - dx, z - dz]])
    for cell in covers:
        model.add(sum(covers[cell]) + sum(taken[cell]) <= 1)
    model.maximize(200 * sum(spots.values()) - sum(plants.values()))
    solver = cp_model.CpSolver()
    solver.parameters.max_time_in_seconds = seconds
    solver.parameters.num_workers = 4
    status = solver.solve(model)
    if status not in (cp_model.OPTIMAL, cp_model.FEASIBLE):
        return None
    letters = {crop: string.ascii_lowercase[i] for i, crop in enumerate(sorted({c for (c, _, _), v in plants.items() if solver.value(v)}))}
    grid = [["."] * N for _ in range(N)]
    for (crop, x, z), var in plants.items():
        if solver.value(var):
            grid[z][x] = letters[crop]
    count = 0
    for (x, z), var in spots.items():
        if solver.value(var):
            grid[z][x] = "*"
            count += 1
    most = int(solver.best_objective_bound // 200) + 1
    print(f"{name}: {count} spots, {len([v for v in plants.values() if solver.value(v)])} plants, "
          f"{solver.status_name(status)}, bound {solver.best_objective_bound:.0f}, at most {most}", file=sys.stderr, flush=True)
    return key + "|" + ";".join(f"{l}={c}" for c, l in letters.items()) + "|" + "/".join("".join(r) for r in grid)


def main():
    seconds = float(sys.argv[1]) if len(sys.argv) > 1 else 60
    only = sys.argv[2:] or list(MUTATIONS)
    for key in only:
        line = solve(key, seconds)
        print(line or f"# {key}: none", flush=True)


if __name__ == "__main__":
    main()
