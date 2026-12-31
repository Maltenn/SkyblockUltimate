package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys;
import io.github.maltenn.skyblockultimate.api.command.RadialMenus;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudLayer;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.item.InventoryColumn;
import io.github.maltenn.skyblockultimate.api.item.InventoryParts;
import io.github.maltenn.skyblockultimate.api.item.MenuKeys;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.MenuScale;
import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipScroll;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.WornLooks;
import io.github.maltenn.skyblockultimate.api.presence.RichPresence;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.render.BlockLooks;
import io.github.maltenn.skyblockultimate.api.render.BlockOutlines;
import io.github.maltenn.skyblockultimate.api.render.BodyFades;
import io.github.maltenn.skyblockultimate.api.render.CameraGlides;
import io.github.maltenn.skyblockultimate.api.render.CameraViews;
import io.github.maltenn.skyblockultimate.api.render.CameraZoom;
import io.github.maltenn.skyblockultimate.api.render.CooldownShades;
import io.github.maltenn.skyblockultimate.api.render.BreakCracks;
import io.github.maltenn.skyblockultimate.api.render.DropOutlines;
import io.github.maltenn.skyblockultimate.api.render.DropSizes;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain;
import io.github.maltenn.skyblockultimate.api.render.HeadSizes;
import io.github.maltenn.skyblockultimate.api.render.GameWindow;
import io.github.maltenn.skyblockultimate.api.render.HeldItems;
import io.github.maltenn.skyblockultimate.api.render.HudFixes;
import io.github.maltenn.skyblockultimate.api.render.ItemFlourish;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects;
import io.github.maltenn.skyblockultimate.api.render.Screenshots;
import io.github.maltenn.skyblockultimate.api.render.ShulkerLooks;
import io.github.maltenn.skyblockultimate.api.render.SmoothSwaps;
import io.github.maltenn.skyblockultimate.api.render.SocialPlayers;
import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.QuiverHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatMotion;
import io.github.maltenn.skyblockultimate.api.text.ChatPeek;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.command.ActivityMenu;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.command.WarpScreen;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.BlockLine;
import io.github.maltenn.skyblockultimate.api.world.CameraInput;
import io.github.maltenn.skyblockultimate.api.world.ToolKeys;
import io.github.maltenn.skyblockultimate.api.world.ClickFaces;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.api.world.FacePlane;
import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.GroundItems;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import io.github.maltenn.skyblockultimate.api.world.MarkerLooks;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.Digging;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import io.github.maltenn.skyblockultimate.api.world.ReeledItems;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.api.world.Figures;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.alert.FightWatch;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.core.command.CommandAliasRegistry;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry;
import io.github.maltenn.skyblockultimate.core.command.HelpRegistry;
import io.github.maltenn.skyblockultimate.core.command.ModCommandRegistry;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry;
import io.github.maltenn.skyblockultimate.core.command.RadialRegistry;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.doing.DoingState;
import io.github.maltenn.skyblockultimate.core.hud.HeldLayerState;
import io.github.maltenn.skyblockultimate.core.hud.SidebarLineRegistry;
import io.github.maltenn.skyblockultimate.core.item.InventoryColumnRegistry;
import io.github.maltenn.skyblockultimate.core.item.InventoryPartRegistry;
import io.github.maltenn.skyblockultimate.core.item.MenuKeyRegistry;
import io.github.maltenn.skyblockultimate.core.item.ItemGuardRegistry;
import io.github.maltenn.skyblockultimate.core.item.ItemLookRegistry;
import io.github.maltenn.skyblockultimate.core.item.MenuButtonRegistry;
import io.github.maltenn.skyblockultimate.core.item.MenuPanelRegistry;
import io.github.maltenn.skyblockultimate.core.item.MenuScaleRegistry;
import io.github.maltenn.skyblockultimate.core.item.MenuSearchState;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.item.SignSuggestionRegistry;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import io.github.maltenn.skyblockultimate.core.presence.PresenceRegistry;
import io.github.maltenn.skyblockultimate.core.price.BazaarTaxReader;
import io.github.maltenn.skyblockultimate.core.price.CraftGraph;
import io.github.maltenn.skyblockultimate.core.render.BlockLookRegistry;
import io.github.maltenn.skyblockultimate.core.render.BlockOutlineRegistry;
import io.github.maltenn.skyblockultimate.core.render.BodyFadeRegistry;
import io.github.maltenn.skyblockultimate.core.render.CameraGlideRegistry;
import io.github.maltenn.skyblockultimate.core.render.CameraViewRegistry;
import io.github.maltenn.skyblockultimate.core.world.SprintKeyState;
import io.github.maltenn.skyblockultimate.core.render.CooldownShadeRegistry;
import io.github.maltenn.skyblockultimate.core.render.BreakCrackRegistry;
import io.github.maltenn.skyblockultimate.core.render.DropOutlineRegistry;
import io.github.maltenn.skyblockultimate.core.render.DropSizeRegistry;
import io.github.maltenn.skyblockultimate.core.render.FarTerrainRegistry;
import io.github.maltenn.skyblockultimate.core.render.HeadSizeRegistry;
import io.github.maltenn.skyblockultimate.core.render.GameWindowRegistry;
import io.github.maltenn.skyblockultimate.core.render.HeldItemRegistry;
import io.github.maltenn.skyblockultimate.core.render.HudFixRegistry;
import io.github.maltenn.skyblockultimate.core.render.ItemFlourishQueue;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.core.render.ScreenEffectRegistry;
import io.github.maltenn.skyblockultimate.core.render.ScreenshotRegistry;
import io.github.maltenn.skyblockultimate.core.render.ShulkerLookRegistry;
import io.github.maltenn.skyblockultimate.core.render.SmoothSwapRegistry;
import io.github.maltenn.skyblockultimate.core.render.SocialPlayerRegistry;
import io.github.maltenn.skyblockultimate.core.render.SteadyBlockRegistry;
import io.github.maltenn.skyblockultimate.core.render.ZoomRegistry;
import io.github.maltenn.skyblockultimate.core.storage.PetStore;
import io.github.maltenn.skyblockultimate.core.storage.QuiverStore;
import io.github.maltenn.skyblockultimate.core.text.ChatDisplayRegistry;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import io.github.maltenn.skyblockultimate.core.text.ChatMotionRegistry;
import io.github.maltenn.skyblockultimate.core.text.ChatPeekRegistry;
import io.github.maltenn.skyblockultimate.core.text.DisplayMaskRegistry;
import io.github.maltenn.skyblockultimate.core.text.TextInputRegistry;
import io.github.maltenn.skyblockultimate.core.track.ProfileOwners;
import io.github.maltenn.skyblockultimate.core.track.TrackerStore;
import io.github.maltenn.skyblockultimate.core.trigger.TriggerRegistry;
import io.github.maltenn.skyblockultimate.core.world.CameraLockRegistry;
import io.github.maltenn.skyblockultimate.core.world.ToolKeyRegistry;
import io.github.maltenn.skyblockultimate.core.world.Footing;
import io.github.maltenn.skyblockultimate.core.world.GroundItemRegistry;
import io.github.maltenn.skyblockultimate.core.world.GroundReader;
import io.github.maltenn.skyblockultimate.core.world.GuideLineOrder;
import io.github.maltenn.skyblockultimate.core.world.MarkerLookRegistry;
import io.github.maltenn.skyblockultimate.core.world.NameTagTextRegistry;
import io.github.maltenn.skyblockultimate.core.world.ReeledItemRegistry;
import io.github.maltenn.skyblockultimate.core.world.WalkedPathBook;
import io.github.maltenn.skyblockultimate.core.world.WaypointStore;
import io.github.maltenn.skyblockultimate.core.world.WorldShapeRegistry;
import io.github.maltenn.skyblockultimate.core.world.FigureRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The services every feature may use besides the game state: the real-time clock
 * ({@link InstantSource}), {@link Triggers}, {@link Alerts}, {@link Trackers}, {@link Tooltips} and
 * {@link SlotOverlays}, {@link MenuPanels} and {@link ItemGuard}, plus the player's
 * own widgets and rules ({@link CustomContent}). One place builds them, so the game and the test
 * kit are wired the same way. Create it after the game session and the HUD, before features
 * activate.
 */
