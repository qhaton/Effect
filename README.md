# Effect — FPS и интерфейс для Minecraft 26.2 (Fabric)

Effect — клиентский мод для **Minecraft 26.2 / Java 25**. Текущий этап направлен на
безопасное снижение нагрузки на Intel UHD и слабые CPU: лимит частиц, необязательный
куллинг сущностей по дистанции от камеры, вертикальный лимит секций мира,
лимит FPS интерфейсных экранов, прозрачная вода, connected glass, тёмный
объединённый экран настроек, интеграция с ModMenu и отключение ванильной
клиентской телеметрии.

> **Статус рабочей копии:** изменения ещё не собраны и не запускались в этой
> песочнице. В ней нет Java и target-jar Minecraft 26.2. Не считайте непроверенные
> миксины протестированными; используйте сборку и диагностику на вашем Windows-JDK 25.

## Что было убрано из опасных черновиков

Следующие старые hooks удалены из кода и из mixin-конфигов:

- отмена `Entity.tick()` на сервере по расстоянию — могла останавливать физику,
  pathfinding, спавн и другие авторитетные действия;
- пропуск `LevelLightEngine.runLightUpdates()` — мог оставлять свет непоследовательным;
- уменьшение `ClientChunkCache.updateViewRadius()` — могло выгружать нужные чанки;
- удаление элементов из `visibleSections` / `nearbyVisibleSections` — могло ломать
  постобработку и сортировку transparent-секций;
- модуль ускоренной перезагрузки языка/resource pack — работа остановлена по вашему
  решению.

Старые ключи из `config/effect.json` игнорируются. Это сделано намеренно: включённый
в старом конфиге небезопасный переключатель не сможет активировать удалённый код.

## Сборка и запуск на Windows

Требуется **JDK 25**. В вашем профиле это, например,
`C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`.

Из корня проекта:

```text
gradlew.bat build
```

Ожидаемый artifact после успешной сборки: `build\libs\effect-1.3.0.jar`.
Для проверки в dev-клиенте можно выполнить `gradlew.bat runClient`.

### Диагностика target-jar

Запустите из корня проекта именно этот файл, а не inline PowerShell-команды:

```text
powershell -ExecutionPolicy Bypass -File tools\diagnose.ps1
```

Скрипт проверяет через `javap` именно те API, от которых зависят текущие hooks:
particle budget, телеметрия, entity culling, куллинг листвы, меню паузы, прицел,
вертикальный лимит секций, экран настроек и команда `/effect`. Он печатает
сигнатуры и сохраняет `effect-diagnose.txt` рядом с проектом. Пришлите его вывод,
если после сборки появится mixin/sig mismatch или краш.

## Экран настроек

**Options → Video Settings** открывает один экран Effect с вкладками:

- **General** — vanilla FPS/VSync/GUI scale/gamma (меню всегда ограничено
  30 FPS — фиксированная настройка, убрана из экрана по запросу);
- **Quality** — vanilla render/simulation distance, AO, облака, mipmaps,
  anisotropy, transparency и другие graphics options; прицел центрируется
  точно (фикс MC-157252, смещение растёт с GUI scale);
- **Performance** — необязательный куллинг сущностей по дистанции, глобальный
  бюджет client particles, скрытие внутренних граней между блоками листвы
  (Cull Leaves, `cullLeaves`) и вертикальный лимит секций мира (рисовать
  секции только на N блоков выше/ниже камеры; секции пропускаются только при
  отрисовке и остаются в списках видимости);
- **Water & Glass** — переключатели прозрачной воды и connected glass:
  внутренние грани одинаковых стёклов скрываются, а грани в середине
  стены/пола запекаются без рамки (UV-crop), чтобы поверхность читалась
  единым полотном; внешний контур стекла сохраняется. Плюс vanilla
  transparency-related options;
- **Shadows** — vanilla entity shadows, entity distance и density частиц;
  авторитетные entity ticking, collisions и pathfinding намеренно не
  изменяются;
