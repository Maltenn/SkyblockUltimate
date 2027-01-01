package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;

/**
 * The collection being filled (roadmap 4.3): amount, rate and time to its next tier, from the Collections menu plus
 * what the player picks up and puts in sacks. Quiet until the player opens a collection's page or names one with
 * {@code /sbu collection}. The menu is always right; counted gains carry a {@code ~}.
 */
@RegisterFeature(id = "everyday.collections")
public final class CollectionTiers implements Feature, ModCommands.Command {
    private static final String ID = "everyday.collections";
    public static final Setting<String> WHICH = Setting.choice(ID + ".which", "chosen", "chosen", "unfinished");
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);

    static final ValueKey<String> NAME = ValueKey.of("collecting.name", String.class);
    static final ValueKey<Long> HAVE = ValueKey.of("collecting.have", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("collecting.left", Long.class);
    static final ValueKey<Double> PERCENT = ValueKey.of("collecting.percent", Double.class);
    static final ValueKey<Long> PER_HOUR = ValueKey.of("collecting.per_hour", Long.class);
    static final ValueKey<Long> SECONDS = ValueKey.of("collecting.seconds", Long.class);
    static final ValueKey<Card> CARD = ValueKey.of("collecting.card", Card.class);
    static final Id GOAL = Id.of("collecting.goal_reached");

    private static final Kept<TierLive> LIVE = new Kept<>(TierLive::new);
    private static final long RECENT_MS = 180_000;
    private static final int PANEL_ROWS = 6;
    private static final Pattern AMOUNT = Pattern.compile("[0-9][0-9,]*(?:\\.[0-9]+)?[kKmMbB]?");

    record Card(String title, double share, String left, long rate, long seconds, String reward) {
        Element draw() {
            var rows = new ArrayList<Element>();
            rows.add(Ui.row("Left", left));
            if (rate > 0) {
                rows.add(Ui.row("Ready in", SkyblockCalendar.countdown(Duration.ofSeconds(seconds)), Tone.SUCCESS));
                rows.add(Ui.row("Per hour", Format.shortNumber(rate)));
            }
            rows.add(Ui.meter((float) share));
            if (!reward.isEmpty()) rows.add(Ui.hint(reward));
            return Ui.card(Ui.header(title, Ui.value(percent(share))), rows);
        }
    }

    private Settings settings;
    private Values values;
    private Prices prices;
    private Recipes recipes;
    private SkyblockState state;
    private Trackers trackers;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private MenuPanels panels;
    private ValuePublisher<String> name;
    private ValuePublisher<Long> have, left, perHour, seconds;
    private ValuePublisher<Double> percent;
    private ValuePublisher<Card> card;
    private final List<ProfitBasket.Move> moves = new ArrayList<>();
    private TierBook book = new TierBook();
    private TierLive live;
    private String profile;
    private String chosen = "";
    private long goal;
    private long ready;
    private boolean dirty;
    private String panelTitle;
    private Element panel = Element.EMPTY;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        state = context.service(SkyblockState.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(context.featureId());
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        panels = context.service(MenuPanels.class);
        name = context.own(values.publish(NAME));
        have = context.own(values.publish(HAVE));
        left = context.own(values.publish(LEFT));
        percent = context.own(values.publish(PERCENT));
        perHour = context.own(values.publish(PER_HOUR));
        seconds = context.own(values.publish(SECONDS));
        card = context.own(values.publish(CARD));
        live = LIVE.open(context);
        ready = clock.millis() + PickupBook.WARMUP_MS;

        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> ready = clock.millis() + PickupBook.WARMUP_MS));
        context.own(this::save);
        context.on(ItemGained.class, e -> queue(e.priceKey(), e.name(), e.count()));
        context.on(ItemLost.class, e -> queue(e.priceKey(), e.name(), -e.count()));
        context.on(InventoryShifted.class, this::shifted);
        context.on(ChatReceived.class, this::sacks);
        context.on(MenuChanged.class, this::menu);
        context.own(panels.add(context.featureId(), contents -> settings.get(PANEL)
                && contents.menu().filter(menu -> menu.title().equals(panelTitle)).isPresent() ? panel : Element.EMPTY));
        context.own(settings.onChange(WHICH, ignored -> publish()));
        context.scheduler().every(1, this::flush);
        context.scheduler().every(20, this::publish);
        context.scheduler().every(1200, this::save);
        context.own(context.service(ModCommands.class).add(context.featureId(), "collection", this));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Collection")
                .placement(Placement.below(Id.of("everyday.skill_tracker"), 4))
                .show(Show.WHEN_ACTIVE).activity(HAVE)
                .content(v -> v.get(CARD).map(Card::draw).orElse(Element.EMPTY))
                .preview(CARD, new Card("Sand VIII", 0.575, "10.6k", 24_000, 1_590, "+25,000 Mining Experience"))
                .build()));
    }

    // --- Profile and storage

    private void identify(String id) {
        if (id == null) {
            save();
            profile = null;
            return;
        }
        if (id.equals(profile)) return;
        moves.clear();
        profile = id;
        live = LIVE.of(values);
        book = TierBook.decode(tracker.label("tiers").orElse(""));
        chosen = tracker.label("chosen").orElse("");
        goal = number(tracker.label("goal").orElse(""));
        dirty = false;
        publish();
    }

    private void save() {
        if (dirty && profile != null) tracker.setLabel("tiers", book.encode());
        dirty = false;
    }

    private static long number(String text) {
        try {
            return Math.max(0, Long.parseLong(text));
        } catch (NumberFormatException damaged) {
            return 0;
        }
    }

    // --- Menus

    private void menu(MenuChanged event) {
        if (!event.contentsArrived() || profile == null) return;
        var menu = event.menu().orElseThrow();
        boolean overview = menu.type().equals("collections");
        flush();
        var read = CollectionMenus.read(menu, clock.millis());
        if (!read.isEmpty()) {
            String category = menu.type().equals("collection_category") ? menu.titleDetail().orElse("") : "";
            read.forEach(entry -> book.put(entry, category));
            if (menu.type().equals("collection")) live.opened = read.getFirst().id();
            dirty = true;
            save();
            publish();
        }
        panelTitle = overview || menu.type().equals("collection_category") ? menu.title() : null;
        var page = new HashSet<String>();
        for (var entry : read) page.add(entry.id());
        panel = panelTitle == null ? Element.EMPTY
                : closest(book.closest().stream().filter(e -> overview || page.contains(e.id())).toList());
        panels.refresh();
    }

    private static Element closest(List<CollectionProgress> open) {
        if (open.isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        int shown = Ui.shown(open.size(), PANEL_ROWS);
        for (var entry : open.subList(0, shown)) {
            rows.add(Ui.columns(entry.nextName(), Ui.value(left(entry, entry.goal())), Ui.value(percent(entry.share()))));
        }
        if (open.size() > shown) rows.add(Ui.hint("+" + (open.size() - shown) + " more"));
        return Ui.card(Ui.header("Closest tiers"), rows);
    }

    // --- Counting

    private void queue(String key, String itemName, long count) {
        if (clock.millis() >= ready && profile != null && !book.all().isEmpty()) {
            moves.add(new ProfitBasket.Move(key, itemName, count));
        }
    }

    private void flush() {
        if (moves.isEmpty()) return;
        var raw = new LinkedHashMap<String, Long>();
        var made = new HashMap<String, Long>();
        for (var move : moves) sort(move.key(), move.delta(), raw, made);
        moves.clear();
        settle(raw, made, null, 0);
    }

    private void sort(String key, long delta, Map<String, Long> raw, Map<String, Long> made) {
        book.share(key, recipes).ifPresent(share ->
                (share.count() == 1 ? raw : made).merge(share.id(), delta * share.count(), Long::sum));
    }

    /** What went into or came out of sacks in a menu: the sack message that follows is no gain of its own. */
    private void shifted(InventoryShifted event) {
        if (profile == null || book.all().isEmpty()) return;
        flush();
        var raw = new HashMap<String, Long>();
        var made = new HashMap<String, Long>();
        event.net().forEach((key, count) -> sort(key, count, raw, made));
        long now = clock.millis();
        raw.forEach((id, delta) -> {
            // What was crafted did not go into a sack.
            long other = made.getOrDefault(id, 0L);
            long moved = delta < 0 ? Math.min(0, delta + Math.max(0, other)) : Math.max(0, delta + Math.min(0, other));
            apply(id, moved, PickupBook.Source.SHIFT, 0, now);
        });
    }

    private void sacks(ChatReceived chat) {
        if (!chat.text().startsWith("[Sacks]") || profile == null || book.all().isEmpty()) return;
        var summary = state.compiled(SackPatterns.SUMMARY).matcher(chat.text());
        if (!summary.matches()) return;
        flush();
        var raw = new LinkedHashMap<String, Long>();
        var made = new HashMap<String, Long>();
        var used = new HashSet<String>();
        for (var row : SackRows.parse(chat, state::compiled).rows()) {
            String key = SackRows.id(row.name(), prices).orElse(null);
            if (key == null) continue;
            sort(key, row.delta(), raw, made);
            if (row.delta() < 0) book.share(key, recipes).filter(s -> s.count() == 1).ifPresent(s -> used.add(s.id()));
        }
        settle(raw, made, used, Long.parseLong(summary.group("seconds")));
    }

    /**
     * An enchanted item counts only as far as raw ones went into it. Hypixel does not add enchanted drops to a
     * collection, and what a compactor turned was counted when it was picked up.
     *
     * @param used raw items a sack message also took out, or null for the inventory
     */
    private void settle(Map<String, Long> raw, Map<String, Long> made, Set<String> used, long window) {
        long now = clock.millis();
        var ids = new LinkedHashSet<>(raw.keySet());
        ids.addAll(made.keySet());
        boolean changed = false;
        for (String id : ids) {
            long net = raw.getOrDefault(id, 0L);
            long turned = Math.max(0, made.getOrDefault(id, 0L));
            boolean compacted = turned > 0 && (used == null ? net < 0 : used.contains(id));
            if (net > 0) live.claim(id, net, now);
            if (compacted) net += turned;
            else if (turned > 0) net += live.claim(id, turned, now);
            if (net < 0 && used == null) live.owe(id, -net, now);
            changed |= apply(id, net, used == null ? PickupBook.Source.INVENTORY : PickupBook.Source.SACK, window, now);
        }
        if (changed) publish();
    }

    /** One tracker for each: time spent on another collection must not lower the rate of this one. */
    private Tracker counter(String id) {
        String word = id.toLowerCase(Locale.ROOT).replace(":", "__").replaceAll("[^a-z0-9_]", "_");
        return trackers.tracker(Id.of(ID + ".of_" + word));
    }

    private boolean apply(String id, long delta, PickupBook.Source source, long window, long now) {
        if (delta == 0) return false;
        var entry = book.get(id);
        long counted = live.basket.apply(counter(id), now, new ProfitBasket.Move(id, entry.name(), delta), source,
                true, false, true);
        if (counted == 0) return false;
        double part = counted;
        // A sack message covers up to half a minute. What came before the menu was read is in its number already.
        if (counted > 0 && window > 0) {
            part *= Math.clamp((now - entry.readAt()) / (window * 1000.0), 0, 1);
        }
        book.add(id, part);
        if (counted > 0) live.grew.put(id, now);
        dirty = true;
        return true;
    }

    // --- Showing

    private CollectionProgress shown() {
        long now = clock.millis();
        var entry = focus();
        if (entry != null && recent(entry.id(), now)) return entry;
        if (settings.get(WHICH).equals("chosen")) return null;
        CollectionProgress newest = null;
        for (var grown : live.grew.entrySet()) {
            var other = book.get(grown.getKey());
            if (other == null || !other.unfinished() || !recent(other.id(), now)) continue;
            if (newest == null || grown.getValue() > live.grew.get(newest.id())) newest = other;
        }
        return newest;
    }

    /** The page opened last, else the one named by command. A finished collection has nothing to fill. */
    private CollectionProgress focus() {
        for (String id : List.of(live.opened, chosen)) {
            var entry = book.get(id);
            if (entry != null && target(entry) > 0) return entry;
        }
        return null;
    }

    private boolean recent(String id, long now) {
        return live.grew.getOrDefault(id, Long.MIN_VALUE) >= now - RECENT_MS;
    }

    private long target(CollectionProgress entry) {
        return goal > 0 && entry.id().equals(chosen) ? goal : entry.goal();
    }

    private void publish() {
        if (profile == null) return;
        var picked = goal > 0 ? book.get(chosen) : null;
        if (picked != null && picked.have() >= goal) {
            String amount = Format.shortNumber(goal);
            triggers.fire(GOAL, Map.of("collection", picked.name(), "amount", goal));
            goal = 0;
            tracker.removeLabel("goal");
            alerts.asked("minecraft:painting", picked.name() + " goal reached · " + amount, 4);
        }
        var entry = shown();
        if (entry == null) {
            for (var publisher : List.of(name, have, left, percent, perHour, seconds, card)) publisher.clear();
            return;
        }
        long target = target(entry);
        double rest = Math.max(0, target - entry.have());
        long rate = Math.round(counter(entry.id()).perHour(entry.id()));
        long time = rate > 0 ? Math.round(rest * 3600 / rate) : 0;
        boolean own = target != entry.goal();
        double share = Math.min(1, entry.have() / target);
        name.set(entry.name());
        have.set(Math.round(entry.have()));
        left.set(Math.round(rest));
        percent.set(Math.floor(share * 1000) / 10);
        perHour.set(rate);
        if (rate > 0) seconds.set(time);
        else seconds.clear();
        card.set(new Card(own ? entry.name() + " " + Format.shortNumber(target) : entry.nextName(),
                share, left(entry, target), rate, time, own ? "" : entry.reward()));
    }

    private static String left(CollectionProgress entry, long target) {
        return (entry.exact() ? "" : "~") + Format.shortNumber(Math.ceil(Math.max(0, target - entry.have())));
    }

    /** Rounded down: 100% only when it is done. */
    private static String percent(double share) {
        double tenths = Math.floor(share * 1000 + 1e-6) / 10;
        return (tenths == Math.rint(tenths) ? Long.toString((long) tenths) : Double.toString(tenths)) + "%";
    }

    // --- /sbu collection

    @Override
    public List<String> suggest(String typed) {
        var out = new ArrayList<String>();
        if (!chosen.isEmpty()) out.add("off");
        book.all().stream().filter(e -> !e.id().startsWith("@")).map(CollectionProgress::name).sorted().forEach(out::add);
        return out;
    }

    @Override
    public String run(String input) {
        if (profile == null) throw new IllegalArgumentException("Join SkyBlock first");
        if (book.all().isEmpty()) throw new IllegalArgumentException("Open a page of /collection once");
        if (input.isEmpty()) {
            var picked = focus();
            if (picked != null) return line(picked);
            var closest = book.closest();
            if (closest.isEmpty()) return "Every collection you looked at is finished";
            return "Closest: " + String.join(" · ", closest.stream().limit(3)
                    .map(e -> e.nextName() + " " + left(e, e.goal()) + " left").toList());
        }
        if (input.equalsIgnoreCase("off")) {
            choose("", 0);
            return "No collection chosen";
        }
        int space = input.lastIndexOf(' ');
        String last = input.substring(space + 1);
        long amount = 0;
        String wanted = input;
        if (space > 0 && AMOUNT.matcher(last).matches()) {
            amount = (long) Math.min(1e15, CollectionMenus.amount(last));
            wanted = input.substring(0, space).strip();
        }
        String looked = wanted;
        var entry = book.named(wanted).orElseThrow(() ->
                new IllegalArgumentException("Open " + looked + " in /collection once"));
        if (entry.id().startsWith("@")) throw new IllegalArgumentException("Boss kills are not counted here");
        if (amount > 0 && amount <= entry.have()) {
            throw new IllegalArgumentException("You already have " + Format.shortNumber(entry.have()));
        }
        if (amount == 0 && !entry.unfinished()) {
            throw new IllegalArgumentException(entry.name() + " has no next tier. Add an amount, such as "
                    + entry.name() + " " + Format.shortNumber(Math.ceil(entry.have() / 500_000 + 1) * 500_000));
        }
        choose(entry.id(), amount);
        return line(entry);
    }

    private void choose(String id, long amount) {
        chosen = id;
        goal = amount;
        live.opened = "";
        tracker.setLabel("chosen", id);
        if (amount > 0) tracker.setLabel("goal", Long.toString(amount));
        else tracker.removeLabel("goal");
        publish();
    }

    private String line(CollectionProgress entry) {
        long target = target(entry);
        return entry.name() + ": " + left(entry, target) + " left to "
                + (target == entry.goal() ? entry.nextName() : Format.shortNumber(target));
    }
}
