package io.github.maltenn.skyblockultimate.domain.text;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/** The Combat module supplies the declarations, as Items does for the Chocolate Factory. */
public final class KuudraPerkCatalog {
    private KuudraPerkCatalog() {}

    public static void register(PatternCatalog catalog) {
        ResourceBundle data;
        try {
            data = ResourceBundle.getBundle("skyblockultimate.KuudraPerkPatterns");
        } catch (MissingResourceException absent) {
            return;
        }
        for (String key : data.keySet()) {
            if (!key.endsWith(".examples")) {
                catalog.observed("Odin RemovePerks.kt",
                        TextPattern.of(key, data.getString(key), data.getString(key + ".examples").split(",")));
            }
        }
    }
}
