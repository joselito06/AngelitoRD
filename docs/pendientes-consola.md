# Pasos en la consola de Firebase (sin código, gratis)

Hazlos en prod (angelitord-120de) y en dev.

1. ⚙️ Configuración del proyecto → General → **Nombre público**: `Angelito KLK`.
   **Correo electrónico de asistencia**: soporte@angelitoklk.com (debe existir el buzón) [R-37].
   (Este nombre sale en los correos como %APP_NAME% y en la pantalla de "Continuar con Google".)
2. Authentication → **Plantillas**. En cada una (verificación, restablecer contraseña, cambio de correo):
   - ✏️ → **Nombre del remitente**: `Angelito KLK`
   - **Responder a**: soporte@angelitoklk.com
   - **Asunto**: por ejemplo "Restablece tu contraseña de Angelito KLK".
   - En "Restablecer contraseña" también puedes cambiar el mensaje.
3. La dirección del remitente (noreply@angelitord-120de.firebaseapp.com) no se puede cambiar sin un dominio propio.
4. **Página propia para los enlaces de los correos [R-35]** (`hosting/auth/action.html`). Primero en dev, luego en prod.

   a) **Registrar una app web** (solo para tener la configuración web; no hace falta el SDK ni "Configurar Hosting"):
      ⚙️ Configuración del proyecto → General → Tus apps → **Agregar app** → Web `</>` → apodo `Angelito KLK web`
      → Registrar → Continuar a la consola. La página la lee sola desde `/__/firebase/init.json`.

   b) **Restringir la clave web** (no es secreta, pero solo debe servir desde estos sitios):
      Google Cloud Console → proyecto `angelitord-120de` → APIs y servicios → **Credenciales** →
      la clave que coincide con `apiKey` de la app web (suele llamarse "Browser key (auto created by Firebase)").
      **No toques la clave de Android.**
      - Restricciones de aplicaciones → **Sitios web**:
        `https://angelitord-120de.web.app/*`, `https://angelitord-120de.firebaseapp.com/*`,
        `https://angelitord.web.app/*`, `https://angelitord.firebaseapp.com/*`
      - Restricciones de API → Restringir clave → **Identity Toolkit API** y **Token Service API**.
      - En dev, lo mismo con `https://angelitord-dev.web.app/*` y `https://angelitord-dev.firebaseapp.com/*`.
      - Los cambios tardan hasta 5 minutos.

   c) **Desplegar Hosting:** `firebase deploy --only hosting --project dev` (y luego `--project prod`).
      En prod el destino `invite` despliega en `angelitord` y en `angelitord-120de`: si todavía no creaste el
      sitio `angelitord` (docs/publicacion.md, 0.5 a), créalo o quítalo de `.firebaserc`, o el despliegue falla.
      Comprueba que `https://angelitord-120de.web.app/auth/action` muestra "Este enlace ya no sirve" (sin parámetros).

   d) **URL de acción en las plantillas:** Authentication → **Plantillas** → abre cualquier plantilla
      (Verificación de dirección de correo, Restablecimiento de contraseña, Cambio de dirección de correo) → ✏️ →
      abajo, **Personalizar URL de acción** →
      - prod: `https://angelitord-120de.web.app/auth/action`
      - dev: `https://angelitord-dev.web.app/auth/action`
      → Guardar. La URL es la misma para todas las plantillas: revísalo abriendo las otras.

   e) **Idioma:** la app manda el idioma en cada correo. Firebase traduce las plantillas que no cambiaste; si
      personalizaste el asunto o el mensaje (paso 2), comprueba en dev con la app en inglés que el correo no
      llegue en español. Si llega en español, deja el asunto con el texto de Firebase.

   f) **Probar en dev:** app en inglés → "Olvidé mi contraseña" → el correo y la página en inglés → contraseña
      nueva → "Open Angelito KLK" abre la app. Lo mismo con una cuenta nueva (verificar correo).

   g) **App Check:** la página no tiene proveedor de App Check. **No actives "Aplicar" para Authentication**
      sin registrar antes un proveedor reCAPTCHA para la app web y agregarlo a `hosting/auth/action.js`;
      si no, los enlaces de los correos dejan de funcionar.
