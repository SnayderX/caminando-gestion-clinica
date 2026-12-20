# Caminando · Sistema de gestión clínica

Sistema web a medida para una clínica podológica con **varias sedes**. Reemplazó
el sistema anterior de la clínica y hoy cubre el día a día completo: agenda,
historia clínica, atención, recetas, inventario, ventas y caja.

> Proyecto real desarrollado por **Adenrsy** (desarrollo web y sistemas de
> gestión a medida). Este repositorio es una versión limpia y pública del
> código: no incluye el logo de la clínica, datos de pacientes, notas internas
> ni configuración de producción.

![Inicio · panel del día](capturas/inicio.jpg)

## Qué resuelve

- **Agenda por sede y especialidad**: turnos configurables (por ejemplo,
  40 minutos en Biomecánica), pausas de almuerzo, confirmación, cambios con
  motivo y numeración de citas por hora.
- **Pacientes e historia clínica**: alta y búsqueda rápida, antecedentes,
  peso y estatura, documentos clínicos con borrado auditado e historial
  migrado del sistema anterior.
- **Atención y fisioterapia**: procedimientos realizados, evaluación, plan
  de tratamiento y sesiones.
- **Recetas en PDF** con membrete de la clínica, guardadas en la historia.
- **Inventario por sede**: existencias, mínimos, traslados y consumo de
  insumos desde la atención.
- **Ventas, pagos y caja**: cobro con la cita, pagos en partes y anticipos,
  paquetes en cuotas, varios métodos de pago y cierre de caja.
- **Roles y permisos**: administrador, jefe de área, recepción, caja y
  especialistas, cada uno limitado a sus sedes.
- **Auditoría** de las acciones sensibles y bloqueo ante intentos de acceso
  repetidos.

## Capturas

Pantallas del sistema en producción. Los nombres de pacientes y personal están
difuminados.

**Agenda del día**: una columna por especialista, estados de cada cita, resumen
del día y avisos de stock bajo mínimo.

![Agenda](capturas/agenda.jpg)

**Inicio**: resumen del día, citas de la semana y accesos rápidos.

![Inicio](capturas/inicio.jpg)

**Ingreso**

![Ingreso](capturas/ingreso.jpg)

## Stack

| Capa | Tecnología |
|---|---|
| Backend | Java 21, Spring Boot, Spring Security (JWT), Spring Data JPA + Hibernate, Flyway, Maven |
| Frontend | React 19, Vite, React Router, Vitest + Testing Library, ESLint + Prettier |
| Base de datos | PostgreSQL 18 (53 migraciones versionadas) |
| Pruebas | Pruebas de integración con Testcontainers, pruebas de componentes en el frontend |
| Despliegue | Docker Compose + Caddy (HTTPS automático), respaldos programados |
| CI | GitHub Actions: compila y prueba backend y frontend en cada push |

## Estructura

```
backend/      API REST organizada por módulo de negocio (cita, paciente, caja, ...)
frontend/     Interfaz web, una carpeta por funcionalidad en src/features
despliegue/   Docker Compose de producción, Caddyfile y script de respaldo
scripts/      Arranque local y datos de prueba ficticios
capturas/     Pantallas del producto
```

## Cómo correrlo en local

Requisitos: Java 21, Node.js y Docker.

```bash
cp .env.example .env            # completa usuario, contraseña y secreto JWT (mínimo 32 bytes)
docker compose up -d            # PostgreSQL en el puerto 5433
./scripts/backend.sh            # backend en http://localhost:8080
cd frontend && cp .env.example .env && npm install && npm run dev   # http://localhost:5173
```

Entra con el administrador definido en `.env`. Para tener especialistas, citas
y productos de ejemplo (todos ficticios, contraseña `desarrollo`):

```bash
docker compose exec -T postgres psql -U caminando -d caminando < scripts/datos-desarrollo.sql
node scripts/datos-prueba.mjs
```

## Verificación

```bash
cd backend  && ./mvnw -q verify            # requiere Docker (Testcontainers)
cd frontend && npm run lint && npm test && npm run build
```

## Contacto

¿Necesitas un sistema así para tu negocio? Escríbeme.

- GitHub: [SnayderX](https://github.com/SnayderX)
- Email: anthony_snayderx@hotmail.com
- WhatsApp: +51 919 537 177
