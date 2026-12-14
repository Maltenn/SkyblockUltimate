package io.github.maltenn.skyblockultimate.domain.fact;

/**
 * Something the game client received or showed, captured by the platform as a small immutable
 * record (docs/architecture.md section 5.1).
 *
 * <p>Facts are the only input of the domain layer. They contain no Minecraft types, so a stream
 * of them can be recorded to a file and replayed in tests without the game. Every fact type is
 * listed in {@link FactCodec}.
 */
public interface Fact {
}
