package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.StashPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;

/** Remember only a matching prefix. All four lines stay visible until the final blank arrives. */
final class StashFold implements ChatFilter.Folder {
    private static final Setting<Boolean> FILTER = Setting.toggle("everyday.chat_filter.enabled", true);
    private final SkyblockState game;
    private final Settings settings;
    private final Consumer<String> count;
    private final List<String> prefix = new ArrayList<>(4);
    private final Map<String, Reading> previous = new HashMap<>();
    private String kind;
    private long amount;
    private long types;

    private record Reading(long amount, long types) {}

    StashFold(SkyblockState game, Settings settings, Consumer<String> count) {
        this.game = game;
        this.settings = settings;
        this.count = count;
    }

    void clear() {
        prefix.clear();
        previous.clear();
    }

    @Override
    public void fold(String line, ChatFilter.FoldSink sink) {
        if (!settings.get(ChatCompact.ENABLED)) return;
        if (settings.get(ChatCompact.STASH) && line.length() <= 2000) {
            if (line.isBlank()) {
                boolean folded = prefix.size() == 4 && finish(sink);
                prefix.clear();
                if (!folded) prefix.add(line);
                return;
            }
            if (!prefix.isEmpty() && advance(line)) {
                prefix.add(line);
                return;
            }
        }
        prefix.clear();
        if (settings.get(ChatCompact.STASH_ADDED) && line.startsWith("One or more ")) {
            var added = game.compiled(StashPatterns.ADDED).matcher(line);
            if (added.matches() && sink.apply(List.of(), "Click here",
                    "Added to " + added.group("kind") + " stash · Pick up")) count.accept("stash");
        }
    }

    private boolean advance(String line) {
        if (prefix.size() == 1 && line.contains("stashed away!")) {
            var match = game.compiled(StashPatterns.COUNT).matcher(line);
            if (!match.matches()) return false;
            kind = match.group("kind");
            amount = number(match);
            return amount > 0;
        }
        if (prefix.size() == 2) {
            var match = game.compiled(StashPatterns.TYPES).matcher(line);
            if (!match.matches() || !kind.equals(match.group("kind"))) return false;
            types = number(match);
            return types > 0 && types <= amount;
        }
        return prefix.size() == 3 && game.compiled(StashPatterns.PICKUP).matcher(line).matches();
    }

    private static long number(Matcher match) {
        try {
            return Long.parseLong(match.group("amount").replace(",", ""));
        } catch (NumberFormatException outOfRange) {
            return -1;
        }
    }

    private boolean finish(ChatFilter.FoldSink sink) {
        var now = new Reading(amount, types);
        var last = previous.get(kind);
        boolean hide = settings.get(FILTER) && (amount < settings.get(ChatFilters.STASH_MIN)
                || settings.get(ChatFilters.STASH_REPEATS) && now.equals(last));
        long change = last == null ? 0 : amount - last.amount();
        String delta = change == 0 ? "" : " (" + (change > 0 ? "+" : "−") + Math.abs(change) + ")";
        String label = hide ? "" : "Stash · " + amount + " " + kind + (amount == 1 ? "" : "s")
                + delta + " · " + types + (types == 1 ? " type" : " types") + " · Pick up";
        if (!sink.apply(List.copyOf(prefix), "CLICK HERE", label)) return false;
        previous.put(kind, now);
        if (!hide) count.accept("stash");
        return true;
    }
}
