# Pendientes antes de publicar

Claude Agent: lee este archivo al terminar cada fase y recuérdale al dueño los puntos sin marcar.

- [ ] **Quitar el token de depuración de App Check del emulador.** Firebase Console → App Check → app
      `com.jbncode.angelitord.dev` → ⋮ → Administrar tokens de depuración → borrar el token "Emulador"
      (empieza con `e45d96a2`). Hacerlo cuando termine el rediseño y la fase 4, antes de publicar.
- [ ] Confirmar App Check en la app de producción: Play Integrity configurado y, cuando las métricas
      muestren casi todo verificado, activar "Aplicar" para Firestore.
- [ ] SHA-256 de producción en `hosting/.well-known/assetlinks.json` (hoy está en ceros) y desplegar Hosting.
- [ ] Publicar la política de privacidad en Firebase Hosting (por ejemplo `/privacidad`) y poner ese enlace en Google Play.
- [ ] Un solo correo de soporte en toda la app (hoy hay cuatro distintos).
- [ ] Orden de publicación: app + `min_version_required` → reglas → migraciones con `--project`.
- [ ] Borrar la clave de cuenta de servicio después de las migraciones.
- [ ] Política de privacidad: mencionar que el mapa usa OpenFreeMap y que, si el teléfono no encuentra
      una dirección, el texto buscado se envía a Nominatim (OpenStreetMap). Sin datos de la cuenta.
- [ ] (Opcional) Crear `map_style_url` y `map_style_url_dark` en Remote Config solo si se quiere cambiar
      el estilo del mapa; si no existen, la app usa OpenFreeMap liberty y dark.
