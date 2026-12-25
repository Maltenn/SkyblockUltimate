package io.github.maltenn.skyblockultimate.domain.guide;

import java.util.List;
import java.util.Map;

/**
 * Where in the game each pattern can be seen, for the recording guide. A key without an entry
 * gets a hint made from its first example (for menus: "Open the X menu"), so the guide is never
 * missing an item, only a nicer hint. Wording follows the wiki (docs/game); a hint that turns out
 * wrong is harmless, since the item ticks off by itself when the text is seen anywhere.
 */
final class Hints {
    record Hint(String area, String text, boolean optional) {
    }

    private static final Map<String, Hint> HINTS = Map.ofEntries(
            hint("actionbar.skill_xp", "Skills", "Earn skill XP and watch the action bar"),
            hint("sidebar.copper", "Garden", "Stand in the Garden: Brass shows in the sidebar"),
            hint("sidebar.motes", "The Rift", "Enter the Rift: Motes show in the sidebar"),
            hint("sidebar.north_stars", "Jerry's Workshop", "Visit Jerry's Workshop (Season of Jerry): North Stars in the sidebar"),
            optional("sidebar.profile_mode", "Any island", "Only on an Ironman, Stranded or Bingo profile; skip otherwise"),
            optional("sidebar.objective", "Any island", "Shows while a quest objective is active (the Rift, early-game quests)"),
            optional("lore.chocolate_factory.next_rate", "Menus", "Open /cf with an employee or Coach upgrade available"),
            optional("lore.chocolate_factory.prestige_needs", "Menus", "Open /cf before reaching max prestige"),
            optional("menu.witches_stew", "Hub", "Year of the Witch only: open the Witches Stew menu"),
            optional("lore.witches_stew.requires", "Hub", "Year of the Witch only: open the Witches Stew menu with a stew not eaten yet"),
            optional("lore.witches_stew.item", "Hub", "Year of the Witch only: open the Witches Stew menu with a stew not eaten yet"),
            optional("lore.witches_stew.eaten", "Hub", "Year of the Witch only: open the Witches Stew menu with an eaten stew"),
            optional("lore.witches_stew.ready", "Hub", "Year of the Witch only: open the Witches Stew menu with the ingredients for a stew"),
            optional("menu.coral_fish", "Galatea", "Talk to Coral and open her Fish Family menu"),
            optional("lore.coral_fish.shown", "Galatea", "Open Coral's Fish Family menu"),
            optional("lore.coral_fish.name", "Galatea", "Open Coral's Fish Family menu"),
            optional("menu.island_npcs", "Your island", "Stranded profile only: open Island NPCs"),
            optional("lore.island_npcs.location", "Your island", "Stranded profile only: open Island NPCs with an NPC already placed"),
            optional("lore.island_npcs.set", "Your island", "Stranded profile only: open Island NPCs with an NPC not placed yet"),
            optional("lore.island_npcs.spawn", "Your island", "Stranded profile only: open Island NPCs with an NPC not placed yet"),
            hint("menu.minion", "Your island", "Right-click one of your minions"),
            hint("menu.auction_house", "Hub", "Type /ah (or talk to an Auction Master)"),
            hint("menu.auctions_browser", "Hub", "In the Auction House, click Auctions Browser"),
            hint("menu.community_shop", "Hub", "Talk to Elizabeth in the Hub, or SkyBlock Menu > Booster Cookie > Community Shop"),
            hint("menu.hub_selector", "Hub", "Open the Hub Selector (an NPC or item near the Hub's spawn)"),
            hint("menu.slayer", "Hub", "Talk to Maddox the Slayer in the Hub's tavern, or use the Batphone"),
            hint("menu.slayer_rng", "Hub", "In the Slayer menu, open an RNG Meter"),
            hint("menu.pets", "Menus", "Type /pets"),
            hint("menu.wardrobe", "Menus", "Open Armor Sets via /wardrobe"),
            hint("menu.accessory_bag", "Menus", "Type /accessories (or SkyBlock Menu > Accessory Bag)"),
            hint("menu.your_bags", "Menus", "Type /bags"),
            hint("menu.thaumaturgy", "Menus", "Talk to Maxwell in the Hub"),
            hint("menu.stats_tuning", "Menus", "In Maxwell's menu, click Stats Tuning"),
            hint("menu.equipment_and_stats", "Menus", "Open Equipment Sets via /equipment"),
            hint("menu.museum", "Hub", "Talk to the Curator at the Museum in the Hub, then open Your Museum"),
            hint("menu.enchant_item", "Your island", "Right-click an Enchanting Table"),
            hint("menu.anvil", "Your island", "Right-click an Anvil"),
            hint("menu.brewing_stand", "Your island", "Open a Brewing Stand, start a brew and keep it open until it ends"),
            optional("menu.croesus", "Dungeon Hub", "Talk to Croesus in the Dungeon Hub (needs a finished dungeon run)"),
            hint("menu.party_finder", "Dungeon Hub", "Open the Party Finder board in the Dungeon Hub"),
            optional("menu.contacts", "Menus", "Use your Abiphone item to open the device menu"),
            hint("menu.composter", "Garden", "Right-click the Composter in the Garden"),
            hint("menu.composter_upgrades", "Garden", "Right-click the Composter in the Garden, then Composter Upgrades"),
            hint("menu.heart_of_the_forest", "Menus", "Type /hotf"),
            optional("menu.melody", "The Park", "Talk to Melody on Melody's Plateau"),
            optional("menu.harp", "The Park", "Start a song at Melody's harp"),
            hint("menu.loadouts", "Menus", "Open Loadouts from the wardrobe"),
            hint("menu.catacombs_profile", "Dungeon Hub", "Talk to Mort, open Catacombs Profile, hover floors you finished"),
            hint("menu.commission_milestones", "Dwarven Mines", "In the Commissions menu, open Commission Milestones"),
            hint("menu.xp_task", "Menus", "SkyBlock Leveling > Ways to Level Up > Slaying Tasks > Defeat Slayers"),
            hint("lore.progress.task_open", "Menus", "On that page, have a step you have not done yet"),
            optional("lore.progress.boss_none", "Menus", "Open Boss Collections with a boss you never killed"),
            hint("menu.crafted_minions", "Menus", "Open Collections, then Crafted Minions"),
            hint("menu.confirm", "Menus", "Any confirmation screen, for example buying something that asks to confirm"));

    private Hints() {
    }

    static Hint of(String key, List<String> examples) {
        if (key.startsWith("fame.projects.")) {
            return new Hint("Hub", "Open an active City Project at Elizabeth in the Community Center", true);
        }
        Hint hint = HINTS.get(key);
        if (hint != null) {
            return hint;
        }
        String example = examples.isEmpty() ? key : examples.get(0);
        if (key.startsWith("menu.")) {
            return new Hint("Menus", "Open the \"" + example + "\" menu", false);
        }
        if (key.startsWith("sidebar.")) {
            return new Hint("Sidebar", "Be somewhere the sidebar shows \"" + example + "\"", false);
        }
        if (key.startsWith("tab.")) {
            return new Hint("Tab list", "Be somewhere the tab list shows \"" + example + "\"", false);
        }
        return new Hint("Chat", "Make the chat message \"" + example + "\" appear", false);
    }

    private static Map.Entry<String, Hint> hint(String key, String area, String text) {
        return Map.entry(key, new Hint(area, text, false));
    }

    private static Map.Entry<String, Hint> optional(String key, String area, String text) {
        return Map.entry(key, new Hint(area, text, true));
    }
}
