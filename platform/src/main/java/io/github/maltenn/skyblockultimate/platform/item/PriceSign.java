package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.core.item.SignSuggestionRegistry;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractSignEditScreenAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.MenuSkin;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.slf4j.LoggerFactory;

/** The vanilla editor owns the cursor, the local edit and the player's eventual confirmation. */
public final class PriceSign {
    private final SignSuggestionRegistry registry;
    private final BooleanSupplier onSkyblock;
    private final IntSupplier color;
    private boolean copyOnly;
    private boolean logged;

    public PriceSign(SignSuggestionRegistry registry, BooleanSupplier onSkyblock, IntSupplier color) {
        this.registry = registry;
        this.onSkyblock = onSkyblock;
        this.color = color;
    }

    public void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractSignEditScreen sign) || !onSkyblock.getAsBoolean()) {
                return;
            }
            List<String> lines = read(sign);
            List<Suggestion> answers = registry.suggestAll(lines);
            if (!answers.isEmpty()) {
                int count = answers.size();
                int[] last = {-1};
                // Recheck expiry and ownership before showing or applying a cached offer.
                BooleanSupplier active = () -> onSkyblock.getAsBoolean()
                        && registry.suggestAll(lines).equals(answers);
                boolean[] held = {false};
                ScreenEvents.afterExtract(screen).register((current, graphics) -> {
                    if (active.getAsBoolean() && (copyOnly || sign.getFocused() instanceof EditBox)) {
                        int top = sign.children().stream().filter(EditBox.class::isInstance)
                                .mapToInt(child -> ((EditBox) child).getY()).min().orElse(height / 2 - 30);
                        int next = (last[0] + 1) % count;
                        String counter = count > 1 ? " " + (next + 1) + "/" + count : "";
                        String label = answers.get(next).label() + (copyOnly ? " · Tab copies" : " · Tab");
                        graphics.centeredText(MenuSkin.hintFont(client.font), label + counter,
                                width / 2, Math.max(2, top - 24), color.getAsInt());
                    }
                });
                ScreenKeyboardEvents.allowKeyRelease(screen).register((current, event) -> {
                    if (event.key() == InputConstants.KEY_TAB) {
                        held[0] = false;
                    }
                    return true;
                });
                ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
                    // SDL key positions and modifier bits (Minecraft 26.4): compare with
                    // InputConstants and the event's own checks, never raw GLFW numbers.
                    boolean shortcut = event.hasControlDown() || event.hasControlDownWithQuirk() || event.hasAltDown();
                    boolean reverse = count > 1 && event.hasShiftDown();
                    if (event.key() != InputConstants.KEY_TAB || shortcut || (event.hasShiftDown() && !reverse)) {
                        return true;
                    }
                    if (held[0]) {
                        return false;
                    }
                    if (!active.getAsBoolean() || (!copyOnly && !(sign.getFocused() instanceof EditBox))) {
                        return true;
                    }
                    held[0] = true;
                    int index = reverse ? Math.floorMod(Math.max(0, last[0]) - 1, count)
                            : (last[0] + 1) % count;
                    Suggestion answer = answers.get(index);
                    if (copyOnly || !fill(sign, answer)) {
                        try {
                            client.keyboardHandler.setClipboard(answer.text());
                        } catch (RuntimeException | LinkageError e) {
                            fallback(e);
                            return true;
                        }
                    }
                    last[0] = index;
                    return false;
                });
            }
        });
    }

    private List<String> read(AbstractSignEditScreen sign) {
        if (!copyOnly) {
            try {
                return List.of(((AbstractSignEditScreenAccessor) sign).sbu$messages());
            } catch (RuntimeException | LinkageError | AssertionError e) {
                fallback(e);
            }
        }
        return List.of();
    }

    private boolean fill(AbstractSignEditScreen sign, Suggestion answer) {
        try {
            // 26.4 uses one EditBox per line. Its responder updates messages and the sign preview.
            if (answer.last().isEmpty()) return write((EditBox) sign.getFocused(), answer.text());
            var lines = sign.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                    .sorted(Comparator.comparingInt(EditBox::getY)).toList();
            return write(lines.getFirst(), answer.text()) && write(lines.get(3), answer.last().get());
        } catch (RuntimeException | LinkageError | AssertionError e) {
            fallback(e);
            return false;
        }
    }

    private static boolean write(EditBox line, String text) {
        line.setValue(text);
        if (!line.getValue().equals(text)) {
            throw new IllegalStateException("Sign line rejected the number");
        }
        return true;
    }

    private void fallback(Throwable error) {
        copyOnly = true;
        if (!logged) {
            logged = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Sign editing unavailable, using Tab to copy", error);
        }
    }
}
