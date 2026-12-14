package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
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
}
