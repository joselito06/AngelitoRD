/**
 * Migración: activeUntil en los grupos que no lo tienen [R-48]
 *
 * Mis grupos ahora pide solo los grupos con activeUntil > ahora (Activos) y, aparte, los que
 * ya vencieron (Archivados). Un grupo SIN el campo no sale en ninguna de las dos consultas, así
 * que hay que calcularlo para todos los grupos viejos. Mismo cálculo que activeUntilFor en
 * app/src/main/java/com/jbncode/angelitord/utils/GroupLifecycle.kt y que firestore.rules:
 *   - status COMPLETED: completedAt (si falta, ahora);
 *   - con eventDate: eventDate + 7 días (sorteado o no);
 *   - sin eventDate y sorteado: drawnAt + 60 días (sin drawnAt, 1/1/2027 + 60);
 *   - sin eventDate y sin sortear: ahora + 365 días (la "última edición" es esta migración).
 *
 * Uso (en esta carpeta, con la clave de la cuenta de servicio en GOOGLE_APPLICATION_CREDENTIALS):
 *   npm install
 *   npm run dry-run                              # muestra el proyecto y cuenta; no cambia nada
 *   npm run apply -- --project angelitord-dev    # aplica, solo si la clave es de ese proyecto
 *
 * Se puede correr más de una vez: los grupos que ya tienen activeUntil no se tocan.
 * Ver docs/publicacion.md (orden de esta versión).
 */

const { connect } = require("./project");

const APPLY = process.argv.includes("--apply");
const DAY = 24 * 60 * 60 * 1000;
const LIFECYCLE_BASELINE_MILLIS = 1_798_761_600_000; // 1/1/2027 UTC
const DRAWN = ["ASSIGNED", "REVEALED", "COMPLETED"];

const { db, admin } = connect({ apply: APPLY });
const { Timestamp } = admin.firestore;

/** Copia de activeUntilFor (GroupLifecycle.kt), en milisegundos. */
function activeUntilFor(g, now) {
  if (g.status === "COMPLETED") return g.completedAt ? g.completedAt.toMillis() : now;
  if (typeof g.eventDate === "number") return g.eventDate + 7 * DAY;
  if (DRAWN.includes(g.status)) {
    const drawn = g.drawnAt && typeof g.drawnAt.toMillis === "function" ? g.drawnAt.toMillis() : LIFECYCLE_BASELINE_MILLIS;
    return drawn + 60 * DAY;
  }
  return now + 365 * DAY;
}

async function main() {
  console.log(APPLY ? "== MODO APLICAR ==" : "== MODO PRUEBA (no cambia nada; usa --apply) ==");

  const now = Date.now();
  const groups = await db.collection("angelito_groups").get();
  let missing = 0, active = 0, archived = 0, already = 0;
  let batch = db.batch();
  let pending = 0;

  for (const doc of groups.docs) {
    const g = doc.data();
    if (g.activeUntil != null) {
      already++;
      continue;
    }
    missing++;
    const until = activeUntilFor(g, now);
    if (until > now) active++; else archived++;
    if (!APPLY) continue;

    batch.update(doc.ref, { activeUntil: Timestamp.fromMillis(until) });
    pending++;
    if (pending === 400) { // límite de 500 escrituras por lote
      await batch.commit();
      batch = db.batch();
      pending = 0;
    }
  }
  if (APPLY && pending > 0) await batch.commit();

  console.log(`Grupos sin activeUntil: ${missing} de ${groups.size} · quedan activos: ${active} · archivados: ${archived} · ya lo tenían: ${already}`);
  if (!APPLY) console.log("Nada se cambió. Para aplicar: npm run apply -- --project <id>");
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
