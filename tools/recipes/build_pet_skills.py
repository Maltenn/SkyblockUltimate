"""Write the skill of each pet type from a NotEnoughUpdates-REPO checkout (MIT): build_pet_skills.py <checkout>."""
import json
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/pet_skills.tsv"

# Pets that constants/pets.json leaves out. Hedgehog, Mole and Spinosaurus as recorded in the game on 2026-12-14
# ("Farming Pet" under the name), the others from the same line in Skysoft's list of pets. Wisps gain no skill XP.
MISSING = {
    "ANKYLOSAURUS": "COMBAT", "GOBLIN": "MINING", "HEDGEHOG": "FARMING", "MAMMOTH": "COMBAT", "MOLE": "MINING",
    "PENGUIN": "FISHING", "RIFT_FERRET": "COMBAT", "SPINOSAURUS": "FISHING", "TYRANNOSAURUS": "COMBAT"}

# Wrong there: the pet's own lore in the same repository and the wiki both say "All Skills".
WRONG = {"PRECURSOR_DRONE": "ALL"}


def build(types):
    return [f"{pet}\t{skill.capitalize()}" for pet, skill in sorted((MISSING | types | WRONG).items())]


if __name__ == "__main__":
    pets = json.loads((Path(sys.argv[1]) / "constants/pets.json").read_text(encoding="utf-8"))
    OUT.write_text("# pet type, its skill\n" + "\n".join(build(pets["pet_types"])) + "\n", encoding="utf-8")
