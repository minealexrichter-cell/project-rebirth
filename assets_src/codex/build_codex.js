// The contents of the Rebirth Codex in one place: categories, entries, their map places and pages, with the text in
// English and Russian. Writes assets/projectrebirth/codex/ (index.json, entries/*.json) and the codex strings of the
// language files (codex.projectrebirth.*; the strings of the screen itself are kept).
// Usage: node assets_src/codex/build_codex.js
const fs = require('fs');
const path = require('path');
const ROOT = path.resolve(__dirname, '../..') + '/src/main/resources/assets/projectrebirth/';
const P = 'projectrebirth:';

// Each category: id, icon, en/ru title, entries. Each entry: id, icon, x, y, parents, en/ru title, pages.
// A page: [type, value or null, en text or null, ru text or null]. Text pages: ['text', null, en, ru].
const CATEGORIES = [];
const category = (id, icon, en, ru, entries) => CATEGORIES.push({id, icon, en, ru, entries});
const entry = (id, icon, x, y, parents, en, ru, pages) => ({id, icon, x, y, parents, en, ru, pages});
const text = (en, ru) => ['text', null, en, ru];
const note = (en, ru) => ['note', null, en, ru];
const item = (id, en, ru) => ['item', id, en, ru];
const block = (id, en, ru) => ['block', id, en, ru];
const entity = (id, en, ru) => ['entity', id, en, ru];
const recipe = (id, en, ru) => ['recipe', id, en || null, ru || null];
// 1.7.0, block A: the plan of a multiblock, a turning model with a layer chosen by the mouse wheel
const multiblock = (id, en, ru) => ['multiblock', id, en || null, ru || null];

// ================================================================ basics

category('basics', P + 'rebirth_codex', 'Basics', 'Основы', [
    entry('welcome', P + 'rebirth_codex', 0, 0, [], 'The Rebirth Codex', 'Кодекс перерождения', [
        text('This book follows you through Project: Rebirth: from the first ores and machines to artificial bodies, power armor, factions and survival in a hostile world.\n\nEach tab on the left is a part of the mod. A map shows its entries; a line leads from what you need first to what follows.',
            'Эта книга ведёт вас через Project: Rebirth: от первых руд и машин до искусственных тел, силовой брони, фракций и выживания во враждебном мире.\n\nКаждая вкладка слева — часть мода. На её карте — записи; линия ведёт от того, что нужно сначала, к тому, что идёт следом.'),
        item(P + 'rebirth_codex', 'Every player gets the Codex once, on first entering the world. A lost one is made again on a crafting table.',
            'Каждый игрок получает Кодекс один раз, при первом входе в мир. Потерянный делается снова на верстаке.'),
        note('Click a medallion to open its entry. Arrows, the mouse wheel or A and D turn the pages; right-click, Escape or the red button return to the map. Hover over an item to see its name.',
            'Щёлкните медальон, чтобы открыть запись. Стрелки, колесо мыши или A и D листают страницы; ПКМ, Escape или красная кнопка возвращают к карте. Наведите на предмет, чтобы увидеть его название.'),
        recipe(P + 'rebirth_codex', 'A book and an iron ingot.', 'Книга и железный слиток.')
    ]),
    // 1.9.0, block A: the first sample of the Codex in the voice of docs/LORE.md (the Archivist, a note of L., the reference below)
    entry('path', P + 'circuit_board', 2, 0, ['welcome'], 'The Way Ahead', 'Путь развития', [
        text('ARCHIVIST · REBIRTH PROTOCOL\n\nVolunteer, your cradle has been shut down. The outside environment is deemed unfit for a prolonged human stay. The protocol prescribes the transfer of consciousness into an artificial body at the earliest opportunity.',
            'АРХИВАРИУС · ПРОТОКОЛ ПЕРЕРОЖДЕНИЯ\n\nДоброволец, ваша колыбель отключена. Внешняя среда признана непригодной для длительного пребывания человека. Протокол предписывает перенос сознания в искусственное тело в кратчайший срок.'),
        text('Before the transfer, secure protection of the airways and a shelter. Then restore production: energy, stations, assembly equipment. The first available body is a class T1 work robot. Its service life is short, but it will let you work outside without harm to the human body.\n\nPreserve the human body. It will be needed at every return.',
            'До переноса обеспечьте защиту органов дыхания и укрытие. Затем восстановите производство: энергия, станции, сборочное оборудование. Первое доступное тело — рабочий робот класса Т1. Его ресурс мал, но он позволит вам работать снаружи без вреда для человеческого тела.\n\nСохраните человеческое тело. Оно потребуется при каждом возвращении.'),
        note('L.: Don\'t wait for "the earliest opportunity". A respirator in the very first hour. Then a roof. Then everything else.',
            'Л.: Не жди «кратчайшего срока». Респиратор — в первый же час. Потом крыша. Потом всё остальное.'),
        text('REFERENCE\n\nRespirator: crafting table, wool with string or leather. The first catastrophe comes no sooner than 40 minutes into a new world. The T1 body (basic robot): the assembly station or the body workshop. Z returns you to the human body.',
            'СПРАВКА\n\nРеспиратор: верстак, шерсть с нитками или кожей. Первая катастрофа — не раньше чем через 40 минут нового мира. Тело Т1 (базовый робот): сборочная станция или сборочный цех тел. Z — возврат в человеческое тело.'),
        text('The mod grows as a chain: every new station and every body needs what the previous ones made.\n\n1. Mine the new ores: tin, aluminum, silver, lithium, titanium. Copper and tin make bronze.\n2. The electronics fabricator (crafting table) makes circuit boards, processors and power cells.\n3. The assembly station makes actuators, synthetic fiber, the transfer capsule and the first artificial bodies.',
            'Мод развивается цепочкой: каждая следующая станция и каждое тело требуют того, что сделано на предыдущих.\n\n1. Добудьте новые руды: олово, алюминий, серебро, литий, титан. Из меди и олова — бронза.\n2. Цех электроники (верстак) делает платы, процессоры и энергоячейки.\n3. Сборочная станция — приводы, синтетическую ткань, капсулу переноса и первые искусственные тела.'),
        text('4. The armor workstation makes armor plates and the parts of power armor; then come the implant fabricator, the armor upgrade fabricator and the weapon workshop.\n5. Stations need energy: a combustion generator, solar panels, a battery, cable.\n6. The world is hostile from the first day: a respirator, filters and a roof at first, a sealed shelter with air filtration later.',
            '4. Станция брони — бронепластины и детали силовой брони; дальше цех имплантов, цех модулей брони и оружейная мастерская.\n5. Станциям нужна энергия: генератор на угле, солнечные панели, аккумулятор, кабель.\n6. Мир враждебен с первого дня: сначала респиратор, фильтры и крыша, позже — герметичное убежище с фильтрацией воздуха.'),
        text('7. Catastrophes leave contaminated land and ruins full of loot, machines and mutants. Before an expedition, learn the way: a weather station foresees the next catastrophe, a monitoring station maps the contamination around and prints it on paper, and in the field the analyzer, the sensor module of a body or the sensor unit of armor show what is near. Clean water comes from the water purifier.',
            '7. Катастрофы оставляют заражённые земли и руины с добычей, машинами и мутантами. Перед вылазкой разведайте путь: метеостанция предскажет следующую катастрофу, станция мониторинга составит карту заражения вокруг и напечатает её, а в поле покажут, что рядом, анализатор, сенсорный модуль тела или сенсорный блок брони. Чистую воду даёт водоочиститель.'),
        text('8. Multiblocks: big machines built of blocks. The body workshop assembles synthetic bodies and androids, the heavy dock power armor, turrets and the mech.\n\n9. The Garrison: an AI core (electronics fabricator) puts a machine to work for you. First a combat or work android on a simple body and a command console with a tactical tablet; then small robots and defence turrets around the shelter and a service post; at the top the guard mech.',
            '8. Мультиблоки: большие машины из блоков. Сборочный цех тел собирает синтетические тела и андроидов, тяжёлый док — силовую броню, турели и меха.\n\n9. Гарнизон: ядро ИИ (цех электроники) заставляет машину работать на вас. Сначала боевой или рабочий андроид на простом теле и пульт с тактическим планшетом; потом малые роботы, турели вокруг убежища и пост обслуживания; на вершине — мех охраны.'),
        note('Each tab of this book is one branch of that chain.', 'Каждая вкладка этой книги — одна ветка этой цепочки.')
    ]),
    entry('keys', 'minecraft:compass', 2, 2, ['welcome'], 'Keys and Settings', 'Клавиши и настройки', [
        text('Keys of the mod (change them in Controls, section "Project: Rebirth"):\n\nZ — return to the human body\nV (hold) — emergency release of the hatch of a shut-down armor\n9 in armor — the ability slot\nB — worker armor: mine 3×3 or one block\nN — floodlight of the armor\nR — reload a weapon\nAlt+R — the kind of rounds for the next reload\nX — change the weapon in hand for the one on the back of the armor\nG — the faction window\nH — the HUD editor',
            'Клавиши мода (меняются в настройках управления, раздел «Project: Rebirth»):\n\nZ — вернуться в человеческое тело\nV (удерживать) — аварийный сброс люка отключённой брони\n9 в броне — слот способности\nB — рабочая броня: добыча 3×3 или 1 блок\nN — прожектор брони\nR — перезарядка оружия\nAlt+R — разновидность патронов для следующей перезарядки\nX — сменить оружие в руках на оружие со спины брони\nG — окно фракции\nH — редактор HUD'),
        text('H opens the HUD editor: every part of the HUD is a frame; drag it to move it, turn the wheel over it to size it, right-click it to turn it off. Reset puts everything back; Settings holds the rest: the HUD on or off, the transfer animation, the garrison HUD (bars over your machines, the console alarm, the tablet lines) and the interface (sounds, the frames of the visor and the helmet, the systems start, the damage static, less motion, high contrast: brighter text and frames). They are kept for each player.\n\nThe balance of the mod is in config/projectrebirth-server.toml.',
            'H открывает редактор HUD: каждая часть HUD — рамка; тяните её, чтобы передвинуть, колесо над ней — размер, ПКМ — выключить. «Сбросить» возвращает всё на места; «Параметры» — остальное: HUD вкл./выкл., анимация переноса, HUD гарнизона (полосы над машинами, тревога пульта, строки планшета) и интерфейс (звуки, рамки визора и шлема, загрузка систем, помехи при повреждениях, «меньше движения», «высокий контраст» — светлее текст и рамки). Они хранятся у каждого игрока.\n\nБаланс всего мода — время, прочность, урон, стоимость — в файле config/projectrebirth-server.toml на сервере (в одиночной игре — в папке игры).')
    ]),
    entry('visor_helmet', 'minecraft:spyglass', 3, 3, ['keys'], 'Visor and Helmet', 'Визор и шлем', [
        text('In an artificial body you see through its visor. Robots have a rough green display with text bars, synthetic bodies the amber terminal, the premium body almost nothing but thin lines. Warnings come in words in the middle of the screen: low charge with the minutes left, overheating, wear and what it does, interference. At low integrity the display gets static and cracks.',
            'В искусственном теле вы смотрите через его визор. У роботов — грубый зелёный дисплей с полосами из символов, у синтетических тел — янтарный терминал, у премиального — почти ничего, только тонкие линии. Предупреждения — словами посередине экрана: низкий заряд с минутами до конца, перегрев, износ и что он делает, помехи. При низкой прочности на дисплее помехи и трещины.'),
        text('In a power armor you see through its helmet: the compass with your bodies and the console and guard point of your tablet, the hull with its two scales, the weapon with its rounds, the systems with their keys. A shut-down armor shows the emergency mode: hold the hatch key until the countdown ends.',
            'В силовой броне вы смотрите через её шлем: компас с вашими телами, пультом и постом из планшета, корпус с двумя шкалами, оружие с патронами, системы с клавишами. Отключённая броня показывает аварийный режим: держите клавишу люка, пока не кончится отсчёт.')
    ])
]);

// ================================================================ technology

category('technology', P + 'electronics_fabricator', 'Technology', 'Технологии', [
    entry('ores', P + 'titanium_ore', -4, 0, [], 'Ores and Metals', 'Руды и металлы', [
        text('Five new ores lie in the world, in stone and in deepslate:\n\nTin — common, from y −16 to 112.\nAluminum — common, from 0 to 112.\nSilver — from −64 to 32.\nLithium — rare, from −48 to 16.\nTitanium — the rarest and deepest, from −80 to 0.\n\nMined ore gives raw metal; a furnace or a blast furnace makes ingots of it.',
            'В мире пять новых руд, в камне и в глубинном сланце:\n\nОлово — часто, от y −16 до 112.\nАлюминий — часто, от 0 до 112.\nСеребро — от −64 до 32.\nЛитий — редко, от −48 до 16.\nТитан — реже всего и глубже всего, от −80 до 0.\n\nДобытая руда даёт сырой металл; печь или плавильная печь делают из него слиток.'),
        block(P + 'tin_ore', 'Tin ore: needed for bronze from the very start.', 'Оловянная руда: нужна для бронзы с самого начала.'),
        block(P + 'deepslate_titanium_ore', 'Deepslate titanium ore: for the armor workstation, armor and the best bodies.', 'Титановая руда в глубинном сланце: для станции брони, брони и лучших тел.'),
        recipe(P + 'titanium_ingot_from_blasting', 'A blast furnace smelts raw metal twice as fast.', 'Плавильная печь плавит сырой металл вдвое быстрее.'),
        note('A sixth, radioactive ore, uranium, lies even deeper: see the entry Uranium in the Hostile Environment tab.', 'Шестая, радиоактивная руда — уран — лежит ещё глубже: смотрите запись «Уран» во вкладке «Враждебная среда».')
    ]),
    entry('bronze', P + 'bronze_ingot', -2, 0, ['ores'], 'Bronze', 'Бронза', [
        recipe(P + 'bronze_ingot', 'Three copper ingots and one tin ingot give four of bronze.', 'Три медных слитка и один оловянный дают четыре бронзовых.'),
        text('Bronze goes into the electronics fabricator itself and into actuators — the motors of bodies, armor and machines.',
            'Бронза идёт в сам цех электроники и в приводы — моторы тел, брони и машин.')
    ]),
    entry('stations', P + 'assembly_station', 0, 2, ['electronics_fabricator'], 'How Stations Work', 'Как работают станции', [
        text('Every production station works the same way. In its window pick a recipe from the list; put the materials into the six slots (the needed amounts are shown); the station makes the result by itself and goes on while there are materials and room in the output slot.',
            'Все станции производства работают одинаково. В окне выберите рецепт из списка; положите материалы в шесть слотов (нужное количество показано); станция делает результат сама и продолжает, пока есть материалы и место в выходном слоте.'),
        text('A station uses 20 FE of energy per tick while it works and holds 20 000 FE. Without energy it waits and keeps the progress made so far.\n\nHoppers and pipes of other mods put materials in and take the results out. With JEI installed, all station recipes are in it.',
            'Пока станция работает, она тратит 20 FE энергии за тик и держит запас 20 000 FE. Без энергии она ждёт и не теряет сделанного.\n\nВоронки и трубы других модов кладут материалы и забирают готовое. Если установлен JEI, все рецепты станций есть в нём.'),
        note('A server may let stations work without energy: [energy] stationsNeedEnergy = false.', 'Сервер может разрешить станциям работать без энергии: [energy] stationsNeedEnergy = false.')
    ]),
    entry('electronics_fabricator', P + 'electronics_fabricator', 0, 0, ['bronze'], 'Electronics Fabricator', 'Цех электроники', [
        block(P + 'electronics_fabricator', 'The first station: circuit boards, processors, power cells and the dosimeter.', 'Первая станция: печатные платы, процессоры, энергоячейки и дозиметр.'),
        recipe(P + 'electronics_fabricator', 'Made on a crafting table from iron, glass, bronze and redstone.', 'Делается на верстаке из железа, стекла, бронзы и красной пыли.'),
        recipe(P + 'circuit_board', 'Circuit boards: copper, silver and redstone. They are in almost everything.', 'Печатные платы: медь, серебро и красная пыль. Они почти во всём.'),
        recipe(P + 'processor', 'Processors, for advanced bodies and machines: boards, silver, quartz and gold.', 'Процессоры — для продвинутых тел и машин: платы, серебро, кварц и золото.'),
        recipe(P + 'power_cell', 'Power cells: lithium, aluminum, copper and redstone. They store energy in bodies, armor and batteries.', 'Энергоячейки: литий, алюминий, медь и красная пыль. Хранят энергию в телах, броне и аккумуляторах.')
    ]),
    entry('assembly_station', P + 'assembly_station', 2, 0, ['electronics_fabricator'], 'Assembly Station', 'Сборочная станция', [
        block(P + 'assembly_station', 'Actuators, synthetic fiber, the transfer capsule, robot bodies, the heavy actuator and the manipulators. Synthetic bodies are assembled in the body workshop (Garrison tab).', 'Приводы, синтетическая ткань, капсула переноса, тела-роботы, тяжёлый привод и манипуляторы. Синтетические тела собираются в сборочном цехе тел (вкладка «Гарнизон»).'),
        recipe(P + 'assembly_station', 'Aluminum, circuit boards, a crafting table and iron.', 'Алюминий, платы, верстак и железо.'),
        recipe(P + 'actuator', 'Actuators: bronze, iron and redstone.', 'Приводы: бронза, железо и красная пыль.'),
        recipe(P + 'synthetic_fiber', 'Synthetic fiber, the skin of synthetic bodies: string and a slime ball.', 'Синтетическая ткань — кожа синтетических тел: нитки и слизь.')
    ]),
    entry('armor_workstation', P + 'armor_workstation', 4, -1, ['assembly_station'], 'Armor Workstation', 'Станция брони', [
        block(P + 'armor_workstation', 'Armor plates, the heavy protective suit and the parts of power armor: the power frame and the hulls of three kinds. The armor itself is assembled in the heavy dock (Garrison tab).', 'Бронепластины, тяжёлый защитный костюм и детали силовой брони: силовой каркас и корпуса трёх видов. Саму броню собирают в тяжёлом сборочном доке (вкладка «Гарнизон»).'),
        recipe(P + 'armor_workstation', 'Titanium, actuators, an anvil and iron.', 'Титан, приводы, наковальня и железо.'),
        recipe(P + 'armor_plate', 'Armor plates: the shell of power armor and a part of later stations.', 'Бронепластины: корпус силовой брони и часть поздних станций.')
    ]),
    entry('implant_fabricator', P + 'implant_fabricator', 4, 1, ['assembly_station'], 'Implant Fabricator', 'Цех имплантов', [
        block(P + 'implant_fabricator', 'Gadgets for artificial bodies: armor plates of copper, iron or titanium, the sealing module, the jetpack.',
            'Гаджеты для искусственных тел: бронепластины из меди, железа или титана, модуль герметизации, джетпак.'),
        recipe(P + 'implant_fabricator', 'Iron, a circuit board, actuators and a smithing table.', 'Железо, плата, приводы и стол кузнеца.'),
        text('More in the tab of bodies.', 'Подробнее — во вкладке тел.')
    ]),
    entry('armor_upgrade_fabricator', P + 'armor_upgrade_fabricator', 5, -2, ['armor_workstation'], 'Armor Upgrade Fabricator', 'Цех модулей брони', [
        block(P + 'armor_upgrade_fabricator', 'Upgrades of power armor: plating of copper, iron or titanium, the compressed air module, the floodlight.',
            'Улучшения силовой брони: обшивка из меди, железа или титана, модуль сжатого воздуха, прожектор.'),
        recipe(P + 'armor_upgrade_fabricator', 'Iron, an armor plate, actuators and a smithing table.', 'Железо, бронепластина, приводы и стол кузнеца.'),
        text('They are put on with the mounting tool, made on a crafting table. More in the tab of armor.', 'Ставятся устройством монтажа, оно делается на верстаке. Подробнее — во вкладке брони.')
    ]),
    entry('weapon_workshop', P + 'weapon_workshop', 5, 0, ['armor_workstation'], 'Weapon Workshop', 'Оружейная мастерская', [
        block(P + 'weapon_workshop', 'Guns of power armor and their rounds: two rifles and a combat shotgun.', 'Оружие силовой брони и патроны к нему: две винтовки и боевой дробовик.'),
        recipe(P + 'weapon_workshop', 'Iron, an armor plate, circuit boards and a smithing table.', 'Железо, бронепластина, платы и стол кузнеца.'),
        text('More in the tab of armor.', 'Подробнее — во вкладке брони.')
    ]),
    entry('maintenance_station', P + 'maintenance_station', 2, 2, ['assembly_station'], 'Maintenance Station', 'Станция обслуживания', [
        block(P + 'maintenance_station', 'Repairs packed armor and bodies. The critical integrity of armor is mended only here.',
            'Чинит упакованную броню и тела. Критическая целостность брони чинится только здесь.'),
        recipe(P + 'maintenance_station', 'Iron, an actuator, circuit boards and an anvil.', 'Железо, привод, платы и наковальня.'),
        text('Put the packed armor or body in and add the materials: every two seconds the station uses one of them and 20 FE per tick.\n\nArmor: armor plates mend the critical integrity, iron ingots the structural one, up to the maximum with the plating of its upgrades. Robot bodies take iron ingots, synthetic bodies synthetic fiber. Since 1.5 the station also takes wear off bodies: actuators for robots, circuit boards for synthetics.',
            'Положите упакованную броню или тело и материалы: каждые две секунды станция тратит один предмет и 20 FE за тик.\n\nБроня: бронепластины чинят критическую целостность, железные слитки — структурную, до максимума с учётом обшивки улучшений. Роботизированные тела чинятся железом, синтетические — синтетической тканью. С 1.5 станция снимает и износ тел: у роботов приводами, у синтетических — платами.')
    ])
]);

// ================================================================ energy

category('energy', P + 'battery', 'Energy', 'Энергия', [
    entry('energy_basics', P + 'cable', 0, 0, [], 'Energy', 'Энергия', [
        text('Machines of the mod run on energy in FE (NeoForge Energy); it works with the machines and cables of other mods.\n\nStations use 20 FE per tick while they work; the air filtration unit, the decontamination chamber and the purge station use their own amounts. Every machine keeps a store of its own.',
            'Машины мода работают на энергии в FE (NeoForge Energy); она совместима с машинами и кабелями других модов.\n\nСтанции тратят 20 FE за тик, пока работают; у установки фильтрации, камеры и станции очистки — свой расход. У каждой машины свой запас.'),
        note('A generator gives energy to the blocks right next to it and into cables; the cable carries it to everything joined to it.', 'Генератор отдаёт энергию соседним блокам и в кабели; кабель несёт её ко всему, что к нему подключено.'),
        text('A right click opens the window of a generator, a solar panel or a battery: the store, the income and the use per tick, the state in a word and what to do about it. The window of a station shows the same energy column. The "?" button of every window opens its entry here.',
            'ПКМ открывает окно генератора, солнечной панели или аккумулятора: запас, приход и расход за тик, состояние словом и что с ним делать. Такая же колонка энергии есть в окне каждой станции. Кнопка «?» любого окна открывает его запись здесь.')
    ]),
    entry('combustion_generator', P + 'combustion_generator', -2, 1, ['energy_basics'], 'Combustion Generator', 'Топливный генератор', [
        block(P + 'combustion_generator', 'Burns anything a furnace burns, for as long as a furnace would, and makes 40 FE per tick meanwhile.', 'Жжёт всё, что жжёт печь, столько же времени, и делает при этом 40 FE за тик.'),
        recipe(P + 'combustion_generator', 'Iron, a furnace, copper and redstone — the first energy of the game.', 'Железо, печь, медь и красная пыль — первая энергия в игре.'),
        text('It stops burning while its store is full, so no fuel is wasted, and gives up to 200 FE per tick to its neighbours and cables. A hopper can bring fuel; an empty bucket after lava comes out.',
            'Пока запас полон, он не жжёт топливо — ничего не пропадает — и отдаёт до 200 FE за тик соседям и в кабели. Топливо может подавать воронка; пустое ведро после лавы она забирает.')
    ]),
    entry('solar_panel', P + 'solar_panel', 2, 1, ['energy_basics'], 'Solar Panel', 'Солнечная панель', [
        block(P + 'solar_panel', '8 FE per tick in daylight under the open sky; nothing at night and in rain, a quarter in a dust storm.', '8 FE за тик днём под открытым небом; ночью и в дождь — ничего, в пыльную бурю — четверть.'),
        recipe(P + 'solar_panel', 'Glass, aluminum, a circuit board and iron.', 'Стекло, алюминий, плата и железо.'),
        note('A panel gives energy only downwards: put the cable or the machine under it. It is placed like stairs, its high edge away from you.', 'Панель отдаёт энергию только вниз: кабель или машину ставьте под неё. Ставится как ступенька, высоким краем от вас.')
    ]),
    entry('radioisotope_generator', P + 'radioisotope_generator', -2, 3, ['combustion_generator'], 'Radioisotope Generator', 'Радиоизотопный генератор', [
        block(P + 'radioisotope_generator', 'Makes 24 FE per tick all the time, with no fuel and in any weather; holds 40 000 FE. It gives energy to its neighbours and cables, and a comparator reads its charge.',
            'Вырабатывает 24 FE за тик всегда, без топлива и в любую погоду; хранит 40 000 FE. Отдаёт энергию соседям и в кабели, компаратор читает заряд.'),
        recipe(P + 'radioisotope_generator', 'Titanium, uranium, processors and a power cell: a late machine.', 'Титан, уран, процессоры и энергоячейка: поздняя машина.'),
        note('It radiates around itself, 3 units next to it and up to 6 blocks. Put it behind walls, away from where you live and work: each solid block halves it.',
            'Он фонит вокруг: 3 единицы вплотную, до 6 блоков. Поставьте его за стенами, подальше от жилья и работы: каждый сплошной блок ослабляет излучение вдвое.')
    ]),
    entry('cable', P + 'cable', 0, 2, ['energy_basics'], 'Energy Cable', 'Энергокабель', [
        item(P + 'cable', 'Joins generators, batteries and machines, of this mod and of others. A cable network can be up to 4096 cables long.', 'Соединяет генераторы, аккумуляторы и машины — этого мода и других. Сеть кабеля — до 4096 кусков.'),
        recipe(P + 'cable', 'Copper, redstone, copper: six cables.', 'Медь, красная пыль, медь: шесть кабелей.'),
        text('Energy put into a cable goes to every machine on it that takes energy: an equal share each, then what is left in turn.\n\nSince 1.4.0 life support comes first: while the air filtration unit and the other life support blocks are short, production stations on the same cable wait. The cable also passes through the wall of a sealed room without letting the air out.',
            'Энергия, отданная в кабель, идёт ко всем машинам на нём, которые её принимают: сначала поровну, остаток по очереди.\n\nС 1.4.0 первым идёт жизнеобеспечение: пока установке фильтрации и другим блокам жизнеобеспечения не хватает, станции производства на том же кабеле ждут. Кабель проходит сквозь стену герметичного помещения, не выпуская воздух.')
    ]),
    entry('battery', P + 'battery', 2, 3, ['cable'], 'Battery', 'Аккумулятор', [
        block(P + 'battery', 'Stores 500 000 FE. It takes energy on every side and gives it only through its front, marked with an arrow.', 'Хранит 500 000 FE. Принимает энергию со всех сторон и отдаёт только через переднюю сторону со стрелкой.'),
        recipe(P + 'battery', 'Lithium, redstone, a power cell and iron.', 'Литий, красная пыль, энергоячейка и железо.'),
        text('Put it between generators and the machines, front towards the machines: it never sends energy back the way it came. Up to 1000 FE per tick in and out. A comparator reads its charge; its screen glows while the charge changes.',
            'Ставьте его между генераторами и машинами передом к машинам: обратно он энергию не отдаёт. До 1000 FE за тик на вход и выход. Компаратор читает заряд; экран светится, пока заряд меняется.')
    ])
]);

// ================================================================ bodies

const bodyClass = (id, x, y, parents, en, ru, captionEn, captionRu, recipeEn, recipeRu) => entry(id, P + id, x, y, parents, en, ru, [
    entity(P + id, captionEn, captionRu),
    recipe(P + id, recipeEn, recipeRu)
]);

