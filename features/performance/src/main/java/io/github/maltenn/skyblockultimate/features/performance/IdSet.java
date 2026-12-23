package io.github.maltenn.skyblockultimate.features.performance;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Entity ids collected again on every read. The same ids give the same set object, without boxing any of them. */
final class IdSet {
    private int[] next = new int[16];
    private int size;
    private int[] last = {};
    private Set<Integer> taken = Set.of();

    void add(int id) {
        if (size == next.length) next = Arrays.copyOf(next, size * 2);
        next[size++] = id;
    }

    /** What was added since the last call, in any order. */
    Set<Integer> take() {
        Arrays.sort(next, 0, size);
        int count = 0;
        for (int i = 0; i < size; i++) {
            if (count == 0 || next[count - 1] != next[i]) next[count++] = next[i];
        }
        size = 0;
        if (Arrays.equals(next, 0, count, last, 0, last.length)) return taken;
        last = Arrays.copyOf(next, count);
        var ids = new HashSet<Integer>(count * 2);
        for (int id : last) ids.add(id);
        return taken = Set.copyOf(ids);
    }
}
