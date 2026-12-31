package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.SetBook.Kind;
import io.github.maltenn.skyblockultimate.features.items.SetBook.SetInfo;
import io.github.maltenn.skyblockultimate.features.items.SetBook.State;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The numbered sets of one menu, per profile. The Wardrobe (armor and equipment sets) and Loadouts are two menus of the
 * game and two features here: each has a shelf of its own, reads only its own menu and never shows the other's sets.
 */
final class SetShelf {
    private static final int WORN_TINT = 0x6035CF76;
    private static final String LABEL = "sets";

    private final Map<Kind, Setting<String>> favourites;
    private final Setting<Boolean> numbers, highlight;
    private final Settings settings;
    private final Tracker tracker;
    private final Tracker before;
    private final Triggers triggers;
    private final Runnable changed;
    private final EnumSet<Kind> observed = EnumSet.noneOf(Kind.class);
    private String profile;
    private SetBook book = new SetBook();

    /**
     * @param before where an earlier version kept these sets, read while the own tracker has none; or null
     * @param changed runs after every change of what is known
     */
    SetShelf(FeatureContext context, Tracker tracker, Tracker before, Map<Kind, Setting<String>> favourites,
             Setting<Boolean> numbers, Setting<Boolean> highlight, Runnable changed) {
        this.favourites = favourites;
        this.numbers = numbers;
        this.highlight = highlight;
        this.tracker = tracker;
        this.before = before;
        this.changed = changed;
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        favourites.forEach((kind, setting) -> context.own(settings.onChange(setting, input -> book.favourites(kind, input))));
        context.own(this::save);
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) {
                save();
                profile = null;
                observed.clear();
                book = new SetBook();
                favourites();
                changed.run();
            }
        });
        favourites();
        Values values = context.service(Values.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    SetBook book() {
        return book;
    }

    /** Which list of sets a menu is, or null. */
    static Kind kind(Menu menu) {
        return switch (menu.type()) {
            case "wardrobe" -> Kind.ARMOR;
            case "equipment_and_stats" -> ItemPatterns.EQUIPMENT_SETS.compiled().matcher(menu.title()).matches() ? Kind.EQUIPMENT : null;
            case "loadouts" -> Kind.LOADOUTS;
            default -> null;
        };
    }

    /** The same, but null for a menu that belongs to the other feature. */
    Kind own(Menu menu) {
        Kind kind = kind(menu);
        return kind != null && favourites.containsKey(kind) ? kind : null;
    }

    private void favourites() {
        favourites.forEach((kind, setting) -> book.favourites(kind, settings.get(setting)));
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        var saved = tracker.label(LABEL);
        if (saved.isEmpty() && before != null) saved = before.label(LABEL);
        SetBook stored = SetBook.load(saved.orElse(""));
        if (profile == null) stored.merge(book);
        else observed.clear();
        profile = id;
        book = stored;
        favourites();
        if (!observed.isEmpty()) save();
        changed.run();
    }

    private void save() {
        if (profile != null) tracker.setLabel(LABEL, book.save());
    }

    private void read(Menu menu) {
        Kind kind = own(menu);
        if (kind == null || menu.items().isEmpty()) return;
        var change = book.read(kind, menu);
        if (book.known(kind).isEmpty()) return;
        update(change, false);
    }

    void equipLoadout(int number) {
        update(book.equipLoadout(number), true);
    }

    private void update(SetBook.Change change, boolean confirmed) {
        Kind kind = change.kind();
        if (book.modified()) {
            save();
            changed.run();
        }
        if ((observed.add(kind) && !confirmed) || !change.changed()) return;
        int to = change.nowEquipped().orElseThrow();
        Map<String, Object> fields = new HashMap<>();
        fields.put("from", (long) change.previousEquipped().orElse(-1));
        fields.put("to", (long) to);
        fields.put("label", book.known(kind).get(to).label());
        if (kind == Kind.LOADOUTS) fields.put("pet", book.pet(to).orElse(""));
        triggers.fire(Id.of(switch (kind) {
            case ARMOR -> "wardrobe.changed";
            case EQUIPMENT -> "equipment_set.changed";
            case LOADOUTS -> "loadout.changed";
        }), fields);
    }

    /** Says number and name of the worn set, and returns it. */
    Optional<SetInfo> publish(Kind kind, ValuePublisher<Long> slot, ValuePublisher<String> label) {
        var info = Optional.ofNullable(book.known(kind).get(book.equipped(kind).orElse(-1)));
        info.map(i -> (long) i.number()).ifPresentOrElse(slot::set, slot::clear);
        info.map(SetInfo::label).filter(s -> !s.isBlank()).ifPresentOrElse(label::set, label::clear);
        return info;
    }

    /** Says how many sets are known and not locked. */
    void count(Kind kind, ValuePublisher<Long> publisher) {
        var entries = book.known(kind).values();
        if (entries.isEmpty()) publisher.clear();
        else publisher.set(entries.stream().filter(i -> i.state() != State.LOCKED).count());
    }

    Optional<SlotDecoration> decorate(MenuItem item, Menu menu) {
        Kind kind = own(menu);
        if (kind == null) return Optional.empty();
        var info = SetBook.parse(kind, menu, item, SetBook.page(menu), false);
        if (info == null || info.state() == State.LOCKED || info.state() == State.UNUSED) return Optional.empty();
        boolean worn = settings.get(highlight) && (kind == Kind.LOADOUTS
                ? book.lastLoadout(info.number()) : info.state() == State.EQUIPPED);
        if (!settings.get(numbers)) {
            return worn ? Optional.of(SlotDecoration.highlight(WORN_TINT)) : Optional.empty();
        }
        return Optional.of(new SlotDecoration(Optional.of(Integer.toString(info.number())),
                book.favourite(kind, info.number()) ? SlotText.GOLD : SlotText.WHITE,
                worn ? OptionalInt.of(WORN_TINT) : OptionalInt.empty()));
    }

    static String label(SetInfo info) {
        if (!info.label().isEmpty()) return info.label();
        return switch (info.state()) {
            case EMPTY -> "Empty";
            case LOCKED -> "Locked";
            case UNUSED -> "Unused";
            case READY -> "Ready";
            case EQUIPPED -> "Equipped";
        };
    }
}
