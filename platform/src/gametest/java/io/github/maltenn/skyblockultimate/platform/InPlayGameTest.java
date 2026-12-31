package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.CardFlow;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ActionBarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Each activity as somebody far into the game plays it, with everything a new install has on (docs/quiet-screen.md): mobs
 * with Hypixel's name tags, the sidebar, tab list, chat and line above the hotbar at once. Cards, pop-ups, marks and chat
 * are tested one by one elsewhere; here is the sum. {@code -Dsbu.scene=garden,kuudra} plays only those.
 */
final class InPlayGameTest {
    /** Who really is mayor, while a scene has its own. */
    private Optional<Election.Snapshot> elected;
    private static final String BAR = "§c4,210/4,210❤     §a1,180§a❈ Defense     §b1,890/1,890✎ Mana";

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final List<String> said = new ArrayList<>();
    private int x, y, z;
    private int server;

    InPlayGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        int gui = context.computeOnClient(c -> c.options.guiScale().get());
        String preset = context.computeOnClient(c -> mod.kernel().presets().global());
        Map<String, Runnable> scenes = new java.util.LinkedHashMap<>();
        scenes.put("hub", this::hub);
        // Early: what others share in chat stays marked for three minutes, also over a new login.
        scenes.put("login", this::login);
        scenes.put("revenant", this::revenant);
        scenes.put("zealots", this::zealots);
        scenes.put("voidgloom", this::voidgloom);
        scenes.put("dungeon", this::dungeon);
        scenes.put("tunnels", this::tunnels);
        scenes.put("hollows", this::hollows);
        // Before the trees: who chops them sees no critters any more.
        scenes.put("critters", this::critters);
        scenes.put("galatea", this::galatea);
        scenes.put("garden", this::garden);
        scenes.put("bayou", this::bayou);
        scenes.put("isle", this::isle);
        scenes.put("kuudra", this::kuudra);
        scenes.put("burrows", this::burrows);
        scenes.put("diana", this::diana);
        scenes.put("hives", this::hives);
        scenes.put("rift", this::rift);
        scenes.put("den", this::den);
        scenes.put("park", this::park);
        scenes.put("island", this::island);
        scenes.put("commissions", this::commissions);
        scenes.put("mineshaft", this::mineshaft);
        scenes.put("goldor", this::goldor);
        scenes.put("blaze", this::blaze);
        scenes.put("lava", this::lava);
        scenes.put("festival", this::festival);
        scenes.put("workshop", this::workshop);
        scenes.put("safari", this::safari);
        scenes.put("atoll", this::atoll);
        scenes.put("typing", this::typing);
        String only = System.getProperty("sbu.scene");
        if ("trees".equals(only)) scenes.put("trees", this::trees);
        // Pictures of SkyBlock's menus with what a new install adds to them, asked for by name: -Dsbu.scene=menus.
        if ("menus".equals(only)) scenes.put("menus", () -> {
            run("gamemode survival @a");
            new CritiquePanels(context, mod, world, "overhaul", context::takeScreenshot).run();
        });
        try {
            WorldShapeRenderer.drawAnywhere = true;
            context.runOnClient(c -> {
                SbuClientGameTest.resetLayout(mod);
                Looks.choose(mod.kernel().settings(), System.getProperty("sbu.look", "overhaul"));
                mod.kernel().presets().pick("everything");
                mod.hud().runtime().preview(Set.of());
                c.options.guiScale().set(Integer.getInteger("sbu.scale", 3));
                c.resizeGui();
                mod.services().alerts().log().listen(e -> said.add(e.kind() + " " + e.feature() + ": " + e.text()));
            });
            run("time set noon");
            run("gamerule doMobSpawning false");
            run("gamerule spawn_mobs false");
            scenes.forEach((name, play) -> {
                if (only == null || Arrays.asList(only.split(",")).contains(name)) {
                    said.clear();
                    play.run();
                }
            });
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            if (elected != null) elect(elected);
            run("kill @e[tag=sbu_play]");
            run("clear @a");
            context.runOnClient(c -> {
                SbuClientGameTest.resetLayout(mod);
                mod.kernel().presets().pick(preset);
                c.gui.hud.getChat().clearMessages(false);
                c.options.guiScale().set(gui);
                c.resizeGui();
            });
        }
    }

    // --- the scenes -------------------------------------------------------------------------------------------------

    private void hub() {
        go("hub", "Hub", -3, 70, -70, "grass_block", 0, 5);
        board("§bVillage", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Hub", " Server: mini13DV", " Gems: 298", " Fairy Souls: 81/81", "", profile(), "", "Skills: Farming 50: 40%");
        for (int i = 0; i < 5; i++) mob("villager", List.of("Banker", "Bazaar", "Auction Master", "Maddox", "Elizabeth").get(i), i * 3 - 6, 9, 2.1);
        chat("§9§lPARTY FINDER §r§7is open", "§7[§a120§7] §b[MVP§c+§b] Papaya§f: wts hyperion cheap /ah",
                "§aWelcome to §6Hypixel SkyBlock§a!", "§7[§a88§7] §7Melon: anyone doing f7");
        settle(60);
        look("hub", 0, 2);
    }

    private void revenant() {
        go("hub", "Hub", -95, 72, -120, "podzol", 0, 8);
        hold("diamond_sword", "HYPERION", "Heroic Hyperion", "LEGENDARY DUNGEON SWORD");
        board("§cGraveyard", "§fPurse: §612,480,221", "§fBits: §b1,200", "    ", "§fSlayer Quest", "§4Revenant Horror IV", " §7(§e1,240§7/§c1,440§7) Kills");
        tab("Area: Hub", " Server: mini13DV", "", profile(), "", "Skills: Combat 60: MAX", "", "Slayer: ", " Rev 9: 1.2M/∞");
        chat("§5§lSLAYER QUEST STARTED!", "   §5§l» §7Slay §c1,440 Combat XP §7worth of Zombies§7.");
        for (int i = 0; i < 9; i++) mob("husk", "§8[§7Lv30§8] §2✿ §cCrypt Ghoul §a2,000§f/§a2,000§c❤", i % 3 * 4 - 4, 6 + i / 3 * 3, 2.2);
        settle(60);
        look("revenant-before", 2, 2);
        board("§cGraveyard", "§fPurse: §612,480,221", "§fBits: §b1,200", "    ", "§fSlayer Quest", "§4Revenant Horror IV", "§eSlay the boss!");
        mob("husk", "§4☠ §cRevenant Horror §e1.5M§c❤", 1, 5, 2.4);
        tag("§eSpawned by: §bPlayer0", 1, 5, 2.15);
        tag("§c02:41", 1, 5, 2.65);
        mob("husk", "§4☠ §cRevenant Horror §a1.5M§c❤", 7, 10, 2.4);
        tag("§eSpawned by: §bStranger", 7, 10, 2.15);
        mob("husk", "§c☠ §4Deformed Revenant §a360k§c❤", -4, 5, 2.2);
        settle(60);
        look("revenant-boss", 2, 2);
        chat("  §a§lNICE! SLAYER BOSS SLAIN!", "   §5§l» §7Talk to Maddox to claim your Zombie Slayer XP!",
                "§6§lRARE DROP! §9Revenant Catalyst §b(+212% ✯ Magic Find)");
        board("§cGraveyard", "§fPurse: §612,480,221", "§fBits: §b1,200", "    ", "§fSlayer Quest", "§4Revenant Horror IV", "§aBoss slain!");
        settle(20);
        look("revenant-slain", 2, 1);
    }

    private void zealots() {
        go("combat_3", "The End", -640, 9, -280, "end_stone", 0, 8);
        hold("diamond_sword", "HYPERION", "Heroic Hyperion", "LEGENDARY DUNGEON SWORD");
        board("§5Dragon's Nest", "§fPurse: §612,480,221", "§fBits: §b1,200", "    ", "§fDragon HP: §a8,201,220 §c❤", "§fYour Damage: §c1,204,221.5");
        tab("Area: The End", " Server: mini20A", " Protector: Resting", "", profile(), "", "Dragon: (2)", " Type: Old");
        for (int i = 0; i < 9; i++) mob("enderman", "§8[§7Lv55§8] §d⊙ §cZealot §a13,000§f/§a13,000§c❤", i % 3 * 5 - 5, 7 + i / 3 * 3, 3.1);
        chat("§5☬ §r§dYou placed a Summoning Eye! §r§7(§r§e2§r§7/§r§a8§r§7)", "§5☬ §r§d§lThe §r§5§c§lOld Dragon§r§d§l has spawned!",
                "§6§lRARE DROP! §9Summoning Eye §b(+212% ✯ Magic Find)");
        settle(60);
        look("zealots", 2, 2);
    }

    private void voidgloom() {
        go("combat_3", "The End", -590, 5, -230, "end_stone", 0, 8);
        hold("diamond_sword", "ATOMSPLIT_KATANA", "Atomsplit Katana", "LEGENDARY SWORD");
        board("§5Void Sepulture", "§fPurse: §612,480,221", "    ", "§fSlayer Quest", "§5Voidgloom Seraph IV", "§eSlay the boss!");
        tab("Area: The End", " Server: mini20A", "", profile());
        chat("§5§lSLAYER QUEST STARTED!", "   §5§l» §7Slay §c22,000 Combat XP §7worth of Endermen§7.");
        mob("enderman", "§4☠ §bVoidgloom Seraph §f§l97 Hits", 0, 5, 3.2);
        tag("§eSpawned by: §bPlayer0", 0, 5, 2.95);
        tag("§c02:41", 0, 5, 3.45);
        for (int i = 0; i < 6; i++) mob("enderman", "§8[§7Lv85§8] §d⊙ §cVoidling Extremist §a8M§f/§a8M§c❤", i % 3 * 5 - 5, 10 + i / 3 * 3, 3.1);
        settle(60);
        look("voidgloom", 2, 2);
    }

    private void dungeon() {
        go("dungeon", "The Catacombs (F7)", -185, 70, -185, "stone_bricks", 0, 5);
        hold("diamond_sword", "HYPERION", "Heroic Hyperion", "LEGENDARY DUNGEON SWORD");
        run("item replace entity @a hotbar.8 with filled_map[custom_name=\"Magical Map\"]");
        raw(List.of("§712/29/26 §8m1A 822,-168", "  ", " Early Winter 31st", " §77:50am", " §7⏣ §cThe Catacombs §7(F7)", "§fKeys: §c■ §c✗ §8■ §a1x",
                "§fTime Elapsed: §a05m 33s", "§fCleared: §640% §8(70)", "          ", "§e[M] §bAsh §a24,180§c❤", "§e[T] §bBay §a31,000§c❤", "§e[H] §bOak §e9,100§c❤",
                "§e[A] §bElm §a18,000§c❤", "§ewww.hypixel.net"));
        dungeonTab();
        say("§e[NPC] §bMort§f: §rHere, I found this map when I first entered the dungeon.");
        for (int i = 0; i < 8; i++) mob(i % 2 == 0 ? "husk" : "wither_skeleton", "§6✯ §c" + (i % 2 == 0 ? "Zombie Commander" : "Skeleton Master") + " §a4.2M§c❤", i % 4 * 3 - 4, 6 + i / 4 * 4, 2.2);
        chat("§a§lBUFF! §fYou found a §r§dBlessing of Power II§r§f!", "§e[SKULL] Wither Skull§f: Ah well.", "§cThe §r§c§lBLOOD DOOR§r§c has been opened!",
                "§6§lRARE DROP! §9Spirit Leap", "§9Party §8> §b[MVP] Ash§f: blood done", "§aMage Milestone §r§e❸§r§a: You have dealt §r§c1,204,000§r§a Total Damage so far! §r§a5m 30s");
        settle(80);
        look("dungeon", 2, 2);
    }

    private void tunnels() {
        go("mining_3", "Dwarven Mines", 5, 128, 308, "packed_ice", 0, 8);
        hold("prismarine_shard", "DIVAN_DRILL", "Auspicious Divan's Drill", "MYTHIC DRILL");
        board("§bGlacite Tunnels", "§fPurse: §612,480,221", "§fBits: §b1,200", "§fCold: §b-12❄", "    ", "§fEvent: §eGoblin Raid");
        tab("Area: Dwarven Mines", " Server: mini20A", "", profile(), "", "Commissions:", " Peridot Gemstone Collector: 10%", " Glacite Collector: 34%",
                " Mineshaft Explorer: 0%", " Umber Collector: DONE", "", "Powders:", " Mithril: 1,234,567", " Gemstone: 812,345", " Glacite: 40,000", "",
                "Forges:", " 1) Refined Mithril: 2h 12m", " 2) Ready!", "", "Pickaxe Ability:", " Pickobulus: 32s");
        run("fill 1 128 316 9 133 318 lime_stained_glass");
        for (int i = 0; i < 4; i++) mob("husk", "§8[§7Lv100§8] §cGlacite Bowman §a2M§f/§a2M§c❤", i * 4 - 6, 7, 2.2);
        chat("§a§lPEROXIDE! §7something", "§5§lPRISTINE! §fYou found §a❈ Flawed Peridot Gemstone §8x24§f!", "§aYou received §f+1,204 §2᠅ Mithril Powder§a.",
                "§a§lUmber Collector §r§eCommission Complete! Visit the King §r§eto claim your rewards!", "§cYour Pickobulus is on cooldown for 32s.");
        settle(100);
        look("tunnels", 2, 2);
    }

    private void hollows() {
        go("crystal_hollows", "Crystal Hollows", 400, 80, 420, "stone", 0, 8);
        hold("prismarine_shard", "DIVAN_DRILL", "Auspicious Divan's Drill", "MYTHIC DRILL");
        board("§5Jungle", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Crystal Hollows", " Server: mini20A", "", profile(), "", "Commissions:", " Jade Crystal Hunter: 0%", " Chest Looter: 33%", "",
                "Crystals:", " Jade: ✖ Not Found", " Amber: ✔ Placed", "", "Powders:", " Mithril: 1,234,567", " Gemstone: 812,345", "", "Pickaxe Ability:", " Pickobulus: Available");
        run("setblock 402 80 426 chest");
        chat("§aYou uncovered a treasure chest!", "§5§lPRISTINE! §fYou found §a☘ Flawed Jade Gemstone §8x24§f!", "§aYou received §f+1,204 §d᠅ Gemstone Powder§a.",
                "§7[§a88§7] §7Melon: 412 90 388 jungle temple");
        for (int i = 0; i < 4; i++) mob("slime", "§8[§7Lv5§8] §2Ⓨ §cSludge §a5,000§f/§a5,000§c❤", i * 4 - 6, 9, 1.6);
        settle(80);
        look("hollows", 2, 2);
    }

    private void galatea() {
        go("foraging_2", "Galatea", -650, 100, 20, "moss_block", 0, 5);
        hold("golden_axe", "FIG_AXE", "Moonlit Figstone Splitter", "LEGENDARY AXE");
        board("§2Murkwater Shallows", "§fPurse: §612,480,221", "§fBits: §b1,200", "§fForest Whispers: §3412,220");
        tab("Area: Galatea", " Server: mini20A", "", profile(), "", "Skills: Foraging 50: 12%", "", "Agatha's Contest", " Starts in: 12m", "", "Moonglade Beacon:", " Cooldown: 12m");
        for (int i = 0; i < 3; i++) run("fill " + (x - 5 + i * 5) + " " + y + " " + (z + 8) + " " + (x - 5 + i * 5) + " " + (y + 7) + " " + (z + 8) + " stripped_spruce_wood");
        context.runOnClient(c -> {
            for (int i = 0; i < 8; i++) event(new BlockMined("minecraft:stripped_spruce_wood", new Vec3(x - 5, y + i, z + 8), now()));
        });
        chat("§2§lTREE GIFT", " §aYou helped cut §f100% §aof the Fig Tree.", " §7+12,000 §3Forest Whispers", "§9[Sacks] §r§a+512 §r§eitems§r§e.§r§8 (Last 30s.)",
                "§6§lRARE DROP! §9Signal Enhancer");
        for (int i = 0; i < 4; i++) mob("frog", "§8[§7Lv10§8] §aMossybit", i * 4 - 6, 7, 1.2);
        settle(80);
        look("galatea", 2, 2);
    }

    /** Every critter of the island at once, some with Hypixel's own name over them. */
    private void critters() {
        go("foraging_2", "Galatea", -650, 100, 220, "moss_block", 0, 5);
        hold("lead", "ABYSMAL_LASSO", "Abysmal Lasso", "COMMON LASSO");
        board("§2Murkwater Shallows", "§fPurse: §612,480,221", "§fBits: §b1,200", "§fForest Whispers: §3412,220");
        tab("Area: Galatea", " Server: mini20A", "", profile(), "", "Skills: Hunting 20: 12%");
        mob("tadpole", "§8[§7Lv10§8] §aBirries", -5, 6, 1);
        run("summon shulker " + (x - 2) + ".5 " + y + " " + (z + 7) + ".5 {Tags:[\"sbu_play\"],NoAI:1b,Silent:1b,Color:13b}");
        run("summon shulker " + x + ".5 " + y + " " + (z + 11) + ".5 {Tags:[\"sbu_play\"],NoAI:1b,Silent:1b,Color:13b}");
        run("summon turtle " + (x + 3) + ".5 " + y + " " + (z + 7) + ".5 {Tags:[\"sbu_play\"],NoAI:1b,Silent:1b}");
        run("summon axolotl " + (x + 5) + ".5 " + y + " " + (z + 8) + ".5 {Tags:[\"sbu_play\"],NoAI:1b,Silent:1b}");
        settle(80);
        look("critters", 2, 2);
    }

    private void garden() {
        go("garden", "Garden", 40, 71, 40, "farmland", 0, 5);
        run("fill 30 71 43 50 71 56 wheat[age=7]");
        hold("diamond_hoe", "THEORETICAL_HOE_WHEAT_3", "Blessed Euclid's Wheat Hoe", "MYTHIC HOE");
        raw(List.of("12/29/26 §8m13DV", "  ", " Early Winter 31st", " §710:20am §e☀", " §7⏣ §aThe Garden", " §aPlot §7- §b4  §4ൠ§7 x3", "   ", "§fPurse: §612,480,221", "§fCopper: §c2,204",
                "     ", "§eJacob's Contest", " §fWheat §a12m0s", " §fCollected §e204,220", "       ", "§ewww.hypixel.net"));
        tab("Area: Garden", " Server: mini74K", " Copper: 2,204", "", profile(), "", "Visitors: (5)", " Jacob", " Lumber Jack", " Spaceman", " Queue Full!", "", "Pests:", " Alive: 3",
                " Plots: 4", " Cooldown: 2m", "", "Jacob's Contest: 12m left", " ☘ Wheat ◆ Top 5%", "  Collected: 204,220", "", "Crop Milestones:", " Wheat 45: 61.2%", "",
                "Composter:", " Organic Matter: 12k", " Fuel: 2k", " Time Left: 1h", "", "Skills: Farming 58: 40%");
        chat("§6§lGROSS! §7A §6ൠ Beetle Pest §7has appeared in §bPlot §7- §b4§7!", "§aLumber Jack §7has arrived on your §bGarden§7!",
                "§6§lRARE CROP! §fCropie §b(Armor Set Bonus)", "§eYou're farming too far away!");
        for (int i = 0; i < 3; i++) mob("silverfish", "§8[§7Lv1§8] §2ൠ §cBeetle §a250§f/§a250§c❤", i * 5 - 5, 9, 1.2);
        for (int i = 0; i < 40; i++) {
            int n = i;
            context.runOnClient(c -> event(new BlockMined("minecraft:wheat", new Vec3(35 + n % 10, 71, 43 + n / 10), now())));
            if (i % 8 == 0) run("title @a actionbar \"" + BAR.replace("§b1,890", "§3+12.4 Farming (40.2%)     §b1,890") + "\"");
            context.waitTicks(2);
        }
        settle(20);
        look("garden", 3, 3);
    }

    private void bayou() {
        go("fishing_1", "Backwater Bayou", -30, 74, -20, "mud", 0, 5);
        run("fill -40 73 -14 -20 73 0 water");
        hold("fishing_rod", "HELLFIRE_ROD", "Pitchin' Hellfire Rod", "MYTHIC FISHING ROD");
        board("§2Backwater Bayou", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Backwater Bayou", " Server: mini20A", "", profile(), "", "Skills: Fishing 50: 40%", "", "Trophy Fish");
        tag("§d§lHOTSPOT", -2, 11, 1.2);
        tag("§b+5☂ Fishing Speed", -2, 11, .9);
        for (int i = 0; i < 5; i++) mob("husk", "§8[§7Lv30§8] §9⚓ §cBayou Sludge §a90,000§f/§a90,000§c❤", i * 3 - 6, 5, 2.2);
        chat("§6§lGREAT CATCH! §r§bYou caught a §r§aGiant Rod§r§b!", "§e§lIt's a §r§aDouble Hook§r§e! Woot woot!", "§aA swampy mass of slime emerges, the Bayou Sludge!",
                "§aA long snout breaks the surface of the water. It's an Alligator!");
        mob("husk", "§8[§7Lv200§8] §9⚓ §cAlligator §a4M§f/§a4M§c❤", 0, 8, 2.4);
        settle(60);
        look("bayou", 2, 2);
    }

    private void lava() {
        go("crimson_isle", "Crimson Isle", -511, 84, -540, "netherrack", 0, 8);
        run("fill -521 83 -535 -501 83 -512 lava");
        hold("fishing_rod", "HELLFIRE_ROD", "Pitchin' Hellfire Rod", "MYTHIC FISHING ROD");
        board("§cBurning Desert", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Crimson Isle", " Server: mini74K", " Volcano: INACTIVE", "", profile(), "", "Skills: Fishing 50: 40%", "", "Trophy Fish:");
        chat("§6§lTROPHY FISH! §bYou caught a §fSulphur Skitter §8§lBRONZE§b!", "§aYou hear a faint Moo from the lava... A Moogma appears.",
                "§e§lIt's a §r§aDouble Hook§r§e! Woot woot!", "§aTaurus and his steed emerge.");
        for (int i = 0; i < 4; i++) mob("husk", "§8[§7Lv210§8] §4♨ §cMoogma §a750k§f/§a750k§c❤", i * 4 - 6, 7, 1.6);
        mob("wither_skeleton", "§8[§7Lv375§8] §4♨ §cTaurus §a3M§f/§a3M§c❤", 1, 11, 2.6);
        settle(80);
        look("lava", 2, 2);
    }

    private void workshop() {
        go("winter", "Jerry's Workshop", -4, 77, 20, "snow_block", 0, 8);
        hold("fishing_rod", "HELLFIRE_ROD", "Pitchin' Hellfire Rod", "MYTHIC FISHING ROD");
        board("§cJerry's Workshop", "§fPurse: §612,480,221", "  ", "§fWave §b3", "§fNext Wave: §a0:32", "§fYour Total Damage: §c13,804 §7(#12)",
                "§fYour Cube Damage: §c303", "§fMagma Cubes Left: §c41");
        tab("Area: Jerry's Workshop", " Server: mini13DV", " Island closes in: 28m", "", profile(), "", "Skills: Fishing 50: 40%");
        for (int i = 0; i < 6; i++) mob("magma_cube", "§8[§7Lv15§8] §cMagma Cube §a2,000§f/§a2,000§c❤", i % 3 * 4 - 4, 7 + i / 3 * 4, 1.4);
        chat("§c§lWOAH! §7[§aVIP§7] §aStranger §7summoned a §cReindrake §7from the depths!", "§aA snowman pops out of the water. He looks harmless.");
        settle(80);
        look("workshop", 1, 2);
    }

    private void safari() {
        go("safari", "Safari", -74, 66, -60, "snow_block", 0, 8);
        hold("lead", "ABYSMAL_LASSO", "Abysmal Lasso", "COMMON LASSO");
        board("§bIcy Biome", "§fPurse: §612,480,221", "§fBits: §b1,200", "§fCaptured Mobs: §a3");
        tab("Area: Safari", " Server: mini2B", "", profile(), "", "Skills: Hunting 20: 12%");
        mob("polar_bear", "§a\uE087 §aStrongarm", -4, 7, 1.6);
        mob("rabbit", "§a\uE087 §aWumpa", 0, 9, .8);
        mob("fox", "§a\uE087 §aTroodon", 5, 8, .9);
        mob("fox", "§a\uE087 §6§lSPARKLING §aNozzlenose", 3, 13, .9);
        chat("§a§lCAPTURE! §7You caught a §aStrongarm §7and gained a §aStrongarm Shard§7!", "§e[MOB] Hideyho§f: No peeking!");
        settle(80);
        look("safari", 2, 2);
    }

    private void atoll() {
        go("lotus_atoll", "Lotus Atoll", -20, 66, 20, "sandstone", 0, 8);
        run("fill -34 65 26 -6 65 44 water");
        hold("fishing_rod", "HELLFIRE_ROD", "Pitchin' Hellfire Rod", "MYTHIC FISHING ROD");
        board("§bLotus Atoll", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Lotus Atoll", " Server: mini2C", "", profile(), "", "Skills: Fishing 50: 40%");
        for (int i = 0; i < 3; i++) {
            run("setblock " + (x - 4 + i * 4) + " " + y + " " + (z + 8) + " lily_pad");
            mob("frog", "§8[§7Lv10§8] §aLotum", i * 4 - 4, 8, .7);
        }
        chat("§6§lGREAT CATCH! §r§bYou caught a §r§aGiant Rod§r§b!");
        settle(80);
        look("atoll", 2, 2);
    }

    private void festival() {
        go("hub", "Hub", -40, 70, -10, "grass_block", 0, 5);
        hold("diamond_sword", "HYPERION", "Heroic Hyperion", "LEGENDARY DUNGEON SWORD");
        board("§bVillage", "§fPurse: §612,480,221", "§fBits: §b1,200", "  ", "§6Spooky Festival§f 50:54", "§7Your Candy: ", "§a12 Green§7, §53 Purple §7(§627 §7pts.)");
        tab("Area: Hub", " Server: mini13DV", "", profile(), "", "Skills: Combat 60: MAX", "", "Event: Spooky Festival", " Ends In: 50m");
        for (int i = 0; i < 6; i++) mob("husk", "§8[§7Lv50§8] §cTrick or Treater §a1,000§f/§a1,000§c❤", i % 3 * 4 - 4, 7 + i / 3 * 4, 2.2);
        run("setblock " + (x + 3) + " " + y + " " + (z + 5) + " chest");
        chat("§6§lSPOOKY! §7A §6Trick or Treat Chest §7has appeared!", "§a§lPARTY! §7A §aParty Chest §7has appeared!");
        settle(80);
        look("festival", 2, 2);
    }

    private void isle() {
        go("crimson_isle", "Crimson Isle", -411, 79, -440, "netherrack", 0, 8);
        hold("diamond_sword", "HYPERION", "Heroic Hyperion", "LEGENDARY DUNGEON SWORD");
        board("§cStronghold", "§fPurse: §612,480,221", "§fBits: §b1,200", "    ", "§fSlayer Quest", "§5Inferno Demonlord II", " §7(§e1,240§7/§c5,000§7) Combat XP");
        tab("Area: Crimson Isle", " Server: mini74K", " Ashfall: in 28m", " Volcano: INACTIVE", "", profile(), "", "Faction Quests:", " ✖ Slugfish x1", " ✔ Force Rank A",
                " ✖ Bladesoul", "", "Mage Reputation:", " 3,000", "", "Trophy Fish:");
        for (int i = 0; i < 6; i++) mob("wither_skeleton", "§8[§7Lv70§8] §c♨ §cBlazing Golem §a4.5M§f/§a4.5M§c❤", i % 3 * 5 - 5, 8 + i / 3 * 3, 2.6);
        mob("wither_skeleton", "§8[§7Lv100§8] §4✯ §cVanquisher §a16M§f/§a16M§c❤", 2, 6, 2.8);
        chat("§a§lA §r§cVanquisher §r§a§lis spawning nearby!", "§6§lRARE DROP! §5Nether Star", "§7[§a88§7] §7Melon: vanq at stronghold");
        settle(80);
        look("isle", 2, 2);
    }

    private void kuudra() {
        go("kuudra", "Kuudra", -100, 79, -110, "blackstone", 0, 5);
        hold("bow", "TERMINATOR", "Precise Terminator", "MYTHIC DUNGEON BOW");
        raw(List.of("12/29/26 §8m13DV", "  ", " Early Winter 31st", " §710:20am", " §7⏣ §cKuudra's Hollow §8(T5)", "   ", "§fInstance: §a02m 12s", "§fTokens: §5240", "    ",
                "§fRescue supplies §7(2/6)", "§bAsh §a4,100§c❤", "§bBay §a5,200§c❤", "        ", "§ewww.hypixel.net"));
        tab("Party (4)", "[402] Player0", "[312] Ash", "[280] Bay", "[250] Oak");
        say("§e[NPC] §cElle§f: §rOkay adventurers, I will go and fish up Kuudra!");
        chat("§e[NPC] §cElle§f: §rARGH! All of the supplies fell into the lava! You need to retrieve them quickly!", "§bAsh §a§lrecovered one of Elle's supplies! §r§8(§r§e1§r§8/§r§e6§r§8)",
                "§bBay §a§lrecovered one of Elle's supplies! §r§8(§r§e2§r§8/§r§e6§r§8)");
        for (int i = 0; i < 5; i++) mob("blaze", "§8[§7Lv400§8] §cKuudra Follower §a9M§f/§a9M§c❤", i * 4 - 8, 9, 2.2);
        for (int i = 0; i < 3; i++) tag(i == 0 ? "§a§l✓ SUPPLIES RECEIVED ✓" : "§b§lBRING SUPPLY CHEST HERE", i * 6 - 6, 14, 2);
        settle(80);
        look("kuudra", 2, 2);
    }

    /** Four burrows, as they show themselves: a puff every half second. */
    private void puffs() {
        for (int puff = 0; puff < 2; puff++) {
            context.runOnClient(c -> {
                for (int n = 0; n < 4; n++) for (int k = -2; k <= 2; k++) {
                    Vec3 at = new Vec3(x - 9 + n * 6 + k * .18 + .5, y + .1, z + 9 + n % 2 * 6 + .5);
                    event(new ParticleSeen("minecraft:enchant", at, now()));
                    event(new ParticleSeen(List.of("minecraft:enchanted_hit", "minecraft:crit", "minecraft:dripping_lava", "minecraft:crit").get(n), at, now()));
                }
            });
            run("title @a actionbar \"" + BAR + "\"");
            context.waitTicks(11);
        }
    }

    /** Digging with nobody calling a rare mob: only then the burrows are marked. */
    private void burrows() {
        spade();
        chat("§eYou dug out a Griffin Burrow! §7(2/4)", "§6§lWow! §r§eYou dug out §r§625,000 coins§r§e!");
        for (int i = 0; i < 4; i++) puffs();
        SbuClientGameTest.clearToasts(context);
        look("burrows", 2, 4);
    }

    /** A round of hives, begun with a click on the first. */
    private void hives() {
        go("foraging_3", "Torrhus Canyon", -575, 100, 200, "red_sandstone", 0, 5);
        hold("golden_axe", "FIG_AXE", "Moonlit Figstone Splitter", "LEGENDARY AXE");
        board("§6Torrhus Canyon", "§fPurse: §612,480,221", "§fBits: §b1,200", "§fForest Whispers: §3412,220");
        tab("Area: Torrhus Canyon", " Server: mini20A", "", profile(), "", "Skills: Foraging 50: 12%");
        for (int i = 0; i < 2; i++) run("setblock " + (x + i * 8) + " " + (y + 1) + " " + (z + 8) + " bee_nest");
        tag("§aClick to loot!", 8, 8, 2.4);
        context.waitTicks(30);
        context.runOnClient(c -> event(new BlockUsed("minecraft:bee_nest", new Vec3(x, y + 1, z + 8), now())));
        chat("§eYou stick your hand into the honeyhive and feel around...");
        settle(80);
        look("hives", 2, 2);
    }

    /** Trees for longer than a minute, when the small profit card comes. Asked for by name: it takes that minute. */
    private void trees() {
        go("foraging_2", "Galatea", -650, 100, 20, "moss_block", 0, 5);
        hold("golden_axe", "FIG_AXE", "Moonlit Figstone Splitter", "LEGENDARY AXE");
        board("§2Murkwater Shallows", "§fPurse: §612,480,221", "§fBits: §b1,200", "§fForest Whispers: §3412,220");
        tab("Area: Galatea", " Server: mini20A", "", profile(), "", "Skills: Foraging 50: 12%");
        for (int i = 0; i < 16; i++) {
            int n = i;
            context.runOnClient(c -> {
                for (int k = 0; k < 6; k++) event(new BlockMined("minecraft:stripped_spruce_wood", new Vec3(x - 5, y + k, z + 8 + n), now()));
            });
            run("give @a stripped_spruce_wood[custom_data={id:\"FIG_LOG\"},custom_name=\"§fFig Log\"] 24");
            settle(80);
        }
        look("trees", 2, 2);
    }

    /** Diana is mayor, and the spade is in the hand. */
    private void spade() {
        go("hub", "Hub", 60, 72, 40, "grass_block", 0, 5);
        hold("golden_shovel", "ANCESTRAL_SPADE", "Deific Spade", "MYTHIC SPADE");
        board("§bWilderness", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Hub", " Server: mini13DV", "", profile(), "", "Mythological Ritual");
        elect(Optional.of(new Election.Snapshot("Diana", "diana", List.of(new Election.Perk("Mythological Ritual", "")),
                Optional.empty(), Election.Term.at(Instant.now()).year(), Instant.now(), List.of(), false)));
    }

    /** The mayor comes from Hypixel's own list, so who really rules today would decide what the test shows. */
    private void elect(Optional<Election.Snapshot> mayor) {
        context.runOnClient(c -> {
            var service = mod.kernel().services().get(Election.class);
            try {
                var shown = service.getClass().getDeclaredField("visible");
                shown.setAccessible(true);
                if (elected == null) elected = service.snapshot();
                shown.set(service, mayor);
            } catch (ReflectiveOperationException moved) {
                throw new IllegalStateException(moved);
            }
            event(new ElectionUpdated(mayor));
        });
        context.waitTicks(12);
    }

    private void diana() {
        spade();
        puffs();
        chat("§eYou dug out a Griffin Burrow! §7(2/4)", "§c§lUh oh! §r§eYou dug out a §r§2Minos Champion§r§e!", "§6§lRARE DROP! §9Griffin Feather",
                "§6§lWow! §r§eYou dug out §r§625,000 coins§r§e!", "§9Party §8> §b[MVP] Ash§f: x: 78, y: 72, z: 90 | Minos Inquisitor spawned!");
        mob("iron_golem", "§8[§7Lv225§8] §2✿ §c§2Minos Champion §a12M§f/§a12M§c❤", 1, 6, 3);
        settle(80);
        look("diana", 2, 2);
    }

    private void rift() {
        go("rift", "The Rift", -44, 122, 69, "mycelium", 0, 5);
        hold("golden_shovel", "FARMING_WAND", "Leeching Wand", "UNCOMMON WAND");
        raw(List.of("12/29/26 §8m13DV", "  ", "§5§lRift Dimension", " §710:20am", " §5ф §aWyld Woods", "   ", "§fMotes: §d137,242", "    ", "§ewww.hypixel.net"));
        tab("Area: The Rift", " Server: mini20A", "", "Profile: Papaya", "", "Good to know:", " Enigma Souls: 12/52", "", "Shen:");
        for (int i = 0; i < 4; i++) mob("silverfish", "§8[§7Lv20§8] §cLeech Swarm §a12❤", i * 4 - 6, 7, 1);
        run("title @a actionbar \"§e12m41s§aф Left     §b22/100✎ Mana\"");
        chat("§5§lORB! §dPicked up §5+10 Motes§d!", "§6§lRARE DROP! §9Caducous Stem");
        settle(60);
        look("rift", 2, 2);
    }

    private void den() {
        go("combat_1", "Spider's Den", -237, 90, -239, "gravel", 0, 5);
        hold("diamond_sword", "HYPERION", "Heroic Hyperion", "LEGENDARY DUNGEON SWORD");
        board("§4Spider Mound", "§fPurse: §612,480,221", "§fBits: §b1,200", "    ", "§fSlayer Quest", "§5Tarantula Broodfather IV", "§eSlay the boss!");
        tab("Area: Spider's Den", " Server: mini5C", " Broodmother: Slain", " Rain: 12m", "", profile());
        for (int i = 0; i < 8; i++) mob("spider", "§8[§7Lv42§8] §4✿ §cSplitter Spider §a4,500§f/§a4,500§c❤", i % 4 * 4 - 6, 7 + i / 4 * 4, 1.2);
        mob("spider", "§5☠ §cTarantula Broodfather §e1.2M§c❤", 1, 5, 1.6);
        tag("§eSpawned by: §bPlayer0", 1, 5, 1.35);
        chat("§5§lSLAYER QUEST STARTED!", "§6§lRARE DROP! §9Toxic Arrow Poison §b(+212% ✯ Magic Find)");
        settle(60);
        look("den", 2, 2);
    }

    private void park() {
        go("foraging_1", "The Park", -360, 92, -10, "podzol", 0, 5);
        hold("golden_axe", "TREECAPITATOR_AXE", "Toil Treecapitator", "EPIC AXE");
        board("§aDark Thicket", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: The Park", " Server: mini20A", " Rain: 12m", "", profile(), "", "Skills: Foraging 40: 12%");
        for (int i = 0; i < 3; i++) run("fill " + (x - 5 + i * 5) + " " + y + " " + (z + 8) + " " + (x - 5 + i * 5) + " " + (y + 7) + " " + (z + 8) + " dark_oak_log");
        context.runOnClient(c -> {
            for (int i = 0; i < 8; i++) event(new BlockMined("minecraft:dark_oak_log", new Vec3(x - 5, y + i, z + 8), now()));
        });
        chat("§9[Sacks] §r§a+512 §r§eitems§r§e.§r§8 (Last 30s.)", "§7[§a88§7] §7Melon: any party for spirits");
        for (int i = 0; i < 3; i++) mob("wolf", "§8[§7Lv55§8] §2✿ §cPack Spirit §a6,000§f/§a6,000§c❤", i * 4 - 4, 7, 1.2);
        settle(80);
        look("park", 2, 2);
    }

    /** Back in the game with things that wait: what comes in the first seconds, and what is left of it after half a minute. */
    private void login() {
        go("mining_3", "Dwarven Mines", 200, 149, -68, "stone", 0, 5);
        tab("Area: Dwarven Mines", " Server: mini20A", "", profile(), "", "Forges:", " 1) Refined Diamond: Ready!", " 2) Refined Diamond: Ready!", " 3) EMPTY",
                "", "Commissions:", " Mithril Miner: DONE", " Titanium Miner: 20%");
        settle(40);
        context.runOnClient(c -> {
            // As after a night away.
            mod.services().trackers().tracker(Id.of("everyday.waiting")).setLabel("seen", Long.toString(System.currentTimeMillis() / 1000 - 36_000));
            accept(new Facts.Connection(false));
            accept(new Facts.Connection(true));
        });
        context.waitTicks(20);
        said.clear();
        go("hub", "Hub", -3, 70, -70, "grass_block", 0, 5);
        board("§bVillage", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Hub", " Server: mini74K", "", profile(), "", "Skills: Farming 50: 40%", "", "Event: Spooky Festival", " Starts In: 40m", "", "Party: No party");
        chat("§aYou are playing on profile: §ePapaya", "§eYou have §r§a5 items §r§estashed away!",
                "§6[Auction] §eWren §bbought §aHyperion §bfor §6912,000,000 coins §6§lCLICK", "§6[Bazaar] §r§7Your §r§aSell Offer §r§7for §r§a71,680§r§7x §r§9Enchanted Diamond §r§7was filled!");
        settle(60);
        look("login", 2, 0);
        settle(120);
        look("login-later", 2, 0);
        settle(500);
        look("login-over", 1, 0);
    }

    private void island() {
        go("dynamic", "Private Island", 7, 100, 7, "grass_block", 0, 5);
        board("§aYour Island", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Private Island", " Server: mini20A", " Crystals: 4", " Minions: 25/25", "", profile(), "", "Skills: Farming 50: 40%", "",
                "Bank: 412M", " Interest: 12h");
        for (int i = 0; i < 6; i++) run("setblock " + (x - 5 + i * 2) + " " + y + " " + (z + 6) + " chest");
        chat("§eYou have §r§a5 items §r§estashed away!", "§7[§a88§7] §7Melon: visit me");
        settle(80);
        look("island", 1, 1);
    }

    private void commissions() {
        go("mining_3", "Dwarven Mines", 60, 197, -90, "light_blue_wool", 0, 8);
        hold("prismarine_shard", "DIVAN_DRILL", "Auspicious Divan's Drill", "MYTHIC DRILL");
        board("§3Upper Mines", "§fPurse: §612,480,221", "§fBits: §b1,200");
        tab("Area: Dwarven Mines", " Server: mini20A", "", profile(), "", "Commissions:", " Upper Mines Mithril: 40%", " Goblin Slayer: 12%",
                " Lava Springs Titanium: 0%", " Mithril Miner: DONE", "", "Powders:", " Mithril: 1,234,567", " Gemstone: 812,345", " Glacite: 40,000", "",
                "Forges:", " 1) Refined Mithril: 2h 12m", " 2) Ready!", "", "Pickaxe Ability:", " Pickobulus: Available");
        for (int i = 0; i < 4; i++) mob("husk", "§8[§7Lv25§8] §cGoblin §a800§f/§a800§c❤", i * 4 - 6, 7, 2.2);
        chat("§a§lMithril Miner §r§eCommission Complete! Visit the King §r§eto claim your rewards!", "§aYou received §f+1,204 §2᠅ Mithril Powder§a.",
                "§a§lPickobulus §r§ais now available!");
        settle(80);
        look("commissions", 2, 2);
    }

    private void mineshaft() {
        go("mineshaft", "Mineshaft", -190, 10, -160, "packed_ice", 0, 8);
        hold("prismarine_shard", "DIVAN_DRILL", "Auspicious Divan's Drill", "MYTHIC DRILL");
        board("§bGlacite Mineshafts", "§fPurse: §612,480,221", "§fCold: §b-32❄");
        tab("Area: Mineshaft", " Server: mini20A", "", profile(), "", "Frozen Corpses:", " Lapis: NOT LOOTED", " Umber: NOT LOOTED", " Tungsten: LOOTED", "",
                "Commissions:", " Corpse Looter: 50%", " Glacite Collector: 34%", "", "Pickaxe Ability:", " Pickobulus: 32s");
        run("fill " + (x + 2) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + (y + 3) + " " + (z + 9) + " magenta_stained_glass");
        run("summon armor_stand " + (x - 3) + ".5 " + y + " " + (z + 6) + ".5 {Tags:[\"sbu_play\"],NoGravity:1b,ShowArms:1b,equipment:{head:{id:\"minecraft:sea_lantern\"},chest:{id:\"minecraft:leather_chestplate\"}}}");
        chat("§5§lPRISTINE! §fYou found §a❈ Flawed Peridot Gemstone §8x24§f!", "§aYou received §f+204 §b᠅ Glacite Powder§a.");
        settle(100);
        look("mineshaft", 2, 2);
    }

    private void dungeonTab() {
        context.runOnClient(c -> accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, texts("         Party (5)",
                "[402] Player0 ☘ (Berserk XX)", "[312] Ash ♲ (Mage XLII)", "[280] Bay (Tank XL)", "[250] Oak (Healer XXX)", "[260] Elm (Archer XXXI)", "",
                "       Player Stats", "Downed: NONE", " Time: N/A", " Revive: N/A", "", "Team Deaths: 0", " Your Milestone: ☠❻", "", "Discoveries: 3", " Secrets Found: 2",
                " Crypts: 1", "", "       Dungeon Stats", "Dungeon: Catacombs", " Opened Rooms: 15", " Completed Rooms: 12", " Secrets Found: 41.1%",
                " Time: 05m 33s", "", "Puzzles: (3)", " ???: [✦]", " Quiz: [✔]", " Tic Tac Toe: [✦]"))));
    }

    private void goldor() {
        go("dungeon", "The Catacombs (F7)", 100, 115, 60, "deepslate_tiles", 0, 5);
        hold("bow", "TERMINATOR", "Precise Terminator", "MYTHIC DUNGEON BOW");
        raw(List.of("§712/29/26 §8m1A Goldor", "  ", " Early Winter 31st", " §77:50am", " §7⏣ §cThe Catacombs §7(F7)", "§fTime Elapsed: §a08m 33s", "§fCleared: §6100% §8(300)",
                "          ", "§e[M] §bAsh §a24,180§c❤", "§e[T] §bBay §a31,000§c❤", "§e[H] §bOak §e9,100§c❤", "§e[A] §bElm §a18,000§c❤", "§ewww.hypixel.net"));
        dungeonTab();
        say("§aArcher Milestone §r§e❻§r§a: You have dealt §r§c9,204,000§r§a Total Damage so far! §r§a8m 10s");
        for (String line : List.of("§4[BOSS] Maxor§r§c: §r§cWELL! WELL! WELL! LOOK WHO'S HERE!", "§4[BOSS] Storm§r§c: §r§cPathetic Maxor, just like expected.",
                "§4[BOSS] Storm§r§c: §r§cI should have known that I stood no chance.", "§4[BOSS] Goldor§r§c: §r§cWho dares trespass into my domain?")) {
            say(line);
            context.waitTicks(30);
        }
        for (int i = 0; i < 3; i++) {
            tag(i < 2 ? "§cInactive Terminal" : "§cNot Activated", i * 5 - 5, 8, 2);
        }
        chat("§bAsh§r§a activated a terminal! (§r§c1§r§a/7)", "§bElm§r§a completed a device! (§r§c2§r§a/7)", "§9Party §8> §b[MVP] Ash§f: 3 done");
        settle(60);
        // Next, score and the hit countdown: the fight needs all three, the last two in one panel.
        look("goldor", 3, 2);
    }

    private void blaze() {
        go("crimson_isle", "Crimson Isle", -480, 100, -900, "netherrack", 0, 8);
        hold("diamond_sword", "HEARTMAW_DAGGER", "Heroic Mawdredge Dagger", "LEGENDARY SWORD");
        board("§cSmoldering Tomb", "§fPurse: §612,480,221", "    ", "§fSlayer Quest", "§5Inferno Demonlord IV", "§eSlay the boss!");
        tab("Area: Crimson Isle", " Server: mini74K", "", profile());
        chat("§5§lSLAYER QUEST STARTED!", "   §5§l» §7Slay §c10,000 Combat XP §7worth of Blazes§7.");
        mob("blaze", "§c☠ §bInferno Demonlord §a45M§c❤", 0, 5, 2.4);
        tag("§eSpawned by: §bPlayer0", 0, 5, 2.15);
        tag("§f§lASHEN ♨8 §c03:41", 0, 5, 2.65);
        for (int i = 0; i < 6; i++) mob("blaze", "§8[§7Lv95§8] §c♨ §cSmoldering Blaze §a5.5M§f/§a5.5M§c❤", i % 3 * 5 - 5, 10 + i / 3 * 3, 2.4);
        settle(60);
        look("blaze", 2, 2);
    }

    /** The open chat over a busy moment: a full slayer fight, with more lines than fit. */
    private void typing() {
        revenant();
        chat("§9Party §8> §b[MVP] Ash§f: next one is t5", "§2Guild > §a[VIP] Wren§f: gz!", "§dFrom §r§b[MVP] Bay§7: can you carry later",
                "§7[§a88§7] §7Melon: lf1m f7 mage", "§eThe §r§9Bank §r§eis open", "§6[Bazaar] §r§7Bought §r§a64§r§7x §r§9Enchanted Diamond§r§7 for §r§689,204 coins§r§7!");
        context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
        settle(20);
        look("typing", 2, 2);
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    // --- how a scene is set up --------------------------------------------------------------------------------------

    /** A warp: a stage of one block to stand on, and the server tells where the player is. */
    private void go(String mode, String map, int x, int y, int z, String ground, float yaw, float pitch) {
        this.x = x;
        this.y = y;
        this.z = z;
        run("kill @e[tag=sbu_play]");
        run("clear @a");
        run("gamemode survival @a");
        run("effect give @a resistance infinite 5 true");
        run("tp @a " + x + ".5 " + (y + 1) + " " + z + ".5 " + yaw + " " + pitch);
        run("forceload remove all");
        run("forceload add " + (x - 24) + " " + (z - 6) + " " + (x + 24) + " " + (z + 34));
        context.waitTicks(20);
        run("fill " + (x - 24) + " " + y + " " + (z - 6) + " " + (x + 24) + " " + (y + 12) + " " + (z + 34) + " air");
        run("fill " + (x - 24) + " " + (y - 1) + " " + (z - 6) + " " + (x + 24) + " " + (y - 1) + " " + (z + 34) + " " + ground);
        run("tp @a " + x + ".5 " + y + " " + z + ".5 " + yaw + " " + pitch);
        context.runOnClient(c -> {
            c.gui.hud.getChat().clearMessages(false);
            accept(new Facts.HypixelHello("PRODUCTION"));
            accept(new Facts.Location("mini" + ++server + "T", "SKYBLOCK", null, mode, map));
        });
        // Hypixel says it after every warp; without it whatever is kept per profile stays silent.
        say("§8Profile ID: 00000000-0000-0000-0000-000000000000");
        run("title @a actionbar \"" + BAR + "\"");
        context.waitTicks(10);
    }

    private void board(String area, String... more) {
        List<String> lines = new ArrayList<>(List.of("§712/29/26 §8m13DV", "  ", " Early Winter 31st", " §710:20am §e☀", " §7⏣ " + area, "   "));
        lines.addAll(List.of(more));
        lines.addAll(List.of("     ", "§ewww.hypixel.net"));
        raw(lines);
    }

    private void raw(List<String> lines) {
        SbuClientGameTest.sidebar(world, lines);
        context.waitTicks(3);
    }

    private static String profile() {
        return "Profile: Papaya| SB Level: [312] 45/100 XP| Bank: 412M|| Pet:| [Lvl 100] Golden Dragon| MAX LEVEL";
    }

    private void tab(String... lines) {
        List<String> all = new ArrayList<>(List.of("               Info"));
        for (String line : lines) all.addAll(List.of(line.split("\\|")));
        context.runOnClient(c -> accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, texts(all.toArray(String[]::new)))));
    }

    private static List<GameText> texts(String... lines) {
        return Arrays.stream(lines).map(GameText::of).toList();
    }

    private void accept(io.github.maltenn.skyblockultimate.domain.fact.Fact fact) {
        mod.session().accept(fact);
    }

    private void event(io.github.maltenn.skyblockultimate.api.event.Event event) {
        mod.kernel().events().post(event);
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    private void hold(String item, String id, String name, String rarity) {
        run("item replace entity @a hotbar.0 with " + item + "[custom_data={id:\"" + id + "\"},custom_name=\"§6" + name + "\",lore=[\"§6§l" + rarity + "\"]]");
        context.runOnClient(c -> c.player.getInventory().setSelectedSlot(0));
    }

    /** A mob the way Hypixel makes one: the body, and its name on an armor stand above it. */
    private void mob(String type, String name, int left, int ahead, double up) {
        run("summon " + type + " " + (x + left) + ".5 " + y + " " + (z + ahead) + ".5 {Tags:[\"sbu_play\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
        tag(name, left, ahead, up);
    }

    private void tag(String name, int left, int ahead, double up) {
        run("summon armor_stand " + (x + left) + ".5 " + (y + up) + " " + (z + ahead) + ".5 {Tags:[\"sbu_play\"],Invisible:1b,Marker:1b,NoGravity:1b,CustomNameVisible:1b,CustomName:\""
                + name + "\"}");
    }

    private void say(String line) {
        run("tellraw @a \"" + line + "\"");
    }

    private void chat(String... lines) {
        for (String line : lines) {
            say(line);
            context.waitTicks(4);
        }
    }

    /** Time passes, and the line above the hotbar comes every second as in the game. */
    private void settle(int ticks) {
        for (int i = 0; i < ticks; i += 20) {
            run("title @a actionbar \"" + BAR + "\"");
            context.waitTicks(20);
        }
        SbuClientGameTest.clearToasts(context);
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }

    // --- what there is to see --------------------------------------------------------------------------------------

    /** @param most cards at once, @param names most names of ours in the world */
    private void look(String name, int most, int names) {
        Map<Id, Rect> cards = context.computeOnClient(c -> new HashMap<>(mod.hud().runtime().drawnRects()));
        List<String> shapes = context.computeOnClient(c -> {
            Map<String, Integer> kinds = new TreeMap<>();
            List<String> labels = new ArrayList<>();
            for (Shape shape : mod.services().worldShapes().shapes()) {
                kinds.merge(shape.getClass().getSimpleName().toLowerCase(Locale.ROOT), 1, Integer::sum);
                String text = shape instanceof Shape.Label l ? l.text() : shape instanceof Shape.Tag t ? t.text()
                        : shape instanceof Shape.Icon i ? i.plain().text() : null;
                if (text != null) labels.add(text);
            }
            return List.of(kinds.toString(), labels.toString());
        });
        long own = said.stream().filter(line -> line.startsWith("notice ") || line.startsWith("line ") || line.startsWith("chat ")).count();
        System.out.println("PLAY " + name + " cards " + cards.keySet().stream().map(Id::value).sorted().toList() + " shapes " + shapes + " said " + said);
        // The other way to take a picture leaves out everything we mark in the world.
        SbuClientGameTest.frameShot(context, "play-" + name);
        // The small figure beside the hotbar is no card, and what aims at something belongs there.
        cards.keySet().removeIf(id -> Set.of("everyday.sprint", "dungeons.copilot_aim").contains(id.value()));
        String where = " " + cards;
        check.accept(name + ": at most " + most + " cards at once" + where, cards.size() <= most);
        check.accept(name + ": at most " + names + " names of ours in the world " + shapes, count(shapes.getLast()) <= names);
        check.accept(name + ": at most one beam " + shapes, context.computeOnClient(c ->
                mod.services().worldShapes().shapes().stream().filter(Shape.Beam.class::isInstance).count()) <= 1);
        check.accept(name + ": at most two lines of ours in chat " + said, own <= 2);
        List<String> wrong = context.computeOnClient(c -> {
            Rect screen = new Rect(0, 0, c.getWindow().getGuiScaledWidth(), c.getWindow().getGuiScaledHeight());
            Rect sight = CardFlow.sight(screen);
            List<String> out = new ArrayList<>();
            cards.forEach((id, at) -> {
                if (at.intersects(sight)) out.add(id.value() + " over the crosshair");
                if (at.x() < -.5f || at.y() < -.5f || at.x() + at.width() > screen.width() + .5f || at.y() + at.height() > screen.height() + .5f) out.add(id.value() + " off the screen");
                // The banner of a first find is meant to be seen, for a moment.
                if (screen.width() >= 600 && at.width() > screen.width() * WIDEST && !id.value().equals("everyday.collection_banner")) out.add(id.value() + " wide " + at.width() + " of " + screen.width());
                cards.forEach((other, there) -> {
                    if (id.value().compareTo(other.value()) < 0 && at.intersects(there)) out.add(id.value() + " over " + other.value());
                });
            });
            return out;
        });
        String under = context.computeOnClient(c -> {
            Rect chat = ChatBacking.lines();
            int w = c.getWindow().getGuiScaledWidth(), h = c.getWindow().getGuiScaledHeight();
            float half = ActionBarStyle.drawnWidth(net.minecraft.network.chat.Component.literal(BAR)) / 2f;
            Rect line = new Rect(w / 2f - half, h - 69, 2 * half, 11);
            return half > 0 && chat != null && chat.intersects(line) && !ChatStyle.beside(w) ? chat + " over " + line : "";
        });
        check.accept(name + ": chat leaves the line over the hotbar free " + under, under.isEmpty());
        check.accept(name + ": cards stand clear of the crosshair and of each other, none wide " + wrong, wrong.isEmpty());
    }

    /** How many texts a printed list holds. */
    private static int count(String list) {
        return list.equals("[]") ? 0 : list.split(", ").length;
    }

    /** No card takes more of the width than this, at GUI scale 3 and below. */
    private static final float WIDEST = .34f;
}
