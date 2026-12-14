// Prints the link that adds the bot to your server.
// Administrator is only needed while setup-server.mjs builds the server; the slash commands need no
// bot permissions at all, so you can take the bot's Administrator role permission away afterwards.
const app = process.env.DISCORD_APP_ID;
if (!app) {
  console.error('Set DISCORD_APP_ID in tools/discord/.env first.');
  process.exit(1);
}
console.log(`Open this link and pick your server:\nhttps://discord.com/oauth2/authorize?client_id=${app}&scope=bot+applications.commands&permissions=8`);
