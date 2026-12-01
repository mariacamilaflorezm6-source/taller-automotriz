# 🚗 Sistema de Gestión de Taller Automotriz

Aplicación web que controla el recorrido de cada vehículo por el taller, desde su ingreso hasta su entrega, mediante **órdenes de servicio** y **evidencias fotográficas**, con acceso por roles y trazabilidad completa.

🌐 **Aplicación en línea:** https://taller-automotriz-snst.onrender.com/

> La aplicación está en el plan gratuito de Render: si lleva un rato sin uso se duerme y la primera visita puede tardar cerca de un minuto en responder.

---

## 📌 Datos del proyecto

| | |
|---|---|
| **Asignatura** | D193 – Programación en Java |
| **Institución** | Unidades Tecnológicas de Santander (UTS), Facultad de Ciencias Naturales e Ingenierías |
| **Docente** | Julian Barney Jaimes Rincón |
| **Autora** | María Camila Flórez Martínez |
| **Metodología** | Spec-Driven Development (SDD) con Rich Domain Model |
| **Gestión** | Scrum, tres sprints semanales |

---

## 🧰 Tecnologías

| Componente | Uso |
|---|---|
| Java 21 | Lenguaje base (versión LTS) |
| Spring Boot 3.5.16 | Framework de la aplicación |
| Spring MVC + Thymeleaf | Páginas HTML generadas en el servidor |
| Spring Data JPA (Hibernate) | Persistencia de datos |
| Spring Security 6 | Autenticación, roles y protección CSRF |
| PostgreSQL en Neon | Base de datos en la nube (los datos persisten) |
| H2 en memoria | Solo para las pruebas automáticas |
| JUnit 5 / MockMvc | Pruebas del arnés SDD y del acceso por rol |
| Maven Wrapper (`mvnw`) | Construcción del proyecto |
| Bootstrap 5 + Bootstrap Icons | Diseño de las páginas (cargan desde CDN, requieren internet) |
| Docker + Render | Despliegue en la nube |

---

## 🏗️ Arquitectura

Es un **monolito en tres capas** con *Rich Domain Model*: las reglas de negocio viven dentro de las entidades y **no existe ninguna clase `@Service`**.

```
Navegador ──► Controladores (MVC) ──► Entidades del dominio ──► Repositorios JPA ──► Neon (PostgreSQL)
              leen, validan y          reglas de negocio        solo guardan y
              devuelven la vista       (métodos de dominio)     consultan datos
```

- **Presentación (`controller/`)**: reciben la petición, validan el formulario, llaman al método de la entidad y devuelven la vista Thymeleaf. No contienen reglas de negocio.
- **Dominio (`domain/`)**: entidades JPA con sus métodos de negocio y la excepción `ReglaNegocioException`.
- **Persistencia (`repository/`)**: interfaces de Spring Data JPA, sin lógica.
- **Manejo de errores:** `GlobalExceptionHandler` captura `ReglaNegocioException` y muestra `error/regla.html` con el mensaje de la regla violada.

> El sistema es una aplicación web MVC: las pantallas se generan en el servidor. No expone una API REST de datos.

### Estructura del proyecto

```
taller-automotriz/
├── pom.xml                    Dependencias y configuración de Maven
├── Dockerfile                 Imagen para desplegar en Render
├── mvnw / mvnw.cmd            Maven Wrapper
├── neon.properties.ejemplo    Plantilla de credenciales (la real no se sube a Git)
└── src/
    ├── main/
    │   ├── java/com/uts/taller/
    │   │   ├── controller/    Controladores MVC
    │   │   ├── domain/        Entidades y reglas de negocio
    │   │   ├── repository/    Repositorios Spring Data JPA
    │   │   ├── config/        Seguridad, datos de demostración, manejo de errores
    │   │   └── form/          Formularios validados
    │   └── resources/
    │       ├── templates/     Páginas Thymeleaf (HTML)
    │       └── application*.properties   Perfiles dev, neon y prod
    └── test/java/.../harness/ Pruebas automáticas
```

