$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$runId = [Guid]::NewGuid().ToString('N')
$testRoot = Join-Path $root ".local/tests/debug-version-$runId"
$fixture = Join-Path $testRoot 'project'
$context = $null

function Assert-Equal($Expected, $Actual, [string]$Description) {
    if ($Expected -cne $Actual) { throw "$Description expected '$Expected', got '$Actual'." }
}
function Read-Code {
    $text = [IO.File]::ReadAllText((Join-Path $fixture 'version.properties'))
    return [int][regex]::Match($text, '(?m)^versionCode=(\d+)').Groups[1].Value
}
function Set-Version([int]$Code, [int]$Patch = 6) {
    $text = [string]::Join([char]10, @('major=3', 'minor=2', "patch=$Patch", "versionCode=$Code", ''))
    [IO.File]::WriteAllText((Join-Path $fixture 'version.properties'), $text)
}
function Assert-NoIncrement([string[]]$Tasks, [string]$Description) {
    $before = Read-Code
    $session = Start-CircularDebugVersion -Root $fixture -Tasks $Tasks
    try {
        Assert-Equal $false $session.Changed $Description
        Assert-Equal $before (Read-Code) $Description
    } finally { Complete-CircularDebugVersion -Context $session -Succeeded $true }
}

try {
    [void][IO.Directory]::CreateDirectory((Join-Path $fixture 'app/src/main/kotlin'))
    [void][IO.Directory]::CreateDirectory((Join-Path $fixture 'app/src/test/kotlin'))
    [IO.File]::WriteAllText((Join-Path $fixture 'app/src/main/kotlin/App.kt'), 'class App')
    Set-Version 100
    . (Join-Path $root 'tools/DebugBuildVersion.ps1')

    $rejected = $false
    try { $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug', '--continuous') } catch { $rejected = $true }
    Assert-Equal $true $rejected 'Continuous builds require separate versioned invocations'
    Assert-Equal 100 (Read-Code) 'Unsupported continuous mode does not consume a code'

    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug', ':app:assembleLspRepoDebug')
    Assert-Equal $true $context.Changed 'First Debug build advances once'
    Assert-Equal 101 (Read-Code) 'Both editions share one candidate'
    Complete-CircularDebugVersion -Context $context -Succeeded $true
    $context = $null
    Assert-NoIncrement @(':app:assembleLspRepoDebug') 'Other edition reuses the same source version'
    Assert-NoIncrement @('app:assembleGithubDebug') 'Relative Gradle task paths share the source record'
    Assert-NoIncrement @(':app:assembleGithubDebug', '--rerun-tasks') 'Forced rebuild is not a new source version'

    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug')
    [IO.File]::WriteAllText((Join-Path $fixture 'app/src/main/kotlin/App.kt'), 'class App { val transient = 1 }')
    $rejected = $false
    try { Complete-CircularDebugVersion -Context $context -Succeeded $true } catch { $rejected = $true }
    $context = $null
    Assert-Equal $true $rejected 'Unchanged-source builds also detect edits made during compilation'
    Assert-Equal 101 (Read-Code) 'A source conflict never adds a code'
    [IO.File]::WriteAllText((Join-Path $fixture 'app/src/main/kotlin/App.kt'), 'class App')

    [IO.File]::WriteAllText((Join-Path $fixture 'README.md'), 'documentation')
    [IO.File]::WriteAllText((Join-Path $fixture 'app/src/test/kotlin/AppTest.kt'), 'class AppTest')
    (Get-Item -LiteralPath (Join-Path $fixture 'app/src/main/kotlin/App.kt')).LastWriteTimeUtc = [DateTime]::UtcNow.AddDays(-1)
    Assert-NoIncrement @(':app:assembleGithubDebug') 'Docs, tests and timestamps do not advance'

    [IO.File]::WriteAllText((Join-Path $fixture 'app/src/main/kotlin/App.kt'), 'class App { val value = 1 }')
    foreach ($tasks in @(
        @(':app:testGithubDebugUnitTest', ':app:lintGithubDebug'),
        @(':app:assembleGithubDebug', '--dry-run'),
        @(':app:assembleGithubDebug', '-m'),
        @(':app:assembleGithubDebug', '--help'),
        @(':app:assembleGithubDebug', '--version'),
        @(':app:assembleGithubDebug', '--task-graph'),
        @(':app:assembleGithubDebug', '-?'),
        @(':app:assembleGithubDebug', '-x', ':app:packageGithubDebug'),
        @(':app:assembleGithubDebug', '--exclude-task=:app:packageGithubDebug')
    )) { Assert-NoIncrement $tasks 'Non-packaging invocation leaves a changed source pending' }

    foreach ($tasks in @(
        @('app:assembleGithubDebug'),
        @('help', ':app:assembleGithubDebug'),
        @(':app:packageGithubDebug', '-x', ':app:assembleGithubDebug')
    )) {
        $context = Start-CircularDebugVersion -Root $fixture -Tasks $tasks
        try { Assert-Equal $true $context.Changed 'A requested packaging task still allocates its code' }
        finally { Complete-CircularDebugVersion -Context $context -Succeeded $false; $context = $null }
    }

    $previousVersion = [IO.File]::ReadAllText((Join-Path $fixture 'version.properties'))
    $previousState = [IO.File]::ReadAllText((Join-Path $fixture '.local/gradle-project/debug-version.json'))
    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug')
    Assert-Equal 102 (Read-Code) 'Changed source receives next code'
    Complete-CircularDebugVersion -Context $context -Succeeded $false
    $context = $null
    Assert-Equal $previousVersion ([IO.File]::ReadAllText((Join-Path $fixture 'version.properties'))) 'Failure restores exact version contents'
    Assert-Equal $previousState ([IO.File]::ReadAllText((Join-Path $fixture '.local/gradle-project/debug-version.json'))) 'Failure restores successful fingerprint'

    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug', '-x', 'lintGithubDebug')
    Assert-Equal 102 (Read-Code) 'Retry reuses the unconsumed code'
    $blocked = $false
    try { Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleLspRepoDebug') | Out-Null } catch { $blocked = $true }
    Assert-Equal $true $blocked 'Concurrent builds cannot allocate another code'
    Complete-CircularDebugVersion -Context $context -Succeeded $true
    $context = $null

    [void][IO.Directory]::CreateDirectory((Join-Path $fixture 'app/src/main/res/raw'))
    [IO.File]::WriteAllText((Join-Path $fixture 'app/src/main/res/raw/value.txt'), 'resource')
    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug')
    Assert-Equal 103 (Read-Code) 'Resource changes count'
    $context.Lock.Dispose()
    $context = $null
    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug')
    Assert-Equal 103 (Read-Code) 'Interrupted transaction is recovered before retry'
    Complete-CircularDebugVersion -Context $context -Succeeded $true
    $context = $null

    [IO.File]::WriteAllText((Join-Path $fixture 'app/build.gradle.kts'), '// configuration')
    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleDebug')
    Assert-Equal 104 (Read-Code) 'Build configuration changes count'
    [IO.File]::WriteAllText((Join-Path $fixture 'app/src/main/kotlin/App.kt'), 'class App { val value = 2 }')
    $rejected = $false
    try { Complete-CircularDebugVersion -Context $context -Succeeded $true } catch { $rejected = $true }
    $context = $null
    Assert-Equal $true $rejected 'Source edits during a build cannot be committed as a completed fingerprint'
    Assert-Equal 103 (Read-Code) 'Source conflict rolls back the candidate'

    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug')
    Set-Version 200 7
    $rejected = $false
    try { Complete-CircularDebugVersion -Context $context -Succeeded $true } catch { $rejected = $true }
    $context = $null
    Assert-Equal $true $rejected 'Manual version edits during a build are reported'
    Assert-Equal 200 (Read-Code) 'Manual edits are never overwritten by rollback'
    $context = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug')
    Complete-CircularDebugVersion -Context $context -Succeeded $true
    $context = $null
    Assert-Equal 201 (Read-Code) 'Next build continues from the manually chosen base'
    if ([IO.File]::ReadAllText((Join-Path $fixture 'version.properties')) -notmatch '(?m)^patch=7$') { throw 'Automatic code update changed the manual version name.' }

    Set-Version 250 7
    Assert-NoIncrement @(':app:assembleGithubDebug') 'A manual code edit is not a source change'

    Set-Version ([int]::MaxValue) 7
    [IO.File]::WriteAllText((Join-Path $fixture 'app/src/main/kotlin/App.kt'), 'class App { val value = 3 }')
    $rejected = $false
    try { Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug') | Out-Null } catch { $rejected = $true }
    Assert-Equal $true $rejected 'Overflow is rejected'
    Assert-Equal ([int]::MaxValue) (Read-Code) 'Overflow does not modify the version'
    Set-Version 300 7
    foreach ($invalidState in @('{invalid', '{"fingerprint":123}')) {
        [IO.File]::WriteAllText((Join-Path $fixture '.local/gradle-project/debug-version.json'), $invalidState)
        $rejected = $false
        $unexpected = $null
        try { $unexpected = Start-CircularDebugVersion -Root $fixture -Tasks @(':app:assembleGithubDebug') } catch { $rejected = $true }
        finally { if ($null -ne $unexpected) { Complete-CircularDebugVersion -Context $unexpected -Succeeded $false } }
        Assert-Equal $true $rejected 'A corrupt state is not silently treated as a first build'
        Assert-Equal 300 (Read-Code) 'A corrupt state does not consume a version'
    }
    Write-Output 'DebugBuildVersionTest passed: source identity, task selection, variants, retry, interruption, conflicts and overflow'
} finally {
    if ($null -ne $context) { Complete-CircularDebugVersion -Context $context -Succeeded $false }
    $resolved = [IO.Path]::GetFullPath($testRoot)
    $expectedParent = [IO.Path]::GetFullPath((Join-Path $root '.local/tests')).TrimEnd('\')
    if ([IO.Path]::GetDirectoryName($resolved).TrimEnd('\') -ne $expectedParent -or [IO.Path]::GetFileName($resolved) -ne "debug-version-$runId") { throw 'Unsafe Debug version test cleanup target.' }
    if (Test-Path -LiteralPath $resolved) { Remove-Item -LiteralPath $resolved -Recurse -Force }
    if (Test-Path -LiteralPath $resolved) { throw 'Debug version test temporary directory remains.' }
}
