package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.core.command.PromptClicks;
import io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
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
    /** The latest choices that answer with a click packet, by the text {@link PromptClicks#custom} gives them. */
    private static final Map<String, ClickEvent.Custom> CUSTOM = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ClickEvent.Custom> eldest) { return size() > 16; }
    };
    private static long customs;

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
                String command = command(style.getClickEvent());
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

    private static String command(ClickEvent event) {
        if (event instanceof ClickEvent.Custom custom) {
            return named(custom).orElseGet(() -> {
                String name = PromptClicks.custom(++customs);
                CUSTOM.put(name, custom);
                return name;
            });
        }
        if (!(event instanceof ClickEvent.RunCommand run)) return null;
        // Only this class hands out such a text.
        return run.command().startsWith(PromptClicks.custom(0).split(" ")[0]) ? null : run.command();
    }

    private static Optional<String> named(ClickEvent.Custom event) {
        return CUSTOM.entrySet().stream().filter(e -> e.getValue().equals(event)).map(Map.Entry::getKey).findFirst();
    }

    /** What a choice sends when it is not a command; {@code command} comes without its slash. */
    public static Optional<ClickEvent.Custom> custom(String command) {
        return Optional.ofNullable(CUSTOM.get("/" + command));
    }

    /** Every packet the client sends. Only an answer matters: a click in chat answers the prompt too. */
    public static void sent(Packet<?> packet) {
        if ((packet instanceof ServerboundCustomClickActionPacket || packet instanceof ServerboundChatCommandPacket said
                && PromptClicks.isAnswer(said.command())) && Minecraft.getInstance().isSameThread()) {
            NpcDialogueHost.answered();
        }
        if (packet instanceof ServerboundCustomClickActionPacket click && Minecraft.getInstance().isSameThread()) {
            if (prompts == null || failed) return;
            try {
                named(new ClickEvent.Custom(click.id(), click.payload())).ifPresent(name -> prompts.left(name.substring(1)));
            } catch (RuntimeException | LinkageError e) {
                fail(e);
            }
            return;
        }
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
