#!/usr/bin/env python3
"""Builds damage_pets.tsv: what a pet at its top level does for the player's damage.

Usage: python3 tools/pets/build_damage_pets.py <NotEnoughUpdates-REPO folder> <its commit>

The stats come from constants/petnums.json (MIT). The perks are typed here from the pets' own text, because only a
person can say what counts: a perk that needs a full health bar, a hit taken or a charged-up combo is left out or
counted by half, and the comment beside it says so. What is left out stands in LEFT_OUT, by the perk's name, and the
page says it beside the pet: a perk nobody counts must never make a pet look weak without a word.
"""
import json
import pathlib
import re
import sys

STATS = {'STRENGTH': 'strength', 'CRIT_DAMAGE': 'crit_damage', 'CRIT_CHANCE': 'crit_chance', 'INTELLIGENCE': 'intelligence',
         'ABILITY_DAMAGE': 'ability_damage', 'BONUS_ATTACK_SPEED': 'attack_speed', 'ATTACK_SPEED': 'attack_speed',
         'FEROCITY': 'ferocity'}
# As in the game's own numbers: a pet's file is named by the place of its rarity in this list.
TIERS = ['COMMON', 'UNCOMMON', 'RARE', 'EPIC', 'LEGENDARY', 'MYTHIC', 'DIVINE', 'SPECIAL', 'VERY_SPECIAL']
# What the perks do at the top level, by rarity. any@x: against that kind of mob. damage#X: with that weapon.
# bank: percent for every million, up to 250. A weapon's id must be a file in the items folder.
PERKS = {
    # Primal Force gives the weapon both. King of the Jungle needs a hit taken first: left out.
    'LION': {'COMMON': 'damage=3,strength=3', 'UNCOMMON': 'damage=5,strength=5', 'RARE': 'damage=10,strength=10', 'EPIC': 'damage=15,strength=15',
             'LEGENDARY': 'damage=20,strength=20'},
    # Merciless Swipe on the pet's own Ferocity. Apex Predator only without another mob near: a boss.
    'TIGER': {'COMMON': 'ferocity=2.5', 'UNCOMMON': 'ferocity=5', 'RARE': 'ferocity=5', 'EPIC': 'ferocity=7.5',
              'LEGENDARY': 'ferocity=7.5,any@boss=100'},
    'ENDER_DRAGON': {'EPIC': 'any@ender=200,damage#ASPECT_OF_THE_DRAGON=50,strength#ASPECT_OF_THE_DRAGON=30',
                     'LEGENDARY': 'any@ender=200,combat=10,damage#ASPECT_OF_THE_DRAGON=50,strength#ASPECT_OF_THE_DRAGON=30'},
    # Legendary Treasure.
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
    'PIGMAN': {'RARE': 'damage#PIGMAN_SWORD=30,strength#PIGMAN_SWORD=15', 'EPIC': 'damage#PIGMAN_SWORD=40,strength#PIGMAN_SWORD=25',
               'LEGENDARY': 'any=50,damage#PIGMAN_SWORD=40,strength#PIGMAN_SWORD=25'},
    'MAGMA_CUBE': {'RARE': 'any@cubic=20', 'EPIC': 'any@cubic=25', 'LEGENDARY': 'any@cubic=25'},
    # Yeti Fury.
    'BABY_YETI': {tier: f'damage#YETI_SWORD={n},intelligence#YETI_SWORD={n}' for tier, n in
                  {'COMMON': 50, 'UNCOMMON': 75, 'RARE': 75, 'EPIC': 100, 'LEGENDARY': 100, 'MYTHIC': 100}.items()},
}
# Perks that do raise damage but not always, or by something nobody reads here.
LEFT_OUT = {
    'LION': {'King of the Jungle': '150% more damage to mobs that hit you'},
    'GOLDEN_DRAGON': {'Shining Scales': 'Strength for your Gold collection', "Dragon's Greed": 'up to 5% Strength for Magic Find'},
    'SKELETON': {'Skeletal Defense': 'the arrows it shoots itself'},
    'ENDERMAN': {'Teleport Savvy': '40 to 50 Damage after a teleport'},
    'WOLF': {'Pack Leader': 'Crit Damage for wolves around you'},
    'SPIDER': {'Web Battlefield': 'up to 60 Strength while mobs die'},
    'TARANTULA': {'Web Battlefield': 'up to 60 Strength while mobs die'},
    'BLAZE': {'Bling Armor': '40% better Blaze Armor', 'Fusion-Style Potato': 'double Hot Potato Books'},
    'MAGMA_CUBE': {'Hot Ember': '50% better Rekindled Ember Armor'},
    'ZOMBIE': {'Living Dead': '25% better undead armor'},
    'WITHER_SKELETON': {"Death's Touch": 'its wither effect'},
    'GRIFFIN': {'Odyssey': 'better Diana mobs with a higher rarity'},
    'GUARDIAN': {'Laserbeam': 'its laser'},
    'SNOWMAN': {'Snow Cannon': 'its snowballs'},
    'PARROT': {'Bird Discourse': '30 Strength for players nearby'},
    'BABY_YETI': {'Cold Breeze': "more stats on Jerry's Workshop"},
    'TYRANNOSAURUS': {'Close Combat': '100% more damage right beside a mob', 'Tyrant': 'double stats from its pet item'},
    'ANKYLOSAURUS': {'Armored Tank': 'half your Defense as Strength, up to 500', 'Clubbed Tail': 'damage around you'},
    'GIRAFFE': {'Long Neck': '100% more melee damage from over 3 blocks away', 'Higher Ground': 'more with a longer Swing Range'},
    'HORSE': {'Stampede': 'up to 100 Strength while you kill'},
    'SKELETON_HORSE': {'Stampede': 'up to 200 Strength and 20 Attack Speed while you kill'},
    'PHOENIX': {'Fourth Flare': 'its fire on every fourth hit'},
    'FLYING_FISH': {'Bender': '100 Strength near water'},
    'MEGALODON': {'Enhanced Scales': 'double stats in the Fishing Festival'},
    'SPINOSAURUS': {'Adaptive Predator': 'more stats in any weather'},
    'BEE': {'Hive': 'Strength for players nearby'},
    'BINGO': {'Power Of Completion': 'Strength for Bingo goals'},
    'EERIE': {'Fearama': 'more damage to spooky mobs'},
    'MITHRIL_GOLEM': {'Subterranean Battler': 'more stats on mining islands'},
    'GOLEM': {'Subterranean Battler': 'double stats on mining islands'},
    'MAMMOTH': {'Tusk Luck': '10% more stats in the Mineshafts'},
    'ROCK': {'Steady Ground': '1.3 times the damage while you sit on it'},
}
# Their numbers are below zero, or no pet to fight with.
NOT_HERE = {'JERRY', 'RIFT_FERRET'}


