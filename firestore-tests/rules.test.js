// Pruebas de firestore.rules en el emulador. Ejecutar: npm test (en esta carpeta).
// Cada prueba empieza con la base vacía. ✅ = la app debe poder; ❌ = las reglas deben rechazarlo.

import { after, before, beforeEach, describe, test } from "node:test";
import assert from "node:assert/strict";
import { assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import {
  arrayRemove, arrayUnion, collection, deleteDoc, deleteField, doc, getDoc, getDocs, query, runTransaction,
  serverTimestamp, setDoc, Timestamp, updateDoc, where, writeBatch,
} from "firebase/firestore";
import {
  app, count, createEnv, cycle, DAY, drawnGroupData, eventDateInDays, exclusionKey, groupData, nameOf, read,
  seed, seedGroup,
} from "./helpers.js";

const A = "ana", B = "beto", C = "carla", D = "dario", X = "xavi";
const G = "grupo1";
const CODE = "K7PQX4", CODE2 = "M3RT9Z";

let env;
const as = (uid) => env.authenticatedContext(uid, { email: `${uid}@prueba.com` }).firestore();
const anon = () => env.unauthenticatedContext().firestore();
const gdoc = (fs, id = G) => doc(fs, "angelito_groups", id);

before(async () => { env = await createEnv(); });
after(async () => { await env?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

/** Grupo abierto de 3 (A admin) con código. */
async function openGroup(members = [A, B, C], extra = {}) {
  const data = groupData({ adminId: A, members, inviteCode: CODE, ...extra });
  await seedGroup(env, G, data, { inviteCode: CODE });
  return data;
}

/** Grupo sorteado de 3 (A admin), ciclo A→B→C→A. */
async function drawnGroup(members = [A, B, C], extra = {}) {
  const data = drawnGroupData({ adminId: A, members, inviteCode: CODE, ...extra });
  await seedGroup(env, G, data, { assignments: cycle(members), inviteCode: CODE });
  return data;
}

// =====================================================================================
describe("Cuenta y datos privados [SD-05, C-09, C-10]", () => {
  test("✅ registro: perfil, última actividad, token y correo en private/data", async () => {
    const fs = as(A);
    await assertSucceeds(app.register(fs, A, "Ana"));
    await assertSucceeds(app.saveLastActive(fs, A));
    await assertSucceeds(app.saveFcmToken(fs, A, "token-123", `${A}@prueba.com`));
    await assertSucceeds(app.saveSettings(fs, A));
    const user = await read(env, `users/${A}`);
    assert.equal(user.email, undefined);
    assert.equal(user.fcmToken, undefined);
    assert.ok(user.lastActiveAt);
    assert.equal((await read(env, `users/${A}/private/data`)).email, `${A}@prueba.com`);
  });

  test("✅ primera vez con Google: ensureUserDocument crea el perfil", async () => {
    await assertSucceeds(app.ensureUserDocument(as(A), A, "Ana G"));
    assert.equal((await read(env, `users/${A}`)).name, "Ana G");
  });

  test("❌ el perfil público no acepta correo ni token", async () => {
    await assertFails(setDoc(doc(as(A), "users", A), { userId: A, name: "Ana", email: "a@x.com" }));
  });

  test("❌ lastActiveAt con la hora del teléfono (falsa)", async () => {
    await app.register(as(A), A, "Ana");
    await assertFails(setDoc(doc(as(A), "users", A),
      { lastActiveAt: Timestamp.fromMillis(Date.now() - 40 * DAY) }, { merge: true }));
  });

  test("❌ nombre de más de 50 caracteres", async () => {
    await assertFails(app.register(as(A), A, "x".repeat(51)));
  });

  test("❌ escribir el perfil de otra persona", async () => {
    await app.register(as(A), A, "Ana");
    await assertFails(updateDoc(doc(as(B), "users", A), { name: "Hackeado" }));
  });

  test("❌ leer o escribir private/data ajeno; sin sesión no se lee nada", async () => {
    await app.register(as(A), A, "Ana");
    await app.saveFcmToken(as(A), A, "t", `${A}@prueba.com`);
    await assertSucceeds(getDoc(doc(as(A), "users", A, "private", "data")));
    await assertFails(getDoc(doc(as(B), "users", A, "private", "data")));
    await assertFails(setDoc(doc(as(B), "users", A, "private", "data"), { fcmToken: "mío" }));
    await assertFails(getDoc(doc(anon(), "users", A)));
  });

  test("❌ private/data con un correo que no es el de la sesión", async () => {
    await assertFails(setDoc(doc(as(A), "users", A, "private", "data"), { email: "otro@x.com" }));
  });

  test("❌ user_settings de otra persona", async () => {
    await app.saveSettings(as(A), A);
    await assertFails(getDoc(doc(as(B), "user_settings", A)));
  });

  test("✅ cerrar sesión quita el token", async () => {
    await app.saveFcmToken(as(A), A, "t", null, false);
    await assertSucceeds(app.clearFcmToken(as(A), A));
  });

  test("✅ ocultar y volver a mostrar un grupo [M-13]", async () => {
    await app.register(as(A), A, "Ana");
    await assertSucceeds(app.setGroupHidden(as(A), A, G, true));
    await assertSucceeds(app.setGroupHidden(as(A), A, G, false));
  });

  test("✅ cambiar mi nombre también en memberNames de mis grupos [P-01]", async () => {
    await app.register(as(B), B, "Beto");
    await openGroup();
    await seedGroup(env, "grupo2", drawnGroupData({ adminId: C, members: [C, B, A] }));
    await assertSucceeds(app.updateUserInfo(as(B), B, "Roberto"));
    assert.equal((await read(env, `angelito_groups/${G}`)).memberNames[B], "Roberto");
    assert.equal((await read(env, "angelito_groups/grupo2")).memberNames[B], "Roberto");
  });

  test("❌ cambiar el nombre de otro miembro en memberNames", async () => {
    await openGroup();
    await assertFails(updateDoc(gdoc(as(B)), `memberNames.${C}`, "Otra"));
  });
});

// =====================================================================================
describe("Sin foto de perfil: avatarUrl solo vacío [R-50]", () => {
  const profile = (extra = {}) => ({ userId: A, name: "Ana", createdAt: Date.now(), ...extra });

  test("✅ crear el perfil sin avatarUrl", async () => {
    await assertSucceeds(setDoc(doc(as(A), "users", A), profile()));
  });

  test("✅ crear el perfil con avatarUrl vacío (versiones viejas de la app)", async () => {
    await assertSucceeds(setDoc(doc(as(A), "users", A), profile({ avatarUrl: "" })));
  });

  test("❌ crear o cambiar el perfil con una URL en avatarUrl", async () => {
    await assertFails(setDoc(doc(as(A), "users", A), profile({ avatarUrl: "https://x.com/a.png" })));
    await app.register(as(A), A, "Ana");
    await assertFails(updateDoc(doc(as(A), "users", A), { avatarUrl: "https://x.com/a.png" }));
  });

  test("✅ cambiar el nombre de un perfil viejo con avatarUrl vacío", async () => {
    await seed(env, (fs) => setDoc(doc(fs, "users", A), profile({ avatarUrl: "" })));
    await assertSucceeds(app.updateUserInfo(as(A), A, "Ana María"));
    assert.equal((await read(env, `users/${A}`)).name, "Ana María");
  });
});

// =====================================================================================
describe("Perfiles: leer uno sí, listar todos no", () => {
  test("✅ leer el perfil de otro sabiendo su uid; ❌ listar o consultar la colección", async () => {
    await app.register(as(A), A, "Ana");
    await app.register(as(B), B, "Beto");
    const snap = await assertSucceeds(getDoc(doc(as(B), "users", A)));
    assert.equal(snap.data().name, "Ana");
    await assertFails(getDocs(collection(as(B), "users")));
    await assertFails(getDocs(query(collection(as(B), "users"), where("name", "==", "Ana"))));
    await assertFails(getDocs(query(collection(as(A), "users"), where("userId", "==", A)))); // ni el propio
  });
});

// =====================================================================================
describe("Crear grupo y validaciones [G-03]", () => {
  test("✅ crear grupo y verlo en mi lista (consulta array-contains)", async () => {
    const id = await assertSucceeds(app.createGroup(as(A), A, { budget: 1500, eventDate: eventDateInDays(10) }));
    assert.deepEqual(await app.observeUserGroups(as(A), A), [id]);
  });

  test("✅ fecha del evento = hoy (medianoche UTC)", async () => {
    await assertSucceeds(app.createGroup(as(A), A, { eventDate: eventDateInDays(0) }));
  });

  for (const [caso, opts] of [
    ["nombre vacío", { groupName: "   " }],
    ["nombre de 51 caracteres", { groupName: "x".repeat(51) }],
    ["presupuesto 0", { budget: 0 }],
    ["presupuesto negativo", { budget: -5 }],
    ["fecha de hace 2 días", { eventDate: eventDateInDays(-2) }],
  ]) {
    test(`❌ ${caso}`, async () => {
      await assertFails(app.createGroup(as(A), A, opts));
    });
  }

  test("❌ crear un grupo con otros miembros, ya READY, con código o con nombres ajenos", async () => {
    const col = collection(as(A), "angelito_groups");
    await assertFails(app.createGroupDoc(as(A), A, null, groupData({ adminId: A, members: [A, B], status: "PENDING" })));
    await assertFails(app.createGroupDoc(as(A), A, null, groupData({ adminId: A, members: [A], status: "READY" })));
    await assertFails(app.createGroupDoc(as(A), A, null, groupData({ adminId: A, members: [A], inviteCode: CODE })));
    await assertFails(app.createGroupDoc(as(A), A, null, { ...groupData({ adminId: A, members: [A] }), memberNames: { [A]: "Ana", [B]: "B" } }));
    await assertFails(app.createGroupDoc(as(A), A, null, groupData({ adminId: B, members: [B] })));
  });

  test("✅ editar el grupo; ❌ cambiar la fecha a una pasada; ❌ que lo edite un miembro", async () => {
    await openGroup();
    await assertSucceeds(app.updateGroup(as(A), G, A, { groupName: "Nuevo nombre", eventDate: eventDateInDays(5) }));
    await assertFails(app.updateGroup(as(A), G, A, { groupName: "Nuevo nombre", eventDate: eventDateInDays(-3) }));
    await assertFails(updateDoc(gdoc(as(B)), { groupName: "Mío" }));
  });

  test("✅ cambiar la fecha después del sorteo [S-07 aviso]", async () => {
    await drawnGroup();
    await assertSucceeds(app.updateGroup(as(A), G, A, { groupName: "Angelito de prueba", eventDate: eventDateInDays(3) }));
  });
});

// =====================================================================================
describe("Quién lee qué [E-02, S-03]", () => {
  test("✅ un miembro lee el grupo; ❌ alguien de fuera y sin sesión no", async () => {
    await openGroup();
    await assertSucceeds(getDoc(gdoc(as(B))));
    await assertFails(getDoc(gdoc(as(X))));
    await assertFails(getDoc(gdoc(anon())));
  });

  test("✅ saber si un grupo ya no existe (G-07)", async () => {
    const snap = await assertSucceeds(getDoc(gdoc(as(X), "no-existe")));
    assert.equal(snap.exists(), false);
  });

  test("❌ listar todos los grupos o buscarlos por otro miembro", async () => {
    await openGroup();
    await assertFails(getDocs(collection(as(X), "angelito_groups")));
    await assertFails(getDocs(query(collection(as(X), "angelito_groups"), where("members", "array-contains", A))));
  });

  test("❌ leer la lista de solicitudes siendo miembro pero no admin", async () => {
    await openGroup();
    await assertFails(app.observeJoinRequests(as(B), G));
  });
});

// =====================================================================================
describe("Código de invitación y vista previa [E-02, E-06, E-14]", () => {
  test("✅ el admin crea el código; cualquiera con sesión ve la vista previa", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C] }));
    await assertSucceeds(app.createOrRotateInviteCode(as(A), G, A, false, CODE));
    const p = await assertSucceeds(app.getInvitePreview(as(X), CODE));
    assert.equal(p.groupId, G);
    assert.equal(p.memberCount, 3);
    assert.equal(p.adminName, "Ana");
    await assertFails(app.getInvitePreview(anon(), CODE));
  });

  test("✅ generar código nuevo borra el anterior", async () => {
    await openGroup();
    await assertSucceeds(app.createOrRotateInviteCode(as(A), G, A, true, CODE2));
    assert.equal(await read(env, `invite_codes/${CODE}`), undefined);
    assert.equal((await read(env, `angelito_groups/${G}`)).inviteCode, CODE2);
  });

  test("❌ un miembro que no es admin crea o cambia el código", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C] }));
    const fs = as(B);
    await assertFails(runTransaction(fs, async (tx) => {
      tx.set(doc(fs, "invite_codes", CODE), { groupId: G, groupName: "x", adminName: "x", memberCount: 3, eventDate: null, acceptingMembers: true });
      tx.update(gdoc(fs), "inviteCode", CODE);
    }));
  });

  test("❌ recorrer los códigos, formato inválido, o apuntar un código a otro grupo", async () => {
    await openGroup();
    await assertFails(getDocs(collection(as(X), "invite_codes")));
    await seedGroup(env, "otro", groupData({ adminId: A, members: [A] }));
    // Formato con letras prohibidas (O, I)
    const fs = as(A);
    await assertFails(runTransaction(fs, async (tx) => {
      tx.set(doc(fs, "invite_codes", "OOIIOO"), { groupId: "otro", groupName: "x", adminName: "x", memberCount: 1, eventDate: null, acceptingMembers: true });
      tx.update(gdoc(fs, "otro"), "inviteCode", "OOIIOO");
    }));
    // Mover el código existente a otro grupo
    await assertFails(setDoc(doc(as(A), "invite_codes", CODE), { groupId: "otro", groupName: "x", adminName: "x", memberCount: 1, eventDate: null, acceptingMembers: true }));
  });

  test("✅ el admin actualiza la vista previa; ❌ un miembro no", async () => {
    const g = await openGroup();
    const p = { groupId: G, groupName: g.groupName, adminName: "Ana", memberCount: 3, eventDate: null, acceptingMembers: false };
    await assertSucceeds(app.updateInvitePreview(as(A), CODE, p));
    await assertFails(app.updateInvitePreview(as(B), CODE, p));
  });
});

