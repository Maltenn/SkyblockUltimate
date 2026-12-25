package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatAlerts.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;

final class DropShare implements TextInputs.Provider {
    private record Offer(String text, String item) {}
    private final Settings settings;
    private final InstantSource clock;
    private final Triggers triggers;
    private Map<String, Object> last;
    private long time;
    private Offer pending;
    private String filled;

    DropShare(Settings settings, InstantSource clock, Triggers triggers) {
        this.settings = settings;
        this.clock = clock;
        this.triggers = triggers;
    }

    void reset() {
        last = null;
        pending = null;
        filled = null;
    }

    void remember(Map<String, Object> fields, long now) {
        last = Map.copyOf(fields);
        time = now;
    }

    @Override
    public Optional<Hint> hint(TextInputs.Input input) {
        Offer previous = pending;
        pending = null;
        if (!settings.get(SHARE) || input.kind() != TextInputs.Kind.CHAT) return Optional.empty();
        if (previous != null && previous.text.equals(input.text())) {
            filled = previous.text;
            triggers.fire(Id.of("drop.share_filled"), Map.of("item", previous.item));
            return Optional.empty();
        }
        if (!input.text().strip().equalsIgnoreCase(text(settings, SHARE_TOKEN).strip())) return Optional.empty();
        long age = clock.millis() - time;
        if (last == null || age < 0 || age > settings.get(SHARE_MINUTES) * 60000) {
            return Optional.of(new Hint("No recent drop", Tone.WARNING, Optional.empty()));
        }
        String message = DropTemplate.fill(text(settings, SHARE_TEXT), last);
        if (message.isBlank() || message.length() > 252) {
            return Optional.of(new Hint("The message must be 1 to 252 characters", Tone.WARNING, Optional.empty()));
        }
        String item = last.get("item").toString();
        pending = new Offer("/pc " + message, item);
        if (pending.text.equals(filled)) {
            return Optional.of(new Hint("Same as last share: Hypixel may refuse it", Tone.WARNING, Optional.of(filled)));
        }
        String label = (item.length() > 55 ? item.substring(0, 54) + "…" : item) + " · Enter fills in a party message";
        return Optional.of(new Hint(label, Tone.SUCCESS, Optional.of(pending.text)));
    }
}
