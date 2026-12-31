package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.domain.chat.ChatChannel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.chat.ChatFold;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook;
import io.github.maltenn.skyblockultimate.platform.chat.ChatSearchBar;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.ChatVisiblity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The calm chat (issue #174, design-language.md 9.7): lines in Oxanium with roomier spacing, noise
 * folded away (each kind reversible in settings, and always visible in the System tab), repeated
 * lines merged into one with a {@code ×N} chip, and channel tabs that filter what is shown.
 *
 * <p>Everything here is client-side display: every message still reaches the chat history, the
 * game's log, our recorder and features; a tab or a fold only decides whether its lines are laid
 * out. Lines that matter (private messages, party, trade, friend and guild invites, rare drops,
 * warnings) are never folded and show in every tab. A tab click sends a channel command only when
 * the player turned that on. The hooks are optional mixins; an error switches the chat area off
 * for the session and the game's chat runs unchanged. Client thread only.
 */
public final class ChatStyle {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    public static final Setting<Boolean> SMOOTH = Setting.toggle("appearance.chat.smooth_font", true);
    public static final Setting<Boolean> ROOMY = Setting.toggle("appearance.chat.roomy", true);
    public static final Setting<Boolean> TABS = Setting.toggle("appearance.chat.tabs", true);
    /**
     * A tab click also switches where the player talks ({@code /chat g} and so on), on Hypixel only.
     * On by default since round 4 (Marc, 2026-12-15); the command goes out only on the player's own click.
     */
    public static final Setting<Boolean> TAB_SENDS = Setting.toggle("appearance.chat.tab_sends", true);
    public static final Setting<Boolean> MERGE = Setting.toggle("appearance.chat.merge_repeats", true);
    public static final Setting<Boolean> ACTION_BAR = Setting.toggle("appearance.chat.action_bar", true);
    /**
     * In SkyBlock, health and mana from the action bar replace the hearts and hunger rows, defence
     * leaves the action bar and the armour row is hidden (round 5: no armour or defence at all).
     */
    public static final Setting<Boolean> STAT_BARS = Setting.toggle("appearance.chat.stat_bars", true);
    /** The current value on each bar. */
    public static final Setting<Boolean> BAR_NUMBERS = Setting.toggle("appearance.chat.bar_numbers", true);
    /** The chat's size in percent of the game's (round 10: the only size setting the mod has). */
    public static final Setting<Long> SIZE = Setting.wholeNumber("appearance.chat.size", 115, 70, 130);
    /** The chat's width on the screen, in GUI pixels. */
    public static final Setting<Long> WIDTH = Setting.wholeNumber("appearance.chat.width", 236, 160, 400);
    /** How many lines show while the chat is closed. */
    public static final Setting<Long> LINES = Setting.wholeNumber("appearance.chat.lines", 6, 3, 12);
    /**
     * The closed chat stands beside the hotbar, down in the corner, instead of over it (Marc, 2026-12-28), as wide
     * as the room there where the window has enough of it.
     */
    public static final Setting<Boolean> BESIDE = Setting.toggle("appearance.chat.beside_hotbar", true);
    /** Skill XP and drill fuel in the line over the hotbar: the scoreboard, the tab list and our cards have both. */
    public static final Setting<Boolean> GAINS = Setting.toggle("appearance.chat.action_bar_gains", false);
    public static final Setting<Boolean> VITALITY = Setting.toggle("appearance.chat.action_bar_vitality", false);
    /** Narrower than this the chat reads badly, and it goes over the hotbar as before. */
    private static final float LEAST_BESIDE = 150;
    /** From the chat to the hotbar. */
    private static final float BESIDE_GAP = 6;
    /** How far down from the game's place the closed chat stands beside the hotbar: its panel ends at the cards' margin. */
    private static final float DROP = 29;
    /** How solid the panel behind new lines is, its border included, in percent; the open chat is a step more solid. */
    public static final Setting<Long> PANEL_OPACITY = Setting.wholeNumber("appearance.chat.panel_opacity", 52, 0, 100);
    private static final float OPEN_STEP = 0.32f;
    /**
     * Whether an earlier version narrowed the game's Chat Width slider to {@link #OLD_WIDTH} (round
     * 6). Internal: not listed in the settings screen. {@link #WIDTH} does that now, so the slider
     * goes back to the game's default once.
     */
    public static final Setting<Boolean> WIDTH_APPLIED = Setting.toggle("appearance.chat.default_width_applied", false);
    public static final double OLD_WIDTH = 0.6;
    private static final Map<ChatFold, Setting<Boolean>> FOLDS = new EnumMap<>(ChatFold.class);

    static {
        for (ChatFold fold : ChatFold.values()) {
            // Listed under Chat filter, the one place that hides lines (features/everyday, ChatFilters).
            FOLDS.put(fold, Setting.toggle("everyday.chat_filter.tab_" + fold.key(), true));
        }
    }

    /** With Chat filter off nothing is hidden from a tab. */
    private static final Setting<Boolean> FILTER = Setting.toggle("everyday.chat_filter.enabled", true);

    /** Where the chat's panel shows: behind new lines too ({@code always}), or only behind the open chat. */
    public static final Setting<String> BACKGROUND = Setting.choice("appearance.chat.background", "always",
            "always", "open");

    static final Id FEATURE = Id.of("appearance.chat");
    /** Line spacing when Roomy lines is on: 11 gp per line instead of 9, unless the player set more. */
    static final double ROOMY_SPACING = 0.25;
    /** Repeats within this many GUI ticks (10 s) merge into one line. */
    static final int MERGE_TICKS = 200;
    /** The colour that marks a merge chip's characters, so the draw hook can find the chip. */
    static final int CHIP_RGB = 0x9C9FD0;

    /** The channel tabs, left to right: All, Chat, Guild, System (round 5, Marc). */
    public enum Tab {
        ALL("All"),
        /** People only: public, party, guild and private chat, invites and requests; no drops or server output. */
        CHAT("Chat"),
        GUILD("Guild"), SYSTEM("System");

        private final String label;

        Tab(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        /** The command a click sends when Tab switches channel is on, or {@code null}. */
        String command() {
            return switch (this) {
                case ALL, CHAT -> "chat a";
                case GUILD -> "chat g";
                case SYSTEM -> null;
            };
        }

        static Tab of(ChatChannel channel) {
            // Party and private lines have no tab of their own since round 5 (Marc): they show in
            // All and Chat.
            return switch (channel) {
                case GUILD -> GUILD;
                case SYSTEM, NPC -> SYSTEM;
                case PUBLIC, PARTY, PRIVATE -> ALL;
            };
        }
    }

    /** What the chat hooks need from the game's chat component (implemented by its mixin). */
    public interface View {
        /** The messages in the history, newest first (the game's own list). */
        List<GuiMessage> sbu$messages();

        /** Lays the history out again (after a tab, fold or font change). */
        void sbu$refresh();

        /** Scrolls so that this message is in the middle of the chat, when it is laid out. */
        void sbu$show(GuiMessage message);

        /** Lines visible now (scrolled position and page size applied). */
        int sbu$visibleLines();

        /** The laid-out lines, newest first (the game's own list). */
        List<GuiMessage.Line> sbu$lines();
    }

    private static Settings settings;
    private static java.util.function.Supplier<io.github.maltenn.skyblockultimate.api.feature.GameContext> context =
            () -> null;
    private static boolean active;
    private static PatternCatalog catalog;
    private static ChatClassifier classifier;
    private static Tab selected = Tab.ALL;
    private static final boolean[] UNREAD = new boolean[Tab.values().length];
    private static String lastPlain;
    private static Component lastAdded;
    private static List<ClickEvent> lastClicks = List.of();
    private static int lastTicks;
    private static int repeats = 1;
    /** The last command sent on this connection, by the player or a tab. */
    private static String lastCommand;

    private ChatStyle() {
    }

    /** The patterns the classifier reads (the session's catalogue, so data-repo overrides apply). */
    public static void setCatalog(PatternCatalog value) {
        catalog = value;
        classifier = value == null ? null
                : new ChatClassifier(value, ChatStyle::ownName);
    }

    private static String ownName() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? "" : minecraft.getUser().getName();
    }

    /** Where the player is, so a tab click sends {@code /chat} only on Hypixel. */
    public static void setContext(
            java.util.function.Supplier<io.github.maltenn.skyblockultimate.api.feature.GameContext> value) {
        context = value;
    }

    /** Every command that leaves the game, without its slash. */
    public static void commandSent(String command) {
        lastCommand = command;
    }

    /**
     * The command a click on this tab sends, or {@code null}. All and Chat share one channel, so
     * going from one to the other sends nothing. After any other command the player may be in
     * another channel (a private conversation too), so the tab sends its own again.
     */
    static String toSend(Tab tab) {
        String command = tab.command();
        return command == null || command.equals(lastCommand) ? null : command;
    }

    /** The feature that carries the chat settings. */
    public static FeatureDescriptor feature() {
        List<Setting<?>> list = new ArrayList<>(List.of(SIZE, WIDTH, LINES, BESIDE, PANEL_OPACITY, BACKGROUND, SMOOTH, ROOMY, TABS, TAB_SENDS, MERGE, ACTION_BAR,
                GAINS, VITALITY, STAT_BARS, BAR_NUMBERS));
        List<Setting<?>> all = List.copyOf(list);
        Feature feature = context -> {
            settings = context.service(Settings.class);
            active = true;
            for (Setting<?> setting : all) {
                if (setting != TAB_SENDS && setting != MERGE && setting != ACTION_BAR && setting != GAINS && setting != VITALITY
                        && setting != STAT_BARS
                        && setting != BAR_NUMBERS && setting != PANEL_OPACITY) {
                    context.own(settings.onChange(setting, value -> relayout()));
                }
            }
            context.own(settings.onChange(VanillaStyle.CHAT, value -> relayout()));
            for (Setting<Boolean> fold : FOLDS.values()) context.own(settings.onChange(fold, value -> relayout()));
            context.own(settings.onChange(FILTER, value -> relayout()));
            dropOldWidth(settings);
            // The theme and font decide whether the calm chat and Oxanium apply at all.
            context.own(settings.onChange(io.github.maltenn.skyblockultimate.platform.ui.Appearance.THEME,
                    value -> relayout()));
            context.own(settings.onChange(io.github.maltenn.skyblockultimate.platform.ui.Appearance.FONT,
                    value -> relayout()));
            context.own(() -> {
                active = false;
                selected = Tab.ALL;
                relayout();
            });
            relayout();
        };
        return new FeatureDescriptor(FEATURE, Scope.always(), RulesRating.SAFE, true, () -> feature, () -> all);
    }

    /** Undoes the slider change of an earlier version, once; a width the player chose is never touched. */
    static void dropOldWidth(Settings store) {
        Minecraft minecraft = Minecraft.getInstance();
        var options = minecraft == null ? null : minecraft.options;
        if (store == null || options == null || !store.get(WIDTH_APPLIED)) {
            return; // before the game's options exist; clientStarted() tries again
        }
        if (Math.abs(options.chatWidth().get() - OLD_WIDTH) < 1e-3) {
            options.chatWidth().set(1.0);
            options.save();
        }
        store.set(WIDTH_APPLIED, false);
    }

    /** The game has started (its options are loaded). */
    public static void clientStarted() {
        if (active) {
            dropOldWidth(settings);
        }
    }

    /**
     * Moves the game's own chat sliders into our settings, so the setup tour's sliders start where the
     * player's chat is and have an effect.
     */
    public static void adoptSliders() {
        Minecraft minecraft = Minecraft.getInstance();
        if (settings == null || minecraft.options == null) {
            return;
        }
        var options = minecraft.options;
        boolean moved = false;
        if (own(options.chatWidth())) {
            settings.set(WIDTH, (long) Math.clamp(net.minecraft.client.gui.components.ChatComponent.getWidth(
                    options.chatWidth().get()), 160, 400));
            options.chatWidth().set(1.0);
            moved = true;
        }
        if (own(options.chatScale())) {
            settings.set(SIZE, (long) Math.clamp(Math.round(options.chatScale().get() * 100), 70, 130));
            options.chatScale().set(1.0);
            moved = true;
        }
        if (moved) {
            options.save();
        }
    }

    /** The game's own chat width and size sliders, which {@link #adoptSliders} takes over; empty before the options exist. */
    public static double[] sliders() {
        var options = Minecraft.getInstance() == null ? null : Minecraft.getInstance().options;
        return options == null ? new double[0] : new double[] {options.chatWidth().get(), options.chatScale().get()};
    }

    /** Puts the sliders back where {@link #sliders} found them. */
    public static void sliders(double width, double scale) {
        var options = Minecraft.getInstance() == null ? null : Minecraft.getInstance().options;
        if (options == null || options.chatWidth().get() == width && options.chatScale().get() == scale) {
            return;
        }
        options.chatWidth().set(Math.clamp(width, 0, 1));
        options.chatScale().set(Math.clamp(scale, 0, 1));
        options.save();
    }

    /** Whether the player moved this slider away from full, which is where the game starts it. */
    private static boolean own(net.minecraft.client.OptionInstance<Double> slider) {
        return slider.get() < 0.999;
    }

    /** The scale the chat is drawn and clicked at: our setting, unless the player moved the game's slider. */
    public static double scale(double game) {
        return on() && game > 0.999 ? settings.get(SIZE) / 100.0 : game;
    }

    /** {@link #scale(double)} from the game's options. */
    static float scale() {
        return (float) scale(Minecraft.getInstance().options.chatScale().get());
    }

    /** The chat's width in GUI pixels: our setting, unless the player moved the game's slider. */
    public static int width(int game) {
        if (!on() || own(Minecraft.getInstance().options.chatWidth())) {
            return game;
        }
        int guiWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int wanted = settings.get(WIDTH).intValue();
        return beside(guiWidth) ? Math.min(wanted, (int) room(guiWidth, ChatBacking.inset()))
                : Math.min(wanted, Math.max(LEAST, (int) (guiWidth / 2f - SIGHT - TEXT_ROOM - ChatBacking.inset())));
    }

    /** On a small screen the chat ends before the crosshair: with a few lines it stands as high as that. */
    private static final int SIGHT = 14, LEAST = 160;

    /** How wide the chat can be beside the hotbar, in GUI pixels. */
    static float room(float guiWidth, float inset) {
        return guiWidth / 2 - io.github.maltenn.skyblockultimate.platform.ui.VanillaMover.halfBars() - BESIDE_GAP - TEXT_ROOM - inset;
    }

    /** What the panel takes beside the chat's own width. */
    private static final int TEXT_ROOM = 10;

    /** Whether the closed chat stands beside the hotbar on a screen this wide. */
    public static boolean beside(float guiWidth) {
        return on() && settings.get(BESIDE) && room(guiWidth, ChatBacking.inset()) >= LEAST_BESIDE
                && !own(Minecraft.getInstance().options.chatWidth())
                && !io.github.maltenn.skyblockultimate.platform.ui.VanillaMover.moved(
                        io.github.maltenn.skyblockultimate.api.hud.VanillaElement.HOTBAR);
    }

    /** How far down the closed chat stands from the game's own place, in GUI pixels. */
    public static float drop(float guiWidth) {
        return beside(guiWidth) ? DROP : 0;
    }

    /** Whether the player wants XP, drill fuel, armor stacks and other small stats over the hotbar. */
    static boolean gains() {
        return setting(GAINS);
    }

    /** Whether the player wants Vitality over the hotbar. */
    static boolean vitality() {
        return setting(VITALITY);
    }

    private static int fitted = -1;

    /** Breaks the lines anew after the window or its GUI scale changed the room beside the hotbar. Once a tick. */
    public static void fit() {
        int now = on() ? width() : -1;
        if (now != fitted) {
            boolean first = fitted < 0;
            fitted = now;
            if (!first && now >= 0) relayout();
        }
    }

    /** {@link #width(int)} from the game's options. */
    static int width() {
        return width(net.minecraft.client.gui.components.ChatComponent.getWidth(
                Minecraft.getInstance().options.chatWidth().get()));
    }

    /** The closed chat's height: our number of lines, unless the player moved the game's slider. */
    public static int closedHeight(int game, int lineHeight) {
        double slider = Minecraft.getInstance().options.chatHeightUnfocused().get();
        double start = net.minecraft.client.gui.components.ChatComponent.defaultUnfocusedPct();
        return on() && Math.abs(slider - start) < 1e-3 ? closedLines(lineHeight) * lineHeight : game;
    }

    /** Our number of lines, or as many as fit under the cards on the left of a small window. */
    private static int closedLines(int lineHeight) {
        int wanted = settings.get(LINES).intValue();
        var host = VanillaStyle.host();
        if (host == null) {
            return wanted;
        }
        var window = Minecraft.getInstance().getWindow();
        int guiWidth = window.getGuiScaledWidth();
        float bottom = window.getGuiScaledHeight() - 40
                - io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.closedChatLift(guiWidth);
        return ChatRoom.lines(wanted, bottom, Math.min(reach(), guiWidth / 2f), lineHeight * scale(), host.cards());
    }

    /**
     * Where the closed chat's newest lines are, whether or not there are any now: the {@link ChatRoom#LEAST} it
     * never goes under. Cards at their default spot keep out of it. Null while the game shows no chat.
     */
    public static Rect leastPlace(int guiWidth, int guiHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!on() || minecraft.options.chatVisibility().get() == ChatVisiblity.HIDDEN) {
            return null;
        }
        int line = (int) (9 * (spacing(minecraft.options.chatLineSpacing().get()) + 1.0));
        float down = drop(guiWidth);
        float lift = down == 0 ? StatBars.chatLift(guiWidth) : -down;
        float top = guiHeight - 40 - lift - ChatRoom.LEAST * line * scale() - ChatRoom.GAP;
        return new Rect(0, top, Math.min(reach(), guiWidth / 2f), guiHeight - 37 - lift - top);
    }

    /** Everything the closed chat may cover, in GUI pixels: its lines come and go within it. */
    public static Rect closedPlace(int guiWidth, int guiHeight) {
        var options = Minecraft.getInstance().options;
        int line = (int) (9 * (options.chatLineSpacing().get() + 1.0));
        float tall = closedHeight(net.minecraft.client.gui.components.ChatComponent.getHeight(options.chatHeightUnfocused().get()), line)
                * options.chatScale().get().floatValue();
        float bottom = guiHeight - 40 - io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost.closedChatLift(guiWidth);
        float top = Math.max(0, bottom - tall);
        return new Rect(0, top, Math.min(reach(), guiWidth), Math.max(0, bottom - top));
    }

    /** How far the closed chat reaches over the screen, in GUI pixels. */
    public static float reach() {
        return width() + TEXT_ROOM + ChatBacking.inset();
    }

    /** The fold settings, for the game test. */
    public static Setting<Boolean> foldSetting(ChatFold fold) {
        return FOLDS.get(fold);
    }

    /** Whether the calm chat is on (feature on, our chat look on, no failure this session). */
    public static boolean on() {
        return active && settings != null && VanillaStyle.on(VanillaStyle.Area.CHAT);
    }

    private static boolean folds(ChatFold fold) {
        return setting(FILTER) && setting(FOLDS.get(fold));
    }

    private static boolean setting(Setting<Boolean> setting) {
        return settings != null && settings.get(setting);
    }

    /** Whether new lines get our panel while the chat is closed. */
    static boolean backed() {
        return settings == null || "always".equals(settings.get(BACKGROUND));
    }

    /** How solid the panel behind new lines is, 0 to 1. */
    static float panelOpacity() {
        return settings == null ? 0.5f : settings.get(PANEL_OPACITY) / 100f;
    }

    /** How solid the open chat's panel is, 0 to 1. */
    static float sheetOpacity() {
        return Math.min(1, panelOpacity() + OPEN_STEP);
    }

    /**
     * The open chat's height: while the game's slider is at its full default, its top stops at about
     * the crosshair (round 9, Marc) instead of 180 GUI pixels up; a height the player set is kept.
     */
    public static int openHeight(int height) {
        if (!on()) {
            return height;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.chatHeightFocused().get() < 0.999) {
            return height;
        }
        float room = minecraft.getWindow().getGuiScaledHeight() / 2f - 40;
        return Math.min(height, Math.max(36, Math.round(room / scale())));
    }

    /** Whether the open chat shows the tab row. */
    public static boolean tabsOn() {
        return on() && setting(TABS);
    }

    /** Whether chat lines are laid out in Oxanium now. */
    public static boolean smooth() {
        return on() && setting(SMOOTH) && UiFonts.smooth();
    }

    /** Whether the action bar gets its backing and Oxanium. */
    public static boolean actionBarOn() {
        return active && settings != null && setting(ACTION_BAR) && VanillaStyle.on(VanillaStyle.Area.ACTION_BAR);
    }

    static boolean numbers() {
        return settings == null || settings.get(BAR_NUMBERS);
    }

    /** Whether the stat bars setting is on (the rest of the conditions are in {@link StatBars}). */
    static boolean barsSetting() {
        return setting(STAT_BARS);
    }

    public static Tab selected() {
        return tabsOn() ? selected : Tab.ALL;
    }

    public static boolean unread(Tab tab) {
        return UNREAD[tab.ordinal()];
    }

    /** The line spacing the chat uses: the player's, or at least {@link #ROOMY_SPACING} with Roomy lines. */
    public static double spacing(double player) {
        return on() && setting(ROOMY) ? Math.max(player, ROOMY_SPACING) : player;
    }

    /** Selects a tab (a click on it); sends the channel command only if the player turned that on. */
    public static void select(Tab tab) {
        seen(tab);
        if (tab == selected) {
            return;
        }
        selected = tab;
        relayout();
        var where = context.get();
        String command = toSend(tab);
        if (setting(TAB_SENDS) && command != null && where != null && where.onHypixel()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.getConnection() != null) {
                minecraft.player.connection.sendCommand(command);
            }
        }
    }

    /**
     * Goes to a tab that shows this message outside the search, when the chosen one does not. Sends nothing, so
     * where the player talks stays the same, and lays nothing out. False when no tab shows it.
     */
    public static boolean reveal(GuiMessage message) {
        if (shown(message.content())) return true;
        if (!tabsOn()) return false;
        Tab before = selected;
        for (Tab tab : List.of(Tab.ALL, Tab.SYSTEM)) {
            selected = tab;
            if (!shown(message.content())) continue;
            seen(tab);
            return true;
        }
        selected = before;
        return false;
    }

    /** Who could read this message. */
    public static ChatChannel channel(Component content) {
        var kind = classify(content);
        return kind == null ? ChatChannel.SYSTEM : kind.channel();
    }

    /** The player or NPC who said this, or empty. */
    public static String sender(Component content) {
        return classifier == null ? "" : classifier.sender(withoutChip(content.getString())).orElse("");
    }

    /** The colour of the words a search found. */
    public static int hitColor() {
        return VanillaStyle.theme().color(ThemeTokens.ACCENT_TEXT) & 0xFFFFFF;
    }

    /** The lines of this tab are in front of the player now. */
    private static void seen(Tab tab) {
        if (tab == Tab.ALL) {
            // All shows every channel, so nothing is left unseen.
            java.util.Arrays.fill(UNREAD, false);
        } else {
            UNREAD[tab.ordinal()] = false;
            boolean left = false;
            for (Tab other : Tab.values()) {
                left |= other != Tab.ALL && UNREAD[other.ordinal()];
            }
            UNREAD[Tab.ALL.ordinal()] = left;
        }
    }

    /** Lays the chat out again, so a changed tab, fold or font applies to the whole history. */
    static void relayout() {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.gui != null && minecraft.gui.hud != null && minecraft.gui.hud.getChat() instanceof View view) {
                view.sbu$refresh();
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("Skyblock Ultimate: chat relayout skipped", e);
        }
    }

    /** The classification of a message, or {@code null} without patterns; a merge chip is not part of it. */
    static ChatClassifier.Classified classify(Component content) {
        if (classifier == null) {
            return null;
        }
        // Our own marks and the chosen order of name and level are not what the server's patterns read.
        return classifier.classify(withoutChip(ChatFilterHook.beforeLayout(content, content.getString())));
    }

    private static final java.util.regex.Pattern CHIP = java.util.regex.Pattern.compile("  ×\\d+$");

    /** {@code text} without a trailing merge chip ({@code "  ×3"}). */
    static String withoutChip(String text) {
        return CHIP.matcher(text).replaceFirst("");
    }

    /**
     * The pattern catalogue changed (a data-repo override): classifications are made again and the
     * history laid out with them. Any thread.
     */
    public static void patternsChanged() {
        Minecraft.getInstance().execute(() -> {
            if (classifier != null) {
                classifier.clearCache();
            }
            relayout();
        });
    }

    /** The connection ended: the next server starts on All with no unread dots and no merge in progress. */
    public static void sessionEnded() {
        boolean wasFiltered = selected != Tab.ALL;
        reset();
        if (wasFiltered) {
            relayout();
        }
    }

    /**
     * Whether a message's lines are laid out now (the game still keeps it in its history):
     * protected lines always; System shows every server line, folded ones included; other tabs
     * hide folded noise and show their channel.
     */
    public static boolean shows(GuiMessage message) {
        return ChatSearchBar.active() ? ChatSearchBar.finds(message) : shown(message.content());
    }

    private static boolean shown(Component content) {
        if (!on()) {
            return true;
        }
        try {
            ChatClassifier.Classified kind = classify(content);
            if (kind == null) {
                return true;
            }
            return in(selected(), kind);
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
            return true;
        }
    }

    /**
     * Whether a classified message shows in {@code tab}: kept lines everywhere (in Chat only those
     * from people); System every server line, folded ones included; other tabs their channel
     * without folded noise.
     */
    static boolean in(Tab tab, ChatClassifier.Classified kind) {
        if (kind.protect()) {
            return tab != Tab.CHAT || kind.people();
        }
        if (tab == Tab.SYSTEM) {
            // Every folded line stays reachable here, public ads included.
            return kind.channel() == ChatChannel.SYSTEM || kind.channel() == ChatChannel.NPC || kind.fold().isPresent();
        }
        Optional<ChatFold> fold = kind.fold();
        if (fold.isPresent() && folds(fold.get())) {
            return false;
        }
        return switch (tab) {
            case ALL -> true;
            case CHAT -> kind.people();
            default -> Tab.of(kind.channel()) == tab;
        };
    }

    /**
     * A message arrives: marks unread tabs and merges a repeat of the newest line into it (the
     * earlier copy leaves the history and the new one carries a {@code ×N} chip).
     */
    public static Component arrived(Component content, View view, int ticks) {
        if (!on() || content == null) {
            return content;
        }
        try {
            ChatClassifier.Classified kind = classify(content);
            if (kind != null && tabsOn() && selected != Tab.ALL && !in(selected, kind)) {
                boolean folded = kind.fold().isPresent() && folds(kind.fold().get());
                for (Tab tab : Tab.values()) {
                    if (tab != selected && !folded && in(tab, kind)) {
                        UNREAD[tab.ordinal()] = true;
                    }
                }
            }
            return merged(content, view, ticks, setting(MERGE));
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
            return content;
        }
    }

    static Component merged(Component content, View view, int ticks, boolean merge) {
        String plain = content.getString();
        List<GuiMessage> messages = view.sbu$messages();
        List<ClickEvent> clicks = clicks(content);
        boolean repeat = merge && plain.equals(lastPlain) && clicks.equals(lastClicks)
                && ticks - lastTicks <= MERGE_TICKS
                && !plain.isBlank() && !messages.isEmpty() && messages.getFirst().content() == lastAdded;
        lastPlain = plain;
        lastClicks = clicks;
        lastTicks = ticks;
        if (!repeat) {
            repeats = 1;
            lastAdded = content;
            return content;
        }
        repeats++;
        messages.removeFirst();
        view.sbu$refresh();
        lastAdded = Component.empty().append(content)
                .append(Component.literal("  ×" + repeats).setStyle(Style.EMPTY.withColor(CHIP_RGB)));
        return lastAdded;
    }

    /** What a click in the line does. Two sales in the same words open two auctions, so they are no repeat. */
    static List<ClickEvent> clicks(Component content) {
        List<ClickEvent> found = new ArrayList<>();
        content.visitUnbounded((style, text) -> {
            if (style.getClickEvent() != null && !found.contains(style.getClickEvent())) {
                found.add(style.getClickEvent());
            }
            return Optional.empty();
        }, Style.EMPTY);
        return found;
    }

    /** A message's text as it is laid out: in Oxanium without the game's shadow when smooth. */
    public static Component lineText(Component content) {
        if (!smooth()) {
            return content;
        }
        try {
            // Medium weight: Regular read too thin on the backing (Marc, round 4). ChatBacking draws the edge.
            StyledText.Look look = new StyledText.Look(ServerColors.Where.CHAT, TextStyle.MEDIUM, -1, true);
            return StyledText.component(StyledText.restyle(content.getVisualOrderText(), look));
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
            return content;
        }
    }

    /** The wrapped lines without separator lines (when that fold is on and anything else is left). */
    public static List<FormattedCharSequence> lines(List<FormattedCharSequence> lines) {
        if (!on() || lines.size() < 2 || !folds(ChatFold.SEPARATORS)) {
            return lines;
        }
        List<FormattedCharSequence> kept = new ArrayList<>(lines.size());
        for (FormattedCharSequence line : lines) {
            if (!ChatClassifier.isSeparator(StyledText.plain(line).strip())) {
                kept.add(line);
            }
        }
        return kept.isEmpty() ? lines : kept;
    }

    /** The plain text of a laid-out line, for the game test. */
    public static String plain(FormattedCharSequence line) {
        return StyledText.plain(line);
    }

    /** Clears the session state (the game test starts from a known chat). */
    public static void reset() {
        selected = Tab.ALL;
        java.util.Arrays.fill(UNREAD, false);
        lastPlain = null;
        lastAdded = null;
        lastClicks = List.of();
        repeats = 1;
        lastCommand = null;
    }

    static PatternCatalog catalog() {
        return catalog;
    }
}
