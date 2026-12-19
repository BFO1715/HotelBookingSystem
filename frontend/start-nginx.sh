#!/bin/sh
set -eu

# Docker and ECS supply different DNS servers. Read them at container start
# so Nginx can refresh the ECS endpoints as their addresses change.
servers=$(awk '
    $1 == "nameserver" && $2 ~ /^[0-9.]+$/ {printf " %s", $2}
    $1 == "nameserver" && $2 ~ /^[0-9a-fA-F:]+$/ && $2 ~ /:/ {printf " [%s]", $2}
' /etc/resolv.conf)
if [ -z "$servers" ]; then
    echo "No DNS servers found for ConFab" >&2
    exit 1
fi
printf 'resolver%s valid=30s ipv6=off;\n' "$servers" > /tmp/confab-dns.conf
exec "$@"
