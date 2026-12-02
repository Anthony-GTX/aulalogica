'use strict';
/* ==========================================================================
   Utilidades: texto seguro, formato de la materia, resaltado de Java,
   conexión con el servidor (API), avisos, confeti y ventanas de diálogo.
   ========================================================================== */

/** Estado compartido de la página. */
const Estado = {
  autenticado: false,
  csrf: null,
  yo: null,
  gato: null,
  resultado: null,
};

/** Escapa texto para insertarlo en HTML sin riesgo (evita inyección de código). */
function esc(s) {
  return String(s ?? '').replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[c]));
}

/** Marcas dentro de un texto: `código` y **negrita**. */
function enLinea(texto) {
  const partes = String(texto ?? '').split('`');
  return partes.map((p, i) => {
    const seguro = esc(p);
    if (i % 2 === 1 && i < partes.length - 1) {
      return `<code class="linea">${seguro}</code>`;
    }
    return seguro.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
  }).join('');
}

/** Párrafos (separados por línea en blanco) y viñetas ("- "). */
function rico(texto) {
  let html = '';
  let parrafo = [];
  let lista = null;
  const cerrarParrafo = () => {
    if (parrafo.length) {
      html += `<p>${enLinea(parrafo.join(' '))}</p>`;
      parrafo = [];
    }
  };
  const cerrarLista = () => {
    if (lista) {
      html += `<ul>${lista.map((l) => `<li>${enLinea(l)}</li>`).join('')}</ul>`;
      lista = null;
    }
  };
  for (const linea of String(texto ?? '').split('\n')) {
    const l = linea.trim();
    if (l.startsWith('- ')) {
      cerrarParrafo();
      (lista = lista || []).push(l.slice(2));
    } else if (l === '') {
      cerrarLista();
      cerrarParrafo();
    } else {
      cerrarLista();
      parrafo.push(l);
    }
  }
  cerrarLista();
  cerrarParrafo();
  return `<div class="rico">${html}</div>`;
}

const PALABRAS_CLAVE = new Set(('abstract assert boolean break byte case catch char class const continue default do double else '
  + 'enum extends final finally float for goto if implements import instanceof int interface long native new package '
  + 'private protected public return short static strictfp super switch synchronized this throw throws transient try '
  + 'void volatile while var record yield sealed permits true false null').split(' '));

/** Colorea la sintaxis de Java. Devuelve HTML seguro. */
function resaltarJava(codigo) {
  let out = '';
  let i = 0;
  const n = codigo.length;
  const span = (clase, texto) => { out += clase ? `<span class="${clase}">${esc(texto)}</span>` : esc(texto); };
  const esIdIni = (c) => /[A-Za-z_$À-ɏ]/.test(c);
  const esId = (c) => /[A-Za-z0-9_$À-ɏ]/.test(c);
  while (i < n) {
    const c = codigo[i];
    if (c === '/' && codigo[i + 1] === '/') {
      let fin = codigo.indexOf('\n', i);
      if (fin < 0) fin = n;
      span('c', codigo.slice(i, fin));
      i = fin;
    } else if (c === '/' && codigo[i + 1] === '*') {
      let fin = codigo.indexOf('*/', i + 2);
      fin = fin < 0 ? n : fin + 2;
      span('c', codigo.slice(i, fin));
      i = fin;
    } else if (c === '"' || c === "'") {
      let j = i + 1;
      while (j < n && codigo[j] !== c && codigo[j] !== '\n') {
        if (codigo[j] === '\\') j++;
        j++;
      }
      j = Math.min(j + 1, n);
      span('s', codigo.slice(i, j));
      i = j;
    } else if (/[0-9]/.test(c)) {
      let j = i;
      while (j < n && /[0-9A-Za-z._]/.test(codigo[j])) j++;
      span('n', codigo.slice(i, j));
      i = j;
    } else if (c === '@' && esIdIni(codigo[i + 1] || '')) {
      let j = i + 1;
      while (j < n && esId(codigo[j])) j++;
      span('a', codigo.slice(i, j));
      i = j;
    } else if (esIdIni(c)) {
      let j = i;
      while (j < n && esId(codigo[j])) j++;
      const palabra = codigo.slice(i, j);
      let k = j;
      while (k < n && codigo[k] === ' ') k++;
      if (PALABRAS_CLAVE.has(palabra)) span('k', palabra);
      else if (/[A-Z]/.test(palabra[0])) span('t', palabra);
      else if (codigo[k] === '(') span('m', palabra);
      else span('', palabra);
      i = j;
    } else {
      span('', c);
      i++;
    }
  }
  return out;
}

