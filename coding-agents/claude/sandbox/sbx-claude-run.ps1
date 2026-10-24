# sbx-claude-run.ps1 - starts Claude Code in the sandbox of a project directory, creating the sandbox if needed.
# Windows PowerShell version of sbx-claude-run; keep both in sync. Usually run as `sbx-claude.ps1 run`.
#
# Options (defaults in brackets):
#   -Model, -m NAME                 router, native (Anthropic API) or an Ollama model [router]
#   -WorkingDirectory, -wd DIR      project directory [current directory]
#   -DiskSize, -ds SIZE             root filesystem size of a new sandbox [100g]
#   -RouterBaseUrl URL              [$env:MYAI_ROUTER_BASE_URL]
#   -OllamaBaseUrl URL              [$env:MYAI_OLLAMA_BASE_URL]
#   -ServerCertPath, -cert FILE     [$env:MYAI_SERVER_CERT_PATH or ~/.myai/server.pem]
#   -McpConfigPath, -mcp FILE       [$env:MYAI_MCP_CONFIG_PATH or ~/.myai/mcp.json]
#   -DebugLog                       write a Claude debug log to .claude-debug.log
#
# The sandbox is named claude-<lowercased directory name>-<first 8 hex digits of
# the SHA-256 of the lowercased path>; sbx-claude-login.ps1 finds it by that name.
[CmdletBinding(PositionalBinding = $false)]
param(
    [Alias('m')]
    [ValidateNotNullOrEmpty()]
    [string]$Model = "router",

    [Alias('wd')]
    [ValidateNotNullOrEmpty()]
    [string]$WorkingDirectory = (Get-Location).Path,

    [Alias('ds')]
    [ValidateNotNullOrEmpty()]
    [string]$DiskSize = "100g",

    [ValidateNotNullOrEmpty()]
    [string]$RouterBaseUrl = $env:MYAI_ROUTER_BASE_URL,

    [ValidateNotNullOrEmpty()]
    [string]$OllamaBaseUrl = $env:MYAI_OLLAMA_BASE_URL,

    [Alias('cert')]
    [string]$ServerCertPath = $env:MYAI_SERVER_CERT_PATH,

    [Alias('mcp')]
    [string]$McpConfigPath = $env:MYAI_MCP_CONFIG_PATH,

    [switch]$DebugLog
)

# Add new options to param() and to the header; aliases and defaults stay with each option.

# The sandbox name for the resolved project path, as sbx-claude-login.ps1 computes it.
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

