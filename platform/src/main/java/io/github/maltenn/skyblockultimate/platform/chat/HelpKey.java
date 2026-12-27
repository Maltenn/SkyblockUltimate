package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.command.HelpRegistry;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Does what a feature offers, on one press or on one click in chat, through the shared gate. Unbound by default. */
public final class HelpKey {
    private final HelpRegistry offers;
    private final CommandSend sender;
    private final Alerts alerts;
    private final BooleanSupplier active;
    private final SinglePress key;
    private int ticks;

    public HelpKey(KeyMapping.Category category, HelpRegistry offers, CommandSend sender, Alerts alerts,
                   BooleanSupplier active) {
        this.offers = offers;
        this.sender = sender;
        this.alerts = alerts;
        this.active = active;
        key = new SinglePress("help", category);
    }

    public boolean registered() {
        return key.registered();
    }

    public void tick(Minecraft client) {
        if (!key.registered()) return;
        boolean fresh = key.fresh(client.gui.screen() != null);
        if (fresh || ticks++ % 10 == 0) offers.setKey(key.name());
        if (!fresh || client.player == null || !active.getAsBoolean()) return;
        say(offers.press(command -> sender.send(command, "Help key", "")));
    }

    /** The button of a chat line, which runs {@code /sbu do <number>}. */
    public void click(int number) {
        if (!active.getAsBoolean()) return;
        say(offers.click(number, command -> sender.send(command, "Chat button", "")));
    }

    private void say(HelpRegistry.Result result) {
        switch (result) {
            case NOTHING -> alerts.urgent("Nothing to do now", 2);
            case WAIT -> alerts.urgent("Too fast, try again", 2);
            case SENT -> { }
        }
    }
}
