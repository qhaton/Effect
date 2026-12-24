# Runtime check for the candidate JDK 25 GC arguments.
# Usage: powershell -ExecutionPolicy Bypass -File tools\test-jvm-args.ps1 -Gc G1
param(
    [ValidateSet('G1', 'ZGC', 'Shenandoah')]
    [string]$Gc = 'G1',
    [int]$HeapMb = 4096
)

$ErrorActionPreference = 'Stop'
if ($HeapMb -lt 512) { throw 'HeapMb must be at least 512.' }

$java = $null
if ($env:JAVA_HOME) {
    $candidate = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (Test-Path $candidate) { $java = $candidate }
}
if (-not $java) {
    $command = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($command) { $java = $command.Source }
}
if (-not $java -or -not (Test-Path $java)) {
    throw 'java.exe was not found. Set JAVA_HOME to your JDK 25 directory.'
}

$heap = "$HeapMb" + 'M'
$collectorArgs = @()
$expected = ''
switch ($Gc) {
    'G1' {
        $collectorArgs = @('-XX:+UseG1GC', '-XX:MaxGCPauseMillis=100')
        $expected = 'UseG1GC\s*=\s*true'
    }
    'ZGC' {
        $collectorArgs = @('-XX:+UseZGC')
        $expected = 'UseZGC\s*=\s*true'
    }
    'Shenandoah' {
        $collectorArgs = @('-XX:+UseShenandoahGC', '-XX:ShenandoahGCMode=generational')
        $expected = 'UseShenandoahGC\s*=\s*true'
    }
}

$log = Join-Path $env:TEMP ("effect-gc-" + $Gc + ".log")
$javaArgs = @('-Xms' + $heap, '-Xmx' + $heap) + $collectorArgs + @(
    '-XX:+PrintFlagsFinal',
    '-Xlog:gc*:file=' + $log,
    '-version'
)

& $java @javaArgs 2>&1 | Out-File -FilePath ($log + '.flags.txt') -Encoding utf8
$exitCode = $LASTEXITCODE
if ($exitCode -ne 0) {
    Write-Output "JVM rejected the $Gc arguments (exit $exitCode). See $log.flags.txt"
    exit $exitCode
}

$flags = Get-Content -Path ($log + '.flags.txt') -Raw
if ($flags -notmatch $expected) {
    Write-Output "The JVM did not select $Gc. See $log.flags.txt"
    exit 1
}

Write-Output "$Gc arguments accepted by $java"
Write-Output "GC log: $log"
Write-Output "Flags output: $log.flags.txt"