- **Advanced** — blur, chunk fade и информация о отключённой телеметрии.

Все vanilla-опции на вкладках отображаются кастомными виджетами Effect:
boolean → toggle, integer → slider + числовое поле, enum → cycle-кнопка.
Значения всегда выводятся округлёнными целыми числами (никаких `53.5649648605489`).
Кнопка **Vanilla graphics** возвращает к штатному `VideoSettingsScreen`.

У числовых параметров есть slider для перетаскивания и отдельное текстовое поле.
Текстовое поле не ограничено диапазоном slider: можно ввести значение вне его.
Некорректные, частичные, `NaN` и infinite значения не применяются и подсвечиваются
красным; parsing выполняется с защитой от исключений. Для entity distance
invalid/negative значения отключают необязательный куллинг; для particle limit
отрицательное значение означает unlimited.

## HUD и меню паузы

- **Прицел** — ваниль позиционирует 15×15 спрайт целочисленным делением
  (MC-157252): при чётной ширине экрана центр уезжает на пол-пикселя GUI, и с
  ростом GUI scale это превращается в несколько физических пикселей. Мод
  доводит смещение до точного значения перед blit; спрайты других размеров из
  resource packs тоже встают по центру.
- **Меню паузы** — убраны четыре rarely-used кнопки: `Advancements`,
  `Statistics`, `Send feedback`, `Report bugs` (сетка перестраивается и меню
  становится короче). Остальные кнопки (Back to game, Options, Open to LAN /
  Social, Save and Quit) на месте; вернуть любую — удалить соответствующую
  строку в `PauseScreenMixin`.
- **UI FPS** — пока открыт любой screen, рендер ограничен 30 FPS
  (`EffectConfig.INTERFACE_FPS_LIMIT`); на геймплей не влияет. Прежняя
  настройка `interfaceFpsLimit` удалена.

## Конфигурация

Файл: `config/effect.json`.

| Ключ | Значение |
|------|----------|
| `enableEntityRenderCulling` | необязательный client-only куллинг, может давать visual pop-in |
| `entityRenderCullDistance` | дистанция от камеры; invalid/negative отключают необязательный куллинг |
| `enableParticleLimit` | включает глобальный budget активных + queued client particles |
| `maxParticles` | budget; отрицательное значение — unlimited |
| `cullLeaves` | скрывать внутренние грани между блоками листвы (Cull Leaves); `true` по умолчанию |
| `INTERFACE_FPS_LIMIT` | фиксированный cap UI = 30 FPS, пока открыт screen (настройка удалена) |

Команда `/effect status` показывает только актуальные настройки. Мод не содержит
собственного HTTP/WebSocket-кода и не отправляет telemetry. Ванильный
`ClientTelemetryManager` получает `TelemetryEventSender.DISABLED`, а открытие
локальных telemetry event logs перенаправлено на пустой результат.

## JVM и проблемы вне мода

- [JVM arguments для G1GC, ZGC и Shenandoah](docs/JVM.md) — флаги подобраны по
  официальной документации JDK 25; runtime-проверку на вашем JDK выполняет отдельный
  скрипт. Не смешивайте collectors и не копируйте server-only тюнинг вслепую.
- [Исследование Sodium: механики и применимость](docs/SODIUM-RESEARCH.md) —
  как устроен Sodium и как он меняет экран настроек, почему «в 30 раз быстрее
  Sodium» недостижимо миксинами, и какие его механики уже перенесены в Effect.
- [Проблемы, которые нельзя безопасно исправить внутри client-мода](docs/LIMITATIONS.md)
  — драйверы Intel UHD, dedicated server TPS, chunk/light симуляция, конфликты с
  shader-модами и telemetry других модов/лаунчера.

## Что ещё не сделано

Кастомные water/glass шейдеры и connected panes, batching/transparency sorting,
оптимизация теней, server-safe physics/pathfinding, allocation/GC аудит и финальные
code reviews. Ресурсы/стилизация через resource pack не требуется и не
используется. Интеграция с ModMenu удалена.
