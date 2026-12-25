package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "combat.shuriken")
public final class Shurikens implements Feature {
    private static final String ITEM = "FAKE_SHURIKEN";
    private static final String PREFIX = "combat.shuriken.";
    public static final Setting<String> NAMES = Setting.text(PREFIX + "names",
            "Minos Champion, Revenant Horror, Atoned Horror, Tarantula Broodfather, Conjoined Brood, "
            + "Sven Packmaster, Packmaster Soul, Voidgloom Seraph, Inferno Demonlord, Bloodfiend, Titanoboa, Frog Prince, "
            + "Nessie, Giant Isopod, Grim Reaper, Yeti, Great White Shark, The Loch Emperor, Reindrake, "
            + "Plhlegblast, Thunder, Wiki Tiki, Lord Jawbus, Ragnarok");
    public static final Setting<Boolean> MISSING = Setting.toggle(PREFIX + "missing", true);
    public static final Setting<Boolean> TAGGED = Setting.toggle(PREFIX + "tagged", true);
    public static final Setting<Boolean> ICON = Setting.toggle(PREFIX + "icon", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 24, 4, 48);
    public static final Setting<String> COLOR_MISSING = Setting.text(PREFIX + "color_missing", "FFFF5555");
    public static final Setting<String> COLOR_TAGGED = Setting.text(PREFIX + "color_tagged", "FF55FF55");
    public static final ValueKey<Long> COUNT = ValueKey.of("combat.shurikens", Long.class);
    public static final ValueKey<Boolean> NEAREST = ValueKey.of("combat.shuriken_tagged", Boolean.class);

    private Mobs mobs;
    private Subscription need;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle marks;
    private ValuePublisher<Long> count;
    private ValuePublisher<Boolean> nearest;
    private ShurikenBook book;
    private ShurikenBook.Options options;
    private List<Shape.Label> shown = List.of();
    private long carried;
    private boolean dungeon;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        count = context.own(values.publish(COUNT));
        nearest = context.own(values.publish(NEAREST));
        marks = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::release);
        configure();
        for (var setting : List.of(NAMES, MISSING, TAGGED, ICON, RANGE, COLOR_MISSING, COLOR_TAGGED)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> location()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> refresh()));
        context.on(MobsUpdated.class, event -> update(event.mobs()));
        context.on(InventorySnapshot.class, snapshot -> {
            long total = 0;
            for (int slot = 0; slot < 36; slot++) {
                var item = snapshot.slots().get(slot);
                if (item != null && ITEM.equals(item.id())) total += item.count();
            }
            if (total != carried) {
                carried = total;
                inventory();
            }
        });
        carried = 0;
        // Wait for the Rift's separate inventory snapshot instead of scanning on arrival.
        String island = Islands.id(context.gameContext().island().orElse(""));
        if (!island.equals("the_rift") && !island.equals("dungeon")) {
            context.service(InventoryQuery.class).contains(item -> {
                if (ITEM.equals(item.id())) carried += item.count();
                return false; // Visit every stack.
            });
        }
        location();
    }

    private void configure() {
        shown = null; // Drawn anew: a setting may change the picture and not the labels.
        options = new ShurikenBook.Options(ShurikenBook.Options.parse(settings.get(NAMES)),
                settings.get(MISSING), settings.get(TAGGED), settings.get(RANGE),
                color(settings.get(COLOR_MISSING), 0xFFFF5555), color(settings.get(COLOR_TAGGED), 0xFF55FF55));
        refresh();
    }

    private static int color(String text, int fallback) {
        String hex = text.strip();
        if (hex.startsWith("#")) hex = hex.substring(1);
        return (hex.length() == 6 || hex.length() == 8) && hex.chars().allMatch(HexFormat::isHexDigit)
                ? BossHighlight.color(hex) : fallback;
    }

    private void location() {
        dungeon = Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon");
        stop();
        inventory();
    }

    private void inventory() {
        if (dungeon || carried == 0) count.clear();
        else count.set(carried);
        if (dungeon || carried == 0 && (book == null || !book.hasTagged())) {
            stop();
        } else if (need == null) {
            book = new ShurikenBook();
            need = mobs.need();
        } else {
            refresh();
        }
    }

    private void refresh() {
        if (need != null) update(mobs.nearby());
    }

    private void update(List<Mob> nearby) {
        if (need == null) return;
        var player = mobs.player().orElse(null);
        boolean held = values.get(SkyblockValues.HELD_ITEM).filter(item -> ITEM.equals(item.id())).isPresent();
        var result = book.read(player == null ? List.of() : nearby, player, carried, held, options, clock.millis());
        if (carried == 0 && !book.hasTagged()) {
            stop();
            return;
        }
        draw(result.labels());
        result.nearest().ifPresentOrElse(nearest::set, nearest::clear);
        for (String name : result.applied()) triggers.fire(Id.of("combat.shuriken_applied"), Map.of("name", name));
    }

    private void draw(List<Shape.Label> labels) {
        if (!labels.equals(shown)) {
            shown = labels;
            marks.set(!settings.get(ICON) ? labels : labels.stream().map(label ->
                    (Shape) new Shape.Icon(ITEM, label.text().equals(ShurikenBook.APPLIED) ? "✔" : "✖", label)).toList());
        }
    }

    private void stop() {
        draw(List.of());
        nearest.clear();
        release();
    }

    private void release() {
        if (need != null) need.close();
        need = null;
        book = null;
        shown = List.of();
    }
}
