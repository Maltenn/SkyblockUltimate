# Steps only Marc can do

From Marc's answers to [Decisions for Marc](../decisions-for-marc.md) (2026-12-15). Each one
creates an account, spends money or handles a key, so an assistant writes the steps and Marc does
them. Tick an item off by commenting on its issue. In order of urgency.

## 0. Discord: switch on the name map (2 minutes, now)

Both Discord ids are now in `USER_MAP` (decision 1.3). An assistant has already copied the current
`tools/discord` into `G:\SkyblockUltimate\discord-bot` (your `.env` is untouched). In that folder:

```
npm run register
npm run deploy
```

`deploy` makes the ids live (`/start` assigns the right person, `/next` with no option shows your
own list). `register` is only needed once to add `/next` if it is not in Discord yet; running it
again does no harm.

## 1. Microsoft app and Mojang review (#80, decision 1.1, now)

From a **new project Microsoft account**, not your personal one. The six steps are on
[issue #80](https://github.com/Maltenn/SkyblockUltimate/issues/80). Comment there with the date you
sent the form, and put the client ID in our notes (it is not a secret, but keep it out of chat).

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

**Content-signing key** (signs the launcher's mod manifests). On your PC, in `G:\SkyblockUltimate`
on an up-to-date main:

```
cd launcher
cargo run -p sbu-launcher-core --example manifest_tool -- keygen %USERPROFILE%\sbu-content.key
```

1. It prints a public key line. Paste that line into a comment on #144 (public keys are safe to
   share); an assistant adds it to `launcher/app/keys/content-keys.txt`.
2. GitHub → Maltenn/SkyblockUltimate → Settings → Secrets and variables → Actions → New repository
   secret: name `SBU_CONTENT_SIGNING_KEY`, value = the one line inside `sbu-content.key`.
3. Write the line down twice (you and Lucas), then delete `sbu-content.key`.

Signed manifests are published as release assets in SkyblockUltimate-Data (decision 4.2).

**Launcher self-update key** (Tauri updater):

```
npx @tauri-apps/cli signer generate -w %USERPROFILE%\sbu-updater.key
```

1. Choose a password when asked. It writes the private key and `sbu-updater.key.pub`.
2. Secrets in the same place: `TAURI_SIGNING_PRIVATE_KEY` (contents of `sbu-updater.key`) and
   `TAURI_SIGNING_PRIVATE_KEY_PASSWORD`.
3. Paste the contents of `sbu-updater.key.pub` into a comment on #144.
4. Written backup of the private key and the password, as above; then delete the private key file.

## 4. Domain skyblockultimate.com (#81, decision 2.1, before beta)

Not registered as of 2026-12-15 (the .com registry has no record of it). Prices checked that day:

| Registrar | First year | Renewal |
| --- | --- | --- |
| Cloudflare Registrar | $11.17 | $11.17 |
| Porkbun | $11.81 | $11.81 |
| Namecheap | $11.58 | $20.18 |
| GoDaddy | $13.19 | $23.19 |

Recommended: **Cloudflare Registrar** (at cost, no markup on renewal, and the backend already runs
there). Cloudflare dashboard → Domain Registration → Register Domains → `skyblockultimate.com`,
1 year, auto-renew on, contact details private (Cloudflare redacts them by default). Comment on #81
when done.

## 5. Cloudflare terms and rate limits (#102, decision 3.2, before beta)

In the Cloudflare dashboard: accept Cloudflare's **Data Processing Addendum** (an assistant looks
up the current menu path when #102 is picked up), then add rate-limiting rules per IP on `/v1/auth` and `/v1/party` of the backend (an assistant writes the exact rule
values in #102 when it is picked up).

## 6. Ko-fi and GitHub Sponsors (#82, decision 2.2, at first beta)

Marc holds both, set up at the first beta. Not now.
