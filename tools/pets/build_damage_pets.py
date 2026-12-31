#!/usr/bin/env python3
"""Builds damage_pets.tsv: what a pet at its top level does for the player's damage and effective health.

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
         'FEROCITY': 'ferocity', 'HEALTH': 'health', 'DEFENSE': 'defense'}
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
# The same for staying alive. bulk: Defense for each Health, fortress: Health for each Defense. less@x: percent less damage
# taken from that kind of mob. health_percent and defense_percent: of the player's own.
ALIVE = {
    'BLUE_WHALE': {'RARE': 'bulk=0.0333', 'EPIC': 'bulk=0.04', 'LEGENDARY': 'bulk=0.05,health_percent=20'},
    'ELEPHANT': {'RARE': 'fortress=0.075', 'EPIC': 'fortress=0.1', 'LEGENDARY': 'fortress=0.1', 'MYTHIC': 'fortress=0.1'},
    'TURTLE': {'EPIC': 'defense_percent=30', 'LEGENDARY': 'defense_percent=30'},
    'ENDERMAN': {'COMMON': 'less@ender=10', 'UNCOMMON': 'less@ender=20', 'RARE': 'less@ender=20', 'EPIC': 'less@ender=30',
                 'LEGENDARY': 'less@ender=30', 'MYTHIC': 'less@ender=30'},
    'WITHER_SKELETON': {'COMMON': 'less@skeletal=10', 'UNCOMMON': 'less@skeletal=20', 'RARE': 'less@skeletal=20',
                        'EPIC': 'less@skeletal=30', 'LEGENDARY': 'less@skeletal=30'},
    'WOLF': {'COMMON': 'less@wolves=5', 'UNCOMMON': 'less@wolves=10', 'RARE': 'less@wolves=10', 'EPIC': 'less@wolves=15',
             'LEGENDARY': 'less@wolves=15'},
    'ZOMBIE': {'COMMON': 'less@zombies=15', 'UNCOMMON': 'less@zombies=20', 'RARE': 'less@zombies=20', 'EPIC': 'less@zombies=25',
               'LEGENDARY': 'less@zombies=25'},
    # Frostbite. Blizzard only counts for mobs close by.
    'SNOWMAN': {'LEGENDARY': 'less=10', 'MYTHIC': 'less=10'},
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
# The same for staying alive.
LEFT_OUT_ALIVE = {
    'AMMONITE': {'Gift of the Ammonite': 'Defense for your Mining and Fishing levels'},
    'ANKYLOSAURUS': {'Clubbed Tail': '10% weaker hits of mobs around you'},
    'BABY_YETI': {'Cold Breeze': "more stats on Jerry's Workshop"},
    'BEE': {'Hive': 'Defense for players nearby'},
    'BINGO': {'Power Of Completion': 'Health for Bingo goals'},
    'BLAZE': {'Bling Armor': '40% better Blaze Armor', 'Fusion-Style Potato': 'double Hot Potato Books'},
    'CROW': {'Camouflage': 'Defense after each ability'},
    'ELEPHANT': {'Stomp': 'Defense for your Speed'},
    'FLYING_FISH': {'Bender': '100 Defense near water'},
    'GOLEM': {'Subterranean Battler': 'double stats on mining islands'},
    'MAGMA_CUBE': {'Hot Ember': '50% better Rekindled Ember Armor'},
    'MAMMOTH': {'Tusk Luck': '10% more stats in the Mineshafts'},
    'MITHRIL_GOLEM': {'Subterranean Battler': 'more stats on mining islands'},
    'ROCK': {'Fortify': 'more Defense while you sit on it'},
    'SNOWMAN': {'Blizzard': '10% weaker hits of mobs close by'},
    'TURTLE': {'Turtle Tactics': '10% more Defense while you stand still', 'Turtle Shell': '25% less damage below 40% Health'},
    'TYRANNOSAURUS': {'Tyrant': 'double stats from its pet item'},
    'ZOMBIE': {'Living Dead': '25% better undead armor'},
    **{wisp: {'Bulwark': 'Defense against Blazes and demons for those you killed'}
       for wisp in ('DROPLET_WISP', 'FROST_WISP', 'GLACIAL_WISP', 'SUBZERO_WISP')},
}
# Their numbers are below zero, or no pet to fight with.
NOT_HERE = {'JERRY', 'RIFT_FERRET'}


def text(stats):
    return ','.join(f'{name}={value:g}' for name, value in sorted(stats.items()))


def main():
    repo, commit = pathlib.Path(sys.argv[1]), sys.argv[2]
    numbers = json.loads((repo / 'constants/petnums.json').read_text(encoding='utf-8'))
    out = ['# Pets that raise damage or effective health, at their top level: pet, rarity, stats, perks, bound to its owner, what is',
           '# not counted for damage, what is not counted for staying alive.',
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
            perks = ','.join(filter(None, [PERKS.get(pet, {}).get(tier, ''), ALIVE.get(pet, {}).get(tier, '')]))
            # The stats menu has no line for it.
            if 'DAMAGE' in given:
                perks = ','.join(filter(None, [perks, f"damage={given['DAMAGE']:g}"]))
            left = {perk: note for perk, note in LEFT_OUT.get(pet, {}).items() if perk in words}
            alive = {perk: note for perk, note in LEFT_OUT_ALIVE.get(pet, {}).items() if perk in words}
            seen.update((pet, perk) for perk in left | alive)
            if stats or perks or left or alive:
                rows.append('\t'.join([pet, tier, text(stats) or '-', perks or '-', 'bound' if 'Soulbound' in words else '-',
                                       ', '.join(left.values()) or '-', ', '.join(alive.values()) or '-']))
        out += rows
    weapons = {part.split('#')[1].split('=')[0] for row in out for part in row.split(',') if '#' in part and '=' in part.split('#')[1]}
    for weapon in weapons:
        if not (repo / f'items/{weapon}.json').exists():
            sys.exit(f'No such weapon: {weapon}')
    gone = {(pet, perk) for table in (LEFT_OUT, LEFT_OUT_ALIVE) for pet, perks in table.items() for perk in perks} - seen
    if gone:
        sys.exit(f'No pet has these perks any more: {sorted(gone)}')
    target = pathlib.Path(__file__).parents[2] / 'features/items/src/main/resources/data/items/damage_pets.tsv'
    target.write_text('\n'.join(out) + '\n', encoding='utf-8')


main()
