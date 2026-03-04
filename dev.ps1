[CmdletBinding()]
param(
    [ValidateSet("build", "dist", "run-swing", "run-console", "package-exe", "run-exe", "ui-smoke")]
    [string]$Task = "run-swing",
    [switch]$WithTests,
    [switch]$ForceRebuild,
    [switch]$NoBuild,
    [string]$SwingJar = "",
    [string[]]$AppArgs = @()
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $MyInvocation.MyCommand.Path

function Resolve-MavenCommand {
    if ($script:mavenExe) {
        return
    }

    $wrapper = Join-Path $repoRoot "mvnw.cmd"
    if (Get-Command mvn -ErrorAction SilentlyContinue) {
        $script:mavenExe = "mvn"
    }
    elseif (Test-Path $wrapper) {
        $script:mavenExe = $wrapper
    }
    else {
        throw "Maven was not found. Use mvnw.cmd (recommended) or install Maven."
    }
}

function Invoke-Maven {
    param(
        [string[]]$Arguments
    )

    Resolve-MavenCommand

    Write-Host "[INFO] mvn $($Arguments -join ' ')"
    # Send native command output to host so callers don't capture build logs as return values.
    & $script:mavenExe @Arguments | Out-Host
    if ($LASTEXITCODE -ne 0) {
        throw "Maven command failed with exit code $LASTEXITCODE."
    }
}

function Assert-SourcePattern {
    param(
        [string]$Path,
        [string]$Pattern,
        [string]$Description
    )

    $fullPath = Join-Path $repoRoot $Path
    if (-not (Test-Path $fullPath)) {
        throw "[SMOKE] Missing expected file: $Path"
    }

    $content = Get-Content -Path $fullPath -Raw
    if (-not [regex]::IsMatch($content, $Pattern, [System.Text.RegularExpressions.RegexOptions]::Singleline)) {
        throw "[SMOKE] Missing expected source pattern: $Description ($Path :: $Pattern)"
    }

    Write-Host "[SMOKE] PASS - $Description"
}

function Assert-SourceChecks {
    param(
        [array]$Checks
    )

    foreach ($check in $Checks) {
        Assert-SourcePattern -Path $check.Path -Pattern $check.Pattern -Description $check.Description
    }
}

function Invoke-TimedStep {
    param(
        [string]$Name,
        [scriptblock]$Action
    )

    Write-Host "[SMOKE] STEP - $Name"
    $stepWatch = [System.Diagnostics.Stopwatch]::StartNew()
    & $Action
    $stepWatch.Stop()
    Write-Host ("[SMOKE] PASS - {0} ({1:N2}s)" -f $Name, $stepWatch.Elapsed.TotalSeconds)
}

function Invoke-SwingUiSmoke {
    $totalWatch = [System.Diagnostics.Stopwatch]::StartNew()
    Write-Host "[SMOKE] Starting Swing UI smoke checks"

    $sourceChecks = @(
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\desktop\ContentWindow.java"
            Pattern = "KeyboardNavigationUtil\.enhance\(content\)"
            Description = "ContentWindow applies keyboard enhancement"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\docking\DockingAdapter.java"
            Pattern = "KeyboardNavigationUtil\.enhance\(contentPanel\)"
            Description = "DockingAdapter applies keyboard enhancement"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\MainDesktopPane.java"
            Pattern = "return callOnEdtAndWait\(\(\) -> openToolWindowOnEdt\(toolName\)\);"
            Description = "MainDesktopPane wraps tool opening on EDT"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\docking\DockingWindow.java"
            Pattern = "return callOnEdtAndWait\(\(\) -> openToolWindowOnEdt\(name\)\);"
            Description = "DockingWindow wraps tool opening on EDT"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\resupply\NewTransportItemDialog.java"
            Pattern = "private void ensureEditingPanel\(String panelKey\)"
            Description = "Resupply new-item dialog supports lazy editor creation"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\resupply\ModifyTransportItemDialog.java"
            Pattern = "public void setVisible\(boolean visible\)\s*\{\s*if \(visible\) \{\s*initEditingPanel\(\);"
            Description = "Resupply modify-item dialog defers editor init to first show"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\monitor\PieChartTab.java"
            Pattern = "private void ensureChartInitialized\(\)"
            Description = "Monitor pie charts use lazy chart initialization"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\monitor\BarChartTab.java"
            Pattern = "private void ensureChartInitialized\(\)"
            Description = "Monitor bar charts use lazy chart initialization"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\monitor\MonitorFilter.java"
            Pattern = "public void setVisible\(boolean visible\)\s*\{\s*if \(visible\) \{\s*initializeUiIfNeeded\(\);"
            Description = "Monitor filter dialog defers UI construction"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\monitor\ColumnSelector.java"
            Pattern = "public void setVisible\(boolean visible\)\s*\{\s*if \(visible\) \{\s*initializeUiIfNeeded\(\);"
            Description = "Monitor column selector defers UI construction"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\monitor\MonitorTab.java"
            Pattern = "public void onTabSelected\(\)"
            Description = "Monitor tabs expose tab-selected hook"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\monitor\MonitorWindow.java"
            Pattern = "if \(event\.getStateChange\(\) != ItemEvent\.SELECTED\)"
            Description = "Monitor selection changes process selected events only"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\monitor\MonitorWindow.java"
            Pattern = "selectedTab\.onTabSelected\(\);"
            Description = "Monitor window invokes tab-selected hook on activation"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\commander\CommanderWindow.java"
            Pattern = "private void ensureMissionTradingSettlementsLoaded\(\)"
            Description = "Commander mission panel lazily loads trading settlement list"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\commander\CommanderWindow.java"
            Pattern = "private void ensureResourcePanelInitialized\(\)"
            Description = "Commander resource panel uses lazy initialization"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\commander\CommanderWindow.java"
            Pattern = "case MISSION_TAB -> ensureMissionTradingSettlementsLoaded\(\);"
            Description = "Commander mission tab refresh triggers lazy mission load"
        },
        @{
            Path = "mars-sim-ui\src\main\java\com\mars_sim\ui\swing\tool\commander\CommanderWindow.java"
            Pattern = "case RESOURCE_TAB -> \{\s*ensureResourcePanelInitialized\(\);"
            Description = "Commander resource tab refresh triggers lazy resource load"
        }
    )

    Invoke-TimedStep -Name "Compile mars-sim-ui (-DskipTests)" -Action {
        Invoke-Maven -Arguments @("-DskipTests", "-pl", "mars-sim-ui", "-am", "compile")
    }
    Invoke-TimedStep -Name "Run targeted Swing smoke tests" -Action {
        Invoke-Maven -Arguments @("-pl", "mars-sim-ui", "-am", "-Dtest=ImageLoaderTest,KeyboardNavigationUtilTest,ToolWindowMetadataSmokeTest", "-Dsurefire.failIfNoSpecifiedTests=false", "test")
    }
    Invoke-TimedStep -Name "Validate Swing source guard patterns" -Action {
        Assert-SourceChecks -Checks $sourceChecks
    }

    $totalWatch.Stop()
    Write-Host ("[SMOKE] Completed Swing UI smoke checks ({0:N2}s total, {1} source guards)" -f $totalWatch.Elapsed.TotalSeconds, $sourceChecks.Count)
}

