# AngelitoRD — contexto para Claude

App Android para organizar el **Angelito** (intercambio de regalos secreto, "amigo secreto") en República Dominicana.
Un admin crea un grupo, invita personas, hace el sorteo y cada miembro ve solo a quién le regala.

Toda la interfaz y los mensajes para el usuario van **en español**.

## Documentos del proyecto (leer antes de cambiar lógica)

- `docs/reglas-de-negocio.md` — reglas de negocio acordadas. Es la fuente de verdad: si el código o las reglas de Firestore no coinciden, se corrige el código.
- `docs/requisitos.md` — los 127 requisitos con ID (C-01, E-07, S-03…), estado actual, prioridad y fase. Usa los IDs en commits y PRs.
- `firestore.rules` — reglas de seguridad de Firestore. Mantenerlas en sincronía con las reglas de negocio.

## Tecnología

- Kotlin + Jetpack Compose (Material 3), un solo `MainActivity` con Navigation Compose.
- Hilt para inyección de dependencias (`utils/FirebaseModule.kt`).
- Firebase: Auth (correo/contraseña), Firestore, Cloud Messaging, Remote Config, Crashlytics, Analytics.
- Mapas con OpenStreetMap (osmdroid). Anuncios con AdMob (IDs de prueba en `debug`, reales en `release`, en `app/build.gradle.kts`).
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
  notifications/           AngelitoFirebaseMessagingService
```

Colecciones de Firestore: `angelito_groups`, `users`, `user_settings`.

## Comandos

```
./gradlew assembleDebug        # compilar
./gradlew testDebugUnitTest    # pruebas unitarias
./gradlew lint
```

## Convenciones

- El repositorio devuelve `Result<T>`; el ViewModel lo traduce a un estado de `GroupUiState`/`AuthState`, y la pantalla reacciona en un `LaunchedEffect`.
- Toda regla de negocio se valida **en dos lugares**: en el repositorio (para dar un mensaje claro) y en `firestore.rules` (para que no se pueda saltar).
- Nunca poner claves de servidor ni secretos dentro de la app. Las notificaciones push se envían desde Cloud Functions (API HTTP v1).
- Los campos booleanos de los modelos que empiezan con `is` llevan `@get:PropertyName("isX") @set:PropertyName("isX")`; si no, Firestore los guarda sin el `is`.
- Textos nuevos en `res/values/strings.xml`, no escritos directamente en el código (meta UI-07).

## Errores conocidos (fase 1, prioridad alta)

1. **S-03** El mapa completo del sorteo (`assignments`) está en el documento del grupo: cualquiera con el ID puede verlo. Mover a `angelito_groups/{id}/assignments/{giverId}`.
2. **E-11** `addMemberToGroup` no revisa si ya hubo sorteo y regresa el grupo a `READY`, rompiendo el sorteo.
3. **M-01 / SD-02** El bloqueo probablemente no funciona: el modelo guarda `locked` y `toggleGroupLock` escribe `isLocked`.
4. **N-01 / N-02 / N-03** Notificaciones: usan la API antigua de FCM (apagada), la notificación en primer plano está comentada y nunca se pide el permiso en Android 13+.
5. **C-06** Eliminar cuenta no borra el usuario de Firebase Auth y falla al borrar `user_settings`.
6. **SD-01** Las reglas antiguas de Firestore tenían huecos graves; la versión corregida está en `firestore.rules`.

## Plan por fases

1. Arreglos críticos (los de arriba + reglas de negocio documentadas).
2. Funciones nuevas: solicitudes de entrada, código corto + enlace + QR, transferencia de admin, grupo abandonado, datos en vivo, lista de deseos.
3. Diseño y tutoriales: paleta de marca, indicador de pasos, introducción inicial, consejos en contexto.
4. Documentación y calidad: README, pruebas, limpieza de código.

El detalle de cada fase está en `docs/requisitos.md`.
