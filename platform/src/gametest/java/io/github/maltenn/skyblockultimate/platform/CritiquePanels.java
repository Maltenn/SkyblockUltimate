package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * What our features draw beside and on SkyBlock's own menus: panels, marks, labels, guides and tooltip
 * parts, one picture for each menu ({@code -PsbuCritique}). The menus stand in {@code critique/menus.txt};
 * the ones marked {@code rec} there come from the live recording of {@code testkit}. A line in the log says
 * what each picture shows, with NOTHING where no feature drew anything.
 */
final class CritiquePanels {
    private static final String RECORDING = "/critique/menus.jsonl.gz";
    private static final Pattern BUY = Pattern.compile("Buy price: ([0-9,.]+) coins");
    private static final Pattern SELL = Pattern.compile("Sell price: ([0-9,.]+) coins");
    private static final Pattern PET_LEVEL = Pattern.compile(".*\\[Lvl ([0-9]+)] (.+?)(?: \u2726)?");
    /** Hypixel's stat symbols are glyphs of its own font; these are the ones it used before, which every font has. */
    private static final Map<Character, String> SYMBOLS = Map.ofEntries(Map.entry('\ue010', "\u2764"), Map.entry('\ue008', "\u2748"),
            Map.entry('\ue027', "\u2742"), Map.entry('\ue00d', "\u2741"), Map.entry('\ue050', "\u2741"), Map.entry('\ue02c', "\u2623"),
            Map.entry('\ue007', "\u2620"), Map.entry('\ue001', "\u2694"), Map.entry('\ue00b', "\u2afd"), Map.entry('\ue003', "\u270e"),
            Map.entry('\ue002', "\u0e51"), Map.entry('\ue011', "\u2763"), Map.entry('\ue028', "\u2668"), Map.entry('\ue015', "\u2e15"),
            Map.entry('\ue016', "\u259a"), Map.entry('\ue00f', "\u259a"), Map.entry('\ue01c', "\u2727"), Map.entry('\ue053', "\u2618"),
            Map.entry('\ue051', "\u2618"), Map.entry('\ue054', "\u2618"), Map.entry('\ue05b', "\u2618"), Map.entry('\ue023', "\u222e"),
            Map.entry('\ue00c', "\u2602"), Map.entry('\ue021', "\u03b1"), Map.entry('\ue022', "\u2726"), Map.entry('\ue01a', "\u272f"),
            Map.entry('\ue013', "\u2663"), Map.entry('\ue067', "\u23e3"));
    private static List<Sheet> sheets;
    private static Map<String, Facts.MenuContents> recorded;
    private static Map<String, Integer> recordedSlots;

    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final TestSingleplayerContext world;
    private final String look;
    private final Consumer<String> shot;

    CritiquePanels(ClientGameTestContext context, SkyblockUltimateClient mod, TestSingleplayerContext world, String look,
            Consumer<String> shot) {
        this.context = context;
        this.mod = mod;
        this.world = world;
        this.look = look;
        this.shot = shot;
    }

    void run() {
        load();
        long start = System.nanoTime();
        context.runOnClient(c -> {
            // Many features keep what they read per profile and stay silent until they know which one it is.
            for (String line : List.of("You are playing on profile: Apple", "Profile ID: 00000000-0000-4000-8000-000000000001")) {
                mod.session().accept(new Facts.Chat(GameText.of(line), false));
            }
            prices();
        });
        if (!CritiquePages.ONLY.isEmpty()) {
            var known = sheets.stream().map(sheet -> sheet.name).toList();
            if (!known.containsAll(CritiquePages.PANELS)) throw new AssertionError("No such menu: " + CritiquePages.PANELS + ", there are " + known);
            for (Sheet sheet : sheets) if (CritiquePages.PANELS.contains(sheet.name)) picture(sheet);
            return;
        }
        List<String> left = new ArrayList<>();
        // -Dsbu.menus=anita,pets: only these.
        String only = System.getProperty("sbu.menus", "");
        for (Sheet sheet : sheets) {
            if (!only.isEmpty() && !List.of(only.split(",")).contains(sheet.name)) continue;
            if (sheet.once && !look.equals("overhaul")) {
                left.add(sheet.name);
            } else {
                picture(sheet);
            }
        }
        inventory();
        tooltips();
        log(sheets.size() - left.size() + " menus in " + (System.nanoTime() - start) / 1_000_000_000L + " s"
                + (left.isEmpty() ? "" : ", only in overhaul: " + String.join(", ", left)));
    }

