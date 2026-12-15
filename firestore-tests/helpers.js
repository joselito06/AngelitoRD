// Utilidades compartidas por las pruebas de firestore.rules.
// `app` repite las escrituras de AngelitoRepository.kt con el SDK web, en el mismo orden
// y con los mismos campos, para que las reglas vean exactamente lo que manda el teléfono.

import { readFileSync } from "node:fs";
import { initializeTestEnvironment } from "@firebase/rules-unit-testing";
import {
  addDoc, arrayRemove, arrayUnion, collection, deleteDoc, deleteField, doc, getDoc, getDocs,
  limit, orderBy, query, runTransaction, serverTimestamp, setDoc, Timestamp, updateDoc, where, writeBatch,
} from "firebase/firestore";

export const PROJECT_ID = "demo-angelitord";
export const DAY = 24 * 60 * 60 * 1000;
export const HOUR = 60 * 60 * 1000;
export const LIFECYCLE_BASELINE_MILLIS = 1_798_761_600_000; // 1/1/2027 UTC
export const MAX_GROUP_MEMBERS = 50;
// Límites contra abuso, iguales a GroupValidation.kt [R-42]
export const GROUP_LIMIT = 20;
export const GROUP_LIMIT_WINDOW_DAYS = 30;
export const MAX_DESCRIPTION = 1000;
export const MAX_LOCATION_TEXT = 300;
export const MAX_BLOCKED = 100;

/** Copia de nextGroupCount (GroupValidation.kt): [grupos, ventana nueva] o null si llegó al límite. */
export function nextGroupCount(count, windowStart, now = Date.now()) {
  const expired = windowStart == null || now > windowStart + GROUP_LIMIT_WINDOW_DAYS * DAY + HOUR;
  if (expired) return [1, true];
  if (count >= GROUP_LIMIT) return null;
  return [count + 1, false];
}

export async function createEnv() {
  return initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") },
  });
}

const NAMES = { ana: "Ana", beto: "Beto", carla: "Carla", dario: "Darío", eva: "Eva", xavi: "Xavi" };
export const nameOf = (uid) => NAMES[uid] ?? `Persona ${uid}`;

/** Medianoche UTC de hoy + días (así guarda la app eventDate). */
export function eventDateInDays(days) {
  const d = new Date();
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate()) + days * DAY;
}

/**
 * Copia de activeUntilFor (GroupLifecycle.kt) [R-48]: hasta cuándo el grupo sale en Activos.
 * Para el grupo recién sorteado, pasar drawnAt = Timestamp de ahora.
 */
export function activeUntilFor(g, now = Date.now()) {
  if (g.status === "COMPLETED") return g.completedAt ?? Timestamp.fromMillis(now);
  if (g.eventDate != null) return Timestamp.fromMillis(g.eventDate + 7 * DAY);
  if (isDrawn(g)) {
    const drawn = g.drawnAt ? g.drawnAt.toMillis() : LIFECYCLE_BASELINE_MILLIS;
    return Timestamp.fromMillis(drawn + 60 * DAY);
  }
  return Timestamp.fromMillis(now + 365 * DAY);
}

/** Documento del grupo con la forma que escribe AngelitoGroup (Kotlin), con activeUntil calculado. */
export function groupData(args) {
  const g = groupDataRaw(args);
  return "activeUntil" in args ? g : { ...g, activeUntil: activeUntilFor(g) };
}

function groupDataRaw({ adminId, members, status, ...extra }) {
  return {
    groupName: "Angelito de prueba",
    adminId,
    members,
    memberNames: Object.fromEntries(members.map((m) => [m, nameOf(m)])),
    inviteCode: "",
    pendingRequests: [],
    wishlists: {},
    viewedBy: [],
    blocked: {},
    exclusions: [],
    organizerOnlyUid: "",
    status: status ?? (members.length >= 3 ? "READY" : "PENDING"),
    drawnAt: null,
    budget: null,
    eventDate: null,
    eventTime: null, // minutos desde la medianoche, hora de RD
    description: "",
    createdAt: Date.now(),
    revealedAt: null,
    completedAt: null, // [R-11]
    wasRevealed: false, // [R-11]
    isLocked: false,
    lockedBeforeDraw: null, // [R-12]
    locationName: "",
    locationLatitude: null,
    locationLongitude: null,
    locationAddress: "",
    locationPlaceName: "",
    ...extra,
  };
}

/** Grupo ya sorteado: ciclo m0 -> m1 -> ... -> m0 */
export function cycle(members) {
  return Object.fromEntries(members.map((m, i) => [m, members[(i + 1) % members.length]]));
}

export function drawnGroupData({ adminId, members, ...extra }) {
  return groupData({
    adminId, members, status: "ASSIGNED", isLocked: true,
    drawnAt: Timestamp.now(), ...extra,
  });
}

