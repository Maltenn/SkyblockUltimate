package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.*;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_history")
public final class DianaHistory implements Feature, ModCommands.Command {
    private static final String ID = "world.diana_history";
    private static final List<String> WORDS = List.of("profit", "rate", "burrow", "creatures", "chimeras", "copy", "close");
    public static final Setting<String> METRIC = Setting.choice(ID + ".metric", "profit",
            "profit", "rate", "burrow", "creatures", "chimeras");
    private static final String HIDDEN = "history_hidden";
    public static final Setting<String> PRICES = Setting.choice(ID + ".prices", "today", "today", "then");
    public static final Setting<Long> EVENTS = Setting.wholeNumber(ID + ".events", 12, 3, 20);
    public static final Setting<Long> SECONDS = Setting.wholeNumber(ID + ".seconds", 60, 10, 600);
    public static final Setting<Long> MINUTES = Setting.wholeNumber(ID + ".min_minutes", 10, 0, 120);
    static final ValueKey<DianaHistoryCard> CARD = ValueKey.of("diana.history_card", DianaHistoryCard.class);

    private record Output(ValueKey<Long> key, ValuePublisher<Long> publisher) {}
    private final Map<String, Output> outputs = new HashMap<>();
    private FeatureContext context;
    private ValuePublisher<DianaHistoryCard> card;
    private Values values;
    private Settings settings;
    private Prices prices;
    private InstantSource clock;
    private DianaArchive.Reader reader;
    private DianaArchive archive;
    private Subscription timer;
    private int current, selected;
    private long remaining;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        card = context.own(values.publish(CARD));
        for (String key : List.of("events", "best_profit", "best_year", "average_profit",
                "average_per_hour", "last_profit", "last_per_hour")) {
            var number = ValueKey.of("diana.history_" + key, Long.class);
            outputs.put(key, new Output(number, context.own(values.publish(number))));
        }
        context.own(context.service(Hud.class).add(HudWidget.builder(ID)
                .name("Diana history").placement(Placement.below(Id.of("world.diana_loot"), 4))
                .activity(CARD).happening(r -> r.get(CARD).isPresent())
                .onClick(this::older)
                .content(r -> r.get(CARD).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, DianaHistoryCard.preview()).build()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "diana", this));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            close();
            rebuild();
        }));
        context.on(PricesUpdated.class, ignored -> rebuild());
        for (var setting : List.of(DianaLoot.CROWN, METRIC, PRICES, EVENTS, MINUTES, SECONDS))
            context.own(settings.onChange(setting, ignored -> {
                if (setting == SECONDS) remaining = settings.get(SECONDS);
                rebuild();
            }));
        rebuild();
    }

    private void publish(String key, OptionalLong value) {
        Long next = value.isPresent() ? value.getAsLong() : null;
        var output = outputs.get(key);
        if (Objects.equals(values.get(output.key).orElse(null), next)) return;
        if (next == null) output.publisher.clear();
        else output.publisher.set(next);
    }

    private void rebuild() {
        var trackers = context.service(Trackers.class);
        var mobs = trackers.tracker(DianaCreatures.TRACKER);
        reader = new DianaArchive.Reader(trackers.tracker(DianaLoot.TRACKER)::label,
                key -> Math.round(mobs.total(key)), prices::worthOf, DianaLoot.crownCounts(settings, prices), hidden());
        var now = clock.instant();
        current = MythTerm.termYear(now);
        archive = reader.read(now, settings.get(PRICES).equals("then"), settings.get(MINUTES));
        var best = archive.best("profit");
        var last = archive.finished().findFirst();
        long count = archive.finished().count();
        publish("events", count == 0 ? OptionalLong.empty() : OptionalLong.of(count));
        publish("best_profit", best.map(e -> archive.value(e, "profit")).orElseGet(OptionalLong::empty));
        publish("best_year", best.map(e -> OptionalLong.of(e.year())).orElseGet(OptionalLong::empty));
        publish("average_profit", archive.average("profit"));
        publish("average_per_hour", archive.average("rate"));
        publish("last_profit", last.map(e -> archive.value(e, "profit")).orElseGet(OptionalLong::empty));
        publish("last_per_hour", last.map(e -> archive.value(e, "rate")).orElseGet(OptionalLong::empty));
        if (timer != null) display();
    }

    private void tick() {
        if (--remaining == 0) {
            close();
            return;
        }
        if (current != MythTerm.termYear(clock.instant())) {
            rebuild();
            return;
        }
        var running = reader.event(current, true);
        var old = archive.events().getFirst();
        if (running.equals(Optional.of(old).filter(DianaEvent::running))) return;
        var events = new ArrayList<>(archive.events());
        if (old.running()) events.removeFirst();
        running.ifPresent(events::addFirst);
        archive = new DianaArchive(List.copyOf(events), archive.historical(), archive.minimumMillis());
        display();
    }

    private DianaEvent chosen() {
        return archive.events().stream().filter(e -> e.year() == selected).findFirst()
                .orElse(archive.events().getFirst());
    }

    private DianaHistoryCard view() {
        return new DianaHistoryCard(archive, chosen(), settings.get(METRIC),
                settings.get(EVENTS).intValue(), prices.valuation());
    }

    private void display() {
        if (archive.events().isEmpty()) {
            close();
            return;
        }
        var next = view();
        selected = next.chosen().year();
        if (!next.equals(values.get(CARD).orElse(null))) card.set(next);
    }

    private void open(int year) {
        selected = year;
        remaining = settings.get(SECONDS);
        if (timer != null) timer.close();
        timer = context.scheduler().every(20, this::tick);
        display();
    }

    private void older() {
        if (timer == null) return;
        var events = archive.events();
        open(events.get((events.indexOf(chosen()) + 1) % events.size()).year());
    }

    private void close() {
        if (timer != null) timer.close();
        timer = null;
        selected = 0;
        card.clear();
    }

    private Set<Integer> hidden() {
        String saved = context.service(Trackers.class).tracker(DianaLoot.TRACKER).label(HIDDEN).orElse("");
        if (saved.isEmpty()) return Set.of();
        var years = new TreeSet<Integer>();
        for (String year : saved.split(","))
            if (year.matches("\\d{1,7}")) years.add(Integer.parseInt(year));
        return years;
    }

    /** Nothing is deleted: a year left out can come back. */
    private String leaveOut(String year, boolean hide) {
        if (!year.matches("[1-9]\\d{0,6}")) throw new IllegalArgumentException("Add a year, as in /sbu diana hide 421");
        var years = new TreeSet<>(hidden());
        if (hide) {
            rebuild();
            if (archive.events().stream().noneMatch(e -> year.equals(Integer.toString(e.year()))))
                return "No Diana event saved for year " + year;
            years.add(Integer.parseInt(year));
        } else if (!years.remove(Integer.parseInt(year))) return "Year " + year + " is not hidden";
        var tracker = context.service(Trackers.class).tracker(DianaLoot.TRACKER);
        if (years.isEmpty()) tracker.removeLabel(HIDDEN);
        else tracker.setLabel(HIDDEN, String.join(",", years.stream().map(String::valueOf).toList()));
        rebuild();
        return hide ? "Diana " + year + " is left out · /sbu diana show " + year : "Diana " + year + " counts again";
    }

    @Override
    public String run(String input) {
        String word = input.toLowerCase(Locale.ROOT);
        if (word.startsWith("hide")) return leaveOut(word.substring(4).strip(), true);
        if (word.startsWith("show")) return leaveOut(word.substring(4).strip(), false);
        if (word.equals("close") || word.isEmpty() && timer != null) {
            close();
            return "Closed";
        }
        int year = 0;
        if (!word.isEmpty() && !WORDS.contains(word)) {
            try {
                year = Integer.parseUnsignedInt(word);
                if (year <= 0) throw new NumberFormatException();
            } catch (NumberFormatException invalid) {
                throw new IllegalArgumentException("No Diana event called \"" + input + "\". Try /sbu diana, /sbu diana profit or a year");
            }
        }
        rebuild();
        if (archive.events().isEmpty()) return "No Diana events saved yet. The first dig starts one";
        if (word.equals("copy")) {
            return context.service(ClipboardText.class).write(view().summary())
                    ? "Copied Diana " + chosen().year() : "Could not copy, try again";
        }
        if (year != 0) {
            int requested = year;
            if (archive.events().stream().noneMatch(e -> e.year() == requested))
                return "No Diana event saved for year " + year + ". Saved: " + String.join(", ", archive.events().stream()
                        .limit(5).map(e -> Integer.toString(e.year())).toList());
        } else if (!word.isEmpty()) settings.set(METRIC, word);
        open(year == 0 ? chosen().year() : year);
        return "Diana " + selected + " · " + switch (settings.get(METRIC)) {
            case "rate" -> "profit per hour";
            case "burrow" -> "profit per burrow";
            case "creatures" -> "mobs dug up";
            default -> "profit";
        };
    }

    @Override
    public List<String> suggest(String typed) {
        var options = new ArrayList<>(WORDS);
        if (current > 0 && archive.events().stream().noneMatch(DianaEvent::running)
                && reader.event(current, true).isPresent()) options.add(Integer.toString(current));
        for (var event : archive.events()) {
            options.add(Integer.toString(event.year()));
            options.add("hide " + event.year());
        }
        for (int year : hidden()) options.add("show " + year);
        return options;
    }
}
