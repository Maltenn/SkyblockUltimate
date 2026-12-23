import { test } from 'node:test';
import assert from 'node:assert/strict';
import { build, safeFileName } from '../manifest.mjs';

const h = 'ab'.repeat(64);
const versions = {
  'fabric-api': [{ version_type: 'release', version_number: '0.169.4+26.4', files: [{ primary: true, filename: 'fabric-api-0.169.4+26.4.jar', url: 'https://cdn.modrinth.com/fa.jar', size: 10, hashes: { sha512: h } }] }],
  'hypixel-mod-api': [{ version_type: 'release', version_number: '1.0.3', files: [{ primary: true, filename: 'HypixelModAPI 1.0.3.jar', url: 'https://cdn.modrinth.com/h.jar', size: 5, hashes: { sha512: h } }] }],
  sodium: [
    { version_type: 'beta', version_number: '0.8.0-beta', files: [{ primary: true, filename: 's-b.jar', url: 'https://cdn.modrinth.com/sb.jar', size: 1, hashes: { sha512: h } }] },
    { version_type: 'release', version_number: 'mc26.4-0.7.0-fabric', files: [{ primary: true, filename: 'sodium-fabric-0.7.0+mc26.4.jar', url: 'https://cdn.modrinth.com/s.jar', size: 3, hashes: { sha512: h.toUpperCase() } }] },
  ],
  iris: [{ version_type: 'beta', version_number: '1.9.0-beta', dependencies: [{ project_id: 'P-sodium', dependency_type: 'required' }], files: [{ primary: true, filename: 'iris.jar', url: 'https://cdn.modrinth.com/i.jar', size: 2, hashes: { sha512: h } }] }],
  moreculling: [{ version_type: 'beta', version_number: '1.10.0-beta.1', dependencies: [{ project_id: 'P-cloth-config', dependency_type: 'required' }, { project_id: 'P-modmenu', dependency_type: 'optional' }], files: [{ primary: true, filename: 'mc.jar', url: 'https://cdn.modrinth.com/mc.jar', size: 2, hashes: { sha512: h } }] }],
  'cloth-config': [{ version_type: 'release', version_number: '16.0.1', files: [{ primary: true, filename: 'cloth.jar', url: 'https://cdn.modrinth.com/c.jar', size: 2, hashes: { sha512: h } }] }],
  lithium: [],
};

function fakeFetch(url) {
  const m = url.match(/project\/([^/?]+)(\/version)?/);
  const slug = m[1].replace(/^P-/, '');
  const body = m[2] ? versions[slug] : { slug, id: `P-${slug}`, license: { id: slug === 'sodium' ? 'LicenseRef-Polyform-Shield-License-1.0.0' : 'MIT' } };
  return Promise.resolve({ ok: body !== undefined, status: body ? 200 : 404, json: () => Promise.resolve(body) });
}

const set = {
  minecraft: '26.4',
  fabricLoader: '0.20.1',
  java: 25,
  dependencies: ['fabric-api', 'hypixel-mod-api'],
  performance: [{ slug: 'sodium' }, { slug: 'lithium' }, { slug: 'iris', default: false }],
};

test('builds a manifest the launcher accepts', async () => {
  const { manifest, warnings } = await build({
    set, channel: 'stable', modJar: Buffer.from('jar'), modUrl: 'https://example.invalid/sbu.jar', modVersion: '0.1.0', serial: 100, fetchFn: fakeFetch,
  });
  assert.deepEqual(manifest.files.map((f) => f.id), ['skyblockultimate', 'fabric-api', 'hypixel-mod-api', 'sodium', 'iris']);
  const sodium = manifest.files.find((f) => f.id === 'sodium');
  assert.equal(sodium.version, 'mc26.4-0.7.0-fabric', 'release preferred over a newer beta');
  assert.equal(sodium.sha512, h);
  assert.equal(manifest.files.find((f) => f.id === 'iris').defaultOn, false);
  assert.equal(manifest.files.find((f) => f.id === 'hypixel-mod-api').file, 'HypixelModAPI_1.0.3.jar');
  assert.ok(warnings.some((w) => w.startsWith('lithium')) && warnings.some((w) => w.startsWith('iris')));
  assert.equal(manifest.files[0].sha512.length, 128);
});

test('libraries a mod requires are added once, optional ones are not', async () => {
  const { manifest, warnings } = await build({
    set: { ...set, performance: [{ slug: 'sodium' }, { slug: 'moreculling' }, { slug: 'iris' }] },
    channel: 'stable', modJar: Buffer.from('jar'), modUrl: 'https://example.invalid/sbu.jar', modVersion: '0.1.0', serial: 1, fetchFn: fakeFetch,
  });
  assert.deepEqual(manifest.files.map((f) => f.id), ['skyblockultimate', 'fabric-api', 'hypixel-mod-api', 'sodium', 'moreculling', 'iris', 'cloth-config']);
  const cloth = manifest.files.find((f) => f.id === 'cloth-config');
  assert.equal(cloth.kind, 'dependency');
  assert.equal(cloth.optional, undefined);
  assert.ok(warnings.includes('cloth-config: added, required by moreculling'));
  assert.ok(!('projectId' in cloth) && !('needs' in cloth));
  assert.deepEqual(manifest.files.find((f) => f.id === 'iris').needs, ['sodium']);
  assert.equal(manifest.files.find((f) => f.id === 'moreculling').needs, undefined, 'cloth-config is always there');
});

test('a missing required dependency is an error', async () => {
  await assert.rejects(
    build({ set: { ...set, dependencies: ['lithium'] }, channel: 'stable', modJar: Buffer.from('x'), modUrl: 'https://e.invalid/x.jar', modVersion: '0.1.0', serial: 1, fetchFn: fakeFetch }),
    /required lithium/,
  );
});

test('file names are made safe', () => {
  assert.equal(safeFileName('../a b.jar'), '_a_b.jar');
  assert.equal(safeFileName('x.zip'), 'x.zip.jar');
});
