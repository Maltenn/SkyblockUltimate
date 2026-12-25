package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.FeatureManager;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsReport;
import java.util.List;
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
                .then(ClientCommands.literal("retry").executes(ctx -> retry(ctx, mod)))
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
                var buttons = Component.empty().append(button("short", report.shortText()))
                        .append(" ").append(button("full", report.fullText()));
                if (!failed(mod).isEmpty()) {
                    buttons.append(" ").append(Component.literal("[Try failed features again]").withStyle(style ->
                            style.withClickEvent(new ClickEvent.RunCommand("/sbu diagnostics retry"))));
                }
                source.sendFeedback(buttons);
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

    private static List<Id> failed(SkyblockUltimateClient mod) {
        return mod.kernel().features().health().stream().filter(h -> h.state() == FeatureState.FAILED)
                .map(FeatureManager.FeatureHealth::id).toList();
    }

    /** Another start for every feature that stopped after errors, without a restart of the game. */
    private static int retry(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var failed = failed(mod);
        failed.forEach(mod.kernel().features()::resetFailure);
        var still = failed(mod);
        ctx.getSource().sendFeedback(Component.literal(failed.isEmpty() ? "No feature has failed."
                : still.isEmpty() ? "Started again: " + names(failed)
                : "Still failing: " + names(still) + ". Copy the report with /sbu diagnostics."));
        return failed.size() - still.size();
    }

    private static String names(List<Id> ids) {
        return ids.stream().map(Id::value).collect(java.util.stream.Collectors.joining(", "));
    }

    private static Component button(String kind, String text) {
        return Component.literal("[Copy " + kind + "]")
                .withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(text)));
    }
}
