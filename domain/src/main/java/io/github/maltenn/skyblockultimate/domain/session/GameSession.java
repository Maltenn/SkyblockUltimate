package io.github.maltenn.skyblockultimate.domain.session;

import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.LobbyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.GuidePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.QuestPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.DungeonCopilotPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.StarlynPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.AbiphonePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.FrogMaskPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.TreeGiftPatterns;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyRole;
import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.item.GardenIconPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.CorpsePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.MetalPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.DancePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.DungeonBossPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.TitleShown;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.BorderWarning;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HollowsPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.PickobulusPatterns;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ActionBarReceived;
import io.github.maltenn.skyblockultimate.api.feature.GameContextLeaving;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.HubPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.SwitchPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.ClockPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.GummyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.CenturyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.FruitBowlPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.StonksPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.domain.actionbar.ActionBarState;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.menu.MenuState;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.menu.ProgressState;
import io.github.maltenn.skyblockultimate.domain.pet.PetReader;
import io.github.maltenn.skyblockultimate.domain.profile.ProfileState;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarParser;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarState;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.tab.TabListParser;
import io.github.maltenn.skyblockultimate.domain.tab.TabPatterns;
import io.github.maltenn.skyblockultimate.domain.tab.TabState;
import io.github.maltenn.skyblockultimate.domain.text.FactoryCatalog;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.domain.text.UnparsedReport;
import io.github.maltenn.skyblockultimate.domain.world.BiteMarker;
import io.github.maltenn.skyblockultimate.domain.world.MinedBlocks;
import io.github.maltenn.skyblockultimate.domain.world.MobReader;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import java.time.InstantSource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Turns the fact stream into the current game state, on the client thread.
 *
 * <p>It owns the {@link GameContext} that drives feature activation (from the Hypixel Mod API,
 * never from the scoreboard), chat dispatch, the published {@link Values}, the latest raw
 * snapshots, and the typed readers of docs/architecture.md section 5.2: sidebar, tab list, menus
 * and profile. Their text patterns are in one {@link PatternCatalog}, correctable from the data
 * repository through {@link #setPatternOverrides}. A reader that throws is reported and skipped;
 * it never stops the other readers or the game. The readers run only on SkyBlock.
 *
 * <p>The typed state is offered to features as the {@link SkyblockState} service.
 */
public final class GameSession {
    private static final Id SIDEBAR = Id.of("domain.sidebar");
    private static final Id TAB = Id.of("domain.tab");
    private static final Id MENU = Id.of("domain.menu");
    private static final Id ACTION_BAR = Id.of("domain.actionbar");
    private static final Id MOBS = Id.of("domain.mobs");
    private static final Id BLOCKS = Id.of("domain.blocks");

    private final Kernel kernel;
    private final ChatDispatcher chat;
    private final ValueRegistry values;
    private final PatternCatalog patterns = new PatternCatalog();
    private final UnparsedReport unparsed = new UnparsedReport();
    private final SidebarState sidebar;
    private final TabState tab;
    private final MenuState menus;
    private final ProgressState progress;
    private final ProfileState profile;
    private final ActionBarState actionBarState;
    private final MobState mobs;
    private final MinedBlocks minedBlocks;
    private final PublishedValues contextValues;
    private final PublishedValues networkValues;
    private String environment;
    private boolean alpha;
    private boolean footerChecked;
    private boolean sidebarAlpha;
    private int alphaFromFooter;

    private boolean fresh = true;
    private PartyInfo party;
    private boolean onHypixel;
    private Facts.Location location;
    private GameContext context = GameContext.NOWHERE;
    /** Another player's island or Garden, from the sidebar title. */
    private boolean visiting;
    /** This connection's sidebar has shown a title: whose island this is, is known. */
    private boolean titleSeen;
    /** The sidebar of this connection arrived without its title, which follows in a moment. */
    private boolean titleAwaited;
    /** Ends the wait of a tab list held back until the title. */
    private Subscription tabHeld;
    private Facts.Scoreboard scoreboard = new Facts.Scoreboard(GameText.EMPTY, List.of());
    private Facts.TabList tabList = new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of());
    private Optional<String> profileName = Optional.empty();
    private Optional<String> profileId = Optional.empty();
    private GameText actionBar = GameText.EMPTY;
    private Facts.MenuOpened menu;
    private Facts.MenuContents menuContents;
    private long factsSeen;

    private long partyTime() {
        InstantSource clock;
        try {
            clock = kernel.services().get(InstantSource.class);
        } catch (IllegalStateException missingClock) {
            // Reader-only recording replays have no StandardServices or session clock.
            return 0;
        }
        return clock.millis();
    }

    public GameSession(Kernel kernel, ChatDispatcher chat) {
        this.kernel = Objects.requireNonNull(kernel);
        this.chat = Objects.requireNonNull(chat);
        // The session provides the published game state, so it also provides the service for it.
        this.values = new ValueRegistry(kernel.clientThread());
        values.guardWith(kernel.features());
        kernel.services().register(Values.class, values);

        SidebarPatterns.register(patterns);
        TabPatterns.register(patterns);
        MenuTypes.register(patterns);
        FactoryCatalog.register(patterns);
        io.github.maltenn.skyblockultimate.domain.text.KuudraPerkCatalog.register(patterns);
        ProfileState.register(patterns);
        ActionBarState.register(patterns);
        io.github.maltenn.skyblockultimate.domain.bossbar.BossBarText.register(patterns);
        MobReader.register(patterns);
        BiteMarker.register(patterns);
        ChatPatterns.register(patterns);
        patterns.observed("SkyHanni NonGodPotEffect.kt (SMOLDERING)", GummyPatterns.GUMMY);
        patterns.observed("Skysoft item_list/items.json and recorded Slayer weapon lore", GummyPatterns.WEAPON);
        patterns.observed("SkyHanni StockOfStonkFeature.kt", StonksPatterns.TITLE, StonksPatterns.RANK,
                StonksPatterns.MINIMUM, StonksPatterns.BID, StonksPatterns.ENDS);
        patterns.observed("SkyHanni StonksAuctionTimer.kt", StonksPatterns.PLACED, StonksPatterns.RAISED);
        patterns.unverified(StonksPatterns.EVERYONE, StonksPatterns.POSITION);
        patterns.observed("SkyHanni CompactStarlynSisters.kt / Feesh FishingProfitTracker.kt", StarlynPatterns.BRACKET);
        patterns.observed("SkyHanni CompactStarlynSisters.kt", StarlynPatterns.POINTS, StarlynPatterns.BEST,
                StarlynPatterns.PREVIOUS, StarlynPatterns.CLAIM, StarlynPatterns.COLLECTION, StarlynPatterns.SWEEP,
                StarlynPatterns.RECORD, StarlynPatterns.KEEP);
        patterns.observed("SkyHanni 9.8.0 ScoreboardPattern.kt agathas-contest / miriasContestPattern", StarlynPatterns.TIMER);
        patterns.observed("SkyHanni TabWidget.kt", StarlynPatterns.WIDGET);
        patterns.observed("SkyHanni PowderMiningChatFilter.kt", PayoutPatterns.FOUND, PayoutPatterns.OPENED,
                PayoutPatterns.LOOT, PayoutPatterns.REWARD, PayoutPatterns.PICKED, PayoutPatterns.LOOTED, PayoutPatterns.POWER);
        patterns.observed("SkyHanni CompactJacobClaim.kt", PayoutPatterns.CLAIM_OPEN, PayoutPatterns.CLAIM_CONTEST,
                PayoutPatterns.CLAIM_TICKET, PayoutPatterns.CLAIM_MEDAL, PayoutPatterns.CLAIM_BITS,
                PayoutPatterns.CLAIM_BOOK, PayoutPatterns.CLAIM_OVERCLOCKER);
        patterns.observed("SkyHanni CompactBingoChat.kt", PayoutPatterns.SKILL_UP, PayoutPatterns.SKYBLOCK_UP, PayoutPatterns.LEVEL_STEP,
                PayoutPatterns.COLLECTION_UP, PayoutPatterns.UNLOCK, PayoutPatterns.RECIPE);
        patterns.observed("live recording 2026-12-30, kept on Marc's PC", PayoutPatterns.SKYBLOCK_LEVEL);
        patterns.observed("SkyHanni CrystalNucleusChatFilter.kt", NucleusPatterns.PROFESSOR, NucleusPatterns.VAULT,
                NucleusPatterns.EXPLORE, MetalPatterns.PICKUP);
        patterns.observed("SBO MessageHider.kt / ChatSettings.kt", PayoutPatterns.SPADE);
        patterns.observed("SkyHanni CompactJacobClaim.kt / PowderMiningChatFilter.kt", PayoutPatterns.CLAIM_REWARDS);
        patterns.observed("SkyHanni ExperimentationTableApi.kt / CompactExperimentRewards.kt",
                PayoutPatterns.CLAIMED, PayoutPatterns.DROP, PayoutPatterns.ENCHANTING_XP);
        patterns.observed("SkyHanni HoppityCallWarning.kt hoppity.call.init.colorless", AbiphonePatterns.HOPPITY);
        patterns.observed("SkyHanni HoppityCallWarning.kt hoppity.call.pickup.colorless", AbiphonePatterns.PICKUP);
        patterns.unverified(AbiphonePatterns.OTHER);
        patterns.observed("SkyHanni HoppityEggsManager.kt hoppity.visitor.accepted", HoppityEggPatterns.VISITOR);
        patterns.observed("SkyHanni HoppityEggsManager.kt rabbit.found.new", HoppityEggPatterns.NEW);
        patterns.observed("SkyHanni CFBarnManager.kt rabbit.crushed", HoppityEggPatterns.CRUSHED);
        patterns.observed("SkyHanni HoppityRabbitTheFishChecker.kt inventory.mealegg.name", HoppityEggPatterns.TITLE);
        patterns.observed("SkyHanni HoppityRabbitTheFishChecker.kt item.rabbitthefish", HoppityEggPatterns.FISH);
        patterns.observed("SkyHanni HoppityRabbitTheFishChecker.kt inventory.mealegg.continue", HoppityEggPatterns.FACTORY);
        patterns.observed("SkyHanni HoppityEventSummary.kt rabbit.thefish", HoppityEggPatterns.TAKEN);
        patterns.observed("SkyHanni misc.frogmask description.active / Skysoft items.json FROG_MASK",
                FrogMaskPatterns.REGION);
        patterns.observed("SkyHanni ForagingTrackerLegacy.kt", TreeGiftPatterns.BORDER, TreeGiftPatterns.REWARDS,
                TreeGiftPatterns.LOOT, TreeGiftPatterns.CHANCE, TreeGiftPatterns.BONUS, TreeGiftPatterns.DROP,
                TreeGiftPatterns.BOOK, TreeGiftPatterns.PHANTOM);
        patterns.unverified(TreeGiftPatterns.MULTIPLE, TreeGiftPatterns.VARIANT, TreeGiftPatterns.DESERT,
                TreeGiftPatterns.HELIX, TreeGiftPatterns.RUNE);
        patterns.observed("SkyHanni DungeonCopilot.kt countdownPattern", DungeonCopilotPatterns.COUNTDOWN);
        patterns.observed("SkyHanni DungeonCopilot.kt is now ready", DungeonCopilotPatterns.READY);
        patterns.observed("Skyblocker DojoManager.java START_MESSAGE", DojoPatterns.START);
        patterns.observed("Skyblocker DojoManager.java TEST_OF_PATTERN", DojoPatterns.TEST);
        patterns.observed("Skyblocker DojoManager.java CHALLENGE_FINISHED_REGEX", DojoPatterns.END);
        patterns.observed("Skyblocker Area.java DOJO", DojoPatterns.AREA);
        patterns.observed("SkyHanni 9.8.0 ScoreboardPattern.kt dojochallenge", DojoPatterns.CHALLENGE);
        patterns.observed("SkyHanni 9.8.0 ScoreboardPattern.kt dojodifficulty", DojoPatterns.DIFFICULTY);
        patterns.observed("SkyHanni 9.8.0 ScoreboardPattern.kt dojopoints", DojoPatterns.POINTS);
        patterns.observed("SkyHanni 9.8.0 ScoreboardPattern.kt dojotime", DojoPatterns.TIME);
        patterns.observed("SkyHanni CrystalNucleusChatFilter.kt", GuidePatterns.NPC);
        patterns.unverified(GuidePatterns.IKE_NOT_YET);
        patterns.observed("SkyHanni SkillApi.kt", GuidePatterns.TAB_SKILL, GuidePatterns.MENU_SKILL);
        patterns.observed("SkyHanni SlayerApi.kt", GuidePatterns.SLAYER_STARTED);
        patterns.observed("Skyblocker SlayerManager.java", GuidePatterns.SLAYER_DONE);
        patterns.observed("SkyHanni KuudraApi.kt chat.complete", GuidePatterns.KUUDRA_DOWN);
        patterns.observed("live recording 2026-12-14", QuestPatterns.CHAPTERS, QuestPatterns.QUEST_LOG, QuestPatterns.CHAPTER, QuestPatterns.COUNT,
                QuestPatterns.NOT_BEGUN, QuestPatterns.STEP, QuestPatterns.MORE, QuestPatterns.STARTED);
        patterns.observed("live recording 2026-12-30", QuestPatterns.OBJECTIVE_DONE, QuestPatterns.OBJECTIVE_QUEST);
        patterns.unverified(QuestPatterns.COMPLETED, QuestPatterns.TASK_DONE);
        patterns.observed("Skyblocker DungeonManager.java, Odin ExtraStats.kt", InFight.TEAM_SCORE);
        patterns.observed("SkyHanni DojoRankDisplay.kt inventoryName", DojoPatterns.MENU);
        patterns.observed("SkyHanni DojoRankDisplay.kt inventory.dojo.rankdisplay.name", DojoPatterns.TEST_ITEM);
        patterns.observed("SkyHanni DojoRankDisplay.kt inventory.dojo.rankdisplay.rank", DojoPatterns.RANK);
        patterns.observed("Skyblocker DisciplineTestHelper.java SWORD_TO_NAME_LOOKUP", DojoPatterns.SWORD);
        patterns.unverified(DojoPatterns.PROTECTION);
        patterns.observed("SkyHanni damageindicator/MobFinder.kt (handleChat)", DungeonBossPatterns.DEATH);
        patterns.observed("Skyblocker Area.java, SkyHanni RiftApi.kt", DancePatterns.AREA);
        patterns.observed("SkyHanni DanceRoomHelperConfig.kt (title wording)", DancePatterns.CHEER);
        patterns.unverified(DancePatterns.START, DancePatterns.STEP);
        io.github.maltenn.skyblockultimate.domain.command.CompletionLearner.register(patterns);
        patterns.observed("SBO Pickuplog.kt, Skyblocker SackMessagePrice.java, SkyHanni SackApi.kt", SackPatterns.SUMMARY);
        patterns.observed("SkyHanni HubSelectorCapacityHighlight.kt", HubPatterns.PLAYERS);
        patterns.unverified(HubPatterns.HERE);
        patterns.observed("live recording 2026-12-14_09-51-05, SkyblockTweaks MenuHighlights.java", SwitchPatterns.OFF, SwitchPatterns.ON, SwitchPatterns.DONE);
        patterns.observed("SkyHanni FruitBowlFeatures.kt misc.fruit-bowl", FruitBowlPatterns.ASKED,
                FruitBowlPatterns.DUPLICATE, FruitBowlPatterns.ADDED, FruitBowlPatterns.COMPLETE,
                FruitBowlPatterns.MISSING, FruitBowlPatterns.NAMES);
        patterns.observed("SkyHanni PresentWaypoints.kt event.lobby.waypoint.presents",
                LobbyPatterns.ALL.toArray(TextPattern[]::new));
        patterns.observed("SkyHanni CenturyPartyInvitation.kt misc.century-party-invitation", CenturyPatterns.MISSING,
                CenturyPatterns.COLOR, CenturyPatterns.PLAYER);
        patterns.observed("SkyHanni Year400Features.kt event.anniversary-celebration.400.team-finder",
                CenturyPatterns.TEAM, CenturyPatterns.FULL);
        patterns.observed("SkyHanni EnchantedClockHelper.kt (names of the six boosts, from SkyHanni-REPO misc/EnchantedClock.json)", ClockPatterns.ACTIVITY);
        patterns.observed("SkyHanni EnchantedClockHelper.kt", ClockPatterns.USED, ClockPatterns.STATUS, ClockPatterns.COOLDOWN);
        patterns.observed("SkyHanni SackApi.kt", SackPatterns.ROW, SackPatterns.MORE);
        patterns.observed("Skyblocker SackMessagePrice.java", SackPatterns.HEADER);
        patterns.observed("SkyHanni CorpseFinder.kt mining.glacitemineshaft.tabwidgetcorpse", CorpsePatterns.STATUS);
        patterns.observed("SkyHanni CorpseLoot.kt, Skyblocker CorpseProfitTracker.java", CorpsePatterns.ALL.toArray(TextPattern[]::new));
        patterns.observed("SkyHanni CrystalNucleusChatFilter.kt", NucleusPatterns.HEADER, NucleusPatterns.NAME,
                NucleusPatterns.PLACED, NucleusPatterns.KEEPER, NucleusPatterns.NPC);
        patterns.observed("SkyHanni MetalDetectorSolver.kt, CrystalNucleusChatFilter.kt, Skyblocker MetalDetector.java",
                MetalPatterns.FOUND);
        patterns.observed("SkyHanni CrystalNucleusApi.kt", NucleusPatterns.BUNDLE);
        patterns.observed("SkyHanni data/MiningApi.kt pickobulus.fail", PickobulusPatterns.NONE);
        patterns.observed("Skyblocker utils/ItemAbility.java, live recording 2026-12-17", PickobulusPatterns.HEADER);
        patterns.observed("Skyblocker WishingCompassSolver.java", NucleusPatterns.STATUS);
        patterns.observed("Skyblocker CrystalsLocationsManager.java, CrystalsLocationManagerTest.java (coordinate shapes); SkyHanni PlayerChatManager.kt (party envelope)", NucleusPatterns.SHARE);
        patterns.observed("Skyblocker CrystalsLocationsManager.java and MiningLocationLabel.java, SkyHanni DiscordLocationKey.kt, Skysoft SkyBlockLocationCatalog.kt", HollowsPatterns.AREA);
        patterns.observed("Skyblocker MiningLocationLabel.java (linked messages)", HollowsPatterns.NPC);
        patterns.observed("SkyHanni MobHighlight.kt", HollowsPatterns.CORLEONE);
        patterns.observed("SkyHanni MiningApi.kt heat.scoreboard", HollowsPatterns.HEAT);
        patterns.observed("SkyHanni EssenceShopHelper.kt", EssencePatterns.TITLE, EssencePatterns.HEADER);
        patterns.observed("Skyblocker EssenceShopPrice.java", EssencePatterns.COST);
        patterns.observed("SkyHanni LoreCostUtils.kt", EssencePatterns.LABEL);
        patterns.observed("Skyblocker EssenceShopAdder.java / SkyHanni EssenceShopHelper.kt", EssencePatterns.DONE);
        patterns.observed("SkyHanni CurrencyApi.kt", EssencePatterns.TAB);
        patterns.observed("SkyHanni GardenLevelDisplay.kt", GardenIconPatterns.NEXT, GardenIconPatterns.BAR,
                GardenIconPatterns.GAIN);
        // Seen on a Garden at its highest level, in Desk, Farming Skill and Garden Levels. No mod matches the icon line.
        for (var pattern : List.of(GardenIconPatterns.MENU, GardenIconPatterns.NAME, GardenIconPatterns.MAX,
                GardenIconPatterns.OVERFLOW, GardenIconPatterns.ICON)) {
            patterns.add(pattern, Confidence.OBSERVED, "live recording 2026-12-14_09-51-05");
        }
        patterns.observed("SkyHanni GardenApi.kt", GardenIconPatterns.TOOLKIT);
        patterns.observed("SkyHanni PestApi.kt stereo", GardenIconPatterns.STEREO,
                GardenIconPatterns.PLAYING, GardenIconPatterns.ACTIVE);
        patterns.observed("Skyblocker VacuumCache.java", GardenIconPatterns.STOP);
        patterns.observed("Skyblocker StereoHarmonyHelper.java", GardenIconPatterns.PEST);
        this.profile = new ProfileState(new PublishedValues(values), kernel.events());
        this.sidebar = new SidebarState(
                new SidebarParser(patterns), new PublishedValues(values), kernel.events(), unparsed);
        this.tab = new TabState(
                new TabListParser(patterns), new PublishedValues(values), kernel.events(), profile, unparsed);
        this.menus = new MenuState(patterns, new PublishedValues(values), kernel.events(), unparsed);
        this.progress = new ProgressState(patterns, new PublishedValues(values));
        this.actionBarState = new ActionBarState(patterns, new PublishedValues(values), kernel.events());
        this.contextValues = new PublishedValues(values);
        this.networkValues = new PublishedValues(values);
        this.mobs = new MobState(new MobReader(patterns), kernel.events());
        actionBarState.onCombatXp(mobs::combatXpShown);
        kernel.services().register(Mobs.class, mobs);
        this.minedBlocks = new MinedBlocks(kernel.events()::post, () -> kernel.events().hasSubscribers(BlockMined.class));
        kernel.events().subscribe(BLOCKS, BlockBroken.class, EventPriority.NORMAL,
                broken -> minedBlocks.predicted(broken.block(), broken.position(), broken.atMillis()));
        profile.listen(chat);
        values.observe(SkyblockValues.PROFILE, next -> {
            if (profileName.isPresent()) {
                tab.forgetWidget("Commissions");
            }
            profileName = next;
        });
        values.observe(SkyblockValues.PROFILE_ID, next -> {
            if (profileId.isPresent()) {
                tab.forgetWidget("Commissions");
            }
            profileId = next;
            guard(MENU, "progress", () -> progress.profile(next));
        });
        new PetReader(patterns, kernel.events(), chat, () -> tabList);
        kernel.services().register(SkyblockState.class, new SkyblockState() {
            @Override
            public void reportUnparsed(String source, String text) {
                unparsed.add(source, text);
            }

            @Override
            public Pattern compiled(TextPattern pattern) {
                return patterns.compiled(pattern);
            }

            @Override
            public Optional<PartyInfo> party() {
                return Optional.ofNullable(party);
            }

            @Override
            public Sidebar sidebar() {
                return sidebar.sidebar();
            }

            @Override
            public TabList tabList() {
                return tab.tabList();
            }

            @Override
            public Optional<Menu> menu() {
                return menus.menu();
            }

            @Override
            public List<String> menuTooltip(int slot) {
                return menus.tooltip(slot);
            }

            @Override
            public List<String> struckLore(int slot) {
                return menus.struckLore(slot);
            }
        });
    }

    /** Turns a profile's id into the key its readings are kept under, or null to be asked again. Set it before the first join. */
    public void profileKeys(UnaryOperator<String> keys) {
        profile.keys(keys, again -> kernel.scheduler().scopedTo(ProfileState.OWNER).after(20, again));
    }

    /** Where the last id of each profile name is kept, so that a warp to a known profile need not wait for the chat line. */
    public void profileMemory(UnaryOperator<String> recall, BiConsumer<String, String> save) {
        profile.memory(recall, save);
    }

    /** Applies one fact. Must run on the client thread. */
    public void accept(Fact fact) {
        kernel.clientThread().check("GameSession.accept");
        factsSeen++;
        switch (fact) {
            case Facts.Connection connection -> {
                fresh = true;
                party = null;
                onHypixel = false;
                location = null;
                // Entering SkyBlock replays the latest tab. Never replay a previous connection's pet.
                tabList = new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of());
                menu = null;
                menuContents = null;
                guard(MENU, "menu", menus::close);
                updateContext();
                profile.disconnect();
                networkValues.withdrawAll();
                environment = null;
                alpha = false;
                footerChecked = false;
                sidebarAlpha = false;
                scoreboard = new Facts.Scoreboard(GameText.EMPTY, List.of());
                titleSeen = titleAwaited = false;
                dropHeldTab();
            }
            case Facts.PartyInfo info -> {
                if (onHypixel) {
                    party = new PartyInfo(info.inParty(), info.members().stream()
                            .map(m -> new PartyMember(m.uuid(), PartyRole.valueOf(m.role()), m.self())).toList(),
                            partyTime());
                    kernel.events().post(new PartyChanged(party));
                }
            }
            case Facts.HypixelHello hello -> {
                environment = hello.environment();
                networkValues.set(SkyblockValues.ENVIRONMENT, environment.toLowerCase(Locale.ROOT));
                setNetwork(sidebarAlpha || !"PRODUCTION".equals(environment));
                onHypixel = true;
                updateContext();
            }
            case Facts.Network n -> {
                if (onHypixel) {
                    kernel.events().post(new io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample(
                            n.atMillis(), n.windowMillis(), n.serverTicks(), n.tickGapMillis(), n.sinceTickMillis(),
                            n.firstTickId(), n.lastTickId(), n.gameTime(), n.gameTimeAtMillis(), n.pings(),
                            n.listedLatency(), n.clientGapMillis(), fresh, n.defaultClockTicks()));
                    fresh = false;
                }
            }
            case Facts.Heartbeat beat -> {
                if (onHypixel && kernel.events().hasSubscribers(ServerHeartbeat.class)) {
                    kernel.events().post(new ServerHeartbeat(beat.count(), beat.atMillis()));
                }
            }
            case Facts.Location newLocation -> {
                fresh |= location == null || !location.serverName().equals(newLocation.serverName());
                onHypixel = true;
                if (location != null && !Objects.equals(location.serverName(), newLocation.serverName())) {
                    guard(MOBS, "mobs", mobs::clear);
                    minedBlocks.clear();
                    kernel.events().post(new ServerChanged());
                    guard(TAB, "tab list", () -> tab.forgetWidget("Commissions"));
                    guard(TAB, "tab list", () -> tab.forgetWidget("Crystals"));
                    guard(TAB, "tab list", () -> tab.forgetWidget("Frozen Corpses"));
                }
                boolean moved = location == null || !location.serverName().equals(newLocation.serverName());
                location = newLocation;
                if ("limbo".equalsIgnoreCase(newLocation.serverName())) {
                    networkValues.set(SkyblockValues.LIMBO, true);
                } else {
                    networkValues.clear(SkyblockValues.LIMBO);
                }
                if (moved) guard(SIDEBAR, "sidebar", () -> sidebar.endLayout(newLocation.serverName()));
                String lobby = lobbyKind(newLocation);
                if (lobby.isEmpty()) networkValues.clear(SkyblockValues.LOBBY);
                else networkValues.set(SkyblockValues.LOBBY, lobby);
                updateContext();
                if (moved && context.onSkyblock()) {
                    guard(SIDEBAR, "sidebar", () -> sidebar.changeServer(newLocation.serverName()));
                }
            }
            case Facts.Title title -> {
                if (onHypixel && !title.text().plain().isBlank() && kernel.events().hasSubscribers(TitleShown.class)) {
                    long now = kernel.services().get(InstantSource.class).millis();
                    kernel.events().post(new TitleShown(title.text().plain(), title.subtitle(), now));
                }
            }
            case Facts.Border border -> {
                if (onHypixel && kernel.events().hasSubscribers(BorderWarning.class)) {
                    long now = kernel.services().get(InstantSource.class).millis();
                    kernel.events().post(new BorderWarning(border.initialize(), border.warningTime(),
                            border.warningBlocks(), now));
                }
            }
            case Facts.Chat line -> {
                if (line.actionBar()) {
                    actionBar = line.text();
                    if (context.onSkyblock()) {
                        guard(ACTION_BAR, "action bar", () -> actionBarState.accept(line.text().plain(), line.text().formatted()));
                        if (kernel.events().hasSubscribers(ActionBarReceived.class)) {
                            kernel.events().post(new ActionBarReceived(line.text().plain()));
                        }
                    }
                } else if (!line.text().plain().startsWith(AlertCenter.CHAT_PREFIX)) {
                    // What the mod writes itself comes back here. A chat rule that writes the line it saw would
                    // otherwise start itself, forever and within one tick.
                    chat.dispatch(line.text().plain(), line.text().formatted());
                    if (onHypixel) {
                        kernel.events().post(new ChatReceived(line.text().plain(), line.hover()));
                    }
                }
            }
            case Facts.Scoreboard board -> {
                scoreboard = board;
                titleSeen |= !board.title().plain().isBlank();
                titleAwaited = !titleSeen;
                if (context.onSkyblock()) {
                    checkFooter(board);
                    guard(SIDEBAR, "sidebar", () -> sidebar.accept(board));
                    updateVisiting();
                    if (titleSeen) releaseTab();
                }
            }
            case Facts.TabList list -> {
                tabList = list;
                if (context.onSkyblock()) {
                    readTab();
                }
            }
            case Facts.MenuOpened opened -> {
                menu = opened;
                menuContents = null;
                if (context.onSkyblock()) {
                    guard(MENU, "menu", () -> menus.opened(opened));
                }
            }
            case Facts.MenuContents contents -> {
                if (menu != null && menu.containerId() == contents.containerId()) {
                    menuContents = contents;
                    guard(MENU, "menu", () -> menus.contents(contents));
                    guard(MENU, "progress", () -> menus.menu().ifPresent(progress::accept));
                }
            }
            case Facts.MenuClosed closed -> {
                if (menu != null && menu.containerId() == closed.containerId()) {
                    menu = null;
                    menuContents = null;
                }
                guard(MENU, "menu", () -> menus.closed(closed));
            }
            case Facts.Entities seen -> {
                if (context.onSkyblock()) {
                    guard(MOBS, "mobs", () -> mobs.accept(seen));
                }
            }
            default -> {
                // A fact type this version does not use yet (for example from a newer recording).
            }
        }
    }

    /** {@code bedwarslobby3} is a {@code bedwarslobby}. Empty outside lobbies. */
    private static String lobbyKind(Facts.Location location) {
        if (location.lobbyName() == null || "SKYBLOCK".equalsIgnoreCase(location.serverType())) return "";
        return location.lobbyName().strip().toLowerCase(Locale.ROOT).replaceFirst("\\d+$", "");
    }

    /**
     * On a private island or Garden the tab list comes about two ticks before the sidebar title that says
     * whose it is (live recording 2026-12-14). Wait for it, or the owner's pests, visitors and minions would
     * count as the player's own for that moment. Two seconds at most.
     */
    private void readTab() {
        String island = context.island().map(Islands::id).orElse("");
        if (titleAwaited && (island.equals("garden") || island.equals("private_island"))) {
            if (tabHeld == null) {
                tabHeld = kernel.scheduler().scopedTo(TAB).after(40, () -> {
                    titleAwaited = false;
                    releaseTab();
                });
            }
            return;
        }
        dropHeldTab();
        Facts.TabList list = tabList;
        guard(TAB, "tab list", () -> tab.accept(list));
    }

    private void releaseTab() {
        if (tabHeld != null) readTab();
    }

    private void dropHeldTab() {
        if (tabHeld != null) tabHeld.close();
        tabHeld = null;
    }

    /** A title that is blank for a moment keeps the last answer. */
    private void updateVisiting() {
        boolean next = values.get(SkyblockValues.GUEST).orElse(visiting);
        if (next == visiting) return;
        visiting = next;
        kernel.features().setContext(context());
    }

    private void setNetwork(boolean onAlpha) {
        alpha = onAlpha;
        networkValues.set(SkyblockValues.ALPHA, alpha);
        profile.network(alpha);
    }

    private void checkFooter(Facts.Scoreboard board) {
        if (alpha || footerChecked) return;
        Pattern alphaFooter = patterns.compiled(SidebarPatterns.FOOTER_ALPHA);
        Pattern footer = patterns.compiled(SidebarPatterns.FOOTER);
        for (GameText line : board.lines()) {
            String text = line.plain().strip().toLowerCase(Locale.ROOT);
            if (alphaFooter.matcher(text).matches()) {
                sidebarAlpha = true;
                alphaFromFooter++;
                setNetwork(true);
                return;
            }
            if (footer.matcher(text).matches()) footerChecked = true;
        }
    }

    /** Network diagnostics for the local status command. */
    public String networkStatus() {
        String network = sidebarAlpha ? "alpha (sidebar)" : alpha ? "alpha (" + environment + ")"
                : environment == null ? "unknown" : "production";
        return network + " | alphaFromFooter=" + alphaFromFooter;
    }

    private void updateContext() {
        GameContext next;
        if (!onHypixel) {
            next = GameContext.NOWHERE;
        } else if (location != null && "SKYBLOCK".equalsIgnoreCase(location.serverType())) {
            next = GameContext.skyblock(location.mode());
        } else {
            next = new GameContext(true, false, Optional.empty());
        }
        if (next.equals(context)) {
            return;
        }
        GameContext previous = context;
        kernel.events().post(new GameContextLeaving(previous));
        context = next;
        visiting = false;
        dropHeldTab();
        if (next.island().isPresent()) {
            contextValues.set(SkyblockValues.ISLAND, next.island().get());
        } else {
            contextValues.withdrawAll();
        }
        if (!next.onSkyblock()) {
            guard(SIDEBAR, "sidebar", sidebar::leaveSkyblock);
            guard(TAB, "tab list", tab::leaveSkyblock);
            guard(MENU, "menu", menus::leaveSkyblock);
            guard(MENU, "progress", progress::leaveSkyblock);
            guard(ACTION_BAR, "action bar", actionBarState::leaveSkyblock);
            guard(MOBS, "mobs", mobs::clear);
            minedBlocks.clear();
            profile.leaveSkyblock();
        } else if (previous.onSkyblock()) {
            guard(MOBS, "mobs", mobs::clear);
            minedBlocks.clear();
            guard(SIDEBAR, "sidebar", sidebar::changeIsland);
            guard(TAB, "tab list", tab::changeIsland);
            guard(TAB, "tab list", () -> tab.forgetWidget("Crystals"));
            guard(TAB, "tab list", () -> tab.forgetWidget("Frozen Corpses"));
            guard(TAB, "tab list", () -> tab.forgetWidget("Commissions"));
        } else {
            checkFooter(scoreboard);
            profile.enterSkyblock();
        }
        kernel.features().setContext(next);
        kernel.events().post(new GameContextChanged(previous, next));
        if (next.onSkyblock() && !previous.onSkyblock()) {
            // Sidebar and tab list can arrive before the location does: read what is already
            // showing. Not on an island change, where the snapshots still show the island just left.
            Facts.Scoreboard board = scoreboard;
            guard(SIDEBAR, "sidebar", () -> sidebar.accept(board));
            updateVisiting();
            readTab();
        }
    }

    /** Runs one reader step; an exception is reported against the reader and does not spread. */
    private void guard(Id reader, String during, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            kernel.features().report(reader, during, e);
        }
    }

    /**
     * Applies what the data repository says about patterns, for chat and for the sidebar, tab-list
     * and menu readers alike (docs/data-repo.md): replacement expressions, each with examples of the
     * new wording, and the kill switch's test for patterns that must match nothing. An override that
     * fails validation is ignored and the built-in expression stays in force. The corrections are
     * also applied process-wide through {@link TextPattern#applyRemote}, so they reach feature
     * patterns that are not in the catalogue.
     *
     * @param isDisabled true for pattern keys the kill switch turns off
     * @return the rejected overrides with the reason, for the debug report
     */
    public Map<Id, String> setPatternOverrides(Map<Id, PatternOverride> overrides, Predicate<Id> isDisabled) {
        kernel.clientThread().check("GameSession.setPatternOverrides");
        Map<Id, String> rejected = new LinkedHashMap<>(chat.setRemote(overrides, isDisabled));
        rejected.putAll(patterns.setRemote(overrides, isDisabled));
        // Features that match with a pattern constant directly (pattern.compiled()) see the same.
        rejected.putAll(TextPattern.applyRemote(overrides, isDisabled));
        return rejected;
    }

    /** Every built-in reader pattern with its confidence, for docs and the debug report. */
    public PatternCatalog patterns() {
        return patterns;
    }

    /** Text the readers did not recognise, for the debug report. */
    public UnparsedReport unparsed() {
        return unparsed;
    }

    /** Which blocks the player mined. The platform tells it what the player digs and what the server changes. */
    public MinedBlocks minedBlocks() {
        return minedBlocks;
    }

    /** The mob reader: {@code platform} asks it whether entities need reading. */
    public MobState mobs() {
        return mobs;
    }

    /** Every published piece of game state (docs/architecture.md section 8.1). */
    public Values values() {
        return values;
    }

    public GameContext context() {
        return context.visiting(visiting);
    }

    /** The last Hypixel Mod API location, if any. */
    public Optional<Facts.Location> location() {
        return Optional.ofNullable(location);
    }

    public Facts.Scoreboard scoreboard() {
        return scoreboard;
    }

    public Facts.TabList tabList() {
        return tabList;
    }

    public GameText actionBar() {
        return actionBar;
    }

    public Optional<Facts.MenuOpened> menu() {
        return Optional.ofNullable(menu);
    }

    public Optional<Facts.MenuContents> menuContents() {
        return Optional.ofNullable(menuContents);
    }

    /** Facts applied since startup, for the debug report. */
    public long factsSeen() {
        return factsSeen;
    }
}
