package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import com.google.gson.JsonElement;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.CardSample;
import io.github.maltenn.skyblockultimate.core.dialogue.DialogueView;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcDialogue;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.CardEffect;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextEdge;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.board.Board;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.core.ui.board.IslandLook;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.LevelPlate;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMenus;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The setup tour's sample screen (docs/style-builder.md): a SkyBlock moment with made-up numbers,
 * drawn by the same painters as the real thing and read from the same settings, so a changed option
 * shows here exactly as it will in play. Each part of the tour lights its own samples and dims the
 * rest. Client thread only.
 */
public final class TourStage {
    /** The narrowest screen the samples are laid out for; a smaller stage is scaled down from it. */
    private static final float LEAST_WIDTH = 312;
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
    private final NpcDialogue dialogue = new NpcDialogue();
    private GuiGraphicsExtractor graphics;
    private MinecraftPainter out;
    private Theme theme;
    private float w;
    private float h;
    private float all;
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
                    cards(w > 420 && h > 300 ? 1.5f : 1);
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
                    hotbar(Math.min(2.5f, (w - 16) / 190), true);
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
                    motion();
                }
                default -> {
                    hotbar(1, true);
                    chat(false, false);
                    boardAboveChat();
                    // On a narrow stage the third card would run into the scoreboard.
                    cards(1, w < 330 ? 2 : 3);
                }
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

    private static Element.Box card(int which) {
        return (Element.Box) switch (which) {
            case 0 -> Ui.card(Ui.row("Dark Auction", "12m", Tone.WARNING));
            case 1 -> Ui.card(Ui.itemRow("minecraft:golden_hoe", "Farming", "184k XP/h"), List.of(
                    Ui.meter(0.62f, Tone.ACCENT), Ui.row("Level 39", "3h 10m")));
            default -> Ui.card(Ui.row("Coins per hour", "2.4M", Tone.SUCCESS));
        };
    }

    private static final Id[] CARDS = {Id.of("everyday.event_timers"), Id.of("everyday.skill_tracker"),
        Id.of("everyday.coin_tracker")};

    /** The three cards down the left side; returns where they end. */
    private void cards(float scale) {
        cards(scale, CARDS.length);
    }

    private void cards(float scale, int count) {
        CardLook look = CardLook.of(settings.get(Appearance.CARD_LOOK));
        float y = 8;
        out.withEdge(TextEdge.of(settings.get(Appearance.TEXT_EDGE)));
        for (int i = 0; i < count; i++) {
            DrawList list = new DrawList();
            Size size = CardSample.record(card(i), CARDS[i], look, theme, MEASURE, list);
            out.pushTransform(8, Math.round(y), scale);
            list.replay(out);
            out.popTransform();
            y += (size.height() + 5) * scale;
        }
        out.withEdge(null);
    }

    // ---- scoreboard -----------------------------------------------------------------------------

    private Board sampleBoard(BoardLook look) {
        boolean icons = look != BoardLook.HYPIXEL && settings.get(VanillaStyle.SCOREBOARD_ICONS);
        IslandLook hub = IslandLook.of("hub");
        return new Board(null, "Village", icons ? hub.item() : null, "10:40pm ☀  Late Winter 14th", hub.argb(), List.of(
                new Board.Value("Purse", "8,412,906", GOLD, icons ? Board.COIN : null, false),
                new Board.Value("Bits", "14,250", 0xFF55FFFF, icons ? "minecraft:diamond" : null, false),
                new Board.Heading("Objective", null, true),
                new Board.Line(List.of(new Board.Run("Talk to the Elder", 0xFFFFFF55)), null, false)));
    }

    private void boardAboveChat() {
        // Beside a chat this wide the board stands higher, so both can be read.
        boolean tight = chatWidth() + 140 > w;
        board(tight ? h * 0.55f : h);
    }

    private void board(float height) {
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
        return ChatStyle.on() ? settings.get(ChatStyle.WIDTH) : 320;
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
        int bottom = (int) Math.floor((h - 40) / scale);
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
        out.pushTransform(Math.round(w / 2 - 91 * scale), Math.round(h - 60 * scale), scale);
        // From here the hotbar's own corner is at 0, 38 of a 182 by 60 box.
        blit("hud/hotbar", 0, 38, 182, 22);
        blit("hud/hotbar_selection", -1, 37, 24, 23);
        for (int i = 0; i < HOTBAR.length; i++) {
            if (HOTBAR[i] != null) {
                out.item("minecraft:" + HOTBAR[i], 3 + i * 20, 41, 16);
            }
        }
        blit("hud/experience_bar_background", 0, 31, 182, 5);
        if (!chatOver) {
            stats(0, 30, moving);
        }
        out.popTransform();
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
                CardLook.of(settings.get(Appearance.CARD_LOOK)), theme, MEASURE, list);
        boolean beside = w / 2 + 91 + size.width() + 8 <= w;
        out.pushTransform(Math.round(w - 8 - size.width()), Math.round(h - (beside ? 8 : 64) - size.height()), 1);
        list.replay(out);
        out.popTransform();
        out.withEdge(null);
    }

    private void stats(float x, float bottom, boolean moving) {
        if (ChatStyle.actionBarOn() && settings.get(ChatStyle.STAT_BARS)) {
            // A hit, then healing: how the bars move is part of choosing them.
            int beat = moving && !still() ? (int) (now() / 1600) % 3 : 0;
            long hp = beat == 1 ? 1310 : beat == 2 ? 1980 : 2450;
            StatBars.draw(out, health, hp, 2600, 0, x, bottom, !still());
            StatBars.draw(out, mana, beat == 1 ? 640 : 1120, 1240, 0, x + 101, bottom, !still());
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
        if (sword == null) {
            sword = SWORD.stream().map(TourStage::lore).toList();
            swordStack = new ItemStack(Items.IRON_SWORD);
        }
        int cx = Math.round(w / 2);
        int cy = Math.round(h / 2);
        if (settings.get(VanillaStyle.TOOLTIPS)
                && TooltipStyle.sample(graphics, swordStack, sword, PRICE, cx, cy, Math.round(h - 12)) != null) {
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
    private Theme menuTheme() {
        return settings.get(Appearance.MENU_LOOK) ? Appearance.skin(settings, Appearance.MENU_SKIN) : null;
    }

    private void menus() {
        boolean side = "side".equals(settings.get(Looks.CHEST_BUTTONS));
        float x = Math.round((w - 176 - (side ? 86 : 0)) / 2);
        float y = side ? 10 : 30;
        chest(menuTheme(), x, y, side);
        float below = y + 78 + 8;
        if (below + 60 < h - DialogueView.TOP - 4) {
            Theme inventory = settings.get(Appearance.SURFACE_CONTAINERS) ? menuTheme() : null;
            panel(inventory, x, below, 176, 60);
            title(inventory, "Inventory", x + 8, below + 6);
            slots(inventory, x + 7, below + 17, 2, false);
        }
        npc();
    }

    private void chest(Theme skin, float x, float y, boolean side) {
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

    /** An NPC talking: in our box, or as the line Hypixel puts in chat. */
    private void npc() {
        if (!settings.get(Appearance.SURFACE_NPC_DIALOGUE)) {
            Font font = Minecraft.getInstance().font;
            String line = "§e[NPC] Elder§f: Welcome back!";
            out.fillRect(2, h - 30, font.width(line) + 8, 11, 0, 0x80000000);
            graphics.text(font, line, 6, Math.round(h) - 28, -1, true);
            return;
        }
        DialogueView.Layout layout = DialogueView.paint(out, theme, MEASURE, dialogue, w, h, "Enter", now(), !still());
        Rect face = layout.portrait();
        PlayerFaceExtractor.extractRenderState(graphics, DefaultPlayerSkin.getDefaultSkin(), Math.round(face.x()) + 6,
                Math.round(face.y()) + 12, Math.round(face.width()) - 12);
        DialogueView.paintPortraitOverlay(out, theme, layout);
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

    /** A menu opening, waiting and closing over and over, as far as the player lets it move. */
    private void motion() {
        double at = now() % 2600;
        float there = still() ? 1 : at < Motion.OPEN_MS ? ease((float) (at / Motion.OPEN_MS))
                : at > 2350 ? 1 - ease((float) ((at - 2350) / Motion.PAGE_MS)) : 1;
        there = Math.clamp(there, 0f, 1f);
        if (there <= 0.02f) {
            return;
        }
        float x = Math.round((w - 176) / 2);
        out.pushTransform(Motion.slide(there, Motion.SLIDE_MENU, Surfaces.pixel(theme)), 0, 1);
        chest(menuTheme(), x, Math.round(h / 2 - 34), false);
        out.popTransform();
    }

    private static float ease(float t) {
        float u = 1 - Math.clamp(t, 0f, 1f);
        return 1 - u * u * u;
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
                case "level" -> fitted(r, 130, 36,
                        () -> level(value(values, "appearance.style.level_display"), 0, 18, 130));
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
            Size size = CardSample.record(card(1), CARDS[1], look, theme, MEASURE, list);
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
        float side = Math.round(Math.min(r.height() - 10, r.width() - 12));
        Surfaces.control(out, one, Surfaces.Kind.ACCENT, Math.round(r.centerX() - side / 2),
                Math.round(r.y() + (r.height() - side) / 2), side, side, 2, 0, one.color(ThemeTokens.ACCENT));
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
        Size size = CardSample.record(card(1), CARDS[1], look, theme, MEASURE, list);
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
