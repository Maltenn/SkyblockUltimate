'use strict';
/* Draws the village, the spirit and the HUD, and takes the controls. */
(() => {
  const $ = id => document.getElementById(id), view = $('view'), cv = $('game');
  let gl; try { gl = new THREE.WebGLRenderer({ canvas: cv, antialias: true, powerPreference: 'high-performance' }); } catch (e) { $('help').textContent = 'This browser cannot show the 3D village. The map below still works.'; return; }
  const { st, opt } = Sim, calm = matchMedia('(prefers-reduced-motion:reduce)').matches;
  const scene = new THREE.Scene(), cam = new THREE.PerspectiveCamera(72, 1.6, .05, 900); cam.rotation.order = 'YXZ';
  const DAY = { top: 0x5b8fe6, low: 0xc9dcf6, sun: 0xfff6e2, amb: 0x59627c, lamp: .55 }, NIGHT = { top: 0x120f33, low: 0x4a3a78, sun: 0x5a5fa0, amb: 0x1c1c3c, lamp: 1.15 };
  const U = { map: { value: World.atlas(THREE) }, sun: { value: new THREE.Color() }, amb: { value: new THREE.Color() }, lamp: { value: 1 }, haze: { value: new THREE.Color() }, top: { value: new THREE.Color() } };
  scene.add(new THREE.Mesh(World.geometry(THREE), new THREE.ShaderMaterial({ uniforms: U,
    vertexShader: 'attribute vec3 tint;attribute vec2 lit;varying vec3 c;varying vec2 l,t;varying float d;void main(){c=tint;l=lit;t=uv;vec4 p=modelViewMatrix*vec4(position,1.);d=-p.z;gl_Position=projectionMatrix*p;}',
    fragmentShader: 'uniform sampler2D map;uniform vec3 sun,amb,haze;uniform float lamp;varying vec3 c;varying vec2 l,t;varying float d;void main(){float s=l.x*l.x*.75+l.x*.25;vec3 q=max(amb+(sun-amb)*s,vec3(1.,.8,.55)*min(l.y*l.y*lamp,1.25));vec3 k=c*texture2D(map,t).r*q;k=mix(k,haze,smoothstep(60.,240.,d)*.8);gl_FragColor=vec4(pow(k,vec3(.94)),1.);}' })));
  const dome = new THREE.Mesh(new THREE.SphereGeometry(700, 24, 16), new THREE.ShaderMaterial({ side: THREE.BackSide, depthWrite: false, uniforms: U,
    vertexShader: 'varying vec3 v;void main(){v=normalize(position);gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}', fragmentShader: 'uniform vec3 top,haze;varying vec3 v;void main(){gl_FragColor=vec4(mix(haze,top,smoothstep(-.05,.6,v.y)),1.);}' })); dome.renderOrder = -2; scene.add(dome);

  const boxG = new THREE.BoxGeometry(1, 1, 1), M = new THREE.Matrix4(), Q = new THREE.Quaternion(), V = new THREE.Vector3(), S = new THREE.Vector3(), UP = new THREE.Vector3(0, 1, 0);
  const many = (n, mat) => { const m = new THREE.InstancedMesh(boxG, mat, n); m.frustumCulled = false; scene.add(m); return m; };
  const put = (m, i, x, y, z, a, b, c, q) => { m.setMatrixAt(i, M.compose(V.set(x, y, z), q || Q.identity(), S.set(a, b, c))); };
  // clouds, stars and islands far away, so the edge of the stand-in village is not the end of the world
  const cloudM = new THREE.MeshBasicMaterial({ transparent: true, opacity: .8, depthWrite: false }), clouds = many(46, cloudM);
  let sd = 11; const rnd = () => (sd = sd * 16807 % 2147483647) / 2147483647;
  for (let i = 0; i < 46; i++) { const a = rnd() * 6.28, r = 130 + rnd() * 330; put(clouds, i, Math.cos(a) * r, 175 + rnd() * 12, Math.sin(a) * r - 40, 26 + rnd() * 46, 5, 18 + rnd() * 34); }
  const farM = new THREE.MeshBasicMaterial(), far = many(150, farM);
  for (let i = 0, n = 0; i < 10; i++) { const a = i / 10 * 6.28 + rnd() * .4, r = 250 + rnd() * 150, X = Math.cos(a) * r, Z = Math.sin(a) * r - 40, b = 30 + rnd() * 34; for (let k = 0; k < 15; k++, n++) { const w = b * (.25 + rnd() * .5), ox = (rnd() - .5) * b * 1.7, h = k < 9 ? 16 + rnd() * b * (1.5 - Math.abs(ox) / b) : 12; put(far, n, X + ox, 52 + (k < 9 ? h / 2 : -h / 2 - rnd() * 8), Z + (rnd() - .5) * b, w, h, w); } }
  const starM = new THREE.PointsMaterial({ color: 0xffffff, size: 2.2, sizeAttenuation: false, transparent: true, depthWrite: false }); { const p = []; for (let i = 0; i < 500; i++) { const a = rnd() * 6.28, y = .08 + rnd() * .9, r = Math.sqrt(1 - y * y); p.push(Math.cos(a) * r * 650, y * 650, Math.sin(a) * r * 650); } const g = new THREE.BufferGeometry(); g.setAttribute('position', new THREE.Float32BufferAttribute(p, 3)); const s = new THREE.Points(g, starM); s.renderOrder = -1; dome.add(s); }
  const moon = new THREE.Mesh(boxG, new THREE.MeshBasicMaterial()); moon.scale.set(52, 52, 2); moon.position.set(-250, 330, -480); moon.lookAt(0, 0, 0); dome.add(moon);

  // --- the placeholder spirit: a few soft blocks, eyes and two loose hands
  const ghost = new THREE.Group(), rim = new THREE.MeshBasicMaterial({ color: 0x2a2468, side: THREE.BackSide, transparent: true, depthWrite: false }), skins = [], solid = new THREE.MeshBasicMaterial({ colorWrite: false });
  const shade = (a, b) => { const g = boxG.clone(), c = []; const A = new THREE.Color(a), B = new THREE.Color(b); for (let f = 0; f < 6; f++) for (let v = 0; v < 4; v++) { const y = g.attributes.position.getY(f * 4 + v), k = [.9, .84, 1.05, .72, 1, .8][f], m = B.clone().lerp(A, y + .5); c.push(m.r * k, m.g * k, m.b * k); } g.setAttribute('color', new THREE.Float32BufferAttribute(c, 3)); return g; };
  const part = (w, h, d, x, y, z, a, b) => { const o = new THREE.Group(), g = shade(a, b), mat = new THREE.MeshBasicMaterial({ vertexColors: true, transparent: true, depthWrite: false }); skins.push(mat);
    const pre = new THREE.Mesh(g, solid), face = new THREE.Mesh(g, mat), edge = new THREE.Mesh(boxG, rim); for (const m of [pre, face, edge]) m.scale.set(w, h, d); edge.scale.set(w + .07, h + .07, d + .07); pre.renderOrder = 10; edge.renderOrder = 11; face.renderOrder = 12; o.add(pre, face, edge); o.position.set(x, y, z); ghost.add(o); return o; };
  const head = part(.62, .56, .58, 0, 1.18, 0, 0xffffff, 0xd4dcff), tail = [part(.5, .3, .46, 0, .78, 0, 0xd4dcff, 0xb9c1ff), part(.36, .24, .34, 0, .52, -.03, 0xb9c1ff, 0x9fa3ff), part(.2, .2, .2, 0, .3, -.08, 0x9fa3ff, 0x8a80ff)], hands = [part(.15, .15, .15, -.46, .9, .1, 0xffffff, 0xc4ccff), part(.15, .15, .15, .46, .9, .1, 0xffffff, 0xc4ccff)];
  const eyeM = new THREE.MeshBasicMaterial({ color: 0x1b1746, transparent: true }), eyes = [-.14, .14].map(x => { const e = new THREE.Mesh(boxG, eyeM); e.scale.set(.1, .17, .03); e.position.set(x, .02, .3); e.renderOrder = 13; head.add(e); return e; });
  scene.add(ghost);
  const orbs = Sim.SOULS.map(s => { const m = new THREE.Mesh(boxG, new THREE.MeshBasicMaterial()); m.scale.setScalar(.5); m.position.set(...s.c); m.position.y -= .24; scene.add(m); return m; });
  const dotM = new THREE.MeshBasicMaterial({ color: 0xb9b5ff, transparent: true, opacity: .9 }), dots = many(90, dotM), bitM = new THREE.MeshBasicMaterial({ color: 0xffffff }), bits = many(26, bitM);
  const beamM = new THREE.MeshBasicMaterial({ color: 0xa79fff, transparent: true, opacity: .34, depthWrite: false, side: THREE.DoubleSide }), beam = new THREE.Mesh(boxG, beamM); beam.renderOrder = 5; scene.add(beam);

  // --- picks and light
  let night = false;
  function light() { const L = night ? NIGHT : DAY; U.sun.value.set(L.sun); U.amb.value.set(L.amb); U.lamp.value = L.lamp; U.haze.value.set(L.low); U.top.value.set(L.top); cloudM.color.set(night ? 0x5a4c92 : 0xffffff); cloudM.opacity = night ? .4 : .75; farM.color.set(night ? 0x33295f : 0x9db7de); starM.opacity = night ? .9 : 0; moon.material.color.set(night ? 0xf4f0ff : 0xfff3c4); }
  let trail, goal;
  function picks() {
    const v = Page.val; trail = v.trail; goal = v.goal; opt.lead = ['close', 'normal', 'corner'][v.lead]; const a = [.85, .62, .36][v.clear]; ghost.userData.a = a;
    $('card').style.display = v.card ? '' : 'none'; $('card').classList.toggle('line', v.card === 1); dirty = true;
  }
  let dirty = true; Page.on(picks); light(); picks();
  { const c = document.createElement('canvas'); c.width = c.height = 16; const g = c.getContext('2d'); const cols = ['#ff7ad0', '#ffc65c', '#7be88f', '#6ccbff', '#a78bff']; for (let y = 2; y < 14; y++) for (let x = 2; x < 14; x++) { const r = Math.hypot(x - 7.5, y - 7.5); if (r > 6.3) continue; g.fillStyle = r > 5.2 ? '#1a1440' : cols[(x + y) / 5 | 0]; g.fillRect(x, y, 1, 1); if (x < 7 && y < 7 && r < 5 && x + y < 11) { g.fillStyle = '#ffffffb0'; g.fillRect(x, y, 1, 1); } } $('ico').style.cssText = `background:url(${c.toDataURL()}) center/contain;image-rendering:pixelated`; }

  // --- controls
  const keys = {}; let stick = null, look = null, taps = [0, 0];
  const say = t => { $('help').textContent = t; }, touch = matchMedia('(pointer:coarse)').matches;
  function mode(watch) { opt.watch = watch; $('play').textContent = watch ? 'Walk yourself' : 'Watch instead'; if (watch && document.pointerLockElement) document.exitPointerLock(); dirty = true;
    say(watch ? 'Watching: a stand-in player follows the spirit.' : touch ? 'Left thumb walks, right thumb looks, tap to jump. Tap a soul when you are close.' : 'WASD or arrows walk, drag or move the mouse to look, Space jumps. Click a soul when you are close. Esc frees the mouse.'); }
  const start = () => { if (opt.watch) mode(false); if (running === false) run(true); if (!touch && cv.requestPointerLock) { try { const p = cv.requestPointerLock(); if (p && p.catch) p.catch(() => {}); } catch (e) { /* dragging works too */ } } cv.focus({ preventScroll: true }); };
  $('play').addEventListener('click', () => { if (opt.watch) { start(); } else mode(true); });
  $('pause').addEventListener('click', () => { opt.paused = !opt.paused; $('pause').textContent = opt.paused ? 'Go on' : 'Pause'; if (!opt.paused) run(true); dirty = true; });
  $('skip').addEventListener('click', () => { Sim.skip(); dirty = true; });
  $('again').addEventListener('click', () => { Sim.reset(); opt.paused = false; $('pause').textContent = 'Pause'; run(true); dirty = true; });
  $('night').addEventListener('click', e => { night = !night; e.currentTarget.setAttribute('aria-pressed', night); light(); dirty = true; });
  const MOVE = { KeyW: 'f', ArrowUp: 'f', KeyS: 'b', ArrowDown: 'b', KeyA: 'l', ArrowLeft: 'l', KeyD: 'r', ArrowRight: 'r', Space: 'j' };
  cv.addEventListener('keydown', e => { if (e.code === 'KeyE' || e.code === 'Enter') { Sim.collect(); return; } const k = MOVE[e.code]; if (!k || e.ctrlKey || e.metaKey) return; e.preventDefault(); if (opt.watch) { mode(false); run(true); } keys[k] = 1; });
  addEventListener('keyup', e => { delete keys[MOVE[e.code]]; }); addEventListener('blur', () => { for (const k in keys) delete keys[k]; });
  const turnBy = (x, y, k) => { st.yaw -= x * k; st.pitch = Math.max(-1.5, Math.min(1.5, st.pitch - y * k)); };
  document.addEventListener('mousemove', e => { if (document.pointerLockElement === cv && !opt.watch) turnBy(e.movementX, e.movementY, .0024); });
  cv.addEventListener('pointerdown', e => { if (document.pointerLockElement === cv) { Sim.collect(); return; } if (opt.watch) return; cv.setPointerCapture(e.pointerId); const r = cv.getBoundingClientRect(), o = { id: e.pointerId, x: e.clientX, y: e.clientY, x0: e.clientX, y0: e.clientY, t: performance.now() };
    if (e.pointerType === 'touch' && e.clientX - r.left < r.width * .42 && !stick) stick = o; else look = o; });
  cv.addEventListener('pointermove', e => { if (stick && e.pointerId === stick.id) { stick.x = e.clientX; stick.y = e.clientY; } else if (look && e.pointerId === look.id) { turnBy(e.clientX - look.x, e.clientY - look.y, .005); look.x = e.clientX; look.y = e.clientY; } });
  const up = e => { const o = stick && stick.id === e.pointerId ? stick : look && look.id === e.pointerId ? look : null; if (!o) return; if (o === stick) stick = null; else look = null;
    if (e.type === 'pointerup' && performance.now() - o.t < 260 && Math.hypot(e.clientX - o.x0, e.clientY - o.y0) < 10) { if (!Sim.collect()) { if (e.pointerType === 'touch') taps[0] = .12; else start(); } } };
  cv.addEventListener('pointerup', up); cv.addEventListener('pointercancel', up);
  function input() {
    let f = (keys.f ? 1 : 0) - (keys.b ? 1 : 0), r = (keys.r ? 1 : 0) - (keys.l ? 1 : 0);
    if (stick) { r = Math.max(-1, Math.min(1, (stick.x - stick.x0) / 46)); f = Math.max(-1, Math.min(1, (stick.y0 - stick.y) / 46)); }
    const n = Math.max(1, Math.hypot(f, r)); f /= n; r /= n; const s = Math.sin(st.yaw), c = Math.cos(st.yaw); return [-s * f + c * r, -c * f - s * r, !!keys.j || taps[0] > 0];
  }

  // --- one frame
  const P = new THREE.Vector3(), hue = new THREE.Color(); let lastSoul = -1;
  function draw() {
    const t = st.time, w = view.clientWidth, h = view.clientHeight, g = st.ghost;
    cam.position.set(st.pos[0], st.eye, st.pos[2]); cam.rotation.set(st.pitch, st.yaw, 0); dome.position.copy(cam.position);
    const mood = opt.paused ? 'paused' : st.mood, close = Math.hypot(g[0] - st.pos[0], g[1] + 1 - st.eye, g[2] - st.pos[2]), a = ghost.userData.a * st.fade * Math.max(0, Math.min(1, (close - 1.3) / 1.9)); // never in the way
    ghost.visible = a > .02 && !opt.paused; ghost.position.set(g[0], g[1] + .3 + Math.sin(t * 2.4) * .09, g[2]); ghost.rotation.y = st.gyaw;
    for (const m of skins) m.opacity = a; rim.opacity = Math.min(.95, a * 1.15); eyeM.opacity = Math.min(1, a * 1.5);
    tail.forEach((p, i) => { p.position.x = Math.sin(t * 4 - i * .8) * .035 * (i + 1); p.position.z = -.05 * i - (mood === 'lead' ? .07 * i : 0); });
    const up1 = mood === 'point' ? .55 : mood === 'wait' ? .5 + Math.sin(t * 9) * .1 : mood === 'done' ? .6 : mood === 'jump' ? .35 : 0; hands[1].position.set(.46 - (mood === 'point' ? .1 : 0), .9 + up1, mood === 'point' ? .42 : .12); hands[0].position.set(-.46, .9 + (mood === 'done' ? .6 : 0), .1);
    head.rotation.x = mood === 'jump' ? -.12 : 0; const blink = t % 3.7 < .12 ? .03 : .17; for (const e of eyes) e.scale.y = blink;

    const cur = Sim.SOULS[st.soul];
    Sim.SOULS.forEach((s, i) => { const o = orbs[i], got = st.found.includes(s.n); o.visible = !got; o.rotation.y = t * 1.2 + i; o.material.color.setHSL((t * .16 + i * .13) % 1, .85, .7); });
    // sparkle when a soul is found
    for (let i = 0; i < 26; i++) { const k = st.got > 0 && st.gotAt ? 1 - st.got / 1.6 : 1, q = i * 2.4, r = k * (1 + (i % 5) * .3); if (k < 1) put(bits, i, st.gotAt[0] + Math.cos(q) * r, st.gotAt[1] + Math.sin(k * 3.1) * (.6 + i % 4 * .35) - .2, st.gotAt[2] + Math.sin(q) * r, .11 * (1 - k), .11 * (1 - k), .11 * (1 - k)); else put(bits, i, 0, -99, 0, .01, .01, .01); } bits.instanceMatrix.needsUpdate = true; bitM.color.copy(hue.setHSL(t * .4 % 1, .8, .75));
    // trail: from the player to a little past the spirit
    let n = 0; if (trail && cur && !opt.paused && st.lost <= 1.2) { const end = Math.min(cur.s - .8, Math.max(st.gs, st.road + 9) + 4), stepL = trail === 1 ? 1.25 : .5; for (let s = Math.ceil((st.road + 1.4) / stepL) * stepL; s < end && n < 90; s += stepL, n++) { const q = Sim.where(s), q2 = Sim.where(s + stepL), k = Math.min(1, (end - s) / 5) * Math.min(1, (s - st.road) / 3);
      if (trail === 1) { const z = .17 * (.55 + .45 * k) * (1 + .3 * Math.max(0, Math.sin(t * 5 - s * .9))); put(dots, n, q[0], q[1] + .14, q[2], z, z * .55, z); }
      else { const dx = q2[0] - q[0], dy = q2[1] - q[1], dz = q2[2] - q[2], L = Math.hypot(dx, dy, dz) || .01; Q.setFromUnitVectors(UP, V.set(dx / L, dy / L, dz / L)); put(dots, n, (q[0] + q2[0]) / 2, (q[1] + q2[1]) / 2 + .12, (q[2] + q2[2]) / 2, .09 * k + .02, L * 1.02, .09 * k + .02, Q); } } }
    for (let i = n; i < 90; i++) put(dots, i, 0, -99, 0, .01, .01, .01); dots.instanceMatrix.needsUpdate = true;
    // marker and beam on the next soul
    beam.visible = goal === 2 && !!cur && !opt.paused; if (beam.visible) { beam.position.set(cur.c[0], cur.c[1] + 60, cur.c[2]); beam.scale.set(.5, 120, .5); }
    const mk = $('mark'), far = cur ? Math.hypot(cur.c[0] - st.pos[0], cur.c[1] - st.eye, cur.c[2] - st.pos[2]) : 0;
    const astray = st.lost > 1.2; // off the road the marker points at the spirit instead
    if ((goal === 1 && far > 3.4 || astray) && cur && !opt.paused) { cam.updateMatrixWorld(); P.set(...(astray ? [g[0], g[1] + 1.5, g[2]] : cur.c)).add(V.set(0, .5, 0)).applyMatrix4(cam.matrixWorldInverse); const back = P.z > -.1; P.applyMatrix4(cam.projectionMatrix); let x = back ? -P.x : P.x, y = back ? -1 : P.y; if (back) x = Math.sign(x || 1) * 2; const mx = 1 - 60 / w, my = 1 - 110 / h, off = Math.abs(x) > mx || Math.abs(y) > my; x = Math.max(-mx, Math.min(mx, x)); y = Math.max(-my, Math.min(my, y));
      mk.style.display = ''; mk.style.opacity = off ? .75 : 1; mk.style.transform = `translate(${(x + 1) / 2 * w}px,${(1 - y) / 2 * h}px) translate(-50%,-100%)`; mk.textContent = astray ? '' : Math.round(far) + 'm'; } else mk.style.display = 'none';
    $('cnt').textContent = st.found.length + '/81'; $('nxt').textContent = opt.paused ? 'Paused' : cur ? Math.round(far) + 'm' : 'Village done'; $('say').classList.toggle('on', st.got > 0);
    const tip = $('tip'), msg = opt.watch || opt.paused || !cur ? '' : st.lost > 1.2 ? 'Back this way' : Sim.near() ? (touch ? 'Tap the soul' : 'Click the soul') : ''; tip.classList.toggle('on', !!msg); if (msg) tip.textContent = msg;
    gl.render(scene, cam);
  }
  function size() { const r = Math.min(devicePixelRatio || 1, 2), w = view.clientWidth, h = view.clientHeight; gl.setPixelRatio(r); gl.setSize(w, h, false); cam.aspect = w / h; cam.fov = w < h ? 84 : 70; cam.updateProjectionMatrix(); dirty = true; }
  const sizer = new ResizeObserver(size); sizer.observe(view); size();
  let running = !calm, visible = true, last = 0;
  const run = on => { running = on; };
  const seen = new IntersectionObserver(e => { visible = e[0].isIntersecting; last = 0; }); seen.observe(view);
  function loop(now) {
    requestAnimationFrame(loop); if (window.__hold || !visible || document.hidden) { last = 0; return; }
    let dt = last ? Math.min(.1, (now - last) / 1000) : 1 / 60; last = now;
    const live = running && !(opt.paused && opt.watch); if (!live && !dirty) return; dirty = false;
    if (live) { taps[0] = Math.max(0, taps[0] - dt); while (dt > 0) { const d = Math.min(dt, 1 / 60); Sim.step(d, input()); dt -= d; } }
    draw();
  }
  mode(true); if (calm) { say('Paused, because your device asks for less motion. Start over plays it.'); }
  window.__view = { draw, light: n => { night = n; light(); } };
  requestAnimationFrame(loop);
})();
