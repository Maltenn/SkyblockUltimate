package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Unbound by default. One physical press sends the line on the Share card once, through the shared gate. */
public final class ShareOfferKey {
    private final ShareRegistry offers;
    private final CommandSend sender;
    private final Alerts alerts;
    private final BooleanSupplier active, cardShown;
    private final SinglePress key;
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
        key = new SinglePress("share", category);
    }

    public boolean registered() {
        return key.registered();
    }

    public void tick(Minecraft client) {
        if (!key.registered()) return;
        boolean fresh = key.fresh();
        if (fresh || ticks++ % 10 == 0) {
            offers.setKey(active.getAsBoolean() ? key.name() : null);
        }
        if (!fresh || client.gui.screen() != null || client.player == null || client.gui.hud.isHidden()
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
