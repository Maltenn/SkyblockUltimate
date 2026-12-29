package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.hud.EditHistory;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.LayoutCodec;
import io.github.maltenn.skyblockultimate.core.hud.ScreenProfile;
import io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.editor.CanvasMotion;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditorView;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Tween;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * The HUD editor screen ({@code /sbu hud} or its key). It only forwards input to {@link HudEditor}
 * and draws {@link HudEditorView}; all editing behaviour lives in core and is tested there.
 *
 * <p>The view is recorded again only after an input event, a layout change or while something
 * animates, and replayed every frame. The controls are {@link EditorChrome}: a floating bar, a
 * contextual line and a shortcuts card (? or F1). Extra keys handled here: Ctrl+C copies the
 * layout as a share string, Ctrl+V imports one (one undo step), P cycles the resolution preview,
 * E switches between editing everywhere and this island only, H hides, L locks, R resets.
 */
public final class HudEditorScreen extends net.minecraft.client.gui.screens.Screen {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("skyblockultimate");
    private static final Component HELP = Component.translatable("skyblockultimate.hud_editor.help");
    /** How long a status message stays, and how long it takes to fade, in milliseconds. */
    private static final double TOAST_MS = 2600;
    private static final double TOAST_FADE_MS = 400;
    /** The first-open hint stays this long, or until the first drag (milliseconds). */
    private static final double HINT_MS = 9000;
    /** Whether the one-line hint has been shown once (round 5: at first open only). */
    public static final Setting<Boolean> HINT_SEEN = Setting.toggle("hud_editor.hint_seen", false);
    /** Whether the widget drawer was in when the editor last closed; it opens the same way. */
    public static final Setting<Boolean> DRAWER_OPEN = Setting.toggle("hud_editor.drawer_open", true);
    /**
     * Where the activities are (round 11, Marc: "2 by default and 1 as an option"): in the list at the
     * side, or also as tabs on top.
     */
    public static final Setting<String> ACTIVITIES = Setting.choice("hud_editor.activities", "side", "side", "tabs");

    private final HudHost host;
    private final HudEditor editor;
    private final DrawList view = new DrawList();
    private boolean dirty = true;
    private boolean settling;
    private int recordedRevision = -1;
    private int previewIndex = -1;
    private Set<Id> narratedSelection = Set.of();
    private String status = "";
    private long frames;
    private int drawFailures;
    private final EditorChrome chrome = new EditorChrome(new MinecraftTextMeasurer());
    private final MinecraftTextMeasurer measurer = new MinecraftTextMeasurer();
    private final AlphaPainter fader = new AlphaPainter();
    private final CanvasMotion motion;
    private Tween opening;
    private Tween drawer;
    private double statusMs = TOAST_MS;
    private boolean hinting;
    private final java.util.Map<Id, Id> features = new java.util.HashMap<>();
    private float recordedSlide = -1;
    private boolean showShortcuts;
    private Set<Id> recordedSelection = Set.of();
    private double statusAt;
    private float mouseX = -1;
    private float mouseY = -1;

    /** The screen to return to, or null for the game. */
    private final java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> back;

    public HudEditorScreen(HudHost host) {
        this(host, null);
    }

    /** @param back the screen that opened the editor, made again when it closes, or null for the game */
    public HudEditorScreen(HudHost host, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> back) {
        super(Component.translatable("skyblockultimate.hud_editor.title"));
        this.host = host;
        this.back = back;
        this.motion = new CanvasMotion(host.clock());
        // The game's own parts the player may move stand in the list beside the cards (issue #1452).
        io.github.maltenn.skyblockultimate.core.hud.VanillaMoves parts = host.kernel().services()
                .get(io.github.maltenn.skyblockultimate.api.hud.HudParts.class)
                instanceof io.github.maltenn.skyblockultimate.core.hud.VanillaMoves moves ? moves : null;
        WidgetCatalog cards = parts == null ? host.runtime() : parts.catalog(host.runtime(), () -> editor().space(),
                space -> host.vanilla().parts(Math.round(space.guiWidth()), Math.round(space.guiHeight())),
                () -> host.runtime().theme());
        this.editor = new HudEditor(host.layout(), new TranslatingCatalog(cards), this::openSettings);
        chrome.setFeatureOn(this::featureOn);
        chrome.setText(key -> {
            String full = "skyblockultimate.hud_editor.chrome." + key;
            String value = Words.of(full);
            return value.equals(full) ? null : value;
        });
    }

