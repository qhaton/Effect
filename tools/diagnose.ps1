# Effect mod - Minecraft 26.2 diagnostics (target-jar API verification)
# Run from the project folder:  powershell -ExecutionPolicy Bypass -File tools\diagnose.ps1
# Output files are written NEXT TO THIS PROJECT (in the project folder) and
# printed to the console. Paste their content back.
#
# This script verifies ONLY the APIs the current Effect hooks depend on:
# particle budget, telemetry disable, interface FPS cap, entity render
# culling, the combined settings screen and the /effect command.

$ErrorActionPreference = 'Continue'
$proj = Split-Path -Parent $PSScriptRoot
$out  = Join-Path $proj 'effect-diagnose.txt'
$sb   = New-Object System.Text.StringBuilder
function W($m){ [void]$sb.AppendLine($m) }

W ("Effect diagnostics  " + (Get-Date))

# --- locate JDK / javap ---
$jdk = $null
foreach($p in @('C:\Program Files\Eclipse Adoptium','C:\Program Files\Microsoft','C:\Program Files\Java','C:\Program Files\Amazon Corretto')){
  if(Test-Path $p){
    $cand = Get-ChildItem $p -Directory -ErrorAction SilentlyContinue | Where-Object { $_.Name -match 'jdk-?2[45]' } | Select-Object -First 1
    if($cand){ $jdk = $cand.FullName; break }
  }
}
if(-not $jdk){ $jdk = $env:JAVA_HOME }
$javap = $null
if($jdk){ $javap = Join-Path $jdk 'bin\javap.exe' }
if(-not (Test-Path $javap)){
  $cmd = Get-Command javap -ErrorAction SilentlyContinue
  if($cmd){ $javap = $cmd.Source; if(-not $jdk){ $jdk = Split-Path -Parent (Split-Path -Parent $javap) } }
}
W ("JDK:   " + $jdk)
W ("javap: " + $javap + "  exists=" + (Test-Path $javap))
if(-not (Test-Path $javap)){
  W "FATAL: javap not found. Install JDK 25 or set JAVA_HOME."
  $sb.ToString() | Out-File -FilePath $out -Encoding utf8
  Write-Output $sb.ToString()
  exit 1
}

# --- locate Minecraft jars in the Loom cache ---
$loom = Join-Path $env:USERPROFILE '.gradle\caches\fabric-loom'
if(-not (Test-Path $loom)){ $loom = Join-Path $env:USERPROFILE '.gradle\caches\fabric-loom.1' }
function Find-Jar($name){
  if(-not (Test-Path $loom)){ return $null }
  (Get-ChildItem $loom -Recurse -Filter $name -ErrorAction SilentlyContinue | Select-Object -First 1).FullName
}
$merged = Find-Jar 'minecraft-merged-deobf-26.2.jar'
if(-not $merged){ $merged = Find-Jar 'minecraft-merged.jar' }
if(-not $merged){ $merged = Find-Jar 'minecraft-*.jar' }
$client = Find-Jar 'minecraft-client.jar'
W ("loom:   " + $loom)
W ("merged: " + $merged)
W ("client: " + $client)

# --- build classpath: minecraft jars + every cached module jar ---
$mods = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'
$alljars = ''
if(Test-Path $mods){
  $alljars = (Get-ChildItem $mods -Recurse -Filter *.jar -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }) -join ';'
}
# include the project's own compiled classes/jars so entrypoint probes are real
$projBits = @()
$classesDir = Join-Path $proj 'build\classes\java\main'
if(Test-Path $classesDir){ $projBits += $classesDir }
$libsDir = Join-Path $proj 'build\libs'
if(Test-Path $libsDir){
  $projBits += (Get-ChildItem $libsDir -Filter *.jar -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName })
}
$cp = (@($merged, $client) + $projBits + @($alljars)) -join ';'
W ("classpath entries: " + (($cp -split ';') | Where-Object { $_ }).Count)

# --- probe helpers (javap, no zip APIs -> robust) ---
function Probe($title,$class,$pattern){
  W ""
  W ("===== " + $title + " : " + $class + " =====")
  if(-not $class){ W "(no class name)"; return }
  try {
    $r = & $javap -cp $cp $class 2>&1
    if($pattern){ $r = $r | Select-String -Pattern $pattern }
    $r | ForEach-Object { W ([string]$_) }
  } catch { W ("javap error: " + $_) }
}

function ProbeFull($title,$class){
  W ""
  W ("===== " + $title + " : " + $class + " (full, incl. private) =====")
  if(-not $class){ W "(no class name)"; return }
  try {
    $r = & $javap -private -cp $cp $class 2>&1
    $r | ForEach-Object { W ([string]$_) }
  } catch { W ("javap error: " + $_) }
}

