package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Glint;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Look;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.ColorCodes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * {@code /sbu look} without words: the same edits by mouse. The top row picks the item, the second what to change.
 * Every press runs the command the player could have typed, so both follow the same rules.
 */
final class LookEditor implements ClientMenus.Model {
    /** Held first, then armor as worn. */
    static final List<String> SLOTS = List.of("", "helmet", "chestplate", "leggings", "boots");
    static final int PREVIEW = 6, UNDO = 7, RESET = 8, TABS = 9, CLEAR = 17, CELLS = 18, END = 54;

    enum Tab {
        NAME("Name", "minecraft:name_tag", "name off"), MODEL("Model", "minecraft:painting", "model off"),
        GLINT("Glint", "minecraft:glowstone_dust", "glint normal"), DYE("Dye", "minecraft:cyan_dye", "dye off"),
        TRIM("Trim", "minecraft:smithing_table", "trim off"), HEAD("Head", "minecraft:player_head", "head off");

        final String label, icon, clear;

        Tab(String label, String icon, String clear) {
            this.label = label;
            this.icon = icon;
            this.clear = clear;
        }

        boolean armor() { return this == DYE || this == TRIM || this == HEAD; }
        boolean typed() { return this == NAME || this == MODEL || this == HEAD || this == DYE; }
    }

    /** Vanilla's dye colours, in the order of its colour table. */
    private static final Map<String, Integer> DYES = new java.util.LinkedHashMap<>();

    static {
        String[] names = {"white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow", "lime", "green",
                "cyan", "light_blue", "blue", "purple", "magenta", "pink"};
        int[] colors = {0xF9FFFE, 0x9D9D97, 0x474F52, 0x1D1D21, 0x835432, 0xB02E26, 0xF9801D, 0xFED83D, 0x80C71F, 0x5E7C16,
                0x169C9C, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xC74EBD, 0xF38BAA};
        for (int i = 0; i < names.length; i++) DYES.put(names[i], colors[i]);
    }

    /** Chat colour codes and a dye of about that colour. */
    private static final String[] CODES = {"black", "blue", "green", "cyan", "red", "purple", "orange", "light_gray",
            "gray", "light_blue", "lime", "light_blue", "pink", "magenta", "yellow", "white"};
    private static final String[] CODE_NAMES = {"Black", "Dark blue", "Dark green", "Dark aqua", "Dark red", "Purple", "Gold",
            "Gray", "Dark gray", "Blue", "Green", "Aqua", "Red", "Pink", "Yellow", "White"};
    private static final int[] DYE_TIMES = {500, 1000, 2000, 3000, 5000, 10000, 20000};

    private final ItemLooks looks;
    private final Function<String, Optional<SkyblockItem>> item;
    private final UnaryOperator<String> run;
    private final Runnable closed;
    private final Map<Integer, String> commands = new HashMap<>();
    private final Map<Integer, Runnable> local = new HashMap<>();
    private final Map<Integer, String> right = new HashMap<>();
    private List<MenuItem> items = List.of();
    private String slot;
    private Tab tab = Tab.NAME;
    private String typed = "";
    private String material = "";
    private String answer = "";
    private long version;

    /** @param run what {@code /sbu look} does with these words, and its answer */
    LookEditor(ItemLooks looks, Function<String, Optional<SkyblockItem>> item, UnaryOperator<String> run, Runnable closed) {
        this.looks = looks;
        this.item = item;
        this.run = run;
        this.closed = closed;
        slot = SLOTS.stream().filter(this::usable).findFirst().orElse("");
        render();
    }

    private boolean usable(String slot) { return item.apply(slot).flatMap(SkyblockItem::uuid).isPresent(); }
    private String uuid() { return item.apply(slot).flatMap(SkyblockItem::uuid).orElse(""); }
    private Look look() { return looks.saved().getOrDefault(uuid(), Look.ORIGINAL); }

    private boolean allowed(Tab tab) {
        return !tab.armor() || looks.armor() != null && looks.armor().supports(uuid(), slot, tab.name().toLowerCase(Locale.ROOT));
    }

