package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.COOLDOWNS;
import static io.github.maltenn.skyblockultimate.features.everyday.AbilityLoreTest.item;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AbilityCooldownsTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private final List<Map<String, Object>> used = new ArrayList<>();
    private final List<Map<String, Object>> ready = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().services().get(Settings.class);
        settings.set(AbilityCooldowns.SOUND, true);
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("cooldowns.used"), used::add);
        game.services().triggers().listen(Id.of("cooldowns.ready"), ready::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void advance(long millis) {
        now = now.plusMillis(millis);
        game.ticks(2);
    }

    private void cast(String name, int seconds) {
        held.set(item("Ability: " + name + "  RIGHT CLICK", "Mana Cost: 50", "Cooldown: " + seconds + "s"));
        game.accept(new Facts.Chat(GameText.of("-50 Mana (" + name + ")"), true));
    }

    private void click(SkyblockItem stack) {
        held.set(stack);
        game.kernel().events().post(new ItemUsed(stack, new Vec3(0, 0, 0), new Vec3(0, 0, 1), now.toEpochMilli()));
    }

    private void sound(float pitch) {
        game.kernel().events().post(new SoundHeard("minecraft:entity.enderman.teleport", pitch, 1,
                new Vec3(3, 64, 3), false, now.toEpochMilli()));
    }

    /** Lore: live recording. The action bar has no mana line for this pull any more, only the sound tells. */
    @Test
    void gravityStormStartsFromItsSound() {
        sound(0.61904764f);
        assertTrue(used.isEmpty(), "no wand in hand");
        held.set(ItemReader.read(Map.of("id", "GYROKINETIC_WAND"), "Gyrokinetic Wand", List.of(
                "Ability: Gravity Storm LEFT CLICK", "Soulflow Cost: 10", "Mana Cost: 1,200", "Cooldown: 30s", "",
                "Ability: Cells Alignment RIGHT CLICK", "Soulflow Cost: 5", "Mana Cost: 220", "Cooldown: 10s"), 1).orElseThrow());
        sound(0.6984127f);
        assertTrue(used.isEmpty(), "the wormhole's pitch");
        sound(0.61904764f);
        game.accept(new Facts.Chat(GameText.of("-1200 Mana (Gravity Storm)"), true));
        advance(5000);
        sound(0.61904764f);
        assertEquals(List.of(Map.of("ability", "Gravity Storm", "item", "GYROKINETIC_WAND", "seconds", 30.0)), used);
        assertEquals(30000, values.get(COOLDOWNS).orElseThrow().entries().getFirst().readyMillis());
        held.clear();
        advance(26000);
        sound(0.61904764f);
        assertEquals(1, used.size());
        assertEquals(1, ready.size());
    }

    @Test
    void confirmsPublishesAndAlertsOnce() {
        settings.set(AbilityCooldowns.TITLE, true);
        cast("Ice Spray", 10);
        assertEquals(1L, values.get(AbilityCooldowns.ACTIVE).orElseThrow());
        assertEquals("Ice Spray", values.get(AbilityCooldowns.NEXT_NAME).orElseThrow());
        assertEquals(List.of(Map.of("ability", "Ice Spray", "item", "TEST_WAND", "seconds", 10.0)), used);
        var state = values.get(COOLDOWNS).orElseThrow();
        assertEquals(10000, state.forItem("TEST_WAND").orElseThrow().readyMillis());
        advance(9900);
        assertTrue(ready.isEmpty());
        advance(200);
        assertTrue(values.get(COOLDOWNS).orElseThrow().entries().isEmpty());
        assertTrue(AbilityCooldowns.content(values).toString().contains("Ready"));
        advance(1000);
        assertEquals(Element.EMPTY, AbilityCooldowns.content(values));
        assertEquals(List.of(Map.of("ability", "Ice Spray", "item", "TEST_WAND")), ready);
        assertEquals(List.of("title Ice Spray ready", "sound PING"), game.alerts());
    }

    @Test
    void earlyConfirmationClosesOneCycleAndPublishesTheLearnedDeadline() {
        cast("Blink", 2);
        game.accept(new Facts.Chat(GameText.of("other"), true));
        advance(1600);
        cast("Blink", 2);
        assertEquals(2, used.size());
        assertEquals(1, ready.size());
        assertEquals(3200, values.get(COOLDOWNS).orElseThrow().entries().getFirst().readyMillis());
        assertFalse(AbilityCooldowns.content(values).toString().contains("Ready"));
        advance(1600);
        assertEquals(2, ready.size());
        advance(1000);
        assertEquals(2, ready.size());
    }

    @Test
    void aMageWaitsTheFullTimeForWitherShield() {
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dungeon", null));
        values.publish(ValueKey.of("dungeon.team_mage_reduction", Long.class)).set(50L);
        cast("Wither Shield", 10);
        cast("Ice Spray", 10);
        var entries = values.get(COOLDOWNS).orElseThrow().entries();
        assertEquals(10000, entries.stream().filter(e -> e.ability().equals("Wither Shield")).findFirst().orElseThrow().readyMillis());
        assertEquals(5000, entries.stream().filter(e -> e.ability().equals("Ice Spray")).findFirst().orElseThrow().readyMillis());
    }

    @Test
    void clicksRequirePlainRightClickNoManaAndEnabledDetection() {
        click(item("Ability: Test RIGHT CLICK", "Mana Cost: 45\uE003", "Cooldown: 3s"));
        click(item("Ability: Test SNEAK RIGHT CLICK", "Cooldown: 3s"));
        cast("Instant Transmission", 0);
        var leap = item("Ability: Spirit Leap RIGHT CLICK", "Cooldown: 3s");
        settings.set(AbilityCooldowns.CLICK_DETECTION, false);
        click(leap);
        assertTrue(used.isEmpty());
        settings.set(AbilityCooldowns.CLICK_DETECTION, true);
        settings.set(AbilityCooldowns.TITLE, true);
        click(leap);
        advance(2800);
        click(leap);
        advance(200);
        assertEquals(1, used.size());
        assertEquals(1, ready.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void correctsLearnsResetsAndRecoversMissedCharge() {
        cast("Fire Veil", 10);
        advance(1000);
        game.accept(new Facts.Chat(GameText.of("This ability is on cooldown for 4s."), false));
        assertEquals(4.0, values.get(AbilityCooldowns.NEXT_SECONDS).orElseThrow());
        assertEquals(5000, values.get(COOLDOWNS).orElseThrow().entries().getFirst().readyMillis());
        assertEquals(1, used.size());
        assertEquals("Fire Veil=5.0", settings.get(AbilityCooldowns.LEARNED));
        game.kernel().events().post(new ProfileChanged(Optional.of("Pear"), "Banana"));
        assertEquals("", settings.get(AbilityCooldowns.LEARNED));
        assertEquals(0L, values.get(AbilityCooldowns.ACTIVE).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("No more charges, next one in 1.5s!"), false));
        assertEquals(1.5, values.get(AbilityCooldowns.NEXT_SECONDS).orElseThrow());
        assertTrue(values.get(COOLDOWNS).orElseThrow().forItem("TEST_WAND").isPresent());
        game.accept(new Facts.Location("lobby1", "LOBBY", null, null, null));
        assertTrue(values.get(COOLDOWNS).isEmpty());
        advance(2000);
        assertTrue(ready.isEmpty());
    }

    @Test
    void pickaxeIsDisplayOnlyAndCanBeRemoved() {
        values.publish(ValueKey.of("mining.ability", String.class)).set("Pickobulus");
        values.publish(ValueKey.of("mining.ability_left", Long.class)).set(15L);
        assertTrue(AbilityCooldowns.content(values).toString().contains("Pickobulus"));
        assertTrue(values.get(COOLDOWNS).orElseThrow().entries().isEmpty());
        settings.set(AbilityCooldowns.INCLUDE_PICKAXE, false);
        assertEquals(Element.EMPTY, AbilityCooldowns.content(values));
        assertTrue(used.isEmpty());
    }

    private static final String EGG = "You laid an egg!";

    private ValuePublisher<SkyblockItem> helmet;

    private ValuePublisher<SkyblockItem> wear(String id) {
        if (helmet == null) helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        helmet.set(ItemReader.read(Map.of("id", id), "Hat", List.of(), 1).orElseThrow());
        return helmet;
    }

    private void say(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private ChatFilter.Decision shown(String line) {
        return game.services().chatFilter().decide(line);
    }

    @Test
    void eggRunsFiveSecondsAndIsReadyOnce() {
        settings.set(AbilityCooldowns.TITLE, true);
        wear("CHICKEN_HEAD");
        assertEquals(Element.EMPTY, AbilityCooldowns.content(values));
        say(EGG);
        assertEquals(List.of(Map.of("ability", "Egg", "item", "CHICKEN_HEAD", "seconds", 5.0)), used);
        assertEquals("Egg", values.get(AbilityCooldowns.NEXT_NAME).orElseThrow());
        assertEquals(5.0, values.get(AbilityCooldowns.NEXT_SECONDS).orElseThrow());
        assertTrue(AbilityCooldowns.content(values).toString().contains("Egg"));
        advance(4900);
        assertTrue(ready.isEmpty());
        advance(100);
        assertEquals(List.of(Map.of("ability", "Egg", "item", "CHICKEN_HEAD")), ready);
        advance(1000);
        assertEquals(Element.EMPTY, AbilityCooldowns.content(values));
        advance(20000);
        assertEquals(1, ready.size());
        assertEquals("", settings.get(AbilityCooldowns.LEARNED));
        // Five seconds is below alert_min_seconds (10), so title and sound stay out of it.
        assertEquals(List.of(), game.alerts());
    }

    @Test
    void eggAlertsOnceThePlayerLowersTheMinimum() {
        settings.set(AbilityCooldowns.ALERT_MIN_SECONDS, 5L);
        wear("CHICKEN_HEAD");
        say(EGG);
        advance(5000);
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test
    void eggCountsOnlyWithTheHeadKnownToBeWorn() {
        say(EGG);
        wear("FROG_MASK");
        say(EGG);
        helmet.clear();
        say(EGG);
        assertTrue(used.isEmpty());
        assertEquals(0L, values.get(AbilityCooldowns.ACTIVE).orElseThrow());
    }

    @Test
    void anotherEggStartsOver() {
        wear("CHICKEN_HEAD");
        say(EGG);
        advance(6000);
        say(EGG);
        assertEquals(2, used.size());
        assertEquals(1, ready.size());
        // The line is proof, so an egg that comes early restarts the timer too.
        advance(3000);
        say(EGG);
        assertEquals(3, used.size());
        assertEquals(2, ready.size());
        assertEquals(5.0, values.get(AbilityCooldowns.NEXT_SECONDS).orElseThrow());
        advance(5000);
        assertEquals(3, ready.size());
        assertEquals("", settings.get(AbilityCooldowns.LEARNED));
    }

    @Test
    void quotedEggIsNeitherTimedNorHidden() {
        settings.set(AbilityCooldowns.HIDE_EGG_CHAT, true);
        wear("CHICKEN_HEAD");
        for (String line : List.of("[MVP+] Pear: You laid an egg!", "Party > Pear: You laid an egg!",
                "From Pear: You laid an egg!", "You laid an egg! nice")) {
            say(line);
            assertEquals(ChatFilter.Decision.KEEP, shown(line), line);
        }
        assertTrue(used.isEmpty());
    }

    @Test
    void hidesTheEggLineOnlyWhenAskedAndWorn() {
        wear("CHICKEN_HEAD");
        assertEquals(ChatFilter.Decision.KEEP, shown(EGG));
        settings.set(AbilityCooldowns.HIDE_EGG_CHAT, true);
        assertEquals(ChatFilter.Decision.HIDE, shown(EGG));
        say(EGG);
        assertEquals(1, used.size());
        helmet.clear();
        assertEquals(ChatFilter.Decision.KEEP, shown(EGG));
        wear("CHICKEN_HEAD");
        assertEquals(ChatFilter.Decision.HIDE, shown(EGG));
        settings.set(AbilityCooldowns.HIDE_EGG_CHAT, false);
        assertEquals(ChatFilter.Decision.KEEP, shown(EGG));
    }

    @Test
    void warpStartsNoEggTimer() {
        wear("CHICKEN_HEAD");
        game.warp("mini2", "hub", "Apple", "11111111-2222-3333-4444-555555555555");
        advance(100);
        assertEquals(0L, values.get(AbilityCooldowns.ACTIVE).orElseThrow());
        assertEquals(Element.EMPTY, AbilityCooldowns.content(values));
        wear("CHICKEN_HEAD");
        say(EGG);
        assertEquals(1, used.size());
        game.warp("mini3", "garden", "Apple", "11111111-2222-3333-4444-555555555555");
        advance(6000);
        assertEquals(1, used.size());
        assertTrue(ready.isEmpty());
        assertEquals(Element.EMPTY, AbilityCooldowns.content(values));
    }

    @Test
    void displayFiltersDoNotSuppressRuleEvents() {
        settings.set(AbilityCooldowns.MAX_ROWS, 1L);
        cast("Long", 20);
        cast("Short", 10);
        String card = AbilityCooldowns.content(values).toString();
        assertTrue(card.contains("Short") && card.contains("+1 more"));
        assertFalse(card.contains("Long"));
        settings.set(AbilityCooldowns.MIN_SECONDS, 30L);
        assertEquals(Element.EMPTY, AbilityCooldowns.content(values));
        advance(21000);
        assertEquals(2, ready.size());
        assertEquals(List.of("sound PING", "sound PING"), game.alerts());
    }
}
