---
id: jira-autonomia
titulo: Autonomía en equipo y Jira sin dolor
para: Frontend, diseño y todo el equipo
nivel: Todos los niveles
minutos: 35
resumen: Gestiona tu propio trabajo sin que nadie tenga que perseguirte: tickets claros, un tablero que dice la verdad, Jira a tu favor y ayuda pedida a tiempo.
variable: proyecto = WEB | Clave de tu proyecto en Jira: las letras antes del número (WEB en WEB-123)
variable: ticket = WEB-123 | El ticket en el que estás trabajando ahora
---
## Autonomía no es trabajar solo
Ser autónomo no significa no hablar con nadie: significa que **nadie tiene que preguntarte cómo vas**. Tu trabajo se ve, se puede predecir y avisas antes de que algo se atrase.

Un dev o diseñador autónomo:

- Entiende **para qué** sirve la tarea, no solo qué hay que hacer.
- Divide el trabajo en pedazos chicos y los entrega seguido.
- Mantiene su tablero al día sin que se lo pidan.
- Pide ayuda temprano, con contexto, y propone opciones.
- Cierra el ciclo: avisa cuando termina, muestra el resultado y anota lo que aprendió.

> La confianza del equipo no viene de trabajar muchas horas: viene de **cumplir lo que dices** y de **avisar cuando no vas a poder**.

## Entiende tu tablero
Jira se organiza en dos estilos de tablero:

- **Scrum**: trabajo en *sprints* de 1 a 4 semanas. Al inicio se elige qué entra; al final hay demo y retrospectiva.
- **Kanban**: un flujo continuo, sin sprints. Lo importante es no tener demasiadas cosas a medias a la vez (el límite WIP).

Las columnas típicas son **Por hacer → En curso → En revisión → Hecho**. La regla de oro: **el tablero tiene que decir la verdad**. Si alguien lo mira sin hablar contigo, debería saber exactamente en qué estás.

> Si tienes más de dos tickets «En curso», probablemente estás saltando entre tareas. Termina uno antes de tomar otro.

## Los tipos de ticket
- **Épica**: un objetivo grande que dura semanas, como «Checkout nuevo».
- **Historia**: algo que le da valor a una persona usuaria, como «Pagar con tarjeta guardada».
- **Tarea**: trabajo técnico necesario, como «Actualizar React a la versión 19».
- **Error (Bug)**: algo que no funciona como debería.
- **Subtarea**: un pedazo de una historia o tarea, idealmente de menos de un día.

> Si una historia toma más de 2 o 3 días, divídela. Las piezas chicas se revisan rápido, se prueban mejor y muestran avance real.

## Escribe tickets que nadie tenga que preguntar
Un buen ticket se entiende sin una reunión. Copia esta plantilla en la descripción:

```plantilla
**Historia**
Como [tipo de usuario], quiero [hacer algo] para [lograr un beneficio].

**Criterios de aceptación**
- Dado [un contexto], cuando [hago algo], entonces [pasa esto].
- Dado que el pago falla, cuando reintento, entonces veo el error y mis datos siguen ahí.

**Diseño**
Figma: [enlace al frame exacto, no al archivo entero]

**Fuera de alcance**
- [Lo que NO se hará en este ticket]

**Notas técnicas**
- [API, componentes a reutilizar, riesgos]
```

> «Fuera de alcance» es la sección más subestimada: evita que una tarea de 2 días se convierta en una de 2 semanas.

## Antes de empezar: ¿está listo?
Antes de mover un ticket a «En curso», revisa que esté **listo** (en inglés, *Definition of Ready*):

- Entiendes el objetivo y lo podrías explicar en una frase.
- Los criterios de aceptación están escritos.
- El diseño está aprobado, o se acordó que no hace falta.
- Sabes de qué depende (una API o el ticket de otra persona).
- Es lo bastante chico: si no, divídelo en subtareas.

Si algo falta, pregunta **ahora** en un comentario, no a mitad de camino. Una duda resuelta antes de empezar ahorra horas.

## Tu panel personal con JQL
JQL es el lenguaje de búsqueda de Jira. Ve a **Filtros → Búsqueda avanzada**, pega la consulta y guárdala como filtro con **Guardar como**.

Tu trabajo pendiente, lo urgente primero:

```jql
assignee = currentUser() AND resolution = Unresolved ORDER BY priority DESC, updated DESC
```

Lo tuyo en el sprint actual:

```jql
project = {{proyecto}} AND sprint in openSprints() AND assignee = currentUser()
```

> En cada filtro guardado puedes **Suscribirte** y Jira te manda el resultado por correo cada mañana. Es tu lista de tareas automática.

## Consultas que te salvan
Lo que se movió en los últimos 7 días (ideal antes de una reunión):

```jql
project = {{proyecto}} AND updated >= -7d ORDER BY updated DESC
```

Lo que terminaste esta semana (para tu resumen o tu daily):

```jql
assignee = currentUser() AND status changed to Done during (startOfWeek(), now())
```

Tickets bloqueados o detenidos hace días:

```jql
project = {{proyecto}} AND resolution = Unresolved AND (Flagged is not EMPTY OR updated <= -5d) ORDER BY updated ASC
```

Lo que sigues como observador:

```jql
issue in watchedIssues() AND resolution = Unresolved
```

> Si una consulta da error, revisa que el nombre del estado («Done», «Hecho», «Finalizada») sea el que usa tu proyecto.

## Conecta tu código con el ticket
Si tu equipo enlazó GitHub, GitLab o Bitbucket con Jira, basta con poner la **clave del ticket** en la rama, los commits o el pull request: aparecen solos en el panel «Desarrollo» del ticket.

