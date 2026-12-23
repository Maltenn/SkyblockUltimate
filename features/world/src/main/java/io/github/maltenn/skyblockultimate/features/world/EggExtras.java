package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.HoppityEggs.*;
import io.github.maltenn.skyblockultimate.api.alert.*;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.BooleanSupplier;

final class EggExtras {
    private static final String NOTE = "minecraft:block.note_block.bit";
    private static final class Reminders {
        final Set<String> servers = new HashSet<>();
        long next;
    }
    private static final AcrossWarps<Reminders> REMINDERS = new AcrossWarps<>(Reminders::new);
    private static final class Ownership {
        boolean mythicRabbit;
        /** Title of the Pets page that showed it, empty when it was seen summoned. */
        String page = "";
    }
    private static final Kept<Ownership> OWNED = new Kept<>(Ownership::new);

    private final Values values;
    private final Settings settings;
    private final Alerts alerts;
    private final InstantSource time;
    private final SkyblockState sky;
    private final Sounds sounds;
    private final PlayerPosition position;
    private final BooleanSupplier hunt;
    private Subscription watch;
    private boolean inEgg;
    private long grace = Long.MIN_VALUE;
    private PetReading current;
    private String profile = "";

    EggExtras(FeatureContext context, BooleanSupplier hunt) {
        this.hunt = hunt;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        time = context.service(InstantSource.class);
        sky = context.service(SkyblockState.class);
        sounds = context.service(Sounds.class);
        position = context.service(PlayerPosition.class);
        OWNED.open(context);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) return;
            // After a warp the id arrives last. The pet read before it is already this profile's.
            if (!profile.isEmpty() && !profile.equals(id.get())) current = null;
            profile = id.get();
            if (current != null) pet(current);
            else OWNED.of(values);
        }));
        context.on(ServerChanged.class, ignored -> reset());
        context.on(GameContextChanged.class, ignored -> reset());
        context.on(MenuChanged.class, change -> {
            if (change.reset()) reset();
            else if (change.opened() || change.menu().isEmpty()) menu(change.menu().orElse(null));
            change.menu().ifPresent(this::pets);
        });
        sky.menu().ifPresent(this::menu);
        context.on(PetReading.class, this::pet);
        context.on(ItemUsed.class, this::used);
        context.on(SoundHeard.class, this::heard);
        context.own(this::stop);
        context.own(settings.onChange(JINGLE, this::listen));
        listen(settings.get(JINGLE));
    }

    private void reset() {
        inEgg = false;
        grace = Long.MIN_VALUE;
        current = null;
    }

    private void menu(Menu menu) {
        boolean egg = menu != null && sky.compiled(HoppityEggPatterns.TITLE).matcher(menu.title()).matches();
        if (inEgg && !egg) grace = time.millis() + 2000;
        inEgg = egg;
    }

    private void listen(String mode) {
        stop();
        if (!mode.equals("keep")) watch = sounds.watch(Set.of(NOTE));
    }

    private void stop() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void heard(SoundHeard sound) {
        if (watch == null || sound.relative() || sound.volume() != 1f || !NOTE.equals(sound.id())
                || !inEgg && time.millis() > grace || !sounds.quietAvailable()) return;
        var feet = position.feet().orElse(null);
        if (feet == null || feet.distanceTo(sound.position()) >= 2) return;
        sounds.quietCurrent(sound);
        if (settings.get(JINGLE).equals("soft"))
            alerts.play(new SoundChoice(SoundChoice.Kind.GAME, NOTE, 0.2, sound.pitch()));
    }

    private void pet(PetReading reading) {
        current = reading.dismissed() ? null : reading;
        if (current != null && current.name().equalsIgnoreCase("Rabbit") && current.rarity() == Rarity.MYTHIC) own("");
    }

    private void own(String page) {
        var owned = OWNED.of(values);
        owned.mythicRabbit = true;
        owned.page = page;
    }

    private void pets(Menu menu) {
        if (!menu.type().equals("pets") || menu.items().isEmpty()) return;
        for (var slot : menu.items()) {
            var label = sky.compiled(PetPatterns.LABEL).matcher(slot.name());
            if (!label.matches() || !"Rabbit".equalsIgnoreCase(label.group("name"))) continue;
            // The menu's lore names no rarity on a live pet. Its petInfo does.
            var tier = slot.pet().map(MenuItem.PetIdentity::tier).or(() -> MenuItemPatterns.rarity(slot.lore()));
            if (tier.filter(Rarity.MYTHIC::equals).isPresent()) {
                own(menu.title());
                return;
            }
        }
        // Prefer missing a reminder over using stale ownership after a pet was removed. Another page
        // or a search says nothing about it.
        var owned = OWNED.of(values);
        if (menu.title().equals("Pets") || menu.title().equals(owned.page)) owned.mythicRabbit = false;
    }

    private void used(ItemUsed use) {
        if (!settings.get(PET_LINE) || current == null || current.name().isBlank()
                || use.item() == null || !"EGGLOCATOR".equals(use.item().id()) || !hunt.getAsBoolean()) return;
        if (current.name().equalsIgnoreCase("Rabbit")
                && (current.rarity() == null || current.rarity() == Rarity.MYTHIC)) return;
        String server = values.get(SkyblockValues.SERVER).orElse("");
        if (server.isBlank() || !OWNED.of(values).mythicRabbit) return;
        var reminders = REMINDERS.of(values);
        long now = time.millis();
        if (now < reminders.next || !reminders.servers.add(server)) return;
        reminders.next = now + 600_000;
        alerts.line("Mythic Rabbit is not out", 3);
    }
}
