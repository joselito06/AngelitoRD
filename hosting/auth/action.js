// Acciones de los correos de Firebase Authentication [R-35].
// SDK web de Firebase desde gstatic (sin npm ni compilación). Sin App Check: si algún día se
// activa "Aplicar" para Authentication, esta página necesita su propio proveedor (reCAPTCHA).
import { initializeApp } from "https://www.gstatic.com/firebasejs/13.5.0/firebase-app.js";
import {
  initializeAuth, inMemoryPersistence,
  verifyPasswordResetCode, confirmPasswordReset,
  applyActionCode, checkActionCode, sendPasswordResetEmail,
} from "https://www.gstatic.com/firebasejs/13.5.0/firebase-auth.js";

const MIN_PASSWORD_LENGTH = 8; // igual que AuthViewModel.MIN_PASSWORD_LENGTH

// ---------------------------------------------------------------- Textos (5 idiomas, como la app)
const TEXTS = {
  es: {
    loading: "Un momento…",
    resetTitle: "Crea una contraseña nueva",
    resetAccount: "Para la cuenta {email}",
    passwordLabel: "Contraseña nueva",
    passwordHelp: "Mínimo 8 caracteres",
    passwordShort: "Debe tener al menos 8 caracteres",
    passwordWeak: "Esa contraseña es muy débil. Prueba con una más larga.",
    show: "Mostrar contraseña",
    hide: "Ocultar contraseña",
    save: "Guardar contraseña",
    saving: "Guardando…",
    resetDoneTitle: "¡Listo! Cambiaste tu contraseña",
    resetDoneText: "Ya puedes entrar a Angelito KLK con tu contraseña nueva.",
    verifyDoneTitle: "¡Correo verificado!",
    verifyDoneText: "Tu cuenta está lista. Vuelve a la app para seguir con tu Angelito.",
    changeDoneTitle: "Correo cambiado",
    changeDoneText: "Desde ahora entras a Angelito KLK con tu correo nuevo.",
    recoverDoneTitle: "Recuperaste tu correo",
    recoverDoneText: "Tu cuenta vuelve a usar {email}. Si tú no pediste el cambio, cambia también tu contraseña.",
    recoverReset: "Cambiar mi contraseña",
    recoverResetSent: "Te enviamos un correo a {email} para cambiar la contraseña.",
    openApp: "Abrir Angelito KLK",
    retry: "Intentar otra vez",
    expiredTitle: "Este enlace venció",
    expiredText: "Los enlaces sirven una sola vez y por poco tiempo. Pide uno nuevo desde la app.",
    invalidTitle: "Este enlace ya no sirve",
    invalidText: "Puede que ya lo hayas usado o que esté incompleto. Pide uno nuevo desde la app.",
    errorTitle: "Algo salió mal",
    errorText: "No pudimos completar la acción. Inténtalo otra vez o pide un enlace nuevo desde la app.",
    networkText: "No hay conexión. Revisa tu internet e inténtalo otra vez.",
    tooManyText: "Demasiados intentos. Espera un momento e inténtalo otra vez.",
    disabledText: "Esta cuenta está desactivada. Escríbenos a soporte@angelitoklk.com.",
    notFoundText: "Esta cuenta ya no existe.",
  },
  en: {
    loading: "One moment…",
    resetTitle: "Create a new password",
    resetAccount: "For the account {email}",
    passwordLabel: "New password",
    passwordHelp: "At least 8 characters",
    passwordShort: "It must have at least 8 characters",
    passwordWeak: "That password is too weak. Try a longer one.",
    show: "Show password",
    hide: "Hide password",
    save: "Save password",
    saving: "Saving…",
    resetDoneTitle: "Done! Your password was changed",
    resetDoneText: "You can now sign in to Angelito KLK with your new password.",
    verifyDoneTitle: "Email verified!",
    verifyDoneText: "Your account is ready. Go back to the app to continue with your Angelito.",
    changeDoneTitle: "Email changed",
    changeDoneText: "From now on you sign in to Angelito KLK with your new email.",
    recoverDoneTitle: "Your email was restored",
    recoverDoneText: "Your account uses {email} again. If you didn't ask for the change, change your password too.",
    recoverReset: "Change my password",
    recoverResetSent: "We sent an email to {email} to change your password.",
    openApp: "Open Angelito KLK",
    retry: "Try again",
    expiredTitle: "This link has expired",
    expiredText: "Links work only once and for a short time. Request a new one from the app.",
    invalidTitle: "This link no longer works",
    invalidText: "You may have already used it, or it's incomplete. Request a new one from the app.",
    errorTitle: "Something went wrong",
    errorText: "We couldn't complete the action. Try again or request a new link from the app.",
    networkText: "No connection. Check your internet and try again.",
    tooManyText: "Too many attempts. Wait a moment and try again.",
    disabledText: "This account is disabled. Write to us at soporte@angelitoklk.com.",
    notFoundText: "This account no longer exists.",
  },
  fr: {
    loading: "Un instant…",
    resetTitle: "Crée un nouveau mot de passe",
    resetAccount: "Pour le compte {email}",
    passwordLabel: "Nouveau mot de passe",
    passwordHelp: "8 caractères minimum",
    passwordShort: "Il doit contenir au moins 8 caractères",
    passwordWeak: "Ce mot de passe est trop faible. Essaie-en un plus long.",
    show: "Afficher le mot de passe",
    hide: "Masquer le mot de passe",
    save: "Enregistrer le mot de passe",
    saving: "Enregistrement…",
    resetDoneTitle: "C'est fait ! Ton mot de passe a été modifié",
    resetDoneText: "Tu peux maintenant te connecter à Angelito KLK avec ton nouveau mot de passe.",
    verifyDoneTitle: "Adresse e-mail vérifiée !",
    verifyDoneText: "Ton compte est prêt. Retourne dans l'app pour continuer ton Angelito.",
    changeDoneTitle: "Adresse e-mail modifiée",
    changeDoneText: "Désormais, tu te connectes à Angelito KLK avec ta nouvelle adresse.",
    recoverDoneTitle: "Ton adresse e-mail a été rétablie",
    recoverDoneText: "Ton compte utilise de nouveau {email}. Si tu n'as pas demandé ce changement, modifie aussi ton mot de passe.",
    recoverReset: "Modifier mon mot de passe",
    recoverResetSent: "Nous avons envoyé un e-mail à {email} pour modifier ton mot de passe.",
    openApp: "Ouvrir Angelito KLK",
    retry: "Réessayer",
    expiredTitle: "Ce lien a expiré",
    expiredText: "Les liens ne servent qu'une fois et pendant peu de temps. Demandes-en un nouveau depuis l'app.",
    invalidTitle: "Ce lien ne fonctionne plus",
    invalidText: "Tu l'as peut-être déjà utilisé, ou il est incomplet. Demandes-en un nouveau depuis l'app.",
    errorTitle: "Un problème est survenu",
    errorText: "Impossible de terminer l'action. Réessaie ou demande un nouveau lien depuis l'app.",
    networkText: "Pas de connexion. Vérifie ton internet et réessaie.",
    tooManyText: "Trop de tentatives. Attends un moment et réessaie.",
    disabledText: "Ce compte est désactivé. Écris-nous à soporte@angelitoklk.com.",
    notFoundText: "Ce compte n'existe plus.",
  },
  pt: {
    loading: "Só um momento…",
    resetTitle: "Crie uma nova senha",
    resetAccount: "Para a conta {email}",
    passwordLabel: "Nova senha",
    passwordHelp: "Mínimo de 8 caracteres",
    passwordShort: "Ela precisa ter pelo menos 8 caracteres",
    passwordWeak: "Essa senha é muito fraca. Tente uma mais longa.",
    show: "Mostrar senha",
    hide: "Ocultar senha",
    save: "Salvar senha",
    saving: "Salvando…",
    resetDoneTitle: "Pronto! Sua senha foi alterada",
    resetDoneText: "Agora você pode entrar no Angelito KLK com a nova senha.",
    verifyDoneTitle: "E-mail verificado!",
    verifyDoneText: "Sua conta está pronta. Volte ao app para continuar com o seu Angelito.",
    changeDoneTitle: "E-mail alterado",
    changeDoneText: "A partir de agora você entra no Angelito KLK com o novo e-mail.",
    recoverDoneTitle: "Seu e-mail foi recuperado",
    recoverDoneText: "Sua conta voltou a usar {email}. Se você não pediu a alteração, mude também a sua senha.",
    recoverReset: "Mudar minha senha",
    recoverResetSent: "Enviamos um e-mail para {email} para mudar a senha.",
    openApp: "Abrir o Angelito KLK",
    retry: "Tentar de novo",
    expiredTitle: "Este link expirou",
    expiredText: "Os links funcionam uma só vez e por pouco tempo. Peça um novo pelo app.",
    invalidTitle: "Este link não funciona mais",
    invalidText: "Talvez você já o tenha usado ou ele esteja incompleto. Peça um novo pelo app.",
    errorTitle: "Algo deu errado",
    errorText: "Não foi possível concluir a ação. Tente de novo ou peça um novo link pelo app.",
    networkText: "Sem conexão. Verifique sua internet e tente de novo.",
    tooManyText: "Muitas tentativas. Aguarde um momento e tente de novo.",
    disabledText: "Esta conta está desativada. Escreva para soporte@angelitoklk.com.",
    notFoundText: "Esta conta não existe mais.",
  },
  it: {
    loading: "Un attimo…",
    resetTitle: "Crea una nuova password",
    resetAccount: "Per l'account {email}",
    passwordLabel: "Nuova password",
    passwordHelp: "Almeno 8 caratteri",
    passwordShort: "Deve avere almeno 8 caratteri",
    passwordWeak: "Questa password è troppo debole. Provane una più lunga.",
    show: "Mostra password",
    hide: "Nascondi password",
    save: "Salva password",
    saving: "Salvataggio…",
    resetDoneTitle: "Fatto! Hai cambiato la password",
    resetDoneText: "Ora puoi accedere ad Angelito KLK con la nuova password.",
    verifyDoneTitle: "Email verificata!",
    verifyDoneText: "Il tuo account è pronto. Torna nell'app per continuare con il tuo Angelito.",
    changeDoneTitle: "Email cambiata",
    changeDoneText: "D'ora in poi accedi ad Angelito KLK con la nuova email.",
    recoverDoneTitle: "Hai recuperato la tua email",
    recoverDoneText: "Il tuo account usa di nuovo {email}. Se non hai chiesto tu la modifica, cambia anche la password.",
    recoverReset: "Cambia la mia password",
    recoverResetSent: "Ti abbiamo inviato un'email a {email} per cambiare la password.",
    openApp: "Apri Angelito KLK",
    retry: "Riprova",
    expiredTitle: "Questo link è scaduto",
    expiredText: "I link funzionano una sola volta e per poco tempo. Chiedine uno nuovo dall'app.",
    invalidTitle: "Questo link non funziona più",
    invalidText: "Forse l'hai già usato o è incompleto. Chiedine uno nuovo dall'app.",
    errorTitle: "Qualcosa è andato storto",
    errorText: "Non è stato possibile completare l'azione. Riprova o chiedi un nuovo link dall'app.",
    networkText: "Nessuna connessione. Controlla internet e riprova.",
    tooManyText: "Troppi tentativi. Aspetta un momento e riprova.",
    disabledText: "Questo account è disattivato. Scrivici a soporte@angelitoklk.com.",
    notFoundText: "Questo account non esiste più.",
  },
};