function Probe-Exists($class){
  try {
    $lines = @(& $javap -cp $cp $class 2>&1 | Select-Object -First 4)
    $s = ($lines -join "`n")
    if($s -match 'class not found|error:'){ W ("MISS " + $class) }
    elseif($s -match '\b(class|interface|enum|record)\b'){ W ("OK   " + $class) }
    else { W ("MISS " + $class + "  ->  " + (($lines | Select-Object -First 2) -join ' / ')) }
  } catch { W ("MISS " + $class + "  ->  " + $_) }
}

# Bytecode call-site scan: signatures cannot show WHERE a method is invoked,
# but mixin redirects depend on the call site, so this is defined up front.
function Probe-Bytecode($title, $class, $needle) {
  W ""
  W ("===== " + $title + " : " + $class + "  needle=" + $needle + " =====")
  try {
    $bc = & $javap -c -p -cp $cp $class 2>&1
    $current = '(top-level)'
    $hits = 0
    foreach ($line in $bc) {
      if ($line -match '^  \S.*\(.*\)' -or $line -match '^  static \{\};') {
        $current = $line.Trim()
      }
      if ($line -match [regex]::Escape($needle)) {
        W ("  [" + $current + "]")
        W ("    " + $line.Trim())
        $hits++
      }
    }
    if ($hits -eq 0) { W "  (no hits)" }
  } catch { W ("javap error: " + $_) }
}

# --- 1. particle budget hooks ---
W ""
W "===== 1. PARTICLE BUDGET (ParticleLimitMixin) ====="
Probe-Exists 'net.minecraft.client.particle.ParticleEngine'
Probe-Exists 'net.minecraft.client.particle.ParticleGroup'
Probe-Exists 'net.minecraft.client.particle.Particle'
Probe-Exists 'net.minecraft.client.particle.ParticleRenderType'
Probe-Exists 'net.minecraft.core.particles.ParticleOptions'
ProbeFull "ParticleEngine" 'net.minecraft.client.particle.ParticleEngine'
ProbeFull "ParticleGroup"  'net.minecraft.client.particle.ParticleGroup'
Probe "ParticleEngine targeted" 'net.minecraft.client.particle.ParticleEngine' 'createParticle| particles|particlesToAdd|add\('
Probe "Particle" 'net.minecraft.client.particle.Particle' 'public|protected'

# --- 2. telemetry disable hooks ---
W ""
W "===== 2. TELEMETRY DISABLE (ClientTelemetryMixin, MinecraftTelemetryMixin) ====="
Probe-Exists 'net.minecraft.client.telemetry.ClientTelemetryManager'
Probe-Exists 'net.minecraft.client.telemetry.TelemetryEventSender'
Probe-Exists 'net.minecraft.client.telemetry.TelemetryLogManager'
ProbeFull "ClientTelemetryManager" 'net.minecraft.client.telemetry.ClientTelemetryManager'
Probe "TelemetryEventSender" 'net.minecraft.client.telemetry.TelemetryEventSender' 'DISABLED|send|public'
Probe "TelemetryLogManager"  'net.minecraft.client.telemetry.TelemetryLogManager' 'open|close|public'
Probe "Minecraft telemetry"  'net.minecraft.client.Minecraft' 'allowsTelemetry|telemetry|Telemetry'

# --- 3. interface FPS cap hook ---
W ""
W "===== 3. INTERFACE FPS CAP (InterfaceFpsLimitMixin) ====="
Probe-Exists 'com.mojang.blaze3d.platform.FramerateLimitTracker'
Probe "FramerateLimitTracker" 'com.mojang.blaze3d.platform.FramerateLimitTracker' 'getFramerateLimit|public'
Probe "Minecraft run/gui/screen" 'net.minecraft.client.Minecraft' ' run\(| gui|screen|Screen|getFramerateLimit|FramerateLimitTracker'
ProbeFull "Minecraft (fields+methods of interest)" 'net.minecraft.client.Minecraft'

