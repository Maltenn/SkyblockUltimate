package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Ritual;
import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Stage;
import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Verdict;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RegisterFeature(id = "everyday.griffin_check", islands = {"hub"})
public final class GriffinCheck implements Feature {
    private static final String PREFIX = "everyday.griffin_check.";
    public static final Setting<String> MIN_RARITY = Setting.text(PREFIX + "min_rarity", "LEGENDARY");
    public static final Setting<Long> GRACE = Setting.wholeNumber(PREFIX + "grace", 3, 0, 15);
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(PREFIX + "cooldown", 60, 10, 600);
    public static final Setting<Boolean> WARN_ON_READY = Setting.toggle(PREFIX + "warn_on_ready", false);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> HUD_ALWAYS = Setting.toggle(PREFIX + "hud_always", false).onlyIf(HUD);
    public static final Setting<String> EXTRA_SPADES = Setting.text(PREFIX + "extra_spades", "");

    private static final ValueKey<Boolean> PERK = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    private static final ValueKey<Boolean> KNOWN = ValueKey.of("mayor.known", Boolean.class);
    private static final ValueKey<String> BORROWED = ValueKey.of("mayor.jerry_mayor", String.class);
    private static final String RITUAL = "Mythological Ritual";
    private static final Setting<Boolean> PET_PANEL = Setting.toggle("everyday.pet.enabled", true);
    private record Card(String pet, String rarity, Verdict verdict, String minimum) {}
    private static final ValueKey<Card> CARD = ValueKey.of("everyday.griffin_check.card", Card.class);

    private final WarnGate gate = new WarnGate();
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Election election;
    private PetHistory history;
    private Alerts alerts;
    private Hud hud;
    private Triggers triggers;
    private Scheduler scheduler;
    private Subscription timer, expiry;
    private ValuePublisher<Boolean> active, held, ok;
    private ValuePublisher<String> rarity, verdict;
    private ValuePublisher<Card> card;
    private String server, profile;
    private boolean identified, observed, inactiveReply;
    private PetReading pet;
    private Long lastDig;
    private Verdict previous = Verdict.IDLE;
    /** The hotbar as last read, and which slots hold a spade: that check goes through the item's name. */
    private final SkyblockItem[] hotbar = new SkyblockItem[9];
    private final boolean[] spades = new boolean[9];
    private Pattern spadeName;
    private Set<String> extra = Set.of();
    private boolean ready;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        history = context.service(PetHistory.class);
        election = context.service(Election.class);
        alerts = context.service(Alerts.class);
        hud = context.service(Hud.class);
        triggers = context.service(Triggers.class);
        scheduler = context.scheduler();
        active = context.own(values.publish(ValueKey.of("diana.ritual_active", Boolean.class)));
        held = context.own(values.publish(ValueKey.of("diana.spade_held", Boolean.class)));
        ok = context.own(values.publish(ValueKey.of("diana.griffin_ok", Boolean.class)));
        rarity = context.own(values.publish(ValueKey.of("diana.griffin_rarity", String.class)));
        verdict = context.own(values.publish(ValueKey.of("diana.pet_verdict", String.class)));
        card = context.own(values.publish(CARD));

