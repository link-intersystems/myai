# sbx-opencode-run.ps1 - starts OpenCode in the sandbox of a project directory, creating the sandbox if needed.
# Windows PowerShell version of sbx-opencode-run; keep both in sync. Usually run as `sbx-opencode.ps1 run`.
#
# Options (defaults in brackets):
#   -HostName, -H NAME              Host section of the config file, or native for
#                                   OpenCode's own providers without one [its DefaultHost]
#   -MyaiBaseUrl, -u URL            myai server (router or Ollama), or native for
#                                   OpenCode's own providers [BaseUrl, $env:MYAI_BASE_URL or native]
#   -Model, -m NAME                 model; router or an Ollama model on a myai server, or
#                                   provider/model when native (anthropic/NAME without provider)
#                                   [Model, router on a myai server, OpenCode's default when native]
#   -WorkingDirectory, -wd DIR      project directory [current directory]
#   -DiskSize, -ds SIZE             root filesystem size of a new sandbox [DiskSize or 100g]
#   -ServerCertPath, -cert FILE     [ServerCertPath, $env:MYAI_SERVER_CERT_PATH or ~/.myai/server.pem]
#   -McpConfigPath, -mcp FILE       OpenCode config with an mcp object
#                                   [$env:MYAI_OPENCODE_MCP_CONFIG_PATH or ~/.myai/opencode/mcp.json]
#   -ConfigPath, -c, -config FILE   host config file; relative to ~/.myai unless it starts with
#                                   ./ or ../ [$env:MYAI_HOST_CONFIG_PATH or host.conf]
#   -DebugLog                       log at DEBUG level to OpenCode's log directory in the
#                                   sandbox (~/.local/share/opencode/log)
#
# The host config file is optional, shared by all coding agents (sbx-claude, sbx-opencode)
# and works like ~/.ssh/config: an optional DefaultHost before the first Host, then one
# Host section per server. Keys are case-insensitive,
# lines starting with # are comments, ${NAME} in a value is replaced by the environment
# variable NAME, which must be set. The token goes to the sandbox as API_TOKEN, which
# the provider myai uses as its API key [ApiToken or $env:API_TOKEN].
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
# and an optional Host native section may set its other keys. On a myai server OpenCode
# gets the OpenAI-compatible provider myai (BaseUrl/v1) with the model as its only model.
# The MCP file is in OpenCode's format ({"mcp": {...}}), not Claude's mcpServers. Only
# the default MCP file may be missing; OpenCode then starts without MCP servers.
#
# The user's AGENTS.md, agents (agents/ or agent/) and rules/ in ~/.config/opencode
# ($env:XDG_CONFIG_HOME/opencode if set), if any, are copied to .sandbox/config/opencode,
# which OpenCode reads as OPENCODE_CONFIG_DIR; the rules are added to its instructions.
#
# The sandbox is named opencode-<lowercased directory name>-<first 8 hex digits of
# the SHA-256 of the lowercased path>; sbx-opencode-login.ps1 finds it by that name.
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

