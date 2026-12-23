package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.FruitBowlPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.PlayerTag;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** While a Fruit Bowl is in the hand: the profile names it still misses, and who was already asked. */
@RegisterFeature(id = "everyday.fruit_bowl")
public final class FruitBowl implements Feature {
    public static final Setting<Boolean> MARK = Setting.toggle("everyday.fruit_bowl.mark", true);
    public static final ValueKey<Long> LEFT = ValueKey.of("everyday.fruit_bowl_left", Long.class);

    record Card(List<String> names) {}

    static final ValueKey<Card> CARD = ValueKey.of("everyday.fruit_bowl.card", Card.class);
    static final String LABEL = "asked";
    private static final Span TICK = new Span(" ✓", 0x9AA0B8, false);
    private static final Told TOLD = new Told(Duration.ofMinutes(5));

    private FeatureContext context;
    private Settings settings;
    private Tracker tracker;
    private ValuePublisher<Long> left;
    private ValuePublisher<Card> card;
    private Told.News news;
    private NameTagText.Handle marks;
    private FruitBook book = new FruitBook();
    private String profile = "";
    private final Set<String> missing = new LinkedHashSet<>();
    /** The name in the latest answer, until the game says what it did. */
    private String answer = "";
    private boolean complete;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("everyday_fruit_bowl"));
        Values values = context.service(Values.class);
        left = context.own(values.publish(LEFT));
        card = context.own(values.publish(CARD));
        news = TOLD.open(context);
        context.own(this::unmark);

        profile(values.get(SkyblockValues.PROFILE_ID));
        context.own(values.observe(SkyblockValues.PROFILE_ID, this::profile));
        held(values.get(SkyblockValues.HELD_ITEM));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::held));
        context.own(settings.onChange(MARK, ignored -> mark()));

        ChatPatterns chat = context.service(ChatPatterns.class);
        Id owner = context.featureId();
        context.own(chat.on(owner, FruitBowlPatterns.ASKED, match -> asked(match.group("player"), match.group("name"))));
        context.own(chat.on(owner, FruitBowlPatterns.DUPLICATE, ignored -> have(answer)));
        context.own(chat.on(owner, FruitBowlPatterns.ADDED, match -> have(match.group("name"))));
        context.own(chat.on(owner, FruitBowlPatterns.COMPLETE, ignored -> completed()));

        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.fruit_bowl")
                .name("Fruit Bowl").takesTurns("everyday.mayor", 20).rows(2).show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent()).content(FruitBowl::content)
                .preview(CARD, new Card(List.of("Grapes", "Lime", "Mango"))).build()));
    }

    /** A warp hides the profile for a moment: only another id changes the book. */
    private void profile(Optional<String> id) {
        if (id.isEmpty() || id.get().equals(profile)) return;
        var early = profile.isEmpty() ? book : new FruitBook();
        profile = id.get();
        book = FruitBook.decode(tracker.label(LABEL).orElse(""));
        answer = "";
        if (early.size() > 0) {
            book.addAll(early);
            save();
        }
        // After a warp the bowl is read before the profile is known.
        if (!missing.isEmpty()) news.over(profile);
        mark();
    }

    private void save() {
        if (!profile.isEmpty()) tracker.setLabel(LABEL, book.encode());
    }

    private void held(Optional<SkyblockItem> item) {
        missing.clear();
        item.filter(i -> i.id().equals("FRUIT_BOWL")).ifPresent(i -> missing.addAll(FruitBook.missing(i.lore())));
        if (!missing.isEmpty()) {
            complete = false;
            news.over(profile);
        }
        show();
    }

    private void asked(String player, String name) {
        answer = name;
        book.ask(player, name);
        save();
        mark();
    }

    private void have(String name) {
        answer = "";
        if (missing.remove(name)) show();
    }

    private void completed() {
        missing.clear();
        show();
        if (complete) return;
        complete = true;
        if (!news.again(profile)) context.service(Alerts.class).line("Fruit Bowl complete", 3);
    }

    private void show() {
        if (missing.isEmpty()) {
            left.clear();
            card.clear();
        } else {
            left.set((long) missing.size());
            card.set(new Card(List.copyOf(missing)));
        }
        mark();
    }

    /** The game's own name plates of players met before, only while the bowl is in the hand. */
    private void mark() {
        if (missing.isEmpty() || book.size() == 0 || !settings.get(MARK)) {
            unmark();
        } else if (marks == null) {
            marks = context.service(NameTagText.class).addPlayers(context.featureId(), this::tick);
        } else {
            marks.refresh();
        }
    }

    private void unmark() {
        if (marks != null) marks.close();
        marks = null;
    }

    private Optional<Edit> tick(PlayerTag tag) {
        if (!book.done(tag.name(), missing) || tag.spans().size() >= 16
                || tag.plain().length() + TICK.text().length() > 64) return Optional.empty();
        var spans = new ArrayList<>(tag.spans());
        spans.add(TICK);
        return Optional.of(Edit.text(spans));
    }

    static Element content(ValueReader values) {
        Card view = values.get(CARD).orElse(null);
        if (view == null) return Element.EMPTY;
        int most = values.get(HudWidget.EXPANDED).orElse(false) ? 12 : 3;
        // One column, so the HUD never folds names into a "+n more" that counts lines.
        List<Element> lines = FruitBook.lines(view.names(), 28, most).stream().map(Ui::line).toList();
        return Ui.card(Ui.header("Fruit Bowl", Ui.value(view.names().size() + " left")),
                List.of(Element.column(Ui.ROW_GAP, lines)));
    }
}