    public HudEditor editor() {
        return editor;
    }

    /** The controls as last drawn, for the game test's real clicks. */
    public EditorChrome chrome() {
        return chrome;
    }

    /** Frames drawn since the screen opened, for the self-test. */
    public long frames() {
        return frames;
    }

    /** The message on screen now, empty for none. For the game test. */
    public String status() {
        return status;
    }

    @Override
    protected void init() {
        editor.setScreen(width, height, minecraft.getWindow().getGuiScale(), host.vanilla().at(width, height));
        editor.setCurrentContext(host.contextId());
        editor.setKeepClear(host.vanilla().showing());
        editor.setReserved(host.vanilla().reserved());
        editor.setBoard(host.vanilla().board());
        chrome.setKeepClear(host.vanilla().state().bossBars() > 0
                ? Set.of(VanillaElement.SIDEBAR, VanillaElement.HOTBAR, VanillaElement.BOSS_BAR)
                : Set.of(VanillaElement.SIDEBAR, VanillaElement.HOTBAR));
        dirty = true;
        host.kernel().features().setEverywhere(true); // until the screen is gone, see removed()
        if (opening == null) {
            opening = new Tween(host.clock(), 0);
            opening.animateTo(1, host.runtime().theme().number(ThemeTokens.DURATION, 0),
                    io.github.maltenn.skyblockultimate.core.hud.HudRuntime.ENTER);
            // Round 11: the list at the side is there from the first open, then the way it was left.
            var settings = host.kernel().settings();
            boolean first = !settings.get(HINT_SEEN);
            drawer = new Tween(host.clock(), 0);
            chrome.openGroup(null); // every activity in view, none open: the cards on the HUD now
            setDrawer(settings.get(DRAWER_OPEN));
            chrome.setTabs("tabs".equals(settings.get(ACTIVITIES)));
            if (first) {
                settings.set(HINT_SEEN, true);
                statusMs = HINT_MS;
                hinting = true;
                say(Words.of("skyblockultimate.hud_editor.hint"));
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (back == null) {
            super.onClose();
        } else {
            minecraft.gui.setScreen(back.get());
        }
    }

    @Override
    public void removed() {
        editor.cancelDrag();
        host.kernel().features().setEverywhere(false);
        host.save();
    }

    // ---- Drawing --------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // A tinted dim instead of the menu blur: the world and the vanilla HUD stay visible as the
        // reference for placing, while the widgets and controls stand out from them.
        float shown = opening == null ? 1 : opening.value();
        graphics.fill(0, 0, width, height, AlphaPainter.fade(host.runtime().theme().color(ThemeTokens.EDITOR_SCRIM), shown));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        host.advanceClocks();
        frames++;
        try {
            record();
            var painter = host.painter().begin(graphics);
            view.replay(opening != null && !opening.isDone() ? fader.wrap(painter, opening.value()) : painter);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            // A drawing bug must not take the game down; the rest of the screen still works.
            view.clear(); // it may be half recorded, so the next frame builds it again
            dirty = true;
            if (drawFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the HUD editor", e);
            }
        } finally {
            host.painter().end();
        }
    }

    /** Builds the picture again when something in it changed. */
    private void record() {
        // Recorded again until the drawer has been drawn at its end, so its rows become clickable.
        boolean sliding = drawer != null && drawer.value() != recordedSlide;
        float toast = toastOpacity();
        if (hinting && editor.dragging()) {
            statusAt = Math.min(statusAt, host.clock().now() - statusMs + TOAST_FADE_MS); // fades once used
            hinting = false;
        }
        if (drawer != null) {
            chrome.setSlide(drawer.value());
        }
        chrome.setTabPulse(hinting && !chrome.widgetListOpen() && !host.clock().reducedMotion()
                ? (float) (0.5 - 0.5 * Math.cos(host.clock().now() / 1400.0 * 2 * Math.PI)) * toast : 0);
        // Cards keep clear of a part of the game's HUD where the player has just put it.
        host.vanilla().at(width, height);
        editor.setReserved(host.vanilla().reserved());
        motion.update(editor, host.runtime().theme());
        chrome.setPresence(motion.controls());
        // Recorded once more after the motion ends, so everything rests exactly in place.
        boolean moving = motion.moving();
        if (dirty || sliding || moving || settling || recordedRevision != host.layout().revision() || toast > 0
                || !editor.selection().equals(recordedSelection)) {
            recordedSelection = Set.copyOf(editor.selection());
            // Round 7: the editor's own controls are blocky like the cards (Marc liked Lite's blocky widgets).
            Theme theme = io.github.maltenn.skyblockultimate.core.ui.Themes.blocky(host.runtime().theme());
            view.clear();
            HudEditorView.paint(editor, theme, view, measurer, motion);
            settling = moving;
            chrome.paint(editor, theme, view, width, height, mouseX, mouseY, showShortcuts, status, toast);
            recordedRevision = host.layout().revision();
            recordedSlide = chrome.slide();
            dirty = false;
        }
    }

    /** 1 while a status message shows, fading to 0 at its end. */
    private float toastOpacity() {
        if (status.isEmpty()) {
            return 0;
        }
        double age = host.clock().now() - statusAt;
        if (age >= statusMs) {
            status = "";
            statusMs = TOAST_MS;
            hinting = false;
            dirty = true;
            return 0;
        }
        return (float) Math.min(1, (statusMs - age) / TOAST_FADE_MS);
    }

    // ---- Input ----------------------------------------------------------------------------------

    /** The list row of the last click and where that was, for a double click on it. */
    private Id lastRow;
    private float lastX;
    private float lastY;

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        float x = (float) event.x();
        float y = (float) event.y();
        Id row = lastRow;
        lastRow = null;
        if (doubleClick && row != null && MouseButtons.toolkit(event) == PointerEvent.LEFT
                && Math.abs(x - lastX) <= 3 && Math.abs(y - lastY) <= 3) {
            openCard(row); // the first click selected the card, and the list may have made room for its bar since
            changed();
            return true;
        }
        lastX = x;
        lastY = y;
        if (chrome.covers(x, y)) {
            EditorChrome.Button button = MouseButtons.toolkit(event) == PointerEvent.LEFT ? chrome.buttonAt(x, y) : null;
            if (button == null || button.action() != EditorChrome.Action.SCALE) {
                chrome.applyScale(editor); // a click elsewhere keeps what was typed
            }
            if (button != null) {
                perform(button);
                if (button.action() == EditorChrome.Action.SELECT_WIDGET) {
                    lastRow = button.target();
                }
            }
            changed();
            return true;
        }
        if (showShortcuts) {
            // A click outside the open sheet closes it and goes no further. The drawer stays: it
            // is a toolbox to work beside, closed with its tab or Tab.
            showShortcuts = false;
            changed();
            return true;
        }
        chrome.applyScale(editor);
        if (doubleClick && MouseButtons.toolkit(event) == PointerEvent.LEFT) {
            Id card = editor.widgetAt(editor.toLayoutX(x), editor.toLayoutY(y));
            if (card != null) {
                editor.select(card);
                openCard(card);
                changed();
                return true;
            }
        }
        editor.pointerDown(pointer(event, MouseButtons.toolkit(event)));
        changed();
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = (float) x;
        mouseY = (float) y;
        if (chrome.covers(mouseX, mouseY)) {
            editor.clearHover();
        } else if (!editor.dragging()) {
            editor.pointerMove(new PointerEvent(mouseX, mouseY, PointerEvent.LEFT, Modifiers.NONE));
        }
        dirty = true;
    }

