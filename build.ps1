param(
    [switch]$Deploy,
    [switch]$StartTomcat,
    [switch]$SkipZip,
    [string]$TomcatHome = ""
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Resolve-EnvVar {
    param([string]$Name)
    foreach ($scope in @("Process", "User", "Machine")) {
        $val = [Environment]::GetEnvironmentVariable($Name, $scope)
        if (-not [string]::IsNullOrWhiteSpace($val)) {
            return $val.Trim()
        }
    }
    return $null
}

$projectRoot = $PSScriptRoot
Set-Location $projectRoot

# 1. Resolve JAVA_HOME / MAVEN_HOME / CATALINA_HOME without hardcoded machine paths
$javaHome = Resolve-EnvVar "JAVA_HOME"
$mavenHome = Resolve-EnvVar "MAVEN_HOME"
if (-not $mavenHome) { $mavenHome = Resolve-EnvVar "M2_HOME" }
if ([string]::IsNullOrWhiteSpace($TomcatHome)) {
    $TomcatHome = Resolve-EnvVar "CATALINA_HOME"
}

if ($javaHome) {
    $env:JAVA_HOME = $javaHome
    $env:PATH = "$javaHome\bin;$env:PATH"
}
if ($mavenHome) {
    $env:MAVEN_HOME = $mavenHome
    $env:PATH = "$mavenHome\bin;$env:PATH"
}

$mvnCmd = Get-Command "mvn.cmd" -ErrorAction SilentlyContinue
if (-not $mvnCmd) { $mvnCmd = Get-Command "mvn" -ErrorAction SilentlyContinue }
if (-not $mvnCmd) {
    throw "Cannot find mvn/mvn.cmd. Please install Maven 3.9.x and set MAVEN_HOME or PATH."
}

Write-Host "=== [1/3] Checking Maven and JDK ===" -ForegroundColor Cyan
& $mvnCmd.Source -v
if ($LASTEXITCODE -ne 0) { throw "mvn -v failed." }

Write-Host "`n=== [2/3] Building WAR (mvn clean package) ===" -ForegroundColor Cyan
& $mvnCmd.Source clean package
if ($LASTEXITCODE -ne 0) { throw "Maven build failed with exit code $LASTEXITCODE." }

$warFile = Join-Path $projectRoot "target\course-system.war"
if (-not (Test-Path $warFile)) {
    throw "Build finished but WAR not found: $warFile"
}
$warInfo = Get-Item $warFile
Write-Host ("WAR ready: {0} ({1:N0} bytes)" -f $warInfo.FullName, $warInfo.Length) -ForegroundColor Green

# 2. Rebuild the 4 independent layer ZIPs with strict top-level directories
if (-not $SkipZip) {
    Write-Host "`n=== [3/3] Packaging 4 source ZIP archives ===" -ForegroundColor Cyan
    Add-Type -AssemblyName System.IO.Compression
    Add-Type -AssemblyName System.IO.Compression.FileSystem

    $zipSpecs = @(
        @{ Zip = "view.zip";       Src = "src\main\webapp";                      Top = "webapp" },
        @{ Zip = "controller.zip"; Src = "src\main\java\edu\course\controller";  Top = "controller" },
        @{ Zip = "service.zip";    Src = "src\main\java\edu\course\service";     Top = "service" },
        @{ Zip = "dao.zip";        Src = "src\main\java\edu\course\dao";         Top = "dao" }
    )
    $ignoredNames = @(".DS_Store", "Thumbs.db", "__MACOSX")

    foreach ($spec in $zipSpecs) {
        $srcDir = (Resolve-Path (Join-Path $projectRoot $spec.Src)).Path
        $zipPath = Join-Path $projectRoot $spec.Zip
        if (Test-Path $zipPath) { Remove-Item $zipPath -Force }

        $zipStream = [System.IO.File]::Open($zipPath, [System.IO.FileMode]::Create)
        $archive = New-Object System.IO.Compression.ZipArchive($zipStream, [System.IO.Compression.ZipArchiveMode]::Create, $false)
        try {
            $files = Get-ChildItem -Path $srcDir -File -Recurse | Sort-Object FullName
            foreach ($file in $files) {
                if ($ignoredNames -contains $file.Name) { continue }
                if ($file.DirectoryName -match "__MACOSX") { continue }

                $relPath = $file.FullName.Substring($srcDir.Length).TrimStart('\', '/')
                $entryName = "$($spec.Top)/" + ($relPath -replace '\\', '/')
                [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
                    $archive,
                    $file.FullName,
                    $entryName,
                    [System.IO.Compression.CompressionLevel]::Optimal
                ) | Out-Null
            }
        } finally {
            $archive.Dispose()
            $zipStream.Dispose()
        }

        $zipInfo = Get-Item $zipPath
        Write-Host ("Created {0} ({1:N0} bytes)" -f $zipInfo.Name, $zipInfo.Length) -ForegroundColor Green
    }
}

# 3. Optional deployment to Tomcat
if ($Deploy -or $StartTomcat) {
    Write-Host "`n=== Deploying to Tomcat ===" -ForegroundColor Cyan
    if ([string]::IsNullOrWhiteSpace($TomcatHome) -or -not (Test-Path $TomcatHome)) {
        throw "CATALINA_HOME is not set or does not exist. Pass -TomcatHome <path> or set CATALINA_HOME."
    }
    $env:CATALINA_HOME = $TomcatHome

    $webappsDir = Join-Path $TomcatHome "webapps"
    $explodedDir = Join-Path $webappsDir "course-system"
    $destWar = Join-Path $webappsDir "course-system.war"

    $listening = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
    if ($listening) {
        Write-Host "Tomcat appears to be listening on port 8080. Attempting graceful shutdown..." -ForegroundColor Yellow
        $shutdownBat = Join-Path $TomcatHome "bin\shutdown.bat"
        if (Test-Path $shutdownBat) {
            & cmd.exe /c "`"$shutdownBat`"" | Out-Null
        }
        for ($i = 0; $i -lt 15; $i++) {
            Start-Sleep -Seconds 1
            if (-not (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)) { break }
        }
        if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
            throw "Port 8080 is still in use. Please stop Tomcat manually before redeploying."
        }
    }

    if (Test-Path $explodedDir) { Remove-Item $explodedDir -Recurse -Force }
    if (Test-Path $destWar) { Remove-Item $destWar -Force }
    Copy-Item -Path $warFile -Destination $destWar -Force
    Write-Host "Deployed WAR to: $destWar" -ForegroundColor Green

    if ($StartTomcat) {
        foreach ($dbVar in @("COURSE_DB_URL", "COURSE_DB_USER", "COURSE_DB_PASSWORD")) {
            $v = Resolve-EnvVar $dbVar
            if ($v) { [Environment]::SetEnvironmentVariable($dbVar, $v, "Process") }
        }
        $startupBat = Join-Path $TomcatHome "bin\startup.bat"
        Start-Process -FilePath "cmd.exe" -ArgumentList "/c `"$startupBat`"" -WorkingDirectory (Join-Path $TomcatHome "bin")
        Write-Host "Tomcat startup triggered. Visit: http://localhost:8080/course-system/index.html" -ForegroundColor Green
    }
}

Write-Host "`nAll build steps completed successfully." -ForegroundColor Green