// Etiqueta que la app pasa a setLanguageCode (AppLanguage.tag) para cada idioma de la página
const AUTH_LANGUAGE = { es: "es", en: "en", fr: "fr", pt: "pt-BR", it: "it" };

const params = new URLSearchParams(location.search);
const mode = params.get("mode");
const oobCode = params.get("oobCode");
const linkApiKey = params.get("apiKey");

/** "pt-BR" → pt, "en_US" → en; sin lang o desconocido: el del navegador, y si no español. */
function pickLanguage() {
  for (const tag of [params.get("lang"), ...(navigator.languages || [])]) {
    const base = (tag || "").toLowerCase().split(/[-_]/)[0];
    if (TEXTS[base]) return base;
  }
  return "es";
}
const lang = pickLanguage();
const t = TEXTS[lang];
document.documentElement.lang = AUTH_LANGUAGE[lang];

// El código del enlace no se queda en la barra de direcciones ni en el historial
history.replaceState(null, "", location.pathname);

// ---------------------------------------------------------------- Enlace para abrir la app
// dev: dev.angelitoklk.com o angelitord-dev.web.app / .firebaseapp.com [R-38]
const isDev = location.hostname.startsWith("dev.") || location.hostname.startsWith("angelitord-dev");
const APP_PACKAGE = isDev ? "com.jbncode.angelitord.dev" : "com.jbncode.angelitord";
const PLAY_URL = "https://play.google.com/store/apps/details?id=com.jbncode.angelitord";

