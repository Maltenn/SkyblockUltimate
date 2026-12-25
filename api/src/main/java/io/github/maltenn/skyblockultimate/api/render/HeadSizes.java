package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Client-thread player head icon sizes in real slots. 100 keeps the vanilla size. */
@Experimental
public interface HeadSizes {
    int MIN = 50;
    int MAX = 200;

    /** Newest open handle controls both surfaces. Close it to restore the previous pair. */
    Handle show(int menus, int hotbar);

    /** Both slot draw paths have been observed and are healthy. */
    default boolean available() { return false; }

    @Experimental
    interface Handle extends Subscription {
        /** Replace both percentages without changing priority. */
        void set(int menus, int hotbar);
    }

    static int clamp(int percent) {
        return Math.clamp(percent, MIN, MAX);
    }
}
