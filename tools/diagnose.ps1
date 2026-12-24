# Effect mod - Minecraft 26.2 diagnostics
# Run from the project folder:  powershell -ExecutionPolicy Bypass -File tools\diagnose.ps1
# Output files are written NEXT TO THIS PROJECT (in the project folder) and
# printed to the console. Paste their content back.

$ErrorActionPreference = 'Continue'
$proj = Split-Path -Parent $PSScriptRoot
$out  = Join-Path $proj 'effect-diagnose.txt'
$sb   = New-Object System.Text.StringBuilder
function W($m){ [void]$sb.AppendLine($m) }

W ("Effect diagnostics  " + (Get-Date))

# --- locate tools ---
$jdk = $null
foreach($p in @('C:\Program Files\Eclipse Adoptium','C:\Program Files\Microsoft','C:\Program Files\Java')){
  if(Test-Path $p){ $jdk = (Get-ChildItem $p -Directory -ErrorAction SilentlyContinue | Where-Object { $_.Name -match 'jdk-?25' } | Select-Object -First 1).FullName; if($jdk){break} }
}
if(-not $jdk){ $jdk = $env:JAVA_HOME }
$javap = Join-Path $jdk 'bin\javap.exe'
W ("JDK:   " + $jdk)
W ("javap: " + (Test-Path $javap))

# --- locate jars ---
$loom = Join-Path $env:USERPROFILE '.gradle\caches\fabric-loom'
function Find-Jar($name){ (Get-ChildItem $loom -Recurse -Filter $name -ErrorAction SilentlyContinue | Select-Object -First 1).FullName }
$merged = Find-Jar 'minecraft-merged-deobf-26.2.jar'
if(-not $merged){ $merged = Find-Jar 'minecraft-merged.jar' }
$client = Find-Jar 'minecraft-client.jar'
W ("merged: " + $merged)
W ("client: " + $client)

# --- build classpath ---
$mods = Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'
$alljars = (Get-ChildItem $mods -Recurse -Filter *.jar -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }) -join ';'
$cp = "$merged;$client;$alljars"

# --- probe signatures with javap (no zip APIs needed -> robust) ---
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

# Full private signatures are needed for mixins that access fields or coordinates.
# Keep this separate from Probe so the original public-API output stays readable.
function ProbeFull($title,$class){
  W ""
  W ("===== " + $title + " : " + $class + " (private) =====")
  if(-not $class){ W "(no class name)"; return }
  try {
    $r = & $javap -private -cp $cp $class 2>&1
    $r | ForEach-Object { W ([string]$_) }
  } catch { W ("javap error: " + $_) }
}

# discovery: find exact FQCN of the commands registrar by trying candidates
W ""
W "===== discovery: commands registrar ====="
foreach($c in @('net.minecraft.commands.Commands','net.minecraft.server.commands.Commands','net.minecraft.commands.CommandDispatcher')){
  $r = & $javap -cp $cp $c 2>&1 | Select-String -Pattern 'literal'
  if($r){ W ("FOUND " + $c); $r | ForEach-Object { W ([string]$_) } } else { W ("no   " + $c) }
}

Probe "Entity"            "net.minecraft.world.entity.Entity"                 "void tick|distanceTo|hasPassenger|isPassenger|level\(|getCommandSenderWorld|getX\(|getY\(|getZ\("
Probe "EntityRenderer"    "net.minecraft.client.renderer.entity.EntityRenderer" "render"
Probe "Minecraft"         "net.minecraft.client.Minecraft"                    "getInstance|public .*player"
Probe "LocalPlayer"       "net.minecraft.client.player.LocalPlayer"           "getX|getY|getZ"
Probe "CommandSourceStack" "net.minecraft.commands.CommandSourceStack"        "sendSuccess|getPlayer|sendFailure"
Probe "Component"         "net.minecraft.network.chat.Component"              "literal"
Probe "ServerLevel"       "net.minecraft.server.level.ServerLevel"            "players|ServerPlayer"

