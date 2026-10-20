// Códice · el cielo, las apariciones y el apoyo.
(function () {
  "use strict";

  var quieto = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  // ---------------------------------------------------------------- cielo con estrellas

  var lienzo = document.getElementById("cielo");
  var ctx = lienzo.getContext("2d");
  var estrellas = [];
  var fugaz = null;
  var escala = Math.min(window.devicePixelRatio || 1, 2);

  function preparar() {
    lienzo.width = innerWidth * escala;
    lienzo.height = innerHeight * escala;
    var cuantas = Math.round((innerWidth * innerHeight) / 7000);
    estrellas = [];
    for (var i = 0; i < cuantas; i++) {
      estrellas.push({
        x: Math.random() * innerWidth,
        y: Math.random() * innerHeight,
        r: 0.4 + Math.random() * 1.3,
        fase: Math.random() * Math.PI * 2,
        vel: 0.4 + Math.random() * 1.2
      });
    }
  }

  function dibujar(t) {
    ctx.setTransform(escala, 0, 0, escala, 0, 0);
    ctx.clearRect(0, 0, innerWidth, innerHeight);
    for (var i = 0; i < estrellas.length; i++) {
      var e = estrellas[i];
      var brillo = quieto ? 0.7 : 0.45 + 0.55 * (0.5 + 0.5 * Math.sin(t / 1000 * e.vel + e.fase));
      ctx.globalAlpha = brillo * 0.85;
      ctx.fillStyle = "#fff5eb";
      ctx.beginPath();
      ctx.arc(e.x, e.y, e.r, 0, Math.PI * 2);
      ctx.fill();
    }
    // De vez en cuando, una estrella fugaz.
    if (!quieto) {
      if (!fugaz && Math.random() < 0.002) {
        fugaz = { x: Math.random() * innerWidth * 0.7, y: Math.random() * innerHeight * 0.35, vida: 0 };
      }
      if (fugaz) {
        fugaz.vida += 1;
        var largo = 120;
        var px = fugaz.x + fugaz.vida * 9;
        var py = fugaz.y + fugaz.vida * 4;
        var grad = ctx.createLinearGradient(px, py, px - largo, py - largo * 0.45);
        grad.addColorStop(0, "rgba(255, 220, 235, 0.9)");
        grad.addColorStop(1, "rgba(255, 127, 176, 0)");
        ctx.globalAlpha = Math.max(0, 1 - fugaz.vida / 55);
        ctx.strokeStyle = grad;
        ctx.lineWidth = 2;
        ctx.lineCap = "round";
        ctx.beginPath();
        ctx.moveTo(px, py);
        ctx.lineTo(px - largo, py - largo * 0.45);
        ctx.stroke();
        if (fugaz.vida > 55) {
          fugaz = null;
        }
      }
    }
    ctx.globalAlpha = 1;
    if (!quieto) {
      requestAnimationFrame(dibujar);
    }
  }

  preparar();
  requestAnimationFrame(dibujar);
  var espera;
  addEventListener("resize", function () {
    clearTimeout(espera);
    espera = setTimeout(function () {
      preparar();
      if (quieto) {
        requestAnimationFrame(dibujar);
      }
    }, 150);
  });

  // ---------------------------------------------------------------- aparecer al hacer scroll

  var revelables = document.querySelectorAll(".seccion h2, .seccion .eyebrow, .tarjeta, .pasos, .descarga, .instalar, .carta, .apoyos, .reproductor");
  if ("IntersectionObserver" in window && !quieto) {
    var observador = new IntersectionObserver(function (entradas) {
      entradas.forEach(function (entrada) {
        if (entrada.isIntersecting) {
          entrada.target.classList.add("visto");
          observador.unobserve(entrada.target);
        }
      });
    }, { threshold: 0.15 });
    revelables.forEach(function (el, i) {
      el.classList.add("revelar");
      el.style.transitionDelay = (el.classList.contains("tarjeta") ? (i % 3) * 90 : 0) + "ms";
      observador.observe(el);
    });
  }

  // Luz que sigue al mouse en las tarjetas.
  document.querySelectorAll(".tarjeta").forEach(function (t) {
    t.addEventListener("pointermove", function (ev) {
      var r = t.getBoundingClientRect();
      t.style.setProperty("--x", ev.clientX - r.left + "px");
      t.style.setProperty("--y", ev.clientY - r.top + "px");
    });
  });

  // ---------------------------------------------------------------- avisos

  var aviso = document.getElementById("aviso");
  var reloj;
  function avisar(texto) {
    aviso.textContent = texto;
    aviso.classList.add("visible");
    clearTimeout(reloj);
    reloj = setTimeout(function () { aviso.classList.remove("visible"); }, 2800);
  }

  function copiar(texto, mensaje) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(texto).then(function () { avisar(mensaje); }, function () { avisar(texto); });
    } else {
      avisar(texto);
    }
  }

  // ---------------------------------------------------------------- comunidad

  function guardado(clave, valor) {
    try {
      if (valor === undefined) {
        return localStorage.getItem(clave);
      }
      localStorage.setItem(clave, valor);
    } catch (e) {
      // Sin almacenamiento (modo privado): todo funciona, solo que sin recordar.
    }
    return valor;
  }

  // Mi código para invitar: se crea una vez y queda en este navegador.
  var miCodigo = guardado("codice-codigo");
  if (!/^[A-Z0-9]{8}$/.test(miCodigo || "")) {
    var letras = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    miCodigo = "";
    var azar = new Uint32Array(8);
    crypto.getRandomValues(azar);
    for (var k = 0; k < 8; k++) {
      miCodigo += letras[azar[k] % letras.length];
    }
    guardado("codice-codigo", miCodigo);
  }
  var base = location.origin + location.pathname;
  var miEnlace = base + "?ref=" + miCodigo;

  // Si llegó con el enlace de alguien, se recuerda quién lo invitó (nunca a sí mismo).
  var refUrl = (new URLSearchParams(location.search).get("ref") || "").toUpperCase();
  if (/^[A-Z0-9]{6,12}$/.test(refUrl) && refUrl !== miCodigo) {
    guardado("codice-invitado", refUrl);
  }
  var invitadoPor = guardado("codice-invitado") || "";

  function sumar(evento, ref) {
    return fetch("/api/sumar", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ evento: evento, ref: ref || "" }),
      keepalive: true
    }).then(function (r) { return r.ok ? r.json() : null; }).catch(function () { return null; });
  }

  function animar(el, hasta) {
    var desde = Number(el.dataset.valor || 0);
    el.dataset.valor = hasta;
    if (quieto || desde === hasta) {
      el.textContent = hasta.toLocaleString("es-CL");
      return;
    }
    var inicio = performance.now();
    var dura = 1200;
    (function paso(ahora) {
      var t = Math.min(1, (ahora - inicio) / dura);
      var suave = 1 - Math.pow(1 - t, 3);
      el.textContent = Math.round(desde + (hasta - desde) * suave).toLocaleString("es-CL");
      if (t < 1) {
        requestAnimationFrame(paso);
      }
    })(inicio);
  }

  var pie = document.getElementById("pie-contadores");
  var pieVisto = false;
  var ultimos = null;

  function pintarPie() {
    if (!ultimos || !pieVisto) {
      return;
    }
    pie.querySelectorAll("[data-pie]").forEach(function (el) {
      animar(el, Number(ultimos[el.dataset.pie] || 0));
    });
  }

  function mostrarTotales(datos) {
    if (!datos) {
      return;
    }
    ultimos = datos;
    document.getElementById("comunidad").hidden = false;
    document.getElementById("nav-comunidad").hidden = false;
    pie.hidden = false;
    document.querySelectorAll("[data-contador]").forEach(function (el) {
      animar(el, Number(datos[el.dataset.contador] || 0));
    });
    pintarPie();
  }

  if ("IntersectionObserver" in window) {
    new IntersectionObserver(function (entradas) {
      if (entradas[0].isIntersecting && !pieVisto) {
        pieVisto = true;
        pie.classList.add("visto");
        pintarPie();
      }
    }, { threshold: 0.4 }).observe(pie);
  } else {
    pieVisto = true;
    pie.classList.add("visto");
  }

  document.getElementById("mi-enlace").value = miEnlace;
  document.getElementById("mi-codigo").textContent = miCodigo;
  document.getElementById("copiar-enlace").addEventListener("click", function () {
    copiar(miEnlace, "Tu enlace quedó copiado. ¡A compartir! ✦");
    sumar("compartidos");
  });

  function cargarReferido() {
    fetch("/api/referido?codigo=" + miCodigo).then(function (r) { return r.ok ? r.json() : null; }).then(function (d) {
      if (d) {
        document.getElementById("ref-descargas").textContent = d.descargas;
        document.getElementById("ref-instalaciones").textContent = d.instalaciones;
        document.getElementById("ref-creditos").textContent = d.creditos;
      }
    }).catch(function () {});
  }

  // Modo creador: entrando con ?yo=1 este navegador queda marcado y sus visitas no se cuentan (?yo=0 lo quita).
  var yo = new URLSearchParams(location.search).get("yo");
  if (yo === "1") {
    guardado("codice-creador", "1");
  } else if (yo === "0") {
    guardado("codice-creador", "0");
  }
  var soyCreador = guardado("codice-creador") === "1";
  document.getElementById("pie-creador").hidden = !soyCreador;

  // Una visita por navegador y por día; así recargar no infla el número.
  var hoy = new Date().toISOString().slice(0, 10);
  var visita = guardado("codice-visita") === hoy || soyCreador
    ? fetch("/api/contadores").then(function (r) { return r.ok ? r.json() : null; }).catch(function () { return null; })
    : sumar("visitas", invitadoPor).then(function (d) {
      if (d) {
        guardado("codice-visita", hoy);
      }
      return d;
    });
  visita.then(function (d) {
    mostrarTotales(d);
    if (d) {
      cargarReferido();
    }
  });

  // Me gusta: uno por navegador, desde la sección Comunidad o desde el pie.
  var meGusta = document.getElementById("me-gusta");
  var pieMeGusta = document.getElementById("pie-megusta");

  function marcarMeGusta() {
    meGusta.setAttribute("aria-pressed", "true");
    meGusta.querySelector("span").textContent = "¡Te gusta Códice! ♥";
    pieMeGusta.classList.add("dado");
    pieMeGusta.setAttribute("aria-pressed", "true");
  }

  if (guardado("codice-megusta") === "1") {
    marcarMeGusta();
  }

  function darMeGusta() {
    pieMeGusta.classList.remove("latido");
    void pieMeGusta.offsetWidth;
    pieMeGusta.classList.add("latido");
    if (guardado("codice-megusta") === "1") {
      avisar("Ya nos diste tu corazón. ¡Gracias! ♥");
      return;
    }
    marcarMeGusta();
    guardado("codice-megusta", "1");
    sumar("megusta").then(mostrarTotales);
  }

  meGusta.addEventListener("click", darMeGusta);
  pieMeGusta.addEventListener("click", darMeGusta);

  // Quien llega invitado ve el código que tiene que escribir al abrir Códice.
  if (invitadoPor) {
    document.getElementById("codigo-invitado").textContent = invitadoPor;
    var cartel = document.getElementById("invitado");
    if (guardado("codice-invitado-visto") !== invitadoPor) {
      cartel.hidden = false;
    }
    document.getElementById("cerrar-invitado").addEventListener("click", function () {
      cartel.hidden = true;
      guardado("codice-invitado-visto", invitadoPor);
    });
  }

  // ---------------------------------------------------------------- newsletter (Netlify Forms)

  var formNews = document.getElementById("form-news");
  var estadoNews = document.getElementById("news-estado");
  formNews.addEventListener("submit", function (ev) {
    ev.preventDefault();
    var boton = formNews.querySelector("button");
    boton.disabled = true;
    estadoNews.className = "news-estado";
    estadoNews.textContent = "Enviando…";
    var listo = function () {
      estadoNews.className = "news-estado bien";
      estadoNews.textContent = "¡Listo! Ya estás en la lista. Gracias por sumarte ♥";
      formNews.reset();
      boton.disabled = false;
    };
    // En la vista previa local no hay Netlify: se simula para poder probar el diseño.
    if (/^(localhost|127\.0\.0\.1)$/.test(location.hostname) && location.port !== "8888") {
      setTimeout(listo, 500);
      return;
    }
    fetch("/", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams(new FormData(formNews)).toString()
    }).then(function (r) {
      if (!r.ok) {
        throw new Error(r.status);
      }
      listo();
    }).catch(function () {
      estadoNews.className = "news-estado mal";
      estadoNews.textContent = "No pudimos anotarte ahora. Intenta de nuevo en un rato.";
      boton.disabled = false;
    });
  });

  // ---------------------------------------------------------------- apoyo

  var apoyo = window.APOYO || {};
  var paypal = String(apoyo.paypal || "").trim();
  var enlacePaypal = document.getElementById("apoyo-paypal");
  var hayPaypal = /^https:\/\/(www\.)?(paypal\.me|paypal\.com)\//i.test(paypal);
  if (hayPaypal) {
    enlacePaypal.href = paypal;
    enlacePaypal.hidden = false;
  }

  var t = apoyo.transferencia || {};
  var hayTransferencia = String(t.rut || "").trim() !== "";
  var botonTransferencia = document.getElementById("apoyo-transferencia");
  var caja = document.getElementById("datos-transferencia");
  if (hayTransferencia) {
    botonTransferencia.hidden = false;
    var lista = document.getElementById("datos-lista");
    var filas = [["Nombre", t.nombre], ["RUT", t.rut], ["Banco", t.banco], ["Cuenta", t.cuenta],
      ["Número", t.numero], ["Correo", t.correo]];
    var texto = [];
    filas.forEach(function (f) {
      var valor = String(f[1] || "").trim();
      if (!valor) {
        return;
      }
      var dt = document.createElement("dt");
      dt.textContent = f[0];
      var dd = document.createElement("dd");
      dd.textContent = valor;
      lista.appendChild(dt);
      lista.appendChild(dd);
      texto.push(f[0] + ": " + valor);
    });
    botonTransferencia.addEventListener("click", function () {
      caja.hidden = !caja.hidden;
    });
    document.getElementById("copiar-datos").addEventListener("click", function () {
      copiar(texto.join("\n"), "Datos copiados. ¡Gracias de corazón! ♥");
    });
  }
  if (hayPaypal || hayTransferencia) {
    document.getElementById("apoyo-pronto").hidden = true;
  }

  document.getElementById("apoyo-compartir").addEventListener("click", function () {
    var datos = { title: "Códice", text: "Un editor de código hecho en español, con mucho cariño.", url: miEnlace };
    if (navigator.share) {
      navigator.share(datos).then(function () { sumar("compartidos").then(mostrarTotales); }, function () {});
    } else {
      copiar(datos.url, "Enlace copiado. ¡Gracias por compartir! ♥");
      sumar("compartidos").then(mostrarTotales);
    }
  });

  // ---------------------------------------------------------------- descargas que aún no están

  ["descarga-mac", "descarga-jar"].forEach(function (id) {
    var enlace = document.getElementById(id);
    enlace.addEventListener("click", function (ev) {
      if (location.protocol === "file:") {
        return;
      }
      ev.preventDefault();
      fetch(enlace.href, { method: "HEAD" }).then(function (r) {
        if (r.ok) {
          sumar("descargas", invitadoPor).then(mostrarTotales);
          if (invitadoPor) {
            avisar("Al abrir Códice por primera vez, escribe el código " + invitadoPor + " ♥");
          }
          location.href = enlace.href;
        } else {
          avisar("La descarga estará disponible muy pronto. ✦");
        }
      }, function () {
        avisar("La descarga estará disponible muy pronto. ✦");
      });
    });
  });
})();
