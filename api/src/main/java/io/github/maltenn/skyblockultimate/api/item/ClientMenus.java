package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;

/** Client-thread chest screens with no server container or inventory transfers. */
@Experimental
public interface ClientMenus {
    /** Opens a model until closed. Empty if busy or no player exists. */
    Optional<Subscription> open(Id owner, Model model);

    /** A local chest and its input callbacks, all on the client thread. */
    @Experimental
    interface Model {
        /** Plain display title. */
        String title();
        /** Number of nine-slot rows, from one to six. */
        int rows();
        /** Change whenever the title, size or contents change. */
        long version();
        /** Snapshot of chest slots only, numbered from zero. */
        List<MenuItem> items();
        /** Plain left (0) or right (1) click on a chest slot. */
        void click(int slot, int button);
        /** Optional single command for a deliberate left click, instead of local click handling. */
        default Optional<String> command(int slot) { return Optional.empty(); }
        /** Advances one tick while open. */
        default void tick() {}
        /** Optional mark for hosts that support slot decorations. */
        default Optional<SlotDecoration> hint(int slot) { return Optional.empty(); }
        /** Called once when the screen is dismissed or replaced. */
        void closed();
    }
}
