package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Answer;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import io.github.maltenn.skyblockultimate.core.command.PromptClicks;
import io.github.maltenn.skyblockultimate.platform.capture.PromptHook;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Yes and No for the question on the Confirmation prompts card, both unbound by default. Two keys, so
 * no press ever has to be interpreted. One physical press runs the server's own click command once,
 * through the shared gate, and only while the card is in view.
 */
public final class PromptAnswerKeys {
    private final SinglePress yes, no;
    private final PromptRegistry prompts;
    private final CommandSend sender;
    private final Alerts alerts;
    private final BooleanSupplier onSkyblock;
    private final Predicate<Id> cardShown;

    public PromptAnswerKeys(KeyMapping.Category category, PromptRegistry prompts, CommandSend sender, Alerts alerts,
                            BooleanSupplier onSkyblock, Predicate<Id> cardShown) {
        this.prompts = prompts;
        this.sender = sender;
        this.alerts = alerts;
        this.onSkyblock = onSkyblock;
        this.cardShown = cardShown;
        yes = new SinglePress("prompt_yes", category);
        no = new SinglePress("prompt_no", category);
    }

    public boolean registered() {
        return yes.registered() && no.registered();
    }

    public void tick(Minecraft client) {
        // Always read both, so a press made over a screen or without a question is gone, not kept for later.
        boolean screen = client.gui.screen() != null;
        boolean accept = yes.fresh(screen), decline = no.fresh(screen);
        var asking = prompts.asking();
        boolean seen = asking.isPresent() && client.player != null && client.gui.screen() == null
                && !client.gui.hud.isHidden() && cardShown.test(asking.get());
        boolean active = onSkyblock.getAsBoolean();
        // Named before a question comes, so its title knows at once whether a key can answer it.
        prompts.tick(seen, active ? name(yes) : "", active ? name(no) : "");
        if (accept == decline || !seen || !active) return;
        switch (prompts.press(accept ? Answer.YES : Answer.NO, command -> answer(command))) {
            case WAIT -> alerts.urgent("Too fast, press again", 2);
            // The card itself shows what the next press does.
            case SENT, LOOK, AGAIN, NOTHING -> { }
        }
    }

    private boolean answer(String command) {
        if (!PromptClicks.isCustom(command)) return sender.send(command, "Prompt key", "");
        // One that is forgotten by now sends nothing: its stand-in is no command the server knows.
        return PromptHook.custom(command).map(click -> sender.click(click, "Prompt key")).orElse(false);
    }

    private static String name(SinglePress key) {
        String name = key.name();
        return name == null ? "" : name;
    }
}