category('bodies', P + 'basic_robot_body', 'Bodies', 'Тела', [
    entry('consciousness', P + 'transfer_capsule', -4, 0, [], 'Transfer of Consciousness', 'Перенос сознания', [
        text('Your mind can leave the human body and live in an artificial one. The human body stays behind in the transfer capsule; there it is safe from hunger but not from attack.',
            'Сознание может покинуть человеческое тело и жить в искусственном. Человеческое тело остаётся в капсуле переноса: там оно не голодает, но уязвимо для ударов.'),
        block(P + 'transfer_capsule', 'The transfer capsule, two blocks high, made at the assembly station.', 'Капсула переноса в два блока высотой, делается на сборочной станции.'),
        recipe(P + 'transfer_capsule'),
        text('Place a body from its item. Right-click the capsule: it lists all your bodies — class, integrity, distance, state — with a button "Transfer". A body must stand within 16 blocks of the capsule.\n\nZ returns you to the human body. If the artificial body is destroyed, the mind comes back by itself; without a human body it goes to a spare body, and with no bodies left an ordinary death follows.',
            'Поставьте тело из предмета. ПКМ по капсуле — список всех ваших тел (класс, прочность, расстояние, состояние) с кнопкой «Перенестись». Тело должно стоять не дальше 16 блоков от капсулы.\n\nZ возвращает в человеческое тело. Если искусственное тело уничтожено, сознание возвращается само; без человеческого тела — переходит в запасное, а если тел не осталось, наступает обычная смерть.'),
        note('Bodies and their inventories survive leaving the game and a server restart.', 'Тела и их инвентарь переживают выход из игры и перезапуск сервера.')
    ]),
    bodyClass('basic_robot_body', -2, 0, ['consciousness'], 'Basic Robot', 'Базовый робот',
        'Class 1, robotic. Integrity 20, armor 2, speed ×0.85. One gadget slot.', 'Класс 1, роботизированный. Прочность 20, броня 2, скорость ×0,85. Один слот гаджета.',
        'The first body, made at the assembly station.', 'Первое тело, делается на сборочной станции.'),
    bodyClass('improved_robot_body', 0, 0, ['basic_robot_body'], 'Improved Robot', 'Улучшенный робот',
        'Class 2, robotic. Integrity 26, armor 4, speed ×0.95, damage +0.5. Two gadget slots.', 'Класс 2, роботизированный. Прочность 26, броня 4, скорость ×0,95, урон +0,5. Два слота гаджетов.',
        'A better body is made from the one before it; its gadgets go over to the new one.', 'Лучшее тело делается из предыдущего; его гаджеты переходят в новое.'),
    bodyClass('advanced_synthetic_body', 2, 0, ['improved_robot_body'], 'Advanced Synthetic', 'Продвинутый синтетик',
        'Class 3, synthetic. Integrity 30, armor 6, speed ×1.0, damage +1. Mends itself slowly. Three slots.', 'Класс 3, синтетический. Прочность 30, броня 6, скорость ×1,0, урон +1. Понемногу чинится сам. Три слота.',
        'Synthetic bodies need synthetic fiber.', 'Синтетическим телам нужна синтетическая ткань.'),
    bodyClass('hightech_synthetic_body', 4, 0, ['advanced_synthetic_body'], 'High-Tech Synthetic', 'Высокотехнологичный синтетик',
        'Class 4, synthetic. Integrity 36, armor 8, speed ×1.1, damage +2. Four slots.', 'Класс 4, синтетический. Прочность 36, броня 8, скорость ×1,1, урон +2. Четыре слота.',
        'Titanium, processors and a power cell.', 'Титан, процессоры и энергоячейка.'),
    bodyClass('premium_synthetic_body', 4, 2, ['hightech_synthetic_body'], 'Premium Synthetic', 'Премиальный синтетик',
        'Class 5, synthetic. Integrity 40, armor 10, speed ×1.2, damage +3, the fastest self-repair. Five slots.',
        'Класс 5, синтетический. Прочность 40, броня 10, скорость ×1,2, урон +3, быстрее всех чинится сам. Пять слотов.',
        'The best body of the mod: it also needs netherite and an echo shard. It is the only one that eats golden apples and drinks potions, and the only one they work on.', 'Лучшее тело мода: ему нужны ещё незерит и эхо-осколок. Единственное ест золотые яблоки и пьёт зелья, и только на него они действуют.'),
    entry('body_life', P + 'repair_kit', -2, 2, ['basic_robot_body'], 'Life in a Body', 'Жизнь в теле', [
        text('Instead of hearts a body has an integrity bar; it has no hunger. Bodies of classes 1–4 neither eat nor drink, and potions do not work on them. No machine feels potions either.\n\nBodies do not wear ordinary armor, elytra, pumpkins or heads. Their inventory is their own: in place of armor slots it has a panel with the class, integrity and gadget slots.',
            'Вместо сердец у тела полоса прочности, голода нет. Тела классов 1–4 не едят и не пьют, зелья на них не действуют. На машины зелья тоже не действуют.\n\nОбычную броню, элитры, тыкву и головы тела не носят. Инвентарь у тела свой: вместо слотов брони — панель с классом, прочностью и слотами гаджетов.'),
        text('Synthetic bodies (classes 3–5) mend themselves a few seconds after damage, while they have charge; it costs charge.\n\nAn empty body stands like a solid thing: you can stand on it and nothing pushes it away. Since 1.5 every body runs on charge — see Body Charge.',
            'Синтетические тела (классы 3–5) понемногу чинятся сами через несколько секунд после урона, пока есть заряд; на это уходит заряд.\n\nПустое тело стоит как твёрдый предмет: на него можно встать, его ничто не сдвигает. С 1.5 каждое тело работает на заряде — см. «Заряд тела».'),
        item(P + 'repair_kit', 'The repair kit mends 35% of integrity in 4 seconds; damage breaks the repair off.\n\nA destroyed body (empty or with you in it) does not vanish: its wreck stays. It cannot be repaired, but the repair wrench with Shift takes it apart for parts.', 'Ремкомплект за 4 секунды чинит 35% прочности; урон прерывает ремонт.\n\nУничтоженное тело (пустое или с вами внутри) не исчезает: остаётся его остов. Починить его нельзя, но ремонтный ключ с Shift разбирает его на детали.'),
        recipe(P + 'repair_kit'),
        note('A packed body is mended at the maintenance station: robots with iron, synthetics with synthetic fiber.', 'Упакованное тело чинит станция обслуживания: роботов — железом, синтетиков — синтетической тканью.')
    ]),
    entry('body_modification', P + 'body_modification_station', 2, -2, ['advanced_synthetic_body'], 'Body Modification', 'Модификация тел', [
        block(P + 'body_modification_station', 'Puts gadgets into a packed body and takes them out.', 'Ставит гаджеты в упакованное тело и снимает их.'),
        recipe(P + 'body_modification_station'),
        text('Put the packed body in and pick a gadget: installing takes 5 seconds and energy, removing is instant. A body has as many gadget slots as its class — from one to five.\n\nWhen a body is made into a better one at the assembly station, its gadgets go over; those that do not fit come back as items.',
            'Положите упакованное тело и выберите гаджет: установка занимает 5 секунд и энергию, снятие мгновенно. Слотов гаджетов у тела столько, каков его класс, — от одного до пяти.\n\nКогда тело улучшают на сборочной станции, гаджеты переходят в новое; лишние возвращаются предметами.')
    ]),
    entry('gadgets', P + 'jetpack', 4, -2, ['body_modification'], 'Gadgets', 'Гаджеты', [
        text('Gadgets are made at the implant fabricator.\n\nArmor plates add armor: copper +1, iron +2, titanium +3 and +1 toughness, for each plate. Different materials do not mix on one body.',
            'Гаджеты делаются в цехе имплантов.\n\nБронепластины добавляют броню: медь +1, железо +2, титан +3 и +1 к стойкости — за каждую пластину. Разные материалы на одном теле не смешиваются.'),
        recipe(P + 'titanium_plating'),
        item(P + 'sealing_module', 'The sealing module keeps the air under water and, since 1.3, keeps acid and dust off the body. It does not save from being stuck in blocks.',
            'Модуль герметизации сохраняет воздух под водой, а с 1.3 защищает тело от кислоты и пыли. От удушья в блоках не спасает.'),
        recipe(P + 'sealing_module'),
        item(P + 'jetpack', 'The jetpack: hold jump in the air to rise up to 8 blocks above the ground under the body. 6 seconds of thrust, refilled only on the ground; with none left the body falls as usual.',
            'Джетпак: удерживайте прыжок в воздухе — тело поднимается до 8 блоков над землёй под собой. 6 секунд тяги, пополняется только на земле; без тяги тело падает как обычно.'),
        recipe(P + 'jetpack'),
        item(P + 'extra_battery', 'The extra battery adds 40 000 FE to the charge of a body and takes one slot.', 'Дополнительный аккумулятор добавляет телу 40 000 FE заряда и занимает один слот.'),
        recipe(P + 'extra_battery'),
        item(P + 'cooling_module', 'The cooling module takes heat away all the time: a body with it overheats much later.', 'Модуль охлаждения постоянно отводит тепло: тело с ним перегревается гораздо позже.'),
        recipe(P + 'cooling_module'),
        item(P + 'emi_shielding', 'The electronics shielding takes away 90% of the interference of an EMI storm; the recipe is in the entry EMI Storm.',
            'Экранирование электроники гасит 90% помех ЭМИ-бури; рецепт — в записи «ЭМИ-буря».')
    ]),
    entry('body_wear', P + 'actuator', -4, 2, ['body_life'], 'Wear', 'Износ', [
        text('Since 1.5 a body has a second scale beside integrity: wear, from 0 to 100%. Integrity is lost to blows, falls, fire and weapons. Wear is the tiredness of the mechanisms: it grows slowly with work, fast while the body is overheated, and from acid rain, dust and faults in an EMI storm.',
            'С 1.5 у тела вторая шкала рядом с прочностью — износ, от 0 до 100%. Прочность отнимают удары, падения, огонь и оружие. Износ — усталость механизмов: медленно копится от работы, быстро — пока тело перегрето, а ещё от кислотного дождя, пыли и сбоев в ЭМИ-бурю.'),
        text('25%: more charge used. 50%: slower, half the self-repair, faster heating. 75%: weaker blows. 100%: critical — half the integrity, much slower, no self-repair.\n\nA worn body is never destroyed by wear and stays under control.',
            '25%: заряд тратится быстрее. 50%: медленнее, самовосстановление вдвое слабее, нагрев быстрее. 75%: удары слабее. 100%: критический — прочность вдвое ниже, тело гораздо медленнее, самовосстановления нет.\n\nИзнос никогда не уничтожает тело и не отнимает управление.'),
        text('Wear does not mend by itself and not with a repair kit. Pack the body and service it at the maintenance station: actuators take wear off robots, circuit boards off synthetic bodies, 10% each. Better bodies wear more slowly.',
            'Износ не проходит сам и не снимается ремкомплектом. Упакуйте тело и обслужите его на станции обслуживания: у роботов износ снимают приводы, у синтетических — платы, по 10% за штуку. Лучшие тела изнашиваются медленнее.'),
        recipe(P + 'actuator', 'An actuator: wear of robot bodies.', 'Привод — от износа роботов.'),
        recipe(P + 'circuit_board', 'A circuit board: wear of synthetic bodies.', 'Плата — от износа синтетиков.')
    ]),
    entry('body_heat', P + 'cooling_module', 2, 2, ['body_charge'], 'Overheating', 'Перегрев', [
        text('Since 1.5 a body heats up. Running, blows, mining and above all the jetpack heat it, and so do deserts, badlands, the Nether, fire, lava and magma close by.\n\nRest, shade, rain, cold lands and most of all water cool it. Better bodies cool faster.',
            'С 1.5 тело нагревается. Его греют бег, удары, добыча и сильнее всего джетпак, а ещё пустыни, столовые горы, Незер, огонь, лава и магма рядом.\n\nОстужают покой, тень, дождь, холодные земли и сильнее всего вода. Лучшие тела остывают быстрее.'),
        text('From 70 the body warns. Above 85 it throttles: slower, weaker blows, no jetpack. At 100 it has overheated: it stays throttled and wears fast until it cools below 85.\n\nOverheating never destroys a body and never takes control: lead it into water or shade.',
            'С 70 тело предупреждает. Выше 85 сбрасывает мощность: медленнее, удары слабее, джетпак не работает. На 100 тело перегрелось: остаётся слабым и быстро изнашивается, пока не остынет ниже 85.\n\nПерегрев никогда не уничтожает тело и не отнимает управление: отведите его в воду или тень.'),
        note('A power armor does not heat up: a body inside one only cools. An empty body standing in the world cools down too.',
            'Силовая броня не нагревается: тело в ней только остывает. Пустое тело, стоящее в мире, тоже остывает.')
    ]),
    entry('body_charge', P + 'body_battery', 0, 2, ['body_life'], 'Body Charge', 'Заряд тела', [
        text('Since 1.5 every artificial body runs on charge (FE). Walking, running, blows, breaking blocks, self-repair and above all the jetpack spend it. An empty body standing in the world keeps its charge; it goes with the body when you enter it, leave it or pack it.',
            'С 1.5 каждое искусственное тело работает на заряде (FE). Его тратят шаг, бег, удары, добыча, самовосстановление и сильнее всего джетпак. Пустое тело, стоящее в мире, заряд не тратит; заряд переходит вместе с телом, когда вы в него входите, выходите или упаковываете его.'),
        text('A full basic body lasts about a game day of work, the premium one about four.\n\nBelow 20% the body warns and slows down. At 0% it is in emergency mode: slow walking, no running, jumping, jetpack or self-repair, slow mining. You keep control; Z always returns you home.',
            'Полного базового тела хватает примерно на игровой день работы, премиального — на четыре.\n\nНиже 20% тело предупреждает и замедляется. На 0% — аварийный режим: медленный шаг, без бега, прыжков, джетпака и самовосстановления, добыча медленнее. Управление остаётся, Z всегда возвращает домой.'),
        block(P + 'charging_pad', 'A body standing on the pad, empty or yours, is charged from the cable.', 'Тело на платформе, пустое или ваше, заряжается от кабеля.'),
        recipe(P + 'charging_pad'),
        item(P + 'body_battery', 'Hold right-click in a body: in 3 seconds it hands over its charge. Damage breaks it off.', 'Удерживайте ПКМ в теле: за 3 секунды он отдаст заряд. Урон прерывает.'),
        recipe(P + 'body_battery'),
        note('Charge the body battery in the pad: right-click the pad with it, right-click with an empty hand to take it back. Chargers of other mods work too.',
            'Аккумулятор тела заряжается в платформе: ПКМ по ней с аккумулятором, ПКМ пустой рукой — забрать. Подходят и зарядники других модов.'),
        note('In the HUD, above the integrity bar: thin bars of heat, charge and wear, each with its mark, and the numbers in the panel. Marks right of the integrity bar warn: no charge, overheating, critical wear, interference.',
            'В HUD над полосой прочности — тонкие полосы нагрева, заряда и износа, у каждой свой значок, а цифры — в панели. Значки справа от полосы прочности предупреждают: нет заряда, перегрев, критический износ, помехи.')
    ])
]);

// ================================================================ power armor