// =====================================================================================
describe("Solicitudes de entrada [E-07 a E-12]", () => {
  test("✅ solicitar con el código: queda pendiente y el admin la ve", async () => {
    await openGroup();
    await assertSucceeds(app.requestToJoin(as(X), CODE, G, X));
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).pendingRequests, [X]);
    assert.equal((await app.getMyJoinRequest(as(X), G, X)).status, "PENDING");
    assert.deepEqual(await assertSucceeds(app.observeJoinRequests(as(A), G)), [X]);
    // Quien solicita todavía no puede leer el grupo
    await assertFails(getDoc(gdoc(as(X))));
  });

  test("✅ cancelar y volver a solicitar", async () => {
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.cancelJoinRequest(as(X), G, X));
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).pendingRequests, []);
    assert.equal(await read(env, `angelito_groups/${G}/join_requests/${X}`), undefined);
    await assertSucceeds(app.requestToJoin(as(X), CODE, G, X));
  });

  test("✅ aceptar: entra con su nombre y el estado se recalcula", async () => {
    await openGroup([A, B]);
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.acceptJoinRequest(as(A), G, X, A));
    const g = await read(env, `angelito_groups/${G}`);
    assert.deepEqual(g.members, [A, B, X]);
    assert.equal(g.status, "READY");
    assert.equal(g.memberNames[X], nameOf(X));
    assert.deepEqual(g.pendingRequests, []);
    assert.equal(await read(env, `angelito_groups/${G}/join_requests/${X}`), undefined);
    await assertSucceeds(getDoc(gdoc(as(X))));
  });

  test("✅ aceptar todas (una tras otra)", async () => {
    await openGroup([A]);
    await app.requestToJoin(as(B), CODE, G, B);
    await app.requestToJoin(as(C), CODE, G, C);
    await app.requestToJoin(as(D), CODE, G, D);
    for (const uid of [B, C, D]) await assertSucceeds(app.acceptJoinRequest(as(A), G, uid, A));
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).members, [A, B, C, D]);
  });

  /** n personas con solicitud pendiente en un grupo abierto donde solo está A. */
  async function pendingPeople(n) {
    await openGroup([A]);
    const people = Array.from({ length: n }, (_, i) => `p${i}`);
    for (const uid of people) await app.requestToJoin(as(uid), CODE, G, uid);
    return people.map((uid) => ({ uid, name: nameOf(uid) }));
  }

  test("✅ aceptar 8 a la vez en una sola transacción (límite de 20 lecturas) [R-27]", async () => {
    const people = await pendingPeople(8);
    const result = await assertSucceeds(app.acceptJoinRequests(as(A), G, people, A));
    assert.equal(result.accepted.length, 8);
    const g = await read(env, `angelito_groups/${G}`);
    assert.deepEqual(g.members, [A, ...people.map((p) => p.uid)]);
    assert.equal(g.status, "READY");
    assert.deepEqual(g.pendingRequests, []);
    for (const p of people) assert.equal(g.memberNames[p.uid], p.name);
    assert.equal(await count(env, `angelito_groups/${G}/join_requests`), 0);
  });

  test("✅ aceptar 2 a la vez; la que ya no está pendiente se salta [R-27]", async () => {
    const people = await pendingPeople(3);
    await app.cancelJoinRequest(as("p1"), G, "p1");
    const result = await assertSucceeds(app.acceptJoinRequests(as(A), G, people, A));
    assert.deepEqual(result.accepted, ["p0", "p2"]);
    assert.deepEqual(result.skipped, ["p1"]);
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).members, [A, "p0", "p2"]);
  });

  test("❌ aceptar 9 a la vez (máximo 8 por operación) [R-27]", async () => {
    const people = await pendingPeople(9);
    await assertFails(app.acceptJoinRequests(as(A), G, people, A));
  });

  test("❌ aceptar varias dejando la solicitud de una sin borrar [R-27]", async () => {
    await pendingPeople(2);
    const fs = as(A);
    await assertFails(runTransaction(fs, async (tx) => {
      await tx.get(gdoc(fs));
      tx.update(gdoc(fs), {
        members: [A, "p0", "p1"], status: "READY", pendingRequests: [],
        "memberNames.p0": "p0", "memberNames.p1": "p1",
      });
      tx.delete(doc(fs, "angelito_groups", G, "join_requests", "p0"));
    }));
  });

  test("❌ aceptar en lote a una persona que no solicitó [R-27]", async () => {
    await pendingPeople(1);
    const fs = as(A);
    await assertFails(runTransaction(fs, async (tx) => {
      await tx.get(gdoc(fs));
      tx.update(gdoc(fs), {
        members: [A, "p0", X], pendingRequests: [],
        "memberNames.p0": "p0", [`memberNames.${X}`]: "X",
      });
      tx.delete(doc(fs, "angelito_groups", G, "join_requests", "p0"));
    }));
  });

  test("✅ rechazar: ve el rechazo y puede volver a solicitar", async () => {
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.rejectJoinRequest(as(A), G, X, nameOf(X), false));
    assert.equal((await app.getMyJoinRequest(as(X), G, X)).status, "REJECTED");
    await assertSucceeds(app.requestToJoin(as(X), CODE, G, X));
  });

  test("✅ quitar una solicitud rechazada (cancelJoinRequest cae al plan B)", async () => {
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X);
    await app.rejectJoinRequest(as(A), G, X, nameOf(X), false);
    await assertSucceeds(app.cancelJoinRequest(as(X), G, X));
    assert.equal(await read(env, `angelito_groups/${G}/join_requests/${X}`), undefined);
  });

  test("❌ rechazar y bloquear: ya no puede solicitar; ✅ tras desbloquear sí", async () => {
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.rejectJoinRequest(as(A), G, X, nameOf(X), true));
    await assertFails(app.requestToJoin(as(X), CODE, G, X));
    await assertSucceeds(app.unblockUser(as(A), G, X));
    await assertSucceeds(app.requestToJoin(as(X), CODE, G, X));
  });

  test("❌ expulsado: no puede volver a solicitar", async () => {
    await openGroup([A, B, C, D]);
    await assertSucceeds(app.removeMemberFromGroup(as(A), G, D, A));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.blocked[D], nameOf(D));
    assert.equal(g.memberNames[D], undefined);
    await assertFails(app.requestToJoin(as(D), CODE, G, D));
  });

  test("✅ bloquear el grupo cancela las solicitudes; ❌ y ya no se puede solicitar", async () => {
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.toggleGroupLock(as(A), G, A));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.isLocked, true);
    assert.deepEqual(g.pendingRequests, []);
    assert.equal(await count(env, `angelito_groups/${G}/join_requests`), 0);
    await assertFails(app.requestToJoin(as(D), CODE, G, D));
    await assertSucceeds(app.toggleGroupLock(as(A), G, A)); // desbloquear
  });

  test("❌ solicitar a un grupo sorteado o con un código viejo", async () => {
    await drawnGroup();
    await assertFails(app.requestToJoin(as(X), CODE, G, X));
    await env.clearFirestore();
    await openGroup();
    await app.createOrRotateInviteCode(as(A), G, A, true, CODE2);
    await assertFails(app.requestToJoin(as(X), CODE, G, X));
    await assertSucceeds(app.requestToJoin(as(X), CODE2, G, X));
  });

  test("❌ solicitar a un grupo con 50 miembros [G-10]", async () => {
    const members = [A, ...Array.from({ length: 49 }, (_, i) => `m${i}`)];
    await openGroup(members);
    await assertFails(app.requestToJoin(as(X), CODE, G, X));
  });

  test("❌ meterse directo en members, o en pendingRequests sin solicitud", async () => {
    await openGroup();
    await assertFails(updateDoc(gdoc(as(X)), { members: arrayUnion(X) }));
    await assertFails(updateDoc(gdoc(as(X)), { pendingRequests: arrayUnion(X) }));
  });

  test("❌ el admin agrega a alguien que no solicitó, o inventa solicitudes", async () => {
    await openGroup();
    await assertFails(updateDoc(gdoc(as(A)), { members: [A, B, C, X], [`memberNames.${X}`]: "X" }));
    await assertFails(updateDoc(gdoc(as(A)), { pendingRequests: [X] }));
  });

  test("❌ leer la solicitud de otra persona", async () => {
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X);
    await assertFails(getDoc(doc(as(D), "angelito_groups", G, "join_requests", X)));
  });
});

