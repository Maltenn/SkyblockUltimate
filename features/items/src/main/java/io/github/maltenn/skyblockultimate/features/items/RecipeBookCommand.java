package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import java.util.*;

public record RecipeBookCommand(String query, boolean uses, RecipeKind kind, String error) {
    public static RecipeBookCommand run(String input) {
        var words = new StringJoiner(" ");
        boolean uses = false;
        RecipeKind kind = null;
        for (String token : input.strip().split("\\s+")) {
            if (token.regionMatches(true, 0, "uses:", 0, 5)) {
                uses = true;
                token = token.substring(5);
            }
            if (token.startsWith("@")) {
                var next = switch (token.toLowerCase(Locale.ROOT)) {
                    case "@craft" -> RecipeKind.CRAFTING;
                    case "@forge" -> RecipeKind.FORGE;
                    case "@npc" -> RecipeKind.NPC_SHOP;
                    case "@kat" -> RecipeKind.KAT_UPGRADE;
                    default -> null;
                };
                if (next == null || kind != null && next != kind)
                    return new RecipeBookCommand("", false, null, "Choose one of @craft, @forge, @npc or @kat");
                kind = next;
            } else if (!token.isEmpty()) words.add(token);
        }
        return new RecipeBookCommand(words.toString(), uses, kind, "");
    }
}
