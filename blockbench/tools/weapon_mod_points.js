// 1.10.0, block G: the bones where the parts of weapon modifications are drawn (mod_scope, mod_barrel, mod_magazine,
// mod_underbarrel), found from the geometry of each weapon model and written into its geo file. A bone is empty: only its
// pivot matters (client/render/WeaponRenderer draws the item model of the part there; the part's model has its anchor at
// its point 8,8,8). Which slots a weapon has is its data (data/projectrebirth/projectrebirth/weapon/<id>.json, mod_slots).
//
//   scope       on top of the receiver, where the weapon's own sight stands (the sight is hidden while a scope is fitted)
//   barrel      at the muzzle, on the axis of the bore; the part goes forward (-Z)
//   magazine    at the bottom of the magazine, a child of the magazine bone (it moves with it in the reload)
//   underbarrel under the handguard, halfway between the magazine and the muzzle
//
// After a weapon model is exported again from Blockbench (build_models.js), run this again: it puts the bones back.
// Run: node blockbench/tools/weapon_mod_points.js        (patches the geo files and prints the points)
const fs = require('fs');
const ROOT = 'E:/Projects/Project-Rebirth-mod/';
const GEO = ROOT + 'src/main/resources/assets/projectrebirth/geo/item/';
const DATA = ROOT + 'src/main/resources/data/projectrebirth/projectrebirth/weapon/';

const round = v => Math.round(v * 4) / 4;

function box(cubes) {
    const lo = [Infinity, Infinity, Infinity], hi = [-Infinity, -Infinity, -Infinity];
    for (const c of cubes || []) {
        for (let i = 0; i < 3; i++) {
            lo[i] = Math.min(lo[i], c.origin[i]);
            hi[i] = Math.max(hi[i], c.origin[i] + c.size[i]);
        }
    }
    return {lo, hi, empty: lo[0] === Infinity};
}

/** The points of a weapon from its geo bones (name, parent, pivot, cubes with origin and size). */
function points(bones) {
    const by = Object.fromEntries(bones.map(b => [b.name, b]));
    const own = name => (by[name] && by[name].cubes) || [];
    const muzzle = by.muzzle ? by.muzzle.pivot : [0, 3, -30];
    const sight = box(own('sight'));
    const mag = box(own('magazine'));
    // the body: the root bone and every bone hanging from it that is not a moving part
    const skip = new Set(['magazine', 'bolt', 'trigger', 'sight', 'muzzle', 'muzzle_flash', 'ejection_port', 'barrels', 'cylinder', 'drum']);
    const body = bones.filter(b => !skip.has(b.name) && !b.name.startsWith('mod_')).flatMap(b => b.cubes || []);
    const whole = box(body);
    const at = {};
    // scope: on the receiver where the sight stands; without a sight, on top of the body behind the middle
    if (!sight.empty) {
        at.scope = [0, round(sight.lo[1]), round((sight.lo[2] + sight.hi[2]) / 2)];
    } else {
        const z = round(whole.lo[2] * 0.3);
        at.scope = [0, round(topAt(body, z, whole.hi[1])), z];
    }
    at.barrel = [0, round(muzzle[1]), round(muzzle[2])];
    if (!mag.empty) {
        at.magazine = [0, round(mag.lo[1]), round((mag.lo[2] + mag.hi[2]) / 2)];
    } else {
        at.magazine = [0, round(whole.lo[1]), 0];
    }
    const front = mag.empty ? 0 : mag.lo[2];
    const z = round(front + (muzzle[2] - front) * 0.5);
    at.underbarrel = [0, round(bottomAt(body, z, muzzle[1] - 2)), z];
    return at;
}

/** The lowest bottom of the body's cubes across the middle (x = 0) at this z; the fallback if none is there. */
function bottomAt(cubes, z, fallback) {
    let best = Infinity;
    for (const c of cubes) {
        if (c.origin[2] <= z && z <= c.origin[2] + c.size[2] && c.origin[0] <= 0.5 && c.origin[0] + c.size[0] >= -0.5) {
            best = Math.min(best, c.origin[1]);
        }
    }
    return best === Infinity ? fallback : best;
}

function topAt(cubes, z, fallback) {
    let best = -Infinity;
    for (const c of cubes) {
        if (c.origin[2] <= z && z <= c.origin[2] + c.size[2] && c.origin[0] <= 0.5 && c.origin[0] + c.size[0] >= -0.5) {
            best = Math.max(best, c.origin[1] + c.size[1]);
        }
    }
    return best === -Infinity ? fallback : best;
}

/** The empty bones to add for these slots, with their parents. */
function modBones(at, slots, rootName) {
    return slots.map(slot => ({name: 'mod_' + slot, parent: slot === 'magazine' ? 'magazine' : rootName, pivot: at[slot]}));
}

function slotsOf(id) {
    const file = DATA + id + '.json';
    return fs.existsSync(file) ? (JSON.parse(fs.readFileSync(file, 'utf8')).mod_slots || []) : [];
}

if (typeof module !== 'undefined') {
    module.exports = {points, modBones, slotsOf};
}

if (typeof require !== 'undefined' && require.main === module) {
    for (const file of fs.readdirSync(GEO).filter(f => f.endsWith('.geo.json'))) {
        const id = file.replace('.geo.json', '');
        const slots = slotsOf(id);
        if (!slots.length) continue;
        const json = JSON.parse(fs.readFileSync(GEO + file, 'utf8'));
        const geometry = json['minecraft:geometry'][0];
        const bones = geometry.bones.filter(b => !b.name.startsWith('mod_'));
        const at = points(bones);
        const rootName = bones.find(b => !b.parent).name;
        const added = modBones(at, slots, rootName);
        // written as Blockbench writes it (arrays on one line), so that only the new bones show in a diff
        let text = fs.readFileSync(GEO + file, 'utf8').replace(/,\r?\n\t\t\t\t\{\r?\n\t\t\t\t\t"name": "mod_[^}]*\}/g, '');
        const end = text.lastIndexOf('\n\t\t\t]');
        const entries = added.map(b => '\t\t\t\t{\n\t\t\t\t\t"name": "' + b.name + '",\n\t\t\t\t\t"parent": "' + b.parent + '",\n\t\t\t\t\t"pivot": ['
            + b.pivot.join(', ') + ']\n\t\t\t\t}').join(',\n');
        text = text.slice(0, end) + ',\n' + entries + text.slice(end);
        JSON.parse(text);
        fs.writeFileSync(GEO + file, text);
        console.log(id.padEnd(18), slots.map(s => s + ' ' + JSON.stringify(at[s])).join('  '));
    }
}
