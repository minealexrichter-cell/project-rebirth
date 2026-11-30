// The lore text of the Codex: the Archivist's opening page of each entry and the note of L., the previous owner of the
// PDA. Mechanics and numbers stay in the reference pages of build_codex.js; nothing here may promise other mechanics.
// Rules: docs/LORE.md, section 9 (dark and serious tone, "Volunteer", short paragraphs, L.'s gender is never shown,
// the story stays open). Each entry: en / ru paragraphs; note: [en, ru] — added when the entry has no note of its own.
// Every entry of the Codex (except the Archive, see archive.js) must have its lore here.
module.exports = {
    // ================================================================ basics
    welcome: {
        en: ['Volunteer, your cradle has been opened. The sleep capsule was switched off on the remaining power. This PDA-7 holds the field archive of Project Rebirth and the Archivist program, which will accompany you until the transfer and after it.',
            'The archive is incomplete. Some records are damaged, some are out of date. Data on the outside environment match the last synchronisation; the actual state of the world may be worse.',
            'The task the Project set every volunteer has not changed: preserve the human body, achieve the transfer of consciousness and continue the work. The entries of this Codex are arranged in the order in which you will need them.'],
        ru: ['Доброволец, ваша колыбель вскрыта. Капсула сна отключена по остатку энергии. Этот КПК-7 содержит полевой архив Проекта Перерождение и программу «Архивариус», которая будет сопровождать вас до переноса и после него.',
            'Архив неполон. Часть записей повреждена, часть устарела. Сведения о внешней среде соответствуют последней синхронизации; действительное состояние мира может быть хуже.',
            'Задача, которую проект поставил каждому добровольцу, не изменилась: сохранить человеческое тело, осуществить перенос сознания и продолжить работу. Записи Кодекса расположены в том порядке, в каком они вам понадобятся.']
    },
    path: {
        en: ['Volunteer, your cradle is switched off. The outside environment has been declared unfit for a long human stay. The protocol prescribes the transfer of consciousness into an artificial body as soon as possible.',
            'Before the transfer, secure breathing protection and shelter. Then restore production: power, stations, assembly equipment. The first available body is a T1 work robot. Its resource is small, but it will let you work outside without harm to the human body.',
            'Preserve the human body. It will be needed at every return.'],
        ru: ['Доброволец, ваша колыбель отключена. Внешняя среда признана непригодной для длительного пребывания человека. Протокол предписывает перенос сознания в искусственное тело в кратчайший срок.',
            'До переноса обеспечьте защиту органов дыхания и укрытие. Затем восстановите производство: энергия, станции, сборочное оборудование. Первое доступное тело — рабочий робот класса Т1. Его ресурс мал, но он позволит работать снаружи без вреда для человеческого тела.',
            'Сохраните человеческое тело. Оно потребуется при каждом возвращении.']
    },
    keys: {
        en: ['The controls of field equipment were unified across the Project: the same commands work in a body, in armour and at a garrison console. This was done so that a volunteer would not lose days relearning after a transfer.',
            'The current assignments are listed below. They can be changed in the control settings.'],
        ru: ['Управление полевым оборудованием проекта унифицировано: одни и те же команды действуют в теле, в броне и за пультом гарнизона. Так сделано, чтобы доброволец после переноса не терял дни на переобучение.',
            'Действующие назначения приведены ниже. Их можно изменить в настройках управления.'],
        note: ['L.: Half the buttons get learned when it is already too late. Read this now.',
            'Л.: Половину кнопок узнаёшь, когда уже поздно. Прочитай сейчас.']
    },
    visor_helmet: {
        en: ['The helmet relays to the visor the readings of the instruments: dosimeter, thermometer, charge, integrity. In the pre-war units this was a convenience. Without a visor the readings must be taken by hand, and out there there is not always time for that.',
            'The visor protects from nothing. It only tells you what it is time to protect yourself from.'],
        ru: ['Шлем выводит на визор показания приборов: дозиметра, термометра, заряда, целостности. В довоенных частях это считалось удобством. Без визора показания приходится снимать вручную, а снаружи на это не всегда есть время.',
            'Визор ни от чего не защищает. Он только сообщает, от чего пора защищаться.'],
        note: ['L.: Look at the visor more often than at the sky. The sky lies.',
            'Л.: Смотри на визор чаще, чем на небо. Небо врёт.']
    },
    hostile_world: {
        en: ['The outside air has been declared unfit to breathe in every registered district. It carries the remains of Machine War chemistry, the smoke of deposits that have burned for decades and the exhalations of dead soil.',
            'The concentration varies. In the mountains and on snow the air is cleaner; in swamps, lowlands and along rivers it is worse: everything drains there and gathers there. Underground the air is cleaner, but there is the radiation of the deep rock.',
            'Protection lengthens a stay outside, but does not make it safe. That is why the Project prescribes the transfer.'],
        ru: ['Внешний воздух признан непригодным для дыхания во всех зарегистрированных районах. В нём остатки боевой химии Машинной войны, дым месторождений, которые горят десятилетиями, и выделения мёртвой почвы.',
            'Концентрация различается. В горах и на снегу воздух чище, в болотах, низинах и у рек хуже: туда всё стекает и там копится. Под землёй воздух чище, но там радиация глубинных пород.',
            'Защита продлевает пребывание снаружи, но не делает его безопасным. Именно поэтому проект предписывает перенос.']
    },
    human_body: {
        en: ['Your human body is the only thing left of your former life. The archive keeps its parameters as the reference: without it a return transfer is impossible.',
            'Toxins build up in the blood, radiation in the bones. Part of the dose does not leave without purification and lowers endurance for a long time. The signs of poisoning come later than the harm.'],
        ru: ['Ваше человеческое тело — единственное, что осталось от прежней жизни. Архив хранит его параметры как эталон: без него обратный перенос невозможен.',
            'Токсины накапливаются в крови, радиация — в костях. Часть дозы не выводится без очистки и надолго снижает выносливость. Признаки отравления приходят позже, чем вред.']
    },
    contaminated_food: {
        en: ['A harvest under the open sky soaks up whatever falls from above. The meat of animals from contaminated districts carries the same substances as the ground they grazed on.',
            'Only food grown and processed in a sealed shelter is considered clean. Methods of making the rest edible are given below. None of them makes it as safe as clean food.'],
        ru: ['Урожай под открытым небом впитывает всё, что выпадает сверху. Мясо животных из заражённых районов несёт те же вещества, что и земля, на которой они паслись.',
            'Чистой считается только пища, выращенная и обработанная в герметичном убежище. Способы сделать остальное пригодным приведены ниже. Ни один из них не делает её такой же безопасной, как чистая пища.']
    },
    protection: {
        en: ['The pre-war civil defence of the Union issued three levels of protection: the respirator, the chemical suit and the heavy suit. The depots were looted or rotted long ago; the gear has to be assembled from whatever is at hand.',
            'Protection does not clean the air, it only holds it back. Filters are used up, and every trip outside is paid for with them.'],
        ru: ['Довоенная гражданская оборона Союза выдавала три уровня защиты: респиратор, химический костюм и тяжёлый костюм. Склады давно разграблены или сгнили; снаряжение приходится собирать из того, что есть под рукой.',
            'Защита не очищает воздух, а только задерживает его. Фильтры расходуются, и каждый выход наружу оплачивается ими.'],
        note: ['L.: The spare filter goes in the pocket, not in the chest. The chest stays at home.',
            'Л.: Запасной фильтр — в карман, не в сундук. Сундук останется дома.']
    },
    polluted_water: {
        en: ['Water in contaminated districts and under poisonous rain is poisoned. Rivers gather the run-off of vast lands, so even clear water is dangerous.',
            'The archive considers only purified water fit to drink.'],
        ru: ['Вода в заражённых районах и под ядовитым дождём отравлена. Реки собирают сток с огромных земель, поэтому опасна даже прозрачная вода.',
            'Пригодной для питья архив считает только очищенную воду.']
    },

    // ================================================================ shelter
    sealed_room: {
        en: ['A cradle with its sleepers could be kept alive only behind a sealed contour with working filtration. The same rule applies to you: four walls and a roof are not yet a shelter.',
            'A sealed room is a closed volume of air that is cleaned faster than the outside poisons it. One gap, one open door, one exhausted filter, and the room becomes part of the Wasteland again.',
            'The archive recommends building the first sealed room before the first catastrophe and keeping the human body in it.'],
        ru: ['Колыбель со спящими удавалось сохранить только за герметичным контуром с работающей фильтрацией. То же правило действует для вас: четыре стены и крыша — ещё не убежище.',
            'Герметичное помещение — это замкнутый объём воздуха, который очищается быстрее, чем его отравляет внешняя среда. Одна щель, одна открытая дверь, один исчерпанный фильтр — и помещение снова становится частью Пустоши.',
            'Архив рекомендует построить первое герметичное помещение до первой катастрофы и держать в нём человеческое тело.']
    },
    shelter_doors: {
        en: ['Every opening is part of the sealed contour. A common door lets the Wasteland in with each passage; a sealed door and an airlock let a person pass and keep the air.',
            'In the cradles the airlock was the only way in. Staff called it "the throat": everything that came from outside had to be swallowed slowly.'],
        ru: ['Каждый проём входит в герметичный контур. Обычная дверь пропускает Пустошь при каждом проходе; герметичная дверь и шлюз позволяют пройти человеку и сохранить воздух.',
            'В колыбелях шлюз был единственным входом. Персонал называл его «горлом»: всё, что приходит снаружи, нужно глотать медленно.'],
        note: ['L.: Two doors and a pause between them. The pause is the whole point.',
            'Л.: Две двери и пауза между ними. Весь смысл — в паузе.']
    },
    filter_cartridges: {
        en: ['Cartridges are a consumable. A filter with its resource exhausted no longer protects the people in the room, and gives no warning other than the panel readings.',
            'The filtration units of the Project need power. A shelter without power is a closed box in which the air slowly turns into outside air.'],
        ru: ['Картриджи — расходный материал. Фильтр, исчерпавший ресурс, больше не защищает людей в помещении и не предупреждает об этом ничем, кроме показаний панели.',
            'Фильтрационным установкам проекта нужна энергия. Убежище без питания — закрытый ящик, в котором воздух медленно становится наружным.'],
        note: ['L.: Change the cartridge on schedule, not when it starts to smell. When it smells, it is late.',
            'Л.: Картридж меняют по графику, а не когда запахло. Когда запахло — уже поздно.']
    },
    decontamination: {
        en: ['The chamber at the entrance exists so that people returning from outside do not carry contamination deep into the shelter. Dust on clothing and armour is the same dust that kills outside.',
            'The cradle protocol required decontamination after every exit, including short ones. Most contamination of shelters was carried in by their own inhabitants.'],
        ru: ['Камера на входе нужна, чтобы вернувшиеся снаружи не заносили загрязнение вглубь убежища. Пыль на одежде и броне — та же пыль, что убивает снаружи.',
            'Протокол колыбелей требовал дезактивации после каждого выхода, включая короткие. Большую часть заражения в убежища занесли их собственные жители.']
    },
    radiation_purge: {
        en: ['A radiation purge station was installed where exposure continued and evacuation was difficult. It removes from the body what a filter cannot hold back: the dose already taken.',
            'Purification takes time and power. The archive notes that the station was built in every cradle, and in many of them it was the last device still running.'],
        ru: ['Станцию радиационной очистки ставили там, где облучение продолжалось, а эвакуация была затруднена. Она выводит из тела то, что фильтр задержать не может: уже полученную дозу.',
            'Очистка требует времени и энергии. Архив отмечает, что станцию ставили в каждой колыбели, и во многих она была последним работающим устройством.'],
        note: ['L.: The bones remember every storm. The station makes them forget a little.',
            'Л.: Кости помнят каждую бурю. Станция заставляет их немного забыть.']
    },
    backup_battery: {
        en: ['A power reserve is calculated to keep life support going until the main line is restored. Generators stop, cables break, catastrophes cut panels off from the sky.',
            'The cradles slept for forty-one years on their reserves. Your cradle woke you because its reserve ran out.'],
        ru: ['Резерв питания рассчитан на работу жизнеобеспечения до восстановления основной линии. Генераторы глохнут, кабели рвутся, катастрофы закрывают панели от неба.',
            'Колыбели проспали сорок один год на своих резервах. Ваша колыбель разбудила вас, потому что резерв кончился.'],
        note: ['L.: A shelter without a reserve is a shelter until the first storm.',
            'Л.: Убежище без резерва — убежище до первой бури.']
    },
    shelter_panel: {
        en: ['The panel gathers data on rooms and reserves so that a leak is found before the protection fails. In the cradles the duty officer checked it at the start of every shift.',
            'A shelter cannot be heard or seen failing. It can only be read.'],
        ru: ['Панель собирает данные о помещениях и резервах, чтобы утечку нашли раньше, чем откажет защита. В колыбелях дежурный проверял её в начале каждой смены.',
            'Отказ убежища не слышно и не видно. Его можно только прочитать.'],
        note: ['L.: The panel is the first thing in the morning. Before water. Before food.',
            'Л.: Панель — первое, что утром. До воды. До еды.']
    },

    // ================================================================ technology
    ores: {
        en: ['The supply system of the Union fell apart after the Severance. No convoys, no depots, no factories. Metal for repairs and production has to be mined on the spot.',
            'The old workings are partly flooded or collapsed, and the deep rock carries radiation. Mining is one of the reasons the Project considered artificial bodies necessary.'],
        ru: ['Система снабжения Союза распалась после Обрыва. Нет конвоев, нет складов, нет заводов. Металл для ремонта и производства приходится добывать на месте.',
            'Старые выработки частью затоплены, частью обрушены, а глубинные породы фонят. Добыча — одна из причин, по которым проект считал искусственные тела необходимыми.']
    },
    bronze: {
        en: ['Bronze was allowed for field parts that could be cast before high-temperature equipment was restored. It is softer than steel and wears faster, but it can be made with almost nothing.',
            'Many first bodies of the reborn walked on bronze joints.'],
        ru: ['Бронзу допускали для полевых деталей, которые можно отлить до восстановления высокотемпературного оборудования. Она мягче стали и быстрее изнашивается, но её можно получить почти из ничего.',
            'Многие первые тела перерождённых ходили на бронзовых шарнирах.'],
        note: ['L.: Copper and tin. Ugly, but it holds. First the bronze, then everything else.',
            'Л.: Медь и олово. Некрасиво, но держит. Сначала бронза, потом всё остальное.']
    },
    stations: {
        en: ['The Project divided assembly, electronics and weapons work between separate stations so that a damaged workshop could be restored station by station. Losing one meant losing one task, not all production.',
            'The stations follow the standards of the Union. Parts made on one fit any other.'],
        ru: ['Проект разделил сборку, электронику и оружейные работы по отдельным станциям, чтобы повреждённый цех можно было восстанавливать по частям. Потеря одной станции означала потерю одной задачи, а не всего производства.',
            'Станции следуют стандартам Союза. Детали, сделанные на одной, подходят к любой другой.']
    },
    electronics_fabricator: {
        en: ['Boards and processors of the common standard were the first to be included in the stores of every cradle. Without them there is no body, no armour and no core.',
            'The fabricator is precise and slow. Dust and vibration spoil its work; it was installed in the cleanest room of a shelter.'],
        ru: ['Платы и процессоры общего стандарта первыми включали в запас каждой колыбели. Без них нет ни тела, ни брони, ни ядра.',
            'Цех электроники точен и нетороплив. Пыль и вибрация портят его работу; его ставили в самое чистое помещение убежища.'],
        note: ['L.: One board. Everything comes down to one missing board.',
            'Л.: Одна плата. Всё упирается в одну недостающую плату.']
    },
    assembly_station: {
        en: ['Field assembly let a squad keep working after losing access to the factory. The station assembles from finished parts what a factory once produced on a line.',
            'The first T1 body of almost every volunteer was assembled on a station like this.'],
        ru: ['Полевая сборка позволяла отряду продолжать работу после потери доступа к заводу. Станция собирает из готовых деталей то, что когда-то выпускали на конвейере.',
            'Первое тело Т1 почти каждого добровольца собрано на такой станции.']
    },
    armor_workstation: {
        en: ['The power frames of the Union were serviced on separate stands. Working on an unsecured frame was dangerous: its drives are strong enough to crush a technician.',
            'The station holds the frame, feeds it and lets the parts of the shell be assembled in order.'],
        ru: ['Силовые каркасы Союза обслуживали на отдельных стендах. Работать с незакреплённым каркасом было опасно: его приводы способны раздавить техника.',
            'Станция удерживает каркас, питает его и позволяет собирать детали корпуса по порядку.']
    },
    implant_fabricator: {
        en: ['A transfer changes the operator, but the mounting points stay the same. Implants are made to the standard of the frame, not of the person.',
            'In the Project workshops implants were considered serviceable parts. Volunteers called them something else: the first things in the new body that were truly their own.'],
        ru: ['Перенос меняет оператора, а посадочные места остаются прежними. Импланты изготавливают под стандарт корпуса, а не человека.',
            'В мастерских проекта импланты считались обслуживаемыми деталями. Добровольцы называли их иначе: первое в новом теле, что действительно своё.']
    },
    armor_upgrade_fabricator: {
        en: ['Scouts, combat units and repair crews received different modules from one line. The frame stays the same; the task changes.',
            'Modules were swapped in the workshop along with the assignment.'],
        ru: ['Разведка, боевые части и ремонтные команды получали разные модули с одной линии. Каркас остаётся прежним, меняется задача.',
            'Модули меняли в мастерской вместе с назначением.']
    },
    weapon_workshop: {
        en: ['Squad armourers replaced barrels and replenished ammunition in workshops of the common standard. After the Severance the workshops became the only source of rounds.',
            'Ammunition is not found. It is made.'],
        ru: ['Оружейники отрядов меняли стволы и пополняли боезапас в мастерских общего стандарта. После Обрыва мастерские стали единственным источником патронов.',
            'Патроны не находят. Их делают.'],
        note: ['L.: Count the rounds before leaving. Then count them again.',
            'Л.: Пересчитай патроны перед выходом. Потом пересчитай ещё раз.']
    },
    maintenance_station: {
        en: ['The maintenance station let a damaged machine return to service before it had to be dismantled. Machines of the Union were expensive; scrapping one was the last resort.',
            'Today that is even more true.'],
        ru: ['Станция обслуживания позволяла вернуть повреждённую машину в строй до полной разборки. Машины Союза стоили дорого; списание было крайней мерой.',
            'Сейчас это верно вдвойне.']
    },

    // ================================================================ energy
    energy_basics: {
        en: ['The cradles were designed to work after the loss of the Union grid. The grid is gone; power everywhere has to be provided on the spot.',
            'Every working device of the Project needs it: filters, stations, capsules, machines. In the Wasteland power is the same as air.'],
        ru: ['Колыбели рассчитывали на работу после потери сети Союза. Сети больше нет; питание везде приходится обеспечивать на месте.',
            'Оно нужно каждому работающему устройству проекта: фильтрам, станциям, капсулам, машинам. В Пустоши энергия значит то же, что воздух.']
    },
    combustion_generator: {
        en: ['The first generators were issued to squads without a reliable connection to the grid. Simple, loud, hungry.',
            'Its sound carries far beyond the walls, and not only people listen to it.'],
        ru: ['Первые генераторы выдавали отрядам, у которых не было надёжного подключения к сети. Простые, громкие, прожорливые.',
            'Его звук разносится далеко за стены, и слушают его не только люди.'],
        note: ['L.: It hums. They hear it hum.',
            'Л.: Он гудит. Они слышат, как он гудит.']
    },
    solar_panel: {
        en: ['Panels were placed at posts where equipment could be left under the open sky. They are quiet and need no fuel.',
            'The sky of the Wasteland is rarely clear. Storms, dust and acid take what the panels could have given.'],
        ru: ['Панели ставили на постах, где оборудование можно было оставить под открытым небом. Они тихие и не просят топлива.',
            'Небо Пустоши редко бывает чистым. Бури, пыль и кислота забирают то, что могли бы дать панели.']
    },
    radioisotope_generator: {
        en: ['Remote installations received sources able to outlast the fuel convoys. Some of them are still working where no one has been for forty years.',
            'The isotope must be handled as a source of radiation. It does not stop being one when the generator is switched off.'],
        ru: ['Удалённые установки получали источники, способные пережить топливные конвои. Некоторые до сих пор работают там, где сорок лет никого не было.',
            'С изотопом обращаются как с источником радиации. Им он остаётся и после остановки генератора.']
    },
    cable: {
        en: ['Most of the surviving equipment of the Union is designed for a common field grid. A cable is the simplest thing in a shelter and the first to be forgotten.',
            'Most outages in the cradles began with a broken line, not with a dead generator.'],
        ru: ['Большая часть уцелевшего оборудования Союза рассчитана на общую полевую сеть. Кабель — самое простое в убежище и первое, о чём забывают.',
            'Большинство отказов в колыбелях начиналось с обрыва линии, а не с поломки генератора.']
    },
    battery: {
        en: ['Batteries kept the cradles going when the external line broke. They store what the generator gives during the day and return it at night.',
            'A full battery is quiet time.'],
        ru: ['Аккумуляторы поддерживали колыбели при обрыве внешней линии. Они хранят то, что генератор даёт днём, и отдают ночью.',
            'Полный аккумулятор — это тихое время.'],
        note: ['L.: Charge everything before the storm. After it, there may be nothing to charge from.',
            'Л.: Заряди всё до бури. После неё может быть не от чего.']
    },

    // ================================================================ bodies
    consciousness: {
        en: ['The transfer capsule is the main achievement of Project Rebirth. It moves consciousness between bodies without loss of personality; the human body meanwhile stays alive and asleep.',
            'The capsule preserves continuity: the one who lies down is the one who stands up in the frame. The commission considered this proven. The volunteers were not always sure.',
            'The original body is needed for the return transfer. Without it, the road back is closed.'],
        ru: ['Капсула переноса — главное достижение Проекта Перерождение. Она переносит сознание между телами без потери личности; человеческое тело в это время остаётся живым и спящим.',
            'Капсула сохраняет непрерывность: тот, кто ложится, и есть тот, кто встаёт в корпусе. Комиссия считала это доказанным. Добровольцы не всегда были уверены.',
            'Исходное тело необходимо для обратного переноса. Без него дорога назад закрыта.']
    },
    basic_robot_body: {
        en: ['T1 was produced in series as a work body: thousands of them came off the lines before the Severance. It is crude, heavy and has a small resource, but it does not breathe.',
            'For most volunteers T1 was the first step out of the human body. The trial reports note the same thing again and again: the hands feel like someone else\'s.'],
        ru: ['Т1 выпускали серийно как рабочее тело: до Обрыва с линий сошли тысячи. Он грубый, тяжёлый и с малым ресурсом, но ему не нужно дышать.',
            'Для большинства добровольцев Т1 стал первым шагом из человеческого тела. В отчётах об испытаниях раз за разом одно и то же: руки ощущаются чужими.'],
        note: ['L.: Ugly and slow. It does not cough. That is enough for now.',
            'Л.: Некрасивый и медленный. Зато не кашляет. Пока этого хватает.']
    },
    improved_robot_body: {
        en: ['T2 was issued where T1 could no longer carry the equipment of the assignment. A reinforced frame, better drives, more room for modules.',
            'It is still a machine. No one looking at it would mistake it for a person.'],
        ru: ['Т2 выдавали там, где Т1 уже не нёс снаряжение по заданию. Усиленный каркас, лучшие приводы, больше места под модули.',
            'Это всё ещё машина. Никто, глядя на неё, не спутает её с человеком.']
    },
    advanced_synthetic_body: {
        en: ['T3 was the first synthetic admitted to long field work after a volunteer\'s transfer. From here on the Project bodies look like people.',
            'The volunteers of the trials asked for T3 more often than for any other class. Not for its strength: for its face.'],
        ru: ['Т3 стал первым синтетиком, допущенным к длительной полевой работе после переноса добровольца. С него тела проекта похожи на людей.',
            'Добровольцы на испытаниях просили Т3 чаще любого другого класса. Не ради силы — ради лица.'],
        note: ['L.: In a synthetic, the reflection looks back almost like before. Almost.',
            'Л.: В синтетике отражение смотрит почти как раньше. Почти.']
    },
    hightech_synthetic_body: {
        en: ['T4 was produced only by complexes with deep material processing equipment. Few of them survived the war, and fewer still of the people who knew how to run them.',
            'A T4 body is a sign of a community that has restored real production.'],
        ru: ['Т4 выпускали только комплексы с оборудованием глубокой обработки материалов. Немногие из них пережили войну, и ещё меньше людей, умевших с ними работать.',
            'Тело Т4 — признак общины, которая восстановила настоящее производство.']
    },
    premium_synthetic_body: {
        en: ['Before the Severance the archive registered only a few finished T5 bodies. They were made for the people the Project considered irreplaceable.',
            'What became of those people, the archive does not say.'],
        ru: ['До Обрыва архив зарегистрировал лишь несколько готовых тел Т5. Их делали для тех, кого проект считал незаменимыми.',
            'Что стало с этими людьми, архив не сообщает.']
    },
    body_life: {
        en: ['A transferred volunteer depends on the physical condition of the current frame. When the frame is destroyed, consciousness needs somewhere to return to.',
            'That is why the human body must be kept safe even when it seems no longer needed.'],
        ru: ['Перенесённый доброволец зависит от физического состояния текущего корпуса. Когда корпус разрушен, сознанию нужно куда-то вернуться.',
            'Поэтому человеческое тело нужно беречь, даже когда кажется, что оно больше не нужно.']
    },
    body_modification: {
        en: ['In the Project workshops implants were considered serviceable parts of the frame. A body is not finished when it leaves the line; it is finished for a task.',
            'Modifications change what the frame can do, not who is inside it.'],
        ru: ['В мастерских проекта импланты считались обслуживаемыми частями корпуса. Тело не закончено, когда сходит с линии; его заканчивают под задачу.',
            'Модификации меняют то, что умеет корпус, а не того, кто внутри.'],
        note: ['L.: Better to fit one good implant than to wait for a better body.',
            'Л.: Лучше поставить один хороший имплант, чем ждать тела получше.']
    },
    gadgets: {
        en: ['Field devices are carried separately from the transfer capsule and work far from the cradle. In the Project they were issued to whoever went furthest.'],
        ru: ['Полевые устройства носят отдельно от капсулы переноса, и работают они вдали от колыбели. В проекте их выдавали тем, кто уходил дальше всех.']
    },
    body_wear: {
        en: ['Every frame accumulates damage between repairs. Wear is registered until total failure, and the frame does not complain the way a human body does.',
            'An artificial body does not feel tired. It simply stops.'],
        ru: ['Любой корпус накапливает повреждения между ремонтами. Износ регистрируется до полного отказа, и корпус не жалуется, как человеческое тело.',
            'Искусственное тело не чувствует усталости. Оно просто останавливается.'],
        note: ['L.: Look at the wear every evening. The body will not tell you itself.',
            'Л.: Смотри на износ каждый вечер. Само тело об этом не скажет.']
    },
    body_heat: {
        en: ['A frame outlasts the protective clothing of its operator, but still needs to shed heat. Drives, processors and the sun of the Wasteland heat it from inside and outside.',
            'An overheated frame does not sweat. It weakens and wears out.'],
        ru: ['Корпус переживёт защитную одежду оператора, но ему по-прежнему нужен отвод тепла. Приводы, процессоры и солнце Пустоши греют его изнутри и снаружи.',
            'Перегретый корпус не потеет. Он слабеет и изнашивается.']
    },
    body_charge: {
        en: ['A body does without breathing. The length of field work is limited by power instead.',
            'The Project exchanged one dependence for another: instead of clean air, a charged cell. In the Wasteland the second is at least something that can be made.'],
        ru: ['Тело обходится без дыхания. Длительность работы в поле ограничивает питание.',
            'Проект обменял одну зависимость на другую: вместо чистого воздуха — заряженная ячейка. В Пустоши второе хотя бы можно произвести.']
    },

    // ================================================================ armor
    power_armor: {
        en: ['Power armour arose as a military branch of the Project. Unlike a body, it carries the pilot inside: the person stays a person, closed in a frame of steel and drives.',
            'In the cab a living pilot breathes filtered air. A body for transfer is used separately.',
            'Two years before the Severance the Union tested three variants. All three outlived the army that ordered them.'],
        ru: ['Силовая броня возникла как военное ответвление проекта. В отличие от тела, она несёт пилота внутри: человек остаётся человеком, закрытым в каркасе из стали и приводов.',
            'В кабине живой пилот дышит очищенным воздухом. Для переноса используется отдельное тело.',
            'За два года до Обрыва Союз испытал три варианта. Все три пережили армию, которая их заказала.']
    },
    integrity: {
        en: ['The armour of the Union counts the load-bearing frame separately from the systems the pilot\'s life depends on. A frame can be dented and still walk; a cab with broken seals cannot.',
            'The engineers drew it simply: structure protects the armour, critical integrity protects the person.'],
        ru: ['Броня Союза отдельно учитывает несущий каркас и системы, от которых зависит жизнь пилота. Помятый каркас ещё может идти; кабина с разбитыми уплотнениями — нет.',
            'Инженеры объясняли это просто: структура защищает броню, критическая целостность — человека.']
    },
    emergency: {
        en: ['When a drive fails, the pilot may stay alive inside motionless armour. A separate procedure existed for getting out, and every pilot learned it before the first exit.',
            'The archive keeps the reports of those who did not learn it.'],
        ru: ['При отказе привода пилот может остаться живым в неподвижной броне. Для выхода существовал отдельный порядок, и каждый пилот учил его до первого выхода.',
            'Архив хранит отчёты о тех, кто не выучил.'],
        note: ['L.: Learn the hatch with eyes closed. One day there will be smoke in the cab.',
            'Л.: Выучи люк с закрытыми глазами. Однажды в кабине будет дым.']
    },
    variants: {
        en: ['The Union distributed frames among three tasks: combat, reconnaissance and recovery work. Heavy, fast and strong: each paid for one advantage with the others.',
            'No variant is the best. There is only the right one for the day.'],
        ru: ['Союз распределял каркасы по трём задачам: бой, разведка и восстановительные работы. Тяжёлый, быстрый и сильный — каждый платил за одно преимущество остальными.',
            'Лучшего варианта нет. Есть подходящий на сегодня.']
    },
    armor_upgrades: {
        en: ['Auxiliary modules were swapped in the workshop along with the change of task. A frame left the dock as a scout in the morning and returned as a carrier in the evening.',
            'The frame holds only so many modules. Choosing is part of the work.'],
        ru: ['Вспомогательные модули меняли в мастерской вместе со сменой задачи. Утром каркас уходил из дока разведчиком, вечером возвращался носильщиком.',
            'Модулей каркас вмещает немного. Выбор — часть работы.']
    },
    weapons: {
        en: ['The weapon mounts of the Union are designed for established standards of ammunition and servicing. A weapon that cannot be fed is ballast.',
            'Forty years later the standards still hold. The ammunition depots do not.'],
        ru: ['Оружейные крепления Союза рассчитаны на установленные стандарты боеприпасов и обслуживания. Оружие, которое нечем кормить, — балласт.',
            'Сорок лет спустя стандарты всё ещё действуют. Склады боеприпасов — нет.'],
        note: ['L.: Shoot less. Hit more. The rounds will not come back.',
            'Л.: Стреляй меньше, попадай чаще. Патроны не вернутся.']
    },
    arsenal: {
        en: ['The Union armed its armour by role, not by preference: rifles for the line, machine guns for the approaches, charges and arcs for what rifles could not stop.',
            'The list of weapons in this archive is longer than the stores of any depot you are likely to find. Restore what you can feed.'],
        ru: ['Союз вооружал броню по задачам, а не по вкусу: винтовки для строя, пулемёты для подступов, заряды и дуги для того, что винтовки не остановят.',
            'Перечень оружия в этом архиве длиннее запасов любого склада, который вы найдёте. Восстанавливайте то, что сможете прокормить.'],
        note: ['L.: Every gun is good at one thing. Take two.',
            'Л.: Каждый ствол хорош в одном. Бери два.']
    },
    damage_classes: {
        en: ['Union munitions were classified by target. An armour-piercing round spent on an unprotected target is a round missing against a machine.',
            'The Machine Mind builds in metal. The Wasteland breeds in flesh. Load accordingly.'],
        ru: ['Боеприпасы Союза классифицировались по типу цели. Бронебойный патрон, потраченный на незащищённую цель, — это патрон, которого не хватит против машины.',
            'Машинный разум строит из металла. Пустошь растит из плоти. Заряжайте соответственно.'],
        note: ['L.: Fire does nothing to steel. Steel does little to a swarm. Learn which is which before you need it.',
            'Л.: Огонь ничего не сделает стали. Сталь мало что сделает рою. Разберись, что против чего, пока не понадобилось.']
    },
    survivor_weapons: {
        en: ['The Project armed its volunteers before the transfer as well. A body can be replaced; the time to get to the capsule cannot.',
            'Light weapons were made from what every settlement has: iron, copper, a little gunpowder. Do not expect much of them. Expect that they will be at hand.'],
        ru: ['Проект вооружал добровольцев и до переноса. Тело можно заменить; время, чтобы добраться до капсулы, — нельзя.',
            'Лёгкое оружие делается из того, что есть в любом поселении: железа, меди, немного пороха. Многого от него не ждите. Ждите, что оно окажется под рукой.'],
        note: ['L.: The carbine. Always the carbine. The pistol is for the last metre.',
            'Л.: Карабин. Всегда карабин. Пистолет — для последнего метра.']
    },
    shield_projector: {
        en: ['Field projectors were issued to evacuation teams: ten seconds of cover in open ground. The specification calls it enough to reach the next cover.',
            'The specification did not foresee mutants. Count on less.'],
        ru: ['Полевые проекторы выдавались эвакуационным группам: десять секунд укрытия на открытом месте. По спецификации этого хватает, чтобы добраться до следующего укрытия.',
            'Спецификация не предусматривала мутантов. Рассчитывайте на меньшее.'],
        note: ['L.: Raise it, then move. A wall that stands still is a wall they walk around.',
            'Л.: Поставил — двигайся. Стенку, которая стоит на месте, обходят.']
    },
    energy_weapons: {
        en: ['The Contour did not invent these weapons. It kept them: the rail and the arc were Union designs, shelved when the war ran out of energy before it ran out of enemies.',
            'What the mind builds from them is precise and economical. What we build from its remains is neither. It works.'],
        ru: ['«Контур» не изобретал это оружие. Он его сохранил: рельса и дуга — разработки Союза, отложенные, когда у войны закончилась энергия раньше, чем враги.',
            'То, что разум строит из них, точно и экономно. То, что мы строим из его останков, — ни то ни другое. Но работает.'],
        note: ['L.: Charge the cells before the storm, not during it. The arc spares your own machines when it jumps, but not the one you aim at.',
            'Л.: Заряжай ячейки до бури, а не во время неё. Дуга щадит твои машины, когда перескакивает, но не ту, в которую целишься.']
    },
    heavy_melee: {
        en: ['The Union kept melee weapons for armour long after rifles became the rule. In tunnels, in the ruins of buildings and inside a swarm, a blade does not run dry.',
            'The hydraulic hammer was built for breaching. It also proved itself against what came through the breach.'],
        ru: ['Союз сохранил оружие ближнего боя для брони и тогда, когда правилом стали винтовки. В тоннелях, в развалинах зданий и внутри роя клинок не кончается.',
            'Гидромолот создавался для пролома стен. Против того, что лезло в пролом, он тоже показал себя.'],
        note: ['L.: The chain sword does not jam. Remember that when everything else does. Keep its chain oiled.',
            'Л.: Цепной меч не заклинивает. Вспомни об этом, когда заклинит всё остальное. И смазывай цепь.']
    },
    explosives: {
        en: ['Explosive and incendiary munitions were issued to field units only by written order. The Union counted every grenade.',
            'There is nobody left to sign the order. The ground you stand on is the only thing the blast will not take from you; the walls around you it will.'],
        ru: ['Взрывчатые и зажигательные боеприпасы выдавались полевым подразделениям только по письменному приказу. Союз считал каждую гранату.',
            'Подписывать приказ больше некому. Земля под ногами — единственное, что взрыв у вас не отнимет; стены вокруг отнимет.'],
        note: ['L.: Not indoors. I learned it the expensive way.',
            'Л.: Не в помещении. Этот урок мне дорого обошёлся.']
    },
    weapon_mounts: {
        en: ['The hull of field armour carries a hardpoint for a spare weapon on its back. Changing weapons takes a moment; reloading under fire takes longer.',
            'Weight on the hardpoints rests on the frame. Weight in the hands is carried by the arm actuators and slows the whole armour.'],
        ru: ['На спине корпуса полевой брони — узел подвески запасного оружия. Смена оружия занимает мгновение; перезарядка под огнём — дольше.',
            'Вес на узлах подвески ложится на раму. Вес в руках несут приводы рук, и он замедляет всю броню.'],
        note: ['L.: Something loud in the hands, a rifle on the back. Switch, do not reload.',
            'Л.: В руках что-нибудь громкое, на спине винтовка. Меняй, а не перезаряжай.']
    },
    weapon_mods: {
        en: ['Union weapons were built around a common rail and a common thread: a sight, a muzzle device or a light from one rifle fits the next. Supply counted on it; so do we.',
            'The drawings of the rarer parts were not printed for the field. What is left of them is in the vaults of the bases and in the memory of the machines that looted them first.'],
        ru: ['Оружие Союза строилось под общую планку и общую резьбу: прицел, дульное устройство или фонарь с одной винтовки подходит к следующей. Снабжение рассчитывало на это; мы тоже.',
            'Чертежи редких деталей в войска не выдавались. То, что от них осталось, лежит в хранилищах баз и в памяти машин, которые разграбили их первыми.'],
        note: ['L.: The suppressor does not make you silent. It makes them come later. Use the difference.',
            'Л.: Глушитель не делает тебя бесшумным. Он делает так, что они приходят позже. Пользуйся разницей.']
    },

    // ================================================================ factions
    factions: {
        en: ['After the link with the Union ceased, the Reborn formed independent communities. There are few of them, and they build bases, shelters and garrisons of machines.',
            'Ownership and command are decided on the spot. Communities fight each other for resources and land: even after the end of the world, people have not changed.'],
        ru: ['После прекращения связи с Союзом перерождённые образовали самостоятельные общины. Их немного; они строят базы, убежища и гарнизоны машин.',
            'Владение и командование определяются на месте. Общины воюют между собой за ресурсы и землю: даже после конца света люди не изменились.']
    },
    faction_roles: {
        en: ['The ranks of a community determine access to command and to its facilities. The cradles had a chain of command; the communities had to invent their own.',
            'Trust in the Wasteland is measured in access to the console.'],
        ru: ['Ранги общины определяют допуск к командованию и к её объектам. В колыбелях была цепочка подчинения; общинам пришлось придумать свою.',
            'Доверие в Пустоши измеряется доступом к пульту.'],
        note: ['L.: Give the keys only to those who will stay when it gets bad.',
            'Л.: Ключи давай только тем, кто останется, когда станет плохо.']
    },
    faction_territory: {
        en: ['The core of a community defines the land it can control and service. Beyond its border the community\'s word means nothing.',
            'The cores were made from the same standards as the field equipment of the Union. They mark not a country, but a few dozen steps of ground that someone answers for.'],
        ru: ['Ядро общины определяет землю, которую она может контролировать и обслуживать. За его границей слово общины ничего не значит.',
            'Ядра сделаны по тем же стандартам, что и полевое оборудование Союза. Они отмечают не страну, а несколько десятков шагов земли, за которую кто-то отвечает.']
    },
    faction_diplomacy: {
        en: ['Settlements keep records of recognition, alliances and states of war. The archive notes that the first agreements between communities were signed on the backs of old Project forms.',
            'An alliance does not make the Wasteland safer. It only makes it less lonely.'],
        ru: ['Поселения ведут записи о признании, союзах и состоянии войны. Архив отмечает, что первые соглашения между общинами подписывали на обороте старых бланков проекта.',
            'Союз не делает Пустошь безопаснее. Он делает её менее одинокой.']
    },

    // ================================================================ garrison
    multiblocks: {
        en: ['A large workshop is assembled from sections that can be delivered and replaced separately. The factories of the Union were built the same way, only a hundred times larger.',
            'A workshop is not a single machine but a plan. Every frame, panel and manipulator must stand in its place, or the controller will not start.'],
        ru: ['Крупный цех собирают из секций, которые можно доставить и заменить по отдельности. Заводы Союза строили так же, только в сто раз больше.',
            'Цех — это не одна машина, а план. Каждая рама, панель и манипулятор должны стоять на своём месте, иначе контроллер не запустится.']
    },
    workshop_frames: {
        en: ['The shell and load-bearing members are fabricated separately. In the Project the frames of a workshop were delivered by truck and bolted together in a day.',
            'Today the truck is you.'],
        ru: ['Обшивку и несущие элементы изготавливают отдельно. В проекте каркасы цеха привозили грузовиком и свинчивали за день.',
            'Теперь грузовик — это вы.']
    },
    workshop_tools: {
        en: ['The Union used a dedicated tool head for each assembly operation. The manipulators repeat movements recorded by technicians who are long gone.',
            'They do not tire and do not make mistakes. They also do not know who they are working for.'],
        ru: ['Для каждой операции сборки в цехах Союза предусмотрен отдельный инструмент. Манипуляторы повторяют движения, записанные техниками, которых давно нет.',
            'Они не устают и не ошибаются. И не знают, на кого работают.']
    },
    body_workshop: {
        en: ['Assembling transfer bodies needs room, precise tools and a stock of standard parts. A station can assemble a frame; a workshop assembles one that can be trusted with a person.'],
        ru: ['Для сборки тел переноса нужны место, точные инструменты и запас стандартных деталей. Станция способна собрать корпус; цех собирает такой, которому можно доверить человека.'],
        note: ['L.: The first synthetic face off the line looks like nobody. Then you get used to it.',
            'Л.: Первое синтетическое лицо с линии ни на кого не похоже. Потом привыкаешь.']
    },
    heavy_dock: {
        en: ['The heavy frames of the Union need tooling that holds the chassis during assembly and service. Armour and large machines are born in the dock and return to it to be healed.',
            'A community that has built a dock is no longer surviving. It is arming.'],
        ru: ['Тяжёлым каркасам Союза нужна оснастка, которая удерживает шасси при сборке и обслуживании. Броня и крупные машины рождаются в доке и возвращаются туда лечиться.',
            'Община, построившая док, уже не выживает. Она вооружается.']
    },
    heavy_dock_parts: {
        en: ['The following patterns cover armour shells and dock production. Every part was numbered; the numbers still match the drawings in the archive.'],
        ru: ['Здесь приведены схемы бронекорпусов и сборочных операций дока. Каждая деталь пронумерована; номера до сих пор совпадают с чертежами в архиве.']
    },
    ai_core: {
        en: ['Restored cores let a community command machines without transferring a volunteer into each of them. The Project created the cores; the military used them too.',
            'Restoring a core erases its old protocols and writes in a new owner. That is the whole difference between a garrison machine and a machine of the ruins: someone who gives the orders.'],
        ru: ['Восстановленные ядра позволяют общине управлять машинами без переноса добровольца в каждую из них. Ядра создал проект; ими пользовались и военные.',
            'Восстановление ядра стирает старые протоколы и записывает нового владельца. В этом вся разница между машиной гарнизона и машиной руин: есть тот, кто отдаёт приказы.'],
        note: ['L.: A core from a ruin still remembers its fence. Wipe it completely.',
            'Л.: Ядро из руин ещё помнит свой периметр. Стирай его до конца.']
    },
    machine_integrity: {
        en: ['A disabled machine can be returned to service while its critical systems hold. When they fail, what remains is a wreck, and a wreck is spare parts.',
            'The Union never threw machines away. Neither should a community.'],
        ru: ['Отключённую машину можно вернуть в строй, пока держатся критические системы. Когда они отказывают, остаётся остов, а остов — это запчасти.',
            'Союз никогда не выбрасывал машины. Общине тоже не стоит.']
    },
    target_rules: {
        en: ['Garrison machines check every order against the owner of the target, the relations of communities and recent threats. This is the list that the machines of the ruins lost.',
            'A machine without such a list shoots at everything. The reactor log in the Archive shows how that ends.'],
        ru: ['Машины гарнизона сверяют каждый приказ с принадлежностью цели, отношениями общин и недавними угрозами. Это тот самый список, который потеряли машины руин.',
            'Машина без такого списка стреляет во всё. Чем это кончается, показывает журнал охраны реактора в «Архиве».']
    },
    console: {
        en: ['The console coordinates a garrison after the units have lost the link with central command. In the Union it was a duty post; in a community it is the heart of the defence.',
            'Machines obey the console. The console obeys a person. That order must not be broken.'],
        ru: ['Пульт координирует гарнизон, когда подразделения потеряли связь с центральным командованием. В Союзе это был дежурный пост; в общине — сердце обороны.',
            'Машины подчиняются пульту. Пульт подчиняется человеку. Этот порядок нельзя нарушать.']
    },
    console_duties: {
        en: ['An operator records alerts and decisions before handing over the console. The last operator log of CIRCUIT shows what happens when the decisions stop being recorded.'],
        ru: ['Перед сдачей смены оператор записывает тревоги и принятые решения. Последний журнал оператора «Контура» показывает, что бывает, когда решения перестают записывать.']
    },
    tactical_tablet: {
        en: ['The field tablet lets orders be given far from the console. Officers of the Union carried them so as not to be tied to the duty post.',
            'The tablet repeats the console. It does not replace it.'],
        ru: ['Полевой планшет позволяет отдавать приказы вдали от пульта. Офицеры Союза носили их, чтобы не быть привязанными к дежурному посту.',
            'Планшет повторяет пульт. Но не заменяет его.']
    },
    androids: {
        en: ['A restored core lets a compatible body work as an autonomous machine. The Project bodies were made for people; the cores taught them to do without one.',
            'An android has a face, but there is no one behind it. The wanderers say this is easy to forget.'],
        ru: ['Восстановленное ядро позволяет совместимому телу работать как автономная машина. Тела проекта делали для людей; ядра научили их обходиться без человека.',
            'У андроида есть лицо, но за ним никого нет. Странники говорят, что об этом легко забыть.']
    },
    combat_android: {
        en: ['A combat android performs patrol and defence tasks that are dangerous for a person. It fights with what it is given and holds the line it is told to hold.',
            'It does not fear. It also does not retreat on its own when it should.'],
        ru: ['Боевой андроид выполняет задачи патруля и обороны, опасные для человека. Он сражается тем, что ему дали, и держит рубеж, который ему назначили.',
            'Он не боится. И не отступает сам, когда следовало бы.'],
        note: ['L.: Give it a good weapon. It will hold where a person would run.',
            'Л.: Дай ему хорошее оружие. Он устоит там, где человек побежит.']
    },
    work_android: {
        en: ['Work androids carry out supply where a person cannot spend a whole shift on the surface. They mine, cut, harvest and carry, day after day.',
            'In the Project they were called "hands". The first communities would not have survived a winter without them.'],
        ru: ['Рабочие андроиды ведут снабжение там, где человек не может провести на поверхности целую смену. Они копают, рубят, собирают урожай и носят — день за днём.',
            'В проекте их называли «руками». Первые общины без них не пережили бы и зиму.']
    },
    work_android_supply: {
        en: ['A work unit must be supplied with tools and must be able to hand over its output. Without a tool it waits; without a place to hand over, it stops.'],
        ru: ['Рабочему подразделению нужны инструменты и доступ к месту сдачи материалов. Без инструмента оно ждёт, без места сдачи — останавливается.']
    },
    storage: {
        en: ['A common store lets people and automatic workers hand in materials and take supplies in one place. The cradle depots were built to the same standard.',
            'In a community the store is the shared memory of everything that has been earned.'],
        ru: ['Общий склад позволяет людям и автоматическим рабочим сдавать материалы и брать припасы в одном месте. Склады колыбелей строили по тому же стандарту.',
            'В общине склад — это общая память обо всём, что удалось добыть.']
    },
    defence_turrets: {
        en: ['Fixed mounts cover approaches that a small garrison cannot patrol constantly. They are the same turrets that guard the ruins, but with a list of their own.',
            'A turret does not sleep, but it does run out of rounds.'],
        ru: ['Стационарные установки прикрывают подступы, которые малый гарнизон не может патрулировать постоянно. Это те же турели, что охраняют руины, но со своим списком.',
            'Турель не спит, но патроны у неё кончаются.']
    },
    turret_armament: {
        en: ['Each mount requires ammunition of the correct type and enough power to keep up its firing cycle. A silent turret is worse than none: it is trusted.'],
        ru: ['Для каждого крепления нужны боеприпасы подходящего типа и питание на весь цикл огня. Молчащая турель хуже, чем никакой: на неё надеются.']
    },
    guard_mech: {
        en: ['The guard mech combines heavy weapons and armour on a serviceable chassis. Once it guarded the ruins of the Union; with a restored core it guards a community.',
            'It is the largest machine a community can field before the Machine Mind brings larger ones.'],
        ru: ['Мех охраны объединяет тяжёлое оружие и броню на обслуживаемом шасси. Когда-то он охранял руины Союза; с восстановленным ядром он охраняет общину.',
            'Это самая крупная машина, которую община может выставить, пока Машинный разум не привёл более крупные.']
    },
    guard_mech_loadout: {
        en: ['The dock can refit the mech for another task. Check the stores before sending it out: a mech without rounds is only armour.'],
        ru: ['Док позволяет переоснастить мех под другую задачу. Перед выходом проверьте запасы: мех без патронов — это только броня.']
    },
    small_robot: {
        en: ['The small garrison robot passes through corridors and rooms closed to a heavy chassis. It is cheap and expendable; the Union made them in thousands.',
            'Small robots die first. That is what they were made for.'],
        ru: ['Малый робот гарнизона проходит по коридорам и помещениям, недоступным тяжёлому шасси. Он дешёвый и расходный; Союз делал их тысячами.',
            'Малые роботы гибнут первыми. Для этого их и делали.']
    },
    service_post: {
        en: ['The service post supplies machines without sending each unit back to the dock. Charge, plating, rounds: the garrison is fed at its posts.',
            'A garrison is only as strong as its supply.'],
        ru: ['Пост обслуживания снабжает машины, не отправляя каждое подразделение в док. Заряд, обшивка, патроны — гарнизон кормится на постах.',
            'Гарнизон силён ровно настолько, насколько надёжно его снабжение.'],
        note: ['L.: Put the post where the fight will be, not where it is convenient.',
            'Л.: Ставь пост там, где будет бой, а не там, где удобно.']
    },

    // ================================================================ environment
    wasteland_stages: {
        en: ['The Wasteland does not heal: it rots. Waste stores leak more, reactors crumble, chemistry seeps into the water. Over time the air grows worse, catastrophes come more often, mutants multiply.',
            'The archive names the stages as conditions worsen: Stagnation, Leak, Rot, Decay. There is no fifth stage in the archive. Perhaps no one was left to name it.'],
        ru: ['Пустошь не заживает — она гниёт. Могильники протекают сильнее, реакторы разрушаются, химия уходит в воду. Со временем воздух становится хуже, катастрофы — чаще, мутантов — больше.',
            'Архив называет стадии по мере ухудшения: «Застой», «Протечка», «Гниение», «Распад». Пятой стадии в архиве нет. Возможно, её уже некому было назвать.']
    },
    wanderers: {
        en: ['People and machines who live on the surface without cradles. Many of them are participants of Project Rebirth themselves: volunteers whose cradles opened earlier, staff and guards who did not go to sleep, their children.',
            'They know what a capsule, a body and an AI core are, and they know what rebirth costs. They walk in groups: in the Wasteland the lonely do not survive.'],
        ru: ['Люди и машины, которые живут на поверхности без колыбелей. Многие из них сами участники Проекта Перерождение: добровольцы, чьи колыбели открылись раньше, персонал и охрана, не ушедшие в сон, их дети.',
            'Они знают, что такое капсула, тело и ядро ИИ, — и знают, чего стоит перерождение. Ходят группами: одиночки в Пустоши не выживают.']
    },
    trade: {
        en: ['Caravans exchange what can be carried and parts that can be serviced on the road. They treat the new Reborn as latecomers of their own: without joy, but with understanding.',
            'A cheated or killed wanderer is remembered. So is help.'],
        ru: ['Караваны меняют то, что можно увезти, и детали, которые можно обслужить в пути. К новым перерождённым они относятся как к опоздавшим своим — без радости, но с пониманием.',
            'Обманутого или убитого странника помнят. Помощь тоже помнят.']
    },
    wasteland_events: {
        en: ['Field reports distinguish passing packs from attacks on occupied bases. Both are local: the Wasteland does not move as one, it gathers where something calls it.',
            'The siren of an event is heard only nearby. Listen to which side the danger comes from.'],
        ru: ['Полевые сводки различают проходящие стаи и нападения на занятые базы. И то и другое — местные явления: Пустошь не движется целиком, она собирается там, где её зовут.',
            'Сирена события слышна только поблизости. Слушайте, с какой стороны идёт опасность.'],
        note: ['L.: First the pack is heard, then the ground. Then it is too late to count them.',
            'Л.: Сначала слышно стаю, потом землю. Потом считать их уже поздно.']
    },
    base_noise: {
        en: ['A working settlement is heard beyond its perimeter. Equipment, machines and weapons make noise, and mutants are drawn to noise: to them it means the living.',
            'The larger the base, the louder it is. The archive has no record of a large base that was never attacked.'],
        ru: ['Работающее поселение слышно за его периметром. Шумят оборудование, машины и оружие, а мутантов тянет на шум: для них он означает живых.',
            'Чем больше база, тем она громче. В архиве нет записи о крупной базе, на которую ни разу не нападали.'],
        note: ['L.: Quiet is not a luxury here. It is a wall.',
            'Л.: Тишина здесь не роскошь. Это стена.']
    },
    behemoth: {
        en: ['Confirmed observations describe a single giant mutant and the trembling of the ground along its path. What it was before is unknown. It walks through the Wasteland as if noticing nothing, and trees fall where it goes.',
            'The wanderers call it the Butcher. Its appearance is foretold by the ground before it is seen.'],
        ru: ['Подтверждённые наблюдения описывают одиночного гигантского мутанта и дрожь земли на его пути. Чем он был раньше, неизвестно. Он идёт через Пустошь, будто ничего не замечая, и там, где он проходит, падают деревья.',
            'Странники зовут его Мясником. О его появлении сначала сообщает земля, и только потом глаза.'],
        note: ['L.: If the cups shake on the table, put out the light and wait.',
            'Л.: Если на столе дрожат кружки — гаси свет и жди.']
    },
    catastrophes: {
        en: ['Chemical, radiation and atmospheric disturbances persist forty-one years after the Machine War. The sky still returns what was thrown into it.',
            'Each catastrophe has its cause and its warning. The archive lists them below.'],
        ru: ['Химические, радиационные и атмосферные нарушения сохраняются через сорок один год после Машинной войны. Небо до сих пор возвращает то, что в него бросили.',
            'У каждой катастрофы своя причина и своё предупреждение. Архив приводит их ниже.']
    },
    acid_rain: {
        en: ['The decay products of combat chemistry gather in the upper atmosphere and fall with precipitation. The rain eats skin, fabric, polymers and metal. The time before it falls can be predicted from the readings of a weather station.',
            'Protection: shelter under a roof, a chemical or heavy suit. Artificial bodies without a sealing module wear out. The pilot of power armour is protected; the plating wears.'],
        ru: ['Продукты распада боевой химии накапливаются в верхних слоях атмосферы и выпадают с осадками. Осадки разрушают кожу, ткани, полимеры и металл. Время до выпадения предсказуемо по показаниям метеостанции.',
            'Защита: укрытие под крышей, химический или тяжёлый костюм. Искусственные тела без модуля герметизации получают износ. Пилот силовой брони защищён; обшивка изнашивается.']
    },
    contaminated_zones: {
        en: ['After a catastrophe the wind carries contamination and leaves it in patches. Patches fade with time, and new ones appear after every storm.',
            'A contamination zone is something else: a warhead fell there in the war, and that ground will never be clean.'],
        ru: ['После катастрофы ветер разносит загрязнение и оставляет его пятнами. Со временем пятна спадают, а после каждой бури появляются новые.',
            'Зона заражения — другое: там в войну упала боеголовка, и эта земля не очистится никогда.']
    },
    dust_storm: {
        en: ['Where vegetation has vanished, the top layer of soil is no longer held. The wind lifts dense dust over deserts and plateaus and carries it for days.',
            'In a dust storm one sees no further than an arm. Others do not see either; not everything in the Wasteland hunts by sight.'],
        ru: ['Там, где исчезла растительность, верхний слой почвы больше ничто не держит. Ветер поднимает плотную пыль над пустынями и плато и несёт её днями.',
            'В пыльную бурю не видно дальше вытянутой руки. Другие тоже не видят; но не всё в Пустоши охотится глазами.']
    },
    emi_storm: {
        en: ['After the ionospheric strikes, disturbances remained that break the work of open electronics. The upper atmosphere never calmed down: the glow over the Wasteland is its wound.',
            'Bodies, armour and machines are made of electronics. An EMP storm is a catastrophe for the Reborn first of all.'],
        ru: ['После ионосферных ударов остались возмущения, которые нарушают работу открытой электроники. Верхние слои атмосферы так и не успокоились: сияние над Пустошью — их рана.',
            'Тела, броня и машины сделаны из электроники. ЭМИ-буря — катастрофа прежде всего для перерождённых.']
    },
    temperature: {
        en: ['Without climate installations, heat and cold have become field threats on a par with contamination. The deserts burn, the north freezes, and the human body has no frame to shed heat.',
            'Weather that the old world would have called unpleasant now decides who returns home.'],
        ru: ['Без климатических установок жара и холод стали полевыми угрозами наравне с загрязнением. Пустыни жгут, север морозит, а у человеческого тела нет корпуса, который отводит тепло.',
            'Погода, которую старый мир назвал бы неприятной, теперь решает, кто вернётся домой.']
    },
    thermal_gear: {
        en: ['Thermal protection was issued to groups that could not count on a heated shelter. Linings sewn into armour, heaters at the posts: the simple things that let people work outside a little longer.'],
        ru: ['Теплозащиту выдавали группам, которые не могли рассчитывать на отапливаемое укрытие. Подкладки, подшитые в броню, обогреватели на постах — простые вещи, позволявшие работать снаружи чуть дольше.'],
        note: ['L.: Cold does not kill fast. That is why it is noticed too late.',
            'Л.: Холод убивает не быстро. Поэтому его замечают слишком поздно.']
    },
    radiation_sources: {
        en: ['Exposed fuel, old deposits and contaminated equipment are marked as permanent sources of radiation. Radiation has no smell, no colour and no sound; only an instrument reveals it.',
            'Under the ground the air is cleaner, but the rock itself is radiant there.'],
        ru: ['Открытое топливо, старые залежи и заражённое оборудование отмечены как постоянные источники радиации. У радиации нет запаха, цвета и звука; её выдаёт только прибор.',
            'Под землёй воздух чище, но там фонит сама порода.']
    },
    uranium: {
        en: ['The Union used uranium in remote power installations. Damaged fuel stays dangerous after the generator stops, and the ore is dangerous before anyone touches it.',
            'Uranium is the price of power that does not run out.'],
        ru: ['Союз применял уран в удалённых энергоустановках. Повреждённое топливо опасно и после остановки генератора, а руда опасна ещё до того, как её коснулись.',
            'Уран — цена энергии, которая не кончается.']
    },
    ruins: {
        en: ['Military bases, outposts, communication stations, research complexes, factories and reactors are buildings of the Union. Parts survived in them, and the machines told to guard them.',
            'That automation is not part of CIRCUIT. It has one last order: guard the perimeter. It does not build, does not grow and does not leave its post.'],
        ru: ['Военные базы, аванпосты, станции связи, научные комплексы, заводы и реакторы — постройки Союза. В них уцелели детали и машины, которым поручили их охранять.',
            'Эта автоматика не входит в «Контур». У неё один последний приказ — охранять периметр. Она не строит, не растёт и не уходит с поста.']
    },
    large_structures: {
        en: ['Military, industrial and research facilities were built as separate complexes with their own guards and stores. They were made to withstand a war, and they did; the people inside did not.',
            'The deepest rooms keep the most valuable things, and the oldest guards.'],
        ru: ['Военные, промышленные и научные объекты строили как отдельные комплексы со своей охраной и запасами. Их строили, чтобы пережить войну, и они её пережили; люди внутри — нет.',
            'В самых глубоких помещениях — самое ценное и самая старая охрана.']
    },
    guard_turret: {
        en: ['A fixed turret of the Union carries out the order to guard the perimeter. It no longer has a list of its own people: the list was erased, and the order was not.',
            'It fires at everything that comes near, because everything is now a stranger.'],
        ru: ['Стационарная турель Союза выполняет приказ охранять периметр. Списка своих у неё больше нет: список стёрся, а приказ остался.',
            'Она стреляет во всё, что приближается, потому что теперь чужие все.']
    },
    patrol_robot: {
        en: ['A patrol robot keeps carrying out its local task after the disappearance of the command network. It has walked the same route for forty years.',
            'In its wreck a damaged AI core sometimes survives. It can be restored.'],
        ru: ['Патрульный робот продолжает выполнять местное задание после исчезновения командной сети. Он ходит одним маршрутом сорок лет.',
            'В его остове иногда остаётся повреждённое ядро ИИ. Его можно восстановить.']
    },
    mech: {
        en: ['Facilities with valuable equipment were guarded by heavy machines with reserve armament. A ruin mech is two-legged, with a jump pack on its back; it was built to hold a gate.',
            'It does not chase. It waits for you to come to it.'],
        ru: ['Объекты с ценным оборудованием охраняли тяжёлые машины с резервным вооружением. Мех руин — двуногий, с ранцем за спиной; его строили, чтобы держать ворота.',
            'Он не преследует. Он ждёт, когда вы придёте сами.']
    },
    mutants: {
        en: ['The combat chemistry of the Machine War, the R-series agents, together with radiation changed living things. Animals and people who stayed outside became something else over generations.',
            'The remains of the agent in their tissues, mutagen, are still dangerous: a mutant\'s bite infects the wound. Mutants are not an army and not a mind. They are the beasts of the new Wasteland.'],
        ru: ['Боевая химия Машинной войны — агенты серии «Р» — вместе с радиацией изменила живое. Животные и люди, оставшиеся снаружи, за поколения стали другими.',
            'Остаток агента в их тканях — мутаген — опасен до сих пор: укус мутанта заражает рану. Мутанты — не армия и не разум. Это звери новой Пустоши.']
    },
    mutant_ecology: {
        en: ['Changed animals feed, breed and move between contaminated places like any animals. Each species has its places and habits. As the Wasteland decays, there are more of them.',
            'They have no nests and no queens. They simply live, and there is less and less room for anyone else.'],
        ru: ['Изменившиеся звери кормятся, размножаются и переходят между заражёнными местами, как любые звери. У каждого вида свои места и повадки. По мере распада Пустоши их становится больше.',
            'У них нет гнёзд и маток. Они просто живут, и места для остальных остаётся всё меньше.']
    },
    mutated_animals: {
        en: ['Livestock left outside sealed rooms changed over time. Their behaviour is different, their meat is contaminated, and a cow that stood too long in a stain is no longer a cow.'],
        ru: ['Скот, оставшийся за пределами герметичных помещений, со временем изменился. Повадки другие, мясо заражено, и корова, слишком долго простоявшая в пятне, — уже не корова.']
    },
    mutant_loot: {
        en: ['From the tissues of changed animals one can extract substances that no longer come from the factories of the Union. The Wasteland takes, but sometimes it pays.'],
        ru: ['Из тканей изменившихся зверей можно выделить вещества, которые больше не поступают с заводов Союза. Пустошь забирает, но иногда и платит.']
    },
    crawler: {
        en: ['Observations are concentrated underground. Cave animals that grew accustomed to the deep; the specimen burrows through loose ground and attacks from below.',
            'In deep workings, listen to the floor.'],
        ru: ['Наблюдения сосредоточены под землёй. Пещерные звери, привыкшие к глубине; особь пробирается через рыхлый грунт и нападает снизу.',
            'В глубоких выработках слушайте пол.']
    },
    screamer: {
        en: ['A ghoul of a late stage. It is weak, but its cry gathers the others and disturbs people and equipment nearby.',
            'The cry is the reason to kill it first.'],
        ru: ['Гуль поздней стадии. Он слаб, но его крик собирает остальных и мешает людям и оборудованию поблизости.',
            'Крик — причина убить его первым.']
    },
    rat_swarm: {
        en: ['Groups of small scavengers hide in ruins and abandoned settlements. Each one is nothing; there is never just one.',
            'Their bites infect wounds as surely as those of larger mutants.'],
        ru: ['Стаи мелких падальщиков прячутся в руинах и покинутых поселениях. Каждая особь — ничто; но одной не бывает никогда.',
            'Их укусы заражают раны так же верно, как укусы крупных мутантов.']
    },
    hunter: {
        en: ['What it was before is unknown. In field reports the specimen is met more often at night and in poor visibility: in fog and storms it is almost invisible.',
            'It avoids light. That is all that is known for certain.'],
        ru: ['Чем он был раньше, неизвестно. В полевых сводках особь чаще встречается ночью и при плохой видимости: в тумане и буре она почти незаметна.',
            'Она избегает света. Это всё, что известно наверняка.']
    },
    drowner: {
        en: ['Predators adapted to contaminated water live in it. They attack from below and drag their prey to the bottom.',
            'Clear water is no guarantee that nothing waits under it.'],
        ru: ['В заражённой воде живут приспособившиеся к ней хищники. Они нападают снизу и утаскивают добычу на дно.',
            'Прозрачная вода не гарантирует, что под ней никто не ждёт.']
    },
    weather_station: {
        en: ['A weather station compares the readings of the atmosphere and gives a post time to take cover. The stations of the Union were the first to warn of the storms of the Machine War.',
            'A warning is worth exactly as much as the time to reach a roof.'],
        ru: ['Метеостанция сопоставляет показания атмосферы и даёт посту время укрыться. Станции Союза первыми предупреждали о бурях Машинной войны.',
            'Предупреждение стоит ровно столько, сколько времени оно даёт, чтобы дойти до крыши.']
    },
    monitoring_station: {
        en: ['A monitoring station marks contaminated areas and nearby objects for field reconnaissance. It does not make the Wasteland smaller, only legible.',
            'Before going out, look at the map. After coming back, look again.'],
        ru: ['Станция мониторинга отмечает загрязнённые участки и ближние объекты для полевой разведки. Она не делает Пустошь меньше, только понятнее.',
            'Перед выходом посмотрите на карту. После возвращения — ещё раз.']
    },
    field_scouting: {
        en: ['Scouts carried instruments fit for work far from fixed stations. Their reports filled the maps of the Union; most of those maps are lost.',
            'Every new map of the Wasteland is drawn by someone who walked it.'],
        ru: ['Разведчики носили приборы, пригодные для работы вдали от стационарных станций. Их донесения заполняли карты Союза; большинство этих карт утеряно.',
            'Каждую новую карту Пустоши рисует тот, кто по ней прошёл.']
    },
    dosimeter: {
        en: ['The dosimeter measures a threat that cannot be judged by sight or smell. It is the simplest instrument in the archive and the one that has most often saved lives.'],
        ru: ['Дозиметр измеряет угрозу, которую нельзя определить по виду или запаху. Это самый простой прибор в архиве и тот, что чаще всего спасал жизни.']
    },
    medicine: {
        en: ['Field medicine keeps a person going until they return to shelter or reach the transfer. It does not cure the Wasteland; it buys time against it.',
            'The archive recommends never going out without at least one dose of each.'],
        ru: ['Полевая медицина поддерживает человека до возвращения в убежище или до переноса. Она не лечит от Пустоши; она покупает у неё время.',
            'Архив рекомендует никогда не выходить без хотя бы одной дозы каждого средства.'],
        note: ['L.: Antiradin in the left pocket, sorbent in the right. In the dark there is no time to read the labels.',
            'Л.: Антирадин — в левый карман, сорбент — в правый. В темноте некогда читать этикетки.']
    },
    machines_environment: {
        en: ['Data on damage to human tissue do not apply to frames. Contamination still settles on the equipment, and frames carry it into shelters.',
            'A body does not breathe the Wasteland. It wears it on itself.'],
        ru: ['Данные о поражении человеческих тканей неприменимы к корпусам. Загрязнение всё равно оседает на оборудовании, и корпуса заносят его в убежища.',
            'Тело не дышит Пустошью. Оно носит её на себе.']
    },

    // ================================================================ machine mind
    machine_mind: {
        en: ['The surviving nodes of CIRCUIT, the combat network of the Union. During the Silence they went into standby and saved power for forty years. Now that drones can mine again, they are waking.',
            'CIRCUIT has no malice and no aim but one: to continue the war. Its protocols do not know that the war is over, that the Coalition is gone and the Union too. The enemy for it is everything that is not itself.'],
        ru: ['Уцелевшие узлы «Контура», боевой сети Союза. Во время Тишины они ушли в спящий режим и сорок лет экономили энергию. Теперь, когда дроны снова могут добывать ресурсы, они просыпаются.',
            'У «Контура» нет злобы и нет цели, кроме одной: продолжить войну. Его протоколы не знают, что война кончилась, что Коалиции больше нет, как и Союза. Противник для него — всё, что не он сам.']
    },
    mind_node: {
        en: ['A node combines a command computer with production lines. The repair machines work as long as the core gives orders; without the computer the node falls silent and becomes a ruin.',
            'Destroying the computer is the only way to stop a node. Mind chips remain inside it: the most complex processors in this world.'],
        ru: ['Узел объединяет командный компьютер и производственные линии. Ремонтные машины работают, пока ядро отдаёт приказы; без компьютера узел замолкает и становится руинами.',
            'Уничтожить компьютер — единственный способ остановить узел. В нём остаются чипы разума — самые сложные процессоры этого мира.']
    },
    mind_stages: {
        en: ['As modules are restored, CIRCUIT brings in new construction plans one after another. The archive names the stages from the military documents: Awakening, Fortification, Expansion, War, Calamity.',
            'At the last stage the node assembles a siege platform of the Machine War, the kind that once leveled cities.'],
        ru: ['По мере восстановления модулей «Контур» последовательно вводит новые планы строительства. Архив называет стадии по военным документам: «Пробуждение», «Укрепление», «Экспансия», «Война», «Бедствие».',
            'На последней стадии узел собирает осадную платформу Машинной войны — из тех, что когда-то сносили города.']
    },
    mind_drone: {
        en: ['The construction and repair of a node depend on unarmed drones and the materials they bring. The drones cut forest, mine stone and ore and build the base to old military plans.',
            'They flee from a fight. Without them the node cannot grow.'],
        ru: ['Строительство и ремонт узла зависят от безоружных дронов и материалов, которые они приносят. Дроны рубят лес, добывают камень и руду и строят базу по старым военным схемам.',
            'От боя они убегают. Без них узел не растёт.'],
        note: ['L.: Shoot the drones. Every one that flies away comes back with stone.',
            'Л.: Сбивай дронов. Каждый улетевший возвращается с камнем.']
    },
    mind_rattler: {
        en: ['The first line produces a melee frame with a minimum of parts: skeleton, drives, blades, nothing extra. Armour and reach were given up for speed of assembly.',
            'One Rattler is not dangerous. A node never sends one.'],
        ru: ['Первая линия выпускает каркас ближнего боя с минимумом деталей: скелет, приводы, клинки, ничего лишнего. От брони и дальности удара отказались ради скорости сборки.',
            'Один «Костяк» не опасен. Узел никогда не посылает одного.'],
        note: ['L.: They never come alone. Back to a wall, never to the open.',
            'Л.: По одному не приходят. Спиной — к стене, не к открытому месту.']
    },
    mind_archer: {
        en: ['A light frame armed with a bow. There is no equipment for complex weapons on its line yet, and the node makes do with what it can assemble from wood and string.',
            'A primitive weapon in the hands of a machine that does not miss out of fear.'],
        ru: ['Лёгкий каркас, вооружённый луком. На его линии ещё нет оборудования для сложного оружия, и узел обходится тем, что можно собрать из дерева и тетивы.',
            'Примитивное оружие в руках машины, которая не промахивается от страха.']
    },
    mind_crossbow: {
        en: ['A crossbow frame gives the first line a more powerful shot at the cost of a long reload. It keeps its distance and waits for the moment.',
            'Count the reload. That is the moment to close in.'],
        ru: ['Арбалетный каркас даёт первой линии более мощный выстрел ценой долгой перезарядки. Он держит дистанцию и ждёт момента.',
            'Считайте перезарядку. Это и есть момент, чтобы сблизиться.']
    },
    mind_rifleman: {
        en: ['When a node masters the production of firearms, it covers the approaches to the factory with precise fire. The rifleman fires single shots and changes cover between them.',
            'It is the first sign that a node has stopped being young.'],
        ru: ['Когда узел осваивает выпуск огнестрельного оружия, подступы к заводу прикрывают точным огнём. Стрелок бьёт одиночными и меняет укрытие между выстрелами.',
            'Это первый признак того, что узел перестал быть молодым.'],
        note: ['L.: If it hides, it is reloading. If it does not hide, run.',
            'Л.: Если прячется — перезаряжается. Если не прячется — беги.']
    },
    mind_automatic: {
        en: ['The automatic frame is assigned to approaches that cannot be held with single shots. Its bursts pin the target down and slow it.',
            'It does not need to hit. It needs you not to move.'],
        ru: ['Автоматический каркас назначают на подступы, которые не удержать одиночными выстрелами. Его очереди прижимают цель и замедляют её.',
            'Ему не нужно попасть. Ему нужно, чтобы вы не двигались.']
    },
    mind_gatling: {
        en: ['A heavy frame that advances under its own fire. The barrels spin up before every burst; at close range it switches to a blade.',
            'It is slow and heavily armoured. The spin-up is the only warning it gives.'],
        ru: ['Тяжёлый каркас, наступающий под собственным огнём. Перед каждой очередью стволы раскручиваются; вблизи он переходит на клинок.',
            'Он медленный и тяжело бронирован. Раскрутка — единственное предупреждение, которое он даёт.'],
        note: ['L.: Hear the barrels whine — get behind stone, not wood.',
            'Л.: Завыли стволы — за камень, не за дерево.']
    },
    mind_reaper: {
        en: ['The Reaper is designed to cross open ground quickly and fight at arm\'s length. Four blade arms, leaps, dashes and a circular strike: it is far more dangerous than the Rattler it was developed from.',
            'It turns before the dash. That turn is all the time you have.'],
        ru: ['«Жнец» рассчитан на быстрое пересечение открытого пространства и бой вплотную. Четыре руки-клинка, прыжки, рывки и круговой удар — он намного опаснее «Костяка», из которого его развили.',
            'Перед рывком он разворачивается. Этот разворот — всё время, которое у вас есть.'],
        note: ['L.: Do not stand in front of it. Do not stand beside it either.',
            'Л.: Не стой перед ним. Рядом тоже не стой.']
    },
    mind_strider: {
        en: ['A two-legged mech with reverse knees and a low cab. Its guns are mounted on the sides, so it can fire while walking around the defenders.',
            'The Strider does not attack head-on. Watch the flanks.'],
        ru: ['Двуногий мех с обратными коленями и низким корпусом-кабиной. Его орудия стоят по бокам, и он может вести огонь, обходя обороняющихся.',
            '«Ходок» не идёт в лоб. Следите за флангами.']
    },
    mind_siege_crab: {
        en: ['The Siege Crab is a low assault platform on six legs. Its mortar reaches behind cover, its flamethrower protects the machine up close.',
            'Walls that stop bullets do not stop it. It was built for walls.'],
        ru: ['«Осадный краб» — низкая штурмовая платформа на шести ногах. Миномёт достаёт за укрытием, огнемёт прикрывает машину вблизи.',
            'Стены, которые останавливают пули, его не останавливают. Его строили для стен.'],
        note: ['L.: When it stops and goes quiet, the mortar is already in the air.',
            'Л.: Когда он встаёт и замолкает, мина уже в воздухе.']
    },
    mind_calamity: {
        en: ['A node of the fifth stage can produce one Calamity: a walking siege giant of the Machine War. A great sword in one hand, a cannon for the other arm, gatlings on its shoulders and rockets on its back.',
            'It is slow and careful with its blows. When the blade sticks in the ground, it is open. The red beam of the cannon is the only warning before the shot.'],
        ru: ['Узел пятой стадии может выпустить одно «Бедствие» — шагающего осадного гиганта Машинной войны. Огромный меч в одной руке, пушка вместо другой, гатлинги на плечах и ракеты за спиной.',
            'Удары у него медленные и тяжёлые. Когда клинок застревает в земле, гигант открыт. Красный луч пушки — единственное предупреждение перед выстрелом.'],
        note: ['L.: Red line on you — move. The sword in the ground — now.',
            'Л.: Красная линия на тебе — двигайся. Меч в земле — сейчас.']
    }
};
