# Avisos de mantenimiento y novedades — Angelito KLK [R-43]

Se avisan **sin publicar otra versión**, solo con **Remote Config** (gratis en el plan Spark; no usa
Firestore). La app tiene dos parámetros:

| Parámetro | Tipo | Por defecto | Para qué |
|---|---|---|---|
| `app_notice` | JSON | `{}` | Un aviso programado: tarjeta en Mis grupos y, si quieres, pantalla de mantenimiento |
| `maintenance_now` | Booleano | `false` | Emergencia: pantalla de mantenimiento **ya**, sin hora de fin ("Volvemos pronto") |

Las apps abiertas reciben el cambio **en pocos segundos** (actualización en vivo). Las que se abren
después lo leen al arrancar. Sin internet, la app usa los últimos valores que guardó: si nunca recibió un
aviso, nunca bloquea.

## 1. Programar un aviso

1. Consola de Firebase → proyecto **angelitord-120de** (prod; prueba antes en **angelitord-dev**) →
   **Remote Config**.
2. **Agregar parámetro** (la primera vez) → nombre `app_notice` → tipo de datos **JSON**.
3. Valor predeterminado: pega el JSON y cambia fechas y textos:

```json
{
  "id": "mant-2026-12-20",
  "type": "maintenance",
  "showFrom": "2026-12-17T00:00:00-04:00",
  "start": "2026-12-20T02:00:00-04:00",
  "end": "2026-12-20T04:00:00-04:00",
  "block": true,
  "message": {
    "es": "Vamos a mejorar el sorteo. Tus grupos están a salvo.",
    "en": "We're improving the draw. Your groups are safe."
  }
}
```

4. **Guardar** → **Publicar cambios** (arriba). Sin publicar, nadie lo ve.

### Qué significa cada campo

| Campo | Obligatorio | Qué hace |
|---|---|---|
| `id` | Sí | Identifica el aviso. **Usa uno nuevo para cada aviso**: quien cerró la tarjeta de un id no la vuelve a ver. |
| `type` | Sí | `"maintenance"` (ícono de llave) o `"info"` (ícono de campana). |
| `showFrom` | No | Desde cuándo se ve la tarjeta en Mis grupos. Sin él, desde que lo publicas. |
| `start` | Solo para bloquear | Inicio del mantenimiento. La tarjeta lo muestra como "sábado, 20 de diciembre, 2:00–4:00 a. m." en la zona y el idioma de cada teléfono. |
| `end` | No | Fin: la tarjeta y la pantalla desaparecen solas. Sin él, la tarjeta queda hasta que la cierren (o cambies el id) y la pantalla queda hasta que la quites. |
| `block` | No (`false`) | `true` = entre `start` y `end` la app muestra la pantalla de mantenimiento y no se puede usar. Solo con `type` `"maintenance"`. |
| `message` | No | Texto por idioma (`es`, `en`, `fr`, `pt`, `it`). Se usa el del idioma de la app; si falta, el español; si no hay ninguno, los textos de la app ("La app no estará disponible mientras dure el mantenimiento"). |

**Fechas:** siempre con la diferencia horaria al final. República Dominicana es `-04:00` todo el año (no
cambia de hora). Ejemplo: 20 de diciembre de 2026 a las 2:00 a. m. en RD = `2026-12-20T02:00:00-04:00`.
También vale en UTC: `2026-12-20T06:00:00Z`. Si una fecha está mal escrita o falta el `id`, la app ignora
el aviso completo (no bloquea por error).

### Ejemplos

**Solo una novedad** (sin fecha de fin, se ve hasta que la cierren):

```json
{ "id": "nov-temas-2026", "type": "info",
  "message": { "es": "¡Nuevos temas de Navidad en Configuración > Tema y colores!",
               "en": "New Christmas themes in Settings > Theme and colors!" } }
```

**Mantenimiento que no bloquea** (por ejemplo, algo puede ir lento):

```json
{ "id": "mant-2026-12-27", "type": "maintenance", "block": false,
  "showFrom": "2026-12-26T00:00:00-04:00",
  "start": "2026-12-27T01:00:00-04:00", "end": "2026-12-27T01:30:00-04:00" }
```

### Quitar un aviso

Pon `app_notice` en `{}` → **Publicar cambios**. Las apps abiertas lo quitan en segundos.

## 2. Emergencia: `maintenance_now`

Para cuando algo se rompió y hay que cerrar la app ya (por ejemplo, un error en las reglas de Firestore):

1. Remote Config → **Agregar parámetro** (la primera vez) → `maintenance_now` → tipo **Booleano** →
   valor `true` → **Guardar** → **Publicar cambios**.
2. Todas las apps abiertas muestran "Estamos en mantenimiento · Volvemos pronto" en segundos; las que se
   abran, al arrancar.
3. Si además tienes un `app_notice` de tipo `maintenance` con `message`, la pantalla usa ese texto.
4. Al terminar: `maintenance_now` en `false` → **Publicar cambios**. El botón **Reintentar** de la
   pantalla vuelve a pedir la configuración sin esperar.

> No olvides apagarlo: mientras esté en `true`, nadie puede usar la app.

## 3. Qué pasa en la app

- **Tarjeta en Mis grupos** (arriba, color terciario): entre `showFrom` y `end`. Se puede cerrar con la X;
  el teléfono recuerda los avisos cerrados por `id`.
- **Pantalla de mantenimiento**: entre `start` y `end` con `block: true`, o con `maintenance_now: true`.
  Cubre toda la app (logo, "Estamos en mantenimiento", "Volvemos a las 4:00 a. m." y **Reintentar**).
  Mientras se ve, la app no lee Firestore.
- **Revisión periódica y recordatorios**: durante el bloqueo no leen nada ni avisan (ni errores). Los
  recordatorios del evento se reintentan más tarde, así no se pierden.
- **Consultas a Remote Config**: al abrir la app (como siempre, como mucho cada 6 h), en vivo mientras está
  abierta, al tocar **Reintentar** y, si hay un aviso activo, al volver a la app cuando pasaron más de
  30 minutos. Remote Config es gratis y no tiene límite de consultas para la app.

## 4. Avisar también a quien no abre la app

La tarjeta solo la ve quien abre la app. Para avisar a todos, manda además una **notificación** desde la
consola (la app ya está suscrita a FCM para anuncios):

1. Consola de Firebase → **Messaging** → **Nueva campaña** → **Notificaciones**.
2. Título: "Mantenimiento programado". Texto: "Angelito KLK no estará disponible el sábado 20 de
   diciembre de 2:00 a 4:00 a. m. (hora de RD)." Escribe la hora con la zona: la notificación no la
   convierte.
3. Destino: la app **com.jbncode.angelitord** (prod). Si quieres un texto por idioma, crea una campaña por
   idioma con la condición **Idioma del dispositivo**.
4. Programación: uno o dos días antes, por la tarde. **Revisar** → **Publicar**.

## 5. Probar sin tocar Remote Config (solo debug)

En la app **devDebug**: Configuración → **mantén presionada la versión** (al final) → "Simular avisos":
aviso de mantenimiento en 1 hora, aviso de novedades, pantalla de mantenimiento por 2 minutos o
mantenimiento sin fin. En la pantalla de mantenimiento, **Reintentar** termina la simulación. Cerrar la
app también la borra.

Para probar el flujo real, usa el proyecto **angelitord-dev** con fechas de dentro de unos minutos.
