# Smoke test of a desktop package: extract it into an empty folder, start it, and check that it
# stays alive, writes a log file into the data folder, deletes a recording that a crash left behind and (Windows)
# encrypts a stored API key, in each language of the app. Dot-source after Common.ps1.

$script:SmokeKey = 'smoke-test-key-in-the-clear'

function Expand-Package {
    param([string]$Package, [string]$Destination)
    if ($Package.EndsWith('.zip')) {
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        [System.IO.Compression.ZipFile]::ExtractToDirectory($Package, $Destination)
        return $true
    }
    return (Invoke-Native 'tar' @('-xzf', $Package, '-C', $Destination))
}

function Get-LauncherPath {
    param([string]$ExtractedRoot)
    if (Test-IsWindowsHost) {
        return Join-Path $ExtractedRoot "$($script:AppName)/$($script:AppName).exe"
    }
    return Join-Path $ExtractedRoot "$($script:AppName)/bin/$($script:AppName)"
}

function Start-VirtualDisplay {
    # GUI apps need a display on CI Linux. Returns the Xvfb process, or $null on Windows.
    if (Test-IsWindowsHost) {
        return $null
    }
    $xvfb = Start-Process -FilePath 'Xvfb' -ArgumentList @(':99', '-screen', '0', '1280x720x24') -PassThru
    $env:DISPLAY = ':99'
    Start-Sleep -Seconds 2
    return $xvfb
}

function Wait-ForLogFile {
    param([string]$LogDirectory, [System.Diagnostics.Process]$App, [int]$TimeoutSeconds = 40)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if ($App.HasExited) {
            Write-Warning "App exited early with code $($App.ExitCode)"
            return $false
        }
        $logs = Get-ChildItem -LiteralPath $LogDirectory -Filter '*.log' -ErrorAction SilentlyContinue
        if ($null -ne $logs) {
            return $true
        }
        Start-Sleep -Seconds 1
    }
    Write-Warning "No *.log file in $LogDirectory after $TimeoutSeconds s"
    return $false
}

