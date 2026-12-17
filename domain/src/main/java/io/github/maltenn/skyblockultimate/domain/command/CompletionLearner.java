package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class CompletionLearner {
    private static final TextPattern WARP = TextPattern.of("autocomplete.warp",
            "(?i).*?/warp +(?<warp>[a-z_]+)\\b.*", "Command: /warp garden", "/warp hub");
    private static final TextPattern LOCK = TextPattern.of("autocomplete.lock",
            "(?i).*?\\b(?:(?<locked>locked|not unlocked|haven't unlocked|requires? .+scroll)|unlocked|click to (?:warp|travel))\\b.*",
            "Locked!", "Click to warp!", "Unlocked", "You haven't unlocked this scroll!");
    private static final TextPattern PLAYER = TextPattern.of("autocomplete.player",
            "\\s*(?:\\[[^]]+\\]\\s*|\\p{S}\\s*)*(?<player>[a-zA-Z0-9_]{1,16})(?:\\s+.*)?",
            "[123] [MVP+] Name", "[VIP] Name", "Name");
    private static final TextPattern STORED = TextPattern.of("autocomplete.stored",
            "(?i)(?:Stored|Amount): +(?<amount>[0-9,]+).*", "Stored: 1,024/20,160", "Amount: 0");
    private static final TextPattern CONTROL = TextPattern.of("autocomplete.control",
            "(?i)(?:Close|Go Back|Next Page|Previous Page|Sort.*|Filter.*|Search.*|Contacts Directory|Settings|Do Not Disturb|Speed Dial|Snake|Tic Tac Toe|Not Added.*|.*not in your contacts.*)",
            "Close", "Go Back", "Not Added", "Sort by Name");
    private static final List<TextPattern> CHANNELS = List.of(ChatPatterns.PRIVATE_FROM, ChatPatterns.PRIVATE_TO,
            ChatPatterns.PARTY, ChatPatterns.COOP, ChatPatterns.GUILD, ChatPatterns.OFFICER);

    public static void register(PatternCatalog catalog) {
        for (var pattern : List.of(WARP, LOCK, PLAYER, STORED, CONTROL)) {
            catalog.add(pattern, Confidence.UNVERIFIED, "Command autocomplete examples pending recording");
        }
    }

    private final PatternCatalog patterns;
    final Set<String> sacks = new HashSet<>();
    final Set<String> contacts = new HashSet<>();
    final Map<String, Boolean> unlocked = new HashMap<>();
    final Map<String, Integer> players = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    final Set<String> island = new HashSet<>();
    private TabList last;

    public CompletionLearner(PatternCatalog patterns) {
        this.patterns = patterns;
    }

    public void tab(TabList tab) {
        if (tab == last) return;
        last = tab;
        island.clear();
        for (String line : tab.players()) {
            var match = patterns.compiled(PLAYER).matcher(line);
            if (match.matches()) island.add(match.group("player"));
        }
    }

    public void chat(ChatReceived chat) {
        if (patterns.compiled(SackPatterns.SUMMARY).matcher(chat.text()).matches()) {
            for (String line : chat.hover()) {
                var row = patterns.compiled(SackPatterns.ROW).matcher(line);
                if (row.matches() && row.group("delta").startsWith("+")) sacks.add(row.group("item"));
            }
            return;
        }
        for (int i = 0; i < CHANNELS.size(); i++) {
            var match = patterns.compiled(CHANNELS.get(i)).matcher(chat.text());
            if (match.matches()) {
                players.merge(match.group("sender"), 4 - i / 2, Math::max);
                return;
            }
        }
    }

    public void menu(Menu menu) {
        for (var item : menu.items()) {
            String name = item.name().strip();
            if (name.isEmpty()) continue;
            switch (menu.type()) {
                case "contacts" -> {
                    var control = patterns.compiled(CONTROL);
                    if (!control.matcher(name).matches() && item.lore().stream().noneMatch(control.asMatchPredicate())) {
                        contacts.add(name.toLowerCase(Locale.ROOT));
                    }
                }
                case "sack" -> {
                    for (String line : item.lore()) {
                        var stored = patterns.compiled(STORED).matcher(line);
                        if (stored.matches()) {
                            if (stored.group("amount").equals("0")) sacks.remove(name);
                            else sacks.add(name);
                        }
                    }
                }
                case "fast_travel" -> {
                    String id = null;
                    Boolean open = null;
                    for (String line : item.lore()) {
                        var warp = patterns.compiled(WARP).matcher(line);
                        if (warp.matches()) id = warp.group("warp").toLowerCase(Locale.ROOT);
                        var lock = patterns.compiled(LOCK).matcher(line);
                        if (lock.matches()) open = lock.group("locked") == null;
                    }
                    if (id != null && open != null) unlocked.put(id, open);
                }
                default -> { return; }
            }
        }
    }
}
