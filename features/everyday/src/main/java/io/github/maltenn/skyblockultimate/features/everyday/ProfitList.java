package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ProfitBook.require;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.ProfitBook.Spec;
import java.util.*;

/** My profit in the list editor: each list is a group with its own switch, its options first and then its items. */
final class ProfitList implements EditList {
    private static final List<Option> SOURCES = List.of(new Option("default", "Auto"), new Option("sell", "Sell"),
            new Option("offer", "Offer"), new Option("bin", "BIN"), new Option("npc", "NPC"));
    private static final List<Option> ITEM_SOURCES = List.of(new Option("inherit", "As the list"),
            new Option("default", "Automatic"), new Option("sell", "Instant sell"), new Option("offer", "Sell offer"),
            new Option("bin", "Lowest BIN"), new Option("npc", "NPC"), new Option("own", "My own price"));
    private final CustomProfit feature;
    private final Settings settings;
    private final Prices prices;
    private final Values values;
    /** Places saved before the player picked others here, so that choice can be taken back. */
    private final Map<String, Map<String, List<String>>> before = new HashMap<>();

    ProfitList(CustomProfit feature, Settings settings, Prices prices, Values values) {
        this.feature = feature;
        this.settings = settings;
        this.prices = prices;
        this.values = values;
        for (Spec s : feature.book.entries) before.put(s.id(), s.places());
    }

    @Override public String title() { return "My profit"; }
    @Override public String hint() { return "A new name starts a list. The item may be held."; }

