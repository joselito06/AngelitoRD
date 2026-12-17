# Reglas de negocio — Angelito KLK

Estas son las reglas acordadas para la app. Si el código o `firestore.rules` no coinciden con este documento, se corrige el código.
Los IDs entre corchetes (ej. [E-07]) corresponden a `docs/requisitos.md`.

Leyenda: ✅ ya funciona así · 🔧 existe pero hay que corregirlo · 🆕 por implementar.

---

## 1. Roles

| Rol | Quién es |
|---|---|
| **Admin** | Quien crea el grupo, o quien recibe la administración. Hay exactamente un admin por grupo. |
| **Miembro / invitado** | Cualquier otra persona dentro del grupo. |
| **Solicitante** | Persona que pidió entrar y todavía no ha sido aceptada. No es miembro. |

## 2. Estados del grupo

| Estado | Significado | Cómo se llega |
|---|---|---|
| `PENDING` | Esperando miembros (menos de 3) | Al crear el grupo, o si quedan menos de 3 |
| `READY` | Listo para sortear (3 o más) | Automático al llegar a 3 miembros |
| `ASSIGNED` | Sorteo hecho | El admin realiza el sorteo |
| `REVEALED` | Se reveló quién le regaló a quién | ✅ El admin lo activa desde el día del evento (sección 9.4) [V-02] |
| `COMPLETED` | Evento terminado | ✅ Automático en grupos sorteados (sección 7, A y B): lo calcula la app, no se guarda [V-03]. ✅ O lo marca el admin con "Marcar como completado" desde el día del evento: entonces sí se guarda [R-11] |

"Grupo abierto" = estado `PENDING` o `READY` **y** no bloqueado.

**Marcar como completado** [R-11]:
1. ✅ Solo el admin, con el grupo `ASSIGNED` o `REVEALED`, con fecha del evento y desde que empieza ese día en la zona del grupo (igual que revelar, R-33). Las reglas lo revisan con la hora del servidor (`isMarkingCompleted`).
2. ✅ Se guarda `status: COMPLETED`, `completedAt` (hora del servidor) y `wasRevealed` (si ya estaba revelado). No cambia nada más en la misma escritura.
3. ✅ No se puede deshacer: un grupo `COMPLETED` no vuelve a otro estado, y nadie cambia `wasRevealed` ni `completedAt` después (`completedOk`). Al crear un grupo los dos van vacíos.
4. ✅ Pasa a Archivados y cualquier miembro puede salir, igual que con los 7 días (sección 7).
5. ✅ Si se completó después de revelar (`wasRevealed: true`), todos siguen viendo quién le regaló a quién. Si se completó sin revelar, cada uno sigue viendo solo su propia asignación: las reglas no dejan decir `wasRevealed: true` si no estaba revelado.
6. ✅ **Repetir el próximo año** (solo el admin, grupo completado): crea un grupo nuevo con el mismo nombre (con el año siguiente si lo tenía), presupuesto, moneda, hora, descripción y lugar, y la fecha un año después. **Sin miembros:** cada uno vuelve a entrar con el código nuevo y el admin acepta (E-07); nadie se agrega a un grupo sin pedirlo.

**Activos y archivados [R-48]:** cada grupo guarda `activeUntil` (fecha y hora) = hasta cuándo sale en **Activos**; después sale en **Archivados**.
1. ✅ Cálculo (igual en `activeUntilFor`, `utils/GroupLifecycle.kt`, y en `activeUntilOk`, `firestore.rules`):
   - `status` COMPLETED (lo marcó el admin): `completedAt`;
   - con `eventDate`: `eventDate` + 7 días, sorteado o no (igual que el completado automático de la sección 7);
   - sin `eventDate` y sorteado: `drawnAt` + 60 días (sin `drawnAt`, la fecha base 1/1/2027);
   - sin `eventDate` y sin sortear: la última edición del admin + 365 días.
