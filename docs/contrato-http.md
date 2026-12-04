# Contrato HTTP — Gestión de turnos y atención al usuario

Origen de cada petición:

- **Contrato**: está en la sección 8 del documento del proyecto.
- **Propuesta**: no está en el contrato. Se deriva de los roles (sección 4), las reglas de negocio y las entidades, porque el documento permite sumar lo necesario para el CRUD. Las formas de entrada y respuesta marcadas como propuesta **no están definidas** en los requisitos.
- **Implementado**: ya existe en el código (los 10 endpoints del contrato).

Errores: los implementados devuelven `{"estado": 404, "mensaje": "..."}` para recurso inexistente y 400 para parámetros ausentes o inválidos.

## Seguridad

La API usa Spring Security con **HTTP Basic**: en cada petición se envía el encabezado `Authorization: Basic ...` con usuario y contraseña. Las contraseñas se guardan como hash BCrypt (costo 10). La protección actúa antes de los controladores.

Usuarios de prueba (en memoria; no usar en producción):

| Usuario | Contraseña | Rol |
|---|---|---|
| `ana` | `ana123` | `USUARIO` |
| `admin` | `admin123` | `ADMIN` |

Reglas de acceso, en este orden (gana la primera que coincide):

| # | Regla | Quién puede | Sin permiso responde |
|---|---|---|---|
| 1 | `/error` | Cualquiera | — |
| 2 | GET `/api/**` | Público, sin credenciales | — |
| 3 | DELETE `/api/**` | Solo `ADMIN` | 401 sin credenciales; 403 con rol `USUARIO` |
| 4 | Todo lo demás (POST, PUT, PATCH) | Cualquier usuario autenticado | 401 sin credenciales |

401 significa que no se sabe quién eres (faltan credenciales o son incorrectas). 403 significa que se sabe quién eres, pero tu rol no alcanza.

Credenciales de cada petición de abajo: los GET no necesitan ninguna; POST, PUT y PATCH requieren `ana` o `admin`; DELETE requiere `admin`.

## 1. Peticiones del contrato

### GET /api/servicios — Implementado
- **Propósito:** lista los servicios activos (orientación, documentos, soporte, trámites).
- **Envía:** nada.
- **Responde 200:**
```json
[
  {"id": 1, "codigo": "ORI", "nombre": "Orientación", "descripcion": "Información general al público",
   "horaApertura": "08:00:00", "horaCierre": "17:00:00"}
]
```

### GET /api/turnos/{codigo} — Implementado
- **Propósito:** estado público y limitado de un turno. No expone datos del solicitante ni del agente. El módulo solo aparece si el turno está `LLAMADO` o `EN_ATENCION`.
- **Envía:** el código en la ruta, por ejemplo `ORI-261005-007`.
- **Responde 200:**
```json
{"codigo": "ORI-261005-007", "servicio": "Orientación", "estado": "LLAMADO",
 "modulo": "Módulo 1", "fechaEmision": "2026-10-05T08:00:00"}
```
- **Responde 404:** `{"estado": 404, "mensaje": "No existe el turno XXX"}`

### GET /api/filas?servicioId= — Implementado
- **Propósito:** fila de un servicio en la fecha operativa actual (la del servidor), con orden y tiempo de espera. Solo turnos `EN_ESPERA`, ordenados por prioridad y luego por emisión (RN-08).
- **Envía:** `servicioId` (obligatorio).
- **Responde 200:**
```json
{"servicioId": 1, "servicio": "Orientación", "fechaOperativa": "2026-10-05", "totalEnEspera": 2,
 "turnos": [
   {"orden": 1, "codigo": "ORI-261005-002", "prioridad": "PREFERENCIAL",
    "fechaEmision": "2026-10-05T08:10:00", "tiempoEsperaSegundos": 1200},
   {"orden": 2, "codigo": "ORI-261005-001", "prioridad": "NORMAL",
    "fechaEmision": "2026-10-05T08:00:00", "tiempoEsperaSegundos": 1800}
 ]}
```
- **Responde 404** si el servicio no existe y 400 si falta `servicioId`.

### GET /api/indicadores?fecha= — Implementado
- **Propósito:** cantidad atendida (turnos `FINALIZADO`) y tiempos promedio de la fecha operativa. Espera = emisión → llamado; atención = inicio → fin, calculados desde `historial_turnos` (RN-12). Si no hay datos, los promedios son `null`.
- **Envía:** `fecha` (obligatoria, formato `yyyy-MM-dd`).
- **Responde 200:**
```json
{"fecha": "2026-10-05", "cantidadAtendida": 1,
 "tiempoPromedioEsperaSegundos": 750.0, "tiempoPromedioAtencionSegundos": 1080.0}
```

