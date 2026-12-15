# Publicar una versión — Angelito KLK

Guía para publicar la versión que incluye los arreglos de la fase 1 (S-03 asignaciones privadas, E-11, S-04, S-12, C-06 a C-08, N-01 a N-06 y las reglas nuevas de Firestore).

**El orden importa.** Las reglas nuevas rechazan la forma en que las versiones viejas de la app hacen el sorteo (escribían el mapa `assignments` en el grupo). Si se publican las reglas antes de que todos tengan la app nueva, a quien tenga la versión vieja le falla el sorteo.

**Y al revés (desde P-01):** la app nueva usa solicitudes de entrada (E-07) y escribe `memberNames` al salir y cambiar de nombre, y las reglas **viejas** lo rechazan. Entre el paso 2 (app nueva en Google Play) y el paso 4 (reglas), a quien ya tenga la app nueva le falla solicitar entrada a un grupo, salir o cambiar de nombre. Mantén esa ventana lo más corta posible: haz los pasos 3 y 4 el mismo día en que la versión llegue al 100 %.

**Códigos de invitación (E-02):** con las reglas nuevas, el grupo solo lo leen sus miembros. Las invitaciones viejas (con el ID del grupo) dejan de servir, y las versiones viejas de la app ya no pueden unirse. Los grupos viejos reciben su código cuando el admin los abre con la app nueva; hasta entonces nadie puede unirse a ellos. Conviene avisar a los admins que abran sus grupos y compartan el código nuevo.

## Versión con Activos y Archivados (`activeUntil`) [R-48]

La app nueva pide solo los grupos con `activeUntil` (Activos y Archivados). Un grupo **sin** el campo no le aparece a nadie con la app nueva, y las reglas nuevas exigen el campo al crear, sortear, disolver, completar y editar la fecha (las versiones viejas no lo escriben). Por eso, en este orden:

1. **Script en dev y prueba.** En `scripts/backfill-active-until` (misma clave y forma que `migrate-assignments`, ver paso 5.1):
   ```
   npm install
   npm run dry-run                              # muestra el proyecto y cuenta; no cambia nada
   npm run apply -- --project angelitord-dev
   ```
   Despliega en dev las reglas y los índices: `firebase deploy --only firestore:rules,firestore:indexes --project dev` (los índices tardan unos minutos en quedar "Habilitado" en la consola; mientras tanto la consulta falla). Prueba con la app `devDebug`: Activos en vivo, abrir Archivados (10 y "Ver más"), buscar, archivar un grupo vencido, crear, sortear, disolver y completar.
2. **Script en prod antes de publicar la app:** `npm run dry-run` y luego `npm run apply -- --project angelitord-120de`. Despliega **solo los índices** en prod: `firebase deploy --only firestore:indexes --project prod` (las reglas todavía no). Las versiones viejas ignoran el campo nuevo.
3. **Publicar la app** y subir `min_version_required` (pasos 1 a 3 de abajo).
4. **Reglas en prod:** `firebase deploy --only firestore:rules --project prod` (paso 4).
5. **Correr el script otra vez en prod** (`npm run apply -- --project angelitord-120de`): completa los grupos que crearon las versiones viejas entre el paso 2 y el 4. Se puede repetir: los que ya tienen `activeUntil` no se tocan.

Pruebas: `cd firestore-tests && npm test` corre las reglas (`active-until.test.js`) y el script contra el emulador (`scripts.test.js`).

---

| Paso | Qué | Dónde |
|---|---|---|
| 0 | Preparar herramientas y probar en **dev** | Tu computadora + proyecto `angelitord-dev` |
| 1 | Subir `versionCode` / `versionName` | `app/build.gradle.kts` |
| 2 | Publicar en Google Play | Play Console |
| 3 | Subir `min_version_required` | Remote Config (proyecto **prod**) |
| 4 | Desplegar las reglas | Firebase CLI (proyecto **prod**) |
| 5 | Ejecutar `scripts/migrate-assignments` | Tu computadora |
| 6 | Borrar la clave de la cuenta de servicio | Tu computadora + Google Cloud |

