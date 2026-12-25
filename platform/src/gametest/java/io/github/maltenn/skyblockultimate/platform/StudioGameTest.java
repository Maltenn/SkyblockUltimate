package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.alert.AlertCenter;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.studio.StudioPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.SoundPickerScreen;
import io.github.maltenn.skyblockultimate.platform.ui.StudioScreen;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** A widget and a rule made with nothing but real clicks and keys, and both at work, at GUI scale 4 and 2. */
final class StudioGameTest {
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    StudioGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        int scale = client(() -> Minecraft.getInstance().options.guiScale().get());
        var widgets = client(() -> List.copyOf(custom().widgets()));
        var rules = client(() -> List.copyOf(custom().rules()));
        try {
            client(() -> {
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                mod.kernel().features().refresh();
                return null;
            });
            for (int size : new int[] {4, 2}) {
                scale(size);
                clear();
                widget(size);
                rule(size);
                share(size);
            }
                settings();
        } finally {
            context.setScreen(() -> null);
            clear();
            context.runOnClient(c -> {
                widgets.forEach(custom()::putWidget);
                rules.forEach(custom()::putRule);
            });
            scale(scale);
        }
    }

    private void widget(int size) {
        command("widget edit");
        check.accept("studio: nothing yet shows the examples", client(() -> page().choosing()));
        picture("empty", size);
        type(InputConstants.KEY_RETURN);
        type(InputConstants.KEY_N, InputConstants.KEY_O, InputConstants.KEY_W, InputConstants.KEY_SPACE);
        click("valueline0");
        type(InputConstants.KEY_T, InputConstants.KEY_I, InputConstants.KEY_M, InputConstants.KEY_E);
        picture("values", size);
        for (int i = 0; i < 4; i++) type(InputConstants.KEY_BACKSPACE);
        picture("values-all", size);
        type(InputConstants.KEY_R, InputConstants.KEY_E, InputConstants.KEY_A, InputConstants.KEY_L, InputConstants.KEY_SPACE,
                InputConstants.KEY_T, InputConstants.KEY_I, InputConstants.KEY_M, InputConstants.KEY_E, InputConstants.KEY_RETURN);
        click("add");
        click("valueline1");
        type(InputConstants.KEY_B, InputConstants.KEY_A, InputConstants.KEY_N, InputConstants.KEY_K, InputConstants.KEY_RETURN);
        picture("widget", size);
        var made = client(() -> custom().widgets().stream().map(w -> w.lines().stream().map(Template::source).toList()).toList());
        check.accept("studio: a widget by clicks and keys " + made,
                made.equals(List.of(List.of("now {clock.local}", "Bank: {skyblock.bank}"))));
        click("only", 0.75f);
        picture("widget-condition", size);
        click("only", 0.2f);
        type(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        String card = client(() -> mod.hud().runtime().live(Id.of("custom.my_widget")) ? mod.hud().runtime().text(Id.of("custom.my_widget")) : "");
        check.accept("studio: the widget stands in the HUD: " + card, card.contains("now ") && client(() -> screen() == null));
        picture("hud", size);
        command("widget edit");
        type(InputConstants.KEY_TAB, InputConstants.KEY_RETURN);
        picture("examples-widgets", size);
        type(InputConstants.KEY_DOWN, InputConstants.KEY_RETURN);
        picture("widget-example", size);
        type(InputConstants.KEY_ESCAPE);
    }

    private void rule(int size) {
        command("rule edit");
        picture("examples-rules", size);
        type(InputConstants.KEY_RETURN);
        type(InputConstants.KEY_B, InputConstants.KEY_O, InputConstants.KEY_O);
        click("valuetexttitle");
        type(InputConstants.KEY_RETURN);
        click("sound");
        check.accept("studio: the sound picker opens", client(() -> screen() instanceof SoundPickerScreen));
        type(InputConstants.KEY_B, InputConstants.KEY_E, InputConstants.KEY_L, InputConstants.KEY_L);
        type(InputConstants.KEY_DOWN);
        picture("sound", size);
        type(InputConstants.KEY_RETURN);
        check.accept("studio: and comes back", client(() -> screen() instanceof StudioScreen));
        context.takeScreenshot("sbu-studio-rule-" + size);
        var made = client(() -> custom().rules().stream().map(CustomContent.Rule::describe).toList());
        check.accept("studio: a rule by clicks and keys " + made, made.size() == 1
                && made.getFirst().startsWith("My rule: when chat contains \"boo\", title \"{message}\", sound"));
        String before = client(() -> custom().toJson());
        press("Try it");
        context.waitTicks(4);
        check.accept("studio: trying it shows the text " + title(), "boo".equals(title()));
        picture("try", size);
        type(InputConstants.KEY_SPACE);
        check.accept("studio: and changes nothing", before.equals(client(() -> custom().toJson()))
                && client(() -> screen() instanceof StudioScreen));
        click("when", 0.5f);
        click("event");
        picture("events", size);
        type(InputConstants.KEY_ESCAPE);
        picture("rule-invalid", size);
        click("when", 0.1f);
        type(InputConstants.KEY_ESCAPE);
        check.accept("studio: the screen is closed", client(() -> screen() == null));
        context.runOnClient(c -> mod.session().accept(new Facts.Chat(GameText.of("Alex says boo to you"), false)));
        context.waitTicks(4);
        check.accept("studio: the rule runs " + title(), "Alex says boo to you".equals(title()));
    }

    /** Copies both with the button and the command, and adds them again from the clipboard. */
    private void share(int size) {
        clear();
        context.runOnClient(c -> {
            custom().putWidget(new CustomContent.CustomWidget("money", List.of(Template.parse("Purse: {skyblock.purse:short}"),
                    Template.parse("Bank: {skyblock.bank}")), java.util.Optional.of(
                    io.github.maltenn.skyblockultimate.core.custom.Expression.parse("skyblock.island == \"hub\"")), java.util.Optional.of("My money")));
            custom().putRule(io.github.maltenn.skyblockultimate.core.custom.RuleSpec.parse("No sales",
                    "matches \"^(?<who>\\w+) is selling \" if skyblock.purse < 1000000 do replace \"{who} sells something\" sound ping cooldown 30"));
        });
        command("widget edit");
        press("Copy code");
        String code = client(() -> Minecraft.getInstance().keyboardHandler.getClipboard());
        check.accept("studio: a widget is copied as a code of " + code.length(), code.startsWith("SBU-WIDGET1:"));
        picture("copied", size);
        press("New");
        press("Paste code");
        check.accept("studio: a pasted code asks first", client(() -> page().sharing() && custom().widgets().size() == 1));
        picture("paste-widget", size);
        press("Add");
        check.accept("studio: and is added beside the old one", client(() -> custom().widgets().stream().map(CustomContent.CustomWidget::title).toList())
                .equals(List.of("My money", "My money 2")));
        picture("pasted-widget", size);
        type(InputConstants.KEY_ESCAPE);
        command("rule share no sales");
        command("rule import");
        check.accept("studio: the command opens the same question", client(() -> screen() instanceof StudioScreen && page().sharing()));
        picture("paste-rule", size);
        press("Add");
        check.accept("studio: the rule is added beside the old one", client(() -> custom().rules().stream().map(CustomContent.Rule::name).toList())
                .equals(List.of("No sales", "No sales 2")));
        press("New");
        context.runOnClient(c -> c.keyboardHandler.setClipboard("SBU-RULE9:abc"));
        press("Paste code");
        picture("paste-wrong", size);
        type(InputConstants.KEY_ESCAPE, InputConstants.KEY_ESCAPE);
        command("widget import");
        check.accept("studio: a wrong code opens nothing", client(() -> screen() == null));
        clear();
    }

    private void settings() {
        scale(4);
        context.runOnClient(c -> c.gui.setScreen(new SettingsScreen(mod.kernel(), mod.hud(), "")));
        picture("settings", 4);
        scale(2);
        context.runOnClient(c -> {
            for (int i = custom().widgets().size(); i < 100; i++) {
                custom().putWidget(new CustomContent.CustomWidget("w" + i, List.of(Template.parse("{clock.time}")), java.util.Optional.empty()));
            }
            c.gui.setScreen(new SettingsScreen(mod.kernel(), mod.hud(), "widget"));
        });
        context.waitTicks(5);
        context.takeScreenshot("sbu-studio-settings-2");
        context.runOnClient(c -> press(((SettingsScreen) screen()).page().studioButton()));
        context.waitTicks(5);
        check.accept("studio: opens from the settings", client(() -> screen() instanceof StudioScreen));
        context.takeScreenshot("sbu-studio-full-2");
        type(InputConstants.KEY_ESCAPE);
        check.accept("studio: and goes back there", client(() -> screen() instanceof SettingsScreen));
        context.runOnClient(c -> press(((SettingsScreen) screen()).page().hudButton()));
        context.waitTicks(5);
        check.accept("the settings open the HUD editor", client(() -> screen() instanceof HudEditorScreen));
        context.runOnClient(c -> screen().onClose());
        context.waitTicks(5);
        check.accept("and the HUD editor goes back there", client(() -> screen() instanceof SettingsScreen));
        context.runOnClient(c -> custom().widgets().stream().skip(3).forEach(w -> custom().removeWidget(w.id())));
        command("widget edit");
        press("Move");
        check.accept("studio: Move opens the HUD editor", client(() -> screen() instanceof HudEditorScreen));
        context.runOnClient(c -> screen().onClose());
        check.accept("studio: which goes back there", client(() -> screen() instanceof StudioScreen));
    }

    private void clear() {
        context.setScreen(() -> null);
        context.runOnClient(c -> {
            custom().widgets().forEach(w -> custom().removeWidget(w.id()));
            custom().rules().forEach(r -> custom().removeRule(r.name()));
        });
    }

    private String title() {
        return client(() -> mod.session().values().get(AlertCenter.TITLE).orElse(""));
    }

    private void picture(String name, int size) {
        context.waitTicks(4);
        context.takeScreenshot("sbu-studio-" + name + "-" + size);
    }

    private void click(String control) {
        click(control, 0.5f);
    }

    /** With the real mouse, at a part of the control's width. It is scrolled into view first, as Tab does. */
    private void click(String control, float part) {
        double[] at = client(() -> {
            Component c = page().control(control);
            if (c == null) return null;
            c.requestFocus();
            return new double[0];
        });
        check.accept("studio: there is " + control, at != null);
        if (at == null) return;
        for (int still = 0, i = 0; still < 3 && i < 60; i++) { // the list glides there by the clock, not by ticks
            context.waitTick();
            double[] now = client(() -> {
                Rect b = page().control(control).bounds();
                double scale = Minecraft.getInstance().getWindow().getGuiScale();
                return new double[] {(b.x() + b.width() * part) * scale, b.centerY() * scale};
            });
            still = java.util.Arrays.equals(at, now) ? still + 1 : 0;
            at = now;
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(1);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void press(String label) {
        context.runOnClient(c -> press(page().uiRoot().focusOrder().stream().filter(b -> b.label().equals(label)).findFirst().orElseThrow()));
        context.waitTicks(3);
    }

    private static void press(Component button) {
        var at = new io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent(button.bounds().centerX(), button.bounds().centerY(),
                io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent.LEFT, 0);
        var root = button.uiRoot();
        root.pointerDown(at);
        root.pointerUp(at);
    }

    private void command(String text) {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu " + text));
        context.waitTicks(6);
    }

    private void type(int... keys) {
        for (int key : keys) {
            context.getInput().pressKey(key);
            context.waitTicks(2);
        }
    }

    private CustomContent custom() {
        return mod.services().custom();
    }

    private static StudioPage page() {
        return ((StudioScreen) screen()).page();
    }

    private static Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    private void scale(int value) {
        context.runOnClient(c -> {
            c.options.guiScale().set(value);
            c.resizeGui();
            if (c.getWindow().getGuiScale() != value && value > 0) c.getWindow().setGuiScale(value);
        });
        context.waitTicks(3);
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
