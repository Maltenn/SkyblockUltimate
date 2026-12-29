package io.github.maltenn.skyblockultimate.domain.chat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Matcher;

/** Client-thread classifier for raw chat messages, including multi-line server announcements. */
public final class ChatClassifier {
    /**
     * What a message is: its channel, the fold that hides it (if any), whether it is never hidden,
     * and whether it comes from people (player chat, invites and requests), for the decluttered
     * Chat tab that leaves drops and server output out.
     */
    public record Classified(ChatChannel channel, Optional<ChatFold> fold, boolean protect, boolean people) {
        public Classified(ChatChannel channel, Optional<ChatFold> fold, boolean protect) {
            this(channel, fold, protect, channel == ChatChannel.PARTY || channel == ChatChannel.GUILD
                    || channel == ChatChannel.PRIVATE || channel == ChatChannel.PUBLIC);
        }
    }

    /** One NPC line: who speaks and what they say (for an NPC dialogue box, issue #179). */
    public record NpcLine(String name, String text) {
    }

    private final PatternCatalog catalog;
    private final Supplier<String> self;
    private final LinkedHashMap<String, Classified> cache = new LinkedHashMap<>(256, 0.75f, true);

    public ChatClassifier(PatternCatalog catalog) {
        this(catalog, () -> "");
    }

    /** @param self the player's own name: what they write themselves is never folded away as an ad */
    public ChatClassifier(PatternCatalog catalog, Supplier<String> self) {
        this.catalog = catalog;
        this.self = self;
    }

    public void clearCache() {
        cache.clear();
    }

    /** Built-in separator rule for the platform when stripping individual clean lines. */
    public static boolean isSeparator(String cleanLine) {
        return io.github.maltenn.skyblockultimate.api.text.ChatFormatPatterns.isSeparator(cleanLine);
    }

    /** The NPC speaking in a single chat line ({@code [NPC] Name: text}), if it is one. */
    public Optional<NpcLine> npc(String text) {
        Matcher matcher = catalog.compiled(ChatPatterns.NPC).matcher(CleanText.clean(text).strip());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(new NpcLine(matcher.group("sender").strip(), matcher.group("message")));
    }

    /** Whether the Abiphone rings, for a call of the player's or to them. */
    public boolean rings(String text) {
        return text.indexOf('✆') >= 0 && matches(ChatPatterns.RING, CleanText.clean(text).strip());
    }

    /** Who said a single chat line: a player or an NPC. Empty for the player's own private messages. */
    public Optional<String> sender(String text) {
        String line = CleanText.clean(text).strip();
        TextPattern pattern = switch (classify(text).channel()) {
            case PARTY -> matches(ChatPatterns.PARTY, line) ? ChatPatterns.PARTY : ChatPatterns.COOP;
            case GUILD -> matches(ChatPatterns.GUILD, line) ? ChatPatterns.GUILD : ChatPatterns.OFFICER;
            case PRIVATE -> ChatPatterns.PRIVATE_FROM;
            case NPC -> ChatPatterns.NPC;
            case PUBLIC -> ChatPatterns.PUBLIC;
            case SYSTEM -> null;
        };
        if (pattern == null) return Optional.empty();
        Matcher matcher = catalog.compiled(pattern).matcher(line);
        return matcher.matches() ? Optional.of(matcher.group("sender").strip()) : Optional.empty();
    }

    public Classified classify(String text) {
        Classified cached = cache.get(text);
        if (cached != null) {
            return cached;
        }
        Classified result = classifyMessage(text);
        cache.put(text, result);
        if (cache.size() > 256) {
            cache.pollFirstEntry();
        }
        return result;
    }

    private Classified classifyMessage(String text) {
        // CleanText removes control characters, so preserve line boundaries before cleaning.
        if (text.indexOf('\n') < 0) {
            return classifyLine(CleanText.clean(text).strip());
        }
        Classified first = null;
        for (String raw : text.split("\n")) {
            Classified line = classifyLine(CleanText.clean(raw).strip());
            if (line.fold().orElse(null) == ChatFold.SEPARATORS) {
                continue;
            }
            if (first == null) {
                first = line;
            }
            if (line.protect()) {
                return new Classified(first.channel(), Optional.empty(), true, first.people() || line.people());
            }
            // Never hide unrelated content along with a foldable first line.
            if (!first.fold().equals(line.fold())) {
                first = new Classified(first.channel(), Optional.empty(), false, first.people());
            }
        }
        return first == null ? folded(ChatFold.SEPARATORS) : first;
    }