Proyectos de Firebase (en `.firebaserc`):

| Alias | Proyecto | Lo usa |
|---|---|---|
| `dev` (por defecto) | `angelitord-dev` | Sabor `dev` (`com.jbncode.angelitord.dev`) |
| `prod` | `angelitord-120de` | Sabor `prod` (`com.jbncode.angelitord`), la app de Google Play |

> Siempre escribe `--project dev` o `--project prod` en los comandos. Así nunca se despliega al proyecto equivocado por accidente.

---

## Paso 0 — Preparar y probar en dev

### 0.1 Herramientas

Necesitas Node.js (`node --version`). Si no está instalado: `winget install OpenJS.NodeJS.LTS` y abre otra terminal.

```powershell
npx -y firebase-tools@latest --version      # comprobar que funciona
npx -y firebase-tools@latest login          # iniciar sesión con la cuenta dueña del proyecto
```

En los comandos de abajo, `firebase` significa `npx -y firebase-tools@latest`. Si prefieres instalarlo una vez: `npm install -g firebase-tools`.

### 0.2 Desplegar las reglas en dev

Desde la carpeta raíz del proyecto:

```powershell
firebase deploy --only firestore:rules --project dev
```

Con `--only firestore:rules` no se despliega nada más (Hosting va aparte, en 0.5).

### 0.3 Probar las reglas en el Rules Playground (dev)

Consola de Firebase → proyecto **angelitord-dev** → **Firestore Database** → pestaña **Reglas** → botón **Área de pruebas de reglas** (*Rules Playground*).

El área de pruebas usa los **datos reales** del proyecto (las reglas leen el grupo con `get()`). Antes de probar:

1. Con la app **dev**, crea un grupo con 3 cuentas de prueba (A = admin, B y C) y haz el sorteo.
2. Copia el ID del grupo (`G`) y los UID de A y B (Consola → Authentication).

Para cada prueba, elige el tipo de operación, escribe la ruta, activa **Autenticado** con el UID indicado y toca **Ejecutar**:

| # | Operación | Ruta | Usuario | Resultado esperado |
|---|---|---|---|---|
| 1 | get | `/angelito_groups/G/assignments/UID_A` | A | ✅ Permitido (su propia asignación) |
| 2 | get | `/angelito_groups/G/assignments/UID_A` | B | ❌ Denegado (no es la suya) |
| 3 | get | `/angelito_groups/G/assignments/UID_A` | sin autenticar | ❌ Denegado |
| 4 | list | `/angelito_groups/G/assignments` | A | ❌ Denegado (el grupo no está en `REVEALED`) |
| 5 | create | `/angelito_groups/G/assignments/UID_A` con `{"receiverId": "UID_B"}` | A | ❌ Denegado (no es parte de un sorteo) |
| 6 | update | `/angelito_groups/G` con `assignments: {"x": "y"}` | A | ❌ Denegado (el mapa no se puede volver a escribir) |
| 7 | update | `/angelito_groups/G` cambiando `status` a `READY` | B | ❌ Denegado (no es admin) |
| 8 | update | `/angelito_groups/G` agregando un UID nuevo a `members` | A | ❌ Denegado (ya hay sorteo) |

En **update**, el área de pruebas pide el documento completo como quedaría. Copia el documento actual del grupo desde la pestaña **Datos** y cambia solo el campo de la prueba.

El sorteo, disolverlo y eliminar un grupo escriben varios documentos a la vez (usan `getAfter`), y eso **no se puede simular** en el área de pruebas. Pruébalos con la app **dev** (`devDebug` o `devRelease`):