category('armor', P + 'power_armor', 'Power Armor', 'Силовая броня', [
    entry('power_armor', P + 'power_armor', -3, 0, [], 'Power Armor', 'Силовая броня', [
        entity(P + 'power_armor', 'A walking suit of armor for a human or a body inside it.', 'Шагающая броня для человека или тела внутри.'),
        recipe(P + 'dock_power_armor', 'Assembled in the heavy dock (see the Garrison tab).', 'Собирается в тяжёлом сборочном доке (вкладка «Гарнизон»).'),
        text('Place it from its item. Right-click to climb in, Shift to get out; the combat armor opens first: the chest plate swings down, the visor lifts. The pilot is protected: all damage goes to the armor.\n\nArmor strikes with both hands for more damage, reaches farther and jumps higher; items in its fists keep their poses — bow, crossbow, trident, shield.',
            'Ставится из предмета. ПКМ — сесть, Shift — выйти; боевая броня сначала раскрывается: грудная плита откидывается, забрало поднимается. Пилот защищён: весь урон получает броня.\n\nБроня бьёт обеими руками сильнее, дотягивается дальше и прыгает выше; предметы в её кулаках держатся как надо — лук, арбалет, трезубец, щит.'),
        note('In armor the 9th hotbar slot becomes the ability slot; what was in it comes back when you get out.', 'В броне 9-й слот хотбара становится слотом способности; то, что в нём лежало, вернётся после выхода.')
    ]),
    entry('integrity', P + 'repair_wrench', -1, -1, ['power_armor'], 'Integrity and Repair', 'Целостность и ремонт', [
        text('Armor has two bars. Structural integrity takes ordinary hits and comes back by itself after a while. Critical integrity is worn by explosions and fire.\n\nAt zero structural integrity the armor shuts down. At zero critical it becomes a wreck that can only be taken apart.',
            'У брони две шкалы. Структурная целостность принимает обычные удары и сама восстанавливается через время. Критическая изнашивается от взрывов и огня.\n\nПри нулевой структурной броня отключается. При нулевой критической становится развалиной, которую можно только разобрать.'),
        item(P + 'repair_wrench', 'The repair wrench mends structural integrity in the field with iron. Shift with the wrench packs the armor into its item.', 'Ремонтный ключ в поле чинит структурную целостность железом. Shift с ключом упаковывает броню в предмет.'),
        recipe(P + 'repair_wrench'),
        note('Critical integrity is mended only at the maintenance station, with armor plates.', 'Критическая целостность чинится только на станции обслуживания — бронепластинами.')
    ]),
    entry('emergency', P + 'rescue_tool', 1, -1, ['integrity'], 'Emergency Exit', 'Аварийный выход', [
        text('A shut-down armor holds its pilot. Hold V inside to blow the hatch and climb out.',
            'Отключённая броня держит пилота. Удерживайте V внутри, чтобы сбросить люк и выбраться.'),
        item(P + 'rescue_tool', 'The rescue tool pulls a pilot out of armor from outside.', 'Аварийный инструмент вытаскивает пилота из брони снаружи.'),
        recipe(P + 'rescue_tool')
    ]),
    entry('variants', P + 'mobile_power_armor', -1, 1, ['power_armor'], 'Three Kinds of Armor', 'Три вида брони', [
        text('Combat armor: structural 100, critical 50, the strongest blows; with the ability slot chosen it hits harder.\n\nMobile armor: 70 and 35, faster, jumps higher and falls up to 15 blocks without harm; with the slot chosen it runs faster.\n\nWorker armor: 60 and 30, mines like a diamond tool; B switches between 3×3 and one block; with the slot chosen it mines.',
            'Боевая: структурная 100, критическая 50, самые сильные удары; с выбранным слотом способности бьёт ещё сильнее.\n\nМобильная: 70 и 35, быстрее, прыгает выше и падает до 15 блоков без урона; с выбранным слотом бежит быстрее.\n\nРабочая: 60 и 30, добывает как алмазный инструмент; B переключает 3×3 и один блок; с выбранным слотом добывает.'),
        recipe(P + 'dock_mobile_power_armor', 'Mobile armor, in the heavy dock.', 'Мобильная броня, в тяжёлом доке.'),
        recipe(P + 'dock_worker_power_armor', 'Worker armor, in the heavy dock.', 'Рабочая броня, в тяжёлом доке.')
    ]),
    entry('armor_upgrades', P + 'upgrade_mounting_tool', 1, 1, ['variants'], 'Armor Upgrades', 'Улучшения брони', [
        text('With the mounting tool, Shift + right-click your own empty armor: a window with 7 slots of hull parts opens. Putting an upgrade into a slot installs it, taking it out removes it. A banner goes on the back.',
            'Устройство монтажа: Shift + ПКМ по своей пустой броне открывает окно с 7 слотами частей корпуса. Положить улучшение в слот — установить, забрать — снять. Знамя ставится на спину.'),
        recipe(P + 'upgrade_mounting_tool'),
        text('Plating per part: copper +10, iron +20, titanium +30 structural (+5 critical). Compressed air: higher jump, safer fall. Floodlight (N): light where you look.',
            'Обшивка поднимает максимум структурной целостности за каждую часть: медь +10, железо +20, титан +30 и +5 критической. Модуль сжатого воздуха повышает прыжок и безопасную высоту падения. Прожектор (N) освещает то, куда смотрит пилот.'),
        recipe(P + 'armor_titanium_plating'),
        recipe(P + 'compressed_air_module'),
        recipe(P + 'floodlight')
    ]),
    entry('weapons', P + 'assault_rifle', 1, 3, ['variants'], 'Weapons', 'Оружие', [
        text('Guns fire only from working power armor: left click fires, right click aims, R reloads. Without armor a gun can be carried, but it is a heavy load and does not fire. Each gun has its own rounds, made at the weapon workshop.',
            'Оружие стреляет только из работающей силовой брони: ЛКМ — огонь, ПКМ — прицеливание, R — перезарядка. Без брони его можно носить, но это тяжёлый груз, и оно не стреляет. У каждого оружия свои патроны, они делаются в оружейной мастерской.'),
        item(P + 'assault_rifle', 'Assault rifle: automatic, 30 rounds, 6 damage a bullet, 64 blocks.', 'Автоматическая винтовка: очередями, 30 патронов, 6 урона за пулю, 64 блока.'),
        recipe(P + 'assault_rifle'),
        recipe(P + 'assault_rifle_ammo'),
        item(P + 'battle_rifle', 'Battle rifle: one shot at a time, 10 rounds, 18 damage, 128 blocks. With the right button you look through its optical sight: about three times closer, a reticle with hold-over marks below the middle for far targets.', 'Полуавтоматическая винтовка: по одному выстрелу, 10 патронов, 18 урона, 128 блоков. ПКМ — взгляд в оптический прицел: примерно втрое ближе, сетка с метками ниже центра для дальних целей.'),
        recipe(P + 'battle_rifle'),
        recipe(P + 'battle_rifle_ammo'),
        item(P + 'combat_shotgun', 'Combat shotgun: 6 shells, 8 pellets of 4 damage, 24 blocks; reloaded a shell at a time.', 'Боевой дробовик: 6 патронов, 8 дробин по 4 урона, 24 блока; заряжается по одному патрону.'),
        recipe(P + 'combat_shotgun'),
        recipe(P + 'shotgun_shell')
    ]),
    entry('arsenal', P + 'battle_rifle', 3, 3, ['weapons'], 'Arsenal', 'Арсенал', [
        text('The weapons of power armor fire in one of seven ways. A ray: the bullet hits at once (rifles, shotgun). A projectile: a grenade or a rocket flies and falls, and may burst. Spin-up: while the trigger is held the barrels spin up, then fire without a pause; let go and they slow down. Charge: hold the trigger and let go; the longer the charge, the stronger the shot, and the ray passes through several targets; a short tap fires nothing and spends nothing. A stream: a short cone of fire burns everything in it that is not behind a wall. An arc: it jumps from the first target to the nearest next one, weaker each time. A heavy blow: a swing, then a blow at everything within reach in front; blows in a series grow stronger and knock back.\n\nThe helmet shows the spin-up or the charge as a thin bar under the magazine.',
            'Оружие силовой брони стреляет одним из семи способов. Луч: пуля попадает сразу (винтовки, дробовик). Снаряд: граната или ракета летит по дуге и может разорваться. Раскрутка: пока спуск зажат, стволы раскручиваются, затем стреляют без пауз; отпустите — замедляются. Заряд: зажмите спуск и отпустите; чем дольше заряд, тем сильнее выстрел, и луч пробивает несколько целей; короткое нажатие не стреляет и ничего не тратит. Струя: короткий конус огня поджигает всё, что в нём и не за стеной. Дуга: перескакивает с первой цели на ближайшую следующую, каждый раз слабее. Тяжёлый удар: замах, затем удар по всему в досягаемости впереди; удары серией сильнее и отбрасывают.\n\nРаскрутку или заряд шлем показывает тонкой полосой под магазином.'),
        text('A caliber can have kinds of rounds: standard, armor-piercing, incendiary, EMP. Alt+R chooses the kind for the next reload; the helmet shows it after an arrow. Reloading another kind takes out the rounds left in the magazine and returns them to the inventory: nothing is lost.',
            'У калибра бывают разновидности патронов: обычные, бронебойные, зажигательные, ЭМИ. Alt+R выбирает разновидность для следующей перезарядки; шлем показывает её после стрелки. Перезарядка другой разновидностью вынимает оставшиеся в магазине патроны и возвращает их в инвентарь: ничего не теряется.'),
        text('Armor-piercing rounds: weaker against the living, stronger against plates and machines. Incendiary: set the living on fire, little use against machines. EMP: nearly useless against the living; a machine they hit stops for a moment (a heavy machine for half as long) and cannot be stopped again right after. Every caliber has all three; they are made at the weapon workshop from standard rounds and titanium, a fire charge, or copper and a circuit board.',
            'Бронебойные: слабее по живому, сильнее по броне и машинам. Зажигательные: поджигают живое, против машин почти бесполезны. ЭМИ: по живому почти ничего; машина, в которую они попали, на мгновение замирает (тяжёлая — вдвое короче), и сразу второй раз её не остановить. У каждого калибра есть все три; делаются в оружейной мастерской из обычных патронов и титана, огненного заряда или меди с платой.'),
        recipe(P + 'assault_rifle_ammo_armor_piercing'),
        recipe(P + 'assault_rifle_ammo_incendiary'),
        recipe(P + 'assault_rifle_ammo_emp'),
        item(P + 'heavy_machine_gun', 'Heavy machine gun: hold the trigger and the barrels spin up for a second and a quarter, then it fires 10 rounds a second from a belt of 100. Holds back waves and infantry; weaker against heavy machines. Heavy: the armor walks slower with it in hand.',
            'Тяжёлый пулемёт: зажмите спуск — стволы раскручиваются секунду с четвертью, затем 10 выстрелов в секунду из ленты на 100. Сдерживает волны и пехоту; слабее против тяжёлых машин. Тяжёлый: с ним в руках броня идёт медленнее.'),
        recipe(P + 'heavy_machine_gun'),
        recipe(P + 'heavy_machine_gun_ammo'),
        item(P + 'heavy_rifle', 'Heavy rifle: hold the trigger to charge for a second and a half and let go; a full charge does 40 damage and passes through three targets. Five rounds, a strong scope. Against machines and heavy machines far away.',
            'Крупнокалиберная винтовка: зажмите спуск — заряд копится полторы секунды, отпустите — выстрел; полный заряд наносит 40 урона и пробивает три цели. Пять патронов, сильный прицел. Против машин и тяжёлых машин на дальности.'),
        recipe(P + 'heavy_rifle'),
        recipe(P + 'heavy_rifle_ammo')
    ]),
    entry('damage_classes', P + 'battle_rifle_ammo', 5, 3, ['arsenal'], 'Targets and Damage', 'Цели и урон', [
        text('Every target has a protection class. Living: people, animals, mutants. Armored living: the brute, the Butcher, power armor and its pilot. Machine: robots of the ruins, the garrison, robots of the mind. Heavy machine: mechs, the Strider, the Siege crab, the Calamity.\n\nEach weapon and each kind of rounds hurts each class by its own multiplier; the two multiply. Armor-piercing rounds are good against plates and machines, incendiary against the living, EMP against machines. No weapon is best against everything.',
            'У каждой цели есть класс защиты. Живое: люди, животные, мутанты. Бронированное живое: громила, Мясник, силовая броня и её пилот. Машина: роботы руин, гарнизона, роботы разума. Тяжёлая машина: мехи, Ходок, Осадный краб, «Бедствие».\n\nКаждое оружие и каждая разновидность патронов бьют каждый класс со своим множителем; множители перемножаются. Бронебойные хороши против брони и машин, зажигательные — против живого, ЭМИ — против машин. Оружия, лучшего против всех, нет.')
    ]),
    entry('explosives', P + 'grenade_launcher', 5, 5, ['arsenal'], 'Explosives and Fire', 'Взрывчатка и огонь', [
        item(P + 'grenade_launcher', 'Grenade launcher: a drum of six, loaded a grenade at a time. A grenade flies in an arc and bursts on hitting something or after three seconds. Fragmentation: breaks blocks; incendiary: sets fires and burns the living; EMP: stops machines around, breaks nothing.',
            'Гранатомёт: барабан на шесть, заряжается по одной гранате. Граната летит по дуге и рвётся при попадании или через три секунды. Осколочная ломает блоки; зажигательная поджигает местность и живое; ЭМИ останавливает машины вокруг и ничего не ломает.'),
        recipe(P + 'grenade_launcher'),
        recipe(P + 'grenade'),
        recipe(P + 'grenade_incendiary'),
        recipe(P + 'grenade_emp'),
        item(P + 'rocket_launcher', 'Rocket launcher: fires the rockets of the garrison, one at a time. Aim at a target and hold it under the crosshair for a second: a beep, the bar of the helmet turns red, and the rocket follows the target. Against mechs and the Calamity. Your own machines, faction mates and allies are never locked on.',
            'Ракетная установка: стреляет ракетами гарнизона, по одной. Прицельтесь и держите цель в перекрестии секунду: сигнал, полоса шлема краснеет — ракета пойдёт за целью. Против мехов и «Бедствия». Свои машины, соратники и союзники не захватываются.'),
        recipe(P + 'rocket_launcher'),
        item(P + 'flamethrower', 'Flamethrower: a short cone of fire, nine blocks, ten puffs a second from a tank of sixty. Burns swarms, mutants and the Rattlers up close; little use against machines. The stream sets fire where it hits.',
            'Огнемёт: короткий конус огня на девять блоков, десять выдохов в секунду из баллона на шестьдесят. Жжёт рои, мутантов и «Костяков» вблизи; против машин почти бесполезен. Струя поджигает то, во что упирается.'),
        recipe(P + 'flamethrower'),
        recipe(P + 'flamethrower_fuel'),
        text('Bursts break blocks and fire spreads, as with TNT and lava. On the land of a faction in peace nothing is broken or burned: only its own members and, during an active war, its enemies may. A burst close by hurts your own armor too. The server can turn both off.',
            'Взрывы ломают блоки, огонь расходится — как от TNT и лавы. На земле фракции в мирное время ничего не ломается и не горит: это могут только её участники и, во время войны, её враги. Взрыв рядом ранит и вашу броню. Сервер может выключить и то и другое.')
    ]),
    entry('survivor_weapons', P + 'carbine', -1, 3, ['weapons'], 'Survivor Weapons', 'Оружие выживших', [
        text('Without power armor a human or an artificial body has weapons of its own, lighter and weaker than the armor\'s but made sooner, from iron and copper at the weapon workshop. Left click fires, hold the right button to aim (the walk slows, the spread narrows), R reloads. A pilot cannot use them: the fists of the armor are too big.\n\nHow well a shot goes depends on who fires: a human as usual; the robots T1 and T2 spread their shots wider and kick harder, the synthetics T4 and T5 shoot better than a human.',
            'Без силовой брони у человека и искусственного тела есть своё оружие — легче и слабее оружия брони, но делается раньше, из железа и меди в оружейной мастерской. ЛКМ — огонь, ПКМ (удерживать) — прицел (шаг медленнее, разброс уже), R — перезарядка. Пилоту брони оно не годится: кулаки брони слишком велики.\n\nМеткость зависит от того, кто стреляет: человек — обычно; роботы Т1 и Т2 сильнее разбрасывают и сильнее отдают, синтетики Т4 и Т5 стреляют точнее человека.'),
        item(P + 'pistol', 'Pistol: one shot at a time, 12 rounds, quick to take out. The first gun of a survivor.', 'Пистолет: по одному выстрелу, 12 патронов, быстро достаётся. Первое оружие выжившего.'),
        recipe(P + 'pistol'),
        item(P + 'submachine_gun', 'Submachine gun: pistol rounds in long bursts, 30 in the magazine, a short reach. Against swarms and hounds up close.', 'Пистолет-пулемёт: пистолетные патроны длинными очередями, 30 в магазине, бьёт недалеко. Против роёв и псов вблизи.'),
        recipe(P + 'submachine_gun'),
        item(P + 'carbine', 'Carbine: its own rounds, single shots or short bursts, a small sight. The main gun of a survivor at a middle distance.', 'Карабин: свои патроны, одиночными и короткими очередями, малый прицел. Основное оружие выжившего на средней дистанции.'),
        recipe(P + 'carbine'),
        recipe(P + 'pistol_ammo'),
        recipe(P + 'carbine_ammo'),
        recipe(P + 'pistol_ammo_armor_piercing'),
        item(P + 'survivor_machete', 'Survivor\'s machete: strikes faster than a sword and a little weaker; cuts leaves and webs. Combat androids fight with it too.', 'Тесак выжившего: бьёт быстрее меча и чуть слабее; режет листву и паутину. Боевые андроиды тоже им сражаются.'),
        recipe(P + 'survivor_machete'),
        text('Combat androids of the garrison fire the pistol, the submachine gun and the carbine by their target rules, with rounds from their gear; wanderers in protective gear and android wanderers carry them too.',
            'Боевые андроиды гарнизона стреляют из пистолета, пистолета-пулемёта и карабина по своим правилам цели, патронами из своего снаряжения; странники в защитном снаряжении и андроиды-странники тоже носят такое оружие.')
    ]),
    entry('shield_projector', P + 'shield_projector', -1, 5, ['survivor_weapons'], 'Shield Projector', 'Щит-проектор', [
        item(P + 'shield_projector', 'Field shield projector: right click raises a translucent wall of force in front of you, 3 by 2 blocks (from power armor 5 by 3), for 10 seconds; then it rests for 30. Bullets, arrows, projectiles, spit and mutants stop at it; you, your faction and its allies pass. Under heavy fire it goes out sooner, its field cracking. Everyone may use it: a human, a body, a pilot.',
            'Полевой щит-проектор: ПКМ ставит перед вами полупрозрачную силовую стенку 3 на 2 блока (из силовой брони — 5 на 3) на 10 секунд; затем 30 секунд перерыв. Пули, стрелы, снаряды, плевки и мутанты задерживаются; вы, ваша фракция и её союзники проходят. Под сильным огнём поле трескается и гаснет раньше. Пользоваться может любой: человек, тело, пилот.'),
        recipe(P + 'shield_projector'),
        item(P + 'weapon_energy_cell', 'Weapon energy cell: a wall takes its energy from the cells in your inventory. Right-click a battery with a cell to charge it. In an electromagnetic storm the projector may fail and the field weakens.',
            'Энергоячейка оружия: стенка берёт энергию из ячеек в инвентаре. ПКМ ячейкой по аккумулятору — зарядить. В ЭМИ-бурю проектор может дать сбой, а поле слабеет.'),
        recipe(P + 'weapon_energy_cell')
    ]),
    entry('energy_weapons', P + 'rail_rifle', 5, 1, ['arsenal'], 'Energy Weapons', 'Энергетическое оружие', [
        item(P + 'rail_rifle', 'Rail rifle: hold the trigger to charge it (2 seconds), let go to fire. A full charge does 70 damage to everything on its line, up to 16 targets, and leaves a red trail in the air; a weaker charge does its part. Strong against heavy machines and the Calamity, wasted on the living. 4 shots per load, a long reload.',
            'Рельсовая винтовка: удерживайте спуск, чтобы зарядить (2 секунды), отпустите — выстрел. Полный заряд наносит 70 урона всему на линии, до 16 целей, и оставляет в воздухе красный след; неполный — свою долю. Сильна против тяжёлых машин и «Бедствия», против живого расточительна. 4 выстрела на загрузку, долгая перезарядка.'),
        recipe(P + 'rail_rifle'),
        item(P + 'arc_emitter', 'Arc emitter: an arc hits the first target in front and jumps to the next nearest, up to 5 targets within 6 blocks, each a fifth weaker. Made for groups of machines of the mind; the living hardly feel it. 30 discharges per load.',
            'Дуговой излучатель: дуга бьёт первую цель впереди и перескакивает на ближайшую следующую, до 5 целей в пределах 6 блоков, каждая на пятую часть слабее. Против групп машин разума; живое её почти не чувствует. 30 разрядов на загрузку.'),
        recipe(P + 'arc_emitter'),
        item(P + 'calamity_coil', 'Both are made from the loot of the mind: chips of its computers and the field coils of the Calamity (a siege crab sometimes carries one too).',
            'Оба делаются из добычи разума: чипов его компьютеров и полевых катушек «Бедствия» (иногда катушка есть и у осадного краба).'),
        item(P + 'cell_charger', 'They take no rounds: a reload fills the weapon from the weapon energy cells in your inventory (rail 200 per shot, arc 30), the cells stay. Charge the cells on the charging stand (four at once, from a cable or a battery or generator standing next to it), in the place of the battery of a charging pad, or by right-clicking a battery or a generator.',
            'Патронов у них нет: перезарядка наполняет оружие из энергоячеек оружия в инвентаре (рельса — 200 за выстрел, дуга — 30), ячейки остаются. Заряжайте ячейки на зарядной подставке (четыре сразу, от кабеля или от стоящего рядом аккумулятора или генератора), в гнезде аккумулятора зарядной платформы или ПКМ по аккумулятору или генератору.'),
        recipe(P + 'cell_charger'),
        text('In an electromagnetic storm an energy weapon may fail: the shot is spent and only crackles. The EMI screen of the armor keeps most of the storm off. Against players and the armors they pilot energy weapons do half damage.',
            'В ЭМИ-бурю энергетическое оружие может дать сбой: выстрел тратится и только трещит. ЭМИ-экран брони держит бóльшую часть бури. По игрокам и броне, которой они управляют, энергетическое оружие наносит половину урона.')
    ]),
    entry('heavy_melee', P + 'hydraulic_hammer', 1, 5, ['arsenal'], 'Heavy Melee', 'Тяжёлый ближний бой', [
        item(P + 'vibro_machete', 'Chain sword: a motor in the guard drives a chain of teeth round the blade; it runs while the sword is held. Quick blows, two and a half a second, in a wide arc in front. Blows in a series (each within a second of the one before) hit harder, up to four. Strong against the living and swarms, weak against machines. Light.',
            'Цепной меч: мотор в гарде гонит по краю клинка цепь с зубьями; цепь бежит, пока меч в руках. Быстрые удары, два с половиной в секунду, широкой дугой впереди. Удары серией (каждый не позже секунды после предыдущего) сильнее, до четырёх. Сильно против живого и роёв, слабо против машин. Лёгкий.'),
        recipe(P + 'vibro_machete'),
        item(P + 'hydraulic_hammer', 'Hydraulic hammer: a slow blow from above with a swing, once in a second and a half: it throws the target back and stuns it for a moment. Look down and the blow strikes the ground: a ring wave hits everything around the armor. Against the armored living and machines up close. Heavy.',
            'Гидромолот: медленный удар сверху с замахом, раз в полторы секунды: отбрасывает цель и на мгновение оглушает. Посмотрите вниз — и удар придётся в землю: круговая волна бьёт всё вокруг брони. Против бронированного живого и машин вблизи. Тяжёлый.'),
        recipe(P + 'hydraulic_hammer'),
        text('A melee weapon takes the place of the fists of the armor: left click strikes. It needs no rounds. Between blows it must get ready again, each weapon at its own pace; the thin bar under its name in the helmet shows it.',
            'Оружие ближнего боя заменяет кулаки брони: ЛКМ — удар. Патроны ему не нужны. Между ударами оно должно снова изготовиться, у каждого свой темп; тонкая полоса под названием в шлеме это показывает.')
    ]),
    entry('weapon_mounts', P + 'combat_shotgun', 3, 5, ['arsenal'], 'Mounts and Weight', 'Крепления и вес', [
        text('A power armor carries one more weapon on its back. Hang it there in the mounting window (Shift + right-click your empty armor with the mounting tool: the slot Back) or with X in the armor: X takes the weapon from the back and hangs the one in hand in its place. After a swap the weapon fires in half a second.\n\nA weapon on the back weighs nothing. A heavy weapon in the hands slows the armor and kicks harder; all three armors carry weapons the same way. Packing the armor returns the weapon of its mount to your inventory; dismantling it drops it.',
            'Силовая броня несёт ещё одно оружие — на спине. Повесить его можно в окне монтажа (Shift + ПКМ устройством монтажа по своей пустой броне: слот «Спина») или клавишей X в броне: X снимает оружие со спины и вешает на его место то, что в руках. После смены оружие стреляет через полсекунды.\n\nОружие на спине ничего не весит. Тяжёлое оружие в руках замедляет броню и сильнее отдаёт; все три брони носят оружие одинаково. При упаковке брони оружие с крепления возвращается в инвентарь, при разборке — выпадает.')
    ]),
    entry('weapon_mods', P + 'optical_sight', 3, 1, ['arsenal'], 'Weapon Modifications', 'Модификации оружия', [
        text('A weapon has up to four places for modifications: sight, barrel, magazine and underbarrel. Which ones depends on the weapon: rifles and the carbine have all four, the rocket launcher only a sight, melee weapons none. Open the weapon workshop and press "Modifications": put the weapon in its slot, and the slots of its places appear around its model. A modification put into a slot is fitted at once; taken out, it comes off. Modifications stay on the weapon: in a chest, on the ground, on a mount, after a restart, and they show on its model to everyone.',
            'У оружия до четырёх мест для модификаций: прицел, ствол, магазин и подствол. Какие именно — зависит от оружия: у винтовок и карабина все четыре, у ракетной установки только прицел, у оружия ближнего боя нет. Откройте оружейную мастерскую и нажмите «Модификации»: положите оружие в его слот — вокруг модели появятся слоты его мест. Модификация, положенная в слот, встаёт сразу; вынутая — снимается. Модификации остаются на оружии: в сундуке, на земле, на креплении, после перезапуска, и видны на его модели всем.'),
        item(P + 'collimator_sight', 'Sights. Collimator: aimed shots land tighter. Optical: aiming brings the target closer, any weapon that takes it gets a scope. Thermal: as the optical, and while you aim the living (people, animals, mutants, armor) are outlined through walls up to 48 blocks; machines are not.',
            'Прицелы. Коллиматорный: в прицеле пули ложатся кучнее. Оптический: в прицеле приближает цель, любое оружие с ним получает прицел. Тепловизионный: как оптический, и пока вы целитесь, живые (люди, животные, мутанты, броня) видны сквозь стены на 48 блоков; машины — нет.'),
        recipe(P + 'collimator_sight'),
        recipe(P + 'optical_sight'),
        recipe(P + 'thermal_sight'),
        item(P + 'suppressor', 'Barrel parts. Compensator: less recoil, bursts stay together. Suppressor: shots are quieter, a little weaker and without a flash; mutants come to a shot from 32 blocks, to a suppressed one from about 11, and a place grows less noisy. Extended barrel: the full damage reaches further, the range grows, the spread narrows.',
            'Детали ствола. Компенсатор: меньше отдача, очередь не расползается. Глушитель: выстрелы тише, чуть слабее и без вспышки; на выстрел мутанты идут с 32 блоков, на выстрел с глушителем — примерно с 11, и шум места растёт меньше. Удлинённый ствол: полный урон бьёт дальше, растёт дальность, сужается разброс.'),
        recipe(P + 'compensator'),
        recipe(P + 'suppressor'),
        recipe(P + 'extended_barrel'),
        item(P + 'extended_magazine', 'Magazines. Extended: half as many rounds again, the reload is a little longer; taking it off returns the rounds that no longer fit. Quick: the reload takes much less time. On energy weapons they hold more shots or load them faster.',
            'Магазины. Увеличенный: в полтора раза больше патронов, перезарядка чуть дольше; если снять его, лишние патроны вернутся в инвентарь. Быстрый: перезарядка намного короче. На энергетическом оружии они вмещают больше выстрелов или быстрее их загружают.'),
        recipe(P + 'extended_magazine'),
        recipe(P + 'quick_magazine'),
        item(P + 'underbarrel_grenade_launcher', 'Underbarrel. Flashlight: lights where the weapon points while it is in hand. Laser sight: a red beam to the point of aim that others see too; shots from the hip scatter less. Underbarrel grenade launcher (carbine and the rifles of power armor only): key C fires a fragmentation grenade from the inventory, one every two and a half seconds.',
            'Подствол. Фонарь: светит туда, куда смотрит оружие, пока оно в руке. Лазерный целеуказатель: красный луч в точку прицеливания, его видят и другие; от бедра пули ложатся кучнее. Подствольный гранатомёт (только карабин и винтовки силовой брони): клавиша C стреляет осколочной гранатой из инвентаря, раз в две с половиной секунды.'),
        recipe(P + 'weapon_flashlight'),
        recipe(P + 'laser_sight'),
        recipe(P + 'underbarrel_grenade_launcher'),
        item(P + 'blueprint_suppressor', 'The suppressor, the thermal sight and the underbarrel grenade launcher are made only with a blueprint. Blueprints lie in military bases and outposts, wanderers sell them late in the Wasteland, and the computers of the machine mind keep them. The blueprint lies in an input slot of the workshop and is not used up.',
            'Глушитель, тепловизионный прицел и подствольный гранатомёт делаются только по чертежу. Чертежи лежат на военных базах и аванпостах, странники продают их на поздних стадиях Пустоши, хранят их и компьютеры машинного разума. Чертёж кладётся во входной слот мастерской и не расходуется.')
    ])
]);

// ================================================================ factions

category('factions', P + 'faction_core', 'Factions', 'Фракции', [
    entry('factions', 'minecraft:white_banner', -3, 0, [], 'Factions', 'Фракции', [
        text('A faction is a group of players who share a name, a color and land. Press G to open the faction window: create a faction, pick its color, invite players and answer invitations.\n\nMembers carry the tag "[Faction] Name" above the head, in chat and in the player list.',
            'Фракция — это группа игроков с общим названием, цветом и землёй. Клавиша G открывает окно фракции: там создают фракцию, выбирают цвет, приглашают игроков и отвечают на приглашения.\n\nУ участников над головой, в чате и в списке игроков виден тег «[Фракция] Имя».'),
        note('Friendly fire between members and allies is off by default. The leader turns it on in the window, if the server allows it.',
            'Дружественный огонь между своими и союзниками по умолчанию выключен. Лидер включает его в окне, если сервер это разрешает.')
    ]),
    entry('faction_roles', 'minecraft:golden_helmet', -1, -1, ['factions'], 'Roles', 'Роли', [
        text('Leader: everything — color, friendly fire, alliances and wars, any role below leader; may hand leadership over.\n\nOfficer: invites, places the core, removes members and recruits, moves people between member and recruit.\n\nMember: uses chests, stations and capsules on the faction land.\n\nRecruit: only doors there.',
            'Лидер: всё — цвет, дружественный огонь, союзы и войны, любая роль ниже лидера; может передать лидерство.\n\nОфицер: приглашает, ставит ядро, исключает участников и новичков, переводит между участником и новичком.\n\nУчастник: пользуется сундуками, станциями и капсулами на земле фракции.\n\nНовичок: там только двери.')
    ]),
    entry('faction_territory', P + 'faction_core', -1, 1, ['factions'], 'Territory', 'Территория', [
        block(P + 'faction_core', 'The core guards a square of 24 blocks each way, full height.', 'Ядро охраняет квадрат на 24 блока во все стороны, на всю высоту.'),
        recipe(P + 'faction_core'),
        text('A leader or an officer places the core; a faction has one, and its square may not touch another faction\'s. There strangers do not open chests, stations or doors; allies use only doors.\n\nThe faction may break its own core at any time; the land goes with it.',
            'Ядро ставит лидер или офицер; у фракции оно одно, и его квадрат не может касаться чужого. На этой земле чужаки не открывают сундуки, станции и двери, а союзники пользуются только дверьми.\n\nСвоё ядро фракция может сломать в любой момент — земля пропадёт вместе с ним.')
    ]),
    entry('faction_diplomacy', 'minecraft:iron_sword', 1, 0, ['faction_roles', 'faction_territory'], 'Alliances and Wars', 'Союзы и войны', [
        text('Leaders make an alliance when both agree. Allies do not hurt each other while friendly fire is off and may use each other\'s doors.\n\nA leader may declare war. For 10 minutes it is only preparation; then, while someone of the defenders is online, the enemy may open their doors and break their core.',
            'Союз заключают лидеры по согласию обоих. Союзники не ранят друг друга, пока выключен дружественный огонь, и пользуются дверьми друг друга.\n\nЛидер может объявить войну. Первые 10 минут — только подготовка; затем, пока кто-то из защитников в сети, враги могут открывать их двери и ломать ядро.'),
        note('Peace is made when both leaders agree. A war ends by itself after 72 hours.', 'Мир заключается по согласию обоих лидеров. Война заканчивается сама через 72 часа.')
    ])
]);

// ================================================================ hostile environment

