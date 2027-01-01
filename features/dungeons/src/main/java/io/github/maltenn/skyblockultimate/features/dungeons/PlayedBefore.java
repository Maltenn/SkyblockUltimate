package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.dungeons.RunLogBook.Run;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.stream.Stream;

/** Who the player ran with in the kept runs: how often and how the last run ended. Facts, never a rating. */
final class PlayedBefore implements Feature {
    // Only RunLog joins. Other features can consult the active reading without keeping it alive.
    static final SharedReading<PlayedBefore> ACTIVE = new SharedReading<>(PlayedBefore::new);
    static final ValueKey<Long> KEY = ValueKey.of("dungeon.played_before", Long.class);
    static final int ROOM = 29;

    private record Shared(int runs, Run last) {}

    private final Map<String, Shared> players = new HashMap<>();
    private KuudraMates kuudra = new KuudraMates();
    private Tracker tracker;
    private Settings settings;
    private ValuePublisher<Long> changed;
    private long version;
    private boolean loaded;
    private List<String> pending = List.of();
    private long end = -1;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("dungeons.kuudra_records"));
        changed = context.own(context.service(Values.class).publish(KEY));
    }

    void reset() {
        loaded = false;
        pending = List.of();
        kuudra = new KuudraMates();
    }

    void load() {
        kuudra.load(tracker);
        loaded = true;
    }

    void snapshot(long now, Party party, SkyblockState state) {
        end = now;
        pending = settings.get(RunLog.TOGETHER) ? KuudraMates.present(party, state.party()) : List.of();
    }

    void finished(KuudraRecordRun run) {
        kuudra.add(run, end == run.end() ? pending : List.of());
        pending = List.of();
        if (loaded) kuudra.save(tracker, run.tier());
        changed.set(++version);
    }

    List<String> names(KuudraRecordRun run) {
        return kuudra.names(run);
    }

    void forget() {
        pending = List.of();
        kuudra.forget(tracker);
    }

    void update(List<Run> newestFirst) {
        players.clear();
        if (!settings.get(RunLog.TOGETHER)) pending = List.of();
        for (var run : newestFirst) {
            for (String name : run.mates()) {
                players.merge(name.toLowerCase(Locale.ROOT), new Shared(1, run), (known, one) -> new Shared(known.runs + 1, known.last));
            }
        }
        changed.set(++version);
    }

    /** Such as {@code 2 runs together · last F7 S+}, or nothing. */
    String with(String player) {
        var shared = players.get(player.toLowerCase(Locale.ROOT));
        if (shared == null) return "";
        return runs(shared) + " together" + last(shared);
    }

    /** The same for a chat line, where an insert has room for 32 characters: {@code 2 runs · last F7 S+}. */
    String inChat(String player) {
        var shared = players.get(player.toLowerCase(Locale.ROOT));
        return shared == null ? "" : runs(shared) + last(shared);
    }

    private static String runs(Shared shared) {
        return shared.runs + (shared.runs == 1 ? " run" : " runs");
    }

    private static String last(Shared shared) {
        var run = shared.last;
        return " · last " + (run.floor().isEmpty() ? "" : run.floor() + " ") + run.rank() + (run.won() ? "" : ", lost");
    }

    /** The player's own tag and the runs together. Nothing while streaming: both are about somebody else. */
    static String known(Values values, String player) {
        if (hidden(values)) return "";
        var out = new StringJoiner(" · ");
        values.get(PlayerNotes.KEY).flatMap(notes -> notes.of(player)).ifPresent(out::add);
        ACTIVE.running(values).filter(before -> before.settings.get(RunLog.TOGETHER)).ifPresent(before -> {
            String runs = before.with(player);
            if (!runs.isEmpty()) out.add(runs);
            String other = before.kuudra.summary(player);
            if (!other.isEmpty()) out.add(other);
        });
        return out.toString();
    }

    /** The tag and the runs as one short piece each, for the end of a chat line. */
    List<String> chat(Values values, String player, boolean hollow) {
        if (hidden(values)) return List.of();
        String tag = values.get(PlayerNotes.KEY).flatMap(notes -> notes.of(player)).orElse("");
        String dungeon = inChat(player);
        String other = kuudra.summary(player);
        String runs = hollow ? other : dungeon;
        if (runs.isEmpty()) runs = hollow ? dungeon : other;
        return Stream.of(tag, runs).filter(text -> !text.isEmpty())
                .map(text -> " · " + (text.length() > ROOM ? text.substring(0, ROOM - 1).stripTrailing() + "…" : text)).toList();
    }

    static boolean hidden(ValueReader values) {
        return values.get(DisplayMasks.STREAMER).orElse(false);
    }

    /** No names in diagnostics. */
    @Override
    public String toString() { return players.size() + " players"; }
}
