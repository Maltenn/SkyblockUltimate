package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class DojoGuides {
    private static final ValueKey<Long> PING = ValueKey.of("connection.ping", Long.class);
    private final FeatureContext context;
    private final Mobs mobs;
    private final PlayerPosition player;
    private final Values values;
    private final Settings settings;
    private final WorldShapes.Handle handle;
    private final List<Subscription> watches = new ArrayList<>();
    private List<Shape> drawn = List.of();
    private DojoTest test;
    private ForceGuide force;
    private DisciplineGuide discipline;
    private ControlGuide control;
    private StaminaGuide stamina;
    private MasteryGuide mastery;
    private SwiftnessGuide swiftness;
    private TenacityGuide tenacity;
    private Vec3 centre;
    private Double floor;
    private boolean alternate;
    String line;
    private List<Shape.Label> words = List.of();

    DojoGuides(FeatureContext context) {
        this.context = context;
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
        handle.category(MarkerLook.HELPERS);
        handle.living();
        context.own(this::close);
        context.on(BlockChanged.class, event -> {
            if (test == DojoTest.Mastery) mastery.update(event.position(), event.to(), event.atMillis());
            if (test == DojoTest.Swiftness) swiftness.update(event.position(), event.to());
        });
        context.on(ParticleSeen.class, event -> {
            if (test == DojoTest.Tenacity) tenacity.accept(event);
        });
    }

    void close() {
        watches.forEach(Subscription::close);
        watches.clear();
        test = null;
        line = null;
        centre = null;
        floor = null;
        words = List.of();
        draw(List.of());
    }

    void start(DojoTest next) {
        close();
        if (next == null || !settings.get(next.enabled)) return;
        test = next;
        switch (next) {
            case Force -> {
                force = new ForceGuide();
                watches.add(mobs.need());
            }
            case Discipline -> {
                discipline = new DisciplineGuide();
                watches.add(mobs.need());
            }
            case Control -> {
                control = new ControlGuide();
                watches.add(mobs.need());
                watches.add(mobs.watchBodies(Set.of(DojoTest.TARGET)));
            }
            case Stamina -> {
                stamina = new StaminaGuide();
                watches.add(mobs.need());
                watches.add(mobs.watchBlocks(Set.of(DojoTest.CENTRE), 24, 6));
            }
            case Mastery, Swiftness -> {
                if (next == DojoTest.Mastery) mastery = new MasteryGuide();
                else swiftness = new SwiftnessGuide();
                watches.add(context.service(BlockChanges.class).watch(DojoTest.WOOL));
            }
            case Tenacity -> {
                tenacity = new TenacityGuide();
                watches.add(context.service(Particles.class).watch(Set.of(DojoTest.FLAME)));
            }
        }
    }

    void tick(long now) {
        if (test == null) return;
        alternate = !alternate;
        if (!alternate && (test == DojoTest.Stamina || test == DojoTest.Control)) return;
        var feet = player.feet().orElseGet(() -> mobs.player().orElse(null));
        if (feet == null) {
            draw(List.of());
            return;
        }
        words = List.of();
        draw(switch (test) {
            case Force -> force.shapes(mobs.nearby(), now, settings.get(Dojo.FORCE_LIFE));
            case Discipline -> {
                var marks = discipline.shapes(mobs.nearby(), values.get(SkyblockValues.HELD_ITEM)
                        .map(item -> item.id()).orElse(""));
                line = discipline.line;
                yield marks;
            }
            case Control -> {
                var look = player.look();
                if (look.isEmpty()) yield List.of();
                var marks = control.shapes(mobs.bodies(), feet, look.get(), player.aim(48));
                line = control.line;
                words = control.words;
                yield marks;
            }
            case Tenacity -> {
                if (floor == null) floor = Math.floor(feet.y());
                yield tenacity.shapes(now, floor);
            }
            case Stamina -> walls(feet);
            case Mastery -> mastery.shapes(feet, now, values.get(PING).orElse(0L),
                    settings.get(Dojo.MASTERY_LIFE), settings.get(Dojo.SPEED));
            case Swiftness -> swiftness.shapes();
        });
    }

    private List<Shape> walls(Vec3 feet) {
        if (centre == null) {
            for (var block : mobs.blocks()) {
                if (!block.block().equals(DojoTest.CENTRE) || block.entity().isPresent()) continue;
                centre = block.position();
                watches.removeLast().close();
                for (int y = 1; y <= 2; y++)
                    watches.add(mobs.watchArea(centre.add(-15, y, -15), centre.add(14, y, 14)));
                break;
            }
            return List.of();
        }
        BlockArea low = null, high = null;
        for (var area : mobs.areas()) {
            if (area.sizeX() != 30 || area.sizeZ() != 30 || area.sizeY() != 1) continue;
            if (area.min().equals(centre.add(-15, 1, -15))) low = area;
            if (area.min().equals(centre.add(-15, 2, -15))) high = area;
        }
        return low == null || high == null ? List.of() : stamina.shapes(low, high, feet);
    }

    private void draw(List<Shape> next) {
        if (drawn.equals(next)) return;
        drawn = next;
        handle.set(next, words);
    }
}
