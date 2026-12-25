// Filters the free text players write in the party finder (docs/backend.md §10): notes, and also the
// tier and the names of requirements, which are typed text too.
// Many players are children, so contact details and links are blocked outright, and a word list in
// ten languages (words.json) keeps slurs, sexual words, insults and attempts to get close out.
//
// People disguise what a filter blocks. So a text is first folded to a plain form: invisible
// characters go, look-alike letters (Cyrillic, fancy fonts) become Latin ones. Then every rule runs on
// a few readings of it (digits as letters, split words joined). What the player wrote stays as it is.

import words from './words.json';

export const MAX_NOTE = 80;

/** Letters that look like a Latin one. The word list goes through the same table, so Russian still matches. */
const LOOKALIKES = new Map([
  ...pairs('аaвbеeкkмmнhоoрpсcтtуyхxіiјjѕsԁdԛqԝwһhӏlґгєeғfиi'),
  ...pairs('αaβbεeηnιiκkνvοoρpτtυuχxγyωw'),
  ...pairs('ıiłløođdðdħhŋnɑaɡgɪiʟlʀrɴnʏyʙbɢgʜhᴀaᴄcᴅdᴇeᴊjᴋkᴍmᴏoᴘpᴛtᴜuᴠvᴡwᴢzꜰfꜱs'),
  ['ƒ', 'f'], ['×', 'x'], ['ß', 'ss'], ['æ', 'ae'], ['œ', 'oe'], ['þ', 'th'],
]);

function pairs(text) {
  const chars = [...text];
  return chars.flatMap((c, i) => (i % 2 ? [] : [[c, chars[i + 1]]]));
}

/** The plain lowercase form that all rules read. */
function fold(text) {
  const plain = text.normalize('NFKC').replace(/[\p{Cf}\u115f\u1160\u3164\u2800]/gu, '')
    .normalize('NFKD').replace(/\p{M}/gu, '').toLowerCase();
  return [...plain].map((c) => {
    const p = c.codePointAt(0);
    if (p >= 0x1f1e6 && p <= 0x1f1ff) return String.fromCharCode(97 + p - 0x1f1e6); // flag letters
    if (p >= 0x1f150 && p <= 0x1f169) return String.fromCharCode(97 + p - 0x1f150); // letters in black circles
    if (p >= 0x1f170 && p <= 0x1f189) return String.fromCharCode(97 + p - 0x1f170); // letters in black squares
    return LOOKALIKES.get(c) ?? c;
  }).join('').replace(/[。．․‧·•∙⋅●]/g, '.').replace(/[＠﹫]/g, '@').replace(/\s+/g, ' ').trim();
}

const LEET = { 0: 'o', 1: 'i', 3: 'e', 4: 'a', 5: 's', 6: 'g', 7: 't', 8: 'b', 9: 'g', '@': 'a', $: 's', '!': 'i', '|': 'l', '€': 'e', '+': 't' };

/** "7.5m" and "100k" are amounts, not disguised words: read as letters, "1.5m/run" would be a web address. */
const AMOUNT = '(?<![\\p{L}\\d.,_*-])\\d[\\d.,]*[kmbx]?(?![.,_*-]*[\\p{L}\\d])';
const DISGUISE = new RegExp(`(${AMOUNT})|[013456789]|[@$!|€+](?=[@$!|€+]*[\\p{L}\\d])`, 'gu');

/** Reads digits and signs as letters, only in chunks that have a letter: "a55" but never "455". */
function unleet(text, one) {
  return text.split(' ').map((chunk) => {
    if (!/\p{L}/u.test(chunk)) return chunk;
    // A sign counts only in front of a letter, so the "!" of "nice!" stays one.
    return chunk.replace(DISGUISE, (c, amount) => amount ?? (c === '1' ? one : LEET[c]));
  }).join(' ');
}

/** "f u c k" and "f.u.c.k" as one word. */
const joinSingles = (text) =>
  text.replace(/(?<!\p{L})\p{L}(?:[^\p{L}\p{N}]+\p{L}(?!\p{L}))+/gu, (run) => run.replace(/[^\p{L}]/gu, ''));
/** "bi.tch" and "don't" as one word. */
const joinInside = (text) => text.replace(/(?<=\p{L})[^\p{L}\p{N}\s]+(?=\p{L})/gu, '');