function openAppUrl() {
  if (!/android/i.test(navigator.userAgent)) return PLAY_URL;
  // Android: abre la app instalada; si no está, Google Play (en dev no hay ficha en Play)
  const fallback = isDev ? "" : `S.browser_fallback_url=${encodeURIComponent(PLAY_URL)};`;
  return `intent:#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;package=${APP_PACKAGE};${fallback}end`;
}

// ---------------------------------------------------------------- Utilidades de la vista
const $ = (id) => document.getElementById(id);

/** Texto con {email} en negrita, sin innerHTML (el correo viene de Firebase). */
function setTextWithEmail(element, template, email) {
  element.replaceChildren();
  const [before, after = ""] = template.split("{email}");
  element.append(before);
  if (template.includes("{email}")) {
    const strong = document.createElement("strong");
    strong.textContent = email;
    element.append(strong);
  }
  element.append(after);
}

function showState(id) {
  for (const state of ["loading", "reset-form", "result"]) $(state).hidden = state !== id;
}

/**
 * @param {{title: string, text: string, email?: string, error?: boolean, openApp?: boolean,
 *          retry?: () => void, secondary?: {label: string, run: (button: HTMLButtonElement) => void}}} r
 */
function showResult(r) {
  $("result-icon").classList.toggle("is-error", !!r.error);
  $("icon-ok").toggleAttribute("hidden", !!r.error);
  $("icon-error").toggleAttribute("hidden", !r.error);
  $("result-title").textContent = r.title;
  setTextWithEmail($("result-text"), r.text, r.email || "");
  $("result-note").hidden = true;

  const retry = $("retry");
  retry.hidden = !r.retry;
  retry.textContent = t.retry;
  retry.onclick = r.retry || null;

  const open = $("open-app");
  open.hidden = !r.openApp;
  open.textContent = t.openApp;
  open.href = openAppUrl();

  const secondary = $("secondary");
  secondary.hidden = !r.secondary;
  secondary.disabled = false;
  if (r.secondary) {
    secondary.textContent = r.secondary.label;
    secondary.onclick = () => r.secondary.run(secondary);
  }
  showState("result");
}

