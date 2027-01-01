package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.platform.chat.OwnChat;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.item.InventoryShifted;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.alert.NarratorState;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import io.github.maltenn.skyblockultimate.api.time.PcClock;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.overlap.DoubledFeatures;
import io.github.maltenn.skyblockultimate.core.overlap.Overlaps;
import io.github.maltenn.skyblockultimate.core.pack.FeaturedPack;
import io.github.maltenn.skyblockultimate.core.pack.Packs;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.StandardServices;
import io.github.maltenn.skyblockultimate.core.data.BundledData;
import io.github.maltenn.skyblockultimate.core.data.DataRepoClient;
import io.github.maltenn.skyblockultimate.core.data.DataService;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.data.HttpDataFetcher;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchApplier;
import io.github.maltenn.skyblockultimate.core.data.ModVersion;
import io.github.maltenn.skyblockultimate.core.data.RemoteDirectives;
import io.github.maltenn.skyblockultimate.core.data.ServerTime;
import io.github.maltenn.skyblockultimate.core.data.SignatureVerifier;
import io.github.maltenn.skyblockultimate.core.diagnostics.RecentProblems;
import io.github.maltenn.skyblockultimate.core.election.ElectionService;
import io.github.maltenn.skyblockultimate.core.item.CatalogItemUpgrades;
import io.github.maltenn.skyblockultimate.core.item.ItemAppearance;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalogService;
import io.github.maltenn.skyblockultimate.core.price.PriceService;
import io.github.maltenn.skyblockultimate.core.price.ValuationPolicy;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.update.UpdateNotifier;
import io.github.maltenn.skyblockultimate.core.world.MarkCatalog;
import io.github.maltenn.skyblockultimate.core.world.WaypointImport;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import io.github.maltenn.skyblockultimate.features.combat.Cocoons;
import io.github.maltenn.skyblockultimate.features.everyday.CakeCounter;
import io.github.maltenn.skyblockultimate.features.everyday.Advent;
import io.github.maltenn.skyblockultimate.features.everyday.Cakes;
import io.github.maltenn.skyblockultimate.features.everyday.PartyPanel;
import io.github.maltenn.skyblockultimate.features.everyday.QuickNav;
import io.github.maltenn.skyblockultimate.features.everyday.Bingo;
import io.github.maltenn.skyblockultimate.features.everyday.Raffle;
import io.github.maltenn.skyblockultimate.features.combat.KuudraProfit;
import io.github.maltenn.skyblockultimate.features.foraging.ShardGoals;
import io.github.maltenn.skyblockultimate.features.items.BazaarKey;
import io.github.maltenn.skyblockultimate.features.items.SackKey;
import io.github.maltenn.skyblockultimate.features.items.CompactRecipe;
import io.github.maltenn.skyblockultimate.features.items.RecipeBook;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.platform.capture.SidebarLinesHook;
import io.github.maltenn.skyblockultimate.platform.capture.ShownItemHook;
import io.github.maltenn.skyblockultimate.platform.capture.GlossaryHook;
import io.github.maltenn.skyblockultimate.platform.capture.TextRewriteHook;
import io.github.maltenn.skyblockultimate.platform.capture.GameCapture;
import io.github.maltenn.skyblockultimate.platform.capture.HypixelModApiCapture;
import io.github.maltenn.skyblockultimate.platform.capture.NetworkCapture;
import io.github.maltenn.skyblockultimate.platform.capture.NetworkHooks;
import io.github.maltenn.skyblockultimate.platform.capture.PartyClient;
import io.github.maltenn.skyblockultimate.platform.capture.PromptHook;
import io.github.maltenn.skyblockultimate.platform.chat.AliasHost;
import io.github.maltenn.skyblockultimate.platform.chat.CommandOfferKeys;
import io.github.maltenn.skyblockultimate.platform.chat.ChatCopy;
import io.github.maltenn.skyblockultimate.platform.chat.ChatHistory;
import io.github.maltenn.skyblockultimate.platform.chat.ChatPeekHook;
import io.github.maltenn.skyblockultimate.platform.chat.ChatMotionHook;
import io.github.maltenn.skyblockultimate.platform.chat.CommandCompletion;
import io.github.maltenn.skyblockultimate.platform.chat.HelpKey;
import io.github.maltenn.skyblockultimate.platform.chat.PromptAnswerKeys;
import io.github.maltenn.skyblockultimate.platform.chat.ShareKeys;
import io.github.maltenn.skyblockultimate.platform.chat.ShareOfferKey;
import io.github.maltenn.skyblockultimate.platform.chat.SuggestedWarpKey;
import io.github.maltenn.skyblockultimate.platform.chat.SignChoices;
import io.github.maltenn.skyblockultimate.platform.item.InventoryWatch;
import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.platform.item.ItemLookHook;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.item.CooldownShadeHook;
import io.github.maltenn.skyblockultimate.platform.render.HeadSizeHook;
import io.github.maltenn.skyblockultimate.platform.item.ItemKeys;
import io.github.maltenn.skyblockultimate.platform.item.MenuKeyHost;
import io.github.maltenn.skyblockultimate.platform.item.ItemViewKeys;
import io.github.maltenn.skyblockultimate.platform.item.MenuButtonsHost;
import io.github.maltenn.skyblockultimate.platform.item.MenuExtras;
import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import io.github.maltenn.skyblockultimate.platform.item.SmoothSwapHook;
import io.github.maltenn.skyblockultimate.platform.item.PriceSign;
import io.github.maltenn.skyblockultimate.platform.item.TooltipScrollHost;
import io.github.maltenn.skyblockultimate.platform.menu.CursorKeeper;
import io.github.maltenn.skyblockultimate.platform.radial.RadialHost;
import io.github.maltenn.skyblockultimate.platform.render.BlockLookHook;
import io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook;
import io.github.maltenn.skyblockultimate.platform.render.EntityLookHook;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.item.InventoryColumnHook;
import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import io.github.maltenn.skyblockultimate.platform.menu.SkyblockMenus;
import io.github.maltenn.skyblockultimate.platform.render.BodyFadeHook;
import io.github.maltenn.skyblockultimate.platform.render.DropSizeHook;
import io.github.maltenn.skyblockultimate.platform.render.BreakCrackHook;
import io.github.maltenn.skyblockultimate.platform.render.DropOutlineHook;
import io.github.maltenn.skyblockultimate.platform.render.GameWindowHook;
import io.github.maltenn.skyblockultimate.platform.render.HeldItemHook;
import io.github.maltenn.skyblockultimate.platform.render.HeldStillHook;
import io.github.maltenn.skyblockultimate.platform.render.HudFixHook;
import io.github.maltenn.skyblockultimate.platform.render.ShulkerLookHook;
import io.github.maltenn.skyblockultimate.platform.render.SteadyBlockHook;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import io.github.maltenn.skyblockultimate.platform.render.ZoomHook;
import io.github.maltenn.skyblockultimate.platform.render.SocialPlayersHook;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import io.github.maltenn.skyblockultimate.platform.ui.DoubledScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.WarpWipe;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.MomentLayer;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.KeysScreen;
import io.github.maltenn.skyblockultimate.platform.ui.LevelPlate;
import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.SoundPickerScreen;
import io.github.maltenn.skyblockultimate.platform.ui.PackDesk;
import io.github.maltenn.skyblockultimate.platform.ui.PackScreen;
import io.github.maltenn.skyblockultimate.platform.ui.PageScreen;
import io.github.maltenn.skyblockultimate.platform.ui.PicturesScreen;
import io.github.maltenn.skyblockultimate.platform.ui.ReleasesScreen;
import io.github.maltenn.skyblockultimate.platform.ui.StudioScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Styles;
import io.github.maltenn.skyblockultimate.platform.ui.StylesScreen;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMenus;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin;
import io.github.maltenn.skyblockultimate.platform.ui.ChestCloser;
import io.github.maltenn.skyblockultimate.platform.ui.LeaveGuard;
import io.github.maltenn.skyblockultimate.platform.ui.ListScreen;
import io.github.maltenn.skyblockultimate.platform.ui.ActivityScreen;
import io.github.maltenn.skyblockultimate.platform.ui.MarksScreen;
import io.github.maltenn.skyblockultimate.platform.ui.RankedScreen;
import io.github.maltenn.skyblockultimate.platform.ui.WarpMapScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Words;
import io.github.maltenn.skyblockultimate.platform.ui.WelcomeScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.BossBarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.net.OnlineFeatures;
import io.github.maltenn.skyblockultimate.platform.net.OnlineHost;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StatBars;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.XpBarHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle;
import io.github.maltenn.skyblockultimate.platform.world.EntityCapture;
import io.github.maltenn.skyblockultimate.platform.world.LookCapture;
import io.github.maltenn.skyblockultimate.platform.world.FishingWatch;
import io.github.maltenn.skyblockultimate.platform.world.ReeledItemWatch;
import io.github.maltenn.skyblockultimate.platform.world.GroundItemWatch;
import io.github.maltenn.skyblockultimate.platform.world.BlockOutlineHook;
import io.github.maltenn.skyblockultimate.platform.world.FigureRenderer;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import io.github.maltenn.skyblockultimate.platform.render.ItemFlourishHook;
import io.github.maltenn.skyblockultimate.platform.render.ScreenEffectHook;
import io.github.maltenn.skyblockultimate.platform.render.CameraViewHook;
import io.github.maltenn.skyblockultimate.platform.render.TeleportHook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Starts the mod: builds the kernel with every module (ours and add-ons, through the
 * {@code skyblockultimate:modules} entrypoint), connects capture to the game session and drives
 * both once per client tick.
 */