/** Escribe datos sin reglas (como si los hubiera dejado otra versión o la consola). */
export async function seed(env, fn) {
  await env.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
}

export async function seedGroup(env, id, data, { assignments, requests, inviteCode } = {}) {
  await seed(env, async (fs) => {
    await setDoc(doc(fs, "angelito_groups", id), data);
    for (const [giver, receiver] of Object.entries(assignments ?? {})) {
      await setDoc(doc(fs, "angelito_groups", id, "assignments", giver), { receiverId: receiver });
    }
    for (const [uid, req] of Object.entries(requests ?? {})) {
      await setDoc(doc(fs, "angelito_groups", id, "join_requests", uid), req);
    }
    if (inviteCode) await setDoc(doc(fs, "invite_codes", inviteCode), preview(id, data));
  });
}

export async function read(env, path) {
  let data;
  await seed(env, async (fs) => {
    const snap = await getDoc(doc(fs, path));
    data = snap.exists() ? snap.data() : undefined;
  });
  return data;
}

export async function count(env, path) {
  let n = 0;
  await seed(env, async (fs) => { n = (await getDocs(collection(fs, path))).size; });
  return n;
}

// ---------------------------------------------------------------------------
// Lógica de la app (copias de GroupLifecycle.kt y AdminTransfer.kt)
// ---------------------------------------------------------------------------

export const isDrawn = (g) => g.status !== "PENDING" && g.status !== "READY";

export function isCompleted(g, now = Date.now()) {
  if (g.status === "COMPLETED") return true; // lo marcó el admin [R-11]
  if (!isDrawn(g)) return false;
  const end = g.eventDate != null
    ? g.eventDate + 7 * DAY
    : (g.drawnAt ? g.drawnAt.toMillis() : LIFECYCLE_BASELINE_MILLIS) + 60 * DAY;
  return now > end;
}

/**
 * Zona del evento [R-33], copia de GroupLifecycle.kt: inicio del día = eventDate -
 * utcOffsetMinutes * 60000, fin = inicio + 24 h. Sin el campo, -240 (RD): +4 h y +28 h.
 */
export const offsetOf = (g) => g?.utcOffsetMinutes ?? -240;
export const dayStart = (eventDate, offset = -240) => eventDate - offset * 60_000;

export const hasEventPassed = (eventDate, now = Date.now(), offset = -240) =>
  eventDate != null && now > dayStart(eventDate, offset) + DAY;

/** Copias de DrawSettings.kt. [S-09, S-10] */
export const exclusionKey = (a, b) => (a < b ? `${a}|${b}` : `${b}|${a}`);
export const participants = (g) => g.members.filter((m) => m !== (g.organizerOnlyUid ?? ""));

/**
 * Copia simple de AngelitoAssigner: permutaciones al azar hasta una que cumpla todo.
 * Suficiente para las pruebas (pocas personas); null = imposible.
 */
export function assign(people, exclusions = []) {
  const forbidden = new Set(exclusions);
  const ok = (g, r) => g !== r && !forbidden.has(exclusionKey(g, r));
  for (let i = 0; i < 5000; i++) {
    const receivers = shuffled(people);
    if (people.every((g, j) => ok(g, receivers[j]))) {
      return Object.fromEntries(people.map((g, j) => [g, receivers[j]]));
    }
  }
  return null;
}

/** Copia de canReveal (GroupLifecycle.kt): desde que empieza el día en la zona del grupo. [V-02, R-33] */
export const canReveal = (eventDate, now = Date.now(), offset = -240) =>
  eventDate != null && now >= dayStart(eventDate, offset);

export const adminCandidates = (g) =>
  g.members.filter((m) => m !== g.adminId && (g.memberNames ?? {})[m] !== "");

export function preview(groupId, g) {
  return {
    groupId,
    groupName: g.groupName,
    adminName: (g.memberNames ?? {})[g.adminId] ?? "",
    memberCount: g.members.length,
    eventDate: g.eventDate ?? null,
    acceptingMembers: !(g.isLocked ?? false) && g.members.length < MAX_GROUP_MEMBERS &&
      (g.status === "PENDING" || g.status === "READY"),
  };
}

function shuffled(list) {
  const a = [...list];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}

// ---------------------------------------------------------------------------
// Puerto de AngelitoRepository.kt
// ---------------------------------------------------------------------------

const groupRef = (fs, id) => doc(fs, "angelito_groups", id);
const requestRef = (fs, gid, uid) => doc(fs, "angelito_groups", gid, "join_requests", uid);
const assignmentRef = (fs, gid, uid) => doc(fs, "angelito_groups", gid, "assignments", uid);
const reassignRef = (fs, gid, uid) => doc(fs, "angelito_groups", gid, "reassign", uid); // [R-21]
const anonymizedOf = (g) => g.members.filter((m) => (g.memberNames ?? {})[m] === "");
const codeRef = (fs, code) => doc(fs, "invite_codes", code);
const userRef = (fs, uid) => doc(fs, "users", uid);
const privateRef = (fs, uid) => doc(fs, "users", uid, "private", "data");