def text(stats):
    return ','.join(f'{name}={value:g}' for name, value in sorted(stats.items()))


def main():
    repo, commit = pathlib.Path(sys.argv[1]), sys.argv[2]
    numbers = json.loads((repo / 'constants/petnums.json').read_text(encoding='utf-8'))
    out = ['# Pets that raise damage, at their top level: pet, rarity, stats, perks, bound to its owner, what is not counted.',
           '# Built by tools/pets/build_damage_pets.py.',
           f'# Stats from constants/petnums.json, NotEnoughUpdates-REPO {commit} (MIT, see damage_pets.LICENSE.txt).']
    seen = set()
    # Every pet with such a stat, not only the good ones: what it gives goes away when another one comes out.
    for pet in [*PERKS, *sorted(set(numbers) - set(PERKS) - NOT_HERE)]:
        rows = []
        for place, tier in enumerate(TIERS):
            top = numbers[pet].get(tier)
            lore = repo / f'items/{pet};{place}.json'
            if not top or not lore.exists():
                continue
            words = re.sub('§.', '', '\n'.join(json.loads(lore.read_text(encoding='utf-8'))['lore']))
            levels = max((key for key in top if key.isdigit()), key=int)
            given = top[levels]['statNums']
            stats = {STATS[name]: float(value) for name, value in given.items() if name in STATS}
            perks = PERKS.get(pet, {}).get(tier, '')
            # The stats menu has no line for it.
            if 'DAMAGE' in given:
                perks = ','.join(filter(None, [perks, f"damage={given['DAMAGE']:g}"]))
            left = {perk: note for perk, note in LEFT_OUT.get(pet, {}).items() if perk in words}
            seen.update((pet, perk) for perk in left)
            if stats or perks or left:
                rows.append('\t'.join([pet, tier, text(stats) or '-', perks or '-', 'bound' if 'Soulbound' in words else '-',
                                       ', '.join(left.values()) or '-']))
        out += rows
    weapons = {part.split('#')[1].split('=')[0] for row in out for part in row.split(',') if '#' in part and '=' in part.split('#')[1]}
    for weapon in weapons:
        if not (repo / f'items/{weapon}.json').exists():
            sys.exit(f'No such weapon: {weapon}')
    gone = {(pet, perk) for pet, perks in LEFT_OUT.items() for perk in perks} - seen
    if gone:
        sys.exit(f'No pet has these perks any more: {sorted(gone)}')
    target = pathlib.Path(__file__).parents[2] / 'features/items/src/main/resources/data/items/damage_pets.tsv'
    target.write_text('\n'.join(out) + '\n', encoding='utf-8')


main()
