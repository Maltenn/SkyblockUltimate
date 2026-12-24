// Text that other people wrote (Discord names, GitHub titles, player names) made safe to show.

/**
 * One line of plain text for Discord and GitHub: no formatting, no links hidden behind other words,
 * no pings. The repository is public, so anybody can put such things in an issue title.
 */
export function plain(value, max = 200) {
  const line = String(value ?? '')
    // Control characters, and the invisible ones that make text read backwards.
    .replace(/[\u0000-\u001f\u007f\u2028\u2029]+/g, ' ')
    .replace(/[\u200b\u200e\u200f\u202a-\u202e\u2060-\u2069\ufeff]/g, '')
    .trim();
  const chars = [...line];
  const short = chars.length > max ? `${chars.slice(0, max - 3).join('')}...` : line;
  return short
    // A backslash does not reliably stop a bracket from closing a link's text, so brackets become round.
    .replace(/\[/g, '(').replace(/\]/g, ')')
    .replace(/[\\*_~`|<>]/g, '\\$&')
    // An invisible space after @ stops @everyone, <@id> and GitHub's @login.
    .replace(/@/g, '@\u200b');
}

/** Error text without our own secrets: a badly pasted token can show up in a fetch error. */
export function hideSecrets(text, env) {
  let out = String(text ?? '');
  for (const key of ['GITHUB_TOKEN', 'ADMIN_TOKEN']) {
    const secret = env[key];
    if (!secret) continue;
    for (const form of [secret, secret.trim()]) if (form) out = out.replaceAll(form, '(hidden)');
  }
  return out;
}
