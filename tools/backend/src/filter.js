// Filters the only free text players write: party notes (docs/backend.md §10).
// Many players are children, so contact details and links are blocked outright.
// A multilingual word list comes later; this blocks the patterns that matter most for safety.

export const MAX_NOTE = 80;

const BLOCKED = [
  { re: /(https?:\/\/|www\.)\S+/i, why: 'links' },
  { re: /\b[a-z0-9-]+\.(com|net|org|gg|io|me|tv|ly|xyz|co|ru|de|uk|us)\b/i, why: 'links' },
  { re: /discord(app)?\s*\.?\s*(gg|com\/invite)/i, why: 'invite links' },
  { re: /[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}/i, why: 'email addresses' },
  { re: /\+\d[\d\s().-]{7,}|\b\d{3}[\s.-]\d{3}[\s.-]\d{3,4}\b|\b\d{10,}\b/, why: 'phone numbers' },
  { re: /(^|\s)@[A-Za-z0-9_.]{2,}/, why: 'social handles' },
  { re: /\b(insta(gram)?|snap(chat)?|tiktok|whats\s*app|telegram|kik|twitter)\b|\bdiscord\s*:/i, why: 'contact details' },
];

/**
 * Returns the cleaned note (trimmed, whitespace collapsed, control and invisible characters removed),
 * or {error} with a reason that can be shown to the player.
 */
export function cleanNote(text) {
  if (text == null || text === '') return { note: '' };
  if (typeof text !== 'string') return { error: 'note must be text' };
  // eslint-disable-next-line no-control-regex
  const note = text.normalize('NFKC').replace(/[\u0000-\u001f\u007f§]|\p{Cf}/gu, '').replace(/\s+/g, ' ').trim();
  if (note.length > MAX_NOTE) return { error: `note is longer than ${MAX_NOTE} characters` };
  for (const { re, why } of BLOCKED) {
    if (re.test(note)) return { error: `notes cannot contain ${why}` };
  }
  return { note };
}
