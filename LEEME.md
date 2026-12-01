# Taller Automotriz — Sprints 1, 2 y 3 (versión final)

Java 21 · Spring Boot 3.5.16 · Spring MVC + Thymeleaf · Spring Data JPA · Spring Security 6 · PostgreSQL (Neon) · Maven Wrapper.
Rich Domain Model: **no hay clases `@Service`**; las reglas viven en las entidades.

## Cómo ejecutarlo
**Eclipse / STS:** `File → Import → Existing Maven Projects` → elegir esta carpeta → clic derecho al proyecto →
`Maven → Update Project` → `Run As → Spring Boot App` (clase `TallerAutomotrizApplication`).
**Consola (Windows):** `.\mvnw.cmd spring-boot:run`

**Antes de arrancar:** copie `neon.properties.ejemplo` como `neon.properties` (raíz del proyecto) y escriba sus datos de Neon.
La aplicación usa el perfil `neon` por defecto y **todo se guarda en Neon**. Abrir http://localhost:8081.
(El perfil `dev` con H2 en memoria solo lo usan las pruebas automáticas.)

## Usuarios de demostración (perfil neon, los crea el DataSeeder la primera vez)
| Usuario | Contraseña | Rol |
|---|---|---|
| admin | admin123 | ADMIN |
| asesor | asesor123 | ASESOR_SERVICIO |
| mecanico | mecanico123 | MECANICO |
| patio | patio123 | ENCARGADO_PATIO |
| jefe | jefe1234 | JEFE_TALLER |

Además se cargan 6 bahías (B01–B05 disponibles, B06 en mantenimiento) y el vehículo ABC123.

## Historias del Sprint 1
| HU | Qué hace | Dónde |
|---|---|---|
| HU-01 | Login / logout seguro (BCrypt, CSRF, cuentas inactivas no entran) | `SecurityConfig`, `login.html` |
| HU-02 | Dashboard y menú según el rol | `DashboardController`, `fragments/layout.html`, `index.html` |
| HU-03 | Admin crea usuarios con rol | `/usuarios`, `UsuarioController`, `Usuario.crear()` |
| HU-04 | Admin desactiva (y reactiva) cuentas | `Usuario.desactivar()` / `desactivarPor()` |
| HU-05 | Asesor registra vehículo con placa única | `/vehiculos`, `Vehiculo.registrar()` |
| HU-06 | Asesor registra orden de ingreso (ABIERTA) | `/ordenes/nueva`, `Vehiculo.abrirOrden()` |
| HU-07 | Encargado de patio ve el estado de las bahías | `/patio`, `BahiaTaller` |

## RN-01 (ciclo de la orden y bahías) — `OrdenServicio` / `BahiaTaller`
ABIERTA → EN_DIAGNOSTICO → EN_REPARACION → LISTA_ENTREGA → CERRADA, un paso a la vez y sin retrocesos
(`iniciarDiagnostico()`, `iniciarReparacion()`, `marcarListaEntrega()`, `cerrar(usuario)`).
Asignar bahía la deja OCUPADA; cerrar la libera; asignar una OCUPADA o en MANTENIMIENTO lanza `ReglaNegocioException`;
cerrar una orden ya CERRADA no cambia nada. Un vehículo solo puede tener una orden abierta.

## Pruebas
`.\mvnw.cmd -B test` — o solo el arnés: `.\mvnw.cmd -B test -Dtest=SDDVerificationHarnessTest`
* `SDDVerificationHarnessTest`: T01–T22 (RN-01 a RN-05) + reglas de apoyo (aprobación, anulación, entrega, historial, una orden abierta por vehículo, asesor activo, placa, auto-desactivación). Sin Spring ni Mockito.
* `SDDPersistenciaTest`: 3 pruebas JPA sobre H2 (escala de importes, unicidad de códigos, acta 1..1).
* `AccesoPorRolTest`: verifica la matriz de roles por ruta con MockMvc.

