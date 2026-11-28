const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../../src/main/resources/data/projectrebirth/loot_table');
const sources = {
    science_complex: [0.40, 'order', 't1', 'sealing', 'letter'],
    abandoned_lab: [0.52, 't1', 'sealing', 'letter'],
    comm_station: [0.50, 'circuit', 'first_day', 'last_transmission'],
    military_base: [0.40, 'severance', 'circuit', 'last_transmission'],
    ruined_reactor: [0.60, 'reactor', 'severance'],
    contamination_zone: [0.62, 'ghoul', 'letter'],
    defensive_outpost: [0.40, 'severance', 'first_day'],
    abandoned_factory: [0.52, 'caravan', 'first_day'],
    industrial_ruins: [0.40, 'caravan', 'last_transmission']
};
function pool(chance, docs) {
    const records = docs.map(doc => ({type:'minecraft:item', name:'projectrebirth:archive_'+doc,
        ...(doc === 'last_transmission' ? {weight:1} : {weight:4})}));
    return {name:'projectrebirth_archive', rolls:1, entries:records,
        ...(chance === 1 ? {} : {conditions:[{condition:'minecraft:random_chance',chance}]})};
}
function write(name, value) {
    fs.writeFileSync(name, JSON.stringify(value, null, 2) + '\n');
}
for (const [id, [chance, ...docs]] of Object.entries(sources)) {
    const file = path.join(root, 'chests', id + '.json');
    const loot = JSON.parse(fs.readFileSync(file, 'utf8'));
    loot.pools = loot.pools.filter(part => part.name !== 'projectrebirth_archive');
    loot.pools.push(pool(chance, docs));
    write(file, loot);
}
write(path.join(root, 'chests/mind_archive.json'), {type:'minecraft:chest', pools:[
    pool(1,['calamity']), pool(1,['node'])
]});
