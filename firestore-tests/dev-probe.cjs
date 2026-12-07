/**
 * Prueba del límite de lecturas de las reglas en el proyecto DEV (el emulador no lo aplica).
 *
 * Crea en angelitord-dev un grupo READY con N miembros (tú como admin y N-1 miembros de
 * prueba que no existen en Auth). Desde la app dev: Sortear, ver tu angelito, Disolver y
 * Eliminar. Si alguna da "permiso denegado", las reglas pasan del límite de 20 get() por lote.
 *
 * Solo funciona con una clave de cuenta de servicio de DEV (se niega con cualquier otro proyecto).
 *
 *   $env:GOOGLE_APPLICATION_CREDENTIALS = "C:\claves\angelitord-dev.json"
 *   node dev-probe.cjs seed <tu-UID-de-dev> 50     # crea el grupo (por defecto 50 miembros)
 *   node dev-probe.cjs clean                       # borra los grupos de prueba que queden
 *
 * Opciones del sorteo [S-09, S-10]:
 *   --solo-organizo     tú no participas: se sortean los otros N-1
 *   --exclusiones 20    20 parejas de miembros de prueba que no pueden tocarse
 *   node dev-probe.cjs seed <UID> 50 --solo-organizo --exclusiones 20
 */

const admin = require("firebase-admin");

const DEV_PROJECT = "angelitord-dev";
const MARK = "dev-probe: grupo de prueba, se puede borrar";

admin.initializeApp({ credential: admin.credential.applicationDefault() });
const db = admin.firestore();

async function checkProject() {
  const keyFile = process.env.GOOGLE_APPLICATION_CREDENTIALS;
  if (!keyFile) throw new Error("Falta $env:GOOGLE_APPLICATION_CREDENTIALS (clave de dev).");
  const projectId = JSON.parse(require("fs").readFileSync(keyFile, "utf8")).project_id;
  if (projectId !== DEV_PROJECT) {
    console.error(`La clave es del proyecto "${projectId}". Este script solo corre en ${DEV_PROJECT}.`);
    process.exit(1);
  }
}

async function seed(adminUid, size, { organizerOnly = false, exclusionCount = 0 } = {}) {
  if (!adminUid) throw new Error("Falta tu UID de dev (Consola > Authentication).");
  const adminUser = await db.collection("users").doc(adminUid).get();
  if (!adminUser.exists) throw new Error(`users/${adminUid} no existe en dev. ¿Es el UID correcto?`);

  const fakes = Array.from({ length: size - 1 }, (_, i) => `prueba-${String(i + 1).padStart(2, "0")}`);
  const members = [adminUid, ...fakes];
  const memberNames = { [adminUid]: adminUser.get("name") || "Admin" };
  fakes.forEach((uid, i) => { memberNames[uid] = `Prueba ${i + 1}`; });

  // Parejas seguidas de miembros de prueba (01|02, 03|04, …): siempre se puede sortear
  const key = (a, b) => (a < b ? `${a}|${b}` : `${b}|${a}`);
  const exclusions = [];
  for (let i = 0; i + 1 < fakes.length && exclusions.length < exclusionCount; i += 2) {
    exclusions.push(key(fakes[i], fakes[i + 1]));
  }

  const ref = db.collection("angelito_groups").doc();
  await ref.set({
    groupName: `Prueba ${size} miembros`,
    adminId: adminUid,
    members,
    memberNames,
    inviteCode: "",
    pendingRequests: [],
    wishlists: {},
    viewedBy: [],
    blocked: {},
    exclusions,
    organizerOnlyUid: organizerOnly ? adminUid : "",
    status: "READY",
    drawnAt: null,
    budget: null,
    eventDate: null,
    description: MARK,
    createdAt: Date.now(),
    revealedAt: null,
    isLocked: false,
    locationName: "",
    locationLatitude: null,
    locationLongitude: null,
    locationAddress: "",
    locationPlaceName: "",
  });
  console.log(`Grupo creado: ${ref.id} (${size} miembros${organizerOnly ? ", tú solo organizas" : ""}` +
    `${exclusions.length ? `, ${exclusions.length} exclusiones` : ""}). Ábrelo en la app dev con tu cuenta.`);
}

async function clean() {
  const groups = await db.collection("angelito_groups").where("description", "==", MARK).get();
  for (const doc of groups.docs) {
    await db.recursiveDelete(doc.ref);
    console.log(`Borrado ${doc.id}`);
  }
  console.log(`Grupos de prueba borrados: ${groups.size}`);
}

(async () => {
  await checkProject();
  const args = process.argv.slice(2);
  const [cmd, uid, n] = args.filter((a, i) => !a.startsWith("--") && !args[i - 1]?.startsWith("--exclusiones"));
  const opt = (name) => args.indexOf(name);
  if (cmd === "seed") {
    await seed(uid, Number(n || 50), {
      organizerOnly: opt("--solo-organizo") >= 0,
      exclusionCount: opt("--exclusiones") >= 0 ? Number(args[opt("--exclusiones") + 1] || 10) : 0,
    });
  }
  else if (cmd === "clean") await clean();
  else console.log("Uso: node dev-probe.cjs seed <UID> [miembros] | node dev-probe.cjs clean");
})().catch((e) => { console.error(e.message || e); process.exit(1); });
