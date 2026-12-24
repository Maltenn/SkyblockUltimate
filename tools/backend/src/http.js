// Small helpers shared by every route: JSON answers, errors, body parsing, ids.

export class HttpError extends Error {
  /** @param {number} status @param {string} code @param {string} [message] @param {Record<string, string>} [headers] */
  constructor(status, code, message = code, headers = {}) {
    super(message);
    this.headers = headers;
    this.status = status;
    this.code = code;
  }
}

/** @param {unknown} body @param {number} [status] @param {HeadersInit} [headers] */
export function json(body, status = 200, headers = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json; charset=utf-8', ...headers },
  });
}

/** @param {HttpError} e */
export function errorResponse(e) {
  return json({ error: e.code, message: e.message }, e.status, e.headers);
}

const MAX_BODY = 16 * 1024;

/** The body as text. Stops at the limit, so nobody can make us hold a huge one in memory. */
async function readText(request) {
  if (!request.body) return '';
  const decoder = new TextDecoder();
  let size = 0;
  let text = '';
  // Leaving the loop early also cancels the rest of the body.
  for await (const chunk of request.body) {
    size += chunk.byteLength;
    if (size > MAX_BODY) throw new HttpError(413, 'body_too_large');
    text += decoder.decode(chunk, { stream: true });
  }
  return text + decoder.decode();
}

/** Reads a JSON object body of at most 16 KiB. */
export async function readJson(request) {
  const text = await readText(request);
  if (!text) return {};
  let value;
  try {
    value = JSON.parse(text);
  } catch {
    throw new HttpError(400, 'bad_json');
  }
  if (value === null || typeof value !== 'object' || Array.isArray(value)) {
    throw new HttpError(400, 'bad_json', 'body must be a JSON object');
  }
  return value;
}

const UUID = /^[0-9a-f]{32}$/;

/** Mojang and Hypixel UUIDs, with or without dashes, to lowercase hex without dashes; null if invalid. */
export function normalizeUuid(value) {
  if (typeof value !== 'string') return null;
  const s = value.replaceAll('-', '').toLowerCase();
  return UUID.test(s) ? s : null;
}

/** Minecraft names: 1 to 16 of letters, digits and underscore (old accounts can be shorter than 3). */
export function isMinecraftName(value) {
  return typeof value === 'string' && /^[A-Za-z0-9_]{1,16}$/.test(value);
}

/** Random lowercase hex of the given byte length. */
export function randomHex(bytes) {
  const b = crypto.getRandomValues(new Uint8Array(bytes));
  return [...b].map((x) => x.toString(16).padStart(2, '0')).join('');
}

/** Constant-time comparison of two strings. */
export function safeEqual(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string') return false;
  const ea = new TextEncoder().encode(a);
  const eb = new TextEncoder().encode(b);
  let diff = ea.length ^ eb.length;
  for (let i = 0; i < Math.max(ea.length, eb.length); i++) diff |= (ea[i] ?? 0) ^ (eb[i] ?? 0);
  return diff === 0;
}

export const now = () => Date.now();