# --- 4. entity render culling hook ---
W ""
W "===== 4. ENTITY RENDER CULLING (EntityRenderCullMixin) ====="
Probe-Exists 'net.minecraft.client.renderer.entity.EntityRenderer'
Probe-Exists 'net.minecraft.client.renderer.culling.Frustum'
Probe-Exists 'net.minecraft.world.phys.AABB'
Probe-Exists 'net.minecraft.world.entity.Leashable'
Probe "Leashable methods" 'net.minecraft.world.entity.Leashable' 'isLeashed|getLeashData|mayBeLeashed'
Probe "EntityRenderer.shouldRender" 'net.minecraft.client.renderer.entity.EntityRenderer' 'shouldRender|render\('
Probe "Entity culling members" 'net.minecraft.world.entity.Entity' 'getBoundingBox|getVehicle|getPassengers|getX\(|getY\(|getZ\(|crosshair'
Probe "AABB" 'net.minecraft.world.phys.AABB' 'hasNaN|minX|maxX|public'
Probe "Minecraft camera" 'net.minecraft.client.Minecraft' 'getCameraEntity|crosshairPickEntity|getEntityPickRange'

# --- 5. combined settings screen ---
W ""
W "===== 5. SETTINGS SCREEN (EffectConfigScreen + helpers + EffectOptionsScreenMixin) ====="
Probe-Exists 'net.minecraft.client.gui.components.OptionsList'
Probe-Exists 'net.minecraft.client.gui.components.EditBox'
Probe-Exists 'net.minecraft.client.gui.components.AbstractSliderButton'
Probe-Exists 'net.minecraft.client.gui.components.StringWidget'
Probe-Exists 'net.minecraft.client.gui.layouts.LinearLayout'
Probe-Exists 'net.minecraft.client.gui.layouts.LayoutSettings'
Probe-Exists 'net.minecraft.client.gui.screens.options.OptionsSubScreen'
Probe-Exists 'net.minecraft.client.gui.screens.options.VideoSettingsScreen'
Probe-Exists 'net.minecraft.client.gui.screens.options.OptionsScreen'
Probe-Exists 'net.minecraft.client.gui.GuiGraphicsExtractor'
Probe-Exists 'net.minecraft.client.gui.Font'
Probe-Exists 'net.minecraft.client.gui.Gui'
Probe "Gui screen API" 'net.minecraft.client.gui.Gui' 'screen|setScreen|public'
Probe "Minecraft options/gui" 'net.minecraft.client.Minecraft' 'public net.minecraft.client.Options| gui'
Probe "OptionsScreen" 'net.minecraft.client.gui.screens.options.OptionsScreen' 'openScreenButton|init\(|video|Button'
ProbeFull "OptionsScreen" 'net.minecraft.client.gui.screens.options.OptionsScreen'
Probe "VideoSettingsScreen" 'net.minecraft.client.gui.screens.options.VideoSettingsScreen' 'init|OptionsList|public|protected'
Probe "OptionsList" 'net.minecraft.client.gui.components.OptionsList' 'add|public|protected|OptionsList\('
Probe "EditBox" 'net.minecraft.client.gui.components.EditBox' 'setValue|getValue|setFilter|setResponder|public'
Probe-Exists 'net.minecraft.client.OptionInstance'
Probe "OptionInstance" 'net.minecraft.client.OptionInstance' 'value|applyValue|public'

# --- 6. /effect command registration ---
W ""
W "===== 6. COMMAND REGISTRATION (EffectMod) ====="
Probe-Exists 'net.minecraft.commands.Commands'
Probe-Exists 'net.minecraft.commands.CommandSourceStack'
Probe "Commands" 'net.minecraft.commands.Commands' 'literal|register|dispatcher'
Probe "CommandSourceStack" 'net.minecraft.commands.CommandSourceStack' 'sendSuccess|sendFailure|getPlayer|public'
Probe "Component" 'net.minecraft.network.chat.Component' 'literal|translatable|public'
W ""
W "===== Fabric API: CommandRegistrationCallback ====="
$fapi = @()
if(Test-Path $mods){
  $fapi = Get-ChildItem $mods -Recurse -Filter *.jar -ErrorAction SilentlyContinue | Where-Object { $_.FullName -match 'fabric-api' }
}
$jartool = Join-Path $jdk 'bin\jar.exe'
foreach($f in $fapi){
  if(Test-Path $jartool){
    $e = & $jartool tf $f.FullName 2>&1 | Where-Object { $_ -match 'CommandRegistrationCallback' }
    if($e){ W ("-- " + $f.Name); $e | ForEach-Object { W ([string]$_) } }
  }
}
if(-not $fapi){ W "no fabric-api jars found in modules-2 cache" }

W ""
W "===== 6b. CLIENT COMMAND API (EffectModClient /effect status) ====="
Probe-Exists 'net.fabricmc.fabric.api.client.command.v2.ClientCommands'
Probe "ClientCommands" 'net.fabricmc.fabric.api.client.command.v2.ClientCommands' 'literal|static'
Probe "ClientCommandRegistrationCallback" 'net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback' 'EVENT|register'
Probe "FabricClientCommandSource" 'net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource' 'sendFeedback|sendError|getPlayer|public'

