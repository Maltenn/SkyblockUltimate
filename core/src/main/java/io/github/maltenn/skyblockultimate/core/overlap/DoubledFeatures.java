package io.github.maltenn.skyblockultimate.core.overlap;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.overlap.Overlaps.Found;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Tells the player once per other mod that both do the same things, and remembers what they turned off here
 * because of it, to offer it back when nobody does it any more. Never switches anything by itself.
 */
public final class DoubledFeatures {
    public static final Id FEATURE = Id.of("sbu.other_mods");
    public static final String COMMAND = "/sbu doubles";
    /** Not choices, so not among the settings: the mods already named in chat, and what went off because of which. */
    static final Setting<String> TOLD = Setting.text(FEATURE + ".told", "");
    static final Setting<String> OFF = Setting.text(FEATURE + ".off", "");
    private static final String BACK = "back";
    /** After joining, when the first rush of messages is over; later than the update notice. */
    private static final int WAIT = 500;

    /** Writes the line into the player's chat with a button behind it. */
    @FunctionalInterface
    public interface Say {
        void line(String text, String button, String command);
    }

    /**
     * One of ours that another mod does too, or did.
     *
     * @param theirs such as "SkyHanni: Chest Value"
     * @param part ours does more than any of theirs, so it only goes off by its own switch
     */
    public record Doubled(String feature, List<String> theirs, boolean gone, boolean part) {}

    private final Supplier<Kernel> kernel;
    private final Supplier<Found> read;
    private final Executor io;
    private final Say say;
    private final Predicate<Id> cardShown;

    /** @param read looks at the other mods' settings; called on {@code io}, and on the client thread for the page
     *  @param cardShown whether the player has a card on the screen */
    public DoubledFeatures(Supplier<Kernel> kernel, Supplier<Found> read, Executor io, Say say, Predicate<Id> cardShown) {
        this.kernel = kernel;
        this.read = read;
        this.io = io;
        this.say = say;
        this.cardShown = cardShown;
    }

    public FeatureDescriptor feature() {
        return new FeatureDescriptor(FEATURE, Scope.always(), RulesRating.SAFE, true,
                () -> context -> new Activation(context).start(), List::of);
    }

    /** What is there now, by reading the files again: the player may just have changed something over there. */
    public List<Doubled> now() {
        return list(read.get());
    }

    public Found found() {
        return read.get();
    }

    List<Doubled> list(Found found) {
        var remembered = remembered();
        var theirs = new LinkedHashMap<String, List<String>>();
        var whole = new HashSet<String>();
        for (Overlaps.Row row : Overlaps.table()) {
            if (toggle(row.feature()) == null || !found.does(row.mod(), row.feature()).orElse(false)) continue;
            if (isOn(row.feature()) && (!row.card() || cardShown.test(Id.of(row.feature()))) || remembered.containsKey(row.feature())) {
                if (!row.part()) whole.add(row.feature());
                theirs.computeIfAbsent(row.feature(), id -> new ArrayList<>()).add(row.mod().title + ": " + row.name());
            }
        }
        var out = new ArrayList<Doubled>();
        theirs.forEach((feature, names) -> out.add(new Doubled(feature, List.copyOf(names), false, !whole.contains(feature))));
        remembered.forEach((feature, mods) -> {
            if (theirs.containsKey(feature) || toggle(feature) == null || isOn(feature)) return;
            // Only what is known: a switch they renamed is no reason to say they stopped.
            if (mods.stream().allMatch(mod -> found.does(mod, feature).equals(Optional.of(false)))) {
                out.add(new Doubled(feature, mods.stream().map(m -> m.title
                        + (found.mods().contains(m) ? ": off" : " is gone")).toList(), true, false));
            }
        });
        return List.copyOf(out);
    }

    /** Turns ours on or off for good, and keeps why it is off. */
    public void set(List<Doubled> rows, boolean on, Found found) {
        var remembered = remembered();
        for (Doubled row : rows) {
            Setting<Boolean> toggle = toggle(row.feature());
            if (toggle == null || isOn(row.feature()) == on) continue;
            if (on) {
                remembered.remove(row.feature());
            } else if (!row.gone()) {
                var mods = found.mods().stream().filter(m -> found.does(m, row.feature()).orElse(false)).toList();
                if (!mods.isEmpty()) remembered.put(row.feature(), mods);
            }
            kernel.get().settings().set(toggle, on);
        }
        keep(remembered);
        kernel.get().features().refresh();
    }