    @Override public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        for (Spec s : feature.book.entries) {
            entries.add(options(s));
            s.items().forEach((key, price) -> entries.add(item(s, key, price)));
        }
        return entries;
    }

    private Entry options(Spec s) {
        var fields = new ArrayList<Field>();
        fields.add(new Field("name", "Name", Type.LINE, s.name()));
        boolean own = SOURCES.stream().noneMatch(o -> o.value().equals(s.price()));
        var sources = new ArrayList<>(SOURCES);
        if (own) sources.add(new Option(s.price(), s.price()));
        fields.add(new Field("price", "Price", Type.CHOICE, s.price(), sources));
        var where = new ArrayList<>(List.of(new Option("any", "Anywhere"), new Option("island", "This island"),
                new Option("area", "This area")));
        String place = place(s);
        if (!before.getOrDefault(s.id(), Map.of()).isEmpty() || place.equals("saved")) where.add(new Option("saved", "Saved"));
        fields.add(new Field("where", "Where", Type.CHOICE, place, where));
        fields.add(Field.onOff("coins", "Mob coins", s.countsCoins()));
        fields.add(new Field("costs", "Costs", Type.LINE, "" + feature.session(s.id(), CustomProfit.COSTS), "Coins spent this session"));
        return new Entry(s.id(), "Options", s.places().isEmpty() ? "Counts anywhere" : places(s), s.name(), s.on(), 0,
                "minecraft:gold_ingot", true, fields);
    }

    private static String places(Spec s) {
        var names = new ArrayList<String>();
        s.places().forEach((island, areas) -> {
            if (areas.isEmpty()) names.add(island.replace('_', ' '));
            names.addAll(areas);
        });
        return "Counts in " + String.join(", ", names);
    }

    private Map<String, List<String>> here(boolean area) {
        String name = area ? values.get(SkyblockValues.AREA).orElse("") : "";
        require(!area || !name.isBlank(), "Area unknown");
        return Map.of(ProfitCommands.island(values), area ? List.of(name) : List.of());
    }

    private String place(Spec s) {
        if (s.places().isEmpty()) return "any";
        for (String option : List.of("island", "area")) {
            try {
                if (s.places().equals(here(option.equals("area")))) return option;
            } catch (IllegalArgumentException unknown) {
                // Off SkyBlock no place is this one.
            }
        }
        return "saved";
    }

    private Entry item(Spec s, String key, String price) {
        String name = prices.nameForId(key).orElse(key);
        boolean own = ITEM_SOURCES.stream().noneMatch(o -> o.value().equals(price));
        var fields = new ArrayList<Field>();
        fields.add(new Field("price", "Price", Type.CHOICE, own ? "own" : price, ITEM_SOURCES));
        if (own) fields.add(new Field("each", "Coins each", Type.LINE, price));
        long count = feature.session(s.id(), key);
        fields.add(new Field("count", "This session", Type.LINE, "" + count));
        double each = s.quote(prices, key).coins();
        String detail = each == 0 ? "No price known" : Format.shortNumber(each) + " each, " + Format.shortNumber(each * count) + " this session";
        return new Entry(s.id() + " " + key, name, detail, s.name(), s.on(), 0, key.matches("[A-Z0-9_]+") ? key : "", true, fields);
    }

    private Spec spec(String id) {
        int space = id.indexOf(' ');
        return feature.book.find(space < 0 ? id : id.substring(0, space)).orElse(null);
    }

    private void save(Spec spec) {
        feature.book.put(spec);
        settings.set(CustomProfit.TRACKERS, feature.book.save());
    }

    @Override public void set(String id, String field, String value) {
        Spec s = spec(id);
        if (s == null) return;
        String text = value.strip();
        int space = id.indexOf(' ');
        if (space >= 0) {
            setItem(s, id.substring(space + 1), field, text);
            return;
        }
        switch (field) {
            case "name" -> {
                if (text.equals(s.name())) return;
                require(text.equalsIgnoreCase(s.name()) || feature.book.free(text), "that name is in use");
                save(s.with(text, s.price(), s.items(), s.places()));
            }
            case "price" -> save(s.with(s.name(), text, s.items(), s.places()));
            case "where" -> save(s.with(s.name(), s.price(), s.items(), switch (text) {
                case "any" -> Map.of();
                case "island" -> here(false);
                case "area" -> here(true);
                default -> before.getOrDefault(s.id(), s.places());
            }));
            case "coins" -> {
                boolean on = text.equals("true");
                require(on || !s.items().isEmpty(), "add an item first");
                save(new Spec(s.id(), s.name(), s.price(), s.items(), s.places(), on, s.off()));
            }
            case "costs" -> feature.correct(s.id(), CustomProfit.COSTS, ProfitCommands.amount(text));
            default -> { }
        }
    }

    private void setItem(Spec s, String key, String field, String text) {
        if (!s.items().containsKey(key)) return;
        if (field.equals("count")) {
            feature.correct(s.id(), key, ProfitCommands.amount(text));
            return;
        }
        String price = text;
        if (field.equals("price") && text.equals("own")) {
            if (ITEM_SOURCES.stream().noneMatch(o -> o.value().equals(s.items().get(key)))) return;
            // Starts from what it counts at now, so nothing jumps before the player types a price.
            double now = s.quote(prices, key).coins();
            price = now >= 1 && now < 1e15 ? Long.toString(Math.round(now)) : "1";
        } else if (field.equals("each")) {
            price = text.replace(",", "");
            require(price.matches("[0-9.]+"), "give a price in coins");
        } else if (!field.equals("price")) return;
        var items = new LinkedHashMap<>(s.items());
        items.put(key, price);
        save(s.with(s.name(), s.price(), items, s.places()));
    }

    @Override public void show(String group, boolean shown) {
        for (Spec s : List.copyOf(feature.book.entries)) {
            if (s.name().equals(group)) save(new Spec(s.id(), s.name(), s.price(), s.items(), s.places(), s.coins(), !shown));
        }
    }

    @Override public void remove(String id) {
        Spec s = spec(id);
        if (s == null) return;
        int space = id.indexOf(' ');
        if (space < 0) {
            feature.delete(s);
            return;
        }
        var items = new LinkedHashMap<>(s.items());
        items.remove(id.substring(space + 1));
        require(!items.isEmpty() || s.countsCoins(), "The last item. Delete Options to delete the list");
        save(s.with(s.name(), s.price(), items, s.places()));
    }

    @Override public List<Field> blank() {
        String last = feature.book.entries.isEmpty() ? "" : feature.book.entries.getLast().name();
        return List.of(new Field("list", "List", Type.TEXT, last, "Gems"),
                new Field("item", "Item", Type.TEXT, "", "Name, id or held"));
    }

    @Override public String add(Map<String, String> typed) {
        String name = typed.get("list").strip();
        require(!name.isEmpty(), "name the list");
        Spec s = feature.book.entries.stream().filter(e -> e.name().equalsIgnoreCase(name)).findFirst().orElse(null);
        var items = new LinkedHashMap<String, String>(s == null ? Map.of() : s.items());
        String key = ProfitCommands.item(typed.get("item").strip(), items, prices, values);
        require(items.putIfAbsent(key, "inherit") == null, "already in " + name);
        s = s == null ? new Spec(feature.book.nextId(name), name, "default", items, Map.of())
                : s.with(s.name(), s.price(), items, s.places());
        save(s);
        return s.id() + " " + key;
    }
}
