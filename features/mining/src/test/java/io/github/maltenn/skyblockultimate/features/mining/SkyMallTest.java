package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SkyMallTest {
    @Test
    void readsWrappedGoblinBullet() {
        menu("Your Current Effect", "■ 10x chance to find Golden and", "Diamond Goblins.", "ENABLED");
        assertEquals("goblins", get(SkyMall.BUFF));
    }

    private static final String HEADER = "New day! Your Sky Mall buff changed!";
    private static final String LOTTERY = "New day! Your Lottery buff changed!";
    private static final String RARE = "New buff: Gain 5x Titanium drops.";
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final Instant NEXT = SkyblockCalendar.startOfDay(200001);

    @TempDir Path folder;
    private Instant now = NEXT.minusSeconds(742);
    private ReplayHarness harness;
    private Values values;

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        island(MiningTab.DWARVEN_MINES);
    }

    private void island(String island) {
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void menu(String... lore) {
        harness.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Mountain"), 54));
        SlotItem item = new SlotItem(1, "minecraft:stone", null, 1, GameText.of("Sky Mall"),
                Arrays.stream(lore).map(GameText::of).toList());
        harness.accept(new Facts.MenuContents(1, List.of(item)));
    }

    private List<Map<String, Object>> listen(String suffix) {
        List<Map<String, Object>> events = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.sky_mall_" + suffix), events::add);
        return events;
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    @Test
    void headersDisambiguateEvenOverlappingWording() {
        var changes = listen("changed");
        assertEquals(742L, get(SkyMall.LEFT));
        chat(HEADER);
        chat("New buff: Gain +100 ⸕ Mining Speed.");
        assertEquals("active", get(SkyMall.STATE));
        assertEquals("+100 ⸕ Mining Speed", get(SkyMall.LABEL));
        assertEquals(true, get(SkyMall.SHOW));
        chat(LOTTERY);
        chat(RARE);
        assertEquals("speed", get(SkyMall.BUFF));
        assertEquals(List.of(Map.of("buff", "speed", "text", "+100 ⸕ Mining Speed",
                "wanted", false, "source", "chat")), changes);
        chat("New buff: Gain +20 Helix Fortune.");
        assertEquals("speed", get(SkyMall.BUFF));
        chat(LOTTERY);
        now = now.plusMillis(3001);
        chat("New buff: Gain +50 Mining Fortune.");
        assertEquals("fortune", get(SkyMall.BUFF));
        chat(HEADER);
        now = now.plusSeconds(3);
        chat("New buff: Gain +20 Mystery.");
        assertEquals("unknown", get(SkyMall.BUFF));
        assertEquals("+20 Mystery", get(SkyMall.LABEL));
        assertEquals("active", get(SkyMall.STATE));
    }

    @Test
    void earlyRollSurvivesBoundaryWithoutFalseEnding() {
        now = NEXT.minusSeconds(30);
        chat(HEADER);
        chat(RARE);
        harness.ticks(20);
        assertEquals("active", get(SkyMall.STATE));
        assertTrue(values.get(LINE).isEmpty());
        now = NEXT.plusSeconds(1);
        harness.ticks(20);
        assertEquals("active", get(SkyMall.STATE));
        assertEquals(1199L, get(SkyMall.LEFT));
        assertEquals("titanium", get(SkyMall.BUFF));
    }

    @Test
    void ordinaryRollExpiresEvenWithoutChat() {
        island("hub");
        now = NEXT.minusSeconds(91);
        chat(RARE);
        assertEquals(true, get(SkyMall.WANTED));
        now = NEXT;
        island(MiningTab.MINESHAFT);
        harness.ticks(20);
        assertEquals("stale", get(SkyMall.STATE));
        assertEquals(false, get(SkyMall.WANTED));
        assertEquals(true, get(SkyMall.SHOW));
        assertTrue(values.get(SkyMall.LABEL).isEmpty());
        assertTrue(values.get(SkyMall.BUFF).isEmpty());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void titleAndEndingOnceIncludingRestart() {
        chat(FIRST);
        var endings = listen("ending");
        chat(RARE);
        chat(RARE);
        assertEquals(List.of("title Sky Mall · 5x Titanium drops", "sound PING"), harness.alerts());
        now = NEXT.minusSeconds(61);
        harness.ticks(20);
        assertTrue(values.get(LINE).isEmpty());
        now = NEXT.minusSeconds(60);
        harness.ticks(40);
        assertEquals("Sky Mall · 5x Titanium drops ends in 1m", harness.lastLine());
        assertEquals(List.of(Map.of("buff", "titanium", "seconds", 60L)), endings);
        harness.services().flush();
        start();
        chat(FIRST);
        harness.ticks(20);
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void remindsOnceOnArrival() {
        island("hub");
        chat(RARE);
        harness.ticks(20);
        assertTrue(harness.alerts().isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        island(MiningTab.DWARVEN_MINES);
        harness.ticks(20);
        assertEquals("Sky Mall · 5x Titanium drops", get(LINE));
        island("hub");
        harness.ticks(80);
        island(MiningTab.CRYSTAL_HOLLOWS);
        harness.ticks(20);
        assertTrue(values.get(LINE).isEmpty());
        assertTrue(harness.alerts().isEmpty());
    }

    @Test
    void readsOnlyCurrentEffectAndRespectsPerkState() {
        var changes = listen("changed");
        menu("Possible buffs:", "• +10 Mining Speed", "ENABLED");
        assertEquals("unknown", get(SkyMall.STATE));
        menu("Current Effect:", "", "• Gain +50 Mining", "Fortune.", "ENABLED");
        assertEquals("active", get(SkyMall.STATE));
        menu("Your current buff is:", "• Gain +50 Mining Fortune.");
        assertEquals(List.of(Map.of("buff", "fortune", "text", "+50 Mining Fortune",
                "wanted", false, "source", "menu")), changes);
        menu("DISABLED");
        assertEquals("off", get(SkyMall.STATE));
        assertEquals(false, get(SkyMall.SHOW));
        menu("ENABLED", "• More powder");
        assertEquals("off", get(SkyMall.STATE));
        chat(HEADER);
        assertEquals("fortune", get(SkyMall.BUFF));
        menu("Current Effect:", "-20% pickaxe ability cooldown");
        assertEquals("-20% pickaxe ability cooldown", get(SkyMall.LABEL));
        menu("Requires Tier 4");
        assertEquals("locked", get(SkyMall.STATE));
        assertEquals(false, get(SkyMall.SHOW));
    }

    @Test
    void restoresOnlyThisProfilesDay() {
        chat(FIRST);
        chat(RARE);
        chat(SECOND);
        assertEquals("unknown", get(SkyMall.STATE));
        menu("DISABLED");
        harness.services().flush();
        start();
        chat(FIRST);
        assertEquals("active", get(SkyMall.STATE));
        assertEquals("titanium", get(SkyMall.BUFF));
        chat(SECOND);
        assertEquals("off", get(SkyMall.STATE));
        now = NEXT;
        start();
        chat(FIRST);
        assertEquals("stale", get(SkyMall.STATE));
    }

    @Test
    void liveSettingsAndWithdrawal() {
        chat(RARE);
        var settings = harness.kernel().settings();
        settings.set(SkyMall.HUD, false);
        settings.set(SkyMall.ALERT, "powder");
        assertEquals(false, get(SkyMall.SHOW));
        assertEquals(false, get(SkyMall.WANTED));
        settings.set(SkyMall.ENDING, 0L);
        chat("New buff: More Powder.");
        now = NEXT.minusSeconds(10);
        harness.ticks(20);
        assertTrue(values.get(LINE).isEmpty());
        settings.set(Setting.toggle("mining.sky_mall.enabled", true), false);
        harness.kernel().features().refresh();
        for (var key : List.of(SkyMall.LABEL, SkyMall.BUFF, SkyMall.STATE, SkyMall.LEFT,
                SkyMall.SHOW, SkyMall.WANTED)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void miningRowShowsOnlyCurrentTextOrStalePrompt() {
        Map<ValueKey<?>, Object> map = new HashMap<>();
        ValueReader reader = new ValueReader() {
            @Override
            public <T> Optional<T> get(ValueKey<T> key) {
                return Optional.ofNullable(key.type().cast(map.get(key)));
            }
        };
        map.put(SkyMall.SHOW, true);
        map.put(SkyMall.STATE, "active");
        map.put(SkyMall.LABEL, "+100 ⸕ Mining Speed");
        map.put(SkyMall.LEFT, 742L);
        map.put(SkyMall.WANTED, true);
        assertEquals("Sky Mall +100 ⸕ Mining Speed · 12m 22s left", MiningTest.plain(MiningHud.content(reader)));
        map.put(SkyMall.STATE, "stale");
        assertEquals("Sky Mall New buff · open /hotm", MiningTest.plain(MiningHud.content(reader)));
        map.put(SkyMall.SHOW, false);
        assertEquals(Element.EMPTY, MiningHud.content(reader));
    }
}
