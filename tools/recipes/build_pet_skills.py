"""Write the skill of each pet type from a NotEnoughUpdates-REPO checkout (MIT): build_pet_skills.py <checkout>."""
import json
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/pet_skills.tsv"


def build(types):
    return [f"{pet}\t{skill.capitalize()}" for pet, skill in sorted(types.items())]


if __name__ == "__main__":
    pets = json.loads((Path(sys.argv[1]) / "constants/pets.json").read_text(encoding="utf-8"))
    OUT.write_text("# pet type, its skill\n" + "\n".join(build(pets["pet_types"])) + "\n", encoding="utf-8")
