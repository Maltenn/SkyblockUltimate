package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Unbound by default. One physical press sends the line on the Share card once, through the shared gate. */
public final class ShareOfferKey {
    private static final Logger LOG = LoggerFactory.getLogger(ShareOfferKey.class);
    private final ShareRegistry offers;
    private final CommandSend sender;
    private final Alerts alerts;
    private final BooleanSupplier active, cardShown;
    private KeyMapping key;
    private final PressOnce once = new PressOnce();
    private int ticks;

    /**
     * @param active on SkyBlock with the Share feature on
     * @param cardShown whether the player can see the Share card now
     */
    public ShareOfferKey(KeyMapping.Category category, ShareRegistry offers, CommandSend sender, Alerts alerts,
                         BooleanSupplier active, BooleanSupplier cardShown) {
        this.offers = offers;
        this.sender = sender;
        this.alerts = alerts;
        this.active = active;
        this.cardShown = cardShown;
        try {
            key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.share",
                    InputConstants.UNKNOWN.getValue(), category));
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Share key unavailable", e);
        }
    }

    public boolean registered() {
        return key != null;
    }

    /** A screen clears the mapping, so ask the keyboard itself: a held key must never count twice. */
    private boolean down() {
        if (key.isUnbound()) return false;
        var binding = KeyMappingHelper.getBoundKeyOf(key);
        return binding.getType() == InputConstants.Type.KEYBOARD
                ? InputConstants.isKeyDown(binding.getValue()) : key.isDown();
    }

    public void tick(Minecraft client) {
        if (key == null) return;
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        boolean fresh = once.fresh(pressed, client.gui.screen() != null, this::down);
        if (fresh || ticks++ % 10 == 0) {
            offers.setKey(key.isUnbound() || !active.getAsBoolean() ? null
                    : key.getTranslatedKeyMessage().getString());
        }
        if (!fresh || client.player == null || client.gui.hud.isHidden()
                || !active.getAsBoolean()) return;
        switch (offers.press(cardShown.getAsBoolean(), command -> sender.send(command, "Share key", ""))) {
            case LOOK -> offers.next().ifPresent(next -> alerts.line(next.key() + " again sends to "
                    + next.channel().place() + ": " + next.text(), 5));
            case NOTHING -> alerts.line("Nothing to share now", 2);
            case WAIT -> alerts.line("Too fast, press again", 2);
            case SENT -> { }
        }
    }
}
