// Activos y archivados [R-48]: activeUntil en firestore.rules. Ejecutar: npm test.
// ✅ = la app debe poder; ❌ = las reglas deben rechazarlo.

import { after, before, beforeEach, describe, test } from "node:test";
import assert from "node:assert/strict";
import { assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import { doc, serverTimestamp, Timestamp, updateDoc } from "firebase/firestore";
import {
  activeUntilFor, app, createEnv, cycle, DAY, drawnGroupData, eventDateInDays, groupData, HOUR,
  LIFECYCLE_BASELINE_MILLIS, read, seedGroup,
} from "./helpers.js";

const A = "ana", B = "beto", C = "carla", X = "xavi";
const G = "grupo1";

let env;
const as = (uid) => env.authenticatedContext(uid, { email: `${uid}@prueba.com` }).firestore();
const gdoc = (fs, id = G) => doc(fs, "angelito_groups", id);
const ts = (millis) => Timestamp.fromMillis(millis);
const millisOf = async (id = G) => (await read(env, `angelito_groups/${id}`)).activeUntil.toMillis();

before(async () => { env = await createEnv(); });
after(async () => { await env?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

// =====================================================================================
describe("Crear un grupo con activeUntil [R-48]", () => {
  test("✅ sin fecha: ahora + 365 días; con fecha: eventDate + 7 días", async () => {
    const noDate = await app.createGroup(as(A), A);
    const left = (await millisOf(noDate)) - Date.now();
    assert.ok(Math.abs(left - 365 * DAY) < HOUR, `${left}`);

    const date = eventDateInDays(10);
    const dated = await app.createGroup(as(A), A, { eventDate: date });
    assert.equal(await millisOf(dated), date + 7 * DAY);
  });

  test("❌ sin activeUntil, con otro valor o con otro tipo", async () => {
    const base = groupData({ adminId: A, members: [A], status: "PENDING" });
    const { activeUntil, ...without } = base;
    await assertFails(app.createGroupDoc(as(A), A, null, without));
    await assertFails(app.createGroupDoc(as(A), A, null, { ...base, activeUntil: ts(Date.now() + 400 * DAY) }));
    await assertFails(app.createGroupDoc(as(A), A, null, { ...base, activeUntil: ts(Date.now() + 300 * DAY) }));
    await assertFails(app.createGroupDoc(as(A), A, null, { ...base, activeUntil: Date.now() + 365 * DAY }));
    const date = eventDateInDays(5);
    const dated = groupData({ adminId: A, members: [A], status: "PENDING", eventDate: date });
    await assertFails(app.createGroupDoc(as(A), A, null, { ...dated, activeUntil: ts(date + 8 * DAY) }));
    await assertSucceeds(app.createGroupDoc(as(A), A, null, dated));
  });

  test("✅ margen de 24 h por la hora del teléfono; ❌ fuera del margen", async () => {
    const base = groupData({ adminId: A, members: [A], status: "PENDING" });
    const now = Date.now();
    await assertSucceeds(app.createGroupDoc(as(A), A, "g1", { ...base, activeUntil: ts(now + 365 * DAY + 20 * HOUR) }));
    await assertSucceeds(app.createGroupDoc(as(A), A, "g2", { ...base, activeUntil: ts(now + 365 * DAY - 20 * HOUR) }));
    await assertFails(app.createGroupDoc(as(A), A, "g3", { ...base, activeUntil: ts(now + 365 * DAY + 26 * HOUR) }));
  });
});

// =====================================================================================
describe("Escrituras del admin [R-48]", () => {
  test("✅ sortear sin fecha: ahora + 60 días; con fecha: eventDate + 7", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C] }));
    await assertSucceeds(app.performDraw(as(A), G));
    const left = (await millisOf()) - Date.now();
    assert.ok(Math.abs(left - 60 * DAY) < HOUR, `${left}`);

    const date = eventDateInDays(10);
    await seedGroup(env, "g2", groupData({ adminId: A, members: [A, B, C], eventDate: date }));
    await assertSucceeds(app.performDraw(as(A), "g2"));
    assert.equal(await millisOf("g2"), date + 7 * DAY);
  });

  test("❌ sortear sin cambiar activeUntil o con un valor inventado", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C] }));
    // 365 días (lo de antes) ya no vale: sorteado sin fecha son 60
    await assertFails(updateDoc(gdoc(as(A)), {
      status: "ASSIGNED", isLocked: true, lockedBeforeDraw: false, pendingRequests: [], viewedBy: [],
      drawnAt: serverTimestamp(),
    }));
    await assertFails(updateDoc(gdoc(as(A)), {
      status: "ASSIGNED", isLocked: true, lockedBeforeDraw: false, pendingRequests: [], viewedBy: [],
      drawnAt: serverTimestamp(), activeUntil: ts(Date.now() + 365 * DAY),
    }));
  });

  test("✅ disolver: vuelve a 365 días (sin fecha) o eventDate + 7", async () => {
    await seedGroup(env, G, drawnGroupData({ adminId: A, members: [A, B, C] }), { assignments: cycle([A, B, C]) });
    await assertSucceeds(app.dissolveDraw(as(A), G, A));
    const left = (await millisOf()) - Date.now();
    assert.ok(Math.abs(left - 365 * DAY) < HOUR, `${left}`);
  });

  test("✅ completar: activeUntil = completedAt = hora del servidor; ❌ otro valor", async () => {
    const date = eventDateInDays(0);
    await seedGroup(env, G, drawnGroupData({ adminId: A, members: [A, B, C], eventDate: date }),
      { assignments: cycle([A, B, C]) });
    await assertFails(updateDoc(gdoc(as(A)), {
      status: "COMPLETED", wasRevealed: false, completedAt: serverTimestamp(), activeUntil: ts(date + 7 * DAY),
    }));
    await assertFails(updateDoc(gdoc(as(A)), { status: "COMPLETED", wasRevealed: false, completedAt: serverTimestamp() }));
    await assertSucceeds(app.markCompleted(as(A), G, A));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.activeUntil.toMillis(), g.completedAt.toMillis());
    // Ya no sale en Activos
    assert.deepEqual(await app.activeGroups(as(B), B), []);
    assert.deepEqual(await app.archivedGroups(as(B), B, Date.now() + 1000), [G]);
  });

  test("✅ editar sin fecha renueva 365 días; cambiar la fecha la recalcula; ❌ subirlo a mano", async () => {
    const data = groupData({ adminId: A, members: [A, B], activeUntil: ts(Date.now() + 10 * DAY) });
    await seedGroup(env, G, data);
    await assertSucceeds(app.updateGroup(as(A), G, A, { groupName: "Nuevo" }));
    assert.ok(Math.abs((await millisOf()) - Date.now() - 365 * DAY) < HOUR);

    const date = eventDateInDays(20);
    await assertSucceeds(app.updateGroup(as(A), G, A, { groupName: "Nuevo", eventDate: date }));
    assert.equal(await millisOf(), date + 7 * DAY);

    // Con fecha, el admin no puede ponerle otro valor
    await assertFails(updateDoc(gdoc(as(A)), { activeUntil: ts(date + 30 * DAY) }));
    // Ni cambiar la fecha sin recalcularlo
    await assertFails(updateDoc(gdoc(as(A)), { eventDate: eventDateInDays(25) }));
  });

  test("✅ cambios que no lo tocan (aceptar, bloquear, nombre) dejan el valor igual", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C] }));
    await assertSucceeds(app.toggleGroupLock(as(A), G, A));
    await assertSucceeds(app.saveWishlist(as(B), G, B, "Perfume"));
  });

  test("✅ grupo viejo sin activeUntil: lo demás sigue funcionando", async () => {
    const { activeUntil, ...old } = groupData({ adminId: A, members: [A, B, C] });
    await seedGroup(env, G, old);
    await assertSucceeds(app.toggleGroupLock(as(A), G, A));
    await assertSucceeds(app.saveWishlist(as(B), G, B, "Perfume"));
  });
});

