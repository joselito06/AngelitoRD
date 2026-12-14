# Seguridad y abuso — Angelito KLK [R-42]

Qué pasa si alguien intenta gastar la cuota gratis de Firebase o hacer daño, y qué hacer en cada caso.
Firebase sigue en el plan **Spark**: si algo se pasa del límite gratis, **no se cobra nada**; ese servicio
deja de responder hasta que el contador vuelve a cero (al día siguiente o al mes siguiente). El peor caso es
que la app deje de funcionar un rato, no una factura.

## 1. Límites del plan Spark que importan

| Servicio | Límite gratis | Qué pasa al llegar |
|---|---|---|
| Firestore lecturas | 50 000 por día | Nadie puede leer hasta la medianoche del Pacífico (2:00–3:00 a. m. en RD) |
| Firestore escrituras | 20 000 por día | Nadie puede escribir hasta esa hora |
| Firestore borrados | 20 000 por día | Igual |
| Firestore almacenamiento | 1 GiB | No se puede escribir más |
| Hosting (angelitoklk.com) | 10 GB guardados y 360 MB de descarga por día | La página deja de responder hasta el día siguiente |
| Authentication | Cuentas ilimitadas; Google limita los registros por IP | Errores al registrarse desde esa IP |
| Remote Config | Sin límite de consultas para la app; la app consulta como mucho 4 veces al día por persona (R-34) | — |

Dónde verlo: Consola de Firebase → **Uso y facturación** (y Firestore → **Uso**). Pon una alerta de presupuesto
en Google Cloud aunque sea $1: si algún día pasas a Blaze, te avisa antes de que cueste.

## 2. Qué protege hoy

### Reglas de Firestore (`firestore.rules`)

- **Nadie lista colecciones enteras.** Solo se lee:
  - un perfil (`users/{uid}`) sabiendo el uid; listar está prohibido;
  - mis grupos, con la consulta `members array-contains yo` (cualquier otra consulta se rechaza);
  - la configuración y los datos privados propios, con `get` (nunca `list`);
  - un código de invitación sabiendo el código (no se pueden recorrer);
  - las solicitudes de un grupo, solo su admin; las asignaciones, solo la propia (o todas si el grupo ya se reveló);
  - `reassign`, solo quien lo necesita y sin listar.
- **Grupos creados por persona:** máximo **20 cada 30 días**, contados en `users/{uid}` (`groupsCreated`,
  `groupsWindowStart`) en la misma transacción que crea el grupo. El contador solo sube de a 1 o vuelve a 1
  cuando pasaron 30 días (con la hora del servidor).
- **Tamaños máximos:** nombre del grupo 50, descripción 1000, nombre del lugar, dirección y foto 300, código
  8, lista de deseos 500, nombre de persona 50. Miembros 50, solicitudes esperando 100, bloqueados 100,
  exclusiones 100, `viewedBy` 50, grupos ocultos 500.
- **Ningún campo inventado:** un grupo solo puede tener los campos de `AngelitoGroup`; los perfiles, los de
  `User`; la configuración, solo sus 4 interruptores. Así nadie llena un documento hasta 1 MB.
- **Escribir muy seguido:** cambiar el nombre, como mucho 1 vez cada **5 s** (cada cambio se copia a todos
  sus grupos y los miembros que los miran los vuelven a leer); la configuración, 1 vez cada **2 s** (la app
  junta los cambios seguidos). Se compara `request.time` con `updatedAt`, que siempre es la hora del servidor.
- Todo lo demás de las reglas de negocio (solo el admin acepta, nadie ve el sorteo completo, etc.) sigue
  igual: ver `docs/reglas-de-negocio.md`.

### La app

- **Ningún reintento sin fin.** Las escrituras automáticas que salen con cada cambio del grupo (crear el
  código de invitación, actualizar la vista previa, reparar el sorteo) usan `RetryGate`: si fallan esperan
  30 s, 1, 2, 4… hasta 30 min, y como mucho 5 veces por sesión.
- **Escuchas en vivo:** solo existen con la pantalla visible (`WhileSubscribed`) y solo se vuelven a crear
  cuando la persona desliza para refrescar o abre otra vez un grupo. Un error no las recrea solo.
- **Workers:** la revisión periódica corre cada ~12 h con internet y nunca pide reintento (un error espera a
  la próxima revisión). Igual tiene espera creciente desde 30 min por si algún día lo hace. Los
  recordatorios no leen Firestore.
- **App Check** (Play Integrity): marca qué solicitudes vienen de la app original. Hoy solo mide; ver la
  sección 4.

### Hosting

- Cada página pesa unos 45 KB (`/auth/action` unos 62 KB, más el SDK de Google que se baja de gstatic.com,
  fuera de tu cuota). Total del sitio: unos 120 KB.
- `Cache-Control`: imágenes 30 días, CSS y JS 1 día, HTML 5 minutos (`firebase.json`). Quien vuelve a abrir
  una invitación no descarga el logo otra vez.
- Con 360 MB por día alcanzan para unas **8 000 visitas diarias** a invitaciones. Para gastarlo hay que
  descargarlo a propósito con un script.