---

## 🧩 Modelo de dominio

| Entidad | Qué representa | Métodos de negocio principales |
|---|---|---|
| `Vehiculo` | Vehículo del cliente (placa única) | `registrar()`, `abrirOrden()`, `tieneOrdenAbierta()` |
| `OrdenServicio` | Orden de servicio del taller | `iniciarDiagnostico()`, `iniciarReparacion()`, `marcarListaEntrega()`, `aprobar()`, `cerrarConActa()`, `asignarBahia()`, `trasladarA()`, `agregarEvidencia()`, `agregarDetalles()`, `registrarEntrega()` |
| `DetalleReparacion` | Línea del presupuesto (mano de obra o repuesto) | `subtotal()`, `aprobar()`, `anular()` |
| `EvidenciaFotografica` | Foto con código único; inmutable | `esDeIngreso()` |
| `BahiaTaller` | Puesto de trabajo del taller | `ocupar()`, `liberar()`, `estaDisponible()` |
| `TrasladoBahia` | Registro de cada traslado entre bahías | — |
| `EventoOrden` | Historial de quién hizo qué y cuándo | — |
| `ActaEntrega` | Acta que se genera al cerrar la orden (una por orden) | `generar()` |
| `Usuario` | Usuario con rol, contraseña cifrada con BCrypt | `crear()`, `desactivar()` |

**Enumeraciones:** `Rol` (ADMIN, ASESOR_SERVICIO, MECANICO, ENCARGADO_PATIO, JEFE_TALLER), `EstadoOrden`, `EstadoBahia`, `TipoEvidencia`, `TipoServicio`, `TipoDetalle`.

---

## 📏 Reglas de negocio (RN-01 a RN-05)

**RN-01 · Ciclo de vida de la orden y bahías**
La orden avanza un paso a la vez y sin retrocesos: `ABIERTA → EN_DIAGNOSTICO → EN_REPARACION → LISTA_ENTREGA → CERRADA`. Asignar una bahía la deja `OCUPADA` y cerrar la orden la libera. Asignar una bahía ocupada o en mantenimiento lanza `ReglaNegocioException`. Cerrar una orden ya cerrada no cambia nada. Un vehículo solo puede tener una orden abierta.

**RN-02 · Presupuesto atómico y cálculo de costos**
```
Subtotal = Σ(horas × tarifa) + Σ(cantidad × precio unitario)
IVA      = Subtotal × 0.19   (redondeo HALF_UP a 2 decimales)
Total    = Subtotal + IVA
```
Todo el dinero usa `BigDecimal`. Si una línea del presupuesto es inválida (cantidad cero o precio negativo), no se guarda ninguna. Una orden cerrada no se puede modificar.

**RN-03 · Inmutabilidad de evidencias y matriz de autorización**
Una evidencia guardada no se modifica ni se elimina; un error se corrige con una evidencia nueva.

| Acción | Rol permitido |
|---|---|
| Registrar evidencia de INGRESO | ASESOR_SERVICIO |
| Registrar evidencia de DIAGNOSTICO o REPARACION | MECANICO |
| Registrar evidencia de ENTREGA | ENCARGADO_PATIO |
| Aprobar diagnóstico y presupuesto | JEFE_TALLER |
| Anular o corregir un registro técnico | JEFE_TALLER o ADMIN (exige motivo y deja quién autorizó) |
| Modificar o eliminar una evidencia | Nadie (`ReglaNegocioException`) |

**RN-04 · Trazabilidad de evidencias y ubicación**
No se puede pasar a `EN_REPARACION` si la orden no tiene al menos una foto de tipo INGRESO. Cada evidencia recibe un código único (por ejemplo `EVD-2026-000123`). Todo traslado entre bahías registra origen, destino, usuario, fecha y hora.