# --- class-name discovery using javap only (no ZipFile type needed) ---
W ""
W "===== discovery: exact FQCN guesses ====="
$cands = @(
 'net.minecraft.commands.Commands',
 'net.minecraft.commands.CommandSourceStack',
 'net.minecraft.commands.CommandBuildContext',
 'net.minecraft.network.chat.Component',
 'net.minecraft.server.level.ServerLevel',
 'net.minecraft.world.level.Level',
 'net.minecraft.client.player.LocalPlayer',
 'net.minecraft.server.level.ServerPlayer',
 'net.minecraft.world.entity.player.Player',
 'net.minecraft.client.renderer.entity.EntityRenderer'
)
foreach($c in $cands){
  $r = & $javap -cp $cp $c 2>&1 | Select-Object -First 1
  if(([string]$r) -match 'class |interface |enum '){ W ("OK   " + $c) } else { W ("MISS " + $c + "  ->  " + ([string]$r)) }
}

# --- Fabric API command classes ---
W ""
W "===== Fabric API command classes ====="
$fapi = Get-ChildItem $mods -Recurse -Filter *.jar -ErrorAction SilentlyContinue | Where-Object { $_.FullName -match 'fabric-api' }
foreach($f in $fapi){
  $jartool = Join-Path $jdk 'bin\jar.exe'
  if(Test-Path $jartool){
    $e = & $jartool tf $f.FullName 2>&1 | Where-Object { $_ -match 'command/v2|CommandRegistrationCallback' }
    if($e){ W ("-- " + $f.Name); $e | ForEach-Object { W ([string]$_) } }
  }
}

# --- LIGHT ENGINE (for step 2) ---
W ""
W "===== discovery: light engine classes ====="
$lightcands = @(
 'net.minecraft.world.level.lighting.LevelLightEngine',
 'net.minecraft.world.level.lighting.LightEngine',
 'net.minecraft.world.level.lighting.LightEventListener',
 'net.minecraft.client.multiplayer.ClientLevel',
 'net.minecraft.client.renderer.LevelRenderer',
 'net.minecraft.client.renderer.LightTexture',
 'net.minecraft.world.level.chunk.LevelChunk',
 'net.minecraft.world.level.chunk.LightChunk'
)
foreach($c in $lightcands){
  $r = & $javap -cp $cp $c 2>&1 | Select-Object -First 1
  if(([string]$r) -match 'class |interface |enum '){ W ("OK   " + $c) } else { W ("MISS " + $c + "  ->  " + ([string]$r)) }
}

Probe "LevelLightEngine" "net.minecraft.world.level.lighting.LevelLightEngine" "Light|light|checkBlock|updateSection|runLightUpdates|hasLightWork|relightDataLayer|setLightEnabled|queueSectionData|retainData|onBlockEmissionIncrease|procLight"
Probe "LevelRenderer"    "net.minecraft.client.renderer.LevelRenderer"        "renderLevel|compileSections|updateDirtyChunks|renderChunkLayer|allChanged|setSectionDirty|light"
Probe "LightTexture"     "net.minecraft.client.renderer.LightTexture"         "turnOnLightLayer|turnOffLightLayer|updateLightTexture|light"
Probe "ClientLevel"      "net.minecraft.client.multiplayer.ClientLevel"       "getLightEngine|LevelLightEngine|light"

