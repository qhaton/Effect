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

Установите `build/libs/effect-1.0.0.jar` в `mods/` своего профиля 26.2.

## Конфигурация

Файл `config/effect.json` создаётся автоматически при первом запуске.
Все оптимизации **выключены по умолчанию** — первая проверка ведёт себя как ванильная.
Включайте по одной и замеряйте FPS.

| Ключ | Что делает | Статус |
|------|------------|--------|
| `enableEntityTickCulling` + `entityTickCullRadius` | Сервер/сим не тикает сущностей дальше `radius` блоков от любого игрока | ✅ реализовано (opt-in) |
| `enableEntityRenderCulling` + `entityRenderCullDistance` | Клиент не рендерит сущностей дальше `distance` блоков от камеры | ✅ реализовано (opt-in) |
| `enableFastLighting` | Оптимизация освещения | 🔜 следующая итерация |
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
  EffectMod.java              # main entrypoint, команда /effect
  EffectConfig.java           # загрузка config/effect.json (Gson)
  client/EffectModClient.java # client entrypoint
  mixin/EntityTickCullMixin.java          # логика/физика сущностей (server)
  mixin/client/EntityRenderCullMixin.java # рендер сущностей (client)
```

## План (постепенно)

1. ✅ Каркас под 26.2 + конфиг + 2 оптимизации (тик-куллинг, рендер-куллинг).
2. 🔜 Освещение: кэш/батчинг пересчёта света, скип невидимых чанков.
3. 🔜 Частицы: жёсткий лимит + приоритетные типы.
4. 🔜 Физика: скип коллизий для неподвижных сущностей, батчинг движения.
5. 🔜 HUD с FPS/графом и авто-тюнингом переключателей.
