package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.command.CommandAliases.Use;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.core.command.CommandAliasRegistry;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AliasHost {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static boolean reported;
    static Consumer<String> observer;

    private AliasHost() {}

    public static void register(GameSession session, CommandAliasRegistry registry) {
        ClientSendMessageEvents.MODIFY_COMMAND.register(command ->
                decide(command, session.context().onSkyblock(), AliasHost::declared, registry));
        ClientSendMessageEvents.COMMAND.register(command -> {
            if (observer != null) observer.accept(command);
        });
    }

    /** The integrated client test observes the final Fabric event without intercepting the send. */
    public static Subscription observeForTest(Consumer<String> action) {
        var previous = observer;
        observer = action;
        return () -> observer = previous;
    }

    public static boolean declared(String name) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return true;
        // 26.4 hides the dispatcher. An empty parse exposes its current root without
        // parsing the alias or treating a matching argument node as a declared name.
        var empty = connection.commandSuggestions().parse("", connection.getSuggestionsProvider());
        return empty.parseResults().getContext().getRootNode().getChild(name) != null;
    }

    public static String decide(String command, boolean onSkyblock, Predicate<String> declared,
                                CommandAliasRegistry registry) {
        if (!onSkyblock) return command;
        try {
            int space = command.indexOf(' ');
            String word = space < 0 ? command : command.substring(0, space);
            String name = word.toLowerCase(Locale.ROOT);
            if (name.equals("sbu") || declared.test(name) || (!word.equals(name) && declared.test(word))) return command;
            String rest = space < 0 ? "" : command.substring(space);
            var answer = registry.replace(name, rest);
            if (answer.isEmpty()) return command;
            String sent = answer.get();
            LOG.info("Alias /{} sent /{}", command, sent);
            registry.used(new Use(command, sent));
            return sent;
        } catch (RuntimeException | LinkageError | AssertionError e) {
            if (!reported) {
                reported = true;
                LOG.warn("Alias unavailable, keeping typed command", e);
            }
            return command;
        }
    }
}