    /** One click on the size of all cards. */
    private static final float ALL_STEP = 0.1f;

    /** Carries out a click on the editor's controls. */
    private void perform(EditorChrome.Button button) {
        switch (button.action()) {
            case WIDGETS -> {
                setDrawer(!chrome.widgetListOpen());
                showShortcuts = false;
            }
            case SCOPE -> editor.setScope(editor.scope() == null ? host.contextId() : null);
            case UNDO -> editor.undo();
            case REDO -> editor.redo();
            case SHORTCUTS -> showShortcuts = !showShortcuts;
            case DONE -> onClose();
            case SCALE_DOWN -> editor.scaleSelected(1 / (1 + HudEditor.SCALE_STEP));
            case SCALE_UP -> editor.scaleSelected(1 + HudEditor.SCALE_STEP);
            case HIDE -> {
                if (button.target() != null) {
                    editor.toggleCard(button.target()); // one card's page: this card, not its whole place
                } else {
                    editor.toggleHidden();
                }
            }
            case SCALE -> chrome.editScale(button);
            case LOCK -> {
                if (button.target() != null) {
                    editor.toggleShow(button.target());
                } else {
                    editor.toggleShow();
                }
            }
            case POSITION -> editor.toggleLocked();
            case RESET -> {
                editor.select(button.target());
                editor.resetSelected();
            }
            case ALL_DOWN -> editor.setCardScale(editor.cardScale() - ALL_STEP);
            case ALL_UP -> editor.setCardScale(editor.cardScale() + ALL_STEP);
            case ALL_RESET -> editor.setCardScale(1);
            case BACK -> chrome.closeCard();
            case FEATURE -> toggleFeature(button.target());
            case MORE -> openSettings(featureOf(button.target()));
            case GROUP -> showActivity(chrome.groupCollapsed(button.label()) ? button.label() : null);
            case TAB -> showActivity("now".equals(button.label()) ? null : button.label());
            case SELECT_WIDGET -> editor.select(button.target());
            case WIDGET -> {
                editor.select(button.target());
                editor.toggleCard(button.target());
            }
        }
    }

