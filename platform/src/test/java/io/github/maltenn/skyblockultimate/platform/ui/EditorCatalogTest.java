package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.core.hud.WidgetCatalog;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The HUD editor sees the HUD through a wrapper: a method it does not pass on answers with a default, not the HUD. */
class EditorCatalogTest {
    @Test
    void theEditorPassesEveryQuestionOnToTheHud() {
        List<String> missing = Arrays.stream(WidgetCatalog.class.getMethods()).filter(asked -> {
            try {
                HudEditorScreen.TranslatingCatalog.class.getDeclaredMethod(asked.getName(), asked.getParameterTypes());
                return false;
            } catch (NoSuchMethodException e) {
                return true;
            }
        }).map(Object::toString).toList();
        assertEquals(List.of(), missing);
    }
}
