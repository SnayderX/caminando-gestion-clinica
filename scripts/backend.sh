#!/usr/bin/env bash
#
# Arranca el backend con las variables de .env ya cargadas.
#
# Spring Boot no lee .env por si solo: sin este paso, application.properties no
# puede resolver ${CAMINANDO_DB_URL} ni ${CAMINANDO_JWT_SECRET} y la aplicacion
# no arranca. Es el paso que siempre se olvida.
#
# La salida se duplica en backend.log (ignorado por Git) para poder revisar una
# traza despues sin tener que reproducir el fallo otra vez.
#
# Uso:  ./scripts/backend.sh
set -euo pipefail

raiz="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$raiz"

if [ ! -f .env ]; then
  echo "Falta .env en la raiz del proyecto." >&2
  echo "Copia .env.example a .env y completa los valores." >&2
  exit 1
fi

# set -a exporta todo lo que se defina a continuacion; sin el, las variables
# quedarian en este shell y no llegarian al proceso de Java.
set -a
# shellcheck disable=SC1091
. ./.env
set +a

# Spring tarda unos segundos en llegar a este fallo y lo entierra en el log.
# Detectarlo antes ahorra un ciclo entero.
if curl -s -o /dev/null --max-time 2 http://localhost:8080/api/sedes 2>/dev/null; then
  echo "Ya hay algo escuchando en el puerto 8080." >&2
  echo >&2
  echo "Si es un backend de un arranque anterior, esta corriendo codigo viejo." >&2
  echo "Para identificarlo y terminarlo (doble barra en GitBash):" >&2
  echo >&2
  echo "  netstat -ano | grep LISTENING | grep ':8080'" >&2
  echo "  taskkill //PID <el PID de la ultima columna> //F" >&2
  exit 1
fi

echo "Variables de .env cargadas. El log queda en backend.log"
cd backend
./mvnw spring-boot:run 2>&1 | tee ../backend.log