2. ✅ Lo escribe el admin al crear, editar (si cambia la fecha, o si no tiene fecha ni sorteo), sortear, disolver, completar y repetir el próximo año. En esas escrituras las reglas exigen el valor calculado. Cuando depende de la hora de la escritura (crear o editar sin fecha, sortear sin fecha) se compara con la hora del servidor **con un margen de 24 h**: el teléfono no puede escribir "hora del servidor + 365 días" (la app usa la hora de la red cuando la tiene, `AdClock`). En los demás cambios del admin el valor no cambia (`activeUntilAdminOk`). Sortear y disolver siempre cambian `drawnAt`, y completar cambia `completedAt`: con eso basta para saber cuándo recalcularlo.
3. ✅ **Archivar ya:** cualquier miembro puede bajarlo a la hora del servidor, nunca subirlo, solo si el grupo ya está completado o vencido sin sortear (pasó el día del evento sin sorteo) y todavía sale en Activos (`isArchivingGroup`). No cambia nada más. En la app, debajo de la tarjeta: "Este grupo ya terminó · Archivar". Cambia para todos los miembros.
4. ✅ **Mis grupos** (plan Spark, pocas lecturas): Activos = `members array-contains uid` y `activeUntil > ahora`, ordenado por `activeUntil`, máximo 50, en vivo. Archivados = `activeUntil <= ahora`, del más reciente al más viejo, de 10 en 10 con "Ver más", lectura única (primero la caché del teléfono y solo si no trae la página completa, el servidor), y **solo cuando la persona abre la sección**. Índices en `firestore.indexes.json`. Un grupo que vence con la lista abierta pasa a Archivados sin otra consulta. Etiquetas: "Completado" (sorteado) o "Vencido sin sortear".
5. ✅ La revisión periódica (`GroupChangesWorker`) lee solo los activos (misma consulta, del servidor, máximo 50). Los grupos que pasan a Archivados cuestan 1 lectura una sola vez (para saber que no se eliminaron, G-07).
6. ✅ Grupos viejos sin `activeUntil` no salen en ninguna consulta: `scripts/backfill-active-until` lo calcula (ver `docs/publicacion.md`).
7. ✅ Buscador (con 5 grupos o más): filtra por nombre del grupo y de los miembros entre lo ya cargado, sin consultas. Si no está entre los archivados cargados, sugiere "Ver más". Abierto o cerrado de cada sección: en el teléfono (DataStore).

**Grupos que puedo organizar [R-47]:** 3 grupos **activos** a la vez gratis (Remote Config `free_active_groups`). Al tocar "Crear grupo" con 3 o más activos donde soy admin (de la lista en vivo, sin lecturas), antes del formulario sale la hoja "Ya organizas 3 grupos activos. Mira un video corto para crear uno más" (Ver video / Cancelar).
1. ✅ 1 video = 1 grupo: el 4.º pide uno, el 5.º otro. Si cierra el video antes de terminar, no se abre el formulario.
2. ✅ Si sale del formulario sin crear el grupo, el video ganado queda guardado en el teléfono (DataStore "ads") y sirve para el próximo grupo.
3. ✅ No cuentan: unirse a grupos de otros, los archivados (R-48) y "Repetir el próximo año" (no pide video).
4. ✅ Sin video disponible (sin conexión, sin consentimiento, sin anuncios o sin bloque de AdMob), el grupo se crea igual y se registra `rewarded_unavailable`.
5. ✅ Se pide aunque tenga tiempo "sin anuncios" (R-46): es un límite de uso, no un anuncio normal, y la hoja lo dice.
6. Solo en la app (no en `firestore.rules`): es un límite de uso con anuncios, no de seguridad. El tope de seguridad sigue siendo 20 grupos creados cada 30 días (R-42).

**Hora del evento:** `eventTime` = minutos desde la medianoche, en la zona del grupo (0 a 1439), opcional. Va aparte de `eventDate` (que sigue siendo la medianoche UTC del día). Las reglas solo aceptan un número entero en ese rango o nada (`isEventTimeOk`).

**Zona horaria del evento [R-33]:** cada grupo usa la zona de su evento, sin que nadie configure nada.
- Al crear el grupo o cambiar la fecha se guardan `timeZone` (zona IANA del teléfono del admin, por ejemplo `"America/Santo_Domingo"`) y `utcOffsetMinutes` (la diferencia con UTC de esa zona **en la fecha del evento**, con horario de verano: -240 en RD, 60 en Madrid en invierno y 120 en verano, -300 en Nueva York en invierno). En el formulario, debajo de la fecha, sale "Hora de Santo Domingo" con **Cambiar** para elegir otra zona.
- **Inicio del día del evento** = `eventDate - utcOffsetMinutes × 60000`; **fin** = inicio + 24 h. Con eso se decide revelar y completar (desde el inicio), disolver y reclamar la administración (hasta el fin), la fecha válida al crear o editar y los recordatorios (9:00 en la zona del grupo).
- **Grupos viejos** sin los campos: se toman como RD (-240), que da lo mismo de antes (inicio = `eventDate` + 4 h, fin = + 28 h). Sus campos solo se escriben si el admin cambia la fecha o la zona.
- Si quien mira está en otra zona, la hora se muestra con la del grupo y entre paréntesis la suya: "7:00 p. m. hora de Santo Domingo (6:00 p. m. tu hora)". "¡Es hoy!" y la cuenta regresiva usan la fecha de hoy en la zona del grupo.
- Las reglas: `utcOffsetMinutes` es opcional, entero entre -720 y 840 (`isUtcOffsetOk`); `timeZone` es opcional, hasta 64 caracteres de letras, números y `_ + / -` (`isTimeZoneOk`); si cambian la fecha o la diferencia, el nuevo día no puede haber terminado. Solo el admin las cambia (`editedDetailsOk`).
- Los 7 días para completar solo (sección 7) siguen contando desde `eventDate`, sin la zona.