- [ ] Hacer el sorteo con 3 o más miembros: cada uno ve **solo** su angelito.
- [ ] El grupo queda bloqueado y aparece "¡Ya se hizo el sorteo! Mira tu angelito"; al ver el angelito, el aviso desaparece.
- [ ] Disolver el sorteo: aparece "El grupo sigue bloqueado…", y con un "Usuario eliminado" en el grupo, se le quita.
- [ ] Eliminar un grupo sorteado.
- [ ] Pasar la administración, y salir siendo admin: antes del sorteo, después del sorteo y cuando no queda nadie más.
- [ ] Crear una cuenta, entrar con una cuenta vieja y entrar con Google: en la consola, `users/{uid}` no tiene correo ni token, y `private/data` sí.
- [ ] Eliminar una cuenta de Google: pide elegir la cuenta, no la contraseña.
- [ ] Tocar la notificación de un grupo: se abre ese grupo.
- [ ] Escribir la lista de deseos: quien le regala la ve junto a su angelito. Salir del grupo y expulsar a alguien que tiene lista escrita.
- [ ] Ver mi angelito con otra cuenta y luego disolver: el admin ve cuántos lo vieron. Con la fecha del evento de hace dos días, ya no puede disolver.
- [ ] Cambiar la fecha después del sorteo, y eliminar un grupo: los miembros ven el aviso. A quien sale por su cuenta no le aparece.
- [ ] Grupo completado: en un grupo sorteado, pon la fecha del evento 8 días atrás (consola → `eventDate`, en milisegundos). Un miembro debe poder salir y ocultarlo. Con la fecha de ayer, no debe poder salir.
- [ ] Reclamar administración: con el admin activo da error. Pon su `lastActiveAt` 31 días atrás en la consola: un miembro debe poder reclamar, pero solo si el evento no ha pasado.
- [ ] Eliminar la cuenta de un admin con otros miembros: la administración pasa al siguiente.
- [ ] Solicitar entrada con el código: aparece "Esperando aprobación" y el admin ve el contador. Probar aceptar, aceptar todas, rechazar, cancelar y volver a solicitar.
- [ ] "Rechazar y bloquear" y expulsar: esa persona ya no puede solicitar hasta que se desbloquee.
- [ ] Bloquear el grupo y sortear con solicitudes pendientes: se cancelan.
- [ ] Solicitar entrada a un grupo sorteado o bloqueado, o con un código viejo: da error.
- [ ] Un grupo con 20 o más miembros también se puede sortear (para comprobar el límite de lecturas de las reglas por transacción).

Si algo falla, **no sigas**: corrige, vuelve a desplegar en dev y repite.

### 0.4 Probar la migración en dev (recomendado)

Haz el paso 5 completo contra **angelitord-dev**, con una clave de cuenta de servicio de **dev**. Así ves la salida real antes de tocar prod.

---

### 0.5 Enlaces de invitación: Firebase Hosting [E-03, R-38]

La página, `assetlinks.json`, la política, los términos y la página de los correos (`auth/action`) están en `hosting/`. Hazlo **antes** de publicar la app (paso 2), porque Android verifica el dominio al instalarla.

**a) Dominios** (ya hecho, pasos en `docs/dominio.md`):

| | Sitio de Hosting | Dominio propio (enlaces nuevos) | También responde |
| --- | --- | --- | --- |
| prod | `angelitord-120de` | `angelitoklk.com` | `angelitord-120de.web.app` |
| dev | `angelitord-dev` | `dev.angelitoklk.com` | `angelitord-dev.web.app` (host viejo, sigue en el manifiesto de dev) |

Los dos dominios de cada proyecto sirven los mismos archivos, así que un solo `assetlinks.json` vale para ambos. El host de los enlaces sale de `app/build.gradle.kts` (`inviteHost`, y `inviteHostOld` para el viejo). En prod no hay host viejo: el sitio `angelitord` nunca existió.

Páginas (con `cleanUrls` en `firebase.json`, `/privacidad.html` redirige a `/privacidad`):

- Política de privacidad (la que va en Google Play): `https://angelitoklk.com/privacidad`
- Términos: `https://angelitoklk.com/terminos`
- Acciones de los correos: `https://angelitoklk.com/auth/action` (dev: `https://dev.angelitoklk.com/auth/action`)

