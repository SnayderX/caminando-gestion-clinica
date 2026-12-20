# Despliegue de Caminando

Dos entornos que no comparten nada:

| | Desarrollo | Producción |
|---|---|---|
| Dónde | Tu máquina | Servidor Linode (4 GB, Miami) |
| Cómo se arranca | `docker compose up -d` (raíz: solo PostgreSQL), `./scripts/backend.sh`, `npm run dev` | `docker compose up -d --build` en esta carpeta |
| Base de datos | `caminando` local en el puerto 5433, con datos de prueba | La de la clínica, en un volumen del servidor, sin puertos abiertos |
| Configuración | `.env` de la raíz | `despliegue/.env` del servidor |
| Dirección | http://localhost:5173 | https://el-dominio-de-la-clinica |

El mismo código corre en los dos: lo que cambia entre entornos son las
variables de entorno. Nunca se apunta el backend de desarrollo a la base de
producción, ni se copian datos de prueba a producción.

## Qué hay en producción

- **postgres**: PostgreSQL 18. Sus datos viven en el volumen `base`.
- **backend**: el jar de Spring Boot sobre Java 21. Aplica las migraciones de
  Flyway al arrancar. Los documentos clínicos viven en el volumen `documentos`.
- **web**: Caddy. Sirve el frontend compilado, pasa `/api` al backend y
  obtiene y renueva solo el certificado HTTPS.

Solo `web` publica puertos (80 y 443). Reconstruir una imagen no toca los
volúmenes: los datos de la clínica sobreviven a cada actualización.

## Primera instalación

1. **Servidor**: Linode 4 GB (Shared CPU) en Miami con Ubuntu 24.04 LTS y los
   backups de Linode activados. Entrada solo con llave SSH.
2. **Firewall** (Cloud Firewall de Linode o `ufw`): entrada solo por 22, 80 y
   443. Nunca el puerto de PostgreSQL.
3. **DNS**: un registro A del dominio apuntando a la IP del servidor, antes del
   primer arranque, para que Caddy pueda obtener el certificado.
4. **Docker**:
   ```bash
   curl -fsSL https://get.docker.com | sh
   ```
5. **Código** en `/opt/caminando`, con una llave de despliegue de solo lectura
   del repositorio:
   ```bash
   git clone git@github.com:SnayderX/Caminando.git /opt/caminando
   ```
6. **Configuración**: copiar `.env.example` a `.env` y completarlo. Las
   contraseñas se generan con `openssl rand`, como dice el propio archivo.
   ```bash
   cd /opt/caminando/despliegue && cp .env.example .env && chmod 600 .env
   ```
7. **Arranque**:
   ```bash
   docker compose up -d --build
   docker compose logs -f backend   # hasta ver «Started CaminandoApplication»
   ```
8. **Administrador inicial**: entrar con el usuario del `.env`, cambiar su
   contraseña desde la aplicación, borrar las dos líneas `CAMINANDO_ADMIN_*`
   del `.env` y `docker compose up -d backend`.
9. **Respaldo diario**: programar `respaldo.sh` en el cron de root (la línea
   está al principio del script).

## Actualizar a una versión nueva

```bash
cd /opt/caminando && git pull
cd despliegue && docker compose up -d --build
```

Flyway aplica las migraciones nuevas al arrancar el backend. Antes de una
actualización con migraciones, correr `./respaldo.sh` a mano.

## Respaldos

- **Backups de Linode**: el servidor entero, automáticos.
- **`respaldo.sh`**: cada noche, la base (`pg_dump`) y los documentos en
  `despliegue/respaldos/`, con los últimos 14 días. Conviene bajar uno de vez
  en cuando a otra máquina.

Restaurar la base:

```bash
docker compose exec -T postgres pg_restore -U caminando -d caminando --clean --if-exists < respaldos/base-AAAA-MM-DD.dump
```

## Ensayo en tu máquina

Se puede levantar producción completa en tu máquina para probarla, con
`CAMINANDO_DOMINIO=localhost` en `despliegue/.env`. Caddy usa entonces un
certificado propio, que el navegador marca como no confiable: es normal en
el ensayo. Usa sus propios volúmenes, separados de los de desarrollo.

```bash
cd despliegue && docker compose up -d --build   # https://localhost
docker compose down                              # detener (los datos quedan)
docker compose down -v                           # detener y borrar sus datos
```