public final class StandardServices {
    private static final Id PROFILES = Id.of("core.profiles");
    private static final Id OWNER = Id.of("core.services");

    private final TriggerRegistry triggers;
    private final AlertCenter alerts;
    private final TrackerStore trackers;
    private final ProfileOwners owners;
    private final Values values;
    private final Set<String> toldApart = new HashSet<>();
    private UUID account;
    private Particles particles;
    private Sounds sounds;
    private TooltipScroll tooltipScroll;
    private Party party;
    /** The latest result; the service itself is registered later. */
    private Election election = Optional::empty;
    private BlockChanges blockChanges;
    private PlayerPosition position;
    private DungeonMaps maps = new DungeonMaps() {};
    private VisibleBlocks visible = new VisibleBlocks() {};
    private final GroundReader ground = new GroundReader();
    private InventoryQuery inventory = match -> false;
    private WornLooks wornLooks = new WornLooks() {};
    private final QuiverStore quivers;

    private final PetStore pets;
    private final CustomContent custom;
    private final NameTagTextRegistry nameTagText;
    private final TooltipRegistry tooltips;
    private final SlotOverlayRegistry slotOverlays;
    private final ChatDisplayRegistry chatDisplay;
    private final io.github.maltenn.skyblockultimate.core.text.TextRewriteStore textRewrites;
    private final io.github.maltenn.skyblockultimate.core.text.GlossaryStore glossaries;
    private final ChatFilterRegistry chatFilter;
    private final DisplayMaskRegistry displayMasks;
    private final SidebarLineRegistry sidebarLines;
    private final CommandAliasRegistry commandAliases;
    private final MenuButtonRegistry menuButtons;
    private final RadialRegistry radialMenus;
    private final ShareRegistry shareOffers;
    private final HelpRegistry helpOffers;
    private final PromptRegistry promptKeys;
    private final CommandOfferRegistry commandOffers;
    private final ModCommandRegistry modCommands;
    private ListEditor listEditor;
    private RankedPages rankedPages;
    private WarpScreen warpScreen;
    private ActivityMenu activityMenu;
    private final RecipeRegistry recipes;
    private final MenuPanelRegistry menuPanels;
    private final MenuSearchState menuSearch = new MenuSearchState();
    private final SignSuggestionRegistry signSuggestions;
    private final TextInputRegistry textInputs;
    private final ItemGuardRegistry itemGuard;
    private final WorldShapeRegistry worldShapes;
    private final DoingState doing;
    private final FigureRegistry figures;
    private final MarkerLookRegistry markerLooks;
    private final MenuScaleRegistry menuScale;
    private final HeldLayerState hudLayer;
    private final io.github.maltenn.skyblockultimate.core.hud.VanillaMoves hudParts;
    private final RenderLimitRegistry renderLimits;
    private final PresenceRegistry richPresence;
    private final CameraLockRegistry cameraInput;
    private final ToolKeyRegistry toolKeys;
    private final BlockLookRegistry blockLooks;
    private final CameraViewRegistry cameraViews;
    private final SprintKeyState sprintKey;
    private final HudFixRegistry hudFixes;
    private final ScreenshotRegistry screenshots;
    private final CameraGlideRegistry cameraGlides;
    private final FarTerrainRegistry farTerrain;
    private final ZoomRegistry cameraZoom;
    private final SocialPlayerRegistry socialPlayers;
    private final ChatPeekRegistry chatPeek;
    private final ChatMotionRegistry chatMotion;
    private final SteadyBlockRegistry steadyBlocks;
    private final InventoryPartRegistry inventoryParts;
    private final InventoryColumnRegistry inventoryColumn;
    private final MenuKeyRegistry menuKeys;
    private final ScreenEffectRegistry screenEffects;
    private final ShulkerLookRegistry shulkerLooks;
    private final BlockOutlineRegistry blockOutlines;
    private final DropOutlineRegistry dropOutlines;
    private final BreakCrackRegistry breakCracks;
    private final DropSizeRegistry dropSizes;
    private final BodyFadeRegistry bodyFades;
    private final ReeledItemRegistry reeledItems;
    private final GroundItemRegistry groundItems;
    private final GameWindowRegistry gameWindow;
    private final HeldItemRegistry heldItems;
    private final io.github.maltenn.skyblockultimate.core.hud.MomentStage moments;
    private final SmoothSwapRegistry smoothSwaps;
    private final ItemFlourishQueue itemFlourish;
    private final ItemLookRegistry itemLooks;
    public ItemLookRegistry itemLooks() { return itemLooks; }

