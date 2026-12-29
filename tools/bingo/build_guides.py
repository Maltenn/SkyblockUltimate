"""What helped with each Bingo goal on earlier cards (features/everyday BingoGuides) from SkyHanni-REPO (MIT).

python tools/bingo/build_guides.py <SkyHanni-REPO clone with its history> <commit> <names file>

The source file is replaced every month, and goals come back, so every version since 2025 is read and the newest text
for a goal wins. Same input, same bytes. Run it again when a new month is out.

The names file has one player or channel name per line. Sentences with one are left out. It stays out of the repository,
so read the new tips for names before a commit.
"""
import json
import re
import subprocess
import sys
from pathlib import Path

from guide_fixes import OWN, difficulty, fix

FILE = "constants/Bingo.json"
SINCE = "2025-01-01T00:00:00Z"
OUT = Path(__file__).resolve().parents[2] / "features/everyday/src/main/resources/data/everyday/bingo_guides.tsv"
COMMUNITY = re.compile(r"^(.*?) *\((?:.* )?Community Goal\)$")
# Sentences about other mods, videos, or the private islands of players: none of that is help we can stand behind.
NAMES = [re.escape(n.strip()) for n in Path(sys.argv[3]).read_text(encoding="utf8").splitlines() if n.strip()]
DROP = re.compile("|".join([r"SkyHanni|Skyblocker|NEU\b|YouTube|\bvideo|\bwiki\b|discord|tutorial|'s island|someone|\bvisit \w+ ",
                            *NAMES]), re.I)

# A line of its own in the source without a full stop at the end of the one before.
NEW_SENTENCE = r"(?:Reforges:|Others:|Collection Talismans:|(?:Get|You|Place|Make|Collect|Buy|Daily|Craft|Forage|Try|Use|Costs|Jade:|Amber:|Sapphire|Topaz:) )"


def git(repo, *args):
    return subprocess.run(["git", "-C", repo, *args], check=True, capture_output=True).stdout.decode("utf8")


def clean(lines):
    text = re.sub(r"(?:§|\ufffd).", "", " / ".join(lines))
    text = re.sub(r"(?<![.,:!/ -]) +/ +(?=" + NEW_SENTENCE + ")", ". ", text).replace("/ -", ",").replace(" / ", " ")
    text = re.sub(r"\s+", " ", text).strip().replace(" ,", ",").replace(":,", ":").replace("aswell", "as well")
    kept = [s for s in re.split(r"(?<=[.!)])\s+(?=[A-Z])", text) if not DROP.search(s)]
    return re.sub(r" ;\)| :\)", "", " ".join(kept)).strip()


def main():
    repo, commit = sys.argv[1:3]
    found = {}
    for sha in git(repo, "log", "--format=%H", "--since=" + SINCE, commit, "--", FILE).split():
        month = git(repo, "show", "-s", "--format=%cs", sha).strip()[:7]
        try:
            tips = json.loads(git(repo, "show", f"{sha}:{FILE}"))["bingo_tips"]
        except json.JSONDecodeError:
            continue  # A few versions were broken for an hour. The next one has the same goals.
        for title, tip in tips.items():
            community = COMMUNITY.match(title)
            key = ("community" if community else "personal", (community.group(1) if community else title).strip())
            guide = clean(tip.get("guide") or [])
            key = (key[0], next((t for k, t in found if k == key[0] and t.casefold() == key[1].casefold()), key[1]))
            if key[1].startswith("***"):
                continue  # Censored in the source, so it cannot match the menu.
            if key in found or not guide or tip["difficulty"] not in ("Easy", "Medium", "Hard"):
                continue
            found[key] = (difficulty(key[1], tip["difficulty"].lower()), month, fix(key[1], clean(tip["note"])), fix(key[1], guide))
    found.update({row[:2]: row[2:] for row in OWN})
    rows = ["# SkyHanniStudios/SkyHanni-REPO " + FILE + ", commit " + commit + " and its history since " + SINCE[:10],
            "# https://github.com/SkyHanniStudios/SkyHanni-REPO, MIT, Copyright (c) 2022 hannibal2 (bingo_guides.LICENSE.txt)",
            "# Changed: newest text per goal, joined to one line, sentences about mods, videos and private islands left out.",
            "# Corrected for patch 0.28 by tools/bingo/guide_fixes.py, which also adds the goals with \" = \" in their name.",
            "# type\tgoal\tdifficulty\tmonth\twhat it was\thow"]
    rows += ["\t".join((*key, *found[key])) for key in sorted(found)]
    OUT.write_text("\n".join(rows) + "\n", encoding="utf8", newline="\n")
    print(len(found), "goals")


main()
