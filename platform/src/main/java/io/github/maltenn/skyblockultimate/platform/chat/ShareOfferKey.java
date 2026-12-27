package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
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
    /** How long the card may take to come up before the line stands in for it. */
    private static final int CARD_TICKS = 5;
    private int look;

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

    /** The exact line for a player who hid the Share card: what you see is what you send. */
    static String again(ShareOffers.Next next) {
        return next.key() + " again, to " + next.channel().place() + ": " + next.text();
    }

    public boolean registered() {
        return key.registered();
    }

    public void tick(Minecraft client) {
        if (!key.registered()) return;
        // The card says it all; only when none came up does the line stand above the action bar.
        if (look > 0 && --look == 0 && active.getAsBoolean() && !cardShown.getAsBoolean()) {
            offers.next().ifPresent(next -> alerts.urgent(again(next), 5));
        }
        boolean fresh = key.fresh(client.gui.screen() != null);
        if (fresh || ticks++ % 10 == 0) {
            offers.setKey(active.getAsBoolean() ? key.name() : null);
        }
        if (!fresh || client.player == null || client.gui.hud.isHidden()
                || !active.getAsBoolean()) return;
        look = 0;
        switch (offers.press(cardShown.getAsBoolean(), command -> sender.send(command, "Share key", ""))) {
            case LOOK -> look = CARD_TICKS;
            case NOTHING -> alerts.urgent("Nothing to share now", 2);
            case WAIT -> alerts.urgent("Too fast, press again", 2);
            case SENT -> { }
        }
    }
}
