package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "items.superpairs")
public final class Superpairs implements Feature {
    public static final Setting<Boolean> ITEMS = Setting.toggle("items.superpairs.items", true);
    public static final Setting<Boolean> MARKS = Setting.toggle("items.superpairs.marks", true);
    public static final Setting<Boolean> LETTERS = Setting.toggle("items.superpairs.letters", true).more();
    public static final Setting<Boolean> MATCH_HINT = Setting.toggle("items.superpairs.match_hint", true).more();
    public static final Setting<Boolean> DIM_COLLECTED = Setting.toggle("items.superpairs.dim_collected", false).more();
    public static final Setting<Boolean> PANEL = Setting.toggle("items.superpairs.panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle("items.superpairs.hover", true);
    public static final Setting<Boolean> ADVICE = Setting.toggle("items.superpairs.advice", true).onlyIf(PANEL);

    public static final ValueKey<String> TIER = ValueKey.of("items.superpairs_tier", String.class);
    public static final ValueKey<Long> CLICKS_LEFT = ValueKey.of("items.superpairs_clicks_left", Long.class);
    public static final ValueKey<Long> KNOWN_PAIRS = ValueKey.of("items.superpairs_known_pairs", Long.class);
    public static final ValueKey<Long> SEEN_ONCE = ValueKey.of("items.superpairs_seen_once", Long.class);
    public static final ValueKey<Long> UNSEEN = ValueKey.of("items.superpairs_unseen", Long.class);
    public static final ValueKey<Long> COLLECTED = ValueKey.of("items.superpairs_collected", Long.class);
    public static final ValueKey<Boolean> MATCH_READY = ValueKey.of("items.superpairs_match_ready", Boolean.class);
    public static final ValueKey<Long> GAMES = ValueKey.of("items.superpairs_games", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of("items.superpairs_best", Long.class);

    private ValuePublisher<String> tier;
    private ValuePublisher<Long> clicksLeft;
    private ValuePublisher<Long> knownPairs;
    private ValuePublisher<Long> seenOnce;
    private ValuePublisher<Long> unseen;
    private ValuePublisher<Long> collected;
    private ValuePublisher<Boolean> matchReady;
    private ValuePublisher<Long> games;
    private ValuePublisher<Long> best;
    private Id owner;
    private Settings settings;
    private SkyblockState game;
    private SlotOverlays overlays;
    private Subscription overlay;
    private Subscription picture;
    private Menu shown;
    private Map<Integer, Optional<MenuItem>> faces = Map.of();
    private MenuPanels panels;
    private Subscription hover;
    private Subscription panel;
    private Triggers triggers;
    private PairHistory history;
    private PairBoard board;
    private PairWorth worth;
    private Map<Integer, SlotDecoration> decorations = Map.of();
    private final Set<Integer> powerups = new HashSet<>();
    private Card announced;
    private boolean started;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        game = context.service(SkyblockState.class);
        overlays = context.service(SlotOverlays.class);
        triggers = context.service(Triggers.class);
        worth = new PairWorth(context.service(Prices.class));
        var tracker = context.service(Trackers.class).tracker(owner);
        history = new PairHistory(new PairHistory.Store() {
            public void add(String key, long amount) { tracker.add(key, amount); }
            public long total(String key) { return (long) tracker.total(key); }
            public Optional<String> label(String key) { return tracker.label(key); }
            public void setLabel(String key, String value) { tracker.setLabel(key, value); }
        });
        var values = context.service(Values.class);
        tier = context.own(values.publish(TIER));
        clicksLeft = context.own(values.publish(CLICKS_LEFT));
        knownPairs = context.own(values.publish(KNOWN_PAIRS));
        seenOnce = context.own(values.publish(SEEN_ONCE));
        unseen = context.own(values.publish(UNSEEN));
        collected = context.own(values.publish(COLLECTED));
        matchReady = context.own(values.publish(MATCH_READY));
        games = context.own(values.publish(GAMES));
        best = context.own(values.publish(BEST));
        panels = context.service(MenuPanels.class);
        context.own((Subscription) this::removePanels);
        for (var setting : List.of(PANEL, ADVICE, HOVER)) {
            context.own(settings.onChange(setting, ignored -> refreshPanels()));
        }
        context.own((Subscription) this::removeOverlay);
        for (var setting : List.of(ITEMS, MARKS, LETTERS, MATCH_HINT, DIM_COLLECTED)) {
            context.own(settings.onChange(setting, ignored -> {
                removeOverlay();
                if (board != null) refresh();
            }));
        }
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.on(MenuChanged.class, this::changed);
        changed(new MenuChanged(game.menu(), Optional.empty()));
    }

    private static final TitleMatch BOARD_TITLE = new TitleMatch(SuperpairsPatterns.TITLE);

    private boolean active(Menu menu) {
        return board != null && menu.equals(game.menu().orElse(null))
                && BOARD_TITLE.test(menu.title());
    }

    private void changed(MenuChanged change) {
        Menu menu = change.menu().orElse(null);
        if (menu == null && board == null) return;
        var title = menu != null && BOARD_TITLE.test(menu.title())
                ? SuperpairsPatterns.TITLE.compiled().matcher(menu.title()) : null;
        if (title == null || !title.matches()) {
            if (board != null) {
                if (menu == null || SuperpairsPatterns.OVER.compiled().matcher(menu.title()).matches()) finish();
                reset();
            }
            return;
        }
        if (change.opened() || board == null) {
            reset();
            board = new PairBoard(SuperpairsTier.of(title.group("tier")));
        }
        shown = menu;
        if (menu.items().isEmpty()) return;
        board.observe(menu, board.sequence() + 1);
        if (!started) refreshPanels();
        refresh();
        publish();
        if (!started) {
            started = true;
            triggers.fire(Id.of("items.superpairs_started"), Map.of("tier", board.tier().id(),
                    "cards", (long) board.unseen() + board.cards().size()));
        }
        if (board.open() == null) announced = null;
        if (board.matchReady().isPresent() && announced != board.open()) {
            announced = board.open();
            triggers.fire(Id.of("items.superpairs_match_ready"), Map.of("label", announced.label(),
                    "letter", board.letter(announced.slot())));
        }
        for (Card card : board.cards()) {
            if (card.powerup() && powerups.add(card.slot())) {
                triggers.fire(Id.of("items.superpairs_powerup"), Map.of("label", card.label()));
            }
        }
    }

    private void publish() {
        tier.set(board.tier().id());
        board.clicksLeft().ifPresentOrElse(clicksLeft::set, clicksLeft::clear);
        knownPairs.set((long) board.knownPairs());
        seenOnce.set(board.seenOnce());
        unseen.set((long) board.unseen());
        collected.set((long) board.collected());
        matchReady.set(board.matchReady().isPresent());
        games.set(history.games(board.tier()));
        best.set(history.best(board.tier()));
    }

    private void finish() {
        if (board.cards().isEmpty()) return;
        long unused = board.clicksLeft().orElse(0);
        long seen = board.cards().size();
        history.finish(board.tier(), board.collected(), seen, unused);
        triggers.fire(Id.of("items.superpairs_finished"), Map.of("tier", board.tier().id(),
                "collected", (long) board.collected(), "seen", seen, "clicks_unused", unused));
    }

    private void refresh() {
        decorations = PairMarks.marks(board, new PairMarks.Options(settings.get(MARKS), settings.get(LETTERS),
                settings.get(MATCH_HINT), settings.get(DIM_COLLECTED)), worth);
        var remembered = new HashMap<Integer, Optional<MenuItem>>();
        if (settings.get(ITEMS)) {
            for (Card card : board.cards()) {
                if (board.hidden(card.slot())) remembered.put(card.slot(), Optional.of(board.face(card.slot())));
            }
        }
        faces = remembered;
        if (picture == null && settings.get(ITEMS)) {
            picture = overlays.addMenuPictures(owner, (item, menu) -> menu == shown
                    ? faces.getOrDefault(item.slot(), Optional.empty()) : Optional.empty());
        }
        if (overlay == null) {
            overlay = overlays.addMenuSlots(owner, (item, menu) -> active(menu)
                    ? Optional.ofNullable(decorations.get(item.slot())) : Optional.empty());
        }
    }

    private void removePanels() {
        if (hover != null) hover.close();
        if (panel != null) panel.close();
        hover = null;
        panel = null;
    }

    // The registry caches even an empty answer for unchanged contents or an unchanged hovered item.
    private void refreshPanels() {
        removePanels();
        if (board == null) return;
        if (settings.get(PANEL)) {
            panel = panels.add(owner, contents -> contents.menu().filter(this::active).isPresent()
                    ? PairCard.panel(board, settings.get(ADVICE), worth) : Element.EMPTY);
        }
        if (settings.get(HOVER)) {
            hover = panels.addHover(owner, (menu, item, shift) -> active(menu)
                    ? PairHover.panel(board, item.slot(), worth) : Element.EMPTY);
        }
    }

    private void removeOverlay() {
        if (overlay != null) overlay.close();
        if (picture != null) picture.close();
        overlay = null;
        picture = null;
    }

    private void reset() {
        removePanels();
        removeOverlay();
        board = null;
        shown = null;
        faces = Map.of();
        decorations = Map.of();
        powerups.clear();
        announced = null;
        started = false;
        tier.clear();
        clicksLeft.clear();
        knownPairs.clear();
        seenOnce.clear();
        unseen.clear();
        collected.clear();
        matchReady.clear();
        games.clear();
        best.clear();
    }
}
