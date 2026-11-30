// Builds the Project: Rebirth entity models inside Blockbench (GeckoLib Animated Model projects).
// Usage in Blockbench's console or through the MCP risky_eval tool, with a new geckolib_model project active:
//   eval(require('fs').readFileSync('E:/Projects/Project-Rebirth-mod/blockbench/tools/build_models.js', 'utf8'));
//   RebirthModels.build('basic_robot_body');
// Then, in a SEPARATE call: RebirthModels.save('basic_robot_body'). The texture is not ready within the build call, and
// saving there writes a blank PNG (the model is invisible in game).
// All coordinates below are geo.json coordinates (the character faces -Z and its right side is -X); PR.build converts
// them to Blockbench's. The bones and sizes follow docs/MODEL_SPEC.md: the main arm cubes of bodies use the player skin
// layout, and the arm cubes of armors must match the table in client/render/ArmorArmRenderer.java.
(function () {
    const fs = require('fs');
    const ROOT = 'E:/Projects/Project-Rebirth-mod/';
    const ASSETS = ROOT + 'src/main/resources/assets/projectrebirth/';

    // ------------------------------------------------------------------ helpers

    function rgb(hex) {
        const n = parseInt(hex.slice(1), 16);
        return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
    }

    function shade(hex, f) {
        const [r, g, b] = rgb(hex);
        const c = v => Math.max(0, Math.min(255, Math.round(v * f))).toString(16).padStart(2, '0');
        return '#' + c(r) + c(g) + c(b);
    }

    /** A cube: origin, size, paint; opts may hold uv, inflate, rot (Blockbench degrees) and pivot. */
    function C(o, s, p, opts) {
        return Object.assign({o, s, p}, opts || {});
    }

    /** The same cube on the other side of the body; shares its texture area unless it has its own uv. */
    function mirror(c, uv) {
        const m = Object.assign({}, c, {o: [-(c.o[0] + c.s[0]), c.o[1], c.o[2]]});
        if (uv) {
            m.uv = uv;
        } else {
            m.share = c;
            delete m.uv;
        }
        if (c.pivot) {
            m.pivot = [-c.pivot[0], c.pivot[1], c.pivot[2]];
        }
        if (c.rot) {
            m.rot = [c.rot[0], -c.rot[1], -c.rot[2]];
        }
        return m;
    }

    /** A right-side bone and its mirror. uvLeft: {index in cubes: uv} for cubes with their own area on the left. */
    function limbs(name, parent, pivot, cubes, uvLeft) {
        const left = cubes.map((c, i) => mirror(c, uvLeft && uvLeft[i]));
        return [
            {name: 'right_' + name, parent, pivot, cubes},
            {name: 'left_' + name, parent, pivot: [-pivot[0], pivot[1], pivot[2]], cubes: left}
        ];
    }

    /** Diagonal hazard stripes as paint operations. */
    function hazard(x, y, w, h, a, b, period) {
        const ops = [];
        for (let i = 0; i < w; i++) {
            for (let j = 0; j < h; j++) {
                ops.push([x + i, y + j, 1, 1, (i + j) % (period * 2) < period ? a : b]);
            }
        }
        return ops;
    }

    /** Vertical rows of small lines: vents and grilles. */
    function vents(x, y, w, rows, col, step) {
        const ops = [];
        for (let i = 0; i < rows; i++) {
            ops.push([x, y + i * (step || 2), w, 1, col]);
        }
        return ops;
    }

    // ------------------------------------------------------------------ painting

    function random(seed) {
        let s = seed >>> 0 || 1;
        return () => {
            s ^= s << 13; s >>>= 0;
            s ^= s >>> 17;
            s ^= s << 5; s >>>= 0;
            return s / 4294967296;
        };
    }

    function netOf(u, v, [w, h, d]) {
        return {
            top: [u + d, v, w, d], bottom: [u + d + w, v, w, d],
            east: [u, v + d, d, h], north: [u + d, v + d, w, h],
            west: [u + d + w, v + d, d, h], south: [u + 2 * d + w, v + d, w, h]
        };
    }

    function paintFace(ctx, rect, p, face, rand) {
        const [x, y, w, h] = rect;
        if (w <= 0 || h <= 0) {
            return;
        }
        ctx.save();
        ctx.beginPath();
        ctx.rect(x, y, w, h);
        ctx.clip();
        let base = (p.faces && p.faces[face]) || p.c;
        // owner's change after block F (the detailed weapons, p.sg): each side lit by its direction, as the game lights blocks
        if (p.sg) {
            base = shade(base, {top: 1.16, bottom: 0.68, north: 0.95, south: 0.84, east: 1.0, west: 0.9}[face]);
        }
        // clear glass (1.5.2): the face is left transparent and only its marks are drawn
        if (p.clear) {
            ctx.clearRect(x, y, w, h);
        } else {
            ctx.fillStyle = base;
            ctx.fillRect(x, y, w, h);
        }
        const noise = p.clear ? 0 : (p.n === undefined ? 0.05 : p.n);
        // the detailed weapons: the sides go from light at the top to dark at the bottom, as round metal does
        const sideFace = face !== 'top' && face !== 'bottom';
        const gradient = j => p.sg && sideFace && h > 2 ? 1.12 - 0.3 * j / (h - 1) : 1;
        if (noise > 0) {
            for (let i = 0; i < w; i++) {
                for (let j = 0; j < h; j++) {
                    const f = (1 + (rand() - 0.5) * 2 * noise) * gradient(j);
                    ctx.fillStyle = shade(base, f);
                    ctx.fillRect(x + i, y + j, 1, 1);
                }
            }
        }
        if (p.edge !== false && !p.clear && w >= 3 && h >= 3) {
            const dark = shade(base, 0.72);
            ctx.fillStyle = dark;
            ctx.fillRect(x, y + h - 1, w, 1);
            ctx.fillRect(x + w - 1, y, 1, h);
            ctx.fillStyle = shade(base, 1.18);
            ctx.fillRect(x, y, w - 1, 1);
            ctx.fillRect(x, y, 1, h - 1);
        }
        // the detailed weapons: scuffed bright on their upper edges, grimy on the lower ones, a few scratches across
        if (p.sg && p.wear !== false && !p.clear && w >= 2 && h >= 2) {
            for (let i = 0; i < w; i++) {
                if (rand() < 0.3) {
                    ctx.fillStyle = shade(base, 1.4);
                    ctx.fillRect(x + i, y, 1, 1);
                }
                if (rand() < 0.35) {
                    ctx.fillStyle = shade(base, 0.6);
                    ctx.fillRect(x + i, y + h - 1, 1, 1);
                }
            }
            const scratches = Math.floor(w * h / 60);
            for (let k = 0; k < scratches; k++) {
                const sx = x + Math.floor(rand() * w), sy = y + Math.floor(rand() * h), len = 1 + Math.floor(rand() * 3);
                ctx.fillStyle = shade(base, 1.28);
                ctx.fillRect(sx, sy, Math.min(len, x + w - sx), 1);
            }
        }
        const keys = {north: 'f', south: 'k', east: 'r', west: 'l', top: 'tp', bottom: 'bt'};
        const ops = [];
        if (face !== 'top' && face !== 'bottom' && p.all) {
            ops.push(...p.all);
        }
        if ((face === 'east' || face === 'west') && p.sd) {
            ops.push(...p.sd);
        }
        if (p[keys[face]]) {
            ops.push(...p[keys[face]]);
        }
        for (const [ox, oy, ow, oh, col] of ops) {
            ctx.fillStyle = col;
            ctx.fillRect(x + (ox < 0 ? w + ox : ox), y + (oy < 0 ? h + oy : oy), ow, oh);
        }
        ctx.restore();
    }

    /** Gives every cube a texture area: fixed uvs first, then first free place, mirrored cubes reuse their partner's. */
    function pack(cubes, startRes) {
        // A mirrored cube whose partner is not part of the model gets its own area.
        cubes.filter(c => c.share && !cubes.includes(c.share)).forEach(c => { delete c.share; });
        let res = startRes;
        let used = new Uint8Array(res * res);
        // late parts take the area their paint really covers (sizes rounded up, as the paint does)
        const size = c => c.late ? [2 * (Math.ceil(c.s[0]) + Math.ceil(c.s[2])), Math.ceil(c.s[2]) + Math.ceil(c.s[1])]
                : [Math.ceil(2 * (c.s[0] + c.s[2])), Math.ceil(c.s[2] + c.s[1])];
        const mark = (u, v, w, h) => {
            for (let y = v; y < v + h; y++) {
                for (let x = u; x < u + w; x++) {
                    if (x >= res || y >= res) {
                        throw new Error('Texture area outside the texture at ' + u + ',' + v);
                    }
                    if (used[y * res + x]) {
                        throw new Error('Texture areas overlap at ' + x + ',' + y);
                    }
                    used[y * res + x] = 1;
                }
            }
        };
        const free = (u, v, w, h) => {
            if (u + w > res || v + h > res) {
                return false;
            }
            for (let y = v; y < v + h; y++) {
                for (let x = u; x < u + w; x++) {
                    if (used[y * res + x]) {
                        return false;
                    }
                }
            }
            return true;
        };
        cubes.filter(c => c.uv).forEach(c => mark(c.uv[0], c.uv[1], ...size(c)));
        // Biggest first, so the small parts fill the gaps.
        const area = c => size(c)[0] * size(c)[1];
        const place = c => {
            const [w, h] = size(c);
            for (let v = 0; v <= res - h; v++) {
                for (let u = 0; u <= res - w; u++) {
                    if (free(u, v, w, h)) {
                        mark(u, v, w, h);
                        c.uv = [u, v];
                        return true;
                    }
                }
            }
            return false;
        };
        // The parts of the accepted models first, exactly as they were always packed; the parts added later (late: true,
        // the gadgets of 1.5.0) only into what is left, so that nothing already painted moves.
        for (const c of [...cubes].filter(c => !c.late).sort((a, b) => area(b) - area(a))) {
            if (c.uv || c.share) {
                continue;
            }
            if (!place(c)) {
                throw new Error('No texture space for a cube of size ' + c.s);
            }
        }
        // the paint of an older part with a fractional size spills a little past its packed area: keep the late parts off it
        for (const c of cubes.filter(c => !c.late && c.uv)) {
            const w = 2 * (Math.ceil(c.s[0]) + Math.ceil(c.s[2])), h = Math.ceil(c.s[2]) + Math.ceil(c.s[1]);
            for (let y = c.uv[1]; y < Math.min(res, c.uv[1] + h); y++) {
                for (let x = c.uv[0]; x < Math.min(res, c.uv[0] + w); x++) {
                    used[y * res + x] = 1;
                }
            }
        }
        // the parts of 1.6.0 (latest) after those of 1.5.0, and those of 1.7.0 (newest) after them, so that the older ones keep their places
        const rank = c => c.newest ? 2 : c.latest ? 1 : 0;
        for (const c of [...cubes].filter(c => c.late).sort((a, b) => rank(a) - rank(b) || area(b) - area(a))) {
            if (c.uv || c.share) {
                continue;
            }
            // the texture may not grow: the first-person arms of bodies (vanilla player arm, 64) and armors (128) read it by size
            if (!place(c)) {
                throw new Error('No texture space for a late cube of size ' + c.s + ': make the new parts smaller');
            }
        }
        cubes.filter(c => c.share).forEach(c => { c.uv = c.share.uv; });
        return res;
    }

    /**
     * Holes in a model (1.7.0): faces whose texture area, as the game reads it, takes in pixels left transparent. With box UV
     * the game lays the faces out by the cube's size rounded down, while the painting rounds sizes up; a fractional size shifts a
     * face onto the empty corners of the net, and the game shows a hole there (the brute's head, the manipulators). Clear glass
     * (clear: true) is left out: it is transparent by design. Returns "cube/face" names.
     */
    function textureHoles(cubes, canvas, spec) {
        const boneOf = c => { const b = spec.bones.find(b => b.cubes.includes(c)); return b ? b.name : 'cube'; };
        const ctx = canvas.getContext('2d');
        const data = ctx.getImageData(0, 0, canvas.width, canvas.height).data;
        const out = [];
        cubes.forEach((c, index) => {
            const owner = c.share || c;
            if (!owner.uv || (c.p && c.p.clear)) {
                return;
            }
            // GeckoLib lays the faces out by the sizes rounded down (BakedModelFactory: Math.floor), the painting by the sizes rounded up
            const net = netOf(owner.uv[0], owner.uv[1], owner.s.map(Math.floor));
            for (const [face, [x, y, w, h]] of Object.entries(net)) {
                if (w <= 0 || h <= 0) {
                    continue;
                }
                let empty = 0;
                for (let j = Math.floor(y); j < Math.ceil(y + h - 1e-6); j++) {
                    for (let i = Math.floor(x); i < Math.ceil(x + w - 1e-6); i++) {
                        if (i < 0 || j < 0 || i >= canvas.width || j >= canvas.height || data[(j * canvas.width + i) * 4 + 3] === 0) {
                            empty++;
                        }
                    }
                }
                if (empty > 0) {
                    out.push(boneOf(c) + '#' + index + '/' + face + ' (size ' + owner.s.join('x') + ')');
                }
            }
        });
        return out;
    }

    /** Every model's holes without building it: the check for all specs (a list of "model: holes"). */
    function checkAll() {
        const out = [];
        for (const id of Object.keys(SPECS)) {
            const spec = SPECS[id];
            const cubes = allCubes(spec);
            // packing gives the cubes their places: put everything back afterwards, so that a build after the check is the same
            const before = cubes.map(c => [c, 'uv' in c, c.uv]);
            const texRes = spec.texRes;
            spec.texRes = pack(cubes, spec.res);
            const holes = textureHoles(cubes, paintTexture(spec, cubes), spec);
            before.forEach(([c, had, uv]) => { if (had) { c.uv = uv; } else { delete c.uv; } });
            spec.texRes = texRes;
            if (holes.length) {
                out.push(id + ': ' + holes.length + ' — ' + holes.slice(0, 6).join(', '));
            }
        }
        return out;
    }

    function paintTexture(spec, cubes) {
        const canvas = document.createElement('canvas');
        canvas.width = canvas.height = spec.texRes || spec.res;
        const ctx = canvas.getContext('2d');
        const rand = random(spec.seed || 12345);
        for (const c of cubes) {
            if (c.share) {
                continue;
            }
            const net = netOf(c.uv[0], c.uv[1], c.s.map(Math.ceil));
            for (const face of Object.keys(net)) {
                paintFace(ctx, net[face], c.p, face, rand);
            }
        }
        // 1.7.0: GeckoLib reads a part's faces by its sizes rounded down; for a part with a fractional size those faces fall partly
        // on the empty corners of the net painted above, which show as holes. Paint them again where the game reads them, with
        // a random of their own so that nothing else changes (whole-size parts are left exactly as they were).
        cubes.forEach((c, index) => {
            if (c.share || c.s.every(v => Number.isInteger(v))) {
                return;
            }
            const own = random((spec.seed || 12345) * 31 + index);
            const net = netOf(c.uv[0], c.uv[1], c.s.map(Math.floor));
            for (const face of Object.keys(net)) {
                paintFace(ctx, net[face], c.p, face, own);
            }
        });
        return canvas;
    }

    /** The burnt look of a wreck: same texture areas, dark, scorched, with a few glowing burns. */
    function wreckedFrom(canvas, seed) {
        const out = document.createElement('canvas');
        out.width = canvas.width;
        out.height = canvas.height;
        const ctx = out.getContext('2d');
        ctx.drawImage(canvas, 0, 0);
        const image = ctx.getImageData(0, 0, out.width, out.height);
        const rand = random(seed);
        const blots = [];
        for (let i = 0; i < 90; i++) {
            blots.push([rand() * out.width, rand() * out.height, 1.5 + rand() * 5]);
        }
        for (let y = 0; y < out.height; y++) {
            for (let x = 0; x < out.width; x++) {
                const a = (y * out.width + x) * 4;
                if (image.data[a + 3] === 0) {
                    continue;
                }
                const grey = (image.data[a] + image.data[a + 1] + image.data[a + 2]) / 3;
                let k = 0.4 + rand() * 0.12;
                let burn = false;
                for (const [bx, by, br] of blots) {
                    const dist = Math.hypot(x - bx, y - by);
                    if (dist < br) {
                        k *= 0.45;
                        burn = burn || (dist < 1 && br > 5);
                    }
                }
                image.data[a] = burn ? 214 : Math.min(255, (grey * 0.75 + image.data[a] * 0.25) * k + 8);
                image.data[a + 1] = burn ? 92 : (grey * 0.75 + image.data[a + 1] * 0.25) * k + 6;
                image.data[a + 2] = burn ? 24 : (grey * 0.75 + image.data[a + 2] * 0.25) * k + 4;
            }
        }
        ctx.putImageData(image, 0, 0);
        return out;
    }

    // ------------------------------------------------------------------ animation shorthands

    /** A value at evenly spaced moments of the loop. */
    function steps(length, values) {
        const out = {};
        values.forEach((v, i) => { out[(length * i / (values.length - 1)).toFixed(3)] = v; });
        return out;
    }

    function walk(c) {
        const l = c.length, s = c.stride, a = c.arm, k = c.armZ || 0;
        const bones = {
            right_leg: {r: steps(l, [[s, 0, 0], [-s, 0, 0], [s, 0, 0]])},
            left_leg: {r: steps(l, [[-s, 0, 0], [s, 0, 0], [-s, 0, 0]])},
            right_arm: {r: steps(l, [[-a, 0, k], [a, 0, k], [-a, 0, k]])},
            left_arm: {r: steps(l, [[a, 0, -k], [-a, 0, -k], [a, 0, -k]])},
            torso: {
                p: steps(l, [[0, 0, 0], [0, c.bob, 0], [0, 0, 0], [0, c.bob, 0], [0, 0, 0]]),
                r: steps(l, [[c.lean || 0, c.twist || 0, c.roll], [c.lean || 0, 0, 0], [c.lean || 0, -(c.twist || 0), -c.roll], [c.lean || 0, 0, 0], [c.lean || 0, c.twist || 0, c.roll]])
            }
        };
        return {length: l, loop: 'loop', ease: c.ease, bones};
    }

    function idle(c) {
        const l = c.length;
        const bones = {
            torso: {p: steps(l, [[0, 0, 0], [0, c.bob, 0], [0, 0, 0]])},
            right_arm: {r: steps(l, [[0, 0, 0], [c.arm, 0, c.armZ], [0, 0, 0]])},
            left_arm: {r: steps(l, [[0, 0, 0], [c.arm, 0, -c.armZ], [0, 0, 0]])}
        };
        if (c.sway) {
            bones.torso.r = steps(l, [[0, 0, 0], [0, 0, c.sway], [0, 0, 0], [0, 0, -c.sway], [0, 0, 0]]);
        }
        if (c.antenna) {
            bones.antenna = {r: steps(l, [[0, 0, 0], [0, 0, c.antenna], [0, 0, 0], [0, 0, -c.antenna], [0, 0, 0]])};
        }
        return {length: l, loop: 'loop', ease: c.ease, bones};
    }

    const STEP_TIME = 0.05; // Blockbench's animation snapping
    const THIGH = 6, SHIN = 6, HIP_HEIGHT = 12; // Bodies: the knee is at height 6.
    const DEG = 180 / Math.PI;

    /** Thigh and shin angles that put the foot at (forward, below) from the hip. The knee always bends forward. */
    function legAngles(forward, below) {
        const reach = Math.min(Math.hypot(forward, below), THIGH + SHIN - 0.02);
        const aim = Math.atan2(forward, below);
        const hip = Math.acos((THIGH * THIGH + reach * reach - SHIN * SHIN) / (2 * THIGH * reach));
        const knee = Math.PI - Math.acos((THIGH * THIGH + SHIN * SHIN - reach * reach) / (2 * THIGH * SHIN));
        return [-(aim + hip) * DEG, knee * DEG];
    }

    /** One channel of a loop: fn gets the phase 0..1 of the loop and returns the three values. */
    function looped(length, step, fn) {
        const count = Math.round(length / step);
        const out = {};
        for (let i = 0; i <= count; i++) {
            out[(length * i / count).toFixed(3)] = fn((i % count) / count).map(v => Math.round(v * 100) / 100);
        }
        return out;
    }

    /**
     * The movement of every body: the feet follow a path and the legs are solved from it, so that the same code gives
     * a robot's stomp and a person's walk. What differs between the classes is only the data:
     * hold: part of each step the machine stands still (0 for a smooth movement); soft: its motors start and stop softly;
     * square: the foot goes up, across and down instead of along an arc; stance: part of the cycle a foot is on the ground;
     * stride, lift, shift: the foot path in pixels; hip: height of the hips; bob, bobAt: how much and when they drop;
     * lean, roll, twist, pelvis, sway: the body (twist and pelvis turn shoulders and hips against each other);
     * arm, lag: arm swing and how far it trails the legs; elbow: [bend, added bend when forward]; elbowLag: forearm trailing;
     * headRoll: part of the body's roll the head takes back; antenna: its spring after a footfall.
     */
    function bodyGait(c) {
        const S = c.stride, H = c.lift, st = c.stance || 0.5, hold = c.hold || 0, shift = c.shift || 0;
        const warp = t => {
            if (!hold) {
                return t;
            }
            const half = (((t % 1) + 1) % 1) * 2, k = Math.floor(half);
            let v = Math.min((half - k) / (1 - hold), 1);
            if (c.soft) {
                v = v * v * (3 - 2 * v);
            }
            return (k + v) / 2;
        };
        const foot = f => {
            f = ((f % 1) + 1) % 1;
            if (f < st) {
                return [shift + S * (1 - 2 * f / st), 0];
            }
            const u = (f - st) / (1 - st);
            if (c.square) {
                const across = Math.max(0, Math.min(1, (u - 0.15) / 0.7));
                return [shift - S + 2 * S * across, H * Math.min(1, Math.min(u, 1 - u) / 0.15)];
            }
            return [shift - S + 2 * S * u * u * (3 - 2 * u), H * Math.sin(Math.PI * Math.pow(u, 0.8))];
        };
        const hip = t => c.hip - c.bob * (1 + Math.cos(4 * Math.PI * (warp(t) - (c.bobAt || 0)))) / 2;
        const leg = (t, side) => {
            const [x, y] = foot(warp(t) + (side > 0 ? 0 : 0.5));
            return legAngles(x + side * (c.stagger || 0), hip(t) - y);
        };
        const arm = t => (c.arm || 0) * Math.cos(2 * Math.PI * (t - (c.lag || 0)));
        const forward = t => (c.arm ? 0.5 - arm(t) / (2 * c.arm) : 0);
        const armPitch = t => (c.armBase || 0) + arm(warp(t)) - c.lean * (c.armHang === undefined ? 0.8 : c.armHang);
        const elbow = t => -(c.elbow[0] + c.elbow[1] * forward(warp(t) - (c.elbowLag || 0)));
        const splay = c.splay || 0, out = c.armOut || 0;
        const bones = {
            root: {
                p: looped(c.length, STEP_TIME, t => [0, hip(t) - HIP_HEIGHT, 0]),
                r: looped(c.length, STEP_TIME, t => [0, -(c.pelvis || 0) * Math.cos(2 * Math.PI * warp(t)), (c.sway || 0) * Math.sin(2 * Math.PI * warp(t))])
            },
            right_leg: {r: looped(c.length, STEP_TIME, t => [leg(t, 1)[0], 0, splay])},
            left_leg: {r: looped(c.length, STEP_TIME, t => [leg(t, -1)[0], 0, -splay])},
            right_shin: {r: looped(c.length, STEP_TIME, t => [leg(t, 1)[1], 0, 0])},
            left_shin: {r: looped(c.length, STEP_TIME, t => [leg(t, -1)[1], 0, 0])},
            right_arm: {r: looped(c.length, STEP_TIME, t => [armPitch(t), 0, out])},
            left_arm: {r: looped(c.length, STEP_TIME, t => [armPitch(t + 0.5), 0, -out])},
            right_forearm: {r: looped(c.length, STEP_TIME, t => [elbow(t), 0, 0])},
            left_forearm: {r: looped(c.length, STEP_TIME, t => [elbow(t + 0.5), 0, 0])},
            torso: {r: looped(c.length, STEP_TIME, t => [c.lean, ((c.twist || 0) + (c.pelvis || 0)) * Math.cos(2 * Math.PI * warp(t)), (c.roll || 0) * Math.sin(2 * Math.PI * warp(t))])},
            head: {r: looped(c.length, STEP_TIME, t => [0, 0, -(c.headRoll || 0) * ((c.roll || 0) + (c.sway || 0)) * Math.sin(2 * Math.PI * warp(t))])}
        };
        if (c.antenna) {
            bones.antenna = {r: looped(c.length, STEP_TIME, t => {
                const half = t * 2, u = half - Math.floor(half);
                return [0, 0, (Math.floor(half) ? -1 : 1) * c.antenna * Math.exp(-4 * u) * Math.sin(5 * Math.PI * u)];
            })};
        }
        return {length: c.length, loop: 'loop', bones};
    }

    /** A machine standing still: it looks around in separate moves and its spring antenna reacts to each of them. */
    function machineIdle(c) {
        const L = c.length, m = c.move, Y = c.scan, [a, b, d] = c.moves, [ax, az] = c.arm;
        const keys = (...pairs) => Object.fromEntries(pairs.map(([t, v]) => [t.toFixed(3), v]));
        const still = v => keys([0, v], [L, v]);
        const armKeys = side => keys([0, [ax, 0, side * az]], [b, [ax, 0, side * az]],
            [b + 0.1, [ax - (side > 0 ? c.twitch : 0), 0, side * az]], [b + 0.35, [ax, 0, side * az]], [L, [ax, 0, side * az]]);
        const bones = {
            head: {r: keys([0, [0, 0, 0]], [a, [0, 0, 0]], [a + m, [0, Y, 0]], [b, [0, Y, 0]], [b + m, [0, -Y, 0]], [d, [0, -Y, 0]], [d + m, [0, 0, 0]], [L, [0, 0, 0]])},
            torso: {p: keys([0, [0, 0, 0]], [L / 2, [0, -c.settle, 0]], [L, [0, 0, 0]])},
            right_arm: {r: armKeys(1)},
            left_arm: {r: armKeys(-1)},
            right_leg: {r: still([0, 0, c.splay])},
            left_leg: {r: still([0, 0, -c.splay])}
        };
        const spring = {'0.000': [0, 0, 0]};
        [a, b, d].forEach(t => [[0.1, 1], [0.2, -0.6], [0.3, 0.3], [0.4, 0]].forEach(([dt, k]) => {
            spring[(t + dt).toFixed(3)] = [0, 0, k * c.antenna];
        }));
        spring[L.toFixed(3)] = [0, 0, 0];
        bones.antenna = {r: spring};
        return {length: L, loop: 'loop', ease: c.ease, bones};
    }

    /**
     * A living body standing still: breathing, the weight slowly going from leg to leg, looking around.
     * breaths and glances: how many in one loop; weight: side lean; knee: how much the free leg gives way.
     */
    function livingIdle(c) {
        const STEP = 0.25, turn = (t, n) => Math.sin(2 * Math.PI * n * t);
        const leg = (t, side) => legAngles(side * 0.5, 11.85 + side * c.knee * turn(t, 1));
        const armOut = (t, side) => side * (c.armOut + 0.4 * turn(t, c.breaths));
        return {length: c.length, loop: 'loop', bones: {
            root: {
                p: looped(c.length, STEP, () => [0, -0.15, 0]),
                r: looped(c.length, STEP, t => [0, 0, c.weight * turn(t, 1)])
            },
            torso: {
                p: looped(c.length, STEP, t => [0, c.breath * (1 + turn(t, c.breaths)) / 2, 0]),
                r: looped(c.length, STEP, t => [-c.chest * turn(t, c.breaths), 0, -c.weight * 0.6 * turn(t, 1)])
            },
            head: {r: looped(c.length, STEP, t => [c.nod * turn(t, c.breaths), c.look * turn(t, c.glances), 0])},
            right_leg: {r: looped(c.length, STEP, t => [leg(t, 1)[0], 0, 0])},
            left_leg: {r: looped(c.length, STEP, t => [leg(t, -1)[0], 0, 0])},
            right_shin: {r: looped(c.length, STEP, t => [leg(t, 1)[1], 0, 0])},
            left_shin: {r: looped(c.length, STEP, t => [leg(t, -1)[1], 0, 0])},
            right_arm: {r: looped(c.length, STEP, t => [c.armBase, 0, armOut(t, 1)])},
            left_arm: {r: looped(c.length, STEP, t => [c.armBase, 0, armOut(t, -1)])},
            right_forearm: {r: looped(c.length, STEP, t => [-c.elbow - 1.5 * turn(t, c.breaths), 0, 0])},
            left_forearm: {r: looped(c.length, STEP, t => [-c.elbow - 1.5 * turn(t, c.breaths), 0, 0])}
        }};
    }

    /** idle and interact as given; style holds the character of the class, walk, run and sneak what differs from it. */
    function bodyAnimations(cfg) {
        const of = part => bodyGait(Object.assign({}, cfg.style, part));
        return {
            'animation.body.idle': cfg.idle,
            'animation.body.walk': of(cfg.walk),
            'animation.body.run': of(cfg.run),
            'animation.body.sneak': of(cfg.sneak),
            // The same bent pose, without steps, and only barely moving.
            'animation.body.crouch': of(Object.assign({}, cfg.sneak, {length: 3, hold: 0, stride: 0, lift: 0, stagger: 1.5, arm: 0, bob: 0.12, roll: 0, sway: 0, twist: 0, pelvis: 0})),
            'animation.body.interact': cfg.interact,
            'animation.body.shutdown': BODY_SHUTDOWN,
            'animation.body.wrecked': BODY_WRECKED
        };
    }

    /** Keyframes from a list of [time, value] pairs. */
    const KF = (...pairs) => Object.fromEntries(pairs.map(([t, v]) => [t.toFixed(3), v]));
    /**
     * 1.7.1, block J. An android shut down (structural integrity gone): it sinks onto both knees, the shins flat on the ground
     * behind it, bows its head and lets its arms hang. The same for every class: the bones and their pivots are shared.
     */
    const BODY_SHUTDOWN = {length: 1.4, loop: 'hold', ease: 'easeInOutSine', bones: {
        root: {p: KF([0, [0, 0, 0]], [1.0, [0, -6, 0]], [1.4, [0, -6, 0]])},
        right_leg: {r: KF([0, [0, 0, 0]], [1.0, [-8, 0, 4]], [1.4, [-8, 0, 4]])},
        left_leg: {r: KF([0, [0, 0, 0]], [1.0, [-4, 0, -4]], [1.4, [-4, 0, -4]])},
        right_shin: {r: KF([0, [0, 0, 0]], [1.0, [92, 0, 0]], [1.4, [92, 0, 0]])},
        left_shin: {r: KF([0, [0, 0, 0]], [1.0, [90, 0, 0]], [1.4, [90, 0, 0]])},
        torso: {r: KF([0, [0, 0, 0]], [1.0, [20, 0, 0]], [1.4, [26, 0, 0]])},
        head: {r: KF([0, [0, 0, 0]], [1.4, [26, 6, 0]])},
        right_arm: {r: KF([0, [0, 0, 0]], [1.4, [-12, 0, 6]])},
        left_arm: {r: KF([0, [0, 0, 0]], [1.4, [-10, 0, -6]])},
        right_forearm: {r: KF([0, [0, 0, 0]], [1.4, [-14, 0, 0]])},
        left_forearm: {r: KF([0, [0, 0, 0]], [1.4, [-12, 0, 0]])}
    }};
    /**
     * A wreck (an android's critical integrity gone; a destroyed body of the player leaves the same): the knees buckle and it
     * falls flat on its face, the head turned aside, the arms thrown out. Shifted back so that it lies over the place it stood.
     */
    const BODY_WRECKED = {length: 1.2, loop: 'hold', bones: {
        root: {r: KF([0, [0, 0, 0]], [0.45, [12, 0, 0]], [1.0, [88, 0, 6]], [1.2, [86, 0, 6]]),
            p: KF([0, [0, 0, 0]], [0.45, [0, -3, 1]], [1.0, [0, 2, 15]], [1.2, [0, 2, 15]])},
        right_leg: {r: KF([0, [0, 0, 0]], [0.45, [-24, 0, 4]], [1.2, [4, 0, 8]])},
        left_leg: {r: KF([0, [0, 0, 0]], [0.45, [-18, 0, -4]], [1.2, [6, 0, -10]])},
        right_shin: {r: KF([0, [0, 0, 0]], [0.45, [46, 0, 0]], [1.2, [14, 0, 0]])},
        left_shin: {r: KF([0, [0, 0, 0]], [0.45, [40, 0, 0]], [1.2, [8, 0, 0]])},
        torso: {r: KF([0, [0, 0, 0]], [0.45, [18, 0, 0]], [1.2, [4, 0, -3]])},
        head: {r: KF([0, [0, 0, 0]], [0.45, [10, 0, 0]], [1.2, [-24, 48, 0]])},
        right_arm: {r: KF([0, [0, 0, 0]], [0.45, [-20, 0, 10]], [1.2, [6, 0, 24]])},
        left_arm: {r: KF([0, [0, 0, 0]], [0.45, [-16, 0, -10]], [1.2, [10, 0, -30]])},
        right_forearm: {r: KF([0, [0, 0, 0]], [1.2, [-24, 0, 0]])},
        left_forearm: {r: KF([0, [0, 0, 0]], [1.2, [-10, 0, 0]])}
    }};

    // ------------------------------------------------------------------ artificial bodies

    /** The bones every body shares; the main cubes keep the player skin layout (see MODEL_SPEC). */
    function bodyBones(b) {
        const armW = b.slim ? 3 : 4;
        const armX = b.slim ? -7 : -8;
        const pivotX = b.slim ? -5.5 : -6;
        return [
            {name: 'root', pivot: [0, 0, 0], cubes: []},
            ...limbs('leg', 'root', [-2, 12, 0],
                [C([-4, 0, -2], [4, 12, 4], b.leg, {uv: [0, 16]}), ...b.legX], {0: [16, 48]}),
            {name: 'torso', parent: 'root', pivot: [0, 12, 0],
                cubes: [C([-4, 12, -2], [8, 12, 4], b.torso, {uv: [16, 16]}), ...b.torsoX]},
            {name: 'head', parent: 'torso', pivot: [0, 24, 0],
                cubes: [C([-4, 24, -4], [8, 8, 8], b.head, {uv: [0, 0]}), ...b.headX]},
            ...(b.antenna ? [{name: 'antenna', parent: 'head', pivot: b.antenna.pivot, cubes: b.antenna.cubes}] : []),
            ...limbs('arm', 'torso', [pivotX, 22, 0],
                [C([armX, 12, -2], [armW, 12, 4], b.arm, {uv: [40, 16]}), ...b.armX], {0: [32, 48]})
        ];
    }

    const INTERACT_NOD = {length: 0.7, loop: 'once', ease: 'easeInOutSine', bones: {
        torso: {r: {'0.000': [0, 0, 0], '0.300': [10, 0, 0], '0.700': [0, 0, 0]}}
    }};

    const SPECS = {};
    /** Models made before the hole check (1.7.0) that still have holes; empty is the goal. Filled from checkAll(). */
    const KNOWN_HOLES = new Set([]);

    // 1. Basic robot: a cheap welded machine. Scratched grey steel, rust, one amber eye slot, exposed joints.
    (function () {
        const steel = '#7d848c', dark = '#3a3f46', joint = '#4c5158', rust = '#8c5a38', amber = '#ffb02e';
        SPECS.basic_robot_body = {
            res: 64, seed: 101,
            joints: {knee: 6, elbow: 17},
            bones: bodyBones({
                head: {c: steel, n: 0.08,
                    f: [[1, 2, 6, 2, dark], [2, 2, 4, 1, amber], [3, 3, 2, 1, shade(amber, 0.7)],
                        ...vents(2, 5, 4, 2, dark), [0, 0, 8, 1, shade(steel, 1.2)], [0, 7, 2, 1, rust]],
                    sd: [[2, 2, 4, 3, shade(steel, 0.8)], [3, 3, 2, 1, dark], [0, 6, 3, 2, rust]],
                    k: [[2, 1, 4, 3, shade(steel, 0.75)], [3, 5, 2, 1, dark]],
                    tp: [[1, 1, 6, 6, shade(steel, 0.9)], [3, 3, 2, 2, dark]]},
                headX: [
                    C([-5, 26, -1.5], [1, 3, 3], {c: joint, edge: false}),
                    mirror(C([-5, 26, -1.5], [1, 3, 3], {c: joint, edge: false})),
                    C([-2.5, 24, -5], [5, 2, 1], {c: dark, f: [[1, 0, 1, 2, joint], [3, 0, 1, 2, joint]], edge: false})
                ],
                antenna: {pivot: [2.5, 32, 0], cubes: [
                    C([2, 32, -0.5], [1, 4, 1], {c: dark, edge: false}),
                    C([1.5, 36, -1], [2, 1, 2], {c: '#c9352b', edge: false})
                ]},
                torso: {c: steel, n: 0.08,
                    f: [[0, 0, 8, 1, shade(steel, 1.2)], [3, 8, 2, 2, dark], [0, -2, 8, 2, joint], [6, 4, 2, 3, rust]],
                    k: [[1, 1, 6, 8, shade(steel, 0.8)], ...vents(2, 2, 4, 3, dark)],
                    sd: [[1, 2, 2, 7, shade(steel, 0.75)]]},
                torsoX: [
                    C([-3, 17, -3], [6, 5, 1], {c: shade(steel, 0.85),
                        f: [[1, 1, 2, 2, '#42e06a'], [4, 1, 1, 1, '#d94c3a'], [4, 3, 1, 1, amber], [1, 3, 2, 1, dark]]}),
                    C([-3, 14, 2], [6, 8, 2], {c: rust, n: 0.12,
                        k: [...vents(1, 1, 4, 3, dark)]}),
                    C([-4.5, 12, -2.5], [9, 2, 5], {c: joint, f: [[1, 0, 1, 2, dark], [7, 0, 1, 2, dark]]})
                ],
                arm: {c: steel, n: 0.08, all: [[0, 3, 4, 2, joint], [0, -3, 4, 1, dark], [0, -1, 4, 1, dark]]},
                armX: [
                    C([-8.5, 21.5, -2.5], [5, 3, 5], {c: shade(steel, 0.9), n: 0.1, all: [[0, -1, 5, 1, dark]]}),
                    C([-8.5, 16, -2.5], [5, 1, 5], {c: joint, edge: false})
                ],
                leg: {c: steel, n: 0.08, all: [[0, 0, 4, 2, joint], [0, 5, 4, 2, joint], [0, -1, 4, 1, dark]]},
                legX: [
                    C([-4.5, 6, -2.5], [5, 2, 5], {c: rust, n: 0.12}),
                    C([-4.5, -0.1, -3], [5, 2, 6], {c: dark, f: [[1, 0, 3, 1, joint]]})
                ]
            }),
            animations: bodyAnimations({
                // Old servos: abrupt starts and stops, a pause on every step, stiff arms, feet set down like a machine's.
                idle: machineIdle({length: 6, moves: [1.2, 2.8, 4.4], move: 0.15, scan: 24, settle: 0.1, arm: [-1, 3], twitch: 5, splay: 2, antenna: 22}),
                style: {square: true, hip: 11.8, splay: 2, armOut: 3, elbow: [5, 0], antenna: 18},
                walk: {length: 1.2, hold: 0.3, stride: 4.5, lift: 1, bob: 0.7, lean: 0, roll: 3, arm: 13},
                run: {length: 0.8, hold: 0.15, stride: 6.5, lift: 3.5, hip: 11.4, bob: 0.9, lean: 7, roll: 3, arm: 26, elbow: [28, 0]},
                sneak: {length: 1.5, hold: 0.3, stride: 3, lift: 1.5, hip: 10.4, bob: 0.3, lean: 8, roll: 1.5, arm: 5, elbow: [25, 0], splay: 3},
                interact: {length: 0.8, loop: 'once', bones: {
                    right_arm: {r: {'0.000': [0, 0, 0], '0.150': [-150, 0, 10], '0.300': [-150, 0, -6], '0.450': [-150, 0, 10], '0.800': [0, 0, 0]}},
                    antenna: {r: {'0.000': [0, 0, 0], '0.200': [0, 0, 22], '0.400': [0, 0, -22], '0.800': [0, 0, 0]}}
                }}
            })
        };
    })();

    // 2. Improved robot: a factory-finished machine. White shell, blue plates, a glowing core and a sensor band.
    (function () {
        const white = '#dfe5ea', blue = '#2f6fc4', dark = '#20262e', cyan = '#55e8ff', grey = '#8a939c';
        SPECS.improved_robot_body = {
            res: 64, seed: 202, visorHeight: 1, eyes: 27,
            joints: {knee: 6, elbow: 17},
            bones: bodyBones({
                head: {c: white, n: 0.03,
                    f: [[0, 2, 8, 3, dark], [1, 3, 2, 1, cyan], [5, 3, 2, 1, cyan], [2, 6, 4, 1, grey], [3, 0, 2, 2, blue]],
                    sd: [[0, 2, 8, 3, dark], [3, 5, 2, 2, blue]],
                    k: [[3, 0, 2, 8, blue], [1, 5, 6, 1, grey]],
                    tp: [[3, 0, 2, 8, blue]]},
                headX: [
                    C([-1, 32, -3], [2, 1, 6], {c: blue, n: 0.03}),
                    C([-5, 26.5, -1], [1, 2, 2], {c: blue, sd: [[0, 0, 2, 2, cyan]], edge: false}),
                    mirror(C([-5, 26.5, -1], [1, 2, 2], {c: blue, sd: [[0, 0, 2, 2, cyan]], edge: false}))
                ],
                antenna: {pivot: [3, 32, 2], cubes: [
                    C([2.5, 32, 1.5], [1, 3, 1], {c: grey, edge: false})
                ]},
                torso: {c: white, n: 0.03,
                    f: [[0, 7, 8, 5, blue], [3, 7, 2, 5, dark], [1, 0, 6, 1, grey]],
                    k: [[1, 1, 6, 6, grey], [0, 7, 8, 5, blue]],
                    sd: [[0, 7, 4, 5, blue]]},
                torsoX: [
                    C([-3, 18, -3], [6, 4, 1], {c: white, n: 0.03, f: [[2, 1, 2, 2, cyan]]}),
                    C([-1.5, 18.5, -3.25], [3, 3, 0.5], {c: cyan, n: 0, edge: false}),
                    C([-3, 15, 2], [6, 8, 3], {c: blue, n: 0.04, k: [...vents(1, 1, 4, 3, cyan)]}),
                    C([-4.5, 12, -2.5], [9, 1, 5], {c: dark, n: 0, edge: false})
                ],
                arm: {c: white, n: 0.03, all: [[0, 4, 4, 1, dark], [0, -5, 4, 1, grey]]},
                armX: [
                    C([-9, 21, -3], [5, 4, 6], {c: blue, n: 0.04, sd: [[1, 1, 4, 2, cyan]], f: [[0, 0, 5, 1, white]]}),
                    C([-8.5, 13, -2.5], [5, 4, 5], {c: blue, n: 0.04})
                ],
                leg: {c: white, n: 0.03, all: [[0, 5, 4, 1, dark], [0, -1, 4, 1, dark]]},
                legX: [
                    C([-4.5, 2, -2.5], [5, 4, 1], {c: blue, n: 0.04, f: [[2, 0, 1, 4, cyan]]}),
                    C([-4.5, -0.1, -3.5], [5, 2, 6], {c: dark, n: 0.04, tp: [[0, 0, 5, 2, grey]]}),
                    C([-4.5, 8, -2.5], [5, 3, 1], {c: blue, n: 0.04})
                ]
            }),
            animations: bodyAnimations({
                // Good motors: still step by step and perfectly even, but soft, and without the rattle.
                idle: machineIdle({length: 7, moves: [1.5, 3.2, 5], move: 0.5, scan: 16, settle: 0.15, arm: [-2, 2], twitch: 2, splay: 1, antenna: 8, ease: 'easeInOutSine'}),
                style: {soft: true, hip: 11.7, splay: 1, armOut: 1.5, elbow: [18, 0], antenna: 7},
                walk: {length: 1, hold: 0.1, stride: 5.5, lift: 1.3, bob: 0.45, lean: 1, roll: 1.2, twist: 1.5, arm: 20},
                run: {length: 0.7, hold: 0.05, stride: 7.5, lift: 4, hip: 11.2, bob: 0.7, lean: 9, roll: 1.2, twist: 2.5, arm: 38, elbow: [55, 0]},
                sneak: {length: 1.4, hold: 0.15, stride: 3.5, lift: 1.5, hip: 10.2, bob: 0.25, lean: 12, roll: 0.8, arm: 7, elbow: [28, 0]},
                interact: {length: 0.9, loop: 'once', ease: 'easeInOutSine', bones: {
                    right_arm: {r: {'0.000': [0, 0, 0], '0.250': [-90, 25, 0], '0.650': [-90, 25, 0], '0.900': [0, 0, 0]}},
                    torso: {r: {'0.000': [0, 0, 0], '0.250': [0, 8, 0], '0.650': [0, 8, 0], '0.900': [0, 0, 0]}}
                }}
            })
        };
    })();

    // 3. Advanced synthetic: a mannequin. Pale polymer skin with visible seams, grey suit, simple glowing eyes.
    (function () {
        const skin = '#d9d4cc', seam = '#a59f96', suit = '#59616b', dark = '#333941', cyan = '#6fe3f5';
        SPECS.advanced_synthetic_body = {
            res: 64, seed: 303,
            joints: {knee: 6, elbow: 17},
            bones: bodyBones({
                slim: true,
                head: {c: skin, n: 0.02,
                    f: [[1, 3, 2, 1, cyan], [5, 3, 2, 1, cyan], [3, 4, 2, 1, seam], [3, 6, 2, 1, seam], [0, 1, 8, 1, seam], [0, 0, 8, 1, shade(skin, 0.92)]],
                    sd: [[0, 1, 8, 1, seam], [3, 2, 1, 6, seam], [5, 3, 1, 2, shade(skin, 0.85)]],
                    k: [[0, 1, 8, 1, seam], [3, 1, 2, 7, shade(skin, 0.9)], [3, 4, 2, 1, seam]],
                    tp: [[3, 0, 2, 8, seam]]},
                headX: [],
                torso: {c: suit, n: 0.03,
                    f: [[3, 0, 2, 12, dark], [1, 2, 6, 1, skin], [1, 9, 6, 1, dark], [3, 3, 2, 2, cyan], [0, -1, 8, 1, dark]],
                    k: [[3, 0, 2, 12, dark], [0, 3, 8, 1, skin]],
                    sd: [[1, 0, 2, 12, dark]]},
                torsoX: [
                    C([-3, 23, -2.5], [6, 1, 5], {c: skin, n: 0.02, edge: false}),
                    C([-2, 18, 2], [4, 4, 1], {c: dark, k: [[1, 1, 2, 2, cyan]], edge: false})
                ],
                arm: {c: skin, n: 0.02,
                    all: [[0, 2, 4, 1, seam], [0, 6, 4, 1, seam], [0, 3, 4, 3, suit], [0, 9, 4, 1, seam], [0, 10, 4, 1, dark]]},
                armX: [],
                leg: {c: suit, n: 0.03,
                    all: [[0, 5, 4, 1, seam], [0, -3, 4, 3, dark]], f: [[1, 0, 1, 12, dark]]},
                legX: [C([-4.25, -0.1, -2.75], [4.5, 2, 5], {c: dark, n: 0.03, tp: [[0, 0, 5, 1, skin]]})]
            }),
            animations: bodyAnimations({
                // A mannequin learning to walk: already a human gait, but careful and a little too even.
                idle: livingIdle({length: 6, breaths: 2, glances: 1, breath: 0.1, chest: 0.5, nod: 0.5, look: 10, weight: 0.3, knee: 0.1, armBase: -2, armOut: 2, elbow: 5}),
                style: {stance: 0.56, hip: 11.5, armOut: 1, headRoll: 0.5},
                walk: {length: 1.05, stride: 6, lift: 1.7, bob: 0.55, lean: 1.5, roll: 1, twist: 4, pelvis: 1, sway: 0.3, arm: 24, lag: 0.02, elbow: [10, 14], elbowLag: 0.03},
                run: {length: 0.7, stance: 0.42, bobAt: 0.21, stride: 8, lift: 5, hip: 11, bob: 0.9, lean: 9, roll: 1, twist: 7, pelvis: 2, sway: 0.5, arm: 44, lag: 0.02, elbow: [60, 25], elbowLag: 0.03},
                sneak: {length: 1.4, stride: 3.5, lift: 1.5, hip: 10, bob: 0.25, lean: 18, roll: 1, twist: 3, arm: 8, elbow: [25, 12]},
                interact: INTERACT_NOD
            })
        };
    })();

    // 4. High-tech synthetic: a dark bodysuit with glowing circuit lines, a silver crop of hair and a light band for eyes.
    (function () {
        const skin = '#c7b8aa', shadow = '#a3948a', suit = '#20242c', plate = '#333945', cyan = '#3df2ff', hair = '#c4ccd6';
        const circuit = [[1, 1, 1, 5, cyan], [1, 6, 3, 1, cyan], [6, 2, 1, 6, cyan], [4, 8, 3, 1, cyan]];
        SPECS.hightech_synthetic_body = {
            res: 64, seed: 404,
            joints: {knee: 6, elbow: 17},
            bones: bodyBones({
                slim: true,
                head: {c: skin, n: 0.02,
                    f: [[0, 0, 8, 2, hair], [1, 3, 6, 1, cyan], [3, 5, 2, 1, shadow], [3, 6, 2, 1, shade(shadow, 0.8)], [0, 2, 1, 2, hair], [7, 2, 1, 2, hair]],
                    sd: [[0, 0, 8, 3, hair], [0, 3, 3, 2, hair], [5, 3, 1, 2, shadow]],
                    k: [[0, 0, 8, 6, hair], [0, 6, 8, 1, shade(hair, 0.8)]],
                    tp: [[0, 0, 8, 8, hair]], bt: [[0, 0, 8, 8, skin]]},
                headX: [
                    C([-4, 30, -4], [8, 2, 8], {c: hair, n: 0.07, edge: false, f: [[1, 0, 2, 1, shade(hair, 1.15)]]}, {inflate: 0.3})
                ],
                torso: {c: suit, n: 0.02,
                    f: [...circuit, [3, 2, 2, 2, cyan], [0, -2, 8, 1, plate]],
                    k: [...circuit, [3, 0, 2, 12, plate]],
                    sd: [[1, 2, 1, 7, cyan]]},
                torsoX: [
                    C([-3, 22, -3], [6, 2, 6], {c: plate, n: 0.03, f: [[0, 1, 6, 1, cyan]], edge: false}),
                    C([-4.25, 13, -2.25], [8.5, 1, 4.5], {c: plate, n: 0.02, f: [[3, 0, 2, 1, cyan]], edge: false})
                ],
                arm: {c: suit, n: 0.02,
                    all: [[0, 0, 4, 3, plate], [1, 3, 1, 6, cyan], [0, -3, 4, 1, cyan], [0, -2, 4, 2, skin]]},
                armX: [C([-7.5, 21.5, -2.5], [4, 3, 5], {c: plate, n: 0.03, sd: [[0, 1, 5, 1, cyan]]})],
                leg: {c: suit, n: 0.02,
                    all: [[1, 0, 1, 7, cyan], [0, -4, 4, 4, plate]], f: [[1, 7, 2, 1, cyan]]},
                legX: [C([-4.25, -0.1, -3], [4.5, 2, 5.5], {c: plate, n: 0.03, f: [[0, 1, 5, 1, cyan]]})]
            }),
            animations: bodyAnimations({
                // An athlete: collected and leaning into the movement, long steps, a real sprinter's run.
                idle: livingIdle({length: 6, breaths: 2, glances: 2, breath: 0.12, chest: 0.6, nod: 0.5, look: 12, weight: 0.5, knee: 0.15, armBase: -4, armOut: 3, elbow: 12}),
                style: {stance: 0.58, hip: 11.3, armOut: 1.5, headRoll: 0.6},
                walk: {length: 0.95, stride: 7, lift: 2.1, bob: 0.6, lean: 3.5, roll: 1.2, twist: 6, pelvis: 2, sway: 0.6, arm: 26, lag: 0.03, elbow: [14, 20], elbowLag: 0.05},
                run: {length: 0.6, stance: 0.38, bobAt: 0.19, stride: 9, lift: 6.5, shift: -1, hip: 10.8, bob: 1, lean: 14, roll: 1.2, twist: 10, pelvis: 3, sway: 0.7, arm: 52, lag: 0.02, elbow: [78, 22], elbowLag: 0.04},
                sneak: {length: 1.3, stride: 4, lift: 1.8, hip: 9.8, bob: 0.3, lean: 22, roll: 1.2, twist: 4, pelvis: 1, arm: 10, elbow: [35, 15], elbowLag: 0.04},
                interact: {length: 1, loop: 'once', ease: 'easeInOutSine', bones: {
                    right_arm: {r: {'0.000': [0, 0, 0], '0.300': [-75, -35, 0], '0.700': [-75, -35, 0], '1.000': [0, 0, 0]}},
                    torso: {r: {'0.000': [0, 0, 0], '0.300': [6, 0, 0], '0.700': [6, 0, 0], '1.000': [0, 0, 0]}}
                }}
            })
        };
    })();

    // 5. Premium synthetic: nearly human. A real face, dark hair, an elegant white jacket with gold trim.
    (function () {
        const skin = '#e3b799', shadow = '#c99b7e', hair = '#3e2a20', white = '#e9e7e2', gold = '#d6a83a', dark = '#2c2d36', eye = '#2f6fb0';
        SPECS.premium_synthetic_body = {
            res: 64, seed: 505,
            joints: {knee: 6, elbow: 17},
            bones: bodyBones({
                slim: true,
                head: {c: skin, n: 0.015, edge: false,
                    f: [[0, 0, 8, 2, hair], [0, 2, 1, 1, hair], [7, 2, 1, 1, hair], [2, 2, 1, 1, hair],
                        [1, 3, 2, 1, '#ffffff'], [5, 3, 2, 1, '#ffffff'], [2, 3, 1, 1, eye], [5, 3, 1, 1, eye],
                        [3, 4, 2, 1, shadow], [3, 6, 2, 1, '#b5655a'], [1, 2, 2, 1, shade(hair, 1.2)], [5, 2, 2, 1, shade(hair, 1.2)]],
                    sd: [[0, 0, 8, 3, hair]],
                    r: [[0, 3, 4, 3, hair], [4, 4, 1, 2, shadow]], l: [[4, 3, 4, 3, hair], [3, 4, 1, 2, shadow]],
                    k: [[0, 0, 8, 7, hair], [0, 7, 8, 1, shade(hair, 0.85)]],
                    tp: [[0, 0, 8, 8, hair]], bt: [[0, 0, 8, 8, shadow]]},
                headX: [
                    C([-4, 30, -4], [8, 2, 8], {c: hair, n: 0.05, edge: false, f: [[0, 0, 8, 1, shade(hair, 1.2)]],
                        k: [[1, 1, 2, 2, shade(hair, 1.2)]]}, {inflate: 0.25}),
                    C([-4, 24.5, 3], [8, 4, 1], {c: hair, n: 0.05, edge: false}, {inflate: 0.25})
                ],
                torso: {c: white, n: 0.015,
                    f: [[3, 0, 2, 3, dark], [3, 0, 1, 1, skin], [4, 0, 1, 1, skin], [3, 3, 2, 8, shade(white, 0.92)], [2, 0, 1, 11, gold], [5, 0, 1, 11, gold],
                        [0, -2, 8, 1, dark], [3, -2, 2, 1, gold], [6, 2, 1, 1, gold]],
                    k: [[3, 1, 2, 9, shade(white, 0.9)], [0, -2, 8, 1, dark]],
                    sd: [[0, -2, 4, 1, dark]]},
                torsoX: [
                    C([-3.25, 22.5, -2.5], [6.5, 1.5, 5], {c: white, n: 0.015, edge: false, f: [[0, 0, 7, 1, gold], [2, 0, 3, 2, skin]]}),
                    C([-4.25, 12, -2.25], [8.5, 2.5, 4.5], {c: white, n: 0.015, edge: false, f: [[3, 0, 3, 3, shade(white, 0.92)], [0, 2, 9, 1, gold]]})
                ],
                arm: {c: white, n: 0.015,
                    all: [[0, 0, 4, 1, gold], [0, -4, 4, 1, gold], [0, -3, 4, 3, skin]]},
                armX: [],
                leg: {c: dark, n: 0.02, all: [[0, -3, 4, 3, shade(dark, 0.7)], [0, 0, 4, 1, shade(dark, 1.2)]], f: [[2, 1, 1, 8, shade(dark, 1.3)]]},
                legX: [C([-4.25, -0.1, -3], [4.5, 2, 5.5], {c: '#1c1a1e', n: 0.02, f: [[0, 0, 5, 1, gold]]})]
            }),
            animations: bodyAnimations({
                // A person: relaxed, the weight goes from foot to foot, hips and shoulders turn against each other, arms trail.
                idle: livingIdle({length: 8, breaths: 3, glances: 2, breath: 0.14, chest: 0.7, nod: 0.6, look: 14, weight: 1.2, knee: 0.25, armBase: -2.5, armOut: 2.5, elbow: 8}),
                style: {stance: 0.6, hip: 11.4, armOut: 0.5, headRoll: 0.7},
                walk: {length: 1.05, stride: 6.5, lift: 2, bob: 0.7, lean: 1, roll: 1.8, twist: 7, pelvis: 3, sway: 0.9, arm: 30, lag: 0.05, elbow: [8, 22], elbowLag: 0.08},
                run: {length: 0.65, stance: 0.4, bobAt: 0.2, stride: 8.5, lift: 6, shift: -0.7, hip: 10.9, bob: 1.1, lean: 10, roll: 2, twist: 12, pelvis: 4, sway: 1.2, arm: 55, lag: 0.03, elbow: [72, 26], elbowLag: 0.05},
                sneak: {length: 1.3, stride: 4, lift: 1.8, hip: 9.8, bob: 0.3, lean: 24, roll: 1.5, twist: 5, pelvis: 2, sway: 0.5, arm: 10, lag: 0.05, elbow: [30, 18], elbowLag: 0.08},
                interact: {length: 1.2, loop: 'once', ease: 'easeInOutSine', bones: {
                    right_arm: {r: {'0.000': [0, 0, 0], '0.300': [-160, 0, 12], '0.500': [-160, 0, -12], '0.700': [-160, 0, 12], '0.900': [-160, 0, -4], '1.200': [0, 0, 0]}},
                    torso: {r: {'0.000': [0, 0, 0], '0.300': [0, 0, -3], '0.900': [0, 0, -3], '1.200': [0, 0, 0]}}
                }}
            })
        };
    })();

    // ------------------------------------------------------------------ power armors

    function armorBones(a) {
        return [
            {name: 'root', pivot: [0, 0, 0], cubes: []},
            ...limbs('leg', 'root', a.legPivot, a.leg),
            {name: 'torso', parent: 'root', pivot: [0, 16, 0], cubes: a.torso},
            {name: 'head', parent: 'torso', pivot: a.headPivot, cubes: a.head},
            ...limbs('arm', 'torso', a.armPivot, a.arm, a.armLeftUv),
            {name: 'right_hand', parent: 'right_arm', pivot: a.hand, cubes: []},
            {name: 'left_hand', parent: 'left_arm', pivot: [-a.hand[0], a.hand[1], a.hand[2]], cubes: []}
        ];
    }

    /** Uv areas of the three arm cubes that the first-person arm also draws; see ArmorArmRenderer. */
    // cap and guard (1.5.2): the shoulder cap and the forearm plate the first-person arm also draws, shared by both arms
    const ARM_UV = {shoulderR: [0, 100], armR: [40, 100], fistR: [70, 100], shoulderL: [0, 70], armL: [40, 70], fistL: [70, 70], plate: [110, 100],
        cap: [140, 100], guard: [190, 100]};
    const ARM_LEFT_UV = {0: ARM_UV.shoulderL, 1: ARM_UV.armL, 2: ARM_UV.fistL};

    /** A value on a closed curve: smooth between the [phase, value] points; phase 0..1 wraps around. */
    function curve(points, phase) {
        const t = ((phase % 1) + 1) % 1;
        for (let i = 0; i < points.length; i++) {
            const [a, va] = points[i];
            const [b, vb] = points[i + 1] || [points[0][0] + 1, points[0][1]];
            if (t >= a && t < b) {
                const k = (t - a) / (b - a);
                return va + (vb - va) * (1 - Math.cos(k * Math.PI)) / 2;
            }
        }
        return points[0][1];
    }

    /**
     * One flowing movement through the given moments, sampled often. An easing on each keyframe would stop the limb at
     * every keyframe; here it keeps its speed through them and only rests at the start and the end.
     */
    function flowing(length, bones) {
        const STEP = 0.025;
        const sample = points => {
            const times = Object.keys(points).map(parseFloat).sort((a, b) => a - b);
            const values = times.map(t => points[t.toFixed(3)]);
            const slope = (i, axis) => (i === 0 || i === times.length - 1) ? 0
                : (values[i + 1][axis] - values[i - 1][axis]) / (times[i + 1] - times[i - 1]);
            const out = {};
            const count = Math.round(length / STEP);
            for (let n = 0; n <= count; n++) {
                const t = n === count ? length : n * STEP;
                let i = 0;
                while (i < times.length - 2 && t > times[i + 1]) {
                    i++;
                }
                const h = times[i + 1] - times[i], k = (t - times[i]) / h;
                out[t.toFixed(3)] = [0, 1, 2].map(axis => {
                    const a = values[i][axis], b = values[i + 1][axis];
                    const value = (2 * k * k * k - 3 * k * k + 1) * a + (k * k * k - 2 * k * k + k) * h * slope(i, axis)
                        + (-2 * k * k * k + 3 * k * k) * b + (k * k * k - k * k) * h * slope(i + 1, axis);
                    return Math.round(value * 100) / 100;
                });
            }
            return out;
        };
        const out = {};
        for (const [bone, channels] of Object.entries(bones)) {
            out[bone] = {};
            for (const [channel, points] of Object.entries(channels)) {
                out[bone][channel] = sample(points);
            }
        }
        return {length, loop: 'once', bones: out};
    }

    /**
     * A walk with knees and elbows, sampled from curves. Phase 0: the right foot lands in front.
     * Thigh and upper arm: negative is forward. Shin: positive bends the knee back. Forearm: negative bends the elbow.
     */
    function gait(c) {
        const SAMPLES = 16;
        const thigh = [[0, -c.stride], [0.15, -c.stride * 0.75], [0.35, 0], [0.55, c.stride * 0.95], [0.72, c.stride * 0.15], [0.87, -c.stride * 0.85]];
        const shin = [[0, c.knee[0]], [0.12, c.knee[1]], [0.35, c.knee[0]], [0.55, c.knee[2]], [0.72, c.knee[3]], [0.9, c.knee[4]]];
        const channel = fn => {
            const out = {};
            for (let i = 0; i <= SAMPLES; i++) {
                const t = (i % SAMPLES) / SAMPLES;
                out[(c.length * i / SAMPLES).toFixed(3)] = fn(t).map(v => Math.round(v * 100) / 100);
            }
            return out;
        };
        const armAngle = t => c.arm * Math.cos(2 * Math.PI * (t - c.armLag));
        const roll = t => c.roll * Math.sin(2 * Math.PI * t);
        const twist = t => c.twist * Math.cos(2 * Math.PI * t);
        const splay = c.splay || 0;
        return {length: c.length, loop: 'loop', bones: {
            right_leg: {r: channel(t => [curve(thigh, t), 0, splay])},
            left_leg: {r: channel(t => [curve(thigh, t + 0.5), 0, -splay])},
            right_shin: {r: channel(t => [curve(shin, t), 0, 0])},
            left_shin: {r: channel(t => [curve(shin, t + 0.5), 0, 0])},
            right_arm: {r: channel(t => [armAngle(t), 0, c.armOut])},
            left_arm: {r: channel(t => [armAngle(t + 0.5), 0, -c.armOut])},
            // The elbow bends more when the arm swings forward.
            right_forearm: {r: channel(t => [-(c.elbow[0] + c.elbow[1] * (0.5 - armAngle(t) / (2 * c.arm))), 0, 0])},
            left_forearm: {r: channel(t => [-(c.elbow[0] + c.elbow[1] * (0.5 - armAngle(t + 0.5) / (2 * c.arm))), 0, 0])},
            torso: {
                // Lowest when both feet are on the ground, highest over the standing leg.
                p: channel(t => [0, -c.bob * (0.5 + 0.5 * Math.cos(4 * Math.PI * t)), 0]),
                r: channel(t => [c.lean, twist(t), roll(t)])
            },
            // The head keeps looking ahead.
            head: {r: channel(t => [-c.lean * 0.8, -twist(t) * 0.7, -roll(t) * 0.6])}
        }};
    }

    function armorAnimations(c) {
        return {
            'animation.power_armor.idle': idle(c.idle),
            'animation.power_armor.walk': gait(c.walk),
            'animation.power_armor.attack': c.attack,
            'animation.power_armor.shutdown': c.shutdown,
            'animation.power_armor.wrecked': c.wrecked
        };
    }

    const SLUMP = (lean, drop, armsDown, ease) => ({length: 1.5, loop: 'hold', ease, bones: {
        torso: {r: {'0.000': [0, 0, 0], '1.000': [lean, 0, 0], '1.500': [lean - 2, 0, 0]},
            p: {'0.000': [0, 0, 0], '1.000': [0, -drop, 0], '1.500': [0, -drop + 0.2, 0]}},
        head: {r: {'0.000': [0, 0, 0], '1.500': [lean + 4, 0, 0]}},
        right_arm: {r: {'0.000': [0, 0, 0], '1.000': [-armsDown, 0, 6], '1.500': [-armsDown + 2, 0, 6]}},
        left_arm: {r: {'0.000': [0, 0, 0], '1.000': [-armsDown, 0, -6], '1.500': [-armsDown + 2, 0, -6]}}
    }});

    const COLLAPSE = (x, y, z, drop) => ({length: 1, loop: 'hold', ease: 'easeOutBounce', bones: {
        torso: {r: {'0.000': [0, 0, 0], '1.000': [x, y, z]}, p: {'0.000': [0, 0, 0], '1.000': [0, -drop, 0]}},
        head: {r: {'0.000': [0, 0, 0], '1.000': [x + 4, -y * 2, z * -1.5]}},
        right_arm: {r: {'0.000': [0, 0, 0], '1.000': [-x, 8, 14]}},
        left_arm: {r: {'0.000': [0, 0, 0], '1.000': [-x * 0.6, -6, -22]}},
        right_leg: {r: {'0.000': [0, 0, 0], '1.000': [-10, 4, 4]}},
        left_leg: {r: {'0.000': [0, 0, 0], '1.000': [6, -4, -4]}}
    }});

    /**
     * The hatch of an armor that opens to let its pilot in and out (1.5.2): each moving part swings from shut to open with a
     * short unlatching jolt first, holds open, and swings back. open: {bone: [x, y, z] rotation when open}.
     */
    const CHEST_OPEN = 95, VISOR_OPEN = -105;
    function hatchAnimations(open) {
        const openBones = {}, closeBones = {};
        for (const [bone, v] of Object.entries(open)) {
            const part = f => v.map(a => Math.round(a * f * 100) / 100);
            openBones[bone] = {r: {'0.000': [0, 0, 0], '0.150': part(0.06), '0.300': part(0.1), '1.200': part(1)}};
            closeBones[bone] = {r: {'0.000': part(1), '0.850': part(0.04), '1.000': [0, 0, 0]}};
        }
        return {
            'animation.power_armor.open': {length: 1.2, loop: 'hold', ease: 'easeInOutSine', bones: openBones},
            'animation.power_armor.close': {length: 1.0, loop: 'once', ease: 'easeInOutSine', bones: closeBones}
        };
    }

    /**
     * Gears and valve wheels for the detailed armors (1.5.2), in the given colours (edge, light, dark, deep, amber). Both
     * stand a tenth off the centre given, so that their edges never meet the edges of the hub under them.
     */
    function detailKit({edge, light, dark, deep, amber}) {
        /**
         * A box standing out of a face: axis 0 (x) or 2 (z) is the way the face looks, face its plane, dir -1 or +1 the way
         * out; u (the other horizontal axis) and v (y) span it; a from aLo to aHi outward. turn: degrees about the axis.
         */
        const outBox = (axis, face, dir, uLo, uHi, vLo, vHi, aLo, aHi, paint, turn) => {
            const u = axis === 0 ? 2 : 0;
            const lo = [0, 0, 0], hi = [0, 0, 0];
            lo[u] = uLo; hi[u] = uHi; lo[1] = vLo; hi[1] = vHi;
            lo[axis] = Math.min(face + dir * aLo, face + dir * aHi); hi[axis] = Math.max(face + dir * aLo, face + dir * aHi);
            const size = [0, 1, 2].map(k => Math.round((hi[k] - lo[k]) * 1000) / 1000);
            if (!turn) return C(lo, size, paint);
            const rot = axis === 0 ? [turn, 0, 0] : [0, 0, turn];
            return C(lo, size, paint, {rot, pivot: [0, 1, 2].map(k => (lo[k] + hi[k]) / 2)});
        };
        /** A gear on a face: a toothed disc (a square and the same square turned 45 degrees) with an amber hub cap. */
        const gear = (axis, face, dir, cu0, cv0, s) => {
            // a tenth off the centre, so that its edges never meet the edges of the hub under it
            const cu = cu0 + 0.1, cv = cv0 + 0.1;
            const look = axis === 0 ? 'sd' : (dir < 0 ? 'f' : 'k');
            const disc = {c: edge, n: 0.04, edge: false, all: [[0, 0, s, 1, light]], [look]: [[0, 0, s, s, edge], [1, 1, s - 2, s - 2, dark],
                [Math.floor((s - 1) / 2), Math.floor((s - 1) / 2), s % 2 ? 1 : 2, s % 2 ? 1 : 2, deep]]};
            const teeth = {c: shade(edge, 0.85), n: 0.04, edge: false, all: [[0, 0, s, 1, shade(light, 0.9)]]};
            return [
                outBox(axis, face, dir, cu - s / 2, cu + s / 2, cv - s / 2, cv + s / 2, -0.25, 0.75, disc),
                outBox(axis, face, dir, cu - s / 2, cu + s / 2, cv - s / 2, cv + s / 2, -0.35, 0.65, teeth, 45),
                outBox(axis, face, dir, cu - 0.5, cu + 0.5, cv - 0.5, cv + 0.5, 0.5, 1.5, {c: amber, n: 0.04, edge: false, all: [[0, 0, 1, 1, shade(amber, 1.25)]]})
            ];
        };
        /** A cross-shaped valve wheel standing out of a hub of size s: two steel spokes and an amber cap. */
        const valve = (axis, face, dir, cu0, cv0, s) => {
            const cu = cu0 + 0.1, cv = cv0 + 0.1;
            const l = s + 1, spoke = {c: light, n: 0.03, all: [[0, 0, 1, 1, edge]], edge: false};
            return [
                outBox(axis, face, dir, cu - 0.5, cu + 0.5, cv - l / 2, cv + l / 2, -0.15, 0.85, spoke),
                outBox(axis, face, dir, cu - l / 2, cu + l / 2, cv - 0.5, cv + 0.5, -0.3, 0.7, spoke),
                outBox(axis, face, dir, cu - 1, cu + 1, cv - 1, cv + 1, 0.45, 1.45, {c: amber, n: 0.04, all: [[0, 0, 2, 1, shade(amber, 1.25)]], edge: false})
            ];
        };
        return {outBox, gear, valve};
    }

    /**
     * The hollow trunk of a suit the pilot stands in (1.5.2): a back wall, two side walls, and inside a padded back with two
     * harness straps, shoulder pads and a grip on each side wall. x: the outer half-width, y0 and h: bottom and height, z0:
     * the front, back: the inner face of the back wall. Seen when the chest plate is open; the pilot stands in it.
     */
    function hollowTrunk({x, y0, h, z0, back, colors: {dark, deep, edge, light, glow, pad}}) {
        const w = 2 * x;
        const padded = [[0, 0, w, h, pad], [1, 1, w - 2, 1, dark], [Math.floor(w / 2) - 1, h - 4, 2, 1, glow]];
        for (let i = 2; i < h - 2; i += 2) padded.push([2, i, w - 4, 1, shade(pad, 0.82)]);
        const side = C([-x - 0.3, y0 - 0.1, z0 - 0.3], [1, h, Math.round(back - z0 + 1)], {c: dark, n: 0.05, sd: [[0, 0, Math.round(back - z0 + 1), 1, edge],
            [1, 2, Math.round(back - z0 - 1), h - 4, pad], [2, Math.floor(h / 2), 2, 1, glow]]});
        const strap = C([-x + 3, y0 + 1.5, back - 0.6], [1, h - 3, 1], {c: '#3b3428', n: 0.06, edge: false, f: [[0, 0, 1, 1, light], [0, Math.floor(h / 2), 1, 1, light]]});
        const shoulderPad = C([-x + 2, y0 + h - 4.5, back - 0.45], [4, 2, 1], {c: shade(pad, 1.15), n: 0.05, f: [[0, 0, 4, 1, shade(pad, 1.35)]]});
        const grip = C([-x + 0.6, y0 + Math.floor(h / 2), z0 + 2], [1, 1, 3], {c: light, n: 0.03, edge: false, all: [[0, 0, 3, 1, edge]]});
        return [
            C([-x, y0, back], [w, h, 1], {c: dark, n: 0.05, f: padded, k: [[0, 0, w, 1, edge]], sd: [[0, 0, 1, 1, edge]]}),
            side, mirror(side),
            strap, mirror(strap),
            shoulderPad, mirror(shoulderPad),
            grip, mirror(grip)
        ];
    }

    // Combat (1.5.2, second design): a heavy front-opening suit after the owner's references. Every size is whole, so one
    // texture pixel is one model pixel; parts sink into each other instead of touching face to face, so nothing flickers
    // (checked: noCoplanarFaces). Plates stand out over a dark undersuit; the chest, knees, shoulders and helmet have
    // raised plates, hubs and grilles; the face is symmetric. The chest plate and the visor open (chest_door, visor).
    (function () {
        const plate = '#5d646b', light = '#a7afb5', edge = '#7f878e', dark = '#2a2e33', deep = '#16181b', olive = '#58623e',
            rust = '#6e4a30', amber = '#e0a020', lens = '#8ff4ff', glow = '#ff6a3a', tan = '#8d8371';
        const P = (o, s, paint, opts) => C(o, s, Object.assign({c: plate, n: 0.045}, paint), opts);
        const U = (o, s, paint, opts) => C(o, s, Object.assign({c: dark, n: 0.05}, paint), opts);
        const rivets = (w, h) => [[1, 1, 1, 1, light], [w - 2, 1, 1, 1, light], [1, h - 2, 1, 1, light], [w - 2, h - 2, 1, 1, light]];
        const lines = (w, rows) => rows.map(y => [0, y, w, 1, shade(plate, 0.72)]);
        /** A hub seen from its face: a dark disc, a light ring, a centre; s is the face size (square). */
        const hub = s => [[0, 0, s, s, deep], [1, 0, s - 2, 1, light], [1, s - 1, s - 2, 1, edge], [0, 1, 1, s - 2, light], [s - 1, 1, 1, s - 2, edge],
            [Math.floor((s - 1) / 2), Math.floor((s - 1) / 2), s % 2 ? 1 : 2, s % 2 ? 1 : 2, amber]];
        const grille = (x, y, w, h) => {
            const ops = [[x, y, w, h, deep]];
            for (let i = 0; i < h; i += 2) ops.push([x, y + i, w, 1, edge]);
            return ops;
        };
        const sideHub = U([0, 0, 0], [1, 4, 4], {sd: hub(4), edge: false});
        /**
         * A cross-shaped valve wheel standing out of a hub: two steel spokes and an amber cap. axis 0 (x) or 2 (z) is the way
         * the hub faces; face is the hub's outer plane, dir -1 or +1 the way out; cu, cv the hub's centre (u = the other
         * horizontal axis, v = y); s the hub's size. The spokes sink 0.15 and 0.3 into the hub and the cap into the spokes, so
         * no two faces meet in one plane.
         */
        const valve = (axis, face, dir, cu, cv, s) => {
            const u = axis === 0 ? 2 : 0;
            const length = s + 1;
            const box = (uLo, uHi, vLo, vHi, aLo, aHi, paint) => {
                const lo = [0, 0, 0], hi = [0, 0, 0];
                lo[u] = uLo; hi[u] = uHi; lo[1] = vLo; hi[1] = vHi;
                lo[axis] = Math.min(face + dir * aLo, face + dir * aHi); hi[axis] = Math.max(face + dir * aLo, face + dir * aHi);
                return C(lo, [0, 1, 2].map(k => Math.round((hi[k] - lo[k]) * 1000) / 1000), paint);
            };
            const spoke = {c: light, n: 0.03, all: [[0, 0, 1, 1, edge]], edge: false};
            return [
                box(cu - 0.5, cu + 0.5, cv - length / 2, cv + length / 2, -0.15, 0.85, spoke),
                box(cu - length / 2, cu + length / 2, cv - 0.5, cv + 0.5, -0.3, 0.7, spoke),
                box(cu - 1, cu + 1, cv - 1, cv + 1, 0.45, 1.45, {c: amber, n: 0.04, all: [[0, 0, 2, 1, shade(amber, 1.25)]], tp: [[0, 0, 2, 1, shade(amber, 1.25)]], edge: false})
            ];
        };
        const at = (cube, o) => Object.assign({}, cube, {o});

        // ---------------------------------------------------------------- the legs (right; the left is mirrored)
        const leg = [
            U([-6.5, 2.5, -2.5], [5, 13, 5], {all: [[0, 4, 5, 1, deep], [0, 9, 5, 1, deep]]}),
            P([-7, 9.5, -3], [6, 5, 6], {f: [[0, 0, 6, 1, light], ...lines(6, [2]), [0, 4, 6, 1, dark]], sd: [[0, 0, 6, 1, light], [1, 2, 4, 1, dark]],
                k: [[0, 0, 6, 1, light], [2, 1, 2, 3, dark]]}),
            P([-6.5, 10.3, -3.8], [5, 4, 1], {f: [[0, 0, 5, 1, light], [1, 1, 3, 2, shade(plate, 0.85)], [2, 3, 1, 1, rust]]}),
            C([-7.6, 10, -2], [1, 4, 4], {c: olive, n: 0.05, sd: [[1, 1, 2, 2, shade(olive, 0.8)], [0, 0, 4, 1, shade(olive, 1.25)]]}),
            P([-7.5, 6, -4], [7, 4, 2], {f: [[0, 0, 7, 1, light], [1, 1, 5, 2, shade(plate, 0.82)], [0, 3, 7, 1, dark]], tp: [[0, 0, 7, 1, light]]}),
            U([-5, 7, -4.6], [2, 2, 1], {f: [[0, 0, 2, 2, deep], [0, 0, 1, 1, light]], edge: false}),
            at(sideHub, [-8.1, 6.5, -1.5]),
            ...valve(0, -8.1, -1, 0.5, 8.4, 4),
            C([-5, 4, 2.3], [2, 6, 1], {c: light, n: 0.04, k: [[0, 0, 1, 6, edge]], edge: false}),
            P([-7, 2.2, -3], [6, 4, 6], {f: [[0, 0, 6, 1, light], [0, 3, 6, 1, dark]], sd: [[0, 0, 6, 1, light], [2, 1, 2, 2, dark]], k: [[0, 0, 6, 1, light]]}),
            P([-6.5, 2.5, -3.8], [5, 3, 1], {f: [[0, 0, 5, 1, light], ...hazard(0, 2, 5, 1, amber, dark, 1)]}),
            U([-7.5, 0, -5], [7, 2, 8], {tp: [[1, 1, 5, 6, shade(dark, 1.3)]], f: [[0, 0, 7, 1, edge]], sd: [[0, 0, 8, 1, edge], [2, 1, 1, 1, light], [5, 1, 1, 1, light]]}),
            P([-7, 0.5, -6], [6, 2, 2], {f: [[0, 0, 6, 1, light], [1, 1, 1, 1, dark], [4, 1, 1, 1, dark]], tp: [[0, 0, 6, 1, light]]}),
            P([-6.5, 0.4, 2], [5, 2, 2], {k: [[0, 0, 5, 1, light]]}),
            at(U([0, 0, 0], [1, 2, 2], {sd: [[0, 0, 2, 2, deep], [0, 0, 1, 1, light]], edge: false}), [-8.1, 0.5, -1]),
            U([-6, 14.8, -2], [4, 2, 4], {sd: [[0, 0, 4, 1, edge]]}),
            P([-4.5, 10.6, -4.3], [1, 3, 1], {f: [[0, 0, 1, 1, light]], edge: false}),
            P([-7.4, 13.9, -3.4], [7, 1, 7], {all: [[0, 0, 7, 1, light]], tp: [[0, 0, 7, 1, light]]}),
            U([-7.5, 3.4, -3.5], [7, 1, 7], {all: [[0, 0, 7, 1, edge]]}),
            P([-6, 2.3, -5.9], [1, 1, 2], {tp: [[0, 0, 1, 2, light]], edge: false}),
            P([-3, 2.3, -5.9], [1, 1, 2], {tp: [[0, 0, 1, 2, light]], edge: false})
        ];

        // ---------------------------------------------------------------- the torso
        const torso = [
            // the hollow trunk the pilot stands in, seen when the chest plate is open (1.5.2)
            ...hollowTrunk({x: 8, y0: 18, h: 15, z0: -4, back: 4, colors: {dark, deep, edge, light, glow, pad: '#2f3329'}}),
            P([-7, 15, -3.5], [14, 4, 7], {f: [...grille(1, 1, 12, 2)], k: [...grille(1, 1, 12, 2)], sd: [[0, 0, 7, 1, light]]}),
            P([-5, 15.5, -4.3], [10, 3, 1], {f: [[0, 0, 10, 1, light], [4, 1, 2, 1, amber], [1, 2, 8, 1, dark]]}),
            U([-6, 18.7, -4.6], [12, 1, 1], {f: [[0, 0, 12, 1, edge]], edge: false}),
            U([-6, 19.9, -4.6], [12, 1, 1], {f: [[0, 0, 12, 1, edge]], edge: false}),
            // the shoulder yoke
            P([-10, 32.5, -4.7], [20, 2, 10], {tp: [[1, 1, 18, 1, light], [1, 8, 18, 1, dark], [9, 2, 2, 6, dark]], f: [[0, 0, 20, 1, light]], k: [[0, 0, 20, 1, light]]}),
            // the power pack: a housing with a recessed grille, a core port, two exhaust canisters, two hoses
            P([-7, 20, 4.5], [14, 11, 5], {k: [[0, 0, 14, 1, light], ...grille(4, 6, 6, 4), [1, 1, 2, 9, dark], [11, 1, 2, 9, dark], ...rivets(14, 11)],
                sd: [[0, 0, 5, 1, light], [1, 2, 3, 6, olive]], tp: [[1, 1, 12, 3, dark]]}),
            U([-1.5, 23, 9.2], [3, 3, 1], {k: hub(3), edge: false}),
            ...valve(2, 10.2, 1, 0, 24.5, 3),
            C([-6.5, 21.8, 8.8], [3, 9, 3], {c: tan, n: 0.07, all: [[0, 1, 3, 1, dark], [0, 4, 3, 1, rust], [0, 7, 3, 1, dark]], tp: [[1, 1, 1, 1, deep]]}),
            mirror(C([-6.5, 21.8, 8.8], [3, 9, 3], {c: tan, n: 0.07, all: [[0, 1, 3, 1, dark], [0, 4, 3, 1, rust], [0, 7, 3, 1, dark]], tp: [[1, 1, 1, 1, deep]]})),
            C([-5.5, 31.3, 5.5], [2, 2, 4], {c: rust, n: 0.08, edge: false, all: [[0, 1, 4, 1, shade(rust, 0.7)]]}),
            mirror(C([-5.5, 31.3, 5.5], [2, 2, 4], {c: rust, n: 0.08, edge: false, all: [[0, 1, 4, 1, shade(rust, 0.7)]]})),
            // side armour plates and cooling fins on the pack
            P([-8.6, 19, -3.2], [1, 6, 7], {sd: [[0, 0, 7, 1, light], [1, 2, 5, 1, dark], [1, 4, 5, 1, dark]]}),
            mirror(P([-8.6, 19, -3.2], [1, 6, 7], {sd: [[0, 0, 7, 1, light], [1, 2, 5, 1, dark], [1, 4, 5, 1, dark]]})),
            P([-2.5, 30.8, 5.2], [1, 1, 4], {tp: [[0, 0, 1, 4, light]], edge: false}),
            P([-0.5, 30.8, 5.2], [1, 1, 4], {tp: [[0, 0, 1, 4, light]], edge: false}),
            P([1.5, 30.8, 5.2], [1, 1, 4], {tp: [[0, 0, 1, 4, light]], edge: false}),
            // a hub on each side, under the shoulders
            at(sideHub, [-8.6, 26, -1.5]),
            mirror(at(sideHub, [-8.6, 26, -1.5]))
        ];

        // ---------------------------------------------------------------- the chest plate (opens forward and down)
        const chestPanel = P([-8, 21.5, -6.6], [6, 5, 1], {f: [[0, 0, 6, 1, light], ...lines(6, [2, 4]), [1, 1, 1, 1, light]]});
        const chestHub = U([-9.5, 28, -7.6], [3, 3, 1], {f: hub(3), edge: false});
        const door = [
            P([-9, 21, -6.2], [18, 12, 2], {f: [[0, 0, 18, 1, light], ...rivets(18, 12), [0, 11, 18, 1, dark]],
                k: [[0, 0, 18, 12, deep], [2, 2, 3, 8, dark], [13, 2, 3, 8, dark], [8, 3, 2, 2, glow]], sd: [[0, 0, 2, 1, light]], tp: [[0, 0, 18, 1, light]]}),
            P([-8, 27, -7], [16, 5, 1], {f: [[0, 0, 16, 1, light], [1, 1, 14, 1, edge], [3, 3, 3, 1, dark], [10, 3, 3, 1, dark], [7, 2, 2, 2, dark]],
                tp: [[0, 0, 16, 1, light]], sd: [[0, 0, 1, 5, light]]}),
            P([-1, 21.5, -7], [2, 5, 1], {f: [[0, 0, 2, 1, light], [0, 2, 2, 1, dark], [0, 4, 2, 1, dark]]}),
            chestPanel, mirror(chestPanel),
            chestHub, mirror(chestHub),
            ...valve(2, -7.6, -1, -8, 29.5, 3),
            ...valve(2, -7.6, -1, -8, 29.5, 3).map(c => mirror(c)),
            P([-9.4, 21.4, -6.9], [1, 11, 1], {f: [[0, 0, 1, 11, edge], [0, 0, 1, 1, light]], edge: false}),
            mirror(P([-9.4, 21.4, -6.9], [1, 11, 1], {f: [[0, 0, 1, 11, edge], [0, 0, 1, 1, light]], edge: false})),
            P([-7, 28.5, -7.4], [5, 1, 1], {f: [[0, 0, 5, 1, light]], edge: false}),
            mirror(P([-7, 28.5, -7.4], [5, 1, 1], {f: [[0, 0, 5, 1, light]], edge: false})),
            U([-7, 32.9, -5.9], [14, 2, 2], {f: [[0, 0, 14, 1, edge]], tp: [[1, 0, 12, 1, light]]})
        ];

        // ---------------------------------------------------------------- the helmet and its visor (lifts)
        const head = [
            // the helmet is hollow (1.5.2): the pilot's head is in it, seen when the visor lifts
            P([-5, 34.8, 4.1], [10, 8, 1], {f: [[0, 0, 10, 8, '#2f3329'], [1, 1, 8, 1, dark], [2, 3, 6, 1, shade('#2f3329', 0.82)], [2, 5, 6, 1, shade('#2f3329', 0.82)]],
                k: [[0, 0, 10, 1, light], ...grille(2, 2, 6, 4), [0, 7, 10, 1, dark]]}),
            P([-5.1, 34.7, -5.3], [1, 8, 10], {sd: [[0, 0, 10, 1, light], ...grille(6, 2, 3, 4), [0, 7, 10, 1, dark]]}),
            mirror(P([-5.1, 34.7, -5.3], [1, 8, 10], {sd: [[0, 0, 10, 1, light], ...grille(6, 2, 3, 4), [0, 7, 10, 1, dark]]})),
            P([-4.4, 42, -5.1], [9, 1, 10], {tp: [[4, 0, 1, 10, olive], [0, 0, 9, 1, light]], bt: [[0, 0, 9, 10, '#2f3329']], all: [[0, 0, 9, 1, light]]}),
            C([-1, 42.5, -4.2], [2, 1, 9], {c: olive, n: 0.05, tp: [[0, 0, 2, 1, shade(olive, 1.3)]]}),
            at(sideHub, [-5.6, 36, -2]),
            mirror(at(sideHub, [-5.6, 36, -2])),
            ...valve(0, -5.6, -1, 0, 38, 4),
            ...valve(0, -5.6, -1, 0, 38, 4).map(c => mirror(c)),
            C([3.5, 42.6, 2], [1, 3, 1], {c: light, n: 0.03, tp: [[0, 0, 1, 1, '#ff3b2f']], edge: false}),
            U([-4, 33.6, -3.8], [8, 1, 8], {}),
            P([-4, 42.4, -4], [8, 1, 8], {tp: [[0, 0, 8, 1, light], [3, 1, 2, 6, shade(plate, 0.85)]], all: [[0, 0, 8, 1, light]]}),
            P([-5.4, 35.2, -4.6], [1, 4, 6], {sd: [[0, 0, 6, 1, light], [1, 2, 4, 1, dark]]}),
            mirror(P([-5.4, 35.2, -4.6], [1, 4, 6], {sd: [[0, 0, 6, 1, light], [1, 2, 4, 1, dark]]})),
            P([-4, 35.5, 4.6], [8, 5, 1], {k: [[0, 0, 8, 1, light], ...grille(1, 1, 6, 3)]})
        ];
        const sideFilter = [
            C([-5.6, 34.3, -8.2], [2, 2, 3], {c: olive, n: 0.05, all: [[0, 0, 3, 1, shade(olive, 1.25)]], f: [[0, 0, 2, 2, shade(olive, 0.75)], [0, 0, 1, 1, shade(olive, 1.3)]]},
                {rot: [10, -28, 0], pivot: [-4, 35.3, -6.6]}),
            C([-5.4, 34.5, -8.6], [2, 2, 1], {c: light, n: 0.03, f: [[0, 0, 2, 2, edge], [0, 0, 1, 1, light]], edge: false},
                {rot: [10, -28, 0], pivot: [-4, 35.3, -6.6]}),
            C([-4.9, 35.6, -6.4], [1, 1, 3], {c: rust, n: 0.08, all: [[0, 0, 3, 1, shade(rust, 0.7)]], edge: false}, {rot: [0, -12, 0], pivot: [-4.4, 36.1, -5]})
        ];
        const eye = C([-3.5, 38.5, -6.5], [2, 1, 1], {c: lens, n: 0.02, edge: false, f: [[0, 0, 2, 1, lens]]});
        const visor = [
            P([-4.5, 35, -6.2], [9, 7, 1], {f: [[0, 0, 9, 1, light], [1, 2, 3, 2, deep], [5, 2, 3, 2, deep], [4, 1, 1, 3, edge], [0, 6, 9, 1, dark]],
                k: [[0, 0, 9, 7, deep]]}),
            eye, mirror(eye),
            P([-5, 40.5, -7.4], [10, 1, 2], {f: [[0, 0, 10, 1, light]], tp: [[0, 0, 10, 1, light]], edge: false}),
            // the mask: a base over mouth and chin, a snout with a grille, a round filter of two crossed blocks and a cap
            U([-3, 34.9, -6.9], [6, 3, 1], {f: [[0, 0, 6, 1, edge], [0, 2, 6, 1, deep]], tp: [[0, 0, 6, 1, edge]]}),
            P([-2.5, 35.2, -7.8], [5, 2, 1], {f: [[0, 0, 5, 1, light], [0, 1, 5, 1, deep], [1, 1, 1, 1, edge], [3, 1, 1, 1, edge]], tp: [[0, 0, 5, 1, light]]}),
            U([-1.5, 34.4, -9.3], [3, 3, 2], {all: [[0, 0, 3, 1, edge]], f: [[0, 0, 3, 3, dark], [1, 1, 1, 1, deep]]}),
            P([-2, 34.9, -9.1], [4, 2, 2], {all: [[0, 0, 4, 1, light]], f: [[0, 0, 4, 2, plate], [0, 0, 4, 1, light]]}),
            C([-1, 35.3, -9.8], [2, 2, 1], {c: amber, n: 0.04, f: [[0, 0, 2, 2, amber], [0, 0, 1, 1, shade(amber, 1.3)]], edge: false}),
            ...sideFilter, ...sideFilter.map(c => mirror(c))
        ];

        // ---------------------------------------------------------------- the arms (right; the left is mirrored)
        const arm = [
            P([-16.5, 28, -5.5], [8, 7, 11], {f: [[0, 0, 8, 1, light], ...hazard(0, 6, 8, 1, amber, dark, 1)], k: [[0, 0, 8, 1, light]],
                sd: [[0, 0, 11, 1, light], [1, 2, 9, 1, edge], [1, 5, 9, 1, dark], ...rivets(11, 7)], tp: [[1, 1, 6, 9, edge]]}, {uv: ARM_UV.shoulderR}),
            U([-14, 12, -3], [5, 17, 6], {all: [[0, 4, 6, 1, deep], [0, 8, 6, 1, deep], [0, 13, 6, 1, deep]]}, {uv: ARM_UV.armR}),
            U([-14.5, 7.5, -3.5], [6, 5, 7], {f: [[0, 0, 6, 1, edge], [1, 2, 1, 2, edge], [3, 2, 1, 2, edge], [5, 2, 1, 2, edge]], all: [[0, 0, 6, 1, edge]]}, {uv: ARM_UV.fistR}),
            P([-17, 34.6, -6], [9, 2, 12], {tp: [[1, 1, 7, 10, edge], [4, 1, 1, 10, dark]], sd: [[0, 0, 12, 1, light]], f: [[0, 0, 9, 1, light]], k: [[0, 0, 9, 1, light]]}, {uv: ARM_UV.cap}),
            P([-15.2, 12.8, -4], [7, 7, 8], {f: [[0, 0, 7, 1, light], [3, 1, 1, 5, dark], [1, 5, 2, 1, rust]], sd: [[0, 0, 8, 1, light], [1, 2, 6, 1, dark], [1, 4, 6, 1, dark]],
                bt: [[1, 1, 5, 6, dark]], k: [[0, 0, 7, 1, light]]}, {uv: ARM_UV.guard}),
            U([-14.5, 19.5, -3.5], [6, 2, 7], {all: [[0, 0, 6, 1, edge]]}),
            C([-14.6, 22, -2.5], [1, 5, 5], {c: olive, n: 0.05, sd: [[1, 1, 3, 3, shade(olive, 0.8)], [0, 0, 5, 1, shade(olive, 1.25)]]}),
            U([-14.5, 29.5, -6.2], [4, 4, 1], {f: hub(4), edge: false}),
            ...valve(2, -6.2, -1, -12.5, 31.5, 4),
            at(sideHub, [-17.2, 29.5, -2]),
            ...valve(0, -17.2, -1, 0, 31.5, 4),
            P([-14, 8, -4.3], [5, 2, 1], {f: [[0, 0, 5, 1, light], [1, 1, 1, 1, dark], [3, 1, 1, 1, dark]]}),
            C([-12.5, 13.5, 3.6], [2, 6, 1], {c: light, n: 0.04, k: [[0, 0, 1, 6, edge]], edge: false}),
            P([-16.8, 32.5, -6.4], [8, 2, 1], {f: [[0, 0, 8, 1, light], [0, 1, 8, 1, dark]]}),
            P([-13, 36.4, -5], [1, 1, 10], {tp: [[0, 0, 1, 10, light]], edge: false}),
            U([-15.6, 15, -4.5], [8, 1, 9], {all: [[0, 0, 8, 1, edge]]}),
            U([-15.6, 16.8, -4.5], [8, 1, 9], {all: [[0, 0, 8, 1, edge]]})
        ];

        SPECS.power_armor = {
            res: 256, seed: 606, wrecked: true, noCoplanarFaces: true, cutMainOnly: true,
            joints: {knee: 8, elbow: 20},
            armTable: 'combat',
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                ...limbs('leg', 'root', [-4, 16, 0], leg),
                {name: 'torso', parent: 'root', pivot: [0, 16, 0], cubes: torso},
                {name: 'chest_door', parent: 'torso', pivot: [0, 21, -6.2], cubes: door},
                {name: 'head', parent: 'torso', pivot: [0, 34, 0], cubes: head},
                {name: 'visor', parent: 'head', pivot: [0, 42, -6.2], cubes: visor},
                ...limbs('arm', 'torso', [-11, 31, 0], arm, ARM_LEFT_UV),
                {name: 'right_hand', parent: 'right_arm', pivot: [-11.5, 11, 0], cubes: []},
                {name: 'left_hand', parent: 'left_arm', pivot: [11.5, 11, 0], cubes: []}
            ],
            animations: Object.assign(armorAnimations({
                idle: {length: 4, bob: -0.5, arm: -3, armZ: 2},
                // A heavy, even march: short knee lift, arms held low, a solid drop on every step.
                walk: {length: 0.95, stride: 24, knee: [4, 14, 14, 58, 20], arm: 15, armLag: 0.04, armOut: 3, elbow: [12, 16], bob: 1.0, roll: 1.8, lean: 4, twist: 5},
                // A right cross: the shoulder winds back, the whole body turns into the punch, the left arm covers.
                attack: {length: 0.6, loop: 'once', ease: 'easeInOutSine', bones: {
                    right_arm: {r: {'0.000': [0, 0, 0], '0.130': [25, 0, 12], '0.250': [-95, -8, -4], '0.340': [-88, -6, -4], '0.600': [0, 0, 0]}},
                    right_forearm: {r: {'0.000': [0, 0, 0], '0.130': [-105, 0, 0], '0.250': [-4, 0, 0], '0.340': [-16, 0, 0], '0.600': [0, 0, 0]}},
                    left_arm: {r: {'0.000': [0, 0, 0], '0.130': [-48, 0, 10], '0.250': [12, 0, -6], '0.600': [0, 0, 0]}},
                    left_forearm: {r: {'0.000': [0, 0, 0], '0.130': [-95, 0, 0], '0.250': [-60, 0, 0], '0.600': [0, 0, 0]}},
                    torso: {r: {'0.000': [0, 0, 0], '0.130': [-3, 20, 0], '0.250': [9, -22, 0], '0.340': [7, -18, 0], '0.600': [0, 0, 0]},
                        p: {'0.000': [0, 0, 0], '0.250': [0, -0.8, -1], '0.600': [0, 0, 0]}},
                    head: {r: {'0.000': [0, 0, 0], '0.130': [2, -14, 0], '0.250': [-4, 16, 0], '0.600': [0, 0, 0]}}
                }},
                shutdown: SLUMP(22, 2, 20),
                wrecked: COLLAPSE(32, 8, -6, 3)
            }), hatchAnimations({chest_door: [CHEST_OPEN, 0, 0], visor: [VISOR_OPEN, 0, 0]}))
        };
    })();

    // Mobile (1.5.2, second design): a fast scout on raptor legs. Each leg has three bones: a thick thigh, a long shin that
    // runs back from a forward knee, and a foot with two walking toes, a raised sickle claw and a heel spur. The body is carried
    // leaning forward and balanced by a tail of two bones; the long helmet ends in a muzzle. The chest plate and the muzzle
    // open for the pilot (chest_door, visor). Graphite and olive plates over a dark undersuit, small amber and red marks.
    // Whole sizes, and parts sink into each other instead of touching face to face (noCoplanarFaces). The legs walk by
    // inverse kinematics: the toes stay on the ground while the body moves over them.
    (function () {
        const plate = '#4d5249', light = '#868c7f', edge = '#676d62', dark = '#232628', deep = '#131516', olive = '#525836',
            tan = '#77705c', amber = '#bf8420', red = '#c4391f', claw = '#34383a', steel = '#979d98';
        const P = (o, s, paint, opts) => C(o, s, Object.assign({c: plate, n: 0.045}, paint), opts);
        const U = (o, s, paint, opts) => C(o, s, Object.assign({c: dark, n: 0.05}, paint), opts);
        const O = (o, s, paint, opts) => C(o, s, Object.assign({c: olive, n: 0.05}, paint), opts);
        const hub = s => [[0, 0, s, s, deep], [1, 0, s - 2, 1, light], [1, s - 1, s - 2, 1, edge], [0, 1, 1, s - 2, light], [s - 1, 1, 1, s - 2, edge],
            [Math.floor((s - 1) / 2), Math.floor((s - 1) / 2), s % 2 ? 1 : 2, s % 2 ? 1 : 2, amber]];
        const grille = (x, y, w, h) => {
            const ops = [[x, y, w, h, deep]];
            for (let i = 0; i < h; i += 2) ops.push([x, y + i, w, 1, edge]);
            return ops;
        };
        const DEG = 180 / Math.PI;
        /**
         * A part along a bone segment seen from the side, from p (the upper end) to q, as [y, z] points: x0 and w across, d
         * deep, a whole length (plus extra). Tilted about x so that it lies along the segment; shift moves it off the line,
         * positive toward the back of the segment.
         */
        const seg = (x0, w, d, p, q, paint, extra, shift) => {
            const dy = q[0] - p[0], dz = q[1] - p[1], l = Math.hypot(dy, dz);
            const n = shift ? [dz / l * shift, -dy / l * shift] : [0, 0];
            const length = Math.round(l) + (extra || 0);
            const my = (p[0] + q[0]) / 2 + n[0], mz = (p[1] + q[1]) / 2 + n[1];
            const tilt = Math.round(Math.atan2(p[1] - q[1], p[0] - q[0]) * DEG * 10) / 10;
            return C([x0, my - length / 2, mz - d / 2], [w, length, d], paint, {rot: [tilt, 0, 0], pivot: [x0 + w / 2, my, mz]});
        };

        const {gear, valve} = detailKit({edge, light, dark, deep, amber});

        // the joints of the right leg in the side view, [y, z]
        const HIP = [18, 0], KNEE = [12.5, -3.5], ANKLE = [6.5, 3], BALL = [1, 0];

        // ---------------------------------------------------------------- the legs (right; the left is mirrored)
        const thigh = [
            seg(-6.9, 5, 5, HIP, KNEE, {c: plate, n: 0.045, f: [[0, 0, 5, 1, light], [1, 2, 3, 4, shade(plate, 0.85)], [0, 8, 5, 1, dark]],
                sd: [[0, 0, 5, 1, light], [1, 3, 3, 1, dark], [1, 5, 3, 1, dark]], k: [[0, 0, 5, 1, light], [1, 2, 3, 5, dark]]}, 2),
            seg(-7.8, 1, 6, [19, 0.5], [13, -3], {c: olive, n: 0.05, sd: [[0, 0, 6, 1, shade(olive, 1.25)], [1, 2, 4, 3, shade(olive, 0.82)], [2, 3, 2, 1, tan]]}),
            U([-7.4, 16, -2.5], [6, 4, 5], {sd: [[0, 0, 5, 1, edge]], f: [[0, 0, 6, 1, edge]]}),
            ...gear(0, -7.8, -1, 0, 18, 4),
            seg(-4.8, 1, 1, [17, -2], [12.5, -4.8], {c: light, n: 0.03, all: [[0, 0, 1, 1, edge]], edge: false}, 0, -2.4)
        ];
        const shin = [
            U([-6.6, 10.5, -5.5], [4, 4, 4], {sd: hub(4), f: [[0, 0, 4, 1, edge]]}),
            ...valve(0, -6.6, -1, -3.5, 12.5, 4),
            P([-6, 10.8, -6.3], [3, 3, 1], {f: [[0, 0, 3, 1, light], [1, 1, 1, 1, amber]], edge: false}),
            seg(-5.9, 3, 3, KNEE, ANKLE, {c: dark, n: 0.05, all: [[0, 3, 3, 1, deep], [0, 7, 3, 1, deep]]}, 1),
            seg(-6.5, 4, 2, [11.5, -2.5], [7.5, 1.8], {c: plate, n: 0.045, k: [[0, 0, 4, 1, light], [1, 2, 2, 3, shade(plate, 0.82)]],
                f: [[0, 0, 4, 1, light]], sd: [[0, 0, 2, 1, light]]}, 0, 1.8),
            seg(-5, 1, 1, KNEE, ANKLE, {c: steel, n: 0.03, all: [[0, 0, 1, 1, edge]], edge: false}, -2, -1.9)
        ];
        const toeTip = (x, z) => C([x + 0.15, 0.4, z - 0.9], [1, 2, 1], {c: claw, n: 0.03, all: [[0, 1, 1, 1, steel]], edge: false},
            {rot: [32, 0, 0], pivot: [x + 0.65, 1.6, z - 0.4]});
        const foot = [
            U([-6.2, 5, 1.5], [3, 3, 3], {sd: hub(3), edge: false}),
            ...gear(0, -6.2, -1, 3, 6.5, 3),
            seg(-6, 3, 3, ANKLE, BALL, {c: plate, n: 0.045, f: [[0, 0, 3, 1, light], [1, 2, 1, 3, shade(plate, 0.8)]], sd: [[0, 0, 3, 1, light]]}, 1),
            seg(-5.5, 2, 1, ANKLE, BALL, {c: olive, n: 0.05, f: [[0, 0, 2, 1, shade(olive, 1.25)]]}, -1, -1.8),
            U([-6.5, 0, -1.5], [4, 2, 3], {tp: [[1, 1, 2, 1, edge]], sd: [[0, 0, 3, 1, edge]]}),
            P([-6.3, 0.3, -5.3], [1, 2, 4], {tp: [[0, 0, 1, 1, light]], all: [[0, 0, 4, 1, light]]}),
            P([-5, 0.3, -6.3], [1, 2, 5], {tp: [[0, 0, 1, 1, light]], all: [[0, 0, 5, 1, light]]}),
            toeTip(-6.3, -5.3), toeTip(-5, -6.3),
            // the raised inner toe with the sickle claw
            P([-3.7, 1.3, -3.3], [1, 2, 2], {all: [[0, 0, 2, 1, light]]}),
            C([-3.55, 2.9, -3.7], [1, 4, 1], {c: claw, n: 0.03, all: [[0, 0, 1, 1, steel]], edge: false}, {rot: [-38, 0, 0], pivot: [-3.05, 3, -2.9]}),
            U([-5.1, 0.5, 1.3], [2, 2, 2], {k: [[0, 0, 2, 1, edge]]})
        ];
        const legChain = [['leg', 'root', [HIP[0], HIP[1]], thigh], ['shin', 'leg', KNEE, shin], ['foot', 'shin', ANKLE, foot]];
        const legBones = [];
        for (const [name, parent, [y, z], cubes] of legChain) {
            legBones.push({name: 'right_' + name, parent: parent === 'root' ? 'root' : 'right_' + parent, pivot: [-4.5, y, z], cubes});
            legBones.push({name: 'left_' + name, parent: parent === 'root' ? 'root' : 'left_' + parent, pivot: [4.5, y, z], cubes: cubes.map(c => mirror(c))});
        }

        // ---------------------------------------------------------------- the torso and the chest plate
        const sidePlate = P([-7.8, 22, -3], [1, 8, 7], {sd: [[0, 0, 7, 1, light], [1, 2, 5, 1, dark], [1, 4, 5, 1, dark], [1, 6, 5, 1, dark]]});
        const skirt = P([-7.2, 16.3, -3.4], [1, 4, 7], {sd: [[0, 0, 7, 1, light], [1, 2, 5, 1, shade(plate, 0.8)]]});
        const torso = [
            U([-6, 15.8, -3.5], [12, 5, 8], {f: [[0, 0, 12, 1, edge], [4, 1, 4, 3, deep]], sd: [[0, 0, 8, 1, edge]], k: [[0, 0, 12, 1, edge]]}),
            // the hollow trunk the pilot stands in, seen when the chest plate is open (1.5.2), with a roof under the collar
            ...hollowTrunk({x: 7, y0: 20.5, h: 11, z0: -4, back: 4.2, colors: {dark, deep, edge, light, glow: red, pad: '#2c2f27'}}),
            U([-6, 31.2, -4.2], [12, 1, 8], {bt: [[0, 0, 12, 8, deep], [5, 3, 2, 2, red]], edge: false}),
            P([-5, 21.5, 4.8], [10, 9, 3], {k: [[0, 0, 10, 1, light], ...grille(1, 2, 8, 5), [1, 8, 2, 1, amber], [7, 8, 2, 1, deep]], sd: [[0, 0, 3, 1, light]], tp: [[0, 0, 10, 1, light]]}),
            sidePlate, mirror(sidePlate),
            U([-5, 31.3, -3], [10, 2, 7], {all: [[0, 0, 10, 1, edge]]}),
            skirt, mirror(skirt),
            P([-5, 17, -4.3], [10, 3, 1], {f: [[0, 0, 10, 1, light], [1, 2, 8, 1, dark]]}),
            U([-1.5, 24.5, 7.6], [3, 3, 1], {k: hub(3), edge: false}),
            ...valve(2, 8.6, 1, 0, 26, 3),
            ...gear(2, 7.8, 1, -3.4, 28.5, 3), ...gear(2, 7.8, 1, -3.4, 28.5, 3).map(c => mirror(c)),
            ...gear(0, -7.8, -1, 0.5, 26, 4), ...gear(0, -7.8, -1, 0.5, 26, 4).map(c => mirror(c))
        ];
        const doorHub = U([-5, 22.3, -6.3], [3, 3, 1], {f: hub(3), edge: false});
        const door = [
            P([-6, 21, -5.8], [12, 10, 2], {f: [[0, 0, 12, 1, light], [1, 6, 10, 1, shade(plate, 0.8)], [0, 9, 12, 1, dark]], k: [[0, 0, 12, 10, deep]],
                sd: [[0, 0, 2, 1, light]]}),
            P([-5, 26, -6.6], [10, 4, 1], {f: [[0, 0, 10, 1, light], [1, 1, 3, 2, shade(plate, 0.85)], [6, 1, 3, 2, shade(plate, 0.85)], [0, 3, 10, 1, dark]]}),
            P([-0.5, 22.5, -6.7], [1, 8, 1], {f: [[0, 0, 1, 8, edge], [0, 0, 1, 1, light], [0, 6, 1, 1, red]], edge: false}),
            doorHub, mirror(doorHub),
            ...valve(2, -6.3, -1, -3.5, 23.8, 3), ...valve(2, -6.3, -1, -3.5, 23.8, 3).map(c => mirror(c))
        ];

        // ---------------------------------------------------------------- the head, the muzzle and the tail
        const cheek = P([-4.7, 33.8, -3.5], [1, 3, 5], {sd: [[0, 0, 5, 1, light], [1, 2, 3, 1, dark]]});
        const headSide = P([-4.1, 33.4, -4.7], [1, 7, 8], {sd: [[0, 0, 8, 1, light], [5, 2, 2, 2, deep], [0, 6, 8, 1, dark]]});
        const headFin = C([-4.2, 38.6, 1], [1, 2, 6], {c: plate, n: 0.045, sd: [[0, 0, 6, 1, light]], all: [[0, 0, 1, 1, light]]}, {rot: [-22, 0, 0], pivot: [-3.7, 39, 1]});
        const head = [
            U([-2.5, 31, -3.4], [5, 2, 5], {all: [[0, 1, 5, 1, deep]]}),
            // the helmet is hollow (1.5.2): the pilot's head is in it, seen when the faceplate with the muzzle lifts
            P([-4, 33.5, 2.5], [8, 7, 1], {f: [[0, 0, 8, 7, '#2c2f27'], [1, 1, 6, 1, dark], [2, 3, 4, 1, shade('#2c2f27', 0.82)]], k: [[0, 0, 8, 1, light], ...grille(1, 2, 6, 3)]}),
            headSide, mirror(headSide),
            P([-3.5, 39.6, -4.4], [7, 1, 8], {tp: [[3, 0, 1, 8, dark]], bt: [[0, 0, 7, 8, '#2c2f27']], all: [[0, 0, 7, 1, light]]}),
            P([-0.5, 40.4, -3.9], [1, 1, 7], {tp: [[0, 0, 1, 7, light]], edge: false}),
            cheek, mirror(cheek),
            headFin, mirror(headFin),
            ...gear(0, -4.1, -1, 1.5, 37, 3), ...gear(0, -4.1, -1, 1.5, 37, 3).map(c => mirror(c))
        ];
        const eye = C([-2.8, 36, -8], [1, 1, 3], {c: red, n: 0.03, sd: [[0, 0, 3, 1, red], [0, 0, 1, 1, shade(red, 1.4)]], edge: false});
        const muzzle = [
            // the faceplate over the whole front of the helmet; the muzzle stands out of it
            P([-4, 33.3, -5.6], [8, 7, 1], {f: [[0, 0, 8, 1, light], ...vents(1, 1, 6, 2, dark), [0, 6, 8, 1, dark]], k: [[0, 0, 8, 7, deep]], sd: [[0, 0, 1, 7, light]]}),
            P([-2.5, 33.8, -10.3], [5, 4, 6], {f: [[0, 0, 5, 1, light], [0, 3, 5, 1, dark]], sd: [[0, 0, 6, 1, light], [1, 2, 4, 1, dark]], tp: [[2, 0, 1, 6, dark]],
                k: [[0, 0, 5, 4, deep]]}),
            P([-3, 37.3, -9.2], [6, 1, 5], {f: [[0, 0, 6, 1, light]], tp: [[0, 0, 6, 1, light]], edge: false}),
            eye, mirror(eye),
            U([-2, 33, -9.7], [4, 1, 5], {f: [[0, 0, 4, 1, edge]], sd: [[0, 0, 5, 1, edge], [1, 0, 1, 1, deep], [3, 0, 1, 1, deep]]}),
            U([-1.5, 34.3, -10.6], [3, 2, 1], {f: [[0, 0, 3, 2, deep], [0, 0, 3, 1, edge]], edge: false}),
            P([-0.5, 37.6, -10], [1, 1, 6], {tp: [[0, 0, 1, 6, light]], edge: false})
        ];
        // the curve of the tail in the side view, [y, z]: down a little from the hips, then sweeping up
        const T0 = [19, 4.5], T1 = [17.6, 10], T2 = [18.2, 15.2], T3 = [20.6, 19.4], T4 = [24.2, 21.8];
        const tailSeg = (w, d, p, q, extra) => seg(-w / 2, w, d, p, q, {c: dark, n: 0.05, all: [[0, 0, w, 1, edge], [0, 2, w, 1, deep]], sd: [[0, 0, d, 1, edge]]}, extra);
        const tailPlate = (w, p, q, shift) => seg(-w / 2, w, 1, p, q, {c: plate, n: 0.045, all: [[0, 0, w, 1, light]], sd: [[0, 0, 1, 1, light]],
            f: [[0, 0, w, 1, light], [Math.floor(w / 2), 1, 1, 3, shade(plate, 0.8)]], k: [[0, 0, w, 1, light], [Math.floor(w / 2), 1, 1, 3, shade(plate, 0.8)]]}, 0, shift);
        const tailJoint = (w, at) => U([-w / 2, at[0] - 1.5, at[1] - 1.5], [w, 3, 3], {sd: hub(3), all: [[0, 0, w, 1, edge]]});
        const tail = [
            tailSeg(5, 4, T0, T1, 2),
            tailPlate(3, T0, T1, 2.2),
            tailJoint(6, T1), ...gear(0, -3, -1, T1[1], T1[0], 3), ...gear(0, -3, -1, T1[1], T1[0], 3).map(c => mirror(c)),
            tailSeg(4, 3, T1, T2, 1),
            tailPlate(2, T1, T2, 1.8)
        ];
        const tailTip = [
            tailJoint(5, T2), ...gear(0, -2.5, -1, T2[1], T2[0], 3), ...gear(0, -2.5, -1, T2[1], T2[0], 3).map(c => mirror(c)),
            tailSeg(3, 3, T2, T3, 1),
            seg(-0.5, 1, 1, T2, T3, {c: plate, n: 0.045, all: [[0, 0, 1, 1, light]], edge: false}, 0, 1.9),
            tailSeg(2, 2, T3, T4, 1),
            // the end: a flat blade across the tip, a fin on top and a red lamp
            seg(-3, 6, 1, [T3[0] + 1.2, T3[1] + 0.9], [T4[0] + 0.6, T4[1] + 0.4], {c: plate, n: 0.045, all: [[0, 0, 6, 1, light], [0, 1, 1, 1, red], [5, 1, 1, 1, red]],
                edge: false}),
            seg(-0.4, 1, 2, [T3[0] + 0.5, T3[1] + 0.2], T4, {c: plate, n: 0.045, all: [[0, 0, 2, 1, light]], edge: false}, 0, 1.6),
            seg(-0.6, 1, 1, T4, [T4[0] + 1.6, T4[1] + 0.9], {c: red, n: 0.03, edge: false}, 0)
        ];

        // ---------------------------------------------------------------- the arms (right; the left is mirrored)
        const armClaw = x => C([x, 5.5, -2.4], [1, 4, 1], {c: claw, n: 0.03, all: [[0, 0, 1, 1, steel]], edge: false}, {rot: [35, 0, 0], pivot: [x + 0.5, 9.3, -1.9]});
        const arm = [
            P([-12.5, 27, -3.5], [6, 6, 7], {f: [[0, 0, 6, 1, light], [0, 5, 6, 1, olive]], k: [[0, 0, 6, 1, light]],
                sd: [[0, 0, 7, 1, light], [1, 2, 5, 1, edge], [1, 4, 5, 1, dark]], tp: [[1, 1, 4, 5, edge]]}, {uv: ARM_UV.shoulderR}),
            U([-11.5, 13, -2], [4, 15, 4], {all: [[0, 4, 4, 1, deep], [0, 9, 4, 1, deep]]}, {uv: ARM_UV.armR}),
            U([-12, 9, -2.5], [5, 5, 5], {f: [[0, 0, 5, 1, edge], [1, 2, 1, 2, edge], [3, 2, 1, 2, edge]], all: [[0, 0, 5, 1, edge]]}, {uv: ARM_UV.fistR}),
            P([-12.8, 32.7, -3], [7, 1, 6], {tp: [[1, 1, 5, 4, edge]], all: [[0, 0, 7, 1, light]]}, {uv: ARM_UV.cap}),
            P([-12.1, 13.7, -3], [5, 5, 6], {f: [[0, 0, 5, 1, light], [2, 1, 1, 3, dark]], sd: [[0, 0, 6, 1, light], [1, 2, 4, 1, dark]], k: [[0, 0, 5, 1, light]],
                bt: [[1, 1, 3, 4, dark]]}, {uv: ARM_UV.guard}),
            O([-12.2, 20, -2.6], [1, 6, 5], {sd: [[0, 0, 5, 1, shade(olive, 1.25)], [1, 2, 3, 2, shade(olive, 0.82)]]}),
            armClaw(-11.7), armClaw(-10), armClaw(-8.3),
            ...gear(0, -12.5, -1, 0, 30, 4),
            ...gear(0, -12.1, -1, 0, 16, 3)
        ];

        // ---------------------------------------------------------------- walking on raptor legs
        const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);
        const L1 = dist(HIP, KNEE), L2 = dist(KNEE, ANKLE), L3 = dist(ANKLE, BALL);
        /** The angle of a segment hanging from a to b, in radians: positive when b is in front (toward -z). */
        const swing = (a, b) => Math.atan2(a[1] - b[1], a[0] - b[0]);
        const REST = [swing(HIP, KNEE), swing(KNEE, ANKLE), swing(ANKLE, BALL)];
        /**
         * The thigh, shin and foot turns (degrees about x, as in the animation file: negative swings forward) that put the
         * ball of the foot at ball, with the hip at height hipY over the root and the foot at the angle footAngle.
         */
        const legPose = (hipY, ball, footAngle) => {
            const hip = [hipY, 0];
            const ankle = [ball[0] + L3 * Math.cos(footAngle), ball[1] + L3 * Math.sin(footAngle)];
            const reach = Math.min(dist(hip, ankle), L1 + L2 - 0.01);
            const bend = Math.acos(Math.max(-1, Math.min(1, (L1 * L1 + reach * reach - L2 * L2) / (2 * L1 * reach))));
            const thighAngle = swing(hip, ankle) + bend; // the knee bends forward
            const knee = [hip[0] - L1 * Math.cos(thighAngle), hip[1] - L1 * Math.sin(thighAngle)];
            const d = [thighAngle - REST[0], swing(knee, ankle) - REST[1], footAngle - REST[2]];
            return [-d[0] * DEG, -(d[1] - d[0]) * DEG, -(d[2] - d[1]) * DEG].map(v => Math.round(v * 100) / 100);
        };
        const legsAt = (pose, side) => ({
            [side + '_leg']: [pose[0], 0, 0], [side + '_shin']: [pose[1], 0, 0], [side + '_foot']: [pose[2], 0, 0]
        });
        const sampled = (length, samples, fn) => {
            const bones = {};
            for (let i = 0; i <= samples; i++) {
                const t = (i % samples) / samples, time = (length * i / samples).toFixed(3);
                for (const [bone, channels] of Object.entries(fn(t))) {
                    bones[bone] = bones[bone] || {};
                    for (const [channel, v] of Object.entries(channels)) {
                        bones[bone][channel] = bones[bone][channel] || {};
                        bones[bone][channel][time] = v.map(x => Math.round(x * 100) / 100);
                    }
                }
            }
            return bones;
        };
        /**
         * The raptor walk. Phase 0: the right foot lands in front. In stance the ball of the foot slides back along the ground
         * and the heel lifts at the end; in the swing the foot folds and comes forward high. The body dips after every
         * footfall, the tail swings against the hips, the head stays level and still.
         */
        const raptorWalk = c => {
            const footAt = t => {
                const p = ((t % 1) + 1) % 1;
                if (p < c.stance) {
                    const k = p / c.stance, roll = k > 0.65 ? (k - 0.65) / 0.35 : 0;
                    return [[BALL[0], -c.reach + (c.reach + c.push) * k], REST[2] - roll * roll * c.heel];
                }
                const k = (p - c.stance) / (1 - c.stance), e = (1 - Math.cos(Math.PI * k)) / 2;
                return [[BALL[0] + c.lift * Math.sin(Math.PI * k), c.push - (c.push + c.reach) * e], REST[2] - c.heel * (1 - e) - c.fold * Math.sin(Math.PI * k)];
            };
            const drop = t => c.bob * (0.5 + 0.5 * Math.cos(4 * Math.PI * (t - 0.08)));
            return {length: c.length, loop: 'loop', bones: sampled(c.length, 24, t => {
                const [rb, ra] = footAt(t), [lb, la] = footAt(t + 0.5);
                const hipY = HIP[0] - drop(t);
                const sway = Math.cos(2 * Math.PI * t), pitch = c.pitch * Math.cos(4 * Math.PI * (t - 0.08));
                const legs = Object.assign(legsAt(legPose(hipY, rb, ra), 'right'), legsAt(legPose(hipY, lb, la), 'left'));
                const out = {root: {p: [0, -drop(t), 0]}};
                for (const [bone, r] of Object.entries(legs)) out[bone] = {r};
                return Object.assign(out, {
                    torso: {r: [c.lean + pitch, c.twist * sway, c.roll * Math.sin(2 * Math.PI * t)]},
                    head: {r: [-c.lean * 0.85 - pitch * 1.2, -c.twist * sway * 0.9, -c.roll * Math.sin(2 * Math.PI * t) * 0.8]},
                    tail: {r: [c.tailLift - pitch * 1.5, -c.twist * 1.8 * sway, 0]},
                    tail_tip: {r: [2 - pitch, -c.twist * 2.2 * Math.cos(2 * Math.PI * (t - 0.12)), 0]},
                    right_arm: {r: [c.armX + c.arm * Math.cos(2 * Math.PI * (t + 0.5)), 0, c.armOut]},
                    left_arm: {r: [c.armX + c.arm * Math.cos(2 * Math.PI * t), 0, -c.armOut]},
                    right_forearm: {r: [c.elbow, 0, 0]},
                    left_forearm: {r: [c.elbow, 0, 0]}
                });
            })};
        };
        // the pose the armor holds when not walking: leaning forward, arms drawn up, the tail out behind
        const LEAN = 12, HEAD = -10, ARM = -20, ELBOW = -50, TAIL = -10;
        const pose = {torso: [LEAN, 0, 0], head: [HEAD, 0, 0], tail: [TAIL, 0, 0], arms: [ARM, 0, 5], elbow: [ELBOW, 0, 0]};
        /** A crouch: the hip down to hipY, the metatarsus laid back toward the ground. */
        const crouch = (hipY, ballZ, footDeg) => legPose(hipY, [BALL[0], ballZ], footDeg / DEG);
        const SIT = crouch(11.5, -1.5, 72);
        /**
         * The body leans in its stance; while the shell is open it straightens up (and the head with it), so that the pilot
         * standing upright inside fits the trunk; it leans again as the shell closes.
         */
        const uprightWhileOpen = (hatch, lean) => {
            for (const [bone, x] of Object.entries(lean)) {
                hatch['animation.power_armor.open'].bones[bone] = {r: {'0.000': [x, 0, 0], '0.600': [0, 0, 0], '1.200': [0, 0, 0]}};
                hatch['animation.power_armor.close'].bones[bone] = {r: {'0.000': [0, 0, 0], '0.400': [0, 0, 0], '1.000': [x, 0, 0]}};
            }
            return hatch;
        };

        SPECS.mobile_power_armor = {
            res: 256, seed: 707, wrecked: true, noCoplanarFaces: true, cutMainOnly: true,
            // the knee value places the leg upgrades on the thigh; the legs themselves are jointed by hand above
            joints: {knee: 12, elbow: 19},
            armTable: 'mobile',
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                ...legBones,
                {name: 'torso', parent: 'root', pivot: [0, 16, 0], cubes: torso},
                {name: 'chest_door', parent: 'torso', pivot: [0, 21, -5.8], cubes: door},
                {name: 'tail', parent: 'torso', pivot: [0, 19, 4.5], cubes: tail},
                {name: 'tail_tip', parent: 'tail', pivot: [0, T2[0], T2[1]], cubes: tailTip},
                {name: 'head', parent: 'torso', pivot: [0, 31.5, -1], cubes: head},
                {name: 'visor', parent: 'head', pivot: [0, 40.4, -5.6], cubes: muzzle},
                ...limbs('arm', 'torso', [-9, 30, 0], arm, ARM_LEFT_UV),
                {name: 'right_hand', parent: 'right_arm', pivot: [-9.5, 9, 0], cubes: []},
                {name: 'left_hand', parent: 'left_arm', pivot: [9.5, 9, 0], cubes: []}
            ],
            animations: Object.assign({
                // Standing: the body breathes, the tail sways slowly, the head looks about in short quick turns, like a bird's.
                'animation.power_armor.idle': {length: 4, loop: 'loop', bones: {
                    torso: {r: {'0.000': pose.torso, '1.000': [LEAN + 1.2, 0, 0], '2.000': pose.torso, '3.000': [LEAN + 1.2, 0, 0], '4.000': pose.torso}},
                    head: {r: {'0.000': pose.head, '0.700': pose.head, '0.800': [HEAD - 4, -24, 0], '1.700': [HEAD - 4, -24, 0], '1.800': [HEAD + 3, 10, 0],
                        '2.700': [HEAD + 3, 10, 0], '2.800': [HEAD, 0, 0], '4.000': pose.head}},
                    tail: {r: {'0.000': [TAIL, 0, 0], '1.000': [TAIL + 1, 7, 0], '2.000': [TAIL, 0, 0], '3.000': [TAIL + 1, -7, 0], '4.000': [TAIL, 0, 0]}},
                    tail_tip: {r: {'0.000': [0, -3, 0], '1.300': [1, 9, 0], '2.300': [0, 3, 0], '3.300': [1, -9, 0], '4.000': [0, -3, 0]}},
                    right_arm: {r: {'0.000': pose.arms, '2.000': [ARM - 3, 0, 6], '4.000': pose.arms}},
                    left_arm: {r: {'0.000': [ARM, 0, -5], '2.000': [ARM - 3, 0, -6], '4.000': [ARM, 0, -5]}},
                    right_forearm: {r: {'0.000': pose.elbow, '4.000': pose.elbow}},
                    left_forearm: {r: {'0.000': pose.elbow, '4.000': pose.elbow}}
                }},
                // Quick, springy steps with the body low and forward.
                'animation.power_armor.walk': raptorWalk({length: 0.62, stance: 0.56, reach: 5.5, push: 4.5, lift: 3.5, heel: 0.5, fold: 0.55,
                    bob: 0.9, lean: 16, pitch: 1.6, twist: 4, roll: 2, tailLift: -12, armX: -24, arm: 7, armOut: 5, elbow: -55}),
                // A lunging slash: the body rears back and winds up, then drives forward and down while the right claws rake
                // across; the tail whips to the other side to balance.
                'animation.power_armor.attack': flowing(0.65, {
                    torso: {r: {'0.000': pose.torso, '0.200': [2, 18, 0], '0.360': [30, -16, 0], '0.450': [28, -14, 0], '0.650': pose.torso},
                        p: {'0.000': [0, 0, 0], '0.200': [0, 0.3, 0.8], '0.360': [0, -0.8, -1.6], '0.450': [0, -0.8, -1.4], '0.650': [0, 0, 0]}},
                    head: {r: {'0.000': pose.head, '0.200': [-2, -14, 0], '0.360': [-20, 14, 0], '0.450': [-18, 12, 0], '0.650': pose.head}},
                    right_arm: {r: {'0.000': pose.arms, '0.200': [-140, 30, 12], '0.360': [-40, -40, -4], '0.450': [-36, -44, -4], '0.650': pose.arms}},
                    right_forearm: {r: {'0.000': pose.elbow, '0.200': [-40, 0, 0], '0.360': [-8, 0, 0], '0.450': [-14, 0, 0], '0.650': pose.elbow}},
                    left_arm: {r: {'0.000': [ARM, 0, -5], '0.200': [-30, 0, -12], '0.360': [-68, 10, -4], '0.650': [ARM, 0, -5]}},
                    left_forearm: {r: {'0.000': pose.elbow, '0.200': [-70, 0, 0], '0.360': [-30, 0, 0], '0.650': pose.elbow}},
                    tail: {r: {'0.000': [TAIL, 0, 0], '0.200': [TAIL - 2, -12, 0], '0.360': [TAIL + 8, 20, 0], '0.650': [TAIL, 0, 0]}},
                    tail_tip: {r: {'0.000': [0, 0, 0], '0.250': [0, -16, 0], '0.420': [5, 24, 0], '0.650': [0, 0, 0]}}
                }),
                // Power off: it sinks onto its folded legs, the body tips forward, the tail settles to the ground, the arms hang.
                'animation.power_armor.shutdown': {length: 1.5, loop: 'hold', ease: 'easeInOutSine', bones: Object.assign({
                    root: {p: {'0.000': [0, 0, 0], '1.200': [0, -(HIP[0] - 11.5), 0], '1.500': [0, -(HIP[0] - 11.5) + 0.2, 0]}},
                    torso: {r: {'0.000': pose.torso, '1.200': [30, 0, 0], '1.500': [28, 0, 0]}},
                    head: {r: {'0.000': pose.head, '1.500': [8, 0, 0]}},
                    tail: {r: {'0.000': [TAIL, 0, 0], '1.200': [-42, 0, 0], '1.500': [-40, 0, 0]}},
                    tail_tip: {r: {'0.000': [0, 0, 0], '1.500': [8, 0, 0]}},
                    right_arm: {r: {'0.000': pose.arms, '1.500': [-30, 0, 8]}},
                    left_arm: {r: {'0.000': [ARM, 0, -5], '1.500': [-30, 0, -8]}},
                    right_forearm: {r: {'0.000': pose.elbow, '1.500': [-10, 0, 0]}},
                    left_forearm: {r: {'0.000': pose.elbow, '1.500': [-10, 0, 0]}}
                }, ...['right', 'left'].map(side => Object.fromEntries(Object.entries(legsAt(SIT, side))
                    .map(([bone, r]) => [bone, {r: {'0.000': [0, 0, 0], '1.200': r, '1.500': r}}]))))},
                // Wrecked: the legs give way, it drops and rolls onto its side, head and tail limp.
                'animation.power_armor.wrecked': {length: 1, loop: 'hold', ease: 'easeOutBounce', bones: Object.assign({
                    root: {p: {'0.000': [0, 0, 0], '1.000': [0, -(HIP[0] - 11.5) - 1, 0]}},
                    torso: {r: {'0.000': pose.torso, '1.000': [26, 10, 34]}},
                    head: {r: {'0.000': pose.head, '1.000': [20, -18, -20]}},
                    tail: {r: {'0.000': [TAIL, 0, 0], '1.000': [-38, 18, -10]}},
                    tail_tip: {r: {'0.000': [0, 0, 0], '1.000': [10, 14, 0]}},
                    right_arm: {r: {'0.000': pose.arms, '1.000': [-8, 6, 30]}},
                    left_arm: {r: {'0.000': [ARM, 0, -5], '1.000': [-50, -6, -10]}},
                    right_forearm: {r: {'0.000': pose.elbow, '1.000': [-6, 0, 0]}},
                    left_forearm: {r: {'0.000': pose.elbow, '1.000': [-30, 0, 0]}}
                }, ...['right', 'left'].map((side, i) => Object.fromEntries(Object.entries(legsAt(crouch(10.5, i ? -3.5 : 1, i ? 60 : 80), side))
                    .map(([bone, r]) => [bone, {r: {'0.000': [0, 0, 0], '1.000': [r[0], 0, i ? -10 : 12]}}]))))}
            }, uprightWhileOpen(hatchAnimations({chest_door: [CHEST_OPEN, 0, 0], visor: [VISOR_OPEN, 0, 0]}), {torso: LEAN, head: HEAD}))
        };
    })();

    // Worker (1.5.2, second design): a walking excavator after the owner's concept art. The torso is a glass cab: the pilot
    // sits in it and is seen through the glass, which is clear in the texture apart from a pale frame and two light streaks.
    // Hazard-yellow plates over grey machinery, cyan work lamps; a circular saw on the right forearm (bone right_saw), a
    // clamp on the left fist. Strikes and mining are a jackhammer: the arms thrust at the target in quick short blows while
    // the saw spins. Whole sizes; no two faces in one plane (noCoplanarFaces). The cab does not lean or roll much in the
    // animations, because the pilot sits still in it.
    (function () {
        // the front window of the cab lifts up and forward
        const CAB_OPEN = -100;
        const yellow = '#d6a21e', yl = '#efc24a', yd = '#a47614', grey = '#5a5c5f', light = '#8a8d90', edge = '#6f7275', dark = '#37383b',
            deep = '#1c1d1f', amber = '#e0a020', lamp = '#9fe8ff', red = '#c4391f', frame = '#c9eef0', streak = '#e6fbfc', steel = '#a9adb0';
        const Y = (o, s, paint, opts) => C(o, s, Object.assign({c: yellow, n: 0.05}, paint), opts);
        const G = (o, s, paint, opts) => C(o, s, Object.assign({c: grey, n: 0.05}, paint), opts);
        const {gear, valve} = detailKit({edge, light, dark, deep, amber});
        const hub = s => [[0, 0, s, s, deep], [1, 0, s - 2, 1, light], [1, s - 1, s - 2, 1, edge], [0, 1, 1, s - 2, light], [s - 1, 1, 1, s - 2, edge],
            [Math.floor((s - 1) / 2), Math.floor((s - 1) / 2), s % 2 ? 1 : 2, s % 2 ? 1 : 2, amber]];
        const bolts = (w, h) => [[1, 1, 1, 1, yd], [w - 2, 1, 1, 1, yd], [1, h - 2, 1, 1, yd], [w - 2, h - 2, 1, 1, yd]];
        /** Clear glass: a pale frame line round the pane; the rest stays transparent. */
        const rim = (w, h) => [[0, 0, w, 1, frame], [0, h - 1, w, 1, frame], [0, 0, 1, h, frame], [w - 1, 0, 1, h, frame]];
        /** Two short light streaks in the upper corner, on the outer face only (on every face they read as noise), clear of the pilot's face. */
        const streaks = (w, h) => [0, 1, 2].flatMap(i => [[w - 3 - i, 1 + i, 1, 1, streak], [w - 3 - i, 4 + i, 1, 1, streak]]);
        const pane = (w, h, outer, inner) => ({c: frame, clear: true, edge: false, all: [[0, 0, 1, h, frame]],
            [outer]: outer ? [...rim(w, h), ...(outer === 'f' ? streaks(w, h) : [])] : [], [inner]: rim(w, h)});

        // ---------------------------------------------------------------- the legs (right; the left is mirrored)
        const leg = [
            G([-7.9, 2, -3], [6, 15, 6], {all: [[0, 4, 6, 1, dark], [0, 9, 6, 1, dark]]}),
            Y([-8.6, 9.8, -3.8], [7, 6, 7], {f: [[0, 0, 7, 1, yl], [1, 2, 5, 2, yd], ...bolts(7, 6)], sd: [[0, 0, 7, 1, yl], [1, 2, 5, 1, yd]], k: [[0, 0, 7, 1, yl]],
                tp: [[0, 0, 7, 1, yl]]}),
            G([-7.5, 6.2, -4.6], [5, 3, 2], {f: [[0, 0, 5, 1, light], [2, 1, 1, 1, amber]]}),
            Y([-8.6, 2.6, -3.6], [7, 4, 7], {f: [[0, 0, 7, 1, yl], ...hazard(0, 2, 7, 2, yellow, deep, 1)], sd: [[0, 0, 7, 1, yl], [2, 1, 3, 2, dark]], k: [[0, 0, 7, 1, yl]]}),
            G([-8.8, 0, -6], [8, 3, 10], {tp: [[1, 1, 6, 8, dark]], f: [[0, 0, 8, 1, light]], sd: [[0, 0, 10, 1, light], [2, 1, 1, 1, deep], [7, 1, 1, 1, deep]]}),
            G([-8.5, 0.2, -7.6], [3, 2, 2], {f: [[0, 0, 3, 1, light]], tp: [[0, 0, 3, 2, light]]}),
            G([-4.6, 0.2, -7.6], [3, 2, 2], {f: [[0, 0, 3, 1, light]], tp: [[0, 0, 3, 2, light]]}),
            G([-7, 0.3, 3.6], [4, 2, 2], {k: [[0, 0, 4, 1, light]]}),
            C([-5.5, 4, 2.8], [1, 9, 1], {c: light, n: 0.03, edge: false, k: [[0, 0, 1, 9, edge]]}),
            ...gear(0, -8.6, -1, 0, 12.8, 4)
        ];

        // ---------------------------------------------------------------- the cab
        const frontPost = Y([-8.2, 17.7, -10.2], [2, 22, 2], {f: [[0, 0, 2, 1, yl], [0, 10, 2, 1, yd]], sd: [[0, 0, 2, 1, yl]]});
        const rearPost = Y([-8.2, 17.7, 2.4], [2, 22, 2], {sd: [[0, 0, 2, 1, yl]], k: [[0, 0, 2, 1, yl]]});
        const sidePanel = Y([-8.4, 17.5, -8.4], [1, 6, 11], {sd: [[0, 0, 11, 1, yl], ...hazard(0, 4, 11, 2, yellow, deep, 2)]});
        const sideGlass = C([-7.9, 23.3, -8.3], [1, 13, 11], Object.assign(pane(11, 13, 'r', 'l'), {sd: rim(11, 13)}));
        const sideBar = Y([-8.4, 35.8, -8.4], [1, 3, 11], {sd: [[0, 0, 11, 1, yl], [0, 2, 11, 1, yd]]});
        const marker = C([-6, 18.2, -10.6], [1, 1, 1], {c: red, n: 0.03, edge: false});
        const lever = G([-5.5, 17.8, -6], [1, 5, 1], {tp: [[0, 0, 1, 1, red]], edge: false});
        const pipe = G([-5, 33, 6.6], [2, 8, 2], {tp: [[0, 0, 2, 2, deep]], all: [[0, 0, 2, 1, light], [0, 4, 2, 1, dark]]});
        const handlePost = G([-5, 40.8, -4], [1, 2, 1], {edge: false});
        const rail = G([-4, 20, 9.6], [1, 16, 1], {edge: false, k: [[0, 0, 1, 16, light]]});
        const torso = [
            // the back wall: inside a dark panel with gauges, outside yellow
            Y([-7.5, 17.8, 4.2], [15, 22, 2], {f: [[0, 0, 15, 22, dark], [2, 2, 11, 5, deep], [3, 3, 2, 2, lamp], [7, 3, 2, 2, amber], [10, 3, 2, 2, red],
                [1, 9, 13, 1, edge]], k: [[0, 0, 15, 1, yl], [0, 21, 15, 1, yd]]}),
            G([-8, 16, -10], [16, 2, 16], {tp: [[0, 0, 16, 16, dark], ...[1, 4, 7, 10, 13].map(x => [x, 1, 1, 14, edge])], f: [[0, 0, 16, 1, light]]}),
            Y([-8.5, 39, -10.5], [17, 2, 17], {tp: [[0, 0, 17, 1, yl], [1, 1, 15, 15, yd], [2, 2, 13, 13, yellow]], bt: [[0, 0, 17, 17, dark], [6, 6, 5, 5, lamp]],
                f: [[0, 0, 17, 1, yl], ...hazard(0, 1, 17, 1, yellow, deep, 2)]}),
            frontPost, mirror(frontPost), rearPost, mirror(rearPost),
            Y([-6.5, 17.5, -10.1], [13, 3, 2], {f: [[0, 0, 13, 1, yl], ...hazard(0, 1, 13, 2, yellow, deep, 2)], tp: [[0, 0, 13, 2, yd]]}),
            sidePanel, mirror(sidePanel), sideGlass, mirror(sideGlass), sideBar, mirror(sideBar),
            // under the cab, the hips; on the back the engine with a ladder, the exhausts and a valve
            G([-6, 13.5, -4], [12, 3, 8], {f: [[0, 0, 12, 1, light], [4, 1, 4, 1, deep]], all: [[0, 2, 12, 1, dark]]}),
            Y([-6, 21, 5.8], [12, 14, 4], {k: [[0, 0, 12, 1, yl], [3, 2, 6, 3, deep], [4, 3, 4, 1, lamp], ...vents(2, 8, 8, 3, yd)], sd: [[0, 0, 4, 1, yl], ...bolts(4, 14)],
                tp: [[0, 0, 12, 1, yl]]}),
            rail, mirror(rail),
            ...[22, 25, 28, 31].map(y => G([-3.5, y, 9.7], [7, 1, 1], {edge: false, all: [[0, 0, 7, 1, light]]})),
            pipe, mirror(pipe),
            ...gear(0, -6, -1, 7.8, 28, 4), ...gear(0, -6, -1, 7.8, 28, 4).map(c => mirror(c)),
            G([-1.5, 35.5, 5.8], [3, 3, 1], {k: hub(3), edge: false}),
            ...valve(2, 6.8, 1, 0, 37, 3),
            marker, mirror(marker),
            // inside: the seat and two control levers
            G([-4, 18.1, -1], [8, 1, 5], {tp: [[0, 0, 8, 5, dark], [1, 1, 6, 3, deep]]}),
            G([-3.5, 19, 3.3], [7, 9, 1], {f: [[0, 0, 7, 9, dark], [1, 1, 5, 7, deep]]}),
            lever, mirror(lever),
            // the hinges of the front window and the grab handle on the roof
            G([-6, 38.4, -10.8], [2, 1, 2], {edge: false, all: [[0, 0, 2, 1, light]]}), G([4, 38.4, -10.8], [2, 1, 2], {edge: false, all: [[0, 0, 2, 1, light]]}),
            handlePost, mirror(handlePost),
            Y([-5.5, 42.6, -4.4], [11, 1, 1], {edge: false, all: [[0, 0, 11, 1, yl]]})
        ];
        // the front window: the glass in its top bar, hinged under the front edge of the roof; it lifts up and forward to let
        // the pilot in and out (1.5.2), with two grab handles on the bar
        const window = [
            Y([-6.5, 35.9, -10], [13, 3, 2], {f: [[0, 0, 13, 1, yl], [0, 2, 13, 1, yd], [5, 1, 3, 1, lamp]], bt: [[0, 0, 13, 2, yd]]}),
            C([-7, 20.3, -9.6], [14, 16, 1], pane(14, 16, 'f', 'k')),
            G([-5.5, 36.2, -10.8], [1, 2, 1], {edge: false, all: [[0, 0, 1, 1, light]]}),
            G([4.5, 36.2, -10.8], [1, 2, 1], {edge: false, all: [[0, 0, 1, 1, light]]})
        ];
        const head = [
            G([-2, 40.8, 1.5], [4, 2, 3], {f: [[0, 0, 4, 2, deep], [1, 0, 2, 1, lamp]], tp: [[0, 0, 4, 1, light]]})
        ];

        // ---------------------------------------------------------------- the arms
        const armCommon = [
            Y([-16.8, 31, -5], [9, 9, 10], {f: [[0, 0, 9, 1, yl], [1, 6, 7, 2, yd], ...bolts(9, 9)], k: [[0, 0, 9, 1, yl], ...bolts(9, 9)],
                sd: [[0, 0, 10, 1, yl], ...hazard(0, 7, 10, 2, yellow, deep, 2)], tp: [[0, 0, 9, 10, yl], [1, 1, 7, 8, yellow]]}, {uv: ARM_UV.shoulderR}),
            G([-14, 20, -3], [6, 16, 6], {all: [[0, 3, 6, 1, dark], [0, 7, 6, 1, dark], [0, 12, 6, 1, dark]]}, {uv: ARM_UV.armR}),
            G([-15, 11.8, -4], [8, 6, 8], {f: [[0, 0, 8, 1, light], [1, 2, 2, 3, dark], [5, 2, 2, 3, dark]], all: [[0, 0, 8, 1, light]], bt: [[1, 1, 6, 6, dark]]},
                {uv: ARM_UV.fistR}),
            Y([-15.3, 17.6, -4.4], [8, 6, 9], {f: [[0, 0, 8, 1, yl], [1, 2, 6, 1, yd], [1, 4, 6, 1, yd]], sd: [[0, 0, 9, 1, yl], ...bolts(9, 6)], k: [[0, 0, 8, 1, yl]],
                tp: [[0, 0, 8, 9, yl]]}, {uv: ARM_UV.guard}),
            G([-14.5, 23.2, -3.5], [7, 3, 7], {all: [[0, 0, 7, 1, light], [0, 2, 7, 1, dark]]}, {uv: ARM_UV.cap}),
            G([-17.6, 33.5, -2], [1, 4, 4], {sd: [[0, 0, 4, 4, deep], [1, 1, 2, 2, lamp]], edge: false}),
            C([-12, 22, 2.8], [1, 8, 1], {c: light, n: 0.03, edge: false, k: [[0, 0, 1, 9, edge]]}),
            ...gear(2, -5, -1, -12.3, 35, 4)
        ];
        const leftArm = armCommon.map((c, i) => mirror(c, ARM_LEFT_UV[i]));
        // the clamp of the left fist: two jaws with teeth facing each other
        leftArm.push(
            G([8.5, 8, -3], [2, 4, 6], {f: [[0, 0, 2, 1, light]], sd: [[0, 0, 6, 1, light]]}),
            G([12.5, 8, -3], [2, 4, 6], {f: [[0, 0, 2, 1, light]], sd: [[0, 0, 6, 1, light]]}),
            G([10.3, 8.2, -2.5], [1, 1, 5], {edge: false, all: [[0, 0, 1, 1, steel]]}),
            G([11.7, 8.2, -2.5], [1, 1, 5], {edge: false, all: [[0, 0, 1, 1, steel]]})
        );
        // the circular saw on the outer side of the right forearm: four squares turned by 22.5 degrees make a toothed blade
        const SAW = [-17, 14.5, -1];
        const blade = (turn, x0) => C([x0, SAW[1] - 4, SAW[2] - 4], [1, 8, 8], {c: steel, n: 0.03, edge: false,
            sd: [[0, 0, 8, 8, '#9a9ea2'], [2, 2, 4, 4, '#6c7074'], [3, 3, 2, 2, deep], [0, 0, 1, 1, '#d6d9db'], [7, 7, 1, 1, '#d6d9db']], all: [[0, 0, 1, 1, '#d6d9db']]},
            turn ? {rot: [turn, 0, 0], pivot: [x0 + 0.5, SAW[1], SAW[2]]} : undefined);
        const saw = [
            blade(0, -17.5), blade(22.5, -17.45), blade(45, -17.55), blade(67.5, -17.4),
            G([-18.6, 13.5, -2], [4, 2, 2], {all: [[0, 0, 4, 1, light]], edge: false}),
            C([-19.4, 14, -1.5], [1, 1, 1], {c: amber, n: 0.03, edge: false})
        ];

        // ---------------------------------------------------------------- the jackhammer
        /**
         * Both arms aimed at the target, hammering in quick short blows: each blow drives the forearms forward and
         * straightens them a little, then they spring back; the cab shakes, the saw spins. raise: time to bring the arms up
         * (0 for the mining loop, which starts aimed); blows: how many in the given time.
         */
        const jackhammer = (length, raise, blows, loop) => {
            const bones = {right_arm: {r: {}, p: {}}, left_arm: {r: {}, p: {}}, right_forearm: {r: {}}, left_forearm: {r: {}}, torso: {p: {}, r: {}},
                head: {r: {}}, right_saw: {r: {}}};
            const AIM = [-62, 6, 4], ELBOW = -30;
            const key = (bone, ch, time, v) => { bones[bone][ch][time.toFixed(3)] = v.map(x => Math.round(x * 100) / 100); };
            const both = (time, aim, push, elbow, jolt) => {
                key('right_arm', 'r', time, aim);
                key('left_arm', 'r', time, [aim[0], -aim[1], -aim[2]]);
                key('right_arm', 'p', time, [0, 0, push]);
                key('left_arm', 'p', time, [0, 0, push]);
                key('right_forearm', 'r', time, [elbow, 0, 0]);
                key('left_forearm', 'r', time, [elbow, 0, 0]);
                key('torso', 'p', time, [0, jolt, 0]);
                key('torso', 'r', time, [jolt * 2, 0, 0]);
                key('head', 'r', time, [-jolt * 6, 0, 0]);
            };
            const end = loop ? length : length - 0.15;
            if (!loop) {
                both(0, [0, 0, 0], 0, 0, 0);
            }
            both(raise, AIM, 0, ELBOW, 0);
            const step = (end - raise) / blows;
            for (let i = 0; i < blows; i++) {
                const t0 = raise + i * step;
                both(t0 + step * 0.3, [AIM[0] - 3, AIM[1], AIM[2]], -2.2, ELBOW + 12, -0.35);
                both(t0 + step * 0.65, [AIM[0] + 1, AIM[1], AIM[2]], 0.4, ELBOW - 4, 0.2);
                both(t0 + step, AIM, 0, ELBOW, 0);
            }
            if (!loop) {
                both(length, [0, 0, 0], 0, 0, 0);
            }
            // the saw spins all the while, three turns a second
            const turns = Math.round(length * 3);
            key('right_saw', 'r', 0, [0, 0, 0]);
            key('right_saw', 'r', length, [-360 * Math.max(1, turns), 0, 0]);
            return {length, loop: loop ? 'loop' : 'once', bones};
        };

        SPECS.worker_power_armor = {
            res: 256, seed: 808, wrecked: true, noCoplanarFaces: true, cutMainOnly: true,
            joints: {knee: 8, elbow: 24},
            armTable: 'worker',
            // the chest upgrades sit low on the sill, below the window (the pilot must stay in sight)
            slotFrame: {hullY: 15.5, front: -10},
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                ...limbs('leg', 'root', [-5, 17, 0], leg),
                {name: 'torso', parent: 'root', pivot: [0, 17, 0], cubes: torso},
                {name: 'chest_door', parent: 'torso', pivot: [0, 38.9, -10], cubes: window},
                {name: 'head', parent: 'torso', pivot: [0, 41, 0], cubes: head},
                {name: 'right_arm', parent: 'torso', pivot: [-11.5, 35, 0], cubes: armCommon},
                {name: 'left_arm', parent: 'torso', pivot: [11.5, 35, 0], cubes: leftArm},
                {name: 'right_saw', parent: 'right_arm', pivot: SAW, cubes: saw, followsForearm: true},
                {name: 'right_hand', parent: 'right_arm', pivot: [-11, 14.8, 0], cubes: []},
                {name: 'left_hand', parent: 'left_arm', pivot: [11, 14.8, 0], cubes: []}
            ],
            animations: Object.assign(armorAnimations({
                idle: {length: 5, bob: -0.3, arm: -2, armZ: 1.5},
                // A slow, heavy walk with little sway: the cab with its pilot stays nearly level.
                walk: {length: 1.35, stride: 15, knee: [3, 8, 6, 32, 10], arm: 7, armLag: 0.1, armOut: 4, elbow: [6, 6], bob: 0.6, roll: 1.2, lean: 0, twist: 1.5, splay: 3},
                attack: jackhammer(0.75, 0.15, 4, false),
                // Power off: the arms drop, the cab settles a little, the roof sensor droops.
                shutdown: {length: 1.5, loop: 'hold', ease: 'easeInOutSine', bones: {
                    torso: {p: {'0.000': [0, 0, 0], '1.200': [0, -1.6, 0], '1.500': [0, -1.4, 0]}},
                    head: {r: {'0.000': [0, 0, 0], '1.500': [24, 0, 0]}},
                    right_arm: {r: {'0.000': [0, 0, 0], '1.200': [6, 0, 5], '1.500': [5, 0, 5]}},
                    left_arm: {r: {'0.000': [0, 0, 0], '1.200': [6, 0, -5], '1.500': [5, 0, -5]}},
                    right_leg: {r: {'0.000': [0, 0, 0], '1.500': [-6, 0, 0]}},
                    left_leg: {r: {'0.000': [0, 0, 0], '1.500': [-6, 0, 0]}},
                    right_shin: {r: {'0.000': [0, 0, 0], '1.500': [10, 0, 0]}},
                    left_shin: {r: {'0.000': [0, 0, 0], '1.500': [10, 0, 0]}}
                }},
                wrecked: {length: 1, loop: 'hold', ease: 'easeOutBounce', bones: {
                    torso: {r: {'0.000': [0, 0, 0], '1.000': [5, 3, 6]}, p: {'0.000': [0, 0, 0], '1.000': [0, -3, 0]}},
                    head: {r: {'0.000': [0, 0, 0], '1.000': [30, -10, 10]}},
                    right_arm: {r: {'0.000': [0, 0, 0], '1.000': [-6, 8, 16]}},
                    left_arm: {r: {'0.000': [0, 0, 0], '1.000': [-20, -6, -20]}},
                    right_leg: {r: {'0.000': [0, 0, 0], '1.000': [-18, 4, 4]}},
                    left_leg: {r: {'0.000': [0, 0, 0], '1.000': [-8, -4, -4]}},
                    right_shin: {r: {'0.000': [0, 0, 0], '1.000': [26, 0, 0]}},
                    left_shin: {r: {'0.000': [0, 0, 0], '1.000': [14, 0, 0]}}
                }}
            }), hatchAnimations({chest_door: [CAB_OPEN, 0, 0]}), {
                // mining: the jackhammer without the raise, again and again while the pilot breaks a block
                'animation.power_armor.mine': jackhammer(0.45, 0, 3, true)
            })
        };
        // the idle saw turns slowly
        SPECS.worker_power_armor.animations['animation.power_armor.idle'].bones.right_saw = {r: {'0.000': [0, 0, 0], '5.000': [-90, 0, 0]}};
    })();

    // ------------------------------------------------------------------ Blockbench project

    /** Cuts a part of a limb at a joint. On the lower piece the texture continues where the upper piece ends. */
    function cutAt(cube, joint) {
        const top = cube.o[1] + cube.s[1];
        const upper = Object.assign({}, cube, {o: [cube.o[0], joint, cube.o[2]], s: [cube.s[0], top - joint, cube.s[2]]});
        const lower = Object.assign({}, cube, {s: [cube.s[0], joint - cube.o[1], cube.s[2]], uv: [cube.uv[0], cube.uv[1] + top - joint]});
        return [upper, lower];
    }

    /**
     * Gives the armor's limbs a second joint: shins and forearms become bones of their own. Only the bones change, not
     * the look or the texture; it runs after the texture is painted. The hands follow the forearms.
     */
    function jointedBones(spec) {
        if (!spec.joints) {
            return spec.bones;
        }
        const limbs = {
            right_leg: ['right_shin', spec.joints.knee], left_leg: ['left_shin', spec.joints.knee],
            right_arm: ['right_forearm', spec.joints.elbow], left_arm: ['left_forearm', spec.joints.elbow]
        };
        const out = [];
        for (const bone of spec.bones) {
            const limb = limbs[bone.name];
            if (!limb) {
                out.push(bone.name.endsWith('_hand') || bone.followsForearm
                    ? Object.assign({}, bone, {parent: bone.parent.replace('_arm', '_forearm')}) : bone);
                continue;
            }
            const [name, joint] = limb;
            // a limb whose lower bone the spec already has (the digitigrade legs of 1.5.2) is built by hand: no cut
            if (spec.bones.some(b => b.name === name)) {
                out.push(bone);
                continue;
            }
            const upper = [], lower = [];
            // with cutMainOnly (1.5.2) only the biggest cube across the joint is cut; the others go whole to the side of their
            // middle, so that no two cut faces lie in one plane and flicker when the joint bends
            const across = bone.cubes.filter(c => !c.rot && c.o[1] < joint && c.o[1] + c.s[1] > joint);
            const cutOnly = spec.cutMainOnly && across.length ? across.reduce((best, c) => (c.s[0] * c.s[1] * c.s[2] > best.s[0] * best.s[1] * best.s[2] ? c : best)) : null;
            for (const cube of bone.cubes) {
                const top = cube.o[1] + cube.s[1];
                if (cutOnly && across.includes(cube) && cube !== cutOnly) {
                    (cube.o[1] + cube.s[1] / 2 >= joint ? upper : lower).push(cube);
                    continue;
                }
                if (cube.rot ? cube.o[1] + cube.s[1] / 2 < joint : top <= joint) {
                    lower.push(cube);
                } else if (cube.rot || cube.o[1] >= joint) {
                    upper.push(cube);
                } else {
                    const [a, b] = cutAt(cube, joint);
                    upper.push(a);
                    lower.push(b);
                }
            }
            out.push(Object.assign({}, bone, {cubes: upper}));
            // The joint lies on the axis of the limb's main part.
            const main = lower.reduce((best, c) => (c.s[1] * c.s[0] > best.s[1] * best.s[0] ? c : best), lower[0]);
            const x = bone.name.endsWith('_leg') ? bone.pivot[0] : main.o[0] + main.s[0] / 2;
            out.push({name, parent: bone.name, pivot: [x, joint, 0], cubes: lower});
        }
        return out;
    }

    function allCubes(spec) {
        return spec.bones.flatMap(b => b.cubes);
    }

    function clearProject() {
        [...Animation.all].forEach(a => a.remove(false));
        [...Outliner.elements].forEach(e => e.remove());
        [...Group.all].forEach(g => g.remove(false));
        [...Texture.all].forEach(t => t.remove(true));
    }

    function addAnimations(spec) {
        const groups = {};
        Group.all.forEach(g => { groups[g.name] = g; });
        for (const [name, a] of Object.entries(spec.animations)) {
            const anim = new Animation({name, length: a.length, loop: a.loop, snapping: 20}).add(false);
            for (const [bone, channels] of Object.entries(a.bones)) {
                if (!groups[bone]) {
                    throw new Error('Animation ' + name + ' uses the unknown bone ' + bone);
                }
                const animator = anim.getBoneAnimator(groups[bone]);
                const map = {r: 'rotation', p: 'position', s: 'scale'};
                for (const [ch, frames] of Object.entries(channels)) {
                    // The specs hold the values of the animation file; Blockbench's editor shows rotation X and Y negated.
                    const signX = ch === 'r' ? -1 : 1;
                    Object.entries(frames).map(([t, v]) => [parseFloat(t), v]).sort((x, y) => x[0] - y[0]).forEach(([time, v], index) => {
                        const kf = animator.addKeyframe({
                            channel: map[ch], time, interpolation: 'linear',
                            data_points: [{x: v[0] * signX, y: v[1] * signX, z: v[2]}]
                        });
                        if (a.ease && index > 0 && kf) {
                            kf.easing = a.ease;
                        }
                    });
                }
            }
        }
    }

    /**
     * Faces of two cubes that lie in the same plane and overlap: the game cannot tell which one is in front, and the texture
     * flickers there (1.5.2). Parts must sink into each other or keep apart instead of touching face to face. The upgrade
     * parts are left out (they show one at a time). Cubes turned about one axis are checked too (their faces are worked out
     * in space; a turn about x keeps the two side faces in planes along the axes); cubes turned about two or three axes are
     * left out. Overlap is judged by the faces' bounding rectangles in their plane, so it may report a near miss.
     */
    /**
     * Parts that touch face to face, or share a side plane, flicker in the game (both faces are drawn at the same depth).
     * This grows the smaller cube of each such pair by a tenth of a pixel (inflate), again until no pair is left, so the
     * parts sink a hair into each other. The texture is not touched: inflate draws a cube bigger than its texture size.
     */
    function separateFaces(spec) {
        const byName = {};
        spec.bones.forEach(b => b.cubes.forEach((c, i) => { byName[b.name + '#' + i] = c; }));
        const volume = c => c.s[0] * c.s[1] * c.s[2];
        for (let round = 0; round < 8; round++) {
            const found = coplanarFaces(spec);
            if (!found.length) {
                return;
            }
            const grown = new Set();
            for (const line of found) {
                const [a, b] = line.split(' at ')[0].split(' / ').map(n => byName[n]);
                if (grown.has(a) || grown.has(b)) {
                    continue;
                }
                const small = volume(a) <= volume(b) ? a : b;
                small.inflate = Math.round(((small.inflate || 0) + 0.1) * 100) / 100;
                grown.add(small);
            }
        }
    }

    function coplanarFaces(spec) {
        const faces = [];
        const DEG = Math.PI / 180;
        for (const bone of spec.bones) {
            if (/^(slot_|upgrade_|jetpack_)/.test(bone.name)) {
                continue;
            }
            bone.cubes.forEach((c, i) => {
                const r = c.rot || [0, 0, 0];
                const axes = [0, 1, 2].filter(k => Math.abs(r[k]) > 1e-6);
                if (axes.length > 1) {
                    return;
                }
                // geo coordinates have x mirrored against Blockbench's, which turns the y and z rotations the other way
                const turn = axes.length ? axes[0] : -1;
                const angle = turn < 0 ? 0 : (turn === 0 ? r[0] : -r[turn]) * DEG;
                const pv = c.pivot || [0, 0, 0];
                const move = q => {
                    if (turn < 0) return q;
                    const [a, b] = [0, 1, 2].filter(k => k !== turn);
                    const x = q[a] - pv[a], y = q[b] - pv[b];
                    const out = q.slice();
                    // a right-handed turn about the axis; for y the pair is (x, z) and the sense flips
                    const s = turn === 1 ? -Math.sin(angle) : Math.sin(angle), co = Math.cos(angle);
                    out[a] = pv[a] + x * co - y * s;
                    out[b] = pv[b] + x * s + y * co;
                    return out;
                };
                const inf = c.inflate || 0; // a cube drawn bigger or smaller than its texture size
                const lo = c.o.map(v => v - inf), hi = [0, 1, 2].map(k => c.o[k] + c.s[k] + inf);
                for (let axis = 0; axis < 3; axis++) {
                    const [u, v] = [0, 1, 2].filter(k => k !== axis);
                    for (const side of [lo[axis], hi[axis]]) {
                        const corners = [[lo[u], lo[v]], [hi[u], lo[v]], [hi[u], hi[v]], [lo[u], hi[v]]].map(([a, b]) => {
                            const q = [0, 0, 0];
                            q[axis] = side; q[u] = a; q[v] = b;
                            return move(q);
                        });
                        const e1 = [0, 1, 2].map(k => corners[1][k] - corners[0][k]), e2 = [0, 1, 2].map(k => corners[3][k] - corners[0][k]);
                        let n = [e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0]];
                        const len = Math.hypot(...n);
                        if (len < 1e-9) continue;
                        n = n.map(x => x / len);
                        // the normal made to point into the positive half, so that both sides of a plane compare equal
                        const lead = [0, 1, 2].find(k => Math.abs(n[k]) > 1e-6);
                        if (n[lead] < 0) n = n.map(x => -x);
                        faces.push({name: bone.name + '#' + i, n, d: n[0] * corners[0][0] + n[1] * corners[0][1] + n[2] * corners[0][2], corners});
                    }
                }
            });
        }
        const out = [];
        const EPS = 0.001;
        for (let i = 0; i < faces.length; i++) {
            for (let j = i + 1; j < faces.length; j++) {
                const a = faces[i], b = faces[j];
                if (a.name === b.name || Math.abs(a.d - b.d) > EPS || Math.abs(a.n[0] * b.n[0] + a.n[1] * b.n[1] + a.n[2] * b.n[2]) < 1 - 1e-6) {
                    continue;
                }
                // a basis in the plane, and the bounding rectangles of both faces in it
                const ref = Math.abs(a.n[0]) < 0.9 ? [1, 0, 0] : [0, 1, 0];
                let e = [a.n[1] * ref[2] - a.n[2] * ref[1], a.n[2] * ref[0] - a.n[0] * ref[2], a.n[0] * ref[1] - a.n[1] * ref[0]];
                const el = Math.hypot(...e);
                e = e.map(x => x / el);
                const f = [a.n[1] * e[2] - a.n[2] * e[1], a.n[2] * e[0] - a.n[0] * e[2], a.n[0] * e[1] - a.n[1] * e[0]];
                const box = face => {
                    const us = face.corners.map(q => q[0] * e[0] + q[1] * e[1] + q[2] * e[2]), vs = face.corners.map(q => q[0] * f[0] + q[1] * f[1] + q[2] * f[2]);
                    return [Math.min(...us), Math.max(...us), Math.min(...vs), Math.max(...vs)];
                };
                const A = box(a), B = box(b);
                if (Math.min(A[1], B[1]) - Math.max(A[0], B[0]) > EPS && Math.min(A[3], B[3]) - Math.max(A[2], B[2]) > EPS) {
                    const axis = [0, 1, 2].find(k => Math.abs(a.n[k]) > 0.999);
                    out.push(a.name + ' / ' + b.name + ' at ' + (axis === undefined ? 'tilted plane d=' + a.d.toFixed(2) : 'xyz'[axis] + '=' + (Math.round(a.d * 1000) / 1000)));
                }
            }
        }
        return out;
    }

    function build(id) {
        const spec = SPECS[id];
        if (!spec) {
            throw new Error('Unknown model ' + id);
        }
        if (Format.id !== 'geckolib_model') {
            throw new Error('Activate a GeckoLib project first');
        }
        clearProject();
        Project.name = spec.projectName || id;
        Project.model_identifier = id;
        Project.geckolib_modid = 'projectrebirth';
        Project.geckolib_model_type = spec.weapon ? 'Item' : spec.block ? 'Block' : 'Entity';
        Project.box_uv = true;
        Project.visible_box = spec.visibleBox || (spec.res === 128 ? [3.5, 4, 2] : [2, 3, 1.5]);

        if (spec.separateFaces) {
            separateFaces(spec);
        }
        if (spec.noCoplanarFaces) {
            const found = coplanarFaces(spec);
            if (found.length) {
                throw new Error(found.length + ' coplanar faces: ' + found.slice(0, 12).join('; '));
            }
        }
        const cubes = allCubes(spec);
        // the texture may have grown for the parts added later; everything else keeps its place
        spec.texRes = pack(cubes, spec.res);
        Project.texture_width = spec.texRes;
        Project.texture_height = spec.texRes;
        const canvas = paintTexture(spec, cubes);
        // no faces showing the empty parts of the texture (see textureHoles); older models that have them are listed in
        // KNOWN_HOLES until they are fixed, every other model must have none
        const holes = textureHoles(cubes, canvas, spec);
        if (holes.length && !KNOWN_HOLES.has(id)) {
            throw new Error(holes.length + ' faces show holes in the texture (make the sizes whole, thin parts by inflate): ' + holes.slice(0, 10).join('; '));
        }
        let image = canvas;
        if (spec.outputTextureSize) {
            image = document.createElement('canvas');
            image.width = image.height = spec.outputTextureSize;
            const ctx = image.getContext('2d');
            ctx.imageSmoothingEnabled = false;
            ctx.drawImage(canvas, 0, 0, image.width, image.height);
        }
        const texture = new Texture({name: id + '.png'}).fromDataURL(image.toDataURL('image/png')).add(false);

        const groups = {};
        for (const b of jointedBones(spec)) {
            const group = new Group({name: b.name, origin: [-b.pivot[0], b.pivot[1], b.pivot[2]]});
            group.addTo(b.parent ? groups[b.parent] : undefined).init();
            groups[b.name] = group;
            b.cubes.forEach((c, i) => {
                const data = {
                    name: b.name + '_' + i,
                    from: [-(c.o[0] + c.s[0]), c.o[1], c.o[2]],
                    to: [-c.o[0], c.o[1] + c.s[1], c.o[2] + c.s[2]],
                    box_uv: true,
                    uv_offset: [c.uv[0], c.uv[1]],
                    autouv: 0
                };
                if (c.inflate) {
                    data.inflate = c.inflate;
                }
                const cube = new Cube(data);
                if (c.rot) {
                    cube.rotation = [c.rot[0], c.rot[1], c.rot[2]];
                    cube.origin = [-c.pivot[0], c.pivot[1], c.pivot[2]];
                } else {
                    cube.origin = [-b.pivot[0], b.pivot[1], b.pivot[2]];
                }
                cube.addTo(group).init();
                cube.applyTexture(texture, true);
            });
        }
        addAnimations(spec);
        Canvas.updateAll();
        return {id, cubes: Cube.all.length, bones: Group.all.length, animations: Animation.all.length, textures: Texture.all.length};
    }

    /** Writes the texture(s) and the editable project next to the mod's other files. */
    function save(id) {
        const spec = SPECS[id];
        const texture = Texture.all[0];
        const data = texture.canvas || texture.img;
        const write = (path, canvas) => fs.writeFileSync(path, Buffer.from(canvas.toDataURL('image/png').split(',')[1], 'base64'));
        const source = document.createElement('canvas');
        const size = spec.outputTextureSize || spec.texRes || spec.res;
        source.width = source.height = size;
        source.getContext('2d').drawImage(data, 0, 0, size, size);
        write(ASSETS + (spec.weapon ? 'textures/item/weapon/' : spec.block ? 'textures/block/' : 'textures/entity/') + id + '.png', source);
        if (spec.wrecked) {
            write(ASSETS + 'textures/entity/' + id + '_wrecked.png', wreckedFrom(source, spec.seed + 1));
        }
        fs.mkdirSync(ROOT + 'blockbench', {recursive: true});
        fs.writeFileSync(ROOT + 'blockbench/' + id + '.bbmodel', Codecs.project.compile());
        return {saved: id};
    }

    // ------------------------------------------------------------------ upgrades

    // Bones of the upgrades, added after everything else so that the paint of the accepted models stays the same. The code
    // shows them by what is installed. All plates are light grey: the renderer draws them in the colour of their material.
    const PLATE = {c: '#dcdfe3', n: 0.03};
    const LAMP = {c: '#3a3f46', n: 0.03, f: [[0, 0, 3, 3, '#fff2b0']], edge: false};
    const TANK = {c: '#8a939c', n: 0.03, tp: [[0, 0, 5, 3, '#c9352b']], edge: false};
    const minOf = (cubes, axis) => Math.min(...cubes.map(c => c.o[axis]));
    const maxOf = (cubes, axis) => Math.max(...cubes.map(c => c.o[axis] + c.s[axis]));

    function bodyUpgradeBones(spec) {
        const bone = name => spec.bones.find(b => b.name === name);
        const torso = bone('torso'), arm = bone('right_arm'), leg = bone('right_leg'), head = bone('head');
        const faceHigh = head.cubes.filter(c => c.o[1] <= 27 && c.o[1] + c.s[1] >= 25);
        const knee = spec.joints.knee, elbow = spec.joints.elbow;
        const thigh = leg.cubes.filter(c => c.o[1] + c.s[1] > knee);
        const upperArm = arm.cubes.filter(c => c.o[1] < 21);
        const armPlate = C([minOf(upperArm, 0) - 1, elbow + 0.5, -2], [1, 3.5, 4], PLATE);
        const legPlate = C([-3.5, knee + 1, minOf(thigh, 2) - 1], [3, 4, 1], PLATE);
        const back = maxOf(torso.cubes, 2);
        const jets = {c: '#3a3f46', n: 0.03, bt: [[0, 0, 2, 2, '#ff8a24']], edge: false};
        const nozzle = C([-2.5, 12.5, back + 0.25], [2, 2, 1.5], jets);
        // The sealing module (1.3.0): a full face mask with two lenses, a valve and a yellow filter on each side.
        const face = minOf(faceHigh, 2);
        const lens = '#55c8ff';
        const mask = C([-3, 24.5, face - 1], [6, 5, 1], {c: '#2b3038', n: 0.03, edge: false,
            f: [[0, 0, 6, 1, '#4a525c'], [1, 1, 1, 1, lens], [4, 1, 1, 1, lens], [2, 3, 2, 2, '#0b0e12']]});
        const filter = C([-5, 24.5, face - 1.5], [2, 2.5, 2], {c: '#e0b33a', n: 0.04, edge: false, f: [[0, 1, 2, 1, '#6b5a1a']]});
        spec.bones.push(
            {name: 'upgrade_plating_torso', parent: 'torso', pivot: torso.pivot, cubes: [C([-3.5, 15, minOf(torso.cubes, 2) - 1], [7, 6, 1], PLATE)]},
            {name: 'upgrade_plating_right_arm', parent: 'right_arm', pivot: arm.pivot, cubes: [armPlate]},
            {name: 'upgrade_plating_left_arm', parent: 'left_arm', pivot: bone('left_arm').pivot, cubes: [mirror(armPlate)]},
            {name: 'upgrade_plating_right_leg', parent: 'right_leg', pivot: leg.pivot, cubes: [legPlate]},
            {name: 'upgrade_plating_left_leg', parent: 'left_leg', pivot: bone('left_leg').pivot, cubes: [mirror(legPlate)]},
            {name: 'upgrade_seal', parent: 'head', pivot: head.pivot, cubes: [mask, filter, mirror(filter)]},
            {name: 'upgrade_jetpack', parent: 'torso', pivot: torso.pivot, cubes: [
                C([-3, 14.5, back], [6, 7.5, 2], {c: '#59616b', n: 0.04, k: [[1, 1, 4, 1, '#ff8a24'], [1, 3, 4, 3, '#20262e']]}),
                nozzle, mirror(nozzle)]},
            {name: 'jetpack_nozzle_right', parent: 'upgrade_jetpack', pivot: [-1.5, 12.5, back + 1], cubes: []},
            {name: 'jetpack_nozzle_left', parent: 'upgrade_jetpack', pivot: [1.5, 12.5, back + 1], cubes: []}
        );
        // 1.5.0: the extra battery (a cell on the front of the belt, with a yellow band), the cooling module (finned radiators
        // on both sides of the jetpack's place on the back) and the electronics shielding (a copper mesh plate on the upper back).
        const front = minOf(torso.cubes, 2);
        const cell = C([-1.5, 12.5, front - 1], [3, 1.5, 1], {c: '#2b3038', n: 0.03, edge: false, f: [[0, 0, 3, 1, '#e0a800'], [1, 0, 1, 1, '#ffd54f']]}, {late: true});
        const fins = C([-4, 16, back], [1, 4.5, 0.5], {c: '#9aa5ad', n: 0.03, edge: false,
            k: [[0, 1, 1, 1, '#5d666d'], [0, 3, 1, 1, '#4fc3f7']]}, {late: true});
        const mesh = C([-2.5, 22.3, back], [5, 1.5, 1], {c: '#3a3f44', n: 0.03, edge: false,
            k: [[0, 0, 5, 1, '#d9894a'], [0, 0, 1, 1, '#d9894a'], [2, 0, 1, 1, '#d9894a'], [4, 0, 1, 1, '#d9894a']]}, {late: true});
        // 1.6.0, block F: the sensor module, a pod with a green lens on the right side of the head and a short antenna on it
        const headSide = minOf(head.cubes.filter(c => c.s[0] >= 4), 0);
        // small: the textures of the bodies (64 by 64) have little room left; the antenna shares the pod's texture
        const pod = C([headSide - 1, 26, -0.5], [1, 2, 1], {c: '#3a3f46', n: 0.03, edge: false,
            sd: [[0, 0, 1, 1, '#5fbf3a']], f: [[0, 0, 1, 1, '#b6f28a']]}, {late: true, latest: true});
        const rod = Object.assign(C([headSide - 1, 28, -0.5], [1, 2, 1], pod.p, {late: true, latest: true}), {share: pod});
        spec.bones.push(
            {name: 'upgrade_sensor', parent: 'head', pivot: head.pivot, cubes: [pod, rod]},
            {name: 'upgrade_battery', parent: 'torso', pivot: torso.pivot, cubes: [cell]},
            {name: 'upgrade_cooling', parent: 'torso', pivot: torso.pivot, cubes: [fins, mirror(fins)]},
            {name: 'upgrade_shielding', parent: 'torso', pivot: torso.pivot, cubes: [mesh]}
        );
        // 1.7.0, block E: the combat android, a body run by an AI core. A visor across the eyes and an antenna with the core's
        // light on top of the head, right side. Both are painted near white: the renderer tints them in the faction colour and lets them glow.
        const NEW = {late: true, latest: true, newest: true};
        const visorWidth = Math.max(4, Math.round(-2 * (headSide + 1)));
        const crown = maxOf(head.cubes, 1);
        const eyes = spec.eyes !== undefined ? spec.eyes : crown - 5;
        // two halves sharing one texture area: the textures of the bodies have little room left
        const half = visorWidth / 2;
        const visor = C([-half, eyes + (spec.visorHeight === 1 ? 0.5 : 0), face - 1.25], [half, spec.visorHeight || 2, 1], {c: '#e6eef5', n: 0.02, edge: false,
            f: [[0, 0, half, 1, '#ffffff']]}, NEW);
        const stem = C([headSide + 1, crown, 1], [1, 3, 1], {c: '#4a525c', n: 0.03, edge: false}, NEW);
        const tip = C([headSide + 1, crown + 3, 1], [1, 1, 1], {c: '#ffffff', n: 0, edge: false}, NEW);
        spec.bones.push(
            {name: 'android_visor', parent: 'head', pivot: head.pivot, cubes: [visor, mirror(visor)]},
            {name: 'android_core', parent: 'head', pivot: head.pivot, cubes: [stem]},
            {name: 'android_core_tip', parent: 'android_core', pivot: head.pivot, cubes: [tip]}
        );
    }

    function armorUpgradeBones(spec) {
        const bone = name => spec.bones.find(b => b.name === name);
        const torso = bone('torso'), head = bone('head'), arm = bone('right_arm'), leftArm = bone('left_arm'), leg = bone('right_leg'), leftLeg = bone('left_leg');
        const hull = torso.cubes.reduce((best, c) => (c.s[0] * c.s[1] > best.s[0] * best.s[1] ? c : best));
        // an armor with a chest hatch carries its chest upgrades on the hatch, so they open with it
        const door = bone('chest_door');
        // (the worker of 1.5.2 keeps them on the sill of its cab: its door is the window)
        const chest = door && !spec.slotFrame ? {parent: 'chest_door', pivot: door.pivot} : {parent: 'torso', pivot: torso.pivot};
        // a thin part on top (an antenna) does not count: the lamp stands on the helmet itself, sunk 0.2 into it
        const crown = spec.noCoplanarFaces ? head.cubes.filter(c => c.s[0] >= 2 && c.s[2] >= 2) : head.cubes;
        const front = spec.slotFrame ? spec.slotFrame.front : minOf(door ? door.cubes : torso.cubes, 2), back = maxOf(torso.cubes, 2),
            top = maxOf(crown, 1) - (spec.noCoplanarFaces ? 0.2 : 0);
        // the worker (1.5.2) is a glass cab: its upgrades sit low on the sill and the back, not on the window
        const hullY = spec.slotFrame ? spec.slotFrame.hullY : hull.o[1];
        const shoulder = arm.cubes[0], upper = arm.cubes[1];
        const elbow = spec.joints.elbow, knee = spec.joints.knee;
        const lowLeg = leg.cubes.filter(c => c.o[1] + c.s[1] > knee);
        const main = leg.cubes[0];
        const armPlate = C([upper.o[0] - 1, elbow + 1, upper.o[2]], [1, shoulder.o[1] - elbow - 2, upper.s[2]], PLATE, {uv: ARM_UV.plate});
        const armLamp = C([shoulder.o[0] + shoulder.s[0] / 2 - 1.5, shoulder.o[1] + shoulder.s[1], -1.5], [3, 2, 3], LAMP);
        const legPlate = C([main.o[0] + 1, knee + 1, minOf(lowLeg, 2) - 1], [main.s[0] - 2, 5, 1], PLATE);
        const legTank = C([main.o[0] + main.s[0] / 2 - 1.5, knee + 1, maxOf(lowLeg, 2)], [3, 4, 2], TANK);
        const part = (name, parent, pivot, cubes) => ({name, parent, pivot, cubes});
        spec.bones.push(
            part('slot_head_floodlight', 'head', head.pivot, [C([-1.5, top, -2.5], [3, 2, 3], LAMP)]),
            part('slot_chest_plating', chest.parent, chest.pivot, [C([-5, hullY + 3, front - 1], [10, 8, 1], PLATE)]),
            part('slot_chest_floodlight', chest.parent, chest.pivot, [C([-1.5, hullY + 8, front - 1.5], [3, 3, 1.5], LAMP)]),
            part('slot_back_air', 'torso', torso.pivot, [C([-2.5, hullY + 2, back], [5, 8, 3], TANK)]),
            // The mount of the banner: its pole stands on the back, and the banner rises 14 pixels above the armor.
            part('slot_back_banner', 'torso', [0, top + 14 - 32 * 2 / 3, back], []),
            part('slot_right_arm_plating', 'right_arm', arm.pivot, [armPlate]),
            part('slot_left_arm_plating', 'left_arm', leftArm.pivot, [mirror(armPlate)]),
            part('slot_right_arm_floodlight', 'right_arm', arm.pivot, [armLamp]),
            part('slot_left_arm_floodlight', 'left_arm', leftArm.pivot, [mirror(armLamp)]),
            part('slot_right_leg_plating', 'right_leg', leg.pivot, [legPlate]),
            part('slot_left_leg_plating', 'left_leg', leftLeg.pivot, [mirror(legPlate)]),
            part('slot_right_leg_air', 'right_leg', leg.pivot, [legTank]),
            part('slot_left_leg_air', 'left_leg', leftLeg.pivot, [mirror(legTank)])
        );
        // 1.5.0: the EMI screen, a dark plate with a violet grid, low on the chest or high on the back
        const screen = {c: '#2e3338', n: 0.03, edge: false,
            f: [[1, 0, 1, 2, '#a970ff'], [4, 0, 1, 2, '#a970ff'], [7, 0, 1, 2, '#a970ff']],
            k: [[1, 0, 1, 2, '#a970ff'], [4, 0, 1, 2, '#a970ff'], [7, 0, 1, 2, '#a970ff']]};
        spec.bones.push(
            part('slot_chest_emi', chest.parent, chest.pivot, [C([-4.5, hullY + 0.5, front - 1], [9, 2.5, 1], screen, {late: true})]),
            part('slot_back_emi', 'torso', torso.pivot, [C([-4.5, hullY + 10.5, back], [9, 2, 1], screen, {late: true})])
        );
        // 1.6.0, block F: the sensor unit, a box with two green lenses on the right side of the helmet and an antenna on top of it
        const helmetSide = minOf(crown, 0);
        const lenses = {c: '#343a42', n: 0.03, edge: false, f: [[0, 1, 1, 1, '#5fbf3a'], [2, 1, 1, 1, '#5fbf3a']], sd: [[1, 1, 1, 1, '#b6f28a']]};
        spec.bones.push(
            part('slot_head_sensor', 'head', head.pivot, [C([helmetSide - 1.75, top - 4, -1.5], [2, 3, 3], lenses, {late: true, latest: true}),
                C([helmetSide - 1.25, top - 1, -0.5], [1, 4, 1], {c: '#8c97a3', n: 0.02, edge: false, tp: [[0, 0, 1, 1, '#ff4a3d']]}, {late: true, latest: true})])
        );
    }

    for (const spec of Object.values(SPECS)) {
        (spec.armTable ? armorUpgradeBones : bodyUpgradeBones)(spec);
    }

    // ------------------------------------------------------------------ weapons

    // Sized for the fists of power armor. The barrel points at -Z, the grip is at the origin. See docs/MODEL_SPEC.md for the bones.
    const GUN = '#4c5359', GUN_DARK = '#25282c', GUN_STEEL = '#8b9299', GUN_OLIVE = '#5f6b3e', GUN_AMBER = '#e0a020', RUBBER = '#1b1d20';
    const FLASH = {c: '#ffe9a0', n: 0.02, edge: false, f: [[1, 1, 1, 1, '#ffffff']], k: [[1, 1, 1, 1, '#ffffff']], sd: [[1, 1, 2, 1, '#ffffff']]};

    function weaponSpec(seed, parts, animations) {
        const bones = [{name: 'gun', parent: undefined, pivot: [0, 0, 0], cubes: parts.body}];
        const child = (name, pivot, cubes) => bones.push({name, parent: 'gun', pivot, cubes: cubes || []});
        child('magazine', parts.magazine.pivot, parts.magazine.cubes);
        child('bolt', parts.bolt.pivot, parts.bolt.cubes);
        child('trigger', [0, -1, 1], [C([-0.5, -1.5, 0.5], [1, 1.5, 1], {c: GUN_STEEL, n: 0.03, edge: false})]);
        child('sight', parts.sight.pivot, parts.sight.cubes);
        child('muzzle', parts.muzzle);
        bones.push({name: 'muzzle_flash', parent: 'muzzle', pivot: parts.muzzle, cubes: [
            C([parts.muzzle[0] - 1.5, parts.muzzle[1] - 1.5, parts.muzzle[2] - 5], [3, 3, 5], FLASH),
            C([parts.muzzle[0] - 2.5, parts.muzzle[1] - 0.5, parts.muzzle[2] - 3], [5, 1, 1], FLASH),
            C([parts.muzzle[0] - 0.5, parts.muzzle[1] - 2.5, parts.muzzle[2] - 3], [1, 5, 1], FLASH)]});
        child('ejection_port', parts.ejection);
        return {res: 64, seed, weapon: true, bones, animations};
    }

    const still = (x, y, z) => [x, y, z];

    /** Reloads with a magazine: out with it, in with a new one, then the bolt. Length matches the default server time. */
    function magazineAnimations(reload, boltTravel, kick) {
        const out = -10;
        return {
            'animation.weapon.idle': {length: 4, loop: 'loop', bones: {gun: {r: steps(4, [still(0, 0, 0), still(0.5, 0, 0.3), still(0, 0, 0)])}}},
            'animation.weapon.aim': {length: 0.2, loop: 'hold', bones: {gun: {r: {'0.000': still(0, 0, 0), '0.200': still(0, 0, 0)}}}},
            'animation.weapon.shot': {length: 0.15, loop: 'once', bones: {
                gun: {p: {'0.000': still(0, 0, 0), '0.050': still(0, 0.1, kick), '0.150': still(0, 0, 0)}, r: {'0.000': still(0, 0, 0), '0.050': still(1.5, 0, 0), '0.150': still(0, 0, 0)}},
                bolt: {p: {'0.000': still(0, 0, 0), '0.050': still(0, 0, boltTravel), '0.150': still(0, 0, 0)}},
                trigger: {r: {'0.000': still(0, 0, 0), '0.050': still(-15, 0, 0), '0.150': still(0, 0, 0)}}}},
            'animation.weapon.reload': {length: reload, loop: 'hold', bones: {
                gun: {r: {'0.000': still(0, 0, 0), '0.300': still(6, 0, 18), [(reload - 0.4).toFixed(3)]: still(6, 0, 18), [reload.toFixed(3)]: still(0, 0, 0)}},
                magazine: {p: {'0.000': still(0, 0, 0), '0.300': still(0, -1, 0), '0.550': still(0, out, 0), [(reload - 1.1).toFixed(3)]: still(0, out, 0), [(reload - 0.8).toFixed(3)]: still(0, 0, 0), [reload.toFixed(3)]: still(0, 0, 0)}},
                bolt: {p: {'0.000': still(0, 0, 0), [(reload - 0.6).toFixed(3)]: still(0, 0, 0), [(reload - 0.4).toFixed(3)]: still(0, 0, boltTravel), [(reload - 0.25).toFixed(3)]: still(0, 0, 0), [reload.toFixed(3)]: still(0, 0, 0)}}}},
            'animation.weapon.empty': {length: 0.2, loop: 'once', bones: {trigger: {r: {'0.000': still(0, 0, 0), '0.060': still(-20, 0, 0), '0.200': still(0, 0, 0)}}}}
        };
    }

    SPECS.assault_rifle = weaponSpec(901, {
        body: [
            C([-1.5, 0, -6], [3, 4, 14], {c: GUN, f: [[0, 0, 3, 1, GUN_STEEL]], sd: [[1, 1, 3, 2, GUN_DARK], [7, 1, 5, 1, GUN_DARK]], tp: [[1, 1, 1, 12, GUN_DARK]]}),
            C([-1.5, 0.5, -14], [3, 3, 8], {c: GUN_OLIVE, sd: [[1, 1, 6, 1, GUN_DARK]], bt: [[1, 1, 1, 6, GUN_DARK]]}),
            C([-0.5, 1.5, -19], [1, 1, 5], {c: GUN_DARK, n: 0.04, edge: false}),
            C([-1, -4, 3], [2, 4, 2], {c: RUBBER, n: 0.06, sd: [[0, 1, 2, 1, GUN]]}),
            C([-1, 0.5, 8], [2, 3, 4], {c: GUN_DARK, n: 0.05}),
            C([-1.5, -0.5, 12], [3, 5, 1], {c: GUN_OLIVE})
        ],
        magazine: {pivot: [0, 0, -2], cubes: [C([-1, -6, -4], [2, 6, 3], {c: GUN_DARK, n: 0.05, sd: [[1, 1, 1, 4, GUN_AMBER]]})]},
        bolt: {pivot: [-2.5, 2.5, 0], cubes: [C([-2.5, 2, -1], [1, 1, 3], {c: GUN_STEEL, n: 0.03, edge: false})]},
        sight: {pivot: [0, 4, -2], cubes: [
            C([-1, 4, -4], [2, 1, 7], {c: GUN_DARK, n: 0.04, tp: [[0, 1, 2, 1, GUN_STEEL], [0, 3, 2, 1, GUN_STEEL], [0, 5, 2, 1, GUN_STEEL]]}),
            C([-0.5, 5, -3], [1, 1.5, 1], {c: GUN_AMBER, n: 0.02, edge: false})]},
        muzzle: [0, 2, -19],
        ejection: [-2, 3, 1]
    }, magazineAnimations(2.5, 2.5, 0.8));

    SPECS.battle_rifle = weaponSpec(902, {
        body: [
            C([-1.5, 0, -7], [3, 4, 16], {c: GUN_OLIVE, sd: [[1, 1, 5, 2, GUN_DARK], [9, 1, 6, 1, GUN_DARK]], tp: [[1, 1, 1, 14, GUN_DARK]]}),
            C([-1, 0.5, -16], [2, 3, 9], {c: GUN, sd: [[1, 1, 7, 1, GUN_DARK]]}),
            C([-0.5, 1.5, -26], [1, 1, 10], {c: GUN_DARK, n: 0.04, edge: false}),
            C([-1, 0.5, -27], [2, 3, 2], {c: GUN, n: 0.04, f: [[0, 1, 2, 1, RUBBER]]}),
            C([-1, -4, 3], [2, 4, 2], {c: RUBBER, n: 0.06, sd: [[0, 1, 2, 1, GUN_OLIVE]]}),
            C([-1, 0, 9], [2, 4, 5], {c: GUN_OLIVE, sd: [[1, 1, 3, 2, GUN_DARK]]}),
            C([-1.5, -1, 14], [3, 6, 1], {c: GUN_DARK, n: 0.05})
        ],
        magazine: {pivot: [0, 0, -2], cubes: [C([-1, -4, -4], [2, 4, 4], {c: GUN_DARK, n: 0.05, sd: [[1, 1, 2, 1, GUN_AMBER]]})]},
        bolt: {pivot: [-2.5, 2.5, 2], cubes: [C([-2.5, 2, 1], [1, 1, 3], {c: GUN_STEEL, n: 0.03, edge: false})]},
        sight: {pivot: [0, 4, -2], cubes: [
            C([-0.5, 4, -3], [1, 1, 1], {c: GUN_DARK, n: 0.04, edge: false}),
            C([-0.5, 4, 2], [1, 1, 1], {c: GUN_DARK, n: 0.04, edge: false}),
            C([-1, 5, -6], [2, 2, 11], {c: GUN_DARK, n: 0.04, f: [[0, 0, 2, 2, '#7fe8ff']], k: [[0, 0, 2, 2, '#3a7a8a']], sd: [[1, 0, 2, 1, GUN_AMBER]]})]},
        muzzle: [0, 2, -27],
        ejection: [-2, 3, 2]
    }, magazineAnimations(2.5, 3, 1.4));

    /** A shotgun loads shell by shell, and pumps after a shot. The reload plays once per shell. */
    SPECS.combat_shotgun = weaponSpec(903, {
        body: [
            C([-2, 0, -5], [4, 4, 12], {c: GUN_DARK, n: 0.05, sd: [[1, 1, 4, 2, GUN], [6, 1, 5, 1, GUN_AMBER]], tp: [[1, 1, 2, 10, GUN]]}),
            C([-1, 2, -20], [2, 2, 15], {c: GUN, n: 0.04, f: [[0, 0, 2, 2, RUBBER]], sd: [[1, 0, 13, 1, GUN_STEEL]]}),
            C([-1, 0, -17], [2, 2, 12], {c: GUN_DARK, n: 0.05, edge: false}),
            C([-1, -4, 3], [2, 4, 2], {c: RUBBER, n: 0.06}),
            C([-1, 0.5, 7], [2, 3, 3], {c: GUN, n: 0.05}),
            C([-1.5, -0.5, 10], [3, 5, 1], {c: RUBBER, n: 0.06})
        ],
        magazine: {pivot: [0, -0.5, -8], cubes: [C([-0.5, -1, -9], [1, 1, 2.5], {c: '#c9352b', n: 0.03, k: [[0, 0, 1, 1, GUN_AMBER]], edge: false})]},
        bolt: {pivot: [0, 0, -10], cubes: [C([-1.5, -0.5, -14], [3, 2, 6], {c: GUN_OLIVE, sd: [[1, 0, 1, 2, GUN_DARK], [3, 0, 1, 2, GUN_DARK]], bt: [[1, 1, 1, 4, GUN_DARK]]})]},
        sight: {pivot: [0, 4, -18], cubes: [C([-0.5, 4, -19], [1, 1, 1], {c: GUN_AMBER, n: 0.02, edge: false}), C([-1, 4, 3], [2, 1, 2], {c: GUN_DARK, n: 0.04, edge: false})]},
        muzzle: [0, 3, -20],
        ejection: [-2.5, 3, 1]
    }, {
        'animation.weapon.idle': {length: 4, loop: 'loop', bones: {gun: {r: steps(4, [still(0, 0, 0), still(0.5, 0, 0.3), still(0, 0, 0)])}, magazine: {s: {'0.000': still(0.01, 0.01, 0.01)}}}},
        'animation.weapon.aim': {length: 0.2, loop: 'hold', bones: {magazine: {s: {'0.000': still(0.01, 0.01, 0.01)}}}},
        'animation.weapon.shot': {length: 0.6, loop: 'once', bones: {
            gun: {p: {'0.000': still(0, 0, 0), '0.050': still(0, 0.3, 2), '0.200': still(0, 0, 0)}, r: {'0.000': still(0, 0, 0), '0.050': still(5, 0, 0), '0.250': still(0, 0, 0)}},
            bolt: {p: {'0.000': still(0, 0, 0), '0.250': still(0, 0, 0), '0.400': still(0, 0, 4), '0.550': still(0, 0, 0)}},
            trigger: {r: {'0.000': still(0, 0, 0), '0.050': still(-15, 0, 0), '0.150': still(0, 0, 0)}}}},
        'animation.weapon.reload': {length: 0.8, loop: 'loop', bones: {
            gun: {r: {'0.000': still(4, 0, -14), '0.800': still(4, 0, -14)}},
            magazine: {
                s: {'0.000': still(1, 1, 1), '0.700': still(1, 1, 1), '0.750': still(0.01, 0.01, 0.01), '0.800': still(0.01, 0.01, 0.01)},
                p: {'0.000': still(0, -7, 3), '0.450': still(0, -1, 1), '0.700': still(0, 0, -3), '0.800': still(0, 0, -3)}}}},
        'animation.weapon.empty': {length: 0.2, loop: 'once', bones: {trigger: {r: {'0.000': still(0, 0, 0), '0.060': still(-20, 0, 0), '0.200': still(0, 0, 0)}}}}
    });

    // ------------------------------------------------------------------ guard turret (1.6.0, part B3a)
    // The living version of the turret block: the base stands still, the head turns (bone "head", turned by the code to where
    // the turret looks) and the barrel tilts (bone "barrel"). Same light casing, dark frame and red lamps as the block turret,
    // painted with a coarse grain so it sits with Minecraft's own textures.
    (() => {
        const CASING = {c: '#a3a9b0', n: 0.09};
        const FRAME = {c: '#404044', n: 0.1};
        const RED = {c: '#d0352a', n: 0.04, edge: false};
        const panel = {c: '#a3a9b0', n: 0.09, sd: [[2, 2, 9, 1, '#7c8289']], f: [[1, 3, 10, 1, '#7c8289']]};
        const feet = [[-8, -8], [5, -8], [-8, 5], [5, 5]].map(([x, z]) => C([x, 0, z], [3, 3, 3], FRAME));
        // parts sink a pixel into each other instead of touching face to face, which would flicker
        const base = [...feet,
            C([-6, 1, -6], [12, 5, 12], CASING),
            C([-5, 5, -5], [10, 5, 10], CASING),
            C([-3, 9, -3], [6, 4, 6], CASING),
            C([-4, 12, -4], [8, 3, 8], FRAME),
            C([-2, 14, -2], [4, 7, 4], FRAME)];
        const head = [
            C([-3, 18, -3], [6, 2, 6], FRAME),
            C([-6, 19, -7], [12, 9, 13], panel),
            C([-2, 27, -4], [4, 3, 6], FRAME),
            C([-7, 21, 1], [2, 2, 4], RED),
            C([5, 21, 1], [2, 2, 4], RED),
            C([-3, 20, -9], [6, 6, 3], FRAME)];
        const barrel = [
            C([-2, 21, -23], [4, 4, 15], FRAME),
            // the muzzle: the bore in the middle of its front with a pixel of metal all round
            C([-3, 20, -25], [6, 6, 3], {c: '#404044', n: 0.1, f: [[1, 1, 4, 4, '#1c1c1e'], [2, 2, 2, 2, '#0a0a0b']]})];
        SPECS.guard_turret = {
            res: 128, seed: 1601, noCoplanarFaces: true,
            bones: [
                {name: 'base', parent: undefined, pivot: [0, 0, 0], cubes: base},
                {name: 'head', parent: 'base', pivot: [0, 19, 0], cubes: head},
                {name: 'barrel', parent: 'head', pivot: [0, 23, -8], cubes: barrel},
                {name: 'muzzle', parent: 'barrel', pivot: [0, 23, -25.2], cubes: []}
            ],
            animations: {
                'animation.guard_turret.idle': {length: 2, loop: 'loop', bones: {barrel: {p: {'0.000': [0, 0, 0], '2.000': [0, 0, 0]}}}},
                'animation.guard_turret.shot': {length: 0.2, loop: 'once', bones: {barrel: {p: {'0.000': [0, 0, 0], '0.050': [0, 0, 1.5], '0.200': [0, 0, 0]}}}}
            }
        };
    })();

    // ------------------------------------------------------------------ defence turrets (1.7.0, block G)
    // The player's turrets: the guard turret's shape in service paint (clean light casing, green lamps). The stripes on the sides
    // of the head (bone "stripes", a leaf) are near white: the renderer tints them in the owner's faction colour. The machine gun
    // keeps the long barrel; the rocket turret carries a launcher of four tubes instead (bone "barrel" all the same, so the code
    // tilts both alike).
    (() => {
        const CASING = {c: '#c3c9cf', n: 0.04};
        const FRAME = {c: '#4a4f55', n: 0.05};
        const GREEN = {c: '#5fd06a', n: 0.02, edge: false};
        const STRIPE = {c: '#f2f4f6', n: 0.02, edge: false};
        const panel = {c: '#c3c9cf', n: 0.04, sd: [[2, 2, 9, 1, '#99a0a8']], f: [[1, 3, 10, 1, '#99a0a8']]};
        const feet = [[-8, -8], [5, -8], [-8, 5], [5, 5]].map(([x, z]) => C([x, 0, z], [3, 3, 3], FRAME));
        const base = () => [...feet.map(c => Object.assign({}, c)),
            C([-6, 1, -6], [12, 5, 12], CASING),
            C([-5, 5, -5], [10, 5, 10], CASING),
            C([-3, 9, -3], [6, 4, 6], CASING),
            C([-4, 12, -4], [8, 3, 8], FRAME),
            C([-2, 14, -2], [4, 7, 4], FRAME)];
        const head = () => [
            C([-3, 18, -3], [6, 2, 6], FRAME),
            C([-6, 19, -7], [12, 9, 13], panel),
            C([-2, 27, -4], [4, 3, 6], FRAME),
            C([-7, 21, 1], [2, 2, 4], GREEN),
            C([5, 21, 1], [2, 2, 4], GREEN),
            C([-3, 20, -9], [6, 6, 3], FRAME)];
        const stripes = () => [C([-7, 24, -6], [2, 2, 11], STRIPE), C([5, 24, -6], [2, 2, 11], STRIPE)];
        const animations = {
            'animation.defence_turret.idle': {length: 2, loop: 'loop', bones: {barrel: {p: {'0.000': [0, 0, 0], '2.000': [0, 0, 0]}}}},
            'animation.defence_turret.shot': {length: 0.2, loop: 'once', bones: {barrel: {p: {'0.000': [0, 0, 0], '0.050': [0, 0, 1.5], '0.200': [0, 0, 0]}}}},
            // 1.7.1, block I: shut down, the head tips forward and to a side (the code turns it and lowers the barrel); a wreck slips
            // half off its ring
            'animation.defence_turret.shutdown': {length: 1.2, loop: 'hold', ease: 'easeOutBounce', bones: {
                head: {r: {'0.000': [0, 0, 0], '1.200': [10, 0, 7]}, p: {'0.000': [0, 0, 0], '1.200': [0, -0.5, 0]}}}},
            'animation.defence_turret.wrecked': {length: 1.0, loop: 'hold', ease: 'easeOutBounce', bones: {
                head: {r: {'0.000': [0, 0, 0], '1.000': [22, 0, 24]}, p: {'0.000': [0, 0, 0], '1.000': [-1.5, -3, 0]}},
                stripes: {p: {'0.000': [0, 0, 0], '1.000': [0, -0.2, 0]}}}}
        };
        SPECS.machine_gun_turret = {
            res: 128, seed: 1701, noCoplanarFaces: true,
            bones: [
                {name: 'base', parent: undefined, pivot: [0, 0, 0], cubes: base()},
                {name: 'head', parent: 'base', pivot: [0, 19, 0], cubes: head()},
                {name: 'stripes', parent: 'head', pivot: [0, 19, 0], cubes: stripes()},
                {name: 'barrel', parent: 'head', pivot: [0, 23, -8], cubes: [
                    C([-2, 21, -23], [4, 4, 15], FRAME),
                    C([-3, 20, -25], [6, 6, 3], {c: '#4a4f55', n: 0.05, f: [[1, 1, 4, 4, '#1c1c1e'], [2, 2, 2, 2, '#0a0a0b']]})]},
                {name: 'muzzle', parent: 'barrel', pivot: [0, 23, -25.2], cubes: []}
            ],
            animations
        };
        const BORE = '#141416';
        SPECS.rocket_turret = {
            res: 128, seed: 1702, noCoplanarFaces: true,
            bones: [
                {name: 'base', parent: undefined, pivot: [0, 0, 0], cubes: base()},
                {name: 'head', parent: 'base', pivot: [0, 19, 0], cubes: head()},
                {name: 'stripes', parent: 'head', pivot: [0, 19, 0], cubes: stripes()},
                {name: 'barrel', parent: 'head', pivot: [0, 23, -8], cubes: [
                    C([-5, 20, -18], [10, 7, 8], {c: '#7d8a6a', n: 0.04, sd: [[1, 1, 6, 1, '#5d6850']],
                        f: [[1, 1, 3, 2, BORE], [6, 1, 3, 2, BORE], [1, 4, 3, 2, BORE], [6, 4, 3, 2, BORE]]}),
                    C([-4, 26, -16], [8, 2, 5], FRAME)]},
                {name: 'muzzle', parent: 'barrel', pivot: [0, 23.5, -18.2], cubes: []}
            ],
            animations
        };
    })();

    // ------------------------------------------------------------------ patrol robot and mech (1.6.0, part B3b)
    // Walking machines of the ruins. The robot: a gun for a right arm held forward, a heavy left fist, a head that turns and
    // tilts (bone "head", turned by the code). The mech: two heavy legs with knees, a torso that turns on the hips (bone
    // "torso", turned by the code), a twin machine gun on the right and a rocket pod on the left shoulder. Whole sizes; parts
    // sink a pixel into each other instead of touching face to face. Coarse grain, like the turret.
    (() => {
        const CASE = {c: '#8a9086', n: 0.09};
        const FRAME = {c: '#3c3e40', n: 0.1};
        const DARK = '#1c1d1f', EDGE = '#6a7068', AMBER = '#e0a030';
        const vent = (x, y, w, rows) => vents(x, y, w, rows, DARK, 2);
        const leg = [
            C([-6, 8, -2], [4, 9, 4], FRAME),
            C([-6.5, 2, -3], [5, 7, 6], Object.assign({}, CASE, {f: [[1, 1, 3, 1, EDGE], [1, 3, 3, 1, EDGE]]})),
            C([-7, 0, -5], [6, 3, 9], Object.assign({}, FRAME, {f: hazard(0, 0, 6, 3, AMBER, DARK, 2)}))];
        const body = [
            C([-5, 15, -3], [10, 4, 6], FRAME),
            C([-7, 18, -4], [14, 10, 8], Object.assign({}, CASE, {f: [[1, 1, 12, 1, EDGE], [5, 3, 4, 4, DARK], [6, 4, 2, 2, AMBER]], sd: vent(2, 2, 4, 3)})),
            C([-5, 19, 3], [10, 8, 3], Object.assign({}, FRAME, {k: vent(1, 1, 8, 3)}))];
        const head = [
            C([-2, 26, -2], [4, 3, 4], FRAME),
            C([-4, 27, -5], [8, 6, 8], Object.assign({}, CASE, {f: [[1, 2, 6, 2, DARK], [2, 2, 1, 2, AMBER], [5, 2, 1, 2, AMBER]], tp: [[1, 1, 6, 1, EDGE]]})),
            C([2, 32, 1], [1, 4, 1], Object.assign({}, FRAME, {edge: false}))];
        const gunArm = [
            C([-14, 23, -3], [8, 6, 6], Object.assign({}, CASE, {tp: hazard(0, 0, 8, 6, AMBER, DARK, 2)})),
            C([-13, 17, -2], [4, 7, 4], FRAME),
            C([-14, 14, -12], [6, 6, 13], Object.assign({}, CASE, {sd: [[2, 1, 9, 1, EDGE], [2, 3, 9, 1, DARK]]})),
            // the muzzle: the bore in the middle of its front with metal all round
            C([-13, 15, -17], [4, 4, 6], {c: '#3c3e40', n: 0.1, f: [[1, 1, 2, 2, '#0a0a0b']]})];
        const fistArm = [
            C([6, 23, -3], [8, 6, 6], Object.assign({}, CASE, {tp: hazard(0, 0, 8, 6, AMBER, DARK, 2)})),
            C([9, 15, -2], [3, 9, 4], FRAME),
            C([7, 8, -3], [6, 8, 6], Object.assign({}, CASE, {f: [[1, 1, 4, 1, EDGE]]})),
            C([7.5, 6, -2.5], [5, 3, 5], FRAME)];
        SPECS.patrol_robot = {
            res: 128, seed: 1602, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                ...limbs('leg', 'root', [-4, 16, 0], leg),
                {name: 'body', parent: 'root', pivot: [0, 16, 0], cubes: body},
                {name: 'head', parent: 'body', pivot: [0, 28, 0], cubes: head},
                {name: 'right_arm', parent: 'body', pivot: [-9, 26, 0], cubes: gunArm},
                {name: 'left_arm', parent: 'body', pivot: [9, 26, 0], cubes: fistArm}
            ],
            animations: {
                'animation.patrol_robot.idle': {length: 3, loop: 'loop', bones: {
                    body: {p: steps(3, [[0, 0, 0], [0, -0.3, 0], [0, 0, 0]])},
                    left_arm: {r: steps(3, [[0, 0, 0], [-3, 0, 0], [0, 0, 0]])}}},
                'animation.patrol_robot.walk': {length: 1.2, loop: 'loop', bones: {
                    right_leg: {r: steps(1.2, [[25, 0, 0], [-25, 0, 0], [25, 0, 0]])},
                    left_leg: {r: steps(1.2, [[-25, 0, 0], [25, 0, 0], [-25, 0, 0]])},
                    left_arm: {r: steps(1.2, [[18, 0, 0], [-18, 0, 0], [18, 0, 0]])},
                    right_arm: {r: steps(1.2, [[-3, 0, 0], [3, 0, 0], [-3, 0, 0]])},
                    body: {p: steps(1.2, [[0, 0, 0], [0, -0.6, 0], [0, 0, 0], [0, -0.6, 0], [0, 0, 0]])}}},
                'animation.patrol_robot.shot': {length: 0.15, loop: 'once', bones: {
                    right_arm: {p: {'0.000': [0, 0, 0], '0.050': [0, 0, 1.5], '0.150': [0, 0, 0]}}}},
                'animation.patrol_robot.melee': {length: 0.5, loop: 'once', bones: {
                    left_arm: {r: {'0.000': [0, 0, 0], '0.150': [-110, 0, 0], '0.250': [-30, 0, 0], '0.500': [0, 0, 0]}}}}
            }
        };
    })();

    (() => {
        const PLATE = {c: '#5f6957', n: 0.08};
        const FRAME = {c: '#34362f', n: 0.1};
        const DARK = '#151613', EDGE = '#495043', LIGHT = '#7b8670', AMBER = '#d89a2a', RED = '#d0352a';
        const P = (o, s, more) => C(o, s, Object.assign({}, PLATE, more));
        const F = (o, s, more) => C(o, s, Object.assign({}, FRAME, more));
        const thigh = [
            F([-15, 24, -4], [7, 6, 8]),
            P([-14, 15, -3], [5, 11, 6], {f: [[1, 1, 4, 1, LIGHT], [1, 4, 4, 1, EDGE]], sd: [[1, 2, 5, 1, EDGE]]})];
        const shin = [
            F([-15, 13, -5], [7, 4, 9]),
            P([-14, 4, -3], [5, 10, 6], {f: [[1, 1, 4, 1, LIGHT], [2, 3, 2, 5, EDGE]]}),
            F([-16, 0, -9], [10, 5, 15], {f: hazard(0, 0, 10, 5, AMBER, DARK, 2)})];
        const hips = [F([-9, 27, -6], [18, 6, 12])];
        const torso = [
            P([-12, 31, -9], [24, 15, 17], {f: [[1, 1, 22, 1, LIGHT], [2, 9, 20, 1, EDGE], [3, 11, 6, 2, AMBER], [15, 11, 6, 2, AMBER]],
                sd: [[2, 2, 13, 1, EDGE], ...vents(3, 5, 10, 4, DARK, 2)], k: vents(4, 3, 16, 5, DARK, 2)}),
            F([-6, 38, -11], [12, 6, 3], {f: [[1, 2, 10, 2, DARK], [2, 2, 3, 2, RED], [7, 2, 3, 2, RED]]}),
            P([-10, 45, -7], [20, 3, 13], {tp: [[1, 1, 18, 1, LIGHT], [1, 11, 18, 1, EDGE]]}),
            F([6, 47, 1], [1, 7, 1], {edge: false}),
            F([-7, 33, 7], [14, 11, 4], {k: vents(1, 1, 12, 5, DARK, 2)})];
        const gun = [
            F([-18, 36, -5], [7, 9, 10]),
            P([-19, 32, -16], [9, 7, 20], {sd: [[2, 1, 16, 1, LIGHT], [2, 4, 16, 1, EDGE]], tp: [[1, 2, 7, 1, EDGE]]}),
            F([-18, 34, -21], [3, 3, 6], {f: [[1, 1, 1, 1, '#050505']], edge: false}),
            F([-14, 34, -21], [3, 3, 6], {f: [[1, 1, 1, 1, '#050505']], edge: false}),
            F([-19, 33, -29], [9, 5, 9], {f: [[1, 1, 2, 2, '#050505'], [5, 1, 2, 2, '#050505']]})];
        const pod = [
            F([11, 39, -4], [5, 6, 8]),
            P([13, 44, -8], [11, 9, 14], {f: [[1, 1, 4, 3, DARK], [6, 1, 4, 3, DARK], [1, 5, 4, 3, DARK], [6, 5, 4, 3, DARK],
                [2, 2, 2, 1, RED], [7, 2, 2, 1, RED], [2, 6, 2, 1, RED], [7, 6, 2, 1, RED]], sd: hazard(1, 6, 12, 2, AMBER, DARK, 2)})];
        const legBones = side => {
            const s = side === 'right' ? 1 : -1;
            const flip = c => (s > 0 ? c : mirror(c));
            return [
                {name: side + '_leg', parent: 'hips', pivot: [-11.5 * s, 29, 0], cubes: thigh.map(flip)},
                {name: side + '_shin', parent: side + '_leg', pivot: [-11.5 * s, 15, 0], cubes: shin.map(flip)}];
        };
        SPECS.mech = {
            res: 256, seed: 1603, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'hips', parent: 'root', pivot: [0, 30, 0], cubes: hips},
                ...legBones('right'), ...legBones('left'),
                {name: 'torso', parent: 'hips', pivot: [0, 32, 0], cubes: torso},
                {name: 'right_gun', parent: 'torso', pivot: [-14, 40, 0], cubes: gun},
                {name: 'left_pod', parent: 'torso', pivot: [14, 44, 0], cubes: pod}
            ],
            animations: {
                'animation.mech.idle': {length: 3, loop: 'loop', bones: {
                    hips: {p: steps(3, [[0, 0, 0], [0, -0.4, 0], [0, 0, 0]])},
                    right_gun: {r: steps(3, [[0, 0, 0], [-2, 0, 0], [0, 0, 0]])}}},
                'animation.mech.walk': {length: 2, loop: 'loop', bones: {
                    right_leg: {r: steps(2, [[20, 0, 0], [-20, 0, 0], [20, 0, 0]])},
                    left_leg: {r: steps(2, [[-20, 0, 0], [20, 0, 0], [-20, 0, 0]])},
                    right_shin: {r: steps(2, [[0, 0, 0], [0, 0, 0], [25, 0, 0], [0, 0, 0], [0, 0, 0]])},
                    left_shin: {r: steps(2, [[25, 0, 0], [0, 0, 0], [0, 0, 0], [0, 0, 0], [25, 0, 0]])},
                    hips: {p: steps(2, [[0, 0, 0], [0, -1, 0], [0, 0, 0], [0, -1, 0], [0, 0, 0]]), r: steps(2, [[0, 0, 2], [0, 0, -2], [0, 0, 2]])}}},
                'animation.mech.shot': {length: 0.12, loop: 'once', bones: {
                    right_gun: {p: {'0.000': [0, 0, 0], '0.040': [0, 0, 2], '0.120': [0, 0, 0]}}}},
                'animation.mech.rockets': {length: 0.6, loop: 'once', bones: {
                    left_pod: {r: {'0.000': [0, 0, 0], '0.100': [-12, 0, 0], '0.600': [0, 0, 0]}, p: {'0.000': [0, 0, 0], '0.100': [0, -1, 1.5], '0.600': [0, 0, 0]}}}},
                'animation.mech.stomp': {length: 1, loop: 'once', bones: {
                    right_leg: {r: {'0.000': [0, 0, 0], '0.500': [-45, 0, 0], '0.600': [8, 0, 0], '1.000': [0, 0, 0]}},
                    right_shin: {r: {'0.000': [0, 0, 0], '0.500': [50, 0, 0], '0.600': [0, 0, 0], '1.000': [0, 0, 0]}},
                    hips: {p: {'0.000': [0, 0, 0], '0.500': [0, 1, 0], '0.600': [0, -2, 0], '1.000': [0, 0, 0]}}}}
            }
        };
        SPECS.mech_rocket = {
            res: 32, seed: 1604, noCoplanarFaces: true,
            bones: [{name: 'rocket', parent: undefined, pivot: [0, 2.5, 0], cubes: [
                C([-1, 1.5, -4], [2, 2, 8], {c: '#c8ccc4', n: 0.06, sd: [[2, 0, 1, 2, RED]], tp: [[2, 0, 1, 2, RED]]}),
                C([-0.5, 2, -5], [1, 1, 2], {c: RED, n: 0.05, edge: false}),
                C([-2, 2, 1.5], [4, 1, 2], {c: '#34362f', n: 0.08, edge: false}),
                C([-0.5, 0.5, 1], [1, 4, 2], {c: '#34362f', n: 0.08, edge: false})]}],
            animations: {'animation.mech_rocket.idle': {length: 1, loop: 'loop', bones: {rocket: {r: {'0.000': [0, 0, 0], '1.000': [0, 0, 360]}}}}}
        };
    })();

    // ------------------------------------------------------------------ mutants (1.6.0, part B3c)
    // Creatures of the contaminated lands: the mutated hound (low, bony, raw flesh), the glowing ghoul (thin, hunched, long arms,
    // green sores that glow: the glow mask keeps only the GLOW colour of its texture) and the brute (short legs, huge arms and
    // shoulders, a low head). The head bone turns to where they look (code). Whole sizes where they can be; parts sink into each
    // other instead of touching face to face.
    (() => {
        const FLESH = '#8a5a4a', RAW = '#b5655a', BONE = '#d8cfb5', DARK = '#3a2a24', SORE = '#9bc24a';
        const flesh = more => Object.assign({c: FLESH, n: 0.12}, more);
        const ribs = [[1, 1, 1, 4, BONE], [3, 1, 1, 4, BONE], [5, 1, 1, 4, BONE], [7, 1, 1, 4, BONE], [2, 4, 3, 1, RAW]];
        const leg = (x, z) => C([x, 0, z], [2, 7, 2], flesh({f: [[0, 5, 2, 2, DARK]], edge: false}));
        SPECS.mutated_hound = {
            res: 64, seed: 1631, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'body', parent: 'root', pivot: [0, 9, 0], cubes: [
                    C([-4, 6, -6], [8, 6, 11], flesh({sd: ribs, tp: [[1, 2, 2, 2, RAW], [5, 6, 2, 1, SORE]], bt: [[1, 1, 6, 9, DARK]]})),
                    C([-1, 11, -4], [2, 2, 8], {c: BONE, n: 0.08, edge: false, tp: [[0, 1, 2, 1, DARK], [0, 4, 2, 1, DARK]]})]},
                {name: 'head', parent: 'body', pivot: [0, 10, -6], cubes: [
                    C([-3, 7, -11], [6, 6, 6], flesh({f: [[1, 1, 1, 1, SORE], [4, 1, 1, 1, SORE], [0, 3, 6, 1, DARK]], tp: [[2, 1, 2, 3, RAW]]})),
                    C([-2, 6, -15], [4, 4, 5], flesh({f: [[0, 2, 4, 1, BONE], [1, 3, 2, 1, DARK]], sd: [[0, 2, 5, 1, BONE]], c: RAW})),
                    C([-2.5, 12, -8], [1, 2, 1], {c: BONE, n: 0.05, edge: false}),
                    C([1.5, 12, -8], [1, 2, 1], {c: BONE, n: 0.05, edge: false})]},
                {name: 'front_right_leg', parent: 'body', pivot: [-2, 7, -4], cubes: [leg(-3, -5)]},
                {name: 'front_left_leg', parent: 'body', pivot: [2, 7, -4], cubes: [leg(1, -5)]},
                {name: 'back_right_leg', parent: 'body', pivot: [-2, 7, 3], cubes: [leg(-3, 2)]},
                {name: 'back_left_leg', parent: 'body', pivot: [2, 7, 3], cubes: [leg(1, 2)]},
                {name: 'tail', parent: 'body', pivot: [0, 10, 4], cubes: [C([-0.5, 9.5, 4], [1, 1, 5], {c: RAW, n: 0.1, edge: false}, {rot: [-25, 0, 0], pivot: [0, 10, 4]})]}
            ],
            animations: {
                'animation.mutated_hound.idle': {length: 2, loop: 'loop', bones: {
                    body: {p: steps(2, [[0, 0, 0], [0, -0.3, 0], [0, 0, 0]])},
                    tail: {r: steps(2, [[0, -10, 0], [0, 10, 0], [0, -10, 0]])}}},
                'animation.mutated_hound.walk': {length: 0.5, loop: 'loop', bones: {
                    front_right_leg: {r: steps(0.5, [[35, 0, 0], [-35, 0, 0], [35, 0, 0]])},
                    back_left_leg: {r: steps(0.5, [[35, 0, 0], [-35, 0, 0], [35, 0, 0]])},
                    front_left_leg: {r: steps(0.5, [[-35, 0, 0], [35, 0, 0], [-35, 0, 0]])},
                    back_right_leg: {r: steps(0.5, [[-35, 0, 0], [35, 0, 0], [-35, 0, 0]])},
                    body: {p: steps(0.5, [[0, 0, 0], [0, 0.5, 0], [0, 0, 0], [0, 0.5, 0], [0, 0, 0]])},
                    tail: {r: steps(0.5, [[0, -15, 0], [0, 15, 0], [0, -15, 0]])}}},
                'animation.mutated_hound.attack': {length: 0.3, loop: 'once', bones: {
                    body: {r: {'0.000': [0, 0, 0], '0.100': [-10, 0, 0], '0.300': [0, 0, 0]}, p: {'0.000': [0, 0, 0], '0.100': [0, 1, -2], '0.300': [0, 0, 0]}}}}
            }
        };
    })();

    (() => {
        const SKIN = '#7a8a6a', DARK = '#3d4636', RAG = '#5a4a3a', GLOW = '#7cff4a', PALE = '#9aa88a';
        const skin = more => Object.assign({c: SKIN, n: 0.1}, more);
        SPECS.glowing_ghoul = {
            res: 64, seed: 1632, noCoplanarFaces: true, glow: GLOW,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                ...limbs('leg', 'root', [-2, 13, 0], [C([-3, 0, -1.5], [2.5, 13, 3], skin({f: [[0, 0, 3, 5, RAG], [1, 8, 1, 1, GLOW]], k: [[0, 0, 3, 5, RAG]], edge: false}))]),
                {name: 'body', parent: 'root', pivot: [0, 12, 0], cubes: [
                    C([-4, 12, -2], [8, 11, 4], skin({f: [[0, 0, 8, 3, RAG], [2, 5, 2, 2, GLOW], [5, 7, 1, 1, GLOW], [1, 4, 6, 1, DARK]],
                        k: [[3, 2, 2, 3, GLOW], [1, 7, 1, 1, GLOW], [0, 0, 8, 2, RAG]], sd: [[1, 6, 2, 1, GLOW]]}))]},
                {name: 'head', parent: 'body', pivot: [0, 22, -1], cubes: [
                    C([-3.5, 22, -4.5], [7, 7, 7], skin({f: [[1, 2, 2, 1, GLOW], [4, 2, 2, 1, GLOW], [2, 4, 3, 1, DARK], [1, 5, 5, 1, PALE]], tp: [[2, 2, 2, 2, GLOW]], sd: [[3, 3, 1, 1, GLOW]]}))]},
                ...limbs('arm', 'body', [-5, 21, 0], [C([-6.5, 8, -1.5], [3, 14, 3], skin({f: [[1, 4, 1, 2, GLOW], [0, 12, 3, 2, DARK]], sd: [[1, 9, 1, 1, GLOW]], edge: false}))])
            ],
            animations: {
                'animation.glowing_ghoul.idle': {length: 3, loop: 'loop', bones: {
                    body: {r: steps(3, [[12, 0, 0], [16, 0, 2], [12, 0, 0]])},
                    right_arm: {r: steps(3, [[-12, 0, 0], [-6, 0, 0], [-12, 0, 0]])},
                    left_arm: {r: steps(3, [[-8, 0, 0], [-14, 0, 0], [-8, 0, 0]])}}},
                'animation.glowing_ghoul.walk': {length: 1.4, loop: 'loop', bones: {
                    body: {r: steps(1.4, [[15, 0, -3], [15, 0, 3], [15, 0, -3]])},
                    right_leg: {r: steps(1.4, [[25, 0, 0], [-25, 0, 0], [25, 0, 0]])},
                    left_leg: {r: steps(1.4, [[-25, 0, 0], [25, 0, 0], [-25, 0, 0]])},
                    right_arm: {r: steps(1.4, [[-70, 0, 0], [-55, 0, 0], [-70, 0, 0]])},
                    left_arm: {r: steps(1.4, [[-55, 0, 0], [-70, 0, 0], [-55, 0, 0]])}}},
                'animation.glowing_ghoul.attack': {length: 0.5, loop: 'once', bones: {
                    right_arm: {r: {'0.000': [-60, 0, 0], '0.150': [-120, 0, 0], '0.300': [-30, 0, 0], '0.500': [-60, 0, 0]}},
                    left_arm: {r: {'0.000': [-60, 0, 0], '0.150': [-120, 0, 0], '0.300': [-30, 0, 0], '0.500': [-60, 0, 0]}}}}
            }
        };
    })();

    (() => {
        const SKIN = '#8a6a5a', SCAR = '#b07a6a', DARK = '#4a3028', BONE = '#d8cfb5', SORE = '#9bc24a';
        const skin = more => Object.assign({c: SKIN, n: 0.11}, more);
        SPECS.brute = {
            res: 128, seed: 1633, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                ...limbs('leg', 'root', [-3.5, 13, 0], [C([-6.5, 0, -3], [6, 13, 6], skin({f: [[0, 10, 6, 3, DARK], [2, 3, 2, 1, SCAR]], k: [[0, 10, 6, 3, DARK]]}))]),
                {name: 'body', parent: 'root', pivot: [0, 13, 0], cubes: [
                    C([-7, 12, -4], [14, 10, 9], skin({f: [[3, 2, 8, 1, SCAR], [5, 5, 3, 2, SORE]], k: [[0, 0, 14, 3, DARK]]})),
                    C([-9, 21, -5], [18, 12, 11], skin({f: [[2, 2, 5, 1, SCAR], [11, 3, 4, 1, SCAR], [8, 6, 2, 3, SORE]], k: [[3, 4, 3, 2, SORE]],
                        tp: [[2, 2, 3, 2, BONE], [8, 4, 2, 2, BONE], [13, 2, 3, 2, BONE]]})),
                    C([-2, 32, 0], [4, 3, 3], {c: BONE, n: 0.06, edge: false}),
                    C([-6, 32, 1], [3, 2, 2], {c: BONE, n: 0.06, edge: false}),
                    C([3, 32, 1], [3, 2, 2], {c: BONE, n: 0.06, edge: false})]},
                {name: 'head', parent: 'body', pivot: [0, 30, -5], cubes: [
                    C([-3.5, 27, -10], [7, 7, 6], skin({f: [[1, 2, 2, 1, '#e8d050'], [4, 2, 2, 1, '#e8d050'], [1, 4, 5, 1, DARK], [1, 5, 1, 1, BONE], [5, 5, 1, 1, BONE]], tp: [[2, 1, 3, 3, SCAR]]}))]},
                ...limbs('arm', 'body', [-10, 30, 0], [
                    C([-15.5, 18, -3.5], [7, 14, 7], skin({f: [[2, 4, 3, 1, SCAR]], sd: [[2, 6, 2, 2, SORE]]})),
                    C([-16, 4, -4.5], [8, 15, 9], skin({f: [[0, 12, 8, 3, DARK], [2, 3, 3, 2, SCAR]], bt: [[1, 1, 6, 7, DARK]]}))])
            ],
            animations: {
                'animation.brute.idle': {length: 3, loop: 'loop', bones: {
                    body: {r: steps(3, [[8, 0, 0], [11, 0, 0], [8, 0, 0]])},
                    right_arm: {r: steps(3, [[-8, 0, 0], [-4, 0, 0], [-8, 0, 0]])},
                    left_arm: {r: steps(3, [[-8, 0, 0], [-4, 0, 0], [-8, 0, 0]])}}},
                'animation.brute.walk': {length: 1.6, loop: 'loop', bones: {
                    body: {r: steps(1.6, [[10, 0, -4], [10, 0, 4], [10, 0, -4]]), p: steps(1.6, [[0, 0, 0], [0, -1, 0], [0, 0, 0], [0, -1, 0], [0, 0, 0]])},
                    right_leg: {r: steps(1.6, [[20, 0, 0], [-20, 0, 0], [20, 0, 0]])},
                    left_leg: {r: steps(1.6, [[-20, 0, 0], [20, 0, 0], [-20, 0, 0]])},
                    right_arm: {r: steps(1.6, [[-20, 0, 0], [10, 0, 0], [-20, 0, 0]])},
                    left_arm: {r: steps(1.6, [[10, 0, 0], [-20, 0, 0], [10, 0, 0]])}}},
                'animation.brute.attack': {length: 0.6, loop: 'once', bones: {
                    right_arm: {r: {'0.000': [0, 0, 0], '0.250': [-150, 0, 0], '0.350': [-20, 0, 0], '0.600': [0, 0, 0]}},
                    left_arm: {r: {'0.000': [0, 0, 0], '0.250': [-150, 0, 0], '0.350': [-20, 0, 0], '0.600': [0, 0, 0]}},
                    body: {r: {'0.000': [8, 0, 0], '0.250': [-5, 0, 0], '0.350': [20, 0, 0], '0.600': [8, 0, 0]}}}}
            }
        };
    })();

    /** Thigh and shin angles that put the ankle at (forward, below) from the hip, knee bending forward. */
    const solve = (thigh, shin, forward, below) => {
        const reach = Math.min(Math.hypot(forward, below), thigh + shin - 0.02);
        const aim = Math.atan2(forward, below);
        const hip = Math.acos((thigh * thigh + reach * reach - shin * shin) / (2 * thigh * reach));
        const knee = Math.PI - Math.acos((thigh * thigh + shin * shin - reach * reach) / (2 * thigh * shin));
        return [-(aim + hip) * DEG, knee * DEG];
    };
    /**
     * A two-legged walk by inverse kinematics. c: length, thigh, shin (pixels), rest (hip height over the ankle when standing),
     * hip (hip height while walking), stride, lift, stance (part of the cycle a foot is down), bob, sway (hips roll toward the
     * standing leg), lean, twist (shoulders against hips), feet (the sole stays level), arms: {bone: [swing, base, side, lag]},
     * forearms: {bone: [bend, extra when forward]}, hips/torso: bone names.
     */
    function ikGait(c) {
        const S = c.stride, st = c.stance || 0.55;
        const foot = f => {
            f = ((f % 1) + 1) % 1;
            if (f < st) {
                return [S * (1 - 2 * f / st), 0];
            }
            const u = (f - st) / (1 - st);
            return [-S + 2 * S * u * u * (3 - 2 * u), c.lift * Math.sin(Math.PI * Math.pow(u, 0.75))];
        };
        const hip = t => c.hip - c.bob * (1 + Math.cos(4 * Math.PI * (t - 0.08))) / 2;
        const leg = (t, side) => {
            const [x, y] = foot(t + (side > 0 ? 0 : 0.5));
            const [a, k] = solve(c.thigh, c.shin, x, hip(t) - y);
            const lifted = y > 0.2;
            return [a, k, -(a + k) + (lifted ? (c.toe || 12) * Math.sin(Math.PI * Math.min(1, y / c.lift)) : 0)];
        };
        const bones = {};
        bones[c.hips || 'hips'] = {
            p: looped(c.length, STEP_TIME, t => [0, hip(t) - c.rest, 0]),
            r: looped(c.length, STEP_TIME, t => [0, (c.pelvis || 0) * Math.cos(2 * Math.PI * t), (c.sway || 0) * Math.sin(2 * Math.PI * t)])
        };
        bones.right_leg = {r: looped(c.length, STEP_TIME, t => [leg(t, 1)[0], 0, c.splay || 0])};
        bones.left_leg = {r: looped(c.length, STEP_TIME, t => [leg(t, -1)[0], 0, -(c.splay || 0)])};
        bones.right_shin = {r: looped(c.length, STEP_TIME, t => [leg(t, 1)[1], 0, 0])};
        bones.left_shin = {r: looped(c.length, STEP_TIME, t => [leg(t, -1)[1], 0, 0])};
        if (c.feet) {
            bones.right_foot = {r: looped(c.length, STEP_TIME, t => [leg(t, 1)[2], 0, 0])};
            bones.left_foot = {r: looped(c.length, STEP_TIME, t => [leg(t, -1)[2], 0, 0])};
        }
        bones[c.torso || 'torso'] = {r: looped(c.length, STEP_TIME, t => [c.lean || 0, -((c.twist || 0) + (c.pelvis || 0)) * Math.cos(2 * Math.PI * t),
            -(c.sway || 0) * 0.6 * Math.sin(2 * Math.PI * t)])};
        for (const [bone, [swing, base, side, lag]] of Object.entries(c.arms || {})) {
            bones[bone] = {r: looped(c.length, STEP_TIME, t => [base + swing * Math.cos(2 * Math.PI * (t + (side > 0 ? 0 : 0.5) - (lag || 0.05))), 0, (c.armOut || 0) * side])};
        }
        for (const [bone, [bend, extra, side]] of Object.entries(c.forearms || {})) {
            bones[bone] = {r: looped(c.length, STEP_TIME, t => [-(bend + extra * (0.5 - 0.5 * Math.cos(2 * Math.PI * (t + (side > 0 ? 0 : 0.5) - 0.1)))), 0, 0])};
        }
        return {length: c.length, loop: 'loop', bones};
    }

    const GATLING_FOLDED = 105; // the mech's gatling folded down behind its back (part B3e)
    // ------------------------------------------------------------------ hostile machines and mutants, second version (1.6.0, part B3d)
    // Owner's notes: the walks and blows looked wooden; the mutants did not convince. The machines now have knees, ankles and
    // elbows, and walk by inverse kinematics (the foot follows a path, the leg is solved from it, the sole stays level on the
    // ground); the blows have a wind-up, a strike and a recovery, sampled smoothly. The mech sheds its armor plate and rocket pod
    // in a second phase. The mutants follow the look of the infection mods the owner named: a recognisable body overgrown with
    // raw flesh, exposed bone and teeth, lumps and tendrils, never symmetric; ours also glow with radiation.
    (() => {
        const R2 = v => Math.round(v * 100) / 100;
        const loopOf = (length, fn) => looped(length, STEP_TIME, fn);
        /** A one-off movement through key poses, sampled smoothly (see flowing); hold keeps the last pose. */
        const move = (length, bones, hold) => Object.assign(flowing(length, bones), hold ? {loop: 'hold'} : {});
        const K = (...pairs) => Object.fromEntries(pairs.map(([t, v]) => [t.toFixed(3), v]));
        /**
         * 1.7.1, block I: a machine going down into a pose and staying there (shut down, a wreck): every bone moves from rest to
         * its pose, slightly past it at {@code half} of the time, and holds it.
         */
        const fall = (length, pose, half) => move(length, Object.fromEntries(Object.entries(pose).map(([bone, ch]) => [bone,
            Object.fromEntries(Object.entries(ch).map(([k, v]) => [k, K([0, [0, 0, 0]], [length * half, v.map(x => R2(x * 1.04))], [length, v])]))])), true);

        // ---------------------------------------------------------------- the patrol robot
        const CASE = {c: '#8a9086', n: 0.09};
        const FRAME = {c: '#3c3e40', n: 0.1};
        const DARK = '#1c1d1f', EDGE = '#6a7068', AMBER = '#e0a030';
        const cs = more => Object.assign({}, CASE, more), fr = more => Object.assign({}, FRAME, more);
        const thighR = [C([-5.5, 8.5, -2], [4, 7.5, 4], fr({sd: [[1, 2, 2, 4, '#2a2c2e']]}))];
        const shinR = [C([-6, 7, -3], [5, 3, 4], cs({f: [[1, 1, 3, 1, EDGE]]})), C([-5.5, 1.5, -2.5], [4, 6.5, 5], cs({f: [[1, 1, 2, 4, DARK]], sd: [[1, 1, 3, 1, EDGE]]}))];
        const footR = [C([-6.5, 0, -5], [6, 3, 8], fr({f: hazard(0, 0, 6, 3, AMBER, DARK, 2)}))];
        SPECS.patrol_robot = {
            res: 128, seed: 1612, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'hips', parent: 'root', pivot: [0, 15, 0], cubes: [C([-5, 14, -3], [10, 4, 6], fr())]},
                {name: 'right_leg', parent: 'hips', pivot: [-3.5, 15, 0], cubes: thighR},
                {name: 'right_shin', parent: 'right_leg', pivot: [-3.5, 8.5, 0], cubes: shinR},
                {name: 'right_foot', parent: 'right_shin', pivot: [-3.5, 1.5, 0], cubes: footR},
                {name: 'left_leg', parent: 'hips', pivot: [3.5, 15, 0], cubes: thighR.map(c => mirror(c))},
                {name: 'left_shin', parent: 'left_leg', pivot: [3.5, 8.5, 0], cubes: shinR.map(c => mirror(c))},
                {name: 'left_foot', parent: 'left_shin', pivot: [3.5, 1.5, 0], cubes: footR.map(c => mirror(c))},
                {name: 'torso', parent: 'hips', pivot: [0, 17, 0], cubes: [
                    C([-4, 17, -2.5], [8, 3, 5], fr()),
                    C([-7, 19, -4], [14, 8, 8], cs({f: [[1, 1, 12, 1, EDGE], [5, 2, 4, 4, DARK], [6, 3, 2, 2, AMBER]], sd: vents(2, 2, 4, 3, DARK, 2)})),
                    C([-5, 20, 3], [10, 6, 3], fr({k: vents(1, 1, 8, 3, DARK, 2)}))]},
                {name: 'head', parent: 'torso', pivot: [0, 28, -1], cubes: [
                    C([-2, 26, -2], [4, 3, 4], fr()),
                    C([-4, 28, -5], [8, 6, 8], cs({f: [[1, 2, 6, 2, DARK], [2, 2, 1, 2, AMBER], [5, 2, 1, 2, AMBER]], tp: [[1, 1, 6, 1, EDGE]]})),
                    C([2, 33, 1], [1, 4, 1], fr({edge: false}))]},
                {name: 'right_arm', parent: 'torso', pivot: [-8.5, 26, 0], cubes: [
                    C([-14, 23, -3.5], [8, 6, 7], cs({tp: hazard(0, 0, 8, 7, AMBER, DARK, 2)})),
                    C([-12, 17, -2], [4, 7, 4], fr())]},
                // aiming (part B3j): the code turns this joint at the elbow toward the target; the animations never touch it
                {name: 'gun_mount', parent: 'right_arm', pivot: [-10, 18, 0], cubes: []},
                {name: 'right_forearm', parent: 'gun_mount', pivot: [-10, 18, 0], cubes: [
                    C([-13.5, 14, -11], [6, 6, 12], cs({sd: [[2, 1, 9, 1, EDGE], [2, 3, 9, 1, DARK]]})),
                    C([-12, 15, -16], [4, 4, 6], {c: '#3c3e40', n: 0.1, f: [[1, 1, 2, 2, '#0a0a0b']]}),
                    C([-11.5, 11, -6], [3, 4, 3], fr({f: [[1, 1, 1, 2, AMBER]]}))]},
                {name: 'muzzle', parent: 'right_forearm', pivot: [-11, 17, -16.2], cubes: []},
                {name: 'left_arm', parent: 'torso', pivot: [8.5, 26, 0], cubes: [
                    C([6, 23, -3.5], [8, 6, 7], cs({tp: hazard(0, 0, 8, 7, AMBER, DARK, 2)})),
                    C([8.5, 17, -2], [3, 7, 4], fr())]},
                {name: 'left_forearm', parent: 'left_arm', pivot: [10, 17.5, 0], cubes: [
                    C([7, 9, -3], [6, 9, 6], cs({f: [[1, 1, 4, 1, EDGE]], sd: [[1, 4, 4, 1, DARK]]})),
                    C([7.5, 6, -2.5], [5, 4, 5], fr({f: [[1, 1, 1, 2, DARK], [3, 1, 1, 2, DARK]]}))]}
            ],
            animations: {
                'animation.patrol_robot.idle': {length: 4, loop: 'loop', bones: {
                    hips: {p: loopOf(4, t => [0, R2(-0.25 + 0.25 * Math.cos(2 * Math.PI * t)), 0])},
                    torso: {r: loopOf(4, t => [R2(1 + Math.sin(2 * Math.PI * t)), R2(2 * Math.sin(2 * Math.PI * t)), 0])},
                    right_arm: {r: loopOf(4, t => [R2(-2 + Math.sin(2 * Math.PI * t)), 0, 0])},
                    left_arm: {r: loopOf(4, t => [R2(3 * Math.sin(2 * Math.PI * (t + 0.3))), 0, -3])},
                    left_forearm: {r: loopOf(4, t => [R2(-10 - 3 * Math.sin(2 * Math.PI * t)), 0, 0])}}},
                'animation.patrol_robot.walk': ikGait({length: 1.1, thigh: 6.5, shin: 7, rest: 13.5, hip: 12.9, stride: 3.8, lift: 2.6, stance: 0.58,
                    bob: 0.55, sway: 3, pelvis: 5, twist: 3, lean: 3, feet: true,
                    arms: {left_arm: [16, 2, -1, 0.05], right_arm: [3, -4, 1, 0.05]}, forearms: {left_forearm: [12, 18, -1], right_forearm: [0, 2, 1]}}),
                'animation.patrol_robot.shot': move(0.2, {
                    right_arm: {r: K([0, [0, 0, 0]], [0.04, [-5, 0, 0]], [0.2, [0, 0, 0]])},
                    right_forearm: {p: K([0, [0, 0, 0]], [0.04, [0, 0.2, 1.6]], [0.2, [0, 0, 0]])},
                    torso: {r: K([0, [0, 0, 0]], [0.05, [-1.5, 2, 0]], [0.2, [0, 0, 0]])}}),
                'animation.patrol_robot.melee': move(0.75, {
                    torso: {r: K([0, [0, 0, 0]], [0.25, [4, 28, 0]], [0.38, [-6, -24, 0]], [0.75, [0, 0, 0]])},
                    left_arm: {r: K([0, [0, 0, 0]], [0.25, [25, 0, -25]], [0.38, [-95, -10, -8]], [0.55, [-80, 0, -5]], [0.75, [0, 0, 0]])},
                    left_forearm: {r: K([0, [-10, 0, 0]], [0.25, [-85, 0, 0]], [0.38, [-5, 0, 0]], [0.75, [-10, 0, 0]])},
                    right_arm: {r: K([0, [0, 0, 0]], [0.25, [-10, 0, 8]], [0.38, [10, 0, -4]], [0.75, [0, 0, 0]])},
                    hips: {p: K([0, [0, 0, 0]], [0.25, [0, -0.8, 1]], [0.38, [0, -0.5, -1.5]], [0.75, [0, 0, 0]])},
                    left_leg: {r: K([0, [0, 0, 0]], [0.38, [-12, 0, 0]], [0.75, [0, 0, 0]])},
                    left_shin: {r: K([0, [0, 0, 0]], [0.38, [10, 0, 0]], [0.75, [0, 0, 0]])},
                    left_foot: {r: K([0, [0, 0, 0]], [0.38, [2, 0, 0]], [0.75, [0, 0, 0]])}}),
                'animation.patrol_robot.dead': move(1.2, {
                    root: {r: K([0, [0, 0, 0]], [0.5, [-25, 0, 6]], [1.0, [-88, 0, 10]], [1.2, [-86, 0, 10]]),
                        p: K([0, [0, 0, 0]], [1.0, [0, 4, -17]], [1.2, [0, 4, -17]])},
                    right_leg: {r: K([0, [0, 0, 0]], [1.0, [-30, 8, 0]], [1.2, [-30, 8, 0]])},
                    right_shin: {r: K([0, [0, 0, 0]], [1.0, [45, 0, 0]], [1.2, [45, 0, 0]])},
                    left_leg: {r: K([0, [0, 0, 0]], [1.0, [-8, -6, 0]], [1.2, [-8, -6, 0]])},
                    head: {r: K([0, [0, 0, 0]], [1.0, [20, -25, 0]], [1.2, [20, -25, 0]])},
                    right_arm: {r: K([0, [0, 0, 0]], [1.0, [-20, 0, 40]], [1.2, [-20, 0, 40]])},
                    left_arm: {r: K([0, [0, 0, 0]], [1.0, [-60, 0, -50]], [1.2, [-60, 0, -50]])},
                    left_forearm: {r: K([0, [0, 0, 0]], [1.0, [-40, 0, 0]], [1.2, [-40, 0, 0]])}}, true)
            }
        };
    })();

    (() => {
        // ---------------------------------------------------------------- the mech
        const R2 = v => Math.round(v * 100) / 100;
        const loopOf = (length, fn) => looped(length, STEP_TIME, fn);
        const K = (...pairs) => Object.fromEntries(pairs.map(([t, v]) => [t.toFixed(3), v]));
        const fall = (length, pose, half) => move(length, Object.fromEntries(Object.entries(pose).map(([bone, ch]) => [bone,
            Object.fromEntries(Object.entries(ch).map(([k, v]) => [k, K([0, [0, 0, 0]], [length * half, v.map(x => R2(x * 1.04))], [length, v])]))])), true);
        const move = (length, bones, hold) => Object.assign(flowing(length, bones), hold ? {loop: 'hold'} : {});
        const PLATE = {c: '#5f6957', n: 0.08};
        const FRAME = {c: '#34362f', n: 0.1};
        const DARK = '#151613', EDGE = '#495043', LIGHT = '#7b8670', AMBER = '#d89a2a', RED = '#d0352a', CORE = '#ff8a1e';
        const P = (o, s, more) => C(o, s, Object.assign({}, PLATE, more));
        const F = (o, s, more) => C(o, s, Object.assign({}, FRAME, more));
        const thigh = [F([-15, 24, -4], [7, 6, 8]), P([-14, 15, -3], [5, 11, 6], {f: [[1, 1, 3, 1, LIGHT], [1, 4, 3, 1, EDGE]], sd: [[1, 2, 4, 1, EDGE]]})];
        const shin = [F([-15, 13, -5], [7, 4, 9]), P([-14, 3.5, -3], [5, 10.5, 6], {f: [[1, 1, 3, 1, LIGHT], [2, 3, 1, 5, EDGE]]}),
            F([-12.5, 6, 2.5], [2, 6.5, 2], {edge: false})];
        const foot = [F([-16, 0, -9], [10, 4, 15], {f: hazard(0, 0, 10, 4, AMBER, DARK, 2)}), F([-15, 0.5, 5.5], [8, 3, 3])];
        const flip = cubes => cubes.map(c => mirror(c));
        SPECS.mech = {
            res: 256, seed: 1613, noCoplanarFaces: true, glow: CORE,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'hips', parent: 'root', pivot: [0, 29, 0], cubes: [F([-9, 27, -6], [18, 6, 12])]},
                {name: 'right_leg', parent: 'hips', pivot: [-11.5, 29, 0], cubes: thigh},
                {name: 'right_shin', parent: 'right_leg', pivot: [-11.5, 16, 0], cubes: shin},
                {name: 'right_foot', parent: 'right_shin', pivot: [-11.5, 3, 0], cubes: foot},
                {name: 'left_leg', parent: 'hips', pivot: [11.5, 29, 0], cubes: flip(thigh)},
                {name: 'left_shin', parent: 'left_leg', pivot: [11.5, 16, 0], cubes: flip(shin)},
                {name: 'left_foot', parent: 'left_shin', pivot: [11.5, 3, 0], cubes: flip(foot)},
                {name: 'torso', parent: 'hips', pivot: [0, 32, 0], cubes: [
                    P([-12, 31, -9], [24, 15, 17], {f: [[1, 1, 22, 1, LIGHT], [3, 3, 18, 8, DARK], [2, 12, 20, 1, EDGE]],
                        sd: [[2, 2, 13, 1, EDGE], ...vents(3, 5, 10, 4, DARK, 2)], k: vents(4, 3, 16, 5, DARK, 2)}),
                    F([-6, 40, -11], [12, 5, 3], {f: [[1, 1, 10, 2, DARK], [2, 1, 3, 2, RED], [7, 1, 3, 2, RED]]}),
                    P([-10, 45, -7], [20, 3, 13], {tp: [[1, 1, 18, 1, LIGHT], [1, 11, 18, 1, EDGE]]}),
                    F([6, 47, 1], [1, 7, 1], {edge: false}),
                    F([-7, 33, 7], [14, 11, 4], {k: vents(1, 1, 12, 5, DARK, 2)})]},
                // the reactor core behind the chest plate: hidden at first, laid bare in the second phase
                {name: 'core', parent: 'torso', pivot: [0, 36, -9], cubes: [C([-4, 34, -10.5], [8, 4, 2], {c: CORE, n: 0.06, f: [[1, 1, 6, 2, '#ffd27a']], edge: false})]},
                {name: 'plate_front', parent: 'torso', pivot: [0, 36, -10], cubes: [P([-9, 32, -11], [18, 7, 3], {f: [[1, 1, 16, 1, LIGHT], [2, 3, 3, 2, AMBER], [13, 3, 3, 2, AMBER], [1, 5, 16, 1, EDGE]]})]},
                {name: 'gun_mount', parent: 'torso', pivot: [-14, 40, 0], cubes: []},
                {name: 'right_gun', parent: 'gun_mount', pivot: [-14, 40, 0], cubes: [
                    F([-18, 36, -5], [7, 9, 10]),
                    P([-19, 32, -16], [9, 7, 20], {sd: [[2, 1, 16, 1, LIGHT], [2, 4, 16, 1, EDGE]], tp: [[1, 2, 7, 1, EDGE]]}),
                    F([-18, 34, -21], [3, 3, 6], {f: [[1, 1, 1, 1, '#050505']], edge: false}),
                    F([-14, 34, -21], [3, 3, 6], {f: [[1, 1, 1, 1, '#050505']], edge: false}),
                    F([-19, 33, -29], [9, 5, 9], {f: [[1, 1, 2, 2, '#050505'], [5, 1, 2, 2, '#050505']]})]},
                {name: 'left_pod', parent: 'torso', pivot: [14, 44, 0], cubes: [
                    F([11, 39, -4], [5, 6, 8]),
                    P([13, 44, -8], [11, 9, 14], {f: [[1, 1, 4, 3, DARK], [6, 1, 4, 3, DARK], [1, 5, 4, 3, DARK], [6, 5, 4, 3, DARK],
                        [2, 2, 2, 1, RED], [7, 2, 2, 1, RED], [2, 6, 2, 1, RED], [7, 6, 2, 1, RED]], sd: hazard(1, 6, 12, 2, AMBER, DARK, 2)})]},
                // the jetpack: a frame on the back, two fuel tanks and two nozzles glowing inside
                {name: 'jetpack', parent: 'torso', pivot: [0, 38, 11], cubes: [
                    F([-7.5, 34, 10], [15, 9, 2]),
                    P([-8.5, 32, 11.5], [5, 12, 5], {sd: [[1, 2, 3, 1, LIGHT], [1, 8, 3, 1, EDGE]], k: hazard(0, 9, 5, 2, AMBER, DARK, 2)}),
                    P([3.5, 32, 11.5], [5, 12, 5], {sd: [[1, 2, 3, 1, LIGHT], [1, 8, 3, 1, EDGE]], k: hazard(0, 9, 5, 2, AMBER, DARK, 2)})]},
                {name: 'jet_right', parent: 'jetpack', pivot: [-6, 31, 13.75], cubes: [F([-7.5, 29.5, 12.25], [3, 3, 3], {bt: [[0, 0, 3, 3, CORE]], edge: false})]},
                {name: 'jet_left', parent: 'jetpack', pivot: [6, 31, 13.75], cubes: [F([4.5, 29.5, 12.25], [3, 3, 3], {bt: [[0, 0, 3, 3, CORE]], edge: false})]},
                // the gatling: on a swinging arm at the back of the left shoulder; folded down behind the back until the second phase
                {name: 'gatling_mount', parent: 'torso', pivot: [9.5, 48, 6], cubes: [C([8, 46.2, 3.75], [3, 5, 5], Object.assign({}, FRAME), {inflate: -0.25})]},
                {name: 'gatling_aim', parent: 'gatling_mount', pivot: [9.5, 53, 0], cubes: []},
                {name: 'gatling', parent: 'gatling_aim', pivot: [9.5, 53, 0], cubes: [
                    P([6.5, 50, -9], [6, 6, 12], {sd: [[1, 1, 10, 1, LIGHT], [1, 4, 10, 1, EDGE]], tp: hazard(0, 9, 6, 2, AMBER, DARK, 2), f: [[1, 1, 4, 4, DARK]]}),
                    C([7.5, 51.5, 2.6], [4, 3, 2], Object.assign({}, FRAME), {inflate: -0.2})]},
                // the barrels turn about the gun's axis while it fires; whole pixels on the texture (thin by inflate), so they keep their paint
                {name: 'gatling_barrels', parent: 'gatling', pivot: [9.5, 53, -9], cubes: [
                    ...[[8.4, 51.9], [10.6, 51.9], [8.4, 54.1], [10.6, 54.1]].map(([x, y]) => C([x - 1, y - 1, -21.6], [2, 2, 14], {c: '#2e302c', n: 0.08, edge: false,
                        tp: [[0, 0, 2, 14, '#4a4d47']], f: [[0, 0, 2, 2, '#050505']]}, {inflate: -0.4})),
                    C([8, 51.5, -16.3], [3, 3, 1], {c: '#3a3c37', n: 0.08, edge: false}, {inflate: -0.25}),
                    C([8, 51.5, -21.3], [3, 3, 1], {c: '#3a3c37', n: 0.08, edge: false}, {inflate: -0.3})]},
                // where the flashes of its guns are drawn
                {name: 'gun_muzzle', parent: 'right_gun', pivot: [-14.5, 35.5, -29.2], cubes: []},
                {name: 'gatling_muzzle', parent: 'gatling', pivot: [9.5, 53, -21.4], cubes: []}
            ],
            animations: (() => {
                const heavy = (length, stride, lean, bob) => ikGait({length, thigh: 13, shin: 13, rest: 26, hip: 24.6, stride, lift: 4.5, stance: 0.62,
                    bob, sway: 4, pelvis: 6, twist: 4, lean, feet: true, toe: 10, hips: 'hips', torso: 'torso',
                    arms: {right_gun: [3, -2, 1, 0.1]}});
                return {
                    'animation.mech.idle': {length: 4, loop: 'loop', bones: {
                        hips: {p: loopOf(4, t => [0, R2(-0.4 + 0.4 * Math.cos(2 * Math.PI * t)), 0])},
                        torso: {r: loopOf(4, t => [R2(Math.sin(2 * Math.PI * t)), 0, R2(0.8 * Math.sin(2 * Math.PI * (t + 0.25)))])},
                        right_gun: {r: loopOf(4, t => [R2(-2 + 1.5 * Math.sin(2 * Math.PI * t)), 0, 0])},
                        left_pod: {r: loopOf(4, t => [R2(-2 * Math.sin(2 * Math.PI * (t + 0.4))), 0, 0])},
                        core: {s: loopOf(4, t => { const k = R2(1 + 0.08 * Math.sin(8 * Math.PI * t)); return [k, k, 1]; })}}},
                    'animation.mech.walk': heavy(2.2, 7, 3, 1.2),
                    'animation.mech.run': (() => {
                        const g = heavy(1.3, 9, 9, 1.8);
                        g.bones.core = {s: loopOf(1.3, t => { const k = R2(1.1 + 0.15 * Math.sin(4 * Math.PI * t)); return [k, k, 1]; })};
                        return g;
                    })(),
                    'animation.mech.idle_berserk': {length: 1.6, loop: 'loop', bones: {
                        hips: {p: loopOf(1.6, t => [0, R2(-1.5 + 0.5 * Math.cos(2 * Math.PI * t)), 0])},
                        right_leg: {r: loopOf(1.6, () => [-10, 0, 0])}, left_leg: {r: loopOf(1.6, () => [-10, 0, 0])},
                        right_shin: {r: loopOf(1.6, () => [18, 0, 0])}, left_shin: {r: loopOf(1.6, () => [18, 0, 0])},
                        right_foot: {r: loopOf(1.6, () => [-8, 0, 0])}, left_foot: {r: loopOf(1.6, () => [-8, 0, 0])},
                        torso: {r: loopOf(1.6, t => [R2(8 + 2 * Math.sin(2 * Math.PI * t)), R2(4 * Math.sin(6 * Math.PI * t) * Math.sin(2 * Math.PI * t)), R2(1.5 * Math.sin(10 * Math.PI * t))])},
                        right_gun: {r: loopOf(1.6, t => [R2(-6 + 3 * Math.sin(4 * Math.PI * t)), 0, 0])},
                        core: {s: loopOf(1.6, t => { const k = R2(1.15 + 0.15 * Math.sin(6 * Math.PI * t)); return [k, k, 1]; })}}},
                    'animation.mech.shot': move(0.14, {
                        right_gun: {p: K([0, [0, 0, 0]], [0.035, [0, 0.3, 2.2]], [0.14, [0, 0, 0]]), r: K([0, [0, 0, 0]], [0.035, [-3, 0, 0]], [0.14, [0, 0, 0]])},
                        torso: {r: K([0, [0, 0, 0]], [0.04, [-0.6, 1, 0]], [0.14, [0, 0, 0]])}}),
                    'animation.mech.rockets': move(0.8, {
                        left_pod: {r: K([0, [0, 0, 0]], [0.12, [-22, 0, 0]], [0.45, [-10, 0, 0]], [0.8, [0, 0, 0]]), p: K([0, [0, 0, 0]], [0.08, [0, -1.2, 2]], [0.8, [0, 0, 0]])},
                        torso: {r: K([0, [0, 0, 0]], [0.1, [-3, 0, -2]], [0.8, [0, 0, 0]])},
                        hips: {p: K([0, [0, 0, 0]], [0.12, [0, -0.8, 0.6]], [0.8, [0, 0, 0]])}}),
                    'animation.mech.stomp': move(1.0, {
                        hips: {p: K([0, [0, 0, 0]], [0.35, [0, 0.8, 0]], [0.6, [0, -2.4, 0]], [1.0, [0, 0, 0]]), r: K([0, [0, 0, 0]], [0.35, [0, 0, -6]], [0.6, [0, 0, 2]], [1.0, [0, 0, 0]])},
                        right_leg: {r: K([0, [0, 0, 0]], [0.45, [-48, 0, 4]], [0.6, [6, 0, 0]], [1.0, [0, 0, 0]])},
                        right_shin: {r: K([0, [0, 0, 0]], [0.45, [62, 0, 0]], [0.6, [4, 0, 0]], [1.0, [0, 0, 0]])},
                        right_foot: {r: K([0, [0, 0, 0]], [0.45, [-10, 0, 0]], [0.6, [-10, 0, 0]], [1.0, [0, 0, 0]])},
                        left_shin: {r: K([0, [0, 0, 0]], [0.6, [16, 0, 0]], [1.0, [0, 0, 0]])},
                        left_leg: {r: K([0, [0, 0, 0]], [0.6, [-8, 0, 0]], [1.0, [0, 0, 0]])},
                        left_foot: {r: K([0, [0, 0, 0]], [0.6, [-8, 0, 0]], [1.0, [0, 0, 0]])},
                        torso: {r: K([0, [0, 0, 0]], [0.45, [-6, 0, 4]], [0.62, [10, 0, -2]], [1.0, [0, 0, 0]])},
                        right_gun: {r: K([0, [0, 0, 0]], [0.45, [-15, 0, 0]], [0.62, [8, 0, 0]], [1.0, [0, 0, 0]])}}),
                    'animation.mech.transform': move(3.0, {
                        hips: {p: K([0, [0, 0, 0]], [0.7, [0, -6, 0]], [2.2, [0, -6, 0]], [3.0, [0, -1, 0]])},
                        right_leg: {r: K([0, [0, 0, 0]], [0.7, [-28, 0, 0]], [2.2, [-28, 0, 0]], [3.0, [-8, 0, 0]])},
                        left_leg: {r: K([0, [0, 0, 0]], [0.7, [-28, 0, 0]], [2.2, [-28, 0, 0]], [3.0, [-8, 0, 0]])},
                        right_shin: {r: K([0, [0, 0, 0]], [0.7, [52, 0, 0]], [2.2, [52, 0, 0]], [3.0, [16, 0, 0]])},
                        left_shin: {r: K([0, [0, 0, 0]], [0.7, [52, 0, 0]], [2.2, [52, 0, 0]], [3.0, [16, 0, 0]])},
                        right_foot: {r: K([0, [0, 0, 0]], [0.7, [-24, 0, 0]], [2.2, [-24, 0, 0]], [3.0, [-8, 0, 0]])},
                        left_foot: {r: K([0, [0, 0, 0]], [0.7, [-24, 0, 0]], [2.2, [-24, 0, 0]], [3.0, [-8, 0, 0]])},
                        torso: {r: K([0, [0, 0, 0]], [0.7, [22, 0, 0]], [0.9, [22, 0, 3]], [1.1, [22, 0, -3]], [1.3, [22, 0, 3]], [1.5, [26, 0, 0]],
                            [1.6, [8, 0, 0]], [2.2, [6, 0, 0]], [2.6, [-14, 0, 0]], [3.0, [8, 0, 0]])},
                        right_gun: {r: K([0, [0, 0, 0]], [0.7, [30, 0, 10]], [1.5, [30, 0, 10]], [2.6, [-40, 0, -12]], [3.0, [-6, 0, 0]])},
                        plate_front: {p: K([0, [0, 0, 0]], [1.5, [0, 0, 0]], [1.7, [0, 2, -7]], [2.1, [0, -14, -12]]),
                            r: K([0, [0, 0, 0]], [1.5, [0, 0, 0]], [2.1, [-80, 20, 0]]), s: K([0, [1, 1, 1]], [1.95, [1, 1, 1]], [2.1, [0, 0, 0]], [3.0, [0, 0, 0]])},
                        left_pod: {p: K([0, [0, 0, 0]], [1.5, [0, 0, 0]], [1.65, [3, 5, 0]], [2.2, [8, -26, 2]]),
                            r: K([0, [0, 0, 0]], [1.5, [0, 0, 0]], [2.2, [20, 0, -70]]), s: K([0, [1, 1, 1]], [2.05, [1, 1, 1]], [2.2, [0, 0, 0]], [3.0, [0, 0, 0]])},
                        core: {s: K([0, [1, 1, 1]], [1.5, [1, 1, 1]], [1.7, [1.4, 1.4, 1]], [2.0, [1.1, 1.1, 1]], [2.6, [1.35, 1.35, 1]], [3.0, [1.15, 1.15, 1]])},
                        gatling_mount: {r: K([0, [GATLING_FOLDED, 0, 0]], [2.1, [GATLING_FOLDED, 0, 0]], [2.6, [-12, 0, 0]], [2.8, [4, 0, 0]], [3.0, [0, 0, 0]])}}),
                    'animation.mech.folded': {length: 1, loop: 'loop', bones: {gatling_mount: {r: {'0.000': [GATLING_FOLDED, 0, 0], '1.000': [GATLING_FOLDED, 0, 0]}}}},
                    'animation.mech.gatling': {length: 0.1, loop: 'once', bones: {
                        gatling: {p: {'0.000': [0, 0, 0], '0.030': [0, 0, 0.8], '0.100': [0, 0, 0]}}}},
                    'animation.mech.gatling_spin': {length: 0.25, loop: 'loop', bones: {
                        gatling_barrels: {r: {'0.000': [0, 0, 0], '0.125': [0, 0, 180], '0.250': [0, 0, 360]}}}},
                    'animation.mech.fly': {length: 1.2, loop: 'loop', bones: {
                        hips: {p: loopOf(1.2, t => [0, R2(1.2 * Math.sin(2 * Math.PI * t)), 0])},
                        right_leg: {r: loopOf(1.2, t => [R2(12 + 4 * Math.sin(2 * Math.PI * t)), 0, 6])},
                        left_leg: {r: loopOf(1.2, t => [R2(16 + 4 * Math.sin(2 * Math.PI * (t + 0.3))), 0, -6])},
                        right_shin: {r: loopOf(1.2, t => [R2(30 + 5 * Math.sin(2 * Math.PI * t)), 0, 0])},
                        left_shin: {r: loopOf(1.2, t => [R2(36 + 5 * Math.sin(2 * Math.PI * (t + 0.3))), 0, 0])},
                        right_foot: {r: loopOf(1.2, () => [28, 0, 0])}, left_foot: {r: loopOf(1.2, () => [30, 0, 0])},
                        torso: {r: loopOf(1.2, t => [R2(12 + 2 * Math.sin(2 * Math.PI * t)), 0, R2(2 * Math.sin(2 * Math.PI * (t + 0.25)))])},
                        jet_right: {r: loopOf(1.2, t => [R2(-10 + 4 * Math.sin(4 * Math.PI * t)), 0, 0])},
                        jet_left: {r: loopOf(1.2, t => [R2(-10 + 4 * Math.sin(4 * Math.PI * (t + 0.2))), 0, 0])},
                        core: {s: loopOf(1.2, t => { const k = R2(1.15 + 0.12 * Math.sin(4 * Math.PI * t)); return [k, k, 1]; })}}},
                    'animation.mech.dash': move(1.1, {
                        torso: {r: K([0, [0, 0, 0]], [0.15, [16, 0, 0]], [0.95, [16, 0, 0]], [1.1, [0, 0, 0]])},
                        hips: {p: K([0, [0, 0, 0]], [0.15, [0, -2, 0]], [0.95, [0, -2, 0]], [1.1, [0, 0, 0]])},
                        right_leg: {r: K([0, [0, 0, 0]], [0.25, [-30, 0, 0]], [0.5, [24, 0, 0]], [0.75, [-30, 0, 0]], [1.0, [10, 0, 0]], [1.1, [0, 0, 0]])},
                        left_leg: {r: K([0, [0, 0, 0]], [0.25, [24, 0, 0]], [0.5, [-30, 0, 0]], [0.75, [24, 0, 0]], [1.0, [-10, 0, 0]], [1.1, [0, 0, 0]])},
                        right_shin: {r: K([0, [0, 0, 0]], [0.25, [40, 0, 0]], [0.5, [10, 0, 0]], [0.75, [40, 0, 0]], [1.1, [0, 0, 0]])},
                        left_shin: {r: K([0, [0, 0, 0]], [0.25, [10, 0, 0]], [0.5, [40, 0, 0]], [0.75, [10, 0, 0]], [1.1, [0, 0, 0]])},
                        right_gun: {r: K([0, [0, 0, 0]], [0.15, [25, 0, 12]], [0.95, [25, 0, 12]], [1.1, [0, 0, 0]])}}),
                    'animation.mech.dead': move(1.6, {
                        hips: {p: K([0, [0, 0, 0]], [0.5, [0, -4, 0]], [1.2, [0, -13, 0]], [1.6, [0, -13, 0]])},
                        right_leg: {r: K([0, [0, 0, 0]], [1.2, [-72, 0, 6]], [1.6, [-72, 0, 6]])},
                        left_leg: {r: K([0, [0, 0, 0]], [1.2, [-60, 0, -8]], [1.6, [-60, 0, -8]])},
                        right_shin: {r: K([0, [0, 0, 0]], [1.2, [108, 0, 0]], [1.6, [108, 0, 0]])},
                        left_shin: {r: K([0, [0, 0, 0]], [1.2, [96, 0, 0]], [1.6, [96, 0, 0]])},
                        right_foot: {r: K([0, [0, 0, 0]], [1.2, [-30, 0, 0]], [1.6, [-30, 0, 0]])},
                        left_foot: {r: K([0, [0, 0, 0]], [1.2, [-30, 0, 0]], [1.6, [-30, 0, 0]])},
                        torso: {r: K([0, [0, 0, 0]], [0.6, [12, 0, 4]], [1.3, [38, 0, 9]], [1.6, [36, 0, 9]])},
                        right_gun: {r: K([0, [0, 0, 0]], [1.3, [52, 0, 18]], [1.6, [50, 0, 18]])},
                        core: {s: K([0, [1, 1, 1]], [1.6, [0.9, 0.9, 1]])}}, true)
                };
            })()
        };

        // ---------------------------------------------------------------- the guard mech (1.7.0, block H)
        // The player's mech: the mech of the ruins in service, without its second phase (no core or gatling; 1.7.2: its jetpack). Service paint
        // (light plates, dark frame, green lamps). On each side a weapon node: a machine gun or a rocket pod, both modelled, the code
        // shows the one installed (bones right_gun / right_pod under right_mount, left_gun / left_pod under left_mount; the mounts
        // tilt to aim). A stripe across the chest and a banner on the back (bones "stripes" and "banner", near white) take the
        // faction's colour in the renderer. The gun and pod of a side are never shown together, so they may share space.
        {
            const GP = {c: '#a9b0b6', n: 0.06};
            const GF = {c: '#43474c', n: 0.08};
            const GDARK = '#1d1f22', GEDGE = '#8a9198', GLIGHT = '#cdd3d8', GREEN = '#5fd06a', WHITE = '#f2f4f6';
            const gP = (o, sz, more) => C(o, sz, Object.assign({}, GP, more));
            const gF = (o, sz, more) => C(o, sz, Object.assign({}, GF, more));
            const gThigh = [gF([-15, 24, -4], [7, 6, 8]), gP([-14, 15, -3], [5, 11, 6], {f: [[1, 1, 3, 1, GLIGHT], [1, 4, 3, 1, GEDGE]], sd: [[1, 2, 4, 1, GEDGE]]})];
            const gShin = [gF([-15, 13, -5], [7, 4, 9]), gP([-14, 3.5, -3], [5, 10.5, 6], {f: [[1, 1, 3, 1, GLIGHT], [2, 3, 1, 5, GEDGE]]}),
                gF([-12.5, 6, 2.5], [2, 6.5, 2], {edge: false})];
            const gFoot = [gF([-16, 0, -9], [10, 4, 15], {f: hazard(0, 0, 10, 4, AMBER, GDARK, 2)}), gF([-15, 0.5, 5.5], [8, 3, 3])];
            const gGun = [
                gF([-18, 36, -5], [7, 9, 10]),
                gP([-19, 32, -16], [9, 7, 20], {sd: [[2, 1, 16, 1, GLIGHT], [2, 4, 16, 1, GEDGE]], tp: [[1, 2, 7, 1, GEDGE]]}),
                gF([-18, 34, -21], [3, 3, 6], {f: [[1, 1, 1, 1, '#050505']], edge: false}),
                gF([-14, 34, -21], [3, 3, 6], {f: [[1, 1, 1, 1, '#050505']], edge: false}),
                gF([-19, 33, -29], [9, 5, 9], {f: [[1, 1, 2, 2, '#050505'], [5, 1, 2, 2, '#050505']]})];
            const gPod = [
                gF([11, 39, -4], [5, 6, 8]),
                gP([13, 44, -8], [11, 9, 14], {f: [[1, 1, 4, 3, GDARK], [6, 1, 4, 3, GDARK], [1, 5, 4, 3, GDARK], [6, 5, 4, 3, GDARK],
                    [2, 2, 2, 1, GREEN], [7, 2, 2, 1, GREEN], [2, 6, 2, 1, GREEN], [7, 6, 2, 1, GREEN]], sd: hazard(1, 6, 12, 2, AMBER, GDARK, 2)})];
            const flipG = cubes => cubes.map(c => mirror(c));
            SPECS.guard_mech = {
                res: 256, seed: 1703, noCoplanarFaces: false,
                bones: [
                    {name: 'root', pivot: [0, 0, 0], cubes: []},
                    {name: 'hips', parent: 'root', pivot: [0, 29, 0], cubes: [gF([-9, 27, -6], [18, 6, 12])]},
                    {name: 'right_leg', parent: 'hips', pivot: [-11.5, 29, 0], cubes: gThigh},
                    {name: 'right_shin', parent: 'right_leg', pivot: [-11.5, 16, 0], cubes: gShin},
                    {name: 'right_foot', parent: 'right_shin', pivot: [-11.5, 3, 0], cubes: gFoot},
                    {name: 'left_leg', parent: 'hips', pivot: [11.5, 29, 0], cubes: flipG(gThigh)},
                    {name: 'left_shin', parent: 'left_leg', pivot: [11.5, 16, 0], cubes: flipG(gShin)},
                    {name: 'left_foot', parent: 'left_shin', pivot: [11.5, 3, 0], cubes: flipG(gFoot)},
                    {name: 'torso', parent: 'hips', pivot: [0, 32, 0], cubes: [
                        gP([-12, 31, -9], [24, 15, 17], {f: [[1, 1, 22, 1, GLIGHT], [3, 3, 18, 8, GDARK], [2, 12, 20, 1, GEDGE]],
                            sd: [[2, 2, 13, 1, GEDGE], ...vents(3, 5, 10, 4, GDARK, 2)], k: vents(4, 3, 16, 5, GDARK, 2)}),
                        gF([-6, 40, -11], [12, 5, 3], {f: [[1, 1, 10, 2, GDARK], [2, 1, 3, 2, GREEN], [7, 1, 3, 2, GREEN]]}),
                        gP([-10, 45, -7], [20, 3, 13], {tp: [[1, 1, 18, 1, GLIGHT], [1, 11, 18, 1, GEDGE]]}),
                        gF([-7, 33, 7], [14, 11, 4], {k: vents(1, 1, 12, 5, GDARK, 2)}),
                        gF([8, 40, 6], [1, 24, 3], {edge: false})]},
                    {name: 'plate_front', parent: 'torso', pivot: [0, 36, -10], cubes: [gP([-9, 32, -11], [18, 7, 3],
                        {f: [[1, 1, 16, 1, GLIGHT], [2, 3, 3, 2, AMBER], [13, 3, 3, 2, AMBER], [1, 5, 16, 1, GEDGE]]})]},
                    {name: 'stripes', parent: 'torso', pivot: [0, 43, -9], cubes: [C([-11, 42, -10], [22, 2, 2], {c: WHITE, n: 0.02, edge: false})]},
                    {name: 'banner', parent: 'torso', pivot: [9, 58, 7.5], cubes: [C([9, 54, 7], [9, 8, 1], {c: WHITE, n: 0.03,
                        f: [[1, 1, 7, 1, '#d6d9dc'], [1, 6, 7, 1, '#d6d9dc'], [3, 3, 3, 2, '#c9cdd1']], k: [[1, 1, 7, 1, '#d6d9dc'], [1, 6, 7, 1, '#d6d9dc']]})]},
                    {name: 'right_mount', parent: 'torso', pivot: [-14, 40, 0], cubes: []},
                    {name: 'right_gun', parent: 'right_mount', pivot: [-14, 40, 0], cubes: gGun},
                    {name: 'right_gun_muzzle', parent: 'right_gun', pivot: [-14.5, 35.5, -29.2], cubes: []},
                    {name: 'right_pod', parent: 'right_mount', pivot: [-14, 44, 0], cubes: flipG(gPod)},
                    {name: 'left_mount', parent: 'torso', pivot: [14, 40, 0], cubes: []},
                    {name: 'left_gun', parent: 'left_mount', pivot: [14, 40, 0], cubes: flipG(gGun)},
                    {name: 'left_gun_muzzle', parent: 'left_gun', pivot: [14.5, 35.5, -29.2], cubes: []},
                    {name: 'left_pod', parent: 'left_mount', pivot: [14, 44, 0], cubes: gPod},
                    // 1.7.2, block C: the jetpack of its prototype, in service paint: a frame on the back, two fuel tanks, two
                    // nozzles glowing hot inside (the flames are particles from the code)
                    {name: 'jetpack', parent: 'torso', pivot: [0, 38, 11], cubes: [
                        gF([-7.5, 34, 10], [15, 9, 2]),
                        gP([-8.5, 32, 11.5], [5, 12, 5], {sd: [[1, 2, 3, 1, GLIGHT], [1, 8, 3, 1, GEDGE]], k: hazard(0, 9, 5, 2, AMBER, GDARK, 2)}),
                        gP([3.5, 32, 11.5], [5, 12, 5], {sd: [[1, 2, 3, 1, GLIGHT], [1, 8, 3, 1, GEDGE]], k: hazard(0, 9, 5, 2, AMBER, GDARK, 2)})]},
                    {name: 'jet_right', parent: 'jetpack', pivot: [-6, 31, 13.75], cubes: [gF([-7.5, 29.5, 12.25], [3, 3, 3], {bt: [[0, 0, 3, 3, '#ff8a2a']], edge: false})]},
                    {name: 'jet_left', parent: 'jetpack', pivot: [6, 31, 13.75], cubes: [gF([4.5, 29.5, 12.25], [3, 3, 3], {bt: [[0, 0, 3, 3, '#ff8a2a']], edge: false})]}
                ],
                animations: (() => {
                    const recoil = bone => move(0.14, {[bone]: {p: K([0, [0, 0, 0]], [0.04, [0, 0, 2]], [0.14, [0, 0, 0]])}});
                    const kick = bone => move(0.8, {[bone]: {r: K([0, [0, 0, 0]], [0.1, [-12, 0, 0]], [0.8, [0, 0, 0]]),
                        p: K([0, [0, 0, 0]], [0.1, [0, -1, 1.5]], [0.8, [0, 0, 0]])}});
                    return {
                        'animation.guard_mech.idle': {length: 4, loop: 'loop', bones: {
                            hips: {p: loopOf(4, t => [0, R2(-0.4 + 0.4 * Math.cos(2 * Math.PI * t)), 0])},
                            torso: {r: loopOf(4, t => [R2(Math.sin(2 * Math.PI * t)), 0, R2(0.8 * Math.sin(2 * Math.PI * (t + 0.25)))])},
                            banner: {r: loopOf(4, t => [0, R2(6 * Math.sin(2 * Math.PI * t)), 0])}}},
                        'animation.guard_mech.walk': ikGait({length: 2.2, thigh: 13, shin: 13, rest: 26, hip: 24.6, stride: 7, lift: 4.5, stance: 0.62,
                            bob: 1.2, sway: 4, pelvis: 6, twist: 4, lean: 3, feet: true, toe: 10, hips: 'hips', torso: 'torso', arms: {}}),
                        'animation.guard_mech.shot_right': recoil('right_gun'),
                        'animation.guard_mech.shot_left': recoil('left_gun'),
                        'animation.guard_mech.rocket_right': kick('right_pod'),
                        'animation.guard_mech.rocket_left': kick('left_pod'),
                        // 1.7.2, block C: the stomp of its prototype (a leg raised high and brought down, the torso thrown into it)
                        'animation.guard_mech.stomp': move(1.0, {
                            hips: {p: K([0, [0, 0, 0]], [0.35, [0, 0.8, 0]], [0.6, [0, -2.4, 0]], [1.0, [0, 0, 0]]), r: K([0, [0, 0, 0]], [0.35, [0, 0, -6]], [0.6, [0, 0, 2]], [1.0, [0, 0, 0]])},
                            right_leg: {r: K([0, [0, 0, 0]], [0.45, [-48, 0, 4]], [0.6, [6, 0, 0]], [1.0, [0, 0, 0]])},
                            right_shin: {r: K([0, [0, 0, 0]], [0.45, [62, 0, 0]], [0.6, [4, 0, 0]], [1.0, [0, 0, 0]])},
                            right_foot: {r: K([0, [0, 0, 0]], [0.45, [-10, 0, 0]], [0.6, [-10, 0, 0]], [1.0, [0, 0, 0]])},
                            left_shin: {r: K([0, [0, 0, 0]], [0.6, [16, 0, 0]], [1.0, [0, 0, 0]])},
                            left_leg: {r: K([0, [0, 0, 0]], [0.6, [-8, 0, 0]], [1.0, [0, 0, 0]])},
                            left_foot: {r: K([0, [0, 0, 0]], [0.6, [-8, 0, 0]], [1.0, [0, 0, 0]])},
                            torso: {r: K([0, [0, 0, 0]], [0.45, [-6, 0, 4]], [0.62, [10, 0, -2]], [1.0, [0, 0, 0]])},
                            banner: {r: K([0, [0, 0, 0]], [0.62, [14, 0, 0]], [1.0, [0, 0, 0]])}}),
                        // in the air on its jetpack: legs drawn up and swinging a little, torso leaning into the flight, nozzles working
                        'animation.guard_mech.fly': {length: 1.2, loop: 'loop', bones: {
                            hips: {p: loopOf(1.2, t => [0, R2(1.2 * Math.sin(2 * Math.PI * t)), 0])},
                            right_leg: {r: loopOf(1.2, t => [R2(12 + 4 * Math.sin(2 * Math.PI * t)), 0, 6])},
                            left_leg: {r: loopOf(1.2, t => [R2(16 + 4 * Math.sin(2 * Math.PI * (t + 0.3))), 0, -6])},
                            right_shin: {r: loopOf(1.2, t => [R2(30 + 5 * Math.sin(2 * Math.PI * t)), 0, 0])},
                            left_shin: {r: loopOf(1.2, t => [R2(36 + 5 * Math.sin(2 * Math.PI * (t + 0.3))), 0, 0])},
                            right_foot: {r: loopOf(1.2, () => [28, 0, 0])}, left_foot: {r: loopOf(1.2, () => [30, 0, 0])},
                            torso: {r: loopOf(1.2, t => [R2(12 + 2 * Math.sin(2 * Math.PI * t)), 0, R2(2 * Math.sin(2 * Math.PI * (t + 0.25)))])},
                            banner: {r: loopOf(1.2, t => [R2(30 + 6 * Math.sin(2 * Math.PI * t)), R2(8 * Math.sin(2 * Math.PI * (t + 0.4))), 0])},
                            jet_right: {r: loopOf(1.2, t => [R2(-10 + 4 * Math.sin(4 * Math.PI * t)), 0, 0])},
                            jet_left: {r: loopOf(1.2, t => [R2(-10 + 4 * Math.sin(4 * Math.PI * (t + 0.2))), 0, 0])}}},
                        // 1.7.1, block I. Shut down: it sinks onto its knees, the torso bows, the banner hangs.
                        'animation.guard_mech.shutdown': fall(1.8, {
                            hips: {p: [0, -12.5, 0]}, right_leg: {r: [-70, 0, 5]}, left_leg: {r: [-62, 0, -6]},
                            right_shin: {r: [104, 0, 0]}, left_shin: {r: [96, 0, 0]}, right_foot: {r: [-34, 0, 0]}, left_foot: {r: [-34, 0, 0]},
                            torso: {r: [18, 0, 2]}, banner: {r: [16, 0, 0]}}, 0.75),
                        // A wreck: the knees give way, it slumps forward and to one side, the chest plate hangs loose.
                        'animation.guard_mech.wrecked': fall(1.5, {
                            root: {r: [0, 0, -10]}, hips: {p: [0, -15, 0]}, right_leg: {r: [-80, 6, 10]}, left_leg: {r: [-54, -8, -12]},
                            right_shin: {r: [112, 0, 0]}, left_shin: {r: [88, 0, 0]}, right_foot: {r: [-28, 0, 0]}, left_foot: {r: [-18, 0, 0]},
                            torso: {r: [40, 8, 14]}, plate_front: {r: [34, 0, 6], p: [0, -1.5, -1.5]}, banner: {r: [50, 26, 0]}}, 0.7)
                    };
                })()
            };
        }

        // ---------------------------------------------------------------- the small robot (1.7.1, blocks E and H)
        // The cheap soldier of the heavy dock, second version (block H, owner: "as tall as the patrol robot, more detail, moving
        // parts"): a biped about two blocks tall in the service paint of the guard mech (light plates, dark frame). A head with a
        // cyan visor, a sensor lens that focuses and an antenna; a backpack with a cooling fan that spins; a three-barrel rotary
        // gun in the right forearm (bone right_gun under right_mount, which tilts to aim, as the mech's; the barrels turn at each
        // shot); a left arm with an elbow and a two-finger claw; pistons behind the shins. The chest stripe (bone "stripes", near
        // white) takes the faction's colour in the renderer. Bones for the dock's stages: legs, torso, right_mount, head, stripes.
        {
            const RP = {c: '#a9b0b6', n: 0.07};
            const RF = {c: '#43474c', n: 0.09};
            const RDARK = '#1d1f22', REDGE = '#8a9198', RLIGHT = '#cdd3d8', RCYAN = '#37c6e8', RWHITE = '#f2f4f6', RGREEN = '#5fd06a';
            const rP = (o, sz, more, extra) => C(o, sz, Object.assign({}, RP, more), extra);
            const rF = (o, sz, more, extra) => C(o, sz, Object.assign({}, RF, more), extra);
            const rThigh = [
                rF([-4.5, 12.5, -2], [3, 2, 4]),
                rP([-4.5, 8.5, -2], [3, 4, 4], {f: [[1, 0, 1, 4, RLIGHT]], sd: [[0, 1, 4, 1, REDGE]]}),
                rF([-5, 7, -2.5], [4, 2, 5], {f: [[1, 0, 2, 1, REDGE]]})];
            const rShin = [
                rP([-4.5, 2, -2], [3, 5, 4], {f: [[1, 0, 1, 5, RLIGHT], [0, 4, 3, 1, REDGE]], sd: [[1, 1, 2, 3, REDGE]]}),
                rF([-3.5, 3, 2], [1, 4, 1], {edge: false}, {inflate: 0.2})];
            const rFoot = [
                rF([-5, 0, -5.5], [4, 2, 8], {f: hazard(0, 0, 4, 2, AMBER, RDARK, 2)}),
                rF([-4.5, 0, 2.5], [3, 1, 2], {edge: false})];
            const flipR = cubes => cubes.map(c => mirror(c));
            const barrel = (x, y) => rF([x, y, -15], [1, 1, 6], {f: [[0, 0, 1, 1, '#050505']], edge: false});
            SPECS.small_robot = {
                res: 128, seed: 1712, noCoplanarFaces: true, separateFaces: true,
                bones: [
                    {name: 'root', pivot: [0, 0, 0], cubes: []},
                    {name: 'hips', parent: 'root', pivot: [0, 14.5, 0], cubes: [rF([-4.5, 13.5, -3], [9, 3, 6], {f: [[1, 1, 7, 1, RDARK]]})]},
                    {name: 'right_leg', parent: 'hips', pivot: [-3, 14, 0], cubes: rThigh},
                    {name: 'right_shin', parent: 'right_leg', pivot: [-3, 8, 0], cubes: rShin},
                    {name: 'right_foot', parent: 'right_shin', pivot: [-3, 2, 0], cubes: rFoot},
                    {name: 'left_leg', parent: 'hips', pivot: [3, 14, 0], cubes: flipR(rThigh)},
                    {name: 'left_shin', parent: 'left_leg', pivot: [3, 8, 0], cubes: flipR(rShin)},
                    {name: 'left_foot', parent: 'left_shin', pivot: [3, 2, 0], cubes: flipR(rFoot)},
                    {name: 'torso', parent: 'hips', pivot: [0, 16.5, 0], cubes: [
                        rF([-3, 16.5, -2], [6, 2, 4], {f: [[1, 0, 4, 1, RDARK]]}),
                        rP([-6, 18.5, -3.5], [12, 7, 7], {f: [[1, 1, 10, 1, RLIGHT], [3, 3, 6, 3, RDARK], [4, 4, 1, 1, RGREEN], [1, 6, 10, 1, REDGE]],
                            sd: [[1, 1, 5, 1, REDGE], ...vents(1, 3, 5, 3, RDARK, 2)], tp: [[1, 1, 10, 1, RLIGHT]]}),
                        rF([-4, 25.5, -2.5], [8, 1, 5])]},
                    {name: 'stripes', parent: 'torso', pivot: [0, 24, -3.5], cubes: [C([-6, 23.5, -4], [12, 1, 1], {c: RWHITE, n: 0.02, edge: false}, {inflate: 0.1})]},
                    {name: 'backpack', parent: 'torso', pivot: [0, 22, 3.5], cubes: [
                        rF([-4.5, 18.5, 3.5], [9, 7, 3], {k: [[1, 1, 7, 5, RDARK]], sd: vents(0, 1, 3, 5, RDARK, 2), tp: [[1, 1, 7, 1, REDGE]]}),
                        rP([-5.5, 19, 4], [1, 5, 2], {edge: false}), rP([4.5, 19, 4], [1, 5, 2], {edge: false})]},
                    {name: 'fan', parent: 'backpack', pivot: [0, 22, 6.6], cubes: [
                        rP([-3, 21.5, 6], [6, 1, 1], {edge: false}), rP([-0.5, 19, 6], [1, 6, 1], {edge: false}),
                        rF([-1, 21, 6.2], [2, 2, 1], {k: [[0, 0, 2, 2, RLIGHT]], edge: false})]},
                    {name: 'head', parent: 'torso', pivot: [0, 26.5, 0], cubes: [
                        rF([-1.5, 26, -1.5], [3, 2, 3]),
                        rP([-3, 27.5, -4], [6, 5, 6], {f: [[0, 1, 6, 2, RDARK], [1, 1, 4, 1, RCYAN], [0, 0, 6, 1, RLIGHT], [0, 4, 6, 1, REDGE]],
                            tp: [[1, 1, 4, 4, REDGE]], sd: [[1, 1, 4, 1, RDARK]]}),
                        rF([-4, 28.5, -2], [1, 3, 3]), rF([3, 28.5, -2], [1, 3, 3])]},
                    {name: 'sensor', parent: 'head', pivot: [0, 31, -4], cubes: [
                        rF([-1, 30.5, -5], [2, 1, 1], {f: [[1, 0, 1, 1, RCYAN]], edge: false}, {inflate: 0.15})]},
                    {name: 'antenna', parent: 'head', pivot: [-2, 32.5, 1], cubes: [
                        rF([-2.5, 32.5, 0.5], [1, 4, 1], {edge: false}),
                        C([-2.5, 36.5, 0.5], [1, 1, 1], {c: RGREEN, n: 0.02, edge: false}, {inflate: 0.2})]},
                    {name: 'right_mount', parent: 'torso', pivot: [-7.5, 24, 0], cubes: [
                        rF([-10, 21.5, -2.5], [4, 4, 5]),
                        rP([-10.5, 25, -3], [5, 2, 6], {tp: hazard(0, 0, 5, 6, AMBER, RDARK, 2)})]},
                    {name: 'right_gun', parent: 'right_mount', pivot: [-7.5, 24, 0], cubes: [
                        rF([-9.5, 17.5, -1.5], [3, 4, 3]),
                        rP([-10, 14.5, -9], [4, 4, 11], {sd: [[2, 1, 8, 1, RLIGHT], [2, 3, 8, 1, REDGE]], tp: [[1, 2, 2, 7, REDGE]]}),
                        rF([-12, 14, -4], [2, 4, 5], {sd: [[1, 1, 3, 2, RDARK]]}),
                        rF([-11, 13, -1], [1, 2, 2], {edge: false})]},
                    {name: 'barrels', parent: 'right_gun', pivot: [-8, 16.5, -12], cubes: [
                        barrel(-8.5, 17), barrel(-9.37, 15.5), barrel(-7.63, 15.5),
                        rF([-9.5, 15, -12], [3, 3, 1], {edge: false})]},
                    {name: 'right_gun_muzzle', parent: 'right_gun', pivot: [-8, 16.5, -15.3], cubes: []},
                    {name: 'left_arm', parent: 'torso', pivot: [7.5, 24, 0], cubes: [
                        rF([6, 21.5, -2.5], [4, 4, 5]),
                        rP([5.5, 25, -3], [5, 2, 6], {tp: hazard(0, 0, 5, 6, AMBER, RDARK, 2)}),
                        rP([7, 17.5, -1.5], [3, 4, 3], {f: [[1, 0, 1, 4, RLIGHT]]})]},
                    {name: 'left_forearm', parent: 'left_arm', pivot: [8.5, 17.5, 0], cubes: [
                        rF([7, 16.5, -2], [3, 1, 4], {edge: false}),
                        rP([7, 12, -1.5], [3, 5, 3], {f: [[1, 1, 1, 3, RLIGHT]], sd: [[0, 1, 3, 1, REDGE]]}),
                        rF([7, 10.5, -1.5], [3, 2, 3])]},
                    {name: 'left_claw_front', parent: 'left_forearm', pivot: [8.5, 10.5, -1], cubes: [rP([8, 7.5, -1.5], [1, 3, 1], {edge: false})]},
                    {name: 'left_claw_back', parent: 'left_forearm', pivot: [8.5, 10.5, 1], cubes: [rP([8, 7.5, 0.5], [1, 3, 1], {edge: false})]}
                ],
                animations: (() => {
                    const spin = (length, turns) => { const n = Math.round(length / STEP_TIME), out = {}; for (let i = 0; i <= n; i++) out[(length * i / n).toFixed(3)] = [0, 0, R2(360 * turns * i / n)]; return out; };
                    const sway = length => loopOf(length, t => [R2(5 * Math.sin(2 * Math.PI * t)), 0, R2(4 * Math.sin(2 * Math.PI * (t + 0.3)))]);
                    const walk = ikGait({length: 1.1, thigh: 6, shin: 6, rest: 12, hip: 11.4, stride: 3.6, lift: 2.2, stance: 0.58,
                        bob: 0.5, sway: 2.5, pelvis: 4, twist: 3, lean: 3, feet: true, toe: 9, hips: 'hips', torso: 'torso',
                        arms: {left_arm: [14, 2, -1, 0.05]}, forearms: {left_forearm: [12, 14, -1]}});
                    Object.assign(walk.bones, {fan: {r: spin(1.1, 2)}, antenna: {r: sway(1.1)}});
                    // shut down (structural integrity gone): the fan stops, it sinks onto its knees, head and arms hang
                    const kneel = {
                        hips: {p: [0, -6.5, 0]}, right_leg: {r: [-70, 0, 4]}, left_leg: {r: [-62, 0, -4]},
                        right_shin: {r: [104, 0, 0]}, left_shin: {r: [98, 0, 0]}, right_foot: {r: [-32, 0, 0]}, left_foot: {r: [-34, 0, 0]},
                        torso: {r: [20, 0, 0]}, head: {r: [26, 0, 0]}, left_arm: {r: [4, 0, -8]}, left_forearm: {r: [-12, 0, 0]},
                        antenna: {r: [28, 0, 0]}, left_claw_front: {r: [-20, 0, 0]}, left_claw_back: {r: [20, 0, 0]}};
                    // a wreck (critical integrity gone): it topples on one side over its knees, the backpack knocked loose
                    const heap = {
                        root: {r: [0, 0, -12]}, hips: {p: [0, -8.5, 0]}, right_leg: {r: [-82, 8, 12]}, left_leg: {r: [-56, -8, -14]},
                        right_shin: {r: [112, 0, 0]}, left_shin: {r: [90, 0, 0]}, right_foot: {r: [-30, 0, 0]}, left_foot: {r: [-20, 0, 0]},
                        torso: {r: [46, 12, 18]}, head: {r: [34, -28, 16]}, left_arm: {r: [-26, 0, -38]}, left_forearm: {r: [-48, 0, 0]},
                        antenna: {r: [62, 0, 40]}, backpack: {r: [-14, 0, 6], p: [0, -1, 1]}, sensor: {p: [0, -0.5, 0]},
                        left_claw_front: {r: [-35, 0, 0]}, left_claw_back: {r: [30, 0, 0]}};
                    return {
                        'animation.small_robot.idle': {length: 4, loop: 'loop', bones: {
                            hips: {p: loopOf(4, t => [0, R2(-0.2 + 0.2 * Math.cos(2 * Math.PI * t)), 0])},
                            torso: {r: loopOf(4, t => [R2(Math.sin(2 * Math.PI * t)), 0, R2(0.6 * Math.sin(2 * Math.PI * (t + 0.25)))])},
                            head: {r: loopOf(4, t => [R2(2 * Math.sin(4 * Math.PI * t)), R2(14 * Math.sin(2 * Math.PI * t)), 0])},
                            sensor: {p: loopOf(4, t => [R2(1.5 * Math.sin(2 * Math.PI * t)), 0, 0])},
                            antenna: {r: sway(4)}, fan: {r: spin(4, 4)},
                            left_arm: {r: loopOf(4, t => [R2(2 * Math.sin(2 * Math.PI * (t + 0.4))), 0, -2])},
                            left_forearm: {r: loopOf(4, t => [R2(-14 - 3 * Math.sin(2 * Math.PI * t)), 0, 0])},
                            left_claw_front: {r: loopOf(4, t => [R2(-6 - 6 * Math.max(0, Math.sin(4 * Math.PI * t))), 0, 0])},
                            left_claw_back: {r: loopOf(4, t => [R2(6 + 6 * Math.max(0, Math.sin(4 * Math.PI * t))), 0, 0])}}},
                        'animation.small_robot.walk': walk,
                        'animation.small_robot.shot_right': move(0.15, {
                            right_gun: {p: K([0, [0, 0, 0]], [0.03, [0, 0, 1.2]], [0.15, [0, 0, 0]])},
                            barrels: {r: K([0, [0, 0, 0]], [0.15, [0, 0, 120]])}}),
                        'animation.small_robot.shutdown': fall(1.4, kneel, 0.75),
                        'animation.small_robot.wrecked': fall(1.1, heap, 0.7)
                    };
                })()
            };
        }
    })();

    // ---------------------------------------------------------------- the mutants
    (() => {
        const R2 = v => Math.round(v * 100) / 100;
        const loopOf = (length, fn) => looped(length, STEP_TIME, fn);
        const K = (...pairs) => Object.fromEntries(pairs.map(([t, v]) => [t.toFixed(3), v]));
        const move = (length, bones, hold) => Object.assign(flowing(length, bones), hold ? {loop: 'hold'} : {});
        /**
         * Organic paint: blotches of darker and lighter tissue, veins, and now and then a sore, a tooth or a pustule; every face
         * of the cube gets its own, sized to it. pal: {base, dark, light, vein, spots: [colours of the rarer marks]}.
         */
        let seedCount = 5100;
        function organic(s, pal, extra) {
            const rand = random(seedCount++);
            const w = Math.ceil(s[0]), h = Math.ceil(s[1]), d = Math.ceil(s[2]);
            const marks = (fw, fh) => {
                const ops = [];
                const count = Math.max(1, Math.round(fw * fh / 10));
                for (let i = 0; i < count; i++) {
                    const bw = 1 + Math.floor(rand() * 2), bh = 1 + Math.floor(rand() * 2);
                    ops.push([Math.floor(rand() * fw), Math.floor(rand() * fh), bw, bh, rand() < 0.6 ? pal.dark : pal.light]);
                }
                if (pal.vein && fw * fh > 12) {
                    let x = Math.floor(rand() * fw), y = 0;
                    while (y < fh) { ops.push([x, y, 1, 1, pal.vein]); y++; x += Math.floor(rand() * 3) - 1; }
                }
                for (const spot of pal.spots || []) {
                    if (rand() < (pal.spotChance || 0.2)) {
                        ops.push([Math.floor(rand() * fw), Math.floor(rand() * fh), 1, 1, spot]);
                    }
                }
                return ops;
            };
            const paint = {c: pal.base, n: pal.n || 0.1, edge: false, faces: {top: shade(pal.base, 1.12), bottom: shade(pal.base, 0.78)},
                f: marks(w, h), k: marks(w, h), l: marks(d, h), r: marks(d, h), tp: marks(w, d), bt: marks(w, d)};
            for (const [key, ops] of Object.entries(extra || {})) {
                paint[key] = (paint[key] || []).concat(ops);
            }
            return paint;
        }
        const O = (o, s, pal, extra, opts) => C(o, s, organic(s, pal, extra), opts);
        const RAW = {base: '#8a2c28', dark: '#6c1f1d', light: '#a4423a', vein: '#4a1214', spots: ['#c25a4c']};
        const SKIN = {base: '#76584e', dark: '#5e443c', light: '#8e6c5e', vein: '#6a2420', spots: ['#8a2c28']};
        const BONE = {base: '#d8cfb5', dark: '#a89e84', light: '#efe8d4', n: 0.06};
        const TEETH = '#efe8d4', MAW = '#2a0808', EYE = '#e8d050';
        /**
         * A tooth: white enamel with a grain like the game's bone and quartz (part B3f). Whole pixels on the texture, made thin by a
         * negative inflate, so it never takes in the colour of its neighbours on the texture (that was the red line). cx, cz: its
         * middle; ya: its lower end; h: its visible length.
         */
        const FANG = {c: '#ece6d2', n: 0.11, edge: false};
        const fang = (cx, ya, h, cz) => C([cx - 0.5, ya - 0.25, cz - 0.5], [1, Math.max(1, Math.round(h + 0.5)), 1], FANG, {inflate: -0.25});

        // the hound: a skinned, starving dog; its jaw splits open; a fleshy growth over the right shoulder, bone spikes on the back
        SPECS.mutated_hound = {
            res: 64, seed: 1641, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'body', parent: 'root', pivot: [0, 10, 0], cubes: [
                    O([-3.5, 7, -6.5], [7, 6, 8], RAW, {sd: [[1, 1, 1, 4, '#d8cfb5'], [3, 1, 1, 4, '#d8cfb5'], [5, 1, 1, 4, '#d8cfb5']]}),
                    O([-3.25, 7.5, 1], [6.5, 5, 5], SKIN),
                    O([-5, 10, -5.5], [3, 4, 4], RAW, {f: [[1, 1, 1, 1, EYE]]}),
                    O([-0.5, 12.5, -5], [1, 2, 1], BONE), O([-0.5, 12.5, -2], [1, 3, 1], BONE), O([-0.5, 12, 2], [1, 2, 1], BONE)]},
                {name: 'head', parent: 'body', pivot: [0, 10, -6], cubes: [
                    O([-2.5, 8, -11], [5, 4.5, 5], SKIN, {f: [[0, 1, 1, 1, EYE], [4, 1, 1, 1, EYE], [2, 0, 1, 1, EYE]]}),
                    O([-2, 9, -15.5], [4, 2, 5], RAW, {bt: [[0, 0, 4, 5, MAW]]}),
                    ...[[-1.5, 1.5], [-0.6, 0.5], [0.3, 1.5], [1.2, 0.5]].map(([x, h]) => fang(x, 9.25 - h, h, -15.0)),
                    fang(-1.55, 7.75, 1.5, -13.35), fang(1.55, 7.75, 1.5, -13.15),
                    O([-3, 12, -9], [1, 3, 1], BONE), O([2, 11.5, -8.5], [1, 2, 1], BONE)]},
                {name: 'jaw', parent: 'head', pivot: [0, 8.5, -11], cubes: [O([-2, 6.9, -15], [4, 2, 5], RAW, {tp: [[0, 0, 4, 5, MAW]]}),
                    ...[[-1.15, 0.5], [-0.15, 1.5], [0.85, 0.5], [1.55, 1.5]].map(([x, h]) => fang(x, 8.65, h, -14.45))]},
                {name: 'front_right_leg', parent: 'body', pivot: [-2, 8, -4], cubes: [O([-3, 0, -5], [2, 8, 2], SKIN, {f: [[0, 6, 2, 2, '#2a1a16']]})]},
                {name: 'front_left_leg', parent: 'body', pivot: [2, 8, -4], cubes: [O([1, 0, -5], [2, 8, 2], RAW, {f: [[0, 6, 2, 2, '#2a1a16']]})]},
                {name: 'back_right_leg', parent: 'body', pivot: [-2, 8, 3], cubes: [O([-3, 0, 2], [2, 8, 2], SKIN, {f: [[0, 6, 2, 2, '#2a1a16']]})]},
                {name: 'back_left_leg', parent: 'body', pivot: [2, 8, 3], cubes: [O([1, 0, 2], [2, 8, 2], SKIN, {f: [[0, 6, 2, 2, '#2a1a16']]})]},
                {name: 'tendril_1', parent: 'body', pivot: [-1, 11, 5], cubes: [O([-1.5, 10.5, 5], [1, 1, 6], RAW, {}, {rot: [-30, 10, 0], pivot: [-1, 11, 5]})]},
                {name: 'tendril_2', parent: 'body', pivot: [1, 11, 5], cubes: [O([0.5, 10.5, 5], [1, 1, 5], RAW, {}, {rot: [-15, -20, 0], pivot: [1, 11, 5]})]}
            ],
            animations: {
                'animation.mutated_hound.idle': {length: 2, loop: 'loop', bones: {
                    body: {p: loopOf(2, t => [0, R2(-0.3 + 0.3 * Math.cos(2 * Math.PI * t)), 0])},
                    jaw: {r: loopOf(2, t => [R2(6 + 6 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    tendril_1: {r: loopOf(2, t => [R2(8 * Math.sin(2 * Math.PI * t)), R2(12 * Math.sin(2 * Math.PI * (t + 0.2))), 0])},
                    tendril_2: {r: loopOf(2, t => [R2(8 * Math.sin(2 * Math.PI * (t + 0.5))), R2(-12 * Math.sin(2 * Math.PI * (t + 0.7))), 0])}}},
                'animation.mutated_hound.walk': {length: 0.5, loop: 'loop', bones: {
                    front_right_leg: {r: loopOf(0.5, t => [R2(40 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    front_left_leg: {r: loopOf(0.5, t => [R2(40 * Math.cos(2 * Math.PI * (t + 0.12))), 0, 0])},
                    back_right_leg: {r: loopOf(0.5, t => [R2(-40 * Math.cos(2 * Math.PI * (t + 0.05))), 0, 0])},
                    back_left_leg: {r: loopOf(0.5, t => [R2(-40 * Math.cos(2 * Math.PI * (t + 0.17))), 0, 0])},
                    body: {r: loopOf(0.5, t => [R2(5 * Math.sin(2 * Math.PI * t)), 0, 0]), p: loopOf(0.5, t => [0, R2(0.8 * Math.abs(Math.sin(2 * Math.PI * t))), 0])},
                    head: {r: loopOf(0.5, t => [R2(-5 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    jaw: {r: loopOf(0.5, t => [R2(14 + 10 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    tendril_1: {r: loopOf(0.5, t => [R2(15 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    tendril_2: {r: loopOf(0.5, t => [R2(15 * Math.sin(2 * Math.PI * (t + 0.3))), 0, 0])}}},
                'animation.mutated_hound.attack': move(0.4, {
                    body: {r: K([0, [0, 0, 0]], [0.12, [8, 0, 0]], [0.22, [-8, 0, 0]], [0.4, [0, 0, 0]]), p: K([0, [0, 0, 0]], [0.12, [0, -0.6, 1]], [0.22, [0, 0.6, -2.5]], [0.4, [0, 0, 0]])},
                    jaw: {r: K([0, [5, 0, 0]], [0.15, [55, 0, 0]], [0.24, [0, 0, 0]], [0.4, [5, 0, 0]])},
                    head: {r: K([0, [0, 0, 0]], [0.15, [-15, 0, 0]], [0.24, [10, 0, 0]], [0.4, [0, 0, 0]])}})
            }
        };

        // the glowing ghoul: a worker in the rags of a yellow hazmat suit, swollen with sores that glow; its left arm grew into a
        // heavy clawed mass, its head split open around a glowing maw
        const SUIT = {base: '#b08e2a', dark: '#8e7020', light: '#c8a63c', vein: '#6a5420', spots: ['#5a4a3a'], n: 0.08};
        const SICK = {base: '#768468', dark: '#5c6850', light: '#8c9a7c', vein: '#4e5a42', spots: ['#7cff4a'], spotChance: 0.45};
        const GLOW = '#7cff4a';
        SPECS.glowing_ghoul = {
            res: 64, seed: 1642, noCoplanarFaces: true, glow: GLOW,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'right_leg', parent: 'root', pivot: [-2, 13, 0], cubes: [O([-3, 0, -1.5], [2.5, 13, 3], SUIT, {f: [[0, 0, 3, 3, '#3a3020']]})]},
                {name: 'left_leg', parent: 'root', pivot: [2, 13, 0], cubes: [O([0.5, 0, -1.5], [2.25, 13, 3], SICK, {f: [[0, 0, 3, 5, '#7a6018'], [1, 8, 1, 1, GLOW]]})]},
                {name: 'body', parent: 'root', pivot: [0, 12, 0], cubes: [
                    O([-4, 12, -2], [8, 11, 4], SUIT, {f: [[4, 3, 3, 4, '#7a8a6a'], [5, 4, 1, 1, GLOW], [2, 7, 2, 2, GLOW]], k: [[1, 2, 5, 5, '#7a8a6a'], [2, 3, 2, 2, GLOW]]}),
                    O([1, 17, -3], [3.5, 4, 1.5], SICK, {f: [[1, 1, 1, 1, GLOW]]}),
                    O([-3, 19, 1.5], [4, 4.5, 3], SICK, {k: [[1, 1, 2, 2, GLOW]], tp: [[1, 1, 1, 1, GLOW]]})]},
                {name: 'head', parent: 'body', pivot: [0, 22, -1], cubes: [
                    // like the brute's (part B3h): a skull pushed forward with three glowing eyes and a dark maw in the lower face, a row of
                    // upper teeth before it, a growth on top; the jaw under it drops open
                    O([-3.5, 23.2, -5], [7, 6, 7], SICK, {f: [[1, 1, 1, 1, GLOW], [4, 0, 1, 1, GLOW], [5, 2, 1, 1, GLOW], [1, 4, 5, 2, MAW]], tp: [[3, 1, 1, 4, GLOW]]}),
                    ...[[-2.0, 1.5], [-0.9, 1.0], [0.2, 1.5], [1.3, 1.0], [2.2, 1.5]].map(([x, h]) => fang(x, 25.15 - h, h, -5.1)),
                    O([1, 28.6, -4], [3, 2, 3], SICK, {tp: [[1, 1, 1, 1, GLOW]], f: [[1, 0, 1, 1, GLOW]]})]},
                {name: 'jaw', parent: 'head', pivot: [0, 23.4, -1], cubes: [O([-3, 21.6, -5.5], [6, 2, 5], SICK, {tp: [[1, 0, 4, 3, MAW]], f: [[4, 1, 1, 1, GLOW]]}),
                    ...[[-1.9, 1.0], [-0.8, 0.5], [0.4, 1.0], [1.5, 0.5]].map(([x, h]) => fang(x, 23.45, h, -5.15))]},
                {name: 'right_arm', parent: 'body', pivot: [-5, 21, 0], cubes: [O([-6.5, 9, -1.5], [3, 13, 3], SUIT, {f: [[0, 9, 3, 4, '#7a8a6a'], [1, 11, 1, 1, GLOW]]})]},
                {name: 'left_arm', parent: 'body', pivot: [5, 21, 0], cubes: [O([3.5, 15, -2.5], [4, 7, 5], SICK, {f: [[1, 2, 1, 1, GLOW]], sd: [[2, 1, 1, 1, GLOW]]})]},
                {name: 'left_forearm', parent: 'left_arm', pivot: [5.5, 15.5, 0], cubes: [
                    O([3, 6, -3], [6, 10, 6], SICK, {f: [[1, 2, 2, 2, GLOW], [4, 6, 1, 1, GLOW]], sd: [[2, 3, 2, 2, GLOW]], k: [[3, 1, 2, 2, GLOW]]}),
                    O([4, 3, -2.5], [1, 3.5, 1], BONE), O([6, 2.5, -2.5], [1, 4.5, 1], BONE), O([7.5, 3, -2.5], [1, 3.5, 1], BONE)]}
            ],
            animations: {
                'animation.glowing_ghoul.idle': {length: 3, loop: 'loop', bones: {
                    body: {r: loopOf(3, t => [R2(14 + 3 * Math.sin(2 * Math.PI * t)), 0, R2(3 * Math.sin(2 * Math.PI * (t + 0.3)))])},
                    right_arm: {r: loopOf(3, t => [R2(-10 + 5 * Math.sin(2 * Math.PI * t)), 0, 4])},
                    left_arm: {r: loopOf(3, t => [R2(-6 + 4 * Math.sin(2 * Math.PI * (t + 0.5))), 0, -10])},
                    left_forearm: {r: loopOf(3, t => [R2(-14 - 4 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    jaw: {r: loopOf(3, t => [R2(8 + 8 * Math.sin(4 * Math.PI * t)), 0, 0])}}},
                // a limping shamble: the healthy leg takes long steps, the sick one drags
                'animation.glowing_ghoul.walk': {length: 1.4, loop: 'loop', bones: {
                    right_leg: {r: loopOf(1.4, t => [R2(30 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    left_leg: {r: loopOf(1.4, t => [R2(-14 * Math.cos(2 * Math.PI * t)), 0, R2(-4 + 3 * Math.sin(2 * Math.PI * t))])},
                    body: {r: loopOf(1.4, t => [R2(18 + 4 * Math.sin(4 * Math.PI * t)), R2(6 * Math.cos(2 * Math.PI * t)), R2(-7 * Math.cos(2 * Math.PI * t))]),
                        p: loopOf(1.4, t => [0, R2(-0.9 * Math.abs(Math.sin(2 * Math.PI * t))), 0])},
                    right_arm: {r: loopOf(1.4, t => [R2(-60 + 15 * Math.cos(2 * Math.PI * (t + 0.5))), 0, 5])},
                    left_arm: {r: loopOf(1.4, t => [R2(10 + 12 * Math.cos(2 * Math.PI * t)), 0, -12])},
                    left_forearm: {r: loopOf(1.4, t => [R2(-20 - 8 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    jaw: {r: loopOf(1.4, t => [R2(10 + 10 * Math.sin(2 * Math.PI * t)), 0, 0])}}},
                'animation.glowing_ghoul.attack': move(0.7, {
                    body: {r: K([0, [14, 0, 0]], [0.3, [6, -25, 0]], [0.45, [26, 25, 0]], [0.7, [14, 0, 0]])},
                    left_arm: {r: K([0, [0, 0, -10]], [0.3, [-120, 10, -30]], [0.45, [-30, -20, 10]], [0.7, [0, 0, -10]])},
                    left_forearm: {r: K([0, [-15, 0, 0]], [0.3, [-50, 0, 0]], [0.45, [-5, 0, 0]], [0.7, [-15, 0, 0]])},
                    jaw: {r: K([0, [5, 0, 0]], [0.3, [35, 0, 0]], [0.7, [5, 0, 0]])}}),
                'animation.glowing_ghoul.spit': move(0.8, {
                    body: {r: K([0, [14, 0, 0]], [0.45, [-12, 0, 0]], [0.6, [28, 0, 0]], [0.8, [14, 0, 0]])},
                    head: {r: K([0, [0, 0, 0]], [0.45, [-25, 0, 0]], [0.6, [15, 0, 0]], [0.8, [0, 0, 0]])},
                    jaw: {r: K([0, [5, 0, 0]], [0.45, [20, 0, 0]], [0.6, [60, 0, 0]], [0.8, [5, 0, 0]])}})
            }
        };

        // the brute (second version, part B3e): no golem but a heap of sick flesh. Pale dead skin over raw muscle, a hunch of
        // pulsing tumours, a ridge of vertebrae through the skin, ribs breaking out of its left side, two tendrils from the back;
        // the right arm swelled into a club with bone shards and a clawed fist, the left one long and thin with claws; a low skull
        // with three eyes and a jaw full of separate teeth. Every growth moves on its own.
        const PALE = {base: '#857068', dark: '#6a544c', light: '#9c8880', vein: '#5a1e22', spots: ['#8a2c28', '#6e2c26']};
        const MUSCLE = {base: '#8a2c28', dark: '#6c1f1d', light: '#a4423a', vein: '#4a1214', spots: ['#c25a4c']};
        const TUMOR = {base: '#9a4a3e', dark: '#74342c', light: '#b86a58', vein: '#5a1e22', spots: ['#c8b84a', '#d8c86a'], spotChance: 0.5};
        const tooth = (x, y, z, h) => fang(x + 0.3, y, Math.round(h + 0.5) - 0.5, z + 0.3);
        /** A bone, claw or tooth-like growth: whole pixels on the texture (part B3i), kept where it was by its middle. */
        const bone = (o, s, rot, pivot) => {
            const size = s.map(v => Math.max(1, Math.round(v)));
            const origin = o.map((v, k) => v + (s[k] - size[k]) / 2);
            return C(origin, size, {c: '#d8cfb5', n: 0.09, edge: false}, rot ? {rot, pivot} : undefined);
        };
        SPECS.brute = {
            res: 128, seed: 1653, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'hips', parent: 'root', pivot: [0, 13, 0], cubes: [O([-6, 10, -3.5], [12, 6, 8], PALE)]},
                {name: 'belly', parent: 'hips', pivot: [0, 15, -3], cubes: [O([-4.5, 11, -6], [9, 7, 4], MUSCLE, {f: [[3, 2, 2, 1, '#4a1214'], [5, 4, 1, 2, '#4a1214']]})]},
                {name: 'right_leg', parent: 'hips', pivot: [-4, 12, 0], cubes: [O([-7, 5.5, -2.5], [5.5, 7, 5.5], PALE)]},
                {name: 'right_shin', parent: 'right_leg', pivot: [-4.25, 6, 0], cubes: [O([-6.5, 1, -2.25], [4.5, 5.5, 5], PALE)]},
                {name: 'right_foot', parent: 'right_shin', pivot: [-4.25, 1.5, 0], cubes: [O([-7, 0.2, -4.5], [5.5, 2, 6.5], PALE),
                    bone([-6.8, 0, -5.6], [1, 1.2, 1.5]), bone([-4.75, 0, -5.8], [1, 1.2, 1.7]), bone([-2.7, 0, -5.6], [1, 1.2, 1.5])]},
                {name: 'left_leg', parent: 'hips', pivot: [4, 12, 0], cubes: [O([1.5, 5.5, -2.5], [5.5, 7, 5.5], MUSCLE)]},
                {name: 'left_shin', parent: 'left_leg', pivot: [4.25, 6, 0], cubes: [O([2, 1, -2.25], [4.5, 5.5, 5], PALE)]},
                {name: 'left_foot', parent: 'left_shin', pivot: [4.25, 1.5, 0], cubes: [O([1.5, 0.2, -4.5], [5.5, 2, 6.5], PALE),
                    bone([1.8, 0, -5.6], [1, 1.2, 1.5]), bone([3.75, 0, -5.8], [1, 1.2, 1.7]), bone([5.8, 0, -5.6], [1, 1.2, 1.5])]},
                {name: 'torso', parent: 'hips', pivot: [0, 15, 0], cubes: [
                    O([-8, 15, -5], [16, 13, 10], PALE, {f: [[4, 3, 2, 1, '#a4423a'], [9, 6, 3, 1, '#6c1f1d']], k: [[3, 4, 1, 3, '#a4423a'], [11, 7, 2, 1, '#a4423a']]}),
                    O([-7, 26, -2], [14, 6, 9], MUSCLE),
                    // the ribs breaking out of the left side, and the vertebrae through the back
                    bone([7.6, 18, -3.6], [1.2, 6, 0.8]), bone([7.6, 18.5, -1.4], [1.2, 5.5, 0.8]), bone([7.6, 19, 0.8], [1.2, 5, 0.8]),
                    bone([-0.75, 31.6, 0.5], [1.5, 2.2, 1.5]), bone([-0.75, 31.4, 3.2], [1.5, 2.4, 1.5]), bone([-0.75, 30.6, 5.6], [1.5, 2, 1.5]),
                    bone([-0.75, 24.3, 4.6], [1.5, 1.5, 1.6]), bone([-0.75, 21.5, 4.6], [1.5, 1.5, 1.6]), bone([-0.75, 18.5, 4.6], [1.5, 1.5, 1.6])]},
                {name: 'tumor_1', parent: 'torso', pivot: [4.5, 24, 5], cubes: [O([2.5, 22, 4.5], [4, 3.8, 3.5], TUMOR)]},
                {name: 'tumor_2', parent: 'torso', pivot: [-5.25, 20, 5], cubes: [O([-7, 18.5, 4.3], [3.5, 3.5, 3], TUMOR)]},
                {name: 'tumor_3', parent: 'torso', pivot: [-7.5, 30, -1], cubes: [O([-9.5, 28.5, -3.2], [4, 3.3, 4], TUMOR)]},
                {name: 'tendril_1', parent: 'torso', pivot: [-2.5, 29, 6], cubes: [O([-3, 28.5, 6.2], [1, 1, 6], MUSCLE, {}, {rot: [-35, 10, 0], pivot: [-2.5, 29, 6]})]},
                {name: 'tendril_2', parent: 'torso', pivot: [3, 27, 6], cubes: [O([2.5, 26.5, 6.2], [1, 1, 5], MUSCLE, {}, {rot: [-20, -15, 0], pivot: [3, 27, 6]})]},
                {name: 'head', parent: 'torso', pivot: [0, 27, -5], cubes: [
                    // whole pixels (part B3k): a head of 6.5 left a row of its texture empty, seen in game as a hole
                    O([-3.5, 24, -11], [7, 7, 7], PALE, {f: [[1, 1, 1, 1, EYE], [4, 0, 1, 1, EYE], [5, 2, 1, 1, EYE]], tp: [[2, 1, 2, 2, '#a4423a']]}),
                    O([1.5, 29.5, -9.5], [3, 2.5, 3], TUMOR),
                    tooth(-2.8, 23.7, -11.4, 1.5), tooth(-1.6, 23.9, -11.4, 1.1), tooth(-0.3, 23.5, -11.4, 1.7), tooth(1.0, 23.8, -11.4, 1.2), tooth(2.2, 23.6, -11.4, 1.5)]},
                {name: 'jaw', parent: 'head', pivot: [0, 25, -6], cubes: [
                    O([-3, 22.1, -11.5], [6, 2, 6], MUSCLE),
                    tooth(-2.05, 24.05, -11.2, 1.2), tooth(-0.75, 24.05, -11.2, 0.9), tooth(0.55, 24.05, -11.2, 1.3), tooth(1.65, 24.05, -11.2, 1.0)]},
                {name: 'right_arm', parent: 'torso', pivot: [-9, 26, 0], cubes: [
                    O([-16.5, 16, -4], [9, 11.8, 8], PALE, {f: [[2, 3, 3, 2, '#a4423a']], sd: [[3, 5, 2, 3, '#8a2c28']]}),
                    bone([-15.5, 17, 3.6], [1.5, 1.5, 3], [25, 0, 0], [-14.75, 17.75, 4]), bone([-17, 21, -1], [2.5, 1.5, 1.5])]},
                {name: 'right_forearm', parent: 'right_arm', pivot: [-12, 17, 0], cubes: [
                    O([-18.5, 4, -5.5], [10.8, 14, 11], MUSCLE, {f: [[2, 3, 3, 2, '#857068'], [6, 8, 2, 3, '#857068']]}),
                    bone([-17.5, 13, -6.4], [1.5, 3, 1.5], [-30, 0, 0], [-16.75, 14.5, -5.6]), bone([-13, 15, -6.6], [1.5, 2.5, 1.5], [-25, 0, 0], [-12.25, 16, -5.8]),
                    bone([-19.3, 9, -1], [1.5, 1.5, 3], [0, 0, 30], [-18.5, 9.75, 0.5])]},
                {name: 'right_hand', parent: 'right_forearm', pivot: [-13, 4.5, -1], cubes: [
                    O([-18, 1, -6], [10, 3.5, 10], PALE, {bt: [[2, 2, 2, 2, '#6a544c'], [6, 5, 2, 2, '#6a544c']]}),
                    bone([-17.6, 0.1, -7.6], [1.6, 2.5, 2]), bone([-15, -0.2, -7.9], [1.6, 2.8, 2.2]), bone([-12.4, -0.1, -7.8], [1.6, 2.7, 2.1]), bone([-9.9, 0.2, -7.4], [1.5, 2.4, 1.9]),
                    bone([-17.4, 3.8, -6.8], [1.2, 1.4, 1.2]), bone([-14.6, 4.1, -6.9], [1.2, 1.4, 1.2]), bone([-11.8, 4.0, -6.8], [1.2, 1.4, 1.2])]},
                {name: 'left_arm', parent: 'torso', pivot: [8.5, 26, 0], cubes: [O([7.5, 15.2, -2.5], [4.5, 11.8, 5], MUSCLE)]},
                {name: 'left_forearm', parent: 'left_arm', pivot: [9.75, 15.5, 0], cubes: [O([7.75, 4, -2.25], [4, 12, 4.5], PALE)]},
                {name: 'left_hand', parent: 'left_forearm', pivot: [9.75, 4.5, -1], cubes: [
                    bone([7.9, 0.4, -2.8], [1, 4, 1], [-15, 0, 0], [8.4, 4.4, -2.3]), bone([9.3, 0, -3.1], [1, 4.4, 1], [-15, 0, 0], [9.8, 4.4, -2.6]),
                    bone([10.7, 0.4, -2.8], [1, 4, 1], [-15, 0, 0], [11.2, 4.4, -2.3])]}
            ],
            animations: (() => {
                const T = 'torso';
                const pulse = (length, phase, amount) => loopOf(length, t => { const k = R2(1 + amount * (0.5 + 0.5 * Math.sin(2 * Math.PI * (t + phase)))); return [k, k, k]; });
                const living = length => ({
                    tumor_1: {s: pulse(length, 0, 0.14)}, tumor_2: {s: pulse(length, 0.33, 0.16)}, tumor_3: {s: pulse(length, 0.66, 0.12)},
                    belly: {s: loopOf(length, t => [1, 1, R2(1 + 0.08 * Math.sin(2 * Math.PI * t))])},
                    tendril_1: {r: loopOf(length, t => [R2(12 * Math.sin(2 * Math.PI * t)), R2(18 * Math.sin(2 * Math.PI * (t + 0.2))), 0])},
                    tendril_2: {r: loopOf(length, t => [R2(10 * Math.sin(2 * Math.PI * (t + 0.5))), R2(-15 * Math.sin(2 * Math.PI * (t + 0.7))), 0])}});
                return {
                    'animation.brute.idle': {length: 3, loop: 'loop', bones: Object.assign(living(3), {
                        [T]: {r: loopOf(3, t => [R2(24 + 2 * Math.sin(2 * Math.PI * t)), 0, R2(1.5 * Math.sin(2 * Math.PI * (t + 0.25)))]), p: loopOf(3, t => [0, R2(-0.4 + 0.4 * Math.cos(2 * Math.PI * t)), 0])},
                        // a sudden twitch of the head now and then
                        head: {r: K([0, [-18, 0, 0]], [1.6, [-18, 0, 0]], [1.7, [-14, 18, 10]], [1.85, [-18, -6, -4]], [2.1, [-18, 0, 0]], [3, [-18, 0, 0]])},
                        jaw: {r: loopOf(3, t => [R2(8 + 8 * Math.sin(4 * Math.PI * t)), 0, 0])},
                        right_arm: {r: loopOf(3, t => [R2(-22 + 3 * Math.sin(2 * Math.PI * t)), 0, 5])},
                        right_forearm: {r: loopOf(3, t => [R2(-6 - 3 * Math.sin(2 * Math.PI * t)), 0, 0])},
                        right_hand: {r: loopOf(3, t => [R2(4 + 6 * Math.sin(2 * Math.PI * (t + 0.3))), 0, 0])},
                        left_arm: {r: loopOf(3, t => [R2(-18 + 3 * Math.sin(2 * Math.PI * (t + 0.5))), 0, -6])},
                        left_hand: {r: loopOf(3, t => [R2(-10 * (0.5 + 0.5 * Math.sin(6 * Math.PI * t))), 0, 0])}})},
                    'animation.brute.walk': (() => {
                        const g = ikGait({length: 1.6, thigh: 6.5, shin: 5, rest: 11.5, hip: 10.9, stride: 3.2, lift: 2.2, stance: 0.6, bob: 0.9,
                            sway: 6, pelvis: 6, twist: 5, lean: 26, hips: 'hips', torso: T, feet: true,
                            arms: {right_arm: [24, -16, 1, 0.08], left_arm: [18, -14, -1, 0.08]},
                            forearms: {right_forearm: [8, 14, 1], left_forearm: [12, 14, -1]}});
                        Object.assign(g.bones, living(1.6), {
                            head: {r: loopOf(1.6, t => [R2(-20 + 4 * Math.sin(4 * Math.PI * t)), R2(6 * Math.sin(2 * Math.PI * t)), 0])},
                            jaw: {r: loopOf(1.6, t => [R2(10 + 8 * Math.sin(2 * Math.PI * t)), 0, 0])}});
                        return g;
                    })(),
                    'animation.brute.attack': move(0.9, {
                        [T]: {r: K([0, [24, 0, 0]], [0.35, [-4, 18, 0]], [0.5, [40, -12, 0]], [0.9, [24, 0, 0]])},
                        right_arm: {r: K([0, [-22, 0, 5]], [0.35, [-170, 0, 15]], [0.5, [-35, 0, 0]], [0.9, [-22, 0, 5]])},
                        right_forearm: {r: K([0, [-6, 0, 0]], [0.35, [-35, 0, 0]], [0.5, [0, 0, 0]], [0.9, [-6, 0, 0]])},
                        right_hand: {r: K([0, [4, 0, 0]], [0.35, [-30, 0, 0]], [0.5, [25, 0, 0]], [0.9, [4, 0, 0]])},
                        hips: {p: K([0, [0, 0, 0]], [0.35, [0, 0.5, 1]], [0.5, [0, -1.5, -1.5]], [0.9, [0, 0, 0]])},
                        head: {r: K([0, [-18, 0, 0]], [0.35, [-30, 0, 0]], [0.5, [-5, 0, 0]], [0.9, [-18, 0, 0]])},
                        jaw: {r: K([0, [6, 0, 0]], [0.35, [45, 0, 0]], [0.9, [6, 0, 0]])}}),
                    'animation.brute.roar': move(0.85, {
                        [T]: {r: K([0, [24, 0, 0]], [0.3, [-14, 0, 0]], [0.65, [-16, 0, 0]], [0.85, [26, 0, 0]])},
                        head: {r: K([0, [-18, 0, 0]], [0.3, [-45, 0, 0]], [0.45, [-45, 8, 6]], [0.65, [-45, -8, -6]], [0.85, [-18, 0, 0]])},
                        jaw: {r: K([0, [6, 0, 0]], [0.3, [65, 0, 0]], [0.65, [65, 0, 0]], [0.85, [6, 0, 0]])},
                        right_arm: {r: K([0, [-22, 0, 5]], [0.3, [-45, 0, 55]], [0.65, [-45, 0, 55]], [0.85, [20, 0, 10]])},
                        left_arm: {r: K([0, [-18, 0, -6]], [0.3, [-45, 0, -60]], [0.65, [-45, 0, -60]], [0.85, [20, 0, -10]])},
                        tumor_1: {s: K([0, [1, 1, 1]], [0.4, [1.3, 1.3, 1.3]], [0.85, [1, 1, 1]])},
                        tumor_2: {s: K([0, [1, 1, 1]], [0.45, [1.3, 1.3, 1.3]], [0.85, [1, 1, 1]])},
                        tumor_3: {s: K([0, [1, 1, 1]], [0.5, [1.25, 1.25, 1.25]], [0.85, [1, 1, 1]])},
                        tendril_1: {r: K([0, [0, 0, 0]], [0.4, [-40, 30, 0]], [0.85, [0, 0, 0]])},
                        tendril_2: {r: K([0, [0, 0, 0]], [0.4, [-40, -30, 0]], [0.85, [0, 0, 0]])}}),
                    'animation.brute.charge': {length: 0.5, loop: 'loop', bones: Object.assign(ikGait({length: 0.5, thigh: 6.5, shin: 5, rest: 11.5, hip: 10.3,
                        stride: 5, lift: 3.2, stance: 0.45, bob: 1.6, sway: 3, pelvis: 4, twist: 2, lean: 45, hips: 'hips', torso: T, feet: true,
                        arms: {right_arm: [10, 25, 1, 0], left_arm: [10, 25, -1, 0]}, forearms: {right_forearm: [5, 5, 1], left_forearm: [5, 5, -1]}}).bones,
                        living(0.5), {head: {r: loopOf(0.5, () => [-40, 0, 0])}, jaw: {r: loopOf(0.5, t => [R2(35 + 10 * Math.sin(2 * Math.PI * t)), 0, 0])}})},
                    'animation.brute.leap': move(0.5, {
                        hips: {p: K([0, [0, 0, 0]], [0.15, [0, -3, 0]], [0.3, [0, 1, 0]], [0.5, [0, 1, 0]])},
                        right_leg: {r: K([0, [0, 0, 0]], [0.15, [-40, 0, 0]], [0.3, [15, 0, 0]], [0.5, [-30, 0, 0]])},
                        left_leg: {r: K([0, [0, 0, 0]], [0.15, [-40, 0, 0]], [0.3, [15, 0, 0]], [0.5, [-30, 0, 0]])},
                        right_shin: {r: K([0, [0, 0, 0]], [0.15, [70, 0, 0]], [0.3, [5, 0, 0]], [0.5, [50, 0, 0]])},
                        left_shin: {r: K([0, [0, 0, 0]], [0.15, [70, 0, 0]], [0.3, [5, 0, 0]], [0.5, [50, 0, 0]])},
                        [T]: {r: K([0, [24, 0, 0]], [0.15, [45, 0, 0]], [0.3, [-5, 0, 0]], [0.5, [10, 0, 0]])},
                        right_arm: {r: K([0, [-22, 0, 5]], [0.15, [30, 0, 10]], [0.3, [-150, 0, 20]], [0.5, [-150, 0, 20]])},
                        left_arm: {r: K([0, [-18, 0, -6]], [0.15, [30, 0, -10]], [0.3, [-150, 0, -20]], [0.5, [-150, 0, -20]])}}, true),
                    'animation.brute.land': move(0.7, {
                        hips: {p: K([0, [0, 1, 0]], [0.1, [0, -3.5, 0]], [0.7, [0, 0, 0]])},
                        right_leg: {r: K([0, [-30, 0, 0]], [0.1, [-45, 0, 0]], [0.7, [0, 0, 0]])},
                        left_leg: {r: K([0, [-30, 0, 0]], [0.1, [-45, 0, 0]], [0.7, [0, 0, 0]])},
                        right_shin: {r: K([0, [50, 0, 0]], [0.1, [80, 0, 0]], [0.7, [0, 0, 0]])},
                        left_shin: {r: K([0, [50, 0, 0]], [0.1, [80, 0, 0]], [0.7, [0, 0, 0]])},
                        [T]: {r: K([0, [10, 0, 0]], [0.1, [55, 0, 0]], [0.7, [24, 0, 0]])},
                        right_arm: {r: K([0, [-150, 0, 20]], [0.1, [-25, 0, 25]], [0.7, [-22, 0, 5]])},
                        left_arm: {r: K([0, [-150, 0, -20]], [0.1, [-25, 0, -25]], [0.7, [-18, 0, -6]])}}),
                    'animation.brute.stun': move(2.0, {
                        [T]: {r: K([0, [24, 0, 0]], [0.2, [0, 0, 0]], [0.6, [28, 0, 12]], [1.0, [28, 0, -12]], [1.4, [28, 0, 10]], [1.8, [26, 0, -4]], [2.0, [24, 0, 0]])},
                        head: {r: K([0, [-18, 0, 0]], [0.6, [0, 20, 0]], [1.0, [0, -20, 0]], [1.4, [0, 15, 0]], [2.0, [-18, 0, 0]])},
                        right_arm: {r: K([0, [-22, 0, 5]], [0.6, [5, 0, 20]], [1.4, [5, 0, 20]], [2.0, [-22, 0, 5]])},
                        left_arm: {r: K([0, [-18, 0, -6]], [0.6, [5, 0, -20]], [1.4, [5, 0, -20]], [2.0, [-18, 0, -6]])}}),
                    // death: it reels back, drops to its knees and falls forward onto its belly, arms sprawled; the growths go limp
                    'animation.brute.dead': move(2.2, {
                        root: {r: K([0, [0, 0, 0]], [0.35, [-8, 0, 4]], [0.9, [6, 0, -2]], [1.6, [84, 0, -4]], [1.8, [80, 0, -4]], [2.2, [82, 0, -4]]),
                            p: K([0, [0, 0, 0]], [0.9, [0, -2, 0]], [1.6, [0, 4.5, 15]], [2.2, [0, 4.5, 15]])},
                        hips: {p: K([0, [0, 0, 0]], [0.9, [0, -5, 0]], [2.2, [0, -2, 0]])},
                        right_leg: {r: K([0, [0, 0, 0]], [0.9, [-55, 0, 4]], [1.6, [-10, 0, 8]], [2.2, [-12, 0, 8]])},
                        left_leg: {r: K([0, [0, 0, 0]], [0.9, [-45, 0, -4]], [1.6, [-4, 0, -10]], [2.2, [-6, 0, -10]])},
                        right_shin: {r: K([0, [0, 0, 0]], [0.9, [95, 0, 0]], [1.6, [40, 0, 0]], [2.2, [45, 0, 0]])},
                        left_shin: {r: K([0, [0, 0, 0]], [0.9, [85, 0, 0]], [1.6, [25, 0, 0]], [2.2, [30, 0, 0]])},
                        [T]: {r: K([0, [24, 0, 0]], [0.35, [-6, 0, 0]], [0.9, [30, 0, 0]], [1.6, [0, 0, 0]], [2.2, [2, 0, 0]])},
                        head: {r: K([0, [-18, 0, 0]], [0.35, [-40, 0, 0]], [1.6, [-30, 30, 10]], [2.2, [-32, 34, 12]])},
                        jaw: {r: K([0, [6, 0, 0]], [0.35, [55, 0, 0]], [2.2, [30, 0, 0]])},
                        right_arm: {r: K([0, [-22, 0, 5]], [0.35, [10, 0, 30]], [1.6, [-150, 0, 20]], [2.2, [-155, 0, 22]])},
                        left_arm: {r: K([0, [-18, 0, -6]], [0.35, [10, 0, -35]], [1.6, [-120, 0, -40]], [2.2, [-124, 0, -42]])},
                        right_hand: {r: K([0, [0, 0, 0]], [2.2, [30, 0, 0]])},
                        tendril_1: {r: K([0, [0, 0, 0]], [2.2, [35, 20, 0]])},
                        tendril_2: {r: K([0, [0, 0, 0]], [2.2, [40, -20, 0]])},
                        tumor_1: {s: K([0, [1, 1, 1]], [2.2, [0.9, 0.9, 0.9]])}}, true)
                };
            })()
        };

        // ------------------------------------------------------------ 1.9.0, block C: the mutated farm animals
        // The same flesh as the hound and the brute: skin torn off down to raw muscle, bone breaking out, separate teeth, maws
        // where there were none, tendrils and tumours that move on their own. Every growth goes into the body (no two faces in
        // one plane).
        const pulseOf = (length, phase, amount) => loopOf(length, t => { const k = R2(1 + amount * (0.5 + 0.5 * Math.sin(2 * Math.PI * (t + phase)))); return [k, k, k]; });
        const swayOf = (length, phase, x, y) => loopOf(length, t => [R2(x * Math.sin(2 * Math.PI * (t + phase))), R2(y * Math.sin(2 * Math.PI * (t + phase + 0.25))), 0]);
        const HOOF = '#2a1a16';

        // the cow: a bloated hide splitting over raw flesh; the left flank torn open to the ribs, a toothed maw on the back,
        // one horn grown into a long crooked spike, a muzzle split into jaws with teeth, a cluster of eyes on the cheek
        const COWHIDE = {base: '#c9bfa8', dark: '#a89c84', light: '#ddd4c0', vein: '#8a3a3a', spots: ['#8a2c28', '#6e2c26'], spotChance: 0.2};
        const PATCH = '#4a3628', PATCH_D = '#36281e';
        SPECS.mutated_cow = {
            res: 128, seed: 1901, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'body', parent: 'root', pivot: [0, 12, 0], cubes: [
                    O([-6, 10, -9], [12, 10, 17], COWHIDE, {sd: [[1, 1, 6, 5, PATCH], [2, 2, 3, 2, PATCH_D], [10, 3, 5, 6, PATCH], [12, 5, 2, 2, PATCH_D]], tp: [[1, 2, 5, 6, PATCH], [7, 9, 4, 5, PATCH], [2, 3, 3, 4, '#6a2420']], f: [[2, 1, 6, 4, PATCH]], k: [[5, 2, 5, 5, PATCH]]}),
                    O([5, 11, -6], [2, 7, 10], RAW, {sd: [[2, 1, 2, 2, '#c25a4c'], [6, 4, 2, 1, '#4a1214']]}),
                    bone([6.6, 12, -5], [1, 5, 1]), bone([6.6, 12, -3], [1, 5, 1]), bone([6.6, 12, -1], [1, 5, 1]), bone([6.6, 12, 1], [1, 5, 1]),
                    O([-3, 8.5, -1], [6, 3, 6], TUMOR),
                    bone([-0.5, 19.5, -7], [1, 2, 1]), bone([-0.5, 19.5, -4], [1, 3, 1]),
                    O([-2.5, 19, 1], [5, 2, 5], RAW, {tp: [[1, 1, 3, 3, MAW]]}),
                    fang(-1.6, 20.75, 1.5, 1.5), fang(0, 20.75, 1, 1.5), fang(1.6, 20.75, 1.5, 1.5),
                    fang(-1.6, 20.75, 1, 5.5), fang(0.2, 20.75, 1.5, 5.5), fang(1.6, 20.75, 1, 5.5)]},
                {name: 'tumor_1', parent: 'body', pivot: [3, 20, 3], cubes: [O([1, 19.5, 3.5], [4, 4, 4], TUMOR)]},
                {name: 'tumor_2', parent: 'body', pivot: [-6, 15, 4], cubes: [O([-7.5, 13, 2], [3, 4, 4], TUMOR)]},
                {name: 'tendril_1', parent: 'body', pivot: [-2, 17.5, 7.5], cubes: [O([-2.5, 17, 7.5], [1, 1, 7], RAW, {}, {rot: [-35, 15, 0], pivot: [-2, 17.5, 7.5]})]},
                {name: 'tendril_2', parent: 'body', pivot: [2, 16.5, 7.5], cubes: [O([1.5, 16, 7.5], [1, 1, 6], RAW, {}, {rot: [-20, -20, 0], pivot: [2, 16.5, 7.5]})]},
                {name: 'tendril_3', parent: 'body', pivot: [-4, 19.5, -3], cubes: [O([-4.5, 19, -3.5], [1, 6, 1], RAW, {}, {rot: [10, 0, 25], pivot: [-4, 19.5, -3]})]},
                {name: 'head', parent: 'body', pivot: [0, 17, -9], cubes: [
                    O([-4, 12.5, -15.5], [8, 7, 7], COWHIDE, {f: [[0, 0, 3, 4, PATCH], [1, 1, 1, 1, EYE], [6, 1, 1, 1, EYE], [4, 0, 1, 1, EYE]], sd: [[0, 0, 4, 4, PATCH]], tp: [[3, 2, 2, 3, '#8a2c28']]}),
                    O([-3, 13.5, -19], [6, 3, 4], RAW, {bt: [[0, 0, 6, 4, MAW]]}),
                    ...[[-2.3, 1.5], [-1.2, 1.0], [-0.1, 1.5], [1.0, 1.0], [2.1, 1.5]].map(([x, h]) => fang(x, 13.75 - h, h, -18.5)),
                    O([-5, 15, -14], [2, 3, 3], RAW, {sd: [[0, 0, 1, 1, EYE], [2, 1, 1, 1, EYE], [1, 2, 1, 1, EYE]]}),
                    bone([-5, 19, -12], [1, 3, 1], [0, 0, 20], [-4.5, 19, -11.5]),
                    bone([4, 19, -12], [1, 4, 1], [0, 0, -30], [4.5, 19, -11.5]),
                    bone([6, 22.3, -12], [1, 4, 1], [-15, 0, -70], [6.5, 22.3, -11.5])]},
                {name: 'jaw', parent: 'head', pivot: [0, 12, -15], cubes: [O([-3, 10, -19], [6, 2, 4], RAW, {tp: [[0, 0, 6, 4, MAW]]}),
                    ...[[-1.6, 1.0], [-0.4, 1.5], [0.8, 1.0], [1.9, 1.5]].map(([x, h]) => fang(x, 12.25, h, -17.9))]},
                {name: 'front_right_leg', parent: 'body', pivot: [-3.5, 10.5, -6], cubes: [O([-5, 0, -7.5], [3, 11, 3], COWHIDE, {f: [[0, 9, 3, 2, HOOF]]})]},
                {name: 'front_left_leg', parent: 'body', pivot: [3.5, 10.5, -6], cubes: [O([2, 0, -7.5], [3, 11, 3], RAW, {f: [[0, 9, 3, 2, HOOF]]}),
                    bone([4.6, 5, -7], [1, 3, 1])]},
                {name: 'back_right_leg', parent: 'body', pivot: [-3.5, 10.5, 5.5], cubes: [O([-5, 0, 4], [3, 11, 3], COWHIDE, {f: [[0, 2, 3, 4, PATCH], [0, 9, 3, 2, HOOF]]})]},
                {name: 'back_left_leg', parent: 'body', pivot: [3.5, 10.5, 5.5], cubes: [O([2, 0, 4], [3, 11, 3], COWHIDE, {f: [[0, 9, 3, 2, HOOF]]})]}
            ],
            animations: (() => {
                const living = length => ({
                    tumor_1: {s: pulseOf(length, 0, 0.15)}, tumor_2: {s: pulseOf(length, 0.4, 0.12)},
                    tendril_1: {r: swayOf(length, 0, 14, 18)}, tendril_2: {r: swayOf(length, 0.5, 12, -15)}, tendril_3: {r: swayOf(length, 0.25, 15, 10)}});
                return {
                    'animation.mutated_cow.idle': {length: 2.5, loop: 'loop', bones: Object.assign(living(2.5), {
                        body: {p: loopOf(2.5, t => [0, R2(-0.3 + 0.3 * Math.cos(2 * Math.PI * t)), 0])},
                        head: {r: K([0, [0, 0, 0]], [1.4, [0, 0, 0]], [1.5, [-6, 14, 12]], [1.65, [4, -8, -6]], [1.9, [0, 0, 0]], [2.5, [0, 0, 0]])},
                        jaw: {r: loopOf(2.5, t => [R2(10 + 10 * Math.sin(2 * Math.PI * t)), 0, 0])}})},
                    'animation.mutated_cow.walk': {length: 0.8, loop: 'loop', bones: Object.assign(living(0.8), {
                        front_right_leg: {r: loopOf(0.8, t => [R2(32 * Math.cos(2 * Math.PI * t)), 0, 0])},
                        back_left_leg: {r: loopOf(0.8, t => [R2(32 * Math.cos(2 * Math.PI * t)), 0, 0])},
                        front_left_leg: {r: loopOf(0.8, t => [R2(-26 * Math.cos(2 * Math.PI * (t + 0.08))), 0, 0])},
                        back_right_leg: {r: loopOf(0.8, t => [R2(-32 * Math.cos(2 * Math.PI * t)), 0, 0])},
                        body: {r: loopOf(0.8, t => [0, 0, R2(3 * Math.sin(2 * Math.PI * t))]), p: loopOf(0.8, t => [0, R2(0.7 * Math.abs(Math.sin(2 * Math.PI * t))), 0])},
                        jaw: {r: loopOf(0.8, t => [R2(16 + 8 * Math.sin(2 * Math.PI * t)), 0, 0])}})},
                    // it lowers the crooked horn and rams, the jaws wide
                    'animation.mutated_cow.attack': move(0.6, {
                        body: {p: K([0, [0, 0, 0]], [0.2, [0, 0, 1.5]], [0.32, [0, 0, -3]], [0.6, [0, 0, 0]])},
                        head: {r: K([0, [0, 0, 0]], [0.2, [-20, 0, 0]], [0.32, [35, -15, 0]], [0.6, [0, 0, 0]])},
                        jaw: {r: K([0, [10, 0, 0]], [0.2, [55, 0, 0]], [0.36, [5, 0, 0]], [0.6, [10, 0, 0]])}})
                };
            })()
        };

        // the pig: a sick, bristle-less hide; the snout split into a toothed maw, tusks grown through the lips, a ridge of bone
        // spikes along the back, the right flank opened to the ribs, a tumour on the rump and a fleshy tendril for a tail
        const PIGSKIN = {base: '#b48478', dark: '#946258', light: '#ca9e92', vein: '#7a2a2a', spots: ['#8a2c28', '#6e2c26'], spotChance: 0.35};
        SPECS.mutated_pig = {
            res: 128, seed: 1902, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'body', parent: 'root', pivot: [0, 9, 0], cubes: [
                    O([-5, 6, -7], [10, 8, 14], PIGSKIN, {tp: [[3, 4, 3, 2, '#8a2c28']], bt: [[2, 3, 6, 6, '#946258']]}),
                    O([-6, 8, -3], [2, 5, 6], RAW, {sd: [[1, 1, 2, 2, '#c25a4c']]}),
                    bone([-6.4, 8.5, -2.4], [1, 4, 1]), bone([-6.4, 8.5, -0.4], [1, 4, 1]), bone([-6.4, 8.5, 1.6], [1, 4, 1]),
                    bone([-0.5, 13.5, -5], [1, 2, 1], [-20, 0, 0], [0, 14, -4.5]), bone([-0.5, 13.5, -2], [1, 3, 1], [-20, 0, 0], [0, 14, -1.5]),
                    bone([-0.5, 13.5, 1], [1, 3, 1], [-20, 0, 0], [0, 14, 1.5]), bone([-0.5, 13.5, 4], [1, 2, 1], [-20, 0, 0], [0, 14, 4.5])]},
                {name: 'tumor_1', parent: 'body', pivot: [2.5, 13, 4], cubes: [O([1, 12.5, 3.5], [3, 3, 4], TUMOR)]},
                {name: 'tail', parent: 'body', pivot: [0, 11, 7], cubes: [O([-0.5, 10.5, 6.5], [1, 1, 6], RAW, {}, {rot: [-25, 0, 0], pivot: [0, 11, 7]})]},
                {name: 'head', parent: 'body', pivot: [0, 10, -7], cubes: [
                    O([-4, 6.5, -13.5], [8, 7, 7], PIGSKIN, {f: [[1, 1, 1, 1, EYE], [6, 1, 1, 1, EYE], [5, 3, 1, 1, EYE]], tp: [[2, 2, 3, 2, '#8a2c28']]}),
                    O([-2.5, 9.5, -16], [5, 3, 3], RAW, {bt: [[0, 0, 5, 3, MAW]], f: [[1, 0, 1, 1, '#4a1214'], [3, 0, 1, 1, '#4a1214']]}),
                    ...[[-1.8, 1.0], [-0.6, 1.5], [0.6, 1.0], [1.8, 1.5]].map(([x, h]) => fang(x, 9.75 - h, h, -15.6)),
                    bone([-4, 7, -15], [1, 4, 1], [-25, 0, 0], [-3.5, 7.5, -14.5]), bone([3, 7, -15], [1, 4, 1], [-25, 0, 0], [3.5, 7.5, -14.5])]},
                {name: 'jaw', parent: 'head', pivot: [0, 8, -13], cubes: [O([-2.5, 6, -16], [5, 2, 3], RAW, {tp: [[0, 0, 5, 3, MAW]]}),
                    ...[[-1.4, 1.0], [0, 1.5], [1.4, 1.0]].map(([x, h]) => fang(x, 8.25, h, -14.4))]},
                {name: 'front_right_leg', parent: 'body', pivot: [-3, 6.5, -4.5], cubes: [O([-4.5, 0, -6], [3, 7, 3], PIGSKIN, {f: [[0, 5, 3, 2, HOOF]]})]},
                {name: 'front_left_leg', parent: 'body', pivot: [3, 6.5, -4.5], cubes: [O([1.5, 0, -6], [3, 7, 3], PIGSKIN, {f: [[0, 5, 3, 2, HOOF]]})]},
                {name: 'back_right_leg', parent: 'body', pivot: [-3, 6.5, 4.5], cubes: [O([-4.5, 0, 3], [3, 7, 3], RAW, {f: [[0, 5, 3, 2, HOOF]]})]},
                {name: 'back_left_leg', parent: 'body', pivot: [3, 6.5, 4.5], cubes: [O([1.5, 0, 3], [3, 7, 3], PIGSKIN, {f: [[0, 5, 3, 2, HOOF]]})]}
            ],
            animations: {
                'animation.mutated_pig.idle': {length: 2, loop: 'loop', bones: {
                    tumor_1: {s: pulseOf(2, 0, 0.18)}, tail: {r: swayOf(2, 0, 18, 25)},
                    body: {p: loopOf(2, t => [0, R2(-0.2 + 0.2 * Math.cos(2 * Math.PI * t)), 0])},
                    jaw: {r: loopOf(2, t => [R2(8 + 8 * Math.sin(4 * Math.PI * t)), 0, 0])}}},
                'animation.mutated_pig.walk': {length: 0.5, loop: 'loop', bones: {
                    tumor_1: {s: pulseOf(0.5, 0, 0.1)}, tail: {r: swayOf(0.5, 0, 20, 10)},
                    front_right_leg: {r: loopOf(0.5, t => [R2(35 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    back_left_leg: {r: loopOf(0.5, t => [R2(35 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    front_left_leg: {r: loopOf(0.5, t => [R2(-35 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    back_right_leg: {r: loopOf(0.5, t => [R2(-35 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    body: {p: loopOf(0.5, t => [0, R2(0.6 * Math.abs(Math.sin(2 * Math.PI * t))), 0])},
                    jaw: {r: loopOf(0.5, t => [R2(14 + 8 * Math.sin(2 * Math.PI * t)), 0, 0])}}},
                'animation.mutated_pig.attack': move(0.4, {
                    body: {p: K([0, [0, 0, 0]], [0.12, [0, 0, 1]], [0.22, [0, 0, -2]], [0.4, [0, 0, 0]])},
                    head: {r: K([0, [0, 0, 0]], [0.12, [-15, 0, 0]], [0.22, [15, 0, 0]], [0.4, [0, 0, 0]])},
                    jaw: {r: K([0, [8, 0, 0]], [0.12, [50, 0, 0]], [0.24, [0, 0, 0]], [0.4, [8, 0, 0]])}})
            }
        };

        // the chicken: plucked to sore skin with a few dirty feathers, a long naked neck with a second head grown from its side,
        // the beak open on teeth, bone claws on the stumps of the wings and on the feet, a growth on the back
        const PLUCKED = {base: '#d0b8a4', dark: '#b09884', light: '#e4d0c0', vein: '#8a3a3a', spots: ['#8a2c28', '#efe8d4'], spotChance: 0.4};
        const BEAK = {c: '#c8962a', n: 0.08, edge: false};
        SPECS.mutated_chicken = {
            res: 64, seed: 1903, noCoplanarFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'body', parent: 'root', pivot: [0, 6, 0], cubes: [
                    O([-3, 5, -4], [6, 6, 8], PLUCKED, {sd: [[2, 1, 2, 2, '#efe8d4'], [5, 3, 1, 1, '#efe8d4']], k: [[1, 1, 2, 2, '#efe8d4']]})]},
                {name: 'tumor_1', parent: 'body', pivot: [1, 11, 1], cubes: [O([-1, 10.5, -0.5], [3, 3, 3], TUMOR)]},
                {name: 'right_wing', parent: 'body', pivot: [-3, 10, -1], cubes: [O([-4.5, 6.5, -3], [2, 4, 6], PLUCKED, {sd: [[1, 1, 3, 2, '#efe8d4']]}),
                    bone([-5, 5.5, -3.5], [1, 2, 1])]},
                {name: 'left_wing', parent: 'body', pivot: [3, 10, -1], cubes: [O([2.5, 6.5, -3], [2, 4, 6], PLUCKED, {sd: [[2, 1, 3, 2, '#efe8d4']]}),
                    bone([4, 5.5, -3.5], [1, 2, 1])]},
                {name: 'neck', parent: 'body', pivot: [0, 10.5, -3.5], cubes: [O([-1, 10, -4.5], [2, 4, 2], PLUCKED, {f: [[0, 1, 1, 1, '#8a2c28']]})]},
                {name: 'head', parent: 'neck', pivot: [0, 14, -3.5], cubes: [
                    O([-1.5, 13.5, -6], [3, 3, 3], PLUCKED, {f: [[0, 0, 1, 1, EYE], [2, 0, 1, 1, EYE], [1, 1, 1, 1, EYE]]}),
                    C([-1, 14.5, -7.5], [2, 1, 2], BEAK),
                    O([-0.5, 12, -6.5], [1, 2, 1], RAW),
                    fang(-0.7, 14.25, 0.5, -7.0), fang(0.7, 14.25, 0.5, -7.0)]},
                {name: 'second_head', parent: 'neck', pivot: [1, 12.5, -3.5], cubes: [
                    O([0.5, 11.25, -5], [2, 2, 2], PLUCKED, {f: [[0, 0, 1, 1, EYE]], sd: [[1, 0, 1, 1, EYE]]}),
                    C([1, 11.75, -6.5], [1, 1, 2], BEAK)]},
                {name: 'right_leg', parent: 'body', pivot: [-1.5, 6, 0], cubes: [C([-2, 0.5, -0.5], [1, 6, 1], {c: '#c8962a', n: 0.08, edge: false}),
                    bone([-2.7, 0, -2], [1, 1, 2]), bone([-1.3, 0, -2], [1, 1, 2]), bone([-1.95, 0, 0.8], [1, 1, 1])]},
                {name: 'left_leg', parent: 'body', pivot: [1.5, 6, 0], cubes: [C([1, 0.5, -0.5], [1, 6, 1], {c: '#c8962a', n: 0.08, edge: false}),
                    bone([0.3, 0, -2], [1, 1, 2]), bone([1.7, 0, -2], [1, 1, 2]), bone([1.05, 0, 0.8], [1, 1, 1])]}
            ],
            animations: {
                'animation.mutated_chicken.idle': {length: 1.5, loop: 'loop', bones: {
                    tumor_1: {s: pulseOf(1.5, 0, 0.15)},
                    neck: {r: loopOf(1.5, t => [R2(6 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    second_head: {r: K([0, [0, 0, 30]], [0.6, [0, 0, 30]], [0.7, [20, 25, 50]], [0.85, [-10, -10, 20]], [1.0, [0, 0, 30]], [1.5, [0, 0, 30]])},
                    right_wing: {r: loopOf(1.5, t => [0, 0, R2(4 + 4 * Math.sin(4 * Math.PI * t))])},
                    left_wing: {r: loopOf(1.5, t => [0, 0, R2(-4 - 4 * Math.sin(4 * Math.PI * t))])}}},
                'animation.mutated_chicken.walk': {length: 0.4, loop: 'loop', bones: {
                    right_leg: {r: loopOf(0.4, t => [R2(40 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    left_leg: {r: loopOf(0.4, t => [R2(-40 * Math.cos(2 * Math.PI * t)), 0, 0])},
                    neck: {r: loopOf(0.4, t => [R2(12 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    second_head: {r: loopOf(0.4, t => [R2(15 * Math.sin(2 * Math.PI * (t + 0.3))), 0, 30])},
                    right_wing: {r: loopOf(0.4, t => [0, 0, R2(20 + 20 * Math.sin(4 * Math.PI * t))])},
                    left_wing: {r: loopOf(0.4, t => [0, 0, R2(-20 - 20 * Math.sin(4 * Math.PI * t))])},
                    body: {p: loopOf(0.4, t => [0, R2(0.5 * Math.abs(Math.sin(2 * Math.PI * t))), 0])}}},
                'animation.mutated_chicken.attack': move(0.35, {
                    neck: {r: K([0, [0, 0, 0]], [0.12, [-25, 0, 0]], [0.2, [40, 0, 0]], [0.35, [0, 0, 0]])}})
            }
        };

        // ------------------------------------------------------------ 1.9.0, block D: the new mutants
        const legSwing = (length, amp, phase) => loopOf(length, t => [R2(amp * Math.cos(2 * Math.PI * (t + phase))), 0, 0]);

        // the crawler: a pale blind thing of the deep caves, a centipede the size of a dog; three segments on six thin legs,
        // a cluster of small eyes, two bone mandibles, a row of spines on its back that is all that shows above the ground when
        // it moves under it
        const CAVE = {base: '#c8bca8', dark: '#a89a84', light: '#ddd2c0', vein: '#8a3a3a', spots: ['#6e2c26', '#efe8d4'], spotChance: 0.35};
        const PLATE = {base: '#9a8a6e', dark: '#7a6a52', light: '#b0a084', vein: '#5a4a36', spots: ['#6e2c26'], spotChance: 0.2};
        // a spider's leg: the thigh out and up from the side of the body, the shin down to the ground at its end
        const crawlerLeg = (x, z, side) => {
            // the thigh tilted up; the shin hangs from its end down to the ground
            const thigh = O([side > 0 ? x : x - 4, 4.5, z], [4, 1, 1], CAVE, {}, {rot: [0, 0, side * 25], pivot: [x, 5, z + 0.5]});
            const tipX = x + side * 4 * Math.cos(25 * Math.PI / 180), tipY = 5 + 4 * Math.sin(25 * Math.PI / 180);
            const shin = C([R2(tipX - 0.5), 0, z], [1, Math.round(tipY), 1], {c: '#d8cfb5', n: 0.08, edge: false});
            return [thigh, shin];
        };
        SPECS.crawler = {
            res: 64, seed: 1911, noCoplanarFaces: true, separateFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'body', parent: 'root', pivot: [0, 4, 0], cubes: [
                    O([-3.5, 2, -5], [7, 4, 8], CAVE, {tp: [[1, 1, 2, 2, '#8a2c28']]}),
                    O([-4, 5.75, -4.5], [8, 1, 3], PLATE), O([-4, 5.75, -1.25], [8, 1, 3], PLATE),
                    bone([-0.5, 5.5, -4], [1, 2, 1]), bone([-0.5, 5.5, -1.5], [1, 3, 1]), bone([-0.5, 5.5, 1], [1, 2, 1])]},
                {name: 'leg_fr', parent: 'body', pivot: [-3.5, 5, -3], cubes: crawlerLeg(-3.25, -3.5, -1)},
                {name: 'leg_fl', parent: 'body', pivot: [3.5, 5, -3], cubes: crawlerLeg(3.25, -3.5, 1)},
                {name: 'leg_mr', parent: 'body', pivot: [-3.5, 5, 1], cubes: crawlerLeg(-3.25, 0.5, -1)},
                {name: 'leg_ml', parent: 'body', pivot: [3.5, 5, 1], cubes: crawlerLeg(3.25, 0.5, 1)},
                {name: 'segment_2', parent: 'body', pivot: [0, 4, 3], cubes: [O([-3, 2.25, 2.5], [6, 3, 6], CAVE), O([-3.5, 5, 3.25], [7, 1, 2], PLATE), O([-3.5, 5, 6], [7, 1, 2], PLATE),
                    bone([-0.5, 4.75, 4], [1, 2, 1]), bone([-0.5, 4.75, 6.5], [1, 2, 1])]},
                {name: 'leg_br', parent: 'segment_2', pivot: [-3, 5, 5.5], cubes: crawlerLeg(-2.75, 5, -1)},
                {name: 'leg_bl', parent: 'segment_2', pivot: [3, 5, 5.5], cubes: crawlerLeg(2.75, 5, 1)},
                {name: 'segment_3', parent: 'segment_2', pivot: [0, 4, 8], cubes: [O([-2.5, 2.5, 8], [5, 2, 5], CAVE), O([-3, 4.25, 9], [6, 1, 2], PLATE),
                    bone([-0.5, 3, 12.5], [1, 1, 3])]},
                {name: 'head', parent: 'body', pivot: [0, 4, -5], cubes: [
                    O([-3, 1.5, -9.5], [6, 4, 5], CAVE, {f: [[1, 1, 1, 1, EYE], [4, 1, 1, 1, EYE], [2, 0, 1, 1, EYE], [3, 2, 1, 1, EYE], [1, 2, 1, 1, '#4a1214'], [4, 2, 1, 1, '#4a1214']], bt: [[1, 1, 4, 3, MAW]]}),
                    fang(-1.4, 1.75, 1, -9.0), fang(0, 1.75, 1.5, -9.0), fang(1.4, 1.75, 1, -9.0)]},
                {name: 'mandible_right', parent: 'head', pivot: [-2.5, 2.5, -9], cubes: [bone([-3.3, 1.2, -12], [1, 1, 3]), bone([-2.6, 1.2, -12.6], [1, 1, 1])]},
                {name: 'mandible_left', parent: 'head', pivot: [2.5, 2.5, -9], cubes: [bone([2.3, 1.2, -12], [1, 1, 3]), bone([1.6, 1.2, -12.6], [1, 1, 1])]}
            ],
            animations: (() => {
                const wiggle = (length, amount) => ({segment_2: {r: loopOf(length, t => [0, R2(amount * Math.sin(2 * Math.PI * t)), 0])},
                    segment_3: {r: loopOf(length, t => [0, R2(amount * Math.sin(2 * Math.PI * (t - 0.25))), 0])}});
                const snap = length => ({mandible_right: {r: loopOf(length, t => [0, R2(10 + 12 * Math.sin(4 * Math.PI * t)), 0])},
                    mandible_left: {r: loopOf(length, t => [0, R2(-10 - 12 * Math.sin(4 * Math.PI * t)), 0])}});
                const legs = length => ({leg_fr: {r: legSwing(length, 30, 0)}, leg_fl: {r: legSwing(length, 30, 0.5)}, leg_mr: {r: legSwing(length, 30, 0.5)},
                    leg_ml: {r: legSwing(length, 30, 0)}, leg_br: {r: legSwing(length, 30, 0)}, leg_bl: {r: legSwing(length, 30, 0.5)}});
                return {
                    'animation.crawler.idle': {length: 2, loop: 'loop', bones: Object.assign(wiggle(2, 6), snap(2))},
                    'animation.crawler.walk': {length: 0.4, loop: 'loop', bones: Object.assign(wiggle(0.4, 12), legs(0.4), snap(0.4))},
                    // under the ground: only the spines of its back above it, moving
                    'animation.crawler.burrowed': {length: 0.6, loop: 'loop', bones: Object.assign({root: {p: loopOf(0.6, t => [0, R2(-5.5 + 0.3 * Math.sin(2 * Math.PI * t)), 0])}}, wiggle(0.6, 10))},
                    'animation.crawler.burrow': move(0.5, {root: {p: K([0, [0, 0, 0]], [0.15, [0, 1, 0]], [0.5, [0, -5.5, 0]])},
                        body: {r: K([0, [0, 0, 0]], [0.15, [-20, 0, 0]], [0.5, [10, 0, 0]])}}, true),
                    'animation.crawler.emerge': move(0.5, {root: {p: K([0, [0, -5.5, 0]], [0.15, [0, 3, 0]], [0.5, [0, 0, 0]])},
                        body: {r: K([0, [0, 0, 0]], [0.15, [-35, 0, 0]], [0.5, [0, 0, 0]])},
                        mandible_right: {r: K([0, [0, 40, 0]], [0.2, [0, -10, 0]], [0.5, [0, 10, 0]])},
                        mandible_left: {r: K([0, [0, -40, 0]], [0.2, [0, 10, 0]], [0.5, [0, -10, 0]])}}),
                    'animation.crawler.attack': move(0.35, {head: {r: K([0, [0, 0, 0]], [0.12, [-20, 0, 0]], [0.22, [15, 0, 0]], [0.35, [0, 0, 0]])},
                        mandible_right: {r: K([0, [0, 10, 0]], [0.12, [0, 45, 0]], [0.2, [0, -15, 0]], [0.35, [0, 10, 0]])},
                        mandible_left: {r: K([0, [0, -10, 0]], [0.12, [0, -45, 0]], [0.2, [0, 15, 0]], [0.35, [0, -10, 0]])}})
                };
            })()
        };

        // the screamer: a ghoul of the late stage, starved to bones; ribs through the skin of its chest, a swollen throat sac
        // that fills before a scream, a jaw that drops far open on long teeth, thin arms with claws
        SPECS.screamer = {
            res: 64, seed: 1912, noCoplanarFaces: true, separateFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'right_leg', parent: 'root', pivot: [-1.5, 12, 0], cubes: [O([-2.5, 0, -1], [2, 12.5, 2], SICK, {f: [[0, 10, 2, 2, '#3a3020']]})]},
                {name: 'left_leg', parent: 'root', pivot: [1.5, 12, 0], cubes: [O([0.5, 0, -1], [2, 12.5, 2], SICK)]},
                {name: 'body', parent: 'root', pivot: [0, 12, 0], cubes: [
                    O([-3, 12, -2], [6, 9, 4], SICK, {k: [[1, 2, 4, 1, '#4e5a42']]}),
                    bone([-2.4, 14, -2.6], [1, 1, 1]), bone([-2.4, 16, -2.6], [1, 1, 1]), bone([1.4, 14, -2.6], [1, 1, 1]), bone([1.4, 16, -2.6], [1, 1, 1]),
                    O([-1.5, 13, -2.8], [3, 4, 1.5], RAW)]},
                {name: 'throat', parent: 'body', pivot: [0, 19.5, -2], cubes: [O([-2, 18, -4], [4, 3, 3], TUMOR)]},
                {name: 'head', parent: 'body', pivot: [0, 21, -1], cubes: [
                    O([-3, 21.5, -4], [6, 5, 6], SICK, {f: [[1, 1, 1, 1, '#c8d050'], [4, 1, 1, 1, '#c8d050'], [1, 3, 4, 2, MAW]], tp: [[2, 1, 2, 3, '#8a2c28']]}),
                    O([-2.5, 26, -2.5], [5, 3, 5], TUMOR), O([0.5, 27.5, -3], [2, 2, 2], TUMOR),
                    ...[[-1.8, 1.5], [-0.6, 2.0], [0.6, 2.0], [1.8, 1.5]].map(([x, h]) => fang(x, 21.75 - h, h, -3.6))]},
                {name: 'jaw', parent: 'head', pivot: [0, 21.5, -1], cubes: [O([-2.5, 18.5, -4.5], [5, 2.5, 4], RAW, {tp: [[0, 0, 5, 3, MAW]]}),
                    ...[[-1.6, 1.5], [-0.4, 2.0], [0.8, 2.0], [1.9, 1.5]].map(([x, h]) => fang(x, 20.75, h, -4.1))]},
                {name: 'right_arm', parent: 'body', pivot: [-4.5, 20, 0], cubes: [O([-5.75, 7, -1], [2, 13.5, 2], SICK),
                    bone([-6, 5, -1.4], [1, 2.5, 1]), bone([-4.6, 5, -1.4], [1, 2.5, 1])]},
                {name: 'left_arm', parent: 'body', pivot: [4.5, 20, 0], cubes: [O([3.75, 7, -1], [2, 13.5, 2], SICK),
                    bone([3.6, 5, -1.4], [1, 2.5, 1]), bone([5, 5, -1.4], [1, 2.5, 1])]}
            ],
            animations: {
                'animation.screamer.idle': {length: 2.5, loop: 'loop', bones: {
                    body: {r: loopOf(2.5, t => [R2(18 + 3 * Math.sin(2 * Math.PI * t)), 0, R2(3 * Math.sin(2 * Math.PI * (t + 0.3)))])},
                    throat: {s: pulseOf(2.5, 0, 0.12)}, jaw: {r: loopOf(2.5, t => [R2(10 + 6 * Math.sin(4 * Math.PI * t)), 0, 0])},
                    right_arm: {r: loopOf(2.5, t => [R2(-8 + 4 * Math.sin(2 * Math.PI * t)), 0, 3])}, left_arm: {r: loopOf(2.5, t => [R2(-8 + 4 * Math.sin(2 * Math.PI * (t + 0.5))), 0, -3])}}},
                'animation.screamer.walk': {length: 1.2, loop: 'loop', bones: {
                    right_leg: {r: legSwing(1.2, 28, 0)}, left_leg: {r: legSwing(1.2, 28, 0.5)},
                    body: {r: loopOf(1.2, t => [R2(20 + 3 * Math.sin(4 * Math.PI * t)), R2(5 * Math.cos(2 * Math.PI * t)), R2(-5 * Math.cos(2 * Math.PI * t))])},
                    right_arm: {r: legSwing(1.2, 20, 0.5)}, left_arm: {r: legSwing(1.2, 20, 0)},
                    throat: {s: pulseOf(1.2, 0, 0.08)}, jaw: {r: loopOf(1.2, t => [R2(12 + 6 * Math.sin(2 * Math.PI * t)), 0, 0])}}},
                'animation.screamer.attack': move(0.5, {
                    right_arm: {r: K([0, [0, 0, 0]], [0.2, [-110, 0, 20]], [0.32, [-20, 0, -10]], [0.5, [0, 0, 0]])},
                    jaw: {r: K([0, [10, 0, 0]], [0.2, [40, 0, 0]], [0.5, [10, 0, 0]])}}),
                // it throws its head back, the throat swells, the jaw drops wide, the arms spread
                'animation.screamer.scream': move(1.6, {
                    body: {r: K([0, [18, 0, 0]], [0.3, [-15, 0, 0]], [1.3, [-18, 0, 0]], [1.6, [18, 0, 0]])},
                    head: {r: K([0, [0, 0, 0]], [0.3, [-35, 0, 0]], [0.8, [-30, 6, 4]], [1.3, [-35, -6, -4]], [1.6, [0, 0, 0]])},
                    jaw: {r: K([0, [10, 0, 0]], [0.3, [75, 0, 0]], [1.3, [75, 0, 0]], [1.6, [10, 0, 0]])},
                    throat: {s: K([0, [1, 1, 1]], [0.3, [1.6, 1.6, 1.6]], [1.3, [1.5, 1.5, 1.5]], [1.6, [1, 1, 1]])},
                    right_arm: {r: K([0, [0, 0, 0]], [0.3, [-30, 0, 70]], [1.3, [-30, 0, 70]], [1.6, [0, 0, 0]])},
                    left_arm: {r: K([0, [0, 0, 0]], [0.3, [-30, 0, -70]], [1.3, [-30, 0, -70]], [1.6, [0, 0, 0]])}})
            }
        };

        // the rat: a big mutated rat of the ruins, mangy, with raw patches, teeth out and a naked fleshy tail
        const FUR = {base: '#4e4440', dark: '#3a322e', light: '#665a54', vein: '#6a2420', spots: ['#8a2c28', '#b86a58'], spotChance: 0.4};
        SPECS.rat = {
            res: 64, seed: 1913, noCoplanarFaces: true, separateFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'body', parent: 'root', pivot: [0, 2, 0], cubes: [O([-1.5, 1, -3], [3, 3, 5], FUR, {tp: [[1, 1, 1, 2, '#8a2c28']]}),
                    bone([-0.5, 3.5, -2], [1, 1, 1]), bone([-0.5, 3.5, 0], [1, 1, 1])]},
                {name: 'head', parent: 'body', pivot: [0, 2.5, -3], cubes: [O([-1, 1.5, -5.5], [2, 2, 3], FUR, {sd: [[0, 0, 1, 1, '#c8302a']], f: [[0, 1, 2, 1, '#3a322e']]}),
                    C([-0.5, 2, -6], [1, 1, 1], {c: '#c8908a', n: 0.06, edge: false}),
                    O([-1.5, 3.25, -4], [1, 1, 1], RAW), O([0.5, 3.25, -4], [1, 1, 1], RAW),
                    fang(-0.4, 1.75, 0.5, -5.6), fang(0.4, 1.75, 0.5, -5.6)]},
                {name: 'tail', parent: 'body', pivot: [0, 2.5, 2], cubes: [O([-0.5, 2, 1.5], [1, 1, 5], RAW, {}, {rot: [-10, 0, 0], pivot: [0, 2.5, 2]})]},
                {name: 'leg_fr', parent: 'body', pivot: [-1, 1.5, -2], cubes: [O([-1.75, 0, -2.5], [1, 2, 1], FUR)]},
                {name: 'leg_fl', parent: 'body', pivot: [1, 1.5, -2], cubes: [O([0.75, 0, -2.5], [1, 2, 1], FUR)]},
                {name: 'leg_br', parent: 'body', pivot: [-1, 1.5, 1], cubes: [O([-1.75, 0, 0.5], [1, 2, 1], FUR)]},
                {name: 'leg_bl', parent: 'body', pivot: [1, 1.5, 1], cubes: [O([0.75, 0, 0.5], [1, 2, 1], FUR)]}
            ],
            animations: {
                'animation.rat.idle': {length: 1, loop: 'loop', bones: {head: {r: loopOf(1, t => [R2(6 * Math.sin(4 * Math.PI * t)), R2(10 * Math.sin(2 * Math.PI * t)), 0])},
                    tail: {r: swayOf(1, 0, 10, 20)}}},
                'animation.rat.walk': {length: 0.25, loop: 'loop', bones: {leg_fr: {r: legSwing(0.25, 45, 0)}, leg_bl: {r: legSwing(0.25, 45, 0)},
                    leg_fl: {r: legSwing(0.25, 45, 0.5)}, leg_br: {r: legSwing(0.25, 45, 0.5)}, tail: {r: swayOf(0.25, 0, 5, 25)},
                    body: {p: loopOf(0.25, t => [0, R2(0.3 * Math.abs(Math.sin(2 * Math.PI * t))), 0])}}},
                'animation.rat.attack': move(0.25, {head: {r: K([0, [0, 0, 0]], [0.08, [-25, 0, 0]], [0.15, [20, 0, 0]], [0.25, [0, 0, 0]])},
                    body: {p: K([0, [0, 0, 0]], [0.08, [0, 0, 0.5]], [0.15, [0, 0, -1]], [0.25, [0, 0, 0]])}})
            }
        };

        // the hunter: lean and dark, eyeless, crouched on long digitigrade legs, arms down to the ground ending in long claws,
        // a head that is mostly a ring of teeth, a ridge of bone along the back
        const DARKSKIN = {base: '#2e3438', dark: '#22272a', light: '#3e464a', vein: '#1a1e20', spots: ['#6c1f1d'], spotChance: 0.12};
        SPECS.hunter = {
            res: 64, seed: 1914, noCoplanarFaces: true, separateFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'right_leg', parent: 'root', pivot: [-2, 12, 1], cubes: [O([-3, 0, 0], [2, 12.5, 2], DARKSKIN, {f: [[0, 10, 2, 2, '#14181a']]})]},
                {name: 'left_leg', parent: 'root', pivot: [2, 12, 1], cubes: [O([1, 0, 0], [2, 12.5, 2], DARKSKIN, {f: [[0, 10, 2, 2, '#14181a']]})]},
                {name: 'body', parent: 'root', pivot: [0, 12, 1], cubes: [
                    O([-3.5, 12, -2], [7, 8, 5], DARKSKIN, {f: [[2, 3, 3, 2, '#4a1214']]}),
                    bone([-0.5, 19.5, 0], [1, 2, 1]), bone([-0.5, 19.5, 2], [1, 2, 1]), bone([-0.5, 17, 2.6], [1, 1, 1]), bone([-0.5, 14.5, 2.6], [1, 1, 1])]},
                {name: 'head', parent: 'body', pivot: [0, 20, -1], cubes: [
                    O([-2.5, 19.5, -6.5], [5, 4, 5], DARKSKIN, {f: [[1, 1, 3, 2, MAW]], tp: [[1, 1, 3, 3, '#3e464a']]}),
                    ...[[-1.6, 1], [-0.5, 1.5], [0.6, 1.5], [1.7, 1]].map(([x, h]) => fang(x, 20.75 - h, h, -6.1))]},
                {name: 'jaw', parent: 'head', pivot: [0, 20, -2], cubes: [O([-2, 17.5, -6.5], [4, 2, 4], RAW, {tp: [[0, 0, 4, 4, MAW]]}),
                    ...[[-1.2, 1], [0, 1.5], [1.2, 1]].map(([x, h]) => fang(x, 19.75, h, -5.4))]},
                {name: 'right_arm', parent: 'body', pivot: [-4.5, 19, -0.5], cubes: [O([-6, 5, -1.5], [2, 14.5, 2], DARKSKIN),
                    bone([-6.3, 2.5, -2.2], [1, 3, 1]), bone([-5, 2.5, -2.2], [1, 3, 1]), bone([-6.3, 2.5, -0.8], [1, 3, 1])]},
                {name: 'left_arm', parent: 'body', pivot: [4.5, 19, -0.5], cubes: [O([4, 5, -1.5], [2, 14.5, 2], DARKSKIN),
                    bone([4.3, 2.5, -2.2], [1, 3, 1]), bone([5.7, 2.5, -2.2], [1, 3, 1]), bone([5.7, 2.5, -0.8], [1, 3, 1])]}
            ],
            animations: {
                'animation.hunter.idle': {length: 3, loop: 'loop', bones: {
                    body: {r: loopOf(3, t => [R2(32 + 2 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    head: {r: K([0, [-25, 0, 0]], [1.2, [-25, 25, 0]], [1.6, [-25, -20, 0]], [2.4, [-25, 0, 0]], [3, [-25, 0, 0]])},
                    jaw: {r: loopOf(3, t => [R2(8 + 6 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    right_arm: {r: loopOf(3, t => [R2(-30 + 3 * Math.sin(2 * Math.PI * t)), 0, 5])}, left_arm: {r: loopOf(3, t => [R2(-30 + 3 * Math.sin(2 * Math.PI * (t + 0.5))), 0, -5])}}},
                // a low stalking run, the long arms reaching ahead
                'animation.hunter.walk': {length: 0.6, loop: 'loop', bones: {
                    right_leg: {r: legSwing(0.6, 35, 0)}, left_leg: {r: legSwing(0.6, 35, 0.5)},
                    body: {r: loopOf(0.6, t => [R2(40 + 4 * Math.sin(4 * Math.PI * t)), 0, 0]), p: loopOf(0.6, t => [0, R2(-1 + 0.6 * Math.abs(Math.sin(2 * Math.PI * t))), 0])},
                    head: {r: loopOf(0.6, () => [-35, 0, 0])},
                    right_arm: {r: loopOf(0.6, t => [R2(-40 + 30 * Math.cos(2 * Math.PI * (t + 0.5))), 0, 5])}, left_arm: {r: loopOf(0.6, t => [R2(-40 + 30 * Math.cos(2 * Math.PI * t)), 0, -5])}}},
                'animation.hunter.attack': move(0.4, {
                    right_arm: {r: K([0, [-30, 0, 5]], [0.15, [-150, -10, 20]], [0.25, [-20, 10, -10]], [0.4, [-30, 0, 5]])},
                    left_arm: {r: K([0, [-30, 0, -5]], [0.18, [-150, 10, -20]], [0.3, [-20, -10, 10]], [0.4, [-30, 0, -5]])},
                    jaw: {r: K([0, [8, 0, 0]], [0.15, [50, 0, 0]], [0.4, [8, 0, 0]])}})
            }
        };

        // the drowner: a bloated, water-logged body grown over with slime and weed; gills torn into its neck, a fish-like jaw of
        // needle teeth, milky eyes, long arms with webbed claws, strands of weed hanging from its shoulders
        const BLOAT = {base: '#5e6e60', dark: '#4a584c', light: '#748476', vein: '#2a3a30', spots: ['#8a9a5a', '#3a4a3a'], spotChance: 0.45};
        const WEED = {base: '#3a5a2a', dark: '#2a4220', light: '#4e7036', n: 0.12};
        const MILK = '#c8d8c0';
        SPECS.drowner = {
            res: 64, seed: 1915, noCoplanarFaces: true, separateFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'right_leg', parent: 'root', pivot: [-2, 12, 0], cubes: [O([-4, 0, -1.5], [3, 12.5, 3], BLOAT)]},
                {name: 'left_leg', parent: 'root', pivot: [2, 12, 0], cubes: [O([1, 0, -1.5], [3, 12.5, 3], BLOAT)]},
                {name: 'body', parent: 'root', pivot: [0, 12, 0], cubes: [
                    O([-4.5, 12, -2.5], [9, 10, 6], BLOAT, {f: [[2, 2, 3, 2, '#8a9a5a']], k: [[3, 4, 2, 3, '#2a3a30']]}),
                    O([-3, 13, -4], [6, 5, 2], TUMOR)]},
                {name: 'head', parent: 'body', pivot: [0, 22, 0], cubes: [
                    O([-3, 22, -3.5], [6, 6, 6], BLOAT, {f: [[1, 1, 1, 1, MILK], [4, 1, 1, 1, MILK]], sd: [[1, 1, 1, 3, '#8a2c28'], [3, 1, 1, 3, '#8a2c28']], tp: [[1, 1, 3, 2, '#3a5a2a']]}),
                    ...[[-2.2, 1.5], [-1.1, 1.0], [0, 1.5], [1.1, 1.0], [2.2, 1.5]].map(([x, h]) => fang(x, 22.25 - h, h, -3.1))]},
                {name: 'jaw', parent: 'head', pivot: [0, 22, -1], cubes: [O([-2.5, 19.5, -4], [5, 2.5, 4], RAW, {tp: [[0, 0, 5, 4, MAW]]}),
                    ...[[-1.6, 1.0], [-0.5, 1.5], [0.6, 1.0], [1.7, 1.5]].map(([x, h]) => fang(x, 21.75, h, -3.6))]},
                {name: 'weed_1', parent: 'body', pivot: [-3.5, 22, 1], cubes: [O([-4, 16, 0.5], [1, 6, 1], WEED)]},
                {name: 'weed_2', parent: 'body', pivot: [3.5, 22, -1], cubes: [O([3, 17, -1.5], [1, 5, 1], WEED)]},
                {name: 'right_arm', parent: 'body', pivot: [-5.5, 21, 0], cubes: [O([-7.5, 7, -1.5], [3, 14.5, 3], BLOAT),
                    bone([-7.8, 5, -2.2], [1, 3, 1]), bone([-6.5, 5, -2.2], [1, 3, 1]), bone([-5.2, 5, -2.2], [1, 3, 1]), C([-7.5, 5.5, -1.9], [3, 2, 1], {c: '#3a5a2a', n: 0.12, edge: false}, {inflate: -0.2})]},
                {name: 'left_arm', parent: 'body', pivot: [5.5, 21, 0], cubes: [O([4.5, 7, -1.5], [3, 14.5, 3], BLOAT),
                    bone([4.2, 5, -2.2], [1, 3, 1]), bone([5.5, 5, -2.2], [1, 3, 1]), bone([6.8, 5, -2.2], [1, 3, 1]), C([4.5, 5.5, -1.9], [3, 2, 1], {c: '#3a5a2a', n: 0.12, edge: false}, {inflate: -0.2})]}
            ],
            animations: {
                'animation.drowner.idle': {length: 3, loop: 'loop', bones: {
                    body: {r: loopOf(3, t => [R2(8 + 3 * Math.sin(2 * Math.PI * t)), 0, R2(3 * Math.sin(2 * Math.PI * (t + 0.2)))])},
                    jaw: {r: loopOf(3, t => [R2(10 + 8 * Math.sin(2 * Math.PI * t)), 0, 0])},
                    weed_1: {r: swayOf(3, 0, 8, 6)}, weed_2: {r: swayOf(3, 0.4, 8, -6)},
                    right_arm: {r: loopOf(3, t => [R2(-6 + 4 * Math.sin(2 * Math.PI * t)), 0, 4])}, left_arm: {r: loopOf(3, t => [R2(-6 + 4 * Math.sin(2 * Math.PI * (t + 0.5))), 0, -4])}}},
                // a heavy lumbering walk on land
                'animation.drowner.walk': {length: 1.4, loop: 'loop', bones: {
                    right_leg: {r: legSwing(1.4, 22, 0)}, left_leg: {r: legSwing(1.4, 22, 0.5)},
                    body: {r: loopOf(1.4, t => [10, R2(6 * Math.cos(2 * Math.PI * t)), R2(-6 * Math.cos(2 * Math.PI * t))])},
                    right_arm: {r: legSwing(1.4, 15, 0.5)}, left_arm: {r: legSwing(1.4, 15, 0)},
                    weed_1: {r: swayOf(1.4, 0, 12, 6)}, weed_2: {r: swayOf(1.4, 0.4, 12, -6)}}},
                // under water: the body flat, the legs kicking, the arms sweeping
                'animation.drowner.swim': {length: 1, loop: 'loop', bones: {
                    root: {r: loopOf(1, () => [80, 0, 0]), p: loopOf(1, () => [0, 6, 0])},
                    right_leg: {r: legSwing(1, 25, 0)}, left_leg: {r: legSwing(1, 25, 0.5)},
                    right_arm: {r: loopOf(1, t => [R2(-150 + 40 * Math.sin(2 * Math.PI * t)), 0, R2(20 + 20 * Math.sin(2 * Math.PI * t))])},
                    left_arm: {r: loopOf(1, t => [R2(-150 + 40 * Math.sin(2 * Math.PI * t)), 0, R2(-20 - 20 * Math.sin(2 * Math.PI * t))])},
                    head: {r: loopOf(1, () => [-60, 0, 0])},
                    weed_1: {r: swayOf(1, 0, 15, 10)}, weed_2: {r: swayOf(1, 0.4, 15, -10)}}},
                'animation.drowner.attack': move(0.6, {
                    right_arm: {r: K([0, [0, 0, 0]], [0.25, [-120, 0, -20]], [0.4, [-40, 0, 10]], [0.6, [0, 0, 0]])},
                    left_arm: {r: K([0, [0, 0, 0]], [0.25, [-120, 0, 20]], [0.4, [-40, 0, -10]], [0.6, [0, 0, 0]])},
                    jaw: {r: K([0, [10, 0, 0]], [0.25, [50, 0, 0]], [0.6, [10, 0, 0]])}})
            }
        };

        // ------------------------------------------------------------ 1.9.0, block E: the wandering robot of the wanderers
        // An old work robot made over into a porter and a guard: olive and sand paint worn down to metal at the edges, no hazard
        // stripes (it is nobody's machine), one round lens, a carbine on the right forearm, a gripper on the left, a pack frame
        // with crates and a bedroll on its back.
        const OLIVE = {c: '#6e7a54', n: 0.07}, OLIVE_D = {c: '#4e5640', n: 0.07}, SAND = {c: '#b8a478', n: 0.06};
        const FRAME = {c: '#3a3e3a', n: 0.05}, GUNMETAL = {c: '#4a4e52', n: 0.05}, CRATE = {c: '#8a6a3e', n: 0.1}, CLOTH = {c: '#5a6a3a', n: 0.1, edge: false};
        const WORN = '#9aa090', LENS = '#7fc8d8';
        const paintOf = (base, extra) => Object.assign({}, base, extra || {});
        SPECS.wanderer_robot = {
            res: 64, seed: 1921, noCoplanarFaces: true, separateFaces: true,
            bones: [
                {name: 'root', pivot: [0, 0, 0], cubes: []},
                {name: 'hips', parent: 'root', pivot: [0, 11, 0], cubes: [C([-3.5, 10, -2.5], [7, 3, 5], paintOf(OLIVE_D))]},
                {name: 'right_leg', parent: 'hips', pivot: [-2.5, 10.5, 0], cubes: [C([-4, 5.5, -1.5], [3, 6, 3], paintOf(OLIVE, {f: [[0, 0, 3, 1, WORN]]}))]},
                {name: 'right_shin', parent: 'right_leg', pivot: [-2.5, 6, 0], cubes: [C([-4, 0, -2.5], [3, 6, 4], paintOf(OLIVE_D, {f: [[0, 4, 3, 2, '#2a2c2a']]}))]},
                {name: 'left_leg', parent: 'hips', pivot: [2.5, 10.5, 0], cubes: [C([1, 5.5, -1.5], [3, 6, 3], paintOf(OLIVE, {f: [[0, 0, 3, 1, WORN]]}))]},
                {name: 'left_shin', parent: 'left_leg', pivot: [2.5, 6, 0], cubes: [C([1, 0, -2.5], [3, 6, 4], paintOf(OLIVE_D, {f: [[0, 4, 3, 2, '#2a2c2a']]}))]},
                {name: 'torso', parent: 'hips', pivot: [0, 13, 0], cubes: [
                    C([-5, 12.5, -3.5], [10, 8, 7], paintOf(OLIVE, {f: [[1, 1, 8, 1, WORN], [1, 6, 8, 1, '#3a3e3a']], sd: [[1, 2, 5, 1, '#3a3e3a'], [1, 4, 5, 1, '#3a3e3a']]})),
                    C([-4, 14, -4.25], [8, 5, 1], paintOf(SAND, {f: [[0, 1, 8, 1, '#8a7a58'], [0, 3, 8, 1, '#8a7a58'], [6, 0, 2, 1, WORN]]}))]},
                {name: 'pack', parent: 'torso', pivot: [0, 16, 3.5], cubes: [
                    C([-4, 12.5, 3.25], [8, 9, 1], paintOf(FRAME)),
                    C([-4.5, 13, 4.5], [4, 4, 4], paintOf(CRATE, {f: [[0, 1, 4, 1, '#5a4428']], k: [[0, 1, 4, 1, '#5a4428']]})),
                    C([0.5, 13, 4.5], [4, 5, 4], paintOf(CRATE, {f: [[0, 2, 4, 1, '#5a4428']], k: [[0, 2, 4, 1, '#5a4428']]})),
                    C([-4, 18.5, 4.75], [8, 2, 3], CLOTH)]},
                {name: 'head', parent: 'torso', pivot: [0, 20.5, 0], cubes: [
                    C([-1, 20, -1], [2, 2, 2], paintOf(FRAME)),
                    C([-3, 21.5, -3.5], [6, 4, 6], paintOf(SAND, {f: [[2, 1, 2, 2, LENS], [0, 0, 6, 1, WORN]], tp: [[1, 1, 4, 4, '#a89468']]})),
                    C([-0.5, 22.25, -4.25], [1, 1, 1], {c: '#e8f4f8', n: 0.02, edge: false}, {inflate: 0.1})]},
                {name: 'antenna', parent: 'head', pivot: [2, 25.5, 1], cubes: [C([1.5, 25.5, 0.5], [1, 4, 1], paintOf(FRAME, {edge: false}))]},
                {name: 'right_arm', parent: 'torso', pivot: [-5.5, 19, 0], cubes: [
                    C([-8, 16.5, -2], [3, 3, 4], paintOf(OLIVE, {tp: [[0, 0, 3, 1, WORN]]})),
                    C([-7.5, 10.5, -1.5], [2, 7, 3], paintOf(FRAME)),
                    C([-8, 10, -7], [3, 3, 8], paintOf(GUNMETAL, {sd: [[1, 1, 6, 1, '#2a2c2e']]})),
                    C([-7, 11, -9], [1, 1, 2], {c: '#2a2c2e', n: 0.02, edge: false})]},
                {name: 'left_arm', parent: 'torso', pivot: [5.5, 19, 0], cubes: [
                    C([5, 16.5, -2], [3, 3, 4], paintOf(OLIVE, {tp: [[0, 0, 3, 1, WORN]]})),
                    C([5.5, 10.5, -1.5], [2, 7, 3], paintOf(FRAME))]},
                {name: 'gripper', parent: 'left_arm', pivot: [6.5, 10.5, 0], cubes: [
                    C([5.25, 8, -1.5], [1, 3, 1], paintOf(GUNMETAL, {edge: false})), C([6.75, 8, -1.5], [1, 3, 1], paintOf(GUNMETAL, {edge: false})),
                    C([6, 8, 0.5], [1, 3, 1], paintOf(GUNMETAL, {edge: false}))]}
            ],
            animations: {
                'animation.wanderer_robot.idle': {length: 4, loop: 'loop', bones: {
                    head: {r: K([0, [0, 0, 0]], [1.2, [0, 25, 0]], [2.0, [0, 25, 0]], [2.8, [0, -20, 0]], [3.4, [0, -20, 0]], [4, [0, 0, 0]])},
                    antenna: {r: swayOf(4, 0, 5, 4)},
                    torso: {p: loopOf(4, t => [0, R2(0.2 * Math.sin(2 * Math.PI * t)), 0])},
                    gripper: {r: loopOf(4, t => [R2(6 * Math.sin(4 * Math.PI * t)), 0, 0])}}},
                'animation.wanderer_robot.walk': {length: 0.8, loop: 'loop', bones: {
                    right_leg: {r: legSwing(0.8, 28, 0)}, left_leg: {r: legSwing(0.8, 28, 0.5)},
                    right_shin: {r: loopOf(0.8, t => [R2(Math.max(0, 25 * Math.sin(2 * Math.PI * t))), 0, 0])},
                    left_shin: {r: loopOf(0.8, t => [R2(Math.max(0, 25 * Math.sin(2 * Math.PI * (t + 0.5)))), 0, 0])},
                    torso: {r: loopOf(0.8, t => [0, 0, R2(3 * Math.sin(2 * Math.PI * t))]), p: loopOf(0.8, t => [0, R2(0.5 * Math.abs(Math.sin(2 * Math.PI * t))), 0])},
                    pack: {r: loopOf(0.8, t => [R2(2 * Math.sin(4 * Math.PI * t)), 0, 0])},
                    left_arm: {r: legSwing(0.8, 15, 0)}, antenna: {r: swayOf(0.8, 0, 10, 6)}}},
                // a short burst: the carbine kicks up twice
                'animation.wanderer_robot.attack': move(0.3, {
                    right_arm: {r: K([0, [0, 0, 0]], [0.05, [-8, 0, 0]], [0.12, [0, 0, 0]], [0.17, [-8, 0, 0]], [0.3, [0, 0, 0]])},
                    torso: {r: K([0, [0, 0, 0]], [0.05, [-2, 0, 0]], [0.3, [0, 0, 0]])}}),
                // its wreck: it sags to its knees and falls forward
                'animation.wanderer_robot.dead': move(1.2, {
                    root: {r: K([0, [0, 0, 0]], [0.5, [10, 0, 4]], [1.0, [80, 0, 6]], [1.2, [76, 0, 6]]), p: K([0, [0, 0, 0]], [0.5, [0, -2, 0]], [1.0, [0, 1.5, 9]], [1.2, [0, 1.5, 9]])},
                    head: {r: K([0, [0, 0, 0]], [1.2, [-20, 30, 0]])}}, true)
            }
        };
    })();

    // ------------------------------------------------------------------ pilot weapons, second version (1.6.0, part B3f)
    // After the owner's reference: dark gunmetal parts set apart from each other, the sides banded lighter and darker in rows,
    // a top rail with notches, vents in the handguards, a skeleton stock, real sights, a glowing ammo counter on the shotgun.
    // Whole pixels everywhere (fractional sizes take in their neighbours' colours on the texture). Same bones as before, so the
    // animations and the code keep working.
    (() => {
        const GM = '#5a5e64', GL = '#8d9299', GD = '#35383c', GS = '#a6acb3', BORE = '#0a0a0b', GLOW = '#dff4ff', LENS = '#7fd8ff', RED = '#d23a2e';
        const M = (base, more) => Object.assign({c: base, n: 0.07}, more || {});
        /** Rows of light and dark along a side, as on the reference: the top lit, a dark seam, a lighter band. */
        const bands = (len, h) => {
            const ops = [[0, 0, len, 1, GL]];
            if (h >= 3) ops.push([0, h - 1, len, 1, GD]);
            if (h >= 4) ops.push([0, Math.floor(h / 2), len, 1, '#70747a']);
            return ops;
        };
        const notches = (len, w) => Array.from({length: Math.floor(len / 2)}, (_, i) => [0, i * 2, w, 1, GL]);
        const vent = (x0, count, y) => Array.from({length: count}, (_, i) => [x0 + i * 2, y, 1, 1, GD]);

        SPECS.assault_rifle = Object.assign(weaponSpec(911, {
            body: [
                C([-1.5, 0, -6], [3, 4, 13], M(GM, {sd: [...bands(13, 4), [6, 1, 3, 1, GD], [7, 2, 1, 1, GS]], tp: [[1, 0, 1, 13, GD]]})),
                C([-1, 3, -15], [2, 2, 20], M(GD, {tp: notches(20, 2), sd: [[0, 0, 20, 1, GL]]})),
                C([-2, 0.5, -16], [4, 3, 11], M(GM, {sd: [...bands(11, 3), ...vent(1, 5, 1)], bt: [[1, 1, 2, 9, GD]]})),
                C([-0.5, 1.5, -22], [1, 1, 7], M(GD, {edge: false})),
                C([-1.5, 0.5, -25], [3, 3, 4], M(GM, {f: [[1, 1, 1, 1, BORE]], sd: [[1, 1, 2, 1, GD]], edge: false})),
                C([-1, -5, 1], [2, 5, 3], M(GD, {sd: [[0, 1, 3, 1, '#45484d'], [0, 3, 3, 1, '#45484d']]}), {rot: [15, 0, 0], pivot: [0, 0, 2.5]}),
                C([-1.5, -2, -2], [3, 1, 4], M(GD, {edge: false})),
                C([-1, -4, -13], [2, 5, 2], M(GD, {sd: [[0, 1, 2, 1, '#45484d'], [0, 3, 2, 1, '#45484d']]})),
                C([-1, 1, 6], [2, 2, 5], M(GM, {sd: bands(5, 2)})),
                C([-0.5, 2.2, 10], [1, 1, 7], M(GD)),
                C([-0.5, -2.2, 10], [1, 1, 7], M(GD)),
                C([-1, -1, 15.5], [2, 3, 1], M(GM)),
                C([-1.5, -3, 16], [3, 6, 2], M(GD, {k: [[1, 1, 1, 4, '#45484d']]}))
            ],
            magazine: {pivot: [0, 0, -3.5], cubes: [C([-1, -7, -5], [2, 7, 3], M(GD, {sd: [[0, 0, 3, 1, GL], [0, 3, 3, 1, '#45484d'], [0, 5, 3, 1, '#45484d']]}), {rot: [-15, 0, 0], pivot: [0, 0, -3.5], inflate: -0.1})]},
            bolt: {pivot: [-2.5, 2.5, 0], cubes: [C([-2.4, 2, -1], [1, 1, 2], M(GS, {edge: false}))]},
            sight: {pivot: [0, 5, -2], cubes: [
                C([-1.5, 4.5, -4], [3, 3, 4], M(GM, {f: [[1, 1, 1, 1, LENS]], k: [[1, 1, 1, 1, LENS]], tp: [[1, 1, 1, 2, GD]]})),
                C([-0.5, 4.5, -13], [1, 2, 1], M(GL, {edge: false}))]},
            muzzle: [0, 2, -25],
            ejection: [-2, 3, 1]
        }, magazineAnimations(2.5, 2.5, 0.8)), {res: 128});

        SPECS.battle_rifle = Object.assign(weaponSpec(912, {
            body: [
                C([-1.5, 0, -8], [3, 4, 16], M(GM, {sd: [...bands(16, 4), [8, 1, 3, 1, GD]], tp: [[1, 0, 1, 16, GD]]})),
                C([-1, 3, -16], [2, 2, 20], M(GD, {tp: notches(20, 2), sd: [[0, 0, 20, 1, GL]]})),
                C([-2, 0.5, -20], [4, 3, 13], M(GM, {sd: [...bands(13, 3), ...vent(1, 6, 1)], bt: [[1, 1, 2, 11, GD]]})),
                C([-0.5, 1.5, -30], [1, 1, 11], M(GD, {edge: false})),
                C([-1.5, 0.5, -35], [3, 3, 6], M(GM, {f: [[1, 1, 1, 1, BORE]], sd: [[1, 1, 1, 1, GD], [3, 1, 1, 1, GD]], edge: false})),
                C([-1, -5, 2], [2, 5, 3], M(GD, {sd: [[0, 1, 3, 1, '#45484d'], [0, 3, 3, 1, '#45484d']]}), {rot: [15, 0, 0], pivot: [0, 0, 3.5]}),
                C([-1.5, -2, -0.8], [3, 1, 4], M(GD, {edge: false})),
                // the folded bipod under the handguard
                C([-2.5, -1, -19], [1, 1, 8], M(GD, {edge: false})),
                C([1.5, -1, -19], [1, 1, 8], M(GD, {edge: false})),
                C([-1, -0.7, -20], [2, 1, 2], M(GM, {edge: false})),
                // the solid stock with a cheek rest
                C([-1.5, -1, 7], [3, 4, 10], M(GM, {sd: bands(10, 4)}), {inflate: -0.1}),
                C([-1, 2.5, 9], [2, 2, 5], M(GD, {edge: false})),
                C([-1.5, -4, 16], [3, 8, 2], M(GD, {k: [[1, 1, 1, 6, '#45484d']]}))
            ],
            magazine: {pivot: [0, 0, -2], cubes: [C([-1, -5, -5], [2, 6, 4], M(GD, {sd: [[0, 0, 4, 1, GL], [0, 3, 4, 1, '#45484d']]}))]},
            bolt: {pivot: [-2.5, 2.5, 2], cubes: [C([-2.4, 2, 1], [1, 1, 3], M(GS, {edge: false}))]},
            sight: {pivot: [0, 6, -2], cubes: [
                C([-1.5, 6, -8.5], [3, 3, 12], M(GD, {sd: [[0, 0, 12, 1, GL]], tp: [[1, 3, 1, 2, GM], [1, 7, 1, 2, GM]]})),
                C([-2, 5.5, -11], [4, 4, 3], M(GM, {f: [[1, 1, 2, 2, LENS], [1, 1, 1, 1, '#c8f6ff']]})),
                C([-2, 5.5, 3], [4, 4, 2], M(GM, {k: [[1, 1, 2, 2, '#2a5a6a']]})),
                C([-0.5, 4.2, -5], [1, 3, 1], M(GM, {edge: false})),
                C([-0.5, 4.2, 1], [1, 3, 1], M(GM, {edge: false}))]},
            muzzle: [0, 2, -35],
            ejection: [-2, 3, 0]
        }, magazineAnimations(2.5, 3, 1.4)), {res: 128});

        // the shotgun: a box with a glowing ammo counter on each side and a red shell light, a pump under the barrel
        const counter = [[3, 1, 6, 3, '#0c0e10'], [4, 2, 1, 1, GLOW], [6, 2, 1, 1, GLOW], [4, 1, 1, 1, '#9fb4c0'], [6, 1, 1, 1, '#9fb4c0'], [11, 1, 1, 1, RED]];
        const oldShotgun = SPECS.combat_shotgun.animations;
        SPECS.combat_shotgun = Object.assign(weaponSpec(913, {
            body: [
                C([-2, 0, -7], [4, 5, 13], M(GM, {sd: [...bands(13, 5), ...counter], tp: [[1, 0, 2, 13, GD]]})),
                C([-1, 4, -10], [2, 2, 14], M(GD, {tp: notches(14, 2), sd: [[0, 0, 14, 1, GL]]})),
                C([-1, 1.8, -18], [2, 2, 12], M(GD, {sd: [[0, 0, 12, 1, GL]]})),
                C([-1, -1, -16], [2, 2, 10], M(GM, {sd: [[0, 1, 10, 1, GD]]})),
                C([-1.5, 1.5, -20], [3, 3, 3], M(GM, {f: [[1, 1, 1, 1, BORE]], edge: false})),
                C([-1, -5, 1], [2, 5, 3], M(GD, {sd: [[0, 1, 3, 1, '#45484d'], [0, 3, 3, 1, '#45484d']]}), {rot: [15, 0, 0], pivot: [0, 0, 2.5]}),
                C([-1.5, -2, -1], [3, 1, 4], M(GD, {edge: false})),
                C([-1.5, 0.3, 5], [3, 3, 10], M(GM, {sd: bands(10, 3)})),
                C([-2, -2, 14], [4, 6, 2], M(GD, {k: [[1, 1, 2, 4, '#45484d']]}))
            ],
            magazine: {pivot: [0, -0.5, -8], cubes: [C([-0.5, -0.8, -9.3], [1, 1, 2], {c: '#c9352b', n: 0.03, k: [[0, 0, 1, 1, GL]], edge: false})]},
            bolt: {pivot: [0, 0, -11], cubes: [C([-1.5, -1.5, -14], [3, 3, 6], M(GM, {sd: [[1, 0, 1, 3, GD], [3, 0, 1, 3, GD], [5, 0, 1, 3, GD]], bt: [[1, 1, 1, 4, GD]]}))]},
            sight: {pivot: [0, 6, -9], cubes: [C([-0.5, 5.8, -9], [1, 1, 1], M(GL, {edge: false})), C([-1.5, 5.8, 2], [3, 1, 1], M(GD, {edge: false}))]},
            muzzle: [0, 3, -20],
            ejection: [-2.5, 3, 1]
        }, oldShotgun), {res: 128});
    })();

    // ------------------------------------------------------------------ pilot weapons, third version (1.6.0, part B3g)
    // The owner: bigger, so they feel big and heavy; the assault rifle's stock must be one piece with the gun. About half as big
    // again as before, thicker everywhere; the sides banded from the size of each part. Same bones as before.
    (() => {
        const GM = '#5a5e64', GL = '#8d9299', GD = '#35383c', GS = '#a6acb3', BORE = '#0a0a0b', GLOW = '#dff4ff', LENS = '#7fd8ff', RED = '#d23a2e';
        const SEAM = '#45484d', MID = '#70747a';
        const bands = (len, h) => {
            const ops = [[0, 0, len, 1, GL]];
            if (h >= 3) ops.push([0, h - 1, len, 1, GD]);
            if (h >= 4) ops.push([0, Math.floor(h / 2), len, 1, MID]);
            if (h >= 6) ops.push([0, Math.floor(h / 2) + 1, len, 1, SEAM]);
            return ops;
        };
        /** A part whose sides are banded to its own size; more: extra paint (its sd is added to the bands); opts: rot, pivot, inflate. */
        const part = (o, s, base, more, opts) => {
            const p = Object.assign({c: base, n: 0.07}, more || {});
            p.sd = bands(s[2], s[1]).concat((more && more.sd) || []);
            return C(o, s, p, opts);
        };
        const plain = (o, s, base, more, opts) => C(o, s, Object.assign({c: base, n: 0.07}, more || {}), opts);
        const notches = (len, w) => Array.from({length: Math.floor(len / 2)}, (_, i) => [0, i * 2, w, 1, GL]);
        const vents = (x0, count, y, h) => Array.from({length: count}, (_, i) => [x0 + i * 2, y, 1, h || 2, GD]);
        const grip = (z, pivotZ) => plain([-1.5, -7, z], [3, 7, 4], GD, {sd: [[0, 1, 4, 1, SEAM], [0, 3, 4, 1, SEAM], [0, 5, 4, 1, SEAM]]}, {rot: [15, 0, 0], pivot: [0, 0, pivotZ]});

        SPECS.assault_rifle = Object.assign(weaponSpec(921, {
            body: [
                part([-2.5, 0, -9], [5, 6, 20], GM, {sd: [[9, 1, 4, 2, GD], [10, 2, 2, 1, GS]], tp: [[2, 0, 1, 20, GD]]}),
                plain([-1.5, 4.8, -22], [3, 2, 29], GD, {tp: notches(29, 3), sd: [[0, 0, 29, 1, GL]]}),
                part([-3, 1, -24], [6, 4, 16], GM, {sd: vents(2, 6, 1), bt: [[2, 1, 2, 14, GD]]}),
                plain([-1, 2, -33], [2, 2, 10], GD, {edge: false}),
                plain([-2, 1, -37], [4, 4, 5], GM, {f: [[1, 1, 2, 2, BORE]], sd: [[1, 1, 3, 1, GD], [1, 2, 3, 1, GD]]}),
                grip(2, 4),
                plain([-2, -3, -2], [4, 1, 6], GD, {edge: false}),
                plain([-1.5, -6, -20], [3, 8, 3], GD, {sd: [[0, 1, 3, 1, SEAM], [0, 3, 3, 1, SEAM], [0, 5, 3, 1, SEAM]]}),
                // the stock, one piece with the receiver: a neck out of its back, the body, a cheek riser and a rubber butt
                part([-2, 0.5, 10], [4, 5, 5], GM),
                part([-2.5, -2.5, 14], [5, 7, 8], GM, {tp: [[1, 1, 3, 6, GD]]}),
                plain([-1.5, 4, 15.3], [3, 1, 5], GD, {edge: false}),
                plain([-3, -4.5, 21], [6, 10, 2], GD, {k: [[1, 1, 4, 8, SEAM]]})
            ],
            magazine: {pivot: [0, 0, -5], cubes: [plain([-1.5, -10, -7], [3, 10, 4], GD, {sd: [[0, 0, 4, 1, GL], [0, 3, 4, 1, SEAM], [0, 6, 4, 1, SEAM]]}, {rot: [-15, 0, 0], pivot: [0, 0, -5], inflate: -0.1})]},
            bolt: {pivot: [-3.5, 3.5, 0], cubes: [plain([-3.4, 3, -1], [1, 1, 3], GS, {edge: false})]},
            sight: {pivot: [0, 7, -3], cubes: [
                plain([-2, 6.6, -6], [4, 4, 5], GM, {f: [[1, 1, 2, 2, LENS]], k: [[1, 1, 2, 2, LENS]], tp: [[1, 1, 2, 3, GD]]}),
                plain([-0.5, 6.6, -20], [1, 2, 1], GL, {edge: false})]},
            muzzle: [0, 3, -37],
            ejection: [-3, 4.5, 1]
        }, magazineAnimations(2.5, 3.5, 1.2)), {res: 128});

        SPECS.battle_rifle = Object.assign(weaponSpec(922, {
            body: [
                part([-2.5, 0, -12], [5, 6, 24], GM, {sd: [[12, 1, 4, 2, GD]], tp: [[2, 0, 1, 24, GD]]}),
                plain([-1.5, 4.8, -24], [3, 2, 30], GD, {tp: notches(30, 3), sd: [[0, 0, 30, 1, GL]]}),
                part([-3, 1, -30], [6, 4, 19], GM, {sd: vents(2, 8, 1), bt: [[2, 1, 2, 17, GD]]}),
                plain([-1, 2, -45], [2, 2, 16], GD, {edge: false}),
                plain([-2, 1, -52], [4, 4, 8], GM, {f: [[1, 1, 2, 2, BORE]], sd: [[1, 1, 1, 2, GD], [3, 1, 1, 2, GD], [5, 1, 1, 2, GD]]}),
                grip(3, 5),
                plain([-2, -3, -1], [4, 1, 6], GD, {edge: false}),
                // the folded bipod under the handguard
                plain([-4, -1.2, -29], [2, 2, 12], GD, {edge: false}),
                plain([2, -1.2, -29], [2, 2, 12], GD, {edge: false}),
                plain([-1.5, -1.2, -31], [3, 2, 3], GM, {edge: false}),
                // the solid stock with a cheek rest
                part([-2.5, -2, 11], [5, 6, 15], GM, {}, {inflate: -0.1}),
                plain([-1.5, 3.5, 13], [3, 3, 8], GD, {edge: false}),
                plain([-2.5, -6, 25], [5, 12, 3], GD, {k: [[1, 1, 3, 10, SEAM]]})
            ],
            magazine: {pivot: [0, 0, -5], cubes: [plain([-1.5, -8, -8], [3, 9, 6], GD, {sd: [[0, 0, 6, 1, GL], [0, 3, 6, 1, SEAM], [0, 6, 6, 1, SEAM]]})]},
            bolt: {pivot: [-3.5, 3.5, 3], cubes: [plain([-3.4, 3, 1], [1, 1, 4], GS, {edge: false})]},
            sight: {pivot: [0, 9, -3], cubes: [
                plain([-2, 9, -11.5], [4, 4, 18], GD, {sd: [[0, 0, 18, 1, GL]], tp: [[1, 4, 2, 3, GM], [1, 11, 2, 3, GM]]}),
                plain([-3, 8, -16], [6, 6, 4], GM, {f: [[1, 1, 4, 4, LENS], [1, 1, 2, 2, '#c8f6ff']]}),
                plain([-3, 8, 5], [6, 6, 3], GM, {k: [[1, 1, 4, 4, '#2a5a6a']]}),
                plain([-1, 6.6, -7], [2, 3, 2], GM, {edge: false}),
                plain([-1, 6.6, 1], [2, 3, 2], GM, {edge: false})]},
            muzzle: [0, 3, -52],
            ejection: [-3, 4.5, 0]
        }, magazineAnimations(2.5, 4, 1.8)), {res: 128});

        // the shotgun: a heavy box with a glowing ammo counter on each side and a red shell light, a big pump under the barrel
        const counter = [[4, 2, 9, 4, '#0c0e10'], [5, 3, 3, 1, GLOW], [5, 4, 1, 1, GLOW], [7, 4, 1, 1, GLOW], [9, 3, 3, 1, GLOW], [9, 4, 1, 1, GLOW], [11, 4, 1, 1, GLOW],
            [5, 5, 3, 1, '#9fb4c0'], [9, 5, 3, 1, '#9fb4c0'], [15, 2, 2, 1, RED]];
        const shotgunAnims = SPECS.combat_shotgun.animations;
        SPECS.combat_shotgun = Object.assign(weaponSpec(923, {
            body: [
                part([-3, 0, -10], [6, 8, 19], GM, {sd: counter, tp: [[2, 0, 2, 19, GD]]}),
                plain([-1.5, 7, -15], [3, 2, 21], GD, {tp: notches(21, 3), sd: [[0, 0, 21, 1, GL]]}),
                plain([-1.5, 3, -27], [3, 3, 18], GD, {sd: [[0, 0, 18, 1, GL]]}),
                plain([-1.5, -1.5, -24], [3, 3, 15], GM, {sd: [[0, 2, 15, 1, GD]]}),
                plain([-2, 2.5, -30], [4, 4, 4], GM, {f: [[1, 1, 2, 2, BORE]], edge: false}),
                grip(1, 3),
                plain([-2, -3, -2], [4, 1, 6], GD, {edge: false}),
                part([-2, 0.3, 8], [4, 5, 14], GM),
                plain([-3, -3, 21], [6, 9, 3], GD, {k: [[1, 1, 4, 7, SEAM]]})
            ],
            magazine: {pivot: [0, -0.5, -12], cubes: [C([-1, -1.3, -14.3], [2, 2, 3], {c: '#c9352b', n: 0.03, k: [[0, 0, 2, 2, GL]], edge: false})]},
            bolt: {pivot: [0, 0, -16], cubes: [plain([-2.5, -2.5, -21], [5, 5, 9], GM, {sd: [[1, 0, 1, 5, GD], [3, 0, 1, 5, GD], [5, 0, 1, 5, GD], [7, 0, 1, 5, GD]], bt: [[1, 1, 3, 7, GD]]})]},
            sight: {pivot: [0, 9, -14], cubes: [plain([-0.5, 8.8, -14], [1, 2, 1], GL, {edge: false}), plain([-2, 8.8, 3], [4, 1, 2], GD, {edge: false})]},
            muzzle: [0, 4.5, -30],
            ejection: [-3.5, 5, 1]
        }, shotgunAnims), {res: 128});

        // 1.10.0, block B: the heavy machine gun. A big receiver, three barrels in a shroud that spin (bone "barrels"), a
        // carrying handle on top for the second fist, a box of the belt under it, a short stock with a rubber butt.
        const ring = (z) => plain([-4, 0.5, z], [8, 7, 1], GD, {edge: false});
        const hmgAnims = magazineAnimations(2.5, 3, 0.8);
        hmgAnims['animation.weapon.spin'] = {length: 0.25, loop: 'loop', bones: {barrels: {r: {'0.000': still(0, 0, 0), '0.250': still(0, 0, 120)}}}};
        SPECS.heavy_machine_gun = Object.assign(weaponSpec(924, {
            body: [
                part([-4, 0, -12], [8, 8, 22], GM, {sd: [[3, 1, 6, 2, GD], [12, 2, 6, 3, '#0c0e10'], [13, 3, 4, 1, GLOW]], tp: [[3, 0, 2, 22, GD]]}),
                plain([-1, 9, -10], [2, 1, 9], GD, {tp: notches(9, 2)}),
                plain([-0.5, 7.5, -9.5], [1, 2, 1], GD, {edge: false}),
                plain([-0.5, 7.5, -2.5], [1, 2, 1], GD, {edge: false}),
                grip(2, 4),
                plain([-2, -3, -2], [4, 1, 6], GD, {edge: false}),
                part([-3, 0.5, 9.5], [6, 6, 7], GM),
                plain([-3.5, -1, 16], [7, 8, 2], GD, {k: [[1, 1, 5, 6, SEAM]]})
            ],
            magazine: {pivot: [0, 0, -6], cubes: [plain([-3, -9, -10], [6, 8, 7], '#5f6b3e', {sd: [[0, 1, 7, 1, GD], [0, 4, 7, 1, GD]], f: [[1, 2, 4, 1, GD]]})]},
            bolt: {pivot: [-4.5, 5.5, -2.5], cubes: [plain([-4.9, 5, -4], [1, 1, 3], GS, {edge: false})]},
            sight: {pivot: [0, 10, -6], cubes: [plain([-1.5, 9.5, -8], [3, 2, 3], GM, {f: [[1, 0, 1, 1, LENS]], k: [[1, 0, 1, 1, LENS]]})]},
            muzzle: [0, 4, -47.5],
            ejection: [-4, 4.5, 0]
        }, hmgAnims), {res: 256});
        SPECS.heavy_machine_gun.bones.push({name: 'barrels', parent: 'gun', pivot: [0, 4, -30], cubes: [
            plain([-1, 5.2, -46], [2, 2, 35], GD, {edge: false}),
            plain([-2.9, 2, -46], [2, 2, 35], GD, {edge: false}),
            plain([0.9, 2, -46], [2, 2, 35], GD, {edge: false}),
            ring(-20), ring(-38),
            plain([-3.5, 0.5, -47], [7, 7, 2], GM, {f: [[3, 1, 1, 1, BORE], [1, 4, 1, 1, BORE], [5, 4, 1, 1, BORE]]})]});

        // 1.10.0, block B: the heavy rifle. Long and heavy: a thick barrel with a muzzle brake, a big scope, a folded bipod,
        // a five-round box magazine and a solid stock with a cheek riser; a big bolt handle on the right.
        SPECS.heavy_rifle = Object.assign(weaponSpec(925, {
            body: [
                part([-3, 0, -14], [6, 7, 26], GM, {sd: [[14, 1, 5, 2, GD]], tp: [[2, 0, 2, 26, GD]]}),
                plain([-1.5, 2.5, -63], [3, 3, 51], GD, {edge: false}),
                part([-3.5, 1, -34], [7, 5, 21], GM, {sd: vents(2, 8, 1), bt: [[2, 1, 3, 18, GD]]}),
                plain([-3, 1.5, -70], [6, 5, 8], GM, {sd: [[1, 1, 2, 3, BORE], [4, 1, 2, 3, BORE]], f: [[2, 1, 2, 2, BORE]]}),
                grip(3, 5),
                plain([-2, -3, -1], [4, 1, 6], GD, {edge: false}),
                plain([-4.5, -1.2, -48], [2, 2, 14], GD, {edge: false}),
                plain([2.5, -1.2, -48], [2, 2, 14], GD, {edge: false}),
                part([-2.5, -2, 11], [5, 7, 17], GM, {}, {inflate: -0.1}),
                plain([-1.5, 5, 14], [3, 2, 9], GD, {edge: false}),
                plain([-3, -6, 27.5], [6, 13, 3], GD, {k: [[1, 1, 4, 11, SEAM]]})
            ],
            magazine: {pivot: [0, 0, -5], cubes: [plain([-2, -9, -9], [4, 10, 7], GD, {sd: [[0, 0, 7, 1, GL], [0, 4, 7, 1, SEAM], [0, 7, 7, 1, SEAM]]})]},
            bolt: {pivot: [-4, 4.5, -1.5], cubes: [plain([-5.4, 4, -2], [2, 1, 1], GS, {edge: false}), plain([-6.5, 3.5, -2.5], [1, 2, 2], GS, {edge: false})]},
            sight: {pivot: [0, 10, -5], cubes: [
                plain([-2.5, 9.5, -16], [5, 5, 22], GD, {sd: [[0, 0, 22, 1, GL]], tp: [[1, 4, 3, 3, GM], [1, 14, 3, 3, GM]]}),
                plain([-3.5, 8.5, -20.5], [7, 7, 5], GM, {f: [[1, 1, 5, 5, LENS], [2, 2, 2, 2, '#c8f6ff']]}),
                plain([-3, 9, 5.5], [6, 6, 3], GM, {k: [[1, 1, 4, 4, '#2a5a6a']]}),
                plain([-1, 6.5, -10], [2, 4, 2], GM, {edge: false}),
                plain([-1, 6.5, 1], [2, 4, 2], GM, {edge: false})]},
            muzzle: [0, 4, -70.5],
            ejection: [-3, 5, -2]
        }, magazineAnimations(2.5, 5, 2.5)), {res: 256});

        // 1.10.0, block C: the grenade launcher. A short thick barrel with a muzzle ring, a revolving drum of six under the
        // receiver (bone "magazine", it turns on reload), a foregrip, a ladder sight, a folding stock. Loaded round by round.
        const drumHoles = [[1, 1, 2, 2, BORE], [5, 1, 2, 2, BORE], [1, 5, 2, 2, BORE], [5, 5, 2, 2, BORE]];
        SPECS.grenade_launcher = Object.assign(weaponSpec(926, {
            body: [
                part([-3, 0, -8], [6, 7, 16], GM, {tp: [[2, 0, 2, 16, GD]]}),
                plain([-2, 2, -30], [4, 4, 23], GD, {sd: [[0, 0, 23, 1, GL]]}),
                plain([-3, 1.5, -32], [6, 6, 3], GM, {f: [[1, 1, 4, 4, BORE]]}),
                plain([-1.5, -3.5, -26], [3, 6, 3], GD, {edge: false}),
                grip(2, 4),
                plain([-2, -3, -2], [4, 1, 6], GD, {edge: false}),
                part([-2, 0.5, 7.5], [4, 5, 10], GM),
                plain([-3, -3, 17], [6, 9, 2], GD, {k: [[1, 1, 4, 7, SEAM]]})
            ],
            magazine: {pivot: [0, -2.5, -12], cubes: [plain([-4, -6.5, -16.5], [8, 8, 8], '#5f6b3e', {f: drumHoles, k: drumHoles, sd: [[0, 3, 8, 1, GD]]})]},
            bolt: {pivot: [-3.4, 4.5, -2.5], cubes: [plain([-3.9, 4, -4], [1, 1, 3], GS, {edge: false})]},
            sight: {pivot: [0, 8, -5], cubes: [plain([-1.5, 6.5, -6], [3, 3, 2], GM, {f: [[1, 1, 1, 1, LENS]]})]},
            muzzle: [0, 4.5, -32.5],
            ejection: [-3, 4, 0]
        }, shotgunAnims), {res: 256});

        // 1.10.0, block C: the rocket launcher. A long fat tube with a bell at both ends, the red nose of a rocket in the mouth
        // (bone "magazine": the rocket goes in from the back on reload), an optic on the left side, a front grip and a shoulder pad.
        SPECS.rocket_launcher = Object.assign(weaponSpec(927, {
            body: [
                part([-3.5, 0, -36], [7, 7, 46], GM, {tp: [[3, 0, 1, 46, GD]], sd: [[10, 1, 3, 2, '#c9a227'], [30, 1, 3, 2, '#c9a227']]}),
                plain([-4, -0.5, -38], [8, 8, 3], GD, {f: [[1, 1, 6, 6, BORE], [3, 3, 2, 2, RED]]}),
                plain([-4, -0.5, 9], [8, 8, 3], GD, {k: [[1, 1, 6, 6, BORE]]}),
                grip(1, 3),
                plain([-2, -3, -1], [4, 1, 6], GD, {edge: false}),
                plain([-1.5, -6, -16], [3, 7, 3], GD, {edge: false}),
                plain([-3, -3.5, 2], [6, 4, 6], RUBBER, {edge: false}),
                plain([3, 3.5, -12], [3, 4, 6], GM, {f: [[1, 1, 1, 2, LENS]], k: [[1, 1, 1, 2, '#2a5a6a']]})
            ],
            magazine: {pivot: [0, 3.5, 10], cubes: [plain([-2, 1.5, 9.5], [4, 4, 4], RED, {k: [[1, 1, 2, 2, GD]]})]},
            bolt: {pivot: [-4, 3.5, -1], cubes: [plain([-4.4, 3, -2], [1, 1, 2], GS, {edge: false})]},
            sight: {pivot: [0, 7, -6], cubes: [plain([-0.5, 6.5, -6], [1, 2, 1], GL, {edge: false})]},
            muzzle: [0, 3.5, -38.5],
            ejection: [0, 3.5, 12.5]
        }, magazineAnimations(2.5, 1, 3.0)), {res: 256});

        // 1.10.0, block C: the flamethrower. A long nozzle with a shroud and a little amber pilot flame at its tip, a red fuel
        // tank under the receiver joined by a hose (bone "magazine", it is changed on reload), a foregrip and a short stock.
        const FUEL = '#b8402e';
        SPECS.flamethrower = Object.assign(weaponSpec(928, {
            body: [
                part([-3, 0, -8], [6, 7, 16], GM, {tp: [[2, 0, 2, 16, GD]]}),
                part([-2.5, 1, -20], [5, 5, 13], GM, {sd: vents(1, 6, 1)}),
                plain([-1.5, 2, -34], [3, 3, 15], GD, {edge: false}),
                plain([-2, 1.5, -37], [4, 4, 4], GD, {f: [[1, 1, 2, 2, BORE]]}),
                plain([-1, -1, -35.5], [2, 2, 2], GUN_AMBER, {edge: false}),
                plain([-1, -4.5, -22.5], [2, 7, 3], GD, {edge: false}),
                grip(2, 4),
                plain([-2, -3, -2], [4, 1, 6], GD, {edge: false}),
                part([-2, 0.5, 7.5], [4, 5, 8], GM),
                plain([-3, -2, 15], [6, 8, 2], GD, {k: [[1, 1, 4, 6, SEAM]]}),
                plain([-1, -1.5, -6.5], [2, 2, 2], RUBBER, {edge: false})
            ],
            magazine: {pivot: [0, -4.5, -4], cubes: [plain([-3.5, -8, -10], [7, 7, 12], FUEL, {sd: [[2, 0, 1, 7, '#e0604a'], [9, 0, 1, 7, GD]], f: [[2, 2, 3, 3, GD]]})]},
            bolt: {pivot: [-3.4, 3.5, -2], cubes: [plain([-3.9, 3, -3], [1, 1, 2], GS, {edge: false})]},
            sight: {pivot: [0, 7.5, -9.5], cubes: [plain([-1, 6.5, -9.5], [2, 2, 2], GL, {edge: false})]},
            muzzle: [0, 3.5, -37.5],
            ejection: [-3, 4, 0]
        }, magazineAnimations(2.5, 1, 0.3)), {res: 256});

        // 1.10.0, block D: the melee weapons. The grip is at the origin and the blade or the head points at -Z, as a barrel
        // does; the long handle runs back (+Z) for the second fist. Bones: "gun" (the handle), "blade" or "head", and the
        // moving part ("edge" of the machete, which buzzes at rest; "piston" of the hammer, which strikes on the blow).
        const meleeSpec = (seed, handle, partName, partPivot, partCubes, movingName, movingPivot, movingCubes, animations) => ({res: 256, noCoplanarFaces: true, seed, weapon: true,
            bones: [{name: 'gun', parent: undefined, pivot: [0, 0, 0], cubes: handle},
                {name: partName, parent: 'gun', pivot: partPivot, cubes: partCubes},
                {name: movingName, parent: partName, pivot: movingPivot, cubes: movingCubes}],
            animations});
        const restAnims = (moving, jitter) => ({
            'animation.weapon.idle': {length: 0.2, loop: 'loop', bones: {[moving]: {p: {'0.000': still(0, 0, 0), '0.100': still(jitter, 0, 0), '0.200': still(0, 0, 0)}}}},
            'animation.weapon.aim': {length: 0.2, loop: 'hold', bones: {gun: {r: {'0.000': still(0, 0, 0), '0.200': still(0, 0, 0)}}}},
            'animation.weapon.shot': {length: 0.2, loop: 'once', bones: {gun: {r: {'0.000': still(0, 0, 0), '0.200': still(0, 0, 0)}}}},
            'animation.weapon.empty': {length: 0.1, loop: 'once', bones: {gun: {r: {'0.000': still(0, 0, 0), '0.100': still(0, 0, 0)}}}}
        });
        const EDGE = {c: '#7fe8ff', n: 0.02, edge: false, f: [[0, 0, 1, 1, '#dff4ff']], sd: [[0, 0, 30, 1, '#dff4ff']]};
        SPECS.vibro_machete = meleeSpec(929, [
                plain([-1.5, -1.5, -2], [3, 3, 12], GD, {sd: [[2, 0, 1, 3, SEAM], [5, 0, 1, 3, SEAM], [8, 0, 1, 3, SEAM]]}),
                plain([-2, -2, 9.5], [4, 4, 2], GM, {edge: false}),
                plain([-3, -3, -3.5], [6, 6, 2], GM, {k: [[2, 2, 2, 2, GUN_AMBER]]})
            ],
            'blade', [0, 0, -3], [
                part([-1, -2, -34], [2, 6, 31], GL, {tp: [[0, 0, 2, 31, GS]]}),
                plain([-0.5, -3, -36], [1, 5, 3], GL, {edge: false}),
                plain([-0.5, 3.5, -30], [1, 2, 26], GM, {edge: false})
            ],
            'edge', [0, -2.5, -18], [C([-0.5, -3.5, -32.5], [1, 1, 28], EDGE)],
            restAnims('edge', 0.15));
        SPECS.hydraulic_hammer = meleeSpec(930, [
                plain([-1.5, -1.5, -30], [3, 3, 44], GD, {sd: [[34, 0, 1, 3, SEAM], [37, 0, 1, 3, SEAM], [40, 0, 1, 3, SEAM]]}),
                plain([-2, -2, 13.5], [4, 4, 2], GM, {edge: false}),
                plain([-2.5, -2.5, -4], [5, 5, 2], GM, {edge: false})
            ],
            'head', [0, 0, -34], [
                part([-5, -6, -42], [10, 12, 10], GM, {sd: [[2, 2, 6, 1, '#c9a227'], [2, 8, 6, 1, '#c9a227']], f: [[2, 2, 6, 8, GD]]}),
                plain([-4, -7, -40], [8, 2, 6], GD, {edge: false}),
                plain([-2, 5.5, -39], [4, 4, 4], GL, {edge: false})
            ],
            'piston', [0, 7, -37], [plain([-1, 9, -38], [2, 4, 2], GS, {edge: false}), plain([-1.5, 12.5, -38.5], [3, 1, 3], GD, {edge: false})],
            restAnims('piston', 0.0));
        // 1.10.0, block E: the guns of survivors, made for the hands of a human (about a third of the size of the armor's guns).
        // The same bones as the armor's guns; whole sizes, the parts sink into each other.
        // a flash to the size of a small gun (the one of weaponSpec is for the armor's guns)
        const smallFlash = (spec) => {
            const flash = spec.bones.find(b => b.name === 'muzzle_flash');
            const m = flash.pivot;
            flash.cubes = [C([m[0] - 0.5, m[1] - 0.5, m[2] - 2], [1, 1, 2], FLASH), C([m[0] - 1.5, m[1] - 0.5, m[2] - 1], [3, 1, 1], FLASH, {inflate: -0.05})];
            return spec;
        };
        const smallGrip = (z) => plain([-1, -4, z], [2, 4, 2], GD, {sd: [[0, 1, 2, 1, SEAM]]}, {rot: [15, 0, 0], pivot: [0, 0, z + 1]});
        SPECS.pistol = smallFlash(Object.assign(weaponSpec(931, {
            body: [
                plain([-1, -0.5, -6.5], [2, 2, 7], GD, {edge: false}),
                smallGrip(-0.5)
            ],
            magazine: {pivot: [0, -2, 0], cubes: [plain([-0.5, -4.5, 0], [1, 4, 1], GD, {edge: false}, {rot: [15, 0, 0], pivot: [0, 0, 0.5]})]},
            bolt: {pivot: [0, 2, -3], cubes: [plain([-1, 1, -7], [2, 2, 8], GM, {sd: [[5, 0, 1, 2, GD], [6, 0, 1, 2, GD]], f: [[0, 0, 1, 1, BORE]]})]},
            sight: {pivot: [0, 3, -6], cubes: [plain([-0.5, 2.5, -6.5], [1, 1, 1], GL, {edge: false})]},
            muzzle: [0, 2, -7.5],
            ejection: [-1, 2.5, -2]
        }, magazineAnimations(2.5, 1.5, 0.4)), {res: 64, separateFaces: true}));
        SPECS.submachine_gun = smallFlash(Object.assign(weaponSpec(932, {
            body: [
                part([-1.5, 0, -6], [3, 3, 10], GM),
                plain([-0.5, 1, -11], [1, 1, 6], GD, {edge: false}),
                smallGrip(1),
                plain([-0.5, 0.5, 3.5], [1, 1, 6], GD, {edge: false}),
                plain([-1, -1, 8.5], [2, 3, 1], GD, {edge: false})
            ],
            magazine: {pivot: [0, -1, -2], cubes: [plain([-0.5, -5, -3.5], [1, 6, 2], GD, {edge: false})]},
            bolt: {pivot: [-1.5, 2, -1], cubes: [plain([-2, 1.5, -2], [1, 1, 2], GS, {edge: false})]},
            sight: {pivot: [0, 3, -3], cubes: [plain([-0.5, 2.5, -3.5], [1, 1, 2], GL, {edge: false})]},
            muzzle: [0, 1.5, -11.5],
            ejection: [-1.5, 2, 0]
        }, magazineAnimations(2.5, 1.5, 0.3)), {res: 64, separateFaces: true}));
        SPECS.carbine = smallFlash(Object.assign(weaponSpec(933, {
            body: [
                part([-1.5, 0, -5], [3, 3, 11], GM),
                plain([-1, 0.5, -13], [2, 2, 9], GD, {sd: [[2, 0, 1, 1, SEAM], [4, 0, 1, 1, SEAM], [6, 0, 1, 1, SEAM]]}),
                plain([-0.5, 1, -18], [1, 1, 6], GD, {edge: false}),
                smallGrip(1),
                part([-1, -1, 5.5], [2, 3, 7], GM),
                plain([-1.5, -2, 12], [3, 5, 1], GD, {edge: false})
            ],
            magazine: {pivot: [0, -1, -2], cubes: [plain([-0.5, -5, -3.5], [1, 6, 2], GD, {edge: false}, {rot: [-10, 0, 0], pivot: [0, 0, -2.5]})]},
            bolt: {pivot: [-1.5, 2, 1], cubes: [plain([-2, 1.5, 0], [1, 1, 2], GS, {edge: false})]},
            sight: {pivot: [0, 3, -2], cubes: [plain([-0.5, 2.5, -4], [1, 1, 4], GD, {f: [[0, 0, 1, 1, LENS]], k: [[0, 0, 1, 1, LENS]]})]},
            muzzle: [0, 1.5, -18.5],
            ejection: [-1.5, 2, 1]
        }, magazineAnimations(2.5, 1.5, 0.5)), {res: 64, separateFaces: true}));

        // 1.10.0, block F: the energy weapons, rebuilt from the Contour: dark metal with thin red lines, an energy cell of
        // weapons in place of a magazine (turquoise band, bone "magazine"). The flash is the colour of the discharge.
        const CD = "#23252a", CM = "#383b41", CRED = "#d6302a", CELL = "#7fd4ff", COPPER = "#b8733a", COPPER_LIGHT = "#e09a5a";
        const redLine = (len) => [[0, 1, len, 1, CRED]];
        const flashColour = (spec, colour) => {
            const flash = spec.bones.find(b => b.name === "muzzle_flash");
            flash.cubes.forEach(cube => cube.p = Object.assign({}, cube.p, {c: colour}));
            return spec;
        };
        const energyCell = (o) => plain(o, [5, 9, 6], CD, {sd: [[0, 2, 6, 1, CELL], [0, 6, 6, 1, CELL]], f: [[2, 2, 1, 5, CELL]], k: [[2, 2, 1, 5, CELL]]});
        // the rail rifle: two long rails one above the other with a gap between (the bore), four coil rings around them, a long
        // scope, the cell under the receiver, a solid stock
        const coil = (z) => plain([-3.5, -0.5, z], [7, 7, 2], CM, {sd: [[0, 3, 2, 1, CRED]], f: [[1, 1, 5, 1, CRED]], k: [[1, 1, 5, 1, CRED]]});
        SPECS.rail_rifle = Object.assign(weaponSpec(934, {
            body: [
                part([-3, 0, -14], [6, 7, 26], CD, {tp: [[2, 0, 2, 26, CRED]]}),
                plain([-1.5, 4, -67], [3, 2, 53], CD, {sd: redLine(53), tp: [[1, 0, 1, 53, CRED]]}),
                plain([-1.5, 0, -67], [3, 2, 53], CD, {sd: redLine(53)}),
                plain([-1, 2, -64], [2, 2, 50], "#120808", {edge: false}, {inflate: -0.2}),
                coil(-24), coil(-36), coil(-48), coil(-60),
                plain([-3, -0.5, -69], [6, 7, 3], CM, {f: [[1, 2, 4, 3, "#120808"], [2, 3, 2, 1, CRED]]}),
                grip(3, 5),
                plain([-2, -3, -1], [4, 1, 6], CD, {edge: false}),
                part([-2.5, -2, 11], [5, 7, 15], CD, {sd: redLine(15)}),
                plain([-3, -6, 25.5], [6, 12, 3], CM, {k: [[1, 1, 4, 10, CRED]]})
            ],
            magazine: {pivot: [0, 0, -5], cubes: [energyCell([-2.5, -8, -8])]},
            bolt: {pivot: [-4, 3.5, -1], cubes: [plain([-4.4, 3, -2], [1, 1, 2], CRED, {edge: false})]},
            sight: {pivot: [0, 10, -5], cubes: [
                plain([-2, 9.5, -14], [4, 4, 18], CD, {sd: [[0, 0, 18, 1, CRED]]}),
                plain([-3, 8.5, -18], [6, 6, 4], CM, {f: [[1, 1, 4, 4, LENS], [2, 2, 2, 2, "#ffd6d0"]]}),
                plain([-2.5, 9, 3.5], [5, 5, 2], CM, {k: [[1, 1, 3, 3, "#5a1a16"]]}),
                plain([-1, 6.5, -10], [2, 3, 2], CM, {edge: false}),
                plain([-1, 6.5, 0], [2, 3, 2], CM, {edge: false})]},
            muzzle: [0, 3, -69.5],
            ejection: [-3, 5, -2]
        }, magazineAnimations(4.0, 1, 2.5)), {res: 256, separateFaces: true});
        flashColour(SPECS.rail_rifle, "#ff6a50");
        // the arc emitter: a short body, three copper coils, an emitter of three prongs around a glowing core, the cell underneath
        const copperRing = (z) => plain([-3, 0.5, z], [6, 6, 2], COPPER, {sd: [[0, 0, 2, 1, COPPER_LIGHT]], tp: [[0, 0, 6, 1, COPPER_LIGHT]]});
        SPECS.arc_emitter = Object.assign(weaponSpec(935, {
            body: [
                part([-3, 0, -10], [6, 7, 20], CD, {tp: [[2, 0, 2, 20, CRED]]}),
                plain([-2, 1, -27], [4, 5, 17], CM, {sd: redLine(17)}),
                copperRing(-26), copperRing(-22), copperRing(-18),
                plain([-2.5, 0.5, -29], [5, 6, 2], CD, {edge: false}),
                plain([-3, 5, -36], [1, 1, 8], CM, {edge: false}),
                plain([2, 5, -36], [1, 1, 8], CM, {edge: false}),
                plain([-0.5, -0.5, -36], [1, 1, 8], CM, {edge: false}),
                plain([-1, 2, -33], [2, 2, 2], "#dff4ff", {n: 0.02, edge: false}),
                grip(2, 4),
                plain([-2, -3, -2], [4, 1, 6], CD, {edge: false}),
                part([-2, 0.5, 9.5], [4, 5, 6], CD),
                plain([-2.5, -2, 15], [5, 8, 2], CM, {k: [[1, 1, 3, 6, CRED]]})
            ],
            magazine: {pivot: [0, 0, -4], cubes: [energyCell([-2.5, -8, -7])]},
            bolt: {pivot: [-4, 3.5, -1], cubes: [plain([-4.4, 3, -2], [1, 1, 2], CRED, {edge: false})]},
            sight: {pivot: [0, 8, -3], cubes: [plain([-1, 6.5, -5], [2, 2, 6], CD, {f: [[0, 0, 2, 2, CRED]]})]},
            muzzle: [0, 3, -36.5],
            ejection: [0, 7, 2]
        }, magazineAnimations(2.5, 1, 0.6)), {res: 256, separateFaces: true});
        flashColour(SPECS.arc_emitter, "#9fd8ff");

        SPECS.hydraulic_hammer.animations['animation.weapon.shot'] = {length: 0.3, loop: 'once', bones: {piston: {p: {'0.000': still(0, 0, 0), '0.080': still(0, -3, 0), '0.300': still(0, 0, 0)}}}};
    })();

    // ------------------------------------------------------------------ detailed weapons (owner's change after 1.10 block F)
    // The owner found the weapons of 1.10 too plain. Rebuilt with many more parts in the manner of the guns of Scorched Guns 2
    // (used only as a reference for the level of detail, nothing copied): bevelled receivers, rails with notches, screws,
    // ribbed shrouds, octagonal barrels, worn edges (paint flag sg: lit by direction, scuffed and grimy). The bones, the grip
    // at the origin and the muzzles stay where the code expects them; the animations of the old specs are kept.
    (() => {
        const S_DARK = '#34383d', S_MID = '#5a6068', S_LIGHT = '#8c949c', S_SHINE = '#b4bcc4', PARK = '#4a4d44', OLIVE = '#4f5a35',
            OLIVE_L = '#66734a', WOOD = '#6a4a2c', WOOD_L = '#86603a', BRASS = '#b48a3a', COPPER = '#a8652e', RUB = '#1c1d20',
            BORE = '#08090a', LENS = '#79d2f2', LENS_D = '#2c5866', RED = '#c8302a', AMBER = '#e0a020', SCREW = '#9aa2aa', SEAM = '#16181b',
            CONT = '#1e2024', CONT_M = '#33363c', CELL = '#7fd4ff', CHROME = '#b9c0c7';
        /** A worn part: lit by its sides, scuffed edges. */
        const M = (o, s, c, more, opts) => C(o, s, Object.assign({c, n: 0.1, sg: true}, more || {}), opts);
        /** A small part: no outline, no scuffs. */
        const D = (o, s, c, more, opts) => C(o, s, Object.assign({c, n: 0.03, sg: true, wear: false, edge: false}, more || {}), opts);
        /** A glowing or glass part: plain colour. */
        const G = (o, s, c, more, opts) => C(o, s, Object.assign({c, n: 0.01, edge: false}, more || {}), opts);
        /** Screw heads along a face: count of them every step from x0 at row y. */
        const screws = (x0, y, count, step) => Array.from({length: count}, (_, i) => [x0 + i * step, y, 1, 1, SCREW]);
        /** Notches of a rail on its top. */
        const notches = (len, w) => Array.from({length: Math.floor(len / 2)}, (_, i) => [0, i * 2 + 1, w, 1, SEAM]);
        /** Holes of a ribbed shroud along its side. */
        const holes = (x0, y, count, step, h) => Array.from({length: count}, (_, i) => [x0 + i * step, y, 1, h || 1, BORE]);
        /** A rail on top: notched, with screws at its ends. */
        const rail = (x, y, z, len, w) => M([x - w / 2, y, z], [w, 1, len], S_DARK, {tp: notches(len, w), sd: [[0, 0, len, 1, S_LIGHT]]});
        /** An octagonal barrel around (cx, cy), d thick: two crossed bars. */
        const barrel = (cx, cy, z, len, d, colour) => [
            M([cx - d / 2, cy - d / 2 + 1, z], [d, d - 2, len], colour || S_DARK, {f: [[1, 0, d - 2, d - 2, BORE]], sd: [[0, 0, len, 1, S_LIGHT]]}),
            M([cx - d / 2 + 1, cy - d / 2, z], [d - 2, d, len], colour || S_DARK, {f: [[0, 1, d - 2, d - 2, BORE]]})];
        /** A pistol grip, its bottom tilted back (a positive turn about X takes the bottom forward); its texture of grooves. */
        const grip = (x, w, h, d, z, colour) => M([x, -h, z], [w, h, d], colour || RUB,
            {sd: Array.from({length: Math.floor(h / 2)}, (_, i) => [0, 1 + i * 2, d, 1, SEAM]), k: [[0, 1, w, h - 2, shade(colour || RUB, 1.3)]]},
            {rot: [-16, 0, 0], pivot: [0, 0, z + d / 2]});
        /** A trigger guard under the receiver. */
        const guard = (x, w, z, len, y) => [D([x, y, z], [w, 1, len], S_DARK), D([x, y, z], [w, 2, 1], S_DARK, {}, {inflate: -0.05})];
        const old = id => SPECS[id].animations;
        const flashColour = (spec, colour) => {
            spec.bones.find(b => b.name === 'muzzle_flash').cubes.forEach(cube => cube.p = Object.assign({}, cube.p, {c: colour}));
            return spec;
        };
        const detailed = (spec, res) => Object.assign(spec, {res: res || 256, separateFaces: true, noCoplanarFaces: true});

        // ---- heavy machine gun: a rotary gun with six barrels in clamps, a motor on top, a belt from an ammo box, a front
        // handle, a spade-like rear stock and a reflex sight on a carry rail
        const hmgAnims = old('heavy_machine_gun');
        SPECS.heavy_machine_gun = detailed(weaponSpec(940, {
            body: [
                M([-4, 0, -13], [8, 8, 21], S_MID, {sd: [[2, 1, 7, 6, S_DARK], [11, 1, 7, 6, S_DARK], ...screws(1, 1, 3, 3), ...screws(1, 6, 3, 3)], tp: [[3, 0, 2, 21, S_DARK]]}),
                M([-4.5, 1, -11], [1, 6, 15], OLIVE, {all: [[0, 0, 15, 1, OLIVE_L], [3, 2, 9, 2, SEAM]]}),
                M([3.5, 1, -11], [1, 6, 15], OLIVE, {all: [[0, 0, 15, 1, OLIVE_L], [3, 2, 9, 2, SEAM]]}),
                M([-3, 8, -9], [6, 3, 10], OLIVE, {sd: [[1, 1, 8, 1, SEAM], ...holes(2, 0, 4, 2)], tp: [[1, 1, 4, 8, OLIVE_L]], f: [[2, 1, 2, 1, AMBER]]}),
                M([-2, 11, -8], [4, 1, 8], S_DARK, {tp: [[1, 1, 2, 6, SEAM]]}),
                rail(0, 12, -12, 14, 3),
                D([-1.5, 12, -12], [3, 2, 1], S_DARK), D([-1.5, 12, 1], [3, 2, 1], S_DARK),
                M([-3.5, 0.5, -19], [7, 7, 6], S_DARK, {sd: holes(1, 2, 3, 2, 3), f: [[1, 1, 5, 5, SEAM]]}),
                M([-1, -6, -18], [2, 6, 3], RUB, {sd: [[0, 1, 3, 1, SEAM], [0, 3, 3, 1, SEAM]]}, {rot: [8, 0, 0], pivot: [0, 0, -16.5]}),
                D([-1.5, -1, -19], [3, 1, 5], S_DARK),
                grip(-1.5, 3, 7, 4, 2),
                ...guard(-1.5, 3, -2, 6, -3),
                D([-0.5, -2, 1], [1, 2, 1], S_SHINE),
                M([-3, 0.5, 8], [6, 6, 5], S_MID, {sd: [[1, 1, 3, 4, S_DARK]]}),
                M([-2, 1.5, 13], [4, 4, 3], S_DARK),
                M([-3.5, -1, 16], [7, 9, 2], RUB, {k: [[1, 1, 5, 7, shade(RUB, 1.3)]], sd: [[0, 2, 2, 1, SEAM], [0, 5, 2, 1, SEAM]]}),
                D([4, 1, -7], [2, 5, 4], S_DARK, {sd: [[0, 1, 4, 1, BRASS], [0, 3, 4, 1, BRASS]]}),
                D([4.5, -2, -6], [1, 3, 2], BRASS)
            ],
            magazine: {pivot: [0, 0, -6], cubes: [
                M([-3.5, -10, -12], [8, 9, 9], OLIVE, {sd: [[1, 1, 7, 1, '#d4c25a'], [1, 7, 7, 1, SEAM], ...screws(1, 3, 2, 6)], f: [[2, 2, 4, 2, '#d4c25a']], tp: [[1, 1, 6, 7, OLIVE_L]]}),
                D([-1.5, -11, -10], [4, 1, 5], S_DARK),
                D([4.5, -6, -10], [1, 3, 5], S_DARK, {sd: [[1, 1, 3, 1, S_SHINE]]})]},
            bolt: {pivot: [-4.5, 5.5, -2.5], cubes: [D([-5.4, 5, -4], [1, 1, 3], S_SHINE), D([-6.2, 4.5, -2], [1, 2, 1], S_DARK)]},
            sight: {pivot: [0, 14, -6], cubes: [
                M([-1.5, 13, -8], [3, 1, 5], S_DARK),
                M([-2, 14, -8], [4, 3, 5], S_DARK, {f: [[1, 1, 2, 1, LENS], [1, 1, 1, 1, '#e8fbff']], k: [[1, 1, 2, 1, LENS_D]], tp: [[1, 1, 2, 3, S_MID]]})]},
            muzzle: [0, 4, -48.5],
            ejection: [-4, 4.5, 0]
        }, hmgAnims));
        const hmgBarrels = [];
        [[0, 2.3], [2, 1.15], [2, -1.15], [0, -2.3], [-2, -1.15], [-2, 1.15]].forEach(([x, y]) => hmgBarrels.push(
            M([x - 0.5, 4 + y - 0.5, -47], [1, 1, 30], S_DARK, {f: [[0, 0, 1, 1, BORE]], wear: false, edge: false}, {inflate: 0.35})));
        hmgBarrels.push(
            M([-4, 0, -47.5], [8, 8, 2], S_MID, {f: [[2, 2, 4, 4, SEAM]], sd: screws(0, 3, 1, 1)}),
            M([-4, 0, -37], [8, 8, 2], S_MID, {f: [[2, 2, 4, 4, SEAM]]}),
            M([-4, 0, -26], [8, 8, 2], S_MID, {f: [[2, 2, 4, 4, SEAM]]}),
            D([-1, 3, -47], [2, 2, 30], S_DARK));
        SPECS.heavy_machine_gun.bones.push({name: 'barrels', parent: 'gun', pivot: [0, 4, -30], cubes: hmgBarrels});

        // ---- heavy rifle: an anti-materiel rifle. Upper and lower receiver, a long fluted barrel with a two-chamber brake,
        // a ribbed handguard with a rail, a big scope in rings with turrets, a folded bipod, a box magazine, a stock with a
        // cheek riser, a monopod and a recoil pad
        SPECS.heavy_rifle = detailed(weaponSpec(941, {
            body: [
                M([-3, 3, -14], [6, 4, 26], S_MID, {sd: [[2, 1, 6, 2, SEAM], ...screws(1, 0, 6, 4)], tp: [[2, 0, 2, 26, S_DARK]]}),
                M([-3, -1, -12], [6, 4, 22], PARK, {sd: [[1, 1, 5, 2, S_DARK], [15, 0, 6, 1, SEAM]]}),
                rail(0, 7, -24, 34, 4),
                M([-3.5, 1, -38], [7, 6, 25], S_DARK, {sd: holes(1, 2, 12, 2, 2), bt: [[2, 1, 3, 23, SEAM]]}),
                ...barrel(0, 4, -64, 28, 4, S_DARK),
                D([-2.5, 3.5, -55], [5, 1, 10], S_DARK, {}, {inflate: -0.1}),
                M([-3, 1.5, -71], [6, 5, 3], S_MID, {sd: [[0, 1, 3, 3, BORE]], f: [[2, 1, 2, 2, BORE]]}),
                M([-3, 1.5, -67.5], [6, 5, 3], S_MID, {sd: [[0, 1, 3, 3, BORE]]}),
                D([-1.5, 2.5, -68.5], [3, 3, 1], S_DARK),
                grip(-1.5, 3, 7, 4, 3, RUB),
                ...guard(-1.5, 3, -1, 6, -3),
                D([-0.5, -2, 1], [1, 2, 1], S_SHINE),
                M([-2.5, 0, 10], [5, 6, 8], S_MID, {sd: [[1, 1, 6, 4, S_DARK]]}),
                M([-2.5, -2, 18], [5, 8, 10], PARK, {sd: [[1, 1, 8, 6, S_DARK], [3, 3, 4, 2, SEAM]], tp: [[1, 1, 3, 8, S_MID]]}),
                M([-2, 6, 15], [4, 2, 10], RUB, {tp: [[1, 1, 2, 8, shade(RUB, 1.3)]]}),
                D([-1, 4, 16], [2, 2, 1], S_SHINE), D([-1, 4, 23], [2, 2, 1], S_SHINE),
                M([-3, -6, 28], [6, 14, 2], RUB, {k: [[1, 1, 4, 12, shade(RUB, 1.3)]]}),
                D([-1, -7, 22], [2, 5, 2], S_DARK, {sd: [[0, 1, 2, 1, S_SHINE]]}),
                D([-4.5, -1, -48], [1, 2, 14], S_DARK, {sd: [[0, 0, 14, 1, S_LIGHT]]}),
                D([3.5, -1, -48], [1, 2, 14], S_DARK, {sd: [[0, 0, 14, 1, S_LIGHT]]}),
                D([-3, -0.5, -36], [6, 2, 2], S_MID)
            ],
            magazine: {pivot: [0, 0, -5], cubes: [
                M([-2, -9, -9], [4, 10, 7], S_DARK, {sd: [[0, 2, 7, 1, S_LIGHT], [1, 5, 5, 1, SEAM], [1, 7, 5, 1, SEAM]], bt: [[0, 0, 4, 7, S_MID]]}),
                D([-2.5, -10, -9.5], [5, 1, 8], S_MID)]},
            bolt: {pivot: [-4, 5, -1.5], cubes: [D([-5.5, 4.5, -2], [2, 1, 1], S_SHINE), M([-7, 4, -2.5], [2, 2, 2], S_DARK)]},
            sight: {pivot: [0, 10, -5], cubes: [
                M([-2.5, 10, -18], [5, 5, 24], S_DARK, {sd: [[0, 0, 24, 1, S_LIGHT], [6, 1, 1, 3, SEAM], [16, 1, 1, 3, SEAM]], tp: [[2, 8, 1, 6, S_MID]]}),
                M([-3.5, 9, -23], [7, 7, 5], S_MID, {f: [[1, 1, 5, 5, LENS_D], [2, 2, 3, 3, LENS], [2, 2, 1, 1, '#e8fbff']]}),
                M([-3, 9.5, 5.5], [6, 6, 3], S_MID, {k: [[1, 1, 4, 4, LENS_D]]}),
                D([-1, 15, -9], [2, 2, 3], S_MID, {tp: [[0, 1, 2, 1, SEAM]]}),
                D([2.5, 11.5, -9], [2, 2, 3], S_MID, {sd: [[1, 0, 1, 2, SEAM]]}),
                M([-3, 8, -14], [6, 2, 3], S_DARK, {sd: screws(1, 0, 1, 1)}),
                M([-3, 8, 0], [6, 2, 3], S_DARK, {sd: screws(1, 0, 1, 1)})]},
            muzzle: [0, 4, -71.5],
            ejection: [-3, 5, -2]
        }, old('heavy_rifle')));

        // ---- grenade launcher: a six-round revolver launcher. A thick barrel with a ribbed sleeve and a muzzle ring, a
        // frame round the drum (bone "magazine" turns on reload), a ladder sight, a foregrip, a folding stock
        const drumFace = [[1, 1, 2, 2, BORE], [5, 1, 2, 2, BORE], [1, 5, 2, 2, BORE], [5, 5, 2, 2, BORE], [3, 3, 2, 2, S_SHINE]];
        SPECS.grenade_launcher = detailed(weaponSpec(942, {
            body: [
                M([-3, 1, -9], [6, 6, 15], S_MID, {sd: [[1, 1, 3, 4, S_DARK], ...screws(6, 1, 3, 3)], tp: [[2, 0, 2, 15, S_DARK]]}),
                rail(0, 7, -9, 12, 3),
                M([-2.5, 2, -31], [5, 5, 14], OLIVE, {sd: holes(1, 2, 6, 2), tp: [[1, 1, 3, 12, OLIVE_L]]}),
                ...barrel(0, 4.5, -33, 24, 4, S_DARK),
                M([-3, 1.5, -35], [6, 6, 3], S_MID, {f: [[1, 1, 4, 4, BORE], [2, 2, 2, 2, SEAM]]}),
                M([-4.5, -2.5, -18], [9, 2, 2], S_DARK, {}),
                M([-4.5, 0, -8], [1, 7, 2], S_DARK), M([3.5, 0, -8], [1, 7, 2], S_DARK),
                D([-0.5, -3, -18], [1, 3, 10], S_DARK),
                M([-1.5, -7, -26], [3, 6, 3], RUB, {sd: [[0, 1, 3, 1, SEAM], [0, 3, 3, 1, SEAM]]}, {rot: [8, 0, 0], pivot: [0, 0, -24.5]}),
                grip(-1.5, 3, 6, 4, 2, RUB),
                ...guard(-1.5, 3, -2, 6, -3),
                D([-0.5, -2, 1], [1, 2, 1], S_SHINE),
                D([-1, 2, 6], [2, 2, 10], S_DARK, {sd: [[0, 0, 10, 1, S_LIGHT]]}),
                D([-1, -2, 6], [2, 2, 10], S_DARK),
                M([-2.5, -4, 15.5], [5, 10, 2], RUB, {k: [[1, 1, 3, 8, shade(RUB, 1.3)]]})
            ],
            magazine: {pivot: [0, -2.5, -12.5], cubes: [
                M([-4, -6.5, -16.5], [8, 8, 8], OLIVE, {f: drumFace, k: drumFace, sd: [[0, 1, 8, 1, OLIVE_L], [0, 3, 8, 2, SEAM], [0, 6, 8, 1, OLIVE_L]]}),
                D([-1, -3.5, -17.5], [2, 2, 10], S_SHINE)]},
            bolt: {pivot: [-3.4, 4.5, -2.5], cubes: [D([-4, 4, -4], [1, 1, 3], S_SHINE)]},
            sight: {pivot: [0, 8, -5], cubes: [
                M([-2, 8, -7], [4, 1, 4], S_DARK),
                D([-2, 9, -5], [1, 4, 1], S_DARK), D([1, 9, -5], [1, 4, 1], S_DARK),
                D([-2, 12, -5], [4, 1, 1], S_DARK, {f: [[1, 0, 2, 1, AMBER]]}),
                D([-1, 9, -6], [2, 1, 1], S_LIGHT)]},
            muzzle: [0, 4.5, -35.5],
            ejection: [0, 4, 6]
        }, old('grenade_launcher')));

        // ---- rocket launcher: a long tube in two shades with rings and a bell at each end, a red nose in the mouth (bone
        // "magazine"), an optic on the left, a front grip, a shoulder pad, stencilled warnings
        SPECS.rocket_launcher = detailed(weaponSpec(943, {
            body: [
                M([-3.5, 0, -36], [7, 7, 46], OLIVE, {tp: [[3, 0, 1, 46, OLIVE_L]], sd: [[6, 1, 3, 2, '#d4c25a'], [30, 1, 4, 1, '#d4c25a'], [30, 3, 4, 1, '#d4c25a'], [14, 5, 12, 1, SEAM]]}),
                M([-4, -0.5, -40], [8, 8, 4], S_DARK, {f: [[1, 1, 6, 6, BORE], [3, 3, 2, 2, RED]], sd: screws(1, 1, 2, 2)}),
                M([-4.5, -1, -41], [9, 9, 1], S_MID, {f: [[1, 1, 7, 7, BORE]]}),
                M([-4, -0.5, 9], [8, 8, 3], S_DARK, {k: [[1, 1, 6, 6, BORE]]}),
                M([-4.5, -1, 12], [9, 9, 1], S_MID, {k: [[1, 1, 7, 7, BORE]]}),
                M([-4, -0.5, -24], [8, 8, 2], S_DARK), M([-4, -0.5, -8], [8, 8, 2], S_DARK),
                grip(-1.5, 3, 7, 4, 1, RUB),
                ...guard(-1.5, 3, -1, 6, -3),
                D([-0.5, -2, 2], [1, 2, 1], RED),
                M([-1.5, -6, -18], [3, 6, 3], RUB, {sd: [[0, 1, 3, 1, SEAM], [0, 3, 3, 1, SEAM]]}),
                M([-3.5, -3.5, 2], [7, 4, 6], RUB, {k: [[1, 1, 5, 2, shade(RUB, 1.3)]]}),
                M([3.5, 2.5, -14], [2, 2, 10], S_DARK),
                M([4.5, 2, -15], [3, 5, 8], S_MID, {f: [[1, 1, 1, 3, LENS_D], [1, 2, 1, 1, LENS]], k: [[1, 1, 1, 3, LENS_D]], tp: [[1, 1, 1, 6, SEAM]]}),
                D([-4.5, 2, -30], [1, 2, 2], S_SHINE), D([-4.5, 2, 4], [1, 2, 2], S_SHINE)
            ],
            magazine: {pivot: [0, 3.5, 10], cubes: [M([-2, 1.5, 9.5], [4, 4, 4], RED, {k: [[1, 1, 2, 2, S_DARK]], sd: [[0, 0, 4, 1, '#e8604f']]})]},
            bolt: {pivot: [-4, 3.5, -1], cubes: [D([-4.6, 3, -2], [1, 1, 2], S_SHINE)]},
            sight: {pivot: [0, 7, -6], cubes: [D([-0.5, 7, -7], [1, 2, 1], S_LIGHT), D([-1.5, 7, 3], [3, 2, 1], S_LIGHT, {k: [[1, 0, 1, 1, BORE]]})]},
            muzzle: [0, 3.5, -41.5],
            ejection: [0, 3.5, 13.5]
        }, old('rocket_launcher')));

        // ---- flamethrower: a nozzle with an igniter and a pilot flame, a shroud with heat vents, a fuel line along the
        // barrel, a red tank with a gauge and a valve (bone "magazine"), a foregrip and a short stock
        const FUEL = '#a83a2b', FUEL_L = '#cf5a40';
        SPECS.flamethrower = detailed(weaponSpec(944, {
            body: [
                M([-3, 0, -9], [6, 7, 17], S_MID, {sd: [[1, 1, 4, 4, S_DARK], ...screws(7, 1, 3, 3)], tp: [[2, 0, 2, 17, S_DARK]]}),
                M([-3, 0.5, -22], [6, 6, 13], S_DARK, {sd: holes(1, 1, 6, 2, 4), tp: holes(1, 1, 6, 2)}),
                ...barrel(0, 3.5, -36, 15, 4, S_DARK),
                M([-2.5, 1, -39], [5, 5, 3], COPPER, {f: [[1, 1, 3, 3, BORE]], sd: [[0, 0, 3, 1, shade(COPPER, 1.3)]]}),
                D([-1, -0.5, -37], [2, 1, 2], S_MID), G([-0.5, -1.5, -38.5], [1, 1, 1], AMBER, {}, {inflate: 0.15}),
                D([2.5, 1, -34], [1, 1, 25], COPPER, {sd: [[0, 0, 25, 1, shade(COPPER, 1.3)]]}),
                M([-1, -5, -24], [2, 5, 3], RUB, {sd: [[0, 1, 3, 1, SEAM], [0, 3, 3, 1, SEAM]]}),
                grip(-1.5, 3, 7, 4, 2, RUB),
                ...guard(-1.5, 3, -2, 6, -3),
                D([-0.5, -2, 1], [1, 2, 1], S_SHINE),
                M([-2, 0.5, 8], [4, 5, 7], S_MID),
                M([-3, -2, 15], [6, 8, 2], RUB, {k: [[1, 1, 4, 6, shade(RUB, 1.3)]]}),
                D([-1, 7, -6], [2, 1, 10], S_DARK, {tp: notches(10, 2)})
            ],
            magazine: {pivot: [0, -4.5, -4], cubes: [
                M([-3.5, -9, -11], [7, 8, 13], FUEL, {sd: [[0, 1, 13, 1, FUEL_L], [0, 6, 13, 1, shade(FUEL, 0.7)], [5, 2, 3, 3, '#e8e0c8']], f: [[2, 2, 3, 3, S_DARK]], tp: [[1, 1, 5, 11, FUEL_L]]}),
                D([-1, -2, -9], [2, 2, 2], S_MID), D([-1.5, -1, -10], [3, 1, 1], RED),
                D([-3.5, -10, -11], [7, 1, 13], S_DARK)]},
            bolt: {pivot: [-3.4, 3.5, -2], cubes: [D([-3.9, 3, -3], [1, 1, 2], S_SHINE)]},
            sight: {pivot: [0, 8, -9.5], cubes: [D([-0.5, 8, -10], [1, 2, 1], S_LIGHT)]},
            muzzle: [0, 3.5, -39.5],
            ejection: [-3, 4, 0]
        }, old('flamethrower')));

        // ---- the hydraulic hammer (rebuilt: the head sits on the shaft). A steel shaft with wrapped grips and a pommel; the
        // shaft runs into a collar and on through the head; the head is a block with two striking plates, side braces and a
        // hydraulic cylinder on its back (bone "piston", it strikes on the blow)
        SPECS.hydraulic_hammer = {res: 256, separateFaces: true, noCoplanarFaces: true, seed: 945, weapon: true, bones: [
            {name: 'gun', parent: undefined, pivot: [0, 0, 0], cubes: [
                M([-1.5, -1.5, -40], [3, 3, 54], S_DARK, {sd: [[0, 0, 54, 1, S_LIGHT], ...screws(4, 1, 6, 6)]}),
                M([-2, -2, -3], [4, 4, 7], RUB, {sd: [[1, 0, 1, 4, SEAM], [3, 0, 1, 4, SEAM], [5, 0, 1, 4, SEAM]]}),
                M([-2, -2, 8], [4, 4, 5], RUB, {sd: [[1, 0, 1, 4, SEAM], [3, 0, 1, 4, SEAM]]}),
                M([-2.5, -2.5, 13], [5, 5, 3], S_MID, {k: [[1, 1, 3, 3, S_DARK]]}),
                M([-2.5, -2.5, -6], [5, 5, 2], S_MID),
                M([-2.5, -2.5, -32], [5, 5, 4], S_MID, {sd: screws(1, 1, 2, 2)})]},
            {name: 'head', parent: 'gun', pivot: [0, 0, -38], cubes: [
                M([-5, -6, -45], [10, 12, 11], S_MID, {sd: [[1, 1, 9, 1, '#c9a227'], [1, 10, 9, 1, '#c9a227'], [2, 3, 7, 6, S_DARK], ...screws(2, 5, 4, 2)], tp: [[2, 2, 6, 7, S_DARK]], bt: [[2, 2, 6, 7, S_DARK]]}),
                M([-4.5, -9, -44.5], [9, 3, 10], S_LIGHT, {bt: [[1, 1, 7, 8, S_MID], [3, 3, 3, 4, S_SHINE]], sd: [[0, 0, 10, 1, S_SHINE]]}),
                M([-4.5, 6, -44.5], [9, 2, 10], S_DARK, {}),
                M([-6, -5, -43], [1, 10, 7], S_DARK, {all: screws(1, 1, 3, 2)}),
                M([5, -5, -43], [1, 10, 7], S_DARK, {all: screws(1, 1, 3, 2)}),
                M([-3, -3.5, -34.5], [6, 7, 3], S_DARK, {k: [[1, 1, 4, 5, SEAM]]})]},
            {name: 'piston', parent: 'head', pivot: [0, 8, -39.5], cubes: [
                M([-2, 8, -42], [4, 4, 5], S_MID, {sd: [[0, 1, 5, 1, SEAM]], tp: [[1, 1, 2, 3, S_DARK]]}),
                D([-1, 12, -41], [2, 3, 3], CHROME, {sd: [[0, 0, 3, 3, S_SHINE]]}),
                D([-1.5, 15, -41.5], [3, 1, 4], S_DARK),
                D([1.5, 9, -38], [1, 1, 5], COPPER)]}],
            animations: {
                'animation.weapon.idle': {length: 1, loop: 'loop', bones: {piston: {p: {'0.000': still(0, 0, 0), '1.000': still(0, 0, 0)}}}},
                'animation.weapon.aim': {length: 0.2, loop: 'hold', bones: {gun: {r: {'0.000': still(0, 0, 0), '0.200': still(0, 0, 0)}}}},
                'animation.weapon.shot': {length: 0.3, loop: 'once', bones: {piston: {p: {'0.000': still(0, 0, 0), '0.080': still(0, -3, 0), '0.300': still(0, 0, 0)}}}},
                'animation.weapon.empty': {length: 0.1, loop: 'once', bones: {gun: {r: {'0.000': still(0, 0, 0), '0.100': still(0, 0, 0)}}}}}};

        // ---- the chain sword (id vibro_machete, kept so that worlds lose nothing): a long two-handed grip with a pommel, a
        // motor housing with a cooling fin and an exhaust in place of a guard, a flat bar of a blade with a red rim, and the
        // chain of teeth round its edge (bone "edge": the lower run; "chain_top": the upper run), which runs while it is held
        const TEETH_LOW = [], TEETH_TOP = [];
        for (let z = -40; z <= -8; z += 2) {
            // a tooth: a hook leaning towards the run of the chain
            TEETH_LOW.push(D([-0.5, -6, z], [1, 2, 1], CHROME, {f: [[0, 1, 1, 1, S_LIGHT]]}, {inflate: 0.1}));
            TEETH_TOP.push(D([-0.5, 5, z], [1, 2, 1], CHROME, {f: [[0, 0, 1, 1, S_LIGHT]]}, {inflate: 0.1}));
        }
        const chainRun = {length: 0.3, loop: 'loop'};
        SPECS.vibro_machete = {res: 256, separateFaces: true, noCoplanarFaces: true, seed: 946, weapon: true, bones: [
            {name: 'gun', parent: undefined, pivot: [0, 0, 0], cubes: [
                M([-1.5, -1.5, -2], [3, 3, 13], RUB, {sd: [[1, 0, 1, 3, SEAM], [3, 0, 1, 3, SEAM], [5, 0, 1, 3, SEAM], [7, 0, 1, 3, SEAM], [9, 0, 1, 3, SEAM]]}),
                M([-2, -2, 10.5], [4, 4, 3], S_MID, {k: [[1, 1, 2, 2, RED]]}),
                M([-4, -6, -9], [8, 12, 7], S_DARK, {sd: [[1, 2, 5, 1, SEAM], [1, 4, 5, 1, SEAM], [1, 6, 5, 1, SEAM], [1, 8, 5, 1, SEAM], ...screws(0, 0, 2, 6), ...screws(0, 11, 2, 6)], f: [[1, 1, 6, 10, S_MID], [3, 2, 2, 8, RED]], k: [[2, 2, 4, 8, RED]]}),
                M([-5, -5, -8], [1, 10, 5], S_MID, {all: [[0, 1, 5, 1, SEAM], [0, 3, 5, 1, SEAM], [0, 5, 5, 1, SEAM], [0, 7, 5, 1, SEAM]]}),
                M([4, -5, -8], [1, 10, 5], S_MID, {all: [[0, 1, 5, 1, SEAM], [0, 3, 5, 1, SEAM], [0, 5, 5, 1, SEAM], [0, 7, 5, 1, SEAM]]}),
                M([-3, 6, -8], [6, 2, 5], S_MID, {tp: [[1, 1, 4, 1, SEAM], [1, 3, 4, 1, SEAM]]}),
                D([1.5, 7, -4], [2, 2, 5], S_DARK, {k: [[0, 0, 2, 2, BORE]], sd: [[0, 0, 5, 1, COPPER]]}),
                D([-3.5, 7, -4], [2, 2, 5], S_DARK, {k: [[0, 0, 2, 2, BORE]], sd: [[0, 0, 5, 1, COPPER]]}),
                M([-1, -9, -6], [2, 3, 3], S_MID, {f: [[0, 1, 2, 1, RED]]}),
                D([-1, -2, -2.5], [2, 1, 1], RED)]},
            {name: 'blade', parent: 'gun', pivot: [0, 0, -8], cubes: [
                M([-1, -4, -41], [2, 9, 33], S_MID, {sd: [[0, 0, 33, 1, RED], [0, 8, 33, 1, RED], [4, 3, 25, 1, SEAM], [4, 5, 25, 1, SEAM], ...screws(2, 4, 4, 8)]}),
                M([-0.5, -3, -43], [1, 7, 2], S_MID, {edge: false}),
                M([-0.5, -1, -45], [1, 3, 2], S_MID, {edge: false}),
                // the teeth round the rounded tip (they run too, but are drawn standing)
                D([-0.5, -5, -43], [1, 1, 1], CHROME, {}, {inflate: 0.1}), D([-0.5, 4, -43], [1, 1, 1], CHROME, {}, {inflate: 0.1}),
                D([-0.5, -3, -45], [1, 1, 1], CHROME, {}, {inflate: 0.1}), D([-0.5, 2, -45], [1, 1, 1], CHROME, {}, {inflate: 0.1}),
                D([-0.5, 0, -46.5], [1, 1, 1], CHROME, {}, {inflate: 0.1}),
                M([-1.5, -1, -12], [3, 3, 4], S_DARK)]},
            {name: 'edge', parent: 'blade', pivot: [0, -5, -24], cubes: TEETH_LOW},
            {name: 'chain_top', parent: 'blade', pivot: [0, 5, -24], cubes: TEETH_TOP}],
            animations: {
                // the chain runs: each run moves on by one tooth and starts over, so the teeth seem to travel round the bar
                'animation.weapon.idle': Object.assign({bones: {edge: {p: {'0.000': still(0, 0, 0), '0.300': still(0, 0, 2)}}, chain_top: {p: {'0.000': still(0, 0, 0), '0.300': still(0, 0, -2)}}}}, chainRun),
                'animation.weapon.aim': {length: 0.2, loop: 'hold', bones: {gun: {r: {'0.000': still(0, 0, 0), '0.200': still(0, 0, 0)}}}},
                'animation.weapon.shot': {length: 0.2, loop: 'once', bones: {blade: {p: {'0.000': still(0, 0, 0), '0.050': still(0.3, 0, 0), '0.100': still(-0.3, 0, 0), '0.200': still(0, 0, 0)}}}},
                'animation.weapon.empty': {length: 0.1, loop: 'once', bones: {gun: {r: {'0.000': still(0, 0, 0), '0.100': still(0, 0, 0)}}}}}};

        // ---- the guns of survivors, bigger than in block E and in the hands of a human: the grip at the origin, the grip
        // running down to y -6 (SurvivorHands holds them there), the line of sight about 3 to 4 above it
        const smallFlashAt = (spec) => {
            const flash = spec.bones.find(b => b.name === 'muzzle_flash');
            const m = flash.pivot;
            flash.cubes = [C([m[0] - 1, m[1] - 1, m[2] - 3], [2, 2, 3], FLASH), C([m[0] - 2, m[1] - 0.5, m[2] - 2], [4, 1, 1], FLASH, {inflate: -0.05})];
            return spec;
        };
        // a pistol: a slide with serrations and an ejection port, a frame with an accessory rail, a grip with panels, a
        // hammer, sights with dots
        SPECS.pistol = smallFlashAt(detailed(weaponSpec(947, {
            body: [
                M([-1.5, -1, -10], [3, 2, 10], S_DARK, {sd: [[1, 1, 3, 1, SEAM]], bt: notches(10, 3)}),
                D([-1, -2, -9], [2, 1, 4], S_DARK, {bt: notches(4, 2)}),
                grip(-1.5, 3, 7, 4, -3, PARK),
                D([-1.6, -5, -2.5], [1, 3, 2], WOOD, {}, {rot: [-16, 0, 0], pivot: [0, 0, -1]}),
                D([0.6, -5, -2.5], [1, 3, 2], WOOD, {}, {rot: [-16, 0, 0], pivot: [0, 0, -1]}),
                ...guard(-1, 2, -7, 4, -2.5),
                D([-0.5, -2, -4], [1, 1, 1], S_SHINE)
            ],
            magazine: {pivot: [0, -3, -2], cubes: [D([-1, -7.5, -2], [2, 1, 3], S_DARK, {}, {rot: [-16, 0, 0], pivot: [0, 0, -1]})]},
            bolt: {pivot: [0, 2, -4], cubes: [
                M([-1.5, 1, -11], [3, 3, 12], S_MID, {sd: [[8, 0, 1, 3, SEAM], [9, 1, 1, 2, SEAM], [10, 0, 1, 3, SEAM], [3, 0, 3, 1, S_DARK]], f: [[1, 1, 1, 1, BORE]], tp: [[1, 1, 1, 10, S_LIGHT]]}),
                D([-1, 1.5, 1], [2, 2, 1], S_DARK)]},
            sight: {pivot: [0, 4, -6], cubes: [D([-0.5, 4, -10.5], [1, 1, 1], S_DARK, {f: [[0, 0, 1, 1, AMBER]]}), D([-1, 4, -0.5], [2, 1, 1], S_DARK, {k: [[0, 0, 1, 1, AMBER]]})]},
            muzzle: [0, 2.5, -11.5],
            ejection: [-1.5, 3, -4]
        }, old('pistol'))));
        // a submachine gun: a receiver with a top rail, a perforated barrel shroud, a short muzzle, a curved magazine, a
        // vertical foregrip, a folding wire stock
        SPECS.submachine_gun = smallFlashAt(detailed(weaponSpec(948, {
            body: [
                M([-1.5, 0, -10], [3, 4, 16], S_MID, {sd: [[2, 1, 3, 2, S_DARK], ...screws(9, 0, 3, 2)], tp: [[1, 0, 1, 16, S_DARK]]}),
                rail(0, 4, -9, 12, 2),
                M([-1.5, 0.5, -17], [3, 3, 7], S_DARK, {sd: holes(1, 1, 3, 2), tp: holes(1, 1, 3, 2)}),
                ...barrel(0, 2, -20, 4, 3, S_DARK),
                grip(-1, 2, 6, 3, 1, RUB),
                ...guard(-1, 2, -2, 4, -2),
                D([-0.5, -1.5, 0], [1, 1, 1], S_SHINE),
                M([-1, -5, -9], [2, 5, 2], RUB, {sd: [[0, 1, 2, 1, SEAM], [0, 3, 2, 1, SEAM]]}),
                D([-1, 1, 6], [2, 1, 9], S_DARK), D([-1, -2, 6], [2, 1, 9], S_DARK),
                M([-1.5, -3, 15], [3, 6, 1], RUB)
            ],
            magazine: {pivot: [0, -1, -4], cubes: [
                M([-1, -6, -6], [2, 6, 3], S_DARK, {sd: [[0, 1, 3, 1, S_LIGHT]]}, {rot: [12, 0, 0], pivot: [0, 0, -4.5]}),
                M([-1, -10.5, -7], [2, 5, 3], S_DARK, {sd: [[0, 3, 3, 1, S_LIGHT]]}, {rot: [24, 0, 0], pivot: [0, -5.9, -5.7]})]},
            bolt: {pivot: [-1.5, 2.5, -2], cubes: [D([-2.5, 2, -3], [1, 1, 2], S_SHINE)]},
            sight: {pivot: [0, 5, -3], cubes: [M([-1, 5, -4], [2, 2, 3], S_DARK, {f: [[0, 0, 1, 1, LENS]], k: [[0, 0, 1, 1, LENS_D]]}), D([-0.5, 5, -9], [1, 1, 1], S_DARK)]},
            muzzle: [0, 2, -20.5],
            ejection: [-1.5, 2.5, -2]
        }, old('submachine_gun'))));
        // a carbine: wood furniture and a dark steel action (in the manner of the old service carbines), a long barrel with a
        // front sight post, a box magazine, a scope rail, a bolt handle
        SPECS.carbine = smallFlashAt(detailed(weaponSpec(949, {
            body: [
                M([-1.5, 0, -8], [3, 4, 14], S_MID, {sd: [[2, 1, 4, 2, S_DARK], ...screws(9, 0, 2, 2)], tp: [[1, 0, 1, 14, S_DARK]]}),
                rail(0, 4, -7, 10, 2),
                M([-1.5, -1, -22], [3, 3, 14], WOOD, {sd: [[0, 0, 14, 1, WOOD_L], [3, 2, 9, 1, shade(WOOD, 0.75)]], tp: [[1, 1, 1, 12, WOOD_L]]}),
                ...barrel(0, 2.5, -30, 22, 3, S_DARK),
                D([-0.5, 4, -29], [1, 2, 1], S_DARK),
                D([-1.5, 1, -27], [3, 3, 2], S_MID),
                grip(-1, 2, 5, 3, 1, WOOD),
                ...guard(-1, 2, -2, 4, -2),
                D([-0.5, -1.5, 0], [1, 1, 1], S_SHINE),
                M([-1.5, -1, 6], [3, 4, 6], WOOD, {sd: [[0, 0, 6, 1, WOOD_L]]}),
                M([-1.5, -3, 12], [3, 6, 7], WOOD, {sd: [[0, 0, 7, 1, WOOD_L], [2, 3, 3, 1, shade(WOOD, 0.75)]], tp: [[1, 1, 1, 5, WOOD_L]]}),
                M([-1.5, -3.5, 19], [3, 7, 1], RUB)
            ],
            magazine: {pivot: [0, -1, -3], cubes: [M([-1, -6, -5], [2, 6, 3], S_DARK, {sd: [[0, 1, 3, 1, S_LIGHT], [0, 4, 3, 1, SEAM]]}, {rot: [8, 0, 0], pivot: [0, 0, -3.5]})]},
            bolt: {pivot: [-1.5, 2.5, 1], cubes: [D([-2.5, 2, 0], [1, 1, 2], S_SHINE), D([-3, 1.5, 1.5], [1, 1, 1], S_DARK, {}, {inflate: 0.2})]},
            sight: {pivot: [0, 5, -2], cubes: [
                M([-1, 5, -5], [2, 2, 6], S_DARK, {f: [[0, 0, 2, 2, LENS_D]], k: [[0, 0, 2, 2, LENS_D]], sd: [[0, 0, 6, 1, S_LIGHT]]}),
                D([-1.5, 4.5, -4], [3, 1, 1], S_MID), D([-1.5, 4.5, 0], [3, 1, 1], S_MID)]},
            muzzle: [0, 2.5, -30.5],
            ejection: [-1.5, 3, 0]
        }, old('carbine'))));

        // ---- rail rifle: the Contour's rifle. Two long rails above and below an open bore, six coil rings, a heat sink
        // block, a long scope, the cell in a cradle, a skeleton stock; dark metal and red lines
        const coil = (z) => M([-3.5, -1, z], [7, 8, 2], CONT_M, {sd: [[0, 3, 2, 1, RED]], f: [[1, 1, 5, 1, RED], [1, 6, 5, 1, SEAM]], k: [[1, 1, 5, 1, RED]]});
        const railCell = (o) => M(o, [5, 9, 6], CONT, {sd: [[0, 2, 6, 1, CELL], [0, 6, 6, 1, CELL]], f: [[2, 2, 1, 5, CELL]], k: [[2, 2, 1, 5, CELL]], wear: false});
        SPECS.rail_rifle = flashColour(detailed(weaponSpec(950, {
            body: [
                M([-3, 0, -14], [6, 7, 26], CONT, {tp: [[2, 0, 2, 26, RED]], sd: [[2, 1, 8, 2, CONT_M], [14, 3, 8, 1, SEAM], ...screws(1, 5, 8, 3)]}),
                M([-3.5, 1, -12], [1, 5, 10], CONT_M, {all: [[1, 1, 8, 1, RED]]}),
                M([2.5, 1, -12], [1, 5, 10], CONT_M, {all: [[1, 1, 8, 1, RED]]}),
                M([-1.5, 4, -68], [3, 2, 54], CONT, {sd: [[0, 1, 54, 1, RED]], tp: [[1, 0, 1, 54, RED]]}),
                M([-1.5, 0, -68], [3, 2, 54], CONT, {sd: [[0, 0, 54, 1, RED]]}),
                G([-1, 2, -66], [2, 2, 52], '#2a0606', {}, {inflate: -0.25}),
                coil(-22), coil(-30), coil(-38), coil(-46), coil(-54), coil(-62),
                M([-3, -1, -71], [6, 8, 3], CONT_M, {f: [[1, 2, 4, 4, '#120808'], [2, 3, 2, 2, RED]], sd: screws(1, 1, 2, 4)}),
                M([-2.5, 7, -20], [5, 2, 6], CONT_M, {tp: [[0, 1, 5, 1, SEAM], [0, 3, 5, 1, SEAM], [0, 5, 5, 1, SEAM]]}),
                grip(-1.5, 3, 7, 4, 3, RUB),
                ...guard(-1.5, 3, -1, 6, -3),
                D([-0.5, -2, 1], [1, 2, 1], RED),
                D([-2.5, 1, 12], [5, 1, 12], CONT_M), D([-2.5, 4, 12], [5, 1, 12], CONT_M),
                M([-2, -3, 18], [4, 5, 2], CONT), M([-3, -6, 24], [6, 13, 3], CONT_M, {k: [[1, 1, 4, 11, RED]]}),
                M([-2, 5, 15], [4, 2, 9], RUB)
            ],
            magazine: {pivot: [0, 0, -5], cubes: [railCell([-2.5, -8, -8]), D([-3, -9, -8.5], [6, 1, 7], CONT_M)]},
            bolt: {pivot: [-4, 3.5, -1], cubes: [D([-4.4, 3, -2], [1, 1, 2], RED)]},
            sight: {pivot: [0, 10, -5], cubes: [
                M([-2, 10, -15], [4, 4, 19], CONT, {sd: [[0, 0, 19, 1, RED], [5, 1, 1, 2, SEAM], [13, 1, 1, 2, SEAM]]}),
                M([-3, 9, -19], [6, 6, 4], CONT_M, {f: [[1, 1, 4, 4, LENS_D], [2, 2, 2, 2, '#ff9a8a']]}),
                M([-2.5, 9.5, 4], [5, 5, 2], CONT_M, {k: [[1, 1, 3, 3, '#5a1a16']]}),
                D([-1, 7, -11], [2, 3, 2], CONT_M), D([-1, 7, 0], [2, 3, 2], CONT_M),
                D([2, 11, -7], [1, 2, 2], CONT_M, {sd: [[0, 0, 2, 1, RED]]})]},
            muzzle: [0, 3, -71.5],
            ejection: [-3, 5, -2]
        }, old('rail_rifle'))), '#ff6a50');

        // ---- arc emitter: a body with a heat sink, four copper coils with insulating rings, a capacitor bank on the side, an
        // emitter of three prongs around a glowing core, the cell underneath, a short stock
        const copperRing = (z) => M([-3, 0, z], [6, 7, 2], COPPER, {sd: [[0, 0, 2, 1, shade(COPPER, 1.35)], [0, 3, 2, 1, shade(COPPER, 0.7)]], tp: [[0, 0, 6, 1, shade(COPPER, 1.35)]]});
        SPECS.arc_emitter = flashColour(detailed(weaponSpec(951, {
            body: [
                M([-3, 0, -10], [6, 7, 20], CONT, {tp: [[2, 0, 2, 20, RED]], sd: [[2, 1, 6, 2, CONT_M], ...screws(1, 5, 6, 3)]}),
                M([-2, 1, -30], [4, 5, 20], CONT_M, {sd: [[0, 2, 20, 1, RED]]}),
                copperRing(-29), copperRing(-25), copperRing(-21), copperRing(-17),
                M([3, 0.5, -26], [2, 4, 10], CONT, {sd: [[1, 1, 2, 2, CELL], [4, 1, 2, 2, CELL], [7, 1, 2, 2, CELL]]}),
                M([-3, 7, -8], [6, 2, 6], CONT_M, {tp: [[0, 1, 6, 1, SEAM], [0, 3, 6, 1, SEAM]]}),
                M([-2.5, 0.5, -32], [5, 6, 2], CONT, {f: [[1, 1, 3, 4, SEAM]]}),
                M([-3, 5, -40], [1, 1, 8], CONT_M, {sd: [[0, 0, 2, 1, COPPER]]}), M([2, 5, -40], [1, 1, 8], CONT_M, {sd: [[0, 0, 2, 1, COPPER]]}),
                M([-0.5, -0.5, -40], [1, 1, 8], CONT_M, {sd: [[0, 0, 2, 1, COPPER]]}),
                G([-1, 2, -37], [2, 2, 2], '#dff4ff', {}, {inflate: 0.2}),
                grip(-1.5, 3, 7, 4, 2, RUB),
                ...guard(-1.5, 3, -2, 6, -3),
                D([-0.5, -2, 1], [1, 2, 1], RED),
                M([-2, 0.5, 9.5], [4, 5, 6], CONT),
                M([-2.5, -2, 15.5], [5, 8, 2], CONT_M, {k: [[1, 1, 3, 6, RED]]})
            ],
            magazine: {pivot: [0, 0, -4], cubes: [railCell([-2.5, -8, -7]), D([-3, -9, -7.5], [6, 1, 7], CONT_M)]},
            bolt: {pivot: [-4, 3.5, -1], cubes: [D([-4.4, 3, -2], [1, 1, 2], RED)]},
            sight: {pivot: [0, 9, -3], cubes: [M([-1, 9, -6], [2, 2, 6], CONT, {f: [[0, 0, 2, 2, RED]]})]},
            muzzle: [0, 3, -40.5],
            ejection: [0, 9, 2]
        }, old('arc_emitter'))), '#9fd8ff');
    })();

    // ------------------------------------------------------------------ manipulators (1.7.0, block B)
    // Robot arms of the multiblock workshops, GeckoLib blocks in three kinds: a welder, a three-finger gripper and a
    // screwdriver. They share the arm: a base, a turret that turns (bone "turret"), an upright upper arm ("lower_arm", 12 px
    // from the shoulder at y 9 to the elbow at y 21), a forearm sleeve ("forearm") with three telescopic stages
    // ("extension_1..3", each slides up to 9 px forward) and a wrist ("wrist") at 11.5 px in front of the elbow, holding the
    // tool pointing forward (-Z). The code (ManipulatorPose) turns and bends them every frame so that the tool's tip touches
    // the machine under assembly; the numbers there must match these. The tips: welder 7 px, gripper 6.5 px, screwdriver 8 px
    // in front of the wrist (the welder's 6.75). Whole sizes only: GeckoLib reads the texture by sizes rounded down, so a
    // fractional size shows holes (textureHoles checks it).
    (() => {
        const FRAME = {c: '#4a4f56', n: 0.08};
        const DARK = {c: '#2a2d31', n: 0.06, edge: false};
        const ARM = {c: '#d9a62e', n: 0.07};
        const STEEL = {c: '#9aa3ad', n: 0.06};
        function arm(accent) {
            const turret = Object.assign({}, ARM, {c: accent, tp: [[1, 1, 2, 2, '#2a2d31']]});
            return [
                {name: 'base', parent: undefined, pivot: [0, 0, 0], cubes: [
                    C([-6, 0, -6], [12, 3, 12], Object.assign({}, FRAME, {tp: [[0, 0, 12, 1, accent], [0, 11, 12, 1, accent]]})),
                    C([-4, 2, -4], [8, 3, 8], DARK)]},
                {name: 'turret', parent: 'base', pivot: [0, 4, 0], cubes: [C([-3.5, 4, -3.5], [7, 4, 7], turret)]},
                {name: 'lower_arm', parent: 'turret', pivot: [0, 9, 0], cubes: [
                    C([-3, 6, -2.5], [6, 6, 5], FRAME),
                    C([-1.5, 9, -1.5], [3, 9, 3], ARM)]},
                {name: 'forearm', parent: 'lower_arm', pivot: [0, 21, 0], cubes: [
                    C([-3, 17, -2], [6, 7, 4], FRAME),
                    C([-2.5, 18.5, -10], [5, 5, 11], ARM)]},
                {name: 'extension_1', parent: 'forearm', pivot: [0, 21, 0], cubes: [C([-2, 19, -10.5], [4, 4, 10], STEEL)]},
                {name: 'extension_2', parent: 'extension_1', pivot: [0, 21, 0], cubes: [C([-1.5, 19.5, -11.25], [3, 3, 10], STEEL)]},
                {name: 'extension_3', parent: 'extension_2', pivot: [0, 21, 0], cubes: [C([-1, 20, -11.75], [2, 2, 10], STEEL)]}
            ];
        }
        const idle = {'animation.manipulator.idle': {length: 1, loop: 'loop', bones: {turret: {r: {'0.000': [0, 0, 0], '1.000': [0, 0, 0]}}}}};
        SPECS.welding_manipulator = {
            res: 128, seed: 1701, block: true, noCoplanarFaces: true,
            bones: [...arm('#e07a24'),
                {name: 'wrist', parent: 'extension_3', pivot: [0, 21, -11.5], cubes: [
                    C([-2, 19, -14], [4, 4, 3], FRAME),
                    C([-1, 20, -17.5], [2, 2, 4], {c: '#b06a3a', n: 0.05}),
                    C([-0.5, 20.5, -18.25], [1, 1, 1], {c: '#9fd8ff', n: 0.02, edge: false})]}],
            animations: idle
        };
        const FINGER = {c: '#c3c8cd', n: 0.05, edge: false};
        SPECS.gripper_manipulator = {
            res: 128, seed: 1702, block: true, noCoplanarFaces: true,
            bones: [...arm('#3a8fd0'),
                {name: 'wrist', parent: 'extension_3', pivot: [0, 21, -11.5], cubes: [C([-2, 19, -13.75], [4, 4, 3], FRAME)]},
                {name: 'finger_top', parent: 'wrist', pivot: [0, 22, -13], cubes: [C([-0.5, 21.5, -18], [1, 1, 5], FINGER)]},
                {name: 'finger_left', parent: 'wrist', pivot: [1.3, 20.1, -13], cubes: [C([0.8, 19.6, -18], [1, 1, 5], FINGER)]},
                {name: 'finger_right', parent: 'wrist', pivot: [-1.3, 20.1, -13], cubes: [C([-1.8, 19.6, -18], [1, 1, 5], FINGER)]}],
            animations: idle
        };
        SPECS.screwdriver_manipulator = {
            res: 128, seed: 1703, block: true, noCoplanarFaces: true,
            bones: [...arm('#5aa04a'),
                {name: 'wrist', parent: 'extension_3', pivot: [0, 21, -11.5], cubes: [
                    C([-2, 19, -15], [4, 4, 4], Object.assign({}, FRAME, {sd: [[1, 1, 2, 1, '#5aa04a']]})),
                    C([-1, 20, -16.5], [2, 2, 2], DARK)]},
                {name: 'bit', parent: 'wrist', pivot: [0, 21, -16], cubes: [
                    C([-0.5, 20.5, -19.5], [1, 1, 4], {c: '#c3c8cd', n: 0.04, edge: false, f: [[0, 0, 1, 1, '#3a3f46']]})]}],
            animations: idle
        };
    })();

    // ------------------------------------------------------------------ the machine mind (1.9.0, block F)
    // Alien to the rest of the mod: near-black metal in slabs and blades, no hazard stripes, no yellow; thin lines of red light and
    // white points (they glow: glowmask by derive_textures.js). The modules are GeckoLib blocks larger than a block: the computer in
    // three looks (a rack 16x32, a server hall 48x48, the brain 48x64), the assembly line 48x32, the foundry 48x48, the hangar 80x64.
    (() => {
        const R2 = v => Math.round(v * 100) / 100;
        const loopOf = (length, fn) => looped(length, STEP_TIME, fn);
        const sin = t => Math.sin(2 * Math.PI * t);
        const DK = '#24272c', MD = '#383d45', LT = '#565d67', BK = '#14161a', RED = '#ff2a1f', WHT = '#eaf4ff', HOT = '#ff5a2a';
        const M = (c, more) => Object.assign({c, n: 0.07}, more || {});
        /** A slab with seams along its sides. */
        const seams = (len, h, step) => Array.from({length: Math.floor(h / step)}, (_, i) => [0, (i + 1) * step, len, 1, BK]);
        /** A line of red light with white points at its ends. */
        const line = (x, y, w, h) => [[x, y, w, h, RED], [x, y, 1, 1, WHT]];
        const glow = c => ({c, n: 0.02, edge: false});
        const spin = length => ({r: loopOf(length, t => [0, R2(360 * t), 0])});
        const turn = length => ({r: {'0.000': [0, 0, 0], [length.toFixed(3)]: [0, 360, 0]}});
        const block = (seed, res, bones, idle, work) => ({res, seed, block: true, noCoplanarFaces: true, separateFaces: true, bones, animations: {
            'animation.mind.idle': idle, 'animation.mind.work': work || idle}});
        const root = cubes => ({name: 'root', pivot: [0, 0, 0], cubes});

        // ---------------- I and II: a rack with its core in the open
        SPECS.mind_computer_1 = block(2001, 128, [
            root([
                C([-8, 0, -8], [16, 3, 16], M(DK, {sd: [[1, 1, 14, 1, BK]], tp: [[1, 1, 14, 14, MD]]})),
                C([-6, 3, -6], [12, 11, 12], M(MD, {f: [...seams(12, 11, 3), ...line(2, 1, 8, 1), ...line(2, 7, 5, 1), [9, 7, 1, 1, WHT], [9, 10, 1, 1, RED]],
                    sd: [...seams(12, 11, 2), ...line(1, 5, 1, 4)], k: [[2, 2, 8, 7, BK], [3, 3, 1, 5, LT], [6, 3, 1, 5, LT], [8, 3, 1, 5, LT]]})),
                C([-7, 14, -7], [14, 2, 14], M(DK, {sd: [[0, 1, 14, 1, RED]], tp: [[4, 4, 6, 6, BK]]})),
                ...[[-7, -7], [5, -7], [-7, 5], [5, 5]].map(([x, z]) => C([x, 16, z], [2, 11, 2], M(DK, {sd: [[0, 2, 2, 1, LT]]}))),
                C([-8, 27, -8], [16, 3, 16], M(MD, {sd: [...line(3, 1, 10, 1)], bt: [[5, 5, 6, 6, BK]]})),
                C([-5, 30, -5], [10, 2, 10], M(DK, {tp: [[2, 2, 6, 6, BK], [4, 4, 2, 2, RED]]}))]),
            {name: 'core', parent: 'root', pivot: [0, 21.5, 0], cubes: [C([-2.5, 19, -2.5], [5, 5, 5], M(RED, {n: 0.1, edge: false, f: [[2, 2, 1, 1, WHT]], sd: [[2, 2, 1, 1, WHT]], k: [[2, 2, 1, 1, WHT]]}))]},
            {name: 'shell', parent: 'root', pivot: [0, 21.5, 0], cubes: [
                C([-4.5, 18, -0.5], [1, 7, 1], M(LT, {edge: false})), C([3.5, 18, -0.5], [1, 7, 1], M(LT, {edge: false})),
                C([-0.5, 18, -4.5], [1, 7, 1], M(LT, {edge: false})), C([-0.5, 18, 3.5], [1, 7, 1], M(LT, {edge: false}))]},
            {name: 'cable_1', parent: 'root', pivot: [6, 14, 6.5], cubes: [C([6.5, 1, 5.5], [1, 14, 1], M(BK, {edge: false}))]},
            {name: 'cable_2', parent: 'root', pivot: [-6, 14, 6.5], cubes: [C([-7.5, 1, 4.5], [1, 14, 1], M(BK, {edge: false}))]}
        ], {length: 4, loop: 'loop', bones: {core: {r: {'0.000': [0, 0, 0], '4.000': [0, 360, 0]}, p: loopOf(4, t => [0, R2(0.6 * sin(t)), 0])},
            shell: {r: {'0.000': [0, 0, 0], '4.000': [0, -360, 0]}}}});

        // ---------------- III and IV: a hall of racks about a column
        const rack = (x, z) => C([x, 4, z], [12, 30, 12], M(MD, {f: [...seams(12, 30, 5), ...line(2, 2, 8, 1), ...line(2, 12, 8, 1), ...line(2, 22, 4, 1), [9, 22, 1, 1, WHT]],
            sd: [...seams(12, 30, 3), ...line(5, 6, 1, 16)], k: [...seams(12, 30, 5), ...line(2, 7, 8, 1), ...line(2, 17, 8, 1)], tp: [[3, 3, 6, 6, BK]]}));
        SPECS.mind_computer_2 = block(2002, 256, [
            root([
                C([-24, 0, -24], [48, 4, 48], M(DK, {sd: [...line(6, 2, 36, 1)], tp: [[4, 4, 40, 40, MD], [22, 4, 4, 40, BK], [4, 22, 40, 4, BK]]})),
                rack(-22, -22), rack(10, -22), rack(-22, 10), rack(10, 10),
                C([-7, 4, -7], [14, 8, 14], M(DK, {sd: [...line(2, 4, 10, 1)], tp: [[3, 3, 8, 8, BK]]})),
                C([-7, 34, -7], [14, 5, 14], M(DK, {sd: [...line(2, 2, 10, 1)], bt: [[3, 3, 8, 8, BK]]})),
                ...[[-6, -6], [4, -6], [-6, 4], [4, 4]].map(([x, z]) => C([x, 12, z], [2, 22, 2], M(LT, {sd: [[0, 6, 2, 1, BK], [0, 15, 2, 1, BK]]}))),
                C([-20, 36, -3], [40, 3, 6], M(MD, {sd: seams(40, 3, 2)})), C([-3, 39, -20], [6, 3, 40], M(MD, {sd: seams(40, 3, 2)})),
                ...[[-18, -18], [14, -18], [-18, 14], [14, 14]].map(([x, z]) => C([x, 34, z], [4, 3, 4], M(DK, {tp: [[1, 1, 2, 2, RED]]})))]),
            {name: 'core', parent: 'root', pivot: [0, 23, 0], cubes: [C([-3.5, 14, -3.5], [7, 18, 7], M(RED, {n: 0.12, edge: false, sd: [[3, 2, 1, 14, WHT]], f: [[3, 2, 1, 14, WHT]], k: [[3, 2, 1, 14, WHT]]}))]},
            {name: 'ring_1', parent: 'root', pivot: [0, 18, 0], cubes: [C([-9, 17, -9], [18, 2, 2], M(LT)), C([-9, 17, 7], [18, 2, 2], M(LT)), C([-9, 17, -7], [2, 2, 14], M(LT)), C([7, 17, -7], [2, 2, 14], M(LT))]},
            {name: 'ring_2', parent: 'root', pivot: [0, 28, 0], cubes: [C([-9, 27, -9], [18, 2, 2], M(LT)), C([-9, 27, 7], [18, 2, 2], M(LT)), C([-9, 27, -7], [2, 2, 14], M(LT)), C([7, 27, -7], [2, 2, 14], M(LT))]},
            {name: 'mast', parent: 'root', pivot: [0, 42, 0], cubes: [C([-1, 42, -1], [2, 5, 2], M(DK)), C([-5, 45, -0.5], [10, 1, 1], M(LT, {edge: false}))]}
        ], {length: 6, loop: 'loop', bones: {core: {r: {'0.000': [0, 0, 0], '6.000': [0, 360, 0]}}, ring_1: {r: {'0.000': [0, 0, 0], '6.000': [0, 360, 0]}, p: loopOf(6, t => [0, R2(1.5 * sin(t)), 0])},
            ring_2: {r: {'0.000': [0, 0, 0], '6.000': [0, -360, 0]}, p: loopOf(6, t => [0, R2(1.5 * sin(t + 0.5)), 0])}, mast: {r: {'0.000': [0, 0, 0], '6.000': [0, 360, 0]}}}});

        // ---------------- V: the brain, hung in a cradle of blades over its cables
        const lobe = (o, s) => C(o, s, M('#4a3a40', {n: 0.12, f: [[2, 2, s[0] - 4, 1, BK], [1, 5, s[0] - 3, 1, BK], [3, 4, 1, 1, RED], [s[0] - 4, 7, 1, 1, RED]], k: [[2, 3, s[0] - 4, 1, BK], [4, 6, 1, 1, RED]],
            sd: [[2, 2, s[2] - 4, 1, BK], [1, 6, s[2] - 3, 1, BK], [5, 4, 1, 1, RED]], tp: [[2, 2, 1, s[2] - 4, BK], [s[0] - 4, 3, 1, s[2] - 6, BK], [5, 5, 2, 2, RED]]}));
        const blade = (name, x, z, dx, dz) => ({name, parent: 'root', pivot: [x, 4, z], cubes: [
            C([x - (dx ? 1 : 4), 4, z - (dx ? 4 : 1)], dx ? [3, 38, 8] : [8, 38, 3], M(DK, {sd: [[1, 4, 1, 28, RED], ...seams(8, 38, 6)], f: [[1, 4, 1, 28, RED]], k: [[1, 4, 1, 28, RED]]})),
            C([dx ? x - dx * 7 - 2 : x - 3, 40, dz ? z - dz * 7 - 2 : z - 3], dx ? [12, 4, 6] : [6, 4, 12], M(MD, {sd: [[1, 1, 4, 1, RED]]}))]});
        SPECS.mind_computer_3 = block(2003, 256, [
            root([
                C([-24, 0, -24], [48, 4, 48], M(BK, {sd: [...line(4, 1, 40, 1)], tp: [[6, 6, 36, 36, DK], [10, 10, 28, 28, MD], [23, 4, 2, 40, RED], [4, 23, 40, 2, RED]]})),
                C([-8, 4, -8], [16, 6, 16], M(DK, {sd: [...line(2, 2, 12, 1)]})),
                ...[[-12, -3], [9, -3], [-3, -12], [-3, 9]].map(([x, z]) => C([x, 4, z], [3, 3, 3], M(LT))),
                ...[[-5, -5], [2, -5], [-5, 2], [2, 2]].map(([x, z]) => C([x, 10, z], [3, 14, 3], M(BK, {sd: [[1, 3, 1, 8, RED]]})))]),
            {name: 'brain', parent: 'root', pivot: [0, 32, 0], cubes: [
                lobe([-13, 24, -14], [12, 17, 28]), lobe([1, 24, -14], [12, 17, 28]), lobe([-9, 41, -11], [8, 4, 22]), lobe([1, 41, -11], [8, 4, 22]),
                C([-1, 26, -12], [2, 17, 24], M(RED, {n: 0.1, edge: false})), lobe([-10, 20, -10], [20, 4, 20])]},
            blade('blade_1', -21, 0, -1, 0), blade('blade_2', 20, 0, 1, 0), blade('blade_3', 0, -21, 0, -1), blade('blade_4', 0, 20, 0, 1),
            {name: 'eye_1', parent: 'root', pivot: [-6, 46, 0], cubes: [C([-7, 45, -1], [2, 12, 2], M(DK)), C([-8.5, 57, -2.5], [5, 5, 5], M(MD, {f: [[1, 1, 3, 3, RED], [2, 2, 1, 1, WHT]]}))]},
            {name: 'eye_2', parent: 'root', pivot: [6, 46, 3], cubes: [C([5, 45, 2], [2, 9, 2], M(DK)), C([3.5, 54, 0.5], [5, 5, 5], M(MD, {f: [[1, 1, 3, 3, RED], [2, 2, 1, 1, WHT]]}))]},
            {name: 'eye_3', parent: 'root', pivot: [0, 46, -6], cubes: [C([-1, 45, -7], [2, 14, 2], M(DK)), C([-2.5, 59, -8.5], [5, 5, 5], M(MD, {f: [[1, 1, 3, 3, RED], [2, 2, 1, 1, WHT]]}))]}
        ], {length: 5, loop: 'loop', bones: {brain: {p: loopOf(5, t => [0, R2(0.8 * sin(t)), 0]), r: loopOf(5, t => [R2(1.2 * sin(t)), R2(2 * sin(t + 0.25)), 0])},
            eye_1: {r: loopOf(5, t => [R2(6 * sin(t)), R2(60 * sin(t + 0.1)), 0])}, eye_2: {r: loopOf(5, t => [0, R2(-80 * sin(t)), R2(5 * sin(t))])},
            eye_3: {r: loopOf(5, t => [R2(4 * sin(t + 0.3)), R2(90 * sin(t + 0.6)), 0])}}});

        // ---------------- the assembly line: a belt through a portal, two arms over it
        const arm = (name, x) => [
            {name: name, parent: 'root', pivot: [x, 12, 0], cubes: [C([x - 3, 10, -3], [6, 6, 6], M(MD, {sd: [[2, 2, 2, 2, RED]]})), C([x - 1.5, 15, -1.5], [3, 12, 3], M(DK, {sd: [[1, 2, 1, 8, LT]]}))]},
            {name: name + '_2', parent: name, pivot: [x, 27, 0], cubes: [C([x - 2, 25, -2], [4, 4, 4], M(LT)), C([x + (x < 0 ? 1 : -11), 26, -1], [10, 2, 2], M(DK))]},
            {name: name + '_3', parent: name + '_2', pivot: [x + (x < 0 ? 11 : -11), 27, 0], cubes: [C([x + (x < 0 ? 10 : -12), 18, -1], [2, 8, 2], M(LT)), C([x + (x < 0 ? 10.5 : -11.5), 16.5, -0.5], [1, 1, 1], glow(RED))]}];
        SPECS.mind_factory_line = block(2004, 256, [
            root([
                C([-24, 0, -24], [48, 4, 48], M(DK, {sd: [...line(4, 2, 40, 1)], tp: [[2, 2, 44, 44, MD], [0, 22, 48, 1, BK]]})),
                C([-9, 4, -23], [3, 6, 46], M(MD, {sd: seams(46, 6, 3)})), C([6, 4, -23], [3, 6, 46], M(MD, {sd: seams(46, 6, 3)})),
                C([-20, 4, 12], [6, 26, 6], M(MD, {f: [[2, 4, 1, 18, RED]], sd: seams(6, 26, 4)})), C([14, 4, 12], [6, 26, 6], M(MD, {f: [[2, 4, 1, 18, RED]], sd: seams(6, 26, 4)})),
                C([-21, 28, 11], [42, 4, 8], M(DK, {f: [...line(6, 1, 30, 1)], sd: [[2, 1, 4, 1, RED]]})),
                C([-23, 4, -22], [8, 14, 10], M(DK, {f: [[1, 2, 6, 1, RED], [1, 6, 6, 1, LT], [1, 9, 6, 1, LT]], sd: seams(10, 14, 4), tp: [[2, 2, 4, 6, BK]]})),
                C([15, 4, -22], [8, 14, 10], M(DK, {f: [[1, 2, 6, 1, RED], [1, 6, 6, 1, LT], [1, 9, 6, 1, LT]], sd: seams(10, 14, 4), tp: [[2, 2, 4, 6, BK]]}))]),
            {name: 'belt', parent: 'root', pivot: [0, 8, 0], cubes: [C([-6, 6, -22], [12, 2, 44], M(BK, {tp: Array.from({length: 11}, (_, i) => [0, i * 4, 12, 1, LT])}))]},
            {name: 'part', parent: 'root', pivot: [0, 8, -12], cubes: [C([-4, 8, -16], [8, 5, 8], M(LT, {tp: [[2, 2, 4, 4, DK]], sd: [[2, 2, 3, 1, RED]]}))]},
            {name: 'press', parent: 'root', pivot: [0, 28, 15], cubes: [C([-2, 20, 13], [4, 8, 4], M(LT)), C([-5, 17, 10.5], [10, 3, 9], M(MD, {sd: [[1, 1, 7, 1, RED]]}))]},
            ...arm('arm_l', -15), ...arm('arm_r', 15)
        ], {length: 4, loop: 'loop', bones: {arm_l_3: {r: loopOf(4, t => [0, 0, R2(3 * sin(t))])}, arm_r_3: {r: loopOf(4, t => [0, 0, R2(3 * sin(t + 0.5))])}}},
        {length: 2.4, loop: 'loop', bones: {
            part: {p: loopOf(2.4, t => [0, 0, R2(-4 + 30 * t)])},
            press: {p: loopOf(2.4, t => [0, R2(t > 0.7 && t < 0.85 ? -4 : 0), 0])},
            arm_l: {r: loopOf(2.4, t => [0, R2(25 * sin(t)), 0])}, arm_r: {r: loopOf(2.4, t => [0, R2(-25 * sin(t + 0.2)), 0])},
            arm_l_2: {r: loopOf(2.4, t => [0, 0, R2(8 * sin(2 * t))])}, arm_r_2: {r: loopOf(2.4, t => [0, 0, R2(-8 * sin(2 * t + 0.3))])},
            arm_l_3: {r: loopOf(2.4, t => [R2(12 * sin(4 * t)), 0, 0])}, arm_r_3: {r: loopOf(2.4, t => [R2(12 * sin(4 * t + 0.4)), 0, 0])}}});

        // ---------------- the foundry: a crucible between two stacks
        SPECS.mind_foundry = block(2005, 256, [
            root([
                C([-24, 0, -24], [48, 4, 48], M(DK, {sd: [...line(4, 2, 40, 1)], tp: [[2, 2, 44, 44, MD]]})),
                C([-13, 4, -13], [26, 4, 26], M(BK, {sd: [[2, 1, 22, 1, RED]]})),
                C([-14, 8, -14], [3, 16, 28], M(MD, {sd: [...seams(28, 16, 4), [6, 6, 16, 1, RED]]})), C([11, 8, -14], [3, 16, 28], M(MD, {sd: [...seams(28, 16, 4), [6, 6, 16, 1, RED]]})),
                C([-11, 8, -14], [22, 16, 3], M(MD, {f: [...seams(22, 16, 4), [4, 6, 14, 1, RED], [10, 11, 2, 4, HOT]]})), C([-11, 8, 11], [22, 16, 3], M(MD, {k: [...seams(22, 16, 4), [4, 6, 14, 1, RED]]})),
                C([-22, 4, 14], [8, 38, 8], M(DK, {sd: seams(8, 38, 6), f: [[3, 6, 2, 24, RED]], tp: [[2, 2, 4, 4, HOT]]})),
                C([14, 4, 14], [8, 32, 8], M(DK, {sd: seams(8, 32, 6), f: [[3, 6, 2, 20, RED]], tp: [[2, 2, 4, 4, HOT]]})),
                C([-23, 42, 13], [10, 3, 10], M(MD, {tp: [[2, 2, 6, 6, HOT]]})), C([13, 36, 13], [10, 3, 10], M(MD, {tp: [[2, 2, 6, 6, HOT]]})),
                C([-14, 12, 17], [28, 4, 4], M(LT, {sd: [[2, 1, 2, 2, DK], [12, 1, 2, 2, DK], [24, 1, 2, 2, DK]]})), C([-14, 22, 16.5], [28, 3, 3], M(LT)),
                C([-22, 4, -20], [6, 10, 12], M(DK, {f: [[1, 2, 4, 1, RED]], sd: seams(12, 10, 3)})), C([16, 4, -20], [6, 10, 12], M(DK, {f: [[1, 2, 4, 1, RED]], sd: seams(12, 10, 3)})),
                C([-2, 4, -21], [4, 5, 7], M(BK, {tp: [[1, 0, 2, 7, HOT]]}))]),
            {name: 'melt', parent: 'root', pivot: [0, 18, 0], cubes: [C([-11, 17, -11], [22, 2, 22], M(HOT, {n: 0.25, edge: false, tp: [[3, 4, 5, 2, '#ffd0a0'], [12, 9, 6, 2, '#ffd0a0'], [6, 15, 4, 2, RED], [15, 3, 3, 3, RED]]}))]},
            {name: 'hoist', parent: 'root', pivot: [0, 40, 0], cubes: [C([-12, 38, -2], [24, 3, 4], M(MD, {sd: seams(24, 3, 2)})), C([-1, 30, -1], [2, 8, 2], M(LT)), C([-3, 26, -3], [6, 4, 6], M(DK, {sd: [[2, 1, 2, 1, RED]]}))]}
        ], {length: 4, loop: 'loop', bones: {melt: {p: loopOf(4, t => [0, R2(0.4 * sin(t)), 0])}}},
        {length: 4, loop: 'loop', bones: {melt: {p: loopOf(4, t => [0, R2(0.8 * sin(2 * t)), 0])}, hoist: {p: loopOf(4, t => [0, R2(-2 + 2 * sin(t)), R2(6 * sin(t + 0.25))])}}});

        // ---------------- the hangar of the heavy machines
        SPECS.mind_hangar = block(2006, 512, [
            root([
                C([-40, 0, -40], [80, 3, 80], M(DK, {sd: [...line(8, 1, 64, 1)], tp: [[4, 4, 72, 72, MD], [38, 4, 4, 72, BK], [20, 8, 1, 64, RED], [59, 8, 1, 64, RED]]})),
                C([-38, 3, -36], [5, 46, 74], M(MD, {sd: [...seams(74, 46, 8), ...line(8, 12, 58, 1), ...line(8, 30, 30, 1)]})), C([33, 3, -36], [5, 46, 74], M(MD, {sd: [...seams(74, 46, 8), ...line(8, 12, 58, 1), ...line(36, 30, 30, 1)]})),
                C([-33, 3, 33], [66, 46, 5], M(MD, {k: [...seams(66, 46, 8), ...line(8, 20, 50, 1)], f: seams(66, 46, 8)})),
                C([-33, 37, -36], [66, 12, 5], M(DK, {f: [...line(6, 3, 54, 1), [30, 6, 6, 3, RED], [32, 7, 2, 1, WHT]]})),
                C([-36, 49, -38], [72, 4, 76], M(DK, {sd: seams(76, 4, 2), tp: [[8, 8, 56, 60, MD], [35, 4, 2, 68, BK], [12, 14, 48, 1, RED], [12, 60, 48, 1, RED]], bt: [[10, 10, 52, 1, LT]]})),
                C([-22, 53, -26], [44, 6, 52], M(MD, {sd: [...seams(52, 6, 3)], tp: [[4, 6, 36, 2, BK], [4, 14, 36, 2, BK], [4, 22, 36, 2, BK], [4, 30, 36, 2, BK], [4, 38, 36, 2, BK]]})),
                C([-30, 53, 12], [6, 11, 6], M(DK, {tp: [[1, 1, 4, 4, HOT]], sd: seams(6, 11, 4)})), C([24, 53, 12], [6, 9, 6], M(DK, {tp: [[1, 1, 4, 4, HOT]], sd: seams(6, 9, 4)}))]),
            {name: 'door_l', parent: 'root', pivot: [-16, 3, -35], cubes: [C([-33, 3, -35], [33, 34, 3], M(LT, {f: [...seams(33, 34, 5), ...line(4, 8, 24, 1), ...line(10, 22, 18, 1), [32, 0, 1, 34, BK]]}))]},
            {name: 'door_r', parent: 'root', pivot: [16, 3, -35], cubes: [C([0, 3, -35], [33, 34, 3], M(LT, {f: [...seams(33, 34, 5), ...line(4, 8, 24, 1), ...line(4, 22, 18, 1), [0, 0, 1, 34, BK]]}))]},
            {name: 'crane', parent: 'root', pivot: [0, 46, 0], cubes: [C([-33, 43, -3], [66, 4, 6], M(LT, {sd: seams(66, 4, 2)})), C([-2, 30, -2], [4, 13, 4], M(DK)), C([-5, 26, -5], [10, 4, 10], M(MD, {sd: [[3, 1, 4, 1, RED]]}))]}
        ], {length: 6, loop: 'loop', bones: {crane: {p: loopOf(6, t => [0, 0, R2(8 * sin(t))])}}},
        {length: 6, loop: 'loop', bones: {crane: {p: loopOf(6, t => [0, 0, R2(22 * sin(t))])}, door_l: {p: loopOf(6, t => [R2(-14 * Math.max(0, sin(t))), 0, 0])}, door_r: {p: loopOf(6, t => [R2(14 * Math.max(0, sin(t))), 0, 0])}}});

        // ---------------- the work drone
        const rotor = (name, x, z) => ({name, parent: 'body', pivot: [x, 8.5, z], cubes: [C([x - 3, 8, z - 0.5], [6, 1, 1], M(LT, {edge: false}))]});
        SPECS.mind_drone = {res: 64, seed: 2007, noCoplanarFaces: true, separateFaces: true, bones: [
            root([]),
            {name: 'body', parent: 'root', pivot: [0, 5, 0], cubes: [
                C([-3, 3, -4], [6, 4, 8], M(DK, {f: [[1, 1, 4, 1, BK]], sd: [[1, 1, 5, 1, RED], [6, 1, 1, 1, WHT]], tp: [[1, 1, 4, 6, MD], [2, 3, 2, 1, RED]], k: [[1, 1, 4, 2, BK], [2, 2, 2, 1, RED]]})),
                C([-2, 3.5, -5.5], [4, 3, 2], M(MD, {f: [[1, 1, 2, 1, RED]]})),
                C([-7, 5, -3.5], [4, 1, 1], M(MD, {edge: false})), C([3, 5, -3.5], [4, 1, 1], M(MD, {edge: false})), C([-7, 5, 2.5], [4, 1, 1], M(MD, {edge: false})), C([3, 5, 2.5], [4, 1, 1], M(MD, {edge: false})),
                ...[[-7, -4], [5, -4], [-7, 2], [5, 2]].map(([x, z]) => C([x, 5.5, z], [2, 2, 2], M(DK, {edge: false})))]},
            rotor('rotor_1', -6, -3), rotor('rotor_2', 6, -3), rotor('rotor_3', -6, 3), rotor('rotor_4', 6, 3),
            {name: 'arm', parent: 'body', pivot: [0, 3, -1], cubes: [C([-0.5, 0, -1.5], [1, 3, 1], M(LT, {edge: false}))]},
            {name: 'finger_l', parent: 'arm', pivot: [-0.5, 0, -1], cubes: [C([-1.5, -2, -1.5], [1, 2, 1], M(MD, {edge: false}))]},
            {name: 'finger_r', parent: 'arm', pivot: [0.5, 0, -1], cubes: [C([0.5, -2, -1.5], [1, 2, 1], M(MD, {edge: false}))]}
        ], animations: (() => {
            const rotors = Object.fromEntries([1, 2, 3, 4].map(i => ['rotor_' + i, {r: {'0.000': [0, 0, 0], '1.000': [0, i % 2 ? 1440 : -1440, 0]}}]));
            return {
                'animation.mind_drone.fly': {length: 1, loop: 'loop', bones: Object.assign({}, rotors, {body: {p: loopOf(1, t => [0, R2(0.5 * sin(t)), 0]), r: loopOf(1, t => [R2(4 + 2 * sin(t)), 0, R2(2 * sin(t + 0.25))])}})},
                'animation.mind_drone.work': {length: 1, loop: 'loop', bones: Object.assign({}, rotors, {body: {r: loopOf(1, t => [R2(12 + 2 * sin(2 * t)), 0, 0])},
                    arm: {r: loopOf(1, t => [R2(-20 + 12 * sin(2 * t)), R2(10 * sin(3 * t)), 0])}, finger_l: {r: loopOf(1, t => [0, 0, R2(-15 + 15 * sin(4 * t))])}, finger_r: {r: loopOf(1, t => [0, 0, R2(15 - 15 * sin(4 * t))])}})}};
        })()};
    })();

    // The assembly line's blade frame.
    (() => {
        const metal = {c: '#363b43', n: 0.08};
        const joint = {c: '#1b1d22', n: 0.05};
        const blade = {c: '#676e79', n: 0.06};
        const bone = (name, parent, pivot, cubes) => ({name, parent, pivot, cubes});
        const arm = (side, x) => bone('arm_' + side, 'body', [x, 24, 0], [
            C([x - 1, 16, -1], [2, 8, 2], metal),
            C([x - 1.5, 15, -1.5], [3, 3, 3], joint),
            C([x - 0.5, 9, -1.75], [1, 8, 3], blade),
            C([x - 0.5, 7, -1.75], [1, 3, 1], blade)
        ]);
        const leg = (side, x) => bone('leg_' + side, 'root', [x, 14, 0], [
            C([x - 1, 3, -1], [2, 11, 2], metal),
            C([x - 1.5, 6, -1.5], [3, 3, 3], joint),
            C([x - 1.5, 0, -2.5], [3, 3, 4], joint)
        ]);
        const walk = sign => ({r: looped(0.8, STEP_TIME, t => [Math.round(sign * 28 * Math.sin(t * 2 * Math.PI)), 0, 0])});
        SPECS.mind_rattler = {
            res: 64, seed: 2010, noCoplanarFaces: true, separateFaces: true,
            bones: [
                bone('root', undefined, [0, 0, 0], []),
                bone('body', 'root', [0, 14, 0], [
                    C([-3, 12, -1.5], [6, 3, 3], joint),
                    C([-1, 15, -1], [2, 8, 2], blade),
                    C([-4, 20, -2], [8, 5, 4], {c: '#272a31', f: [[1, 2, 6, 1, '#ff2a1f']]}),
                    C([-1, 25, -1], [2, 2, 2], joint)
                ]),
                bone('head', 'body', [0, 27, 0], [
                    C([-2, 27, -2], [4, 4, 4], {c: '#272a31', f: [[0, 2, 4, 1, '#ff2a1f'], [1, 2, 1, 1, '#eaf4ff']]}),
                    C([-1.5, 26, -2.5], [3, 2, 2], joint)
                ]),
                arm('left', -5), arm('right', 5), leg('left', -2), leg('right', 2)
            ],
            animations: {
                'animation.mind_rattler.idle': {length: 2, loop: 'loop', bones: {
                    head: {r: {'0.000': [0, -4, 0], '1.000': [0, 4, 0], '2.000': [0, -4, 0]}}
                }},
                'animation.mind_rattler.walk': {length: 0.8, loop: 'loop', bones: {
                    leg_left: walk(1), leg_right: walk(-1), arm_left: walk(-0.45), arm_right: walk(0.45)
                }},
                'animation.mind_rattler.strike': {length: 0.45, bones: {
                    arm_right: {r: {'0.000': [0, 0, 0], '0.100': [35, 0, -18], '0.200': [-95, 0, 20], '0.450': [0, 0, 0]}},
                    body: {r: {'0.000': [0, 0, 0], '0.100': [0, -16, 0], '0.200': [10, 16, 0], '0.450': [0, 0, 0]}}
                }}
            }
        };
    })();

    // The ranged frames retain the joint layout of the Rattler.
    for (const [id, seed, form] of [
        ['mind_archer', 2011, 'bow'], ['mind_crossbow', 2012, 'crossbow'],
        ['mind_rifleman', 2013, 'rifle'], ['mind_automatic', 2014, 'automatic'], ['mind_gatling', 2015, 'gatling']
    ]) {
        const original = SPECS.mind_rattler;
        const dark = {c: '#20242a', n: 0.06};
        const steel = {c: '#474f58', n: 0.08};
        const light = {c: '#ff2a1f', n: 0.01, edge: false};
        const bow = form === 'bow';
        const crossbow = form === 'crossbow';
        const heavy = form === 'gatling';
        const bones = structuredClone(original.bones).map(b => {
            if (b.name.startsWith('arm_')) {
                return {...b, cubes: b.cubes.slice(0, 2).concat(C([b.pivot[0] - 1, 12, -1], [2, 5, 2], steel))};
            }
            if (b.name === 'body' && heavy) {
                return {...b, cubes: b.cubes.concat(C([-6, 21, -3], [12, 5, 6], steel), C([-4, 17, 1], [8, 9, 5], dark))};
            }
            return b;
        });
        const cubes = bow ? [
            C([3, 15, -3], [1, 9, 2], steel), C([3, 12, -4], [1, 4, 2], dark), C([3, 23, -4], [1, 4, 2], dark),
            C([3.25, 12, -4.25], [1, 15, 1], light, {inflate: -0.38})
        ] : crossbow ? [
            C([3, 14, -8], [2, 3, 8], dark), C([0, 15, -8], [8, 1, 1], steel), C([0, 15, -6], [8, 1, 1], light, {inflate: -0.25})
        ] : [
            C([3, 14, -7], [heavy ? 5 : 3, heavy ? 5 : 3, 8], dark),
            ...(heavy ? [] : [C([4, 15, form === 'rifle' ? -13 : -10], [1, 1, form === 'rifle' ? 7 : 4], steel)]),
            C([4, 17, -6], [1, 1, 2], light),
            ...(form === 'automatic' ? [C([4, 11, -5], [2, 4, 2], steel)] : [])
        ];
        bones.push({name: 'weapon', parent: 'arm_right', pivot: [5, 16, -4], cubes});
        if (heavy) {
            bones.push({name: 'barrels', parent: 'weapon', pivot: [5.5, 16.5, -7], cubes:
                [[4, 15], [6, 15], [4, 17], [6, 17]].map(([x, y]) => C([x, y, -13], [1, 1, 7], steel))});
        }
        const base = original.animations;
        const aim = {'0.000': [0, 0, 0], '0.100': [bow ? -24 : -10, 0, 0], '0.240': [0, 0, 0]};
        SPECS[id] = {...original, seed, res: 128, bones, animations: {
            ['animation.' + id + '.idle']: base['animation.mind_rattler.idle'],
            ['animation.' + id + '.walk']: base['animation.mind_rattler.walk'],
            ...(heavy ? {['animation.' + id + '.windup']: {length: 1.6, bones: {
                barrels: {r: {'0.000': [0, 0, 0], '0.400': [0, 0, -45], '0.800': [0, 0, -180],
                    '1.200': [0, 0, -500], '1.600': [0, 0, -1080]}}
            }}} : {}),
            ['animation.' + id + '.shot']: {length: 0.24, bones: {
                arm_right: {r: aim},
                ...(heavy ? {barrels: {r: {'0.000': [0, 0, 0], '0.120': [0, 0, -180], '0.240': [0, 0, -360]}}} : {})
            }}
        }};
    }

    (() => {
        const base = SPECS.mind_rattler;
        const metal = {c: '#353b44', n: 0.1};
        const edge = {c: '#636d7a', n: 0.07};
        const red = {c: '#ff2a1f', n: 0.01, edge: false};
        const bone = (name, parent, pivot, cubes) => ({name, parent, pivot, cubes});
        const bladeArm = (name, x, y, z) => bone(name, 'body', [x, y, z], [
            C([x - 1, y - 6, z - 1], [2, 7, 2], metal),
            C([x - 1.5, y - 8, z - 1.5], [3, 3, 3], metal),
            C([x - 0.5, y - 17, z - 2], [1, 10, 3], edge),
            C([x - 0.5, y - 19, z - 2], [1, 3, 1], edge)
        ]);
        const leg = (name, x) => bone(name, 'root', [x, 18, 0], [
            C([x - 1, 2, -1], [2, 16, 2], metal), C([x - 1.5, 6, -2], [3, 4, 3], edge),
            C([x - 2, 0, -3], [4, 3, 5], metal)
        ]);
        const arms = ['arm_left', 'arm_right', 'arm_lower_left', 'arm_lower_right'];
        const sweep = Object.fromEntries(arms.map((name, i) => {
            const side = i % 2 ? -1 : 1;
            return [name, {r: {'0.000': [0, 0, 0], '0.200': [-45, 0, side * 75],
                '0.500': [-15, 0, side * 68], '0.800': [0, 0, 0]}}];
        }));
        SPECS.mind_reaper = {...base, seed: 2016, res: 128, bones: [
            bone('root', undefined, [0, 0, 0], []),
            bone('body', 'root', [0, 18, 0], [
                C([-4, 16, -2], [8, 4, 4], metal), C([-2, 20, -1.5], [4, 10, 3], edge),
                C([-6, 28, -2.5], [12, 5, 5], metal), C([-3, 28.5, -2.8], [6, 1, 1], red),
                C([-4, 23, 1], [8, 9, 4], metal)
            ]),
            bone('head', 'body', [0, 33, 0], [
                C([-2.5, 33, -2], [5, 4, 4], metal), C([-2, 35, -2.25], [4, 1, 1], red)
            ]),
            bladeArm(arms[0], -7, 31, 0), bladeArm(arms[1], 7, 31, 0),
            bladeArm(arms[2], -5, 24, 3), bladeArm(arms[3], 5, 24, 3),
            leg('leg_left', -3), leg('leg_right', 3)
        ], animations: {
            'animation.mind_reaper.idle': base.animations['animation.mind_rattler.idle'],
            'animation.mind_reaper.walk': base.animations['animation.mind_rattler.walk'],
            'animation.mind_reaper.sweep': {length: 0.8, bones: {...sweep,
                body: {r: {'0.000': [0, 0, 0], '0.200': [0, -45, 0], '0.500': [0, 255, 0], '0.800': [0, 360, 0]}}
            }},
            'animation.mind_reaper.leap': {length: 0.55, bones: {
                body: {r: {'0.000': [15, 0, 0], '0.150': [37, 0, 0], '0.550': [0, 0, 0]}},
                leg_left: {r: {'0.000': [0, 0, 0], '0.150': [-42, 0, 0], '0.550': [0, 0, 0]}},
                leg_right: {r: {'0.000': [0, 0, 0], '0.150': [37, 0, 0], '0.550': [0, 0, 0]}}
            }}
        }};
    })();

    // Articulation and mounts for the combat frames.
    (() => {
        const steel = {c: '#404852', n: 0.07};
        const joint = {c: '#24282e', n: 0.05};
        const red = {c: '#ff291e', n: 0.015, edge: false};
        const bone = (name, parent, pivot, cubes = []) => ({name, parent, pivot, cubes});
        const angle = (length, frames) => ({r: Object.fromEntries(
            frames.map(([t, ...value]) => [(t * length).toFixed(3), value]))});
        const wave = (length, fn) => ({r: looped(length, STEP_TIME, t => [Math.round(fn(t)), 0, 0])});
        const sin = t => Math.sin(t * 2 * Math.PI);

        const drone = SPECS.mind_drone;
        const manipulator = drone.bones.find(b => b.name === 'arm');
        manipulator.cubes = [C([-0.5, 1.75, -1.5], [1, 2, 1], steel)];
        drone.bones.splice(drone.bones.indexOf(manipulator) + 1, 0,
            bone('wrist', 'arm', [0, 2, -1], [
                C([-0.5, 0, -1.5], [1, 2, 1], joint), C([-1, 1, -2], [2, 1, 2], steel)
            ]));
        for (const b of drone.bones.filter(b => b.name.startsWith('finger_'))) {
            b.parent = 'wrist';
        }
        const fly = drone.animations['animation.mind_drone.fly'];
        fly.bones.arm = wave(1, t => -39 + sin(t) * 5);
        fly.bones.wrist = wave(1, t => 38 - sin(t) * 6);
        const work = drone.animations['animation.mind_drone.work'];
        work.bones.wrist = {r: looped(1, STEP_TIME, t => [Math.round(24 + sin(t * 2 + 0.25) * 34),
            Math.round(12 * sin(t)), Math.round(7 * sin(t * 2))])};

        const ids = ['mind_rattler', 'mind_archer', 'mind_crossbow', 'mind_rifleman', 'mind_automatic', 'mind_gatling', 'mind_reaper'];
        for (const id of ids) SPECS[id].animations = structuredClone(SPECS[id].animations);
        for (const id of ids) {
            const spec = SPECS[id];
            const reaper = id === 'mind_reaper';
            const heavy = id === 'mind_gatling';
            const armed = !reaper && !heavy && id !== 'mind_rattler';
            spec.res = 128;
            spec.bones = structuredClone(spec.bones).filter(b => b.name !== 'weapon' || heavy);
            const phase = reaper ? 0.62 : heavy ? 1.12 : 0.82;
            const walk = spec.animations['animation.' + id + '.walk'];
            const idle = spec.animations['animation.' + id + '.idle'];
            walk.length = phase;
            walk.bones = {body: {p: looped(phase, STEP_TIME, t => [0, Math.round(5 * sin(t * 2)) / 10, 0]),
                r: looped(phase, STEP_TIME, t => [reaper ? 9 : 2, Math.round(sin(t) * 4), Math.round(sin(t) * 3)])}};
            idle.bones.body = {r: looped(2, STEP_TIME, t => [Math.round(sin(t) * 2), 0, Math.round(sin(t + 0.25) * 1.5)])};
            for (const [side, sign] of [['left', -1], ['right', 1]]) {
                const leg = spec.bones.find(b => b.name === 'leg_' + side);
                const x = heavy ? 3.4 * sign : leg.pivot[0];
                const knee = reaper ? 9 : 7;
                const hip = leg.pivot[1];
                const w = heavy ? 4 : 2;
                leg.pivot[0] = x;
                leg.cubes = [C([x - w / 2, knee, -w / 2], [w, hip - knee, w], steel)];
                const shin = 'shin_' + side;
                spec.bones.push(bone(shin, leg.name, [x, knee, 0], [
                    C([x - w / 2, 2, -w / 2], [w, knee - 2, w], steel),
                    C([x - (w + 1) / 2, knee - 1, -w / 2 - 0.6], [w + 1, 3, w + 1], joint),
                    C([x - (w + 1) / 2, 0, -w / 2 - 1.5], [w + 1, 2, w + 2], joint)]));
                const shifted = t => t + (sign < 0 ? 0.5 : 0);
                walk.bones[leg.name] = wave(phase, t => (heavy ? 20 : reaper ? 35 : 27) * sin(shifted(t)));
                walk.bones[shin] = wave(phase, t => Math.max(0, sin(shifted(t) - 0.16)) * (heavy ? 28 : 50));

                const upper = spec.bones.find(b => b.name === 'arm_' + side);
                const elbow = 'elbow_' + side;
                if (armed) {
                    const grip = id === 'mind_archer' ? side === 'left' : side === 'right';
                    const handX = id === 'mind_archer' ? -2.6 + (grip ? 0 : 2) : grip ? 1.9 : 0.2;
                    const handZ = id === 'mind_archer' ? (grip ? -8 : -4.5) : grip ? -4.5 : -8;
                    const armX = upper.pivot[0];
                    const elbowY = 19.5;
                    // Forearms face forward in the rest pose, with separate fists at the grip and support point.
                    upper.cubes = [C([armX - 1, elbowY, -1], [2, 5, 2], steel)];
                    spec.bones.push(bone(elbow, upper.name, [armX, elbowY, 0], [
                        C([armX - 1, elbowY - 1, handZ + 1], [2, 2, Math.round(-handZ)], steel),
                        C([Math.min(handX, armX) - 0.5, elbowY - 0.8, handZ], [Math.max(2, Math.round(Math.abs(armX - handX))), 2, 2], joint),
                        C([handX - 1, elbowY - 0.9, handZ - 1], [2, 2, 2], steel)
                    ]));
                    if (grip) {
                        spec.bones.push(bone('held_weapon', elbow, [handX, elbowY, handZ]));
                    }
                    walk.bones[upper.name] = wave(phase, t => sin(shifted(t)) * 3);
                    walk.bones[elbow] = wave(phase, t => -sin(shifted(t)) * 4);
                } else {
                    const xArm = reaper ? 7 * sign : heavy ? 7 * sign : upper.pivot[0];
                    upper.pivot[0] = xArm;
                    const y = upper.pivot[1] - (reaper ? 7 : 6);
                    const wArm = heavy ? 4 : 2;
                    upper.cubes = [C([xArm - wArm / 2, y, -wArm / 2], [wArm, upper.pivot[1] - y, wArm], steel)];
                    const blade = !heavy ? [C([xArm - 0.5, y - (reaper ? 13 : 10), -2], [1, reaper ? 10 : 7, 3], steel)] : [];
                    spec.bones.push(bone(elbow, upper.name, [xArm, y, 0], [
                        C([xArm - wArm / 2, y - 7, -wArm / 2], [wArm, 7, wArm], joint), ...blade
                    ]));
                    walk.bones[upper.name] = wave(phase, t => -sin(shifted(t)) * (heavy ? 9 : 25));
                    walk.bones[elbow] = wave(phase, t => -Math.max(0, sin(shifted(t))) * 24);
                }
            }
            const prefix = 'animation.' + id + '.';
            if (armed) {
                const bow = id === 'mind_archer';
                const crossbow = id === 'mind_crossbow';
                const shot = spec.animations[prefix + 'shot'];
                shot.bones = {
                    body: angle(0.24, [[0, 0, 0, 0], [0.23, -5, 0, 1], [1, 0, 0, 0]]),
                    elbow_right: angle(0.24, [[0, 0, 0, 0], [0.23, -12, -2, 0], [1, 0, 0, 0]]),
                    elbow_left: angle(0.24, [[0, 0, 0, 0], [0.23, -9, 2, 0], [1, 0, 0, 0]])
                };
                const length = bow ? 0.9 : crossbow ? 1.2 : 0.8;
                spec.animations[prefix + (bow || crossbow ? 'windup' : 'reload')] = {length, bones: {
                    arm_left: angle(length, [[0, 0, 0, 0], [0.35, bow ? -10 : 19, 3, -5], [1, 0, 0, 0]]),
                    elbow_left: angle(length, [[0, 0, 0, 0], [0.35, -30, -16, 7], [0.75, bow ? -7 : -15, 14, -4], [1, 0, 0, 0]]),
                    arm_right: angle(length, [[0, 0, 0, 0], [0.4, bow ? -15 : 12, -9, 4], [1, 0, 0, 0]]),
                    elbow_right: angle(length, [[0, 0, 0, 0], [0.4, bow ? -44 : -13, bow ? 28 : 9, 0], [1, 0, 0, 0]])
                }};
            } else if (heavy) {
                const body = spec.bones.find(b => b.name === 'body');
                body.cubes.push(C([-7, 20, -4], [14, 8, 7], steel), C([-6, 14, 1], [12, 14, 6], joint),
                    C([-5, 24, -4.5], [10, 1, 1], red), C([-4, 15, -3], [8, 6, 5], steel));
                for (const [x, side] of [[-9, 'left'], [4, 'right']]) {
                    spec.bones.find(b => b.name === 'arm_' + side).cubes.push(C([x, 22, -3], [5, 6, 6], steel));
                }
                const weapon = spec.bones.find(b => b.name === 'weapon');
                weapon.parent = 'elbow_right';
                for (const b of [weapon, spec.bones.find(b => b.name === 'barrels')]) {
                    b.pivot[0] += 1.5;
                    for (const c of b.cubes) c.o[0] += 1.5;
                }
                spec.bones.push(bone('sword', 'elbow_left', [-7, 14, -2], [
                    C([-8, 12, -3], [2, 4, 2], joint), C([-9, 11, -3], [4, 1, 2], steel),
                    C([-7.5, 1.5, -2.5], [1, 10, 1], red), C([-7.5, 0, -2.5], [1, 2, 1], red, {inflate: -0.15})
                ]));
                spec.animations[prefix + 'sword'] = {length: 1.05, bones: {
                    arm_left: angle(1.05, [[0, 0, 0, 0], [0.28, -105, 18, 55], [0.42, -48, -70, -29], [1, 0, 0, 0]]),
                    elbow_left: angle(1.05, [[0, 0, 0, 0], [0.28, -66, 5, 0], [0.42, -12, 0, 0], [1, 0, 0, 0]]),
                    body: angle(1.05, [[0, 0, 0, 0], [0.28, -5, 25, -4], [0.45, 12, -27, 4], [1, 0, 0, 0]])
                }};
            } else if (reaper) {
                for (const [side, sign] of [['left', -1], ['right', 1]]) {
                    const lower = spec.bones.find(b => b.name === 'arm_lower_' + side);
                    const x = 11.5 * sign;
                    lower.pivot = [x, 24, 1.5];
                    lower.cubes = [C([x - 1, 17, 0.5], [2, 7, 2], steel), C([Math.min(x, 3 * sign), 23, 1], [9, 2, 2], joint)];
                    spec.bones.push(bone('elbow_lower_' + side, lower.name, [x, 17, 1.5], [
                        C([x - 1, 10, 0.5], [2, 7, 2], joint), C([x - 0.5, 4, -0.5], [1, 12, 3], steel)
                    ]));
                    idle.bones[lower.name] = {r: looped(2, STEP_TIME, t => [Math.round(sin(t) * 5), 0, sign * Math.round(sin(t) * 4)])};
                    idle.bones['elbow_lower_' + side] = {r: {'0.000': [-17, 0, 0]}};
                    walk.bones[lower.name] = {r: looped(phase, STEP_TIME,
                        t => [Math.round(sin(t + (sign < 0 ? 0.5 : 0)) * 19), 0, 0])};
                    walk.bones['elbow_lower_' + side] = wave(phase, t => -18 - 15 * sin(t + (sign < 0 ? 0.5 : 0)));
                }
                for (const [name, length, preload, impact] of [
                    ['sweep', 0.9, [-32, -18, 60], [-45, 20, 75]],
                    ['cleave', 1.02, [-140, 0, 31], [-45, 0, 12]],
                    ['thrust', 0.70, [-52, -13, 35], [-100, 2, 4]],
                    ['dash', 0.55, [37, 0, 25], [-65, 0, 10]]
                ]) {
                    const bones = {};
                    for (const side of ['left', 'right']) {
                        const sign = side === 'left' ? -1 : 1;
                        for (const part of ['', 'lower_']) {
                            bones['arm_' + part + side] = angle(length, [[0, 0, 0, 0],
                                [0.27, preload[0], preload[1] * sign, preload[2] * sign],
                                [0.43, impact[0], impact[1] * sign, impact[2] * sign], [1, 0, 0, 0]]);
                            bones['elbow_' + part + side] = angle(length, [[0, 0, 0, 0], [0.27, -72, 0, 0], [0.43, -8, 0, 0], [1, 0, 0, 0]]);
                        }
                        bones['shin_' + side] = angle(length, [[0, 0, 0, 0], [0.25, 39, 0, 0], [0.56, 18, 0, 0], [1, 0, 0, 0]]);
                    }
                    bones.body = name === 'sweep'
                        ? angle(length, [[0, 0, 0, 0], [0.27, 3, -50, 0], [0.57, 8, 250, 0], [1, 0, 360, 0]])
                        : angle(length, [[0, 0, 0, 0], [0.27, -13, -10, 0], [0.43, 27, 8, 0], [1, 0, 0, 0]]);
                    spec.animations[prefix + name] = {length, bones};
                }
                Object.assign(spec.animations[prefix + 'leap'].bones, {
                    shin_left: angle(0.55, [[0, 34, 0, 0], [0.5, 66, 0, 0], [1, 0, 0, 0]]),
                    shin_right: angle(0.55, [[0, 34, 0, 0], [0.5, 58, 0, 0], [1, 0, 0, 0]])
                });
            } else {
                spec.animations[prefix + 'strike'].bones.elbow_right =
                    angle(0.45, [[0, 0, 0, 0], [0.22, -81, 0, 0], [0.48, -14, 0, 0], [1, 0, 0, 0]]);
            }
        }
    })();

    // Black ceramic and red accents from the two Machine Mind concept sheets.
    (() => {
        const black = {c:'#19181e', n:0.09};
        const steel = {c:'#353039', n:0.10};
        const red = {c:'#861623', n:0.08};
        const hot = {c:'#ff2e35', n:0.01, edge:false};
        const core = {c:'#ff9380', n:0.01, edge:false};
        const c = C;
        const phase = t => Math.sin(t * Math.PI * 2);
        const motion = (length, fn) => ({r: looped(length, STEP_TIME, fn)});

        for (const id of ['mind_rattler','mind_archer','mind_crossbow','mind_rifleman','mind_automatic','mind_gatling','mind_reaper']) {
            const idle = SPECS[id].animations['animation.' + id + '.idle'];
            const length = 3.2;
            idle.length = length;
            idle.bones.body = {r: looped(length, STEP_TIME, t => [1.4 * phase(t), 1.2 * phase(t - 0.15), 0.8 * phase(t + 0.25)]),
                p: looped(length, STEP_TIME, t => [0, 0.22 * phase(t), 0])};
            idle.bones.head = motion(length, t => [1.7 * phase(t - 0.13), 5 * phase(t - 0.19), -1.1 * phase(t)]);
            for (const side of ['left','right']) {
                const delay = side === 'left' ? 0.08 : 0.22;
                idle.bones['elbow_' + side] = motion(length, t => [2.8 * phase(t - delay), 0, 0]);
                idle.bones['shin_' + side] = motion(length, t => [1.8 * phase(t - delay), 0, 0]);
            }
        }
        const drone = SPECS.mind_drone.animations['animation.mind_drone.fly'];
        drone.bones.body = {r:looped(1,STEP_TIME,t=>[2+1.2*phase(t),0,1.4*phase(t+0.25)]),
            p:looped(1,STEP_TIME,t=>[0,0.32*phase(t),0])};
        drone.bones.arm = motion(1,t=>[-39+3.5*phase(t),0,0]);
        drone.bones.wrist = motion(1,t=>[38-4.5*phase(t),0,0]);

        // Stepped cutting edges keep the point and the hot bevel readable in box UV.
        const ceramic = {c:'#292631', n:.08, all:[[1,1,1,1,'#635a66'],[-2,-2,1,1,'#17151d']]};
        const iron = {c:'#443e4a', n:.095, sd:[[1,1,3,1,'#635966'],[1,-2,4,1,'#25222b']]};
        const rubber = {c:'#18171d', n:.07, sd:[[0,1,8,1,'#34303a'],[0,3,8,1,'#302c35']]};
        const enamel = {c:'#9d1828', n:.07, all:[[0,0,3,1,'#db4047'],[-2,-1,2,1,'#5f1625']]};
        const flux = {c:'#ff343d', n:.025, edge:false};
        const edge = {c:'#ffada0', n:.015, edge:false};
        const brass = {c:'#ad6133', n:.09};
        const box = (x,y,z,w,h,d,paint,tilt=0) => C([x-w/2,y,z-d/2],[w,h,d],paint,
            tilt ? {rot:[0,0,tilt], pivot:[x,y+h/2,z]} : {});
        const blade = (x,y,z,dir,long) => {
            const pieces = [box(x,y-1,z,4,2,3,iron),box(x,y-4,z,3,4,2,enamel)];
            for (let i=0;i<4;i++) {
                const w = 4-i, h = i===3 ? 3 : long;
                const bx = x+dir*i*.75, by = y-3-i*long-h;
                pieces.push(box(bx,by,z,w,h,2,i===3?flux:ceramic),
                    box(bx+dir*(w-.65)/2,by-.24,z-.48,1,h,2,i===3?edge:flux));
            }
            return pieces;
        };
        for (const id of ['mind_reaper','mind_gatling']) {
            const spec = SPECS[id], heavy = id === 'mind_gatling';
            spec.animations = JSON.parse(JSON.stringify(spec.animations));
            spec.res = 256;
            spec.visibleBox = heavy ? [4,4,1.5] : [5,5,1.6];
            const at = name => spec.bones.find(b => b.name === name);
            const add = (name,parent,pivot,cubes) => spec.bones.push({name,parent,pivot,cubes});
            const anim = name => spec.animations['animation.'+id+'.'+name];
            const B = box;
            const y = heavy ? 27 : 33;
            at('body').cubes = heavy ? [
                B(0,12,0,9,6,7,rubber),B(0,17,0,14,7,9,ceramic),B(0,21,0,17,7,9,iron),
                B(0,18,-4.6,7,9,3,rubber),B(0,26,-5,8,2,3,ceramic),
                ...[19,21.6,24.2].map(h=>B(0,h,-6.1,5,1,1,flux)),
                B(0,12,-4,5,5,3,enamel),B(0,18,5,13,10,4,rubber)
            ] : [
                B(0,16,0,7,4,5,ceramic),B(0,20,0,3,9,3,rubber),
                ...[20,22.5,25].map(h=>B(0,h,0,4,1,4,iron)),
                B(0,26,0,10,6,5,ceramic),B(0,25,-3,3,6,2,enamel),
                B(0,26.5,-4.1,2,3,1,ceramic),B(0,31,0,3,3,3,iron),B(0,25,3,8,7,3,rubber)
            ];
            at('head').cubes = [B(0,y,0,5,5,5,ceramic),B(0,y+3,-1,5,2,4,iron),
                B(0,y+2,-2.72,5,1,1,flux),B(0,y+1,-2.65,2,1,1,enamel)];
            for (const [side,s] of [['left',-1],['right',1]]) {
                if (!heavy || s===1) at('head').cubes.push(B(s*2.55,y+3,1,1,heavy?5:6,1,iron),
                    B(s*2.55,y+6,1,1,1,1,enamel));
                at('body').cubes.push(B(s*(heavy?5.4:3.6),heavy?21:26,heavy?-4.7:-2.8,
                    heavy?4:3,heavy?7:6,3,ceramic,s*12), B(s*(heavy?5.8:4),heavy?22:29,heavy?-6:-4,
                    2,heavy?4:2,1,enamel,s*12));
                const leg=at('leg_'+side), shin=at('shin_'+side);
                const x=s*(heavy?5.1:3.8), k=shin.pivot[1], w=heavy?5:3;
                leg.pivot[0]=shin.pivot[0]=x;
                leg.cubes=[B(x,k,0,w,leg.pivot[1]-k,w,rubber),B(x,k+1,-1,w,5,w,ceramic,s*10),
                    B(x,k+3,-w/2-1,w,1,1,enamel,s*10)];
                shin.cubes=[B(x,2,0,w-1,k-1,w,iron),B(x,k-1,-w/2,w+1,3,3,ceramic),
                    B(x,2,-w/2,w-1,k-3,2,ceramic),B(x+s*(w/2-1),2,-w/2-1,1,k-3,1,enamel)];
                for (const toe of [-1,1]) shin.cubes.push(B(x+toe*w*.26,0,-1.7,heavy?3:1,3,heavy?8:5,ceramic));
                const arm=at('arm_'+side), elbow=at('elbow_'+side);
                const ax=s*(heavy?10:6.4), ay=arm.pivot[1], ey=elbow.pivot[1];
                arm.pivot[0]=elbow.pivot[0]=ax;
                arm.cubes=[B(ax,ey,0,heavy?5:3,ay-ey+1,heavy?5:3,rubber),
                    B(ax+s*.6,ay-2,0,heavy?8:5,heavy?7:4,heavy?8:5,ceramic,s*16),
                    B(ax+s*.9,ay+(heavy?3:1),0,heavy?8:5,2,heavy?8:5,enamel,s*16),
                    B(ax,ey+.5,-1.7,heavy?4:2,3,2,iron)];
                elbow.cubes=[B(ax,ey-5,0,heavy?5:3,6,heavy?5:3,iron),
                    B(ax,ey-5,-2,heavy?6:3,4,3,ceramic),B(ax,ey-7,0,heavy?4:2,3,3,rubber)];
                anim('idle').bones[leg.name]=motion(3.2,t=>[2*phase(t),0,-s*(heavy?8:14)]);
                if (heavy) {
                    at('body').cubes.push(B(s*5,23,4.6,4,8,4,ceramic),B(s*5,29,4.8,3,2,3,iron));
                    continue;
                }
                const lower=at('arm_lower_'+side), wrist=at('elbow_lower_'+side);
                const bx=s*8.4;
                lower.pivot=[s*4.2,25,2]; wrist.pivot=[bx,20,1.5];
                lower.cubes=[B(s*6.4,21.3,2,3,7,3,iron,-s*39),B(bx,19.3,1.5,3,3,4,enamel)];
                wrist.cubes=[B(bx,14,1.5,3,7,3,ceramic),B(bx,14,-.2,2,4,1,enamel)];
                for (const [tag,parent,px,py,z] of [['dorsal',elbow.name,ax,ey-6,-.7],['ventral',wrist.name,bx,14,1]]) {
                    const name=tag+'_blade_'+side;
                    add(name,parent,[px,py,z],blade(px,py,z,s,tag==='dorsal'?4:3));
                    anim('idle').bones[name]=motion(3.2,t=>[3*phase(t),0,s*(12+4*phase(t+.2))]);
                }
                anim('idle').bones[arm.name]=motion(3.2,t=>[-13+3*phase(t),0,-s*(96+3*phase(t))]);
                anim('idle').bones[elbow.name]=motion(3.2,t=>[-20,0,s*(45+4*phase(t))]);
                anim('idle').bones[lower.name]=motion(3.2,t=>[-12,0,-s*(17+3*phase(t+.2))]);
            }
            if (!heavy) continue;
            const gun=at('weapon'), rotor=at('barrels'), sword=at('sword');
            gun.pivot=[10,16,-3]; rotor.pivot=[10,16,-7]; sword.pivot=[-10,13,0];
            gun.cubes=[B(10,12,-3,8,8,8,ceramic),B(10,13,-7,7,6,3,iron),B(10,19,-3,5,2,5,enamel)];
            rotor.cubes=[B(10,13,-9,6,6,3,rubber),B(10,14,-15,4,4,3,iron)];
            for(let i=0;i<6;i++) {
                const a=i*Math.PI/3, x=10+2.25*Math.cos(a), y=16+2.25*Math.sin(a);
                rotor.cubes.push(B(x,y-1,-14,2,2,11,iron),B(x,y-1,-19,2,2,2,ceramic),
                    B(x,y-.5,-20,1,1,1,flux));
            }
            const belt=[];
            for(let i=0;i<8;i++) {
                const t=i/7;
                belt.push(B(7-2.6*Math.sin(t*Math.PI),14+t*6.5-2.5*Math.sin(t*Math.PI),-3+6*t,
                    2,1,2,brass,25-45*t));
            }
            add('feed_belt',gun.name,[7,14,-3],belt);
            sword.cubes=[B(-10,10,0,2,5,2,rubber),B(-10,10,0,6,2,3,iron),
                B(-10,1,0,3,10,2,flux),B(-10.8,1,-.8,1,9,1,edge),
                B(-10.5,-3.5,0,2,5,2,flux),B(-11,-3.6,-.8,1,5,1,edge),
                B(-11,-6,0,1,3,1,edge)];
            for (const cube of sword.cubes) {cube.rot=[-13,0,47]; cube.pivot=sword.pivot;}
            const beltBone=at('feed_belt');
            spec.bones=spec.bones.filter(b=>![gun,rotor,beltBone].includes(b)).concat(gun,rotor,beltBone);
            add('cannon_muzzle_gatling','barrels',[10,16,-20.5],[]);
            const shot=anim('shot');
            shot.length=.25;
            shot.bones.weapon={p:{0:[0,0,0],'.05':[0,0,2.1],'.25':[0,0,0]}};
            shot.bones.feed_belt={r:{0:[0,0,0],'.05':[16,0,8],'.15':[-9,0,-5],'.25':[0,0,0]}};
            anim('windup').bones.body={r:{0:[0,0,0],'.35':[5,-7,3],1.6:[5,-7,3]}};
            anim('sword').bones.sword={r:{0:[0,0,0],'.25':[-24,14,-24],'.4':[27,-34,18],1.05:[0,0,0]}};
            anim('sword').bones.leg_left={r:{0:[0,0,0],'.25':[-14,0,-8],'.4':[9,0,5],1.05:[0,0,0]}};
        }
    })();

    (() => {
        const animations = SPECS.mind_reaper.animations;
        const prefix = 'animation.mind_reaper.';
        for (const obsolete of ['leap','dash','cleave','thrust']) delete animations[prefix+obsolete];
        // Author in server ticks so visual contacts match MindReaperEntity.
        function track(ticks, poses, channel='r') {
            return {[channel]:Object.fromEntries(ticks.map((tick,i)=>[tick/20,poses[i]]))};
        }
        function clip(name, ticks, bones) {
            animations[prefix+name]={length:ticks/20,loop:'once',bones};
            return bones;
        }
        const neutral=[0,0,0];
        const sweep=clip('sweep',22,{
            root:track([0,4,7,10,13,16,22],[[0,0,0],[0,-38,0],[0,35,0],[0,143,0],[0,255,0],[0,346,0],[0,360,0]]),
            body:track([0,4,7,15,22],[neutral,[-13,-14,9],[8,18,-7],[12,9,-3],neutral])
        });
        const flurry=clip('flurry',45,{
            body:track([0,3,6,12,16,22,26,32,36,45],[neutral,[-7,-17,-5],[10,21,7],[-4,17,5],
                [9,-23,-7],[-8,-18,-6],[14,25,7],[-6,20,5],[17,-26,-8],neutral])
        });
        const cross=clip('cross_strike',21,{
            body:track([0,6,9,12,21],[neutral,[-16,0,0],[19,0,0],[15,0,0],neutral]),
            head:track([0,6,9,21],[neutral,[12,0,0],[-14,0,0],neutral])
        });
        const ready=clip('charge_ready',8,{
            body:track([0,3,8],[neutral,[-9,0,0],[28,0,0]]),
            head:track([0,8],[neutral,[-19,0,0]])
        });
        const run=clip('charge_run',20,{
            body:track([0,5,10,15,20],[[28,0,0],[23,0,3],[28,0,0],[23,0,-3],[28,0,0]]),
            head:track([0,20],[[-19,0,0],[-19,0,0]])
        });
        const finish=clip('charge_stab',13,{
            body:track([0,3,5,13],[[28,0,0],[36,0,0],[30,0,0],neutral]),
            head:track([0,3,13],[[-19,0,0],[-28,0,0],neutral])
        });
        for (const [side,s] of [['left',-1],['right',1]]) {
            const leg='leg_'+side, shin='shin_'+side;
            ready[leg]=track([0,8],[neutral,[-38+s*16,0,-s*10]]);
            ready[shin]=track([0,8],[neutral,[55-s*12,0,0]]);
            run[leg]={r:looped(1,STEP_TIME,t=>[-10+s*53*Math.sin(t*4*Math.PI),0,-s*8])};
            run[shin]={r:looped(1,STEP_TIME,t=>[35-s*30*Math.sin(t*4*Math.PI-.8),0,0])};
            finish[leg]=track([0,3,7,13],[[-10,0,-s*8],[-26+s*29,0,-s*12],[-19+s*20,0,-s*10],neutral]);
            finish[shin]=track([0,3,13],[[35,0,0],[40-s*17,0,0],neutral]);
            sweep[leg]=track([0,4,7,16,22],[neutral,[-24,s*10,-s*20],[-9,s*16,-s*22],[-16,-s*10,-s*13],neutral]);
            cross[leg]=track([0,6,9,21],[neutral,[-24+s*8,0,-s*13],[-10-s*15,0,-s*16],neutral]);
            for (const upper of [true,false]) {
                const tier=upper?'':'lower_';
                const joints=['arm_'+tier+side,'elbow_'+tier+side,(upper?'dorsal':'ventral')+'_blade_'+side];
                // Yaw and roll are specified on one side and mirrored across the spine.
                function pose(target,ticks,poses) {
                    joints.forEach((joint,i)=>{
                        target[joint]=track(ticks,poses.map(p=>[p[i][0],s*p[i][1],s*p[i][2]]));
                    });
                }
                const guard=upper?[[-15,0,-88],[-22,0,44],[0,0,10]]:[[-15,0,-22],[-12,0,4],[0,0,12]];
                const coiled=upper?[[-20,-14,-48],[-80,24,33],[16,-15,12]]:[[-10,18,-38],[-44,-32,-14],[8,14,-20]];
                const extended=[[upper?-17:14,upper?-8:12,upper?-97:-78],[2,3,upper?-4:-8],[0,0,0]];
                pose(sweep,[0,4,7,15,19,22],[guard,coiled,extended,extended,coiled,guard]);
                // Opposite corners answer each other: upper left, lower right, upper right, lower left.
                const hit=upper?(s<0?6:26):(s>0?16:36);
                const raised=upper?[[-124,-24,-55],[-51,-18,25],[-15,10,15]]:[[24,55,-68],[-42,12,-34],[5,15,-8]];
                const slash=upper?[[-54,45,-22],[-15,24,15],[12,15,4]]:[[-72,-49,-12],[-12,-22,12],[4,-10,8]];
                pose(flurry,[0,hit-5,hit-2,hit,hit+2,hit+7,45],[guard,guard,raised,slash,slash,guard,guard]);
                // Upper points drive straight forward while the low edges cross below them.
                const loaded=upper?[[25,-12,-37],[-119,12,27],[10,0,2]]:[[5,32,-90],[-22,23,-8],[0,18,-4]];
                const contact=upper?[[-103,4,-9],[-9,-4,6],[3,0,1]]:[[-74,-46,-23],[-25,-20,12],[-4,-16,9]];
                pose(cross,[0,6,9,12,21],[guard,loaded,contact,contact,guard]);
                const sweptBack=upper?[[64,8,-24],[-6,2,9],[3,0,2]]:[[48,20,-32],[5,3,8],[6,0,2]];
                const rearLift=sweptBack.map(([x,y,z])=>[x+4,y,z-2]);
                pose(ready,[0,3,8],[guard,coiled,sweptBack]);
                pose(run,[0,5,10,15,20],[sweptBack,rearLift,sweptBack,rearLift,sweptBack]);
                const stab=[[upper?-122:-108,upper?6:-9,upper?-10:-21],[-5,0,6],[1,0,2]];
                pose(finish,[0,1,3,5,13],[sweptBack,sweptBack,stab,stab,guard]);
            }
        }
    })();

    // Strider: a low pilotless hull and two mechanically digitigrade legs.
    (() => {
        const hull = {c:'#1c1b22',n:0.11}, panel = {c:'#3f3a44',n:0.10}, red = {c:'#83212a',n:0.09};
        const lamp = {c:'#ff2927',n:0.01,edge:false}, bone = (name,parent,pivot,cubes=[])=>({name,parent,pivot,cubes});
        const bones = [
            bone('root',undefined,[0,0,0]),
            bone('hull','root',[0,25,0],[
                C([-8,24,-5],[16,7,11],hull),C([-7,28,-7],[14,5,8],panel),
                C([-5,31,-3],[10,4,8],hull),C([-5,27,-7.4],[10,2,1],red),
                C([-4,28,-7.9],[8,1,1],lamp),C([-8,25,4.5],[16,6,3],red),
                C([-4,23,-3],[8,3,8],panel),C([-3,33,2],[6,2,5],panel)
            ])
        ];
        const walk = {hull:{p:looped(0.66,STEP_TIME,t=>[0,0.45*Math.cos(t*4*Math.PI),0])}};
        const idle = {hull:{r:looped(2.6,STEP_TIME,t=>[1.1*Math.sin(t*2*Math.PI),0,0.8*Math.sin(t*2*Math.PI+0.25)])}};
        const shot = {};
        for (const [side,sign] of [['left',-1],['right',1]]) {
            const x=6*sign, gx=11*sign;
            const hip='hip_'+side,knee='knee_'+side,hock='hock_'+side,foot='foot_'+side,gun='gun_'+side;
            bones.push(bone(hip,'root',[x,25,0],[
                C([x-2.5,19,-1.5],[5,7,5],hull),C([x-2,17,2],[4,7,4],panel),C([x-1,20,-2],[2,4,1],red)
            ]),bone(knee,hip,[x,17,4],[
                C([x-2.5,13,2],[5,5,5],hull),C([x-1.5,8,3],[3,9,3],panel),
                C([x-1.5,13,5.5],[3,4,2],red)
            ]),bone(hock,knee,[x,8,5],[
                C([x-1.5,2,1],[3,6,4],panel),C([x-1,4,0.25],[2,5,1],red)
            ]),bone(foot,hock,[x,2,1],[
                C([x-2.5,0,-3],[5,3,7],hull),C([x-2,1,-4],[4,1,2],panel)
            ]),bone(gun,'hull',[gx,29,-2],[
                C([gx-2,26,-8],[4,6,12],hull),C([gx-2.5,28,-9],[5,3,6],panel),
                C([gx-1,28,-17],[2,2,10],hull),C([gx-1.5,27.5,-18],[3,3,3],panel),
                C([gx-0.5,29,-18.1],[1,1,1],lamp)
            ]),bone('cannon_muzzle_'+side,gun,[gx,29,-18]));
            const wave=(amplitude,shift,base=0)=>({r:looped(0.66,STEP_TIME,t=>[base+amplitude*Math.sin(t*2*Math.PI+shift+(sign<0?Math.PI:0)),0,0])});
            walk[hip]=wave(25,0); walk[knee]=wave(-29,-0.65,8); walk[hock]=wave(24,-1.1,-8); walk[foot]=wave(-13,-1.3);
            shot[gun]={p:{'0.000':[0,0,0],'0.050':[0,0,1.1],'0.190':[0,0,0]}};
        }
        SPECS.mind_strider={seed:2031,res:256,bones,noCoplanarFaces:true,separateFaces:true,animations:{
            'animation.mind_strider.idle':{length:2.6,loop:'loop',bones:idle},
            'animation.mind_strider.walk':{length:0.66,loop:'loop',bones:walk},
            'animation.mind_strider.shot':{length:0.19,bones:shot},
            'animation.mind_strider.reload':{length:0.7,bones:{
                gun_left:{r:{'0.000':[0,0,0],'0.250':[0,0,-7],'0.700':[0,0,0]}},
                gun_right:{r:{'0.000':[0,0,0],'0.250':[0,0,7],'0.700':[0,0,0]}}
            }}
        }};
    })();

    // Siege crab: low segmented carapace, a raised mortar socket and six folding outriggers.
    (() => {
        const id='mind_siege_crab';
        const bolt='#736273', seam='#1d161f';
        const plate={c:'#39333e',n:.105,all:[[1,1,2,1,bolt],[-2,1,1,1,bolt],[1,-2,2,1,seam]],
            tp:[[1,1,2,1,bolt],[-3,-2,2,1,bolt],[3,2,1,3,'#514451']]};
        const iron={c:'#24212a',n:.10,sd:[[1,1,4,1,'#514651'],[1,-2,5,1,seam]]};
        const joint={c:'#17161d',n:.09,all:[[0,2,32,1,'#302c36'],[0,5,32,1,'#302c36']]};
        const wine={c:'#681722',n:.11,all:[[0,0,4,1,'#ac3443'],[1,1,1,1,bolt],[-2,-2,1,1,seam]]};
        const red={c:'#ab1b2a',n:.075,all:[[0,0,5,1,'#dc3945'],[-3,-2,2,1,'#61141f']]};
        const hot={c:'#ff302c',n:.018,edge:false}, ember={c:'#ff982f',n:.025,edge:false};
        const bore={c:'#0d0c11',n:.035,edge:false};
        const bones=[], animations={};
        const add=(name,parent,pivot,cubes=[])=>{bones.push({name,parent,pivot,cubes});return cubes;};
        const box=(x,y,z,w,h,d,mat,opts)=>C([x-w/2,y-h/2,z-d/2],[w,h,d],mat,opts);
        // A fitted plate on a link. End points stay in chassis coordinates so every hinge shares a centre.
        function link(a,b,w,d,mat,from=0,to=1,offset=[0,0,0]) {
            const delta=b.map((v,i)=>v-a[i]),length=Math.hypot(...delta);
            const mid=a.map((v,i)=>v+delta[i]*(from+to)/2+offset[i]);
            const sign=delta[1]<0?-1:1, deg=180/Math.PI;
            const rot=[Math.asin(sign*delta[2]/length)*deg,0,Math.atan2(sign*delta[0],sign*delta[1])*deg];
            return box(...mid,w,Math.max(1,Math.round(length*(to-from))),d,mat,{rot,pivot:mid});
        }
        const cycle=(len,fn)=>({r:looped(len,STEP_TIME,fn)});
        const keys=(times,values,ch='r')=>({[ch]:Object.fromEntries(times.map((t,i)=>[t,values[i]]))});
        const clip=(name,length,bones,loop='once')=>{animations['animation.'+id+'.'+name]={length,bones,loop};};
        const zero=[0,0,0];
        add('root',undefined,zero);
        const hull=add('hull','root',[0,24,0],[
            box(0,21,0,30,8,32,joint),box(0,26,0,43,9,37,iron),
            box(0,31,0,37,6,38,plate),box(0,35,2,27,4,29,iron),
            box(0,23,-19,20,7,6,joint),box(0,28,-20,17,6,5,plate),
            box(0,23,20,24,7,5,joint)
        ]);
        for(const s of [-1,1]){
            // Separate cheeks, overlapping flank armour, recessed hot slots and rear heat exchangers.
            hull.push(box(s*12,29,-18,9,7,9,iron),box(s*12,30,-23,6,3,2,red),
                box(s*12,30,-24.1,3,2,1,hot),box(s*11,35,-13,9,3,9,wine),
                box(s*16,33,-8,7,4,12,plate),box(s*19,26,18,8,9,9,wine),
                box(s*11,34,15,9,3,10,iron));
            for(const z of [-12,0,12]) hull.push(box(s*20,28,z,7,8,10,plate),
                box(s*23.3,29,z,2,3,7,wine),box(s*24.1,29,z-1,1,2,3,hot));
            for(let i=0;i<4;i++)hull.push(box(s*11,35.6,10+i*2.2,7,2,1,plate));
            const side=s<0?'left':'right',base=[s*15,33,13+s*2];
            add('aerial_'+side,'hull',base,[
                box(base[0],36,base[2],3,6,3,iron),box(base[0],42,base[2],2,10,2,plate),
                box(base[0],49+s,base[2],1,10+s*2,1,iron),box(base[0],43,base[2],2,2,2,red)]);
            add('booster_'+side,'hull',[s*19,24,19],[box(s*19,22,19,7,8,8,joint),
                box(s*19,19,19,8,3,9,plate),box(s*19,17.4,19,5,1,6,hot)]);
        }

        // Raised shoulder cassettes break up the roof line and overhang the walking gear.
        for (const s of [-1,1]) {
            for (const z of [-11,2,15]) {
                const pivot=[s*19.5,33,z],opts={rot:[0,0,s*18],pivot};
                hull.push(box(s*19.5,33,z,9,5,11,z===15?wine:plate,opts),
                    box(s*23.6,31.3,z,2,3,8,z===2?red:wine,opts));
            }
            hull.push(box(s*9,22,-19,7,6,6,wine),box(s*9,23,-22.2,5,2,1,hot));
        }
        // The tube is open at the top. Its dark bore is sunk below the four lip segments.
        const axis=[0,35.4,10.75], tilt={rot:[-24,0,0],pivot:axis};
        hull.push(box(0,36,10,17,5,16,iron),box(-6.5,38,10,4,7,10,plate),box(6.5,38,10,4,7,10,plate));
        add('mortar','hull',axis,[box(0,37,10.75,11,5,12,wine,tilt)]);
        const tube=add('mortar_slide','mortar',axis);
        function tubeRing(y,width,height,mat){
            const z=axis[2], thick=2, inner=width-2*thick;
            tube.push(box(0,y,z-width/2+1,inner,height,thick,mat,tilt),box(0,y,z+width/2-1,inner,height,thick,mat,tilt),
                box(-width/2+1,y,z,thick,height,inner,mat,tilt),box(width/2-1,y,z,thick,height,inner,mat,tilt));
        }
        tubeRing(48.4,9,22,iron);tubeRing(41,12,5,plate);tubeRing(47,10,2,wine);
        tubeRing(56.4,10,3,plate);tubeRing(59.3,10,2,red);tubeRing(61,11,2,iron);
        tube.push(box(0,54,10.75,6,1,6,bore,tilt),box(0,59.4,6.65,3,1,1,ember,tilt));
        const gun=add('flamer','hull',[0,26.4,-17],[
            box(0,26.4,-23,12,9,13,iron),box(0,29.4,-25,9,4,10,plate),
            box(0,26.4,-34,7,6,17,joint),box(0,26.4,-44,5,5,10,iron)]);
        for(const z of [-30,-35,-40,-47]) gun.push(box(0,26.4,z,8,7,2,z===-40?wine:plate));
        for(const s of [-1,1])gun.push(box(s*4.3,26.4,-35,2,2,15,wine),
            box(s*3,26.4,-49,2,6,4,iron));
        gun.push(box(0,28.8,-49,5,2,4,iron),box(0,24,-49,5,2,4,iron),
            box(0,26.4,-49.5,4,3,2,ember),box(0,26.4,-50,2,2,2,hot));
        // Lift the nozzle clear of the front knees; keep its rear end on the mantlet.
        const flamer= bones.find(b=>b.name==='flamer');
        flamer.pivot[1]+=4;
        for(const cube of gun){
            cube.o[1]+=4;
            cube.o[2]=-17+(cube.o[2]+17)*1.16;
            cube.s[2]=Math.max(1,Math.round(cube.s[2]*1.16));
        }
        hull.push(box(-9,30,-14,7,5,7,iron),box(-9,30,-18,4,2,2,hot));

        const stride=1.1, wave=t=>Math.sin(2*Math.PI*t);
        const idle={hull:cycle(3,t=>[.65*wave(t),0,.45*wave(t+.25)])};
        const DUTY=.56, LIFT=[26,12,14];
        // The hull settles a little just after each tripod lands and leans over the side carrying more weight.
        const walk={hull:{p:looped(stride,STEP_TIME,t=>[.5*wave(t),-1.1*Math.cos(4*Math.PI*(t-.09)),0]),
            r:looped(stride,STEP_TIME,t=>[.9*Math.cos(4*Math.PI*(t-.09)),1.4*wave(t),2.2*wave(t+.2)])}};
        const fly={hull:cycle(1.4,t=>[2+1.5*wave(t),0,1.4*wave(t+.25)])};
        const fire={mortar_slide:keys([0,.05,.15,.32,.70],[zero,[0,-3.6,1.6],[0,-3.1,1.4],[0,.45,-.2],zero],'p'),
            hull:keys([0,.1,.28,.7],[zero,[-4,0,0],[1.5,0,0],zero])};
        const burst={flamer:keys([0,.05,.13,.24,.36],[zero,[0,.3,1.6],[0,0,.25],[0,.2,.9],zero],'p'),
            hull:keys([0,.08,.22,.36],[zero,[-1.4,-.7,0],[.45,.4,0],zero])};
        for(const s of [-1,1]){
            const side=s<0?'left':'right';
            idle['aerial_'+side]=cycle(3,t=>[.8*wave(t),0,s*.9*wave(t+.1)]);
            fire['aerial_'+side]=keys([0,.08,.19,.34,.7],[zero,[8,0,s*5],[-6,0,-s*4],[3,0,s*2],zero]);
            fly['booster_'+side]=cycle(1.4,t=>[-7+3*wave(t),0,s*(8+2*wave(t))]);
            for(let i=0;i<3;i++){
                const rank=i-1, suffix=i+'_'+side;
                const hip=[s*(i===1?20:15),23,rank*14];
                const knee=[s*(i===1?39:31),i===1?26:25,rank*27];
                const foot=[s*(i===1?53:40),2,rank*36];
                const leg='leg_'+suffix, shin='shin_'+suffix, toe='foot_'+suffix;
                add(leg,'root',hip,[box(...hip,9,8,9,joint),link(hip,knee,6,7,joint),
                    link(hip,knee,8,9,plate,.23,.83,[0,1,0]),link(hip,knee,7,9,wine,.65,.80,[0,1.4,0]),
                    link(hip,knee,4,3,red,.32,.61,[0,2,-3.3]),
                    box(...knee,9,8,9,iron),box(knee[0]+s*4.4,knee[1],knee[2],2,5,5,wine)]);
                add(shin,leg,knee,[link(knee,foot,5,5,joint),link(knee,foot,7,8,plate,.08,.50),
                    link(knee,foot,6,8,wine,.48,.58),link(knee,foot,8,8,iron,.59,.89),
                    link(knee,foot,6,2,i===2?wine:red,.63,.86,[0,0,-4.5]),
                    link(knee,foot,4,1,hot,.68,.73,[0,0,-5.45]),link(knee,foot,7,2,iron,.10,.40,[0,0,-4.3]),
                    link(knee,foot,2,2,plate,.19,.75,[s*-3,0,2.2])]);
                add(toe,shin,foot,[box(foot[0],2,foot[2],8,4,9,iron),
                    ...[-1,1].map(d=>box(foot[0]+d*2.1,1.5,foot[2]-4.6,3,3,4,plate))]);
                // Alternating tripods. A planted foot slides straight back under the hull at an even pace;
                // a lifted foot rises high, swings forward with an ease and comes down for the next push.
                const offset=(i+(s<0?1:0))*.5;
                const gait=t=>{
                    const p=((t+offset)%1+1)%1;
                    if(p<DUTY)return {sweep:1-2*p/DUTY,lift:0};
                    const q=(p-DUTY)/(1-DUTY);
                    return {sweep:-1+2*q*q*(3-2*q),lift:Math.sin(Math.PI*Math.min(1,q*1.12))};
                };
                const reach=i===1?14:17;
                walk[leg]=cycle(stride,t=>{const g=gait(t);return [0,s*reach*g.sweep,-s*LIFT[0]*g.lift];});
                walk[shin]=cycle(stride,t=>{const g=gait(t);return [0,0,s*LIFT[1]*g.lift];});
                walk[toe]=cycle(stride,t=>{const g=gait(t);return [0,0,-s*LIFT[2]*g.lift];});
                fly[leg]=cycle(1.4,t=>[rank*7,s*rank*11,s*(13+2*wave(t+offset))]);
                fly[shin]=cycle(1.4,t=>[0,0,-s*(45+4*wave(t+offset))]);
                fire[leg]=keys([0,.09,.22,.7],[zero,[rank*2,0,s*5],[0,0,s*3],zero]);
                fire[shin]=keys([0,.09,.22,.7],[zero,[0,0,-s*8],[0,0,-s*4],zero]);
            }
        }
        clip('idle',3,idle,'loop');clip('walk',stride,walk,'loop');clip('fly',1.4,fly,'loop');
        clip('fire',.7,fire);clip('burst',.36,burst);
        clip('charge',.5,{mortar_slide:keys([0,.18,.34,.5],[zero,[0,-1.6,.7],[0,-.8,.35],zero],'p'),
            flamer:keys([0,.3,.5],[zero,[3,0,0],zero])});

        // 2026-11-29, owner's change: a full flamethrower cycle (MindSiegeEntity.streamFlame). A pilot flame under the
        // nozzle and a tongue of fire at its mouth are hidden (scale 0) by every base clip and only the flame clips show
        // them. flame_start: the gun racks back and dips, the igniter sparks (10 ticks, the stream starts at its end);
        // flame: the stream, looped, the nozzle sweeping and shaking, the hull pushed back and trembling; flame_end: the
        // tongue chokes off, the nozzle tips up to purge, the pilot gutters out.
        const nozzle=[0,30.4,-56.4];
        add('flamer_pilot','flamer',nozzle,[box(0,28.4,-57.4,2,2,2,ember),box(0,28.4,-58.9,1,1,1,hot)]);
        // the tongue: a pale core, a yellow throat and ragged orange and red licks that the clip spins about the bore
        const core={c:'#fff0b4',n:.04,edge:false}, gold={c:'#ffd24c',n:.08,edge:false,all:[[1,0,1,2,'#fff0b4'],[-2,1,1,2,'#ff9a30']]};
        const blaze={c:'#ff8f2a',n:.09,edge:false,all:[[0,0,2,1,'#ffd24c'],[-1,-2,1,2,'#ff4f20']]};
        const lick={c:'#ff5222',n:.08,edge:false,all:[[0,0,1,1,'#ff9a30'],[-1,-1,1,1,'#ff3a1c']]};
        const jet=[box(0,30.4,-59.5,2,2,6,core),box(0,30.4,-61,4,4,5,gold),box(0,30.4,-65.5,3,3,7,gold)];
        for(const [dx,dy,z,s,m] of [[1.5,1.5,-64.5,3,blaze],[-1.5,-1.5,-65,3,blaze],[1.5,-1.5,-66,3,blaze],[-1.5,1.5,-64,3,blaze],
            [2.5,0,-70,2,lick],[-2.5,.5,-69,2,lick],[0,2.5,-71,2,lick],[.5,-2.5,-70.5,2,lick],[1,1,-74,2,lick],[-1,-1,-73,1,lick]])
            jet.push(box(dx,30.4+dy,z,s,s,s+2,m));
        add('flamer_jet','flamer',nozzle,jet);
        const hidden={flamer_pilot:{s:{0:zero}},flamer_jet:{s:{0:zero}}};
        for(const name of ['idle','walk','fly'])Object.assign(animations['animation.'+id+'.'+name].bones,structuredClone(hidden));
        const one=[1,1,1], T=t=>t/20;
        clip('flame_start',T(10),{
            flamer:{r:{0:zero,[T(3)]:[3,0,0],[T(10)]:[1,0,0]},p:{0:zero,[T(4)]:[0,0,1.4],[T(8)]:[0,0,-.6],[T(10)]:zero}},
            flamer_pilot:{s:{0:zero,[T(3)]:zero,[T(4)]:[1.5,1.5,1.5],[T(6)]:[.8,.8,.8],[T(10)]:one}},
            flamer_jet:{s:{0:zero,[T(9)]:zero,[T(10)]:[.7,.7,.6]}},
            hull:{r:{0:zero,[T(6)]:[-2,0,0],[T(10)]:[-1.5,0,0]},p:{0:zero,[T(10)]:[0,-.6,.5]}}});
        {
            const len=1, w=t=>Math.sin(2*Math.PI*t);
            const flame={
                flamer:{r:looped(len,STEP_TIME,t=>[1+1.2*w(7*t),8*w(t),.8*w(5*t)]),
                    p:looped(len,STEP_TIME,t=>[0,.15*w(9*t),.35*w(11*t)])},
                flamer_pilot:{s:{0:one}},
                flamer_jet:{s:looped(len,STEP_TIME,t=>[1+.15*w(6*t),1+.15*w(6*t+.2),1+.25*w(4*t+.1)]),
                    r:looped(len,STEP_TIME,t=>[0,0,t*720])},
                hull:{r:looped(len,STEP_TIME,t=>[-1.5,2.5*w(t),.5*w(8*t)]),p:looped(len,STEP_TIME,t=>[0,-.6,.5+.15*w(10*t)])}
            };
            for(const s of [-1,1]){
                const side=s<0?'left':'right';
                flame['aerial_'+side]={r:looped(len,STEP_TIME,t=>[1.5*w(8*t+(s<0?.3:0)),0,1.5*w(7*t)])};
            }
            clip('flame',len,flame,'loop');
        }
        clip('flame_end',T(14),{
            flamer_jet:{s:{0:one,[T(3)]:[.3,.3,1.3],[T(4)]:zero}},
            flamer_pilot:{s:{0:one,[T(8)]:one,[T(9)]:[1.3,1.3,1.3],[T(12)]:zero}},
            flamer:{r:{0:[1,0,0],[T(5)]:[-7,0,0],[T(14)]:zero},p:{0:zero,[T(5)]:[0,0,1],[T(14)]:zero}},
            hull:{r:{0:[-1.5,0,0],[T(14)]:zero},p:{0:[0,-.6,.5],[T(14)]:zero}}});
        SPECS[id]={res:512,seed:4176,visibleBox:[9,6,2],separateFaces:true,bones,animations};
    })();

    // Calamity. All coordinates are authored in world pixels, with -Z forward.

    // Keep the wreck poses in the same rigs as the live units, with the last frame held.
    (() => {
        const fall = (start, impact, rest = impact) => KF([0,start], [0.32,start], [0.85,impact], [1.15,rest]);
        const settle = (rotation, position) => ({
            ...(rotation ? {r:fall([0,0,0], rotation)} : {}),
            ...(position ? {p:fall([0,0,0], position)} : {})
        });
        const wreck = (id, bones) => {
            SPECS[id].animations['animation.' + id + '.dead'] = {length:1.15, loop:'hold', bones};
        };

        wreck('mind_drone', {
            root:{r:fall([0,0,0], [12,0,-28], [8,0,-18]), p:fall([0,0,0], [0,1,0], [0,2,0])},
            arm:settle([72,3,0]), rotor_1:settle([4,35,9]), rotor_2:settle([4,-26,-8]),
            rotor_3:settle([7,-22,6]), rotor_4:settle([-5,34,12])
        });

        for (const id of ['mind_rattler','mind_archer','mind_crossbow','mind_rifleman','mind_automatic','mind_gatling','mind_reaper']) {
            const heavy = id === 'mind_gatling';
            const reaper = id === 'mind_reaper';
            const bones = {
                root:{r:fall([0,0,0], [91,0,5], [88,0,5]),
                    p:fall([0,0,0], [0,heavy ? 7 : 4.5,15], [0,heavy ? 6 : 4,15])},
                head:settle([8,-18,9]), leg_left:settle([1,0,-11]), leg_right:settle([-4,0,13]),
                shin_left:settle([-12,0,0]), shin_right:settle([-18,0,0]),
                arm_left:settle([3,0,-42]), arm_right:settle([-4,0,heavy ? 61 : 36]),
                elbow_left:settle([-27,0,0]), elbow_right:settle([-12,0,0])
            };
            if (reaper) {
                bones.arm_lower_left = settle([12,-17,-71]);
                bones.arm_lower_right = settle([4,13,74]);
            }
            wreck(id, bones);
        }

        const strider = {hull:settle(null,[0,-12,0]), gun_left:settle([18,0,0]), gun_right:settle([11,7,0])};
        for (const [side, sign] of [['left',-1],['right',1]]) {
            strider['hip_'+side] = settle([40,0,sign*22],[0,-12,0]);
            strider['knee_'+side] = settle([31,0,sign*12]);
            strider['hock_'+side] = settle([-53,0,0]);
        }
        wreck('mind_strider', strider);

        const crab = {hull:settle([2,0,-5],[0,-15,0]), mortar:settle([-32,0,16]), flamer:settle([16,0,-8]),
            aerial_left:settle([18,0,26]), aerial_right:settle([-12,0,-19])};
        for (const [side, sign] of [['left',-1],['right',1]]) {
            for (let i=0;i<3;i++) {
                crab['leg_'+i+'_'+side] = settle([0,sign*(i-1)*13,-sign*30],[0,-18,0]);
                crab['shin_'+i+'_'+side] = settle([0,0,-sign*11]);
                crab['foot_'+i+'_'+side] = settle([8,sign*(i-1)*8,sign*22]);
            }
        }
        crab.flamer_pilot = {s:{0:[0,0,0]}}; crab.flamer_jet = {s:{0:[0,0,0]}};
        wreck('mind_siege_crab', crab);
    })();

    // 2026-11-29, owner's change: the Calamity is a two-legged giant that walks (no flight). The right arm holds a
    // sword, the left forearm is the main cannon, gatlings sit on the shoulders, rocket pods on the back and a hatch
    // in the back lets out drones and Rattlers. Geo coordinates: it faces -Z, its right side is -X; 16 px a block.
    // Code contract (MindCalamityEntity, MindRenderers): bones gatling_left/right (aimed by the code), their
    // *_barrels (spun), main_cannon (aimed while charging), main_cannon_barrel (recoil), rocket_pods, hatch_left/right,
    // blade; clips listed in MindCalamityEntity.
    (() => {
        const black={c:'#111116',n:0.14}, iron={c:'#25252d',n:0.12}, edge={c:'#45434a',n:0.13};
        const wine={c:'#760d18',n:0.12}, red={c:'#d51b2b',n:0.05}, glow={c:'#ff263b',n:0.015,edge:false};
        // 2026-11-29, owner's change: surface detail on the level of the Siege crab. Each face is cut into panels by
        // a bevelled seam (a dark line with a lit line beside it), the panels carry corner bolts, some get a vent grille or
        // a stencil mark, and the whole face has scratches, chipped edges and grime along the bottom. Nothing here
        // reaches the glow test (red 245+), so the glow mask stays the lights alone.
        black.pal={seam:'#060608',lit:'#24232b',bolt:'#3e3c46',dim:'#08080b',scratch:'#2e2d36',mark:'#4c1219'};
        iron.pal={seam:'#121217',lit:'#393842',bolt:'#5b5965',dim:'#17171c',scratch:'#44434d',mark:'#8e1a26'};
        edge.pal={seam:'#28272d',lit:'#5d5b65',bolt:'#7b7884',dim:'#302f35',scratch:'#6a6772',mark:'#9c1e2b'};
        wine.pal={seam:'#3e060c',lit:'#9a1a27',bolt:'#b83542',dim:'#4f0910',scratch:'#8c2430',mark:'#1a0f12'};
        red.pal={seam:'#7a0f19',lit:'#e6404d',bolt:'#e8606a',dim:'#8f1420',scratch:'#e2505a',mark:'#3a0a10'};
        const grain=random(30591);
        function cuts(n){
            const k=n>=18?Math.max(2,Math.round(n/15)):1, out=[];
            for(let i=1;i<k;i++)out.push(Math.round(i*n/k+(grain()-.5)*2));
            return out;
        }
        function faceOps(pal,W,H,side){
            const ops=[];
            if(W<4||H<4)return ops;
            const xs=cuts(W), ys=side?cuts(H):[];
            for(const x of xs)ops.push([x,1,1,H-2,pal.seam],[x+1,1,1,H-2,pal.lit]);
            for(const y of ys)ops.push([1,y,W-2,1,pal.seam],[1,y+1,W-2,1,pal.lit]);
            const xb=[0,...xs.map(v=>v+1),W], yb=[0,...ys.map(v=>v+1),H];
            for(let i=0;i<xb.length-1;i++)for(let j=0;j<yb.length-1;j++){
                const x0=xb[i]+1,x1=xb[i+1]-1,y0=yb[j]+1,y1=yb[j+1]-1,pw=x1-x0,ph=y1-y0;
                if(pw>=6&&ph>=6)for(const [bx,by] of [[x0+1,y0+1],[x1-2,y0+1],[x0+1,y1-2],[x1-2,y1-2]])
                    ops.push([bx,by,1,1,pal.bolt],[bx+1,by+1,1,1,pal.seam]);
                const roll=grain();
                if(pw>=9&&ph>=8&&roll<.3){
                    // a vent grille: dark slots with a lit lip under each
                    const gw=Math.min(pw-4,10), gx=x0+Math.floor((pw-gw)/2), gy=y0+2;
                    for(let r=0;r<Math.min(4,Math.floor((ph-4)/2));r++)ops.push([gx,gy+r*2,gw,1,pal.dim],[gx,gy+r*2+1,gw,1,pal.lit]);
                }else if(pw>=8&&ph>=6&&roll<.5){
                    // a stencil mark: an upright bar by the left edge, clear of the corner bolts
                    ops.push([x0+2,y0+3,1,Math.min(6,ph-6),pal.mark],[x0+3,y0+3,1,1,pal.mark]);
                }
            }
            for(let i=0;i<Math.ceil(W*H/55);i++){
                const long=grain()<.5, x=Math.floor(grain()*(W-3))+1, y=Math.floor(grain()*(H-3))+1;
                ops.push([x,y,long?2+Math.floor(grain()*3):1,long?1:1+Math.floor(grain()*2),pal.scratch]);
            }
            for(let i=0;i<Math.ceil(W/7);i++)ops.push([Math.floor(grain()*(W-2))+1,0,1+Math.floor(grain()*2),1,pal.lit]);
            if(side&&H>=8)ops.push([1,H-3,W-2,1,pal.dim],[Math.floor(grain()*W),H-4,2+Math.floor(grain()*4),1,pal.dim]);
            return ops;
        }
        function decorate(mat,w,h,d){
            if(!mat.pal)return mat;
            return {...mat,f:faceOps(mat.pal,w,h,true),k:faceOps(mat.pal,w,h,true),l:faceOps(mat.pal,d,h,true),
                r:faceOps(mat.pal,d,h,true),tp:faceOps(mat.pal,w,d,false)};
        }
        const bones=[], add=(name,parent,pivot,cubes=[])=>bones.push({name,parent,pivot,cubes});
        const box=(x,y,z,w,h,d,mat)=>C([x,y,z],[w,h,d],decorate(mat,w,h,d));
        add('root',undefined,[0,0,0]);
        add('hips','root',[0,60,0],[box(-15,56,-10,30,14,20,black),box(-17,59,-11,34,6,22,iron),box(-6,50,-12,12,9,5,wine)]);
        for(const [side,s] of [['right',-1],['left',1]]){
            const x=v=>s<0?v:-v, X=(v,w)=>s<0?v:-(v+w);
            add('thigh_'+side,'hips',[x(12),60,0],[
                box(X(-19,14),36,-8,14,25,16,iron),box(X(-18,12),40,-11,12,17,3,edge),box(X(-20,4),44,-4,4,12,8,wine)]);
            add('shin_'+side,'thigh_'+side,[x(13),36,-1],[
                box(X(-19,12),9,-7,12,28,13,black),box(X(-18,10),14,-10,10,20,3,iron),
                box(X(-15,4),20,-11,4,8,1,glow),box(X(-18,12),30,-12,12,9,9,edge)]);
            add('foot_'+side,'shin_'+side,[x(13),9,0],[
                box(X(-21,16),0,-14,16,9,24,iron),box(X(-20,14),0,-19,14,5,5,black),box(X(-17,8),0,10,8,6,4,edge)]);
        }
        add('torso','hips',[0,70,0],[
            box(-22,70,-14,44,36,28,black),box(-24,86,-18,48,20,4,iron),box(-16,72,-17,32,13,3,iron),
            box(-6,91,-20,12,10,2,glow),box(-10,89,-21,4,14,1,wine),box(6,89,-21,4,14,1,wine),
            box(-14,105,-10,28,6,22,edge),box(-20,74,14,40,30,4,iron),
            box(-38,95,-12,16,17,24,iron),box(22,95,-12,16,17,24,iron),
            box(-37,98,-13,14,10,1,wine),box(23,98,-13,14,10,1,wine)]);
        add('head','torso',[0,108,-4],[box(-8,107,-13,16,12,14,black),box(-6,111,-15,12,3,2,glow),box(4,118,-2,2,9,2,edge),
            box(-9,107,-6,18,6,10,iron)]);
        // the sword arm (right) and the cannon arm (left)
        add('shoulder_right','torso',[-29,100,0],[box(-35,78,-7,11,24,14,black),box(-37,84,-9,14,13,18,iron)]);
        add('forearm_right','shoulder_right',[-30,78,-1],[box(-36,56,-8,12,23,16,iron),box(-35,62,-9,10,2,1,glow)]);
        add('hand_right','forearm_right',[-30,55,-1],[box(-36,46,-8,12,10,13,black)]);
        add('blade','hand_right',[-30,50,-4],[
            box(-32,48,-10,4,4,9,edge),box(-37,45,-15,14,10,4,wine),
            box(-32,47,-91,4,6,76,black),box(-31,46,-91,2,1,76,glow),box(-31,49,-97,2,4,6,red)]);
        add('shoulder_left','torso',[29,100,0],[box(24,78,-7,11,24,14,black),box(23,84,-9,14,13,18,iron)]);
        // 2026-11-29, owner's change: a heavier main cannon. A broad reactor housing with armour cheeks and a row of
        // charge cells, a thick barrel in heat-sink collars with glowing coils between them, a rail on top, a capacitor
        // under it and a slotted muzzle brake. The muzzle face stays where the code puts the orb (Mount.CANNON).
        add('main_cannon','shoulder_left',[30,78,-1],[box(22,52,-11,16,27,22,iron),box(24,49,-16,12,14,6,black),
            box(20,55,-9,2,20,18,edge),box(38,55,-9,2,20,18,edge),box(19,62,-6,1,10,12,glow),
            box(40,62,-6,1,10,12,glow),box(23,60,10,14,14,4,black),
            ...[0,1,2].map(i=>box(24+i*4,74,11,3,4,3,i===1?red:wine)),box(25,52,11,10,6,2,glow)]);
        add('main_cannon_barrel','main_cannon',[30,56,-15],[box(26,52,-65,8,8,51,black),
            box(23,49,-21,14,14,4,black),
            ...[-27,-33,-39,-45,-51,-57].map(z=>box(24,50,z,12,12,2,iron)),
            box(25,51,-30,10,10,2,glow),box(25,51,-42,10,10,2,glow),box(25,51,-54,10,10,2,glow),
            box(28,60,-62,4,3,42,edge),box(27,46,-55,6,6,35,iron),box(29,45,-53,2,1,30,glow),
            box(22,48,-72,16,16,7,wine),box(21,54,-70,1,4,4,glow),box(38,54,-70,1,4,4,glow),
            box(27,53,-73,6,6,1,glow)]);
        // shoulder gatlings: six barrels round an axis along -Z
        for(const [side,s] of [['right',-1],['left',1]]){
            const cx=s*28;
            add('gatling_'+side,'torso',[cx,118,2],[box(cx-7,112,-6,14,12,16,iron),box(cx-5,113,10,10,10,8,black),
                box(cx-1,124,-2,2,3,6,edge)]);
            add('gatling_'+side+'_barrels','gatling_'+side,[cx,118,-6],[
                ...[0,1,2,3,4,5].map(i=>{const a=i*Math.PI/3;return box(Math.round(cx-1+3*Math.cos(a)),Math.round(117+3*Math.sin(a)),-34,2,2,28,black);}),
                box(cx-4,114,-36,8,8,2,edge),box(cx-1,117,-37,2,2,1,glow)]);
        }
        add('rocket_pods','torso',[0,106,18],[box(-22,100,18,14,16,12,iron),box(8,100,18,14,16,12,iron),
            ...[-19,-14,11,16].map(x=>box(x,116,21,3,1,6,glow)),box(-8,102,20,16,6,8,black)]);
        add('hatch','torso',[0,84,18],[box(-11,74,18,22,22,1,wine)]);
        add('hatch_right','hatch',[-10,84,19],[box(-10,75,19,10,20,2,iron)]);
        add('hatch_left','hatch',[10,84,19],[box(0,75,19,10,20,2,iron)]);

        // 2026-11-29, owner's change: depth. Hinge drums at the hips, knees, elbows and ankles, hydraulics behind the
        // thighs, knee caps, calf armour, split toe claws, front tassets, layered pauldrons and pectoral plates, a ribbed
        // belly, side radiators, a gorget, a brow, a jaw and ear modules on the head, a knuckle guard and forearm guard
        // on the sword arm and shroud rings on the gatling barrels. Parts overlap a fraction where they meet, so no two
        // faces share a plane.
        const more=(name,cubes)=>bones.find(b=>b.name===name).cubes.push(...cubes);
        more('hips',[box(-8,58,9,16,9,4,iron),box(-14,53,-13.5,9,9,2,iron),box(5,53,-13.5,9,9,2,iron),
            box(-13,55,-14.5,7,1,1,wine),box(6,55,-14.5,7,1,1,wine)]);
        for(const [side,s] of [['right',-1],['left',1]]){
            const X=(v,w)=>s<0?v:-(v+w);
            more('hips',[box(X(-22.5,6),57,-5,6,10,10,edge),box(X(-23.5,2),59,-3,2,6,6,black)]);
            more('thigh_'+side,[box(X(-14,4),44,7.5,4,16,3,black),box(X(-13.5,3),37,8,3,8,2,edge),
                box(X(-17,10),55,-12.5,10,3,2,iron),box(X(-21,2),46,-6,2,8,10,black)]);
            more('shin_'+side,[box(X(-17,8),32,-14.5,8,8,3,wine),box(X(-15,4),34,-15.5,4,4,1,black),
                box(X(-21.5,3),31,-6,3,9,8,iron),box(X(-7.5,3),31,-6,3,9,8,iron),
                box(X(-18,10),14,5.5,10,18,3,iron),box(X(-16,6),20,8,6,8,1,wine)]);
            more('foot_'+side,[box(X(-20,4),0,-22.5,4,4,4,edge),box(X(-15,4),0,-23.5,4,4,5,edge),
                box(X(-10,4),0,-22.5,4,4,4,edge),box(X(-22.5,2),2,-4,2,6,8,black),box(X(-5.5,2),2,-4,2,6,8,black),
                box(X(-19,12),8,-10,12,3,6,black)]);
            more('torso',[box(X(-24,13),99,-20.5,13,7,3,edge),box(X(-24.5,3),74,-8,3,16,16,iron),
                ...[0,1,2].map(i=>box(X(-25.5,2),76+i*5,-7,2,2,14,black)),
                box(X(-40,19),111.5,-14,19,3,28,wine),box(X(-40.5,3),99,-13,3,12,26,edge),
                box(X(-41,1),102,-9,1,6,18,black)]);
        }
        more('torso',[...[0,1,2].map(i=>box(-14,73+i*4.5,-18.5,28,3,2,black)),box(-10,104,-13.5,20,5,3,iron)]);
        more('head',[box(-9,114.5,-15.5,18,3,4,iron),box(-6,105,-15,12,3,4,iron),box(-10.5,110,-9,3,6,8,edge),
            box(7.5,110,-9,3,6,8,edge),box(-11,112,-7,1,2,4,glow),box(10,112,-7,1,2,4,glow)]);
        more('shoulder_right',[box(-37.5,75,-4,2,6,8,edge),box(-38.5,86,-8,2,10,16,wine)]);
        more('forearm_right',[box(-38.5,58,-7,3,18,14,black),box(-39.3,64,-4,1,8,8,wine),box(-37,74,-5,14,4,10,edge)]);
        more('hand_right',[box(-37,47,-9.5,14,5,3,iron),...[0,1,2].map(i=>box(-35+i*4,48,-10.5,2,3,1,edge))]);
        more('shoulder_left',[box(35.5,75,-4,2,6,8,edge),box(36.5,86,-8,2,10,16,wine)]);
        for(const [side,s] of [['right',-1],['left',1]]){
            const cx=s*28;
            more('gatling_'+side+'_barrels',[box(cx-4.5,113.5,-24,9,9,2,iron),box(cx-4.5,113.5,-31,9,9,1,black)]);
            more('gatling_'+side,[box(cx-3,124.5,2,6,3,8,black),box(cx+s*7-1,114,-2,2,8,10,wine)]);
        }

        // ------------------------------------------------------------ animations
        const zero=[0,0,0], TAU=2*Math.PI;
        const ease={io:x=>x<.5?4*x*x*x:1-Math.pow(-2*x+2,3)/2,in:x=>x*x*x,out:x=>1-Math.pow(1-x,3)};
        function track(list){
            const out={};
            for(let i=0;i<list.length-1;i++){
                const [a,va]=list[i],[b,vb,kind]=list[i+1],f=ease[kind||'io'];
                for(let t=a;t<(i===list.length-2?b+1:b);t++){
                    const k=b===a?1:f((t-a)/(b-a));
                    out[(t/20).toFixed(3)]=va.map((v,j)=>Math.round((v+(vb[j]-v)*k)*100)/100);
                }
            }
            return out;
        }
        const animations={}, P='animation.mind_calamity.';
        function move(name,ticks,tracks,loop='once',endAt){
            const pose={};
            for(const [bone,channels] of Object.entries(tracks)){
                pose[bone]={};
                for(const [channel,list] of Object.entries(channels)){
                    const full=list[0][0]===0?list:[[0,(endAt&&endAt[bone]&&endAt[bone][channel])||zero],...list];
                    pose[bone][channel]=track(full[full.length-1][0]<ticks?[...full,[ticks,loop==='once'?zero:full[full.length-1][1]]]:full);
                }
            }
            animations[P+name]={length:ticks/20,loop,bones:pose};
        }
        const L=(len,fn)=>looped(len,STEP_TIME,fn);
        // idle: the reactor breathes, the head scans, the sword rests point down
        animations[P+'idle']={length:4,loop:'loop',bones:{
            torso:{r:L(4,t=>[1.5*Math.sin(TAU*t),2*Math.sin(TAU*t+1),0])},
            head:{r:L(4,t=>[3*Math.sin(TAU*t+.5),24*Math.sin(TAU*t),0])},
            shoulder_right:{r:L(4,t=>[-8+1.5*Math.sin(TAU*t),0,4])},forearm_right:{r:L(4,()=>[-14,0,0])},
            blade:{r:L(4,t=>[34+2*Math.sin(TAU*t),0,0])},
            shoulder_left:{r:L(4,t=>[-4+1.5*Math.sin(TAU*t+.4),0,-4])},main_cannon:{r:L(4,()=>[-10,0,0])},
            thigh_right:{r:L(4,()=>[-4,0,2])},shin_right:{r:L(4,()=>[6,0,0])},foot_right:{r:L(4,()=>[-2,0,0])},
            thigh_left:{r:L(4,()=>[3,0,-2])},shin_left:{r:L(4,()=>[4,0,0])},foot_left:{r:L(4,()=>[-7,0,0])}}};
        // walk: a slow heavy gait, the feet flat under the weight, the hips drop at every step
        {
            const len=1.9,pose={},stride=20,lift=36;
            for(const [side,shift] of [['left',0],['right',.5]]){
                const ph=t=>t+shift, thigh=t=>-stride*Math.sin(TAU*ph(t)), swing=t=>Math.max(0,Math.cos(TAU*ph(t)));
                const shin=t=>4+lift*Math.pow(swing(t),1.5);
                pose['thigh_'+side]={r:L(len,t=>[thigh(t),0,0])};
                pose['shin_'+side]={r:L(len,t=>[shin(t),0,0])};
                pose['foot_'+side]={r:L(len,t=>{const w=swing(t);return [-(thigh(t)+shin(t))*(1-w)-5*Math.cos(TAU*ph(t))*w,0,0];})};
            }
            pose.hips={p:L(len,t=>[0,1.8*Math.cos(2*TAU*t),0]),r:L(len,t=>[0,0,3*Math.sin(TAU*t)])};
            pose.torso={r:L(len,t=>[3+1.5*Math.cos(2*TAU*t),-6*Math.sin(TAU*t),-2*Math.sin(TAU*t)])};
            pose.head={r:L(len,t=>[-2-1.5*Math.cos(2*TAU*t+.8),5*Math.sin(TAU*t),0])};
            pose.shoulder_right={r:L(len,t=>[-8+10*Math.sin(TAU*(t+.5)-.5),0,4])};pose.forearm_right={r:L(len,()=>[-14,0,0])};
            pose.blade={r:L(len,t=>[28+3*Math.sin(TAU*t),0,0])};
            pose.shoulder_left={r:L(len,t=>[-4+10*Math.sin(TAU*t-.5),0,-4])};pose.main_cannon={r:L(len,()=>[-10,0,0])};
            animations[P+'walk']={length:len,loop:'loop',bones:pose};
        }
        animations[P+'gatling_spin']={length:.4,loop:'loop',bones:{gatling_left_barrels:{r:L(.4,t=>[0,0,t*360])},
            gatling_right_barrels:{r:L(.4,t=>[0,0,-t*360])}}};
        // sword sweep, the hit at tick 16: wind up far to the right, swing across the front, follow through
        move('sweep',34,{
            hips:{r:[[10,[0,22,0]],[12,[0,24,0]],[16,[0,-16,0],'in'],[21,[0,-24,0],'out']],p:[[10,[0,-1,1]],[16,[0,-3,-2],'in']]},
            torso:{r:[[10,[-6,38,4]],[12,[-8,42,5]],[16,[8,-28,-6],'in'],[21,[6,-44,-8],'out']]},
            shoulder_right:{r:[[10,[-40,34,70]],[12,[-44,38,74]],[16,[-86,-26,6],'in'],[21,[-78,-50,4],'out']]},
            forearm_right:{r:[[10,[-35,0,0]],[16,[-6,0,0],'in']]},
            blade:{r:[[10,[80,0,0]],[16,[86,0,0],'in'],[21,[82,0,0]]]},
            shoulder_left:{r:[[10,[-10,0,-30]],[16,[20,0,-20],'in']]},
            thigh_right:{r:[[10,[8,0,4]],[16,[-24,0,2],'in'],[21,[-22,0,2]]]},shin_right:{r:[[16,[16,0,0]]]},foot_right:{r:[[10,[-8,0,0]],[16,[8,0,0]]]},
            thigh_left:{r:[[10,[-12,0,-2]],[16,[12,0,-2],'in']]},shin_left:{r:[[10,[14,0,0]],[16,[6,0,0]]]},foot_left:{r:[[10,[-2,0,0]],[16,[-18,0,0]]]}
        });
        // overhead blow, the hit at tick 16; the blade sticks in the ground and the clip holds that pose
        const STUCK={hips:{p:[0,-5,-3],r:[0,0,0]},torso:{r:[26,0,0]},head:{r:[-12,0,0]},shoulder_right:{r:[-58,6,6]},
            forearm_right:{r:[-12,0,0]},blade:{r:[70,0,0]},shoulder_left:{r:[-20,0,-24]},
            thigh_right:{r:[-34,0,4]},shin_right:{r:[44,0,0]},foot_right:{r:[-10,0,0]},
            thigh_left:{r:[-6,0,-4]},shin_left:{r:[36,0,0]},foot_left:{r:[-30,0,0]}};
        const at=(bone,ch='r')=>STUCK[bone][ch];
        move('overhead',22,{
            hips:{p:[[10,[0,2,1]],[13,[0,2.4,1]],[16,at('hips','p'),'in']]},
            torso:{r:[[10,[-18,0,0]],[13,[-20,0,0]],[16,at('torso'),'in']]},
            head:{r:[[10,[-20,0,0]],[16,at('head'),'in']]},
            shoulder_right:{r:[[10,[-195,0,10]],[13,[-200,0,12]],[16,at('shoulder_right'),'in']]},
            forearm_right:{r:[[10,[-30,0,0]],[16,at('forearm_right'),'in']]},
            blade:{r:[[10,[90,0,0]],[16,at('blade'),'in']]},
            shoulder_left:{r:[[10,[-30,0,-20]],[16,at('shoulder_left'),'in']]},
            thigh_right:{r:[[10,[4,0,2]],[16,at('thigh_right'),'in']]},shin_right:{r:[[10,[0,0,0]],[16,at('shin_right'),'in']]},
            foot_right:{r:[[10,[-4,0,0]],[16,at('foot_right'),'in']]},
            thigh_left:{r:[[10,[2,0,-2]],[16,at('thigh_left'),'in']]},shin_left:{r:[[10,[0,0,0]],[16,at('shin_left'),'in']]},
            foot_left:{r:[[10,[-2,0,0]],[16,at('foot_left'),'in']]}
        },'hold');
        // stuck: it tugs at the blade (the weak moment of the fight)
        {
            const len=2,pose={};
            for(const [bone,ch] of Object.entries(STUCK))for(const [c,v] of Object.entries(ch))(pose[bone]||={})[c]=L(len,()=>v);
            pose.torso={r:L(len,t=>[26-5*Math.max(0,Math.sin(2*TAU*t)),3*Math.sin(TAU*t),0])};
            pose.shoulder_right={r:L(len,t=>[-58+7*Math.max(0,Math.sin(2*TAU*t)),6,6])};
            pose.head={r:L(len,t=>[-12,10*Math.sin(TAU*t),0])};
            animations[P+'stuck']={length:len,loop:'loop',bones:pose};
        }
        // pull: it rips the blade out and stands up
        move('pull',14,Object.fromEntries(Object.entries(STUCK).map(([bone,ch])=>[bone,Object.fromEntries(Object.entries(ch).map(([c,v])=>
            [c,[[0,v],[5,bone==='blade'?[30,0,0]:bone==='shoulder_right'?[-90,0,6]:v.map(x=>x*.7),'out']]]))])));
        // main cannon: the arm comes up and holds (the code adds the aim), then the recoil
        move('charge',46,{shoulder_left:{r:[[10,[-86,0,-6]]]},main_cannon:{r:[[10,[0,0,0]]]},torso:{r:[[10,[0,14,0]]]},
            head:{r:[[10,[0,-10,0]]]},thigh_left:{r:[[10,[-10,0,-4]]]},thigh_right:{r:[[10,[8,0,4]]]}},'hold');
        move('fire',14,{shoulder_left:{r:[[0,[-86,0,-6]],[2,[-104,0,-6],'out'],[14,[-86,0,-6]]]},
            main_cannon_barrel:{p:[[0,zero],[2,[0,0,9],'out'],[14,zero]]},torso:{r:[[0,[0,14,0]],[2,[-6,16,0],'out'],[14,[0,14,0]]]}},'hold');
        move('rockets',24,{rocket_pods:{r:[[6,[-24,0,0]],[9,[-28,0,0]],[12,[-22,0,0],'out'],[16,[-26,0,0]],[24,zero]]},
            torso:{r:[[6,[4,0,0]],[9,[8,0,0]],[24,zero]]}});
        // stomp, the hit at tick 16: the right leg high, then down with the whole weight
        move('stomp',30,{
            thigh_right:{r:[[11,[-64,0,6]],[13,[-66,0,6]],[16,[2,0,2],'in']]},shin_right:{r:[[11,[72,0,0]],[16,[0,0,0],'in']]},
            foot_right:{r:[[11,[-6,0,0]],[16,[0,0,0],'in']]},
            thigh_left:{r:[[11,[-6,0,-3]],[16,[-18,0,-3],'in']]},shin_left:{r:[[11,[10,0,0]],[16,[34,0,0],'in']]},foot_left:{r:[[11,[-4,0,0]],[16,[-16,0,0]]]},
            hips:{p:[[11,[0,2,0]],[16,[0,-4,0],'in']],r:[[11,[0,0,-6]],[16,[0,0,2],'in']]},
            torso:{r:[[11,[-12,0,6]],[16,[14,0,-2],'in']]},
            shoulder_right:{r:[[11,[-20,0,40]],[16,[-10,0,24],'in']]},shoulder_left:{r:[[11,[-20,0,-40]],[16,[-10,0,-24],'in']]}
        });
        // deploy: the back hatch opens and holds while the machines come out
        move('deploy',36,{hatch_right:{r:[[8,[0,-105,0]],[28,[0,-105,0]]]},hatch_left:{r:[[8,[0,105,0]],[28,[0,105,0]]]},
            torso:{r:[[8,[10,0,0]],[28,[10,0,0]]]},thigh_left:{r:[[8,[-8,0,-3]],[28,[-8,0,-3]]]},thigh_right:{r:[[8,[-8,0,3]],[28,[-8,0,3]]]},
            shin_left:{r:[[8,[14,0,0]],[28,[14,0,0]]]},shin_right:{r:[[8,[14,0,0]],[28,[14,0,0]]]},
            foot_left:{r:[[8,[-6,0,0]],[28,[-6,0,0]]]},foot_right:{r:[[8,[-6,0,0]],[28,[-6,0,0]]]}});
        // shield: it braces, the arms before the chest (the field itself is drawn by the renderer)
        move('shield',24,{torso:{r:[[6,[12,0,0]],[18,[12,0,0]]]},shoulder_right:{r:[[6,[-70,-30,10]],[18,[-70,-30,10]]]},
            forearm_right:{r:[[6,[-40,0,0]],[18,[-40,0,0]]]},blade:{r:[[6,[-20,40,0]],[18,[-20,40,0]]]},
            shoulder_left:{r:[[6,[-70,30,-10]],[18,[-70,30,-10]]]},main_cannon:{r:[[6,[-40,0,0]],[18,[-40,0,0]]]},
            hips:{p:[[6,[0,-2,0]],[18,[0,-2,0]]]},thigh_left:{r:[[6,[-12,0,-4]],[18,[-12,0,-4]]]},thigh_right:{r:[[6,[-12,0,4]],[18,[-12,0,4]]]},
            shin_left:{r:[[6,[20,0,0]],[18,[20,0,0]]]},shin_right:{r:[[6,[20,0,0]],[18,[20,0,0]]]},
            foot_left:{r:[[6,[-8,0,0]],[18,[-8,0,0]]]},foot_right:{r:[[6,[-8,0,0]],[18,[-8,0,0]]]}});
        // death: it staggers, drops to one knee, leans on the sword, then falls forward on its face
        const deathEnd={root:{r:[86,0,6],p:[0,7,8]},torso:{r:[4,-6,3]},head:{r:[-14,22,-6]},
            shoulder_right:{r:[-150,10,30]},forearm_right:{r:[-20,0,0]},blade:{r:[20,30,0]},
            shoulder_left:{r:[-160,-14,-34]},main_cannon:{r:[-18,0,0]},
            thigh_right:{r:[8,0,8]},shin_right:{r:[18,0,0]},thigh_left:{r:[-4,0,-10]},shin_left:{r:[26,0,0]}};
        const dying={
            root:{r:[[10,[-6,0,4]],[22,[2,0,-2]],[34,[8,0,-3]],[44,[46,0,4],'in'],[52,[90,0,6],'in'],[60,deathEnd.root.r]],
                p:[[10,[0,0,1]],[22,[0,-14,0]],[34,[0,-14,0]],[44,[0,-8,6],'in'],[52,[0,7,8],'in'],[60,deathEnd.root.p]]},
            torso:{r:[[10,[-14,8,4]],[22,[16,-6,4]],[34,[22,6,2]],[52,[6,-8,4],'in'],[60,deathEnd.torso.r]]},
            head:{r:[[10,[-18,-12,0]],[22,[12,10,0]],[34,[20,0,0]],[52,[-16,26,-6],'in'],[60,deathEnd.head.r]]},
            shoulder_right:{r:[[10,[-30,0,30]],[22,[-62,0,10]],[34,[-60,0,10]],[44,[-120,6,20]],[52,[-150,10,30],'in'],[60,deathEnd.shoulder_right.r]]},
            forearm_right:{r:[[22,[-10,0,0]],[34,[-12,0,0]],[52,[-20,0,0]],[60,deathEnd.forearm_right.r]]},
            blade:{r:[[10,[40,0,0]],[22,[72,0,0]],[34,[72,0,0]],[44,[40,20,0]],[60,deathEnd.blade.r]]},
            shoulder_left:{r:[[10,[-20,0,-30]],[22,[-10,0,-20]],[34,[-30,0,-24]],[52,[-160,-14,-34],'in'],[60,deathEnd.shoulder_left.r]]},
            main_cannon:{r:[[22,[-20,0,0]],[60,deathEnd.main_cannon.r]]},
            thigh_right:{r:[[10,[10,0,2]],[22,[-80,0,6]],[34,[-82,0,6]],[44,[-30,0,8]],[52,[8,0,8],'in'],[60,deathEnd.thigh_right.r]]},
            shin_right:{r:[[10,[4,0,0]],[22,[90,0,0]],[34,[92,0,0]],[44,[50,0,0]],[52,[18,0,0],'in'],[60,deathEnd.shin_right.r]]},
            thigh_left:{r:[[10,[-14,0,-2]],[22,[-20,0,-6]],[34,[-22,0,-6]],[52,[-4,0,-10],'in'],[60,deathEnd.thigh_left.r]]},
            shin_left:{r:[[10,[8,0,0]],[22,[94,0,0]],[34,[96,0,0]],[52,[26,0,0],'in'],[60,deathEnd.shin_left.r]]}
        };
        // the wreck (RemainsEntity) plays this clip and holds its last frame
        move('dead',60,dying,'hold');
        SPECS.mind_calamity={res:1024,visibleBox:[9,10,4.5],seed:3059,bones,noCoplanarFaces:true,separateFaces:true,animations};
    })();

    // GeckoLib coordinates: the snout points toward -Z, +Y is up.
    SPECS.behemoth = (() => {
        const skin=['#70735e','#858571','#5c624e','#959382','#454e40'];
        const raw=['#763438','#923e41','#59292c','#ae504d','#482529'];
        const ivory=['#cfc0a1','#ddceb0','#bdad92','#e3d3b6','#ae9f88'];
        const lip=['#4e3030','#603b38','#45292a','#68403c','#3d2727'];
        const rand=random(72483);
        // Cluster texels locally so the skin has broad olive and ash patches.
        function block(x,y,z,w,h,d,palette,opts={},wounds=[]) {
            const paint={c:palette[0],n:.025,edge:false};
            for(const [face,width,height] of [['f',w,h],['k',w,h],['l',d,h],['r',d,h],['tp',w,d],['bt',w,d]]){
                const ops=[];
                for(let i=0;i<Math.ceil(width*height*.19);i++){
                    const u=Math.floor(rand()*width),v=Math.floor(rand()*height);
                    const color=palette[Math.floor(rand()*palette.length)];
                    ops.push([u,v,1+Math.floor(rand()*3),1+Math.floor(rand()*3),color]);
                    if(rand()<.45)ops.push([Math.min(width-1,u+1),Math.min(height-1,v+1),2,2,color]);
                }
                for(const [,cx,cy,rx,ry] of wounds.filter(entry=>entry[0]===face)){
                    for(let v=0;v<height;v++)for(let u=0;u<width;u++){
                        const dist=((u-cx)/rx)**2+((v-cy)/ry)**2;
                        if(dist<1+.19*Math.sin(v*1.8+cx)+.13*Math.cos(u*2+cy)){
                            const noise=Math.sin(u*.72+v*.55)+Math.cos(v*.81-u*.42);
                            ops.push([u,v,1,1,raw[noise>1.25?3:noise>.35?1:noise<-.8?4:noise<-.1?2:0]]);
                        }
                    }
                }
                paint[face]=ops;
            }
            return C([x-w/2,y-h/2,z-d/2],[w,h,d],paint,opts);
        }
        const bones=[],animations={};
        function add(name,parent,pivot,...cubes){bones.push({name,parent,pivot,cubes});return cubes;}
        const tilt=(x,z,pivot)=>({rot:[x,0,z],pivot});
        const B=block;
        // Fit a sloped rectangular limb between the two rig pivots, with a little overlap at each end.
        function limb(top,end,width,depth,mat,wounds=[]){
            const [dx,dy,dz]=end.map((v,i)=>v-top[i]),len=Math.hypot(dx,dy,dz),deg=180/Math.PI;
            const mid=top.map((v,i)=>(v+end[i])/2);
            return B(...mid,width,Math.round(len)+2,depth,mat,tilt(-Math.asin(dz/len)*deg,Math.atan2(-dx,-dy)*deg,mid),wounds);
        }
        add('root',null,[0,0,0]);
        add('hips','root',[0,15,1],B(0,15,1,13,6,9,skin,{},[['f',2,2,2,2],['r',2,2,3,3]]));
        const trunk=add('chest','hips',[0,18,1],
            B(0,21,0,13,9,10,skin,{},[['f',7,2,4,6],['l',5,5,2,2]]),
            B(0,27.5,0,17,9,12,skin,{},[['f',8,6,5.3,6],['f',14,4,2.4,2.2]]),
            B(0,32.8,.5,20,7,13,skin,{},[['f',9,7.5,4.5,2.5],['f',2,4,1.5,1.8],['r',7,1,3,2]]),
            B(0,36.6,2.4,17,5,11,skin),B(-2,38,3.7,13,3,9,skin));
        for(const [x,y,z,h,lean] of [[-4.5,40.7,3,4,9],[1,40.9,4.4,4,-3],[5.8,40,4,4,-10]])
            trunk.push(B(x,y,z,2,h,2,ivory,tilt(8,lean,[x,y-h/2,z])));
        add('neck','chest',[0,34,-3],B(0,35,-4.4,8,6,8,skin));
        add('head','neck',[0,35,-6],B(0,35.4,-8.1,8,6,8,skin),
            ...[-1,1].map(s=>C([s*1.85-.55,33.85,-12.18],[1,1,1],{c:'#e4c77b',n:.025,edge:false},{inflate:.14})),
            B(0,32.3,-8,7,1,7,lip));
        add('jaw','head',[0,32.8,-5.2],B(0,31.45,-9.1,8,2,7,lip),B(0,32.25,-8.8,6,1,6,raw),
            ...[-3,-1,1,3].map(x=>B(x,32.7,-12.65,1,1,1,ivory,{inflate:.19})),
            ...[-1,1].map(s=>B(s*3.96,33.2,-10.3,1,2,1,ivory)));
        for(const [side,s] of [['right',-1],['left',1]]){
            const heavy=s<0,shoulder=[s*(heavy?10.5:10),34,0],elbow=[s*(heavy?14.6:14),24,-.9],
                hand=[s*(heavy?20.4:19.9),8.2,-4.8],hx=hand[0];
            const upper=add('shoulder_'+side,'chest',shoulder,limb(shoulder,elbow,heavy?10:7,heavy?11:8,heavy?raw:skin,
                heavy?[['f',2,8,2,3]]:[['r',4,4,2,2],['f',5,1,2,2]]));
            if(heavy){
                upper.push(B(-11.2,35.2,.9,10,10,12,raw,tilt(4,-17,[-11.2,35.2,.9])),
                    B(-9,37.7,1.4,7,6,10,raw,tilt(4,-17,[-9,37.7,1.4])),
                    B(-14,28.9,-1.5,9,6,11,raw,tilt(1,8,elbow)));
                for(const [x,y,z,w,h,d,r] of [[-8.5,41.6,-.6,3,5,3,20],[-10.5,39.2,-3.6,3,4,3,20],
                    [-16.4,34.3,-4.4,3,5,3,22],[-15.9,31.6,-5.8,3,4,3,-17],[-14.3,29.3,-6.3,2,4,2,-19]])
                    upper.push(B(x,y,z,w,h,d,ivory,tilt(-7,r,[x,y-h/2,z])));
            }else upper.push(B(10.9,34.8,.6,7,6,8,skin,tilt(-4,-12,shoulder),[['tp',3,2,3,1.3]]),
                B(14.7,32.2,-2.6,2,5,3,ivory,tilt(-8,-12,[14,31,0])),B(15.1,30.2,-3.8,2,2,3,ivory));
            add('forearm_'+side,'shoulder_'+side,elbow,
                limb(elbow,hand,heavy?8:7,8,skin,[['f',heavy?2:4,heavy?6:9,heavy?1.7:3,2.8],
                    ['l',4,12,2.6,3],['r',5,4,2,2],['f',5,16,2.6,3]]));
            const palm=add('hand_'+side,'forearm_'+side,hand,B(hx,7.7,-5,heavy?9:7,heavy?7:6,7,heavy?lip:skin,{},
                [['f',heavy?2:5,4,3,3],['r',3,4,2,4]]));
            for(const [i,dx] of [-2.7,0,2.7].entries()){
                const fingerBase=heavy?5.6:6.7;
                const pivot=[hx+dx,fingerBase,-5.3],length=heavy?4:(i===1?8:i===2?7:6);
                add('digit_'+i+'_'+side,'hand_'+side,pivot,B(pivot[0],fingerBase-length/2,heavy?-5.6:-7.3,heavy?3:2,length,heavy?4:3,ivory,
                    tilt(heavy?-22:3,(i-1)*-4,pivot)));
            }
            if(heavy)palm.push(B(hx-3,6.8,-8.4,4,7,3,ivory,{},[['f',1,3,1.8,2.2]]),
                B(hx+.45,4.2,-8.3,4,4,3,ivory),B(hx-2.5,8.8,-5.5,3,3,5,ivory));
            palm.push(B(hx-s*3.7,6.1,-6.7,2,4,3,ivory,tilt(-18,s*17,hand)));
            const hip=[s*4.2,15,1.8],knee=[s*5.6,8.2,-1.9],ankle=[s*5.65,2.3,.7];
            add('thigh_'+side,'hips',hip,limb(hip,knee,6,7,skin,[['f',2,6,3.2,2.8],['r',1,5,2,3]]));
            add('shin_'+side,'thigh_'+side,knee,limb(knee,ankle,5,5,skin,[['l',1,1,1.2,2]]));
            add('foot_'+side,'shin_'+side,ankle,B(s*5.65,2,-1.1,6,4,8,skin));
        }
        function clip(name,ticks,pose,loop='once'){animations['animation.behemoth.'+name]={length:ticks/20,loop,bones:pose};}
        const keys=(t,v)=>({r:Object.fromEntries(t.map((x,i)=>[x/20,v[i]]))});
        const zero=[0,0,0];
        const wave=(ticks,fn)=>({r:looped(ticks/20,STEP_TIME,t=>fn(Math.sin(t*2*Math.PI)))});
        // 2026-11-29, owner's change: every clip but the roar redone. A heavy body: weight shifts to the legs, long
        // wind-ups, a fast hit and a slow follow-through, feet that stay planted. Keys are sampled every tick with
        // easing between the poses ('io' in and out, 'in' speeding up into a hit, 'out' slowing after it).
        const ease={io:x=>x<.5?4*x*x*x:1-Math.pow(-2*x+2,3)/2,in:x=>x*x*x,out:x=>1-Math.pow(1-x,3),lin:x=>x};
        function track(list){
            const out={};
            for(let i=0;i<list.length-1;i++){
                const [a,va]=list[i],[b,vb,kind]=list[i+1],f=ease[kind||'io'];
                for(let t=a;t<(i===list.length-2?b+1:b);t++){
                    const k=b===a?1:f((t-a)/(b-a));
                    out[(t/20).toFixed(3)]=va.map((v,j)=>Math.round((v+(vb[j]-v)*k)*100)/100);
                }
            }
            return out;
        }
        function move(name,ticks,tracks,loop='once'){
            const pose={};
            for(const [bone,channels] of Object.entries(tracks)){
                pose[bone]={};
                for(const [channel,list] of Object.entries(channels)){
                    const full=list[0][0]===0?list:[[0,zero],...list];
                    pose[bone][channel]=track(full[full.length-1][0]<ticks?[...full,[ticks,zero]]:full);
                }
            }
            clip(name,ticks,pose,loop);
        }
        const TAU=2*Math.PI;
        // Breathing: the chest heaves, the head turns slowly, the claw twitches; the feet stay flat.
        clip('idle',80,{
            chest:{r:looped(4,STEP_TIME,t=>[3+2.5*Math.sin(TAU*t),2*Math.sin(TAU*t+.5),Math.sin(TAU*t)])},
            hips:{p:looped(4,STEP_TIME,t=>[0,-.3*Math.sin(TAU*t),0])},
            neck:{r:looped(4,STEP_TIME,t=>[4-2*Math.sin(TAU*t),14*Math.sin(TAU*t),0])},
            jaw:{r:looped(4,STEP_TIME,t=>[6+6*Math.max(0,Math.sin(2*TAU*t)),0,0])},
            shoulder_right:{r:looped(4,STEP_TIME,t=>[-4+2*Math.sin(TAU*t),0,4+1.5*Math.sin(TAU*t)])},
            forearm_right:{r:looped(4,STEP_TIME,t=>[-10-2*Math.sin(TAU*t),0,0])},
            shoulder_left:{r:looped(4,STEP_TIME,t=>[-2-Math.sin(TAU*t),0,-3-Math.sin(TAU*t)])},
            forearm_left:{r:looped(4,STEP_TIME,t=>[-14+3*Math.sin(TAU*t),0,0])},
            ...Object.fromEntries([0,1,2].map(i=>['digit_'+i+'_left',{r:looped(4,STEP_TIME,t=>[-8+6*Math.sin(2*TAU*t+i),0,0])}])),
            thigh_right:{r:looped(4,STEP_TIME,()=>[-6,0,3])},shin_right:{r:looped(4,STEP_TIME,()=>[10,0,0])},foot_right:{r:looped(4,STEP_TIME,()=>[-4,0,0])},
            thigh_left:{r:looped(4,STEP_TIME,t=>[-12+Math.sin(TAU*t),0,-2])},shin_left:{r:looped(4,STEP_TIME,t=>[16-Math.sin(TAU*t),0,0])},
            foot_left:{r:looped(4,STEP_TIME,()=>[-4,0,0])}},'loop');
        // A gait: the knee lifts in the swing, the foot stays flat while it bears the weight, the hips drop at each step
        // and sway over the standing leg, the chest twists against the hips, the heavy arm swings late.
        function gait(name,ticks,o){
            const len=ticks/20,pose={};
            const legs=[['left',0],['right',.5]];
            for(const [side,shift] of legs){
                const ph=t=>t+shift;
                const thigh=t=>-o.stride*Math.sin(TAU*ph(t));
                const swing=t=>Math.max(0,Math.cos(TAU*ph(t)));
                const shin=t=>o.knee+o.lift*Math.pow(swing(t),1.5);
                pose['thigh_'+side]={r:looped(len,STEP_TIME,t=>[thigh(t),0,side==='left'?-2:2])};
                pose['shin_'+side]={r:looped(len,STEP_TIME,t=>[shin(t),0,0])};
                pose['foot_'+side]={r:looped(len,STEP_TIME,t=>{const w=swing(t);return [-(thigh(t)+shin(t))*(1-w)-6*Math.cos(TAU*ph(t))*w,0,0];})};
            }
            pose.hips={p:looped(len,STEP_TIME,t=>[0,o.bob*Math.cos(2*TAU*t),0]),
                r:looped(len,STEP_TIME,t=>[o.lean*.3,0,o.sway*Math.sin(TAU*t)])};
            pose.chest={r:looped(len,STEP_TIME,t=>[o.lean+2*Math.cos(2*TAU*t),-o.twist*Math.sin(TAU*t),-3*Math.sin(TAU*t)])};
            pose.neck={r:looped(len,STEP_TIME,t=>[-o.lean*.6-2*Math.cos(2*TAU*t+.8),6*Math.sin(TAU*t),0])};
            pose.jaw={r:looped(len,STEP_TIME,t=>[o.jaw+3*Math.sin(2*TAU*t),0,0])};
            pose.shoulder_right={r:looped(len,STEP_TIME,t=>[o.heavyArm*Math.sin(TAU*(t+.5)-.5)-o.reach,0,6])};
            pose.forearm_right={r:looped(len,STEP_TIME,t=>[-14-6*Math.max(0,Math.sin(TAU*(t+.5)-1)),0,0])};
            pose.shoulder_left={r:looped(len,STEP_TIME,t=>[o.arm*Math.sin(TAU*t-.4),0,-4])};
            pose.forearm_left={r:looped(len,STEP_TIME,t=>[-18+8*Math.sin(TAU*t-.9),0,0])};
            clip(name,ticks,pose,'loop');
        }
        gait('walk',32,{stride:22,knee:6,lift:34,bob:1.1,sway:4,lean:5,twist:8,jaw:6,heavyArm:14,reach:0,arm:18});
        gait('hunt',18,{stride:32,knee:10,lift:48,bob:2,sway:6,lean:18,twist:12,jaw:16,heavyArm:30,reach:18,arm:34});
        const roarTicks=[0,8,16,22,28,34,40,46,52];
        const roar={chest:keys(roarTicks,[zero,[15,0,0],[-19,0,0],[-22,4,0],[-24,-4,0],[-20,4,0],[-18,-3,0],[-9,0,0],zero]),
            neck:keys(roarTicks,[zero,[13,0,0],[-13,-16,-6],[-16,28,8],[-12,-32,-9],[-15,30,8],[-10,-25,-6],[-8,12,3],zero]),
            jaw:keys(roarTicks,[zero,[3,0,0],[42,0,0],[51,0,0],[45,0,0],[51,0,0],[41,0,0],[25,0,0],zero])};
        for(const [side,s] of [['right',-1],['left',1]]){
            roar['shoulder_'+side]=keys([0,8,16,38,46,52],[zero,[-22,s*18,s*12],[-8,0,-s*74],[-10,s*8,-s*81],[0,0,-s*45],zero]);
            roar['forearm_'+side]=keys([0,8,16,40,52],[zero,[-41,0,0],[-9,s*8,-s*5],[-13,0,0],zero]);
            roar['thigh_'+side]=keys([0,8,16,40,52],[zero,[-18,0,-s*6],[6,0,-s*8],[5,0,-s*7],zero]);
            for(let i=0;i<3;i++)roar['digit_'+i+'_'+side]=keys([0,8,16,41,52],[zero,[-36,0,0],[10,0,(i-1)*9],[7,0,(i-1)*8],zero]);
        }
        clip('phase_roar',52,roar);
        // Strikes. The tick of the hit must match BehemothEntity.Strike: sweep 10, rake 10, slam 14, pounce 8, backhand 6.
        // Sweep: the weight goes back onto the right leg, the heavy arm swings round level with the chest, a step in.
        move('attack',24,{
            hips:{r:[[7,[0,14,0]],[9,[0,16,0]],[11,[0,-12,0],'in'],[15,[0,-16,0],'out']],p:[[7,[0,-.5,1]],[11,[0,-1.5,-1.5],'in'],[15,[0,-1.2,-1.2]]]},
            chest:{r:[[7,[-6,38,6]],[9,[-8,42,7]],[11,[10,-34,-6],'in'],[15,[8,-44,-8],'out']]},
            neck:{r:[[7,[0,-20,0]],[11,[8,20,0],'in'],[15,[6,24,0]]]},
            jaw:{r:[[7,[25,0,0]],[11,[38,0,0],'in'],[15,[20,0,0]]]},
            shoulder_right:{r:[[7,[-35,40,60]],[9,[-40,45,64]],[11,[-70,-40,20],'in'],[15,[-50,-70,10],'out']]},
            forearm_right:{r:[[7,[-50,0,0]],[11,[-8,0,0],'in'],[15,[-15,0,0]]]},
            hand_right:{r:[[7,[10,0,20]],[11,[-10,0,-10],'in']]},
            shoulder_left:{r:[[7,[-20,0,-20]],[11,[20,0,-10],'in'],[15,[14,0,-8]]]},
            thigh_right:{r:[[7,[8,0,4]],[11,[-20,0,0],'in'],[15,[-18,0,0]]]},shin_right:{r:[[11,[18,0,0]]]},foot_right:{r:[[7,[-8,0,0]],[11,[2,0,0]]]},
            thigh_left:{r:[[7,[-14,0,-2]],[11,[10,0,-2],'in']]},shin_left:{r:[[7,[16,0,0]],[11,[6,0,0]]]},foot_left:{r:[[7,[-2,0,0]],[11,[-16,0,0]]]}
        });
        // Rake: it rises a little, the claw goes up high, then rakes down across with a lunge onto the left leg.
        move('rake',22,{
            hips:{p:[[6,[0,1,1]],[11,[0,-2,-2],'in'],[15,[0,-1.6,-1.6]]]},
            chest:{r:[[6,[-14,-28,-6]],[9,[-16,-32,-7]],[11,[16,22,6],'in'],[15,[12,30,8],'out']]},
            neck:{r:[[6,[-10,10,0]],[11,[10,-10,0],'in']]},jaw:{r:[[6,[30,0,0]],[11,[42,0,0],'in'],[15,[18,0,0]]]},
            shoulder_left:{r:[[6,[-150,-20,-30]],[9,[-160,-25,-32]],[11,[-30,30,10],'in'],[15,[-10,40,14],'out']]},
            forearm_left:{r:[[6,[-30,0,0]],[11,[-5,0,0],'in']]},hand_left:{r:[[6,[-20,0,0]],[11,[25,0,0],'in']]},
            ...Object.fromEntries([0,1,2].map(i=>['digit_'+i+'_left',{r:[[6,[-30,0,(i-1)*15]],[11,[20,0,(i-1)*4],'in'],[15,[30,0,0]]]}])),
            shoulder_right:{r:[[6,[10,0,10]],[11,[-25,0,8],'in']]},
            thigh_left:{r:[[6,[-4,0,-2]],[11,[-24,0,-2],'in']]},shin_left:{r:[[11,[20,0,0],'in']]},foot_left:{r:[[11,[4,0,0]]]},
            thigh_right:{r:[[11,[12,0,2]]]},shin_right:{r:[[11,[8,0,0]]]},foot_right:{r:[[11,[-20,0,0]]]}
        });
        // Slam: up on its toes, both fists over the head, mouth open, then the whole weight comes down with the fists.
        move('slam',26,{
            hips:{p:[[10,[0,2,1]],[12,[0,2.2,1]],[14,[0,-3,-2],'in'],[18,[0,-3.2,-2]]]},
            chest:{r:[[10,[-26,0,0]],[12,[-28,0,0]],[14,[32,0,0],'in'],[18,[30,0,0]]]},
            neck:{r:[[10,[-20,0,0]],[14,[10,0,0],'in']]},jaw:{r:[[10,[45,0,0]],[14,[22,0,0],'in']]},
            shoulder_right:{r:[[10,[-170,10,10]],[12,[-175,10,12]],[14,[-40,0,8],'in'],[18,[-35,0,10]]]},
            shoulder_left:{r:[[10,[-165,-10,-10]],[12,[-170,-10,-12]],[14,[-40,0,-8],'in'],[18,[-35,0,-10]]]},
            forearm_right:{r:[[10,[-40,0,0]],[14,[-5,0,0],'in']]},forearm_left:{r:[[10,[-40,0,0]],[14,[-5,0,0],'in']]},
            thigh_right:{r:[[10,[4,0,2]],[14,[-22,0,8],'in'],[18,[-20,0,8]]]},shin_right:{r:[[10,[0,0,0]],[14,[40,0,0],'in'],[18,[38,0,0]]]},
            foot_right:{r:[[10,[-14,0,0]],[14,[-18,0,0],'in'],[18,[-18,0,0]]]},
            thigh_left:{r:[[10,[4,0,-2]],[14,[-22,0,-8],'in'],[18,[-20,0,-8]]]},shin_left:{r:[[10,[0,0,0]],[14,[40,0,0],'in'],[18,[38,0,0]]]},
            foot_left:{r:[[10,[-14,0,0]],[14,[-18,0,0],'in'],[18,[-18,0,0]]]}
        });
        // Pounce (the leap is given by the code at the start): a crouch, the body stretched in the air, a crushing landing.
        move('pounce',20,{
            hips:{p:[[2,[0,-2,0]],[6,[0,1,0],'out'],[8,[0,-2.5,-1],'in'],[12,[0,-2,-1]]]},
            chest:{r:[[2,[20,0,0]],[6,[-10,0,0],'out'],[8,[30,0,0],'in'],[12,[24,0,0]]]},
            neck:{r:[[2,[-10,0,0]],[6,[-20,0,0]],[8,[10,0,0],'in']]},jaw:{r:[[3,[40,0,0]],[8,[50,0,0]],[12,[20,0,0]]]},
            shoulder_right:{r:[[2,[20,0,10]],[6,[-120,0,10],'out'],[8,[-50,0,8],'in'],[12,[-40,0,8]]]},
            shoulder_left:{r:[[2,[20,0,-10]],[6,[-120,0,-10],'out'],[8,[-50,0,-8],'in'],[12,[-40,0,-8]]]},
            thigh_right:{r:[[2,[-30,0,0]],[6,[20,0,0],'out'],[8,[-35,0,0],'in'],[12,[-30,0,0]]]},
            shin_right:{r:[[2,[50,0,0]],[6,[10,0,0]],[8,[55,0,0],'in'],[12,[50,0,0]]]},
            foot_right:{r:[[2,[-20,0,0]],[6,[10,0,0]],[8,[-20,0,0],'in'],[12,[-20,0,0]]]},
            thigh_left:{r:[[2,[-30,0,0]],[6,[26,0,0],'out'],[8,[-35,0,0],'in'],[12,[-30,0,0]]]},
            shin_left:{r:[[2,[50,0,0]],[6,[12,0,0]],[8,[55,0,0],'in'],[12,[50,0,0]]]},
            foot_left:{r:[[2,[-20,0,0]],[6,[10,0,0]],[8,[-20,0,0],'in'],[12,[-20,0,0]]]}
        });
        // Backhand: the heavy arm crosses the chest, then flings out to the side; quick, for the frenzy.
        move('backhand',16,{
            hips:{r:[[3,[0,-10,0]],[6,[0,12,0],'in'],[9,[0,14,0]]]},
            chest:{r:[[3,[4,-30,-5]],[6,[8,34,8],'in'],[9,[6,40,9],'out']]},
            neck:{r:[[3,[0,-20,0]],[6,[0,15,0],'in']]},jaw:{r:[[3,[20,0,0]],[6,[34,0,0],'in']]},
            shoulder_right:{r:[[3,[-60,60,-30]],[6,[-50,-50,80],'in'],[9,[-35,-60,85],'out']]},
            forearm_right:{r:[[3,[-60,0,0]],[6,[-5,0,0],'in']]},
            shoulder_left:{r:[[3,[10,0,-12]],[6,[-14,0,-18],'in']]},
            thigh_right:{r:[[3,[6,0,2]],[6,[-10,0,4],'in']]},foot_right:{r:[[3,[-6,0,0]],[6,[10,0,0]]]}
        });
        // Death: it staggers back, the knees give way, it sways on its knees leaning on the heavy fist, then falls on
        // its face. It ends in the same pose as before, so the corpse and its box lie where they did.
        const deathTicks=50,deathEnd={root:{r:[84,5,8],p:[0,9,16]},chest:{r:[2,-4,3]},neck:{r:[-6,24,-7]},jaw:{r:[8,0,0]}};
        for(const [side,s] of [['right',-1],['left',1]]){
            deathEnd['shoulder_'+side]={r:[-16,9*s,-42*s]};deathEnd['forearm_'+side]={r:[-14,0,0]};
            deathEnd['thigh_'+side]={r:[3+s*12,0,-s*12]};deathEnd['shin_'+side]={r:[22-s*8,0,0]};
            for(let i=0;i<3;i++)deathEnd['digit_'+i+'_'+side]={r:[-3,0,(i-1)*4]};
        }
        const dying={
            root:{r:[[8,[-6,0,4]],[16,[0,0,2]],[24,[6,0,-3]],[32,[40,3,8],'in'],[40,[88,5,8],'in'],[deathTicks,deathEnd.root.r]],
                p:[[8,[0,0,0]],[16,[0,-6,0]],[24,[0,-6,0]],[32,[0,-4,6]],[40,[0,9,16],'in'],[deathTicks,deathEnd.root.p]]},
            hips:{r:[[8,[-8,-6,0]],[16,[-10,0,3]],[24,[-6,0,2]],[40,[0,0,0]]]},
            chest:{r:[[8,[-16,10,4]],[16,[12,-6,4]],[24,[20,8,4]],[32,[14,-4,6]],[40,[6,-6,5],'in'],[deathTicks,deathEnd.chest.r]]},
            neck:{r:[[8,[-20,-10,0]],[16,[10,8,0]],[24,[25,0,0]],[32,[-10,16,-6]],[40,[-8,26,-8],'in'],[deathTicks,deathEnd.neck.r]]},
            jaw:{r:[[8,[30,0,0]],[16,[14,0,0]],[24,[36,0,0]],[40,[12,0,0]],[deathTicks,deathEnd.jaw.r]]}
        };
        for(const [side,s] of [['right',-1],['left',1]]){
            const heavy=s<0;
            dying['shoulder_'+side]={r:[[8,[-30,0,-s*25]],[16,[-18,0,-s*20]],[24,[heavy?-40:-10,0,heavy?10:-s*30]],[32,[-30,6*s,-s*40]],
                [40,[-18,9*s,-s*44],'in'],[deathTicks,deathEnd['shoulder_'+side].r]]};
            dying['forearm_'+side]={r:[[8,[-20,0,0]],[16,[-30,0,0]],[24,[heavy?-20:-35,0,0]],[40,[-16,0,0]],[deathTicks,deathEnd['forearm_'+side].r]]};
            dying['thigh_'+side]={r:[[8,[heavy?-15:5,0,0]],[16,[-80,0,-s*6]],[24,[-82,0,-s*8]],[32,[-40,0,-s*10]],[40,[2+s*12,0,-s*12],'in'],
                [deathTicks,deathEnd['thigh_'+side].r]]};
            dying['shin_'+side]={r:[[8,[6,0,0]],[16,[100,0,0]],[24,[104,0,0]],[32,[80,0,0]],[40,[24-s*8,0,0],'in'],[deathTicks,deathEnd['shin_'+side].r]]};
            for(let i=0;i<3;i++)dying['digit_'+i+'_'+side]={r:[[8,[-20,0,0]],[24,[-30,0,(i-1)*6]],[40,[-4,0,(i-1)*4]],
                [deathTicks,deathEnd['digit_'+i+'_'+side].r]]};
        }
        move('dead',deathTicks,dying,'hold');
        const corpse={};
        for(const [part,channels] of Object.entries(deathEnd)){
            corpse[part]={};
            for(const [channel,value] of Object.entries(channels))corpse[part][channel]={0:value};
        }
        clip('corpse',1,corpse,'hold');
        return {projectName:'Мясник',seed:72483,res:256,visibleBox:[9,9,3.5],separateFaces:true,bones,animations};
    })();

    // Shared by the late clip rewrites: poses keyed in server ticks, eased, sampled every tick.
    // A pose is {bone: {r, p}}; a clip is a list of [tick, pose, easing] where every pose names the same bones.
    const TickClips = (() => {
        const ease = {
            io: x => x < .5 ? 4*x*x*x : 1 - Math.pow(-2*x + 2, 3)/2,
            in: x => x*x*x, out: x => 1 - Math.pow(1 - x, 3), lin: x => x,
            snap: x => 1 - Math.pow(1 - x, 5),
            back: x => 1 + 2.2*Math.pow(x - 1, 3) + 1.2*Math.pow(x - 1, 2)
        };
        function sample(keys, ticks) {
            const bones = {};
            for (const [, pose] of keys) for (const [bone, ch] of Object.entries(pose)) for (const c of Object.keys(ch)) {
                (bones[bone] ||= {})[c] = {};
            }
            for (const [bone, channels] of Object.entries(bones)) for (const c of Object.keys(channels)) {
                const value = pose => (pose[bone] && pose[bone][c]) || [0, 0, 0];
                for (let i = 0; i < keys.length - 1; i++) {
                    const [a, pa] = keys[i], [b, pb, kind] = keys[i + 1], f = ease[kind || 'io'];
                    const va = value(pa), vb = value(pb);
                    for (let t = a; t < (i === keys.length - 2 ? b + 1 : b); t++) {
                        const k = b === a ? 1 : f((t - a)/(b - a));
                        channels[c][(t/20).toFixed(3)] = va.map((v, j) => Math.round((v + (vb[j] - v)*k)*100)/100);
                    }
                }
                if (keys[keys.length - 1][0] > ticks) throw new Error('Key past the clip end');
            }
            return bones;
        }
        // Left-side values are given; the right side mirrors yaw, roll and the x offset.
        const flip = ([x, y, z], c) => c === 'p' ? [-x, y, z] : [x, -y, -z];
        function sided(left, right, names) {
            const out = {};
            for (const [part, bone] of Object.entries(names)) {
                if (left[part]) out[bone + 'left'] = left[part];
                const r = (right || left)[part];
                if (r) out[bone + 'right'] = Object.fromEntries(Object.entries(r).map(([c, v]) => [c, flip(v, c)]));
            }
            return out;
        }
        const merge = (...poses) => {
            const out = {};
            for (const pose of poses) for (const [bone, ch] of Object.entries(pose || {})) out[bone] = {...(out[bone] || {}), ...ch};
            return out;
        };
        return {sample, sided, merge};
    })();

    // 2026-11-29, owner's change: every Reaper clip but the idle redone (the idle kept on the owner's word).
    // Contacts match MindReaperEntity.Attack
    // (sweep 7; flurry 6, 16, 26, 36; cross_strike 9; charge_stab 3). Every attack ends in the guard pose (the idle's first frame), so the
    // idle takes over without a jump. Authoring axes (checked on the built rig): -X rotation swings a limb
    // forward, +Z rotation lifts a left limb outward, +Y on the body turns its front to the left.
    (() => {
        const {sample, sided, merge} = TickClips;
        const spec = SPECS.mind_reaper, P = 'animation.mind_reaper.';
        const names = {arm:'arm_', elbow:'elbow_', blade:'dorsal_blade_', low:'arm_lower_', wrist:'elbow_lower_',
            sickle:'ventral_blade_', leg:'leg_', shin:'shin_'};
        // A pose from the trunk and the left side (mirrored unless a right side is given).
        const pose = (trunk, left, right) => merge(trunk, sided(left, right, names));
        const r = (x, y = 0, z = 0) => ({r: [x, y, z]});
        // Owner's second pass: the earlier idle stays as it was (arms spread low, scythes out). Its first frame is the
        // guard every attack starts from and returns to, and the walk carries the same arms.
        const oldIdle = spec.animations[P + 'idle'];
        const first = bone => {
            const ch = oldIdle.bones[bone] && oldIdle.bones[bone].r;
            return ch ? r(...ch[Object.keys(ch).sort((x, y) => x - y)[0]]) : r(0);
        };
        const GUARD_ARMS = Object.fromEntries(['arm', 'elbow', 'blade', 'low', 'wrist', 'sickle']
            .map(part => [part, first(names[part] + 'left')]));
        const GUARD_LEGS = {leg:first('leg_left'), shin:first('shin_left')};
        const GUARD = pose({root:{p:[0, 0, 0]}, body:first('body'), head:first('head')}, {...GUARD_ARMS, ...GUARD_LEGS});
        const clip = (name, ticks, keys, loop = 'once') => {
            spec.animations[P + name] = {length: ticks/20, loop, bones: sample(keys, ticks)};
        };
        const loopClip = (name, seconds, fn, loop = 'loop') => {
            const bones = {};
            for (let i = 0; i <= Math.round(seconds/STEP_TIME); i++) {
                const t = Math.min(1, i*STEP_TIME/seconds), frame = fn(t);
                for (const [bone, ch] of Object.entries(frame)) for (const [c, v] of Object.entries(ch)) {
                    ((bones[bone] ||= {})[c] ||= {})[(t*seconds).toFixed(3)] = v.map(n => Math.round(n*100)/100);
                }
            }
            spec.animations[P + name] = {length: seconds, loop, bones};
        };
        const sin = t => Math.sin(2*Math.PI*t);
        const add = (base, extra) => base.map((v, i) => v + (extra[i] || 0));

        // walk: a fast stalking gait on bent knees; the arms keep the idle spread and sway a little with the stride
        loopClip('walk', .6, t => {
            const side = s => {
                const ph = t + (s < 0 ? .5 : 0);
                const swing = sin(ph), lift = Math.max(0, Math.sin(2*Math.PI*ph - 1.2));
                const sway = (v, k) => r(v.r[0] + k, v.r[1], v.r[2]);
                return {...GUARD_ARMS, arm:sway(GUARD_ARMS.arm, -8*swing), low:sway(GUARD_ARMS.low, 8*swing),
                    blade:sway(GUARD_ARMS.blade, 3*sin(ph*2)), leg:r(-22 + 32*swing, 0, 5), shin:r(26 + 48*lift, 0, 0)};
            };
            return pose({root:{p:[0, -.6 + .7*Math.abs(Math.cos(2*Math.PI*t)), 0]}, body:r(12 + 2*sin(t*2 + .2), 5*sin(t), 2*sin(t)),
                head:r(-12 - 2*sin(t*2), -4*sin(t), 0)}, side(1), side(-1));
        });

        // sweep (hit at 7): it braces wide, coils the waist away, then the torso spins a full turn on the hips with all
        // four scythes thrown out flat
        const WIDE = {arm:r(-8, 0, 88), elbow:r(0, 0, 0), blade:r(-16, 0, 0), low:r(10, 0, 74), wrist:r(-6), sickle:r(-20, 0, 6),
            leg:r(-14, 0, 22), shin:r(30)};
        const BRACE = {root:{p:[0, -.4, 0]}, body:r(4), head:r(-6)};
        clip('sweep', 22, [
            [0, GUARD],
            [4, pose({...BRACE, body:r(6, -58, 0), head:r(-6, 30, 0)}, {...WIDE, arm:r(10, 30, 70), low:r(20, 30, 60)}), 'out'],
            [5, pose({...BRACE, body:r(6, -64, 0), head:r(-6, 34, 0)}, {...WIDE, arm:r(12, 34, 70), low:r(22, 34, 60)})],
            [7, pose({...BRACE, body:r(4, 140, 0), head:r(-6, -20, 0)}, {...WIDE, arm:r(-14, -20, 92)}), 'in'],
            [13, pose({...BRACE, body:r(4, 330, 0), head:r(-6, -10, 0)}, WIDE), 'out'],
            [16, pose({...BRACE, body:r(6, 356, 0), head:r(-8)}, {...WIDE, arm:r(-30, 0, 60), low:r(-6, 0, 50)})],
            [22, merge(GUARD, {body:r(10, 360, 0)})]
        ]);

        // flurry (hits at 6, 16, 26, 36): upper left, lower right, upper right, lower left, the waist driving each cut
        {
            const raise = {arm:r(-160, -10, 40), elbow:r(-40, 0, 0), blade:r(-30, 0, 10)};
            const cutUp = {arm:r(-46, 30, -6), elbow:r(-10, 0, 0), blade:r(-6, 0, -10)};
            const lowBack = {low:r(42, -20, 66), wrist:r(-10, 0, 0), sickle:r(10, 0, 30)};
            const cutLow = {low:r(-86, 30, 4), wrist:r(-14), sickle:r(-10, 0, -20)};
            const L = {...GUARD_ARMS, ...GUARD_LEGS};
            const step = (s, d) => ({leg:r(-20 - 14*d, 0, 6), shin:r(34 + 10*d)});
            const trunk = (yaw, lean = 10) => ({root:{p:[0, -.1, 0]}, body:r(lean, yaw, -yaw*.12), head:r(-10, -yaw*.6, 0)});
            const keys = [[0, GUARD]];
            const cuts = [[6, 'left', 'up'], [16, 'right', 'low'], [26, 'right', 'up'], [36, 'left', 'low']];
            for (const [hit, side, tier] of cuts) {
                const s = side === 'left' ? 1 : -1;
                const wind = tier === 'up' ? raise : lowBack, cut = tier === 'up' ? cutUp : cutLow;
                const mine = (extra) => ({...L, ...extra});
                const sidesOf = (a, b) => s > 0 ? [a, b] : [b, a];
                const [lw, rw] = sidesOf(mine({...wind, ...step(s, 0)}), mine(step(-s, 1)));
                const [lc, rc] = sidesOf(mine({...cut, ...step(s, 1)}), mine(step(-s, 0)));
                keys.push([hit - 4, pose(trunk(28*s, 6), lw, rw), 'out'],
                    [hit, pose(trunk(-24*s, 16), lc, rc), 'snap'],
                    [hit + 3, pose(trunk(-28*s, 15), lc, rc), 'out']);
            }
            keys.push([45, GUARD]);
            clip('flurry', 45, keys);
        }

        // cross_strike (hit at 9): the upper scythes are drawn back, then both drive straight forward while the lower
        // pair scissor shut beneath them; it lunges a step on the left foot
        {
            const drawn = pose({root:{p:[0, .6, 2]}, body:r(-8), head:r(4)},
                {arm:r(30, -10, 22), elbow:r(-110, 0, 0), blade:r(-20), low:r(-10, 0, 70), wrist:r(-20), sickle:r(-30, 0, 20),
                    leg:r(-30, 0, 6), shin:r(46)},
                {arm:r(30, -10, 22), elbow:r(-110, 0, 0), blade:r(-20), low:r(-10, 0, 70), wrist:r(-20), sickle:r(-30, 0, 20),
                    leg:r(-8, 0, 6), shin:r(30)});
            const drive = pose({root:{p:[0, -.8, -4]}, body:r(26), head:r(-24)},
                {arm:r(-104, 14, 4), elbow:r(-6), blade:r(-6), low:r(-60, 26, -16), wrist:r(-10), sickle:r(-20, 0, -26),
                    leg:r(-52, 0, 6), shin:r(56)},
                {arm:r(-104, 14, 4), elbow:r(-6), blade:r(-6), low:r(-54, 26, -20), wrist:r(-10), sickle:r(-20, 0, -26),
                    leg:r(24, 0, 6), shin:r(24)});
            clip('cross_strike', 21, [[0, GUARD], [6, drawn, 'out'], [9, drive, 'snap'], [12, drive], [21, GUARD]]);
        }

        // charge: down into a sprinter's crouch with the scythes swept back like fins, a two-stride sprint loop,
        // then all four points thrown forward (hit at 3)
        const FINS = {arm:r(58, 0, 22), elbow:r(18), blade:r(14), low:r(46, 0, 34), wrist:r(10), sickle:r(16, 0, 10)};
        const CROUCH = pose({root:{p:[0, -.8, 0]}, body:r(30), head:r(-28)}, {...FINS, leg:r(-50, 0, 6), shin:r(86)},
            {...FINS, leg:r(-14, 0, 6), shin:r(58)});
        clip('charge_ready', 8, [[0, GUARD], [3, merge(CROUCH, {body:r(20), root:{p:[0, -.6, 1]}}), 'out'], [8, CROUCH]], 'hold');
        loopClip('charge_run', 1, t => {
            const side = s => {
                const ph = 2*t + (s < 0 ? .5 : 0), swing = sin(ph), lift = Math.max(0, Math.sin(2*Math.PI*ph - 1.1));
                return {...FINS, arm:r(58 + 6*sin(ph), 0, 22 + 3*sin(2*ph)), low:r(46 - 6*sin(ph), 0, 34),
                    leg:r(-26 + 50*swing, 0, 5), shin:r(34 + 70*lift)};
            };
            return pose({root:{p:[0, -2.4 + 1.4*Math.abs(Math.cos(2*Math.PI*2*t)), 0]}, body:r(32 + 3*sin(4*t), 0, 3*sin(2*t)),
                head:r(-30 - 3*sin(4*t))}, side(1), side(-1));
        }, 'once');
        {
            const run = pose({root:{p:[0, -2.4, 0]}, body:r(32), head:r(-30)}, {...FINS, leg:r(-26, 0, 5), shin:r(34)});
            const stab = pose({root:{p:[0, -2.2, -5]}, body:r(34), head:r(-34)},
                {arm:r(-112, 10, 6), elbow:r(-4), blade:r(-4), low:r(-96, 18, -6), wrist:r(-8), sickle:r(-8, 0, -12),
                    leg:r(-58, 0, 6), shin:r(64)},
                {arm:r(-112, 10, 6), elbow:r(-4), blade:r(-4), low:r(-96, 18, -6), wrist:r(-8), sickle:r(-8, 0, -12),
                    leg:r(30, 0, 6), shin:r(30)});
            clip('charge_stab', 13, [[0, run], [3, stab, 'snap'], [6, stab], [13, GUARD]]);
        }

        // death: hit backward, the knees give, it drops kneeling and falls on its face with the scythes splayed
        {
            const end = pose({root:{r:[88, 0, 5], p:[0, 4, 15]}, body:r(-6, 8, 4), head:r(14, -24, 8)},
                {arm:r(14, 0, 44), elbow:r(12), blade:r(6), low:r(10, 0, 34), wrist:r(8), sickle:r(4),
                    leg:r(-6, 0, 10), shin:r(14)},
                {arm:r(22, -10, 74), elbow:r(-14), blade:r(10), low:r(6, 0, 62), wrist:r(14), sickle:r(0, 0, 10),
                    leg:r(4, 0, 8), shin:r(22)});
            const recoil = pose({root:{p:[0, -1, 1]}, body:r(-18, 10, 0), head:r(20, -10, 0)},
                {arm:r(-40, 0, 60), elbow:r(10), blade:r(-30), low:r(10, 0, 70), wrist:r(-10), sickle:r(-20),
                    leg:r(-10, 0, 6), shin:r(20)});
            const kneel = pose({root:{p:[0, -4.6, 1]}, body:r(20, 6, 4), head:r(22, 10, 0)},
                {arm:r(-50, 0, 24), elbow:r(-10), blade:r(0), low:r(-20, 0, 60), wrist:r(-20), sickle:r(-10),
                    leg:r(-12, 0, 8), shin:r(96)});
            const keys = [[0, GUARD], [3, recoil, 'out'], [9, kneel, 'in'], [12, merge(kneel, {body:r(26, 6, 4)})],
                [19, merge(end, {root:{r:[91, 0, 5], p:[0, 5.6, 15]}}), 'in'], [23, end, 'out']];
            spec.animations[P + 'dead'] = {length: 23/20, loop: 'hold', bones: sample(keys, 23)};
        }
    })();

    // Place the siege gun in the right hand and reflect its keyed poses with the chassis.
    {
        const heavy = SPECS.mind_gatling;
        const reflect = ([x,y,z]) => [-x,y,z];
        for (const bone of heavy.bones) {
            bone.pivot = reflect(bone.pivot);
            bone.cubes = bone.cubes.map(cube => {
                const reflected = mirror(cube);
                delete reflected.share;
                return reflected;
            });
        }
        for (const animation of Object.values(heavy.animations)) {
            for (const channels of Object.values(animation.bones)) {
                for (const [channel,frames] of Object.entries(channels)) {
                    for (const [t,[x,y,z]] of Object.entries(frames)) {
                        frames[t] = channel === 'r' ? [x,-y,-z] : channel === 'p' ? [-x,y,z] : [x,y,z];
                    }
                }
            }
        }
    }

    // 2026-11-29, owner's change (third pass): the heavy's sword cut rises from its left hip (the sword side) to
    // high just right of its head. It sinks on bent knees with the blade low and back at the left hip, holds a beat,
    // then steps in, passes the point before its chest at the contact (tick 10, MindRangedEntity.swordImpact) and
    // finishes overhead. Blade tip, checked on the built rig: start beside the left hip, contact before the chest,
    // finish about 7 px right of the head's centre line and 19 px over it. Authored after the reflection above, on the
    // final rig: -X swings a limb forward, +Z brings the sword arm across the chest, +Y on the body brings the sword
    // shoulder forward.
    {
        const {sample} = TickClips;
        const r = (x, y = 0, z = 0) => ({r: [x, y, z]});
        const rest = {root:{p:[0, 0, 0]}, body:r(0), head:r(0), arm_left:r(0), elbow_left:r(0), sword:r(0),
            arm_right:r(0), elbow_right:r(0), leg_left:r(0), shin_left:r(0), leg_right:r(0), shin_right:r(0)};
        const pose = extra => ({...rest, ...extra});
        const drawn = pose({root:{p:[0, -1.6, 1]}, body:r(10, -28, 6), head:r(-6, 20, 0),
            arm_left:r(30, 0, -34), elbow_left:r(-16), sword:r(-20, 0, 0),
            arm_right:r(-14, 0, 10), elbow_right:r(-10),
            leg_left:r(-14, 0, -4), shin_left:r(26), leg_right:r(-22, 0, 4), shin_right:r(32)});
        const coiled = pose({...drawn, root:{p:[0, -2, 1.2]}, body:r(12, -32, 7), arm_left:r(36, 0, -38), elbow_left:r(-20)});
        const cut = pose({root:{p:[0, -.8, -2.5]}, body:r(0, 10, -2), head:r(-10, -6, 0),
            arm_left:r(-95, 0, 10), elbow_left:r(-10), sword:r(0, 0, 40),
            arm_right:r(22, 0, -6), elbow_right:r(-8),
            leg_left:r(-32, 0, -3), shin_left:r(24), leg_right:r(18, 0, 4), shin_right:r(10)});
        const through = pose({...cut, root:{p:[0, -.4, -3]}, body:r(-10, 20, -4), head:r(-18, -10, 0),
            arm_left:r(-150, 0, 10), elbow_left:r(-20), sword:r(0, 0, 110)});
        const keys = [[0, rest], [7, drawn, 'out'], [8, coiled, 'lin'], [10, cut, 'in'], [13, through, 'out'],
            [16, through], [24, rest]];
        SPECS.mind_gatling.animations['animation.mind_gatling.sword'] = {length: 24/20, bones: sample(keys, 24)};
    }

    window.RebirthModels = {build, save, SPECS, coplanarFaces, checkAll};
})();
