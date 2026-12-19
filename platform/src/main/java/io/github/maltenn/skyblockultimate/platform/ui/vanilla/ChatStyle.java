package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.domain.chat.ChatChannel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.chat.ChatFold;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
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
    /**
     * Whether the narrower default chat width was applied once (round 6). Internal: not listed in
     * the settings screen; the width itself is the game's own Chat Settings slider.
     */
    public static final Setting<Boolean> WIDTH_APPLIED = Setting.toggle("appearance.chat.default_width_applied", false);
    /**
     * The chat width the mod starts players on (round 6, Marc: the chat "takes almost the whole
     * screen" with blank space beside the words): the game's Chat Width slider at 60 %, 208 GUI
     * pixels instead of its 320 (about 40 % of a 1080p screen), which fits a typical SkyBlock line.
     * Applied once, only while the slider is still at the game's default; the player moves it
     * freely after that, in every look.
     */
    public static final double DEFAULT_WIDTH = 0.6;
    private static final Map<ChatFold, Setting<Boolean>> FOLDS = new EnumMap<>(ChatFold.class);

    static {
        for (ChatFold fold : ChatFold.values()) {
            FOLDS.put(fold, Setting.toggle("appearance.chat.fold_" + fold.key(), true));
        }
    }

    /**
     * The panel behind the chat (round 9, Marc: transparent "when text pops up in chat while you
     * aren't focused", the blue one when it is open): {@code open} only behind the open chat,
     * {@code always} behind new lines too, {@code clear} barely there even then.
     */
    public static final Setting<String> BACKGROUND = Setting.choice("appearance.chat.background", "always",
            "always", "open", "clear");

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
    private static int lastTicks;
    private static int repeats = 1;

    private ChatStyle() {
    }

    /** The patterns the classifier reads (the session's catalogue, so data-repo overrides apply). */
    public static void setCatalog(PatternCatalog value) {
        catalog = value;
        classifier = value == null ? null : new ChatClassifier(value);
    }

    /** Where the player is, so a tab click sends {@code /chat} only on Hypixel. */
    public static void setContext(
            java.util.function.Supplier<io.github.maltenn.skyblockultimate.api.feature.GameContext> value) {
        context = value;
    }

    /** The feature that carries the chat settings. */
    public static FeatureDescriptor feature() {
        List<Setting<?>> list = new ArrayList<>(List.of(BACKGROUND, SMOOTH, ROOMY, TABS, TAB_SENDS, MERGE, ACTION_BAR,
                STAT_BARS));
        list.addAll(FOLDS.values());
        List<Setting<?>> all = List.copyOf(list);
        Feature feature = context -> {
            settings = context.service(Settings.class);
            active = true;
            for (Setting<?> setting : all) {
                if (setting != TAB_SENDS && setting != MERGE && setting != ACTION_BAR && setting != STAT_BARS) {
                    context.own(settings.onChange(setting, value -> relayout()));
                }
            }
            context.own(settings.onChange(VanillaStyle.CHAT, value -> relayout()));
            applyDefaultWidth(settings);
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

    /**
     * Narrows the chat once (see {@link #DEFAULT_WIDTH}): only when the game's Chat Width is still
     * its default (full); a width the player chose is never touched. Client-side display only.
     */
    static void applyDefaultWidth(Settings store) {
        if (store == null || store.get(WIDTH_APPLIED)) {
            return;
        }
        try {
            Minecraft minecraft = Minecraft.getInstance();
            var options = minecraft == null ? null : minecraft.options;
            if (options == null) {
                return; // before the game's options exist; clientStarted() tries again
            }
            if (options.chatWidth().get() >= 0.999) {
                options.chatWidth().set(DEFAULT_WIDTH);
                options.save();
                LOG.info("Skyblock Ultimate: chat width set to {} % (adjust it in Chat Settings)",
                        Math.round(DEFAULT_WIDTH * 100));
            }
            store.set(WIDTH_APPLIED, true);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Skyblock Ultimate could not set the default chat width; the game's width stays", e);
        }
    }

    /** The game has started (its options are loaded): the one-time chat width, if still due. */
    public static void clientStarted() {
        if (active) {
            applyDefaultWidth(settings);
        }
    }

    /** The fold settings, for the game test. */
    public static Setting<Boolean> foldSetting(ChatFold fold) {
        return FOLDS.get(fold);
    }

    /** Whether the calm chat is on (feature on, our chat look on, no failure this session). */
    public static boolean on() {
        return active && settings != null && VanillaStyle.on(VanillaStyle.Area.CHAT);
    }

    private static boolean setting(Setting<Boolean> setting) {
        return settings != null && settings.get(setting);
    }

    /** Whether new lines get our panel while the chat is closed. */
    static boolean backed() {
        return settings == null || "always".equals(settings.get(BACKGROUND));
    }

    /** How solid the open chat's panel is, 0 to 1. */
    static float sheetOpacity() {
        return settings != null && "clear".equals(settings.get(BACKGROUND)) ? 0.4f : 0.84f;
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
        return Math.min(height, Math.max(36, Math.round(room / minecraft.options.chatScale().get().floatValue())));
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
        return active && settings != null && setting(ACTION_BAR) && VanillaStyle.on(VanillaStyle.Area.ACTION_BAR)
                && !"vanilla".equals(settings.get(io.github.maltenn.skyblockultimate.platform.ui.Appearance.THEME));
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
        if (tab == selected) {
            return;
        }
        selected = tab;
        relayout();
        var where = context.get();
        if (setting(TAB_SENDS) && tab.command() != null && where != null && where.onHypixel()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.getConnection() != null) {
                minecraft.player.connection.sendCommand(tab.command());
            }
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
        return classifier.classify(withoutChip(content.getString()));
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
        return shows(message.content());
    }

    private static boolean shows(Component content) {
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
        if (fold.isPresent() && setting(FOLDS.get(fold.get()))) {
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
                boolean folded = kind.fold().isPresent() && setting(FOLDS.get(kind.fold().get()));
                for (Tab tab : Tab.values()) {
                    if (tab != selected && !folded && in(tab, kind)) {
                        UNREAD[tab.ordinal()] = true;
                    }
                }
            }
            String plain = content.getString();
            List<GuiMessage> messages = view.sbu$messages();
            boolean repeat = setting(MERGE) && plain.equals(lastPlain) && ticks - lastTicks <= MERGE_TICKS
                    && !plain.isBlank() && !messages.isEmpty() && messages.getFirst().content() == lastAdded;
            lastPlain = plain;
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
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
            return content;
        }
    }

    /** A message's text as it is laid out: in Oxanium without the game's shadow when smooth. */
    public static Component lineText(Component content) {
        if (!smooth()) {
            return content;
        }
        try {
            boolean backed = Minecraft.getInstance().options.textBackgroundOpacity().get() >= 0.05 && backed();
            // Medium weight: Regular read too thin on the backing (Marc, round 4).
            StyledText.Look look = new StyledText.Look(ServerColors.Where.CHAT, TextStyle.MEDIUM, -1, backed);
            return StyledText.component(StyledText.restyle(content.getVisualOrderText(), look));
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.CHAT, e);
            return content;
        }
    }

    /** The wrapped lines without separator lines (when that fold is on and anything else is left). */
    public static List<FormattedCharSequence> lines(List<FormattedCharSequence> lines) {
        if (!on() || lines.size() < 2 || !setting(FOLDS.get(ChatFold.SEPARATORS))) {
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
        repeats = 1;
    }

    static PatternCatalog catalog() {
        return catalog;
    }
}
