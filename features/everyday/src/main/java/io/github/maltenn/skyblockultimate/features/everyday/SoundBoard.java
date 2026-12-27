package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.SoundSetup;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatSenderPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

@RegisterFeature(id = "everyday.sounds")
public final class SoundBoard implements Feature, SoundLibrary.Listener {
    private static final String PREFIX = "everyday.sounds.";
    public static final Setting<String> MODE = Setting.choice(PREFIX + "mode", "normal", "normal", "built_in", "off");
    public static final Setting<Long> VOLUME = Setting.wholeNumber(PREFIX + "volume", 100, 0, 100).main();
    public static final Setting<String> PING = Setting.text(PREFIX + "ping", "");
    public static final Setting<String> LEVEL_UP = Setting.text(PREFIX + "level_up", "");
    public static final Setting<String> BELL = Setting.text(PREFIX + "bell", "");
    public static final Setting<String> RARE = Setting.text(PREFIX + "rare", "");
    public static final Setting<String> WARNING = Setting.text(PREFIX + "warning", "");
    public static final Setting<String> HUGE = Setting.text(PREFIX + "huge", "");
    public static final Setting<String> MOB = Setting.text(PREFIX + "mob", "");
    public static final Setting<String> COINS = Setting.text(PREFIX + "coins", "");
    public static final Setting<String> ROUTES = Setting.text(PREFIX + "routes", "");
    /** Not a sound, but the same wish: to be called while another window is in front. */
    public static final Setting<Boolean> FLASH = Alerts.FLASH;
    public static final Setting<Boolean> WARN_MISSING = Setting.toggle(PREFIX + "warn_missing", true);

    private static final AcrossWarps<AtomicLong> NEXT_MESSAGE = new AcrossWarps<>(AtomicLong::new);

    /** What was last reported as invalid: a warp or a move of the volume slider says it no second time. */
    private static final AcrossWarps<AtomicReference<List<String>>> REPORTED =
            new AcrossWarps<>(() -> new AtomicReference<>(List.of()));
    private AtomicReference<List<String>> reported;
    private Settings settings;
    private SoundLibrary library;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<String> mode, last;
    private ValuePublisher<Long> files, routes, errors;

    @Override
    public void activate(FeatureContext context) {
        library = context.service(SoundLibrary.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        reported = REPORTED.of(values);
        var next = NEXT_MESSAGE.of(values);
        var clock = context.service(InstantSource.class);
        var party = context.service(Party.class);
        context.own(context.service(ChatFilter.class).onShown(context.featureId(), line -> {
            if (!line.startsWith("From ") || !settings.get(FLASH)) return;
            var message = ChatSenderPatterns.PRIVATE.compiled().matcher(line);
            if (!message.matches() || message.group("name").equalsIgnoreCase(party.localName().orElse(""))) return;
            long now = clock.millis();
            if (now < next.get()) return;
            next.set(now + 5_000);
            alerts.attention();
        }));
        mode = context.own(values.publish(ValueKey.of("sounds.mode", String.class)));
        last = context.own(values.publish(ValueKey.of("sounds.last", String.class)));
        files = context.own(values.publish(ValueKey.of("sounds.files", Long.class)));
        routes = context.own(values.publish(ValueKey.of("sounds.routes", Long.class)));
        errors = context.own(values.publish(ValueKey.of("sounds.route_errors", Long.class)));
        context.own(() -> library.configure(SoundSetup.DEFAULT));
        context.own(library.listen(this));
        for (Setting<?> setting : List.of(MODE, VOLUME, PING, LEVEL_UP, BELL, RARE, WARNING, HUGE, MOB, COINS, ROUTES, WARN_MISSING)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        files.set((long) library.files().size());
        configure();
    }

    private void configure() {
        Map<String, SoundChoice> valid = new HashMap<>();
        List<String> invalid = new ArrayList<>();
        for (var setting : List.of(PING, LEVEL_UP, BELL, RARE, WARNING, HUGE, MOB, COINS)) {
            String spec = settings.get(setting);
            String key = "cue:" + setting.id().value().substring(PREFIX.length());
            if (!spec.isBlank()) SoundChoice.parse(spec).ifPresentOrElse(
                    choice -> valid.put(key, choice), () -> invalid.add(setting.id().value().substring(PREFIX.length()).replace('_', ' ')));
        }
        for (String entry : settings.get(ROUTES).split(";")) {
            if (entry.isBlank()) continue;
            int equals = entry.indexOf('=');
            String key = equals < 0 ? entry.strip() : entry.substring(0, equals).strip();
            if (equals < 0 || !validKey(key)) {
                invalid.add(key.isEmpty() ? entry : key);
                continue;
            }
            SoundChoice.parse(entry.substring(equals + 1)).ifPresentOrElse(
                    choice -> valid.put(key, choice), () -> invalid.add(key));
        }
        String selected = settings.get(MODE);
        library.configure(new SoundSetup(SoundLibrary.Mode.valueOf(selected.toUpperCase(Locale.ROOT)),
                settings.get(VOLUME) / 100.0, valid));
        mode.set(selected);
        routes.set((long) valid.size());
        errors.set((long) invalid.size());
        if (!reported.getAndSet(List.copyOf(invalid)).equals(invalid) && !invalid.isEmpty()) alerts.chat("Not used: the sound for " + String.join(", ", invalid) + ". Choose it again with /sbu sound");
    }

    private static boolean validKey(String key) {
        if (key.startsWith("rule:")) return !key.substring(5).isBlank() && key.length() <= 69;
        if (key.startsWith("cue:")) return SoundChoice.parse(key.substring(4)).flatMap(SoundChoice::cue)
                .filter(cue -> key.equals("cue:" + SoundChoice.of(cue).name())).isPresent();
        try {
            Id.of(key);
            return key.contains(".");
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    @Override public void played(SoundChoice choice) { last.set(choice.spec()); }

    @Override public void missing(String name, String route) {
        if (settings.get(WARN_MISSING)) alerts.chat("Cannot play " + name + ". Using the built-in sound.");
        triggers.fire(Id.of("sounds.missing"), Map.of("name", name, "route", route));
    }

    @Override public void initialized(long count) { files.set(count); }

    @Override public void rescanned(long count) {
        files.set(count);
        triggers.fire(Id.of("sounds.rescanned"), Map.of("files", count));
    }
}