const PLATFORM = /^(discord|disc|insta|snap|telegram)$/;
/** Only the name of a chat platform as letters, so "disc0rd bob99" keeps the digits of the name behind it. */
const unleetPlatform = (text) => text.split(' ').map((chunk) => {
  const plain = unleet(chunk, 'i');
  return PLATFORM.test(plain) ? plain : chunk;
}).join(' ');

function readings(folded) {
  const out = new Set([folded, unleet(folded, 'i'), unleet(folded, 'l'), unleetPlatform(folded)]);
  for (const text of [...out]) {
    out.add(joinSingles(text));
    out.add(joinInside(text));
  }
  return [...out];
}

// --- word list

const escape = (c) => c.replace(/[\\^$.*+?()[\]{}|/-]/g, '\\$&');
/** "nigger" as n+i+g{2,}e+r+: stretched letters still match, a single letter never stands for two. */
const stretched = (word) =>
  word.replace(/(.)\1*/gu, (run) => (run[0] === ' ' ? '[^\\p{L}\\p{N}]+' : `${escape(run[0])}{${[...run].length},}`));

const LISTS = Object.entries(words).filter(([key]) => !['about', 'digits', 'harmless'].includes(key));
const ENTRIES = LISTS.flatMap(([, list]) => list);
const whole = ENTRIES.filter((w) => !w.startsWith('~')).map((w) => {
  const stem = w.endsWith('*');
  return stretched(fold(stem ? w.slice(0, -1) : w)) + (stem ? '\\p{L}*' : '');
});
const WHOLE = new RegExp(`(?<!\\p{L})(?:${whole.join('|')})(?!\\p{L})`, 'u');
const ANYWHERE = new RegExp(ENTRIES.filter((w) => w.startsWith('~')).map((w) => stretched(fold(w.slice(1)))).join('|'), 'u');
/** Whole entries by length, for words with letters starred out: "f*ck", "b**ch". */
const PLAIN = ENTRIES.map((w) => fold(w.replace(/[~*]/g, ''))).filter((w) => /^\p{L}{4,}$/u.test(w));

