// Registers the slash commands with Discord. Run once, and again after changing src/commands.js:
//   npm run register      (reads DISCORD_APP_ID, DISCORD_BOT_TOKEN, optional DISCORD_GUILD_ID from .env)
import { COMMANDS } from '../src/commands.js';

const { DISCORD_APP_ID: app, DISCORD_BOT_TOKEN: token, DISCORD_GUILD_ID: guild } = process.env;
if (!app || !token) {
  console.error('Set DISCORD_APP_ID and DISCORD_BOT_TOKEN in tools/discord/.env first.');
  process.exit(1);
}
const url = guild
  ? `https://discord.com/api/v10/applications/${app}/guilds/${guild}/commands`
  : `https://discord.com/api/v10/applications/${app}/commands`;
const res = await fetch(url, {
  method: 'PUT',
  headers: { Authorization: `Bot ${token}`, 'Content-Type': 'application/json' },
  body: JSON.stringify(COMMANDS),
});
if (!res.ok) {
  console.error(`Discord said ${res.status}: ${await res.text()}`);
  process.exit(1);
}
console.log(`Registered ${COMMANDS.length} commands${guild ? ' in your server' : ' globally'}: ${COMMANDS.map((c) => '/' + c.name).join(' ')}`);