**RN-05 · Cierre estricto y autorización de entrega**
Para cerrar, la orden debe estar en `LISTA_ENTREGA`, el jefe de taller debe haber aprobado el trabajo y la entrega debe estar registrada. Al cerrar se genera el `ActaEntrega` (quién autorizó, quién recibe y cuándo) y la orden queda de solo lectura. Quien repara no cierra la orden: hay segregación de funciones.

---

## 🖥️ Lo que hice en la página web

La interfaz está construida con **Thymeleaf y Bootstrap**. Un menú lateral (`fragments/sidebar.html`) y un encabezado común (`fragments/layout.html`) se arman según el rol de quien inició sesión, de modo que **cada rol ve solo sus opciones**.

| Página | Ruta | Qué hace |
|---|---|---|
| **Landing pública** | `/` | Presentación del taller: servicios, proceso en cinco etapas, roles del equipo, garantías y botón para iniciar sesión |
| **Inicio de sesión** | `/login` | Autenticación con Spring Security, protección CSRF y rechazo de cuentas inactivas |
| **Panel (dashboard)** | `/inicio` | Tarjetas de resumen según el rol: órdenes por estado, bahías libres y pendientes |
| **Usuarios** | `/usuarios` | El administrador crea usuarios con rol, los desactiva y los reactiva |
| **Vehículos** | `/vehiculos` | El asesor registra y consulta vehículos con placa única |
| **Nueva orden** | `/ordenes/nueva` | El asesor registra la orden de ingreso (estado ABIERTA) |
| **Listado de órdenes** | `/ordenes` | Búsqueda por código o estado |
| **Ficha de la orden** | `/ordenes/{id}` | Detalle completo: diagnóstico, presupuesto con IVA, evidencias, traslados y botones según el rol y el estado |
| **Galería de evidencias** | `/evidencias/orden/{id}` | Carga de fotos con código único (máx. 5 MB) y galería ordenada por tipo y fecha |
| **Patio y bahías** | `/patio` | Mapa de bahías con su estado, asignación, traslados, entrega y puesta en mantenimiento |
| **Cierre y acta** | `/ordenes/{id}/cierre` | El jefe cierra la orden y se genera el acta de entrega |
| **Auditoría** | `/auditoria` | Historial de cada orden (línea de tiempo) y anulación de líneas con motivo |
| **Errores** | — | `error/regla.html` muestra el mensaje de la regla violada; `error/403.html` informa falta de permisos |

### 🔐 Acceso por rol

| Ruta | Roles autorizados |
|---|---|
| `/`, `/login` | Público |
| `/inicio` | Todos los usuarios autenticados |
| `/usuarios/**` | ADMIN |
| `/vehiculos/**` | ASESOR_SERVICIO y ADMIN; consulta para JEFE_TALLER |
| `/ordenes` (consulta) | ASESOR_SERVICIO, MECANICO, ENCARGADO_PATIO y JEFE_TALLER |
| `/ordenes/nueva` | ASESOR_SERVICIO |
| Diagnóstico, presupuesto y lista para entrega | MECANICO |
| Aprobar y cerrar | JEFE_TALLER |
| `/patio/**` | ENCARGADO_PATIO; consulta para JEFE_TALLER |
| `/evidencias/**` | ASESOR_SERVICIO, MECANICO y ENCARGADO_PATIO (según el tipo de evidencia) |
| `/auditoria/**` | JEFE_TALLER y ADMIN |

Además, el dominio vuelve a comprobar quién ejecuta cada acción, por lo que una ruta mal configurada no basta para saltarse una regla.

### 🔒 Seguridad

- Contraseñas cifradas con **BCrypt**.
- **CSRF** en todos los formularios y cambios solo por `POST`.
- Cierre de sesión que invalida la sesión actual.
- Las cuentas con `activo = false` no pueden entrar.
- Los usuarios no se borran: se desactivan, para conservar la auditoría.

