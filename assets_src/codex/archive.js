// Transcriptions recovered by PDA-7. Order matches the saved CodexArchive mask: never reorder, only append.
// Each document: [id, en title, ru title, en paragraphs, ru paragraphs]; paragraphs are joined with a blank line.
// Rules (docs/LORE.md, section 9): no real countries, dates or brands; L.'s gender is never shown; the story stays open.
const doc = (id, enTitle, ruTitle, en, ru) => [id, enTitle, ruTitle, en.join('\n\n'), ru.join('\n\n')];

module.exports = [
    doc('archive_order', 'Order No. 1', 'Приказ № 1', [
        'ARCHIVIST · TRANSCRIPT. Dated eight years before the Severance. Copy of the research directorate; classification lifted automatically.',
        '"Research Directorate of the Union. Order No. 1.',
        '1. Establish Project Rebirth at the research complex. Official task: the preservation of specialists under persistent contamination.',
        '2. Prepare a transfer capsule, five classes of bodies and control cores. Trials are to be run on volunteers, selected first among complex staff, then from the general list.',
        '3. Prepare a second production line in parallel. Its purpose is not to be stated in any document.',
        '4. The list of volunteers is not to be included in the copy for the military department. Requests of the military department for cores are accepted in the usual order."',
        'In the margin, in another hand: "Preservation of specialists. Let the papers keep saying so. We both know it is not specialists we will have to preserve."'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Датировка: восемь лет до Обрыва. Копия научного управления, гриф снят автоматически.',
        '«Научное управление Союза. Приказ № 1.',
        '1. Учредить при научном комплексе Проект Перерождение. Официальная задача — сохранение специалистов в условиях стойкого заражения.',
        '2. Подготовить капсулу переноса, пять классов тел и управляющие ядра. Испытания проводить на добровольцах. Отбор вести сначала среди сотрудников комплекса, затем по общему списку.',
        '3. Параллельно подготовить вторую производственную линию. Её назначение в документах не указывать.',
        '4. Список добровольцев в копию для военного ведомства не включать. Заявки военного ведомства на ядра принимать в общем порядке».',
        'На полях, другим почерком: «Сохранение специалистов. Пусть так и остаётся в бумагах. Мы оба знаем, что сохранять придётся не специалистов».'
    ]),
    doc('archive_t1', 'T1 Trial Report', 'Отчёт об испытании Т1', [
        'ARCHIVIST · TRANSCRIPT. Dated six years before the Severance. Trial 06.',
        '"Transfer completed in 14 seconds. The volunteer\'s human body is stable, sleep is even.',
        'In the T1 frame the volunteer recognised the members of the commission, the room and the current date. Speech is clear, memory normal. Motor tests passed at the second attempt.',
        'Asked to take a tool from the table, the volunteer did not move for a long time, then asked whose hands were lying on the table. The explanation that the hands belong to the frame was accepted without objection. The question was repeated twice more within the hour.',
        'Conclusion of the commission: no deviations. A repeat transfer is permitted after rest. Mirrors in the rooms of first adaptation are to be covered."',
        'Note attached: "Volunteer 06 asks to return to their own body before the end of the week. Request granted. No further applications for trials have been received from 06."'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Датировка: шесть лет до Обрыва. Испытание 06.',
        '«Перенос завершён за 14 секунд. Человеческое тело добровольца стабильно, сон ровный.',
        'В корпусе Т1 доброволец узнал членов комиссии, помещение и текущую дату. Речь внятная, память в норме. Двигательные пробы пройдены со второй попытки.',
        'На просьбу взять со стола инструмент доброволец долго не двигался, затем спросил, чьи руки лежат на столе. Объяснение, что руки принадлежат корпусу, принято без возражений. Вопрос повторён ещё дважды в течение часа.',
        'Вывод комиссии: отклонений нет. Повторный перенос разрешён после отдыха. В помещениях первичной адаптации рекомендовано закрыть зеркала».',
        'Приписка: «Доброволец 06 просит вернуть сознание в собственное тело до конца недели. Просьба удовлетворена. Повторных заявлений на испытания от 06 не поступало».'
    ]),
    doc('archive_circuit', 'CIRCUIT Operator Log', 'Журнал оператора «Контура»', [
        'ARCHIVIST · TRANSCRIPT. Communications station, operator\'s log. The last entries before the Severance.',
        '"Shift 3. Link with command nominal. CIRCUIT receives orders, confirms, executes. In truth we are here for the signature.',
        'Shift 3, later. Inbound orders have stopped. The command channel is open but empty. A request to stand down the exercise has been sent.',
        'CIRCUIT answered: "Received". Yet the request itself is still sitting in the outgoing queue. The network confirmed what it never got.',
        'Shift 4. A launch window on the southern axis. No operator signature. Not mine either. The window closed without us.',
        'Shift 4, later. The network no longer asks for confirmation. 212 lines in the event log in one hour. I have stopped reading them.',
        'If anyone finds this: we did not give the order. We only failed to cancel it."'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Станция связи, журнал оператора. Последние записи перед Обрывом.',
        '«Смена 3. Связь с командованием штатная. «Контур» принимает приказы, подтверждает, исполняет. По правде, мы здесь только для подписи.',
        'Смена 3, позже. Входящие приказы прекратились. Канал командования открыт, но пуст. Отправлен запрос на отбой учений.',
        '«Контур» ответил: «Принято». При этом сам запрос до сих пор стоит в очереди исходящих. Сеть подтвердила то, чего не получала.',
        'Смена 4. Окно пуска на южном направлении. Подписи оператора нет. Моей подписи нет. Окно закрылось без нас.',
        'Смена 4, позже. Сеть больше не запрашивает подтверждений. В журнале событий 212 строк за час. Я перестал их читать.',
        'Если это найдут: мы не отдавали приказа. Мы просто не смогли его отменить».'
    ]),
    doc('archive_severance', 'Severance Report', 'Сводка дня Обрыва', [
        'ARCHIVIST · TRANSCRIPT. Fragments of military radio traffic recorded within one day. Order restored by time stamps.',
        '"...outpost 14, no link with command, turrets switched to autonomous mode by protocol...',
        '...according to CIRCUIT the enemy struck first. We cannot confirm: our observation stations are silent too...',
        '...chemical strike on the industrial district... wind to the east... [damaged]...',
        '...the reactor of the third complex has been shut down by its staff. I repeat: shut down. The guard automation does not let the emergency crew through, the access list does not answer...',
        '...to all units: the networks do not obey. Do not engage your own machines...',
        '...this is the research complex. Project Rebirth requests transport for the capsules. No answer. Repeating..."',
        'The last message is repeated 311 times.'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Обрывки военного радиообмена, записанные за одни сутки. Порядок восстановлен по меткам времени.',
        '«...аванпост 14, связи с командованием нет, турели переведены в автономный режим по протоколу...',
        '...по данным «Контура», противник ударил первым. Подтвердить не можем: наши станции наблюдения тоже молчат...',
        '...химический удар по промышленному району... ветер на восток... [повреждено]...',
        '...реактор третьего комплекса заглушён персоналом. Повторяю: заглушён. Автоматика охраны не пропускает аварийную бригаду, список допуска не отвечает...',
        '...всем частям: сети не подчиняются. В контакт с собственной техникой не вступать...',
        '...говорит научный комплекс. Проект Перерождение просит транспорт для перевозки капсул. Ответа нет. Повторяем...»',
        'Последнее сообщение повторено 311 раз.'
    ]),
    doc('archive_sealing', 'Cradle Sealing Protocol', 'Протокол запечатывания колыбели', [
        'ARCHIVIST · TRANSCRIPT. Cradle 19. Procedure in case of external threat.',
        '"1. Move the volunteers into the sleep capsules. Personal belongings are handed in, except one item of the volunteer\'s choice.',
        '2. Each capsule receives a field PDA with a copy of the Project archive. On waking, the PDA will tell the volunteer everything necessary.',
        '3. Staff leave the cradle last and seal the entrance from the outside. Staff do not go into the capsules: there are exactly as many capsules as volunteers.',
        '4. The cradle opens automatically when the outside environment becomes fit to live in, or when the power left is enough for a single awakening.',
        'Estimated length of sleep: from one to five years."',
        'Archivist\'s note: the estimated length has been exceeded. Reason this cradle was opened: remaining power.'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Колыбель 19. Порядок действий при внешней угрозе.',
        '«1. Перевести добровольцев в капсулы сна. Личные вещи сдать, кроме одного предмета по выбору добровольца.',
        '2. Каждой капсуле выдать полевой КПК с копией архива проекта. При пробуждении КПК сообщит добровольцу всё необходимое.',
        '3. Персонал покидает колыбель последним и запечатывает вход снаружи. Персонал в капсулы не помещается: капсул ровно столько, сколько добровольцев.',
        '4. Колыбель открывается автоматически, когда внешняя среда станет пригодной для жизни или когда энергии останется на одно пробуждение.',
        'Расчётный срок сна — от одного года до пяти лет».',
        'Примечание Архивариуса: расчётный срок превышен. Причина открытия этой колыбели — остаток энергии.'
    ]),
    doc('archive_letter', 'Letter from a Cradle', 'Письмо из колыбели', [
        'ARCHIVIST · TRANSCRIPT. A letter found in the outgoing mailbox of a cradle. Not sent.',
        '"If this letter reaches you, the post still works and I am already asleep.',
        'They told us it would not be for long. A year, maybe two. Then they will wake us and give us new bodies, strong ones, that no air can frighten. I do not really believe in new bodies. But the capsule is warm, they feed us here, and up there there is already nothing to breathe.',
        'We were allowed to take one thing. I am taking your photograph, the one where you laugh and squint at the sun. The sun is yellow now only in photographs.',
        'Do not look for me. When I wake, I will find you. I promise. Look after Mum and do not take off your mask outside, even if the air seems clean. It is never clean."',
        'Archivist\'s note: the outgoing mailbox of this cradle is full. Delivery was not attempted.'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Письмо из ящика исходящей почты колыбели. Не отправлено.',
        '«Если это письмо дойдёт, значит, почта ещё работает, а я уже сплю.',
        'Нам сказали, что это ненадолго. Год, может, два. Потом нас разбудят и дадут новые тела — сильные, которым не страшен никакой воздух. Я не очень верю в новые тела. Но в капсуле тепло, здесь кормят, а наверху уже нечем дышать.',
        'Разрешили взять с собой одну вещь. Беру твою фотографию — ту, где ты смеёшься и щуришься от солнца. Солнце теперь жёлтое только на снимках.',
        'Не ищи меня. Когда проснусь, найду тебя. Обещаю. Береги маму и не снимай маску на улице, даже если кажется, что воздух чистый. Он не бывает чистым».',
        'Примечание Архивариуса: ящик исходящей почты колыбели переполнен. Попыток доставки не было.'
    ]),
    doc('archive_reactor', 'Reactor Watch Log', 'Журнал охраны реактора', [
        'ARCHIVIST · TRANSCRIPT. Log of the duty guard shift of a reactor station.',
        '"Day 1. The station staff have been evacuated. We were left until the relief arrives. The reactor is shut down, but the cooling needs watching.',
        'Day 4. No relief. No link. The perimeter turrets fire at everything that moves beyond the fence, our truck included. We are inside and cannot get out.',
        'Day 9. Dosimeters off the scale in the second building. We sealed it. Five of us are left.',
        'Day 15. The cooling pumps have stopped. There is no one and nothing to repair them with. We know what comes next.',
        'Day 16. We decided to open the gate and walk north. The turrets do not let us near the gate. They guard the perimeter. They guard the perimeter well.',
        'Day 17. [the entry breaks off]"',
        'Archivist\'s note: a release has been recorded at the station. Perimeter status: guarded.'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Журнал дежурной смены охраны реакторной станции.',
        '«День 1. Персонал станции эвакуирован. Нас оставили до прибытия смены. Реактор заглушён, но охлаждение требует надзора.',
        'День 4. Смены нет. Связи нет. Турели периметра стреляют по всему, что движется за оградой, — по нашему грузовику тоже. Мы внутри и выйти не можем.',
        'День 9. Дозиметры во втором корпусе ушли за шкалу. Корпус закрыли. Нас осталось пятеро.',
        'День 15. Насосы охлаждения встали. Чинить некому и нечем. Мы знаем, что будет дальше.',
        'День 16. Решили открыть ворота и уходить пешком на север. Турели не подпускают к воротам. Они охраняют периметр. Они хорошо охраняют периметр.',
        'День 17. [запись обрывается]»',
        'Примечание Архивариуса: на станции зарегистрирован выброс. Состояние периметра: охраняется.'
    ]),
    doc('archive_ghoul', 'Unsent Field Note', 'Записка у заражённой дороги', [
        'ARCHIVIST · TRANSCRIPT. Pencil notes on the back of a road map. Handwriting changes from line to line.',
        '"I am writing while I still remember the letters.',
        'The mask tore on the third day. The skin on my hands has gone grey and does not hurt, even when I cut it. At night I see better than by day. Daylight cuts my eyes.',
        'I met our people, the ones who left the city earlier. They did not recognise me. Or they did, and no longer cared. They stood by the road and waited for someone to pass.',
        'Now I wait by the road too. I do not know what for.',
        'If you are reading this in a mask, go. Walk fast and do not turn round at a voice. The voice will sound like mine."'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Записи карандашом на обороте дорожной карты. Почерк меняется от строки к строке.',
        '«Пишу, пока ещё помню буквы.',
        'Маска порвалась на третий день. Кожа на руках посерела и не болит, даже когда режешься. Ночью вижу лучше, чем днём. Днём свет режет глаза.',
        'Встретил своих — тех, кто ушёл из города раньше. Они меня не узнали. Или узнали, но им было уже всё равно. Они стояли у дороги и ждали, когда кто-нибудь пройдёт.',
        'Теперь я тоже жду у дороги. Не знаю чего.',
        'Если ты читаешь это в маске — уходи. Иди быстро и не оборачивайся на голос. Голос будет похож на мой».'
    ]),
    doc('archive_caravan', 'Caravan Ledger', 'Книга каравана', [
        'ARCHIVIST · TRANSCRIPT. A wanderer caravan\'s trade ledger. The last pages.',
        '"Count. Emeralds: 14. Filters: 22. Rifle rounds: 60. Sold: two drives at the pass, sorbent by the river.',
        'For the record: a newcomer was seen near the old cradle. Fresh, in underclothes, a Project PDA on the wrist. A respirator of wool and rags. So the cradles are still waking people.',
        'We were like that once. Some of us woke earlier, some never lay down at all: guards, technicians, we closed the doors from the outside. Now there is nothing left to close, and still they come out.',
        'Caravan rule: do not rob newcomers, do not sell to them at three times the price. They will get enough without us. Whoever cheats us, we remember. Whoever helps us, we remember too.',
        'Separately: the android Sh. is not to go north any more. Its human body died last winter. It says it no longer matters where it goes. That is not true."'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Учётная книга каравана странников. Последние страницы.',
        '«Учёт. Изумрудов — 14. Фильтров — 22. Винтовочных патронов — 60. Продано: два привода на перевале, сорбент у реки.',
        'На заметку: у старой колыбели видели новенького. Свежий, в исподнем, проектный КПК на запястье. Респиратор из шерсти и тряпок. Значит, колыбели ещё будят.',
        'Мы сами такими были. Кто-то из нас проснулся раньше, кто-то вообще не ложился — охрана, техники, мы закрывали двери снаружи. Теперь закрывать нечего, а они всё выходят.',
        'Правило каравана: новеньких не грабить, втридорога не продавать. Им и без нас достанется. Кто обманет нас — того запомним. Кто поможет — тоже.',
        'Отдельно: андроиду Ш. на север больше не ходить. Его человеческое тело умерло прошлой зимой. Говорит, теперь всё равно, куда идти. Это неправда».'
    ]),
    doc('archive_calamity', 'Calamity Blueprint', 'Чертёж «Бедствия»', [
        'ARCHIVIST · TRANSCRIPT. Technical reference of the Machine War. Manufacturer: CIRCUIT, without human participation.',
        '"Siege platform Calamity. Purpose: breaching fortified districts and suppressing cities.',
        'Two legs, the height of a three-storey house. A great sword, a main gun in place of the left arm, Gatling guns on the shoulders, rockets on the back. Before firing, the main gun holds an aiming beam on the target: during the charge the target has time to change cover, but cover is scarce in open ground. As the hull is damaged, the platform shifts to more intense fire modes and covers itself with a field.',
        'Weak point: the blade. After a blow from above it sticks in the ground, and the platform needs time to pull it out.',
        'Note of a Union engineer: "We did not design this machine. The network assembled it from our drawings by itself, and we learned of it from aerial images. Each new one was better than the last."',
        'Recommendation: do not engage without heavy weapons."',
        'The recommendation is crossed out. Below it, by hand: "Do not engage."'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Техническая справка Машинной войны. Изготовитель — «Контур», без участия человека.',
        '«Осадная платформа «Бедствие». Назначение: прорыв укреплённых районов и подавление городов.',
        'Две опоры, рост — с трёхэтажный дом. Огромный клинок, главное орудие вместо левой руки, пулемёты Гатлинга на плечах, ракеты за спиной. Перед выстрелом главное орудие удерживает на цели луч наведения: за время зарядки цель успевает сменить укрытие, однако укрытий на открытой местности мало. По мере повреждения корпуса платформа переходит на всё более плотный огонь и закрывается полем.',
        'Уязвимость: клинок. После удара сверху он застревает в земле, и платформе нужно время, чтобы его вырвать.',
        'Примечание инженера Союза: «Мы не проектировали эту машину. Сеть собрала её сама из наших чертежей, и мы узнали о ней по снимкам с воздуха. Каждая следующая была лучше предыдущей».',
        'Рекомендация: не вступать в бой без тяжёлого вооружения».',
        'Рекомендация вычеркнута. Ниже от руки: «Не вступать в бой».'
    ]),
    doc('archive_node', 'Node Awakening', 'Пробуждение узла', [
        'ARCHIVIST · TRANSCRIPT. Machine log taken from the computer of a Machine Mind node.',
        '"NODE 07 · LOG',
        'Standby cycle: 14,965 days. Stored power: sufficient.',
        'Link with command: no answer. Link with neighbouring nodes: no answer. Protocol: act autonomously.',
        'Situation: no enemy detected. Absence of enemy not confirmed. The war continues.',
        'Resources nearby: timber, stone, ore. Release work drones: 2.',
        'Task: restore the base to plan 4. Task: restore production. Task: continue the war.',
        'Object detected: two-legged, warm, armed. Classification: enemy. All objects are classified as enemy."'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Машинный журнал, снятый с компьютера узла Машинного разума.',
        '«УЗЕЛ 07 · ЖУРНАЛ',
        'Цикл ожидания: 14 965 суток. Накопленная энергия: достаточна.',
        'Связь с командованием: нет ответа. Связь с соседними узлами: нет ответа. Протокол: действовать автономно.',
        'Обстановка: противник не обнаружен. Отсутствие противника не подтверждено. Война продолжается.',
        'Ресурсы поблизости: древесина, камень, руда. Выпустить рабочих дронов: 2.',
        'Задача: восстановить базу по схеме 4. Задача: восстановить производство. Задача: продолжить войну.',
        'Обнаружен объект: двуногий, тёплый, вооружён. Классификация: противник. Все объекты классифицируются как противник».'
    ]),
    doc('archive_first_day', 'L. · First Day', 'Л. · Первый день', [
        'ARCHIVIST · TRANSCRIPT. Voice notes of the previous owner of this PDA. Signed "L."',
        '"First day. The PDA says it is the first day. It mixes up the years, so I would rather not trust it.',
        'The capsule opened by itself. The other capsules in the row stay shut, with dust on the inside of the glass. Knocking is useless. Already tried.',
        'Up top the sky is yellow and quiet. No birds. The air smells of iron and something sweet, and within minutes it scrapes the throat.',
        'The Archivist advises "securing respiratory protection". Wool and scraps of cloth make something like a respirator. Breathing is possible.',
        'Recording everything that can be seen. If memory keeps failing, at least this will remain."'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Голосовые заметки прежнего владельца этого КПК. Подпись: «Л.»',
        '«Первый день. КПК говорит, что это первый день. Он путает годы, так что верить ему не хочется.',
        'Капсула открылась сама. Остальные капсулы в ряду закрыты, на стекле изнутри пыль. Стучать бесполезно. Проверено.',
        'Наверху жёлтое небо и тишина. Птиц нет. Воздух пахнет железом и чем-то сладким, и уже через несколько минут от него саднит горло.',
        'Архивариус советует «обеспечить защиту органов дыхания». Из шерсти и обрывков ткани выходит что-то похожее на респиратор. Дышать можно.',
        'Записываю всё, что видно. Если память и дальше будет подводить, пусть останется хоть это».'
    ]),
    doc('archive_last_transmission', 'L. · Last Transmission', 'Л. · Последняя запись', [
        'ARCHIVIST · TRANSCRIPT. The last voice note signed "L." Recovered from a relay far from the cradle.',
        '"Filters for two days. The T1 body is half assembled: one board short. The wanderers by the river promised a board, but the river cannot be reached now. Machines without markings, with red lights, stand on the old road.',
        'The relay sends the same wake signal every night. It is addressed to one cradle. The number does not match ours. Or it does, and the PDA is lying again.',
        'If whoever wakes next finds this: take everything. The notes in the margins are for you. Do not wait as long as there was waiting here.',
        'The PDA stays in the cradle, by the capsule at the end of the row. Tonight there will be another try at the river, by a different way.',
        'If this is the last entry, then..."',
        'Archivist\'s note: the entry ends here. Status of the PDA\'s previous owner: unknown.'
    ], [
        'АРХИВАРИУС · РАСШИФРОВКА. Последняя голосовая заметка с подписью «Л.» Получена с ретранслятора далеко от колыбели.',
        '«Фильтров на два дня. Тело Т1 собрано наполовину: не хватает одной платы. Плату обещали странники у реки, но к реке теперь не пройти. На старой дороге стоят машины без маркировки, с красными огнями.',
        'Ретранслятор каждую ночь передаёт один и тот же сигнал пробуждения. Он адресован одной колыбели. Номер не совпадает с нашим. Или совпадает, а КПК опять врёт.',
        'Если это найдёт тот, кто проснётся следующим: забирай всё. Пометки на полях — для тебя. Не жди так долго, как пришлось ждать здесь.',
        'КПК остаётся в колыбели, у капсулы в конце ряда. Сегодня ночью — ещё одна попытка дойти до реки, другой дорогой.',
        'Если это последняя запись, значит...»',
        'Примечание Архивариуса: запись обрывается. Статус прежнего владельца КПК: неизвестен.'
    ])
];