### POST /api/turnos — Implementado
- **Propósito:** emite un turno aplicando servicio activo y horario (RN-02), duplicidad (RN-03), secuencia por servicio y fecha (RN-01) y registro en el historial (RN-09).
- **Envía:**
```json
{"servicioId": 1,
 "solicitante": {"tipoDocumento": "CC", "numeroDocumento": "1020304050", "nombreCompleto": "Ana Pérez",
                 "correo": "ana@correo.com", "telefono": "3001234567"},
 "prioridadId": 1}
```
  `correo`, `telefono` y `prioridadId` son opcionales. Sin `prioridadId` se usa la prioridad `NORMAL`.
- **Responde 201:**
```json
{"id": 7, "codigo": "ORI-261005-007", "servicio": "Orientación", "estado": "EN_ESPERA",
 "fechaOperativa": "2026-10-05", "consecutivo": 7, "fechaEmision": "2026-10-05T08:00:00"}
```
- **Errores:** 400 si falta `servicioId` o los datos obligatorios del solicitante; 404 si el servicio o la prioridad no existen; 409 si el servicio está inactivo o fuera de horario, si el solicitante ya tiene un turno activo en ese servicio, o si la prioridad requiere autorización.
- **Supuestos:** si el solicitante ya existe (mismo tipo y número de documento) se reutiliza sin actualizar sus datos. Las prioridades que requieren autorización se rechazan, porque el contrato no define cómo se autorizan. Los códigos 400, 404 y 409 son decisión del código, no del contrato.

### POST /api/modulos/{id}/siguiente-turno — Implementado
- **Propósito:** selecciona y llama el siguiente turno elegible del módulo: solo servicios habilitados (RN-06), por prioridad y orden de emisión (RN-08). Registra módulo, agente, fecha y historial (RN-09).
- **Envía:** `{"agenteId": 2}`
- **Responde 200:**
```json
{"codigo": "ORI-261005-002", "estado": "LLAMADO", "modulo": "Módulo 1",
 "agente": "Agente Uno", "fechaLlamado": "2026-10-05T08:30:00"}
```
- **Errores:** 400 si falta `agenteId`; 404 si el módulo o el usuario no existen, o si no hay turnos en espera; 409 si el módulo no está abierto, si el agente no es el del módulo, si el módulo ya tiene un turno en curso (RN-07) o si no tiene servicios habilitados.
- **Supuestos:** el contrato no define la respuesta cuando no hay turno elegible; se usa 404. La respuesta no incluye el `id` del turno, porque el DTO se derivó del contrato.

### PUT /api/servicios/{id} — Implementado
- **Propósito:** reemplaza la configuración completa de un servicio.
- **Envía:**
```json
{"codigo": "ORI", "nombre": "Orientación", "descripcion": "Información general",
 "activo": true, "horaApertura": "08:00:00", "horaCierre": "17:00:00"}
```
- **Responde 200:** el servicio actualizado, con la misma forma que `GET /api/servicios`.
- **Errores:** 400 si `codigo` no tiene de 2 a 10 letras mayúsculas, si falta `nombre` o si `horaCierre` no es posterior a `horaApertura`; 404 si el servicio no existe; 409 si el código o el nombre ya los usa otro servicio.
- **Supuesto:** `descripcion` es opcional; al ser un reemplazo completo, si no se envía queda vacía.

### PATCH /api/turnos/{id}/estado — Implementado
- **Propósito:** transición explícita y válida (RN-05, RN-10, RN-11).
- **Envía:** `{"estado": "EN_ATENCION", "usuarioId": 2, "observacion": null}`. `usuarioId` y `observacion` son opcionales.
- **Responde 200:** `{"id": 7, "codigo": "ORI-261005-007", "estado": "EN_ATENCION"}`
- **Transiciones permitidas:** `LLAMADO` a `EN_ATENCION`, `NO_PRESENTE` o `CANCELADO`; `EN_ATENCION` a `FINALIZADO`; `EN_ESPERA` a `CANCELADO`. Pasar a `LLAMADO` solo ocurre con `siguiente-turno`.
- **Errores:** 400 si falta `estado` o la observación supera 255 caracteres; 404 si el turno o el usuario no existen; 409 si la transición no está permitida.
- **Supuesto:** `NO_PRESENTE` es un estado final.