    private final HeadSizeRegistry headSizes;
    private final CooldownShadeRegistry cooldownShades;
    private final WaypointStore waypoints;
    private final WalkedPathBook paths;

    /**
     * @param configDir the mod's config folder: {@code trackers/} and {@code custom.json} go there
     * @param io runs file writes, one at a time and in order
     */
    public StandardServices(Kernel kernel, Values values, Hud hud, InstantSource clock, Path configDir, Executor io,
                            Consumer<String> problems) {
        Objects.requireNonNull(kernel);
        this.values = Objects.requireNonNull(values);
        ServiceRegistry services = kernel.services();
        services.register(InstantSource.class, Objects.requireNonNull(clock));
        ErrorSink errors = (owner, during, error) -> kernel.features().report(owner, during, error);
        triggers = new TriggerRegistry(kernel.clientThread(), errors);
        services.register(Triggers.class, triggers);
        alerts = new AlertCenter(kernel.clientThread(), values, kernel.scheduler().scopedTo(OWNER), configDir, io, problems);
        alerts.setFlash(() -> kernel.settings().get(Alerts.FLASH));
        BooleanSupplier unrolls = () -> kernel.settings().get(AlertCenter.DESIGN).equals("unroll");
        alerts.setNotices(() -> kernel.settings().get(AlertCenter.CARDS), unrolls);
        alerts.register(hud);
        if (hud instanceof io.github.maltenn.skyblockultimate.core.hud.HudRuntime cards) {
            cards.setNewsUnrolls(unrolls);
            kernel.settings().onEffect(cards::invalidateAll);
        }
        services.register(Alerts.class, alerts);
        var fights = new FightWatch(values, triggers, () -> services.get(SkyblockState.class));
        kernel.events().subscribe(OWNER, SidebarChanged.class, EventPriority.EARLY, change -> fights.sidebar(change.sidebar()));
        kernel.events().subscribe(OWNER, io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived.class,
                EventPriority.EARLY, line -> fights.chat(line.text()));
        services.register(io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.class, alerts);
        owners = new ProfileOwners(configDir.resolve("trackers"), problems);
        trackers = new TrackerStore(kernel.clientThread(), clock, configDir.resolve("trackers"), io, problems);
        services.register(Trackers.class, trackers);
        services.register(DungeonMaps.class, new DungeonMaps() {
            @Override public Subscription watch() { return maps.watch(); }
            @Override public Optional<MapPicture> latest() { return maps.latest(); }
            @Override public boolean available() { return maps.available(); }
        });
        services.register(VisibleBlocks.class, new VisibleBlocks() {
            @Override public Optional<Vec3> landing(int range) {
                return available() ? visible.landing(range) : Optional.empty();
            }
            @Override public boolean available() { return visible.available(); }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.world.EtherwarpHit> etherwarp(int range) {
                return available() ? visible.etherwarp(range) : Optional.empty();
            }
            @Override public Optional<TargetBlock> aimed(double raise, int reach) {
                return available() ? visible.aimed(raise, reach) : Optional.empty();
            }
            @Override public Optional<ClickFaces> clickFaces(Vec3 corner) {
                return available() ? visible.clickFaces(corner) : Optional.empty();
            }
            @Override public Optional<BlockLine> line(int max) {
                return available() ? visible.line(max) : Optional.empty();
            }

            @Override public Optional<FacePlane> facePlane(int max) {
                return available() ? visible.facePlane(max) : Optional.empty();
            }
            @Override public Optional<FacePlane> cluster(int max) {
                return available() ? visible.cluster(max) : Optional.empty();
            }
            @Override public Optional<BlockCube> cube(Vec3 corner, int low, int high) {
                return available() ? visible.cube(corner, low, high) : Optional.empty();
            }
            @Override public java.util.List<VisibleBlock> near(Set<String> ids, int radius) {
                return available() ? visible.near(ids, radius) : java.util.List.of();
            }
            @Override public java.util.OptionalInt inSight(Set<String> ids, Vec3 middle, int radius, int enough) {
                return available() ? visible.inSight(ids, middle, radius, enough) : java.util.OptionalInt.empty();
            }
            @Override public Survey survey(Set<String> blockIds, int range) {
                return available() ? visible.survey(blockIds, range) : Survey.NONE;
            }
            @Override public Optional<io.github.maltenn.skyblockultimate.api.world.PathHit> pathHit(java.util.List<Vec3> points) {
                return available() ? visible.pathHit(points) : Optional.empty();
            }
            @Override public boolean figureInSight(Vec3 feet) {
                return available() && visible.figureInSight(feet);
            }
            @Override public boolean shown(Vec3 point) {
                return available() && visible.shown(point);
            }
        });
        services.register(PlayerPosition.class, new PlayerPosition() {
            @Override
            public boolean available() {
                return position != null && position.available();
            }

            @Override
            public boolean aimAvailable() {
                return position != null && position.aimAvailable();
            }

            @Override
            public Optional<Vec3> aim(double reach) {
                return aimAvailable() ? position.aim(reach) : Optional.empty();
            }

            @Override
            public boolean targetAvailable() {
                return position != null && position.targetAvailable();
            }

            @Override
            public Optional<TargetBlock> target() {
                return targetAvailable() ? position.target() : Optional.empty();
            }

            @Override
            public Optional<Digging> digging() {
                return targetAvailable() ? position.digging() : Optional.empty();
            }

            @Override
            public Optional<Arrival> arrival() {
                return position == null ? Optional.empty() : position.arrival();
            }

            @Override
            public Optional<Look> look() {
                return available() ? position.look() : Optional.empty();
            }

            @Override
            public Optional<PlayerVitals> vitals() {
                return available() ? position.vitals() : Optional.empty();
            }

            @Override
            public OptionalInt experienceLevel() {
                return available() ? position.experienceLevel() : OptionalInt.empty();
            }

            @Override
            public boolean blinded() {
                return available() && position.blinded();
            }

            @Override
            public boolean inWater() {
                return available() && position.inWater();
            }

            @Override
            public Optional<String> biome() {
                return available() ? position.biome() : Optional.empty();
            }

            @Override
            public Optional<Vec3> bobber() {
                return available() ? position.bobber() : Optional.empty();
            }

            @Override
            public boolean sneaking() {
                return available() && position.sneaking();
            }

            @Override
            public boolean onGround() {
                return available() && position.onGround();
            }

            @Override
            public OptionalDouble walkSpeed() {
                return available() ? position.walkSpeed() : OptionalDouble.empty();
            }

            @Override
            public Optional<Vec3> feet() {
                return available() ? position.feet() : Optional.empty();
            }
        });
        services.register(Particles.class, new Particles() {
            @Override
            public boolean available() {
                return particles != null && particles.available();
            }

            @Override
            public Set<String> watched() {
                return particles == null ? Set.of() : particles.watched();
            }

            @Override
            public Subscription watch(Set<String> types) {
                return particles == null ? () -> {} : particles.watch(types);
            }

            @Override
            public Subscription watchSent(Set<String> types) {
                return particles == null ? () -> {} : particles.watchSent(types);
            }

            @Override
            public boolean sentAvailable() {
                return particles != null && particles.sentAvailable();
            }
        });
        services.register(TooltipScroll.class, new TooltipScroll() {
            @Override
            public boolean available() {
                return tooltipScroll != null && tooltipScroll.available();
            }

            @Override
            public Subscription allow(Rules rules) {
                return tooltipScroll == null ? () -> {} : tooltipScroll.allow(rules);
            }
        });
        services.register(Sounds.class, new Sounds() {
            @Override
            public boolean available() {
                return sounds != null && sounds.available();
            }

            @Override
            public Subscription watch(Set<String> types) {
                return sounds == null ? () -> {} : sounds.watch(types);
            }

            @Override
            public Subscription watchAll() {
                return sounds == null ? () -> {} : sounds.watchAll();
            }

            @Override
            public void quietCurrent(SoundHeard play) {
                if (sounds != null) sounds.quietCurrent(play);
            }

            @Override
            public Subscription quiet(Map<String, Integer> rules) {
                return sounds == null ? () -> {} : sounds.quiet(rules);
            }

            @Override
            public Subscription quiet(Exact rule) {
                return sounds == null ? () -> {} : sounds.quiet(rule);
            }

            @Override
            public Subscription quiet(Level level) {
                return sounds == null ? () -> {} : sounds.quiet(level);
            }

            @Override
            public long quieted(Set<String> ids) {
                return sounds == null ? 0 : sounds.quieted(ids);
            }

            @Override
            public Subscription quietWorn(WornSource rule) {
                return sounds == null ? () -> {} : sounds.quietWorn(rule);
            }

            @Override
            public long quietedWorn(String leggings) {
                return sounds == null ? 0 : sounds.quietedWorn(leggings);
            }

            @Override
            public boolean quietWornAvailable() {
                return sounds != null && sounds.quietWornAvailable();
            }

            @Override
            public boolean quietAvailable() {
                return sounds != null && sounds.quietAvailable();
            }
        });
        services.register(Party.class, new Party() {
            @Override public boolean available() { return party != null && party.available(); }
            @Override public Optional<String> localId() {
                return party == null ? Optional.empty() : party.localId();
            }
            @Override public boolean refresh() { return party != null && party.refresh(); }
            @Override public Optional<String> localName() {
                return party == null ? Optional.empty() : party.localName();
            }
            @Override public Optional<String> name(String uuid) {
                return party == null ? Optional.empty() : party.name(uuid);
            }
            @Override public Optional<String> uuid(String name) {
                return party == null ? Optional.empty() : party.uuid(name);
            }
            @Override public Optional<Vec3> position(String uuid) {
                return party == null ? Optional.empty() : party.position(uuid);
            }
        });
        services.register(BlockChanges.class, new BlockChanges() {
            @Override
            public boolean available() {
                return blockChanges != null && blockChanges.available();
            }

            @Override
            public Subscription watch(Set<String> types) {
                return blockChanges == null ? () -> {} : blockChanges.watch(types);
            }
        });
        services.register(GroundBlocks.class, ground);
        services.register(InventoryQuery.class, match -> inventory.contains(match));
        services.register(WornLooks.class, new WornLooks() {
            @Override public boolean available() { return wornLooks.available(); }
            @Override public Optional<WornPiece.Look> menuSlot(int slot, String skyblockId) {
                return wornLooks.menuSlot(slot, skyblockId);
            }
        });
        itemLooks = new ItemLookRegistry(configDir.resolve("item-looks"), io, problems);
        services.register(ItemLooks.class, itemLooks);
        quivers = new QuiverStore(configDir.resolve("quivers.json"), io, problems);
        services.register(QuiverHistory.class, quivers);
        pets = new PetStore(configDir.resolve("pets.json"), io, problems);
        services.register(PetHistory.class, pets);
        // Trackers are per profile: follow the profile id from the tab list and chat.
        values.observe(SkyblockValues.ALPHA, network -> network.ifPresent(trackers::setNetwork));
        var names = new java.util.HashMap<String, String>();
        values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent()) {
                trackers.setProfile(id);
                values.get(SkyblockValues.PROFILE).ifPresent(name -> names.put(trackers.profile(), name));
            }
        });
        // After the trackers' own observer, so its label is already the new profile's.
        var tax = new BazaarTaxReader(kernel.settings(), trackers.tracker(Id.of("core.bazaar_tax")),
                () -> election.office(clock.instant()).flatMap(s -> s.perk("QUAD TAXES!!!")).isPresent(),
                values.publish(BazaarTax.PERCENT), values.publish(AuctionFees.CLAIM_PERCENT));
        services.register(BazaarTax.class, tax);
        values.observe(SkyblockValues.PROFILE_ID, tax::profile);
        kernel.events().subscribe(OWNER, MenuChanged.class, EventPriority.EARLY, tax::menu);
        kernel.events().subscribe(OWNER, ElectionUpdated.class, EventPriority.EARLY, e -> {
            election = e::snapshot;
            tax.refresh();
        });
        // After joining another profile the tab list names it seconds before its id comes. Nothing of it may go
        // to the last one. Without a new connection features still save the last profile at that moment.
        var arriving = new boolean[] {true};
        values.observe(SkyblockValues.PROFILE, name -> {
            String last = names.get(trackers.profile());
            if (arriving[0] && name.isPresent() && last != null && !last.equals(name.get())) {
                trackers.setProfile(Optional.empty());
            }
            arriving[0] = name.isEmpty();
        });
        nameTagText = new NameTagTextRegistry(kernel.clientThread(), errors);
        services.register(NameTagText.class, nameTagText);
        tooltips = new TooltipRegistry(kernel.clientThread(), errors);
        services.register(Tooltips.class, tooltips);
        slotOverlays = new SlotOverlayRegistry(kernel.clientThread(), errors);
        services.register(SlotOverlays.class, slotOverlays);
        chatDisplay = new ChatDisplayRegistry(kernel.clientThread(), errors);
        chatFilter = new ChatFilterRegistry(kernel.clientThread(), errors);
        chatFilter.hear(alerts::heard, () -> !kernel.pause().paused() && !kernel.settings().get(AlertCenter.CARDS));
        displayMasks = new DisplayMaskRegistry(kernel.clientThread(), errors);
        services.register(ChatDisplay.class, chatDisplay);
        textRewrites = new io.github.maltenn.skyblockultimate.core.text.TextRewriteStore(
                configDir.resolve("text-replacements"), io, problems);
        services.register(io.github.maltenn.skyblockultimate.api.text.TextRewrites.class, textRewrites);
        glossaries = new io.github.maltenn.skyblockultimate.core.text.GlossaryStore(
                configDir.resolve("languages"), io, problems);
        services.register(io.github.maltenn.skyblockultimate.api.text.GameLanguage.class, glossaries);
        services.register(ChatFilter.class, chatFilter);
        services.register(DisplayMasks.class, displayMasks);
        sidebarLines = new SidebarLineRegistry(kernel.clientThread(), errors, values);
        services.register(SidebarLines.class, sidebarLines);
        commandAliases = new CommandAliasRegistry(kernel.clientThread(), errors);
        services.register(CommandAliases.class, commandAliases);
        menuButtons = new MenuButtonRegistry(kernel.clientThread(), errors);
        radialMenus = new RadialRegistry(kernel.clientThread(), errors);
        services.register(MenuButtons.class, menuButtons);
        services.register(RadialMenus.class, radialMenus);
        shareOffers = new ShareRegistry(kernel.clientThread(), errors, clock, kernel.scheduler().scopedTo(OWNER),
                () -> services.get(SkyblockState.class).party(), () -> services.get(Party.class).refresh(),
                values.publish(ShareOffers.NEXT), next -> triggers.fire(Id.of("share.sent"),
                        Map.of("owner", next.owner().value(), "label", next.label(), "channel", next.channel().id())));
        services.register(ShareOffers.class, shareOffers);
        kernel.events().subscribe(OWNER, ServerChanged.class, EventPriority.NORMAL, ignored -> shareOffers.worldChanged());
        kernel.events().subscribe(OWNER, PartyChanged.class, EventPriority.NORMAL, ignored -> shareOffers.refresh());
        helpOffers = new HelpRegistry(kernel.clientThread(), clock, kernel.scheduler().scopedTo(OWNER),
                values.publish(HelpOffers.NEXT), line -> alerts.button(line.owner(), line.text(), line.button(), "/sbu do " + line.number()),
                next -> triggers.fire(Id.of("help.sent"), Map.of("owner", next.owner().value(), "what", next.button())));
        services.register(HelpOffers.class, helpOffers);
        promptKeys = new PromptRegistry(kernel.clientThread(), errors, clock, values.publish(PromptKeys.READY));
        services.register(PromptKeys.class, promptKeys);
        kernel.events().subscribe(OWNER, ServerChanged.class, EventPriority.NORMAL, ignored -> promptKeys.worldChanged());
        commandOffers = new CommandOfferRegistry(kernel.clientThread(), errors, clock, values.publish(CommandOffers.KEYS));
        services.register(CommandOffers.class, commandOffers);
        kernel.events().subscribe(OWNER, ServerChanged.class, EventPriority.NORMAL, ignored -> commandOffers.worldChanged());
        // A warp is a new connection, which posts no ServerChanged. Only the moment nothing is known counts:
        // on arrival the features have started already, and what they offered then is about this server.
        kernel.events().subscribe(OWNER, GameContextChanged.class, EventPriority.NORMAL, change -> {
            if (change.current().onHypixel()) return;
            shareOffers.worldChanged();
            promptKeys.worldChanged();
            commandOffers.worldChanged();
        });
        modCommands = new ModCommandRegistry(kernel.clientThread(), errors, kernel.features()::state,
                () -> kernel.pause().paused());
        modCommands.installOffers(offer -> alerts.button(offer.owner(), offer.line(), offer.button(), offer.command()));
        services.register(ModCommands.class, modCommands);
        services.register(ClipboardText.class, modCommands.clipboard());
        services.register(ListEditor.class, list -> {
            kernel.clientThread().check("ListEditor.open");
            return listEditor != null && listEditor.open(list);
        });
        services.register(ActivityMenu.class, () -> {
            kernel.clientThread().check("ActivityMenu.open");
            return activityMenu != null && activityMenu.open();
        });
        services.register(RankedPages.class, page -> {
            kernel.clientThread().check("RankedPages.open");
            return rankedPages != null && rankedPages.open(page);
        });
        services.register(WarpScreen.class, model -> {
            kernel.clientThread().check("WarpScreen.open");
            return warpScreen != null && warpScreen.open(model);
        });
        recipes = new RecipeRegistry(io);
        recipes.loadBundled();
        services.register(Recipes.class, recipes);
        menuPanels = new MenuPanelRegistry(kernel.clientThread(), errors);
        services.register(MenuPanels.class, menuPanels);
        menuSearch.onChange(menuPanels::refresh);
        services.register(MenuSearch.class, menuSearch);
        signSuggestions = new SignSuggestionRegistry(kernel.clientThread(), errors);
        services.register(SignSuggestions.class, signSuggestions);
        textInputs = new TextInputRegistry(kernel.clientThread(), errors);
        services.register(TextInputs.class, textInputs);
        itemGuard = new ItemGuardRegistry(kernel.clientThread(), errors, clock);
        services.register(ItemGuard.class, itemGuard);
        worldShapes = new WorldShapeRegistry(kernel.clientThread(), kernel.settings());
        markerLooks = new MarkerLookRegistry(kernel.clientThread());
        services.register(WorldShapes.class, worldShapes);
        figures = new FigureRegistry(kernel.clientThread(), System::nanoTime);
        services.register(Figures.class, figures);
        services.register(MarkerLooks.class, markerLooks);
        menuScale = new MenuScaleRegistry(kernel.clientThread());
        services.register(MenuScale.class, menuScale);
        hudLayer = new HeldLayerState(kernel.clientThread());
        services.register(HudLayer.class, hudLayer);
        hudParts = new io.github.maltenn.skyblockultimate.core.hud.VanillaMoves(kernel.clientThread());
        services.register(io.github.maltenn.skyblockultimate.api.hud.HudParts.class, hudParts);
        moments = new io.github.maltenn.skyblockultimate.core.hud.MomentStage(kernel.clientThread());
        services.register(io.github.maltenn.skyblockultimate.api.hud.HudMoments.class, moments);
        renderLimits = new RenderLimitRegistry(kernel.clientThread());
        blockLooks = new BlockLookRegistry(kernel.clientThread());
        cameraViews = new CameraViewRegistry(kernel.clientThread());
        sprintKey = new SprintKeyState(kernel.clientThread());
        hudFixes = new HudFixRegistry(kernel.clientThread());
        screenshots = new ScreenshotRegistry(kernel.clientThread());
        cameraGlides = new CameraGlideRegistry(kernel.clientThread());
        farTerrain = new FarTerrainRegistry(kernel.clientThread());
        cameraZoom = new ZoomRegistry(kernel.clientThread(), kernel.events());
        socialPlayers = new SocialPlayerRegistry(kernel.clientThread());
        chatPeek = new ChatPeekRegistry(kernel.clientThread());
        chatMotion = new ChatMotionRegistry(kernel.clientThread(), System::nanoTime);
        steadyBlocks = new SteadyBlockRegistry(kernel.clientThread());
        inventoryParts = new InventoryPartRegistry(kernel.clientThread());
        screenEffects = new ScreenEffectRegistry(kernel.clientThread());
        shulkerLooks = new ShulkerLookRegistry(kernel.clientThread());
        blockOutlines = new BlockOutlineRegistry(kernel.clientThread(), values.publish(BlockOutlines.AVAILABLE));
        dropOutlines = new DropOutlineRegistry(kernel.clientThread());
        breakCracks = new BreakCrackRegistry(kernel.clientThread());
        dropSizes = new DropSizeRegistry(kernel.clientThread());
        bodyFades = new BodyFadeRegistry(kernel.clientThread());
        reeledItems = new ReeledItemRegistry(kernel.clientThread());
        groundItems = new GroundItemRegistry(kernel.clientThread());
        gameWindow = new GameWindowRegistry(kernel.clientThread());
        heldItems = new HeldItemRegistry(kernel.clientThread());
        smoothSwaps = new SmoothSwapRegistry(kernel.clientThread());
        itemFlourish = new ItemFlourishQueue(kernel.clientThread());
        headSizes = new HeadSizeRegistry(kernel.clientThread());
        cooldownShades = new CooldownShadeRegistry(kernel.clientThread(), errors);
        services.register(RenderLimits.class, renderLimits);
        richPresence = new PresenceRegistry(kernel.clientThread(), values, kernel.settings(), clock, errors);
        services.register(RichPresence.class, richPresence);
        cameraInput = new CameraLockRegistry(kernel.clientThread(), kernel.events()::post);
        services.register(CameraInput.class, cameraInput);
        toolKeys = new ToolKeyRegistry(kernel.clientThread());
        services.register(ToolKeys.class, toolKeys);
        services.register(BlockLooks.class, blockLooks);
        services.register(CameraViews.class, cameraViews);
        services.register(io.github.maltenn.skyblockultimate.api.world.SprintKey.class, sprintKey);
        services.register(HudFixes.class, hudFixes);
        services.register(Screenshots.class, screenshots);
        services.register(CameraGlides.class, cameraGlides);
        services.register(FarTerrain.class, farTerrain);
        services.register(CameraZoom.class, cameraZoom);
        services.register(SocialPlayers.class, socialPlayers);
        services.register(ChatPeek.class, chatPeek);
        services.register(ChatMotion.class, chatMotion);
        services.register(SteadyBlocks.class, steadyBlocks);
        services.register(InventoryParts.class, inventoryParts);
        inventoryColumn = new InventoryColumnRegistry(kernel.clientThread(), errors);
        services.register(InventoryColumn.class, inventoryColumn);
        menuKeys = new MenuKeyRegistry(kernel.clientThread(), errors);
        services.register(MenuKeys.class, menuKeys);
        services.register(ScreenEffects.class, screenEffects);
        services.register(ShulkerLooks.class, shulkerLooks);
        services.register(BlockOutlines.class, blockOutlines);
        services.register(DropOutlines.class, dropOutlines);
        services.register(BreakCracks.class, breakCracks);
        services.register(DropSizes.class, dropSizes);
        services.register(BodyFades.class, bodyFades);
        services.register(ReeledItems.class, reeledItems);
        services.register(GroundItems.class, groundItems);
        services.register(GameWindow.class, gameWindow);
        services.register(HeldItems.class, heldItems);
        services.register(SmoothSwaps.class, smoothSwaps);
        services.register(ItemFlourish.class, itemFlourish);
        services.register(HeadSizes.class, headSizes);
        services.register(CooldownShades.class, cooldownShades);
        waypoints = new WaypointStore(kernel.clientThread(), configDir.resolve("waypoints.json"), io, problems);
        waypoints.load();
        waypoints.follow(values);
        services.register(Waypoints.class, waypoints);
        paths = new WalkedPathBook(kernel.clientThread(), values, kernel.scheduler()::scopedTo, clock,
                configDir.resolve("paths"), io, problems);
        services.register(WalkedPaths.class, paths);
        var guideLines = new GuideLineOrder(kernel.clientThread(), kernel.features(), kernel.scheduler().scopedTo(OWNER));
        services.register(GuideLines.class, guideLines);
        doing = new DoingState(kernel.clientThread(), kernel.features(), kernel.scheduler().scopedTo(OWNER), clock, values);
        doing.setApplied(() -> {
            worldShapes.setShown(doing::wants);
            waypoints.setShown(doing::wants);
            guideLines.setShown(doing::wants);
        });
        services.register(Doing.class, doing);
        custom = new CustomContent(kernel.clientThread(), values, alerts, clock, errors,
                configDir.resolve("custom.json"), io, problems);
        custom.load();
        custom.start(kernel.events(), triggers, hud, chatFilter);
        custom.setPaused(kernel.pause().paused());
        kernel.settings().onChange(PauseGate.SWITCH, custom::setPaused);
    }

    /** Where alert chat lines and sounds go; set by the platform. */
    public void setOutput(ClientOutput output) {
        alerts.setOutput(output);
    }

    public void setPlayerPosition(PlayerPosition source) {
        position = Objects.requireNonNull(source);
    }

    /** Set its sources and tell it what changed. */
    public WalkedPathBook walkedPaths() {
        return paths;
    }

    public void setFooting(Footing source) {
        paths.setFooting(source);
    }

    /** Corrections to the ways that come with the mod, from the data repository. */
    public void setWayFixes(java.util.List<io.github.maltenn.skyblockultimate.core.data.WayFix> fixes) {
        paths.setWayFixes(fixes);
    }

    public void setVisibleBlocks(VisibleBlocks source) {
        visible = Objects.requireNonNull(source);
    }

    public void setDungeonMaps(DungeonMaps source) {
        maps = Objects.requireNonNull(source);
    }

    public void setParticles(Particles source) {
        particles = Objects.requireNonNull(source);
    }

    public void setTooltipScroll(TooltipScroll source) {
        tooltipScroll = Objects.requireNonNull(source);
    }

    public void setSounds(Sounds source) {
        sounds = Objects.requireNonNull(source);
    }

    public void setParty(Party source) {
        party = Objects.requireNonNull(source);
    }

    public void setBlockChanges(BlockChanges source) {
        blockChanges = Objects.requireNonNull(source);
    }

    /** Set its source and tick it. */
    public GroundReader ground() {
        return ground;
    }

    public void setWornLooks(WornLooks source) {
        wornLooks = Objects.requireNonNull(source);
    }

    public void setInventory(InventoryQuery query) {
        inventory = Objects.requireNonNull(query);
    }

    /** Call once per client tick. */
    public void tick() {
        alerts.pollSounds();
        richPresence.tick();
        trackers.tick();
        pets.tick();
        quivers.tick();
        waypoints.tick();
        custom.tick();
        slotOverlays.tick();
        menuPanels.tick();
    }

    /** Saves everything pending, on the calling thread. For shutdown. */
    public void flush() {
        flushAll(List.of(trackers::flush, pets::flush, itemLooks::flush, textRewrites::flush, glossaries::flush, quivers::flush,
                waypoints::flush, paths::flush, custom::flush));
    }

    /** One that fails must not cost the player the data of the others. */
    static void flushAll(List<Runnable> stores) {
        RuntimeException failed = null;
        for (Runnable store : stores) {
            try {
                store.run();
            } catch (RuntimeException e) {
                if (failed == null) failed = e;
                else failed.addSuppressed(e);
            }
        }
        if (failed != null) throw failed;
    }

    public TriggerRegistry triggers() {
        return triggers;
    }

    public AlertCenter alerts() {
        return alerts;
    }

    /** Who plays: before the first join, and at every join after it, in case the player changed the account. */
    public void account(UUID id) {
        boolean other = account != null && !account.equals(id);
        account = id;
        owners.account(id);
        trackers.setAccount(id);
        if (other) AcrossWarps.accountChanged(values);
    }

    /** The id this profile name had last for the account that plays, or null. */
    public String profileId(String name) {
        return trackers.account(PROFILES).label(name).orElse(null);
    }

    /** Remembers it over a restart of the game too. */
    public void profileId(String name, String id) {
        if (!id.equals(profileId(name))) trackers.account(PROFILES).setLabel(name, id);
    }

    /**
     * The key for what is kept of this profile: its id, or one of its own for a second account in the same co-op. Null
     * while that cannot be told. Until then nothing is counted for any profile.
     */
    public String profileKey(String id) {
        String key = owners.key(id);
        if (key == null) {
            trackers.setProfile(Optional.empty());
            if (owners.stuck(id) && toldApart.add(id)) {
                alerts.chat("Your saved numbers for this profile wait: " + id
                        + ".owner in config/skyblockultimate/trackers cannot be read. Restart the PC, or close the program that uses it.");
            }
            return null;
        }
        if (Profiles.isMember(key) && !trackers.saved(key) && toldApart.add(key)) {
            alerts.ownButton("Another account on this PC has the saved numbers of this profile. Yours start now.",
                    "Copy theirs", "/sbu tracker copy");
        }
        return key;
    }

    public TrackerStore trackers() {
        return trackers;
    }

    public NameTagTextRegistry nameTagText() {
        return nameTagText;
    }

    public TooltipRegistry tooltips() {
        return tooltips;
    }

    public SlotOverlayRegistry slotOverlays() {
        return slotOverlays;
    }

    public SignSuggestionRegistry signSuggestions() {
        return signSuggestions;
    }

    public TextInputRegistry textInputs() {
        return textInputs;
    }

    public CommandAliasRegistry commandAliases() { return commandAliases; }
    public MenuButtonRegistry menuButtons() { return menuButtons; }
    public RadialRegistry radialMenus() { return radialMenus; }
    public ShareRegistry shareOffers() { return shareOffers; }

    public HelpRegistry helpOffers() { return helpOffers; }
    public PromptRegistry promptKeys() { return promptKeys; }
    public CommandOfferRegistry commandOffers() { return commandOffers; }

    public ModCommandRegistry modCommands() { return modCommands; }

    /** The platform's screen for ranked lists. Without one the service answers false. */
    public void installRankedPages(RankedPages pages) { rankedPages = pages; }

    /** The screen for saved marks, which only the game window has. */
    public void installListEditor(ListEditor editor) { listEditor = editor; }

    /** The menu for what the player does now, which only the game window has. */
    public void installActivityMenu(ActivityMenu menu) { activityMenu = menu; }

    /** The picture of the islands with their warps, which only the game window has. */
    public void installWarpScreen(WarpScreen screen) { warpScreen = screen; }

    public void registerPrices(Kernel kernel, Prices prices) {
        kernel.services().register(Prices.class, prices);
        var graph = new CraftGraph(recipes, prices);
        kernel.services().register(CraftCosts.class, graph);
        var settings = kernel.settings();
        Runnable apply = () -> graph.configure(settings.get(CraftCosts.BUY).equals("order"),
                settings.get(CraftCosts.DEPTH).intValue(), settings.get(CraftCosts.FORGE));
        apply.run();
        settings.onChange(CraftCosts.BUY, ignored -> apply.run());
        settings.onChange(CraftCosts.DEPTH, ignored -> apply.run());
        settings.onChange(CraftCosts.FORGE, ignored -> apply.run());
        kernel.events().subscribe(OWNER, PricesUpdated.class, EventPriority.NORMAL, ignored -> graph.invalidate());
    }

    public RecipeRegistry recipes() { return recipes; }

    public MenuSearchState menuSearch() {
        return menuSearch;
    }

    public MenuPanelRegistry menuPanels() {
        return menuPanels;
    }

    public ChatDisplayRegistry chatDisplay() { return chatDisplay; }
    public io.github.maltenn.skyblockultimate.core.text.TextRewriteStore textRewrites() { return textRewrites; }

    /** SkyBlock's phrases in the player's language. */
    public io.github.maltenn.skyblockultimate.core.text.GlossaryStore glossaries() { return glossaries; }
    public ChatFilterRegistry chatFilter() {
        return chatFilter;
    }
    public SidebarLineRegistry sidebarLines() { return sidebarLines; }
    public DisplayMaskRegistry displayMasks() {
        return displayMasks;
    }

    public ItemGuardRegistry itemGuard() {
        return itemGuard;
    }

    public MenuScaleRegistry menuScale() { return menuScale; }

    public HeldLayerState hudLayer() { return hudLayer; }
    public io.github.maltenn.skyblockultimate.core.hud.MomentStage moments() { return moments; }
    public io.github.maltenn.skyblockultimate.core.hud.VanillaMoves hudParts() { return hudParts; }

    public RenderLimitRegistry renderLimits() {
        return renderLimits;
    }

    public PresenceRegistry richPresence() { return richPresence; }

    public CameraLockRegistry cameraInput() {
        return cameraInput;
    }

    public ToolKeyRegistry toolKeys() {
        return toolKeys;
    }

    public ChatPeekRegistry chatPeek() { return chatPeek; }
    public ChatMotionRegistry chatMotion() { return chatMotion; }

    public BlockLookRegistry blockLooks() { return blockLooks; }

    public CameraViewRegistry cameraViews() { return cameraViews; }
    public SprintKeyState sprintKey() { return sprintKey; }
    public HudFixRegistry hudFixes() { return hudFixes; }
    public ScreenshotRegistry screenshots() { return screenshots; }
    public CameraGlideRegistry cameraGlides() { return cameraGlides; }

    public FarTerrainRegistry farTerrain() { return farTerrain; }

    public SocialPlayerRegistry socialPlayers() {
        return socialPlayers;
    }

    public ZoomRegistry cameraZoom() {
        return cameraZoom;
    }

    public SteadyBlockRegistry steadyBlocks() {
        return steadyBlocks;
    }

    public InventoryPartRegistry inventoryParts() {
        return inventoryParts;
    }

    public InventoryColumnRegistry inventoryColumn() {
        return inventoryColumn;
    }

    public MenuKeyRegistry menuKeys() {
        return menuKeys;
    }

    public ScreenEffectRegistry screenEffects() {
        return screenEffects;
    }

    public ShulkerLookRegistry shulkerLooks() {
        return shulkerLooks;
    }

    public BlockOutlineRegistry blockOutlines() {
        return blockOutlines;
    }

    public GameWindowRegistry gameWindow() {
        return gameWindow;
    }

    public HeldItemRegistry heldItems() {
        return heldItems;
    }

    public SmoothSwapRegistry smoothSwaps() { return smoothSwaps; }

    public DropOutlineRegistry dropOutlines() { return dropOutlines; }

    public BreakCrackRegistry breakCracks() { return breakCracks; }

    public BodyFadeRegistry bodyFades() { return bodyFades; }

    public ReeledItemRegistry reeledItems() { return reeledItems; }

    public DropSizeRegistry dropSizes() {
        return dropSizes;
    }

    public GroundItemRegistry groundItems() { return groundItems; }

    public ItemFlourishQueue itemFlourish() {
        return itemFlourish;
    }

    public HeadSizeRegistry headSizes() {
        return headSizes;
    }

    public CooldownShadeRegistry cooldownShades() {
        return cooldownShades;
    }

    public FigureRegistry figures() {
        return figures;
    }

    public DoingState doing() {
        return doing;
    }

    public WorldShapeRegistry worldShapes() {
        return worldShapes;
    }

    public MarkerLookRegistry markerLooks() {
        return markerLooks;
    }

    public WaypointStore waypoints() {
        return waypoints;
    }

    public CustomContent custom() {
        return custom;
    }
}
