package io.github.maltenn.skyblockultimate.features.social;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.SocialPlayers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;

@RegisterFeature(id = "social.real_players")
public final class RealPlayers implements Feature {
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("social.real_players_available", Boolean.class);

    @Override public void activate(FeatureContext context) {
        var health = context.own(context.service(Values.class).publish(AVAILABLE));
        context.own(context.service(SocialPlayers.class).filter(health::set));
    }
}
