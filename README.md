# MPAZ PRO 2.º

Aplicación móvil Android de apoyo didáctico para **Segundo Básico** de la Escuela Escritora Marcela Paz (San Bernardo),
con un **microservicio propio en Spring Boot** y una **API externa** de diccionario ilustrado.
Proyecto de **DSY1105 · Desarrollo de Aplicaciones Móviles** (Duoc UC) — Evaluación Parcial 4.

> ⚠️ Todos los datos son **100 % ficticios**: no hay nombres, RUT ni credenciales reales.
> Textos, cuentos, preguntas, sonidos e ícono son de **autoría propia** del equipo.

## Contexto del proyecto

**Problemática.** En Segundo Básico, la Jefatura UTP define y aprueba el currículo (unidades y Objetivos de Aprendizaje),
cada docente asigna esos OA a su curso y luego necesita saber qué logró cada estudiante. Hoy ese ciclo se lleva en papel,
planillas sueltas y mensajes: no queda registro de qué contenido está aprobado, los estudiantes de 7–8 años practican
sin apoyo de lectura y el docente arma los informes a mano.

**Solución.** MPAZ PRO 2.º reúne el ciclo completo en una sola app con tres perfiles:

| Perfil | Necesidad | Lo que resuelve la app |
|---|---|---|
| Jefatura UTP | Controlar qué contenido se usa en aula | Currículo central en el microservicio con flujo de aprobación (Borrador → En revisión → Autorizado → Publicado) e historial |
| Docente | Asignar, seguir y retroalimentar | Asigna OA autorizados con fechas e intentos, ve el rendimiento por OA, exporta informes PDF y registra observaciones en el servidor |
| Estudiante (7–8 años) | Aprender con autonomía aunque aún lea con dificultad | Aprender, practicar y rendir con voz, sonido y vibración; diccionario ilustrado (API externa) para palabras nuevas |

**Alcance y restricciones.** Datos ficticios, sin integración con sistemas institucionales; funciona sin conexión con la
última copia sincronizada (Room); el estudiante no escribe búsquedas libres por seguridad.

## 1. Nombre del proyecto

**MPAZ PRO 2.º** — app (`app/`) + microservicio `mpaz-api` (`backend/`).

## 2. Integrantes

| Integrante | Rol en el proyecto |
|---|---|
| Mariana Fuentes | Microservicio Spring Boot, repositorios, sincronización, pruebas unitarias, firma de su APK |
| Paulina Muñoz | Interfaz Compose, integración Retrofit, API externa, firma de su APK |

Tablero Trello: _pegar aquí el enlace público_ · Planificación: [`docs/PLANIFICACION.md`](docs/PLANIFICACION.md)

---

## 3. Funcionalidades

```
UTP gestiona el currículo  ──►  Docente asigna OA al curso  ──►  Estudiante aprende, practica y rinde
     (microservicio)                    (Room)                          (Room + diccionario externo)
                                           │
                    Docente revisa el informe y gestiona observaciones (microservicio)
```

**Jefatura UTP** — CRUD del currículo contra el microservicio
- Lista de unidades (sincronizada con el servidor) con aviso cuando no hay conexión y botón para reintentar.
- Crear (**POST**) y editar (**PUT**) unidad + OA con formulario validado en la app y en el servidor.
- Flujo de aprobación (**PUT /estado**): Borrador → En revisión → Autorizado → Publicado / Deshabilitado.
- Eliminar (**DELETE**) unidades en borrador o deshabilitadas.
- Historial de cambios.

**Docente**
- Asigna OA autorizados al curso (fechas e intentos), con notificación.
- Rendimiento del curso por OA e informe por estudiante (PDF descargable o compartible).
- Observaciones pedagógicas con CRUD completo contra el microservicio: listar (**GET**), crear (**POST**), editar (**PUT**) y eliminar (**DELETE**).
- Diccionario ilustrado con búsqueda libre.

**Estudiante**
- Aprender, practicar y rendir la prueba final (con límite de intentos), con voz, sonido y vibración.
- **Diccionario ilustrado** (API externa): toca una palabra del vocabulario del curso y ve su definición con imagen; puede escucharla en voz alta. Por seguridad, el estudiante no escribe búsquedas libres.

