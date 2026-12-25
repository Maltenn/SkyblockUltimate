package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextLeaving;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Tells what the High Class Archfiend Helmet did to a drop. The helmet doubles or deletes a rare drop
 * and says so on the next line, so a feature that counts drops from chat offers each one here and
 * counts it when told. Without the helmet the answer comes at once.
 *
 * <p>Drops still waiting are answered just before a warp, while the place and profile they belong to are
 * known. Open it last in {@code activate}: when the feature is switched off, they are answered first,
 * while its other resources are open.
 */
@Experimental
public final class HelmetDrops {
    public static final String HELMET = "HIGH_CLASS_ARCHFIEND_HELMET";
    /** The helmet's line follows directly. A dye has a line about its chance in between. */
    static final int WAIT_TICKS = 5;
    static final int DYE_TICKS = 20;
    private static final String BOOK = "enchanted book";
    private static final Map<String, Integer> ROMAN = Map.of("i", 1, "ii", 2, "iii", 3, "iv", 4, "v", 5,
            "vi", 6, "vii", 7, "viii", 8, "ix", 9, "x", 10);

    public enum Outcome {
        KEPT, DOUBLED, DELETED;

        /** How many the player really got of {@code dropped}. */
        public long count(long dropped) {
            return switch (this) {
                case KEPT -> dropped;
                case DOUBLED -> dropped * 2;
                case DELETED -> 0;
            };
        }
    }

    /** @param item the offered name, or the helmet line's name for a book the drop line left unnamed */
    public record Settled(Outcome outcome, String item) {
    }

    private static final class Held {
        final String item;
        final String key;
        final Consumer<Settled> then;
        int ticks;

        Held(String item, Consumer<Settled> then) {
            this.item = item;
            this.key = key(item);
            this.then = then;
            this.ticks = dye() ? DYE_TICKS : WAIT_TICKS;
        }

        boolean dye() {
            return key.endsWith(" dye");
        }
    }

    private final FeatureContext context;
    private final Values values;
    private final List<Held> held = new ArrayList<>();
    private boolean ticking;

    private HelmetDrops(FeatureContext context) {
        this.context = context;
        this.values = context.service(Values.class);
    }

    public static HelmetDrops open(FeatureContext context) {
        var drops = new HelmetDrops(context);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), HelmetPatterns.DOUBLED, m -> drops.line(m, Outcome.DOUBLED)));
        context.own(chat.on(context.featureId(), HelmetPatterns.DELETED, m -> drops.line(m, Outcome.DELETED)));
        context.own(chat.on(context.featureId(), HelmetPatterns.DYE,
                m -> drops.settle(Held::dye, Outcome.valueOf(m.group("outcome")), "")));
        context.on(GameContextLeaving.class, ignored -> drops.settleAll());
        context.own((Subscription) drops::settleAll);
        return drops;
    }

    /** Calls {@code then} once: now, or with the helmet on, after its line or a quarter of a second. */
    public void offer(String item, Consumer<Settled> then) {
        if (!worn()) {
            then.accept(new Settled(Outcome.KEPT, item));
            return;
        }
        held.add(new Held(item, then));
        if (!ticking) {
            ticking = true;
            context.scheduler().after(1, this::tick);
        }
    }

    private boolean worn() {
        return values.get(SkyblockValues.ARMOR_HELMET).filter(item -> item.id().equals(HELMET)).isPresent();
    }

    private void line(TextMatch match, Outcome outcome) {
        String item = match.group("item").strip();
        String key = key(item);
        boolean book = item.toLowerCase(Locale.ROOT).startsWith(BOOK);
        settle(h -> h.key.equals(key) || book && h.key.equals(BOOK), outcome, item);
    }

    private void settle(Predicate<Held> which, Outcome outcome, String named) {
        for (Held drop : held) {
            if (!which.test(drop)) continue;
            held.remove(drop);
            drop.then.accept(new Settled(outcome, drop.key.equals(BOOK) && !named.isEmpty() ? named : drop.item));
            return;
        }
    }

    private void tick() {
        ticking = false;
        var late = new ArrayList<Held>();
        held.removeIf(drop -> --drop.ticks <= 0 && late.add(drop));
        if (!held.isEmpty()) {
            ticking = true;
            context.scheduler().after(1, this::tick);
        }
        late.forEach(HelmetDrops::kept);
    }

    /** Answers every waiting drop now, as kept. Call it before what a drop belongs to goes away. */
    public void settleAll() {
        var rest = List.copyOf(held);
        held.clear();
        rest.forEach(HelmetDrops::kept);
    }

    private static void kept(Held drop) {
        drop.then.accept(new Settled(Outcome.KEPT, drop.item));
    }

    /**
     * One spelling for both lines: the helmet writes {@code [Lvl 1] Flying Fish} and {@code Enchanted Book
     * (Flash I)} where the drop line has {@code Flying Fish Pet} and {@code Enchanted Book (Flash 1)}.
     */
    static String key(String item) {
        String key = item.replaceAll("[\\p{Co}◆✦]", "").strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (key.startsWith(BOOK + " (") && key.endsWith(")")) key = key.substring(BOOK.length() + 2, key.length() - 1);
        if (key.startsWith("[lvl ") && key.indexOf(']') > 0) key = key.substring(key.indexOf(']') + 1).strip();
        if (key.endsWith(" pet")) key = key.substring(0, key.length() - 4);
        int space = key.lastIndexOf(' ');
        Integer level = space < 0 ? null : ROMAN.get(key.substring(space + 1));
        return level == null ? key : key.substring(0, space + 1) + level;
    }
}