// =====================================================================================
describe("Sorteo [S-03, S-04, A-01, A-05]", () => {
  test("✅ sortear con 3: cada uno ve SOLO su angelito", async () => {
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X); // se cancela con el sorteo
    await assertSucceeds(app.performDraw(as(A), G));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.status, "ASSIGNED");
    assert.equal(g.isLocked, true);
    assert.deepEqual(g.pendingRequests, []);
    assert.equal(await read(env, `angelito_groups/${G}/join_requests/${X}`), undefined);

    const receivers = [];
    for (const uid of [A, B, C]) {
      const r = await assertSucceeds(app.getMyAssignment(as(uid), G, uid));
      assert.notEqual(r, uid);
      receivers.push(r);
    }
    assert.equal(new Set(receivers).size, 3);
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).viewedBy.sort(), [A, B, C].sort());
  });

  test("❌ leer la asignación de otro, listarlas o leerlas sin sesión", async () => {
    await drawnGroup();
    await assertFails(getDoc(doc(as(B), "angelito_groups", G, "assignments", A)));
    await assertFails(getDoc(doc(as(A), "angelito_groups", G, "assignments", B))); // ni el admin
    await assertFails(getDocs(collection(as(A), "angelito_groups", G, "assignments")));
    await assertFails(getDoc(doc(anon(), "angelito_groups", G, "assignments", A)));
    await assertFails(getDoc(doc(as(X), "angelito_groups", G, "assignments", A)));
  });

  test("✅ REVEALED: los miembros ven todas; ❌ alguien de fuera no", async () => {
    await drawnGroup([A, B, C], { status: "REVEALED" });
    await assertSucceeds(getDocs(collection(as(B), "angelito_groups", G, "assignments")));
    await assertFails(getDocs(collection(as(X), "angelito_groups", G, "assignments")));
  });

  test("❌ un miembro que no es admin hace el sorteo", async () => {
    await openGroup();
    await assertFails(app.performDraw(as(B), G));
  });

  test("❌ sortear con 2 miembros saltándose la app", async () => {
    await openGroup([A, B]);
    const fs = as(A);
    await assertFails(runTransaction(fs, async (tx) => {
      tx.set(doc(fs, "angelito_groups", G, "assignments", A), { receiverId: B });
      tx.set(doc(fs, "angelito_groups", G, "assignments", B), { receiverId: A });
      tx.update(gdoc(fs), { status: "ASSIGNED", isLocked: true });
    }));
  });

  test("❌ crear una asignación fuera de un sorteo, o regalarse a sí mismo", async () => {
    await drawnGroup();
    await assertFails(setDoc(doc(as(A), "angelito_groups", G, "assignments", A), { receiverId: B }));
    await env.clearFirestore();
    await openGroup();
    const fs = as(A);
    await assertFails(runTransaction(fs, async (tx) => {
      for (const m of [A, B, C]) tx.set(doc(fs, "angelito_groups", G, "assignments", m), { receiverId: m });
      tx.update(gdoc(fs), { status: "ASSIGNED", isLocked: true, pendingRequests: [], viewedBy: [] });
    }));
  });

  test("❌ cambiar a quién le regalo, o marcar viewedAt dos veces", async () => {
    await drawnGroup();
    await assertFails(updateDoc(doc(as(A), "angelito_groups", G, "assignments", A), { receiverId: C }));
    await app.getMyAssignment(as(A), G, A);
    await assertFails(updateDoc(doc(as(A), "angelito_groups", G, "assignments", A), { viewedAt: Timestamp.now() }));
  });

  test("❌ volver a escribir el mapa assignments en el grupo", async () => {
    await drawnGroup();
    await assertFails(updateDoc(gdoc(as(A)), { assignments: { [A]: B } }));
  });

  test("❌ con sorteo: el admin agrega o expulsa; un miembro cambia el estado", async () => {
    await drawnGroup();
    await assertFails(updateDoc(gdoc(as(A)), { members: [A, B, C, X] }));
    await assertFails(updateDoc(gdoc(as(A)), { members: [A, B], [`memberNames.${C}`]: deleteField() }));
    await assertFails(updateDoc(gdoc(as(B)), { status: "READY" }));
  });

  test("❌ marcarme como 'ya vi' sin haber abierto mi asignación", async () => {
    await drawnGroup();
    await assertFails(updateDoc(gdoc(as(B)), { viewedBy: arrayUnion(B) }));
  });

  // Sonda: el emulador NO aplica el límite de 20 get() por lote (comprobado: este lote con 20
  // grupos distintos pasa). Por eso las pruebas de 20-50 miembros de abajo solo prueban la lógica,
  // no el límite. El límite real se prueba en dev con dev-probe.cjs. Si esta prueba empieza a
  // fallar, el emulador ya aplica el límite y las de 50 miembros sí sirven.
  test("ℹ️ sonda: el emulador NO aplica el límite de 20 get() (probar en dev)", async () => {
    const ids = Array.from({ length: 25 }, (_, i) => `g${i}`);
    for (const id of ids) {
      await seedGroup(env, id, groupData({ adminId: A, members: [A], pendingRequests: [X] }),
        { requests: { [X]: { name: "X", code: CODE, status: "PENDING", requestedAt: Timestamp.now() } } });
    }
    const fs = as(A);
    const small = writeBatch(fs);
    for (const id of ids.slice(0, 5)) small.update(doc(fs, "angelito_groups", id, "join_requests", X), "status", "REJECTED");
    for (const id of ids.slice(0, 5)) small.update(doc(fs, "angelito_groups", id), { pendingRequests: [] });
    await assertSucceeds(small.commit());
    const big = writeBatch(fs);
    for (const id of ids.slice(5)) big.update(doc(fs, "angelito_groups", id, "join_requests", X), "status", "REJECTED");
    for (const id of ids.slice(5)) big.update(doc(fs, "angelito_groups", id), { pendingRequests: [] });
    await assertSucceeds(big.commit()); // en producción esto debería fallar: 20 grupos distintos
  });

  // Límite de get()/getAfter() por transacción (20). Cada asignación revisa el grupo.
  for (const size of [3, 10, 19, 20, 21, 30, 50]) {
    test(`✅ sortear con ${size} miembros`, async () => {
      const members = [A, ...Array.from({ length: size - 1 }, (_, i) => `m${i}`)];
      await openGroup(members);
      await assertSucceeds(app.performDraw(as(A), G));
      assert.equal(await count(env, `angelito_groups/${G}/assignments`), size);
    });
  }
});

// =====================================================================================
describe("Disolver y eliminar [S-08, S-12, R-12]", () => {
  test("✅ sorteo de una versión vieja (sin lockedBeforeDraw): al disolver sigue bloqueado", async () => {
    await drawnGroup();
    const r = await assertSucceeds(app.dissolveDraw(as(A), G, A));
    assert.equal(r.stillLocked, true);
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.status, "READY");
    assert.equal(g.isLocked, true);
    assert.equal(g.drawnAt, null);
    assert.equal(await count(env, `angelito_groups/${G}/assignments`), 0);
  });

  test("✅ grupo abierto: sortear lo bloquea y disolver lo vuelve a abrir [R-12]", async () => {
    await openGroup();
    await assertSucceeds(app.performDraw(as(A), G));
    let g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.isLocked, true);
    assert.equal(g.lockedBeforeDraw, false);
    const r = await assertSucceeds(app.dissolveDraw(as(A), G, A));
    assert.equal(r.stillLocked, false);
    g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.isLocked, false);
    assert.equal("lockedBeforeDraw" in g, false);
  });

  test("✅ grupo bloqueado antes de sortear: al disolver sigue bloqueado [R-12]", async () => {
    await openGroup([A, B, C], { isLocked: true });
    await assertSucceeds(app.performDraw(as(A), G));
    assert.equal((await read(env, `angelito_groups/${G}`)).lockedBeforeDraw, true);
    const r = await assertSucceeds(app.dissolveDraw(as(A), G, A));
    assert.equal(r.stillLocked, true);
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.isLocked, true);
    assert.equal("lockedBeforeDraw" in g, false);
  });

  /** Disolver escribiendo directo (sin la app), con el bloqueo y lockedBeforeDraw dados. */
  function rawDissolve(fs, isLocked, lockedBeforeDraw = deleteField()) {
    const batch = writeBatch(fs);
    for (const m of [A, B, C]) batch.delete(doc(fs, "angelito_groups", G, "assignments", m));
    batch.update(gdoc(fs), {
      status: "READY", drawnAt: null, revealedAt: null, viewedBy: [], isLocked, lockedBeforeDraw,
      activeUntil: Timestamp.fromMillis(Date.now() + 365 * DAY), // sin fecha y sin sorteo [R-48]
    });
    return batch.commit();
  }

  test("✅ disolver escribiendo directo con el bloqueo correcto [R-12]", async () => {
    await drawnGroup([A, B, C], { lockedBeforeDraw: false });
    await assertSucceeds(rawDissolve(as(A), false));
  });

  test("❌ disolver dejando bloqueado un grupo que estaba abierto [R-12]", async () => {
    await drawnGroup([A, B, C], { lockedBeforeDraw: false });
    await assertFails(rawDissolve(as(A), true));
  });

  test("❌ disolver abriendo un grupo que estaba bloqueado [R-12]", async () => {
    await drawnGroup([A, B, C], { lockedBeforeDraw: true });
    await assertFails(rawDissolve(as(A), false));
  });

  test("❌ disolver sin borrar lockedBeforeDraw [R-12]", async () => {
    await drawnGroup([A, B, C], { lockedBeforeDraw: false });
    await assertFails(rawDissolve(as(A), false, false));
  });

  test("❌ sorteo de una versión vieja: disolver cambiando el bloqueo [R-12]", async () => {
    await drawnGroup();
    await assertFails(rawDissolve(as(A), false));
  });

  test("❌ el admin cambia lockedBeforeDraw con el grupo sorteado [R-12]", async () => {
    await drawnGroup([A, B, C], { lockedBeforeDraw: true });
    await assertFails(updateDoc(gdoc(as(A)), { lockedBeforeDraw: false }));
  });

  /** Sortear escribiendo directo, con el lockedBeforeDraw dado. */
  function rawDraw(fs, lockedBeforeDraw) {
    return runTransaction(fs, async (tx) => {
      for (const [giver, receiverId] of Object.entries(cycle([A, B, C]))) {
        tx.set(doc(fs, "angelito_groups", G, "assignments", giver), { receiverId });
      }
      tx.update(gdoc(fs), {
        status: "ASSIGNED", isLocked: true, lockedBeforeDraw, pendingRequests: [], viewedBy: [],
        drawnAt: serverTimestamp(),
        activeUntil: Timestamp.fromMillis(Date.now() + 60 * DAY), // sorteado sin fecha [R-48]
      });
    });
  }

  test("✅ sortear escribiendo directo con el lockedBeforeDraw correcto [R-12]", async () => {
    await openGroup();
    await assertSucceeds(rawDraw(as(A), false));
  });

  test("❌ sortear guardando un lockedBeforeDraw falso [R-12]", async () => {
    await openGroup();
    await assertFails(rawDraw(as(A), true));
  });

  test("❌ crear un grupo con lockedBeforeDraw [R-12]", async () => {
    const ok = groupData({ adminId: A, members: [A], status: "PENDING" });
    await assertSucceeds(app.createGroupDoc(as(A), A, "g-ok", ok));
    await assertFails(app.createGroupDoc(as(A), A, G, { ...ok, lockedBeforeDraw: false }));
  });

  test("✅ disolver quita al 'Usuario eliminado'", async () => {
    const data = drawnGroupData({ adminId: A, members: [A, B, C, D] });
    data.memberNames[D] = "";
    await seedGroup(env, G, data, { assignments: cycle([A, B, C, D]) });
    await assertSucceeds(app.dissolveDraw(as(A), G, A, [D]));
    const g = await read(env, `angelito_groups/${G}`);
    assert.deepEqual(g.members, [A, B, C]);
    assert.equal(D in g.memberNames, false);
  });

  test("✅ el admin ve cuántos lo vieron y aun así disuelve", async () => {
    await drawnGroup();
    await app.getMyAssignment(as(B), G, B);
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).viewedBy, [B]);
    await assertSucceeds(app.dissolveDraw(as(A), G, A));
  });

  test("❌ disolver después de la fecha del evento (hace 2 días)", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-2) });
    await assertFails(app.dissolveDraw(as(A), G, A).catch(() => {
      // La app lo frena; probamos la escritura directa
      const fs = as(A);
      const batch = writeBatch(fs);
      for (const m of [A, B, C]) batch.delete(doc(fs, "angelito_groups", G, "assignments", m));
      batch.update(gdoc(fs), { status: "READY", drawnAt: null, viewedBy: [] });
      return batch.commit();
    }));
  });

  test("❌ un miembro disuelve", async () => {
    await drawnGroup();
    const fs = as(B);
    const batch = writeBatch(fs);
    for (const m of [A, B, C]) batch.delete(doc(fs, "angelito_groups", G, "assignments", m));
    batch.update(gdoc(fs), { status: "READY" });
    await assertFails(batch.commit());
  });

  test("✅ eliminar un grupo sorteado (con código y asignaciones)", async () => {
    await drawnGroup();
    await assertSucceeds(app.deleteGroup(as(A), G, A));
    assert.equal(await read(env, `angelito_groups/${G}`), undefined);
    assert.equal(await read(env, `invite_codes/${CODE}`), undefined);
    assert.equal(await count(env, `angelito_groups/${G}/assignments`), 0);
  });

  test("✅ eliminar un grupo abierto con solicitudes pendientes", async () => {
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.deleteGroup(as(A), G, A));
    assert.equal(await count(env, `angelito_groups/${G}/join_requests`), 0);
  });

  test("❌ un miembro elimina el grupo", async () => {
    await openGroup();
    await assertFails(deleteDoc(gdoc(as(B))));
  });

  for (const size of [20, 21, 50]) {
    test(`✅ disolver y eliminar con ${size} miembros`, async () => {
      const members = [A, ...Array.from({ length: size - 1 }, (_, i) => `m${i}`)];
      await drawnGroup(members);
      await assertSucceeds(app.dissolveDraw(as(A), G, A));
      await env.clearFirestore();
      await drawnGroup(members);
      await assertSucceeds(app.deleteGroup(as(A), G, A));
    });
  }
});

