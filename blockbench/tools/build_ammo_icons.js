// 1.10.0, block B: the icons of the new calibers and of the kinds of rounds of every caliber. A kind is told by its color:
// armor-piercing a black tip with a steel band, incendiary red, EMP turquoise; the shotgun shells change the color of the
// whole shell. The patterns of the three old calibers are the ones of build_textures.js (WEAPON_PALETTE).
// Run: node blockbench/tools/build_ammo_icons.js  →  textures/item/<caliber>_<kind>.png and the two new calibers
const fs = require('fs');
const zlib = require('zlib');
const path = require('path');

const BASE = {k: '#14181d', g: '#4c5359', d: '#25282c', s: '#8b9299', b: '#d6a83c', B: '#f2cf6d', n: '#9a6b2f', u: '#b8693a', r: '#c9352b', R: '#e8604f'};
// per kind: what the tip (T, t) and, for shells, the shell (r, R) become
const KINDS = {
    standard: {},
    armor_piercing: {T: '#1c1f23', t: '#b9c0c7', r: '#4a5057', R: '#7d858d'},
    incendiary: {T: '#e0402a', t: '#ff9a3c', r: '#d8661c', R: '#ffa14a'},
    emp: {T: '#38c8ff', t: '#bff2ff', r: '#2a7fb8', R: '#5fc2f0'}
};

// T = the tip, t = its light side; standard rounds keep the copper of build_textures.js
const PATTERNS = {
    assault_rifle_ammo: [
        '................',
        '................',
        '................',
        '....T...T...T...',
        '...kTk.kTk.kTk..',
        '...ktk.ktk.ktk..',
        '...kbk.kbk.kbk..',
        '...kbk.kbk.kbk..',
        '...kbk.kbk.kbk..',
        '...kbk.kbk.kbk..',
        '...knk.knk.knk..',
        '...kkk.kkk.kkk..',
        '................',
        '................',
        '................',
        '................'],
    battle_rifle_ammo: [
        '................',
        '.......TT.......',
        '......kTTk......',
        '......kTtk......',
        '......kuuk......',
        '......kBbk......',
        '.....kkBbkk.....',
        '.....kBBbnk.....',
        '.....kBBbnk.....',
        '.....kBBbnk.....',
        '.....kBBbnk.....',
        '.....kBBbnk.....',
        '.....kBBbnk.....',
        '.....kkkkkk.....',
        '.....knnnnk.....',
        '.....kkkkkk.....'],
    shotgun_shell: [
        '................',
        '................',
        '.....kkkkkk.....',
        '....kRrrrrrk....',
        '....kRrrrrrk....',
        '....kRrrkrrk....',
        '....kRrrrrrk....',
        '....kRrrrrrk....',
        '....kRrrrrrk....',
        '....kRrrrrrk....',
        '....kkkkkkkk....',
        '....kBbbbbbk....',
        '...kBBbbbbnnk...',
        '...kkkkkkkkkk...',
        '................',
        '................'],
    // a belt of four rounds on steel links
    heavy_machine_gun_ammo: [
        '................',
        '................',
        '..T...T...T...T.',
        '.kTk.kTk.kTk.kTk',
        '.ktk.ktk.ktk.ktk',
        '.kBk.kBk.kBk.kBk',
        '.kbk.kbk.kbk.kbk',
        '.kbk.kbk.kbk.kbk',
        '.kbk.kbk.kbk.kbk',
        '.knk.knk.knk.knk',
        'kkkkkkkkkkkkkkkk',
        'kgsgkgsgkgsgkgsg',
        'kdgdkdgdkdgdkdgd',
        'kkkkkkkkkkkkkkkk',
        '................',
        '................'],
    // one long, thick round with a rim
    heavy_rifle_ammo: [
        '.......kk.......',
        '......kTTk......',
        '......kTtk......',
        '.....kTTttk.....',
        '.....kuuuuk.....',
        '.....kBBbbk.....',
        '....kkBBbbkk....',
        '....kBBBbbnk....',
        '....kBBBbbnk....',
        '....kBBBbbnk....',
        '....kBBBbbnk....',
        '....kBBBbbnk....',
        '....kBBBbbnk....',
        '....kkkkkkkk....',
        '....knnnnnnk....',
        '....kkkkkkkk....']
};

// the new calibers in their standard look; the old ones keep the icons of build_textures.js
const NEW_CALIBERS = new Set(['heavy_machine_gun_ammo', 'heavy_rifle_ammo']);