    // ---- one picture ----

    private void picture(Sheet sheet) {
        context.runOnClient(c -> {
            var settings = mod.kernel().settings();
            sheet.on.forEach(id -> settings.override(Setting.toggle(id, false), true));
            sheet.set.forEach((id, value) -> settings.override(Setting.text(id, ""), value));
            at(sheet.island);
            if (!sheet.tab.isEmpty()) {
                mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, sheet.tab.stream().map(GameText::of).toList()));
            }
            sheet.chat.forEach(line -> mod.session().accept(new Facts.Chat(GameText.of(line), false)));
        });
        if (!sheet.side.isEmpty()) SbuClientGameTest.sidebar(world, sheet.side);
        if (!sheet.own.isEmpty()) {
            world.getServer().runOnServer(server -> {
                var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
                inventory.clearContent();
                sheet.own.forEach((slot, stack) -> inventory.setItem(slot, stack.copy()));
            });
        }
        var chest = new SimpleContainer(sheet.rows * 9);
        put(chest, sheet.steps.getFirst());
        context.getInput().setCursorPos(0, 0);
        open(chest, sheet.rows, sheet.title);
        for (var step : sheet.steps.subList(1, sheet.steps.size())) {
            world.getServer().runOnServer(server -> put(chest, step));
            context.waitTicks(6);
        }
        point(sheet.hover, sheet.hoverOwn);
        context.waitTicks(22); // panels ask again once a second
        SbuClientGameTest.clearToasts(context);
        shot.accept("panel-" + sheet.name);
        log(sheet.name + ": " + context.computeOnClient(this::drawn));
        context.computeOnClient(this::lost).forEach(line -> log("LOST " + look + " panel " + sheet.name + " " + line));
        close();
        if (!sheet.own.isEmpty()) {
            world.getServer().runOnServer(server ->
                    SbuClientGameTest.fillInventory(server.getPlayerList().getPlayers().getFirst()));
        }
        if (!sheet.side.isEmpty()) SbuClientGameTest.sidebar(world, SbuClientGameTest.SIDEBAR_GARDEN);
        context.runOnClient(c -> {
            sheet.on.forEach(id -> mod.kernel().settings().clearOverride(Setting.toggle(id, false)));
            sheet.set.keySet().forEach(id -> mod.kernel().settings().clearOverride(Setting.text(id, "")));
            if (!sheet.tab.isEmpty()) {
                mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of()));
            }
        });
    }

    /** The cards beside the player's own inventory: the plots and the equipment, read from the menus before. */
    private void inventory() {
        context.runOnClient(c -> at("garden"));
        context.getInput().setCursorPos(0, 0);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(25);
        SbuClientGameTest.clearToasts(context);
        shot.accept("panel-inventory");
        log("inventory: " + context.computeOnClient(this::drawn));
        context.setScreen(() -> null);
        context.waitTicks(3);
    }

    private void tooltips() {
        context.runOnClient(c -> at("hub"));
        var items = TooltipGameTest.samples();
        var chest = new SimpleContainer(54);
        int slot = 10;
        Map<String, Integer> slots = new TreeMap<>();
        for (var item : items.entrySet()) {
            chest.setItem(slot, item.getValue());
            slots.put(item.getKey(), slot);
            slot += slot % 9 == 7 ? 3 : 1;
        }
        open(chest, 6, "Chest");
        for (String name : items.keySet()) {
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(2);
            point(slots.get(name), false);
            context.waitTicks(8);
            shot.accept("tip-" + name);
        }
        close();
    }

    private void at(String island) {
        mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, island, null));
        mod.kernel().features().refresh();
    }

    private static void put(SimpleContainer chest, Map<Integer, ItemStack> items) {
        items.forEach((slot, stack) -> {
            if (slot < chest.getContainerSize()) chest.setItem(slot, stack.copy());
        });
    }

    private void open(SimpleContainer chest, int rows, String title) {
        List<MenuType<ChestMenu>> types = List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2, MenuType.GENERIC_9x3,
                MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6);
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                new SimpleMenuProvider((id, inventory, player) -> new ChestMenu(types.get(rows - 1), id, inventory, chest, rows),
                        Component.literal(title))));
        context.waitTicks(8);
    }

    private void close() {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(4);
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private void point(int slot, boolean own) {
        double[] at = slot < 0 ? null : SbuClientGameTest.slotCentre(context, slot, own);
        if (at != null) context.getInput().setCursorPos(at[0], at[1]);
    }

    /** What our features drew: a picture nobody has to open to see that a sample menu was not recognised. */
    private String drawn(Minecraft client) {
        if (!(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) return "NOTHING (no menu)";
        var menu = mod.kernel().services().get(SkyblockState.class).menu();
        var overlays = mod.services().slotOverlays();
        Set<Integer> marked = new HashSet<>();
        Set<Integer> named = new HashSet<>();
        for (Slot slot : screen.getMenu().slots) {
            int index = slot.index;
            if (mod.itemHooks().bridge().read(slot.getItem()).flatMap(item -> overlays.decoration(item, menu)).isPresent()) {
                marked.add(index);
            }
            if (menu.flatMap(m -> overlays.guide(index, m)).isPresent()) named.add(index);
        }
        menu.ifPresent(m -> {
            for (MenuItem item : m.items()) {
                if (overlays.menuSlotDecoration(item, m).isPresent()) named.add(item.slot());
                if (overlays.iconDecoration(item.name(), item.lore(), menu).isPresent()) named.add(item.slot());
            }
        });
        var panel = mod.menuExtras().panelBounds();
        var hover = mod.menuExtras().hoverBounds();
        return (panel.isEmpty() && hover.isEmpty() && named.isEmpty() ? "NOTHING of its own, " : "")
                + "type " + menu.map(m -> m.type()).orElse("none") + ", panel " + panel.map(Object::toString).orElse("-")
                + ", hover " + hover.map(Object::toString).orElse("-") + ", menu marks " + named + ", item marks " + marked;
    }

    /** The same panels with less room beside the menu: what words are gone. */
    private List<String> lost(Minecraft client) {
        var panels = mod.services().menuPanels();
        var contents = panels.built();
        if (contents == null || mod.menuExtras().panelBounds().isEmpty()) return List.of();
        var layout = new ElementLayout(new MinecraftTextMeasurer());
        var theme = mod.hud().runtime().theme();
        var all = new DrawList();
        List<String> out = new ArrayList<>();
        panels.refresh();
        panels.update(contents, theme, layout);
        panels.drawList().replay(all);
        for (float width : CardSheet.NARROW) {
            panels.refresh();
            panels.update(contents, theme, layout, width);
            var lost = CardSheet.lost(all, panels.drawList());
            if (!lost.isEmpty()) out.add("at " + width + ": " + lost);
        }
        panels.refresh();
        return out;
    }

    private static void log(String line) {
        System.out.println("CRITIQUE " + line);
    }

    // ---- prices ----

    /** The Bazaar pages of the recording give their real prices; everything else gets one made up from its id. */
    private void prices() {
        Map<String, double[]> bazaar = new HashMap<>();
        for (var contents : recorded.values()) {
            for (SlotItem item : contents.items()) {
                double buy = -1;
                double sell = -1;
                for (GameText line : item.lore()) {
                    var asked = BUY.matcher(line.plain());
                    var offered = SELL.matcher(line.plain());
                    if (asked.matches()) buy = Double.parseDouble(asked.group(1).replace(",", ""));
                    if (offered.matches()) sell = Double.parseDouble(offered.group(1).replace(",", ""));
                }
                if (buy < 0 || sell < 0) continue;
                String name = item.name().plain();
                String id = item.skyblockId() != null ? item.skyblockId() : name.endsWith(" Shard")
                        ? "SHARD_" + key(name.substring(0, name.length() - 6)) : name.endsWith(" Essence")
                        ? "ESSENCE_" + key(name.substring(0, name.length() - 8)) : "";
                if (!id.isEmpty()) bazaar.put(id, new double[] {buy, sell});
            }
        }
        for (var entry : Map.of("ESSENCE_CRIMSON", 1_020d, "ESSENCE_UNDEAD", 690d, "ENCHANTMENT_GROWTH_6", 3_900_000d,
                "ENCHANTMENT_SHARPNESS_6", 2_300_000d, "ENCHANTMENT_SHARPNESS_5", 90_000d, "TITANIC_EXP_BOTTLE", 420_000d,
                "NECRONS_HANDLE", 520_000_000d, "KUUDRA_TEETH", 12_400d).entrySet()) {
            bazaar.putIfAbsent(entry.getKey(), new double[] {entry.getValue(), entry.getValue() * 0.96});
        }
        Map<String, Double> bins = new HashMap<>();
        for (String id : mod.items().catalog().names().keySet()) {
            if (!bazaar.containsKey(id)) bins.put(id, made(id));
        }
        for (Sheet sheet : sheets) {
            for (var step : sheet.steps) {
                for (ItemStack stack : step.values()) {
                    mod.itemHooks().bridge().read(stack).flatMap(item -> item.pet()).ifPresent(pet -> {
                        for (int tier = 0; tier <= 5; tier++) {
                            String id = pet.type() + ";" + tier;
                            bins.put(id, made(pet.type()) * (tier + 1));
                            bins.put(id + "+100", made(pet.type()) * (tier + 1) + 22_000_000);
                        }
                    });
                }
            }
        }
        TooltipGameTest.prices(mod, bazaar, bins);
        for (var source : PricesUpdated.Source.values()) mod.kernel().events().post(new PricesUpdated(source));
    }

    private static double made(String id) {
        return 60_000d * (1 + Math.floorMod(id.hashCode(), 380));
    }

    private static String key(String name) {
        return name.toUpperCase(Locale.ROOT).replace("'", "").replace(' ', '_');
    }

    // ---- the sample menus ----

    /** {@code steps} are the slots the menu opens with, then what it changes to. */
    private static final class Sheet {
        private String name;
        private String title;
        private String island = "hub";
        private int rows = 6;
        private int hover = -1;
        private boolean hoverOwn;
        private boolean once;
        private List<String> on = List.of();
        final Map<String, String> set = new TreeMap<>();
        private final List<Map<Integer, ItemStack>> steps = new ArrayList<>();
        private final Map<Integer, ItemStack> own = new TreeMap<>();
        private final List<String> chat = new ArrayList<>();
        private final List<String> tab = new ArrayList<>();
        private final List<String> side = new ArrayList<>();
    }

    private static void load() {
        if (sheets != null) return;
        recorded = new HashMap<>();
        recordedSlots = new HashMap<>();
        record();
        List<Sheet> read = new ArrayList<>();
        try (var in = new BufferedReader(new InputStreamReader(
                CritiquePanels.class.getResourceAsStream("/critique/menus.txt"), StandardCharsets.UTF_8))) {
            Sheet sheet = null;
            Runnable flush = () -> { };
            List<String> lore = new ArrayList<>();
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                if (line.startsWith("| ") || line.equals("|")) {
                    lore.add(line.length() < 2 ? "" : line.substring(2));
                    continue;
                }
                if (line.isBlank() || line.startsWith("#")) continue;
                flush.run();
                flush = () -> { };
                lore = new ArrayList<>();
                if (line.startsWith("== ")) {
                    sheet = header(line.substring(3));
                    read.add(sheet);
                } else if (line.equals("then")) {
                    sheet.steps.add(new TreeMap<>());
                } else if (line.startsWith("chat: ")) {
                    sheet.chat.add(line.substring(6));
                } else if (line.startsWith("tab: ")) {
                    sheet.tab.add(line.substring(5));
                } else if (line.startsWith("side: ")) {
                    sheet.side.add(line.substring(6));
                } else {
                    boolean own = line.startsWith("own ");
                    String slot = own ? line.substring(4) : line;
                    var into = own ? sheet.own : sheet.steps.getLast();
                    var text = lore;
                    flush = () -> slot(into, slot, text);
                }
            }
            flush.run();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        sheets = List.copyOf(read);
    }

    private static Sheet header(String line) {
        String[] parts = line.split(" \\|(?: |$)", -1);
        var sheet = new Sheet();
        sheet.name = parts[0].strip();
        sheet.title = parts[1].strip();
        Map<Integer, ItemStack> first = new TreeMap<>();
        for (String option : parts[2].strip().split(" ")) {
            String value = option.substring(option.indexOf('=') + 1);
            switch (option.replaceAll("=.*", "")) {
                case "" -> { }
                case "rec" -> {
                    var contents = recorded.get(sheet.title);
                    if (contents == null) throw new AssertionError("No recorded menu " + sheet.title);
                    sheet.rows = recordedSlots.get(sheet.title) / 9;
                    for (SlotItem item : contents.items()) first.put(item.slot(), stack(item));
                }
                case "island" -> sheet.island = value;
                case "hover" -> sheet.hover = Integer.parseInt(value);
                case "own" -> sheet.hoverOwn = true;
                case "rows" -> sheet.rows = Integer.parseInt(value);
                case "on" -> sheet.on = List.of(value.split(","));
                case "set" -> sheet.set.put(value.split(":")[0], value.split(":")[1]);
                case "once" -> sheet.once = true;
                default -> throw new AssertionError("Unknown option " + option + " for " + sheet.name);
            }
        }
        sheet.steps.add(first);
        return sheet;
    }

    private static void slot(Map<Integer, ItemStack> into, String line, List<String> lore) {
        int name = line.indexOf(": ");
        String[] words = line.substring(0, name).split(" ");
        String id = "";
        String data = "{}";
        int count = 1;
        boolean glint = false;
        for (String word : List.of(words).subList(2, words.length)) {
            if (word.startsWith("#")) id = word.substring(1);
            else if (word.startsWith("{")) data = word;
            else if (word.equals("*")) glint = true;
            else count = Integer.parseInt(word.substring(1));
        }
        if (data.startsWith("{pet:")) {
            String[] pet = data.substring(5, data.length() - 1).split(",");
            data = pet(pet[0], pet[1], Double.parseDouble(pet[2]));
        }
        var stack = stack("minecraft:" + words[1], line.substring(name + 2), id, data, lore, count, glint);
        for (String part : words[0].split(",")) {
            String[] range = part.split("-");
            for (int i = Integer.parseInt(range[0]); i <= Integer.parseInt(range[range.length - 1]); i++) into.put(i, stack);
        }
    }

    private static String pet(String type, String tier, double exp) {
        return "{\"petInfo\":\"{\\\"type\\\":\\\"" + type + "\\\",\\\"tier\\\":\\\"" + tier + "\\\",\\\"exp\\\":" + exp
                + ",\\\"candyUsed\\\":0}\"}";
    }

    private static ItemStack stack(String type, String name, String id, String data, List<String> lore, int count, boolean glint) {
        String values = id.isEmpty() ? data : "{\"id\":\"" + id + "\"" + (data.equals("{}") ? "}" : "," + data.substring(1));
        var stack = TooltipGameTest.item(BuiltInRegistries.ITEM.getValue(Identifier.parse(type)), name, values, lore.toArray(String[]::new));
        if (values.equals("{}")) stack.remove(DataComponents.CUSTOM_DATA);
        stack.set(DataComponents.MAX_STACK_SIZE, 99);
        stack.setCount(count);
        if (glint) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    // ---- the recordings ----

    /** A menu of the live recording by its title, as a chest to open. */
    static SimpleContainer menu(String title) {
        load();
        var contents = recorded.get(title);
        if (contents == null) throw new AssertionError("No recorded menu " + title);
        var chest = new SimpleContainer(recordedSlots.get(title));
        for (SlotItem item : contents.items()) if (item.slot() < chest.getContainerSize()) chest.setItem(item.slot(), stack(item));
        return chest;
    }

    private static void record() {
        var titles = new HashMap<Integer, String>();
        try (var in = new BufferedReader(new InputStreamReader(new GZIPInputStream(
                CritiquePanels.class.getResourceAsStream(RECORDING)), StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                if (!line.contains("\"menu_")) continue;
                switch (FactCodec.decode(line).fact()) {
                    case Facts.MenuOpened opened -> {
                        titles.put(opened.containerId(), opened.title().plain());
                        recordedSlots.put(opened.title().plain(), opened.containerSlots());
                    }
                    case Facts.MenuContents contents when titles.containsKey(contents.containerId()) ->
                        // The fullest reading: a menu's slots arrive in parts.
                        recorded.merge(titles.get(contents.containerId()), contents,
                                (old, now) -> now.items().size() > old.items().size() ? now : old);
                    default -> { }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ItemStack stack(SlotItem item) {
        String data = "{}";
        var pet = PET_LEVEL.matcher(item.name().plain());
        if ("PET".equals(item.skyblockId()) && pet.matches()) {
            int level = Integer.parseInt(pet.group(1));
            String tier = Optional.ofNullable(item.pet()).map(seen -> seen.tier()).map(Enum::name).orElse("LEGENDARY");
            // Near enough: the level in the name is what the player reads.
            data = pet(key(pet.group(2)), tier, level >= 100 ? 25_400_000 : 25_353_230 * Math.pow(level / 100.0, 4));
        }
        return stack(item.itemId(), symbols(item.name().formatted()), item.skyblockId() == null ? "" : item.skyblockId(), data,
                item.lore().stream().map(line -> symbols(line.formatted())).toList(), item.count(), item.glint());
    }

    private static String symbols(String text) {
        var out = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c >= '\ue000' && c <= '\uf8ff') out.append(SYMBOLS.getOrDefault(c, ""));
            else out.append(c);
        }
        return out.toString();
    }
}
