package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileSwitch;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "garden.greenhouse_armor", islands = {"garden"}, ownOnly = true)
public final class GreenhouseArmor implements Feature {
    private static final Id OFF = Id.of("garden.greenhouse_armor_off");
    private static final Set<String> PIECES = Set.of(
            "MELON_HELMET", "MELON_CHESTPLATE", "MELON_LEGGINGS", "MELON_BOOTS",
            "CROPIE_HELMET", "CROPIE_CHESTPLATE", "CROPIE_LEGGINGS", "CROPIE_BOOTS",
            "SQUASH_HELMET", "SQUASH_CHESTPLATE", "SQUASH_LEGGINGS", "SQUASH_BOOTS",
            "FERMENTO_HELMET", "FERMENTO_CHESTPLATE", "FERMENTO_LEGGINGS", "FERMENTO_BOOTS",
            "HELIANTHUS_HELMET", "HELIANTHUS_CHESTPLATE", "HELIANTHUS_LEGGINGS", "HELIANTHUS_BOOTS");
    private static final Kept<Cooldown> KEPT = new Kept<>(Cooldown::new);

    private static final class Cooldown {
        long until;
    }

    private Values values;
    private Tracker history, layouts;
    private Cooldown cooldown;
    private boolean read, wearing, wornBefore, told;
    private InventorySnapshot inventory;
    private String lastLayout = "";
    private boolean validLayout;
    private PlotGrid.Cell previous;
    private long last;

    @Override
    public void activate(FeatureContext ctx) {
        GardenReadings.PLOTS.join(ctx);
        values = ctx.service(Values.class);
        var trackers = ctx.service(Trackers.class);
        history = trackers.tracker(ctx.featureId());
        layouts = trackers.tracker(Id.of(GreenhouseLayout.ID));
        cooldown = KEPT.open(ctx);
        reset();
        ProfileSwitch.on(ctx, this::reset);
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> {
            cooldown = KEPT.of(values);
            remember();
        })));
        // Absent slot values alone cannot distinguish bare feet from a missing first reading.
        ctx.on(WornSnapshot.class, snapshot -> {
            read = true;
            wearing = false;
            for (int slot = 36; slot <= 39; slot++) {
                var item = snapshot.slots().get(slot);
                if (item != null && PIECES.contains(item.id())) {
                    wearing = true;
                    wornBefore = true;
                    previous = null;
                    remember();
                    break;
                }
            }
        });
        ctx.on(InventorySnapshot.class, snapshot -> inventory = snapshot);
        ctx.on(BlockBroken.class, event -> harvest(ctx, event));
    }

    private void reset() {
        read = wearing = wornBefore = told = false;
        inventory = null;
        previous = null;
    }

    private void remember() {
        if (wornBefore && values.get(SkyblockValues.PROFILE_ID).isPresent()
                && !history.label("worn").orElse("").equals("yes")) history.setLabel("worn", "yes");
    }

    private void harvest(FeatureContext ctx, BlockBroken event) {
        long now = event.atMillis();
        var p = event.position();
        if (told || !read || wearing || now < cooldown.until || p.y() != GreenhouseCheck.Y
                || CropBlocks.crop(event.block()).isEmpty() || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        var cell = PlotGrid.locate(p.x(), p.z()).orElse(null);
        if (cell == null || PlotGrid.number(cell).isEmpty()) return;
        var corner = GreenhouseCheck.corner(cell);
        double x = p.x() - corner.x(), z = p.z() - corner.z();
        if (x < 0 || z < 0 || x >= GreenhousePlan.SIDE || z >= GreenhousePlan.SIDE || !greenhouse(cell)) return;

        boolean pair = cell.equals(previous) && now >= last && now - last <= 10_000;
        previous = cell;
        last = now;
        if (!pair || !owned()) return;
        told = true;
        cooldown.until = now + 30 * 60_000L;
        ctx.service(Alerts.class).line("Farming armor is off", 3);
        ctx.service(Triggers.class).fire(OFF, Map.of());
    }

    private boolean greenhouse(PlotGrid.Cell cell) {
        var plots = values.get(PlotBorders.PLOTS);
        if (plots.isPresent() && plots.get().byCell().get(cell).state() == PlotBook.State.GREENHOUSE) return true;
        String saved = layouts.label(GreenhouseLayout.key(cell)).orElse("");
        if (!saved.equals(lastLayout)) {
            lastLayout = saved;
            validLayout = GreenhousePlan.load(saved).isPresent();
        }
        return validLayout;
    }

    private boolean owned() {
        if (wornBefore || history.label("worn").orElse("").equals("yes")) return true;
        if (inventory != null) {
            for (var item : inventory.slots().values()) if (PIECES.contains(item.id())) return true;
        }
        return values.get(StorageStock.STOCK).filter(stock -> stock.pages().stream()
                .flatMap(page -> page.entries().stream()).anyMatch(entry -> PIECES.contains(entry.priceKey()))).isPresent();
    }
}