    /** Opens an activity: its cards in the list and on the canvas; {@code null} for what is on the HUD now. */
    private void showActivity(String activity) {
        chrome.openGroup(activity);
        editor.setActivity(activity);
    }

    /** Slides the drawer in on one card's page (round 9: a double click on the card or its row). */
    private void openCard(Id card) {
        featureOf(card);
        chrome.openCard(card, editor.catalog().name(editor.face(card)));
        if (!chrome.widgetListOpen()) {
            setDrawer(true);
        }
    }

    /** The feature behind a card; remembered, as a switched-off feature takes its card with it. */
    private Id featureOf(Id card) {
        return features.computeIfAbsent(card, id -> editor.catalog().settingsLink(id));
    }

    private java.util.Optional<Setting<Boolean>> featureSwitch(Id card) {
        Id feature = featureOf(card);
        return host.kernel().modules().stream().flatMap(m -> m.features().stream()).filter(f -> f.id().equals(feature))
                .findFirst().map(f -> Setting.toggle(f.id().value() + ".enabled", f.enabledByDefault()));
    }

    private boolean featureOn(Id card) {
        return featureSwitch(card).map(host.kernel().settings()::get).orElse(true);
    }

    private void toggleFeature(Id card) {
        var settings = host.kernel().settings();
        featureSwitch(card).ifPresent(s -> settings.set(s, !settings.get(s)));
        if (editor.catalog().widgets().contains(card)) {
            editor.select(card);
        } else {
            editor.select();
        }
    }

    /** Slides the widget drawer in or out (round 5) and remembers it for the next open. */
    private void setDrawer(boolean open) {
        chrome.setWidgetListOpen(open);
        drawer.animateTo(open ? 1 : 0, host.runtime().theme().number(ThemeTokens.DURATION_SLOW, 240),
                open ? io.github.maltenn.skyblockultimate.core.hud.HudRuntime.ENTER
                        : io.github.maltenn.skyblockultimate.core.hud.HudRuntime.EXIT);
        chrome.setSlide(drawer.value());
        var settings = host.kernel().settings();
        if (settings.get(DRAWER_OPEN) != open) {
            settings.set(DRAWER_OPEN, open);
        }
        dirty = true;
    }

