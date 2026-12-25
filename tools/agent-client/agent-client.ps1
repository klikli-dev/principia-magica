# SPDX-FileCopyrightText: 2026 klikli-dev
#
# SPDX-License-Identifier: MIT

# Starts, waits for and stops the runClientAgent client (Minecraft MCP bridge on 127.0.0.1:28473).
# See AGENTS.md, "Agent client run". Works with Windows PowerShell 5.1.
#
#   agent-client.ps1 start [-WatchSeconds 900]   start the client and arm the watchdog
#   agent-client.ps1 wait  [-TimeoutSeconds 120] wait for /status; exits 2 on timeout (then run stop)
#   agent-client.ps1 stop  [-GraceSeconds 45]    close the game first, as a window close does, so it saves its worlds;
#                                                kill whatever is still running after the grace period; verify port 28473 is free
#
# Only processes recorded by "start" (matched by PID and creation time) or java processes whose command line
# contains "clientAgent" and this worktree path are stopped. Never by process name.
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [ValidateSet('start', 'wait', 'stop', 'watch')]
    [string]$Action,
    [int]$TimeoutSeconds = 120,
    [int]$WatchSeconds = 900,
    [int]$GraceSeconds = 45
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$runDir = Join-Path $repo 'run'
$stateFile = Join-Path $runDir 'agent-client.json'
$gameLog = Join-Path $runDir 'agent-client.log'
$gameLatest = Join-Path $runDir 'agent\logs\latest.log'
$watchLog = Join-Path $runDir 'agent-client-watch.log'
$port = 28473

function Write-Note($msg) { Write-Output ("{0} {1}" -f (Get-Date).ToString('HH:mm:ss'), $msg) }
function Write-WatchLog($msg) { Add-Content -Path $watchLog -Value ("{0} {1}" -f (Get-Date).ToString('HH:mm:ss.fff'), $msg) }

function Get-State {
    if (Test-Path $stateFile) { return (Get-Content $stateFile -Raw | ConvertFrom-Json) }
    return $null
}

# Returns the process if it is still the one recorded (same PID and creation time), else $null.
function Get-SameProcess([int]$ProcessId, [long]$Ticks) {
    $p = Get-CimInstance Win32_Process -Filter "ProcessId=$ProcessId" -ErrorAction SilentlyContinue
    if ($p -and $p.CreationDate.Ticks -eq $Ticks) { return $p }
    return $null
}

# Regex for this worktree's path in a command line. Accepts either slash style and requires the path to end
# there (end, separator, whitespace or quote), so 'principia-magica' does not match 'principia-magica-golem-automation'.
function Get-RepoPathPattern {
    $segments = $repo -split '[\\/]' | ForEach-Object { [regex]::Escape($_) }
    return (($segments -join '[\\/]') + '(?=$|[\\/\s"''])')
}

# True if a java command line is a clientAgent run of this worktree.
function Test-AgentCommandLine([string]$CommandLine) {
    return ($CommandLine -match 'clientAgent' -and $CommandLine -match (Get-RepoPathPattern))
}

# All processes that belong to the agent run: the recorded tree plus clientAgent java processes of this worktree.
function Get-AgentProcesses($state) {
    $all = @(Get-CimInstance Win32_Process)
    $found = @{}
    if ($state) {
        $queue = New-Object System.Collections.Queue
        if (Get-SameProcess $state.gradlePid $state.gradleTicks) { $queue.Enqueue([int]$state.gradlePid) }
        while ($queue.Count -gt 0) {
            $id = [int]$queue.Dequeue()
            if ($found.ContainsKey($id)) { continue }
            $p = $all | Where-Object { $_.ProcessId -eq $id } | Select-Object -First 1
            if (-not $p) { continue }
            $found[$id] = $p.CreationDate.Ticks
            foreach ($c in ($all | Where-Object { $_.ParentProcessId -eq $id })) { $queue.Enqueue([int]$c.ProcessId) }
        }
        foreach ($k in @($state.knownPids)) {
            $p = $all | Where-Object { $_.ProcessId -eq [int]$k.pid } | Select-Object -First 1
            if ($p -and $p.CreationDate.Ticks -eq [long]$k.ticks) { $found[[int]$k.pid] = $p.CreationDate.Ticks }
        }
    }
    foreach ($p in ($all | Where-Object { $_.Name -eq 'java.exe' -and (Test-AgentCommandLine $_.CommandLine) })) {
        $found[[int]$p.ProcessId] = $p.CreationDate.Ticks
    }
    return $found
}

