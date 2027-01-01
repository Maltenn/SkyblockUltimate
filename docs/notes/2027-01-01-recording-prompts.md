### The recording guide says what to do · 2027-01-01
Marc could not tell what the `/sbu record` checklist wants. It now lists steps in plain words (`recording-hints.tsv` in domain), one
step for everything one action shows, easy ones first. 199 of the 444 lines Marc had open could never tick (item lore, name tags,
buttons matched against menu titles) and are gone. Saved ticks stay, also those of keys that left the list.
A new chat, menu title, sidebar, tab list or action bar pattern needs its key in that file, in at most 40 characters, or on a `never`
line; `RecordingHintsTest` in `bench` says which one is missing. The steps come from guides and our docs and were not all tried live.
A silent recording ticks steps too now: Marc had opened Heart of the Mountain many times with it on and was still asked for it.
The old wording, prompt by prompt, for versions up to alpha 52: [recording-prompts.md](../guides/recording-prompts.md).