/** Bloque de código con números de línea. */
function bloqueCodigo(codigo) {
  const lineas = codigo.split('\n');
  const numeros = lineas.map((_, i) => i + 1).join('\n');
  return `<div class="codigo"><div class="numeros">${numeros}</div><pre>${resaltarJava(codigo)}</pre></div>`;
}

/** Crea elementos a partir de HTML. */
function crear(html) {
  const t = document.createElement('template');
  t.innerHTML = html.trim();
  return t.content.firstElementChild;
}

function porcentaje(x) {
  return `${Math.round((x || 0) * 100)} %`;
}

/* ------------------------------------------------------------------ API */

class ErrorApi extends Error {
  constructor(mensaje, estado, datos) {
    super(mensaje);
    this.estado = estado;
    this.datos = datos;
  }
}

/** Habla con el servidor. Las acciones (POST) llevan el token CSRF de la sesión. */
async function api(metodo, ruta, datos) {
  const opciones = { method: metodo, credentials: 'same-origin', headers: {} };
  if (metodo === 'POST') {
    const cuerpo = new URLSearchParams();
    for (const [clave, valor] of Object.entries(datos || {})) {
      if (Array.isArray(valor)) valor.forEach((v) => cuerpo.append(clave, v));
      else cuerpo.append(clave, valor);
    }
    opciones.body = cuerpo;
    opciones.headers['Content-Type'] = 'application/x-www-form-urlencoded;charset=UTF-8';
    if (Estado.csrf) opciones.headers['X-CSRF-Token'] = Estado.csrf;
  }
  let r;
  try {
    r = await fetch(`/api${ruta}`, opciones);
  } catch (e) {
    throw new ErrorApi('No hay conexión con el servidor. Revisa tu internet o recarga la página.', 0, {});
  }
  let json = {};
  try {
    json = await r.json();
  } catch (e) {
    json = {};
  }
  if (r.status === 401 && Estado.autenticado) {
    Estado.autenticado = false;
    Estado.csrf = null;
    if (typeof App !== 'undefined') App.sesionTerminada();
  }
  if (!r.ok) {
    throw new ErrorApi(json.error || `Error ${r.status}`, r.status, json);
  }
  if (typeof App !== 'undefined') App.recibir(json);
  return json;
}

/* --------------------------------------------------------------- avisos */

function avisar(titulo, texto, icono = 'info', color = 'var(--morado-claro)') {
  const caja = document.getElementById('avisos');
  const a = crear(`<div class="aviso" style="--acento:${color}" role="status">
      <div class="insignia">${Iconos.svg(icono, 20)}</div>
      <div><b>${esc(titulo)}</b><span>${esc(texto)}</span></div></div>`);
  const quitar = () => {
    a.classList.add('sale');
    setTimeout(() => a.remove(), 400);
  };
  a.addEventListener('click', quitar);
  caja.prepend(a);
  while (caja.children.length > 3) caja.lastElementChild.remove();
  setTimeout(quitar, 3600);
}

