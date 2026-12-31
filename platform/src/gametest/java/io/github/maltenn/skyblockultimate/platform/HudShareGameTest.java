package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.hud.LayoutCodec;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome.Action;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;

/** A HUD layout through the clipboard and back, the wheel, and every control of the editor by a real click. */
record HudShareGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Id SKILL = Id.of("everyday.skill_tracker");

    void run() {
        String clipboard = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
        String layout = layout();
        try {
            // The Skill XP card is hidden until a player adds it (#1577): added here, as SbuClientGameTest.usualCards does.
            context.runOnClient(c -> mod.hud().layout().put(null, SKILL, mod.hud().runtime().defaultLayout(SKILL).withHidden(false)));
            context.runOnClient(c -> c.getConnection().sendCommand("sbu hud"));
            for (int i = 0; i < 40 && context.computeOnClient(c -> screen(c) == null); i++) context.waitTick();
            context.waitTicks(10);
            check.accept("/sbu hud opens the editor", context.computeOnClient(c -> screen(c) != null));
            share();
            wheel();
            controls();
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                restore(layout);
                c.keyboardHandler.setClipboard(clipboard);
            });
            context.waitTicks(5);
        }
    }

    private void share() {
        select();
        ctrl(InputConstants.KEY_C);
        check.accept("Ctrl+C with a card selected copies that card", LayoutCodec.cardsFromShareString(
                context.computeOnClient(c -> c.keyboardHandler.getClipboard())).keySet().equals(Set.of(SKILL)));
        context.runOnClient(c -> screen(c).editor().select());
        ctrl(InputConstants.KEY_C);
        String code = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
        String first = layout();
        check.accept("without a selection it copies the layout as a code", code.startsWith(LayoutCodec.SHARE_PREFIX)
                && LayoutCodec.write(LayoutCodec.fromShareString(code).layout()).equals(first));

        select();
        key(InputConstants.KEY_LEFT);
        key(InputConstants.KEY_H);
        String moved = layout();
        check.accept("the card is moved and hidden", !moved.equals(first));
        ctrl(InputConstants.KEY_V);
        check.accept("Ctrl+V puts the copied layout back", layout().equals(first));
        context.waitTicks(4);
        context.takeScreenshot("sbu-hud-pasted");
        ctrl(InputConstants.KEY_Z);
        check.accept("as one step to undo", layout().equals(moved));
        ctrl(InputConstants.KEY_Y);
        check.accept("and redo", layout().equals(first));

        int depth = undoable();
        for (String broken : List.of(" ", "hello there", LayoutCodec.SHARE_PREFIX, LayoutCodec.SHARE_PREFIX + "%%%",
                LayoutCodec.SHARE_PREFIX + "aGVsbG8", code.substring(0, code.length() / 2), code.substring(1))) {
            context.runOnClient(c -> c.keyboardHandler.setClipboard(broken));
            ctrl(InputConstants.KEY_V);
            String shown = context.computeOnClient(c -> screen(c) == null ? "closed" : screen(c).status());
            check.accept("a broken code (" + broken.length() + " characters) says so: " + shown,
                    shown.contains("does not hold a HUD layout"));
            check.accept("and changes nothing", layout().equals(first) && undoable() == depth);
        }
        context.waitTicks(4);
        context.takeScreenshot("sbu-hud-paste-failed");
        // A code as Discord gives it back, with room around it.
        key(InputConstants.KEY_LEFT);
        context.runOnClient(c -> c.keyboardHandler.setClipboard("\n  " + code + " \n"));
        ctrl(InputConstants.KEY_V);
        check.accept("space around a code does not matter", layout().equals(first));
    }

    private void wheel() {
        select();
        float before = scale();
        double[] empty = context.computeOnClient(c -> new double[] {c.getWindow().getWidth() * .6, c.getWindow().getHeight() * .55});
        move(empty[0], empty[1]);
        context.getInput().scroll(1);
        context.waitTicks(2);
        float larger = scale();
        check.accept("the wheel makes the selected card larger " + before + " to " + larger, larger > before * 1.05f);
        context.getInput().scroll(-1);
        context.waitTicks(2);
        check.accept("and smaller again " + scale(), Math.abs(scale() - before) < .01f);
        context.runOnClient(c -> screen(c).editor().select());
        context.waitTicks(2);
        String layout = layout();
        context.getInput().scroll(1);
        context.waitTicks(2);
        check.accept("without a selection it changes nothing", layout().equals(layout));

        select();
        key(InputConstants.KEY_TAB);
        context.waitTicks(25);
        layout = layout();
        click(Action.GROUP, b -> b.label().equals("everyday") || b.target() == null);
        double[] row = context.computeOnClient(c -> new double[] {60 * c.getWindow().getGuiScale(), 150 * c.getWindow().getGuiScale()});
        move(row[0], row[1]);
        var top = rows();
        for (int i = 0; i < 3; i++) context.getInput().scroll(-1);
        context.waitTicks(3);
        check.accept("over the list it moves the list", !rows().equals(top));
        check.accept("and never a card", layout().equals(layout));
        for (int i = 0; i < 3; i++) context.getInput().scroll(1);
        context.waitTicks(3);
        check.accept("back to the top", rows().equals(top));
        key(InputConstants.KEY_TAB);
        context.waitTicks(25);
    }

    private void controls() {
        select();
        String start = layout();
        click(Action.SCALE_UP);
        check.accept("+ makes it larger", !layout().equals(start));
        click(Action.UNDO);
        check.accept("Undo", layout().equals(start));
        click(Action.REDO);
        check.accept("Redo", !layout().equals(start));
        click(Action.SCALE_DOWN);
        check.accept("- makes it smaller", Math.abs(scale() - 1) < .02f || scale() < 1);
        click(Action.HIDE);
        check.accept("the eye hides it", on(e -> e.editor().entry(SKILL).hidden()));
        click(Action.HIDE);
        check.accept("and shows it", on(e -> !e.editor().entry(SKILL).hidden()));

        click(Action.SHORTCUTS);
        context.waitTicks(3);
        context.takeScreenshot("sbu-hud-shortcuts");
        double[] corner = context.computeOnClient(c -> new double[] {c.getWindow().getWidth() * .97, c.getWindow().getHeight() * .6});
        move(corner[0], corner[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        check.accept("a click beside the shortcuts only closes them", on(e -> e.editor().selection().equals(Set.of(SKILL))));

        key(InputConstants.KEY_E);
        check.accept("E edits this island only", on(e -> e.editor().scope() != null));
        click(Action.SCOPE);
        check.accept("its chip goes back to everywhere", on(e -> e.editor().scope() == null));

        click(Action.WIDGETS);
        context.waitTicks(25);
        check.accept("the tab opens the list", on(e -> e.chrome().widgetListOpen()));
        var raw = on(e -> e.editor().catalog().widgets().stream().map(e.editor().catalog()::name)
                .filter(name -> name.matches("[a-z0-9_]+(\\.[a-z0-9_]+)+")).toList());
        check.accept("every card has a name " + raw, raw.isEmpty());
        cardPage();
        context.takeScreenshot("sbu-hud-card-page");
        click(Action.POSITION);
        check.accept("the card is locked in place", on(e -> e.editor().entry(SKILL).locked()));
        click(Action.POSITION);
        check.accept("and free again", on(e -> !e.editor().entry(SKILL).locked()));
        click(Action.FEATURE);
        context.waitTicks(3);
        check.accept("its switch turns the feature off", !featureOn());
        click(Action.FEATURE);
        context.waitTicks(3);
        check.accept("and on", featureOn());
        click(Action.BACK);
        check.accept("back is the list", on(e -> e.chrome().card() == null && e.chrome().widgetListOpen()));
        cardPage();
        click(Action.MORE);
        check.accept("All settings opens the settings", context.computeOnClient(c -> c.gui.screen() instanceof SettingsScreen));
        context.setScreen(() -> new HudEditorScreen(mod.hud()));
        context.waitTicks(25);
        click(Action.DONE);
        check.accept("Done closes the editor", context.computeOnClient(c -> c.gui.screen() == null));
    }

    /** A double click on the card's row turns the list to its page. */
    private void cardPage() {
        for (int i = 0; i < 120 && row() == null; i++) {
            // Over a row: the list makes way for the card that is selected, so no fixed place is always on it.
            double[] list = context.computeOnClient(c -> screen(c).chrome().buttons().stream()
                    .filter(b -> b.action() == Action.SELECT_WIDGET).findFirst()
                    .map(b -> new double[] {b.rect().centerX() * c.getWindow().getGuiScale(), b.rect().centerY() * c.getWindow().getGuiScale()})
                    .orElse(null));
            if (list == null) break;
            move(list[0], list[1]);
            context.getInput().scroll(-1);
            context.waitTick();
        }
        double[] at = row();
        check.accept("the list has the card", at != null);
        if (at == null) return;
        move(at[0], at[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        // The game calls it a double click within a quarter second, which a slow test computer can miss with every card on the canvas.
        context.runOnClient(c -> screen(c).mouseClicked(new net.minecraft.client.input.MouseButtonEvent(at[0] / c.getWindow().getGuiScale(),
                at[1] / c.getWindow().getGuiScale(), new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), true));
        context.waitTicks(4);
        check.accept("a double click on its row opens its page", on(e -> SKILL.equals(e.chrome().card())));
    }

    private double[] row() {
        return context.computeOnClient(c -> screen(c).chrome().buttons().stream()
                .filter(b -> b.action() == Action.SELECT_WIDGET && SKILL.equals(b.target())).findFirst()
                .map(b -> new double[] {b.rect().centerX() * c.getWindow().getGuiScale(), b.rect().centerY() * c.getWindow().getGuiScale()})
                .orElse(null));
    }

    private boolean featureOn() {
        return context.computeOnClient(c -> mod.kernel().settings().get(
                io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(SKILL.value() + ".enabled", true)));
    }

    private void select() {
        context.runOnClient(c -> screen(c).editor().select(SKILL));
        context.waitTicks(3);
    }

    private float scale() {
        return on(e -> e.editor().entry(SKILL).placement().scale());
    }

    private int undoable() {
        return on(e -> e.editor().history().canUndo() ? 1 : 0);
    }

    private List<String> rows() {
        return on(e -> e.chrome().buttons().stream().filter(b -> b.action() == Action.GROUP || b.action() == Action.SELECT_WIDGET)
                .map(b -> b.label() + b.target() + b.rect().y()).toList());
    }

    private void click(Action action) {
        click(action, b -> true);
    }

    private void click(Action action, Predicate<EditorChrome.Button> which) {
        context.waitTicks(4); // the bar beside the card glides to its place
        double[] at = context.computeOnClient(c -> screen(c) == null ? null : screen(c).chrome().buttons().stream()
                .filter(b -> b.action() == action && b.enabled() && which.test(b)).findFirst()
                .map(b -> new double[] {b.rect().centerX() * c.getWindow().getGuiScale(), b.rect().centerY() * c.getWindow().getGuiScale()})
                .orElse(null));
        check.accept("the editor has " + action + " to click", at != null);
        if (at == null) return;
        move(at[0], at[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void move(double x, double y) {
        context.getInput().setCursorPos(x, y);
        context.waitTicks(2);
    }

    private void key(int key) {
        context.getInput().pressKey(key);
        context.waitTicks(2);
    }

    /** The test's own keyboard never says that Ctrl is held, so this press goes in as the game gets it. */
    private void ctrl(int key) {
        int letter = 'a' + key - InputConstants.KEY_A;
        context.runOnClient(c -> c.keyboardHandler.keyPress(c.getWindow().handle(), InputConstants.PRESS,
                new KeyEvent(key, letter, InputConstants.MOD_CONTROL, false)));
        context.waitTicks(2);
    }

    private String layout() {
        return context.computeOnClient(c -> LayoutCodec.write(mod.hud().layout()));
    }

    private void restore(String text) {
        var saved = LayoutCodec.read(text).layout();
        var layout = mod.hud().layout();
        List.copyOf(layout.base().keySet()).forEach(id -> layout.put(null, id, saved.base().get(id)));
        saved.base().forEach((id, entry) -> layout.put(null, id, entry));
        List.copyOf(layout.overrides().keySet()).forEach(scope -> List.copyOf(layout.overrides().get(scope).keySet()).forEach(id ->
                layout.put(scope, id, saved.overrides().getOrDefault(scope, java.util.Map.of()).get(id))));
    }

    private <T> T on(Function<HudEditorScreen, T> read) {
        return context.computeOnClient(c -> read.apply(screen(c)));
    }

    private static HudEditorScreen screen(Minecraft client) {
        return client.gui.screen() instanceof HudEditorScreen editor ? editor : null;
    }
}