function Get-LatestJar {
    param(
        [string]$Pattern,
        [switch]$Optional
    )

    $jar = Get-ChildItem -Path $Pattern -File -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTimeUtc -Descending |
        Select-Object -First 1

    if (-not $jar -and -not $Optional) {
        throw "Could not find a JAR matching '$Pattern'."
    }

    if ($jar) {
        return $jar.FullName
    }

    return $null
}

function Get-ProjectVersion {
    $pomPath = Join-Path $repoRoot "pom.xml"
    $pomText = Get-Content -Path $pomPath -Raw
    $versionMatch = [regex]::Match($pomText, "<version>(\d+\.\d+\.\d+)</version>")
    if ($versionMatch.Success) {
        return $versionMatch.Groups[1].Value
    }

    return "0.0.0"
}

function Find-AnySwingJar {
    $jarCandidates = Get-ChildItem -Path $repoRoot -Filter "mars-sim-swing*.jar" -Recurse -File -ErrorAction SilentlyContinue |
        Where-Object {
            $_.FullName -notmatch "\\out\\jpackage-input\\" -and
            $_.FullName -notmatch "\\tmp_" -and
            $_.FullName -notmatch "\\\.mvn\\"
        } |
        Sort-Object LastWriteTimeUtc -Descending

    return $jarCandidates | Select-Object -First 1
}

