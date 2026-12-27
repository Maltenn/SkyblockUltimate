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
import java.util.stream.Stream;

/** Who the player ran with in the kept runs: how often and how the last run ended. Facts, never a rating. */
final class PlayedBefore {
    static final ValueKey<PlayedBefore> KEY = ValueKey.of("dungeon.played_before", PlayedBefore.class);

    /** What an insert holds behind its separator. */
    private static final int ROOM = 29;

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
    static String known(ValueReader values, String player) {
        if (hidden(values)) return "";
        var out = new StringJoiner(" · ");
        values.get(PlayerNotes.KEY).flatMap(notes -> notes.of(player)).ifPresent(out::add);
        String runs = values.get(KEY).map(before -> before.with(player)).orElse("");
        if (!runs.isEmpty()) out.add(runs);
        return out.toString();
    }

    /** The tag and the runs as one short piece each, for the end of a chat line. */
    static List<String> chat(ValueReader values, String player) {
        if (hidden(values)) return List.of();
        String tag = values.get(PlayerNotes.KEY).flatMap(notes -> notes.of(player)).orElse("");
        String runs = values.get(KEY).map(before -> before.inChat(player)).orElse("");
        return Stream.of(tag, runs).filter(text -> !text.isEmpty())
                .map(text -> " · " + (text.length() > ROOM ? text.substring(0, ROOM - 1).stripTrailing() + "…" : text)).toList();
    }

    static boolean hidden(ValueReader values) {
        return values.get(DisplayMasks.STREAMER).orElse(false);
    }

    /** No names: this text may end up in a list of values. */
    @Override
    public String toString() { return players.size() + " players"; }
}