// =====================================================================================
describe("Cuenta eliminada después del sorteo: el ciclo se repara solo [R-21]", () => {
  const reassign = (fs, id) => doc(fs, "angelito_groups", G, "reassign", id);
  const assignment = (fs, id) => doc(fs, "angelito_groups", G, "assignments", id);

  test("✅ C elimina su cuenta: deja reassign/C y B (que le regalaba) ahora le regala a D", async () => {
    await drawnGroup([A, B, C, D]); // A→B→C→D→A
    await assertSucceeds(app.deleteAccountData(as(C), C));
    assert.deepEqual(await read(env, `angelito_groups/${G}/reassign/${C}`), { receiverId: D });
    assert.equal(await read(env, `angelito_groups/${G}/assignments/${C}`), undefined);
    assert.equal((await read(env, `angelito_groups/${G}`)).memberNames[C], "");

    assert.equal(await app.repairMyAssignment(as(B), G, B), "Changed");
    assert.equal((await read(env, `angelito_groups/${G}/assignments/${B}`)).receiverId, D);
    assert.equal(await read(env, `angelito_groups/${G}/reassign/${C}`), undefined);
    // Los demás no cambian
    assert.equal(await app.repairMyAssignment(as(A), G, A), "Unchanged");
    assert.equal((await read(env, `angelito_groups/${G}/assignments/${A}`)).receiverId, B);
  });

  test("✅ dos eliminados seguidos (C y después B): A llega hasta D", async () => {
    await drawnGroup([A, B, C, D]);
    await app.deleteAccountData(as(C), C);
    await app.deleteAccountData(as(B), B); // B todavía le regalaba a C
    assert.equal(await app.repairMyAssignment(as(A), G, A), "Changed");
    assert.equal((await read(env, `angelito_groups/${G}/assignments/${A}`)).receiverId, D);
  });

  test("❌ nadie más lee reassign/C ni puede listarlos (ni el admin)", async () => {
    await drawnGroup([A, B, C, D]);
    await app.deleteAccountData(as(C), C);
    await assertFails(getDoc(reassign(as(A), C)));
    await assertFails(getDoc(reassign(as(D), C)));
    await assertFails(getDocs(collection(as(A), "angelito_groups", G, "reassign")));
    await assertSucceeds(getDoc(reassign(as(B), C)));
  });

  test("❌ reparar hacia otra persona, sin borrar reassign o a uno mismo", async () => {
    await drawnGroup([A, B, C, D]);
    await app.deleteAccountData(as(C), C);
    const fs = as(B);
    let batch = writeBatch(fs);
    batch.update(assignment(fs, B), { receiverId: A });
    batch.delete(reassign(fs, C));
    await assertFails(batch.commit());
    await assertFails(updateDoc(assignment(fs, B), { receiverId: D })); // sin borrar reassign/C
    batch = writeBatch(fs);
    batch.update(assignment(fs, B), { receiverId: B });
    batch.delete(reassign(fs, C));
    await assertFails(batch.commit());
  });

  test("❌ salirse del sorteo sin eliminar la cuenta (dejando reassign y borrando la asignación)", async () => {
    await drawnGroup([A, B, C, D]);
    const fs = as(C);
    const batch = writeBatch(fs);
    batch.set(reassign(fs, C), { receiverId: D });
    batch.delete(assignment(fs, C));
    await assertFails(batch.commit());
  });

  test("❌ dejar en reassign un receptor que no es el mío", async () => {
    await drawnGroup([A, B, C, D]);
    const fs = as(C);
    const batch = writeBatch(fs);
    batch.update(gdoc(fs), { [`memberNames.${C}`]: "" });
    batch.set(reassign(fs, C), { receiverId: A });
    batch.delete(assignment(fs, C));
    await assertFails(batch.commit());
  });

  test("ℹ️ ciclo de dos (C↔D): D se elimina y C no puede regalarse a sí mismo: queda para el admin", async () => {
    const data = drawnGroupData({ adminId: A, members: [A, B, C, D], inviteCode: CODE });
    await seedGroup(env, G, data, { assignments: { [A]: B, [B]: A, [C]: D, [D]: C } });
    await app.deleteAccountData(as(D), D);
    assert.equal(await app.repairMyAssignment(as(C), G, C), "Stuck");
    const fs = as(C);
    const batch = writeBatch(fs);
    batch.update(assignment(fs, C), { receiverId: C });
    batch.delete(reassign(fs, D));
    await assertFails(batch.commit());
  });

  test("✅ disolver borra reassign sin leerlo y quita al eliminado [S-12]", async () => {
    await drawnGroup([A, B, C, D]);
    await app.deleteAccountData(as(C), C);
    await assertSucceeds(app.dissolveDraw(as(A), G, A, [C]));
    assert.equal(await read(env, `angelito_groups/${G}/reassign/${C}`), undefined);
    assert.equal((await read(env, `angelito_groups/${G}`)).members.includes(C), false);
  });

  test("✅ eliminar el grupo borra reassign", async () => {
    await drawnGroup([A, B, C, D]);
    await app.deleteAccountData(as(C), C);
    await assertSucceeds(app.deleteGroup(as(A), G, A));
    assert.equal(await read(env, `angelito_groups/${G}/reassign/${C}`), undefined);
  });

  test("ℹ️ revelado: al eliminar la cuenta no se toca el sorteo (ya no hay secreto)", async () => {
    await drawnGroup([A, B, C, D], { status: "REVEALED" });
    await assertSucceeds(app.deleteAccountData(as(C), C));
    assert.equal(await read(env, `angelito_groups/${G}/reassign/${C}`), undefined);
    assert.ok(await read(env, `angelito_groups/${G}/assignments/${C}`));
  });
});

// =====================================================================================
describe("Marcar como completado [R-11]", () => {
  const HOUR = 60 * 60 * 1000;
  // Desde la medianoche de RD del día del evento (eventDate es la medianoche UTC: + 4 h)
  const eventToday = () => Date.now() - 4 * HOUR - 60_000;

  test("✅ el admin completa un grupo sorteado el día del evento", async () => {
    await drawnGroup([A, B, C], { eventDate: eventToday() });
    await assertSucceeds(app.markCompleted(as(A), G, A));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.status, "COMPLETED");
    assert.equal(g.wasRevealed, false);
    assert.ok(g.completedAt);
  });

  test("✅ completado después de revelar: todos siguen viendo la lista", async () => {
    await drawnGroup([A, B, C], { status: "REVEALED", eventDate: eventToday() });
    await assertSucceeds(app.markCompleted(as(A), G, A));
    assert.equal((await read(env, `angelito_groups/${G}`)).wasRevealed, true);
    const list = await assertSucceeds(app.getRevealedAssignments(as(B), G));
    assert.deepEqual(list, cycle([A, B, C]));
  });

  test("❌ completado sin revelar: nadie ve las asignaciones de otros", async () => {
    await drawnGroup([A, B, C], { eventDate: eventToday() });
    await app.markCompleted(as(A), G, A);
    await assertFails(getDocs(collection(as(A), "angelito_groups", G, "assignments")));
    await assertFails(getDoc(doc(as(A), "angelito_groups", G, "assignments", B)));
    // La propia sí
    await assertSucceeds(getDoc(doc(as(B), "angelito_groups", G, "assignments", B)));
  });

  test("❌ completar diciendo que ya estaba revelado (para ver el sorteo completo)", async () => {
    await drawnGroup([A, B, C], { eventDate: eventToday() });
    await assertFails(updateDoc(gdoc(as(A)), { status: "COMPLETED", wasRevealed: true, completedAt: serverTimestamp() }));
  });

  test("❌ completar antes del día del evento", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(2) });
    await assertFails(updateDoc(gdoc(as(A)), { status: "COMPLETED", wasRevealed: false, completedAt: serverTimestamp() }));
  });

  test("❌ completar un grupo sin fecha", async () => {
    await drawnGroup([A, B, C], { eventDate: null });
    await assertFails(updateDoc(gdoc(as(A)), { status: "COMPLETED", wasRevealed: false, completedAt: serverTimestamp() }));
  });

  test("❌ un miembro lo completa", async () => {
    await drawnGroup([A, B, C], { eventDate: eventToday() });
    await assertFails(updateDoc(gdoc(as(B)), { status: "COMPLETED", wasRevealed: false, completedAt: serverTimestamp() }));
  });

  test("❌ completar un grupo sin sorteo", async () => {
    await openGroup([A, B, C], { eventDate: eventToday() });
    await assertFails(updateDoc(gdoc(as(A)), { status: "COMPLETED", wasRevealed: false, completedAt: serverTimestamp() }));
  });

  test("❌ completado no vuelve atrás ni cambia wasRevealed", async () => {
    await drawnGroup([A, B, C], { eventDate: eventToday() });
    await app.markCompleted(as(A), G, A);
    await assertFails(updateDoc(gdoc(as(A)), { status: "ASSIGNED" }));
    await assertFails(updateDoc(gdoc(as(A)), { status: "REVEALED" }));
    await assertFails(updateDoc(gdoc(as(A)), { wasRevealed: true }));
  });

  test("✅ con el grupo completado cualquier miembro puede salir", async () => {
    await drawnGroup([A, B, C], { eventDate: eventToday() });
    await app.markCompleted(as(A), G, A);
    await assertSucceeds(app.removeMemberFromGroup(as(B), G, B, B));
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).members, [A, C]);
  });

  test("❌ crear un grupo ya completado o con wasRevealed", async () => {
    const ok = groupData({ adminId: A, members: [A], status: "PENDING" });
    await assertFails(app.createGroupDoc(as(A), A, G, { ...ok, wasRevealed: true }));
    await assertFails(app.createGroupDoc(as(A), A, G, { ...ok, completedAt: Timestamp.now() }));
  });
});

// =====================================================================================
describe("Hora del evento", () => {
  test("✅ crear y editar con hora (7:00 p. m. = 1140)", async () => {
    const data = groupData({ adminId: A, members: [A], status: "PENDING", eventTime: 1140 });
    await assertSucceeds(app.createGroupDoc(as(A), A, G, data));
    await assertSucceeds(updateDoc(gdoc(as(A)), { eventTime: 600 }));
    await assertSucceeds(updateDoc(gdoc(as(A)), { eventTime: null }));
  });

  test("❌ hora fuera de rango o que no es un número", async () => {
    const data = groupData({ adminId: A, members: [A], status: "PENDING" });
    await assertFails(app.createGroupDoc(as(A), A, G, { ...data, eventTime: 1440 }));
    await seedGroup(env, G, data);
    await assertFails(updateDoc(gdoc(as(A)), { eventTime: -1 }));
    await assertFails(updateDoc(gdoc(as(A)), { eventTime: "7pm" }));
  });
});

// =====================================================================================
describe("Moneda del grupo [R-32]", () => {
  test("✅ crear con moneda y el admin la cambia", async () => {
    const data = groupData({ adminId: A, members: [A], status: "PENDING", currency: "DOP" });
    await assertSucceeds(app.createGroupDoc(as(A), A, G, data));
    await assertSucceeds(updateDoc(gdoc(as(A)), { currency: "EUR" }));
    assert.equal((await read(env, `angelito_groups/${G}`)).currency, "EUR");
  });

  test("✅ grupo viejo sin moneda: se crea y se edita igual, y el admin le pone una", async () => {
    const data = groupData({ adminId: A, members: [A], status: "PENDING" });
    await assertSucceeds(app.createGroupDoc(as(A), A, G, data));
    await assertSucceeds(updateDoc(gdoc(as(A)), { groupName: "Angelito 2027" }));
    await assertSucceeds(updateDoc(gdoc(as(A)), { currency: "USD" }));
  });

  test("❌ moneda que no son 3 letras mayúsculas", async () => {
    const data = groupData({ adminId: A, members: [A], status: "PENDING" });
    for (const bad of ["dop", "RD$", "EURO", "US", "", 214, null]) {
      await assertFails(app.createGroupDoc(as(A), A, G, { ...data, currency: bad }));
    }
    await seedGroup(env, G, { ...data, currency: "DOP" });
    await assertFails(updateDoc(gdoc(as(A)), { currency: "usd" }));
    await assertFails(updateDoc(gdoc(as(A)), { currency: "US$" }));
  });

  test("❌ un miembro que no es admin no puede cambiar la moneda", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B], status: "PENDING", currency: "DOP" }));
    await assertFails(updateDoc(gdoc(as(B)), { currency: "EUR" }));
  });
});