function Test-EngineSelfTest {
    # The app loads ONNX Runtime in the background and logs the result; its native files must come from <data>/native.
    param([string]$DataDirectory, [int]$TimeoutSeconds = 30)
    $logFile = Join-Path $DataDirectory 'logs/glyphdraft.log'
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $text = Get-Content -LiteralPath $logFile -Raw -ErrorAction SilentlyContinue
        if ($text -match 'self-test failed') {
            Write-Warning "Engine self-test failed: $(($text -split "`n" | Select-String 'self-test failed') -join ' ')"
            return $false
        }
        if (($text -match 'engine self-test: ok') -and ($text -match 'tesseract self-test: ok')) {
            $native = Join-Path $DataDirectory 'native'
            $onnx = Get-ChildItem -LiteralPath $native -Filter '*onnxruntime.*' -ErrorAction SilentlyContinue
            if ($null -eq $onnx) {
                Write-Warning 'Engine self-test passed, but ONNX Runtime was not loaded from <data>/native'
                return $false
            }
            $javacpp = Get-ChildItem -LiteralPath (Join-Path $native 'javacpp') -Recurse -Filter '*tesseract*' -ErrorAction SilentlyContinue
            if ($null -eq $javacpp) {
                Write-Warning 'Tesseract self-test passed, but JavaCPP did not unpack its libraries into <data>/native/javacpp'
                return $false
            }
            return $true
        }
        Start-Sleep -Seconds 1
    }
    Write-Warning "No engine self-test result in the log after $TimeoutSeconds s"
    return $false
}

function Get-ProcessTree {
    # The process and the processes it started, at any depth. Windows only: the jpackage launcher runs the app in a
    # second process, and Windows cannot delete files that a process still uses. Linux can.
    param([System.Diagnostics.Process]$Root)
    $Root
    if (-not (Test-IsWindowsHost)) {
        return
    }
    foreach ($entry in @(Get-CimInstance Win32_Process -Filter "ParentProcessId = $($Root.Id)")) {
        $child = Get-Process -Id $entry.ProcessId -ErrorAction SilentlyContinue
        # Windows reuses process ids: a process that is older than its "parent" is not its child.
        if ($null -ne $child -and $child.StartTime -ge $Root.StartTime) {
            Get-ProcessTree $child
        }
    }
}

function Stop-ProcessAndWait {
    # Windows keeps files locked until a process has really exited, so wait for the whole tree before deleting them.
    param([System.Diagnostics.Process]$Process)
    if ($null -eq $Process) {
        return
    }
    # Listed before anything is stopped, while the parent links can still be followed.
    $tree = @(Get-ProcessTree $Process)
    foreach ($member in $tree) {
        if (-not $member.HasExited) {
            # A child can end by itself right here, because its parent ended; the wait below checks that it is gone.
            Stop-Process -Id $member.Id -Force -ErrorAction SilentlyContinue
        }
    }
    foreach ($member in $tree) {
        if (-not $member.WaitForExit(15000)) {
            Write-Warning "Process $($member.Id) did not exit within 15 s"
        }
    }
}

function Get-AppLanguages {
    # The codes of the string files: values/ is English, values-<code>/ is another language.
    $resources = Join-Path $script:RepoRoot 'ui/src/commonMain/composeResources'
    foreach ($folder in @(Get-ChildItem -LiteralPath $resources -Directory -Filter 'values*' | Sort-Object Name)) {
        if ($folder.Name -eq 'values') {
            'en'
        }
        else {
            $folder.Name -replace '^values-', ''
        }
    }
}

function Test-ScreenErrors {
    # A failure while the screen is built does not end the app: it shows a message and prints the exception. Only an
    # exception that nothing caught counts; the graphics library may report one of its own and go on another way.
    param([string]$ErrorFile)
    $failures = @(Select-String -LiteralPath $ErrorFile -Pattern 'Exception in thread' -CaseSensitive -ErrorAction SilentlyContinue)
    if ($failures.Count -eq 0) {
        return $true
    }
    Write-Warning 'The app printed an exception:'
    Get-Content -LiteralPath $ErrorFile -TotalCount 40 | Out-Host
    return $false
}

function Test-LanguageSetting {
    # The app logs the language that its settings name when it builds its window, which can take longer than the engine
    # self-test on a computer without a graphics card (CI on Linux).
    param([string]$DataDirectory, [string]$Language, [int]$TimeoutSeconds = 30)
    $logFile = Join-Path $DataDirectory 'logs/glyphdraft.log'
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if (Select-String -LiteralPath $logFile -Pattern "app language: $Language$" -Quiet) {
            return $true
        }
        Start-Sleep -Seconds 1
    }
    Write-Warning "The log does not name $Language as the language of the app after $TimeoutSeconds s; the log:"
    Get-Content -LiteralPath $logFile -Tail 40 | Out-Host
    return $false
}

function Set-EarlierKeyFile {
    # A key file as versions up to 0.11 wrote it, with the key in the clear. It is not a real key.
    param([string]$DataDirectory)
    Set-Content -LiteralPath (Join-Path $DataDirectory 'keys.properties') -Value "anthropic=$script:SmokeKey" -Encoding Ascii
}

function Test-StoredKey {
    # On Windows the app encrypts the keys of an earlier version when it starts (decision 0069), with JNA's library
    # unpacked into the data folder. On Linux the file stays as it is.
    param([string]$DataDirectory, [int]$TimeoutSeconds = 30)
    if (-not (Test-IsWindowsHost)) {
        return $true
    }
    $keyFile = Join-Path $DataDirectory 'keys.properties'
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $text = Get-Content -LiteralPath $keyFile -Raw -ErrorAction SilentlyContinue
        if (($text -match 'anthropic=dpapi') -and -not $text.Contains($script:SmokeKey)) {
            $jna = Get-ChildItem -LiteralPath (Join-Path $DataDirectory 'native/jna') -Filter '*.dll' -ErrorAction SilentlyContinue
            if ($null -eq $jna) {
                Write-Warning 'The key was encrypted, but JNA did not unpack its library into <data>/native/jna'
                return $false
            }
            return $true
        }
        Start-Sleep -Seconds 1
    }
    Write-Warning "The stored API key is still in the clear after $TimeoutSeconds s; the log:"
    Get-Content -LiteralPath (Join-Path $DataDirectory 'logs/glyphdraft.log') -Tail 40 | Out-Host
    return $false
}

function Set-LeftRecording {
    # What a crash in the middle of a recording leaves behind (decision 0078).
    param([string]$DataDirectory)
    $folder = Join-Path $DataDirectory 'recordings/left-by-a-crash'
    New-EmptyDirectory $folder
    Set-Content -LiteralPath (Join-Path $folder 'Recording.wav') -Value 'not a real recording' -Encoding Ascii
    Set-Content -LiteralPath (Join-Path $folder 'in-use.lock') -Value '' -Encoding Ascii
}

function Test-LeftRecording {
    # A recording is temporary: nothing of it may stay on the disk once nobody can save it any more.
    param([string]$DataDirectory, [int]$TimeoutSeconds = 30)
    $folder = Join-Path $DataDirectory 'recordings/left-by-a-crash'
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if (-not (Test-Path -LiteralPath $folder)) {
            return $true
        }
        Start-Sleep -Seconds 1
    }
    Write-Warning "The recording left behind is still there after $TimeoutSeconds s; the log:"
    Get-Content -LiteralPath (Join-Path $DataDirectory 'logs/glyphdraft.log') -Tail 40 | Out-Host
    return $false
}

function Test-AppStart {
    # Starts the app with a data folder that holds only the choice of the language, a key file of an earlier version and
    # a recording that was left behind.
    param([string]$Launcher, [string]$DataDirectory, [string]$Language)
    New-EmptyDirectory $DataDirectory
    Set-Content -LiteralPath (Join-Path $DataDirectory 'settings.properties') -Value "appLanguage=$Language" -Encoding Ascii
    Set-EarlierKeyFile $DataDirectory
    Set-LeftRecording $DataDirectory
    $env:GLYPHDRAFT_DATA_DIR = $DataDirectory
    $errorFile = "$DataDirectory-errors.txt"
    $app = $null
    try {
        $app = Start-Process -FilePath $Launcher -PassThru -RedirectStandardError $errorFile
        if (-not (Wait-ForLogFile (Join-Path $DataDirectory 'logs') $app)) {
            return $false
        }
        if (-not (Test-EngineSelfTest $DataDirectory)) {
            return $false
        }
        if (-not (Test-StoredKey $DataDirectory)) {
            return $false
        }
        if (-not (Test-LeftRecording $DataDirectory)) {
            return $false
        }
        if (-not (Test-LanguageSetting $DataDirectory $Language)) {
            Get-Content -LiteralPath $errorFile -TotalCount 40 | Out-Host
            return $false
        }
        # The language is known; give the screen the time to show it, or to fail.
        Start-Sleep -Seconds 3
        if ($app.HasExited) {
            Write-Warning "App exited after starting, code $($app.ExitCode)"
            return $false
        }
        if (-not (Test-ScreenErrors $errorFile)) {
            return $false
        }
        Write-Host "The app starts in the language $Language."
        return $true
    }
    finally {
        Stop-ProcessAndWait $app
        Remove-Item Env:\GLYPHDRAFT_DATA_DIR -ErrorAction SilentlyContinue
    }
}

function Test-DesktopSmoke {
    param([string]$Package)
    $work = Join-Path ([System.IO.Path]::GetTempPath()) "glyphdraft-smoke-$([guid]::NewGuid().ToString('N'))"
    New-EmptyDirectory $work
    $display = $null
    try {
        if (-not (Expand-Package $Package $work)) {
            Write-Warning 'Could not extract the package'
            return $false
        }
        $display = Start-VirtualDisplay
        foreach ($language in @(Get-AppLanguages)) {
            if (-not (Test-AppStart (Get-LauncherPath $work) (Join-Path $work "data-$language") $language)) {
                Write-Warning "The smoke test failed in the language $language"
                return $false
            }
        }
        return $true
    }
    finally {
        Stop-ProcessAndWait $display
        $removed = Invoke-WithRetry { Remove-Item -LiteralPath $work -Recurse -Force -ErrorAction Stop }
        if (-not $removed) {
            Write-Warning "Could not delete the temporary folder $work"
        }
    }
}
