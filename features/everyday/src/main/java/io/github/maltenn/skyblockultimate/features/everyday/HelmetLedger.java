package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DyePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.Outcome;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;

/** What the High Class Archfiend Helmet doubled and deleted, item by item, at today's prices. */
@RegisterFeature(id = "everyday.helmet_ledger")
public final class HelmetLedger implements Feature {
    private static final String ID = "everyday.helmet_ledger";
    /** A mayor's term is one SkyBlock year. */
    public static final Setting<String> PERIOD = Setting.choice(ID + ".period", "mayor", "mayor", "session", "total");

    private static final String NAMES = "items";
    private static final String DOUBLED_OF = "doubled:";
    private static final String DELETED_OF = "deleted:";
    private static final int MAX_NAMES = 400;
    private static final int ROWS = 4;

    /** @param rarity a pet's rarity as a number, else empty */
    private record Item(String name, String rarity) {
        static Item parse(String saved) {
            int tab = saved.indexOf('\t');
            return tab < 0 ? new Item(saved, "") : new Item(saved.substring(0, tab), saved.substring(tab + 1));
        }

        String key() {
            return rarity.isEmpty() ? name : name + '\t' + rarity;
        }

        Optional<Rarity> petRarity() {
            for (Rarity one : Rarity.values()) {
                if (Integer.toString(one.ordinal()).equals(rarity)) return Optional.of(one);
            }
            return Optional.empty();
        }

        String title() {
            return petRarity().map(one -> one.display() + " " + name)
                    .or(() -> DropNames.bookTitle(name)).orElse(name);
        }

        Optional<String> priceKey(Prices prices) {
            if (name.endsWith(" Shard")) return ProductNames.shardItem(name);
            return DropNames.priceKey(new DropLine("RARE DROP!", "rare", name, 1, OptionalLong.empty(),
                    OptionalDouble.empty(), name, petRarity()), prices);
        }
    }

    record Row(String name, long doubled, long deleted, OptionalDouble price) {
        double net() {
            return price.orElse(0) * (doubled - deleted);
        }

        double moved() {
            return price.orElse(0) * (doubled + deleted);
        }
    }

    /** @param unpriced items nobody knows a price of: the coins leave them out */
    record Sheet(long doubled, long deleted, double gained, double lost, int unpriced, List<Row> rows) {
        static final Sheet NONE = new Sheet(0, 0, 0, 0, 0, List.of());

        static Sheet of(List<Row> rows) {
            long doubled = 0;
            long deleted = 0;
            double gained = 0;
            double lost = 0;
            int unpriced = 0;
            for (Row row : rows) {
                doubled += row.doubled;
                deleted += row.deleted;
                gained += row.price.orElse(0) * row.doubled;
                lost += row.price.orElse(0) * row.deleted;
                if (row.price.isEmpty()) unpriced++;
            }
            return new Sheet(doubled, deleted, gained, lost, unpriced, rows.stream()
                    .sorted(Comparator.comparingDouble(Row::moved).reversed()).limit(ROWS).toList());
        }

        boolean empty() {
            return doubled + deleted == 0;
        }

        double net() {
            return gained - lost;
        }

        boolean priced() {
            return gained + lost > 0;
        }
    }

    record View(TrackPeriod period, Sheet sheet, Sheet ever) {}

    static final ValueKey<Long> LAST = ValueKey.of("helmet_ledger.last", Long.class);
    static final ValueKey<Long> DOUBLED = ValueKey.of("helmet_ledger.doubled", Long.class);
    static final ValueKey<Long> DELETED = ValueKey.of("helmet_ledger.deleted", Long.class);
    static final ValueKey<Double> NET = ValueKey.of("helmet_ledger.net", Double.class);
    static final ValueKey<View> VIEW = ValueKey.of("helmet_ledger.view", View.class);

    private final Set<String> names = new LinkedHashSet<>();
    private final Map<String, String> keys = new HashMap<>();
    private Tracker tracker;
    private Prices prices;
    private Settings settings;
    private String profile = "";
    private long events;
    private ValuePublisher<Long> last, doubled, deleted;
    private ValuePublisher<Double> net;
    private ValuePublisher<View> view;