### PATCH /api/modulos/{id}/estado — Implementado
- **Propósito:** abre, pausa o cierra un módulo.
- **Envía:** `{"estado": "ABIERTO", "agenteId": 2}`
- **Responde 200:** `{"id": 1, "codigo": "M1", "estado": "ABIERTO", "agente": "Agente Uno"}`
- **Reglas:** para abrir hace falta un agente activo con rol `AGENTE` (un módulo pausado conserva el suyo); solo un módulo abierto puede pausarse; cerrar libera al agente y se rechaza si hay un turno llamado o en atención.
- **Errores:** 400 si falta `estado` o `agenteId` al abrir; 404 si el módulo o el usuario no existen; 409 si el estado es el mismo, la transición no aplica o el usuario no es un agente activo.

### DELETE /api/turnos/{id} — Implementado
- **Propósito:** cancela lógicamente un turno que aún no inició atención (RN-11). El turno queda `CANCELADO` y se registra en el historial; no se borra.
- **Envía:** nada.
- **Responde 204** sin cuerpo.
- **Errores:** 404 si el turno no existe; 409 si ya está en atención, finalizado, cancelado o no presente.

## 2. Peticiones propuestas para el CRUD (no están en el contrato)

| Método y ruta | Rol | Propósito | Envía (según las entidades) |
|---|---|---|---|
| GET /api/modulos | Agente, coordinador | Lista módulos con estado y servicios habilitados | — |
| GET /api/prioridades | Coordinador, solicitante | Lista prioridades (hace falta para `prioridadId` al emitir) | — |
| POST /api/servicios | Coordinador | Crea un servicio (el PUT solo reemplaza uno existente) | `codigo, nombre, descripcion, activo, horaApertura, horaCierre` |
| POST /api/modulos | Coordinador | Crea un módulo | `codigo, nombre` |
| PUT /api/modulos/{id}/servicios | Coordinador | Define los servicios habilitados (RN-06) | `{"servicioIds": [1, 3]}` |
| POST /api/prioridades | Coordinador | Crea una prioridad | `nombre, descripcion, nivel, requiereAutorizacion, activa` |
| PUT /api/prioridades/{id} | Coordinador | Reemplaza una prioridad | igual que POST |
| GET /api/usuarios-internos | Administrador técnico | Lista usuarios internos | — |
| POST /api/usuarios-internos | Administrador técnico | Crea un usuario interno | `nombreCompleto, correo, rol, activo` |
| PUT /api/usuarios-internos/{id} | Administrador técnico | Reemplaza un usuario interno | igual que POST |

Las respuestas de estas peticiones no están definidas; lo razonable es devolver el recurso creado o actualizado con su `id`.

## 3. Lo que falta para cerrar el contrato

- **Autenticación:** no hay requisito ni código (la rama `feature/login` solo trae archivos compilados). Sin ella, las peticiones de agente, coordinador y administrador no saben quién actúa.
- **Códigos de error:** el documento no define cuáles devolver ante duplicado, horario o transición inválida.
- **Prioridad autorizada:** no se define cómo se solicita ni quién la autoriza.

## 4. DTOs por endpoint

Están en el paquete `dto` (el proyecto usa una sola carpeta, con sufijo `Request` o `Response`). Los campos salen de los JSON de este documento.

| Endpoint | Request | Response |
|---|---|---|
| GET /api/servicios | — | `ServicioResponse` |
| GET /api/turnos/{codigo} | — | `TurnoPublicoResponse` |
| GET /api/filas?servicioId= | — | `FilaResponse`, `FilaTurnoResponse` |
| GET /api/indicadores?fecha= | — | `IndicadoresResponse` |
| POST /api/turnos | `EmitirTurnoRequest`, `SolicitanteRequest` | `TurnoEmitidoResponse` |
| POST /api/modulos/{id}/siguiente-turno | `LlamarSiguienteTurnoRequest` | `TurnoLlamadoResponse` |
| PUT /api/servicios/{id} | `ActualizarServicioRequest` | `ServicioResponse` |
| PATCH /api/turnos/{id}/estado | `CambiarEstadoTurnoRequest` | `TurnoEstadoResponse` |
| PATCH /api/modulos/{id}/estado | `CambiarEstadoModuloRequest` | `ModuloEstadoResponse` |
| DELETE /api/turnos/{id} | — | — (204 sin cuerpo) |

Los errores comparten `ErrorResponse` (`estado`, `mensaje`).
