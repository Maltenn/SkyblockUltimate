package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

@RegisterFeature(id = "world.tia_relays")
public final class TiaRelays implements Feature {
    static final String ID = "world.tia_relays";
    public static final Setting<Boolean> MUTE = Setting.toggle(ID + ".mute", false);
    static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");
    public static final ValueKey<Long> NUMBER = ValueKey.of("world.relay_number", Long.class);
    public static final ValueKey<String> ISLAND = ValueKey.of("world.relay_island", String.class);
    static final Id FINISHED = Id.of("world.relay_finished");

    private record Stop(String island, String name, String hint) {}
    private static final List<Stop> ROUTE = List.of(
            new Stop("hub", "Hub", "Large tree northeast of the fairy pond"),
            new Stop("hub", "Hub", "Castle ruins"),
            new Stop("dwarven_mines", "Dwarven Mines", "Royal Palace"),
            new Stop("the_end", "The End", "Tallest spike"),
            new Stop("crimson_isle", "Crimson Isle", "By Odger"),
            new Stop("crimson_isle", "Crimson Isle", "Scarleton"),
            new Stop("hub", "Hub", "Shack roof by the inn near the pond"),
            new Stop("dungeon_hub", "Dungeon Hub", "On a statue"),
            new Stop("hub", "Hub", "Auction House roof"));

    private FeatureContext context;
    private Tracker tracker;
    private Settings settings;
    private Values values;
    private PlayerPosition player;
    private Sounds sounds;
    private ValuePublisher<Long> number;
    private ValuePublisher<String> island;
    private WorldShapes.Handle marker;
    private Subscription mute, listening, timeout, overlay;
    private Vec3 spot;
    private int step;
    private Menu current;
    private RelayPuzzle puzzle;
    private String account;

