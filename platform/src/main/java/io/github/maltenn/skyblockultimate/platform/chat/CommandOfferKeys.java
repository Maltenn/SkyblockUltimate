package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Keys;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Kind;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Accept the party invite, and send the refused command again. Two keys, both unbound by default. One
 * physical press sends one command through the shared gate, and only while the card that names it is in view.
 */
public final class CommandOfferKeys {
    private final SinglePress accept, again;
    private final CommandOfferRegistry offers;
    private final CommandSend sender;
    private final Alerts alerts;
    private final BooleanSupplier onSkyblock;
    private final Predicate<Id> cardShown;

    public CommandOfferKeys(KeyMapping.Category category, CommandOfferRegistry offers, CommandSend sender, Alerts alerts,
                            BooleanSupplier onSkyblock, Predicate<Id> cardShown) {
        this.offers = offers;
        this.sender = sender;
        this.alerts = alerts;
        this.onSkyblock = onSkyblock;
        this.cardShown = cardShown;
        accept = new SinglePress("accept_invite", category);
        again = new SinglePress("send_again", category);
    }

    public boolean registered() {
        return accept.registered() && again.registered();
    }

    public void tick(Minecraft client) {
        // Always read both, so a press made over a screen or without an offer is gone, not kept for later.
        boolean screen = client.gui.screen() != null;
        boolean first = accept.fresh(screen), second = again.fresh(screen);
        boolean active = onSkyblock.getAsBoolean();
        // One key for both would be two commands from one press, so it does neither and no card names it.
        boolean clash = name(accept).equals(name(again));
        offers.keys(active ? new Keys(clash ? "" : name(accept), clash ? "" : name(again)) : null);
        boolean view = active && !screen && client.player != null && !client.gui.hud.isHidden();
        look(Kind.ACCEPT_INVITE, view);
        look(Kind.INVITE, view);
        look(Kind.SEND_AGAIN, view);
        if (first == second || clash || !view) return;
        press(second ? Kind.SEND_AGAIN : offers.offering(Kind.INVITE).isPresent() ? Kind.INVITE : Kind.ACCEPT_INVITE);
    }

    private void look(Kind kind, boolean view) {
        var card = offers.offering(kind);
        offers.seen(kind, view && card.isPresent() && cardShown.test(card.get()));
    }

    private void press(Kind kind) {
        switch (offers.press(kind, command -> sender.send(command, "Offer key", ""))) {
            case WAIT -> alerts.urgent("Too early, press again", 2);
            case SENT, LOOK, NOTHING -> { }
        }
    }

    private static String name(SinglePress key) {
        String name = key.name();
        return name == null ? "" : name;
    }
}