**b) Huella SHA-256 de Google Play:** Play Console → Angelito KLK → **Configuración → Integridad de la app → Firma de apps** (también sirve el buscador de la consola). Copia la huella **SHA-256** del **certificado de la clave de firma de la app**, no la de la clave de subida. En `hosting/.well-known/assetlinks.json`, primer bloque (`"package_name": "com.jbncode.angelitord"`), reemplaza con ella la línea de ceros `00:00:…:00` dentro de `sha256_cert_fingerprints`. Luego despliega Hosting en prod (paso c). Si también quieres probar enlaces con un APK de release firmado por ti, agrega la huella de la clave de subida como segunda línea de esa lista.

La otra huella es la de depuración de esta computadora, para probar la app dev. En otra computadora cambia. Para verla:

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" "-J-Duser.language=en" -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android
```

**c) Desplegar:**

```powershell
firebase deploy --only hosting --project dev
firebase deploy --only hosting --project prod
```

**d) Comprobar:**

- `https://angelitoklk.com/.well-known/assetlinks.json` (y `https://dev.angelitoklk.com/...`) muestra el archivo con tu huella.
- `https://angelitoklk.com/j/K7PQX4` muestra el código y el botón de Google Play.
- `https://angelitoklk.com/privacidad`, `/terminos` y `/auth/action` abren (sin dominio conectado, prueba lo mismo en `https://angelitord-120de.web.app/...`).
- Con la app instalada (para dev, agrega `.dev` al paquete), el dominio debe salir como `verified`:

```powershell
adb shell pm verify-app-links --re-verify com.jbncode.angelitord
adb shell pm get-app-links com.jbncode.angelitord
```

La versión de prod tiene que estar instalada **desde Google Play**: una instalada desde Android Studio lleva otra firma y no se verifica.

---

### 0.6 Iniciar sesión con Google [C-11]

En cada proyecto (`dev` y `prod`), en la consola de Firebase:

1. **Authentication → Método de acceso → Google → Habilitar.**
2. **Configuración del proyecto → Tus apps →** la app de Android **→ Agregar huella digital.** Agrega las SHA-1:
   - **dev:** la de depuración de cada computadora. La muestra el comando de `keytool` del paso 0.5, en la línea `SHA1`.
   - **prod:** la del **certificado de la clave de firma de la app**, en la misma página de Play Console donde está la SHA-256 (paso 0.5).
3. Descarga el `google-services.json` nuevo y reemplaza el de `app/src/dev` o `app/src/prod`.

Si el botón "Continuar con Google" no aparece, el archivo todavía no trae el cliente web: revisa el paso 1 y descárgalo otra vez.

### 0.7 App Check (primero solo monitoreo) [SD-06]

La app ya pide tokens de App Check: Play Integrity en las versiones de Google Play y el proveedor de depuración en `devDebug`. **Mientras no se haga obligatorio en la consola, no bloquea a nadie:** solo se mide.

**Registrar la app** (en `dev` y en `prod`): Consola de Firebase → **App Check** → pestaña **Apps** → la app de Android → **Play Integrity** → pega la **SHA-256 del certificado de la clave de firma de la app** (Play Console → Configuración → Integridad de la app; la misma del paso 0.5) → Guardar.

**Token de depuración (dev):** corre `devDebug` en el emulador o en tu teléfono y busca en Logcat `Enter this debug secret into the allow list`. Copia el token → App Check → Apps → la app `.dev` → ⋮ → **Administrar tokens de depuración** → Agregar. Uno por teléfono o emulador. No lo subas a git.

**Ver las métricas:** App Check → pestaña **APIs** → **Cloud Firestore** (y Authentication). La gráfica separa las solicitudes en:
- **Verificadas:** vienen de tu app con un token válido.
- **Desactualizadas:** de versiones de la app sin App Check (las anteriores a esta). Bajan a medida que la gente actualiza.
- **De origen desconocido:** sin token. Pueden ser apps modificadas o scripts, pero también teléfonos sin Google Play o versiones instaladas fuera de Play.
- **No válidas:** con un token falso o vencido.

