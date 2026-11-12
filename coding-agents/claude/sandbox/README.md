# sbx-claude

Runs Claude Code in a Docker sandbox (`sbx`) per project directory. `sbx-claude run` starts it,
`sbx-claude login` logs Claude in. Every script exists for bash (no extension) and PowerShell
(`.ps1`); `sbx-claude run --help` lists all options.

## Config file

`sbx-claude run` reads its per-server settings from an optional config file, laid out like
`~/.ssh/config`:

```
# Used when no -H is given.
DefaultHost ai

Host ai
  BaseUrl https://ai.fritz.box/router
  Model router
  ApiToken ${AI_TOKEN}

Host ai-ollama
  BaseUrl https://ai.fritz.box/ollama
  Model qwen3-coder:30b
  ApiToken ${AI_TOKEN}
  DiskSize 200g
```

Then `sbx-claude run` uses `ai`, and `sbx-claude run -H native` uses the Anthropic cloud.

The host `native` is built in: it needs no `Host native` section and, given with `-H`, no config
file. Its `BaseUrl` defaults to `native`, whatever `MYAI_BASE_URL` says; an optional `Host native`
section may set its other keys, e.g. `DiskSize`.

### Location

| Given as                                    | File                         |
|---------------------------------------------|------------------------------|
| nothing                                     | `~/.myai/sbx-claude.conf`    |
| `-c other.conf`                             | `~/.myai/other.conf`         |
| `-c ./my.conf`, `-c ../my.conf`             | relative to the current directory |
| `-c ~/my.conf`                              | relative to the home directory |
| `-c /etc/my.conf`, `-c C:\my.conf`          | that file                    |

`MYAI_SBX_CONFIG_PATH` sets the file when there is no `-c`, resolved the same way. Only the default
file may be missing, and only when no `-H` is given; then everything comes from options,
environment variables and defaults.

### Syntax

- One `Key value` per line. The value is the rest of the line, trimmed; no quoting.
- Keys are case-insensitive, and so are host names.
- Lines starting with `#` and blank lines are ignored. There are no comments after a value.
- `${NAME}` anywhere in a value, including `Host` and `DefaultHost`, is replaced by the environment
  variable `NAME`, e.g. `ApiToken ${AI_TOKEN}` or `BaseUrl https://${AI_SERVER}/router`. The variable
  must be set (it may be empty), else the script stops. `$NAME` without braces is kept as it is, and
  there is no escape for a literal `${`.
- `DefaultHost NAME` is optional and must come before the first `Host`. `DefaultHost native` makes the
  Anthropic cloud the default.
- `Host NAME` starts a section; the keys below it belong to that host until the next `Host`.
- An unknown key, a key outside a `Host` section or a missing host stops the script with the
  file and line number.

### Host keys

All are optional.

| Key              | Meaning                                                              | Option            | Environment variable    | Default                 |
|------------------|----------------------------------------------------------------------|-------------------|-------------------------|-------------------------|
| `BaseUrl`        | myai server (router or Ollama), or `native` for the Anthropic cloud  | `-u`              | `MYAI_BASE_URL`         | `native`                |
| `Model`          | model; `router` or an Ollama model on a myai server                  | `-m`              |                         | `router` on a myai server, Claude's default when native |
| `ApiToken`       | token for the server, passed as `API_TOKEN` and `ANTHROPIC_AUTH_TOKEN` |                 | `API_TOKEN`             |                         |
| `DiskSize`       | root filesystem size of a new sandbox                                | `-ds`             |                         | `100g`                  |
| `ServerCertPath` | CA certificate of the server                                         | `--cert`          | `MYAI_SERVER_CERT_PATH` | `~/.myai/server.pem`    |
| `McpConfigPath`  | MCP configuration copied into the sandbox                            | `--mcp`           | `MYAI_MCP_CONFIG_PATH`  | `~/.myai/mcp.json`      |

A command-line option wins over the host's key, which wins over the environment variable, which
wins over the default. The PowerShell option names are in the header of `sbx-claude-run.ps1`.

A token written into the file is stored in plain text, so keep the file private
(`chmod 600 ~/.myai/sbx-claude.conf`), or use `${NAME}` to take it from the environment.

The sandbox's firewall must allow the server's host: `sbx policy allow network <host>`.

## User CLAUDE.md and agents

The sandbox has its own `~/.claude`, so `sbx-claude run` copies the host's `~/.claude/CLAUDE.md`
and `~/.claude/agents/` (under `CLAUDE_CONFIG_DIR` if set), if any, to `.sandbox/config/claude/` on
every start. `CLAUDE.md` is appended to Claude's system prompt (`--append-system-prompt`, with the file's text; the `-file` variant works only with `-p`), and
the agents are loaded as the local plugin `user` (`--plugin-dir`), so an agent `reviewer` is named
`user:reviewer`. The host's `~/.claude/rules/` is copied too and loaded through `--add-dir` (with
`CLAUDE_CODE_ADDITIONAL_DIRECTORIES_CLAUDE_MD=1`). `sbx-opencode run` does the same with
`~/.config/opencode/AGENTS.md`, `agents/` (or `agent/`) and `rules/` (added to `instructions`), copied to `.sandbox/config/opencode/` and passed as `OPENCODE_CONFIG_DIR`.
