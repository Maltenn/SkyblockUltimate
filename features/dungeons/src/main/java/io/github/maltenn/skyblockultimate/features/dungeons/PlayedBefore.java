package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.PlayerNotes;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.dungeons.RunLogBook.Run;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/** Who the player ran with in the kept runs: how often and how the last run ended. Facts, never a rating. */
final class PlayedBefore {
    static final ValueKey<PlayedBefore> KEY = ValueKey.of("dungeon.played_before", PlayedBefore.class);

    private record Shared(int runs, Run last) {}

    private final Map<String, Shared> players = new HashMap<>();

    PlayedBefore(List<Run> newestFirst) {
        for (var run : newestFirst) {
            for (String name : run.mates()) {
                players.merge(name.toLowerCase(Locale.ROOT), new Shared(1, run), (known, one) -> new Shared(known.runs + 1, known.last));
            }
        }
    }

    boolean empty() { return players.isEmpty(); }

    /** Such as {@code 2 runs together · last F7 S+}, or nothing. */
    String with(String player) {
        var shared = players.get(player.toLowerCase(Locale.ROOT));
        if (shared == null) return "";
        var last = shared.last;
        return shared.runs + (shared.runs == 1 ? " run" : " runs") + " together · last "
                + (last.floor().isEmpty() ? "Catacombs" : last.floor()) + " " + last.rank() + (last.won() ? "" : ", lost");
    }

    /** The player's own tag and the runs together. Nothing while streaming: both are about somebody else. */
    static String known(ValueReader values, String player) {
        if (hidden(values)) return "";
        var out = new StringJoiner(" · ");
        values.get(PlayerNotes.KEY).flatMap(notes -> notes.of(player)).ifPresent(out::add);
        String runs = values.get(KEY).map(before -> before.with(player)).orElse("");
        if (!runs.isEmpty()) out.add(runs);
        return out.toString();
    }

    static boolean hidden(ValueReader values) {
        return values.get(DisplayMasks.STREAMER).orElse(false);
    }

    /** No names: this text may end up in a list of values. */
    @Override
    public String toString() { return players.size() + " players"; }
}