    @Override
    public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(context.featureId());
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        events = 0;
        keys.clear();
        var values = context.service(Values.class);
        last = context.own(values.publish(LAST));
        doubled = context.own(values.publish(DOUBLED));
        deleted = context.own(values.publish(DELETED));
        net = context.own(values.publish(NET));
        view = context.own(values.publish(VIEW));
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // After a warp the id comes late: a drop before it is this profile's.
            if (id.isEmpty()) return;
            if (!profile.isEmpty() && !profile.equals(id.get())) last.clear();
            profile = id.get();
            load();
        }));
        context.own(tracker.onReset(this::publish));
        context.own(settings.onChange(PERIOD, ignored -> publish()));
        context.on(PricesUpdated.class, ignored -> publish());
        // A new mayor empties the year without an event.
        context.scheduler().every(1200, this::publish);

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), HelmetPatterns.DOUBLED, m -> line(m, Outcome.DOUBLED)));
        context.own(chat.on(context.featureId(), HelmetPatterns.DELETED, m -> line(m, Outcome.DELETED)));
        var dyes = new DyeFinds(context);
        // Last, so that it closes first and settles what it holds.
        var helmet = HelmetDrops.open(context);
        for (var pattern : List.of(DyePatterns.FOUND, DyePatterns.SHARED)) {
            context.own(chat.on(context.featureId(), pattern, m -> {
                String player = m.group("player");
                helmet.offer(m.group("dye"), settled -> {
                    if (settled.outcome() == Outcome.KEPT) return;
                    dyes.found(player, () -> count(new Item(settled.item(), ""), 1, settled.outcome()));
                });
            }));
        }
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Archfiend Helmet")
                .placement(Placement.below(Id.of("everyday.dice_ledger"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(LAST).content(HelmetLedger::content).preview(LAST, 1L).preview(VIEW, example()).build()));
    }

    private void line(TextMatch match, Outcome outcome) {
        String name = match.group("item").strip();
        // The line about a dye is found through its broadcast, which says whose it is.
        if (name.endsWith(" Dye")) return;
        String rarity = "";
        if (name.startsWith("[Lvl ") && name.indexOf(']') > 0) {
            name = name.substring(name.indexOf(']') + 1).strip() + " Pet";
            int at = match.result().start("item") + match.group("item").indexOf(']') + 1;
            rarity = petColour(match, at).map(one -> Integer.toString(one.ordinal())).orElse("");
        }
        count(new Item(name, rarity), match.group("count") == null ? 1 : match.number("count"), outcome);
    }

    /** The name after a pet's level has the color of its rarity; without colors the rarity stays unknown. */
    private static Optional<Rarity> petColour(TextMatch match, int at) {
        char colour = 0;
        int plain = 0;
        String text = match.formatted();
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(++i));
                if ("0123456789abcdef".indexOf(code) >= 0) colour = code;
            } else if (plain++ >= at && text.charAt(i) != ' ') {
                break;
            }
        }
        return Rarity.ofColour(colour);
    }

    private void count(Item item, long amount, Outcome outcome) {
        String key = item.key();
        if (!names.contains(key) && names.size() >= MAX_NAMES) return;
        if (!tracker.count((outcome == Outcome.DOUBLED ? DOUBLED_OF : DELETED_OF) + key, amount)) return;
        if (names.add(key)) tracker.setLabel(NAMES, String.join("\n", names));
        last.set(++events);
        publish();
    }

    private void load() {
        names.clear();
        tracker.label(NAMES).ifPresent(saved -> saved.lines().filter(name -> !name.isBlank()).limit(MAX_NAMES)
                .forEach(names::add));
        publish();
    }

    private Sheet sheet(TrackPeriod period) {
        var rows = new ArrayList<Row>();
        for (String name : names) {
            long up = Math.round(tracker.amount(period, DOUBLED_OF + name));
            long down = Math.round(tracker.amount(period, DELETED_OF + name));
            if (up + down <= 0) continue;
            Item item = Item.parse(name);
            String key = keys.get(name);
            if (key == null) {
                key = item.priceKey(prices).orElse(null);
                if (key != null) keys.put(name, key);
            }
            rows.add(new Row(item.title(), up, down, key == null ? OptionalDouble.empty() : prices.worthOf(key)));
        }
        return rows.isEmpty() ? Sheet.NONE : Sheet.of(rows);
    }

    private void publish() {
        TrackPeriod period = TrackPeriod.of(settings.get(PERIOD)).orElse(TrackPeriod.MAYOR);
        Sheet now = sheet(period);
        if (now.empty()) {
            doubled.clear();
            deleted.clear();
            net.clear();
            view.clear();
            return;
        }
        doubled.set(now.doubled);
        deleted.set(now.deleted);
        if (now.priced()) net.set(now.net());
        else net.clear();
        view.set(new View(period, now, period == TrackPeriod.TOTAL ? now : sheet(TrackPeriod.TOTAL)));
    }

    static Element content(ValueReader values) {
        // Only after the helmet did something in this world: old numbers are in /sbu values.
        if (values.get(LAST).isEmpty() || values.get(VIEW).isEmpty()) return Element.EMPTY;
        View view = values.get(VIEW).get();
        Sheet sheet = view.sheet();
        var lines = new ArrayList<Element>();
        lines.add(Ui.row("Doubled", count(sheet.doubled(), sheet.gained(), "+")));
        lines.add(Ui.row("Deleted", count(sheet.deleted(), sheet.lost(), "−")));
        for (Row row : sheet.rows()) {
            String amounts = (row.doubled() > 0 ? "+" + row.doubled() : "")
                    + (row.doubled() > 0 && row.deleted() > 0 ? " " : "") + (row.deleted() > 0 ? "−" + row.deleted() : "");
            lines.add(Ui.row(row.name(), amounts + " · " + (row.price().isEmpty() ? "No price" : signed(row.net()))));
        }
        if (sheet.priced() && sheet.unpriced() > 0) {
            lines.add(Ui.row("No price", sheet.unpriced() + (sheet.unpriced() == 1 ? " item" : " items")));
        }
        if (view.period() != TrackPeriod.TOTAL && view.ever().priced()) {
            lines.add(Ui.row("All time", signed(view.ever().net()) + " coins"));
        }
        lines.add(Ui.hint(view.period() == TrackPeriod.MAYOR ? "This SkyBlock year" : view.period().title()));
        Tone tone = sheet.net() > 0 ? Tone.SUCCESS : sheet.net() < 0 ? Tone.DANGER : Tone.NEUTRAL;
        return Ui.card(Ui.header("Archfiend Helmet", Ui.value(sheet.priced() ? signed(sheet.net()) + " coins" : "No price",
                tone)), lines);
    }

    private static String count(long count, double coins, String sign) {
        return count + (coins > 0 ? " · " + sign + Format.shortNumber(coins) : "");
    }

    private static String signed(double coins) {
        long whole = Math.round(coins);
        return (whole > 0 ? "+" : whole < 0 ? "−" : "") + Format.shortNumber(Math.abs(whole));
    }

    private static View example() {
        var sheet = Sheet.of(List.of(new Row("Chimera I", 3, 2, OptionalDouble.of(23_000_000)),
                new Row("Isopod Husk", 6, 9, OptionalDouble.of(1_200_000))));
        return new View(TrackPeriod.MAYOR, sheet, sheet);
    }
}
