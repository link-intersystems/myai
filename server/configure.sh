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

mkdir -p nginx/ssl
if [[ -e nginx/ssl/myai.key || -e nginx/ssl/myai.crt ]]; then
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

# Replace the setting, remove duplicate active entries, or append if absent.
if [[ -f .env ]]; then
    awk -v dns="$server_dns" '
        /^[[:space:]]*(export[[:space:]]+)?NGINX_SERVER_NAME[[:space:]]*=/ {
            if (!found++) print "NGINX_SERVER_NAME=" dns
            next
        }
        { print }
        END { if (!found) print "NGINX_SERVER_NAME=" dns }
    ' .env > "$work_dir/env"
    chmod --reference=.env "$work_dir/env"
else
    printf 'NGINX_SERVER_NAME=%s\n' "$server_dns" > "$work_dir/env"
fi

chmod 600 "$work_dir/myai.key"
chmod 644 "$work_dir/myai.crt"
mv -- "$work_dir/myai.key" nginx/ssl/myai.key
mv -- "$work_dir/myai.crt" nginx/ssl/myai.crt
mv -- "$work_dir/env" .env
printf '\nConfigured %s\nCertificate: nginx/ssl/myai.crt\nPrivate key: nginx/ssl/myai.key\nUpdated: .env\n' "$server_dns"
