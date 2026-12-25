# AGENT.md — контекст для работы над Effect

Этот файл читать в начале каждой сессии. Он нужен, чтобы не терять контекст между ходами.

## Проект
- Клиентский мод Minecraft **26.2** на **Fabric**, Java 25, Gradle (`gradlew.bat build` на Windows).
- Лицензия проекта MIT. В Javadoc двух миксинов (`FallingTreesMixin`, `SleepWarpMixin`) упомянуты GPL-3.0 и MPL-2.0 — вопрос открыт, решает владелец.
- Ориентиры: `README.md` (таблица настроек), `fabric.mod.json`, `docs/LIMITATIONS.md`.
- Серверная логика (физика, chunk/light-обновления) **не меняется по умолчанию**.

## Язык и общение
- Владелец общается **по-русски**. Отвечать по-русски.
- Тестирует сам на Fabric 26.2 и присылает `logs/latest.log` и ошибки компиляции.

## Окружение песочницы (важно)
- Сборка и запуск **невозможны**: нет `javac` (JDK 25 из `jdk4py` без `jdk.compiler`), нет target-jar Minecraft 26.2.
- Проверка синтаксиса: venv `/tmp/jv` с `javalang`. Он **не понимает pattern-matching `instanceof`** (`x instanceof T t`), поэтому `EffectConfigScreen.java`, `ClientSort.java`, `DynamicLights.java` и ещё пара файлов падают с ошибкой парсера — это ограничение парсера, не код. Все правки не скомпилированы.
- `/tmp` не сохраняется между сессиями: если venv нет, пересоздать (`python3 -m venv /tmp/jv && /tmp/jv/bin/pip install javalang pillow`).
- Системный Python блокирует `pip` (PEP 668) — только venv.

## Git и ветки
- Работать **только** в ветке `arena/2908daaa-effect` (базовый коммит `919c60d` из `arena/8112f84a-effect`). Не переименовывать, не создавать другие ветки, пушить только в неё.
- Коммиты с `git -c user.name="Effect" -c user.email="effect@arena.local"`.
- Переписывать код в этой ветке разрешено.

## Карта кода
- `src/main/java/dev/effect/EffectConfig.java` — все настройки, `effect.json`, `configVersion = 2`, миграция legacy-значений.
- `client/EffectConfigScreen.java` — экран настроек, вкладки (`EffectTabButton`), `EffectOptionsList` (свой список с easing).
- `client/Smoothing.java` — общая frame-rate-independent easing: `secondsSince`, `factor`, константы `TAU_*`.
- `client/SpriteFinders.java` — кеш `SpriteFinder` по потокам (для стекла и руд).
- `client/ConnectedGlass*.java`, `OreGlowModels.java`, `GlowingOres.java` — стекло и светящиеся руды (меш-билдинг чанков).
- `client/DynamicLights.java` — динамический свет (по умолчанию **выключен**).
- `client/ClientSort*.java` — сортировка инвентаря с анимацией.
- `mixin/client/*` — ~50 миксинов. Точки входа в рендер: `LevelRendererMixin` (`compileSections`, облака, `VerticalSections`), `LevelExtractorMixin`, `FogRendererMixin`, `SkyRendererMixin`, `AtmosphericFogEnvironmentMixin` (туман), `InterfaceFpsLimitMixin` (кап FPS в меню).
- `mixin/client/AbstractScrollAreaMixin.java` — плавный скролл любых списков Minecraft.
- `tools/make_clouds.py [seed] [clusters]` — генератор `textures/environment/clouds.png` (24 кластера по умолчанию).
- `tools/make_glass.py` — текстура стекла для коннект-стекла.
- `mixin/FallingTreesMixin.java`, `mixin/SleepWarpMixin.java` — серверные, по умолчанию выключены.

## Правила
1. Не менять серверную логику по умолчанию. Серверные фичи — только за флагом, выключенным по умолчанию.
2. Настройка, которую убрали с экрана, остаётся в `effect.json` (например `interfaceFpsLimit`).
3. Новые миксины: `require = 0` допустим только временно, с логом; предпочтительно строгий `require`.
4. Любое изменение настроек — обновить `README.md` (таблица) и при необходимости `configVersion`.
5. Горячий путь (меш-билдинг, рендер, покадровые хуки) — без аллокаций строк и без `getAtlas`/`new` на каждый блок или квад.
6. Не создавать артефакты в Git (превью, логи, `/tmp`).

## Текущее состояние (обновлять каждый ход)
- Ветка `arena/2908daaa-effect`. Последние коммиты: туман и облака, вкладки, кеш `SpriteFinder`, ревью.
- Сделано и не скомпилировано: туман (`AtmosphericFogEnvironmentMixin`), облака (24 кластера), вкладки-текст, `interfaceFpsLimit` (дефолт 30), кеш `SpriteFinder`, исправление колеса мыши.
- Чистота лицензий: спрайты сортировки перерисованы (`tools/make_sort_icons.py`), `SleepWarpMixin` (MPL) переписан с нуля, атрибуция в комментариях переписана под собственную реализацию. Подробности в `NOTICE.md`. Не переписаны: `ConnectedGlass*`, `OreGlowModels` (подход Fabric model API), `DynamicLights`, `BackgroundSaves` — только идеи, проверить лицензии LambDynamicLights и ItemPhysic.
- Открыто: см. `REVIEW.md`. Главная жалоба — дёрганье при ходьбе и падение FPS с модом (100 → 40–50 на ванили-подобной нагрузке).
- Пользователь подтвердил: VSync включён, лимит FPS 60 — картинка дёргается; без VSync ~53 FPS, но «режет глаз».

## Вопросы, которые владелец должен решить
- Лицензия (GPL/MPL в Javadoc при MIT в проекте).
- Оставлять ли `ClientTelemetryMixin`/`MinecraftTelemetryMixin` (отключают телеметрию; в README не описано — добавить или убрать).
