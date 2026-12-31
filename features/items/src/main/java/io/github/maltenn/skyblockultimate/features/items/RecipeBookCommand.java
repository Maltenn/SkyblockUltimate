package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import java.util.*;

public record RecipeBookCommand(String query, boolean uses, RecipeKind kind, String error, boolean drops, boolean now, boolean profit) {
    RecipeBookCommand(String query, boolean uses, RecipeKind kind, String error) {
        this(query, uses, kind, error, false, false, false);
    }

    RecipeBookCommand(String query, boolean uses, RecipeKind kind, String error, boolean drops) {
        this(query, uses, kind, error, drops, false, false);
    }

    /** Whether it asks for a list worked out for the player instead of a search. */
    boolean listed() { return now || profit; }

    public static RecipeBookCommand run(String input) {
        var words = new StringJoiner(" ");
        boolean uses = false;
        RecipeKind kind = null;
        boolean drops = false, now = false, profit = false;
        for (String token : input.strip().split("\\s+")) {
            if (token.regionMatches(true, 0, "uses:", 0, 5)) {
                uses = true;
                token = token.substring(5);
            }
            if (token.equalsIgnoreCase("@now")) {
                now = true;
            } else if (token.equalsIgnoreCase("@profit")) {
                profit = true;
            } else if (token.equalsIgnoreCase("@drop")) {
                drops = true;
            } else if (token.startsWith("@")) {
                var next = switch (token.toLowerCase(Locale.ROOT)) {
                    case "@craft" -> RecipeKind.CRAFTING;
                    case "@forge" -> RecipeKind.FORGE;
                    case "@npc" -> RecipeKind.NPC_SHOP;
                    case "@kat" -> RecipeKind.KAT_UPGRADE;
                    default -> null;
                };
                if (next == null || kind != null && next != kind)
                    return new RecipeBookCommand("", false, null, "The filters are @craft, @forge, @npc, @kat, @drop, @now and @profit, like /sbu recipe @forge drill");
                kind = next;
            } else if (!token.isEmpty()) words.add(token);
        }
        if (drops && (uses || kind != null))
            return new RecipeBookCommand("", false, null, "Use @drop without another filter, like /sbu recipe @drop blaze rod");
        if (now && (uses || drops || kind != null && kind != RecipeKind.CRAFTING))
            return new RecipeBookCommand("", false, null, "Use @now without another filter, like /sbu recipe @now minion");
        if (profit && (uses || drops || now || kind != null && kind != RecipeKind.CRAFTING && kind != RecipeKind.FORGE))
            return new RecipeBookCommand("", false, null, "Use @profit alone or with @forge, like /sbu recipe @profit enchanted");
        return new RecipeBookCommand(words.toString(), uses, (now || profit) && kind == null ? RecipeKind.CRAFTING : kind, "", drops, now, profit);
    }
}
