package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.BlockBursts;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ParticleRules;
import io.github.maltenn.skyblockultimate.features.performance.ParticleProfiles.Profile;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

final class ParticlePlan {
    private ParticlePlan() {}

    record Options(String preset, Map<ParticleCategory, Integer> custom, int keepNear, int farDistance,
            String farWhere, String bursts, boolean cracks, String neverHide, boolean protectWatched) {}

    static ParticleRules rules(Options options, Profile profile, Set<String> watched, boolean storm) {
        var selected = options.preset().equals("custom") ? options.custom()
                : ParticleProfiles.shares(options.preset(), profile);
        var ceiling = storm ? ParticleProfiles.shares("strong", profile) : selected;
        var percent = new HashMap<String, Integer>();
        for (var category : ParticleCategory.values()) {
            int share = Math.min(selected.getOrDefault(category, 100), ceiling.getOrDefault(category, 100));
            if (share < 100) category.ids.forEach(id -> percent.put(id, share));
        }
        var keep = PerformanceLimits.particles(options.neverHide());
        if (options.protectWatched()) keep.addAll(watched);
        int far = options.farDistance();
        if (profile != Profile.BUSY && !options.farWhere().equals("everywhere")) far = 0;
        BlockBursts bursts = switch (options.bursts()) {
            case "others" -> BlockBursts.OTHERS;
            case "all" -> BlockBursts.ALL;
            case "profile" -> {
                if (profile != Profile.GARDEN) yield BlockBursts.KEEP;
                yield storm || options.preset().equals("strong") ? BlockBursts.ALL : BlockBursts.OTHERS;
            }
            default -> BlockBursts.KEEP;
        };
        return new ParticleRules(percent, keep, options.keepNear(), far == 0 ? 0 : Math.max(16, far),
                bursts, options.cracks());
    }
}