**Funciona sin conexión:** Room guarda una copia del currículo. Si el microservicio está apagado, docentes y estudiantes siguen trabajando con lo último sincronizado.

## 4. Endpoints utilizados

### Microservicio propio `mpaz-api` (Spring Boot 3.3 · JPA · H2 en archivo)

Base: `http://10.0.2.2:9090/` desde el emulador (`http://localhost:9090/` desde el PC).

| Método | Endpoint | Uso en la app | Respuesta |
|---|---|---|---|
| GET | `/api/unidades` | Sincronizar el currículo (UTP y al abrir la app) | 200 + lista |
| GET | `/api/unidades/{id}` | Detalle de una unidad | 200 / 404 |
| POST | `/api/unidades` | Crear unidad + OA (queda en BORRADOR) | 201 / 400 / 409 |
| PUT | `/api/unidades/{id}` | Editar unidad (si estaba aprobada, vuelve a EN_REVISION) | 200 / 400 / 404 / 409 |
| PUT | `/api/unidades/{id}/estado` | Cambiar estado (flujo de aprobación) | 200 / 409 |
| DELETE | `/api/unidades/{id}` | Eliminar (solo BORRADOR o DESHABILITADO) | 204 / 409 |
| GET | `/api/observaciones?estudianteId=301` | Observaciones del informe | 200 + lista |
| GET | `/api/observaciones/{id}` | Detalle | 200 / 404 |
| POST | `/api/observaciones` | Registrar observación | 201 / 400 |
| PUT | `/api/observaciones/{id}` | Editar (solo el docente autor) | 200 / 409 |
| DELETE | `/api/observaciones/{id}` | Eliminar | 204 / 404 |

Ejemplo de cuerpo (POST/PUT unidad):

```json
{ "asignaturaId": 4, "titulo": "Trabajos de mi barrio", "textoReferencia": "",
  "codigoOa": "HI02 OA 12", "descripcionOa": "Identificar trabajos del barrio y su aporte",
  "eje": "Formación ciudadana", "origen": "Propio (equipo docente)" }
```

Errores: `{ "mensaje": "Revisa los datos enviados", "errores": { "codigoOa": "Formato esperado: MA02 OA 09" } }`. La app muestra cada error bajo su campo.

### API externa (consumida con Retrofit)

| Método | Endpoint | Uso |
|---|---|---|
| GET | `https://es.wikipedia.org/api/rest_v1/page/summary/{titulo}` | Definición breve + imagen para el diccionario ilustrado |

API pública de Wikimedia, sin clave. Solo se lee: no escribe en Room ni en el microservicio. Contenido con licencia CC BY-SA (se cita en pantalla).

## 5. Pasos para ejecutar

### 5.1 Microservicio (primero)

Requiere JDK 17 o superior (sirve el que trae Android Studio).

```powershell
cd backend
# Si Windows no encuentra Java, usar el de Android Studio:
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew bootRun
```

Queda en `http://localhost:9090`. Pruebas rápidas:
- Navegador: `http://localhost:9090/api/unidades`
- Consola de la base: `http://localhost:9090/h2-console` (JDBC URL `jdbc:h2:file:./data/mpazdb`, usuario `sa`, sin clave)
- Opcional MySQL (XAMPP): `.\gradlew bootRun --args="--spring.profiles.active=mysql"`

La primera vez carga 5 unidades ficticias (mismos códigos de OA que la app) y una observación de ejemplo.

### 5.2 App Android

1. Abrir la carpeta raíz en **Android Studio** y esperar la sincronización de Gradle.
2. Con el microservicio encendido, ejecutar en un **emulador** (`Run ▶ app`).
3. **Teléfono físico:** en `gradle.properties` cambiar `mpaz.api.url=http://IP-DEL-PC:9090/` y agregar esa IP en `app/src/main/res/xml/network_security_config.xml`. El teléfono y el PC deben estar en la misma red.

| Perfil | PIN |
|---|---|
| UTP Demo | `1000` |
| Docente Demo 2°A / 2°B | `2000` / `2001` |
| Estudiantes (Zorro Azul, Búho Verde, …) | `1234` |

