#!/usr/bin/env bash
set -euo pipefail

# Resolve paths relative to this script, regardless of the caller's directory.
project_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd -- "$project_dir"
command -v openssl >/dev/null || { echo 'OpenSSL is required.' >&2; exit 1; }

read -r -p 'Server DNS name (e.g. ai.fritz.box): ' server_dns
server_dns="${server_dns,,}"
if [[ ${#server_dns} -gt 253 ]]; then
    echo 'Invalid DNS name.' >&2; exit 1
fi
IFS='.' read -r -a labels <<< "$server_dns"
if [[ -z "$server_dns" || "$server_dns" == .* || "$server_dns" == *. ]]; then
    echo 'Invalid DNS name.' >&2; exit 1
fi
for label in "${labels[@]}"; do
    if [[ ${#label} -gt 63 || ! "$label" =~ ^[a-z0-9]([a-z0-9-]*[a-z0-9])?$ ]]; then
        echo 'Invalid DNS name. Use letters, digits, dots and interior hyphens.' >&2
        exit 1
    fi
done

mkdir -p tls
if [[ -e tls/myai.key || -e tls/myai.crt ]]; then
    read -r -p 'Replace existing myai.key and myai.crt? [y/N]: ' answer
    [[ "$answer" == [yY] || "$answer" == [yY][eE][sS] ]] || exit 0
fi

umask 077
work_dir="$(mktemp -d "$project_dir/.configure.XXXXXX")"
trap 'rm -rf -- "$work_dir"' EXIT

openssl req -x509 -newkey rsa:3072 -sha256 -nodes \
    -keyout "$work_dir/myai.key" \
    -out "$work_dir/myai.crt" \
    -days 365 \
    -subj "/CN=$server_dns" \
    -addext "subjectAltName=DNS:$server_dns"

chmod 600 "$work_dir/myai.key"
chmod 644 "$work_dir/myai.crt"
mv -- "$work_dir/myai.key" tls/myai.key
mv -- "$work_dir/myai.crt" tls/myai.crt
printf '\nConfigured %s\nCertificate: tls/myai.crt\nPrivate key: tls/myai.key\nRestart myai to use them: docker compose up -d --force-recreate myai\n' "$server_dns"
