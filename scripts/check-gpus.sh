#!/usr/bin/env bash
set -euo pipefail

echo 'Host devices:'
ls -l /dev/kfd /dev/dri/renderD* 2>/dev/null || true

echo
echo 'Groups:'
getent group render video || true

echo
echo 'GPUs by PCI address (host sysfs; VRAM used and load show which GPU really works; load "?" or empty: power management does not answer, see dmesg):'
for device in /sys/bus/pci/devices/*; do
    [[ $(<"$device/class") == 0x03* ]] || continue
    [[ -d $device/drm ]] || continue
    nodes=""
    for node in "$device"/drm/card* "$device"/drm/renderD*; do
        [[ -e $node ]] && nodes+=" /dev/dri/${node##*/}"
    done
    vram="?"
    [[ -r $device/mem_info_vram_used ]] && vram="$(( $(<"$device/mem_info_vram_used") / 1048576 )) MiB"
    load="?"
    [[ -r $device/gpu_busy_percent ]] && load="$(<"$device/gpu_busy_percent")%"
    echo "  ${device##*/}:${nodes}  VRAM used: $vram  load: $load"
done

echo
echo 'GPU device nodes in the running service containers of the myai app:'
for container in $(docker ps --filter label=com.linkintersystems.myai.managed=true --format '{{.Names}}'); do
    echo "$container (service $(docker inspect -f '{{index .Config.Labels "com.linkintersystems.myai.service"}}' "$container")):"
    echo "  passed by Docker: $(docker inspect -f '{{range .HostConfig.Devices}}{{.PathOnHost}} {{end}}{{if .HostConfig.Privileged}}PRIVILEGED{{end}}' "$container")"
    echo "  environment: $(docker inspect -f '{{range .Config.Env}}{{.}} {{end}}' "$container" | tr ' ' '\n' | grep -E '^(ROCR|HIP|CUDA|GPU_DEVICE_ORDINAL|GGML_VK)_' | tr '\n' ' ' || true)"
    docker exec "$container" sh -c 'nodes=$(ls /dev/kfd /dev/dri/* 2>/dev/null); [ -n "$nodes" ] && ls -l $nodes || echo "  no GPU device nodes"' || true
done
