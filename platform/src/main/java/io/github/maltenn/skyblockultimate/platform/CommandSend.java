package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.keys.KeyGate;
import io.github.maltenn.skyblockultimate.core.keys.WarpHold;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import org.slf4j.Logger;

/** The sole delivery point for physical command keys and menu clicks. Never queues. */
public final class CommandSend {
    private final KeyGate gate;
    private final BooleanSupplier onHypixel;
    private final Logger log;
    private final WarpHold hold = new WarpHold();
    private final Supplier<Optional<String>> held;
    private final Consumer<String> ask;
    Consumer<String> sink = command -> Minecraft.getInstance().player.connection.sendCommand(command);
    BooleanSupplier playing = () -> Minecraft.getInstance().player != null;

    /**
     * @param held a rare mob of the player's in a cocoon, which a warp would leave behind
     * @param ask shows one line
     */
    CommandSend(Settings settings, BooleanSupplier onHypixel, Supplier<Optional<String>> held, Consumer<String> ask, Logger log) {
        gate = new KeyGate(() -> settings.get(KeyBook.MIN_GAP));
        this.onHypixel = onHypixel;
        this.held = held;
        this.ask = ask;
        this.log = log;
    }

    public boolean send(String command, String source, String suffix) {
        return send(command, source, suffix, false);
    }

    /** For a screen, which covers the line on the HUD: what the player has to do first goes to {@code ask} instead. */
    public boolean send(String command, String source, Consumer<String> ask) {
        return send(command, source, "", false, ask);
    }

    /** Answers a question of the server that is no command, as a click on it in chat does. One packet, same gate. */
    public boolean click(ClickEvent.Custom event, String source) {
        var player = Minecraft.getInstance().player;
        if (!onHypixel.getAsBoolean() || player == null || !gate.allow(System.currentTimeMillis())) return false;
        player.connection.send(new ServerboundCustomClickActionPacket(event.id(), event.payload()));
        log.info("{} answered {}", source, event.id());
        return true;
    }

    /** @param confirmed whether the player was already asked about this one */
    public boolean send(String command, String source, String suffix, boolean confirmed) {
        return send(command, source, suffix, confirmed, ask);
    }

    private boolean send(String command, String source, String suffix, boolean confirmed, Consumer<String> ask) {
        String text = CommandKeys.normalize(command);
        if (text.isEmpty() || !onHypixel.getAsBoolean() || !playing.getAsBoolean()) return false;
        long now = System.currentTimeMillis();
        var mob = held.get();
        if (!confirmed && hold.stop(text, mob, now)) {
            ask.accept(mob.orElseThrow() + " cocooned · press again to warp");
            return false;
        }
        if (!gate.allow(now)) return false;
        sink.accept(text);
        log.info("{} sent /{}{}", source, text, suffix);
        return true;
    }
}
