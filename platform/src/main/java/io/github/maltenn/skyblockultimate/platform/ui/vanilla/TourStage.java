package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import com.google.gson.JsonElement;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.alert.NoticeSample;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.CardSample;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.hud.MomentMotion;
import io.github.maltenn.skyblockultimate.core.hud.MomentStage;
import io.github.maltenn.skyblockultimate.core.hud.Season;
import io.github.maltenn.skyblockultimate.core.hud.SeasonEdge;
import io.github.maltenn.skyblockultimate.core.item.MenuScaleMath;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPage;
import io.github.maltenn.skyblockultimate.core.dialogue.DialogueView;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcDialogue;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.CardEffect;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Landing;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.SafeColors;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextEdge;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.board.Board;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.core.ui.board.IslandLook;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.features.dungeons.DungeonCopilot;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.LevelPlate;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.MomentLayer;
import io.github.maltenn.skyblockultimate.platform.ui.Sizes;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMenus;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The setup tour's sample screen (docs/style-builder.md): a SkyBlock moment with made-up numbers,
 * drawn by the same painters as the real thing and read from the same settings, so a changed option
 * shows here exactly as it will in play. Everything stands in its real size at the player's GUI scale (Marc, 2027-01-01):
 * a part too large for the stage runs over its edge instead of shrinking. Each part of the tour lights its own samples
 * and dims the rest. Client thread only.
 */
public final class TourStage {
    /** The narrowest stage the samples are laid out for; only on a smaller one are they drawn smaller than in play. */
    private static final float LEAST_WIDTH = 262;
    private static final float LEAST_HEIGHT = 230;
    private static final int GOLD = 0xFFFFAA00;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static final List<String> MESSAGES = List.of(
            "§3Your Farming skill is now level §b38§3!",
            "§b[MVP§c+§b] Kelpie§f: anyone up for Floor 5?",
            "§eYou bought §fEnchanted Bread §ex16 for §67,200 Coins§e.",
            "§2Guild > §a[VIP] Tobin §e[Officer]§f: event at eight",
            "§6§lRARE DROP! §9Enchanted Ender Pearl",
            "§7Mossy: thanks for the help earlier",
            "§9Party §8> §b[MVP§c+§b] Kelpie§f: warping in ten",
            "§aYou sold §fEnchanted Carrot §ax64 for §612,800 Coins§a!",
            "§dFrom §a[VIP] Tobin§7: gz on the drop!",
            "§eThe Dark Auction opens in §c5 minutes§e.");
    private static final List<String> SWORD = List.of("§6Hyperion", "§7Damage: §c+260", "§7Strength: §c+150",
            "§7Intelligence: §a+350", "§7Ferocity: §a+30", "",
            "§d§lUltimate Wise V§9, §6Critical VII§9, §9Cleave V", "§9Ender Slayer VI§9, §6Giant Killer VII§9, §9Looting IV",
            "§6Sharpness VII§9, §9Vampirism V§9, §9Venomous V", "§9Lethality V§9, §9Thunderlord V§9, §9Smite VI", "",
            "§7Deals +§c50% §7damage to Withers.", "",
            "§6§lLEGENDARY DUNGEON SWORD");
    private static final PriceCard PRICE = new PriceCard("Lowest BIN", 780_000_000, "", false, List.of(), List.of(), List.of());
    /** Slot, item and rarity of the sample chest. */
    private static final String[][] CHEST = {{"10", "diamond_sword", "legendary"}, {"11", "golden_carrot", "rare"},
        {"12", "enchanted_book", "epic"}, {"13", "nether_star", "mythic"}, {"14", "ender_pearl", "uncommon"},
        {"15", "emerald", "rare"}, {"16", "blaze_rod", "epic"}};
    private static final String[][] TABS = {{"ender_chest", "Storage"}, {"gold_ingot", "Auctions"}, {"golden_carrot", "Bazaar"},
        {"bone", "Pets"}, {"diamond_chestplate", "Wardrobe"}, {"redstone", "Accessories"}};

    private static final String[] HOTBAR = {"diamond_sword", "bow", "golden_hoe", "ender_pearl", null, null, null, null,
        "nether_star"};

    private final HudHost host;
    private final Settings settings;
    private final StatBars.Bar health = new StatBars.Bar(true);
    private final StatBars.Bar mana = new StatBars.Bar(false);
    private final StatBars.Bar tileHealth = new StatBars.Bar(true);
    private final SeasonEdge edges = new SeasonEdge();
    private final NpcDialogue dialogue = new NpcDialogue();
    private final DialogueView.Page page = new DialogueView.Page();
    private GuiGraphicsExtractor graphics;
    private MinecraftPainter out;
    private Theme theme;
    private float w;
    private float h;
    private float all;
    /** Of the last frame: how large one pixel of the samples is, and where the parts stood, for the game test. */
    private float shrunk = 1;
    /** Whether something had no room in its real size. */
    private boolean smaller;
    private final Map<String, Rect> drawn = new HashMap<>();
    /** The chat of this part reaches over the hotbar, so the health and mana above it stay out. */
    private boolean chatOver;

    public TourStage(HudHost host) {
        this.host = host;
        this.settings = host.kernel().settings();
        dialogue.setInstant(true);
        dialogue.offer("Elder", "Welcome back! The Farm Merchant was asking about you this morning.", 0);
    }

    /**
     * Draws the samples of one part.
     *
     * @param part the part's id in {@code style-builder.json}; "done" lights everything
     * @param typing whether the chat shows as it does while the player types
     */
    public void draw(GuiGraphicsExtractor target, Rect area, String part, boolean typing) {
        graphics = target;
        theme = VanillaStyle.theme();
        float scale = Math.min(1, Math.min(area.width() / LEAST_WIDTH, area.height() / LEAST_HEIGHT));
        shrunk = scale;
        smaller = scale < 1;
        drawn.clear();
        w = (float) Math.floor(area.width() / scale);
        h = (float) Math.floor(area.height() / scale);
        all = graphics.guiWidth() / scale;
        out = host.painter().begin(graphics);
        graphics.pose().pushMatrix();
        graphics.pose().translate(area.x(), area.y());
        graphics.pose().scale(scale);
        chatOver = List.of("text", "chat", "done").contains(part) && chatWidth() + 12 > w / 2 - 91;
        try {
            switch (part) {
                case "text" -> {
                    hotbar(1, false);
                    chat(false, false);
                    boardAboveChat();
                    // On a narrow stage the third card would run into the scoreboard.
                    cards(1, w < 330 ? 2 : 3);
                }
                case "chat" -> {
                    hotbar(1, false);
                    cards(1);
                    veil();
                    chat(typing, true);
                }
                case "scoreboard" -> {
                    hotbar(1, false);
                    cards(1);
                    veil();
                    board(h * 0.9f);
                }
                case "cards" -> {
                    hotbar(1, false);
                    if (w > 420) {
                        board(h);
                    }
                    veil();
                    cards(1);
                }
                case "inventory" -> {
                    cards(1);
                    veil();
                    hotbar(1, false);
                    inventory();
                }
                case "bars" -> {
                    cards(1);
                    veil();
                    hotbar(1, true);
                }
                case "tab" -> {
                    hotbar(1, false);
                    veil();
                    tabList();
                }
                case "notices" -> {
                    hotbar(1, false);
                    veil();
                    notices();
                }
                case "screens" -> {
                    veil();
                    screens();
                }
                case "way" -> {
                    veil();
                    way();
                }
                case "safe" -> {
                    veil();
                    safe();
                }
                case "preset" -> {
                    hotbar(1, false);
                    String level = host.kernel().presets().global();
                    if (!level.equals(Presets.MINIMAL)) {
                        board(h);
                    }
                    cards(1, level.equals(Presets.MINIMAL) ? 1 : level.equals(Presets.BALANCED) ? 2 : 3);
                }
                case "tooltips" -> {
                    veil();
                    tooltip();
                }
                case "menus" -> {
                    veil();
                    menus();
                }
                case "pause" -> {
                    veil();
                    pause();
                }
                case "sounds" -> veil(); // WelcomeScreen puts its keys to press here
                case "motion" -> {
                    veil();
                    show().draw(out, theme, w, h);
                }
                default -> {
                    hotbar(1, true);
                    chat(false, false);
                    boardAboveChat();
                    // On a narrow stage the third card would run into the scoreboard.
                    cards(1, w < 330 ? 2 : 3);
                }
            }
            if (smaller) {
                out.text("Smaller here than in play", 6, h - 76, TextStyle.CAPTION, 0xFFC8CCE0, TextShadow.QUIET);
            }
        } finally {
            out.end();
            graphics.pose().popMatrix();
        }
    }

    /** Dims what is not the part's own, over the whole screen: beside the panel nothing stays lit. */
    private void veil() {
        out.fillRect(0, 0, all, h, 0, 0x8C05061A);
    }

    private double now() {
        return host.clock().now();
    }

    private boolean still() {
        return host.clock().reducedMotion();
    }

    // ---- cards ----------------------------------------------------------------------------------

    static Element.Box card(int which) {
        return (Element.Box) switch (which) {
            case 0 -> Ui.card(Ui.row("Dark Auction", "12m", Tone.WARNING));
            case 1 -> Ui.card(Ui.itemRow("minecraft:golden_hoe", "Farming", "184k XP/h"), List.of(
                    Ui.meter(0.62f, Tone.ACCENT), Ui.row("Level 39", "3h 10m")));
            default -> Ui.card(Ui.row("Coins per hour", "2.4M", Tone.SUCCESS));
        };
    }

