package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.command.WarpPlace;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Uses the warp that Warp suggestions found, on one press: one command, through the shared gate. Unbound by default.
 * Nothing about it is on the screen (Marc, 2026-12-28).
 */
public final class SuggestedWarpKey {
    private static final ValueKey<String> SUGGESTION = ValueKey.of("world.warp_suggestion", String.class);

    private final SinglePress key;
    private final Values values;
    private final CommandSend sender;
    private final Alerts alerts;
    private final BooleanSupplier onSkyblock;

    public SuggestedWarpKey(KeyMapping.Category category, Values values, CommandSend sender, Alerts alerts,
                            BooleanSupplier onSkyblock) {
        this.values = values;
        this.sender = sender;
        this.alerts = alerts;
        this.onSkyblock = onSkyblock;
        key = new SinglePress("suggested_warp", category);
    }

    public boolean registered() {
        return key.registered();
    }

    public void tick(Minecraft client) {
        boolean fresh = key.fresh(client.gui.screen() != null);
        if (!fresh || client.player == null || !onSkyblock.getAsBoolean()) return;
        var command = values.get(SUGGESTION).flatMap(SuggestedWarpKey::command);
        if (command.isEmpty()) alerts.urgent("No warp is quicker", 2);
        else if (!sender.send(command.get(), "Suggested warp key", "")) alerts.urgent("Too fast, try again", 2);
    }

    /** The command for a suggested warp; empty for a word that is no warp we know. */
    static Optional<String> command(String warp) {
        String command = "warp " + warp;
        return WarpPlace.of(command).map(place -> command);
    }
}
