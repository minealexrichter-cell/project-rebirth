// 1.10.0, block G: the models of the weapon modifications and of their blueprints (node, no Blockbench).
// Each modification is an item model made of boxes (models/item/<id>.json): the same model is its icon and the part drawn on a
// weapon (client/render/WeaponRenderer, at the bone mod_<slot>, display "none"). Its anchor is the point 8,8,8: a sight
// stands on it, a barrel part goes forward from it (-Z), a magazine part and an underbarrel part hang down from it. Sized
// for the rifles of power armor; the renderer makes them smaller on the survivors' weapons.
// All parts share one palette texture (textures/item/weapon_mod/parts.png): a row per colour, a column per side of a box
// (top lighter, bottom darker), with a little noise, so that boxes read as shapes.
// Run: node blockbench/tools/build_weapon_mods.js
const fs = require('fs');
const zlib = require('zlib');
const ROOT = 'E:/Projects/Project-Rebirth-mod/';
const ASSETS = ROOT + 'src/main/resources/assets/projectrebirth/';

// ---------------------------------------------------------------- PNG

const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
function crc(buf) { let c = 0xffffffff; for (const b of buf) c = CRC[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; }
function chunk(type, data) { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([len, td, c]); }
function png(px, w, h) {
    const raw = Buffer.alloc((w * 4 + 1) * h);
    for (let y = 0; y < h; y++) { raw[y * (w * 4 + 1)] = 0; px.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4); }
    const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
    return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}
function random(seed) { let s = seed >>> 0; return () => { s = (s * 1664525 + 1013904223) >>> 0; return s / 4294967296; }; }
const hex = c => [parseInt(c.slice(1, 3), 16), parseInt(c.slice(3, 5), 16), parseInt(c.slice(5, 7), 16)];

// ---------------------------------------------------------------- palette texture

// a row each; glowing colours (lenses) keep their light on every side
const COLOURS = {
    dark: '#33383d', steel: '#7d858c', rubber: '#1d2024', olive: '#5c663d',
    glass: '#5fb7d8', red: '#e0322a', amber: '#e0a020', light: '#fff2c0'
};
const ROWS = Object.keys(COLOURS);
const SIDES = {up: [0, 1.25], north: [1, 1.0], south: [1, 1.0], east: [2, 0.85], west: [2, 0.85], down: [3, 0.6]};
const GLOW = new Set(['glass', 'red', 'light']);

function paletteTexture() {
    const W = 32, H = 32, px = Buffer.alloc(W * H * 4), rand = random(7177);
    ROWS.forEach((name, row) => {
        const base = hex(COLOURS[name]);
        for (let col = 0; col < 4; col++) {
            const light = GLOW.has(name) ? 1.0 : [1.25, 1.0, 0.85, 0.6][col];
            for (let y = 0; y < 4; y++) for (let x = 0; x < 4; x++) {
                const noise = 1 + (rand() - 0.5) * (GLOW.has(name) ? 0.04 : 0.12);
                // a lighter top edge and a darker bottom edge on the sides: a bevel
                const edge = col !== 0 && col !== 3 ? (y === 0 ? 1.12 : y === 3 ? 0.88 : 1.0) : 1.0;
                const i = ((row * 4 + y) * W + col * 4 + x) * 4;
                for (let k = 0; k < 3; k++) px[i + k] = Math.max(0, Math.min(255, Math.round(base[k] * light * noise * edge)));
                px[i + 3] = 255;
            }
        }
    });
    return png(px, W, H);
}

// ---------------------------------------------------------------- models

/** A box from..to in pixels of one colour. */
const B = (from, to, colour) => ({from, to, colour});

function element(box) {
    const row = ROWS.indexOf(box.colour);
    if (row < 0) throw new Error('Unknown colour ' + box.colour);
    const faces = {};
    for (const [side, [col]] of Object.entries(SIDES)) {
        faces[side] = {uv: [col * 2 + 0.25, row * 2 + 0.25, col * 2 + 1.75, row * 2 + 1.75], texture: '#parts'};
    }
    return {from: box.from, to: box.to, faces};
}

