# JVM arguments для Minecraft 26.2 / JDK 25

Эти флаги проверены по официальной документации OpenJDK/Oracle для Java 25.
**Они ещё не запущены на вашем конкретном JDK в этой песочнице.** Запустите
runtime-проверку перед использованием; collector и heap должны подбираться под
вашу машину, а не копироваться без измерений.

## Безопасные базовые варианты

Добавьте **только один** collector в JVM arguments лаунчера Minecraft. Размер heap
ниже — пример, увеличьте его только при достаточном объёме RAM.

### G1GC

```text
-Xms2G -Xmx4G -XX:+UseG1GC -XX:MaxGCPauseMillis=100
```

G1 — default collector в JDK 25. `MaxGCPauseMillis` является soft goal, не
garantee каждого pause. Для слабого CPU не стоит агрессивно уменьшать pause goal
или вручную настраивать множество G1 region/fragmentation флагов.

### ZGC

```text
-Xms2G -Xmx4G -XX:+UseZGC
```

В JDK 25 ZGC uses generational mode by default. Не добавляйте старый
`-XX:+ZGenerational`: он deprecated/удалён в зависимых releases. ZGC может
потреблять больше native/heap memory, поэтому сравните RSS и FPS с G1.

### Shenandoah

```text
-Xms2G -Xmx4G -XX:+UseShenandoahGC -XX:ShenandoahGCMode=generational
```

В JDK 25 generational Shenandoah является product feature; отдельный
`-XX:+UnlockExperimentalVMOptions` для этого mode не требуется. Если ваш сборка
JDK не поддерживает Shenandoah, JVM откажется запуститься — вернитесь к G1.

## Runtime-проверка на Windows

Скрипт проверяет, что JVM принимает flags и действительно selects requested GC.
Он пишет GC log во временную папку и не меняет launcher settings.

```text
powershell -ExecutionPolicy Bypass -File tools\test-jvm-args.ps1 -Gc G1
powershell -ExecutionPolicy Bypass -File tools\test-jvm-args.ps1 -Gc ZGC
powershell -ExecutionPolicy Bypass -File tools\test-jvm-args.ps1 -Gc Shenandoah
```

Можно передать другой heap, например `-HeapMb 6144`. Успешный выход означает,
что flags accepted на этом JDK; он ещё не доказывает лучший FPS. Сравните G1/ZGC/
Shenandoah в одной игре, с одинаковым world и settings, записывая FPS, TPS,
GC pauses и RSS. Не используйте `org.gradle.jvmargs` как способ настроить
installed Minecraft: этот property affects Gradle, а не game JVM.

## Официальные источники

- Oracle JDK 25 G1 tuning: https://docs.oracle.com/en/java/javase/25/gctuning/garbage-first-g1-garbage-collector1.html
- JEP 474, ZGC generational default: https://openjdk.org/jeps/474
- Red Hat OpenJDK 25 VM features (ZGC and Shenandoah): https://docs.redhat.com/en/documentation/red_hat_build_of_openjdk/25/html/release_notes_for_eclipse_temurin_25/openjdk25-features
- JEP 521, generational Shenandoah: https://bugs.openjdk.org/browse/JDK-8356990
