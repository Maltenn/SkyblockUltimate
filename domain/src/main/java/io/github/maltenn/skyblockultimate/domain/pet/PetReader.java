package io.github.maltenn.skyblockultimate.domain.pet;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Matcher;

/** Read only changed widgets and explicitly active slots. An absent widget or another page says nothing. */
public final class PetReader {
    private static final Id OWNER = Id.of("domain.pet");
    private static final String LEVEL = "\\[Lvl (?<level>[1-9]\\d{0,2}(?:,\\d{3}){0,2})] ";
    private static final String NAME = "(?:\\[\\d+✦] )?(?<name>[\\p{L}0-9.'’ &-]{1,64}?)(?: ✦)?";
    private static final String PET = "(?:" + LEVEL + ")?" + NAME + "!";
    /**
     * A repeated line can carry a count after the button. Source: Skyblocker AutopetFilterTest.java,
     * SkyHanni PetStoragePatterns.kt; OBSERVED
     */
    private static final TextPattern AUTO = TextPattern.anchored("chat.pet.autopet", "Autopet equipped your ",
            "Autopet equipped your " + PET + "(?: VIEW RULE(?: \\(\\d+\\))?)?", "Autopet equipped your [Lvl 85] Tiger! VIEW RULE",
            "Autopet equipped your [Lvl 100] Rabbit ✦! VIEW RULE", "Autopet equipped your [Lvl 200] [335✦] Golden Dragon! VIEW RULE");
    /** Source: SkyHanni CurrentPetApi.kt; OBSERVED */
    private static final TextPattern SUMMON = TextPattern.anchored("chat.pet.summon", "You summoned your ",
            "You summoned your " + PET, "You summoned your Rabbit ✦!", "You summoned your Golden Dragon!");
    /** Source: SBO PetReader.kt; OBSERVED */
    private static final TextPattern DESPAWN = TextPattern.anchored("chat.pet.despawn", "You despawned your ",
            "You despawned your " + PET, "You despawned your Rabbit!");
    /** A pet's name in the tab widget and on a Pets menu stack. Source: SkyHanni PetStoragePatterns.kt; OBSERVED */
    private static final TextPattern LABEL = TextPattern.of("pet.label", LEVEL + NAME,
            "[Lvl 8] Squid", "[Lvl 200] [122✦] Golden Dragon", "[Lvl 67] T-Rex", "[Lvl 100] Chicken ✦",
            "[Lvl 100] Wither Skeleton");
    /** The pet widget's header, {@code Pet:}, without its colon. Source: SkyHanni TabWidget.kt; live recording 2026-12-14; VERIFIED */
    private static final TextPattern HEADER = TextPattern.of("tab.pet.header", "(?i)Pet", "Pet");
    /**
     * The widget line without a pet. Only "No pet selected" is captured (SBO, Skysoft); the other forms are kept
     * as harmless guesses. Source: SBO PetReader.kt; OBSERVED
     */
    private static final TextPattern NONE = TextPattern.of("tab.pet.none",
            "(?:None|No (?:active )?[Pp]et(?: equipped| summoned| selected)?[.!]?)", "None", "No pet selected", "No pet summoned!");
    /** The summoned pet's lore in the Pets menu. Source: SBO PetReader.kt, Skyblocker PetCache.java; OBSERVED */
    private static final TextPattern ACTIVE = TextPattern.of("menu.pet.active", "Click to despawn!?", "Click to despawn!", "Click to despawn");
    /** Source: SkyHanni PetStoragePatterns.kt, Skyblocker ItemUtilsTest.java; OBSERVED */
    private static final TextPattern ITEM = TextPattern.of("pet.item", "(?:Equip: .+ )?Held Item: (?<item>.+)",
            "Held Item: Poignant Lucky Clover", "Equip: [Lvl 200] Rose Dragon Held Item: Poignant Lucky Clover",
            "Held Item: Dwarf Turtle Shelmet");
    /**
     * A rarity line on a pet; no reference mod reads one (they take the rarity from petInfo or the name colour).
     * Source: no reference; UNVERIFIED
     */
    private static final TextPattern TIER = TextPattern.of("pet.rarity",
            "(?<tier>[A-Z ]+) PET", "LEGENDARY PET");
    /** Source: SkyHanni PetStoragePatterns.kt, Skyblocker ItemUtilsTest.java; OBSERVED */
    private static final TextPattern MAX = TextPattern.of("pet.max", "MAX LEVEL", "MAX LEVEL");
    private static final String NUMBER = "[0-9][0-9,]{0,15}(?:\\.\\d{1,6})?[kKmMbB]?";
    private static final String PERCENT = "(?<percent>\\d{1,3}(?:\\.\\d+)?)%";
    /** The tab widget's and the menu's experience line. Source: SkyHanni PetStoragePatterns.kt; OBSERVED */
    private static final TextPattern XP = TextPattern.of("pet.xp",
            "[▸ ]*\\+?(?<xp>" + NUMBER + ")(?:/(?<need>" + NUMBER + ")(?: XP)?| XP)(?: \\(" + PERCENT + "\\))?",
            "2,877.5/9.7k XP (29.7%)", "+163,119,730.2 XP", "0/660", "931,886.2/1.4M XP (67.2%)", "33,915/179.7k",
            "▸ 25,353,248 XP", "▸ 29,079,797 XP");
    /** Source: SkyHanni PetStoragePatterns.kt; OBSERVED */
    private static final TextPattern PROGRESS = TextPattern.of("pet.progress",
            "(?:Progress to Level \\d+: )?" + PERCENT, "Progress to Level 52: 29.7%", "Progress to Level 2: 0%");

