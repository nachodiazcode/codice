// El video de Códice: un reproductor con escenas animadas (no es un MP4). Cada escena arma su estado desde
// cero, así se puede saltar a cualquier capítulo, pausar y volver a ver.
(function () {
  "use strict";

  var rep = document.getElementById("reproductor");
  if (!rep) {
    return;
  }
  var $ = function (id) { return document.getElementById(id); };
  var lienzo = $("lienzo");
  var codigo = $("demo-codigo");
  var subtitulo = $("demo-subtitulo");
  var tecla = $("demo-tecla");

  // ---------------------------------------------------------------- escala: 960 × 540 en cualquier ancho

  function escalar() {
    var s = $("pantalla").clientWidth / 960;
    lienzo.style.setProperty("--s", s);
  }
  escalar();
  addEventListener("resize", escalar);

  // ---------------------------------------------------------------- tiempo que se puede pausar y cortar

  var CORTE = {};
  var corrida = 0;
  var pausado = false;

  function esperar(ms) {
    var mia = corrida;
    return new Promise(function (resolver, rechazar) {
      var restante = ms;
      var antes = performance.now();
      (function tic(ahora) {
        if (mia !== corrida) {
          return rechazar(CORTE);
        }
        if (!pausado) {
          restante -= ahora - antes;
        }
        antes = ahora;
        if (restante <= 0) {
          resolver();
        } else {
          requestAnimationFrame(tic);
        }
      })(antes);
    });
  }

  // ---------------------------------------------------------------- utilidades de escena

  function escapar(t) {
    return t.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
  }

  function lineas(html) {
    codigo.innerHTML = html.map(function (l, i) {
      return '<span class="linea"><span class="n">' + (i + 1) + "</span>" + l + "</span>";
    }).join("");
  }

  function decir(html) {
    subtitulo.innerHTML = html;
    subtitulo.classList.add("visible");
  }

  async function mostrarTecla(texto, ms) {
    tecla.textContent = texto;
    tecla.classList.add("visible");
    await esperar(ms || 900);
    tecla.classList.remove("visible");
  }

  async function clic(el) {
    el.classList.add("clic");
    await esperar(220);
    el.classList.remove("clic");
  }

  async function escribir(el, texto, ms, formatear) {
    var actual = "";
    for (var i = 0; i < texto.length; i++) {
      actual += texto[i];
      el.innerHTML = (formatear ? formatear(actual) : escapar(actual)) + '<span class="demo-caret"></span>';
      await esperar(texto[i] === "\n" ? ms * 4 : ms);
    }
    el.innerHTML = formatear ? formatear(actual) : escapar(actual);
  }

  function limpiar() {
    ["demo-tiempo", "demo-guia", "demo-toast", "demo-final", "demo-consejo", "demo-musica", "demo-moneda",
      "demo-radar", "demo-arq", "demo-correo", "demo-unico"].forEach(function (id) {
      $(id).classList.remove("visible");
    });
    $("demo-git").classList.remove("abierto");
    subtitulo.classList.remove("visible");
    tecla.classList.remove("visible");
    $("demo-mensaje").textContent = "";
    $("demo-estado").textContent = "";
    $("demo-estado").className = "demo-estado";
    $("demo-pomodoro").textContent = "🍅 25:00";
    $("demo-pomodoro").classList.remove("activo");
    $("demo-hoy").textContent = "Hoy 3 h 12 min · $ 59.600";
    Array.prototype.forEach.call($("demo-unico-lista").children, function (li) { li.classList.remove("listo"); });
    ["demo-b-archivos", "demo-b-git", "demo-b-tiempo", "demo-b-guias"].forEach(function (id, i) {
      $(id).classList.toggle("activa", i === 0);
    });
  }

  function pestana(nombre, lenguaje) {
    $("demo-pestana").textContent = nombre;
    $("demo-pestana-2").textContent = nombre === "menu.html" ? "estilos.scss" : "menu.html";
    $("demo-lenguaje").textContent = lenguaje;
  }

  function actividad(id) {
    ["demo-b-archivos", "demo-b-git", "demo-b-tiempo", "demo-b-guias"].forEach(function (b) {
      $(b).classList.toggle("activa", b === id);
    });
  }

  // ---------------------------------------------------------------- las escenas

  var T = function (t) { return '<span class="tag">' + t + "</span>"; };
  var A = function (t) { return '<span class="attr">' + t + "</span>"; };
  var S = function (t) { return '<span class="str">' + t + "</span>"; };

  var escenas = [
    {
      nombre: "Emmet",
      dura: 7500,
      correr: async function () {
        pestana("menu.html", "HTML");
        lineas([T("&lt;nav&gt;"), "  ", T("&lt;/nav&gt;")]);
        decir("<b>Emmet completo:</b> escribe la abreviatura…");
        var linea = codigo.children[1];
        linea.innerHTML = '<span class="n">2</span>  <span id="demo-abrev"></span>';
        await esperar(600);
        await escribir($("demo-abrev"), "ul.menu>li*3>a{Ítem $}", 75);
        await esperar(350);
        await mostrarTecla("Tab");
        decir("…aprieta <b>Tab</b> y se arma solo.");
        var li = function (n) {
          return "    " + T("&lt;li&gt;") + T("&lt;a") + " " + A("href") + "=" + S('""') + T("&gt;") + "Ítem " + n + T("&lt;/a&gt;") + T("&lt;/li&gt;");
        };
        lineas([T("&lt;nav&gt;"), "  " + T("&lt;ul") + " " + A("class") + "=" + S('"menu"') + T("&gt;"), li(1), li(2), li(3),
          "  " + T("&lt;/ul&gt;"), T("&lt;/nav&gt;")]);
        for (var i = 1; i <= 5; i++) {
          codigo.children[i].classList.add("nuevo");
        }
        await esperar(3200);
      }
    },
    {
      nombre: "Multicursor",
      dura: 7000,
      correr: async function () {
        pestana("estilos.scss", "SCSS");
        var fila = function (sel, valor) {
          return '<span class="sel">' + sel + "</span> { color: " + valor + "; }";
        };
        var selectores = [".boton", ".enlace", ".titulo"];
        lineas(selectores.map(function (s) { return fila(s, '<span class="var">$rosa</span>'); }));
        decir("<b>Multicursor:</b> un cursor en cada línea…");
        await esperar(700);
        await mostrarTecla("⌥ clic", 800);
        lineas(selectores.map(function (s) { return fila(s, '<span class="var marca-sel">$rosa</span><span class="demo-caret"></span>'); }));
        await esperar(900);
        decir("…y editas las tres a la vez.");
        var nuevo = "$coral";
        for (var k = 1; k <= nuevo.length; k++) {
          var parte = nuevo.slice(0, k);
          lineas(selectores.map(function (s) { return fila(s, '<span class="var">' + parte + '</span><span class="demo-caret"></span>'); }));
          await esperar(140);
        }
        await esperar(500);
        lineas(selectores.map(function (s) { return fila(s, '<span class="var">$coral</span>'); }));
        for (var j = 0; j < 3; j++) {
          codigo.children[j].classList.add("nuevo");
        }
        await esperar(2600);
      }
    },
    {
      nombre: "Commit sugerido",
      dura: 10000,
      correr: async function () {
        pestana("menu.html", "HTML");
        lineas([T("&lt;nav&gt;"), "  " + T("&lt;ul") + " " + A("class") + "=" + S('"menu"') + T("&gt;"), "    …", "  " + T("&lt;/ul&gt;"), T("&lt;/nav&gt;")]);
        actividad("demo-b-git");
        $("demo-git").classList.add("abierto");
        decir("<b>GitHub como un scrum master:</b> toca <b>✦ Sugerir</b>…");
        await esperar(1300);
        await clic($("demo-sugerir"));
        await escribir($("demo-mensaje"),
          "feat(menu): agregar menú principal\n\n- Agrega menu.html (+7)\n- Cambia estilos.scss (+3 −3)\n\nRefs: WEB-123", 32);
        $("demo-consejo").classList.add("visible");
        decir("…mensaje en Conventional Commits, con la historia y un consejo.");
        await esperar(2600);
        await clic($("demo-commit"));
        $("demo-toast").textContent = "✓ Commit hecho con 2 archivos";
        $("demo-toast").classList.add("visible");
        await esperar(1800);
      }
    },
    {
      nombre: "Pomodoro con música",
      dura: 10000,
      correr: async function () {
        pestana("menu.html", "HTML");
        lineas([T("&lt;nav&gt;"), "  " + T("&lt;ul") + " " + A("class") + "=" + S('"menu"') + T("&gt;"), "    …", "  " + T("&lt;/ul&gt;"), T("&lt;/nav&gt;")]);
        actividad("demo-b-tiempo");
        decir("<b>Pomodoro:</b> empieza tu foco…");
        var pomo = $("demo-pomodoro");
        pomo.classList.add("activo");
        for (var seg = 25 * 60; seg >= 24 * 60 + 40; seg -= 1) {
          pomo.textContent = "🍅 " + Math.floor(seg / 60) + ":" + String(seg % 60).padStart(2, "0");
          await esperar(90);
        }
        $("demo-musica").classList.add("visible");
        decir("…y la <b>Sala de música</b> te acompaña. En el descanso, se pausa sola.");
        for (var s2 = 24 * 60 + 40; s2 >= 24 * 60 + 20; s2 -= 1) {
          pomo.textContent = "🍅 " + Math.floor(s2 / 60) + ":" + String(s2 % 60).padStart(2, "0");
          await esperar(160);
        }
      }
    },
    {
      nombre: "Tu hora, tu moneda",
      dura: 9000,
      correr: async function () {
        actividad("demo-b-tiempo");
        lineas([T("&lt;nav&gt;"), "  …", T("&lt;/nav&gt;")]);
        var tarjeta = $("demo-moneda");
        var botones = tarjeta.querySelectorAll("[data-m]");
        var cifras = { CLP: ["$ 18.640", "Boleta de honorarios: retención 15,25 % incluida"],
          USD: ["US$ 21", "Retención de impuestos: la de tu país"],
          EUR: ["19 €", "Retención de impuestos: IRPF u otra"] };
        var poner = function (m) {
          botones.forEach(function (b) { b.classList.toggle("activa", b.dataset.m === m); });
          $("demo-tarifa").textContent = cifras[m][0];
          $("demo-retencion").textContent = cifras[m][1];
        };
        poner("CLP");
        tarjeta.classList.add("visible");
        decir("<b>Tu tiempo vale:</b> mide tus horas y ve cuánto vale tu hora…");
        await esperar(2600);
        poner("USD");
        decir("…en <b>pesos chilenos, dólares o euros</b>, con la retención calculada.");
        await esperar(2000);
        poner("EUR");
        await esperar(2000);
        poner("CLP");
        await esperar(1400);
      }
    },
    {
      nombre: "Radar de calidad",
      dura: 9000,
      correr: async function () {
        actividad("demo-b-archivos");
        lineas([T("&lt;nav&gt;"), "  …", T("&lt;/nav&gt;")]);
        var p = $("demo-puntaje");
        p.textContent = "0";
        $("demo-radar").classList.add("visible");
        decir("<b>Radar de calidad:</b> revisa tu proyecto como un senior…");
        for (var n = 0; n <= 92; n += 4) {
          p.textContent = Math.min(92, n);
          await esperar(45);
        }
        await esperar(900);
        decir("…y atrapa una <b>clave secreta</b> antes de que la subas a GitHub.");
        await esperar(4000);
      }
    },
    {
      nombre: "Patrones de diseño",
      dura: 9000,
      correr: async function () {
        lineas([T("&lt;nav&gt;"), "  …", T("&lt;/nav&gt;")]);
        $("demo-arq").classList.add("visible");
        decir("<b>Arquitectura:</b> descubre qué patrones de diseño usa tu proyecto…");
        await esperar(3600);
        decir("…y qué anti-patrones conviene atender. Ideal para aprender SOLID con tu propio código.");
        await esperar(4200);
      }
    },
    {
      nombre: "Resumen semanal",
      dura: 9000,
      correr: async function () {
        actividad("demo-b-git");
        lineas([T("&lt;nav&gt;"), "  …", T("&lt;/nav&gt;")]);
        $("demo-correo").classList.add("visible");
        decir("<b>Resumen semanal:</b> tus horas, commits y entregas…");
        await esperar(3500);
        decir("…listo como borrador de correo para tu equipo o tu cliente.");
        await esperar(4500);
      }
    },
    {
      nombre: "Guías",
      dura: 7500,
      correr: async function () {
        actividad("demo-b-guias");
        lineas([T("&lt;nav&gt;"), "  …", T("&lt;/nav&gt;")]);
        $("demo-guia").classList.add("visible");
        decir("<b>Guías paso a paso:</b> Docker, AWS y Jira sin miedo.");
        await esperar(2200);
        await clic($("demo-comprobar"));
        var estado = $("demo-estado");
        estado.textContent = "Comprobando…";
        await esperar(1300);
        estado.textContent = "✓ ¡Bien! Este paso está listo.";
        estado.classList.add("bien");
        decir("Cada paso explica el porqué y <b>comprueba</b> que quedó bien.");
        await esperar(3000);
      }
    },
    {
      nombre: "Solo en Códice",
      dura: 12000,
      correr: async function () {
        $("demo-unico").classList.add("visible");
        decir("Todo esto viene incluido. <b>Sin extensiones.</b>");
        var items = $("demo-unico-lista").children;
        for (var i = 0; i < items.length; i++) {
          await esperar(700);
          items[i].classList.add("listo");
        }
        await esperar(4500);
      }
    },
    {
      nombre: "Descárgalo",
      dura: 6000,
      correr: async function () {
        $("demo-final").classList.add("visible");
        decir("Hecho en Chile, con amor. <b>Descárgalo.</b>");
        await esperar(4500);
      }
    }
  ];

  var total = escenas.reduce(function (s, e) { return s + e.dura; }, 0);
  var inicios = [];
  escenas.reduce(function (acc, e, i) { inicios[i] = acc; return acc + e.dura; }, 0);

  // ---------------------------------------------------------------- capítulos y barra

  var contCapitulos = $("demo-capitulos");
  var progreso = $("demo-progreso");
  escenas.forEach(function (e, i) {
    var b = document.createElement("button");
    b.type = "button";
    b.className = "capitulo";
    b.textContent = (i + 1) + ". " + e.nombre;
    b.addEventListener("click", function () { reproducir(i); });
    contCapitulos.appendChild(b);
    if (i > 0) {
      var m = document.createElement("i");
      m.className = "marca-capitulo";
      m.style.left = (inicios[i] / total * 100) + "%";
      progreso.appendChild(m);
    }
  });

  var actual = 0;
  var enEscena = 0;
  var ultimoCuadro = 0;

  function reloj(ms) {
    var s = Math.max(0, Math.round(ms / 1000));
    return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0");
  }

  function pintarProgreso() {
    var hecho = Math.min(total, inicios[actual] + Math.min(enEscena, escenas[actual].dura));
    $("demo-lleno").style.width = (hecho / total * 100) + "%";
    $("demo-reloj").textContent = reloj(hecho) + " / " + reloj(total);
    progreso.setAttribute("aria-valuenow", Math.round(hecho / total * 100));
    Array.prototype.forEach.call(contCapitulos.children, function (b, i) {
      b.classList.toggle("actual", i === actual);
    });
  }

  (function cuadro(t) {
    if (rep.dataset.estado === "reproduciendo" && !pausado) {
      enEscena += t - ultimoCuadro;
      pintarProgreso();
    }
    ultimoCuadro = t;
    requestAnimationFrame(cuadro);
  })(performance.now());

  var audio = $("demo-audio");
  var mudo = false;

  function musica(accion, segundo) {
    if (!audio) {
      return;
    }
    if (segundo !== undefined) {
      try {
        audio.currentTime = segundo;
      } catch (e) {
        // Aún sin cargar: empieza desde donde pueda.
      }
    }
    audio.volume = 0.55;
    if (accion === "tocar" && !mudo) {
      var promesa = audio.play();
      if (promesa) {
        promesa.catch(function () {});
      }
    } else if (accion === "pausar") {
      audio.pause();
    }
  }

  $("demo-sonido").addEventListener("click", function () {
    mudo = !mudo;
    rep.dataset.mudo = mudo ? "true" : "false";
    this.setAttribute("aria-pressed", mudo ? "true" : "false");
    this.setAttribute("aria-label", mudo ? "Activar la música" : "Silenciar la música");
    if (mudo) {
      musica("pausar");
    } else if (rep.dataset.estado === "reproduciendo") {
      musica("tocar", (inicios[actual] + enEscena) / 1000);
    }
  });

  async function reproducir(desde) {
    corrida++;
    pausado = false;
    rep.dataset.estado = "reproduciendo";
    musica("tocar", inicios[desde] / 1000);
    var mia = corrida;
    try {
      for (var i = desde; i < escenas.length; i++) {
        actual = i;
        enEscena = 0;
        limpiar();
        await escenas[i].correr();
        // Cada escena dura lo que dice el capítulo: así la barra calza con lo que se ve.
        await esperar(Math.max(0, escenas[i].dura - enEscena));
        if (mia !== corrida) {
          return;
        }
      }
      rep.dataset.estado = "terminado";
      musica("pausar");
      enEscena = escenas[actual].dura;
      pintarProgreso();
    } catch (e) {
      if (e !== CORTE) {
        throw e;
      }
    }
  }

  function alternar() {
    if (rep.dataset.estado === "reproduciendo") {
      pausado = true;
      rep.dataset.estado = "pausado";
      musica("pausar");
    } else if (rep.dataset.estado === "pausado") {
      pausado = false;
      rep.dataset.estado = "reproduciendo";
      musica("tocar");
    } else {
      reproducir(0);
    }
    $("demo-pausa").setAttribute("aria-label", rep.dataset.estado === "reproduciendo" ? "Pausar" : "Reproducir");
  }

  $("demo-play").addEventListener("click", function () { reproducir(0); });
  $("demo-pausa").addEventListener("click", alternar);
  $("pantalla").addEventListener("click", function (ev) {
    if (ev.target.closest("#demo-play")) {
      return;
    }
    alternar();
  });

  function saltarA(fraccion) {
    var ms = fraccion * total;
    for (var i = escenas.length - 1; i >= 0; i--) {
      if (ms >= inicios[i]) {
        reproducir(i);
        return;
      }
    }
  }

  progreso.addEventListener("click", function (ev) {
    var r = progreso.getBoundingClientRect();
    saltarA((ev.clientX - r.left) / r.width);
  });
  progreso.addEventListener("keydown", function (ev) {
    if (ev.key === "ArrowRight") {
      reproducir(Math.min(escenas.length - 1, actual + 1));
    } else if (ev.key === "ArrowLeft") {
      reproducir(Math.max(0, actual - 1));
    } else if (ev.key === " " || ev.key === "Enter") {
      ev.preventDefault();
      alternar();
    }
  });

  $("demo-completa").addEventListener("click", function () {
    if (document.fullscreenElement) {
      document.exitFullscreen();
    } else if (rep.requestFullscreen) {
      rep.requestFullscreen().then(escalar, function () {});
    }
  });
  document.addEventListener("fullscreenchange", function () { setTimeout(escalar, 50); });

  // Portada: la primera escena quieta detrás del play.
  pestana("menu.html", "HTML");
  lineas([T("&lt;nav&gt;"), "  " + T("&lt;ul") + " " + A("class") + "=" + S('"menu"') + T("&gt;"),
    "    " + T("&lt;li&gt;") + T("&lt;a") + " " + A("href") + "=" + S('""') + T("&gt;") + "Ítem 1" + T("&lt;/a&gt;") + T("&lt;/li&gt;"),
    "  " + T("&lt;/ul&gt;"), T("&lt;/nav&gt;")]);
  pintarProgreso();

  // Si el video sale de la pantalla, se pausa solo.
  if ("IntersectionObserver" in window) {
    new IntersectionObserver(function (entradas) {
      if (!entradas[0].isIntersecting && rep.dataset.estado === "reproduciendo") {
        alternar();
      }
    }, { threshold: 0.25 }).observe(rep);
  }
})();
