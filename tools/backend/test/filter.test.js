// Both sides of the text filter: what must not get through, also disguised, and the normal game talk
// that must. When a player reports a wrong refusal, add the sentence to ALLOWED first.
import { describe, expect, it } from 'vitest';
import { cleanNote } from '../src/filter.js';

const passes = (text) => cleanNote(text).error ?? 'ok';

const ALLOWED = [
  // names from the game
  'Bloodfiend T5', 'Shadow Assassin set', 'Voidgloom Seraph T4', 'T5 Rev', 'Sven Packmaster T4', 'Tarantula Broodfather',
  'Inquis hunt', 'Minos Inquisitor', 'King Minos', 'Mythological Ritual', 'Manticore', 'Titanium', 'Titanic', 'Glacite Tunnels',
  'Mithril Drill SX-R326', 'Cocoa Beans', 'Euclids Wheat Hoe', 'Fungi Cutter', 'DNA Analyzer', 'Museum', 'Rancher Boots', 'Hyperion',
  'Thunder and Jawbus', 'Scatha', 'Jormung', 'Cumulus', 'Bass', 'Raw Shiitake', 'Dirt Bike', 'Grappling Hook', 'Peacock', 'Vanquisher', 'Bonzo Staff',
  'Moby-Duck', 'Great White Shark', 'Nutcracker', 'Ananke', 'Magma Cube Boss', 'Bal', 'Arachne', 'Dante', 'Kuudra T5 infernal',
  // what people write
  'carry 100k', 'T4 carries 1.5m each', '10x T4 carry 12,500,000', 'need 2 more for 3/5, chill', 'lf1m', 'lfm lvl 200+, 1b+ nw',
  'no afk, no kick', 'gg ez', 'chill. gg only', 'last spot!!!', 'be nice!', 'read this: no leeching', 'mf 300+ pls', 'cata 40+ class 45',
  'x -512 y 78 z 120', 'coords 123 64 -456', 'skill avg 50, mp 1200', 'eman 7, blaze 7, wolf 8', 'ehp 100k dps 5m', '1,250,000,000 nw',
  '100 200 300 400', 'T4.no afk', 'need mic. voice on', 'voice on discord', 'no discord needed', 'dc 5 min', 'insta sell price', 'insta kill',
  'ign in chat', 'i pay 500k', 'day 31 event', 'been playing 3 years', 'assist needed', 'classic', 'pass me', 'grass block', 'glass',
  'analysis', 'analyse', 'scunthorpe', 'therapist', 'grape', 'cockpit', 'dickens', 'essex', 'sussex', 'button', 'swank', 'saturday',
  'canal', 'document', 'accumulate', 'circumstance', 'spicy', 'shiitake', 'matsushita', 'niger',
  // other languages, plain requests
  'suche 2 leute, ruhig', 'noch 1 platz frei', 'cherche 1 joueur', 'busco 2 para diana', 'procuro 1 para pesca', 'cerco gruppo',
  'szukam 1 osoby', '1 kisi lazim', 'нужен 1 игрок, без афк', 'zoek nog 1 speler', 'с дианой помогу', '하나 더', '募集中',
  'one two three go', 'tres por dos', 'un dos',
  // prices, rates and places, which look like links, handles or phone numbers
  '1.5m/run', '4.5m/each', 'T4 carry 1.5m/boss', '7.5m/h', 'carry @200k each', 't5 @1.5m', 'sc > 40', 'sc: 60+', 'sc = 100%', 'dc = kick',
  'coords 512 106 551', '-523 104 -456', '512 106 -551', 'im 12 kills away', 'im 10k ehp', 'im 15m away', 'i am 9 levels short', 'sc chance40',
  // dungeon and Kuudra talk
  'f7 carry 3m, insta start', 'insta leap to me', 'insta requeue', 'insta boss', 'insta terms', 'insta pay', 'insta 1 shot', 'insta 1shot', 'insta dc',
  'runs 5:30, 5:45, 6:10', 'pb 5:12 5:31 5:46', 'cata 45 48 42 44 46', 'class avg 45, 46, 47, 48, 50', 'need 104,672,425 xp', '123,456,789 coins',
  'dc: no', 'discord: optional', 'dc: not needed', 'lb #1200 diana', 'rank #1532',
  'F7 S+ 300 score', 'need healer and tank cata 40+', 'i4 done, ee2 ee3, ss core', 'p1 p2 p3 p5 m7', 'bonzo mask, spirit mask', 'lf mage/arch/bers',
  // harmless in one language, rude in another
  'je suis en retard', '5 min de retard', 'sıkıştım yardım', 'sıkıntı yok', 'pede inv no chat', 'det er slet ikke svært',
];