    public boolean isOn(String feature) {
        Setting<Boolean> toggle = toggle(feature);
        return toggle != null && kernel.get().settings().get(toggle);
    }

    private Setting<Boolean> toggle(String feature) {
        for (var module : kernel.get().modules()) {
            for (var descriptor : module.features()) {
                if (descriptor.id().value().equals(feature)) {
                    return Setting.toggle(feature + ".enabled", descriptor.enabledByDefault());
                }
            }
        }
        return null;
    }

    /** What the player turned off on the page, with the mods that did it then: {@code skyhanni+sbo=items.anvil,...}. */
    private Map<String, List<OtherMod>> remembered() {
        var out = new LinkedHashMap<String, List<OtherMod>>();
        for (String entry : kernel.get().settings().get(OFF).split(",")) {
            int eq = entry.indexOf('=');
            if (eq < 1) continue;
            var mods = new ArrayList<OtherMod>();
            for (String id : entry.substring(0, eq).split("\\+")) OtherMod.of(id).ifPresent(mods::add);
            String feature = entry.substring(eq + 1);
            // Turned on again since, here or in the settings: when it goes off next, that is for another reason.
            if (!mods.isEmpty() && !isOn(feature)) out.put(feature, List.copyOf(mods));
        }
        return out;
    }

    private void keep(Map<String, List<OtherMod>> remembered) {
        kernel.get().settings().set(OFF, remembered.entrySet().stream()
                .map(e -> e.getValue().stream().map(m -> m.id).collect(Collectors.joining("+")) + "=" + e.getKey())
                .collect(Collectors.joining(",")));
    }

    private Set<String> told() {
        var out = new LinkedHashSet<String>();
        for (String id : kernel.get().settings().get(TOLD).split(",")) if (!id.isEmpty()) out.add(id);
        return out;
    }

    /** One line for mods not named before, or for what nobody does any more. A mod that went is named again when it returns. */
    void tell(Found found) {
        keep(remembered());
        var told = told();
        told.removeIf(id -> OtherMod.of(id).filter(m -> !found.mods().contains(m)).isPresent());
        var all = list(found);
        var back = all.stream().filter(Doubled::gone).toList();
        var fresh = found.mods().stream().filter(m -> !told.contains(m.id)).toList();
        var on = all.stream().filter(d -> !d.gone() && isOn(d.feature())
                && fresh.stream().anyMatch(m -> found.does(m, d.feature()).orElse(false))).toList();
        if (back.isEmpty()) told.remove(BACK);
        if (!on.isEmpty()) {
            var mods = fresh.stream().filter(m -> on.stream().anyMatch(d -> found.does(m, d.feature()).orElse(false))).toList();
            mods.forEach(m -> told.add(m.id));
            String who = mods.stream().map(m -> m.title).collect(Collectors.joining(" and "));
            say.line(who + (mods.size() > 1 ? " do " : " does ") + things(on.size()) + " we do too", "Choose", COMMAND);
        } else if (!back.isEmpty() && told.add(BACK)) {
            say.line("You turned off " + things(back.size()) + " because another mod did it. It no longer does", "Choose", COMMAND);
        }
        kernel.get().settings().set(TOLD, String.join(",", new TreeSet<>(told)));
    }

    private static String things(int count) {
        return count == 1 ? "1 thing" : count + " things";
    }

    private final class Activation {
        private final FeatureContext context;
        private Subscription step;
        private CompletableFuture<Found> pending;
        private boolean done;

        Activation(FeatureContext context) {
            this.context = context;
        }

        void start() {
            var values = context.service(Values.class);
            context.own(values.observe(SkyblockValues.ISLAND, island -> location(island.isPresent())));
            location(values.get(SkyblockValues.ISLAND).isPresent());
        }

        private void location(boolean present) {
            if (present) keep(remembered());
            if (done) return;
            if (!present && step != null) {
                step.close();
                step = null;
            } else if (present && step == null) {
                step = context.scheduler().after(WAIT, () -> {
                    if (pending == null) pending = CompletableFuture.supplyAsync(read, io);
                    step = context.scheduler().every(5, this::look);
                });
            }
        }

        private void look() {
            if (!pending.isDone()) return;
            done = true;
            step.close();
            if (!pending.isCompletedExceptionally()) tell(pending.join());
        }
    }
}
