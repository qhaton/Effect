# Effect — Maximum FPS for Minecraft 26.2 (Fabric)

Перформанс-мод для **Minecraft 26.2 (Java Edition, Fabric)**. Цель — максимальный FPS
за счёт оптимизации рендера сущностей, освещения, логики сущностей и физики.

> 26.2 — реальная версия (второй «дроп» 2026 года). С 26.1 игра поставляется
> **необфусцированной**, поэтому сборка использует **Mojang mappings**,
> зависимости через `implementation`, плагин `net.fabricmc.fabric-loom` и **JDK 25**.

## Требования

- **JDK 25** (Minecraft 26.x требует Java 25+).
- Интернет для первой сборки (Loom подтянет Minecraft, Fabric Loader, Fabric API).
- Gradle — используйте вложенный wrapper (`./gradlew`). Если `gradle-wrapper.jar`
  отсутствует, выполните `gradle wrapper --gradle-version 8.13` или импортируйте
  проект в IDE (IntelliJ сгенерирует wrapper сама).

## Сборка и запуск

```bash
./gradlew build          # собрать mod.jar в build/libs/
./gradlew runClient      # запустить клиент с модом для проверки
./gradlew genSources     # подтянуть декомпилированный исходник игры (для навигации)
```

Установите `build/libs/effect-1.3.0.jar` в `mods/` своего профиля 26.2.

## Конфигурация

Мод совместим с ModMenu и другими модами Fabric, но ModMenu для сборки и работы
Effect не нужен. Настройки задаются вручную: файл `config/effect.json` создаётся
автоматически при первом запуске.
Все оптимизации **выключены по умолчанию** — первая проверка ведёт себя как ванильная.
Включайте по одной и замеряйте FPS.

### Свой экран настроек

Открой **Options → Video Settings**: вместо штатного экрана откроется экран Effect
с кнопками ВКЛ/ВЫКЛ и переключением числовых значений. «Done» сохраняет изменения
в `config/effect.json` и закрывает экран. Кнопка **«Штатная графика»** возвращает
к ванильным настройкам. Если установлен Sodium, его экран не заменяется.
ModMenu и другие GUI-библиотеки для этого не нужны. Лимит частиц пока показан
как «скоро» — его оптимизация ещё не реализована.

| Ключ | Что делает | Статус |
|------|------------|--------|
| `enableEntityTickCulling` + `entityTickCullRadius` | Сервер/сим не тикает сущностей дальше `radius` блоков от любого игрока | ✅ реализовано (opt-in) |
| `enableEntityRenderCulling` + `entityRenderCullDistance` | Клиент не рендерит сущностей дальше `distance` блоков от камеры | ✅ реализовано (opt-in) |
| `enableSquareChunkRender` + `squareChunkRadius` | **Квадратная область загрузки чанков вокруг игрока** вместо круга — меньше «столбиков» по диагоналям | ✅ реализовано (opt-in) |
| `enableVerticalChunkCull` + `verticalChunkCullSections` | Вертикальное отсечение секций чанков — не отправляет в отрисовку секции далеко выше/ниже игрока | ✅ реализовано (opt-in) |
| `enableFastLighting` + `lightUpdateInterval` | Троттлинг светового движка — пересчёт света раз в N вызовов | ✅ реализовано (opt-in) |
| `enableFastLanguageReload` | Повторный выбор того же языка не вызывает полный reload (без фриза) | ✅ реализовано (opt-in) |
| `enableParticleLimit` + `maxParticles` | Ограничение числа живых частиц на клиенте | 🔜 следующая итерация |

Команда для быстрой проверки активных переключателей (в игре):

```
/effect status
```

## Важные детали Minecraft 26.2 (проверено на реальном jar)

С 26.1 игра поставляется **необфусцированной**, поэтому используются **Mojang-имена**,
а не Yarn. Также в 26.x **полностью переписан рендер сущностей**:

| Что | Старое (Yarn, ≤1.21) | Реальность 26.2 (Mojang) |
|-----|----------------------|---------------------------|
| Сущность | `net.minecraft.entity.Entity` | `net.minecraft.world.entity.Entity` |
| Тик | `Entity.tick()` | `Entity.tick()` (без изменений) |
| Мир | `getEntityWorld()` | `Entity.level()` → `net.minecraft.world.level.Level` |
| Серверный мир | `ServerWorld.getPlayers()` | `ServerLevel.players()` → `List<ServerPlayer>` |
| Рендер сущности | `EntityRenderer.render(...)` | **нет!** Теперь `shouldRender(T, Frustum, x, y, z)` и `submit(state, PoseStack, ...)` |
| Клиент | `MinecraftClient.getInstance().player` | `Minecraft.getInstance().player` (`LocalPlayer`) |
| Команды | `CommandManager.literal` | `net.minecraft.commands.Commands.literal(...)` |
| Текст | `Text.literal` | `net.minecraft.network.chat.Component.literal(...)` |

Поэтому рендер-куллинг сделан через `shouldRender(...)` → возврат `false` —
это самая дешёвая точка: состояние рендера и геометрия даже не строятся.

## Безопасность миксинов

Все миксины помечены `require = 0`, а конфиги миксинов используют
`injectors.defaultRequire: 0`. Это значит: если имя целевого метода изменится в
новой версии, миксин **не падает с крашем**, а просто пропускается (предупреждение
в консоли). Сборка всегда проходит.

## Структура

```
src/main/java/dev/effect/
  EffectMod.java               # main entrypoint, команда /effect status
  EffectConfig.java            # загрузка config/effect.json (Gson)
  client/EffectModClient.java  # client entrypoint
  client/EffectConfigScreen.java            # собственный in-game экран настроек
  mixin/EntityTickCullMixin.java            # логика/физика сущностей (server)
  mixin/client/EntityRenderCullMixin.java   # рендер сущностей (shouldRender)
  mixin/client/EffectOptionsScreenMixin.java # Options → Video Settings → экран Effect
  mixin/client/SquareChunkRenderMixin.java  # квадратная загрузка чанков вокруг игрока
  mixin/client/VerticalChunkCullMixin.java  # вертикальное отсечение секций чанков
  mixin/client/LightThrottleMixin.java      # троттлинг светового движка
  mixin/client/FastLanguageReloadMixin.java # быстрая смена языка
```

## План (постепенно)

1. ✅ Каркас под 26.2 + конфиг + тик-куллинг + рендер-куллинг сущностей.
2. ✅ Квадратная загрузка чанков вокруг игрока (запрос пользователя).
3. ✅ Троттлинг освещения.
4. ✅ Быстрая смена языка (без полного reload).
5. ✅ Вертикальное отсечение секций чанков.
6. ✅ Собственный in-game экран графики Effect (без ModMenu).
7. 🔜 Лимит частиц (жёсткий лимит + приоритетные типы).
8. 🔜 Быстрый запуск игры.
9. 🔜 Физика: скип коллизий неподвижных сущностей, батчинг движения.
10. 🔜 HUD с FPS/графом и авто-тюнингом переключателей.