    private final PatternCatalog patterns;
    private final SimpleEventBus events;

    public PetReader(PatternCatalog patterns, SimpleEventBus events, ChatPatterns chat, Supplier<Facts.TabList> tab) {
        this.patterns = patterns;
        this.events = events;
        patterns.observed("Skyblocker AutopetFilterTest.java", AUTO);
        patterns.observed("SkyHanni CurrentPetApi.kt", SUMMON);
        patterns.observed("SkyHanni TabWidget.kt", HEADER);
        patterns.observed("SBO PetReader.kt", DESPAWN, NONE, ACTIVE);
        patterns.observed("SkyHanni PetStoragePatterns.kt", LABEL, ITEM, MAX, XP, PROGRESS);
        patterns.unverified(TIER);
        for (TextPattern pattern : List.of(AUTO, SUMMON, DESPAWN)) {
            chat.on(OWNER, pattern, match -> {
                String level = match.group("level");
                events.post(PetReading.identity(match.group("name"), level == null ? 0 : Integer.parseInt(level.replace(",", "")),
                        pattern == DESPAWN));
            });
        }
        events.subscribe(OWNER, TabWidgetChanged.class, EventPriority.NORMAL, change -> {
            if (match(HEADER, change.name()).matches()) {
                change.widget().ifPresent(widget -> readTab(widget, tab.get()));
            }
        });
        events.subscribe(OWNER, MenuChanged.class, EventPriority.NORMAL, change ->
                change.menu().filter(menu -> "pets".equals(menu.type())).ifPresent(menu ->
                        readMenu(menu, change.previous().orElse(null))));
    }

    private Matcher match(TextPattern pattern, String line) {
        return patterns.compiled(pattern).matcher(line);
    }

    private void readMenu(Menu menu, Menu previous) {
        for (var slot : menu.items()) {
            // A refresh of another slot must not undo a more recent Autopet message.
            if (previous != null && previous.item(slot.slot()).filter(slot::equals).isPresent()) {
                continue;
            }
            Matcher label = match(LABEL, slot.name());
            if (label.matches() && slot.lore().stream().anyMatch(line -> match(ACTIVE, line.strip()).matches())) {
                publish(label, slot.lore(), null, "");
                return;
            }
        }
    }

    private void readTab(TabWidget widget, Facts.TabList tab) {
        String line = widget.headerValue();
        if (line.isEmpty() && !widget.lines().isEmpty()) {
            line = widget.lines().getFirst();
        }
        if (match(NONE, line).matches()) {
            events.post(PetReading.identity("", 0, true));
            return;
        }
        Matcher label = match(LABEL, line);
        if (label.matches()) {
            for (GameText entry : tab.entries()) {
                if (entry.plain().strip().equals(line) || entry.plain().strip().equals(widget.header())
                        && !widget.headerValue().isEmpty()) {
                    publish(label, widget.lines(), rarity(entry.formatted(), label.group("name")), null);
                    return;
                }
            }
            publish(label, widget.lines(), null, null);
        }
    }

    // The widget is plain text. Look up the formatting on the name, ignoring the level and skin.
    private static Rarity rarity(String formatted, String name) {
        for (int i = formatted.indexOf(name) - 2; i >= 0 && formatted.charAt(i) == '§'; i -= 2) {
            switch (formatted.charAt(i + 1)) {
                case 'f': return Rarity.COMMON;
                case 'a': return Rarity.UNCOMMON;
                case '9': return Rarity.RARE;
                case '5': return Rarity.EPIC;
                case '6': return Rarity.LEGENDARY;
                case 'd': return Rarity.MYTHIC;
                case 'r': return null;
                default: break;
            }
        }
        return null;
    }

    private void publish(Matcher label, List<String> lines, Rarity tier, String item) {
        double xp = -1;
        double required = -1;
        double percent = -1;
        boolean max = false;
        for (String raw : lines) {
            String line = raw.strip();
            Matcher fraction = match(XP, line);
            Matcher progress = match(PROGRESS, line);
            Matcher held = match(ITEM, line);
            Matcher rarity = match(TIER, line);
            if (fraction.matches()) {
                xp = CleanText.amount(fraction.group("xp"));
                required = fraction.group("need") == null ? -1 : CleanText.amount(fraction.group("need"));
                if (fraction.group("percent") != null) {
                    percent = Double.parseDouble(fraction.group("percent"));
                }
            } else if (progress.matches()) {
                percent = Double.parseDouble(progress.group("percent"));
            } else if (held.matches()) {
                item = held.group("item");
            } else if (rarity.matches()) {
                tier = Rarity.parse(rarity.group("tier")).orElse(tier);
            } else if (match(MAX, line).matches()) {
                max = true;
            }
        }
        events.post(new PetReading(label.group("name"), Integer.parseInt(label.group("level").replace(",", "")), tier,
                xp, required, percent, item, max, false));
    }
}
