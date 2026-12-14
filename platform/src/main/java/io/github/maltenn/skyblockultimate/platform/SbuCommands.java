package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

/**
 * The {@code /sbu} client command. {@code hud} opens the HUD editor; the developer tools: {@code status} shows what
 * the mod currently knows, {@code record start|stop} writes the fact stream to a file for tests.
 * These commands only print locally; nothing is sent to the server.
 */
final class SbuCommands {
    private SbuCommands() {
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> build(SkyblockUltimateClient mod) {
        return ClientCommands.literal("sbu")
                .then(ClientCommands.literal("status").executes(ctx -> status(ctx, mod)))
                .then(ClientCommands.literal("hud").executes(ctx -> {
                    mod.requestHudEditor();
                    return 1;
                }))
                .then(ClientCommands.literal("record")
                        .then(ClientCommands.literal("start").executes(ctx -> startRecording(ctx, mod)))
                        .then(ClientCommands.literal("stop").executes(ctx -> stopRecording(ctx, mod))))
                .then(ClientCommands.literal("notices").executes(ctx -> listNotices(ctx, mod))
                        .then(ClientCommands.literal("dismiss").executes(ctx -> {
                            int count = mod.notices().dismissAll();
                            say(ctx, count == 0 ? "No notices to dismiss" : "Dismissed " + count + " notice(s)");
                            return 1;
                        })))
                .then(ClientCommands.literal("guide").executes(ctx -> toggleGuide(ctx, mod))
                        .then(ClientCommands.literal("list").executes(ctx -> listGuide(ctx, mod)))
                        .then(ClientCommands.literal("reset").executes(ctx -> {
                            mod.guide().reset();
                            say(ctx, "Recording guide: progress cleared");
                            return 1;
                        })));
    }

    private static int status(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var session = mod.session();
        say(ctx, "Context: " + session.context());
        say(ctx, "Mod API location: " + session.location().map(Facts.Location::toString).orElse("none yet"));
        say(ctx, "Sidebar: " + session.scoreboard().title().plain() + " (" + session.scoreboard().lines().size()
                + " lines)");
        say(ctx, "Tab list: " + session.tabList().entries().size() + " entries");
        say(ctx, "Menu: " + session.menu().map(menu -> menu.title().plain()).orElse("none")
                + session.menuContents().map(c -> " (" + c.items().size() + " items)").orElse(""));
        say(ctx, "Action bar: " + session.actionBar().plain());
        say(ctx, "Facts: " + session.factsSeen() + " processed, " + mod.queue().dropped() + " dropped");
        say(ctx, "Hooks: " + CaptureHooks.watches());
        say(ctx, "Settings: " + mod.settingsFile().file()
                + (mod.settingsFile().hasUnsavedChanges() ? " (unsaved changes)" : ""));
        say(ctx, "HUD: " + mod.hud().runtime().widgets().size() + " widget(s), layout " + mod.hud().file()
                + ", " + mod.hud().frames() + " frames drawn");
        say(ctx, "Data: " + (mod.data() == null ? "not loaded" : mod.data().status()));
        say(ctx, "Items: " + mod.items().status());
        say(ctx, "Vanilla HUD: " + mod.hud().vanilla().state()
                + (mod.hud().vanilla().failures() > 0 ? ", " + mod.hud().vanilla().failures() + " failed measurement(s)" : ""));
        say(ctx, "Recording: " + (mod.recorder().isRecording() ? mod.recorder().file() : "off"));
        say(ctx, "Recording guide: " + mod.guide().guide().remaining().size() + " of "
                + mod.guide().guide().total() + " still to capture");
        return 1;
    }

    private static int listNotices(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var board = mod.notices().board();
        if (board.current().isEmpty()) {
            say(ctx, "No notices from the data repository");
            return 1;
        }
        for (var notice : board.current()) {
            say(ctx, NoticeHost.colour(notice.severity()) + notice.title() + "§r: " + notice.text()
                    + (board.isDismissed(notice) ? " §7(dismissed)" : ""));
        }
        return 1;
    }

    private static int startRecording(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        try {
            Path file = mod.recorder().start();
            say(ctx, "Recording to " + file);
            return 1;
        } catch (IOException e) {
            ctx.getSource().sendError(Component.literal("Could not start recording: " + e.getMessage()));
            return 0;
        }
    }

    private static int stopRecording(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        long count = mod.recorder().stop();
        say(ctx, "Recording stopped, " + count + " facts written to " + mod.recorder().file());
        return 1;
    }

    private static int toggleGuide(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        boolean on = mod.guide().toggle();
        say(ctx, "Recording guide " + (on ? "shown" : "hidden (it still shows while recording)")
                + ". Start recording with /sbu record start; items tick off as you visit them.");
        return 1;
    }

    private static int listGuide(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var guide = mod.guide().guide();
        var remaining = guide.remaining();
        say(ctx, "Still to capture: " + remaining.size() + " of " + guide.total());
        for (var item : remaining) {
            say(ctx, " - " + item.area() + ": " + item.hint() + (item.optional() ? " (if you can)" : ""));
        }
        return 1;
    }

    private static void say(CommandContext<FabricClientCommandSource> ctx, String text) {
        ctx.getSource().sendFeedback(Component.literal("[SBU] " + text));
    }
}