/** Error de Firebase → pantalla de error. retry solo para fallos pasajeros. */
function showError(error, retry) {
  const code = error?.code || "";
  console.warn("Acción de Auth:", code || error);
  if (code === "auth/expired-action-code") {
    return showResult({ error: true, title: t.expiredTitle, text: t.expiredText, openApp: true });
  }
  if (code === "auth/invalid-action-code" || code === "missing-params") {
    return showResult({ error: true, title: t.invalidTitle, text: t.invalidText, openApp: true });
  }
  const text = {
    "auth/network-request-failed": t.networkText,
    "auth/too-many-requests": t.tooManyText,
    "auth/user-disabled": t.disabledText,
    "auth/user-not-found": t.notFoundText,
  }[code] || t.errorText;
  const transient = code === "auth/network-request-failed" || code === "auth/too-many-requests" || !code;
  return showResult({ error: true, title: t.errorTitle, text, retry: transient ? retry : undefined, openApp: !transient });
}

// ---------------------------------------------------------------- Firebase
/**
 * Configuración web del proyecto: /__/firebase/init.json la sirve Firebase Hosting para el
 * proyecto donde está desplegada la página (dev o prod, sin escribirla aquí). Sin app web
 * registrada, la apiKey que trae el enlace del correo.
 */
async function loadConfig() {
  try {
    const response = await fetch("/__/firebase/init.json", { cache: "no-cache" });
    if (response.ok) {
      const config = await response.json();
      if (config.apiKey) return config;
    }
  } catch (_) { /* sin init.json: se usa el enlace */ }
  if (linkApiKey) return { apiKey: linkApiKey, authDomain: location.host };
  throw Object.assign(new Error("Sin configuración"), { code: "missing-params" });
}

let auth = null;
async function getAuthInstance() {
  if (auth) return auth;
  const app = initializeApp(await loadConfig());
  // En memoria y sin popupRedirectResolver: no guarda nada en el navegador ni carga iframes
  auth = initializeAuth(app, { persistence: inMemoryPersistence });
  auth.languageCode = AUTH_LANGUAGE[lang];
  return auth;
}

