$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$mavenWrapper = Join-Path $root "mvnw.cmd"

if (-not (Test-Path -LiteralPath $mavenWrapper)) {
    throw "No se encontró Maven Wrapper en la raíz del proyecto."
}
$javaCommand = Get-Command java -ErrorAction SilentlyContinue
if (-not $javaCommand) {
    throw "No se encontró Java. Instala un JDK 21 o superior."
}
$previousErrorActionPreference = $ErrorActionPreference
try {
    $ErrorActionPreference = "Continue"
    $javaSettings = & java -XshowSettings:properties -version 2>&1
}
finally {
    $ErrorActionPreference = $previousErrorActionPreference
}
$javaHomeLine = $javaSettings | Select-String '^\s*java\.home\s*=' | Select-Object -First 1
if (-not $javaHomeLine) {
    throw "No se pudo determinar la ruta del JDK."
}
$javaHomePath = ($javaHomeLine.ToString() -split '=', 2)[1].Trim()
$java = Join-Path $javaHomePath "bin\java.exe"
$javac = Join-Path $javaHomePath "bin\javac.exe"
if (-not (Test-Path -LiteralPath $java) -or -not (Test-Path -LiteralPath $javac)) {
    throw "Se necesita un JDK completo, con java.exe y javac.exe."
}

& $mavenWrapper -B -f (Join-Path $root "pom.xml") package
if ($LASTEXITCODE -ne 0) {
    throw "La compilacion Maven fallo."
}

$commonClasses = Join-Path $root "common\target\classes"
$definitions = @(
    @{ Port = 8081; Module = "temperature-service"; MainClass = "temperature.TemperatureService"; NeedsCommon = $true },
    @{ Port = 8082; Module = "precipitation-service"; MainClass = "precipitation.PrecipitationService"; NeedsCommon = $true },
    @{ Port = 8083; Module = "wind-service"; MainClass = "wind.WindService"; NeedsCommon = $true },
    @{ Port = 8080; Module = "web-service"; MainClass = "web.WebService"; NeedsCommon = $false }
)
$services = @()
try {
    foreach ($definition in $definitions) {
        $classpath = Join-Path $root ($definition.Module + "\target\classes")
        if ($definition.NeedsCommon) {
            $classpath += ";" + $commonClasses
        }
        $arguments = '-cp "{0}" {1}' -f $classpath, $definition.MainClass
        $services += Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $root -PassThru -NoNewWindow
    }

    $ready = $false
    for ($attempt = 0; $attempt -lt 30; $attempt++) {
        if (@($services | Where-Object { $_.HasExited }).Count -gt 0) { throw "Uno de los servicios no pudo iniciarse." }
        try {
            Invoke-RestMethod -Uri "http://localhost:8080/health" -TimeoutSec 1 -ErrorAction Stop | Out-Null
            Invoke-RestMethod -Uri "http://localhost:8081/health" -TimeoutSec 1 -ErrorAction Stop | Out-Null
            Invoke-RestMethod -Uri "http://localhost:8082/health" -TimeoutSec 1 -ErrorAction Stop | Out-Null
            Invoke-RestMethod -Uri "http://localhost:8083/health" -TimeoutSec 1 -ErrorAction Stop | Out-Null
            $ready = $true
            break
        } catch {
            Start-Sleep -Milliseconds 500
        }
    }
    if (-not $ready) { throw "Uno o varios servicios no respondieron a tiempo." }
    Write-Host "MicroWeather disponible en http://localhost:8080. Pulsa Ctrl+C para detenerlo."
    while (@($services | Where-Object { $_.HasExited }).Count -eq 0) { Start-Sleep -Seconds 1 }
    throw "Uno de los servicios se ha detenido inesperadamente."
}
finally {
    foreach ($service in $services) {
        if (-not $service.HasExited) { Stop-Process -Id $service.Id -ErrorAction SilentlyContinue }
    }
}
