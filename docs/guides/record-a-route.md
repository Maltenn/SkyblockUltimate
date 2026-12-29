# Record a route: the Hub's Fairy Souls

**Nobody needs to record the Hub any more (Marc, 2026-12-29).** The ghost guide ([design](../design/ghost-guide/README.md), #69) finds
its own way over the ground from wherever the player starts. A recording can only begin where somebody began it.

`/sbu walk` stays for places the guide cannot work out by itself, such as a parkour with wide jumps. When one turns up, its issue
asks for that one way. It records short ways, each from one soul to the next.

## Before you start

- **Be as slow as a new player.** Take your armor off and put your pet away, so that your Speed is about 100. A jump that needs
  more is a jump they cannot make. The mod tells you when you are too fast.
- **On foot only.** No warps, no Aspect of the End or Void, no grappling hook, no mount. A teleport throws the way you are
  recording away, and you begin it again.
- Souls you already found are fine. Clicking them again counts.
- Start your screen recording if you want the video too.

## Recording

1. Go to the Hub and type `/sbu walk start`. A mark shows where the first way begins. Go there: it starts by itself.
2. Walk to the marked soul the way you would show it to a friend, and click it. The way is saved and the next one begins at once.
3. Go on like that. The card at the top left says which way you are on.

| Type | What it does |
| --- | --- |
| `/sbu walk` | How many are done |
| `/sbu walk start` | Begin, or go on with the first missing way |
| `/sbu walk redo` | Throw this try away and begin the way again |
| `/sbu walk start 12` | Record way 12 again. The old one stays until the new one is done |
| `/sbu walk stop` | End, and say where the file is. Nothing that is done gets lost |

Good to know:

- **Standing still does no harm.** Pauses are cut out later. Running back and forth is not, so use `redo` after a wrong turn.
- **Take the way that is easiest to follow**, not the fastest trick. If you know a better way than the line on the ground, take
  yours: the line only helps you find the soul.
- **The order is planned** (a round of about 7,800 blocks). If two souls are clearly in the wrong order, finish them anyway and
  say so on the issue.

## Sending it

The file is `minecraft/skyblockultimate/walks/hub.json` in your instance folder. Drop it in `#dev-chat`. It holds places, looks and jumps, no names and no times.
Do not commit it: recorded routes belong to the client, not to this public repository.

## For assistants

`core/walk` has the logic (`WalkTape`) and the file (`WalkFile`), `platform/WalkHost` the command. The order is
`core/src/main/resources/skyblockultimate/walk/hub.tsv`: the souls of `features/world`'s `fairy_souls.json` in the order
`WalkedPaths.round` gives from the Hub's spawn. When a soul moves, change its line there too (`WalkTapeTest` compares the two).
Ways whose ends did not change stay valid.