public final class SkyblockUltimateClient implements ClientModInitializer {
    private final ClientDungeonMaps dungeonMaps = new ClientDungeonMaps();
    public static final String MOD_ID = "skyblockultimate";
    /** Fabric entrypoint through which built-in feature projects and add-ons hand in their modules. */
    public static final String MODULES_ENTRYPOINT = "skyblockultimate:modules";
    private static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    /** Where signed data releases are published (docs/data-repo.md). */
    static final String DATA_RELEASES = "https://github.com/Maltenn/SkyblockUltimate-Data/releases";
    /** Lowest BIN prices, computed every 15 minutes by the data repository's prices workflow. */
    static final String LOWEST_BIN = DATA_RELEASES + "/download/prices/lowest_bin.json";
    /** The inventory search feature ({@code features/items}); the platform draws its box. */
    static final Id SEARCH_FEATURE = Id.of("items.search");
    private static final Id SLOT_LOCK_FEATURE = Id.of("items.slot_lock");
    private static final Id HISTORY_FEATURE = Id.of("items.price_history");
    private static final Id WIKI_FEATURE = Id.of("items.wiki");
    /** Same definition as {@code InventorySearch.KEEP_SECONDS}. */
    static final Setting<Long> SEARCH_KEEP = Setting.wholeNumber("items.search.keep_seconds", 10, 0, 300);

    private final FactQueue queue = new FactQueue();
    private final GameCapture capture = new GameCapture(queue);
    private final NetworkCapture network = new NetworkCapture(queue, this::heartbeatsWanted);
    private Kernel kernel;
    private GameSession session;
    private FactRecorder recorder;
    private SettingsPersistence settingsFile;
    private HudHost hud;
    private GuideHost guide;
    private PlaytestHost playtest;
    private WalkHost walk;
    private NoteHost notes;
    private CaptureHost liveCapture;
    private NoticeHost notices;
    private StandardServices services;
    private PartyClient party;
    private KeyMapping hudEditorKey;
    private WaypointHost waypointHost;
    /** Held: every HUD card shows, with up to four rows (density first keeps the rest off the HUD). */
    private KeyMapping hudDetailsKey;
    private KeyMapping hudLayerKey;
    /** The NPC dialogue box (issue #179); its feature sits in the Appearance module. */
    private final io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost dialogue =
            new io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost(() -> hud,
                    () -> session != null && session.context().onSkyblock(),
                    () -> session == null ? Optional.empty() : session.context().island(),
                    () -> session.values());
    private CommandKeys commandKeys;
    private static final Id RADIAL_FEATURE = Id.of("everyday.radial");
    private RadialHost radial;
    final WaypointImport.Pending waypointImport = new WaypointImport.Pending();
    private EntityCapture entities;
    private LookCapture looks;
    private ClientVisibleBlocks visibleBlocks;
    private ReeledItemWatch reeledItems;
    private GroundItemWatch groundItems;
    private ClientGround ground;
    private boolean openHudEditor;
    private String hollowsDraft;
    private boolean openTour;
    private String styleCode;
    private int worldTicks;
    private String settingsQuery;
    private String collectionQuery;
    private String soundQuery;
    private Runnable openPage;
    private Packs packs;
    private ChatDispatcher chat;
    private DataService data;
    private UpdateNotifier notifier;
    private DoubledFeatures doubled;
    private ItemCatalogService items;
    private PriceService prices;
    private final ValuationPolicy valuation = new ValuationPolicy();
    private ValuePublisher<String> valuationValue;
    /** How far the PC clock is off, from the answers to our own downloads. */
    private final ServerTime serverTime = new ServerTime();
    private ValuePublisher<Long> clockValue;
    private ValuePublisher<String> narratorValue;
    private SprintKeyHost sprintKey;
    private int narratorTicks;
    private ElectionService election;
    /** Our own online backend: off unless the player switches it on, and without an address for now. */
    private OnlineHost online;
    private ItemHooks itemHooks;
    private MenuExtras menuExtras;
    private SignChoices signChoices;
    MenuButtonsHost menuButtons;
    private ItemKeys itemKeys;
    private ShareKeys shareKeys;
    private FeatureKeys featureKeys;
    private AddonKeys addonKeys;
    private static final Id SHARE_FEATURE = Id.of("everyday.share");
    private ShareOfferKey shareOffer;
    private PromptAnswerKeys promptAnswers;
    private HelpKey helpKey;
    private SuggestedWarpKey suggestedWarp;
    private CommandOfferKeys commandOffers;
    private FishingWatch fishingWatch;
    private final InventoryWatch inventoryWatch = new InventoryWatch();
    private ValuePublisher<SkyblockItem> heldItem;
    private SkyblockItem lastHeld;
    private ValuePublisher<SkyblockItem> quiverItem;
    private SkyblockItem lastQuiver;
    private final java.util.EnumMap<EquipmentSlot, ValuePublisher<SkyblockItem>> armor =
            new java.util.EnumMap<>(EquipmentSlot.class);
    private final java.util.EnumMap<EquipmentSlot, SkyblockItem> lastArmor =
            new java.util.EnumMap<>(EquipmentSlot.class);
    /** One background thread for file writes, so saves never stall a frame and never overlap. */
    private final ExecutorService io = background("Skyblock Ultimate IO");
    /** Downloads have their own thread: a slow or dead connection must never hold up a save. */
    private final ExecutorService downloads = background("Skyblock Ultimate downloads");

