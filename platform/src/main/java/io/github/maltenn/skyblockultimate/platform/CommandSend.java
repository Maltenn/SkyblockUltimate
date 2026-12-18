package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.keys.KeyGate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

/** The sole delivery point for physical command keys and menu clicks. Never queues. */
public final class CommandSend {
    private final KeyGate gate;
    private final BooleanSupplier onHypixel;
    private final Logger log;
    Consumer<String> sink = command -> Minecraft.getInstance().player.connection.sendCommand(command);

    CommandSend(Settings settings, BooleanSupplier onHypixel, Logger log) {
        gate = new KeyGate(() -> settings.get(KeyBook.MIN_GAP));
        this.onHypixel = onHypixel;
        this.log = log;
    }

    public boolean send(String command, String source, String suffix) {
        String text = CommandKeys.normalize(command);
        if (text.isEmpty() || !onHypixel.getAsBoolean() || Minecraft.getInstance().player == null
                || !gate.allow(System.currentTimeMillis())) return false;
        sink.accept(text);
        log.info("{} sent /{}{}", source, text, suffix);
        return true;
    }
}
