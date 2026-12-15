# Angelito KLK — contexto para Claude

App Android para organizar el **Angelito** (intercambio de regalos secreto, "amigo secreto") en República Dominicana.
Un admin crea un grupo, invita personas, hace el sorteo y cada miembro ve solo a quién le regala.

**Nombre:** el usuario ve **Angelito KLK** (antes Angelito RD; cambio por motivo legal, R-37). Los nombres internos
siguen con `angelitord` y no se cambian: applicationId y paquetes `com.jbncode.angelitord`, `Theme.AngelitoRD`,
`AngelitoRDTheme`, proyectos de Firebase (`angelitord-dev`, `angelitord-120de`) y sitios de Hosting. Cambiar el
applicationId crearía otra app en Google Play y Firebase. Correo de soporte: `AppInfo.SUPPORT_EMAIL`.

Toda la interfaz y los mensajes para el usuario van **en español**.

## Documentos del proyecto (leer antes de cambiar lógica)

- `docs/reglas-de-negocio.md` — reglas de negocio acordadas. Es la fuente de verdad: si el código o las reglas de Firestore no coinciden, se corrige el código.
- `docs/requisitos.md` — los 132 requisitos con ID (C-01, E-07, S-03…), estado actual, prioridad y fase. Usa los IDs en commits y PRs.
- `firestore.rules` — reglas de seguridad de Firestore. Mantenerlas en sincronía con las reglas de negocio. Se despliegan con Firebase CLI (`firebase.json`, `.firebaserc`: alias `dev` y `prod`).
- `docs/publicacion.md` — pasos exactos para publicar una versión, probar las reglas y volver atrás.

## Tecnología

- Kotlin + Jetpack Compose (Material 3), un solo `MainActivity` con Navigation Compose.
- Hilt para inyección de dependencias (`utils/FirebaseModule.kt`).
- Firebase en el plan gratis **Spark**: Auth (correo/contraseña), Firestore, Cloud Messaging (solo anuncios desde la consola), Remote Config, Crashlytics, Analytics.
- Mapas con MapLibre + OpenFreeMap (estilo en Remote Config: `map_style_url` / `map_style_url_dark`; imagen fija en caché en el detalle, búsqueda en `utils/PlaceSearch.kt`). Anuncios con AdMob (IDs de prueba en `debug`, reales en `release`, en `app/build.gradle.kts`).
- minSdk 26, targetSdk 36. Paquete: `com.jbncode.angelitord`.

## Estructura

```
app/src/main/java/com/jbncode/angelitord/
  MainActivity.kt          navegación + pantalla principal (HomeScreen, GroupCard)
  JetPackApp.kt            Application, Firebase y Remote Config
  models/                  AngelitoGroup, GroupStatus, User, EventLocation, AppSettings
  repository/              AngelitoRepository (todas las operaciones de Firestore), UnitOfWork
  viewmodel/               Auth, Group, Profile, Settings (StateFlow + sealed UiState)
  ui/screens/              una pantalla por archivo
  ui/components/           componentes reutilizables
  ui/theme/                colores, tipografía, tema
  utils/                   AngelitoAssigner (sorteo), ShareHelper, AdManager, NotificationManagerHelper, PreferencesManager
  notifications/           AngelitoFirebaseMessagingService, GroupChangesWorker (revisión periódica)
hosting/                      página de los enlaces de invitación y assetlinks.json (Firebase Hosting)
scripts/migrate-assignments/  migración de una sola vez (Node + Admin SDK, corre en la computadora)
```

Colecciones de Firestore: `angelito_groups` (con la subcolección `assignments/{giverId}` y el mapa `memberNames` uid → nombre, `""` = usuario eliminado), `users` (solo datos públicos; el correo y el token están en `users/{uid}/private/data`), `user_settings`, `invite_codes/{código}` (vista previa). Solo los miembros leen el grupo: nunca usar el ID del grupo como código de invitación.

Entrar a un grupo: la persona crea `join_requests/{uid}` (subcolección del grupo) y se agrega a `pendingRequests`; solo el admin la pasa a `members` al aceptar. Los dos cambian siempre en la misma operación, también al cancelar, rechazar, bloquear o sortear. `blocked` (uid → nombre) = no pueden volver a solicitar.

La lista de grupos y el detalle son **en vivo** (`observeUserGroups` / `observeGroup` + `stateIn(WhileSubscribed)`); en las pantallas usar `collectAsStateWithLifecycle` para que las escuchas solo existan con la pantalla visible. Para mostrar miembros usar `memberNames`, no leer `users/`.

`COMPLETED` se calcula (7 días después del evento o 60 del sorteo) en `utils/GroupLifecycle.kt` (para mostrar) y en `firestore.rules` (para permitir), o lo guarda el admin con "Marcar como completado" desde el día del evento (R-11, con `wasRevealed` y `completedAt`). Si cambia un plazo, cambiarlo en los dos. Lo mismo con las validaciones de `utils/GroupValidation.kt`.

