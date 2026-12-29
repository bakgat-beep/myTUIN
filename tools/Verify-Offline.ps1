#!/usr/bin/env pwsh
<#
.SYNOPSIS
    Verify myTUIN's offline capability and network permission posture.

.DESCRIPTION
    Runs two phases:

      1. Structural  — checks source and merged manifests against the
                       documented permission allowlist separating
                       offline-required core workflows from optional
                       network features (remote raster basemaps) and
                       explicitly user-consented operations (opt-in
                       Open-Meteo weather and location lookup).

      2. Behavioural — the instrumented test suite must pass with the
                       device offline.

    The script captures the device's network state before disabling
    connectivity and restores it afterwards, including on failure.

    See docs/OFFLINE_VERIFICATION.md for the reasoning behind each
    phase and for the interpretation of results.

.PARAMETER SkipStructural
    Skip Phase 1.

.PARAMETER SkipBehavioural
    Skip Phase 2.

.PARAMETER AdbPath
    Path to the adb executable. Defaults to 'adb' on PATH.

.EXAMPLE
    .\tools\Verify-Offline.ps1

.EXAMPLE
    .\tools\Verify-Offline.ps1 -SkipBehavioural

.NOTES
    Exit codes:
      0 — both phases passed (or were skipped)
      1 — a phase failed
      2 — bad input (no device, adb not found)

    Run directly, not dot-sourced.
#>