function deleteGroupWithRelated(tx, fs, groupId, g) {
  if (isDrawn(g)) {
    g.members.forEach((m) => tx.delete(assignmentRef(fs, groupId, m)));
    anonymizedOf(g).forEach((m) => tx.delete(reassignRef(fs, groupId, m))); // [R-21]
  }
  if (g.inviteCode) tx.delete(codeRef(fs, g.inviteCode));
  (g.pendingRequests ?? []).forEach((uid) => tx.delete(requestRef(fs, groupId, uid)));
  tx.delete(groupRef(fs, groupId));
}

async function getGroupAsAdmin(tx, fs, groupId, adminId) {
  const g = (await tx.get(groupRef(fs, groupId))).data();
  if (!g) throw new Error("Grupo no encontrado");
  if (g.adminId !== adminId) throw new Error("Ya no eres el administrador de este grupo");
  return g;
}

export const app = {
  // ---- Cuenta ----
  async register(fs, uid, name) {
    await setDoc(userRef(fs, uid), { userId: uid, name, createdAt: Date.now() });
  },
  async saveLastActive(fs, uid) {
    await setDoc(userRef(fs, uid), { lastActiveAt: serverTimestamp() }, { merge: true });
  },
  /** saveFcmToken. firstTime = todavía no se quitaron correo y token del perfil público. */
  async saveFcmToken(fs, uid, token, email, firstTime = true) {
    if (firstTime) {
      await updateDoc(userRef(fs, uid), {
        email: deleteField(), fcmToken: deleteField(), phoneNumber: deleteField(),
      });
    }
    const data = { fcmToken: token };
    if (email) data.email = email;
    await setDoc(privateRef(fs, uid), data, { merge: true });
  },
  async clearFcmToken(fs, uid) {
    await updateDoc(privateRef(fs, uid), { fcmToken: deleteField() });
  },
  async ensureUserDocument(fs, uid, displayName) {
    const snap = await getDoc(userRef(fs, uid));
    if (snap.data()?.name) return;
    await setDoc(userRef(fs, uid), {
      userId: uid, name: (displayName ?? "").trim() || "Participante", createdAt: Date.now(),
      updatedAt: serverTimestamp(), // [R-42]
    }, { merge: true });
  },
  async updateUserInfo(fs, uid, name) {
    // Con la hora del servidor: como mucho un cambio cada 5 s [R-42]
    await updateDoc(userRef(fs, uid), { name, updatedAt: serverTimestamp() });
    const groups = await getDocs(query(collection(fs, "angelito_groups"), where("members", "array-contains", uid)));
    if (!groups.empty) {
      const batch = writeBatch(fs);
      groups.docs.forEach((d) => batch.update(d.ref, `memberNames.${uid}`, name));
      await batch.commit();
    }
  },
  async setGroupHidden(fs, uid, groupId, hidden) {
    await updateDoc(userRef(fs, uid), {
      hiddenGroups: hidden ? arrayUnion(groupId) : arrayRemove(groupId),
    });
  },
  async saveSettings(fs, uid) {
    // SettingsViewModel junta los cambios seguidos; updatedAt con la hora del servidor [R-42]
    await setDoc(doc(fs, "user_settings", uid), {
      notificationsEnabled: true, vibrationEnabled: true, soundEnabled: true, analyticsEnabled: true,
      lastUpdated: Date.now(), updatedAt: serverTimestamp(),
    });
  },
  async deleteAccountData(fs, uid, myRequestGroupIds = []) {
    for (const gid of myRequestGroupIds) await app.cancelJoinRequest(fs, gid, uid);

    const refs = (await getDocs(query(collection(fs, "angelito_groups"), where("members", "array-contains", uid))))
      .docs.map((d) => d.ref);
    let staysInDrawnGroup = false;
    for (const ref of refs) {
      const stays = await runTransaction(fs, async (tx) => {
        const g = (await tx.get(ref)).data();
        if (!g || !g.members.includes(uid)) return false;
        const isAdmin = g.adminId === uid;
        const others = g.members.filter((m) => m !== uid);
        const newAdminId = others.find((m) => (g.memberNames ?? {})[m] !== "");
        // R-21: a quién le regalo (se lee antes de escribir)
        const myRef = assignmentRef(fs, ref.id, uid);
        const myReceiver = g.status === "ASSIGNED" && !(isAdmin && newAdminId == null)
          ? (await tx.get(myRef)).data()?.receiverId : undefined;
        if (isAdmin && newAdminId == null) {
          deleteGroupWithRelated(tx, fs, ref.id, g);
          return false;
        }
        if (isDrawn(g)) {
          const updates = { [`memberNames.${uid}`]: "", [`wishlists.${uid}`]: deleteField() };
          if (isAdmin) updates.adminId = newAdminId;
          tx.update(ref, updates);
          if (myReceiver) {
            tx.set(reassignRef(fs, ref.id, uid), { receiverId: myReceiver });
            tx.delete(myRef);
          }
          return true;
        }
        const updates = {
          members: others,
          status: others.length >= 3 ? g.status : "PENDING",
          [`memberNames.${uid}`]: deleteField(),
          [`wishlists.${uid}`]: deleteField(),
        };
        if (isAdmin) updates.adminId = newAdminId;
        tx.update(ref, updates);
        return false;
      });
      if (stays) staysInDrawnGroup = true;
    }
    await deleteDoc(privateRef(fs, uid));
    if (staysInDrawnGroup) {
      await setDoc(userRef(fs, uid), {
        userId: uid, name: "Usuario eliminado", isAnonymized: true, deletedAt: serverTimestamp(),
      });
    } else {
      await deleteDoc(userRef(fs, uid));
    }
    await deleteDoc(doc(fs, "user_settings", uid));
  },

  // ---- Grupos ----
  // Como AngelitoRepository.createGroup: guarda la zona del evento y su diferencia con UTC [R-33]
  async createGroup(fs, uid, {
    groupName = "Navidad en casa", budget = null, eventDate = null,
    timeZone = "America/Santo_Domingo", utcOffsetMinutes = -240,
  } = {}) {
    // Máximo 20 grupos cada 30 días, contados en users/{uid} en la misma transacción [R-42]
    const ref = doc(collection(fs, "angelito_groups"));
    await runTransaction(fs, async (tx) => {
      const user = (await tx.get(userRef(fs, uid))).data() ?? {};
      const next = nextGroupCount(user.groupsCreated ?? 0, user.groupsWindowStart?.toMillis() ?? null);
      if (!next) throw new Error(`Ya creaste ${GROUP_LIMIT} grupos en los últimos ${GROUP_LIMIT_WINDOW_DAYS} días`);
      const [groupsCreated, newWindow] = next;
      const counter = { groupsCreated };
      if (newWindow) counter.groupsWindowStart = serverTimestamp();
      tx.set(ref, groupData({
        adminId: uid, members: [uid], status: "PENDING", groupName: groupName.trim(), budget, eventDate,
        timeZone, utcOffsetMinutes,
      }));
      tx.set(userRef(fs, uid), counter, { merge: true });
    });
    return ref.id;
  },
  /**
   * Escribe un documento de grupo con datos a elección de la prueba, sumando el contador de
   * users/{uid} como la app [R-42]. Sirve para probar qué campos aceptan las reglas al crear.
   */
  async createGroupDoc(fs, uid, id, data) {
    const ref = id ? groupRef(fs, id) : doc(collection(fs, "angelito_groups"));
    await runTransaction(fs, async (tx) => {
      const user = (await tx.get(userRef(fs, uid))).data() ?? {};
      const next = nextGroupCount(user.groupsCreated ?? 0, user.groupsWindowStart?.toMillis() ?? null);
      const [groupsCreated, newWindow] = next ?? [GROUP_LIMIT + 1, false];
      const counter = { groupsCreated };
      if (newWindow) counter.groupsWindowStart = serverTimestamp();
      tx.set(ref, data);
      tx.set(userRef(fs, uid), counter, { merge: true });
    });
  },
  async observeUserGroups(fs, uid) {
    const snap = await getDocs(query(collection(fs, "angelito_groups"), where("members", "array-contains", uid)));
    return snap.docs.map((d) => d.id);
  },
  async getGroup(fs, groupId) {
    return (await getDoc(groupRef(fs, groupId))).data();
  },
  async updateGroup(fs, groupId, adminId, {
    groupName, budget = null, eventDate = null, description = "", timeZone = null, utcOffsetMinutes = null,
  }) {
    const g = (await getDoc(groupRef(fs, groupId))).data();
    if (g.adminId !== adminId) throw new Error("Solo el administrador puede editar el grupo");
    const updates = { groupName, description, locationName: "" };
    if (budget != null) updates.budget = budget;
    if (eventDate != null) updates.eventDate = eventDate;
    // [R-48] con la fecha nueva, o sin fecha y sin sortear (365 días desde esta edición)
    const dateChanged = eventDate != null && eventDate !== g.eventDate;
    const edited = { ...g, eventDate: eventDate ?? g.eventDate ?? null };
    if (g.status !== "COMPLETED" && (dateChanged || (edited.eventDate == null && !isDrawn(edited)))) {
      updates.activeUntil = activeUntilFor(edited);
    }
    // Solo si cambian la fecha o la zona [R-33]
    if (timeZone != null) updates.timeZone = timeZone;
    if (utcOffsetMinutes != null) updates.utcOffsetMinutes = utcOffsetMinutes;
    await updateDoc(groupRef(fs, groupId), updates);
  },
  async fillMemberNames(fs, groupId, names) {
    await updateDoc(groupRef(fs, groupId),
      Object.fromEntries(Object.entries(names).map(([uid, n]) => [`memberNames.${uid}`, n])));
  },
  async saveWishlist(fs, groupId, uid, text) {
    await updateDoc(groupRef(fs, groupId), `wishlists.${uid}`, text.trim() || deleteField());
  },

  // ---- Código de invitación ----
  async createOrRotateInviteCode(fs, groupId, adminId, rotate, candidate) {
    return runTransaction(fs, async (tx) => {
      const g = (await tx.get(groupRef(fs, groupId))).data();
      if (!g) throw new Error("Grupo no encontrado");
      if (g.adminId !== adminId) throw new Error("Solo el administrador puede generar el código");
      if (!rotate && g.inviteCode) return g.inviteCode;
      if ((await tx.get(codeRef(fs, candidate))).exists()) throw new Error("choque de código");
      tx.set(codeRef(fs, candidate), preview(groupId, g));
      tx.update(groupRef(fs, groupId), "inviteCode", candidate);
      if (g.inviteCode) tx.delete(codeRef(fs, g.inviteCode));
      return candidate;
    });
  },
  async getInvitePreview(fs, code) {
    return (await getDoc(codeRef(fs, code))).data() ?? null;
  },
  async updateInvitePreview(fs, code, data) {
    await setDoc(codeRef(fs, code), data);
  },

  // ---- Solicitudes ----
  async requestToJoin(fs, code, groupId, uid, name = nameOf(uid)) {
    const existing = (await getDoc(requestRef(fs, groupId, uid))).data();
    if (existing?.status !== "PENDING") {
      const batch = writeBatch(fs);
      batch.set(requestRef(fs, groupId, uid), {
        name, code, status: "PENDING", requestedAt: serverTimestamp(),
      });
      batch.update(groupRef(fs, groupId), "pendingRequests", arrayUnion(uid));
      await batch.commit();
    }
  },
  async cancelJoinRequest(fs, groupId, uid) {
    try {
      const batch = writeBatch(fs);
      batch.delete(requestRef(fs, groupId, uid));
      batch.update(groupRef(fs, groupId), "pendingRequests", arrayRemove(uid));
      await batch.commit();
    } catch {
      await deleteDoc(requestRef(fs, groupId, uid));
    }
  },
  async getMyJoinRequest(fs, groupId, uid) {
    return (await getDoc(requestRef(fs, groupId, uid))).data() ?? null;
  },
  async observeJoinRequests(fs, groupId) {
    const snap = await getDocs(query(collection(fs, "angelito_groups", groupId, "join_requests"),
      where("status", "==", "PENDING")));
    return snap.docs.map((d) => d.id);
  },
  // Versión anterior de la app (una persona por transacción): las reglas la siguen permitiendo.
  async acceptJoinRequest(fs, groupId, requesterId, adminId) {
    await runTransaction(fs, async (tx) => {
      const g = (await tx.get(groupRef(fs, groupId))).data();
      const req = (await tx.get(requestRef(fs, groupId, requesterId))).data();
      if (!g) throw new Error("Grupo no encontrado");
      if (g.adminId !== adminId) throw new Error("Solo el administrador puede aceptar solicitudes");
      if (isDrawn(g)) throw new Error("Este grupo ya hizo el sorteo");
      if (g.isLocked) throw new Error("Este grupo está bloqueado");
      if (g.members.length >= MAX_GROUP_MEMBERS) throw new Error("Grupo lleno");
      if (!req || !(g.pendingRequests ?? []).includes(requesterId)) throw new Error("Esta solicitud ya no está pendiente");
      const members = [...g.members, requesterId];
      tx.update(groupRef(fs, groupId), {
        members,
        status: members.length >= 3 ? "READY" : "PENDING",
        pendingRequests: g.pendingRequests.filter((u) => u !== requesterId),
        [`memberNames.${requesterId}`]: req.name,
      });
      tx.delete(requestRef(fs, groupId, requesterId));
    });
  },
  /**
   * Aceptar varias (hasta 8) en una sola transacción: lee solo el grupo, una vez. Los
   * nombres vienen de la lista de solicitudes que el admin ya tiene. Las que ya no están
   * pendientes, o no caben, se saltan y se devuelven. [R-27]
   */
  async acceptJoinRequests(fs, groupId, requests, adminId) {
    return runTransaction(fs, async (tx) => {
      const g = (await tx.get(groupRef(fs, groupId))).data();
      if (!g) throw new Error("Grupo no encontrado");
      if (g.adminId !== adminId) throw new Error("Solo el administrador puede aceptar solicitudes");
      if (isDrawn(g)) throw new Error("Este grupo ya hizo el sorteo");
      if (g.isLocked) throw new Error("Este grupo está bloqueado");
      const pending = g.pendingRequests ?? [];
      const accepted = [];
      const skipped = [];
      for (const r of requests) {
        if (!pending.includes(r.uid) || g.members.includes(r.uid)) skipped.push(r.uid);
        else if (g.members.length + accepted.length >= MAX_GROUP_MEMBERS) skipped.push(r.uid);
        else accepted.push(r);
      }
      if (accepted.length === 0) return { accepted: [], skipped };
      const members = [...g.members, ...accepted.map((r) => r.uid)];
      const updates = {
        members,
        status: members.length >= 3 ? "READY" : "PENDING",
        pendingRequests: pending.filter((u) => !accepted.some((r) => r.uid === u)),
      };
      for (const r of accepted) updates[`memberNames.${r.uid}`] = r.name;
      tx.update(groupRef(fs, groupId), updates);
      for (const r of accepted) tx.delete(requestRef(fs, groupId, r.uid));
      return { accepted: accepted.map((r) => r.uid), skipped };
    });
  },
  async rejectJoinRequest(fs, groupId, requesterId, name, block) {
    const updates = { pendingRequests: arrayRemove(requesterId) };
    if (block) updates[`blocked.${requesterId}`] = name;
    const batch = writeBatch(fs);
    batch.update(requestRef(fs, groupId, requesterId), "status", "REJECTED");
    batch.update(groupRef(fs, groupId), updates);
    await batch.commit();
  },
  async unblockUser(fs, groupId, uid) {
    await updateDoc(groupRef(fs, groupId), `blocked.${uid}`, deleteField());
  },

  // ---- Miembros y administración ----
  async removeMemberFromGroup(fs, groupId, userId, requesterId) {
    await runTransaction(fs, async (tx) => {
      const g = (await tx.get(groupRef(fs, groupId))).data();
      if (!g) throw new Error("Grupo no encontrado");
      if (requesterId !== g.adminId && requesterId !== userId) throw new Error("Sin permiso");
      if (userId === g.adminId) throw new Error("El administrador primero debe pasar la administración");
      if (!g.members.includes(userId)) throw new Error("El usuario no está en el grupo");
      const drawn = isDrawn(g);
      if (drawn && !(requesterId === userId && isCompleted(g))) {
        throw new Error("No puedes salir después de que se ha realizado el sorteo");
      }
      const members = g.members.filter((m) => m !== userId);
      const updates = {
        members,
        status: drawn || members.length >= 3 ? g.status : "PENDING",
        [`memberNames.${userId}`]: deleteField(),
        [`wishlists.${userId}`]: deleteField(),
      };
      if (drawn) tx.delete(assignmentRef(fs, groupId, userId));
      if (requesterId !== userId) updates[`blocked.${userId}`] = (g.memberNames ?? {})[userId] ?? "";
      tx.update(groupRef(fs, groupId), updates);
    });
  },
  async transferAdmin(fs, groupId, adminId, newAdminId) {
    await runTransaction(fs, async (tx) => {
      const g = await getGroupAsAdmin(tx, fs, groupId, adminId);
      if (!adminCandidates(g).includes(newAdminId)) throw new Error("Esa persona ya no está en el grupo");
      // Antes del sorteo, "solo organizo" del admin anterior se apaga [S-10]
      if (g.organizerOnlyUid === adminId && !isDrawn(g)) {
        tx.update(groupRef(fs, groupId), { adminId: newAdminId, organizerOnlyUid: "" });
      } else {
        tx.update(groupRef(fs, groupId), "adminId", newAdminId);
      }
    });
  },

  // ---- Opciones del sorteo [S-09, S-10] ----
  async setOrganizerOnly(fs, groupId, adminId, enabled) {
    await updateDoc(groupRef(fs, groupId), "organizerOnlyUid", enabled ? adminId : "");
  },
  async setExclusion(fs, groupId, a, b, excluded) {
    const key = exclusionKey(a, b);
    await updateDoc(groupRef(fs, groupId), "exclusions", excluded ? arrayUnion(key) : arrayRemove(key));
  },
  async claimAdmin(fs, groupId, uid) {
    const g = (await getDoc(groupRef(fs, groupId))).data();
    const last = (await getDoc(userRef(fs, g.adminId))).data()?.lastActiveAt;
    const days = Math.max(0, Math.floor((Date.now() - (last ? last.toMillis() : LIFECYCLE_BASELINE_MILLIS)) / DAY));
    if (days < 30) throw new Error(`Todavía no se puede: lleva ${days} días`);
    await updateDoc(groupRef(fs, groupId), "adminId", uid);
  },
  async leaveAsAdmin(fs, groupId, adminId, newAdminId = null) {
    return runTransaction(fs, async (tx) => {
      const g = await getGroupAsAdmin(tx, fs, groupId, adminId);
      const drawn = isDrawn(g);
      const candidates = adminCandidates(g);
      const next = (newAdminId && candidates.includes(newAdminId)) ? newAdminId : candidates[0];
      if (next == null) {
        deleteGroupWithRelated(tx, fs, groupId, g);
        return "GROUP_DELETED";
      }
      if (drawn && !isCompleted(g)) {
        tx.update(groupRef(fs, groupId), "adminId", next);
        return "STAYED_IN_DRAW";
      }
      const remaining = g.members.filter((m) => m !== adminId);
      if (drawn) tx.delete(assignmentRef(fs, groupId, adminId));
      tx.update(groupRef(fs, groupId), {
        adminId: next,
        members: remaining,
        status: drawn || remaining.length >= 3 ? g.status : "PENDING",
        [`memberNames.${adminId}`]: deleteField(),
        [`wishlists.${adminId}`]: deleteField(),
      });
      return "LEFT";
    });
  },
  async toggleGroupLock(fs, groupId, adminId) {
    return runTransaction(fs, async (tx) => {
      const g = (await tx.get(groupRef(fs, groupId))).data();
      if (g.adminId !== adminId) throw new Error("Solo el administrador");
      const locked = !g.isLocked;
      const updates = { isLocked: locked };
      if (locked) {
        updates.pendingRequests = [];
        (g.pendingRequests ?? []).forEach((uid) => tx.delete(requestRef(fs, groupId, uid)));
      }
      tx.update(groupRef(fs, groupId), updates);
      return locked;
    });
  },
  async deleteGroup(fs, groupId, uid) {
    await runTransaction(fs, async (tx) => {
      deleteGroupWithRelated(tx, fs, groupId, await getGroupAsAdmin(tx, fs, groupId, uid));
    });
  },

  // ---- Sorteo ----
  /** performDraw: igual que la app, NO revisa que quien sortea sea el admin (lo hacen las reglas). */
  async performDraw(fs, groupId) {
    await runTransaction(fs, async (tx) => {
      const g = (await tx.get(groupRef(fs, groupId))).data();
      if (!g) throw new Error("Grupo no encontrado");
      if (g.status !== "READY") throw new Error("El grupo no está listo para el sorteo");
      const people = participants(g);
      if (people.length < 3) throw new Error("Se necesitan al menos 3 participantes");
      const pairs = assign(people, g.exclusions ?? []);
      if (!pairs) throw new Error("No se puede sortear con estas exclusiones");
      Object.entries(pairs).forEach(([giver, receiver]) => {
        tx.set(assignmentRef(fs, groupId, giver), { receiverId: receiver });
      });
      (g.pendingRequests ?? []).forEach((uid) => tx.delete(requestRef(fs, groupId, uid)));
      const now = Date.now();
      tx.update(groupRef(fs, groupId), {
        activeUntil: activeUntilFor({ ...g, status: "ASSIGNED", drawnAt: Timestamp.fromMillis(now) }, now), // [R-48]
        status: "ASSIGNED",
        lockedBeforeDraw: g.isLocked ?? false, // [R-12]
        isLocked: true,
        pendingRequests: [],
        viewedBy: [],
        drawnAt: serverTimestamp(),
        assignments: deleteField(),
      });
    });
  },
  /** getMyAssignment, esperando el lote de "ya lo vi" (la app no lo espera). */
  async getMyAssignment(fs, groupId, uid) {
    const g = (await getDoc(groupRef(fs, groupId))).data();
    if (g.status !== "ASSIGNED" && g.status !== "REVEALED") throw new Error("Aún no se han asignado");
    const snap = await getDoc(assignmentRef(fs, groupId, uid));
    const receiverId = snap.data()?.receiverId;
    if (!receiverId) return null;
    if (!(g.viewedBy ?? []).includes(uid)) {
      const batch = writeBatch(fs);
      if (!("viewedAt" in snap.data())) batch.update(assignmentRef(fs, groupId, uid), "viewedAt", serverTimestamp());
      batch.update(groupRef(fs, groupId), "viewedBy", arrayUnion(uid));
      await batch.commit();
    }
    return receiverId;
  },
  /** revealGroup: el admin revela quién le regaló a quién desde el día del evento. [V-02] */
  async revealGroup(fs, groupId, adminId) {
    const g = (await getDoc(groupRef(fs, groupId))).data();
    if (!g) throw new Error("Grupo no encontrado");
    if (g.adminId !== adminId) throw new Error("Solo el administrador puede revelar");
    if (g.status !== "ASSIGNED") throw new Error("No hay sorteo para revelar");
    if (!canReveal(g.eventDate, Date.now(), offsetOf(g))) throw new Error("Todavía no es el día del evento");
    await updateDoc(groupRef(fs, groupId), { status: "REVEALED" });
  },
  /** markCompleted: el admin lo completa desde el día del evento. [R-11] */
  async markCompleted(fs, groupId, adminId) {
    const g = (await getDoc(groupRef(fs, groupId))).data();
    if (!g) throw new Error("Grupo no encontrado");
    if (g.adminId !== adminId) throw new Error("Solo el administrador puede completarlo");
    if (g.status !== "ASSIGNED" && g.status !== "REVEALED") throw new Error("Solo un grupo sorteado");
    if (!canReveal(g.eventDate, Date.now(), offsetOf(g))) throw new Error("Todavía no es el día del evento");
    await updateDoc(groupRef(fs, groupId), {
      status: "COMPLETED",
      wasRevealed: g.status === "REVEALED",
      completedAt: serverTimestamp(),
      activeUntil: serverTimestamp(), // [R-48]
    });
  },
  /** archiveGroup: cualquier miembro lo pasa a Archivados si ya terminó o venció. [R-48] */
  async archiveGroup(fs, groupId) {
    await updateDoc(groupRef(fs, groupId), { activeUntil: serverTimestamp() });
  },
  /** Consultas de Mis grupos [R-48]. */
  async activeGroups(fs, uid, now = Date.now()) {
    const snap = await getDocs(query(collection(fs, "angelito_groups"),
      where("members", "array-contains", uid), where("activeUntil", ">", Timestamp.fromMillis(now)),
      orderBy("activeUntil"), limit(50)));
    return snap.docs.map((d) => d.id);
  },
  async archivedGroups(fs, uid, now = Date.now()) {
    const snap = await getDocs(query(collection(fs, "angelito_groups"),
      where("members", "array-contains", uid), where("activeUntil", "<=", Timestamp.fromMillis(now)),
      orderBy("activeUntil", "desc"), limit(10)));
    return snap.docs.map((d) => d.id);
  },
  /** repairMyAssignment: A le regalaba a X (eliminado); ahora le regala a quien le regalaba X. [R-21] */
  async repairMyAssignment(fs, groupId, uid) {
    const g = (await getDoc(groupRef(fs, groupId))).data();
    const anonymized = new Set(g.members.filter((m) => (g.memberNames ?? {})[m] === ""));
    if (g.status !== "ASSIGNED" || anonymized.size === 0) return "Unchanged";
    let receiver = (await getDoc(assignmentRef(fs, groupId, uid))).data()?.receiverId;
    let result = "Unchanged";
    for (let i = 0; i < 5 && anonymized.has(receiver); i++) {
      const next = (await getDoc(reassignRef(fs, groupId, receiver))).data()?.receiverId;
      if (!next || next === uid || (g.exclusions ?? []).includes(exclusionKey(uid, next))) return "Stuck";
      const batch = writeBatch(fs);
      batch.update(assignmentRef(fs, groupId, uid), { receiverId: next });
      batch.delete(reassignRef(fs, groupId, receiver));
      await batch.commit();
      receiver = next;
      result = "Changed";
    }
    return result;
  },
  /** getRevealedAssignments: la lista completa, solo con el grupo revelado. [V-02] */
  async getRevealedAssignments(fs, groupId) {
    const snap = await getDocs(collection(fs, "angelito_groups", groupId, "assignments"));
    return Object.fromEntries(snap.docs.map((d) => [d.id, d.data().receiverId]));
  },
  async dissolveDraw(fs, groupId, adminId, anonymized = []) {
    const g = (await getDoc(groupRef(fs, groupId))).data();
    if (g.adminId !== adminId) throw new Error("Solo el administrador puede disolver el sorteo");
    if (!isDrawn(g)) throw new Error("No hay sorteo para disolver");
    if (g.status === "REVEALED") throw new Error("Ya se reveló: no se puede disolver");
    if (hasEventPassed(g.eventDate, Date.now(), offsetOf(g))) throw new Error("No se puede disolver después de la fecha del evento");
    const toRemove = anonymized.filter((m) => g.members.includes(m) && m !== g.adminId);
    const remaining = g.members.filter((m) => !toRemove.includes(m));
    const restoredLock = g.lockedBeforeDraw ?? g.isLocked ?? false; // [R-12]
    const batch = writeBatch(fs);
    g.members.forEach((m) => batch.delete(assignmentRef(fs, groupId, m)));
    anonymizedOf(g).forEach((m) => batch.delete(reassignRef(fs, groupId, m))); // [R-21]
    const status = remaining.length >= 3 ? "READY" : "PENDING";
    const updates = {
      members: remaining,
      status,
      activeUntil: activeUntilFor({ ...g, status, drawnAt: null }), // [R-48]
      revealedAt: null,
      drawnAt: null,
      viewedBy: [],
      isLocked: restoredLock,
      lockedBeforeDraw: deleteField(),
      assignments: deleteField(),
    };
    toRemove.forEach((m) => { updates[`memberNames.${m}`] = deleteField(); });
    batch.update(groupRef(fs, groupId), updates);
    await batch.commit();
    return { removed: toRemove.length, stillLocked: restoredLock };
  },
};
