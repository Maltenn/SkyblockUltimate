### Recording prompts explained · 2027-01-01
Marc could not tell what the `/sbu record` checklist wants. [recording-prompts.md](../guides/recording-prompts.md) explains each prompt.
Found on the way, not fixed: of the 444 lines open for Marc, 199 can never tick, because `RecordingGuide.accept` has no route for
their key (`item.*`, `garden.level.*`, `tag.*`, `autocomplete.*`) or a `menu.*` pattern is a button, not a title. `Hints.of` words them
as chat messages, and in catalogue order they end up filling the four lines of the panel.
A new pattern for the checklist needs its own line in `Hints`; without one the player only sees the raw example.
