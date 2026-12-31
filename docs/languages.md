# SkyBlock in the player's language

`everyday.game_language`, off by default. Turned on, SkyBlock's short, fixed texts show in Minecraft's own language: German,
Spanish and French are built in, and a player can add any other. Wish 5 of [player-wishes.md](research/player-wishes.md) (#1721).

## Was it worth building?

**The part that is short and certain, yes. Whole sentences, no.** What the decision rests on (2026-12-31):

| Question | Finding |
| --- | --- |
| Who asks | Two mods with 5,336 and 4,323 downloads, both alive (updated in December). Small beside the big mods, but nobody big has it: SkyHanni only sends chat to an online translator |
| How they do it | `hypixel-npc-and-items-translate` sends text to Google, Gemini, Groq and others. `skyblock-translator` has about 300 bundled words in Russian and French, the rest goes online |
| What fixed phrases reach | Of 52,895 lines on 7,620 different icons in our live recordings, **274 phrases translate 39%**: 98% of the click hints, and at least one line on 94% of the icons. `GlossaryProofTest` counts it again on every build |
| What they do not reach | Descriptions. There are tens of thousands of different lines, Hypixel changes them weekly, and word by word they come out worse than English |

The recordings are from one late-game player who opened nearly every menu, so a new player's share may differ.
Neither mod's word list was used, though both are MIT: we translate what our recordings contain, and wrote every phrase ourselves.
**No native speaker has read the Spanish and French yet.** Armor and tools have the names Minecraft uses in each language.

## What it does

- **Tooltips and menus:** click hints, rarity lines, statistics, prices, progress, "This item can be reforged!". Menu buttons
  such as Go Back and Next Page. **Holding Left Alt** (Controls, "Tooltips: original English") shows the game's own words. It is not Shift,
  because Shift already swaps the lore of a priced item for what its price is made of.
- **Chat:** a few server messages. The English line shows under the mouse.
- **NPC dialogue:** the first lines of Mort, in chat and in our box, and whatever the player adds.
- `/sbu language` says what is loaded and where the player's file is; `add`, `remove` and `reload` change it.

**What stays English:** names of items, menus, places and events, because players trade, search and follow guides with them; what other
players write; lines whose click runs a command; scoreboard and tab list (short on room, and our own cards show most of it).

**Only the drawing changes.** Every reader, pattern, guard, recording, search index and copied line has the English text. Our item card is laid
out by the English words first and translated piece by piece. The chat search finds a line by both languages. Nothing leaves the PC.

## The files

Ours: `core/src/main/resources/skyblockultimate/languages/<code>.txt`. The player's: `config/skyblockultimate/languages/<code>.txt`, named
after Minecraft's language without its country (`de`, `pl`). The player's phrases win over ours, and the file can be passed to a friend as it is.

```
[button]
click = Klick

[action]
view details = Details ansehen

[lines]
{button} to {action}! = {button}: {action}
Buy price: {n} coins = Kaufpreis: {n} Coins
```

- One phrase in a line, `English = own words`, and always the **whole line** of the game. `#` starts a comment.
- `[lines]` are tooltips, `[names]` menu buttons, `[chat]` server messages, `[npc]` what NPCs say, `[any]` all four.
- Every other heading is a list of words. `{button}` in a phrase stands for one word of that list, and the phrase only counts when the word is known.
- `{n}` is a number with its signs and icons, `{text}` anything. Two of a kind are `{n}` and `{n2}`. Their order may change.
- A word in small letters stands for every spelling (`click`, `Click`, `CLICK`).
- A line that cannot be used is named in the log and the rest still counts.

**A new language of ours:** copy `de.txt`, translate the right side, add the code to `GlossaryProofTest.LANGUAGES`. The test wants the same phrases in every
language, and each English phrase seen in a live recording. Keep to what is short and certain, and write label and value side by side
(`EPISCH · SCHWERT`), so that no adjective has to agree with a noun.

Cost: whole lines are looked up, never searched, and the last 512 are remembered, also those without a translation. `:bench:run` has the
work as `translate tooltip`, charged to `core.game_language`.

## Our own mod in other languages

Not possible as a whole today. Counted on 2026-12-31:

| Text | How much | Translatable? |
| --- | --- | --- |
| Names, descriptions and search words of features and settings, key names | 9,038 entries, about 56,000 words, in 17 `lang/en_us.json` files | Yes, with a normal language file or resource pack; none exists yet |
| Cards, alerts, panels, pages, commands | about 3,100 places in Java that build a piece of a card, plus alerts and command answers | No, written in the code in English |

Translating the settings alone would give a menu in German over cards in English. Moving the cards to language files touches every feature, and each
new line would then need every language. That is a project of its own for after the beta, if players ask for it.
