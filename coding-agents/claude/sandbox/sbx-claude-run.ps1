# sbx-claude-run.ps1 - starts Claude Code in the sandbox of a project directory, creating the sandbox if needed.
# Windows PowerShell version of sbx-claude-run; keep both in sync. Usually run as `sbx-claude.ps1 run`.
#
# Options (defaults in brackets):
#   -HostName, -H NAME              Host section of the config file, or native for the
#                                   Anthropic cloud without one [its DefaultHost]
#   -MyaiBaseUrl, -u URL            myai server (router or Ollama), or native for the
#                                   Anthropic cloud [BaseUrl, $env:MYAI_BASE_URL or native]
#   -Model, -m NAME                 model; router or an Ollama model on a myai server
#                                   [Model, router on a myai server, Claude's default when native]
#   -WorkingDirectory, -wd DIR      project directory [current directory]
#   -DiskSize, -ds SIZE             root filesystem size of a new sandbox [DiskSize or 100g]
#   -ServerCertPath, -cert FILE     [ServerCertPath, $env:MYAI_SERVER_CERT_PATH or ~/.myai/server.pem]
#   -McpConfigPath, -mcp FILE       [$env:MYAI_MCP_CONFIG_PATH or ~/.myai/claude/mcp.json]
#   -ConfigPath, -c, -config FILE   host config file; relative to ~/.myai unless it starts with
#                                   ./ or ../ [$env:MYAI_HOST_CONFIG_PATH or host.conf]
#   -DebugLog                       write a Claude debug log to .claude-debug.log
#
# The host config file is optional, shared by all coding agents (sbx-claude, sbx-opencode)
# and works like ~/.ssh/config: an optional DefaultHost before the first Host, then one
# Host section per server. Keys are case-insensitive,
# lines starting with # are comments, ${NAME} in a value is replaced by the environment
# variable NAME, which must be set. The token goes to the sandbox as API_TOKEN and
# ANTHROPIC_AUTH_TOKEN [ApiToken or $env:API_TOKEN].
#
#   DefaultHost ai
#
#   Host ai
#     BaseUrl https://ai.fritz.box/router
#     Model router
#     ApiToken ${AI_TOKEN}
#     DiskSize 100g
#     ServerCertPath ~/.myai/server.pem
#
# The host native needs no section and no config file; its BaseUrl defaults to native,
# and an optional Host native section may set its other keys. Only the default MCP file
# may be missing; Claude then starts without MCP servers.
#
# The user's ~/.claude/CLAUDE.md and ~/.claude/agents ($env:CLAUDE_CONFIG_DIR if set), if any,
# are copied to .sandbox/config/claude: CLAUDE.md is appended to Claude's system prompt,
# and the agents are loaded as the plugin user, so they are named user:NAME.
#
# The sandbox is named claude-<lowercased directory name>-<first 8 hex digits of
# the SHA-256 of the lowercased path>; sbx-claude-login.ps1 finds it by that name.
[CmdletBinding(PositionalBinding = $false)]
param(
    [Alias('H')]
    [ValidateNotNullOrEmpty()]
    [string]$HostName,

    [Alias('u')]
    [ValidateNotNullOrEmpty()]
    [string]$MyaiBaseUrl,

    [Alias('m')]
    [ValidateNotNullOrEmpty()]
    [string]$Model,

    [Alias('wd')]
    [ValidateNotNullOrEmpty()]
    [string]$WorkingDirectory = (Get-Location).Path,

    [Alias('ds')]
    [ValidateNotNullOrEmpty()]
    [string]$DiskSize,

    [Alias('cert')]
    [string]$ServerCertPath,

    [Alias('mcp')]
    [string]$McpConfigPath,

    [Alias('c', 'config')]
    [ValidateNotNullOrEmpty()]
    [string]$ConfigPath = $env:MYAI_HOST_CONFIG_PATH,

    [switch]$DebugLog
)

# Add new options to param() and to the header; aliases and defaults stay with each option.

