# Исследование Sodium: механики и что из них применимо к Effect

Источники: репозиторий `CaffeineMC/sodium` (ветка `dev`, прочитан напрямую
через GitHub API), декомпил Minecraft 26.2 (`Renekovski/26.2-mcp`), а также
ваш `effect-diagnose` с реального target-jar. Дата: 24.12.2026.

## 1. Как устроен Sodium (два уровня)

**Level A — ядро рендера (`mixin/core/...`):** это не «хуки», а замена целой
подсистемы world-rendering. Полный список core-миксинов с ветки `dev`:

| Миксин | Что делает |
|---|---|
| `LevelRendererMixin`, `ViewAreaMixin`, `SectionOcclusionGraph`-часть | своя система видимости секций, свой порядок отрисовки |
| `PalettedContainerMixin`, `SimpleBitStorageMixin`, `ZeroBitStorageMixin` | оптимизированное чтение палитр блоков (чанк-данные) |
| `ClientChunkCacheMixin`, `ClientLevelMixin` | более быстрый доступ к чанкам |
| `BufferBuilderMixin` (+ sorting, intrinsics) | собственный конвейер сборки вершин и сортировки прозрачности |
| `FrustumMixin`, `CameraMixin`, `FogRendererMixin` | ускоренные плоскости отсечения, камера, туман |
| `ParticleFeatureRendererMixin`, `QuadParticleRenderStateMixin` | батчинг частиц в общий draw |
| `TextureAtlas*`, `SpriteContents*`, `AtlasManagerMixin` | ленивая/трекинговая анимация текстур |
| `MinecraftMixin`, `WindowMixin`, `GameRendererMixin` | точечные врезки в цикл кадра |

Плюс **собственный пакет `client/render/...`** (тысячи строк): параллельный
мешинг чанков, свой `SectionRenderDispatcher`, свой пайплайн. Это и есть
«мод уровня Sodium» — не набор миксинов, а рендер-движок внутри мода.

**Level B — тонкие features-хуки (`mixin/features/...`):** точечные
улучшения поверх ядра. Нас интересуют именно они:

- **Entity culling** — `features/render/entity/cull/EntityRendererMixin.java`:
  ```java
  @WrapMethod(method = "shouldRender")
  private boolean preShouldRender(T entity, Frustum culler, double camX, double camY,
                                  double camZ, float partialTicks, Operation<Boolean> original) {
      ...
      return original.call(...) && renderer.isEntityVisible(...);
  }
  ```
  **Sodium вешается на тот же `EntityRenderer.shouldRender`, что и наш
  `EntityRenderCullMixin`.** Мы делаем дешёвую проверку расстояния до AABB на
  HEAD (ранний выход до фрустум-проверки), они — после ванильного результата
  добавляют свою видимость по секциям. Точки совместимы: их `@WrapMethod`
  вызывает тело метода, внутри которого выполняется наш inject.
- **Тени** — `ShadowFeatureRendererMixin` (оптимизация отрисовки теней).
- **Экран** — `OptionsScreenMixin` (см. ниже).
- Остальное (GUI-отладка, шрифты, облака, небо) — уже внутри их движка.

## 2. Как Sodium меняет экран (ваш вопрос)

Файл `mixin/features/gui/hooks/settings/OptionsScreenMixin.java`:

```java
@Mixin(OptionsScreen.class)
public class OptionsScreenMixin {
    @Dynamic
    @Inject(method = { "lambda$init$2" }, require = 1, at = @At("HEAD"), cancellable = true)
    private void open(CallbackInfoReturnable<Screen> ci) {
        ci.setReturnValue(VideoSettingsScreen.createScreen((Screen) (Object) this));
    }
}
```

Механика: ванильный `init()` для кнопки Video Settings создаёт
`Supplier<Screen>`-лямбду. Sodium **отменяет саму лямбду** (`lambda$init$2`)
и возвращает свой `VideoSettingsScreen` (полностью кастомный `extends Screen`
со страницами, поиском и своими виджетами; открывается через фабрику
`createScreen(parent)`).

