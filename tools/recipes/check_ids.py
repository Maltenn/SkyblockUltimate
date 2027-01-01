"""Lists the item ids in our code and tables that neither Hypixel's item list nor the Bazaar knows.

    python3 tools/recipes/check_ids.py

Only a list to read: pets, mobs, menu icons and our own constants look like ids too. Both lists need no key.
"""
import json
import re
import subprocess
import urllib.request


def load(path):
    with urllib.request.urlopen("https://api.hypixel.net/v2/" + path, timeout=60) as answer:
        return json.load(answer)


known = {item["id"] for item in load("resources/skyblock/items")["items"]}
known |= set(load("skyblock/bazaar")["products"])
files = subprocess.run(["git", "ls-files"], capture_output=True, text=True, check=True).stdout.split("\n")
for name in files:
    if "/src/main/" not in name or "/lang/" in name or not re.search(r"\.(java|[ct]sv|json)$", name):
        continue
    text = open(name, encoding="utf-8").read()
    if name.endswith(".java"):
        found = set(re.findall(r'"([A-Z][A-Z0-9]*_[A-Z0-9_:;]+)"', re.sub(r"/\*.*?\*/|//[^\n]*", "", text, flags=re.S)))
    else:
        found = set(re.findall(r"(?<![\w:])[A-Z][A-Z0-9]*_[A-Z0-9_]+(?!\w)", text))
    unknown = sorted(found - known)
    if unknown:
        print(name.split("/")[-1] + ": " + " ".join(unknown))
