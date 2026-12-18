package io.github.maltenn.skyblockultimate.features.fishing;

enum TreasureGrade {
    GOOD, GREAT, OUTSTANDING;

    static TreasureGrade of(String grade) {
        return valueOf(grade);
    }
}