function Invoke-Run {
    $nativeClaude = $Model -eq "native"

    if (-not $nativeClaude) {
        if ($Model -eq "router") {
            $baseUrl = $RouterBaseUrl
            $baseUrlSetting = "-RouterBaseUrl or MYAI_ROUTER_BASE_URL"
        } else {
            $baseUrl = $OllamaBaseUrl
            $baseUrlSetting = "-OllamaBaseUrl or MYAI_OLLAMA_BASE_URL"
        }

        if ([string]::IsNullOrWhiteSpace($baseUrl)) {
            throw "Configure $baseUrlSetting."
        }
    }

    $resolvedPath = (Resolve-Path -LiteralPath $WorkingDirectory -ErrorAction Stop).ProviderPath
    if ([string]::IsNullOrWhiteSpace($resolvedPath)) {
        throw "Working directory could not be resolved: $WorkingDirectory"
    }
    $resolvedPath = $resolvedPath.TrimEnd('\', '/').ToLowerInvariant()
    $sandboxName = Get-HashedSandboxName $resolvedPath

    # Discover global kits first; project kits override matching directory names.
    $specsRoot = Join-Path $resolvedPath ".specs"
    $globalSpecsRoot = Join-Path $HOME ".myai/specs"
    $kitsByName = @{}

    foreach ($root in @($globalSpecsRoot, $specsRoot)) {
        if (Test-Path -LiteralPath $root -PathType Container) {
            Get-ChildItem -LiteralPath $root -Directory |
                    Where-Object {
                        Test-Path -LiteralPath (Join-Path $_.FullName "spec.yaml") -PathType Leaf
                    } |
                    ForEach-Object {
                        $kitsByName[$_.Name] = $_.FullName
                    }
        }
    }
    $kitDirectories = @(
    $kitsByName.GetEnumerator() |
            Sort-Object Key |
            ForEach-Object { $_.Value }
    )

    Write-Host ""
    Write-Host "Claude Sandbox"
    Write-Host "=============="
    Write-Host "Working directory: $resolvedPath"
    Write-Host "Sandbox:           $sandboxName"
    Write-Host "Model:             $Model"
    Write-Host "Disk size:         $DiskSize"
    Write-Host "Project specs:     $specsRoot"
    Write-Host "Global specs:      $globalSpecsRoot"
    Write-Host ""
    Write-Host "Found $($kitDirectories.Count) kit(s):"
    foreach ($kit in $kitDirectories) {
        $kitName = Split-Path $kit -Leaf
        Write-Host "  [$kitName]"
        Write-Host "    $(Join-Path $kit 'spec.yaml')"
    }
    Write-Host ""

    $sandboxList = & sbx ls 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to list sandboxes"
    }
    $sandboxExists = $sandboxList -match "(?m)\b$([regex]::Escape($sandboxName))\b"

    if ($sandboxExists) {
        Write-Host "Sandbox already exists."
        Write-Host "NOTE: Existing sandbox disk size will not be changed."
        $sandboxInfo = & sbx inspect $sandboxName 2>&1 | Out-String
        if ($LASTEXITCODE -ne 0) {
            throw "Failed to inspect sandbox '$sandboxName'"
        }
        foreach ($kit in $kitDirectories) {
            $kitName = Split-Path $kit -Leaf
            $kitPattern = "(?im)(?:\\|/)$([regex]::Escape($kitName))(?:\s|$)"
            if ($sandboxInfo -match $kitPattern) {
                Write-Host "Kit [$kitName] already attached - skipping."
                continue
            }
            Write-Host "Adding kit [$kitName]..."
            & sbx kit add $sandboxName $kit
            if ($LASTEXITCODE -ne 0) {
                throw "Failed to apply kit '$kitName' (exit code $LASTEXITCODE)"
            }
        }
    } else {
        Write-Host "Sandbox does not exist and will be created."
        Write-Host "Root filesystem size: $DiskSize"
    }

    # An explicit certificate path overrides the default in the user home.
    if ([string]::IsNullOrWhiteSpace($ServerCertPath)) {
        $sourceCert = Join-Path $HOME ".myai/server.pem"
    } else {
        $sourceCert = [Environment]::ExpandEnvironmentVariables($ServerCertPath)
        if ($sourceCert -eq '~') {
            $sourceCert = $HOME
        } elseif ($sourceCert.StartsWith('~/') -or $sourceCert.StartsWith('~\')) {
            $sourceCert = Join-Path $HOME $sourceCert.Substring(2)
        }
    }
    if (-not (Test-Path -LiteralPath $sourceCert -PathType Leaf)) {
        throw "Server certificate not found: $sourceCert. Set -ServerCertPath or MYAI_SERVER_CERT_PATH, or create ~/.myai/server.pem."
    }
    $sourceCert = (Resolve-Path -LiteralPath $sourceCert -ErrorAction Stop).ProviderPath
    $certDirectory = Join-Path $resolvedPath ".sandbox/certs"
    New-Item -ItemType Directory -Path $certDirectory -Force | Out-Null
    $destinationCert = Join-Path $certDirectory "ca.crt"
    if ($sourceCert -ne $destinationCert) {
        Copy-Item -LiteralPath $sourceCert -Destination $destinationCert -Force -ErrorAction Stop
    }

    # Copy the central MCP configuration into the mounted workspace.
    if ([string]::IsNullOrWhiteSpace($McpConfigPath)) {
        $sourceMcp = Join-Path $HOME ".myai/mcp.json"
    } else {
        $sourceMcp = [Environment]::ExpandEnvironmentVariables($McpConfigPath)
        if ($sourceMcp -eq '~') {
            $sourceMcp = $HOME
        } elseif ($sourceMcp.StartsWith('~/') -or $sourceMcp.StartsWith('~\')) {
            $sourceMcp = Join-Path $HOME $sourceMcp.Substring(2)
        }
    }
    if (-not (Test-Path -LiteralPath $sourceMcp -PathType Leaf)) {
        throw "MCP configuration not found: $sourceMcp. Set -McpConfigPath or MYAI_MCP_CONFIG_PATH, or create ~/.myai/mcp.json."
    }
    $sourceMcp = (Resolve-Path -LiteralPath $sourceMcp -ErrorAction Stop).ProviderPath
    try {
        $mcpConfig = Get-Content -LiteralPath $sourceMcp -Raw -ErrorAction Stop |
                ConvertFrom-Json -ErrorAction Stop
        if ($null -eq $mcpConfig -or
                $null -eq $mcpConfig.PSObject.Properties['mcpServers']) {
            throw "The configuration must contain a mcpServers object."
        }
    } catch {
        throw "Invalid MCP configuration '$sourceMcp': $($_.Exception.Message)"
    }
    $configDirectory = Join-Path $resolvedPath ".sandbox/config"
    New-Item -ItemType Directory -Path $configDirectory -Force | Out-Null
    $destinationMcp = Join-Path $configDirectory "mcp.json"
    if ($sourceMcp -ne $destinationMcp) {
        Copy-Item -LiteralPath $sourceMcp -Destination $destinationMcp -Force -ErrorAction Stop
    }
    Write-Host "MCP configuration: $sourceMcp"

    $sbxArgs = @("run", "--name", $sandboxName)
    if (-not $sandboxExists) {
        foreach ($kit in $kitDirectories) {
            $sbxArgs += @("--kit", $kit)
        }
    }
    if ($nativeClaude) {
        if ([string]::IsNullOrWhiteSpace($env:ANTHROPIC_API_KEY)) {
            throw "Configure ANTHROPIC_API_KEY when using -Model native."
        }

        $sbxArgs += @(
            "-e", "ANTHROPIC_API_KEY=$env:ANTHROPIC_API_KEY"
        )
    } else {
        $sbxArgs += @(
            "-e", "ANTHROPIC_BASE_URL=$baseUrl"
            "-e", "ANTHROPIC_AUTH_TOKEN=$env:API_TOKEN"
        )
    }

    $sbxArgs += @(
        "-e", "API_TOKEN=$env:API_TOKEN"
        "-e", "ENABLE_TOOL_SEARCH=true"
        "-e", "API_TIMEOUT_MS=3600000"
        "-e", "NODE_EXTRA_CA_CERTS=.sandbox/certs/ca.crt"
        "-e", "CLAUDE_CODE_MAX_CONTEXT_TOKENS=131072"
        "-e", "CLAUDE_CODE_MAX_OUTPUT_TOKENS=16384"
        "claude", ".", "--"
    )
    if ($DebugLog) {
        $sbxArgs += @("--debug-file", ".claude-debug.log")
    }
    if ($nativeClaude) {
        $sbxArgs += @("--mcp-config", ".sandbox/config/mcp.json")
    } else {
        $sbxArgs += @("--model", $Model, "--mcp-config", ".sandbox/config/mcp.json")
    }

    Push-Location $resolvedPath
    $previousRootSize = $env:DOCKER_SANDBOXES_ROOT_SIZE
    try {
        if (-not $sandboxExists) {
            $env:DOCKER_SANDBOXES_ROOT_SIZE = $DiskSize
        }
        & sbx @sbxArgs
        if ($LASTEXITCODE -ne 0) {
            throw "sbx exited with code $LASTEXITCODE"
        }
    } finally {
        if ($null -eq $previousRootSize) {
            Remove-Item Env:DOCKER_SANDBOXES_ROOT_SIZE -ErrorAction SilentlyContinue
        } else {
            $env:DOCKER_SANDBOXES_ROOT_SIZE = $previousRootSize
        }
        Pop-Location
    }
}

Invoke-Run
