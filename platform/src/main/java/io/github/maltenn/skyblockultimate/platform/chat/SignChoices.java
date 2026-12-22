package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.text.TextInputs.Choice;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Input;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Kind;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.text.TextInputRegistry;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractSignEditScreenAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.MouseButtons;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.slf4j.LoggerFactory;

/**
 * Rows beside an open sign. A left click writes the row's lines into the vanilla editor. It never
 * confirms the sign, so nothing is sent until the player does.
 */
public final class SignChoices {
    private static final int GAP = 24;
    private static final long REFRESH_NANOS = 1_000_000_000L;
    private final TextInputRegistry registry;
    private final HudHost hud;
    private boolean failed;
    private Panel shown;

    public SignChoices(TextInputRegistry registry, HudHost hud) {
        this.registry = registry;
        this.hud = hud;
    }

    public void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (failed || !(screen instanceof AbstractSignEditScreen)) return;
            try {
                shown = new Panel(screen, width, height);
                shown.listen();
            } catch (RuntimeException | LinkageError | AssertionError e) {
                fail(e);
            }
        });
    }

    /** Where a row was last drawn, for the client game test. */
    public Optional<Rect> row(int index) {
        return shown == null || index >= shown.rows.size() ? Optional.empty() : Optional.of(shown.rows.get(index));
    }

    private void fail(Throwable error) {
        if (!failed) LoggerFactory.getLogger("skyblockultimate").warn("Sign suggestions unavailable", error);
        failed = true;
    }

    private final class Panel {
        private final Screen screen;
        private final int width;
        private final int height;
        private final List<EditBox> fields;
        private final ElementLayout layout = new ElementLayout(new MinecraftTextMeasurer());
        private final DrawList drawing = new DrawList();
        private List<Choice> choices = List.of();
        private List<Rect> rows = List.of();
        private List<String> read;
        private int line;
        private long asked;
        private Theme theme;
        private Rect card = Rect.EMPTY;

        Panel(Screen screen, int width, int height) {
            this.screen = screen;
            this.width = width;
            this.height = height;
            fields = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                    .sorted(Comparator.comparingInt(EditBox::getY)).toList();
            if (fields.size() != 4) throw new IllegalStateException("Unexpected editor layout");
        }

        void listen() {
            ScreenEvents.afterExtract(screen).register((current, graphics) -> {
                if (failed) return;
                try {
                    refresh();
                    draw(graphics);
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    fail(e);
                }
            });
            ScreenMouseEvents.allowMouseClick(screen).register((current, event) -> {
                if (failed) return true;
                try {
                    return !click(event);
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    fail(e);
                    return true;
                }
            });
        }

        private void refresh() {
            int focused = screen.getFocused() instanceof EditBox field ? fields.indexOf(field) : 0;
            List<String> lines = List.of(((AbstractSignEditScreenAccessor) screen).sbu$messages());
            Theme now = hud.runtime().theme();
            long nanos = System.nanoTime();
            if (lines.equals(read) && focused == line && now == theme && nanos - asked < REFRESH_NANOS) return;
            asked = nanos;
            line = Math.max(0, focused);
            read = lines;
            List<Choice> next = registry.choices(new Input(Kind.SIGN, lines.get(line), lines, line));
            if (next.equals(choices) && now == theme) return;
            theme = now;
            choices = next;
            build();
        }

        private void build() {
            drawing.clear();
            rows = List.of();
            card = Rect.EMPTY;
            if (choices.isEmpty()) return;
            List<Element> elements = new ArrayList<>();
            for (Choice choice : choices) elements.add(Ui.row(choice.label(), choice.detail(), choice.tone()));
            LayoutNode node = layout.layout(Ui.card(Ui.header("Search"), elements), Constraints.UNBOUNDED);
            layout.paint(node, 0, 0, theme, drawing);
            float right = fields.stream().mapToInt(EditBox::getRight).max().orElse(width / 2) + GAP;
            // On a small window the card moves up against the edge rather than off the screen.
            float x = Math.max(2, Math.min(right, width - 2 - node.width()));
            float y = Math.max(2, Math.min(fields.getFirst().getY() - 12, height - 2 - node.height()));
            card = new Rect(x, y, node.width(), node.height());
            List<Rect> found = new ArrayList<>();
            find(node, x, y, elements, found);
            if (found.size() != elements.size()) throw new IllegalStateException("Rows not found");
            rows = found;
        }

        private void find(LayoutNode node, float x, float y, List<Element> elements, List<Rect> found) {
            for (Element element : elements) {
                if (node.element() == element) {
                    found.add(new Rect(x, y, node.width(), node.height()));
                    return;
                }
            }
            for (int i = 0; i < node.children().size(); i++) {
                find(node.children().get(i), x + node.childX()[i], y + node.childY()[i], elements, found);
            }
        }

        private void draw(GuiGraphicsExtractor graphics) {
            if (choices.isEmpty()) return;
            graphics.nextStratum();
            var painter = hud.painter().begin(graphics);
            try {
                painter.pushTransform(card.x(), card.y(), 1);
                drawing.replay(painter);
                painter.popTransform();
                for (Rect row : rows) {
                    if (row.contains(graphics.mouseX(), graphics.mouseY())) {
                        painter.strokeRect(row.x() - 2, row.y() - 1, row.width() + 4, row.height() + 2, 1, 2,
                                theme.color(ThemeTokens.ACCENT));
                    }
                }
            } finally {
                painter.end();
            }
        }

        /** @return whether the click was on the card, which the sign must not get as well */
        private boolean click(MouseButtonEvent event) {
            float x = (float) event.x();
            float y = (float) event.y();
            if (choices.isEmpty() || !card.contains(x, y)) return false;
            if (MouseButtons.toolkit(event) != 0) return true;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).contains(x, y)) {
                    fill(choices.get(i).lines());
                    break;
                }
            }
            return true;
        }

        private void fill(List<String> lines) {
            var before = fields.stream().map(EditBox::getValue).toList();
            for (int i = 0; i < lines.size(); i++) {
                fields.get(i).setValue(lines.get(i));
                if (!fields.get(i).getValue().equals(lines.get(i))) {
                    for (int j = 0; j <= i; j++) fields.get(j).setValue(before.get(j));
                    return;
                }
            }
            read = null;
        }
    }
}