/** Lluvia de confeti para celebrar. */
function lanzarConfeti() {
  const lienzo = document.getElementById('confeti');
  const ctx = lienzo.getContext('2d');
  const dpr = window.devicePixelRatio || 1;
  lienzo.width = innerWidth * dpr;
  lienzo.height = innerHeight * dpr;
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  const colores = ['#8b5cf6', '#4f7bff', '#34d399', '#fbbf24', '#f472b6', '#b9a4ff', '#38bdf8'];
  const piezas = Array.from({ length: 170 }, () => ({
    x: Math.random() * innerWidth, y: -20 - Math.random() * 260,
    vx: -60 + Math.random() * 120, vy: 120 + Math.random() * 220,
    r: Math.random() * Math.PI, vr: -6 + Math.random() * 12,
    c: colores[Math.floor(Math.random() * colores.length)], w: 6 + Math.random() * 6, h: 3 + Math.random() * 4,
  }));
  const inicio = performance.now();
  let anterior = inicio;
  const paso = (ahora) => {
    const dt = Math.min(0.05, (ahora - anterior) / 1000);
    anterior = ahora;
    const t = ahora - inicio;
    ctx.clearRect(0, 0, innerWidth, innerHeight);
    ctx.globalAlpha = t > 2500 ? Math.max(0, 1 - (t - 2500) / 700) : 1;
    piezas.forEach((p, i) => {
      p.x += p.vx * dt + Math.sin(t / 300 + i) * 0.6;
      p.y += p.vy * dt;
      p.vy += 40 * dt;
      p.r += p.vr * dt;
      ctx.save();
      ctx.translate(p.x, p.y);
      ctx.rotate(p.r);
      ctx.fillStyle = p.c;
      ctx.fillRect(-p.w / 2, -p.h / 2, p.w, p.h);
      ctx.restore();
    });
    if (t < 3200) requestAnimationFrame(paso);
    else ctx.clearRect(0, 0, innerWidth, innerHeight);
  };
  requestAnimationFrame(paso);
}

/* --------------------------------------------------------------- diálogos */

function abrirModal(contenido, alCerrar) {
  const fondo = crear('<div class="fondo-modal" role="dialog" aria-modal="true"></div>');
  fondo.appendChild(contenido);
  document.body.appendChild(fondo);
  const cerrar = (valor) => {
    document.removeEventListener('keydown', teclas, true);
    fondo.remove();
    if (alCerrar) alCerrar(valor);
  };
  const teclas = (e) => {
    if (e.key === 'Escape') {
      e.stopPropagation();
      cerrar(null);
    }
  };
  document.addEventListener('keydown', teclas, true);
  return cerrar;
}

function confirmar(titulo, mensaje, textoSi = 'Aceptar', textoNo = 'Cancelar') {
  return new Promise((resolver) => {
    const m = crear(`<div class="modal">
        <div class="fila"><span style="color:var(--morado-claro)">${Iconos.svg('info', 24)}</span><h3 class="titulo-3">${esc(titulo)}</h3></div>
        <p class="texto-2">${esc(mensaje)}</p>
        <div class="acciones"><button class="boton secundario" data-no>${esc(textoNo)}</button>
        <button class="boton" data-si>${esc(textoSi)}</button></div></div>`);
    const cerrar = abrirModal(m, (v) => resolver(v === true));
    m.querySelector('[data-no]').onclick = () => cerrar(false);
    m.querySelector('[data-si]').onclick = () => cerrar(true);
    m.querySelector('[data-si]').focus();
  });
}

function pedirTexto(titulo, mensaje, inicial, maximo) {
  return new Promise((resolver) => {
    const m = crear(`<div class="modal">
        <div class="fila"><span style="color:var(--morado-claro)">${Iconos.svg('lapiz', 24)}</span><h3 class="titulo-3">${esc(titulo)}</h3></div>
        <p class="texto-2">${esc(mensaje)}</p>
        <div class="entrada"><input maxlength="${maximo}" value="${esc(inicial)}"></div>
        <div class="msg mensaje-error"></div>
        <div class="acciones"><button class="boton secundario" data-no>Cancelar</button>
        <button class="boton" data-si>Guardar</button></div></div>`);
    const cerrar = abrirModal(m, (v) => resolver(typeof v === 'string' ? v : null));
    const input = m.querySelector('input');
    const guardar = () => {
      const v = input.value.trim();
      if (!v || v.length > maximo) {
        m.querySelector('.msg').textContent = `Escribe entre 1 y ${maximo} caracteres.`;
        return;
      }
      cerrar(v);
    };
    m.querySelector('[data-no]').onclick = () => cerrar(null);
    m.querySelector('[data-si]').onclick = guardar;
    input.addEventListener('keydown', (e) => { if (e.key === 'Enter') guardar(); });
    input.focus();
    input.select();
  });
}
