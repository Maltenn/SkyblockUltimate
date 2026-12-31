package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * The trees of one server. A log that goes or comes back belongs to the nearest tree of its kind. A tree is down when
 * the progress tag over it says so, or a Tree Gift does: logs alone cannot tell, because a half cut tree looks the same.
 */
final class ForestTrees {
    /** Logs that come back in one go: a pause this long after most of them means the tree is whole. */
    static final long SETTLED_MS = 2500;
    /** Fewer logs than this say nothing about how a tree grows back. */
    private static final int ENOUGH = 8;
    private static final double MOST = 0.8;
    /** Logs of the last hit may still go this long after the fall. */
    private static final long LATE_MS = 3000;
    /** Tags are read up to 48 blocks away. Near that edge one may only be out of reach. */
    private static final double TAGS = 40;
    /** An order stands this close to its tree. */
    private static final double ORDER = 8.5;
    /** An order is gone when it was not seen for this long from close by, as in Foraging Planner. */
    private static final double NEAR = 24;
    static final long BARE_MS = 20_000;
    /** Reads further apart than this say nothing about the time between them. */
    private static final long READ_MS = 1000;

    /** A tree grew back: how long after the fall the first and the last log came. */
    record Grown(ForestTree tree, long first, long full, boolean complete) {}
    private record Tag(String kind, int percent, boolean order) {}

    private final List<ForestTree> trees = new ArrayList<>();
    private final Pattern progress, order;
    private final TextMemo<Tag> tags = new TextMemo<>(this::parse);
    private final Set<Integer> seen = new HashSet<>();
    private final List<Vec3> orders = new ArrayList<>();
    /** An order was read here. Until then it is not known that one can be read, so seeing none proves nothing. */
    private boolean readable;
    private long lastRead = -1;

    ForestTrees(Pattern progress, Pattern order) {
        this.progress = progress;
        this.order = order;
    }

    boolean uses(Pattern progress, Pattern order) { return this.progress == progress && this.order == order; }

    List<ForestTree> all() { return trees; }

    void add(ForestTree tree) { trees.add(tree); }

    private ForestTree at(String kind, Vec3 log, Predicate<ForestTree> which) {
        ForestTree best = null;
        double least = Double.POSITIVE_INFINITY;
        for (var tree : trees) {
            if (!tree.kind.equals(kind) || !which.test(tree)) continue;
            double away = tree.away(log);
            if (away < least) {
                least = away;
                best = tree;
            }
        }
        return best;
    }

    private static boolean grounded(ForestTree tree, long now) { return tree.fallen() && now - tree.down > LATE_MS; }

    /** A log went. Returns its tree, or null where it only touches one that is down already. */
    ForestTree cut(String kind, Vec3 log, long now, boolean own) {
        // Only a log that was gone before says that a fallen tree is cut again. Unseen ones may have come back as well.
        var tree = at(kind, log, t -> grounded(t, now) && (t.back.contains(log) || t.gone.contains(log)));
        if (tree != null) {
            // How long the rest would have taken is not known.
            tree.lose();
        } else {
            tree = at(kind, log, t -> !grounded(t, now));
            if (tree == null) {
                if (at(kind, log, t -> true) != null) return null;
                trees.add(tree = new ForestTree(kind, ForestTree.Size.ANY, log, false));
            }
        }
        tree.grow(log);
        tree.gone.add(log);
        tree.back.remove(log);
        tree.hit = now;
        if (tree.fallen()) tree.fell = now;
        tree.own |= own;
        tree.standing |= own && !tree.missing;
        return tree;
    }

    /** A log came back. */
    void grew(String kind, Vec3 log, long now) {
        // The tree that lost it, before a nearer one.
        var tree = at(kind, log, t -> t.gone.contains(log));
        if (tree == null) tree = at(kind, log, t -> true);
        if (tree == null) return;
        if (!tree.fallen() && !tree.missing) {
            // The rest of a half cut tree is filled up again.
            if (tree.gone.remove(log) && tree.gone.isEmpty()) tree.forget(true);
            return;
        }
        tree.back.add(log);
        if (tree.firstBack < 0) tree.firstBack = now;
        tree.lastBack = now;
    }