// =====================================================================================
describe("Revelar quién le regaló a quién [V-02]", () => {
  const HOUR = 60 * 60 * 1000;

  test("✅ el admin revela desde la medianoche de RD del día del evento y todos ven la lista", async () => {
    // eventDate = medianoche UTC; en RD el día empieza 4 h después
    await drawnGroup([A, B, C], { eventDate: Date.now() - 4 * HOUR - 60_000 });
    await assertSucceeds(app.revealGroup(as(A), G, A));
    assert.equal((await read(env, `angelito_groups/${G}`)).status, "REVEALED");
    for (const uid of [A, B, C]) {
      const list = await assertSucceeds(app.getRevealedAssignments(as(uid), G));
      assert.deepEqual(list, cycle([A, B, C]));
    }
  });

  test("✅ también después del día del evento", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-3) });
    await assertSucceeds(app.revealGroup(as(A), G, A));
  });

  test("❌ revelar antes del día del evento (mañana, o hoy antes de la medianoche de RD)", async () => {
    for (const eventDate of [eventDateInDays(1), Date.now() - 3 * HOUR]) {
      await env.clearFirestore();
      await drawnGroup([A, B, C], { eventDate });
      // Escritura directa: la app ya lo frena antes
      await assertFails(updateDoc(gdoc(as(A)), { status: "REVEALED" }));
    }
  });

  test("❌ revelar un grupo sin fecha del evento", async () => {
    await drawnGroup();
    await assertFails(updateDoc(gdoc(as(A)), { status: "REVEALED" }));
  });

  test("❌ antes de revelar, nadie (ni el admin) puede leer la lista completa", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-1) });
    await assertFails(app.getRevealedAssignments(as(A), G));
    await assertFails(app.getRevealedAssignments(as(B), G));
  });

  test("❌ un miembro que no es admin revela", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-1) });
    await assertFails(updateDoc(gdoc(as(B)), { status: "REVEALED" }));
  });

  test("❌ revelar sin sorteo (READY o PENDING)", async () => {
    await openGroup([A, B, C], { eventDate: eventDateInDays(-1) });
    await assertFails(updateDoc(gdoc(as(A)), { status: "REVEALED" }));
  });

  test("❌ revelar y a la vez cambiar otra cosa", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-1) });
    await assertFails(updateDoc(gdoc(as(A)), { status: "REVEALED", groupName: "Otro" }));
    await assertFails(updateDoc(gdoc(as(A)), { status: "REVEALED", eventDate: eventDateInDays(-5) }));
  });

  test("❌ una vez revelado no se vuelve a ocultar ni se disuelve", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-1), status: "REVEALED" });
    await assertFails(updateDoc(gdoc(as(A)), { status: "ASSIGNED" }));
    const fs = as(A);
    const batch = writeBatch(fs);
    for (const m of [A, B, C]) batch.delete(doc(fs, "angelito_groups", G, "assignments", m));
    batch.update(gdoc(fs), { status: "READY", drawnAt: null, viewedBy: [] });
    await assertFails(batch.commit());
  });

  test("✅ con el grupo revelado, el admin sigue editando lo demás y los miembros su lista de deseos", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(0), status: "REVEALED" });
    await assertSucceeds(updateDoc(gdoc(as(A)), { description: "Gracias a todos" }));
    await assertSucceeds(app.saveWishlist(as(B), G, B, "Un libro"));
  });
});

// =====================================================================================
describe("Opciones del sorteo: exclusiones y solo organizo [S-09, S-10]", () => {
  /** Sorteo escrito a mano (sin AngelitoAssigner), para probar lo que las reglas frenan. */
  function drawWith(fs, pairs, extraGroupUpdates = {}) {
    return runTransaction(fs, async (tx) => {
      for (const [giver, receiver] of Object.entries(pairs)) {
        tx.set(doc(fs, "angelito_groups", G, "assignments", giver), { receiverId: receiver });
      }
      tx.update(gdoc(fs), {
        status: "ASSIGNED", isLocked: true, pendingRequests: [], viewedBy: [],
        drawnAt: serverTimestamp(),
        activeUntil: Timestamp.fromMillis(Date.now() + 60 * DAY), // sorteado sin fecha [R-48]
        ...extraGroupUpdates,
      });
    });
  }

  test("✅ el admin activa 'solo organizo' y agrega y quita exclusiones antes del sorteo", async () => {
    await openGroup([A, B, C, D]);
    await assertSucceeds(app.setOrganizerOnly(as(A), G, A, true));
    await assertSucceeds(app.setExclusion(as(A), G, C, B, true));
    let g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.organizerOnlyUid, A);
    assert.deepEqual(g.exclusions, [exclusionKey(B, C)]);
    await assertSucceeds(app.setExclusion(as(A), G, B, C, false));
    await assertSucceeds(app.setOrganizerOnly(as(A), G, A, false));
    g = await read(env, `angelito_groups/${G}`);
    assert.deepEqual(g.exclusions, []);
    assert.equal(g.organizerOnlyUid, "");
  });

  test("❌ un miembro cambia las opciones, o marca a otra persona como 'solo organiza'", async () => {
    await openGroup([A, B, C, D]);
    await assertFails(app.setExclusion(as(B), G, B, C, true));
    await assertFails(app.setOrganizerOnly(as(B), G, B, true));
    await assertFails(updateDoc(gdoc(as(A)), { organizerOnlyUid: B }));
  });

  test("❌ cambiar las opciones con el grupo sorteado", async () => {
    await drawnGroup([A, B, C, D]);
    await assertFails(app.setExclusion(as(A), G, B, C, true));
    await assertFails(app.setOrganizerOnly(as(A), G, A, true));
  });

  test("✅ 'solo organizo': el admin no da ni recibe y los demás sí", async () => {
    await openGroup([A, B, C, D], { organizerOnlyUid: A });
    await assertSucceeds(app.performDraw(as(A), G));
    assert.equal(await count(env, `angelito_groups/${G}/assignments`), 3);
    assert.equal(await read(env, `angelito_groups/${G}/assignments/${A}`), undefined);
    for (const uid of [B, C, D]) {
      const receiver = await assertSucceeds(app.getMyAssignment(as(uid), G, uid));
      assert.ok([B, C, D].includes(receiver) && receiver !== uid);
    }
  });

  // Control: sin esto, los ❌ de abajo podrían pasar porque drawWith falla por otra razón
  test("✅ control: un sorteo escrito a mano y correcto sí se acepta", async () => {
    await openGroup([A, B, C]);
    await assertSucceeds(drawWith(as(A), { [A]: B, [B]: C, [C]: A }));
  });

  test("✅ control: a mano, con 'solo organizo' y una exclusión, cumpliendo las dos", async () => {
    // A organiza; B y C no pueden tocarse: B→D→C→X→B no los junta
    await openGroup([A, B, C, D, X], { organizerOnlyUid: A, exclusions: [exclusionKey(B, C)] });
    await assertSucceeds(drawWith(as(A), { [B]: D, [D]: C, [C]: X, [X]: B }));
  });

  test("❌ 'solo organizo' con menos de 3 participantes (admin + 2)", async () => {
    await openGroup([A, B, C], { organizerOnlyUid: A });
    await assert.rejects(app.performDraw(as(A), G)); // la app lo frena
    await assertFails(drawWith(as(A), { [B]: C, [C]: B })); // y las reglas también
  });

  test("❌ sortear con 2 miembros aunque el estado diga READY [S-01]", async () => {
    await openGroup([A, B], { status: "READY" });
    await assertFails(drawWith(as(A), { [A]: B, [B]: A }));
  });

  test("❌ darle (o asignarle) regalo a quien solo organiza", async () => {
    await openGroup([A, B, C, D], { organizerOnlyUid: A });
    await assertFails(drawWith(as(A), { [B]: C, [C]: D, [D]: A }));
    await assertFails(drawWith(as(A), { [A]: B, [B]: C, [C]: D, [D]: A }));
  });

  test("✅ el sorteo respeta las exclusiones (100 sorteos con 6 personas)", async () => {
    const people = [A, B, C, D, X, "fede"];
    for (let i = 0; i < 100; i++) {
      await env.clearFirestore();
      await openGroup(people, { exclusions: [exclusionKey(A, B), exclusionKey(C, D)] });
      await assertSucceeds(app.performDraw(as(A), G));
      for (const [g, r] of [[A, B], [B, A], [C, D], [D, C]]) {
        assert.notEqual((await read(env, `angelito_groups/${G}/assignments/${g}`)).receiverId, r);
      }
    }
  });

  test("❌ escribir a mano un sorteo que rompe una exclusión (en cualquier sentido)", async () => {
    await openGroup([A, B, C], { exclusions: [exclusionKey(A, B)] });
    await assertFails(drawWith(as(A), { [A]: B, [B]: C, [C]: A }));
    await assertFails(drawWith(as(A), { [A]: C, [C]: B, [B]: A }));
  });

  test("❌ cambiar las opciones en la misma escritura del sorteo", async () => {
    await openGroup([A, B, C], { exclusions: [exclusionKey(A, B)] });
    await assertFails(drawWith(as(A), { [A]: B, [B]: C, [C]: A }, { exclusions: [] }));
  });

  test("✅ pasar la administración antes del sorteo apaga 'solo organizo'", async () => {
    await openGroup([A, B, C, D], { organizerOnlyUid: A });
    await assertSucceeds(app.transferAdmin(as(A), G, A, B));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.adminId, B);
    assert.equal(g.organizerOnlyUid, "");
  });

  test("❌ más de 100 exclusiones; ✅ quitar siempre se puede", async () => {
    const many = Array.from({ length: 100 }, (_, i) => exclusionKey(`x${i}`, `y${i}`));
    await openGroup([A, B, C], { exclusions: many });
    await assertFails(app.setExclusion(as(A), G, A, B, true));
    await assertSucceeds(updateDoc(gdoc(as(A)), { exclusions: arrayRemove(many[0]) }));
  });

  test("❌ crear un grupo con exclusiones o con otra persona como 'solo organiza'", async () => {
    const col = collection(as(A), "angelito_groups");
    await assertFails(app.createGroupDoc(as(A), A, null, groupData({ adminId: A, members: [A], exclusions: ["a|b"] })));
    await assertFails(app.createGroupDoc(as(A), A, null, groupData({ adminId: A, members: [A], organizerOnlyUid: B })));
    await assertSucceeds(app.createGroupDoc(as(A), A, null, groupData({ adminId: A, members: [A], organizerOnlyUid: A })));
  });
});

