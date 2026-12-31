package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.Map;
import java.util.Objects;

// The Hub's live mode and our island id are both "hub".
@RegisterFeature(id = "world.diana_sphinx", islands = {"hub"})
public final class DianaSphinx implements Feature {
    private static final String PREFIX = "world.diana_sphinx.";
    public static final Setting<Boolean> MARK = Setting.toggle(PREFIX + "mark", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> UNKNOWN_LINE = Setting.toggle(PREFIX + "unknown_line", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);

    public static final Setting<Boolean> TIDY = Setting.toggle(PREFIX + "tidy", false).onlyIf(MARK);

    static final ValueKey<String> QUESTION = ValueKey.of("diana.sphinx_question", String.class);
    static final ValueKey<String> ANSWER = ValueKey.of("diana.sphinx_answer", String.class);
    static final ValueKey<String> STATE = ValueKey.of("diana.sphinx_state", String.class);
    static final ValueKey<Long> RIGHT = ValueKey.of("diana.sphinx_right", Long.class);
    static final ValueKey<Long> WRONG = ValueKey.of("diana.sphinx_wrong", Long.class);

    private final SphinxRound round = new SphinxRound();
    private final SphinxBlock block = new SphinxBlock();
    private ChatFilter chatFilter;
    private FeatureContext context;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Settings settings;
    private Values values;
    private SphinxFilter filter;
    private Subscription timer;
    private boolean active;
    private Output<String> question, answer, state;
    private Output<Long> right, wrong;
    private Output<SphinxCard> card;

    private record Output<T>(Values values, ValueKey<T> key, ValuePublisher<T> publisher) {
        void set(T value) {
            if (Objects.equals(values.get(key).orElse(null), value)) return;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    private <T> Output<T> output(ValueKey<T> key) {
        return new Output<>(values, key, context.own(values.publish(key)));
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        question = output(QUESTION);
        answer = output(ANSWER);
        state = output(STATE);
        right = output(RIGHT);
        wrong = output(WRONG);
        card = output(SphinxCard.CARD);
        filter = new SphinxFilter(clock);
        chatFilter = context.service(ChatFilter.class);
        context.own(chatFilter.add(context.featureId(), filter));
        context.own(context.service(Hud.class).add(SphinxCard.widget()));
        context.own(() -> enabled(false));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(settings.onChange(MARK, ignored -> refresh()));
        context.own(settings.onChange(HUD, ignored -> publish()));
        subscribe();
        refresh();
    }

    private void refresh() {
        enabled(settings.get(MARK) && values.get(SkyblockValues.ISLAND).map(Islands::id).filter("hub"::equals).isPresent());
    }

    private void enabled(boolean enabled) {
        active = enabled;
        filter.active(enabled);
        if (!enabled) {
            clearLine();
            closeRound();
            block.clear();
            right.set(null);
            wrong.set(null);
        }
    }

    // Dispatch order across keys is unspecified. Join the matches at this line's ChatReceived.
    private SphinxPatterns.Entry entry;
    private TextMatch option, result;
    private boolean header, matched;

    private void subscribe() {
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        context.own(chat.on(owner, SphinxPatterns.HEADER, m -> header = active));
        context.own(chat.on(owner, SphinxPatterns.RESULT, m -> { if (active) result = m; }));
        context.own(chat.on(owner, SphinxPatterns.OPTION, m -> { if (active) option = m; }));
        for (var pair : SphinxPatterns.ENTRIES) {
            context.own(chat.on(owner, pair.question(), m -> { if (active) entry = pair; }));
            context.own(chat.on(owner, pair.answer(), m -> matched |= active && round.entry() == pair));
        }
        context.on(ChatReceived.class, event -> {
            if (!active) return;
            try {
                receive(event.text());
            } finally {
                clearLine();
            }
        });
    }

    private void clearLine() {
        entry = null;
        option = result = null;
        header = matched = false;
    }

    /** Whether it was right stays in the chat, the question goes. */
    private void tidy(String line) {
        if (result == null) {
            block.read(line, header, option != null, clock.millis());
            return;
        }
        var lines = block.answered(clock.millis());
        if (lines.isEmpty() || !settings.get(TIDY)) return;
        chatFilter.takeBack(context.featureId(), lines, ChatFilter.Kind.of("Answered Sphinx questions", settings, TIDY));
    }

    private void receive(String line) {
        tidy(line);
        if (!header && round.phase() == SphinxRound.Phase.IDLE) return;
        long now = clock.millis();
        if (header) {
            round.header(now);
            publish();
            if (timer == null) timer = context.scheduler().every(20, () -> {
                if (round.expire(clock.millis())) closeRound();
            });
        } else if (round.expire(now)) {
            closeRound();
        } else if (result != null) {
            if (round.phase() == SphinxRound.Phase.OPEN) {
                boolean won = result.group("verdict").equals("Right");
                (won ? right : wrong).set(values.get(won ? RIGHT : WRONG).orElse(0L) + 1);
                triggers.fire(Id.of("diana.sphinx_result"), Map.of("question", round.slug(), "right", won));
            }
            closeRound();
        } else if (round.open(line, entry, now)) {
            publish();
            triggers.fire(Id.of("diana.sphinx_question"), Map.of("question", round.slug(), "known", entry != null));
            if (entry == null) {
                if (settings.get(UNKNOWN_LINE)) alerts.chat("Sphinx: question not known", round.question());
                triggers.fire(Id.of("diana.sphinx_unknown"), Map.of("question", round.question()));
            }
        } else if (option != null) {
            boolean waiting = round.answer() == null;
            if (!round.option(option.group("letter"), option.group("text"), matched, now)) return;
            if (waiting && round.answer() != null) {
                publish();
                var found = round.answer();
                if (settings.get(LINE)) alerts.asked("Sphinx ✔ " + found.display(), 5);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                triggers.fire(Id.of("diana.sphinx_answer"), Map.of("question", round.slug(),
                        "letter", found.letter(), "text", found.text()));
            } else if (round.mismatch()) {
                publish();
                String expected = round.entry().expected();
                if (settings.get(UNKNOWN_LINE)) alerts.chat("Sphinx: no option matches " + expected);
                triggers.fire(Id.of("diana.sphinx_mismatch"), Map.of("question", round.slug(), "answer", expected));
            }
        }
    }

    private void closeRound() {
        if (timer != null) timer.close();
        timer = null;
        round.reset();
        publish();
    }

    private void publish() {
        if (round.phase() != SphinxRound.Phase.OPEN) {
            question.set(null);
            answer.set(null);
            state.set(null);
            card.set(null);
            return;
        }
        question.set(round.slug());
        var known = round.entry();
        var found = round.answer();
        String text = known == null ? null : found == null ? known.expected() : found.display();
        answer.set(text);
        state.set(known == null ? "unknown" : round.mismatch() ? "mismatch" : found == null ? "waiting" : "answer");
        if (!settings.get(HUD)) card.set(null);
        else if (known == null) card.set(new SphinxCard("unknown", "not known", Tone.WARNING));
        else if (round.mismatch()) card.set(new SphinxCard(known.label(), "no match", Tone.WARNING));
        else card.set(new SphinxCard(known.label(), text, found == null ? Tone.NEUTRAL : Tone.SUCCESS));
    }
}
