package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** The Carnival's perk shops: what each tier costs, what an open shop shows and what is known of this profile. */
final class PerkShops {
    private static final String NUMBER = "[0-9][0-9,]{0,12}";

    /** Source: SkyHanni CarnivalShopHelper.kt carnival.overviewinventories; OBSERVED */
    static final TextPattern OVERVIEW = TextPattern.of("menu.everyday.carnival_perks",
            "Souvenir Shop|Carnival Perks", "Souvenir Shop", "Carnival Perks");
    /** Source: SkyHanni EssenceShopHelper.kt essence.upgrade, which its Carnival helper shares; OBSERVED */
    static final TextPattern UPGRADE = TextPattern.of("menu.everyday.carnival_perk",
            "(?<perk>.+) (?<tier>[IVXLCDM]{1,8})", "High Roller I", "Forbidden Speed III", "Return to Sender X");
    /** Source: SkyHanni CurrencyApi.kt carnivaltoken.item; OBSERVED */
    static final TextPattern TOKENS_ITEM = TextPattern.of("menu.everyday.carnival_tokens_item",
            "Carnival Tokens", "Carnival Tokens");
    /** Source: SkyHanni CurrencyApi.kt carnivaltoken.amount, CarnivalShopHelper.kt carnival.tokens.current; OBSERVED */
    static final TextPattern OWNED = TextPattern.of("menu.everyday.carnival_tokens_owned",
            "Your Tokens: (?<tokens>" + NUMBER + ")", "Your Tokens: 2,136", "Your Tokens: 1,234,567", "Your Tokens: 0");
    /** Built from SkyHanni SkyblockCurrency.kt CARNIVAL_TOKEN and LoreCostUtils.kt cost.header, no whole line seen; UNVERIFIED */
    static final TextPattern COST = TextPattern.of("menu.everyday.carnival_perk_cost",
            "(?:Costs?(?: to unlock)?: )?(?<cost>" + NUMBER + ") Carnival Tokens?",
            "150 Carnival Tokens", "Cost: 1,000 Carnival Tokens", "1 Carnival Token");
    static final List<TextPattern> ALL_PATTERNS = List.of(OVERVIEW, UPGRADE, TOKENS_ITEM, OWNED, COST);

    /** When a shop's perks count: a date of the calendar, a mayor's perk, or both (Harvest Feast). */
    private enum When {
        SPOOKY("Spooky Festival", SkyblockEvent.SPOOKY_FESTIVAL, ""),
        JERRY("Season of Jerry", SkyblockEvent.SEASON_OF_JERRY, ""),
        FEAST("Harvest Feast", SkyblockEvent.HARVEST_FEAST, "grand_feast"),
        FISHING("Fishing Festival", null, "fishing_festival"),
        MINING("Mining Fiesta", null, "mining_fiesta"),
        RITUAL("Mythological Ritual", null, "mythological_ritual");

        private final String shop;
        private final SkyblockEvent event;
        private final String perk;

        When(String shop, SkyblockEvent event, String perk) {
            this.shop = shop;
            this.event = event;
            this.perk = perk;
        }
    }

    record Perk(String name, List<Integer> costs) {}

    record Shop(String name, List<Perk> perks) {
        /** The date it follows, if the calendar knows one. */
        Optional<SkyblockEvent> event() {
            return when().map(when -> when.event);
        }

        /** The mayor's perk that brings its event, as in {@code mayor.perk.<id>.active}; empty without one. */
        String mayorPerk() {
            return when().map(when -> when.perk).orElse("");
        }

        private Optional<When> when() {
            return Arrays.stream(When.values()).filter(when -> when.shop.equals(name)).findFirst();
        }
    }

    /** One perk in an open shop. {@code next} is the cost of the next tier as the game writes it, 0 without one. */
    record Seen(String name, int level, boolean done, long next, int known) {
        /** The game's own price for the next tier wins over the list, which can be older than the last update. */
        long left(List<Integer> costs) {
            if (done) return 0;
            long sum = 0;
            for (int i = level; i < costs.size(); i++) sum += i == level && next > 0 ? next : costs.get(i);
            return sum == 0 ? next : sum;
        }

        /** Whether more tiers can follow than the list knows. */
        boolean open() {
            return !done && level >= known;
        }
    }

    record Page(Shop shop, List<Seen> perks, OptionalLong owned) {}

    /** Shops, perks and their number of tiers match the live recording 2026-12-14 (Tasks, Event); it has no costs. */
    static final List<Shop> SHOPS = load();

    private PerkShops() {}