category('environment', P + 'respirator', 'Hostile Environment', 'Враждебная среда', [
    entry('hostile_world', 'minecraft:dead_bush', -3, 0, [], 'A Poisoned World', 'Отравленный мир', [
        text('The air of the world is polluted and radiation is everywhere. An unprotected person slowly gathers a toxic load and a radiation dose: hours in calm weather, minutes in a catastrophe. The body clears both by itself, slowly.\n\nA roof helps a little (a quarter less pollution). Full protection without gear is only a sealed shelter.',
            'Воздух мира загрязнён, радиация есть везде. Человек без защиты понемногу набирает токсическую нагрузку и дозу облучения: в спокойную погоду за часы, в катастрофу за минуты. Тело само понемногу выводит и то и другое.\n\nКрыша немного помогает (загрязнения на четверть меньше). Полная защита без снаряжения — только герметичное убежище.'),
        text('Toxins (of 100): from 30 nausea, from 60 weakness, from 90 damage.\n\nDose (of 500): from 50 weakness, from 100 slower healing, from 200 less health, from 300 damage.\n\nAfter death both start from zero.',
            'Токсины (из 100): с 30 тошнота, с 60 слабость, с 90 урон.\n\nДоза (из 500): с 50 слабость, со 100 хуже лечится, с 200 меньше здоровья, с 300 урон.\n\nПосле смерти обе начинаются с нуля.'),
        note('The HUD shows the toxins, the filter and the hazards around you; the dose — only with a dosimeter.', 'HUD показывает токсины, фильтр и опасности вокруг; дозу — только с дозиметром.'),
        text('Since 1.9 the background is no longer harmless: the air of the Wasteland reaches a person everywhere outside a sealed room, and while it does the body clears nothing by itself. See Human Body and Stages of the Wasteland.',
            'С 1.9 фон больше не безвреден: воздух Пустоши достаёт человека везде вне герметичного помещения, и пока он дышит этим воздухом, тело ничего не выводит само. См. «Человеческое тело» и «Стадии Пустоши».')
    ]),
    // 1.9.0, block B: the human body in the Wasteland, in the voice of docs/LORE.md
    entry('human_body', 'minecraft:player_head', -5, 0, ['hostile_world'], 'Human Body', 'Человеческое тело', [
        text('ARCHIVIST · HUMAN BODY\n\nVolunteer, your body is not built for the outside environment. The air of the Wasteland holds the remains of combat chemistry in every biome. Toxins accumulate in the blood, part of the dose in the bones. While you breathe this air the body does not clear them by itself.',
            'АРХИВАРИУС · ЧЕЛОВЕЧЕСКОЕ ТЕЛО\n\nДоброволец, ваше тело не рассчитано на внешнюю среду. Воздух Пустоши содержит остатки боевой химии во всех биомах. Токсины накапливаются в крови, часть дозы — в костях. Пока вы дышите этим воздухом, организм не выводит их сам.'),
        text('Protection extends a stay outside but does not make it endless. Full recovery is possible only in a sealed room, in a transfer capsule, or after the transfer of consciousness into an artificial body. A body left in its capsule receives nothing from the environment; a body left in the open does.',
            'Защита продлевает пребывание снаружи, но не делает его бесконечным. Полное восстановление возможно только в герметичном помещении, в капсуле переноса или после переноса сознания в искусственное тело. Тело, оставленное в капсуле, внешней среды не получает; оставленное под открытым небом — получает.'),
        note('L.: Count filters, not hours. When the filter is spent, it is time to go home.',
            'Л.: Считай не часы, а фильтры. Кончился фильтр — значит, пора домой.'),
        text('REFERENCE\n\nNo protection, an ordinary biome, stage I: nausea in about 12 minutes, weakness in 25, damage in 37, death in about 40. A respirator with a filter: about three times as long; a hazmat suit: six times; a heavy suit: hours. Outside, a filter lasts 80 minutes. Under a roof the air is a quarter weaker, underground four times weaker, in the open at night 30% stronger. Underground below height 0 the rock gives off radiation.',
            'СПРАВКА\n\nБез защиты, обычный биом, стадия I: тошнота примерно через 12 минут, слабость через 25, урон через 37, смерть примерно через 40. Респиратор с фильтром — примерно втрое дольше, химкостюм — вшестеро, тяжёлый костюм — часы. Снаружи фильтр служит 80 минут. Под крышей воздух на четверть слабее, под землёй — вчетверо, ночью под открытым небом — на 30% сильнее. Под землёй ниже высоты 0 фонит порода.'),
        text('Mountains and snow are the cleanest; swamps, rivers and deserts the dirtiest. The HUD of a person tells in words when the next stage of the toxins comes.\n\nAccumulated dose: half of every dose stays in the bones; each 20 of it takes a heart of maximum health, 8 hearts at most, until the radiation purge station or antiradin takes it away.',
            'Чище всего в горах и снегах, грязнее всего в болотах, у рек и в пустынях. HUD человека словами говорит, когда придёт следующая стадия токсинов.\n\nНакопленная доза: половина каждой дозы остаётся в костях; каждые 20 её единиц отнимают сердце максимума здоровья, всего не больше 8 сердец, пока станция радиационной очистки или антирадин её не снимут.'),
        text('Wound infection: a blow of a mutant brings toxins for 60 seconds; the sorbent and the antiseptic stop it. Sleep in a sealed room takes away 30% of the toxins; sleep outside takes away nothing.',
            'Заражение раны: удар мутанта даёт токсины 60 секунд; останавливают сорбент и антисептик. Сон в герметичном помещении снимает 30% токсинов, сон снаружи — ничего.'),
        item(P + 'antiseptic', 'Antiseptic: stops a wound infection and takes away 10 of the toxic load.', 'Антисептик: останавливает заражение раны и снимает 10 единиц токсинов.'),
        recipe(P + 'antiseptic')
    ]),
    entry('wasteland_stages', 'minecraft:wither_rose', -3, 2, ['hostile_world'], 'Stages of the Wasteland', 'Стадии Пустоши', [
        text('ARCHIVIST · STAGES OF THE WASTELAND\n\nThe environment does not recover. Burial sites leak, reactors fall apart, decay products go into the water and the soil. The readings worsen with time. The archive tells four stages: Stagnation, Leak, Rot, Decay.',
            'АРХИВАРИУС · СТАДИИ ПУСТОШИ\n\nОкружающая среда не восстанавливается. Могильники протекают, реакторы разрушаются, продукты распада уходят в воду и почву. Показатели ухудшаются со временем. Архив выделяет четыре стадии: Застой, Протечка, Гниение, Распад.'),
        text('With each stage the background of the air is higher, and catastrophes come more often and stronger.',
            'С каждой стадией выше фон воздуха, а катастрофы приходят чаще и сильнее.'),
        note('L.: The first days are the quietest. After that it only gets worse. Be reborn in time.',
            'Л.: Первые дни — самые тихие. Дальше будет только хуже. Успей переродиться.'),
        text('REFERENCE\n\nII from day 10 of the world, III from day 30, IV from day 60 (sleep counts, the time command does not). The air of the Wasteland by stage: ×1, ×1.25, ×1.5, ×2; catastrophes more often: ×1, ×1.2, ×1.4, ×1.7; stronger: ×1, ×1.1, ×1.25, ×1.4. The HUD of a person shows the stage ("Wasteland II").',
            'СПРАВКА\n\nII — с 10-го дня мира, III — с 30-го, IV — с 60-го (сон считается, команда времени — нет). Воздух Пустоши по стадиям: ×1, ×1,25, ×1,5, ×2; катастрофы чаще: ×1, ×1,2, ×1,4, ×1,7; сильнее: ×1, ×1,1, ×1,25, ×1,4. Стадия видна в HUD человека («Пустошь II»).'),
        text('Game rules of a world: rebirthWastelandEscalation (the stages grow), rebirthWastelandMaxStage (the highest stage). Preset of the server: Gentle, Wasteland or Hell. A world made before 1.9 starts at no higher stage than II.',
            'Правила игры мира: rebirthWastelandEscalation (стадии растут), rebirthWastelandMaxStage (высшая стадия). Набор сложности сервера: «Мягкая», «Пустошь» или «Ад». Мир, созданный до 1.9, начинает не выше стадии II.')
    ]),
    // 1.9.0, block E: the wanderers and their trade
    entry('wanderers', P + 'wanderer_survivor_spawn_egg', -3, 4, ['wasteland_stages'], 'Wanderers', 'Странники', [
        text('ARCHIVIST · WANDERERS\n\nGroups of two to four that live on the surface without a cradle. Many of them are participants of the Project: volunteers whose cradles opened earlier, staff and guards who did not go to sleep, their children. They know what a capsule, a body and an AI core are.',
            'АРХИВАРИУС · СТРАННИКИ\n\nГруппы по два–четыре человека, живущие на поверхности без колыбели. Многие из них — участники Проекта: добровольцы, чьи колыбели открылись раньше, персонал и охрана, не ушедшие в сон, их дети. Они знают, что такое капсула, тело и ядро ИИ.'),
        text('People in protective gear live short lives. People in power armor are the former guard of the Project and of the Union. Androids are mostly reborn volunteers who have nowhere to go back to. Wandering robots are work machines made over into porters and guards.',
            'Люди в защите живут недолго. Люди в силовой броне — бывшая охрана Проекта и Союза. Андроиды — чаще всего перерождённые добровольцы, которым некуда возвращаться. Бродячие роботы — рабочие машины, переделанные в носильщиков и охрану.'),
        entity(P + 'wanderer_armored', 'A wanderer in power armor.', 'Странник в силовой броне.'),
        note('L.: They do not shoot first. Do not give them a reason. They remember.', 'Л.: Они не стреляют первыми. Не давай им повода. Они помнят.'),
        text('REFERENCE\n\nA group goes from place to place behind its head, makes camp at evening (a campfire, the others about it) and waits a catastrophe out under a roof. They fight mutants and hostile creatures. They never attack a player first; hit one of them, and the whole group is against you for 10 minutes (other groups do not care). Garrison machines leave them alone while they do not attack. They break no blocks and do not enter faction territory.',
            'СПРАВКА\n\nГруппа идёт от места к месту за главой, вечером разбивает лагерь (костёр, остальные рядом), катастрофу пережидает под крышей. Воюют с мутантами и враждебными существами. Первыми на игрока не нападают; ударишь одного — вся группа против тебя на 10 минут (другим группам нет дела). Машины гарнизона их не трогают, пока те не нападут. Блоки не ломают, на территорию фракций не заходят.'),
        text('Groups: a caravan (an armor, one or two people in gear, a robot), an android patrol, scouts, mercenaries (stage II and later), a loner with a robot; they are stronger at later stages. A fallen armor leaves its wreck, taken apart with the wrench; an android or a robot a wreck like a body. Of a person a part of the gear falls. Without a player near, a group goes away. Game rule rebirthWanderers.',
            'Группы: караван (броня, один-два человека в защите, робот), патруль андроидов, разведчики, наёмники (со стадии II), одиночка с роботом; на поздних стадиях они сильнее. От павшей брони остаётся остов, его разбирает ключ; от андроида и робота — обломки, как у тела. С человека падает часть снаряжения. Без игрока рядом группа уходит. Правило игры rebirthWanderers.')
    ]),
    entry('trade', 'minecraft:emerald', -5, 4, ['wanderers'], 'Trade', 'Торговля', [
        text('ARCHIVIST · TRADE\n\nWanderers trade willingly with newly reborn volunteers: without joy, but with understanding. The currency of the surface is emeralds and useful materials.',
            'АРХИВАРИУС · ТОРГОВЛЯ\n\nСтранники охотно торгуют с новыми перерождёнными: без радости, но с пониманием. Валюта поверхности — изумруды и полезные материалы.'),
        note('L.: Mutagen and chitin sell. Do not throw them away.', 'Л.: Мутаген и хитин берут. Не выбрасывай.'),
        text('REFERENCE\n\nRight-click a wanderer of a group that is not hostile to you: the trade of its head opens, 4 to 8 offers (filters, medicine, rounds, parts, materials; they buy iron, mutagen, chitin, glands, food). A click on an offer trades it, if you have the cost. Each new group has its own offers. What is offered is in the data (projectrebirth/wanderer_trades).',
            'СПРАВКА\n\nПКМ по страннику группы, которая не враждебна к вам: откроется торговля её главы, 4–8 предложений (фильтры, лекарства, патроны, детали, материалы; покупают железо, мутаген, хитин, железы, еду). Щелчок по предложению — обмен, если у вас есть нужное. У каждой новой группы свои предложения. Что предлагают — в данных (projectrebirth/wanderer_trades).')
    ]),
    // 1.9.0, block F: the machine mind
    entry('machine_mind', P + 'mind_chip', -1, 4, ['wasteland_stages'], 'The Machine Mind', 'Машинный разум', [
        text('ARCHIVIST · THE MACHINE MIND\n\nThe nodes of CIRCUIT, the battle network of the Union, that came through the Silence. For forty years they slept and saved energy. Now they wake. CIRCUIT has no malice and one aim: to go on with the war. Everything that is not it is the enemy.',
            'АРХИВАРИУС · МАШИННЫЙ РАЗУМ\n\nУцелевшие узлы «Контура», боевой сети Союза. Сорок лет они спали и берегли энергию. Теперь они просыпаются. У «Контура» нет злобы, и цель одна: продолжить войну. Противник — всё, что не он.'),
        entity(P + 'mind_drone', 'A work drone: it builds, and flies from a fight.', 'Рабочий дрон: строит, а от боя улетает.'),
        note('L.: Dark metal, red lines, no marking. If you see that, the node already sees you.', 'Л.: Тёмный металл, красные линии, никакой маркировки. Если ты это видишь — узел уже видит тебя.'),
        text('REFERENCE\n\nA node may lie in any new land; up to 3 work at once, and while all 3 stand no new one appears; when one is destroyed, a new node may lie in land not yet explored. Drones fell natural trees and take stone and ore about the node, never on the land of a faction; they build over nothing a player put. The monitoring station, the sensors and the console show a node and its stage.',
            'СПРАВКА\n\nУзел может найтись в любых новых землях; одновременно в мире работают до 3, и пока стоят все три, новые не появляются. Когда один уничтожен, новый узел может найтись в ещё не разведанных землях. Дроны рубят естественные деревья и берут камень и руду вокруг узла, но не на территории фракций; поверх построек игрока не строят. Узел и его стадию показывают станция мониторинга, сенсоры и пульт.'),
        text('Game rules: rebirthMachineMind (nodes wake and work), rebirthMachineMindMaxStage (the highest stage).', 'Правила игры: rebirthMachineMind (узлы просыпаются и работают), rebirthMachineMindMaxStage (высшая стадия).')
    ]),
    entry('mind_node', P + 'mind_computer', 1, 4, ['machine_mind'], 'Node and Factory', 'Узел и завод', [
        text('ARCHIVIST · NODE AND FACTORY\n\nThe node is a central computer with a factory. The assembly line makes drones and light machines, the foundry and the hangar come with later stages. Without its computer a node is scrap.',
            'АРХИВАРИУС · УЗЕЛ И ЗАВОД\n\nУзел — центральный компьютер с заводом. Сборочная линия делает дронов и лёгкие машины; литейный цех и ангар появляются на поздних стадиях. Без компьютера узел — лом.'),
        item(P + 'mind_computer', 'The computer of a young node.', 'Компьютер молодого узла.'),
        item(P + 'mind_factory_line', 'The assembly line.', 'Сборочная линия.'),
        note('L.: Cut the generators and the line first. It buys time.', 'Л.: Сначала генераторы и линия. Это время.'),
        text('REFERENCE\n\nThe computer has two scales: the structure, then the core. Bullets, explosions and tools (iron or better) hurt it and the modules; none breaks at once. Without damage for 30 seconds they mend. A destroyed module puts the next stage off by 20 minutes, a broken generator by 10, a drone by 3; drones build all of it again while they have resources.',
            'СПРАВКА\n\nУ компьютера две шкалы: корпус, затем ядро. Пули, взрывы и инструменты (от железных) ранят его и модули; сразу ничего не ломается. Без урона 30 секунд они чинятся. Разрушенный модуль откладывает стадию на 20 минут, сломанный генератор — на 10, дрон — на 3; дроны отстраивают всё, пока есть ресурсы.'),
        text('When the core is gone the machines of the node go dead and the base is a ruin to take apart. The computer leaves mind chips, processors and a damaged AI core by chance, more at later stages.',
            'Когда ядро разрушено, машины узла отключаются, а база становится руинами для разборки. Из компьютера выпадают чипы разума, процессоры и иногда повреждённое ядро ИИ — чем позже стадия, тем больше.')
    ]),
    entry('mind_stages', P + 'mind_plating', 3, 4, ['mind_node'], 'Stages of the Mind', 'Стадии разума', [
        text('ARCHIVIST · STAGES OF THE MIND\n\nI Awakening: the computer and one line. II Fortification: fence, floodlights, generators. III Expansion: foundry, walls, a second line. IV War: the hangar of heavy machines, towers. V Calamity: the brain and the whole base.',
            'АРХИВАРИУС · СТАДИИ РАЗУМА\n\nI «Пробуждение»: компьютер и одна линия. II «Укрепление»: ограда, прожекторы, генераторы. III «Экспансия»: литейный цех, стены, вторая линия. IV «Война»: ангар тяжёлой техники, башни. V «Бедствие»: «мозг» и полная база.'),
        note('L.: It grows on everything it kills and everything it digs out. Do not feed it.', 'Л.: Он растёт на всём, что убивает и выкапывает. Не корми его.'),
        text('REFERENCE\n\nA node grows by points. Its machines earn them by killing creatures and players, its drones by mining blocks (an ore counts three times). When it has the points of the next stage, most of its base stands and it has not been hurt for a minute, it goes up a stage, but never more than one above the stage of the Wasteland.\n\nA destroyed module, generator or drone takes points away. While nobody is near, its drones keep mining: what they would have mined counts when the place is loaded again.',
            'СПРАВКА\n\nУзел растёт за очки. Его машины получают их за убитых существ и игроков, дроны — за добытые блоки (руда считается втройне). Когда очков хватает на следующую стадию, база почти достроена и узел минуту никто не трогал, он переходит на стадию выше, но не выше стадии Пустоши больше чем на одну.\n\nРазрушенный модуль, генератор или дрон отнимает очки. Пока рядом никого, дроны продолжают добычу: добытое засчитывается, когда место снова загружено.'),
        text('From stage III the node sends a squad of its fighting machines (of every kind, never a work drone) on a raid to the nearest place within 400 blocks where a player is: a faction core, a sealed shelter, a wanderer camp or a village. It never goes to an empty place. The gates of its walls are wide: even the crab and the Calamity go out. Its machines hear you through walls within 16 blocks, and its Rattlers break a way in to the target and to a player who hides. A weather station or a garrison console near the target warns from which side the squad comes; after a few minutes the machines go home.',
            'Со стадии III узел посылает отряд боевых машин (любых видов, кроме рабочих дронов) в рейд к ближайшему месту в 400 блоках, где есть игрок: ядру фракции, закрытому убежищу, лагерю странников или деревне. К пустому месту он не идёт. Ворота его стен широкие: выходят даже краб и «Бедствие». Его машины слышат вас сквозь стены в 16 блоках, а «Костяки» пробивают путь к цели и к спрятавшемуся игроку. Метеостанция или пульт гарнизона рядом с целью предупреждают, с какой стороны идёт отряд; через несколько минут машины уходят домой.')
    ]),
    entry('mind_rattler', P + 'mind_rattler_spawn_egg', 5, 4, ['mind_stages'], 'Rattler', 'Костяк', [
        text('ARCHIVIST · RATTLER\n\nAn open frame with blade arms rolls off the first assembly line. Its thin limbs need little metal, so a young node can build several.',
            'АРХИВАРИУС · КОСТЯК\n\nС первой сборочной линии сходит открытый каркас с руками-клинками. На тонкие конечности уходит мало металла, поэтому молодой узел может собрать несколько машин.'),
        entity(P + 'mind_rattler', 'A stage I melee robot.', 'Робот ближнего боя первой стадии.'),
        text('REFERENCE\n\nThe Rattler closes in to strike. It passes other machines of the Mind and shuts down if its node is destroyed.\n\nIf you hide, it makes its way to you: it breaks walls (all but hard blocks: obsidian, iron blocks, the plating of the node, shelter doors), puts plating of the node as stairs, bridges and a pillar under itself, and digs a stair down. The other machines follow its way. Under the game rule mobGriefing; settings in the config ([wasteland.mind.rattler]).',
            'СПРАВКА\n\nКостяк сближается для удара, пропускает другие машины разума и отключается при уничтожении своего узла.\n\nЕсли вы прячетесь, он прокладывает путь: ломает стены (кроме крепких блоков: обсидиана, железных блоков, бронеплит узла, дверей убежища), ставит бронеплиты узла лестницей, мостом и столбом под себя, роет лестницу вниз. Остальные машины идут за ним. Действует правило игры mobGriefing; настройки в конфиге ([wasteland.mind.rattler]).')
    ]),
    entry('mind_drone', P + 'mind_drone_spawn_egg', 5, 5, ['mind_stages'], "Work Drone", "Рабочий дрон", [
        entity(P + 'mind_drone', "Gathers materials, builds and repairs the node. It flees from danger.", "Добывает материалы, строит и чинит узел. При угрозе улетает.")
    ]),
    entry('mind_archer', P + 'mind_archer_spawn_egg', 6, 5, ['mind_stages'], "Archer", "Лучник", [
        entity(P + 'mind_archer', "Stage I. Shoots arrows and backs away when approached.", "Стадия I. Стреляет из лука и отходит при сближении.")
    ]),
    entry('mind_crossbow', P + 'mind_crossbow_spawn_egg', 7, 5, ['mind_stages'], "Crossbowman", "Арбалетчик", [
        entity(P + 'mind_crossbow', "Stage I. Shoots faster bolts with a longer reload and backs away when approached.", "Стадия I. Выпускает более быстрые стрелы, дольше перезаряжается и отходит при сближении.")
    ]),
    entry('mind_rifleman', P + 'mind_rifleman_spawn_egg', 7, 4, ['mind_stages'], "Rifleman", "Стрелок", [
        entity(P + 'mind_rifleman', "Stage II. Fires precise single shots and backs away while shooting.", "Стадия II. Стреляет одиночными. Вблизи пятится и продолжает огонь.")
    ]),
    entry('mind_automatic', P + 'mind_automatic_spawn_egg', 8, 4, ['mind_stages'], "Automatic Rifleman", "Автоматчик", [
        entity(P + 'mind_automatic', "Stage III. Keeps enemies under fire with repeated bursts.", "Стадия III. Ведёт огонь очередями и не даёт противнику приблизиться.")
    ]),
    entry('mind_gatling', P + 'mind_gatling_spawn_egg', 9, 4, ['mind_stages'], "Gatling Heavy", "Гатлинг-тяжеловес", [
        entity(P + 'mind_gatling', "Stage IV. Advances while firing. Uses a red blade at close range.", "Стадия IV. Наступает под огнём. Вблизи бьёт красным клинком.")
    ]),
    entry('mind_reaper', P + 'mind_reaper_spawn_egg', 8, 5, ['mind_stages'], 'Reaper', 'Жнец', [
        entity(P + 'mind_reaper', 'Stage III. Charges in and strikes with four blades, including a full spin.',
            'Стадия III. Сближается рывком. В бою рубит, колет и атакует с разворотом на полный круг.')
    ]),
    entry('mind_strider', P + 'mind_strider_spawn_egg', 9, 5, ['mind_stages'], 'Strider', 'Ходок', [
        entity(P + 'mind_strider', 'Stage III. Flanks its target while firing twin autocannons.',
            'Стадия III. Заходит сбоку и стреляет из двух автопушек.')
    ]),
    entry('mind_siege_crab', P + 'mind_siege_crab_spawn_egg', 10, 5, ['mind_strider'], 'Siege Crab', 'Осадный краб', [
        entity(P + 'mind_siege_crab', "Stage IV. Lobs mortar shells over cover and uses a flamethrower up close.", "Стадия IV. Бьёт миномётом поверх укрытий, вблизи использует огнемёт.")
    ]),
    entry('mind_calamity', P + 'mind_calamity_spawn_egg', 11, 5, ['mind_strider'], 'Calamity', 'Бедствие', [
        entity(P + 'mind_calamity', "Stage V. One per node. A two-legged giant with a great sword, a cannon arm and gatlings on its shoulders.", "Стадия V. Один на узел. Двуногий гигант с огромным мечом, рукой-пушкой и гатлингами на плечах."),
        text('REFERENCE\n\nThe gatlings fire while it walks. Up close it cuts with the sword: a wide sweep before it, and a blow from above after which the blade sticks in the ground for a while; then it takes half as much damage again. The main cannon charges with a red aiming beam, then throws a ball of red energy down that line; it bursts on the first thing in its way. Leave the line before the shot.\n\nFrom phase II it marks the ground with red rings and brings a rocket salvo down on them, and stamps out a shock wave round it. When a phase begins it lets Rattlers and one random machine out of its back: a Rattler, a Reaper or a ranged robot. At the start of phase III it raises a red shield that takes most of the damage for a while.',
            'СПРАВКА\n\nГатлинги стреляют на ходу. Вблизи он рубит мечом: широкий удар перед собой и удар сверху, после которого клинок застревает в земле и гигант какое-то время получает в полтора раза больше урона. Главное орудие заряжается с красным лучом наведения, затем пускает по этой линии шар красной энергии; он взрывается на первом препятствии. Уйдите с линии до выстрела.\n\nСо II фазы он отмечает землю красными кругами и обрушивает на них ракетный залп, а топотом пускает ударную волну. В начале каждой фазы выпускает из спины «Костяков» и одну случайную машину: «Костяка», «Жнеца» или стрелка. В начале III фазы поднимает красный щит, который на время забирает большую часть урона.')
    ]),
    entry('wasteland_events', 'minecraft:bell', -3, 6, ['wasteland_stages'], 'Wasteland Events', 'События Пустоши', [
        text('ARCHIVIST · FIELD REPORTS\n\nThe siren is local. Listen for the direction: migrating packs cross the region and show up on monitoring maps. After a radiation burst, more mutants appear nearby. The new specimens are stronger and glow for a while.',
            'АРХИВАРИУС · ПОЛЕВЫЕ СВОДКИ\n\nЭта сирена слышна только поблизости. Слушай, с какой стороны опасность. Стаи проходят через местность и отмечаются на карте мониторинга. После радиационного выброса поблизости появляется больше мутантов. Новые особи сильнее и некоторое время светятся.'),
        text('The rebirthMutantEvents game rule controls these events.', 'Локальные события управляются правилом rebirthMutantEvents.')
    ]),
    entry('base_noise', 'minecraft:note_block', -4, 7, ['wasteland_events'], 'Base Noise', 'Шум базы', [
        text('Generators, working stations, multiblocks, garrison machines, gunfire and explosions raise the noise reading. A shelter panel and a console show it. Sustained noise draws two to four waves from different sides. The Wasteland stage and the noise determine the strength of the attack.',
            'Генераторы, работающие станции, мультиблоки, гарнизон, стрельба и взрывы повышают шум. Его показывают панель убежища и пульт. Продолжительный шум привлекает от двух до четырёх волн с разных сторон. Сила атаки зависит от стадии Пустоши и шума.'),
        text('By default waves only attack occupied bases. The console reports the approach and can order the garrison to guard or shelter. Nearby wanderers join the defence. Supplies drop at the site after the last wave is defeated.',
            'По умолчанию волны идут только к базам с игроками поблизости. Пульт сообщает сторону подхода и может приказать гарнизону охранять базу или укрыться. Странники поблизости помогают в обороне. После отражения последней волны на месте остаётся добыча.')
    ]),
    entry('behemoth', P + 'radioactive_bone', -2, 7, ['wasteland_events'], 'Butcher', 'Мясник', [
        entity(P + 'behemoth', 'A rare roaming giant from stage III. Its footsteps shake the ground. It can topple trees in its path. At half health it spreads its arms and roars. Be ready for a leaping strike and a fast backhand.',
            'Редкий бродячий гигант со стадии III. От шагов дрожит земля. Может свалить дерево на пути. Потеряв половину здоровья, разводит руки и ревёт. Затем атакует в прыжке и бьёт наотмашь.'),
        text('A boss bar appears nearby. Defeating the creature yields rare mutant materials.', 'Поблизости появляется полоса здоровья босса. За победу можно получить редкие материалы мутантов.')
    ]),
    entry('contaminated_food', 'minecraft:carrot', -5, 2, ['human_body'], 'Contaminated Food', 'Заражённая еда', [
        text('ARCHIVIST · CONTAMINATED FOOD\n\nA harvest under the open sky takes in what falls with precipitation. The tissue of animals from contaminated zones holds remains of the agent. Eating such food raises the toxic load.',
            'АРХИВАРИУС · ЗАРАЖЁННАЯ ПИЩА\n\nУрожай под открытым небом впитывает то, что выпадает с осадками. Ткани животных из заражённых зон содержат остатки агента. Употребление такой пищи повышает токсическую нагрузку.'),
        text('Heat treatment lowers the contamination but does not remove it. Full cleaning is washing. Food grown in a sealed room is clean.',
            'Термическая обработка снижает загрязнение, но не устраняет его. Полная очистка — промывка. Пища, выращенная в герметичном помещении, чиста.'),
        note('L.: A carrot after acid rain looks like any carrot. Look at the mark.',
            'Л.: Морковь после кислотного дождя выглядит как обычная морковь. Смотри на метку.'),
        text('REFERENCE\n\nContaminated: a harvest picked under the open sky during acid rain, a toxic storm or a radiation burst, anything picked in a contaminated zone, the meat of animals killed in a zone. The tooltip says "☣ Contaminated". Produce +15 toxins, meat +25; after cooking (furnace, smoker, campfire) 40% is left. The water purifier washes one piece at a time, like a bottle of water; the decontamination chamber washes a stack a second in the inventory of whoever stands in it.',
            'СПРАВКА\n\nЗаражается урожай, собранный под открытым небом во время кислотного дождя, токсичного шторма или радиационного выброса, всё, что собрано в заражённой зоне, и мясо животных, убитых в зоне. Подсказка предмета: «☣ Заражено». Овощи +15 токсинов, мясо +25; после готовки (печь, коптильня, костёр) остаётся 40%. Водоочиститель промывает по одной штуке, как бутылку воды; дезактивационная камера — по стопке в секунду в инвентаре того, кто стоит в ней.')
    ]),
    entry('catastrophes', 'minecraft:clock', -1, -1, ['hostile_world'], 'Catastrophes', 'Катастрофы', [
        text('Catastrophes come by themselves, the first one no sooner than 40 minutes into a new world. Two minutes before, a message, a siren and a HUD line warn you.\n\nAcid rain: real rain; toxins and damage in the open, it wears gear and bodies without a sealing module.',
            'Катастрофы приходят сами, первая — не раньше чем через 40 минут нового мира. За две минуты предупреждают сообщение, сирена и строка в HUD.\n\nКислотный дождь: настоящий дождь; на открытом месте токсины и урон, изнашивает снаряжение и тела без модуля герметизации.'),
        text('Toxic storm: a thick yellow-green fog, toxins come fast; a respirator and a roof help.\n\nRadiation burst: the world turns brownish and grainy, more so the stronger it is, and the dose comes fast. A roof does not save you; a heavy suit and armor do, and in a shelter it is half as strong.',
            'Токсичный шторм: густой жёлто-зелёный туман, токсины набираются быстро; помогают респиратор и крыша.\n\nРадиационный выброс: мир становится коричневатым и зернистым, тем сильнее, чем сильнее выброс, и доза растёт быстро. Крыша не спасает; защищают тяжёлый костюм и броня, в убежище радиация вдвое слабее.'),
        text('A weather station sees a catastrophe coming earlier than the warning: ten minutes ahead roughly, thirty minutes ahead exactly with its long range module, and gives a redstone signal before it comes.',
            'Метеостанция видит катастрофу раньше предупреждения: за десять минут примерно, с модулем дальнего прогноза — за тридцать минут точно, и даёт сигнал красного камня до её начала.'),
        note('A radiation burst and a toxic storm leave residual spots in the world, see Contaminated Zones.',
            'Радиационный выброс и токсичный шторм оставляют в мире остаточные пятна, см. «Заражённые территории».')
    ]),
    // 1.9.0, block A: the second sample of the Codex in the voice of docs/LORE.md
    entry('acid_rain', 'minecraft:water_bucket', 0, 0, ['catastrophes'], 'Acid Rain', 'Кислотный дождь', [
        text('ARCHIVIST · ATMOSPHERIC PHENOMENA\n\nThe decay products of combat chemistry accumulate in the upper atmosphere and fall with precipitation. The precipitation destroys skin, fabric, polymers and metal. The time until it falls can be predicted from the readings of a weather station.',
            'АРХИВАРИУС · АТМОСФЕРНЫЕ ЯВЛЕНИЯ\n\nПродукты распада боевой химии накапливаются в верхних слоях атмосферы и выпадают с осадками. Осадки разрушают кожу, ткани, полимеры и металл. Время до выпадения предсказуемо по показаниям метеостанции.'),
        text('Protection: shelter under a roof, a hazmat or heavy suit. Artificial bodies without a sealing module suffer wear. The pilot of a power armor is protected; the plating wears.',
            'Защита: укрытие под крышей, химический или тяжёлый костюм. Искусственные тела без модуля герметизации получают износ. Пилот силовой брони защищён; обшивка изнашивается.'),
        note('L.: Hear it hissing on the leaves, and it is already too late. The siren comes two minutes ahead: enough to reach a roof.',
            'Л.: Шипит по листве — значит, уже поздно. Сирена звучит за две минуты: этого хватает, чтобы дойти до крыши.'),
        text('REFERENCE\n\nIn the open: toxins and damage to a person, wear of protective gear. A roof stops the acid. Wear of bodies: see "Wear". Warning two minutes ahead: a message, a siren and the HUD banner. Sleeping does not stop acid rain.',
            'СПРАВКА\n\nПод открытым небом: токсины и урон человеку, износ защитного снаряжения. Крыша останавливает кислоту. Износ тел: см. «Износ». Предупреждение за две минуты: сообщение, сирена и баннер HUD. Сон не прекращает кислотный дождь.')
    ]),
    entry('contaminated_zones', 'minecraft:poisonous_potato', -2, -2, ['catastrophes'], 'Contaminated Zones', 'Заражённые территории', [
        text('Since 1.6 a radiation burst and a toxic storm leave spots behind: when the catastrophe fades, several spots of residual radiation or toxins appear in the world, near the players, 1 to 3 chunks wide, strongest in the middle. Toxic spots like swamps, rivers and lowlands.',
            'С 1.6 радиационный выброс и токсичный шторм оставляют после себя пятна: когда катастрофа утихает, рядом с игроками в мире появляется несколько пятен остаточной радиации или токсинов шириной в 1–3 чанка, самых сильных в середине. Токсичные пятна любят болота, реки и низины.'),
        text('Inside a spot the air is dirtier and the radiation higher, just like in a catastrophe: a respirator, a suit and a sealed shelter protect as usual. A body or an armor does not fall ill, but gathers contamination on itself and carries it home.\n\nA spot fades by itself: radiation in a few days, toxins in a day or two.',
            'Внутри пятна воздух грязнее, а радиация выше, как в катастрофу: респиратор, костюм и герметичное убежище защищают как обычно. Тело или броня не болеют, но набирают на себя загрязнение и заносят его домой.\n\nПятно проходит само: радиация за несколько дней, токсины за день-два.'),
        note('The HUD line Contaminated zone tells you are in one; the dosimeter shows the radiation. Inside you see rare particles and a light tint of the air. Spots do not land on the lands of factions.',
            'Строка HUD «Заражённая зона» говорит, что вы в пятне; дозиметр показывает радиацию. Внутри видны редкие частицы и лёгкий оттенок воздуха. Пятна не ложатся на земли фракций.')
    ]),
    entry('dust_storm', 'minecraft:sand', -3, -1, ['catastrophes'], 'Dust Storm', 'Пыльная буря', [
        text('Since 1.5 a dust storm comes too: thick brown fog, about eight blocks of view, sand in the wind. It is strongest in deserts and badlands, weaker in forests and swamps. A roof weakens it; deep ground and a sealed shelter keep it out.',
            'С 1.5 приходит и пыльная буря: густой бурый туман, видно блоков на восемь, песок в ветре. Сильнее всего в пустынях и столовых горах, слабее в лесах и болотах. Крыша её ослабляет, глубина и герметичное убежище не пускают.'),
        text('Without a respirator a person is slowed down, coughs now and then and gathers a little toxin. A respirator keeps the dust out, but its filter clogs three times as fast.\n\nA body without a sealing module wears and heats up. Solar panels give a quarter of their energy.',
            'Без респиратора человек замедляется, иногда заходится кашлем и набирает немного токсинов. Респиратор не пускает пыль, но фильтр засоряется втрое быстрее.\n\nТело без модуля герметизации изнашивается и греется. Солнечные панели дают четверть энергии.'),
        note('The pilot of a power armor is safe. A body with a sealing module does not notice the dust.', 'Пилот силовой брони в безопасности. Тело с модулем герметизации пыли не замечает.')
    ]),
    entry('protection', P + 'respirator', -1, 1, ['hostile_world'], 'Protective Gear', 'Защитное снаряжение', [
        item(P + 'respirator', 'The respirator keeps out polluted air while its filter lasts.', 'Респиратор не пускает грязный воздух, пока жив фильтр.'),
        recipe(P + 'respirator'),
        recipe(P + 'filter', 'A filter is used only in dirty air. Right-click puts it in.', 'Фильтр тратится только в грязном воздухе. ПКМ — вставить.'),
        text('The hazmat suit guards against toxins and acid, the heavy suit against radiation too. Protection is counted by the parts you wear: the helmet of a suit takes a filter like a respirator.\n\nTrousers and boots are made the same way as the parts below.',
            'Химкостюм защищает от токсинов и кислоты, тяжёлый костюм — ещё и от радиации. Защита считается по надетым частям: шлем костюма берёт фильтр, как респиратор.\n\nШтаны и ботинки делаются так же, как части ниже.'),
        recipe(P + 'hazmat_helmet'),
        recipe(P + 'hazmat_suit'),
        recipe(P + 'heavy_suit_helmet'),
        recipe(P + 'heavy_suit')
    ]),
    entry('emi_storm', P + 'emi_shielding', 3, 2, ['machines_environment'], 'Electromagnetic Storm', 'ЭМИ-буря', [
        text('Since 1.5 an electromagnetic storm comes too: a glow in the sky that glides from violet to green and back. People hardly feel it, but electronics do. Deep ground weakens it; only a sealed shelter keeps it out.',
            'С 1.5 приходит и ЭМИ-буря: сияние в небе, плавно переходящее от фиолетового к зелёному и обратно. Людям она почти не страшна, а электронике — да. Глубина её ослабляет, полностью защищает только герметичное убежище.'),
        text('A body: its HUD flickers, the jetpack cuts out, self-repair stops, charge runs out faster, and now and then a short fault slows it down and wears it a little. Control stays. Better bodies resist more.\n\nArmor: its HUD flickers, the floodlight blinks, the aim shakes.',
            'Тело: HUD мерцает, джетпак работает с перебоями, самовосстановление стоит, заряд тратится быстрее, иногда короткий сбой замедляет и немного изнашивает. Управление остаётся. Лучшие тела устойчивее.\n\nБроня: HUD мерцает, прожектор мигает, прицел дрожит.'),
        note('Stations outside a sealed shelter stop while the storm lasts and go on afterwards; generators, batteries, cables and life support work on.',
            'Станции вне герметичного убежища стоят, пока идёт буря, и продолжают после; генераторы, аккумуляторы, кабель и жизнеобеспечение работают.'),
        item(P + 'emi_shielding', 'Electronics shielding: a gadget that keeps 90% of the interference off a body.', 'Экранирование электроники: гаджет, гасит 90% помех тела.'),
        recipe(P + 'emi_shielding'),
        item(P + 'emi_screen', 'EMI screen: an armor upgrade for the chest, front or back; 90% less interference.', 'ЭМИ-экран: улучшение брони на корпус спереди или сзади; помех на 90% меньше.'),
        recipe(P + 'emi_screen')
    ]),
    entry('temperature', 'minecraft:snowball', -1, 3, ['protection'], 'Temperature', 'Температура', [
        text('Since 1.5 places have a temperature: deserts, badlands and the Nether are hot, snowy lands and high mountains cold; nights, rain and height make it colder, a roof or deep ground evens it out, and fire, lava and furnaces warm it. A sealed shelter keeps 20°C.',
            'С 1.5 у места есть температура: в пустынях, столовых горах и Незере жарко, в снежных землях и высоко в горах холодно; ночь, дождь и высота охлаждают, крыша и глубина сглаживают, огонь, лава и печи греют. В герметичном убежище всегда 20°C.'),
        text('Between 5 and 30°C you are comfortable. Outside, heat or cold stress grows; in comfort it goes away.\n\nFrom 30 weakness, from 60 slower healing, from 90 damage, and wounds no longer heal. Heat makes you hungry faster, cold slower.',
            'От 5 до 30°C вам комфортно. Вне этого растёт стресс от жары или холода, в комфорте он проходит.\n\nС 30 слабость, с 60 хуже лечится, с 90 урон, и раны больше не заживают. В жару голод приходит быстрее, в холод медленнее.'),
        note('Artificial bodies do not feel cold; heat goes into their overheating. The pilot of a power armor is protected.',
            'Искусственные тела холода не чувствуют, жара идёт в их перегрев. Пилот силовой брони защищён.'),
        note('In the HUD the line Temperature fills from the middle: to the right in heat, to the left in cold; a sun or a snowflake shows the stage.',
            'В HUD строка «Темп.» заполняется от середины: вправо в жару, влево в холод; солнце или снежинка показывают стадию.')
    ]),
    entry('thermal_gear', P + 'thermal_liner', 1, 3, ['temperature'], 'Against Heat and Cold', 'От жары и холода', [
        text('The heavy suit keeps off most heat and cold, the hazmat suit a little. Each piece counts by its share.\n\nA thermal liner sewn into any piece — a suit or ordinary armor — keeps off 70% for that piece.',
            'Тяжёлый костюм хорошо защищает от жары и холода, химкостюм — немного. Каждая часть считается своей долей.\n\nТермоподкладка, вшитая в любую часть — костюма или обычной брони, — защищает эту часть на 70%.'),
        item(P + 'thermal_liner', 'Put a piece and a liner on the crafting table. A lined piece alone gives the liner back.', 'Часть брони и подкладку — на верстак. Подшитая часть одна — подкладка вернётся.'),
        recipe(P + 'thermal_liner'),
        block(P + 'heater', 'Warms everything within 6 blocks by 20°C while it is cold around.', 'Пока вокруг холодно, греет всё в 6 блоках на 20°C.'),
        recipe(P + 'heater', 'It runs on energy from the cable.', 'Работает от энергии из кабеля.')
    ]),
    entry('radiation_sources', P + 'radioactive_debris', -4, -3, ['contaminated_zones'], 'Sources', 'Источники', [
        block(P + 'radioactive_debris', 'Radioactive debris: radiation up to 10 blocks around, strongest next to it (8 units), weaker with distance.', 'Радиоактивные обломки: радиация до 10 блоков вокруг, сильнее всего вплотную (8 единиц), с расстоянием слабее.'),
        block(P + 'leaking_waste_barrel', 'A leaking waste barrel pollutes the air up to 7 blocks around (5 units next to it) and drips.', 'Протекающая бочка с отходами отравляет воздух до 7 блоков вокруг (5 единиц вплотную) и капает.'),
        text('Sources add to the background where you stand, so the dosimeter, the HUD, the contamination on you, bodies and armor all count them. Each full solid block between you and a source halves it: a wall, rock or the wall of a shelter is a good shield.',
            'Источники добавляются к фону там, где вы стоите, поэтому дозиметр, HUD, загрязнение на вас, тела и броня учитывают их сами. Каждый целый сплошной блок между вами и источником ослабляет его вдвое: стена, камень или стена убежища — хорошая защита.'),
        note('They are found in abandoned places and cannot be carried away whole: broken, debris gives cobbled deepslate and now and then raw uranium, a barrel some iron nuggets, sludge nothing. Breaking one is the way to clear the place.',
            'Их находят в заброшенных местах, целиком унести их нельзя: разрушенные обломки дают глубинный булыжник и иногда сырой уран, бочка — железные самородки, шлам — ничего. Разрушить источник — способ очистить место.')
    ]),
    entry('uranium', P + 'uranium_ingot', -2, -3, ['radiation_sources'], 'Uranium', 'Уран', [
        text('Uranium ore lies rarely and deep, from y −64 to −16, in small veins, in stone and in deepslate. It needs an iron pickaxe and radiates a little around itself (up to 3 blocks).',
            'Урановая руда лежит редко и глубоко, от y −64 до −16, небольшими жилами, в камне и в глубинном сланце. Её добывают железной киркой; она слегка фонит вокруг (до 3 блоков).'),
        block(P + 'deepslate_uranium_ore', 'A furnace or a blast furnace makes an ingot of the ore or of the raw uranium.', 'Печь или плавильная печь делает слиток из руды или из сырого урана.'),
        recipe(P + 'uranium_ingot_from_blasting'),
        note('Raw uranium and ingots radiate in the inventory: 0.03 units for each item, up to 4. A hazmat or heavy suit lessens it as it lessens any radiation. Keep the stock in chests.',
            'Сырой уран и слитки фонят в инвентаре: по 0,03 единицы за предмет, не больше 4. Химкостюм или тяжёлый костюм ослабляют это, как любую радиацию. Храните запас в сундуках.')
    ]),
    entry('ruins', 'minecraft:chest', -4, -5, ['radiation_sources'], 'Ruins of the Past', 'Руины прошлого', [
        text('Old buildings stand in newly explored land. The richer the place, the more dangerous it is.\n\nAn abandoned laboratory (small, in forests, plains and swamps) keeps electronics, filters and medicine among leaking waste barrels.\n\nIndustrial ruins (medium, in open land) keep metals, parts, upgrades and now and then a packed worn body, near radioactive debris.\n\nA ruined reactor (large and rare) has a core heaped with radioactive debris; the strongest technology lies there: processors, titanium, uranium, modules, worn bodies and wrecked power armor.',
            'В новых, ещё не исследованных землях стоят старые постройки. Чем богаче место, тем оно опаснее.\n\nЗаброшенная лаборатория (малая, в лесах, на равнинах и болотах) хранит электронику, фильтры и лекарства среди протекающих бочек с отходами.\n\nПромышленные руины (средние, на открытых местах) хранят металлы, детали, улучшения и иногда упакованное изношенное тело — рядом с радиоактивными обломками.\n\nРазрушенный реактор (большой и редкий): его активная зона завалена радиоактивными обломками; там лежит лучшая техника — процессоры, титан, уран, модули, изношенные тела и разбитая силовая броня.'),
        note('Found bodies and armor are badly damaged: repair them before use. /locate structure projectrebirth:abandoned_lab (industrial_ruins, ruined_reactor) finds the nearest one.',
            'Найденные тела и броня сильно повреждены: перед использованием их нужно чинить. /locate structure projectrebirth:abandoned_lab (industrial_ruins, ruined_reactor) находит ближайшую.')
    ]),
    entry('large_structures', P + 'wrecked_turret', -6, -5, ['ruins'], 'Great Ruins', 'Большие руины', [
        text('Far from home stand whole compounds of the old world. They are rarer than the small ruins and richer.\n\nA military base: walls, towers with dead turrets, a headquarters of three floors and a garage of wrecked power armors. Ammunition, plates, sometimes a weapon.\n\nA science complex: a hall of specimen tanks, a server room and an observatory under a dome. Electronics, medicine, synthetic bodies.\n\nAn abandoned factory: a smelting hall with glowing slag, presses and two smoking chimneys. Metals, parts, a worker armor now and then.',
            'Вдали от дома стоят целые комплексы старого мира. Они реже малых руин и богаче.\n\nВоенная база: стены, башни с мёртвыми турелями, штаб в три этажа и гараж с разбитой силовой бронёй. Боеприпасы, пластины, иногда оружие.\n\nНаучный комплекс: зал колб с образцами, серверная и обсерватория под куполом. Электроника, лекарства, синтетические тела.\n\nЗаброшенный завод: плавильный цех со светящимся шлаком, прессы и две дымящие трубы. Металлы, детали, иногда рабочая броня.'),
        text('A communication station: a lattice mast with red lamps and dishes, a room with a wall of screens. Electronics and batteries.\n\nA defensive outpost: walls, two towers with searchlights, barracks and an armory.\n\nA contamination zone: an ancient arch over pools of irradiated sludge. Each block of sludge radiates a little, and a pool adds them all up: come in protection. The richest loot here lies by a wrecked armor of an expedition that never came back.',
            'Станция связи: решётчатая мачта с красными огнями и тарелками, зал со стеной экранов. Электроника и аккумуляторы.\n\nОборонительный аванпост: стены, две башни с прожекторами, казарма и оружейная.\n\nЗона заражения: древняя арка над лужами радиоактивного шлама. Каждый блок шлама фонит немного, а лужа складывает их все: приходите в защите. Самый богатый лут здесь лежит у разбитой брони экспедиции, которая не вернулась.'),
        note('A wrecked power armor cannot be repaired, but a wrench with sneaking takes it apart for iron and armor plates. Broken, a monitor gives a circuit board, a rack boards, iron and cable, a tank glass, an ammo crate ammunition; with silk touch they come away whole for your own base, and a lamp always does. Most screens, racks and tanks in the ruins are broken and most machines rusted through: only about one machine in five still works; the rest give scrap. /locate structure projectrebirth:military_base (science_complex, abandoned_factory, comm_station, defensive_outpost, contamination_zone).',
            'Разбитую силовую броню не починить, но гаечный ключ с зажатым Shift разбирает её на железо и бронепластины. Разобранный монитор даёт плату, стойка — платы, железо и кабель, колба — стекло, оружейный ящик — патроны; с «Шёлковым касанием» они снимаются целиком для своей базы, а лампа снимается всегда. Большинство экранов, стоек и колб в руинах разбиты, а машины проржавели: работает примерно одна из пяти, остальные идут на лом. /locate structure projectrebirth:military_base (science_complex, abandoned_factory, comm_station, defensive_outpost, contamination_zone).')
    ]),
    entry('guard_turret', P + 'turret', -8, -5, ['large_structures'], 'Guard Turrets', 'Турели охраны', [
        text('Some turrets of the military base, the outpost and the communication station still work. A working turret sweeps its sector; when it sees you within about 20 blocks it beeps, takes a second to aim, then fires bursts of three. Its bullets hit like a rifle: armor and a power armor take them.\n\nIt sees only in a straight line: a wall, a corner or a hill hides you. It does not move and does not chase. Destroyed, it is left as a broken turret and drops scrap, ammunition and sometimes a board or an actuator.',
            'Часть турелей военной базы, аванпоста и станции связи ещё работает. Рабочая турель осматривает свой сектор; заметив вас примерно в 20 блоках, она пищит, секунду целится и бьёт очередями по три. Пули бьют как винтовка: броня и силовая броня их принимают.\n\nОна видит только по прямой: стена, угол или холм вас скрывают. Она не двигается и не преследует. Уничтоженная остаётся сломанной турелью и роняет лом, патроны и иногда плату или привод.'),
        note('Approach from cover, or from behind where its head has to turn. Switched off in the config ([hostile]), the turrets stand broken.',
            'Подходите из-за укрытия или сзади, где ей приходится поворачивать голову. Если их выключить в конфиге ([hostile]), турели стоят сломанными.')
    ]),
    entry('patrol_robot', P + 'patrol_robot_spawn_egg', -10, -5, ['guard_turret'], 'Patrol Robots', 'Патрульные роботы', [
        text('Two-metre walkers guard the military base, the outpost, the factory, the communication station and the industrial ruins. Each keeps to its post and walks round it; when it sees you within about 16 blocks it comes closer and fires short bursts from the gun of its right arm. Come up close and it swings its heavy left fist.\n\nDestroyed, it leaves its wreck where it stood, like a broken power armor: take it apart with the repair wrench while sneaking for iron, boards, actuators and cable.',
            'Двухметровые шагающие машины охраняют военную базу, аванпост, завод, станцию связи и промышленные руины. Каждая держится своего поста и обходит его; заметив вас примерно в 16 блоках, подходит ближе и бьёт короткими очередями из пушки на правой руке. Если подойти вплотную, бьёт тяжёлым левым кулаком.\n\nУничтоженная оставляет свой остов на месте, как разбитая силовая броня: разберите его гаечным ключом, зажав Shift, — получите железо, платы, приводы и кабель.'),
        note('A wall breaks its line of fire, as with the turrets. The machines of the ruins do not hurt each other. Settings in the config ([hostile.patrol_robot]).',
            'Стена закрывает её линию огня, как у турелей. Машины руин друг друга не ранят. Настройки в конфиге ([hostile.patrol_robot]).')
    ]),
    entry('mech', P + 'mech_spawn_egg', -10, -3, ['patrol_robot'], 'The Mech', 'Мех', [
        text('One heavy walker, about three and a half blocks tall, guards the yard of each military base; its health bar shows while you are near. A twin machine gun under its right arm fires long bursts. Now and then the rocket pod on its left shoulder marks the ground under you with a red ring and an alarm: a moment later the rockets fall there, so do not stay in the ring. Come up close and it stomps, throwing everyone back.\n\nAt half its health it kneels and sheds its chest plate and rocket pod (it takes no damage meanwhile). Then it fights stripped, its glowing core bare: a gatling rises from behind its back and sprays long bursts; it charges straight at you and stomps more often, and on the jetpack on its back it takes off, circles over you firing and comes down with a shock. There is no hiding on a roof from it. No more rockets.',
            'Одна тяжёлая шагающая машина ростом около трёх с половиной блоков охраняет двор каждой военной базы; пока вы рядом, видна полоса её здоровья. Спаренный пулемёт под правой рукой бьёт длинными очередями. Время от времени ракетный блок на левом плече отмечает землю под вами красным кругом и сигналом тревоги: через мгновение туда падают ракеты, поэтому не оставайтесь в круге. Вблизи она топает и отбрасывает всех вокруг.\n\nПотеряв половину здоровья, мех опускается на колено и сбрасывает нагрудную плиту и ракетный блок (в это время урон ему не проходит). Дальше он дерётся без брони, со светящимся ядром наружу: из-за спины поднимается пулемёт Гатлинга с длинными очередями, мех бросается тараном и чаще топает, а на джетпаке взлетает, кружит над вами, стреляя, и приземляется с ударной волной. На крыше от него не спрятаться. Ракет больше нет.'),
        note('Destroyed, it leaves its wreck: the repair wrench while sneaking takes it apart for a lot of metal, titanium, boards, actuators, processors and power cells. The rockets do not break blocks unless the config says so ([hostile.mech]).',
            'Уничтоженный, он оставляет остов: гаечный ключ с зажатым Shift разбирает его на много металла, титан, платы, приводы, процессоры и энергоячейки. Ракеты не разрушают блоки, если это не включено в конфиге ([hostile.mech]).')
    ]),
    entry('mutants', P + 'glowing_ghoul_spawn_egg', -3, -2, ['contaminated_zones'], 'Mutants', 'Мутанты', [
        text('Where a catastrophe left its contamination, in the contamination zone and in the laboratories and the reactor, mutants live. Mutated hounds are skinned, fast and come only in packs of three to five: when one sees you, the whole pack runs at you. The glowing ghoul, a worker in the rags of a hazmat suit, is slow, but spits toxic slime from afar; standing near it gives you radiation and toxins, and when it dies it leaves a toxic puddle that dries up after a few minutes.',
            'Там, где катастрофа оставила загрязнение, в «Зоне заражения», в лабораториях и у реактора живут мутанты. Мутировавшие псы — ободранные, быстрые и ходят только стаями по три–пять: заметит один — бросится вся стая. Светящийся гуль, рабочий в лохмотьях защитного костюма, медленный, но издалека плюётся токсичной слизью; рядом с ним вы получаете радиацию и токсины, а умирая, он оставляет токсичную лужу, которая высыхает через несколько минут.'),
        text('The brute is rare and very strong. Its blow throws you into the air. From a distance it roars and charges straight at you (dodge aside: a wall it runs into stuns it for a moment), or leaps onto you and lands with a shock. Its body stays after death, lying face down, and radiates until it rots away and sinks into the ground.',
            'Громила редкий и очень сильный. Его удар подбрасывает в воздух. Издалека он ревёт и бросается на вас тараном (уклоняйтесь в сторону: врезавшись в стену, он на миг теряет ориентацию) или прыгает на вас и приземляется с ударной волной. Его тело остаётся после смерти лицом вниз и фонит радиацией, пока не сгниёт и не уйдёт в землю.'),
        text('Held up on the way to you, a mutant breaks through. Most break only weak blocks: glass, wooden doors and fences, leaves, wool. The brute and the butcher break almost anything except hard blocks: obsidian, iron blocks, the plating of a node, shelter doors. The brute smashes a 3 by 3 piece of wall in one to three blows, the butcher brings down the whole wall before it with one. A stone wall only holds them for a while.\n\nA wall does not hide you either. They come to the noise: breath, steps, the hum of a machine. Within 16 blocks a mutant hears you through stone.',
            'Если путь к вам закрыт, мутант ломится напролом. Большинство ломает только слабые блоки: стекло, деревянные двери и заборы, листву, шерсть. Громила и Мясник ломают почти всё, кроме крепких блоков: обсидиана, железных блоков, бронеплит узла, дверей убежища. Громила выбивает кусок стены 3 на 3 за один–три удара, Мясник одним ударом валит всю стену перед собой. Каменная стена задержит их лишь ненадолго.\n\nОт них не спрятаться и за стеной. Они идут на шум: дыхание, шаги, гудение машины. В 16 блоках мутант слышит вас сквозь камень.'),
        note('L.: I sat out the night in a cellar without a candle. It found me anyway. They do not need eyes.',
            'Л.: Я пересидел ночь в погребе без свечи. Он всё равно нашёл. Глаза им не нужны.'),
        note('Mutants do not burn in the sun and do not come in peaceful. Settings in the config ([hostile.mutants]; breaking blocks: [hostile.mutants.breaking], under the game rule mobGriefing).',
            'Мутанты не горят на солнце и не появляются на мирной сложности. Настройки в конфиге ([hostile.mutants]; разрушение блоков — [hostile.mutants.breaking], действует правило игры mobGriefing).')
    ]),
    // 1.9.0, block C: the mutants as the beasts of the Wasteland, in the voice of docs/LORE.md
    entry('mutant_ecology', P + 'mutagen', -5, -2, ['mutants'], 'Mutants: Ecology', 'Мутанты: экология', [
        text('ARCHIVIST · MUTANTS: ECOLOGY\n\nThe R-series agents together with radiation change living organisms. The changed species form no organised groups. They are spread over the land as ordinary fauna; each species keeps to its own places and its own time.',
            'АРХИВАРИУС · МУТАНТЫ: ЭКОЛОГИЯ\n\nАгенты серии «Р» в сочетании с радиацией изменяют живые организмы. Изменённые виды не образуют организованных групп. Они распределены по местности как обычная фауна; каждый вид держится своих мест и своего времени.'),
        text('Mutants attack not only people: villagers, animals and machines are prey to them too. They avoid open fire.',
            'Мутанты нападают не только на людей: жители, животные и машины для них такая же добыча. Открытого огня они избегают.'),
        note('L.: A fire for the night is no luxury. They do not come near it.',
            'Л.: Костёр на ночь — не роскошь. К огню они не подходят.'),
        text('REFERENCE\n\nWhere and when each kind comes is in the data (projectrebirth/mutant_spawns): biomes, contamination, time of day, light, depth, water, catastrophe, stage of the Wasteland, group size. Hounds, ghouls and brutes live in contaminated chunks and the contamination zone; from stage II packs of hounds roam at night outside them too.',
            'СПРАВКА\n\nГде и когда появляется каждый вид — в данных (projectrebirth/mutant_spawns): биомы, заражённость, время суток, свет, глубина, вода, катастрофа, стадия Пустоши, размер группы. Псы, гули и громилы живут в заражённых чанках и «Зоне заражения»; со стадии II ночью стаи псов бродят и вне их.'),
        text('Limit: 6 mutants within 48 blocks of a player (×1, ×1.25, ×1.5, ×2 by stage) and 80 in a dimension. Far from players they vanish as ordinary monsters do. Fire, a lit campfire and lava within 4 blocks drive them off.',
            'Лимит: 6 мутантов в 48 блоках от игрока (×1, ×1,25, ×1,5, ×2 по стадиям) и 80 в измерении. Вдали от игроков они исчезают, как обычные монстры. Огонь, горящий костёр и лава ближе 4 блоков их отпугивают.')
    ]),
    entry('mutated_animals', P + 'mutated_cow_spawn_egg', -6, -3, ['mutant_ecology'], 'Mutated Animals', 'Мутировавшие животные', [
        text('ARCHIVIST · MUTATED ANIMALS\n\nAnimals that stay long on contaminated ground change. Growths, extra horns and heads are seen. Behaviour changes: some individuals become aggressive, some extremely timid. The tissue of such animals is contaminated.',
            'АРХИВАРИУС · МУТИРОВАВШИЕ ЖИВОТНЫЕ\n\nЖивотные, долго находящиеся на заражённой земле, изменяются. Наблюдаются наросты, лишние рога и головы. Поведение меняется: часть особей становится агрессивной, часть — крайне пугливой. Ткани таких животных заражены.'),
        entity(P + 'mutated_cow', 'The mutated cow: a third horn and growths on the back; it charges.', 'Мутировавшая корова: третий рог и наросты на спине; бросается на людей.'),
        entity(P + 'mutated_pig', 'The mutated pig: tusks and bumps along the spine; it bites.', 'Мутировавшая свинья: клыки и шишки вдоль хребта; кусается.'),
        entity(P + 'mutated_chicken', 'The mutated chicken: a second small head; it runs from people.', 'Мутировавшая курица: вторая маленькая голова; убегает от людей.'),
        note('L.: Keep the herd away from the spots. Five minutes, and it is not your cow any more.',
            'Л.: Держи скот подальше от пятен. Пять минут — и это уже не твоя корова.'),
        text('REFERENCE\n\nA cow, a pig and a chicken in a contaminated chunk or the contamination zone mutate after 5 minutes spent there near a player; a wolf becomes a mutated hound. Young, tamed, named and leashed animals do not. Their meat is contaminated (+25 toxins). Which animal becomes what is in the data (projectrebirth/mutation).',
            'СПРАВКА\n\nКорова, свинья и курица в заражённом чанке или «Зоне заражения» мутируют за 5 минут, проведённых там рядом с игроком; волк становится мутировавшим псом. Детёныши, ручные, названные и привязанные животные не мутируют. Их мясо заражено (+25 токсинов). Кто во что превращается — в данных (projectrebirth/mutation).')
    ]),
    entry('mutant_loot', P + 'toxic_gland', -6, -1, ['mutant_ecology'], 'Loot of Mutants', 'Добыча с мутантов', [
        text('ARCHIVIST · LOOT OF MUTANTS\n\nThe tissue of mutants holds substances fit for processing. The protocol allows their use with protective measures observed.',
            'АРХИВАРИУС · ДОБЫЧА С МУТАНТОВ\n\nТкани мутантов содержат вещества, пригодные для переработки. Протокол допускает их использование при соблюдении мер защиты.'),
        note('L.: The bone glows. Do not keep it in your pocket longer than you must.',
            'Л.: Кость фонит. Не держи её в кармане дольше, чем нужно.'),
        item(P + 'mutagen', 'Mutagen: hounds, ghouls, brutes and mutated animals.', 'Мутаген: псы, гули, громилы и мутировавшие животные.'),
        item(P + 'toxic_gland', 'Toxic gland: mostly ghouls.', 'Токсичная железа: чаще всего гули.'),
        item(P + 'chitin_plate', 'Chitin plate: brutes.', 'Хитиновая пластина: громилы.'),
        item(P + 'radioactive_bone', 'Radioactive bone: ghouls and brutes. In the inventory it radiates like uranium.', 'Радиоактивная кость: гули и громилы. В инвентаре фонит, как уран.'),
        recipe(P + 'antitoxin', 'Antitoxin: for 5 minutes only half of new toxins reach the body; it stops a wound infection.', 'Антитоксин: 5 минут внутрь доходит только половина новых токсинов; останавливает заражение раны.'),
        recipe(P + 'antiseptic_from_mutagen'),
        recipe(P + 'biofilter', 'The biofilter lasts twice as long as an ordinary filter.', 'Биофильтр служит вдвое дольше обычного фильтра.'),
        recipe(P + 'chitin_plating', 'Chitin plating of bodies: armor 2.5 and toughness 1 per plate.', 'Хитиновые бронепластины тела: броня 2,5 и прочность 1 на пластину.'),
        recipe(P + 'decontamination_solution_from_mutagen', 'A cheaper decontamination solution.', 'Более дешёвый дезактивационный раствор.')
    ]),
    // 1.9.0, block D: the new mutants
    entry('crawler', P + 'crawler_spawn_egg', -7, -2, ['mutant_ecology'], 'Crawler', 'Ползун', [
        text('ARCHIVIST · CRAWLER\n\nA pale blind arthropod of the deep caves, descended from cave fauna. It moves under the surface of earth and stone; above ground only the spines of its back show, and the rock cracks where it passes. It attacks from below.',
            'АРХИВАРИУС · ПОЛЗУН\n\nБледное слепое членистоногое глубоких пещер, потомок пещерной фауны. Движется под поверхностью земли и камня; над ней видны только шипы спины, а там, где он проходит, трескается порода. Нападает снизу.'),
        entity(P + 'crawler', 'The crawler.', 'Ползун.'),
        note('L.: The floor cracks — step aside. It comes up right under your feet.', 'Л.: Пол трещит — шаг в сторону. Он вылезет прямо под ногами.'),
        text('REFERENCE\n\nCaves below height 0, in darkness. Out of the ground it strikes one and a half times as hard, fights for 6 seconds and burrows again. Under the ground it takes half the damage; under the open sky one and a half times, and it is slower. It burrows only into earth and stone.',
            'СПРАВКА\n\nПещеры ниже высоты 0, темнота. Выскакивая из земли, бьёт в полтора раза сильнее, дерётся 6 секунд и снова закапывается. Под землёй получает половину урона, под открытым небом — в полтора раза больше и медленнее ходит. Закапывается только в землю и камень.')
    ]),
    entry('screamer', P + 'screamer_spawn_egg', -8, -3, ['crawler'], 'Screamer', 'Крикун', [
        text('ARCHIVIST · SCREAMER\n\nA late stage of the change of a person left outside. Physically weak; it keeps away from its prey. Its cry carries far: mutants around come to it, the human vestibular apparatus fails, electronics are disturbed.',
            'АРХИВАРИУС · КРИКУН\n\nПоздняя стадия изменения человека, оставшегося снаружи. Физически слаб, держится в стороне от добычи. Его крик слышен далеко: мутанты вокруг идут на него, у человека отказывает вестибулярный аппарат, электроника сбоит.'),
        entity(P + 'screamer', 'The screamer.', 'Крикун.'),
        note('L.: Kill it first. Then the rest.', 'Л.: Сначала его. Потом остальных.'),
        text('REFERENCE\n\nContaminated places at night; from stage II also during a toxic storm, a radiation burst or acid rain. A scream every 15 seconds: within 24 blocks mutants without prey go for its prey, a human reels for 4 seconds, bodies and armor are disturbed for 4 seconds as in an EMI storm. Garrison machines shoot it first.',
            'СПРАВКА\n\nЗаражённые места ночью; со стадии II — ещё и в токсичный шторм, радиационный выброс и кислотный дождь. Крик раз в 15 секунд: в 24 блоках мутанты без добычи идут на его добычу, у человека 4 секунды кружится голова, тела и броня 4 секунды сбоят, как в ЭМИ-бурю. Машины гарнизона стреляют в него первым.')
    ]),
    entry('rat_swarm', P + 'rat_spawn_egg', -8, -1, ['crawler'], 'Rat Swarm', 'Крысиный рой', [
        text('ARCHIVIST · RAT SWARM\n\nRats of ruins and settlements, enlarged and aggressive. They move in swarms of many individuals; a bite carries the agent into the wound. They avoid fire.',
            'АРХИВАРИУС · КРЫСИНЫЙ РОЙ\n\nКрысы руин и поселений, увеличенные и агрессивные. Передвигаются роем из многих особей; укус заносит агент в рану. Огня избегают.'),
        entity(P + 'rat', 'A rat of the swarm.', 'Крыса роя.'),
        note('L.: One rat is nothing. Where there is one, there are ten. A torch in hand.', 'Л.: Одна крыса — ерунда. Где одна, там десять. Факел в руку.'),
        text('REFERENCE\n\nIn ruins and villages from stage III, 6 to 10 at once. Hit one, and the whole swarm goes for you. A rat counts as a fifth of a mutant for the limits.',
            'СПРАВКА\n\nВ руинах и деревнях со стадии III, по 6–10 сразу. Ударишь одну — бросается весь рой. Для лимитов мутантов крыса считается как пятая часть.')
    ]),
    entry('hunter', P + 'hunter_spawn_egg', -9, -2, ['crawler'], 'Hunter', 'Охотник', [
        text('ARCHIVIST · HUNTER\n\nOrigin unknown. In darkness and in fog or dust it is almost invisible. It stalks its prey and attacks with a leap. Bright light drives it off.',
            'АРХИВАРИУС · ОХОТНИК\n\nПроисхождение неизвестно. В темноте, в тумане и в пыли почти невидим. Выслеживает добычу и нападает прыжком. Яркий свет его отгоняет.'),
        entity(P + 'hunter', 'The hunter.', 'Охотник.'),
        note('L.: If the fog shimmers where there is no wind, turn on the light.', 'Л.: Если туман дрожит там, где нет ветра, — включай свет.'),
        text('REFERENCE\n\nFrom stage II at night and during a toxic or dust storm. Hidden where the block light is below 8; a blow given or taken shows it for 3 seconds. Block light of 12 and more (a floodlight, lamps) makes it back away.',
            'СПРАВКА\n\nСо стадии II ночью и в токсичный шторм или пыльную бурю. Скрыт там, где свет от блоков ниже 8; удар, нанесённый им или по нему, показывает его на 3 секунды. От света блоков 12 и выше (прожектор, лампы) отступает.')
    ]),
    entry('drowner', P + 'drowner_spawn_egg', -7, 0, ['crawler'], 'Drowner', 'Утопленник', [
        text('ARCHIVIST · DROWNER\n\nAn organism of contaminated water bodies, swollen and grown over with algae. It moves fast under water and slowly on land. It pulls swimmers to the bottom and attacks boats from below.',
            'АРХИВАРИУС · УТОПЛЕННИК\n\nОрганизм заражённых водоёмов, раздутый и обросший водорослями. Быстро движется под водой, медленно — на суше. Утаскивает плывущих на дно и нападает на лодки снизу.'),
        entity(P + 'drowner', 'The drowner.', 'Утопленник.'),
        note('L.: Do not swim where the water is contaminated. Not even in a boat.', 'Л.: Не плавай там, где заражена вода. Даже на лодке.'),
        text('REFERENCE\n\nWater in contaminated places: rivers, swamps, lakes in spots. A blow in the water drags the swimmer down for 3 seconds. Under a boat it strikes it from below; a boat breaks after about three blows.',
            'СПРАВКА\n\nВода в заражённых местах: реки, болота, озёра в пятнах. Удар в воде утаскивает пловца вниз на 3 секунды. Под лодкой бьёт её снизу; лодка ломается примерно с трёх ударов.')
    ]),
    entry('polluted_water', P + 'polluted_water_bottle', -1, -3, ['contaminated_zones'], 'Polluted Water', 'Загрязнённая вода', [
        text('Water is polluted where the ground is contaminated (a contaminated zone on the HUD), and during a toxic storm or acid rain wherever it lies under the open sky. It looks like any water. Swimming in it gives a person toxins (less in a protective suit) and soils whoever swims, so a decontamination is due afterwards.\n\nA glass bottle or a bucket filled there holds polluted water. Drunk, a bottle of it gives toxins; it is no potion, so neither the brewing stand nor any recipe takes it. Poured from the bucket, it is just water again.',
            'Вода загрязнена там, где заражена земля (в HUD — «заражённая зона»), а во время токсичного шторма и кислотного дождя — везде, где она лежит под открытым небом. На вид это обычная вода. Купание в ней даёт человеку токсины (в защитном костюме меньше) и пачкает того, кто плавает, — после этого нужна дезактивация.\n\nБутылка или ведро, наполненные там, содержат загрязнённую воду. Выпитая бутылка такой воды даёт токсины; это не зелье, поэтому её не принимает ни варочная стойка, ни один рецепт. Вылитая из ведра, она снова просто вода.'),
        block(P + 'water_purifier', 'The water purifier cleans it: polluted water in, a filter cartridge of the air filtration unit, clean water out (a bottle into a water bottle, a bucket into a water bucket). It needs energy; each bottle wears the cartridge a little (fifty bottles a cartridge), a used one turns spent. Hoppers bring water and cartridges and take the clean water away.',
            'Водоочиститель очищает её: загрязнённая вода на входе, фильтрующий картридж установки фильтрации воздуха, чистая вода на выходе (бутылка — в бутылку воды, ведро — в ведро воды). Нужна энергия; каждая бутылка немного изнашивает картридж (пятьдесят бутылок на картридж), израсходованный становится отработанным. Воронки подают воду и картриджи и забирают чистую воду.'),
        recipe(P + 'water_purifier'),
        note('Settings in the config ([water]).', 'Настройки в конфиге ([water]).')
    ]),
    entry('weather_station', P + 'weather_station', 1, -3, ['catastrophes'], 'Weather Station', 'Метеостанция', [
        block(P + 'weather_station', 'The weather station foresees the next catastrophe of its dimension, earlier than the usual warning: ten minutes ahead it knows the kind and the time within five minutes. It needs energy and the open sky right above it. Its window shows the forecast, the sky now and the last catastrophes.',
            'Метеостанция заранее видит следующую катастрофу своего измерения, раньше обычного предупреждения: за десять минут она знает её вид и время с точностью до пяти минут. Ей нужны энергия и открытое небо прямо над ней. В окне — прогноз, состояние неба сейчас и последние катастрофы.'),
        text('Every player within 64 blocks of the station sees the forecast in the HUD, in place of the line of the warning.\n\nThe station gives a redstone signal five minutes before a catastrophe it foresees and while one goes on: close the airlock, start the reserve. A comparator reads how close the catastrophe is (stronger as it comes nearer, 15 during it).',
            'Все игроки в 64 блоках от станции видят прогноз в HUD вместо строки предупреждения.\n\nСтанция даёт сигнал красного камня за пять минут до катастрофы, которую видит, и пока та идёт: закройте шлюз, включите резерв. Компаратор показывает, насколько близко катастрофа (чем ближе, тем сильнее, во время неё — 15).'),
        recipe(P + 'weather_station'),
        text('The long range forecast module, put into the station, sees thirty minutes ahead and tells the exact time, the intensity and the length of the catastrophe. It takes more energy.',
            'Модуль дальнего прогноза, вставленный в станцию, видит на тридцать минут вперёд и сообщает точное время, интенсивность и длительность катастрофы. Он потребляет больше энергии.'),
        recipe(P + 'long_range_forecast_module'),
        note('Settings in the config ([weather_station]).', 'Настройки в конфиге ([weather_station]).')
    ]),
    entry('monitoring_station', P + 'monitoring_station', 0, -4, ['contaminated_zones', 'weather_station'], 'Monitoring Station', 'Станция мониторинга', [
        block(P + 'monitoring_station', 'The environmental monitoring station scans the contamination of the ground around it, eight chunks each way, every few seconds, as long as it has energy. Its window shows a map of the chunks: radiation yellow, toxins green, the brighter the stronger; the station, the shelters (air filtration units) and the players are marked. Point at a chunk for its numbers. Below, a graph of the peaks of the last game days.',
            'Станция экологического мониторинга, пока у неё есть энергия, каждые несколько секунд сканирует заражение земли вокруг — по восемь чанков в каждую сторону. В её окне карта чанков: радиация жёлтым, токсины зелёным, чем ярче, тем сильнее; отмечены станция, убежища (установки фильтрации) и игроки. Наведите на чанк, чтобы увидеть числа. Ниже — график пиков за последние игровые дни.'),
        text('Put paper in and press Print: the station prints the scan as a contamination map for an expedition. Used from the hand, the map shows the picture of the day it was printed; it does not change. A comparator next to the station reads the strongest contamination close to it.',
            'Положите бумагу и нажмите «Печать»: станция напечатает скан как карту заражения для экспедиции. Если использовать карту из руки, она покажет снимок на день печати; со временем он не меняется. Компаратор рядом со станцией показывает самое сильное заражение возле неё.'),
        recipe(P + 'monitoring_station'),
        note('Settings in the config ([monitoring_station]).', 'Настройки в конфиге ([monitoring_station]).')
    ]),
    entry('field_scouting', P + 'field_analyzer', 2, -4, ['monitoring_station'], 'Scouting in the Field', 'Разведка в поле', [
        item(P + 'field_analyzer', 'The field analyzer, held in either hand, shows under the status panel how much radiation and toxins the ground of your chunk holds and what the sources around you (radioactive blocks, uranium ore, creatures) give, with a small map of the chunks around. Near a source it clicks, the faster the stronger.',
            'Полевой анализатор, если держать его в любой руке, показывает под панелью статуса, сколько радиации и токсинов в земле вашего чанка и сколько дают источники рядом (радиоактивные блоки, урановая руда, существа), и небольшую карту чанков вокруг. Возле источника он щёлкает — чем сильнее, тем чаще.'),
        recipe(P + 'field_analyzer'),
        item(P + 'sensor_module', 'The sensor module is a gadget of artificial bodies: the body shows a map of the contamination around, with the source blocks (violet crosses) and the ruins of the mod (brown squares) marked. Its reach grows with the class of the body: from two chunks each way for the basic robot to six for the premium body.',
            'Сенсорный модуль — гаджет искусственных тел: тело показывает карту заражения вокруг с отметками блоков-источников (фиолетовые крестики) и руин мода (коричневые квадраты). Дальность растёт с классом тела: от двух чанков в каждую сторону у базового робота до шести у премиального тела.'),
        recipe(P + 'sensor_module'),
        item(P + 'sensor_unit', 'The sensor unit does the same for the pilot of power armor; it goes on the helmet and reaches five chunks each way.',
            'Сенсорный блок делает то же для пилота силовой брони; ставится на шлем и видит на пять чанков в каждую сторону.'),
        recipe(P + 'sensor_unit'),
        note('Settings in the config ([scouting]).', 'Настройки в конфиге ([scouting]).')
    ]),
    entry('dosimeter', P + 'dosimeter', 1, 1, ['protection'], 'Dosimeter', 'Дозиметр', [
        item(P + 'dosimeter', 'Carried, it shows your dose and the radiation, and clicks.', 'В инвентаре показывает дозу и радиацию и щёлкает.'),
        recipe(P + 'dosimeter'),
        note('Nobody feels radiation. Without a dosimeter the HUD does not show the dose at all.', 'Радиацию никто не чувствует. Без дозиметра HUD дозу вовсе не показывает.'),
        text('The dosimeter tells what reaches you. Where it comes from, the field analyzer tells: held in hand, it shows the contamination of the ground and of the sources around you (see Scouting in the Field).',
            'Дозиметр говорит, сколько радиации до вас доходит. Откуда она — скажет полевой анализатор: в руке он показывает заражение земли и источников вокруг (см. «Разведка в поле»).'),
        note('Since 1.9 the HUD also shows the accumulated dose and the hearts of maximum health it has taken (without a dosimeter only the hearts).',
            'С 1.9 HUD показывает и накопленную дозу, и сколько сердец максимума здоровья она отняла (без дозиметра — только сердца).')
    ]),
    entry('medicine', P + 'antiradin', 1, -1, ['catastrophes'], 'Medicine', 'Лекарства', [
        item(P + 'antiradin', 'Antiradin: drink it to lose 80 of the dose.', 'Антирадин: выпейте, чтобы снять 80 единиц дозы.'),
        recipe(P + 'antiradin'),
        item(P + 'sorbent', 'Sorbent: drink it to lose 50 of the toxic load.', 'Сорбент: выпейте, чтобы снять 50 единиц токсинов.'),
        recipe(P + 'sorbent')
    ]),
    entry('machines_environment', P + 'sealing_module', 3, 0, ['medicine', 'dosimeter'], 'Bodies and Armor', 'Тела и броня', [
        text('Artificial bodies do not get sick, but without a sealing module acid adds wear (since 1.5, not damage); better bodies wear slower.\n\nA power armor pilot is safe from toxins and acid, and only a fifth of the radiation reaches them. Plating adds more protection.',
            'Искусственные тела не болеют, но без модуля герметизации кислота копит износ (с 1.5 — не урон); лучшие тела — медленнее.\n\nПилот силовой брони защищён от токсинов и кислоты, а радиации до него доходит только пятая часть. Обшивка добавляет защиту.'),
        note('In a catastrophe, contamination settles on bodies and armor too. Wash it off before you go into the shelter.', 'В катастрофу загрязнение оседает и на телах, и на броне. Смойте его, прежде чем входить в убежище.')
    ])
]);

