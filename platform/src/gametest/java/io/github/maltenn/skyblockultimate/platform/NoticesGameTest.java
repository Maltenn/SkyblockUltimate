package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.data.Notice;
import io.github.maltenn.skyblockultimate.core.data.VersionRange;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.net.PrivacyDeskGameTest;
import io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Notices, {@code /sbu privacy}, tracker, rule and cost as typed, and where Space may move an NPC's dialogue on. */
final class NoticesGameTest {
    private static final Id PANEL = Id.of("sbu.data_notices");
    private static final Id TRACKER = Id.of("gametest.count");
    private static final String RULE = "gametestrule";
    private static final ValueKey<String> BOSS = ValueKey.of("slayer.boss", String.class);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    NoticesGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        notices();
        expect("privacy", "There is no online service yet");
        expect("privacy agree", "There is no online service yet");
        PrivacyDeskGameTest.run(context, check);
        tracker();
        rule();
        cost();
        space();
    }

    private void notices() {
        var before = client(() -> mod.notices().board().current());
        var info = notice("info", Notice.Severity.INFO, "Test info", "Only in chat.");
        var warning = notice("warning", Notice.Severity.WARNING, "Test warning",
                "This text is long enough to need more than one line on the panel, so it has to be wrapped before it is drawn.");
        var critical = notice("critical", Notice.Severity.CRITICAL, "Test problem", "Please update.");
        try {
            context.runOnClient(c -> {
                c.gui.hud.getChat().clearMessages(false);
                mod.notices().update(List.of(info));
            });
            context.waitTicks(3);
            check.accept("news is told in chat, not on a panel", heard("[Test info]") && !client(() -> panel()));
            context.runOnClient(c -> mod.notices().update(List.of(info, warning, critical)));
            check.accept("a warning stays on the screen", until(this::panel));
            check.accept("both are told with the way to dismiss them", heard("[Test warning]") && heard("[Test problem]")
                    && heard("/sbu notices dismiss"));
            String text = client(() -> mod.hud().runtime().text(PANEL));
            check.accept("the panel holds the warnings only " + text, text.contains("Test warning") && text.contains("Please update.")
                    && text.contains("/sbu notices dismiss") && !text.contains("Test info"));
            context.waitTicks(20); // faded in
            check.accept("the panel is whole on the screen", client(() -> {
                var at = mod.hud().runtime().drawnRects().get(PANEL);
                var window = Minecraft.getInstance().getWindow();
                return at != null && at.x() >= 0 && at.y() >= 0 && at.right() <= window.getGuiScaledWidth()
                        && at.bottom() <= window.getGuiScaledHeight();
            }));
            context.takeScreenshot("sbu-notices");
            context.runOnClient(c -> {
                c.gui.hud.getChat().clearMessages(false);
                mod.notices().update(List.of(info, warning, critical));
            });
            context.waitTicks(3);
            check.accept("the same data again says nothing", !heard("[Test"));
            var list = CommandsGameTest.answers(context, "notices");
            check.accept("/sbu notices lists all " + list, list.size() == 3 && list.stream().noneMatch(l -> l.contains("dismissed")));
            expect("notices dismiss", "Hid 3 notices");
            check.accept("the panel goes", until(() -> !panel()));
            expect("notices dismiss", "No notices to hide");
            list = CommandsGameTest.answers(context, "notices");
            check.accept("the list still has them " + list, list.size() == 3 && list.stream().allMatch(l -> l.contains("(dismissed)")));
            var file = FabricLoader.getInstance().getConfigDir().resolve("skyblockultimate").resolve("dismissed_notices.json");
            check.accept("they stay dismissed after a restart", until(() -> {
                try {
                    return Files.exists(file) && Files.readString(file).contains(critical.id().value());
                } catch (IOException e) {
                    return false;
                }
            }));
            context.runOnClient(c -> mod.notices().update(List.of(warning)));
            context.waitTicks(3);
            check.accept("a dismissed one does not come back", !client(() -> panel()));
            context.runOnClient(c -> mod.notices().update(List.of()));
            expect("notices", "No news from us");
        } finally {
            context.runOnClient(c -> mod.notices().update(before));
            context.waitTicks(3);
        }
    }

    private static Notice notice(String id, Notice.Severity severity, String title, String text) {
        return new Notice(Id.of("gametest." + id), severity, title, text, VersionRange.ALL, Optional.empty());
    }

    private boolean panel() {
        return mod.hud().runtime().onScreen(PANEL);
    }

    private boolean heard(String part) {
        return client(() -> ((ChatStyle.View) Minecraft.getInstance().gui.hud.getChat()).sbu$messages().stream()
                .anyMatch(m -> m.content().getString().contains(part)));
    }

    private void tracker() {
        context.runOnClient(c -> mod.services().trackers().tracker(TRACKER).add("things", 5));
        expect("tracker reset gametest.count", "starts again");
        check.accept("the session is empty and the total kept", client(() -> mod.services().trackers().tracker(TRACKER).session("things") == 0
                && mod.services().trackers().tracker(TRACKER).total("things") >= 5));
        expect("tracker reset nosuchtracker", "No tracker called \"nosuchtracker\"");
    }

    private void rule() {
        try {
            expect("rule add " + RULE + " chat \"sbu rule test\" if skyblock.island == \"garden\" do chat \"Heard it\"", "Added " + RULE);
            context.runOnClient(c -> c.gui.hud.getChat().clearMessages(false));
            world.getServer().runCommand("tellraw @a \"sbu rule test\"");
            check.accept("the rule answers a chat line", until(() -> heard("Heard it")));
            expect("rule add " + RULE + " chat \"another text\" do chat \"Second\"", "Replaced");
            check.accept("one rule has that name", client(() -> mod.services().custom().rules().stream()
                    .filter(r -> r.name().equals(RULE)).count() == 1));
            var wrong = CommandsGameTest.answers(context, "rule add " + RULE + " whenever do chat \"x\"");
            check.accept("a wrong one is explained and changes nothing " + wrong, wrong.stream().anyMatch(l -> l.contains("Start with chat"))
                    && client(() -> mod.services().custom().rules().stream().anyMatch(r -> r.describe().contains("another text"))));
            expect("rule remove " + RULE, "Removed " + RULE);
        } finally {
            context.runOnClient(c -> mod.services().custom().removeRule(RULE));
        }
    }

    private void cost() {
        expect("cost", "Measuring for 10 seconds");
        boolean told = false;
        for (int i = 0; i < 300 && !told; i++) {
            context.waitTick();
            told = heard("Costliest:");
        }
        check.accept("the answer comes by itself", told);
        check.accept("with what cost most", client(() -> ((ChatStyle.View) Minecraft.getInstance().gui.hud.getChat()).sbu$messages()
                .stream().anyMatch(m -> m.content().getString().matches("(?s)\\[SBU] [\\d.]+ ms {2}\\S+ {2}\\(\\d+/s\\)"))));
    }

    /** Space is a jump first: it closes the dialogue box only while a jump could not matter. */
    private void space() {
        var host = NpcDialogueHost.instance();
        var settings = mod.kernel().settings();
        context.runOnClient(c -> {
            c.player.getAbilities().flying = false;
            settings.override(NpcDialogueHost.SPACE, true);
        });
        try {
            check.accept("on quiet ground Space closes the box", advances(host));
            context.getInput().holdKey(options -> options.keyUp);
            check.accept("walking, it stays a jump", !advances(host));
            context.getInput().releaseKey(options -> options.keyUp);
            context.getInput().holdKey(options -> options.keyShift);
            check.accept("sneaking too", !advances(host));
            context.getInput().releaseKey(options -> options.keyShift);
            island("dungeon");
            check.accept("in a dungeon there is no box at all", !opens(host));
            island("kuudra");
            check.accept("against Kuudra neither", !opens(host));
            island("garden");
            SbuClientGameTest.sidebar(world, SbuClientGameTest.SIDEBAR_SLAYER);
            check.accept("a slayer quest is read", until(() -> mod.session().values().get(BOSS).isPresent()));
            check.accept("during a slayer quest too", !advances(host));
            SbuClientGameTest.sidebar(world, SbuClientGameTest.SIDEBAR);
            check.accept("the quest is over", until(() -> mod.session().values().get(BOSS).isEmpty()));
            world.getServer().runCommand("gamemode survival @a");
            context.waitTicks(5);
            world.getServer().runCommand("damage @p 1 minecraft:generic");
            context.waitFor(c -> c.player.hurtTime > 0, 100);
            context.waitTicks(2);
            check.accept("just hurt too", !advances(host));
            context.runOnClient(c -> {
                host.model().reset();
                host.talkTo("Tester");
                host.onChat("[NPC] Tester: You are bleeding, " + UUID.randomUUID());
            });
            check.accept("a box opens", until(() -> host.model().open()));
            world.getServer().runCommand("damage @p 1 minecraft:generic");
            check.accept("a hit sends the box away", until(() -> Minecraft.getInstance().player.hurtTime > 0 && !host.model().open()));
            context.waitTicks(105);
            check.accept("and in peace again it closes the box", advances(host));
        } finally {
            context.getInput().releaseKey(options -> options.keyUp);
            context.getInput().releaseKey(options -> options.keyShift);
            world.getServer().runCommand("gamemode creative @a");
            world.getServer().runCommand("effect give @a instant_health 1 5 true");
            SbuClientGameTest.sidebar(world, SbuClientGameTest.SIDEBAR);
            island("garden");
            context.runOnClient(c -> {
                settings.clearOverride(NpcDialogueHost.SPACE);
                host.model().reset();
                c.gui.hud.getChat().clearMessages(false);
            });
            context.waitTicks(3);
        }
    }

    /** A fresh line, then Space: whether that closed the box. */
    private boolean advances(NpcDialogueHost host) {
        check.accept("the box opens", opens(host));
        return context.computeOnClient(c -> NpcDialogueHost.onKey(
                new net.minecraft.client.input.KeyEvent(InputConstants.KEY_SPACE, 0, 0, false), true) && !host.model().open());
    }

    private boolean opens(NpcDialogueHost host) {
        context.runOnClient(c -> host.model().reset());
        context.waitTicks(3);
        context.waitFor(c -> c.player.onGround(), 100);
        String who = "Tester " + UUID.randomUUID().toString().substring(0, 4);
        context.runOnClient(c -> {
            host.talkTo(who);
            host.onChat("[NPC] " + who + ": One line that takes a moment to read, so that the box is still there.");
        });
        context.waitTicks(10);
        return client(() -> host.model().open());
    }

    private void island(String mode) {
        context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, null)));
        context.waitTicks(3);
    }

    private void expect(String command, String part) {
        var said = CommandsGameTest.answers(context, command);
        check.accept("/sbu " + command + " answers \"" + part + "\" " + said, said.stream().anyMatch(l -> l.contains(part)));
    }

    private boolean until(BooleanSupplier state) {
        for (int i = 0; i < 200; i++) {
            if (client(state::getAsBoolean)) return true;
            context.waitTick();
        }
        return false;
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
