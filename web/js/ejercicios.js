'use strict';
/* ==========================================================================
   Vistas de los 3 tipos de ejercicio:
   - OPCION: opción múltiple (a, b, c, d)
   - CODIGO: llenar los espacios de un código
   - FRASE:  completar la frase eligiendo palabras del banco
   El navegador NUNCA conoce la respuesta correcta: solo envía lo que eligió el
   estudiante y el servidor responde si está bien.
   ========================================================================== */
class VistaEjercicio {
  constructor(ej, alCambiar) {
    this.ej = ej;
    this.alCambiar = alCambiar || (() => {});
    this.bloqueada = false;
    this.el = crear('<div class="ejercicio"></div>');
    this.el.innerHTML = `<span class="chip">${Iconos.svg(VistaEjercicio.icono(ej.tipo), 15)} ${esc(ej.tipoNombre)}</span>
      <div class="enunciado">${enLinea(ej.enunciado)}</div><div class="zona"></div>`;
    const zona = this.el.querySelector('.zona');
    if (ej.tipo === 'OPCION') this.crearOpciones(zona);
    else if (ej.tipo === 'CODIGO') this.crearCodigo(zona);
    else this.crearFrase(zona);
  }

  static icono(tipo) {
    return { OPCION: 'check', CODIGO: 'codigo', FRASE: 'lapiz' }[tipo] || 'info';
  }

  // ------------------------------------------------------------ opción múltiple
  crearOpciones(zona) {
    this.elegida = null;
    this.ej.opciones.forEach((o, i) => {
      const b = crear(`<button class="opcion" type="button"><span class="letra">${'ABCD'[i] || i + 1}</span>
        <span class="crece">${enLinea(o.texto)}</span></button>`);
      b.dataset.indice = o.indice;
      b.onclick = () => {
        if (this.bloqueada) return;
        zona.querySelectorAll('.opcion').forEach((x) => x.classList.remove('elegida'));
        b.classList.add('elegida');
        this.elegida = String(o.indice);
        this.alCambiar();
      };
      zona.appendChild(b);
    });
  }

  // ------------------------------------------------------------ completar código
  crearCodigo(zona) {
    const editor = crear('<div class="editor"></div>');
    this.entradas = [];
    this.ej.lineas.forEach((partes, n) => {
      const fila = crear(`<div class="linea"><span class="num">${n + 1}</span></div>`);
      partes.forEach((p) => {
        if (p.texto !== undefined) {
          fila.appendChild(crear(`<span>${resaltarJava(p.texto)}</span>`));
        } else {
          const input = crear('<input class="hueco-codigo" autocomplete="off" spellcheck="false" autocapitalize="off">');
          input.style.width = `${Math.max(4, p.largo + 2)}ch`;
          input.maxLength = 60;
          input.setAttribute('aria-label', `Espacio ${p.hueco + 1}`);
          input.addEventListener('input', () => this.alCambiar());
          this.entradas[p.hueco] = input;
          fila.appendChild(input);
        }
      });
      editor.appendChild(fila);
    });
    zona.appendChild(editor);
    zona.appendChild(crear('<p class="texto-3 pequeno">Escribe en cada espacio. Las mayúsculas y los espacios importan como en Java.</p>'));
    setTimeout(() => this.entradas[0] && this.entradas[0].focus(), 50);
  }

  // ------------------------------------------------------------ completar frase
  crearFrase(zona) {
    this.huecos = [];
    this.llenos = [];
    const caja = crear('<div></div>');
    this.ej.lineas.forEach((partes) => {
      const fila = crear('<div class="frase"></div>');
      partes.forEach((p) => {
        if (p.texto !== undefined) {
          fila.appendChild(crear(`<span>${enLinea(p.texto)}</span>`));
        } else {
          const h = crear('<button type="button" class="hueco-frase">&nbsp;</button>');
          h.onclick = () => this.vaciar(p.hueco);
          this.huecos[p.hueco] = h;
          this.llenos[p.hueco] = null;
          fila.appendChild(h);
        }
      });
      caja.appendChild(fila);
    });
    zona.appendChild(caja);
    const banco = crear('<div class="banco"></div>');
    this.fichas = this.ej.banco.map((palabra) => {
      const f = crear(`<button type="button" class="ficha">${esc(palabra)}</button>`);
      f.dataset.palabra = palabra;
      f.onclick = () => this.poner(f);
      banco.appendChild(f);
      return f;
    });
    zona.appendChild(crear('<p class="texto-3 pequeno">Toca las palabras para ponerlas en los espacios. Toca un espacio para quitarla.</p>'));
    zona.appendChild(banco);
  }

  poner(ficha) {
    if (this.bloqueada || ficha.classList.contains('usada')) return;
    const libre = this.llenos.findIndex((x) => x === null);
    if (libre < 0) return;
    this.llenos[libre] = ficha;
    ficha.classList.add('usada');
    this.huecos[libre].textContent = ficha.dataset.palabra;
    this.huecos[libre].classList.add('lleno');
    this.alCambiar();
  }

  vaciar(i) {
    if (this.bloqueada || !this.llenos[i]) return;
    this.llenos[i].classList.remove('usada');
    this.llenos[i] = null;
    this.huecos[i].innerHTML = '&nbsp;';
    this.huecos[i].classList.remove('lleno');
    this.alCambiar();
  }

  // ------------------------------------------------------------ respuestas
  completa() {
    if (this.ej.tipo === 'OPCION') return this.elegida !== null;
    if (this.ej.tipo === 'CODIGO') return this.entradas.every((x) => x.value.trim() !== '');
    return this.llenos.every((x) => x !== null);
  }

  respuestas() {
    if (this.ej.tipo === 'OPCION') return this.elegida === null ? [] : [this.elegida];
    if (this.ej.tipo === 'CODIGO') return this.entradas.map((x) => x.value);
    return this.llenos.map((x) => (x ? x.dataset.palabra : ''));
  }

  bloquear() {
    this.bloqueada = true;
    this.el.querySelectorAll('button, input').forEach((x) => {
      if (x.tagName === 'INPUT') x.readOnly = true;
      else x.disabled = true;
    });
  }

  /** Pinta en verde o rojo lo que eligió el estudiante. */
  marcar(correcta, textoCorrecto) {
    this.bloquear();
    if (this.ej.tipo === 'OPCION') {
      this.el.querySelectorAll('.opcion').forEach((b) => {
        const texto = this.ej.opciones.find((o) => String(o.indice) === b.dataset.indice).texto;
        if (b.dataset.indice === this.elegida) b.classList.add(correcta ? 'correcta' : 'incorrecta');
        else if (!correcta && texto === textoCorrecto) b.classList.add('correcta');
        else b.classList.add('apagada');
      });
    } else if (this.ej.tipo === 'CODIGO') {
      this.entradas.forEach((x) => x.classList.add(correcta ? 'bien' : 'mal'));
    } else {
      this.huecos.forEach((h) => h.classList.add(correcta ? 'bien' : 'mal'));
    }
  }
}
