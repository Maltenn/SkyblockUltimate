package io.github.maltenn.skyblockultimate.features.items;

import java.time.*;
import java.util.*;

record ChocolateWallet(ChocolateRead.Factory reading, Instant at, long purchases) {
    record Estimate(long balance, OptionalDouble rate, Duration age, boolean extrapolated) {}

    ChocolateWallet buy(long amount, long count) {
        if (amount <= 0 || count <= 0 || count > (Long.MAX_VALUE - purchases) / amount) return this;
        return new ChocolateWallet(reading, at, purchases + amount * count);
    }

    Estimate estimate(Instant now, long capMinutes) {
        Duration age = now.isBefore(at) ? Duration.ZERO : Duration.between(at, now);
        long cap = capMinutes * 60;
        long elapsed = Math.min(age.getSeconds(), cap);
        double rate = reading.perSecond().orElse(0);
        long produced = (long) (rate * elapsed);
        long base = reading.balance() - purchases;
        long total = base > Long.MAX_VALUE - produced ? Long.MAX_VALUE : Math.max(0, base + produced);
        return new Estimate(total, reading.perSecond(), age, rate > 0 && elapsed > 0 && age.getSeconds() <= cap);
    }

    String encode() {
        return at + "|" + reading.balance() + "|" + reading.perSecond().orElse(-1) + "|" + purchases;
    }

    static Optional<ChocolateWallet> decode(String data) {
        try {
            var fields = new StringTokenizer(data, "|");
            Instant time = Instant.parse(fields.nextToken());
            long balance = Long.parseLong(fields.nextToken());
            double rate = Double.parseDouble(fields.nextToken());
            long purchases = Long.parseLong(fields.nextToken());
            if (fields.hasMoreTokens() || balance < 0 || purchases < 0 || !Double.isFinite(rate)
                    || rate < 0 && rate != -1) return Optional.empty();
            var reading = new ChocolateRead.Factory(balance, rate == -1 ? OptionalDouble.empty() : OptionalDouble.of(rate));
            return Optional.of(new ChocolateWallet(reading, time, purchases));
        } catch (RuntimeException malformed) {
            return Optional.empty();
        }
    }
}