        extraSpades(settings.get(EXTRA_SPADES));
        server = values.get(SkyblockValues.SERVER).orElse(null);
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        Profiles.key(values)
                .ifPresent(key -> identify(key, false));
        context.on(ProfileChanged.class, change -> {
            String networkKey = Profiles.nameKey(values, change.current());
            if (change.previous().isPresent()) {
                identified = false;
                identify(networkKey, true);
            } else if (profile == null) identify(networkKey, false);
        });
        // A late network signal can change the fallback before the ID arrives.
        context.own(values.observe(SkyblockValues.ALPHA, network -> {
            if (network.orElse(false) && values.get(SkyblockValues.PROFILE_ID).isEmpty()) {
                Profiles.key(values).ifPresent(key -> identify(key, true));
            }
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(key -> {
            identify(key, identified && !key.equals(profile));
            identified = true;
        })));
        context.on(PetReading.class, this::accept);
        context.on(InventorySnapshot.class, snapshot -> {
            boolean corrected = spadeName != GriffinPatterns.SPADE.compiled();
            spadeName = GriffinPatterns.SPADE.compiled();
            for (int slot = 0; slot < hotbar.length; slot++) {
                var item = snapshot.slots().get(slot);
                if (!corrected && Objects.equals(item, hotbar[slot])) continue;
                hotbar[slot] = item;
                spades[slot] = item != null && GriffinJudge.spade(item, extra);
            }
            checkHotbar();
        });
        context.own(values.observe(SkyblockValues.SERVER, value -> value.ifPresent(next -> {
            if (server != null && !server.equals(next)) {
                gate.reset();
                previous = Verdict.IDLE;
                lastDig = null;
                refresh();
            }
            server = next;
        })));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> refresh()));
        context.own(values.observe(PERK, ignored -> electionChanged()));
        context.own(values.observe(KNOWN, ignored -> electionChanged()));
        context.own(values.observe(BORROWED, ignored -> electionChanged()));
        context.on(ElectionUpdated.class, ignored -> electionChanged());
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), GriffinPatterns.DUG, this::dug));
        context.own(chat.on(context.featureId(), GriffinPatterns.INACTIVE, ignored -> {
            lastDig = null;
            inactiveReply = true;
            refresh();
        }));
        for (Setting<?> setting : List.of(MIN_RARITY, GRACE, COOLDOWN, WARN_ON_READY, TITLE, SOUND, HUD, HUD_ALWAYS)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(settings.onChange(EXTRA_SPADES, this::extraSpades));
        context.own(hud.add(HudWidget.builder("everyday.griffin_check")
                .name("Griffin").placement(Placement.below(Id.of("everyday.pet"), 4))
                .takesTurns("world.diana_burrows", 30).rows(2)
                .show(Show.ALWAYS).content(GriffinCheck::content)
                .preview(CARD, new Card("Griffin", "Rare", Verdict.LOW_RARITY, "Legendary")).build()));
    }

    private void identify(String key, boolean switched) {
        profile = key;
        if (switched) {
            observed = false;
            gate.reset();
            previous = Verdict.IDLE;
            lastDig = null;
        }
        if (!observed) pet = history.last(key).orElse(null);
        else remember();
        refresh();
    }

    private void remember() {
        // The pet panel normally stores a richer merged reading. Cover sessions with it disabled.
        if (profile != null && !settings.get(PET_PANEL)) {
            history.remember(profile, pet);
        }
    }

    private void accept(PetReading fresh) {
        if (fresh.dismissed() && pet != null && !pet.dismissed() && !fresh.name().isEmpty()
                && !pet.name().equals(fresh.name())) return;
        if (pet == null || !pet.name().equals(fresh.name()) || pet.dismissed() != fresh.dismissed()
                || pet.rarity() != fresh.rarity()) gate.graceFrom(clock.millis());
        observed = true;
        pet = fresh;
        remember();
        refresh();
    }

    private void extraSpades(String ids) {
        extra = Arrays.stream(ids.split(",")).map(String::strip).filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        for (int slot = 0; slot < hotbar.length; slot++) {
            spades[slot] = hotbar[slot] != null && GriffinJudge.spade(hotbar[slot], extra);
        }
        checkHotbar();
    }

    private void checkHotbar() {
        ready = false;
        for (boolean spade : spades) ready |= spade;
        refresh();
    }

    private void electionChanged() {
        inactiveReply = false;
        refresh();
    }

    private Ritual ritual() {
        if (inactiveReply) return Ritual.INACTIVE;
        var flag = values.get(PERK);
        if (flag.orElse(false)) return Ritual.ACTIVE;
        var data = election.snapshot().orElse(null);
        if (data == null) return flag.isPresent() && values.get(KNOWN).orElse(true)
                ? Ritual.INACTIVE : Ritual.UNKNOWN;
        if (flag.isEmpty() && (data.perks().stream().anyMatch(p -> RITUAL.equalsIgnoreCase(p.name()))
                || data.minister().filter(m -> RITUAL.equalsIgnoreCase(m.perk().name())).isPresent())) {
            return Ritual.ACTIVE;
        }
        // The mayor publishes false for every missing perk before Jerry's turn is read.
        if ("Jerry".equalsIgnoreCase(data.name()) && values.get(BORROWED).orElse("").isBlank()) return Ritual.UNKNOWN;
        return Ritual.INACTIVE;
    }

    private void dug(TextMatch match) {
        long now = clock.millis();
        if (lastDig == null || now - lastDig >= 60_000) gate.graceFrom(now);
        lastDig = now;
        inactiveReply = false;
        refresh();
        triggers.fire(Id.of("diana.burrow_dug"), match.group("index") == null || match.group("length") == null
                ? Map.of() : Map.of("index", match.number("index"), "length", match.number("length")));
    }

    private void refresh() {
        if (!"hub".equals(values.get(SkyblockValues.ISLAND).orElse(""))) return;
        long now = clock.millis();
        boolean holding = values.get(SkyblockValues.HELD_ITEM).filter(i -> GriffinJudge.spade(i, extra)).isPresent();
        Rarity minimum = Rarity.parse(settings.get(MIN_RARITY)).orElse(Rarity.LEGENDARY);
        var result = GriffinJudge.judge(pet, minimum, ritual(), holding, ready, lastDig, now);
        Stage stage = result.stage();
        Verdict current = result.verdict();
        schedule(stage, now);
        String name = pet == null || pet.dismissed() ? "" : pet.name();
        Rarity tier = name.isEmpty() ? null : pet.rarity();
        String rank = tier == null ? "" : tier.name();
        String state = current.name().toLowerCase(Locale.ROOT);
        if (result.ritual() == Ritual.UNKNOWN) active.clear();
        else active.set(result.ritual() == Ritual.ACTIVE);
        held.set(holding);
        Verdict suitability = stage == Stage.IDLE ? GriffinJudge.petVerdict(pet, minimum) : current;
        if (suitability == Verdict.UNKNOWN_PET) ok.clear();
        else ok.set(suitability == Verdict.OK);
        if (tier != null && GriffinJudge.griffin(pet)) rarity.set(rank);
        else rarity.clear();
        verdict.set(state);
        if (settings.get(HUD) && stage != Stage.IDLE && (current != Verdict.OK || settings.get(HUD_ALWAYS))) {
            card.set(new Card(name, display(tier), current, display(minimum)));
        } else card.clear();

        boolean corrected = previous.bad() && current == Verdict.OK && stage == Stage.DIGGING;
        previous = current;
        if (gate.alert(current, stage, settings.get(WARN_ON_READY), settings.get(GRACE), settings.get(COOLDOWN), now)) {
            String message = switch (current) {
                case NO_PET -> "No Griffin pet: summon one to dig";
                case WRONG_PET -> "Wrong pet for burrows: " + name;
                case LOW_RARITY -> "Griffin is " + display(tier) + ": " + display(minimum) + " unlocks all creatures";
                default -> throw new IllegalStateException(state);
            };
            // The card under the scoreboard says the same.
            if (!settings.get(HUD) || !hud.switchedOn(Id.of("everyday.griffin_check"))) alerts.line(message, 3);
            if (settings.get(TITLE)) alerts.notice("PET:GRIFFIN", "Check your Griffin", 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            triggers.fire(Id.of("diana.wrong_pet"), Map.of("verdict", state, "pet", name, "rarity", rank,
                    "stage", stage.name().toLowerCase(Locale.ROOT)));
        } else if (corrected) {
            triggers.fire(Id.of("diana.griffin_ok"), Map.of("pet", name, "rarity", rank));
        }
    }

    private void schedule(Stage stage, long now) {
        if (stage != Stage.IDLE && timer == null) timer = scheduler.every(20, this::refresh);
        if (stage == Stage.IDLE && timer != null) {
            timer.close();
            timer = null;
        }
        // The proof can outlive digging. Withdraw it once without polling an idle player.
        if (lastDig != null && now - lastDig >= 600_000) lastDig = null;
        if (stage == Stage.IDLE && lastDig != null) {
            if (expiry == null) {
                int ticks = (int) Math.ceilDiv(lastDig + 600_000 - now, 50);
                expiry = scheduler.after(ticks, () -> {
                    expiry = null;
                    refresh();
                });
            }
        } else if (expiry != null) {
            expiry.close();
            expiry = null;
        }
    }

    private static String display(Rarity tier) {
        if (tier == null) return "";
        return tier.display().substring(0, 1) + tier.display().substring(1).toLowerCase(Locale.ROOT);
    }

    static Element content(ValueReader values) {
        Card view = values.get(CARD).orElse(null);
        if (view == null) return Element.EMPTY;
        Tone tone = view.verdict().bad() ? Tone.WARNING : Tone.NEUTRAL;
        String label = view.pet().isEmpty() ? view.verdict() == Verdict.NO_PET ? "None" : "Unknown"
                : (view.rarity().isEmpty() ? "" : view.rarity() + " ") + view.pet();
        return Ui.card(Ui.header("Pet", Ui.value(label, tone)), List.of(
                view.verdict() == Verdict.OK ? Element.EMPTY : Ui.row("Needs", view.minimum() + " Griffin"),
                view.verdict() == Verdict.UNKNOWN_PET ? Ui.hint("Open your pets menu to read the rarity") : Element.EMPTY));
    }
}
