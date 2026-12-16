package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;

sealed interface WeirdoStatement {
    sealed interface Ref {}
    record Self() implements Ref {}
    record Named(String name) implements Ref {}

    record Holds(Ref who) implements WeirdoStatement {}
    record Truthful(Ref who) implements WeirdoStatement {}
    record Not(WeirdoStatement statement) implements WeirdoStatement {}
    record All(List<WeirdoStatement> terms) implements WeirdoStatement {
        public All { terms = List.copyOf(terms); }
    }
    record AtLeast(int n, List<WeirdoStatement> terms) implements WeirdoStatement {
        public AtLeast { terms = List.copyOf(terms); }
    }
}