`activeUntil` (R-48) decide si el grupo sale en Activos (consulta en vivo, `activeUntil > ahora`, máx. 50) o en Archivados
(de 10 en 10, solo al abrir la sección). Se calcula con `activeUntilFor` en `GroupLifecycle.kt` y `activeUntilOk` en
`firestore.rules`; toda escritura del admin que cambie fecha, sorteo o completado debe escribirlo. Índices en
`firestore.indexes.json`. La operación de aceptar 8 solicitudes está al límite de 1000 expresiones de las reglas:
al agregar comprobaciones al camino del admin, usar `keys` (calculado una vez en `isAdminUpdate`) y correr las pruebas.

`eventDate` es la medianoche **UTC** del día elegido: mostrarla siempre con `formatEventDate` (campos) o `formatEventDay` (tarjetas, "Mié 24 dic") y compararla con `hasEventPassed`. La hora va aparte en `eventTime` (minutos desde la medianoche, hora de RD; `formatEventTime`).

## Comandos

```
./gradlew assembleDevDebug        # compilar (sabores dev y prod)
./gradlew testDevDebugUnitTest    # pruebas unitarias
./gradlew lintDevDebug
```

## Convenciones

- El repositorio devuelve `Result<T>`; el ViewModel lo traduce a un estado de `GroupUiState`/`AuthState`, y la pantalla reacciona en un `LaunchedEffect`.
- Toda regla de negocio se valida **en dos lugares**: en el repositorio (para dar un mensaje claro) y en `firestore.rules` (para que no se pueda saltar).
- Nunca poner claves de servidor ni secretos dentro de la app.
- Seguimos en el plan Spark: no usar Cloud Functions ni nada que requiera Blaze. Cuidar la cantidad de lecturas de Firestore.
- Sin push entre usuarios: avisos dentro de la app + revisión periódica con WorkManager y notificación local. FCM solo para anuncios desde la consola (ver `docs/reglas-de-negocio.md`, sección 11).
- Los campos booleanos de los modelos que empiezan con `is` llevan `@get:PropertyName("isX") @set:PropertyName("isX")`; si no, Firestore los guarda sin el `is`.
- Textos nuevos en `res/values/strings.xml`, no escritos directamente en el código (meta UI-07).

## Errores conocidos (fase 1, prioridad alta)

1. **SD-01** Las reglas antiguas de Firestore tenían huecos graves; la versión corregida está en `firestore.rules` y falta publicarla (ver "Orden de publicación").

## Orden de publicación

Cuando un cambio toca `firestore.rules` o el modelo de datos, las versiones viejas de la app pueden dejar de funcionar. Publicar en este orden (detalle en `docs/publicacion.md`; siempre probar antes en `--project dev`):

1. **App nueva** en Google Play y subir `min_version_required` en Remote Config (la pantalla de actualización obligatoria ya existe).
2. **Reglas:** `firebase deploy --only firestore:rules --project prod`.
3. **Migración de datos**, si hace falta (por ejemplo, `scripts/migrate-assignments`: primero `npm run dry-run`, luego `npm run apply`).

## Plan por fases

1. Arreglos críticos (los de arriba + reglas de negocio documentadas). Ya hechos: M-01, SD-02, E-11, S-04, N-01, N-02, N-03, N-06, C-06 a C-09, S-03, A-01, S-12, S-13.
2. Funciones nuevas: solicitudes de entrada, código corto + enlace + QR, transferencia de admin, grupo abandonado, datos en vivo, lista de deseos, ahorro de lecturas (P-01 a P-03).
3. Diseño y tutoriales: paleta de marca, indicador de pasos, introducción inicial, consejos en contexto.
4. Documentación y calidad: README, pruebas, limpieza de código.

El detalle de cada fase está en `docs/requisitos.md`.


## Rediseño (pegar esta sección al final de CLAUDE.md y luego borrar este archivo)

- El diseño aprobado está en `docs/diseno/`. Antes de tocar una pantalla, abre su PNG en `docs/diseno/pantallas/`
  y lee sus medidas en `docs/diseno/html/`. La pantalla debe verse igual que el PNG (textos, orden, colores,
  radios, alturas, espacios). Tokens y componentes: `docs/diseno/README.md`.
- Requisitos del rediseño: `docs/requisitos-rediseno.md` (R-01 a R-26). Al terminar uno, cambia su **Estado**.
  La columna **Probado** la marca el dueño después de probar en el teléfono; tú solo la dejas en "Sin probar".
- Firebase se queda en el plan Spark: sin Cloud Functions, sin Blaze y sin lecturas extra de Firestore para cosas visuales.
- Mapa: MapLibre + OpenFreeMap (gratis, sin clave). Nunca Google Maps SDK ni servicios de pago.
- Colores siempre desde `MaterialTheme.colorScheme`. Campos de texto siempre con `AngelitoTextField`.
- Si cambias `firestore.rules`, actualiza `firestore-tests/` y `docs/reglas-de-negocio.md` y corre las pruebas.

## Pendientes (pegar al final de CLAUDE.md y borrar este archivo)

- Al terminar cada fase, lee `docs/pendientes.md` y recuérdale al dueño lo que siga sin marcar,
  sobre todo quitar el token de depuración de App Check antes de publicar.