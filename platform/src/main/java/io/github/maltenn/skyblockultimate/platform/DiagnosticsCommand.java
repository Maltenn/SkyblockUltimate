package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsReport;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class DiagnosticsCommand {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private enum View { CHAT, FULL, SHORT, SEARCH }

    private DiagnosticsCommand() {}

    static void register(SkyblockUltimateClient mod) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(build(mod)));
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> build(SkyblockUltimateClient mod) {
        return CommandTree.finish(ClientCommands.literal("sbu").then(ClientCommands.literal("diagnostics")
                .executes(ctx -> show(ctx, mod, View.CHAT))
                .then(ClientCommands.literal("copy")
                        .executes(ctx -> show(ctx, mod, View.FULL))
                        .then(ClientCommands.literal("short").executes(ctx -> show(ctx, mod, View.SHORT))))
                .then(ClientCommands.literal("search").then(ClientCommands.argument("word", StringArgumentType.greedyString())
                        .executes(ctx -> show(ctx, mod, View.SEARCH))))));
    }

    private static int show(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod,
            View view) {
        var source = ctx.getSource();
        try {
            DiagnosticsReport report = new DiagnosticsGather(mod).report();
            if (view == View.SEARCH) {
                var lines = report.search(StringArgumentType.getString(ctx, "word"));
                if (lines.isEmpty()) {
                    source.sendFeedback(Component.literal("[SBU] Nothing about \""
                            + StringArgumentType.getString(ctx, "word") + "\" in the report. See /sbu diagnostics"));
                    return 0;
                }
                Minecraft.getInstance().keyboardHandler.setClipboard(String.join("\n", lines));
                lines.stream().limit(15).forEach(line -> source.sendFeedback(Component.literal(line)));
            } else if (view == View.FULL || view == View.SHORT) {
                boolean brief = view == View.SHORT;
                String text = brief ? report.shortText() : report.fullText();
                Minecraft.getInstance().keyboardHandler.setClipboard(text);
                source.sendFeedback(Component.literal("[SBU] Copied the " + (brief ? "short" : "full") + " report ("
                        + text.lines().count() + " lines). Paste it into #support or a GitHub issue."));
            } else {
                report.chatLines().forEach(line -> source.sendFeedback(Component.literal(line)));
                source.sendFeedback(Component.empty().append(button("short", report.shortText()))
                        .append(" ").append(button("full", report.fullText())));
                source.sendFeedback(CommandTree.clickable("Look for one thing: /sbu diagnostics search prices",
                        "/sbu diagnostics search ", ""));
            }
            return 1;
        } catch (RuntimeException | LinkageError | AssertionError e) {
            LOG.error("Skyblock Ultimate could not make the report", e);
            source.sendError(Component.literal("[SBU] The report could not be made. Please send us the file logs/latest.log"));
            return 0;
        }
    }

    private static Component button(String kind, String text) {
        return Component.literal("[Copy " + kind + "]")
                .withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(text)));
    }
}