const hex = c => [parseInt(c.slice(1, 3), 16), parseInt(c.slice(3, 5), 16), parseInt(c.slice(5, 7), 16)];
const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = buf => { let c = 0xffffffff; for (const b of buf) c = CRC[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (type, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([len, td, c]); };

function write(name, rows, palette) {
    const raw = Buffer.alloc(16 * (16 * 4 + 1));
    rows.forEach((row, y) => {
        if (row.length !== 16) throw new Error(name + ' row ' + y + ' is ' + row.length);
        raw[y * 65] = 0;
        [...row].forEach((ch, x) => {
            if (ch === '.') return;
            const color = palette[ch];
            if (!color) throw new Error(name + ': unknown ' + ch);
            const [r, g, b] = hex(color);
            raw.set([r, g, b, 255], y * 65 + 1 + x * 4);
        });
    });
    const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(16, 0); ihdr.writeUInt32BE(16, 4); ihdr[8] = 8; ihdr[9] = 6;
    fs.writeFileSync(path.join(dir, name + '.png'), Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
        chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
}

const dir = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projectrebirth', 'textures', 'item');

// 1.10.0, block C: the grenades of the grenade launcher (an olive body with a band of its kind: steel, red, turquoise) and
// the fuel of the flamethrower (a red canister with a cap)
const GRENADE = [
    '................',
    '......kkkk......',
    '.....ksssdk.....',
    '....kssssddk....',
    '....kTTTTTTk....',
    '...kooooooodk...',
    '...koOooooodk...',
    '...koOooooodk...',
    '...koOooooodk...',
    '...kooooooodk...',
    '....kTTTTTTk....',
    '....kgggggdk....',
    '.....kgggdk.....',
    '......kkkk......',
    '................',
    '................'];
const GRENADE_KINDS = {grenade: '#8b9299', grenade_incendiary: '#e0402a', grenade_emp: '#38c8ff'};
for (const [name, band] of Object.entries(GRENADE_KINDS)) {
    write(name, GRENADE, Object.assign({}, BASE, {o: '#5f6b3e', O: '#8c9c5a', T: band}));
    console.log('wrote ' + name);
}
write('flamethrower_fuel', [
    '................',
    '.......kkk......',
    '......kdsdk.....',
    '.....kkkkkkk....',
    '....kRrrrrrrk...',
    '....kRrrrrrrk...',
    '....kRrkkkrrk...',
    '....kRrkbkrrk...',
    '....kRrkkkrrk...',
    '....kRrrrrrrk...',
    '....kRrrrrrrk...',
    '....kRrrrrrrk...',
    '....kddddddk....',
    '.....kkkkkk.....',
    '................',
    '................'], Object.assign({}, BASE, {r: '#b8402e', R: '#e0604a'}));
console.log('wrote flamethrower_fuel');

// 1.10.0, block E: the rounds of survivors: a box of small pistol rounds, a clip of carbine rounds; armor-piercing with black tips
const PISTOL_BOX = [
    '................',
    '................',
    '................',
    '................',
    '...T.T.T.T.T....',
    '..kTkTkTkTkTk...',
    '..kbkbkbkbkbk...',
    '..kkkkkkkkkkkk..',
    '..knnnnnnnnnnk..',
    '..knnnnnnnnnnk..',
    '..knnnnnnnnnnk..',
    '..kkkkkkkkkkkk..',
    '................',
    '................',
    '................',
    '................'];
const CARBINE_CLIP = [
    '................',
    '................',
    '....T..T..T.....',
    '...kTk.kTk.kTk..',
    '...ktk.ktk.ktk..',
    '...kbk.kbk.kbk..',
    '...kbk.kbk.kbk..',
    '...kbk.kbk.kbk..',
    '...kbk.kbk.kbk..',
    '...knk.knk.knk..',
    '..kkkkkkkkkkkkk.',
    '..kgsgsgsgsgsgk.',
    '..kkkkkkkkkkkkk.',
    '................',
    '................',
    '................'];
for (const [name, rows] of [['pistol_ammo', PISTOL_BOX], ['carbine_ammo', CARBINE_CLIP]]) {
    write(name, rows, Object.assign({}, BASE, {T: BASE.u, t: '#d8894f', n: '#6b5434'}));
    write(name + '_armor_piercing', rows, Object.assign({}, BASE, {n: '#6b5434'}, KINDS.armor_piercing, {r: BASE.r, R: BASE.R}));
    console.log('wrote ' + name);
}

for (const [caliber, rows] of Object.entries(PATTERNS)) {
    for (const [kind, colors] of Object.entries(KINDS)) {
        if (kind === 'standard' && !NEW_CALIBERS.has(caliber)) continue;
        // standard tips are copper; the shells of the standard kind stay red
        const palette = Object.assign({}, BASE, {T: BASE.u, t: '#d8894f'}, colors);
        const name = kind === 'standard' ? caliber : caliber + '_' + kind;
        write(name, rows, palette);
        console.log('wrote ' + name);
    }
}