**Cuándo hacerlo obligatorio** (botón **Aplicar** en cada API), cuando se cumpla todo esto:
1. Ya pasaste `min_version_required` a una versión con App Check (paso 3), y las **desactualizadas** son casi cero.
2. Las **verificadas** son al menos el 98–99 % durante una o dos semanas. Lo que quede afuera son personas reales que perderían el acceso.
3. Probaste `devRelease` desde la prueba interna de Play y `devDebug` con el token, y en dev **ya era obligatorio** sin problemas.

Orden recomendado: primero **dev** (y prueba todo), después **prod**, Firestore y luego Authentication. Para volver atrás, en la misma pantalla toca **No aplicar**: el efecto es inmediato.

### 0.8 App Check obligatorio en prod (después de publicar) [R-42]

Esto se hace **después** del paso 3 de esta guía, cuando la versión con App Check ya está al 100 % en Google Play y `min_version_required` ya la exige. Mientras no se aplica, cualquier script con la configuración pública del proyecto puede leer y escribir lo que las reglas le permitan a su cuenta (ver `docs/seguridad.md`).

1. **Espera las métricas** (Consola de Firebase → proyecto **angelitord-120de** → App Check → **APIs** → **Cloud Firestore**, últimos 7 días):
   - **Verificadas:** 98–99 % o más durante una o dos semanas.
   - **Desactualizadas:** casi 0 (ya nadie usa versiones sin App Check).
   - **De origen desconocido / no válidas:** pocas y sin crecer. Si son muchas y suben de golpe, puede ser un ataque: aplicar antes es razonable (`docs/seguridad.md`, 3.1).
2. **Cloud Firestore → Aplicar.** Confirma. Desde ese momento Firestore rechaza toda solicitud sin un token válido de App Check.
3. **Prueba enseguida** con la app de Google Play en tu teléfono: abrir Mis grupos, abrir un grupo, guardar la lista de deseos. Si algo da "permiso denegado", toca **No aplicar** (efecto inmediato) y revisa que la SHA-256 registrada en App Check sea la de la **clave de firma de la app** de Play Console.
4. **Authentication:** la app inicia sesión con el SDK de Android (que ya manda el token). La página `angelitoklk.com/auth/action` (verificar correo, restablecer contraseña) usa Authentication **desde la web**, y la web **no tiene proveedor de App Check** (haría falta reCAPTCHA Enterprise). Por eso:
   - **No apliques** App Check en Authentication mientras `/auth/action` siga sin proveedor: dejaría de funcionar el botón de los correos.
   - Si un día se agrega reCAPTCHA Enterprise a `hosting/auth/action.js` (App Check → Apps → agregar la app web), mira primero sus métricas una semana y después **Authentication → Aplicar**, con la misma prueba del paso 3 más un correo de "Olvidé mi contraseña".
5. Anota la fecha en `docs/requisitos-rediseno.md` (R-42) y en `docs/pendientes.md`.

En **dev** el orden es el mismo, pero antes: registra el token de depuración de cada teléfono y emulador (0.7) o la app `devDebug` dejará de funcionar.

---

## Paso 1 — Subir versionCode y versionName

En `app/build.gradle.kts`, dentro de `defaultConfig`:

```kotlin
versionCode = 3          // antes 2; siempre +1, Google Play no acepta repetidos
versionName = "1.1.0"    // antes "1.0.1"
```

- `versionName` también llega a la pantalla Acerca de y a la revisión de actualización obligatoria (`app_version_name`). Usa **solo números y puntos** (por ejemplo, `1.1.0`): `VersionUtils` compara número por número.
- Anota el `versionName`: es el valor que irá en `min_version_required` en el paso 3.
- Haz commit: `chore: versión 1.1.0 (3)`.

## Paso 2 — Publicar en Google Play

1. Android Studio → **Build → Generate Signed App Bundle / APK…** → **Android App Bundle** → variante **prodRelease** → firma con tu clave de subida de siempre.
2. Play Console → Angelito KLK → **Prueba → Prueba interna** → crea una versión nueva con el `.aab` de `app/prod/release/`.
3. Instálala desde la prueba interna y repite la lista de pruebas del paso 0.3, ahora en **prod**. Las reglas de prod siguen siendo las viejas, y la app nueva debe funcionar igual.
4. **Producción → Crear versión** → misma app → notas de la versión en español.
5. Recomendado: lanzamiento **escalonado** (por ejemplo 20 %) y revisar Crashlytics 1 o 2 días antes de subir al 100 %.
6. Espera a que esté **aprobada y al 100 %** antes del paso 3.