// ================================================================ shelter

category('shelter', P + 'air_filtration_unit', 'Shelter', 'Убежище', [
    entry('sealed_room', P + 'air_filtration_unit', -3, 0, [], 'Sealed Room', 'Герметичное помещение', [
        text('A sealed room is the only place where a person is fully safe without gear: its own air, half the radiation, no acid.\n\nThe air filtration unit placed inside finds the room by itself: up to 4096 blocks of air per unit, up to 8 units in one room.',
            'Герметичное помещение — единственное место, где человек полностью защищён без снаряжения: свой воздух, радиация вдвое слабее, кислоты нет.\n\nУстановка фильтрации воздуха, поставленная внутри, сама находит помещение: до 4096 блоков воздуха на установку, до 8 установок в одном помещении.'),
        block(P + 'air_filtration_unit', 'It needs energy and a filter cartridge.', 'Ей нужны энергия и фильтрующий картридж.'),
        recipe(P + 'air_filtration_unit'),
        text('Walls are blocks that close a whole face: full blocks, glass, slabs and stairs by their whole side. Leaves, fences, panes and open sky leak.',
            'Стены — блоки, закрывающие грань целиком: полные блоки, стекло, полублоки и ступени целой гранью. Листва, заборы, панели и открытое небо — утечка.'),
        note('The mod\'s energy cable may go through a wall: the room stays sealed.', 'Энергокабель мода можно провести сквозь стену: помещение останется герметичным.'),
        text('Since 1.9 the air of the Wasteland stays outside a sealed room: inside, the body clears its toxins and dose by itself, a night of sleep takes away 30% of the toxins, and what grows inside is clean.',
            'С 1.9 воздух Пустоши остаётся за стенами герметичного помещения: внутри тело само выводит токсины и дозу, ночь сна снимает 30% токсинов, а выращенное внутри чисто.')
    ]),
    entry('shelter_doors', P + 'airlock_door', -1, -1, ['sealed_room'], 'Doors and Airlock', 'Двери и шлюз', [
        block(P + 'airlock_door', 'The airlock door holds the air when closed.', 'Шлюзовая дверь держит воздух, когда закрыта.'),
        recipe(P + 'airlock_door'),
        recipe(P + 'sealed_hatch', 'The sealed hatch is the same for floors and ceilings.', 'Герметичный люк — то же для пола и потолка.'),
        text('Iron and copper doors and trapdoors leak a little; wooden ones do not hold the air at all.\n\nTwo airlock doors with a small room between them (up to 64 blocks) make an airlock: they never open at the same time.',
            'Железные и медные двери и люки пропускают немного воздуха, деревянные не держат вовсе.\n\nДве шлюзовые двери с маленькой комнатой между ними (до 64 блоков) — это шлюз: они никогда не открываются одновременно.')
    ]),
    entry('filter_cartridges', P + 'filter_cartridge', -1, 1, ['sealed_room'], 'Cartridges and Energy', 'Картриджи и энергия', [
        item(P + 'filter_cartridge', 'The cartridge cleans the air; the dirtier, the faster it wears.', 'Картридж очищает воздух; чем грязнее, тем быстрее он тратится.'),
        recipe(P + 'filter_cartridge'),
        recipe(P + 'filter_cartridge_refill', 'A spent cartridge is refilled at the assembly station.', 'Отработанный картридж заправляют на сборочной станции.'),
        text('The unit takes energy through the cable: 4 FE a tick and 10 more per 1000 blocks of its room. Its window shows the room, the air, the energy and the cartridge. Hoppers bring new cartridges and take the spent ones.',
            'Установка берёт энергию по кабелю: 4 FE за тик и ещё 10 за каждую 1000 блоков её помещения. Окно установки показывает помещение, воздух, энергию и картридж. Воронки подают новые картриджи и забирают отработанные.')
    ]),
    entry('decontamination', P + 'decontamination_chamber', 1, -1, ['shelter_doors'], 'Decontamination', 'Дезактивация', [
        text('In a catastrophe, external contamination settles on people, their gear, bodies and armor. What is not washed off is brought into the air of the shelter.',
            'В катастрофу на людях, их снаряжении, телах и броне оседает внешнее загрязнение. Не смытое, оно заносится в воздух убежища.'),
        block(P + 'decontamination_chamber', 'Step in: the chamber washes you in a few seconds.', 'Войдите: камера смоет загрязнение за несколько секунд.'),
        recipe(P + 'decontamination_chamber'),
        recipe(P + 'decontamination_solution', 'Right-click the chamber with it, or use hoppers.', 'ПКМ по камере или подача воронкой.'),
        note('Armor and bodies are too large to step in: they are washed standing right in front of the chamber.', 'Броня и тела в камеру не помещаются: их моет, когда они стоят вплотную перед ней.')
    ]),
    entry('radiation_purge', P + 'radiation_purge_station', 3, -1, ['decontamination'], 'Radiation Purge', 'Радиационная очистка', [
        block(P + 'radiation_purge_station', 'Stand on it to lose the dose slowly.', 'Встаньте на неё — доза будет медленно уходить.'),
        recipe(P + 'radiation_purge_station'),
        text('The station works only in a sealed room with clean air and uses 80 FE a tick. It is a late machine: titanium, processors and power cells.',
            'Станция работает только в герметичном помещении с чистым воздухом и тратит 80 FE за тик. Это поздняя машина: титан, процессоры и энергоячейки.')
    ]),
    entry('backup_battery', P + 'backup_battery', 1, 1, ['filter_cartridges'], 'Backup Battery', 'Резервный аккумулятор', [
        block(P + 'backup_battery', 'It feeds only life support, and only when needed.', 'Питает только жизнеобеспечение и только при нехватке.'),
        recipe(P + 'backup_battery'),
        text('Life support is the air filtration unit and the decontamination chamber. The cable feeds them first, and when that is not enough the backup steps in.',
            'Жизнеобеспечение — установка фильтрации и дезактивационная камера. Кабель питает их первыми, а при нехватке включается резерв.')
    ]),
    entry('shelter_panel', P + 'shelter_control_panel', 3, 1, ['backup_battery'], 'Shelter Control Panel', 'Панель контроля убежища', [
        block(P + 'shelter_control_panel', 'It shows the rooms and the reserve, and finds a leak.', 'Показывает помещения и резерв, находит утечку.'),
        recipe(P + 'shelter_control_panel'),
        text('The panel gives a redstone signal by the danger: 0 all is well … 15 a leak. When a leak or a lack of energy lasts 10 seconds, the owner and their faction are warned; so too about cartridges and the reserve.\n\nThe HUD shows a "Shelter" line and the contamination on you.',
            'Панель выдаёт сигнал красного камня по опасности: 0 порядок … 15 утечка. Если утечка или нехватка энергии длится 10 секунд, владелец и его фракция получают предупреждение; так же — о картриджах и резерве.\n\nВ HUD видны строка «Убежище» и загрязнение на вас.')
    ])
]);

