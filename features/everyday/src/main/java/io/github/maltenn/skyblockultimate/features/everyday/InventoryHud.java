package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "everyday.inventory_hud", enabledByDefault = false)
public final class InventoryHud implements Feature {
    static final String ID = "everyday.inventory_hud";
    public static final Setting<String> MODE = Setting.choice(ID + ".mode", "always", "always", "low", "details");
    public static final Setting<Long> THRESHOLD = Setting.wholeNumber(ID + ".threshold", 3, 0, 27).onlyIf(MODE, "low");
    public static final Setting<String> LOOK = Setting.choice(ID + ".look", "slots", "slots", "card", "count");
    /** Percent, 0 for the items alone. A card has the opacity of all cards. */
    public static final Setting<Long> BACKGROUND = Setting.wholeNumber(ID + ".background", 35, 0, 100).onlyIf(LOOK, "slots");
    public static final Setting<Long> ITEMS = Setting.wholeNumber(ID + ".items", 80, 10, 100).onlyIf(LOOK, "slots", "card");
    public static final Setting<String> SHAPE = Setting.choice(ID + ".shape", "wide", "wide", "tall").onlyIf(LOOK, "slots", "card");
    public static final Setting<Boolean> HOTBAR = Setting.toggle(ID + ".hotbar", false).onlyIf(LOOK, "slots", "card");
    public static final Setting<Boolean> RARITY = Setting.toggle(ID + ".rarity", false).onlyIf(LOOK, "slots");
    public static final Setting<Boolean> FREE_SLOTS = Setting.toggle(ID + ".free_slots", false).onlyIf(LOOK, "slots");
    public static final Setting<String> ARMOR = Setting.choice(ID + ".armor", "quiet", "quiet", "always");
    public static final Setting<String> EQUIPMENT = Setting.choice(ID + ".equipment", "quiet", "quiet", "always");

    private static final List<String> ARMOR_KEYS = List.of("helmet", "chestplate", "leggings", "boots");
    private static final List<String> EQUIPMENT_KEYS = List.of("necklace", "cloak", "belt", "gloves");
    private static final ValueKey<Long> FREE = ValueKey.of("inventory.main_free", Long.class);
    private static final ValueKey<Storage> STORAGE = ValueKey.of(ID + ".storage", Storage.class);
    /** The four worn pieces by id, empty for none. */
    private record Worn(List<String> ids) {}
    /** The hotbar's nine slots, then the three rows of storage. */
    private record Storage(int free, List<Ui.Slot> slots, boolean details) {}
    private static final int ROW = 9;
    private static final int MAIN = 27;
    private static final int ALL = ROW + MAIN;
    /** How strong a rarity shows behind its item. */
    private static final int TINT = 45;
    private static final List<Ui.Slot> NOTHING = Collections.nCopies(ALL, Ui.Slot.EMPTY);

