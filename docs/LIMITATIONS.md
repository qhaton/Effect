# Проблемы вне клиентского мода

Effect не должен скрывать эти проблемы небезопасными hooks. Ниже — что пользователь
может сделать отдельно.

## Intel UHD и драйверы

- Обновите Intel graphics driver и проверьте, какой backend использует игра
  (OpenGL/Vulkan) в settings. Смените backend только после теста: shader
  compatibility и производительность зависят от драйвера.
- Отключите лишние effects в vanilla graphics settings по одному и измерьте FPS.
  VSync, fullscreen/exclusive fullscreen и scaling могут ограничивать FPS даже при
  свободном CPU/GPU.
- Мод не может исправить driver shader compilation, unsupported GPU features или
  проблемы конкретного GPU driver. Если crash связан с renderer/backend, пришлите
  crash report и diagnostic output.

## Dedicated server TPS и авторитетная физика

- Client-мод не может ускорить dedicated server entity ticking, block entities,
  liquids, explosions или mob pathfinding. Для этого нужен отдельно протестированный
  server-side модуль и изменение server configuration.
- Не отменяйте ticks distant entities и не выполняйте authoritative physics на
  worker threads без доказательств thread safety. Это может вызвать desync, потери
  entities и corruption world state.
- Уменьшите simulation distance/entity caps на сервере только осознанно: это меняет
  gameplay, а не просто optimizing rendering.

## Chunk loading и lighting

- Вертикальный лимит секций (Performance → "Vertical section limit") — это
  draw-time skip: секции вне полосы не попадают в команды отрисовки, но
  остаются в visibleSections (окклюзия, translucency resort, mesh rebuild, F3
  и отладочные рендереры работают как обычно). К краю полосы мир обрывается
  в пустоту — это ожидаемо, как и горизонтальный render distance. С
  Sodium/другими заменами section pipeline хук не сработает (vanilla-путь
  отрисовки). Block entities (сундуки, знаки) вне полосы тоже не рисуются.

- Vanilla client chunk storage and light queues должны оставаться консистентными.
  Уменьшение render distance — допустимый user choice с visible pop-in; пропуск
  light updates или удаление render-section entries не является безопасным shortcut.
- Если chunks missing или light incorrect, сначала отключите Experiment entity
  culling и проверьте vanilla settings без Effect. Не используйте старые legacy
  config ключи для включения удалённых hooks.

## Shader-моды, resource packs и conflicts

- Test Effect separately from Sodium/Iris/Oculus и другими render-mODами. Они могут
  заменять те же renderer/screen hooks. Resource-pack styling не требуется и не
  используется Effect.
- Telemetry disabling в Effect относится к vanilla client telemetry. Другие mods,
  launcher и resource packs могут иметь собственные network calls; audit их
  отдельно. Effect не отправляет собственные telemetry/data logs.

## JVM и memory

- NPM/Gradle properties не настраивают installed game JVM. Добавляйте flags в
  launcher только после `tools\test-jvm-args.ps1` checks.
- ZGC/Shenandoah могут использовать больше native memory и менять pause profile.
  Сравните их с G1 на вашем workload; no collector guarantees maximum FPS everywhere.
- Allocation/GC optimization требует measurements и code review. Не добавляйте
  асинхронные очереди или кэши без invalidation и thread-ownership analysis.

## Custom water/glass и transparency

- Прозрачная вода: Effect уменьшает alpha водного tint при запекании fluid mesh
  (`FluidRenderer.tesselate`). Меняется только baked chunk section — без
  per-frame анимации и без лишних remeshing; совместимо с async section building.
  Рефракция/отражения требуют shader pack.
- Анимированные волны на воде Effect НЕ делает: геометрия жидкости запекается
  в chunk mesh и перестраивается только при изменении чанков; смещение вершин
  по времени потребовало бы remeshing каждого чанка каждый кадр (катастрофа
  для целевых слабых CPU). Для волн используйте shader pack (Iris + шейдеры).
- Connected glass (вкладка Water & Glass): скрываются внутренние грани между
  одинаковыми transparent-блоками, а у граней, окружённых тем же стеклом со
  всех4 сторон в своей плоскости, UV запекаются со смещением внутрь на 3/16
  текстуры — рамка не рисуется, поверхность выглядит единым полотном (CTM-lite).
  Внешний контур структуры сохраняется: грани по краю остаются с vanilla-рамкой.
  Ограничение: грани с частичными соседями (одиночные стеклянные столбики,
  рамки в1 блок) сохраняют швы — полный edge-aware CTM (варианты текстур на
  каждый паттерн соседей) требует набора тайлов и остаётся resource-pack
  уровнем. Панели (panes) не затрагиваются — их модели уже соединяются.