    private static ExecutorService background(String name) {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, name);
            thread.setDaemon(true);
            return thread;
        });
    }
    private int captureFailures;
    private final Map<String, Integer> tickFailures = new HashMap<>();
    private long tick;
    private boolean captureHooksApplied;
    private final RecentProblems recentProblems = new RecentProblems();
    private DiagnosticsSession diagnostics;

    RecentProblems recentProblems() {
        return recentProblems;
    }

    DiagnosticsSession diagnostics() {
        return diagnostics;
    }

    @Override
    public void onInitializeClient() {
        online = new OnlineHost(FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0"),
                problem -> LOG.warn("Skyblock Ultimate: {}", problem));
        // Fabric runs client entrypoints on the thread that becomes the client thread.
        kernel = new Kernel(loadModules(), this::reportFeatureError);
        settingsFile = new SettingsPersistence(kernel.settings(),
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("settings.json"),
                io, problem -> {
                    recentProblems.add("settings", "persistence", problem);
                    LOG.warn("Skyblock Ultimate: {}", problem);
                });
        Looks.underlay(kernel.settings());
        SettingsPersistence.LoadResult loaded = settingsFile.load();
        LOG.info("Skyblock Ultimate settings: {}", loaded);
        // Whoever has a settings file or a HUD of their own keeps what they see; only a new player starts on Everything.
        java.nio.file.Path hudFile = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve(HudHost.FILE_NAME);
        kernel.presets().begin(loaded == SettingsPersistence.LoadResult.FRESH && !java.nio.file.Files.exists(hudFile)
                && !java.nio.file.Files.exists(AtomicFiles.backupOf(hudFile)),
                problem -> LOG.warn("Skyblock Ultimate: {}", problem));
        kernel.services().register(io.github.maltenn.skyblockultimate.api.online.Cosmetics.class, online.backend());
        kernel.services().register(io.github.maltenn.skyblockultimate.api.online.PartyFinder.class, online.parties());
        chat = new ChatDispatcher(kernel.clientThread(), kernel.features());
        kernel.services().register(ChatPatterns.class, chat);
        session = new GameSession(kernel, chat);
        ChatStyle.setCatalog(session.patterns());
        ChatStyle.setContext(session::context);
        net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.COMMAND.register(ChatStyle::commandSent);
        ChatCopy.watchHook();
        CursorKeeper.register();
        ChatHistory.install(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io, session.patterns(), session.values());
        StatBars.setSource(session.patterns(), session::context);
        SkyblockMenus.install(session::context, () -> session.location().isPresent());
        ClientTickEvents.END_CLIENT_TICK.register(SkyblockMenus::tick);
        BossBarStyle.setCatalog(session.patterns());
        TabListStyle.setCatalog(session.patterns());
        dialogue.setCatalog(session.patterns());
        dialogue.setSkinMemory(new io.github.maltenn.skyblockultimate.core.dialogue.NpcSkinMemory(
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("npc-skins.json"), io,
                problem -> LOG.warn("Skyblock Ultimate: {}", problem)));
        dialogue.setHeard(new io.github.maltenn.skyblockultimate.core.dialogue.NpcHeard(
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("npc-heard.json"), io,
                problem -> LOG.warn("Skyblock Ultimate: {}", problem)));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(() -> {
                    ChatStyle.sessionEnded();
                    CommandCompletion.disconnect();
                    StatBars.reset();
                    services.hudLayer().cancel();
                }));
        // The HUD service must exist before features activate, since they add widgets to it.
        hud = new HudHost(kernel, session.values(), FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io,
                session::context);
        kernel.presets().setLayout(hud.layout());
        hud.register();
        ScreenEffectHook.register(hud);
        // Minecraft's own screens in our look (design-language.md 9.1 to 9.3), each hook optional.
        VanillaSkin.install(hud, kernel.settings());
        WarpWipe.install(hud, session);
        ClientTickEvents.END_CLIENT_TICK.register(client -> MenuSkin.tick());
        Styles.install(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io);
        MenuSounds.install(kernel.settings(), session.values());
        LevelPlate.setValues(session::values);
        XpBarHook.setValues(session::values);
        VanillaMenus.register(session::context, () -> requestSettings(""));
        LeaveGuard.register(session.values());
        guide = new GuideHost(session.patterns(), session.values(),
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io);
        guide.register(hud.runtime());
        notices = new NoticeHost(session.values(), FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io);
        notices.register(hud.runtime());
        // Clock, triggers, alerts, trackers and the player's own widgets and rules, before features start.
        services = new StandardServices(kernel, session.values(), hud.runtime(), Clock.systemUTC(),
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io,
                problem -> LOG.warn("Skyblock Ultimate: {}", problem));
        services.textRewrites().account(Minecraft.getInstance().getUser().getProfileId());
        services.account(Minecraft.getInstance().getUser().getProfileId());
        session.profileKeys(services::profileKey);
        session.profileMemory(services::profileId, services::profileId);
        // Some launchers and mods change the account while the game runs.
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register(
                (handler, sender, client) -> services.account(client.getUser().getProfileId()));
        hud.setParts(services.hudParts());
        MomentLayer.register(hud, services.moments());
        services.setOutput(new PlayerOutput());
        diagnostics = new DiagnosticsSession(this);
        SettingsScreen.installSounds(back -> Minecraft.getInstance().gui.setScreen(
                new SoundPickerScreen(hud, kernel.settings(), services.alerts(), "", back)));
        SettingsScreen.installRecent(back -> Minecraft.getInstance().gui.setScreen(new ListScreen(hud, PlayerLists.recent(this), back)));
        SettingsScreen.installMarks(back -> Minecraft.getInstance().gui.setScreen(marks(back)));
        SettingsScreen.installStudio(back -> Minecraft.getInstance().gui.setScreen(studio(null, back)));
        services.modCommands().installClipboard(() -> Minecraft.getInstance().keyboardHandler.getClipboard(),
                text -> Minecraft.getInstance().keyboardHandler.setClipboard(text));
        services.modCommands().help().names(id -> {
            String key = "skyblockultimate.feature." + id;
            String name = Words.of(key);
            return name.equals(key) ? id.value() : name;
        });
        packs = PackScreen.packs(kernel, hud, services.custom(), services.waypoints(),
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID));
        services.modCommands().add(Id.of("core.pack"), "pack", new io.github.maltenn.skyblockultimate.api.command.ModCommands.Command() {
            @Override
            public String run(String input) {
                requestPack(input);
                return "";
            }

            @Override
            public List<String> suggest(String typed) {
                return Stream.concat(FeaturedPack.WORDS.stream(), featured().stream().map(FeaturedPack::id)).toList();
            }
        });
        services.installListEditor(list -> {
            openPage = () -> Minecraft.getInstance().gui.setScreen(new ListScreen(hud, list, () -> null));
            return true;
        });
        services.installActivityMenu(() -> {
            openPage = () -> Minecraft.getInstance().gui.setScreen(new ActivityScreen(hud, services.doing(),
                    Islands.id(session.values().get(SkyblockValues.ISLAND).orElse(""))));
            return true;
        });
        services.installRankedPages(page -> {
            openPage = () -> RankedScreen.open(hud, page, command -> commandKeys.sender.send(command, "Page", ""));
            return true;
        });
        services.installWarpScreen(model -> {
            openPage = () -> WarpMapScreen.open(hud, model,
                    (word, ask) -> commandKeys.sender.send("warp " + word, "Warp screen", ask));
            return true;
        });
        kernel.services().register(Links.class, new PlatformLinks(""));
        kernel.services().register(io.github.maltenn.skyblockultimate.api.item.ClientMenus.class,
                new io.github.maltenn.skyblockultimate.platform.menu.ClientMenuHost(this::menuIcon, hud,
                        command -> commandKeys.sender.send(command, "Menu", "")));
        KeyMapping.Category keyCategory = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        ZoomHook.register(keyCategory);
        ChatPeekHook.register(keyCategory);
        hudEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.hud_editor",
                InputConstants.UNKNOWN.getValue(), keyCategory));
        hudDetailsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.hud_details",
                InputConstants.KEY_LALT, keyCategory));
        waypointHost = new WaypointHost(this, keyCategory);
        try {
            hudLayerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.hud_layer",
                    InputConstants.UNKNOWN.getValue(), keyCategory));
        } catch (LinkageError | RuntimeException unavailable) {
            hudLayerKey = null;
        }
        commandKeys = new CommandKeys(kernel.settings(), keyCategory, session.values(), services.alerts(),
                new CommandSend(kernel.settings(), () -> session.context().onHypixel(),
                        () -> session.values().get(Cocoons.RARE), line -> services.alerts().urgent(line, 2), LOG));
        ComboHook.install(commandKeys);
        SettingsScreen.installKeys(back -> Minecraft.getInstance().gui.setScreen(
                new KeysScreen(hud, commandKeys.book, commandKeys.game(), back)));
        SettingsScreen.installLists(new SettingsScreen.Lists() {
            @Override
            public boolean has(String setting) {
                return PlayerLists.of(setting, kernel).isPresent();
            }

            @Override
            public void open(String setting, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> back) {
                PlayerLists.of(setting, kernel).ifPresent(list ->
                        Minecraft.getInstance().gui.setScreen(new ListScreen(hud, list, back)));
            }
        });
        radial = new RadialHost(keyCategory, services.radialMenus(), commandKeys.sender, hud, kernel.settings(),
                () -> session.context().onSkyblock() && kernel.features().state(RADIAL_FEATURE) == FeatureState.ACTIVE,
                commandKeys::lookup);
        dialogue.register(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.dialogue_next",
                InputConstants.KEY_RETURN, keyCategory)));
        entities = new EntityCapture(queue, session.mobs(), hash -> items.catalog().itemForTexture(hash),
                stack -> itemHooks == null ? Optional.empty() : itemHooks.bridge().read(stack).map(SkyblockItem::id));
        looks = new LookCapture(queue, session.patterns(),
                stack -> itemHooks == null ? Optional.empty() : itemHooks.bridge().read(stack).map(SkyblockItem::id));
        fishingWatch = new FishingWatch(session.values(), session.patterns(), () -> session.context().onSkyblock());
        session.values().observe(SkyblockValues.PROFILE_ID, ignored -> inventoryWatch.refreshSnapshot());
        session.values().observe(SkyblockValues.PROFILE, ignored -> inventoryWatch.refreshSnapshot());
        BlockOutlineHook.install(services.blockOutlines(), hud.clock()::reducedMotion);
        new WorldShapeRenderer(services.worldShapes(), services.markerLooks(), () -> hud.runtime().theme(),
                // Also in Hypixel's lobbies, never in its other games. Features of SkyBlock are off there.
                () -> session.context().onSkyblock() || session.values().get(SkyblockValues.LOBBY).isPresent()).icons(hud.painter()::stack).still(hud.clock()::reducedMotion)
                .guides(() -> kernel.settings().get(Appearance.GUIDE_LINE), MenuSounds::trail).register();
        new FigureRenderer(services.figures(), () -> session.context().onSkyblock()).register();
        // Applying bundled data refreshes ALWAYS features synchronously. Their first
        // subscription must already reach the host, even before joining a world.
        MenuScaleHook.install(services.menuScale(), session.patterns());
        SmoothSwapHook.install(services.smoothSwaps(), session.patterns());
        services.setTooltipScroll(TooltipScrollHost.register(keyCategory, hud.clock()));
        startData();
        startItems();
        // Always: Reliable Recipe Viewer asks where our cards lie, and it is no viewer of our recipes.
        RecipeAccess.connect(this);
        if (!RecipeAccess.viewer().equals("none")) services.recipes().setAvailable(true);
        itemKeys = new ItemKeys(itemHooks.bridge(), () -> session.context().onSkyblock()
                && kernel.features().state(WIKI_FEATURE) == FeatureState.ACTIVE && !menuExtras.searchFocused(),
                () -> session.context().onSkyblock()
                && kernel.features().state(HISTORY_FEATURE) == FeatureState.ACTIVE && !menuExtras.searchFocused(),
                () -> session.context().onSkyblock() && kernel.features().state(RecipeBook.ID) == FeatureState.ACTIVE
                        && !menuExtras.searchFocused(),
                event -> {
                    kernel.events().post(event);
                    if (event.action().equals("recipe")) event.item().ifPresent(item -> {
                        String key = prices.priceKey(item);
                        String query = services.recipes().producing(key).isEmpty() ? "uses:" + key : key;
                        services.triggers().fire(RecipeBook.OPEN, java.util.Map.of("query", query));
                    });
                }, () -> session.context().onSkyblock()
                && kernel.features().state(SLOT_LOCK_FEATURE) == FeatureState.ACTIVE && !menuExtras.searchFocused(),
                kernel.events()::post, () -> session.context().onSkyblock()
                && kernel.features().state(BazaarKey.ID) == FeatureState.ACTIVE && !menuExtras.searchFocused(),
                this::openBazaar,
                () -> session.context().onSkyblock()
                && kernel.features().state(CompactRecipe.ID) == FeatureState.ACTIVE && !menuExtras.searchFocused(),
                this::openCompactRecipe);
        itemKeys.emptyRecipe(() -> {
            if (kernel.features().state(Id.of("items.crafting_helper")) != FeatureState.ACTIVE
                    || kernel.services().get(SkyblockState.class).menu()
                    .filter(menu -> menu.type().equals("craft_item")).isEmpty()) return false;
            services.triggers().fire(RecipeBook.OPEN, java.util.Map.of("query", "@craft"));
            return true;
        });
        itemKeys.pinning(() -> {
            if (!session.context().onSkyblock() || menuExtras.searchFocused()) return Optional.empty();
            if (kernel.features().state(Id.of("combat.kuudra_profit")) == FeatureState.ACTIVE
                    && kernel.services().get(SkyblockState.class).menu().filter(KuudraProfit::chestMenu).isPresent())
                return Optional.of(KuudraProfit.STAR);
            return kernel.features().state(Id.of("items.sack_pins")) == FeatureState.ACTIVE
                    ? Optional.of("pin") : Optional.empty();
        });
        itemKeys.buying(() -> session.context().onSkyblock()
                && kernel.features().state(Id.of("items.shopping_list")) == FeatureState.ACTIVE && !menuExtras.searchFocused());
        itemKeys.sack(() -> session.context().onSkyblock()
                && kernel.features().state(SackKey.ID) == FeatureState.ACTIVE && !menuExtras.searchFocused(), this::takeFromSack);
        itemKeys.shardGoals(() -> session.context().onSkyblock()
                && kernel.features().state(Id.of("foraging.shard_goals")) == FeatureState.ACTIVE && !menuExtras.searchFocused(),
                item -> ShardGoals.shard(item).isPresent());
        itemKeys.register(keyCategory);
        new MenuKeyHost(services.menuKeys(), () -> kernel.services().get(SkyblockState.class).menu(),
                menuExtras::searchFocused).register(keyCategory);
        var viewKeys = new ItemViewKeys(services.slotOverlays(), menuExtras::searchFocused);
        viewKeys.register(keyCategory);
        itemHooks.nameOnly(viewKeys::nameOnly);
        itemHooks.comparing(viewKeys::comparing);
        itemKeys.comparing(key -> session.context().onSkyblock()
                && kernel.features().state(Id.of("items.compare")) == FeatureState.ACTIVE && viewKeys.pins(key));
        CameraLock.install(services.cameraInput(), this, keyCategory);
        ToolKeyHook.install(services.toolKeys(), this, keyCategory);
        shareKeys = new ShareKeys(keyCategory);
        featureKeys = new FeatureKeys(keyCategory, id -> session.context().onSkyblock()
                && kernel.features().state(id) == FeatureState.ACTIVE, kernel.events()::post, id -> {
            // Elsewhere the press would change something the player cannot see.
            if (!session.context().onSkyblock()) return;
            var enabled = Setting.toggle(id.value() + ".enabled", false);
            kernel.settings().set(enabled, !kernel.settings().get(enabled));
            kernel.features().refresh();
        });
        addonKeys = new AddonKeys(keyCategory, id -> session.context().onSkyblock()
                && kernel.features().state(id) == FeatureState.ACTIVE, kernel.events()::post);
        shareOffer = new ShareOfferKey(keyCategory, services.shareOffers(), commandKeys.sender, services.alerts(),
                () -> session.context().onSkyblock() && kernel.features().state(SHARE_FEATURE) == FeatureState.ACTIVE,
                () -> hud.runtime().widgets().contains(SHARE_FEATURE) && hud.runtime().onScreen(SHARE_FEATURE));
        helpKey = new HelpKey(keyCategory, services.helpOffers(), commandKeys.sender, services.alerts(),
                () -> session.context().onSkyblock());
        suggestedWarp = new SuggestedWarpKey(keyCategory, session.values(), commandKeys.sender, services.alerts(),
                () -> session.context().onSkyblock());
        promptAnswers = new PromptAnswerKeys(keyCategory, services.promptKeys(), commandKeys.sender, services.alerts(),
                () -> session.context().onSkyblock(), dialogue);
        commandOffers = new CommandOfferKeys(keyCategory, services.commandOffers(), commandKeys.sender, services.alerts(),
                () -> session.context().onSkyblock(),
                card -> hud.runtime().widgets().contains(card) && hud.runtime().onScreen(card));
        PromptHook.install(services.promptKeys(), services.commandOffers());
        services.setPlayerPosition(new ClientPosition());
        services.setFooting(new ClientFooting());
        visibleBlocks = new ClientVisibleBlocks();
        services.setVisibleBlocks(visibleBlocks);
        reeledItems = new ReeledItemWatch(services.reeledItems(), itemHooks.bridge()::read);
        groundItems = new GroundItemWatch(services.groundItems(), itemHooks.bridge()::read);
        services.setDungeonMaps(dungeonMaps);
        WorldSignals signals = new WorldSignals(kernel, itemHooks.bridge(), () -> session.context().onSkyblock(),
                id -> session.mobs().attacked(id), session.minedBlocks());
        services.setParticles(signals);
        services.setSounds(signals.sounds());
        services.setBlockChanges(signals.blockChanges());
        ground = new ClientGround(services.ground(), signals::changesHeard);
        signals.setGround(ground);
        signals.setTerrain(new ClientTerrain(services.walkedPaths()));
        kernel.features().refresh();

        captureHooksApplied = CaptureHooks.Applied.class.isAssignableFrom(ClientPacketListener.class);
        CaptureHooks.installed(captureHooksApplied);
        if (!NetworkHooks.installed(NetworkHooks.CommonApplied.class.isAssignableFrom(ClientPacketListener.class),
                NetworkHooks.ListenerApplied.class.isAssignableFrom(ClientPacketListener.class))) {
            LOG.error("Skyblock Ultimate: connection timing hook missing, see /sbu status");
        }
        if (!captureHooksApplied) {
            LOG.error("Skyblock Ultimate: packet hooks did not apply; sidebar, tab list and menus are polled instead");
        }
        capture.register();
        DisplayMaskHook.install(services.displayMasks(), services.chatDisplay(), () -> session.context().onSkyblock());
        TextRewriteHook.install(services.textRewrites());
        GlossaryHook.install(services.glossaries(), viewKeys::original);
        ShownItemHook.install(services.tooltips(), () -> session.context().onSkyblock());
        SidebarLinesHook.install(services.sidebarLines(), new io.github.maltenn.skyblockultimate.domain.sidebar.SidebarParser(
                session.patterns()), () -> session.context().onSkyblock());
        new ChatFilterHook(services.chatFilter(), () -> session.context().onSkyblock(), capture).register();
        QuickNav.registerPatterns(session.patterns()::observed);
        PartyPanel.registerPatterns(session.patterns()::observed, session.patterns()::unverified);
        Bingo.registerPatterns(session.patterns()::observed, session.patterns()::unverified);
        Raffle.registerPatterns(session.patterns()::observed, session.patterns()::unverified);
        Cakes.registerPatterns(session.patterns()::observed, session.patterns()::unverified);
        CakeCounter.registerPatterns(session.patterns()::observed);
        Advent.registerPatterns(session.patterns()::observed);
        if (FabricLoader.getInstance().isModLoaded("hypixel-mod-api")) {
            party = new PartyClient(() -> session.context().onHypixel(), LOG);
            services.setParty(party);
            HypixelModApiCapture.register(queue, party);
        } else {
            LOG.error("Skyblock Ultimate: the Hypixel Mod API mod is missing; location detection is off");
        }

        recorder = new FactRecorder(FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("recordings"));
        playtest = new PlaytestHost(kernel, session.values(), FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io,
                recorder, () -> tick);
        playtest.register(hud.runtime(), keyCategory);
        walk = new WalkHost(kernel, session.values(), FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("walks"), io,
                FabricLoader.getInstance().getModContainer(MOD_ID).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0"));
        walk.register(hud.runtime());
        services.modCommands().add(Id.of("sbu.walk"), "walk", walk);
        liveCapture = new CaptureHost(this, FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("captures"));
        services.modCommands().add(Id.of("sbu.capture"), "capture", liveCapture);
        notes = new NoteHost(this, FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("notes"), io);
        notes.register(playtest::flag);
        playtest.onFlagOutside(notes::box);
        guide.onCaptured(playtest::captured);
        guide.quietWhile(playtest::running);
        ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            ChatStyle.clientStarted();
            // Before the launcher's style, which the player asked for later.
            packs.resume();
            Styles.takeRequest(kernel.settings());
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            stopping("open screen", () -> PageScreen.keepOpen(client.gui.screen()));
            stopping("screenshots", ScreenshotHook::close);
            // Each on its own: one that fails must not cost the player the others' data.
            stopping("playtest", playtest::shutdown);
            stopping("far terrain", FarTerrainHook::close);
            stopping("recording", recorder::shutdown);
            stopping("capture", liveCapture::shutdown);
            stopping("Discord status", () -> services.richPresence().shutdown());
            stopping("features", () -> kernel.features().shutdown());
            stopping("online features", online::shutdown);
            stopping("settings", settingsFile::flush);
            stopping("styles", () -> Styles.flush(kernel.settings()));
            stopping("HUD layout", hud::flush);
            stopping("saved data", services::flush);
            stopping("command history", CommandCompletion::flush);
            // The writer is a daemon thread: what it has not written when the game ends is lost.
            stopping("background saves", () -> io.submit(() -> { }).get(5, TimeUnit.SECONDS));
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
                dispatcher.register(SbuCommands.build(this)));
        UpdateCommand.register(notifier, kernel.services().get(Links.class), () -> openPage = () ->
                Minecraft.getInstance().gui.setScreen(new ReleasesScreen(hud, notifier, () -> null)));
        DoublesCommand.register(() -> openPage = () ->
                Minecraft.getInstance().gui.setScreen(new DoubledScreen(hud, doubled, () -> null)));
        PicturesCommand.register(newest -> openPage = () -> Minecraft.getInstance().gui.setScreen(
                new PicturesScreen(hud, kernel.settings().get(ClockFormat.STYLE), ImageClipboard.detect(), newest, () -> null)));
        DiagnosticsCommand.register(this);
        PrivacyCommand.register(online.privacy(FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("privacy"),
                OwnChat::mod, kernel.settings(), () -> {
                    OnlineFeatures.forget(kernel.settings());
                    kernel.features().refresh();
                }, kernel.features()::refresh));
        SelfTest.registerIfRequested(this);
        LOG.info("Skyblock Ultimate started with {} module(s)", kernel.modules().size());
    }

    private interface Stop {
        void run() throws Exception;
    }

    private static void stopping(String part, Stop step) {
        try {
            step.run();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception | LinkageError | AssertionError e) {
            LOG.error("Skyblock Ultimate could not finish its {} on exit", part, e);
        }
    }

    /**
     * Live game data (docs/data-repo.md): the copy in the jar, then the cached download, then a
     * signed release checked every 10 minutes on the IO thread. A failure here only means older
     * data; the mod runs without it.
     */
    private void startData() {
        try {
            String version = FabricLoader.getInstance().getModContainer(MOD_ID)
                    .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0");
            DataRepoClient client = new DataRepoClient(
                    new DataRepoClient.Config(URI.create(DATA_RELEASES),
                            FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("data"),
                            Boolean.getBoolean("sbu.data.allowUnsigned")),
                    new HttpDataFetcher(HttpDataFetcher.GITHUB_HOSTS, "SkyblockUltimate/" + version, serverTime),
                    SignatureVerifier.fromClasspath());
            data = new DataService(client, kernel.clientThread(), downloads, Clock.systemUTC(), ModVersion.installed(version),
                    DataService.DEFAULT_INTERVAL, this::applyDirectives);
            GameData bundled = BundledData.load();
            data.start(bundled);
            data.statusPart(notifier::status);
            LOG.info("Skyblock Ultimate data: {}", data.status());
        } catch (IOException | RuntimeException e) {
            data = null;
            LOG.error("Skyblock Ultimate: game data could not be loaded; running without it", e);
        }
    }

    /**
     * SkyBlock item appearances for item icons, from Hypixel's keyless item list: cached in
     * {@code .minecraft/skyblockultimate/items}, refreshed daily on the IO thread.
     */
    private void startItems() {
        String version = FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0");
        items = new ItemCatalogService(new HttpDataFetcher(ItemCatalogService.HOSTS, "SkyblockUltimate/" + version, serverTime),
                FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("items"), downloads, Clock.systemUTC(),
                ItemCatalogService.DEFAULT_INTERVAL);
        items.start();
        hud.painter().setItemCatalog(items);
        // Prices (docs/prices.md): Bazaar from Hypixel's keyless endpoint, NPC prices from the item
        // list, lowest BIN from the data repository. Downloads only while on SkyBlock.
        prices = new PriceService(new HttpDataFetcher(PriceService.HYPIXEL_HOSTS, "SkyblockUltimate/" + version, serverTime),
                Optional.of(new PriceService.Source(URI.create(LOWEST_BIN),
                        new HttpDataFetcher(HttpDataFetcher.GITHUB_HOSTS, "SkyblockUltimate/" + version, serverTime))),
                FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("prices"), downloads, Clock.systemUTC(),
                items::catalog, kernel.events()::post, valuation::current);
        valuationValue = session.values().publish(ValueKey.of("prices.valuation", String.class));
        valuationValue.set("market");
        clockValue = session.values().publish(PcClock.OFF_SECONDS);
        narratorValue = session.values().publish(NarratorState.MUTED);
        sprintKey = new SprintKeyHost(services.sprintKey(), session.values());
        services.registerPrices(kernel, prices);
        AliasHost.register(session, services.commandAliases());
        new CommandCompletion(kernel, session, items, prices, () -> data == null ? GameData.EMPTY : data.data(),
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io);
        kernel.services().register(ItemUpgrades.class, new CatalogItemUpgrades(items::catalog));
        election = new ElectionService(new HttpDataFetcher(PriceService.HYPIXEL_HOSTS, "SkyblockUltimate/" + version, serverTime),
                FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("election.json"),
                downloads, Clock.systemUTC(), kernel.events()::post);
        kernel.services().register(Election.class, election);
        itemHooks = new ItemHooks(services.tooltips(), services.slotOverlays(), hud, kernel.settings(),
                kernel.services().get(SkyblockState.class), () -> session.context().onSkyblock(),
                session.patterns()::compiled);
        itemHooks.register();
        CooldownShadeHook.install(services.cooldownShades(), itemHooks.bridge(), () -> session.context().onSkyblock());
        ItemLookHook.install(
                services.itemLooks(), itemHooks.bridge(), items::catalog,
                () -> session.values().get(DisplayMasks.STREAMER).orElse(false),
                hud.clock()::reducedMotion);
        hud.painter().setSeenSkins(itemHooks.bridge().skins());
        services.setWornLooks(new io.github.maltenn.skyblockultimate.api.item.WornLooks() {
            @Override public boolean available() { return true; }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.ui.WornPiece.Look> menuSlot(int slot, String skyblockId) {
                var player = Minecraft.getInstance().player;
                if (player == null || slot < 0 || slot >= player.containerMenu.slots.size()) return Optional.empty();
                var from = player.containerMenu.getSlot(slot);
                if (from.container instanceof net.minecraft.world.entity.player.Inventory) return Optional.empty();
                return itemHooks.bridge().read(from.getItem()).filter(item -> item.id().equals(skyblockId))
                        .map(item -> MinecraftPainter.look(from.getItem()));
            }
        });
        services.setInventory(match -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return false;
            try {
                for (int i = 0; i < 36; i++) {
                    if (itemHooks.bridge().read(player.getInventory().getItem(i)).filter(match).isPresent()) return true;
                }
            } catch (RuntimeException | LinkageError e) {
                if (captureFailures++ < 3) LOG.warn("Inventory query unavailable", e);
            }
            return false;
        });
        // Our look on the inventory, chests and SkyBlock menus (design-language.md 9.4 and 9.5).
        ContainerStyle.install(hud, kernel,
                kernel.services().get(SkyblockState.class), () -> session.context().onSkyblock(),
                () -> data == null ? List.of() : data.data().menus(), itemHooks.bridge());
        // After the slot overlays, so the search fades out decorated slots too.
        menuButtons = new MenuButtonsHost(services.menuButtons(),
                commandKeys.sender, () -> session.context().onSkyblock());
        InventoryColumnHook.install(services.inventoryColumn(), hud);
        menuExtras = new MenuExtras(services.menuSearch(), menuButtons, itemHooks.bridge(), services.menuPanels(), kernel.services().get(SkyblockState.class),
                () -> session.context().onSkyblock(),
                () -> kernel.features().state(SEARCH_FEATURE) == FeatureState.ACTIVE,
                () -> kernel.settings().get(SEARCH_KEEP), () -> Optional.ofNullable(prices), hud);
        menuExtras.register();
        ChestCloser.register(session.values(), menuExtras::searchFocused);
        itemHooks.extras(menuExtras);
        new PriceSign(services.signSuggestions(), () -> session.context().onSkyblock(),
                () -> hud.runtime().theme().color(Tone.ACCENT.text())).register();
        new io.github.maltenn.skyblockultimate.platform.chat.InputHints(services.textInputs(),
                tone -> hud.runtime().theme().color(tone.text())).register();
        signChoices = new SignChoices(services.textInputs(), hud);
        signChoices.register();
        ItemGuardHook.install(services.itemGuard(), itemHooks.bridge(), session,
                (owner, text) -> services.alerts().forFeature(owner).chat(text));
        NameTagTextHook.install(services.nameTagText(), () -> session.context().onSkyblock());
        EntityLookHook.install(services.renderLimits());
        RenderLimitHook.install(services.renderLimits(),
                () -> session.context().onSkyblock());
        UnseenWork.install(services.renderLimits(), () -> session.context().onSkyblock());
        ZoomHook.install(services.cameraZoom(), () -> session.context().onSkyblock());
        HudFixHook.install(services.hudFixes());
        CameraViewHook.install(services.cameraViews(), () -> session.context().onSkyblock());
        FarTerrainHook.install(services.farTerrain(), session::location,
                () -> session.values().get(SkyblockValues.ALPHA).orElse(false), () -> session.context().onSkyblock(),
                FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("terrain"));
        TeleportHook.install(services.cameraGlides(), itemHooks.bridge(), () -> session.context().onSkyblock());
        SocialPlayersHook.install(services.socialPlayers(), () -> session.context().onSkyblock());
        ScreenshotHook.install(services.screenshots());
        ChatPeekHook.install(services.chatPeek(), () -> session.context().onSkyblock());
        ChatMotionHook.install(services.chatMotion());
    }

    /** Applies the kill switch and pattern overrides; only ever switches things off or corrects them. */
    private void applyDirectives(RemoteDirectives directives) {
        List<FeatureDescriptor> features = kernel.modules().stream().flatMap(m -> m.features().stream()).toList();
        int killed = KillSwitchApplier.apply(directives, features, new SettingsFeatureToggles(kernel.settings()));
        // One call for chat and the game-state readers (sidebar, tab list, menus, profile).
        services.setWayFixes(directives.ways());
        var rejected = session.setPatternOverrides(directives.patternOverrides(), directives.patternKillTest());
        ChatStyle.patternsChanged();
        ChatHistory.patternsChanged();
        rejected.forEach((key, reason) -> LOG.warn("Skyblock Ultimate: pattern override {} rejected: {}", key, reason));
        directives.notices().forEach(n -> LOG.info("Skyblock Ultimate notice ({}): {}: {}", n.severity(), n.title(), n.text()));
        notices.update(directives.notices());
        if (killed > 0) {
            LOG.warn("Skyblock Ultimate: {} feature(s) switched off by the kill switch", killed);
        }
        kernel.features().refresh();
    }

    private List<ModuleDescriptor> loadModules() {
        List<ModuleDescriptor> modules = new ArrayList<>();
        modules.add(Appearance.module(() -> hud, dialogue.feature()));
        modules.add(ChatCopy.module());
        modules.add(CursorKeeper.module());
        modules.add(OnlineFeatures.module(online::backend, online::parties));
        FabricLoader loader = FabricLoader.getInstance();
        var environment = new UpdateNotifier.Environment(
                loader.getModContainer(MOD_ID).orElseThrow().getMetadata().getVersion().getFriendlyString(),
                loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString(),
                loader.isDevelopmentEnvironment());
        notifier = UpdateNotifier.create(() -> data == null ? GameData.EMPTY : data.data(), environment);
        doubled = new DoubledFeatures(() -> kernel, () -> Overlaps.read(loader.getConfigDir(), loader::isModLoaded), io,
                (text, button, command) -> services.alerts().button(DoubledFeatures.FEATURE, text, button, command),
                card -> hud.runtime().cardShown(card));
        modules.add(notifier.module(doubled.feature()));
        for (ModuleProvider provider : FabricLoader.getInstance()
                .getEntrypoints(MODULES_ENTRYPOINT, ModuleProvider.class)) {
            modules.addAll(provider.modules());
        }
        return modules;
    }

    /** {@code skyblock.held_item}: set only when the item (or its counter) changes. */
    private void publishHeldItem(Minecraft client) {
        if (itemHooks == null) {
            return;
        }
        try {
            if (heldItem == null) {
                armor.put(EquipmentSlot.HEAD, session.values().publish(SkyblockValues.ARMOR_HELMET));
                armor.put(EquipmentSlot.CHEST, session.values().publish(SkyblockValues.ARMOR_CHESTPLATE));
                armor.put(EquipmentSlot.LEGS, session.values().publish(SkyblockValues.ARMOR_LEGGINGS));
                armor.put(EquipmentSlot.FEET, session.values().publish(SkyblockValues.ARMOR_BOOTS));
                quiverItem = session.values().publish(SkyblockValues.QUIVER_ITEM);
                heldItem = session.values().publish(SkyblockValues.HELD_ITEM);
            }
            ItemStack stack = client.player == null ? ItemStack.EMPTY : client.player.getMainHandItem();
            SkyblockItem item = stack.isEmpty() ? null : itemHooks.bridge().read(stack).orElse(null);
            if (item != lastHeld && (item == null || !item.equals(lastHeld))) {
                lastHeld = item;
                if (item == null) {
                    heldItem.clear();
                } else {
                    heldItem.set(item);
                }
            }
            SkyblockItem ninth = client.player == null ? null
                    : itemHooks.bridge().read(client.player.getInventory().getItem(8)).orElse(null);
            if (!java.util.Objects.equals(ninth, lastQuiver)) {
                lastQuiver = ninth;
                if (ninth == null) quiverItem.clear();
                else quiverItem.set(ninth);
            }
        } catch (RuntimeException | LinkageError e) {
            if (captureFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not read the held or quiver item", e);
            }
        }
        for (var entry : armor.entrySet()) {
            publishArmor(client, entry.getKey(), entry.getValue());
        }
    }

    /** A slot that cannot be read is unknown, never the piece that was in it before. */
    private void publishArmor(Minecraft client, EquipmentSlot slot, ValuePublisher<SkyblockItem> value) {
        SkyblockItem worn = null;
        try {
            if (client.player != null) {
                worn = itemHooks.bridge().read(client.player.getItemBySlot(slot)).orElse(null);
            }
        } catch (RuntimeException | LinkageError e) {
            if (captureFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not read the worn {} item", slot.getName(), e);
            }
        }
        if (java.util.Objects.equals(worn, lastArmor.get(slot))) return;
        lastArmor.put(slot, worn);
        if (worn == null) value.clear();
        else value.set(worn);
    }

    /** Time a tick on the title screen may spend on {@code FeatureManager.introduce}. */
    private static final long INTRODUCE_NANOS = 4_000_000;
    /** The same behind the loading bar. */
    private static final long LOADING_NANOS = 15_000_000;

    private void onEndTick(Minecraft client) {
        tick++;
        try {
            capture.tick(client);
            network.tick(client);
            entities.tick(client);
            GlossaryHook.tick(client);
            looks.tick(client, recorder != null && recorder.isRecording(), session.context().onSkyblock());
            BlockLookHook.tick(services.blockLooks(),
                    client.level != null && client.player != null && session.context().onSkyblock());
            if (visibleBlocks != null) visibleBlocks.tick(client);
            WorldSignals.digTick(client);
            DigTimer.tick(client);
            if (ground != null) ground.tick(client);
            SteadyBlockHook.tick(services.steadyBlocks(), session.context().onSkyblock());
            RenderLimitHook.tick(client);
            UnseenWork.tick(client);
            ZoomHook.tick(client);
            InventoryPartsHook.tick(client, services.inventoryParts(), session.context().onSkyblock());
            InventoryColumnHook.tick(client, session.context().onSkyblock());
            CameraViewHook.tick();
            TeleportHook.tick();
            FarTerrainHook.tick(client);
            ShulkerLookHook.tick(client, services.shulkerLooks(), session.context().onSkyblock());
            if (groundItems != null) groundItems.tick(client, session.context().onSkyblock());
            DropSizeHook.tick(client, services.dropSizes(), session.context().onSkyblock());
            BreakCrackHook.tick(client, services.breakCracks(), session.context().onSkyblock());
            DropOutlineHook.tick(client, services.dropOutlines(), session.context().onSkyblock());
            BodyFadeHook.tick(client, services.bodyFades(), session.context().onSkyblock());
            if (reeledItems != null) reeledItems.tick(client, session.context().onSkyblock());
            GameWindowHook.tick(client, services.gameWindow());
            HeldItemHook.tick(client, services.heldItems(), session.context().onSkyblock());
            HeldStillHook.tick(services.heldItems(), session.context().onSkyblock());
            SmoothSwapHook.tick(client, session.context().onSkyblock());
            ScreenEffectHook.tick(client, services.screenEffects(), session.context().onSkyblock());
            HeadSizeHook.tick(services.headSizes(), client.player != null && session.context().onSkyblock());
            dialogue.tick(client);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            // Reading the game must never take the game down, whatever another mod did to it.
            if (captureFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not read the game state this tick", e);
            }
        }
        ChatPeekHook.tick(client);
        queue.drain(this::apply);
        // Each on its own, so one that fails does not crash the game or keep the others from running.
        safely("data", () -> {
            if (data != null) {
                data.tick();
            }
        });
        safely("items", items::tick);
        safely("valuation", this::tickValuation);
        safely("clock", () -> serverTime.offSeconds().ifPresentOrElse(clockValue::set, clockValue::clear));
        // The sliders change by hand, so every ten seconds is soon enough.
        if (narratorTicks++ % 200 == 0) {
            safely("narrator", () -> NarratorLook.muted().ifPresentOrElse(narratorValue::set, narratorValue::clear));
        }
        safely("sprint key", () -> sprintKey.tick(client));
        safely("prices", () -> prices.tick(session.context().onSkyblock()));
        safely("election", () -> election.tick(session.context().onSkyblock()));
        safely("online", () -> online.tick(client, session.context().onSkyblock()));
        safely("HUD", () -> hud.tick(client));
        safely("diagnostics", diagnostics::tick);
        safely("dungeon map", () -> dungeonMaps.tick(client));
        safely("features", kernel::tick);
        if (client.level == null && client.getConnection() == null) {
            // Opening the settings needs this once (0.2 s and more in one go). Nobody notices it behind the
            // loading bar, where the game waits for other threads, and a little per tick on the title screen.
            long budget = client.gui.overlay() != null ? LOADING_NANOS
                    : client.gui.screen() instanceof TitleScreen ? INTRODUCE_NANOS : 0;
            if (budget > 0) safely("feature cards", () -> kernel.features().introduce(budget));
        }
        safely("item animation", () -> ItemFlourishHook.tick(client, services.itemFlourish(),
                hud.painter()::stack, itemHooks.bridge(), session.context().onSkyblock()));
        safely("camera lock", () -> CameraLock.tick(client));
        safely("party", () -> {
            if (party != null) party.tick();
        });
        safely("settings", settingsFile::tick);
        safely("command history", CommandCompletion::tick);
        safely("services", services::tick);
        safely("menus", () -> {
            if (menuExtras != null) {
                menuExtras.tick(client);
            }
        });
        safely("fishing", () -> fishingWatch.tick(client));
        safely("inventory", () -> tickInventory(client));
        publishHeldItem(client);
        safely("farming keys", () -> ToolKeyHook.tick(client)); // right after what is in hand
        // The playtest card says what to do and where; the checklist would sit on top of it.
        safely("recording guide", () -> guide.tick(recorder.isRecording() && !playtest.running()));
        safely("playtest", playtest::tick);
        safely("route recording", walk::tick);
        safely("notes", () -> notes.tick(client));
        safely("notices", notices::tick);
        safely("command keys", () -> commandKeys.tick(client));
        safely("command wheel", () -> radial.tick(client));
        safely("feature keys", () -> featureKeys.tick(client));
        safely("add-on keys", () -> addonKeys.tick(client));
        safely("share keys", () -> shareKeys.tick(client, kernel, session));
        safely("share offer", () -> shareOffer.tick(client));
        safely("prompt answers", () -> promptAnswers.tick(client));
        safely("help key", () -> helpKey.tick(client));
        safely("suggested warp key", () -> suggestedWarp.tick(client));
        safely("command offers", () -> commandOffers.tick(client));
        safely("keys and screens", () -> tickKeysAndScreens(client));
        safely("capture", () -> liveCapture.tick(client));
    }

    private void safely(String part, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            if (tickFailures.merge(part, 1, Integer::sum) <= 3) {
                LOG.error("Skyblock Ultimate: {} failed this tick", part, e);
            }
        }
    }

    /** The Bazaar key over an item: one press, at most one command. Whether the key was used up. */
    private boolean openBazaar(ItemKeyPressed event) {
        var values = session.values();
        var jump = BazaarKey.resolve(event, prices, values.get(SkyblockValues.PROFILE_MODE).orElse(""),
                values.get(SkyblockValues.ISLAND).orElse(""), kernel.settings().get(BazaarKey.AUCTION));
        switch (jump.kind()) {
            case COMMAND -> {
                if (!commandKeys.sender.send(jump.text(), "Bazaar key", "")) services.alerts().forFeature(BazaarKey.ID).chat("Too fast, press again");
            }
            case RECIPE -> {
                if (event.item().isEmpty() || !openRecipe(event.item().get())) services.alerts().forFeature(BazaarKey.ID).chat(jump.text());
            }
            case MESSAGE -> services.alerts().forFeature(BazaarKey.ID).chat(jump.text());
            case NONE -> {
                return false;
            }
        }
        return true;
    }

    /** The sack key over an item or with one in hand: one press, at most one command. Whether the key was used up. */
    private boolean takeFromSack(ItemKeyPressed event, boolean fill) {
        var sacks = session.values().get(SackKey.PRESS).orElse(null);
        if (sacks == null) return false;
        var take = sacks.take(event, fill);
        switch (take.kind()) {
            case COMMAND -> {
                if (commandKeys.sender.send(take.text(), "Sack key", "")) sacks.sent(take);
                else services.alerts().forFeature(SackKey.ID).chat("Too fast, press again");
            }
            case MESSAGE -> services.alerts().forFeature(SackKey.ID).chat(take.text());
            case NONE -> {
                return false;
            }
        }
        return true;
    }

    /** The compact recipe key over an item: one press, at most one command. Whether the key was used up. */
    private boolean openCompactRecipe(ItemKeyPressed event) {
        var command = CompactRecipe.resolve(event, prices, services.recipes());
        if (command.isEmpty()) return false;
        if (command.get().isEmpty()) services.alerts().forFeature(CompactRecipe.ID).chat(
                prices.bazaarUpdated().isEmpty() ? "Prices are still loading" : "No compact form known");
        else if (!commandKeys.sender.send(command.get(), "Compact recipe key", "")) {
            services.alerts().forFeature(CompactRecipe.ID).chat("Too fast, press again");
        }
        return true;
    }

    private boolean openRecipe(SkyblockItem item) {
        if (kernel.features().state(RecipeBook.ID) != FeatureState.ACTIVE) return false;
        String key = prices.priceKey(item);
        if (services.recipes().producing(key).isEmpty()) return false;
        services.triggers().fire(RecipeBook.OPEN, java.util.Map.of("query", key));
        return true;
    }

    private void tickValuation() {
        valuation.update(kernel.settings().get(ValuationPolicy.SETTING), session.values()).ifPresent(reason -> {
            String name = valuation.current().name().toLowerCase(java.util.Locale.ROOT);
            valuationValue.set(name);
            services.triggers().fire(Id.of("prices.valuation_changed"),
                    java.util.Map.of("valuation", name, "reason", reason));
        });
    }

    private void tickInventory(Minecraft client) {
        if (itemHooks != null) {
            boolean snapshots = kernel.events().hasSubscribers(InventorySnapshot.class);
            int worn = kernel.events().subscribers(WornSnapshot.class);
            inventoryWatch.watchWorn(worn);
            snapshots |= worn > 0;
            inventoryWatch.tick(client, session.context().onSkyblock()
                            && (snapshots || kernel.events().hasSubscribers(ItemGained.class)
                            || kernel.events().hasSubscribers(ItemLost.class)
                            || kernel.events().hasSubscribers(InventoryShifted.class)),
                    itemHooks.bridge(), prices, kernel.events()::post, snapshots);
        }
    }

    private void tickKeysAndScreens(Minecraft client) {
        if (hollowsDraft != null && !(client.gui.screen() instanceof ChatScreen)) {
            ShareKeys.pressHollows(client, kernel, session, hollowsDraft);
            hollowsDraft = null;
        }
        hud.runtime().setExpanded(hudDetailsKey.isDown() && client.gui.screen() == null);
        var layer = services.hudLayer();
        boolean tapped = false;
        while (hudLayerKey != null && hudLayerKey.consumeClick()) {
            tapped = true; // a tap shorter than one tick is never seen by isDown()
        }
        if (client.player == null) {
            layer.cancel();
        } else {
            layer.key(hudLayerKey != null && hudLayerKey.isDown(), tapped, client.gui.screen() == null,
                    client.gui.screen() instanceof ChatScreen);
        }
        layer.report(hudLayerKey != null);
        hud.runtime().setHeld(layer.shown(), layer.replace());
        waypointHost.tick(client);
        while (hudEditorKey.consumeClick()) {
            openHudEditor = true;
        }
        // Opened here and not inside the command, because the chat screen closes after a command.
        if (openHudEditor && !(client.gui.screen() instanceof ChatScreen)) {
            openHudEditor = false;
            client.gui.setScreen(new HudEditorScreen(hud));
        }
        // The first-launch tour: once, a moment after the player first stands in a world.
        worldTicks = client.level == null ? 0 : worldTicks + 1;
        if (worldTicks >= 40 && WelcomeScreen.due(client, kernel.settings())) {
            openTour = true;
        }
        if (openTour && !(client.gui.screen() instanceof ChatScreen)) {
            openTour = false;
            client.gui.setScreen(new WelcomeScreen(hud, client.gui.screen()));
        }
        if (styleCode != null && !(client.gui.screen() instanceof ChatScreen)) {
            StylesScreen styles = new StylesScreen(hud, client.gui.screen());
            if (!styleCode.isEmpty()) {
                styles.add(styleCode);
            }
            styleCode = null;
            client.gui.setScreen(styles);
        }
        // A typed command has closed the chat by now. A click on a chat line leaves it open, and the page takes its place.
        if (settingsQuery != null) {
            String query = settingsQuery;
            settingsQuery = null;
            client.gui.setScreen(new SettingsScreen(kernel, hud, query));
        }
        if (openPage != null) {
            Runnable open = openPage;
            openPage = null;
            open.run();
        }
        if (soundQuery != null) {
            String query = soundQuery;
            soundQuery = null;
            client.gui.setScreen(new SoundPickerScreen(hud, kernel.settings(), services.alerts(), query, () -> null));
        }
        if (collectionQuery != null) {
            String query = collectionQuery;
            collectionQuery = null;
            client.gui.setScreen(new io.github.maltenn.skyblockultimate.platform.ui.CollectionLogScreen(hud,
                    session.values(), query));
        }
    }

    /** Opens the chat on the next tick, for a search. */
    void openChat() {
        openPage = () -> Minecraft.getInstance().gui.setScreen(new ChatScreen("", false));
    }

    /** Opens the command key editor on the next tick, once the chat is gone. */
    void requestKeys() {
        openPage = () -> Minecraft.getInstance().gui.setScreen(
                new KeysScreen(hud, commandKeys.book, commandKeys.game(), () -> null));
    }

    /** The screen for the player's own widgets and rules, on either, or null for where it was. */
    private StudioScreen studio(Boolean rules, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> back) {
        return new StudioScreen(hud, services.custom(), session.values(), kernel.settings(), services.alerts(), rules, back);
    }

    /** Opens it on the next tick. A code is only shown there: adding it is a button. */
    private void requestPack(String input) {
        boolean clipboard = input.equalsIgnoreCase("import");
        boolean browse = input.equalsIgnoreCase("featured");
        var named = featured().stream().filter(p -> p.id().equalsIgnoreCase(input)).findFirst();
        String code = input.toLowerCase(java.util.Locale.ROOT).startsWith("import ") ? input.substring(7) : input;
        openPage = () -> {
            var desk = packDesk(() -> null);
            if (packs.trying().isPresent() || browse || named.isPresent()) {
                // One that is being tried comes first: another one on top of it could not be told apart.
                Minecraft.getInstance().gui.setScreen(packs.trying().isPresent() ? desk.start()
                        : browse ? desk.browse() : desk.show(named.get()));
                return;
            }
            var screen = desk.mine();
            Minecraft.getInstance().gui.setScreen(screen);
            if (clipboard) screen.with(Minecraft.getInstance().keyboardHandler.getClipboard());
            else if (!code.isBlank()) screen.with(code);
        };
    }

    PackScreen packScreen(java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> back) {
        return packDesk(back).mine();
    }

    PackDesk packDesk(java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> back) {
        return new PackDesk(hud, packs, FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("packs"), this::featured,
                OwnChat::mod, back);
    }

    private List<FeaturedPack> featured() {
        String version = FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0");
        return FeaturedPack.shown(data == null ? GameData.EMPTY : data.data(), ModVersion.installed(version));
    }

    /** Opens that screen on the next tick. */
    void requestStudio(boolean rules) {
        openPage = () -> Minecraft.getInstance().gui.setScreen(studio(rules, () -> null));
    }

    /** Opens it on the next tick with what a code holds, asking whether to add it. */
    void requestShared(boolean rules, String code) {
        openPage = () -> Minecraft.getInstance().gui.setScreen(studio(rules, () -> null).with(code));
    }

    /** How things in the world are marked, opened at the island the player is on. */
    private MarksScreen marks(java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> back) {
        return new MarksScreen(hud, kernel.settings(), MarkCatalog.of(kernel.modules()),
                session.values().get(SkyblockValues.LOBBY).isPresent() ? "lobby" : session.values().get(SkyblockValues.ISLAND).orElse(""), back);
    }

    void requestMarks() {
        openPage = () -> Minecraft.getInstance().gui.setScreen(marks(() -> null));
    }

    /** Opens the editor for one of the player's own lists on the next tick. */
    void requestList(io.github.maltenn.skyblockultimate.api.ui.EditList list) {
        openPage = () -> Minecraft.getInstance().gui.setScreen(new ListScreen(hud, list, () -> null));
    }

    /** Saves this spot under the area's name. */
    void saveWaypointHere() {
        waypointHost.addHere();
    }

    /** Opens the waypoint screen on the next tick. False without an island to show. */
    boolean requestWaypoints() {
        if (!waypointHost.possible()) return false;
        openPage = () -> waypointHost.open(Minecraft.getInstance());
        return true;
    }

    /** Opens the sound picker on the next tick, searching for {@code query} (may be empty). */
    void requestSounds(String query) {
        soundQuery = query;
    }

    /** Opens the collection log on the next tick, searching for {@code query} (may be empty). */
    void requestCollection(String query) {
        collectionQuery = query;
    }

    /** Opens the settings screen on the next tick, searching for {@code query} (may be empty). */
    void requestSettings(String query) {
        settingsQuery = query;
    }

    /** Opens the first-launch tour on the next tick. */
    void requestTour() {
        openTour = true;
    }

    /** Opens the player's styles on the next tick, adding the one in {@code code} (may be empty). */
    void requestStyles(String code) {
        styleCode = code;
    }

    /** Opens the HUD editor on the next tick. */
    void requestHollowsShare(String place) {
        hollowsDraft = place;
    }

    void requestHudEditor() {
        openHudEditor = true;
    }

    private boolean heartbeatsWanted() {
        return kernel != null && kernel.events().hasSubscribers(ServerHeartbeat.class)
                || recorder != null && recorder.isRecording() || liveCapture != null && liveCapture.capturing();
    }

    private void apply(Fact fact) {
        boolean captured = false;
        try {
            recorder.record(tick, fact);
            notes.fact(tick, fact);
            captured = liveCapture.fact(tick, fact);
        } catch (RuntimeException | LinkageError e) {
            if (captureFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not record {}", fact.getClass().getSimpleName(), e);
            }
        }
        try {
            if (recorder.isRecording()) {
                guide.recorded(fact);
            } else if (captured) {
                guide.captured(fact);
            }
            if (party != null) {
                if (fact instanceof Facts.Connection) party.reset();
                if (fact instanceof Facts.PartyInfo) party.answered();
            }
            session.accept(fact);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            // A domain bug must not take the game down; feature errors are handled by the kernel.
            LOG.error("Skyblock Ultimate could not process {}", fact.getClass().getSimpleName(), e);
        }
    }

    private void reportFeatureError(Id owner, String during, Throwable error) {
        recentProblems.add(owner.value(), during, error);
        LOG.error("Skyblock Ultimate feature {} failed during {}", owner, during, error);
    }

    boolean radialRegistered() { return radial.registered(); }
    boolean promptKeysRegistered() { return promptAnswers != null && promptAnswers.registered(); }
    HelpKey helpKey() { return helpKey; }
    boolean commandOffersRegistered() { return commandOffers != null && commandOffers.registered(); }
    boolean shareRegistered() { return shareOffer != null && shareOffer.registered(); }

    CommandKeys commandKeys() {
        return commandKeys;
    }

    SignChoices signChoices() {
        return signChoices;
    }

    MenuExtras menuExtras() {
        return menuExtras;
    }

    OnlineHost online() {
        return online;
    }

    Kernel kernel() {
        return kernel;
    }

    NoticeHost notices() {
        return notices;
    }

    StandardServices services() {
        return services;
    }

    GuideHost guide() {
        return guide;
    }

    WalkHost walk() {
        return walk;
    }

    PlaytestHost playtest() {
        return playtest;
    }

    NoteHost notes() {
        return notes;
    }

    /** Which parts threw during a client tick, and how often; empty when all is well. */
    Map<String, Integer> tickFailures() {
        return Map.copyOf(tickFailures);
    }

    GameSession session() {
        return session;
    }

    /** Null if the data could not be loaded at startup. */
    DataService data() {
        return data;
    }

    String boardStatus() {
        return entities.mapsAvailable() ? "available" : "unavailable";
    }

    String flareStatus() {
        if (!entities.headsAvailable()) {
            return "unavailable (head reader)";
        }
        var catalog = items.catalog();
        long skins = java.util.stream.Stream.of("WARNING_FLARE", "ALERT_FLARE", "SOS_FLARE")
                .filter(id -> catalog.appearance(id).flatMap(a -> a.skin()).flatMap(ItemCatalog::textureHash)
                        .flatMap(catalog::itemForTexture).filter(id::equals).isPresent()).count();
        return skins == 0 ? "unavailable (no catalogue skins)" : skins + "/3 catalogue skins";
    }

    private Optional<ItemAppearance> menuIcon(String key) {
        if (items == null) return Optional.empty();
        int suffix = key.indexOf(';');
        if (RecipeBook.petKey(key)) {
            var skin = itemHooks.bridge().skins().skin("PET:" + key.substring(0, suffix));
            if (skin.isPresent())
                return Optional.of(new ItemAppearance("minecraft:player_head", skin, java.util.OptionalInt.empty(), false));
            return items.catalog().picture(key).or(() -> items.catalog().appearance("PET"));
        }
        if (key.startsWith("PET:")) { // SkyblockItem.iconId
            var skin = itemHooks.bridge().skins().skin(key);
            return skin.isPresent() ? Optional.of(new ItemAppearance("minecraft:player_head", skin,
                    java.util.OptionalInt.empty(), false)) : items.catalog().picture(key).or(() -> items.catalog().appearance("PET"));
        }
        return items.catalog().picture(key);
    }

    ItemCatalogService items() {
        return items;
    }

    boolean slotKeyAvailable() {
        return itemKeys != null && itemKeys.slotAvailable();
    }

    boolean wikiKeyAvailable() {
        return itemKeys != null && itemKeys.available();
    }

    ItemHooks itemHooks() {
        return itemHooks;
    }

    PriceService prices() {
        return prices;
    }

    SettingsPersistence settingsFile() {
        return settingsFile;
    }

    HudHost hud() {
        return hud;
    }

    CaptureHost liveCapture() {
        return liveCapture;
    }

    FactRecorder recorder() {
        return recorder;
    }

    FactQueue queue() {
        return queue;
    }

    long ticks() {
        return tick;
    }

    boolean captureHooksApplied() {
        return captureHooksApplied;
    }
}
