/**
 * Conexión común de los scripts: dice a qué proyecto se conecta y, para APLICAR cambios,
 * exige --project <id> igual al proyecto de la clave. Así no se migra prod por error con
 * la clave equivocada.
 *
 *   node migrate.js                                  # prueba: muestra el proyecto, no cambia nada
 *   node migrate.js --apply --project angelitord-dev # aplica, solo si la clave es de ese proyecto
 */

const fs = require("fs");
const admin = require("firebase-admin");

/** Valor de --project <id> o --project=<id>, o null. */
function projectArg(argv) {
  const i = argv.findIndex((a) => a === "--project" || a.startsWith("--project="));
  if (i < 0) return null;
  const arg = argv[i];
  return arg.includes("=") ? arg.split("=")[1] : argv[i + 1] ?? null;
}

/** Proyecto real y de dónde salió: la clave de la cuenta de servicio, o el emulador. */
function detectProject() {
  const emulator = process.env.FIRESTORE_EMULATOR_HOST;
  if (emulator) {
    const id = process.env.GCLOUD_PROJECT || process.env.GOOGLE_CLOUD_PROJECT;
    return { id, source: `emulador ${emulator}` };
  }
  const keyFile = process.env.GOOGLE_APPLICATION_CREDENTIALS;
  if (keyFile && fs.existsSync(keyFile)) {
    const id = JSON.parse(fs.readFileSync(keyFile, "utf8")).project_id;
    return { id, source: `clave ${keyFile}` };
  }
  return { id: process.env.GOOGLE_CLOUD_PROJECT || null, source: "credenciales por defecto de la computadora" };
}

/**
 * Inicializa firebase-admin y devuelve { db, admin, projectId }.
 * Con apply = true termina el proceso si falta --project o no coincide.
 */
function connect({ apply, argv = process.argv }) {
  const { id, source } = detectProject();
  const requested = projectArg(argv);

  console.log(`Proyecto: ${id ?? "(no se pudo saber)"}  — ${source}`);

  if (apply) {
    if (!requested) {
      console.error(`\nPara aplicar cambios agrega --project <id>, por ejemplo --project ${id ?? "angelitord-dev"}.`);
      process.exit(2);
    }
    if (!id || requested !== id) {
      console.error(`\nPediste --project ${requested}, pero la clave es de "${id ?? "desconocido"}". No se cambia nada.`);
      process.exit(2);
    }
  } else if (requested && requested !== id) {
    console.warn(`(Ojo: pediste --project ${requested}, pero la clave es de "${id}".)`);
  }

  admin.initializeApp({ credential: admin.credential.applicationDefault(), projectId: id ?? undefined });
  return { db: admin.firestore(), admin, projectId: id };
}

module.exports = { connect, projectArg };
