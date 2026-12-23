package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Prompt;

final class PromptState {
    enum Result { OPENED, REPLACED, REPEAT }

    private Prompt current;
    private long started;
    private long window;

    Result open(Prompt prompt, long now, long windowMillis) {
        // Each ring may add another RING... and replace the click action. Keep the first deadline.
        if (current != null && current.call() && prompt.call() && current.subject().equals(prompt.subject())
                && now - started < 20_000) {
            current = prompt;
            return Result.REPEAT;
        }
        if (current != null && current.line().equals(prompt.line())
                && current.subject().equals(prompt.subject()) && now - started < 3000) {
            return Result.REPEAT;
        }
        Result result = current == null ? Result.OPENED : Result.REPLACED;
        current = prompt;
        started = now;
        window = windowMillis;
        return result;
    }

    void nameCaller(String name) {
        current = current.named(name);
    }

    Prompt current() { return current; }

    void resize(long windowMillis) { window = windowMillis; }

    long age(long now) { return Math.max(0, now - started); }

    long openSeconds(long now) { return age(now) / 1000; }

    long secondsLeft(long now) {
        return current == null ? 0 : Math.max(0, window - (now - started) + 999) / 1000;
    }

    boolean expired(long now) { return current != null && secondsLeft(now) == 0; }

    Prompt close(String reason) {
        Prompt closed = current;
        current = null;
        return closed;
    }
}
