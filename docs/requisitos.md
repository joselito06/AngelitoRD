# Requisitos — Angelito KLK

Copia del cuadro de requisitos (hoja original: https://claude.ai/artifact/XYrTmLKTtzpuLbvwFvAKzj).
Las reglas detalladas están en `docs/reglas-de-negocio.md`.

**Tipo:** Existente = ya funciona · Corrección = existe pero con error · Nuevo = acordado · Sugerido = propuesta por confirmar
**Fase:** 1 = Arreglos críticos · 2 = Funciones nuevas · 3 = Diseño y tutoriales · 4 = Documentación y calidad · — = ya existe
**Estado:** Funciona · Parcial · Con error · No existe · Por decidir · Descartado

**Plan de Firebase:** seguimos en el plan gratis **Spark** (decisión del 2 de diciembre de 2026). No se usan Cloud Functions ni nada que requiera Blaze, y se cuida la cantidad de lecturas de Firestore. Por eso no hay notificaciones push entre usuarios (ver Notificaciones).

Al terminar un requisito, cambia su Estado aquí y en la hoja.

## Cuenta

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| C-01 | Registro con nombre, correo y contraseña | Existente | Funciona | Alta | — | Usuario | AuthViewModel.signUp |
| C-02 | Inicio de sesión con correo y contraseña | Existente | Funciona | Alta | — | Usuario | |
| C-03 | Recuperar contraseña por correo | Existente | Funciona | Media | — | Usuario | ForgotPasswordDialog |
| C-04 | Editar nombre y cambiar contraseña desde Perfil | Existente | Funciona | Media | — | Usuario | ProfileViewModel |
| C-05 | Cerrar sesión | Existente | Funciona | Media | — | Usuario | Sugerido: cancelar suscripciones a temas de notificación al cerrar sesión |
| C-06 | Eliminar cuenta: borrar datos y también el usuario de Firebase Auth | Corrección | Funciona | Alta | 1 | Usuario | Hecho: el diálogo pide la contraseña y se vuelve a iniciar sesión antes de tocar datos. Orden: reautenticar → deleteAccountData (grupos, users, user_settings, token) → user.delete() → limpiar preferencias. Si falla, la cuenta sigue y se puede reintentar |
| C-07 | Al eliminar cuenta en un grupo ya sorteado: anonimizar como "Usuario eliminado" en vez de sacarlo | Nuevo | Funciona | Alta | 1 | Sistema | Hecho: el usuario se queda en members de los grupos sorteados y users/{uid} se reemplaza por { name: "Usuario eliminado", isAnonymized, deletedAt } sin datos personales. deletedAt pasó a com.google.firebase.Timestamp. Ver S-12 |
| C-08 | Al eliminar cuenta siendo admin: pasar la administración al miembro más antiguo | Nuevo | Funciona | Alta | 1 | Sistema | Hecho: pasa al primero en members después del admin; si era el único miembro, el grupo se elimina (M-09). Regla isValidAdminTransfer: solo a alguien que ya es miembro |
| C-09 | Guardar el token de notificaciones (FCM) del usuario al iniciar sesión y cuando cambie | Corrección | Funciona | Alta | 1 | Sistema | Hecho: se guarda en users/{uid} (merge) al iniciar sesión, al registrarse, al abrir la app con sesión y en onNewToken; se borra al cerrar sesión. Con el plan Spark solo sirve para anuncios desde la consola (N-01) |
| C-10 | Registrar la última actividad del usuario (lastActiveAt) al abrir la app | Nuevo | Funciona | Media | 2 | Sistema | Hecho: users/{uid}.lastActiveAt con la hora del servidor, como máximo 1 escritura al día (el día se guarda en el teléfono; se llama en MainActivity.onStart y al iniciar sesión). Reglas: solo puede ser request.time o quedar igual, para que M-10 no se pueda falsear |
| C-11 | Iniciar sesión con Google | Sugerido | Parcial | Media | 2 | Usuario | Código hecho (Credential Manager). Falta configurarlo en Firebase: docs/publicacion.md, paso 0.6. Sin eso, el botón no aparece |
| C-12 | Verificación de correo al registrarse | Sugerido | Funciona | Baja | 3 | Usuario | Hecho: correo en español al registrarse; aviso en la pantalla principal con Reenviar (espera de 60 s), "Ya lo verifiqué" y "Ahora no"; se revisa solo al volver a la app (Auth, 0 lecturas). No bloquea nada |
| C-13 | Avatar con iniciales de color (o foto de perfil) | Sugerido | Funciona | Media | 3 | Usuario | Hecho: UserAvatar, iniciales y color fijo calculado del uid (nada en Firestore), paleta con contraste >= 4.5:1; gris con "?" para usuarios eliminados. Sin foto de perfil: avatarUrl se quitó del modelo (R-50) |

## Grupos

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| G-01 | Crear grupo con nombre, presupuesto, fecha, descripción y lugar | Existente | Funciona | Alta | — | Admin | CreateGroupScreen |
| G-02 | Quien crea el grupo es el admin y su primer miembro | Existente | Funciona | Alta | — | Admin | Las reglas nuevas exigen members == [creador] y estado PENDING |
| G-03 | Validaciones: nombre obligatorio (máx. 50), presupuesto mayor que 0, fecha del evento en el futuro | Sugerido | Funciona | Media | 2 | Admin | Hecho al crear y al editar: GroupValidation.kt y las mismas condiciones en las reglas. Se acepta el mismo día. Reglas sin probar todavía en dev |
| G-04 | Editar grupo (solo el admin) | Existente | Funciona | Alta | — | Admin | EditGroupScreen |
| G-05 | Después del sorteo se puede editar nombre, descripción, fecha, lugar y presupuesto, avisando a los miembros | Nuevo | Funciona | Media | 2 | Admin | Hecho: aviso en la app y revisión periódica si cambia fecha, lugar o presupuesto (GroupNoticeTracker), sin lecturas extra |
| G-06 | Eliminar grupo (solo el admin), con confirmación | Existente | Funciona | Alta | — | Admin | |
| G-07 | Notificar a los miembros cuando el admin elimina el grupo | Sugerido | Funciona | Baja | 2 | Sistema | Hecho: aviso en la lista y revisión periódica. 1 lectura cuando un grupo desaparece, para distinguirlo de una expulsión |
| G-08 | Lista de mis grupos en la pantalla principal | Existente | Funciona | Alta | 2 | Usuario | Hecho: se actualiza sola (G-09) y muestra un indicador mientras carga en vez de "No tienes grupos aún" |
| G-09 | Datos en vivo, indicador de carga y deslizar hacia abajo para refrescar | Nuevo | Funciona | Alta | 2 | Usuario | Hecho: observeUserGroups/observeGroup (callbackFlow + addSnapshotListener). Lista con PullToRefreshBox. El detalle vuelve a la lista si el grupo se elimina o me sacan |
| G-10 | Límite de miembros por grupo (ej. 50) | Sugerido | Funciona | Baja | 2 | Sistema | Hecho: 50, al solicitar y al aceptar, en la app y en las reglas |
| G-11 | Repetir grupo el próximo año con los mismos miembros | Sugerido | No existe | Baja | 4 | Admin | Crea un grupo nuevo y envía invitaciones a los mismos miembros |

## Entrada al grupo

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| E-01 | Unirse con código (hoy es el ID del documento de Firestore) | Existente | Descartado | Alta | 2 | Invitado | Reemplazado por E-02: el ID del grupo ya no sirve para unirse (las reglas solo dejan leer el grupo a miembros) |
| E-02 | Código corto de 6 caracteres sin caracteres confusos (ej. K7P-QX4) | Nuevo | Funciona | Alta | 2 | Admin | Hecho: invite_codes/{código} con la vista previa; group.inviteCode apunta al actual. Se crea al crear el grupo; los grupos viejos lo reciben cuando el admin los abre. Solo los miembros leen el grupo; con el código se manda una solicitud (E-07). Utilidad InviteCodes con pruebas |
| E-03 | Enlace que abre la app directo (ej. angelitoklk.com/j/K7PQX4); sin la app, abre página con botón a Google Play | Nuevo | Parcial | Alta | 2 | Invitado | Código hecho (App Links + página en hosting/). Falta poner la huella de Google Play en assetlinks.json y desplegar Hosting: docs/publicacion.md, paso 0.5 |
| E-04 | Código QR del enlace en la pantalla del grupo | Nuevo | Funciona | Media | 2 | Admin | Hecho: QR del enlace en el detalle, para el admin, si el grupo no está bloqueado. Se genera en el teléfono (ZXing). Necesita E-03 desplegado |
| E-05 | Pantalla de unirse: 6 casillas, mayúsculas automáticas, ignora guiones y espacios, detecta código copiado | Nuevo | Funciona | Media | 2 | Invitado | Hecho: JoinGroupScreen con un solo campo dibujado como 6 casillas (pegar funciona). Detecta el código en el portapapeles al abrir, también dentro del mensaje de invitación completo |
| E-06 | Vista previa del grupo antes de solicitar: nombre, organizador, miembros y fecha | Nuevo | Funciona | Media | 2 | Invitado | Hecho: 1 lectura de invite_codes/{código}. La escribe la app del admin al abrir el grupo, solo si cambió algo (0 lecturas). Puede ir atrasada (por ejemplo, la cantidad de miembros) hasta que el admin abra el grupo. |
| E-07 | Solicitud de entrada: el invitado solicita y el admin acepta o rechaza | Nuevo | Funciona | Alta | 2 | Invitado / Admin | Hecho: join_requests/{uid} + pendingRequests en el grupo (las reglas obligan a cambiar los dos juntos). Solo el admin agrega a members, al aceptar, en una transacción. Reglas sin probar todavía en dev |
| E-08 | El invitado ve "Esperando aprobación" en su pantalla principal y puede cancelar la solicitud | Nuevo | Funciona | Media | 2 | Invitado | Hecho: tarjeta en vivo en la pantalla principal (1 lectura por solicitud). La lista de solicitudes se guarda en el teléfono: si reinstala la app, vuelve a aparecer al escribir otra vez el código |
| E-09 | El admin ve las solicitudes con Aceptar, Rechazar y Aceptar todas, con contador en el grupo | Nuevo | Funciona | Alta | 2 | Admin | Hecho: contador en la tarjeta (0 lecturas extra) y lista en el detalle (1 lectura por solicitud) |
| E-10 | Rechazar y bloquear: lista de bloqueados que también incluye a los expulsados | Nuevo | Funciona | Media | 2 | Admin | Hecho: mapa blocked { uid: nombre } en el grupo, también para expulsados. El admin puede desbloquear |
| E-11 | Solo se puede solicitar entrada si el grupo no está sorteado ni bloqueado | Corrección | Funciona | Alta | 1 | Sistema | Hecho: las reglas rechazan la solicitud y acceptJoinRequest vuelve a revisarlo al aceptar. Con sorteo, los miembros no cambian |
| E-12 | Al bloquear el grupo o hacer el sorteo, se cancelan las solicitudes pendientes | Nuevo | Funciona | Media | 2 | Sistema | Hecho: se borran en la misma transacción. Reglas: un grupo bloqueado no puede tener pendientes |
| E-13 | Aprobación automática opcional por grupo (apagada por defecto) | Nuevo | No existe | Baja | 3 | Admin | Para grupos de confianza, como la familia. Pospuesto (2026-12-06): propuesta con reglas y riesgos en reglas-de-negocio.md 4.2.8; el principal, que un enlace reenviado deja entrar sin revisión y ver la dirección del evento |
| E-14 | Generar código nuevo; el anterior deja de funcionar | Nuevo | Funciona | Media | 2 | Admin | Hecho: "Generar código nuevo" en el grupo (con confirmación). Borra invite_codes del anterior y los pases del anterior dejan de valer en las reglas |
| E-15 | Compartir invitación por WhatsApp, correo, SMS, Telegram, copiar y otras apps | Existente | Funciona | Media | — | Admin | ShareHelper |
| E-16 | Mensaje de invitación con el enlace primero y el código como alternativa | Nuevo | Funciona | Media | 2 | Admin | Hecho: enlace de E-03 primero y código K7P-QX4 después |
| E-17 | No permitir que la misma persona esté dos veces en el grupo | Existente | Funciona | Alta | — | Sistema | |

## Miembros y administración

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| M-01 | El admin bloquea y desbloquea el grupo para que no entre nadie más | Corrección | Funciona | Alta | 1 | Admin | Hecho: el modelo lee isLocked con @PropertyName (SD-02); las reglas también lo validan |
| M-02 | El admin expulsa miembros antes del sorteo | Existente | Funciona | Alta | — | Admin | |
| M-03 | Después del sorteo, para expulsar a alguien el admin primero disuelve el sorteo | Existente | Funciona | Alta | — | Admin | Documentar como regla de negocio |
| M-04 | El invitado puede salir del grupo antes del sorteo | Existente | Funciona | Alta | — | Invitado | |
| M-05 | Después del sorteo el invitado no puede salir (salvo grupo abandonado: M-10 a M-12) | Existente | Funciona | Alta | — | Invitado | El error E-11 lo rompía |
| M-06 | Transferir la administración voluntariamente a otro miembro | Nuevo | Funciona | Alta | 2 | Admin | Hecho: "Pasar administración" en el menú del grupo. Reglas: isValidAdminTransfer. Sin probar todavía en dev |
| M-07 | Al salir, el admin elige a quién pasar la administración; si no elige, pasa al miembro más antiguo | Nuevo | Funciona | Alta | 2 | Admin | Hecho: "Salir del grupo" con el más antiguo ya marcado. No cuenta a los usuarios eliminados (adminCandidates) |
| M-08 | Si el sorteo ya se hizo, el admin que sale sigue participando; solo deja la administración | Nuevo | Funciona | Alta | 2 | Admin | Hecho: la app se lo explica al salir. Para salir del todo debe disolver el sorteo primero |
| M-09 | Si no quedan otros miembros, el grupo se elimina | Nuevo | Funciona | Media | 2 | Sistema | Hecho: al salir el último, con aviso antes. Se borra junto con su código, solicitudes y asignaciones |
| M-10 | "Reclamar administración": si el admin no abre la app en 30 días y el evento no ha pasado, un miembro puede volverse admin | Nuevo | Funciona | Media | 2 | Invitado | Hecho: en el menú del grupo; 1 lectura, solo al tocarlo. Reglas: isClaimingAdmin con request.time. Sin probar todavía en dev |
| M-11 | Salida libre si la fecha del evento pasó hace más de 7 días | Nuevo | Funciona | Media | 2 | Invitado | Hecho: GroupLifecycle.kt en la app e isCompleted en las reglas |
| M-12 | Salida libre si el grupo no tiene fecha y pasaron 60 días desde el sorteo | Nuevo | Funciona | Media | 2 | Invitado | Hecho junto con M-11. Sin drawnAt (sorteos viejos) cuenta desde el 1 de enero de 2027 |
| M-13 | Ocultar un grupo completado de mi lista (solo cambia lo que yo veo) | Nuevo | Funciona | Baja | 2 | Usuario | Hecho: users/{uid}.hiddenGroups (sin lecturas extra), con "Ver grupos ocultos" al final de la lista |
| M-14 | El admin ve quién ya abrió su angelito, sin ver a quién le tocó | Sugerido | Funciona | Media | 3 | Admin | Hecho: ViewedByCard con "3 de 5 ya vieron su angelito", barra y lista plegable de quiénes; solo usa viewedBy (S-07), nunca las asignaciones |

## Sorteo

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| S-01 | Sorteo con mínimo 3 miembros, solo el admin y solo en estado READY | Existente | Funciona | Alta | — | Admin | Las reglas de Firestore deben exigirlo también |
| S-02 | Nadie se toca a sí mismo y todos dan y reciben | Existente | Funciona | Alta | — | Sistema | AngelitoAssigner |
| S-03 | Asignaciones privadas: cada miembro solo puede leer la suya | Corrección | Funciona | Alta | 1 | Sistema | Hecho: assignments/{giverId} con reglas (solo la propia; todas en REVEALED). Falta publicar: app nueva + min_version_required, luego reglas, luego scripts/migrate-assignments. RIESGO ACEPTADO (sin plan Blaze): el sorteo se genera en el teléfono del admin, que con una app modificada podría verlo o arreglarlo. Para cerrarlo: Cloud Function |
| S-04 | Bloquear el grupo automáticamente al hacer el sorteo | Sugerido | Funciona | Alta | 1 | Sistema | Hecho: performDraw guarda isLocked = true en la misma transacción; las reglas exigen el bloqueo al pasar a ASSIGNED. Ver S-13 |
| S-05 | Guardar la fecha del sorteo (drawnAt) | Nuevo | Funciona | Media | 2 | Sistema | Hecho junto con S-03 (serverTimestamp al sortear; se limpia al disolver). Necesario para M-12 |
| S-06 | Disolver el sorteo y volver a sortear cuando el admin quiera | Existente | Funciona | Alta | — | Admin | dissolveDraw |
| S-07 | Al disolver: avisar cuántos ya vieron su angelito y notificar a todos | Sugerido | Funciona | Media | 2 | Admin | Hecho con viewedBy en el grupo: el admin no puede leer viewedAt, que está en las asignaciones. Las reglas solo dejan anotarse a quien ya tiene viewedAt |
| S-08 | No permitir disolver después de la fecha del evento | Sugerido | Funciona | Baja | 2 | Sistema | Hecho en la app y en las reglas (dissolveDateOk). El día del evento todavía se puede |
| S-09 | Exclusiones: personas que no pueden tocarse entre sí (ej. parejas) | Sugerido | Funciona | Media | 3 | Admin | Hecho: exclusions ["a|b"] en el grupo, hasta 100; AngelitoAssigner al azar y, si hace falta, con búsqueda (Kuhn); si es imposible no sortea y dice por qué (también antes de tocar Sortear). Reglas: ninguna asignación une a una pareja excluida |
| S-10 | Opción de admin "solo organizo" (no participa en el sorteo) | Sugerido | Funciona | Baja | 3 | Admin | Hecho: organizerOnlyUid (quién, no sí/no); mínimo 3 participantes sin contarlo, también en las reglas al sortear; sin angelito ni lista de deseos; se apaga al pasar la administración antes del sorteo |
| S-11 | Botón con texto "Realizar sorteo" en vez de solo un ícono | Sugerido | Funciona | Media | 3 | Admin | Hecho: ExtendedFloatingActionButton con ícono y texto; la lista deja espacio al final para que no tape nada |
| S-12 | Al disolver el sorteo, quitar del grupo a los usuarios anonimizados ("Usuario eliminado") | Nuevo | Funciona | Media | 2 | Sistema | Hecho: dissolveDraw los quita de members y recalcula el estado. Los IDs salen de los miembros ya cargados (sin lecturas extra). Regla isDissolvingAndShrinking: al disolver solo se pueden quitar miembros, nunca al admin |
| S-13 | Al disolver el sorteo, el grupo sigue bloqueado | Nuevo | Funciona | Media | 2 | Admin | Decidido: sigue bloqueado. El admin ve "El grupo sigue bloqueado. Desbloquéalo si quieres que entren más personas" |

## Mi angelito

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| A-01 | Ver a quién le regalo | Corrección | Funciona | Alta | 1 | Miembro | Hecho: lee assignments/{uid} en ASSIGNED y REVEALED. Grupos sorteados antes del cambio necesitan la migración de S-03 |
| A-02 | Lista de deseos por miembro, visible para quien le regala | Sugerido | Funciona | Alta | 2 | Miembro | Hecho: wishlists { uid: texto } en el grupo, sin lecturas extra. Reglas: cada uno escribe solo la suya. Sin probar todavía en dev |
| A-03 | Mostrar presupuesto, fecha y lugar junto a mi angelito | Sugerido | Funciona | Media | 3 | Miembro | Hecho: en el diálogo de mi angelito, con cuenta regresiva y su lista de deseos; del grupo ya escuchado, 0 lecturas |
| A-04 | Animación al revelar (caja de regalo que se abre) | Sugerido | Funciona | Media | 3 | Miembro | Hecho: GiftReveal, solo la primera vez de cada sorteo (viewedBy); se salta tocando y no se anima con "Quitar animaciones" ni con TalkBack |
| A-05 | Registrar cuándo cada miembro abrió su angelito (viewedAt) | Sugerido | Funciona | Media | 2 | Sistema | Hecho: assignments/{uid}.viewedAt la primera vez que lo abre (1 escritura). Reglas: solo quien da, una vez, solo ese campo y con la hora del servidor. Ojo para M-14 y S-07: el admin no puede leer assignments de otros (verían receiverId); harán falta un campo aparte en el grupo (por ejemplo, viewedBy) |
| A-06 | Chat anónimo con mi angelito | Sugerido | Descartado | Baja | 4 | Miembro | Descartado por costo: muchas lecturas y escrituras de Firestore en el plan Spark |

## Ciclo de vida del grupo

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| V-01 | Estados PENDING (esperando), READY (listo) y ASSIGNED (sorteado) | Existente | Funciona | Alta | — | Sistema | |
| V-02 | Estado REVEALED: el día del evento el admin revela quién le regaló a quién | Sugerido | Funciona | Media | 3 | Admin | Hecho: el admin revela con confirmación desde la medianoche de RD del día del evento; todos ven la lista (1 lectura por miembro, al pedirla). Reglas: revealOk (antes el admin podía pasar a REVEALED en cualquier momento y leer el sorteo); no se vuelve atrás ni se disuelve. 10 pruebas en firestore-tests |
| V-03 | Estado COMPLETED automático 7 días después del evento | Nuevo | Funciona | Media | 2 | Sistema | Hecho: se calcula al mostrarlo (displayStatus), solo en grupos sorteados; no se guarda. Las reglas lo calculan con request.time |
| V-04 | Grupos completados en una sección aparte de "Archivados" | Sugerido | Funciona | Baja | 3 | Usuario | Hecho: sección plegable al final (cerrada al empezar); los ocultos de M-13 quedan dentro, detrás de "Ver grupos ocultos" |
| V-05 | Cuenta regresiva hacia el evento en la tarjeta y el detalle del grupo | Sugerido | Funciona | Media | 3 | Usuario | Hecho: daysUntilEvent (día UTC de eventDate contra la fecha del teléfono): "Faltan N días", "¡Es mañana!", "¡Es hoy!", "Fue el …" |

## Notificaciones

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| N-01 | Avisos entre usuarios sin servidor: avisos dentro de la app + revisión periódica con WorkManager y notificación local. FCM solo para anuncios desde la consola | Corrección | Funciona | Alta | 1 | Sistema | Hecho: sin sendGroupNotification, sin clave y sin OkHttp. GroupChangesWorker (WorkManager, cada ~12 h, solo con internet) lee una vez los grupos del usuario (1 lectura por grupo, mínimo 1; nada si no hay sesión, notificaciones apagadas o sin permiso), compara con lo guardado en el teléfono y muestra una notificación local que abre la app. La lógica está en utils/DrawNotices.kt con pruebas |
| N-02 | Mostrar la notificación cuando la app está abierta | Corrección | Funciona | Alta | 1 | Sistema | Hecho: AngelitoFirebaseMessagingService usa NotificationManagerHelper.showPushNotification; respeta el ajuste de la app y el permiso, y al tocarla abre MainActivity con los datos (groupId listo para N-09). También muestra mensajes de solo datos |
| N-03 | Pedir permiso de notificaciones en Android 13 o más nuevo | Corrección | Funciona | Alta | 1 | Usuario | Hecho: NotificationPermissionPrompt explica antes de pedir; sale una vez cuando el usuario ya tiene un grupo. En Configuración se pide al activar el interruptor y, si se niega, ofrece abrir los ajustes |
| N-04 | Aviso al admin cuando llega una solicitud de entrada | Nuevo | Funciona | Alta | 2 | Admin | Hecho con el método de N-01: contador en el grupo + revisión periódica, sin lecturas extra |
| N-05 | Aviso al invitado cuando su solicitud es aceptada o rechazada | Sugerido | Funciona | Media | 2 | Invitado | Hecho con el método de N-01: 1 lectura más por solicitud sin respuesta en cada revisión |
| N-06 | Aviso a todos cuando se hace o se disuelve el sorteo | Corrección | Funciona | Alta | 1 | Sistema | Hecho: aviso "¡Ya se hizo el sorteo! Mira tu angelito" en la tarjeta y el detalle hasta ver el angelito de ese sorteo (marca groupId:drawnAt guardada en el teléfono), más la notificación local de N-01 al hacerse, rehacerse o disolverse. Lo ya visto en la app no se vuelve a notificar |
| N-07 | Aviso al nuevo admin cuando recibe la administración | Nuevo | Funciona | Media | 2 | Admin | Hecho con el método de N-01: aviso en la tarjeta y el detalle + revisión periódica, sin lecturas extra |
| N-08 | Recordatorios antes del evento (7 días y 1 día antes) | Sugerido | Funciona | Media | 3 | Sistema | Hecho: EventReminderScheduler (WorkManager, un trabajo único por grupo y día) a las 9:00 hora del teléfono; se sincroniza con la lista en vivo y la revisión periódica (0 lecturas); se cancela al salir, eliminar el grupo, cerrar sesión o eliminar la cuenta |
| N-09 | Al tocar una notificación se abre el grupo correspondiente | Sugerido | Funciona | Media | 2 | Usuario | Hecho. Si el grupo ya no existe o no soy miembro, vuelve a la lista |
| N-10 | Ajustes de notificaciones, vibración y sonido | Existente | Parcial | Media | 1 | Usuario | Funciona en el teléfono, pero guardar en user_settings falla por falta de regla |

## Seguridad y datos

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| SD-01 | Reglas de Firestore corregidas: paréntesis del caso READY, consultas solo de mis grupos, regla para user_settings | Corrección | Con error | Alta | 1 | Sistema | Versión corregida en firestore.rules. Probar en el Rules Playground antes de publicar |
| SD-02 | Corregir el nombre de los campos isLocked e isAnonymized con @PropertyName | Corrección | Funciona | Alta | 1 | Sistema | Hecho: @get:/@set:PropertyName en AngelitoGroup.isLocked y User.isAnonymized (pasaron a var). Sin migración: toggleGroupLock ya escribía isLocked |
| SD-03 | Reglas de Firestore para solicitudes, códigos, asignaciones, transferencia y grupo abandonado | Nuevo | Funciona | Alta | 2 | Sistema | Hechas: asignaciones (S-03), transferencia de admin (C-08), códigos (E-02), solicitudes (E-07) y grupo abandonado (M-10 a M-12). Sin probar todavía en dev. Cada regla de negocio debe validarse en el servidor, no solo en la app |
| SD-04 | Guardar firestore.rules en el repositorio y publicarlo con Firebase CLI | Sugerido | Funciona | Alta | 1 | Sistema | Hecho: firebase.json (solo Firestore) y .firebaserc con alias dev (angelitord-dev) y prod (angelitord-120de). Desplegar con `firebase deploy --only firestore:rules --project <dev\|prod>`. Pasos en docs/publicacion.md |
| SD-05 | Separar datos privados del perfil (correo, token) de los públicos (nombre, avatar) | Sugerido | Funciona | Media | 2 | Sistema | Hecho: users/{uid}/private/data, que solo lee su dueño. La app mueve los datos al abrirse; para quienes no vuelvan, scripts/migrate-assignments/migrate-private.js. Reglas sin probar todavía en dev |
| SD-06 | Firebase App Check para bloquear apps modificadas | Sugerido | Parcial | Media | 3 | Sistema | Hecho en la app: Play Integrity (proveedor de depuración solo en devDebug). Falta registrar la app en la consola y medir; hacerlo obligatorio cuando las métricas lo permitan (publicacion.md 0.7) |

## Costo (plan Spark)

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| P-01 | Guardar memberNames en el grupo para no leer el documento de cada usuario | Nuevo | Funciona | Alta | 2 | Sistema | Hecho: memberNames { uid: nombre } ("" = usuario eliminado) al crear, entrar, salir, expulsar, cambiar de nombre, anonimizar y disolver (S-12). El nombre propio sale del displayName de Auth (0 lecturas). Grupos viejos: al abrirlos se leen solo los nombres que faltan; el admin completa todos y cada miembro el suyo. Reglas: cada uno solo cambia su entrada; el admin solo agrega las que faltan y quita las de quienes ya no son miembros |
| P-02 | Escuchas en vivo (snapshot listeners) solo con la pantalla visible | Nuevo | Funciona | Alta | 2 | Sistema | Hecho: stateIn(WhileSubscribed(5 s)) en GroupViewModel + collectAsStateWithLifecycle en las pantallas. Además: el menú de la pantalla principal usa el tamaño de la lista en vivo, el perfil cuenta grupos con count() (1 lectura) y el perfil del usuario no se vuelve a leer en cada regreso a la pantalla principal |
| P-03 | Revisar el uso de Firestore en diciembre (temporada alta) | Nuevo | No existe | Alta | 2 | Equipo | Consola de Firebase > Firestore > Uso. Comparar lecturas diarias con la cuota gratis (50 000 lecturas al día) y ajustar P-01, P-02 y el intervalo de N-01 |

## Configuración, ubicación y anuncios

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| CF-01 | Tema oscuro | Existente | Funciona | Media | — | Usuario | |
| CF-02 | Guardar la configuración en Firestore | Corrección | Con error | Media | 1 | Usuario | Falta regla para user_settings (incluida en SD-01) |
| CF-03 | Limpiar caché | Existente | Funciona | Baja | — | Usuario | |
| CF-04 | Forzar actualización con versión mínima en Remote Config | Existente | Funciona | Alta | — | Sistema | Hecho: intervalo de consulta de 1 hora en release y 30 s en debug (BuildConfig.DEBUG) |
| CF-05 | Versión de la app en inglés | Sugerido | Funciona | Baja | 4 | Usuario | Cubierto por R-30 y R-31 (docs/requisitos-rediseno.md): inglés, francés, portugués (Brasil) e italiano, selector de idioma y lint MissingTranslation. Falta la revisión nativa (docs/revision-traducciones.md) |
| U-01 | Elegir el lugar del evento en un mapa (OpenStreetMap) | Existente | Funciona | Media | — | Admin | OSMLocationPickerDialog |
| U-02 | Abrir la ubicación en la app de mapas | Existente | Funciona | Media | — | Miembro | |
| U-03 | Quitar la tarjeta de ubicación repetida en el detalle del grupo | Corrección | Funciona | Baja | 3 | Miembro | Hecho: el mapa si hay coordenadas; si no (grupos viejos con el lugar escrito), solo LocationCard con el texto. Nunca las dos |
| AD-01 | Banner en la pantalla principal y en el detalle del grupo | Existente | Funciona | Media | — | Sistema | IDs de prueba en debug y reales en release |
| AD-02 | Mover el anuncio de pantalla completa que sale justo antes del sorteo | Sugerido | Funciona | Media | 3 | Sistema | Hecho: ya no sale antes del sorteo; máximo una vez por sesión, al salir del detalle con la flecha o el gesto de volver (no al salir porque el grupo se eliminó) |

## Diseño

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| UI-01 | Paleta de marca navideña (rojo, verde, dorado) y dynamicColor = false | Sugerido | Funciona | Alta | 3 | Usuario | Hecho: ui/theme/Color.kt y Theme.kt, claro y oscuro, sin color dinámico. Primario #A8102A, secundario #1B6B3A, terciario #7A5900 (oscuro: #FFB3B6, #8AD79A, #F0C048). Todo texto ≥ 4.5:1 |
| UI-02 | Barra de estado compatible con Android 15 (pantalla borde a borde) | Corrección | Funciona | Baja | 3 | Usuario | Hecho: sin window.statusBarColor; enableEdgeToEdge con íconos según el tema de la app; cada pantalla usa el padding de su Scaffold y los formularios imePadding |
| UI-03 | Indicador de pasos en el detalle del grupo: Crear → Invitar → Sortear → Intercambio | Sugerido | Funciona | Alta | 3 | Usuario | Hecho: GroupProgressCard con los 4 pasos (hechos con ✓, el actual resaltado); TalkBack lee "Paso 2 de 4: Invitar" |
| UI-04 | Avatares con iniciales de colores en la lista de miembros | Sugerido | Funciona | Media | 3 | Usuario | Hecho: lista de miembros, menú de perfil y tarjeta del grupo (memberNames, 0 lecturas). Ver C-13 |
| UI-05 | Tarjetas de la pantalla principal con miembros que faltan, días para el evento y presupuesto | Sugerido | Funciona | Media | 3 | Usuario | Hecho: avatares, estado, fecha con cuenta regresiva, presupuesto en RD$ y personas que faltan para llegar a 3; todo del grupo que ya se escucha |
| UI-06 | Pantalla sin grupos con ilustración y botones "Crear grupo" y "Unirme" | Sugerido | Funciona | Media | 3 | Usuario | Hecho: regalo dibujado con Canvas y colores del tema, botones "Crear grupo" y "Unirme con un código"; el botón + se oculta en esta pantalla y sigue con su diálogo cuando hay grupos |
| UI-07 | Mover todos los textos a strings.xml | Sugerido | Funciona | Media | 3 | Sistema | Hecho: pantallas, diálogos, notificaciones y errores (ViewModels y repositorio con @ApplicationContext; groupDetailsError devuelve @StringRes). Plurales para miembros y días |
| UI-08 | Accesibilidad: descripciones de íconos, tamaño de toque y contraste | Sugerido | Funciona | Media | 3 | Usuario | Hecho: descripción en los íconos con acción (null solo en decorativos), filas de casilla e interruptor como un solo control de 48 dp, alturas mínimas en vez de fijas para letra grande, headings, estado de preguntas y requisitos, borrar grupo desde las acciones de TalkBack. Contraste en UI-01 |
| UI-09 | Pantalla de inicio (splash) con el logo | Sugerido | Funciona | Baja | 3 | Usuario | Hecho: core-splashscreen, tema Theme.AngelitoRD.Starting, logo ic_splash_logo sobre rojo de marca (#1A1111 en oscuro) |

## Tutoriales y ayuda

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| T-01 | Introducción de 3 o 4 pantallas la primera vez que se abre la app | Sugerido | Funciona | Alta | 3 | Usuario | Hecho: OnboardingScreen, 4 páginas con "Saltar"; solo la primera vez y sin sesión (a quien actualiza se le marca como vista); onboardingSeen en PreferencesManager; se vuelve a ver desde Ayuda |
| T-02 | Consejos en contexto la primera vez que el admin entra a su grupo | Sugerido | Funciona | Media | 3 | Admin | Hecho: CoachMark (RichTooltip persistente) sobre "Invitar amigos" la primera vez en un grupo abierto y sobre "Realizar sorteo" la primera vez que aparece; una vez cada uno |
| T-03 | Mensaje de "qué toca hacer ahora" según el estado del grupo | Sugerido | Funciona | Media | 3 | Usuario | Hecho: debajo de los pasos, según estado, rol y si ya vio su angelito (utils/GroupSteps.kt, con pruebas). Reemplaza GroupStatusCard |
| T-04 | Guía "Cómo funciona" dentro de la app | Sugerido | Funciona | Media | 3 | Usuario | Hecho: sección "Cómo funciona" en Ayuda (crear, invitar, solicitudes, sorteo, mi angelito, lista de deseos, salir y pasar la administración) |
| T-05 | Actualizar Preguntas Frecuentes: rehacer sorteo, solicitudes, transferencia y grupo abandonado | Corrección | Funciona | Media | 3 | Usuario | Hecho: 16 preguntas según reglas-de-negocio.md (rehacer sorteo, solicitudes, transferencia, grupo abandonado, privacidad del sorteo, exclusiones, salir, recordatorios). Corregido también "sin costo": hay anuncios |
| T-06 | Enlace al canal de YouTube | Existente | Funciona | Baja | — | Usuario | |
| T-07 | Contactar soporte por correo | Existente | Funciona | Media | — | Usuario | |

## Documentación y calidad

| ID | Requisito | Tipo | Estado | Prioridad | Fase | Rol | Notas técnicas |
|---|---|---|---|---|---|---|---|
| D-01 | README del proyecto: qué hace, cómo está organizado y cómo configurarlo | Sugerido | No existe | Alta | 4 | Equipo | Incluir google-services.json, variantes debug/release e IDs de anuncios |
| D-02 | Documento de reglas de negocio | Nuevo | Funciona | Alta | 1 | Equipo | docs/reglas-de-negocio.md |
| D-03 | Modelo de datos de Firestore y reglas documentados en docs/ | Sugerido | No existe | Media | 4 | Equipo | |
| D-04 | CHANGELOG / notas de versión | Sugerido | No existe | Baja | 4 | Equipo | |
| D-05 | Pruebas unitarias de AngelitoAssigner y de los ViewModels | Sugerido | No existe | Media | 4 | Equipo | Hoy solo hay pruebas de ejemplo |
| D-06 | Corregir el paquete de las pruebas (com.example → com.jbncode) | Corrección | Con error | Baja | 4 | Equipo | |
| D-07 | Limpieza: quitar UnitOfWork, código comentado, FirebaseAuth en pantallas y OkHttp en el ViewModel | Sugerido | Parcial | Media | 4 | Equipo | OkHttp ya se quitó (N-01). Faltan UnitOfWork, código comentado y FirebaseAuth en pantallas |
| D-08 | Eventos de Analytics en momentos clave (grupo creado, solicitud, sorteo) | Sugerido | No existe | Baja | 4 | Equipo | La dependencia de Analytics ya está en el proyecto |
