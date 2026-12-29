package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.VisitorWorldPatterns.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.garden.VisitorBook.Rare;
import io.github.maltenn.skyblockultimate.features.garden.VisitorBook.State;
import java.util.*;

/** Marks waiting Garden visitors and warns about rare rewards. Never blocks a click. */
@RegisterFeature(id = "garden.visitor_world", islands = {"garden"}, ownOnly = true)
public final class VisitorWorld implements Feature {
    public static final Setting<Boolean> LABELS = Setting.toggle("garden.visitor_world.labels", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle("garden.visitor_world.outline", false);
    public static final Setting<Boolean> HIDE_CLICK = Setting.toggle("garden.visitor_world.hide_click", true);
    public static final Setting<Boolean> USE_VALUE = Setting.toggle("garden.visitor_world.use_value", true).more();
    public static final Setting<Boolean> ALERT = Setting.toggle("garden.visitor_world.alert", true);
    public static final Setting<Boolean> REFUSE_TINT = Setting.toggle("garden.visitor_world.refuse_tint", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("garden.visitor_world.panel", true);
    public static final Setting<Boolean> FIRST_OFFER = Setting.toggle("garden.visitor_world.first_offer", true).more();
    public static final Setting<String> REWARDS = Setting.text("garden.visitor_world.rewards",
            String.join(", ", VisitorRewards.defaults()));
    public static final ValueKey<Long> NEW = ValueKey.of("garden.visitors_new", Long.class);
    public static final ValueKey<Long> READY_COUNT = ValueKey.of("garden.visitors_ready", Long.class);
    public static final ValueKey<Long> UNMARKED = ValueKey.of("garden.visitor_unmarked", Long.class);
    public static final ValueKey<String> RARE = ValueKey.of("garden.visitor_rare", String.class);

    private static final Kept<Map<String, Set<String>>> TOLD = new Kept<>(VisitorBook::told);
    private final VisitorBook book = new VisitorBook();
    private final VisitorMarks marks = new VisitorMarks();
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Prices prices;
    private Mobs mobs;
    private PlayerPosition position;
    private WorldShapes.Handle shapes;
    private NameTagText.Handle hider;
    private Set<Integer> clickIds = Set.of();
    private Subscription scanning;
    private ValuePublisher<Long> fresh, readyCount, unmarked;
    private ValuePublisher<String> rare;
    private boolean widgetRead;
    private boolean listed;
    private Optional<Menu> menu = Optional.empty();
    private VisitorOffer current;
    private Element panel = Element.EMPTY;
    private boolean tint;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.VISITORS.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        listed = false;
        book.announced(TOLD.open(context));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> book.announced(TOLD.of(values))));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        mobs = context.service(Mobs.class);
        position = context.service(PlayerPosition.class);
        fresh = context.own(values.publish(NEW));
        readyCount = context.own(values.publish(READY_COUNT));
        unmarked = context.own(values.publish(UNMARKED));
        rare = context.own(values.publish(RARE));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0x55FF55, Tone.SUCCESS);
        shapes.meaning(0xFFAA00, Tone.WARNING);
        shapes.meaning(0xFF5555, Tone.DANGER);
        shapes.meaning(0xFFFF55, Tone.INFO);
        shapes.category(MarkerLook.HELPERS);
        shapes.living();
        var id = context.featureId();
        hider = context.own(context.service(NameTagText.class).add(id, tag -> clickIds.contains(tag.entityId())
                ? Optional.of(NameTagText.Edit.hide()) : Optional.empty()));
        context.own(context.service(MenuPanels.class).add(id,
                contents -> contents.menu().equals(menu) ? panel : Element.EMPTY));
        context.own(context.service(SlotOverlays.class).addIcons(id, (name, lore, open) ->
                tint && menu.filter(open::equals).isPresent() && REFUSE.compiled().matcher(name).matches()
                        ? Optional.of(SlotDecoration.highlight(0x60FF5555)) : Optional.empty()));
        context.own((Subscription) () -> {
            stop();
            marks.forget();
            book.clear();
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(id, VISITOR_ARRIVED, match -> {
            String name = GardenTab.name(match.group("name"));
            if (!name.isEmpty()) book.arrived(name);
            refresh();
        }));
        context.own(chat.on(id, VISITOR_PARTIAL, match -> {
            book.partial();
            refresh();
        }));
        context.own(chat.on(id, BARN_SKIN, match -> {
            marks.forget();
            draw();
        }));
        context.own(values.observe(Visitors.NAMES, this::waiting));
        context.on(MenuChanged.class, event -> open(event.menu()));
        context.on(PricesUpdated.class, event -> rematch());
        context.on(MobsUpdated.class, event -> {
            if (widgetRead && near()) marks.learn(book.names(), mobs.nameTags());
            draw();
        });
        // No MobsUpdated events are guaranteed while our scan is released.
        context.scheduler().every(10, () -> {
            if (needed() != (scanning != null)) draw();
        });
        for (var toggle : List.of(LABELS, OUTLINE, HIDE_CLICK, ALERT, REFUSE_TINT, PANEL, FIRST_OFFER)) {
            context.own(settings.onChange(toggle, ignored -> refresh()));
        }
        context.own(settings.onChange(REWARDS, ignored -> rematch()));
        context.own(settings.onChange(USE_VALUE, ignored -> rematch()));
        context.own(settings.onChange(VisitorValue.RARE_MIN, ignored -> rematch()));
        waiting(values.get(Visitors.NAMES));
        open(context.service(SkyblockState.class).menu());
    }

    private void waiting(Optional<String> names) {
        widgetRead = names.isPresent();
        var next = Arrays.stream(names.orElse("").split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList();
        if (current != null && book.names().contains(current.name()) && !next.contains(current.name())) {
            current = null;
        }
        if (widgetRead && !listed) {
            listed = true;
            book.onlyStill(next);
        }
        book.waiting(next);
        refresh();
    }

    private void open(Optional<Menu> next) {
        boolean before = current != null;
        menu = next;
        current = next.flatMap(m -> VisitorOffer.read(m, String.join(", ", book.names()))).orElse(null);
        if (current != null) {
            boolean ready = false, missing = false;
            OptionalInt accepted = OptionalInt.empty();
            var button = VisitorOffer.ACCEPT.compiled().matcher("");
            var count = OFFERS_ACCEPTED.compiled().matcher("");
            var give = READY.compiled().matcher("");
            var shortfall = MISSING_ALL.compiled().matcher("");
            for (var item : next.orElseThrow().items()) {
                boolean accept = button.reset(item.name()).matches();
                for (String raw : item.lore()) {
                    String line = raw.strip();
                    if (count.reset(line).matches()) accepted = OptionalInt.of(Integer.parseInt(count.group("count").replace(",", "")));
                    if (accept) {
                        ready |= give.reset(line).matches();
                        missing |= shortfall.reset(line).matches();
                    }
                }
            }
            String name = current.name();
            book.entry(name).offer = current;
            announce(name, book.offer(name, ready, missing, accepted, rares(current)));
        }
        // Any other menu changes nothing here.
        if (before || current != null) refresh();
    }

    private List<Rare> rares(VisitorOffer offer) {
        return rares(offer, settings, prices, values);
    }

    /** The visitor's own icon says that no offer of theirs was accepted yet. */
    static boolean firstVisit(Optional<Menu> menu) {
        var count = OFFERS_ACCEPTED.compiled().matcher("");
        for (var item : menu.map(Menu::items).orElse(List.of())) {
            for (String line : item.lore()) {
                if (count.reset(line.strip()).matches()) return count.group("count").equals("0");
            }
        }
        return false;
    }

    /** Rewards on the player's list, or worth as much as the player calls rare. */
    static List<Rare> rares(VisitorOffer offer, Settings settings, Prices prices, Values values) {
        var wanted = VisitorRewards.parse(settings.get(REWARDS));
        var quote = VisitorQuote.price(offer, prices, false, Optional.empty(), VisitorQuote.Fees.of(values));
        var result = new LinkedHashMap<String, Rare>();
        // The quote appends currency after the actual items.
        for (var line : quote.rewards().subList(0, offer.rewards().size())) {
            String item = line.item().name();
            boolean listed = VisitorRewards.match(item, wanted).isPresent();
            if (listed || settings.get(USE_VALUE) && line.rare(settings.get(VisitorValue.RARE_MIN))) {
                result.put(item, new Rare(item, listed ? "list" : "value", line.value()));
            }
        }
        return List.copyOf(result.values());
    }

    private void rematch() {
        for (var offer : book.offers()) {
            if (book.names().contains(offer.name()) || offer.equals(current)) {
                announce(offer.name(), book.rewards(offer.name(), rares(offer)));
            }
        }
        refresh();
    }

    private void announce(String name, List<Rare> found) {
        for (Rare reward : found) {
            triggers.fire(Id.of("garden.visitor_rare_found"), Map.of("name", name, "item", reward.item(),
                    "reason", reward.reason(), "value", reward.value().orElse(-1)));
            if (settings.get(ALERT)) {
                alerts.notice("minecraft:emerald", "Rare reward · " + reward.item() + " · " + name, 2);
                alerts.sound(Alerts.Sound.PING);
            }
        }
    }

    private void refresh() {
        long newCount = 0, ready = 0;
        var summary = new StringJoiner("; ");
        for (String name : book.names()) {
            var entry = book.entry(name);
            if (entry.state == State.NEW) newCount++;
            if (entry.state == State.READY) ready++;
            for (Rare reward : entry.rares) summary.add(name + ": " + reward.item());
        }
        fresh.set(newCount);
        readyCount.set(ready);
        if (summary.length() == 0) rare.clear();
        else rare.set(summary.toString());
        panel = Element.EMPTY;
        tint = false;
        if (current != null) {
            var entry = book.entry(current.name());
            tint = settings.get(REFUSE_TINT) && !entry.rares.isEmpty();
            if (settings.get(PANEL)) panel = card(entry);
        }
        draw();
    }

    private Element card(VisitorBook.Entry entry) {
        List<Element> rows = new ArrayList<>();
        for (Rare reward : entry.rares) {
            rows.add(Ui.line(reward.item()));
        }
        boolean rare = !rows.isEmpty();
        if (entry.firstOffer && settings.get(FIRST_OFFER)) rows.add(rare ? Ui.hint("New to you") : Ui.line("New to you"));
        return rare ? Ui.card(Ui.header("Do not refuse"), rows) : Ui.card(rows.toArray(Element[]::new));
    }

    private boolean near() {
        return position.feet().or(mobs::player).filter(p -> p.distanceTo(VisitorMarks.BARN.center()) <= 64).isPresent();
    }

    private boolean needed() {
        return !book.names().isEmpty() && near();
    }

    private void stop() {
        if (scanning != null) scanning.close();
        scanning = null;
    }

    private void draw() {
        if (!needed()) stop();
        else if (scanning == null) scanning = mobs.need();
        List<VisitorMarks.Mark> visible = scanning == null ? List.of()
                : marks.scan(book.names(), mobs.nearby(), mobs.nameTags());
        unmarked.set((long) book.names().size() - visible.size());
        if (visible.isEmpty()) {
            shapes.set(List.of());
            if (!clickIds.isEmpty()) {
                clickIds = Set.of();
                hider.refresh();
            }
            return;
        }
        boolean hide = settings.get(HIDE_CLICK);
        boolean outline = settings.get(OUTLINE);
        boolean labels = settings.get(LABELS);
        boolean first = settings.get(FIRST_OFFER);
        List<Shape> output = new ArrayList<>();
        List<Shape.Label> words = new ArrayList<>();
        Set<Integer> hidden = new HashSet<>();
        for (var mark : visible) {
            var entry = book.entry(mark.name());
            int color = entry.state.color;
            if (hide) hidden.addAll(mark.clickTags());
            if (outline) mark.body().ifPresent(box ->
                    output.add(new Shape.Outline(box.grow(.1), color, false, false)));
            if (!labels) {
                if (outline) words.add(new Shape.Label(mark.top(), entry.state.label, color, false, false));
                continue;
            }
            output.add(new Shape.Label(mark.top(), entry.state.label, color, false, false));
            double y = .5;
            for (Rare reward : entry.rares) {
                output.add(new Shape.Label(mark.top().add(0, y, 0), reward.item(),
                        0xffff5555, false, false));
                y += .25;
            }
            if (entry.firstOffer && first) {
                output.add(new Shape.Label(mark.top().add(0, y, 0), "New to you", 0xff55ffff, false, false));
            }
        }
        shapes.set(output, words);
        if (!hidden.equals(clickIds)) {
            clickIds = Set.copyOf(hidden);
            hider.refresh();
        }
    }
}