// ================================================================ garrison (1.7.0)

category('garrison', P + 'body_workshop_controller', 'Garrison', 'Гарнизон', [
    entry('multiblocks', P + 'energy_port', 0, 0, [], 'Multiblocks', 'Мультиблоки', [
        text('A multiblock is a machine built of many blocks around a controller. Build the frame by its plan: the controller checks it itself whenever a block inside it changes. Until the frame is whole, the work stands still and loses nothing.\n\nRight-click the controller with the repair wrench or this Codex: a hologram shows the missing blocks in place, wrong ones in a red frame. Click again to hide it.',
            'Мультиблок — машина из многих блоков вокруг контроллера. Постройте конструкцию по схеме: контроллер сам проверяет её, когда меняется любой блок внутри. Пока конструкция неполная, работа стоит и ничего не теряет.\n\nПКМ по контроллеру ремонтным ключом или этим Кодексом: голограмма покажет недостающие блоки на их местах, неверные — в красной рамке. Повторный щелчок её скрывает.'),
        text('The controller window holds the item the assembly starts from, the materials and the result. An assembly goes in stages (frame, actuators, electronics, plating, calibration): the materials of a stage are taken when it begins, its time runs while there is energy.\n\nThe controller itself takes no energy: it comes through an energy port. A cargo port lets hoppers and pipes bring materials in and take the result out.',
            'Окно контроллера: ячейка исходного предмета, материалы и результат. Сборка идёт по этапам (каркас, приводы, электроника, обшивка, калибровка): материалы этапа забираются в его начале, время идёт, пока есть энергия.\n\nСам контроллер энергию не берёт: она приходит через энергопорт. Грузовой порт позволяет воронкам и трубам подавать материалы и забирать готовое.'),
        recipe(P + 'energy_port', 'The energy port: FE from cables of this mod and others.', 'Энергопорт: FE от кабелей этого мода и других.'),
        recipe(P + 'cargo_port', 'The cargo port: items in and out.', 'Грузовой порт: предметы внутрь и наружу.'),
        recipe(P + 'assembly_plate', 'Assembly plates: the floor of every workshop.', 'Сборочные плиты: пол любого цеха.'),
        recipe(P + 'assembly_frame', 'Assembly frames: the walls and roof of the body workshop.', 'Сборочные рамы: стены и крыша цеха тел.'),
        recipe(P + 'heavy_frame', 'Heavy frames: the walls of the heavy dock.', 'Тяжёлые рамы: стены тяжёлого дока.'),
        recipe(P + 'crane_beam', 'Crane beams: the roof of the heavy dock.', 'Крановые балки: крыша тяжёлого дока.'),
        text('Manipulators are robot arms with a telescopic forearm. While the assembly goes, each reaches the machine with its tool: the welder runs its torch over it in sparks, the gripper brings the parts of the current stage and sets them in place, the screwdriver drives screws into it. Any kind fits any manipulator place of a plan; mix them as you like.',
            'Манипуляторы — руки-роботы с телескопическим предплечьем. Пока идёт сборка, каждый дотягивается до машины своим инструментом: сварочный водит горелкой по корпусу в искрах, захват подносит детали текущего этапа и ставит их на место, шуруповёрт закручивает винты. Любой вид подходит на любое место манипулятора в схеме — сочетайте как хотите.'),
        recipe(P + 'welding_manipulator', 'The welding manipulator.', 'Сварочный манипулятор.'),
        recipe(P + 'gripper_manipulator', 'The gripper manipulator: three fingers.', 'Манипулятор-захват: три пальца.'),
        recipe(P + 'screwdriver_manipulator', 'The screwdriver manipulator.', 'Манипулятор-шуруповёрт.')
    ]),
    entry('body_workshop', P + 'body_workshop_controller', 2, -1, ['multiblocks'], 'Body Workshop', 'Сборочный цех тел', [
        text('The body workshop is 3×3 and 4 high. A body grows in its middle part by part as the stages go.\n\nSynthetic bodies (advanced, high-tech, premium) are assembled only here, each from the body before it. Robot bodies can be made here cheaper than at the assembly station. Upgrades of the old body go over to the new one.',
            'Сборочный цех тел — 3×3 и 4 в высоту. Тело растёт в его середине деталь за деталью по ходу этапов.\n\nСинтетические тела (продвинутое, высокотехнологичное, премиальное) собираются только здесь, каждое из предыдущего. Тела-роботы здесь дешевле, чем на сборочной станции. Улучшения старого тела переходят на новое.'),
        multiblock(P + 'body_workshop', 'Plates, frames, two manipulators; the controller in front, both ports at the back.', 'Плиты, рамы, два манипулятора; контроллер спереди, оба порта сзади.'),
        recipe(P + 'body_workshop_controller', 'The controller: at the electronics fabricator.', 'Контроллер: в цехе электроники.'),
        recipe(P + 'workshop_basic_robot_body'),
        recipe(P + 'workshop_improved_robot_body'),
        recipe(P + 'workshop_advanced_synthetic_body'),
        recipe(P + 'workshop_hightech_synthetic_body'),
        recipe(P + 'workshop_premium_synthetic_body')
    ]),
    entry('heavy_dock', P + 'heavy_dock_controller', 2, 1, ['multiblocks'], 'Heavy Assembly Dock', 'Тяжёлый сборочный док', [
        text('The heavy dock is 7×7 and 7 high, with a gate 5×5 in front. Power armor of all three kinds is assembled here from a power frame, heavy actuators, a processor, power cells and a hull of its kind. A finished armor does not go into the window: it rolls out through the gate by itself and stands in front of the dock, ready to climb in. So does all else the dock builds: the guard mech rolls out charged and ready, a turret in a crate (right-click the crate to take the turret).\n\nThe armor workstation makes the power frame and the hulls; the assembly station makes heavy actuators.',
            'Тяжёлый сборочный док — 7×7 и 7 в высоту, спереди ворота 5×5. Здесь собирается силовая броня всех трёх видов: силовой каркас, тяжёлые приводы, процессор, энергоячейки и корпус своего вида. Готовая броня не попадает в окно: она сама выезжает через ворота и встаёт перед доком — можно садиться. Так же выходит всё, что собирает док: мех охраны выезжает заряженным и готовым к приказам, турель — в ящике (ПКМ по ящику — взять турель).\n\nСиловой каркас и корпуса делает станция брони, тяжёлые приводы — сборочная станция.'),
        multiblock(P + 'heavy_dock', 'Heavy frames, crane beams on top, four manipulators; the controller left of the gate.', 'Тяжёлые рамы, сверху балки, четыре манипулятора; контроллер слева от ворот.'),
        recipe(P + 'heavy_dock_controller', 'The controller: at the armor workstation.', 'Контроллер: на станции брони.'),
        recipe(P + 'heavy_actuator'),
        recipe(P + 'power_frame'),
        recipe(P + 'combat_armor_hull'),
        recipe(P + 'mobile_armor_hull'),
        recipe(P + 'worker_armor_hull'),
        recipe(P + 'dock_power_armor'),
        recipe(P + 'dock_mobile_power_armor'),
        recipe(P + 'dock_worker_power_armor'),
        note('With multiblocks turned off in the server settings, the old station recipes of synthetic bodies and power armor come back.', 'Если мультиблоки выключены в настройках сервера, возвращаются старые рецепты синтетических тел и силовой брони на станциях.')
    ]),
    entry('ai_core', P + 'ai_core', 4, 0, ['body_workshop', 'heavy_dock'], 'AI Core', 'Ядро ИИ', [
        text('The AI core is the mind of every machine of yours: an android, a turret, the mech. One core, one machine. It does not stack, and it serves the first player who carries it: the one who made or restored it, and their faction at that moment.',
            'Ядро ИИ — разум любой вашей машины: андроида, турели, меха. Одно ядро — одна машина. Ядра не складываются в стопку; ядро служит первому игроку, который его взял (тому, кто его изготовил или восстановил), и его фракции на тот момент.'),
        recipe(P + 'neural_matrix', 'The neural matrix, at the electronics fabricator: processors, silver, quartz, an echo shard and uranium.', 'Нейроматрица — в цехе электроники: процессоры, серебро, кварц, осколок эха и уран.'),
        recipe(P + 'ai_core', 'The core itself, at the assembly station.', 'Само ядро — на сборочной станции.'),
        text('The cheaper way is riskier: the wrecks of the patrol robots and of the mech in the ruins sometimes give a damaged AI core when taken apart with the wrench (the mech always). The electronics fabricator restores it, and the restored core serves whoever takes it.',
            'Дешевле, но опаснее: остовы патрульных роботов и меха в руинах при разборке ключом иногда дают повреждённое ядро ИИ (мех — всегда). Цех электроники восстанавливает его, и восстановленное ядро служит тому, кто его взял.'),
        recipe(P + 'ai_core_restored', 'Restoring a damaged core.', 'Восстановление повреждённого ядра.'),
        recipe(P + 'combat_module', 'The combat module: guarding, patrols, fighting.', 'Боевой модуль: охрана, патруль, бой.'),
        recipe(P + 'work_module', 'The work module: mining, cutting wood, farming.', 'Рабочий модуль: шахта, лес, ферма.')
    ]),
    entry('machine_integrity', P + 'repair_wrench', 6, -1, ['ai_core'], 'Machines: Integrity and Wrecks', 'Машины: целостность и остов', [
        text('Every machine has two bars, like power armor. Structural integrity takes any damage and comes back by itself after a pause; critical integrity is lost to explosions and fire, and to any damage once structural is gone.\n\nNo structural integrity: the machine shuts down: the mech and the small robot sink onto their knees, an android kneels, a turret lets its head hang. No critical: it becomes a wreck, dark with soot and rust, slumped in a heap.',
            'У каждой машины две шкалы, как у силовой брони. Структурная принимает любой урон и сама восстанавливается после паузы; критическую отнимают взрывы и огонь, а когда структурной не осталось — любой урон.\n\nСтруктурная на нуле — машина отключается: мех и малый робот опускаются на колени, андроид встаёт на колени, у турели свешивается голова. Критическая на нуле — машина становится остовом: темнеет, покрывается копотью и ржавчиной и оседает грудой.'),
        text('The repair wrench mends structural integrity with iron and starts a shut-down machine again. With Shift it packs a machine into its item: only the owner, or a leader or officer of the owner\'s faction. A service post mends structural integrity too, with iron or armor plates from its chest. Critical integrity and wear are mended only at the maintenance station: plates, iron and actuators.\n\nArmor plating installed on a turret or the mech keeps a share of the damage off: copper 10 %, iron 20 %, titanium 30 %.',
            'Ремонтный ключ чинит структурную целостность железом и запускает отключённую машину снова. С Shift ключ упаковывает машину в предмет — только владелец или лидер и офицер его фракции. Пост обслуживания тоже чинит структурную — железом или бронепластинами из своего сундука. Критическую целостность и износ чинит только станция обслуживания: бронепластины, железо и приводы.\n\nОбшивка брони на турели или мехе снимает часть урона: медная 10 %, железная 20 %, титановая 30 %.'),
        text('Anyone can take a wreck apart with the wrench and Shift: parts, its upgrades and a damaged AI core. Machines cannot be stolen: a stranger can only destroy one.\n\nAcid rain and dust wear machines outside; an electromagnetic storm disturbs them outside a shelter unless an EMI screen is installed.',
            'Остов разбирает ключом с Shift кто угодно: детали, улучшения и повреждённое ядро ИИ. Украсть машину нельзя: чужой может её только уничтожить.\n\nКислотный дождь и пыль изнашивают машины снаружи; ЭМИ-буря сбивает их вне убежища, если не стоит ЭМИ-экран.'),
        note('Limits: per player 6 androids, 10 turrets, 8 small robots; per faction 12, 20 and 16. Mechs have no limit of their own beyond the server-wide machine limit (200). All of these are server settings.', 'Лимиты: на игрока 6 андроидов, 10 турелей, 8 малых роботов; на фракцию 12, 20 и 16. Мехов можно строить сколько угодно в пределах общего лимита машин на сервере (200). Всё это настройки сервера.')
    ]),
    entry('target_rules', 'minecraft:target', 6, 1, ['ai_core'], 'Rules of Targets', 'Правила цели', [
        text('Machines decide whom to attack by the rules of the factions.\n\nNever: you, your faction, your allies, players in creative mode, peaceful creatures.\nAlways: monsters, mutants and the machines of the ruins.\nNeutral creatures and other players: only if they attacked the machine, its owner or a member of its faction nearby.',
            'Машины выбирают цель по правилам фракций.\n\nНикогда: вы, ваша фракция, союзники, игроки в творческом режиме, мирные существа.\nВсегда: монстры, мутанты и машины руин.\nНейтральные существа и чужие игроки — только если напали на машину, её владельца или участника фракции рядом.'),
        text('In an active war, machines fight the players and machines of the enemy faction, but not on the enemy\'s land while none of them is online: the protection of territories holds for machines too.\n\nThe intruder mode (a switch on the console, off by default; the server may forbid it) attacks any outsider on your faction\'s land, in peace too, while the machine stands on that land.',
            'Во время активной войны машины бьют игроков и машины враждебной фракции, но не на их земле, пока никого из них нет в сети: защита территорий действует и для машин.\n\nРежим «нарушители» (переключатель на пульте, по умолчанию выключен; сервер может его запретить) — бить любого чужого на земле своей фракции, в том числе в мирное время, пока машина стоит на этой земле.')
    ]),
    entry('console', P + 'console', 8, 0, ['machine_integrity', 'target_rules'], 'Command Console', 'Пульт управления', [
        text('The command console is the post of your machines. It runs on energy from a cable. A machine set up within 32 blocks of your console answers to it by itself; others are linked with the tactical tablet. One console commands up to 64 machines within 256 blocks, in its own dimension.\n\nMachines far from players stand still, as everything does: the console shows them as they were last heard.',
            'Пульт управления — штаб ваших машин. Он работает от энергии по кабелю. Машина, поставленная в 32 блоках от вашего пульта, подчиняется ему сама; остальных привязывают тактическим планшетом. Один пульт командует 64 машинами в 256 блоках, в своём измерении.\n\nМашины вдали от игроков замирают, как и всё остальное: пульт показывает их такими, какими они были на последней связи.'),
        recipe(P + 'console', 'At the electronics fabricator.', 'В цехе электроники.'),
        text('The console\'s window is built round a map. On the left, the machines as cards (charge, rounds, state); a click chooses one, Shift adds, a double click opens its window: model, gear, upgrades, name, group, journal. On top, the groups (keys 1–8, 0 for all).\n\nOn the map: a left frame chooses machines; right click — «Guard here», on a post — «To the post»; Shift+right — route points for «Patrol»; right drag — the area for «Work» (a chest is looked for in the area and round it). The order buttons below show what the chosen machines can do: a turret takes no orders, only work androids work. An area patrol needs no points: the machines spread round their middle, each in its own sector.',
            'Окно пульта построено вокруг карты. Слева — машины карточками (заряд, патроны, состояние); щелчок выбирает машину, Shift добавляет, двойной щелчок открывает её окно: модель, снаряжение, улучшения, имя, группа, журнал. Сверху — группы (клавиши 1–8, 0 — все).\n\nНа карте: рамка ЛКМ выбирает машины; ПКМ — «Охранять здесь», по посту — «К посту»; Shift+ПКМ — точки маршрута для «Патруля»; протянуть ПКМ — область для «Работы» (сундук ищется в области и рядом). Кнопки приказов внизу показывают, что выбранные машины могут выполнить: турель приказов не берёт, работают только рабочие андроиды. Обход области точек не требует: машины расходятся вокруг своей середины, каждая по своему сектору.'),
        text('Whom to shoot, for each group and for the machines without one: monsters and mutants, enemies at war, outsiders on the faction\'s land (the intruder mode; the server may forbid it), hitting back. Your own, allies and peaceful creatures are never shot. Forecast shelter: before a catastrophe a weather station near foresees, every machine takes cover.\n\nThe alarms are on the right, each with what to do; a click shows the place on the map. You and your faction hear of each alarm when it starts and when it ends. The tactical tablet still gives orders with points in the world.',
            'Цели — для каждой группы и для машин без группы: монстры и мутанты, враги по войне, чужие на земле фракции (режим «нарушители», сервер может запретить), ответ на удар. Своих, союзников и мирных существ машины не трогают никогда. Укрытие по прогнозу: перед катастрофой, которую предскажет метеостанция рядом, все машины укрываются.\n\nТревоги — справа, у каждой написано, что делать; щелчок показывает место на карте. О тревогах вам и фракции сообщают в начале и в конце. Приказы с точками в мире по-прежнему даёт тактический планшет.'),
        note('Redstone: the console gives a signal by the worst alarm (intruder 15, fight 12, lost 9, shut down 6, no supply 3); a comparator reads the share of the machines in working order.',
            'Красный камень: пульт даёт сигнал по самой серьёзной тревоге (нарушитель 15, бой 12, потеряна 9, отключена 6, нет снабжения 3); компаратор показывает долю машин в строю.'),
        text('How machines walk (1.8): they find their way round walls, water and pits, up steps and slopes, and never take a drop deeper than 3 blocks; the mech, three blocks wide, gets only through openings that wide. Androids open wooden doors and close them behind them; the airlock doors of a shelter they never open. A machine that does not get on steps back and round, jumps, looks for another way and (the mech, an android with a jetpack) flies over; when nothing helps, the console gets the alarm «Machine stuck» with where it stands.',
            'Как ходят машины (1.8): они находят путь в обход стен, воды и ям, по ступеням и склонам и не прыгают с высоты больше 3 блоков; мех шириной в три блока проходит только в такие же проёмы. Андроиды открывают деревянные двери и закрывают их за собой; шлюзовые двери убежища — никогда. Машина, которая не может пройти, отступает на шаг и обходит, прыгает, ищет другой путь, а мех (и андроид с джетпаком) перелетает; если ничего не помогло, на пульт приходит тревога «Машина застряла» с её координатами.'),
        text('How combat machines fight (1.8): first whoever hits you, your faction or your work machines, then whoever hits the machine, then the most dangerous enemy near (brutes, mechs, shooters). Below 30 % of its integrity a machine falls back to a service post or behind its own, firing, and comes back repaired to 80 %. In a fight it calls the machines of its group to the same target (the switch «Focus fire» of the console). It never fires through one of its own: it steps aside first. It does not chase past the area of its order and comes back to its point. It runs from a hissing creeper, from where an enemy rocket comes down and out of a toxic puddle.',
            'Как воюют боевые машины (1.8): сначала тот, кто бьёт вас, вашу фракцию или рабочие машины, потом тот, кто бьёт саму машину, потом самый опасный враг рядом (громила, мех, стрелок). Ниже 30 % целостности машина отходит к посту обслуживания или за спины своих, отстреливаясь, и возвращается, когда её починят до 80 %. В бою она зовёт машины своей группы на ту же цель (переключатель «Общий огонь» на пульте). Через своих она не стреляет никогда: сначала шагает в сторону. Дальше области своего приказа цель не преследует и возвращается на точку. От шипящего крипера, от места, куда падает вражеская ракета, и из токсичной лужи она уходит.')
    ]),
    entry('tactical_tablet', P + 'tactical_tablet', 10, 0, ['console'], 'Tactical Tablet', 'Тактический планшет', [
        text('The console\'s orders in the field, within 256 blocks of the console. Right-click a console to link the tablet; right-click a machine to put it under that console.\n\nRight-click in the air opens the tablet: the console\'s machines, then whom the order is for (a machine from the list, a group or All), then the order. Hover over an order to read what it does.',
            'Приказы пульта в поле, в 256 блоках от пульта. ПКМ по пульту привязывает планшет; ПКМ по машине передаёт её этому пульту.\n\nПКМ в воздух открывает планшет: машины пульта, затем кому приказ (машина из списка, группа или «Все»), затем сам приказ. Наведите на приказ — подсказка скажет, что он делает.'),
        text('Orders with points close the screen; mark them in the world with right-clicks, and the order goes out by itself:\n• Guard: the block to guard.\n• Patrol: the route points one by one (two to 16), then right-click the air to send.\n• Work (dig, chop, farm, ore): since 1.8 at once, with no points: androids find their work and storage themselves. When the server turns that off (findWorkItself): two opposite corners of the area, then the chest.\nWhile you mark, the HUD says the next step; right-click the air cancels. The points of the last orders stay drawn while the tablet is in hand.\n\nA work area is at most 16 blocks each side and 64 deep for a miner, 32 for a lumberjack and a farmer.',
            'Приказы с точками закрывают экран: отметьте точки в мире ПКМ, и приказ уйдёт сам:\n• Охрана — блок, который охранять.\n• Патруль — точки маршрута по очереди (от двух до 16), затем ПКМ в воздух — отправить.\n• Работа (копать, рубить, ферма, руда) — с 1.8 сразу, без точек: андроиды сами находят работу и хранилище. Если на сервере это выключено (findWorkItself), — два противоположных угла области, затем сундук.\nПока вы отмечаете, HUD подсказывает следующий шаг; ПКМ в воздух — отмена. Точки последних приказов видны, пока планшет в руке.\n\nРабочая область — не больше 16 блоков в сторону и 64 в глубину для шахтёра, 32 для лесоруба и фермера.'),
        text('If an order seems not to work: the console must have energy, and the machine must be within the console\'s range; the tablet\'s list marks a machine out of reach with ⚠, and the order waits for it. A mech also needs charge: it charges at a service post.',
            'Если приказ будто не работает: у пульта должна быть энергия, а машина — в радиусе пульта; в списке планшета машина вне связи отмечена ⚠, и приказ ждёт её. Меху ещё нужен заряд: он заряжается у поста обслуживания.'),
        recipe(P + 'tactical_tablet', 'At the electronics fabricator.', 'В цехе электроники.'),
        text('With the tablet in hand, the machines of its console within 64 blocks are outlined, through walls too. Right-click a machine to choose it, Shift + right-click to add or remove one; the chosen ones are amber.\n\nHold Y (Controls: «Tablet: order menu») for the round menu of orders: point at one and let the key go. The wheel switches the group. Orders the chosen machines cannot carry out are grey with the reason. Over a machine that got the order a mark shows for two seconds; a cross means it could not, and the tablet\'s panel says why. The routes, work areas, guard points and patrol sectors of the chosen machines are drawn in the world, and marks at the top of the screen show where they are.',
            'С планшетом в руке машины его пульта в 64 блоках обведены контуром, видным и сквозь стены. ПКМ по машине — выбрать её, Shift+ПКМ — добавить или убрать; выбранные — янтарные.\n\nУдерживайте Y (Управление: «Планшет: меню приказов») — круговое меню приказов: наведите и отпустите клавишу. Колесо переключает группу. Приказы, которые выбранные машины не выполнят, серые с причиной. Над машиной, получившей приказ, на две секунды появляется отметка; крестик — не смогла, причина — в панели планшета. Маршруты, рабочие области, точки охраны и секторы обхода выбранных машин видны в мире, а метки вверху экрана показывают, где они.'),
    ]),
    entry('androids', P + 'basic_robot_body', 8, -2, ['ai_core', 'body_workshop'], 'Androids', 'Андроиды', [
        text('An android is an artificial body run by an AI core instead of a mind. It is a machine of the core\'s owner: it obeys the console and the tactical tablet, keeps the rules of targets and counts toward the limits of machines.\n\nNobody can move into a body that has an AI core: the capsule does not list it.',
            'Андроид — искусственное тело, которым управляет ядро ИИ, а не сознание. Это машина владельца ядра: она подчиняется пульту и тактическому планшету, соблюдает правила цели и входит в лимиты машин.\n\nВ тело с ядром ИИ перенестись нельзя: капсула его не показывает.'),
        text('Assembly, in the body workshop: a packed body of any class, an AI core and a module: the combat module or the work module. The body keeps its upgrades, charge and wear.\n\nThe reverse recipe takes the core out: the body, the core and the module come back whole.',
            'Сборка — в сборочном цехе тел: упакованное тело любого класса, ядро ИИ и модуль: боевой или рабочий. Тело сохраняет улучшения, заряд и износ.\n\nОбратный рецепт вынимает ядро: тело, ядро и модуль возвращаются целыми.'),
        recipe(P + 'workshop_android_basic_robot_body'),
        recipe(P + 'workshop_android_core_out_basic_robot_body'),
        text('Integrity: the structural bar is the body\'s own integrity; the critical bar is half of it. The repair wrench mends the structural bar with iron. At the maintenance station a packed android takes the body\'s materials (iron or synthetic fiber, actuators or circuit boards) and armor plates for the critical bar.',
            'Целостность: структурная шкала — это целостность самого тела, критическая — её половина. Ремонтный ключ чинит структурную железом. На станции обслуживания упакованный андроид принимает материалы тела (железо или синтетическое волокно, приводы или платы) и бронепластины для критической шкалы.')
    ]),
    entry('combat_android', P + 'combat_module', 10, -2, ['androids', 'target_rules'], 'Combat Android', 'Боевой андроид', [
        entity(P + 'android_basic_robot_body', 'A combat android: the visor and the core antenna glow in the colour of its faction.',
            'Боевой андроид: визор и антенна ядра светятся цветом его фракции.'),
        text('Right-click the android to open its gear: 36 slots (the first is the hand), armor and the off hand. Sneak + right-click packs it up; its gear falls out where it stood.\n\nIt fights with what it holds: a sword, an axe, a trident; a bow or a crossbow with arrows from its gear. A shield in the off hand blocks. Armor works as on a player. It never uses the guns of power armor.',
            'ПКМ по андроиду открывает снаряжение: 36 ячеек (первая — в руке), броня и вторая рука. Shift + ПКМ упаковывает его; снаряжение выпадает на месте.\n\nОн сражается тем, что держит: мечом, топором, трезубцем; луком или арбалетом со стрелами из своего снаряжения. Щит во второй руке блокирует удары. Броня работает как у игрока. Оружие силовой брони андроид не использует никогда.'),
        text('The gadgets of the body work: the jetpack lifts it over obstacles, plates and sealing protect it.\n\nThe better the body, the better the fighter: from the basic robot to the premium synthetic body the android is faster, reacts sooner, shoots more accurately and sees farther (16 to 32 blocks).',
            'Улучшения тела работают: реактивный ранец переносит его через препятствия, пластины и герметизация защищают.\n\nЧем лучше тело, тем лучше боец: от базового робота до премиального синтетического тела андроид быстрее, раньше реагирует, точнее стреляет и дальше видит (от 16 до 32 блоков).'),
        text('Orders from the console: guard a point, patrol a route, sweep an area, escort you, hold its place, go to the post, take cover.\n\nCharge: when it runs low, the android walks to the nearest charging pad (within 256 blocks) or service post, whichever is nearer, and waits there. With no charge left it stops in emergency mode, its visor blinks red and the console raises the alarm "no supply".',
            'Приказы с пульта: охранять точку, патрулировать маршрут, обходить область, сопровождать вас, держать позицию, к посту, укрыться.\n\nЗаряд: когда он садится, андроид идёт к ближайшей зарядной платформе (в 256 блоках) или к посту обслуживания — что ближе — и ждёт там. Без заряда он замирает в аварийном режиме, визор мигает красным, а пульт поднимает тревогу «нет снабжения».'),
        text('Since 1.8, with a shield it raises it against blows and arrows and lowers it to strike; against an axe (it breaks shields) it keeps off until its blow is ready; without a shield it steps aside. It comes in from the side, not head-on, strikes falling from a jump for a critical, as a player does, and steps back after the blow. With a bow or a crossbow it keeps 8–14 blocks away, steps back from an enemy that comes close, aims ahead of a running target and, badly hurt or reloading against a shooter, fires from behind cover. Better bodies react faster and aim better.',
            'С 1.8 со щитом он поднимает его против ударов и стрел и опускает для своего удара; против топора (он ломает щиты) держит дистанцию, пока его удар не готов; без щита уклоняется шагом в сторону. Подходит сбоку, а не в лоб, бьёт в прыжке на падении — критический удар, как у игрока, — и отскакивает назад после удара. С луком или арбалетом держится в 8–14 блоках, отходит от врага, который подошёл близко, стреляет с упреждением по бегущей цели, а раненый или при перезарядке против стрелка — из-за укрытия. Лучшие тела реагируют быстрее и целятся точнее.')
    ]),
    entry('work_android', P + 'work_module', 10, -4, ['androids', 'tactical_tablet'], 'Work Android', 'Рабочий андроид', [
        text('A work android is an android with the work module: it mines, fells trees or farms. The work is chosen at the console and changes without taking the android apart.\n\nChoose the work at the console or on the tactical tablet (dig, chop, farm, ore) and give the order Work: since 1.8 the android finds its work and storage itself (see below). When the server turns that off, the order waits for right-clicks on two corners of the area and the chest it hands in at. It works as fast as you would with the same tool, times the work speed of its body class.',
            'Рабочий андроид — андроид с рабочим модулем: он копает, рубит лес или ведёт ферму. Работа выбирается на пульте и меняется без пересборки.\n\nВыберите работу на пульте или тактическом планшете (копать, рубить, ферма, руда) и дайте приказ «Работа»: с 1.8 андроид сам находит работу и хранилище (ниже). Если на сервере это выключено, приказ ждёт ПКМ по двум углам области и по сундуку сдачи. Он работает так же быстро, как вы с тем же инструментом, с поправкой на класс тела.'),
        recipe(P + 'workshop_android_work_basic_robot_body'),
        text('When a work route is blocked, the android clears obstacles and uses carried cobblestone or other stable blocks for steps and bridges. Fallen into a cave or a pit with sheer walls, it builds a pillar under itself to climb out. A miner does not break the block it stands on over a deep drop: it steps aside first. It respects protected blocks and the console’s off-limits zones. Supply fillers at the hand-in container.',
            'Если путь к работе перекрыт, андроид расчищает проход и строит ступени или мостики из булыжника и других прочных блоков в своём инвентаре. Провалившись в пещеру или яму с отвесными стенами, он строит под собой столб и выбирается наверх. Шахтёр не ломает блок под ногами, если под ним глубокий обрыв: сначала отходит в сторону. Он соблюдает защиту блоков и зоны «не трогать» на пульте. Материалы для опор можно положить в сундук сдачи.'),
        text('What it gets goes into its gear. When the gear is full, or the work is done, it carries it to the chest and keeps a few seeds, saplings or plugging blocks. Low on charge it goes to a charging pad and then goes on.\n\nIt never breaks containers, the machines of the mod, capsules, shelter doors and hatches, the faction core, nor anything on land its owner may not use. Attacked, it runs to its chest and the console hears of the fight. It does not fight.',
            'Добыча идёт в снаряжение. Когда оно полно или работа закончена, андроид относит всё в сундук и оставляет себе немного семян, саженцев или блоков для заделки. При низком заряде идёт к зарядной платформе, потом продолжает.\n\nОн никогда не ломает контейнеры, машины мода, капсулы, двери и люки убежища, ядро фракции и ничего на земле, где его владельцу нельзя. Если на него напали, он бежит к сундуку, а пульт узнаёт о бое. Сам он не дерётся.'),
        text('Miner: up to 16 by 16 blocks and 64 deep. It takes the area layer by layer from the top and leaves a spiral stair along the wall to climb out. It needs a pickaxe in hand; when it breaks, the android takes a new one from the chest or reports "no tool". Since 1.9 the tools of work androids wear three times slower than yours. The stair is one block a layer along the wall, each a step lower: these blocks stay on purpose. A step of sand or gravel, or one missing over a cave, it makes of cobblestone or other stone from its gear. With a shovel in its gear too it digs dirt, sand and gravel with the shovel and stone with the pickaxe (a shovel it takes from the chest as well). Water and lava are plugged with cobblestone or other stone from its gear: first where they would come in through the wall or over the edge (their spring, when it can get to it), then the springs in the area, which it digs out again later; running water dries up by itself. Without stone it fetches some from the chest.\n\nThe work "miner: ores only" mines the whole area too, but keeps only ores and the valuable blocks of the config, and a few stones to plug water and lava with: the rest of the stone stays behind as nothing.',
            'Шахтёр: область до 16 на 16 блоков и до 64 в глубину. Снимает её слой за слоем сверху и оставляет вдоль стены винтовую лестницу, чтобы выбраться. Нужна кирка в руке; сломалась — берёт новую из сундука или сообщает «нет инструмента». С 1.9 инструменты рабочих андроидов изнашиваются втрое медленнее ваших. Лестница — по блоку на слой вдоль стены, каждый ступенькой ниже: эти блоки остаются нарочно. Ступень из песка или гравия, или пропавшую над пещерой, он выкладывает булыжником или другим камнем из снаряжения. Если в снаряжении есть ещё и лопата, землю, песок и гравий копает ею, а камень — киркой (лопату тоже берёт из сундука). Воду и лаву заделывает булыжником или другим камнем из снаряжения: сначала там, где они пошли бы через стену или через край (сам источник, если может до него дойти), потом источники внутри области — их потом выкапывает. Текущая вода уходит сама. Нет камня — сходит за ним к сундуку.\n\nРабота «шахтёр: только руда» тоже снимает всю область, но оставляет себе только руду и ценные блоки из конфига и немного камня для заделки воды и лавы: остальной камень пропадает.'),
        text('Lumberjack: up to 32 by 32 blocks. It fells whole trees from the bottom, branches and big 2 by 2 trees too, and cuts their leaves. A log counts as a tree only with natural leaves near it, so it leaves your buildings alone. It picks up logs, saplings, apples and sticks and plants a sapling where the tree stood. An axe in hand makes it faster; without one it fells by hand.',
            'Лесоруб: область до 32 на 32 блока. Рубит деревья целиком снизу вверх, с ветками и большими деревьями 2 на 2, и срезает их листву. Дерево — это бревно с естественной листвой рядом, поэтому постройки он не трогает. Собирает брёвна, саженцы, яблоки и палки и сажает саженец на место дерева. С топором в руке рубит быстрее, без него — рукой.'),
        text('Farmer: up to 32 by 32 blocks. It harvests only what is ripe: wheat, carrots, potatoes, beetroots, nether wart, cocoa, sweet berries, melons and pumpkins (the stem stays), sugar cane and bamboo (the lowest block stays). It replants from what it gathered and sows empty farmland. It does not till new land nor touch animals, and never tramples the fields.',
            'Фермер: область до 32 на 32 блока. Собирает только созревшее: пшеницу, морковь, картофель, свёклу, незерский нарост, какао, сладкие ягоды, арбузы и тыквы (стебель остаётся), сахарный тростник и бамбук (нижний блок остаётся). Пересаживает из собранного и засевает пустые грядки. Новую землю не вспахивает, животных не трогает, грядки не вытаптывает.'),
        text('Its reports at the console: the work is done or there is nothing to do (in the log only), no tool, the chest is full or out of reach, no charge, attacked.',
            'Сообщения на пульте: работа закончена или нечего делать (только в журнале), нет инструмента, сундук полон или недоступен, нет заряда, атакован.'),
        text('Since 1.8 a work android needs no area: give the order «Work» with no area marked, and it finds its work itself. A miner digs its own quarry off the base (out of your faction’s land and at least 48 blocks from its core, shelters and storages, on dry ground, in no ruin): a 16 by 16 quarry by default, dug layer by layer down to Y -54 with a spiral stair along its wall. Leave at least one block between quarries. It plugs water and lava only with blocks that never fall (cobblestone, deepslate). Every fourth layer it sets a torch on the stair if it has any; after a restart it goes on from the layer it got to; a quarry dug out, it finds a new place. A lumberjack fells natural trees round the storage and plants saplings where they stood (an axe and saplings it takes from the storage), a farmer works the fields of your faction round it. On the console map you see the mine, the forest and the fields; Ctrl + right drag marks a zone «do not touch» (Ctrl + right click takes it away); the radius of the search is set beside the kind of work. An area marked with the tablet or the map always comes first.',
            'С 1.8 рабочему андроиду не нужна область: дайте приказ «Работа» без отмеченной области, и он сам найдёт работу. Шахтёр копает свой карьер вне базы (вне земли вашей фракции и не ближе 48 блоков к её ядру, убежищам и хранилищам, на сухой земле, не в руинах): карьер по умолчанию 16 на 16 блоков, слой за слоем до Y -54, с винтовой лестницей вдоль стены. Между карьерами остаётся хотя бы один блок. Воду и лаву заделывает только блоками, которые не падают (булыжник, глубинный сланец). Каждые четыре слоя ставит на лестницу факел, если они есть; после перезапуска продолжает с того слоя, где остановился; выкопав карьер, ищет новое место. Лесоруб рубит естественные деревья вокруг хранилища и сажает на их место саженцы (топор и саженцы берёт из хранилища), фермер работает на полях вашей фракции вокруг него. На карте пульта видно шахту, лес и поля; Ctrl + протянуть ПКМ — зона «не трогать» (Ctrl + ПКМ по ней убирает); радиус поиска — рядом с видом работы. Область, отмеченная планшетом или на карте, всегда главнее.')
    ]),
    entry('storage', P + 'storage_controller', 12, -5, ['work_android', 'multiblocks'], 'Storage', 'Хранилище', [
        text('The storage is one big store for your faction: 256 slots of a stack each. It is a multiblock of 4 by 4 and 3 high: two rows of storage racks, two high, on both sides of an aisle, assembly frames and the controller in front, two cargo ports for hoppers and pipes, carbon roof panels on top. It needs no energy. Built whole, it becomes a hall with windows and a hip roof: on the shelves stand some of what each rack keeps, and a manipulator over the aisle carries goods from rack to rack.',
            'Хранилище — один большой склад вашей фракции: 256 ячеек по стопке. Это мультиблок 4 на 4 и 3 в высоту: два ряда стеллажей в два яруса по обе стороны прохода, спереди сборочные рамы, контроллер и два грузовых порта для воронок и труб, сверху кровельные панели. Энергия ему не нужна. Целое хранилище становится складом с окнами и четырёхскатной крышей: на полках видно часть того, что хранит каждый стеллаж, а манипулятор над проходом переносит грузы со стеллажа на стеллаж.'),
        multiblock(P + 'storage', 'Racks on both sides of an empty aisle, two high; frames, the controller and two cargo ports in front; roof panels on top.', 'Стеллажи по обе стороны пустого прохода, в два яруса; спереди рамы, контроллер и два грузовых порта; сверху кровельные панели.'),
        recipe(P + 'storage_controller', 'The controller: at the electronics fabricator.', 'Контроллер: в цехе электроники.'),
        recipe(P + 'storage_rack', 'Racks: at a crafting table, three at a time.', 'Стеллажи: на верстаке, по три.'),
        recipe(P + 'storage_roof', 'Roof panels: at a crafting table, six at a time. Built whole, the storage turns them into a hip roof.', 'Кровельные панели: на верстаке, по шесть. У целого хранилища они складываются в четырёхскатную крышу.'),
        text('Work androids of your faction hand in at the nearest storage within 128 blocks and take what they need from it: a pickaxe, an axe or a hoe, seeds, saplings, fillers and torches. Only a whole storage counts: with a piece missing its store is shut. It belongs to whoever set up the controller and to their faction; on faction land only those who may use containers open it. Broken, the controller drops all it holds.',
            'Рабочие андроиды вашей фракции сдают добычу в ближайшее хранилище в 128 блоках и берут оттуда нужное: кирку, топор или мотыгу, семена, саженцы, заделку и факелы. Считается только целое хранилище: без одной детали склад закрыт. Оно принадлежит тому, кто поставил контроллер, и его фракции; на земле фракции открыть его могут только те, кому можно пользоваться контейнерами. Сломанный контроллер выбрасывает всё, что хранил.')
    ]),
    entry('defence_turrets', P + 'machine_gun_turret', 12, -2, ['ai_core', 'heavy_dock', 'target_rules'], 'Defence Turrets', 'Турели обороны', [
        entity(P + 'machine_gun_turret', 'The machine gun turret: the guard turret of the ruins in service paint, with stripes in the colour of its faction.',
            'Пулемётная турель: турель охраны из руин в рабочей окраске, с полосами цвета своей фракции.'),
        text('Your own guard turrets. A turret stands on a turret mount: cables bring the mount energy, hoppers or your hand bring it ammunition. Each shot takes its energy and one round or rocket from the mount. Without them the turret is silent and the console raises the alarm "no supply".\n\nRight-click the mount to see what it holds.',
            'Собственные турели охраны. Турель стоит на основании: кабель подводит к нему энергию, воронка или вы сами кладёте боеприпасы. Каждый выстрел берёт из основания энергию и один патрон или ракету. Без них турель молчит, а пульт поднимает тревогу «нет снабжения».\n\nПКМ по основанию показывает, что в нём есть.'),
        recipe(P + 'turret_mount'),
        text('Assembly, in the heavy dock: armor plates and actuators, a weapon node, an AI core and circuit boards. The turret belongs to the owner of its core. It rolls out of the dock in a crate: right-click the crate to take it, then set it up by right-clicking the top of a mount.\n\nThe machine gun turret: 24 blocks, bursts of assault rifle rounds, integrity 80 / 40. It never hits its own.',
            'Сборка — в тяжёлом доке: бронепластины и приводы, оружейный узел, ядро ИИ и платы. Турель принадлежит владельцу ядра. Она выезжает из дока в ящике: ПКМ по ящику — взять турель, затем поставить её ПКМ по верху основания.\n\nПулемётная турель: 24 блока, очереди патронами автоматической винтовки, целостность 80 / 40. В своих не попадает.'),
        recipe(P + 'dock_machine_gun_turret'),
        text('The rocket turret: 6 to 32 blocks, a rocket along an arc against groups, mechs and brutes, integrity 100 / 50. Its blast breaks no blocks, and it holds fire while one of its own is near the target.',
            'Ракетная турель: от 6 до 32 блоков, ракета по дуге против групп, мехов и громил, целостность 100 / 50. Взрыв не ломает блоки, и турель не стреляет, пока рядом с целью кто-то свой.'),
        recipe(P + 'dock_rocket_turret'),
        recipe(P + 'rocket'),
        text('A turret finds its target by the rules of targets and obeys the console: hold, stand down. Upgrades, two slots, with the upgrade mounting tool: armor plating (less damage), an EMI screen, a sensor unit (8 blocks more range), a stabilizer (half the spread).\n\nA dust storm spreads its fire. An EMI storm outside a shelter throws its aim off and now and then shuts it down for a few seconds.',
            'Цель турель выбирает по правилам цели и подчиняется пульту: держать, отбой. Улучшения, два слота, через устройство монтажа: обшивка брони (меньше урона), ЭМИ-экран, сенсорный блок (+8 блоков дальности), стабилизатор (вдвое меньше разброс).\n\nПыльная буря увеличивает разброс. ЭМИ-буря вне убежища сбивает прицел и иногда отключает турель на несколько секунд.'),
        recipe(P + 'stabilizer'),
        text('Integrity as for every machine: at no structural integrity it shuts down and its barrel hangs; the repair wrench with iron starts it again. At no critical integrity it is a wreck: Shift + the wrench takes it apart for plates, its upgrades and a damaged AI core.',
            'Целостность — как у всех машин: без структурной турель отключается и опускает ствол, ремонтный ключ с железом запускает её снова. Без критической — остов: Shift + ключ разбирает его на пластины, улучшения и повреждённое ядро ИИ.'),
        text('Since 1.8 turrets aim ahead of a moving target (a rocket comes down where it will be), shoot first whoever hits your people or the turret, then the enemy nearest to their console; hit from where they cannot see, they turn there for a few seconds.',
            'С 1.8 турели стреляют с упреждением по движущейся цели (ракета падает туда, где цель будет), сначала по тому, кто бьёт ваших или саму турель, потом по врагу, ближайшему к их пульту; если по ним стреляют оттуда, где они не видят, на несколько секунд поворачиваются туда.')
    ]),
    entry('guard_mech', P + 'guard_mech', 12, 0, ['defence_turrets', 'heavy_dock'], 'Guard Mech', 'Мех охраны', [
        entity(P + 'guard_mech', 'The guard mech: the mech of the ruins in service, with a stripe and a banner in the colour of its faction.',
            'Мех охраны: мех из руин на службе, с полосой и знаменем цвета своей фракции.'),
        text('The top of your garrison. Built in the heavy dock: a power frame and heavy actuators, a mech armor hull, two weapon nodes, an AI core with processors and power cells. It rolls out of the dock charged, ready for orders. Integrity 250 / 125, three upgrade slots (power armor upgrades). Nobody pilots it: for a pilot there is power armor. It has no second phase: it is a machine in service, not a boss.',
            'Вершина гарнизона. Собирается в тяжёлом доке: силовой каркас и тяжёлые приводы, бронекорпус меха, два оружейных узла, ядро ИИ с процессорами и энергоячейками. Из дока выезжает заряженным и готовым к приказам. Целостность 250 / 125, три слота улучшений (улучшения силовой брони). Пилота у него нет: для пилота есть силовая броня. Второй фазы нет: это машина на службе, а не босс.'),
        recipe(P + 'dock_guard_mech_gun_rocket'),
        recipe(P + 'mech_armor_hull'),
        text('Weapons: on each side a machine gun node or a rocket launcher node, in any mix. Right-click it with a node to put it on the right, with Shift on the left; the old node comes back to you.\n\nIt has its own energy and magazine. Right-click it with rounds or rockets to load them; with an empty hand it tells its energy and magazine. Rockets break no blocks and are not fired near its own.',
            'Оружие: на каждом борту пулемётный или ракетный узел, в любом сочетании. ПКМ по меху узлом ставит его на правый борт, с Shift — на левый; старый узел возвращается вам.\n\nУ меха свой запас энергии и магазин. ПКМ патронами или ракетами заряжает их; пустой рукой — показывает энергию и магазин. Ракеты не ломают блоки и не летят, если рядом с целью свои.'),
        text('Orders from the console as for androids. The mech is wide and heavy: it walks open ground and does not pass narrow doors. When you give it a patrol route, the console warns you of places too narrow for it.\n\nBelow a fifth of its energy it walks to the nearest service post and waits there until charged. Empty, it stops and the console raises the alarm "no supply", as it does when it has no ammunition left.',
            'Приказы с пульта — как у андроидов. Мех широкий и тяжёлый: ходит по открытой местности и не проходит в узкие двери. Если дать ему маршрут патруля, пульт предупредит об узких местах.\n\nПри пятой части энергии он идёт к ближайшему посту обслуживания и ждёт там зарядки. Пустой — останавливается, а пульт поднимает тревогу «нет снабжения», как и когда кончаются боеприпасы.'),
        text('Close combat and the jetpack, as its prototype from the ruins has them.\n\nWhoever comes up close is stomped: a foot brought down on the ground hurts and throws back every enemy near it. Its own, your allies and your faction\'s players are not touched.\n\nThe jetpack on its back lifts it into the air. Where it cannot get on foot — a high wall, a cliff, a dead end — the mech flies over. In a fight, when its target is higher than it reaches, or now and then, it rises over the target, circles it firing, then comes down with a stomp. Flight uses energy: low on charge, the mech does not take off. Between flights it needs a rest.',
            'Ближний бой и джетпак — как у его прототипа из руин.\n\nТого, кто подошёл вплотную, мех топчет: удар ногой о землю ранит и отбрасывает всех врагов рядом. Своих, союзников и игроков вашей фракции удар не задевает.\n\nДжетпак за спиной поднимает его в воздух. Если пешком не пройти — высокая стена, обрыв, тупик, — мех перелетает препятствие. В бою, если цель выше, чем он достаёт, или просто время от времени, он взлетает над целью, кружит и стреляет, а потом садится с ударом. Полёт тратит энергию: при низком заряде мех не взлетает. Между полётами нужна передышка.'),
        text('Since 1.8 it fires rockets only at a group of enemies or at a big one, and never near its own (itself too: it steps back out of the blast first). Surrounded, it stomps and steps back, then fires. A big enemy it cannot walk up to it flies behind on its jetpack. It steps between a big enemy and your androids or work machines. Stuck in a deep pit or a quarry, it flies out on its jetpack.',
            'С 1.8 ракеты он пускает только по группе врагов или по крупной цели и никогда рядом со своими (и с собой: сначала отходит из радиуса взрыва). Окружённый, бьёт ногой и отступает на шаг, потом стреляет. За спину крупной цели, к которой не подойти пешком, перелетает на джетпаке. Встаёт между крупным врагом и вашими андроидами или рабочими машинами. Застряв в глубокой яме или карьере, вылетает из неё на джетпаке.')
    ]),
    entry('small_robot', P + 'small_robot', 12, 2, ['defence_turrets', 'heavy_dock'], 'Small Robot', 'Малый робот', [
        entity(P + 'small_robot', 'The small robot: a cheap soldier as tall as the patrol robot, about two blocks. In its right arm it has a rotary three-barrel machine gun, on its back a pack with a cooling fan, on its left arm a claw; across its chest a stripe in the colour of its faction.',
            'Малый робот: недорогой солдат ростом с патрульного робота, около двух блоков. В правой руке у него вращающийся трёхствольный пулемёт, за спиной ранец с вентилятором, на левой руке клешня; на груди полоса цвета его фракции.'),
        text('The rank and file of your garrison. Built in the heavy dock, quickly and cheaply: iron and actuators, a machine gun node, an AI core with a circuit board and a power cell; no body is needed. It rolls out of the dock charged. Integrity 50 / 25, one upgrade slot (power armor upgrades); a player keeps up to 8 of them.',
            'Рядовой вашего гарнизона. Собирается в тяжёлом доке быстро и дёшево: железо и приводы, пулемётный узел, ядро ИИ с платой и энергоячейкой; тело не нужно. Из дока выезжает заряженным. Целостность 50 / 25, один слот улучшений (улучшения силовой брони); у игрока их может быть до 8.'),
        recipe(P + 'dock_small_robot'),
        text('Its machine gun is built in and fires assault rifle rounds: right-click it with rounds to load them (192 at most), with an empty hand to see its charge and magazine. A service post fills its magazine from the post\'s chest.\n\nIt takes the orders of the console and the tablet as the mech does, and goes through doors where the mech cannot. Low on charge it walks to the nearest service post or charging pad and waits there; empty, it stops and the console hears of it.',
            'Пулемёт встроен и стреляет патронами автоматической винтовки: ПКМ патронами по роботу заряжает их (до 192), ПКМ пустой рукой показывает заряд и магазин. Пост обслуживания пополняет магазин из своего сундука.\n\nПриказы пульта и планшета — как у меха, но робот проходит в двери, куда мех не пролезет. При низком заряде идёт к ближайшему посту обслуживания или зарядной платформе и ждёт там; разряженный останавливается, а пульт узнаёт об этом.'),
        text('Since 1.8 it circles its target at about half its range, now one way, now the other, backs away firing from an enemy that comes up close (it looks where it steps: no wall, pit or lava behind it), fires short bursts and strikes with its claw only when it is pinned. Small robots on one target fan out so that they do not stand in each other’s line of fire. Badly hurt, it fires from behind cover.',
            'С 1.8 он кружит вокруг цели примерно на половине своей дальности, то в одну, то в другую сторону, отходит, стреляя, от врага, который подошёл вплотную (смотрит, куда шагает: за спиной ни стены, ни ямы, ни лавы), бьёт короткими очередями, а клешнёй — только если его прижали. Малые роботы на одной цели расходятся веером, чтобы не стоять на линии огня друг друга. Раненый стреляет из-за укрытия.')
    ]),
    entry('service_post', P + 'service_post', 14, -1, ['guard_mech', 'combat_android'], 'Service Post', 'Пост обслуживания', [
        text('A station for your machines. Lay four post plates in a square of two by two, set the post console next to them, a chest next to the console, and bring the console energy by cable.\n\nA machine standing on the plates is charged, its structural integrity mended with iron ingots or armor plates from the chest, and a mech\'s magazine filled with rounds and rockets from it. Critical integrity is not mended here: pack the machine and take it to the maintenance station.',
            'Станция для ваших машин. Положите четыре плиты поста квадратом 2 на 2, рядом с ними — пульт поста, к пульту — сундук, и подведите к пульту энергию кабелем.\n\nМашина на плитах заряжается, её структурная целостность чинится железом или бронепластинами из сундука, а магазин меха пополняется патронами и ракетами оттуда же. Критическую целостность пост не чинит: машину упаковывают и несут на станцию обслуживания.'),
        recipe(P + 'service_post'),
        recipe(P + 'service_post_plate'),
        text('The order "to the post" sends androids and mechs to the nearest post (or to their console when there is none). Machines also go by themselves: mechs and small robots when their energy or their rounds and rockets run low, androids when their charge is low, to a post or a charging pad, whichever is nearer. A post is looked for within 256 blocks; with none there the machine tells its console. A served machine with no order walks back where it came from and leaves the plates free. With no ammunition in the chest a machine waits 10 seconds and goes. Turrets need no post: their mount feeds them.\n\nMachines walk round obstacles. A stuck machine jumps and steps aside; when it cannot get through for long its console raises the alarm "Machine stuck".\n\nRight-click the post console to see its energy and the machines it serves.',
            'Приказ «к посту» отправляет андроидов и мехов к ближайшему посту (или к их пульту, если поста нет). Машины ходят к посту и сами: мехи и малые роботы — когда кончается энергия или патроны и ракеты, андроиды — при низком заряде, к посту или к зарядной платформе, что ближе. Пост ищется в 256 блоках; если его нет, машина сообщает об этом на пульт. Обслуженная машина без приказа возвращается туда, откуда пришла, и освобождает плиты. Если в сундуке нет патронов, машина ждёт 10 секунд и уходит. Турелям пост не нужен: их кормит основание.\n\nМашины обходят препятствия. Застрявшая машина подпрыгивает и отходит в сторону, а если не может пройти долго — пульт получает тревогу «Машина застряла».\n\nПКМ по пульту поста показывает его энергию и обслуживаемые машины.')
    ])
]);

