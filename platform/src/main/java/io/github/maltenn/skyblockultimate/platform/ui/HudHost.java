package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.hud.LayoutCodec;
import io.github.maltenn.skyblockultimate.core.hud.Season;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.SafeColors;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AmbientClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Arrival;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatSheet;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.DebugView;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.SidebarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Connects the HUD to the game: creates {@link HudRuntime}, registers it as the {@link Hud}
 * service, loads and saves {@code hud_layout.json}, and draws it each frame from a Fabric HUD
 * element placed after the vanilla HUD.
 */
public final class HudHost {
    private static final Id COST = Id.of("drawing.hud");
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    public static final String FILE_NAME = "hud_layout.json";

    private final HudRuntime runtime;
    private final HudLayout layout;
    private final Path file;
    private final SaveSlot saves;
    private final Supplier<GameContext> context;
    private final MinecraftPainter painter = new MinecraftPainter();
    private final VanillaHudRects vanilla = new VanillaHudRects();
    private final Kernel kernel;
    private String lastIsland;
    private Id contextId;
    private long frames;
    private static final Id NEWS = Id.of("sbu.alert.toast");
    /** The big title in the middle: on a small window it reaches the cards. */
    private static final Id TITLE = Id.of("sbu.alert");
    private int drawFailures;
    /** UI time for the HUD's motion; shared with the editor and settings screens. */
    private final AnimationClock clock = new AnimationClock();
    /** The one clock of the ambient colour loops (design-language.md 7.1), on UI time. */
    private final AmbientClock ambient = new AmbientClock(clock);
    private final Arrival arrival = new Arrival();
    private final Leaving leaving = new Leaving();
    /** How long the cards take to leave behind a sheet of ours. */
    private static final double CLEAR_MS = 90;
    /** When a sheet of ours sent the cards away, or not a number while they may stand. */
    private double clearedAt = Double.NaN;
    private final AlphaPainter fader = new AlphaPainter();
    private int lastGuiScale;
    private boolean lastSmooth;
    /** The space of the last HUD frame, for pointer hits in the open chat. */
    private HudSpace lastSpace;
    private static HudHost current;
    /** {@link Comfort}, for features. */
    private final ValuePublisher<Boolean> safeColors, noFlashes;
    private final Values values;
    /** {@link #cards()} of frame {@link #cardsFrame}: the chat asks several times a frame. */
    private List<Rect> cards = List.of();
    private long cardsFrame = -1;
    private io.github.maltenn.skyblockultimate.core.ui.TextEdge edge;
    /** A screen of ours shows sample cards instead of the player's own. */
    private boolean staged;

    public HudHost(Kernel kernel, Values values, Path configDir, Executor io, Supplier<GameContext> context) {
        this.kernel = kernel;
        this.values = values;
        this.file = configDir.resolve(FILE_NAME);
        this.saves = new SaveSlot(io, e -> LOG.error("Skyblock Ultimate could not save {}", FILE_NAME, e));
        this.context = context;
        this.layout = load(file, saves);
        this.runtime = new HudRuntime(values, layout, new MinecraftTextMeasurer(), Themes.MODERN,
                (owner, during, error) -> LOG.error("Skyblock Ultimate HUD widget {} failed while {}", owner, during, error),
                kernel.clientThread(), clock);
        kernel.services().register(Hud.class, runtime);
        safeColors = values.publish(Comfort.SAFE_COLORS);
        noFlashes = values.publish(Comfort.NO_FLASHES);
        painter.setAmbient(ambient);
    }

    /**
     * The game's own parts the player moves in the editor (issue #1452): from here on they are drawn, and reported
     * to the cards, where the layout puts them.
     */
    public void setParts(io.github.maltenn.skyblockultimate.core.hud.VanillaMoves moves) {
        vanilla.follow(layout, this::contextId, moves);
    }

    /** The player's edge for text on cards, or null for each card's own. */
    void setTextEdge(io.github.maltenn.skyblockultimate.core.ui.TextEdge value) {
        edge = value;
    }

    private static final int DAY_TICKS = 1200;
    private boolean seasonal;
    private int dayTicks;
    /** The day the card edges go by; a test puts its own here. */
    public static java.util.function.Supplier<java.time.LocalDate> today = java.time.LocalDate::now;

