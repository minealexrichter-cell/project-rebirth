const fs = require('node:fs');
const path = require('node:path');

const output = path.resolve(__dirname, '../../src/main/resources/assets/projectrebirth/models/item');
const faces = ['north', 'south', 'east', 'west', 'up', 'down'];
const solid = (from, to, texture, rotation) => ({
    from, to, ...(rotation ? {rotation} : {}),
    faces: Object.fromEntries(faces.map(face => [face, {uv: [0, 0, 4, 4], texture: '#' + texture}]))
});
const bend = (axis, angle, origin) => ({axis, angle, origin});
const bow = [
    solid([7, 6, 7], [9, 10, 9], 'joint'),
    solid([7, 9.5, 6], [9, 14, 8], 'metal'),
    solid([7, 2, 6], [9, 6.5, 8], 'metal'),
    solid([7.25, 13, 7], [8.75, 15.5, 9], 'metal'),
    solid([7.25, 0.5, 7], [8.75, 3, 9], 'metal'),
    solid([7.5, 14.5, 8], [8.5, 16.5, 10], 'metal'),
    solid([7.5, -0.5, 8], [8.5, 1.5, 10], 'metal')
];
const crossbow = [
    solid([6.5, 7, -1], [9.5, 9, 12], 'metal'),
    solid([7, 4, 7], [9, 7, 10], 'joint'),
    solid([1, 7.5, 1], [8, 9.5, 3], 'metal', bend('y', 22.5, [8, 8, 2])),
    solid([8, 7.5, 1], [15, 9.5, 3], 'metal', bend('y', -22.5, [8, 8, 2])),
    solid([7.4, 9, -0.5], [8.6, 10, 5], 'joint')
];
const string = (from, to, rotation) => solid(from, to, 'wire', rotation);
const stretch = {
    bow: [string([7.7, 0, 9.2], [8.3, 16, 9.8])],
    bow_draw: [
        string([7.7, 8, 15.1], [8.3, 18.2, 15.7], bend('x', -45, [8, 8, 15.4])),
        string([7.7, -2.2, 15.1], [8.3, 8, 15.7], bend('x', 45, [8, 8, 15.4])),
        string([7.8, 8, 0], [8.2, 8.5, 15])
    ],
    crossbow: [string([1.5, 9.4, 3.4], [14.5, 9.9, 4])],
    crossbow_draw: [
        string([1.5, 9.4, 7.7], [8, 9.9, 8.3], bend('y', -45, [8, 9.5, 8])),
        string([8, 9.4, 7.7], [14.5, 9.9, 8.3], bend('y', 45, [8, 9.5, 8])),
        string([7.8, 9.5, -1], [8.2, 10, 8])
    ]
};
for (const [name, cords] of Object.entries(stretch)) {
    const model = {
        textures: {
            metal: 'projectrebirth:block/mind_plating',
            joint: 'projectrebirth:block/mind_cable',
            wire: 'minecraft:block/iron_block',
            particle: 'projectrebirth:block/mind_plating'
        },
        elements: [...(name.startsWith('crossbow') ? crossbow : bow), ...cords]
    };
    fs.writeFileSync(path.join(output, 'mind_held_' + name + '.json'), JSON.stringify(model, null, 2) + '\n');
}