// =====================================================================================
describe("Salir, pasar y reclamar la administración [M-04 a M-12]", () => {
  test("✅ salir antes del sorteo (4→3 sigue READY, 3→2 vuelve a PENDING)", async () => {
    await openGroup([A, B, C, D]);
    await assertSucceeds(app.removeMemberFromGroup(as(D), G, D, D));
    assert.equal((await read(env, `angelito_groups/${G}`)).status, "READY");
    await assertSucceeds(app.removeMemberFromGroup(as(C), G, C, C));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.status, "PENDING");
    assert.equal(C in (g.blocked ?? {}), false); // salir por su cuenta no bloquea
  });

  test("❌ salir después del sorteo (grupo no completado)", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-1) });
    const fs = as(B);
    await assertFails(runTransaction(fs, async (tx) => {
      tx.delete(doc(fs, "angelito_groups", G, "assignments", B));
      tx.update(gdoc(fs), { members: [A, C], status: "ASSIGNED" });
    }));
  });

  test("✅ salir de un grupo completado (evento hace 8 días) y ocultarlo", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-8) });
    await app.register(as(B), B, "Beto");
    await assertSucceeds(app.removeMemberFromGroup(as(B), G, B, B));
    assert.equal(await read(env, `angelito_groups/${G}/assignments/${B}`), undefined);
    await app.register(as(C), C, "Carla");
    await assertSucceeds(app.setGroupHidden(as(C), C, G, true));
  });

  test("✅ grupo sin fecha, sorteado hace 61 días: completado", async () => {
    await drawnGroup([A, B, C], { drawnAt: Timestamp.fromMillis(Date.now() - 61 * DAY) });
    await assertSucceeds(app.removeMemberFromGroup(as(B), G, B, B));
  });

  test("✅ pasar la administración; ❌ a alguien de fuera o a un 'Usuario eliminado'", async () => {
    const data = groupData({ adminId: A, members: [A, B, C, D] });
    data.memberNames[D] = "";
    await seedGroup(env, G, data);
    await assertFails(updateDoc(gdoc(as(A)), { adminId: X }));
    await assertFails(updateDoc(gdoc(as(A)), { adminId: D }));
    await assertSucceeds(app.transferAdmin(as(A), G, A, B));
    await assertFails(updateDoc(gdoc(as(A)), { adminId: A })); // ya no es admin
  });

  test("✅ salir siendo admin antes del sorteo", async () => {
    await openGroup();
    assert.equal(await assertSucceeds(app.leaveAsAdmin(as(A), G, A, C)), "LEFT");
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.adminId, C);
    assert.deepEqual(g.members, [B, C]);
    assert.equal(g.status, "PENDING");
  });

  test("✅ salir siendo admin después del sorteo: pasa la administración y se queda", async () => {
    await drawnGroup();
    assert.equal(await assertSucceeds(app.leaveAsAdmin(as(A), G, A)), "STAYED_IN_DRAW");
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.adminId, B);
    assert.deepEqual(g.members, [A, B, C]);
  });

  test("✅ salir siendo admin de un grupo completado", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-8) });
    assert.equal(await assertSucceeds(app.leaveAsAdmin(as(A), G, A)), "LEFT");
    assert.equal(await read(env, `angelito_groups/${G}/assignments/${A}`), undefined);
  });

  test("✅ salir siendo admin y único miembro: se elimina el grupo", async () => {
    await openGroup([A]);
    assert.equal(await assertSucceeds(app.leaveAsAdmin(as(A), G, A)), "GROUP_DELETED");
    assert.equal(await read(env, `angelito_groups/${G}`), undefined);
  });

  test("❌ reclamar con el admin activo; ✅ con 31 días sin abrir la app", async () => {
    await openGroup();
    await seed(env, (fs) => setDoc(doc(fs, "users", A), { userId: A, name: "Ana", lastActiveAt: Timestamp.now() }));
    await assertFails(updateDoc(gdoc(as(B)), { adminId: B }));
    await seed(env, (fs) => setDoc(doc(fs, "users", A),
      { userId: A, name: "Ana", lastActiveAt: Timestamp.fromMillis(Date.now() - 31 * DAY) }));
    await assertSucceeds(app.claimAdmin(as(B), G, B));
    assert.equal((await read(env, `angelito_groups/${G}`)).adminId, B);
  });

  test("❌ reclamar cuando el evento ya pasó", async () => {
    await drawnGroup([A, B, C], { eventDate: eventDateInDays(-2) });
    await seed(env, (fs) => setDoc(doc(fs, "users", A),
      { userId: A, name: "Ana", lastActiveAt: Timestamp.fromMillis(Date.now() - 31 * DAY) }));
    await assertFails(updateDoc(gdoc(as(B)), { adminId: B }));
  });

  test("❌ reclamar a un admin sin lastActiveAt antes de la fecha base (1/1/2027)", async () => {
    await openGroup();
    await seed(env, (fs) => setDoc(doc(fs, "users", A), { userId: A, name: "Ana" }));
    await assertFails(updateDoc(gdoc(as(B)), { adminId: B }));
  });
});

// =====================================================================================
// Grupo lleno: 50 miembros, todos con nombre largo y lista de deseos de 500 caracteres.
// Busca el límite de 1000 expresiones por petición (también existe en producción).
describe("Grupo lleno (50 miembros, límites de las reglas) [G-10]", () => {
  const others = Array.from({ length: 48 }, (_, i) => `m${i}`);
  const full = [A, B, ...others]; // 50
  const fullData = (members, extra = {}) => {
    const data = groupData({ adminId: A, members, inviteCode: CODE, ...extra });
    data.memberNames = Object.fromEntries(members.map((m) => [m, "N".repeat(50)]));
    data.wishlists = Object.fromEntries(members.map((m) => [m, "w".repeat(500)]));
    data.blocked = Object.fromEntries(Array.from({ length: 30 }, (_, i) => [`bloq${i}`, "B"]));
    return data;
  };
  const seedFull = async (members = full, extra = {}, opts = {}) =>
    seedGroup(env, G, fullData(members, extra), { inviteCode: CODE, ...opts });

  test("✅ miembro: guardar su lista (última regla de la cadena)", async () => {
    await seedFull();
    await assertSucceeds(app.saveWishlist(as(B), G, B, "Algo nuevo"));
  });

  test("✅ miembro: cambiar su nombre", async () => {
    await seedFull();
    await assertSucceeds(app.fillMemberNames(as(B), G, { [B]: "Roberto" }));
  });

  test("✅ miembro: salir (antes del sorteo)", async () => {
    await seedFull();
    await assertSucceeds(app.removeMemberFromGroup(as(B), G, B, B));
  });

  test("✅ miembro: marcar que vio su angelito", async () => {
    await seedFull(full, { status: "ASSIGNED", isLocked: true, drawnAt: Timestamp.now() }, { assignments: cycle(full) });
    assert.ok(await assertSucceeds(app.getMyAssignment(as(B), G, B)));
  });

  test("✅ miembro: salir de un grupo completado", async () => {
    await seedFull(full, { status: "ASSIGNED", isLocked: true, eventDate: eventDateInDays(-8) }, { assignments: cycle(full) });
    await assertSucceeds(app.removeMemberFromGroup(as(B), G, B, B));
  });

  test("✅ miembro: reclamar la administración", async () => {
    await seedFull();
    await seed(env, (fs) => setDoc(doc(fs, "users", A),
      { userId: A, name: "Ana", lastActiveAt: Timestamp.fromMillis(Date.now() - 31 * DAY) }));
    await assertSucceeds(app.claimAdmin(as(B), G, B));
  });

  test("✅ eliminar cuenta: miembro de un grupo sorteado lleno", async () => {
    await app.register(as(B), B, "Beto");
    await seedFull(full, { status: "ASSIGNED", isLocked: true, drawnAt: Timestamp.now() }, { assignments: cycle(full) });
    await assertSucceeds(app.deleteAccountData(as(B), B));
  });

  test("✅ de fuera: solicitar y cancelar con 49 miembros", async () => {
    await seedFull(full.slice(0, 49));
    await assertSucceeds(app.requestToJoin(as(X), CODE, G, X));
    await assertSucceeds(app.cancelJoinRequest(as(X), G, X));
  });

  test("✅ admin: aceptar al número 50; ❌ aceptar al 51", async () => {
    await seedFull(full.slice(0, 49));
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.acceptJoinRequest(as(A), G, X, A));
    // Con 50 ya no se puede ni solicitar; forzamos la solicitud para probar la regla de aceptar
    await seed(env, async (fs) => {
      await setDoc(doc(fs, "angelito_groups", G, "join_requests", D), { name: "D", code: CODE, status: "PENDING", requestedAt: Timestamp.now() });
      await updateDoc(doc(fs, "angelito_groups", G), { pendingRequests: [D] });
    });
    const fs = as(A);
    await assertFails(runTransaction(fs, async (tx) => {
      const g = (await tx.get(gdoc(fs))).data();
      tx.update(gdoc(fs), { members: [...g.members, D], status: "READY", pendingRequests: [], [`memberNames.${D}`]: "D" });
      tx.delete(doc(fs, "angelito_groups", G, "join_requests", D));
    }));
  });

  test("✅ admin: editar, expulsar, rechazar y bloquear, pasar la administración", async () => {
    await seedFull(full.slice(0, 49));
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.updateGroup(as(A), G, A, { groupName: "Otro", budget: 2000, eventDate: eventDateInDays(20) }));
    await assertSucceeds(app.saveWishlist(as(A), G, A, "Mi lista"));
    await assertSucceeds(app.rejectJoinRequest(as(A), G, X, "Xavi", true));
    await assertSucceeds(app.removeMemberFromGroup(as(A), G, "m0", A));
    await assertSucceeds(app.transferAdmin(as(A), G, A, B));
  });

  test("✅ admin: sortear, disolver (quitando 5 'Usuario eliminado') y eliminar", async () => {
    await seedFull();
    await assertSucceeds(app.performDraw(as(A), G));
    await seed(env, (fs) => updateDoc(doc(fs, "angelito_groups", G),
      Object.fromEntries(others.slice(0, 5).flatMap((m) => [[`memberNames.${m}`, ""]]))));
    await assertSucceeds(app.dissolveDraw(as(A), G, A, others.slice(0, 5)));
    assert.equal((await read(env, `angelito_groups/${G}`)).members.length, 45);
    await assertSucceeds(app.deleteGroup(as(A), G, A));
  });

  test("✅ admin: salir de un grupo completado lleno", async () => {
    await seedFull(full, { status: "ASSIGNED", isLocked: true, eventDate: eventDateInDays(-8) }, { assignments: cycle(full) });
    assert.equal(await assertSucceeds(app.leaveAsAdmin(as(A), G, A)), "LEFT");
  });

  test("❌ miembro: escribir la lista de otro (rechazo correcto, no por límite)", async () => {
    await seedFull();
    await assertFails(updateDoc(gdoc(as(B)), `wishlists.m1`, "x"));
  });
});

// =====================================================================================
describe("Lista de deseos [A-02]", () => {
  test("✅ cada uno escribe y borra la suya (admin y miembro)", async () => {
    await openGroup();
    await assertSucceeds(app.saveWishlist(as(B), G, B, "Un libro"));
    await assertSucceeds(app.saveWishlist(as(A), G, A, "Chocolate"));
    await assertSucceeds(app.saveWishlist(as(B), G, B, ""));
    const g = await read(env, `angelito_groups/${G}`);
    assert.deepEqual(g.wishlists, { [A]: "Chocolate" });
  });

  test("✅ también con el sorteo hecho", async () => {
    await drawnGroup();
    await assertSucceeds(app.saveWishlist(as(C), G, C, "Perfume"));
  });

  test("❌ escribir la de otro, más de 500 caracteres, o sin ser miembro", async () => {
    await openGroup();
    await assertFails(updateDoc(gdoc(as(B)), `wishlists.${C}`, "Nada"));
    await assertFails(updateDoc(gdoc(as(A)), `wishlists.${C}`, "Nada"));
    await assertFails(app.saveWishlist(as(B), G, B, "x".repeat(501)));
    await assertFails(app.saveWishlist(as(X), G, X, "Hola"));
  });

  test("✅ enlaces de tiendas y texto normal con dos puntos [R-29]", async () => {
    await openGroup();
    await assertSucceeds(app.saveWishlist(as(B), G, B, "• Perfume\nTalla de ropa: M\nhttps://www.amazon.com/dp/1"));
    await assertSucceeds(app.saveWishlist(as(A), G, A, "Color favorito: azul"));
  });

  test("❌ javascript: o data: en la lista, aunque sea en mayúsculas o en otra línea [R-29]", async () => {
    await openGroup();
    for (const text of [
      "javascript:alert(1)",
      "Mira esto JavaScript:alert(1)",
      "• Perfume\n• Libro\nDATA:text/html;base64,PHNjcmlwdD4=",
      "https://amazon.com/x?u=javascript:alert(1)",
    ]) {
      await assertFails(app.saveWishlist(as(B), G, B, text));
      await assertFails(app.saveWishlist(as(A), G, A, text)); // el admin tampoco
    }
    // Escrito directo, sin la app
    await assertFails(updateDoc(gdoc(as(B)), `wishlists.${B}`, "hola\n\njavascript:x"));
  });

  test("✅ al salir o ser expulsado se borra su lista", async () => {
    await openGroup([A, B, C, D]);
    await app.saveWishlist(as(B), G, B, "Libro");
    await app.saveWishlist(as(D), G, D, "Taza");
    await assertSucceeds(app.removeMemberFromGroup(as(B), G, B, B));
    await assertSucceeds(app.removeMemberFromGroup(as(A), G, D, A));
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).wishlists, {});
  });
});

