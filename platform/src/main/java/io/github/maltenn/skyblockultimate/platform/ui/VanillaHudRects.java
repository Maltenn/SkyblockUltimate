package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.hud.VanillaLayout;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.core.hud.VanillaMoves;
import io.github.maltenn.skyblockultimate.platform.mixin.BossHealthOverlayAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ActionBarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.capture.SidebarLinesHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.SidebarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Where the vanilla HUD elements are, in GUI pixels: {@link VanillaLayout}'s rules fed with what
 * the game shows (boss bars, sidebar size, chat settings, effects, hearts, action bar text).
 * Measured once per client tick, not per frame; the map is rebuilt only when something changed,
 * so per-frame callers get the same instance and {@code HudRuntime} sees no change.
 */
public final class VanillaHudRects {
    /** Vanilla shows an action bar message for 60 ticks, then fades it. */
    private static final int ACTION_BAR_TICKS = 60;
    /** Vanilla's default title timing: 10 ticks in, 70 shown, 20 out. */
    private static final int TITLE_TICKS = 100;
    /** Texts from the packet hooks, measured on the next tick (hooks run on the client thread). */
    private static volatile Component pendingActionBar;
    private static volatile Component pendingTitle;
    private static volatile Component pendingSubtitle;
    /** Vanilla draws at most 15 sidebar lines. */
    private static final int MAX_SIDEBAR_LINES = 15;

    /** The game's boss bar overlay, handed over by {@code BossHealthOverlayMixin} when it is created. */
    private static volatile Object bossOverlay;

    private VanillaLayout.State state = VanillaLayout.State.DEFAULT;
    private int width = -1;
    private int height = -1;
    private Map<VanillaElement, Rect> rects = Map.of();
    /** Where the game draws its parts, before the player's moves ({@link VanillaMoves}). */
    private VanillaMoves.Parts parts;
    private Map<VanillaElement, VanillaMoves.Move> moves = Map.of();
    private HudLayout layout;
    private Supplier<Id> context = () -> null;
    private VanillaMoves mover;
    private boolean placed;
    private int layoutRevision;
    private int offersRevision;
    private Id placedContext;
    private int placedScale;
    private int moveFailures;
    private Rect board;
    private Rect chat;
    private List<Rect> reserved = List.of();
    private int actionBarWidth;
    private int actionBarTicks;
    /** The widest boss bar name the game itself draws now, 0 while we draw the bars (the name is inside them). */
    private int bossNameWidth;
    private int bossNameShown;
    private float bossSize = 1;
    private int titleWidth;
    private int subtitleWidth;
    private int titleTicks;
    private int failures;
    private static final int SIDEBAR_TICKS = 5;
    private Objective sidebar;
    private int sidebarChanges = -1;
    private int sidebarAge;
    private int sidebarLines;
    private int sidebarWidth;

    /** Called by {@code BossHealthOverlayMixin}; not for other use. */
    public static void bossOverlay(BossHealthOverlay overlay) {
        bossOverlay = overlay;
    }

    /** Called by {@code ClientPacketListenerMixin} for an action bar packet. */
    public static void actionBarPacket(Component text) {
        pendingActionBar = text;
    }

    /** Called by {@code ClientPacketListenerMixin} for a title packet. */
    public static void titlePacket(Component text) {
        pendingTitle = text;
    }

    /** Called by {@code ClientPacketListenerMixin} for a subtitle packet. */
    public static void subtitlePacket(Component text) {
        pendingSubtitle = text;
    }

