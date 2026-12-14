package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.hud.EditHistory;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.LayoutCodec;
import io.github.maltenn.skyblockultimate.core.hud.ScreenProfile;
import io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditorView;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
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
import net.minecraft.util.FormattedCharSequence;

/**
 * The HUD editor screen ({@code /sbu hud} or its key). It only forwards input to {@link HudEditor}
 * and draws {@link HudEditorView}; all editing behaviour lives in core and is tested there.
 *
 * <p>The view is recorded again only after an input event or a layout change, and replayed every
 * frame. Extra keys handled here: Ctrl+C copies the layout as a share string, Ctrl+V imports one
 * (one undo step), P cycles the resolution preview, E switches between editing everywhere and
 * this island only, H hides, L locks, R resets the selection.
 */
public final class HudEditorScreen extends net.minecraft.client.gui.screens.Screen {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("skyblockultimate");
    private static final Component HELP = Component.translatable("skyblockultimate.hud_editor.help");
    private static final int HELP_COLOR = 0xFFAAAAAA;
    private static final int STATUS_COLOR = 0xFFFFFF55;

    private final HudHost host;
    private final HudEditor editor;
    private final DrawList view = new DrawList();
    private boolean dirty = true;
    private int recordedRevision = -1;
    private int previewIndex = -1;
    private Set<Id> narratedSelection = Set.of();
    private String status = "";
    private long frames;
    private int drawFailures;

    public HudEditorScreen(HudHost host) {
        super(Component.translatable("skyblockultimate.hud_editor.title"));
        this.host = host;
        this.editor = new HudEditor(host.layout(), new TranslatingCatalog(host.runtime()), this::openSettings);
    }

    public HudEditor editor() {
        return editor;
    }

    /** Frames drawn since the screen opened, for the self-test. */
    public long frames() {
        return frames;
    }

    @Override
    protected void init() {
        editor.setScreen(width, height, minecraft.getWindow().getGuiScale(), host.vanilla().at(width, height));
        editor.setCurrentContext(host.contextId());
        dirty = true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        editor.cancelDrag();
        host.save();
    }

    // ---- Drawing --------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // A light dim instead of the menu blur, so the world behind stays readable while placing.
        graphics.fill(0, 0, width, height, 0x30000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (dirty || recordedRevision != host.layout().revision()) {
            view.clear();
            HudEditorView.paint(editor, host.runtime().theme(), view);
            recordedRevision = host.layout().revision();
            dirty = false;
        }
        frames++;
        try {
            view.replay(host.painter().begin(graphics));
        } catch (RuntimeException e) {
            // A drawing bug must not take the game down; the rest of the screen still works.
            if (drawFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not draw the HUD editor", e);
            }
        } finally {
            host.painter().end();
        }
        List<FormattedCharSequence> help = font.split(HELP, Math.max(50, width - 8));
        int y = height - 2 - help.size() * (font.lineHeight + 1);
        for (FormattedCharSequence line : help) {
            graphics.text(font, line, 4, y, HELP_COLOR, true);
            y += font.lineHeight + 1;
        }
        String scope = editor.scope() == null ? I18n.get("skyblockultimate.hud_editor.scope.everywhere")
                : I18n.get("skyblockultimate.hud_editor.scope.context", editor.scope().value());
        String line = scope + (editor.preview() != null ? "  |  " + editor.preview().name() : "")
                + (status.isEmpty() ? "" : "  |  " + status);
        graphics.text(font, line, 4, 4, editor.editingElsewhere() ? STATUS_COLOR : HELP_COLOR, true);
    }

    // ---- Input ----------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        editor.pointerDown(pointer(event, event.button()));
        changed();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        editor.pointerMove(pointer(event, event.button()));
        changed();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        editor.pointerUp(pointer(event, event.button()));
        changed();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (editor.selection().isEmpty() || vertical == 0) {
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
        if (key == Key.ESCAPE && !editor.dragging() && editor.selection().isEmpty()) {
            onClose();
            return true;
        }
        boolean handled = editor.key(new KeyEvent(key, mods)) || screenKey(event, mods);
        if (handled) {
            status = "";
            changed();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return true; // swallow typing so it never reaches the chat or a key binding
    }

    private boolean screenKey(net.minecraft.client.input.KeyEvent event, int mods) {
        boolean ctrl = Modifiers.ctrl(mods);
        switch (Character.toLowerCase((char) event.keycode())) {
            case 'c' -> {
                if (!ctrl) {
                    return false;
                }
                minecraft.keyboardHandler.setClipboard(LayoutCodec.toShareString(host.layout()));
                say(I18n.get("skyblockultimate.hud_editor.copied"));
            }
            case 'v' -> {
                if (!ctrl) {
                    return false;
                }
                importShareString(minecraft.keyboardHandler.getClipboard());
            }
            case 'p' -> {
                previewIndex = previewIndex + 1 >= ScreenProfile.PRESETS.size() ? -1 : previewIndex + 1;
                editor.setPreview(previewIndex < 0 ? null : ScreenProfile.PRESETS.get(previewIndex));
            }
            case 'e' -> editor.setScope(editor.scope() == null ? host.contextId() : null);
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
            loaded = LayoutCodec.fromShareString(text == null ? "" : text.strip());
        } catch (RuntimeException e) {
            say(I18n.get("skyblockultimate.hud_editor.paste_failed"));
            return;
        }
        HudLayout current = host.layout();
        HudLayout incoming = loaded.layout();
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
        editor.history().record(new EditHistory.Edit("Import", changes));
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
        // The generated settings screen is not built yet; say which settings would open.
        say(I18n.get("skyblockultimate.hud_editor.no_settings", link.value()));
    }

    private void say(String text) {
        status = text;
        Narration.say(text);
    }

    /** After any input: record the view again and read out a new selection. */
    private void changed() {
        dirty = true;
        Set<Id> selection = editor.selection();
        if (!selection.equals(narratedSelection)) {
            narratedSelection = Set.copyOf(selection);
            if (selection.size() == 1) {
                Id id = selection.iterator().next();
                Narration.say(I18n.get("skyblockultimate.hud_editor.selected", editor.catalog().name(id)));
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
            case 'v' -> Key.V;
            case 'x' -> Key.X;
            case 'y' -> Key.Y;
            case 'z' -> Key.Z;
            default -> Key.OTHER;
        };
    }

    /** Shows names translated; everything else comes straight from the HUD runtime. */
    private record TranslatingCatalog(WidgetCatalog delegate) implements WidgetCatalog {
        @Override
        public List<Id> widgets() {
            return delegate.widgets();
        }

        @Override
        public Placement defaultPlacement(Id widget) {
            return delegate.defaultPlacement(widget);
        }

        @Override
        public Size previewSize(Id widget) {
            return delegate.previewSize(widget);
        }

        @Override
        public void paintPreview(Id widget, DrawList out) {
            delegate.paintPreview(widget, out);
        }

        @Override
        public String name(Id widget) {
            return I18n.get(delegate.name(widget));
        }

        @Override
        public Id settingsLink(Id widget) {
            return delegate.settingsLink(widget);
        }
    }
}
