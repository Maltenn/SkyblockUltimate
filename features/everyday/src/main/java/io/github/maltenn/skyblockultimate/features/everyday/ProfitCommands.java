package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ProfitBook.require;

import io.github.maltenn.skyblockultimate.api.command.*;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.ProfitBook.Spec;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Stream;

final class ProfitCommands implements ModCommands.Command {
    private static final List<String> WORDS = List.of("edit", "new", "add", "drop", "price", "here", "anywhere",
            "coins", "cost", "count", "period", "list", "reset", "delete", "copy", "paste");
    private static final String START = "Start your own profit list with /sbu profit edit or /sbu profit new Gems";
    private static final AcrossWarps<List<String>> DRAFTS = new AcrossWarps<>(ArrayList::new);
    private final CustomProfit feature;
    private final ListEditor editor;
    private final Settings settings;
    private final Prices prices;
    private final ClipboardText clipboard;
    private final InstantSource clock;
    private final Values values;
    private final List<String> drafts;
    private String confirm;
    private long until;

    ProfitCommands(FeatureContext context, CustomProfit feature, ListEditor editor) {
        this.editor = editor;
        this.feature = feature;
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        clipboard = context.service(ClipboardText.class);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        drafts = DRAFTS.of(values);
    }

    private Stream<String> names() {
        return Stream.concat(feature.book.entries.stream().map(Spec::name), drafts.stream());
    }

    private String tracker(String rest) {
        return names().filter(name -> (rest + " ").regionMatches(true, 0, name + " ", 0, name.length() + 1))
                .max(Comparator.comparingInt(String::length)).orElse("");
    }

    @Override public List<String> suggest(String typed) {
        int space = typed.indexOf(' ');
        if (space < 0) return WORDS;
        String verb = typed.substring(0, space);
        String rest = typed.substring(space + 1);
        if (verb.equals("period")) return CustomProfit.PERIOD.choices().stream().map(p -> "period " + p).toList();
        String name = tracker(rest);
        if (name.isEmpty() || rest.length() == name.length()) return names().map(n -> verb + " " + n).toList();
        String start = verb + " " + name + " ";
        String query = typed.substring(start.length());
        if (query.length() < 2 || !Set.of("add", "drop", "price", "count").contains(verb)) return List.of();
        return prices.itemNames().values().stream().filter(n -> n.regionMatches(true, 0, query, 0, query.length()))
                .distinct().limit(20).map(n -> start + n).toList();
    }

    @Override public String run(String input) {
        var book = feature.book;
        String[] parts = input.split(" ", 2);
        String verb = parts[0].toLowerCase(Locale.ROOT);
        String rest = parts.length == 2 ? parts[1].strip() : "";
        if (verb.isEmpty()) verb = "list";
        require(WORDS.contains(verb), feature.book.entries.isEmpty() ? START : "No /sbu profit " + verb
                + ". Try /sbu profit list, or see /sbu help profit");
        if (verb.equals("edit")) {
            require(rest.isEmpty(), "Use /sbu profit edit");
            require(editor.open(new ProfitList(feature, settings, prices, values)), "The editor cannot open right now");
            return "";
        }
        if (verb.equals("period")) {
            String period = rest.toLowerCase(Locale.ROOT);
            require(CustomProfit.PERIOD.choices().contains(period), "Choose " + String.join(", ", CustomProfit.PERIOD.choices()));
            settings.set(CustomProfit.PERIOD, period);
            return "The card shows " + TrackPeriod.of(period).orElseThrow().title().toLowerCase(Locale.ROOT);
        }
        if (verb.equals("list")) {
            require(rest.isEmpty(), "Type only /sbu profit list");
            var lines = new ArrayList<String>();
            for (Spec s : book.entries) lines.add(s.name() + " (price: " + s.price() + ", id: " + s.id() + "): "
                    + String.join(", ", s.items().keySet().stream().map(k -> prices.nameForId(k).orElse(k)).toList()));
            for (String draft : drafts) lines.add(draft + ": empty, add an item with /sbu profit add " + draft + " held");
            if (book.skipped > 0) lines.add(book.skipped + " saved lists cannot be read");
            return lines.isEmpty() ? START : String.join(" · ", lines);
        }
        if (verb.equals("new") || verb.equals("paste")) {
            require(book.entries.size() + drafts.size() < 10, "You have 10 profit lists. Delete one first");
            String hint = book.entries.isEmpty() && drafts.isEmpty() && book.retired.isEmpty()
                    ? " · put the My profit card on your screen in /sbu hud" : "";
            if (verb.equals("new")) {
                ProfitBook.checkName(rest);
                require(names().noneMatch(rest::equalsIgnoreCase), "You already have a profit list with this name");
                drafts.add(rest);
                return "Now add items: /sbu profit add " + rest + " Coal, or held for the item in your hand" + hint;
            }
            require(rest.isEmpty(), "Type only /sbu profit import");
            Spec s = ProfitBook.paste(clipboard.read().orElse(""));
            String name = s.name();
            for (int i = 2; !tracker(name).isEmpty() && tracker(name).equalsIgnoreCase(name); i++) {
                String suffix = " " + i;
                name = s.name().substring(0, Math.min(32 - suffix.length(), s.name().length())).stripTrailing() + suffix;
            }
            return save(null, new Spec(book.nextId(name), name, s.price(), s.items(), s.places(),
                    s.coins(), null)) + hint;
        }
        String name = tracker(rest);
        require(!name.isEmpty(), "Name one of your lists. See /sbu profit list");
        String arg = rest.substring(name.length()).strip();
        Spec s = book.entries.stream().filter(entry -> entry.name().equals(name)).findFirst().orElse(null);
        if (verb.equals("delete")) {
            require(arg.isEmpty(), "Write only the name of the list");
            if (!input.equals(confirm) || clock.millis() > until) {
                confirm = input;
                until = clock.millis() + 10_000;
                return "Type it again within 10 seconds to delete " + name;
            }
            confirm = null;
            if (s == null) drafts.remove(name);
            else feature.delete(s);
            return "Deleted " + name;
        }
        if (s == null) {
            require(verb.equals("add"), "This list is empty. Use /sbu profit add " + name + " held");
            String key = item(arg, Map.of(), prices, values);
            String reply = save(null, new Spec(book.nextId(name), name, "default", Map.of(key, "inherit"), Map.of()));
            drafts.remove(name);
            return reply;
        }
        var items = new LinkedHashMap<>(s.items());
        var places = new LinkedHashMap<>(s.places());
        String price = s.price();
        if (!Set.of("price", "add", "drop", "cost", "count").contains(verb)) require(arg.isEmpty(), "Write only the name of the list after " + verb);
        switch (verb) {
            case "copy" -> {
                require(clipboard.write(ProfitBook.copy(s)), "The clipboard cannot be used right now");
                return "Copied " + name;
            }
            case "reset" -> {
                feature.reset(s.id(), false);
                return name + " starts again at 0";
            }
            case "coins" -> {
                boolean on = !s.countsCoins();
                save(s, new Spec(s.id(), name, price, items, places, on, s.off()));
                return name + (on ? " also counts coins from mobs and bounties" : " counts items only");
            }
            case "cost" -> {
                feature.correct(s.id(), CustomProfit.COSTS, amount(arg));
                return "Costs of " + name + " this session set";
            }
            case "count" -> {
                int split = arg.lastIndexOf(' ');
                require(split > 0, "Use count <tracker> <item> <number>");
                String key = item(arg.substring(0, split).strip(), items);
                require(items.containsKey(key), "Add that item first");
                feature.correct(s.id(), key, amount(arg.substring(split + 1)));
                return "Count of this session set";
            }
            case "anywhere" -> places.clear();
            case "here" -> {
                String island = island(values);
                require(!island.isBlank(), "Your island is not known yet. Try again in a moment");
                var areas = new ArrayList<>(places.getOrDefault(island, List.of()));
                String area = values.get(SkyblockValues.AREA).orElse("");
                if (area.isBlank()) areas.clear();
                else if (!areas.contains(area)) areas.add(area);
                places.put(island, areas);
            }
            case "price" -> {
                int split = arg.lastIndexOf(' ');
                String source = arg.substring(split + 1).toLowerCase(Locale.ROOT);
                ProfitBook.checkPrice(source);
                if (split < 0) price = source;
                else require(items.replace(item(arg.substring(0, split).strip(), items), source) != null, "That item is not in " + name);
            }
            case "drop" -> require(items.remove(item(arg, items)) != null, "That item is not in " + name);
            case "add" -> require(items.putIfAbsent(item(arg, items), "inherit") == null, "That item is already in " + name);
            default -> throw new IllegalArgumentException(START);
        }
        return save(s, s.with(name, price, items, places));
    }

