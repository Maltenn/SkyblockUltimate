# The critic: what to fail, what to build from, how to reward without a tune

2027-01-01. About 40 searches and page reads. Nobody listened to anything. Pages were read through a summarising
fetch tool, so a quotation marks what it returned, not a checked transcript. Lines marked **[I]** are my inference, not a source.

## 0. Why every round landed in the same place

**What sources say**

- The stereotype has a written recipe: "Bright. Short. Major key. Rising", a third or fifth, sharp attack, fast decay, under half
  a second, a little shimmer. "When everything sounds like a win, nothing sounds like a win." The same essay suggests the way out: longer,
  minor, falling. ([Unwinnable](https://unwinnable.com/?p=103907))
- The casino link is measured: with sound on, slot players overestimated how often they won by 24 %, without sound by 15 %
  ([Waterloo](https://uwaterloo.ca/news/news/music-gamblers-ears)). Win sounds on losses make players react to them as wins
  ([study](https://pmc.ncbi.nlm.nih.gov/articles/PMC8144080)).
- Up = success/open and down = failure/close is the textbook mapping. The same text offers a pitch-free one: things that **lock
  into place** feel rewarding, things that **break apart** feel like punishment; for a failure, take layers away or dull them instead of adding a harsh
  sound ([Audiokinetic](https://www.audiokinetic.com/en/approaching-ui-audio-ui-design-perspective-2)).
- Pitch is the weak way to tell sounds apart: "Do not use pitch on its own unless there are very big differences". New **rhythms** took
  recognition of the type from 49 % to 87 % ([Brewster 1993](https://www.dcs.gla.ac.uk/~stephen/papers/CHI93.PDF)).
- Google dropped the melody from the Pixel shutter: people "don't really want to be hearing melodies when they're taking photos"
  ([Google Design](https://design.google/library/ux-sound-haptic-material-design)). The shutter now is based on a pair of **scissors**; AI-made
  sounds came out "too perfect, too polished", so weirdness was put back; some events get no sound
  ([Google](https://blog.google/products-and-platforms/devices/pixel/google-pixel-sound-design/)).
- Stock sounds "stick out like a sore thumb" once known; one wooden door is in Diablo "and around 1000 movies"
  ([TV Tropes](https://tvtropes.org/pmwiki/pmwiki.php/Main/StockSoundEffect)).
- Complaints from players: Factorio's menu clicks feel like "a fresh installation of Windows 95", so many that they are "just noise
  in the end", and one sound is like a chalkboard ([forum](https://forums.factorio.com/viewtopic.php?p=502950)). In Path of Exile 2
  the complaint is the opposite: valuable drops are too quiet and too like ordinary loot ([forum](https://pathofexile.com/forum/view-thread/3632382)).
  Gold in Diablo III is tuned out "after an hour or so" ([Kill Screen](https://www.killscreen.com/sounds-violence)).
- What people love in this block world: the item pop, placing and breaking **bone blocks**, rain from inside
  ([Sportskeeda](https://www.sportskeeda.com/minecraft/minecraft-players-discuss-satisfying-sounds-in-game)): short, dry, physical.
  PC Gamer's favourites are largely mechanisms too: the M1 Garand clip, goggles, a vault, a grapnel
  ([list](https://www.pcgamer.com/30-great-pc-gaming-sound-effects)).

**How designers break away**

- **One place's materials.** Ghost of Tsushima's menus are recorded bamboo, wood, paper and stone ([interview](https://asoundeffect.com/ghost-of-tsushima-sound/));
  Yotei's are processed shamisen, and even other sounds pass through that instrument's body response ([interview](https://www.asoundeffect.com/ghost-of-yotei-game-audio/)).
- **The actual object.** Unpacking has over 14,000 foley files; when two things touch, the **softer** one decides the sound
  ([interview](https://www.gamedeveloper.com/marketing/auditory-tales-from-the-making-of-zen-puzzler-unpacking)). Wildfrost: one long session with a real deck
  ([interview](https://superjumpmagazine.com/wildfrosts-sound-designer-sheds-light-on-its-frosty-soundscape)).
- **Odd excitation.** Hearthstone's frost is dry ice making metal groan ([Blizzard](https://hearthstone.blizzard.com/en-us/blog/23964694/)).
- **Silence** before or after the event, neither too short to notice nor awkwardly long
  ([Wayline](https://www.wayline.io/blog/power-of-silence-game-audio), opinion without data).

**Our own four mistakes [I]**

1. Searches used result words ("level up", "notification", "achievement", "sparkle", "UI"). That finds sounds made by people following the recipe.
   **Search for objects and verbs** ("ratchet", "seed pod", "latch", "tear"), never for the moment.
2. [ui-sounds.md](../../skyblockultimate/docs/research/ui-sounds.md) itself asks for one key, fifths, a chord that opens, glassy tones. It is the recipe. Set its
   Motion column aside for this round.
3. The rounds changed the timbre and kept the gesture: note, higher note, tail. New material on the same gesture is the same sound.
4. Few sources: Kenney, one prolific Freesound author, one sample library. One author = one taste.

## 1. Checklist: an option fails if any line is true

### For every moment

- [ ] You can hum it, or a tuner shows one steady pitch for over about 120 ms (allowed only as a by-product of the object).
- [ ] The point of it is pitch going up (good) or down (bad).
- [ ] Its source name or tags contain: UI, notification, success, level up, achievement, magic, sparkle, fantasy, arcade, game.
- [ ] It works as a phone notification, a slot machine or a meditation app.
- [ ] Two layers where one would do: a click **plus** a note, an impact **plus** a shimmer. (This is what we have now.)
- [ ] A long hall reverb, or a tail that gives it its beauty.
- [ ] Energy bunched at 2.5 to 5.5 kHz with a steady ring: the most unpleasant game sounds sit there, noisy ones were rated least
      unpleasant ([small, not peer reviewed test](https://uxdesign.cc/deconstructing-unpleasantness-in-videogame-sound-effects-part-2-practice-6ea6518d41f6)).
- [ ] The same object and gesture as another option of this moment; same material at another pitch counts as the same.

**The next stereotype [I].** Swapping notes for "cosy foley" has cliches of its own. Also fail: keyboard "thock"; page turn for every
menu; coin pouch jingle; sword unsheathing; creaking chest lid; heavy stone door rumble; cork pop; match strike; quill scratch; deep cinematic thud;
finger snap; typewriter carriage **with its bell**; camera shutter for everything. At most one option of 15 may be on this list, and only if its recording is unusual.

### Per moment (all [I] except where a source above covers it)

| Id | Fail it if it is |
| --- | --- |
| click | a mouse click sample; a woodblock or "tick" with a clear note; a soft pop or bubble; a deep thock; over 120 ms |
| tab | the click, higher; a page flip; a small whoosh |
| slide | a pitch that climbs with the value; a ratchet so bright it buzzes when fast; anything with a tail |
| switch | the same click pitched up for on, down for off; a light switch twice. The pair must differ in **gesture**: latch catches / latch lets go |
| menu | whoosh in, whoosh out; the same file reversed; book open/close; an inventory zip; airy swell |
| deny | two falling notes; buzzer; "bonk"; dull low synth; a sad or comic sound. Good: something that does not give way |
| item | one pop for both; a cartoon pluck; a bag jingle. Put down has to sound heavier or flatter than pick up |
| typing | modern keyboard samples only; a typewriter bell; loud space bar; five versions that are one file pitched |
| notice | two-note ding; single glass ping; marimba; water drop; bubble |
| ready | oven ding; ta-da; rising third; alarm beeps; a stopwatch that ends in a bell |
| person | messenger pop; double ping; "psst" or any voice; door **bell**. A knock is the obvious choice: one option of 15 at most |
| warning | two same beeps; game "low health" heartbeat; synth tritone; siren |
| danger | klaxon; riser; sub drop; brass stab; anything pretty. It must cut by rhythm and dryness, not by level |
| coins | ka-ching; 8-bit coin; pouch jingle; a bright ring; a shower on every payment |
| done | rising fifth; "ding"; pen tick on paper as the only idea; a check-mark pop |
| record | fanfare; crowd cheer; stamp thud as in every stats screen; gong |
| level_up | arpeggio; chord that opens; swell then hit; shimmer tail; harp; choir; Minecraft's own level sound rebuilt |
| max_level | level_up but longer and louder; orchestra hit; timpani roll; fireworks; thunder |
| unlock | key + lock + creaking door in a row (audio cartoon); Zelda-like secret phrase; stone door |
| rare_drop | sparkle; gem "shing"; glass; a rarity chime with more notes the rarer it is; anvil clang |
| huge_drop | riser + boom + choir; slot jackpot; coin fountain; sunburst shimmer; dull (Marc's complaint): quiet, slow and without an event |
| rare_mob | mystery sting; owl or wolf; sonar ping; horror violin; twig snap as the only idea |
| trail | rising scale per dot; XP orb; bubble pops; music-box notes |
| terminal | typing beep; hacker blips; the menu click again |
| terminal_done | access granted; power-up; rising three notes; vault with bass |
| npc | babble voice; page or quill; typewriter per letter; speech bubble pop |

### Checks a script can do [I]

Steady pitch share (autocorrelation over 30 ms frames), pitch slope, tail length to -40 dB, share of energy at 2.5 to 5.5 kHz, number of onsets and the gaps between them.
For the 15 options of a moment: no two with nearly the same onset pattern **and** nearly the same spectrum. For pairs: on/off must differ in
onset count, length or envelope, not only in level or pitch.

## 2. Eighteen characters

They are kept apart by **how the sound is made** (struck, sprung, rubbed, poured, torn, blown, wound, soaked), since that is what the ear hears before the material [I].
Fit = fantasy block world, 1 to 5. Risk = danger of being annoying at 300 plays an hour (one every 12 s), 1 low to 5 high.
Both are judgement [I], not measured. "Often" = may be used for click, slide, trail, terminal, typing, coins.

| # | Character | Material and gesture | Why it is not one of the others | Fit | Risk | Often? | Strongest at |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Bone and antler | Dry bone, horn, shell buttons knocked and stacked | Hollow, dead at once; players already love the bone block | 5 | 1 | yes | click, item, trail, done |
| 2 | Watchmaker's bench | Escapement, winding crown, case snap, tweezers on brass | Tiny, **regular** machine rhythm; the only family with a steady tick | 4 | 3 | slide, trail | slide, ready, record, level_up (winding) |
| 3 | Tack room | Strap, buckle tongue, saddle leather, stirrup | Creak and slap of skin: friction that stretches | 5 | 2 | item | menu, item, switch, rare_mob |
| 4 | Games table | Dice in a cup, mahjong or domino tiles, shuffled cards, go stones | **Chance**: many small random hits that settle | 4 | 2 | yes | coins, rare_drop, tab, huge_drop |
| 5 | Quarry and dry-stone wall | Flint knapped, slate tiles, gravel, one block set on another | Mineral crack and grind, no resonance | 5 | 2 | yes | deny, done, unlock, max_level |
| 6 | Letterpress shop | Type in the case, composing stick, platen closing, sheet peeled | One heavy cycle: **load, press, release** | 4 | 2 | typing | typing, record, menu, npc |
| 7 | Stoneware kitchen | Unglazed lids, mortar and pestle, crock, salt pinch | Earthy ceramic, short and matt; never glassy or glazed | 4 | 3 | trail | menu, notice, done, ready |
| 8 | Loom and sewing box | Shuttle, heddles, shears through cloth, ripped seam, thimble, button tin | Textile: cut, tear, thread; wood only as frame | 4 | 1 | yes | tab, slide, unlock (rip), coins (button tin) |
| 9 | Harbour and boat deck | Rope on a cleat, pulley block, sailcloth slap, hull knock | Load and tension: rope pulled tight, then held | 4 | 2 | no | switch, warning, menu, huge_drop |
| 10 | Archery range | Nock on string, string let go, arrow into straw | Stored energy **let go**; very short and aimed | 5 | 3 | terminal | person, danger, rare_drop, terminal |
| 11 | Inside the piano, no notes | Key bed knocks, pedal felt, damped strings, tuning pin creak, lid | Body of an instrument with its tune removed | 3 | 2 | yes | click, typing, warning, level_up |
| 12 | Breath and reeds | Flute key pads, bellows of a squeezebox, unpitched air through a horn or conch | The only **air** family; has a human length | 4 | 3 | no | notice, person, rare_mob, max_level |
| 13 | Skins and hands | Frame drum rim, brushed skin, palm mute, clapstick | Rhythm as the message; drum played quietly with fingers | 5 | 3 | no | warning, danger, record, level_up |
| 14 | Apothecary and seeds | Corked jar, dried poppy head, rice in a wooden scoop, drawer cabinet | **Poured** grains: a sound with a quantity in it | 5 | 2 | yes | coins, trail, npc, done |
| 15 | Forest floor | Nutshell crack, pine cone, bark, twig bundle, moss step | Organic, brittle and irregular; never two alike | 5 | 2 | yes | trail, rare_mob, click, rare_drop |
| 16 | Ice and thaw | Pond ice tick, frost crunch, ice block split, meltwater | Brittle **with a crack that runs**; strange without synthesis | 4 | 3 | no | unlock, rare_drop, huge_drop, danger |
| 17 | Mill and machinery room | Waterwheel, wooden gears, pawl and ratchet, winch, big lever | Large and slow **wound-up** work; weight where #2 is tiny | 5 | 2 | no | switch, unlock, ready, max_level |
| 18 | Camera and projector | Film advance, mirror slap, slide carousel, bellows camera | Modern spring precision, several parts in 200 ms | 2 | 2 | yes | click, tab, terminal, terminal_done |

**Reserves:** Forge floor without ring (tongs, quench hiss, coal shovel; fit 5, risk 4: one step from anvil and bell). Locksmith (pins, bolts; 4, 2; near #17).
Beehive and insects (4, 5). Chain and mail (5, 4, harsh). Pond: paddle, bucket, reeds (4, 3; single drops are banned, they ping).

**Notes [I]**

- Best for constant sounds: 1, 8, 14, 15, 4, 11. Worst: 2 if it rings, 10, 12, 13, 16. Irregular, grainy and dry tires less than exact and ringing.
- 1, 11 and 18 are the nearest to the clicks Marc already likes. Offer them first at click, and judge them "lighter and cleaner".
- 18 fits the world least. Keep it for puzzles and menus, where a mechanism makes sense.
- Too close to both offer at one moment: 2 and 18 (small metal springs), 1 and 5 (dry hard knocks), 7 and 14 when jars are involved,
  9 and 17 (winch). Choose another gesture there.
- A whole set can be one character, or one area per material: menus 1, rewards 4, warnings 13. That second way is how one could stay coherent without one key.
- Fifteen for a moment = 15 characters with **one** gesture each, not five characters with three takes. Ask of each: is the verb different?

## 3. Rewards without a tune going up

All [I], built from the sources in section 0 (locking in place, rhythm over pitch, silence, odd excitation). Lengths are starting points. What replaces "pitch rises": more **objects**,
closer **rhythm**, more **weight**, nearer **distance**, or a release after **tension**.

### Level up (0.4 to 0.9 s; routine, so modest)

1. **The last tooth:** a ratchet turns three notches and the pawl drops in with more weight.
2. **Stack completed:** three stones or tiles set down, gaps shrinking, the last one flat and full.
3. **Strap tightened:** leather pulled through one hole further, buckle tongue seats.
4. **Hand rhythm:** short-short-long on a frame drum rim, always the same: recognised by rhythm.
5. **Wind and hold:** two quick turns of a clock key, then the spring holds. No chime.
6. **Press cycle:** type locked, platen closes, sheet peeled off; the peel is the pleasure.
7. **Dry to full:** the same knock on an empty box, then on a full one. Growth by body, not by note.
8. **Nut opens:** pressure creak, clean crack, two shells fall.
9. **Coming nearer:** one knock far off, one close and dry. Distance replaces pitch.
10. **Shears:** one long confident cut through heavy cloth, then the offcut lands.

*Max level:* the same object as the chosen level up, doing at last what it never did before (the strap is taken off, the wheel lets the whole load run, the stack is a wall).

### Rare drop (0.3 to 0.8 s; quick, unmistakable, unlike ordinary loot)

1. **Odd one out:** dry grains pour and one clearly heavier thing drops among them.
2. **Die settles:** two bounces, a wobble, stop. The wobble is the suspense.
3. **Arrow in straw:** string, very short gap, thud.
4. **Snap of ice:** one crack that runs left to right.
5. **Tile slapped down:** a mahjong player's winning tile, flat and proud.
6. **Cloth pulled away:** a fast tug off a table, then a small solid knock of what was under it.
7. **Seal broken:** wax or a tight lid gives way, tiny inrush of air.
8. **The hole in the sound:** our own other sounds stop for 150 ms, then one dry hit.
9. **Spring catch:** something held under tension lets go (crossbow nut, trap plate) and rattles out.
10. **Card turned:** slow slide, hold, snap flat on the felt.

### Huge drop (up to 3 s; an event in three parts: something starts, holds, lands)

1. **Whole cup of dice:** long shake, slam, silence, the cup is lifted and one die is still spinning.
2. **The load comes down:** winch pawl clicks faster, rope creaks, brake off, a heavy crate lands on planks, rope slack swings.
3. **Lake ice breaks:** a low strange groan, a crack that runs away across the whole width, pieces rock.
4. **Domino run:** a hundred tiles racing past the ear, a gap, the last big one falls.
5. **Tree falls:** two axe strokes, fibres tearing slowly, leaves, ground. Strong fit for the world; check that it is not read as chopping.
6. **Drum circle stops dead:** fast quiet hands gather, one unison hit, nothing.
7. **Vault of wood and iron:** four different bolts drawn in uneven rhythm, then only the air of a big room. No bass.
8. **Spill:** a sack splits, hundreds of heavy unminted metal pieces or beads run over wood for two seconds, the last one rolls and falls flat. Not coins ringing.
9. **Sail fills:** slack cloth flaps, one huge snap as the wind takes it, ropes go tight.
10. **Everyone at the table:** tankards, fists and feet on a long wooden table, three beats, no voices. A celebration by people, not by an orchestra.

**So it is not dull:** sudden contrast (the quiet before it), full range of sizes from crumb to crate, one surprising detail at the end, left-right width. Loudness is not needed. **So it is not
overwhelming:** one place, one action, no music bed, ends by itself. Mark its difference from rare drop with the **story**, not with more layers.

## 4. What to do with this

- Judge each found clip against section 1 before it goes on the page; write down the verb and the object, not an adjective.
- Put three rule-breakers per moment on the page (a silence, a rhythm, an animal or place). If Marc picks none of them, that is an answer too.
- "No sound" belongs among the options for tab, slide, npc and coins. Google leaves some events silent on purpose.
- Play the page in context: five clicks in a row, trail for 30 seconds, coins ten times. A single play hides everything that annoys.
- Open: only ears can settle fit, risk and "too cartoony". Anything comic (boing, squeak, wobble that is too long) is Marc's known dislike; 2 under rare drop and 10 under huge drop need that check.
