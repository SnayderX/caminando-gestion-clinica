# Frontend de Caminando

Aplicación React (Vite) del sistema de gestión clínica Caminando.

## Requisitos

- Node.js y npm.
- El backend en marcha; consulta `../backend`.

## Configuración

Copia `.env.example` a `.env` y ajusta la URL de la API:

```
VITE_API_URL=http://localhost:8080
```

El origen del frontend debe estar autorizado en el backend mediante
`CAMINANDO_CORS_ORIGENES`. En desarrollo, el valor por defecto del backend ya
incluye `http://localhost:5173`.

## Comandos

| Comando | Qué hace |
|---|---|
| `npm run dev` | Servidor de desarrollo en http://localhost:5173 |
| `npm run build` | Compilación de producción en `dist/` |
| `npm run preview` | Sirve la compilación de producción |
| `npm run lint` | ESLint |
| `npm run format` | Prettier |

## Estructura

- `src/app` — enrutado, protección de rutas y armazón de la aplicación.
- `src/features` — un directorio por módulo funcional.
- `src/lib` — cliente HTTP y almacén de la sesión.
- `src/shared` — primitivas de interfaz y tokens visuales compartidos.

## Alcance actual

Autenticación y armazón: login, sesión con JWT, protección de rutas, inicio y
navegación lateral. Los módulos funcionales aparecen en la navegación como
pendientes y todavía no tienen pantalla.
