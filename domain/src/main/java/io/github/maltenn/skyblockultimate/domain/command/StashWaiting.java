package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.StashPatterns;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;

/**
 * What the chat last said is in each stash, for /viewstash. Reads the reminder itself, so it works
 * with the folded reminder off. Opening or emptying a stash makes the reading unsure, so it goes.
 */
public final class StashWaiting {
    private static final List<String> KINDS = List.of("item", "material");
    /** Something is in there, but the chat gave no total. */
    private static final long SOME = 0;

    private final Map<String, Long> waiting = new HashMap<>();

    public void chat(ChatReceived chat, PatternCatalog patterns) {
        String line = chat.text();
        if (!line.contains("stash")) return;
        Matcher count = patterns.compiled(StashPatterns.COUNT).matcher(line);
        if (count.matches()) {
            long amount = number(count.group("amount"));
            if (amount > 0) waiting.put(count.group("kind"), amount);
            else waiting.remove(count.group("kind"));
            return;
        }
        Matcher added = patterns.compiled(StashPatterns.ADDED).matcher(line);
        if (added.matches()) waiting.put(added.group("kind"), SOME);
    }

    public void menu(Menu menu) {
        if (menu.type().equals("stash")) waiting.clear();
    }

    /** A command the player sent, without the slash. */
    public void sent(String command) {
        if (command.strip().equalsIgnoreCase("pickupstash")) waiting.clear();
    }

    List<SkyblockCompletions.Candidate> candidates() {
        return KINDS.stream().map(kind -> {
            Long amount = waiting.get(kind);
            String hint = kind.equals("item") ? "Item stash" : "Material stash";
            if (amount != null) {
                hint += amount == SOME ? " · something waiting"
                        : " · " + String.format(Locale.ROOT, "%,d", amount) + " at last reminder";
            }
            return new SkyblockCompletions.Candidate(kind, hint, amount == null ? 0 : 1, false);
        }).toList();
    }

    private static long number(String text) {
        try {
            return Long.parseLong(text.replace(",", ""));
        } catch (NumberFormatException outOfRange) {
            return SOME;
        }
    }
}
