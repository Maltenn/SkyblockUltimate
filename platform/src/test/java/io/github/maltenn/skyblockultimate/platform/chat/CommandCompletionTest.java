package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommandCompletionTest {
    @Test
    void mergePreservesRankAndServerRange() {
        var greedy = StringRange.between(4, 12);
        var word = StringRange.between(9, 12);
        var first = new Suggestion(greedy, "Enchanted Diamond");
        var second = new Suggestion(greedy, "Diamond");
        var extra = new Suggestion(word, "Diana");
        var server = new Suggestions(word, List.of(new Suggestion(word, "diamond"), extra));
        var merged = CommandCompletion.merge(List.of(first, second), server);
        assertEquals(List.of(first, second, extra), merged.getList());
        assertEquals("/bz Enchanted Diamond suffix", first.apply("/bz ench dia suffix"));
        assertEquals("/bz ench Diana suffix", merged.getList().getLast().apply("/bz ench dia suffix"));
    }
}