// =====================================================================================
describe("Archivar (cualquier miembro) [R-48]", () => {
  test("✅ vencido sin sortear: un miembro lo baja a ahora y pasa a Archivados", async () => {
    const date = eventDateInDays(-2); // el día ya terminó
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C], eventDate: date }));
    assert.deepEqual(await app.activeGroups(as(B), B), [G]);
    await assertSucceeds(app.archiveGroup(as(B), G));
    assert.deepEqual(await app.activeGroups(as(B), B, Date.now() + 1000), []);
    assert.deepEqual(await app.archivedGroups(as(C), C, Date.now() + 1000), [G]);
  });

  test("✅ completado por fecha (sin fecha, 60 días del sorteo) también se puede archivar", async () => {
    const drawnAt = Timestamp.fromMillis(Date.now() - 61 * DAY);
    await seedGroup(env, G, drawnGroupData({
      adminId: A, members: [A, B, C], drawnAt, activeUntil: ts(Date.now() + 2 * HOUR),
    }), { assignments: cycle([A, B, C]) });
    await assertSucceeds(app.archiveGroup(as(C), G));
  });

  test("❌ grupo que sigue en curso; ❌ quien no es miembro; ❌ subirlo; ❌ otro valor", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C], eventDate: eventDateInDays(5) }));
    await assertFails(app.archiveGroup(as(B), G)); // todavía no pasa el evento
    await assertFails(app.archiveGroup(as(A), G)); // tampoco el admin

    const date = eventDateInDays(-2);
    await seedGroup(env, "g2", groupData({ adminId: A, members: [A, B, C], eventDate: date }));
    await assertFails(app.archiveGroup(as(X), "g2"));
    await assertFails(updateDoc(gdoc(as(B), "g2"), { activeUntil: ts(Date.now()) })); // hora del teléfono
    await assertFails(updateDoc(gdoc(as(B), "g2"), { activeUntil: serverTimestamp(), groupName: "x" }));

    // Ya archivado: no se puede subir ni volver a bajar
    await seedGroup(env, "g3", groupData({
      adminId: A, members: [A, B, C], eventDate: date, activeUntil: ts(Date.now() - DAY),
    }));
    await assertFails(app.archiveGroup(as(B), "g3"));
    await assertFails(updateDoc(gdoc(as(B), "g3"), { activeUntil: ts(Date.now() + 30 * DAY) }));
  });
});

// =====================================================================================
describe("Consultas de Mis grupos [R-48]", () => {
  test("✅ activos y archivados por separado, solo los míos", async () => {
    const now = Date.now();
    await seedGroup(env, "activo", groupData({ adminId: A, members: [A, B], activeUntil: ts(now + DAY) }));
    await seedGroup(env, "viejo", groupData({ adminId: A, members: [A, B], activeUntil: ts(now - DAY) }));
    await seedGroup(env, "ajeno", groupData({ adminId: X, members: [X], activeUntil: ts(now + DAY) }));
    assert.deepEqual(await app.activeGroups(as(B), B, now), ["activo"]);
    assert.deepEqual(await app.archivedGroups(as(B), B, now), ["viejo"]);
  });

  test("activeUntilFor sigue la fecha base sin drawnAt (igual que isCompleted)", () => {
    const g = { status: "ASSIGNED", eventDate: null, drawnAt: null };
    assert.equal(activeUntilFor(g).toMillis(), LIFECYCLE_BASELINE_MILLIS + 60 * DAY);
  });
});