---

## 🗂️ Historias de usuario por sprint

### Sprint 1 · Acceso, base técnica y registro inicial (HU-01 a HU-07)

| HU | Qué hace |
|---|---|
| HU-01 | Iniciar y cerrar sesión de forma segura |
| HU-02 | Dashboard y menú con solo las opciones del rol |
| HU-03 | El administrador crea usuarios y les asigna un rol |
| HU-04 | El administrador desactiva (y reactiva) cuentas |
| HU-05 | El asesor registra el vehículo del cliente con su placa |
| HU-06 | El asesor registra la orden de ingreso |
| HU-07 | El encargado de patio ve el estado de las bahías |

### Sprint 2 · Operación de taller (HU-08 a HU-14)

| HU | Qué hace |
|---|---|
| HU-08 | El asesor sube las fotos de ingreso con código único |
| HU-09 | El encargado de patio asigna una bahía al vehículo |
| HU-10 | El encargado de patio registra traslados internos |
| HU-11 | El mecánico inicia y registra el diagnóstico |
| HU-12 | El mecánico adjunta evidencias técnicas |
| HU-13 | El mecánico pasa a EN_REPARACION solo con foto de ingreso |
| HU-14 | El asesor busca órdenes por código o estado |

### Sprint 3 · Presupuesto, auditoría, cierre y despliegue (HU-15 a HU-20)

| HU | Qué hace |
|---|---|
| HU-15 | El mecánico registra el presupuesto y marca LISTA_ENTREGA |
| HU-16 | El jefe de taller aprueba diagnóstico y presupuesto |
| HU-17 | El jefe de taller audita el historial de una orden |
| HU-18 | El jefe de taller anula registros dejando quién autorizó |
| HU-19 | El jefe de taller autoriza el cierre y genera el acta |
| HU-20 | El encargado de patio registra la entrega y libera la bahía |

---

## 🧪 Pruebas

El proyecto sigue **Spec-Driven Development**: la especificación se escribe como pruebas automáticas y cada regla de negocio queda enlazada con una prueba.

| Clase | Qué verifica |
|---|---|
| `SDDVerificationHarnessTest` | Pruebas T01 a T22 de RN-01 a RN-05 y reglas de apoyo. Sin Spring ni Mockito |
| `SDDPersistenciaTest` | 3 pruebas JPA sobre H2: escala de importes, unicidad de códigos y acta 1..1 |
| `AccesoPorRolTest` | La matriz de acceso por rol y ruta con MockMvc |

| Regla | Pruebas | Sprint |
|---|---|---|
| RN-01 | T01 a T05 | 1 |
| RN-03 | T11 a T14 | 2 |
| RN-04 | T15 a T18 | 2 |
| RN-02 | T06 a T10 | 3 |
| RN-05 | T19 a T22 | 3 |

Para ejecutarlas:
```
.\mvnw.cmd -B test
.\mvnw.cmd -B test -Dtest=SDDVerificationHarnessTest
```

---

## ▶️ Cómo ejecutarlo en tu computador

