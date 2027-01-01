package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.platform.GameTestParts.Section;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.render.BodyFadeHook;
import io.github.maltenn.skyblockultimate.platform.render.VeilHook;
import net.minecraft.core.particles.DustParticleOptions;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionHand;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.core.item.MenuLayout;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.world.IslandNames;
import io.github.maltenn.skyblockultimate.core.world.WaypointCodec;
import io.github.maltenn.skyblockultimate.core.world.WaypointFormat;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Point;
import io.github.maltenn.skyblockultimate.platform.net.CosmeticsCacheGameTest;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.WelcomeScreen;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.Slider;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.features.everyday.WarpAlias;
import io.github.maltenn.skyblockultimate.platform.chat.AliasHost;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Set;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMenus;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import io.github.maltenn.skyblockultimate.domain.chat.ChatFold;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ActionBarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatSheet;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.SidebarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StatBars;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * World-based client game test: {@code gradlew :platform:runClientGameTest} creates a singleplayer
 * world, sets up a boss bar, a sidebar, effects and an action bar with commands, and checks that
 * the HUD measures them, shows the real default HUD (density first), and that the HUD
 * editor opens in the world. Screenshots go to {@code platform/build/run/clientGameTest/screenshots}
 * (Fabric's test folder), the result to {@code sbu-gametest.txt} next to them. A failed check
 * fails the run.
 */
public final class SbuClientGameTest implements FabricClientGameTest {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("sbu-gametest");
    private final List<String> failures = new ArrayList<>();
    private final List<String> report = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        SkyblockUltimateClient mod = mod();
        Pace.watch();
        // The first-launch tour would open over the first world; its own section below opens it.
        context.runOnClient(client -> mod.kernel().settings().set(Looks.WELCOME_SEEN, true));
        check("a new game starts on the preset Everything", context.computeOnClient(client -> mod.kernel().presets().global().equals("everything")));
        // The sections below are written against the code's own defaults. FirstHoursGameTest plays what a new player has.
        context.runOnClient(client -> mod.kernel().presets().pick("balanced"));
        String language = System.getProperty("sbu.gametest.language");
        if (language != null) {
            speak(context, language);
        }
        if (IrisProbe.wanted()) {
            context.runOnClient(client -> IrisProbe.install());
        }
        if (Boolean.getBoolean("sbu.gametest.shaders")) {
            shadersOnly(context, mod);
            return;
        }
        Integer critique = Integer.getInteger("sbu.gametest.critique");
        if (critique != null) {
            critique(context, mod, critique);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.small")) {
            smallWindow(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.scoreboard")) {
            scoreboardOnly(context);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.bars")) {
            barsOnly(context);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.npc")) {
            npcOnly(context);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.editor")) {
            editorOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.motion")) {
            motionOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.cards")) {
            cardsOnly(context, mod);
            return;
        }
        if (COST || Boolean.getBoolean("sbu.gametest.website")) {
            websiteShots(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.notes")) {
            notesOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.first")) {
            firstOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.slots")) {
            featureCards(context, mod);
            slotsOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.terrain")) {
            terrainOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.ground")) {
            groundOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.crowd")) {
            crowdOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.marks")) {
            marksOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.setup")) {
            setupOnly(context, mod);
            return;
        }
        if (Boolean.getBoolean("sbu.gametest.tooltips")) {
            tooltipsOnly(context, mod);
            return;
        }
        featureCards(context, mod);
        if (GameTestParts.title()) {
            titleScreen(context, mod);
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60); // let the world load and the HUD settle
            for (Section section : GameTestParts.chosen(sections(context, world, mod))) {
                run(context, world, mod, section);
            }
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /**
     * The full run, cut into sections that each work alone: {@link #scene} is all they may count on. Together the parts
     * of {@code -PsbuPart} run them all.
     */
    private List<Section> sections(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        return List.of(
                new Section("sounds", 1, () -> soundsAndCommands(context, mod)),
                new Section("vanilla_hud", 3, () -> vanillaHud(context, world, mod)),
                new Section("real_defaults", 45, () -> realDefaults(context, world, mod)),
                new Section("appearance_choices", 8, () -> appearanceChoices(context, mod)),
                new Section("round_two", 24, () -> roundTwo(context, mod)),
                new Section("quick_nav", 7, () -> quickNav(context, world, mod, false)),
                new Section("pest_warp_key", 2, () -> pestWarpKey(context, mod)),
                new Section("share_key", 9, () -> new ShareKeyGameTest(context, mod, this::check).run()),
                new Section("prompt_key", 20, () -> new PromptKeyGameTest(context, world, mod, this::check).run()),
                new Section("warp_aliases", 4, () -> warpAliases(context, mod)),
                new Section("huntrap_guard", 6, () -> huntrapGuard(context, world, mod)),
                new Section("dna_guard", 2, () -> dnaGuard(context, world, mod)),
                new Section("loadout_click", 2, () -> loadoutClick(context, world, mod)),
                new Section("cape_guard", 3, () -> capeGuard(context, world, mod)),
                new Section("sign_price", 1, () -> signPrice(context, mod)),
                new Section("price_history", 6, () -> priceHistory(context, world, mod)),
                new Section("practice", 18, () -> new PracticeGameTest(context, world, mod, this::check).run()),
                new Section("profile", 1, () -> new ProfileGameTest(context, mod, this::check).run()),
                new Section("city_project", 3, () -> new CityProjectGameTest(context, world, mod, this::check).run()),
                new Section("quests", 6, () -> new QuestsGameTest(context, mod, this::check).run()),
                new Section("accessory_power", 7, () -> new AccessoryPowerGameTest(context, world, mod, this::check).run()),
                new Section("kits", 6, () -> new KitsGameTest(context, world, mod, this::check).run()),
                new Section("clean_out", 5, () -> new CleanOutGameTest(context, world, mod, this::check).run()),
                new Section("bingo", 6, () -> new BingoGameTest(context, world, mod, this::check).run()),
                new Section("skill_goal", 6, () -> new SkillGoalGameTest(context, world, mod, this::check).run()),
                new Section("slayer_kills", 12, () -> new SlayerKillsGameTest(context, world, mod, this::check).run()),
                new Section("shard_goal", 6, () -> new ShardGoalGameTest(context, world, mod, this::check).run()),
                new Section("fish_view", 6, () -> FishViewGameTest.run(context, world, mod, this::check)),
                new Section("see_through", 6, () -> seeThrough(context, world, mod)),
                new Section("greenhouse", 6, () -> new GreenhouseGameTest(context, world, mod, this::check).run()),
                new Section("entity_looks", 6, () -> new EntityLooksGameTest(context, mod, this::check).run()),
                new Section("command_offer", 6, () -> new CommandOfferGameTest(context, world, mod, this::check).run()),
                new Section("recipe_book", 1, () -> new RecipeBookGameTest(context, world, mod, this::check).run()),
                new Section("inventory_tidy", 4, () -> new InventoryTidyGameTest(context, world, mod, this::check).run()),
                new Section("page_keys", 5, () -> new PageKeysGameTest(context, world, mod, this::check).run()),
                new Section("frequent_pets", 5, () -> new FrequentPetsGameTest(context, world, mod, this::check).run()),
                new Section("menu_warnings", 8, () -> new MenuWarningsGameTest(context, world, mod, this::check).run()),
                new Section("chest_close", 5, () -> new ChestCloseGameTest(context, world, mod, this::check).run()),
                new Section("item_look", 6, () -> new ItemLookGameTest(context, world, mod, this::check).run()),
                new Section("head_size", 3, () -> new HeadSizeGameTest(context, world, mod, this::check).run()),
                new Section("shortbow_overlay", 1, () -> new ShortbowOverlayGameTest(context, world, mod, this::check).run()),
                new Section("smooth_swap", 3, () -> new SmoothSwapGameTest(context, world, mod, this::check).run()),
                new Section("items_help", 13, () -> new ItemsHelpGameTest(context, world, mod, this::check).run()),
                new Section("storage", 350, () -> new StorageGameTest(context, world, mod, this::check).run()),
                new Section("wardrobe", 26, () -> new WardrobeGameTest(context, world, mod, this::check).run()),
                new Section("input", 66, () -> new InputGameTest(context, world, mod, this::check, report::add).run()),
                new Section("room_cleanup", 10, () -> new RoomCleanupGameTest(context, world, mod, this::check).run()),
                new Section("sight", 22, () -> new SightGameTest(context, world, mod, this::check).run()),
                new Section("leash", 12, () -> new LeashGameTest(context, world, mod, this::check).run()),
                new Section("horsezooka", 2, () -> new HorsezookaGameTest(context, mod, this::check).run()),
                new Section("dungeon_sight", 16, () -> new DungeonSightGameTest(context, world, mod, this::check).run()),
                new Section("room_marks", 9, () -> new RoomMarksGameTest(context, world, mod, this::check).run()),
                new Section("bars", 52, () -> new BarsGameTest(context, world, mod, this::check).run()),
                new Section("lists", 280, () -> new ListsGameTest(context, mod, this::check).run()),
                new Section("new_screens", 60, () -> new NewScreensGameTest(context, world, mod, this::check).run()),
                new Section("studio", 200, () -> new StudioGameTest(context, mod, this::check).run()),
                new Section("online", 1, () -> new OnlineGameTest(context, mod, this::check).run()),
                new Section("cosmetics_cache", 15, () -> new CosmeticsCacheGameTest(context, this::check).run()),
                new Section("playtest", 15, () -> new PlaytestGameTest(context, mod, this::check).run()),
                new Section("sounds_hook", 10, () -> new SoundsHookGameTest(context, world, mod, this::check).run()),
                new Section("render_limits", 20, () -> new RenderLimitsGameTest(context, world, mod, this::check).run()),
                new Section("other_mods", 5, () -> new OtherModsGameTest(context, world, mod, this::check).run()),
                new Section("area_list", 11, () -> new AreaListGameTest(context, mod, this::check).run()),
                new Section("activity", 12, () -> new ActivityGameTest(context, mod, this::check).run()),
                new Section("marks_screen", 14, () -> new MarksScreenGameTest(context, mod, this::check).run()),
                new Section("warp_screen", 14, () -> new WarpScreenGameTest(context, mod, this::check).run()),
                new Section("collection_log", 80, () -> new CollectionLogGameTest(context, mod, this::check).run()),
                new Section("commands", 20, () -> new CommandsGameTest(context, mod, this::check).run()),
                new Section("hud_share", 60, () -> new HudShareGameTest(context, mod, this::check).run()),
                new Section("block_sight", 3, () -> new BlockSightGameTest(context, world, mod, this::check).run()),
                new Section("walked_path", 100, () -> new WalkedPathGameTest(context, world, mod, this::check).run()),
                new Section("etherwarp", 3, () -> new EtherwarpGameTest(context, world, mod, this::check).run()),
                new Section("world_marks", 24, () -> new WorldMarksGameTest(context, world, mod, this::check).run()),
                new Section("crimson_quests", 30, () -> new CrimsonQuestGameTest(context, world, mod, this::check).run()),
                new Section("figures", 20, () -> new FigureGameTest(context, world, mod, this::check).run()),
                new Section("mouse_lock", 4, () -> new MouseLockGameTest(context, world, mod, this::check, report::add).run()),
                new Section("farm_keys", 4, () -> new FarmKeysGameTest(context, world, mod, this::check).run()),
                new Section("zoom", 4, () -> new ZoomGameTest(context, world, mod, this::check, report::add).run()),
                new Section("camera_view", 3, () -> new CameraViewGameTest(context, mod, this::check).run()),
                new Section("sprint", 25, () -> new SprintGameTest(context, world, mod, this::check).run()),
                new Section("held_item", 12, () -> new HeldItemGameTest(context, world, mod, this::check).run()),
                new Section("f3", 15, () -> new DebugViewGameTest(context, world, mod, this::check).run()),
                new Section("tab_out", 1, () -> new TabOutGameTest(context, mod, this::check).run()),
                new Section("server_art", 12, () -> new ServerArtGameTest(context, world, mod, this::check).run()),
                new Section("smooth_teleport", 2, () -> new SmoothTeleportGameTest(context, world, mod, this::check).run()),
                new Section("far_terrain", 84, () -> new FarTerrainGameTest(context, world, mod, this::check, report::add).run()),
                new Section("hud_fix", 1, () -> new HudFixGameTest(context, world, mod, this::check).run()),
                new Section("dungeon_map", 2, () -> DungeonMapGameTest.run(context, world, mod, this::check)),
                new Section("steady_crops", 10, () -> SteadyCropsGameTest.run(context, world, mod, this::check)),
                new Section("island_chests", 2, () -> new IslandChestsGameTest(context, world, mod, this::check).run()),
                new Section("break_cracks", 6, () -> BreakCracksGameTest.run(context, world, mod, this::check)),
                new Section("block_outline", 2, () -> BlockOutlineGameTest.run(context, world, mod, this::check)),
                new Section("shulker_colors", 2, () -> ShulkerColorsGameTest.run(context, world, mod, this::check)),
                new Section("social_players", 1, () -> SocialPlayersGameTest.run(context, mod, this::check)),
                new Section("drop_size", 8, () -> DropSizeGameTest.run(context, world, mod, this::check)),
                new Section("save_animation", 3, () -> SaveAnimationGameTest.run(context, world, mod, this::check)),
                new Section("fever_effects", 2, () -> FeverEffectsGameTest.run(context, mod, this::check)),
                new Section("hud_layer", 11, () -> new HudLayerGameTest(context, world, mod, this::check, report::add).run()),
                new Section("hud_parts", 12, () -> new VanillaHudGameTest(context, mod, this::check, report::add).run()),
                new Section("radial", 11, () -> new RadialGameTest(context, world, mod, this::check, report::add).run()),
                new Section("notes", 14, () -> new NotesGameTest(context, world, mod, this::check).run()),
                new Section("capture", 3, () -> CaptureGameTest.run(context, world, mod, this::check)),
                new Section("screenshot", 1, () -> ScreenshotGameTest.run(context, mod, this::check)),
                new Section("slot_marks", 225, () -> new SlotMarksGameTest(context, world, mod, this::check).run()),
                new Section("menus", 16, () -> menus(context, world, mod)),
                new Section("pause_menu", 38, () -> pauseMenu(context, mod)),
                new Section("waypoint_transfer", 1, () -> waypointTransfer(context, mod)),
                new Section("guide_line", 1, () -> guideLine(context, mod)),
                new Section("world_shapes", 5, () -> worldShapes(context, mod)),
                new Section("editor", 41, () -> editor(context, world, mod)),
                new Section("tab_widgets", 3, () -> tabWidgets(context, mod)),
                new Section("carpets", 7, () -> carpets(context, mod)),
                new Section("island_sky", 2, () -> islandSky(context, mod)),
                new Section("axe_trail", 1, () -> axeTrail(context, mod)),
                new Section("whip_trails", 1, () -> whipTrails(context, mod)),
                new Section("settings", 56, () -> settings(context, mod)),
                new Section("game_ui", 36, () -> gameUi(context, world)),
                new Section("chat", 15, () -> chat(context, world)),
                new Section("chat_copy", 11, () -> new ChatCopyGameTest(context, world, mod, this::check).run()),
                new Section("chat_history", 3, () -> chatHistory(context, world)),
                new Section("npc_dialogue", 157, () -> npcDialogue(context, world)),
                new Section("looks", 150, () -> looks(context, world, mod)),
                new Section("moments_overhaul", 400, () -> new MotionSheets(context, mod, this::check).moments("overhaul")),
                new Section("moments_lite", 130, () -> new MotionSheets(context, mod, this::check).moments("lite")),
                new Section("moments_classic", 130, () -> new MotionSheets(context, mod, this::check).moments("classic")),
                new Section("motion", 150, () -> motion(context, world, mod, MotionSheets::menus)),
                new Section("motion_styles", 260, () -> motion(context, world, mod, MotionSheets::styles)),
                new Section("tooltips", 18, () -> new TooltipGameTest(context, world, mod, this::check).run(false)),
                new Section("armor_color", 1, () -> armorColor(context, mod)),
                new Section("tooltip_scroll", 13, () -> new TooltipScrollGameTest(context, world, mod, this::check).run()),
                new Section("menu_scale", 16, () -> new MenuScaleGameTest(context, world, mod, this::check).run()),
                new Section("entity_capture", 25, () -> new EntityCaptureGameTest(context, world, mod, this::check).run()),
                new Section("item_card_parts", 12, () -> new ItemCardPartsGameTest(context, world, mod, this::check).run()),
                new Section("notices_privacy", 45, () -> new NoticesGameTest(context, world, mod, this::check).run()),
                new Section("quiet_screen", 40, () -> new QuietScreenGameTest(context, world, mod, this::check).run()),
                new Section("in_play", 200, () -> new InPlayGameTest(context, world, mod, this::check).run()),
                new Section("hooks_fail", 15, () -> new HookFailGameTest(context, world, mod, this::check).run()),
                new Section("warp_wipe", 40, () -> new WarpWipeGameTest(context, world, mod, this::check, report::add).run()));
    }

    /** One section on a fresh scene. A section that stops half-way is a failure, and the others still run. */
    private void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod, Section section) {
        long start = System.nanoTime();
        int failed = failures.size();
        LOG.info("SECTION {}", section.name());
        scene(context, world, mod);
        try {
            section.run().run();
        } catch (RuntimeException | AssertionError e) {
            LOG.error("{} stopped", section.name(), e);
            check(section.name() + " runs to its end (" + e + ")", false);
            context.waitTick(); // a game that is gone stops the test here
        }
        String time = String.format(java.util.Locale.ROOT, "TIME %s %.1f s", section.name(), (System.nanoTime() - start) / 1e9);
        report.add(time);
        LOG.info(time);
        if (failures.size() > failed) {
            report.add("in " + section.name() + ": " + failures.subList(failed, failures.size()));
        }
    }

    /** What every section starts from: standing in the Garden with its sidebar, no screen open, the three usual cards, fixed prices. */
    private void scene(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        context.setScreen(() -> null);
        for (String command : List.of("title @a clear", "gamemode creative @a", "effect clear @a",
                "title @a actionbar \"§c1450/1450❤     §b1290/1290✎ Mana\"")) {
            world.getServer().runCommand(command);
        }
        sidebar(world, SIDEBAR);
        context.runOnClient(client -> {
            // Taking the creative inventory away by setScreen leaves its container open, unlike a player's Escape.
            if (client.player.containerMenu != client.player.inventoryMenu) {
                client.player.closeContainer();
            }
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden"));
            // The test pauses the game between steps, which the connection card reads as a server
            // stall: its card is happening here, never in play. It is not one of the default cards.
            mod.kernel().settings().set(io.github.maltenn.skyblockultimate.features.everyday.ConnectionMonitor.HUD, false);
            // Not the editor's first open: its hint and drawer would lie over the cards.
            mod.kernel().settings().set(HudEditorScreen.HINT_SEEN, true);
            mod.kernel().settings().set(HudEditorScreen.DRAWER_OPEN, false);
            // Nothing is downloaded, so prices would only be there after another section had set them.
            TooltipGameTest.prices(mod);
            usualCards(mod);
            mod.hud().runtime().preview(Set.of(CLOCK, SKILL, GARDEN));
            mod.hud().runtime().wake();
        });
        context.waitTicks(5);
    }

    /** Sounds, the ground under the crosshair, custom profit lists and the diagnostics, all by command. */
    private void soundsAndCommands(ClientGameTestContext context, SkyblockUltimateClient mod) {
        context.runOnClient(client -> {
            var played = new java.util.ArrayList<String>();
            var listener = mod.services().alerts().listen(new SoundLibrary.Listener() {
                public void played(SoundChoice choice) { played.add(choice.spec()); }
                public void missing(String name, String route) { played.add("missing"); }
                public void rescanned(long files) {}
            });
            try {
                client.getConnection().sendCommand("sbu sound list");
                client.getConnection().sendCommand("sbu sound play game:entity.experience_orb.pickup 60% 1.5");
                client.getConnection().sendCommand("sbu sound play file:../unsafe.ogg");
                check("sound preview accepts game id and rejects traversal",
                        played.equals(List.of("game:minecraft:entity.experience_orb.pickup 0.6 1.5")));
            } finally {
                listener.close();
            }
            Sounds sounds = mod.kernel().services().get(Sounds.class);
            check("sound quiet available", sounds.quietAvailable());
            String flap = "minecraft:entity.phantom.flap";
            String ambient = "minecraft:entity.phantom.ambient";
            long flaps = sounds.quieted(Set.of(flap));
            long cries = sounds.quieted(Set.of(ambient));
            var player = client.player;
            var view = mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.world.PlayerPosition.class);
            float pitch = player.getXRot();
            try {
                player.setXRot(90);
                check("aim hits ground at feet", view.aim(24).orElseThrow().distanceTo(view.feet().orElseThrow()) < .01);
                player.setXRot(-90);
                check("aim misses sky", view.aim(24).isEmpty());
            } finally {
                player.setXRot(pitch);
            }
            Runnable beat = () -> client.getSoundManager().play(new SimpleSoundInstance(
                    SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1, 1, player.getRandom(),
                    player.getX(), player.getY(), player.getZ()));
            try (var _ = sounds.quiet(Map.of(flap, 0, ambient, 60_000))) {
                for (int i = 0; i < 2; i++) {
                    beat.run();
                    client.getSoundManager().play(new SimpleSoundInstance(
                            SoundEvents.PHANTOM_AMBIENT, SoundSource.HOSTILE, 1, 1, player.getRandom(),
                            player.getX(), player.getY(), player.getZ()));
                }
                check("sound quiet mutes listed id", sounds.quieted(Set.of(flap)) == flaps + 2);
                check("sound quiet thins with gap", sounds.quieted(Set.of(ambient)) == cries + 1);
            }
            beat.run();
            check("sound quiet released on close", sounds.quieted(Set.of(flap)) == flaps + 2);
            var previousLocation = mod.session().location();
            var legs = net.minecraft.world.entity.EquipmentSlot.LEGS;
            var previousLeggings = player.getItemBySlot(legs);
            try {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
                var profitLists = io.github.maltenn.skyblockultimate.api.setting.Setting.text(
                        "everyday.custom_profit.trackers", "");
                String previousLists = mod.kernel().settings().get(profitLists);
                String previousClipboard = client.keyboardHandler.getClipboard();
                try {
                    mod.kernel().settings().set(profitLists, """
                            [{"id":"sample","name":"Sample","items":{"COAL":"inherit"},"price":"sell","places":{}}]
                            """);
                    client.getConnection().sendCommand("sbu profit price Sample Coal 25");
                    check("custom profit command changes local list",
                            mod.kernel().settings().get(profitLists).contains("\"COAL\":\"25\""));
                    client.getConnection().sendCommand("sbu profit copy Sample");
                    check("profit code on clipboard", client.keyboardHandler.getClipboard().startsWith("sbu-profit1:"));
                    client.getConnection().sendCommand("sbu profit paste");
                    check("profit paste finds a free name", mod.kernel().settings().get(profitLists).contains("Sample 2"));
                    check("My profit accepts clicks", mod.hud().runtime().click(Id.of("everyday.custom_profit")));
                } finally {
                    mod.kernel().settings().set(profitLists, previousLists);
                    client.keyboardHandler.setClipboard(previousClipboard);
                }
                String pants = "MUSIC_PANTS";
                player.setItemSlot(legs, skyblockItem(Items.LEATHER_LEGGINGS, pants, "Stereo Pants"));
                check("worn sound hook available", sounds.quietWornAvailable());
                var center = net.minecraft.world.phys.Vec3.atCenterOf(player.blockPosition());
                java.util.function.DoubleConsumer harp = offset -> client.getSoundManager().play(
                        new SimpleSoundInstance(SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.BLOCKS,
                                1, 1, player.getRandom(), center.x() + offset, center.y(), center.z()));
                long before = sounds.quietedWorn(pants);
                var rule = new Sounds.WornSource(Set.of("block.note_block.harp"), pants, 5, false, true);
                try (var _ = sounds.quietWorn(rule)) {
                    harp.accept(0);
                    check("worn harp muted", sounds.quietedWorn(pants) == before + 1);
                    harp.accept(.25);
                    harp.accept(12);
                    check("off-centre and distant harps play", sounds.quietedWorn(pants) == before + 1);
                }
                harp.accept(0);
                check("worn filter released", sounds.quietedWorn(pants) == before + 1);
            } finally {
                player.setItemSlot(legs, previousLeggings);
                previousLocation.ifPresentOrElse(mod.session()::accept,
                        () -> mod.session().accept(new Facts.Connection(true)));
            }
            client.getConnection().sendCommand("sbu diagnostics copy");
            String reportText = client.keyboardHandler.getClipboard();
            check("diagnostics copied full report", reportText.startsWith("Skyblock Ultimate")
                    && reportText.contains("== Versions =="));
            check("diagnostics hid account name", !reportText.contains(client.getUser().getName()));
        });
    }

    /** The game's own HUD parts are measured, and our HUD draws beside them. */
    private void vanillaHud(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        for (String command : List.of(
                "bossbar add sbu:test \"" + BOSS_EVENT + "\"",
                "bossbar set sbu:test players @a",
                "effect give @a minecraft:speed 300 0",
                "effect give @a minecraft:slowness 300 0")) {
            world.getServer().runCommand(command);
        }
        sidebar(world, SIDEBAR);
        context.waitTicks(10);
        world.getServer().runCommand("title @a actionbar \"§c1450/1450❤     "
                + "§b-150 Mana (§6Wither Impact§b)     §73/7 Secrets     §b1290/1290✎ Mana\"");
        // The Rift's dance room (SkyHanni DanceRoomHelper.kt).
        world.getServer().runCommand("title @a subtitle \"§aKeep it up!\"");
        world.getServer().runCommand("title @a title \"§aMove!\"");
        context.waitTicks(10);

        VanillaLayout.State state = context.computeOnClient(client -> mod.hud().vanilla().state());
        report.add("measured: " + state);
        check("boss bar counted", state.bossBars() == 1);
        check("sidebar lines counted", state.sidebarLines() == SIDEBAR.size());
        check("sidebar width measured", state.sidebarWidth() > 0);
        // Round 5: potion effects are never displayed by default, so they take no room either.
        check("hidden effects take no room", state.beneficialEffects() == 0 && state.harmfulEffects() == 0);
        check("potion effects are hidden by default", VanillaStyle.effectsHidden());
        context.computeOnClient(client -> {
            mod.kernel().settings().set(VanillaStyle.POTION_EFFECTS, true);
            return null;
        });
        context.waitTicks(3);
        VanillaLayout.State shown = context.computeOnClient(client -> mod.hud().vanilla().state());
        check("good and bad effects counted when shown", shown.beneficialEffects() == 1 && shown.harmfulEffects() == 1);
        context.takeScreenshot("sbu-r5-effects-shown");
        context.computeOnClient(client -> {
            mod.kernel().settings().reset(VanillaStyle.POTION_EFFECTS);
            return null;
        });
        context.waitTicks(3);
        context.takeScreenshot("sbu-r5-effects-hidden");
        check("action bar measured", state.actionBarWidth() > 0);
        check("title and subtitle measured", state.titleWidth() > 0 && state.subtitleWidth() > 0);
        check("vanilla measurement never failed", mod.hud().vanilla().failures() == 0);
        Map<VanillaElement, Rect> rects = context.computeOnClient(client ->
                mod.hud().vanilla().at(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight()));
        check("every vanilla element has a position", rects.size() == VanillaElement.values().length);
        report.add("rects: " + rects);

        long framesBefore = mod.hud().frames();
        context.waitTicks(10);
        check("HUD draws in the world", mod.hud().frames() > framesBefore);
        report.add("item list: " + mod.items().status());
        report.add("downloads: " + FixedDownloads.status());
        check("the item list is the kept copy, nothing is downloaded", mod.items().catalog().size() > 5000);
        check("SkyBlock item read from a stack's custom data",
                context.computeOnClient(client -> SelfTest.readsSkyblockItem(mod)));
    }

    /** A waypoint's beam, box and label, and a pet's own picture. */
    private void worldShapes(ClientGameTestContext context, SkyblockUltimateClient mod) {
        // World shapes (waypoint beam, box and label) a few blocks in front of the player.
        WorldShapeRenderer.drawAnywhere = true;
        long shapeFramesBefore = WorldShapeRenderer.frames();
        WorldShapes.Handle shapes = context.computeOnClient(client -> {
            var p = client.player.position();
            Waypoint w = new Waypoint("Test", (int) Math.floor(p.x) + 3, (int) Math.floor(p.y), (int) Math.floor(p.z) + 3,
                    0xFF55FFFF);
            return mod.services().worldShapes().add(List.of(
                    new Shape.Outline(Box.block(w.x(), w.y(), w.z()), w.argb(), true, true),
                    new Shape.Beam(w.center(), w.argb()),
                    new Shape.Label(w.center().add(0, 1.5, 0), w.name(), w.argb(), true, true)));
        });
        context.waitTicks(10);
        check("world shapes draw", WorldShapeRenderer.frames() > shapeFramesBefore);
        check("world shapes never failed", WorldShapeRenderer.failures() == 0);
        frameShot(context, "sbu-gametest-world-shapes");
        context.computeOnClient(client -> {
            shapes.close();
            return null;
        });
        // A label one block away, and a pet's own picture instead of the plain pet head (#763).
        WorldShapes.Handle near = context.computeOnClient(client -> {
            var look = client.player.getLookAngle();
            var eye = client.player.getEyePosition().add(look.x * 1.5, look.y * 1.5, look.z * 1.5);
            return mod.services().worldShapes().add(List.of(new Shape.Label(
                    new io.github.maltenn.skyblockultimate.api.world.Vec3(eye.x, eye.y, eye.z), "Hideonleaf",
                    0xFF55FF55, true, true), new Shape.Label(new io.github.maltenn.skyblockultimate.api.world.Vec3(
                            eye.x - look.x * 12, eye.y - look.y * 12, eye.z - look.z * 12), "Behind you",
                    0xFF55FF55, true, true)));
        });
        check("a pet's picture is learned from the pet", context.computeOnClient(client -> {
            boolean learned = SelfTest.learnsPetSkin(mod);
            mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.alert.Alerts.class)
                    .notice("PET:GUARDIAN", "Guardian", 2);
            return learned;
        }));
        check("news makes no card until small notices are on", context.computeOnClient(client ->
                mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class)
                        .get(Id.of("sbu.alert.toast_0")).isEmpty()));
        context.runOnClient(client -> {
            mod.kernel().settings().override(io.github.maltenn.skyblockultimate.core.alert.AlertCenter.CARDS, true);
            mod.services().alerts().notice("PET:GUARDIAN", "Guardian of the pet", 2);
        });
        context.waitTicks(10);
        check("a mark behind the player is not built", WorldShapeRenderer.unseen() >= 1);
        frameShot(context, "sbu-gametest-near-label-and-pet");
        context.computeOnClient(client -> {
            near.close();
            return null;
        });
        context.waitTicks(60); // the small notice is gone before the editor checks which cards overlap
        context.runOnClient(client -> mod.kernel().settings().clearOverride(
                io.github.maltenn.skyblockultimate.core.alert.AlertCenter.CARDS));
        WorldShapeRenderer.drawAnywhere = false;
    }

    /** The HUD editor as a new player finds it, its activities, and dragging a card. */
    private void editor(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        // The boss bar of vanilla_hud, where that ran before: with it, all dungeon cards at once need more room than there is.
        world.getServer().runCommand("bossbar set sbu:test visible false");
        context.waitTicks(5);
        context.computeOnClient(client -> {
            // As a new player: the first open shows the hint and the list at the side (round 11).
            mod.kernel().settings().reset(HudEditorScreen.HINT_SEEN);
            mod.kernel().settings().reset(HudEditorScreen.DRAWER_OPEN);
            return null;
        });
        context.setScreen(() -> new HudEditorScreen(mod.hud()));
        context.waitTicks(10);
        boolean editorOpen = context.computeOnClient(client -> client.gui.screen() instanceof HudEditorScreen);
        check("HUD editor opens in a world", editorOpen);
        check("the first open shows the list at the side", context.computeOnClient(client ->
                editorScreen(client) != null && editorScreen(client).chrome().widgetListOpen()));
        check("the first open marks the hint as seen", context.computeOnClient(client ->
                mod.kernel().settings().get(HudEditorScreen.HINT_SEEN)));
        check("the editor never lists the mod's own panels", context.computeOnClient(client -> {
            var e = editorScreen(client).editor();
            return !e.widgets().contains(Id.of("sbu.data_notices")) && !e.widgets().contains(Id.of("sbu.recording_guide"))
                    && editorScreen(client).chrome().buttons().stream()
                            .noneMatch(b -> b.target() != null && b.target().value().startsWith("sbu.")
                                    && !b.target().value().startsWith("sbu.alert"));
        }));
        context.getInput().setCursorPos(0, 0);
        context.takeScreenshot("sbu-gametest-editor-first-open");
        activities(context, mod);
        hudEditor(context, mod);
        context.setScreen(() -> null);
        world.getServer().runCommand("bossbar set sbu:test visible true");
    }

    /** The settings screen, and clicks on it. */
    private void settings(ClientGameTestContext context, SkyblockUltimateClient mod) {
        context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                mod.hud().kernel(), mod.hud(), ""));
        context.waitTicks(10);
        context.takeScreenshot("sbu-gametest-settings");
        context.setScreen(() -> null);
        context.waitTicks(3);
        settingsScreen(context, mod);
        context.setScreen(() -> null);
        context.waitTicks(5);
        context.computeOnClient(client -> {
            resetLayout(mod);
            mod.hud().runtime().preview(java.util.Set.of());
            return null;
        });
    }

    /**
     * {@code gradlew :platform:runClientGameTest -PsbuBars}: the health and mana bars alone (round 7),
     * every state at GUI scales 2, 3 and 4, for judging them zoomed in without the whole run.
     */
    private void barsOnly(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            context.computeOnClient(client -> {
                client.gui.hud.getChat().clearMessages(false);
                return null;
            });
            // An XP level, so the level number between the bars is in the shots.
            world.getServer().runCommand("experience set @a 30 levels");
            world.getServer().runCommand("experience set @a 60 points");
            int before = context.computeOnClient(client -> client.options.guiScale().get());
            for (int scale : new int[] {2, 3, 4}) {
                guiScale(context, scale);
                statBars(context, world, "-scale" + scale);
            }
            context.runOnClient(client -> {
                client.options.guiScale().set(before);
                client.resizeGui();
            });
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** A mining event's boss bar as the server names it (SkyHanni MiningEventTracker.kt). */
    static final String BOSS_EVENT = "§e§lPASSIVE EVENT §b§l2X POWDER §e§lRUNNING FOR §a§l06:34";

    /**
     * Hypixel's scoreboard as our live recordings show it (testkit recordings/live, 2026-12-14):
     * the title, the order, the blank lines and the colours. The location icon is the text symbol
     * from before Hypixel's resource pack drew it, because the test has no such pack;
     * {@link #scoreboardScenes} also feeds the glyph the server sends now.
     */
    static final List<String> SIDEBAR = List.of("§712/15/26 §8m22DG", "  ", " Late Winter 14th",
            " §710:40pm §e☀", " §7⏣ §bVillage", "   ", "§fPurse: §68,412,906", "§fBits: §b14,250", "    ",
            "§fObjective", "§eTalk to the Elder", "     ", "§ewww.hypixel.net");
    static final List<String> SIDEBAR_SLAYER = List.of("§712/14/26 §8m13DV", "  ", " Winter 18th",
            " §74:30am §b☽", " §7\ue067 §cGraveyard", "   ", "§fPurse: §623,056,953 §e(+5)", "§fBits: §b16,278", "    ",
            "§fSlayer Quest", "§5Revenant Horror V", " §7(§e1,777§7/§c10k§7) Combat XP", "     ", "§ewww.hypixel.net");
    static final List<String> SIDEBAR_GARDEN = List.of("§712/14/26 §8m74K", "  ", " Winter 18th",
            " §71:20pm §e☀", " §7\ue067 §aThe Garden", "   §aPlot §7- §b14", "   ", "§fPurse: §623,056,953",
            "§fBrass: §c4,432", "§fSowdust: §2287,461", "    ", "§fObjective §e§l⬈", "§eClaim the Stone Pickaxe",
            "     ", "§ewww.hypixel.net");

    /** Shows {@code lines} on the sidebar, top to bottom, under the server's title. */
    static void sidebar(TestSingleplayerContext world, List<String> lines) {
        var server = world.getServer();
        server.runCommand("scoreboard objectives remove sbu");
        server.runCommand("scoreboard objectives add sbu dummy \"§e§lSKYBLOCK\"");
        server.runCommand("scoreboard objectives setdisplay sidebar sbu");
        for (int i = 0; i < lines.size(); i++) {
            server.runCommand("scoreboard players set line" + i + " sbu " + (lines.size() - i));
            server.runCommand("scoreboard players display name line" + i + " sbu \"" + lines.get(i) + "\"");
        }
    }

    /** {@code gradlew :platform:runClientGameTest -PsbuScoreboard}: the scoreboard alone (round 8). */
    private void scoreboardOnly(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            sidebar(world, SIDEBAR);
            island(context, "garden", "Garden");
            context.waitTicks(20);
            scoreboardStyles(context, world);
            scoreboardScenes(context, world);
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code gradlew :platform:runClientGameTest -PsbuNpc}: the NPC dialogue box and its portraits alone. */
    private void npcOnly(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            island(context, "hub", "Hub");
            npcDialogue(context, world);
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    private void editorOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            sidebar(world, SIDEBAR);
            island(context, "hub", "Hub");
            context.waitTicks(20);
            context.setScreen(() -> new HudEditorScreen(mod.hud()));
            context.waitTicks(10);
            activities(context, mod);
            context.setScreen(() -> null);
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** Motion sheets that open a chest: {@code sheets} gets how to open and how to close it. */
    private interface ChestSheets {
        void run(MotionSheets sheets, Runnable openChest, Runnable closeChest);
    }

    /** The contact sheets of how the menus move (round 8). */
    private void motion(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            ChestSheets which) {
        which.run(new MotionSheets(context, mod, this::check), () -> {
            java.util.Set<Integer> filler = new java.util.HashSet<>();
            for (int i = 0; i < 54; i++) {
                if (!BUTTONS.containsKey(i)) {
                    filler.add(i);
                }
            }
            ContainerStyle.forceSkyblockMenu(Optional.of(new MenuLayout("skyblock_menu", MenuLayout.Kind.BUTTONS, filler)));
            open(context, world, skyblockMenu(), 6, "SkyBlock Menu");
        }, () -> {
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            ContainerStyle.clearForcedMenu();
        });
    }

    /**
     * {@code gradlew :platform:runClientGameTest -PsbuMotion}: the title and pause menus and the
     * motion contact sheets, without the rest.
     */
    private void motionOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        titleScreen(context, mod);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            // As in the whole test: a card belongs to its feature, which runs only on SkyBlock.
            context.runOnClient(client -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden")));
            context.waitTicks(5);
            motion(context, world, mod, MotionSheets::run);
            pauseMenu(context, mod);
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuTooltips}: every item card, look and GUI scale, without the whole run. */
    private void tooltipsOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            new TooltipGameTest(context, world, mod, this::check).run(true);
            armorColor(context, mod);
            new TooltipScrollGameTest(context, world, mod, this::check).run();
            new MenuScaleGameTest(context, world, mod, this::check).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuCritique=<GUI scale>}: a picture of every screen in every look at one size. */
    private void critique(ClientGameTestContext context, SkyblockUltimateClient mod, int scale) {
        if (CritiqueSheets.EVERYTHING) {
            CardSheet.collect(context, mod);
            context.runOnClient(client -> mod.kernel().features().refresh());
        }
        var sheets = new CritiqueSheets(context, mod, scale);
        if (CritiquePages.ONLY.isEmpty()) sheets.title();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            sheets.world(world);
        }
        if (scale == 2 && CritiquePages.ONLY.isEmpty()) {
            // In a world of its own: the first one is still on the server the pictures above were made with.
            try (TestSingleplayerContext world = context.worldBuilder().create()) {
                context.waitTicks(60);
                world.getServer().runCommand("weather clear");
                check("the sheet shows every area's cards", sheets.cards() > 100);
            }
        }
        List<String> errors = context.computeOnClient(client -> mod.kernel().features().health().stream()
                .filter(h -> h.lastError().isPresent()).map(h -> h.id().value() + " " + h.lastError().get()).toList());
        check("no feature fails on any sheet " + errors, errors.isEmpty());
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** Minecraft in another language, as a player who picked it in the options has it. */
    private static void speak(ClientGameTestContext context, String language) {
        var reload = context.computeOnClient(client -> {
            client.options.languageCode = language;
            client.getLanguageManager().setSelected(language);
            return client.reloadResourcePacks();
        });
        context.waitFor(client -> reload.isDone(), 2400);
        context.waitTicks(20);
    }

    /** {@code -PsbuFirst}: only a new player's first hours, in every look. */
    private void firstOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            new FirstHoursGameTest(context, world, mod, this::check).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuNotes}: only the in-game notes. */
    private void notesOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            new NotesGameTest(context, world, mod, this::check).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** The title screen starts every feature once, a little per tick, so that the settings open without a wait. */
    private void featureCards(ClientGameTestContext context, SkyblockUltimateClient mod) {
        if (!context.computeOnClient(client -> client.gui.screen() instanceof TitleScreen)) {
            context.setScreen(() -> new TitleScreen(false)); // with -PsbuMods another mod may greet the player first
        }
        int waited = 0;
        while (!context.computeOnClient(client -> mod.kernel().features().introduce(0)) && waited < 1200) {
            context.waitTicks(10);
            waited += 10;
        }
        check("the title screen has started every feature once (after " + waited + " more ticks)", waited < 1200);
        List<String> errors = context.computeOnClient(client -> mod.kernel().features().health().stream()
                .filter(h -> h.lastError().isPresent()).map(h -> h.id().value() + " " + h.lastError().get()).toList());
        check("no feature fails on the title screen " + errors, errors.isEmpty());
    }

    /** {@code -PsbuSlots}: only the marks on slots, the commands features add, the Share and prompt keys, the sound picker and what is in sight. */
    private void slotsOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            RecipeBookGameTest.names(context, mod, this::check);
            new SlotMarksGameTest(context, world, mod, this::check).run();
            new ShareKeyGameTest(context, mod, this::check).run();
            new ShortbowOverlayGameTest(context, world, mod, this::check).run();
            new InputGameTest(context, world, mod, this::check, report::add).chatMarks(true);
            new SmoothSwapGameTest(context, world, mod, this::check).run();
            new HeldItemGameTest(context, world, mod, this::check).run();
            new HudFixGameTest(context, world, mod, this::check).run();
            ScreenshotGameTest.run(context, mod, this::check);
            new PromptKeyGameTest(context, world, mod, this::check).run();
            new CommandOfferGameTest(context, world, mod, this::check).run();
            new ItemsHelpGameTest(context, world, mod, this::check).run();
            new StorageGameTest(context, world, mod, this::check).run();
            new WardrobeGameTest(context, world, mod, this::check).run();
            new SightGameTest(context, world, mod, this::check).run();
            new LeashGameTest(context, world, mod, this::check).run();
            new RoomCleanupGameTest(context, world, mod, this::check).run();
            new HorsezookaGameTest(context, mod, this::check).run();
            new EntityLooksGameTest(context, mod, this::check).run();
            new DungeonSightGameTest(context, world, mod, this::check).run();
            new RoomMarksGameTest(context, world, mod, this::check).run();
            new GreenhouseGameTest(context, world, mod, this::check).run();
            new BarsGameTest(context, world, mod, this::check).run();
            new ListsGameTest(context, mod, this::check).run();
            new NewScreensGameTest(context, world, mod, this::check).run();
            new StudioGameTest(context, mod, this::check).run();
            new OnlineGameTest(context, mod, this::check).run();
            capeGuard(context, world, mod);
            pestWarpKey(context, mod);
            new WorldMarksGameTest(context, world, mod, this::check).run();
            new AreaListGameTest(context, mod, this::check).run();
            new WalkedPathGameTest(context, world, mod, this::check).run();
            new EtherwarpGameTest(context, world, mod, this::check).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuTerrain}: only ground that stays in view after the server drops it (docs/performance.md). */
    private void terrainOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        if ("cost".equals(System.getProperty("sbu.gametest.terrain.part"))) {
            terrainCost(context, mod);
            return;
        }
        FarTerrainGameTest.wakeBobby(context);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            new FarTerrainGameTest(context, world, mod, this::check, report::add).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuTerrain=cost}: what far terrain costs, on ordinary terrain. */
    private void terrainCost(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var worlds = context.worldBuilder().adjustSettings(settings -> {
            settings.setWorldType(settings.getNormalPresetList().getFirst());
            settings.setSeed("1374");
        });
        try (TestSingleplayerContext world = worlds.create()) {
            context.waitTicks(60);
            new FarTerrainCostTest(context, world, mod, this::check, report::add).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -Dsbu.gametest.ground=true}: ways over the ground itself, on ordinary terrain. */
    private void groundOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var worlds = context.worldBuilder().adjustSettings(settings -> {
            settings.setWorldType(settings.getNormalPresetList().getFirst());
            settings.setSeed("1612");
        });
        try (TestSingleplayerContext world = worlds.create()) {
            context.waitTicks(60);
            new GroundWayGameTest(context, world, mod, this::check, report::add).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuCrowd}: only the armor stand crowd and what it costs (docs/performance.md). */
    private void crowdOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            new CrowdGameTest(context, world, mod, this::check, report::add).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuMarks}: only what our marks and an ordinary world cost (docs/own-cost.md). */
    private void marksOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            new MarksGameTest(context, world, mod, this::check, line -> {
                report.add(line);
                System.out.println(line);
            }).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuShaders}: only Smart skip's shadows and our marks with a shader pack (docs/testing.md). */
    private void shadersOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(100);
            new ShaderGameTest(context, world, mod, this::check, report::add).run();
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** {@code -PsbuSetup}: only the first-launch setup, every page in every look and at several GUI scales. */
    private void setupOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            world.getServer().runCommand("time set 4000");
            world.getServer().runCommand("gamerule show_advancement_messages false");
            new SetupGameTest(context, mod, this::check).run(true);
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /**
     * {@code -PsbuWebsite}: the website's comparison, one farm and one camera in four states: the mod's
     * features, HUD and looks all off ("vanilla"), then Classic, Lite and Overhaul. No NPC portraits.
     */
    private void websiteShots(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        var hud = mod.hud().runtime();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            var server = world.getServer();
            context.waitTicks(60);
            for (String command : List.of("time set 4000", "weather clear", "gamemode survival @a",
                    "fill -30 -61 -40 30 -61 6 minecraft:grass_block", "fill -14 -61 -34 14 -61 -2 minecraft:farmland[moisture=7]",
                    "fill -14 -60 -34 14 -60 -2 minecraft:wheat[age=7]", "fill -1 -61 -34 1 -61 -2 minecraft:dirt_path",
                    "fill -1 -60 -34 1 -60 -2 minecraft:air", "fill -15 -60 -35 -15 -60 -2 minecraft:oak_fence",
                    "fill 15 -60 -35 15 -60 -2 minecraft:oak_fence", "fill -15 -60 -35 15 -60 -35 minecraft:oak_fence",
                    "fill 6 -60 -48 16 -55 -40 minecraft:spruce_planks", "fill 5 -54 -49 17 -54 -39 minecraft:dark_oak_planks",
                    "fill 7 -53 -47 15 -53 -41 minecraft:dark_oak_planks", "fill 10 -60 -40 11 -58 -40 minecraft:air",
                    "fill 8 -58 -40 8 -57 -40 minecraft:glass", "fill 14 -58 -40 14 -57 -40 minecraft:glass",
                    "place feature minecraft:oak -10 -60 -42", "place feature minecraft:oak -20 -60 -30",
                    "place feature minecraft:birch 22 -60 -32", "place feature minecraft:oak -4 -60 -50",
                    "kill @e[type=item]", "clear @a", "tp @a 0.5 -60 1.5 180 8",
                    "give @a minecraft:diamond_hoe[custom_name={text:\"Euclid's Wheat Hoe\",color:\"gold\",italic:false}] 1")) {
                server.runCommand(command);
            }
            server.runCommand(swordCommand().replace("," + tray("Lowest BIN: 1,249,000"), "").replace(
                    "," + tray("NPC sell: 100,000"), "").replace("," + tray("Sack: 12"), "").replace(
                    "," + tray("Craft cost: 1,180,000"), ""));
            sidebar(world, SIDEBAR_GARDEN);
            island(context, "garden", "Garden");
            context.runOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.LevelPlate.preview(new long[] {246, 64}));
            context.waitTicks(40);
            if (COST) {
                context.runOnClient(client -> client.getConnection().sendCommand("sbu cost"));
                context.waitTicks(220);
            }
            for (String look : List.of("vanilla", "classic", "lite", "overhaul")) {
                boolean none = look.equals("vanilla");
                context.runOnClient(client -> {
                    Looks.choose(settings, none ? "classic" : look);
                    settings.set(io.github.maltenn.skyblockultimate.features.everyday.EventTimers.SOON_MINUTES, 0L);
                    settings.set(io.github.maltenn.skyblockultimate.features.everyday.ConnectionMonitor.HUD, false);
                    settings.set(io.github.maltenn.skyblockultimate.features.everyday.CollectionLog.BANNER, "off"); // the drop is sample chat
                    for (var module : mod.kernel().modules()) {
                        for (FeatureDescriptor feature : module.features()) {
                            settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(feature.id().value() + ".enabled", feature.enabledByDefault()),
                                    !none && feature.enabledByDefault() && !feature.id().value().contains("equipment"));
                        }
                    }
                    mod.kernel().features().refresh();
                    ChatStyle.reset();
                    client.gui.hud.getChat().clearMessages(false);
                    hud.preview(none ? java.util.Set.of() : java.util.Set.of(SKILL, GARDEN));
                    hud.wake(none ? java.util.Set.of() : java.util.Set.of(SKILL));
                });
                for (String line : List.of("§9Party §8> §b[MVP§c+§b] BlueWisp§f: ready?",
                        "§2Guild > §b[MVP§d+§b] Corvid §e[Em]§f: guild meeting at 8",
                        "§6§lRARE DROP! §9Summoning Eye §b(+246% ✯ Magic Find)", "§aYou sold §fEnchanted Bread §afor §65 coins§a!")) {
                    server.runCommand("tellraw @a \"" + line + "\"");
                }
                server.runCommand("title @a actionbar \"§c1450/1450❤     §a612❈ Defense     §b1290/1290✎ Mana\"");
                context.waitTicks(15);
                clearToasts(context);
                shot(context, look, "hud");
                context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
                context.getInput().setCursorPos(0, 0);
                context.waitTicks(15);
                shot(context, look, "pause");
                context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
                context.waitTicks(15);
                shot(context, look, "chat");
                context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
                context.waitTicks(8);
                double[] sword = slotCentre(context, 1, true);
                if (sword != null) {
                    context.getInput().setCursorPos(sword[0], sword[1]);
                }
                context.waitTicks(15);
                shot(context, look, "tooltip");
                if (COST) {
                    context.getInput().setCursorPos(0, 0);
                    open(context, world, skyblockMenu(), 6, "SkyBlock Menu");
                    context.waitTicks(15);
                    shot(context, look, "menu");
                    server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
                    context.waitTicks(5);
                }
                context.setScreen(() -> null);
                context.waitTicks(5);
            }
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    private static final boolean COST = Boolean.getBoolean("sbu.gametest.cost");

    /** The website's picture, or with {@code -PsbuCost} what a frame of it costs. */
    private void shot(ClientGameTestContext context, String look, String scene) {
        if (COST) {
            if (scene.equals("hud")) {
                check("rectangles lie where they were drawn, " + look, context.computeOnClient(
                        client -> UiCost.rectangles(client, mod().hud().painter())));
            }
            UiCost.measure(context, look + " " + scene, report);
        }
        context.takeScreenshot("sbu-website-" + look + "-" + scene);
    }

    private static void island(ClientGameTestContext context, String mode, String map) {
        context.computeOnClient(client -> {
            mod().session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "SKYBLOCK", null, mode, map));
            return null;
        });
        context.waitTicks(2);
    }

    /**
     * The scoreboard over open sky, in a dark cave and before snow, then the server's other lines on
     * it: each number keeps its word.
     */
    private void scoreboardScenes(ClientGameTestContext context, TestSingleplayerContext world) {
        context.computeOnClient(client -> {
            var hud = mod().hud();
            if (hud.runtime().widgets().contains(CLOCK)) {
                hud.layout().put(null, CLOCK, hud.runtime().defaultLayout(CLOCK).withHidden(true));
            }
            client.gui.hud.getChat().clearMessages(false);
            return null;
        });
        var server = world.getServer();
        server.runCommand("kill @e[type=item]"); // the leaves' drops
        boardShots(context, "sky");
        check("the scoreboard names every number: " + SidebarStyle.report(), SidebarStyle.report().equals("Village | 10:40pm ☀  "
                + "Late Winter 14th | Purse: 8,412,906 | Bits: 14,250 | Objective | Talk to the Elder"));
        // A cave around the player: deepslate, ores and one light.
        server.runCommand("execute at @p run fill ~-9 ~-1 ~-9 ~9 ~6 ~9 minecraft:deepslate");
        server.runCommand("execute at @p run fill ~-8 ~ ~-8 ~8 ~5 ~8 minecraft:air");
        server.runCommand("execute at @p run fill ^-6 ^1 ^9 ^-7 ^2 ^9 minecraft:deepslate_diamond_ore");
        server.runCommand("execute at @p run setblock ^-2 ^ ^7 minecraft:lantern");
        server.runCommand("execute at @p run setblock ^-8 ^ ^8 minecraft:lantern");
        boardShots(context, "cave");
        sidebar(world, SIDEBAR_SLAYER);
        context.waitTicks(5);
        check("the server's own location glyph is read, and the slayer quest keeps its words: " + SidebarStyle.report(),
                SidebarStyle.report().equals("Graveyard | 4:30am ☽  Winter 18th | Purse: 23,056,953 (+5) | Bits: 16,278"
                        + " | Slayer Quest | Revenant Horror V | (1,777/10k) Combat XP"));
        boardShots(context, "slayer");
        server.runCommand("execute at @p run fill ~-9 ~ ~-9 ~9 ~6 ~9 minecraft:air");
        server.runCommand("execute at @p run fill ~-9 ~-1 ~-9 ~9 ~-1 ~9 minecraft:snow_block");
        server.runCommand("execute at @p run fill ^-2 ^ ^8 ^-16 ^4 ^10 minecraft:snow_block");
        server.runCommand("execute at @p run fill ^-5 ^1 ^7 ^-7 ^2 ^7 minecraft:quartz_bricks");
        server.runCommand("execute at @p run fill ^-9 ^4 ^7 ^-11 ^5 ^7 minecraft:sea_lantern");
        sidebar(world, SIDEBAR);
        boardShots(context, "snow");
        sidebar(world, SIDEBAR_GARDEN);
        context.waitTicks(5);
        check("the garden's lines keep their words: " + SidebarStyle.report(), SidebarStyle.report().equals("The Garden | 1:20pm ☀  Winter 18th | Plot - 14"
                + " | Purse: 23,056,953 | Brass: 4,432 | Sowdust: 287,461 | Objective: ⬈ | Claim the Stone Pickaxe"));
        boardShots(context, "garden");
        // "Symbols without words", in every design.
        var settings = mod().kernel().settings();
        context.runOnClient(client -> settings.set(VanillaStyle.SYMBOLS_ONLY, true));
        for (var look : io.github.maltenn.skyblockultimate.core.ui.board.BoardLook.values()) {
            context.runOnClient(client -> settings.set(VanillaStyle.SCOREBOARD_STYLE, look.id()));
            boardShots(context, "garden-symbols-" + look.id());
        }
        context.runOnClient(client -> {
            settings.reset(VanillaStyle.SYMBOLS_ONLY);
            settings.reset(VanillaStyle.SCOREBOARD_STYLE);
        });
        check("the scoreboard draws its symbols", !VanillaStyle.broken(VanillaStyle.Area.SCOREBOARD));
        context.runOnClient(client -> List.of("hide sowdust", "add Free text")
                .forEach(line -> check("scoreboard " + line, mod().services().modCommands().run("scoreboard " + line).done())));
        context.waitTicks(5);
        check("the scoreboard takes the player's lines: " + SidebarStyle.report(), !SidebarStyle.report().contains("Sowdust")
                && SidebarStyle.report().contains("Purse: 23,056,953 | ") && SidebarStyle.report().contains("Free text | Brass: 4,432"));
        boardShots(context, "own-lines");
        context.runOnClient(client -> mod().services().modCommands().run("scoreboard reset confirm"));
        sidebar(world, SIDEBAR);
        server.runCommand("execute at @p run fill ~-9 ~-1 ~-9 ~9 ~-1 ~9 minecraft:grass_block");
        server.runCommand("execute at @p run fill ~-17 ~ ~-17 ~17 ~6 ~17 minecraft:air");
        context.computeOnClient(client -> {
            mod().hud().layout().put(null, CLOCK, null);
            return null;
        });
        context.waitTicks(10);
    }

    private static void boardShots(ClientGameTestContext context, String scene) {
        context.waitTicks(20);
        context.takeScreenshot("sbu-scoreboard-" + scene);
    }

    /** {@code -PsbuCards}: the sheets of every card, then the HUD editor in Overhaul, Lite and Classic. */
    private void cardsOnly(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            var cards = CardSheet.collect(context, mod);
            report.add("cards: " + cards.size());
            check("the sheet shows every area's cards", cards.size() > 100);
            guiScale(context, 2);
            clearToasts(context);
            CardSheet.shoot(context, mod, cards, 2, "sbu-cards-hud");
            CardSheet.shoot(context, mod, cards, 0, "sbu-cards-all-rows");
            guiScale(context, 3);
            for (String look : Looks.LEVELS) {
                context.computeOnClient(client -> {
                    Looks.choose(mod.kernel().settings(), look);
                    return null;
                });
                editorScene(context, world, mod, look);
            }
            context.computeOnClient(client -> {
                Looks.choose(mod.kernel().settings(), "overhaul");
                return null;
            });
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** The cards a Garden player keeps on: a HUD someone could really have, not every card at once. */
    private static final List<Id> SCENE = List.of(Id.of("everyday.event_timers"),
            Id.of("everyday.coin_tracker"), Id.of("everyday.skill_tracker"), Id.of("garden.hud"),
            Id.of("everyday.pet"), Id.of("garden.vacuum"), Id.of("everyday.bits"));

    private static void garden(TestSingleplayerContext world) {
        sidebar(world, SIDEBAR_GARDEN);
        world.getServer().runCommand("time set noon");
        world.getServer().runCommand("weather clear");
    }

    /** The editor as a player meets it: idle, hover, selected, dragging, dropped, drawer. */
    private void editorScene(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                             String look) {
        garden(world);
        context.runOnClient(client -> {
            mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "SKYBLOCK", null, "garden", "Garden"));
            mod.kernel().settings().set(HudEditorScreen.HINT_SEEN, true);
            mod.kernel().settings().set(HudEditorScreen.DRAWER_OPEN, false);
            client.gui.hud.getChat().clearMessages(false);
        });
        context.waitTicks(5);
        context.runOnClient(client -> {
            usualCards(mod);
            var hud = mod.hud().runtime();
            for (Id id : hud.widgets()) {
                mod.hud().layout().put(null, id, hud.defaultLayout(id).withHidden(!SCENE.contains(id)));
            }
            hud.preview(java.util.Set.copyOf(SCENE));
            hud.wake();
        });
        context.waitTicks(5);
        context.setScreen(() -> new HudEditorScreen(mod.hud()));
        context.getInput().setCursorPos(960, 620);
        context.waitTicks(15);
        clearToasts(context);
        String name = "sbu-cards-editor-" + look;
        report.add(look + " editor cards: " + context.computeOnClient(client -> {
            var e = editorScreen(client).editor();
            StringBuilder sb = new StringBuilder();
            e.rects().forEach((id, r) -> sb.append(e.onCanvas(id) ? id + "=" + r + " " : ""));
            return sb.toString();
        }));
        check(look + ": no two cards of the default layout overlap", context.computeOnClient(client ->
                editorScreen(client).editor().overlaps().isEmpty()));
        check(look + ": the strip covers no card", context.computeOnClient(client -> {
            var e = editorScreen(client).editor();
            float k = e.space().factor();
            Rect bar = editorScreen(client).chrome().bar();
            return e.rects().entrySet().stream().filter(en -> e.onCanvas(en.getKey())).noneMatch(en -> bar.intersects(
                    new Rect(en.getValue().x() * k, en.getValue().y() * k, en.getValue().width() * k,
                            en.getValue().height() * k)));
        }));
        context.takeScreenshot(name + "-1-idle");
        double[] card = editorPoint(context, SKILL, 0.6f, 0.5f);
        context.getInput().setCursorPos(card[0] - 4, card[1]);
        context.waitTicks(2);
        context.getInput().setCursorPos(card[0], card[1]);
        context.waitTicks(5);
        context.takeScreenshot(name + "-2-hover");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        context.takeScreenshot(name + "-3-selected");
        double[] lock = chromeButton(context,
                io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.LOCK);
        if (lock != null) {
            context.getInput().setCursorPos(lock[0], lock[1]);
            context.waitTicks(4);
            context.takeScreenshot(name + "-4-selected-lock");
        }
        // Dragged to where its left edge lines up with another card, held there.
        context.getInput().setCursorPos(card[0], card[1]);
        context.waitTicks(1);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        for (int step = 1; step <= 8; step++) {
            context.getInput().setCursorPos(card[0] + 620.0 * step / 8, card[1] + 250.0 * step / 8);
            context.waitTicks(1);
        }
        double[] centre = editorPoint(context, SKILL, 0.5f, 0.5f);
        context.getInput().setCursorPos(card[0] + 620 + 960 - centre[0] + 4, card[1] + 250);
        context.waitTicks(8);
        context.takeScreenshot(name + "-5-drag");
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(12);
        context.takeScreenshot(name + "-6-dropped");
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(12);
        context.takeScreenshot(name + "-7-drawer");
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    private static void guiScale(ClientGameTestContext context, int scale) {
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            client.resizeGui();
            if (client.getWindow().getGuiScale() != scale) {
                client.getWindow().setGuiScale(scale);
            }
        });
        context.waitTicks(5);
    }

    /**
     * {@code gradlew :platform:runClientGameTest -PsbuSmallWindow}: the Garden HUD alone in the old
     * 854 x 480 window, next to the full run's 1920 x 1080 shots. (Resizing Fabric's test window
     * during a run loses the GPU device, so the small window is its own run.)
     */
    private void smallWindow(ClientGameTestContext context, SkyblockUltimateClient mod) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(60);
            sidebar(world, SIDEBAR);
            context.computeOnClient(client -> {
                mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                        "gametest", "SKYBLOCK", null, "garden", "Garden"));
                return null;
            });
            context.waitTicks(5);
            context.computeOnClient(client -> {
                usualCards(mod);
                mod.hud().runtime().preview(java.util.Set.of(CLOCK, SKILL, GARDEN));
                mod.hud().runtime().wake();
                return null;
            });
            context.waitTicks(10);
            clearToasts(context);
            String size = context.computeOnClient(client -> client.getWindow().getWidth() + " x "
                    + client.getWindow().getHeight() + " px, " + client.getWindow().getGuiScaledWidth() + " x "
                    + client.getWindow().getGuiScaledHeight() + " gp");
            report.add("small window: " + size);
            check("the small window run is 854 x 480 (" + size + ")", size.startsWith("854 x 480"));
            check("the Garden HUD draws in the small window", context.computeOnClient(client ->
                    !mod.hud().runtime().drawnRects().isEmpty()));
            context.takeScreenshot("sbu-gametest-hud-854x480");
            // A third card on the left, ending where the chat's six lines would begin.
            context.computeOnClient(client -> {
                mod.hud().layout().put(null, GARDEN, mod.hud().runtime().defaultLayout(GARDEN).withPlacement(
                        io.github.maltenn.skyblockultimate.api.hud.Placement.screen(
                                io.github.maltenn.skyblockultimate.api.ui.Anchor.TOP_LEFT, 8, 112)));
                return null;
            });
            for (int i = 1; i <= 8; i++) {
                world.getServer().runCommand("tellraw @a \"Line " + i + " of a chat that is longer than its room\"");
            }
            context.waitTicks(10);
            String chat = context.computeOnClient(client -> {
                var component = client.gui.hud.getChat();
                double line = 9 * io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle
                        .scale(client.options.chatScale().get());
                float top = (float) (client.getWindow().getGuiScaledHeight() - 40 - component.getLinesPerPage() * line);
                boolean clear = mod.hud().cards().stream().noneMatch(card -> card.x() < 100 && card.bottom() > top);
                return clear ? "" : component.getLinesPerPage() + " lines from " + top + ", cards " + mod.hud().cards();
            });
            check("a long chat stays under the cards on the left " + chat, chat.isEmpty());
            check("a card near the chat takes lines from it", context.computeOnClient(client ->
                    client.gui.hud.getChat().getLinesPerPage()) < 6);
            context.takeScreenshot("sbu-gametest-chat-854x480");
            context.computeOnClient(client -> {
                resetLayout(mod);
                return null;
            });
            context.waitTicks(10);
            check("the chat has its lines back when the card is gone", context.computeOnClient(client ->
                    client.gui.hud.getChat().getLinesPerPage()) == 6);
            quickNav(context, world, mod, true);
        }
        write();
        if (!failures.isEmpty()) {
            throw new AssertionError("Skyblock Ultimate game test failed: " + failures);
        }
    }

    /** The real feature cards on a Garden visit (design-language.md, Density first). */
    private static final Id CLOCK = Id.of("everyday.event_timers");
    private static final Id SKILL = Id.of("everyday.skill_tracker");
    private static final Id GARDEN = Id.of("garden.hud");

    /** Drops every layout entry of the installed widgets, so they sit at their real defaults. */
    static void resetLayout(SkyblockUltimateClient mod) {
        for (Id id : mod.hud().runtime().widgets()) {
            mod.hud().layout().put(null, id, null);
        }
    }

    /** The default layout with the Skill XP and clock cards added, as a player does in the editor: the cards these tests work with. */
    static void usualCards(SkyblockUltimateClient mod) {
        resetLayout(mod);
        for (Id id : List.of(SKILL, CLOCK)) {
            if (mod.hud().runtime().widgets().contains(id)) {
                mod.hud().layout().put(null, id, mod.hud().runtime().defaultLayout(id).withHidden(false));
            }
        }
    }

    private void hollowsShare(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var history = context.computeOnClient(client -> List.copyOf(client.gui.hud.getChat().getRecentChat()));
        context.runOnClient(client -> {
            mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "mini12B", "SKYBLOCK", null, "crystal_hollows", null));
            var title = io.github.maltenn.skyblockultimate.domain.fact.GameText.of("SKYBLOCK");
            mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Scoreboard(title, List.of(
                    io.github.maltenn.skyblockultimate.domain.fact.GameText.of("12/14/26 m1A"),
                    io.github.maltenn.skyblockultimate.domain.fact.GameText.of("⏣ Fairy Grotto"))));
            mod.services().triggers().fire(io.github.maltenn.skyblockultimate.features.mining.HollowsLocations.EDIT,
                    Map.of("action", "add", "place", "Fairy Grotto", "x", 512, "y", 70, "z", 512));
            io.github.maltenn.skyblockultimate.platform.chat.ShareKeys.pressHollows(client, mod.kernel(), mod.session(), "");
        });
        context.waitTicks(3);
        check("Hollows key opens token", context.computeOnClient(client ->
                client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen chat
                        && chat.getFocused() instanceof net.minecraft.client.gui.components.EditBox field
                        && "!ch".equals(field.getValue())));
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
        check("Hollows Enter only fills", context.computeOnClient(client ->
                history.equals(List.copyOf(client.gui.hud.getChat().getRecentChat()))
                        && client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen chat
                        && chat.getFocused() instanceof net.minecraft.client.gui.components.EditBox field
                        && "/pc Fairy Grotto: 512, 70, 512".equals(field.getValue())));
        context.setScreen(() -> null);
        context.waitTicks(2);
        context.runOnClient(client -> mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                "gametest", "SKYBLOCK", null, "garden", "Garden")));
    }

    private void fishShare(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var history = context.computeOnClient(client -> List.copyOf(client.gui.hud.getChat().getRecentChat()));
        for (boolean spot : List.of(true, false)) {
            String token = spot ? "!spot" : "!catch";
            String expected = context.computeOnClient(client -> {
                mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                        "gametest", "SKYBLOCK", null, "garden", "Garden"));
                io.github.maltenn.skyblockultimate.platform.chat.ShareKeys.press(client, mod.kernel(), mod.session(), spot);
                var block = client.player.blockPosition();
                return spot ? "/pc x: " + block.getX() + ", y: " + block.getY() + ", z: " + block.getZ() + " | " : token;
            });
            context.waitTicks(3);
            check("share key opens " + token, context.computeOnClient(client ->
                    client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen chat
                            && chat.getFocused() instanceof net.minecraft.client.gui.components.EditBox field
                            && token.equals(field.getValue())));
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(3);
            check("Enter stays local for " + token, context.computeOnClient(client ->
                    history.equals(List.copyOf(client.gui.hud.getChat().getRecentChat()))
                            && client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen chat
                            && chat.getFocused() instanceof net.minecraft.client.gui.components.EditBox field
                            && (spot ? field.getValue().startsWith(expected) && field.getValue().length() > expected.length()
                                    : token.equals(field.getValue()))));
            context.setScreen(() -> null);
            context.waitTicks(2);
        }
    }

    private void coordinateShare(ClientGameTestContext context) {
        var history = context.computeOnClient(client -> List.copyOf(client.gui.hud.getChat().getRecentChat()));
        context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("!here local test", false));
        context.waitTicks(3);
        String expected = context.computeOnClient(client -> {
            var block = client.player.blockPosition();
            return "x: " + block.getX() + ", y: " + block.getY() + ", z: " + block.getZ() + " | local test";
        });
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
        check("first Enter fills the open chat without submitting", context.computeOnClient(client ->
                history.equals(List.copyOf(client.gui.hud.getChat().getRecentChat()))
                        && client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen chat
                        && chat.getFocused() instanceof net.minecraft.client.gui.components.EditBox field
                        && expected.equals(field.getValue())));
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
        check("second Enter submits the reviewed line in singleplayer", context.computeOnClient(client ->
                client.gui.screen() == null && expected.equals(client.gui.hud.getChat().getRecentChat().peekLast())));
    }

    /**
     * The real default HUD (design-language.md, Density first; 9.11; round 4: only what is
     * happening). The game is told it is on the Garden, so the real features switch on and add
     * their real cards at their real default places. Idle, the HUD is empty: no card is happening
     * (the clock shows only around a reminded event, set off here so the run does not depend on the
     * hour). Then a farming session (the skill and Garden cards from their editor preview values):
     * both show; the clock pinned joins the skill card's stack. Checks the density budget (at most
     * 3 cards, 1 or 2 rows each, under 8 % of the screen), the details key (all rows) and When
     * active (the skill card fades after 10 s without XP; the Garden card stays while farming).
     */
    private void realDefaults(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        var hud = mod.hud().runtime();
        var settings = mod.kernel().settings();
        world.getServer().runCommand("title @a clear"); // the measuring title is not part of the HUD
        context.computeOnClient(client -> {
            settings.set(io.github.maltenn.skyblockultimate.features.everyday.EventTimers.SOON_MINUTES, 0L);
            // The mayor card shows for minutes around an election moment (the booth opening, a
            // new mayor); off here too, or a run in such a window finds the idle HUD not empty.
            settings.set(io.github.maltenn.skyblockultimate.features.everyday.MayorPanel.SOON_MINUTES, 0L);
            // The test pauses the game between steps, which the connection card reads as a server
            // stall: its card is happening here, never in play. It is not one of the default cards.
            settings.set(io.github.maltenn.skyblockultimate.features.everyday.ConnectionMonitor.HUD, false);
            mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "SKYBLOCK", null, "garden", "Garden"));
            return null;
        });
        context.waitTicks(5);
        check("stash keeps the server click across chat relayout", context.computeOnClient(client ->
                io.github.maltenn.skyblockultimate.platform.capture.StashGameTest.check(client, mod.kernel())));
        check("the Garden features add their cards", context.computeOnClient(client ->
                hud.widgets().containsAll(List.of(CLOCK, SKILL, GARDEN))));
        report.add("HUD widgets on the Garden: " + context.computeOnClient(client -> hud.widgets()));
        context.runOnClient(client -> {
            usualCards(mod);
            hud.preview(Set.of());
        });
        // The tiny sprint icon is no card and always there (Marc, 2026-12-28); nothing else may be.
        Id sprint = Id.of("everyday.sprint");
        // The cards the scene woke rest again after ten quiet seconds; one that never does fails below.
        for (long end = System.nanoTime() + 30_000_000_000L; System.nanoTime() < end
                && !context.computeOnClient(client -> hud.drawnRects().keySet().equals(Set.of(sprint))); ) {
            context.waitTicks(10);
        }
        Map<Id, Rect> idle = context.computeOnClient(client -> hud.drawnRects());
        report.add("idle HUD cards: " + idle);
        check("idle on the Garden the HUD is empty but for the sprint icon (" + idle.keySet() + ")",
                idle.keySet().equals(Set.of(sprint)));
        check("the sprint icon is tiny (" + idle.get(sprint) + ")",
                idle.get(sprint) != null && idle.get(sprint).width() <= 12 && idle.get(sprint).height() <= 12);
        check("the clock waits when no reminded event is near", !context.computeOnClient(client -> hud.onScreen(CLOCK)));
        context.takeScreenshot("sbu-gametest-hud-idle-empty");
        // From here on only cards are counted.
        var sprintKey = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("everyday.sprint.enabled", true);
        context.runOnClient(client -> {
            settings.override(sprintKey, false);
            mod.kernel().features().refresh();
        });
        coordinateShare(context);
        fishShare(context, mod);
        hollowsShare(context, mod);

        // Farming: the Garden card is happening (crops broken), the skill card has just gained XP.
        context.computeOnClient(client -> {
            hud.preview(java.util.Set.of(SKILL, GARDEN));
            hud.wake(java.util.Set.of(SKILL));
            return null;
        });
        context.waitTicks(10);
        Map<Id, Rect> farming = context.computeOnClient(client -> hud.drawnRects());
        report.add("farming HUD cards: " + farming);
        check("farming shows the skill and Garden cards (" + farming.keySet() + ")",
                farming.keySet().equals(java.util.Set.of(SKILL, GARDEN)));
        check("the Garden card is happening while farming", context.computeOnClient(client -> hud.happening(GARDEN)));
        context.takeScreenshot("sbu-gametest-hud-farming");
        hoverGardenCard(context, mod);

        // The clock pinned (Always) joins the skill card's stack, each as wide as its own text (round 11).
        context.computeOnClient(client -> {
            mod.hud().layout().put(null, CLOCK, hud.defaultLayout(CLOCK).withHidden(false).withShow(
                    io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS));
            hud.wake(java.util.Set.of(SKILL));
            return null;
        });
        context.waitTicks(10);
        Map<Id, Rect> cards = context.computeOnClient(client -> hud.drawnRects());
        float coverage = context.computeOnClient(client -> hud.coverage());
        report.add("pinned clock HUD cards: " + cards + ", coverage " + coverage);
        check("a pinned clock shows with the farming cards (" + cards.keySet() + ")",
                cards.keySet().equals(java.util.Set.of(CLOCK, SKILL, GARDEN)));
        int panels = context.computeOnClient(client -> hud.panels());
        report.add("HUD panels on screen: " + panels);
        // Docked (round 17): the clock and the skill card are one panel at the left, the Garden card hangs at the right.
        check("docked cards that touch share a panel (" + panels + " panels)", panels == 2);
        check("docked cards of a side are as wide (" + cards + ")",
                cards.get(CLOCK) != null && cards.get(CLOCK).x() == 8 && cards.get(SKILL).x() == 8
                        && cards.get(CLOCK).width() == cards.get(SKILL).width());
        // Separate badge cards have a panel each: the picture stands out of the corner.
        context.runOnClient(client -> mod().kernel().settings().set(Appearance.HUD_RHYTHM, "free"));
        context.waitTicks(10);
        int apart = context.computeOnClient(client -> hud.panels());
        check("every badge card has its own panel (" + apart + " panels)", apart == 3);
        context.runOnClient(client -> mod().kernel().settings().reset(Appearance.HUD_RHYTHM));
        context.waitTicks(10);
        check("the clock shows one row by default (" + cards.get(CLOCK) + ")",
                cards.get(CLOCK) != null && cards.get(CLOCK).height() <= 22.5f);
        // A badge card's height: 10 + 12 per row (design-language.md 9.11), 5 of it for the badge.
        check("every default card has 1 or 2 rows", cards.values().stream().allMatch(r -> r.height() <= 34.5f));
        check("the HUD covers under 8 % of the screen (" + coverage + ")", coverage > 0 && coverage < 0.08f);
        float area = cards.values().stream().map(r -> r.width() * r.height()).reduce(0f, Float::sum);
        report.add("coverage at the 480 x 270 design size: " + area / (480f * 270f));
        context.takeScreenshot("sbu-gametest-hud");
        // Every card design, and every icon is an item this Minecraft has.
        var looks = mod().kernel().settings();
        for (String look : List.of("line", "ring", "number", "tiles", "bare", "badge")) {
            context.runOnClient(client -> looks.set(Appearance.CARD_LOOK, look));
            context.waitTicks(4);
            context.takeScreenshot("sbu-gametest-hud-cards-" + look);
        }
        context.runOnClient(client -> looks.reset(Appearance.CARD_LOOK));
        context.waitTicks(4);
        List<String> missing = io.github.maltenn.skyblockultimate.core.hud.CardIcons.all().values().stream()
                .flatMap(icon -> java.util.Arrays.stream(icon.item().replace("glint:", "").split("[|]"))).distinct()
                .filter(item -> item.startsWith("minecraft:"))
                .filter(item -> !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(
                        net.minecraft.resources.Identifier.parse(item))).toList();
        check("every card icon exists " + missing, missing.isEmpty());
        List<String> noItem = new ArrayList<>();
        io.github.maltenn.skyblockultimate.core.item.Pictures.ids().forEach(id -> {
            String item = io.github.maltenn.skyblockultimate.core.item.Pictures.of(id).orElseThrow().item();
            if (!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.parse(item))) {
                noItem.add(id + " " + item);
            }
        });
        check("every bundled picture stands on an item of the game " + noItem, noItem.isEmpty());

        // Holding the details key shows every row (up to four per card).
        context.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_LALT);
        context.waitTicks(5);
        check("holding the details key expands the cards", context.computeOnClient(client -> hud.expanded()));
        float tallest = context.computeOnClient(client -> (float) hud.drawnRects().values().stream()
                .mapToDouble(Rect::height).max().orElse(0));
        check("details show more rows (" + tallest + ")", tallest > 34.5f);
        context.takeScreenshot("sbu-gametest-hud-details");
        context.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_LALT);
        context.waitTicks(5);
        check("releasing the details key folds them again", !context.computeOnClient(client -> hud.expanded()));

        // When active: the clock unpinned leaves; with no XP for 10 s the skill card fades; the
        // Garden card stays while the farming goes on.
        context.computeOnClient(client -> {
            usualCards(mod);
            return null;
        });
        java.util.Set<Id> stays = java.util.Set.of(GARDEN);
        java.util.Set<Id> left = Map.<Id, Rect>of().keySet();
        for (int i = 0; i < 40; i++) {
            context.waitTicks(20);
            left = context.computeOnClient(client -> java.util.Set.copyOf(hud.drawnRects().keySet()));
            if (left.equals(stays)) {
                break;
            }
        }
        report.add("after 10 s without XP: " + left);
        check("When active: the skill card fades without XP; the Garden card stays while farming", left.equals(stays));
        context.takeScreenshot("sbu-gametest-hud-idle");
        context.waitTicks(10);
        context.takeScreenshot("sbu-gametest-design");
        keepSharedPoint(context, mod);
        // Back to the cards the later steps (themes, the editor) show.
        context.computeOnClient(client -> {
            hud.preview(java.util.Set.of(CLOCK, SKILL, GARDEN));
            settings.reset(io.github.maltenn.skyblockultimate.features.everyday.EventTimers.SOON_MINUTES);
            settings.reset(io.github.maltenn.skyblockultimate.features.everyday.MayorPanel.SOON_MINUTES);
            settings.clearOverride(sprintKey);
            mod.kernel().features().refresh();
            return null;
        });
    }

    private void keepSharedPoint(ClientGameTestContext context, SkyblockUltimateClient mod) {
        Id id = Id.of("world.coord_share");
        var before = context.computeOnClient(client -> mod.services().waypoints().savedOn("garden"));
        context.runOnClient(client -> mod.services().triggers().fire(Id.of("world.chat_marker_added"),
                Map.of("sender", "Alice", "channel", "party", "x", 40, "y", 64, "z", 0,
                        "note", "vein", "merged", false, "distance", 40.0)));
        context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
        try {
            // It takes the place of the activity that was there: click where it stands once it has arrived.
            Rect[] last = new Rect[1];
            for (int still = 0, i = 0; still < 6 && i < 60; i++) {
                context.waitTicks(1);
                Rect now = context.computeOnClient(client -> mod.hud().runtime().drawn(id));
                still = now != null && now.equals(last[0]) ? still + 1 : 0;
                last[0] = now;
            }
            double[] at = context.computeOnClient(client -> {
                Rect rect = mod.hud().runtime().drawn(id);
                if (rect == null) return null;
                var window = client.getWindow();
                var space = io.github.maltenn.skyblockultimate.core.hud.HudSpace.of(window.getGuiScaledWidth(),
                        window.getGuiScaledHeight(), window.getGuiScale(), mod.hud().layout());
                return new double[] {space.toGui(rect.x() + rect.width() / 2) * window.getGuiScale(),
                        space.toGui(rect.y() + rect.height() / 2) * window.getGuiScale()};
            });
            check("the Shared card appears in chat", at != null);
            if (at == null) return;
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(5);
            report.add("Shared card at " + last[0] + ", pointer over " + context.computeOnClient(client -> mod.hud().runtime().hovered()
                    + "; cards " + mod.hud().runtime().drawnRects()));
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            check("clicking Shared saves the newest waypoint", context.computeOnClient(client ->
                    mod.services().waypoints().savedOn("garden").stream().anyMatch(w -> !before.contains(w)
                            && w.name().equals("Alice vein") && w.x() == 40 && w.y() == 64 && w.z() == 0)));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> {
                var store = mod.services().waypoints();
                for (Waypoint w : store.savedOn("garden"))
                    if (!before.contains(w) && w.x() == 40 && w.y() == 64 && w.z() == 0) store.remove("garden", w.name());
                mod.services().triggers().fire(Id.of("world.chat_marker_reached"),
                        Map.of("sender", "Alice", "x", 40, "y", 64, "z", 0));
            });
        }
        context.waitTicks(45);
    }

    /**
     * The Appearance choices (design-language.md 2.3 and 2.5): each accent, the lowest card
     * opacity, Text only and the vanilla theme, applied live, with a screenshot of each. Then the
     * Appearance page of the settings screen, where a real click on the Accent choice must change
     * the HUD's accent at once.
     */
    private void appearanceChoices(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        context.computeOnClient(client -> {
            // Start from the defaults: an earlier run's clicks may have saved other values.
            settings.reset(Appearance.THEME);
            settings.reset(Appearance.CARD_OPACITY);
            settings.reset(Appearance.TEXT_ONLY);
            return null;
        });
        for (Themes.Accent accent : Themes.ACCENTS) {
            context.computeOnClient(client -> {
                settings.set(Appearance.ACCENT, accent.name());
                return null;
            });
            context.waitTicks(3);
            int shown = context.computeOnClient(client -> mod.hud().runtime().theme().color(ThemeTokens.ACCENT));
            check("accent " + accent.name() + " applies live", shown == accent.accent());
            context.takeScreenshot("sbu-gametest-accent-" + accent.name());
        }
        context.computeOnClient(client -> {
            settings.reset(Appearance.ACCENT);
            settings.set(Appearance.CARD_OPACITY, 80L);
            return null;
        });
        context.waitTicks(3);
        int floor = context.computeOnClient(client -> mod.hud().runtime().theme().color(ThemeTokens.HUD_BACKGROUND) >>> 24);
        check("card opacity 80 % applies live", floor == Math.round(80 * 255 / 100.0));
        context.takeScreenshot("sbu-gametest-opacity-80");
        context.computeOnClient(client -> {
            settings.reset(Appearance.CARD_OPACITY);
            settings.set(Appearance.TEXT_ONLY, true);
            return null;
        });
        context.waitTicks(3);
        int none = context.computeOnClient(client -> mod.hud().runtime().theme().color(ThemeTokens.HUD_BACKGROUND) >>> 24);
        check("Text only drops the card", none == 0);
        context.takeScreenshot("sbu-gametest-text-only");
        context.computeOnClient(client -> {
            settings.reset(Appearance.TEXT_ONLY);
            settings.set(Appearance.THEME, "vanilla");
            return null;
        });
        context.waitTicks(3);
        context.takeScreenshot("sbu-gametest-theme-vanilla");
        context.computeOnClient(client -> {
            settings.reset(Appearance.THEME);
            return null;
        });
        context.waitTicks(3);
        check("Appearance defaults give the modern colours at the default 71 %", context.computeOnClient(client -> {
            var theme = mod.hud().runtime().theme();
            int alpha = theme.color(ThemeTokens.HUD_BACKGROUND) >>> 24;
            return theme.color(ThemeTokens.ACCENT) == Themes.MODERN.color(ThemeTokens.ACCENT)
                    && Math.abs(alpha - 0.71f * 255) < 3;
        }));

        // The Appearance page: a real click on the Accent value moves to the next accent, live.
        context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                mod.hud().kernel(), mod.hud(), "accent"));
        context.waitTicks(10);
        context.takeScreenshot("sbu-gametest-settings-appearance");
        Rect list = context.computeOnClient(client -> named(client, Dropdown.class, "Main color").bounds());
        clickGui(context, list.centerX(), list.centerY());
        context.waitTicks(3);
        context.takeScreenshot("sbu-gametest-settings-accent-list");
        Rect second = context.computeOnClient(client -> ((Dropdown.Menu) screen(client).root().popup()).option(1));
        clickGui(context, second.centerX(), second.centerY());
        context.waitTicks(1);
        int clicked = context.computeOnClient(client -> mod.hud().runtime().theme().color(ThemeTokens.ACCENT));
        check("clicking the Accent choice changes the HUD accent live", clicked == Themes.ACCENTS.get(1).accent());
        context.takeScreenshot("sbu-gametest-settings-accent-clicked");
        context.computeOnClient(client -> {
            settings.reset(Appearance.ACCENT);
            return null;
        });
        context.setScreen(() -> null);
        context.waitTicks(5);
    }

    /**
     * The round 2 foundation (design-language.md 3.2, 4.5 and 7.1): Oxanium loads and is the text
     * path; the ambient clock moves and stops with Ambient motion off and with Reduce motion; the
     * HUD and the settings sheet at GUI scale 2 and 3 (lit surfaces, grain, shadows, Oxanium); the
     * Game font fallback; and a real click on the Font choice switching the text path live.
     */
    private void roundTwo(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        context.computeOnClient(client -> {
            settings.reset(Appearance.FONT);
            settings.reset(Appearance.AMBIENT_MOTION);
            settings.reset(Appearance.REDUCE_MOTION);
            return null;
        });
        context.waitTicks(3);
        check("Oxanium is the UI text path", context.computeOnClient(client -> UiFonts.smooth()));
        report.add("text path: " + context.computeOnClient(client -> UiFonts.status()));
        report.add("font probe: " + context.computeOnClient(client -> UiFonts.probe()));
        // The clock itself, not drift(): that is a sine, and reads the same on both sides of its peak.
        long since = System.nanoTime();
        double first = context.computeOnClient(client -> mod.hud().ambient().time());
        context.waitTicks(20);
        double later = context.computeOnClient(client -> mod.hud().ambient().time());
        report.add("ambient clock " + first + " -> " + later + " ms, in " + (System.nanoTime() - since) / 1_000_000
                + " ms, window active: " + context.computeOnClient(client -> client.isWindowActive()));
        check("the ambient clock moves", later > first);
        context.computeOnClient(client -> {
            settings.set(Appearance.AMBIENT_MOTION, false);
            return null;
        });
        context.waitTicks(3);
        check("Ambient motion off stops the loops", context.computeOnClient(client -> mod.hud().ambient().drift()) == 0);
        context.computeOnClient(client -> {
            settings.reset(Appearance.AMBIENT_MOTION);
            settings.set(Appearance.REDUCE_MOTION, true);
            return null;
        });
        context.waitTicks(3);
        check("Reduce motion stops the loops", context.computeOnClient(client -> mod.hud().ambient().drift()) == 0);
        context.computeOnClient(client -> {
            settings.reset(Appearance.REDUCE_MOTION);
            return null;
        });

        int before = context.computeOnClient(client -> client.options.guiScale().get());
        for (int scale : new int[] {2, 3}) {
            context.runOnClient(client -> {
                client.options.guiScale().set(scale);
                client.resizeGui();
                if (client.getWindow().getGuiScale() != scale) {
                    client.getWindow().setGuiScale(scale); // above the window's normal maximum
                }
            });
            context.waitTicks(5);
            int actual = context.computeOnClient(client -> client.getWindow().getGuiScale());
            context.takeScreenshot("sbu-gametest-round2-hud-scale" + actual);
            context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                    mod.hud().kernel(), mod.hud(), "appearance"));
            context.waitTicks(10);
            context.takeScreenshot("sbu-gametest-round2-settings-scale" + actual);
            context.setScreen(() -> null);
            context.waitTicks(3);
        }
        context.runOnClient(client -> {
            client.options.guiScale().set(before);
            client.resizeGui();
        });
        context.waitTicks(5);

        // The Font choice on the settings screen: a real click switches to the game font, live.
        context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                mod.hud().kernel(), mod.hud(), "font"));
        context.waitTicks(10);
        clickCenter(context, Segmented.class, 0.9f);
        context.waitTicks(3);
        check("clicking the Font choice switches to the game font",
                context.computeOnClient(client -> "game".equals(settings.get(Appearance.FONT)) && !UiFonts.smooth()));
        context.takeScreenshot("sbu-gametest-round2-settings-game-font");
        context.setScreen(() -> null);
        context.waitTicks(20); // the columns and the scoreboard glide to their new widths
        context.takeScreenshot("sbu-gametest-round2-hud-game-font");
        context.computeOnClient(client -> {
            settings.reset(Appearance.FONT);
            return null;
        });
        context.waitTicks(3);
        check("Smooth font is back after reset", context.computeOnClient(client -> UiFonts.smooth()));
    }

    private void carpets(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        var enabled = Setting.toggle("mining.carpets.enabled", false);
        var previous = context.computeOnClient(client -> mod.session().location().orElseThrow());
        float pitch = context.computeOnClient(client -> client.player.getXRot());
        float yaw = context.computeOnClient(client -> client.player.getYRot());
        var center = context.computeOnClient(client -> client.player.blockPosition().south(3));
        var positions = List.of(center.west(), center, center.east());
        var carpets = net.minecraft.world.level.block.Blocks.CARPET;
        var samples = List.of(carpets.gray(), carpets.lightBlue(), carpets.lightGray());
        var gray = carpets.gray().defaultBlockState();
        var red = carpets.red().defaultBlockState();
        var original = context.computeOnClient(client -> client.getModelManager().getBlockStateModelSet().get(gray));
        var saved = context.computeOnClient(client -> positions.stream().map(client.level::getBlockState).toList());
        var floors = context.computeOnClient(client -> positions.stream()
                .map(pos -> client.level.getBlockState(pos.below())).toList());
        context.setScreen(() -> null);
        try {
            context.runOnClient(client -> {
                client.player.setXRot(28);
                client.player.setYRot(0);
                for (int i = 0; i < positions.size(); i++) {
                    var pos = positions.get(i);
                    client.level.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                    client.level.setBlock(pos, samples.get(i).defaultBlockState(), 2);
                }
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "mining_3", null));
                settings.override(enabled, true);
                mod.kernel().features().refresh();
            });
            waitForCarpetRebuild(context);
            context.runOnClient(client -> {
                check("Block looks available", mod.services().blockLooks().available());
                var models = client.getModelManager().getBlockStateModelSet();
                check("Grey carpet draws red", models.get(gray) == models.get(red) && models.get(gray) != original);
                check("Grey carpet stays grey in world", client.level.getBlockState(positions.getFirst()) == gray);
            });
            context.takeScreenshot("sbu-carpets-on");
            context.runOnClient(client -> {
                settings.override(enabled, false);
                mod.kernel().features().refresh();
            });
            waitForCarpetRebuild(context);
            check("Grey carpet restored", context.computeOnClient(client ->
                    client.getModelManager().getBlockStateModelSet().get(gray) == original));
            context.takeScreenshot("sbu-carpets-off");
        } finally {
            context.runOnClient(client -> {
                client.player.setXRot(pitch);
                client.player.setYRot(yaw);
                mod.session().accept(previous);
                settings.clearOverride(enabled);
                mod.kernel().features().refresh();
                for (int i = 0; i < positions.size(); i++) {
                    var pos = positions.get(i);
                    client.level.setBlock(pos.below(), floors.get(i), 2);
                    client.level.setBlock(pos, saved.get(i), 2);
                }
            });
        }
    }

    private static void waitForCarpetRebuild(ClientGameTestContext context) {
        // The shared rebuild throttle uses wall time even when test ticks run faster.
        long start = System.nanoTime();
        while (System.nanoTime() - start < 2_100_000_000L) context.waitTicks(2);
        context.waitTicks(10);
    }

    private void whipTrails(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        var enabled = Setting.toggle("performance.whip_trails.enabled", false);
        try {
            context.runOnClient(client -> {
                settings.override(enabled, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(2);
            context.runOnClient(client -> {
                var player = client.player;
                var particles = mod.kernel().services().get(Particles.class);
                var ids = Set.of("minecraft:dust");
                var sent = new java.util.ArrayList<ParticleSent>();
                var seen = new java.util.ArrayList<ParticleSeen>();
                var events = mod.kernel().events();
                var owner = Id.of("test.whips");
                var packets = particles.watchSent(ids);
                var creations = particles.watch(ids);
                var first = events.subscribe(owner, ParticleSent.class, EventPriority.NORMAL, sent::add);
                var second = events.subscribe(owner, ParticleSeen.class, EventPriority.NORMAL, seen::add);
                try {
                    long before = RenderLimitHook.whipHidden();
                    for (int i = 0; i < 4; i++) {
                        player.connection.handleParticleEvent(new ClientboundLevelParticlesPacket(
                                DustParticleOptions.REDSTONE, true, true, player.getX() + Math.min(i, 2),
                                player.getY(), player.getZ(), 1f, 0f, i == 3 ? 1f : 0f, 1f, 0));
                        check("only confirmed whip dust hidden", RenderLimitHook.whipHidden() == before + (i >= 2 ? 1 : 0));
                    }
                    check("all dust reached packet and creation readers", sent.size() == 4 && seen.size() == 4);
                } finally {
                    second.close();
                    first.close();
                    creations.close();
                    packets.close();
                }
            });
        } finally {
            context.runOnClient(client -> {
                settings.clearOverride(enabled);
                mod.kernel().features().refresh();
            });
        }
    }

    /** A see-through body, a body left out, an invisible one that stays invisible, and the air fog hook. */
    private void seeThrough(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        var limits = mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.render.RenderLimits.class);
        world.getServer().runCommand("execute at @p rotated ~ 0 run summon minecraft:zombie ^1 ^ ^4 "
                + "{NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"sbu_veil\"]}");
        context.waitTicks(10);
        int id = context.computeOnClient(client -> {
            for (var entity : client.level.entitiesForRendering()) {
                if (entity instanceof net.minecraft.world.entity.monster.zombie.Zombie) return entity.getId();
            }
            return -1;
        });
        check("a zombie to fade", id != -1);
        var veil = context.computeOnClient(client -> limits.veil());
        try {
            for (int opacity : new int[] {30, 0}) {
                context.runOnClient(client -> veil.set(new io.github.maltenn.skyblockultimate.api.render.RenderLimits.Veil(
                        Set.of(id), opacity, Set.of())));
                context.waitTicks(2);
                long before = context.computeOnClient(client -> BodyFadeHook.parts());
                context.waitTicks(3);
                context.takeScreenshot("sbu-see-through-" + opacity);
                context.runOnClient(client -> {
                    var entity = client.level.getEntity(id);
                    if (entity == null) return;
                    check("veil hook applied", limits.veilAvailable());
                    check("air fog hook applied", limits.clearAirAvailable());
                    check("a body at 0 is not drawn", RenderLimitHook.mayRender(entity) == (opacity != 0));
                    check("a veiled body is asked to fade", VeilHook.fade(entity) == (opacity == 0 ? 100 : opacity));
                    // The one fade hook draws it: none of its parts while it is left out.
                    check("a veiled body is drawn see-through", BodyFadeHook.parts() > before == (opacity != 0));
                    check("no fade left over between bodies", !BodyFadeHook.fading());
                    boolean invisible = entity.isInvisible();
                    entity.setInvisible(true);
                    check("an invisible body stays invisible", VeilHook.fade(entity) == 100);
                    entity.setInvisible(invisible);
                });
            }
        } finally {
            context.runOnClient(client -> veil.close());
            world.getServer().runCommand("kill @e[tag=sbu_veil]");
            context.waitTicks(3);
        }
    }

    private void axeTrail(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var previous = context.computeOnClient(client -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        var enabled = Setting.toggle("foraging.clean_trees.enabled", true);
        var trail = Setting.toggle("foraging.clean_trees.axe_trail", true);
        try {
            context.runOnClient(client -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "foraging_2", null));
                settings.override(enabled, true);
                settings.override(trail, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(10);
            long before = context.computeOnClient(client -> {
                var services = mod.kernel().services();
                var limits = services.get(RenderLimits.class);
                check("Galatea trail rule active", limits.current().treeDebris().trail());
                long count = limits.axeTrailHidden();
                var player = client.player;
                var hand = player.getMainHandItem();
                var received = new java.util.ArrayList<Integer>();
                var watch = services.get(Particles.class).watchSent(Set.of("minecraft:wax_on"));
                var listener = mod.kernel().events().subscribe(Id.of("test.axe"), ParticleSent.class,
                        EventPriority.NORMAL, event -> received.add(event.count()));
                try {
                    player.setItemInHand(InteractionHand.MAIN_HAND, skyblockItem(Items.DIAMOND_AXE,
                            "TREECAPITATOR_AXE", "Treecapitator"));
                    for (int amount : new int[] {2, 3}) {
                        player.connection.handleParticleEvent(new ClientboundLevelParticlesPacket(
                                ParticleTypes.WAX_ON, false, false, player.getX(), player.getY(), player.getZ(),
                                0f, 0f, 0f, 1f, amount));
                    }
                    check("both wax packets reached throw tracking", received.equals(java.util.List.of(2, 3)));
                } finally {
                    player.setItemInHand(InteractionHand.MAIN_HAND, hand);
                    listener.close();
                    watch.close();
                }
                return count;
            });
            context.waitTicks(6);
            context.runOnClient(client -> check("only the axe trail was suppressed",
                    mod.kernel().services().get(RenderLimits.class).axeTrailHidden() == before + 1));
        } finally {
            context.runOnClient(client -> {
                mod.session().accept(previous);
                settings.clearOverride(trail);
                settings.clearOverride(enabled);
                mod.kernel().features().refresh();
            });
        }
    }

    private void islandSky(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        var enabled = Setting.toggle("performance.sky.enabled", false);
        var previous = context.computeOnClient(client -> mod.session().location().orElseThrow());
        var clouds = context.computeOnClient(client -> client.options.cloudStatus().get());
        float pitch = context.computeOnClient(client -> client.player.getXRot());
        context.setScreen(() -> null);
        try {
            context.runOnClient(client -> {
                client.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
                client.player.setXRot(-65);
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "mining_3", null));
                settings.override(enabled, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(10);
            context.runOnClient(client -> {
                var limits = mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.render.RenderLimits.class);
                check("cloud hook fired", limits.cloudsAvailable());
                check("sky fog mixin applied", limits.skyFogAvailable());
                check("mines hide clouds", limits.current().sky().hideClouds());
            });
            context.takeScreenshot("sbu-sky-on");
            context.runOnClient(client -> {
                settings.override(enabled, false);
                mod.kernel().features().refresh();
            });
            context.waitTicks(10);
            context.takeScreenshot("sbu-sky-off");
        } finally {
            context.runOnClient(client -> {
                client.options.cloudStatus().set(clouds);
                client.player.setXRot(pitch);
                mod.session().accept(previous);
                settings.clearOverride(enabled);
                mod.kernel().features().refresh();
            });
        }
    }

    private void tabWidgets(ClientGameTestContext context, SkyblockUltimateClient mod) {
        Id card = Id.of("everyday.tab_widgets.skills");
        var runtime = mod.hud().runtime();
        var saved = context.computeOnClient(client -> runtime.layout().copy());
        var oldTab = context.computeOnClient(client -> mod.session().tabList());
        var previous = context.computeOnClient(client -> mod.session().location().orElseThrow());
        context.setScreen(() -> null);
        try {
            context.runOnClient(client -> {
                runtime.layout().clear();
                runtime.preview(java.util.Set.of());
                mod.session().accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
                mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                        List.of(GameText.of("Info"), GameText.of("Skills: 55.3"), GameText.of(" Farming: 50"),
                                GameText.of("Profile: Apple"))));
            });
            context.waitTicks(4);
            context.setScreen(() -> new HudEditorScreen(mod.hud()));
            context.waitTicks(5);
            check("tab cards start as editor ghosts", context.computeOnClient(client -> {
                var editor = editorScreen(client).editor();
                return editor.widgets().contains(card) && editor.entry(card).hidden()
                        && editor.widgets().contains(Id.of("everyday.tab_widgets.group_profile"));
            }));
            context.runOnClient(client -> editorScreen(client).editor().select(card));
            context.getInput().pressKey(InputConstants.KEY_H);
            context.waitTicks(3);
            context.setScreen(() -> null);
            context.waitTicks(15);
            check("shown tab card draws clear of default cards", context.computeOnClient(client -> {
                var drawn = runtime.drawnRects();
                return runtime.onScreen(card) && drawn.containsKey(card) && drawn.entrySet().stream()
                        .noneMatch(e -> !e.getKey().equals(card) && e.getValue().intersects(drawn.get(card)));
            }));
            context.setScreen(() -> new HudEditorScreen(mod.hud()));
            context.waitTicks(5);
            context.runOnClient(client -> editorScreen(client).editor().select(card));
            context.getInput().pressKey(InputConstants.KEY_E);
            context.waitTicks(2);
            context.getInput().pressKey(InputConstants.KEY_H);
            context.waitTicks(3);
            check("tab card hidden only on this island", context.computeOnClient(client -> {
                var editor = editorScreen(client).editor();
                return Id.of("island.hub").equals(editor.scope()) && editor.entry(card).hidden()
                        && !runtime.layout().at(null, card).orElseThrow().hidden();
            }));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> {
                runtime.layout().replaceWith(saved);
                mod.session().accept(previous);
                mod.session().accept(oldTab);
            });
        }
    }

    /**
     * The HUD editor (design-language.md 9.13) through the real mouse: a click selects the skill
     * card (selection ring, handles, selection bar), a drag moves it (coordinates in the strip,
     * snap guides, drag shadow) and the drop commits one undo step; the selection bar's + scales
     * it; Widgets opens the list. Screenshots of each state.
     */
    private void hudEditor(ClientGameTestContext context, SkyblockUltimateClient mod) {
        Id skill = SKILL;
        double[] center = editorPoint(context, skill, 0.5f, 0.5f);
        check("editor shows the skill card", center != null);
        if (center == null) {
            return;
        }
        context.getInput().setCursorPos(center[0], center[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        check("a click selects the card",
                context.computeOnClient(client -> editorScreen(client) != null
                        && editorScreen(client).editor().selection().equals(java.util.Set.of(skill))));
        context.getInput().setCursorPos(center[0], center[1] - 200); // pointer off the card for the screenshot
        context.waitTicks(3);
        context.takeScreenshot("sbu-gametest-editor");

        // A real drag: hold, move in steps towards the screen centre, screenshot mid-drag, drop.
        double[] start = editorPoint(context, skill, 0, 0);
        double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        double screenCenter = context.computeOnClient(client -> client.getWindow().getGuiScaledWidth() / 2.0) * scale;
        context.getInput().setCursorPos(center[0], center[1]);
        context.waitTicks(1);
        context.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        double[] grabbed = editorPoint(context, skill, 0.5f, 0.5f);
        double dx = screenCenter - grabbed[0];
        for (int step = 1; step <= 8; step++) {
            context.getInput().setCursorPos(center[0] + dx * step / 8, center[1] + 8 * scale * step / 8);
            context.waitTicks(1);
        }
        context.waitTicks(2);
        check("dragging shows in the editor", context.computeOnClient(client -> editorScreen(client) != null
                && editorScreen(client).editor().dragging()));
        context.takeScreenshot("sbu-gametest-editor-drag");
        context.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        double[] end = editorPoint(context, skill, 0, 0);
        report.add("drag moved the skill card from " + start[0] + "," + start[1] + " to " + end[0] + "," + end[1]
                + " (window px)");
        check("a real mouse drag moves the card", Math.abs(end[0] - start[0]) > 20 * scale);
        check("the drop is one undo step", context.computeOnClient(client -> editorScreen(client) != null
                && editorScreen(client).editor().history().canUndo()));
        context.getInput().setCursorPos(10, 10);
        context.waitTicks(3);
        context.takeScreenshot("sbu-gametest-editor-dropped");

        // The selection bar's + scales the card, through the real mouse.
        double[] plus = chromeButton(context, io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.SCALE_UP);
        check("the selection bar shows after the drop", plus != null);
        if (plus != null) {
            context.getInput().setCursorPos(plus[0], plus[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            float scaled = context.computeOnClient(client -> mod.hud().layout().effective(skill, null)
                    .map(e -> e.placement().scale()).orElse(1f));
            check("clicking + on the selection bar scales the card (" + scaled + ")", scaled > 1.05f);
            context.takeScreenshot("sbu-gametest-editor-scaled");
        }

        // The selection bar's lock: open shows the card always, closed only while active (round 9).
        context.waitTicks(10); // let the selection bar settle after the scale step
        double[] show = chromeButton(context, io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.LOCK);
        check("the selection bar has the lock", show != null);
        if (show != null) {
            context.getInput().setCursorPos(show[0], show[1]);
            context.waitTicks(5);
            report.add("Show button at " + show[0] + "," + show[1] + " (window px)");
            context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            check("clicking the lock makes the card always shown", context.computeOnClient(client -> editorScreen(client) != null
                    && editorScreen(client).editor().show(skill) == io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS));
            context.takeScreenshot("sbu-gametest-editor-show");
            context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            check("clicking the lock again returns to When active", context.computeOnClient(client -> editorScreen(client) != null
                    && editorScreen(client).editor().show(skill) == io.github.maltenn.skyblockultimate.api.hud.Show.WHEN_ACTIVE));
        }

        // The percent is a field: click, type, Enter (round 9).
        var actions = io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.class;
        double[] percent = chromeButton(context, Enum.valueOf(actions, "SCALE"));
        check("the selection bar has the percent field", percent != null);
        if (percent != null) {
            context.getInput().setCursorPos(percent[0], percent[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            context.getInput().typeChars("130");
            context.waitTicks(2);
            context.takeScreenshot("sbu-gametest-editor-percent");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(2);
            float typed = context.computeOnClient(client -> mod.hud().layout().effective(skill, null)
                    .map(e -> e.placement().scale()).orElse(1f));
            check("typing 130 sets the card to 130 % (" + typed + ")", Math.abs(typed - 1.3f) < 0.005f);
        }
        // A double click on the card opens its page in the drawer (round 9).
        double[] twice = editorPoint(context, skill, 0.5f, 0.5f);
        context.getInput().setCursorPos(twice[0], twice[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(15);
        check("a double click opens the card's page", context.computeOnClient(client -> editorScreen(client) != null
                && skill.equals(editorScreen(client).chrome().card()) && editorScreen(client).chrome().widgetListOpen()));
        context.takeScreenshot("sbu-gametest-editor-card-page");
        for (int escape = 0; escape < 2; escape++) {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE); // back to the list, then the drawer away
            context.waitTicks(8);
        }
        check("Escape leaves the page, then the drawer", context.computeOnClient(client -> editorScreen(client) != null
                && editorScreen(client).chrome().card() == null && !editorScreen(client).chrome().widgetListOpen()));

        // The drawer's tab at the left edge slides the widget drawer in; Escape slides it out.
        double[] widgets = chromeButton(context, io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.WIDGETS);
        check("the drawer's tab waits at the left edge", widgets != null && widgets[0] < 200);
        if (widgets != null) {
            context.getInput().setCursorPos(widgets[0], widgets[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(1);
            context.takeScreenshot("sbu-gametest-editor-drawer-sliding");
            report.add("drawer slide one tick after the click: " + context.computeOnClient(client ->
                    editorScreen(client) == null ? -1f : editorScreen(client).chrome().slide()));
            context.waitTicks(8);
            check("clicking the tab slides the drawer in", context.computeOnClient(client -> editorScreen(client) != null
                    && editorScreen(client).chrome().widgetListOpen() && editorScreen(client).chrome().slide() == 1f));
            check("the selection stays while the list opens", context.computeOnClient(client -> editorScreen(client) != null
                    && editorScreen(client).editor().selection().equals(java.util.Set.of(skill))));
            report.add("editor canvas: " + context.computeOnClient(client -> {
                var e = editorScreen(client).editor();
                StringBuilder sb = new StringBuilder();
                for (Id id : e.catalog().widgets()) {
                    sb.append(id.value()).append(e.onCanvas(id) ? "=card " : e.widgets().contains(id) ? "=list " : "=system ");
                }
                return sb.toString();
            }));
            check("hidden cards are not on the canvas", context.computeOnClient(client -> {
                var e = editorScreen(client).editor();
                // Several cards may take turns at one place: the one drawn there must not be a hidden one.
                return e.catalog().widgets().stream().noneMatch(id -> e.entry(e.face(id)).hidden() && e.onCanvas(id)
                        && !e.selection().contains(id));
            }));
            context.takeScreenshot("sbu-gametest-editor-widgets");
            // Expand a collapsed group through its header, with the real mouse.
            double[] header = context.computeOnClient(client -> {
                HudEditorScreen s = editorScreen(client);
                double sc = client.getWindow().getGuiScale();
                return s.chrome().buttons().stream()
                        .filter(b -> b.action() == io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.GROUP
                                && s.chrome().groupCollapsed(b.label()))
                        .findFirst().map(b -> new double[] {b.rect().centerX() * sc, b.rect().centerY() * sc}).orElse(null);
            });
            report.add("collapsed group header: " + (header == null ? "none" : header[0] + "," + header[1]));
            if (header != null) {
                context.getInput().setCursorPos(header[0], header[1]);
                context.waitTicks(2);
                context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(3);
                context.takeScreenshot("sbu-gametest-editor-widgets-group");
            }
            // Picking a row's name selects that card (and shows it on the canvas), without hiding it.
            double[] pick = context.computeOnClient(client -> {
                HudEditorScreen s = editorScreen(client);
                double sc = client.getWindow().getGuiScale();
                return s.chrome().buttons().stream()
                        .filter(b -> b.action() == io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.SELECT_WIDGET
                                && !b.target().equals(skill))
                        .reduce((a, b) -> b)
                        .map(b -> new double[] {b.rect().x() * sc + 12, b.rect().centerY() * sc}).orElse(null);
            });
            check("the widget list has rows to pick", pick != null);
            if (pick != null) {
                context.getInput().setCursorPos(pick[0], pick[1]);
                context.waitTicks(2);
                context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(3);
                check("picking a row selects its card", context.computeOnClient(client -> editorScreen(client) != null
                        && editorScreen(client).editor().selection().size() == 1
                        && !editorScreen(client).editor().selection().contains(skill)
                        && editorScreen(client).editor().onCanvas(editorScreen(client).editor().selection().iterator().next())));
                context.takeScreenshot("sbu-gametest-editor-widgets-picked");
                context.computeOnClient(client -> {
                    editorScreen(client).editor().select(skill);
                    return null;
                });
            }
            // The wheel over the list scrolls the list; it never rescales the selected card.
            float before = context.computeOnClient(client -> mod.hud().layout().effective(skill, null)
                    .map(e -> e.placement().scale()).orElse(1f));
            double[] row = context.computeOnClient(client -> {
                HudEditorScreen s = editorScreen(client);
                if (s == null) {
                    return null;
                }
                double sc = client.getWindow().getGuiScale();
                return s.chrome().buttons().stream()
                        .filter(b -> b.action() == io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.WIDGET)
                        .findFirst().map(b -> new double[] {b.rect().centerX() * sc, b.rect().centerY() * sc}).orElse(null);
            });
            check("the widget list has rows", row != null);
            if (row != null) {
                context.getInput().setCursorPos(row[0], row[1]);
                context.waitTicks(2);
                context.getInput().scroll(-1);
                context.waitTicks(3);
                float after = context.computeOnClient(client -> mod.hud().layout().effective(skill, null)
                        .map(e -> e.placement().scale()).orElse(1f));
                check("the wheel over the widget list leaves the card's scale alone (" + after + ")", after == before);
            }
            context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            check("Escape closes the list first", context.computeOnClient(client -> editorScreen(client) != null
                    && !editorScreen(client).chrome().widgetListOpen()));
            context.waitTicks(8);
            check("the drawer slid out", context.computeOnClient(client -> editorScreen(client) != null
                    && editorScreen(client).chrome().slide() == 0f));
            check("the drawer remembers it was closed", !context.computeOnClient(client ->
                    mod.kernel().settings().get(HudEditorScreen.DRAWER_OPEN)));
            context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
            context.waitTicks(8);
            check("Tab slides the drawer in", context.computeOnClient(client -> editorScreen(client) != null
                    && editorScreen(client).chrome().widgetListOpen()));
            context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
            context.waitTicks(8);
            check("Tab slides it out again", context.computeOnClient(client -> editorScreen(client) != null
                    && !editorScreen(client).chrome().widgetListOpen()));
            context.getInput().setCursorPos(0, 0);
            context.takeScreenshot("sbu-gametest-editor-drawer-closed");
        }
    }

    /** Round 11: the list at the side is by activity; opening one shows its cards, and tabs do the same. */
    private void activities(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var group = io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.GROUP;
        var tab = io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.TAB;
        for (String activity : new String[] {"farming", "mining", "combat", "kuudra"}) {
            clickEditor(context, group, activity);
            check("opening " + activity + " in the list shows its cards", context.computeOnClient(client -> {
                var e = editorScreen(client).editor();
                return activity.equals(e.activity()) && e.widgets().stream().anyMatch(id -> e.onCanvas(id)
                        && io.github.maltenn.skyblockultimate.core.hud.editor.Activities.of(e.face(id)).equals(activity));
            }));
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(8);
            context.takeScreenshot("sbu-gametest-editor-activity-" + activity);
            noOverlap(context, activity);
            clickEditor(context, group, activity); // folds again, so every activity is back in view
        }
        // Round 12: one dungeon card; a part picked in the list is what the canvas shows, with its own switch.
        Id dungeon = Id.of("dungeons.score");
        Id blood = Id.of("dungeons.blood");
        clickEditor(context, group, "dungeons");
        check("the dungeon cards that take turns are one card", context.computeOnClient(client -> {
            var e = editorScreen(client).editor();
            return e.onCanvas(dungeon) && !e.onCanvas(blood) && e.turns(dungeon).size() > 8;
        }));
        context.takeScreenshot("sbu-gametest-editor-one-dungeon-card");
        clickEditor(context, io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.SELECT_WIDGET, "Blood room");
        check("a part picked in the list shows on the card", context.computeOnClient(client ->
                blood.equals(editorScreen(client).editor().face(dungeon))));
        context.takeScreenshot("sbu-gametest-editor-one-dungeon-card-part");
        clickEditor(context, io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.WIDGET, "Blood room");
        check("a part's switch turns off only that part", context.computeOnClient(client -> {
            var e = editorScreen(client).editor();
            boolean only = e.entry(blood).hidden() && !e.off(dungeon);
            e.toggleCard(blood);
            return only;
        }));
        clickEditor(context, group, "dungeons");
        context.setScreen(() -> null);
        context.computeOnClient(client -> {
            mod.kernel().settings().set(HudEditorScreen.ACTIVITIES, "tabs");
            mod.kernel().settings().set(HudEditorScreen.DRAWER_OPEN, false);
            return null;
        });
        context.setScreen(() -> new HudEditorScreen(mod.hud()));
        context.waitTicks(10);
        clickEditor(context, tab, "dungeons");
        check("a tab opens its activity", context.computeOnClient(client ->
                "dungeons".equals(editorScreen(client).editor().activity())));
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(8);
        context.takeScreenshot("sbu-gametest-editor-activity-tabs");
        noOverlap(context, "dungeons");
        context.setScreen(() -> null);
        context.computeOnClient(client -> {
            mod.kernel().settings().reset(HudEditorScreen.ACTIVITIES);
            return null;
        });
        context.setScreen(() -> new HudEditorScreen(mod.hud()));
        context.waitTicks(10);
    }

    /** Round 11: an activity's cards never cover each other, even with all of them on the canvas. */
    private void noOverlap(ClientGameTestContext context, String activity) {
        String pairs = context.computeOnClient(client -> {
            var e = editorScreen(client).editor();
            var on = e.widgets().stream().filter(e::onCanvas).toList();
            var rects = e.rects();
            List<String> covered = new java.util.ArrayList<>();
            for (int i = 0; i < on.size(); i++) {
                for (int j = i + 1; j < on.size(); j++) {
                    if (rects.get(on.get(i)).intersects(rects.get(on.get(j)))) {
                        covered.add(on.get(i) + rects.get(on.get(i)).toString() + " / " + on.get(j) + rects.get(on.get(j)));
                    }
                }
            }
            return String.join("; ", covered);
        });
        check("no " + activity + " cards overlap (" + pairs + ")", pairs.isEmpty());
    }

    /** The middle of an editor button in window pixels, or null while it is not on screen. */
    private static double[] editorButton(ClientGameTestContext context,
            io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action action, String label) {
        return context.computeOnClient(client -> {
            double sc = client.getWindow().getGuiScale();
            return editorScreen(client).chrome().buttons().stream()
                    .filter(b -> b.action() == action && label.equals(b.label())).findFirst()
                    .map(b -> new double[] {b.rect().centerX() * sc, b.rect().centerY() * sc}).orElse(null);
        });
    }

    private void clickEditor(ClientGameTestContext context, io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action action, String label) {
        double[] at = editorButton(context, action, label);
        // A row further down the list: turn the wheel over it, down and then back up.
        for (int i = 0; at == null && i < 160; i++) {
            double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
            context.getInput().setCursorPos(60 * scale, 150 * scale);
            context.getInput().scroll(i < 80 ? -1 : 1);
            context.waitTicks(1);
            at = editorButton(context, action, label);
        }
        check("the editor has " + label + " to click", at != null);
        if (at != null) {
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
        }
    }

    private static HudEditorScreen editorScreen(net.minecraft.client.Minecraft client) {
        return client.gui.screen() instanceof HudEditorScreen s ? s : null;
    }

    /** A point inside a card on the editor canvas, in window pixels, or null. */
    static double[] editorPoint(ClientGameTestContext context, Id widget, float fx, float fy) {
        return context.computeOnClient(client -> {
            HudEditorScreen s = editorScreen(client);
            if (s == null) {
                return null;
            }
            var editor = s.editor();
            Rect r = editor.rects().get(widget);
            if (r == null) {
                return null;
            }
            r = io.github.maltenn.skyblockultimate.core.hud.PlacementResolver.clamp(r, editor.screen());
            float view = editor.viewScale() * editor.space().factor();
            double scale = client.getWindow().getGuiScale();
            return new double[] {(editor.viewOffsetX() + (r.x() + r.width() * fx) * view) * scale,
                    (editor.viewOffsetY() + (r.y() + r.height() * fy) * view) * scale};
        });
    }

    /** The centre of an editor control as last drawn, in window pixels, or null. */
    private static double[] chromeButton(ClientGameTestContext context,
                                         io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action action) {
        return context.computeOnClient(client -> {
            HudEditorScreen s = editorScreen(client);
            if (s == null) {
                return null;
            }
            double scale = client.getWindow().getGuiScale();
            for (var b : s.chrome().buttons()) {
                if (b.action() == action && b.enabled()) {
                    return new double[] {b.rect().centerX() * scale, b.rect().centerY() * scale};
                }
            }
            return null;
        });
    }

    // ---- Inventory, chests and SkyBlock menus (design-language.md 9.4 and 9.5) ----------------------

    private static final String PANE = " ";

    private void armorColor(ClientGameTestContext context, SkyblockUltimateClient mod) {
        check("one armour swatch reads the stack colour", context.computeOnClient(client -> {
            var inventory = client.player.getInventory();
            var saved = inventory.getItem(9);
            var settings = mod.kernel().settings();
            var hex = Setting.choice("items.armor_color.hex", "shift", "shift", "always", "off");
            var previous = settings.get(hex);
            try {
                settings.set(hex, "always");
                var stack = skyblockItem(Items.LEATHER_CHESTPLATE, "FAIRY_CHESTPLATE", "Fairy Chestplate",
                        "RARE CHESTPLATE");
                stack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x1F0030));
                inventory.setItem(9, stack);
                return Screen.getTooltipFromItem(client, inventory.getItem(9)).stream()
                        .filter(line -> line.getString().contains("#1F0030")).count() == 1;
            } finally {
                inventory.setItem(9, saved);
                settings.set(hex, previous);
            }
        }));
    }

    /** A SkyBlock item: custom data with its id, a name and the rarity line as the last lore line. */
    static ItemStack skyblockItem(Item item, String id, String name, String... lore) {
        CompoundTag data = new CompoundTag();
        data.putString("id", id);
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lore)
                .map(line -> (Component) Component.literal(line)).toList()));
        return stack;
    }

    private static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    /**
     * The SkyBlock Menu's skills button as Hypixel sends it: a green name and grey lore, no vanilla
     * attribute lines. The name keeps the game's italic for a custom name (round 7: tooltips must
     * draw it upright).
     */
    private static ItemStack skillsButton() {
        ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Your Skills").withStyle(net.minecraft.ChatFormatting.GREEN));
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                (Component) Component.literal("View your Skill progression and").withStyle(net.minecraft.ChatFormatting.GRAY),
                Component.literal("rewards.").withStyle(net.minecraft.ChatFormatting.GRAY),
                Component.empty(),
                Component.literal("33.4 Skill Avg. ").withStyle(net.minecraft.ChatFormatting.GOLD)
                        .append(Component.literal("(non-cosmetic)").withStyle(net.minecraft.ChatFormatting.DARK_GRAY)),
                Component.empty(),
                Component.literal("Click to view!").withStyle(net.minecraft.ChatFormatting.YELLOW))));
        return stack;
    }

    /** Slots of the fake SkyBlock Menu that hold buttons; every other slot is a filler pane. */
    static final Map<Integer, ItemStack> BUTTONS = new java.util.LinkedHashMap<>();

    static SimpleContainer skyblockMenu() {
        BUTTONS.clear();
        BUTTONS.put(13, named(Items.PLAYER_HEAD, "Your SkyBlock Profile"));
        BUTTONS.put(19, skillsButton());
        BUTTONS.put(20, named(Items.PAINTING, "Collections"));
        BUTTONS.put(21, named(Items.BOOK, "Recipe Book"));
        BUTTONS.put(22, named(Items.EXPERIENCE_BOTTLE, "SkyBlock Leveling"));
        BUTTONS.put(23, named(Items.WRITABLE_BOOK, "Quest Log"));
        BUTTONS.put(24, named(Items.CLOCK, "Calendar and Events"));
        BUTTONS.put(25, named(Items.CHEST, "Storage"));
        BUTTONS.put(29, named(Items.BUNDLE, "Your Bags"));
        BUTTONS.put(30, named(Items.BONE, "Pets"));
        BUTTONS.put(31, named(Items.CRAFTING_TABLE, "Crafting Table"));
        BUTTONS.put(32, named(Items.LEATHER_CHESTPLATE, "Wardrobe"));
        BUTTONS.put(33, named(Items.HEART_OF_THE_SEA, "Personal Bank"));
        BUTTONS.put(47, named(Items.MAP, "Profile Management"));
        BUTTONS.put(48, named(Items.ARROW, "Go Back"));
        BUTTONS.put(49, named(Items.BARRIER, "Close"));
        BUTTONS.put(50, named(Items.REDSTONE_TORCH, "Settings"));
        BUTTONS.put(51, named(Items.COOKIE, "Booster Cookie"));
        SimpleContainer container = new SimpleContainer(54);
        for (int i = 0; i < 54; i++) {
            container.setItem(i, BUTTONS.containsKey(i) ? BUTTONS.get(i).copy() : named(Items.STAINED_GLASS_PANE.black(), PANE));
        }
        return container;
    }

    static void fillInventory(Player player) {
        var inv = player.getInventory();
        inv.clearContent();
        inv.setItem(0, skyblockItem(Items.DIAMOND_SWORD, "ASPECT_OF_THE_DRAGONS", "Aspect of the Dragons",
                "Damage: +225", "LEGENDARY SWORD"));
        inv.setItem(1, skyblockItem(Items.BOW, "RUNAANS_BOW", "Runaan's Bow", "LEGENDARY BOW"));
        inv.setItem(2, skyblockItem(Items.GOLDEN_PICKAXE, "STONK_PICKAXE", "Stonk", "EPIC PICKAXE"));
        inv.setItem(3, skyblockItem(Items.IRON_PICKAXE, "PICKONIMBUS", "Pickonimbus 2000", "RARE PICKAXE"));
        inv.setItem(4, skyblockItem(Items.ENDER_PEARL, "ASPECT_OF_THE_END", "Aspect of the End", "RARE SWORD"));
        inv.setItem(8, skyblockItem(Items.NETHER_STAR, "SKYBLOCK_MENU", "SkyBlock Menu", "COMMON"));
        inv.setItem(9, skyblockItem(Items.AMETHYST_SHARD, "ENCHANTED_AMETHYST", "Enchanted Amethyst", "UNCOMMON"));
        inv.getItem(9).setCount(16);
        inv.setItem(10, new ItemStack(Items.DIAMOND, 64));
        inv.setItem(11, new ItemStack(Items.IRON_INGOT, 3));
        inv.setItem(13, skyblockItem(Items.CARROT, "ENCHANTED_CARROT", "Enchanted Carrot", "UNCOMMON"));
        inv.getItem(13).setCount(64);
        inv.setItem(18, skyblockItem(Items.HEART_OF_THE_SEA, "TITANIUM", "Refined Titanium", "EPIC"));
        inv.setItem(22, skyblockItem(Items.ENDER_EYE, "SUMMONING_EYE", "Summoning Eye", "EPIC"));
        inv.setItem(25, skyblockItem(Items.BLAZE_ROD, "DRAGON_CLAW", "Dragon Claw", "MYTHIC"));
        inv.setItem(31, new ItemStack(Items.EMERALD, 9));
        inv.setItem(34, skyblockItem(Items.NETHER_STAR, "DIVAN_FRAGMENT", "Divan Fragment", "DIVINE"));
    }

    private void priceHistory(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var mapping = context.computeOnClient(c -> net.minecraft.client.KeyMapping.get("key.skyblockultimate.item_history"));
        var original = context.computeOnClient(c ->
                net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(mapping));
        try {
            world.getServer().runCommand("gamemode survival @a");
            context.runOnClient(c -> {
                mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                        "gametest", "SKYBLOCK", null, "hub", "Hub"));
                mapping.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_F6));
            });
            var chest = new SimpleContainer(27);
            chest.setItem(13, skyblockItem(Items.IRON_SWORD, "HYPERION", "Hyperion", "LEGENDARY SWORD"));
            open(context, world, chest, 3, "Chest");
            var menu = context.computeOnClient(c -> c.gui.screen());
            var passed = new java.util.concurrent.atomic.AtomicBoolean();
            context.runOnClient(c -> net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
                    .beforeKeyPress(menu).register((screen, key) -> {
                        if (mapping.matches(key)) passed.set(true);
                    }));
            double[] empty = slotCentre(context, 12, false);
            double[] sword = slotCentre(context, 13, false);
            var filtered = new java.util.concurrent.atomic.AtomicBoolean();
            var filter = context.computeOnClient(c -> mod.services().tooltips().hideMenu(Id.of("test.filter"),
                    (openMenu, slot, path) -> {
                        if (slot != 13 || !path.equals("iron_sword")) return false;
                        filtered.set(true);
                        return true;
                    }));
            try {
                context.getInput().setCursorPos(sword[0], sword[1]);
                context.waitTicks(5);
                context.runOnClient(c -> TooltipStyle.forget());
                context.waitTicks(3);
                check("slot tooltip filter sees the hovered sword", filtered.get());
                check("a filtered slot shows no tooltip",
                        context.computeOnClient(c -> TooltipStyle.lastShown(60_000) == null));
            } finally {
                context.runOnClient(c -> filter.close());
            }
            context.waitTicks(3);
            check("the tooltip returns without the filter",
                    context.computeOnClient(c -> TooltipStyle.lastShown(60_000) != null));
            context.getInput().setCursorPos(empty[0], empty[1]);
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_F6);
            context.waitTicks(3);
            check("history leaves an ordinary empty slot key alone", passed.get()
                    && context.computeOnClient(c -> c.gui.screen() == menu));

            double[] box = context.computeOnClient(c -> {
                var bounds = mod.menuExtras().searchBox().orElseThrow();
                double scale = c.getWindow().getGuiScale();
                return new double[] {bounds.centerX() * scale, bounds.centerY() * scale};
            });
            context.getInput().setCursorPos(box[0], box[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            context.getInput().setCursorPos(sword[0], sword[1]);
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_F6);
            context.waitTicks(4);
            check("focused search blocks history", context.computeOnClient(c ->
                    c.gui.screen() == menu && mod.menuExtras().searchFocused()));
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.getInput().setCursorPos(empty[0], empty[1]);
            context.waitTicks(3);
            context.getInput().setCursorPos(sword[0], sword[1]);
            context.waitTicks(4);
            check("history has a hovered sword after leaving search", context.computeOnClient(c -> {
                var hovered = ((io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker) menu)
                        .sbu$hoveredSlot();
                return !mod.menuExtras().searchFocused() && hovered != null && hovered.slot().getItem().is(Items.IRON_SWORD);
            }));
            context.getInput().pressKey(InputConstants.KEY_F6);
            context.waitTicks(5);
            String screen = context.computeOnClient(c -> c.gui.screen() == null ? "none"
                    : c.gui.screen().getClass().getSimpleName() + " " + c.gui.screen().getNarrationMessage().getString());
            check("history asks for the exact item (" + screen + ")", context.computeOnClient(c ->
                    c.gui.screen() instanceof net.minecraft.client.gui.screens.ConfirmLinkScreen confirm
                    && confirm.getNarrationMessage().getString().contains("https://sky.coflnet.com/item/HYPERION")));
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
            check("cancelling history returns to the same menu", context.computeOnClient(c -> c.gui.screen() == menu));
            context.getInput().setCursorPos(sword[0], sword[1]);
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_F4);
            context.waitTicks(5);
            check("F4 still opens the wiki", context.computeOnClient(c ->
                    c.gui.screen() instanceof net.minecraft.client.gui.screens.ConfirmLinkScreen confirm
                    && confirm.getNarrationMessage().getString().contains("Hyperion")));
        } finally {
            context.setScreen(() -> null);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.runOnClient(c -> {
                mapping.setKey(original);
                mod.session().accept(previous);
            });
            context.waitTicks(3);
        }
    }

    static void open(ClientGameTestContext context, TestSingleplayerContext world, SimpleContainer container,
            int rows, String title) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> rows == 6
                    ? ChestMenu.sixRows(id, inventory, container) : ChestMenu.threeRows(id, inventory, container),
                    Component.literal(title)));
        });
        context.waitTicks(10);
    }

    /** The advancement toasts of the fresh world would cover the right half of the menu screenshots. */
    static void clearToasts(ClientGameTestContext context) {
        context.runOnClient(client -> client.gui.toastManager().clear());
        context.waitTicks(2);
    }

    /** The window position of a slot's centre, or null; {@code own} picks the player's slot of that index. */
    static double[] slotCentre(ClientGameTestContext context, int index, boolean own) {
        return context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
                return null;
            }
            double scale = client.getWindow().getGuiScale();
            for (SlotWidget w : io.github.maltenn.skyblockultimate.platform.item.SlotWidgets.of(screen)) {
                Slot slot = w.slot();
                if ((slot.container instanceof Inventory) == own && slot.getContainerSlot() == index) {
                    return new double[] {(w.getX() + 9) * scale, (w.getY() + 9) * scale};
                }
            }
            return null;
        });
    }

    private static String clientSlot(ClientGameTestContext context, int index, boolean own) {
        return context.computeOnClient(client -> {
            for (Slot slot : client.player.containerMenu.slots) {
                if ((slot.container instanceof Inventory) == own && slot.getContainerSlot() == index) {
                    ItemStack stack = slot.getItem();
                    return stack.isEmpty() ? "" : stack.getHoverName().getString() + " x" + stack.getCount();
                }
            }
            return "missing";
        });
    }

    /**
     * The last normally drawn frame. {@code takeScreenshot} draws its frame inside the game tick, where world
     * shapes go to the tick's collector and never reach the picture.
     */
    static void frameShot(ClientGameTestContext context, String name) {
        context.computeOnClient(client -> {
            net.minecraft.client.Screenshot.grab(client.gameDirectory, name + ".png", client.gameRenderer.mainRenderTarget(), 1,
                    message -> { });
            return null;
        });
        context.waitTicks(5);
    }

    private void clickSlot(ClientGameTestContext context, int index, boolean own) {
        double[] at = slotCentre(context, index, own);
        if (at == null) {
            check("slot " + index + (own ? " (inventory)" : "") + " is on screen", false);
            return;
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        // Minecraft 26.4 numbers mouse buttons from 1: 1 is the left button.
        context.getInput().pressMouse(1);
        context.waitTicks(4);
    }

    /** Tab writes a suggested price with a decimal into a sign's line through the real key. */
    private void signPrice(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var offer = context.computeOnClient(c -> {
            mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "SKYBLOCK", null, "hub", "Hub"));
            return mod.services().signSuggestions().add(Id.of("gametest.sign"), lines -> java.util.Optional.of(
                    new io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion("1234.5", "Old price")));
        });
        try {
            context.setScreen(() -> {
                // The screen closes itself when its sign has no level or is out of reach.
                var client = net.minecraft.client.Minecraft.getInstance();
                var sign = new net.minecraft.world.level.block.entity.SignBlockEntity(client.player.blockPosition(),
                        net.minecraft.world.level.block.Blocks.OAK_SIGN.defaultBlockState());
                sign.setLevel(client.level);
                return new net.minecraft.client.gui.screens.inventory.SignEditScreen(sign,
                        net.minecraft.world.level.block.entity.SignTextSlot.FRONT, false);
            });
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_TAB);
            context.waitTicks(2);
            check("Tab writes a decimal price on the sign", context.computeOnClient(c ->
                    c.gui.screen() instanceof io.github.maltenn.skyblockultimate.platform.mixin.AbstractSignEditScreenAccessor sign
                            && sign.sbu$messages()[0].equals("1234.5")));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                offer.close();
                mod.session().accept(previous);
            });
        }
    }

    private void loadoutClick(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var enabled = Setting.toggle("items.loadouts.enabled", true);
        var slot = io.github.maltenn.skyblockultimate.api.value.ValueKey.of("loadout.slot", Long.class);
        var clicks = new java.util.concurrent.atomic.AtomicInteger();
        try {
            context.runOnClient(c -> {
                mod.kernel().settings().override(enabled, true);
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                mod.session().accept(new Facts.Chat(GameText.of("You equipped Loadout 1!"), false));
            });
            world.getServer().runOnServer(server -> {
                var chest = new SimpleContainer(54);
                var icon = new ItemStack(Items.PAPER);
                icon.set(DataComponents.CUSTOM_NAME, Component.literal("Mining"));
                icon.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                        Component.literal("Left-click to equip!"), Component.literal("Right-click to edit"))));
                chest.setItem(15, icon);
                var owner = server.getPlayerList().getPlayers().getFirst();
                owner.closeContainer();
                owner.openMenu(new SimpleMenuProvider((id, inventory, player) -> new ChestMenu(
                        net.minecraft.world.inventory.MenuType.GENERIC_9x6, id, inventory, chest, 6) {
                    @Override public void clicked(int index, int button, net.minecraft.world.inventory.ContainerInput input,
                                                   Player who) {
                        if (index == 15 && button == 0) clicks.incrementAndGet();
                    }
                }, Component.literal("(1/3) Loadouts")));
            });
            context.waitTicks(12);
            clickSlot(context, 15, false);
            check("one click waits for loadout confirmation", clicks.get() == 1 &&
                    context.computeOnClient(c -> mod.session().values().get(slot).orElse(0L) == 1));
            context.runOnClient(c -> mod.session().accept(new Facts.Chat(GameText.of("You equipped Mining!"), false)));
            check("exact name confirms the clicked loadout",
                    context.computeOnClient(c -> mod.session().values().get(slot).orElse(0L) == 2));
        } finally {
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.runOnClient(c -> {
                mod.kernel().settings().clearOverride(enabled);
                mod.session().accept(previous);
            });
            context.waitTicks(5);
        }
    }

    private void dnaGuard(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        var enabled = Setting.toggle("garden.dna_analyzer.enabled", true);
        var guard = Setting.toggle("garden.dna_analyzer.guard_close", true);
        var settings = mod.kernel().settings();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var clicks = new java.util.concurrent.atomic.AtomicInteger();
        world.getServer().runCommand("gamemode survival @a");
        try {
            context.runOnClient(c -> {
                settings.override(enabled, true);
                settings.override(guard, true);
                mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                        "gametest", "SKYBLOCK", null, "farming_1", "Farming Islands"));
            });
            world.getServer().runOnServer(server -> {
                var chest = new SimpleContainer(54);
                var colors = List.of(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.YELLOW,
                        net.minecraft.ChatFormatting.BLUE, net.minecraft.ChatFormatting.GREEN);
                for (int slot = 9; slot <= 44; slot++) {
                    int row = slot / 9 - 1;
                    if (slot == 10 || slot == 37) row = 3 - row;
                    var strand = new ItemStack(Items.PAPER);
                    strand.set(DataComponents.CUSTOM_NAME, Component.literal("DNA").withStyle(colors.get(row)));
                    chest.setItem(slot, strand);
                }
                var close = new ItemStack(Items.BARRIER);
                close.set(DataComponents.CUSTOM_NAME, Component.literal("Close"));
                chest.setItem(49, close);
                var owner = server.getPlayerList().getPlayers().getFirst();
                owner.closeContainer();
                owner.openMenu(new SimpleMenuProvider((id, inventory, player) -> new ChestMenu(
                        net.minecraft.world.inventory.MenuType.GENERIC_9x6, id, inventory, chest, 6) {
                    @Override public void clicked(int slot, int button, net.minecraft.world.inventory.ContainerInput input,
                                                   Player who) {
                        // Server menu buttons stay put.
                        if (slot == 49) clicks.incrementAndGet();
                    }
                }, Component.literal("Phantomleaf DNA")));
            });
            context.waitTicks(12);
            check("DNA highlights both cells", context.computeOnClient(c -> {
                var menu = mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class)
                        .menu().orElseThrow();
                return List.of(10, 37).stream().allMatch(slot -> mod.services().slotOverlays()
                        .menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                        .filter(mark -> mark.highlight().isPresent()).isPresent());
            }));
            clickSlot(context, 49, false);
            check("DNA close stays local", clicks.get() == 0);
            check("DNA warning", context.computeOnClient(c ->
                    c.gui.hud.getChat() instanceof ChatStyle.View view && view.sbu$messages().stream()
                            .anyMatch(m -> m.content().getString().contains(
                                    "Close the DNA Analyzer? Click again to close"))));
            clickSlot(context, 49, false);
            check("DNA repeat reaches server once", clicks.get() == 1);
            context.runOnClient(c -> settings.override(guard, false));
            clickSlot(context, 49, false);
            check("DNA guard disabled", clicks.get() == 2);
        } finally {
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.runOnClient(c -> {
                settings.clearOverride(guard);
                settings.clearOverride(enabled);
                mod.session().accept(previous);
            });
            context.waitTicks(5);
        }
    }

    private void capeGuard(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        var enabled = Setting.toggle("garden.contest_cape.enabled", true);
        var stop = Setting.toggle("garden.contest_cape.stop", false);
        var settings = mod.kernel().settings();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var clicks = new java.util.concurrent.atomic.AtomicInteger();
        world.getServer().runCommand("gamemode survival @a");
        try {
            context.runOnClient(c -> {
                settings.override(enabled, true);
                settings.override(stop, true);
                mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                        "gametest", "SKYBLOCK", null, "garden", "Garden"));
            });
            // The inventory is not read while a menu is open, so the cape is there first, as in the game.
            world.getServer().runOnServer(server -> {
                var owner = server.getPlayerList().getPlayers().getFirst();
                owner.closeContainer();
                owner.getInventory().setItem(20, skyblockItem(Items.PAPER, "ZORROS_CAPE", "Zorro's Cape"));
            });
            context.waitTicks(30);
            world.getServer().runOnServer(server -> {
                var contest = new ItemStack(Items.PAPER);
                contest.set(DataComponents.CUSTOM_NAME, Component.literal("Spring 31st, Year 494"));
                contest.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                        Component.literal("Wheat Contest"), Component.literal("You placed in the GOLD bracket!"),
                        Component.literal("Click to claim reward!"))));
                var chest = new SimpleContainer(54);
                chest.setItem(10, contest);
                var owner = server.getPlayerList().getPlayers().getFirst();
                owner.closeContainer();
                owner.openMenu(new SimpleMenuProvider((id, inventory, player) -> new ChestMenu(
                        net.minecraft.world.inventory.MenuType.GENERIC_9x6, id, inventory, chest, 6) {
                    @Override public void clicked(int slot, int button, net.minecraft.world.inventory.ContainerInput input,
                                                   Player who) {
                        // Server menu buttons stay put.
                        if (slot == 10) clicks.incrementAndGet();
                    }
                }, Component.literal("Your Contests")));
            });
            context.waitTicks(12);
            clickSlot(context, 10, false);
            check("claim without the cape stays local", clicks.get() == 0);
            clickSlot(context, 10, false);
            check("repeated claim reaches the server once", clicks.get() == 1);
            context.runOnClient(c -> settings.override(stop, false));
            clickSlot(context, 10, false);
            check("claims are never stopped unless chosen", clicks.get() == 2);
        } finally {
            world.getServer().runOnServer(server -> {
                var owner = server.getPlayerList().getPlayers().getFirst();
                owner.closeContainer();
                owner.getInventory().setItem(20, ItemStack.EMPTY);
            });
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.runOnClient(c -> {
                settings.clearOverride(stop);
                settings.clearOverride(enabled);
                mod.session().accept(previous);
            });
            context.waitTicks(5);
        }
    }

    private void huntrapGuard(ClientGameTestContext context, TestSingleplayerContext world,
                              SkyblockUltimateClient mod) {
        var enabled = Setting.toggle("foraging.huntrap_guard.enabled", true);
        var settings = mod.kernel().settings();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var clicks = new java.util.concurrent.atomic.AtomicInteger();
        world.getServer().runCommand("gamemode survival @a");
        try {
            context.runOnClient(c -> {
                settings.override(enabled, true);
                mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                        "gametest", "SKYBLOCK", null, "galatea", "Galatea"));
            });
            java.util.function.Consumer<String> openChest = title -> {
                var chest = new SimpleContainer(27);
                chest.setItem(10, skyblockItem(Items.PAPER, "RETIA_BASICA", "Small Huntrap", "Status: EMPTY", "COMMON"));
                chest.setItem(11, skyblockItem(Items.PAPER, "RETIA_BASICA", "Small Huntrap", "Status: ACTIVE", "COMMON"));
                world.getServer().runOnServer(server -> {
                    var owner = server.getPlayerList().getPlayers().getFirst();
                    owner.closeContainer();
                    owner.openMenu(new SimpleMenuProvider((id, inventory, player) -> new ChestMenu(
                            net.minecraft.world.inventory.MenuType.GENERIC_9x3, id, inventory, chest, 3) {
                        @Override public void clicked(int slot, int button, net.minecraft.world.inventory.ContainerInput input,
                                                      Player who) {
                            clicks.incrementAndGet();
                            super.clicked(slot, button, input, who);
                        }
                    }, Component.literal(title)));
                });
                context.waitTicks(12);
            };
            openChest.accept("Hunting Toolkit");
            clickSlot(context, 10, false);
            check("empty huntrap stays local", clicks.get() == 0);
            check("huntrap warning names the trap", context.computeOnClient(c ->
                    c.gui.hud.getChat() instanceof ChatStyle.View view && view.sbu$lines().stream()
                            .anyMatch(l -> ChatStyle.plain(l.content()).contains("Kept Small Huntrap: empty trap"))));
            clickSlot(context, 10, false);
            check("repeat reaches the server once", clicks.get() == 1);

            openChest.accept("Hunting Toolkit");
            context.getInput().holdKey(InputConstants.KEY_LSHIFT);
            try {
                clickSlot(context, 10, false);
            } finally {
                context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
            }
            check("huntrap shift-click stays local", clicks.get() == 1);
            // All three inputs share MENU. Clear the pending confirmation between independent cases.
            Runnable resetGuard = () -> context.runOnClient(c -> {
                settings.override(enabled, false);
                mod.kernel().features().refresh();
                settings.override(enabled, true);
                mod.kernel().features().refresh();
            });
            resetGuard.run();
            context.getInput().pressKey(InputConstants.KEY_1);
            context.waitTicks(4);
            check("huntrap number swap stays local", clicks.get() == 1);
            resetGuard.run();
            clickSlot(context, 11, false);
            check("non-empty huntrap reaches server", clicks.get() == 2);

            openChest.accept("Chest");
            clickSlot(context, 10, false);
            check("ordinary chest allows empty trap", clicks.get() == 3);
            openChest.accept("Chest");
            clickSlot(context, 11, false);
            check("ordinary chest allows active trap", clicks.get() == 4);
        } finally {
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.runOnClient(c -> {
                settings.clearOverride(enabled);
                mod.session().accept(previous);
            });
            context.waitTicks(5);
        }
    }

    /** On the real keyboard, as the key asks it whether it is still held. */
    private void pestWarpKey(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var keys = mod.commandKeys();
        var settings = mod.kernel().settings();
        var gap = io.github.maltenn.skyblockultimate.core.keys.KeyBook.MIN_GAP;
        var sent = new java.util.concurrent.CopyOnWriteArrayList<String>();
        int key = InputConstants.KEY_F20;
        var mapping = context.computeOnClient(c -> java.util.Arrays.stream(c.options.keyMappings)
                .filter(k -> k.getName().equals("key.skyblockultimate.command_1")).findFirst().orElseThrow());
        var binding = context.computeOnClient(c -> InputConstants.getKey(mapping.saveString()));
        var saved = context.computeOnClient(c -> keys.book.plan(1));
        var original = context.computeOnClient(c -> keys.sender.sink);
        long oldGap = context.computeOnClient(c -> settings.get(gap));
        var screen = context.computeOnClient(c -> c.gui.screen());
        java.util.function.Consumer<String> island = mode -> mod.session().accept(
                new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location("gametest", "SKYBLOCK", null, mode, mode));
        Runnable spawn = () -> mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Chat(
                io.github.maltenn.skyblockultimate.domain.fact.GameText.of("GROSS! A  Pest has appeared in Plot - 14!"), false));
        Runnable press = () -> {
            context.getInput().pressKey(key);
            context.waitTicks(3);
        };
        try {
            context.runOnClient(client -> {
                keys.sender.sink = sent::add;
                settings.set(gap, 0L);
                client.gui.setScreen(null);
                mapping.setKey(InputConstants.Type.KEYBOARD.getOrCreate(key));
                net.minecraft.client.KeyMapping.resetMapping();
                island.accept("garden");
                keys.book.put(1, new io.github.maltenn.skyblockultimate.core.keys.KeyPlan(
                        List.of(), "plottp {garden.pest_warp}"));
                spawn.run();
            });
            context.getInput().holdKey(key);
            context.waitTicks(3);
            check("pest key fills once", sent.equals(List.of("plottp 14")));
            context.runOnClient(client -> client.keyboardHandler.keyPress(client.getWindow().handle(),
                    InputConstants.REPEAT, new net.minecraft.client.input.KeyEvent(key, 0, 0, true)));
            context.waitTicks(3);
            context.getInput().releaseKey(key);
            context.waitTicks(3);
            check("holding the pest key does not repeat", sent.size() == 1);
            context.runOnClient(client -> island.accept("hub"));
            press.run();
            check("missing pest destination sends nothing", sent.size() == 1);
            context.runOnClient(client -> {
                client.getConnection().sendCommand("sbu key set 1 warp garden");
                client.getConnection().sendCommand("sbu key when 1 garden.pest_warp_pests > 0 do plottp {garden.pest_warp}");
            });
            press.run();
            check("absent pest count chooses spawn", sent.equals(List.of("plottp 14", "warp garden")));
            context.runOnClient(client -> {
                island.accept("garden");
                spawn.run();
                client.gui.setScreen(new InventoryScreen(client.player));
            });
            press.run();
            check("open inventory blocks pest key", sent.size() == 2);
            // As the player closes it: only then is the creative inventory no longer the open container.
            context.runOnClient(client -> client.gui.screen().onClose());
            context.waitTicks(3);
            press.run();
            check("conditional pest key", sent.equals(List.of("plottp 14", "warp garden", "plottp 14")));
            sent.clear();
            context.runOnClient(client -> {
                island.accept("hub");
                keys.book.put(1, new io.github.maltenn.skyblockultimate.core.keys.KeyPlan(List.of(), "warp garden"));
            });
            context.waitTicks(3);
            context.runOnClient(client -> mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Chat(
                    io.github.maltenn.skyblockultimate.domain.fact.GameText.of("CAUGHT! You cocooned a Yeti!"), false)));
            press.run();
            check("a warp key asks while a rare mob is cocooned", sent.isEmpty());
            press.run();
            check("the second press warps", sent.equals(List.of("warp garden")));
        } finally {
            context.getInput().releaseKey(key);
            context.runOnClient(client -> {
                keys.sender.sink = original;
                mapping.setKey(binding);
                net.minecraft.client.KeyMapping.resetMapping();
                keys.book.put(1, saved);
                settings.set(gap, oldGap);
                client.gui.setScreen(screen);
            });
            context.waitTicks(3);
        }
    }

    private void warpAliases(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var custom = context.computeOnClient(c -> settings.get(WarpAlias.CUSTOM));
        var off = context.computeOnClient(c -> settings.get(WarpAlias.OFF));
        var builtIn = context.computeOnClient(c -> settings.get(WarpAlias.BUILT_IN));
        var sent = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var hook = context.computeOnClient(c -> AliasHost.observeForTest(sent::add));
        try {
            context.runOnClient(c -> {
                settings.set(WarpAlias.CUSTOM, "");
                settings.set(WarpAlias.OFF, "");
                settings.set(WarpAlias.BUILT_IN, true);
                mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                        "gametest", "SKYBLOCK", null, "hub", "Hub"));
            });
            context.waitTicks(3);
            enterAlias(context, "/crypt");
            check("one warp for /crypt " + sent, sent.equals(List.of("warp crypt")));
            sent.clear();
            enterAlias(context, "/pk Steve");
            enterAlias(context, "/pt Steve");
            enterAlias(context, "/pt");
            check("party short commands, and /pt alone stays Hypixel's " + sent,
                    sent.equals(List.of("party kick Steve", "party transfer Steve", "pt")));
            sent.clear();
            enterAlias(context, "/18");
            enterAlias(context, "/b 3");
            check("a typed part is filled in, one command each " + sent, sent.equals(List.of("backpack 18", "backpack 3")));
            enterAlias(context, "/sbu alias add zz warp garden");
            sent.clear();
            enterAlias(context, "/zz");
            check("custom alias " + sent, sent.equals(List.of("warp garden")));
            enterAlias(context, "/sbu alias add help warp garden");
            check("declared alias saved", context.computeOnClient(c -> AliasHost.declared("help")
                    && settings.get(WarpAlias.CUSTOM).contains("help warp garden")));
            sent.clear();
            enterAlias(context, "/help");
            check("server command wins " + sent, sent.equals(List.of("help")));

            context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
            context.getInput().typeChars("/cry");
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_TAB);
            context.waitTicks(2);
            check("Tab completes /cry", context.computeOnClient(c ->
                    c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen chat
                            && chat.getFocused() instanceof net.minecraft.client.gui.components.EditBox field
                            && field.getValue().equals("/crypt")));
            context.setScreen(() -> null);
            context.runOnClient(c -> mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Chat(
                    io.github.maltenn.skyblockultimate.domain.fact.GameText.of(
                            "                 You have 226 materials stashed away!"), false)));
            sent.clear();
            context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
            context.getInput().typeChars("/viewstash ");
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_TAB);
            context.waitTicks(2);
            check("Tab puts the filled stash first and sends nothing", sent.isEmpty() && context.computeOnClient(c ->
                    c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen chat
                            && chat.getFocused() instanceof net.minecraft.client.gui.components.EditBox field
                            && field.getValue().equals("/viewstash material")));
            context.setScreen(() -> null);
            enterAlias(context, "/sbu status");
            check("status still runs", context.computeOnClient(c ->
                    c.gui.hud.getChat() instanceof ChatStyle.View view && view.sbu$messages().stream()
                            .anyMatch(m -> m.content().getString().contains("[SBU] HUD: "))));
            context.runOnClient(c -> mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "BEDWARS", null, null, null)));
            context.waitTicks(3);
            sent.clear();
            enterAlias(context, "/crypt");
            check("off SkyBlock " + sent, sent.equals(List.of("crypt")));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                hook.close();
                settings.set(WarpAlias.CUSTOM, custom);
                settings.set(WarpAlias.OFF, off);
                settings.set(WarpAlias.BUILT_IN, builtIn);
                mod.session().accept(previous);
            });
            context.waitTicks(3);
        }
    }

    private static void enterAlias(ClientGameTestContext context, String text) {
        context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
        context.getInput().typeChars(text);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
    }

    /**
     * The menu look (design-language.md 9.4 and 9.5) in a real game window: a SkyBlock Menu with
     * confirmed filler hidden and navigation in its real slot, an unconfirmed menu, a plain chest,
     * the inventory and the "Menu look" switch. Real mouse clicks must still move items
     * exactly as vanilla does, including on a hidden filler slot.
     */
    private void quickNav(ClientGameTestContext context, TestSingleplayerContext world,
                          SkyblockUltimateClient mod, boolean small) {
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        world.getServer().runCommand("gamemode survival @a");
        var clicks = new java.util.concurrent.atomic.AtomicInteger();
        var sent = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var original = context.computeOnClient(c -> {
            var sink = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "SKYBLOCK", null, "garden", "Garden"));
            return sink;
        });
        try {
            if (!small) {
                context.waitTicks(4);
                context.computeOnClient(c -> {
                    c.getConnection().sendCommand("sbu nav move pets 1");
                    return null;
                });
                context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
                context.waitTicks(5);
                check("nav command reorders inventory tabs", context.computeOnClient(c ->
                        mod.menuButtons.bounds("pets").orElseThrow().x() < mod.menuButtons.bounds("storage").orElseThrow().x()));
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                context.waitTicks(4);
                context.computeOnClient(c -> {
                    c.getConnection().sendCommand("sbu nav reset confirm");
                    return null;
                });
            }
            int rows = small ? 6 : 3;
            var chest = new SimpleContainer(9 * rows);
            chest.setItem(rows * 9 - 1, new ItemStack(Items.DIAMOND));
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                    new SimpleMenuProvider((id, inventory, player) -> new ChestMenu(
                            small ? net.minecraft.world.inventory.MenuType.GENERIC_9x6
                                    : net.minecraft.world.inventory.MenuType.GENERIC_9x3, id, inventory, chest, rows) {
                        @Override public void clicked(int slot, int button, net.minecraft.world.inventory.ContainerInput input,
                                                      net.minecraft.world.entity.player.Player who) {
                            clicks.incrementAndGet();
                            super.clicked(slot, button, input, who);
                        }
                    }, Component.literal("SkyBlock Menu"))));
            context.waitTicks(12);
            clearToasts(context);
            boolean present = context.computeOnClient(c -> mod.menuButtons.bounds("pets").isPresent());
            check("quick navigation drawn", present);
            if (!present) return;
            pointAtTab(context, mod, "pets");
            String size = small ? "sbu-quicknav-small-" : "sbu-quicknav-";
            context.takeScreenshot(size + "top");
            // A tall menu in the small window leaves no room above it: the tabs are a list beside it.
            check(small ? "quick navigation is a list beside a tall menu, on the screen"
                    : "quick navigation tabs stay inside the menu's width", context.computeOnClient(c -> {
                        Rect pets = mod.menuButtons.bounds("pets").orElseThrow();
                        float width = c.getWindow().getGuiScaledWidth();
                        return small ? pets.x() >= width / 2f + 88 && pets.right() <= width
                                : Math.abs(pets.centerX() - width / 2f) < 88;
                    }));
            // The side list (round 10; eight buttons since round 11), then back to the default.
            for (String layout : List.of("side")) {
                context.runOnClient(c -> mod.kernel().settings().set(
                        io.github.maltenn.skyblockultimate.features.everyday.QuickNav.LAYOUT, layout));
                context.waitTicks(4);
                check("quick navigation draws as " + layout, context.computeOnClient(c ->
                        mod.menuButtons.bounds("pets").isPresent()));
                context.takeScreenshot(size + layout);
            }
            context.runOnClient(c -> mod.kernel().settings().reset(
                    io.github.maltenn.skyblockultimate.features.everyday.QuickNav.LAYOUT));
            context.waitTicks(4);
            double[] item = slotCentre(context, rows * 9 - 1, false);
            context.getInput().setCursorPos(item[0], item[1]);
            context.waitTicks(3);
            context.takeScreenshot(small ? "sbu-quicknav-small-tooltip" : "sbu-quicknav-tooltip");
            pointAtTab(context, mod, "pets");
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            check("pets sends once " + sent, sent.equals(List.of("pets")));
            context.waitTicks(9);
            long burstFrom = System.nanoTime();
            for (int i = 0; i < 5; i++) context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            // The gap is real time: a machine that renders in software may spread five clicks over more than one.
            long gap = context.computeOnClient(c -> mod.kernel().settings().get(
                    io.github.maltenn.skyblockultimate.core.keys.KeyBook.MIN_GAP));
            long most = 2 + (System.nanoTime() - burstFrom) / 1_000_000 / Math.max(1, gap);
            check("burst is gated " + sent, sent.size() >= 2 && sent.size() <= Math.min(5, most)
                    && sent.stream().allMatch("pets"::equals));
            int before = sent.size();
            pointAtTab(context, mod, "home");
            context.waitTicks(8);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            check("warp arms", sent.size() == before);
            if (!small) {
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                context.waitTicks(2);
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(2);
                check("right click disarms the warp", sent.size() == before);
            }
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(4);
            check("warp confirms " + sent, sent.size() == before + 1 && "is".equals(sent.getLast()));
            check("no container clicks", clicks.get() == 0);
            open(context, world, new SimpleContainer(27), 3, "Pets");
            pointAtTab(context, mod, "pets");
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            check("current pets inert " + sent, sent.size() == before + 1);
        } finally {
            context.computeOnClient(c -> {
                mod.commandKeys().sender.sink = original;
                return null;
            });
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            if (creative) world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    private static void pointAtTab(ClientGameTestContext context, SkyblockUltimateClient mod, String id) {
        var point = context.computeOnClient(c -> {
            Rect r = mod.menuButtons.bounds(id).orElseThrow();
            double scale = c.getWindow().getGuiScale();
            return new double[]{r.centerX() * scale, r.centerY() * scale};
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(3);
    }

    private void menus(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        context.computeOnClient(client -> {
            settings.reset(Appearance.MENU_LOOK);
            settings.reset(Appearance.FILLER_PANES);
            settings.reset(Appearance.RARITY_TINT);
            return null;
        });
        world.getServer().runOnServer(server -> fillInventory(server.getPlayerList().getPlayers().getFirst()));
        context.waitTicks(5);
        report.add("menu look: " + context.computeOnClient(client -> ContainerStyle.status()));

        // A confirmed SkyBlock Menu: buttons draw on the panel, filler hidden, Close and Go Back as controls.
        SimpleContainer menu = skyblockMenu();
        java.util.Set<Integer> filler = new java.util.HashSet<>();
        for (int i = 0; i < 54; i++) {
            if (!BUTTONS.containsKey(i)) {
                filler.add(i);
            }
        }
        ContainerStyle.forceSkyblockMenu(Optional.of(new MenuLayout("skyblock_menu", MenuLayout.Kind.BUTTONS, filler)));
        long panels = ContainerStyle.panelsDrawn();
        open(context, world, menu, 6, "SkyBlock Menu");
        clearToasts(context);
        check("the chest menu is restyled", ContainerStyle.panelsDrawn() > panels);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(2);
        context.takeScreenshot("sbu-gametest-menu-skyblock");

        // Hover a button: the lit hover well behind it, its tooltip as always.
        double[] skills = slotCentre(context, 19, false);
        if (skills != null) {
            context.getInput().setCursorPos(skills[0], skills[1]);
            context.waitTicks(3);
            context.takeScreenshot("sbu-gametest-menu-skyblock-hover");
        }
        // Hover a hidden filler slot: nothing shows.
        double[] corner = slotCentre(context, 0, false);
        if (corner != null) {
            context.getInput().setCursorPos(corner[0], corner[1]);
            context.waitTicks(3);
            context.takeScreenshot("sbu-gametest-menu-skyblock-hover-filler");
        }

        // Real clicks move items exactly as vanilla: pick up "Your Skills", drop it in an empty inventory slot.
        clickSlot(context, 19, false);
        String carried = context.computeOnClient(client -> client.player.containerMenu.getCarried().getHoverName().getString());
        check("clicking a menu slot picks its item up (" + carried + ")", "Your Skills".equals(carried));
        clickSlot(context, 27, true);
        check("clicking an empty inventory slot puts it down", clientSlot(context, 27, true).startsWith("Your Skills")
                && clientSlot(context, 19, false).isEmpty());
        boolean serverMoved = world.getServer().computeOnServer(server -> menu.getItem(19).isEmpty()
                && server.getPlayerList().getPlayers().getFirst().getInventory().getItem(27).getHoverName().getString()
                        .equals("Your Skills"));
        check("the server saw the item move", serverMoved);
        context.takeScreenshot("sbu-gametest-menu-skyblock-moved");
        // A hidden filler slot still takes its click: the pane comes up, and goes back down.
        clickSlot(context, 0, false);
        boolean paneCarried = context.computeOnClient(client ->
                client.player.containerMenu.getCarried().is(Items.STAINED_GLASS_PANE.black()));
        check("a click on a hidden filler slot still goes to the game", paneCarried);
        clickSlot(context, 0, false);
        check("and the pane goes back", context.computeOnClient(client -> client.player.containerMenu.getCarried().isEmpty())
                && clientSlot(context, 0, false).startsWith(" "));

        // Filler panes shown by the setting.
        context.computeOnClient(client -> {
            settings.set(Appearance.FILLER_PANES, true);
            return null;
        });
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(3);
        context.takeScreenshot("sbu-gametest-menu-skyblock-filler-shown");
        context.computeOnClient(client -> {
            settings.reset(Appearance.FILLER_PANES);
            return null;
        });

        // "Menu look" off: the vanilla texture comes back and nothing of ours draws.
        context.computeOnClient(client -> {
            settings.set(Appearance.MENU_LOOK, false);
            return null;
        });
        context.waitTicks(3);
        long off = ContainerStyle.panelsDrawn();
        context.waitTicks(5);
        check("Menu look off draws the vanilla menu", ContainerStyle.panelsDrawn() == off);
        context.takeScreenshot("sbu-gametest-menu-look-off");
        context.computeOnClient(client -> {
            settings.reset(Appearance.MENU_LOOK);
            return null;
        });
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(5);

        // A SkyBlock menu the data repository does not list: drawn as sent, every slot in a well.
        ContainerStyle.forceSkyblockMenu(Optional.empty());
        open(context, world, skyblockMenu(), 6, "Pets (2/5)");
        clearToasts(context);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(2);
        context.takeScreenshot("sbu-gametest-menu-unconfirmed");
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(5);

        // A plain chest off SkyBlock (section 9.4).
        ContainerStyle.clearForcedMenu();
        SimpleContainer chest = new SimpleContainer(27);
        chest.setItem(0, new ItemStack(Items.OAK_LOG, 32));
        chest.setItem(4, skyblockItem(Items.GOLDEN_SWORD, "MIDAS_SWORD", "Midas' Sword", "LEGENDARY SWORD"));
        chest.setItem(10, new ItemStack(Items.COAL, 12));
        chest.setItem(13, new ItemStack(Items.TORCH, 64));
        chest.setItem(22, skyblockItem(Items.PRISMARINE_SHARD, "ENCHANTED_PRISMARINE", "Enchanted Prismarine", "RARE"));
        open(context, world, chest, 3, "Chest");
        clearToasts(context);
        context.getInput().setCursorPos(0, 0);
        context.waitTicks(2);
        context.takeScreenshot("sbu-gametest-chest");
        clickSlot(context, 13, false);
        clickSlot(context, 30, true);
        check("a plain chest moves items with real clicks", clientSlot(context, 30, true).startsWith("Torch")
                && clientSlot(context, 13, false).isEmpty());
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(5);

        // The player inventory.
        context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(10);
        double[] hover = slotCentre(context, 0, true);
        if (hover != null) {
            context.getInput().setCursorPos(hover[0], hover[1]);
            context.waitTicks(3);
        }
        context.takeScreenshot("sbu-gametest-inventory");
        check("the inventory is restyled", context.computeOnClient(client -> ContainerStyle.panelsDrawn()) > panels);
        context.setScreen(() -> null);
        context.waitTicks(5);
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory().clearContent());
    }

    /**
     * Our look on the game's own UI (design-language.md 9.6 to 9.10), each through the real game
     * path: a SkyBlock-like item tooltip hovered with the real mouse in the inventory, chat lines,
     * the scoreboard, two boss bars and the action bar, and Hypixel's four-column tab list (fake
     * entries, as Hypixel sends them) while the real key is held.
     */
    private void gameUi(ClientGameTestContext context, TestSingleplayerContext world) {
        // Earlier clicks on the settings screen may have changed the theme or switched a feature off.
        context.computeOnClient(client -> {
            var settings = mod().kernel().settings();
            for (var setting : List.of(Appearance.THEME, Appearance.ACCENT, Appearance.FONT, VanillaStyle.TOOLTIPS,
                    VanillaStyle.CHAT, VanillaStyle.TAB_LIST, VanillaStyle.SCOREBOARD, VanillaStyle.BOSS_BAR,
                    VanillaStyle.ORIGINAL_COLORS)) {
                settings.reset(setting);
            }
            settings.reset(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("appearance.style.enabled", true));
            settings.reset(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("appearance.game_ui.enabled", true));
            return null;
        });
        context.waitTicks(3);
        check("game UI style is on", context.computeOnClient(client -> VanillaStyle.on(VanillaStyle.Area.TOOLTIPS)));
        String item = swordCommand();
        for (String command : List.of(
                "clear @a",
                item,
                "bossbar set sbu:test color purple",
                "bossbar set sbu:test style notched_10",
                "bossbar set sbu:test value 70",
                "bossbar add sbu:test2 \"§c§lThe Watcher\"",
                "bossbar set sbu:test2 color red",
                "bossbar set sbu:test2 value 40",
                "bossbar set sbu:test2 players @a",
                "tellraw @a \"§9Party §8> §b[MVP§c+§b] BlueWisp§f: ready?\"",
                "tellraw @a \"§9Party §8> §a[VIP] Mallow§f: yep!\"",
                "tellraw @a \"§eSunfinch joined the party.\"",
                "tellraw @a \"§8+5 Combat XP §7(§a12.4%§7)\"")) {
            world.getServer().runCommand(command);
        }
        world.getServer().runCommand("title @a actionbar \"§c1450/1450❤     §a612❈ Defense     §b1290/1290✎ Mana\"");
        context.waitTicks(10);
        long chatBefore = VanillaStyle.frames(VanillaStyle.Area.CHAT);
        long sidebarBefore = VanillaStyle.frames(VanillaStyle.Area.SCOREBOARD);
        long bossBefore = VanillaStyle.frames(VanillaStyle.Area.BOSS_BAR);
        context.waitTicks(5);
        check("chat draws one backing", VanillaStyle.frames(VanillaStyle.Area.CHAT) > chatBefore);
        report.add("chat backing: " + io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking.last());
        check("scoreboard draws as a card", VanillaStyle.frames(VanillaStyle.Area.SCOREBOARD) > sidebarBefore);
        check("boss bars draw in our palette", VanillaStyle.frames(VanillaStyle.Area.BOSS_BAR) > bossBefore);
        context.takeScreenshot("sbu-gametest-ui-hud");
        world.getServer().runCommand("effect clear @a"); // the effects' swirl particles off the scoreboard shots
        sidebarLooks(context);
        scoreboardStyles(context, world);
        scoreboardScenes(context, world);

        // The tooltip: open the inventory and put the real pointer on the sword's slot.
        context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(
                net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(5);
        double[] slot = context.computeOnClient(client -> {
            if (!(client.gui.screen() instanceof net.minecraft.client.gui.screens.Screen screen)) {
                return null;
            }
            var w = findSword(screen.children());
            if (w == null) {
                return null;
            }
            double scale = client.getWindow().getGuiScale();
            return new double[] {(w.getX() + 9) * scale, (w.getY() + 9) * scale};
        });
        check("the sword is in a slot", slot != null);
        if (slot != null) {
            long tooltipsBefore = VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS);
            context.getInput().setCursorPos(slot[0], slot[1]);
            context.waitTicks(5);
            check("hovering the slot draws our tooltip", VanillaStyle.frames(VanillaStyle.Area.TOOLTIPS) > tooltipsBefore);
            context.takeScreenshot("sbu-gametest-ui-tooltip");
            context.getInput().holdShift();
            context.waitTicks(3);
            context.takeScreenshot("sbu-gametest-ui-tooltip-shift");
            context.getInput().releaseShift();
        }
        context.setScreen(() -> null);
        context.waitTicks(3);

        // The tab list: Hypixel's 80 entries in four columns, while the real key is held.
        List<net.minecraft.client.multiplayer.PlayerInfo> fakes = context.computeOnClient(SbuClientGameTest::addTabEntries);
        long tabBefore = VanillaStyle.frames(VanillaStyle.Area.TAB_LIST);
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(5);
        check("the tab list draws as our sheet", VanillaStyle.frames(VanillaStyle.Area.TAB_LIST) > tabBefore);
        context.takeScreenshot("sbu-gametest-ui-tablist");
        // The player's own list (/sbu tablist): one section hidden, two traded, names alone, narrow. Then back, and
        // the list is what it was.
        String tabDefault = context.computeOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle.report());
        check("the tab list has its sections and whole player lines: " + tabDefault,
                tabDefault.contains("Skills, Stats,") && tabDefault.contains("| head Oakstep 214 |"));
        String tabAnswers = context.computeOnClient(client -> {
            var commands = mod().services().modCommands();
            var settings = mod().kernel().settings();
            var hide = commands.run("tablist hide skills");
            var list = new io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabSectionList(settings,
                    mod().kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class));
            list.move("stats", 1);
            settings.set(VanillaStyle.TAB_NAMES, "name");
            settings.set(VanillaStyle.TAB_LEVELS, false);
            settings.set(VanillaStyle.TAB_NARROW, true);
            return hide.done() + " " + hide.text();
        });
        context.waitTicks(5);
        String tabChosen = context.computeOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle.report());
        check("a section can be hidden by command: " + tabAnswers, tabAnswers.equals("true Skills is hidden"));
        check("the hidden section is gone and the moved one stands lower: " + tabChosen,
                !tabChosen.contains("Skills") && tabChosen.contains("Stats,") && tabChosen.contains("Players |")
                        && tabChosen.indexOf("Stats,") > tabDefault.indexOf("Stats,") - "Skills, ".length());
        check("a player's line is the head and the name: " + tabChosen, tabChosen.contains("| head Oakstep | width"));
        check("the narrow list is narrower: " + tabChosen + " after " + tabDefault, tabWidth(tabChosen) < tabWidth(tabDefault));
        context.takeScreenshot("sbu-gametest-ui-tablist-compact");
        context.getInput().releaseKey(options -> options.keyPlayerList);
        context.runOnClient(client -> mod().services().modCommands().run("tablist edit"));
        context.waitTicks(5);
        check("the section list opens for the mouse", context.computeOnClient(client ->
                client.gui.screen() instanceof io.github.maltenn.skyblockultimate.platform.ui.ListScreen));
        context.takeScreenshot("sbu-gametest-ui-tablist-editor");
        context.computeOnClient(client -> {
            client.gui.setScreen(null);
            var settings = mod().kernel().settings();
            mod().services().modCommands().run("tablist reset");
            for (var setting : List.of(VanillaStyle.TAB_NAMES, VanillaStyle.TAB_LEVELS, VanillaStyle.TAB_NARROW)) {
                settings.reset(setting);
            }
            return null;
        });
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(5);
        String tabAgain = context.computeOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle.report());
        check("with no choice the tab list is what it was: " + tabAgain, tabAgain.equals(tabDefault));
        for (String design : List.of("strip", "numbers", "halves")) {
            context.runOnClient(client -> mod().kernel().settings().set(VanillaStyle.TAB_DESIGN, design));
            context.waitTicks(10);
            String drawn = context.computeOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle.drawnDesign());
            check("the tab list draws as " + design + ": " + drawn, drawn.equals(design));
            context.takeScreenshot("sbu-gametest-ui-tablist-" + design);
        }
        context.computeOnClient(client -> {
            removeTabEntries(client, fakes);
            return null;
        });
        // Hypixel counts a player about a second before it sends the name: the strip names everybody it has and counts the rest.
        for (int unseen : List.of(0, 5)) {
            context.runOnClient(client -> mod().kernel().settings().set(VanillaStyle.TAB_DESIGN, "strip"));
            var lobby = context.computeOnClient(client -> addTabEntries(client, miningTab(23, unseen)));
            context.waitTicks(10);
            String names = context.computeOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle.drawnDesign()
                    + ", " + io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle.names());
            check("the strip shows everybody it counts, or how many more: " + names, names.equals("strip, " + (23 - unseen) + " of 23"));
            context.runOnClient(client -> removeTabEntries(client, lobby));
        }
        context.runOnClient(client -> mod().kernel().settings().reset(VanillaStyle.TAB_DESIGN));
        context.getInput().releaseKey(options -> options.keyPlayerList);
        context.waitTicks(3);
        for (VanillaStyle.Area area : VanillaStyle.Area.values()) {
            check("game UI " + area + " never failed", !VanillaStyle.broken(area));
        }
        world.getServer().runCommand("bossbar remove sbu:test2");
    }

    /**
     * The three looks (docs/themes.md, issue #191) and the first-launch tour. The tour opens by
     * itself in a world once; its look tabs are clicked with the real mouse and flip the world
     * behind it. Then, for each look, the same scene: the HUD with chat, scoreboard and boss bar,
     * the item tooltip in the inventory, a SkyBlock chest menu and the open chat, each checked
     * against what the look restyles and the set of running features, which a look never changes.
     */
    private void looks(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        // Survival: the inventory screen (not the creative one), and the hearts and hunger Lite keeps.
        world.getServer().runCommand("gamemode survival @a");
        context.computeOnClient(client -> {
            for (var setting : List.of(Appearance.THEME, Appearance.ACCENT, Appearance.FONT, Appearance.CARD_OPACITY,
                    Appearance.TEXT_ONLY, Appearance.MENU_LOOK, Appearance.FILLER_PANES, VanillaStyle.TOOLTIPS,
                    VanillaStyle.CHAT, VanillaStyle.TAB_LIST, VanillaStyle.SCOREBOARD, VanillaStyle.BOSS_BAR,
                    VanillaStyle.ORIGINAL_COLORS, ChatStyle.TABS)) {
                settings.reset(setting);
            }
            settings.reset(Appearance.LOOK);
            client.gui.setScreen(null);
            return null;
        });
        context.waitTicks(3);
        String features = context.computeOnClient(client -> activeFeatures(mod));

        // The tour opens by itself, once, when the player stands in a world.
        context.computeOnClient(client -> {
            settings.set(Looks.WELCOME_SEEN, false);
            return null;
        });
        context.waitTicks(5);
        check("the tour opens by itself on the first world", context.computeOnClient(client ->
                client.gui.screen() instanceof WelcomeScreen));
        check("and only once", context.computeOnClient(client -> settings.get(Looks.WELCOME_SEEN)));
        world.getServer().runCommand("title @a actionbar \"§c1450/1450❤     §b1290/1290✎ Mana\"");
        context.waitTicks(8);
        context.takeScreenshot("sbu-looks-tour-welcome");
        // SetupGameTest goes through the tour itself, with the real mouse and keys.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        check("Escape closes the tour", context.computeOnClient(client -> client.gui.screen() == null));

        for (String look : Looks.LEVELS) {
            context.computeOnClient(client -> {
                Looks.choose(settings, look);
                ChatStyle.reset();
                client.gui.hud.getChat().clearMessages(false);
                return null;
            });
            context.waitTicks(5);
            check(look + ": the stored look reads back", context.computeOnClient(client ->
                    look.equals(Looks.current(settings))));
            check(look + ": the running features are unchanged", features.equals(context.computeOnClient(client ->
                    activeFeatures(mod))));
            boolean classic = "classic".equals(look);
            // Item cards, chat and the scoreboard are ours in every look, drawn in its own style (round 12).
            for (VanillaStyle.Area area : List.of(VanillaStyle.Area.TOOLTIPS, VanillaStyle.Area.CHAT,
                    VanillaStyle.Area.SCOREBOARD)) {
                check(look + ": " + area + " is ours", context.computeOnClient(client -> VanillaStyle.on(area)));
            }
            check(look + ": the tab list is " + (classic ? "vanilla" : "ours"),
                    context.computeOnClient(client -> VanillaStyle.on(VanillaStyle.Area.TAB_LIST)) != classic);
            check(look + ": boss bar " + ("overhaul".equals(look) ? "ours" : "vanilla"),
                    context.computeOnClient(client -> VanillaStyle.on(VanillaStyle.Area.BOSS_BAR)) == "overhaul".equals(look));

            // The HUD: chat lines, the action bar, scoreboard and boss bar, in this look.
            for (String command : List.of(
                    "bossbar add sbu:looks \"§c§lThe Watcher\"", "bossbar set sbu:looks color red",
                    "bossbar set sbu:looks value 60", "bossbar set sbu:looks players @a",
                    "tellraw @a \"§8[§3264§8] §b[MVP§c+§b] Lumen§f: anyone up for dungeons?\"",
                    "tellraw @a \"§2Guild > §b[MVP§d+§b] Corvid §e[Em]§f: guild meeting at 8\"",
                    "tellraw @a \"§6§lRARE DROP! §9Summoning Eye §b(+246% ✯ Magic Find)\"",
                    "tellraw @a \"§aYou sold §fEnchanted Bread §afor §65 coins§a!\"")) {
                world.getServer().runCommand(command);
            }
            world.getServer().runCommand("title @a actionbar \"§c1450/1450❤     §a612❈ Defense     §b1290/1290✎ Mana\"");
            context.waitTicks(10);
            context.takeScreenshot("sbu-looks-" + look + "-hud");

            // The tooltip over the sword in the inventory.
            world.getServer().runCommand("clear @a");
            world.getServer().runCommand(swordCommand());
            context.waitTicks(3);
            long containerPanels = ContainerStyle.panelsDrawn();
            context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
            context.waitTicks(5);
            double[] sword = slotCentre(context, 0, true);
            if (sword != null) {
                context.getInput().setCursorPos(sword[0], sword[1]);
                context.waitTicks(5);
            }
            check(look + ": the inventory is " + (classic ? "vanilla" : "ours"),
                    ContainerStyle.panelsDrawn() > containerPanels != classic);
            context.takeScreenshot("sbu-looks-" + look + "-tooltip");
            context.setScreen(() -> null);
            context.waitTicks(3);

            // A SkyBlock chest menu: ours (Overhaul lit, Lite flat) or the pack's (Classic).
            java.util.Set<Integer> filler = new java.util.HashSet<>();
            for (int i = 0; i < 54; i++) {
                if (!BUTTONS.containsKey(i)) {
                    filler.add(i);
                }
            }
            ContainerStyle.forceSkyblockMenu(Optional.of(new MenuLayout("skyblock_menu", MenuLayout.Kind.BUTTONS, filler)));
            long panels = ContainerStyle.panelsDrawn();
            open(context, world, skyblockMenu(), 6, "SkyBlock Menu");
            clearToasts(context);
            double[] skills = slotCentre(context, 19, false);
            if (skills != null) {
                context.getInput().setCursorPos(skills[0], skills[1]);
            }
            context.waitTicks(4);
            check(look + ": the chest menu is " + (classic ? "vanilla" : "ours"),
                    (ContainerStyle.panelsDrawn() > panels) != classic);
            context.takeScreenshot("sbu-looks-" + look + "-chest");
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            ContainerStyle.clearForcedMenu();
            context.waitTicks(5);

            // The open chat.
            context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
            context.waitTicks(5);
            context.takeScreenshot("sbu-looks-" + look + "-chat");
            context.setScreen(() -> null);
            world.getServer().runCommand("bossbar remove sbu:looks");
            context.waitTicks(3);

            // The tour's look step in this look.
            context.setScreen(() -> {
                WelcomeScreen tour = new WelcomeScreen(mod.hud(), null);
                tour.go(1);
                return tour;
            });
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(10);
            context.takeScreenshot("sbu-looks-" + look + "-tour");
            context.setScreen(() -> null);
            context.waitTicks(3);

            // The pause menu: ours in Overhaul and Lite, the game's in Classic (round 9).
            context.runOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.LevelPlate.preview(new long[] {246, 64}));
            context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
            context.waitTicks(10);
            check(look + ": the pause menu is " + ("classic".equals(look) ? "the game's" : "ours"), context.computeOnClient(client ->
                    VanillaMenus.restyledLayout(client.gui.screen())) != "classic".equals(look));
            context.takeScreenshot("sbu-looks-" + look + "-pause");
            context.setScreen(() -> null);
            context.runOnClient(client -> io.github.maltenn.skyblockultimate.platform.ui.LevelPlate.preview(null));
            context.waitTicks(3);

            // Round 6: the settings sheet (a slider and switches) and the HUD editor, a card
            // hovered and then selected with a selection-bar icon hovered, in this look.
            context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                    mod.hud().kernel(), mod.hud(), "card"));
            context.waitTicks(10);
            context.takeScreenshot("sbu-looks-" + look + "-settings");
            // Round 7: the three levels of the settings list. Level 1, every area closed.
            context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                    mod.hud().kernel(), mod.hud(), "Garden"));
            context.waitTicks(5);
            context.computeOnClient(client -> {
                // Level 1 from the top: Garden shut again and the list back at its start.
                screen(client).page().toggleArea("garden");
                screen(client).page().list().scrollTo(0);
                return null;
            });
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(10);
            check(look + ": settings level 1 lists the areas closed", context.computeOnClient(client ->
                    screen(client).page().area() == null));
            context.takeScreenshot("sbu-r7-" + look + "-settings-1-areas");
            // Level 2: Garden open, its features with their descriptions and switches; one hovered.
            Rect gardenRow = context.computeOnClient(client -> screen(client).page().areaRow("garden").bounds());
            clickGui(context, gardenRow.x() + 30, gardenRow.centerY());
            context.waitTicks(10);
            check(look + ": settings level 2 opens Garden", context.computeOnClient(client ->
                    "garden".equals(screen(client).page().area())));
            context.takeScreenshot("sbu-r7-" + look + "-settings-2-features");
            // Level 3: one feature's settings under it, with its card in the preview window.
            context.setScreen(() -> new io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen(
                    mod.hud().kernel(), mod.hud(), "everyday.event_timers"));
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(12);
            check(look + ": settings level 3 opens a feature", context.computeOnClient(client ->
                    "everyday.event_timers".equals(screen(client).page().openFeature())));
            context.takeScreenshot("sbu-r7-" + look + "-settings-3-options");
            context.setScreen(() -> new HudEditorScreen(mod.hud()));
            context.waitTicks(10);
            double[] card = editorPoint(context, Id.of("everyday.event_timers"), 0.5f, 0.5f);
            check(look + ": the editor shows the clock card", card != null);
            if (card != null) {
                // Two moves: the game ignores the first pointer move after a screen opens.
                context.getInput().setCursorPos(card[0] - 4, card[1]);
                context.waitTicks(2);
                context.getInput().setCursorPos(card[0], card[1]);
                context.waitTicks(4);
                check(look + ": hovering a card marks it", context.computeOnClient(client ->
                        editorScreen(client) != null && editorScreen(client).editor().hovered() != null));
                context.takeScreenshot("sbu-looks-" + look + "-editor-hover");
                context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(3);
                double[] lock = chromeButton(context,
                        io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action.LOCK);
                if (lock != null) {
                    context.getInput().setCursorPos(lock[0], lock[1]);
                }
                context.waitTicks(4);
                context.takeScreenshot("sbu-looks-" + look + "-editor-selected");
            }
            context.setScreen(() -> null);
            context.waitTicks(3);
        }
        context.computeOnClient(client -> {
            Looks.choose(settings, "overhaul");
            return null;
        });
        context.waitTicks(3);
        check("back on Overhaul every look setting is at its default", context.computeOnClient(client ->
                "modern".equals(settings.get(Appearance.THEME)) && settings.get(VanillaStyle.TOOLTIPS)
                        && settings.get(Appearance.VANILLA_MENUS) && settings.get(ChatStyle.SMOOTH)));
        new SetupGameTest(context, mod, this::check).run(false);
    }

    /** The ids of the features running now, sorted, as one line. */
    private static String activeFeatures(SkyblockUltimateClient mod) {
        List<String> on = new ArrayList<>();
        for (var module : mod.kernel().modules()) {
            for (FeatureDescriptor feature : module.features()) {
                if (mod.kernel().features().state(feature.id())
                        == io.github.maltenn.skyblockultimate.core.FeatureState.ACTIVE) {
                    on.add(feature.id().value());
                }
            }
        }
        java.util.Collections.sort(on);
        return String.join(",", on);
    }

    /** The give command for a SkyBlock-like sword with lore, a rarity line and our tray lines. */
    private static String swordCommand() {
        return "give @a minecraft:diamond_sword[custom_name={text:\"Aspect of the Dragons\",color:\"gold\",italic:false},"
                + "tooltip_display={hidden_components:[\"attribute_modifiers\"]},"
                + "lore=[" + String.join(",",
                        lore("§7Damage: §c+225"), lore("§7Strength: §c+100"), lore(""),
                        lore("§6Ability: Dragon Rage §e§lRIGHT CLICK"), lore("§7All Monsters in front of you"),
                        lore("§7take §a12,000 §7damage. Hit"), lore("§7monsters take large knockback."),
                        lore("§8Mana Cost: §3100"), lore(""), lore("§8This item can be reforged!"),
                        lore("§6§lLEGENDARY SWORD"),
                        tray("Lowest BIN: 1,249,000"), tray("NPC sell: 100,000"), tray("Sack: 12"),
                        tray("Craft cost: 1,180,000"))
                + "]] 1";
    }

    private void chatHistory(ClientGameTestContext context, TestSingleplayerContext world) {
        // Drain the preceding chat test's creative-mode acknowledgement before probing repeat state.
        context.waitFor(client -> client.player != null && client.player.isCreative(), 100);
        context.waitTicks(5);
        var limit = Setting.wholeNumber("chat.history.limit", 900, 100, 900);
        var enabled = Setting.toggle("chat.history.enabled", true);
        var savePrivate = Setting.toggle("chat.history.save_private", false);
        var save = Setting.toggle("chat.history.save", true);
        long[] arrival = new long[1];
        var styled = Component.literal("History link").withStyle(style -> style
                .withColor(net.minecraft.ChatFormatting.BLUE).withBold(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/sbu status"))
                .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(
                        Component.literal("Details").withStyle(net.minecraft.ChatFormatting.GOLD))))
                .append(Component.translatable("gui.done"));
        var path = context.computeOnClient(client -> {
            var settings = mod().kernel().settings();
            var chat = client.gui.hud.getChat();
            var view = (ChatStyle.View) chat;
            for (var key : List.of(enabled, limit, savePrivate, save, Setting.toggle("chat.history.divider", true),
                    Setting.wholeNumber("chat.history.saved", 300, 0, 5000),
                    Setting.wholeNumber("chat.history.keep_days", 7, 0, 30))) settings.reset(key);
            ChatStyle.reset();
            chat.clearMessages(false);
            settings.set(limit, 300L);
            var id = Id.of("chat.history_limit");
            for (int i = 0; i < 250; i++) chat.addClientSystemMessage(Component.literal("History " + i));
            check("history retains 250 messages and scrolls past 100 lines",
                    view.sbu$messages().size() == 250 && view.sbu$lines().size() > 100);
            check("history reports limit 300", mod().session().values().get(id).orElseThrow().equals(300L));
            settings.set(enabled, false);
            mod().kernel().features().refresh();
            for (int i = 0; i < 150; i++) chat.addClientSystemMessage(Component.literal("Vanilla " + i));
            check("history off restores both vanilla caps and value", view.sbu$messages().size() == 100
                    && view.sbu$lines().size() == 100 && mod().session().values().get(id).orElseThrow().equals(100L));
            settings.reset(enabled);
            mod().kernel().features().refresh();
            chat.clearMessages(false);
            chat.addClientSystemMessage(Component.literal("Lumen joined the lobby!"));
            chat.addClientSystemMessage(Component.literal("[12] Name: hello"));
            chat.addClientSystemMessage(styled);
            arrival[0] = ChatHistory.stamp(view.sbu$messages().getFirst());
            chat.addClientSystemMessage(Component.literal("From [MVP+] Tester: secret"));
            chat.clearMessages(false);
            chat.addClientSystemMessage(Component.literal("Live chat"));
            return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skyblockultimate/chat-history")
                    .resolve(io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryScope.of(
                            client.getUser().getProfileId(), "", true, false).fileName());
        });
        for (int join = 0; join < 2; join++) {
            var pending = context.computeOnClient(client -> ChatHistory.restoreNowForTest());
            context.waitFor(client -> pending.isDone(), 200);
            pending.join();
        }
        check("history excludes private text on disk", !historyText(path).contains("secret"));
        // An island change: the game empties the chat, puts the same lines back and joins again.
        var warp = context.computeOnClient(client -> {
            var chat = client.gui.hud.getChat();
            var lines = chat.storeState();
            chat.clearMessages(true);
            chat.restoreState(lines);
            return ChatHistory.restoreNowForTest();
        });
        context.waitFor(client -> warp.isDone(), 200);
        warp.join();
        context.runOnClient(client -> {
            var chat = client.gui.hud.getChat();
            var view = (ChatStyle.View) chat;
            var messages = view.sbu$messages();
            check("history restores once below live chat with one divider", messages.size() == 5
                    && messages.get(1).content().getString().startsWith("Earlier chat · "));
            check("history preserves the arrival time and leaves the divider unstamped",
                    arrival[0] > 0 && messages.stream().anyMatch(m -> styled.equals(m.content())
                            && ChatHistory.stamp(m) == arrival[0]) && ChatHistory.stamp(messages.get(1)) < 0);
            check("history preserves styles, click, hover and translation",
                    messages.stream().anyMatch(m -> styled.equals(m.content())));
            chat.addClientSystemMessage(Component.literal("Live chat"));
            check("history bypasses arrival and preserves live merge state",
                    messages.getFirst().content().getString().contains("×2"));
            check("history folds lobby lines and shows public chat", view.sbu$lines().stream()
                    .noneMatch(l -> ChatStyle.plain(l.content()).contains("joined the lobby"))
                    && view.sbu$lines().stream().anyMatch(l -> ChatStyle.plain(l.content()).contains("hello")));
            ChatStyle.select(ChatStyle.Tab.GUILD);
            check("history respects Guild tab", view.sbu$lines().stream()
                    .noneMatch(l -> ChatStyle.plain(l.content()).contains("hello")));
            ChatStyle.select(ChatStyle.Tab.ALL);
            for (int i = 0; i < 20; i++) chat.addClientSystemMessage(Component.literal("Current session " + i));
        });
        context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
        context.runOnClient(client -> client.gui.hud.getChat().scrollChat(100));
        context.waitTicks(5);
        context.takeScreenshot("sbu-chat-history");
        context.setScreen(() -> null);
        var privateRestore = context.computeOnClient(client -> {
            var chat = client.gui.hud.getChat();
            mod().kernel().settings().set(savePrivate, true);
            chat.addClientSystemMessage(Component.literal("From [MVP+] Tester: secret"));
            chat.clearMessages(false);
            return ChatHistory.restoreNowForTest();
        });
        context.waitFor(client -> privateRestore.isDone(), 200);
        privateRestore.join();
        check("history saves private text only with opt-in", historyText(path).contains("secret"));
        context.runOnClient(client -> {
            var settings = mod().kernel().settings();
            settings.reset(savePrivate);
            settings.set(save, false);
            settings.reset(limit);
            var chat = client.gui.hud.getChat();
            chat.clearMessages(false);
            var view = (ChatStyle.View) chat;
            var messages = view.sbu$messages();
            for (int i = 0; i < 5000; i++) {
                messages.add(new net.minecraft.client.multiplayer.chat.GuiMessage(0,
                        Component.literal("History " + i + " abcdefghijklmnop".repeat(4)), null,
                        net.minecraft.client.multiplayer.chat.GuiMessageSource.SYSTEM_CLIENT, null));
            }
            for (int size = 5000; size >= 100; size -= 100) {
                messages.subList(size, messages.size()).clear();
                long start = System.nanoTime();
                view.sbu$refresh();
                double ms = (System.nanoTime() - start) / 1e6;
                check("history refresh " + size + " messages in " + ms + " ms", !view.sbu$lines().isEmpty());
                if (ms < 8) break;
            }
            chat.clearMessages(false);
            settings.reset(save);
        });
    }

    private static String historyText(java.nio.file.Path path) {
        try {
            return java.nio.file.Files.readString(path);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    /**
     * The calm chat (issue #174): Hypixel-shaped lines of each kind arrive through the real chat
     * path; folds, the merge chip, Oxanium lines and separators are checked on the laid-out lines;
     * the open chat's tabs are clicked with the real mouse; the action bar draws on its backing.
     */
    private void replacements(ClientGameTestContext context) {
        context.computeOnClient(client -> {
            var services = mod().services();
            var saved = services.textRewrites().rules();
            var chat = client.gui.hud.getChat();
            var view = (ChatStyle.View) chat;
            chat.clearMessages(false);
            try {
                check("local replacement command", services.modCommands().run("replace add SbuSample => &aLocal").done());
                var source = Component.literal("SbuSample");
                chat.addServerSystemMessage(source);
                check("replacement visible in chat with original for copy",
                        displayLines(view).contains("Local") && view.sbu$lines().getFirst().parent().content() == source
                                && view.sbu$messages().getFirst().content() == source);
                var item = skyblockItem(Items.DIAMOND_SWORD, "ASPECT_OF_THE_DRAGONS", "SbuSample", "SbuSample lore");
                check("replacement on item tooltip", Screen.getTooltipFromItem(client, item).stream()
                        .anyMatch(row -> row.getString().contains("Local lore")));
                var stand = new net.minecraft.world.entity.decoration.ArmorStand(client.level,
                        client.player.getX(), client.player.getY(), client.player.getZ() + 1);
                stand.setId(-1115); // the renderer refuses an entity without one
                stand.setCustomName(source);
                stand.setCustomNameVisible(true);
                var state = client.getEntityRenderDispatcher().getRenderer(stand).createRenderState(stand, 1f);
                check("replacement on name tag", state.nameTag != null && state.nameTag.getString().equals("Local")
                        && stand.getCustomName().getString().equals("SbuSample"));
                // What Entity Culling hands over for a mob behind a wall.
                state.nameTag = stand.getDisplayName();
                io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook.extracting();
                io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook.culled(stand, state);
                check("replacement on the name of a mob behind a wall", state.nameTag.getString().equals("Local"));
            } finally {
                services.textRewrites().save(saved);
                chat.clearMessages(false);
            }
            return null;
        });
    }

    private void streamer(ClientGameTestContext context) {
        context.computeOnClient(client -> {
            var chat = client.gui.hud.getChat();
            var view = (ChatStyle.View) chat;
            var settings = mod().kernel().settings();
            var enabled = Setting.toggle("everyday.streamer_mode.enabled", false);
            boolean previous = settings.get(enabled);
            String original = "Party > Alice: mini70CE 12 70 -30";
            var logger = (org.apache.logging.log4j.core.Logger) org.apache.logging.log4j.LogManager.getLogger(
                    net.minecraft.client.gui.components.ChatComponent.class);
            var log = new org.apache.logging.log4j.core.appender.AbstractAppender("StreamerTest", null,
                    null, false, org.apache.logging.log4j.core.config.Property.EMPTY_ARRAY) {
                boolean originalLogged;

                @Override public void append(org.apache.logging.log4j.core.LogEvent event) {
                    if (event.getMessage().getFormattedMessage().endsWith("[CHAT] " + original)) originalLogged = true;
                }
            };
            chat.clearMessages(false);
            ChatStyle.reset();
            try {
                settings.set(enabled, true);
                mod().kernel().features().refresh();
                var message = Component.literal("Party > ").append(Component.literal("Alice").withColor(123))
                        .append(": mini70CE 12 70 -30");
                log.start();
                logger.addAppender(log);
                try {
                    chat.addServerSystemMessage(message);
                } finally {
                    logger.removeAppender(log);
                    log.stop();
                }
                check("streamer leaves original in chat log", log.originalLogged);
                var stored = view.sbu$messages().getFirst();
                check("streamer preserves history", stored.content() == message
                        && original.equals(stored.content().getString()));
                String drawn = displayLines(view);
                check("streamer masks styled chat", drawn.contains("mini") && !drawn.contains("70CE")
                        && drawn.contains("•• •• -••"));
                settings.set(enabled, false);
                mod().kernel().features().refresh();
                check("streamer restores scrollback", original.equals(displayLines(view)));
                settings.set(enabled, true);
                mod().kernel().features().refresh();
                check("streamer masks existing scrollback", !displayLines(view).contains("70CE"));
            } finally {
                settings.set(enabled, previous);
                mod().kernel().features().refresh();
                chat.clearMessages(false);
            }
            return null;
        });
    }

    private static String displayLines(ChatStyle.View view) {
        var text = new StringBuilder();
        for (var line : view.sbu$lines().reversed()) text.append(ChatStyle.plain(line.content()));
        return text.toString();
    }

    private void chat(ClientGameTestContext context, TestSingleplayerContext world) {
        String rule = "§9§m-----------------------------------------------------";
        world.getServer().runCommand("title @a actionbar \"\""); // the earlier step's action bar off the shots
        context.computeOnClient(client -> {
            var settings = mod().kernel().settings();
            for (var setting : List.of(ChatStyle.SMOOTH, ChatStyle.ROOMY, ChatStyle.TABS, ChatStyle.TAB_SENDS,
                    ChatStyle.MERGE, ChatStyle.ACTION_BAR, ChatStyle.STAT_BARS)) {
                settings.reset(setting);
            }
            for (ChatFold fold : ChatFold.values()) {
                settings.reset(ChatStyle.foldSetting(fold));
            }
            ChatStyle.reset();
            client.gui.hud.getChat().clearMessages(false);
            return null;
        });
        // Our width setting took over from the narrowed slider: that slider goes back once, a player's own stays.
        check("the slider an earlier version narrowed goes back to full", context.computeOnClient(client -> {
            mod().kernel().settings().set(ChatStyle.WIDTH_APPLIED, true);
            client.options.chatWidth().set(ChatStyle.OLD_WIDTH);
            ChatStyle.clientStarted();
            return Math.abs(client.options.chatWidth().get() - 1) < 1e-6
                    && !mod().kernel().settings().get(ChatStyle.WIDTH_APPLIED);
        }));
        check("a player's own chat width is never changed", context.computeOnClient(client -> {
            client.options.chatWidth().set(0.8);
            ChatStyle.clientStarted();
            boolean kept = Math.abs(client.options.chatWidth().get() - 0.8) < 1e-6 && ChatStyle.width(264) == 264;
            client.options.chatWidth().set(1.0);
            return kept;
        }));
        check("the chat is as wide as our setting", context.computeOnClient(client -> {
            var settings = mod().kernel().settings();
            settings.set(ChatStyle.WIDTH, 180L);
            boolean same = ChatStyle.width(320) == 180;
            settings.reset(ChatStyle.WIDTH);
            return same;
        }));
        check("the chat ends before the crosshair", context.computeOnClient(client ->
                ChatStyle.width(320) < client.getWindow().getGuiScaledWidth() / 2
                        && ChatStyle.width(320) <= mod().kernel().settings().get(ChatStyle.WIDTH)));
        check("tab click switches channel by default (round 4)",
                context.computeOnClient(client -> mod().kernel().settings().get(ChatStyle.TAB_SENDS)));
        // This test world is no Hypixel server: no /chat commands to the integrated server.
        context.computeOnClient(client -> {
            mod().kernel().settings().set(ChatStyle.TAB_SENDS, false);
            return null;
        });
        List<String> lines = List.of(
                "§b[MVP§c+§b] Lumen§6 joined the lobby!",
                "§aYou are playing on profile: §eApple",
                "§8[§3264§8] §b[MVP§c+§b] Lumen§f: anyone up for dungeons?",
                "§8[§712§8] §7Peddler§7: SELLING cheap books, visit me /visit Peddler",
                "§9Party §8> §b[MVP§c+§b] BlueWisp§f: ready?",
                "§9Party §8> §a[VIP] Mallow§f: yep, warp us",
                "§2Guild > §b[MVP§d+§b] Corvid §e[Em]§f: guild meeting at 8",
                "§dFrom §b[MVP§c+§b] Sunfinch§7: §7trade me when you can",
                "§dTo §a[VIP] Mallow§7: §7omw",
                "§e[NPC] §bJacob§f: Welcome to the Garden!",
                "§cThis ability is on cooldown for 3s.",
                "§cThis ability is on cooldown for 3s.",
                "§bNew day! §eYour §2Sky Mall §ebuff changed!",
                "§6§lRARE DROP! §9Summoning Eye §b(+246% ✯ Magic Find)",
                "§aYou sold §fEnchanted Bread §afor §65 coins§a!",
                "§aYou sold §fEnchanted Bread §afor §65 coins§a!",
                "§aYou sold §fEnchanted Bread §afor §65 coins§a!",
                "§aYou are playing on profile: §eBlueberry §7(Co-op)",
                "§e[Sacks] §6+12 items§e. (Last 30s.)",
                "§7Your Implosion hit §c3 §7enemies for §c1,234,567.8 §7damage.",
                "§aFriend > §bLumen §ejoined.",
                "§aAutopet §eequipped your §7[Lvl 100] §6Golden Dragon§e! §a§lVIEW RULE");
        world.getServer().runCommand("tellraw @a {\"text\":\"" + rule + "\\n§b[MVP§c+§b] BlueWisp §ehas invited you"
                + " to join their party!\\n§eYou have §c60 §eseconds to accept. §6Click here to join!\\n" + rule + "\"}");
        for (String line : lines) {
            world.getServer().runCommand("tellraw @a \"" + line + "\"");
        }
        context.waitTicks(10);
        List<String> laid = context.computeOnClient(client -> {
            List<String> out = new ArrayList<>();
            if (client.gui.hud.getChat() instanceof ChatStyle.View view) {
                for (var line : view.sbu$lines()) {
                    out.add(ChatStyle.plain(line.content()));
                }
            }
            return out;
        });
        List<String> history = context.computeOnClient(client -> {
            List<String> out = new ArrayList<>();
            if (client.gui.hud.getChat() instanceof ChatStyle.View view) {
                for (var message : view.sbu$messages()) {
                    out.add(message.content().getString());
                }
            }
            return out;
        });
        report.add("chat laid out: " + laid);
        check("folded lobby line stays in the history", history.stream().anyMatch(t -> t.contains("joined the lobby")));
        check("lobby, profile, ability and Sky Mall lines are folded", laid.stream().noneMatch(t ->
                t.contains("joined the lobby") || t.contains("playing on profile") || t.contains("on cooldown")
                        || t.contains("Sky Mall")));
        check("an ad in public chat is folded", laid.stream().noneMatch(t -> t.contains("Peddler")));
        check("round 4 folds: co-op profile, sacks, ability damage, friend joins and autopet",
                laid.stream().noneMatch(t -> t.contains("Blueberry") || t.contains("[Sacks]")
                        || t.contains("Implosion") || t.contains("Friend >") || t.contains("Autopet")));
        check("public, party, guild and private lines show", laid.stream().anyMatch(t -> t.contains("anyone up"))
                && laid.stream().anyMatch(t -> t.contains("ready?")) && laid.stream().anyMatch(t -> t.contains("Corvid"))
                && laid.stream().anyMatch(t -> t.contains("Sunfinch")));
        check("the party invite shows without its separator lines", laid.stream().anyMatch(t -> t.contains("invited you"))
                && laid.stream().noneMatch(t -> t.strip().matches("[-—]{8,}")));
        check("rare drop shows", laid.stream().anyMatch(t -> t.contains("RARE DROP")));
        check("an NPC line shows in All", laid.stream().anyMatch(t -> t.contains("Jacob")));
        check("three repeats merge into one line with a ×3 chip",
                laid.stream().filter(t -> t.contains("Enchanted Bread")).count() == 1
                        && laid.stream().anyMatch(t -> t.contains("Enchanted Bread") && t.endsWith("×3")));
        check("chat lines are laid out in Oxanium", context.computeOnClient(client ->
                client.gui.hud.getChat() instanceof ChatStyle.View view && !view.sbu$lines().isEmpty()
                        && firstFont(view.sbu$lines().getFirst().content()).contains("ui_")));
        long chipsBefore = ChatBacking.chips();
        context.waitTicks(5);
        check("the merge chip draws", ChatBacking.chips() > chipsBefore);
        context.takeScreenshot("sbu-chat-closed");

        // The open chat with its tabs; each tab chosen with a real click.
        context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
        context.waitTicks(5);
        report.add("chat sheet: " + ChatSheet.report());
        context.takeScreenshot("sbu-chat-open-all");
        check("four tabs: All, Chat, Guild, System", java.util.Arrays.stream(ChatStyle.Tab.values())
                .map(ChatStyle.Tab::label).toList().equals(List.of("All", "Chat", "Guild", "System")));
        for (ChatStyle.Tab tab : List.of(ChatStyle.Tab.CHAT, ChatStyle.Tab.SYSTEM, ChatStyle.Tab.GUILD,
                ChatStyle.Tab.ALL)) {
            double[] at = context.computeOnClient(client -> {
                double[] center = ChatSheet.tabCenter(tab);
                double scale = client.getWindow().getGuiScale();
                return center == null ? null : new double[] {center[0] * scale, center[1] * scale};
            });
            check("tab " + tab.label() + " is on screen", at != null);
            if (at == null) {
                continue;
            }
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(8);
            check("a click selects the " + tab.label() + " tab", ChatStyle.selected() == tab);
            List<String> shown = context.computeOnClient(client -> {
                List<String> out = new ArrayList<>();
                if (client.gui.hud.getChat() instanceof ChatStyle.View view) {
                    for (var line : view.sbu$lines()) {
                        out.add(ChatStyle.plain(line.content()));
                    }
                }
                return out;
            });
            report.add("chat tab " + tab.label() + ": " + shown);
            switch (tab) {
                case CHAT -> check("Chat tab shows people only: public, party, guild, private and the invite",
                        shown.stream().anyMatch(t -> t.contains("anyone up")) && shown.stream().anyMatch(t -> t.contains("ready?"))
                                && shown.stream().anyMatch(t -> t.contains("Corvid"))
                                && shown.stream().anyMatch(t -> t.contains("Sunfinch"))
                                && shown.stream().anyMatch(t -> t.contains("omw"))
                                && shown.stream().anyMatch(t -> t.contains("invited you"))
                                && shown.stream().noneMatch(t -> t.contains("RARE DROP") || t.contains("Jacob")
                                        || t.contains("Enchanted Bread") || t.contains("Sacks")));
                case GUILD -> check("Guild tab shows guild chat only (plus kept lines)",
                        shown.stream().anyMatch(t -> t.contains("Wren")) && shown.stream().noneMatch(t -> t.contains("ready?")));
                case SYSTEM -> {
                    check("System tab shows folded server lines and NPC lines",
                            shown.stream().anyMatch(t -> t.contains("joined the lobby"))
                                    && shown.stream().anyMatch(t -> t.contains("Jacob"))
                                    && shown.stream().anyMatch(t -> t.contains("[Sacks]"))
                                    && shown.stream().noneMatch(t -> t.contains("ready?")));
                    world.getServer().runCommand(
                            "tellraw @a \"§2Guild > §a[VIP] Wren§f: anyone have a spare Hyperion?\"");
                    context.waitTicks(5);
                    check("a guild line marks the Guild tab unread", ChatStyle.unread(ChatStyle.Tab.GUILD));
                }
                case ALL -> check("All tab is back to the calm chat",
                        shown.stream().noneMatch(t -> t.contains("joined the lobby")));
            }
            context.getInput().setCursorPos(at[0], at[1] - 400); // pointer off the tabs for the screenshot
            context.waitTicks(10);
            context.takeScreenshot("sbu-chat-tab-" + tab.name().toLowerCase(java.util.Locale.ROOT));
        }
        clickTarget(context);
        context.setScreen(() -> null);
        context.waitTicks(3);

        // A fold switched off brings its lines back at once.
        context.computeOnClient(client -> {
            mod().kernel().settings().set(ChatStyle.foldSetting(ChatFold.LOBBY), false);
            return null;
        });
        context.waitTicks(3);
        check("switching a fold off shows its lines again", context.computeOnClient(client ->
                client.gui.hud.getChat() instanceof ChatStyle.View view
                        && view.sbu$lines().stream().anyMatch(l -> ChatStyle.plain(l.content()).contains("joined the lobby"))));
        context.computeOnClient(client -> {
            mod().kernel().settings().reset(ChatStyle.foldSetting(ChatFold.LOBBY));
            return null;
        });

        // The action bar on its backing, in Oxanium (chat cleared so the shot shows the bar alone).
        context.computeOnClient(client -> {
            client.gui.hud.getChat().clearMessages(false);
            return null;
        });
        // Jacob's line above opened the NPC dialogue box, which stands over the hotbar;
        // it waits while the chat screen is open. Close it so the bars below are on screen.
        context.computeOnClient(client -> {
            var dialogue = io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.instance();
            if (dialogue != null) {
                dialogue.model().reset();
            }
            return null;
        });
        String before = ActionBarStyle.report();
        // Legacy stats move to the bars too, and what an ability cost is left out. The secrets stay for the backing to draw.
        world.getServer().runCommand("title @a actionbar \"§c1450/1450❤     §a612❈ Defense     "
                + "§b-20 Mana (Instant Transmission)     §75/9 Secrets     §b1290/1290✎ Mana\"");
        context.waitFor(client -> ActionBarStyle.report().contains("5/9 Secrets"), 40);
        String drawn = ActionBarStyle.report();
        report.add("action bar: " + drawn);
        check("the action bar draws on its backing", !drawn.equals(before)
                && !drawn.contains("Instant Transmission") && !drawn.contains("Defense")
                && !drawn.contains("1450") && !drawn.contains("1290"));
        context.takeScreenshot("sbu-chat-actionbar");
        statBars(context, world, "");
        streamer(context);
        replacements(context);
        check("chat never failed", !VanillaStyle.broken(VanillaStyle.Area.CHAT)
                && !VanillaStyle.broken(VanillaStyle.Area.ACTION_BAR));
    }

    /** Points at a clickable line in the open chat: the game asks our hook for its tooltip. */
    private void clickTarget(ClientGameTestContext context) {
        context.runOnClient(client -> client.gui.hud.getChat().addClientSystemMessage(
                Component.literal("Click here to join the co-op of Lumen!").withStyle(style -> style
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/coopadd Lumen"))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("Click!"))))));
        var hook = io.github.maltenn.skyblockultimate.platform.chat.ClickTarget.HOOK;
        var working = io.github.maltenn.skyblockultimate.core.health.HookWatch.Status.WORKING;
        double[] size = context.computeOnClient(client -> new double[] {client.getWindow().getGuiScale(),
                client.getWindow().getGuiScaledHeight()});
        for (double up = 16; up < 90 && hook.status() != working; up += 4) {
            context.getInput().setCursorPos(40 * size[0], (size[1] - up) * size[0]);
            context.waitTicks(2);
        }
        check("pointing at clickable chat asks for what the click does", hook.status() == working);
        context.takeScreenshot("sbu-chat-click-target");
    }

    /**
     * Rounds 4 and 5: in SkyBlock the action bar's health and mana become the Sleek bars in place
     * of the hearts and hunger rows (Marc: bars, not orbs), defence leaves the action bar and the
     * armour row is hidden; a second hit restarts the damage trail's hold; with the setting off (the
     * Lite look) the vanilla hearts, hunger and armour rows stay; anything unread keeps vanilla.
     */
    private void statBars(ClientGameTestContext context, TestSingleplayerContext world, String suffix) {
        context.computeOnClient(client -> {
            mod().session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "SKYBLOCK", null, "hub", "Hub"));
            StatBars.reset();
            return null;
        });
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("effect clear @a");
        world.getServer().runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
        world.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        world.getServer().runCommand("item replace entity @a hotbar.1 with minecraft:bow");
        world.getServer().runCommand("item replace entity @a hotbar.2 with minecraft:golden_carrot 12");
        context.waitTicks(5);
        context.computeOnClient(client -> {
            client.gui.hud.getChat().clearMessages(false); // the advancement line off the bars' shots
            return null;
        });
        long healthBefore = StatBars.healthFrames();
        long manaBefore = StatBars.manaFrames();
        long armorBefore = StatBars.armorHidden();
        // The live shape (testkit recordings/live): Hypixel's stat glyphs after each number.
        world.getServer().runCommand("title @a actionbar \"§c7,065/7,065\ue010     §a1,092\ue008     "
                + "§3+14.9 Combat (1,234/50,000)     §c§lNOT ENOUGH MANA     §b858/858\ue003 §3780\ue017\"");
        context.waitTicks(20);
        report.add("stat bars full: " + StatBars.report() + "; action bar " + ActionBarStyle.report());
        check("the health bar replaces the hearts", StatBars.healthFrames() > healthBefore);
        check("the mana bar replaces the hunger row", StatBars.manaFrames() > manaBefore);
        check("the armour row is hidden in SkyBlock", StatBars.armorHidden() > armorBefore);
        check("bars are the only style", StatBars.report().contains("bars"));
        check("the stats, defence and Skill XP leave the action bar text and the rest stays",
                ActionBarStyle.report().contains("NOT ENOUGH MANA") && !ActionBarStyle.report().contains("Combat") && !ActionBarStyle.report().contains("858")
                        && !ActionBarStyle.report().contains("7,065") && !ActionBarStyle.report().contains("1,092"));
        context.takeScreenshot("sbu-bars-full" + suffix);

        world.getServer().runCommand("title @a actionbar \"§67,440/7,065\ue010     §b858/858\ue003\"");
        context.waitTicks(20);
        context.takeScreenshot("sbu-bars-absorption" + suffix);

        // Two hits close together: the second restarts the trail's hold, so the trail still shows
        // everything lost since full health.
        int hitsBefore = StatBars.healthHits();
        world.getServer().runCommand("title @a actionbar \"§c5,600/7,065\ue010     §b540/858\ue003\"");
        context.waitTicks(3);
        world.getServer().runCommand("title @a actionbar \"§c4,120/7,065\ue010     §b540/858\ue003\"");
        context.waitTicks(3);
        report.add("stat bars hit: " + (StatBars.healthHits() - hitsBefore) + " hits, trail showing "
                + StatBars.healthTrailShowing());
        check("each hit restarts the damage trail", StatBars.healthHits() - hitsBefore >= 2);
        context.takeScreenshot("sbu-bars-damage" + suffix);
        world.getServer().runCommand("title @a actionbar \"§c1,240/7,065\ue010     §b96/858\ue003\"");
        context.waitTicks(30);
        report.add("stat bars low: " + StatBars.report());
        check("the bars follow a drop", StatBars.report().startsWith("health 1240/7065"));
        context.takeScreenshot("sbu-bars-low" + suffix);
        world.getServer().runCommand("title @a actionbar \"§c3,050/7,065\ue010     §b410/858\ue003\"");
        context.waitTicks(6);
        context.takeScreenshot("sbu-bars-heal" + suffix);

        // The Lite look keeps vanilla hearts, hunger and armour (Marc, round 5).
        context.computeOnClient(client -> {
            var settings = mod().kernel().settings();
            settings.set(ChatStyle.STAT_BARS, false);
            return null;
        });
        context.waitTicks(5);
        long liteHealth = StatBars.healthFrames();
        long liteArmor = StatBars.armorHidden();
        context.waitTicks(5);
        check("with stat bars off the vanilla hearts and armour come back",
                StatBars.healthFrames() == liteHealth && StatBars.armorHidden() == liteArmor);
        context.takeScreenshot("sbu-bars-lite" + suffix);
        context.computeOnClient(client -> {
            mod().kernel().settings().reset(ChatStyle.STAT_BARS);
            return null;
        });

        // Without stat glyphs these numbers are unread (ActionBarStatsTest.nothingToReadIsNone).
        // Wait for the replacement to draw before resetting, or the old bar can refresh health.
        world.getServer().runCommand("title @a actionbar \"§c1450/1450     §a612 Defense\"");
        context.waitFor(client -> ActionBarStyle.report().contains("612 Defense"), 40);
        context.computeOnClient(client -> {
            StatBars.reset(); // the earlier bar's stats forgotten, as if they had gone stale
            return null;
        });
        context.waitTicks(3);
        long frames = StatBars.healthFrames();
        long armor = StatBars.armorHidden();
        context.waitTicks(5);
        check("unread stats leave the vanilla hearts",
                StatBars.armorHidden() > armor && StatBars.healthFrames() == frames);
        for (String slot : List.of("armor.chest", "hotbar.0", "hotbar.1", "hotbar.2")) {
            world.getServer().runCommand("item replace entity @a " + slot + " with minecraft:air");
        }
        world.getServer().runCommand("gamemode creative @a");
        check("stat bars never failed", !VanillaStyle.broken(VanillaStyle.Area.ACTION_BAR));
    }

    /**
     * The NPC dialogue box (issue #179): Hypixel-shaped NPC lines arrive through the real chat path and become one
     * text; hotbar, crosshair and chat stay free; one press of Enter or Escape closes it (Escape without pausing); any
     * screen ends it for good, and so do a hit block and lines the player has read before; Space closes it only with its
     * setting on; the feature switch turns the box off.
     */
    private void npcDialogue(ClientGameTestContext context, TestSingleplayerContext world) {
        var host = io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.instance();
        check("the NPC dialogue host is installed", host != null);
        if (host == null) {
            return;
        }
        var settings = mod().kernel().settings();
        Setting<Boolean> enabled = Setting.toggle("appearance.npc_dialogue.enabled", true);
        context.computeOnClient(client -> {
            settings.reset(enabled);
            settings.reset(io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.SPACE);
            client.gui.hud.getChat().clearMessages(false);
            return null;
        });
        world.getServer().runCommand("title @a actionbar \"\"");
        // Marc (2026-12-29): what an NPC says to the whole lobby stays in chat.
        npcSays(world, "Don Expresso", "WHAT ARE YOU GUYS WAITING FOR");
        context.waitTicks(12);
        check("a line to the whole lobby opens no box", !context.computeOnClient(client -> host.model().open()));
        context.runOnClient(client -> host.talkTo("Farmer Jon"));
        List<String> lines = List.of("Welcome to the Hub! The farms are just past the village.",
                "Bring me 64 wheat and I'll show you something special.",
                "See that windmill? My fields are just beyond it.");
        lines.forEach(line -> npcSays(world, "Farmer Jon", line));
        waitForBox(context, host); // it first waits to see whether a menu follows
        check("NPC lines in a row are one text in one box", context.computeOnClient(client -> host.model().open()
                && "Farmer Jon".equals(host.model().speaker()) && host.model().text().equals(String.join(" ", lines))));
        report.add("dialogue: " + context.computeOnClient(client -> host.status()));
        check("the NPC lines stay in chat", context.computeOnClient(client ->
                client.gui.hud.getChat() instanceof ChatStyle.View view
                        && view.sbu$messages().stream().filter(m -> m.content().getString().contains("Farmer Jon")).count() == 3));
        long frames = host.frames();
        context.waitTicks(12);
        check("the box draws", host.frames() > frames);
        check("the box leaves the hotbar, the crosshair and the chat free", context.computeOnClient(client -> {
            int w = client.getWindow().getGuiScaledWidth(), h = client.getWindow().getGuiScaledHeight();
            var box = io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.place(w, h);
            report.add("dialogue box: " + box + " on " + w + " x " + h + ", chat " + ChatStyle.closedPlace(w, h));
            return box != null && box.bottom() <= h - 40 && !box.intersects(new io.github.maltenn.skyblockultimate.api.ui.Rect(w / 2f - 8, h / 2f - 8, 16, 16)) && !box.intersects(ChatStyle.closedPlace(w, h));
        }));
        context.takeScreenshot("sbu-dialogue");
        int scale = context.computeOnClient(client -> client.options.guiScale().get());
        setGuiScale(context, 3);
        context.waitTicks(3);
        context.takeScreenshot("sbu-dialogue-scale3");
        setGuiScale(context, scale);
        // The same box in the Classic look.
        context.runOnClient(client -> settings.set(Appearance.THEME, "vanilla"));
        context.waitTicks(3);
        context.takeScreenshot("sbu-dialogue-classic");
        context.runOnClient(client -> settings.reset(Appearance.THEME));

        // Any screen ends the talk: nothing waits behind it.
        npcTalks(context, world, host, "Farmer Jon", "One thing before you go.");
        check("the box opens again", context.computeOnClient(client -> host.model().open()));
        context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        npcSays(world, "Farmer Jon", "Said while you look at your inventory.");
        context.waitTicks(3);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        npcSays(world, "Farmer Jon", "And said right after it.");
        context.waitTicks(12);
        check("after a screen the box does not come back", context.computeOnClient(client ->
                client.gui.screen() == null && !host.model().open()));

        // Escape closes the box, and does not pause the game.
        npcTalks(context, world, host, "Farmer Jon", "Mind the pests out there.");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        report.add("dialogue key hook: " + (io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.keyHookWorks() ? "applied" : "missing"));
        check("Escape closes the box without pausing", context.computeOnClient(client ->
                !host.model().open() && client.gui.screen() == null));
        context.setScreen(() -> null); // a pause menu opened by mistake must not take the next keys and quit
        context.waitTicks(5);
        npcSays(world, "Farmer Jon", "Oh, and close the gate!");
        context.waitTicks(12); // longer than the box waits for a menu
        check("the rest of that talk stays in chat only", !context.computeOnClient(client -> host.model().open()));

        // One press of Enter, however much was said; and what was read once is no news.
        npcTalks(context, world, host, "Jacob", "The next contest starts soon.", "Wheat, Carrot and Pumpkin this time.");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(2);
        check("one press of Enter closes the box", !context.computeOnClient(client -> host.model().open()));
        npcTalks(context, world, host, "Jacob", "The next contest starts soon.");
        check("what was read before stays in chat", !context.computeOnClient(client -> host.model().open()));
        context.runOnClient(client -> settings.set(io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.AGAIN, true));
        npcTalks(context, world, host, "Jacob", "The next contest starts soon.");
        check("unless the player wants it again", context.computeOnClient(client -> host.model().open()));
        context.runOnClient(client -> settings.reset(io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.AGAIN));

        // Space: a jump unless the player turned "Space closes the box" on (and it is safe).
        npcTalks(context, world, host, "Jacob", "Which crop will you bring to me this time, I wonder?");
        context.getInput().pressKey(InputConstants.KEY_SPACE);
        context.waitTicks(2);
        check("Space with its setting off leaves the box alone", context.computeOnClient(client -> host.model().open()));
        context.runOnClient(client -> settings.set(io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.SPACE, true));
        context.waitTicks(20); // back on the ground after that jump
        npcTalks(context, world, host, "Jacob", "Or will you bring none at all, like the last one?");
        context.getInput().pressKey(InputConstants.KEY_SPACE);
        context.waitTicks(2);
        check("Space with its setting on closes the box", !context.computeOnClient(client -> host.model().open()));

        // The player gets on with something else.
        npcTalks(context, world, host, "Jacob", "You are not listening to me, are you?");
        context.runOnClient(client -> net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.invoker().interact(client.player,
                client.level, net.minecraft.world.InteractionHand.MAIN_HAND, client.player.blockPosition().below(),
                net.minecraft.core.Direction.UP));
        check("breaking a block sends the box away", !context.computeOnClient(client -> host.model().open()));

        // The feature switch: plain chat.
        context.computeOnClient(client -> {
            settings.reset(io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.SPACE);
            settings.set(enabled, false);
            mod().kernel().features().refresh();
            return null;
        });
        context.waitTicks(2);
        npcTalks(context, world, host, "Banker", "Hello there!");
        check("NPC dialogue off: no box", !context.computeOnClient(client -> host.model().open()));
        context.computeOnClient(client -> {
            settings.reset(enabled);
            mod().kernel().features().refresh();
            return null;
        });
        context.waitTicks(2);
        npcWithMenu(context, world, host);
        npcPortrait(context, world, host);
    }

    private static void npcSays(TestSingleplayerContext world, String name, String line) {
        world.getServer().runCommand("tellraw @a \"§e[NPC] §b" + name + "§f: " + line + "\"");
    }

    /** The player clicks an NPC, who says this; then time for the box to open. */
    private static void npcTalks(ClientGameTestContext context, TestSingleplayerContext world,
            io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost host, String name, String... lines) {
        context.runOnClient(client -> {
            host.model().reset();
            host.talkTo(name);
        });
        for (String line : lines) {
            npcSays(world, name, line);
        }
        context.waitTicks(12);
    }

    /** Waits until the box is on screen: a first line is held back a moment in case a menu follows. */
    private static void waitForBox(ClientGameTestContext context,
            io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost host) {
        for (int i = 0; i < 40 && !context.computeOnClient(client -> host.model().open()); i++) {
            context.waitTicks(1);
        }
    }

    /**
     * Marc (2026-12-21): no dialogue box when the NPC is about to bring up a menu, like Maddox. The
     * line and a real container menu arrive together; the box shows neither before nor after it.
     */
    private void npcWithMenu(ClientGameTestContext context, TestSingleplayerContext world,
            io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost host) {
        context.computeOnClient(client -> {
            host.model().reset();
            return null;
        });
        for (int visit = 1; visit <= 2; visit++) {
            context.runOnClient(client -> host.talkTo("Maddox"));
            world.getServer().runCommand("tellraw @a \"§e[NPC] §bMaddox§f: Hello?\"");
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                    new SimpleMenuProvider((id, inventory, player) -> ChestMenu.threeRows(id, inventory),
                            Component.literal("Slayer"))));
            context.waitFor(client -> client.gui.screen() instanceof AbstractContainerScreen<?>, 100);
            boolean before = context.computeOnClient(client -> host.model().open());
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitFor(client -> client.gui.screen() == null, 100);
            context.waitTicks(12);
            check("an NPC who opens a menu gets no dialogue box, visit " + visit,
                    !before && !context.computeOnClient(client -> host.model().open()));
        }
    }

    /**
     * The bust's idle life (round 7, Marc: "30-40 idle animations ... so it doesn't get
     * repetitive"; round 8: very subtle): twenty-four frames over 24 seconds of long lines, with a new one now and then that the
     * NPC reacts to. The frames become a contact sheet for review.
     */
    private void npcPortraitIdle(ClientGameTestContext context, TestSingleplayerContext world,
            io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost host, String name) {
        context.computeOnClient(client -> {
            host.model().reset();
            return null;
        });
        context.waitTicks(3);
        context.runOnClient(client -> host.talkTo(name));
        for (String line : List.of(
                "§e[NPC] §a" + name + "§f: Funny thing about the wheat out east. It grows back faster every year, and"
                        + " nobody in the village can tell me why. Some say it is the rain.",
                "§e[NPC] §a" + name + "§f: Others say it is the old well. I think it is the pests, feeding the soil.",
                "§e[NPC] §a" + name + "§f: My grandmother kept a garden here before the village had a wall. She said the"
                        + " soil remembers everyone who works it.",
                "§e[NPC] §a" + name + "§f: So be kind to it. Plant in rows, keep the water close, and leave a little"
                        + " for the birds. You will see.")) {
            world.getServer().runCommand("tellraw @a \"" + line + "\"");
        }
        context.waitTicks(10);
        check("the idle NPC's lines open the box", context.computeOnClient(client -> host.model().open()));
        for (int frame = 1; frame <= 24; frame++) {
            context.takeScreenshot(String.format(java.util.Locale.ROOT, "sbu-dialogue-idle-%02d", frame));
            if (frame % 6 == 0) { // the NPC reacts to a new line, and the box stays
                npcSays(world, name, "And another thing, number " + frame + ": the birds remember the soil as well, and they have a"
                        + " great deal to say about everybody who walks over it in heavy boots.");
                context.waitTicks(20);
            } else {
                context.waitTicks(20);
            }
        }
        String status = context.computeOnClient(client -> host.status());
        report.add("dialogue idle: " + status);
        check("the bust plays several different idle motions", status.matches(".*idle \\d+ motions, ([3-9]|\\d\\d+) distinct.*"));
    }

    /**
     * The portrait's bust (round 6): a Hypixel-shaped NPC, a nameless player model with a real
     * skin under a name hologram, talks; the box shows its 3D model cropped to head and upper body,
     * at GUI scale 3 and 2, in Overhaul, Lite and the vanilla theme; the Classic
     * look keeps the lines in chat.
     */
    private void npcPortrait(ClientGameTestContext context, TestSingleplayerContext world,
            io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost host) {
        var settings = mod().kernel().settings();
        String name = "Farmhand Ezra";
        // The NPC: a client-side player model in a default skin that is not Steve, four blocks in
        // front of the player and turned toward them, and a name hologram over it from the server.
        double[] at = context.computeOnClient(client -> {
            var me = client.player;
            var look = me.getLookAngle();
            double x = Math.floor(me.getX() + look.x * 4) + 0.5;
            double z = Math.floor(me.getZ() + look.z * 4) + 0.5;
            java.util.UUID id = java.util.UUID.nameUUIDFromBytes("sbu-test-npc".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            for (int i = 0; i < 64; i++) {
                java.util.UUID candidate = java.util.UUID.nameUUIDFromBytes(("sbu-test-npc" + i)
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                String skin = net.minecraft.client.resources.DefaultPlayerSkin.get(candidate).toString();
                if (skin.contains("efe") || skin.contains("makena")) {
                    id = candidate;
                    break;
                }
            }
            var npc = new net.minecraft.client.player.RemotePlayer(client.level,
                    new com.mojang.authlib.GameProfile(id, "npc_7f3a1c"));
            float yaw = me.getYRot() + 180;
            npc.snapTo(x, me.getY(), z, yaw, 0);
            npc.setYHeadRot(yaw);
            npc.setYBodyRot(yaw);
            npc.setId(-0x5B0);
            client.level.addEntity(npc);
            report.add("portrait NPC skin: " + npc.getSkin());
            return new double[] {x, me.getY(), z, npc.getId()};
        });
        world.getServer().runCommand(String.format(java.util.Locale.ROOT,
                "summon minecraft:armor_stand %.2f %.2f %.2f {CustomName:\"%s\",CustomNameVisible:1b,Invisible:1b,"
                        + "NoGravity:1b,Marker:1b,Tags:[\"sbu_npc_tag\"]}", at[0], at[1] + 1.95, at[2], name));
        context.waitTicks(5);
        int before = context.computeOnClient(client -> client.options.guiScale().get());
        setGuiScale(context, 3);
        // A real click on the nameless body: the name is on the hologram over it.
        context.runOnClient(client -> net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker().interact(client.player,
                client.level, net.minecraft.world.InteractionHand.MAIN_HAND, client.level.getEntity((int) at[3]), null));
        for (String line : List.of(
                "§e[NPC] §a" + name + "§f: Oh, a new face! You must be the one Jon sent.",
                "§e[NPC] §a" + name + "§f: The wheat out east is ready, but the pests got there first.",
                "§e[NPC] §a" + name + "§f: Clear them out and the harvest is yours to keep.",
                "§e[NPC] §a" + name + "§f: Good luck out there!")) {
            world.getServer().runCommand("tellraw @a \"" + line + "\"");
        }
        context.waitTicks(16);
        check("the NPC's lines open the box", context.computeOnClient(client -> host.model().open()
                && name.equals(host.model().speaker())));
        check("the portrait finds the NPC's player model under its name hologram",
                context.computeOnClient(client -> host.portraitFound()));
        context.takeScreenshot("sbu-dialogue-portrait-scale3");
        npcSays(world, name, "The barn is open if you need a hoe, and there is water behind it for the melons.");
        setGuiScale(context, 2);
        context.takeScreenshot("sbu-dialogue-portrait-scale2");
        setGuiScale(context, 3);
        npcSays(world, name, "If you see my brother out there, tell him that supper will not wait for him again.");
        context.computeOnClient(client -> {
            settings.set(Appearance.LOOK, "lite");
            return null;
        });
        context.waitTicks(5);
        context.takeScreenshot("sbu-dialogue-portrait-lite");
        context.computeOnClient(client -> {
            settings.reset(Appearance.LOOK);
            settings.set(Appearance.THEME, "vanilla");
            return null;
        });
        npcSays(world, name, "He never listens to me, but he may listen to you, with a hoe in your hand.");
        context.waitTicks(5);
        context.takeScreenshot("sbu-dialogue-portrait-vanilla-theme");
        context.computeOnClient(client -> {
            settings.reset(Appearance.THEME);
            host.model().reset();
            settings.set(Appearance.LOOK, "classic");
            return null;
        });
        context.waitTicks(3);
        context.runOnClient(client -> host.talkTo("Gardener Ivy"));
        world.getServer().runCommand("tellraw @a \"§e[NPC] §aGardener Ivy§f: Classic keeps me in the chat.\"");
        context.waitTicks(12);
        check("Classic keeps NPC lines in chat", !context.computeOnClient(client -> host.model().open()));
        context.takeScreenshot("sbu-dialogue-portrait-classic");
        context.computeOnClient(client -> {
            settings.reset(Appearance.LOOK);
            host.model().reset();
            return null;
        });
        context.computeOnClient(client -> {
            host.model().reset();
            client.level.removeEntity((int) at[3], net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            return null;
        });
        world.getServer().runCommand("kill @e[tag=sbu_npc_tag]");
        npcSkins(context, world, host);
        setGuiScale(context, before);
        context.waitTicks(5);
    }

    /** One NPC line with nobody standing there; waits until the skin the NPC is known to wear shows. */
    private boolean npcFromAfar(ClientGameTestContext context, TestSingleplayerContext world,
            io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost host, String name, String line) {
        context.computeOnClient(client -> {
            host.model().reset();
            mod().kernel().settings().override(io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.AGAIN, true);
            return null;
        });
        context.runOnClient(client -> host.talkTo(name));
        npcSays(world, name, line);
        boolean shown = false;
        for (int i = 0; i < 100 && !shown; i++) {
            context.waitTicks(2);
            shown = context.computeOnClient(client -> host.model().open() && name.equals(host.model().speaker())
                    && host.knownSkinShown());
            if (i > 10 && context.computeOnClient(client -> !host.model().open())) {
                break; // it closed itself: the skin never came
            }
        }
        context.waitTicks(10); // the line typed out
        context.computeOnClient(client -> {
            client.gui.hud.getChat().clearMessages(false);
            return null;
        });
        context.waitTicks(1);
        return shown;
    }

    private static String slug(String name) {
        return name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z]+", "-");
    }

    /**
     * The skins NPCs are known to wear (round 8): well-known NPCs with no entity near show their own
     * skin, loaded by the game from Minecraft's skin host (so this part needs the internet), slim
     * and wide; the Rift's version of somebody differs; an unknown name keeps the default skin; and
     * an unknown NPC met once in the world is remembered after it has gone.
     */
    private void npcSkins(ClientGameTestContext context, TestSingleplayerContext world,
            io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost host) {
        var settings = mod().kernel().settings();
        var npcs = new java.util.LinkedHashMap<String, String>();
        npcs.put("Elizabeth", "Welcome to the Community Center! Every project here helps the whole island.");
        npcs.put("Jacob", "My next farming contest starts soon. Bring your best hoe!");
        npcs.put("Maddox the Slayer", "Ready for a tougher fight? Pick a boss and pay the fee.");
        npcs.put("Tia the Fairy", "You have found new Fairy Souls! Trade them with me.");
        npcs.put("Kat", "Leave your pet with me and I will take good care of it.");
        npcs.put("Mort", "Your party is ready. Talk to me again to open the gate.");
        npcs.put("Fetchur", "theyre yellow and see through. please bring some.");
        npcs.put("Oringo", "The Traveling Zoo has a new pet for you today.");
        npcs.put("Queen Mismyla", "The Mist has a price. Are you willing to pay it?");
        npcs.put("Mayor Marina", "The fishing festival is open. Cast your rod!");
        npcs.put("Aatrox", "Slay more. Pay less. That is my promise.");
        npcs.put("Hoppity", "I have hidden eggs all over the island. Can you find them?");
        npcs.put("Clerk Seraphine", "The election is close this year. Have you voted?");
        npcs.put("Sirius", "The Dark Auction is about to begin. Bring your coins.");
        npcs.put("Puzzler", "Follow the arrows and mine the block they lead to.");
        npcs.put("Agatha", "The Foraging contest starts in a few minutes.");
        for (var npc : npcs.entrySet()) {
            check("the portrait shows " + npc.getKey() + "'s own skin",
                    npcFromAfar(context, world, host, npc.getKey(), npc.getValue()));
            context.takeScreenshot("sbu-npc-" + slug(npc.getKey()));
        }
        context.computeOnClient(client -> {
            settings.set(Appearance.LOOK, "lite");
            return null;
        });
        for (String name : List.of("Jacob", "Tia the Fairy", "Maddox the Slayer")) {
            check("Lite shows " + name + "'s own skin", npcFromAfar(context, world, host, name, npcs.get(name)));
            context.takeScreenshot("sbu-npc-lite-" + slug(name));
        }
        context.computeOnClient(client -> {
            settings.reset(Appearance.LOOK);
            return null;
        });
        island(context, "rift", "The Rift");
        check("the Rift's Maddox has his own skin", npcFromAfar(context, world, host, "Maddox the Slayer",
                "Something is different here, and it is not me."));
        context.takeScreenshot("sbu-npc-rift-maddox");
        island(context, "hub", "Hub");
        check("an unknown NPC keeps a default skin", !npcFromAfar(context, world, host, "Nobody Special", "Who, me?"));

        // Somebody the table does not know stands there in a skin of their own; then they leave.
        String stranger = "Wandering Stranger";
        check("a stranger is not known at first", !npcFromAfar(context, world, host, stranger, "We have not met."));
        int id = context.computeOnClient(client -> {
            var me = client.player;
            var skin = new net.minecraft.world.entity.player.PlayerSkin(
                    new net.minecraft.core.ClientAsset.DownloadedTexture(
                            net.minecraft.resources.Identifier.withDefaultNamespace("textures/entity/player/wide/kai.png"),
                            io.github.maltenn.skyblockultimate.core.dialogue.NpcSkins.bundled().find("Wizard", false)
                                    .orElseThrow().url()),
                    null, null, net.minecraft.world.entity.player.PlayerModelType.WIDE, false);
            var npc = new net.minecraft.client.player.RemotePlayer(client.level, new com.mojang.authlib.GameProfile(
                    java.util.UUID.nameUUIDFromBytes(stranger.getBytes(java.nio.charset.StandardCharsets.UTF_8)), stranger)) {
                @Override
                public net.minecraft.world.entity.player.PlayerSkin getSkin() {
                    return skin;
                }
            };
            npc.snapTo(me.getX() + 2, me.getY(), me.getZ(), 0, 0);
            npc.setId(-0x5B1);
            client.level.addEntity(npc);
            return npc.getId();
        });
        npcFromAfar(context, world, host, stranger, "Now we have.");
        check("the stranger's own entity shows while they stand there",
                context.computeOnClient(client -> host.portraitFound()));
        context.computeOnClient(client -> {
            client.level.removeEntity(id, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            return null;
        });
        check("the stranger is remembered after leaving", npcFromAfar(context, world, host, stranger, "I am far away now."));
        npcPortraitIdle(context, world, host, "Jacob");
        report.add("npc skins: " + context.computeOnClient(client -> host.status()));
        context.computeOnClient(client -> {
            host.model().reset();
            return null;
        });
    }

    /** The font of a laid-out line's first visible character, for the Oxanium check. */
    private static String firstFont(net.minecraft.util.FormattedCharSequence line) {
        String[] found = {""};
        line.accept((index, style, codepoint) -> {
            if (Character.isWhitespace(codepoint)) {
                return true;
            }
            found[0] = String.valueOf(style.getFont());
            return false;
        });
        return found[0];
    }

    /** The slot holding the diamond sword, searched through slot groups and other containers. */
    private static net.minecraft.client.gui.components.inventory.SlotWidget findSword(
            List<? extends net.minecraft.client.gui.components.events.GuiEventListener> children) {
        for (var child : children) {
            if (child instanceof net.minecraft.client.gui.components.inventory.SlotWidget w
                    && w.slot().getItem().is(net.minecraft.world.item.Items.DIAMOND_SWORD)) {
                return w;
            }
            if (child instanceof net.minecraft.client.gui.components.events.ContainerEventHandler container) {
                var found = findSword(container.children());
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String lore(String text) {
        return "{text:\"" + text + "\",italic:false}";
    }

    /** One of our tooltip lines, marked for the footer tray as ItemHooks marks them. */
    private static String tray(String text) {
        return "{text:\"" + text + "\",color:\"gold\",italic:false,insertion:\"" + TooltipStyle.TRAY + "\"}";
    }

    /** The shape of a recorded Garden list (2026-12-17) with made-up names and numbers, two player columns. */
    private static final String[][] TAB = {
        {"         §a§lPlayers §f(6)", "§8[§b214§8] §bOakstep", "§8[§a186§8] §6BlueWisp §6☀", "§8[§a153§8] §aMallow",
                "§8[§a128§8] §7Sunfinch"},
        {"         §a§lPlayers §f(6)", "§8[§e97§8] §7Corvid", "§8[§f63§8] §7Lumen"},
        {"               §3§lInfo", "§b§lArea: §7Garden", " Server: §8mini12AB", " Gems: §a1,204", " Garden Level: §aXV", "",
                "§e§lProfile: §aKiwi", " SB Level: §8[§b246§8] §b64§3/§b100 §bXP", " Bank: §624.6M", " Interest: §e14 Hours", "",
                "§e§lPet:", " §7[Lvl 100] §6Bee", " §b§lMAX LEVEL", "", "§e§lSkills:", " Farming 54: §a100%", " Mining 45: §a12.5%",
                " Fishing 32: §a35%"},
        {"               §3§lInfo", "§e§lStats:", " Speed: §f320", " Farming Fortune: §6410", "", "§b§lVisitors: §f(5)", " §aPearl Dealer",
                " Next Visitor: §cQueue Full!", "", "§4§lPests:", " Alive: §c8", " Plots: §b2§f, §b4§f, §b9", "",
                "§b§lElection: §r3d", " Paul: §a|||||||||| §f(60%)", "§e§lEvent: §rHarvest Feast", " Ends In: §e5h"},
    };

    /** The sheet's width from {@code TabListStyle.report()}. */
    private static int tabWidth(String report) {
        return Integer.parseInt(report.substring(report.lastIndexOf(' ') + 1));
    }

    static List<net.minecraft.client.multiplayer.PlayerInfo> addTabEntries(net.minecraft.client.Minecraft client) {
        return addTabEntries(client, TAB);
    }

    private static final String[] NAMES = {"Oakstep", "BlueWisp", "Mallow", "Sunfinch", "Corvid", "Lumen", "Pinecone_Pirate", "Tam", "RiverOtter88",
        "Quillfeather", "NoxVale", "Bramble", "xX_Lanternfly_Xx", "Juno", "Copperleaf", "SaltAndStone", "Moss", "Tidepool_Tess", "Ferrow", "Wren_",
        "Kettleblack", "Aster", "Dunlin", "Hazelnutty"};

    /** A mining island's list with this many made-up players, of whom the last {@code unseen} are counted only. */
    static String[][] miningTab(int count, int unseen) {
        String heading = "         §a§lPlayers §f(" + count + ")";
        List<List<String>> players = List.of(new ArrayList<>(List.of(heading)), new ArrayList<>(List.of(heading)));
        String[] ranks = {"§b", "§6", "§a", "§7", "§b"};
        for (int i = 0; i < count - unseen; i++) {
            int level = Math.max(1, 402 - i * 17);
            String name = NAMES[i % NAMES.length];
            name = i < NAMES.length ? name : name.substring(0, Math.min(14, name.length())) + i;
            players.get(i / 19).add("§8[§" + (level > 240 ? "9" : level > 120 ? "b" : "f") + level + "§8] " + ranks[i % ranks.length]
                    + name + (i % 6 == 1 ? " §6☀" : ""));
        }
        return new String[][] {players.get(0).toArray(String[]::new), players.get(1).toArray(String[]::new),
            {"               §3§lInfo", "§b§lArea: §7Dwarven Mines", " Server: §8mini12AB", " Gems: §a148", " Fairy Souls: §d15§f/§d15",
                " Breeze: §ein 14m", "§e§lProfile: §aKiwi", " SB Level: §8[§b246§8] §b64§3/§b100 §bXP", " Bank: §624.6M", " Interest: §e26 Hours",
                "§e§lPet:", " §7[Lvl 100] §6Bee", " §b§lMAX LEVEL", "§e§lDaily Quests:", " Fetchur: §aAvailable", " Puzzler: §aAvailable",
                "§9§lCommissions:", " Peridot Gemstone Collector: §c0%", " Umber Collector: §c0%", " Mineshaft Explorer: §e45%"},
            {"               §3§lInfo", "§6§lForges:", " 1) §7EMPTY", " 2) §7EMPTY", " 3) §7EMPTY", " 4) §7EMPTY", " 5) §7EMPTY",
                " 6) §7EMPTY", " 7) §7EMPTY", "§9§lPowders:", " Mithril: §26,847", " Gemstone: §d360,611", " Glacite: §b297,579",
                "§9§lPickaxe Ability:", " Pickobulus: §aAvailable", "§9§lPity:", " Glacite Mineshafts: §b0/2,000"}};
    }

    @SuppressWarnings("unchecked")
    static List<net.minecraft.client.multiplayer.PlayerInfo> addTabEntries(net.minecraft.client.Minecraft client, String[][] tab) {
        List<net.minecraft.client.multiplayer.PlayerInfo> added = new ArrayList<>();
        try {
            var connection = client.getConnection();
            var mapField = connection.getClass().getDeclaredField("playerInfoMap");
            var listedField = connection.getClass().getDeclaredField("listedPlayers");
            mapField.setAccessible(true);
            listedField.setAccessible(true);
            var map = (Map<java.util.UUID, net.minecraft.client.multiplayer.PlayerInfo>) mapField.get(connection);
            var listed = (java.util.Set<net.minecraft.client.multiplayer.PlayerInfo>) listedField.get(connection);
            for (int column = 0; column < 4; column++) {
                for (int row = 0; row < 20; row++) {
                    String name = "!" + (char) ('A' + column) + "-" + (char) ('a' + row);
                    java.util.UUID id = java.util.UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
                    var info = new net.minecraft.client.multiplayer.PlayerInfo(new com.mojang.authlib.GameProfile(id, name), false);
                    String text = row < tab[column].length ? tab[column][row] : "";
                    info.setTabListDisplayName(net.minecraft.network.chat.Component.literal(text));
                    map.put(id, info);
                    listed.add(info);
                    added.add(info);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new AssertionError("could not add tab list entries", e);
        }
        return added;
    }

    @SuppressWarnings("unchecked")
    static void removeTabEntries(net.minecraft.client.Minecraft client, List<net.minecraft.client.multiplayer.PlayerInfo> fakes) {
        try {
            var connection = client.getConnection();
            var mapField = connection.getClass().getDeclaredField("playerInfoMap");
            var listedField = connection.getClass().getDeclaredField("listedPlayers");
            mapField.setAccessible(true);
            listedField.setAccessible(true);
            var map = (Map<java.util.UUID, net.minecraft.client.multiplayer.PlayerInfo>) mapField.get(connection);
            var listed = (java.util.Set<net.minecraft.client.multiplayer.PlayerInfo>) listedField.get(connection);
            for (var info : fakes) {
                map.remove(info.getProfile().id());
                listed.remove(info);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new AssertionError("could not remove tab list entries", e);
        }
    }

    // ---- the settings screen (design-language.md 9.12 and the 6.1 click gate) --------------------

    private static final Setting<Boolean> GT_TOGGLE = Setting.toggle("gametest.controls.toggle", false);
    private static final Setting<String> GT_CHOICE = Setting.choice("gametest.controls.choice", "one", "one", "two", "three");
    private static final Setting<String> GT_SIZE = Setting.choice("gametest.controls.size", "s", "xs", "s", "m", "l", "xl",
            "xxl");
    private static final Setting<Long> GT_AMOUNT = Setting.wholeNumber("gametest.controls.amount", 50, 0, 100).main();
    private static final Setting<String> GT_NAME = Setting.text("gametest.controls.name", "Hyperion").main();
    private static final Setting<String> GT_COLOUR = Setting.color("gametest.controls.colour", "#7C74FF").main();
    private static final List<Setting<?>> GT_SETTINGS = gameTestSettings();

    private static List<Setting<?>> gameTestSettings() {
        List<Setting<?>> out = new ArrayList<>(List.of(GT_TOGGLE, GT_CHOICE, GT_SIZE, GT_AMOUNT, GT_NAME, GT_COLOUR));
        for (int i = 1; i <= 12; i++) {
            out.add(Setting.toggle("gametest.controls.extra_" + i, false));
        }
        return List.copyOf(out);
    }

    /** One area with every control kind, and enough rows to scroll. */
    private static List<ModuleDescriptor> gameTestModule() {
        return List.of(new ModuleDescriptor(Id.of("gametest"), Set.of(), List.of(new FeatureDescriptor(
                Id.of("gametest.controls"), Scope.always(), RulesRating.SAFE, true, () -> ctx -> { }, () -> GT_SETTINGS))));
    }

    private static Map<String, Object> values(SkyblockUltimateClient mod) {
        Map<String, Object> out = new java.util.TreeMap<>();
        for (Setting<?> s : GT_SETTINGS) {
            out.put(s.id().value(), mod.kernel().settings().get(s));
        }
        out.put("gametest.controls.enabled", mod.kernel().settings().get(Setting.toggle("gametest.controls.enabled", true)));
        return out;
    }

    /** The keys whose values differ. */
    private static List<String> diff(Map<String, Object> before, Map<String, Object> after) {
        List<String> out = new ArrayList<>();
        for (String key : before.keySet()) {
            if (!java.util.Objects.equals(before.get(key), after.get(key))) {
                out.add(key);
            }
        }
        return out;
    }

    private static SettingsScreen screen(net.minecraft.client.Minecraft client) {
        return client.gui.screen() instanceof SettingsScreen s ? s : null;
    }

    /** The first component of a type whose label is {@code label} (any label when null). */
    private static io.github.maltenn.skyblockultimate.core.ui.widget.Component named(net.minecraft.client.Minecraft client,
            Class<?> type, String label) {
        SettingsScreen s = screen(client);
        if (s == null) {
            return null;
        }
        for (var c : s.root().focusOrder()) {
            if (type.isInstance(c) && (label == null || label.equals(c.label()))) {
                return c;
            }
        }
        return null;
    }

    /** The centre and the four inner edges, 2 gp in, of a box (6.1). */
    private static List<float[]> gatePoints(Rect b) {
        return List.of(new float[] {b.centerX(), b.centerY()}, new float[] {b.x() + 2, b.centerY()},
                new float[] {b.right() - 2, b.centerY()}, new float[] {b.centerX(), b.y() + 2},
                new float[] {b.centerX(), b.bottom() - 2});
    }

    /**
     * Round 5: in the open chat the pointer over the Garden card expands it, shows its handle and
     * the price source strip; a real click cycles the source (client-side only).
     */
    private void hoverGardenCard(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var hud = mod.hud().runtime();
        var settings = mod.kernel().settings();
        var source = io.github.maltenn.skyblockultimate.features.garden.FarmingRate.PRICE_SOURCE;
        context.computeOnClient(client -> {
            settings.reset(source);
            return null;
        });
        context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
        context.waitTicks(5);
        float[] at = context.computeOnClient(client -> {
            Rect card = hud.drawnRects().get(GARDEN);
            if (card == null) {
                return null;
            }
            var space = io.github.maltenn.skyblockultimate.core.hud.HudSpace.of(client.getWindow().getGuiScaledWidth(),
                    client.getWindow().getGuiScaledHeight(), client.getWindow().getGuiScale(), mod.hud().layout());
            return new float[] {space.toGui(card.x() + card.width() / 2), space.toGui(card.y() + card.height() / 3)};
        });
        check("the Garden card is on screen with the chat open", at != null);
        if (at == null) {
            context.setScreen(() -> null);
            return;
        }
        double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(10);
        check("the pointer hovers the Garden card", GARDEN.equals(context.computeOnClient(client -> hud.hovered())));
        Rect open = context.computeOnClient(client -> hud.drawnRects().get(GARDEN));
        report.add("hovered Garden card: " + open);
        check("a hovered card shows more rows (" + open + ")", open != null && open.height() > 29.5f);
        context.takeScreenshot("sbu-r5-hud-hover");
        clickGui(context, at[0], at[1]);
        context.waitTicks(5);
        check("a click on the card cycles its price source",
                "sell_order".equals(context.computeOnClient(client -> settings.get(source))));
        context.takeScreenshot("sbu-r5-hud-hover-clicked");
        clickGui(context, at[0], at[1]);
        context.waitTicks(5);
        check("and again", "npc".equals(context.computeOnClient(client -> settings.get(source))));
        context.setScreen(() -> null);
        context.waitTicks(5);
        check("closing the chat ends the hover", context.computeOnClient(client -> hud.hovered()) == null);
        context.computeOnClient(client -> {
            settings.reset(source);
            return null;
        });
    }

    /**
     * Round 5: the scoreboard in each look, at 1920 x 1080 (Overhaul is the default above): Lite
     * when the theme exists, Classic (the vanilla theme: the game's own scoreboard).
     */
    private void sidebarLooks(ClientGameTestContext context) {
        var settings = mod().kernel().settings();
        // Without our clock card the SkyBlock time and date move into the card's header.
        context.computeOnClient(client -> {
            var hud = mod().hud();
            if (hud.runtime().widgets().contains(CLOCK)) {
                hud.layout().put(null, CLOCK, hud.runtime().defaultLayout(CLOCK).withHidden(true));
            }
            return null;
        });
        context.waitTicks(10);
        context.takeScreenshot("sbu-r5-sidebar-overhaul");
        // The whole Lite look (not only its theme): the same header on the flat card, words for symbols.
        context.computeOnClient(client -> {
            Looks.choose(settings, "lite");
            return null;
        });
        context.waitTicks(40); // the look's built-in pack reloads (its spinner off the shot)
        context.takeScreenshot("sbu-r5-sidebar-lite");
        context.computeOnClient(client -> {
            Looks.choose(settings, "overhaul");
            mod().hud().layout().put(null, CLOCK, null);
            return null;
        });
        context.waitTicks(40);
        long before = context.computeOnClient(client -> {
            settings.set(VanillaStyle.SCOREBOARD, false);
            return VanillaStyle.frames(VanillaStyle.Area.SCOREBOARD);
        });
        context.waitTicks(5);
        check("switched off, the game draws its own scoreboard", VanillaStyle.frames(VanillaStyle.Area.SCOREBOARD) == before);
        context.takeScreenshot("sbu-r5-sidebar-classic");
        context.computeOnClient(client -> {
            settings.reset(VanillaStyle.SCOREBOARD);
            return null;
        });
        context.waitTicks(5);
    }

    /**
     * Round 6: every scoreboard style over a busy background (sky, horizon, leaves, stone and wool
     * at the right of the view), at 1920 x 1080, for the comparison sheet in
     * docs/design/overhaul/r6-scoreboard.md; then the Lite look.
     */
    private void scoreboardStyles(ClientGameTestContext context, TestSingleplayerContext world) {
        var settings = mod().kernel().settings();
        context.computeOnClient(client -> {
            var hud = mod().hud();
            if (hud.runtime().widgets().contains(CLOCK)) {
                hud.layout().put(null, CLOCK, hud.runtime().defaultLayout(CLOCK).withHidden(true));
            }
            return null;
        });
        // Something busy behind the right edge: a hedge, a stone wall and bright wool above the horizon.
        List<String> scene = List.of(
                "execute at @p run fill ^-4 ^-1 ^7 ^-16 ^1 ^9 minecraft:oak_leaves",
                "execute at @p run fill ^-9 ^2 ^10 ^-18 ^5 ^11 minecraft:stone_bricks",
                "execute at @p run fill ^-13 ^6 ^12 ^-20 ^7 ^12 minecraft:yellow_wool",
                "execute at @p run fill ^-6 ^2 ^9 ^-8 ^3 ^9 minecraft:glowstone");
        for (String command : scene) {
            world.getServer().runCommand(command);
        }
        context.waitTicks(10);
        for (String style : java.util.Arrays.stream(BoardLook.values()).map(BoardLook::id).toList()) {
            long before = context.computeOnClient(client -> {
                settings.set(VanillaStyle.SCOREBOARD_STYLE, style);
                return VanillaStyle.frames(VanillaStyle.Area.SCOREBOARD);
            });
            context.waitTicks(5);
            check("scoreboard style " + style + " draws", VanillaStyle.frames(VanillaStyle.Area.SCOREBOARD) > before);
            context.takeScreenshot("sbu-r6-scoreboard-" + style);
        }
        context.computeOnClient(client -> {
            settings.reset(VanillaStyle.SCOREBOARD_STYLE);
            return null;
        });
        context.waitTicks(5);
        // The same board on the Lite look.
        context.computeOnClient(client -> {
            Looks.choose(settings, "lite");
            return null;
        });
        context.waitTicks(40);
        context.takeScreenshot("sbu-r6-scoreboard-lite-default");
        context.computeOnClient(client -> {
            Looks.choose(settings, "overhaul");
            mod().hud().layout().put(null, CLOCK, null);
            return null;
        });
        for (String command : scene) {
            world.getServer().runCommand(command.replaceAll("minecraft:[a-z_]+$", "minecraft:air"));
        }
        context.waitTicks(40);
    }

    /** Moves the real cursor to a GUI point and clicks the left button. */
    private void clickGui(ClientGameTestContext context, float x, float y) {
        double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(1);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private void setGuiScale(ClientGameTestContext context, int scale) {
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            client.resizeGui();
            if (scale > 0 && client.getWindow().getGuiScale() != scale) {
                client.getWindow().setGuiScale(scale); // above the window's normal maximum
            }
        });
        context.waitTicks(3);
    }

    /**
     * The settings screen through the real mouse (design-language.md 6.1 gate): the centre and
     * four inner edges of every control kind, a click on a row's label, a popup that swallows the
     * click outside it, a slider released outside its track, scrolling, switching areas, opening a
     * feature, search, and the 480 x 270, 640 x 360 and narrow layouts, with screenshots of each.
     */
    private void settingsScreen(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var settings = mod.kernel().settings();
        context.computeOnClient(client -> {
            GT_SETTINGS.forEach(settings::reset);
            settings.reset(Setting.toggle("gametest.controls.enabled", true));
            return null;
        });
        int scaleBefore = context.computeOnClient(client -> client.options.guiScale().get());
        setGuiScale(context, 1); // 1920 x 1080 gp: the wide sheet
        context.setScreen(() -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "gametest", gameTestModule()));
        context.waitTicks(10);
        report.add("settings sheet " + context.computeOnClient(client -> screen(client).page().sheetBounds())
                + ", preview " + context.computeOnClient(client -> screen(client).page().previewBounds()));
        check("settings opens on the named area", "gametest".equals(context.computeOnClient(client -> screen(client).page().area())));
        // The test area has no HUD card, so no preview window: the rows keep the width.
        check("an area without a HUD card has no preview window",
                context.computeOnClient(client -> screen(client).page().previewBounds().width()) == 0);
        context.takeScreenshot("sbu-gametest-settings-controls");

        // Toggle: its centre and edges each flip it, and nothing else.
        Rect toggle = context.computeOnClient(client -> named(client, Toggle.class, "Toggle").bounds());
        for (float[] p : gatePoints(toggle)) {
            Map<String, Object> before = context.computeOnClient(client -> values(mod));
            clickGui(context, p[0], p[1]);
            List<String> changed = diff(before, context.computeOnClient(client -> values(mod)));
            check("switch at " + p[0] + "," + p[1] + " flips only itself", changed.equals(List.of(GT_TOGGLE.id().value())));
        }
        // Its row's label is part of the target.
        Rect toggleRow = context.computeOnClient(client -> named(client, Toggle.class, "Toggle").parent().bounds());
        Map<String, Object> rowBefore = context.computeOnClient(client -> values(mod));
        clickGui(context, toggleRow.x() + 10, toggleRow.y() + 8);
        check("a click on the row's label flips its switch",
                diff(rowBefore, context.computeOnClient(client -> values(mod))).equals(List.of(GT_TOGGLE.id().value())));

        // Segmented choice: every segment at its centre and edges chooses itself.
        for (int i = 0; i < 3; i++) {
            final int seg = i;
            Rect r = context.computeOnClient(client -> ((Segmented) named(client, Segmented.class, "Choice")).segment(seg));
            for (float[] p : gatePoints(r)) {
                Map<String, Object> before = context.computeOnClient(client -> values(mod));
                clickGui(context, p[0], p[1]);
                Map<String, Object> after = context.computeOnClient(client -> values(mod));
                List<String> changed = diff(before, after);
                check("segment " + seg + " at " + p[0] + "," + p[1],
                        GT_CHOICE.choices().get(seg).equals(after.get(GT_CHOICE.id().value()))
                                && (changed.isEmpty() || changed.equals(List.of(GT_CHOICE.id().value()))));
            }
        }

        // Dropdown: opens at its centre and edges; Escape and a click outside close it, and the
        // click outside reaches nothing under it.
        Rect dropdown = context.computeOnClient(client -> named(client, Dropdown.class, "Size").bounds());
        for (float[] p : gatePoints(dropdown)) {
            clickGui(context, p[0], p[1]);
            check("dropdown opens at " + p[0] + "," + p[1],
                    context.computeOnClient(client -> screen(client).root().popup() instanceof Dropdown.Menu));
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);
            check("Escape closes the dropdown, not the screen", context.computeOnClient(client ->
                    screen(client) != null && screen(client).root().popup() == null));
        }
        clickGui(context, dropdown.centerX(), dropdown.centerY());
        Map<String, Object> beforeOutside = context.computeOnClient(client -> values(mod));
        clickGui(context, toggle.centerX(), toggle.centerY());
        check("a click outside the popup only closes it", context.computeOnClient(client ->
                screen(client).root().popup() == null) && diff(beforeOutside, context.computeOnClient(client -> values(mod))).isEmpty());
        clickGui(context, dropdown.centerX(), dropdown.centerY());
        context.takeScreenshot("sbu-gametest-settings-dropdown");
        Rect option = context.computeOnClient(client -> ((Dropdown.Menu) screen(client).root().popup()).option(3));
        Map<String, Object> beforeOption = context.computeOnClient(client -> values(mod));
        clickGui(context, option.centerX(), option.centerY());
        check("a dropdown option chooses itself", "l".equals(settings.get(GT_SIZE))
                && diff(beforeOption, context.computeOnClient(client -> values(mod))).equals(List.of(GT_SIZE.id().value())));

        // Slider: the ends and the middle of its track, and a drag released outside keeps its value.
        Rect track = context.computeOnClient(client -> ((Slider) named(client, Slider.class, "Amount")).track());
        clickGui(context, track.x() + 2, track.centerY());
        check("slider left end gives the minimum", settings.get(GT_AMOUNT) == 0);
        clickGui(context, track.right() - 2, track.y() + 2);
        check("slider right end gives the maximum", settings.get(GT_AMOUNT) == 100);
        clickGui(context, track.centerX(), track.bottom() - 2);
        long middle = settings.get(GT_AMOUNT);
        check("slider middle gives about half (" + middle + ")", middle >= 45 && middle <= 55);
        double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        context.getInput().setCursorPos((track.x() + 2) * scale, track.centerY() * scale);
        context.waitTicks(1);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        context.getInput().setCursorPos((track.right() + 60) * scale, (track.centerY() + 50) * scale);
        context.waitTicks(2);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        check("a slider released outside keeps the last value", settings.get(GT_AMOUNT) == 100);

        // Text field: a click focuses it; typing edits the setting.
        Rect field = context.computeOnClient(client -> named(client, TextField.class, "Name").bounds());
        clickGui(context, field.right() - 2, field.centerY());
        check("a click focuses the text field", context.computeOnClient(client ->
                screen(client).root().focused() == named(client, TextField.class, "Name")));
        context.getInput().pressKey(InputConstants.KEY_END);
        // SettingsScreen types from SDL key presses. A following character event must not type twice.
        context.getInput().pressKey(InputConstants.KEY_X);
        check("typing edits the text setting", "Hyperionx".equals(settings.get(GT_NAME)));
        context.getInput().typeChars("x");
        context.waitTicks(2);
        check("the character event does not duplicate the key", "Hyperionx".equals(settings.get(GT_NAME)));
        context.takeScreenshot("sbu-gametest-settings-edited");

        // Scrolling: one wheel notch down, then a switch that came into view flips only itself.
        Rect list = context.computeOnClient(client -> screen(client).page().list().bounds());
        float scrollStart = context.computeOnClient(client -> screen(client).page().list().scroll());
        context.getInput().setCursorPos(list.centerX() * scale, list.centerY() * scale);
        context.waitTicks(1);
        context.getInput().scroll(-1);
        context.waitTicks(3);
        float scrolled = context.computeOnClient(client -> screen(client).page().list().scroll()) - scrollStart;
        check("the wheel scrolls the list (" + scrolled + ")", scrolled > 0 && scrolled <= 64);
        float[] extra = context.computeOnClient(client -> {
            for (var c : screen(client).root().focusOrder()) {
                if (c instanceof Toggle t && t.label().startsWith("Extra") && t.bounds().y() >= list.y()
                        && t.bounds().bottom() <= list.bottom()) {
                    return new float[] {t.bounds().centerX(), t.bounds().centerY(), Float.parseFloat(t.label().substring(6))};
                }
            }
            return null;
        });
        check("a switch is visible after scrolling", extra != null);
        if (extra != null) {
            Map<String, Object> before = context.computeOnClient(client -> values(mod));
            clickGui(context, extra[0], extra[1]);
            check("after scrolling a click flips exactly that switch",
                    diff(before, context.computeOnClient(client -> values(mod)))
                            .equals(List.of("gametest.controls.extra_" + (int) extra[2])));
        }
        context.takeScreenshot("sbu-gametest-settings-scrolled");

        // Areas (round 7, level 1): a click on an area's heading opens it in place and closes the
        // one that was open; Appearance shows the preview card.
        Rect appearance = context.computeOnClient(client -> {
            var row = screen(client).page().areaRow("appearance");
            return row == null ? null : row.bounds();
        });
        check("the list has Appearance", appearance != null);
        if (appearance != null) {
            clickGui(context, appearance.x() + 30, appearance.centerY());
            context.waitTicks(8);
            check("a click on an area's heading opens it",
                    "appearance".equals(context.computeOnClient(client -> screen(client).page().area())));
            check("Appearance has a preview window from 640 gp wide (the first HUD card)",
                    context.computeOnClient(client -> screen(client).page().previewBounds().width()) == 150);
            context.takeScreenshot("sbu-gametest-settings-appearance-wide");
        }

        // Level 2 and 3: Dungeons lists its features; a feature row opens its settings under it,
        // and a second click closes them.
        Rect dungeons = context.computeOnClient(client -> {
            var row = screen(client).page().areaRow("dungeons");
            return row == null ? null : row.bounds();
        });
        if (dungeons != null) {
            clickGui(context, dungeons.x() + 30, dungeons.centerY());
            context.waitTicks(8);
            Rect firstRow = context.computeOnClient(client -> {
                var row = screen(client).page().featureRow("dungeons.score");
                return row == null ? null : row.bounds();
            });
            check("Dungeons lists Live score", firstRow != null);
            if (firstRow != null) {
                clickGui(context, firstRow.x() + 30, firstRow.y() + 8);
                context.waitTicks(8);
                check("a feature row opens its settings", "dungeons.score".equals(
                        context.computeOnClient(client -> screen(client).page().openFeature())));
                context.takeScreenshot("sbu-gametest-settings-feature");
                Rect again = context.computeOnClient(client -> screen(client).page().featureRow("dungeons.score").bounds());
                clickGui(context, again.x() + 30, again.y() + 8);
                context.waitTicks(8);
                check("a second click closes the feature's settings",
                        context.computeOnClient(client -> screen(client).page().openFeature()) == null);
            }
        }

        // Search: "/" focuses it, typing filters across areas, Escape clears it first.
        context.runOnClient(client -> screen(client).root().focus(null));
        context.getInput().pressKey(InputConstants.KEY_SLASH);
        context.waitFor(client -> screen(client) != null
                && screen(client).root().focused() == screen(client).page().searchField(), 20);
        for (int key : new int[] {InputConstants.KEY_A, InputConstants.KEY_C, InputConstants.KEY_C,
                InputConstants.KEY_E, InputConstants.KEY_N, InputConstants.KEY_T}) {
            context.getInput().pressKey(key);
        }
        context.waitTicks(3);
        check("typing / then words searches", "accent".equals(context.computeOnClient(client -> screen(client).page().query()))
                && !context.computeOnClient(client -> screen(client).page().rows().isEmpty()));
        context.takeScreenshot("sbu-gametest-settings-search");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        check("Escape clears the search and keeps the screen", context.computeOnClient(client ->
                screen(client) != null && screen(client).page().query().isEmpty()));

        // 480 x 270 (GUI scale 4 of the 1920 x 1080 window): the standard sheet without the
        // preview, at least 16 gp from the edges.
        // (The window is not resized: resizing the window in the game test loses the GPU device.)
        context.setScreen(() -> null);
        setGuiScale(context, 4);
        context.setScreen(() -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "appearance", gameTestModule()));
        context.waitTicks(10);
        check("at 480 x 270 the sheet keeps 16 gp margins and has no preview", context.computeOnClient(client -> {
            var page = screen(client).page();
            int gw = client.getWindow().getGuiScaledWidth();
            Rect sheet = page.sheetBounds();
            return sheet.x() >= 16 && sheet.right() <= gw - 16 && page.previewBounds().width() == 0 && !page.narrow();
        }));
        context.takeScreenshot("sbu-gametest-settings-scale4");
        // Narrow: below 420 gp the sheet keeps 8 gp margins and the same list (384 x 216, GUI scale 5
        // forced above the window's maximum, so the screen opens after the scale is set).
        context.setScreen(() -> null);
        setGuiScale(context, 5);
        context.setScreen(() -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "appearance", gameTestModule()));
        context.waitTicks(10);
        check("narrow screens use the narrow sheet", context.computeOnClient(client -> screen(client).page().narrow()));
        context.takeScreenshot("sbu-gametest-settings-narrow");
        Rect everyday = context.computeOnClient(client -> {
            var row = screen(client).page().areaRow("everyday");
            return row == null ? null : row.bounds();
        });
        check("the narrow list reaches the first area", everyday != null);
        if (everyday != null) {
            clickGui(context, everyday.x() + 30, everyday.centerY());
            context.waitTicks(8);
            String area = context.computeOnClient(client -> screen(client).page().area());
            check("a narrow click opens the area (" + area + ")", "everyday".equals(area));
        }

        context.setScreen(() -> null);
        setGuiScale(context, scaleBefore);
        context.computeOnClient(client -> {
            GT_SETTINGS.forEach(settings::reset);
            return null;
        });
    }

    /** Clicks one segment of the first segmented choice, through the real mouse. */
    private void clickSegment(ClientGameTestContext context, int index) {
        Rect r = context.computeOnClient(client -> firstOf(client, Segmented.class) instanceof Segmented s
                ? s.segment(index) : null);
        if (r == null) {
            check("settings screen has a segmented choice", false);
            return;
        }
        clickGui(context, r.centerX(), r.centerY());
        context.waitTicks(1);
    }

    private static io.github.maltenn.skyblockultimate.core.ui.widget.Component firstOf(net.minecraft.client.Minecraft client,
            Class<?> type) {
        if (client.gui.screen() instanceof io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen s) {
            for (var c : s.root().focusOrder()) {
                if (type.isInstance(c)) {
                    return c;
                }
            }
        }
        return null;
    }

    /** Clicks the first component of a type at a fraction of its width, through the real mouse. */
    private void clickCenter(ClientGameTestContext context, Class<?> type, float across) {
        double[] at = context.computeOnClient(client -> {
            var c = firstOf(client, type);
            if (c == null) {
                return null;
            }
            Rect b = c.bounds();
            double scale = client.getWindow().getGuiScale();
            return new double[] {(b.x() + b.width() * across) * scale, (b.y() + b.height() / 2) * scale};
        });
        if (at == null) {
            check("settings screen has a " + type.getSimpleName(), false);
            return;
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    /**
     * The title screen in our layout (design-language.md 9.1): the column, the hero button, Realms
     * and the splash hidden, our footer; then real clicks into Singleplayer's world list (a list
     * with a search field) and Options from the title screen (the backdrop over the panorama).
     */
    private void titleScreen(ClientGameTestContext context, SkyblockUltimateClient mod) {
        io.github.maltenn.skyblockultimate.platform.ui.HypixelJoinGameTest.run(context, this::check);
        context.setScreen(() -> new net.minecraft.client.gui.screens.TitleScreen(false));
        context.waitTicks(20);
        boolean restyled = context.computeOnClient(client -> VanillaMenus.restyledLayout(client.gui.screen()));
        check("title screen takes our layout", restyled);
        int[] column = context.computeOnClient(client -> {
            var single = widget(client.gui.screen(), "menu.singleplayer");
            var multi = widget(client.gui.screen(), "menu.multiplayer");
            var realms = widget(client.gui.screen(), "menu.online");
            return single == null || multi == null ? null : new int[] {single.getX(), single.getY(), single.getWidth(),
                    multi.getY(), realms == null || !realms.isVisible() ? 1 : 0};
        });
        check("title column: 200 wide, Multiplayer 24 below Singleplayer, Realms hidden", column != null
                && column[2] == 200 && column[3] == column[1] + 24 && column[4] == 1);
        context.takeScreenshot("sbu-menus-title");
        hover(context, "menu.options");
        context.takeScreenshot("sbu-menus-title-hover");
        check("buttons, labels and the title backdrop drew in our look", VanillaSkin.fired(VanillaSkin.Hook.BUTTON)
                && VanillaSkin.fired(VanillaSkin.Hook.LABEL) && VanillaSkin.fired(VanillaSkin.Hook.TITLE_SCREEN));

        clickWidget(context, "menu.singleplayer");
        context.waitTicks(10);
        String worlds = context.computeOnClient(client -> client.gui.screen() == null ? "none"
                : client.gui.screen().getClass().getSimpleName());
        report.add("after clicking Singleplayer: " + worlds);
        check("clicking Singleplayer opens the world list", !worlds.equals("TitleScreen") && !worlds.equals("none"));
        context.takeScreenshot("sbu-menus-worlds");
        context.setScreen(() -> new net.minecraft.client.gui.screens.TitleScreen(false));
        context.waitTicks(10);
        clickWidget(context, "menu.options");
        check("clicking Options on the title screen opens the options", context.computeOnClient(client ->
                client.gui.screen() instanceof net.minecraft.client.gui.screens.options.OptionsScreen));
        context.takeScreenshot("sbu-menus-options-title");
        check("the menu backdrop and list separators drew in our look", VanillaSkin.fired(VanillaSkin.Hook.BACKDROP));
        for (String design : List.of("row", "words")) {
            context.runOnClient(client -> mod.kernel().settings().override(Appearance.TITLE_BUTTONS, design));
            context.setScreen(() -> new net.minecraft.client.gui.screens.TitleScreen(false));
            context.waitTicks(15);
            String apart = context.computeOnClient(client -> titleProblem(client.gui.screen(), design));
            check("every title button stands on the screen by itself as " + design + ": " + apart, apart.isEmpty());
            context.takeScreenshot("sbu-menus-title-" + design);
            context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
            context.waitTicks(8);
            check("Tab reaches a button as " + design, context.computeOnClient(client ->
                    client.gui.screen().getFocused() instanceof net.minecraft.client.gui.components.AbstractWidget));
            context.takeScreenshot("sbu-menus-title-" + design + "-keyboard");
            clickWidget(context, "menu.options");
            check("clicking Options opens the options as " + design, context.computeOnClient(client ->
                    client.gui.screen() instanceof net.minecraft.client.gui.screens.options.OptionsScreen));
        }
        context.runOnClient(client -> mod.kernel().settings().clearOverride(Appearance.TITLE_BUTTONS));
        context.setScreen(() -> new net.minecraft.client.gui.screens.TitleScreen(false));
        context.waitTicks(5);
    }

    /** What is wrong with where the title screen's buttons stand, or "". */
    private static String titleProblem(net.minecraft.client.gui.screens.Screen screen, String design) {
        List<net.minecraft.client.gui.components.AbstractWidget> shown = new ArrayList<>();
        for (var child : screen.children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractWidget w && w.isVisible()) {
                shown.add(w);
            }
        }
        var single = widget(screen, "menu.singleplayer");
        var quit = widget(screen, "menu.quit");
        if (single == null || quit == null || (single.getY() == quit.getY()) != design.equals("row")) {
            return "not laid out as " + design;
        }
        for (var a : shown) {
            if (a.getX() < 0 || a.getY() < 0 || a.getRight() > screen.width || a.getBottom() > screen.height) {
                return a.getMessage().getString() + " is off the screen";
            }
            for (var b : shown) {
                if (a != b && a.getX() < b.getRight() && b.getX() < a.getRight() && a.getY() < b.getBottom() && b.getY() < a.getBottom()) {
                    return a.getMessage().getString() + " lies on " + b.getMessage().getString();
                }
            }
        }
        return "";
    }

    private void guideLine(ClientGameTestContext context, SkyblockUltimateClient mod) {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        String clipboard = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
        var active = io.github.maltenn.skyblockultimate.api.value.ValueKey.of("world.guide_line_active", Boolean.class);
        // This is about the straight line, and the test world stands where the Hub has ready-made paths.
        var mapped = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("world.walked_paths.mapped", true);
        boolean before = context.computeOnClient(c -> mod.kernel().settings().get(mapped));
        context.runOnClient(c -> mod.kernel().settings().set(mapped, false));
        try {
            var expected = context.computeOnClient(c -> {
                mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                        "gametest", "SKYBLOCK", null, "hub", "Hub"));
                var block = c.player.blockPosition();
                c.getConnection().sendCommand("sbu line ~ ~ ~20");
                return new io.github.maltenn.skyblockultimate.api.world.Vec3(
                        block.getX() + .5, block.getY() + .5, block.getZ() + 20.5);
            });
            context.waitTicks(4);
            check("guide line targets the block 20 south", context.computeOnClient(c ->
                    mod.session().values().get(active).orElse(false) && mod.services().worldShapes().shapes().stream()
                            .anyMatch(s -> s instanceof Shape.Guide line && line.to().equals(expected))));
            context.runOnClient(c -> {
                c.keyboardHandler.setClipboard("x: 10, y: 70, z: 10");
                c.getConnection().sendCommand("sbu line clipboard");
            });
            context.waitTicks(4);
            var pasted = new io.github.maltenn.skyblockultimate.api.world.Vec3(10.5, 70.5, 10.5);
            check("clipboard replaces the guide line", context.computeOnClient(c -> {
                var shapes = mod.services().worldShapes().shapes();
                return shapes.stream().anyMatch(s -> s instanceof Shape.Guide line && line.to().equals(pasted))
                        && shapes.stream().noneMatch(s -> s instanceof Shape.Guide line && line.to().equals(expected));
            }));
            context.runOnClient(c -> c.getConnection().sendCommand("sbu line off"));
            context.waitTicks(4);
            check("line off removes guidance", context.computeOnClient(c ->
                    !mod.session().values().get(active).orElse(true) && mod.services().worldShapes().shapes().stream()
                            .noneMatch(s -> s instanceof Shape.Guide line && line.to().equals(pasted))));
        } finally {
            context.runOnClient(c -> {
                c.keyboardHandler.setClipboard(clipboard);
                if (mod.session().values().get(active).orElse(false)) c.getConnection().sendCommand("sbu line off");
                mod.kernel().settings().set(mapped, before);
                mod.session().accept(previous);
            });
        }
    }

    /**
     * The pause menu (9.2) and the options screens (9.3) in a world: the left column, a hover, real
     * clicks on More (expanding in place and back), Options, Video settings (sliders, cycle buttons,
     * the list and its scroll bar), Mod settings and Back to game, the layout at GUI scale 3, and
     * the Game menus switch turned off (the game's own pause menu).
     */
    private void waypointTransfer(ClientGameTestContext context, SkyblockUltimateClient mod) {
        context.runOnClient(client -> {
            var keyboard = client.keyboardHandler;
            String previous = keyboard.getClipboard();
            var store = mod.services().waypoints();
            var before = store.savedOn("hub");
            var islands = new IslandNames(mod.data().data().islands());
            var points = List.of(new Point("1", 512, 70, 488, 0xff123456), new Point("2", -130, 64, -45, 0xff456789));
            var route = new Group("Test vein", Optional.of("hub"), true, points);
            var connection = client.player.connection;
            try {
                keyboard.setClipboard(WaypointCodec.write(WaypointFormat.SKYTILS, List.of(route), islands));
                connection.sendCommand("sbu waypoint import");
                check("preview leaves saved waypoints alone", before.equals(store.savedOn("hub")));
                connection.sendCommand("sbu waypoint import confirm");
                var saved = store.savedOn("hub");
                for (Point p : points) {
                    check("Skytils stop " + p.name(), saved.contains(
                            new Waypoint("Test vein " + p.name(), p.x(), p.y(), p.z(), p.argb())));
                }
                connection.sendCommand("sbu waypoint export coleweight Test vein @hub");
                var read = WaypointCodec.read(keyboard.getClipboard(), Optional.empty(), islands);
                check("Coleweight clipboard keeps both stops", read instanceof WaypointCodec.Read.Ok ok
                        && ok.formatLabel().equals("coleweight") && ok.groups().size() == 1
                        && ok.groups().getFirst().points().equals(points));
                connection.sendCommand("sbu waypoint import coleweight");
                connection.sendCommand("sbu waypoint import cancel");
                keyboard.setClipboard(WaypointCodec.write(WaypointFormat.SKYTILS, List.of(route), islands));
                connection.sendCommand("sbu waypoint import skytils");
                keyboard.setClipboard("not waypoints");
                connection.sendCommand("sbu waypoint import");
                try {
                    mod.waypointImport.confirm(System.currentTimeMillis());
                    check("failed paste clears the pending import", false);
                } catch (IllegalArgumentException expected) {
                    check("failed paste clears the pending import", "no import waiting".equals(expected.getMessage()));
                }
                check("bad clipboard leaves waypoints alone", saved.equals(store.savedOn("hub")));
            } finally {
                mod.waypointImport.cancel();
                for (Point p : points) store.remove("hub", "Test vein " + p.name());
                keyboard.setClipboard(previous);
            }
        });
    }

    /** In a dungeon the first click on Disconnect only asks. */
    private void leaveConfirm(ClientGameTestContext context, SkyblockUltimateClient mod) {
        context.runOnClient(client -> {
            mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "SKYBLOCK", null, "dungeon", "Dungeon"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(15);
        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(10);
        String stake = context.computeOnClient(client -> mod.session().context() + ", at stake: " + mod.session().values()
                .get(io.github.maltenn.skyblockultimate.features.everyday.LeaveConfirm.STAKE).orElse("nothing"));
        check("a dungeon run is at stake " + stake, stake.endsWith("dungeon run"));
        // Clicking without a question would leave the world and end every later test.
        if (!stake.endsWith("dungeon run")) return;
        clickWidget(context, "menu.returnToMenu");
        context.waitTicks(2);
        check("Disconnect asks first in a dungeon", context.computeOnClient(client -> client.level != null
                && client.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen screen
                && screen.children().stream().anyMatch(w -> w instanceof net.minecraft.client.gui.components.AbstractWidget button
                        && button.getMessage().getString().equals("Leave the dungeon run?"))));
        context.takeScreenshot("sbu-menus-pause-leave");
        context.setScreen(() -> null);
        context.runOnClient(client -> {
            mod.session().accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.Location(
                    "gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
    }

    private void pauseMenu(ClientGameTestContext context, SkyblockUltimateClient mod) {
        leaveConfirm(context, mod);
        var settings = mod.kernel().settings();
        VanillaMenus.collapse();
        // The name plate with each level display (round 9), as on SkyBlock.
        var display = io.github.maltenn.skyblockultimate.platform.ui.LevelPlate.DISPLAY;
        for (String way : List.of("blocks", "bar", "banner", "number")) {
            context.runOnClient(client -> {
                io.github.maltenn.skyblockultimate.platform.ui.LevelPlate.preview(new long[] {246, 64});
                settings.set(display, way);
            });
            context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
            context.waitTicks(10);
            context.takeScreenshot("sbu-menus-pause-level-" + way);
            context.setScreen(() -> null);
            context.waitTicks(2);
        }
        context.runOnClient(client -> {
            io.github.maltenn.skyblockultimate.platform.ui.LevelPlate.preview(null);
            settings.reset(display);
        });
        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(10);
        int[] back = context.computeOnClient(client -> {
            var w = widget(client.gui.screen(), "menu.returnToGame");
            return w == null ? null : new int[] {w.getX(), w.getWidth()};
        });
        int expected = context.computeOnClient(client -> (client.gui.screen().width - 160 - 14 - 200) / 2);
        check("pause column and the player's card stand in the middle", back != null && back[0] == expected && back[1] == 160);
        check("pause menu shows four buttons and More", context.computeOnClient(client -> {
            var screen = client.gui.screen();
            return VanillaMenus.moreButton(screen) != null && VanillaMenus.settingsButton(screen) != null
                    && VanillaMenus.moreItems(screen).stream().noneMatch(w -> w.isVisible());
        }));
        context.takeScreenshot("sbu-menus-pause");
        hover(context, "menu.options");
        context.takeScreenshot("sbu-menus-pause-hover");

        clickMore(context);
        boolean open = context.computeOnClient(client -> !VanillaMenus.moreItems(client.gui.screen()).isEmpty()
                && VanillaMenus.moreItems(client.gui.screen()).stream().allMatch(w -> w.isVisible()));
        report.add("More shows: " + context.computeOnClient(client -> VanillaMenus.moreItems(client.gui.screen()).stream()
                .map(w -> w.getMessage().getString()).toList()));
        check("clicking More shows every other action", open);
        context.takeScreenshot("sbu-menus-pause-more");
        clickWidget(context, "gui.stats");
        check("an action under More opens its screen", context.computeOnClient(client ->
                client.gui.screen() instanceof net.minecraft.client.gui.screens.achievement.StatsScreen));
        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(5);
        clickMore(context);
        check("clicking More again hides them", context.computeOnClient(client ->
                VanillaMenus.moreItems(client.gui.screen()).stream().noneMatch(w -> w.isVisible())));

        clickWidget(context, "menu.options");
        check("clicking Options opens the options", context.computeOnClient(client ->
                client.gui.screen() instanceof net.minecraft.client.gui.screens.options.OptionsScreen));
        context.takeScreenshot("sbu-menus-options");
        clickWidget(context, "options.video");
        context.waitTicks(5);
        context.takeScreenshot("sbu-menus-video");
        check("sliders, the list and the scroll bar drew in our look", VanillaSkin.fired(VanillaSkin.Hook.SLIDER)
                && VanillaSkin.fired(VanillaSkin.Hook.LIST) && VanillaSkin.fired(VanillaSkin.Hook.SEPARATOR));
        context.setScreen(() -> new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(null,
                net.minecraft.client.Minecraft.getInstance().options));
        context.waitTicks(5);
        context.takeScreenshot("sbu-menus-keybinds");
        check("list headers and key names drew in Oxanium", VanillaSkin.fired(VanillaSkin.Hook.LIST_TEXT));

        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(5);
        clickWidget(context, "skyblockultimate.menu.mod_settings");
        context.waitTicks(5);
        check("clicking Mod settings opens our settings", context.computeOnClient(client ->
                client.gui.screen() instanceof io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen));

        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(5);
        clickWidget(context, "menu.returnToGame");
        check("clicking Back to game closes the menu", context.computeOnClient(client -> client.gui.screen() == null));

        int before = context.computeOnClient(client -> client.options.guiScale().get());
        context.runOnClient(client -> {
            client.options.guiScale().set(3);
            client.resizeGui();
            if (client.getWindow().getGuiScale() != 3) {
                client.getWindow().setGuiScale(3);
            }
        });
        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(5);
        context.takeScreenshot("sbu-menus-pause-scale3");
        clickMore(context);
        context.takeScreenshot("sbu-menus-pause-more-scale3");
        clickMore(context);
        context.setScreen(() -> null);
        context.runOnClient(client -> {
            client.options.guiScale().set(before);
            client.resizeGui();
        });
        context.waitTicks(3);

        context.computeOnClient(client -> {
            settings.set(Appearance.SURFACE_PAUSE, false);
            return null;
        });
        context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
        context.waitTicks(5);
        check("Pause menu off keeps the game's pause menu", context.computeOnClient(client ->
                !VanillaMenus.restyledLayout(client.gui.screen()) && VanillaMenus.moreButton(client.gui.screen()) == null));
        context.takeScreenshot("sbu-menus-pause-off");
        context.setScreen(() -> null);
        context.computeOnClient(client -> {
            settings.reset(Appearance.SURFACE_PAUSE);
            return null;
        });
        context.waitTicks(3);
        report.add("game menus: " + context.computeOnClient(client -> VanillaSkin.status()));
        for (VanillaSkin.Hook hook : VanillaSkin.Hook.values()) {
            check("menu hook " + hook + " never failed", !VanillaSkin.failed(hook));
        }
    }

    private static net.minecraft.client.gui.components.AbstractWidget widget(net.minecraft.client.gui.screens.Screen screen,
            String key) {
        if (screen == null) {
            return null;
        }
        for (var w : net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen)) {
            if (w.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().equals(key) && w.isVisible()) {
                return w;
            }
        }
        // Widgets inside lists (the options screens' buttons sit in a list).
        return nested(screen, key, 0);
    }

    private static net.minecraft.client.gui.components.AbstractWidget nested(
            net.minecraft.client.gui.components.events.ContainerEventHandler holder, String key, int depth) {
        if (depth > 4) {
            return null;
        }
        for (net.minecraft.client.gui.components.events.GuiEventListener c : holder.children()) {
            if (c instanceof net.minecraft.client.gui.components.AbstractWidget w && w.isVisible()
                    && w.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().equals(key)) {
                return w;
            }
            if (c instanceof net.minecraft.client.gui.components.events.ContainerEventHandler inner) {
                var found = nested(inner, key, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private double[] centre(ClientGameTestContext context, String key) {
        return context.computeOnClient(client -> {
            var w = widget(client.gui.screen(), key);
            if (w == null) {
                return null;
            }
            double scale = client.getWindow().getGuiScale();
            return new double[] {(w.getX() + w.getWidth() / 2.0) * scale, (w.getY() + w.getHeight() / 2.0) * scale};
        });
    }

    private void hover(ClientGameTestContext context, String key) {
        double[] at = centre(context, key);
        if (at != null) {
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(8);
        }
    }

    /** Clicks the visible widget labelled by this text key with the real mouse. */
    private void clickWidget(ClientGameTestContext context, String key) {
        double[] at = centre(context, key);
        if (at == null) {
            check("a button " + key + " is on screen", false);
            return;
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    private void clickMore(ClientGameTestContext context) {
        double[] at = context.computeOnClient(client -> {
            var w = VanillaMenus.moreButton(client.gui.screen());
            if (w == null) {
                return null;
            }
            double scale = client.getWindow().getGuiScale();
            return new double[] {(w.getX() + w.getWidth() / 2.0) * scale, (w.getY() + w.getHeight() / 2.0) * scale};
        });
        if (at == null) {
            check("the pause menu has More", false);
            return;
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    private void check(String name, boolean ok) {
        report.add((ok ? "PASS " : "FAIL ") + name);
        // Also to the log, so a run that ends early still shows how far it got.
        LOG.info("{} {}", ok ? "PASS" : "FAIL", name);
        if (!ok) {
            failures.add(name);
        }
    }

    private void write() {
        if (IrisProbe.wanted()) {
            var iris = IrisProbe.install();
            check("the shader pack drew shadows in this run", iris.isPresent() && iris.get().passes() > 0);
            iris.ifPresent(probe -> report.add("SHADERS " + probe.summary()));
            IrisProbe.warnings().forEach(line -> report.add("SHADERS log: " + line));
        }
        report.add("skins: " + StandInSkins.status());
        Path file = FabricLoader.getInstance().getGameDir().resolve("sbu-gametest.txt");
        List<String> lines = new ArrayList<>();
        lines.add(failures.isEmpty() ? "PASS" : "FAIL " + failures.size());
        lines.addAll(report);
        try {
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            report.add("could not write " + file + ": " + e);
        }
    }

    private static SkyblockUltimateClient mod() {
        return FabricLoader.getInstance().getEntrypointContainers("client", ClientModInitializer.class).stream()
                .map(EntrypointContainer::getEntrypoint)
                .filter(SkyblockUltimateClient.class::isInstance)
                .map(SkyblockUltimateClient.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Skyblock Ultimate's client entrypoint is not loaded"));
    }
}
