package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.github.maltenn.skyblockultimate.core.command.CommandHelp;
import io.github.maltenn.skyblockultimate.core.command.CommandTable;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/** What every {@code /sbu} word shares: an answer to anything typed after it, clickable lines and tab completion. */
final class CommandTree {
    /** What Minecraft shows as the next thing to type after a complete command. */
    static final String REST = "nothing more";

    private CommandTree() {
    }

    /** Every word answers also when something is missing or wrong, instead of "Unknown or incomplete command". */
    static LiteralArgumentBuilder<FabricClientCommandSource> finish(LiteralArgumentBuilder<FabricClientCommandSource> sbu) {
        for (var child : List.copyOf(sbu.getArguments())) {
            if (!(child instanceof LiteralCommandNode<?>)) continue;
            var copy = child.createBuilder();
            fill(copy, child.getChildren());
            sbu.then(copy); // Brigadier joins it with the child of the same name
        }
        return sbu;
    }

    private static void fill(ArgumentBuilder<FabricClientCommandSource, ?> to,
                             Iterable<CommandNode<FabricClientCommandSource>> children) {
        if (to.getCommand() == null) to.executes(CommandTree::wrong);
        boolean text = false;
        for (var child : children) {
            text |= child instanceof ArgumentCommandNode<?, ?> node && node.getType() instanceof StringArgumentType type
                    && type.getType() == StringArgumentType.StringType.GREEDY_PHRASE;
            var copy = child.createBuilder();
            fill(copy, child.getChildren());
            to.then(copy);
        }
        if (!text) {
            to.then(ClientCommands.argument(REST, StringArgumentType.greedyString()).executes(CommandTree::wrong));
        }
    }

    private static int wrong(CommandContext<FabricClientCommandSource> ctx) {
        String line = ctx.getInput().strip();
        return answer(ctx, CommandHelp.wrong(line.substring(line.indexOf(' ') + 1)));
    }

    /** Shows it in chat. A click fills in the command it names. */
    static int answer(CommandContext<FabricClientCommandSource> ctx, CommandHelp.Answer answer) {
        ctx.getSource().sendFeedback(clickable("[SBU] " + answer.text(), answer.fill(), ""));
        return 0;
    }

    static MutableComponent clickable(String text, String fill, String hover) {
        var part = Component.literal(text);
        if (fill.isEmpty()) return part;
        return part.withStyle(style -> {
            var linked = style.withClickEvent(new ClickEvent.SuggestCommand(fill));
            return hover.isEmpty() ? linked : linked.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover)));
        });
    }

    static Component line(CommandHelp.Line line) {
        var out = Component.literal("");
        for (var part : line.parts()) {
            out.append(part.fill().isEmpty() ? Component.literal(part.text()).withStyle(ChatFormatting.GRAY)
                    : clickable(part.text(), part.fill(), part.hover()));
        }
        return out;
    }

    /** The fixed words that can follow a command whose words are read elsewhere. */
    static SuggestionProvider<FabricClientCommandSource> words(String word) {
        return (ctx, builder) -> {
            CommandTable.suggest(word, builder.getRemaining()).forEach(builder::suggest);
            return builder.buildFuture();
        };
    }
}
