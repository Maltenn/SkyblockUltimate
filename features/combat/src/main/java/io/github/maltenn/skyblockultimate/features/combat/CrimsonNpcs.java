package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.combat.NpcAskBook.Status;
import java.time.InstantSource;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RegisterFeature(id = "combat.crimson_npcs")
public final class CrimsonNpcs implements Feature {
    private static final String ID = "combat.crimson_npcs";
    private static final String LABEL = "errands";
    private static final long HELP_MILLIS = 600_000;
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".line", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Boolean> PABLO = Setting.toggle(ID + ".pablo", true);
    public static final Setting<Boolean> SIRIH = Setting.toggle(ID + ".sirih", true);
    public static final Setting<Boolean> AVORIUS = Setting.toggle(ID + ".avorius", true);
    public static final Setting<Boolean> COUNT_SACKS = Setting.toggle(ID + ".count_sacks", true).more();
    public static final Setting<Boolean> SHOW_COST = Setting.toggle(ID + ".cost", true);
    public static final Setting<Boolean> EVERYWHERE = Setting.toggle(ID + ".everywhere", false).more();
    public static final Setting<Long> FORGET_HOURS = Setting.wholeNumber(ID + ".forget_hours", 24, 1, 72).more();

    public static final ValueKey<Long> OPEN = ValueKey.of(ID + "_open", Long.class);
    public static final ValueKey<String> NPC = ValueKey.of(ID + "_npc", String.class);
    public static final ValueKey<String> ITEM = ValueKey.of(ID + "_item", String.class);
    public static final ValueKey<String> ITEM_ID = ValueKey.of(ID + "_item_id", String.class);
    public static final ValueKey<Long> HELD = ValueKey.of(ID + "_held", Long.class);
    public static final ValueKey<Long> SACKS = ValueKey.of(ID + "_sacks", Long.class);
    public static final ValueKey<String> PHASE = ValueKey.of(ID + "_phase", String.class);
    public static final ValueKey<Double> COST = ValueKey.of(ID + "_cost", Double.class);
    public static final ValueKey<String> LIST = ValueKey.of(ID + "_list", String.class);
    static final ValueKey<NpcAskCard> CARD = ValueKey.of(ID + "_card", NpcAskCard.class);