function Resolve-SwingJar {
    if ($SwingJar) {
        return (Resolve-Path -Path $SwingJar -ErrorAction Stop).Path
    }

    $pattern = Join-Path $repoRoot "mars-sim-ui\target\mars-sim-swing-*.jar"
    if (-not $ForceRebuild) {
        $existing = Get-LatestJar -Pattern $pattern -Optional
        if ($existing) {
            return $existing
        }

        $distJar = Join-Path $repoRoot "mars-sim-dist\lib\mars-sim-swing.jar"
        if (Test-Path $distJar) {
            return (Resolve-Path -Path $distJar).Path
        }

        $libJar = Join-Path $repoRoot "lib\mars-sim-swing.jar"
        if (Test-Path $libJar) {
            return (Resolve-Path -Path $libJar).Path
        }

        $anyJar = Find-AnySwingJar
        if ($anyJar) {
            return $anyJar.FullName
        }
    }

    if ($NoBuild) {
        throw "No Swing JAR found and -NoBuild was specified. Provide -SwingJar or place mars-sim-swing*.jar in this repo."
    }

    Invoke-Maven -Arguments ($buildArgs + @("-pl", "mars-sim-ui", "-am", "package"))
    return Get-LatestJar -Pattern $pattern
}

function Resolve-ConsoleJar {
    $pattern = Join-Path $repoRoot "mars-sim-headless\target\mars-sim-console-*.jar"
    if (-not $ForceRebuild) {
        $existing = Get-LatestJar -Pattern $pattern -Optional
        if ($existing) {
            return $existing
        }
    }

    Invoke-Maven -Arguments ($buildArgs + @("-pl", "mars-sim-headless", "-am", "package"))
    return Get-LatestJar -Pattern $pattern
}