**Moneda del grupo [R-32]:** `currency` = código ISO 4217 (`"DOP"`, `"USD"`, `"EUR"`…), opcional. Al crear, la app propone la del país elegido en el teléfono (RD$, US$, €, R$, MX$ o la que da `java.util.Currency`) y el creador la puede cambiar; el admin la puede editar después. Todos los miembros ven la moneda del grupo, no la de su país. Los grupos viejos sin el campo se muestran en RD$. Las reglas solo aceptan 3 letras mayúsculas o que no exista (`isCurrencyOk`, al crear y en `editedDetailsOk`); igual que `isValidCurrency` en `utils/Region.kt`. El país del usuario **no** va a Firestore: se guarda solo en el teléfono.

## 3. Crear, editar y eliminar el grupo

1. ✅ Cualquier usuario con sesión puede crear un grupo. Queda como admin y como único miembro, en estado `PENDING`, sin sorteo. [G-01, G-02]
2. ✅ Validaciones: nombre obligatorio (máx. 50 caracteres), presupuesto mayor que 0 si se indica, moneda de 3 letras mayúsculas si se indica [R-32], fecha del evento de hoy en adelante. [G-03]
   - ✅ Máximo **50 miembros** por grupo. [G-10]
   - ✅ Límites contra abuso [R-42]: cada persona crea como máximo **20 grupos cada 30 días** (contador `groupsCreated` / `groupsWindowStart` en `users/{uid}`, que sube en la misma transacción que crea el grupo; las reglas solo lo dejan subir de a 1 o volver a 1 pasados 30 días). Descripción hasta 1000 caracteres; nombre del lugar, dirección y foto hasta 300; código hasta 8. Hasta 100 solicitudes esperando y 100 bloqueados (con la lista llena, expulsar ya no bloquea y "Rechazar y bloquear" pide desbloquear a alguien). Un grupo solo puede tener los campos de `AngelitoGroup`. Iguales en `GroupValidation.kt` y `firestore.rules`; qué hacer ante un abuso en `docs/seguridad.md`.
3. ✅ Solo el admin edita el grupo. [G-04]
4. ✅ Después del sorteo el admin puede editar nombre, descripción, fecha, lugar, presupuesto y moneda, y se notifica a los miembros. Los miembros no se pueden cambiar sin disolver el sorteo. [G-05]
5. ✅ Solo el admin elimina el grupo, con confirmación. El grupo desaparece para todos y los miembros reciben un aviso. [G-06, G-07]

## 4. Entrar al grupo

### 4.1 Código e invitación
1. ✅ Cada grupo tiene un **código corto de 6 caracteres** (ej. `K7P-QX4`), sin caracteres que se confunden (0/O, 1/I/L). Se guarda en `invite_codes/{código}` apuntando al grupo, con la vista previa. Los grupos viejos lo reciben cuando el admin los abre. [E-02]
   - ✅ Solo los **miembros** pueden leer el grupo. Con el código se ve la vista previa y se manda una solicitud (sección 4.2).
2. ✅ El código se comparte como **enlace** (`angelitoklk.com/j/K7PQX4`) que abre la app, o una página con el botón de Google Play si no la tiene. No se usa Firebase Dynamic Links. [E-03]
3. ✅ El grupo muestra al admin un **código QR** del enlace, en la pantalla "Invitar al grupo" (con el código, WhatsApp, otra app, copiar enlace y código nuevo). Con el grupo bloqueado no se muestra el QR. [E-04, R-10]
   - ✅ Quien quiere entrar lo **escanea desde la app** con Google Code Scanner (Google Play services): **no pide permiso de cámara** y la imagen se procesa en el teléfono. Acepta el enlace o el código de 6 caracteres y abre la vista previa. También sirve la cámara del teléfono (abre el enlace). [R-10]
4. ✅ El mensaje de invitación lleva primero el enlace y luego el código. [E-16]
5. ✅ El admin puede **generar un código nuevo**; el anterior deja de funcionar. [E-14]