    private ValuePublisher<Long> open;
    private ValuePublisher<String> npc;
    private ValuePublisher<String> item;
    private ValuePublisher<String> itemId;
    private ValuePublisher<Long> held;
    private ValuePublisher<Long> sacks;
    private ValuePublisher<String> phase;
    private ValuePublisher<Double> cost;
    private ValuePublisher<String> list;
    private ValuePublisher<NpcAskCard> card;
    private Settings settings;
    private Values values;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private HelpOffers.Handle help;
    private Tracker tracker;
    private InstantSource clock;
    private InventorySnapshot inventory;
    private NpcAskBook book;
    private List<Status> rows = List.of();
    private final Map<NpcAsk, Long> lastLine = new EnumMap<>(NpcAsk.class);

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        help = context.own(context.service(HelpOffers.class).open(context.featureId()));
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        open = context.own(values.publish(OPEN));
        npc = context.own(values.publish(NPC));
        item = context.own(values.publish(ITEM));
        itemId = context.own(values.publish(ITEM_ID));
        held = context.own(values.publish(HELD));
        sacks = context.own(values.publish(SACKS));
        phase = context.own(values.publish(PHASE));
        cost = context.own(values.publish(COST));
        list = context.own(values.publish(LIST));
        card = context.own(values.publish(CARD));
        reload();
        context.on(ProfileChanged.class, ignored -> reload());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            reload();
            // The faction came before the id and the tab list does not repeat itself.
            if (id.isPresent()) context.service(SkyblockState.class).tabList().widgets().forEach(this::tab);
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> showCard()));
        context.on(TabWidgetChanged.class, event -> event.widget().ifPresent(this::tab));
        context.service(SkyblockState.class).tabList().widgets().forEach(this::tab);
        context.on(InventorySnapshot.class, next -> {
            inventory = next;
            if (!book.empty() && NpcAskBook.moved(rows, next)) refresh();
        });
        context.on(ItemLost.class, this::lost);
        context.on(PricesUpdated.class, ignored -> {
            if (book.empty()) return;
            if (book.resolve(prices)) save();
            refresh();
        });
        context.own(values.observe(SackStock.STOCK, ignored -> {
            if (!book.empty() && settings.get(COUNT_SACKS)) refresh();
        }));
        for (var setting : List.of(HUD, LINE, SOUND, PABLO, SIRIH, AVORIUS, COUNT_SACKS, SHOW_COST, EVERYWHERE,
                FORGET_HOURS)) {
            context.own(settings.onChange(setting, ignored -> applySettings()));
        }
        context.own(() -> {
            if (knownProfile() && !settings.get(Setting.toggle(ID + ".enabled", true))) tracker.removeLabel(LABEL);
        });
        context.scheduler().every(1200, () -> {
            if (!book.empty() && book.expire(clock.millis(), settings.get(FORGET_HOURS))) {
                save();
                refresh();
            }
        });

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), CrimsonNpcPatterns.PABLO,
                m -> hear(NpcAsk.PABLO, m.group("flower"), m.text().contains("✆"))));
        context.own(chat.on(context.featureId(), CrimsonNpcPatterns.SIRIH,
                m -> hear(NpcAsk.SIRIH, "", m.text().contains("✆"))));
        context.own(chat.on(context.featureId(), CrimsonNpcPatterns.AVORIUS, m -> hear(NpcAsk.AVORIUS, "", false)));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Crimson errands")
                .placement(Placement.below(Id.of("combat.crimson_minibosses"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(NpcAskCard::render).orElse(Element.EMPTY))
                .preview(CARD, NpcAskCard.preview()).build()));
    }

    private boolean isle() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("crimson_isle"::equals).isPresent();
    }

    private boolean knownProfile() {
        // The tracker still points at the previous profile between the name and UUID lines.
        return values.get(SkyblockValues.PROFILE_ID).isPresent();
    }

    private void reload() {
        inventory = new InventorySnapshot(Map.of());
        rows = List.of();
        lastLine.clear();
        book = knownProfile() ? NpcAskBook.decode(tracker.label(LABEL).orElse("")) : new NpcAskBook();
        book.resolve(prices);
        applySettings();
    }

    private void save() {
        if (!knownProfile()) return;
        String text = book.encode();
        if (text.isEmpty()) tracker.removeLabel(LABEL);
        else tracker.setLabel(LABEL, text);
    }

    private boolean enabled(NpcAsk who) {
        return settings.get(switch (who) {
            case PABLO -> PABLO;
            case SIRIH -> SIRIH;
            case AVORIUS -> AVORIUS;
        });
    }

    private void applySettings() {
        for (NpcAsk who : NpcAsk.values()) {
            if (!enabled(who)) book.remove(who);
        }
        book.expire(clock.millis(), settings.get(FORGET_HOURS));
        save();
        refresh();
    }

    private void tab(TabWidget widget) {
        var match = LineMatcher.once(CrimsonNpcPatterns.FACTION, widget.header());
        if (match != null && book.faction(match.group("faction").toLowerCase(Locale.ROOT))) save();
    }

    private void hear(NpcAsk who, String flower, boolean phone) {
        if (!enabled(who) || !book.accepts(who, isle())) return;
        long now = clock.millis();
        boolean opened = book.ask(who, flower, now);
        if (opened) {
            lastLine.remove(who);
            book.resolve(prices);
            save();
        }
        refresh();
        var row = rows.stream().filter(r -> r.ask().npc() == who).findFirst().orElseThrow();
        if (opened) triggers.fire(Id.of("combat.crimson_npc_asked"), Map.of("npc", who.key(),
                "item", row.ask().itemName(), "phone", phone, "held", row.held(),
                "sacks", row.sacks().map(SackStock.Entry::amount).orElse(-1L)));
        if (row.held() > 0 || !settings.get(LINE) || now - lastLine.getOrDefault(who, now - 60_000) < 60_000) return;
        lastLine.put(who, now);
        var fetch = fetch(row);
        // The offer of an earlier call was read or missed: this one gets its own button.
        if (fetch.isPresent()) help.clear();
        if (fetch.isEmpty() || !help.set(fetch.get(), NpcAskCard.line(row), HELP_MILLIS)) alerts.line(NpcAskCard.line(row), 5);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private static Optional<HelpOffers.Errand> fetch(Status row) {
        if (!row.phase().equals("in_sacks")) return Optional.empty();
        return row.ask().itemId().or(() -> row.sacks().flatMap(SackStock.Entry::itemId))
                .map(id -> new HelpOffers.Fetch(id, 1));
    }

    private void lost(ItemLost loss) {
        if (book.empty() || !isle()) return;
        var closed = book.given(loss);
        if (closed.isEmpty()) return;
        save();
        refresh();
        for (var ask : closed) fire("given", ask);
    }

    private void fire(String event, NpcAskBook.Ask ask) {
        triggers.fire(Id.of("combat.crimson_npc_" + event), Map.of("npc", ask.npc().key(), "item", ask.itemName()));
    }

    private void refresh() {
        var previous = rows;
        rows = book.status(inventory, settings.get(COUNT_SACKS) ? values.get(SackStock.STOCK) : Optional.empty(),
                prices, settings.get(SHOW_COST));
        rows.stream().flatMap(row -> fetch(row).stream()).findFirst()
                .ifPresentOrElse(errand -> help.set(errand, "", HELP_MILLIS), help::clear);
        showCard();
        var top = rows.stream().findFirst();
        update(OPEN, open, top.map(r -> (long) rows.size()));
        update(NPC, npc, top.map(r -> r.ask().npc().key()));
        update(ITEM, item, top.map(r -> r.ask().itemName()));
        update(ITEM_ID, itemId, top.flatMap(r -> r.ask().itemId()));
        update(HELD, held, top.map(Status::held));
        update(SACKS, sacks, top.flatMap(Status::sacks).map(SackStock.Entry::amount));
        update(PHASE, phase, top.map(Status::phase));
        update(COST, cost, top.flatMap(Status::cost));
        update(LIST, list, top.map(first -> rows.stream().map(r -> r.ask().npc().display + ": " + r.ask().itemName())
                .collect(Collectors.joining(", "))));
        for (var row : rows) {
            if (row.held() > 0 && previous.stream().anyMatch(old -> old.held() == 0
                    && old.ask().npc() == row.ask().npc() && old.ask().itemName().equals(row.ask().itemName()))) {
                fire("ready", row.ask());
            }
        }
    }

    private void showCard() {
        boolean visible = !rows.isEmpty() && settings.get(HUD) && (isle() || settings.get(EVERYWHERE));
        update(CARD, card, visible ? Optional.of(new NpcAskCard(rows)) : Optional.empty());
    }

    private <T> void update(ValueKey<T> key, ValuePublisher<T> publisher, Optional<T> next) {
        if (!values.get(key).equals(next)) next.ifPresentOrElse(publisher::set, publisher::clear);
    }
}