// ---------------------------------------------------------------- Acciones
async function handleResetPassword() {
  showState("loading");
  let email;
  try {
    email = await verifyPasswordResetCode(await getAuthInstance(), oobCode);
  } catch (error) {
    return showError(error, handleResetPassword);
  }

  $("reset-title").textContent = t.resetTitle;
  setTextWithEmail($("reset-account"), t.resetAccount, email);
  $("password-label").textContent = t.passwordLabel;
  $("save").textContent = t.save;
  setPasswordSupport(t.passwordHelp, false);
  setPasswordVisible(false);
  showState("reset-form");
  $("password").focus();

  const form = $("reset-form");
  form.onsubmit = async (event) => {
    event.preventDefault();
    const password = $("password").value;
    if (password.length < MIN_PASSWORD_LENGTH) {
      setPasswordSupport(t.passwordShort, true);
      $("password").focus();
      return;
    }
    const save = $("save");
    save.disabled = true;
    save.textContent = t.saving;
    try {
      await confirmPasswordReset(auth, oobCode, password);
      showResult({ title: t.resetDoneTitle, text: t.resetDoneText, openApp: true });
    } catch (error) {
      save.disabled = false;
      save.textContent = t.save;
      const code = error?.code || "";
      if (code === "auth/weak-password" || code === "auth/password-does-not-meet-requirements") {
        setPasswordSupport(t.passwordWeak, true);
      } else if (code === "auth/network-request-failed" || code === "auth/too-many-requests") {
        // Se queda en el formulario: la contraseña escrita no se pierde
        setPasswordSupport(code === "auth/too-many-requests" ? t.tooManyText : t.networkText, true);
      } else {
        showError(error);
      }
    }
  };
}

function setPasswordSupport(text, isError) {
  $("password-support").textContent = text;
  $("password-field").classList.toggle("has-error", isError);
  $("password").setAttribute("aria-invalid", String(isError));
}

function setPasswordVisible(visible) {
  $("password").type = visible ? "text" : "password";
  $("icon-show").toggleAttribute("hidden", visible);
  $("icon-hide").toggleAttribute("hidden", !visible);
  const toggle = $("toggle-password");
  toggle.setAttribute("aria-label", visible ? t.hide : t.show);
  toggle.setAttribute("aria-pressed", String(visible));
}

$("toggle-password").addEventListener("click", () => setPasswordVisible($("password").type === "password"));
$("password").addEventListener("input", () => {
  if ($("password-field").classList.contains("has-error")) setPasswordSupport(t.passwordHelp, false);
});

/** verifyEmail (cuenta nueva) y verifyAndChangeEmail (correo nuevo). */
async function handleVerifyEmail() {
  showState("loading");
  try {
    await applyActionCode(await getAuthInstance(), oobCode);
    const changed = mode === "verifyAndChangeEmail";
    showResult({
      title: changed ? t.changeDoneTitle : t.verifyDoneTitle,
      text: changed ? t.changeDoneText : t.verifyDoneText,
      openApp: true,
    });
  } catch (error) {
    showError(error, handleVerifyEmail);
  }
}

/** recoverEmail: deshacer un cambio de correo y ofrecer cambiar la contraseña. */
async function handleRecoverEmail() {
  showState("loading");
  try {
    const instance = await getAuthInstance();
    const info = await checkActionCode(instance, oobCode);
    const restoredEmail = info.data.email;
    await applyActionCode(instance, oobCode);
    showResult({
      title: t.recoverDoneTitle,
      text: t.recoverDoneText,
      email: restoredEmail,
      openApp: true,
      secondary: {
        label: t.recoverReset,
        run: async (button) => {
          button.disabled = true;
          try {
            await sendPasswordResetEmail(instance, restoredEmail);
            const note = $("result-note");
            setTextWithEmail(note, t.recoverResetSent, restoredEmail);
            note.hidden = false;
            button.hidden = true;
          } catch (error) {
            button.disabled = false;
            showError(error);
          }
        },
      },
    });
  } catch (error) {
    showError(error, handleRecoverEmail);
  }
}

// ---------------------------------------------------------------- Inicio
$("loading-text").textContent = t.loading;

const handlers = {
  resetPassword: handleResetPassword,
  verifyEmail: handleVerifyEmail,
  verifyAndChangeEmail: handleVerifyEmail,
  recoverEmail: handleRecoverEmail,
};

if (!oobCode || !handlers[mode]) {
  showError({ code: "missing-params" });
} else {
  handlers[mode]();
}
