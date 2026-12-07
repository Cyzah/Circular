# Debug APK transactions; version.properties remains the canonical numeric source.
function Write-CircularDebugBytes {
    param([string]$Root, [string]$Path, [byte[]]$Bytes)
    $parent = [IO.Path]::GetFullPath((Join-Path $Root '.local/tmp')).TrimEnd('\')
    $scratch = Join-Path $parent ('debug-version-' + [Guid]::NewGuid().ToString('N'))
    try {
        [void][IO.Directory]::CreateDirectory($scratch)
        $staged = Join-Path $scratch 'replacement'
        [IO.File]::WriteAllBytes($staged, $Bytes)
        if ([IO.File]::Exists($Path)) { [IO.File]::Replace($staged, $Path, (Join-Path $scratch 'previous')) }
        else { [IO.File]::Move($staged, $Path) }
    } finally {
        $resolved = [IO.Path]::GetFullPath($scratch)
        if ([IO.Path]::GetDirectoryName($resolved).TrimEnd('\') -ne $parent -or
            [IO.Path]::GetFileName($resolved) -notmatch '^debug-version-[a-f0-9]{32}$') {
            throw 'Unsafe Debug version temporary path.'
        }
        if (Test-Path -LiteralPath $resolved) { Remove-Item -LiteralPath $resolved -Recurse -Force }
        if (Test-Path -LiteralPath $resolved) { throw 'Debug version temporary directory remains.' }
    }
}

function Read-CircularDebugVersion {
    param([byte[]]$Bytes)
    # A single-byte encoding preserves all original bytes around the ASCII value.
    $encoding = [Text.Encoding]::GetEncoding(28591)
    $text = $encoding.GetString($Bytes)
    $values = @{}
    foreach ($key in @('major', 'minor', 'patch', 'versionCode')) {
        $matches = [regex]::Matches($text, ('(?m)^[ \t]*(?:\xEF\xBB\xBF)?' + $key + '[ \t]*[=:][ \t]*([0-9]+)[ \t]*\r?$'))
        if ($matches.Count -ne 1) { throw "Invalid or duplicate version property: $key" }
        $values[$key] = [int]::Parse($matches[0].Groups[1].Value, [Globalization.CultureInfo]::InvariantCulture)
        if ($key -eq 'versionCode') { $codeMatch = $matches[0].Groups[1] }
    }
    if ($values.versionCode -le 0) { throw 'versionCode must be positive.' }
    return @{ Values = $values; Text = $text; CodeMatch = $codeMatch; Encoding = $encoding }
}

function Get-CircularDebugFingerprint {
    param([string]$Root, [byte[]]$VersionBytes)
    $version = Read-CircularDebugVersion $VersionBytes
    $paths = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    $sourceRoot = Join-Path $Root 'app/src'
    if (Test-Path -LiteralPath $sourceRoot) {
        foreach ($sourceSet in Get-ChildItem -LiteralPath $sourceRoot -Directory -Force) {
            if ($sourceSet.Name -match '^(test|androidTest)') { continue }
            foreach ($file in Get-ChildItem -LiteralPath $sourceSet.FullName -File -Recurse -Force) { [void]$paths.Add($file.FullName) }
        }
    }
    foreach ($directory in @($Root, (Join-Path $Root 'app'))) {
        if (Test-Path -LiteralPath $directory) {
            foreach ($file in Get-ChildItem -LiteralPath $directory -File -Force) {
                if ($file.Name -match '\.gradle(\.kts)?$|^gradle\.properties$|\.pro$') { [void]$paths.Add($file.FullName) }
            }
        }
    }
    $gradle = Join-Path $Root 'gradle'
    if (Test-Path -LiteralPath $gradle) {
        foreach ($file in Get-ChildItem -LiteralPath $gradle -File -Recurse -Force) { [void]$paths.Add($file.FullName) }
    }
    foreach ($relative in @('gradlew', 'gradlew.bat', 'tools/build.ps1', 'tools/DebugBuildVersion.ps1')) {
        $path = Join-Path $Root $relative
        if ([IO.File]::Exists($path)) { [void]$paths.Add($path) }
    }
    $ordered = [string[]]@($paths)
    [Array]::Sort($ordered, [StringComparer]::Ordinal)
    $records = [Text.StringBuilder]::new()
    [void]$records.AppendLine(('versionName={0}.{1}.{2}' -f $version.Values.major, $version.Values.minor, $version.Values.patch))
    $hash = [Security.Cryptography.SHA256]::Create()
    try {
        foreach ($path in $ordered) {
            $stream = [IO.File]::OpenRead($path)
            try { $digest = [Convert]::ToBase64String($hash.ComputeHash($stream)) } finally { $stream.Dispose() }
            $relative = $path.Substring($Root.TrimEnd('\', '/').Length + 1).Replace('\', '/')
            [void]$records.AppendLine($relative + [char]0 + $digest)
        }
        return [Convert]::ToBase64String($hash.ComputeHash([Text.Encoding]::UTF8.GetBytes($records.ToString())))
    } finally { $hash.Dispose() }
}

function Test-CircularDebugPackaging {
    param([string[]]$Tasks)
    $pattern = '^(assemble|package)(Github|LspRepo)?Debug$'
    $requested = [Collections.Generic.HashSet[string]]::new([StringComparer]::OrdinalIgnoreCase)
    $excluded = [Collections.Generic.HashSet[string]]::new([StringComparer]::OrdinalIgnoreCase)
    for ($index = 0; $index -lt $Tasks.Count; $index++) {
        $argument = $Tasks[$index]
        if ($argument -match '^(--dry-run|-m|--help|-h|-\?|--version|-v|--status|--stop|--task|--task-graph)(=|$)') { return $false }
        $exclude = $null
        if ($argument -in @('-x', '--exclude-task')) {
            $index++
            if ($index -lt $Tasks.Count) { $exclude = $Tasks[$index] }
        } elseif ($argument -match '^--exclude-task=(.+)$') { $exclude = $Matches[1] }
        elseif ($argument -match '^-x(.+)$') { $exclude = $Matches[1] }
        if ($null -ne $exclude) {
            $normalized = $exclude -replace '^(?::?app:|:)', ''
            if ($normalized -match $pattern) { [void]$excluded.Add($normalized) }
        } else {
            $normalized = $argument -replace '^(?::?app:|:)', ''
            if ($normalized -match $pattern) { [void]$requested.Add($normalized) }
        }
    }
    foreach ($request in $requested) {
        if ($excluded.Contains($request)) { continue }
        [void]($request -match $pattern)
        $kind = $Matches[1]
        $editions = if ($Matches[2]) { @($Matches[2]) } else { @('Github', 'LspRepo') }
        foreach ($edition in $editions) {
            if ($excluded.Contains($kind + $edition + 'Debug')) { continue }
            if ($kind -eq 'assemble' -and $excluded.Contains('package' + $edition + 'Debug')) { continue }
            if ($Tasks -contains '--continuous' -or $Tasks -contains '-t') {
                throw 'Debug versioning requires one build per invocation; remove --continuous/-t.'
            }
            return $true
        }
    }
    return $false
}

function Restore-CircularDebugVersion {
    param($Context)
    $current = [Convert]::ToBase64String([IO.File]::ReadAllBytes($Context.VersionPath))
    $original = [Convert]::ToBase64String($Context.OriginalBytes)
    $candidate = [Convert]::ToBase64String($Context.CandidateBytes)
    $conflict = $current -cne $candidate -and $current -cne $original
    if ($current -ceq $candidate) { Write-CircularDebugBytes $Context.Root $Context.VersionPath $Context.OriginalBytes }
    if ($null -eq $Context.PreviousStateBytes) {
        if ([IO.File]::Exists($Context.StatePath)) { [IO.File]::Delete($Context.StatePath) }
    } else { Write-CircularDebugBytes $Context.Root $Context.StatePath $Context.PreviousStateBytes }
    if ($conflict) { throw 'version.properties changed outside this Debug build; the manual edit was preserved.' }
}

function Start-CircularDebugVersion {
    param([Parameter(Mandatory)][string]$Root, [string[]]$Tasks)
    $Root = [IO.Path]::GetFullPath($Root).TrimEnd('\', '/')
    $stateDirectory = Join-Path $Root '.local/gradle-project'
    [void][IO.Directory]::CreateDirectory($stateDirectory)
    $context = [pscustomobject]@{
        Root = $Root; VersionPath = Join-Path $Root 'version.properties'
        StatePath = Join-Path $stateDirectory 'debug-version.json'
        Changed = $false; Lock = $null; Completed = $false
        OriginalBytes = $null; CandidateBytes = $null; PreviousStateBytes = $null; Fingerprint = $null
    }
    try {
        try { $context.Lock = [IO.File]::Open((Join-Path $stateDirectory 'debug-version.lock'), 'OpenOrCreate', 'ReadWrite', 'None') }
        catch { throw 'Another Circular build holds the Debug version lock; retry after it finishes.' }
        $state = $null
        if ([IO.File]::Exists($context.StatePath)) {
            $context.PreviousStateBytes = [IO.File]::ReadAllBytes($context.StatePath)
            $state = [Text.Encoding]::UTF8.GetString($context.PreviousStateBytes) | ConvertFrom-Json -ErrorAction Stop
            if ($null -eq $state -or $null -eq $state.PSObject.Properties['fingerprint']) { throw 'Invalid Debug version state.' }
            if ($null -ne $state.fingerprint -and ($state.fingerprint -isnot [string] -or
                $state.fingerprint -cnotmatch '^[A-Za-z0-9+/]{43}=$')) { throw 'Invalid Debug source fingerprint.' }
            if ($null -eq $state.fingerprint -and $null -eq $state.pending) { throw 'Incomplete Debug version state.' }
            if ($null -ne $state.pending) {
                $context.OriginalBytes = [Convert]::FromBase64String($state.pending.original)
                $context.CandidateBytes = [Convert]::FromBase64String($state.pending.candidate)
                $context.PreviousStateBytes = if ($null -eq $state.pending.previousState) { $null } else { [Convert]::FromBase64String($state.pending.previousState) }
                Restore-CircularDebugVersion $context
                $state = if ($null -eq $context.PreviousStateBytes) { $null } else { [Text.Encoding]::UTF8.GetString($context.PreviousStateBytes) | ConvertFrom-Json }
            }
        }
        if (-not (Test-CircularDebugPackaging $Tasks)) { return $context }
        $context.OriginalBytes = [IO.File]::ReadAllBytes($context.VersionPath)
        $context.Fingerprint = Get-CircularDebugFingerprint $Root $context.OriginalBytes
        if ($null -ne $state -and $state.fingerprint -ceq $context.Fingerprint) { return $context }
        $version = Read-CircularDebugVersion $context.OriginalBytes
        if ($version.Values.versionCode -eq [int]::MaxValue) { throw 'versionCode overflow.' }
        $nextCode = ($version.Values.versionCode + 1).ToString([Globalization.CultureInfo]::InvariantCulture)
        $candidate = $version.Text.Remove($version.CodeMatch.Index, $version.CodeMatch.Length).Insert($version.CodeMatch.Index, $nextCode)
        $context.CandidateBytes = $version.Encoding.GetBytes($candidate)
        $pending = @{
            fingerprint = if ($null -eq $state) { $null } else { $state.fingerprint }
            pending = @{
                original = [Convert]::ToBase64String($context.OriginalBytes)
                candidate = [Convert]::ToBase64String($context.CandidateBytes)
                previousState = if ($null -eq $context.PreviousStateBytes) { $null } else { [Convert]::ToBase64String($context.PreviousStateBytes) }
            }
        } | ConvertTo-Json -Depth 4
        Write-CircularDebugBytes $Root $context.StatePath ([Text.Encoding]::UTF8.GetBytes($pending))
        $context.Changed = $true
        Write-CircularDebugBytes $Root $context.VersionPath $context.CandidateBytes
        return $context
    } catch {
        try { if ($context.Changed) { Restore-CircularDebugVersion $context } }
        finally { if ($null -ne $context.Lock) { $context.Lock.Dispose() } }
        throw
    }
}

function Complete-CircularDebugVersion {
    param([Parameter(Mandatory)]$Context, [Parameter(Mandatory)][bool]$Succeeded)
    if ($Context.Completed) { return }
    try {
        if ($Succeeded -and $null -ne $Context.Fingerprint) {
                try {
                    $current = [IO.File]::ReadAllBytes($Context.VersionPath)
                    $expected = if ($Context.Changed) { $Context.CandidateBytes } else { $Context.OriginalBytes }
                    if ([Convert]::ToBase64String($current) -cne [Convert]::ToBase64String($expected)) { throw 'version.properties changed during the Debug build.' }
                    if ((Get-CircularDebugFingerprint $Context.Root $current) -cne $Context.Fingerprint) { throw 'Production sources changed during the Debug build; retry with stable sources.' }
                    if ($Context.Changed) {
                        $state = @{ fingerprint = $Context.Fingerprint; pending = $null } | ConvertTo-Json
                        Write-CircularDebugBytes $Context.Root $Context.StatePath ([Text.Encoding]::UTF8.GetBytes($state))
                    }
                } catch { if ($Context.Changed) { Restore-CircularDebugVersion $Context }; throw }
        } elseif ($Context.Changed) { Restore-CircularDebugVersion $Context }
    } finally {
        $Context.Completed = $true
        if ($null -ne $Context.Lock) { $Context.Lock.Dispose() }
    }
}
