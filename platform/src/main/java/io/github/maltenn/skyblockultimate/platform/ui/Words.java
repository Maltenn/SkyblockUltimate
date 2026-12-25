package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import net.minecraft.locale.Language;

/**
 * Our texts as they stand in the language file. {@code I18n.get} treats a text as a pattern even without values, so
 * "Volume (%)" came out as "Format error: Volume (%)"; it is only for texts with a {@code %s} to fill.
 */
public final class Words {
    private Words() {
    }

    /** The text of a key, or the key itself when there is none. */
    public static String of(String key) {
        return Language.getInstance().getOrDefault(key);
    }

    /** A HUD card's name for people. Without one of its own: its feature's, else the id in plain words. */
    public static String card(String name, Id card) {
        var words = Language.getInstance();
        if (words.has(name) || !name.startsWith("hud.") && !name.equals(card.value())) return of(name);
        String feature = "skyblockultimate.feature." + card;
        return words.has(feature) ? of(feature)
                : SettingsCatalog.humanize(card.value().substring(card.value().indexOf('.') + 1));
    }
}
