package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.ExpShareReading.Pet;
import io.github.maltenn.skyblockultimate.features.items.ExpShareView.State;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.exp_share")
public final class ExpShare implements Feature {
    private static final String ID = "items.exp_share";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> MARKS = Setting.toggle(ID + ".marks", true);
    public static final Setting<Boolean> CHAT = Setting.toggle(ID + ".chat", true);
    public static final ValueKey<Long> EARNING = ValueKey.of(ID + "_earning", Long.class);
    public static final ValueKey<Long> OFF = ValueKey.of(ID + "_off", Long.class);
    public static final ValueKey<String> PETS = ValueKey.of(ID + "_pets", String.class);
    public static final ValueKey<Double> RATE = ValueKey.of(ID + "_rate", Double.class);
    public static final ValueKey<Boolean> DIANA = ValueKey.of(ID + "_diana", Boolean.class);
    public static final ValueKey<Long> TAMING = ValueKey.of(ID + "_taming", Long.class);
    static final ValueKey<ExpShareView> VIEW = ValueKey.of(ID + "_view", ExpShareView.class);
    static final ValueKey<Boolean> BORROWED = ValueKey.of("mayor.perk.sharing_is_caring.active", Boolean.class);
    static final ValueKey<String> JERRY_MAYOR = ValueKey.of("mayor.jerry_mayor", String.class);
    static final ValueKey<AttributeLevels> ATTR = ValueKey.of("foraging.attr_table", AttributeLevels.class);
    private static final ValueKey<String> NAME = ValueKey.of("pet.name", String.class);
    private static final ValueKey<String> TIER = ValueKey.of("pet.rarity", String.class);
    private static final ValueKey<Long> LEVEL = ValueKey.of("pet.level", Long.class);
    private static final Optional<SlotDecoration> MARK = Optional.of(SlotDecoration.corner("×", TooltipLine.GRAY));
    private static final class History { Optional<Boolean> last = Optional.empty(); }
    private static final Kept<History> HISTORY = new Kept<>(History::new);
    private History history;
    private boolean baseline;
    private Values values;
    private Settings settings;
    private Election election;
    private Tracker tracker;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> earning;
    private ValuePublisher<Long> off;
    private ValuePublisher<String> pets;
    private ValuePublisher<Double> rate;
    private ValuePublisher<Boolean> diana;
    private ValuePublisher<Long> taming;
    private ValuePublisher<ExpShareView> view;
    private ExpShareReading data;
    private ExpShareView current;
    private MenuContents lastPanel;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        election = context.service(Election.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        earning = context.own(values.publish(EARNING));
        off = context.own(values.publish(OFF));
        pets = context.own(values.publish(PETS));
        rate = context.own(values.publish(RATE));
        diana = context.own(values.publish(DIANA));
        taming = context.own(values.publish(TAMING));
        view = context.own(values.publish(VIEW));
        HISTORY.open(context);
        profile();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        for (var key : List.of(NAME, TIER, LEVEL, ATTR)) {
            context.own(values.observe(key.id(), ignored -> refresh()));
        }
        context.own(values.observe(BORROWED, ignored -> perk()));
        context.own(values.observe(JERRY_MAYOR, ignored -> perk()));
        context.on(ElectionUpdated.class, ignored -> perk());
        context.on(MenuChanged.class, event -> {
            lastPanel = null;
            event.menu().ifPresent(menu -> {
                if (menu.type().equals("exp_sharing")) read(menu, List.of());
                else save(data.learn(menu));
            });
        });
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) -> {
            if (item.slot() < 31 || item.slot() > 32 || !menu.type().equals("exp_sharing")
                    || !settings.get(MARKS) || !history.last.equals(Optional.of(false))) return Optional.empty();
            return ExpSharePatterns.PET.compiled().matcher(item.name()).matches() ? MARK : Optional.empty();
        }));
        var preview = new Pet(30, "Giraffe", "GIRAFFE", Optional.empty(), 75, "PET_ITEM_EXP_SHARE", "Foraging");
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("hud.items.exp_share")
                .placement(Placement.below(Id.of("everyday.pet"), 4)).hiddenByDefault().activity(PETS)
                .content(reader -> reader.get(VIEW).map(v -> v.card(false, reader.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(VIEW, new ExpShareView(List.of(new ExpShareView.Row(preview, State.EARNING, 370)), List.of(), false))
                .build()));
    }

    private void profile() {
        lastPanel = null;
        history = HISTORY.of(values);
        baseline = true;
        data = values.get(SkyblockValues.PROFILE_ID).flatMap(id -> tracker.label("slots"))
                .map(ExpShareReading::load).orElse(ExpShareReading.NEW);
        perk();
    }

    private void save(ExpShareReading next) {
        if (data.equals(next)) return;
        data = next;
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) tracker.setLabel("slots", data.save());
        refresh();
    }

    private boolean read(Menu menu, List<SkyblockItem> items) {
        var slots = ExpShareReading.read(menu, items);
        if (slots.isEmpty()) return false;
        save(new ExpShareReading(slots.get(), clock.instant().toEpochMilli(), data.taming(), data.kuudra()));
        return true;
    }

    private Element panel(MenuContents contents) {
        Menu menu = contents.menu().orElse(null);
        if (menu == null || !menu.type().equals("exp_sharing")) return Element.EMPTY;
        if (!contents.equals(lastPanel)) {
            if (!read(menu, contents.items())) {
                return settings.get(PANEL) && menu.item(30).isPresent() && menu.item(31).isPresent()
                        && menu.item(32).isPresent() ? Ui.card(Ui.value("A pet here cannot be read"))
                        : Element.EMPTY;
            }
            lastPanel = contents;
        }
        return settings.get(PANEL) ? current.card(true, true) : Element.EMPTY;
    }

    private static boolean sharing(Election.Perk perk) {
        return ExpSharePatterns.PERK.compiled().matcher(perk.name()).matches();
    }

    /** Empty while Jerry borrows perks from a mayor nobody has read in the calendar yet. */
    private Optional<Boolean> elected(Election.Snapshot term) {
        if (term.perks().stream().anyMatch(ExpShare::sharing)
                || term.minister().map(m -> sharing(m.perk())).orElse(false)) return Optional.of(true);
        if (!term.name().equalsIgnoreCase("Jerry")) return Optional.of(false);
        return values.get(JERRY_MAYOR).filter(name -> !name.isEmpty()).map("Diana"::equalsIgnoreCase);
    }

    private void perk() {
        Optional<Boolean> next = values.get(BORROWED).filter(Boolean::booleanValue).or(() ->
                election.snapshot().flatMap(this::elected));
        boolean changed = !baseline && next.isPresent() && history.last.isPresent() && !history.last.equals(next);
        history.last = next;
        baseline = next.isEmpty();
        next.ifPresentOrElse(diana::set, diana::clear);
        refresh();
        if (!changed) return;
        String names = data.pets().stream().filter(p -> p.slot() > 30).map(Pet::name).collect(Collectors.joining(" and "));
        if (names.isEmpty()) return;
        boolean active = next.orElseThrow();
        triggers.fire(Id.of(ID + "_changed"), Map.of("active", active, "pets", names));
        if (settings.get(CHAT)) alerts.chat("Sharing is Caring " + (active ? "started: " : "ended: ")
                + names + (active ? " started sharing." : " stopped sharing."));
    }

    private void refresh() {
        if (data.taming() >= 0) taming.set((long) data.taming());
        else taming.clear();
        if (data.readAt() < 0) {
            earning.clear();
            off.clear();
            pets.clear();
            rate.clear();
            view.clear();
            return;
        }
        current = ExpShareView.of(data, history.last, ExpShareView.bonus(values.get(ATTR)),
                values.get(NAME).orElse(""), values.get(LEVEL).orElse(0L), values.get(TIER).orElse(""));
        view.set(current);
        earning.set(current.rows().stream().filter(r -> r.state() == State.EARNING).count());
        off.set(current.rows().stream().filter(r -> r.state() == State.OFF).count());
        pets.set(data.pets().stream().map(Pet::name).collect(Collectors.joining(", ")));
        current.rows().stream().filter(r -> r.pet().slot() == 30 && current.missing().isEmpty())
                .findFirst().ifPresentOrElse(r -> rate.set(r.tenths() / 10.0), rate::clear);
    }
}
