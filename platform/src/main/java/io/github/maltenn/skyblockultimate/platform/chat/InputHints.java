package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Input;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Kind;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.core.text.TextInputRegistry;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractSignEditScreenAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.slf4j.LoggerFactory;

/** Each screen owns its snapshot. Only changed fields reach the providers. */
public final class InputHints {
    private final TextInputRegistry registry;
    private final Function<Tone, Integer> color;
    private final EnumSet<Kind> disabled = EnumSet.noneOf(Kind.class);

    public InputHints(TextInputRegistry registry, Function<Tone, Integer> color) {
        this.registry = registry;
        this.color = color;
    }

    public void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            Kind kind = Kind.CHAT;
            try {
                if (screen instanceof AbstractSignEditScreen) {
                    kind = Kind.SIGN;
                } else if (!(screen instanceof ChatScreen)) {
                    return;
                }
                if (!disabled.contains(kind)) {
                    new Editor(screen, kind).listen(client, width);
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                disable(kind, e);
            }
        });
    }

    private void disable(Kind kind, Throwable error) {
        if (disabled.add(kind)) {
            LoggerFactory.getLogger("skyblockultimate").warn("Calculator hints unavailable for "
                    + (kind == Kind.CHAT ? "chat" : "sign"), error);
        }
    }

    private final class Editor {
        private final Screen screen;
        private final Kind kind;
        private final List<EditBox> fields;
        private Input previous;
        private Hint hint;
        private String label;

        Editor(Screen screen, Kind kind) {
            this.screen = screen;
            this.kind = kind;
            fields = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                    .sorted(Comparator.comparingInt(EditBox::getY)).toList();
            if (fields.size() != (kind == Kind.CHAT ? 1 : 4)) {
                throw new IllegalStateException("Unexpected editor layout");
            }
        }

        void listen(Minecraft client, int width) {
            ScreenEvents.afterExtract(screen).register((current, graphics) -> {
                try {
                    if (disabled.contains(kind)) return;
                    EditBox field = refresh();
                    if (field == null || hint == null) return;
                    int tint = color.apply(hint.tone());
                    Font font = MenuSkin.hintFont(client.font);
                    if (kind == Kind.CHAT) {
                        graphics.text(font, label, field.getX(), field.getY() - 12, tint);
                    } else {
                        graphics.centeredText(font, label, width / 2, fields.getLast().getBottom() + 14, tint);
                    }
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    disable(kind, e);
                }
            });
            ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
                boolean applied = false;
                try {
                    // Enter by the event's own check: Minecraft 26.4 uses SDL key numbers and
                    // modifier bits (Num Lock is one), so raw GLFW numbers never matched.
                    if (disabled.contains(kind) || event.hasShiftDown() || event.hasControlDown()
                            || event.hasAltDown() || !event.isConfirmation()) return true;
                    // A final keystroke can precede the next frame.
                    EditBox field = refresh();
                    if (field == null || hint == null || hint.replacement().isEmpty()) return true;
                    String replacement = hint.replacement().get();
                    String original = field.getValue();
                    if (replacement.equals(original)) return true;
                    field.setValue(replacement);
                    applied = replacement.equals(field.getValue());
                    if (applied) {
                        refresh();
                    } else {
                        if (!original.equals(field.getValue())) field.setValue(original);
                        label = hint.label() + " · too long";
                    }
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    disable(kind, e);
                }
                return !applied;
            });
        }

        private EditBox refresh() {
            int line = -1;
            String[] lines = null;
            if (kind == Kind.SIGN) {
                if (!(screen.getFocused() instanceof EditBox focused)) return null;
                line = fields.indexOf(focused);
                if (line < 0) return null;
                lines = ((AbstractSignEditScreenAccessor) screen).sbu$messages();
            }
            EditBox field = fields.get(Math.max(0, line));
            String text = field.getValue();
            if (previous == null || previous.line() != line || !text.equals(previous.text())
                    || (lines != null && changed(lines))) {
                previous = new Input(kind, text, lines == null ? List.of() : List.of(lines), line);
                hint = registry.hint(previous).orElse(null);
                label = hint == null ? null : hint.label();
            }
            return field;
        }

        private boolean changed(String[] lines) {
            for (int i = 0; i < lines.length; i++) {
                if (!previous.lines().get(i).equals(lines[i])) return true;
            }
            return false;
        }
    }
}
