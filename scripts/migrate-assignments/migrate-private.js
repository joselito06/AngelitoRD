/**
 * Migración de una sola vez [SD-05]
 *
 * Mueve el correo y el token de users/{uid} a users/{uid}/private/data, que solo lee su
 * dueño, y los BORRA del perfil público. La app ya lo hace sola al abrirse; este script es
 * para quienes no la vuelvan a abrir.
 *
 * Uso: igual que migrate.js (misma carpeta, misma clave de cuenta de servicio).
 *   npm run private-dry-run    # solo cuenta
 *   npm run private-apply      # aplica los cambios
 *
 * Se puede correr más de una vez: los perfiles ya migrados no tienen esos campos.
 */

const admin = require("firebase-admin");

const APPLY = process.argv.includes("--apply");
const FIELDS = ["email", "fcmToken", "phoneNumber"];

admin.initializeApp({ credential: admin.credential.applicationDefault() });
const db = admin.firestore();

async function main() {
  console.log(APPLY ? "== MODO APLICAR ==" : "== MODO PRUEBA (no cambia nada; usa --apply) ==");

  const users = await db.collection("users").get();
  let moved = 0;

  for (const doc of users.docs) {
    const data = doc.data();
    if (!FIELDS.some((field) => field in data)) continue;
    moved++;
    if (!APPLY) continue;

    const privateRef = doc.ref.collection("private").doc("data");
    const current = (await privateRef.get()).data() || {};
    // Lo que ya guardó la app nueva es más reciente: no pisarlo
    const privateData = { ...current };
    for (const field of ["email", "fcmToken"]) {
      if (!privateData[field] && data[field]) privateData[field] = data[field];
    }

    const batch = db.batch();
    batch.set(privateRef, privateData);
    batch.update(
      doc.ref,
      Object.fromEntries(FIELDS.map((field) => [field, admin.firestore.FieldValue.delete()]))
    );
    await batch.commit(); // todo o nada por usuario
  }

  console.log(`Perfiles con datos privados: ${moved} de ${users.size}`);
  if (!APPLY) console.log("Nada se cambió. Corre `npm run private-apply` para aplicar.");
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