    private void cyclePreview() {
        previewIndex = previewIndex + 1 >= ScreenProfile.PRESETS.size() ? -1 : previewIndex + 1;
        editor.setPreview(previewIndex < 0 ? null : ScreenProfile.PRESETS.get(previewIndex));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        editor.pointerMove(pointer(event, MouseButtons.toolkit(event)));
        changed();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        editor.pointerUp(pointer(event, MouseButtons.toolkit(event)));
        changed();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0) {
            return false;
        }
        // Over the widget list the wheel scrolls it; over any other control it does nothing, so a
        // scroll meant for the chrome never rescales the selected card.
        if ((chrome.widgetListOpen()
                && chrome.scrollList((float) x, (float) y, vertical > 0 ? -1 : 1, chrome.listRowCount(editor)))
                || chrome.covers((float) x, (float) y)) {
            changed();
            return true;
        }
        if (editor.selection().isEmpty()) {
            return false;
        }
        editor.scaleSelected(vertical > 0 ? 1 + HudEditor.SCALE_STEP : 1 / (1 + HudEditor.SCALE_STEP));
        changed();
        return true;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int mods = modifiers(event);
        Key key = key(event);
        if (chrome.editingScale()) {
            // The percent field has the keyboard: nothing typed there moves or scales a card.
            switch (key) {
                case ENTER, TAB -> chrome.applyScale(editor);
                case ESCAPE -> chrome.stopScale();
                case BACKSPACE, DELETE -> chrome.eraseScale();
                default -> { }
            }
            changed();
            return true;
        }
        if (event.key() == InputConstants.KEY_F1 || key == Key.ESCAPE && showShortcuts) {
            showShortcuts = key != Key.ESCAPE && !showShortcuts;
            changed();
            return true;
        }
        if (key == Key.TAB) {
            setDrawer(!chrome.widgetListOpen());
            changed();
            return true;
        }
        if (key == Key.ESCAPE && chrome.widgetListOpen() && chrome.card() != null) {
            chrome.closeCard();
            changed();
            return true;
        }
        if (key == Key.ESCAPE && chrome.widgetListOpen()) {
            setDrawer(false); // Escape closes the innermost layer first
            changed();
            return true;
        }
        if (key == Key.ESCAPE && !editor.dragging() && editor.selection().isEmpty()) {
            onClose();
            return true;
        }
        boolean handled = editor.key(new KeyEvent(key, mods)) || screenKey(event, mods);
        if (handled) {
            changed();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (chrome.editingScale()) {
            chrome.typeScale(event.codepoint());
            changed();
        }
        return true; // swallow typing so it never reaches the chat or a key binding
    }