    @Override public String title() { return tab == Tab.NAME ? "Item look: type a name" : "Item look: " + tab.label; }
    @Override public int rows() { return 6; }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return items; }
    @Override public Optional<String> searchText() { return tab.typed() ? Optional.of(typed) : Optional.empty(); }
    @Override public void closed() { closed.run(); }

    @Override
    public void search(String text) {
        typed = text;
        render();
    }

    @Override
    public void click(int slot, int button) {
        String command = button == 1 && right.containsKey(slot) ? right.get(slot) : commands.get(slot);
        if (command != null) {
            try {
                answer = run.apply((this.slot + " " + command).strip());
            } catch (IllegalArgumentException wrong) {
                answer = wrong.getMessage();
            }
        } else if (local.containsKey(slot)) {
            local.get(slot).run();
            answer = "";
        } else return;
        render();
    }

    private void pick(Tab next) {
        tab = next;
        typed = "";
    }

    private void render() {
        version++;
        commands.clear();
        right.clear();
        local.clear();
        var cells = new ArrayList<MenuItem>();
        for (int i = 0; i < SLOTS.size(); i++) {
            String name = SLOTS.get(i);
            String label = name.isEmpty() ? "Held item" : Character.toUpperCase(name.charAt(0)) + name.substring(1);
            var worn = item.apply(name);
            if (usable(name)) {
                local.put(i, () -> {
                    slot = name;
                    if (!allowed(tab)) pick(Tab.NAME);
                    typed = "";
                });
                cells.add(sky(i, worn.orElseThrow().id(), "§f" + label, List.of("§7" + worn.get().name()), name.equals(slot)));
            } else {
                cells.add(pane(i, label, name.isEmpty() ? "Hold an item with its own UUID" : "None with its own UUID worn"));
            }
        }
        if (!usable(slot)) {
            items = List.copyOf(cells);
            return;
        }
        Look look = look();
        preview(cells, look);
        commands.put(UNDO, "undo");
        cells.add(icon(UNDO, "minecraft:arrow", "§fUndo", List.of()));
        commands.put(RESET, "reset");
        cells.add(icon(RESET, "minecraft:barrier", "§cOriginal look", List.of("§7Takes every change off")));
        for (Tab each : Tab.values()) {
            int at = TABS + each.ordinal();
            if (allowed(each)) {
                local.put(at, () -> pick(each));
                cells.add(new MenuItem(at, each.icon, Optional.empty(), 1, (each == tab ? "§b" : "§f") + each.label,
                        List.of(), each == tab));
            } else cells.add(pane(at, each.label, "Not for this item"));
        }
        commands.put(CLEAR, tab.clear);
        cells.add(icon(CLEAR, "minecraft:bucket", "§fOriginal " + tab.label.toLowerCase(Locale.ROOT), List.of()));
        switch (tab) {
            case NAME -> name(cells);
            case MODEL -> list(cells, looks.suggestModels(typed.strip()), "model ", look.model());
            case GLINT -> glint(cells, look);
            case DYE -> dye(cells, look.dye());
            case TRIM -> trim(cells, look.trim());
            case HEAD -> list(cells, looks.armor().choices("head", typed.strip()), "head ", look.head());
        }
        items = List.copyOf(cells);
    }

    private void preview(List<MenuItem> cells, Look look) {
        var real = item.apply(slot).orElseThrow();
        String name = look.name().isEmpty() ? real.name() : legacy(look.name());
        var lore = new ArrayList<String>();
        for (String part : CustomLook.describe(look).split(" / ")) if (!part.isBlank()) lore.add("§7" + part);
        if (!answer.isEmpty()) lore.add("§e" + answer);
        String model = look.model().isEmpty() ? real.id() : look.model();
        var shown = picture(PREVIEW, model, name, lore);
        cells.add(new MenuItem(PREVIEW, shown.itemId(), shown.skyblockId(), 1, name, lore, look.glint() == Glint.ON));
    }

    private void name(List<MenuItem> cells) {
        int at = CELLS;
        for (int i = 0; i < 16; i++) code(cells, at++, Character.forDigit(i, 16), "minecraft:" + CODES[i] + "_dye", CODE_NAMES[i]);
        code(cells, at++, 'l', "minecraft:iron_block", "Bold");
        code(cells, at++, 'o', "minecraft:feather", "Italic");
        code(cells, at++, 'n', "minecraft:rail", "Underlined");
        code(cells, at++, 'm', "minecraft:string", "Struck through");
        code(cells, at, 'r', "minecraft:paper", "Its own color again");
        String text = typed.strip();
        if (text.isEmpty()) return;
        commands.put(END - 5, "name " + text);
        String shown;
        try {
            shown = legacy(CustomLook.parse(text));
        } catch (IllegalArgumentException wrong) {
            shown = "§c" + wrong.getMessage();
        }
        cells.add(icon(END - 5, "minecraft:name_tag", shown, List.of("§eClick to use this name")));
    }

    private void code(List<MenuItem> cells, int at, char code, String icon, String label) {
        local.put(at, () -> typed = typed + "&" + code);
        cells.add(icon(at, icon, "§" + code + label, List.of("§7Adds &" + code + " to the name")));
    }

    private void glint(List<MenuItem> cells, Look look) {
        int at = CELLS + 12;
        for (Glint glint : List.of(Glint.ON, Glint.OFF)) {
            commands.put(at, "glint " + glint.name().toLowerCase(Locale.ROOT));
            cells.add(new MenuItem(at, glint == Glint.ON ? "minecraft:glowstone_dust" : "minecraft:gunpowder", Optional.empty(), 1,
                    look.glint() == glint ? "§b" + (glint == Glint.ON ? "Always" : "Never") : glint == Glint.ON ? "§fAlways" : "§fNever",
                    List.of(), glint == Glint.ON));
            at += 2;
        }
    }

    private void dye(List<MenuItem> cells, ItemLooks.Dye dye) {
        int at = CELLS;
        for (var color : DYES.entrySet()) {
            color(cells, at++, "minecraft:" + color.getKey() + "_dye", color.getValue(), Part.name(color.getKey().toUpperCase(Locale.ROOT)), dye);
        }
        String text = typed.strip();
        if (text.matches("#?[0-9a-fA-F]{6}")) {
            color(cells, END - 9, "minecraft:leather", Integer.parseInt(text.replace("#", ""), 16), "Your color", dye);
        }
        if (dye == null || dye.colors().size() < 2) return;
        int place = 0;
        while (place < DYE_TIMES.length - 1 && DYE_TIMES[place] < dye.millis()) place++;
        if (place > 0) blend(cells, END - 6, "minecraft:rabbit_foot", "§fFaster", dye.colors(), DYE_TIMES[place - 1], dye.bounce());
        if (place < DYE_TIMES.length - 1) {
            int slower = DYE_TIMES[place] > dye.millis() ? DYE_TIMES[place] : DYE_TIMES[place + 1];
            blend(cells, END - 5, "minecraft:turtle_scute", "§fSlower", dye.colors(), slower, dye.bounce());
        }
        blend(cells, END - 4, "minecraft:slime_ball", dye.bounce() ? "§fGo round" : "§fThere and back", dye.colors(),
                dye.millis(), !dye.bounce());
    }

    private void color(List<MenuItem> cells, int at, String icon, int rgb, String label, ItemLooks.Dye dye) {
        commands.put(at, "dye " + hex(rgb));
        var lore = new ArrayList<>(List.of("§7" + hex(rgb)));
        if (dye != null && dye.colors().size() < 6) {
            var more = new ArrayList<>(dye.colors());
            more.add(rgb);
            right.put(at, command(more, dye.millis() == 0 ? 3000 : dye.millis(), dye.bounce()));
            lore.add("§eRight-click to blend it in");
        }
        cells.add(new MenuItem(at, icon, Optional.empty(), 1, "§f" + label, lore, dye != null && dye.colors().contains(rgb)));
    }

    private void blend(List<MenuItem> cells, int at, String icon, String label, List<Integer> colors, int millis, boolean bounce) {
        commands.put(at, command(colors, millis, bounce));
        cells.add(icon(at, icon, label, List.of("§7" + millis / 1000.0 + " s, " + (bounce ? "there and back" : "round"))));
    }

    private static String command(List<Integer> colors, int millis, boolean bounce) {
        var text = new StringBuilder("dye");
        for (int color : colors) text.append(' ').append(hex(color));
        return text.append(' ').append(millis / 1000.0).append(bounce ? " bounce" : " loop").toString();
    }

    private static String hex(int rgb) { return String.format(Locale.ROOT, "#%06X", rgb); }

    private void trim(List<MenuItem> cells, ItemLooks.Trim trim) {
        var materials = looks.armor().choices("material", "");
        var patterns = looks.armor().choices("pattern", "");
        if (materials.isEmpty() || patterns.isEmpty()) return;
        if (trim != null) material = trim.material();
        if (!materials.contains(material)) material = materials.getFirst();
        int at = CELLS;
        for (String each : materials.subList(0, Math.min(18, materials.size()))) {
            if (trim != null) commands.put(at, "trim " + each + " " + trim.pattern());
            else local.put(at, () -> material = each);
            cells.add(new MenuItem(at++, ingot(path(each)), Optional.empty(), 1, (each.equals(material) ? "§b" : "§f") + words(each),
                    List.of(), each.equals(material)));
        }
        at = CELLS + 18;
        for (String each : patterns.subList(0, Math.min(18, patterns.size()))) {
            boolean on = trim != null && trim.pattern().equals(each);
            commands.put(at, "trim " + material + " " + each);
            cells.add(new MenuItem(at++, "minecraft:" + path(each) + "_armor_trim_smithing_template", Optional.empty(), 1,
                    (on ? "§b" : "§f") + words(each), List.of(), on));
        }
    }

    private static String path(String id) { return id.substring(id.indexOf(':') + 1); }
    private static String words(String id) { return Part.name(path(id).toUpperCase(Locale.ROOT)); }

    private static String ingot(String material) {
        return "minecraft:" + switch (material) {
            case "iron", "gold", "copper", "netherite" -> material + "_ingot";
            case "lapis" -> "lapis_lazuli";
            case "amethyst" -> "amethyst_shard";
            case "resin" -> "resin_brick";
            default -> material;
        };
    }

    private void list(List<MenuItem> cells, List<String> found, String command, String current) {
        int at = CELLS;
        for (String id : found.subList(0, Math.min(END - CELLS, found.size()))) {
            commands.put(at, command + id);
            var shown = picture(at++, id, (id.equalsIgnoreCase(current) ? "§b" : "§f") + words(id), List.of());
            cells.add(shown);
        }
    }

    /** SkyBlock ids are upper case, the game's own are not. */
    private static MenuItem picture(int at, String id, String name, List<String> lore) {
        return id.equals(id.toLowerCase(Locale.ROOT)) ? icon(at, id.contains(":") ? id : "minecraft:" + id, name, lore)
                : sky(at, id, name, lore, false);
    }

    private static MenuItem sky(int at, String id, String name, List<String> lore, boolean glint) {
        return new MenuItem(at, "minecraft:paper", Optional.of(id), 1, name, lore, glint);
    }

    private static MenuItem icon(int at, String id, String name, List<String> lore) {
        return new MenuItem(at, id, Optional.empty(), 1, name, lore);
    }

    private static MenuItem pane(int at, String name, String why) {
        return icon(at, "minecraft:gray_stained_glass_pane", "§8" + name, List.of("§7" + why));
    }

    /** The name for a menu slot, which only has the game's own colours: any other shows as the nearest one. */
    static String legacy(List<ItemLooks.Span> spans) {
        var text = new StringBuilder();
        for (var span : spans) {
            text.append("§").append(span.rgb() < 0 ? 'f' : ColorCodes.nearest(span.rgb()));
            if (span.bold()) text.append("§l");
            if (span.italic()) text.append("§o");
            if (span.underline()) text.append("§n");
            if (span.strike()) text.append("§m");
            text.append(span.text());
        }
        return text.toString();
    }
}
