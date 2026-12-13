# Diseño del rediseño · Angelito KLK

Esta carpeta es la **fuente de verdad visual** del rediseño. Cada pantalla nueva o modificada debe verse igual
que su imagen en `pantallas/`. Si algo del código actual contradice estas imágenes, gana la imagen.

- `pantallas/*.png` — captura de cada pantalla a 2x (720 px de ancho = 360 dp). **Ábrela antes de programar.**
- `html/*.dc.html` — el mismo diseño en HTML. Úsalo para leer medidas exactas (padding, tamaños de letra,
  colores, radios). 1 px del HTML = 1 dp en Android. Las listas usan plantillas (`{{...}}`, `sc-for`), así que si lo abres en
  el navegador verás huecos: para el aspecto, mira el PNG; para los números, lee el HTML.
- Requisitos: `docs/requisitos-rediseno.md` (R-01 a R-26). Cada requisito dice qué artboard le corresponde.

> Las imágenes se generaron con la letra del sistema, no con Roboto. En la app usa **Roboto** (la de Material 3
> por defecto). Las diferencias de ancho de letra son normales; tamaños, pesos, colores y espacios sí deben coincidir.

## Reglas al implementar

1. Igualar la imagen: mismos textos (en español, iguales letra por letra), orden, colores, radios, alturas y espacios.
2. Seguir en el plan **Spark** de Firebase: nada de Cloud Functions ni Blaze; no agregar lecturas de Firestore
   para cosas visuales (temas, modo oscuro, pasos: todo local o calculado).
3. Mapa gratis y de código abierto: **MapLibre + OpenFreeMap**. Nunca Google Maps SDK ni claves de pago.
4. Todos los colores salen de `MaterialTheme.colorScheme`; nada de colores fijos en las pantallas.
5. Todo debe funcionar en 360×640, con letra al 130 %, en modo oscuro y en tablet.

## Índice de pantallas

| Artboard | Archivo (`pantallas/` y `html/`) | Pantalla | Requisitos |
| --- | --- | --- | --- |
| 1 | `Main` | Entrar (teléfono pequeño 360×640) | R-01, R-02, R-05, R-06 |
| 2 | `Inicio` | Mis grupos | R-13, R-16 |
| 3 | `Grupo` | Detalle del grupo (admin, listo para sortear) | R-13, R-14, R-16, R-17, R-18, R-19 |
| 4 | `Angelito` | Grupo sorteado: mi angelito y completar | R-11, R-13, R-15, R-18 |
| 5 | `Unirse` | Unirse: código o escanear QR | R-10 |
| 6 | `Temas` | Apariencia: temas y modo | R-07, R-08, R-09 |
| 7 | `Campos` | Campos de texto (se eligió la **opción A**) | R-05, R-06 |
| 8 | `Tablet` | Tablet y plegable abierto: lista + detalle | R-03 |
| E1 | `Etapa1-Esperando` | Esperando miembros (admin): invitar y aceptar solicitudes | R-14, R-18, R-23 |
| E2 | `Etapa2-Solicitud` | Invitado: solicitud enviada | R-18 |
| E3 | `Etapa3-ConfirmarSorteo` | Hoja de confirmación del sorteo | R-26 |
| E4 | `Etapa4-MiAngelito` | Sorteado: mi angelito y listas de deseos | R-15, R-18 |
| E5 | `Etapa5-Revelado` | Día del evento: quién le regaló a quién | R-18 |
| E6 | `Etapa6-Completado` | Completado y archivado | R-11 |
| O1 | `CrearCuenta` | Crear cuenta (teléfono pequeño) | R-01, R-05, R-06 |
| O2 | `CrearGrupo` | Crear grupo con campos estilo A | R-05, R-06 |
| O3 | `ElegirLugar` | Elegir el lugar (MapLibre + OpenFreeMap) | R-20, R-24, R-25 |
| O4 | `Invitar` | Invitar: QR, código y WhatsApp | R-10 |
| O5 | `Configuracion` | Configuración | R-08, R-09 |
| O6 | `Perfil` | Mi perfil | R-05 |
| O7 | `Introduccion` | Introducción (paso 3 de 4) | — |
| O8 | `GrupoOscuro` | Detalle del grupo en modo oscuro | R-07, R-13, R-20 |

## Colores (tema "Navidad clásica", el predeterminado)