**Requisitos:** Java 21, conexión a internet y una base de datos en [Neon](https://neon.tech).

1. Copia `neon.properties.ejemplo` como `neon.properties` en la raíz del proyecto (la carpeta con `pom.xml`) y completa:
   ```
   NEON_URL=jdbc:postgresql://HOST/neondb?sslmode=require
   NEON_USER=USUARIO
   NEON_PASSWORD=CLAVE
   ```
   `neon.properties` está en `.gitignore`: **no lo subas a GitHub ni compartas tu clave.**
2. Ejecuta, sin punto al final:
   ```
   .\mvnw.cmd spring-boot:run
   ```
   También puedes usar Eclipse: `File → Import → Existing Maven Projects`, luego `Run As → Spring Boot App`.
3. Cuando la consola muestre `Started TallerAutomotrizApplication`, abre http://localhost:8081.

Al primer arranque Hibernate crea las tablas y el `DataSeeder` carga los usuarios de demostración, seis bahías (B01 a B05 disponibles y B06 en mantenimiento) y el vehículo de ejemplo `ABC123`.

### 👥 Usuarios de demostración

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `admin123` | ADMIN |
| `asesor` | `asesor123` | ASESOR_SERVICIO |
| `mecanico` | `mecanico123` | MECANICO |
| `patio` | `patio123` | ENCARGADO_PATIO |
| `jefe` | `jefe1234` | JEFE_TALLER |

---

## 🎬 Recorrido de demostración completo

1. **asesor:** registra el vehículo y la orden de ingreso, y sube una foto de tipo *Ingreso*.
2. **patio:** asigna una bahía al vehículo.
3. **mecanico:** inicia el diagnóstico, lo guarda, agrega líneas al presupuesto (por ejemplo 2,5 h × 40.000 y 2 × 85.000,50), pasa a reparación y marca la orden lista para entrega.
4. **jefe:** abre la orden y pulsa *Aprobar diagnóstico y presupuesto*.
5. **patio:** sube la foto de *Entrega* y registra quién recibe el vehículo.
6. **jefe:** va al cierre y pulsa *Cerrar orden y generar acta*. La bahía queda disponible y la orden en solo lectura.
7. **jefe o admin:** revisa el historial en *Auditoría*.

---

## ☁️ Despliegue en la nube

- **Render** ejecuta la aplicación con el `Dockerfile` del repositorio (construcción en dos etapas: Maven compila y una imagen ligera con Java 21 la ejecuta).
- **Neon** guarda todos los datos. La aplicación en Render y la que corre en tu computador usan la misma base de datos.

Variables de entorno configuradas en Render:

| Variable | Para qué sirve |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `neon`: usa PostgreSQL en Neon |
| `NEON_URL`, `NEON_USER`, `NEON_PASSWORD` | Credenciales de la base de datos (nunca van en el código) |
| `PORT` | Puerto que escucha la aplicación (`8081`) |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework`: funcionar correctamente detrás del HTTPS de Render |

### Perfiles de configuración

| Perfil | Uso |
|---|---|
| `neon` (por defecto) | PostgreSQL en Neon; crea el esquema y carga los datos de demostración |
| `dev` | H2 en memoria; solo para las pruebas automáticas |
| `prod` | Sin datos de demostración; `ddl-auto=validate`; exige las variables `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ADMIN_USERNAME` y `ADMIN_PASSWORD` |

---

## ⚠️ Límites conocidos

- **Fotos:** se guardan en la carpeta `uploads/` del servidor y la base conserva su nombre y su código. En Render (plan gratuito) esa carpeta se borra cuando la aplicación se reinicia, por lo que las fotos no son permanentes.
- **Migraciones:** no hay Flyway ni Liquibase; en los perfiles `neon` y `dev` Hibernate crea el esquema. Para producción real se recomienda incorporarlas.
- **Sin API REST:** la interfaz es completamente MVC; no se exponen datos en JSON.
- **Internet:** las páginas cargan Bootstrap desde un CDN y necesitan conexión.
- **Plan gratuito:** la aplicación se duerme tras unos 15 minutos sin uso y la primera visita tarda en responder.

## 🔭 Posibles mejoras

- Migraciones de esquema con Flyway o Liquibase.
- Pruebas de integración con MockMvc para todos los controladores.
- Almacenamiento permanente de fotos (disco persistente o servicio externo).
- Notificaciones al cliente cuando la orden pase a `LISTA_ENTREGA`.
- Una capa de servicios ligera si el dominio crece.

---

## 👩‍💻 Autora

Proyecto desarrollado por **María Camila Flórez Martínez**
Unidades Tecnológicas de Santander · D193 – Programación en Java · 2026
