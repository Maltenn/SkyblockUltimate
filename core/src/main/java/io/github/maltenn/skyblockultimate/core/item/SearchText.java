package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What {@link ItemSearch} reads of one item, lower case and without colour codes. */
final class SearchText implements MenuSearch.Text {
    /** Name, id with and without spaces, then the lore, one part a line. */
    final String all;
    final String names;
    private final String name;
    private final String id;
    private String nameInitials;
    private String idInitials;

    SearchText(String name, String id, List<String> lore) {
        var out = new StringBuilder();
        append(out, name);
        this.name = out.toString();
        this.id = id.toLowerCase(Locale.ROOT);
        out.append('\n').append(this.id.replace('_', ' ')).append('\n').append(this.id);
        names = out.toString();
        for (String line : lore) {
            append(out.append('\n'), line);
        }
        all = out.toString();
    }

    /** The SkyBlock id in lower case, empty for a plain item. */
    String id() {
        return id;
    }

    static SearchText of(SkyblockItem item) {
        List<String> lore = item.lore();
        if (item.reforge().isPresent()) {
            lore = new ArrayList<>(lore);
            lore.add(item.reforge().get());
        }
        return new SearchText(item.name(), item.id(), lore);
    }

    private static void append(StringBuilder out, String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§') i++;
            else out.append(Character.toLowerCase(c));
        }
    }

    /** Whether the word is the first letters of the id, or of the name behind a reforge. */
    boolean initials(String word) {
        if (word.length() < 3) return false;
        if (nameInitials == null) {
            nameInitials = of(name);
            idInitials = of(id);
        }
        return idInitials.equals(word) || nameInitials.endsWith(word);
    }

    private static String of(String text) {
        var out = new StringBuilder();
        for (String word : text.split("[ _]+")) {
            if (!word.isEmpty() && Character.isLetterOrDigit(word.charAt(0))) out.append(word.charAt(0));
        }
        return out.toString();
    }
}
