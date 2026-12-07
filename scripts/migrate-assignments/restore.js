/**
 * Volver atrás la migración de asignaciones [S-03]
 *
 * Vuelve a poner el mapa `assignments` en el documento de cada grupo a partir de la
 * copia que guardó migrate.js. Solo hace falta si hay que regresar a una versión
 * vieja de la app (que lee el mapa del grupo) Y a las reglas viejas.
 * No borra la subcolección assignments/ (la app nueva la sigue usando).
 *
 * Uso (con GOOGLE_APPLICATION_CREDENTIALS configurada, igual que migrate.js):
 *   node restore.js backup-assignments-<fecha>.json                                   # solo muestra
 *   node restore.js backup-assignments-<fecha>.json --apply --project angelitord-dev  # aplica
 */

const fs = require("fs");
const { connect } = require("./project");

const file = process.argv[2];
const APPLY = process.argv.includes("--apply");

if (!file || !fs.existsSync(file)) {
  console.error("Uso: node restore.js backup-assignments-<fecha>.json [--apply --project <id>]");
  process.exit(1);
}

// Muestra el proyecto; para --apply exige --project <id> igual al de la clave
const { db } = connect({ apply: APPLY });

async function main() {
  const backup = JSON.parse(fs.readFileSync(file, "utf8"));
  console.log(APPLY ? "== MODO APLICAR ==" : "== MODO PRUEBA (no cambia nada; usa --apply) ==");

  for (const [groupId, assignments] of Object.entries(backup)) {
    const ref = db.collection("angelito_groups").doc(groupId);
    const snap = await ref.get();
    if (!snap.exists) {
      console.log(`- ${groupId}: el grupo ya no existe, se omite`);
      continue;
    }
    console.log(`+ ${groupId}: restaurar ${Object.keys(assignments || {}).length} asignaciones en el grupo`);
    if (APPLY) await ref.update({ assignments });
  }
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