| Rol de Material 3 | Claro | Oscuro |
| --- | --- | --- |
| primary / onPrimary | `#A8102A` / `#FFFFFF` | `#FFB3B6` / `#680017` |
| primaryContainer / onPrimaryContainer | `#FFDADB` / `#40000A` | `#8C0A22` / `#FFDADB` |
| secondary | `#1B6B3A` | `#8AD79A` |
| secondaryContainer / onSecondaryContainer | `#A6F4B5` / `#00210C` | (derivar del esquema) |
| tertiary | `#7A5900` | (derivar) |
| tertiaryContainer / onTertiaryContainer | `#FFDF9E` / `#261A00` | (derivar) |
| error | `#BA1A1A` | (derivar) |
| background / surface | `#FFF8F6` | `#1A1111` |
| onSurface | `#231919` | `#F1DEDD` |
| onSurfaceVariant | `#534343` | `#D8C1C0` |
| outline | `#857372` | — |
| outlineVariant | `#D8C1C0` | — |
| Borde de tarjetas (cardBorder) | `#EBD6D5` | `#3A2C2C` |
| surfaceContainerLow (fondo de tarjetas) | `#FFF0EF` | `#231919` |
| surfaceContainerHigh | `#F6E4E3` | — |
| surfaceContainerHighest | `#F1DEDD` | — |
| Separadores de lista | `#E3CECD` | `outlineVariant` |

"(derivar)": genera el resto con Material Theme Builder usando `#A8102A` como semilla y conserva los valores de esta tabla.
Los otros temas (Pino y nieve, Dorado de noche, Colores del teléfono) se ven en `Temas.png`; cada uno necesita
versión clara y oscura con contraste mínimo 4.5:1. Colores del teléfono = `dynamicColorScheme` (Android 12+), y se oculta en versiones anteriores.

## Componentes

### Tarjeta tonal (R-13)
- Fondo `surfaceContainerLow` (`#FFF0EF`), borde 1 dp `#EBD6D5` (oscuro `#3A2C2C`), radio 16 dp, **sin sombra** (elevación 0).
- Padding interno 14–16 dp. Toda la tarjeta es tocable cuando lleva a otra pantalla.
- Separación entre tarjetas: 12 dp. Margen lateral de pantalla: 16 dp.

### Tarjeta "Siguiente paso" (R-17, R-18)
- Única tarjeta resaltada: fondo `primaryContainer`, sin borde, radio 20 dp, padding 18/16/12 dp, separación interna 10 dp.
- Etiqueta "SIGUIENTE PASO" (12 sp, 700, mayúsculas, espaciado 0.6, color `#8C0A22`).
- Título 20 sp/500 y texto de apoyo 14 sp (interlineado 20) en `onPrimaryContainer`.
- Botón principal de ancho completo, 52 dp, píldora, `primary`, ícono 20 dp + texto 16 sp/500.
- Acción secundaria: botón de texto de 44 dp, 14 sp/500, color `#8C0A22`.
- Contenido según estado y rol (ver `Grupo`, `Etapa1`…`Etapa6`):
  Esperando → Invitar · Listo → Realizar sorteo · Sorteado → Ver mi angelito · Día del evento → Revelar / Marcar completado.

### Indicador de pasos
Crear → Invitar → Sortear → Intercambio. Círculos de 28 dp: hecho = `secondary` con ✓; actual = `primary` con halo
`primaryContainer` y etiqueta en negrita `primary`; pendiente = contorno `outline`. Etiquetas 12 sp debajo, a 6 dp del círculo.

### Listas dentro de tarjeta (R-14)
- Encabezado de sección de 48 dp: "Miembros · 6" (15 sp, 500) y a la derecha un conteo secundario (13 sp, `onSurfaceVariant`).
- Filas de 56 dp, padding lateral 16 dp: avatar circular de 36 dp con iniciales (13 sp/500), separación 12 dp, nombre 15 sp, chip a la derecha ("Admin": 12 sp/500, `secondaryContainer`, radio 8).
- Separador de 1 dp `#E3CECD` que **empieza en 64 dp** y termina a 16 dp del borde (debajo del texto, no del avatar). Sin separador después de la última fila.