    /** Listens for action bar messages, to measure them. */
    public void register() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) {
                actionBarWidth = ActionBarStyle.drawnWidth(message);
                actionBarTicks = ACTION_BAR_TICKS;
            }
        });
    }

    /**
     * The layout whose rows move the game's parts (issue #1452), the island it is read for and who knows which parts
     * are offered. Without this call nothing ever moves.
     */
    public void follow(HudLayout layout, Supplier<Id> context, VanillaMoves mover) {
        this.layout = layout;
        this.context = context;
        this.mover = mover;
    }

    /** Every element where it really is: the game's place, or the player's for a part moved in the HUD editor. */
    public Map<VanillaElement, Rect> at(int guiWidth, int guiHeight) {
        if (guiWidth != width || guiHeight != height) {
            width = guiWidth;
            height = guiHeight;
            parts = measured(guiWidth, guiHeight);
            placed = false;
        }
        VanillaMoves source = layout == null ? null : mover;
        Id island = source == null ? null : context.get();
        int scale = source == null ? 0 : Minecraft.getInstance().getWindow().getGuiScale();
        if (!placed || source != null && (layoutRevision != layout.revision() || offersRevision != source.revision()
                || scale != placedScale || !Objects.equals(island, placedContext))) {
            place(source, island, scale);
        }
        return rects;
    }

    /** The game's rules, with our own scoreboard where it really stands. */
    private VanillaMoves.Parts measured(int guiWidth, int guiHeight) {
        Map<VanillaElement, Rect> out = VanillaLayout.compute(guiWidth, guiHeight, state);
        boolean sidebar = state.sidebarLines() > 0;
        boolean ours = VanillaStyle.on(VanillaStyle.Area.SCOREBOARD);
        board = sidebar && ours ? SidebarStyle.place(guiWidth) : null;
        if (board != null) {
            out = new EnumMap<>(out);
            out.put(VanillaElement.SIDEBAR, board);
        }
        bossNameShown = bossNameWidth;
        Rect bars = out.get(VanillaElement.BOSS_BAR);
        if (state.bossBars() > 0 && bars != null && bossNameWidth > bars.width()) {
            // The game centres a bar's name over it, and Hypixel's event names are wider than the bar.
            out = new EnumMap<>(out);
            out.put(VanillaElement.BOSS_BAR, new Rect(guiWidth / 2f - bossNameWidth / 2f, bars.y(), bossNameWidth, bars.height()));
        }
        bossSize = Sizes.of(Sizes.BOSS_BARS);
        bars = out.get(VanillaElement.BOSS_BAR);
        if (bossSize != 1 && bars != null) {
            out = new EnumMap<>(out);
            out.put(VanillaElement.BOSS_BAR, new Rect(bars.centerX() - bars.width() * bossSize / 2, bars.y() * bossSize,
                    bars.width() * bossSize, bars.height() * bossSize));
        }
        chat = ChatStyle.leastPlace(guiWidth, guiHeight);
        VanillaMoves.Parts measured = VanillaMoves.Parts.of(out).withSidebarMargin(ours ? SidebarStyle.MARGIN : 1);
        // Our board is moved by where it stands without its step down under news, so that the step stays a step;
        // until it was drawn once nobody knows its place, and it stays.
        return !ours ? measured : measured.withBox(VanillaElement.SIDEBAR,
                board == null ? null : board.translate(0, -SidebarStyle.slide()));
    }

    /** Applies the player's moves, and says what cards keep out of. With no move this is what it always was. */
    private void place(VanillaMoves source, Id island, int scale) {
        placed = true;
        placedContext = island;
        placedScale = scale;
        List<Rect> keep = new ArrayList<>();
        VanillaMoves.Moved moved = null;
        if (source != null) {
            layoutRevision = layout.revision();
            offersRevision = source.revision();
            try {
                moved = source.resolve(layout, island, HudSpace.of(width, height, scale, layout), parts);
            } catch (RuntimeException e) {
                moveFailures++; // a broken row must not take the HUD along: everything stays where the game draws it
            }
        }
        if (moved == null) {
            rects = parts.places();
            moves = Map.of();
            keep.add(VanillaLayout.bottomZone(width, height));
        } else {
            rects = moved.places();
            moves = moved.moves();
            keep.addAll(moved.bottom());
        }
        if (state.sidebarLines() > 0) {
            keep.add(rects.get(VanillaElement.SIDEBAR));
        }
        if (chat != null) {
            keep.add(chat);
        }
        reserved = List.copyOf(keep);
    }

    /**
     * How a part the player moved is drawn on this screen, or null for a part the game draws at its own place:
     * the hooks around the game's drawing ask every frame.
     */
    public VanillaMoves.Move move(VanillaElement part, int guiWidth, int guiHeight) {
        at(guiWidth, guiHeight);
        return moves.isEmpty() ? null : moves.get(part);
    }

    /** The parts moved on the screen last asked about, for {@code /sbu diagnostics} and the game test. */
    public Map<VanillaElement, VanillaMoves.Move> moves() {
        return moves;
    }

    /** Where the game itself draws its parts on a screen, before any move: the HUD editor places the parts from it. */
    public VanillaMoves.Parts parts(int guiWidth, int guiHeight) {
        if (guiWidth == width && guiHeight == height && parts != null) {
            return parts;
        }
        return VanillaMoves.Parts.of(VanillaLayout.compute(guiWidth, guiHeight, state));
    }

    /** Layouts that could not be applied, for {@code /sbu diagnostics}. */
    public int moveFailures() {
        return moveFailures;
    }

    /**
     * What cards at their default spot keep out of, for the screen last asked about: the scoreboard, the bars at
     * the bottom and the chat's newest lines, each where it really is (a part the player moved at its new place).
     */
    public List<Rect> reserved() {
        return reserved;
    }

    /**
     * Our own scoreboard at its own place, as wide as it is seen: docked cards hang under it. Null while the game
     * draws its own, and once the player moved it.
     */
    public Rect board() {
        if (board == null || VanillaMover.moved(VanillaElement.SIDEBAR)) {
            return null;
        }
        Rect seen = new Rect(board.x(), board.y(), board.width() - SidebarStyle.MARGIN, board.height());
        VanillaMoves.Move size = moves.get(VanillaElement.SIDEBAR);
        return size == null ? seen : size.apply(seen);
    }

    /** What is measured now, for the game test and {@code /sbu status}. */
    public VanillaLayout.State state() {
        return state;
    }

    /** What the game draws at the top right now and no default card may cover: the boss bars with their names. */
    public Set<VanillaElement> showing() {
        return state.bossBars() > 0 ? Set.of(VanillaElement.BOSS_BAR) : Set.of();
    }

    /** Call once per client tick. */
    public void tick(Minecraft client) {
        ChatStyle.fit();
        if (actionBarTicks > 0 && --actionBarTicks == 0) {
            actionBarWidth = 0;
        }
        if (titleTicks > 0 && --titleTicks == 0) {
            titleWidth = 0;
            subtitleWidth = 0;
        }
        takePackets(client);
        VanillaLayout.State next;
        try {
            next = measure(client);
        } catch (RuntimeException | LinkageError e) {
            // A changed game class must not break the HUD: keep the last good measurement.
            failures++;
            return;
        }
        boolean moved = width >= 0 && (boardChanged(next.sidebarLines() > 0 && VanillaStyle.on(VanillaStyle.Area.SCOREBOARD),
                SidebarStyle.place(width), board) || !Objects.equals(ChatStyle.leastPlace(width, height), chat));
        if (moved || bossNameWidth != bossNameShown || bossSize != Sizes.of(Sizes.BOSS_BARS) || !next.equals(state)) {
            state = next;
            width = -1; // recompute on the next frame
        }
    }

    /**
     * Whether the scoreboard was measured by a place that no longer counts.
     *
     * @param ours whether our board shows; the game's own stands elsewhere, so switching between them counts too
     * @param stands where our board stands now, or null
     * @param measured our board's place in the last measurement, null for the game's own
     */
    static boolean boardChanged(boolean ours, Rect stands, Rect measured) {
        return !Objects.equals(ours ? stands : null, measured);
    }

    private void takePackets(Minecraft client) {
        Component actionBar = pendingActionBar;
        Component title = pendingTitle;
        Component subtitle = pendingSubtitle;
        pendingActionBar = null;
        pendingTitle = null;
        pendingSubtitle = null;
        if (actionBar != null) {
            actionBarWidth = ActionBarStyle.drawnWidth(actionBar);
            actionBarTicks = ACTION_BAR_TICKS;
        }
        if (subtitle != null) {
            subtitleWidth = client.font.width(subtitle);
        }
        if (title != null) {
            // Vanilla shows a title when its title packet arrives, with the latest subtitle.
            titleWidth = client.font.width(title);
            titleTicks = TITLE_TICKS;
        }
    }

    /** Ticks whose measurement failed, for {@code /sbu status}. */
    public int failures() {
        return failures;
    }

    /**
     * Only after a packet changed the sidebar, and a few times a second for what comes without one: another font, or
     * a mod that changes a line by itself.
     */
    private void measureSidebar(Minecraft client) {
        Objective objective = client.level == null ? null
                : client.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        int changes = CaptureHooks.sidebarChanges();
        if (objective == sidebar && changes >= 0 && changes == sidebarChanges && ++sidebarAge < SIDEBAR_TICKS) {
            return;
        }
        int lines = 0;
        int width = 0;
        if (objective != null) {
            Scoreboard scoreboard = client.level.getScoreboard();
            Font font = client.font;
            width = font.width(objective.getDisplayName());
            for (PlayerScoreEntry entry : SidebarLinesHook.drawn(scoreboard, objective)) {
                if (entry.isHidden() || lines >= MAX_SIDEBAR_LINES) {
                    continue;
                }
                lines++;
                width = Math.max(width, font.width(
                        PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName())));
            }
        }
        sidebar = objective;
        sidebarChanges = changes;
        sidebarAge = 0;
        sidebarLines = lines;
        sidebarWidth = width;
    }

    private VanillaLayout.State measure(Minecraft client) {
        Options options = client.options;
        int chatWidth = (int) Math.floor(options.chatWidth().get() * 280 + 40);
        int chatHeight = (int) Math.floor(options.chatHeightUnfocused().get() * 160 + 20);
        double chatScale = options.chatScale().get();
        int bossBars = 0;
        int bossName = 0;
        if (bossOverlay instanceof BossHealthOverlayAccessor bosses) {
            bossBars = bosses.sbu$events().size();
            if (!VanillaStyle.on(VanillaStyle.Area.BOSS_BAR)) {
                for (var event : bosses.sbu$events().values()) {
                    bossName = Math.max(bossName, client.font.width(event.getName()));
                }
            }
        }
        bossNameWidth = bossName;

        measureSidebar(client);

        int good = 0;
        int bad = 0;
        int heartRows = 1;
        boolean armor = false;
        LocalPlayer player = client.player;
        if (player != null) {
            // Hidden effect icons take no room (round 5: never displayed unless the player asks).
            for (MobEffectInstance effect : io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle
                    .effectsHidden() ? java.util.List.<MobEffectInstance>of() : player.getActiveEffects()) {
                if (!effect.showIcon()) {
                    continue;
                }
                if (effect.getEffect().value().isBeneficial()) {
                    good++;
                } else {
                    bad++;
                }
            }
            float hearts = (player.getMaxHealth() + player.getAbsorptionAmount()) / 2f;
            heartRows = Math.max(1, (int) Math.ceil(hearts / 10f));
            armor = player.getArmorValue() > 0;
        }
        return new VanillaLayout.State(bossBars, sidebarLines, sidebarWidth, chatWidth, chatHeight, chatScale,
                good, bad, heartRows, armor, actionBarWidth, titleTicks > 0 ? titleWidth : 0,
                titleTicks > 0 ? subtitleWidth : 0);
    }
}
