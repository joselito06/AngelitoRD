# Pruebas de firestore.rules y de los scripts de migración

Corren en el **emulador local**: no tocan dev ni prod y no piden iniciar sesión (proyecto `demo-angelitord`).

- `rules.test.js`: `helpers.js` repite las escrituras de `AngelitoRepository.kt` (mismos campos, lotes y transacciones) y comprueba qué permiten las reglas. ✅ = la app debe poder hacerlo; ❌ = las reglas deben rechazarlo.
- `scripts.test.js`: corre `scripts/migrate-assignments/*.js` **sin cambios** contra el emulador.
- `dev-probe.cjs`: el emulador **no aplica** el límite de 20 `get()` por lote, así que el sorteo con muchos miembros hay que probarlo en dev (ver el archivo).

## Ejecutar (PowerShell)

```powershell
cd firestore-tests
npm.cmd install          # una vez (npm.ps1 está bloqueado por la política de ejecución)
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"   # el emulador necesita Java
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
npm.cmd test             # todo (unos 40 s)
npm.cmd run test:scripts # solo los scripts
```

Si cambias `firestore.rules` o una escritura del repositorio, cambia también `helpers.js` y vuelve a correrlas.

`firebase-admin` se queda en la versión 13: con la 14 los scripts fallan (`admin.credential` ya no existe).
