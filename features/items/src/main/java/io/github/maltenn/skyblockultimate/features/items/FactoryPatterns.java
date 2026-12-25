package io.github.maltenn.skyblockultimate.features.items;

import com.google.gson.Gson;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Shared declarations let the domain catalogue load evidence without depending on Items classes. */
final class FactoryPatterns {
    private FactoryPatterns() {}

    private record Entry(String key, String regex, String[] examples) {}

    private static Map<String, TextPattern> load() {
        var result = new HashMap<String, TextPattern>();
        var stream = FactoryPatterns.class.getResourceAsStream("/skyblockultimate/chocolate-factory-patterns.json");
        try (var in = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            for (var e : new Gson().fromJson(in, Entry[].class))
                result.put(e.key, TextPattern.of(e.key, e.regex, e.examples));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return Map.copyOf(result);
    }

    private static final Map<String, TextPattern> ALL = load();

    /** Source: live recording 2026-12-14_09-51-05, SkyHanni CFDataLoader.kt rabbit.amount, rabbit.unemployed and CFApi.kt item.name.employee; VERIFIED */
    static final TextPattern EMPLOYEE = ALL.get("menu.chocolate_factory.employee");
    /** Source: live recording 2026-12-14_09-51-05, Skyblocker ROMAN_LEVEL_PATTERN and SkyHanni upgradetier; VERIFIED */
    static final TextPattern TIER = ALL.get("menu.chocolate_factory.tier");
    /** Source: live recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern PRODUCTION = ALL.get("menu.chocolate_factory.production");
    /** Source: live recording 2026-12-14_09-51-05, Skyblocker CPS_INCREASE_PATTERN; VERIFIED */
    static final TextPattern PRODUCES = ALL.get("lore.chocolate_factory.produces");
    /** Source: live recording 2026-12-14_09-51-05, Skyblocker MULTIPLIER_INCREASE_PATTERN; VERIFIED */
    static final TextPattern COACH = ALL.get("lore.chocolate_factory.coach");
    /** Source: live recording 2026-12-14_09-51-05, Skyblocker TIME_TOWER_MULTIPLIER_PATTERN; VERIFIED */
    static final TextPattern TOWER_BOOST = ALL.get("lore.chocolate_factory.tower_boost");
    /** Source: live recording 2026-12-14_09-51-05, SkyHanni CFApi.kt item.lore.upgrade; VERIFIED */
    static final TextPattern UPGRADE = ALL.get("lore.chocolate_factory.upgrade");
    /** Source: Skyblocker ChocolateFactorySolver.java, no example strings; UNVERIFIED */
    static final TextPattern NEXT_RATE = ALL.get("lore.chocolate_factory.next_rate");
    /** Source: live recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern MAXED = ALL.get("lore.chocolate_factory.maxed");
    /** Source: live recording 2026-12-14_09-51-05, Skyblocker CPS_PATTERN; VERIFIED */
    static final TextPattern TOTAL_RATE = ALL.get("lore.chocolate_factory.total_rate");
    /** Source: live recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern BASE = ALL.get("lore.chocolate_factory.base");
    /** Source: live recording 2026-12-14_09-51-05, SkyHanni chocolate.multiplier and Skyblocker TOTAL_MULTIPLIER_PATTERN; VERIFIED */
    static final TextPattern MULTIPLIER = ALL.get("lore.chocolate_factory.multiplier");
    /** Source: live recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern PART = ALL.get("lore.chocolate_factory.part");
    /** Source: live recording 2026-12-14_09-51-05, SkyHanni chocolate.thisprestige and Skyblocker PRESTIGE_REQUIREMENT_PATTERN; VERIFIED */
    static final TextPattern THIS_PRESTIGE = ALL.get("lore.chocolate_factory.this_prestige");
    /** Source: SkyHanni CFDataLoader.kt chocolate.forprestige and Skyblocker PRESTIGE_REQUIREMENT_PATTERN; OBSERVED */
    static final TextPattern PRESTIGE_NEEDS = ALL.get("lore.chocolate_factory.prestige_needs");
    /** Source: live recording 2026-12-14_09-51-05, Skyblocker addPrestigeTimerToLore; VERIFIED */
    static final TextPattern PRESTIGE_STATE = ALL.get("lore.chocolate_factory.prestige_state");
    /** Source: SkyHanni CFDataLoader.kt barn.amount; OBSERVED */
    static final TextPattern BARN = ALL.get("lore.chocolate_factory.barn");
    /** Source: SkyHanni HoppityEggsManager.kt rabbit.found.new; OBSERVED */
    static final TextPattern NEW_RABBIT = ALL.get("chat.chocolate_factory.new_rabbit");
    /** Source: SkyHanni CFBarnManager.kt rabbit.crushed; OBSERVED */
    static final TextPattern CRUSHED = ALL.get("chat.chocolate_factory.crushed");
    /** Source: live recording 2026-12-14_09-51-05, SkyHanni chocolate.max; VERIFIED */
    static final TextPattern MAX_CHOCOLATE = ALL.get("lore.chocolate_factory.max_chocolate");
}
