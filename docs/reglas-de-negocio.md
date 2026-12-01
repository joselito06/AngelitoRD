# Reglas de negocio — AngelitoRD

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
| `REVEALED` | Se reveló quién le regaló a quién | 🆕 El admin lo activa el día del evento [V-02] |
| `COMPLETED` | Evento terminado | 🆕 Automático 7 días después de la fecha del evento [V-03] |

"Grupo abierto" = estado `PENDING` o `READY` **y** no bloqueado.

## 3. Crear, editar y eliminar el grupo

1. ✅ Cualquier usuario con sesión puede crear un grupo. Queda como admin y como único miembro, en estado `PENDING`, sin sorteo. [G-01, G-02]
2. 🆕 Validaciones: nombre obligatorio (máx. 50 caracteres), presupuesto mayor que 0 si se indica, fecha del evento en el futuro. [G-03]
3. ✅ Solo el admin edita el grupo. [G-04]
4. 🆕 Después del sorteo el admin puede editar nombre, descripción, fecha, lugar y presupuesto, y se notifica a los miembros. Los miembros no se pueden cambiar sin disolver el sorteo. [G-05]
5. ✅ Solo el admin elimina el grupo, con confirmación. El grupo desaparece para todos. [G-06]

## 4. Entrar al grupo

### 4.1 Código e invitación
1. 🆕 Cada grupo tiene un **código corto de 6 caracteres** (ej. `K7P-QX4`), sin caracteres que se confunden (0/O, 1/I/L). Se guarda en `invite_codes/{código}` apuntando al grupo. [E-02]
2. 🆕 El código se comparte como **enlace** (`angelitord.web.app/j/K7PQX4`) que abre la app, o una página con el botón de Google Play si no la tiene. No se usa Firebase Dynamic Links. [E-03]
3. 🆕 El grupo muestra un **código QR** del enlace. [E-04]
4. 🆕 El mensaje de invitación lleva primero el enlace y luego el código. [E-16]
5. 🆕 El admin puede **generar un código nuevo**; el anterior deja de funcionar. [E-14]

### 4.2 Solicitudes de entrada (el admin decide quién entra)
1. 🆕 Con el código o el enlace, la persona ve una **vista previa** (nombre del grupo, organizador, cantidad de miembros, fecha) y toca **"Solicitar unirme"**. No entra directamente. [E-06, E-07]
2. 🆕 Solo se puede solicitar si el grupo está **abierto** (sin sorteo y sin bloqueo), la persona no es miembro y no está en la lista de bloqueados. [E-11]
3. 🆕 El solicitante ve "Esperando aprobación" en su pantalla principal y puede **cancelar** la solicitud. [E-08]
4. 🆕 El admin recibe una notificación y ve las solicitudes con **Aceptar**, **Rechazar** y **Aceptar todas**. [E-09, N-04]
5. 🆕 Al aceptar, el admin agrega a la persona a `members` y recalcula el estado (`READY` si llega a 3). Se hace en una transacción. El solicitante recibe aviso. [N-05]
6. 🆕 **Rechazar**: la persona puede volver a solicitar. **Rechazar y bloquear**: queda en la lista de bloqueados y no puede volver a solicitar. [E-10]
7. 🆕 Al **bloquear** el grupo o al **hacer el sorteo**, las solicitudes pendientes se cancelan. [E-12]
8. 🆕 Opcional: interruptor de **aprobación automática** por grupo, apagado por defecto. [E-13]
9. ✅ Una persona no puede estar dos veces en el mismo grupo. [E-17]

### 4.3 Bloqueo
1. 🔧 Solo el admin bloquea y desbloquea el grupo. Bloqueado = no se aceptan solicitudes nuevas. [M-01]
2. 🆕 Al hacer el sorteo, el grupo se bloquea automáticamente. [S-04]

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

1. 🆕 **Transferencia voluntaria:** el admin elige a un miembro y le pasa la administración. El nuevo admin recibe notificación; el anterior queda como miembro normal. [M-06, N-07]
2. 🆕 **El admin no puede salir sin dejar admin.** Al tocar "Salir", la app le pide elegir a quién pasarle la administración. Si no elige, pasa al **miembro más antiguo** (el primero en `members` después del admin). [M-07]
3. 🆕 Si el sorteo ya se hizo, el admin que sale **sigue participando** en el sorteo; solo deja la administración. Para salir del todo, primero disuelve el sorteo. [M-08]
4. 🆕 Si no quedan otros miembros, el grupo se elimina. [M-09]
5. 🆕 Si el admin **elimina su cuenta**, la administración pasa al miembro más antiguo en cada uno de sus grupos (no se borran los grupos). [C-08]

