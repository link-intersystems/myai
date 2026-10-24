# sbx-opencode.ps1 - runs OpenCode in the Docker sandbox of a project directory.
# Windows PowerShell version of sbx-opencode; keep both in sync.
#
# Usage: sbx-opencode.ps1 COMMAND [OPTIONS]
#
# `sbx-opencode.ps1 COMMAND ...` runs the script sbx-opencode-COMMAND.ps1 next to this
# one with the remaining arguments, so a new command is just a new script.

# No param() block: splatting elements of $args keeps option names such as -Model,
# which a [string[]] parameter would turn into plain values.
$command = $args[0]
$rest = @($args | Select-Object -Skip 1)
$script = Join-Path $PSScriptRoot "sbx-opencode-$command.ps1"

if ($command -notmatch '^[a-z][a-z-]*$' -or -not (Test-Path -LiteralPath $script -PathType Leaf)) {
    $lines = @("Usage: sbx-opencode.ps1 COMMAND [OPTIONS]", "", "Commands:")
    foreach ($file in Get-ChildItem -LiteralPath $PSScriptRoot -Filter 'sbx-opencode-*.ps1') {
        # The command's description is the rest of the first line of its script.
        $name = $file.BaseName.Substring('sbx-opencode-'.Length)
        $description = (Get-Content -LiteralPath $file.FullName -TotalCount 1) -replace '^[^-]*- ', ''
        $lines += '  {0,-8} {1}' -f $name, $description
    }
    Write-Error ($lines -join [Environment]::NewLine) -ErrorAction Continue
    exit 2
}

& $script @rest
exit $LASTEXITCODE