# --- 7. entrypoint / config sanity ---
W ""
W "===== 7. ENTRYPOINTS & CONFIG CLASSES ====="
Probe-Exists 'dev.effect.EffectMod'
Probe-Exists 'dev.effect.client.EffectModClient'
Probe-Exists 'dev.effect.EffectConfig'
Probe-Exists 'dev.effect.client.EffectConfigScreen'
Probe-Exists 'dev.effect.mixin.client.ParticleLimitMixin'
Probe-Exists 'dev.effect.mixin.client.ClientTelemetryMixin'
Probe-Exists 'dev.effect.mixin.client.MinecraftTelemetryMixin'
Probe-Exists 'dev.effect.mixin.client.InterfaceFpsLimitMixin'
Probe-Exists 'dev.effect.mixin.client.EntityRenderCullMixin'
Probe-Exists 'dev.effect.mixin.client.EffectOptionsScreenMixin'
Probe-Exists 'dev.effect.mixin.client.FluidRendererMixin'
Probe-Exists 'dev.effect.mixin.client.BlockBehaviourMixin'
Probe-Exists 'dev.effect.mixin.client.LevelRendererMixin'
Probe-Exists 'dev.effect.client.ConnectedGlass'
Probe-Exists 'dev.effect.client.EffectModMenu'
Probe-Exists 'com.terraformersmc.modmenu.api.ModMenuApi'
W ""
W "NOTE: dev.effect.* classes only exist after 'gradlew.bat build' or in the"
W "loom dev-compile output. A MISS here means compile first, not a bad mixin."

# --- 8. BYTECODE: real call sites (javap -c) ---
# Probe-Bytecode is defined near the top of this script; the scans below
# verify the call sites that our mixins depend on.
W ""
W "===== 8. BYTECODE SCAN (javap -c, real call sites) ====="
Probe-Bytecode "frame-limit call sites" 'net.minecraft.client.Minecraft' 'getFramerateLimit:'
Probe-Bytecode "shouldRender callers" 'net.minecraft.client.renderer.entity.EntityRenderDispatcher' 'shouldRender:'
Probe-Bytecode "openScreenButton call sites" 'net.minecraft.client.gui.screens.options.OptionsScreen' 'Method openScreenButton:'
Probe-Bytecode "video key literal" 'net.minecraft.client.gui.screens.options.OptionsScreen' 'String options.video'
Probe-Bytecode "VideoSettingsScreen construction" 'net.minecraft.client.gui.screens.options.OptionsScreen' 'VideoSettingsScreen.'
Probe-Bytecode "fluid tesselate entry" 'net.minecraft.client.renderer.block.FluidRenderer' 'tesselate:'
Probe-Bytecode "water tint call (transparent water)" 'net.minecraft.client.renderer.block.FluidRenderer' 'colorInWorld:'
Probe-Bytecode "skipRendering hook (connected glass)" 'net.minecraft.world.level.block.state.BlockBehaviour' 'skipRendering:'
Probe-Bytecode "shouldRenderFace caller" 'net.minecraft.world.level.block.Block' 'shouldRenderFace:'
Probe "connected glass wrapper registration" 'dev.effect.client.ConnectedGlassModels' 'modifyBlockModelAfterBake'
Probe "connected glass transform (UV crop)" 'dev.effect.client.ConnectedGlass' 'transformQuad'
Probe-Bytecode "fabric renderer redirect (why vanilla hooks are dead)" 'net.minecraft.client.renderer.chunk.SectionCompiler' 'AltModelBlockRenderer'
Probe "fabric QuadTransform API" 'net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform' 'transform'
Probe "fabric wrapper base" 'net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel' 'emitQuads'
Probe "baked-quad UV packing" 'net.minecraft.client.model.geom.builders.UVPair' 'pack|unpack'
Probe "sprite UV mapping (0..1 local)" 'net.minecraft.client.renderer.texture.TextureAtlasSprite' 'getU|getV'
Probe-Bytecode "draw prep call site (vertical limit)" 'net.minecraft.client.renderer.LevelRenderer' 'prepareChunkRenders:'
Probe-Bytecode "draw prep section iterator" 'net.minecraft.client.renderer.LevelRenderer' 'listIterator:'
Probe-Bytecode "block entity extraction iterator" 'net.minecraft.client.renderer.extract.LevelExtractor' 'extractVisibleBlockEntities:'
Probe "main camera accessor" 'net.minecraft.client.renderer.GameRenderer' 'mainCamera'
Probe "vertical limit config field" 'dev.effect.EffectConfig' 'verticalSectionLimit'

