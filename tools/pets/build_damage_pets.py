#!/usr/bin/env python3
"""Builds damage_pets.tsv: what a pet at its top level does for the player's damage.

Usage: python3 tools/pets/build_damage_pets.py <NotEnoughUpdates-REPO folder> <its commit>

The stats come from constants/petnums.json (MIT). The perks are typed here from the pets' own text, because only a
person can say what counts: a perk that needs a full health bar, a hit taken or a charged-up combo is left out or
counted by half, and the comment beside it says so.
"""
import json
import pathlib
import sys

STATS = {'STRENGTH': 'strength', 'CRIT_DAMAGE': 'crit_damage', 'CRIT_CHANCE': 'crit_chance', 'INTELLIGENCE': 'intelligence',
         'ABILITY_DAMAGE': 'ability_damage', 'BONUS_ATTACK_SPEED': 'attack_speed', 'ATTACK_SPEED': 'attack_speed',
         'FEROCITY': 'ferocity'}
TIERS = ['COMMON', 'UNCOMMON', 'RARE', 'EPIC', 'LEGENDARY', 'MYTHIC']
# What the perks do at the top level, by rarity. any@x: against that kind of mob. bank: percent for every million, up to 250.
PERKS = {
    # Primal Force gives the weapon both. King of the Jungle needs a hit taken first: left out.
    'LION': {'COMMON': 'damage=3,strength=3', 'UNCOMMON': 'damage=5,strength=5', 'RARE': 'damage=10,strength=10', 'EPIC': 'damage=15,strength=15',
             'LEGENDARY': 'damage=20,strength=20'},
    # Merciless Swipe on the pet's own Ferocity. Apex Predator only without another mob near: a boss.
    'TIGER': {'COMMON': 'ferocity=2.5', 'UNCOMMON': 'ferocity=5', 'RARE': 'ferocity=5', 'EPIC': 'ferocity=7.5',
              'LEGENDARY': 'ferocity=7.5,any@boss=100'},
    'ENDER_DRAGON': {'EPIC': 'any@ender=200', 'LEGENDARY': 'any@ender=200,combat=10'},
    # Legendary Treasure. Shining Scales needs the Gold collection, which nobody reads here: left out.
    'GOLDEN_DRAGON': {'LEGENDARY': 'bank=0.25'},
    # Combo builds up with every arrow that hits: half of it. Bone Arrows doubles in dungeons.
    'SKELETON': {'COMMON': 'arrows=15,arrows@dungeon=15', 'UNCOMMON': 'arrows=20,arrows@dungeon=20',
                 'RARE': 'arrows=35,arrows@dungeon=35', 'EPIC': 'arrows=50,arrows@dungeon=50',
                 'LEGENDARY': 'arrows=75,arrows@dungeon=75,arrow_strength=30'},
    'ZOMBIE': {'RARE': 'any@undead=150', 'EPIC': 'any@undead=150', 'LEGENDARY': 'any@undead=150'},
    'SPIDER': {'COMMON': 'any@arthropod=100', 'UNCOMMON': 'any@arthropod=125', 'RARE': 'any@arthropod=150',
               'EPIC': 'any@arthropod=150', 'LEGENDARY': 'any@arthropod=150',
               'MYTHIC': 'any@arthropod=150'},
    # Nether Embodiment on the Crimson Isle, where the infernal mobs are.
    'BLAZE': {'COMMON': 'combat@infernal=5', 'UNCOMMON': 'combat@infernal=7', 'RARE': 'combat@infernal=7',
              'EPIC': 'combat@infernal=10', 'LEGENDARY': 'combat@infernal=10'},
    # Sacred Strength asks for 85% health: most of the time.
    'GRIFFIN': {'RARE': 'strength_percent=10', 'EPIC': 'strength_percent=15', 'LEGENDARY': 'strength_percent=15',
                'MYTHIC': 'strength_percent=15'},
    'WITHER_SKELETON': {'RARE': 'any@wither=100', 'EPIC': 'any@wither=125', 'LEGENDARY': 'any@wither=100'},
    # Giant Slayer: the lower number, for mobs from level 50 on.
    'PIGMAN': {'LEGENDARY': 'any=50'},
    'MAGMA_CUBE': {'RARE': 'any@cubic=20', 'EPIC': 'any@cubic=25', 'LEGENDARY': 'any@cubic=25'},
    # Fishing and other pets are here too: what they give goes away with them.
    'SHEEP': {}, 'CROW': {}, 'ENDERMAN': {}, 'HOUND': {}, 'BLACK_CAT': {}, 'TARANTULA': {}, 'BABY_YETI': {}, 'WOLF': {},
    'PARROT': {}, 'ELEPHANT': {}, 'GHOUL': {}, 'SQUID': {}, 'GUARDIAN': {}, 'JADE_DRAGON': {},
}


def text(stats):
    return ','.join(f'{name}={value:g}' for name, value in sorted(stats.items()))


def main():
    repo, commit = pathlib.Path(sys.argv[1]), sys.argv[2]
    numbers = json.loads((repo / 'constants/petnums.json').read_text(encoding='utf-8'))
    out = ['# Pets that raise damage, at their top level: pet, rarity, stats, perks. Built by tools/pets/build_damage_pets.py.',
           f'# Stats from constants/petnums.json, NotEnoughUpdates-REPO {commit} (MIT, see damage_pets.LICENSE.txt).']
    for pet, perks in PERKS.items():
        for tier in TIERS:
            top = numbers[pet].get(tier)
            if not top:
                continue
            levels = max((key for key in top if key.isdigit()), key=int)
            stats = {STATS[name]: float(value) for name, value in top[levels]['statNums'].items() if name in STATS}
            out.append('\t'.join([pet, tier, text(stats) or '-', perks.get(tier, '-')]))
    target = pathlib.Path(__file__).parents[2] / 'features/items/src/main/resources/data/items/damage_pets.tsv'
    target.write_text('\n'.join(out) + '\n', encoding='utf-8')


main()