    static final Id[] CARDS = {Id.of("everyday.event_timers"), Id.of("everyday.skill_tracker"),
        Id.of("everyday.coin_tracker")};

    /** The three cards down the left side; returns where they end. */
    private int shadow() {
        return settings.get(Appearance.DROP_SHADOW).intValue();
    }

    private void cards(float scale) {
        cards(scale, CARDS.length);
    }

    private float cardSize() {
        return settings.get(Appearance.CARD_SIZE) / 100f * hudSize();
    }

    /** What the HUD layout does to all cards and pop-ups at this GUI scale. */
    private float hudSize() {
        return HudSpace.of(w, h, Minecraft.getInstance().getWindow().getGuiScale(), host.layout()).factor();
    }

    /** Where a part stood in the last frame, in GUI pixels, or {@link Rect#EMPTY}. */
    public Rect drawn(String what) {
        return drawn.getOrDefault(what, Rect.EMPTY);
    }

    private void note(String what, float x, float y, float width, float height) {
        drawn.put(what, new Rect(x * shrunk, y * shrunk, width * shrunk, height * shrunk));
    }

    private void cards(float zoom, int count) {
        float scale = zoom * cardSize();
        CardLook look = CardLook.of(settings.get(Appearance.CARD_LOOK));
        float y = 8;
        out.withEdge(TextEdge.of(settings.get(Appearance.TEXT_EDGE)));
        if ("docked".equals(settings.get(Appearance.HUD_RHYTHM))) {
            List<Element.Box> cards = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                cards.add(card(i));
            }
            DrawList list = new DrawList();
            Size size = CardSample.docked(cards, List.of(CARDS).subList(0, count), look, shadow(), theme,
                    MEASURE, 122, list);
            note("cards", 8, 8, size.width() * scale, size.height() * scale);
            out.pushTransform(8, 8, scale);
            list.replay(out);
            if (settings.get(Appearance.SEASON) && look != CardLook.BARE) {
                Season season = Season.on(LocalDate.now());
                edges.paint(out, season == null ? Season.CHRISTMAS : season, size.width(), 7, false, true, 0);
            }
            out.popTransform();
            out.withEdge(null);
            return;
        }
        for (int i = 0; i < count; i++) {
            DrawList list = new DrawList();
            Size size = CardSample.record(card(i), CARDS[i], look, shadow(), theme, MEASURE, list);
            out.pushTransform(8, Math.round(y), scale);
            list.replay(out);
            if (settings.get(Appearance.SEASON) && look != CardLook.BARE) {
                // Outside the holidays the snow stands for them all.
                Season season = Season.on(LocalDate.now());
                boolean badge = look == CardLook.BADGE;
                float inset = badge ? CardLook.BADGE_OUT : 0;
                out.pushTransform(inset, inset, 1);
                edges.paint(out, season == null ? Season.CHRISTMAS : season, size.width() - inset, i == 0 ? 7 : 4 + inset, badge, true, i);
                out.popTransform();
            }
            out.popTransform();
            y += (size.height() + 5) * scale;
        }
        out.withEdge(null);
    }

    // ---- scoreboard -----------------------------------------------------------------------------

    private Board sampleBoard(BoardLook look) {
        boolean icons = look != BoardLook.HYPIXEL && settings.get(VanillaStyle.SCOREBOARD_ICONS);
        boolean symbols = look != BoardLook.HYPIXEL && settings.get(VanillaStyle.SYMBOLS_ONLY);
        IslandLook hub = IslandLook.of("hub");
        return new Board(null, "Village", icons ? hub.item() : null, "10:40pm ☀  Late Winter 14th", hub.argb(), List.of(
                new Board.Value("Purse", "8,412,906", GOLD, icons || symbols ? Board.COIN : null, false, symbols),
                new Board.Value("Bits", "14,250", 0xFF55FFFF, icons || symbols ? "minecraft:diamond" : null, false, symbols),
                new Board.Heading("Objective", null, true),
                new Board.Line(List.of(new Board.Run("Talk to the Elder", 0xFFFFFF55)), null, false)));
    }

    private void boardAboveChat() {
        // Beside a chat this wide the board stands higher, so both can be read.
        boolean tight = chatWidth() + 140 > w;
        board(tight ? h * 0.55f : h);
    }

    private void board(float height) {
        float size = Sizes.of(Sizes.SCOREBOARD);
        out.pushTransform((w - 5) * (1 - size), height / 2 * (1 - size), size);
        boardAsItIs(height);
        out.popTransform();
    }

    private void boardAsItIs(float height) {
        if (!settings.get(VanillaStyle.SCOREBOARD)) {
            gameBoard(height);
            return;
        }
        BoardLook look = BoardLook.of(settings.get(VanillaStyle.SCOREBOARD_STYLE));
        SidebarStyle.draw(out, sampleBoard(look), look, w - 5, height, false);
        out.withEdge(null);
    }

    /** The game's own scoreboard. */
    private void gameBoard(float height) {
        Font font = Minecraft.getInstance().font;
        String[] lines = {"§712/21/26 §8m42F", "", " Late Winter 14th", " §710:40pm §e☀", " §7⏣ §bVillage", "",
            "Purse: §68,412,906", "Bits: §b14,250", "", "§fObjective", "§eTalk to the Elder", "", "§ewww.hypixel.net"};
        int wide = 0;
        for (String line : lines) {
            wide = Math.max(wide, font.width(line));
        }
        wide += 16;
        int x = Math.round(w) - wide - 1;
        int y = Math.round(height / 2 - (lines.length * 9 + 9) * 2 / 3f);
        y = Math.max(4, y);
        out.fillRect(x - 2, y, wide + 2, 9, 0, 0x66000000);
        out.fillRect(x - 2, y + 9, wide + 2, lines.length * 9, 0, 0x4D000000);
        graphics.text(font, "§e§lSKYBLOCK", x + (wide - font.width("§e§lSKYBLOCK")) / 2, y + 1, -1, false);
        for (int i = 0; i < lines.length; i++) {
            graphics.text(font, lines[i], x, y + 10 + i * 9, -1, false);
            String score = "§c" + (lines.length - i);
            graphics.text(font, score, x + wide - 1 - font.width(score), y + 10 + i * 9, -1, false);
        }
    }

    // ---- chat -----------------------------------------------------------------------------------

    private float chatWidth() {
        return !ChatStyle.on() ? 320 : ChatStyle.beside(w) ? Math.min(settings.get(ChatStyle.WIDTH), ChatStyle.room(w, 0))
                : settings.get(ChatStyle.WIDTH);
    }

    /** The newest messages laid out as the chat does; the last line is the newest. */
    private void chat(boolean typing, boolean all) {
        Font font = Minecraft.getInstance().font;
        boolean ours = ChatStyle.on();
        float scale = ours ? settings.get(ChatStyle.SIZE) / 100f : 1;
        int wide = Math.max(60, (int) Math.floor(Math.min(chatWidth(), w - 12) / scale));
        double spacing = ChatStyle.spacing(Minecraft.getInstance().options.chatLineSpacing().get());
        int entry = (int) (9 * (spacing + 1));
        int rise = (int) Math.round(8 * (spacing + 1) - 4 * spacing);
        int bottom = (int) Math.floor((h - 40 + (typing ? 0 : ChatStyle.drop(w))) / scale);
        int room = !typing ? ours ? settings.get(ChatStyle.LINES).intValue() : 10
                : (int) (Math.max(36, Math.min(180, h / 2 - 40)) / scale / entry);
        room = Math.min(room, (int) ((all ? h - 60 : h * 0.62f) / scale / entry));

        List<FormattedCharSequence> lines = new ArrayList<>();
        for (int i = MESSAGES.size() - 1; i >= 0 && lines.size() < room; i--) {
            Component text = Component.literal(MESSAGES.get(i));
            lines.addAll(0, font.split(ours ? ChatStyle.lineText(text) : text, wide));
        }
        if (lines.size() > room) {
            lines = lines.subList(lines.size() - room, lines.size());
        }
        if (typing && ours) {
            ChatSheet.paint(out, theme, Math.round(w), Math.round(h), lines.size(), false, -1, -1);
        } else if (typing) {
            out.fillRect(2, h - 14, w - 4, 12, 0, 0x80000000);
        }
        TextEdge edge = VanillaStyle.edge();
        boolean unshadowed = ours && (ChatStyle.smooth() || edge != TextEdge.SHADOW);
        int longest = 0;
        for (FormattedCharSequence line : lines) {
            longest = Math.max(longest, font.width(line));
        }
        int top = bottom - lines.size() * entry;
        out.pushTransform(4 * (ours ? scale : 1), 0, scale);
        if (!ours) {
            out.fillRect(-4, top, wide + 8, bottom - top, 0, 0x80000000);
        } else if (!typing && ChatStyle.backed()) {
            ChatBacking.panel(out, theme, -3, top - 2, longest + 7, bottom - top + 4,
                    Math.round(255 * ChatStyle.panelOpacity()));
        }
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            int y = top + (i + 1) * entry - rise;
            if (ours) {
                StyledText.edge(graphics, line, 0, y, 255, edge);
            }
            if (unshadowed) {
                line = StyledText.unshadowed(line);
            }
            if (VanillaStyle.remapColors()) {
                line = StyledText.restyle(line, StyledText.Look.colors(ServerColors.Where.CHAT));
            }
            graphics.text(font, line, 0, y, -1, true);
        }
        out.popTransform();
        if (typing) {
            graphics.text(font, ours ? ChatStyle.lineText(Component.literal("good game_")).getVisualOrderText()
                    : Component.literal("good game_").getVisualOrderText(), 6, Math.round(h) - 12, -1, !ChatStyle.smooth());
        }
    }

    // ---- hotbar, health and mana ----------------------------------------------------------------

    private static Identifier sprite(String name) {
        return Identifier.withDefaultNamespace(name);
    }

    private void blit(String name, float x, float y, int width, int height) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite(name), 0, 0, width, height);
        graphics.pose().popMatrix();
    }

    /** The hotbar at the bottom centre with the stats above it. */
    private void hotbar(float scale, boolean moving) {
        out.pushClip(0, 0, w, h);
        out.pushTransform(Math.round(w / 2 - 91 * scale), Math.round(h - 60 * scale), scale);
        // From here the hotbar's own corner is at 0, 38 of a 182 by 60 box. What stands over a larger part moves up.
        float bar = Sizes.of(Sizes.HOTBAR);
        float xp = Sizes.of(Sizes.XP_BAR);
        float stats = Sizes.of(Sizes.STAT_BARS);
        note("hotbar", w / 2 - 91 * bar * scale, h - 22 * bar * scale, 182 * bar * scale, 22 * bar * scale);
        out.pushTransform(91 - 91 * bar, 60 - 60 * bar, bar);
        if ("slab".equals(settings.get(VanillaStyle.HOTBAR))) {
            HotbarSlab.slab(out, theme, 0, 38, 9);
            HotbarSlab.selected(out, theme, 2, 40);
        } else {
            blit("hud/hotbar", 0, 38, 182, 22);
            blit("hud/hotbar_selection", -1, 37, 24, 23);
        }
        for (int i = 0; i < HOTBAR.length; i++) {
            if (HOTBAR[i] != null) {
                out.item("minecraft:" + HOTBAR[i], 3 + i * 20, 41, 16);
            }
        }
        out.popTransform();
        float up = 22 * (bar - 1);
        out.pushTransform(91 - 91 * xp, 37 - 37 * xp - up, xp);
        xp("matching".equals(settings.get(VanillaStyle.XP_BAR)), !chatOver && ourStats());
        out.popTransform();
        if (!chatOver) {
            out.pushTransform(91 - 91 * stats, 30 - 30 * stats - up - 6 * (xp - 1), stats);
            stats(0, 30, moving);
            out.popTransform();
        }
        out.popTransform();
        out.popClip();
    }

    /** The experience bar in a 182 by 60 box; {@code beside} our health and mana the level stands on their line. */
    private void xp(boolean ours, boolean beside) {
        if (ours) {
            StatBars.drawXp(out, 0, 30, 0.62f, 39, beside);
            return;
        }
        blit("hud/experience_bar_background", 0, 31, 182, 5);
        out.pushClip(0, 31, 113, 5);
        blit("hud/experience_bar_progress", 0, 31, 182, 5);
        out.popClip();
        Font font = Minecraft.getInstance().font;
        int x = 91 - font.width("39") / 2;
        for (int[] at : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
            graphics.text(font, "39", x + at[0], 25 + at[1], 0xFF000000, false);
        }
        graphics.text(font, "39", x, 25, 0xFF80FF20, false);
    }

    private boolean ourStats() {
        return ChatStyle.actionBarOn() && settings.get(ChatStyle.STAT_BARS);
    }

    /** What the sample player carries: item, count and rarity, from the first storage slot on. */
    private static final String[][] BAG = {{"diamond_pickaxe", "1", "EPIC"}, {"golden_carrot", "64", "UNCOMMON"},
        {"ender_pearl", "16", "COMMON"}, {"enchanted_book", "1", "RARE"}, null, {"blaze_rod", "32", "COMMON"},
        {"fishing_rod", "1", "LEGENDARY"}, {"wheat", "64", "COMMON"}, {"wheat", "64", "COMMON"}, {"emerald", "12", "RARE"},
        {"potion", "1", "COMMON"}, null, {"diamond", "48", "UNCOMMON"}, {"bone", "64", "COMMON"}, {"golden_apple", "3", "RARE"},
        null, {"wheat", "20", "COMMON"}, {"iron_ingot", "64", "COMMON"}, {"string", "31", "COMMON"}, null, null,
        {"totem_of_undying", "1", "MYTHIC"}, {"coal", "64", "COMMON"}, {"sugar_cane", "57", "COMMON"}};

    /** The player's inventory on screen, where its card starts: beside the hotbar, or over it on a narrow stage. */
    private void inventory() {
        if (!settings.get(Looks.INVENTORY)) {
            return;
        }
        int rows = settings.get(Looks.INVENTORY_HOTBAR) ? 4 : 3;
        boolean tall = "tall".equals(settings.get(Looks.INVENTORY_SHAPE));
        List<Ui.Slot> slots = new ArrayList<>();
        for (int i = 0; i < rows * 9; i++) {
            int at = tall ? i / rows + i % rows * 9 : i;
            String[] held = at < BAG.length ? BAG[at] : null;
            if (at >= 27) {
                String item = HOTBAR[at - 27];
                held = item == null ? null : new String[] {item, "1", "LEGENDARY"};
            }
            slots.add(held == null ? Ui.Slot.EMPTY : new Ui.Slot("minecraft:" + held[0], Integer.parseInt(held[1]),
                    settings.get(Looks.INVENTORY_RARITY) ? ColorRef.rgb(Rarity.valueOf(held[2]).rgb()).withOpacity(45) : null));
        }
        Element grid = Ui.slots(slots, tall ? rows : 9, settings.get(Looks.INVENTORY_BACKGROUND).intValue(),
                settings.get(Looks.INVENTORY_ITEMS).intValue());
        DrawList list = new DrawList();
        out.withEdge(TextEdge.of(settings.get(Appearance.TEXT_EDGE)));
        Size size = CardSample.record((Element.Box) grid, Id.of("everyday.inventory_hud"),
                CardLook.of(settings.get(Appearance.CARD_LOOK)), shadow(), theme, MEASURE, list);
        float scale = Sizes.of(Sizes.INVENTORY) * hudSize();
        boolean beside = w / 2 + 91 + size.width() * scale + 8 <= w;
        float x = Math.round(w - 8 - size.width() * scale);
        float y = Math.round(h - (beside ? 8 : 64) - size.height() * scale);
        note("inventory", x, y, size.width() * scale, size.height() * scale);
        out.pushClip(0, 0, w, h);
        out.pushTransform(x, y, scale);
        list.replay(out);
        out.popTransform();
        out.popClip();
        out.withEdge(null);
    }

    private void stats(float x, float bottom, boolean moving) {
        if (ourStats()) {
            // A hit, then healing: how the bars move is part of choosing them.
            int beat = moving && !still() ? (int) (now() / 1600) % 3 : 0;
            long hp = beat == 1 ? 1310 : beat == 2 ? 1980 : 2450;
            StatBars.draw(out, health, hp, 2600, 0, x, bottom, !still());
            StatBars.draw(out, mana, beat == 1 ? 640 : 1120, 1240, 0, x + 91 + StatBars.MANA_X, bottom, !still());
            return;
        }
        hearts(x, bottom - 9, 10);
        for (int i = 0; i < 10; i++) {
            blit("hud/food_empty", x + 173 - i * 8, bottom - 9, 9, 9);
            blit("hud/food_full", x + 173 - i * 8, bottom - 9, 9, 9);
        }
    }

    private void hearts(float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            blit("hud/heart/container", x + i * 8, y, 9, 9);
            blit("hud/heart/full", x + i * 8, y, 9, 9);
        }
    }

    // ---- tab list -------------------------------------------------------------------------------

    /** The player list in the design in force, smaller where the stage has no room for it. */
    private void tabList() {
        if (!settings.get(VanillaStyle.TAB_LIST)) {
            gameTab();
            return;
        }
        for (float scale = Sizes.of(Sizes.TAB_LIST); scale > 0.35f; scale -= 0.05f) {
            graphics.pose().pushMatrix();
            try {
                graphics.pose().scale(scale);
                if (TabListStyle.sample(graphics, settings.get(VanillaStyle.TAB_DESIGN), (int) (w / scale), (int) (h / scale),
                        theme)) {
                    smaller = scale < Sizes.of(Sizes.TAB_LIST);
                    return;
                }
            } finally {
                graphics.pose().popMatrix();
            }
        }
    }

    /** The game's own list: four columns as Hypixel fills them. */
    private void gameTab() {
        Font font = Minecraft.getInstance().font;
        int column = 0;
        for (String[] rows : TabListStyle.SAMPLE) {
            for (String row : rows) {
                column = Math.max(column, font.width(row) + 10);
            }
        }
        int wide = 4 * column + 15;
        float scale = Math.min(1, (w - 8) / wide);
        smaller = scale < 1;
        out.pushTransform(Math.round((w - wide * scale) / 2), 10 * scale, scale);
        out.fillRect(-1, -1, wide + 2, 182, 0, 0x80000000);
        for (int c = 0; c < 4; c++) {
            String[] rows = TabListStyle.SAMPLE[c];
            int x = c * (column + 5);
            for (int i = 0; i < 20; i++) {
                out.fillRect(x, i * 9, column, 8, 0, 0x20FFFFFF);
                if (i < rows.length && !rows[i].isEmpty()) {
                    PlayerFaceExtractor.extractRenderState(graphics, DefaultPlayerSkin.getDefaultSkin(), x, i * 9, 8);
                    graphics.text(font, rows[i], x + 10, i * 9, -1, true);
                }
            }
        }
        out.popTransform();
    }

    // ---- boss bars, notices and moments -----------------------------------------------------------

    /** The new level plays first, the new drop and the best hit after it, then all again with the next level. */
    private static final double PAUSE = 350;
    private static final BossEvent[] BOSSES = {boss("§5§lEnder Dragon", 0.62f, BossEvent.BossBarColor.PURPLE),
        boss("§c§lBarbarian Duke X", 0.35f, BossEvent.BossBarColor.RED)};
    private String[] played = {"", "", "", ""};
    private float[] sizesSeen;
    private double roundAt;
    private int round;
    private final DrawList drop = new DrawList();

    private static BossEvent boss(String name, float progress, BossEvent.BossBarColor color) {
        return new LerpingBossEvent(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), Component.literal(name),
                progress, color, BossEvent.BossBarOverlay.PROGRESS, false, false, false);
    }

    private void notices() {
        int left = Math.round(w / 2) - 91;
        float boss = Sizes.of(Sizes.BOSS_BARS);
        out.pushTransform(w / 2 * (1 - boss), 0, boss);
        for (int i = 0; i < BOSSES.length; i++) {
            int y = 12 + i * 19;
            if (BossBarStyle.bar(graphics, left, y, BOSSES[i])) {
                BossBarStyle.name(graphics, BOSSES[i].getName(), left + 91, y - 9);
            } else {
                gameBoss(BOSSES[i], left, y);
            }
        }
        out.popTransform();
        String level = settings.get(Looks.LEVEL_MOMENT);
        String hit = settings.get(Looks.BEST_HIT);
        String[] wanted = {level, hit, settings.get(AlertCenter.CARDS) + settings.get(AlertCenter.DESIGN),
            settings.get(Looks.NEW_DROP)};
        Moment moment = MomentLayer.sampleLevel(round);
        double dropAt = level.equals("off") ? 0 : MomentStage.length(moment) + PAUSE;
        double hitAt = dropAt + DropSample.LENGTH_MS + PAUSE;
        if (!Arrays.equals(wanted, played)) {
            // What was just picked plays at once.
            boolean before = wanted[0].equals(played[0]) && wanted[2].equals(played[2]);
            boolean onlyDrop = before && !wanted[3].equals(played[3]);
            boolean onlyHit = before && !onlyDrop && !wanted[1].equals(played[1]);
            roundAt = now() - (onlyDrop ? dropAt : onlyHit ? hitAt : 0);
            played = wanted;
        } else if (!still() && now() - roundAt >= hitAt + (hit.equals("off") ? 0 : MomentMotion.LENGTH_MS + PAUSE)) {
            roundAt = now();
            round++;
            return; // the next frame knows the times of the next level
        }
        float[] sizes = {Sizes.of(Sizes.NEW_LEVEL), Sizes.of(Sizes.BEST_HIT), Sizes.of(Sizes.NOTICES), Sizes.of(Sizes.NEW_DROP)};
        double[] stands = {MomentStage.length(moment) * 0.45, hitAt + MomentMotion.LENGTH_MS * 0.35, NoticeSample.LENGTH_MS / 3.0,
            dropAt + DropSample.LENGTH_MS * 0.4};
        for (int i = 0; i < sizes.length; i++) {
            if (sizesSeen != null && sizes[i] != sizesSeen[i]) {
                roundAt = now() - stands[i]; // while its size is being set it stays in sight
            }
        }
        sizesSeen = sizes;
        double at = still() ? 0 : now() - roundAt;
        boolean wide = w / 2 + 91 + 190 <= w;
        float news = Sizes.of(Sizes.NOTICES) * hudSize();
        float edge = w - 8;
        float top = wide ? 8 : 48;
        // From its corner at the top right, also while it only slides in there.
        out.pushTransform(settings.get(AlertCenter.CARDS) ? edge * (1 - news) : 0, settings.get(AlertCenter.CARDS) ? top * (1 - news) : 0,
                settings.get(AlertCenter.CARDS) ? news : 1);
        notice(at, top);
        out.popTransform();
        if (!level.equals("off") && at < MomentStage.length(moment)) {
            MomentLayer.sampleLevel(out, theme, level, moment, at, still(), Math.round(w), Math.round(h), h - 75);
        }
        if (still() || at >= dropAt && at < dropAt + DropSample.LENGTH_MS) {
            drop(wanted[3], still() ? Landing.DONE : at - dropAt);
        }
        // Standing still both would lie over each other on a small stage.
        if (!hit.equals("off") && (still() ? wide : at >= hitAt && at < hitAt + MomentMotion.LENGTH_MS)) {
            MomentLayer.sampleHit(out, at - hitAt, still(), Math.round(w), Math.round(h));
        }
    }

    private void drop(String look, double at) {
        String shown = !look.equals("look") ? look : settings.get(Appearance.THEME).equals("vanilla") ? "card" : "door";
        Element element = DropSample.of(shown);
        drop.clear();
        Size size = element instanceof Element.Box box
                ? CardSample.record(box, DropSample.WIDGET, CardLook.of(settings.get(Appearance.CARD_LOOK)), shadow(), theme, MEASURE, drop)
                : CardSample.plain(element, theme, MEASURE, false, drop);
        out.withEdge(TextEdge.of(settings.get(Appearance.TEXT_EDGE)));
        // Under the boss bars.
        float scale = Sizes.of(Sizes.NEW_DROP) * hudSize();
        if (scale == hudSize() && element instanceof Element.Reveal) {
            scale = HudRuntime.doorSize(1, h * shrunk / hudSize(), Minecraft.getInstance().getWindow().getGuiScale() * hudSize()) * hudSize();
        }
        out.pushTransform(Math.round((w - size.width() * scale) / 2), Math.round(8 + 38 * Sizes.of(Sizes.BOSS_BARS)), scale);
        drop.replay(out, null, now(), at);
        out.popTransform();
        out.withEdge(null);
    }

    private void gameBoss(BossEvent event, int x, int y) {
        String color = event.getColor() == BossEvent.BossBarColor.RED ? "red" : "purple";
        blit("boss_bar/" + color + "_background", x, y, 182, 5);
        out.pushClip(x, y, 182 * event.getProgress(), 5);
        blit("boss_bar/" + color + "_progress", x, y, 182, 5);
        out.popClip();
        Font font = Minecraft.getInstance().font;
        graphics.text(font, event.getName(), x + 91 - font.width(event.getName()) / 2, y - 9, -1, true);
    }

    private void notice(double at, float y) {
        if (!settings.get(AlertCenter.CARDS)) {
            Font font = Minecraft.getInstance().font;
            String line = "§9[SBU] §f" + NoticeSample.chat();
            out.fillRect(2, h - 62, font.width(line) + 8, 11, 0, 0x80000000);
            graphics.text(font, line, 6, Math.round(h) - 60, -1, true);
        } else if ("unroll".equals(settings.get(AlertCenter.DESIGN))) {
            NoticeSample.unroll(out, MEASURE, theme, at, still(), w - 1, y, host.clock().style());
        } else if (still() || at < NoticeSample.LENGTH_MS) {
            DrawList list = new DrawList();
            Size size = CardSample.record(NoticeSample.card(), NoticeSample.WIDGET,
                    CardLook.of(settings.get(Appearance.CARD_LOOK)), shadow(), theme, MEASURE, list);
            out.withEdge(TextEdge.of(settings.get(Appearance.TEXT_EDGE)));
            out.pushTransform(Math.round(w - 8 - size.width()), y, 1);
            list.replay(out);
            out.popTransform();
            out.withEdge(null);
        }
    }

    // ---- title screen and settings ----------------------------------------------------------------

    private static final int TITLE_W = 480;
    private static final int TITLE_H = 270;
    private static final int ROWS_H = 86;

    private void screens() {
        float tall = Math.min(h - ROWS_H - 30, (w - 24) * TITLE_H / TITLE_W);
        float wide = tall * TITLE_W / TITLE_H;
        float x = Math.round((w - wide) / 2);
        float y = Math.round((h - ROWS_H - 12 - tall) / 2);
        out.strokeRect(x - 1, y - 1, wide + 2, tall + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        title(settings.get(Appearance.VANILLA_MENUS) ? settings.get(Appearance.TITLE_BUTTONS) : "", new Rect(x, y, wide, tall));
        float rows = Math.min(w - 24, 220);
        rows(settings.get(SettingsPage.ROWS), Math.round((w - rows) / 2), Math.round(y + tall + 12), rows);
    }

    /** The title screen in a design, or the game's own for an empty one. */
    private void title(String design, Rect r) {
        out.pushClip(r.x(), r.y(), r.width(), r.height());
        out.pushTransform(r.x(), r.y(), r.width() / TITLE_W);
        try {
            if (!design.isEmpty()) {
                VanillaMenus.titleSample(graphics, out, Themes.blocky(theme), design, TITLE_W, TITLE_H);
                return;
            }
            out.fillGradient(0, 0, TITLE_W, TITLE_H, 0, 0xFF6F9AD2, 0xFF8FA9B4, 0.6f, 0xFF486A38);
            Font font = Minecraft.getInstance().font;
            out.pushTransform(TITLE_W / 2f, 34, 4);
            graphics.centeredText(font, "MINECRAFT", 0, 0, 0xFFD8D8D8);
            out.popTransform();
            String[] rows = {"Singleplayer", "Multiplayer", "Minecraft Realms"};
            for (int i = 0; i < rows.length; i++) {
                gameButton(rows[i], TITLE_W / 2 - 100, 114 + i * 24, 200);
            }
            gameButton("Options...", TITLE_W / 2 - 100, 198, 98);
            gameButton("Quit Game", TITLE_W / 2 + 2, 198, 98);
        } finally {
            out.popTransform();
            out.popClip();
        }
    }

    private void gameButton(String label, int x, int y, int width) {
        blit("widget/button", x, y, width, 20);
        graphics.centeredText(Minecraft.getInstance().font, label, x + width / 2, y + 6, -1);
    }

    private void rows(String design, float x, float y, float width) {
        DrawList list = new DrawList();
        SettingsPage.rowsSample(list, new UiContext(MEASURE, Themes.blocky(theme), host.clock(), new Clipboard.Memory()),
                design.equals("block"), width);
        out.pushTransform(x, y, 1);
        list.replay(out);
        out.popTransform();
    }

    // ---- guide lines and the next step ------------------------------------------------------------

    private static List<Element> steps;

    private static Element step(String style) {
        if (steps == null) {
            steps = DungeonCopilot.samples();
        }
        return steps.get(Math.max(0, DungeonCopilot.STYLE.choices().indexOf(style)));
    }

    private void way() {
        guide(settings.get(Appearance.GUIDE_LINE), new Rect(0, h * 0.52f, w, h * 0.48f), Sizes.of(Sizes.GUIDE_LINE));
        String style = settings.get(DungeonCopilot.STYLE);
        DrawList list = new DrawList();
        Size size = record(step(style), list);
        out.pushTransform(Math.round((w - size.width()) / 2), 10, 1);
        list.replay(out);
        out.popTransform();
        blit("hud/crosshair", Math.round(w / 2) - 7, Math.round(h / 2) - 7, 15, 15);
        if (style.equals("waypoint")) {
            DrawList aim = new DrawList();
            Size wide = record(steps.getLast(), aim);
            out.pushTransform(Math.round((w - wide.width()) / 2), Math.round(h / 2) + 15, 1);
            aim.replay(out);
            out.popTransform();
        }
    }

    private Size record(Element element, DrawList list) {
        ElementLayout layout = new ElementLayout(MEASURE, Ui.DEFAULT_ROWS, false);
        LayoutNode node = layout.layout(element, Constraints.UNBOUNDED);
        layout.paint(node, 0, 0, theme, list);
        return new Size(node.width(), node.height());
    }

    /** A way over the ground, from the player's feet to the far end of {@code r}. */
    private void guide(String look, Rect r, float size) {
        boolean line = look.equals("line");
        int color = theme.color(ThemeTokens.ACCENT) | 0xFF000000;
        // Near the player a step covers more of the screen than far away.
        for (float depth = 0.97f; depth > 0.12f; depth -= line ? 0.6f / r.height() : Math.max(0.035f, depth * 0.13f) * Math.max(1, size)) {
            float y = r.y() + r.height() * depth;
            float x = r.centerX() + (float) Math.sin((1 - depth) * 4.2f) * r.width() * 0.13f;
            float wide = Math.max(1, (line ? 4 : 11) * depth * size);
            if (look.equals("pickup")) {
                pellet(x, y - 16 * depth * size, wide, color);
                continue;
            }
            float tall = line ? 1.5f : Math.max(1, wide * 0.45f);
            if (!line) {
                out.fillRect(x - wide / 2 - 1, y - tall / 2 - 1, wide + 2, tall + 2, 0, 0xB207061A);
            }
            out.fillRect(x - wide / 2, y - tall / 2, wide, tall, 0, color);
        }
    }

    /** A dot to pick up, as the world draws it: a circle of game pixels with a light corner. */
    private void pellet(float x, float y, float wide, int color) {
        float e = wide / 5;
        out.fillRect(x - 3 * e, y - e, 6 * e, 2 * e, 0, 0xB207061A);
        out.fillRect(x - e, y - 3 * e, 2 * e, 6 * e, 0, 0xB207061A);
        out.fillRect(x - 2 * e, y - 2 * e, 4 * e, 4 * e, 0, 0xB207061A);
        out.fillRect(x - 2 * e, y - e, 4 * e, 2 * e, 0, color);
        out.fillRect(x - e, y - 2 * e, 2 * e, 4 * e, 0, color);
        out.fillRect(x - e, y - e, e, e, 0, 0x8CFFFFFF);
    }

    // ---- color-blind colors -----------------------------------------------------------------------

    private static final String[] MARKS = {"Ready", "Soon", "Danger"};
    private static final int[] SLOT_MARKS = {0xFF55FF55, 0xFFFFAA00, 0xFFFF5555};
    private static final int[] WORLD_MARKS = {0xFF50FA7B, 0xFFFFB454, 0xFFFF5252};

    /** What says something by its color: values on cards, marks on slots and marks in the world. */
    private void safe() {
        boolean safe = settings.get(Appearance.SAFE_COLORS);
        Map<Id, Element> cards = new LinkedHashMap<>();
        cards.put(CARDS[0], Ui.card(Ui.row("Pest cooldown", "Ready", Tone.SUCCESS)));
        cards.put(Id.of("everyday.bits"), Ui.card(Ui.row("Cookie buff", "2h left", Tone.WARNING)));
        cards.put(CARDS[1], Ui.card(Ui.row("Farming tool", "Wrong one", Tone.DANGER)));
        float middle = Math.round(w / 2);
        float y = Math.max(10, Math.round(h / 2 - 100));
        CardLook look = CardLook.of(settings.get(Appearance.CARD_LOOK));
        out.withEdge(TextEdge.of(settings.get(Appearance.TEXT_EDGE)));
        for (Map.Entry<Id, Element> card : cards.entrySet()) {
            DrawList list = new DrawList();
            Size size = CardSample.record((Element.Box) card.getValue(), card.getKey(), look, shadow(), theme, MEASURE, list);
            out.pushTransform(Math.round(middle - size.width() / 2), Math.round(y), 1);
            list.replay(out);
            out.popTransform();
            y += size.height() + 5;
        }
        out.withEdge(null);
        y = Math.round(y + 8);
        Theme skin = menuTheme();
        panel(skin, middle - 45, y, 90, 30);
        for (int i = 0; i < 3; i++) {
            float x = middle - 39 + i * 30;
            slot(out, skin, x, y + 6, CHEST[i * 2], false);
            int color = safe ? SafeColors.mapSlot(SLOT_MARKS[i]) : SLOT_MARKS[i];
            out.fillRect(x + 1, y + 7, 16, 16, 0, Colors.withAlpha(color, 0x40));
            out.strokeRect(x + 1, y + 7, 16, 16, 1, 0, color);
        }
        y += 52;
        for (int i = 0; i < 3; i++) {
            float x = middle - 78 + i * 64;
            int color = safe ? SafeColors.map(WORLD_MARKS[i]) : WORLD_MARKS[i];
            out.fillRect(x, y, 28, 28, 0, Colors.withAlpha(color, 0x38));
            out.strokeRect(x, y, 28, 28, 2, 0, color);
            float wide = MEASURE.width(MARKS[i], TextStyle.MEDIUM);
            out.text(MARKS[i], Math.round(x + 14 - wide / 2), y - 13, TextStyle.MEDIUM, color, TextShadow.OUTLINE);
        }
    }

    // ---- tooltip --------------------------------------------------------------------------------

    private static List<FormattedCharSequence> sword;
    private static ItemStack swordStack;

    /** A line of the sample's lore, its enchantments marked as our own lore layout marks them. */
    private static FormattedCharSequence lore(String line) {
        if (!line.matches(".* [IVX]+(§9, .*)?") || line.startsWith("§7")) {
            return Component.literal(line).getVisualOrderText();
        }
        MutableComponent out = Component.empty();
        for (String one : line.split("§9, ")) {
            if (!out.getSiblings().isEmpty()) {
                out.append(Component.literal("§9, "));
            }
            LoreSpan.Role role = one.startsWith("§d") ? LoreSpan.Role.ENCHANT_ULTIMATE
                    : one.startsWith("§6") ? LoreSpan.Role.ENCHANT_MAX : LoreSpan.Role.ENCHANT;
            out.append(Component.literal(one).withStyle(style -> style.withInsertion(TextEffects.mark(role))));
        }
        return out.getVisualOrderText();
    }

    private void tooltip() {
        float size = settings.get(Sizes.TOOLTIPS).floatValue();
        out.pushTransform(Math.round(w / 2) * (1 - size), Math.round(h / 2) * (1 - size), size);
        tooltip(Math.round((h - 12) / Math.max(1, size)));
        out.popTransform();
    }

    private void tooltip(int most) {
        if (sword == null) {
            sword = SWORD.stream().map(TourStage::lore).toList();
            swordStack = new ItemStack(Items.IRON_SWORD);
        }
        int cx = Math.round(w / 2);
        int cy = Math.round(h / 2);
        if (settings.get(VanillaStyle.TOOLTIPS)
                && TooltipStyle.sample(graphics, swordStack, sword, PRICE, cx, cy, most) != null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int wide = sword.stream().mapToInt(font::width).max().orElse(0);
        int y = cy - sword.size() * 5;
        TooltipStyle.gameFrame(out, cx - wide / 2 - 4, y - 4, wide + 8, sword.size() * 10 + 8);
        for (int i = 0; i < sword.size(); i++) {
            graphics.text(font, sword.get(i), cx - wide / 2, y + i * 10, -1, true);
        }
    }

    // ---- menus ----------------------------------------------------------------------------------

    /** The theme chest menus are drawn in, or null for the game's own. */
    Theme menuTheme() {
        return settings.get(Appearance.MENU_LOOK) ? Appearance.skin(settings, Appearance.MENU_SKIN) : null;
    }

    private void menus() {
        boolean side = "side".equals(settings.get(Looks.CHEST_BUTTONS));
        float x = Math.round((w - 176 - (side ? 86 : 0)) / 2);
        float y = side ? 10 : 30;
        float wide = side ? 262 : 176;
        // No larger than the game makes a chest on this screen.
        Minecraft client = Minecraft.getInstance();
        float size = (float) MenuScaleMath.fit(settings.get(Sizes.MENUS), client.getWindow().getGuiScaledWidth(),
                client.getWindow().getGuiScaledHeight(), 176, 168, 4);
        float middle = x + wide / 2;
        float edge = side ? y : y - 20;
        out.pushTransform(middle * (1 - size), edge * (1 - size), size);
        chest(menuTheme(), x, y, side);
        float below = y + 78 + 8;
        if (edge + (below + 60 - edge) * size < h - 8 - DialogueView.FRAME * Sizes.of(Sizes.NPC_DIALOGUE) - 8) {
            Theme inventory = settings.get(Appearance.SURFACE_CONTAINERS) ? menuTheme() : null;
            panel(inventory, x, below, 176, 60);
            title(inventory, "Inventory", x + 8, below + 6);
            slots(inventory, x + 7, below + 17, 2, false);
        }
        out.popTransform();
        npc();
    }

    void chest(Theme skin, float x, float y, boolean side) {
        Theme buttons = skin == null ? Themes.blocky(theme) : skin;
        if (side) {
            ContainerLook.panel(out, buttons, x + 180, y, 82, 78, true);
        }
        for (int i = 0; i < TABS.length; i++) {
            boolean open = i == 1;
            float bx = side ? x + 184 : x + 22 + i * 22;
            float by = side ? y + 4 + i * 11.7f : y - 20;
            float bw = side ? 74 : 20;
            float bh = side ? 10.7f : 20;
            by = Math.round(by);
            bh = Math.round(bh);
            Surfaces.control(out, buttons, Surfaces.Kind.RAISED, bx, by, bw, bh, 1, 0, buttons.color(ThemeTokens.SURFACE_RAISED));
            if (open) {
                out.fillRect(bx, by, bw, bh - 1, 0, buttons.color(ThemeTokens.ACCENT_SOFT));
                out.strokeRect(bx, by, bw, bh, 1, 0, buttons.color(ThemeTokens.ACCENT));
            }
            float icon = side ? 9 : 16;
            out.item("minecraft:" + TABS[i][0], bx + 2, by + (side ? 1 : 2), icon);
            if (side) {
                out.text(TABS[i][1], bx + 15, by + 1, TextStyle.CAPTION,
                        buttons.color(open ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
            }
        }
        panel(skin, x, y, 176, 78);
        title(skin, "Auction House", x + 8, y + 6);
        slots(skin, x + 7, y + 17, 3, true);
    }

    private void title(Theme skin, String text, float x, float y) {
        if (skin == null) {
            graphics.text(Minecraft.getInstance().font, text, Math.round(x), Math.round(y), 0xFF404040, false);
        } else {
            out.text(text, x, y, TextStyle.MEDIUM, skin.color(ThemeTokens.TEXT), TextShadow.NONE);
        }
    }

    private void panel(Theme skin, float x, float y, float width, float height) {
        if (skin == null) {
            gamePanel(out, x, y, width, height);
        } else {
            ContainerLook.panel(out, skin, x, y, width, height, true);
        }
    }

    private void slots(Theme skin, float x, float y, int rows, boolean items) {
        for (int i = 0; i < rows * 9; i++) {
            String[] item = null;
            for (String[] entry : CHEST) {
                if (items && Integer.parseInt(entry[0]) == i) {
                    item = entry;
                }
            }
            slot(out, skin, x + i % 9 * 18, y + i / 9 * 18, item, items && i == 12);
        }
    }

    private static void slot(Painter out, Theme skin, float x, float y, String[] item, boolean hovered) {
        if (skin == null) {
            gameSlot(out, x, y);
        } else {
            ContainerLook.well(out, skin, item == null ? ContainerLook.Well.EMPTY : ContainerLook.Well.FILLED, x, y);
            if (hovered) {
                ContainerLook.hoverWell(out, skin, x, y);
            }
            Id rarity = item == null ? null : Id.of("rarity_" + item[2]);
            if (rarity != null && skin.defines(rarity)) {
                ContainerLook.rarityFloor(out, skin, x, y, skin.color(rarity) | 0xFF000000);
            }
        }
        if (item != null) {
            out.item("minecraft:" + item[1], x + 1, y + 1, 16);
        }
        if (hovered && skin == null) {
            out.fillRect(x + 1, y + 1, 16, 16, 0, 0x80FFFFFF);
        }
    }

    /** The game's container grey with its white and dark bevel and black outline, drawn. */
    public static void gamePanel(Painter out, float x, float y, float w, float h) {
        out.fillRect(x, y, w, h, 0, 0xFFC6C6C6);
        out.fillRect(x, y, w - 1, 1, 0, 0xFFFFFFFF);
        out.fillRect(x, y, 1, h - 1, 0, 0xFFFFFFFF);
        out.fillRect(x + 1, y + h - 1, w - 1, 1, 0, 0xFF555555);
        out.fillRect(x + w - 1, y + 1, 1, h - 1, 0, 0xFF555555);
        out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, 0, 0xFF000000);
    }

    /** The game's slot: mid grey, dark top and left, white bottom and right. */
    public static void gameSlot(Painter out, float x, float y) {
        out.fillRect(x, y, 18, 18, 0, 0xFF8B8B8B);
        out.fillRect(x, y, 17, 1, 0, 0xFF373737);
        out.fillRect(x, y, 1, 17, 0, 0xFF373737);
        out.fillRect(x + 1, y + 17, 17, 1, 0, 0xFFFFFFFF);
        out.fillRect(x + 17, y + 1, 1, 17, 0, 0xFFFFFFFF);
    }

    /** The samples have no hotbar, so the box stands lower than in the game. */
    private static final float NPC_DROP = DialogueView.BOTTOM - 8;

    /** An NPC talking: in our box, or as the line Hypixel puts in chat. */
    private void npc() {
        if (!settings.get(Appearance.SURFACE_NPC_DIALOGUE)) {
            Font font = Minecraft.getInstance().font;
            String line = "§e[NPC] Elder§f: Welcome back!";
            out.fillRect(2, h - 30, font.width(line) + 8, 11, 0, 0x80000000);
            graphics.text(font, line, 6, Math.round(h) - 28, -1, true);
            return;
        }
        var screen = DialogueView.Screen.overHotbar(w, h, Sizes.of(Sizes.NPC_DIALOGUE));
        out.pushTransform(0, screen.down() + NPC_DROP, screen.size());
        DialogueView.Layout layout = DialogueView.paint(out, theme, MEASURE, dialogue, page, screen.width(), screen.height(),
                screen.place(), "Enter", now(), !still());
        Rect face = layout.portrait();
        PlayerFaceExtractor.extractRenderState(graphics, DefaultPlayerSkin.getDefaultSkin(), Math.round(face.x()) + 5,
                Math.round(face.y()) + 8, Math.round(face.width()) - 10);
        DialogueView.paintPortraitOverlay(out, theme, layout);
        out.popTransform();
    }

    // ---- pause menu -----------------------------------------------------------------------------

    private void pause() {
        Minecraft client = Minecraft.getInstance();
        boolean ours = settings.get(Appearance.SURFACE_PAUSE);
        float wide = Math.min(w - 24, 204);
        float x = Math.round((w - wide) / 2);
        String[] rows = {"Back to game", "Advancements", "Statistics", "Options", "Disconnect"};
        if (!ours) {
            float y = Math.round(h / 2 - 70);
            graphics.centeredText(client.font, "Game Menu", Math.round(w / 2), Math.round(y), -1);
            for (int i = 0; i < 4; i++) {
                boolean half = i == 1;
                String[] labels = i == 0 ? new String[] {rows[0]} : half ? new String[] {rows[1], rows[2]}
                        : new String[] {rows[i + 1]};
                float bw = half ? (wide - 4) / 2 : wide;
                for (int k = 0; k < labels.length; k++) {
                    float bx = x + k * (bw + 4);
                    blit("widget/button", bx, y + 20 + i * 24, Math.round(bw), 20);
                    graphics.centeredText(client.font, labels[k], Math.round(bx + bw / 2), Math.round(y + 26 + i * 24), -1);
                }
            }
            return;
        }
        float scale = Math.min(1, (w - 16) / VanillaMenus.SAMPLE_WIDTH);
        LevelPlate.preview(new long[] {214, 62});
        out.pushTransform(Math.round((w - VanillaMenus.SAMPLE_WIDTH * scale) / 2),
                Math.round((h - VanillaMenus.SAMPLE_HEIGHT * scale) / 2), scale);
        try {
            VanillaMenus.sample(graphics, out, Themes.blocky(theme));
        } finally {
            out.popTransform();
            LevelPlate.preview(null);
        }
    }

    /** The name plate and the way to the next level, centred on {@code middle}. */
    private void level(String display, float x, float middle, float wide) {
        LevelPlate.preview(new long[] {214, 62});
        try {
            float tall = LevelPlate.height(display, true);
            LevelPlate.draw(out, theme, display, Minecraft.getInstance().getUser().getName(), true, x,
                    Math.round(middle - tall / 2), wide);
        } finally {
            LevelPlate.preview(null);
        }
    }

    // ---- motion ---------------------------------------------------------------------------------

    private MotionShow show;

    /** One kind of thing after the other, in the style of motion being tried. */
    private MotionShow show() {
        if (show == null) {
            show = new MotionShow(this, host);
        }
        return show;
    }

    /** What the motion part shows now, for the game test. */
    public String motionScene() {
        return show().scene().name();
    }

    // ---- pictures on the options ----------------------------------------------------------------

    /** The small picture on an option, drawn with that option's values whatever the player has now. */
    public void picture(GuiGraphicsExtractor target, MinecraftPainter painter, String kind,
            Map<String, JsonElement> values, Rect r) {
        graphics = target;
        out = painter;
        theme = VanillaStyle.theme();
        out.pushClip(r.x(), r.y(), r.width(), r.height());
        try {
            switch (kind) {
                case "font" -> font("game".equals(value(values, "appearance.style.font")), r);
                case "edge" -> edge(TextEdge.of(value(values, "appearance.style.text_edge")), r);
                case "accent" -> accent(value(values, "appearance.style.accent"), r);
                case "board" -> boardPicture(BoardLook.of(value(values, "appearance.game_ui.scoreboard_style")), r);
                case "card" -> cardPicture(CardLook.of(value(values, "appearance.style.card_look")), r);
                case "bars" -> barsPicture("true".equals(value(values, "appearance.chat.stat_bars")), r);
                case "effect" -> effect(CardEffect.of(value(values, "appearance.tooltip.effect")), r);
                case "menu" -> menuPicture("false".equals(value(values, "appearance.style.menu_look")) ? null
                        : Themes.blocky(plain(value(values, "appearance.style.menu_skin"),
                                settings.get(Appearance.ACCENT))), r);
                case "xp" -> middle(r, 91, 28, () -> xp("matching".equals(value(values, "appearance.game_ui.xp_bar")), false));
                case "hotbar" -> middle(r, 31, 49, () -> hotbarPicture("slab".equals(value(values, "appearance.game_ui.hotbar"))));
                case "tab" -> tabPicture("false".equals(value(values, "appearance.game_ui.tab_list")) ? ""
                        : value(values, "appearance.game_ui.tab_design"), r);
                case "boss" -> bossPicture("false".equals(value(values, "appearance.game_ui.boss_bar")) ? ""
                        : value(values, "appearance.game_ui.boss_bar_design"), r);
                case "notice" -> noticePicture("false".equals(value(values, "appearance.notices.show")) ? ""
                        : value(values, "appearance.notices.design"), r);
                case "title" -> title("false".equals(value(values, "appearance.style.vanilla_menus")) ? ""
                        : value(values, "appearance.style.title_buttons"), whole(r));
                case "rows" -> fitted(r, 190, ROWS_H, () -> rows(value(values, "appearance.style.setting_rows"), 0, 0, 190));
                case "guide" -> guide(String.valueOf(value(values, "appearance.style.guide_line")), r, 0.7f);
                case "next" -> {
                    DrawList list = new DrawList();
                    Size size = record(step(value(values, "dungeons.copilot.style")), list);
                    fitted(r, size.width(), size.height(), () -> list.replay(out));
                }
                case "safe" -> safePicture("true".equals(value(values, "appearance.style.safe_colors")), r);
                case "level" -> fitted(r, 130, 36,
                        () -> level(value(values, "appearance.style.level_display"), 0, 18, 130));
                case "motion" -> show().picture(out, theme, "true".equals(value(values, "appearance.style.reduce_motion")) ? null
                        : MotionStyle.of(value(values, "appearance.style.motion")), r);
                default -> { }
            }
        } finally {
            out.withEdge(null);
            out.popClip();
        }
    }

    /** A whole style in small: its HUD card beside its scoreboard, in its font, accent and opacity. */
    public void style(GuiGraphicsExtractor target, MinecraftPainter painter, Map<String, JsonElement> values, Rect r) {
        graphics = target;
        out = painter;
        theme = Appearance.theme(value(values, "appearance.style.theme"), value(values, "appearance.style.accent"),
                Long.parseLong(value(values, "appearance.style.card_opacity")),
                "true".equals(value(values, "appearance.style.text_only")));
        boolean font = !UiFonts.smooth();
        boolean pixel = UiFonts.pixelShadow();
        UiFonts.setGameFont("game".equals(value(values, "appearance.style.font")));
        UiFonts.setPixelShadow(Surfaces.pixel(theme));
        out.pushClip(r.x(), r.y(), r.width(), r.height());
        try {
            // Half sky, half grass, so an opacity and an edge show for what they are.
            out.fillGradient(r.x(), r.y(), r.width(), r.height(), 0, 0xFF7FA3D6, 0xFF93A9B8, 0.62f, 0xFF4E6B3C);
            TextEdge edge = TextEdge.of(value(values, "appearance.style.text_edge"));
            CardLook look = CardLook.of(value(values, "appearance.style.card_look"));
            DrawList list = new DrawList();
            Size size = CardSample.record(card(1), CARDS[1], look, shadow(), theme, MEASURE, list);
            float half = Math.round(r.width() * 0.56f);
            out.withEdge(edge);
            fitted(new Rect(r.x(), r.y(), half, r.height()), size.width(), size.height(), () -> list.replay(out));
            boolean ours = "true".equals(value(values, "appearance.game_ui.scoreboard"));
            out.withEdge(ours ? edge : null);
            boardPicture(ours ? BoardLook.of(value(values, "appearance.game_ui.scoreboard_style")) : BoardLook.HYPIXEL,
                    new Rect(r.x() + half, r.y(), r.width() - half, r.height()));
        } finally {
            out.withEdge(null);
            out.popClip();
            UiFonts.setGameFont(font);
            UiFonts.setPixelShadow(pixel);
        }
    }

    private final Map<String, Theme> plain = new HashMap<>();

    /** A look's theme in an accent, for one picture. */
    private Theme plain(String look, String accent) {
        return plain.computeIfAbsent(look + " " + accent, key -> Appearance.theme(look, accent, 90, false));
    }

    private static String value(Map<String, JsonElement> values, String id) {
        JsonElement value = values.get(id);
        return value == null ? "" : value.getAsString();
    }

    /** Runs a drawing of this size scaled down to fit {@code r}, centred. */
    private void fitted(Rect r, float width, float height, Runnable drawing) {
        float scale = Math.min(1, Math.min((r.width() - 6) / width, (r.height() - 4) / height));
        out.pushTransform(r.x() + (r.width() - width * scale) / 2, r.y() + (r.height() - height * scale) / 2, scale);
        try {
            drawing.run();
        } finally {
            out.popTransform();
        }
    }

    private void font(boolean game, Rect r) {
        int size = Math.round(Math.min(14, r.height() - 6));
        boolean before = !UiFonts.smooth();
        UiFonts.setGameFont(game);
        try {
            TextStyle style = new TextStyle(TextStyle.Weight.MEDIUM, size);
            float wide = MEASURE.width("Aa 12", style);
            out.text("Aa 12", Math.round(r.centerX() - wide / 2), Math.round(r.y() + (r.height() - size) / 2), style,
                    0xFFF1F0FF, TextShadow.NONE);
        } finally {
            UiFonts.setGameFont(before);
        }
    }

    /** Text half on bright grass and half on dark stone: where an edge shows its worth. */
    private void edge(TextEdge value, Rect r) {
        out.fillHorizontalGradient(r.x(), r.y(), r.width(), r.height(), 0, 0xFFE9F0F6, 0xFF8FB46A, 0.5f, 0xFF2B2F3D);
        out.withEdge(value);
        TextStyle style = new TextStyle(TextStyle.Weight.MEDIUM, 12);
        out.text("Text", Math.round(r.centerX() - MEASURE.width("Text", style) / 2),
                // Its letters, not its line box, stand in the middle.
                Math.round(r.y() + r.height() / 2 + 4.4f - MEASURE.baseline(style)), style, 0xFFFFFFFF, TextShadow.NONE);
    }

    private void accent(String name, Rect r) {
        Theme one = plain("modern", name);
        // Some turn the panels as well, so each stands on its own.
        out.fillRect(r.x(), r.y(), r.width(), r.height(), 0, one.color(ThemeTokens.SURFACE) | 0xFF000000);
        float side = Math.round(Math.min(r.height() - 10, r.width() - 12));
        Surfaces.control(out, one, Surfaces.Kind.ACCENT, Math.round(r.centerX() - side / 2),
                Math.round(r.y() + (r.height() - side) / 2), side, side, 2, 0, one.color(ThemeTokens.ACCENT));
    }

    /** Shows the part of a drawing around {@code (x, y)} at its own size. */
    private void middle(Rect r, float x, float y, Runnable drawing) {
        out.pushTransform(Math.round(r.centerX() - x), Math.round(r.y() + r.height() / 2 - y), 1);
        try {
            drawing.run();
        } finally {
            out.popTransform();
        }
    }

    /** The place of a whole title screen in {@code r}: every design is told apart by where its buttons stand. */
    private static Rect whole(Rect r) {
        float scale = Math.min(r.width() / TITLE_W, r.height() / TITLE_H);
        return new Rect(r.x() + (r.width() - TITLE_W * scale) / 2, r.y() + (r.height() - TITLE_H * scale) / 2,
                TITLE_W * scale, TITLE_H * scale);
    }

    private void hotbarPicture(boolean slab) {
        if (slab) {
            HotbarSlab.slab(out, theme, 0, 38, 9);
            HotbarSlab.selected(out, theme, 22, 40);
        } else {
            blit("hud/hotbar", 0, 38, 182, 22);
            blit("hud/hotbar_selection", 19, 37, 24, 23);
        }
        for (int i = 0; i < 4; i++) {
            out.item("minecraft:" + HOTBAR[i], 3 + i * 20, 41, 16);
        }
    }

    /** Where a list stands and what is large on it; its rows would be too small to read here. */
    private void tabPicture(String design, Rect r) {
        int back = design.isEmpty() ? 0xA0000000 : theme.color(ThemeTokens.SURFACE_RAISED) | 0xFF000000;
        int text = Colors.withAlpha(theme.color(ThemeTokens.TEXT_SECONDARY), 0xB0);
        int accent = theme.color(ThemeTokens.ACCENT) | 0xFF000000;
        float x = r.x() + 5;
        float y = r.y() + 4;
        float wide = r.width() - 10;
        float tall = r.height() - 8;
        switch (design) {
            case "strip" -> {
                float strip = Math.round(wide * 0.36f);
                out.fillRect(r.x(), r.y(), strip + 4, r.height(), 0, back);
                lines(r.x() + 3, y, strip - 3, tall, text, accent);
            }
            case "numbers" -> {
                out.fillRect(x, y, wide, tall, 0, back);
                float each = (wide - 4) / 3;
                float high = Math.round(tall * 0.3f);
                for (int i = 0; i < 3; i++) {
                    out.fillRect(Math.round(x + 3 + i * each), y + 3, Math.round(each - 3), high, 0, accent);
                }
                float from = y + high + 6;
                lines(x + 3, from, wide / 2 - 5, y + tall - from - 1, text, text);
                lines(x + wide / 2 + 1, from, wide / 2 - 4, y + tall - from - 1, text, text);
            }
            case "" -> {
                for (int i = 0; i < 4; i++) {
                    float left = Math.round(x + i * (wide + 1) / 4);
                    out.fillRect(left, y, Math.round(wide / 4) - 1, tall, 0, back);
                    lines(left + 1, y + 1, wide / 4 - 3, tall - 1, 0x90FFFFFF, 0x90FFFFFF);
                }
            }
            default -> {
                float half = Math.round(wide / 2);
                out.fillRect(x, y, wide, tall, 0, back);
                lines(x + 3, y + 3, half - 5, tall - 4, text, accent);
                lines(x + half + 2, y + 3, wide - half - 5, tall - 4, text, accent);
            }
        }
    }

    private void lines(float x, float y, float wide, float tall, int color, int first) {
        float[] share = {0.6f, 1, 0.8f, 0.9f, 0.55f, 0.95f, 0.7f};
        for (int i = 0; i * 3 + 1 <= tall; i++) {
            out.fillRect(x, y + i * 3, Math.max(1, Math.round(wide * share[i % share.length])), 1, 0, i == 0 ? first : color);
        }
    }

    private void bossPicture(String design, Rect r) {
        float x = r.x() + 5;
        int wide = Math.round(r.width() - 10);
        float middle = Math.round(r.y() + r.height() / 2);
        float full = Math.round(wide * 0.62f);
        if (design.isEmpty()) {
            blit("boss_bar/purple_background", x, middle + 1, wide, 5);
            out.pushClip(x, middle + 1, full, 5);
            blit("boss_bar/purple_progress", x, middle + 1, wide, 5);
            out.popClip();
            graphics.centeredText(Minecraft.getInstance().font, "Boss", Math.round(r.centerX()), Math.round(middle) - 8, -1);
            return;
        }
        boolean inside = design.equals("inside");
        float top = inside ? middle - 6 : middle + 2;
        float tall = inside ? 12 : 5;
        out.strokeRect(x - 1, top - 1, wide + 2, tall + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(x, top, wide, tall, 0, theme.color(ThemeTokens.BAR_TRACK) | 0xFF000000);
        int accent = theme.color(ThemeTokens.ACCENT) | 0xFF000000;
        out.fillRect(x, top, full, tall, 0, inside ? Colors.mix(accent, 0xFF10122A, 0.4f) : accent);
        float text = inside ? middle - 4 : middle - 8;
        float inset = inside ? 3 : 0;
        if (wide > 46) {
            out.text("Boss", x + inset, text, TextStyle.CAPTION, 0xFFFFFFFF, TextShadow.NONE);
        }
        out.text("62%", x + wide - inset - MEASURE.width("62%", TextStyle.CAPTION), text, TextStyle.CAPTION, 0xFFFFFFFF,
                TextShadow.NONE);
    }

    private void noticePicture(String design, Rect r) {
        float middle = Math.round(r.y() + r.height() / 2);
        int text = theme.color(ThemeTokens.TEXT) | 0xFF000000;
        if (design.isEmpty()) {
            float y = r.bottom() - 9;
            float wide = Math.round(r.width() * 0.8f);
            out.fillRect(r.x(), y - 4, wide, 10, 0, 0x80000000);
            out.fillRect(r.x() + 3, y, 7, 2, 0, 0xFF5B6BFF);
            out.fillRect(r.x() + 12, y, wide - 16, 2, 0, text);
            return;
        }
        boolean unroll = design.equals("unroll");
        float wide = r.width() - (unroll ? 6 : 10);
        float x = unroll ? r.right() - wide : r.x() + 5;
        float tile = unroll ? r.right() - 16 : x;
        out.strokeRect(x - 1, middle - 8, wide + 2, 17, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        out.fillRect(x, middle - 7, wide, 15, 0, theme.color(ThemeTokens.SURFACE_RAISED) | 0xFF000000);
        out.fillRect(tile, middle - 7, 16, 15, 0, 0x20FFFFFF);
        out.item("minecraft:chest", tile + 2, middle - 6, 12);
        float words = unroll ? x + 4 : x + 19;
        out.fillRect(words, middle - 3, wide - 24, 2, 0, text);
        out.fillRect(words, middle + 1, (wide - 24) * 0.7f, 2, 0, theme.color(ThemeTokens.TEXT_MUTED) | 0xFF000000);
        out.fillRect(x, middle + 7, wide * 0.6f, 1, 0, theme.color(ThemeTokens.ACCENT) | 0xFF000000);
    }

    /** The same three meanings in both sets of colors, so they can be compared at a glance. */
    private void safePicture(boolean safe, Rect r) {
        float each = (r.width() - 10) / 3;
        for (int i = 0; i < 3; i++) {
            out.fillRect(Math.round(r.x() + 5 + i * each), r.y() + 4, Math.round(each) - 2, Math.round(r.height() - 8), 0,
                    safe ? SafeColors.map(WORLD_MARKS[i]) : WORLD_MARKS[i]);
        }
    }

    private void boardPicture(BoardLook look, Rect r) {
        boolean before = !UiFonts.smooth();
        if (look == BoardLook.HYPIXEL) {
            UiFonts.setGameFont(true);
        }
        try {
            BoardLook.Pen pen = new BoardLook.Pen(MEASURE, theme, !UiFonts.smooth(), TextShadow.NONE, 0.7f, BoardLook.Rise.STILL);
            Board board = sampleBoard(look);
            BoardLook.Drawn drawn = look.draw(board, pen, look.width(board, pen));
            // From its top at the full width: the head is what tells the styles apart.
            float scale = Math.min(1, (r.width() - 6) / drawn.width());
            float tall = drawn.height() * scale;
            out.pushTransform(r.x() + (r.width() - drawn.width() * scale) / 2,
                    r.y() + Math.max(3, (r.height() - tall) / 2), scale);
            drawn.list().replay(out);
            out.popTransform();
            if (tall > r.height() - 3) {
                // The rest fades out instead of ending in the middle of a line.
                int well = theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000;
                float fade = Math.min(16, r.height() / 3);
                out.fillGradient(r.x(), r.bottom() - fade, r.width(), fade, 0, well & 0x00FFFFFF, well & 0x00FFFFFF | 0xB0000000,
                        0.5f, well);
            }
        } finally {
            UiFonts.setGameFont(before);
        }
    }

    private void cardPicture(CardLook look, Rect r) {
        DrawList list = new DrawList();
        Size size = CardSample.record(card(1), CARDS[1], look, shadow(), theme, MEASURE, list);
        out.withEdge(TextEdge.of(settings.get(Appearance.TEXT_EDGE)));
        fitted(r, size.width(), size.height(), () -> list.replay(out));
    }

    private void barsPicture(boolean bars, Rect r) {
        fitted(r, 81, 18, () -> {
            if (bars) {
                StatBars.draw(out, tileHealth, 1980, 2600, 0, 0, 15, false);
            } else {
                hearts(0, 5, 10);
            }
        });
    }

    private void effect(CardEffect effect, Rect r) {
        float inset = Math.min(8, Math.round(r.height() / 5));
        float x = r.x() + 9;
        float wide = r.width() - 18;
        float tall = Math.round(Math.min(r.height() - 2 * inset, wide * 0.8f));
        float y = Math.round(r.y() + (r.height() - tall) / 2);
        int rgb = theme.color(ThemeTokens.RARITY_LEGENDARY) & 0xFFFFFF;
        float time = still() ? 700 : (float) now();
        effect.around(out, x, y, wide, tall, rgb, 4, time);
        out.fillRect(x, y, wide, tall, 0, 0xFF0F1024);
        float share = settings.get(VanillaStyle.TOOLTIP_HEADER) / 100f;
        out.fillHorizontalGradient(x, y, wide, tall, 0, Colors.mix(0xFF0F1024, 0xFF000000 | rgb, share), 0xFF17182F, 0.6f,
                0xFF0F1024);
        effect.header(out, x, y, wide, tall, tall, rgb, 4, time);
        out.strokeRect(x, y, wide, tall, 1, 0, Colors.mix(0xFF0C0D20, 0xFF000000 | rgb, 0.7f));
    }

    private void menuPicture(Theme skin, Rect r) {
        fitted(r, 66, 30, () -> {
            panel(skin, 1, 1, 64, 28);
            for (int i = 0; i < 3; i++) {
                slot(out, skin, 6 + i * 18, 6, CHEST[i * 2], false);
            }
        });
    }
}