W ""
W "===== 9. BATCH-2 WAVE-1 (leaf culling, pause menu, crosshair, UI cap) ====="
Probe-Exists 'net.minecraft.world.level.block.LeavesBlock'
Probe-Bytecode "leaf/glass skipRendering hook" 'net.minecraft.world.level.block.state.BlockBehaviour' 'skipRendering:'
Probe "UI FPS cap constant" 'dev.effect.EffectConfig' 'INTERFACE_FPS_LIMIT'
Probe-Exists 'dev.effect.mixin.client.BlockBehaviourMixin'
Probe-Exists 'dev.effect.mixin.client.PauseScreenMixin'
Probe-Exists 'dev.effect.mixin.client.GuiGraphicsExtractorMixin'
Probe-Exists 'net.minecraft.client.gui.screens.PauseScreen'
Probe-Bytecode "pause grid row helper addChild" 'net.minecraft.client.gui.layouts.GridLayout$RowHelper' 'addChild:'
Probe "pause button redirect" 'dev.effect.mixin.client.PauseScreenMixin' 'RowHelper;add'
Probe-Exists 'net.minecraft.client.gui.Hud'
Probe-Bytecode "crosshair blit call site" 'net.minecraft.client.gui.Hud' 'blitSprite:'
Probe-Bytecode "crosshair 6->7 delegation (runtime truth)" 'net.minecraft.client.gui.GuiGraphicsExtractor' 'blitSprite:(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V'
Probe "crosshair centering redirect" 'dev.effect.mixin.client.GuiGraphicsExtractorMixin' 'effect$centerCrosshair'
Probe "clean menu background field" 'dev.effect.EffectConfig' 'cleanMenuBackground'
Probe "fog distance scale hook" 'dev.effect.mixin.client.AtmosphericFogEnvironmentMixin' 'effect$fogDistanceScale'
Probe "fog scale config field" 'dev.effect.EffectConfig' 'fogDistanceScale'
Probe "client sort engine" 'dev.effect.client.ClientSort' 'sortRegion'
Probe "sort key mapping" 'dev.effect.client.EffectModClient' 'SORT_KEY'
Probe "ore glow wrapper" 'dev.effect.client.OreGlowModels' 'OreBlockStateModel'
Probe "ore glow mask interpolate" 'dev.effect.client.OreGlowModels' 'interpolateUv'
Probe "sky smoothing hook" 'dev.effect.mixin.client.SkyRendererMixin' 'effect$smoothSkyColor'
Probe "sort button mixin" 'dev.effect.mixin.client.InventorySortButtonMixin' 'effect$addSortButton'
Probe "inventory sort button accessor" 'dev.effect.mixin.client.ScreenAccessor' 'effect$addRenderableWidget'
Probe "sort button class" 'dev.effect.client.SortButton' 'extractContents'
Probe "sort button screen accessor" 'dev.effect.mixin.client.AbstractContainerScreenAccessor' 'effect$getLeftPos'
Probe-Bytecode "vanilla floor(D)I in compileSections (runtime truth)" 'net.minecraft.client.renderer.LevelRenderer' 'floor:(D)I'

W ""
W "===== 10. BATCH-2 WAVE-2 (C418 music, smooth scroll, hover, flat items) ====="
Probe-Exists 'net.minecraft.client.sounds.SoundManager'
Probe-Bytecode "sound registration entry" 'net.minecraft.client.sounds.SoundManager$Preparations' 'handleRegistration:'
Probe "music filter redirect" 'dev.effect.mixin.client.SoundManagerMixin' 'getSounds()'
Probe "only C418 config field" 'dev.effect.EffectConfig' 'onlyC418Music'
Probe-Exists 'net.minecraft.client.gui.components.AbstractScrollArea'
Probe-Exists 'dev.effect.mixin.client.CreativeModeInventoryScreenMixin'
Probe-Exists 'dev.effect.mixin.client.AbstractContainerScreenAccessor'
Probe-Exists 'dev.effect.mixin.client.TitleScreenMixin'
Probe-Exists 'dev.effect.mixin.client.SelectWorldScreenMixin'
Probe-Exists 'dev.effect.mixin.client.AbstractSelectionListMixin'
Probe "vanilla version-line redirect" 'dev.effect.mixin.client.TitleScreenMixin' 'text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V'
Probe "no forge imports in sources" 'dev.effect.mixin.client.TitleScreenMixin' 'net.minecraftforge.internal'
Probe-Bytecode "scroll setter call site" 'net.minecraft.client.gui.components.AbstractScrollArea' 'setScrollAmount:'
Probe "smooth scroll mixin" 'dev.effect.mixin.client.AbstractScrollAreaMixin' 'extractScrollbar'
Probe-Exists 'net.minecraft.client.gui.components.AbstractButton'
Probe-Exists 'dev.effect.client.EffectSettingRow'
Probe "hover underline mixin" 'dev.effect.mixin.client.AbstractButtonMixin' 'extractWidgetRenderState'
Probe-Exists 'net.minecraft.client.renderer.entity.ItemEntityRenderer'
Probe-Bytecode "item submit call site" 'net.minecraft.client.renderer.entity.ItemEntityRenderer' 'submitMultipleFromCount:'
Probe "flat item config field" 'dev.effect.EffectConfig' 'flatItemDrops'
Probe-Exists 'dev.effect.client.GroundedItemState'

