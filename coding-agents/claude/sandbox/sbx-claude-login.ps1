# sbx-claude-login.ps1 - runs `claude auth login` in the sandbox of the current directory.
# Windows PowerShell version of sbx-claude-login; keep both in sync. Usually run as `sbx-claude.ps1 login`.
#
# The sandbox is the first one `sbx ls` lists of: claude-<lowercased directory
# name>-<first 8 hex digits of the SHA-256 of the lowercased path>, as
# sbx-claude-run.ps1 names it, and claude-<directory name>, as `sbx run claude` names it.
[CmdletBinding(PositionalBinding = $false)]
param()

$ErrorActionPreference = 'Stop'

# The sandbox name for the resolved project path, as sbx-claude-run.ps1 computes it.
function Get-HashedSandboxName([string]$Path) {
    $lowerPath = $Path.ToLowerInvariant()
    $sha256 = [System.Security.Cryptography.SHA256]::Create()
    try {
        $hashBytes = $sha256.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($lowerPath))
    } finally {
        $sha256.Dispose()
    }
    $hash = ([System.BitConverter]::ToString($hashBytes) -replace '-', '').Substring(0, 8).ToLowerInvariant()
    $safeDir = (Split-Path -Path $lowerPath -Leaf) -replace '[^a-zA-Z0-9_-]', '-'
    return "claude-$safeDir-$hash"
}

$path = (Get-Location).ProviderPath.TrimEnd('\', '/')
$hashedName = Get-HashedSandboxName $path
$dir = Split-Path -Path $path -Leaf
$sandboxes = & sbx ls 2>&1 | Out-String
if ($LASTEXITCODE -ne 0) {
    throw "Failed to list sandboxes"
}
foreach ($name in @($hashedName, "claude-$dir")) {
    if ($sandboxes -match "(?m)(^|\s)$([regex]::Escape($name))(\s|$)") {
        # The login code is read from the terminal, since claude auth login inside
        # `sbx exec` cannot read it itself.
        & sbx exec -it $name bash -lc '{ read -r CODE < /dev/tty; echo $CODE; } | claude auth login'
        exit $LASTEXITCODE
    }
}
throw "sbx-claude login: no sandbox $hashedName or claude-$dir for $path"