Crea la rama de tu ticket (en la carpeta del proyecto):

```comando
git switch -c feat/{{ticket}}-descripcion-corta
```

```verificar
git rev-parse --abbrev-ref HEAD | grep -q {{ticket}}
```

Con **Smart Commits** puedes además comentar o registrar tiempo desde el mismo commit:

```terminal
git commit -m "feat(pagos): agregar tarjeta guardada" -m "{{ticket}} #comment Listo para revisión #time 1h 30m"
```

> El botón **✦ Sugerir** del panel de GitHub de Códice detecta la clave en el nombre de tu rama y agrega `Refs: {{ticket}}` al commit.

> Los Smart Commits solo funcionan si el correo de tu git es el mismo de tu cuenta de Jira y el administrador los activó.

## Mueve tus tickets y explica el porqué
Cada vez que cambies un ticket de columna, deja un comentario corto. Tu yo del futuro y tu equipo te lo van a agradecer.

```plantilla
Avance: terminé el formulario y la validación; falta conectar con la API de pagos.
Siguiente: integración con /payments (estimo media jornada).
Riesgo: la API devuelve 500 con tarjetas de prueba; ya le escribí a @backend.
```

Si estás bloqueado, márcalo: **··· → Agregar marca (Flag)** y explica qué necesitas y de quién. Un ticket marcado se ve en rojo en el tablero.

> ⚠ Nunca dejes un ticket «En curso» si lo pausaste. Devuélvelo a «Por hacer» con un comentario: el tablero tiene que decir la verdad.

## La daily en 60 segundos
La daily no es un informe para tu jefe: es para **coordinarse**. Prepárala en 2 minutos con tu filtro de JQL:

```plantilla
Ayer: terminé {{ticket}} (formulario de pago), quedó en revisión.
Hoy: corrijo los comentarios de la revisión y empiezo con la tarjeta guardada.
Bloqueos: necesito el texto final del error de pago, ¿@diseño?
```

Si tu equipo trabaja asíncrono (un canal de Slack o Teams en vez de reunión), usa el mismo formato a la misma hora todos los días.

> El **Resumen semanal** de Códice (panel de GitHub → ✉) junta tus commits y tus horas: ideal para el viernes o para la retrospectiva.

## Pide ayuda a tiempo (la regla de los 30 minutos)
Si llevas 30 minutos atascado sin avanzar, pide ayuda. Antes, intenta lo básico: busca el error, revisa la documentación y prueba en un ejemplo mínimo.

Una buena pregunta trae todo lo necesario para responderla rápido:

```plantilla
Contexto: en {{ticket}}, al enviar el formulario de pago.
Qué intento: guardar la tarjeta del usuario.
Qué pasa: la API responde 422 "invalid_token" (te dejo la captura del Network).
Qué probé: regenerar el token y probar en Postman; ahí funciona.
Pregunta: ¿el frontend tiene que mandar otro header? ¿A quién le pregunto?
```

> Pedir ayuda temprano no es debilidad: es cuidar el plazo del equipo. Lo que se ve mal es avisar el último día.

## Pull requests que se revisan rápido
- **Chicos**: menos de 400 líneas. Si es más grande, divídelo.
- **Con contexto**: qué cambia, por qué, cómo probarlo, y capturas si hay cambios visuales.
- **Con el ticket**: la clave en el título, por ejemplo `{{ticket}}: tarjeta guardada en el checkout`.

```plantilla
## Qué cambia
Agrega la opción de pagar con tarjeta guardada.

## Cómo probarlo
1. Entra con usuario de prueba.
2. Ve al checkout y elige "Tarjeta guardada".

## Capturas
Antes / después.

## Ticket
{{ticket}}
```

> Revisa también los PR de otros. Es la forma más rápida de aprender el código y de que el equipo confíe en ti.

## Para diseñadores: el handoff sin fricción
- Enlaza el **frame exacto** de Figma en el ticket, con el modo Dev activado si tu equipo lo usa.
- Marca los estados: vacío, cargando, error, éxito, hover, foco y móvil.
- Crea una subtarea de **revisión de diseño (Design QA)** antes del «Hecho», para revisar lo implementado contra el diseño.
- Usa una columna o etiqueta «Listo para desarrollo» para que nadie empiece con un diseño a medio aprobar.

```jql
project = {{proyecto}} AND labels = diseno AND status = "En curso"
```

## Atajos y automatizaciones
Atajos de teclado en Jira (fuera de un campo de texto):

- `c`: crear un ticket.
- `/`: buscar.
- `?`: ver todos los atajos.

**Automatizaciones** (Configuración del proyecto → Automatización), útiles para empezar:

- Cuando se hace merge del pull request → mover el ticket a «Hecho».
- Cuando todas las subtareas están hechas → mover la historia a «En revisión».
- Si un ticket lleva 5 días sin moverse → avisar a la persona asignada.

> Cada automatización es una tarea repetitiva menos y un tablero que se mantiene honesto solo.

## Cierra el ciclo
Un ticket no está terminado cuando el código compila. Está **hecho** cuando cumple la *Definition of Done* de tu equipo, por ejemplo:

- Cumple los criterios de aceptación.
- Pasó la revisión de código (y de diseño, si aplica).
- Tiene pruebas y están en verde.
- Está desplegado donde se acordó (staging o producción).
- Se avisó a quien lo pidió.

En la **retrospectiva**, trae datos y no solo sensaciones: cuánto estimaste contra cuánto tomó (el módulo **Tiempo** de Códice lo mide solo), qué te bloqueó y una mejora concreta para el próximo sprint.

> Autonomía es eso: **ver tu propio trabajo como un sistema** y mejorarlo un poco cada semana.