    private String save(Spec old, Spec spec) {
        var book = feature.book;
        if (old == null) book.entries.add(spec);
        else book.entries.set(book.entries.indexOf(old), spec);
        settings.set(CustomProfit.TRACKERS, book.save());
        return "Saved " + spec.name() + ", " + spec.items().size() + (spec.items().size() == 1 ? " item" : " items");
    }

    static long amount(String text) {
        String plain = text.strip().replace(",", "");
        require(plain.matches("[0-9]{1,15}"), "Give a whole number");
        return Long.parseLong(plain);
    }

    static String island(Values values) {
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        require(!island.isBlank(), "Island unknown");
        return island;
    }

    private String item(String text, Map<String, String> listed) {
        return item(text, listed, prices, values);
    }

    static String item(String text, Map<String, String> listed, Prices prices, Values values) {
        require(!text.isBlank() && text.length() <= 128, "Name an item, or write held for the item in your hand");
        if ("held".equalsIgnoreCase(text)) return values.get(SkyblockValues.HELD_ITEM).map(prices::priceKey)
                .orElseThrow(() -> new IllegalArgumentException("Hold a SkyBlock item first"));
        String key = text.toUpperCase(Locale.ROOT);
        if (listed.containsKey(key) || prices.nameForId(key).isPresent() || prices.itemNames().containsKey(key)) return key;
        var id = prices.idForName(text);
        if (id.isPresent()) return id.get();
        String closest = null;
        int best = Integer.MAX_VALUE;
        int[] row = new int[key.length() + 1];
        for (String name : prices.itemNames().values()) {
            if (Math.abs(name.length() - key.length()) >= best) continue;
            int distance = distance(key, name.toUpperCase(Locale.ROOT), row);
            if (distance < best) {
                closest = name;
                best = distance;
            }
        }
        throw new IllegalArgumentException(closest == null ? "Item names are not loaded yet. Hold the item and write held"
                : "No item called \"" + text + "\". Did you mean " + closest + "?");
    }

    private static int distance(String key, String name, int[] row) {
        for (int j = 0; j < row.length; j++) row[j] = j;
        for (int i = 0; i < name.length(); i++) {
            int previous = row[0]++;
            for (int j = 1; j < row.length; j++) {
                int old = row[j];
                row[j] = Math.min(Math.min(old, row[j - 1]) + 1, previous + (key.charAt(j - 1) == name.charAt(i) ? 0 : 1));
                previous = old;
            }
        }
        return row[key.length()];
    }
}
