'use strict';
/* ==========================================================================
   App: arranque, rutas (#/inicio, #/unidades...), estructura de la página,
   panel del gato a la derecha y "latido" que hace bajar sus indicadores
   solo mientras estás activo en la página.
   ========================================================================== */
const App = {
  gatos: new Set(),
  temporizadorLatido: null,
  ultimaActividad: Date.now(),
  mensajeTemporal: null,
  finMensaje: 0,
  limpiezaVista: null,

  async iniciar() {
    ['mousemove', 'keydown', 'click', 'scroll', 'touchstart'].forEach((ev) => {
      document.addEventListener(ev, () => this.marcarActividad(), { passive: true, capture: true });
    });
    document.addEventListener('visibilitychange', () => { if (!document.hidden) this.marcarActividad(); });
    window.addEventListener('hashchange', () => this.ruta());
    try {
      const s = await api('GET', '/sesion');
      if (s.autenticado) this.entrar(s);
      else Vistas.acceso();
    } catch (e) {
      document.getElementById('app').innerHTML = `<div class="cargando">${esc(e.message)}</div>`;
    }
  },

  /** Cada respuesta del servidor puede traer: datos del usuario, del gato y eventos. */
  recibir(json) {
    if (!json || typeof json !== 'object') return;
    if (json.csrf) Estado.csrf = json.csrf;
    if (json.yo) {
      Estado.yo = json.yo;
      this.pintarCabecera();
    }
    if (json.gato) {
      const antes = Estado.gato;
      Estado.gato = json.gato;
      if (antes && antes.tipo.id !== json.gato.tipo.id) this.gatos.forEach((g) => g.setTipo(json.gato.tipo));
      this.pintarGato();
    }
    if (Array.isArray(json.eventos)) json.eventos.forEach((e) => this.evento(e));
  },

  entrar(s, nuevo) {
    Estado.autenticado = true;
    this.construir();
    this.recibir(s);
    this.iniciarLatido();
    if (!location.hash || location.hash === '#/' || location.hash === '#') location.hash = '#/inicio';
    else this.ruta();
    if (nuevo) Vistas.gatoNuevo(s.totalGatos);
    else setTimeout(() => this.reaccionar('SALUDO'), 400);
  },

  sesionTerminada() {
    clearInterval(this.temporizadorLatido);
    this.gatos.forEach((g) => g.destruir());
    this.gatos.clear();
    Estado.yo = null;
    Estado.gato = null;
    Vistas.acceso('Tu sesión terminó. Inicia sesión otra vez.');
  },

  async salir() {
    const si = await confirmar('Cerrar sesión', '¿Seguro que quieres salir? Tu gato y tu progreso quedan guardados.', 'Salir', 'Quedarme');
    if (!si) return;
    try { await api('POST', '/salir'); } catch (e) { /* aunque falle, salimos */ }
    Estado.autenticado = false;
    Estado.csrf = null;
    history.replaceState(null, '', '#/');
    this.sesionTerminada();
    Vistas.acceso();
  },

  // ------------------------------------------------------------ estructura
  construir() {
    const app = document.getElementById('app');
    app.innerHTML = `
      <div class="layout" id="layout">
        <header class="cabecera">
          <div class="izq">
            <button class="boton-menu" id="botonMenu" aria-label="Abrir menú">${Iconos.svg('menu', 24)}</button>
            <a class="logo" href="#/inicio"><img src="favicon.svg" alt=""><span>Aula<span class="resalta">Lógica</span></span></a>
            <span class="separador">|</span>
            <span class="titulo-pagina" id="tituloPagina">Java</span>
          </div>
          <div class="der">
            <div class="fila chips-cabecera" id="chipsCabecera"></div>
            <div class="avatar" id="avatar"></div>
            <span class="nombre-usuario" id="nombreUsuario"></span>
          </div>
        </header>
        <nav class="menu" id="menu">
          <div>
            <div class="etiqueta">MENÚ</div>
            <a class="item-menu" href="#/inicio" data-ruta="inicio">${Iconos.svg('inicio')}Inicio</a>
            <a class="item-menu" href="#/unidades" data-ruta="unidades">${Iconos.svg('camino')}Unidades</a>
            <a class="item-menu" href="#/gato" data-ruta="gato">${Iconos.svg('gato')}Mi gato</a>
            <a class="item-menu" href="#/perfil" data-ruta="perfil">${Iconos.svg('perfil')}Perfil</a>
          </div>
          <div>
            <button class="item-menu salir" id="botonSalir">${Iconos.svg('salir')}Cerrar sesión</button>
            <div class="lema">Aprende • Practica • Avanza</div>
          </div>
        </nav>
        <main class="principal" id="principal"></main>
        <aside class="dock" id="dock"></aside>
        <button class="gato-flotante" id="gatoFlotante" aria-label="Ver a mi gato">${Iconos.svg('gato', 28)}</button>
      </div>`;
    const layout = document.getElementById('layout');
    document.getElementById('botonMenu').onclick = () => layout.classList.toggle('menu-abierto');
    document.getElementById('gatoFlotante').onclick = () => layout.classList.toggle('gato-abierto');
    document.getElementById('botonSalir').onclick = () => this.salir();
    document.getElementById('menu').addEventListener('click', (e) => {
      if (e.target.closest('a')) layout.classList.remove('menu-abierto');
    });
    this.construirDock();
  },

  construirDock() {
    const dock = document.getElementById('dock');
    dock.innerHTML = `
      <div class="tarjeta">
        <div class="fila entre">
          <div class="fila" style="gap:6px"><b class="titulo-3" data-gato="nombre"></b>
            <button class="boton fantasma compacto" data-renombrar title="Cambiar nombre" aria-label="Cambiar nombre">${Iconos.svg('lapiz', 15)}</button></div>
          <span class="chip" data-gato="animo"></span>
        </div>
        <div class="burbuja" data-gato="mensaje"></div>
        <canvas class="gato" id="dockLienzo" title="Tócalo para acariciarlo"></canvas>
        ${Vistas.bloqueVida()}
        <div class="indicadores" data-gato="indicadores"></div>
        <div class="acciones-gato" id="dockAcciones"></div>
        <p class="texto-3 pequeno" style="margin:12px 0 0;text-align:center">Croquetas: <b style="color:var(--aviso)" data-gato="croquetas"></b> · gana más resolviendo ejercicios</p>
      </div>`;
    this.nuevoGato(document.getElementById('dockLienzo'), {});
    dock.querySelector('[data-renombrar]').onclick = () => this.renombrar();
    Vistas.botonesCuidado(document.getElementById('dockAcciones'));
  },

  /** Crea un gato animado en un lienzo y lo registra para que reaccione a los eventos. */
  nuevoGato(lienzo, opciones) {
    const g = new GatoAnimado(lienzo, Estado.gato ? Estado.gato.tipo : null, () => Estado.gato,
      Object.assign({ alClic: () => this.cuidar('acariciar') }, opciones));
    g.setDormido(!!this.dormido);
    this.gatos.add(g);
    return g;
  },

  /** Quita los gatos cuyos lienzos ya no están en la página. */
  limpiarGatos() {
    this.gatos.forEach((g) => {
      if (!g.lienzo.isConnected) {
        g.destruir();
        this.gatos.delete(g);
      }
    });
  },

  pintarCabecera() {
    const yo = Estado.yo;
    if (!yo || !document.getElementById('avatar')) return;
    document.getElementById('avatar').textContent = yo.iniciales;
    document.getElementById('nombreUsuario').textContent = yo.primerNombre;
    document.getElementById('chipsCabecera').innerHTML = `
      <span class="chip" title="Racha de respuestas correctas" style="color:#fb923c">${Iconos.svg('fuego', 15)}<span style="color:var(--texto)">${yo.racha}</span></span>
      <span class="chip" title="Puntos" style="color:var(--aviso)">${Iconos.svg('estrella', 15)}<span style="color:var(--texto)">${yo.puntos}</span></span>
      <span class="chip nivel" title="Nivel" style="color:var(--morado-claro)">${Iconos.svg('rayo', 15)}<span style="color:var(--texto)">Nv. ${yo.nivel} · ${esc(yo.nivelNombre)}</span></span>`;
  },

  /** Pinta los datos del gato en todos los lugares marcados con data-gato. */
  pintarGato() {
    const g = Estado.gato;
    if (!g) return;
    this.gatos.forEach((x) => { if (!x.tipo) x.setTipo(g.tipo); });
    const mensaje = this.mensajeGato();
    document.querySelectorAll('[data-gato]').forEach((el) => {
      switch (el.dataset.gato) {
        case 'nombre': el.textContent = g.nombre; break;
        case 'animo': el.innerHTML = Vistas.chipAnimo(g); break;
        case 'mensaje': el.textContent = mensaje; break;
        case 'vida': Vistas.colorBarra(el, g.vida); break;
        case 'vidaTxt': el.textContent = `${Math.round(g.vida)} %`; break;
        case 'indicadores': el.innerHTML = Vistas.indicadores(g); break;
        case 'croquetas': el.textContent = g.croquetas; break;
        case 'stats': el.innerHTML = Vistas.estadisticasGato(g); break;
        default:
      }
    });
  },

  mensajeGato() {
    if (this.mensajeTemporal && Date.now() < this.finMensaje) return this.mensajeTemporal;
    return Estado.gato ? Estado.gato.mensaje : '';
  },

  decirGato(texto, ms = 4500) {
    this.mensajeTemporal = texto;
    this.finMensaje = Date.now() + ms;
    this.pintarGato();
    setTimeout(() => { if (Date.now() >= this.finMensaje) this.pintarGato(); }, ms + 50);
  },

  reaccionar(r) {
    this.gatos.forEach((g) => g.reaccionar(r));
  },

  async cuidar(accion) {
    try {
      const r = await api('POST', `/gato/${accion}`);
      this.decirGato(r.mensaje);
      if (r.exito) {
        this.reaccionar({ acariciar: 'ACARICIAR', banar: 'BANO', alimentar: 'COMER', jugar: 'JUGAR' }[accion]);
      }
    } catch (e) {
      avisar('Ups', e.message, 'info', 'var(--error)');
    }
  },

  async renombrar() {
    const nombre = await pedirTexto('Nombre de tu gato', '¿Cómo quieres llamarlo? (máximo 16 letras)', Estado.gato.nombre, 16);
    if (!nombre) return;
    try {
      await api('POST', '/gato/nombre', { nombre });
      this.reaccionar('FELIZ');
      this.decirGato(`¡Me encanta llamarme ${nombre}!`);
    } catch (e) {
      avisar('No se pudo', e.message, 'info', 'var(--error)');
    }
  },

  // ------------------------------------------------------------ eventos
  evento(e) {
    switch (e.tipo) {
      case 'RESPUESTA_CORRECTA': this.reaccionar('FELIZ'); break;
      case 'RESPUESTA_INCORRECTA': this.reaccionar('ANIMO'); break;
      case 'LECCION_LEIDA': this.reaccionar('FELIZ'); break;
      case 'PRACTICA_COMPLETA': avisar('¡Práctica completa!', e.mensaje, 'check', 'var(--exito)'); break;
      case 'EXAMEN_APROBADO': this.reaccionar('CELEBRAR'); lanzarConfeti(); break;
      case 'EXAMEN_REPROBADO': this.reaccionar('ANIMO'); break;
      case 'UNIDAD_DESBLOQUEADA': avisar('¡Nueva unidad!', e.mensaje, 'camino', 'var(--morado-claro)'); break;
      case 'LOGRO': avisar(`Logro: ${e.titulo}`, e.descripcion || e.mensaje, 'trofeo', 'var(--aviso)'); break;
      case 'NIVEL': avisar('¡Subiste de nivel!', e.mensaje, 'rayo', 'var(--cian)'); lanzarConfeti(); break;
      default:
    }
  },

  // ------------------------------------------------------------ latido del gato
  marcarActividad() {
    const estabaDormido = this.dormido;
    this.ultimaActividad = Date.now();
    if (estabaDormido) {
      this.dormido = false;
      this.gatos.forEach((g) => g.setDormido(false));
      this.latido();
    }
  },

  /** Activo = la pestaña está a la vista y moviste el mouse o el teclado en los últimos 2 minutos. */
  estaActivo() {
    return !document.hidden && Date.now() - this.ultimaActividad < 120000;
  },

  iniciarLatido() {
    clearInterval(this.temporizadorLatido);
    this.dormido = false;
    this.latido();
    this.temporizadorLatido = setInterval(() => this.latido(), 15000);
  },

  async latido() {
    if (!Estado.autenticado) return;
    const activo = this.estaActivo();
    if (!activo && !this.dormido) {
      this.dormido = true;
      this.gatos.forEach((g) => g.setDormido(true));
    }
    try {
      await api('POST', '/gato/latido', { activo: String(activo) });
    } catch (e) { /* si el servidor se cerró, el próximo latido lo intentará de nuevo */ }
  },

  // ------------------------------------------------------------ rutas
  ruta() {
    if (!Estado.autenticado) return;
    const partes = location.hash.replace(/^#\/?/, '').split('/');
    const nombre = partes[0] || 'inicio';
    const n = parseInt(partes[1], 10);
    const m = parseInt(partes[2], 10);
    if (this.limpiezaVista) {
      this.limpiezaVista();
      this.limpiezaVista = null;
    }
    document.querySelectorAll('.item-menu[data-ruta]').forEach((a) => {
      const grupo = ['unidad', 'leccion', 'practica', 'examen', 'resultado'].includes(nombre) ? 'unidades' : nombre;
      a.classList.toggle('activo', a.dataset.ruta === grupo);
    });
    const layout = document.getElementById('layout');
    layout.classList.toggle('sin-gato', nombre === 'gato');
    layout.classList.remove('gato-abierto');
    const principal = document.getElementById('principal');
    principal.scrollTop = 0;
    const vistas = {
      inicio: () => Vistas.inicio(),
      unidades: () => Vistas.unidades(),
      unidad: () => Vistas.unidad(n),
      leccion: () => Vistas.leccion(n, m),
      practica: () => Vistas.practica(n),
      examen: () => Vistas.examen(n),
      resultado: () => Vistas.resultado(n),
      gato: () => Vistas.miGato(),
      perfil: () => Vistas.perfil(),
    };
    (vistas[nombre] || vistas.inicio)();
  },

  titulo(texto) {
    const t = document.getElementById('tituloPagina');
    if (t) t.textContent = texto;
    document.title = `${texto} · AulaLógica`;
  },

  /** Muestra una página nueva en el centro. */
  pagina(html) {
    const principal = document.getElementById('principal');
    principal.innerHTML = '';
    const p = crear(`<div class="pagina">${html}</div>`);
    principal.appendChild(p);
    this.limpiarGatos();
    this.pintarGato();
    return p;
  },

  /** Muestra un error en vez de la página (por ejemplo, unidad bloqueada). */
  paginaError(e) {
    if (e.estado === 401) return;
    const bloqueo = e.estado === 403;
    this.pagina(`<div class="tarjeta alerta" style="max-width:560px;margin:40px auto;text-align:center">
        <div style="color:var(--aviso)">${Iconos.svg(bloqueo ? 'candado' : 'info', 40)}</div>
        <h2 class="titulo-2" style="margin:10px 0 6px">${bloqueo ? 'Todavía no puedes entrar aquí' : 'Algo salió mal'}</h2>
        <p class="texto-2">${esc(e.message)}</p>
        <a class="boton" href="#/unidades">${Iconos.svg('camino', 18)} Ver unidades</a></div>`);
  },
};

document.addEventListener('DOMContentLoaded', () => App.iniciar());
