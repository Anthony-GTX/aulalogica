'use strict';
/* ==========================================================================
   Pantallas: acceso (login / registro), inicio, mapa de unidades, unidad,
   lección, práctica, examen, resultado, mi gato y perfil.
   ========================================================================== */
const Vistas = {
  // ================================================================ piezas
  chipAnimo(g) {
    const color = { RADIANTE: '#34d399', FELIZ: '#b9a4ff', NORMAL: '#9d98c4', TRISTE: '#fbbf24', MUY_TRISTE: '#f87171' }[g.animo] || '#9d98c4';
    return `<span style="color:${color};display:inline-flex">${Iconos.svg('corazon', 13)}</span>${esc(g.animoNombre)}`;
  },

  colorBarra(span, valor) {
    const v = Math.max(0, Math.min(100, valor));
    span.style.width = `${v}%`;
    span.style.background = v >= 60 ? 'linear-gradient(90deg,#10b981,#34d399)'
      : v >= 30 ? 'linear-gradient(90deg,#f59e0b,#fbbf24)' : 'linear-gradient(90deg,#dc2626,#f87171)';
  },

  bloqueVida() {
    return `<div class="columna" style="gap:4px">
        <div class="fila entre pequeno"><span class="fila" style="gap:6px;color:#ff6b9a">${Iconos.svg('corazon', 15)}<b style="color:var(--texto)">Vida</b></span><b data-gato="vidaTxt"></b></div>
        <div class="barra gruesa"><span data-gato="vida"></span></div></div>`;
  },

  indicadores(g) {
    const lista = [
      ['Comida', 'pescado', '#fbbf24', g.comida],
      ['Limpieza', 'burbujas', '#38bdf8', g.limpieza],
      ['Cariño', 'corazon', '#f472b6', g.carino],
      ['Felicidad', 'ovillo', '#b9a4ff', g.felicidad],
    ];
    return lista.map(([nombre, icono, color, valor]) => `
      <div class="indicador">
        <div class="fila"><span style="color:${color};display:inline-flex">${Iconos.svg(icono, 14)}</span>${nombre}<b>${Math.round(valor)}</b></div>
        <div class="barra delgada"><span style="width:${Math.max(0, Math.min(100, valor))}%;background:${color}"></span></div>
      </div>`).join('');
  },

  estadisticasGato(g) {
    return [['Caricias', g.caricias, 'huella'], ['Baños', g.banos, 'burbujas'], ['Comidas', g.comidas, 'pescado'], ['Juegos', g.juegos, 'ovillo']]
      .map(([n, v, i]) => `<div class="columna" style="align-items:center;gap:2px"><span style="color:var(--morado-claro)">${Iconos.svg(i, 20)}</span>
        <b class="titulo-3">${v}</b><span class="texto-3 pequeno">${n}</span></div>`).join('');
  },

  botonesCuidado(caja) {
    const acciones = [['acariciar', 'Acariciar', 'huella'], ['banar', 'Bañar', 'burbujas'], ['alimentar', 'Alimentar', 'pescado'], ['jugar', 'Jugar', 'ovillo']];
    caja.innerHTML = '';
    acciones.forEach(([accion, texto, icono]) => {
      const b = crear(`<button class="boton secundario compacto">${Iconos.svg(icono, 17)}${texto}</button>`);
      b.onclick = async () => {
        b.disabled = true;
        await App.cuidar(accion);
        setTimeout(() => { b.disabled = false; }, 700);
      };
      caja.appendChild(b);
    });
  },

  /** Muestra una respuesta: en letra de código si el ejercicio es de código. */
  respuesta(tipo, texto, color) {
    return tipo === 'CODIGO'
      ? `<code class="linea" style="color:${color}">${esc(texto)}</code>`
      : `<b style="color:${color}">${esc(texto)}</b>`;
  },

  dato(icono, color, valor, etiqueta) {
    return `<div class="tarjeta fila" style="padding:16px 18px">
        <div class="insignia" style="color:${color};background:color-mix(in srgb, ${color} 18%, transparent)">${Iconos.svg(icono, 22)}</div>
        <div class="columna" style="gap:0"><b class="titulo-2">${valor}</b><span class="texto-2 pequeno">${etiqueta}</span></div></div>`;
  },

  cargando() {
    App.pagina('<div class="texto-2" style="padding:40px;text-align:center">Cargando…</div>');
  },

  campo(id, etiqueta, tipo, placeholder, extra = '') {
    const ojo = tipo === 'password'
      ? `<button type="button" data-ojo="${id}" aria-label="Mostrar u ocultar">${Iconos.svg('ojo', 18)}</button>` : '';
    return `<div class="campo"><label for="${id}">${etiqueta}</label>
      <div class="entrada"><input id="${id}" name="${id}" type="${tipo}" placeholder="${placeholder}" ${extra}>${ojo}</div>
      <div class="msg" data-msg="${id}"></div></div>`;
  },

  activarOjos(caja) {
    caja.querySelectorAll('[data-ojo]').forEach((b) => {
      b.onclick = () => {
        const input = caja.querySelector(`#${b.dataset.ojo}`);
        const ver = input.type === 'password';
        input.type = ver ? 'text' : 'password';
        b.innerHTML = Iconos.svg(ver ? 'ojoTachado' : 'ojo', 18);
      };
    });
  },

  // ================================================================ acceso
  acceso(mensaje) {
    document.title = 'AulaLógica · Aprende Java';
    const app = document.getElementById('app');
    app.innerHTML = `
      <div class="acceso">
        <section class="marca">
          <div class="logo"><img src="favicon.svg" alt=""><span>Aula<span class="resalta">Lógica</span></span></div>
          <h1>Aprende Java<span>con tu propio gato</span></h1>
          <p class="texto-2" style="margin:8px 0 0">Aprende • Practica • Avanza</p>
          <canvas id="lienzoMarca"></canvas>
          <div class="pie-marca"><b id="nombreGatoMarca" class="titulo-3"></b>
            <p class="texto-2 pequeno" id="textoGatos" style="margin:4px 0 0"></p></div>
        </section>
        <section class="formulario-caja"><div class="formulario" id="formulario"></div></section>
      </div>`;
    this.carrusel();
    this.formLogin(mensaje);
  },

  async carrusel() {
    let datos;
    try { datos = await api('GET', '/gatos'); } catch (e) { return; }
    const lienzo = document.getElementById('lienzoMarca');
    if (!lienzo || !datos.gatos.length) return;
    let i = Math.floor(Math.random() * datos.gatos.length);
    const gato = new GatoAnimado(lienzo, datos.gatos[i], () => ({ vida: 90, comida: 90, limpieza: 90, carino: 90, felicidad: 90 }), { necesidades: false });
    const mostrar = () => {
      const t = datos.gatos[i];
      gato.setTipo(t);
      gato.reaccionar('SALUDO');
      document.getElementById('nombreGatoMarca').textContent = `${t.nombre} · ${t.patronNombre}`;
    };
    document.getElementById('textoGatos').textContent = `Hay ${datos.gatos.length} gatos distintos. Al registrarte te toca uno al azar.`;
    mostrar();
    const temporizador = setInterval(() => {
      if (!lienzo.isConnected) { clearInterval(temporizador); return; }
      i = (i + 1) % datos.gatos.length;
      mostrar();
    }, 3500);
  },

  formLogin(mensaje) {
    const f = document.getElementById('formulario');
    f.innerHTML = `
      <div class="antetitulo">Bienvenido</div>
      <h2 class="titulo">¡Hola de nuevo!</h2>
      <p class="subtitulo" style="margin-bottom:22px">Inicia sesión para seguir aprendiendo Java.</p>
      <form id="formLogin" novalidate>
        ${this.campo('identificador', 'Usuario o correo', 'text', 'tu_usuario', 'autocomplete="username" maxlength="80"')}
        ${this.campo('clave', 'Contraseña', 'password', '••••••••', 'autocomplete="current-password" maxlength="128"')}
        <div class="mensaje-error" id="errorLogin">${esc(mensaje || '')}</div>
        <button class="boton" style="width:100%" type="submit">Iniciar sesión ${Iconos.svg('derecha', 18)}</button>
      </form>
      <p class="texto-2" style="text-align:center;margin-top:20px">¿No tienes cuenta? <button class="enlace" id="irRegistro">Regístrate</button></p>`;
    this.activarOjos(f);
    f.querySelector('#identificador').focus();
    f.querySelector('#irRegistro').onclick = () => this.formRegistro();
    f.querySelector('#formLogin').onsubmit = async (e) => {
      e.preventDefault();
      const identificador = f.querySelector('#identificador').value.trim();
      const clave = f.querySelector('#clave').value;
      const error = f.querySelector('#errorLogin');
      if (!identificador || !clave) {
        error.textContent = 'Escribe tu usuario y tu contraseña.';
        return;
      }
      const boton = f.querySelector('button[type=submit]');
      boton.disabled = true;
      error.textContent = '';
      try {
        const s = await api('POST', '/login', { identificador, clave });
        App.entrar(s);
      } catch (err) {
        error.textContent = err.message;
        boton.disabled = false;
      }
    };
  },

  formRegistro() {
    const f = document.getElementById('formulario');
    f.innerHTML = `
      <div class="antetitulo">Crea tu cuenta</div>
      <h2 class="titulo">Empieza a aprender</h2>
      <p class="subtitulo" style="margin-bottom:18px">Al registrarte te toca un gato al azar. ¡Tendrás que cuidarlo!</p>
      <form id="formRegistro" novalidate>
        ${this.campo('nombre', 'Nombre completo', 'text', 'Ana Pérez', 'autocomplete="name" maxlength="40"')}
        ${this.campo('usuario', 'Usuario', 'text', 'ana_dev', 'autocomplete="username" maxlength="20"')}
        ${this.campo('correo', 'Correo', 'email', 'ana@correo.com', 'autocomplete="email" maxlength="80"')}
        ${this.campo('clave', 'Contraseña (mínimo 8, con letras y números)', 'password', '••••••••', 'autocomplete="new-password" maxlength="128"')}
        ${this.campo('confirmacion', 'Repite la contraseña', 'password', '••••••••', 'autocomplete="new-password" maxlength="128"')}
        <div class="mensaje-error" id="errorRegistro"></div>
        <button class="boton" style="width:100%" type="submit">Crear cuenta y conocer a mi gato ${Iconos.svg('gato', 18)}</button>
      </form>
      <p class="texto-2" style="text-align:center;margin-top:18px">¿Ya tienes cuenta? <button class="enlace" id="irLogin">Inicia sesión</button></p>`;
    this.activarOjos(f);
    f.querySelector('#nombre').focus();
    f.querySelector('#irLogin').onclick = () => this.formLogin();
    f.querySelector('#formRegistro').onsubmit = async (e) => {
      e.preventDefault();
      const datos = {};
      ['nombre', 'usuario', 'correo', 'clave', 'confirmacion'].forEach((k) => {
        datos[k] = f.querySelector(`#${k}`).value;
        f.querySelector(`[data-msg="${k}"]`).textContent = '';
        f.querySelector(`#${k}`).parentElement.classList.remove('error');
      });
      const boton = f.querySelector('button[type=submit]');
      const error = f.querySelector('#errorRegistro');
      error.textContent = '';
      boton.disabled = true;
      try {
        const s = await api('POST', '/registro', datos);
        App.entrar(s, true);
      } catch (err) {
        boton.disabled = false;
        const errores = (err.datos && err.datos.errores) || {};
        const claves = Object.keys(errores);
        claves.forEach((k) => {
          const msg = f.querySelector(`[data-msg="${k}"]`);
          if (msg) {
            msg.textContent = errores[k];
            f.querySelector(`#${k}`).parentElement.classList.add('error');
          }
        });
        error.textContent = claves.length ? 'Revisa los campos marcados en rojo.' : err.message;
        if (claves.length) f.querySelector(`#${claves[0]}`).focus();
      }
    };
  },

  /** Ventana que presenta al gato que le tocó al estudiante nuevo. */
  gatoNuevo(totalGatos) {
    const g = Estado.gato;
    const m = crear(`<div class="modal gato-nuevo">
        <div class="antetitulo">¡Te tocó un gato!</div>
        <canvas id="lienzoNuevo"></canvas>
        <h2 class="titulo-2">${esc(g.tipo.nombre)}</h2>
        <span class="chip" style="margin:8px 0">${Iconos.svg('chispa', 14)} ${esc(g.tipo.patronNombre)}</span>
        <p class="texto-2" style="margin:4px 0 14px">${esc(g.tipo.descripcion)}</p>
        <p class="pequeno texto-3">Hay ${totalGatos} gatos distintos y este es tuyo. Se pone feliz cuando estudias y respondes bien.</p>
        <div class="campo" style="text-align:left"><label for="nombreNuevo">¿Cómo se llamará?</label>
          <div class="entrada"><input id="nombreNuevo" maxlength="16" value="${esc(g.nombre)}"></div>
          <div class="msg" id="msgNuevo"></div></div>
        <button class="boton" style="width:100%;margin-top:6px" data-listo>¡Vamos a aprender! ${Iconos.svg('derecha', 18)}</button></div>`);
    const cerrar = abrirModal(m);
    const gato = App.nuevoGato(m.querySelector('#lienzoNuevo'), { alClic: () => gato.reaccionar('ACARICIAR') });
    setTimeout(() => { gato.reaccionar('CELEBRAR'); lanzarConfeti(); }, 300);
    const input = m.querySelector('#nombreNuevo');
    const listo = async () => {
      const nombre = input.value.trim().replace(/\s+/g, ' ');
      if (!nombre || nombre.length > 16) {
        m.querySelector('#msgNuevo').textContent = 'Escribe un nombre de 1 a 16 caracteres.';
        return;
      }
      if (nombre !== g.nombre) {
        try { await api('POST', '/gato/nombre', { nombre }); } catch (e) { avisar('No se pudo', e.message, 'info', 'var(--error)'); }
      }
      cerrar();
      App.limpiarGatos();
      App.reaccionar('SALUDO');
    };
    m.querySelector('[data-listo]').onclick = listo;
    input.addEventListener('keydown', (e) => { if (e.key === 'Enter') listo(); });
    input.focus();
    input.select();
  },

  // ================================================================ inicio
  async inicio() {
    App.titulo('Java');
    this.cargando();
    let d;
    try { d = await api('GET', '/inicio'); } catch (e) { App.paginaError(e); return; }
    const yo = Estado.yo;
    const continuar = d.todoAprobado
      ? `<div class="antetitulo">¡Felicidades!</div><h2 class="titulo-2" style="margin:4px 0 6px">Completaste todo el curso de Java</h2>
         <p class="texto-2">Puedes repasar cualquier unidad cuando quieras. Tu gato está orgulloso de ti.</p>
         <a class="boton" href="#/unidades">${Iconos.svg('camino', 18)} Ver unidades</a>`
      : `<div class="antetitulo">Continúa donde te quedaste</div>
         <h2 class="titulo-2" style="margin:4px 0 2px">Unidad ${d.actual.numero}: ${esc(d.actual.titulo)}</h2>
         <div class="fila" style="margin:14px 0 16px"><div class="barra crece"><span style="width:${d.actual.avance * 100}%"></span></div>
           <b class="pequeno">${porcentaje(d.actual.avance)}</b></div>
         <a class="boton" href="#/unidad/${d.actual.numero}">Continuar ${Iconos.svg('derecha', 18)}</a>`;
    const temario = d.temario.map((u) => {
      const icono = u.estado === 'APROBADA' ? Iconos.svg('check', 16) : u.estado === 'BLOQUEADA' ? Iconos.svg('candado', 15) : u.numero;
      const clase = u.estado === 'APROBADA' ? 'listo' : '';
      const estilo = u.estado === 'BLOQUEADA' ? 'style="background:var(--panel-3);color:var(--texto-3)"' : '';
      return `<button class="fila-leccion" data-unidad="${u.numero}" data-estado="${u.estado}">
          <span class="paso-numero ${clase}" ${estilo}>${icono}</span>
          <span class="crece ${u.estado === 'BLOQUEADA' ? 'texto-2' : ''}">Unidad ${u.numero} · ${esc(u.titulo)}</span>
          ${u.estado === 'ACTUAL' ? '<span class="chip" style="color:var(--morado-claro)">En curso</span>' : ''}
          ${Iconos.svg('derecha', 16)}</button>`;
    }).join('');
    const p = App.pagina(`
      <div class="antetitulo">Java desde cero</div>
      <h1 class="titulo">¡Hola, ${esc(yo.primerNombre)}!</h1>
      <p class="subtitulo">Estudia un poco cada día. <span data-gato="nombre"></span> te acompaña mientras aprendes.</p>
      <div class="espacio"></div>
      <div class="tarjeta destacada">${continuar}</div>
      <div class="rejilla" style="--min:170px;margin-top:14px">
        ${this.dato('birrete', '#b9a4ff', `${d.aprobadas} / ${d.totalUnidades}`, 'Unidades aprobadas')}
        ${this.dato('check', '#34d399', d.ejercicios, 'Ejercicios resueltos')}
        ${this.dato('estrella', '#fbbf24', d.puntos, 'Puntos')}
        ${this.dato('camino', '#4f7bff', porcentaje(d.avance), 'Avance del curso')}
      </div>
      <h2 class="titulo-3 seccion">Cómo avanzar</h2>
      <div class="rejilla" style="--min:200px">
        ${[['libro', 'Lee la materia', 'Cada unidad tiene lecciones cortas con ejemplos de código.'],
    ['lapiz', 'Practica', 'Opción múltiple, completar código y completar la frase.'],
    ['trofeo', 'Aprueba el examen', `Con ${70} % o más se desbloquea la siguiente unidad.`]]
    .map(([i, t, x], n) => `<div class="tarjeta"><div class="fila"><span class="paso-numero">${n + 1}</span><b>${t}</b>
          <span style="margin-left:auto;color:var(--morado-claro)">${Iconos.svg(i, 20)}</span></div><p class="texto-2 pequeno" style="margin:10px 0 0">${x}</p></div>`).join('')}
      </div>
      <h2 class="titulo-3 seccion">Temario de Java</h2>
      <div class="tarjeta" style="padding:10px">${temario}</div>`);
    p.querySelectorAll('[data-unidad]').forEach((b) => {
      b.onclick = () => {
        if (b.dataset.estado === 'BLOQUEADA') {
          avisar('Unidad bloqueada', `Aprueba el examen de la Unidad ${b.dataset.unidad - 1} para entrar.`, 'candado', 'var(--aviso)');
        } else {
          location.hash = `#/unidad/${b.dataset.unidad}`;
        }
      };
    });
  },

  // ================================================================ mapa de unidades
  async unidades() {
    App.titulo('Unidades');
    this.cargando();
    let d;
    try { d = await api('GET', '/unidades'); } catch (e) { App.paginaError(e); return; }
    const ESPACIO = 150;
    const X = [50, 68, 50, 32];
    const LADO = ['der', 'izq', 'izq', 'der'];
    const alto = 90 + (d.unidades.length - 1) * ESPACIO + 100;
    const y = (i) => 70 + i * ESPACIO;
    let lineas = '';
    for (let i = 0; i < d.unidades.length - 1; i++) {
      const x1 = X[i % 4];
      const x2 = X[(i + 1) % 4];
      const y1 = y(i);
      const y2 = y(i + 1);
      const hecha = d.unidades[i].estado === 'APROBADA';
      const bloqueada = d.unidades[i + 1].estado === 'BLOQUEADA';
      lineas += `<path d="M${x1} ${y1} C${x1} ${(y1 + y2) / 2}, ${x2} ${(y1 + y2) / 2}, ${x2} ${y2}" fill="none"
        stroke="${hecha ? '#34d399' : '#2d2755'}" stroke-width="7" stroke-linecap="round" ${bloqueada ? 'stroke-dasharray="2 14"' : ''}
        vector-effect="non-scaling-stroke"/>`;
    }
    let nodos = '';
    let gatoEn = -1;
    d.unidades.forEach((u, i) => {
      const x = X[i % 4];
      const estado = u.estado.toLowerCase();
      const r = 45;
      const c = 2 * Math.PI * r;
      const anillo = (u.estado === 'ACTUAL' || u.estado === 'DISPONIBLE') && u.avance > 0
        ? `<svg class="anillo" viewBox="0 0 100 100"><circle cx="50" cy="50" r="${r}" fill="none" stroke="#2d2755" stroke-width="6"/>
           <circle cx="50" cy="50" r="${r}" fill="none" stroke="#34d399" stroke-width="6" stroke-linecap="round"
           stroke-dasharray="${c * u.avance} ${c}"/></svg>` : '';
      const contenido = u.estado === 'APROBADA' ? Iconos.svg('check', 30) : u.estado === 'BLOQUEADA' ? Iconos.svg('candado', 26) : u.numero;
      nodos += `<button class="nodo ${estado}" style="left:${x}%;top:${y(i)}px" data-unidad="${u.numero}" data-estado="${u.estado}"
        aria-label="Unidad ${u.numero}: ${esc(u.titulo)}">${anillo}${contenido}</button>`;
      const lado = LADO[i % 4] === 'der' ? `left:calc(${x}% + 60px)` : `right:calc(${100 - x}% + 60px)`;
      const detalle = {
        APROBADA: `Aprobada · mejor nota ${u.mejorNota} %`,
        ACTUAL: `En curso · ${porcentaje(u.avance)}`,
        DISPONIBLE: `Disponible · ${porcentaje(u.avance)}`,
        BLOQUEADA: 'Bloqueada',
      }[u.estado];
      nodos += `<div class="etiqueta-unidad ${estado}" style="${lado};top:${y(i)}px;max-width:min(280px, 40%)" data-unidad="${u.numero}" data-estado="${u.estado}">
          <div class="antetitulo ${estado}">Unidad ${u.numero}</div><h3>${esc(u.titulo)}</h3><div class="estado">${detalle}</div></div>`;
      if (u.estado === 'ACTUAL') gatoEn = i;
    });
    if (gatoEn >= 0) {
      const x = X[gatoEn % 4];
      const lado = LADO[gatoEn % 4] === 'der' ? `right:calc(${100 - x}% + 44px)` : `left:calc(${x}% + 44px)`;
      nodos += `<canvas id="gatoMapa" style="position:absolute;${lado};top:${y(gatoEn) - 52}px;width:96px;height:96px"></canvas>`;
    }
    const p = App.pagina(`
      <div class="fila entre envolver">
        <div><div class="antetitulo">Tu camino en Java</div><h1 class="titulo">Unidades</h1>
          <p class="subtitulo">Aprueba el examen final de cada unidad para desbloquear la siguiente.</p></div>
        <span class="chip" style="color:var(--exito)">${Iconos.svg('trofeo', 15)}<span style="color:var(--texto)">${d.aprobadas} de ${d.unidades.length} aprobadas</span></span>
      </div>
      <div class="camino" style="height:${alto}px">
        <svg class="lineas" viewBox="0 0 100 ${alto}" preserveAspectRatio="none">${lineas}</svg>
        ${nodos}
      </div>`);
    const lienzo = p.querySelector('#gatoMapa');
    if (lienzo) App.nuevoGato(lienzo, { resplandor: false, necesidades: false });
    p.querySelectorAll('[data-unidad]').forEach((el) => {
      el.onclick = () => {
        if (el.dataset.estado === 'BLOQUEADA') {
          const nodo = p.querySelector(`.nodo[data-unidad="${el.dataset.unidad}"]`);
          nodo.classList.remove('sacudir');
          void nodo.offsetWidth;
          nodo.classList.add('sacudir');
          avisar('Unidad bloqueada', `Aprueba el examen de la Unidad ${el.dataset.unidad - 1} para entrar.`, 'candado', 'var(--aviso)');
        } else {
          location.hash = `#/unidad/${el.dataset.unidad}`;
        }
      };
    });
    if (gatoEn > 1) document.getElementById('principal').scrollTop = y(gatoEn) - 120;
  },

  // ================================================================ unidad
  async unidad(n) {
    App.titulo(`Unidad ${n}`);
    this.cargando();
    let u;
    try { u = await api('GET', `/unidades/${n}`); } catch (e) { App.paginaError(e); return; }
    App.titulo(`Unidad ${n} · ${u.titulo}`);
    const leidas = u.lecciones.filter((l) => l.leida).length;
    const lecciones = u.lecciones.map((l) => `
      <a class="fila-leccion" href="#/leccion/${n}/${l.indice}" style="text-decoration:none;color:inherit">
        <span style="color:${l.leida ? 'var(--exito)' : 'var(--morado-claro)'};display:inline-flex">${Iconos.svg(l.leida ? 'check' : 'libro', 20)}</span>
        <span class="crece">Lección ${l.indice + 1} · ${esc(l.titulo)}</span>
        <span class="texto-3 pequeno">${l.leida ? 'Leída' : ''}</span>${Iconos.svg('derecha', 16)}</a>`).join('');
    const ex = u.examen;
    const req = (ok, texto) => `<div class="requisito ${ok ? 'ok' : ''}"><span style="color:${ok ? 'var(--exito)' : 'var(--texto-3)'};display:inline-flex">
        ${Iconos.svg(ok ? 'check' : 'candado', 16)}</span>${texto}</div>`;
    const practicaLista = u.practica.resueltos >= u.practica.total;
    const pasoNumero = (n2, listo) => `<span class="paso-numero ${listo ? 'listo' : ''}">${listo ? Iconos.svg('check', 16) : n2}</span>`;
    App.pagina(`
      <a class="boton fantasma compacto" href="#/unidades">${Iconos.svg('izquierda', 16)} Unidades</a>
      <div class="tarjeta destacada" style="margin-top:10px">
        <div class="fila entre envolver"><div class="antetitulo">Unidad ${u.numero}</div>
          ${u.aprobada ? `<span class="chip" style="color:var(--exito)">${Iconos.svg('trofeo', 14)} Aprobada · ${ex.mejorNota} %</span>` : ''}</div>
        <h1 class="titulo" style="margin:4px 0 6px">${esc(u.titulo)}</h1>
        <p class="texto-2" style="margin:0 0 14px">${esc(u.descripcion)}</p>
        <div class="fila"><div class="barra crece"><span style="width:${u.avance * 100}%"></span></div><b class="pequeno">${porcentaje(u.avance)}</b></div>
      </div>
      ${u.objetivos.length ? `<div class="tarjeta" style="margin-top:14px"><b class="titulo-3">Lo que aprenderás</b>
        <ul style="margin:8px 0 0;padding-left:20px" class="texto-2">${u.objetivos.map((o) => `<li>${enLinea(o)}</li>`).join('')}</ul></div>` : ''}
      <div class="tarjeta" style="margin-top:14px">
        <div class="fila">${pasoNumero(1, leidas === u.lecciones.length)}<div class="crece"><b class="titulo-3">Materia</b>
          <div class="texto-2 pequeno">${leidas} de ${u.lecciones.length} lecciones leídas</div></div></div>
        <div style="margin-top:10px">${lecciones}</div>
      </div>
      <div class="tarjeta" style="margin-top:14px">
        <div class="fila envolver">${pasoNumero(2, practicaLista)}<div class="crece"><b class="titulo-3">Práctica</b>
          <div class="texto-2 pequeno">${u.practica.resueltos} de ${u.practica.total} ejercicios resueltos · opción múltiple, completar código y completar la frase</div></div>
          <a class="boton ${practicaLista ? 'secundario' : ''}" href="#/practica/${n}">${Iconos.svg('lapiz', 17)} ${practicaLista ? 'Repasar' : u.practica.resueltos ? 'Seguir practicando' : 'Practicar'}</a></div>
        <div class="barra delgada" style="margin-top:14px"><span style="width:${(u.practica.resueltos / Math.max(1, u.practica.total)) * 100}%"></span></div>
      </div>
      <div class="tarjeta ${ex.puede && !u.aprobada ? 'destacada' : ''}" style="margin-top:14px">
        <div class="fila envolver">${pasoNumero(3, u.aprobada)}<div class="crece"><b class="titulo-3">Examen final</b>
          <div class="texto-2 pequeno">${ex.preguntas} preguntas · necesitas ${ex.notaMinima} % o más para aprobar y desbloquear la siguiente unidad</div></div>
          <button class="boton" id="botonExamen" ${ex.puede ? '' : 'disabled'}>${Iconos.svg('trofeo', 17)} ${u.aprobada ? 'Volver a presentar' : 'Presentar examen'}</button></div>
        <div class="fila envolver" style="margin-top:14px;gap:18px">
          ${req(ex.materiaCompleta, 'Leer todas las lecciones')}
          ${req(ex.practicaCompleta, 'Resolver toda la práctica')}
          <span class="texto-3 pequeno" style="margin-left:auto">${ex.intentos ? `Intentos: ${ex.intentos} · mejor nota: ${ex.mejorNota} %` : 'Aún no lo has presentado'}</span>
        </div>
      </div>`);
    document.getElementById('botonExamen').onclick = () => { location.hash = `#/examen/${n}`; };
  },

  // ================================================================ lección
  async leccion(n, i) {
    App.titulo(`Unidad ${n}`);
    this.cargando();
    let l;
    try { l = await api('GET', `/unidades/${n}/lecciones/${i}`); } catch (e) { App.paginaError(e); return; }
    App.titulo(`Unidad ${n} · Lección ${i + 1}`);
    const bloques = l.bloques.map((b) => {
      if (b.tipo === 'CODIGO') return bloqueCodigo(b.contenido);
      if (b.tipo === 'NOTA') return `<div class="nota"><strong class="titulo-nota">Recuerda</strong>${enLinea(b.contenido)}</div>`;
      return rico(b.contenido);
    }).join('');
    const ultima = i + 1 >= l.total;
    const p = App.pagina(`
      <a class="boton fantasma compacto" href="#/unidad/${n}">${Iconos.svg('izquierda', 16)} Unidad ${n}</a>
      <div class="fila entre envolver" style="margin:10px 0 14px">
        <div><div class="antetitulo">Unidad ${n} · Lección ${i + 1} de ${l.total}</div>
          <h1 class="titulo">${esc(l.titulo)}</h1></div>
        ${l.leida ? `<span class="chip" style="color:var(--exito)">${Iconos.svg('check', 14)} Leída</span>` : ''}
      </div>
      <div class="barra delgada" style="margin-bottom:16px"><span style="width:${((i + 1) / l.total) * 100}%"></span></div>
      <div class="tarjeta hoja">${bloques}</div>
      <div class="fila entre" style="margin-top:16px">
        ${i > 0 ? `<a class="boton secundario" href="#/leccion/${n}/${i - 1}">${Iconos.svg('izquierda', 17)} Anterior</a>` : '<span></span>'}
        <button class="boton" id="botonLeida">${l.leida ? (ultima ? 'Volver a la unidad' : 'Siguiente lección') : (ultima ? 'Terminé de leer' : 'Leída, siguiente')} ${Iconos.svg('derecha', 17)}</button>
      </div>`);
    p.querySelector('#botonLeida').onclick = async (e) => {
      e.currentTarget.disabled = true;
      try {
        if (!l.leida) {
          const r = await api('POST', `/unidades/${n}/lecciones/${i}/leida`);
          if (r.nueva) App.decirGato(ultima ? '¡Terminaste la materia! Ahora a practicar.' : '¡Bien! Una lección menos.');
        }
        location.hash = ultima ? `#/unidad/${n}` : `#/leccion/${n}/${i + 1}`;
      } catch (err) {
        avisar('No se pudo guardar', err.message, 'info', 'var(--error)');
        e.currentTarget.disabled = false;
      }
    };
  },

  // ================================================================ práctica
  async practica(n) {
    App.titulo(`Práctica · Unidad ${n}`);
    this.cargando();
    let d;
    try { d = await api('GET', `/unidades/${n}/practica`); } catch (e) { App.paginaError(e); return; }
    const cola = d.ejercicios.slice();
    const total = cola.length;
    let hechos = 0;
    let aPrimera = 0;
    const fallados = new Set();
    let ultima = null;
    let vista = null;
    let revisado = false;
    const p = App.pagina(`
      <div class="sesion">
        <div class="fila">
          <button class="boton fantasma compacto" id="cerrarSesion" title="Salir">${Iconos.svg('cerrar', 20)}</button>
          <div class="barra gruesa crece"><span id="barraSesion"></span></div>
          <span class="chip" id="contador"></span>
        </div>
        <div class="tarjeta cuerpo" id="cuerpoSesion"></div>
        <div class="tarjeta pie-sesion" id="pieSesion"></div>
      </div>`);
    const cuerpo = p.querySelector('#cuerpoSesion');
    const pie = p.querySelector('#pieSesion');
    const barra = p.querySelector('#barraSesion');
    const contador = p.querySelector('#contador');
    p.querySelector('#cerrarSesion').onclick = async () => {
      if (await confirmar('Salir de la práctica', 'Los ejercicios que ya resolviste bien quedan guardados.', 'Salir', 'Seguir')) {
        location.hash = `#/unidad/${n}`;
      }
    };

    const actualizarBoton = () => {
      const b = pie.querySelector('#comprobar');
      if (b) b.disabled = !vista.completa();
    };

    const mostrar = () => {
      revisado = false;
      const ej = cola[0];
      barra.style.width = `${(hechos / total) * 100}%`;
      contador.textContent = `${hechos} / ${total}`;
      vista = new VistaEjercicio(ej, actualizarBoton);
      cuerpo.innerHTML = `<div class="fila entre"><div class="antetitulo">${d.repaso ? 'Repaso' : 'Práctica'} · Unidad ${n}</div>
        ${fallados.has(ej.id) ? '<span class="chip" style="color:var(--aviso)">Otra oportunidad</span>' : ''}</div>`;
      cuerpo.appendChild(vista.el);
      if (ej.pista) {
        const pista = crear(`<div style="margin-top:14px"><button class="boton fantasma compacto">${Iconos.svg('info', 16)} Ver pista</button></div>`);
        pista.querySelector('button').onclick = () => {
          pista.innerHTML = `<div class="nota"><strong class="titulo-nota">Pista</strong>${enLinea(ej.pista)}</div>`;
        };
        cuerpo.appendChild(pista);
      }
      pie.className = 'tarjeta pie-sesion';
      pie.innerHTML = `<div class="crece texto-2">Responde y presiona <b>Comprobar</b> (o Enter).</div>
        <button class="boton" id="comprobar" disabled>Comprobar</button>`;
      pie.querySelector('#comprobar').onclick = comprobar;
    };

    const comprobar = async () => {
      if (revisado || !vista.completa()) return;
      revisado = true;
      const ej = cola[0];
      const boton = pie.querySelector('#comprobar');
      boton.disabled = true;
      try {
        ultima = await api('POST', `/unidades/${n}/practica/${ej.id}`, { r: vista.respuestas() });
      } catch (e) {
        revisado = false;
        boton.disabled = false;
        avisar('No se pudo comprobar', e.message, 'info', 'var(--error)');
        return;
      }
      vista.marcar(ultima.correcta, ultima.respuestaCorrecta);
      if (ultima.mensajeGato) App.decirGato(ultima.mensajeGato);
      if (ultima.correcta) {
        if (!fallados.has(ej.id)) aPrimera++;
        pie.className = 'tarjeta pie-sesion bien';
        pie.innerHTML = `<span style="color:var(--exito)">${Iconos.svg('check', 34)}</span>
          <div class="crece"><b class="bien">¡Correcto!</b><div class="texto-2 pequeno">${enLinea(ultima.explicacion)}</div></div>
          <button class="boton exito" id="continuar">Continuar</button>`;
      } else {
        fallados.add(ej.id);
        pie.className = 'tarjeta pie-sesion mal';
        pie.innerHTML = `<span style="color:var(--error)">${Iconos.svg('cerrar', 34)}</span>
          <div class="crece"><b class="mal">Casi… respuesta correcta:</b>
          <div>${Vistas.respuesta(ej.tipo, ultima.respuestaCorrecta, 'var(--texto)')}</div>
          <div class="texto-2 pequeno" style="margin-top:4px">${enLinea(ultima.explicacion)}</div></div>
          <button class="boton" id="continuar">Entendido</button>`;
      }
      pie.querySelector('#continuar').onclick = continuar;
      pie.querySelector('#continuar').focus();
    };

    const continuar = () => {
      const ej = cola.shift();
      if (ultima && ultima.correcta) hechos++;
      else cola.push(ej);
      if (cola.length) mostrar();
      else fin();
    };

    const fin = () => {
      document.removeEventListener('keydown', teclas);
      App.reaccionar('CELEBRAR');
      const puede = ultima && ultima.puedeExamen;
      App.pagina(`
        <div class="tarjeta exito" style="max-width:620px;margin:30px auto;text-align:center;padding:30px">
          <div style="color:var(--exito)">${Iconos.svg('trofeo', 48)}</div>
          <h1 class="titulo" style="margin:8px 0 6px">${d.repaso ? '¡Repaso terminado!' : '¡Práctica completa!'}</h1>
          <p class="texto-2">Acertaste ${aPrimera} de ${total} a la primera. ${aPrimera === total ? '¡Perfecto!' : 'Los que fallaste los repetiste hasta lograrlo.'}</p>
          <p class="texto-2">${puede ? 'Ya puedes presentar el examen final de la unidad.'
    : 'Para el examen también debes leer todas las lecciones de la unidad.'}</p>
          <div class="fila" style="justify-content:center;margin-top:18px;flex-wrap:wrap">
            <a class="boton secundario" href="#/unidad/${n}">${Iconos.svg('izquierda', 17)} Volver a la unidad</a>
            ${puede ? `<a class="boton" href="#/examen/${n}">${Iconos.svg('trofeo', 17)} Presentar el examen</a>` : ''}
          </div>
        </div>`);
      if (!d.repaso) lanzarConfeti();
    };

    const teclas = (e) => {
      if (e.key !== 'Enter' || document.querySelector('.fondo-modal')) return;
      const c = pie.querySelector('#continuar');
      const b = pie.querySelector('#comprobar');
      if (c) { e.preventDefault(); c.click(); } else if (b && !b.disabled) { e.preventDefault(); b.click(); }
    };
    document.addEventListener('keydown', teclas);
    App.limpiezaVista = () => document.removeEventListener('keydown', teclas);
    if (!cola.length) fin(); else mostrar();
  },

  // ================================================================ examen
  async examen(n) {
    App.titulo(`Examen · Unidad ${n}`);
    this.cargando();
    let d;
    try { d = await api('GET', `/unidades/${n}/examen`); } catch (e) { App.paginaError(e); return; }
    const total = d.preguntas.length;
    const inicio = App.pagina(`
      <div class="tarjeta destacada" style="max-width:620px;margin:30px auto;text-align:center;padding:30px">
        <div style="color:var(--aviso)">${Iconos.svg('trofeo', 48)}</div>
        <div class="antetitulo" style="margin-top:8px">Unidad ${n} · ${esc(d.unidad.titulo)}</div>
        <h1 class="titulo" style="margin:4px 0 10px">Examen final</h1>
        <p class="texto-2">${total} preguntas · necesitas <b style="color:var(--texto)">${d.notaMinima} %</b> o más para aprobar.<br>
          No hay pistas y verás tus resultados al final. Puedes volver a preguntas anteriores antes de entregar.</p>
        <div class="fila" style="justify-content:center;margin-top:18px">
          <a class="boton secundario" href="#/unidad/${n}">Todavía no</a>
          <button class="boton" id="empezar">¡Empezar! ${Iconos.svg('derecha', 17)}</button></div>
      </div>`);
    inicio.querySelector('#empezar').onclick = () => empezar();

    const empezar = () => {
      let actual = 0;
      const vistas = d.preguntas.map((q) => new VistaEjercicio(q, () => pintarEstado()));
      const p = App.pagina(`
        <div class="sesion">
          <div class="fila">
            <button class="boton fantasma compacto" id="cerrarExamen" title="Salir">${Iconos.svg('cerrar', 20)}</button>
            <div class="barra gruesa crece"><span id="barraExamen"></span></div>
            <span class="chip" id="contadorExamen"></span>
          </div>
          <div class="tarjeta cuerpo"><div class="fila entre envolver"><div class="antetitulo">Examen final · Unidad ${n}</div>
            <div class="fila" id="puntos" style="gap:6px"></div></div><div id="zonaPregunta"></div></div>
          <div class="tarjeta pie-sesion">
            <button class="boton secundario" id="anterior">${Iconos.svg('izquierda', 17)} Anterior</button>
            <div class="crece texto-2 pequeno" style="text-align:center" id="ayudaExamen"></div>
            <button class="boton" id="siguiente"></button>
          </div>
        </div>`);
      const zona = p.querySelector('#zonaPregunta');
      const pintarEstado = () => {
        const respondidas = vistas.filter((v) => v.completa()).length;
        p.querySelector('#barraExamen').style.width = `${(respondidas / total) * 100}%`;
        p.querySelector('#contadorExamen').textContent = `Pregunta ${actual + 1} de ${total}`;
        p.querySelector('#ayudaExamen').textContent = `${respondidas} de ${total} respondidas`;
        p.querySelector('#puntos').innerHTML = vistas.map((v, i) => `<button class="boton compacto ${i === actual ? '' : 'secundario'}"
          data-ir="${i}" style="width:34px;padding:6px 0;${v.completa() && i !== actual ? 'border-color:var(--morado)' : ''}">${i + 1}</button>`).join('');
        p.querySelectorAll('[data-ir]').forEach((b) => { b.onclick = () => ir(Number(b.dataset.ir)); });
        const sig = p.querySelector('#siguiente');
        const ultimaP = actual === total - 1;
        sig.innerHTML = ultimaP ? `Entregar examen ${Iconos.svg('check', 17)}` : `Siguiente ${Iconos.svg('derecha', 17)}`;
        sig.className = ultimaP ? 'boton exito' : 'boton';
        p.querySelector('#anterior').disabled = actual === 0;
      };
      const ir = (i) => {
        actual = i;
        zona.innerHTML = '';
        zona.appendChild(vistas[i].el);
        pintarEstado();
      };
      const entregar = async () => {
        const faltan = vistas.filter((v) => !v.completa()).length;
        if (faltan && !await confirmar('Hay preguntas sin responder', `Te faltan ${faltan}. Las que dejes en blanco cuentan como incorrectas. ¿Entregar de todos modos?`, 'Entregar', 'Volver')) return;
        if (!faltan && !await confirmar('Entregar examen', '¿Listo? Ya no podrás cambiar tus respuestas.', 'Entregar', 'Revisar')) return;
        const datos = {};
        vistas.forEach((v, i) => { datos[`r${i}`] = v.respuestas(); });
        try {
          Estado.resultado = await api('POST', `/unidades/${n}/examen`, datos);
          location.hash = `#/resultado/${n}`;
        } catch (e) {
          avisar('No se pudo entregar', e.message, 'info', 'var(--error)');
        }
      };
      p.querySelector('#anterior').onclick = () => { if (actual > 0) ir(actual - 1); };
      p.querySelector('#siguiente').onclick = () => { if (actual < total - 1) ir(actual + 1); else entregar(); };
      p.querySelector('#cerrarExamen').onclick = async () => {
        if (await confirmar('Salir del examen', 'Si sales ahora, tus respuestas no se guardan y no cuenta como intento.', 'Salir', 'Seguir')) {
          location.hash = `#/unidad/${n}`;
        }
      };
      ir(0);
    };
  },

  // ================================================================ resultado
  resultado(n) {
    const r = Estado.resultado;
    if (!r || r.unidad.numero !== n) {
      location.hash = `#/unidad/${n}`;
      return;
    }
    App.titulo(`Resultado · Unidad ${n}`);
    const radio = 60;
    const c = 2 * Math.PI * radio;
    const color = r.aprobado ? '#34d399' : '#f87171';
    let botones;
    if (r.aprobado && r.desbloqueada) {
      botones = `<a class="boton" href="#/unidad/${r.desbloqueada.numero}">Ir a la Unidad ${r.desbloqueada.numero} ${Iconos.svg('derecha', 17)}</a>`;
    } else if (r.aprobado) {
      botones = `<a class="boton" href="#/unidades">${Iconos.svg('camino', 17)} Ver unidades</a>`;
    } else {
      botones = `<a class="boton secundario" href="#/unidad/${n}">${Iconos.svg('libro', 17)} Repasar la materia</a>
        <a class="boton" href="#/examen/${n}">Intentar de nuevo</a>`;
    }
    const revision = r.revision.map((q, i) => `
      <div class="tarjeta" style="margin-bottom:10px;border-color:${q.correcta ? 'rgba(52,211,153,.45)' : 'rgba(248,113,113,.45)'}">
        <div class="fila" style="align-items:flex-start">
          <span style="color:${q.correcta ? 'var(--exito)' : 'var(--error)'};margin-top:2px">${Iconos.svg(q.correcta ? 'check' : 'cerrar', 22)}</span>
          <div class="crece"><div class="antetitulo">Pregunta ${i + 1} · ${esc(q.tipoNombre)}</div>
            <div style="margin:4px 0 8px;font-weight:700">${enLinea(q.enunciado)}</div>
            <div class="pequeno">Tu respuesta: ${this.respuesta(q.tipo, q.tuya, q.correcta ? 'var(--exito)' : 'var(--error)')}</div>
            ${q.correcta ? '' : `<div class="pequeno" style="margin-top:4px">Correcta: ${this.respuesta(q.tipo, q.respuestaCorrecta, 'var(--exito)')}</div>`}
            <div class="texto-2 pequeno" style="margin-top:6px">${enLinea(q.explicacion)}</div></div>
        </div></div>`).join('');
    App.pagina(`
      <div class="tarjeta ${r.aprobado ? 'exito' : 'alerta'}">
        <div class="fila envolver" style="gap:26px">
          <div class="medidor"><svg viewBox="0 0 150 150"><circle cx="75" cy="75" r="${radio}" fill="none" stroke="#2d2755" stroke-width="14"/>
            ${r.nota > 0 ? `<circle cx="75" cy="75" r="${radio}" fill="none" stroke="${color}" stroke-width="14" stroke-linecap="round"
            stroke-dasharray="${(c * r.nota) / 100} ${c}"/>` : ''}</svg><b>${r.nota}%</b></div>
          <div class="crece">
            <div class="antetitulo">Examen final · Unidad ${n}</div>
            <h1 class="titulo" style="margin:4px 0 6px">${r.aprobado ? '¡Aprobaste el examen!' : 'Esta vez no alcanzó'}</h1>
            <p class="texto-2" style="margin:0 0 6px">Respondiste bien ${r.correctas} de ${r.total}. La nota mínima es ${r.notaMinima} %.</p>
            ${r.desbloqueada ? `<p style="margin:0 0 6px;color:var(--exito)"><b>Se desbloqueó la Unidad ${r.desbloqueada.numero}: ${esc(r.desbloqueada.titulo)}</b></p>` : ''}
            ${!r.aprobado ? '<p class="texto-2" style="margin:0 0 6px">Revisa las explicaciones de abajo y vuelve a intentarlo. ¡Tu gato confía en ti!</p>' : ''}
            <div class="fila envolver" style="margin-top:12px">${botones}</div>
          </div>
        </div>
      </div>
      <h2 class="titulo-3 seccion">Revisión de tus respuestas</h2>
      ${revision}`);
    App.decirGato(r.aprobado ? '¡Lo lograste! Estoy muy orgulloso de ti.' : 'No pasa nada. Repasamos y lo intentamos otra vez.', 6000);
  },

  // ================================================================ mi gato
  async miGato() {
    App.titulo('Mi gato');
    this.cargando();
    try { await api('GET', '/gato'); } catch (e) { App.paginaError(e); return; }
    const g = Estado.gato;
    const p = App.pagina(`
      <div class="fila entre envolver" style="margin-bottom:14px">
        <div><div class="antetitulo">Tu compañero</div><h1 class="titulo">Mi gato</h1>
          <p class="subtitulo">Tócalo para acariciarlo. Sus barras bajan solo mientras estás activo en la página.</p></div>
      </div>
      <div class="mi-gato">
        <div class="escena"><div class="burbuja" data-gato="mensaje"></div><canvas id="lienzoEscena" title="Tócalo para acariciarlo"></canvas></div>
        <div class="columna" style="gap:14px">
          <div class="tarjeta">
            <div class="fila entre"><div class="fila" style="gap:6px"><h2 class="titulo-2" data-gato="nombre"></h2>
              <button class="boton fantasma compacto" id="renombrar" title="Cambiar nombre">${Iconos.svg('lapiz', 16)}</button></div>
              <span class="chip" data-gato="animo"></span></div>
            <p style="margin:8px 0 4px"><b>${esc(g.tipo.nombre)}</b> <span class="texto-3">· ${esc(g.tipo.patronNombre)}</span></p>
            <p class="texto-2 pequeno" style="margin:0">${esc(g.tipo.descripcion)}</p>
          </div>
          <div class="tarjeta">${this.bloqueVida()}<div class="indicadores" data-gato="indicadores" style="margin-bottom:0"></div></div>
          <div class="tarjeta"><div class="acciones-gato" id="accionesEscena"></div>
            <p class="texto-3 pequeno" style="margin:12px 0 0;text-align:center">Croquetas: <b style="color:var(--aviso)" data-gato="croquetas"></b></p></div>
          <div class="tarjeta"><div class="rejilla" style="--min:70px;gap:6px" data-gato="stats"></div></div>
          <div class="tarjeta"><b class="titulo-3">Cómo cuidarlo</b>
            <ul class="texto-2 pequeno" style="margin:8px 0 0;padding-left:18px">
              <li>Cada respuesta correcta lo pone feliz y te da <b>1 croqueta</b>.</li>
              <li>Aprobar un examen le da una gran alegría y <b>5 croquetas</b>.</li>
              <li>Báñalo cuando esté sucio y dale de comer cuando tenga hambre.</li>
              <li>Si no te mueves por 2 minutos o cambias de pestaña, se duerme y sus barras dejan de bajar.</li>
            </ul></div>
        </div>
      </div>`);
    App.nuevoGato(p.querySelector('#lienzoEscena'), { cuarto: true, resplandor: false });
    p.querySelector('#renombrar').onclick = () => App.renombrar();
    this.botonesCuidado(p.querySelector('#accionesEscena'));
    App.pintarGato();
  },

  // ================================================================ perfil
  async perfil() {
    App.titulo('Perfil');
    this.cargando();
    let d;
    try { d = await api('GET', '/perfil'); } catch (e) { App.paginaError(e); return; }
    const estados = {
      APROBADA: '<span style="color:var(--exito)">Aprobada</span>',
      ACTUAL: '<span style="color:var(--morado-claro)">En curso</span>',
      DISPONIBLE: '<span style="color:var(--azul)">Disponible</span>',
      BLOQUEADA: '<span class="texto-3">Bloqueada</span>',
    };
    const logros = d.logros.map((l) => `
      <div class="tarjeta fila" style="padding:14px;${l.tiene ? '' : 'opacity:.55'}">
        <div class="insignia" style="color:${l.tiene ? 'var(--aviso)' : 'var(--texto-3)'};background:${l.tiene ? 'rgba(251,191,36,.15)' : 'var(--panel-2)'}">
          ${Iconos.svg(l.tiene ? 'trofeo' : 'candado', 20)}</div>
        <div class="columna" style="gap:0"><b>${esc(l.titulo)}</b><span class="texto-2 pequeno">${esc(l.descripcion)}</span></div></div>`).join('');
    const filas = d.unidades.map((u) => `<tr><td>${u.numero}. ${esc(u.titulo)}</td><td>${estados[u.estado]}</td>
        <td>${u.lecciones}</td><td>${u.practica}</td><td>${u.mejorNota === null ? '—' : `${u.mejorNota} %`}</td></tr>`).join('');
    const actividad = d.actividad.length
      ? d.actividad.map((a) => `<div class="fila pequeno" style="padding:7px 0;border-bottom:1px solid var(--borde)">
          <span style="color:var(--morado-claro)">${Iconos.svg('reloj', 15)}</span><span class="texto-2">${esc(a)}</span></div>`).join('')
      : '<p class="texto-3 pequeno">Todavía no hay actividad.</p>';
    App.pagina(`
      <div class="tarjeta destacada fila envolver" style="gap:20px">
        <div class="avatar grande">${esc(d.iniciales)}</div>
        <div class="crece"><h1 class="titulo">${esc(d.nombre)}</h1>
          <div class="texto-2">@${esc(d.usuario)} · ${esc(d.correo)}</div>
          <div class="texto-3 pequeno">Estudiante desde ${esc(d.fechaRegistro)}</div></div>
        <span class="chip" style="color:var(--morado-claro)">${Iconos.svg('rayo', 15)}<span style="color:var(--texto)">Nivel ${d.nivel} · ${esc(d.nivelNombre)}</span></span>
      </div>
      <div class="tarjeta" style="margin-top:14px">
        <div class="fila entre"><b>Nivel ${d.nivel} · ${esc(d.nivelNombre)}</b><span class="texto-2 pequeno">Te faltan ${d.faltan} puntos para el siguiente nivel</span></div>
        <div class="barra gruesa" style="margin-top:10px"><span style="width:${d.avanceNivel * 100}%"></span></div>
      </div>
      <div class="rejilla" style="--min:160px;margin-top:14px">
        ${this.dato('estrella', '#fbbf24', d.puntos, 'Puntos')}
        ${this.dato('camino', '#4f7bff', porcentaje(d.avance), 'Avance del curso')}
        ${this.dato('birrete', '#b9a4ff', `${d.aprobadas} / ${d.totalUnidades}`, 'Unidades aprobadas')}
        ${this.dato('libro', '#38bdf8', d.lecciones, 'Lecciones leídas')}
        ${this.dato('check', '#34d399', d.precision === null ? '—' : `${d.precision} %`, 'Precisión')}
        ${this.dato('fuego', '#fb923c', d.mejorRacha, 'Mejor racha')}
      </div>
      <h2 class="titulo-3 seccion">Logros</h2>
      <div class="rejilla" style="--min:230px">${logros}</div>
      <h2 class="titulo-3 seccion">Progreso por unidad</h2>
      <div class="tarjeta" style="overflow-x:auto"><table class="tabla">
        <thead><tr><th>Unidad</th><th>Estado</th><th>Lecciones</th><th>Práctica</th><th>Mejor nota</th></tr></thead>
        <tbody>${filas}</tbody></table></div>
      <h2 class="titulo-3 seccion">Actividad reciente</h2>
      <div class="tarjeta">${actividad}</div>`);
  },
};
