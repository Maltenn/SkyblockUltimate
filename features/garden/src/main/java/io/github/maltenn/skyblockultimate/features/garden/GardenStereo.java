package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

@RegisterFeature(id = "garden.stereo", islands = {"garden"})
public final class GardenStereo implements Feature {
    static final ValueKey<String> DISC = ValueKey.of("garden.disc", String.class);
    static final ValueKey<String> PEST = ValueKey.of("garden.disc_pest", String.class);
    static final ValueKey<String> CROP = ValueKey.of("garden.disc_crop", String.class);
    static final ValueKey<Boolean> FITS = ValueKey.of("garden.disc_fits", Boolean.class);
    static final ValueKey<String> SUGGEST = ValueKey.of("garden.disc_suggestion", String.class);
    private static final ValueKey<Boolean> AWAY = ValueKey.of("garden.disc_away", Boolean.class);
    private static final TitleMatch STEREO = new TitleMatch(GardenIconPatterns.STEREO);
    private static final int PLAYING = 0x80FFAC42;
    private static final int SLOTS = 36;
    private static final int AIM = 0x8053D495;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private SkyblockState state;
    private SlotOverlays slots;
    private Id owner;
    private Subscription guides;
    private ValuePublisher<String> disc, pest, crop, suggest;
    private ValuePublisher<Boolean> fits, away;
    private String held, inventory, playing, menuName;
    private Menu open;
    private GardenDisc goal;
    private boolean profileKnown;

    @Override public void activate(FeatureContext ctx) {
        GardenReadings.CONTEST.join(ctx);
        owner = ctx.featureId();
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        state = ctx.service(SkyblockState.class);
        triggers = ctx.service(Triggers.class);
        slots = ctx.service(SlotOverlays.class);
        disc = ctx.own(values.publish(DISC));
        pest = ctx.own(values.publish(PEST));
        crop = ctx.own(values.publish(CROP));
        fits = ctx.own(values.publish(FITS));
        away = ctx.own(values.publish(AWAY));
        suggest = ctx.own(values.publish(SUGGEST));
        ctx.own(this::clearGuides);
        profileKnown = values.get(SkyblockValues.PROFILE_ID).isPresent();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, next -> {
            // After a warp the vacuum is read before the profile id. Those readings are already this profile's.
            if (profileKnown) reset();
            profileKnown = next.isPresent();
        }));
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, this::held));
        ctx.on(InventorySnapshot.class, this::inventory);
        ctx.on(MenuChanged.class, event -> menu(event.menu()));
        ctx.own(settings.onChange(Sprays.AIM, ignored -> aim()));
        ctx.own(values.observe(FarmingRate.CROP, ignored -> aim()));
        ctx.own(values.observe(ContestWatch.CROPS, ignored -> aim()));
        reset();
        held(values.get(SkyblockValues.HELD_ITEM));
        menu(state.menu());
    }

    private void reset() {
        held = inventory = playing = menuName = null;
        open = null;
        clearGuides();
        disc.clear();
        away.clear();
        pest.clear();
        crop.clear();
        aim();
    }

    private void held(Optional<SkyblockItem> item) {
        held = item.filter(VacuumRead::vacuum).map(i -> GardenDisc.playing(i.lore())).orElse(null);
        select();
    }

    private void inventory(InventorySnapshot snapshot) {
        inventory = null;
        boolean capable = false;
        // The first disc in slot order counts. Asking for each slot makes no object.
        for (int slot = 0; slot < SLOTS && inventory == null; slot++) {
            var item = snapshot.slots().get(slot);
            if (item == null || !VacuumRead.vacuum(item)) continue;
            inventory = GardenDisc.playing(item.lore());
            capable |= inventory != null || item.id().equals("HOOVERIUS");
        }
        // A basic vacuum has no disc information. Keep the last reading, but hide it
        // when a complete inventory snapshot shows no player for that disc.
        if (!capable && held == null && open == null && playing != null) away.set(true);
        else away.clear();
        select();
    }

    private void menu(Optional<Menu> current) {
        open = current.filter(m -> STEREO.test(m.title())).orElse(null);
        if (open == null) {
            menuName = null;
            clearGuides();
            return;
        }
        String next = open.item(4).map(i -> GardenDisc.playing(i.lore())).orElse(null);
        if (next != null) {
            // A change observed in the open menu invalidates earlier vacuum snapshots.
            if (menuName != null && !menuName.equals(next)) held = inventory = null;
            menuName = next;
            select();
        }
        mark();
    }

    private void select() {
        String next = held != null ? held : inventory != null ? inventory : menuName;
        if (next == null) return;
        away.clear();
        if (next.equals(playing)) return;
        boolean changed = playing != null;
        playing = next;
        disc.set(next);
        var data = GardenDisc.named(next);
        if (data == null) {
            pest.clear();
            crop.clear();
            if (!next.equals("None")) state.reportUnparsed("garden.stereo", next);
        } else {
            pest.set(data.pest());
            crop.set(data.crop());
        }
        recommend();
        if (changed) triggers.fire(Id.of("garden.disc_changed"), Map.of("disc", next,
                "pest", data == null ? "" : data.pest(), "crop", data == null ? "" : data.crop()));
    }

    private void aim() {
        goal = SprayAdvice.target(settings.get(Sprays.AIM), values.get(FarmingRate.CROP).orElse(""),
                values.get(ContestWatch.CROPS).orElse("")).map(t -> GardenDisc.forPest(t.pest())).orElse(null);
        recommend();
        mark();
    }

    private void recommend() {
        if (goal == null || playing == null || (!playing.equals("None") && GardenDisc.named(playing) == null)) {
            fits.clear();
            suggest.clear();
        } else {
            boolean right = goal.name().equals(playing);
            fits.set(right);
            if (right) suggest.clear();
            else suggest.set(goal.name());
        }
    }

    static void row(ValueReader values, List<Element> rows) {
        if (values.get(AWAY).orElse(false)) return;
        values.get(DISC).ifPresent(name -> {
            var advice = values.get(SUGGEST);
            String detail = name + values.get(PEST).map(p -> " · " + p).orElse("")
                    + advice.map(s -> " → " + s).orElse("");
            rows.add(Ui.row("Disc", detail, advice.isPresent() ? Tone.WARNING : Tone.NEUTRAL));
        });
    }

    private void clearGuides() {
        if (guides != null) guides.close();
        guides = null;
    }

    private void mark() {
        clearGuides();
        if (open == null) return;
        var marks = new HashMap<Integer, Optional<SlotOverlays.Guide>>();
        for (var item : open.items()) {
            var vinyl = GardenDisc.icon(item);
            if (vinyl == null) continue;
            boolean active = vinyl.name().equals(menuName != null ? menuName : playing) || GardenDisc.active(item);
            var tint = active ? SlotDecoration.highlight(PLAYING) : vinyl == goal ? SlotDecoration.highlight(AIM)
                    : new SlotDecoration(Optional.empty(), 0, OptionalInt.empty());
            marks.put(item.slot(), Optional.of(new SlotOverlays.Guide(vinyl.picture(), tint)));
        }
        Menu snapshot = open;
        guides = slots.addGuides(owner, (slot, menu) -> menu == snapshot
                ? marks.getOrDefault(slot, Optional.empty()) : Optional.empty());
    }
}
