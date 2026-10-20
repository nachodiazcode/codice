import type { Config, Context } from "@netlify/edge-functions";

/**
 * Muro de acceso para la web de Códice mientras no se lance.
 *
 * Usuario y contraseña viven en variables de entorno de Netlify (MURO_USUARIO y MURO_CLAVE, con alcance
 * «Functions»), nunca en el código. Si faltan, el muro falla cerrado: nadie entra y se ve «Muy pronto».
 * Al entrar se guarda una cookie firmada (HMAC) que dura 30 días; la contraseña no viaja en la cookie.
 * Para salir: /salir. Para lanzar la web: borra esta función (o el muro) y vuelve a publicar.
 */

const COOKIE = "codice_muro";
const DIAS = 30;

async function firma(usuario: string, clave: string): Promise<string> {
  const llave = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(`${usuario}\u0000${clave}`),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const bytes = await crypto.subtle.sign("HMAC", llave, new TextEncoder().encode("codice-muro-v1"));
  return [...new Uint8Array(bytes)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

/** Compara sin filtrar por tiempo cuántos caracteres coinciden. */
function iguales(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diferencia = 0;
  for (let i = 0; i < a.length; i++) diferencia |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diferencia === 0;
}

/** Solo rutas del mismo sitio para volver después de entrar. */
function destinoSeguro(valor: string | null): string {
  return valor && valor.startsWith("/") && !valor.startsWith("//") ? valor : "/";
}

function escapar(t: string): string {
  return t.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}

function pagina(contenido: string, status: number): Response {
  const html = `<!doctype html>
<html lang="es"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex, nofollow">
<title>Códice · muy pronto</title>
<link rel="icon" type="image/png" href="/img/favicon.png">
<style>
@font-face{font-family:"Codice Mono";src:url(/fuentes/CodiceMono-Bold.ttf) format("truetype");font-weight:700}
@font-face{font-family:"Codice Script";src:url(/fuentes/CodiceScript-Regular.ttf) format("truetype")}
*{box-sizing:border-box}
body{margin:0;min-height:100vh;display:grid;place-items:center;padding:24px;color:#f6eee3;
font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Inter,Roboto,sans-serif;
background:radial-gradient(900px 500px at 50% 110%,rgba(255,120,160,.35),transparent 60%),
linear-gradient(180deg,#1c1438,#140d27 50%,#0c0816)}
.caja{width:min(400px,100%);padding:34px 32px;border-radius:26px;text-align:center;
background:rgba(28,22,42,.82);border:1px solid rgba(255,127,176,.28);
box-shadow:0 40px 90px -30px rgba(0,0,0,.8),0 0 70px -30px rgba(255,127,176,.5)}
img{width:96px;height:96px;filter:drop-shadow(0 18px 30px rgba(0,0,0,.6))}
.marca{font:700 34px "Codice Mono",ui-monospace,monospace;margin:6px 0 2px}.o{color:#ff7fb0}
.sub{font-family:"Codice Script","Codice Mono",monospace;color:#a79cc0;margin:0 0 22px}
input{width:100%;margin:6px 0;padding:13px 16px;border-radius:14px;border:1px solid rgba(255,255,255,.12);
background:rgba(0,0,0,.32);color:#f6eee3;font-size:16px}
input:focus{outline:2px solid #ff7fb0;outline-offset:1px}
button{width:100%;margin-top:12px;padding:14px;border:0;border-radius:999px;font-weight:700;font-size:16px;
color:#2a0f1f;cursor:pointer;background:linear-gradient(135deg,#ffc6dd,#ff7fb0 45%,#ff8a6b);
box-shadow:0 12px 30px -10px rgba(255,127,176,.7)}
.error{color:#ff8a6b;font-size:14px;margin:4px 0 0}.nota{color:#7d7398;font-size:13px;margin-top:18px}
</style></head><body><main class="caja">
<img src="/img/icono-512.png" alt="">
<p class="marca">c<span class="o">ó</span>dice</p>
${contenido}
</main></body></html>`;
  return new Response(html, {
    status,
    headers: {
      "content-type": "text/html; charset=utf-8",
      "cache-control": "no-store",
      "x-robots-tag": "noindex, nofollow",
    },
  });
}

function formulario(destino: string, error = ""): string {
  return `<p class="sub">muy pronto · acceso privado</p>
<form method="post" action="/entrar">
<input type="hidden" name="volver" value="${escapar(destino)}">
<input name="usuario" placeholder="Usuario" autocomplete="username" required autofocus>
<input name="clave" type="password" placeholder="Contraseña" autocomplete="current-password" required>
${error ? `<p class="error">${escapar(error)}</p>` : ""}
<button type="submit">Entrar</button>
</form>
<p class="nota">Estamos preparando el lanzamiento. ✦</p>`;
}

export default async (request: Request, context: Context) => {
  const url = new URL(request.url);
  const usuario = Netlify.env.get("MURO_USUARIO") ?? "";
  const clave = Netlify.env.get("MURO_CLAVE") ?? "";

  // Sin credenciales configuradas: cerrado para todos.
  if (!usuario || !clave) {
    return pagina(`<p class="sub">muy pronto</p><p class="nota">Estamos preparando algo bonito. ✦</p>`, 503);
  }
  const esperada = await firma(usuario, clave);

  if (url.pathname === "/salir") {
    context.cookies.delete({ name: COOKIE, path: "/" });
    return Response.redirect(new URL("/", url), 303);
  }

  if (url.pathname === "/entrar" && request.method === "POST") {
    const datos = await request.formData();
    const volver = destinoSeguro(String(datos.get("volver") ?? "/"));
    const recibida = await firma(String(datos.get("usuario") ?? ""), String(datos.get("clave") ?? ""));
    if (!iguales(recibida, esperada)) {
      // Un respiro antes de responder: frena a quien prueba contraseñas a ciegas.
      await new Promise((r) => setTimeout(r, 900));
      return pagina(formulario(volver, "Usuario o contraseña incorrectos."), 401);
    }
    context.cookies.set({
      name: COOKIE,
      value: esperada,
      path: "/",
      httpOnly: true,
      secure: true,
      sameSite: "Lax",
      maxAge: DIAS * 24 * 60 * 60,
    });
    return Response.redirect(new URL(volver, url), 303);
  }

  // Con la cookie correcta, la web sigue normal.
  const cookie = context.cookies.get(COOKIE) ?? "";
  if (iguales(cookie, esperada)) {
    return;
  }

  // Sin acceso: las páginas muestran el formulario; el resto (descargas, datos) responde 401.
  const quiereHtml = (request.headers.get("accept") ?? "").includes("text/html");
  if (request.method === "GET" && quiereHtml) {
    return pagina(formulario(url.pathname + url.search), 401);
  }
  return new Response("Acceso privado", { status: 401, headers: { "cache-control": "no-store" } });
};

export const config: Config = {
  path: "/*",
  // Lo mínimo para dibujar la página de ingreso queda abierto (tipografías e ícono).
  excludedPath: ["/fuentes/*", "/img/icono-512.png", "/img/favicon.png"],
  onError: "fail",
};
