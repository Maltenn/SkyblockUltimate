package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * Words added to lines already in chat: a pet's rarity, the enchantment of an unnamed book. Chat asks
 * again whenever it is laid out, so the last ones are remembered with the moment their line came.
 */
final class DropWords implements ChatDisplay.Decorator {
    private static final int KEEP = 60;
    /** Between chat showing a line and our reading of it. */
    private static final long SAME_MS = 1500;

    private record Note(String text, long time, List<Insert> inserts) {}

    private final Deque<Note> notes = new ArrayDeque<>();

    /** Returns whether a line changes. */
    boolean pet(TextMatch match, String group, long now) {
        var rarity = Rarity.ofColour(match.colour(group));
        if (rarity.isEmpty()) return false;
        boolean claimed = match.pattern() == PetLinePatterns.CLAIMED;
        // This line is green itself, so a green name says nothing.
        if (claimed && rarity.get() == Rarity.UNCOMMON) return false;
        var inserts = new ArrayList<Insert>();
        String word = rarity.get().display();
        if (claimed && match.group("article").equals("a") && "AEIOU".indexOf(word.charAt(0)) >= 0) {
            inserts.add(insert(match.result().end("article"), "n", Rarity.UNCOMMON.rgb(), false));
        }
        inserts.add(insert(match.result().start(group), word + " ", rarity.get().rgb(), true));
        return add(match.text(), now, inserts);
    }

    boolean book(String line, String title, long time) {
        int at = line.indexOf(DropNames.BOOK);
        return at >= 0 && add(line, time,
                List.of(insert(at + DropNames.BOOK.length(), " (" + title + ")", 0xFFFFFF, false)));
    }

    private boolean add(String text, long time, List<Insert> inserts) {
        notes.addFirst(new Note(text, time, List.copyOf(inserts)));
        if (notes.size() > KEEP) notes.removeLast();
        return true;
    }

    private static Insert insert(int at, String text, int rgb, boolean bold) {
        return new Insert(at, List.of(new Span(text, rgb, bold)), Optional.empty());
    }

    @Override
    public Decision decorate(ChatDisplay.Line line) {
        Note found = null;
        for (Note note : notes) {
            if (Math.abs(line.shownAtMillis() - note.time) > SAME_MS || !line.text().startsWith(note.text)) continue;
            // Two alike in one moment with different names: leave both plain rather than guess.
            if (found != null && !found.inserts.equals(note.inserts)) return Decision.KEEP;
            found = note;
        }
        return found == null ? Decision.KEEP : Decision.insert(found.inserts);
    }
}
