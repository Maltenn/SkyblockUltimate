package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.features.garden.PestWarpChoice.Spawn;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Publishes a destination only: a plot with pests, or the way back to the farm once they are gone. Command keys own all
 * input and sending, one command for each press.
 */
@RegisterFeature(id = "garden.pest_warp", islands = {"garden"}, ownOnly = true)
public final class PestWarp implements Feature {
    private static final String ID = "garden.pest_warp";
    public static final Setting<String> TARGET = Setting.choice(ID + ".target", "latest", "latest", "nearest", "most");
    public static final Setting<Boolean> SKIP_SINGLE = Setting.toggle(ID + ".skip_single", false);
    public static final Setting<Boolean> HINT = Setting.toggle(ID + ".hint", true);
    public static final ValueKey<String> PLOT = ValueKey.of(ID, String.class);
    public static final ValueKey<Long> PESTS = ValueKey.of(ID + "_pests", Long.class);
    public static final ValueKey<String> WHY = ValueKey.of(ID + "_why", String.class);
    /** The warp back to the Garden spawn, only after a trip to pests that has nothing left to do. */
    public static final ValueKey<String> BACK = ValueKey.of(ID + "_back", String.class);
    static final ValueKey<Boolean> HINT_BACK = ValueKey.of(ID + "_back_hint", Boolean.class);
    static final ValueKey<String> HINT_PLOT = ValueKey.of(ID + "_hint", String.class);

    /** What the ten command keys do: the command of each and its conditions, as {@code /sbu key} saves them. */
    private static final List<Setting<String>> KEY_TEXTS = IntStream.rangeClosed(1, 10).boxed()
            .flatMap(n -> Stream.of("command", "when").map(part -> Setting.text("keybinds.key_" + n + "." + part, "")))
            .toList();

    private final List<Spawn> history = new ArrayList<>();
    private FeatureContext context;
    private InstantSource clock;
    private Values values;
    private Settings settings;
    private ValuePublisher<String> plot;
    private ValuePublisher<String> hint;
    private ValuePublisher<String> why;
    private ValuePublisher<Long> pests;
    private long moment;
    private boolean visible;
    private boolean sampled;
    private List<PestFinder.Plot> previous = List.of();
    private Subscription expiry;
    private long scheduled = Long.MAX_VALUE;
    private String server;
    private String profile;
    private PestWarpChoice last;
    private final PestTrip trip = new PestTrip();
    private PlayerPosition player;
    private ValuePublisher<String> back;
    private ValuePublisher<Boolean> backHint;
    private boolean offered;
    /** Whether a command key uses the way back. */
    private boolean keyed;

