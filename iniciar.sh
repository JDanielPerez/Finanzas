#!/usr/bin/env sh
# Levanta MariaDB + backend + frontend en Docker.
# La primera vez crea .env a partir de .env.example con claves aleatorias.
# Uso:  ./iniciar.sh
set -e
cd "$(dirname "$0")"

clave() { od -An -tx1 -N"$1" /dev/urandom | tr -d ' \n'; }

if [ ! -f .env ]; then
  sed -e "s/^DB_CLAVE=.*/DB_CLAVE=$(clave 16)/" \
      -e "s/^DB_CLAVE_ROOT=.*/DB_CLAVE_ROOT=$(clave 16)/" \
      -e "s/^JWT_SECRET=.*/JWT_SECRET=$(clave 32)/" \
      .env.example > .env
  echo "Se creó .env con claves aleatorias."
fi

docker compose --profile app up -d --build

puerto=$(sed -n 's/^WEB_PUERTO=//p' .env)
echo ""
echo "Listo. Abre http://localhost:${puerto:-8081} y crea tu usuario en 'Registro'."
