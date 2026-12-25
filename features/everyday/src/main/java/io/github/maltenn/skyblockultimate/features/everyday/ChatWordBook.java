package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The player's words as one setting, and where they stand in a message. One line per word, fields split by tabs. */
final class ChatWordBook {
    static final int MAX = 64;

    /** {@code word} at [start, end) of the searched text. */
    record Hit(ChatWord word, int start, int end) {}

    private final List<ChatWord> words = new ArrayList<>();

    static ChatWordBook parse(String saved) {
        var book = new ChatWordBook();
        saved.lines().limit(MAX).forEach(line -> {
            String[] f = line.split("\t", -1);
            try {
                if (f.length == 1) {
                    book.words.add(ChatWord.of(line)); // typed by hand in the settings file
                } else if (f.length == 7) {
                    book.words.add(new ChatWord(f[0], Integer.parseInt(f[1], 16), ChatWord.chats(f[2]), f[3].equals("1"),
                            f[4], Integer.parseInt(f[5]), f[6].equals("1")));
                }
            } catch (IllegalArgumentException damaged) {
                // One bad line costs that word, not the list.
            }
        });
        return book;
    }

    String save() {
        var out = new StringBuilder();
        for (ChatWord w : words) {
            if (!out.isEmpty()) out.append('\n');
            out.append(w.text()).append('\t').append(String.format(Locale.ROOT, "%06x", w.rgb())).append('\t')
                    .append(w.where()).append('\t').append(w.whole() ? 1 : 0).append('\t').append(w.sound())
                    .append('\t').append(w.volume()).append('\t').append(w.on() ? 1 : 0);
        }
        return out.toString();
    }

    List<ChatWord> words() {
        return words;
    }

    void add(ChatWord word) {
        if (words.size() >= MAX) throw new IllegalArgumentException("At most " + MAX + " words");
        unique(word, -1);
        words.add(word);
    }

    void set(int at, ChatWord word) {
        unique(word, at);
        words.set(at, word);
    }

    private void unique(ChatWord word, int except) {
        for (int i = 0; i < words.size(); i++) {
            if (i != except && words.get(i).text().equalsIgnoreCase(word.text())) {
                throw new IllegalArgumentException(word.name() + " is in the list already");
            }
        }
    }

    /**
     * Left to right without overlap. Where several words start, the longest wins.
     *
     * @param channel as {@link ChatParts} names it
     * @param ownName the player's name, empty while unknown
     */
    List<Hit> find(String message, String channel, String ownName) {
        List<Hit> hits = List.of();
        for (int at = 0; at < message.length();) {
            ChatWord best = null;
            int length = 0;
            for (ChatWord word : words) {
                String text = word.own() ? ownName : word.text();
                if (word.on() && text.length() > length && message.regionMatches(true, at, text, 0, text.length())
                        && word.in(channel) && (!word.whole() || edges(message, at, at + text.length()))) {
                    best = word;
                    length = text.length();
                }
            }
            if (best == null) {
                at++;
                continue;
            }
            if (hits.isEmpty()) hits = new ArrayList<>();
            hits.add(new Hit(best, at, at + length));
            at += length;
        }
        return hits;
    }

    private static boolean edges(String text, int start, int end) {
        // A word that itself starts or ends with a sign, such as "!w", needs no edge there.
        return (start == 0 || !letter(text.codePointBefore(start)) || !letter(text.codePointAt(start)))
                && (end == text.length() || !letter(text.codePointAt(end)) || !letter(text.codePointBefore(end)));
    }

    private static boolean letter(int c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }
}