    private Settings settings;
    private Scheduler scheduler;
    private ValuePublisher<Long> free;
    private ValuePublisher<Storage> storage;
    private InventorySnapshot latest;
    /** The slots as last drawn. A stack that stayed the same keeps its cell. */
    private final SkyblockItem[] drawn = new SkyblockItem[ALL];
    private final Ui.Slot[] cells = new Ui.Slot[ALL];
    private Subscription pending;
    private final Map<String, ValuePublisher<String>> armorIds = new HashMap<>();
    private Gear armor;
    private Gear equipment;
    private String profile;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        scheduler = context.scheduler();
        Values values = context.service(Values.class);
        free = context.own(values.publish(FREE));
        storage = context.own(values.publish(STORAGE));
        Hud hud = context.service(Hud.class);
        context.own(hud.add(HudWidget.builder(ID).name("Inventory")
                .placement(Placement.screen(Anchor.BOTTOM_RIGHT, -8, -8)).show(Show.ALWAYS)
                .content(this::inventory).preview(STORAGE, preview()).build()));
        armor = new Gear(context, ARMOR, "Armor", ARMOR_KEYS, 39, Placement.screen(Anchor.BOTTOM_LEFT, 8, -8),
                List.of("SUPERIOR_DRAGON_HELMET", "SUPERIOR_DRAGON_CHESTPLATE", "SUPERIOR_DRAGON_LEGGINGS", "SUPERIOR_DRAGON_BOOTS"));
        equipment = new Gear(context, EQUIPMENT, "Equipment", EQUIPMENT_KEYS, -1,
                new Placement(new Placement.Target.Widget(ARMOR.id()), Anchor.BOTTOM_RIGHT, Anchor.BOTTOM_LEFT, 4, 0, 1),
                List.of("MOLTEN_NECKLACE", "DAVIDS_CLOAK", "IMPLOSION_BELT", "MANTICORE_CLAW"));
        for (String key : ARMOR_KEYS) {
            armorIds.put(key, context.own(values.publish(ValueKey.of("inventory." + key + "_id", String.class))));
        }
        for (Setting<?> setting : List.of(MODE, THRESHOLD, HOTBAR)) {
            context.own(settings.onChange(setting, ignored -> update()));
        }
        for (Setting<?> setting : List.of(LOOK, BACKGROUND, ITEMS, SHAPE, RARITY, FREE_SLOTS)) {
            context.own(settings.onChange(setting, ignored -> {
                for (String id : List.of(ID, ARMOR.id().value(), EQUIPMENT.id().value())) hud.invalidate(Id.of(id));
            }));
        }
        context.on(InventorySnapshot.class, snapshot -> {
            latest = snapshot;
            if (pending == null) pending = scheduler.after(5, () -> {
                pending = null;
                update();
            });
        });
        context.on(WornSnapshot.class, this::worn);
        context.own(values.observe(EquipmentSnapshot.KEY, next ->
                next.ifPresentOrElse(this::equipment, equipment::reset)));
        values.get(EquipmentSnapshot.KEY).ifPresent(this::equipment);
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, next -> next.ifPresent(id -> {
            if (profile != null && !profile.equals(id)) reset();
            profile = id;
        })));
    }

    private void reset() {
        profile = null;
        latest = null;
        free.clear();
        storage.clear();
        armorIds.values().forEach(ValuePublisher::clear);
        armor.reset();
        equipment.reset();
    }

    private void update() {
        if (latest == null) return;
        int remaining = MAIN;
        for (int i = ROW; i < ALL; i++) if (latest.slots().containsKey(i)) remaining--;
        free.set((long) remaining);
        String mode = settings.get(MODE);
        if (mode.equals("low") && remaining > settings.get(THRESHOLD)) {
            storage.clear();
            return;
        }
        // Without its row a change in the hotbar draws nothing again.
        int first = settings.get(HOTBAR) ? 0 : ROW;
        for (int i = 0; i < ALL; i++) {
            var item = i < first ? null : latest.slots().get(i);
            if (item == null) cells[i] = Ui.Slot.EMPTY;
            else if (cells[i] == null || !item.equals(drawn[i])) {
                cells[i] = new Ui.Slot(Element.ItemIcon.SLOT + i + "|" + item.iconId(), item.count(),
                        item.rarity().map(rarity -> ColorRef.rgb(rarity.rgb()).withOpacity(TINT)).orElse(null));
            }
            drawn[i] = item;
        }
        storage.set(new Storage(remaining, List.of(cells), mode.equals("details")));
    }

    private static Storage preview() {
        List<Ui.Slot> slots = new ArrayList<>(NOTHING);
        var icons = List.of("COBBLESTONE", "DIAMOND", "EMERALD", "GOLD_INGOT", "COAL");
        var rarities = Rarity.values();
        for (int i = 0; i < 33; i++) {
            slots.set(i, new Ui.Slot(icons.get(i % icons.size()), i % 4 == 0 ? 64 : 1,
                    ColorRef.rgb(rarities[i % 5].rgb()).withOpacity(TINT)));
        }
        return new Storage(3, List.copyOf(slots), false);
    }

    private Element inventory(ValueReader values) {
        var data = values.get(STORAGE).orElse(null);
        if (data == null || data.details && !values.get(HudWidget.EXPANDED).orElse(false)) return Element.EMPTY;
        var count = Ui.keyRow("Inventory", data.free == 0 ? "Full" : data.free + " free");
        String look = settings.get(LOOK);
        if (look.equals("count")) return Ui.card(count, Ui.meter((MAIN - data.free) / (float) MAIN));
        boolean tall = settings.get(SHAPE).equals("tall");
        var slots = arranged(data.slots, settings.get(HOTBAR), tall);
        int across = tall ? slots.size() / ROW : ROW;
        int items = settings.get(ITEMS).intValue();
        if (look.equals("card")) return Ui.card(count, Ui.items(slots, across, items));
        return grid(settings.get(FREE_SLOTS) ? count : Element.EMPTY, slots, across);
    }

    /** Storage first and the hotbar under it, as in the open inventory; a tall one is that turned, each row a column. */
    private static List<Ui.Slot> arranged(List<Ui.Slot> all, boolean hotbar, boolean tall) {
        var rows = new ArrayList<>(all.subList(ROW, ALL));
        if (hotbar) rows.addAll(all.subList(0, ROW));
        if (!tall) return rows;
        int across = rows.size() / ROW;
        var turned = new ArrayList<Ui.Slot>(rows.size());
        for (int i = 0; i < rows.size(); i++) turned.add(rows.get(i / across + i % across * ROW));
        return turned;
    }

    private Element grid(Element header, List<Ui.Slot> slots, int across) {
        if (!settings.get(RARITY)) {
            slots = slots.stream().map(slot -> slot.tint() == null ? slot : new Ui.Slot(slot.itemId(), slot.count(), null)).toList();
        }
        return Ui.slots(header, slots, across, settings.get(BACKGROUND).intValue(), settings.get(ITEMS).intValue());
    }

    private void worn(WornSnapshot event) {
        var ids = new HashMap<String, String>();
        for (int i = 0; i < ARMOR_KEYS.size(); i++) {
            String key = ARMOR_KEYS.get(i);
            var item = event.slots().get(39 - i);
            ids.put(key, item == null ? "" : item.id());
            if (item == null) armorIds.get(key).clear();
            else armorIds.get(key).set(item.id());
        }
        armor.read(ids, false);
    }

    private void equipment(EquipmentSnapshot snapshot) {
        equipment.read(snapshot.ids(), snapshot.baseline());
    }

    private final class Gear {
        private final Setting<String> mode;
        private final List<String> slots;
        /** The inventory slot of the first piece, the others under it; -1 for what the player does not wear there. */
        private final int slot;
        private final ValuePublisher<Worn> card;
        private Map<String, String> pieces = Map.of();
        private Subscription flash;

        Gear(FeatureContext context, Setting<String> mode, String title, List<String> slots, int slot,
             Placement place, List<String> sample) {
            this.mode = mode;
            this.slots = slots;
            this.slot = slot;
            var key = ValueKey.of(mode.id().value() + ".card", Worn.class);
            card = context.own(context.service(Values.class).publish(key));
            context.own(context.service(Hud.class).add(HudWidget.builder(mode.id().value()).settings(ID)
                    .name(title).placement(place).show(Show.ALWAYS)
                    .content(v -> v.get(key).map(this::draw).orElse(Element.EMPTY)).preview(key, new Worn(sample)).build()));
            context.own(settings.onChange(mode, ignored -> show()));
        }

        void reset() {
            if (flash != null) flash.close();
            flash = null;
            pieces = Map.of();
            card.clear();
        }

        void read(Map<String, String> next, boolean baseline) {
            if (baseline) reset();
            if (pieces.equals(next)) return;
            // Learning a previously unknown slot is not a swap.
            for (String slot : slots) {
                if (pieces.containsKey(slot) && next.containsKey(slot) && !pieces.get(slot).equals(next.get(slot))) {
                    if (flash != null) flash.close();
                    flash = scheduler.after(100, () -> {
                        flash = null;
                        show();
                    });
                    break;
                }
            }
            pieces = next;
            show();
        }

        private void show() {
            if (pieces.values().stream().allMatch(String::isEmpty)
                    || flash == null && !pieces.containsValue("") && settings.get(mode).equals("quiet")) {
                card.clear();
                return;
            }
            card.set(new Worn(slots.stream().map(key -> pieces.getOrDefault(key, "")).toList()));
        }

        private Element draw(Worn worn) {
            // Four pieces say what they are: no title, so the row stays under the chat.
            var row = new ArrayList<Ui.Slot>(slots.size());
            for (String id : worn.ids) {
                String live = slot < 0 ? "" : Element.ItemIcon.SLOT + (slot - row.size()) + "|";
                row.add(id.isEmpty() ? Ui.Slot.EMPTY : new Ui.Slot(live + id, 1, null));
            }
            // In the same look as the inventory; a count has none for them.
            return settings.get(LOOK).equals("slots") ? grid(Element.EMPTY, row, row.size())
                    : Ui.card(Ui.items(row, row.size(), settings.get(ITEMS).intValue()));
        }
    }
}
