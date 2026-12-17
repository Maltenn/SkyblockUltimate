package io.github.maltenn.skyblockultimate.features.performance;

import java.util.Map;

final class ParticleProfiles {
    private ParticleProfiles() {}

    enum Profile {
        BUSY, COMBAT, GARDEN, OTHER;

        static Profile of(String island) {
            if (island == null) return OTHER;
            if (PerformanceLimits.BUSY.contains(island) || island.equals("mining_3")) return BUSY;
            return switch (island) {
                case "dungeon", "kuudra", "kuudras_hollow" -> COMBAT;
                case "garden" -> GARDEN;
                default -> OTHER;
            };
        }
    }

    // First estimates. Keep possible spell and dust telegraphs intact in combat.
    static Map<ParticleCategory, Integer> shares(String preset, Profile profile) {
        boolean strong = preset.equals("strong");
        //                       boom fire hit spell dust puff heart air block
        return switch (profile) {
            case BUSY -> strong ? row(30, 20, 20, 40, 30, 25, 40,  5, 40)
                                : row(60, 50, 50, 70, 60, 60, 75, 20, 75);
            case COMBAT -> strong ? row(75, 50, 60, 100, 100, 50, 60, 10, 85)
                                  : row(90, 80, 85, 100, 100, 80, 90, 30, 100);
            case GARDEN -> strong ? row(50, 30, 40, 70, 60, 25, 45,  5,  5)
                                  : row(80, 65, 75, 90, 85, 60, 80, 20, 30);
            case OTHER -> strong ? row(55, 40, 50, 75, 70, 40, 50, 15, 60)
                                 : row(85, 75, 80, 95, 90, 75, 85, 40, 90);
        };
    }

    private static Map<ParticleCategory, Integer> row(int boom, int fire, int hit, int spell, int dust,
            int puff, int heart, int air, int block) {
        return Map.of(ParticleCategory.EXPLOSIONS, boom, ParticleCategory.SMOKE_FIRE, fire,
                ParticleCategory.HITS, hit, ParticleCategory.SPELLS, spell, ParticleCategory.DUST, dust,
                ParticleCategory.PUFFS, puff, ParticleCategory.HEARTS_NOTES, heart,
                ParticleCategory.AMBIENT, air, ParticleCategory.BLOCKS, block);
    }
}