    @Override
    public void activate(FeatureContext ctx) {
        GardenReadings.PESTS.join(ctx);
        context = ctx;
        clock = ctx.service(InstantSource.class);
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        plot = ctx.own(values.publish(PLOT));
        pests = ctx.own(values.publish(PESTS));
        why = ctx.own(values.publish(WHY));
        hint = ctx.own(values.publish(HINT_PLOT));
        back = ctx.own(values.publish(BACK));
        backHint = ctx.own(values.publish(HINT_BACK));
        player = ctx.service(PlayerPosition.class);
        trip.forget();
        offered = false;
        for (var text : KEY_TEXTS) ctx.own(settings.onChange(text, ignored -> {
            keyed = keyed();
            updateHint();
        }));
        keyed = keyed();
        ctx.on(BlockBroken.class, event -> {
            if (CropBlocks.crop(event.block()).isEmpty()) return;
            trip.crop(event.position());
            if (offered) updateBack();
        });
        ctx.scheduler().every(10, () -> {
            player.feet().ifPresent(feet -> trip.at(feet, offered, barnPests()));
            updateBack();
        });
        ctx.on(MobsUpdated.class, event -> {
            if (event.self().isEmpty()) leave();
        });
        // Without an entity consumer the next network sample can signal a transfer.
        ctx.on(ConnectionSample.class, sample -> {
            if (sampled && sample.fresh()) leave();
            sampled = true;
        });
        server = values.get(SkyblockValues.SERVER).orElse("");
        ctx.own(values.observe(SkyblockValues.SERVER, id -> {
            if (!server.isEmpty()) leave();
            server = id.orElse("");
        }));
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // The first id comes seconds after the tab list and the offline spawn line. Both belong to it,
            // and with eight pests the widget may not change again all visit.
            if (id.isEmpty()) return;
            if (!profile.isEmpty() && !profile.equals(id.get())) leave();
            profile = id.get();
        }));
        ctx.own(values.observe(Pests.ALIVE, count -> {
            if (count.orElse(-1L) == 0) reset();
        }));
        ctx.own(values.observe(PestFinder.ROUTE, ignored -> refresh()));
        ctx.own(values.observe(SkyblockValues.AREA, ignored -> refresh()));
        ctx.own(settings.onChange(TARGET, ignored -> refresh()));
        ctx.own(settings.onChange(SKIP_SINGLE, ignored -> refresh()));
        ctx.own(settings.onChange(HINT, ignored -> updateHint()));
        GardenTab.watch(ctx, "Pests", widget -> {
            boolean changed = visible != widget.isPresent();
            visible = widget.isPresent();
            if (visible && values.get(Pests.ALIVE).orElse(-1L) == 0) reset();
            else if (changed) refresh();
        });
        var chat = ctx.service(ChatPatterns.class);
        ctx.own(chat.on(ctx.featureId(), PestWarpPatterns.SPAWN, m -> {
            String name = Objects.requireNonNullElse(m.group("plot"), "barn");
            spawn(List.of(name), m.group("amount").equals("A") ? 1 : m.number("amount"));
        }));
        ctx.own(chat.on(ctx.featureId(), PestWarpPatterns.OFFLINE, m ->
                spawn(List.of(m.group("plots").replace(" and ", ",").split(",")), 1)));
    }

    /** A key set to {@code plottp} alone sends nothing without pests, so the card must not promise the way back. */
    private boolean keyed() {
        return KEY_TEXTS.stream().anyMatch(text -> settings.get(text).contains("{" + BACK.id() + "}"));
    }

    private boolean barnPests() {
        return history.stream().anyMatch(spawn -> spawn.name().equals("barn")) || values.get(PestFinder.ROUTE)
                .filter(route -> route.plots().stream().anyMatch(plot -> PestWarpChoice.matches(plot, "barn"))).isPresent();
    }

    private void leave() {
        trip.forget();
        reset();
        updateBack();
    }

    private void reset() {
        visible = false;
        previous = List.of();
        history.clear();
        publish(null);
        cancelExpiry();
    }

    private void spawn(List<String> names, long amount) {
        long now = clock.millis();
        moment++;
        for (String raw : names) {
            String name = PestWarpChoice.normalize(raw);
            if (!PestWarpChoice.usable(name)) continue;
            history.removeIf(s -> s.name().equals(name));
            history.add(new Spawn(name, amount, moment, now));
        }
        refresh();
    }

    private void cancelExpiry() {
        if (expiry != null) expiry.close();
        expiry = null;
        scheduled = Long.MAX_VALUE;
    }

    private void refresh() {
        var route = visible ? values.get(PestFinder.ROUTE).orElse(null) : null;
        List<PestFinder.Plot> plots = route == null ? List.of() : route.plots();
        long now = clock.millis();
        long deadline = Long.MAX_VALUE;
        for (var it = history.iterator(); it.hasNext();) {
            Spawn s = it.next();
            if (plots.stream().anyMatch(p -> PestWarpChoice.matches(p, s.name()))) continue;
            // Grace covers a late first listing, never a confirmed plot being cleared.
            if (route != null && previous.stream().anyMatch(p -> PestWarpChoice.matches(p, s.name()))) {
                it.remove();
                continue;
            }
            long until = s.at() + (route == null ? 60_000 : 5_000);
            if (until <= now) it.remove();
            else deadline = Math.min(deadline, until);
        }
        previous = plots;
        if (deadline != scheduled) {
            cancelExpiry();
            scheduled = deadline;
            if (deadline != Long.MAX_VALUE) {
                expiry = context.scheduler().after((int) ((deadline - now + 49) / 50), () -> {
                    scheduled = Long.MAX_VALUE;
                    expiry = null;
                    refresh();
                });
            }
        }
        var area = SprayPatterns.PLOT.compiled().matcher(values.get(SkyblockValues.AREA).orElse(""));
        String here = area.matches() ? area.group("plot") : route == null ? "" : route.here();
        if (values.get(SkyblockValues.AREA).map(PestWarpChoice::normalize).orElse("").equals("barn")) here = "barn";
        publish(PestWarpChoice.pick(plots, PestWarpChoice.normalize(here), history,
                settings.get(TARGET), settings.get(SKIP_SINGLE)));
    }

    private void publish(PestWarpChoice next) {
        if (next != null) trip.call();
        if (Objects.equals(last, next)) return;
        boolean ready = last == null;
        last = next;
        if (next == null) {
            plot.clear();
            pests.clear();
            why.clear();
        } else {
            plot.set(next.plot());
            pests.set(next.pests());
            why.set(next.why());
        }
        updateHint();
        updateBack();
        if (ready && next != null) {
            context.service(Triggers.class).fire(Id.of(ID + "_ready"),
                    Map.of("plot", next.plot(), "pests", next.pests(), "why", next.why()));
        }
    }

    private void updateHint() {
        if (last != null && settings.get(HINT)) hint.set(last.plot());
        else hint.clear();
        if (offered && keyed && settings.get(HINT)) backHint.set(true);
        else backHint.clear();
    }

    /** Whether no pest is left that the key would go to, by what the tab list says. Without it nothing is certain. */
    private boolean cleared() {
        if (last != null) return false;
        long alive = values.get(Pests.ALIVE).orElse(-1L);
        if (alive == 0) return true;
        if (alive < 0 || !visible || !settings.get(SKIP_SINGLE)) return false;
        var plots = values.get(PestFinder.ROUTE).map(PestFinder.Route::plots).orElse(List.of());
        return !plots.isEmpty() && plots.stream().allMatch(plot -> !plot.standing() && plot.exact() && plot.pests() == 1);
    }

    private void updateBack() {
        boolean cleared = cleared();
        if (cleared) trip.done();
        boolean now = cleared && trip.away();
        if (now == offered) return;
        offered = now;
        if (now) back.set("garden");
        else back.clear();
        updateHint();
    }
}
