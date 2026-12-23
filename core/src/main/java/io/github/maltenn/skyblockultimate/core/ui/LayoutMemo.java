package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The rows laid out last time, for a tree that is built again with most of its rows the same instances. An element
 * never changes, so its layout follows from the constraints and the text widths alone: {@link #clear} when a width may
 * have changed. Holds what the last two layouts used. Client thread only.
 */
public final class LayoutMemo {
    /** A row is measured, stretched to its card and, below a minimum width, stretched once more. */
    private static final int SIZES = 3;

    private static final class Known {
        private final Constraints[] sizes = new Constraints[SIZES];
        private final LayoutNode[] nodes = new LayoutNode[SIZES];
        private int next;
    }

    private Map<Element, Known> used = new IdentityHashMap<>();
    private Map<Element, Known> before = new IdentityHashMap<>();

    /** Call before a tree is laid out: rows the last one did not use are forgotten. */
    public void begin() {
        var unused = before;
        before = used;
        used = unused;
        used.clear();
    }

    public void clear() {
        used.clear();
        before.clear();
    }

    LayoutNode get(Element row, Constraints c) {
        Known known = used.get(row);
        if (known == null) {
            known = before.get(row);
            if (known == null) return null;
            used.put(row, known);
        }
        for (int i = 0; i < SIZES; i++) {
            if (c.equals(known.sizes[i])) return known.nodes[i];
        }
        return null;
    }

    void put(Element row, Constraints c, LayoutNode node) {
        Known known = used.get(row);
        if (known == null) {
            known = new Known();
            used.put(row, known);
        }
        known.sizes[known.next] = c;
        known.nodes[known.next] = node;
        known.next = (known.next + 1) % SIZES;
    }
}
