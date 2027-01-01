package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyFinderLines;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.dungeons.RunLogBook.Run;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.StringJoiner;

/** The last finished Catacombs runs of this profile, one line each, with {@code /sbu runs}. Kept on this PC only. */
@RegisterFeature(id = "dungeons.run_log")
public final class RunLog implements Feature {
    public static final Setting<Boolean> TOGETHER = Setting.toggle("dungeons.run_log.together", true);
    private static final String LABEL = "runs", FORGET = "forget";
    private static final int MATES = 4, GREY = 0xAAAAAA;
    private static final int SHOWN = 10;
    /** Within this time a second line is about the same run. */
    private static final long SAME_RUN_MILLIS = 60_000;
    /** Someone who joins later than this may have missed a death. */
    private static final long FROM_THE_START = 60;

    /** What only the running dungeon tells. It waits out a disconnect. */
    private static final class Live {
        private boolean seen, partial;
        private int deaths;
        private String cls = "";
    }

    private static final KeptRun<Live> RUN = new KeptRun<>();
    private final RunClock clock = new RunClock();
    private Live live = new Live();
    private RunLogBook book = new RunLogBook();
    private Values values;
    private InstantSource time;
    private Tracker tracker;
    private Alerts alerts;
    private String profile;
    private SkyblockState state;
    private Party party;
    private Settings settings;
    private PlayedBefore before;
    private RunHistory.Books history;
    private RankedPages pages;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        pages = context.service(RankedPages.class);
        history = RunHistory.join(context);
        history.dungeon = book;
        history.revision++;
        context.own(() -> {
            history.dungeon = null;
            history.revision++;
        });
        time = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        state = context.service(SkyblockState.class);
        party = context.service(Party.class);
        settings = context.service(Settings.class);
        PlayedBefore.ACTIVE.join(context);
        before = PlayedBefore.ACTIVE.running(values).orElseThrow();
        context.own(settings.onChange(TOGETHER, ignored -> publish()));
        context.own(context.service(ChatFilter.class).add(context.featureId(), this::joined));
        var chat = context.service(ChatPatterns.class);
        var triggers = context.service(Triggers.class);
        RUN.open(context);
        context.on(SidebarChanged.class, e -> sidebar(DungeonText.lines(e.sidebar())));
        sidebar(DungeonText.lines(state.sidebar()));
        context.own(values.observe(Teammates.MY_CLASS, cls -> cls.ifPresent(this::playing)));
        context.own(chat.on(context.featureId(), DungeonCallouts.DEATH, m -> {
            if (m.group("text").strip().startsWith("You ")) live.deaths++;
        }));
        context.own(triggers.listen(Id.of("dungeon.run_finished"), this::finished));
        context.own(triggers.listen(DungeonStats.BOSS_DEFEATED, fields -> beaten()));
        // Also heard here: after a disconnect nobody else remembers that the score line came first.
        context.own(chat.on(context.featureId(), SplitCues.END, m -> beaten()));
        context.own(triggers.listen(Id.of("dungeon.my_secrets_final"), fields -> {
            if (!recent() || !book.newest().floor().equals(fields.get("floor"))
                    || !(fields.get("secrets") instanceof Number count)) return;
            long secrets = count.longValue();
            boolean exact = "hypixel".equals(fields.get("source"));
            book.complete(run -> run.secrets(secrets, exact));
            save();
        }));
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isEmpty()) return;
            profile = null;
            before.reset();
            book = new RunLogBook();
            live = new Live();
            publish();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::load)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::load);
        context.own(context.service(ModCommands.class).add(context.featureId(), "runs", new ModCommands.Command() {
            @Override
            public String run(String input) {
                return show(input);
            }

            @Override
            public List<String> suggest(String typed) {
                var words = new ArrayList<>(book.floors());
                words.add(FORGET);
                return words;
            }
        }));
    }

    private void sidebar(List<String> lines) {
        boolean known = clock.floor() != null;
        if (clock.update(lines) && known) live = new Live();
        if (!clock.started()) return;
        var now = live;
        live = RUN.sync(values, clock, time.millis(), now);
        // What happened between the rejoin and this sidebar.
        if (live != now) live.deaths += now.deaths;
        if (!live.seen) live.partial = clock.seconds() > FROM_THE_START;
        live.seen = true;
        if (live.cls.isEmpty()) values.get(Teammates.MY_CLASS).ifPresent(this::playing);
    }

    private void playing(String id) {
        DungeonClass.of(id).ifPresent(cls -> live.cls = cls.letter);
    }

    private void load(String id) {
        if (id.equals(profile)) return;
        // The first id after a start belongs to the runs heard before it. Another one is another profile.
        var early = profile == null ? book : new RunLogBook();
        if (profile != null) before.reset();
        profile = id;
        before.load();
        book = RunLogBook.read(tracker.label(LABEL).orElse(""));
        publish();
        if (early.empty()) return;
        book.merge(early);
        save();
    }

    private void publish() {
        history.dungeon = book;
        history.revision++;
        before.update(settings.get(TOGETHER) ? book.of("") : List.of());
    }

    /** Who is in the run as it ends. Without the player's own name nobody can be told apart from them. */
    private List<String> mates() {
        String self = party.localName().orElse("");
        if (self.isEmpty() || !settings.get(TOGETHER)) return List.of();
        var match = PartyRoster.MEMBER.compiled().matcher("");
        return DungeonText.lines(state.tabList()).stream().map(line -> match.reset(line.strip()))
                .filter(m -> m.matches() && !m.group("role").equals("EMPTY")).map(m -> m.group("player"))
                .filter(name -> !name.equalsIgnoreCase(self)).distinct().limit(MATES).toList();
    }

    /** Somebody joins through the Party Finder: what the player knows about them stands behind the line. */
    private ChatFilter.Decision joined(String line) {
        if (!settings.get(TOGETHER) || !line.startsWith(PartyFinderLines.JOINED.anchor().orElse(""))) return ChatFilter.Decision.KEEP;
        var match = PartyFinderLines.JOINED.compiled().matcher(line);
        List<String> known = match.matches() ? before.chat(values, match.group("player"),
                match.group("detail").startsWith("Combat")) : List.of();
        return known.isEmpty() ? ChatFilter.Decision.KEEP : ChatFilter.Decision.insert(known.stream().map(text ->
                new ChatFilter.Insert(line.length(), List.of(new ChatFilter.Span(text, GREY, false)), Optional.empty())).toList());
    }

    private void save() {
        publish();
        if (profile != null) tracker.setLabel(LABEL, book.encode());
    }

    private boolean recent() {
        return !book.empty() && Math.abs(time.millis() - book.newest().end()) <= SAME_RUN_MILLIS;
    }

    private void beaten() {
        if (!recent() || book.newest().won()) return;
        book.complete(Run::victory);
        save();
    }

    private void finished(Map<String, Object> run) {
        // Rules of the player may fire the same name with other fields.
        if (!(run.get("floor") instanceof String floor) || !(run.get("rank") instanceof String rank)
                || !(run.get("seconds") instanceof Number length) || !(run.get("score") instanceof Number score)) return;
        long seconds = length.longValue();
        if (recent() && book.newest().floor().equals(floor) && Math.abs(book.newest().seconds() - seconds) <= SAME_RUN_MILLIS / 1000) return;
        book.add(new Run(time.millis(), floor, seconds, score.longValue(), rank, rank.startsWith("S"),
                values.get(PersonalSecrets.MY_SECRETS).orElse(-1L), "hypixel".equals(values.get(PersonalSecrets.MY_SOURCE).orElse("")),
                live.seen && !live.partial ? live.deaths : -1, live.cls, mates()));
        save();
    }

    private String show(String input) {
        if (input.strip().equalsIgnoreCase(FORGET)) {
            // The saved runs are not read yet, so their names would come back with them.
            if (profile == null) throw new IllegalArgumentException("Your profile is not known yet. Try again in a moment.");
            book.forgetMates();
            before.forget();
            save();
            tracker.erase();
            return "Your teammates are forgotten on this profile. The runs stay.";
        }
        String floor = input.toUpperCase(Locale.ROOT);
        if (floor.matches("[1-7]")) floor = "F" + floor;
        if (!floor.matches("|E|[FM][1-7]")) throw new IllegalArgumentException("Type a floor: /sbu runs f7");
        var runs = book.of(floor);
        if (runs.isEmpty()) return floor.isEmpty() ? "No dungeon runs yet." : "No " + floor + " runs yet.";
        if (pages.open(new RunsPage(history, values, settings, time, java.time.ZoneId.systemDefault(), floor, 0))) return "";
        long now = time.millis();
        // The newest is the lowest, right above the totals.
        for (var run : runs.stream().limit(SHOWN).toList().reversed()) {
            if (!settings.get(TOGETHER) || run.mates().isEmpty() || PlayedBefore.hidden(values)) alerts.chat(line(run, now));
            else alerts.chat(line(run, now), "With " + String.join(", ", run.mates()));
        }
        return totals(floor, runs);
    }

    static String totals(String floor, List<Run> runs) {
        var won = runs.stream().filter(Run::won).toList();
        var out = new StringJoiner(" · ");
        out.add((floor.isEmpty() ? "" : floor + ": ") + (runs.size() == RunLogBook.KEPT ? "last " : "")
                + ShortNumber.of(runs.size()) + " " + Plural.of(runs.size(), "run"));
        if (won.size() < runs.size()) out.add((runs.size() - won.size()) + " lost");
        long best = runs.stream().filter(r -> r.rank().equals("S+")).count();
        if (best > 0) out.add(best + " S+");
        long typical = floor.isEmpty() ? 0 : RunLogBook.typical(won);
        if (typical > 0) {
            out.add("best " + DungeonRun.clock(won.stream().mapToLong(Run::seconds).filter(s -> s > 0).min().orElse(0)));
            out.add("typical " + DungeonRun.clock(typical));
        }
        OptionalDouble rate = RunLogBook.perHour(runs);
        if (rate.isPresent()) out.add(String.format(Locale.ROOT, "%.1f runs/h", rate.getAsDouble()));
        return out.toString();
    }

    static String line(Run run, long now) {
        var out = new ArrayList<String>();
        out.add((run.floor().isEmpty() ? "Catacombs" : run.floor()) + (run.seconds() > 0 ? " " + DungeonRun.clock(run.seconds()) : ""));
        out.add(run.score() + " " + run.rank() + (run.won() ? "" : ", lost"));
        for (var cls : DungeonClass.values()) if (cls.letter.equals(run.cls())) out.add(cls.display);
        if (run.secrets() >= 0) out.add((run.exact() ? "" : "~") + run.secrets() + (run.secrets() == 1 ? " secret" : " secrets"));
        if (run.deaths() > 0) out.add(run.deaths() + (run.deaths() == 1 ? " death" : " deaths"));
        out.add(age(now - run.end()));
        return String.join(" · ", out);
    }

    private static String age(long millis) {
        long minutes = Math.max(0, millis) / 60_000;
        if (minutes < 1) return "just now";
        if (minutes < 60) return minutes + "m ago";
        return minutes < 48 * 60 ? minutes / 60 + "h ago" : minutes / (24 * 60) + "d ago";
    }
}
