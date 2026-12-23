#!/usr/bin/env node
// Builds the launcher's content manifest (docs/launcher.md §5) from launcher/content/<channel>.json:
// our mod jar plus dependencies and performance mods resolved on Modrinth (newest release for the
// Minecraft version, downloaded unmodified from Modrinth's CDN, never re-hosted). Node 22, no install.
//
//   node tools/launcher/manifest.mjs --channel stable --mod-jar platform/build/libs/x.jar \
//        --mod-url https://.../x.jar --mod-version 0.1.0 --out launcher-stable.json
//
// Signing is a separate step (cargo run -p sbu-launcher-core --example manifest_tool -- sign).
import { createHash } from 'node:crypto';
import { readFileSync, writeFileSync } from 'node:fs';
import { basename } from 'node:path';

const API = 'https://api.modrinth.com/v2';
const UA = 'Maltenn/SkyblockUltimate launcher-manifest';

export function safeFileName(name) {
  const cleaned = name.replace(/[^A-Za-z0-9._+-]/g, '_').replace(/^\.+/, '');
  return cleaned.endsWith('.jar') ? cleaned : `${cleaned}.jar`;
}

async function getJson(fetchFn, url) {
  const res = await fetchFn(url, { headers: { 'User-Agent': UA } });
  if (!res.ok) throw new Error(`${url}: HTTP ${res.status}`);
  return res.json();
}

/** Newest release (else beta) of a Modrinth project for Fabric and the Minecraft version. */
export async function resolve(fetchFn, slug, minecraft) {
  const q = `loaders=${encodeURIComponent('["fabric"]')}&game_versions=${encodeURIComponent(`["${minecraft}"]`)}`;
  const versions = await getJson(fetchFn, `${API}/project/${slug}/version?${q}`);
  const pick = versions.find((v) => v.version_type === 'release') ?? versions.find((v) => v.version_type === 'beta');
  if (!pick) return null;
  const file = pick.files.find((f) => f.primary) ?? pick.files[0];
  if (!file?.hashes?.sha512 || !file.url.startsWith('https://')) throw new Error(`${slug}: no usable file`);
  const project = await getJson(fetchFn, `${API}/project/${slug}`);
  return {
    id: project.slug || slug,
    projectId: project.id,
    needs: (pick.dependencies || []).filter((d) => d.dependency_type === 'required'),
    version: pick.version_number,
    file: safeFileName(file.filename),
    url: file.url,
    size: file.size,
    sha512: file.hashes.sha512.toLowerCase(),
    license: project.license?.id || 'NOASSERTION',
    prerelease: pick.version_type !== 'release',
  };
}

export async function build({ set, channel, modJar, modUrl, modVersion, serial, fetchFn = fetch }) {
  const files = [];
  const warnings = [];
  if (!/^\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?$/.test(modVersion)) throw new Error(`mod version ${modVersion} is not semver`);
  if (!modUrl.startsWith('https://')) throw new Error('mod URL must be https');
  files.push({
    id: 'skyblockultimate',
    kind: 'mod',
    version: modVersion,
    file: safeFileName(`skyblockultimate-${modVersion}.jar`),
    url: modUrl,
    size: modJar.length,
    sha512: createHash('sha512').update(modJar).digest('hex'),
    license: 'LGPL-3.0-or-later',
  });
  const add = async (slug, kind, extra) => {
    const r = await resolve(fetchFn, slug, set.minecraft);
    if (!r) {
      if (kind === 'dependency') throw new Error(`required ${slug} has no build for Minecraft ${set.minecraft}`);
      warnings.push(`${slug}: no build for Minecraft ${set.minecraft} yet, left out`);
      return;
    }
    if (r.prerelease) warnings.push(`${slug}: only a beta (${r.version}) for ${set.minecraft}`);
    const { prerelease, projectId, needs, ...entry } = r;
    files.push({ ...entry, kind, ...extra });
    included.add(projectId);
    included.add(entry.id);
    if (extra.optional) optional.push({ entry: files.at(-1), projectId, needs });
    wanted.push(...needs.map((d) => ({ ...d, by: entry.id })));
  };
  // Libraries a chosen mod requires on Modrinth (cloth-config for More Culling, ...): always
  // installed, since a missing one stops the game at start.
  const included = new Set();
  const optional = [];
  const wanted = [];
  for (const slug of set.dependencies) await add(slug, 'dependency', {});
  for (const p of set.performance) await add(p.slug, 'performance', { optional: true, defaultOn: p.default !== false });
  while (wanted.length) {
    const d = wanted.shift();
    const project = d.project_id || (d.version_id && (await getJson(fetchFn, `${API}/version/${d.version_id}`)).project_id);
    if (!project || included.has(project)) continue;
    included.add(project);
    const r = await resolve(fetchFn, project, set.minecraft);
    if (!r) throw new Error(`${d.by} needs ${project}, which has no build for Minecraft ${set.minecraft}`);
    if (included.has(r.id)) continue;
    warnings.push(`${r.id}: added, required by ${d.by}`);
    await add(project, 'dependency', {});
  }
  // The launcher leaves an optional mod out while one of these is switched off.
  for (const { entry, needs } of optional) {
    const ids = optional.filter((o) => needs.some((d) => d.project_id === o.projectId)).map((o) => o.entry.id);
    if (ids.length) entry.needs = ids;
  }
  const manifest = {
    schema: 1,
    channel,
    serial,
    published: new Date(serial * 1000).toISOString(),
    minecraft: set.minecraft,
    fabricLoader: set.fabricLoader,
    java: set.java,
    files,
  };
  return { manifest, warnings };
}

async function main() {
  const args = Object.fromEntries(
    process.argv.slice(2).reduce((acc, a, i, all) => (a.startsWith('--') ? [...acc, [a.slice(2), all[i + 1]]] : acc), []),
  );
  const channel = args.channel ?? 'stable';
  for (const k of ['mod-jar', 'mod-url', 'mod-version', 'out']) if (!args[k]) throw new Error(`--${k} is required`);
  const set = JSON.parse(readFileSync(`launcher/content/${channel}.json`, 'utf8'));
  const { manifest, warnings } = await build({
    set,
    channel,
    modJar: readFileSync(args['mod-jar']),
    modUrl: args['mod-url'],
    modVersion: args['mod-version'],
    serial: Math.floor(Date.now() / 1000),
  });
  writeFileSync(args.out, `${JSON.stringify(manifest, null, 2)}\n`);
  console.log(`${basename(args.out)}: ${manifest.files.length} files, serial ${manifest.serial}`);
  for (const w of warnings) console.log(`warning: ${w}`);
}

if (process.argv[1] && import.meta.url.endsWith(basename(process.argv[1]))) {
  main().catch((e) => {
    console.error(e.message);
    process.exit(1);
  });
}
