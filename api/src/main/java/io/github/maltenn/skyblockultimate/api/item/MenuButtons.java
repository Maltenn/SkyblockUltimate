package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Declarative controls. Only the platform owns input and command delivery. */
@Experimental
public interface MenuButtons {
    Subscription add(Id owner, Provider provider);
    Subscription onUsed(Id owner, Consumer<MenuButton> listener);
    void invalidate();

    /** Client thread, on menu changes and once per second. Empty means player inventory. */
    @Experimental
    @FunctionalInterface
    interface Provider {
        List<MenuButton> buttons(Optional<Menu> menu);
        default void closed() {}
        /** {@code top} (tabs on the menu) or {@code side} (a short list beside it). */
        default String layout() { return "top"; }
    }

    @Experimental
    enum State { NORMAL, CURRENT, DISABLED }

    /**
     * The platform sends {@code command} only after a deliberate left click by the player,
     * at most one per click, through the shared rate limit; CURRENT and DISABLED buttons never send.
     */
    @Experimental
    record MenuButton(String id, String label, String icon, String command, State state, boolean confirm) {
        private static final Pattern ID = Pattern.compile("[a-z][a-z0-9]*(?:_[a-z0-9]+)*");
        private static final Pattern ICON = Pattern.compile(
                "(?:[A-Z0-9_:]+|minecraft:[a-z0-9_.-]+)(?:\\|(?:[A-Z0-9_:]+|minecraft:[a-z0-9_.-]+))*");

        public MenuButton {
            if (id == null || !ID.matcher(id).matches())
                throw new IllegalArgumentException("Use a lower snake case id");
            if (unsafe(label) || label.isBlank() || label.length() > 24)
                throw new IllegalArgumentException("Label needs 1 to 24 plain characters");
            if (icon == null || !ICON.matcher(icon).matches())
                throw new IllegalArgumentException("Use a SkyBlock item id or minecraft:item");
            if (unsafe(command) || command.contains(";") || command.contains("&&"))
                throw new IllegalArgumentException("Use one plain command without ; or &&");
            command = command.strip();
            if (command.startsWith("/")) command = command.substring(1).strip();
            if (command.isEmpty() || command.startsWith("/") || command.length() > 256)
                throw new IllegalArgumentException("Command needs 1 to 256 characters");
            if (state == null) throw new IllegalArgumentException("Missing button state");
        }

        private static boolean unsafe(String value) {
            return value == null || value.contains("§") || value.chars().anyMatch(c ->
                    Character.isISOControl(c) || c == 0x2028 || c == 0x2029);
        }
    }
}
