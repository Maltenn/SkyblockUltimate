package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.core.command.PromptClicks;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import org.slf4j.LoggerFactory;

/**
 * Reads the click commands of prompts where the server's chat packet arrives. Fabric's message events
 * also carry lines that this or another mod wrote on the client, and those must never supply a command.
 * Without the packet hook there are simply no commands, so the answer keys stay off.
 */
public final class PromptHook {
    private static PromptRegistry prompts;
    private static CommandOfferRegistry offers;
    private static boolean offersFailed;
    private static boolean seen, failed;

    private PromptHook() {}

    public static void install(PromptRegistry registry, CommandOfferRegistry commands) {
        prompts = registry;
        offers = commands;
    }

    /** Whether a server line has come through the packet hook since the game started. */
    public static boolean seen() {
        return seen;
    }

    /** One system chat packet, on the client thread, just before the game shows it. */
    public static void serverLine(Component message) {
        seen = true;
        if (prompts == null || failed) return;
        try {
            var texts = new ArrayList<String>();
            var commands = new ArrayList<String>();
            message.<Boolean>visitUnbounded((style, text) -> {
                String command = style.getClickEvent() instanceof ClickEvent.RunCommand run ? run.command() : null;
                ChatFilterHook.splitLegacy(style, text, texts, new ArrayList<>());
                while (commands.size() < texts.size()) commands.add(command);
                return Optional.empty();
            }, Style.EMPTY);
            if (commands.stream().allMatch(java.util.Objects::isNull)) return;
            var choices = PromptClicks.read(texts, commands);
            if (!choices.isEmpty()) prompts.received(GameTexts.plain(message), choices);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** Every packet the client sends. Only a command matters: a click in chat answers the prompt too. */
    public static void sent(Packet<?> packet) {
        if (!(packet instanceof ServerboundChatCommandPacket command)
                || !Minecraft.getInstance().isSameThread()) return;
        if (offers != null && !offersFailed) {
            try {
                offers.left(command.command());
            } catch (RuntimeException | LinkageError e) {
                offersFailed = true;
                LoggerFactory.getLogger("skyblockultimate").warn("Command offers unavailable", e);
            }
        }
        if (prompts == null || failed) return;
        try {
            prompts.left(command.command());
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private static void fail(Throwable e) {
        failed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Prompt answers unavailable", e);
    }
}