// =====================================================================================
describe("Eliminar cuenta [C-06, C-07, C-08]", () => {
  test("✅ admin solo: se elimina su grupo y el perfil", async () => {
    await app.register(as(A), A, "Ana");
    await app.saveFcmToken(as(A), A, "t", `${A}@prueba.com`);
    await openGroup([A]);
    await assertSucceeds(app.deleteAccountData(as(A), A));
    assert.equal(await read(env, `angelito_groups/${G}`), undefined);
    assert.equal(await read(env, `users/${A}`), undefined);
    assert.equal(await read(env, `users/${A}/private/data`), undefined);
  });

  test("✅ admin con miembros, sin sorteo: sale y la administración pasa", async () => {
    await app.register(as(A), A, "Ana");
    await openGroup([A, B, C, D]);
    await assertSucceeds(app.deleteAccountData(as(A), A));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.adminId, B);
    assert.deepEqual(g.members, [B, C, D]);
  });

  test("✅ admin de un grupo sorteado: se queda como 'Usuario eliminado' y pasa la administración", async () => {
    await app.register(as(A), A, "Ana");
    await drawnGroup();
    await app.saveWishlist(as(A), G, A, "Algo");
    await assertSucceeds(app.deleteAccountData(as(A), A));
    const g = await read(env, `angelito_groups/${G}`);
    assert.equal(g.adminId, B);
    assert.equal(g.memberNames[A], "");
    assert.equal(A in g.wishlists, false);
    const u = await read(env, `users/${A}`);
    assert.equal(u.isAnonymized, true);
    assert.equal(u.name, "Usuario eliminado");
  });

  test("✅ con una solicitud pendiente: se cancela", async () => {
    await app.register(as(X), X, "Xavi");
    await openGroup();
    await app.requestToJoin(as(X), CODE, G, X);
    await assertSucceeds(app.deleteAccountData(as(X), X, [G]));
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).pendingRequests, []);
  });

  test("✅ miembro de varios grupos (abierto y sorteado)", async () => {
    await app.register(as(B), B, "Beto");
    await openGroup([A, B, C, D]);
    await seedGroup(env, "g2", drawnGroupData({ adminId: C, members: [C, B, D] }), { assignments: cycle([C, B, D]) });
    await assertSucceeds(app.deleteAccountData(as(B), B));
    assert.deepEqual((await read(env, `angelito_groups/${G}`)).members, [A, C, D]);
    assert.equal((await read(env, "angelito_groups/g2")).memberNames[B], "");
  });
});

// =====================================================================================
describe("Datos viejos (creados con la versión anterior) [P-01, S-03, SD-05]", () => {
  // Así guardaba la versión anterior: sin memberNames, código, solicitudes, listas ni viewedBy,
  // y con el mapa de asignaciones en el grupo.
  const legacyGroup = (extra = {}) => ({
    groupName: "Angelito viejo",
    adminId: A,
    members: [A, B, C],
    status: "READY",
    budget: 1000,
    eventDate: eventDateInDays(-30), // ya pasó: no debe trabar otros cambios
    description: "",
    createdAt: Date.now() - 60 * DAY,
    isLocked: false,
    ...extra,
  });

  test("✅ los miembros lo leen y aparece en su lista", async () => {
    await seedGroup(env, G, legacyGroup());
    await assertSucceeds(getDoc(gdoc(as(B))));
    assert.deepEqual(await app.observeUserGroups(as(B), B), [G]);
  });

  test("✅ el admin lo abre: completa memberNames y crea el código", async () => {
    await seedGroup(env, G, legacyGroup());
    await assertSucceeds(app.fillMemberNames(as(A), G, { [A]: "Ana", [B]: "Beto", [C]: "Carla" }));
    await assertSucceeds(app.createOrRotateInviteCode(as(A), G, A, false, CODE));
    await assertSucceeds(app.requestToJoin(as(X), CODE, G, X));
  });

  test("✅ un miembro completa su nombre; ❌ no el de otro", async () => {
    await seedGroup(env, G, legacyGroup());
    await assertSucceeds(app.fillMemberNames(as(B), G, { [B]: "Beto" }));
    await assertFails(app.fillMemberNames(as(B), G, { [C]: "Carla" }));
  });

  test("✅ editar un grupo viejo con fecha pasada sin cambiar la fecha", async () => {
    await seedGroup(env, G, legacyGroup());
    await assertSucceeds(updateDoc(gdoc(as(A)), { groupName: "Otro nombre", description: "x" }));
  });

  test("✅ salir de un grupo viejo sin memberNames", async () => {
    await seedGroup(env, G, legacyGroup({ members: [A, B, C, D] }));
    await assertSucceeds(app.removeMemberFromGroup(as(D), G, D, D));
  });

  test("✅ sortear un grupo viejo (borra el mapa vacío)", async () => {
    await seedGroup(env, G, legacyGroup({ assignments: {}, eventDate: null }));
    await assertSucceeds(app.performDraw(as(A), G));
    assert.equal("assignments" in (await read(env, `angelito_groups/${G}`)), false);
  });

  test("ℹ️ sorteado sin migrar: no hay asignación (hasta correr migrate.js)", async () => {
    await seedGroup(env, G, legacyGroup({ status: "ASSIGNED", isLocked: true, eventDate: null, assignments: cycle([A, B, C]) }));
    assert.equal(await app.getMyAssignment(as(B), G, B), null);
  });

  test("✅ disolver un grupo viejo sorteado (quita el mapa)", async () => {
    await seedGroup(env, G, legacyGroup({ status: "ASSIGNED", isLocked: true, eventDate: eventDateInDays(10), assignments: cycle([A, B, C]) }));
    await assertSucceeds(app.dissolveDraw(as(A), G, A));
    assert.equal("assignments" in (await read(env, `angelito_groups/${G}`)), false);
  });

  test("❌ salir de un grupo viejo sorteado sin drawnAt ni fecha (no está completado)", async () => {
    await seedGroup(env, G, legacyGroup({ status: "ASSIGNED", isLocked: true, eventDate: null, assignments: cycle([A, B, C]) }));
    await assertFails(updateDoc(gdoc(as(B)), { members: [A, C] }));
  });

  test("✅ perfil viejo con correo y token: se limpian y se puede cambiar el nombre", async () => {
    await seed(env, (fs) => setDoc(doc(fs, "users", A), {
      userId: A, name: "Ana", email: `${A}@prueba.com`, fcmToken: "viejo", phoneNumber: "", createdAt: 1,
    }));
    await assertSucceeds(updateDoc(doc(as(A), "users", A), { name: "Ana María", updatedAt: serverTimestamp() }));
    await assertSucceeds(app.saveFcmToken(as(A), A, "nuevo", `${A}@prueba.com`, true));
    const u = await read(env, `users/${A}`);
    assert.equal("email" in u, false);
    assert.equal("fcmToken" in u, false);
  });

  test("❌ perfil viejo: no se puede volver a escribir el correo", async () => {
    await seed(env, (fs) => setDoc(doc(fs, "users", A), { userId: A, name: "Ana", email: "a@x.com" }));
    await assertFails(updateDoc(doc(as(A), "users", A), { email: "otro@x.com" }));
  });

  test("✅ grupo viejo con el campo 'locked' (sin 'is'): se puede bloquear", async () => {
    const { isLocked, ...old } = legacyGroup();
    await seedGroup(env, G, { ...old, locked: false });
    await assertSucceeds(app.toggleGroupLock(as(A), G, A));
  });
});

// =====================================================================================
// Zona horaria del evento [R-33]. Inicio del día = eventDate - utcOffsetMinutes * 60000;
// fin = inicio + 24 h. Las fechas se ponen relativas a ahora, con 30 min de margen.
describe("Zona horaria del evento [R-33]", () => {
  const HOUR = 60 * 60 * 1000;
  const RD = { timeZone: "America/Santo_Domingo", utcOffsetMinutes: -240 };
  const ES = { timeZone: "Europe/Madrid", utcOffsetMinutes: 60 };
  const NY = { timeZone: "America/New_York", utcOffsetMinutes: -300 };
  const ZONES = { RD, ES, NY };

  // [eventDate relativa a ahora, zonas donde YA empezó el día del evento]
  //  inicio: ES = e - 1 h, RD = e + 4 h, NY = e + 5 h
  const STARTS = [
    [+1.5 * HOUR, []],
    [+0.5 * HOUR, ["ES"]],
    [-4.5 * HOUR, ["ES", "RD"]],
    [-5.5 * HOUR, ["ES", "RD", "NY"]],
  ];
  // [eventDate relativa a ahora, zonas donde YA TERMINÓ el día del evento]
  //  fin: ES = e + 23 h, RD = e + 28 h, NY = e + 29 h
  const ENDS = [
    [-22.5 * HOUR, []],
    [-23.5 * HOUR, ["ES"]],
    [-28.5 * HOUR, ["ES", "RD"]],
    [-29.5 * HOUR, ["ES", "RD", "NY"]],
  ];

  for (const [delta, started] of STARTS) {
    for (const [name, zone] of Object.entries(ZONES)) {
      const ok = started.includes(name);
      const when = `${delta / HOUR > 0 ? "+" : ""}${delta / HOUR} h`;

      test(`${ok ? "✅" : "❌"} revelar · ${name} (${zone.utcOffsetMinutes}) · eventDate ahora ${when}`, async () => {
        await drawnGroup([A, B, C], { eventDate: Date.now() + delta, ...zone });
        const write = updateDoc(gdoc(as(A)), { status: "REVEALED" });
        await (ok ? assertSucceeds(write) : assertFails(write));
      });

      test(`${ok ? "✅" : "❌"} completar y salir · ${name} (${zone.utcOffsetMinutes}) · eventDate ahora ${when}`, async () => {
        await drawnGroup([A, B, C], { eventDate: Date.now() + delta, ...zone });
        const complete = updateDoc(gdoc(as(A)), {
          status: "COMPLETED", wasRevealed: false, completedAt: serverTimestamp(),
          activeUntil: serverTimestamp(), // [R-48]
        });
        await (ok ? assertSucceeds(complete) : assertFails(complete));
        // Después del sorteo solo se sale de un grupo completado [M-11]
        const leave = updateDoc(gdoc(as(B)), {
          members: [A, C], [`memberNames.${B}`]: deleteField(), [`wishlists.${B}`]: deleteField(),
        });
        await (ok ? assertSucceeds(leave) : assertFails(leave));
      });
    }
  }

  /** Disolver sin las comprobaciones de la app, para probar solo las reglas. */
  async function dissolveWrite(fs) {
    const batch = writeBatch(fs);
    for (const m of [A, B, C]) batch.delete(doc(fs, "angelito_groups", G, "assignments", m));
    batch.update(gdoc(fs), {
      members: [A, B, C], status: "READY", revealedAt: null, drawnAt: null, viewedBy: [],
      isLocked: true, lockedBeforeDraw: deleteField(), assignments: deleteField(),
    });
    return batch.commit();
  }

  for (const [delta, ended] of ENDS) {
    for (const [name, zone] of Object.entries(ZONES)) {
      const ok = !ended.includes(name);
      test(`${ok ? "✅" : "❌"} disolver · ${name} (${zone.utcOffsetMinutes}) · eventDate ahora ${delta / HOUR} h`, async () => {
        await drawnGroup([A, B, C], { eventDate: Date.now() + delta, ...zone });
        const write = dissolveWrite(as(A));
        await (ok ? assertSucceeds(write) : assertFails(write));
      });
    }
  }

  test("✅ grupo viejo sin los campos = RD (-240): igual que antes", async () => {
    await drawnGroup([A, B, C], { eventDate: Date.now() - 4.5 * HOUR });
    await assertSucceeds(updateDoc(gdoc(as(A)), { status: "REVEALED" }));
    await env.clearFirestore();
    await drawnGroup([A, B, C], { eventDate: Date.now() - 3.5 * HOUR });
    await assertFails(updateDoc(gdoc(as(A)), { status: "REVEALED" }));
  });

  test("✅ crear con zona y diferencia (RD, España, Nueva York, Kiribati +840, Baker -720)", async () => {
    for (const zone of [RD, ES, NY, { timeZone: "Pacific/Kiritimati", utcOffsetMinutes: 840 },
      { timeZone: "Etc/GMT+12", utcOffsetMinutes: -720 }]) {
      await env.clearFirestore();
      await assertSucceeds(app.createGroup(as(A), A, { eventDate: eventDateInDays(10), ...zone }));
    }
  });

  test("❌ diferencia fuera de -720..840 o que no es entero; zona con caracteres raros", async () => {
    const base = groupData({ adminId: A, members: [A], status: "PENDING" });
    for (const bad of [841, -721, "60", 60.5, null]) {
      await assertFails(app.createGroupDoc(as(A), A, G, { ...base, timeZone: "Europe/Madrid", utcOffsetMinutes: bad }));
    }
    for (const bad of ["Europe Madrid", "x".repeat(65), 60, "<script>"]) {
      await assertFails(app.createGroupDoc(as(A), A, G, { ...base, timeZone: bad, utcOffsetMinutes: 60 }));
    }
    await seedGroup(env, G, { ...base, ...ES });
    await assertFails(updateDoc(gdoc(as(A)), { utcOffsetMinutes: 900 }));
  });

  test("❌ crear con un día que ya terminó en la zona del grupo (✅ el mismo día sigue en RD)", async () => {
    const eventDate = Date.now() - 23.5 * HOUR; // ES ya terminó (e + 23 h); RD sigue (e + 28 h)
    await assertFails(app.createGroup(as(A), A, { eventDate, ...ES }));
    await assertSucceeds(app.createGroup(as(A), A, { eventDate, ...RD }));
  });

  test("✅ cambiar la fecha y la zona; ❌ cambiar solo la zona si en la nueva ya terminó el día", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C], eventDate: eventDateInDays(10), ...RD }));
    await assertSucceeds(app.updateGroup(as(A), G, A, {
      groupName: "Angelito Madrid", eventDate: eventDateInDays(20), ...ES,
    }));
    await env.clearFirestore();
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C], eventDate: Date.now() - 23.5 * HOUR, ...RD }));
    await assertFails(updateDoc(gdoc(as(A)), ES));
    // Sin tocar la fecha ni la zona, el grupo se sigue editando
    await assertSucceeds(updateDoc(gdoc(as(A)), { groupName: "Otro nombre" }));
  });

  test("❌ un miembro que no es admin no puede cambiar la zona", async () => {
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C], eventDate: eventDateInDays(10), ...RD }));
    await assertFails(updateDoc(gdoc(as(B)), ES));
  });
});