### 4.2 Solicitudes de entrada (el admin decide quién entra)
1. ✅ Con el código o el enlace, la persona ve una **vista previa** (nombre del grupo, organizador, cantidad de miembros, fecha) y toca **"Solicitar unirme"**. No entra directamente. [E-06, E-07]
2. ✅ Solo se puede solicitar con el código actual, si el grupo está **abierto** (sin sorteo y sin bloqueo), la persona no es miembro y no está en la lista de bloqueados. [E-11]
3. ✅ El solicitante ve "Esperando aprobación" en su pantalla principal y puede **cancelar** la solicitud. [E-08]
4. ✅ El admin ve el contador en la tarjeta del grupo, recibe una notificación de la revisión periódica y responde con **Aceptar**, **Rechazar** o **Aceptar todas**. [E-09, N-04]
5. ✅ Al aceptar, el admin agrega a la persona a `members` y recalcula el estado (`READY` si llega a 3). Se hace en una transacción y es la única forma de entrar. El solicitante recibe aviso (sección 11). [N-05]
   - Se pueden aceptar **de 1 a 8 personas en la misma transacción** (al final de `members`, todas estaban en `pendingRequests` y todas sus solicitudes se borran en la misma operación). El máximo de 8 viene del límite de 20 lecturas de las reglas por operación de varios documentos; "Aceptar todas" con más de 8 hace varias transacciones. Si una persona ya no está pendiente o no cabe, se salta y se le dice al admin. [R-27]
6. ✅ **Rechazar**: la persona puede volver a solicitar. **Rechazar y bloquear**: queda en la lista de bloqueados y no puede volver a solicitar, hasta que el admin la desbloquee. [E-10]
7. ✅ Al **bloquear** el grupo o al **hacer el sorteo**, las solicitudes pendientes se cancelan. [E-12]
8. ⏸️ **Aprobación automática** por grupo: **no se implementa por ahora** (decisión del 2026-12-06). La entrada sigue siendo solo con aprobación del admin. [E-13]
   - **Cómo sería sin servidor:** `autoApprove` y `autoApproveUntil` en el grupo (solo el admin, apagado por defecto). El invitado se agrega él mismo al final de `members`, con su nombre en `memberNames` y un `join_requests/{uid}` con el código usado. Las reglas lo permiten solo si `autoApprove` está activo y no venció, el código es el actual, el grupo está abierto, sin bloquear y con menos de 50, la persona no está bloqueada ni es miembro, y no cambia nada más.
   - **Riesgos que llevaron a no hacerlo:**
     - Cualquiera con el enlace reenviado entra sin revisión y ve nombres, listas de deseos, presupuesto, fecha y la **dirección con coordenadas** del evento.
     - Sin servidor no hay límite de intentos: con cuentas falsas se puede llenar el grupo hasta 50.
     - Adivinar un código daría acceso completo, no solo la vista previa.
     - Un intruso que nadie revisó puede quedar en el sorteo con un angelito real.
     - Sería una segunda forma de entrar a `members` en las reglas: más superficie para errores.
   - **Si se retoma:** vencimiento de 7 días con la hora del servidor, apagado al bloquear o sortear, aviso al admin de cada entrada, y advertencia al activarlo.
9. ✅ Una persona no puede estar dos veces en el mismo grupo. [E-17]

### 4.3 Bloqueo
1. ✅ Solo el admin bloquea y desbloquea el grupo. Bloqueado = no se aceptan solicitudes nuevas. [M-01]
2. ✅ Al hacer el sorteo, el grupo se bloquea automáticamente. [S-04]
3. ✅ Al disolver el sorteo, el grupo **vuelve al bloqueo que tenía antes de sortear**: si estaba abierto, se abre; si el admin lo había bloqueado, sigue bloqueado y la app avisa "El grupo sigue bloqueado, como antes del sorteo. Desbloquéalo si quieres que entren más personas". [R-12, reemplaza S-13]

## 5. Salir y expulsar

| Situación | Regla |
|---|---|
| Invitado, antes del sorteo | ✅ Puede salir cuando quiera. [M-04] |
| Invitado, después del sorteo | ✅ **No puede salir.** Queda en el grupo hasta que el admin lo elimine o disuelva el sorteo, salvo que el grupo esté abandonado (sección 7). [M-05] |
| Admin expulsa a un miembro, antes del sorteo | ✅ Permitido. El expulsado pasa a la lista de bloqueados. [M-02, E-10] |
| Admin expulsa a un miembro, después del sorteo | ✅ Primero debe disolver el sorteo. [M-03] |
| El admin sale | 🆕 Ver sección 6. |

Si al salir o expulsar quedan menos de 3 miembros, el grupo vuelve a `PENDING`.

## 6. Administración

