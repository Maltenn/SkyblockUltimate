# Shots for the website

One farm, one camera, 1920 x 1080: `<state>-<screen>.webp`, where the state is `vanilla` (every feature
and look of ours off), `classic`, `lite` or `overhaul`, and the screen `hud`, `pause`, `chat` or
`tooltip`. `motion-overhaul-pause-open` and `motion-overhaul-chest-open` are contact sheets of two
opening animations. A test world with sample data, not live Hypixel, and no NPC portraits.

Retake: `gradlew :platform:runClientGameTest -PsbuWebsite` (contact sheets: `-PsbuMotion`).