// the anchor is 8,8,8; -Z is forward along the barrel
const MODS = {
    collimator_sight: [
        B([7, 8, 5], [9, 9, 11], 'dark'),
        B([6.5, 9, 6], [9.5, 10, 10.5], 'dark'),
        B([6.5, 10, 7.5], [7, 13, 9], 'dark'),
        B([9, 10, 7.5], [9.5, 13, 9], 'dark'),
        B([6.5, 13, 7.5], [9.5, 13.5, 9], 'dark'),
        B([7, 10, 8.2], [9, 13, 8.3], 'glass'),
        B([7.75, 10, 9.5], [8.25, 10.5, 10], 'red')
    ],
    optical_sight: [
        B([7.25, 8, 5], [8.75, 10, 6], 'dark'),
        B([7.25, 8, 10], [8.75, 10, 11], 'dark'),
        B([7, 10, 3], [9, 12, 13], 'rubber'),
        B([6.5, 9.5, 1], [9.5, 12.5, 3], 'rubber'),
        B([6.75, 9.75, 13], [9.25, 12.25, 15], 'rubber'),
        B([7.5, 12, 7.5], [8.5, 13, 8.5], 'steel'),
        B([9, 10.5, 7.5], [10, 11.5, 8.5], 'steel'),
        B([7, 10, 0.9], [9, 12, 1], 'glass')
    ],
    thermal_sight: [
        B([7.25, 8, 5], [8.75, 9.5, 6], 'dark'),
        B([7.25, 8, 10], [8.75, 9.5, 11], 'dark'),
        B([6.5, 9.5, 4], [9.5, 13, 13], 'olive'),
        B([7, 10, 2.5], [9, 12.5, 4], 'dark'),
        B([7.25, 10.25, 2.4], [8.75, 12.25, 2.5], 'red'),
        B([6.75, 9.75, 13], [9.25, 12.75, 15], 'rubber'),
        B([9.5, 11, 8], [10.5, 12, 10], 'steel'),
        B([7.5, 13, 6], [8.5, 13.5, 11], 'dark')
    ],
    compensator: [
        B([6.75, 6.75, 3], [9.25, 9.25, 8], 'dark'),
        B([6.5, 6.5, 2.5], [9.5, 9.5, 3], 'steel'),
        B([7.25, 9.25, 4], [8.75, 9.4, 5], 'rubber'),
        B([7.25, 9.25, 6], [8.75, 9.4, 7], 'rubber'),
        B([6.6, 7.5, 4], [6.75, 8.5, 7], 'rubber'),
        B([9.25, 7.5, 4], [9.4, 8.5, 7], 'rubber')
    ],
    suppressor: [
        B([6.5, 6.5, -3.5], [9.5, 9.5, 6], 'rubber'),
        B([6.25, 6.25, 6], [9.75, 9.75, 8], 'dark'),
        B([6.25, 6.25, -4.5], [9.75, 9.75, -3.5], 'dark'),
        B([7.5, 7.5, -4.6], [8.5, 8.5, -4.5], 'rubber'),
        B([6.4, 6.4, 1], [9.6, 9.6, 1.5], 'dark')
    ],
    extended_barrel: [
        B([7.25, 7.25, -4], [8.75, 8.75, 8], 'steel'),
        B([6.75, 6.75, -6], [9.25, 9.25, -4], 'dark'),
        B([7, 7, 2], [9, 9, 3], 'dark'),
        B([7.75, 8.75, -5.5], [8.25, 10, -4.5], 'dark')
    ],
    extended_magazine: [
        B([7, 2, 6.25], [9, 8, 9.75], 'dark'),
        B([6.75, 1.25, 6], [9.25, 2, 10], 'olive'),
        B([6.9, 4, 6.5], [7, 7, 9.5], 'steel'),
        B([9, 4, 6.5], [9.1, 7, 9.5], 'steel')
    ],
    quick_magazine: [
        B([6.75, 7, 6.5], [9.25, 8, 9.5], 'amber'),
        B([7.5, 5.5, 7.25], [8.5, 7, 7.75], 'rubber'),
        B([7.5, 5, 7.25], [8.5, 5.5, 8.75], 'rubber')
    ],
    weapon_flashlight: [
        B([7.5, 7, 5], [8.5, 8, 10], 'dark'),
        B([6.75, 4.5, 3.5], [9.25, 7, 11], 'dark'),
        B([6.5, 4.25, 2], [9.5, 7.25, 3.5], 'steel'),
        B([7, 4.75, 1.9], [9, 6.75, 2], 'light'),
        B([7.75, 3.75, 9], [8.25, 4.5, 10], 'rubber')
    ],
    laser_sight: [
        B([7.5, 7, 5], [8.5, 8, 10], 'dark'),
        B([6.75, 5, 4], [9.25, 7, 10], 'olive'),
        B([7.5, 5.5, 3.5], [8.5, 6.5, 4], 'red'),
        B([9.25, 5.5, 6], [9.5, 6.5, 8], 'steel')
    ],
    underbarrel_grenade_launcher: [
        B([7.5, 7, 3], [8.5, 8, 12], 'dark'),
        B([6.5, 3.5, -1.5], [9.5, 7, 10], 'dark'),
        B([6.25, 3.25, -2.5], [9.75, 7.25, -1.5], 'steel'),
        B([7.25, 4.25, -2.6], [8.75, 6.25, -2.5], 'rubber'),
        B([7.5, 1.5, 9], [8.5, 3.5, 9.5], 'steel'),
        B([7.25, 0.5, 10], [8.75, 3.5, 12.5], 'olive')
    ]
};

// ---------------------------------------------------------------- display (icons in windows, on the ground, in hand)