W ""
W "===== 11. BATCH-2 WAVE-3 (blur all GUIs, smooth fog, clean F3, search) ====="
Probe-Bytecode "in-game UI background branch" 'net.minecraft.client.gui.screens.Screen' 'extractTransparentBackground:'
Probe "blur-all-guis redirect" 'dev.effect.mixin.client.ScreenMixin' 'extractBackground'
Probe "blur all guis config field" 'dev.effect.EffectConfig' 'blurAllGuis'
Probe-Bytecode "fog base color call" 'net.minecraft.client.renderer.fog.FogRenderer' 'getBaseColor:'
Probe "smooth fog redirect" 'dev.effect.mixin.client.FogRendererMixin' 'computeFogColor'
Probe "smooth biome fog config field" 'dev.effect.EffectConfig' 'smoothBiomeFog'
Probe-Exists 'net.minecraft.client.gui.components.debug.DebugScreenEntryList'
Probe "clean F3 hook" 'dev.effect.mixin.client.DebugScreenEntryListMixin' 'resetStatuses'
Probe "clean F3 config field" 'dev.effect.EffectConfig' 'cleanF3'
Probe-Exists 'net.minecraft.client.renderer.debug.DebugRenderer'
Probe "debug-renderer skip hook" 'dev.effect.mixin.client.DebugRendererMixin' 'effect$skipIdleDebugRenderers'
Probe-Exists 'net.minecraft.client.gui.components.EditBox'
Probe "settings search box" 'dev.effect.client.EffectConfigScreen' 'applySearch'

W ""
W "===== 12. BATCH-2 WAVE-4 (fast language, Ksyxis join, FastQuit) ====="
Probe-Exists 'net.minecraft.client.gui.screens.options.LanguageSelectScreen'
Probe "fast language redirect" 'dev.effect.mixin.client.LanguageSelectScreenMixin' 'reloadResourcePacks'
Probe "fast language config field" 'dev.effect.EffectConfig' 'fastLanguageSwitch'
Probe-Bytecode "world load delay call" 'net.minecraft.client.Minecraft' 'doWorldLoad:'
Probe "fake delay constant hook" 'dev.effect.mixin.client.MinecraftJoinMixin' 'LevelLoadTracker'
Probe-Exists 'net.minecraft.server.network.config.PrepareSpawnTask'
Probe "join area radius hook" 'dev.effect.mixin.client.PrepareSpawnTaskPreparingMixin' 'lambda$tick$0'
Probe "join keep-alive hook" 'dev.effect.mixin.client.PrepareSpawnTaskReadyMixin' 'keepAlive'
Probe "fast world join config field" 'dev.effect.EffectConfig' 'fastWorldJoin'
Probe-Bytecode "disconnect wait loop" 'net.minecraft.client.Minecraft' 'isShutdown:'
Probe "fast quit redirect" 'dev.effect.mixin.client.MinecraftDisconnectMixin' 'isShutdown'
Probe "background save registry" 'dev.effect.client.BackgroundSaves' 'register'
Probe "fast quit config field" 'dev.effect.EffectConfig' 'fastQuit'
Probe-Exists 'net.minecraft.client.gui.screens.worldselection.WorldOpenFlows'
Probe "world open wait hook" 'dev.effect.mixin.client.WorldOpenFlowsMixin' 'openWorld'

