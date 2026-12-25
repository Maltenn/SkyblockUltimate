package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** The only output is local. A vote is provisional until the party confirms it. */
@RegisterFeature(id = "dungeons.quiz", islands = {"dungeon"})
public final class Quiz implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.quiz.hud", true);
    public static final Setting<Boolean> UNKNOWN_LINE = Setting.toggle("dungeons.quiz.unknown_line", true).more();
    public static final Setting<String> WRONG_OPTIONS = Setting.choice("dungeons.quiz.wrong_options", "dim",
            "keep", "dim", "hide");
    public static final Setting<Boolean> BUTTON = Setting.toggle("dungeons.quiz.button", true);
    public static final Setting<Boolean> VOTE_CHECK = Setting.toggle("dungeons.quiz.vote_check", true).more();
    public static final Setting<Boolean> HIDE_CHATTER = Setting.toggle("dungeons.quiz.hide_chatter", false).more();
    public static final Setting<Boolean> SOUND = Setting.toggle("dungeons.quiz.sound", false);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.quiz_state", String.class);
    public static final ValueKey<String> ANSWER = ValueKey.of("dungeon.quiz_answer", String.class);
    public static final ValueKey<String> QUESTION = ValueKey.of("dungeon.quiz_question", String.class);
    public static final ValueKey<Long> ROUND = ValueKey.of("dungeon.quiz_round", Long.class);
    /** Seconds until the next question. */
    public static final ValueKey<Double> NEXT_IN = ValueKey.of("dungeon.quiz_next_in", Double.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.quiz_card", Card.class);
    private static final System.Logger LOG = System.getLogger(Quiz.class.getName());

    record Card(int number, String slug, String label, Tone tone) {
        Element render() {
            return DungeonCard.step("Quiz", "Question " + number + "/3", switch (label) {
                case "waiting" -> "";
                case "unknown" -> "Answer not known";
                case "unsure" -> "Not sure";
                default -> label.startsWith("in ") ? "Next " + label : label;
            }, tone);
        }
    }

    /** What the question is about. The question itself stands in chat. */
    static String topic(String slug) {
        if (slug.startsWith("souls_")) return "Fairy Souls";
        if (slug.equals("not_spiders_den")) return "Not in the Spider's Den";
        if (slug.equals("not_end_dragon")) return "Not an End dragon";
        String words = slug.replace('_', ' ');
        return words.isEmpty() ? "" : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private final RunClock run = new RunClock();
    private final Set<String> warned = new HashSet<>();
    private final Set<Character> edited = new HashSet<>();
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private SkyblockState game;
    private InstantSource clock;
    private Values values;
    private QuizFilter filter;
    private QuizButton button;
    private ValuePublisher<String> state;
    private ValuePublisher<String> answer;
    private ValuePublisher<String> question;
    private ValuePublisher<Long> number;
    private ValuePublisher<Double> nextIn;
    private ValuePublisher<Card> card;
    private final TickClock ticks = new TickClock();
    private long asked;
    private int wait;
    private final PuzzleRows puzzleRows = new PuzzleRows();
    private TabList previous;
    private boolean tabSeen;
    private boolean listed;
    private final PuzzleEnd end = new PuzzleEnd();
    private int index = 1;
    private QuizRound round = new QuizRound();
    private boolean published;

    // ChatPatterns groups have no ordering contract. Join matches at the same line's ChatReceived.
    private TextMatch option;
    private TextMatch vote;
    private TextMatch correct;
    private String terminal;
    private boolean matched;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        game = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        answer = context.own(values.publish(ANSWER));
        question = context.own(values.publish(QUESTION));
        number = context.own(values.publish(ROUND));
        nextIn = context.own(values.publish(NEXT_IN));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.quiz").takesTurns("dungeons.score", 50).name("Dungeon quiz")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 170)).show(Show.ALWAYS)
                .content(v -> DungeonCard.alone(v, reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY)))
                .preview(CARD, new Card(2, "glass_vendor", "ⓑ Wool Weaver", Tone.ACCENT)).build()));
        context.own(settings.onChange(HUD, enabled -> updateCard()));
        button = new QuizButton(context);
        filter = new QuizFilter(game, settings, clock, this::active);
        context.own(context.service(ChatFilter.class).add(context.featureId(), filter));
        subscribe(context);
        run.update(DungeonText.lines(game.sidebar()));
        context.on(SidebarChanged.class, event -> {
            boolean hadFloor = run.floor() != null;
            if (run.update(DungeonText.lines(event.sidebar())) && hadFloor) {
                clear();
                previous = game.tabList();
                end.clear();
                tabSeen = false;
                listed = false;
            }
        });
        context.on(TabWidgetChanged.class, event -> tab());
        context.scheduler().every(5, this::tab);
        context.scheduler().every(2, this::count);
        context.on(ConnectionSample.class, sample -> ticks.accept(sample, clock.millis()));
        context.on(ServerHeartbeat.class, beat -> ticks.accept(beat, clock.millis()));
        tab();
    }

    private void subscribe(FeatureContext context) {
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        for (var entry : QuizData.ENTRIES) {
            context.own(chat.on(owner, entry.question(), m -> {
                if (active() && !published && round.size() == 0) {
                    round.question(entry.slug());
                    waiting();
                }
            }));
            if (entry.answer() != null) {
                context.own(chat.on(owner, entry.answer(), m -> matched |= round.entry() == entry));
            }
        }
        context.own(chat.on(owner, QuizData.OPTION, m -> option = m));
        context.own(chat.on(owner, QuizData.START, m -> countdown(220)));
        context.own(chat.on(owner, QuizData.MORE, m -> countdown(100)));
        context.own(chat.on(owner, QuizData.VOTE, m -> vote = m));
        context.own(chat.on(owner, QuizData.CORRECT, m -> correct = m));
        context.own(chat.on(owner, QuizData.DONE, m -> terminal = "done"));
        context.own(chat.on(owner, QuizData.FAILED, m -> terminal = "failed"));
        context.on(ChatReceived.class, line -> {
            try {
                if (active()) receive(line.text());
            } finally {
                option = vote = correct = null;
                terminal = null;
                matched = false;
            }
        });
    }

    private boolean active() {
        return !end.over() && (listed || !tabSeen);
    }

    private void tab() {
        var current = game.tabList();
        if (end.reopened(current, puzzleRows, CluePatterns.QUIZ.compiled())) previous = null;
        if (end.over() || current == previous) return;
        previous = current;
        tabSeen |= !current.equals(TabList.EMPTY);
        for (String statusLine : puzzleRows.read(current, DungeonText.PUZZLE.compiled(), CluePatterns.QUIZ.compiled())) {
            // A result already there when we (re)join is no news.
            boolean seen = listed || published || round.entry() != null || index > 1;
            listed = true;
            if (!"✦".equals(statusLine)) {
                finish("✔".equals(statusLine) ? "done" : "failed", seen);
                end.shown();
            } else if (!published) {
                waiting();
            }
            return;
        }
        if (tabSeen) {
            listed = false;
            clear();
        }
    }

    private void receive(String line) {
        boolean changed = filter.edited(line);
        if (option != null && !published) {
            String letter = option.group("letter");
            String text = option.group("text");
            if (letter == null || letter.isEmpty()) return;
            char key = letter.charAt(0);
            if (changed) edited.add(key);
            round.option(key, text, round.verdict(matched, text, clock.instant()));
        }
        if (!published && round.size() > 0 && (round.size() == 3 || option == null)) publish();
        if (vote != null) {
            checkVote();
        } else if (terminal != null) {
            finish(terminal, true);
        } else if (correct != null) {
            int solved = "123".indexOf(correct.group("number")) + 1;
            if (solved >= index && solved < 3) {
                index = solved + 1;
                next();
                waiting();
            }
        }
    }

    private void countdown(int length) {
        if (!active()) return;
        asked = clock.millis();
        wait = length;
        ticks.since(asked, asked);
        count();
    }

    private void count() {
        if (wait == 0) return;
        double left = wait - ticks.since(asked, clock.millis()).ticks();
        if (left <= 0 || round.entry() != null || published || !active()) {
            wait = 0;
            nextIn.clear();
        } else {
            nextIn.set(Math.ceil(left / 2) / 10);
        }
        updateCard();
    }

    private void waiting() {
        number.set((long) index);
        state.set("waiting");
        if (round.entry() != null) question.set(round.slug());
        updateCard();
    }

    private void publish() {
        published = true;
        String slug = round.slug();
        number.set((long) index);
        question.set(slug);
        state.set(round.state());
        updateCard();
        var result = round.answer();
        if (result.isEmpty()) {
            // None of the options fits: leave this question alone from now on.
            if (round.entry() != null && round.size() == 3 && round.candidates().isEmpty()) filter.disable(slug);
            triggers.fire(Id.of("dungeon.quiz_unknown"), Map.of("question", slug));
            if (settings.get(UNKNOWN_LINE)) {
                String choices = round.candidates().stream().map(o -> String.valueOf(o.letter()))
                        .collect(Collectors.joining(" or "));
                alerts.chat(round.entry() == null ? "Quiz: answer not known"
                        : "Quiz: not sure" + (choices.isEmpty() ? "" : ", " + choices));
            }
            return;
        }
        var pick = result.get();
        answer.set(pick.label());
        button.answer(pick);
        String source = switch (round.entry().kind()) {
            case FIXED -> "data";
            case EXCLUDE -> "exclude";
            case YEAR -> "clock";
        };
        if (edited.contains(pick.letter())) {
            filter.disable(slug);
            LOG.log(System.Logger.Level.WARNING, "Quiz filter disagrees with dispatch for " + slug);
            triggers.fire(Id.of("dungeon.quiz_mismatch"), Map.of("question", slug));
            alerts.chat("Quiz correction: the answer is " + pick.label());
        } else {
            alerts.chat("Quiz ✔ " + pick.label(), source.equals("clock")
                    ? "From the SkyBlock calendar" : "From our list of answers, not checked in the game");
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        triggers.fire(Id.of("dungeon.quiz_answer"), Map.of("question", slug, "letter", String.valueOf(pick.letter()),
                "text", pick.text(), "source", source));
    }

    private void checkVote() {
        if (!published || round.answer().isEmpty()) return;
        String player = vote.group("player");
        String picked = vote.group("letter");
        String right = String.valueOf(round.answer().orElseThrow().letter());
        if (player != null && picked != null && !right.equals(picked) && warned.add(player)) {
            if (settings.get(VOTE_CHECK)) alerts.line(player + " picked " + picked + ", the answer is " + right, 3);
            triggers.fire(Id.of("dungeon.quiz_vote_wrong"), Map.of("player", player, "picked", picked, "answer", right));
        }
    }

    private void updateCard() {
        if (!active() || !settings.get(HUD) || (!listed && round.entry() == null && !published)) {
            card.clear();
        } else if (!published) {
            card.set(new Card(index, round.entry() == null ? "" : round.slug(),
                    values.get(NEXT_IN).map(s -> "in " + s + "s").orElse("Waiting"), Tone.NEUTRAL));
        } else {
            card.set(new Card(index, round.slug(), round.answer().map(QuizRound.Option::label)
                    .orElse(round.entry() == null ? "Not known" : "Not sure"),
                    round.answer().isPresent() ? Tone.ACCENT : Tone.WARNING));
        }
    }

    private void finish(String outcome, boolean news) {
        if (end.over()) return;
        end.puzzle();
        state.set(outcome);
        if (news) triggers.fire(Id.of("dungeon.quiz_" + outcome), Map.of());
        clear();
    }

    private void next() {
        round = new QuizRound();
        published = false;
        warned.clear();
        edited.clear();
        question.clear();
        answer.clear();
        button.answer(null);
    }

    private void clear() {
        next();
        filter.reset();
        index = 1;
        wait = 0;
        nextIn.clear();
        number.clear();
        state.clear();
        card.clear();
    }
}
