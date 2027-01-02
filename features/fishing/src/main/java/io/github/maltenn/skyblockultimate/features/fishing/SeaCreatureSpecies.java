package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Profile collection and session breakdown for sea creature catches on any island. */
@RegisterFeature(id = "fishing.species")
public final class SeaCreatureSpecies implements Feature {
    public static final Id TRACKER = Id.of("sea_creature_species");
    public static final Setting<Long> ROWS = Setting.wholeNumber("fishing.species.rows", 2, 1, 8);
    public static final Setting<Boolean> COUNT_DOUBLE = Setting.toggle("fishing.species.count_double", true);
    public static final Setting<Boolean> FIRST_ALERT = Setting.toggle("fishing.species.first_alert", false);
    public static final ValueKey<Long> TOTAL = ValueKey.of("fishing.species_total", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("fishing.species_per_hour", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("fishing.species_last", String.class);
    public static final ValueKey<String> LAST_CATEGORY = ValueKey.of("fishing.species_last_category", String.class);
    public static final ValueKey<Long> LAST_TOTAL = ValueKey.of("fishing.species_last_total", Long.class);
    public static final ValueKey<Long> LAST_PER_HOUR = ValueKey.of("fishing.species_last_per_hour", Long.class);
    public static final ValueKey<String> TOP = ValueKey.of("fishing.species_top", String.class);
    /** For the details of the card: how many of each and their share of the catches in that area. */
    static final ValueKey<Shares> SHARES = ValueKey.of("fishing.species_shares", Shares.class);
    public static final ValueKey<String> CATEGORIES = ValueKey.of("fishing.species_categories", String.class);
    public static final ValueKey<Long> SEEN = ValueKey.of("fishing.species_seen", Long.class);
    public static final ValueKey<Long> KNOWN = ValueKey.of("fishing.species_known", Long.class);
    public static final ValueKey<Long> DOUBLE_HOOKS = ValueKey.of("fishing.species_double_hooks", Long.class);
    public static final ValueKey<Long> COCOONED_COUNT = ValueKey.of("fishing.species_cocooned", Long.class);
    public static final ValueKey<String> DROUGHT = ValueKey.of("fishing.species_drought", String.class);

    /** Source: no reference; UNVERIFIED (reported wording, not read by any reference mod; playtest step fishing.compact_catch) */
    static final TextPattern DOUBLE_HOOK_ALT = TextPattern.anchored("chat.fishing.double_hook_alt",
            "Double Hook!", "(?:Woah|Whoa)! A Double Hook!", "Woah! A Double Hook!");

    /** Source: SkyHanni SeaCreatureManager.kt, Skyblocker SeaCreatureTracker.java; OBSERVED */
    static final TextPattern DOUBLE_HOOK = TextPattern.anchored("chat.fishing.double_hook", "Double Hook!",
            "(?:It's a )?Double Hook!(?: (?:Wow|Nice|Yay|Woohoo|Woot woot)!)?",
            "Double Hook!", "It's a Double Hook!", "Double Hook! Nice!",
            "It's a Double Hook! Woot woot!", "Double Hook! Woot woot!");
    /**
     * Source: Feesh SeaCreatures.kt (exact unformatted line), Skyblocker SeaCreature.java, SkyHanni-REPO
     * SeaCreatures (copied in Skysoft sea_creature_catches.json); OBSERVED for one line of every species but
     * Sea Emperor. The alternates in data/fishing/sea_creatures.csv that no reference has (a second Night Squid,
     * Frozen Steve, Frosty, Werewolf, Trash Gobbler and Banshee line, case and full-stop variants, both Sea
     * Emperor lines) are no reference; UNVERIFIED (playtest step fishing.compact_catch)
     */
    static final Map<Species, TextPattern> PATTERNS = SeaCreatureCatalog.all().stream()
            .collect(Collectors.toUnmodifiableMap(Function.identity(), SeaCreatureSpecies::pattern));
    /** Nine features listen to every species: they hand in this one list. */
    static final List<TextPattern> LINES = List.copyOf(PATTERNS.values());
    private static final Map<Id, Species> BY_LINE = PATTERNS.entrySet().stream()
            .collect(Collectors.toUnmodifiableMap(entry -> entry.getValue().key(), Map.Entry::getKey));

    static Species species(TextMatch line) {
        return BY_LINE.get(line.pattern().key());
    }

    private final SpeciesCounter counter = new SpeciesCounter();
    private Tracker tracker;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private InstantSource clock;
    private Species recent;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> perHour;
    private ValuePublisher<String> last;
    private ValuePublisher<String> lastCategory;
    private ValuePublisher<Long> lastTotal;
    private ValuePublisher<Long> lastPerHour;
    private ValuePublisher<String> top;
    private ValuePublisher<Shares> shares;
    private ValuePublisher<String> categories;
    private ValuePublisher<Long> seen;
    private ValuePublisher<Long> known;
    private ValuePublisher<Long> doubleHooks;
    private ValuePublisher<Long> cocooned;
    private ValuePublisher<String> drought;

    /**
     * Your own weapon turned the creature into a cocoon, a second body hatches from it.
     * Source: Feesh SeaCreaturesCocoonPublisher.kt, SkyHanni CocoonAPI.kt, SBO; OBSERVED
     */
    static final TextPattern COCOONED = TextPattern.anchored("chat.fishing.cocooned", "You cocooned",
            "CAUGHT! You cocooned an? (?<name>.{2,40})!",
            "CAUGHT! You cocooned a Lord Jawbus!", "CAUGHT! You cocooned an Alligator!");

    private static TextPattern pattern(Species species) {
        return pattern("chat.fishing.species.", species);
    }

    static TextPattern pattern(String prefix, Species species) {
        List<String> messages = species.messages();
        String regex = messages.stream().map(Pattern::quote).collect(Collectors.joining("|"));
        List<String> examples = new ArrayList<>(messages);
        examples.add("Double Hook! " + messages.getFirst());
        return TextPattern.anchored(prefix + species.key(), anchor(messages),
                "(?<double>Double Hook! )?(?:" + regex + ")", examples.toArray(String[]::new));
    }

    // Alternates sometimes share only a name or a fragment of a sentence.
    private static String anchor(List<String> messages) {
        String first = messages.getFirst();
        for (int size = first.length(); size > 0; size--) {
            for (int start = 0; start + size <= first.length(); start++) {
                String part = first.substring(start, start + size);
                if (!part.isBlank() && messages.stream().allMatch(m -> m.contains(part))) return part;
            }
        }
        throw new IllegalArgumentException("No common anchor for " + messages);
    }

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        total = context.own(values.publish(TOTAL));
        perHour = context.own(values.publish(PER_HOUR));
        last = context.own(values.publish(LAST));
        lastCategory = context.own(values.publish(LAST_CATEGORY));
        lastTotal = context.own(values.publish(LAST_TOTAL));
        lastPerHour = context.own(values.publish(LAST_PER_HOUR));
        top = context.own(values.publish(TOP));
        shares = context.own(values.publish(SHARES));
        categories = context.own(values.publish(CATEGORIES));
        seen = context.own(values.publish(SEEN));
        known = context.own(values.publish(KNOWN));
        doubleHooks = context.own(values.publish(DOUBLE_HOOKS));
        cocooned = context.own(values.publish(COCOONED_COUNT));
        drought = context.own(values.publish(DROUGHT));
        known.set((long) SeaCreatureCatalog.all().size());
        settings.get(FIRST_ALERT);
        settings.get(COUNT_DOUBLE);
        listen(context, counter, clock, this::caught);
        cocoons(context, species -> {
            tracker.add("cocooned", 1);
            publish();
            triggers.fire(Id.of("fishing.creature_cocooned"), Map.of("species", species.key(),
                    "name", species.name(), "rarity", species.rarity()));
        });
        context.own(settings.onChange(ROWS, ignored -> publish()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            counter.cancel();
            publish();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            counter.cancel();
            if (recent == null) publish();
        }));
        context.own(values.observe(SkyblockValues.BOBBER_LIQUID, ignored -> {
            if (recent == null) publish();
        }));
        context.own(tracker.onReset(this::publish));
        // Only refresh rates between catches.
        context.scheduler().every(20, () -> {
            if (tracker.session("total") != values.get(TOTAL).orElse(0L)) publish();
            else if (recent != null) rates();
        });
        publish();
        context.own(context.service(Hud.class).add(widget()));
    }

