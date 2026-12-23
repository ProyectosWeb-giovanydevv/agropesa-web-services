#!/bin/sh
# Runs in the "backup" service: one compressed dump when it starts and then one
# every 24 hours. Dumps older than 14 days are deleted, but only after a new one
# succeeds, so a failing backup never removes the good ones.
set -o pipefail
umask 077

while true; do
  file="/backups/agropesa-$(date +%Y%m%d-%H%M%S).sql.gz"
  # Written to a temporary name first: a .sql.gz file is always a complete dump.
  if pg_dump | gzip > "$file.tmp" && mv "$file.tmp" "$file"; then
    echo "Backup created: $file"
    find /backups -name 'agropesa-*.sql.gz' -mtime +13 -delete
    sleep 86400
  else
    echo "Backup FAILED, retrying in 10 minutes" >&2
    rm -f "$file.tmp"
    sleep 600
  fi
done
