# Dominio angelitoklk.com · pasos en Porkbun y Firebase

No hace falta Cloudflare. Usa el DNS de Porkbun (el que viene con el dominio). Si ya cambiaste los
nameservers a Cloudflare, todo funciona igual, pero cada registro para Firebase debe estar en
"DNS only" (nube gris), no "Proxied": si no, Firebase no puede emitir el certificado SSL.

Haz los pasos en este orden. Cada cambio de DNS puede tardar de minutos a 24 horas.

## 1. Sitio web (Firebase Hosting de prod)

1. Firebase Console (proyecto prod) → Hosting → sitio `angelitord-120de` → **Agregar dominio personalizado**
   → `angelitoklk.com`.
2. Firebase muestra registros (TXT de verificación y A). Cópialos en Porkbun:
   Domain Management → angelitoklk.com → **DNS** → agrega cada uno. En "Host" deja vacío para la raíz.
   Borra los registros A, ALIAS o CNAME que Porkbun puso por defecto en la raíz y en `*`
   (los de "parking"), o chocarán.
3. Repite con `www.angelitoklk.com` y elige **redirigir a angelitoklk.com**.
4. Espera a que Firebase diga "Conectado" y que `https://angelitoklk.com` abra tu página con candado.

## 2. Sitio de dev

En el proyecto dev → Hosting → Agregar dominio → `dev.angelitoklk.com`. Copia sus registros en Porkbun
con Host = `dev`.

## 3. Autenticación

1. Authentication → Configuración → **Dominios autorizados** → agrega `angelitoklk.com`
   (y `dev.angelitoklk.com` en dev).
2. Authentication → **Plantillas** → en una plantilla ✏️ → **Personalizar dominio** → `angelitoklk.com`.
   Firebase muestra registros TXT (SPF y verificación) y CNAME (DKIM). Agrégalos en Porkbun.
3. **Ojo con el SPF:** un dominio solo puede tener UN registro TXT que empiece con `v=spf1`. Si también
   usas el reenvío de correo de Porkbun (paso 4), junta los dos en uno solo, por ejemplo:
   `v=spf1 include:_spf.porkbun.com include:_spf.firebasemail.com ~all`
   (usa exactamente los "include" que te muestren Porkbun y Firebase).
4. Cuando Firebase diga "Verificación completada", toca **Aplicar dominio personalizado**.
   Los correos saldrán de `noreply@angelitoklk.com`.
5. En cada plantilla: **Personalizar URL de acción** → `https://angelitoklk.com/auth/action`.

## 4. Correo de soporte gratis

Porkbun → angelitoklk.com → ícono de sobre (EMAIL) → **Email Forwarding** → crea `soporte` y que
reenvíe a tu Gmail. Es gratis (hasta 20 direcciones). Solo recibe: si respondes, la respuesta sale
desde tu Gmail.

## 5. Después, en las consolas

- Firebase → Configuración del proyecto → Nombre público: `Angelito KLK`; correo de asistencia:
  soporte@angelitoklk.com. Plantillas: nombre del remitente `Angelito KLK`.
- Google Cloud → APIs y servicios → **Pantalla de consentimiento / Branding**: nombre de la app,
  logo, dominio autorizado angelitoklk.com y enlaces a /privacidad y /terminos (lo que se ve en
  "Continuar con Google"). Si subes logo, Google puede pedir verificar la marca.
- Google Play Console → ficha de la tienda: nombre "Angelito KLK", ícono, política de privacidad
  `https://angelitoklk.com/privacidad`. Cambiar el nombre de la app pasa por revisión.
- AdMob → la app: cambia el nombre.

## 6. Comprobar

- `https://angelitoklk.com/.well-known/assetlinks.json` abre y muestra el JSON.
- Un enlace `https://angelitoklk.com/j/ABC123` abre la app directamente (sin preguntar con qué abrir).
- Pide "Olvidé mi contraseña": el correo llega de "Angelito KLK <noreply@angelitoklk.com>" y el enlace
  abre tu página.