const BLOCKED = [
  // links and invites
  'https://example.com', 'www.example.com', 'hxxp://bad.example', 'join discord.gg/abc', 'discord . gg / abc', 'discord gg abc', 'd1scord.gg/abc',
  'bob dot com', 'example (dot) com', 'example[.]org', 'example . com', 'my site is bob.xyz', 't.me/bob', 'youtu.be/abc', 'bob.link', 'bob.app',
  'dis\u200bcord.gg/abc', 'ｄｉｓｃｏｒｄ．ｇｇ', 'дiscоrd.gg/abc', 'example。com',
  // contact details
  'bob@example.com', 'bob at gmail', 'gmail bob', 'add me @bob', 'bob#1234', 'dc: bob', 'dc = bob', 'my discord is bob', 'my dc bob', 'add me on discord',
  'dm me on dc', 'discord bob_12', 'my insta is x', 'insta: x', 'ig: bob', 'snap: bob', 's n a p c h a t', 'sn@pchat', 'ѕnapchat', '𝓼𝓷𝓪𝓹𝓬𝓱𝓪𝓽',
  'ᴡʜᴀᴛꜱᴀᴘᴘ', 'whats app', 'telegram bob', 't.e.l.e.g.r.a.m', 'tik tok', 'my kik', '🇮🇳🇸🇹🇦🇬🇷🇦🇲',
  'sc bobby99', 'ig bobby99', 'snap bob_9', 'disc0rd bob99', 'sc: bob', 'dc = bob', 'dis cord gg abc', 'tele gram bob', 'whatsap me', 'bob gmailcom', 'example,com',
  // phone numbers
  '+44 7700 900123', '07700 900123', '0 7 7 0 0 9 0 0 1 2 3', '0-7-7-0-0-9-0-0-1-2-3', 'O77OO 9OO123', '06 12 34 56 78', '512 345 678', '0̲7̲7̲0̲0̲9̲0̲0̲1̲2̲3̲',
  '0️⃣7️⃣7️⃣0️⃣0️⃣9️⃣0️⃣0️⃣1️⃣2️⃣3️⃣', 'seven seven zero nine zero zero one two', 'null eins sieben sechs funf vier drei',
  '0161 496 0000', '07700 900000', 'O161 496 OOOO', 'O7 7OO 9OO I23', 'coords 512 345 678', '512 106 551',
  '6 12 34 56 78', '45 48 42 44 46', 'cata 0 45 48 42 44 46', 'cata 45, 512 345 678', '07:12 34:56 12:34', '55:51 23:45 67', '512,345,678', '512 345 678 xp', '212,555,1234 coins',
  'insta startbob', 'insta boss_99', 'insta go.bob', 'insta bob', 'dc: no_one', 'dc: yesbob', 'discord: nobody77', 'bob_rank#1234', 'topbob#1234', 'frank #1234',
  // private questions
  'im 12', 'i am 11!', 'im 13 f', 'ich bin 12', 'are you a boy or girl', 'r u a girl', 'what school do you go to', 'show me your face', 'dont tell mom', 'bist du ein mädchen', 'сколько лет тебе',
  'asl?', 'how old are you', 'im 12 yo', '13 y/o girl', '14 years old', 'girls only', 'need a gf', 'send pics', 'where do you live', 'dont tell your parents', "don't tell your mom",
  'wie alt bist du', 'quel age as-tu', '¿Cuántos años tienes?', 'quantos anos você tem', 'quanti anni hai', 'ile masz lat', 'kaç yaşındasın', 'сколько тебе лет', 'мне 13 лет', 'hoe oud ben je',
  // insults, slurs, sexual words
  'fuck off', 'FUCK', 'fuuuuck', 'f u c k', 'f.u.c.k', 'fu ck', 'f*ck', 'f**k you', 'phuckfuck', 'fück', 'fսck'.replace('ս', 'u'), 'fuсk', 'ғuck', 'f\u200bu\u200bc\u200bk', 'F̷U̷C̷K̷',
  'sh1t', 'sh!t', '$hit', 'b1tch', 'bi.tch', 'b!tch3s', '@sshole', 'a55hole', 'n1gger', 'n i g g e r', 'niiiggerrr', 'nigg3r', 'f4ggot', 'r3tard', 'ret4rded', 'kys', 'k y s', 'k.y.s', 'kill yourself',
  'fvck you', 'phuck off', 'ƒuck', 'se×', 'niqqer', 'unalive yourself', 's.h.1.t', 'retard', 'you retard',
  's3x', 's e x', '5ex', 'p0rn', 'nud3s', 'pu$$y', 'd1ck', 'dildo', 'pedo', 'r4pe', 'idiots', 'stupid moron',
  'hurensohn', 'Hur3nsohn', 'arschlöcher', 'fick dich', 'Scheiße', 'missgeburt', 'connard', 'enculé', 'pute', 'fils de pute', 'nique ta mère', 'hijo de puta', 'pendejo', 'maricón', 'gilipollas',
  'caralho', 'filho da puta', 'cuzão', 'vai se foder', 'cazzo', 'vaffanculo', 'stronzo', 'kankerhoer', 'klootzak', 'kurwa', 'k u r w a', 'jebać', 'spierdalaj', 'orospu çocuğu', 'siktir git', 'amına koyayım', 'gerizekalı',
  'сука', 'пидор', 'пидарас', 'хуй', 'х у й', 'иди нахуй', 'п1здец', 'блядь', 'ебаный', 'ёбаный', 'suka blyat', 'cyka',
];

describe('text filter', () => {
  it.each(ALLOWED)('lets through: %s', (text) => expect(passes(text)).toBe('ok'));
  it.each(BLOCKED)('refuses: %s', (text) => expect(passes(text)).toMatch(/^notes cannot contain/));

  it('takes invisible characters out and keeps the rest as written', () => {
    expect(cleanNote('ch\u200bi\u2060ll\u202e, T4 ✔').note).toBe('chill, T4 ✔');
    expect(cleanNote('Für Diana, größer als 5').note).toBe('Für Diana, größer als 5');
    expect(cleanNote('нужен 1 игрок').note).toBe('нужен 1 игрок');
    expect([...cleanNote(`a${'\u0301\u0302\u0303\u0304'.repeat(10)}`).note].length).toBeLessThan(5);
    expect(cleanNote('\u200b\u3164').note).toBe('');
  });

  it('stays quick on text made to be slow', () => {
    const t = performance.now();
    for (const text of ['a.'.repeat(40), 'a '.repeat(40), '1 '.repeat(40), 'f*'.repeat(40), '0-'.repeat(8000), 'i'.repeat(80), 'dc '.repeat(26), 'x@'.repeat(40)]) cleanNote(text);
    expect(performance.now() - t).toBeLessThan(500);
  });
});