// ================================================================ output

const archive = require('./archive');
const lore = require('./lore');
const atmosphere = CATEGORIES.find(group => group.id === 'environment');
const basics = CATEGORIES.find(group => group.id === 'basics');
const mind = atmosphere.entries.filter(e => e.id === 'machine_mind' || e.id.startsWith('mind_'));
const survival = new Set(['hostile_world', 'human_body', 'protection', 'contaminated_food', 'polluted_water']);
const fieldSurvival = atmosphere.entries.filter(e => survival.has(e.id));
atmosphere.entries = atmosphere.entries.filter(e => !mind.includes(e) && !survival.has(e.id));
for (const [i, record] of fieldSurvival.entries()) {
    record.x = i - 2;
    record.y = 4;
    basics.entries.push(record);
}
category('machine_mind', P + 'mind_chip', 'Machine Mind', 'Машинный разум', mind);
category('archive', 'minecraft:written_book', 'Archive', 'Архив', archive.map(([id, enTitle, ruTitle, enBody, ruBody], i) =>
    entry(id, P + id, i % 4, Math.floor(i / 4), [], enTitle, ruTitle, [text(enBody, ruBody)])));

const order = ['basics', 'shelter', 'technology', 'energy', 'bodies', 'armor', 'factions', 'garrison', 'environment', 'machine_mind', 'archive'];
CATEGORIES.sort((a, b) => order.indexOf(a.id) - order.indexOf(b.id));
const facts = {
    path: ['Base minimum calm before a catastrophe: %s min.', 'Базовый минимальный интервал до катастрофы: %s мин.'],
    wasteland_stages: ['Base stage dates: II from day %s, III from day %s, IV from day %s. The preset changes their timing.',
        'Базовые сроки: II с дня %s, III с дня %s, IV с дня %s. Набор сложности меняет темп.'],
    machine_mind: ['Nodes working at once: up to %s.',
        'Одновременно работающих узлов: до %s.'],
    mind_node: ['Points lost: destroyed factory module %s, generator %s, drone %s.',
        'Потеря очков: уничтоженный модуль %s, генератор %s, дрон %s.'],
    mind_stages: ['Points for stages II / III / IV / V: %s / %s / %s / %s. Per kill: creature %s, player %s; per mined block %s. Maximum ahead of the Wasteland: %s stages.',
        'Очки на стадии II / III / IV / V: %s / %s / %s / %s. За убийство: существо %s, игрок %s; за добытый блок %s. Опережение Пустоши: не больше %s стадий.'],
    base_noise: ['Noise threshold %s. Warning %s s. Interval between waves %s s.',
        'Порог шума %s. Предупреждение за %s с. Интервал между волнами %s с.'],
    behemoth: ['Health %s. Base strike damage %s.', 'Здоровье %s. Базовый урон удара %s.'],
    mind_siege_crab: ['Health %s. Base flamer damage %s. The flamer lights for half a second before the stream; a stream lasts up to 2.5 s, then 1.5 s of rest.', 'Здоровье %s. Базовый урон огнемёта %s. Перед струёй огнемёт полсекунды разжигается; струя длится до 2,5 с, затем 1,5 с перерыв.'],
    mind_calamity: ['Health %s. Base cannon damage %s. Charge %s s.',
        'Здоровье %s. Базовый урон пушки %s. Зарядка %s с.'],
    damage_classes: ['Multipliers (living / armored living / machine / heavy machine). Standard: %s / %s / %s / %s. Armor-piercing: %s / %s / %s / %s. Incendiary: %s / %s / %s / %s. EMP: %s / %s / %s / %s.',
        'Множители (живое / бронированное живое / машина / тяжёлая машина). Обычные: %s / %s / %s / %s. Бронебойные: %s / %s / %s / %s. Зажигательные: %s / %s / %s / %s. ЭМИ: %s / %s / %s / %s.'],
    trade: ['Offers per group: %s–%s.', 'Предложений у группы: %s–%s.'],
    human_body: ['Toxic load thresholds: nausea %s, weakness %s, damage %s.',
        'Пороги токсинов: тошнота %s, слабость %s, урон %s.']
};
const manuals = {
    multiblocks: [
        ['workshop_frames', 'Workshop Frames', 'Каркасы цехов', -2, -1, 3, 0,
            'The shell and load-bearing members can be fabricated separately.',
            'Обшивку и несущие элементы изготавливают отдельно.'],
        ['workshop_tools', 'Workshop Manipulators', 'Манипуляторы цехов', -2, 1, 3, 0,
            'The Union used a dedicated tool head for each assembly operation.',
            'Для каждой операции сборки в цехах Союза предусмотрен отдельный инструмент.']
    ],
    heavy_dock: [
        ['heavy_dock_parts', 'Dock Components', 'Детали тяжёлого дока', 3, 3, 6, 0,
            'The following patterns cover armor shells and dock production.',
            'Здесь приведены схемы бронекорпусов и сборочных операций дока.']
    ],
    console: [
        ['console_duties', 'Console Duty Log', 'Журнал дежурного пульта', 8, 2, 0, 2,
            'An operator records alerts and decisions before handing over the console.',
            'Перед сдачей смены оператор записывает тревоги и принятые решения.']
    ],
    work_android: [
        ['work_android_supply', 'Work Orders and Supply', 'Работы и снабжение', 8, -5, 0, 4,
            'Work units must be supplied with tools and must be able to hand over their output.',
            'Рабочему подразделению нужны инструменты и доступ к месту сдачи материалов.']
    ],
    defence_turrets: [
        ['turret_armament', 'Turret Armament', 'Вооружение турелей', 14, -3, 3, 3,
            'Each mount requires ammunition of the correct type and enough power to maintain its firing cycle.',
            'Для каждого крепления нужны боеприпасы соответствующего типа и питание на весь цикл огня.']
    ],
    guard_mech: [
        ['guard_mech_loadout', 'Guard Mech Loadout', 'Оснащение меха охраны', 14, 1, 1, 2,
            'The dock can reconfigure the mech for a new task. Check the stores before sending it back out.',
            'Док позволяет переоснастить мех под другую задачу. Перед выходом проверьте запасы.']
    ]
};

