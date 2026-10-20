import type { Config, Context } from "@netlify/functions"
import { getDatabase } from "@netlify/database"

/**
 * Contadores de la comunidad de Códice.
 *
 *   GET  /api/contadores            → { visitas, megusta, compartidos, descargas, instalaciones }
 *   POST /api/sumar                 ← { evento, ref? }   suma 1 (y al código de quien invitó, si viene)
 *   GET  /api/referido?codigo=ABC   → { descargas, instalaciones, creditos }
 *
 * No guarda IP, correo ni nada que identifique a una persona: solo números.
 */

const EVENTOS = new Set(["visitas", "megusta", "compartidos", "descargas", "instalaciones"])
/** Eventos que cuentan para el código de quien invitó. */
const DEL_REFERIDO = new Set(["visitas", "descargas", "instalaciones"])
const CODIGO = /^[A-Z0-9]{6,12}$/

const db = getDatabase()

function json(datos: unknown, status = 200): Response {
  return Response.json(datos, { status, headers: { "Cache-Control": "no-store" } })
}

async function totales() {
  const filas = await db.sql<{ evento: string; total: string }>`SELECT evento, total FROM contadores`
  const salida: Record<string, number> = {}
  for (const e of EVENTOS) salida[e] = 0
  for (const f of filas) salida[f.evento] = Number(f.total)
  return salida
}

async function sumar(req: Request): Promise<Response> {
  let cuerpo: { evento?: unknown; ref?: unknown }
  try {
    cuerpo = await req.json()
  } catch {
    return json({ error: "JSON inválido" }, 400)
  }
  const evento = String(cuerpo.evento ?? "")
  if (!EVENTOS.has(evento)) {
    return json({ error: "Evento desconocido" }, 400)
  }
  // Suma atómica: aunque lleguen mil a la vez, ninguna se pierde.
  await db.sql`
    INSERT INTO contadores (evento, total) VALUES (${evento}, 1)
    ON CONFLICT (evento) DO UPDATE SET total = contadores.total + 1`

  const ref = String(cuerpo.ref ?? "").toUpperCase()
  if (DEL_REFERIDO.has(evento) && CODIGO.test(ref)) {
    const columna = db.sql.identifier(evento)
    await db.sql`
      INSERT INTO referidos (codigo, ${columna}) VALUES (${ref}, 1)
      ON CONFLICT (codigo) DO UPDATE SET ${columna} = referidos.${columna} + 1`
  }
  return json(await totales())
}

async function referido(req: Request): Promise<Response> {
  const codigo = (new URL(req.url).searchParams.get("codigo") ?? "").toUpperCase()
  if (!CODIGO.test(codigo)) {
    return json({ error: "Código inválido" }, 400)
  }
  const [fila] = await db.sql<{ descargas: string; instalaciones: string }>`
    SELECT descargas, instalaciones FROM referidos WHERE codigo = ${codigo}`
  const descargas = Number(fila?.descargas ?? 0)
  const instalaciones = Number(fila?.instalaciones ?? 0)
  // Un crédito IA por cada persona que instaló Códice con este código.
  return json({ descargas, instalaciones, creditos: instalaciones })
}

export default async (req: Request, context: Context) => {
  const ruta = new URL(req.url).pathname
  try {
    if (ruta === "/api/contadores" && req.method === "GET") return json(await totales())
    if (ruta === "/api/sumar" && req.method === "POST") return await sumar(req)
    if (ruta === "/api/referido" && req.method === "GET") return await referido(req)
    return json({ error: "No encontrado" }, 404)
  } catch (error) {
    console.error("comunidad:", error)
    return json({ error: "No se pudo contar ahora" }, 500)
  }
}

export const config: Config = {
  path: ["/api/contadores", "/api/sumar", "/api/referido"],
  method: ["GET", "POST"],
  // Freno simple contra quien quiera inflar los números a mano.
  rateLimit: { windowLimit: 60, windowSize: 60, aggregateBy: ["ip", "domain"] },
}
