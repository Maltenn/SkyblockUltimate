package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.world.CreatureCatalog.Species;
import java.time.Duration;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_mobs", islands = {"hub"})
public final class DianaCreatures implements Feature {
    private static final String PREFIX = "world.diana_mobs.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> HUD_ALWAYS = Setting.toggle(PREFIX + "hud_always", false).more().onlyIf(HUD);
    public static final Setting<String> SCOPE = Setting.choice(PREFIX + "scope", "term", "session", "term", "profile");
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 12);
    public static final Setting<Boolean> PERCENT = Setting.toggle(PREFIX + "percent", true);
    public static final Setting<Boolean> SINCE_TIME = Setting.toggle(PREFIX + "since_time", true);
    public static final Setting<Double> WARN_FACTOR = Setting.number(PREFIX + "warn_factor", 2, 0, 10);
    public static final Setting<Boolean> GATE = Setting.toggle(PREFIX + "gate_by_griffin", true).more();
    public static final Setting<Boolean> STREAK_LINE = Setting.toggle(PREFIX + "streak_line", false);
    public static final Setting<Boolean> COCOONS = Setting.toggle(PREFIX + "cocoons", true).more();
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);

    static final Id TRACKER = Id.of("diana_mobs");
    static final Id DUG = Id.of("diana.creature_dug");
    static final Id HATCHED = Id.of("diana.creature_cocooned");
    /** A cocoon only belongs to a creature you dug this recently. */
    private static final long OWN_SECONDS = 600;
    static final Id STREAK = Id.of("diana.rare_streak");
    static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    /** Griffin check says it in the Hub. Switched off, the held item does. */
    static boolean holdsSpade(Values values) {
        return values.get(SPADE).or(() -> values.get(SkyblockValues.HELD_ITEM).map(SpadeCheck::spade)).orElse(false);
    }

    static final ValueKey<Boolean> SPADE = ValueKey.of("diana.spade_held", Boolean.class);
    static final ValueKey<String> GRIFFIN = ValueKey.of("diana.griffin_rarity", String.class);
    static final ValueKey<String> PET = ValueKey.of("pet.name", String.class);
    static final ValueKey<String> RARITY = ValueKey.of("pet.rarity", String.class);
    private static final ValueKey<Card> CARD = ValueKey.of("diana.creatures_card", Card.class);

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker;
    private CreatureCatalog catalog;
    private StreakBook book;
    private Subscription chat, cocoonChat, timer, widget;
    private final Map<String, Long> recent = new HashMap<>();
    private final Map<String, Output<Long>> streaks = new LinkedHashMap<>();
    private Output<Long> session, term, profile, cocoons;
    private Output<Double> rate;
    private Output<String> last;
    private Output<Card> card;
    private int page;
    private boolean spade;

    private record Output<T>(ValuePublisher<T> publisher, ValueKey<T> key, Values values) {
        void set(T next) {
            if (Objects.equals(values.get(key).orElse(null), next)) return;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private <T> Output<T> output(ValueKey<T> key) {
        return new Output<>(context.own(values.publish(key)), key, values);
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        session = output(ValueKey.of("diana.creatures_session", Long.class));
        term = output(ValueKey.of("diana.creatures_term", Long.class));
        profile = output(ValueKey.of("diana.creatures_profile", Long.class));
        cocoons = output(ValueKey.of("diana.creatures_cocooned", Long.class));
        rate = output(ValueKey.of("diana.creatures_per_hour", Double.class));
        last = output(ValueKey.of("diana.last_creature", String.class));
        card = output(CARD);
        for (RareKind kind : RareKind.values())
            if (kind != RareKind.OTHER_RARE)
                streaks.put(kind.value, output(ValueKey.of("diana.since_" + kind.value, Long.class)));

        context.own(this::stop);
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.PROFILE, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> reload()));
        for (var key : List.of(SkyblockValues.ISLAND, RITUAL, SPADE, GRIFFIN, PET, RARITY))
            context.own(values.observe(key, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> {
            if (values.get(SPADE).isEmpty() && holdsSpade(values) != spade) refresh();
        }));
        for (var setting : List.of(HUD, HUD_ALWAYS, ROWS, PERCENT, SINCE_TIME, WARN_FACTOR, GATE, STREAK_LINE, SOUND))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(settings.onChange(SCOPE, ignored -> {
            page = 0;
            refresh();
        }));
        context.own(settings.onChange(DianaRare.EXTRA_NAMES, ignored -> reload()));
        reload();
    }

    private void reload() {
        page = 0;
        counted = null;
        recent.clear();
        catalog = new CreatureCatalog(RareKind.extras(settings.get(DianaRare.EXTRA_NAMES)));
        tracker.label("learned").ifPresent(names -> names.lines().forEach(catalog::resolve));
        book = new StreakBook(new StreakBook.Store() {
            public long total(String key) { return Math.round(tracker.total(key)); }
            public long session(String key) { return Math.round(tracker.session(key)); }
            public void add(String key, long amount) { tracker.add(key, amount); }
            public void replace(String key, long amount) { tracker.replace(key, amount); }
            public Optional<String> label(String key) { return tracker.label(key); }
            public void setLabel(String key, String value) { tracker.setLabel(key, value); }
        }, catalog);
        refresh();
    }

    private Optional<String> griffin() {
        if (!settings.get(GATE)) return Optional.empty();
        return values.get(GRIFFIN).or(() -> values.get(PET)
                .filter(name -> RarePatterns.GRIFFIN.compiled().matcher(name).matches())
                .flatMap(ignored -> values.get(RARITY)));
    }

    private void dig(TextMatch match) {
        long now = clock.millis();
        recent.values().removeIf(time -> now < time || now - time >= 200);
        if (recent.putIfAbsent(match.text(), now) != null) return;
        Species species = catalog.resolve(match.group("name"));
        // Keep added names discoverable even after they leave the extra rares list.
        if (!catalog.bundled(species) && tracker.total("creature." + species.key()) == 0)
            tracker.setLabel("learned", tracker.label("learned").map(s -> s + "\n").orElse("") + species.name());
        var result = book.dug(species, griffin(), now);
        counted = null;
        tracker.setLabel("last", species.key());
        tracker.setLabel("dug_at", Long.toString(now));
        refresh();
        var triggers = context.service(Triggers.class);
        triggers.fire(DUG, Map.of("species", species.key(), "name", species.name(), "rare", species.rare(),
                "session", result.session(), "term", result.term(), "profile", result.profile()));
        if (!species.rare()) return;
        triggers.fire(STREAK, Map.of("kind", species.kind().value, "since", result.since(),
                "seconds", result.seconds(), "back_to_back", result.backToBack(),
                "average", result.average(), "partial", result.partial()));
        var alerts = context.service(Alerts.class);
        if (settings.get(STREAK_LINE)) {
            String suffix = result.partial() ? " (since counting began)"
                    : result.seconds() < 0 ? "" : " · " + elapsed(result.seconds());
            alerts.asked(species.name() + (result.backToBack() ? " back to back!"
                    : " after " + result.since() + (result.since() == 1 ? " mob" : " mobs") + suffix), 3);
        }
        if (result.backToBack() && settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    /**
     * A cocooned creature hatches as another one of its kind. Only the species you dug last counts:
     * without that check a creature someone else dug, or a plain mob, would join your list.
     */
    private void cocooned(TextMatch match) {
        if (!settings.get(COCOONS)) return;
        long now = clock.millis();
        long age = book.seconds("dug_at", now);
        if (age < 0 || age >= OWN_SECONDS) return;
        Species species = catalog.resolve(match.group("name"));
        if (!tracker.label("last").filter(species.key()::equals).isPresent()) return;
        book.hatched(species, now);
        counted = null;
        tracker.setLabel("dug_at", Long.toString(now));
        refresh();
        context.service(Triggers.class).fire(HATCHED, Map.of("species", species.key(), "name", species.name(),
                "rare", species.rare(), "session", book.cocoons("session", now), "term", book.cocoons("term", now),
                "profile", book.cocoons("profile", now)));
    }

    private void stop() {
        if (chat != null) chat.close();
        if (cocoonChat != null) cocoonChat.close();
        chat = cocoonChat = null;
        recent.clear();
        hide();
    }

    private void hide() {
        page = 0;
        if (timer != null) timer.close();
        if (widget != null) widget.close();
        timer = widget = null;
    }

    private void refresh() {
        if (!values.get(SkyblockValues.ISLAND).filter("hub"::equals).isPresent()
                || !values.get(RITUAL).orElse(true)) {
            stop();
            for (var output : List.of(session, term, profile, cocoons, rate, last, card)) output.set(null);
            streaks.values().forEach(output -> output.set(null));
            return;
        }
        if (chat == null) {
            var patterns = context.service(ChatPatterns.class);
            chat = patterns.on(context.featureId(), RarePatterns.DUG, this::dig);
            cocoonChat = patterns.on(context.featureId(), TimePatterns.CAUGHT, this::cocooned);
        }
        long now = clock.millis();
        long current = Math.round(tracker.session("all"));
        long election = Math.round(tracker.total(StreakBook.term(now) + "all"));
        long lifetime = Math.round(tracker.total("all"));
        double hourly = tracker.perHour("all");
        session.set(current);
        term.set(election);
        profile.set(lifetime);
        long hatchedNow = book.cocoons("session", now);
        cocoons.set(hatchedNow == 0 ? null : hatchedNow);
        rate.set(hourly);
        last.set(tracker.label("last").orElse(null));
        streaks.forEach((key, output) -> output.set(Math.round(tracker.total("since." + key))));

        long age = book.seconds("dug_at", now);
        spade = holdsSpade(values);
        if (!settings.get(HUD) || !(settings.get(HUD_ALWAYS) || spade
                || age >= 0 && age < 600)) {
            hide();
            card.set(null);
            return;
        }
        String scope = settings.get(SCOPE);
        long total = switch (scope) {
            case "session" -> current;
            case "term" -> election;
            default -> lifetime;
        };
        card.set(snapshot(scope, total, hourly, now));
        // The immutable value includes row order and scope, so even layout changes can reuse the widget.
        if (widget == null) {
            widget = context.service(Hud.class).add(HudWidget.builder("world.diana_mobs").hiddenByDefault()
                    .name("Diana mob counter").happening(reader -> true)
                    .onClick(() -> values.get(CARD).ifPresent(data -> page = (page + 1) % data.pages()))
                    .content(reader -> reader.get(CARD).map(data -> data.render(page)).orElse(Element.EMPTY))
                    .preview(CARD, new Card("This event", List.of(new Row("Total", "182 · 96/h", Tone.NEUTRAL),
                            new Row("Gaia Construct", "91 · 50%", Tone.NEUTRAL),
                            new Row("Since Sphinx", "143 mobs · 1h 12m · avg 65 · dry", Tone.WARNING)))).build());
            timer = context.scheduler().every(20, this::refresh);
        }
    }

    private record Row(String label, String value, Tone tone) {}
    private record Card(String scope, List<Row> rows) {
        // The shared renderer folds longer cards even while hovered. Leave one line for the header.
        private static final int SIZE = Ui.MAX_ROWS - 1;

        int pages() { return Math.ceilDiv(rows.size(), SIZE); }

        Element render(int page) {
            int index = page % pages();
            int start = index * SIZE;
            String chip = pages() == 1 ? scope : scope + " " + (index + 1) + "/" + pages();
            return Ui.card(Ui.header("Diana mobs", Ui.chip(chip, Tone.ACCENT)),
                    rows.subList(start, Math.min(start + SIZE, rows.size())).stream()
                            .map(row -> Ui.row(row.label, row.value, row.tone)).toList());
        }
    }

    private record Count(String name, long amount) {}

    /** What the count rows depend on besides new digs, which start them over. A session reset shows in the total. */
    private record Counted(String scope, String term, long total, long rows, boolean percent) {}
    private Counted counted;
    private List<Row> counts = List.of();

    private List<Row> counts(String scope, long total, long now) {
        var next = new Counted(scope, StreakBook.term(now), total, settings.get(ROWS), settings.get(PERCENT));
        if (next.equals(counted)) return counts;
        var rows = new ArrayList<Row>();
        boolean session = scope.equals("session");
        String prefix = scope.equals("term") ? next.term() : "creature.";
        var found = new ArrayList<Count>();
        for (Species species : catalog.all()) {
            long amount = book.count(species, session, prefix);
            if (amount > 0) found.add(new Count(species.name(), amount));
        }
        found.stream().sorted(Comparator.comparingLong(Count::amount).reversed()
                        .thenComparing(Count::name)).limit(settings.get(ROWS)).forEach(c -> {
                    String share = settings.get(PERCENT) && total > 0
                            ? " · " + percent(c.amount, total) : "";
                    rows.add(new Row(c.name, c.amount + share, Tone.NEUTRAL));
                });
        counted = next;
        return counts = rows;
    }

    /** One decimal. Every dig makes all rows again, so without a format string. */
    static String percent(long amount, long total) {
        long tenths = Math.round(1000.0 * amount / total);
        return tenths / 10 + "." + tenths % 10 + "%";
    }

    private Card snapshot(String scope, long total, double hourly, long now) {
        var rows = new ArrayList<Row>();
        rows.add(new Row("Total", total + Ui.perHour(Math.round(hourly), Long.toString(Math.round(hourly))), Tone.NEUTRAL));
        rows.addAll(counts(scope, total, now));
        long hatched = book.cocoons(scope, now);
        if (hatched > 0) rows.add(new Row("From cocoons", Long.toString(hatched), Tone.NEUTRAL));
        Optional<String> pet = griffin();
        for (Species rare : catalog.rares()) {
            if (!rare.eligible(pet)) continue;
            String key = rare.key();
            long since = Math.round(tracker.total("since." + key));
            long seconds = book.seconds("last." + key, now);
            boolean partial = seconds < 0;
            if (partial) seconds = book.seconds("start." + key, now);
            String text = since + (since == 1 ? " mob" : " mobs");
            if (settings.get(SINCE_TIME) && seconds >= 0) text += " · " + elapsed(seconds);
            if (partial && seconds >= 0) text += " (since counting began)";
            double average = book.average(key);
            if (tracker.total("found." + key) >= 2) text += " · avg " + Math.round(average);
            double factor = settings.get(WARN_FACTOR);
            boolean warn = factor > 0 && average >= 0 && since > factor * average;
            if (warn) text += " · dry";
            rows.add(new Row("Since " + rare.name(), text, warn ? Tone.WARNING : Tone.NEUTRAL));
        }
        return new Card(switch (scope) {
            case "session" -> "This session";
            case "term" -> "This event";
            default -> "All time";
        }, List.copyOf(rows));
    }

    private static String elapsed(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }
}