function New-SwingExe {
    param(
        [string]$JarPath
    )

    $jpackage = Get-Command jpackage -ErrorAction SilentlyContinue
    if (-not $jpackage) {
        throw "jpackage was not found. Install JDK 21+ and ensure jpackage is in PATH."
    }

    $appName = "Mars Sim"
    $outRoot = Join-Path $repoRoot "out\exe"
    $inputRoot = Join-Path $repoRoot "out\jpackage-input"
    $packagedJarName = "mars-sim-swing.jar"
    $appDir = Join-Path $outRoot $appName
    $exePath = Join-Path $appDir "$appName.exe"
    $iconPath = Join-Path $repoRoot "mars-sim-installer\icons\mars-sim.ico"

    if (Test-Path $appDir) {
        Remove-Item -Path $appDir -Recurse -Force
    }
    if (Test-Path $inputRoot) {
        Remove-Item -Path $inputRoot -Recurse -Force
    }

    New-Item -ItemType Directory -Path $inputRoot -Force | Out-Null
    New-Item -ItemType Directory -Path $outRoot -Force | Out-Null
    Copy-Item -Path $JarPath -Destination (Join-Path $inputRoot $packagedJarName) -Force

    $jpackageArgs = @(
        "--type", "app-image",
        "--dest", $outRoot,
        "--name", $appName,
        "--input", $inputRoot,
        "--main-jar", $packagedJarName,
        "--main-class", "com.mars_sim.ui.swing.main.MarsProject",
        "--vendor", "MarsSim Project",
        "--app-version", (Get-ProjectVersion),
        "--arguments", "-log",
        "--java-options", "-Xmx2g"
    )

    if (Test-Path $iconPath) {
        $jpackageArgs += @("--icon", $iconPath)
    }

    Write-Host "[INFO] jpackage $($jpackageArgs -join ' ')"
    & $jpackage.Source @jpackageArgs
    if ($LASTEXITCODE -ne 0) {
        throw "jpackage failed with exit code $LASTEXITCODE."
    }

    if (-not (Test-Path $exePath)) {
        throw "EXE was not created at expected path '$exePath'."
    }

    $shortcutPath = Join-Path $repoRoot "Mars Sim.lnk"
    try {
        $wsh = New-Object -ComObject WScript.Shell
        $shortcut = $wsh.CreateShortcut($shortcutPath)
        $shortcut.TargetPath = $exePath
        $shortcut.WorkingDirectory = (Split-Path -Parent $exePath)
        if (Test-Path $iconPath) {
            $shortcut.IconLocation = $iconPath
        }
        $shortcut.Save()
    }
    catch {
        Write-Warning "Could not create desktop-style shortcut at '$shortcutPath': $($_.Exception.Message)"
    }

    $launcherCmdPath = Join-Path $repoRoot "Start Mars Sim.cmd"
    @"
@echo off
set "APP_EXE=%~dp0out\exe\Mars Sim\Mars Sim.exe"
if not exist "%APP_EXE%" (
  echo [ERROR] EXE not found at "%APP_EXE%".
  echo Run: powershell -ExecutionPolicy Bypass -File "%~dp0dev.ps1" -Task package-exe
  exit /b 1
)
start "" "%APP_EXE%" %*
"@ | Set-Content -Path $launcherCmdPath -Encoding ASCII

    return $exePath
}

Push-Location $repoRoot
try {
    $buildArgs = @()
    if (-not $WithTests) {
        $buildArgs += "-DskipTests"
    }

    switch ($Task) {
        "build" {
            Invoke-Maven -Arguments ($buildArgs + @("package"))
        }
        "dist" {
            Invoke-Maven -Arguments ($buildArgs + @("-pl", "mars-sim-dist", "-am", "package"))
        }
        "run-swing" {
            $jarPath = Resolve-SwingJar
            Write-Host "[INFO] java -jar $jarPath $($AppArgs -join ' ')"
            & java -jar $jarPath @AppArgs
            if ($LASTEXITCODE -ne 0) {
                throw "Swing application exited with code $LASTEXITCODE."
            }
        }
        "run-console" {
            $jarPath = Resolve-ConsoleJar
            Write-Host "[INFO] java -jar $jarPath $($AppArgs -join ' ')"
            & java -jar $jarPath @AppArgs
            if ($LASTEXITCODE -ne 0) {
                throw "Console application exited with code $LASTEXITCODE."
            }
        }
        "package-exe" {
            $jarPath = Resolve-SwingJar
            $exePath = New-SwingExe -JarPath $jarPath
            Write-Host "[INFO] EXE image created at: $exePath"
        }
        "run-exe" {
            $jarPath = Resolve-SwingJar
            $exePath = New-SwingExe -JarPath $jarPath
            Write-Host "[INFO] Launching $exePath $($AppArgs -join ' ')"
            & $exePath @AppArgs
            if ($LASTEXITCODE -ne 0) {
                throw "EXE application exited with code $LASTEXITCODE."
            }
        }
        "ui-smoke" {
            Invoke-SwingUiSmoke
        }
    }
}
finally {
    Pop-Location
}
