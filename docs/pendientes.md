# Pendientes antes de publicar

Claude Agent: lee este archivo al terminar cada fase y recuérdale al dueño los puntos sin marcar.

- [ ] **Quitar el token de depuración de App Check del emulador.** Firebase Console → App Check → app
      `com.jbncode.angelitord.dev` → ⋮ → Administrar tokens de depuración → borrar el token "Emulador"
      (empieza con `e45d96a2`). Hacerlo cuando termine el rediseño y la fase 4, antes de publicar.
- [ ] Confirmar App Check en la app de producción: Play Integrity configurado y, cuando las métricas
      muestren casi todo verificado, activar "Aplicar" para Firestore.
- [ ] Correos de Authentication con página propia [R-35]: app web registrada, clave web restringida, Hosting
      desplegado y URL de acción en las plantillas, en dev y prod (`docs/pendientes-consola.md`, paso 4).
      Si se activa App Check "Aplicar" para Authentication, antes agregar reCAPTCHA a `hosting/auth/action.js`.
- [ ] Política de privacidad en Google Play: ya está desplegada (13 dic 2026); falta poner
      `https://angelitoklk.com/privacidad` en Play Console (y `/terminos` si la ficha lo pide) [R-38].
- [ ] SHA-256 de la firma de Play en `hosting/.well-known/assetlinks.json` (`docs/publicacion.md`, 0.5 b) y
      volver a desplegar Hosting en prod. Restringir la clave web también para angelitoklk.com
      (`docs/pendientes-consola.md`, 4 b) [R-38].
- [x] Un solo correo de soporte en toda la app: `AppInfo.SUPPORT_EMAIL` (soporte@angelitoklk.com).
- [ ] Nombre nuevo "Angelito KLK" fuera del código [R-37]: crear el buzón soporte@angelitoklk.com (la app,
      la política y los términos ya lo muestran) y cambiar el nombre en Play Console (ficha de la tienda),
      Firebase (nombre público y plantillas de correo, `docs/pendientes-consola.md`), la pantalla de
      consentimiento de Google Cloud ("Continuar con Google"), AdMob y el canal de YouTube de Ayuda.
      Revisar que el ícono y las imágenes de la tienda no digan "RD". Desplegar Hosting para las páginas nuevas.
- [ ] Orden de publicación: app + `min_version_required` → reglas → migraciones con `--project`.
- [ ] Borrar la clave de cuenta de servicio después de las migraciones.
- [ ] `activeUntil` [R-48]: índices (`firestore:indexes`) y `scripts/backfill-active-until` en dev y prod en el
      orden de `docs/publicacion.md` (sección "Versión con Activos y Archivados"), y el script otra vez
      después de las reglas.
- [ ] Grupo extra con video [R-47]: crear en AdMob el bloque bonificado `klk_rewarded_organizador` y pegar
      su ID en `rewardedOrganizerId` (inicio de `app/build.gradle.kts`). Mientras esté vacío, en release el
      4.º grupo se crea sin video. (Opcional) crear `free_active_groups` en Remote Config (por defecto 3).
- [x] Política de privacidad: mencionar que el mapa usa OpenFreeMap y que, si el teléfono no encuentra
      una dirección, el texto buscado se envía a Nominatim (OpenStreetMap). Sin datos de la cuenta.
- [ ] (Opcional) Crear `map_style_url` y `map_style_url_dark` en Remote Config solo si se quiere cambiar
      el estilo del mapa; si no existen, la app usa OpenFreeMap liberty y dark.
