package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Ready;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbiphonePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Prompt;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Draw around a prompt. A chat replacement would lose the server's click actions. */
@RegisterFeature(id = "everyday.chat_confirm")
public final class ChatConfirm implements Feature {
    private static final String ID = "everyday.chat_confirm";
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Long> WINDOW_SECONDS = Setting.wholeNumber(ID + ".window_seconds", 30, 5, 120);
    public static final Setting<Long> REMIND_SECONDS = Setting.wholeNumber(ID + ".remind_seconds", 10, 0, 60);
    public static final Setting<Boolean> YES_NO = Setting.toggle(ID + ".yes_no", true);
    public static final Setting<Boolean> OPTIONS = Setting.toggle(ID + ".options", true);
    public static final Setting<Boolean> CALLS = Setting.toggle(ID + ".calls", true);
    public static final Setting<Boolean> REQUEUE = Setting.toggle(ID + ".requeue", true);
    public static final Setting<String> IGNORE = Setting.text(ID + ".ignore", "");

    public static final ValueKey<Boolean> OPEN = ValueKey.of("chat_prompt.open", Boolean.class);
    public static final ValueKey<String> KIND = ValueKey.of("chat_prompt.kind", String.class);
    public static final ValueKey<String> SUBJECT = ValueKey.of("chat_prompt.subject", String.class);
    public static final ValueKey<String> CHOICES = ValueKey.of("chat_prompt.choices", String.class);
    public static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("chat_prompt.seconds_left", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("chat_prompt.session", Long.class);
    private record Card(List<String> labels, long window, long remind, int yes, int no) {}
    private static final ValueKey<Card> CARD = ValueKey.of(ID + ".card", Card.class);

    private final PromptState state = new PromptState();
    private final String[] recent = new String[4];
    private static final ValueKey<Boolean> HOPPITY_PING = ValueKey.of("world.hoppity_call_ping", Boolean.class);
    private long callerUntil;
    private int next;
    private TextMatch pending;
    private InstantSource clock;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private Values values;
    private ValuePublisher<Boolean> open;
    private ValuePublisher<String> kind, subject, choices;
    private ValuePublisher<Long> left, session;
    private ValuePublisher<Card> card;
    private PromptKeys.Handle keys;
    private PromptAnswer answer;
    private long count, lastSeconds;
    private boolean reminded;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        values = context.service(Values.class);
        open = context.own(values.publish(OPEN));
        kind = context.own(values.publish(KIND));
        subject = context.own(values.publish(SUBJECT));
        choices = context.own(values.publish(CHOICES));
        left = context.own(values.publish(SECONDS_LEFT));
        session = context.own(values.publish(SESSION));
        card = context.own(values.publish(CARD));
        open.set(false);
        session.set(0L);

        // GameSession dispatches keyed matches immediately before the same line with hover.
        ChatPatterns chat = context.service(ChatPatterns.class);
        for (var pattern : PromptPatterns.ALL) {
            context.own(chat.on(context.featureId(), pattern, match -> pending = match));
        }
        context.own(chat.on(context.featureId(), AbiphonePatterns.PICKUP, match -> {
            pending = match;
            forgetCaller();
            if (state.current() != null && state.current().hoppity()) close("answered");
        }));
        context.on(ChatReceived.class, this::receive);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> worldChange()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> worldChange()));
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) worldChange();
        });
        for (Setting<?> setting : List.of(HUD, WINDOW_SECONDS, REMIND_SECONDS, YES_NO, OPTIONS, CALLS, REQUEUE, IGNORE)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.scheduler().every(20, this::tick);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Confirmation prompts")
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 24)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(OPEN, SUBJECT).happening(reader -> reader.get(OPEN).orElse(false))
                .content(ChatConfirm::content).onClick(() -> close("dismissed"))
                .preview(OPEN, true).preview(SUBJECT, "Trevor: Take the hunt?").preview(SECONDS_LEFT, 22L)
                .preview(CARD, new Card(List.of("YES", "NO"), 30, 10, 0, 1))
                .preview(PromptKeys.READY, new Ready("Y", "N", false, false)).build()));
        keys = context.own(context.service(PromptKeys.class).open(context.featureId(), ignored -> close("answered")));
        context.own(() -> close("disabled"));
    }

    private void worldChange() {
        Arrays.fill(recent, null);
        pending = null;
        close("world_change");
    }

    private void receive(ChatReceived chat) {
        long now = clock.millis();
        if (callerUntil != 0 && now >= callerUntil) forgetCaller();
        var caller = PromptLine.caller(chat.text());
        if (caller.isPresent()) {
            callerUntil = now + 20_000;
            Prompt current = state.current();
            if (current != null && current.call() && current.subject().equals("Call")
                    && !state.expired(now) && state.age(now) < 20_000) {
                state.nameCaller(caller.get());
                subject.set(caller.get());
                if (!enabled(state.current())) close("disabled");
            }
        }
        TextMatch match = pending;
        pending = null;
        if (match != null && match.text().equals(chat.text())) {
            if (match.pattern() == AbiphonePatterns.PICKUP) return;
            List<String> history = new ArrayList<>(recent.length);
            for (int i = 0; i < recent.length; i++) {
                String line = recent[(next + i) % recent.length];
                if (line != null) history.add(line);
            }
            var prompt = PromptLine.read(match, chat.hover(), history);
            if (prompt.isPresent()) {
                Prompt incoming = prompt.get();
                if (incoming.call() && incoming.subject().equals("Call") && state.current() != null
                        && state.current().call() && state.age(now) < 20_000 && !state.expired(now)) {
                    incoming = incoming.named(state.current().subject());
                }
                if (enabled(incoming)) show(incoming, PromptAnswer.of(incoming, chat.hover(), history));
                return;
            }
        }
        recent[next] = chat.text();
        next = (next + 1) % recent.length;
    }

    private void forgetCaller() {
        callerUntil = 0;
        for (int i = 0; i < recent.length; i++) {
            if (recent[i] != null && PromptLine.caller(recent[i]).isPresent()) recent[i] = null;
        }
    }

    private boolean enabled(Prompt prompt) {
        if (!settings.get(switch (prompt.kind()) {
            case YES_NO -> YES_NO;
            case CALL -> CALLS;
            case OPTIONS -> OPTIONS;
            case REQUEUE -> REQUEUE;
        })) return false;
        String ignore = settings.get(IGNORE);
        if (ignore.isBlank()) return true;
        String text = (prompt.subject() + "\n" + prompt.line()).toLowerCase(Locale.ROOT);
        for (String word : ignore.toLowerCase(Locale.ROOT).split(",")) {
            if (!word.isBlank() && text.contains(word.strip())) return false;
        }
        return true;
    }

    private void show(Prompt prompt, PromptAnswer next) {
        long now = clock.millis();
        if (state.expired(now)) close("expired");
        Prompt previous = state.current();
        long age = state.openSeconds(now);
        var result = state.open(prompt, now, settings.get(WINDOW_SECONDS) * 1000);
        if (result == PromptState.Result.REPEAT) {
            // The server may have put new commands on the same words.
            answer = new PromptAnswer(answer.yes(), answer.no(), answer.careful() || next.careful());
            ask();
            return;
        }
        if (previous != null) closed(previous, "replaced", age);
        answer = next;
        ask();
        reminded = false;
        String labels = String.join(" / ", prompt.choices());
        kind.set(prompt.kind().id());
        subject.set(prompt.subject());
        choices.set(labels);
        lastSeconds = state.secondsLeft(now);
        left.set(lastSeconds);
        session.set(++count);
        updateCard();
        open.set(true);
        triggers.fire(Id.of("chat_prompt.shown"), Map.of("kind", prompt.kind().id(), "subject", prompt.subject(),
                "choices", labels, "replaced", result == PromptState.Result.REPLACED));
        if (settings.get(TITLE)) alerts.title(values.get(PromptKeys.READY).isPresent() ? "Confirm" : "Confirm in chat", 1.5);
        if (settings.get(SOUND) && !(prompt.hoppity() && values.get(HOPPITY_PING).orElse(false))) {
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private void ask() {
        long left = settings.get(WINDOW_SECONDS) * 1000 - state.age(clock.millis());
        answer.question(state.current(), left).ifPresentOrElse(keys::ask, keys::clear);
    }

    private void refresh() {
        if (state.current() == null) return;
        if (!enabled(state.current())) {
            close("disabled");
            return;
        }
        state.resize(settings.get(WINDOW_SECONDS) * 1000);
        updateCard();
        tick();
    }

    private void updateCard() {
        if (settings.get(HUD)) {
            card.set(new Card(state.current().choices(), settings.get(WINDOW_SECONDS), settings.get(REMIND_SECONDS),
                    answer.yes(), answer.no()));
        } else card.clear();
    }

    private void tick() {
        if (state.current() == null) return;
        long seconds = state.secondsLeft(clock.millis());
        if (seconds == 0) {
            close("expired");
            return;
        }
        if (seconds != lastSeconds) left.set(seconds);
        lastSeconds = seconds;
        if (!state.current().hoppity() && !reminded && seconds <= settings.get(REMIND_SECONDS) && seconds < settings.get(WINDOW_SECONDS)) {
            reminded = true;
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            alerts.urgent(state.current().subject() + " · " + seconds + "s left", 2);
        }
    }

    private void close(String reason) {
        Prompt prompt = state.close(reason);
        if (prompt != null) closed(prompt, reason, state.openSeconds(clock.millis()));
    }

    private void closed(Prompt prompt, String reason, long age) {
        forgetCaller();
        open.set(false);
        kind.clear();
        subject.clear();
        choices.clear();
        left.clear();
        card.clear();
        keys.clear();
        triggers.fire(Id.of("chat_prompt.closed"), Map.of("kind", prompt.kind().id(), "subject", prompt.subject(),
                "reason", reason, "open_seconds", age));
    }

    static Element content(ValueReader reader) {
        Card model = reader.get(CARD).orElse(null);
        if (model == null || !reader.get(OPEN).orElse(false)) return Element.EMPTY;
        long seconds = reader.get(SECONDS_LEFT).orElse(0L);
        Tone tone = seconds <= model.remind() ? Tone.WARNING : Tone.NEUTRAL;
        Ready keys = reader.get(PromptKeys.READY).orElse(null);
        List<String> labels = new ArrayList<>(model.labels());
        String title = "Confirm";
        if (keys != null) {
            if (!keys.yesKey().isEmpty()) labels.set(model.yes(), keys.yesKey() + " · " + labels.get(model.yes()));
            if (!keys.noKey().isEmpty()) labels.set(model.no(), keys.noKey() + " · " + labels.get(model.no()));
            if (keys.careful() && !keys.yesKey().isEmpty()) {
                title = keys.armed() ? "Press " + keys.yesKey() + " again" : "Check first · press " + keys.yesKey() + " twice";
                tone = Tone.WARNING;
            }
        }
        // The compact HUD keeps two lines plus the meter. Keep all chips on one line.
        return Ui.card(Ui.header(title, Ui.value(seconds + "s left", tone)),
                Ui.header(reader.get(SUBJECT).orElse(""), Ui.choices(labels,
                        labels.size() == 1 ? 0 : model.yes())),
                Ui.meter((float) seconds / model.window(), tone == Tone.WARNING ? tone : Tone.ACCENT));
    }
}