// =====================================================================================
// Límites contra abuso [R-42]: que nadie gaste la cuota gratis (plan Spark) ni llene la base.
describe("Límites contra abuso [R-42]", () => {
  const uids = (prefix, n) => Array.from({ length: n }, (_, i) => `${prefix}${i}`);
  const userDoc = (fs, uid) => doc(fs, "users", uid);

  /** Perfil con el contador de grupos ya avanzado (como si los hubiera creado antes). */
  async function seedCounter(uid, groupsCreated, windowStartMillis) {
    await seed(env, (fs) => setDoc(userDoc(fs, uid), {
      userId: uid, name: nameOf(uid), createdAt: Date.now(),
      groupsCreated, groupsWindowStart: Timestamp.fromMillis(windowStartMillis),
    }));
  }

  // ---- Grupos creados por persona: 20 cada 30 días ----

  test("✅ el primer grupo empieza la cuenta en users/{uid}", async () => {
    await app.register(as(A), A, "Ana");
    await assertSucceeds(app.createGroup(as(A), A));
    const user = await read(env, `users/${A}`);
    assert.equal(user.groupsCreated, 1);
    assert.ok(user.groupsWindowStart);
  });

  test("✅ el grupo 20 de la ventana; ❌ el 21", async () => {
    await seedCounter(A, 19, Date.now() - DAY);
    await assertSucceeds(app.createGroup(as(A), A));
    assert.equal((await read(env, `users/${A}`)).groupsCreated, 20);
    await assert.rejects(app.createGroup(as(A), A), /Ya creaste 20 grupos/); // la app lo frena antes
    // Y escribiendo directo, sin la app, tampoco
    const fs = as(A);
    const batch = writeBatch(fs);
    batch.set(doc(collection(fs, "angelito_groups")), groupData({ adminId: A, members: [A], status: "PENDING" }));
    batch.set(userDoc(fs, A), { groupsCreated: 21 }, { merge: true });
    await assertFails(batch.commit());
  });

  test("✅ pasados 30 días la cuenta vuelve a 1", async () => {
    await seedCounter(A, 20, Date.now() - 31 * DAY);
    await assertSucceeds(app.createGroup(as(A), A));
    assert.equal((await read(env, `users/${A}`)).groupsCreated, 1);
  });

  test("❌ crear un grupo sin sumar el contador", async () => {
    await app.register(as(A), A, "Ana");
    await assertFails(setDoc(doc(collection(as(A), "angelito_groups")),
      groupData({ adminId: A, members: [A], status: "PENDING" })));
  });

  test("❌ bajar el contador, saltar de a 2 o empezar otra ventana antes de tiempo", async () => {
    await seedCounter(A, 10, Date.now() - DAY);
    await assertFails(updateDoc(userDoc(as(A), A), { groupsCreated: 0 }));
    await assertFails(updateDoc(userDoc(as(A), A), { groupsCreated: 12 }));
    await assertFails(updateDoc(userDoc(as(A), A), { groupsCreated: 1, groupsWindowStart: serverTimestamp() }));
    await assertFails(updateDoc(userDoc(as(A), A), { groupsWindowStart: Timestamp.fromMillis(Date.now() - 40 * DAY) }));
  });

  // ---- Campos y tamaños del grupo ----

  test("❌ crear un grupo con un campo que no existe", async () => {
    const fs = as(A);
    const batch = writeBatch(fs);
    batch.set(doc(collection(fs, "angelito_groups")),
      { ...groupData({ adminId: A, members: [A], status: "PENDING" }), relleno: "x".repeat(1000) });
    batch.set(userDoc(fs, A), { groupsCreated: 1, groupsWindowStart: serverTimestamp() }, { merge: true });
    await assertFails(batch.commit());
  });

  test("❌ el admin agrega un campo que no existe; ✅ los campos que faltan en grupos viejos sí", async () => {
    const { viewedBy, ...old } = groupData({ adminId: A, members: [A, B, C] });
    await seedGroup(env, G, old);
    await assertFails(updateDoc(gdoc(as(A)), { relleno: "x" }));
    await assertSucceeds(updateDoc(gdoc(as(A)), { viewedBy: [] }));
  });

  test("✅ descripción de 1000 y lugar de 300; ❌ más largos", async () => {
    await openGroup();
    await assertSucceeds(updateDoc(gdoc(as(A)), { description: "x".repeat(1000), locationAddress: "y".repeat(300) }));
    await assertFails(updateDoc(gdoc(as(A)), { description: "x".repeat(1001) }));
    await assertFails(updateDoc(gdoc(as(A)), { locationName: "x".repeat(301) }));
    await assertFails(updateDoc(gdoc(as(A)), { locationAddress: "x".repeat(301) }));
    await assertFails(updateDoc(gdoc(as(A)), { locationPlaceName: "x".repeat(301) }));
    await assertFails(updateDoc(gdoc(as(A)), { inviteCode: "x".repeat(9) }));
  });

  test("❌ crear un grupo con una descripción de más de 1000", async () => {
    const fs = as(A);
    const batch = writeBatch(fs);
    batch.set(doc(collection(fs, "angelito_groups")),
      groupData({ adminId: A, members: [A], status: "PENDING", description: "x".repeat(1001) }));
    batch.set(userDoc(fs, A), { groupsCreated: 1, groupsWindowStart: serverTimestamp() }, { merge: true });
    await assertFails(batch.commit());
  });

  // ---- Listas ----

  test("❌ bloquear a la persona 101; ✅ desbloquear con la lista llena", async () => {
    const blocked = Object.fromEntries(uids("b", 100).map((u) => [u, "Bloqueado"]));
    await seedGroup(env, G, groupData({ adminId: A, members: [A, B, C], inviteCode: CODE, blocked, pendingRequests: [X] }),
      { requests: { [X]: { name: "Xavi", code: CODE, status: "PENDING", requestedAt: Timestamp.now() } }, inviteCode: CODE });
    await assertFails(app.rejectJoinRequest(as(A), G, X, "Xavi", true));
    await assertSucceeds(app.rejectJoinRequest(as(A), G, X, "Xavi", false)); // rechazar sin bloquear, sí
    await assertSucceeds(app.unblockUser(as(A), G, "b0"));
  });

  test("❌ solicitar entrar cuando ya hay 100 solicitudes esperando", async () => {
    await openGroup([A, B, C], { pendingRequests: uids("p", 100) });
    await assertFails(app.requestToJoin(as(X), CODE, G, X));
    await env.clearFirestore();
    await openGroup([A, B, C], { pendingRequests: uids("p", 99) });
    await assertSucceeds(app.requestToJoin(as(X), CODE, G, X));
  });

  test("❌ el admin llena viewedBy con más de 50", async () => {
    await openGroup();
    await assertFails(updateDoc(gdoc(as(A)), { viewedBy: uids("v", 51) }));
  });

  test("❌ solicitud con un código de más de 8 caracteres", async () => {
    await openGroup();
    const fs = as(X);
    const batch = writeBatch(fs);
    batch.set(doc(fs, "angelito_groups", G, "join_requests", X),
      { name: "Xavi", code: "x".repeat(9), status: "PENDING", requestedAt: serverTimestamp() });
    batch.update(gdoc(fs), { pendingRequests: arrayUnion(X) });
    await assertFails(batch.commit());
  });

  // ---- Escribir el mismo documento muy seguido ----

  test("✅ cambiar el nombre; ❌ cambiarlo otra vez enseguida (máximo 1 cada 5 s)", async () => {
    await app.register(as(A), A, "Ana");
    await assertSucceeds(app.updateUserInfo(as(A), A, "Ana María"));
    await assertFails(app.updateUserInfo(as(A), A, "Ana María Pérez"));
    // Sin la hora del servidor tampoco
    await assertFails(updateDoc(userDoc(as(A), A), { name: "Otra" }));
    // Otras cosas del perfil no esperan (ocultar grupos, última actividad)
    await assertSucceeds(app.setGroupHidden(as(A), A, G, true));
    await assertSucceeds(app.saveLastActive(as(A), A));
  });

  test("✅ cambiar el nombre pasados 5 s", async () => {
    await seed(env, (fs) => setDoc(userDoc(fs, A), {
      userId: A, name: "Ana", createdAt: Date.now(), updatedAt: Timestamp.fromMillis(Date.now() - 6000),
    }));
    await assertSucceeds(app.updateUserInfo(as(A), A, "Ana María"));
  });

  test("❌ updatedAt con la hora del teléfono", async () => {
    await app.register(as(A), A, "Ana");
    await assertFails(updateDoc(userDoc(as(A), A), { updatedAt: Timestamp.fromMillis(Date.now() + 365 * DAY) }));
  });

  test("✅ configuración; ❌ escribirla otra vez enseguida, con campos extra o sin hora del servidor", async () => {
    await assertSucceeds(app.saveSettings(as(A), A));
    await assertFails(app.saveSettings(as(A), A)); // menos de 2 s
    await env.clearFirestore();
    const ref = doc(as(A), "user_settings", A);
    await assertFails(setDoc(ref, { notificationsEnabled: true, relleno: "x", updatedAt: serverTimestamp() }));
    await assertFails(setDoc(ref, { notificationsEnabled: "sí", updatedAt: serverTimestamp() }));
    await assertFails(setDoc(ref, { notificationsEnabled: true }));
  });

  test("✅ configuración pasados 2 s", async () => {
    await seed(env, (fs) => setDoc(doc(fs, "user_settings", A), {
      notificationsEnabled: true, updatedAt: Timestamp.fromMillis(Date.now() - 3000),
    }));
    await assertSucceeds(app.saveSettings(as(A), A));
  });

  // ---- Nadie lista colecciones enteras ----

  test("❌ listar user_settings, private o los códigos; solo get del propio", async () => {
    await seed(env, async (fs) => {
      await setDoc(doc(fs, "user_settings", A), { notificationsEnabled: true });
      await setDoc(doc(fs, "users", A, "private", "data"), { fcmToken: "t" });
    });
    await assertFails(getDocs(collection(as(A), "user_settings")));
    await assertFails(getDocs(query(collection(as(A), "user_settings"), where("notificationsEnabled", "==", true))));
    await assertFails(getDocs(collection(as(A), "users", A, "private")));
    await assertSucceeds(getDoc(doc(as(A), "user_settings", A)));
    await assertSucceeds(getDoc(doc(as(A), "users", A, "private", "data")));
  });
});