    private static List<Shop> load() {
        var shops = new LinkedHashMap<String, List<Perk>>();
        try (var in = PerkShops.class.getResourceAsStream("/data/everyday/carnival_perks.csv")) {
            if (in == null) return List.of();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().skip(1).toList()) {
                String[] fields = line.split(",");
                shops.computeIfAbsent(fields[0], key -> new ArrayList<>())
                        .add(new Perk(fields[1], Arrays.stream(fields[2].split(" ")).map(Integer::valueOf).toList()));
            }
        } catch (IOException | RuntimeException unreadable) {
            return List.of();
        }
        return shops.entrySet().stream().map(e -> new Shop(e.getKey(), List.copyOf(e.getValue()))).toList();
    }

    /** An open shop. An event's own menu can have the same title, so at least one of its perks has to be there. */
    static Optional<Page> read(Menu menu) {
        var shop = SHOPS.stream().filter(s -> s.name().equalsIgnoreCase(menu.title().strip())).findFirst();
        if (shop.isEmpty()) return Optional.empty();
        var seen = new ArrayList<Seen>();
        boolean ours = false;
        for (var item : menu.items()) {
            var name = UPGRADE.compiled().matcher(item.name().strip());
            if (!name.matches()) continue;
            var perk = shop.get().perks().stream().filter(p -> p.name().equalsIgnoreCase(name.group("perk"))).findFirst();
            boolean done = false;
            long cost = 0;
            for (String raw : item.lore()) {
                String line = raw.strip();
                done |= EssencePatterns.DONE.compiled().matcher(line).matches();
                var price = COST.compiled().matcher(line);
                if (price.matches()) cost = number(price.group("cost"));
            }
            // A perk the list does not know counts only when the game asks tokens for it.
            if (perk.isEmpty() && cost == 0) continue;
            int tier = roman(name.group("tier"));
            if (tier == 0) continue;
            ours |= perk.isPresent();
            seen.add(new Seen(perk.map(Perk::name).orElse(name.group("perk")), done ? tier : tier - 1, done, cost,
                    perk.map(p -> p.costs().size()).orElse(0)));
        }
        return ours ? Optional.of(new Page(shop.get(), List.copyOf(seen), owned(menu))) : Optional.empty();
    }

    static OptionalLong owned(Menu menu) {
        for (var item : menu.items()) {
            if (!TOKENS_ITEM.compiled().matcher(item.name().strip()).matches()) continue;
            for (String line : item.lore()) {
                var tokens = OWNED.compiled().matcher(line.strip());
                if (tokens.matches()) return OptionalLong.of(number(tokens.group("tokens")));
            }
        }
        return OptionalLong.empty();
    }

    private static long number(String digits) {
        return Long.parseLong(digits.replace(",", ""));
    }

    private static int roman(String text) {
        int sum = 0;
        for (int i = 0; i < text.length(); i++) {
            int value = letter(text.charAt(i));
            sum += i + 1 < text.length() && value < letter(text.charAt(i + 1)) ? -value : value;
        }
        return Math.max(0, sum);
    }

    private static int letter(char c) {
        return switch (c) {
            case 'I' -> 1;
            case 'V' -> 5;
            case 'X' -> 10;
            case 'L' -> 50;
            case 'C' -> 100;
            case 'D' -> 500;
            default -> 1000;
        };
    }

    /** Levels by shop, in the order of the list, and the last token count. A shop never opened is not in it. */
    static final class Book {
        private static final String VERSION = "1";
        private final Map<String, List<Integer>> levels = new LinkedHashMap<>();
        private long owned = -1;

        /** Takes over what an open shop shows. Perks missing from the page keep what was known. */
        void learn(Page page) {
            page.owned().ifPresent(this::own);
            var next = new ArrayList<Integer>();
            var old = levels.get(page.shop().name());
            for (int i = 0; i < page.shop().perks().size(); i++) {
                var perk = page.shop().perks().get(i);
                int index = i;
                next.add(page.perks().stream().filter(s -> s.name().equals(perk.name())).findFirst()
                        .map(s -> s.done() ? perk.costs().size() : Math.min(s.level(), perk.costs().size()))
                        .orElseGet(() -> old == null ? 0 : old.get(index)));
            }
            levels.put(page.shop().name(), List.copyOf(next));
        }

        void own(long tokens) {
            owned = Math.max(0, tokens);
        }

        OptionalLong owned() {
            return owned < 0 ? OptionalLong.empty() : OptionalLong.of(owned);
        }

        Optional<List<Integer>> levels(Shop shop) {
            return Optional.ofNullable(levels.get(shop.name()));
        }

        /** Tokens to finish a shop, empty while it was never opened. */
        OptionalLong left(Shop shop) {
            var known = levels.get(shop.name());
            if (known == null) return OptionalLong.empty();
            long sum = 0;
            for (int i = 0; i < known.size(); i++) {
                var costs = shop.perks().get(i).costs();
                for (int tier = known.get(i); tier < costs.size(); tier++) sum += costs.get(tier);
            }
            return OptionalLong.of(sum);
        }

        String encode() {
            var out = new StringBuilder(VERSION).append(';').append(owned);
            levels.forEach((shop, known) -> out.append(';').append(shop).append('=')
                    .append(String.join(",", known.stream().map(String::valueOf).toList())));
            return out.toString();
        }

        static Book decode(String saved) {
            var book = new Book();
            String[] fields = saved.split(";", -1);
            if (fields.length < 2 || !fields[0].equals(VERSION)) return book;
            try {
                book.owned = Math.max(-1, Long.parseLong(fields[1]));
                for (int i = 2; i < fields.length; i++) {
                    String[] entry = fields[i].split("=", -1);
                    var shop = SHOPS.stream().filter(s -> s.name().equals(entry[0])).findFirst();
                    if (entry.length != 2 || shop.isEmpty()) continue;
                    var known = Arrays.stream(entry[1].split(",", -1)).map(Integer::valueOf).toList();
                    if (fits(shop.get(), known)) book.levels.put(entry[0], known);
                }
            } catch (NumberFormatException damaged) {
                return new Book(); // opening a shop reads it again
            }
            return book;
        }

        private static boolean fits(Shop shop, List<Integer> known) {
            if (known.size() != shop.perks().size() || Collections.min(known) < 0) return false;
            for (int i = 0; i < known.size(); i++) {
                if (known.get(i) > shop.perks().get(i).costs().size()) return false;
            }
            return true;
        }
    }
}