    private boolean screenKey(net.minecraft.client.input.KeyEvent event, int mods) {
        boolean ctrl = Modifiers.ctrl(mods);
        switch (Character.toLowerCase((char) event.keycode())) {
            case 'c' -> {
                if (!ctrl) {
                    return false;
                }
                // Selected cards alone, or the whole layout.
                Map<Id, WidgetLayout> cards = editor.copySelected();
                minecraft.keyboardHandler.setClipboard(cards.isEmpty() ? LayoutCodec.toShareString(host.layout().whole())
                        : LayoutCodec.cardsToShareString(cards));
                say(cards.isEmpty() ? Words.of("skyblockultimate.hud_editor.copied")
                        : I18n.get("skyblockultimate.hud_editor.cards_copied", cards.size()));
            }
            case 'v' -> {
                if (!ctrl) {
                    return false;
                }
                importShareString(minecraft.keyboardHandler.getClipboard());
            }
            case 'p' -> cyclePreview();
            case '/' -> {
                if (!Modifiers.shift(mods)) {
                    return false;
                }
                showShortcuts = !showShortcuts;
            }
            case 'g' -> editor.toggleHeld();
            case 'e' -> editor.setScope(editor.scope() == null ? host.contextId() : null);
            case 'w' -> {
                int cards = editor.useEverywhere();
                if (cards > 0) {
                    say(I18n.get("skyblockultimate.hud_editor.cards_everywhere", cards));
                }
            }
            case 'h' -> editor.toggleHidden();
            case 'l' -> editor.toggleLocked();
            case 'r' -> {
                if (Modifiers.shift(mods)) {
                    editor.resetAll();
                } else {
                    editor.resetSelected();
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Replaces the layout with a pasted share string as one undoable edit. */
    private void importShareString(String text) {
        LayoutCodec.Loaded loaded;
        try {
            if (LayoutCodec.isCards(text)) {
                Map<Id, WidgetLayout> cards = LayoutCodec.cardsFromShareString(text);
                editor.paste(cards);
                say(I18n.get("skyblockultimate.hud_editor.cards_pasted", cards.size()));
                return;
            }
            loaded = LayoutCodec.fromShareString(text == null ? "" : text.strip());
        } catch (RuntimeException e) {
            say(Words.of("skyblockultimate.hud_editor.paste_failed"));
            return;
        }
        editor.cancelDrag(); // a card held by the mouse would write its old place over the pasted one
        HudLayout current = host.layout();
        HudLayout incoming = loaded.layout();
        incoming.undoPreset(current);
        List<EditHistory.Change> changes = new ArrayList<>();
        diff(null, current.base(), incoming.base(), changes);
        Set<Id> scopes = new LinkedHashSet<>(current.overrides().keySet());
        scopes.addAll(incoming.overrides().keySet());
        for (Id scope : scopes) {
            diff(scope, current.overrides().getOrDefault(scope, Map.of()),
                    incoming.overrides().getOrDefault(scope, Map.of()), changes);
        }
        for (EditHistory.Change change : changes) {
            current.put(change.scope(), change.widget(), change.after());
        }
        float size = current.cardScale();
        current.setCardScale(incoming.cardScale());
        editor.history().record(new EditHistory.Edit("Import", changes, size == current.cardScale() ? null
                : new EditHistory.Size(size, current.cardScale())));
        say(I18n.get("skyblockultimate.hud_editor.pasted", changes.size()));
    }

    private static void diff(Id scope, Map<Id, WidgetLayout> before, Map<Id, WidgetLayout> after,
                             List<EditHistory.Change> out) {
        Set<Id> ids = new LinkedHashSet<>(before.keySet());
        ids.addAll(after.keySet());
        for (Id id : ids) {
            WidgetLayout a = before.get(id);
            WidgetLayout b = after.get(id);
            if (a == null ? b != null : !a.equals(b)) {
                out.add(new EditHistory.Change(scope, id, a, b));
            }
        }
    }

    private void openSettings(Id link) {
        minecraft.gui.setScreen(new SettingsScreen(host.kernel(), host, link.value()));
    }

    private void say(String text) {
        status = text;
        statusAt = host.clock().now();
        dirty = true;
        Narration.say(text);
    }

    /** After any input: record the view again and read out a new selection. */
    private void changed() {
        dirty = true;
        long size = Math.round(host.layout().cardScale() * 100.0);
        if (host.kernel().settings().get(Appearance.CARD_SIZE) != size) {
            host.kernel().settings().set(Appearance.CARD_SIZE, size);
        }
        Set<Id> selection = editor.selection();
        if (!selection.equals(narratedSelection)) {
            narratedSelection = Set.copyOf(selection);
            if (selection.size() == 1) {
                Id id = selection.iterator().next();
                Narration.say(I18n.get("skyblockultimate.hud_editor.selected", editor.catalog().name(editor.face(id))));
            } else if (selection.size() > 1) {
                Narration.say(I18n.get("skyblockultimate.hud_editor.selected_many", selection.size()));
            }
        }
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
        output.add(NarratedElementType.USAGE, HELP);
    }

    // ---- Input mapping (the one place game input becomes toolkit input) ------------------------

    private static PointerEvent pointer(MouseButtonEvent event, int button) {
        return new PointerEvent((float) event.x(), (float) event.y(), button, modifiers(event));
    }

    static int modifiers(InputWithModifiers input) {
        int mods = Modifiers.NONE;
        if (input.hasShiftDown()) {
            mods |= Modifiers.SHIFT;
        }
        if (input.hasControlDownWithQuirk()) {
            mods |= Modifiers.CTRL;
        }
        if (input.hasAltDown()) {
            mods |= Modifiers.ALT;
        }
        return mods;
    }

    static Key key(net.minecraft.client.input.KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_TAB: return Key.TAB;
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER: return Key.ENTER;
            case InputConstants.KEY_ESCAPE: return Key.ESCAPE;
            case InputConstants.KEY_SPACE: return Key.SPACE;
            case InputConstants.KEY_BACKSPACE: return Key.BACKSPACE;
            case InputConstants.KEY_DELETE: return Key.DELETE;
            case InputConstants.KEY_LEFT: return Key.LEFT;
            case InputConstants.KEY_RIGHT: return Key.RIGHT;
            case InputConstants.KEY_UP: return Key.UP;
            case InputConstants.KEY_DOWN: return Key.DOWN;
            case InputConstants.KEY_HOME: return Key.HOME;
            case InputConstants.KEY_END: return Key.END;
            case InputConstants.KEY_PAGEUP: return Key.PAGE_UP;
            case InputConstants.KEY_PAGEDOWN: return Key.PAGE_DOWN;
            case InputConstants.KEY_EQUALS, InputConstants.KEY_ADD: return Key.PLUS;
            case InputConstants.KEY_MINUS: return Key.MINUS;
            default: break;
        }
        // Letters by the character they type, so shortcuts follow the keyboard layout.
        return switch (Character.toLowerCase((char) event.keycode())) {
            case 'a' -> Key.A;
            case 'c' -> Key.C;
            case 'f' -> Key.F;
            case 'v' -> Key.V;
            case 'x' -> Key.X;
            case 'y' -> Key.Y;
            case 'z' -> Key.Z;
            default -> Key.OTHER;
        };
    }

    /** Shows names translated; everything else comes straight from the HUD runtime. */
    record TranslatingCatalog(WidgetCatalog delegate) implements WidgetCatalog {
        @Override
        public List<Id> widgets() {
            return delegate.widgets();
        }

        @Override
        public Placement defaultPlacement(Id widget) {
            return delegate.defaultPlacement(widget);
        }

        @Override
        public io.github.maltenn.skyblockultimate.core.hud.WidgetLayout defaultLayout(Id widget) {
            return delegate.defaultLayout(widget);
        }

        @Override
        public io.github.maltenn.skyblockultimate.api.hud.Show defaultShow(Id widget) {
            return delegate.defaultShow(widget);
        }

        @Override
        public Size previewSize(Id widget) {
            return delegate.previewSize(widget);
        }

        @Override
        public float hang(Id widget) {
            return delegate.hang(widget);
        }

        @Override
        public io.github.maltenn.skyblockultimate.core.hud.Dock.Widths dock() {
            return delegate.dock();
        }

        @Override
        public Id group(Id widget) {
            return delegate.group(widget);
        }

        @Override
        public boolean docks(Id widget) {
            return delegate.docks(widget);
        }

        @Override
        public boolean sharesPanels(boolean onBoard) {
            return delegate.sharesPanels(onBoard);
        }

        @Override
        public Size dockedSize(Id widget, boolean onBoard) {
            return delegate.dockedSize(widget, onBoard);
        }

        @Override
        public void paintDocked(Id widget, float width, boolean onBoard, DrawList out) {
            delegate.paintDocked(widget, width, onBoard, out);
        }

        @Override
        public void paintPreview(Id widget, DrawList out) {
            delegate.paintPreview(widget, out);
        }

        @Override
        public void paintPreview(Id widget, float width, DrawList out) {
            delegate.paintPreview(widget, width, out);
        }

        @Override
        public String name(Id widget) {
            return Words.card(delegate.name(widget), widget);
        }

        @Override
        public boolean live(Id widget) {
            return delegate.live(widget);
        }

        @Override
        public boolean onScreen(Id widget) {
            return delegate.onScreen(widget);
        }

        @Override
        public boolean listed(Id widget) {
            return delegate.listed(widget);
        }

        @Override
        public Id place(Id widget) {
            return delegate.place(widget);
        }

        @Override
        public List<Id> turns(Id place) {
            return delegate.turns(place);
        }

        @Override
        public java.util.Optional<Away> away(Id widget) {
            return delegate.away(widget);
        }

        @Override
        public boolean heldReplaces() {
            return delegate.heldReplaces();
        }

        @Override
        public Id settingsLink(Id widget) {
            return delegate.settingsLink(widget);
        }

        @Override
        public VanillaElement moves(Id widget) {
            return delegate.moves(widget);
        }

        @Override
        public java.util.Map<VanillaElement, io.github.maltenn.skyblockultimate.api.ui.Rect> vanilla(
                java.util.Map<VanillaElement, io.github.maltenn.skyblockultimate.api.ui.Rect> reported,
                io.github.maltenn.skyblockultimate.core.hud.HudLayout layout, Id scope,
                io.github.maltenn.skyblockultimate.core.hud.HudSpace space) {
            return delegate.vanilla(reported, layout, scope, space);
        }
    }
}