1. ✅ **Transferencia voluntaria:** el admin elige a un miembro y le pasa la administración. El nuevo admin recibe notificación; el anterior queda como miembro normal. [M-06, N-07]
2. ✅ **El admin no puede salir sin dejar admin.** Al tocar "Salir", la app le pide elegir a quién pasarle la administración. Si no elige, pasa al **miembro más antiguo** (el primero en `members` sin contar al admin). Un "Usuario eliminado" no puede recibirla. [M-07]
3. ✅ Si el sorteo ya se hizo, el admin que sale **sigue participando** en el sorteo; solo deja la administración. Para salir del todo, primero disuelve el sorteo. [M-08]
4. ✅ Si no quedan otros miembros, el grupo se elimina (la app lo avisa antes). [M-09]
5. ✅ Si el admin **elimina su cuenta**, la administración pasa al miembro más antiguo en cada uno de sus grupos (no se borran los grupos). [C-08]

## 7. Grupo abandonado

Problema: el sorteo se hizo, el admin desapareció y no elimina ni disuelve el grupo, y los invitados quedan atrapados.

| Condición | Qué se permite |
|---|---|
| **A.** La fecha del evento pasó hace más de **7 días** | ✅ El grupo pasa a `COMPLETED` y cualquier miembro puede salir. [M-11, V-03] |
| **B.** El grupo no tiene fecha y pasaron **60 días** desde el sorteo (`drawnAt`) | ✅ Igual que A. [M-12, S-05] |
| **C.** El admin no abre la app en **30 días** (`lastActiveAt`) y el evento no ha pasado | ✅ Cualquier miembro puede tocar **"Reclamar administración"** y se vuelve admin. Con eso puede disolver, rehacer o eliminar. No se permite salir libremente antes del evento porque rompe la cadena de regalos. [M-10, C-10] |

Además: ✅ cualquier miembro puede **ocultar** de su lista un grupo `COMPLETED`, y volver a mostrarlo. Solo cambia lo que él ve. [M-13]

En un grupo `COMPLETED` el admin también puede salir del todo, dejando a otro admin.

Los sorteos viejos sin `drawnAt` y los admins sin `lastActiveAt` (no han abierto la versión nueva) cuentan como si su fecha fuera el **1 de enero de 2027**, para no quedar atrapados ni perder la administración el primer día.

Las tres condiciones se validan en `firestore.rules` con la hora del servidor (`request.time`), no con la hora del teléfono.

## 8. Sorteo

1. ✅ Solo el admin, solo en estado `READY`, mínimo 3 **participantes** (miembros sin contar a quien solo organiza, punto 7). [S-01]
   - Las reglas cuentan los participantes al pasar a `ASSIGNED`. Antes solo exigían el estado `READY`, que el admin podía poner con menos de 3 miembros.
   - `READY` guardado sigue significando "3 o más miembros". Si con "solo organizo" quedan menos de 3 participantes, la app lo muestra como `PENDING` y no ofrece sortear.
2. ✅ Nadie se toca a sí mismo y todos dan y reciben. [S-02]
3. ✅ **Las asignaciones son secretas:** cada miembro solo puede leer la suya. Se guardan en `angelito_groups/{id}/assignments/{giverId}` = `{ receiverId }`, nunca en el documento del grupo. [S-03]
   - El sorteo se hace **en la app del admin**, en una sola transacción, porque seguimos en el plan Spark (sin Cloud Functions).
   - Las reglas exigen que las asignaciones se creen solo en el mismo sorteo (el grupo pasa de `READY` a `ASSIGNED`), que quien da y quien recibe sean miembros distintos, y que nadie las modifique. Solo el admin las borra, al disolver o al eliminar el grupo.
   - ⚠️ **Riesgo aceptado:** el teléfono del admin genera el sorteo completo. La app no se lo muestra ni lo guarda en el grupo, pero con una app modificada el admin podría verlo o arreglarlo. Las reglas no pueden revisar el sorteo completo (que todos den y reciban una vez); eso lo garantiza `AngelitoAssigner`. Para cerrar el riesgo haría falta una Cloud Function (plan Blaze).
4. Al sortear: [S-04, S-05, N-06]
   - ✅ se guarda `drawnAt` y el grupo se bloquea;
   - ✅ se guarda `lockedBeforeDraw` = el `isLocked` que tenía justo antes del sorteo [R-12];
   - ✅ se cancelan las solicitudes pendientes [E-12];
   - ✅ los miembros se enteran con el aviso "¡Ya se hizo el sorteo! Mira tu angelito" en la tarjeta y en el detalle del grupo (hasta que ven su angelito de ese sorteo) y con la revisión periódica en el teléfono (sección 11).
