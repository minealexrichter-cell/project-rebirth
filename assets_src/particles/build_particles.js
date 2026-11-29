// The textures of the mod's own particles (core/ModParticles) and their particles/*.json lists.
// Usage: node assets_src/particles/build_particles.js
// Pixel art with whole, opaque-edged pixels: 16x16 frames, alpha only where the shape fades out.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const ROOT = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projectrebirth');
const S = 16;

function crc32(buf) {
    let c, table = [];
    for (let n = 0; n < 256; n++) {
        c = n;
        for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
        table[n] = c >>> 0;
    }
    let r = 0xffffffff;
    for (const v of buf) r = table[(r ^ v) & 255] ^ (r >>> 8);
    return (r ^ 0xffffffff) >>> 0;
}

function png(pixels) {
    const raw = Buffer.alloc((S * 4 + 1) * S);
    for (let y = 0; y < S; y++) {
        raw[y * (S * 4 + 1)] = 0;
        for (let x = 0; x < S; x++) {
            const [r, g, b, a] = pixels[y * S + x];
            raw.set([r, g, b, a], y * (S * 4 + 1) + 1 + x * 4);
        }
    }
    const chunk = (type, data) => {
        const len = Buffer.alloc(4);
        len.writeUInt32BE(data.length);
        const body = Buffer.concat([Buffer.from(type), data]);
        const crc = Buffer.alloc(4);
        crc.writeUInt32BE(crc32(body));
        return Buffer.concat([len, body, crc]);
    };
    const head = Buffer.alloc(13);
    head.writeUInt32BE(S, 0);
    head.writeUInt32BE(S, 4);
    head[8] = 8;
    head[9] = 6;
    return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head),
        chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

/** A frame from a function of the distance to the middle (0 at the centre, 1 at the edge) and the angle. */
function frame(fn) {
    const out = [];
    for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
        const dx = x + 0.5 - S / 2, dy = y + 0.5 - S / 2;
        out.push(fn(Math.hypot(dx, dy) / (S / 2), Math.atan2(dy, dx), x, y) || [0, 0, 0, 0]);
    }
    return out;
}

const step = v => Math.round(Math.max(0, Math.min(1, v)) * 4) / 4;   // alpha in four whole steps, no smooth gradients
const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));
const WHITE = [255, 248, 230], YELLOW = [255, 214, 120], ORANGE = [255, 120, 40], RED = [230, 34, 46], DARK = [120, 12, 20];

const sets = {
    // a hot spark: white core, red rim, smaller every frame
    charge_mote: [0, 1, 2, 3].map(i => frame(d => {
        const r = 0.55 - i * 0.1;
        if (d > r) return null;
        const t = d / r;
        return [...(t < 0.35 ? WHITE : t < 0.7 ? ORANGE : RED), 255];
    })),
    // the blast: a white-hot disc that opens into a ragged ring of fire and burns out
    cannon_blast: [0, 1, 2, 3, 4, 5].map(i => frame((d, a) => {
        const ring = 0.25 + i * 0.13, width = 0.22 + i * 0.03, rag = 0.06 * Math.sin(a * 7 + i);
        const off = Math.abs(d - ring - rag);
        if (i < 2 && d < ring) return [...(d < ring * 0.6 ? WHITE : YELLOW), 255];
        if (off > width) return null;
        const t = off / width + i * 0.08;
        const colour = t < 0.3 ? YELLOW : t < 0.6 ? ORANGE : t < 0.85 ? RED : DARK;
        return [...colour, Math.round(255 * step(1.15 - t * 0.6 - i * 0.07))];
    })),
    // heavy smoke: a lumpy grey puff (tinted per particle), thinner every frame
    heavy_smoke: [0, 1, 2, 3].map(i => frame((d, a, x, y) => {
        const edge = 0.78 + 0.12 * Math.sin(a * 5 + i * 1.7) + 0.06 * Math.cos(a * 9 - i);
        if (d > edge) return null;
        const shade = 200 + ((x * 7 + y * 13 + i * 5) % 5) * 11;
        return [shade, shade, shade, Math.round(255 * step(1 - i * 0.2 - d * 0.35))];
    })),
    // the launch flame: a jet of fire licking out, cooling to red
    launch_flame: [0, 1, 2, 3].map(i => frame((d, a) => {
        const lick = 0.65 + 0.2 * Math.sin(a * 4 + i * 2.1) - i * 0.06;
        if (d > lick) return null;
        const t = d / lick + i * 0.12;
        return [...(t < 0.3 ? WHITE : t < 0.55 ? YELLOW : t < 0.8 ? ORANGE : RED), Math.round(255 * step(1.1 - t * 0.5))];
    }))
};

fs.mkdirSync(path.join(ROOT, 'textures', 'particle'), {recursive: true});
fs.mkdirSync(path.join(ROOT, 'particles'), {recursive: true});
for (const [name, frames] of Object.entries(sets)) {
    const textures = frames.map((pixels, i) => {
        fs.writeFileSync(path.join(ROOT, 'textures', 'particle', name + '_' + i + '.png'), png(pixels));
        return 'projectrebirth:' + name + '_' + i;
    });
    fs.writeFileSync(path.join(ROOT, 'particles', name + '.json'), JSON.stringify({textures}, null, 2) + '\n');
}
// the ball of red energy of the Calamity's main cannon (client/render/CalamityOrbRenderer draws it twice, turning):
// a white-hot core, a pink and red body, a ragged dark-red glow with tongues round it
const PINK = [255, 140, 150];
fs.writeFileSync(path.join(ROOT, 'textures', 'entity', 'mind_calamity_orb.png'), png(frame((d, a) => {
    const edge = 0.82 + 0.16 * Math.sin(a * 6) * Math.cos(a * 3 + 1);
    if (d > edge) return null;
    if (d < 0.22) return [...WHITE, 255];
    if (d < 0.38) return [...PINK, 255];
    if (d < 0.58) return [...RED, 255];
    // whole pixels to the very edge: half-clear red reads as a grey haze against the sky
    const t = (d - 0.58) / Math.max(0.05, edge - 0.58);
    return [...(t < 0.55 ? RED : [176, 16, 28]), 255];
})));
console.log(Object.entries(sets).map(([n, f]) => n + ' ' + f.length).join(', '));