# Expands ~ at the start of a path to the user home.
function Expand-HomePath([string]$Path) {
    if ($Path -eq '~') {
        return $HOME
    }
    if ($Path.StartsWith('~/') -or $Path.StartsWith('~\')) {
        return Join-Path $HOME $Path.Substring(2)
    }
    return $Path
}

# The config file path: absolute, ~, ./ and ../ paths as they are, others relative to ~/.myai.
function Resolve-ConfigFilePath([string]$Path) {
    if ([System.IO.Path]::IsPathRooted($Path) -or $Path -match '^\.\.?[\\/]') {
        return $Path
    }
    if ($Path -eq '~' -or $Path -match '^~[\\/]') {
        return Expand-HomePath $Path
    }
    return Join-Path $HOME ".myai/$Path"
}

# Reads the Host section $Name of the config file (the DefaultHost when $Name is empty)
# into a hashtable with lowercased keys; key host holds the host.
function Read-HostConfig([string]$Path, [string]$Name) {
    $config = @{}
    $section = $null
    $found = $false
    $n = 0
    foreach ($line in Get-Content -LiteralPath $Path -ErrorAction Stop) {
        $n++
        if ($line -match '^\s*(#.*)?$') {
            continue
        }
        if ($line -notmatch '^\s*([A-Za-z]+)\s+(.*\S)\s*$') {
            throw "${Path}:${n}: expected 'Key value'"
        }
        $key = $Matches[1].ToLowerInvariant()
        $keyName = $Matches[1]
        $value = $Matches[2]
        # Replace each ${NAME} with the environment variable NAME.
        $variablePattern = '\$\{([A-Za-z_][A-Za-z0-9_]*)\}'
        foreach ($match in [regex]::Matches($value, $variablePattern)) {
            $variableName = $match.Groups[1].Value
            if ($null -eq [Environment]::GetEnvironmentVariable($variableName)) {
                throw "${Path}:${n}: environment variable $variableName is not set"
            }
        }
        $value = [regex]::Replace($value, $variablePattern, {
            param($match)
            [Environment]::GetEnvironmentVariable($match.Groups[1].Value)
        })
        if ($key -eq 'defaulthost') {
            if ($null -ne $section) {
                throw "${Path}:${n}: DefaultHost must come before the first Host"
            }
            if (-not $Name) {
                $Name = $value
            }
        } elseif ($key -eq 'host') {
            $section = $value
            if ($section -eq $Name) {
                $found = $true
            }
        } elseif ($key -in 'baseurl', 'model', 'apitoken', 'disksize', 'servercertpath') {
            if ($null -eq $section) {
                throw "${Path}:${n}: $keyName must be inside a Host section"
            }
            if ($section -eq $Name) {
                $config[$key] = $value
            }
        } else {
            throw "${Path}:${n}: unknown key $keyName"
        }
    }
    if ($Name -and -not $found -and $Name -ne 'native') {
        throw "Host '$Name' not found in $Path"
    }
    $config['host'] = $Name
    return $config
}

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

# The first value that is not empty, else $null.
function Select-Value {
    foreach ($value in $args) {
        if (-not [string]::IsNullOrWhiteSpace($value)) {
            return $value
        }
    }
    return $null
}

function Invoke-Run {
    # Command-line options override the host's config, which overrides environment variables.
    # Only the default config file may be missing, as long as no host but native is asked for.
    $configFile = Resolve-ConfigFilePath (Select-Value $ConfigPath "host.conf")
    $hostConfig = @{}
    if (Test-Path -LiteralPath $configFile -PathType Leaf) {
        $hostConfig = Read-HostConfig $configFile $HostName
    } elseif ($ConfigPath -or ($HostName -and $HostName -ne 'native')) {
        throw "Config file not found: $configFile"
    }
    $HostName = Select-Value $hostConfig['host'] $HostName
    $defaultBaseUrl = if ($HostName -eq 'native') { 'native' } else { Select-Value $env:MYAI_BASE_URL 'native' }
    $MyaiBaseUrl = Select-Value $MyaiBaseUrl $hostConfig['baseurl'] $defaultBaseUrl
    $Model = Select-Value $Model $hostConfig['model']
    $DiskSize = Select-Value $DiskSize $hostConfig['disksize'] "100g"
    $ServerCertPath = Select-Value $ServerCertPath $hostConfig['servercertpath'] $env:MYAI_SERVER_CERT_PATH
    $McpConfigPath = Select-Value $McpConfigPath $env:MYAI_MCP_CONFIG_PATH
    $apiToken = Select-Value $hostConfig['apitoken'] $env:API_TOKEN

    $nativeClaude = [string]::IsNullOrWhiteSpace($MyaiBaseUrl) -or $MyaiBaseUrl -eq "native"
    $claudeModel = $Model
    if (-not $nativeClaude -and [string]::IsNullOrEmpty($claudeModel)) {
        $claudeModel = "router"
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
    Write-Host "Host:              $(Select-Value $HostName 'none') ($configFile)"
    Write-Host "Base URL:          $MyaiBaseUrl"
    Write-Host "Model:             $(if ($claudeModel) { $claudeModel } else { 'default' })"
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
        $sourceCert = Expand-HomePath ([Environment]::ExpandEnvironmentVariables($ServerCertPath))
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

    # Copy the central MCP configuration, if any, into the mounted workspace.
    if ([string]::IsNullOrWhiteSpace($McpConfigPath)) {
        $sourceMcp = Join-Path $HOME ".myai/claude/mcp.json"
        if (-not (Test-Path -LiteralPath $sourceMcp -PathType Leaf)) {
            $sourceMcp = $null
        }
    } else {
        $sourceMcp = Expand-HomePath ([Environment]::ExpandEnvironmentVariables($McpConfigPath))
        if (-not (Test-Path -LiteralPath $sourceMcp -PathType Leaf)) {
            throw "MCP configuration not found: $sourceMcp. Set -McpConfigPath or MYAI_MCP_CONFIG_PATH, or create ~/.myai/claude/mcp.json."
        }
    }
    if ($sourceMcp) {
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
    }
    Write-Host "MCP configuration: $(Select-Value $sourceMcp 'none')"

    # Copy the user's CLAUDE.md and agents, if any, into the mounted workspace: CLAUDE.md is
    # appended to the system prompt, the agents are loaded as the plugin user (user:NAME).
    $userClaude = Select-Value $env:CLAUDE_CONFIG_DIR (Join-Path $HOME ".claude")
    $claudeDirectory = Join-Path $resolvedPath ".sandbox/config/claude"
    if (Test-Path -LiteralPath $claudeDirectory) {
        Remove-Item -LiteralPath $claudeDirectory -Recurse -Force -ErrorAction Stop
    }
    $userClaudeMd = Join-Path $userClaude "CLAUDE.md"
    $hasUserClaudeMd = Test-Path -LiteralPath $userClaudeMd -PathType Leaf
    if ($hasUserClaudeMd) {
        New-Item -ItemType Directory -Path $claudeDirectory -Force | Out-Null
        Copy-Item -LiteralPath $userClaudeMd -Destination (Join-Path $claudeDirectory "CLAUDE.md") -Force -ErrorAction Stop
        # CLAUDE.md links to the other Markdown files next to it: copy them too.
        Get-ChildItem -LiteralPath $userClaude -Filter *.md -File | Copy-Item -Destination $claudeDirectory -Force -ErrorAction Stop
    }
    $userAgents = Join-Path $userClaude "agents"
    $hasUserAgents = Test-Path -LiteralPath $userAgents -PathType Container
    if ($hasUserAgents) {
        $pluginDirectory = Join-Path $claudeDirectory "plugin"
        $manifestDirectory = Join-Path $pluginDirectory ".claude-plugin"
        New-Item -ItemType Directory -Path $manifestDirectory -Force | Out-Null
        Set-Content -LiteralPath (Join-Path $manifestDirectory "plugin.json") -Value '{"name":"user"}' -Encoding ascii
        Copy-Item -LiteralPath $userAgents -Destination (Join-Path $pluginDirectory "agents") -Recurse -Force -ErrorAction Stop
    }
    $userRules = Join-Path $userClaude "rules"
    $hasUserRules = Test-Path -LiteralPath $userRules -PathType Container
    if ($hasUserRules) {
        # Claude loads .claude/rules of a directory added with --add-dir (see the env below).
        $rulesHome = Join-Path $claudeDirectory "rules-home/.claude"
        New-Item -ItemType Directory -Path $rulesHome -Force | Out-Null
        Copy-Item -LiteralPath $userRules -Destination (Join-Path $rulesHome "rules") -Recurse -Force -ErrorAction Stop
        # The rules link to Markdown files next to ~/.claude/rules (../NAME.md).
        Get-ChildItem -LiteralPath $userClaude -Filter *.md -File | Copy-Item -Destination $rulesHome -Force -ErrorAction Stop
    }
    Write-Host "User CLAUDE.md:    $(if ($hasUserClaudeMd) { $userClaudeMd } else { 'none' })"
    Write-Host "User agents:       $(if ($hasUserAgents) { $userAgents } else { 'none' })"
    Write-Host "User rules:        $(if ($hasUserRules) { $userRules } else { 'none' })"

    $sbxArgs = @("run", "--name", $sandboxName)
    if (-not $sandboxExists) {
        foreach ($kit in $kitDirectories) {
            $sbxArgs += @("--kit", $kit)
        }
    }
    # Natively, Claude uses ANTHROPIC_API_KEY if set, else the login of `sbx-claude.ps1 login`.
    if ($nativeClaude) {
        if (-not [string]::IsNullOrWhiteSpace($env:ANTHROPIC_API_KEY)) {
            $sbxArgs += @("-e", "ANTHROPIC_API_KEY=$env:ANTHROPIC_API_KEY")
        }
    } else {
        $sbxArgs += @(
            "-e", "ANTHROPIC_BASE_URL=$MyaiBaseUrl"
            "-e", "ANTHROPIC_AUTH_TOKEN=$apiToken"
        )
    }
    if ($hasUserRules) {
        $sbxArgs += @("-e", "CLAUDE_CODE_ADDITIONAL_DIRECTORIES_CLAUDE_MD=1")
    }

    $sbxArgs += @(
        "-e", "API_TOKEN=$apiToken"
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
    if ($claudeModel) {
        $sbxArgs += @("--model", $claudeModel)
    }
    if ($sourceMcp) {
        $sbxArgs += @("--mcp-config", ".sandbox/config/mcp.json")
    }
    if ($hasUserClaudeMd) {
        # --append-system-prompt-file works only with -p, so pass the text itself.
        # Its relative links (./NAME.md) would point into the project, so make them point to the copies.
        $claudeMdText = (Get-Content -LiteralPath (Join-Path $claudeDirectory "CLAUDE.md") -Raw).Replace('](./', '](.sandbox/config/claude/')
        $sbxArgs += @("--append-system-prompt", $claudeMdText)
    }
    if ($hasUserAgents) {
        $sbxArgs += @("--plugin-dir", ".sandbox/config/claude/plugin")
    }
    if ($hasUserRules) {
        $sbxArgs += @("--add-dir", ".sandbox/config/claude/rules-home")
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