- Transparent sorting с water и colored glass нужно проверять в real game, включая
  panes, underwater camera и improved transparency on/off.

## Листва, меню паузы и прицел (batch 2, волна 1)

- Cull leaves удалён: в этом форке `LeavesBlock.skipRendering` уже возвращает
  `true` для пары «листва к листве» независимо от настроек, и внешний микс
  не срабатывал на этот путь (базовый метод никогда не вызывался для leaf-leaf
  пар). Опция существовала только декоративно — убрана. Если когда-нибудь
  форк сменит эту политику, куллинг можно добавить через
  `shouldRenderFace` / `shouldRenderFace`-path, а не через HEAD-инъекцию
  `BlockBehaviour.skipRendering`.
- Меню паузы: четыре кнопки (Advancements, Statistics, Send feedback,
  Report bugs) не добавляются в сетку — layout перестраивается сам. Вернуть
  их можно только правкой `PauseScreenMixin`. Кнопки dialog-pack'
  s `PAUSE_SCREEN_ADDITIONS` (если есть) остаются.
- Прицел: правка затрагивает только основной crosshair-blit (первый blit
  в `extractCrosshair`); индикатор атаки под прицелом остаётся в ванильных
  координатах (он и так чётно центрирован). Смещение до фикса = 0.5 GUI px
  × scale — на scale 1–2 разница почти незаметима, на scale 4+ видна.

## Плавный UI, предметы и музыка (batch 2, волна 2)

- Плавный скроллинг работает на `AbstractScrollArea` (и всех наследниках:
  options/video/language списки, текстовые области). `ScrollableLayout`
  (footer-скролл отдельных screens) НЕ затронут — у него своя логика.
  Скорость ease зависит от FPS кадра (коэффициент 0.3 за кадр) — это осознанный
  компромисс без накопления dt.
- Hover-подчёркивание рисуется под всеми `AbstractButton`, включая ванильные
  экраны; при выключенной кнопке не показывается. Порог исчезновения 0.02 —
  на очень низком FPS анимация может выглядеть рывковой (как и весь UI).
- Плоские предметы: флаг `onGround` снимается в момент extract — предмет,
  летящий в воде или залипающий на полублоках, остаётся «в воздухе» и
  кувыркается. Стопки копий раскладываются вбок (Z→X), случайный разброс
  толстых моделей остаётся трёхмерным. Путь `renderMultipleFromCount`
  (не-submit рендер) не изменён. Требуется visual-check в игре: ориентация
  «лицом вверх» выведена из направления фронта предмета, близкого к +Z.
- Только C418: фильтр действует на события `music.*` пространства имён
  `minecraft`. События конкретных биомов без единого c418-трека подменяются
  из пула ТОЛЬКО если к моменту их обработки пул уже собран (порядок
  итерации HashMap не гарантирован) — иначе остаётся оригинальный список.
  На практике основные пулы (menu/game/nether/end/creative/credits)
  содержат c418 и фильтруются всегда. Модовая/паковая музыка с `c418` в
  имени тоже попадёт под фильтр — это ожидаемо. Полный remap всех событий
  на c418 (как делает c418only через sounds.json) потребовал бы захардкоженного
  списка валидных путей и сделан намеренно позже.

## Blur, туман, F3 и поиск (batch 2, волна 3)

- Blur за всеми GUI: вызывается из in-game ветки `Screen.extractBackground`,
  поэтому работают инвентари/контейнеры (наследуют Screen) и большинство
  in-game экранов. Экраны, переопределяющие `extractBackground` целиком
  (некоторые чат-подобные), blur не получат. Blur — один постпроход на кадр
  при открытому GUI; при UI cap 30 FPS стоимость вдвое ниже.
- Плавный туман: сглаживается ИТОГОВЫЙ цвет из `FogEnvironment.getBaseColor`
  (включает biome fog, sky mix, рассвет/закат) — переходы суток тоже слегка
  растягиваются (~0.1–0.2 c). Если под «биомным туманом» имелась в виду
  настройка ДИСТАНЦИИ тумана per-biome (как Better Fog) — это отдельная
  фича, сообщите, добавим.
