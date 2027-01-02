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
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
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
import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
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
import java.util.HashMap;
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
    public static final ValueKey<Long> PER_HOUR = ValueKey.of(ID + "_xp_per_hour", Long.class);
    public static final ValueKey<Long> TAMING = ValueKey.of(ID + "_taming", Long.class);
    static final ValueKey<ExpShareView> VIEW = ValueKey.of(ID + "_view", ExpShareView.class);
    static final ValueKey<Boolean> BORROWED = ValueKey.of("mayor.perk.sharing_is_caring.active", Boolean.class);
    static final ValueKey<String> JERRY_MAYOR = ValueKey.of("mayor.jerry_mayor", String.class);
    static final ValueKey<AttributeLevels> ATTR = ValueKey.of("foraging.attr_table", AttributeLevels.class);
    private static final ValueKey<String> NAME = ValueKey.of("pet.name", String.class);
    private static final ValueKey<String> TIER = ValueKey.of("pet.rarity", String.class);
    private static final ValueKey<Long> LEVEL = ValueKey.of("pet.level", Long.class);
    private static final Optional<SlotDecoration> MARK = Optional.of(SlotDecoration.corner("×", TooltipLine.GRAY));
    /** How far the exact XP was from the formula on this profile. */
    private static final String CORRECTION = "correction";
    private static final class History {
        Optional<Boolean> last = Optional.empty();
        final ExpShareMeter meter = new ExpShareMeter();
        /** Whether Diana's pet XP perk ran and the correction used for it, empty until an election was read. */
        Optional<Boolean> buffed = Optional.empty();
        double correction = 1;
        /** Slots and who sat in them, for the running rates. */
        final Map<Integer, String> counted = new HashMap<>();
        /** The pet in each slot, as the last exact reading knew it. */
        final Map<Integer, String> keys = new HashMap<>();
    }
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
    private ValuePublisher<Long> perHour;
    private double correction = 1;
    private boolean corrected;
    private boolean earned;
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
        perHour = context.own(values.publish(PER_HOUR));
        HISTORY.open(context);
        profile();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        context.own(tracker.onReset(this::refresh));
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
        context.own(context.service(ChatPatterns.class).on(context.featureId(), PayoutPatterns.SKILL_UP,
                match -> save(data.risen(match.group("what")))));
        context.on(SkillXpGained.class, this::earn);
        context.scheduler().every(100, () -> {
            if (earned) refresh();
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
                .preview(VIEW, new ExpShareView(List.of(new ExpShareView.Row(preview, State.EARNING, 370,
                        new ExpShareView.Flow(41_300, false, 0, 0, 5_400))), List.of(), false))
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

    /** Diana's own pet XP perk is learned apart, so an election does not spoil what is known. */
    private String correctionKey() {
        return CORRECTION + (buffed() ? ".diana" : "");
    }

    private void correct() {
        corrected = false;
        correction = 1;
        String label = values.get(SkyblockValues.PROFILE_ID).flatMap(id -> tracker.label(correctionKey())).orElse("");
        if (label.isEmpty()) return;
        try {
            double saved = Double.parseDouble(label);
            if (!(saved > 0.1 && saved < 10)) return;
            correction = saved;
            corrected = true;
        } catch (NumberFormatException damaged) {
            // The formula alone is a fair start.
        }
    }

    /** Skill XP goes to the active pet, and from there a share to each earning one. */
    private void earn(SkillXpGained gain) {
        if (current == null || current.rows().isEmpty()) return;
        String active = values.get(NAME).flatMap(ExpShareMeter::skill).orElse(null);
        // Taming adds a hundredth a level. What pet items, attributes and Diana add, the correction learns.
        double boost = 1 + Math.max(0, data.taming()) / 100.0;
        for (var row : current.rows()) {
            var pet = row.pet();
            String key = history.keys.get(pet.slot());
            if (row.state() == State.ACTIVE || !current.missing().isEmpty()) {
                if (key != null) history.meter.taint(key);
            }
            if (row.state() != State.EARNING || active == null) continue;
            var skill = ExpShareMeter.skill(pet.type());
            if (skill.isEmpty()) continue;
            var xp = ExpShareMeter.shared(gain.gained(), gain.skill(), active, skill.get(), row.tenths(), boost);
            if (xp.isEmpty()) continue;
            if (key != null) history.meter.expect(key, xp.getAsDouble());
            String who = pet.type() + pet.tier().map(Enum::name).orElse("");
            String counter = "xp." + pet.slot();
            if (!who.equals(history.counted.put(pet.slot(), who))) tracker.replace(counter, tracker.total(counter));
            tracker.add(counter, xp.getAsDouble() * correction);
            earned = true;
        }
    }

    private boolean buffed() {
        return election.snapshot().filter(term -> term.perks().stream().map(Election.Perk::name)
                .anyMatch(name -> ExpSharePatterns.BUFF.compiled().matcher(name).matches())).isPresent();
    }

    private void look(List<PetInfo> pets) {
        if (pets.isEmpty()) return;
        var ratios = history.meter.look(pets, clock.millis());
        for (double ratio : ratios) {
            correction = corrected ? (correction + ratio) / 2 : ratio;
            corrected = true;
        }
        history.correction = correction;
        if (!ratios.isEmpty() && values.get(SkyblockValues.PROFILE_ID).isPresent()) {
            tracker.setLabel(correctionKey(), Double.toString(correction));
        }
    }

    private ExpShareView.Flow flow(ExpShareView.Row row) {
        String key = history.keys.get(row.pet().slot());
        var gain = key == null ? Optional.<ExpShareMeter.Gain>empty() : history.meter.gain(key);
        long rate = row.state() == State.EARNING && history.counted.containsKey(row.pet().slot())
                ? Math.round(tracker.perHour("xp." + row.pet().slot())) : 0;
        long next = 0;
        var tier = row.pet().tier();
        if (rate > 0 && key != null && tier.isPresent()) {
            var curve = new PetLeveling(row.pet().type(), tier.get());
            var at = history.meter.now(key, correction);
            if (at.isPresent()) {
                var progress = curve.levelAt(at.getAsDouble());
                next = Math.round((progress.xpForNext() - progress.xpInto()) * 3600 / rate);
            }
        }
        return new ExpShareView.Flow(rate, !corrected, gain.map(g -> Math.round(g.gained())).orElse(0L),
                gain.map(g -> g.millis() / 1000).orElse(0L), next);
    }

    private void save(ExpShareReading next) {
        if (data.equals(next)) return;
        data = next;
        earned = false;
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) tracker.setLabel("slots", data.save());
        refresh();
    }

    private boolean read(Menu menu, List<SkyblockItem> items) {
        var slots = ExpShareReading.read(menu, items);
        if (slots.isEmpty()) return false;
        var exact = ExpShareReading.exact(menu, items);
        if (!exact.isEmpty()) {
            look(exact);
            history.keys.clear();
            for (var pet : slots.get()) {
                exact.stream().filter(p -> p.type().equals(pet.type()) && pet.tier().filter(p.tier()::equals).isPresent())
                        .findFirst().ifPresent(p -> history.keys.put(pet.slot(), ExpShareMeter.key(p)));
            }
        }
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
        correct();
        if (election.snapshot().isPresent()) {
            var now = Optional.of(buffed());
            if (history.buffed.isPresent() && !history.buffed.equals(now)) history.meter.rebase(history.correction);
            history.buffed = now;
            history.correction = correction;
        }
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
            perHour.clear();
            current = null;
            return;
        }
        current = ExpShareView.of(data, history.last, ExpShareView.bonus(values.get(ATTR)),
                values.get(NAME).orElse(""), values.get(LEVEL).orElse(0L), values.get(TIER).orElse(""));
        current = current.with(this::flow);
        earned = false;
        if (current.perHour() > 0) perHour.set(current.perHour());
        else perHour.clear();
        view.set(current);
        earning.set(current.rows().stream().filter(r -> r.state() == State.EARNING).count());
        off.set(current.rows().stream().filter(r -> r.state() == State.OFF).count());
        pets.set(data.pets().stream().map(Pet::name).collect(Collectors.joining(", ")));
        current.rows().stream().filter(r -> r.pet().slot() == 30 && current.missing().isEmpty())
                .findFirst().ifPresentOrElse(r -> rate.set(r.tenths() / 10.0), rate::clear);
    }
}
