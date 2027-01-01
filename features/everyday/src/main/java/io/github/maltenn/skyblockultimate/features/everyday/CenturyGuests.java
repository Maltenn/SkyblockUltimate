package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.CenturyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.PlayerTag;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** While a Century Party Invitation or a slice of cake is in the hand: the players in view it still needs. */
@RegisterFeature(id = "everyday.century_guests")
public final class CenturyGuests implements Feature {
    private static final String PREFIX = "everyday.century_guests.";
    public static final Setting<Boolean> PARTY = Setting.toggle(PREFIX + "party", true);
    public static final Setting<Boolean> CAKE = Setting.toggle(PREFIX + "cake", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    /** Level colours the invitation in the hand still misses. */
    public static final ValueKey<Long> LEFT = ValueKey.of("everyday.century_colors_left", Long.class);
    /** Players in view the item in the hand works on. */
    public static final ValueKey<Long> NEARBY = ValueKey.of("everyday.century_players_nearby", Long.class);

    record Guest(String group, String name, long blocks) {}

    /** @param missing colours nobody in view has; {@code team} is empty for the invitation */
    record Card(String team, int left, List<Guest> guests, List<String> missing) {}

    static final ValueKey<Card> CARD = ValueKey.of("everyday.century_guests.card", Card.class);
    private static final Span MARK = new Span(" ◀", 0x55FF55, true);
    private static final int OUTLINE_ARGB = 0xAA55FF55;
    private static final int MOST = 30;
    /** Hypixel's day turns at midnight in New York. */
    private static final ZoneId RESET = ZoneId.of("America/New_York");
    private static final long ANSWER_MILLIS = 1_000;
    /** Who had enough cake, by account, and on which day. */
    private static final AcrossWarps<Map<String, LocalDate>> FULL = new AcrossWarps<>(HashMap::new);

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private InstantSource clock;
    private ValuePublisher<Long> left, nearby;
    private ValuePublisher<Card> card;
    private WorldShapes.Handle shapes;
    private NameTagText.Handle tags;
    private Subscription need, watch;
    private CenturyGoal goal;
    /** What each player drawn since the goal changed is good for, by entity. */
    private final Map<Integer, String> found = new HashMap<>();
    private Map<String, LocalDate> full;
    private List<Shape> drawn = List.of();
    private String clicked = "";
    private Instant clickedAt = Instant.EPOCH;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        full = FULL.of(values);
        left = context.own(values.publish(LEFT));
        nearby = context.own(values.publish(NEARBY));
        card = context.own(values.publish(CARD));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(this::release);

        for (var setting : List.of(PARTY, CAKE)) context.own(settings.onChange(setting, ignored -> held()));
        context.own(settings.onChange(OUTLINE, ignored -> update()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        context.on(MobsUpdated.class, ignored -> update());
        context.on(EntityUsed.class, event -> {
            if (!(goal instanceof CenturyGoal.Cake)) return;
            clicked = mobs.profile(event.id()).map(p -> p.uuid()).orElse("");
            clickedAt = clock.instant();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CenturyPatterns.FULL, ignored -> full()));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.century_guests")
                .name("Century guests").takesTurns("everyday.mayor", 21).rows(2).show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent()).content(CenturyGuests::content)
                .preview(CARD, new Card("", 3, List.of(new Guest("Yellow", "Alex", 12)),
                        List.of("White", "Dark Red"))).build()));
        held();
    }

    private void held() {
        Optional<SkyblockItem> item = values.get(SkyblockValues.HELD_ITEM);
        var next = item.flatMap(i -> CenturyGoal.of(i, settings.get(PARTY), settings.get(CAKE))).orElse(null);
        if (next == null) {
            release();
            return;
        }
        if (next.equals(goal)) return;
        goal = next;
        found.clear();
        if (tags == null) {
            tags = context.service(NameTagText.class).addPlayers(context.featureId(), this::mark);
            need = mobs.need();
            watch = mobs.watchBodies(Set.of("minecraft:player"));
        } else {
            tags.refresh();
        }
        update();
    }

    private void release() {
        goal = null;
        found.clear();
        clicked = "";
        if (tags != null) {
            tags.close();
            watch.close();
            need.close();
            tags = null;
        }
        draw(List.of());
        left.clear();
        nearby.clear();
        card.clear();
    }

    private boolean isFull(String uuid) {
        return LocalDate.ofInstant(clock.instant(), RESET).equals(full.get(uuid));
    }

    /**
     * Only name plates the game draws come here, once per change, so remembering the answer by entity is
     * enough for the outline and the card. Everybody is asked again when the goal changes.
     */
    private Optional<Edit> mark(PlayerTag tag) {
        found.remove(tag.entityId());
        if (goal == null || goal instanceof CenturyGoal.Cake && isFull(tag.uuid())) return Optional.empty();
        var group = goal.match(tag);
        if (group.isEmpty()) return Optional.empty();
        found.put(tag.entityId(), group.get());
        if (tag.spans().size() >= 16 || tag.plain().length() + MARK.text().length() > 64) return Optional.empty();
        var spans = new ArrayList<>(tag.spans());
        spans.add(MARK);
        return Optional.of(Edit.text(spans));
    }

    private void full() {
        if (clicked.isEmpty() || clock.instant().isAfter(clickedAt.plusMillis(ANSWER_MILLIS))) return;
        var today = LocalDate.ofInstant(clock.instant(), RESET);
        full.values().removeIf(day -> !day.equals(today));
        full.put(clicked, today);
        clicked = "";
        if (tags == null) return;
        found.clear();
        tags.refresh();
        update();
    }

    private void draw(List<Shape> next) {
        if (drawn.equals(next)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }

    private void update() {
        if (goal == null) return;
        var guests = new ArrayList<Guest>();
        var outlines = new ArrayList<Shape>();
        var self = mobs.player();
        for (var body : mobs.bodies()) {
            String group = found.get(body.id());
            if (group == null || !body.variant().equals("real") || guests.size() == MOST) continue;
            var profile = mobs.profile(body.id()).orElse(null);
            if (profile == null) continue;
            guests.add(new Guest(group, profile.name(),
                    self.map(p -> Math.round(p.distanceTo(body.position()))).orElse(0L)));
            outlines.add(new Shape.Outline(body.box(), OUTLINE_ARGB, false, false));
        }
        draw(settings.get(OUTLINE) ? outlines : List.of());
        nearby.set((long) guests.size());
        switch (goal) {
            case CenturyGoal.Cake cake -> {
                left.clear();
                card.set(new Card(cake.team(), 0, List.copyOf(guests), List.of()));
            }
            case CenturyGoal.Party party -> {
                left.set((long) party.missing().size());
                // One player per colour is enough, and bodies come nearest first.
                var first = new ArrayList<Guest>();
                var missing = new ArrayList<>(party.missing().stream().map(CenturyGoal.Levels::name).toList());
                for (var guest : guests) if (missing.remove(guest.group())) first.add(guest);
                card.set(new Card("", party.missing().size(), List.copyOf(first), List.copyOf(missing)));
            }
        }
    }

    static Element content(ValueReader values) {
        Card view = values.get(CARD).orElse(null);
        if (view == null) return Element.EMPTY;
        boolean more = values.get(HudWidget.EXPANDED).orElse(false);
        boolean party = view.team().isEmpty();
        // Two rows by default: the colours nobody has keep one of them.
        int most = more ? 13 : view.missing().isEmpty() ? 2 : 1;
        var rows = new ArrayList<Element>();
        for (var guest : view.guests().subList(0, Math.min(most, view.guests().size()))) {
            rows.add(party ? Ui.row(guest.group(), guest.name() + " · " + guest.blocks() + " " + Plural.of(guest.blocks(), "block"), Tone.SUCCESS)
                    : Ui.row(guest.name(), guest.blocks() + " " + Plural.of(guest.blocks(), "block"), Tone.SUCCESS));
        }
        if (party) {
            var lines = FruitBook.lines(view.missing(), 28, more ? 6 : 2).stream().map(Ui::line).toList();
            if (!lines.isEmpty()) rows.add(Element.column(Ui.ROW_GAP, lines));
        } else if (rows.isEmpty()) {
            rows.add(Ui.hint("Nobody in view"));
        }
        return Ui.card(party ? Ui.header("Century Party", Ui.value(view.left() + " left"))
                : Ui.header("Cake slice", Ui.value(view.team() + " team")), rows);
    }
}