    @Override public void activate(FeatureContext c) {
        context = c;
        tracker = c.service(Trackers.class).tracker(c.featureId());
        settings = c.service(Settings.class);
        values = c.service(Values.class);
        player = c.service(PlayerPosition.class);
        sounds = c.service(Sounds.class);
        account = c.service(Party.class).localId().orElse("local");
        number = c.own(values.publish(NUMBER));
        island = c.own(values.publish(ISLAND));
        marker = c.own(c.service(WorldShapes.class).add(List.of()));
        marker.category(MarkerLook.HELPERS);
        c.own(c.service(Hud.class).add(HudWidget.builder(ID).name("Tia’s relays")
                .takesTurns("everyday.mayor", 15).show(Show.WHEN_ACTIVE).activity(NUMBER).rows(2)
                .happening(r -> r.get(NUMBER).isPresent())
                .content(r -> r.get(NUMBER).map(n -> card(n.intValue())).orElse(Element.EMPTY))
                .preview(NUMBER, 3L).build()));
        c.own((Subscription) () -> {
            closeMenu();
            if (mute != null) mute.close();
        });
        var chat = c.service(ChatPatterns.class);
        for (int i = 0; i < ROUTE.size(); i++) {
            int job = i + 1;
            c.own(chat.on(c.featureId(), RelayPatterns.JOBS.get(i), ignored -> {
                tracker.setLabel("step", Integer.toString(job));
                restore();
            }));
        }
        c.own(chat.on(c.featureId(), RelayPatterns.FINISHED, ignored -> {
            if (step == 0) return;
            var fields = Map.<String, Object>of("number", (long) step, "island", stop().island());
            tracker.removeLabel("step");
            restore();
            c.service(Triggers.class).fire(FINISHED, fields);
        }));
        c.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> restore()));
        c.own(values.observe(SkyblockValues.ISLAND, ignored -> restore()));
        c.own(settings.onChange(MUTE, ignored -> quiet()));
        c.own(settings.onChange(LEARNED, ignored -> locate()));
        c.on(MenuChanged.class, this::menu);
        c.on(MenuClick.class, this::click);
        c.on(SoundHeard.class, this::sound);
        c.scheduler().every(5, this::quiet);
        restore();
    }

    private static Element card(int n) {
        var stop = ROUTE.get(n - 1);
        return Ui.card(Ui.header("Relay " + n + "/9", Ui.value(stop.name())), List.of(Ui.line(stop.hint())));
    }

    private Stop stop() { return ROUTE.get(step - 1); }

    private boolean here() {
        return step != 0 && stop().island().equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
    }

    private void restore() {
        closeMenu();
        String saved = tracker.label("step").orElse("");
        step = saved.length() == 1 && saved.charAt(0) >= '1' && saved.charAt(0) <= '9'
                ? saved.charAt(0) - '0' : 0;
        if (step == 0) {
            number.clear();
            island.clear();
        } else {
            number.set((long) step);
            island.set(stop().island());
        }
        locate();
    }

    private String key() { return account + "/" + step + "="; }

    private void learn(Vec3 point) {
        String prefix = key();
        var saved = new StringJoiner(";");
        for (String entry : settings.get(LEARNED).split(";")) {
            if (!entry.isBlank() && !entry.startsWith(prefix)) saved.add(entry);
        }
        saved.add(prefix + point.x() + "," + point.y() + "," + point.z());
        settings.set(LEARNED, saved.toString());
    }

    private Vec3 learned() {
        String prefix = key();
        for (String entry : settings.get(LEARNED).split(";")) {
            if (!entry.startsWith(prefix)) continue;
            String[] xyz = entry.substring(prefix.length()).split(",");
            if (xyz.length != 3) continue;
            try {
                var p = new Vec3(Double.parseDouble(xyz[0]), Double.parseDouble(xyz[1]), Double.parseDouble(xyz[2]));
                if (Math.abs(p.x()) < 30000000 && Math.abs(p.z()) < 30000000 && Math.abs(p.y()) < 2048) return p;
            } catch (NumberFormatException ignored) {
                // Keep usable entries for other stops.
            }
        }
        return null;
    }

    private void locate() {
        spot = here() ? learned() : null;
        marker.set(spot == null ? List.of() : List.of(
                new Shape.Label(spot.add(0, 1.5, 0), "Relay " + step, 0xFF7AA2F7, false, true)));
        quiet();
    }

    private void quiet() {
        boolean near = spot != null && settings.get(MUTE) && player.feet().filter(p -> p.distanceTo(spot) <= 8).isPresent();
        if (near && mute == null) mute = sounds.quiet(Map.of("minecraft:entity.wolf.whine", 0));
        if (!near && mute != null) {
            mute.close();
            mute = null;
        }
    }

    private void menu(MenuChanged change) {
        var menu = change.menu().orElse(null);
        if (menu == null || !"network_relay".equals(menu.type()) || !here()) {
            if (current != null) closeMenu();
            return;
        }
        if (change.opened() || puzzle == null) {
            closeMenu();
            puzzle = new RelayPuzzle();
            player.feet().ifPresent(this::learn);
        }
        current = menu;
        puzzle.update(menu);
        if (puzzle.done()) stopListening();
        redraw();
    }

    private void click(MenuClick click) {
        if (puzzle == null || puzzle.done()) return;
        stopListening();
        if (puzzle.click(click)) {
            listening = sounds.watchAll();
            timeout = context.scheduler().after(11, this::stopListening);
        }
        redraw();
    }

    private void sound(SoundHeard sound) {
        if (listening == null) return;
        var feet = player.feet();
        if (feet.isPresent() && puzzle.sound(sound, feet.get())) redraw();
    }

    private void redraw() {
        if (overlay != null) overlay.close();
        overlay = null;
        var marks = puzzle.marks();
        if (!marks.isEmpty()) overlay = context.service(SlotOverlays.class).addMenuSlots(context.featureId(),
                (item, menu) -> menu == current ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
    }

    private void stopListening() {
        if (listening != null) listening.close();
        if (timeout != null) timeout.close();
        listening = timeout = null;
    }

    private void closeMenu() {
        stopListening();
        if (overlay != null) overlay.close();
        overlay = null;
        current = null;
        puzzle = null;
    }
}
