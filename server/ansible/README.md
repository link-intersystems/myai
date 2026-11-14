# Server setup with Ansible

Turns a plain Ubuntu server into a running myai stack:

1. `common`: installs a few base tools (`git`, `curl`, `htop`, `jq`) and the GPU name
   databases the dashboard reads (`libdrm-common`, `pci.ids`).
2. `docker`: installs Docker Engine with the Compose and Buildx plugins from the Ubuntu
   archive, enables it at boot, and adds your user to the `docker` group.
3. `myai`: checks this repository out to `/ai/myai`, creates the data directories and
   the external Docker volumes, builds and starts `server/compose.yaml`,
   and installs a systemd unit `myai.service` that starts the stack at every boot. It
   also links `server/myai` into `~/bin` of the checkout owner (it drives the
   `compose.yaml` of the current directory or its nearest parent) and enables its tab
   completion in `~/.bashrc`, which also puts `~/bin` on the PATH. It links
   `coding-agents/claude/sandbox/sbx-claude` there too: run in a project directory,
   `sbx-claude run` starts Claude Code in that directory's sandbox and `sbx-claude login`
   runs `claude auth login` in it. `coding-agents/opencode/sandbox/sbx-opencode` is
   linked the same way for OpenCode.

## Run it

On a machine with Ansible installed (`sudo apt install ansible-core`), from this
directory:

```bash
cp inventory.example.yml inventory.yml     # then set the server's address and user
ansible-playbook site.yml -K               # -K asks for the sudo password
```

To run it on the server itself, set `ansible_connection: local` in `inventory.yml`.

The first run takes long: it builds the images. The LLM services (Ollama, Strata) are then
added and started in the myai app at `https://<host>/myai/services` (see `server/README.md`);
follow the app with `docker compose logs -f myai` in `/ai/myai/server`.

Running the playbook again is safe. It updates the checkout and only rebuilds and
restarts what changed.

## Settings

Override these in `group_vars/all.yml` or with `-e name=value`:

| Variable | Default | Purpose |
|---|---|---|
| `myai_repo_version` | `main` | branch, tag or commit to deploy |
| `myai_repo_url` | this repository on GitHub | where to clone from |
| `myai_dir` | `/ai/myai` | checkout location |
| `myai_compose_file` | `compose.yaml` | stack started at boot |
| `myai_repo_force` | `false` | discard local changes in the checkout when updating |
| `myai_force_up` | `false` | rebuild and restart the stack even if nothing changed |
| `common_extra_packages` | `[]` | more apt packages to install |
| `docker_users` | the user running the playbook | users allowed to use docker without sudo |

## Things to know

- **Configuration comes from the repository.** `server/.env` and the TLS certificate in
  `server/nginx/ssl/` are checked in, so the server gets exactly those. To change them,
  commit the change, or edit them on the server and accept that the next playbook run
  stops at "Check out the repository" until you set `myai_repo_force=true` (which
  discards the edit).
- **GPU groups.** The playbook looks up the server's `render` and `video` group IDs and
  passes them to Compose, overriding `RENDER_GID` / `VIDEO_GID` from `.env`. The AMD
  kernel driver itself is not installed by this playbook; `/dev/kfd` and `/dev/dri`
  must exist.
- **Docker group.** Membership takes effect at the next login.
- **Firewall.** Nothing is configured. nginx publishes ports 80 and 443.

## Extending

Add a role under `roles/` and list it in `site.yml`; give it a `defaults/main.yml` for
its settings. For one more package, `common_extra_packages` is enough.

## Managing the stack afterwards

```bash
sudo systemctl status myai      # is the stack started
sudo systemctl stop myai        # stop all containers
sudo systemctl start myai       # start them again
```