    // Each subscriber owns its pairing state. The dispatcher shares the actual match by key.
    static void listen(FeatureContext context, SpeciesCounter counter, InstantSource clock,
            BiConsumer<Species, Boolean> caught) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        pair(context, counter, clock);
        context.own(chat.onAny(context.featureId(), LINES,
                match -> caught.accept(species(match), match.group("double") != null)));
    }

    static void cocoons(FeatureContext context, Consumer<Species> cocooned) {
        context.own(context.service(ChatPatterns.class).on(context.featureId(), COCOONED,
                match -> SeaCreatureCatalog.byName(match.group("name")).ifPresent(cocooned)));
    }

    static void pair(FeatureContext context, SpeciesCounter counter, InstantSource clock) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DOUBLE_HOOK, m -> counter.arm(clock.instant())));
        context.own(chat.on(context.featureId(), DOUBLE_HOOK_ALT, m -> counter.arm(clock.instant())));
        context.own(chat.on(context.featureId(), FishingTracker.TROPHY, m -> counter.cancel()));
        context.own(chat.on(context.featureId(), FishingPatterns.CATCH, m -> {
            // "You caught a Sea Walker." also matches the generic loot pattern.
            if (SeaCreatureCatalog.catchName(m.text()).isEmpty()) counter.cancel();
        }));
    }

    private void caught(Species species, boolean inline) {
        int count = counter.count(clock.instant(), inline, settings.get(COUNT_DOUBLE));
        boolean first = tracker.total(species.counter()) == 0;
        // A position for ordinary species avoids updating every common counter on every catch.
        String position = "position." + species.key();
        long since = first ? -1 : Math.round(species.rare() ? tracker.total(species.since())
                : tracker.total("total") - tracker.total(position));
        tracker.add(species.counter(), count);
        tracker.add("category." + species.category(), count);
        tracker.add("total", count);
        if (count == 2) tracker.add("double_hooks", 1);
        for (Species other : SeaCreatureCatalog.all()) {
            if (other.rare()) tracker.add(other.since(), count);
        }
        if (species.rare()) tracker.replace(species.since(), 0);
        else tracker.replace(position, tracker.total("total"));
        tracker.setLabel("last", species.key());
        publish();

        triggers.fire(Id.of("fishing.species_caught"), Map.of("species", species.key(), "name", species.name(),
                "category", species.category(), "rarity", species.rarity(), "count", count, "first", first, "since", since));
        if (first) {
            triggers.fire(Id.of("fishing.species_first"), Map.of("species", species.key(),
                    "name", species.name(), "category", species.category()));
            if (settings.get(FIRST_ALERT) && !species.rare()) {
                alerts.asked("minecraft:prismarine_crystals", "New: " + species.name(), 3);
                alerts.sound(Alerts.Sound.LEVEL_UP);
            }
        }
    }

    private void rates() {
        perHour.set(Math.round(tracker.perHour("total")));
        lastPerHour.set(Math.round(tracker.perHour(recent.counter())));
    }

    private void publish() {
        long session = Math.round(tracker.session("total"));
        total.set(session);
        cocooned.set(Math.round(tracker.session("cocooned")));
        doubleHooks.set(Math.round(tracker.session("double_hooks")));
        long caught = 0;
        for (Species species : SeaCreatureCatalog.all()) {
            if (tracker.total(species.counter()) > 0) caught++;
        }
        seen.set(caught);
        recent = session == 0 ? null : tracker.label("last").flatMap(SeaCreatureCatalog::byKey).orElse(null);
        String category = "";
        if (recent == null) {
            last.clear();
            lastCategory.clear();
            lastTotal.clear();
            lastPerHour.clear();
            perHour.set(0L);
            if (values.get(SkyblockValues.ISLAND).orElse("").equals("crimson_isle")
                    && values.get(SkyblockValues.BOBBER_LIQUID).orElse("").equals("lava")) {
                category = "crimson";
            }
        } else {
            last.set(recent.name());
            lastCategory.set(recent.category());
            lastTotal.set(Math.round(tracker.total(recent.counter())));
            rates();
            category = recent.category();
        }
        breakdown(category);
    }

    record Shares(List<Share> rows) {}

    record Share(String name, long count, long percent) {}

    private record Entry(String name, long count) {
        String display() {
            return name + " " + count;
        }
    }

    private static List<Entry> first(List<Entry> entries, long limit) {
        return entries.stream().sorted(Comparator.comparingLong(Entry::count).reversed().thenComparing(Entry::name))
                .limit(limit).toList();
    }

    private static String ranked(List<Entry> entries, long limit) {
        return first(entries, limit).stream().map(Entry::display).collect(Collectors.joining(" · "));
    }

    private void breakdown(String category) {
        List<Entry> areas = new ArrayList<>();
        for (String id : SeaCreatureCatalog.categories()) {
            long count = Math.round(tracker.session("category." + id));
            if (count > 0) areas.add(new Entry(Character.toUpperCase(id.charAt(0)) + id.substring(1), count));
        }
        if (areas.isEmpty()) categories.clear();
        else categories.set(ranked(areas, areas.size()));
        List<Entry> leaders = new ArrayList<>();
        Entry longest = null;
        for (Species species : SeaCreatureCatalog.all()) {
            if (!species.category().equals(category)) continue;
            long count = Math.round(tracker.session(species.counter()));
            if (count > 0) leaders.add(new Entry(species.name(), count));
            if (species.rare() && tracker.total(species.counter()) > 0) {
                long gap = Math.round(tracker.total(species.since()));
                if (longest == null || gap > longest.count()) longest = new Entry(species.name(), gap);
            }
        }
        if (leaders.isEmpty()) {
            top.clear();
            shares.clear();
        } else {
            long all = leaders.stream().mapToLong(Entry::count).sum();
            top.set(ranked(leaders, settings.get(ROWS)));
            shares.set(new Shares(first(leaders, settings.get(ROWS)).stream()
                    .map(e -> new Share(e.name(), e.count(), Math.round(100.0 * e.count() / all))).toList()));
        }
        if (longest == null) drought.clear();
        else drought.set(longest.display());
    }

    private static HudWidget widget() {
        return HudWidget.builder("fishing.species").hiddenByDefault().name("hud.fishing.species")
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.tracker")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .content(SeaCreatureSpecies::content)
                .activity(FishingTracker.ACTIVE, TOTAL, DOUBLE_HOOKS)
                .preview(FishingTracker.ACTIVE, true)
                .preview(TOTAL, 77L).preview(SEEN, 31L).preview(KNOWN, (long) SeaCreatureCatalog.all().size())
                .preview(TOP, "Squid 42 · Night Squid 12")
                .preview(CATEGORIES, "Water 63 · Crimson 14").preview(DROUGHT, "Water Hydra 412")
                .preview(DOUBLE_HOOKS, 4L).preview(LAST, "Night Squid").preview(LAST_TOTAL, 37L)
                .build();
    }

    static Element content(ValueReader values) {
        if (!values.get(FishingTracker.ACTIVE).orElse(false) || values.get(TOTAL).orElse(0L) == 0) {
            return Element.EMPTY;
        }
        List<Element> rows = new ArrayList<>();
        var shares = values.get(HudWidget.EXPANDED).orElse(false) ? values.get(SHARES).orElse(null) : null;
        if (shares == null) rows.add(Ui.row("Most caught", values.get(TOP).orElse("")));
        else for (Share each : shares.rows()) rows.add(Ui.columns(each.name(), Ui.value(Long.toString(each.count())), Ui.value(each.percent() + "%")));
        rows.addAll(Ui.rowLines("Caught by area", values.get(CATEGORIES).orElse(""), Tone.NEUTRAL));
        values.get(DROUGHT).ifPresent(text -> {
            long gap = Long.parseLong(text.substring(text.lastIndexOf(' ') + 1));
            rows.add(Ui.row("Longest without", text + " " + Plural.of(gap, "catch", "catches")));
        });
        values.get(DOUBLE_HOOKS).filter(n -> n > 0).ifPresent(n -> {
            // A Double Hook is one catch that counts twice in the total.
            long catches = values.get(TOTAL).orElse(0L) - n;
            rows.add(Ui.row("Double Hooks", n + (catches >= n ? " · " + Math.round(100.0 * n / catches) + "%" : "")));
        });
        values.get(COCOONED_COUNT).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Cocooned", n.toString())));
        values.get(LAST).ifPresent(name -> rows.add(Ui.row("Last", name + " · " + values.get(LAST_TOTAL).orElse(0L) + " caught")));
        return Ui.card(Ui.header("Sea Creatures", Ui.value(values.get(SEEN).orElse(0L) + "/" + values.get(KNOWN).orElse(0L) + " found")), rows);
    }
}
