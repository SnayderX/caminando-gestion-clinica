#!/usr/bin/env bash
#
# Respaldo diario de produccion: la base (pg_dump) y los documentos clinicos.
# Complementa los backups de Linode, que guardan el servidor entero pero solo
# unos dias: estos archivos se pueden bajar, revisar y restaurar por separado.
#
# Se programa en el servidor con cron, por ejemplo a las 3:00:
#   0 3 * * * /opt/caminando/despliegue/respaldo.sh >> /var/log/caminando-respaldo.log 2>&1
#
# Restaurar la base en una base vacia:
#   docker compose exec -T postgres pg_restore -U caminando -d caminando --clean --if-exists < respaldos/base-AAAA-MM-DD.dump
set -euo pipefail
# Los respaldos tienen datos de pacientes: legibles solo por root.
umask 077

carpeta="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
destino="$carpeta/respaldos"
dias="${CAMINANDO_RESPALDO_DIAS:-14}"
fecha="$(date +%F)"
mkdir -p "$destino"
cd "$carpeta"

# Formato propio de pg_dump: comprimido y restaurable tabla por tabla.
docker compose exec -T postgres pg_dump -U caminando -d caminando -Fc > "$destino/base-$fecha.dump.tmp"
mv "$destino/base-$fecha.dump.tmp" "$destino/base-$fecha.dump"

docker compose exec -T backend tar -czf - -C /var/lib/caminando documentos > "$destino/documentos-$fecha.tgz.tmp"
mv "$destino/documentos-$fecha.tgz.tmp" "$destino/documentos-$fecha.tgz"

# Solo los ultimos $dias dias; el resto ya esta en los backups de Linode.
find "$destino" -name 'base-*.dump' -mtime +"$dias" -delete
find "$destino" -name 'documentos-*.tgz' -mtime +"$dias" -delete

echo "$(date -Iseconds) respaldo listo: $(du -h "$destino/base-$fecha.dump" | cut -f1) base, $(du -h "$destino/documentos-$fecha.tgz" | cut -f1) documentos"
