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

- Custom connected glass, internal-border removal, water refraction/reflection и
  correct water/glass sorting require verified 26.2 model/render-state/shader APIs.
  Пока в этом stages используются только vanilla transparency options; не считайте
  placeholder tab implemented rendering.
- Transparent sorting с water и colored glass нужно проверять в real game, включая
  panes, underwater camera и improved transparency on/off.