## Paso 3 — Subir min_version_required en Remote Config

> Hazlo solo cuando la versión nueva ya se pueda descargar de Google Play. Si no, la app pide actualizar a una versión que todavía no existe.

1. Consola de Firebase → proyecto **angelitord-120de** (prod) → **Remote Config**.
2. Edita el parámetro `min_version_required` → valor `1.1.0` (el `versionName` del paso 1) → **Guardar** → **Publicar cambios**.
3. Los usuarios con una versión anterior ven la pantalla de actualización obligatoria la próxima vez que la app consulte Remote Config. En `release`, la app consulta como máximo una vez por hora (CF-04), así que todos lo verán en pocas horas.
4. Espera unas horas (idealmente un día) para que la mayoría actualice. Revisa en Play Console → **Estadísticas** cuántos siguen en versiones viejas.

## Paso 4 — Desplegar las reglas en prod

```powershell
firebase deploy --only firestore:rules --project prod
```

- La salida debe terminar en `Deploy complete!`.
- Comprueba en la consola (proyecto prod → Firestore → **Reglas**) que la versión publicada es la nueva y tiene la fecha de hoy.
- Si quieres, repite en prod las pruebas de solo lectura del área de pruebas (1 a 4), con un grupo real tuyo.

Desde aquí y **hasta terminar el paso 5**, los grupos que se sortearon antes de esta versión muestran "No tienes asignación en este grupo". Haz el paso 5 enseguida.

## Paso 5 — Ejecutar la migración de asignaciones

Mueve el mapa `assignments` de los grupos sorteados antes del cambio a la subcolección y lo borra del grupo. Corre en tu computadora con el Admin SDK, y funciona en el plan Spark.

### 5.1 Clave de cuenta de servicio (prod)

1. Consola de Firebase → proyecto **angelitord-120de** → ⚙️ **Configuración del proyecto** → **Cuentas de servicio** → **Generar nueva clave privada**.
2. Guárdala **fuera del repositorio**, por ejemplo en `C:\claves\angelitord-prod.json`.
3. Esta clave da acceso total al proyecto: no la compartas, no la subas a git y no la pegues en chats.

### 5.2 Ejecutar

```powershell
cd scripts\migrate-assignments
npm install
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\claves\angelitord-prod.json"

npm run dry-run                                 # muestra el proyecto y lo que haría
npm run apply -- --project angelitord-120de     # aplica los cambios
```

- Todos los scripts muestran primero **a qué proyecto se conectan** (y con qué clave). Revísalo antes de seguir.
- Para aplicar hay que escribir `--project <id>`, y tiene que ser el mismo proyecto de la clave. Si no coincide, el script se detiene sin cambiar nada.

- `apply` guarda primero una copia de seguridad (`backup-assignments-<fecha>.json`, en `.gitignore`). **Guárdala** hasta confirmar que todo funciona: tiene los sorteos completos, así que trátala como la clave.
- Si un grupo dice "el sorteo guardado no es válido", se migra igual. Revísalo a mano en la consola.
- Se puede volver a correr sin problema: los grupos ya migrados no tienen el campo.

Después, con la misma clave, quita el correo y el token de los perfiles públicos de quienes no han abierto la versión nueva [SD-05]:

```powershell
npm run private-dry-run
npm run private-apply -- --project angelitord-120de
```

### 5.3 Comprobar

- Abre en la app un grupo que se sorteó **antes** de esta versión: cada miembro ve su angelito.
- En la consola, ese grupo ya no tiene el campo `assignments` y tiene la subcolección `assignments`.

## Paso 6 — Borrar la clave de la cuenta de servicio