### Campo de texto estilo A: `AngelitoTextField` (R-05, R-06)
- Etiqueta **arriba** del campo (12 sp, 500, `onSurfaceVariant`; `primary` con foco; `error` con error).
- Caja de 52 dp, radio 12 dp, fondo `surface`, borde 1 dp `outline`; con foco 2 dp `primary`; con error 2 dp `error`.
- Ícono al inicio 24 dp; acción al final (mostrar/ocultar contraseña, calendario).
- Debajo: texto de ayuda o de error (12 sp) y contador a la derecha cuando hay límite.
- Variantes: correo (autocompletar), contraseña, presupuesto con prefijo `RD$` y teclado numérico, fecha con `DatePicker`, texto largo.
- Un solo componente reutilizable; las pantallas no usan `OutlinedTextField` directo.

### Botones
- Principal: 52 dp, píldora, `primary`, ancho completo en su tarjeta o pantalla.
- Secundario: 44 dp, píldora, contorno 1 dp `outline`, texto `primary` 14 sp/500. Dos secundarios lado a lado se reparten el ancho (Google Maps / Waze, Otra app / Copiar enlace).
- WhatsApp (Invitar): fondo `#1B6B3A` (`secondary`), ícono de WhatsApp.

### Banner de anuncio (R-16)
Franja de 58 dp en el `bottomBar` del `Scaffold`, nunca encima del contenido. Así el botón flotante y el contenido quedan arriba del banner.

### Botón "Ver mi angelito" (R-15)
Ancho completo, 52 dp, dentro de la tarjeta de su angelito (ver `Angelito`, `Etapa4-MiAngelito`).

### Hoja de confirmación del sorteo (R-26)
`ModalBottomSheet` como en `Etapa3-ConfirmarSorteo`: cuántos participan, exclusiones, opción "Solo organizo",
qué pasa después y el botón "Sortear ahora".

## Tipografía

| Uso | Tamaño | Peso |
| --- | --- | --- |
| Título en la barra superior (64 dp de alto) | 20 sp | 500 |
| Título de tarjeta destacada | 20 sp | 500 |
| Filas, valores, títulos de sección | 15 sp | 400–500 |
| Texto de apoyo | 13–14 sp | 400 |
| Etiquetas, chips, pasos | 12 sp | 500–700 |
| Botones | 14–16 sp | 500 |

En caso de duda, el valor exacto está en el `html/` de esa pantalla (px = dp, y en texto px = sp).

## Pantallas adaptables (R-01 a R-04)
- Teléfono pequeño (`Main`, `CrearCuenta`): pestañas Entrar / Crear cuenta arriba y "Continuar con Google" visible sin deslizar. `verticalScroll` + `imePadding`.
- Tablet o plegable abierto (`Tablet`): riel de navegación a la izquierda y lista + detalle lado a lado
  (`NavigationSuiteScaffold`, `ListDetailPaneScaffold`). Formularios con ancho máximo de 600 dp, centrados.

## Mapa (R-19, R-20, R-24, R-25)
- Librería: MapLibre (maplibre-compose o MapLibre Native android-sdk). Sin clave y sin cuenta de facturación.
- Estilo: `https://tiles.openfreemap.org/styles/liberty` (o `positron`). La URL se lee de **Remote Config**
  (`map_style_url`) con ese valor por defecto, para cambiar de proveedor sin publicar.
- Detalle del grupo: **imagen fija** del mapa (MapSnapshotter guardada en caché en disco) con el pin, nombre del lugar,
  dirección y botones Google Maps (intent `geo:`) y Waze (`https://waze.com/ul?ll=LAT,LON&navigate=yes`).
- Elegir lugar (`ElegirLugar`): mapa interactivo, pin fijo en el centro, campo de búsqueda y botón Buscar.
- Crédito siempre visible: "© OpenFreeMap © OpenStreetMap".
- Búsqueda: primero `android.location.Geocoder`; si no hay resultados, Photon o Nominatim solo al tocar Buscar
  (nada de autocompletar), máximo 1 por segundo, User-Agent propio, resultados en caché.
  Política: https://operations.osmfoundation.org/policies/nominatim/
- Quitar osmdroid cuando MapLibre funcione.

## QR (R-10)
Escanear con Google Code Scanner (`com.google.android.gms:play-services-code-scanner`): no pide permiso de cámara.
Acepta el enlace de invitación o el código de 6 caracteres y abre la vista previa del grupo.
