// 1.10.0, block E: the textures of the shield wall: a grid of the field (white, tinted by the renderer) and the cracks that
// show as its strength goes. 32 × 32, one block of the wall each; the renderer repeats them.
// Run: node blockbench/tools/build_shield_textures.js
const fs = require('fs');
const zlib = require('zlib');
const path = require('path');
const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = buf => { let c = 0xffffffff; for (const b of buf) c = CRC[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (type, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([len, td, c]); };
function png(name, size, pixel) {
    const raw = Buffer.alloc(size * (size * 4 + 1));
    for (let y = 0; y < size; y++) {
        raw[y * (size * 4 + 1)] = 0;
        for (let x = 0; x < size; x++) raw.set(pixel(x, y), y * (size * 4 + 1) + 1 + x * 4);
    }
    const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(size, 0); ihdr.writeUInt32BE(size, 4); ihdr[8] = 8; ihdr[9] = 6;
    fs.writeFileSync(path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projectrebirth', 'textures', 'entity', name + '.png'),
        Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
    console.log('wrote ' + name);
}
// the field: a faint fill, brighter hexagon-like grid lines every 8 pixels, a brighter edge
png('shield_wall', 32, (x, y) => {
    const line = x % 8 === 0 || y % 8 === 0 || (x + y) % 16 === 0;
    const a = line ? 200 : 70 + ((x * 7 + y * 13) % 5) * 6;
    return [255, 255, 255, a];
});
// the cracks: jagged lines from a few points, transparent elsewhere
const cracks = new Set();
let seed = 7;
const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
for (let c = 0; c < 5; c++) {
    let x = Math.floor(rnd() * 32), y = Math.floor(rnd() * 32);
    for (let s = 0; s < 22; s++) {
        cracks.add(((x + 32) % 32) + ',' + ((y + 32) % 32));
        x += Math.round(rnd() * 2 - 1); y += rnd() < 0.5 ? 1 : -1;
    }
}
png('shield_wall_cracks', 32, (x, y) => cracks.has(x + ',' + y) ? [255, 255, 255, 230] : [0, 0, 0, 0]);