## 7. Grupo abandonado

Problema: el sorteo se hizo, el admin desapareció y no elimina ni disuelve el grupo, y los invitados quedan atrapados.

| Condición | Qué se permite |
|---|---|
| **A.** La fecha del evento pasó hace más de **7 días** | 🆕 El grupo pasa a `COMPLETED` y cualquier miembro puede salir. [M-11, V-03] |
| **B.** El grupo no tiene fecha y pasaron **60 días** desde el sorteo (`drawnAt`) | 🆕 Igual que A. [M-12, S-05] |
| **C.** El admin no abre la app en **30 días** (`lastActiveAt`) y el evento no ha pasado | 🆕 Cualquier miembro puede tocar **"Reclamar administración"** y se vuelve admin. Con eso puede disolver, rehacer o eliminar. No se permite salir libremente antes del evento porque rompe la cadena de regalos. [M-10, C-10] |

Además: 🆕 cualquier miembro puede **ocultar** de su lista un grupo `COMPLETED`. Solo cambia lo que él ve. [M-13]

Las tres condiciones se validan en `firestore.rules` con la hora del servidor (`request.time`), no con la hora del teléfono.

## 8. Sorteo

1. ✅ Solo el admin, solo en estado `READY`, mínimo 3 miembros. [S-01]
2. ✅ Nadie se toca a sí mismo y todos dan y reciben. [S-02]
3. 🔧 **Las asignaciones son secretas:** cada miembro solo puede leer la suya. Se guardan en `angelito_groups/{id}/assignments/{giverId}`, no en el documento del grupo. Idealmente el sorteo lo hace una Cloud Function. [S-03]
4. 🆕 Al sortear: se guarda `drawnAt`, el grupo se bloquea, se cancelan las solicitudes pendientes y se notifica a todos. [S-04, S-05, N-06]
5. ✅ El admin puede **disolver** el sorteo y volver a sortear cuando quiera. [S-06]
   - 🆕 Antes de confirmar, la app le dice cuántos miembros ya vieron su angelito, y se notifica a todos al disolver. [S-07]
   - 🆕 No se puede disolver después de la fecha del evento. [S-08]
6. 🆕 Opcionales: exclusiones (personas que no pueden tocarse, ej. parejas) [S-09] y admin "solo organizo" que no participa [S-10].

## 9. Mi angelito

1. 🔧 Cada miembro ve solo a quién le regala, en estados `ASSIGNED` y `REVEALED`. [A-01]
2. 🆕 Se registra cuándo lo abrió (`viewedAt`). El admin ve **quién ya lo abrió**, pero nunca a quién le tocó. [A-05, M-14]
3. 🆕 Lista de deseos por miembro, visible para quien le regala. [A-02]
4. 🆕 En `REVEALED` todos ven la lista completa de quién le regaló a quién. [V-02]

## 10. Cuentas

1. 🔧 Eliminar cuenta borra los datos y también el usuario de Firebase Auth. [C-06]
2. 🆕 En grupos ya sorteados, el usuario eliminado se **anonimiza** ("Usuario eliminado") en vez de sacarlo, para no romper el ciclo. [C-07]
3. 🆕 En grupos donde era admin, la administración pasa al miembro más antiguo. [C-08]
4. 🔧 El token de notificaciones (FCM) se guarda al iniciar sesión y cuando cambia. [C-09]
5. 🆕 Se guarda `lastActiveAt` al abrir la app. [C-10]
6. 🆕 Los datos privados (correo, token) se separan de los públicos (nombre, avatar). Los miembros de un grupo solo ven nombre y avatar de los demás. [SD-05]

## 11. Notificaciones

Todas se envían desde **Cloud Functions** (API HTTP v1). La app nunca contiene claves de servidor. [N-01]

| Evento | Quién la recibe |
|---|---|
| Nueva solicitud de entrada | Admin [N-04] |
| Solicitud aceptada o rechazada | Solicitante [N-05] |
| Sorteo realizado o disuelto | Todos los miembros [N-06] |
| Recibes la administración | Nuevo admin [N-07] |
| Cambio de fecha, lugar o presupuesto después del sorteo | Todos los miembros [G-05] |
| Grupo eliminado | Todos los miembros [G-07] |
| Recordatorio 7 días y 1 día antes del evento | Todos los miembros [N-08] |

Tocar una notificación abre el grupo correspondiente. [N-09]