W ""
W "===== 13. BATCH-2 WAVE-5 (dynamic lights) ====="
Probe-Bytecode "light coords call sites" 'net.minecraft.util.LightCoordsUtil' 'getLightCoords:'
Probe "dynamic light mixin hook" 'dev.effect.mixin.client.LightCoordsUtilMixin' 'effect$dynamicLight'
Probe "dynamic light engine" 'dev.effect.client.DynamicLights' 'blockLightAt'
Probe "dynamic lights config field" 'dev.effect.EffectConfig' 'dynamicLights'
Probe "light tick registration" 'dev.effect.client.EffectModClient' 'ClientTickEvents'
Probe "block light emission API" 'net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase' 'getLightEmission'
Probe "glowing ores table" 'dev.effect.client.GlowingOres' 'level'
Probe-Exists 'net.minecraft.world.item.BlockItem'
Probe-Bytecode "cloud color call site" 'net.minecraft.client.renderer.LevelRenderer' 'addCloudsPass:'
Probe "gradient cloud hook" 'dev.effect.mixin.client.LevelRendererMixin' 'effect$gradientCloudColor'
Probe "gradient clouds config field" 'dev.effect.EffectConfig' 'gradientClouds'
Probe-Bytecode "sync rebuild call site" 'net.minecraft.client.renderer.LevelRenderer' 'compileSections:'
Probe-Bytecode "sync rebuild entry point" 'net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection' 'compileSync:'
Probe-Bytecode "block entity extractor owner" 'net.minecraft.client.renderer.extract.LevelExtractor' 'setSectionRangeDirty:'
Probe "block entities vertical limit hook" 'dev.effect.mixin.client.LevelExtractorMixin' 'effect$verticalSectionLimitOnBlockEntities'
Probe "sync rebuild budget hook" 'dev.effect.mixin.client.LevelRendererMixin' 'effect$budgetSyncRebuild'
Probe "smooth chunk updates field" 'dev.effect.EffectConfig' 'smoothChunkUpdates'

W ""
W "===== 14. RUNTIME TRUTH (installed jar + game config + log) ====="
Add-Type -AssemblyName System.IO.Compression.FileSystem -ErrorAction SilentlyContinue
function Test-JarMixins($jarPath){
  try {
    $zip = [System.IO.Compression.ZipFile]::OpenRead($jarPath)
    $names = $zip.Entries | ForEach-Object { $_.FullName }
    $zip.Dispose()
    W ("  TitleScreenMixin          : " + [bool]($names -contains 'dev/effect/mixin/client/TitleScreenMixin.class'))
    W ("  GuiGraphicsExtractorMixin : " + [bool]($names -contains 'dev/effect/mixin/client/GuiGraphicsExtractorMixin.class'))
    W ("  ScreenAccessor            : " + [bool]($names -contains 'dev/effect/mixin/client/ScreenAccessor.class'))
    W ("  HudMixin (must be GONE)   : " + [bool]($names -contains 'dev/effect/mixin/client/HudMixin.class'))
  } catch { W ("  (zip read error: " + $_.Exception.Message + ")") }
}
$builtDir = Join-Path $PSScriptRoot "..\build\libs"
$built = $null
if(Test-Path $builtDir){
  $built = Get-ChildItem -Path $builtDir -Filter "effect-*.jar" -ErrorAction SilentlyContinue | Where-Object { $_.Name -notlike '*-sources*' -and $_.Name -notlike '*-javadoc*' } | Sort-Object LastWriteTime -Descending | Select-Object -First 1
}
if($built){
  W ("built jar : " + $built.FullName)
  W ("  built at  : " + $built.LastWriteTime)
  Test-JarMixins $built.FullName
} else {
  W "built jar NOT FOUND (run .\gradlew.bat build first)"
}
$roots = @()
foreach($p in @("$env:APPDATA\PrismLauncher\instances", "$env:APPDATA\PrismLauncher", "$env:APPDATA\.minecraft", "$env:APPDATA\MultiMC\instances", "$env:APPDATA\ElyPrismLauncher", "$env:LOCALAPPDATA\ElyPrismLauncher", "$env:USERPROFILE\Downloads", "$env:USERPROFILE\Desktop")){
  if(Test-Path $p){ $roots += $p }
}
$installed = @()
foreach($r in $roots){
  $installed += Get-ChildItem -Path $r -Recurse -Filter "effect-*.jar" -ErrorAction SilentlyContinue -Depth 5 | Where-Object { $_.FullName -match '\\mods\\' }
}
$installed = $installed | Sort-Object FullName -Unique
if($installed.Count -gt 0){
  foreach($j in $installed){
    W ("installed : " + $j.FullName)
    W ("  copied at : " + $j.LastWriteTime)
    if($built -and $j.LastWriteTime -lt $built.LastWriteTime.AddSeconds(-5)){
      W "  !! STALE JAR: older than the fresh build - copy build\libs\effect-1.3.0.jar into this mods folder again"
    }
    Test-JarMixins $j.FullName
    # code markers inside the INSTALLED jar (what the game actually runs)
    try {
      $zip = [System.IO.Compression.ZipFile]::OpenRead($j.FullName)
      function Get-EntryText($zip,$name){ $e = $zip.GetEntry($name); if($e){ $r2 = New-Object System.IO.StreamReader($e.Open()); $t = $r2.ReadToEnd(); $r2.Dispose(); $t } else { $null } }
      $cg = Get-EntryText $zip 'dev/effect/client/ConnectedGlass.class'
      W ("  glass transform marker (transformQuad) : " + ($cg -ne $null -and $cg.Contains('transformQuad')))
      W ("  glass wrapper class present            : " + [bool]($names -contains 'dev/effect/client/ConnectedGlassModels.class'))
      $gg = Get-EntryText $zip 'dev/effect/mixin/client/GuiGraphicsExtractorMixin.class'
      W ("  small-crosshair marker (hud/crosshair) : " + ($gg -ne $null -and $gg.Contains('hud/crosshair')))
      $mjson = Get-EntryText $zip 'effect.client.mixins.json'
      if($mjson){
        $mj = ($mjson | ConvertFrom-Json)
        W ("  mixins inside jar : " + $mj.mixins.Count + " | TitleScreen: " + ($mj.mixins -contains 'TitleScreenMixin') + " | GuiGraphicsExtractor: " + ($mj.mixins -contains 'GuiGraphicsExtractorMixin'))
      }
      $zip.Dispose()
    } catch { W ("  (marker read error: " + $_.Exception.Message + ")") }
    # game config near this jar (instance dir = two levels up from mods)
    $mcDir = Split-Path -Parent (Split-Path -Parent $j.FullName)
    foreach($cfg in @((Join-Path $mcDir "config\effect.json"), (Join-Path (Split-Path -Parent $mcDir) "config\effect.json"))){
      if(Test-Path $cfg){
        W ("  config    : " + $cfg)
        Get-Content $cfg -Raw | ForEach-Object { $_.Trim() } | ForEach-Object { W ("    " + $_) }
        break
      }
    }
    $log = Join-Path $mcDir "logs\latest.log"
    if(-not (Test-Path $log)){ $log = Join-Path (Split-Path -Parent $mcDir) "logs\latest.log" }
    if(Test-Path $log){
      $hits = Get-Content $log -ErrorAction SilentlyContinue | Select-String -Pattern "effect.client.mixins|Effect |dev\.effect|ERROR|Mixin apply" | Select-Object -First 15
      foreach($h in $hits){ W ("  LOG | " + $h.Line.Trim()) }
    }
  }
} else {
  W "no effect jar found in known mods folders - searched: " + ($roots -join ', ')
}

