package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Answer;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import io.github.maltenn.skyblockultimate.core.command.PromptClicks;
import io.github.maltenn.skyblockultimate.platform.capture.PromptHook;
import io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * The answers to a question of the game: the number beside one in the NPC dialogue box, a click on it with the
 * chat open, or the Yes and No keys, both unbound by default. One physical press runs the server's own click
 * command of one answer once, through the shared gate, and only while the answers are in view.
 */
public final class PromptAnswerKeys implements NpcDialogueHost.Picker {
    private final SinglePress yes, no;
    private final PromptRegistry prompts;
    private final CommandSend sender;
    private final Alerts alerts;
    private final BooleanSupplier onSkyblock;
    private final NpcDialogueHost box;

    public PromptAnswerKeys(KeyMapping.Category category, PromptRegistry prompts, CommandSend sender, Alerts alerts,
                            BooleanSupplier onSkyblock, NpcDialogueHost box) {
        this.prompts = prompts;
        this.sender = sender;
        this.alerts = alerts;
        this.onSkyblock = onSkyblock;
        this.box = box;
        box.setPicker(this);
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
        boolean active = onSkyblock.getAsBoolean();
        boolean seen = box.ask(active ? prompts.asked().orElse(null) : null);
        prompts.tick(seen, active ? name(yes) : "", active ? name(no) : "");
        if (accept == decline || !seen || screen) return;
        tell(prompts.press(accept ? Answer.YES : Answer.NO, this::answer));
    }

    @Override
    public boolean key(int choice) {
        return tell(prompts.pick(choice, this::answer));
    }

    @Override
    public void click(int choice) {
        tell(prompts.click(choice, this::answer));
    }

    /** Whether the press did something. The answer itself shows when it takes another one. */
    private boolean tell(PromptRegistry.Press press) {
        if (press == PromptRegistry.Press.WAIT) alerts.urgent("Too fast, press again", 2);
        return press != PromptRegistry.Press.LOOK && press != PromptRegistry.Press.NOTHING;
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