const rad = d => d * Math.PI / 180;
function rotate([x, y, z], [rx, ry, rz]) {
    // as the game applies an item transform: the matrix Rx * Ry * Rz (JOML rotationXYZ), so a point turns about Z first
    let [a, b, c] = [x, y, z];
    [a, b] = [a * Math.cos(rad(rz)) - b * Math.sin(rad(rz)), a * Math.sin(rad(rz)) + b * Math.cos(rad(rz))];
    [a, c] = [a * Math.cos(rad(ry)) + c * Math.sin(rad(ry)), -a * Math.sin(rad(ry)) + c * Math.cos(rad(ry))];
    [b, c] = [b * Math.cos(rad(rx)) - c * Math.sin(rad(rx)), b * Math.sin(rad(rx)) + c * Math.cos(rad(rx))];
    return [a, b, c];
}

/** A view of the part centred in the slot and as big as fits. */
function view(boxes, rotation, fit) {
    const lo = [99, 99, 99], hi = [-99, -99, -99];
    for (const b of boxes) for (let i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], b.from[i]); hi[i] = Math.max(hi[i], b.to[i]); }
    const centre = [0, 1, 2].map(i => (lo[i] + hi[i]) / 2 - 8);
    const size = Math.max(...[0, 1, 2].map(i => hi[i] - lo[i]));
    const scale = Math.min(1.6, fit / size);
    const moved = rotate(centre, rotation).map(v => -v * scale);
    const r2 = v => Math.round(v * 100) / 100;
    return {rotation, translation: moved.map(r2), scale: [r2(scale), r2(scale), r2(scale)]};
}

function model(boxes) {
    return {
        textures: {parts: 'projectrebirth:item/weapon_mod/parts', particle: 'projectrebirth:item/weapon_mod/parts'},
        elements: boxes.map(element),
        display: {
            gui: view(boxes, [25, -135, 0], 14),
            ground: view(boxes, [0, 0, 0], 6),
            fixed: view(boxes, [0, 90, 0], 12),
            thirdperson_righthand: view(boxes, [0, 90, 0], 6),
            thirdperson_lefthand: view(boxes, [0, 90, 0], 6),
            firstperson_righthand: view(boxes, [0, 100, 10], 8),
            firstperson_lefthand: view(boxes, [0, 100, 10], 8)
        }
    };
}

// ---------------------------------------------------------------- blueprint icon (16x16): a rolled sheet of blue drawing paper

function blueprintTexture() {
    const W = 16, H = 16, px = Buffer.alloc(W * H * 4), rand = random(9311);
    const set = (x, y, c) => { const [r, g, b] = hex(c), i = (y * W + x) * 4; px[i] = r; px[i + 1] = g; px[i + 2] = b; px[i + 3] = 255; };
    for (let y = 2; y < 14; y++) for (let x = 2; x < 14; x++) {
        const shade = rand() < 0.15 ? '#2a5fa8' : '#2f69b8';
        set(x, y, shade);
    }
    for (let x = 2; x < 14; x++) { set(x, 2, '#5c8fd6'); set(x, 13, '#1d467f'); }
    for (let y = 2; y < 14; y++) { set(2, y, '#5c8fd6'); set(13, y, '#1d467f'); }
    // the roll at the top
    for (let x = 1; x < 15; x++) { set(x, 1, '#d8e4f2'); set(x, 2, '#a8bcd6'); }
    set(0, 1, '#7d8ea6'); set(15, 1, '#7d8ea6');
    // a drawn gun: a long barrel, a body, a grip and a sight
    const ink = '#e8f1ff';
    for (let x = 4; x < 12; x++) set(x, 7, ink);
    for (let x = 6; x < 10; x++) set(x, 8, ink);
    set(8, 9, ink); set(8, 10, ink); set(9, 10, ink);
    set(6, 6, ink); set(7, 6, ink);
    // grid lines and a title block
    for (let x = 3; x < 13; x += 3) set(x, 12, '#8fb4e8');
    for (let x = 9; x < 13; x++) set(x, 11, '#8fb4e8');
    return png(px, W, H);
}

// ---------------------------------------------------------------- write

fs.mkdirSync(ASSETS + 'textures/item/weapon_mod', {recursive: true});
fs.writeFileSync(ASSETS + 'textures/item/weapon_mod/parts.png', paletteTexture());
fs.writeFileSync(ASSETS + 'textures/item/weapon_mod/blueprint.png', blueprintTexture());
for (const [id, boxes] of Object.entries(MODS)) {
    fs.writeFileSync(ASSETS + 'models/item/' + id + '.json', JSON.stringify(model(boxes), null, 2) + '\n');
}
for (const id of ['thermal_sight', 'suppressor', 'underbarrel_grenade_launcher']) {
    fs.writeFileSync(ASSETS + 'models/item/blueprint_' + id + '.json',
        JSON.stringify({parent: 'minecraft:item/generated', textures: {layer0: 'projectrebirth:item/weapon_mod/blueprint'}}, null, 2) + '\n');
}
console.log('wrote', Object.keys(MODS).length, 'models, 3 blueprints');