function starred(text) {
  for (const chunk of text.match(/[\p{L}*#]+/gu) ?? []) {
    if (!/^\p{L}[\p{L}*#]*\p{L}$/u.test(chunk) || !/[*#]/.test(chunk)) continue;
    const re = new RegExp(`^${chunk.replace(/[*#]/g, '\\p{L}')}$`, 'u');
    if (PLAIN.some((w) => re.test(w))) return true;
  }
  return false;
}

const HARMLESS = new RegExp(`(?<!\\p{L})(?:${words.harmless.map((w) => stretched(fold(w))).join('|')})(?!\\p{L})`, 'gu');

const badWord = (raw) => {
  const text = raw.replace(HARMLESS, ' ');
  return WHOLE.test(text) || starred(text) || ANYWHERE.test(text) || ANYWHERE.test(text.replace(/[^\p{L}]/gu, ''));
};

// --- links and contact details

/** Endings of web addresses. Left out: "no", "it", "at", "to" and the like, which are words ("T4.no afk"). */
const DOMAINS = 'com|net|org|gg|io|me|tv|ly|xyz|co|ru|de|uk|us|app|dev|link|site|online|store|shop|club|info|biz|eu|fr|es|pl|nl|br|tr|cc|su|ua|top|fun|gl|ink|page|cloud|gift|gifts|chat|bio|lol|cz|ch|se|dk|ro|jp|cn|kr|ca|au';
const DOT = '(?:dot|punkt|punto|ponto|point|kropka|nokta|tocka|точка)';

const BLOCKED = [
  { re: /(https?:|h\w\wps?:|www\s*\.)\s*\S+/, why: 'links' },
  { re: new RegExp(`(?<![\\p{L}\\p{N}])[a-z0-9-]*[a-z][a-z0-9-]*\\.(${DOMAINS})(?![\\p{L}\\p{N}])`, 'u'), why: 'links' },
  // Any ending when a path follows: t.me/name, youtu.be/abc
  { re: /[a-z0-9-]{1,30}\.[a-z]{2,10}\/[a-z0-9]/, why: 'links' },
  { re: /[a-z0-9]\s*[([{<]\s*(\.|dot)\s*[)\]}>]\s*[a-z]{2}/, why: 'links' },
  { re: /[a-z0-9]\s+\.\s*(com|org|xyz|ru|io|tv|gg)(?![\p{L}\p{N}])/u, why: 'links' },
  { re: /[a-z0-9]{3,},com(?![\p{L}\p{N}])/u, why: 'links' },
  { re: /[a-z0-9]\.\s+(com|org|xyz)(?![\p{L}\p{N}])/u, why: 'links' },
  { re: new RegExp(`[a-z0-9]\\s+${fold(DOT)}\\s+(com|net|org|gg|io|ru|xyz|de|tv|pl|fr|es|it|br|tr|nl)(?![\\p{L}\\p{N}])`, 'u'), why: 'links' },
  { re: /discord(app)?\s*[.,/]?\s*(gg|com\/invite)(?!\p{L})/u, why: 'invite links' },
  { re: /[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}/, why: 'email addresses' },
  // Not a price: "carry @200k"
  { re: /(^|[\s:(])@(?!\d[\d.,]*[kmb]?(?![a-z0-9_.]))[a-z0-9_.]{2,}/, why: 'social handles' },
  // Old Discord names: bob#1234
  // Not a place on a leaderboard: "lb #1200", "rank #1532"
  { re: /(?<![a-z0-9_.])(?!(lb|leaderboard|rank|ranked|top|place)\s?#)[a-z0-9_.]{2,}\s?#\s?\d{4}(?!\d)/, why: 'social handles' },
  // Not "sc > 40" (sea creature chance), "dc = kick" or "discord: optional"
  { re: /\b(discord|disc|dc|dsc|ig|sc|snap|insta|tg|wa|fb|vk)\s*(name|tag|id|is|ist)?\s*[:=>](?!=?\s*(\d{1,3}(?![\d_.]*[a-z_\d])|(kick|ban|no|yes|none|optional|needed|required|not needed|not required|must)\b))/, why: 'contact details' },
  // Not "insta sell" or "insta kill"
  { re: /\binsta\b(?!\s?-?\s?(sell|sold|buy|bought|kill|mine|break|clear|join|inv|warp|leave|kick|ready|(starts?|leaps?|queue|requeue|reparty|boss|blood|terms?|melody|core|pay|paid|craft|fill|swap|drop|dead|death|open|go|remove|ban|dc|[1il]\s?(shot|tap|hit))(?![a-z0-9_.])))/, why: 'contact details' },
  { re: /\b(my|mein|meinem|mon|mi|meu|mio|moj|benim)\s+([a-z]+\s+)?(discord|dc|dsc)\b/, why: 'contact details' },
  { re: /\b(add|dm|pm|msg|message|write|schreib)\b(\s+(me|mir|on|via|in|at|auf|sur|en|no|su|op)\b){1,3}[^.!?]{0,12}\b(discord|dc|dsc)\b/, why: 'contact details' },
  // "discord bob_12": a name with a digit or an underscore right behind it
  { re: /\b(discord|disc|dc|dsc)\s+(?=[a-z0-9_.]*[a-z])(?=[a-z0-9_.]*[\d_])(?!\d+(m|min|mins|s|sec|h)\b)[a-z0-9_.]{3,}/, why: 'contact details' },
  // The same for short forms that are also game talk: "ig bobby99", but not "sc chance40"
  { re: /\b(ig|sc|snap|tg|yt)\s+(?!(lvl|level|cata|class|chance|skill)\d)(?=[a-z.]{3,}[\d_]|[a-z]+_)[a-z0-9_.]{4,}/, why: 'contact details' },
  // "im 12" and "im 12, you?", but not "im 12 kills away"
  { re: /\b(im|i m|i am|i'm|ich bin|age|alter)\s*[:=]?\s*([89]|1[0-7])\s*($|[,!?;)]|\.\s*$|(and|und|girl|boy|male|female)\b|[mfw]\s*$)/, why: 'personal details' },
  { re: /\b([89]|1\d)\s?(yo|y o|y\/o|yrs?\s?old|years?\s?old|jahre alt|ans|anos|anni|jaar|lat|yasinda|yas)\b/, why: 'personal details' },
  { re: new RegExp(`(?<!\\d)([89]|1\\d)\\s?(${['лет', 'года', 'годиков'].map(fold).join('|')})(?!\\p{L})`, 'u'), why: 'personal details' },
];

const DIGIT_WORDS = new Map(Object.entries(words.digits).flatMap(([digit, names]) => names.map((name) => [fold(name), digit])));

/** "coords 512 106 551" or "512 106 -551": three numbers that can be a place in the game. */
function coordinates(run, folded, at) {
  const parts = run.split(/[\s,/|]+/);
  if (parts.length !== 3 || !parts.every((p) => /^-?\d{1,4}$/.test(p)) || Math.abs(parts[1]) > 256) return false;
  return /[\s,]-/.test(run) || folded[at - 1] === '-' || /\b(coords?|cords?|koords?|xyz|pos)\b/.test(folded);
}

/** A big number of coins ("1,250,000,000") or a list of round stats ("100 200 300"). A phone number begins with 0 or is grouped otherwise. */
function roundNumbers(run) {
  if (run.startsWith('0')) return false;
  if (/^\d+0{3}$|^\d{1,3}([\s,.]\d{3})*[\s,.]000$/.test(run)) return true;
  return run.split(/\D+/).every((part) => /\d0$/.test(part));
}

/** Digits written apart, as words, with an o for a zero: "0 7 7 0 0", "seven seven zero", "O77OO". */
function phoneNumber(folded) {
  if (/\+\d[\d\s().-]{7,}|(?<!\d)\d{3}[\s.-]\d{3}[\s.-]\d{4}(?!\d)|\d{10,}/.test(folded)) return true;
  let spelled = 0;
  const text = folded.replace(/\p{L}+/gu, (w) => {
    if (!DIGIT_WORDS.has(w)) return w;
    spelled++;
    return DIGIT_WORDS.get(w);
  }).replace(/(?<=\d[\s.-]?)o+(?!\p{L})|(?<!\p{L})o+(?=\d)/gu, (run) => '0'.repeat(run.length))
    .replace(/(?<![\p{L}\d])[il](?=\d)|(?<=\d)[il](?![\p{L}])/gu, '1');
  for (const { 0: run, index } of text.matchAll(/\d(?:[\s()./\\_,|:*~-]{0,3}\d)*/g)) {
    const digits = run.replace(/\D/g, '');
    if (roundNumbers(run) || coordinates(run, text, index) || amount(run, text.slice(index + run.length))
      || (spelled === 0 && timesOrLevels(run, text.slice(0, index)))) continue;
    if ((digits.length >= 9 || (spelled >= 4 && digits.length >= 6))) return true;
  }
  return false;
}

/** What a run of digits must not be for a phone number: "5:30, 5:45, 6:10" are times, 45 48 42 after "cata" are levels. */
function timesOrLevels(run, before) {
  if (/^[1-9]?\d:[0-5]\d((\s|, ?| ?\/ ?)[1-9]?\d:[0-5]\d)+$/.test(run)) return !run.startsWith('0');
  return /(?<!\p{L})(cata|class|avg|average|lvls?|levels?)\s*:?\s*$/u.test(before) && /^[1-6]\d((\s|, ?| ?\/ ?)[1-6]\d)+$/.test(run);
}

/** "104,672,425 xp": grouped like an amount, and it says of what. */
const amount = (run, after) =>
  /^[1-9]\d{0,2}(,\d{3})+$/.test(run) && /^\s?(xp|exp|coins?|nw|networth|hp|ehp|dps|dmg|damage|powder|motes)(?!\p{L})/u.test(after);

/**
 * Returns the cleaned note (trimmed, whitespace collapsed, control and invisible characters removed),
 * or {error} with a reason that can be shown to the player.
 */
export function cleanNote(text) {
  if (text == null || text === '') return { note: '' };
  if (typeof text !== 'string') return { error: 'note must be text' };
  const tooLong = { error: `note is longer than ${MAX_NOTE} characters` };
  if (text.length > MAX_NOTE * 10) return tooLong;
  const note = text.normalize('NFKC')
    .replace(/[\p{Zl}\p{Zp}\t\n\r]/gu, ' ')
    .replace(/[\p{Cc}\p{Cf}\p{Co}\p{Cs}§\u115f\u1160\u3164\u2800]/gu, '')
    .replace(/(\p{M}{2})\p{M}+/gu, '$1') // piles of accents that spill over other lines
    .replace(/\s+/g, ' ').trim();
  if (note.length > MAX_NOTE) return tooLong;
  const folded = fold(note);
  if (phoneNumber(folded)) return { error: 'notes cannot contain phone numbers' };
  for (const reading of readings(folded)) {
    for (const { re, why } of BLOCKED) {
      if (re.test(reading)) return { error: `notes cannot contain ${why}` };
    }
    if (badWord(reading)) return { error: 'notes cannot contain insults, sexual words or private questions and contacts' };
  }
  return { note };
}
