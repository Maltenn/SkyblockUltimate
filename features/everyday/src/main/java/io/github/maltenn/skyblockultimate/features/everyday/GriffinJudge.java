package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import java.util.Set;

final class GriffinJudge {
    enum Ritual { ACTIVE, INACTIVE, UNKNOWN }
    enum Stage { IDLE, READY, DIGGING }
    enum Verdict {
        OK, NO_PET, WRONG_PET, LOW_RARITY, UNKNOWN_PET, IDLE;

        boolean bad() {
            return this == NO_PET || this == WRONG_PET || this == LOW_RARITY;
        }
    }

    record Result(Ritual ritual, Stage stage, Verdict verdict) {}

    private static final Set<String> IDS = Set.of("ANCESTRAL_SPADE", "ARCHAIC_SPADE", "DEIFIC_SPADE");

    private GriffinJudge() {}

    static boolean spade(SkyblockItem item, Set<String> extra) {
        return IDS.contains(item.id()) || (!item.id().isEmpty() && extra.contains(item.id()))
                || GriffinPatterns.SPADE.compiled().matcher(EverydayText.clean(item.name())).matches();
    }

    static boolean griffin(PetReading pet) {
        return pet != null && !pet.dismissed() && GriffinPatterns.GRIFFIN.compiled().matcher(EverydayText.clean(pet.name())).matches();
    }

    static Verdict petVerdict(PetReading pet, Rarity minimum) {
        if (pet == null) return Verdict.UNKNOWN_PET;
        if (pet.dismissed()) return Verdict.NO_PET;
        if (pet.name().isBlank()) return Verdict.UNKNOWN_PET;
        if (!griffin(pet)) return Verdict.WRONG_PET;
        if (pet.rarity() == null) return Verdict.UNKNOWN_PET;
        return pet.rarity().compareTo(minimum) < 0 ? Verdict.LOW_RARITY : Verdict.OK;
    }

    static Result judge(PetReading pet, Rarity minimum, Ritual ritual, boolean held, boolean hotbar,
                        Long lastDig, long nowMillis) {
        long age = lastDig == null ? Long.MAX_VALUE : nowMillis - lastDig;
        if (age < 600_000) ritual = Ritual.ACTIVE;
        Stage stage = Stage.IDLE;
        if (ritual != Ritual.INACTIVE && (held || age < 60_000)) stage = Stage.DIGGING;
        else if (ritual == Ritual.ACTIVE && hotbar) stage = Stage.READY;
        return new Result(ritual, stage, stage == Stage.IDLE ? Verdict.IDLE : petVerdict(pet, minimum));
    }
}
