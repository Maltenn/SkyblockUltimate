package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.SidebarLines;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Gap;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Kept;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Own;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Row;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** Puts the server's lines and the player's own in the player's order. */
final class ScoreboardPlan {
    private static final Set<String> MONEY = Set.of("purse", "bits");
    /** What every look puts in a place of its own. The player can hide these, not move them. */
    private static final Set<String> FIXED = Set.of("purse", "bits", "date", "time", "area", "area_detail", "server",
            "profile_mode", "footer");

    /**
     * Lines that belong together: one with a label, a heading with what is under it, or one of the player's.
     *
     * @param lines places in the server's list, empty for an own line
     * @param gap whether a blank line stands before it
     * @param heading whether it has a heading instead of a label
     */
    record Part(String id, List<Integer> lines, boolean gap, boolean heading) {
        Part gap(boolean value) {
            return new Part(id, lines, value, heading);
        }
    }

    private ScoreboardPlan() {}

    static boolean fixed(String id) {
        return FIXED.contains(id);
    }

    /** Everything there is, hidden or not, in the player's order. */
    static List<Part> parts(Sidebar board, ScoreboardBook book) {
        var parts = served(board);
        var slots = new ArrayList<Integer>();
        for (int i = 0; i < parts.size(); i++) {
            String id = parts.get(i).id();
            if (!fixed(id) && book.order.contains(id)) slots.add(i);
        }
        // Lines without a wish keep their place: only the ones with one trade places.
        var wished = slots.stream().map(parts::get)
                .sorted(java.util.Comparator.comparingInt(part -> book.order.indexOf(part.id()))).toList();
        for (int i = 0; i < slots.size(); i++) {
            int slot = slots.get(i);
            parts.set(slot, wished.get(i).gap(parts.get(slot).gap()));
        }
        for (String id : book.ownInOrder()) parts.add(place(parts, book, id), new Part(id, List.of(), false, false));
        return parts;
    }

    private static List<Part> served(Sidebar board) {
        var parts = new ArrayList<Part>();
        boolean gap = false;
        for (int i = 0; i < Math.min(board.lines().size(), board.kinds().size()); i++) {
            String kind = board.kinds().get(i);
            if (kind.isEmpty()) {
                gap = true;
                continue;
            }
            Part last = parts.isEmpty() ? null : parts.getLast();
            if (!gap && last != null && last.id().equals(kind)) {
                var lines = new ArrayList<>(last.lines());
                lines.add(i);
                parts.set(parts.size() - 1, new Part(kind, List.copyOf(lines), last.gap(), last.heading()));
            } else {
                parts.add(new Part(kind, List.of(i), gap, !fixed(kind) && board.lines().get(i).indexOf(':') < 0));
            }
            gap = false;
        }
        return parts;
    }

    /** After the line it stood under, else before the one it stood above, else under the coins. */
    private static int place(List<Part> parts, ScoreboardBook book, String own) {
        int at = book.order.indexOf(own);
        for (int i = at - 1; i >= 0; i--) {
            int found = last(parts, Set.of(book.order.get(i)));
            if (found >= 0) return found + 1;
        }
        for (int i = at + 1; at >= 0 && i < book.order.size(); i++) {
            for (int p = 0; p < parts.size(); p++) if (parts.get(p).id().equals(book.order.get(i))) return p;
        }
        int next = last(parts, MONEY) + 1;
        if (next > 0) {
            // Own lines without a place follow each other.
            while (next < parts.size() && parts.get(next).lines().isEmpty()) next++;
            return next;
        }
        int footer = last(parts, Set.of("footer"));
        return footer >= 0 ? footer : parts.size();
    }

    private static int last(List<Part> parts, Set<String> ids) {
        for (int i = parts.size() - 1; i >= 0; i--) if (ids.contains(parts.get(i).id())) return i;
        return -1;
    }

    /** The word before the colon, or empty. */
    private static String label(String text) {
        String plain = text.replaceAll("[§&][0-9a-fk-or]", "");
        return plain.substring(0, Math.max(0, plain.indexOf(':'))).strip().toLowerCase(Locale.ROOT);
    }

    /** Whether the server says the same itself, in a line that shows. */
    private static boolean served(Sidebar board, ScoreboardBook book, String own) {
        String label = label(own);
        for (int i = 0; !label.isEmpty() && i < Math.min(board.lines().size(), board.kinds().size()); i++) {
            if (!book.hidden.contains(board.kinds().get(i)) && label(board.lines().get(i)).equals(label)) return true;
        }
        return false;
    }

    static List<Row> rows(Sidebar board, ScoreboardBook book, Function<String, Optional<String>> fill) {
        var rows = new ArrayList<Line>();
        Part above = null;
        boolean gap = false;
        for (Part part : parts(board, book)) {
            gap |= part.gap();
            boolean mine = part.lines().isEmpty();
            var text = mine ? Optional.of(book.own.get(part.id())).filter(ScoreboardBook.Own::on)
                    .filter(own -> !served(board, book, own.text()))
                    .flatMap(own -> filled(own.text(), fill)) : Optional.<String>empty();
            if (mine ? text.isEmpty() : book.hidden.contains(part.id())) continue;
            // A heading owns what stands under it up to the next blank line, and a line under the place reads as part of it.
            boolean apart = above != null && (above.heading() && !fixed(part.id())
                    || mine && fixed(above.id()) && !MONEY.contains(above.id()));
            if (apart) rows.add(new Line(new Gap(), Need.APART));
            else if (above != null && (gap || part.heading() || above.heading())) rows.add(new Line(new Gap(), Need.AIR));
            if (mine) rows.add(new Line(new Own(text.get()), Need.OWN));
            else part.lines().forEach(line -> rows.add(new Line(new Kept(line), Need.SERVED)));
            above = part;
            gap = false;
        }
        // The scoreboard holds 15 lines. What is needed least gives way, from the bottom, and never a line of the server's.
        for (Need need : List.of(Need.AIR, Need.APART, Need.OWN)) {
            for (int i = rows.size() - 1; i >= 0 && rows.size() > SidebarLines.MAX; i--) {
                if (rows.get(i).need() == need) rows.remove(i);
            }
        }
        return rows.stream().map(Line::row).toList();
    }

    /** Empty for a text that cannot be read, as in a save edited by hand: the other lines still follow the player. */
    static Optional<String> filled(String text, Function<String, Optional<String>> fill) {
        try {
            return fill.apply(text);
        } catch (IllegalArgumentException damaged) {
            return Optional.empty();
        }
    }

    private enum Need { AIR, APART, OWN, SERVED }

    private record Line(Row row, Need need) {}
}