## 3. Qué pasa si alguien intenta abusar, y qué hacer

### 3.1 Un script que lee mucho (gastar las 50 000 lecturas)

- **Qué puede hacer:** con una cuenta, leer una y otra vez sus propios grupos o perfiles de otros (si sabe el
  uid). Cada lectura cuenta. No puede listar nada ajeno.
- **Cómo se nota:** Firestore → Uso: lecturas que suben sin que suban los usuarios; en App Check, muchas
  solicitudes **de origen desconocido**.
- **Qué hacer:**
  1. Si App Check ya muestra casi todo verificado, **Aplicar** App Check en Cloud Firestore (sección 4): los
     scripts quedan fuera al instante.
  2. Si es una cuenta: Authentication → Usuarios → busca el uid (sale en los documentos que escribe) →
     **Inhabilitar cuenta**. Su sesión deja de servir en menos de 1 hora.
  3. Si no da tiempo: lo peor es que la app no lea hasta la medianoche del Pacífico. No hay cobro.

### 3.2 Crear muchos grupos o escribir mucho (gastar las 20 000 escrituras o el 1 GiB)

- **Qué puede hacer:** 20 grupos cada 30 días por cuenta. Para más necesita más cuentas (o borrar su perfil
  `users/{uid}`, que reinicia el contador; eso equivale a hacerse otra cuenta). Cada documento tiene tamaño
  máximo, así que 1 GiB no se llena con pocas cuentas.
- **Cómo se nota:** Firestore → Uso (escrituras); Authentication → muchas cuentas nuevas parecidas.
- **Qué hacer:** igual que 3.1 (App Check y deshabilitar cuentas). Para borrar lo que dejó, en la consola de
  Firestore filtra `angelito_groups` por `adminId` == su uid y bórralos.

### 3.3 Cuentas falsas en masa

- **Qué puede hacer:** registrarse con muchos correos. Authentication limita los registros por IP.
- **Qué hacer:**
  - Authentication → Configuración → **Protección contra la enumeración de correo**: activada.
  - Authentication → Configuración → **Acciones de usuario**: si hace falta, desactiva temporalmente
    "Habilitar creación (registro)" mientras dura el ataque (nadie nuevo se puede registrar; los demás sí
    entran).
  - **Aplicar App Check** también en Authentication (sección 4).

### 3.4 Molestar en un grupo ajeno

- **Solicitudes repetidas:** solo con el código actual. El admin puede **rechazar y bloquear** (la persona ya
  no puede volver a solicitar) o **generar un código nuevo** (el anterior deja de servir). Máximo 100
  solicitudes esperando por grupo y 100 bloqueados.
- **Nombre ofensivo:** el admin la expulsa (queda bloqueada). Cambiar de nombre muchas veces seguidas está
  limitado a 1 cada 5 s.
- **Adivinar códigos:** hay unos 887 millones de códigos posibles; con un código solo se ve la vista previa
  (nombre del grupo, organizador, cantidad y fecha) y se manda una solicitud que el admin tiene que aceptar.

### 3.5 Gastar la descarga de Hosting

- **Qué puede hacer:** descargar las páginas muchas veces con un script (la caché del navegador no lo frena).
- **Cómo se nota:** Hosting → Uso → Descarga.
- **Qué hacer:** con 360 MB por día, lo peor es que las invitaciones y las páginas legales no abran hasta el
  día siguiente; la app sigue funcionando (no depende de Hosting). Si se repite, se pueden achicar los logos
  (`hosting/img/logo*.png`, ~30 KB cada uno) o servirlos desde otro lado.

### 3.6 Claves en la app

- La app no tiene claves de servidor ni secretos. La clave web de Firebase (en `google-services.json`) **no es
  secreta**: identifica el proyecto, y lo que protege es la combinación de reglas + App Check.
- Restringe esa clave en Google Cloud → Credenciales: solo para la app de Android (paquete + SHA-1) y los
  dominios `angelitoklk.com` y `dev.angelitoklk.com`.
- El **token de depuración de App Check** es solo para tus teléfonos: no lo subas a git y bórralo de la consola
  si se pierde el teléfono.

## 4. App Check obligatorio

Los pasos están en `docs/publicacion.md`, paso **0.8**. Resumen: después de publicar y cuando las métricas
muestren casi todo el tráfico verificado, **Aplicar** en Cloud Firestore (y en Authentication). Para volver
atrás, **No aplicar** (efecto inmediato).

## 5. Lo que no se puede evitar sin servidor (plan Spark)

- Las reglas no saben cuántas cuentas tiene una persona: los límites son por cuenta.
- Las reglas no pueden limitar cuántas veces por minuto alguien **lee** un documento que tiene permiso de
  leer; solo App Check y deshabilitar la cuenta lo frenan.
- Cambiar la propia entrada de `memberNames` en un grupo no pasa por el límite de 5 s del perfil (se usa
  también al eliminar la cuenta y en grupos viejos). Cada cambio es 1 escritura en un grupo donde la persona
  es miembro; el admin puede expulsarla.
