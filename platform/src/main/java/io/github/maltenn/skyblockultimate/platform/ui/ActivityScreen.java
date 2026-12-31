package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.core.ui.page.ActivityPage;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;

/** What are you doing? One click picks it, and the key that opened this closes it again. */
public final class ActivityScreen extends PageScreen<ActivityPage> {
    private final KeyMapping key = KeyMapping.get("key.skyblockultimate.doing");

    public ActivityScreen(HudHost host, Doing doing, String island) {
        super("What are you doing?", host, new ActivityPage(doing, island), () -> null);
        page().onDone(this::onClose);
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().first();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (key != null && key.matches(event)) {
            if (!event.repeat()) onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
