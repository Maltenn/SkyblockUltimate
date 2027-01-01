# Steps only Marc can do

From Marc's answers to [Decisions for Marc](../decisions-for-marc.md) (2026-12-15). Each one
creates an account, spends money or handles a key, so an assistant writes the steps and Marc does
them. Tick an item off by commenting on its issue. In order of urgency.

## 0. Discord: switch on the name map

**Done 2026-12-28.** After a change to `tools/discord`, run `npm run deploy` in `G:\SkyblockUltimate\discord-bot` again.

## 1. Microsoft app and Mojang review (#80, decision 1.1)

**Done: approved on 2026-12-19.** What was set up:
- **Project email:** `dev@skyblockultimate.com` (Cloudflare Email Routing, forwards to the project
  Outlook inbox). Its MX, SPF and DKIM records are in Cloudflare DNS. It can receive, not send;
  sending needs a mail host (for example Zoho Mail free) if we ever want it.
- **Project Microsoft account:** the existing project Outlook account, with
  `dev@skyblockultimate.com` added as a sign-in alias. Turn on two-step verification there if it is
  not on yet.
- **App registration:** see [launcher.md §7](../launcher.md#7-sign-in) for the IDs.
- **Mojang form** (https://aka.ms/mce-reviewappid): answers below. Open it while signed in, check
  them, and press Submit. Then comment the date on #80.

| Question | Answer |
| --- | --- |
| Read the EULA and Usage Guidelines | Yes (read them first: https://aka.ms/mcusageguidelines) |
| Contact | dev@skyblockultimate.com |
| Request type | New AppID for Approval |
| Application name | Skyblock Ultimate |
| Application ID | ede2a781-4681-4647-a818-7da3eba148eb |
| Tenant ID | 8824e5af-20bc-45cd-86ed-62e46e88fec7 |
| Website | https://github.com/Maltenn/SkyblockUltimate (project domain: skyblockultimate.com) |
| Justification | Open-source launcher; installs the official game, Fabric and our mod; Microsoft sign-in (PKCE, loopback redirect, Xbox Live, XSTS, Minecraft login, entitlement check); refuses to launch without ownership; tokens only in the OS keychain; scopes XboxLive.signin and offline_access. |
| Other | The app is owned by the project Outlook account; dev@ is its alias. |

## 2. Windows code signing: Azure Artifact Signing, individual (#144, decision 2.3)

Needed before the first public launcher build; the closed beta can run unsigned. Individual
validation is open to developers in the United States and Canada. About $10 a month for the Basic
tier (5,000 signatures a month); check the price shown before you confirm.

1. Use the same project Microsoft account as step 1. In the Azure portal, make sure the billing
   account type is **Individual** and its legal name and address match your government ID exactly.
2. Subscriptions → your subscription → Resource providers → register **Microsoft.CodeSigning**.
3. Search **Artifact Signing Accounts** → Create: a new resource group `sbu-signing`, account name
   `sbusigning`, the region closest to you, tier **Basic**.
4. Give yourself the **Artifact Signing Identity Verifier** role on the account (Access control),
   then **Identity validation → New identity → Public → Individual**. It asks for a photo of your ID
   and a selfie. Wait for "Completed" (usually hours to a few days).
5. **Certificate profiles → Create → Public Trust**, name `sbu-launcher`, pick the validated identity.
6. Tell an assistant when 5 is done. It will write the GitHub Actions step and tell you the exact
   app registration and secrets to add (a service principal with the signer role; the secret values
   go in GitHub's settings, never in chat).

## 3. Launcher keys (#144, decisions 4.1 and 4.3, now)

Two keys, each kept apart from every other key. For both: the private half goes **only** into a
GitHub secret and onto a **written backup** (printed or handwritten) that you and Lucas each keep
somewhere safe. Never commit it, paste it in chat or put it in a cloud note.

**Content-signing key: done.** The steps, in case it is ever replaced (signs the launcher's mod list; Install in the launcher needs it). On your
PC, in `G:\SkyblockUltimate` after `git pull` (needs only Node):

```
node tools/launcher/keygen.mjs
```

1. It prints `Public key (safe to share): ...`. Paste that line in the thread (or a comment on
   #144); an assistant adds it to `launcher/app/keys/content-keys.txt`.
2. GitHub → Maltenn/SkyblockUltimate → Settings → Secrets and variables → Actions → New repository
   secret: name `SBU_CONTENT_SIGNING_KEY`, value = the one line inside
   `%USERPROFILE%\sbu-content.key` (open it with Notepad).
3. Write the line down twice (you and Lucas), then delete `sbu-content.key`.

Then an assistant runs the **Launcher content** workflow, which publishes the signed list on this
repository's release `content-stable` (docs/launcher.md §5).

**Launcher self-update key** (Tauri updater):

```
npx @tauri-apps/cli signer generate -w %USERPROFILE%\sbu-updater.key
```

1. Choose a password when asked. It writes the private key and `sbu-updater.key.pub`.
2. Secrets in the same place: `TAURI_SIGNING_PRIVATE_KEY` (contents of `sbu-updater.key`) and
   `TAURI_SIGNING_PRIVATE_KEY_PASSWORD`.
3. Paste the contents of `sbu-updater.key.pub` into a comment on #144.
4. Written backup of the private key and the password, as above; then delete the private key file.

## 4. Domain skyblockultimate.com (#81, decision 2.1)

**Done: bought 2026-12-17 at Cloudflare Registrar**, $11.17 a year. Email Routing is on (§1).

## 5. Cloudflare terms (#102, decision 3.2, before beta)

In the Cloudflare dashboard: accept Cloudflare's **Data Processing Addendum** (an assistant looks up the current menu path with you).
Rate limits need no dashboard rules: they are in the backend's own code and `wrangler.toml`, and `/v1/health` shows `"limits":true` when
they are on. The five limiter ids (`namespace_id` 102001 to 102005) must not be used by another Worker in the account.

## 6. Ko-fi and GitHub Sponsors (#82, decision 2.2, at first beta)

Marc holds both, set up at the first beta. Not now.

## 7. Discord application for Rich Presence (qol-discord)

1. Create **Skyblock Ultimate** at the [Discord Developer Portal](https://discord.com/developers/applications). Avoid using Hypixel or SkyBlock alone as the app name.
2. Copy the public Application ID into `DiscordApp.ID` or send it to the assistant. No token or secret is needed.
3. Under Rich Presence > Art Assets, upload a 512 x 512 image called `logo`.
4. Later, upload artwork named after our island ids and add those ids to `DiscordApp.IMAGES`.

## 8. A steady timer for the price updates (#1277)

**Marc set it up; it runs since 2027-01-01.** A Cloudflare Worker (`tools/prices-timer`) starts the price job every 15 minutes, because GitHub
alone started it only every 4 to 8 hours. It costs nothing. Setup, if ever needed again: `npx wrangler@4 deploy` in `tools\prices-timer`, then the token below.

- The GitHub token ends one day. Then prices fall back to GitHub's own schedule. Make a new one (only `SkyblockUltimate-Data`, **Actions** read
  and write; any name on GitHub). In Cloudflare open the Worker, **Settings**, **Runtime variables and secrets**, and save it as the secret named
  exactly `GITHUB_TOKEN`: under any other name the timer runs without a token and nothing happens. Never send it to anyone, assistants included.
- The [prices runs](https://github.com/Maltenn/SkyblockUltimate-Data/actions/workflows/prices.yml) show whether it works: the timer's runs are
  marked `workflow_dispatch` and come at 11, 26, 41 and 56 past the hour. For the reason of a failure, run `npx wrangler@4 tail` in
  `tools\prices-timer` and wait for the next start: 401 means a wrong or ended token, 403 one without **Actions**.

To stop it: `npx wrangler@4 delete` in the same folder, and delete the token on GitHub.
