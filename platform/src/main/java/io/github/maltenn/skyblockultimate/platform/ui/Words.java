package io.github.maltenn.skyblockultimate.platform.ui;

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
}
