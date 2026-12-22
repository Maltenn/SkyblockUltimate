package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.command.CompletionSource;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.SetBook.Kind;
import io.github.maltenn.skyblockultimate.features.items.SetBook.SetInfo;
import io.github.maltenn.skyblockultimate.features.items.SetBook.State;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.loadouts")
public final class Loadouts implements Feature, CompletionSource {
    private static final String ID = "items.loadouts";
    private static final int EQUIPPED_TINT = 0x6035CF76;
    public static final Setting<Boolean> NUMBERS = Setting.toggle(ID + ".numbers", true);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle(ID + ".highlight_equipped", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Long> PANEL_ROWS = Setting.wholeNumber(ID + ".panel_rows", 12, 4, 27);
    public static final Setting<Boolean> COMPLETE = Setting.toggle(ID + ".complete", true);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> FAV_ARMOR = Setting.text(ID + ".favourites.armor", "");
    public static final Setting<String> FAV_EQUIPMENT = Setting.text(ID + ".favourites.equipment", "");
    public static final Setting<String> FAV_LOADOUTS = Setting.text(ID + ".favourites.loadouts", "");

    public static final ValueKey<Long> WARDROBE_SLOT = ValueKey.of("wardrobe.slot", Long.class);
    public static final ValueKey<String> WARDROBE_LABEL = ValueKey.of("wardrobe.label", String.class);
    public static final ValueKey<Long> WARDROBE_PAGE = ValueKey.of("wardrobe.page", Long.class);
    public static final ValueKey<Long> WARDROBE_KNOWN = ValueKey.of("wardrobe.known", Long.class);
    public static final ValueKey<Long> EQUIPMENT_SLOT = ValueKey.of("equipment_set.slot", Long.class);
    public static final ValueKey<String> EQUIPMENT_LABEL = ValueKey.of("equipment_set.label", String.class);
    public static final ValueKey<Long> LOADOUT_SLOT = ValueKey.of("loadout.slot", Long.class);
    public static final ValueKey<String> LOADOUT_LABEL = ValueKey.of("loadout.label", String.class);
    public static final ValueKey<String> LOADOUT_PET = ValueKey.of("loadout.pet", String.class);
    public static final ValueKey<Long> LOADOUT_KNOWN = ValueKey.of("loadout.known", Long.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of(ID + "_show", Boolean.class);

    private ValuePublisher<Long> armorSlot, armorPage, armorKnown, equipmentSlot, loadoutSlot, loadoutKnown;
    private ValuePublisher<String> armorLabel, equipmentLabel, loadoutLabel, loadoutPet;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private String profile;
    private SetBook book = new SetBook();
    private final EnumSet<Kind> observed = EnumSet.noneOf(Kind.class);

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        armorSlot = context.own(values.publish(WARDROBE_SLOT));
        armorLabel = context.own(values.publish(WARDROBE_LABEL));
        armorPage = context.own(values.publish(WARDROBE_PAGE));
        armorKnown = context.own(values.publish(WARDROBE_KNOWN));
        equipmentSlot = context.own(values.publish(EQUIPMENT_SLOT));
        equipmentLabel = context.own(values.publish(EQUIPMENT_LABEL));
        loadoutSlot = context.own(values.publish(LOADOUT_SLOT));
        loadoutLabel = context.own(values.publish(LOADOUT_LABEL));
        loadoutPet = context.own(values.publish(LOADOUT_PET));
        loadoutKnown = context.own(values.publish(LOADOUT_KNOWN));
        var show = context.own(values.publish(SHOW));
        show.set(settings.get(HUD));
        context.own(settings.onChange(HUD, show::set));
        context.own(settings.onChange(FAV_ARMOR, input -> book.favourites(ARMOR, input)));
        context.own(settings.onChange(FAV_EQUIPMENT, input -> book.favourites(EQUIPMENT, input)));
        context.own(settings.onChange(FAV_LOADOUTS, input -> book.favourites(LOADOUTS, input)));
        context.own(this::save);
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) {
                save();
                profile = null;
                observed.clear();
                book = new SetBook();
                favourites();
                publish();
            }
        });
        favourites();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), this::decorate));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Loadout")
                .placement(Placement.below(Id.of("items.sack_changes"), 4))
                .show(Show.WHEN_ACTIVE).activity(WARDROBE_SLOT, LOADOUT_SLOT).content(Loadouts::content)
                .preview(WARDROBE_SLOT, 3L).preview(WARDROBE_LABEL, "Necron")
                .preview(LOADOUT_SLOT, 7L).preview(LOADOUT_PET, "Golden Dragon").build()));
        CommandCompletions commands;
        try {
            commands = context.service(CommandCompletions.class);
        } catch (IllegalStateException missing) {
            return;
        }
        context.own(commands.register("wardrobe", this));
        context.own(commands.register("wd", this));
    }

    private void favourites() {
        book.favourites(ARMOR, settings.get(FAV_ARMOR));
        book.favourites(EQUIPMENT, settings.get(FAV_EQUIPMENT));
        book.favourites(LOADOUTS, settings.get(FAV_LOADOUTS));
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        SetBook stored = SetBook.load(tracker.label("sets").orElse(""));
        if (profile == null) stored.merge(book);
        else observed.clear();
        profile = id;
        book = stored;
        favourites();
        if (!observed.isEmpty()) save();
        publish();
    }

    private void save() {
        if (profile != null) tracker.setLabel("sets", book.save());
    }

    static Kind kind(Menu menu) {
        return switch (menu.type()) {
            case "wardrobe" -> ARMOR;
            case "equipment_and_stats" -> ItemPatterns.EQUIPMENT_SETS.compiled().matcher(menu.title()).matches() ? EQUIPMENT : null;
            case "loadouts" -> LOADOUTS;
            default -> null;
        };
    }

    private void read(Menu menu) {
        Kind kind = kind(menu);
        if (kind == null || menu.items().isEmpty()) return;
        var change = book.read(kind, menu);
        if (book.known(kind).isEmpty()) return;
        if (book.modified()) {
            save();
            publish();
        }
        if (observed.add(kind) || !change.changed()) return;
        int to = change.nowEquipped().orElseThrow();
        Map<String, Object> fields = new HashMap<>();
        fields.put("from", (long) change.previousEquipped().orElse(-1));
        fields.put("to", (long) to);
        fields.put("label", book.known(kind).get(to).label());
        if (kind == LOADOUTS) fields.put("pet", book.pet(to).orElse(""));
        triggers.fire(Id.of(switch (kind) {
            case ARMOR -> "wardrobe.changed";
            case EQUIPMENT -> "equipment_set.changed";
            case LOADOUTS -> "loadout.changed";
        }), fields);
    }

    private void publish() {
        var armor = publishSet(ARMOR, armorSlot, armorLabel);
        armor.map(i -> (long) i.page()).ifPresentOrElse(armorPage::set, armorPage::clear);
        publishSet(EQUIPMENT, equipmentSlot, equipmentLabel);
        var loadout = publishSet(LOADOUTS, loadoutSlot, loadoutLabel);
        loadout.flatMap(i -> book.pet(i.number())).ifPresentOrElse(loadoutPet::set, loadoutPet::clear);
        count(ARMOR, armorKnown);
        count(LOADOUTS, loadoutKnown);
    }

    private Optional<SetInfo> publishSet(Kind kind, ValuePublisher<Long> slot, ValuePublisher<String> label) {
        var info = Optional.ofNullable(book.known(kind).get(book.equipped(kind).orElse(-1)));
        info.map(i -> (long) i.number()).ifPresentOrElse(slot::set, slot::clear);
        info.map(SetInfo::label).filter(s -> !s.isBlank()).ifPresentOrElse(label::set, label::clear);
        return info;
    }

    private void count(Kind kind, ValuePublisher<Long> publisher) {
        var entries = book.known(kind).values();
        if (entries.isEmpty()) publisher.clear();
        else publisher.set(entries.stream().filter(i -> i.state() != State.LOCKED).count());
    }

    Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        Kind kind = kind(menu);
        if (kind == null) return Optional.empty();
        var info = SetBook.parse(kind, menu, item, SetBook.page(menu));
        if (info == null || info.state() == State.LOCKED || info.state() == State.UNUSED) return Optional.empty();
        boolean highlight = info.state() == State.EQUIPPED && settings.get(HIGHLIGHT);
        if (!settings.get(NUMBERS)) {
            return highlight ? Optional.of(SlotDecoration.highlight(EQUIPPED_TINT)) : Optional.empty();
        }
        return Optional.of(new SlotDecoration(Optional.of(Integer.toString(info.number())),
                book.favourite(kind, info.number()) ? SlotText.GOLD : SlotText.WHITE,
                highlight ? OptionalInt.of(EQUIPPED_TINT) : OptionalInt.empty()));
    }

    private static String label(SetInfo info) {
        if (!info.label().isEmpty()) return info.label();
        return switch (info.state()) {
            case EMPTY -> "Empty";
            case LOCKED -> "Locked";
            case UNUSED -> "Unused";
            case READY -> "Ready";
            case EQUIPPED -> "Equipped";
        };
    }

    Element panel(MenuContents contents) {
        Menu menu = contents.menu().orElse(null);
        if (menu == null || !settings.get(PANEL)) return Element.EMPTY;
        Kind kind = kind(menu);
        if (kind == null || book.known(kind).isEmpty()) return Element.EMPTY;
        if (kind != LOADOUTS && settings.get(Wardrobe.ENABLED)) return Element.EMPTY;
        int page = SetBook.page(menu);
        var entries = book.known(kind).values();
        List<Element> rows = new ArrayList<>();
        int limit = settings.get(PANEL_ROWS).intValue();
        for (var info : entries) {
            if (rows.size() == limit) break;
            String number = Integer.toString(info.number());
            if (info.page() != page) number += " · p" + info.page();
            Tone tone = info.state() == State.EQUIPPED ? Tone.SUCCESS
                    : book.favourite(kind, info.number()) ? Tone.WARNING : Tone.NEUTRAL;
            rows.add(Ui.row(number, label(info), tone));
        }
        if (entries.size() > limit) rows.add(Ui.hint("+" + (entries.size() - limit) + " more"));
        if (book.pages(kind) > 1 && entries.stream().map(SetInfo::page).distinct().count() == 1) {
            rows.add(Ui.hint("Open each page once to fill this list"));
        }
        if (kind == ARMOR) {
            entries.stream().filter(i -> i.page() != page && book.favourite(kind, i.number()))
                    .findFirst().ifPresent(i -> rows.add(Ui.hint("/wd " + i.page() + " opens page " + i.page())));
        }
        return Ui.card(Ui.header(switch (kind) {
            case ARMOR -> "Armor sets";
            case EQUIPMENT -> "Equipment sets";
            case LOADOUTS -> "Loadouts";
        }), rows);
    }

    @Override
    public List<Completion> candidates(CompletionQuery query) {
        if (query.argIndex() != 0 || !settings.get(COMPLETE)) return List.of();
        int pages = book.pages(ARMOR);
        List<Completion> results = new ArrayList<>();
        for (int page = 1; page <= (pages == 0 ? 3 : pages); page++) {
            int current = page;
            var entries = book.known(ARMOR).values().stream().filter(i -> i.page() == current).toList();
            String tip = entries.stream().limit(3).map(Loadouts::label).collect(Collectors.joining(", "));
            if (entries.size() > 3) tip += " +" + (entries.size() - 3);
            double boost = entries.stream().anyMatch(i -> i.state() == State.EQUIPPED) ? 2
                    : entries.stream().anyMatch(i -> book.favourite(ARMOR, i.number())) ? 1 : 0;
            results.add(new Completion(Integer.toString(page), Optional.of(tip).filter(s -> !s.isEmpty()), boost, false));
        }
        return results;
    }

    static Element content(ValueReader values) {
        if (!values.get(SHOW).orElse(true)) return Element.EMPTY;
        var armor = values.get(WARDROBE_SLOT);
        var loadout = values.get(LOADOUT_SLOT);
        if (armor.isEmpty() && loadout.isEmpty()) return Element.EMPTY;
        return Ui.card(
                armor.map(n -> Ui.row("Armor set", n + values.get(WARDROBE_LABEL).map(s -> " · " + s).orElse(""),
                        Tone.NEUTRAL)).orElse(Element.EMPTY),
                loadout.map(n -> Ui.row("Loadout", n + values.get(LOADOUT_PET).or(() -> values.get(LOADOUT_LABEL))
                        .map(s -> " · " + s).orElse(""), Tone.NEUTRAL)).orElse(Element.EMPTY));
    }
}
