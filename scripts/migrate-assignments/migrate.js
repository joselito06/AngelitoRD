/**
 * Migración de una sola vez [S-03]
 *
 * Mueve el mapa `assignments` (giverId -> receiverId) que vive en el documento
 * de cada grupo a la subcolección angelito_groups/{id}/assignments/{giverId},
 * y BORRA el campo del documento del grupo (que es lo que deja ver el sorteo).
 *
 * Funciona en el plan gratis (Spark): corre en tu computadora con el Admin SDK.
 *
 * Uso:
 *   1. Consola de Firebase > Configuración del proyecto > Cuentas de servicio >
 *      "Generar nueva clave privada". Guarda el JSON FUERA del repositorio
 *      (o en esta carpeta como service-account.json, que está en .gitignore).
 *   2. En esta carpeta:
 *        npm install
 *        set GOOGLE_APPLICATION_CREDENTIALS=C:\ruta\a\service-account.json   (cmd)
 *        $env:GOOGLE_APPLICATION_CREDENTIALS="C:\ruta\a\service-account.json" (PowerShell)
 *        npm run dry-run                              # muestra el proyecto y lo que haría
 *        npm run apply -- --project angelitord-dev    # aplica, solo si la clave es de ese proyecto
 *   3. Borra la clave cuando termines (y revócala en la consola).
 *
 * Se puede correr más de una vez: los grupos ya migrados no tienen el campo.
 *
 * Antes de cambiar nada, con --apply guarda una copia de los mapas en
 * backup-assignments-<fecha>.json (está en .gitignore: contiene los sorteos
 * completos; no compartirlo y borrarlo cuando ya no haga falta).
 * Para volver atrás: node restore.js backup-assignments-<fecha>.json
 */

const fs = require("fs");
const { connect } = require("./project");

const APPLY = process.argv.includes("--apply");

// Muestra el proyecto; para --apply exige --project <id> igual al de la clave
const { db, admin } = connect({ apply: APPLY });

function isValidCycle(assignments, members) {
  const givers = Object.keys(assignments);
  const receivers = Object.values(assignments);
  if (givers.length === 0) return false;
  if (new Set(receivers).size !== receivers.length) return false; // nadie recibe dos veces
  if (givers.some((g) => assignments[g] === g)) return false; // nadie se toca a sí mismo
  const all = new Set(members);
  return givers.every((g) => all.has(g)) && receivers.every((r) => all.has(r));
}

async function main() {
  console.log(APPLY ? "== MODO APLICAR ==" : "== MODO PRUEBA (no cambia nada; usa --apply) ==");

  const groups = await db.collection("angelito_groups").get();

  // Copia de seguridad de todos los mapas antes de tocar nada
  const backup = {};
  for (const doc of groups.docs) {
    const assignments = doc.data().assignments;
    if (assignments !== undefined) backup[doc.id] = assignments;
  }
  if (APPLY && Object.keys(backup).length > 0) {
    const file = `backup-assignments-${new Date().toISOString().replace(/[:.]/g, "-")}.json`;
    fs.writeFileSync(file, JSON.stringify(backup, null, 2));
    console.log(`Copia de seguridad guardada en ${file} (${Object.keys(backup).length} grupos)\n`);
  }

  let migrated = 0;
  let cleared = 0;
  let skipped = 0;

  for (const doc of groups.docs) {
    const data = doc.data();
    const assignments = data.assignments;

    if (assignments === undefined) {
      skipped++;
      continue;
    }

    const count = assignments ? Object.keys(assignments).length : 0;
    const drawn = ["ASSIGNED", "REVEALED", "COMPLETED"].includes(data.status);

    // Mapa vacío o grupo sin sorteo: solo se borra el campo
    if (count === 0 || !drawn) {
      console.log(`- ${doc.id} (${data.status}): quitar campo assignments (${count} entradas, sin sorteo activo)`);
      if (APPLY) {
        await doc.ref.update({ assignments: admin.firestore.FieldValue.delete() });
      }
      cleared++;
      continue;
    }

    if (!isValidCycle(assignments, data.members || [])) {
      console.warn(`! ${doc.id}: el sorteo guardado no es válido; se migra igual, revísalo a mano`);
    }

    console.log(`+ ${doc.id} (${data.status}): mover ${count} asignaciones a la subcolección`);
    if (APPLY) {
      const batch = db.batch();
      for (const [giverId, receiverId] of Object.entries(assignments)) {
        batch.set(doc.ref.collection("assignments").doc(giverId), { receiverId });
      }
      batch.update(doc.ref, { assignments: admin.firestore.FieldValue.delete() });
      await batch.commit(); // todo o nada por grupo
    }
    migrated++;
  }

  console.log(`\nGrupos migrados: ${migrated} · campo vacío quitado: ${cleared} · ya estaban bien: ${skipped}`);
  if (!APPLY) console.log("Nada se cambió. Para aplicar: npm run apply -- --project <id>");
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
