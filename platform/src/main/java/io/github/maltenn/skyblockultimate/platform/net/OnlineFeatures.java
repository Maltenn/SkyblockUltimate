package io.github.maltenn.skyblockultimate.platform.net;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The switch for the online backend. It is a feature so that the settings screen, {@code /sbu pause} and the data
 * repository's kill switch (target {@code online.account}) work on it like on any other. Grey, because Hypixel's
 * rules say nothing about a mod's own server (docs/backend.md section 9), and off until the player wants it.
 */
public final class OnlineFeatures {
    static final Id FEATURE = Id.of("online.account");
    public static final Setting<Boolean> SWITCH = Setting.toggle("online.account.enabled", false);
    public static final Setting<Boolean> COSMETICS = Setting.toggle("online.account.cosmetics", true);

    private OnlineFeatures() {
    }

    public static ModuleDescriptor module(Supplier<BackendClient> backend) {
        Feature feature = context -> {
            BackendClient client = backend.get();
            var settings = context.service(Settings.class);
            var listings = context.own(context.service(Values.class).publish(PartyFinder.LISTINGS));
            context.own(client.start(listings::set));
            client.lookups(settings.get(COSMETICS));
            context.own(settings.onChange(COSMETICS, client::lookups));
        };
        return new ModuleDescriptor(Id.of("online"), Set.of(), List.of(new FeatureDescriptor(FEATURE, Scope.always(),
                RulesRating.GREY, SWITCH.defaultValue(), () -> feature, () -> List.of(COSMETICS))));
    }
}
