// The icons of the three guns (1.8.0 block G, the icon audit): the old ones were dark grey shapes without light edges and were
// lost on dark slots. Side views in the mod's palette: light steel with a dark outline, amber and turquoise details.
// Run: node blockbench/tools/build_weapon_icons.js  →  textures/item/{assault_rifle,battle_rifle,combat_shotgun,heavy_machine_gun,heavy_rifle}.png
const fs = require('fs');
const zlib = require('zlib');
const path = require('path');

const PALETTE = {
    '.': null,
    'o': '#0b0c0d', // outline
    'd': '#3a3e42', // dark steel
    'm': '#6b7177', // steel
    'l': '#a3aab0', // light edge
    'w': '#d8dde1', // shine
    'a': '#ffb648', // amber
    'A': '#c7843a', // dark amber
    't': '#4fd1c5', // turquoise lens
    'b': '#5a4a3a', // grip
};

// 16×16, the muzzle at the top right, the stock at the bottom left
const ICONS = {
    // 1.10.0, block E: the weapons of survivors, smaller and simpler; the machete of a survivor
    pistol: [
        '................',
        '................',
        '................',
        '................',
        '....ooooooooooo.',
        '....olwwwwwwwlo.',
        '....olmmmmmmmdo.',
        '....oddddddddoo.',
        '....odaoooooo...',
        '....obbo.oo.....',
        '...obbbo........',
        '...obbo.........',
        '..obbbo.........',
        '..oooo..........',
        '................',
        '................',
    ],
    submachine_gun: [
        '................',
        '................',
        '................',
        '..........oooooo',
        '.....ooooolmmmlo',
        '....olwwwwmmmdoo',
        '.ooolmmmmmmddo..',
        'olddoddoddddo...',
        'oddo.obbo.odo...',
        '.oo..obbo.odo...',
        '.....obbo.odo...',
        '......oo..odo...',
        '...........oo...',
        '................',
        '................',
        '................',
    ],
    carbine: [
        '................',
        '................',
        '................',
        '.......oooo.....',
        '......ottlo.....',
        '....ooooooooooo.',
        '..oolwwwmmmmmmlo',
        '.oddmmmmmmmdddoo',
        'oddoooddooooo...',
        'odo..obo.odo....',
        'oo...obo.odo....',
        '......oo..oo....',
        '................',
        '................',
        '................',
        '................',
    ],
    // the field shield projector: a handle with a turquoise emitter dish; the energy cell of weapons
    shield_projector: [
        '................',
        '.....oooooo.....',
        '....otttttto....',
        '...ottwwwttto...',
        '...otwtttwtto...',
        '...ottwwwttto...',
        '....otttttto....',
        '.....oommoo.....',
        '......omdo......',
        '......omdo......',
        '.....oaaaao.....',
        '......obbo......',
        '......obbo......',
        '......obbo......',
        '......oooo......',
        '................',
    ],
    weapon_energy_cell: [
        '................',
        '......oooo......',
        '.....ommmmo.....',
        '....oooooooo....',
        '....olttttdo....',
        '....oltwwtdo....',
        '....olttttdo....',
        '....oldddddo....',
        '....olttttdo....',
        '....oltwwtdo....',
        '....olttttdo....',
        '....oldddddo....',
        '....olmmmmdo....',
        '....oooooooo....',
        '................',
        '................',
    ],
    survivor_machete: [
        '..............oo',
        '.............olo',
        '............olwo',
        '...........olwo.',
        '..........olwo..',
        '.........olwlo..',
        '........olwlo...',
        '.......olwlo....',
        '......olwlo.....',
        '...oo.olwlo.....',
        '...oAolwlo......',
        '....oAAlo.......',
        '....obAo........',
        '...obbo.........',
        '..obbo..........',
        '..ooo...........',
    ],
    // 1.10.0, block D: the vibro machete, a broad blade with a turquoise edge, and the hydraulic hammer
    vibro_machete: [
        '.............oo.',
        '............olwo',
        '...........olwlo',
        '..........olwlto',
        '.........olwlto.',
        '........olwlto..',
        '.......olwlto...',
        '......olwlto....',
        '.....oaolto.....',
        '....oaaaoo......',
        '.....obo........',
        '....obo.........',
        '...obo..........',
        '..odo...........',
        '..oo............',
        '................',
    ],
    hydraulic_hammer: [
        '..........oooooo',
        '.........olwwmdo',
        '........olmmmmdo',
        '.........oAAAAdo',
        '.........olmmmdo',
        '........olmAAmdo',
        '.......odoommdo.',
        '......odo.oooo..',
        '.....odo........',
        '....odo.........',
        '...odo..........',
        '..odo...........',
        '.obo............',
        'obo.............',
        'oo..............',
        '................',
    ],
    // 1.10.0, block C: the grenade launcher, a short thick barrel over a drum
    grenade_launcher: [
        '..........ooooo.',
        '.........olwwlo.',
        '........olmmmlo.',
        '.......olmmmdo..',
        '......olmmddo...',
        '.....oaoAAAo....',
        '....olmoAaAo....',
        '...olmmoAAAo....',
        '..olmmdoooo.....',
        '.oldmo.obo......',
        'oldmo..obo......',
        'oddo...oo.......',
        '.oo.............',
        '................',
        '................',
        '................',
    ],
    // the rocket launcher, a long fat tube with a sight and a rocket's red tip at the mouth
    rocket_launcher: [
        '............oooo',
        '...........oAAAo',
        '..........olmmlo',
        '.........olmmlo.',
        '........olmmlo..',
        '.......olmmlo...',
        '......olmmlo....',
        '....otolmlo.....',
        '....ooolmlo.....',
        '...olmmmlo......',
        '..olmmmoo.......',
        '.olmmlobo.......',
        'olmmlo.oo.......',
        'oddo............',
        '.oo.............',
        '................',
    ],
    // the flamethrower, a nozzle with an amber pilot flame and a tank under it
    flamethrower: [
        '..............aa',
        '.............oAa',
        '............olo.',
        '...........olo..',
        '..........olo...',
        '.........olmo...',
        '........olmmo...',
        '.......olmmdo...',
        '......olmmdo....',
        '.....oooooo.....',
        '....oAAAAAo.....',
        '...oAaaaAo......',
        '..oAAAAAo.......',
        '.oddo.obo.......',
        'oddo..oo........',
        '.oo.............',
    ],
    // 1.10.0, block B: the heavy machine gun, a thick body with three barrels and a box of rounds below
    heavy_machine_gun: [
        '............oooo',
        '...........olwlo',
        '..........olmmlo',
        '.........olmdmo.',
        '........olmmdo..',
        '.......oaaamo...',
        '......olllmmo...',
        '.....olwmmmdo...',
        '....olmmddmo....',
        '...olmmoAAAo....',
        '..oldmo.oAAo....',
        '.oldmo..oAAo....',
        'olddo...oooo....',
        'oddo............',
        '.oo.............',
        '................',
    ],
    // 1.10.0, block B: the heavy rifle, long and thin with a big scope and a muzzle brake
    heavy_rifle: [
        '.............ooo',
        '............olwo',
        '...........olmo.',
        '..........olmo..',
        '......oooolmo...',
        '.....otttolo....',
        '.....ooooolo....',
        '.......ollmo....',
        '......olwmo.....',
        '.....olmmAo.....',
        '....olmoobo.....',
        '...olmo.oo......',
        '..olmo..........',
        '.oddo...........',
        'oddo............',
        '.oo.............',
    ],
    assault_rifle: [
        '................',
        '..............oo',
        '.............olo',
        '............olmo',
        '.......oo..olmo.',
        '......oaaoolmo..',
        '.....olllllmo...',
        '....olwmmmmo....',
        '...olmmddmmo....',
        '..oldmmoddoo....',
        '.oldmoooodo.....',
        'olmmo..obo......',
        'oddo...obo......',
        'odo....oo.......',
        '.o..............',
        '................',
    ],
    battle_rifle: [
        '...............o',
        '..............ol',
        '.............olo',
        '.........oo.olo.',
        '........ottoolo.',
        '.......ooooolmo.',
        '......ollllmmo..',
        '.....olwmmmdo...',
        '....olmmdmmo....',
        '...olmmoAAoo....',
        '..oldmo.oAo.....',
        '.oldmo..obo.....',
        'olddo...oo......',
        'oddo............',
        '.oo.............',
        '................',
    ],
    combat_shotgun: [
        '................',
        '.............ooo',
        '............olwo',
        '...........olmmo',
        '..........olmmo.',
        '.........olmdo..',
        '........oaaao...',
        '.......olllmo...',
        '......olwmdo....',
        '.....olmmdo.....',
        '....olddmo......',
        '...obbbdoo......',
        '..obbboo........',
        '.obbbo..........',
        '.ooo............',
        '................',
    ],
};

const hex = c => [parseInt(c.slice(1, 3), 16), parseInt(c.slice(3, 5), 16), parseInt(c.slice(5, 7), 16)];
const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = buf => { let c = 0xffffffff; for (const b of buf) c = CRC[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (type, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([len, td, c]); };

const dir = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projectrebirth', 'textures', 'item');
for (const [name, rows] of Object.entries(ICONS)) {
    const raw = Buffer.alloc(16 * (16 * 4 + 1));
    rows.forEach((row, y) => {
        if (row.length !== 16) throw new Error(name + ' row ' + y + ' is ' + row.length);
        raw[y * 65] = 0;
        [...row].forEach((ch, x) => {
            const color = PALETTE[ch];
            if (color === undefined) throw new Error(name + ': unknown ' + ch);
            if (color) {
                const [r, g, b] = hex(color);
                raw.set([r, g, b, 255], y * 65 + 1 + x * 4);
            }
        });
    });
    const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(16, 0); ihdr.writeUInt32BE(16, 4); ihdr[8] = 8; ihdr[9] = 6;
    fs.writeFileSync(path.join(dir, name + '.png'), Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
        chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
    console.log('wrote ' + name);
}
