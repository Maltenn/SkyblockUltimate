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
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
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
    public static final Setting<String> MODE = Setting.choice(ID + ".mode", "low", "low", "always", "details");
    public static final Setting<Long> THRESHOLD = Setting.wholeNumber(ID + ".threshold", 3, 0, 27);
    public static final Setting<Boolean> COMPACT = Setting.toggle(ID + ".compact", false);
    public static final Setting<String> ARMOR = Setting.choice(ID + ".armor", "quiet", "quiet", "always");
    public static final Setting<String> EQUIPMENT = Setting.choice(ID + ".equipment", "quiet", "quiet", "always");

    private static final List<String> ARMOR_KEYS = List.of("helmet", "chestplate", "leggings", "boots");
    private static final List<String> EQUIPMENT_KEYS = List.of("necklace", "cloak", "belt", "gloves");
    private static final ValueKey<Long> FREE = ValueKey.of("inventory.main_free", Long.class);
    private static final ValueKey<Storage> STORAGE = ValueKey.of(ID + ".storage", Storage.class);
    private record Cell(String icon, int count) {}
    private record Storage(int free, List<Cell> cells, boolean details) {}
    private static final int MAIN = 27;
    private static final Cell NONE = new Cell("", 0);
    private static final List<Cell> NOTHING = Collections.nCopies(MAIN, NONE);

    private Settings settings;
    private Scheduler scheduler;
    private ValuePublisher<Long> free;
    private ValuePublisher<Storage> storage;
    private InventorySnapshot latest;
    /** The main storage as last drawn. A stack that stayed the same keeps its cell. */
    private final SkyblockItem[] drawn = new SkyblockItem[MAIN];
    /** Small enough that nine fit beside the hotbar at a full HD screen's own GUI scale. */
    private static final int CELL = 12;
    private final Cell[] cells = new Cell[MAIN];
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
        context.own(settings.onChange(COMPACT, ignored -> hud.invalidate(Id.of(ID))));
        armor = new Gear(context, ARMOR, "Armor", ARMOR_KEYS, Placement.screen(Anchor.BOTTOM_LEFT, 8, -8),
                List.of("SUPERIOR_DRAGON_HELMET", "SUPERIOR_DRAGON_CHESTPLATE", "SUPERIOR_DRAGON_LEGGINGS", "SUPERIOR_DRAGON_BOOTS"));
        equipment = new Gear(context, EQUIPMENT, "Equipment", EQUIPMENT_KEYS,
                new Placement(new Placement.Target.Widget(ARMOR.id()), Anchor.BOTTOM_RIGHT, Anchor.BOTTOM_LEFT, 4, 0, 1),
                List.of("MOLTEN_NECKLACE", "DAVIDS_CLOAK", "IMPLOSION_BELT", "MANTICORE_CLAW"));
        for (String key : ARMOR_KEYS) {
            armorIds.put(key, context.own(values.publish(ValueKey.of("inventory." + key + "_id", String.class))));
        }
        for (Setting<?> setting : List.of(MODE, THRESHOLD, COMPACT)) {
            context.own(settings.onChange(setting, ignored -> update()));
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
        int remaining = 27;
        for (int i = 9; i <= 35; i++) if (latest.slots().containsKey(i)) remaining--;
        free.set((long) remaining);
        String mode = settings.get(MODE);
        if (remaining == 27 || mode.equals("low") && remaining > settings.get(THRESHOLD)) {
            storage.clear();
            return;
        }
        List<Cell> shown = NOTHING;
        if (!settings.get(COMPACT)) {
            for (int i = 0; i < MAIN; i++) {
                var item = latest.slots().get(9 + i);
                if (item == null) cells[i] = NONE;
                else if (cells[i] == null || !item.equals(drawn[i])) cells[i] = new Cell(item.iconId(), item.count());
                drawn[i] = item;
            }
            shown = List.of(cells);
        }
        storage.set(new Storage(remaining, shown, mode.equals("details")));
    }

    private static Storage preview() {
        List<Cell> cells = new ArrayList<>(NOTHING);
        var icons = List.of("COBBLESTONE", "DIAMOND", "EMERALD", "GOLD_INGOT", "COAL");
        for (int i = 9; i < 33; i++) cells.set(i - 9, new Cell(icons.get(i % icons.size()), 1));
        return new Storage(3, List.copyOf(cells), false);
    }

    private Element inventory(ValueReader values) {
        var data = values.get(STORAGE).orElse(null);
        if (data == null || data.details && !values.get(HudWidget.EXPANDED).orElse(false)) return Element.EMPTY;
        var count = Ui.row("Inventory", data.free == 0 ? "Full" : data.free + (data.free == 1 ? " slot free" : " slots free"));
        if (settings.get(COMPACT)) return Ui.card(count, Ui.meter((27 - data.free) / 27f));
        var rows = new ArrayList<Element>(3);
        for (int start = 0; start < MAIN; start += 9) {
            Element[] row = new Element[9];
            for (int i = 0; i < row.length; i++) row[i] = cell(data.cells.get(start + i));
            // No gap: item pictures carry their own, and at 480 x 270 the card just fits beside the hotbar.
            rows.add(Element.row(0, row));
        }
        return Ui.card(count, Element.column(1, rows));
    }

    private static Element cell(Cell cell) {
        if (cell == null || cell.icon.isEmpty()) return new Element.Spacer(CELL, CELL);
        var icon = new Element.ItemIcon(cell.icon, CELL);
        if (cell.count <= 1) return icon;
        return new Element.Stack(List.of(icon, Element.text(Integer.toString(cell.count))), Anchor.BOTTOM_RIGHT);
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
        private final ValuePublisher<Element> card;
        private Map<String, String> pieces = Map.of();
        private Subscription flash;

        Gear(FeatureContext context, Setting<String> mode, String title, List<String> slots,
             Placement place, List<String> sample) {
            this.mode = mode;
            this.slots = slots;
            var key = ValueKey.of(mode.id().value() + ".card", Element.class);
            card = context.own(context.service(Values.class).publish(key));
            context.own(context.service(Hud.class).add(HudWidget.builder(mode.id().value()).settings(ID)
                    .name(title).placement(place).show(Show.ALWAYS)
                    .content(v -> v.get(key).orElse(Element.EMPTY)).preview(key, draw(sample)).build()));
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
            card.set(draw(slots.stream().map(key -> pieces.getOrDefault(key, "")).toList()));
        }

        private Element draw(List<String> ids) {
            // Four pieces say what they are: no title, so the row stays under the chat.
            return Ui.card(Element.row(2, ids.stream()
                    .map(id -> cell(new Cell(id, 1))).toArray(Element[]::new)));
        }
    }
}