    private Tag parse(String text) {
        if (order.matcher(text).matches()) return new Tag("", 0, true);
        var match = progress.matcher(text);
        if (!match.matches()) return null;
        try {
            int percent = Integer.parseInt(match.group("percent"));
            return percent > 100 ? null : new Tag(match.group("type").toLowerCase(Locale.ROOT), percent, false);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** One read of the name tags around the player. @param clear whether the player has a clear view of a tree */
    void read(List<NameTag> all, Vec3 player, long now, Predicate<ForestTree> clear) {
        tags.begin();
        seen.clear();
        orders.clear();
        for (var tag : all) {
            var value = tags.get(tag.text());
            if (value == null) continue;
            if (value.order()) {
                orders.add(tag.position());
                continue;
            }
            var tree = tagged(value.kind(), tag, now);
            if (tree == null) continue;
            seen.add(tag.id());
            tree.tag = tag.id();
            tree.percent = value.percent();
            tree.unseen = 0;
            if (value.percent() == 100) fall(tree);
            // The tag was only away for a moment.
            else if (tree.fallen() && tree.guessed && tree.back.isEmpty()) tree.fell = tree.down = -1;
        }
        readable |= !orders.isEmpty();
        long passed = lastRead < 0 || now - lastRead > READ_MS ? 0 : now - lastRead;
        lastRead = now;
        for (var tree : trees) {
            if (tree.tag >= 0 && !seen.contains(tree.tag)) lost(tree, player, now);
            guard(tree, player, passed, clear);
        }
    }

    private void lost(ForestTree tree, Vec3 player, long now) {
        if (tree.place.distanceTo(player) > TAGS) {
            tree.tag = -1;
            return;
        }
        // Two reads, since a new tag may take the place of the old one.
        if (++tree.unseen < 2) return;
        tree.tag = -1;
        // A tag that leaves with the last logs, or close to the end. Otherwise the cutters just walked away.
        if (!tree.fallen() && (tree.percent >= 90 || now - tree.hit <= 1000)) {
            fall(tree);
            tree.guessed = true;
        }
    }

    /** Cutting a guarded tree costs a fine and skipping one costs nothing, so when in doubt it stays guarded. */
    private void guard(ForestTree tree, Vec3 player, long passed, Predicate<ForestTree> clear) {
        // Every tree with each reading of the name tags: no iterator.
        for (int i = 0; i < orders.size(); i++) {
            var at = orders.get(i);
            if (side(at, tree.place) <= ORDER && Math.abs(at.y() - tree.place.y()) <= 18 && nearest(at) == tree) {
                tree.guarded = true;
                tree.bare = 0;
                return;
            }
        }
        if (!readable || !tree.guarded || tree.place.distanceTo(player) > NEAR || !clear.test(tree)) return;
        tree.bare += passed;
        if (tree.bare >= BARE_MS) tree.guarded = false;
    }

    private ForestTree nearest(Vec3 at) {
        ForestTree best = null;
        for (var tree : trees) if (best == null || side(at, tree.place) < side(at, best.place)) best = tree;
        return best;
    }

    private static double side(Vec3 a, Vec3 b) { return Math.hypot(a.x() - b.x(), a.z() - b.z()); }

    private ForestTree tagged(String kind, NameTag tag, long now) {
        ForestTree best = null;
        for (var tree : trees) {
            if (!tree.kind.equals(kind) || tree.hit < 0 || now - tree.hit > 60_000 && tree.tag != tag.id()) continue;
            if (side(tag.position(), tree.place) > 12) continue;
            if (best == null || side(tag.position(), tree.place) < side(tag.position(), best.place)) best = tree;
        }
        return best;
    }

    private static void fall(ForestTree tree) {
        if (tree.fallen() || tree.hit < 0) return;
        tree.fell = tree.down = tree.hit;
        tree.back.clear();
        tree.firstBack = tree.lastBack = tree.overdue = -1;
        tree.known = true;
        tree.guessed = false;
        tree.standing = tree.missing = tree.judged = tree.warned = false;
    }

    /** The server says that the player had a share in a tree of this kind that is now down. */
    ForestTree helped(String kind, Vec3 player, long now) {
        ForestTree best = null;
        for (var tree : trees) {
            if (!tree.kind.equals(kind) || tree.hit < 0 || now - tree.hit > LATE_MS) continue;
            // One the player hit comes before a nearer one that somebody else cuts.
            if (best == null || tree.own && !best.own || tree.own == best.own
                    && tree.place.distanceTo(player) < best.place.distanceTo(player)) best = tree;
        }
        if (best != null) {
            best.own = true;
            fall(best);
            best.guessed = false;
        }
        return best;
    }

    /** Trees that are whole again. @param grown says whether the player sees that this one is */
    void settle(long now, Predicate<Grown> grown) {
        for (var tree : trees) {
            if (tree.lastBack < 0 || now - tree.lastBack < SETTLED_MS) continue;
            if (tree.missing) {
                tree.lose();
            } else if (tree.back.size() >= Math.ceil(tree.gone.size() * MOST)) {
                var done = new Grown(tree, tree.firstBack - tree.fell, tree.lastBack - tree.fell, tree.gone.size() >= ENOUGH);
                tree.forget(grown.test(done));
            }
        }
    }
}
