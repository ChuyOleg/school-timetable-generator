$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$results = @()

foreach ($suite in @(
    @{ Name = 'Backend'; Directory = 'backend'; Command = 'mvn'; Arguments = @('test') }
    @{ Name = 'Frontend'; Directory = 'frontend'; Command = 'npm'; Arguments = @('test', '--', '--watch=false', '--browsers=ChromeHeadless') }
)) {
    $code = 1
    $entered = $false
    try {
        Push-Location (Join-Path $root $suite.Directory)
        $entered = $true
        Write-Host "Running $($suite.Name) tests"
        $command = $suite.Command
        $arguments = $suite.Arguments
        & $command @arguments
        $code = $LASTEXITCODE
    } catch {
        Write-Warning "$($suite.Name) could not run: $_"
    } finally {
        if ($entered) { Pop-Location }
    }
    $results += [pscustomobject]@{ Suite = $suite.Name; ExitCode = $code }
}

Write-Host 'Test summary'
$results | Format-Table -AutoSize | Out-Host
if (@($results | Where-Object ExitCode -ne 0).Count -gt 0) { exit 1 }
exit 0
