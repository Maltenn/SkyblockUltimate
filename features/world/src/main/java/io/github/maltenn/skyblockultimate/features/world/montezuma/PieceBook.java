package io.github.maltenn.skyblockultimate.features.world.montezuma;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.montezuma.PieceCatalog.Piece;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** One profile's soul pieces: the places it ticked off, and the count on the Dead Cat Detector. */
final class PieceBook {
    static final int TOTAL = PieceCatalog.COUNT;
    /** The room behind the bookshelf is the longest way from a place. The closest two places are 58 blocks apart. */
    static final int MATCH_BLOCKS = 16;

    private static final int STILLNESS = 8;

    private final TreeSet<Integer> ticked = new TreeSet<>();
    private int count;

    int found() { return Math.max(ticked.size(), count); }
    boolean done() { return found() >= TOTAL; }
    /** Pieces the game counts that are not ticked here. */
    int unknown() { return done() ? 0 : found() - ticked.size(); }
    boolean ticked(Piece piece) { return done() || ticked.contains(piece.index()); }

    /** A new piece. @param counted whether the detector's count has it already */
    Optional<Piece> find(Optional<Vec3> feet, boolean counted) {
        int before = found();
        var hit = tick(feet);
        count = Math.min(TOTAL, counted ? before : before + 1);
        return hit;
    }

    /** Ticks the place at hand, which the game says we have. */
    Optional<Piece> tick(Optional<Vec3> feet) {
        return feet.flatMap(at -> PieceCatalog.BUNDLED.stream().filter(p -> p.distance(at) <= MATCH_BLOCKS)
                .min(Comparator.comparingDouble(p -> p.distance(at)))).filter(p -> ticked.add(p.index()));
    }

    /** The detector's count. A lower one than our ticks is an older reading of the item. @return whether it is news */
    boolean count(int found, int total) {
        if (total != TOTAL || found > total || found < ticked.size() || found == count) return false;
        count = found;
        return true;
    }

    void all() {
        PieceCatalog.BUNDLED.forEach(p -> ticked.add(p.index()));
        count = TOTAL;
    }

    void none() {
        ticked.clear();
        count = 0;
    }

    List<Piece> missing() { return PieceCatalog.BUNDLED.stream().filter(p -> !ticked(p)).toList(); }

    /** Where to lead to: the Living Stillness, which drains the time of a player without the whole suit, only as the last. */
    List<Piece> ahead() {
        var missing = missing();
        return missing.size() < 2 ? missing : missing.stream().filter(p -> p.index() != STILLNESS).toList();
    }

    String places() { return ticked.stream().map(String::valueOf).collect(Collectors.joining(",")); }
    String counted() { return count == 0 ? "" : String.valueOf(count); }

    static PieceBook restore(String places, String counted) {
        var book = new PieceBook();
        try {
            var ticked = new TreeSet<Integer>();
            for (String index : places.split(",", -1)) if (!index.isEmpty()) ticked.add(Integer.parseInt(index));
            int count = counted.isEmpty() ? 0 : Integer.parseInt(counted);
            if (count < 0 || count > TOTAL || !ticked.isEmpty() && (ticked.first() < 1 || ticked.last() > TOTAL)) return book;
            book.ticked.addAll(ticked);
            book.count = count;
            return book;
        } catch (NumberFormatException damaged) {
            return book;
        }
    }
}
