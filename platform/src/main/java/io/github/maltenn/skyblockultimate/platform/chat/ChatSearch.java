package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.input.KeyEvent;

/** The way into the chat search from the open chat: the glass beside the tabs, and Ctrl+F. Client thread only. */
public final class ChatSearch {
    private static Consumer<String> opener;
    private static boolean active;

    private ChatSearch() {}

    /** @param open opens the search over the chat; told what the player has typed in the chat box so far */
    public static void install(Consumer<String> open) {
        opener = open;
    }

    static FeatureDescriptor feature() {
        Feature feature = context -> {
            active = true;
            context.own(() -> active = false);
        };
        return new FeatureDescriptor(Id.of("chat.search"), Scope.always(), RulesRating.SAFE, true, () -> feature, List::of);
    }

    public static boolean on() {
        return active && opener != null;
    }

    public static boolean open(String typed) {
        if (!on()) return false;
        opener.accept(typed);
        return true;
    }

    /** Whether this key press asks for the search. */
    public static boolean key(KeyEvent event) {
        return on() && event.key() == InputConstants.KEY_F && event.hasControlDown() && !event.hasShiftDown()
                && !event.hasAltDown();
    }
}