5. ✅ El admin puede **disolver** el sorteo y volver a sortear cuando quiera. Se borran las asignaciones en la misma operación. [S-06]
   - ✅ Antes de confirmar, la app le dice cuántos miembros ya vieron su angelito. [S-07]
   - ✅ Los miembros se enteran con la revisión periódica en el teléfono (sección 11). [N-06]
   - ✅ No se puede disolver después de la fecha del evento. El día termina a la medianoche en la zona del grupo (sección 2, R-33). [S-08]
   - ✅ Al disolver, se quitan del grupo los usuarios anonimizados ("Usuario eliminado"): solo seguían ahí para no romper el ciclo. Si quedan menos de 3, el grupo vuelve a `PENDING`. Las reglas solo dejan **quitar** miembros al disolver, nunca agregar. [S-12]
   - ✅ Al disolver, `isLocked` vuelve al valor de `lockedBeforeDraw` y ese campo se borra en la misma operación (sección 4.3). [R-12, reemplaza S-13]
     - Las reglas exigen que, al sortear, `lockedBeforeDraw` sea el bloqueo real de antes; al disolver, que `isLocked` sea ese valor y el campo desaparezca; y que nadie lo cambie en otro momento ni al crear el grupo.
     - Sorteos hechos con una versión vieja (sin `lockedBeforeDraw`): al disolver el bloqueo **no cambia** (queda bloqueado, como con S-13). Las apps viejas pueden seguir sorteando sin el campo.
     - ⚠️ Una app vieja no puede disolver un sorteo hecho con la versión nueva si el grupo estaba abierto (no restaura el bloqueo). Por eso se publica primero la app y se sube `min_version_required`.
   - ✅ Después de **revelar** ya no se puede disolver: el secreto ya se contó. [V-02]
6. ✅ **Exclusiones:** el admin marca parejas que no pueden tocarse (por ejemplo, parejas o personas que viven juntas). Ninguna de las dos le regala a la otra. [S-09]
   - Se guardan en el grupo como `exclusions: ["uidA|uidB"]` (los dos uid ordenados), hasta 100. Solo el admin las cambia y solo antes del sorteo.
   - `AngelitoAssigner` las respeta. Si es imposible cumplirlas, **no se sortea** y la app dice por qué: quién tiene exclusión con todos, o que la combinación no deja que todos den y reciban. El admin lo ve antes de tocar "Sortear".
   - Las reglas rechazan cualquier asignación que una a una pareja excluida, en los dos sentidos.
   - No son secretas: los miembros pueden leerlas, porque están en el documento del grupo.
   - Las de alguien que ya no participa (salió, o ahora solo organiza) se ignoran.
7. ✅ **"Solo organizo":** el admin puede no participar en el sorteo. Sigue siendo admin, pero no da ni recibe regalo, no tiene angelito ni lista de deseos, y no cuenta para el mínimo de 3. [S-10]
   - Se guarda **quién** organiza (`organizerOnlyUid`), no un sí o no, para que siga siendo correcto si después cambia el admin.
   - Solo antes del sorteo y solo el propio admin puede marcarse. Si pasa la administración antes del sorteo, la opción se apaga.
   - Las reglas rechazan cualquier asignación en la que esa persona dé o reciba.
8. ✅ Las exclusiones y "solo organizo" no pueden cambiar en la misma escritura del sorteo, porque las asignaciones se revisan contra ellas.

## 9. Mi angelito

1. ✅ Cada miembro ve solo a quién le regala, en estados `ASSIGNED` y `REVEALED`. [A-01]
2. ✅ Se registra cuándo lo abrió (`viewedAt` en su propia asignación, una sola vez, con la hora del servidor). [A-05]
   - ✅ El admin ve **quién ya lo abrió**, pero nunca a quién le tocó. [M-14]
3. ✅ Cada miembro escribe su **lista de deseos** (hasta 500 caracteres) y la app se la muestra a quien le regala, junto a su angelito. [A-02]
   - **Enlaces [R-29]:** solo de tiendas conocidas (lista en Remote Config, `wishlist_allowed_domains`, con valor por defecto en `WishlistLinks.kt`), con `https://`, host igual al dominio o terminado en `.dominio`, sin usuario ni contraseña, sin punycode y de hasta 300 caracteres. Máximo 3 por lista. La app no guarda si un enlace no cumple, y **vuelve a validarlos al mostrar**: los válidos son un botón "Ver en Amazon" que pide confirmación y abre el navegador (Custom Tabs, nunca un WebView); los demás quedan como texto que no se puede tocar.
   - Firestore no cambia (sigue siendo texto). Las reglas solo rechazan textos con `javascript:` o `data:` (en cualquier mayúscula o línea).
   - Está en el documento del grupo y todos los miembros la reciben por igual, para que el acceso no dependa del sorteo y no revele quién le regala a quién.
   - Por eso **no es secreta**: con una app modificada, otro miembro podría leerla.