for (const group of CATEGORIES) {
    if (group.id === 'archive') continue;
    for (const record of [...group.entries]) {
        const told = lore[record.id];
        if (!told) throw new Error('Missing lore (assets_src/codex/lore.js) for ' + record.id);
        const version = [told.en.join('\n\n'), told.ru.join('\n\n')];
        const [enContext, ruContext] = version;
        const normalize = value => value
            ?.replace(/^(?:ARCHIVIST|АРХИВАРИУС) · [^\n]+\n\n/, '')
            .replace(/^(?:REFERENCE|СПРАВКА)\n\n/, '')
            .replace(/(?:Project: Rebirth mod|the mod)/gi, 'the Project');
        const mechanical = record.pages
            .map(([kind, value, en, ru]) => [kind, value, normalize(en), normalize(ru)]);
        const notes = mechanical.filter(p => p[0] === 'note');
        if (notes.length === 0 && told?.note) notes.push(note(...told.note));
        const illustrated = mechanical.filter(p => p[1] != null);
        const reference = mechanical.filter(p => p[0] === 'text');
        for (const [id, en, ru, x, y, plates, sections, manualEn, manualRu] of manuals[record.id] || []) {
            const images = plates > 0 ? illustrated.splice(-plates) : [];
            const details = sections > 0 ? reference.splice(-sections) : [];
            if (details.length > 0) details[0] = text('REFERENCE\n\n' + details[0][2], 'СПРАВКА\n\n' + details[0][3]);
            const own = lore[id];
            group.entries.push(entry(id, record.icon, x, y, [record.id], en, ru,
                [text('ARCHIVIST · PDA-7\n\n' + (own ? own.en.join('\n\n') : manualEn), 'АРХИВАРИУС · КПК-7\n\n' + (own ? own.ru.join('\n\n') : manualRu)),
                    ...(own?.note ? [note(...own.note)] : []), ...images, ...details]));
        }
        if (reference.length > 0) {
            reference[0] = text('REFERENCE\n\n' + reference[0][2], 'СПРАВКА\n\n' + reference[0][3]);
        }
        record.pages = [text('ARCHIVIST · PDA-7\n\n' + enContext, 'АРХИВАРИУС · КПК-7\n\n' + ruContext),
            ...notes, ...illustrated, ...reference];
        if (facts[record.id]) record.pages.push(['text', null, ...facts[record.id], 'codex.projectrebirth.fact.' + record.id]);
    }
}

function langPage(entryId, index) {
    return 'codex.projectrebirth.' + entryId + '.p' + (index + 1);
}

function writeJson(file, value) {
    fs.mkdirSync(path.dirname(file), {recursive: true});
    fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
}

const en = {}, ru = {};
for (const [id, enTitle, ruTitle] of archive) {
    en['item.projectrebirth.' + id] = enTitle;
    ru['item.projectrebirth.' + id] = ruTitle;
    writeJson(ROOT + 'models/item/' + id + '.json', {parent:'minecraft:item/generated',
        textures:{layer0:id === 'archive_caravan' || id === 'archive_circuit' ? 'minecraft:item/written_book' : 'minecraft:item/paper'}});
}
en['message.projectrebirth.archive_added'] = 'Added to the PDA-7 Archive: %s';
ru['message.projectrebirth.archive_added'] = 'Добавлено в архив КПК-7: %s';
en['message.projectrebirth.archive_known'] = 'Already in the PDA-7 Archive: %s';
ru['message.projectrebirth.archive_known'] = 'Уже есть в архиве КПК-7: %s';
en['codex.projectrebirth.pda_brand'] = 'REBIRTH · PDA-7';
ru['codex.projectrebirth.pda_brand'] = 'КПК-7 «Перерождение»';
const entriesDir = ROOT + 'codex/entries/';
fs.mkdirSync(entriesDir, {recursive: true});
const index = {categories: []};
const seen = new Set();
for (const c of CATEGORIES) {
    en['codex.projectrebirth.category.' + c.id] = c.en;
    ru['codex.projectrebirth.category.' + c.id] = c.ru;
    index.categories.push({id: c.id, icon: c.icon, entries: c.entries.map(e => e.id)});
    for (const e of c.entries) {
        if (seen.has(e.id)) throw new Error('Two entries ' + e.id);
        seen.add(e.id);
        en['codex.projectrebirth.entry.' + e.id] = e.en;
        ru['codex.projectrebirth.entry.' + e.id] = e.ru;
        const pages = e.pages.map(([type, value, enText, ruText, textKey], i) => {
            const page = {type};
            if (value) page.value = value;
            if (enText) {
                const key = textKey || langPage(e.id, i);
                page.text = key;
                en[key] = enText;
                ru[key] = ruText;
            }
            return page;
        });
        const json = {icon: e.icon, x: e.x, y: e.y};
        if (e.parents.length) json.parents = e.parents;
        json.pages = pages;
        writeJson(entriesDir + e.id + '.json', json);
    }
}
writeJson(ROOT + 'codex/index.json', index);

// The screen's own strings stay; every other codex string is written anew.
const KEEP = new Set(['codex.projectrebirth.map_hint', 'codex.projectrebirth.back', 'codex.projectrebirth.no_recipe', 'codex.projectrebirth.recipe_time',
    // 1.8: the strings of the PDA frame of the screen
    'codex.projectrebirth.pda_brand', 'codex.projectrebirth.lamp_power', 'codex.projectrebirth.lamp_unread', 'codex.projectrebirth.lamp_read',
    'codex.projectrebirth.back_button', 'codex.projectrebirth.prev', 'codex.projectrebirth.next']);
for (const [file, add] of [['en_us', en], ['ru_ru', ru]]) {
    const p = ROOT + 'lang/' + file + '.json';
    const raw = fs.readFileSync(p, 'utf8');
    const cr = raw.includes('\r\n');
    const old = JSON.parse(raw);
    // 1.9.0: strings keep their places in the file (a small diff); gone ones are dropped, new ones go to the end
    const json = {};
    for (const [key, value] of Object.entries(old)) {
        if (!key.startsWith('codex.projectrebirth.') || KEEP.has(key)) json[key] = value;
        else if (key in add) json[key] = add[key];
    }
    Object.assign(json, add);
    let s = JSON.stringify(json, null, 2) + '\n';
    if (cr) s = s.replace(/\n/g, '\r\n');
    fs.writeFileSync(p, s);
}
const count = CATEGORIES.reduce((n, c) => n + c.entries.length, 0);
console.log(CATEGORIES.length + ' categories, ' + count + ' entries, ' + Object.keys(en).length + ' strings per language');