- Чистый F3: подменяется только ЧИСТЫЙ дефолтный профиль (identity-сравнение
  с `PROFILES.get(DEFAULT)`). Произвольные профили vanilla и любые
  пользовательские правки через F3-меню не затрагиваются. Список «нужного»
  фиксирован (FPS/TPS/memory/coords/biom); расширение — правкой
  `DebugScreenEntryListMixin`.
- Поиск в настройках: фильтрация по тексту строки (label) внутри текущих
  виджетов; числовые пары ищутся по имени слайдера. Результаты плоские —
  секции вкладок не показываются. Клик по вкладке сбрасывает поиск.

## Язык, вход в мир и FastQuit (batch 2, волна 4)

- Быстрый язык: выполняется ТОЛЬКО LanguageManager reload. Полный reload
  дополнительно перечитывает текстуры/шейдеры — для смены языка они не
  нужны, но если resource pack полагался на language-triggered reload для
  чего-то ещё, выключите `fastLanguageSwitch`. Поиск рецептов/advancement
  обновляется через штатный callback.
- Ksyxis-subset: тикет-радиус 3→0 в `PrepareSpawnTask$Preparing.lambda$tick$0`
  и `$Ready.keepAlive` (require=0 — при переименовании lambda останется
  ванильное поведение, не краш). Чанки спавна после входе догружаются
  обычным тикетом игрока; спавн-чанки НЕ удаляются (это была бы
  gameplay-фича — намеренно не делаем, как и в Ksyxis для 1.21.9+).
  Фейковая задержка 500 мс (`LevelLoadTracker`) обнуляется в `doWorldLoad`.
- FastQuit (консервативная версия): не реализованы waiting-screen с отменой,
  тосты «saving time», чтение world-list из still-saving сессии и
  переиспользование locked-сессии (world edit/delete пока сохраняют
  ванильные ограничения: пока мир пишется, его нельзя открыть/редактировать —
  открытие просто ждёт завершения). Приоритет фонового сохранения = 2
  (как дефолт FastQuit). Если мир сохраняется очень долго, wait-цикл в
  `openWorld`/`exitWorldAndClose` не имеет таймаута — параллельно с ванильным
  циклом ожидания в disconnect.

## Динамический свет и облака (batch 2, волна 5)

- Динамический свет (собственная реализация по алгоритму LambDynamicLights,
  MIT): источники = ItemEntity со светящимся BlockItem + руки LivingEntity.
  Свет применяется ТОЛЬКО к block-части вершинного light coordinate при
  СБОРКЕ чанков — сущности/частицы рядом с источником остаются без
  дополнительного освещения (для них нужен отдельный хук
  EntityRenderDispatcher). Перестройка секций троттлится (100 мс/источник,
  радиус ±1 секции); на слабых CPU перемещение факела в руках даёт краткие
  всплески пересборки — выключается `dynamicLights`. Источники читаются
  snapshot'ом (volatile array), сборка чанков из других потоков безопасна.
  Маяк/фонарь с динамическим состоянием (lit=false) оценивается по
  defaultBlockState — фактически всегда горят.
- Градиентные облака: подменяется ОДИН uniform-цвет кадра
  (`addCloudsPass` cloudColor) — это цветовой градиент по циклу суток, а не
  градиент внутри одного облака (последний требует своего шейдера/cloud
  shader pack). Погодное затемнение ванили сохраняется (наш цвет лерпится
  от ванильного). Альфа-канал не трогается.

## Плавная загрузка чанков (batch 2, пункт 9)

- `smoothChunkUpdates` ограничивает СИНХРОННЫЕ (главный поток) пересборки
  секций до 2 за кадр; остальные остаются dirty и повторяются в следующих
  кадрах. Работает только при `prioritizeChunkUpdates = NEARBY /
  PLAYER_AFFECTED` (в DEFERRED синхронных пересборок нет в принципе) —
  это страховка от рывков при массовых обновлениях блоков рядом с игроком.
  Асинхронная очередь и загрузка нового мира не трогаются.
- Исследование генерации чанков (пункт 9): реальные ускорения worldgen дают
  только крупные модули системы чанков (C2ME, Moonrise, SeamlessChunks) —
  они серверные/интеграционные, меняют потоки исполнения и требуют
  отдельной установки и бэкапов; встраивать их логику в Effect нельзя
  (риск паритета террейна и стабильности). Клиентская часть плавности
  закрыта бюджетом пересборок + рекомендацией Sodium/Lithium/C2ME.