    /** Whether the card edges are dressed at a holiday. */
    void setSeasonal(boolean value) {
        seasonal = value;
        dressForToday();
    }

    /** Looks at the calendar now; it does so once a minute by itself. */
    public void dressForToday() {
        dayTicks = 0;
        runtime.setSeason(seasonal ? Season.on(today.get()) : null);
    }

    /** Hides the real HUD, the scoreboard and chat included, while a screen of ours stands in for them. */
    void setStaged(boolean value) {
        staged = value;
    }

    /** Whether the setup tour is showing its samples in place of the player's own screen. */
    public static boolean staged() {
        return current != null && current.staged;
    }

    /** Whether the player asked for reduced motion, for drawing hooks without a clock of their own. */
    public static boolean calm() {
        return current != null && current.clock.reducedMotion();
    }

    /** A feature's own colour for a mark on a slot, in the player's safe colours when they are on. */
    public static int slotColor(int argb) {
        return current != null && current.runtime.theme().safeColors() ? SafeColors.mapSlot(argb) : argb;
    }

    /** The ambient colour clock, advanced every HUD frame; shared with our screens. */
    public AmbientClock ambient() {
        return ambient;
    }

    /**
     * Advances UI time and the ambient clock. The loops hold while the window is unfocused
     * (design-language.md 7.1). Call once per frame from whatever draws (the HUD, or a screen).
     */
    public void advanceClocks() {
        clock.advanceTo(System.nanoTime());
        Minecraft client = Minecraft.getInstance();
        ambient.setPaused(!client.isWindowActive());
        ambient.update();
        // The UI font is rasterised per GUI scale and its widths differ by a pixel or two between scales,
        // so a scale change (or a font switch) re-measures every widget (section 3.2).
        int scale = UiFonts.guiScale();
        boolean smooth = UiFonts.smooth();
        if (scale != lastGuiScale || smooth != lastSmooth) {
            lastGuiScale = scale;
            lastSmooth = smooth;
            runtime.setTheme(runtime.theme());
        }
    }

    /** Where a page of ours goes that closes to the game. */
    Leaving leaving() {
        return leaving;
    }

    /** UI time, advanced every HUD frame. */
    public AnimationClock clock() {
        return clock;
    }

    private static HudLayout load(Path file, SaveSlot saves) {
        try {
            Optional<LayoutCodec.Loaded> loaded = LayoutCodec.load(file, saves);
            if (loaded.isEmpty()) {
                return new HudLayout();
            }
            loaded.get().problems().forEach(problem -> LOG.warn("Skyblock Ultimate HUD layout: {}", problem));
            return loaded.get().layout();
        } catch (IOException | RuntimeException e) {
            LOG.error("Skyblock Ultimate could not read {}; starting with the default HUD layout", file, e);
            return new HudLayout();
        }
    }

    /**
     * Adds the HUD layer after the vanilla HUD elements but under the tab list (and the subtitles),
     * which the player holds a key to read and which cards must not cover (design-language.md 9.8).
     */
    public void register() {
        current = this;
        HudElementRegistry.attachElementBefore(VanillaHudElements.PLAYER_LIST,
                Identifier.fromNamespaceAndPath("skyblockultimate", "hud"), this::draw);
        vanilla.register();
        Appearance.comfort(this, kernel.settings());
        VanillaMover.register(vanilla);
        DeathHud.register();
    }

    /** Call once per client tick: measures the vanilla HUD elements that widgets can be placed against. */
    public void tick(Minecraft client) {
        vanilla.tick(client);
        Sizes.tick(this);
        if (seasonal && ++dayTicks >= DAY_TICKS) {
            dressForToday();
        }
        Appearance.setHighContrast(this, client.options.highContrast().get());
        safeColors.set(runtime.theme().safeColors());
        noFlashes.set(clock.reducedMotion() || client.options.hideLightningFlash().get());
    }

    private void draw(GuiGraphicsExtractor graphics) {
        Id before = CostMeter.enter(COST);
        try {
            drawMeasured(graphics);
        } finally {
            CostMeter.leave(before);
        }
    }