4. ✅ En `REVEALED` todos ven la lista completa de quién le regaló a quién. [V-02]
   - Solo el admin revela, después de confirmar, y solo desde el **día del evento** (desde la medianoche en la zona del grupo, R-33, con la hora del servidor). Sin fecha del evento no se puede revelar.
   - Las reglas lo exigen porque en `REVEALED` cualquier miembro lee todas las asignaciones: revelar antes de tiempo dejaría al admin ver el sorteo completo. Antes de V-02 las reglas no lo impedían.
   - Al revelar no cambia nada más del grupo, y ya no se vuelve a `ASSIGNED` ni se disuelve.
   - ⚠️ **Riesgo aceptado:** el admin puede cambiar la fecha del evento a hoy (G-05) y revelar enseguida. Es el mismo admin que organiza; si hace falta, se puede exigir más adelante una fecha fijada antes del sorteo.
   - Leer la lista completa cuesta 1 lectura por miembro, y solo cuando alguien la abre.

## 10. Cuentas

1. ✅ Eliminar cuenta borra los datos y también el usuario de Firebase Auth. Antes se pide la contraseña (o elegir la cuenta, si entró con Google), porque Firebase exige una sesión reciente. [C-06, C-11]
2. ✅ En grupos ya sorteados, el usuario eliminado se **anonimiza** ("Usuario eliminado") en vez de sacarlo, para no romper el ciclo. [C-07]
   - ✅ **El ciclo se repara solo, sin servidor** [R-21]. Si A le regalaba a X y X a R, al eliminar su cuenta X deja `reassign/{X}` = `{ receiverId: R }` y borra su propia asignación, en la misma transacción. La próxima vez que A abre el grupo (o toca "Ver mi angelito"), la app ve que su angelito es un "Usuario eliminado", lee `reassign/{X}` y ahora A le regala a R; el documento se borra en la misma operación. A ve el aviso "Tu angelito cambió" (sin el nombre; lo ve al abrir su angelito).
   - ✅ Las reglas: solo X crea `reassign/{X}`, con su receptor real, con el grupo `ASSIGNED` y borrando su asignación a la vez (y solo si queda como "Usuario eliminado": nadie se sale del sorteo así nomás). Solo A (cuya asignación apunta a X) lo lee, y solo puede cambiar su `receiverId` al valor de `reassign/{X}`, borrándolo en la misma operación. Nunca a sí mismo ni a una pareja excluida. **Nadie puede listar** `reassign`: ni el admin. Nadie ve el sorteo completo.
   - ✅ Varias personas eliminadas seguidas (A → X → Y → R) se reparan una tras otra (hasta 5).
   - ⚠️ **No se puede reparar solo** si el nuevo receptor sería la misma persona (ciclo de dos: C le regalaba a D y D a C) o una pareja excluida, o si X usaba una versión vieja (no dejó `reassign`). Entonces A ve "El sorteo no se pudo reparar solo; pídele a quien organiza que rehaga el sorteo".
   - ✅ Con el grupo ya **revelado** no se repara: ya no hay secreto.
   - ✅ Al disolver el sorteo o eliminar el grupo, el admin borra `reassign/{X}` de los eliminados **sin leerlo**.
   - ✅ **El admin** ve "Alguien eliminó su cuenta" con la opción **Rehacer el sorteo** (disolver y volver a sortear; no después del evento, S-08). [R-22]
   - ⏳ **Reemplazar a la persona eliminada por un miembro nuevo** [R-22]: no está hecho. Haría falta dejar entrar a alguien con el sorteo hecho, y hoy las reglas lo impiden a propósito (E-11, M-03). Si se quiere, se decide primero cómo entra esa persona (¿solicitud con el grupo sorteado?) y luego usa el mismo `reassign`.
   - ✅ **Antes del sorteo**, si alguien sale o elimina su cuenta y quedan menos de 3 participantes, el admin ve "Ya no alcanzan para sortear: alguien salió o eliminó su cuenta. Invita a otra persona" en el grupo y en Mis grupos. Sin lecturas: se compara con lo que el admin vio la vez anterior; no se avisa cuando el admin mismo expulsó a alguien. [R-23]
3. ✅ En grupos donde era admin, la administración pasa al miembro más antiguo; si era el único miembro, el grupo se elimina. [C-08, M-09]
4. ✅ El token de notificaciones (FCM) se guarda al iniciar sesión y cuando cambia, y se borra al cerrar sesión. [C-09]
5. ✅ Se guarda `lastActiveAt` (hora del servidor) al abrir la app, como máximo una vez al día. [C-10]
6. ✅ Los datos privados (correo, token) se separan de los públicos (nombre, avatar). Los miembros de un grupo solo ven nombre y avatar de los demás. [SD-05]

