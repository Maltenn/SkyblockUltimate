package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.function.Consumer;

/**
 * The one place where chat lines are matched. Features never look at raw chat: they register a
 * pattern and receive matches. Obtain it with {@code context.service(ChatPatterns.class)} and
 * hand the returned subscription to {@code context.own(...)}.
 */
@Experimental
public interface ChatPatterns {
    /**
     * Calls {@code handler} for every chat line that matches {@code pattern}.
     *
     * @param owner the feature that registers, for error attribution
     */
    Subscription on(Id owner, TextPattern pattern, Consumer<? super TextMatch> handler);

    /**
     * The same as {@link #on} for each of {@code patterns}; {@link TextMatch#pattern()} says which one matched.
     * Keep the list in a constant: features that hand in the same list share one registration of it, so a hundred
     * patterns cost each of them as much as one when an island change starts them again.
     *
     * @param patterns an unmodifiable list without two patterns of the same key
     */
    default Subscription onAny(Id owner, List<TextPattern> patterns, Consumer<? super TextMatch> handler) {
        List<Subscription> all = patterns.stream().map(pattern -> on(owner, pattern, handler)).toList();
        return () -> all.forEach(Subscription::close);
    }
}