Сравнение с Effect: мы перехватываем **вызов `openScreenButton(...)`** через
`@Redirect` и подменяем supplier только когда заголовок равен
`options.video`. Это проверено по 26.2-исходнику и по байткоду реального
jar: вызов стоит прямо в `init()` (10 call site'ов), ключ `options.video`
лежит в `<clinit>`, а построение `VideoSettingsScreen` живёт в
**`lambda$init$3`** — у Sodium в их версии это `lambda$init$2`. Индексы
лямбд реально прыгают между версиями, поэтому наш подход (перехват вызова,
а не лямбды) устойчивее.

## 3. Честно про «в 30 раз лучше Sodium»

Такого не делает никто, и вот почему:

1. **Sodium сам даёт к ванили типично 2–8× FPS** на слабых CPU за счёт
   замены мешинга/сортировки/палитр — это потолок одного подхода.
2. **«30× быстрее Sodium» = революция в рендере** (свой Vulkan-пайплайн,
   GPU-driven отсечение, асинхронное исполнение). Это годы работы целых
   команд (у Sodium и VulkanMod именно так и устроено: VulkanMod целиком
   меняет OpenGL на Vulkan — его нельзя «перенести» миксинами, он
   взаимоисключаем с Sodium).
3. **Effect принципиально другой мод:** мы не трогаем рендер-конвейер, мы
   *снимаем работу* (куллинг сущностей, бюджет частиц, FPS в меню) и
   *отключаем ненужное* (телеметрия). Наш прирост — это «меньше сделать»,
   а Sodium — «сделать быстрее». Оба слоя **складываемы**.

Реалистичная позиция: Effect — безопасный верхний слой поверх любого рендера.
Совместимость с Sodium по механике подтверждена (общая точка
`shouldRender`, не пересекающиеся прочие хуки); ставить вместе можно и
полезно. Эффект «×30» ищите не в миксинах: на слабом GPU вам даст больше
всего пониженный render distance, `particles: minimal`, выключенные
шейдеры и, разумеется, сам Sodium.

## 4. Что применимо из Sodium — и что уже сделано / решено

| Механика Sodium | Применимо к Effect? | Статус |
|---|---|---|
| Хук `EntityRenderer.shouldRender` | да — та же точка | ✅ сделано: дистанция до AABB + исключения (камера, crosshair, vehicle/passengers, привязанные) |
| Отмена supplier-лямбды экрана | да — альтернативный путь | ✅ сделано эквивалентный `@Redirect` на `openScreenButton` (устойчивее к версиям) |
| Бюджет/лимиты частиц | да (у Sodium батчинг, у нас лимит — разные слои) | ✅ сделано: глобальный budget с отказом ДО создания частицы |
| Ограничение FPS в меню | да (Sodium не делает — их отладка) | ✅ сделано: cap на `getFramerateLimit()` при открытом экране |
| Отключение телеметрии | да | ✅ сделано: `DISABLED`-sender + пустой log-manager + `allowsTelemetry=false` |
| Свой мешинг чанков, палитры, BufferBuilder | **нет** — замена целой подсистемы, требует компиляции/тестов и конфликтует с самим Sodium | ❌ вне скоупа Effect |
| Батчинг отрисовки частиц | **нет** — то же: переписывание конвейера | ❌ |
| Точечные фишки `features/*` (облака, небо, тени) | частично — но каждая требует проверки call site и рантайм-теста | ⏳ кандидаты на будущее, только после зелёного прогона текущего набора |

Вывод: текущий набор Effect — это ровно те механики из Sodium, которые
безопасно переносятся без замены рендера. Дальше осмысленный рост только в
двух направлениях: (а) больше *снимающих работу* хуков с верификации через
`tools/diagnose.ps1`, (б) — если когда-нибудь захочется Level A — это уже
отдельный проект уровня Sodium, а не набор миксинов.

## 5. Как проверять каждый новый хук (процедура)

1. `powershell -ExecutionPolicy Bypass -File tools\diagnose.ps1` — секции 1–6b
   сверяют сигнатуры, секция 8 (`javap -c`) показывает реальные call site'ы.
2. `.\gradlew.bat build` — компиляция против настоящего target-jar.
3. `.\gradlew.bat runClient` — в логе не должно быть
   `Injection failure` / `Scanned 0 target(s)`.
4. Проверить поведение в игре и `/effect status`.

Именно этот конвейер поймал и починил: краш `getFramerateLimit` в `run()`
(вызов живёт в `renderFrame`), `(int) Double`, отсутствие refmap-сообщение
(26.x без обфускации — не ошибка), обрезку табов и ложный exempt привязи.
