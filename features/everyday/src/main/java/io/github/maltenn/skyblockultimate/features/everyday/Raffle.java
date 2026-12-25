package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.RaffleRead.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

@RegisterFeature(id = "everyday.raffle")
public final class Raffle implements Feature {
    public static final Setting<Boolean> TASKS = Setting.toggle("everyday.raffle.tasks", true);
    public static final Setting<Boolean> PRIZES = Setting.toggle("everyday.raffle.prizes", true);
    public static final Setting<Boolean> DONE = Setting.toggle("everyday.raffle.done", false);
    public static final Setting<Boolean> PANEL = Setting.toggle("everyday.raffle.panel", true);

    static final ValueKey<Long> LEFT = ValueKey.of("everyday.raffle_tasks_left", Long.class);
    static final ValueKey<Long> COMPLETED = ValueKey.of("everyday.raffle_tasks_done", Long.class);
    static final ValueKey<Long> WAITING = ValueKey.of("everyday.raffle_prizes_waiting", Long.class);

    private FeatureContext ctx;
    private Settings settings;
    private Values values;
    private final Map<ValueKey<Long>, ValuePublisher<Long>> counts = new HashMap<>();
    private final Map<Kind, Map<String, State>> previous = new EnumMap<>(Kind.class);
    private final List<Subscription> views = new ArrayList<>();
    private Menu open;
    private List<Slot> slots = List.of();
    private Element panel = Element.EMPTY;

    public static void registerPatterns(BiConsumer<String, TextPattern> observed, Consumer<TextPattern> unverified) {
        String tasks = "Skyblocker RaffleTaskHighlight.java, SkyHanni SkyblockGuideHighlightFeature.kt century.";
        String prizes = "Skyblocker RaffleRewardHighlight.java";
        observed.accept(tasks + "inventory", RafflePatterns.TASKS_TITLE);
        observed.accept(tasks + "condition", RafflePatterns.TASK_STATE);
        observed.accept(prizes, RafflePatterns.PREVIOUS_TITLE);
        observed.accept(prizes, RafflePatterns.PRIZE_CLAIMED);
        observed.accept(prizes, RafflePatterns.PRIZE_WAITING);
    }

    @Override public void activate(FeatureContext context) {
        ctx = context;
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        for (var key : List.of(LEFT, COMPLETED, WAITING)) counts.put(key, ctx.own(values.publish(key)));
        ctx.own(this::reset);
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            reset();
            counts.keySet().forEach(key -> publish(key, 0));
        }));
        for (var toggle : List.of(TASKS, PRIZES, DONE, PANEL)) {
            settings.get(toggle);
            ctx.own(settings.onChange(toggle, ignored -> refresh()));
        }
        ctx.on(GameContextChanged.class, ignored -> reset());
        ctx.on(ServerChanged.class, ignored -> reset());
        ctx.on(MenuChanged.class, event -> menu(event.menu()));
        menu(ctx.service(SkyblockState.class).menu());
    }

    private void reset() {
        previous.clear();
        leave();
    }

    private void leave() {
        closeViews();
        open = null;
        slots = List.of();
        panel = Element.EMPTY;
    }

    private void menu(Optional<Menu> current) {
        var kind = current.flatMap(menu -> RaffleRead.kind(menu.title()));
        if (kind.isEmpty() || current.orElseThrow().items().isEmpty()) {
            if (open != null) leave();
            return;
        }
        Menu next = current.orElseThrow();
        if (next.equals(open)) return;
        open = next;
        var reader = new RaffleRead(kind.get());
        slots = next.items().stream().map(reader::slot).flatMap(Optional::stream).toList();
        panel = summary(reader.kind());
        refresh();
        transitions(reader.kind());
    }

    private Element summary(Kind kind) {
        if (kind == Kind.TASKS) {
            long left = slots.stream().filter(slot -> slot.state() == State.TASK_OPEN).count();
            publish(LEFT, left);
            publish(COMPLETED, slots.size() - left);
            return left == 0 ? Element.EMPTY
                    : Ui.card(Ui.header("Raffle", Ui.value(left + "/" + slots.size() + " tasks left", Tone.WARNING)));
        }
        long waiting = slots.stream().filter(slot -> slot.state() == State.PRIZE_WAITING).count();
        publish(WAITING, waiting);
        return waiting == 0 ? Element.EMPTY
                : Ui.card(Ui.header("Raffle", Ui.value(waiting + (waiting == 1 ? " prize" : " prizes") + " to reveal", Tone.WARNING)));
    }

    private void publish(ValueKey<Long> key, long count) {
        if (values.get(key).orElse(0L) == count) return;
        if (count == 0) counts.get(key).clear();
        else counts.get(key).set(count);
    }

    private void transitions(Kind kind) {
        var now = new HashMap<String, State>();
        for (var slot : slots) now.put(slot.name(), slot.state());
        var before = previous.put(kind, now);
        if (before == null) return;
        var triggers = ctx.service(Triggers.class);
        now.forEach((name, state) -> {
            if (state == State.TASK_DONE && before.get(name) == State.TASK_OPEN) {
                triggers.fire(Id.of("everyday.raffle_task_done"), Map.of("task", name));
            } else if (state == State.PRIZE_CLAIMED && before.get(name) == State.PRIZE_WAITING) {
                triggers.fire(Id.of("everyday.raffle_prize_revealed"), Map.of("raffle", name));
            }
        });
    }

    private void closeViews() {
        views.forEach(Subscription::close);
        views.clear();
    }

    private void refresh() {
        closeViews();
        if (open == null) return;
        var marks = RaffleMarks.build(slots, settings.get(TASKS), settings.get(PRIZES), settings.get(DONE));
        views.add(ctx.service(SlotOverlays.class).addMenuSlots(ctx.featureId(), (item, menu) ->
                menu.equals(open) ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty()));
        if (settings.get(PANEL)) {
            views.add(ctx.service(MenuPanels.class).add(ctx.featureId(), contents ->
                    open.equals(contents.menu().orElse(null)) ? panel : Element.EMPTY));
        }
    }
}