function Test-PortOpen {
    return [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}

function Count-SavedLines {
    if (-not (Test-Path $gameLatest)) { return 0 }
    return @(Select-String -Path $gameLatest -Pattern 'All dimensions are saved' -SimpleMatch).Count
}

function Stop-Agent($state) {
    $victims = Get-AgentProcesses $state
    $savedBefore = Count-SavedLines
    # 1. Graceful first: a close request without /F to the processes that own a window, as when a player closes the window. Only the game
    #    has one: the Gradle wrapper gets no request, because a close to it reaches the game as an interrupt, which skips the save.
    #    The game then saves its worlds and exits by itself. Only a short grace period; a process still running after it gets the kill below.
    foreach ($id in @($victims.Keys)) {
        $window = Get-Process -Id $id -ErrorAction SilentlyContinue
        if ($window -and $window.MainWindowHandle -ne 0) {
            cmd.exe /c "taskkill /PID $id >nul 2>&1"
        }
    }
    $graceDeadline = (Get-Date).AddSeconds($GraceSeconds)
    while (((Get-AgentProcesses $state).Count -gt 0) -and (Get-Date) -lt $graceDeadline) { Start-Sleep -Milliseconds 500 }
    $graceful = @($victims.Keys | Where-Object { -not (Get-Process -Id $_ -ErrorAction SilentlyContinue) })
    $savedAfter = Count-SavedLines
    # Write-Host, not Write-Note: this function returns its result, and anything written to the output would be part of it
    Write-Host ("{0} graceful close: {1} of {2} processes exited; world saved by the game: {3}" -f (Get-Date).ToString('HH:mm:ss'), $graceful.Count, $victims.Count, ($savedAfter -gt $savedBefore))
    # 2. The kill, as before, for whatever is left. taskkill /T also stops children. Run through cmd so "already gone" is not a PowerShell error.
    $victims = Get-AgentProcesses $state
    foreach ($id in @($victims.Keys)) {
        cmd.exe /c "taskkill /PID $id /T /F >nul 2>&1"
    }
    if ($state -and $state.watchPid -and [int]$state.watchPid -ne $PID) {
        $w = Get-SameProcess ([int]$state.watchPid) ([long]$state.watchTicks)
        if ($w) { cmd.exe /c "taskkill /PID $($state.watchPid) /T /F >nul 2>&1" }
    }
    $deadline = (Get-Date).AddSeconds(15)
    while (((Get-AgentProcesses $state).Count -gt 0 -or (Test-PortOpen)) -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 500 }
    return [pscustomobject]@{ stoppedPids = @($victims.Keys); leftover = @((Get-AgentProcesses $state).Keys); portOpen = (Test-PortOpen) }
}

function Get-Token {
    $gh = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $env:USERPROFILE '.gradle' }
    $props = Join-Path $gh 'gradle.properties'
    if (-not (Test-Path $props)) { throw 'minecraftMcpToken is missing: no gradle.properties in the Gradle user home.' }
    $line = Get-Content $props | Where-Object { $_ -match '^\s*minecraftMcpToken\s*=' } | Select-Object -First 1
    if (-not $line) { throw 'minecraftMcpToken is missing from the Gradle user gradle.properties.' }
    return ($line -replace '^\s*minecraftMcpToken\s*=\s*', '').Trim()
}

function Show-LogTail($n) {
    Write-Note "--- last $n lines of $gameLog"
    if (Test-Path $gameLog) { Get-Content $gameLog -Tail $n | ForEach-Object { Write-Output $_.Substring(0, [Math]::Min(220, $_.Length)) } }
    Write-Note "--- last $n lines of game latest.log"
    if (Test-Path $gameLatest) { Get-Content $gameLatest -Tail $n | ForEach-Object { Write-Output $_.Substring(0, [Math]::Min(220, $_.Length)) } }
}