## Matriz de acceso implementada
| Ruta | Roles |
|---|---|
| /login, /css/** | público |
| / (página de aterrizaje) | público |
| /inicio (panel) | todos los autenticados |
| /usuarios/** | ADMIN |
| /vehiculos/** | ASESOR_SERVICIO y ADMIN (crear/consultar); JEFE_TALLER (solo consulta) |
| /ordenes (consulta) | ASESOR_SERVICIO, MECANICO, ENCARGADO_PATIO, JEFE_TALLER |
| /ordenes/nueva | ASESOR_SERVICIO |
| /patio | ENCARGADO_PATIO; JEFE_TALLER (solo consulta) |
| /ordenes/{id}/reparacion/presupuesto, /lista-entrega | MECANICO |
| /ordenes/{id}/aprobar, /ordenes/{id}/cierre | JEFE_TALLER |
| /patio/entregar | ENCARGADO_PATIO |
| /auditoria/** | JEFE_TALLER y ADMIN |

## Sprint 2 — operación de taller (HU-08 a HU-14)
| HU | Qué hace | Dónde |
|---|---|---|
| HU-08 | Asesor sube la foto de INGRESO; cada foto recibe un código único (EVD-2026-000123) | `/evidencias/orden/{id}`, `OrdenServicio.agregarEvidencia()` |
| HU-09 | Encargado de patio asigna bahía a un vehículo | `/patio`, `OrdenServicio.asignarBahia(bahia, usuario)` |
| HU-10 | Encargado de patio traslada el vehículo; queda origen, destino, usuario, fecha y hora | `/patio`, `OrdenServicio.trasladarA()`, `TrasladoBahia` |
| HU-11 | Mecánico inicia y registra el diagnóstico (requiere bahía asignada) | `/ordenes/{id}`, `iniciarDiagnostico(mecánico)`, `registrarDiagnostico()` |
| HU-12 | Mecánico adjunta evidencias de DIAGNOSTICO y REPARACION | `/evidencias/orden/{id}` |
| HU-13 | Paso a EN_REPARACION solo con al menos una foto de INGRESO | `OrdenServicio.iniciarReparacion()` (RN-04) |
| HU-14 | Buscar órdenes por código o estado | `/ordenes?codigo=&estado=` |

Reglas: **RN-03** (matriz: INGRESO→asesor, DIAGNOSTICO/REPARACION→mecánico, ENTREGA→patio; las evidencias no se modifican ni se eliminan)
y **RN-04** (foto de ingreso obligatoria, código único, traslados registrados). Pruebas: **T11–T14** y **T15–T18** en `SDDVerificationHarnessTest`.

Las fotos se guardan en la carpeta `uploads/` del proyecto (cambiable con la variable `TALLER_FOTOS_DIR`); la base guarda su nombre y su código.

### Recorrido de demostración del Sprint 2
1. `asesor`: Registrar ingreso → en la ficha, **Ver galería / subir foto** → subir una foto de tipo *Ingreso*.
2. `patio`: **Patio y bahías** → en *Vehículos por ubicar* asignar una bahía.
3. `mecanico`: Órdenes → **Ver** → *Iniciar diagnóstico* → escribir y guardar el diagnóstico → subir una foto *Diagnóstico* → *Pasar a reparación*.
   (Si la orden no tiene foto de ingreso, el sistema lo impide.)
4. `patio`: en el mapa de bahías, **Trasladar a…** otra bahía; el traslado aparece en *Últimos traslados* y en la ficha.

## Sprint 3 — presupuesto, aprobación, cierre y auditoría (HU-15 a HU-20)
| HU | Qué hace | Dónde |
|---|---|---|
| HU-15 | Mecánico registra el presupuesto (mano de obra y repuestos) y marca la orden lista para entrega | `OrdenServicio.agregarDetalles()`, `marcarListaEntrega(mecánico)` |
| HU-16 | Jefe de taller aprueba diagnóstico y presupuesto | `OrdenServicio.aprobar(jefe)` |
| HU-17 | Historial de cada orden: quién hizo qué y cuándo | `/auditoria/{id}`, `EventoOrden` |
| HU-18 | Jefe o admin anula una línea con motivo (queda quién autorizó) | `OrdenServicio.anularDetalle()` |
| HU-19 | Jefe cierra la orden y se genera el acta de entrega | `/ordenes/{id}/cierre`, `cerrarConActa()`, `ActaEntrega` |
| HU-20 | Patio registra la entrega (foto ENTREGA + quién recibe) y la bahía se libera al cerrar | `/patio`, `registrarEntrega()` |

Reglas: **RN-02** (BigDecimal escala 2, IVA 19 % HALF_UP, presupuesto atómico, orden cerrada no se modifica — pruebas **T06–T10**),
**RN-03** completa (aprobación y anulación solo por jefe/admin, registros técnicos no se eliminan) y
**RN-05** (cerrar exige LISTA_ENTREGA + aprobación del jefe + entrega registrada; quien repara no cierra; un acta por orden — pruebas **T19–T22**).

### Recorrido de demostración completo (5 usuarios)
1. `asesor`: Registrar ingreso → subir foto de *Ingreso*.
2. `patio`: asignar bahía.
3. `mecanico`: Iniciar diagnóstico → guardar diagnóstico → **Presupuesto**: agregar líneas (ej. 2,5 h × 40000 y 2 × 85000,50) → Pasar a reparación → *Marcar lista para entrega*.
4. `jefe`: abrir la orden → **Aprobar diagnóstico y presupuesto**.
5. `patio`: subir foto *Entrega* → en *Listos para entrega* escribir quién recibe → **Entregar**.
6. `jefe`: **Ir al cierre** → *Cerrar orden y generar acta*. La bahía queda disponible y la orden en solo lectura.
7. `jefe` o `admin`: **Auditoría** → ver el historial; probar *Anular* una línea en una orden aún abierta (exige motivo y nueva aprobación).

## Perfil de producción (`prod`)
Sin usuarios de demostración. Variables de entorno obligatorias (si falta alguna, la app no arranca):
`SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ADMIN_USERNAME`, `ADMIN_PASSWORD` (mín. 10 caracteres; solo se usa si no hay usuarios).
Usa `ddl-auto=validate`: el esquema debe existir (créelo antes arrancando una vez con el perfil `neon`).

## Límites conocidos (para ser honestos en la sustentación)
* No hay migraciones Flyway ni Liquibase: en `dev`/`neon` el esquema lo crea Hibernate (`ddl-auto=update`); para `prod` el documento las recomienda y queda como mejora.
* La lógica de dominio (T01–T22 y reglas de apoyo) se verificó ejecutándola de forma aislada; las capas Spring (controladores, seguridad, plantillas) y `AccesoPorRolTest` se ejecutan con `.\mvnw.cmd test` en su máquina.
* La landing y las vistas cargan Bootstrap desde CDN: necesitan internet.

## Conexión a Neon (PostgreSQL)
1. En neon.tech copie la cadena de conexión (Connection details):
   `postgresql://USUARIO:CLAVE@HOST/neondb?sslmode=require`
2. Copie `neon.properties.ejemplo` como `neon.properties` en la raíz del proyecto y complete:
   * `NEON_URL`      = `jdbc:postgresql://HOST/neondb?sslmode=require`   (sin usuario ni clave, sin `channel_binding`)
   * `NEON_USER`     = `USUARIO`
   * `NEON_PASSWORD` = `CLAVE`
   (Alternativa: definirlas como variables de entorno con esos mismos nombres.)
3. Arranque la aplicación. En la consola debe verse `The following 1 profile is active: "neon"`.
   Al primer arranque Hibernate crea las tablas y el seeder carga los 5 usuarios demo y las bahías;
   como Neon sí guarda datos, no los repite en el siguiente arranque.
4. Para comprobar: en el SQL Editor de Neon ejecute `select * from ordenes_servicio;`.
`neon.properties` está en `.gitignore`: no lo suba a GitHub ni comparta su clave.