- ✅ Al registrarse con correo y contraseña se envía un **correo de verificación**. Mientras no lo verifique, la pantalla principal muestra un aviso con "Reenviar". **No bloquea nada** de la app. Las cuentas de Google ya vienen verificadas. [C-12]
- ✅ Los perfiles públicos (`users/{uid}`) se leen **uno a la vez**, sabiendo el uid. Nadie puede listar la colección. `user_settings/{uid}` y `users/{uid}/private/data` solo los lee su dueño con `get` (nunca `list`). [R-42]
- ✅ **Sin foto de perfil** [R-50]: la app muestra iniciales de color y no guarda fotos. `avatarUrl` ya no está en el modelo; las reglas solo lo aceptan vacío (`""`), para que los perfiles viejos que lo tienen guardado puedan seguir cambiando su nombre. Nadie puede escribir otro valor.
- ✅ Escribir muy seguido [R-42]: el nombre se cambia como máximo una vez cada **5 s** (`updatedAt` con la hora del servidor; cada cambio también se copia a todos sus grupos) y la configuración una vez cada **2 s** (la app junta los cambios seguidos). `user_settings` solo acepta sus 4 interruptores.
- ✅ **App Check** (Play Integrity) identifica las solicitudes de la app original. Por ahora solo mide; se hará obligatorio cuando las métricas lo permitan (`docs/publicacion.md`, paso 0.7). [SD-06]

## 11. Notificaciones

Seguimos en el plan **Spark**, sin Cloud Functions, así que **no hay notificaciones push entre usuarios**. La app nunca contiene claves de servidor. [N-01]

Cómo se entera cada persona:

1. ✅ **Dentro de la app:** avisos en la pantalla principal y en el grupo. Hecho para el sorteo ("¡Ya se hizo el sorteo! Mira tu angelito"), las solicitudes y la transferencia de administración. Lo ya visto se guarda en el teléfono.
2. ✅ **Revisión periódica en el teléfono:** WorkManager, cada ~12 horas y solo con internet, lee una vez los grupos del usuario (1 lectura por grupo, mínimo 1) y, si se hizo o se disolvió un sorteo o llegaron solicitudes o la administración de un grupo, muestra una **notificación local** que abre la app. Quien mandó una solicitud gasta 1 lectura más por cada una sin respuesta. No lee nada si no hay sesión, si el usuario apagó las notificaciones o si no hay permiso. Lo que el usuario ya vio en la app no se vuelve a avisar. [N-01, N-06, P-03]
3. ✅ **Recordatorios del evento:** notificaciones locales **7 días y 1 día antes**, a las **9:00 a. m. en la zona del grupo** (los grupos viejos sin zona, a las 9:00 del teléfono), programadas con WorkManager. [N-08, R-33]
   - Salen de los grupos que la app ya tiene (la lista en vivo y la revisión periódica): **0 lecturas**.
   - Se reprograman si cambia la fecha, el nombre del grupo o la zona horaria del teléfono; se cancelan si la persona sale, la sacan o el grupo se elimina (en cuanto la app o la revisión periódica lo ven).
   - Respetan el ajuste de notificaciones de la app y el permiso del teléfono (se revisan al momento de avisar). Al cerrar sesión o eliminar la cuenta se cancelan todos.
   - El día del evento es el que eligió el admin (la fecha UTC de `eventDate`), aunque el teléfono esté en otro país.
   - No sale el que ya pasó: si la fecha se pone a 3 días, solo queda el de 1 día.
4. ✅ **FCM solo para anuncios** que se envían a mano desde la consola de Firebase (por ejemplo, a todos los usuarios). La notificación se muestra también con la app abierta, y se pide el permiso en Android 13+. [N-02, N-03, C-09]

| Evento | Quién se entera | Cómo |
|---|---|---|
| Nueva solicitud de entrada | Admin [N-04] | 1 y 2 |
| Solicitud aceptada o rechazada | Solicitante [N-05] | 1 y 2 |
| Sorteo realizado o disuelto | Todos los miembros [N-06] | 1 y 2 |
| Recibes la administración | Nuevo admin [N-07] | 1 y 2 |
| Cambio de fecha, lugar o presupuesto después del sorteo | Todos los miembros [G-05] | 1 y 2 |
| Grupo eliminado | Todos los miembros [G-07] | 1 y 2 |
| Recordatorio 7 días y 1 día antes del evento | Todos los miembros [N-08] | 3 |

Los avisos pueden llegar con retraso (lo decide Android con la revisión periódica); no son instantáneos.

Tocar una notificación abre el grupo correspondiente. [N-09]