# --- CHUNKS / RENDER DISTANCE (for extra task #3) ---
W ""
W "===== discovery: chunk / render classes ====="
$chunkcands = @(
 'net.minecraft.client.multiplayer.ClientChunkCache',
 'net.minecraft.client.multiplayer.ClientLevel',
 'net.minecraft.client.renderer.LevelRenderer',
 'net.minecraft.client.renderer.ViewArea',
 'net.minecraft.client.renderer.chunk.SectionRenderDispatcher',
 'net.minecraft.server.level.ChunkMap',
 'net.minecraft.server.level.ServerChunkCache',
 'net.minecraft.world.level.chunk.LevelChunk',
 'net.minecraft.world.level.chunk.status.ChunkStatus'
)
foreach($c in $chunkcands){
  $r = & $javap -cp $cp $c 2>&1 | Select-Object -First 1
  if(([string]$r) -match 'class |interface |enum '){ W ("OK   " + $c) } else { W ("MISS " + $c + "  ->  " + ([string]$r)) }
}
Probe "ClientChunkCache" "net.minecraft.client.multiplayer.ClientChunkCache" "updateViewCenter|updateViewRadius|drop|Chunk|radius|center|view"
Probe "ViewArea"         "net.minecraft.client.renderer.ViewArea"           "update|radius|center|Renderer|setViewDistance|getViewDistance| reposition"
Probe "LevelRenderer2"   "net.minecraft.client.renderer.LevelRenderer"      "renderDistance|compileSections|setupRender|visibleSections|countRenderedSections"

# --- RenderSection fields (for vertical chunk culling) ---
W ""
W "===== RenderSection internals (vertical cull) ====="
Probe "RenderSection"    'net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection' "getOrigin|getX|getY|getZ|origin|public|int "
Probe "SectionPos"       "net.minecraft.core.SectionPos"                    "x\(|y\(|z\(|blockToSection|asLong|origin"
Probe "Options"          "net.minecraft.client.Options"                     "renderDistance|simulationDistance|GraphicsMode|getRenderDistance"

# --- LANGUAGE (for extra task #2: fast language reload) ---
W ""
W "===== discovery: language classes ====="
$langcands = @(
 'net.minecraft.client.resources.language.LanguageManager',
 'net.minecraft.locale.Language',
 'net.minecraft.client.resources.language.ClientLanguage',
 'net.minecraft.server.packs.resources.ReloadableResourceManager',
 'net.minecraft.client.Minecraft'
)
foreach($c in $langcands){
  $r = & $javap -cp $cp $c 2>&1 | Select-Object -First 1
  if(([string]$r) -match 'class |interface |enum '){ W ("OK   " + $c) } else { W ("MISS " + $c + "  ->  " + ([string]$r)) }
}
Probe "LanguageManager"  "net.minecraft.client.resources.language.LanguageManager" "setSelected|onResourceManagerReload|getLanguage|Language|reload"
Probe "Language"         "net.minecraft.locale.Language"                           "getInstance|getLanguage|reload"

# --- STARTUP (for extra task #1: fast launch) ---
W ""
W "===== discovery: startup / loading classes ====="
Probe "MinecraftRun"     "net.minecraft.client.Minecraft"                    "run\(|<init>|constructWidget|createContext|reloadResourceManager|setScreen"
Probe "RasterMain"       "net.minecraft.client.main.Main"                    "main\("

# --- FULL INTERNALS FOR VERTICAL CHUNK CULLING AND PARTICLE LIMIT ---
# These probes intentionally include private fields. The public-only probes above
# are not enough to implement a safe 26.2 mixin.
ProbeFull "LevelRenderer full"       'net.minecraft.client.renderer.LevelRenderer'
ProbeFull "RenderSection full"       'net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection'
ProbeFull "SectionPos full"          'net.minecraft.core.SectionPos'
ProbeFull "ClientLevel full"         'net.minecraft.client.multiplayer.ClientLevel'
ProbeFull "ParticleEngine full"      'net.minecraft.client.particle.ParticleEngine'
ProbeFull "ParticleGroup full"       'net.minecraft.client.particle.ParticleGroup'
ProbeFull "Particle full"            'net.minecraft.client.particle.Particle'

$sb.ToString() | Out-File -FilePath $out -Encoding utf8
W ""
W ("SAVED TO: " + $out)
Write-Output $sb.ToString()
