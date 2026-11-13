#!/usr/bin/env bash
# Run on the Linux Docker host: ./update-ollama-render-env.sh .env compose.yaml
set -euo pipefail
export LC_ALL=C

vulkan_gpu_types() {
    vulkaninfo 2>/dev/null | awk '
        function emit() {
            if (has_render == "true" && minor ~ /^[0-9]+$/ && type != "")
                print "renderD" minor, type
        }
        /^[[:space:]]*GPU[0-9]+:[[:space:]]*$/ {
            emit()
            in_gpu = 1
            has_render = minor = type = ""
        }
        in_gpu && $1 == "deviceType" { type = $3 }
        in_gpu && $1 == "hasRender" { has_render = $3 }
        in_gpu && $1 == "renderMinor" { minor = $3 }
        END { emit() }
    '
}

detect_render_nodes() {
    local pci_root=$1 dri_root=$2 include_integrated=$3
    local card bdf node type vendor device gpu_types=
    local -a nodes
    local -A types_by_node=()
    if (( ! include_integrated )) && command -v vulkaninfo >/dev/null; then
        if gpu_types=$(vulkan_gpu_types); then
            while read -r node type; do
                [[ -n $node ]] || continue
                # A render node can appear under more than one Vulkan driver.
                [[ ${types_by_node[$node]:-} == PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU ]] && continue
                types_by_node[$node]=$type
            done <<< "$gpu_types"
        fi
    fi
    shopt -s nullglob
    for card in "$pci_root"/*; do
        [[ -r $card/class && $(<"$card/class") == 0x03* ]] || continue
        bdf=${card##*/}
        nodes=("$card"/drm/renderD*)
        if ((${#nodes[@]} > 1)); then
            printf 'Multiple render nodes for %s\n' "$bdf" >&2
            return 1
        fi
        if ((${#nodes[@]} == 0)); then
            printf 'Skipping %s: no DRM render node\n' "$bdf" >&2
            continue
        fi
        node=${nodes[0]##*/}
        if (( ! include_integrated )); then
            vendor=$(<"$card/vendor")
            device=$(<"$card/device")
            case "$vendor:$device:${types_by_node[$node]:-}" in
                0x1002:0x13c0:*|0x1002:0x164e:*|*:PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU)
                    printf 'Skipping %s (%s): integrated GPU\n' "$bdf" "$node" >&2
                    continue
                    ;;
                0x1002:0x7551:*|*:PHYSICAL_DEVICE_TYPE_DISCRETE_GPU) ;;
                *)
                    printf 'Cannot classify %s (%s). Install vulkan-tools for device detection, or use --include-integrated to include all render devices.\n' "$bdf" "$node" >&2
                    return 1
                    ;;
            esac
        fi
        if [[ ! $node =~ ^renderD[0-9]+$ || ! -c $dri_root/$node ]]; then
            printf 'Missing or invalid device: %s/%s\n' "$dri_root" "$node" >&2
            return 1
        fi
        printf '%s %s\n' "$bdf" "$node"
    done
}

rewrite_env() {
    awk -v assignments="$1" '
        function closing_quote(value, quote,    i, c) {
            for (i = 1; i <= length(value); i++) {
                c = substr(value, i, 1)
                if (c == "\\") i++
                else if (c == quote) return 1
            }
            return 0
        }
        {
            if (quote != "") {
                if (!managed) print
                if (closing_quote($0, quote)) quote = ""
                next
            }
            if (match($0, /^[ \t]*(export[ \t]+)?[A-Za-z_][A-Za-z_0-9]*[ \t]*=[ \t]*/)) {
                managed = substr($0, 1, RLENGTH) ~ /^[ \t]*(export[ \t]+)?OLLAMA_RENDER_[A-Z]+[ \t]*=/
                value = substr($0, RLENGTH + 1)
                first = substr(value, 1, 1)
                if ((first == sprintf("%c", 39) || first == "\"") &&
                    !closing_quote(substr(value, 2), first)) quote = first
                if (managed) next
            }
            print
        }
        END {
            if (quote != "") {
                print "Unterminated quoted value in env file" > "/dev/stderr"
                exit 1
            }
            printf "%s", assignments
        }
    ' "$2"
}

rewrite_compose() {
    awk -v keys="$1" '
        function fail(message) {
            print message > "/dev/stderr"
            failed = 1
            exit 1
        }
        function render_devices(    i) {
            for (i = 1; i <= count; i++)
                printf "%*s- \"/dev/dri/${%s:?Set %s in .env}\"\n", property + 2, "", key[i], key[i]
        }
        function finish_service() {
            if (!device_block) {
                if (!property) fail("ollama-gpu has no block settings")
                printf "%*sdevices:\n", property, ""
                render_devices()
            }
            in_service = 0
        }
        BEGIN { count = split(keys, key, " ") }
        /^[ \t]*($|#)/ { print; next }
        {
            match($0, /^ */)
            indent = RLENGTH
            body = substr($0, indent + 1)
            sub(/\r$/, "", body)
            if (in_service && indent <= service_indent) finish_service()
            if (indent == 0) {
                in_services = body ~ /^services:[ \t]*(#.*)?$/
                service_indent = 0
            } else if (in_services && !service_indent) {
                service_indent = indent
            }
            if (in_services && indent == service_indent && indent > 0 && body ~ /^ollama-gpu[ \t]*:/) {
                if (found || body !~ /^ollama-gpu[ \t]*:[ \t]*(#.*)?$/)
                    fail("Expected one ollama-gpu block mapping")
                found = in_service = 1
                print
                next
            }
            if (in_service) {
                if (!property) property = indent
                if (indent <= property) in_devices = 0
                if (indent == property && body ~ /^devices[ \t]*:/) {
                    if (device_block || body !~ /^devices[ \t]*:[ \t]*(#.*|\[\][ \t]*(#.*)?)?$/)
                        fail("Expected a block list or empty devices list under ollama-gpu")
                    device_block = in_devices = 1
                    sub(/(^ *devices[ \t]*:[ \t]*)\[\]/, sprintf("%*sdevices:", property, ""), $0)
                    print
                    render_devices()
                    next
                }
                if (in_devices) {
                    if (body !~ /^-[ \t]+/) fail("Expected a list of device mappings under ollama-gpu")
                    value = body
                    sub(/^-[ \t]+/, "", value)
                    sub(/^["\047]/, "", value)
                    if (value ~ /^\/dev\/dri($|[:"\047 \t]|\/renderD[0-9]+($|[:"\047 \t])|\/\$\{OLLAMA_RENDER_[A-Z]+[}:])/) next
                }
            }
            print
        }
        END {
            if (failed) exit 1
            if (!found) fail("Missing services.ollama-gpu in Compose file")
            if (in_service) finish_service()
        }
    ' "$2"
}

usage() {
    printf 'Usage: %s [--include-integrated] ENV_FILE COMPOSE_FILE\n' "${0##*/}"
}

main() (
    local include_integrated=0
    case "${1:-}" in
        --include-integrated) include_integrated=1; shift ;;
        -h|--help) usage; exit 0 ;;
        --*) usage >&2; exit 2 ;;
    esac
    if (( $# != 2 )); then
        usage >&2
        exit 2
    fi

    local env_file compose_file detected bdf node suffix key index n
    local assignments= keys= env_input env_tmp= compose_tmp= env_backup=
    env_file=$(realpath -m -- "$1")
    compose_file=$(realpath -e -- "$2")
    if [[ $env_file == "$compose_file" || ! -f $compose_file ||
          ( -e $env_file && ! -f $env_file ) ]]; then
        printf 'Pass separate env and Compose file paths\n' >&2
        exit 1
    fi

    detected=$(detect_render_nodes /sys/bus/pci/devices /dev/dri "$include_integrated") || exit 1
    if [[ -z $detected ]]; then
        printf 'No PCI graphics devices with DRM render nodes found\n' >&2
        exit 1
    fi

    local alphabet=ABCDEFGHIJKLMNOPQRSTUVWXYZ
    index=0
    while read -r bdf node; do
        suffix=
        for ((n = ++index; n > 0; n = (n - 1) / 26)); do
            suffix=${alphabet:$(( (n - 1) % 26 )):1}$suffix
        done
        key=OLLAMA_RENDER_$suffix
        assignments+="$key=$node"$'\n'
        keys+=" $key"
    done <<< "$detected"

    trap 'rm -f -- "${env_tmp:-}" "${compose_tmp:-}" "${env_backup:-}"' EXIT
    env_tmp=$(mktemp -- "${env_file%/*}/.ollama-env.XXXXXXXX")
    compose_tmp=$(mktemp -- "${compose_file%/*}/.ollama-compose.XXXXXXXX")
    cp -p -- "$compose_file" "$compose_tmp"
    env_input=/dev/null
    if [[ -f $env_file ]]; then
        env_input=$env_file
        env_backup=$(mktemp -- "${env_file%/*}/.ollama-backup.XXXXXXXX")
        cp -p -- "$env_file" "$env_backup"
        cp -p -- "$env_file" "$env_tmp"
    fi

    rewrite_env "$assignments" "$env_input" > "$env_tmp" || exit 1
    rewrite_compose "${keys# }" "$compose_file" > "$compose_tmp" || exit 1

    local env_changed=0
    if ! cmp -s -- "$env_input" "$env_tmp" || [[ ! -f $env_file ]]; then
        mv -fT -- "$env_tmp" "$env_file"
        env_changed=1
    fi
    if ! cmp -s -- "$compose_file" "$compose_tmp" && ! mv -fT -- "$compose_tmp" "$compose_file"; then
        if (( env_changed )); then
            if [[ -n $env_backup ]]; then
                mv -fT -- "$env_backup" "$env_file"
            else
                rm -f -- "$env_file"
            fi
        fi
        exit 1
    fi

    paste <(printf '%s' "$assignments") <(printf '%s\n' "$detected") |
        awk '{printf "%s  (%s)\n", $1, $2}'
)

if [[ ${BASH_SOURCE[0]} == "$0" ]]; then
    main "$@"
fi
