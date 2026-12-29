package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.api.world.MapMarker;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.CallbackGuard;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.item.MenuPanelRegistry;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.combat.KuudraKeys;
import io.github.maltenn.skyblockultimate.features.performance.DistanceLimits;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Menus the server repaints with one changed icon, Kuudra, crowds, a dungeon, a harvest, a mined block (#1258) and Fairy Souls.
 *
 * <p>Here the observers of a value are charged to their feature too, since most of this work comes through values. A
 * scene names a value its feature publishes, and fails when that value does not change: it would measure nothing.
 */
final class AreaScenes {
    /** Every panel beside an open menu together, with their layout ({@link Bench}). Each feature is named too. */
    static final Id PANELS = Id.of("core.menu_panels");
    private static final int ICONS = 36;
    private static final int REPAINTS = 144;
    private static final String[] FIRST = {"Amber", "Brisk", "Coral", "Dusty", "Ember", "Frosty"};
    private static final String[] SECOND = {"Fox", "Newt", "Heron", "Otter", "Toad", "Wren"};
    private static final String[] CLASSES = {"Archer", "Berserk", "Healer", "Mage", "Tank"};
    private static final String[] MOUNTAIN = {"Mining Speed", "Mining Fortune", "Titanium Insanium", "Luck of the Cave",
            "Efficient Miner", "Quick Forge", "Old School", "Professional", "Gem Lover", "Seasoned Mineman", "Blockhead",
            "Subterranean Fisher", "Keep It Cool", "Lonesome Miner", "Great Explorer", "Speedy Mineman", "Powder Buff",
            "Fortunate Mineman", "No Stone Unturned", "Strong Arm", "Steady Hand", "Warm Hearted", "Surveyor",
            "Metal Head", "Rags to Riches", "Eager Adventurer", "Crystalline", "Gifts from the Departed",
            "Dead Man's Chest", "Vanguard Seeker", "Mole"};
    private static final String[] FOREST = {"Sweep", "Daily Wishes", "Strength Boost", "Foraging Fortune", "Speed Boost",
            "Luck of the Forest", "Deep Waters", "Collector", "Hunter's Luck", "Efficient Forager"};
    private static final String[] CROPS = {"WHEAT", "CARROT_ITEM", "POTATO_ITEM", "PUMPKIN", "MELON", "SUGAR_CANE",
            "CACTUS", "NETHER_STALK", "INK_SACK:3", "MUSHROOM_COLLECTION", "DOUBLE_PLANT", "MOONFLOWER", "WILD_ROSE"};
    private static final String[] ORES = {"MITHRIL_ORE", "GEMSTONE_COLLECTION", "GOLD_INGOT", "DIAMOND", "REDSTONE",
            "INK_SACK:4", "COAL", "EMERALD", "IRON_INGOT", "QUARTZ", "OBSIDIAN", "COBBLESTONE", "HARD_STONE", "GLACITE",
            "TUNGSTEN", "UMBER"};
    private static final Map<String, Id> FEATURES = features();

    private final Scenes scenes;
    private final ReplayHarness game;
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
    private int container = 20;

    AreaScenes(Scenes scenes) {
        this.scenes = scenes;
        game = scenes.game;
    }

    void play() {
        nameObservers(game);
        shardMenus();
        treesAndBestiary();
        dungeonMenus();
        kuudra();
        crowds();
        slayerFight();
        dungeon();
        dungeonMap();
        garden();
        mining();
        souls();
    }

    /** From the next warp on, a feature that watches a value or a trigger is charged for what it does with it. */
    static void nameObservers(ReplayHarness game) {
        CallbackGuard features = game.kernel().features();
        ((ValueRegistry) game.session().values()).guardWith(named(features));
        game.services().triggers().guardWith(named(CallbackGuard.NONE));
    }

    private static CallbackGuard named(CallbackGuard inner) {
        return new CallbackGuard() {
            @Override
            public <T> Consumer<? super T> guard(String during, Consumer<? super T> callback) {
                Consumer<? super T> guarded = inner.guard(during, callback);
                Id owner = owner(callback.getClass());
                return value -> {
                    Id before = CostMeter.enter(owner);
                    try {
                        guarded.accept(value);
                    } finally {
                        CostMeter.leave(before);
                    }
                };
            }
        };
    }

    private static Map<String, Id> features() {
        Map<String, Id> ids = new HashMap<>();
        Bench.modules().forEach(module -> module.features()
                .forEach(feature -> ids.put(feature.factory().get().getClass().getName(), feature.id())));
        return Map.copyOf(ids);
    }

    /** The feature a callback was written in. A class beside the features goes by its own name. */
    private static Id owner(Class<?> callback) {
        String name = callback.getName();
        int inner = name.indexOf('$');
        String outer = inner < 0 ? name : name.substring(0, inner);
        Id feature = FEATURES.get(outer);
        if (feature != null) {
            return feature;
        }
        String[] parts = outer.split("\\.");
        return Id.of(parts[parts.length - 2] + "."
                + parts[parts.length - 1].replaceAll("(?<=[a-z0-9])(?=[A-Z])", "_").toLowerCase(Locale.ROOT));
    }

    private void shardMenus() {
        scenes.join("mini4D", "hub", "Village");
        for (int i = 0; i < ICONS; i += 2) {
            game.prices().bazaar("SHARD_" + name(i).toUpperCase(Locale.ROOT).replace(' ', '_'), 200 + i, 100 + i);
        }
        menu("hunting box", "Hunting Box", "foraging.box_shards", ICONS, AreaScenes::shard);
        menu("attributes", "Attribute Menu", "foraging.attr_levels", ICONS, (i, version) -> icon(i, name(i) + " Echo "
                + roman(1 + version % 9), "Combat", "", "Grants a made up bonus to", "everything you do.", "",
                "Source: " + name(i) + " Shard (R" + (i + 1) + ")", "", "Enabled: Yes",
                "Attribute Level: " + (1 + version % 9), "Syphon 2 shards to level up!"));
        // Teaches what a fusion takes of the first two shards. The box marks them by whether there are enough.
        menu("confirm fusion", "Confirm Fusion", "foraging.fusion_repeats", 3, (i, version) -> i == 2
                ? icon(i, "Condor", "Condor NEW SHARD") : icon(i, name(i), "Required to fuse: " + (2 + version % 5)));
        menu("fusion box", "Fusion Box", () -> game.services().slotOverlays().menuSlotDecoration(
                current().orElseThrow().item(9).orElseThrow(), current().orElseThrow()), ICONS, (i, version) ->
                icon(i + 9, name(i) + " Shard", "Echo " + roman(1 + i % 9) + " (Combat)", "", "Grants a made up bonus to",
                        "everything you do.", "", "Owned: " + version * 3 % 9 + " Shards", "", "Click to select!"));
    }

    private static SlotItem shard(int i, int version) {
        return icon(i, name(i) + " Shard", "Echo " + roman(1 + i % 9) + " (Combat)", "", "Grants a made up bonus to",
                "everything you do.", "", "Owned: " + (40 + version) + " Shards", "Syphon 3 more shards to level up!",
                "", "R" + (i + 1), "", "Left-click to syphon!");
    }

    private void treesAndBestiary() {
        menu("forest tree", "Heart of the Forest", "foraging.hotf_perks", FOREST.length + 2, (i, version) ->
                i == FOREST.length ? icon(i, "Heart of the Forest", "Tier 4/7", "", "Tokens of the Forest: 3",
                        "Forest Whispers: 25,271") : i > FOREST.length ? icon(i, "Tier 2", "LOCKED")
                        : perk(i, FOREST[i], 50, version, "Forest Whispers"));
        menu("bestiary", "Bestiary ➜ Spider's Den", "bestiary.closest_left", ICONS, (i, version) -> icon(i, name(i) + " V",
                "Kills: " + (1_100 + version), "Deaths: 3", "", "Progress to Tier VI: 26%",
                "   " + (100 + version) + "/400", "", "Overall Progress: 55.2%", "  " + (1_100 + version) + "/2,000", "",
                "+54 ★ Magic Find", "", "Capped at Tier 20"));
        scenes.join("mini5E", "mining_3", "Dwarven Village");
        menu("mountain tree", "Heart of the Mountain", "mining.hotm_perks", MOUNTAIN.length, (i, version) ->
                perk(i, MOUNTAIN[i], 20, version, "Mithril Powder"));
    }

    private static SlotItem perk(int i, String name, int cap, int version, String currency) {
        return icon(i, name, "Level " + (1 + version % (cap - 1)) + "/" + cap, "", "Grants +" + version + " to something",
                "you do every day.", "", "Cost", "  1,234 " + currency, "", "ENABLED");
    }

    private void dungeonMenus() {
        scenes.join("mini6F", "dungeon_hub", "Dungeon Hub");
        menu("croesus", "Croesus", "dungeon.croesus_unclaimed", ICONS, (i, version) -> icon(i, "The Catacombs",
                "Floor VII", "", version % 2 == 0 ? "No chests opened yet!" : "Opened Chest: Wood", "",
                "Contents:", "Undead Essence x12", "Wither Essence x4", "", "Click to view chests!"));
        open("Catacombs Gate", icon(45, "Class", "View and select a dungeon class.", "Currently Selected: Mage"));
        menu("party finder", "Party Finder", "dungeons.party_finder_matches", ICONS, (i, version) -> {
            var lore = new ArrayList<>(List.of("Dungeon: The Catacombs", "Floor: Floor VII", "",
                    "Note: s+ clear first", "", "Members:"));
            for (int m = 0; m < 3; m++) {
                lore.add(" Player" + i + "x" + m + ": " + CLASSES[(version + m) % CLASSES.length] + " (" + (30 + m) + ")");
            }
            lore.addAll(List.of(" Empty", " Empty", "", i % 2 == 0 ? "" : "Class Level Required: 20", "", "Click to join!"));
            return icon(i, "Player" + i + "'s Party", lore.toArray(String[]::new));
        });
    }

    interface Icon {
        SlotItem at(int slot, int version);
    }

    /** An open menu in which each repaint changes one icon. The others say the same in new objects, as from the server. */
    void menu(String name, String title, String reached, int icons, Icon icon) {
        menu(name, title, () -> value(reached), icons, icon);
    }

    private void menu(String name, String title, Supplier<Optional<?>> reached, int icons, Icon icon) {
        int[] versions = new int[icons];
        open(title, page(icons, icon, versions));
        scene(name, reached, REPAINTS, step -> {
            versions[step % icons]++;
            var contents = new Facts.MenuContents(container, List.of(page(icons, icon, versions)));
            scenes.accept(name, contents);
            Menu menu = current().orElseThrow();
            scenes.work(name + ", slots", () -> drawSlots(menu));
            scenes.work(name + ", panel", () -> drawPanels(menu));
        });
        scenes.accept("", new Facts.MenuClosed(container));
    }

    private static SlotItem[] page(int icons, Icon icon, int[] versions) {
        SlotItem[] page = new SlotItem[icons];
        for (int i = 0; i < icons; i++) {
            page[i] = icon.at(i, versions[i]);
        }
        return page;
    }

    private void open(String title, SlotItem... icons) {
        scenes.accept("", new Facts.MenuOpened(++container, GameText.of(title), 54));
        scenes.accept("", new Facts.MenuContents(container, List.of(icons)));
    }

    private Optional<Menu> current() {
        return game.kernel().services().get(SkyblockState.class).menu();
    }

    private void drawSlots(Menu menu) {
        SlotOverlayRegistry overlays = game.services().slotOverlays();
        Optional<Menu> open = Optional.of(menu);
        for (var slot : menu.items()) {
            if (overlays.menuSlotDecoration(slot, menu).isEmpty()) {
                overlays.iconDecoration(slot.name(), slot.lore(), open);
            }
        }
    }

    private void drawPanels(Menu menu) {
        MenuPanelRegistry panels = game.services().menuPanels();
        panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, layout);
    }

    private void kuudra() {
        for (String id : List.of("ENCHANTED_RED_SAND", "ENCHANTED_MYCELIUM", "CORRUPTED_NETHER_STAR")) {
            game.prices().bazaar(id, 1_200, 1_000).lowestBin(id, 1_500);
        }
        scenes.join("mini7G", "kuudra", "Kuudra's Hollow (T5)");
        scenes.fill();
        scenes.say("", "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!");
        scenes.say("", "[NPC] Elle: ARGH! All of the supplies fell into the lava! You need to retrieve them quickly!");
        scene("combat.kuudra_target_distance", Scenes.STEPS, step -> {
            scenes.feet = new Vec3(step % 40 + .5, 70, .5);
            scenes.changeOne(step, "kuudra inventory");
            scenes.tick("kuudra tick");
            List<SeenEntity> seen = crowd(step, 30, 4, 0, "[Lv400] Blaze");
            for (int i = 0; i < 3; i++) {
                seen.add(new SeenEntity(700 + i, SeenEntity.CARRIED_BLOCK, "minecraft:chest", 10 + i * 9, 64,
                        20 + Math.sin(step / 5.0), 0, 0));
            }
            for (int i = 0; i < 6; i++) {
                seen.add(new SeenEntity(710 + i, SeenEntity.NAME_TAG, i < 2 ? "✓ SUPPLIES RECEIVED ✓"
                        : "Place a supply chest here!", i * 8, 72, -12, 0, 0));
            }
            scenes.accept("kuudra mobs", entities(seen));
            if (step % 4 == 0) {
                scenes.accept("kuudra purse", Scenes.sidebar("⏣ Kuudra's Hollow (T5)", purse(step)));
            }
            scenes.frame("kuudra frame");
        });

        scenes.join("mini8H", "crimson_isle", "Crimson Isle");
        game.kernel().settings().set(KuudraKeys.TARGET, "infernal");
        scenes.fill();
        scenes.accept("", tab("Barbarian Reputation:", " 19,130"));
        scene("combat.kuudra_keys_card", Scenes.STEPS, step -> {
            scenes.tick("");
            scenes.accept("isle purse", Scenes.sidebar("⏣ Crimson Isle", purse(step)));
            scenes.frame("isle frame");
        });
    }

    private static String purse(int step) {
        return String.format(Locale.ROOT, "Purse: %,d", 1_234_567 + step * 40);
    }

    /** Four ticks a step, as often as the game lists its mobs. */
    private void crowds() {
        game.kernel().settings().set(DistanceLimits.WHERE, "everywhere");
        ((RenderLimitRegistry) game.kernel().services().get(RenderLimits.class)).reportProps(true, 0, 0);
        scenes.join("mini9I", "crystal_hollows", "Jungle");
        scene("performance.sludge_hidden", Scenes.STEPS, step -> {
            scenes.feet = new Vec3(step % 40 * .8, 70, -14);
            List<SeenEntity> seen = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                double x = i % 8 * 3;
                double z = i / 8 * 3;
                seen.add(new SeenEntity(100 + i, SeenEntity.MOB, null, x, 70, z, 1, 1));
                seen.add(new SeenEntity(200 + i, SeenEntity.NAME_TAG, "[Lv5] Sludge 5,000/5,000❤", x, 71.4, z, 0, 0));
            }
            crowdStep("sludge", entities(seen));
        });

        scenes.join("mini1J", "hub", "Village");
        scene("performance.distance_kept", Scenes.STEPS, step -> {
            scenes.feet = new Vec3(step % 40 * .8, 70, -14);
            // The third starred mob comes and goes. After 50 looks everybody is somebody else.
            crowdStep("crowd", entities(crowd(step / 50 * 1_000, step, 60, 4, step % 20 < 10 ? 3 : 2, "[Lv15] Zombie")));
        });
    }

    /** Your own boss behind sixty quest mobs, with a stranger's boss beside it: four ticks a step. */
    private void slayerFight() {
        var limits = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        limits.reportView(true, true);
        scenes.join("mini2S", "hub", "Graveyard");
        scenes.accept("", new Facts.Scoreboard(GameText.of("SKYBLOCK"), texts("⏣ Graveyard", "Slayer Quest",
                "Revenant Horror IV", "100/2000 Combat XP")));
        scene("slayer fight", () -> Optional.of(limits.veils()), Scenes.STEPS, step -> {
            scenes.feet = new Vec3(step % 40 * .4, 70, -4);
            List<SeenEntity> seen = crowd(step, 60, 4, 0, "[Lv30] Crypt Ghoul");
            slayerBoss(seen, 2_100, "Player", 8, 30);
            slayerBoss(seen, 2_110, "Stranger", 4, 20);
            crowdStep("slayer fight", entities(seen));
        });
    }

    private static void slayerBoss(List<SeenEntity> seen, int id, String owner, double x, double z) {
        seen.add(new SeenEntity(id, SeenEntity.MOB, null, x, 70, z, .6, 1.95));
        seen.add(new SeenEntity(id + 1, SeenEntity.NAME_TAG, "☠ Revenant Horror 1.5M❤", x, 72.2, z, 0, 0));
        seen.add(new SeenEntity(id + 2, SeenEntity.NAME_TAG, "Spawned by: " + owner, x, 71.9, z, 0, 0));
    }

    private void crowdStep(String name, Facts.Entities seen) {
        for (int i = 0; i < 4; i++) {
            scenes.tick(name + " tick");
        }
        scenes.accept(name + " mobs", seen);
    }

    /** Half a second a step: a run that goes from the first room into the boss room. */
    private void dungeon() {
        scenes.join("m10K", "dungeon", "The Catacombs (F7)");
        scenes.fill();
        scenes.accept("", tab("Party (3)", "[31] Ash α (Mage XXXIV)", "[32] Bay β (Tank XXX)", "[33] Oak γ (Archer XXXI)"));
        scenes.accept("", run(0));
        scenes.say("", "[NPC] Mort: Here, I found this map when I first entered the dungeon.");
        Set<Object> starred = new HashSet<>();
        scene("dungeon.split_seconds", Scenes.STEPS, step -> {
            scenes.feet = new Vec3(step % 40 * .5, 70, .5);
            for (int i = 0; i < 10; i++) {
                scenes.tick("dungeon tick");
            }
            if (step % 2 == 1) {
                scenes.accept("dungeon sidebar", run((step + 1) / 2));
            }
            switch (step) {
                case 20 -> scenes.say("", "The BLOOD DOOR has been opened!");
                case 60 -> scenes.say("", "[BOSS] The Watcher: You have proven yourself. You may pass.");
                case 100 -> scenes.say("", "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!");
                default -> { }
            }
            scenes.accept("dungeon mobs", entities(crowd(step, 30, 4, 10, "[Lv90] Zombie")));
            value("dungeon.starred_near").ifPresent(starred::add);
            scenes.frame("dungeon frame");
        });
        if (Scenes.measures() && starred.isEmpty()) {
            throw new IllegalStateException("No starred mob was seen in the dungeon");
        }
    }

    /** The held map with everybody walking, the way it is for most of a run. */
    private void dungeonMap() {
        scenes.join("m11K", "dungeon", "The Catacombs (F7)");
        scenes.accept("", tab("Party (3)", "[31] Ash α (Mage XXXIV)", "[32] Bay β (Tank XXX)", "[33] Oak γ (Archer XXXI)"));
        scenes.accept("", run(0));
        scenes.say("", "[NPC] Mort: Here, I found this map when I first entered the dungeon.");
        scenes.accept("", run(1));
        MapPicture[] map = {magicalMap(0)};
        game.services().setDungeonMaps(new DungeonMaps() {
            @Override
            public boolean available() {
                return true;
            }

            @Override
            public Optional<MapPicture> latest() {
                return Optional.of(map[0]);
            }
        });
        scene("dungeon.map_rooms", Scenes.STEPS, step -> {
            for (int i = 0; i < 10; i++) {
                if (i % 5 == 0) {
                    map[0] = magicalMap(step * 2 + i / 5);
                }
                scenes.tick("dungeon map tick");
            }
            scenes.frame("dungeon map frame");
        });
        game.services().setDungeonMaps(new DungeonMaps() { });
    }

    /** All 36 rooms of F7, a new one every twentieth reading, with the player and two teammates walking. */
    private static MapPicture magicalMap(int reading) {
        byte[] colors = new byte[128 * 128];
        for (int tile = 0; tile < 36; tile++) {
            int color = tile == 0 ? 30 : tile <= 2 + reading / 20 ? 63 + tile % 4 / 3 * 3 : 85;
            int left = 5 + tile % 6 * 20, top = 5 + tile / 6 * 20;
            square(colors, left, top, 16, 16, color);
            if (tile % 6 < 5) {
                square(colors, left + 16, top + 6, 4, 5, 63);
            }
            if (color == 85) {
                square(colors, left + 6, top + 6, 5, 5, 119);
            } else if (tile % 3 == 1) {
                square(colors, left + 6, top + 6, 5, 5, 34);
            }
        }
        List<MapMarker> markers = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int along = Math.abs((reading * (i + 1) + i * 30) % 110 - 55);
            markers.add(new MapMarker(i == 0 ? "frame" : "player", 8 + along, 13 + i * 20, reading % 16, Optional.empty()));
        }
        return new MapPicture(1024, reading, colors, markers);
    }

    private static void square(byte[] colors, int left, int top, int width, int height, int color) {
        for (int y = top; y < top + height; y++) {
            Arrays.fill(colors, y * 128 + left, y * 128 + left + width, (byte) color);
        }
    }

    private static Facts.Scoreboard run(int seconds) {
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), texts("12/14/26 m10K", " Late Winter 12th", " 6:30pm ☽",
                " ⏣ The Catacombs (F7)", "", "Keys: ■ ✗ ■ 1x", "Time Elapsed: " + seconds / 60 + "m " + seconds % 60 + "s",
                "Cleared: " + Math.min(99, seconds) + "% (" + (100 + seconds) + ")", "",
                "[T] Bay " + String.format(Locale.ROOT, "%,d", 24_180 - seconds * 7) + "❤", "[A] Oak 12,000❤", "",
                "www.hypixel.net"));
    }

    private void garden() {
        scenes.join("mini2L", "garden", "The Garden");
        SlotItem[] crops = new SlotItem[CROPS.length];
        for (int i = 0; i < crops.length; i++) {
            crops[i] = collection(i, CROPS[i]);
        }
        open("Farming Collections", crops);
        open("Your Skills", icon(20, "Farming L", "3,820,341/4M"));
        scenes.accept("", new Facts.MenuClosed(container));
        scenes.hold("", hoe(0));
        scenes.fill();
        scene("garden.weight", Scenes.STEPS, step -> {
            scenes.feet = new Vec3(step * .25, 70, .5);
            scenes.tick("garden tick");
            // One harvest: the block, the counter of the hoe and the line above the hotbar.
            SkyblockItem hoe = hoe(step + 1);
            var block = new BlockBroken("minecraft:wheat", scenes.feet, scenes.millis[0]);
            var line = new Facts.Chat(GameText.of("+12 Farming ("
                    + String.format(Locale.ROOT, "%,d", 1_000_000 + step * 12) + "/4,000,000)"), true);
            scenes.work("garden harvest", () -> {
                game.kernel().events().post(block);
                scenes.take(hoe);
                game.accept(line);
            });
            scenes.frame("garden frame");
        });
    }

    private static SkyblockItem hoe(int step) {
        long count = 1_000_000 + step * 400L;
        return ItemReader.read(Map.of("id", "THEORETICAL_HOE_WHEAT_3", "uuid", "00000000-0000-0000-0000-000000000200",
                "mined_crops", count, "levelable_lvl", 41, "levelable_exp", 100_000 + step * 40.5), "Made Up Hoe", List.of("Farming Fortune: +120", "", "Counter: "
                + String.format(Locale.ROOT, "%,d", count) + " Wheat", "", "LEGENDARY HOE"), 1).orElseThrow();
    }

    private void mining() {
        scenes.join("mini3M", "crystal_hollows", "Jungle");
        SlotItem[] ores = new SlotItem[ORES.length];
        for (int i = 0; i < ores.length; i++) {
            ores[i] = collection(i, ORES[i]);
        }
        open("Mining Collections", ores);
        open("Your Skills", icon(22, "Mining LIV", "5,141,173.2/5.5M"));
        scenes.accept("", new Facts.MenuClosed(container));
        scenes.hold("", ItemReader.read(Map.of("id", "DIVAN_DRILL", "uuid", "00000000-0000-0000-0000-000000000300"),
                "Made Up Drill", List.of("Mining Speed: +1,800", "", "MYTHIC DRILL"), 1).orElseThrow());
        scenes.fill();
        scene("mining.weight_experience", Scenes.STEPS, step -> {
            scenes.feet = new Vec3(step % 30 + .5, 70, .5);
            scenes.tick("mining tick");
            var block = new BlockBroken("minecraft:red_stained_glass", scenes.feet.add(1, 0, 0), scenes.millis[0]);
            var line = new Facts.Chat(GameText.of("+9,000 Mining ("
                    + String.format(Locale.ROOT, "%,d", 120_000_000 + step * 9_000) + "/0)"), true);
            scenes.work("mined block", () -> {
                game.kernel().events().post(block);
                game.accept(line);
            });
            scenes.frame("mining frame");
        });
    }

    /** A hunt through the Hub with the bundled list: one second a step, and a soul found every third. */
    private void souls() {
        scenes.join("mini4N", "hub", "Village");
        scenes.fill();
        open("Fairy Souls Guide", icon(10, "Hub", "Fairy Souls: 0/81"), icon(11, "The Park", "Fairy Souls: 3/12"));
        scenes.accept("", new Facts.MenuClosed(container));
        scene("world.fairy_souls_next_distance", Scenes.STEPS, step -> {
            String[] next = value("world.fairy_souls_next").orElseThrow().toString().split(", ");
            var soul = new Vec3(Integer.parseInt(next[0]) + .5, Integer.parseInt(next[1]), Integer.parseInt(next[2]) + .5);
            boolean there = step % 3 == 2;
            Vec3 from = scenes.feet;
            scenes.feet = there ? soul : new Vec3((from.x() + soul.x()) / 2, (from.y() + soul.y()) / 2,
                    (from.z() + soul.z()) / 2);
            for (int i = 0; i < 20; i++) {
                scenes.tick("souls tick");
            }
            if (there) {
                var line = new Facts.Chat(GameText.of("SOUL! You found a Fairy Soul!"), false);
                scenes.work("soul found", () -> {
                    game.accept(line);
                    game.ticks(1);
                });
            }
            scenes.frame("souls frame");
        });
    }

    private static SlotItem collection(int slot, String id) {
        return new SlotItem(slot, "minecraft:paper", id, 1, GameText.of(id), texts("Total Collected: 8,865,000"));
    }

    /** Plays the steps, the first ones uncounted, and makes sure the feature behind {@code reached} followed them. */
    void scene(String reached, int steps, IntConsumer play) {
        scene(reached, () -> value(reached), steps, play);
    }

    void scene(String name, Supplier<Optional<?>> reached, int steps, IntConsumer play) {
        Set<Object> values = new HashSet<>();
        for (int step = 0; step < steps; step++) {
            scenes.counted = step >= Scenes.SETTLE;
            play.accept(step);
            if (scenes.counted) {
                reached.get().ifPresent(values::add);
            }
        }
        scenes.counted = false;
        if (Scenes.measures() && values.size() < 2) {
            throw new IllegalStateException(name + " does not follow the scene, which measures nothing: " + values);
        }
    }

    private Optional<Object> value(String id) {
        return game.session().values().get(Id.of(id));
    }

    static List<SeenEntity> crowd(int step, int mobs, int hurt, int starred, String name) {
        return crowd(0, step, mobs, hurt, starred, name);
    }

    /** Walking mobs with name tags. The first {@code hurt} lose health, the last {@code starred} have a star. */
    private static List<SeenEntity> crowd(int firstId, int step, int mobs, int hurt, int starred, String name) {
        List<SeenEntity> seen = new ArrayList<>();
        for (int i = 0; i < mobs; i++) {
            double x = i % 6 * 3 + Math.sin((step + i) / 5.0);
            double z = 8 + i / 6 * 3;
            String label = i >= mobs - starred ? name.replace("] ", "] ✯ ") : name;
            seen.add(new SeenEntity(1_000 + firstId + i, SeenEntity.MOB, null, x, 70, z, .6, 1.95));
            seen.add(new SeenEntity(1_500 + firstId + i, SeenEntity.NAME_TAG,
                    label + " " + (i < hurt ? 900 - step : 900) + "k/900k❤", x, 72, z, 0, 0));
        }
        return seen;
    }

    Facts.Entities entities(List<SeenEntity> seen) {
        return new Facts.Entities("Player", scenes.feet.x(), scenes.feet.y(), scenes.feet.z(), seen);
    }

    static Facts.TabList tab(String... lines) {
        List<GameText> entries = new ArrayList<>(texts("               Info"));
        entries.addAll(texts(lines));
        return new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries);
    }

    private static String name(int i) {
        return FIRST[i / 6] + " " + SECOND[i % 6];
    }

    private static String roman(int level) {
        return List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X").get(level - 1);
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name), texts(lore));
    }

    static List<GameText> texts(String... lines) {
        return Arrays.stream(lines).map(GameText::of).toList();
    }
}
