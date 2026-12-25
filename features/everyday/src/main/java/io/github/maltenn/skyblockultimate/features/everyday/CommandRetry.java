package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.CommandOffers;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Keys;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Kind;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Sent;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;

/** "You may only use this command after 4s on the server!": how long that still is, and one key to try again. */
@RegisterFeature(id = "everyday.command_retry")
public final class CommandRetry implements Feature {
    private static final String ID = "everyday.command_retry";
    /** The refusal follows the command within a moment. An older one was not refused by this line. */
    static final long ANSWER_MILLIS = 5_000;
    /** How long the key keeps the command once it is allowed, and the card without a key. */
    static final long KEY_MILLIS = 10_000, CARD_MILLIS = 2_000;
    private static final int LENGTH = 28;

    static final ValueKey<String> COMMAND = ValueKey.of("command_retry.command", String.class);
    static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("command_retry.seconds_left", Long.class);

    private InstantSource clock;
    private Values values;
    private CommandOffers offers;
    private CommandOffers.Handle key;
    private ValuePublisher<String> command;
    private ValuePublisher<Long> left;
    private long arrived, readyAt;
    private boolean open;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        offers = context.service(CommandOffers.class);
        // A warp starts every feature again, so this is never before the server's own count began.
        arrived = clock.millis();
        command = context.own(values.publish(COMMAND));
        left = context.own(values.publish(SECONDS_LEFT));
        key = context.own(offers.open(context.featureId(), Kind.SEND_AGAIN, this::close));
        context.on(ServerChanged.class, ignored -> {
            arrived = clock.millis();
            close();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), PartyInvitePatterns.TOO_EARLY, this::refused));
        context.own(context.service(Hud.class).add(widget()));
        context.scheduler().every(4, () -> {
            if (open) tick();
        });
    }

    private void refused(TextMatch match) {
        long now = clock.millis();
        Sent sent = offers.lastSent().filter(s -> now - s.atMillis() <= ANSWER_MILLIS).orElse(null);
        if (sent == null) return;
        long wait = match.number("seconds") * 1000;
        // Refused although our count says it is time: the server's is behind, so give it another second.
        readyAt = Math.max(arrived + wait, now + 1000);
        open = key.offer(sent.command(), readyAt, readyAt + KEY_MILLIS);
        if (!open) return;
        command.set("/" + sent.command());
        tick();
    }

    private void tick() {
        long now = clock.millis();
        boolean bound = values.get(CommandOffers.KEYS).filter(keys -> !keys.again().isEmpty()).isPresent();
        if (now >= readyAt + (bound ? KEY_MILLIS : CARD_MILLIS)) {
            close();
            return;
        }
        left.set(Math.max(0, (readyAt - now + 999) / 1000));
    }

    private void close() {
        open = false;
        key.clear();
        command.clear();
        left.clear();
    }

    static HudWidget widget() {
        return HudWidget.builder(ID).name("Too early").rows(1)
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.ACTION_BAR),
                        Anchor.TOP_CENTER, Anchor.BOTTOM_CENTER, 0, -26, 1f))
                // Seconds long, so it goes before the Share card at the same place.
                .takesTurns("everyday.share", 10)
                .happening(reader -> reader.get(COMMAND).isPresent()).content(CommandRetry::content)
                .preview(COMMAND, "/warp hub").preview(SECONDS_LEFT, 2L)
                .preview(CommandOffers.KEYS, new Keys("", "R")).build();
    }

    static Element content(ValueReader reader) {
        String command = reader.get(COMMAND).orElse(null);
        Long seconds = reader.get(SECONDS_LEFT).orElse(null);
        if (command == null || seconds == null) return Element.EMPTY;
        String key = reader.get(CommandOffers.KEYS).map(Keys::again).orElse("");
        String text = command.length() > LENGTH ? command.substring(0, LENGTH - 2) + ".." : command;
        boolean ready = seconds == 0;
        return Ui.card(key.isEmpty() ? Ui.header("Too early")
                        : Ui.header("Too early", Ui.chip(key + " · Send again", ready ? Tone.ACCENT : Tone.NEUTRAL)),
                Ui.row(text, ready ? "allowed now" : "in " + seconds + "s", ready ? Tone.SUCCESS : Tone.NEUTRAL));
    }
}