W ""
W "===== 15. OFFICIAL TRUTH: glass registration + title text overloads + Screen members ====="
if($javap){
  $blocksDump = @(& $javap -c -p -cp $cp net.minecraft.world.level.block.Blocks 2>&1)
  foreach($pat in @('GLASS:', 'GLASS_PANE:', 'TINTED_GLASS:')){
    $m = $blocksDump | Select-String -Pattern ('putfield.*Field ' + $pat) | Select-Object -First 1
    if($m){
      $idx = [Math]::Max(0, $m.LineNumber - 2)
      $lo = [Math]::Max(0, $idx - 8)
      W ("  --- registration of " + $pat.TrimEnd(':') + " (putfield + 8 preceding lines) ---")
      foreach($ln in $blocksDump[$lo..$idx]){ W ("    " + $ln.Trim()) }
    } else {
      W ("  " + $pat.TrimEnd(':') + " putfield NOT FOUND")
    }
  }
  $titleDump = @(& $javap -c -p -cp $cp net.minecraft.client.gui.screens.TitleScreen 2>&1)
  W "  --- TitleScreen text/extract/realms bytecode ---"
  $titleDump | Select-String -Pattern 'Method text:|extractRenderState|realmsNotificationsEnabled|Method init:' | Select-Object -First 16 | ForEach-Object { W ("    " + $_.Line.Trim()) }
  $screenDump = @(& $javap -p -cp $cp net.minecraft.client.gui.screens.Screen 2>&1)
  W "  --- Screen declared members (accessor ground truth) ---"
  $screenDump | Select-String -Pattern 'addRenderableWidget|removeWidget|extractMenuBackground|extractBlurredBackground|extractTransparentBackground' | ForEach-Object { W ("    " + $_.Line.Trim()) }
} else {
  W "  javap not available - skipped"
}

$sb.ToString() | Out-File -FilePath $out -Encoding utf8
W ""
W ("SAVED TO: " + $out)
Write-Output $sb.ToString()
