// node tools/pets/build_damage_pet_items.mjs [NEU commit]
// Pinned data only. Check the complete effect between the two common instructions before writing.
import { writeFile } from "node:fs/promises";

const commit = process.argv[2] ?? "31a2df0261a91e70e323c96c43b9824da6f6b935";
const rows = [
    ["PET_ITEM_IRON_CLAWS_COMMON", "crit", 40],
    ["GOLD_CLAWS", "crit", 50],
    ["PET_ITEM_SHARPENED_CLAWS_UNCOMMON", "crit_damage", 15],
    ["SERRATED_CLAWS", "crit_damage", 25],
    ["PET_ITEM_BIG_TEETH_COMMON", "crit_chance", 5],
    ["BIGGER_TEETH", "crit_chance", 10],
    ["PET_ITEM_HARDENED_SCALES_UNCOMMON", "defense", 25],
    ["REINFORCED_SCALES", "defense", 40],
    ["PET_ITEM_SPOOKY_CUPCAKE", "strength", 30],
    ["ANTIQUE_REMEDIES", "strength_percent", 80],
    ["HEPHAESTUS_REMEDIES", "strength_percent", 100],
    ["CROCHET_TIGER_PLUSHIE", "attack_speed", 35],
    ["HEPHAESTUS_PLUSHIE", "attack_speed", 50],
    ["MINOS_RELIC", "all", 33.3],
    ["HEPHAESTUS_RELIC", "all", 50],
    ["PET_ITEM_TEXTBOOK", "intelligence_percent", 100],
    ["PET_ITEM_TIER_BOOST", "tier", 1],
    ["DWARF_TURTLE_SHELMET", "true_defense", 10],
    ["HEPHAESTUS_SHELMET", "true_defense", 20],
];

function expected(id, stat, n) {
    switch (stat) {
        case "crit": return "Increases the pet's Crit Damage by " + n + "% and Crit Chance by " + n + "%.";
        case "strength": return "Grants +" + n + " Strength and +20 Speed.";
        case "strength_percent": return "Increases " + (id === "ANTIQUE_REMEDIES" ? "the" : "this") + " pet's Strength by " + n + "%.";
        case "all": return "Increases all pet stats by " + n + "%.";
        case "intelligence_percent": return "Increases the pet's Intelligence by " + n + "%.";
        case "tier": return "Boosts the rarity of your pet by " + n + " tier!";
        case "true_defense": return "Grants +" + n + " True Defense and makes the pet's owner immune to knockback.";
        default: return "Grants +" + n + " " + stat.split("_").map(s => s[0].toUpperCase() + s.slice(1)).join(" ") + ".";
    }
}

async function json(url) {
    const response = await fetch(url);
    if (!response.ok) throw Error(url + " " + response.status);
    return response.json();
}

const ids = new Set((await json("https://api.hypixel.net/v2/resources/skyblock/items")).items.map(item => item.id));
const lines = [
    "# Pet item id, name, effect, amount. Built by tools/pets/build_damage_pet_items.mjs.",
    "# NotEnoughUpdates-REPO items/<id>.json " + commit + " (MIT, see damage_pets.LICENSE.txt).",
];
for (const [id, stat, n] of rows) {
    const item = await json("https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/" + commit + "/items/" + id + ".json");
    const clean = text => text.replace(/§.|[\ue000-\uf8ff]/g, "").replace(/\s+/g, " ").trim();
    const effect = clean(item.lore.join(" ")).split("visible to apply the item! ")[1]?.split(" Right-click")[0];
    if (!ids.has(id) || item.internalname !== id || effect !== expected(id, stat, n)) throw Error(id + ": " + effect);
    lines.push([id, clean(item.displayname), stat, n].join("\t"));
}
await writeFile(new URL("../../features/items/src/main/resources/data/items/damage_pet_items.tsv", import.meta.url), lines.join("\n") + "\n");