**Recorrido para la demo:** UTP crea una unidad (POST) → la envía a revisión y la autoriza (PUT /estado) → elimina otra en borrador (DELETE) → Docente asigna el OA y abre el informe de Búho Verde → crea, edita y elimina una observación → Estudiante abre el diccionario y escucha una definición.

### 5.3 Pruebas unitarias y cobertura

```powershell
.\gradlew testDebugUnitTest        # 121 pruebas de la app (JUnit + MockK + coroutines-test + MockWebServer)
.\gradlew jacocoTestReport         # reporte de cobertura de la lógica
cd backend; .\gradlew test         # 20 pruebas del microservicio (JUnit 5 + Mockito + MockMvc)
```

Reporte: `app/build/reports/jacoco/jacocoTestReport/html/index.html`. Cubre dominio, repositorios, capa remota y **todos los ViewModels**. Se excluyen pantallas Compose, tema, navegación, recursos nativos de Android y código generado por Room.

| Módulo | Qué se prueba |
|---|---|
| `domain/` | Validadores, control de intentos, niveles de logro, plan de sincronización |
| `data/repository/` | Sincronización con el servidor, CRUD remoto, errores de red, bloqueo por rol, informes |
| `data/remote/` | Rutas y métodos HTTP reales (MockWebServer), traducción de errores, mapeos JSON |
| `ui/**/ViewModel` | Formularios, estados de carga y error, flujos de práctica y prueba, diccionario |

## 6. APK firmado y llave (.jks)

| Archivo | Ubicación |
|---|---|
| Llave de Mariana Fuentes | `mpaz-mariana.jks` + `keystore-mariana.properties` (raíz, alias `mariana`) |
| Llave de Paulina Muñoz | `mpaz-paulina.jks` + `keystore-paulina.properties` (raíz, alias `paulina`) |
| Configuración de firma | `app/build.gradle.kts` → `signingConfigs.release` (elige la llave con `-Pfirmante`) |
| APK firmados | `entrega/MPazPro2-release-mariana.apk` y `entrega/MPazPro2-release-paulina.apk` |

Ambas llaves son RSA 2048 con validez de 10 000 días, y cada certificado lleva el nombre de su integrante.

```powershell
.\gradlew clean assembleRelease -Pfirmante=mariana   # → copiar a entrega/MPazPro2-release-mariana.apk
.\gradlew clean assembleRelease -Pfirmante=paulina   # → copiar a entrega/MPazPro2-release-paulina.apk
```

Paso a paso completo (Android Studio o consola) y verificación de la firma: [`docs/GUIA_APK_FIRMADO.md`](docs/GUIA_APK_FIRMADO.md).

> La pauta pide subir el `.jks` y el APK al repositorio. En un proyecto real la llave **nunca** se publica.

## Arquitectura

```
app/src/main/java/cl/duoc/mpazpro/
├── domain/        reglas puras (validación, intentos, sincronización, modelos, puertos)
├── data/
│   ├── local/     Room (copia local / modo sin conexión)
│   ├── remote/    Retrofit: MPazApi (microservicio) + DiccionarioApi (externa), DTO, errores
│   ├── repository/ un repositorio por área, con control de rol
│   └── seed/      datos ficticios iniciales
├── platform/      voz, sonido, vibración, notificaciones, PDF
├── di/            AppContainer (inyección manual)
└── ui/            pantallas y ViewModels por rol + diccionario
backend/src/main/java/cl/duoc/mpazpro/api/
├── unidad/        entidad, repositorio JPA, servicio, controlador, DTO
├── observacion/   ídem
├── comun/         manejo global de errores
└── config/        reloj y datos iniciales
```

**Stack app:** Kotlin 2.0 · Jetpack Compose · Material 3 · Navigation · Room 2.6 (KSP) · Retrofit 2.11 + Gson · OkHttp 4.12 · Coil · Coroutines/Flow.
**Stack backend:** Java 17 · Spring Boot 3.3 (Web, Data JPA, Validation) · H2 (o MySQL).


## Derechos de autor y datos

- Contenidos pedagógicos propios; los códigos de OA son referenciales.
- Definiciones e imágenes del diccionario: Wikipedia en español (CC BY-SA), citada en pantalla.
- Sin integración con el Libro de Clases ni bases institucionales.