switch ($Action) {
    'start' {
        $state = Get-State
        if ($state -and (Get-AgentProcesses $state).Count -gt 0) { throw 'an agent client is already running; run stop first' }
        if (Test-PortOpen) { throw "port $port is already in use; not starting" }
        $stdin = Join-Path $runDir 'agent-client.stdin'
        New-Item -ItemType File -Force -Path $stdin | Out-Null
        $gradle = Start-Process -FilePath (Join-Path $repo 'gradlew.bat') -ArgumentList 'runClientAgent', '--no-daemon', '--console=plain' `
            -WorkingDirectory $repo -RedirectStandardOutput $gameLog -RedirectStandardError ($gameLog + '.err') -RedirectStandardInput $stdin `
            -WindowStyle Hidden -PassThru
        # Ticks are stored as strings: they exceed the exact range of JSON numbers.
        $gradleTicks = "$((Get-CimInstance Win32_Process -Filter "ProcessId=$($gradle.Id)").CreationDate.Ticks)"
        $state = [ordered]@{ gradlePid = $gradle.Id; gradleTicks = $gradleTicks; startedAt = (Get-Date).ToString('o'); watchSeconds = $WatchSeconds; knownPids = @() }
        $state | ConvertTo-Json -Depth 4 | Set-Content -Path $stateFile -Encoding UTF8
        # Own stdio files: an inherited handle would keep the caller's shell waiting until the watchdog exits.
        $watch = Start-Process -FilePath 'powershell.exe' -ArgumentList '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', $PSCommandPath, 'watch', '-WatchSeconds', $WatchSeconds `
            -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runDir 'agent-client-watch.out') `
            -RedirectStandardError (Join-Path $runDir 'agent-client-watch.err') -RedirectStandardInput $stdin
        $watchTicks = "$((Get-CimInstance Win32_Process -Filter "ProcessId=$($watch.Id)").CreationDate.Ticks)"
        $state['watchPid'] = $watch.Id; $state['watchTicks'] = $watchTicks
        $state | ConvertTo-Json -Depth 4 | Set-Content -Path $stateFile -Encoding UTF8
        Write-Note "started gradle pid $($gradle.Id), watchdog pid $($watch.Id) (kills after $WatchSeconds s)"
    }
    'watch' {
        # Independent watchdog: records every process of the run, and stops them at the fixed total time.
        $deadline = (Get-Date).AddSeconds($WatchSeconds)
        Write-WatchLog "watch start, limit ${WatchSeconds}s"
        while ((Get-Date) -lt $deadline) {
            $state = Get-State
            if (-not $state) { break }
            if (-not (Get-SameProcess ([int]$state.gradlePid) ([long]$state.gradleTicks))) {
                Write-WatchLog 'gradle root gone'
                break
            }
            $procs = Get-AgentProcesses $state
            $state.knownPids = @($procs.Keys | ForEach-Object { [pscustomobject]@{ pid = $_; ticks = "$($procs[$_])" } })
            $state | ConvertTo-Json -Depth 4 | Set-Content -Path $stateFile -Encoding UTF8
            Start-Sleep -Seconds 3
        }
        $state = Get-State
        if ($state) {
            Write-WatchLog "stopping at limit or exit; known: $(@($state.knownPids | ForEach-Object { $_.pid }) -join ',')"
            $result = Stop-Agent $state
            Write-WatchLog "stopped: $($result.stoppedPids -join ','); leftover: $($result.leftover -join ','); portOpen: $($result.portOpen)"
        }
    }
    'wait' {
        $state = Get-State
        if (-not $state) { throw 'no agent client recorded; run start first' }
        $token = Get-Token
        $headers = @{ Authorization = "Bearer $token" }
        $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
        $attempt = 0
        while ((Get-Date) -lt $deadline) {
            $attempt++
            if (-not (Get-SameProcess ([int]$state.gradlePid) ([long]$state.gradleTicks))) {
                $now = Get-CimInstance Win32_Process -Filter "ProcessId=$($state.gradlePid)" -ErrorAction SilentlyContinue
                $nowTicks = if ($now) { $now.CreationDate.Ticks } else { 'no process' }
                Write-Note "the Gradle run ended before the bridge answered (recorded pid $($state.gradlePid), recorded ticks $($state.gradleTicks), live ticks $nowTicks)"
                Show-LogTail 40
                exit 3
            }
            try {
                $r = Invoke-WebRequest -Uri "http://127.0.0.1:$port/status" -Headers $headers -UseBasicParsing -TimeoutSec 4
                Write-Note "bridge answered after $attempt attempts: HTTP $($r.StatusCode) $($r.Content)"
                exit 0
            } catch {
                $code = $null
                if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
                if ($code) { Write-Note "bridge answered with HTTP $code (not ready to use)"; Show-LogTail 40; exit 4 }
            }
            Start-Sleep -Seconds 2
        }
        Write-Note "TIMEOUT: no /status answer within $TimeoutSeconds s; run stop now"
        Show-LogTail 40
        exit 2
    }
    'stop' {
        $state = Get-State
        $result = Stop-Agent $state
        Write-Note "stopped pids: $(@($result.stoppedPids) -join ',')"
        Write-Note "leftover pids: $(@($result.leftover) -join ',')"
        Write-Note "port ${port} listening: $($result.portOpen)"
        if ($result.leftover.Count -eq 0 -and -not $result.portOpen) {
            if (Test-Path $stateFile) { Remove-Item $stateFile }
            Write-Note 'clean'
            exit 0
        }
        exit 1
    }
}
