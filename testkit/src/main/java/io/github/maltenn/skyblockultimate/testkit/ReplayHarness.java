package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.link.Links;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.core.FeatureToggles;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.StandardServices;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.alert.ChatLine;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Runs modules against recorded facts without Minecraft, wired the same way as in the game:
 * kernel, chat dispatcher as the {@link ChatPatterns} service, and the game session. The calling
 * thread acts as the client thread.
 *
 * <p>Feature errors are collected in {@link #errors()} instead of shown to a player, so a test can
 * assert that a replay ran clean.
 */
public final class ReplayHarness {
    /** In a {@link CostMeter}: work the game does off the client thread. */
    public static final Id BACKGROUND = Id.of("core.background");
    private static final Id TESTKIT = Id.of("testkit");
    private final List<String> errors = new ArrayList<>();
    private final List<String> alerts = new ArrayList<>();
    private final List<String> hovers = new ArrayList<>();
    private final FixedPrices prices = new FixedPrices();
    private final RecordingLinks links = new RecordingLinks();
    private Optional<Election.Snapshot> election = Optional.empty();
    private final HudRuntime hud;
    private final StandardServices standard;
    private final Kernel kernel;
    private final ChatDispatcher chat;
    private final GameSession session;
    private final Scene scene = new Scene();
    private final List<String> said = new ArrayList<>();
    private final List<String> newsInChat = new ArrayList<>();
    private int profileFrom;
    private boolean profilesForgotten;
    private long tick;

    public ReplayHarness(ModuleDescriptor... modules) {
        this(FeatureToggles.defaults(), modules);
    }

    public ReplayHarness(FeatureToggles toggles, ModuleDescriptor... modules) {
        this(toggles, (Services) null, modules);
    }

    /**
     * A harness with every service the game offers features: the HUD (measuring text at a fixed
     * width), triggers, alerts, trackers and the player's custom content, with files in
     * {@code folder} and time from {@code clock}. Alerts are collected in {@link #alerts()}.
     */
    public static ReplayHarness withServices(Path folder, InstantSource clock, ModuleDescriptor... modules) {
        return new ReplayHarness(null, new Services(folder, clock), modules);
    }

    /** {@link #withServices(Path, InstantSource, ModuleDescriptor...)} with fixed toggles instead of the settings. */
    public static ReplayHarness withServices(Path folder, InstantSource clock, FeatureToggles toggles,
                                             ModuleDescriptor... modules) {
        return new ReplayHarness(toggles, new Services(folder, clock), modules);
    }

    /**
     * {@link #withServices(Path, InstantSource, ModuleDescriptor...)} with a moving HUD: cards fade out when nothing
     * happens, as in the game. The caller advances {@code motion} before each {@link HudRuntime#frame}.
     */
    public static ReplayHarness withMotion(Path folder, InstantSource clock, AnimationClock motion,
                                           ModuleDescriptor... modules) {
        return new ReplayHarness(null, new Services(folder, clock, motion), modules);
    }

    private record Services(Path folder, InstantSource clock, AnimationClock motion) {
        Services(Path folder, InstantSource clock) {
            this(folder, clock, null);
        }
    }

    private ReplayHarness(FeatureToggles toggles, Services services, ModuleDescriptor... modules) {
        kernel = toggles == null ? new Kernel(List.of(modules), this::recordError)
                : new Kernel(List.of(modules), toggles, this::recordError);
        chat = new ChatDispatcher(kernel.clientThread(), kernel.features());
        kernel.services().register(ChatPatterns.class, chat);
        session = new GameSession(kernel, chat);
        if (services != null) {
            hud = new HudRuntime(session.values(), new HudLayout(), new FixedWidthMeasurer(), Themes.VANILLA,
                    this::recordError, kernel.clientThread(), services.motion());
            kernel.services().register(Hud.class, hud);
            standard = new StandardServices(kernel, session.values(), hud, services.clock(), services.folder(),
                    ReplayHarness::background, problem -> errors.add("problem: " + problem));
            session.profileKeys(standard::profileKey);
            session.profileMemory(name -> profilesForgotten ? null : standard.profileId(name), standard::profileId);
            standard.setOutput(new ClientOutput() {
                @Override
                public void chat(String text) {
                    alerts.add("chat " + text);
                }

                @Override
                public void chat(String text, String hover) {
                    chat(text);
                    hovers.add(hover);
                }

                @Override
                public void button(String text, String button, String command) {
                    alerts.add("button " + text + " [" + button + "]");
                }

                @Override
                public void sound(Alerts.Sound sound) {
                    alerts.add("sound " + sound);
                }

                @Override
                public void attention() {
                    alerts.add("attention");
                }

                @Override
                public void notice(String text) {
                    alerts.add("title " + text);
                }

                @Override
                public void news(ChatLine line) {
                    newsInChat.add(line.feature() + ": " + line.text());
                }
            });
            standard.alerts().log().listen(entry -> {
                if (!entry.kind().equals("sound")) {
                    said.add(entry.feature() + " " + entry.kind() + ": " + entry.text());
                    if (entry.kind().equals("card")) {
                        alerts.add("card " + entry.text());
                    }
                }
            });
            session.values().observe(AlertCenter.TITLE, title -> title.ifPresent(t -> alerts.add("title " + t)));
            standard.registerPrices(kernel, prices);
            kernel.services().register(Links.class, links);
            kernel.services().register(Election.class, () -> election);
        } else {
            hud = null;
            standard = null;
        }
        kernel.features().refresh();
        kernel.events().subscribe(TESTKIT, InventorySnapshot.class, EventPriority.NORMAL, scene::items);
        kernel.events().subscribe(TESTKIT, WornSnapshot.class, EventPriority.NORMAL, scene::items);
        AfterEveryTest.built(this);
    }

    /** What the game's worker does. It runs at once here, so that every run is the same, but no feature is charged for it. */
    private static void background(Runnable work) {
        Id before = CostMeter.enter(BACKGROUND);
        try {
            work.run();
        } finally {
            CostMeter.leave(before);
        }
    }

    public void election(Optional<Election.Snapshot> next) {
        election = next;
        kernel.events().post(new ElectionUpdated(next));
    }

    private void recordError(Id owner, String during, Throwable error) {
        errors.add(owner + " during " + during + ": " + error);
    }

    /**
     * Plays the recording in order. Before each fact, the kernel ticks until the fact's tick, so
     * scheduled tasks run at the same moments as they did in the game.
     */
    public ReplayHarness play(Recording recording) {
        for (TimedFact timed : recording.facts()) {
            advanceTo(timed.tick());
            accept(timed.fact());
        }
        return this;
    }

    /** Applies one fact now, without advancing time. */
    public ReplayHarness accept(Fact fact) {
        if (scene.see(fact)) {
            profileFrom = said.size();
        }
        session.accept(fact);
        return this;
    }

    /**
     * Opens a menu of 54 slots the way Hypixel often fills one (67 of the 1,197 menus of our live recordings):
     * the upper slots first, everything a moment later. A feature that reads a menu once must read it whole.
     */
    public ReplayHarness menuInTwoParts(int id, String title, List<SlotItem> items) {
        List<SlotItem> whole = new ArrayList<>();
        whole.add(new SlotItem(0, "minecraft:black_stained_glass_pane", null, 1, GameText.of(""), List.of()));
        whole.addAll(items);
        accept(new Facts.MenuOpened(id, GameText.of(title), 54));
        accept(new Facts.MenuContents(id, List.copyOf(whole.subList(0, 1 + items.size() / 2))));
        return accept(new Facts.MenuContents(id, whole));
    }

    /** One network window, including the dimension clock if it has synced. */
    public ReplayHarness clockSample(Long defaultClockTicks) {
        return accept(new Facts.Network(0, 1000, null, null, null, null, null, null, null,
                List.of(), null, 50, defaultClockTicks));
    }

    /**
     * A warp as the live recording of 2026-12-14 has it: a new connection, the location, then the
     * profile lines. Every feature restarts, so use this and not a bare {@link Facts.Location}.
     */
    public ReplayHarness warp(String server, String mode, String profile, String profileId) {
        accept(new Facts.Connection(true));
        accept(new Facts.HypixelHello("PRODUCTION"));
        accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
        accept(new Facts.Chat(GameText.of("You are playing on profile: " + profile), false));
        return accept(new Facts.Chat(GameText.of("Profile ID: " + profileId), false));
    }

    /**
     * Everything features said except sounds: which feature, how, and the words. Unlike
     * {@link #alerts()} this has lines, cards, and a title said again while it still shows.
     */
    public List<String> said() {
        return List.copyOf(said);
    }

    /**
     * The news that became a quiet chat line, as "feature: words". By default small notices are off and all news
     * goes there, except what the feature already wrote into chat itself. {@link #alerts()} names every piece of news
     * as "title ...", whichever way the player reads it.
     */
    public List<String> newsInChat() {
        return List.copyOf(newsInChat);
    }

    /** Turns small notices on, for a test that looks at the line above the hotbar. By default news is a line in chat. */
    public ReplayHarness showNotices() {
        kernel.settings().set(AlertCenter.CARDS, true);
        return this;
    }

    /** The line a feature said last, also while the one before it is still on screen. */
    public String lastLine() {
        return said.stream().filter(entry -> entry.contains(" line: "))
                .reduce((first, second) -> second).map(entry -> entry.substring(entry.indexOf(" line: ") + 7)).orElse("");
    }

    /** Time enough to read up to three lines above the action bar, one after the other. */
    public ReplayHarness readLines() {
        return ticks(90);
    }

    /**
     * With true, no profile name in the tab list tells its id any more, as on the first visit to a profile: the id then
     * comes with the chat line, seconds later.
     */
    public ReplayHarness forgetProfiles(boolean forget) {
        profilesForgotten = forget;
        return this;
    }

    /** Where in {@link #said()} the current profile starts. */
    int profileFrom() {
        return profileFrom;
    }

    boolean hasServices() {
        return standard != null;
    }

    /** What the player's screen last held, to show it again after a warp. */
    Scene scene() {
        return scene;
    }

    /** Advances time by {@code ticks} client ticks. */
    public ReplayHarness ticks(int ticks) {
        advanceTo(tick + ticks);
        return this;
    }

    private void advanceTo(long target) {
        while (tick < target) {
            tick++;
            kernel.tick();
            if (standard != null) {
                standard.tick();
            }
        }
    }

    /** The HUD, when built {@link #withServices}. */
    public HudRuntime hud() {
        return Objects.requireNonNull(hud, "built without services");
    }

    /** The standard services, when built {@link #withServices}. */
    public StandardServices services() {
        return Objects.requireNonNull(standard, "built without services");
    }

    /** The prices features see, when built {@link #withServices}; set them before the features need them. */
    public FixedPrices prices() {
        return prices;
    }

    /**
     * Alerts shown so far, as {@code title ...}, {@code chat ...} and {@code sound ...}. A title is the
     * headline the player reads, whether it is the banner or a notice card at the edge of the screen.
     */
    public List<String> alerts() {
        return List.copyOf(alerts);
    }

    public RecordingLinks links() {
        return links;
    }

    public List<String> hovers() {
        return List.copyOf(hovers);
    }

    public Kernel kernel() {
        return kernel;
    }

    public GameSession session() {
        return session;
    }

    public ChatDispatcher chat() {
        return chat;
    }

    /** Errors reported by features and handlers during the replay. */
    public List<String> errors() {
        return List.copyOf(errors);
    }

    /** Drops what {@link #alerts()}, {@link #said()} and {@link #hovers()} hold, so hours of play measure the game alone. */
    public void forgetWhatWasSaid() {
        alerts.clear();
        said.clear();
        newsInChat.clear();
        hovers.clear();
        profileFrom = 0;
    }

    /** Shows the cards that are off until the player adds them in the HUD editor too. */
    public void showEveryCard() {
        hud().setEveryCard(true);
    }
}
