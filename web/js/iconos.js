'use strict';
/* Íconos vectoriales (SVG) dibujados en una cuadrícula de 24 x 24. No usan imágenes ni emojis. */
const Iconos = (() => {
  const relleno = (d) => `<path d="${d}" fill="currentColor" stroke="none"/>`;
  const punto = (cx, cy, r) => `<circle cx="${cx}" cy="${cy}" r="${r}" fill="currentColor" stroke="none"/>`;

  function estrella(cx, cy, rExt, rInt) {
    let d = '';
    for (let i = 0; i < 10; i++) {
      const r = i % 2 === 0 ? rExt : rInt;
      const a = -Math.PI / 2 + (i * Math.PI) / 5;
      d += `${i === 0 ? 'M' : 'L'}${(cx + Math.cos(a) * r).toFixed(2)} ${(cy + Math.sin(a) * r).toFixed(2)}`;
    }
    return `${d}Z`;
  }

  function destello(cx, cy, r) {
    const k = r * 0.28;
    return `M${cx} ${cy - r}L${cx + k} ${cy - k}L${cx + r} ${cy}L${cx + k} ${cy + k}L${cx} ${cy + r}`
      + `L${cx - k} ${cy + k}L${cx - r} ${cy}L${cx - k} ${cy - k}Z`;
  }

  const DIBUJOS = {
    inicio: '<path d="M3.5 11 12 4l8.5 7"/><path d="M6 9.5V20h12V9.5"/><path d="M10 20v-5.5h4V20"/>',
    camino: '<circle cx="6" cy="18" r="2.6"/><circle cx="18" cy="6" r="2.6"/><path d="M8.6 18C17 18 7 6 15.4 6"/>',
    libro: '<path d="M12 6.5C9.5 5 6 4.6 3 5.2v13.3c3-.6 6.5-.2 9 1.3"/><path d="M12 6.5c2.5-1.5 6-1.9 9-1.3v13.3c-3-.6-6.5-.2-9 1.3"/><path d="M12 6.5v13.3"/>',
    gato: '<path d="M4.6 10.5 5 3.8l4.5 3.4c1.7-.4 3.3-.4 5 0L19 3.8l.4 6.7c1.1 5.5-2.4 9.5-7.4 9.5s-8.5-4-7.4-9.5Z"/>'
      + punto(9.3, 12.5, 1.1) + punto(14.7, 12.5, 1.1) + relleno('M11 14.8h2l-1 1.2Z'),
    perfil: '<circle cx="12" cy="8" r="4"/><path d="M4 20.5C4 16.5 7.5 14 12 14s8 2.5 8 6.5"/>',
    salir: '<path d="M10 4H5.5Q4 4 4 5.5v13Q4 20 5.5 20H10"/><path d="m15 7.5 4.5 4.5-4.5 4.5"/><path d="M19.5 12h-10"/>',
    candado: '<rect x="5" y="10.5" width="14" height="10" rx="1.5"/><path d="M8 10.5v-3a4 4 0 0 1 8 0v3"/>' + punto(12, 15.5, 1.4),
    check: '<path d="m5 12.5 5 5L19.5 7" stroke-width="2.6"/>',
    estrella: relleno(estrella(12, 12.8, 10, 4.3)),
    corazon: relleno('M12 20.5C5 15.5 2.5 12 2.5 8.5 2.5 5.5 5 3.5 7.5 3.5c2 0 3.5 1.1 4.5 2.8 1-1.7 2.5-2.8 4.5-2.8 2.5 0 5 2 5 5 0 3.5-2.5 7-9.5 12Z'),
    burbujas: '<circle cx="9" cy="14.5" r="5.5"/><circle cx="17.2" cy="7.5" r="3.4"/><circle cx="18" cy="17.5" r="2.3"/>',
    pescado: '<path d="M2.5 12C5.5 7 12.5 6.5 16.5 12 12.5 17.5 5.5 17 2.5 12Z"/><path d="M16.5 12 21.5 8v8Z"/>' + punto(7.5, 11, 1.2),
    ovillo: '<circle cx="12" cy="12" r="8.5"/><path d="M4.6 9.5c5.4-.5 10.4 3.5 11.9 10.1"/><path d="M7.5 4.8c5 2.2 10 4.7 12.9 8.7"/><path d="M4 14.5c4-.5 6.5 2.5 7 5.9"/>',
    huella: '<g fill="currentColor" stroke="none"><ellipse cx="12" cy="15.6" rx="4.8" ry="4.3"/><ellipse cx="6.1" cy="9.7" rx="1.8" ry="2.3"/>'
      + '<ellipse cx="10" cy="6.4" rx="1.8" ry="2.3"/><ellipse cx="14" cy="6.4" rx="1.8" ry="2.3"/><ellipse cx="17.9" cy="9.7" rx="1.8" ry="2.3"/></g>',
    trofeo: '<path d="M7 4h10v5c0 3-2.2 5-5 5s-5-2-5-5Z"/><path d="M7 6H4.5c0 3.5 1 4.5 2.9 4.8"/><path d="M17 6h2.5c0 3.5-1 4.5-2.9 4.8"/><path d="M12 14v3.5"/><rect x="8" y="17.5" width="8" height="3" rx="1.5"/>',
    lapiz: '<path d="M4 20l1-4.5L15.5 5a2.1 2.1 0 0 1 3 0l.5.5a2.1 2.1 0 0 1 0 3L8.5 19Z"/><path d="m13.5 7 3.5 3.5"/>',
    birrete: '<path d="M2 9.5 12 5l10 4.5L12 14Z"/><path d="M6 11.5V16c3 2.5 9 2.5 12 0v-4.5"/><path d="M22 9.5V15"/>',
    derecha: '<path d="M5 12h14M13 6l6 6-6 6"/>',
    izquierda: '<path d="M19 12H5M11 6l-6 6 6 6"/>',
    ojo: '<path d="M2 12c3-5.5 17-5.5 20 0-3 5.5-17 5.5-20 0Z"/><circle cx="12" cy="12" r="3"/>',
    ojoTachado: '<path d="M2 12c3-5.5 17-5.5 20 0-3 5.5-17 5.5-20 0Z"/><circle cx="12" cy="12" r="3"/><path d="M4 4l16 16"/>',
    cerrar: '<path d="M6 6l12 12M18 6 6 18"/>',
    fuego: relleno('M12 2.5c1 4 6.5 6 6.5 12a6.5 6.5 0 0 1-13 0c0-3.5 2.5-5.5 3.7-8 1 2 1.6 3 2.4 3.5.8-2.5.6-5 .4-7.5Z'),
    rayo: relleno('M13 2.5 5 13.5h6l-1 8 9-12h-6Z'),
    reloj: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3.5 2"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5.5"/>' + punto(12, 7.8, 1.3),
    codigo: '<path d="M8.5 7 3.5 12l5 5M15.5 7l5 5-5 5M13.5 5l-3 14"/>',
    chispa: relleno(destello(12, 12, 10)),
    menu: '<path d="M4 6h16M4 12h16M4 18h16"/>',
  };

  function svg(nombre, tam = 20) {
    return `<svg class="ico" viewBox="0 0 24 24" width="${tam}" height="${tam}" fill="none" stroke="currentColor" `
      + `stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${DIBUJOS[nombre] || ''}</svg>`;
  }

  return { svg, destello };
})();