    private Classified classifyLine(String line) {
        if (matches(ChatPatterns.PARTY, line) || matches(ChatPatterns.COOP, line)) {
            return new Classified(ChatChannel.PARTY, Optional.empty(), false);
        }
        if (matches(ChatPatterns.GUILD, line) || matches(ChatPatterns.OFFICER, line)) {
            return new Classified(ChatChannel.GUILD, Optional.empty(), false);
        }
        if (matches(ChatPatterns.PRIVATE_FROM, line) || matches(ChatPatterns.PRIVATE_TO, line)) {
            return new Classified(ChatChannel.PRIVATE, Optional.empty(), true);
        }
        // Server lines that matter are kept before anything is folded; player chat is checked
        // first so a player writing "warning" in public chat stays public chat.
        // Before player chat: "[NPC]" would otherwise read as a rank.
        if (matches(ChatPatterns.NPC, line)) {
            return new Classified(ChatChannel.NPC, Optional.empty(), false);
        }
        if (matches(ChatPatterns.SPEAKER, line)) {
            return new Classified(ChatChannel.SYSTEM, Optional.empty(), false);
        }
        boolean request = matches(ChatPatterns.PARTY_INVITE, line) || matches(ChatPatterns.TRADE_REQUEST, line)
                || matches(ChatPatterns.FRIEND_REQUEST, line) || matches(ChatPatterns.GUILD_INVITE, line);
        if (request) {
            return new Classified(ChatChannel.SYSTEM, Optional.empty(), true, true);
        }
        if (matches(ChatPatterns.RARE_DROP, line)) {
            return new Classified(ChatChannel.SYSTEM, Optional.empty(), true);
        }
        Matcher player = catalog.compiled(ChatPatterns.PUBLIC).matcher(line);
        // A bare all-caps "sender" with no rank or level ("WARNING: ...") is the server, not a player.
        if (player.matches() && line.startsWith(player.group("sender")) && isUpperCase(player.group("sender"))
                && matches(ChatPatterns.WARNING, line)) {
            return new Classified(ChatChannel.SYSTEM, Optional.empty(), true);
        }
        if (player.matches()) {
            boolean ad = !player.group("sender").equalsIgnoreCase(self.get())
                    && matches(ChatPatterns.ADS, player.group("message"));
            return new Classified(ChatChannel.PUBLIC, ad ? Optional.of(ChatFold.ADS) : Optional.empty(), false);
        }
        if (matches(ChatPatterns.WARNING, line)) {
            return new Classified(ChatChannel.SYSTEM, Optional.empty(), true);
        }
        if (matches(ChatPatterns.SEPARATORS, line)) {
            return folded(ChatFold.SEPARATORS);
        }
        if (matches(ChatPatterns.LOBBY, line)) {
            return folded(ChatFold.LOBBY);
        }
        if (matches(ChatPatterns.ABILITY, line)) {
            return folded(ChatFold.ABILITY);
        }
        if (matches(ChatPatterns.SKY_MALL, line)) {
            return folded(ChatFold.SKY_MALL);
        }
        if (matches(ChatPatterns.SACKS, line)) {
            return folded(ChatFold.SACKS);
        }
        if (matches(ChatPatterns.TRAVEL, line)) {
            return folded(ChatFold.TRAVEL);
        }
        if (matches(ChatPatterns.PRESENCE, line)) {
            return folded(ChatFold.PRESENCE);
        }
        return new Classified(ChatChannel.SYSTEM, Optional.empty(), false);
    }

    private static boolean isUpperCase(String name) {
        return name.length() >= 4 && name.chars().allMatch(c -> c >= 'A' && c <= 'Z');
    }

    private boolean matches(TextPattern pattern, String line) {
        return catalog.compiled(pattern).matcher(line).matches();
    }

    private static Classified folded(ChatFold fold) {
        return new Classified(ChatChannel.SYSTEM, Optional.of(fold), false);
    }
}