# The sandbox name for the resolved project path, as sbx-opencode-login.ps1 computes it.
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
    return "opencode-$safeDir-$hash"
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
    $McpConfigPath = Select-Value $McpConfigPath $env:MYAI_OPENCODE_MCP_CONFIG_PATH
    $apiToken = Select-Value $hostConfig['apitoken'] $env:API_TOKEN

    $native = [string]::IsNullOrWhiteSpace($MyaiBaseUrl) -or $MyaiBaseUrl -eq "native"
    $opencodeModel = $Model
    if (-not $native -and [string]::IsNullOrEmpty($opencodeModel)) {
        $opencodeModel = "router"
    }
    # A shared Model such as claude-sonnet-5-5 is an Anthropic model for OpenCode.
    if ($native -and $opencodeModel -and $opencodeModel -notmatch '/') {
        $opencodeModel = "anthropic/$opencodeModel"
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
    Write-Host "OpenCode Sandbox"
    Write-Host "================"
    Write-Host "Working directory: $resolvedPath"
    Write-Host "Sandbox:           $sandboxName"
    Write-Host "Host:              $(Select-Value $HostName 'none') ($configFile)"
    Write-Host "Base URL:          $MyaiBaseUrl"
    Write-Host "Model:             $(if ($opencodeModel) { $opencodeModel } else { 'default' })"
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

    # Write the central MCP configuration, if any, plus the provider myai on a myai server,
    # into the mounted workspace as OpenCode's config file.
    if ([string]::IsNullOrWhiteSpace($McpConfigPath)) {
        $sourceMcp = Join-Path $HOME ".myai/opencode/mcp.json"
        if (-not (Test-Path -LiteralPath $sourceMcp -PathType Leaf)) {
            $sourceMcp = $null
        }
    } else {
        $sourceMcp = Expand-HomePath ([Environment]::ExpandEnvironmentVariables($McpConfigPath))
        if (-not (Test-Path -LiteralPath $sourceMcp -PathType Leaf)) {
            throw "MCP configuration not found: $sourceMcp. Set -McpConfigPath or MYAI_OPENCODE_MCP_CONFIG_PATH, or create ~/.myai/opencode/mcp.json."
        }
    }
    $opencodeConfig = [pscustomobject]@{ '$schema' = 'https://opencode.ai/config.json' }
    if ($sourceMcp) {
        $sourceMcp = (Resolve-Path -LiteralPath $sourceMcp -ErrorAction Stop).ProviderPath
        try {
            $opencodeConfig = Get-Content -LiteralPath $sourceMcp -Raw -ErrorAction Stop |
                    ConvertFrom-Json -ErrorAction Stop
            if ($null -eq $opencodeConfig -or
                    $null -eq $opencodeConfig.PSObject.Properties['mcp']) {
                throw "The configuration must contain a mcp object."
            }
        } catch {
            throw "Invalid MCP configuration '$sourceMcp': $($_.Exception.Message)"
        }
    }
    if (-not $native) {
        $provider = [ordered]@{
            myai = [ordered]@{
                npm = '@ai-sdk/openai-compatible'
                name = 'myai'
                options = [ordered]@{
                    baseURL = "$($MyaiBaseUrl.TrimEnd('/'))/v1"
                    apiKey = '{env:API_TOKEN}'
                }
                models = @{
                    $opencodeModel = [ordered]@{
                        name = $opencodeModel
                        limit = [ordered]@{ context = 131072; output = 16384 }
                    }
                }
            }
        }
        $opencodeConfig | Add-Member -NotePropertyName provider -NotePropertyValue $provider -Force
        $opencodeModel = "myai/$opencodeModel"
    }
    # Copy the user's AGENTS.md, agents and rules, if any, into the mounted workspace as OpenCode's
    # OPENCODE_CONFIG_DIR.
    $userOpencode = Join-Path (Select-Value $env:XDG_CONFIG_HOME (Join-Path $HOME ".config")) "opencode"
    $opencodeDirectory = Join-Path $resolvedPath ".sandbox/config/opencode"
    if (Test-Path -LiteralPath $opencodeDirectory) {
        Remove-Item -LiteralPath $opencodeDirectory -Recurse -Force -ErrorAction Stop
    }
    $userFiles = @()
    # AGENTS.md and the rules link to the other Markdown files next to them, so copy those too.
    foreach ($markdown in Get-ChildItem -LiteralPath $userOpencode -Filter *.md -File -ErrorAction SilentlyContinue) {
        New-Item -ItemType Directory -Path $opencodeDirectory -Force | Out-Null
        Copy-Item -LiteralPath $markdown.FullName -Destination $opencodeDirectory -Force -ErrorAction Stop
    }
    foreach ($entry in 'AGENTS.md', 'agents', 'agent', 'rules') {
        $source = Join-Path $userOpencode $entry
        if (-not (Test-Path -LiteralPath $source)) {
            continue
        }
        New-Item -ItemType Directory -Path $opencodeDirectory -Force | Out-Null
        Copy-Item -LiteralPath $source -Destination (Join-Path $opencodeDirectory $entry) -Recurse -Force -ErrorAction Stop
        $userFiles += $source
    }
    Write-Host "User files:        $(if ($userFiles) { $userFiles -join ' ' } else { 'none' })"

    if (Test-Path -LiteralPath (Join-Path $opencodeDirectory "rules") -PathType Container) {
        $opencodeConfig | Add-Member -NotePropertyName instructions -NotePropertyValue @(".sandbox/config/opencode/rules/**/*.md") -Force
    }

    $configDirectory = Join-Path $resolvedPath ".sandbox/config"
    New-Item -ItemType Directory -Path $configDirectory -Force | Out-Null
    # UTF-8 without BOM, which Windows PowerShell's Set-Content -Encoding UTF8 would write.
    [System.IO.File]::WriteAllText((Join-Path $configDirectory "opencode.json"),
            ($opencodeConfig | ConvertTo-Json -Depth 100))
    Write-Host "MCP configuration: $(Select-Value $sourceMcp 'none')"

    $sbxArgs = @("run", "--name", $sandboxName)
    if (-not $sandboxExists) {
        foreach ($kit in $kitDirectories) {
            $sbxArgs += @("--kit", $kit)
        }
    }
    # Natively, OpenCode uses ANTHROPIC_API_KEY or OPENAI_API_KEY if set, else the login
    # of `sbx-opencode.ps1 login`. On a myai server the provider myai reads its API key from API_TOKEN.
    if ($native) {
        foreach ($name in 'ANTHROPIC_API_KEY', 'OPENAI_API_KEY') {
            $value = [Environment]::GetEnvironmentVariable($name)
            if (-not [string]::IsNullOrWhiteSpace($value)) {
                $sbxArgs += @("-e", "$name=$value")
            }
        }
    }
    if ($userFiles) {
        $sbxArgs += @("-e", "OPENCODE_CONFIG_DIR=.sandbox/config/opencode")
    }

    $sbxArgs += @(
        "-e", "API_TOKEN=$apiToken"
        "-e", "NODE_EXTRA_CA_CERTS=.sandbox/certs/ca.crt"
        "-e", "OPENCODE_CONFIG=.sandbox/config/opencode.json"
        "opencode", ".", "--"
    )
    if ($DebugLog) {
        $sbxArgs += @("--log-level", "DEBUG")
    }
    if ($opencodeModel) {
        $sbxArgs += @("--model", $opencodeModel)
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
