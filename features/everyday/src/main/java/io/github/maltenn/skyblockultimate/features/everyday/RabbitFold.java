package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.Plural;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static io.github.maltenn.skyblockultimate.features.everyday.HoppityCollectionPatterns.*;

/** One find, optionally continuing a displayed Hitman batch or awaiting a matching receipt. */
final class RabbitFold {
    private final List<String> rows = new ArrayList<>();
    private Batch batch;
    private String egg;
    private String purchase;
    private String name;
    private String rarity;
    private String result;
    private String receiptFor;

    boolean read(String line) {
        if (receiptFor != null) {
            var bought = BOUGHT.compiled().matcher(line);
            if (!bought.matches() || !receiptFor.equals(bought.group("name"))) return false;
            result = "Bought · " + rows.getFirst();
            rows.add(line);
            return true;
        }
        if (name == null) {
            if (egg == null && purchase == null && HITMAN.compiled().matcher(line).matches()) {
                egg = "Hitman egg";
                if (batch == null) batch = new Batch();
            } else if (batch != null && egg == null) {
                return false;
            } else {
                var meal = EGG.compiled().matcher(line);
                var bought = BOUGHT.compiled().matcher(line);
                var rabbit = RABBIT.compiled().matcher(line);
                if (rows.isEmpty() && meal.matches()) egg = meal.group("meal") + " egg";
                else if (rows.isEmpty() && bought.matches()) purchase = bought.group("name");
                else if (rabbit.matches()) {
                    name = rabbit.group("name");
                    rarity = rabbit.group("rarity");
                    if (purchase != null && !purchase.equals(name)) return false;
                } else return false;
            }
        } else if (egg == null && purchase == null && line.startsWith("You bought ")) {
            var bought = BOUGHT.compiled().matcher(line);
            if (!bought.matches() || !name.equals(bought.group("name"))) return false;
            purchase = name;
        } else if (!finish(line)) return false;
        rows.add(line);
        return true;
    }

    private boolean finish(String line) {
        var fresh = NEW.compiled().matcher(line);
        var again = DUPLICATE.compiled().matcher(line);
        var full = CRUSHED.compiled().matcher(line);
        if (fresh.matches()) {
            String detail = fresh.group("other");
            if (detail == null) {
                String base = fresh.group("chocolate");
                detail = (base == null ? "" : "+" + base + ", ") + "+" + fresh.group("multiplier") + "x";
            } else if (batch != null) batch.notes.add(detail);
            String label = rarity.charAt(0) + rarity.substring(1).toLowerCase(Locale.ROOT);
            result = "New: " + name + " (" + label + ") · " + detail;
            if (batch != null) batch.add(name, rarity);
        } else {
            String amount;
            if (again.matches()) {
                result = name + " again";
                amount = again.group("amount");
            } else if (full.matches() && name.equals(full.group("name"))) {
                result = "Barn full: " + name;
                if (batch != null) batch.notes.add(result);
                amount = full.group("amount");
            } else return false;
            BigDecimal chocolate = new BigDecimal(amount.replace(",", ""));
            result += " · +" + PayoutFold.amount(chocolate) + " chocolate";
            if (batch != null) batch.chocolate = batch.chocolate.add(chocolate);
        }
        if (batch != null) batch.eggs++;
        return true;
    }

    boolean complete() {
        return result != null;
    }

    List<String> lines() {
        return List.copyOf(rows);
    }

    String summary() {
        if (batch != null && batch.eggs > 1) return batch.summary();
        if (result.startsWith("Barn full: ")) return result;
        if (egg != null) return egg + " · " + result;
        return purchase == null ? result : "Bought · " + result;
    }

    RabbitFold next(String summary) {
        var next = new RabbitFold();
        if (batch != null && batch.eggs < 8) next.batch = batch;
        else if (egg == null && purchase == null && receiptFor == null) next.receiptFor = name;
        else return null;
        next.rows.add(summary);
        return next;
    }

    private static final class Batch {
        int eggs;
        int fresh;
        BigDecimal chocolate = BigDecimal.ZERO;
        final List<String> names = new ArrayList<>();
        final List<String> notes = new ArrayList<>();

        void add(String name, String rarity) {
            fresh++;
            if (names.size() < 2 || switch (rarity) {
                case "LEGENDARY", "MYTHIC", "DIVINE" -> true;
                default -> false;
            }) names.add(name);
        }

        String summary() {
            String text = "Hitman · " + eggs + " " + Plural.of(eggs, "egg");
            if (fresh > 0) text += " · " + fresh + " new: " + String.join(", ", names) + (fresh > names.size() ? ", …" : "");
            if (chocolate.signum() > 0) text += " · +" + PayoutFold.amount(chocolate) + " chocolate";
            if (!notes.isEmpty()) text += " · " + String.join(" · ", notes);
            return text;
        }
    }
}
