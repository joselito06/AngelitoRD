// Corre los scripts de scripts/migrate-assignments SIN CAMBIOS contra el emulador.
// Ejecutar: npm test (o npm run test:scripts). No necesita clave de cuenta de servicio.

import { after, before, beforeEach, describe, test } from "node:test";
import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { mkdtempSync, readdirSync, readFileSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { createEnv, cycle, read, seed } from "./helpers.js";
import { doc, getDocs, collection, setDoc, Timestamp } from "firebase/firestore";

const SCRIPTS = fileURLToPath(new URL("../scripts/migrate-assignments/", import.meta.url));
const NODE_MODULES = fileURLToPath(new URL("./node_modules", import.meta.url));

let env, workDir;
before(async () => { env = await createEnv(); });
after(async () => { await env?.cleanup(); });
beforeEach(async () => {
  await env.clearFirestore();
  workDir = mkdtempSync(join(tmpdir(), "angelitord-migr-"));
});

const PROJECT = ["--project", "demo-angelitord"];

const BACKFILL = fileURLToPath(new URL("../scripts/backfill-active-until/", import.meta.url));

/** Ejecuta un script en una carpeta temporal (ahí deja la copia de seguridad). Devuelve stdout + stderr. */
function run(script, ...args) {
  const r = runRaw(script, ...args);
  if (r.status !== 0) throw new Error(`${script} terminó con código ${r.status}\n${r.out}`);
  return r.out;
}

/** Igual, pero sin fallar: { status, out }. */
function runRaw(script, ...args) {
  const path = script.includes("/") ? join(BACKFILL, script.split("/").pop()) : join(SCRIPTS, script);
  const r = spawnSync(process.execPath, [path, ...args], {
    cwd: workDir,
    encoding: "utf8",
    env: {
      ...process.env,
      NODE_PATH: NODE_MODULES, // firebase-admin de esta carpeta
      GCLOUD_PROJECT: "demo-angelitord",
      GOOGLE_CLOUD_PROJECT: "demo-angelitord",
      GOOGLE_APPLICATION_CREDENTIALS: "", // nunca una clave real
    },
  });
  return { status: r.status, out: r.stdout + r.stderr };
}

async function assignmentsOf(groupId) {
  let out = {};
  await seed(env, async (fs) => {
    const snap = await getDocs(collection(fs, "angelito_groups", groupId, "assignments"));
    out = Object.fromEntries(snap.docs.map((d) => [d.id, d.data().receiverId]));
  });
  return out;
}

async function seedLegacy() {
  await seed(env, async (fs) => {
    const base = { groupName: "Viejo", adminId: "a", isLocked: true, createdAt: 1 };
    await setDoc(doc(fs, "angelito_groups", "sorteado"),
      { ...base, members: ["a", "b", "c"], status: "ASSIGNED", assignments: cycle(["a", "b", "c"]) });
    await setDoc(doc(fs, "angelito_groups", "revelado"),
      { ...base, members: ["a", "b", "c", "d"], status: "REVEALED", assignments: cycle(["a", "b", "c", "d"]) });
    await setDoc(doc(fs, "angelito_groups", "invalido"), // alguien se regala a sí mismo
      { ...base, members: ["a", "b"], status: "ASSIGNED", assignments: { a: "a", b: "b" } });
    await setDoc(doc(fs, "angelito_groups", "vacio"),
      { ...base, members: ["a"], status: "READY", assignments: {} });
    await setDoc(doc(fs, "angelito_groups", "sin-sorteo-con-mapa"),
      { ...base, members: ["a", "b", "c"], status: "READY", assignments: { a: "b" } });
    await setDoc(doc(fs, "angelito_groups", "nuevo"),
      { ...base, members: ["a", "b", "c"], status: "READY" });

    await setDoc(doc(fs, "users", "a"), { userId: "a", name: "A", email: "a@x.com", fcmToken: "ta", phoneNumber: "" });
    await setDoc(doc(fs, "users", "b"), { userId: "b", name: "B", email: "b@x.com" });
    await setDoc(doc(fs, "users", "c"), { userId: "c", name: "C", fcmToken: "tc-viejo" });
    await setDoc(doc(fs, "users", "c", "private", "data"), { fcmToken: "tc-nuevo" });
    await setDoc(doc(fs, "users", "d"), { userId: "d", name: "D" });
  });
}

describe("migrate.js [S-03]", () => {
  test("dry-run no cambia nada", async () => {
    await seedLegacy();
    const out = run("migrate.js");
    console.log(out);
    assert.match(out, /MODO PRUEBA/);
    assert.match(out, /Grupos migrados: 3 · campo vacío quitado: 2 · ya estaban bien: 1/);
    assert.ok((await read(env, "angelito_groups/sorteado")).assignments);
    assert.deepEqual(await assignmentsOf("sorteado"), {});
    assert.deepEqual(readdirSync(workDir), []);
  });

  test("--apply mueve los sorteos, quita el campo y guarda copia; repetirlo no hace nada", async () => {
    await seedLegacy();
    const out = run("migrate.js", "--apply", ...PROJECT);
    console.log(out);
    assert.match(out, /invalido: el sorteo guardado no es válido/);
    assert.deepEqual(await assignmentsOf("sorteado"), cycle(["a", "b", "c"]));
    assert.deepEqual(await assignmentsOf("revelado"), cycle(["a", "b", "c", "d"]));
    for (const id of ["sorteado", "revelado", "invalido", "vacio", "sin-sorteo-con-mapa"]) {
      assert.equal("assignments" in (await read(env, `angelito_groups/${id}`)), false, id);
    }
    assert.deepEqual(await assignmentsOf("sin-sorteo-con-mapa"), {}); // sin sorteo: no se mueve

    const backups = readdirSync(workDir).filter((f) => f.startsWith("backup-assignments-"));
    assert.equal(backups.length, 1);
    const backup = JSON.parse(readFileSync(join(workDir, backups[0]), "utf8"));
    assert.deepEqual(Object.keys(backup).sort(), ["invalido", "revelado", "sin-sorteo-con-mapa", "sorteado", "vacio"]);

    const again = run("migrate.js", "--apply", ...PROJECT);
    assert.match(again, /Grupos migrados: 0 · campo vacío quitado: 0 · ya estaban bien: 6/);
    assert.equal(readdirSync(workDir).filter((f) => f.startsWith("backup-")).length, 1); // sin copia nueva

    // restore.js: prueba y luego aplicar
    const file = join(workDir, backups[0]);
    const dry = run("restore.js", file);
    assert.match(dry, /MODO PRUEBA/);
    assert.equal("assignments" in (await read(env, "angelito_groups/sorteado")), false);
    run("restore.js", file, "--apply", ...PROJECT);
    assert.deepEqual((await read(env, "angelito_groups/sorteado")).assignments, cycle(["a", "b", "c"]));
    assert.deepEqual(await assignmentsOf("sorteado"), cycle(["a", "b", "c"])); // no borra la subcolección
    rmSync(workDir, { recursive: true, force: true });
  });

  test("restore.js sin archivo da error de uso", () => {
    assert.throws(() => run("restore.js"), /Uso: node restore.js/);
  });
});

describe("migrate-private.js [SD-05]", () => {
  test("dry-run cuenta; --apply mueve sin pisar lo nuevo; repetirlo no hace nada", async () => {
    await seedLegacy();
    const dry = run("migrate-private.js");
    assert.match(dry, /Perfiles con datos privados: 3 de 4/);
    assert.equal((await read(env, "users/a")).email, "a@x.com");

    run("migrate-private.js", "--apply", ...PROJECT);
    for (const uid of ["a", "b", "c"]) {
      const u = await read(env, `users/${uid}`);
      for (const f of ["email", "fcmToken", "phoneNumber"]) assert.equal(f in u, false, `${uid}.${f}`);
    }
    assert.deepEqual(await read(env, "users/a/private/data"), { email: "a@x.com", fcmToken: "ta" });
    assert.deepEqual(await read(env, "users/b/private/data"), { email: "b@x.com" });
    assert.deepEqual(await read(env, "users/c/private/data"), { fcmToken: "tc-nuevo" }); // no lo pisa
    assert.equal(await read(env, "users/d/private/data"), undefined);

    assert.match(run("migrate-private.js", "--apply", ...PROJECT), /Perfiles con datos privados: 0 de 4/);
  });
});

describe("backfill-active-until [R-48]", () => {
  const DAY = 24 * 60 * 60 * 1000;
  const B = "backfill-active-until/backfill.js";

  async function seedGroups() {
    const now = Date.now();
    await seed(env, async (fs) => {
      const base = { groupName: "G", adminId: "a", members: ["a", "b"], createdAt: 1 };
      await setDoc(doc(fs, "angelito_groups", "con-fecha"), { ...base, status: "READY", eventDate: now + 10 * DAY });
      await setDoc(doc(fs, "angelito_groups", "vencido"), { ...base, status: "PENDING", eventDate: now - 30 * DAY });
      await setDoc(doc(fs, "angelito_groups", "sin-fecha"), { ...base, status: "PENDING" });
      await setDoc(doc(fs, "angelito_groups", "sorteado"),
        { ...base, status: "ASSIGNED", drawnAt: Timestamp.fromMillis(now - 70 * DAY) });
      await setDoc(doc(fs, "angelito_groups", "completado"),
        { ...base, status: "COMPLETED", completedAt: Timestamp.fromMillis(now - DAY), eventDate: now - 2 * DAY });
      await setDoc(doc(fs, "angelito_groups", "ya-tiene"),
        { ...base, status: "PENDING", activeUntil: Timestamp.fromMillis(now + DAY) });
    });
    return now;
  }

  test("en seco solo cuenta; --apply calcula cada caso; repetirlo no cambia nada", async () => {
    const now = await seedGroups();
    const dry = run(B);
    assert.match(dry, /MODO PRUEBA/);
    assert.match(dry, /Grupos sin activeUntil: 5 de 6 · quedan activos: 2 · archivados: 3 · ya lo tenían: 1/);
    assert.equal((await read(env, "angelito_groups/sin-fecha")).activeUntil, undefined);

    run(B, "--apply", ...PROJECT);
    const at = async (id) => (await read(env, `angelito_groups/${id}`)).activeUntil.toMillis();
    const conFecha = await read(env, "angelito_groups/con-fecha");
    assert.equal(await at("con-fecha"), conFecha.eventDate + 7 * DAY);
    assert.ok(Math.abs((await at("sin-fecha")) - now - 365 * DAY) < 60_000);
    assert.ok(Math.abs((await at("sorteado")) - (now - 10 * DAY)) < 60_000);
    assert.ok(Math.abs((await at("completado")) - (now - DAY)) < 1000);
    assert.ok(Math.abs((await at("ya-tiene")) - (now + DAY)) < 1000); // no se toca

    assert.match(run(B, "--apply", ...PROJECT), /Grupos sin activeUntil: 0 de 6/);
  });

  test("--apply sin --project no cambia nada", async () => {
    await seedGroups();
    const r = runRaw(B, "--apply");
    assert.equal(r.status, 2, r.out);
    assert.equal((await read(env, "angelito_groups/sin-fecha")).activeUntil, undefined);
  });
});

describe("Proyecto de los scripts", () => {
  test("siempre dicen a qué proyecto se conectan", async () => {
    for (const script of ["migrate.js", "migrate-private.js"]) {
      assert.match(run(script), /Proyecto: demo-angelitord .*emulador/);
    }
  });

  test("--apply sin --project no cambia nada", async () => {
    await seedLegacy();
    for (const script of ["migrate.js", "migrate-private.js"]) {
      const r = runRaw(script, "--apply");
      assert.equal(r.status, 2, r.out);
      assert.match(r.out, /agrega --project <id>/);
    }
    assert.ok((await read(env, "angelito_groups/sorteado")).assignments);
    assert.equal((await read(env, "users/a")).email, "a@x.com");
    assert.deepEqual(readdirSync(workDir), []); // ni copia de seguridad
  });

  test("--apply con otro proyecto no cambia nada", async () => {
    await seedLegacy();
    const r = runRaw("migrate.js", "--apply", "--project", "angelitord-prod");
    assert.equal(r.status, 2, r.out);
    assert.match(r.out, /Pediste --project angelitord-prod, pero la clave es de "demo-angelitord"/);
    assert.ok((await read(env, "angelito_groups/sorteado")).assignments);
  });
});
