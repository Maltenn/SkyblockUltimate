package io.github.maltenn.skyblockultimate.features.items;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** -1 means an unknown total. A zero rate means the menu did not supply it. */
record FameState(String rank, long total, String next, long need, double mult, long votes, long cookie,
                 boolean estimated, long readAt, String profile, Map<String, Double> factors) {
    static final FameState EMPTY = new FameState("", -1, "", 0, 0, 0, 0, false, 0, "", Map.of());

    FameState read(FameReading r, String id, long now) {
        var current = FameLadder.find(r.rank());
        if (r.total() < 0 && (rank.equalsIgnoreCase(r.rank()) || current != null && current == FameLadder.find(rank))) {
            return this;
        }
        var updated = new LinkedHashMap<>(factors);
        if (!id.isEmpty() && current != null && r.mult() > 0) {
            updated.remove(id);
            FameLadder.measuredFactor(r.mult(), current).ifPresent(factor -> updated.put(id, factor));
            if (updated.size() > 10) updated.pollFirstEntry();
        }
        return new FameState(r.rank(), r.total(), r.next(), r.need(), r.mult(), r.votes(), r.cookie(),
                false, now, id, Collections.unmodifiableMap(updated));
    }

    FameState spend(long amount) {
        if (amount <= 0 || total < 0 || amount > Long.MAX_VALUE - total) return this;
        return new FameState(rank, total + amount, next, need, mult, votes, cookie, true, readAt, profile, factors);
    }

    long left() {
        return total < 0 || need == 0 ? -1 : Math.max(0, need - total);
    }

    record Rates(Double current, Double next, long cookie, long votes, long nextVotes, double factor, boolean invalid) {}

    Rates rates(String id) {
        var base = FameLadder.find(rank);
        var target = base == null ? null : FameLadder.find(next);
        boolean own = profile.equals(id);
        var measured = FameLadder.measuredFactor(mult, base);
        boolean invalid = own && mult > 0 && base != null && measured.isEmpty();
        Double factor = factors.get(id);
        if (own && measured.isPresent()) factor = measured.getAsDouble();
        Double actual = null;
        if (own && mult > 0) actual = mult;
        else if (factor != null && base != null) actual = base.multiplier() * factor;
        Double forecast = target == null || factor == null ? null : target.multiplier() * factor;
        long count = votes > 0 ? votes : base == null ? 0 : base.votes();
        long per = own && cookie > 0 ? cookie : actual == null || invalid ? 0 : FameLadder.perCookie(actual);
        return new Rates(actual, forecast, per, count, target != null && target.votes() > count ? target.votes() : 0,
                factor == null ? 1 : factor, invalid);
    }

    String encode() {
        if (rank.isEmpty()) return "";
        var text = new StringBuilder("rank=" + rank + ";total=" + total + ";next=" + next + ";need=" + need
                + ";mult=" + mult + ";votes=" + votes + ";cookie=" + cookie + ";estimated=" + estimated
                + ";time=" + readAt + ";profile=" + profile);
        factors.forEach((key, value) -> text.append(";factor.").append(key).append('=').append(value));
        return text.toString();
    }

    static FameState decode(String text) {
        if (text == null || text.isEmpty()) return EMPTY;
        try {
            var fields = new LinkedHashMap<String, String>();
            var factors = new LinkedHashMap<String, Double>();
            for (String part : text.split(";", -1)) {
                int cut = part.indexOf('=');
                if (cut <= 0 || part.lastIndexOf('=') != cut) return EMPTY;
                String key = part.substring(0, cut);
                String value = part.substring(cut + 1);
                if (key.startsWith("factor.")) {
                    double factor = Double.parseDouble(value);
                    if (!(factor >= 1 && factor <= 2) || key.length() == 7 || factors.size() >= 10
                            || factors.put(key.substring(7), factor) != null) return EMPTY;
                } else if (fields.put(key, value) != null) return EMPTY;
            }
            if (fields.size() != 10 || !("true".equals(fields.get("estimated"))
                    || "false".equals(fields.get("estimated")))) return EMPTY;
            var state = new FameState(fields.get("rank"), Long.parseLong(fields.get("total")), fields.get("next"),
                    Long.parseLong(fields.get("need")), Double.parseDouble(fields.get("mult")),
                    Long.parseLong(fields.get("votes")), Long.parseLong(fields.get("cookie")),
                    Boolean.parseBoolean(fields.get("estimated")), Long.parseLong(fields.get("time")),
                    fields.get("profile"), Collections.unmodifiableMap(factors));
            if (state.rank.isBlank() || state.next == null || state.profile == null || state.total < -1
                    || state.need < 0 || state.mult < 0 || !Double.isFinite(state.mult) || state.votes < 0
                    || state.cookie < 0 || state.readAt < 0 || state.estimated && state.total < 0) return EMPTY;
            return state;
        } catch (NumberFormatException | NullPointerException ignored) {
            return EMPTY;
        }
    }
}