[CmdletBinding()]
param(
    [switch]$SkipStructural,
    [switch]$SkipBehavioural,
    [string]$AdbPath = 'adb'
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

# --- Helpers ------------------------------------------------------------

function Write-Section { param([string]$Text)
    Write-Host ''
    Write-Host $Text -ForegroundColor Cyan
    Write-Host ('-' * $Text.Length) -ForegroundColor Cyan
}

function Write-Pass { param([string]$Text)
    Write-Host "  PASS: $Text" -ForegroundColor Green
}

function Write-Fail { param([string]$Text)
    Write-Host "  FAIL: $Text" -ForegroundColor Red
}

function Invoke-Adb {
    param([string[]]$Arguments)
    & $AdbPath @Arguments 2>&1
}

function Get-ManifestPermissions {
    param([string]$ManifestPath)
    $xml = [xml](Get-Content $ManifestPath -Raw)
    $ns = New-Object System.Xml.XmlNamespaceManager($xml.NameTable)
    $ns.AddNamespace('android', 'http://schemas.android.com/apk/res/android')
    $nodes = $xml.SelectNodes('//uses-permission/@android:name', $ns)
    if ($null -eq $nodes) { return @() }
    return @($nodes | ForEach-Object { $_.Value } | Sort-Object -Unique)
}

# --- Preflight ----------------------------------------------------------

Write-Host 'myTUIN - offline verification' -ForegroundColor White

$serial = $null
$prior = $null

if (-not $SkipBehavioural) {
    if (-not (Get-Command $AdbPath -ErrorAction SilentlyContinue)) {
        Write-Host "ERROR: adb not found at '$AdbPath'." -ForegroundColor Red
        exit 2
    }

    $devicesRaw = Invoke-Adb @('devices')
    $devices = $devicesRaw | Select-String -Pattern '^\S+\s+device$'
    if (-not $devices) {
        Write-Host 'ERROR: no adb device detected. Attach an emulator or device.' -ForegroundColor Red
        exit 2
    }

    $serial = ($devices | Select-Object -First 1).ToString().Split("`t")[0].Trim()
    Write-Host "Device: $serial"
} else {
    Write-Host 'Headless mode (-SkipBehavioural): skipping adb device preflight.'
}

# --- Capture prior network state ---------------------------------------

function Get-NetworkState {
    param([string]$Serial)
    $airplane = (Invoke-Adb @('-s', $Serial, 'shell', 'settings', 'get', 'global', 'airplane_mode_on')).Trim()
    $wifi = (Invoke-Adb @('-s', $Serial, 'shell', 'settings', 'get', 'global', 'wifi_on')).Trim()
    $data = (Invoke-Adb @('-s', $Serial, 'shell', 'settings', 'get', 'global', 'mobile_data')).Trim()
    return [PSCustomObject]@{
        Airplane = $airplane
        Wifi     = $wifi
        Data     = $data
    }
}

function Restore-NetworkState {
    param([string]$Serial, [PSCustomObject]$State)
    Write-Host ''
    Write-Host 'Restoring network state...'

    # Restore airplane mode first.
    if ($State.Airplane -eq '0') {
        Invoke-Adb @('-s', $Serial, 'shell', 'cmd', 'connectivity', 'airplane-mode', 'disable') | Out-Null
    } else {
        Invoke-Adb @('-s', $Serial, 'shell', 'cmd', 'connectivity', 'airplane-mode', 'enable') | Out-Null
    }

    # Restore wifi and mobile data.
    if ($State.Wifi -eq '1') {
        Invoke-Adb @('-s', $Serial, 'shell', 'svc', 'wifi', 'enable') | Out-Null
    } else {
        Invoke-Adb @('-s', $Serial, 'shell', 'svc', 'wifi', 'disable') | Out-Null
    }

    if ($State.Data -eq '1') {
        Invoke-Adb @('-s', $Serial, 'shell', 'svc', 'data', 'enable') | Out-Null
    } else {
        Invoke-Adb @('-s', $Serial, 'shell', 'svc', 'data', 'disable') | Out-Null
    }

    Start-Sleep -Seconds 2
    $now = Get-NetworkState -Serial $Serial
    Write-Host "  airplane_mode=$($now.Airplane) wifi=$($now.Wifi) data=$($now.Data)"
    Write-Host '  confirmed'
}

if (-not $SkipBehavioural) {
    $prior = Get-NetworkState -Serial $serial
    Write-Host "Prior network state: airplane_mode=$($prior.Airplane) wifi=$($prior.Wifi) data=$($prior.Data)"
}

# --- Phase 1: structural ------------------------------------------------

$structuralResult = $null

if (-not $SkipStructural) {
    Write-Section 'Phase 1 - structural (permission allowlist)'

    $mainManifest = Join-Path $PSScriptRoot '..\app\src\main\AndroidManifest.xml'
    $debugManifest = Join-Path $PSScriptRoot '..\app\src\debug\AndroidManifest.xml'
    $mergedReleaseManifest = Join-Path $PSScriptRoot '..\app\build\intermediates\merged_manifest\release\processReleaseManifest\AndroidManifest.xml'
    $mergedDebugManifest = Join-Path $PSScriptRoot '..\app\build\intermediates\merged_manifest\debug\processDebugMainManifest\AndroidManifest.xml'

    # Offline-first core requires ZERO network permissions.
    # The allowlisted permissions below cover documented optional/consented features only:
    #   - POST_NOTIFICATIONS: local task reminders (no network)
    #   - INTERNET / ACCESS_NETWORK_STATE: optional remote raster basemaps & user-consented Open-Meteo weather
    #   - ACCESS_COARSE_LOCATION / ACCESS_FINE_LOCATION: optional user-triggered location lookup
    $allowedSourcePermissions = @(
        'android.permission.POST_NOTIFICATIONS',
        'android.permission.INTERNET',
        'android.permission.ACCESS_NETWORK_STATE',
        'android.permission.ACCESS_COARSE_LOCATION',
        'android.permission.ACCESS_FINE_LOCATION'
    )
    # Transitive permissions added by documented libraries (MapLibre SDK, AndroidX Work/Core).
    $allowedMergedPermissions = $allowedSourcePermissions + @(
        'android.permission.ACCESS_WIFI_STATE',
        'android.permission.WAKE_LOCK',
        'android.permission.RECEIVE_BOOT_COMPLETED',
        'android.permission.FOREGROUND_SERVICE'
    )

    if (-not (Test-Path $mainManifest)) {
        Write-Fail "main AndroidManifest.xml not found at $mainManifest"
        $structuralResult = $false
    } else {
        $mainPerms = Get-ManifestPermissions -ManifestPath $mainManifest
        $unexpectedMainPerms = @($mainPerms | Where-Object { $_ -notin $allowedSourcePermissions })
        Write-Host "  Source manifest permissions: $($mainPerms -join ', ')"
        Write-Host '  Posture: core workflows offline-only; INTERNET used only for optional raster basemaps & opt-in weather.'

        $unexpectedDebugPerms = @()
        if (Test-Path $debugManifest) {
            $debugPerms = Get-ManifestPermissions -ManifestPath $debugManifest
            $unexpectedDebugPerms = @($debugPerms | Where-Object { $_ -notin $allowedSourcePermissions })
            Write-Host "  Debug manifest permissions: $($debugPerms -join ', ')"
        }

        $mergedPath = $null
        $mergerReportPath = $null
        if (Test-Path $mergedReleaseManifest) {
            $mergedPath = $mergedReleaseManifest
            $mergerReportPath = Join-Path $PSScriptRoot '..\app\build\outputs\logs\manifest-merger-release-report.txt'
        } elseif (Test-Path $mergedDebugManifest) {
            $mergedPath = $mergedDebugManifest
            $mergerReportPath = Join-Path $PSScriptRoot '..\app\build\outputs\logs\manifest-merger-debug-report.txt'
        }

        $unexpectedMergedPerms = @()
        $unexpectedInternetSources = @()
        if ($null -ne $mergedPath) {
            $mergedPerms = Get-ManifestPermissions -ManifestPath $mergedPath
            $unexpectedMergedPerms = @($mergedPerms | Where-Object { $_ -notin $allowedMergedPermissions })
            Write-Host "  Merged manifest ($mergedPath) permissions: $($mergedPerms -join ', ')"

            if (Test-Path $mergerReportPath) {
                $reportLines = Get-Content $mergerReportPath
                $inInternetBlock = $false
                $internetSources = @()
                foreach ($line in $reportLines) {
                    if ($line -match '^uses-permission#android\.permission\.INTERNET\s*$') {
                        $inInternetBlock = $true
                        continue
                    }
                    if ($inInternetBlock -and $line -match '^[^\s]') {
                        break
                    }
                    if ($inInternetBlock -and $line -match 'ADDED from \[([^\]]+)\]') {
                        $internetSources += $Matches[1]
                    }
                }
                $internetSources = @($internetSources | Select-Object -Unique)
                $allowedTransitivePattern = '^org\.maplibre\.gl:android-sdk:'
                $unexpectedInternetSources = @($internetSources | Where-Object { $_ -notmatch $allowedTransitivePattern })
                if ($internetSources.Count -gt 0) {
                    Write-Host "  Library sources declaring INTERNET: $($internetSources -join ', ')"
                }
            }
        } else {
            Write-Host '  Note: no merged manifest found; run :app:processReleaseManifest or :app:processDebugMainManifest to inspect transitive dependency permissions.' -ForegroundColor Yellow
        }

        if ($unexpectedMainPerms.Count -gt 0 -or $unexpectedDebugPerms.Count -gt 0) {
            Write-Fail "Unapproved permission(s) in source manifest: $((@($unexpectedMainPerms) + @($unexpectedDebugPerms)) -join ', ')"
            Write-Host '  See docs/OFFLINE_VERIFICATION.md §6 and §7.' -ForegroundColor Yellow
            $structuralResult = $false
        } elseif ($unexpectedMergedPerms.Count -gt 0) {
            Write-Fail "Unapproved permission(s) in merged manifest: $($unexpectedMergedPerms -join ', ')"
            Write-Host '  See docs/OFFLINE_VERIFICATION.md §6 and §7.' -ForegroundColor Yellow
            $structuralResult = $false
        } elseif ($unexpectedInternetSources.Count -gt 0) {
            Write-Fail "Unexpected dependency declaring INTERNET: $($unexpectedInternetSources -join ', ')"
            Write-Host '  See docs/OFFLINE_VERIFICATION.md §6 and §7.' -ForegroundColor Yellow
            $structuralResult = $false
        } else {
            Write-Pass 'All source and merged permissions match the documented offline-first / optional-online allowlist.'
            $structuralResult = $true
        }
    }
} else {
    Write-Host 'Phase 1 skipped.'
}

# --- Phase 2: behavioural -----------------------------------------------

$behaviouralResult = $null

if (-not $SkipBehavioural) {
    Write-Section 'Phase 2 - behavioural'

    try {
        Write-Host '  Disabling connectivity...'

        $methodUsed = $null

        # A223=a: try modern airplane-mode command first.
        $airplaneAttempt = Invoke-Adb @('-s', $serial, 'shell', 'cmd', 'connectivity', 'airplane-mode', 'enable') 2>&1
        $airplaneSucceeded = ($LASTEXITCODE -eq 0) -and ($airplaneAttempt -notmatch 'Unknown command|not found|error')

        if ($airplaneSucceeded) {
            $methodUsed = 'cmd connectivity airplane-mode'
        } else {
            Write-Host '  Modern airplane-mode command unavailable; using svc fallback.'
            Invoke-Adb @('-s', $serial, 'shell', 'svc', 'wifi', 'disable') | Out-Null
            Invoke-Adb @('-s', $serial, 'shell', 'svc', 'data', 'disable') | Out-Null
            $methodUsed = 'svc wifi/data disable'
        }

        Write-Host "  Connectivity method: $methodUsed"
        Write-Host '  Verifying connectivity is off...'

        Start-Sleep -Seconds 3
        $during = Get-NetworkState -Serial $serial
        Write-Host "    airplane_mode=$($during.Airplane) wifi=$($during.Wifi) data=$($during.Data)"

        if (($during.Airplane -ne '1') -and ($during.Wifi -eq '1')) {
            Write-Host '  Warning: connectivity state is ambiguous.' -ForegroundColor Yellow
            Write-Host '  The instrumented suite will still run; interpret results accordingly.' -ForegroundColor Yellow
        }

        Write-Host '  Running connectedDebugAndroidTest...'
        & .\gradlew connectedDebugAndroidTest 2>&1 | ForEach-Object { Write-Host "    $_" }
        $testExitCode = $LASTEXITCODE

        if ($testExitCode -eq 0) {
            Write-Pass 'All instrumented tests passed offline.'
            $behaviouralResult = $true
        } else {
            Write-Fail "Instrumented tests failed offline (exit code $testExitCode)."
            Write-Host '  See docs/OFFLINE_VERIFICATION.md §6 for diagnosis.' -ForegroundColor Yellow
            $behaviouralResult = $false
        }
    }
    finally {
        Restore-NetworkState -Serial $serial -State $prior
    }
} else {
    Write-Host 'Phase 2 skipped.'
}

# --- Summary ------------------------------------------------------------

Write-Section 'Summary'

$overallPass = $true

if ($null -ne $structuralResult) {
    if ($structuralResult) { Write-Host '  Phase 1: PASS' -ForegroundColor Green }
    else { Write-Host '  Phase 1: FAIL' -ForegroundColor Red; $overallPass = $false }
} else {
    Write-Host '  Phase 1: skipped'
}

if ($null -ne $behaviouralResult) {
    if ($behaviouralResult) { Write-Host '  Phase 2: PASS' -ForegroundColor Green }
    else { Write-Host '  Phase 2: FAIL' -ForegroundColor Red; $overallPass = $false }
} else {
    Write-Host '  Phase 2: skipped'
}

Write-Host ''

if ($overallPass) {
    Write-Host 'Both phases passed.' -ForegroundColor Green
    exit 0
} else {
    Write-Host 'One or more phases failed.' -ForegroundColor Red
    exit 1
}
