package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;

@RegisterFeature(id = "everyday.season_locked")
public final class SeasonLocked implements Feature {
    @Override
    public void activate(FeatureContext context) {
        var clock = context.service(InstantSource.class);
        var alerts = context.service(Alerts.class);
        var allowed = new HashMap<String, Instant>();
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SeasonLockedPatterns.LOCKED, match -> {
            var season = SkyblockDate.Season.byName(match.group("season"));
            String name = match.group("name");
            Instant now = clock.instant();
            if (season.isEmpty() || now.isBefore(allowed.getOrDefault(name, Instant.MIN))) return;
            var date = new SkyblockDate(season.get(), 1);
            int year = SkyblockCalendar.at(now).year();
            Instant start = SkyblockCalendar.startOf(year, date);
            if (!start.isAfter(now)) start = SkyblockCalendar.startOf(year + 1, date);
            alerts.chat(name + " opens in " + SkyblockCalendar.countdown(Duration.between(now, start)));
            allowed.put(name, now.plusSeconds(30));
        }));
    }
}