1. Cierra la terminal (así se borra `$env:GOOGLE_APPLICATION_CREDENTIALS`) o ejecuta `Remove-Item Env:GOOGLE_APPLICATION_CREDENTIALS`.
2. Borra el archivo: `Remove-Item C:\claves\angelitord-prod.json` y vacía la papelera.
3. **Revoca la clave**, porque borrar el archivo no la desactiva:
   Consola de Firebase → Configuración del proyecto → **Cuentas de servicio** → **Administrar los permisos de la cuenta de servicio** (abre Google Cloud) → cuenta `firebase-adminsdk-…` → pestaña **Claves** → borra la clave que creaste hoy (fíjate en la fecha).
4. Cuando todo funcione unos días, borra también `backup-assignments-*.json`.
5. Si probaste en dev (paso 0.4), haz lo mismo con la clave de dev.

---

## Volver atrás si algo falla

### Falla la app nueva (errores, cierres)

- Play Console → Producción → **Detener el lanzamiento** (si es escalonado). Así deja de llegar a más personas.
- Google Play no deja bajar de versión a quien ya actualizó. Corrige el error y publica `versionCode` 4 con la corrección.
- Si ya subiste `min_version_required` (paso 3), **no lo bajes** si las reglas nuevas ya están publicadas: las versiones viejas no pueden sortear con ellas.

### Fallan las reglas (permiso denegado donde no debería)

- La forma más rápida: Consola → proyecto prod → Firestore → **Reglas** → historial de versiones (a la izquierda) → elige la versión anterior → **Publicar**.
- O con la CLI, desde un commit anterior:

  ```powershell
  git checkout <commit-anterior> -- firestore.rules     # trae la versión vieja del archivo
  firebase deploy --only firestore:rules --project prod
  git checkout HEAD -- firestore.rules                  # deja el archivo como estaba
  ```
- **Ojo:** las reglas viejas no conocen la subcolección `assignments`. Con ellas, la app nueva **no puede sortear ni ver el angelito**. Es una medida de emergencia: corrige `firestore.rules`, pruébala en dev (paso 0) y vuelve a desplegarla lo antes posible.

### Hay que deshacer la migración

Solo hace falta si se vuelve a la app vieja **y** a las reglas viejas, que leen el mapa del grupo.

```powershell
cd scripts\migrate-assignments
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\claves\angelitord-prod.json"   # clave nueva si ya borraste la anterior
node restore.js backup-assignments-<fecha>.json           # revisar
node restore.js backup-assignments-<fecha>.json --apply --project angelitord-120de   # aplicar
```

- Vuelve a poner el mapa en cada grupo y no borra la subcolección.
- Restaurar **vuelve a dejar los sorteos visibles** para cualquiera con el ID del grupo. Úsalo solo si es necesario y justo después de migrar: los grupos que se disolvieron o se sortearon de nuevo después tendrían un mapa viejo.
- Después, repite el paso 6 con esa clave.

---

## Lista rápida

- [ ] Reglas desplegadas y probadas en **dev** (paso 0)
- [ ] `activeUntil` [R-48]: script e índices en dev y prueba → script e índices en prod → app y `min_version_required` → reglas → script otra vez (sección de arriba)
- [ ] Huella de Google Play en `assetlinks.json` y Hosting desplegado en **prod** (paso 0.5)
- [ ] `versionCode` / `versionName` subidos y en commit (paso 1)
- [ ] Versión en Google Play aprobada y al 100 % (paso 2)
- [ ] `min_version_required` publicado en Remote Config de **prod** (paso 3)
- [ ] `firebase deploy --only firestore:rules --project prod` (paso 4)
- [ ] `npm run dry-run`, luego `npm run apply -- --project angelitord-120de` con la clave de prod (paso 5)
- [ ] Después de publicar: App Check **Aplicar** en Cloud Firestore de prod (0.8). Authentication no, mientras `/auth/action` no tenga proveedor web
- [ ] App Check registrado y en **monitoreo** en dev y prod; obligatorio solo cuando las métricas lo permitan (paso 0.7)
- [ ] Clave borrada **y revocada**; copia de seguridad guardada en un lugar seguro (paso 6)
- [ ] Marcar en `docs/requisitos.md` lo que quedó publicado (SD-01, SD-04)