    private void drawMeasured(GuiGraphicsExtractor graphics) {
        advanceClocks(); // also while the cards step aside: the tab list moves on this clock
        if (TabListStyle.open()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (staged || client.gui.screen() instanceof HudEditorScreen || client.gui.screen() instanceof DeathScreen
                || graphics.guiHeight() < 400 && client.gui.screen() instanceof AbstractSignEditScreen) {
            // The editor draws every widget itself; the death screen's buttons and, on a low window, the sign stand where cards do.
            return;
        }
        // Behind a full sheet of ours the cards leave: shining through the blur they read as a second, broken sheet.
        float here = 1;
        if (cardsAway()) {
            if (Double.isNaN(clearedAt)) {
                clearedAt = clock.now();
            }
            here = clock.reducedMotion() ? 0 : 1 - (float) ((clock.now() - clearedAt) / CLEAR_MS);
            if (here <= 0) {
                return;
            }
        } else {
            clearedAt = Double.NaN;
        }
        try {
            HudSpace space = HudSpace.of(graphics.guiWidth(), graphics.guiHeight(), client.getWindow().getGuiScale(), layout);
            lastSpace = space;
            hover(client, space);
            var places = vanilla.at(graphics.guiWidth(), graphics.guiHeight());
            runtime.setKeepClear(vanilla.showing());
            runtime.setReserved(vanilla.reserved());
            runtime.setBoard(vanilla.board());
            runtime.setBoardCards(SidebarStyle.cards());
            runtime.setCovers(underF3(covers(client, card(NEWS), card(TITLE), graphics.guiWidth(), graphics.guiHeight()),
                    places.get(io.github.maltenn.skyblockultimate.api.hud.VanillaElement.SIDEBAR), graphics.guiHeight()));
            // The cards step aside for the tab list and come back softly.
            float back = arrival.of(clock, runtime.theme().number(ThemeTokens.DURATION, 0));
            Painter target = painter.begin(graphics).withEdge(edge);
            back *= here;
            runtime.frame(back >= 1 ? target : fader.wrap(target, back), space, places, contextId());
            leaving.draw(this, target, client.gui.screen() != null);
            frames++;
        } catch (RuntimeException | LinkageError | AssertionError e) {
            if (drawFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the HUD", e);
            }
        } finally {
            painter.end();
        }
    }

    /**
     * Whether a full sheet of ours is open that the cards, and the scoreboard with them, leave behind. The pause menu and
     * the game's option screens in our skin count too; a sign and the death screen lie over the live game.
     */
    public static boolean cardsAway() {
        var screen = Minecraft.getInstance().gui.screen();
        if (screen instanceof ClearsCards sheet) {
            return sheet.clearsCards();
        }
        if (screen instanceof PauseScreen pause) {
            return pause.showsPauseMenu() && VanillaSkin.enabled(screen);
        }
        return VanillaSkin.knows(screen) && VanillaSkin.enabled(screen) && !(screen instanceof DeathScreen)
                && !screen.getClass().getName().startsWith("net.minecraft.client.gui.screens.inventory.");
    }

    /** The open chat, the dialogue box, news at the top right and the big title: cards under them would show through. */
    private static List<Rect> covers(Minecraft client, Rect news, Rect title, int width, int height) {
        if (client.gui.screen() instanceof ChatScreen) {
            return ChatSheet.places(width, height);
        }
        List<Rect> out = new ArrayList<>(3);
        Rect box = NpcDialogueHost.place(width, height);
        if (box != null) {
            out.add(box);
        }
        if (news != null) {
            out.add(news);
        }
        if (title != null) {
            out.add(title);
        }
        return out;
    }

    /** With the F3 boards: cards under them leave, and the ones hung under the scoreboard leave with it. */
    private static List<Rect> underF3(List<Rect> covers, Rect scoreboard, int height) {
        List<Rect> boards = DebugView.places();
        if (boards.isEmpty()) {
            return covers;
        }
        List<Rect> out = new ArrayList<>(covers);
        out.addAll(boards);
        if (DebugView.covers(scoreboard)) {
            out.add(new Rect(scoreboard.x(), scoreboard.y(), scoreboard.width(), Math.max(1, height - scoreboard.y())));
        }
        return out;
    }

    /**
     * The card under the pointer while the chat is open (round 5): it expands and shows its handle.
     * Anywhere else (no screen, another screen) nothing is hovered.
     */
    private void hover(Minecraft client, HudSpace space) {
        runtime.setChatOpen(client.gui.screen() instanceof ChatScreen);
        Id card = null;
        if (client.gui.screen() instanceof ChatScreen) {
            double x = client.mouseHandler.getScaledXPos(client.getWindow());
            double y = client.mouseHandler.getScaledYPos(client.getWindow());
            card = runtime.cardAt(space.toLayout((float) x), space.toLayout((float) y)).orElse(null);
        }
        runtime.setHovered(card);
    }

    /**
     * A left click in the open chat at a GUI point: runs the click action of the card there (round
     * 5: cycles its choice, client-side only) and returns {@code true}, or {@code false} when no
     * card with an action is there and the chat handles the click.
     */
    public static boolean click(double x, double y) {
        HudHost host = current;
        // With the HUD hidden (F1) no card is drawn, but the places of the last frame are still known.
        if (host == null || host.lastSpace == null || Minecraft.getInstance().gui.hud.isHidden()) {
            return false;
        }
        Optional<Id> card = host.runtime.cardAt(host.lastSpace.toLayout((float) x), host.lastSpace.toLayout((float) y));
        return card.isPresent() && host.runtime.click(card.get());
    }

    /** The current island as Hypixel names it, or null off SkyBlock. */
    public String island() {
        GameContext where = context.get();
        return where == null ? null : where.island().orElse(null);
    }

    /** The layout context for the current island ({@code island.<id>}), or {@code null} off SkyBlock. */
    public Id contextId() {
        String island = context.get().island().orElse(null);
        if (island == null) {
            lastIsland = null;
            contextId = null;
        } else if (!island.equals(lastIsland)) {
            lastIsland = island;
            contextId = islandContext(island);
        }
        return contextId;
    }

    /** {@code island.<id>} with the Mod API's island name made into a valid id segment. */
    static Id islandContext(String island) {
        String segment = island.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        if (segment.isEmpty() || !Character.isLetter(segment.charAt(0))) {
            segment = "i" + segment;
        }
        return Id.of("island." + segment);
    }

    /** Saves a copy of the layout on the background writer. Call on the client thread. */
    public void save() {
        saves.later(file, LayoutCodec.write(layout).getBytes(StandardCharsets.UTF_8));
    }

    /** The game quits: keeps what the open editor changed (it saves when it closes) and writes it now. */
    public void flush() {
        if (Minecraft.getInstance().gui.screen() instanceof HudEditorScreen) {
            save();
        }
        saves.flush();
    }

    /** Where the cards of the last HUD frame are, in GUI pixels. */
    public List<Rect> cards() {
        if (cardsFrame != frames) {
            cardsFrame = frames;
            float f = lastSpace == null ? 1 : lastSpace.factor();
            cards = runtime.drawnRects().values().stream()
                    .map(r -> new Rect(r.x() * f, r.y() * f, r.width() * f, r.height() * f)).toList();
        }
        return cards;
    }

    /** Where one card is drawn now, in GUI pixels; null while it is not on screen. */
    public Rect card(Id widget) {
        Rect r = runtime.drawn(widget);
        float f = lastSpace == null ? 1 : lastSpace.factor();
        return r == null || f == 1 ? r : new Rect(r.x() * f, r.y() * f, r.width() * f, r.height() * f);
    }

    /** The game's own HUD parts where they are drawn on this screen. */
    java.util.Map<io.github.maltenn.skyblockultimate.api.hud.VanillaElement, Rect> places(int guiWidth, int guiHeight) {
        return vanilla.at(guiWidth, guiHeight);
    }

    public HudRuntime runtime() {
        return runtime;
    }

    public HudLayout layout() {
        return layout;
    }

    public Path file() {
        return file;
    }

    /** The kernel, for screens opened from the HUD editor (settings). */
    public Values values() {
        return values;
    }

    public Kernel kernel() {
        return kernel;
    }

    public MinecraftPainter painter() {
        return painter;
    }

    public VanillaHudRects vanilla() {
        return vanilla;
    }

    /** Frames the HUD layer has drawn, for {@code /sbu status} and the self-test. */
    public long frames() {
        return frames;
    }
}
