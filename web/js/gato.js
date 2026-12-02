'use strict';
/* ==========================================================================
   El gato: se dibuja con formas vectoriales en un <canvas> (sin imágenes).
   Todo se dibuja en una cuadrícula de 200 x 200 que luego se escala.
   ========================================================================== */
const Gato = (() => {
  const TAU = Math.PI * 2;

  // ------------------------------------------------------------ colores
  const rgbDe = (hex) => [parseInt(hex.slice(1, 3), 16), parseInt(hex.slice(3, 5), 16), parseInt(hex.slice(5, 7), 16)];
  const css = (c, a = 1) => `rgba(${c[0]},${c[1]},${c[2]},${a})`;
  const mezclar = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * Math.max(0, Math.min(1, t))));
  const aclarar = (c, t) => mezclar(c, [255, 255, 255], t);
  const oscurecer = (c, t) => mezclar(c, [0, 0, 0], t);
  const lum = (c) => (0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]) / 255;
  const MORADO = [139, 92, 246];
  const AZUL = [79, 123, 255];

  // ------------------------------------------------------------ formas
  function elipse(ctx, x, y, w, h) {
    ctx.beginPath();
    ctx.ellipse(x + w / 2, y + h / 2, Math.abs(w / 2), Math.abs(h / 2), 0, 0, TAU);
  }
  function linea(ctx, x1, y1, x2, y2) {
    ctx.beginPath();
    ctx.moveTo(x1, y1);
    ctx.lineTo(x2, y2);
    ctx.stroke();
  }
  function destello(ctx, cx, cy, r) {
    const k = r * 0.28;
    ctx.beginPath();
    ctx.moveTo(cx, cy - r); ctx.lineTo(cx + k, cy - k); ctx.lineTo(cx + r, cy); ctx.lineTo(cx + k, cy + k);
    ctx.lineTo(cx, cy + r); ctx.lineTo(cx - k, cy + k); ctx.lineTo(cx - r, cy); ctx.lineTo(cx - k, cy - k);
    ctx.closePath();
  }
  function corazon(ctx, cx, cy, ancho) {
    const s = ancho / 19;
    ctx.beginPath();
    ctx.moveTo(cx, cy + 8.5 * s);
    ctx.bezierCurveTo(cx - 7 * s, cy + 3.5 * s, cx - 9.5 * s, cy, cx - 9.5 * s, cy - 3.5 * s);
    ctx.bezierCurveTo(cx - 9.5 * s, cy - 6.5 * s, cx - 7 * s, cy - 8.5 * s, cx - 4.5 * s, cy - 8.5 * s);
    ctx.bezierCurveTo(cx - 2.5 * s, cy - 8.5 * s, cx - s, cy - 7.4 * s, cx, cy - 5.7 * s);
    ctx.bezierCurveTo(cx + s, cy - 7.4 * s, cx + 2.5 * s, cy - 8.5 * s, cx + 4.5 * s, cy - 8.5 * s);
    ctx.bezierCurveTo(cx + 7 * s, cy - 8.5 * s, cx + 9.5 * s, cy - 6.5 * s, cx + 9.5 * s, cy - 3.5 * s);
    ctx.bezierCurveTo(cx + 9.5 * s, cy, cx + 7 * s, cy + 3.5 * s, cx, cy + 8.5 * s);
    ctx.closePath();
  }
  const rotarEn = (ctx, grados, x, y) => {
    ctx.translate(x, y);
    ctx.rotate((grados * Math.PI) / 180);
    ctx.translate(-x, -y);
  };

  function poseVacia() {
    return {
      expresion: 'NORMAL', cola: 0, respiracion: 0, salto: 0, inclinacion: 0, orejasCaidas: 0, orejaTic: 0,
      mirarX: 0, mirarY: 0, rubor: 0, masticar: 0, lagrimas: 0, suciedad: 0, espuma: 0,
    };
  }

  /** Dibuja el gato con la esquina superior izquierda en (x, y) y el tamaño indicado. */
  function dibujar(ctx, tipo, pose, x, y, tam) {
    ctx.save();
    ctx.translate(x, y);
    ctx.scale(tam / 200, tam / 200);
    pintar(ctx, tipo, Object.assign(poseVacia(), pose));
    ctx.restore();
  }

  function pintar(ctx, t, p) {
    const C = {};
    C.base = rgbDe(t.base);
    C.sec = rgbDe(t.secundario);
    C.extra = rgbDe(t.extra);
    C.ojos = rgbDe(t.ojos);
    C.patron = t.patron;
    C.oscuro = lum(C.base) < 0.28;
    C.contorno = C.oscuro ? [0x6a, 0x63, 0x90] : oscurecer(C.base, 0.45);
    const hocico = C.patron === 'BICOLOR' ? C.sec : (C.patron === 'PUNTAS' ? mezclar(C.base, C.sec, 0.7) : C.base);
    C.rasgos = lum(hocico) < 0.3 ? [0xf2, 0xee, 0xff] : [0x2a, 0x21, 0x40];
    C.rasgosOjos = C.oscuro ? [0xf2, 0xee, 0xff] : [0x2a, 0x21, 0x40];
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';

    // sombra
    const esc = 1 - Math.min(p.salto, 40) / 90;
    ctx.fillStyle = 'rgba(0,0,0,0.32)';
    elipse(ctx, 100 - 54 * esc, 184, 108 * esc, 13);
    ctx.fill();

    ctx.save();
    ctx.translate(0, -p.salto);
    cola(ctx, C, p);
    cuerpo(ctx, C, p);
    patas(ctx, C);
    ctx.save();
    rotarEn(ctx, p.inclinacion, 100, 130);
    orejas(ctx, C, p);
    cabeza(ctx, C, p);
    cara(ctx, C, p);
    ctx.restore();
    ctx.restore();
  }

  // ------------------------------------------------------------ cola
  function cola(ctx, C, p) {
    ctx.save();
    rotarEn(ctx, p.cola, 130, 172);
    const trazo = () => {
      ctx.beginPath();
      ctx.moveTo(126, 176);
      ctx.bezierCurveTo(168, 186, 188, 150, 170, 116);
    };
    trazo();
    ctx.lineWidth = 20;
    ctx.strokeStyle = css(C.contorno);
    ctx.stroke();
    const color = (C.patron === 'CALICO' || C.patron === 'PUNTAS') ? C.sec : C.base;
    ctx.lineWidth = 14.5;
    ctx.strokeStyle = css(color);
    ctx.stroke();
    if (C.patron === 'ATIGRADO') {
      ctx.save();
      ctx.lineCap = 'butt';
      ctx.setLineDash([5, 9]);
      ctx.lineDashOffset = 6;
      ctx.strokeStyle = css(C.sec);
      trazo();
      ctx.stroke();
      ctx.restore();
    } else if (C.patron === 'BICOLOR' || C.patron === 'GALAXIA') {
      ctx.fillStyle = css(C.patron === 'BICOLOR' ? C.sec : aclarar(C.base, 0.35));
      elipse(ctx, 163, 109, 14, 14);
      ctx.fill();
    }
    ctx.restore();
  }

  // ------------------------------------------------------------ cuerpo
  function cuerpo(ctx, C, p) {
    ctx.save();
    ctx.translate(100, 190);
    ctx.scale(1 + 0.01 * p.respiracion, 1 + 0.02 * p.respiracion);
    ctx.translate(-100, -190);
    const g = ctx.createLinearGradient(70, 110, 130, 190);
    g.addColorStop(0, css(aclarar(C.base, 0.1)));
    g.addColorStop(1, css(oscurecer(C.base, 0.06)));
    elipse(ctx, 52, 104, 96, 86);
    ctx.fillStyle = g;
    ctx.fill();
    ctx.save();
    elipse(ctx, 52, 104, 96, 86);
    ctx.clip();
    patronCuerpo(ctx, C);
    suciedad(ctx, p, [[62, 150, 16, 10], [116, 166, 13, 8], [126, 130, 11, 7]]);
    ctx.restore();
    elipse(ctx, 52, 104, 96, 86);
    ctx.lineWidth = 3;
    ctx.strokeStyle = css(C.contorno);
    ctx.stroke();
    ctx.restore();
  }

  function manchas(ctx, color, lista) {
    ctx.fillStyle = css(color);
    for (const [x, y, r] of lista) {
      elipse(ctx, x - r, y - r, r * 2, r * 2);
      ctx.fill();
    }
  }

  function patronCuerpo(ctx, C) {
    switch (C.patron) {
      case 'LISO':
        ctx.fillStyle = css(aclarar(C.base, 0.2), 0.6);
        elipse(ctx, 76, 126, 48, 56); ctx.fill();
        break;
      case 'ATIGRADO':
        ctx.strokeStyle = css(C.sec);
        ctx.lineWidth = 5;
        for (let i = 0; i < 3; i++) {
          const y = 124 + i * 18;
          ctx.beginPath(); ctx.moveTo(48, y); ctx.quadraticCurveTo(62, y + 6, 72, y - 3); ctx.stroke();
          ctx.beginPath(); ctx.moveTo(152, y); ctx.quadraticCurveTo(138, y + 6, 128, y - 3); ctx.stroke();
        }
        ctx.fillStyle = css(aclarar(C.base, 0.25), 0.55);
        elipse(ctx, 80, 130, 40, 50); ctx.fill();
        break;
      case 'BICOLOR':
        ctx.fillStyle = css(C.sec);
        elipse(ctx, 74, 114, 52, 70); ctx.fill();
        break;
      case 'CALICO':
        ctx.fillStyle = css(C.sec); elipse(ctx, 44, 118, 42, 38); ctx.fill();
        ctx.fillStyle = css(C.extra); elipse(ctx, 118, 140, 40, 34); ctx.fill();
        ctx.fillStyle = css(C.sec); elipse(ctx, 128, 112, 22, 18); ctx.fill();
        break;
      case 'PUNTAS': {
        const g = ctx.createLinearGradient(100, 150, 100, 192);
        g.addColorStop(0, css(C.sec, 0));
        g.addColorStop(1, css(C.sec, 0.47));
        ctx.fillStyle = g;
        ctx.fillRect(40, 100, 120, 100);
        break;
      }
      case 'MANCHAS':
        manchas(ctx, C.sec, [[70, 135, 7], [122, 128, 6], [112, 162, 8], [78, 168, 6], [134, 152, 5]]);
        break;
      case 'GALAXIA': {
        const g = ctx.createLinearGradient(60, 110, 140, 190);
        g.addColorStop(0, css(C.base));
        g.addColorStop(1, css(mezclar(C.base, AZUL, 0.45)));
        ctx.fillStyle = g;
        ctx.fillRect(40, 100, 120, 100);
        ctx.fillStyle = css(C.sec);
        [[72, 140, 6], [124, 132, 5], [110, 168, 4], [86, 166, 3.5]].forEach(([x, y, r]) => { destello(ctx, x, y, r); ctx.fill(); });
        elipse(ctx, 95, 128, 3, 3); ctx.fill();
        elipse(ctx, 130, 160, 2.5, 2.5); ctx.fill();
        break;
      }
      default:
    }
  }

  function patas(ctx, C) {
    const color = (C.patron === 'BICOLOR' || C.patron === 'PUNTAS') ? C.sec : C.base;
    for (const cx of [80, 120]) {
      elipse(ctx, cx - 15, 176, 30, 17);
      ctx.fillStyle = css(color);
      ctx.fill();
      ctx.lineWidth = 2.6;
      ctx.strokeStyle = css(C.contorno);
      ctx.stroke();
      ctx.lineWidth = 1.6;
      ctx.strokeStyle = css(C.contorno, 0.8);
      linea(ctx, cx - 4.5, 186, cx - 4.5, 191);
      linea(ctx, cx + 4.5, 186, cx + 4.5, 191);
    }
  }

  // ------------------------------------------------------------ orejas
  function orejas(ctx, C, p) {
    let izq = C.base;
    let der = C.base;
    if (C.patron === 'CALICO') { izq = C.sec; der = C.extra; } else if (C.patron === 'PUNTAS') { izq = C.sec; der = C.sec; }
    oreja(ctx, C, izq, p.orejasCaidas * -32 - p.orejaTic);
    ctx.save();
    ctx.translate(200, 0);
    ctx.scale(-1, 1);
    oreja(ctx, C, der, p.orejasCaidas * -32);
    ctx.restore();
  }

  function oreja(ctx, C, color, angulo) {
    ctx.save();
    rotarEn(ctx, angulo, 66, 54);
    ctx.beginPath();
    ctx.moveTo(42, 72); ctx.lineTo(46, 24); ctx.quadraticCurveTo(48, 10, 60, 17); ctx.lineTo(94, 42); ctx.closePath();
    ctx.fillStyle = css(color);
    ctx.fill();
    ctx.lineWidth = 3;
    ctx.strokeStyle = css(C.contorno);
    ctx.stroke();
    let interior = C.oscuro ? [0xc9, 0x7a, 0x95] : [0xff, 0xb4, 0xc8];
    if (C.patron === 'PUNTAS') interior = mezclar(C.sec, [0xff, 0xb4, 0xc8], 0.35);
    ctx.beginPath();
    ctx.moveTo(53, 58); ctx.lineTo(55, 30); ctx.quadraticCurveTo(56, 23, 62, 27); ctx.lineTo(82, 43); ctx.closePath();
    ctx.fillStyle = css(interior);
    ctx.fill();
    ctx.restore();
  }

  // ------------------------------------------------------------ cabeza
  function cabeza(ctx, C, p) {
    const g = ctx.createLinearGradient(60, 36, 140, 140);
    g.addColorStop(0, css(aclarar(C.base, 0.12)));
    g.addColorStop(1, css(C.base));
    elipse(ctx, 34, 30, 132, 110);
    ctx.fillStyle = g;
    ctx.fill();
    ctx.save();
    elipse(ctx, 34, 30, 132, 110);
    ctx.clip();
    patronCabeza(ctx, C);
    suciedad(ctx, p, [[124, 52, 15, 9], [52, 70, 10, 6]]);
    ctx.restore();
    elipse(ctx, 34, 30, 132, 110);
    ctx.lineWidth = 3;
    ctx.strokeStyle = css(C.contorno);
    ctx.stroke();
    if (p.espuma > 0.01) espuma(ctx, p);
  }

  function patronCabeza(ctx, C) {
    switch (C.patron) {
      case 'LISO':
        ctx.fillStyle = css(aclarar(C.base, 0.18), 0.6);
        elipse(ctx, 70, 92, 60, 40); ctx.fill();
        break;
      case 'ATIGRADO':
        ctx.strokeStyle = css(C.sec);
        ctx.lineWidth = 5;
        linea(ctx, 88, 38, 91, 56); linea(ctx, 100, 34, 100, 54); linea(ctx, 112, 38, 109, 56);
        ctx.lineWidth = 4;
        linea(ctx, 34, 84, 50, 88); linea(ctx, 36, 96, 50, 97); linea(ctx, 166, 84, 150, 88); linea(ctx, 164, 96, 150, 97);
        ctx.fillStyle = css(aclarar(C.base, 0.28), 0.6);
        elipse(ctx, 70, 94, 60, 38); ctx.fill();
        break;
      case 'BICOLOR':
        ctx.fillStyle = css(C.sec);
        elipse(ctx, 62, 94, 76, 52); ctx.fill();
        ctx.beginPath();
        ctx.moveTo(100, 50); ctx.bezierCurveTo(93, 68, 88, 88, 82, 100); ctx.lineTo(118, 100);
        ctx.bezierCurveTo(112, 88, 107, 68, 100, 50); ctx.closePath(); ctx.fill();
        break;
      case 'CALICO':
        ctx.fillStyle = css(C.sec); elipse(ctx, 22, 16, 74, 64); ctx.fill();
        ctx.fillStyle = css(C.extra); elipse(ctx, 116, 26, 64, 56); ctx.fill();
        break;
      case 'PUNTAS': {
        const g = ctx.createRadialGradient(100, 104, 0, 100, 104, 46);
        g.addColorStop(0.2, css(C.sec, 0.92));
        g.addColorStop(1, css(C.sec, 0));
        ctx.fillStyle = g;
        elipse(ctx, 46, 58, 108, 86); ctx.fill();
        break;
      }
      case 'MANCHAS':
        manchas(ctx, C.sec, [[58, 54, 7], [142, 62, 6], [122, 42, 4.5], [150, 104, 4]]);
        break;
      case 'GALAXIA': {
        const g = ctx.createLinearGradient(50, 30, 150, 140);
        g.addColorStop(0, css(aclarar(C.base, 0.1)));
        g.addColorStop(1, css(mezclar(C.base, AZUL, 0.4)));
        ctx.fillStyle = g;
        ctx.fillRect(30, 26, 140, 120);
        ctx.fillStyle = css(C.sec);
        [[58, 56, 6], [140, 52, 4.5], [120, 40, 3.5]].forEach(([x, y, r]) => { destello(ctx, x, y, r); ctx.fill(); });
        elipse(ctx, 80, 44, 3, 3); ctx.fill();
        elipse(ctx, 150, 78, 2.5, 2.5); ctx.fill();
        ctx.fillStyle = css(aclarar(C.base, 0.35), 0.47);
        elipse(ctx, 70, 94, 60, 38); ctx.fill();
        break;
      }
      default:
    }
  }

  function suciedad(ctx, p, lista) {
    if (p.suciedad <= 0.01) return;
    ctx.fillStyle = `rgba(110,84,60,${0.47 * p.suciedad})`;
    for (const [x, y, w, h] of lista) {
      elipse(ctx, x, y, w, h); ctx.fill();
      elipse(ctx, x + w * 0.6, y + h * 0.5, w * 0.5, h * 0.6); ctx.fill();
    }
  }

  function espuma(ctx, p) {
    const a = 0.92 * Math.min(1, p.espuma);
    for (const [x, y, r] of [[68, 40, 11], [86, 30, 13], [105, 27, 14], [124, 31, 12], [140, 42, 10], [56, 54, 8], [150, 56, 7]]) {
      elipse(ctx, x - r, y - r, r * 2, r * 2);
      ctx.fillStyle = `rgba(255,255,255,${a})`;
      ctx.fill();
      ctx.lineWidth = 1.4;
      ctx.strokeStyle = `rgba(170,210,255,${a / 2})`;
      ctx.stroke();
    }
  }

  // ------------------------------------------------------------ cara
  function cara(ctx, C, p) {
    const e = p.expresion;
    const triste = e === 'TRISTE' || e === 'LLORANDO';
    ojo(ctx, C, p, 75, 87);
    ojo(ctx, C, p, 125, 87);
    if (triste || e === 'PREOCUPADO') {
      ctx.strokeStyle = css(C.rasgosOjos);
      ctx.lineWidth = 3;
      linea(ctx, 63, 70, 85, 64);
      linea(ctx, 137, 70, 115, 64);
    }
    if (p.rubor > 0.01) {
      ctx.fillStyle = `rgba(255,127,168,${(60 + 110 * p.rubor) / 255})`;
      elipse(ctx, 51, 99, 22, 12); ctx.fill();
      elipse(ctx, 127, 99, 22, 12); ctx.fill();
    }
    ctx.strokeStyle = css(C.rasgos, 0.6);
    ctx.lineWidth = 1.8;
    linea(ctx, 62, 104, 35, 97); linea(ctx, 62, 109, 32, 109); linea(ctx, 62, 114, 35, 120);
    linea(ctx, 138, 104, 165, 97); linea(ctx, 138, 109, 168, 109); linea(ctx, 138, 114, 165, 120);
    // nariz
    ctx.beginPath();
    ctx.moveTo(94, 101); ctx.quadraticCurveTo(100, 98, 106, 101); ctx.quadraticCurveTo(104, 107, 100, 108);
    ctx.quadraticCurveTo(96, 107, 94, 101); ctx.closePath();
    ctx.fillStyle = '#ff8fb0';
    ctx.fill();
    ctx.lineWidth = 1.4;
    ctx.strokeStyle = css(oscurecer([255, 143, 176], 0.35));
    ctx.stroke();
    boca(ctx, C, p);
    if (e === 'LLORANDO') {
      lagrima(ctx, 66, 100 + p.lagrimas * 26, 1 - p.lagrimas);
      const f = (p.lagrimas + 0.5) % 1;
      lagrima(ctx, 134, 100 + f * 26, 1 - f);
    }
  }

  function ojo(ctx, C, p, cx, cy) {
    const e = p.expresion;
    if (e === 'FELIZ' || e === 'RADIANTE' || e === 'COMIENDO') {
      ctx.beginPath(); ctx.moveTo(cx - 11, cy + 3); ctx.quadraticCurveTo(cx, cy - 12, cx + 11, cy + 3);
      ctx.strokeStyle = css(C.rasgosOjos); ctx.lineWidth = 4; ctx.stroke();
      return;
    }
    if (e === 'DORMIDO' || e === 'PARPADEO') {
      ctx.beginPath(); ctx.moveTo(cx - 11, cy); ctx.quadraticCurveTo(cx, cy + 7, cx + 11, cy);
      ctx.strokeStyle = css(C.rasgosOjos); ctx.lineWidth = 4; ctx.stroke();
      return;
    }
    const sorpresa = e === 'SORPRENDIDO';
    const triste = e === 'TRISTE' || e === 'LLORANDO';
    const ancho = sorpresa ? 29 : 26;
    const alto = sorpresa ? 32 : (triste ? 25 : 30);
    const oy = cy - alto / 2 + (triste ? 2 : 0);
    elipse(ctx, cx - ancho / 2, oy, ancho, alto);
    ctx.fillStyle = '#1b1530';
    ctx.fill();
    ctx.save();
    elipse(ctx, cx - ancho / 2, oy, ancho, alto);
    ctx.clip();
    const ix = cx + p.mirarX * 2.8;
    const iy = cy + p.mirarY * 3.2 + (triste ? 2 : 0);
    const g = ctx.createLinearGradient(ix, iy - 12, ix, iy + 12);
    g.addColorStop(0, css(aclarar(C.ojos, 0.3)));
    g.addColorStop(1, css(oscurecer(C.ojos, 0.2)));
    ctx.fillStyle = g;
    elipse(ctx, ix - 10, iy - 12, 20, 24); ctx.fill();
    const pw = sorpresa ? 7 : 9;
    const ph = sorpresa ? 8 : 16;
    ctx.fillStyle = '#120e22';
    elipse(ctx, ix - pw / 2, iy - ph / 2, pw, ph); ctx.fill();
    ctx.fillStyle = '#ffffff';
    elipse(ctx, ix - 7.5, iy - 10.5, 8.5, 8.5); ctx.fill();
    elipse(ctx, ix + 2.5, iy + 4, 3.6, 3.6); ctx.fill();
    ctx.restore();
    elipse(ctx, cx - ancho / 2, oy, ancho, alto);
    ctx.strokeStyle = C.oscuro ? '#0c0a16' : css(oscurecer(C.contorno, 0.3));
    ctx.lineWidth = 2;
    ctx.stroke();
  }

  function boca(ctx, C, p) {
    ctx.strokeStyle = css(C.rasgos);
    ctx.lineWidth = 2.6;
    const w = () => {
      ctx.beginPath();
      ctx.moveTo(100, 108); ctx.lineTo(100, 111);
      ctx.moveTo(100, 111); ctx.quadraticCurveTo(96, 118, 90, 113);
      ctx.moveTo(100, 111); ctx.quadraticCurveTo(104, 118, 110, 113);
      ctx.stroke();
    };
    const abierta = (a) => {
      const forma = () => {
        ctx.beginPath();
        ctx.moveTo(89, 110); ctx.quadraticCurveTo(100, 113, 111, 110);
        ctx.quadraticCurveTo(108, 110 + 16 * a, 100, 111 + 17 * a);
        ctx.quadraticCurveTo(92, 110 + 16 * a, 89, 110); ctx.closePath();
      };
      forma(); ctx.fillStyle = '#5a1730'; ctx.fill();
      ctx.save(); forma(); ctx.clip();
      ctx.fillStyle = '#ff7fa3'; elipse(ctx, 93.5, 110 + 9 * a, 13, 10); ctx.fill();
      ctx.restore();
      forma(); ctx.stroke();
    };
    switch (p.expresion) {
      case 'RADIANTE': abierta(1); break;
      case 'COMIENDO': if (p.masticar > 0.5) abierta(0.55); else w(); break;
      case 'TRISTE':
      case 'LLORANDO':
        ctx.beginPath(); ctx.moveTo(91, 118); ctx.quadraticCurveTo(100, 110, 109, 118); ctx.stroke();
        break;
      case 'SORPRENDIDO':
        elipse(ctx, 95.5, 111, 9, 10); ctx.fillStyle = '#5a1730'; ctx.fill(); ctx.stroke();
        break;
      case 'PREOCUPADO':
        ctx.beginPath(); ctx.moveTo(91, 116); ctx.quadraticCurveTo(95.5, 112, 100, 116);
        ctx.quadraticCurveTo(104.5, 120, 109, 116); ctx.stroke();
        break;
      default: w();
    }
  }

  function lagrima(ctx, x, y, alfa) {
    ctx.beginPath();
    ctx.moveTo(x, y - 6); ctx.quadraticCurveTo(x + 5, y + 1, x, y + 5); ctx.quadraticCurveTo(x - 5, y + 1, x, y - 6);
    ctx.closePath();
    ctx.fillStyle = `rgba(124,196,255,${0.9 * Math.max(0, Math.min(1, alfa))})`;
    ctx.fill();
  }

  /** Fondo del cuarto del gato (pantalla "Mi gato"). */
  function cuarto(ctx, w, h) {
    let g = ctx.createLinearGradient(0, 0, 0, h);
    g.addColorStop(0, '#1e1840'); g.addColorStop(1, '#161230');
    ctx.fillStyle = g; ctx.fillRect(0, 0, w, h);
    const piso = h * 0.74;
    g = ctx.createLinearGradient(0, piso, 0, h);
    g.addColorStop(0, '#231c49'); g.addColorStop(1, '#120f26');
    ctx.fillStyle = g; ctx.fillRect(0, piso, w, h - piso);
    ctx.strokeStyle = '#2f2763'; ctx.lineWidth = 2; linea(ctx, 0, piso, w, piso);
    const vx = w * 0.08; const vy = h * 0.09; const vw = Math.min(150, w * 0.22); const vh = vw * 0.85;
    g = ctx.createLinearGradient(0, vy, 0, vy + vh);
    g.addColorStop(0, '#0b1030'); g.addColorStop(1, '#22307a');
    ctx.fillStyle = g;
    ctx.beginPath(); ctx.roundRect(vx, vy, vw, vh, 14); ctx.fill();
    ctx.fillStyle = '#fff3c4'; elipse(ctx, vx + vw * 0.58, vy + vh * 0.16, vw * 0.22, vw * 0.22); ctx.fill();
    ctx.fillStyle = '#0b1030'; elipse(ctx, vx + vw * 0.64, vy + vh * 0.12, vw * 0.2, vw * 0.2); ctx.fill();
    ctx.fillStyle = 'rgba(255,255,255,.8)';
    [[0.18, 0.25], [0.35, 0.55], [0.22, 0.75], [0.5, 0.3], [0.8, 0.7]].forEach(([a, b]) => { destello(ctx, vx + vw * a, vy + vh * b, 3); ctx.fill(); });
    ctx.strokeStyle = '#3a3170'; ctx.lineWidth = 5;
    ctx.beginPath(); ctx.roundRect(vx, vy, vw, vh, 14); ctx.stroke();
    linea(ctx, vx + vw / 2, vy, vx + vw / 2, vy + vh); linea(ctx, vx, vy + vh / 2, vx + vw, vy + vh / 2);
    const ax = w * 0.5; const ay = piso + (h - piso) * 0.45;
    g = ctx.createRadialGradient(ax, ay, 0, ax, ay, w * 0.3);
    g.addColorStop(0, 'rgba(139,92,246,.43)'); g.addColorStop(1, 'rgba(139,92,246,.04)');
    ctx.fillStyle = g; elipse(ctx, ax - w * 0.3, ay - (h - piso) * 0.42, w * 0.6, (h - piso) * 0.84); ctx.fill();
    const px = w * 0.88; const py = piso + 4;
    ctx.fillStyle = '#2d6a4f';
    for (let i = -2; i <= 2; i++) {
      ctx.beginPath(); ctx.moveTo(px, py - 34);
      ctx.quadraticCurveTo(px + i * 16, py - 80 + Math.abs(i) * 6, px + i * 22, py - 70 + Math.abs(i) * 12);
      ctx.quadraticCurveTo(px + i * 6, py - 52, px, py - 34); ctx.fill();
    }
    ctx.fillStyle = '#7c3aed';
    ctx.beginPath(); ctx.moveTo(px - 22, py - 38); ctx.lineTo(px + 22, py - 38); ctx.lineTo(px + 16, py); ctx.lineTo(px - 16, py);
    ctx.closePath(); ctx.fill();
  }

  return { dibujar, poseVacia, destello, corazon, elipse, cuarto, css, MORADO };
})();

/* ==========================================================================
   Gato animado: respira, mueve la cola, parpadea, sigue el mouse con la mirada
   y reacciona (salta, ronronea, se baña, come, juega, celebra o se preocupa).
   ========================================================================== */
class GatoAnimado {
  constructor(lienzo, tipo, obtenerEstado, opciones = {}) {
    this.lienzo = lienzo;
    this.ctx = lienzo.getContext('2d');
    this.tipo = tipo;
    this.obtenerEstado = obtenerEstado;
    this.op = Object.assign({ resplandor: true, necesidades: true, cuarto: false, alClic: null }, opciones);
    this.t = 0;
    this.particulas = [];
    this.reaccion = null;
    this.reaccionInicio = 0;
    this.reaccionDuracion = 0;
    this.proximoParpadeo = 2.5;
    this.finParpadeo = -1;
    this.proximoTic = 4;
    this.finTic = -1;
    this.dormido = false;
    this.mouse = null;
    this.vivo = true;
    this.anterior = performance.now();
    lienzo.addEventListener('mousemove', (e) => {
      const r = lienzo.getBoundingClientRect();
      this.mouse = { x: ((e.clientX - r.left - this.ox) * 200) / this.tam, y: ((e.clientY - r.top - this.oy) * 200) / this.tam };
    });
    lienzo.addEventListener('mouseleave', () => { this.mouse = null; });
    if (this.op.alClic) lienzo.addEventListener('click', this.op.alClic);
    this.cuadro = this.cuadro.bind(this);
    requestAnimationFrame(this.cuadro);
  }

  setTipo(tipo) { this.tipo = tipo; }
  setDormido(d) { this.dormido = d; }
  destruir() { this.vivo = false; }

  reaccionar(r) {
    this.reaccion = r;
    this.reaccionInicio = this.t;
    this.dormido = false;
    this.reaccionDuracion = { FELIZ: 1.3, SALUDO: 1.3, ACARICIAR: 1.4, BANO: 2.8, COMER: 2.4, JUGAR: 2.8, CELEBRAR: 3, ANIMO: 2 }[r] || 1.5;
    const P = GatoAnimado.Particula;
    const azar = Math.random;
    if (r === 'FELIZ' || r === 'SALUDO') {
      for (let i = 0; i < 5; i++) this.particulas.push(P.corazon(100 + (azar() - 0.5) * 90, 50 + azar() * 30));
      for (let i = 0; i < 6; i++) this.particulas.push(P.estrella(30 + azar() * 140, 30 + azar() * 120));
    } else if (r === 'ACARICIAR') {
      for (let i = 0; i < 4; i++) this.particulas.push(P.corazon(100 + (azar() - 0.5) * 70, 40 + azar() * 20));
    } else if (r === 'CELEBRAR') {
      for (let i = 0; i < 40; i++) this.particulas.push(P.confeti(100 + (azar() - 0.5) * 60, 60));
      for (let i = 0; i < 8; i++) this.particulas.push(P.estrella(20 + azar() * 160, 20 + azar() * 140));
    } else if (r === 'BANO') {
      for (let i = 0; i < 10; i++) this.particulas.push(P.burbuja(40 + azar() * 120, 60 + azar() * 120));
    } else if (r === 'ANIMO') {
      this.particulas.push(P.sudor(150, 52));
    }
  }

  cuadro(ahora) {
    if (!this.vivo || !this.lienzo.isConnected) return;
    const dt = Math.min(0.1, (ahora - this.anterior) / 1000);
    this.anterior = ahora;
    this.t += dt;
    this.actualizar(dt);
    this.pintar();
    requestAnimationFrame(this.cuadro);
  }

  actualizar(dt) {
    const P = GatoAnimado.Particula;
    this.particulas = this.particulas.filter((p) => { p.actualizar(dt); return !p.muerta(); });
    if (this.reaccion && this.t - this.reaccionInicio > this.reaccionDuracion) this.reaccion = null;
    if (this.dormido && !this.reaccion && Math.random() < dt * 0.9) this.particulas.push(P.zzz(140, 48));
    if (this.reaccion === 'BANO') {
      if (Math.random() < dt * 10) this.particulas.push(P.burbuja(40 + Math.random() * 120, 80 + Math.random() * 100));
      if (Math.random() < dt * 25) this.particulas.push(P.gota(45 + Math.random() * 110, -5));
    }
    if (this.reaccion === 'COMER' && Math.random() < dt * 6) this.particulas.push(P.migaja(92 + Math.random() * 16, 118));
    if (this.reaccion === 'ACARICIAR' && Math.random() < dt * 4) this.particulas.push(P.corazon(100 + (Math.random() - 0.5) * 70, 40));
    if (this.t > this.proximoParpadeo) { this.finParpadeo = this.t + 0.14; this.proximoParpadeo = this.t + 2.5 + Math.random() * 3.5; }
    if (this.t > this.proximoTic) { this.finTic = this.t + 0.3; this.proximoTic = this.t + 4 + Math.random() * 6; }
  }

  pose() {
    const lim = (v, a, b) => Math.max(a, Math.min(b, v));
    const saltos = (rt, n, per, alt) => (rt > n * per ? 0 : Math.abs(Math.sin((rt / per) * Math.PI)) * alt);
    const p = Gato.poseVacia();
    const m = this.obtenerEstado ? this.obtenerEstado() : null;
    const vida = m ? m.vida : 80;
    const t = this.t;
    p.respiracion = Math.sin((t * 2 * Math.PI) / 3.2);
    p.cola = Math.sin((t * 2 * Math.PI) / 2.6) * 14;
    if (vida >= 65) { p.rubor = vida >= 85 ? 0.45 : 0.2; } else if (vida >= 40) { /* tranquilo */ } else if (vida >= 20) {
      p.expresion = 'TRISTE'; p.orejasCaidas = 0.55; p.mirarY = 0.5; p.cola *= 0.4;
    } else {
      p.expresion = 'LLORANDO'; p.orejasCaidas = 0.9; p.mirarY = 0.6; p.cola *= 0.25; p.lagrimas = (t * 0.6) % 1;
    }
    if (m) p.suciedad = lim((40 - m.limpieza) / 40, 0, 1);
    if (this.mouse) {
      p.mirarX = lim((this.mouse.x - 100) / 60, -1, 1);
      p.mirarY = lim((this.mouse.y - 87) / 60, -1, 1);
    } else if (p.expresion === 'NORMAL') {
      p.mirarX = Math.sin(t * 0.45) * 0.5;
    }
    if (t < this.finParpadeo && (p.expresion === 'NORMAL' || p.expresion === 'TRISTE')) p.expresion = 'PARPADEO';
    if (t < this.finTic) p.orejaTic = 14 * Math.sin(((this.finTic - t) / 0.3) * Math.PI);
    if (this.dormido && !this.reaccion) {
      p.expresion = 'DORMIDO'; p.respiracion = Math.sin((t * 2 * Math.PI) / 4.5) * 1.6; p.cola *= 0.2; p.inclinacion = 6; p.lagrimas = 0;
    }
    if (this.reaccion) {
      const rt = t - this.reaccionInicio;
      const f = rt / this.reaccionDuracion;
      p.lagrimas = 0;
      p.orejasCaidas = 0;
      switch (this.reaccion) {
        case 'FELIZ': case 'SALUDO':
          p.expresion = 'RADIANTE'; p.rubor = 1; p.salto = saltos(rt, 2, 0.45, 22); p.cola = Math.sin(t * 10) * 20; break;
        case 'ACARICIAR':
          p.expresion = 'FELIZ'; p.rubor = 1; p.inclinacion = Math.sin(rt * 6) * 8; p.orejasCaidas = 0.25; break;
        case 'BANO':
          p.expresion = rt < 0.6 ? 'SORPRENDIDO' : 'FELIZ';
          p.espuma = f < 0.8 ? Math.min(1, rt * 3) : (1 - f) / 0.2;
          p.suciedad = Math.max(0, p.suciedad * (1 - f * 2)); p.inclinacion = Math.sin(rt * 9) * 4; break;
        case 'COMER':
          p.expresion = 'COMIENDO'; p.masticar = (Math.sin(rt * 14) + 1) / 2; p.mirarY = 0.6; p.inclinacion = 4; p.rubor = 0.5; break;
        case 'JUGAR':
          p.expresion = (rt % 0.9) < 0.5 ? 'RADIANTE' : 'NORMAL'; p.mirarX = Math.sin(rt * 4); p.mirarY = 0.4;
          p.salto = saltos(rt, 3, 0.5, 16); p.cola = Math.sin(t * 12) * 22; break;
        case 'CELEBRAR':
          p.expresion = 'RADIANTE'; p.rubor = 1; p.salto = saltos(rt, 4, 0.55, 30); p.cola = Math.sin(t * 12) * 24; break;
        case 'ANIMO':
          p.expresion = rt < 0.7 ? 'SORPRENDIDO' : 'PREOCUPADO'; p.orejasCaidas = 0.35; p.mirarY = 0.3; break;
        default:
      }
    }
    return p;
  }

  pintar() {
    const lienzo = this.lienzo;
    const dpr = window.devicePixelRatio || 1;
    const w = lienzo.clientWidth;
    const h = lienzo.clientHeight;
    if (!w || !h) return;
    if (lienzo.width !== Math.round(w * dpr) || lienzo.height !== Math.round(h * dpr)) {
      lienzo.width = Math.round(w * dpr);
      lienzo.height = Math.round(h * dpr);
    }
    const ctx = this.ctx;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, w, h);
    if (this.op.cuarto) Gato.cuarto(ctx, w, h);
    if (this.op.cuarto) {
      this.tam = Math.min(w * 0.7, h * 0.62);
      this.ox = (w - this.tam) / 2;
      this.oy = h * 0.74 + (h - h * 0.74) * 0.45 - this.tam * 0.94;
    } else {
      this.tam = Math.min(w, h) * 0.9;
      this.ox = (w - this.tam) / 2;
      this.oy = (h - this.tam) / 2 + this.tam * 0.05;
    }
    if (this.op.resplandor) {
      const r = this.tam * 0.58;
      const g = ctx.createRadialGradient(w / 2, this.oy + this.tam * 0.55, 0, w / 2, this.oy + this.tam * 0.55, r);
      g.addColorStop(0, 'rgba(139,92,246,.3)');
      g.addColorStop(1, 'rgba(139,92,246,0)');
      ctx.fillStyle = g;
      ctx.fillRect(0, 0, w, h);
    }
    if (!this.tipo) return;
    Gato.dibujar(ctx, this.tipo, this.pose(), this.ox, this.oy, this.tam);
    ctx.save();
    ctx.translate(this.ox, this.oy);
    ctx.scale(this.tam / 200, this.tam / 200);
    this.accesorios(ctx);
    this.particulas.forEach((p) => p.dibujar(ctx));
    if (!this.reaccion && !this.dormido && this.op.necesidades) this.necesidades(ctx);
    ctx.restore();
  }

  accesorios(ctx) {
    const rt = this.t - this.reaccionInicio;
    if (this.reaccion === 'COMER') {
      const f = rt / this.reaccionDuracion;
      ctx.beginPath();
      ctx.moveTo(64, 180); ctx.lineTo(136, 180); ctx.quadraticCurveTo(132, 197, 117, 198); ctx.lineTo(83, 198);
      ctx.quadraticCurveTo(68, 197, 64, 180); ctx.closePath();
      const g = ctx.createLinearGradient(64, 180, 136, 198);
      g.addColorStop(0, '#8b5cf6'); g.addColorStop(1, '#4f7bff');
      ctx.fillStyle = g; ctx.fill();
      ctx.fillStyle = '#b9a4ff'; Gato.elipse(ctx, 64, 175, 72, 10); ctx.fill();
      ctx.fillStyle = '#a0663a';
      const n = Math.round(7 * (1 - f));
      for (let i = 0; i < n; i++) { Gato.elipse(ctx, 74 + i * 8, 172 + (i % 2) * 3, 8, 6); ctx.fill(); }
    } else if (this.reaccion === 'JUGAR') {
      const bx = 100 + Math.sin(rt * 4) * 72;
      const by = 172 - Math.abs(Math.sin(rt * 8)) * 22;
      Gato.elipse(ctx, bx - 13, by - 13, 26, 26);
      ctx.fillStyle = '#f472b6'; ctx.fill();
      ctx.strokeStyle = '#ab507f'; ctx.lineWidth = 1.8; ctx.stroke();
      ctx.beginPath(); ctx.moveTo(bx - 10, by - 4); ctx.quadraticCurveTo(bx, by - 10, bx + 9, by + 5); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(bx - 8, by + 7); ctx.quadraticCurveTo(bx + 2, by, bx + 10, by - 6); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(bx + 12, by + 4); ctx.quadraticCurveTo(bx + 24, by + 10, bx + 20, by + 18); ctx.stroke();
    }
  }

  necesidades(ctx) {
    const m = this.obtenerEstado ? this.obtenerEstado() : null;
    if (!m) return;
    if (m.limpieza < 30) {
      ctx.strokeStyle = 'rgba(150,200,110,.6)';
      ctx.lineWidth = 2.2;
      for (let i = 0; i < 2; i++) {
        const fase = (this.t * 0.6 + i * 0.5) % 1;
        const x = i === 0 ? 40 : 160;
        const y0 = 165 - fase * 40;
        ctx.beginPath(); ctx.moveTo(x, y0); ctx.quadraticCurveTo(x + 6, y0 - 8, x, y0 - 16); ctx.quadraticCurveTo(x - 6, y0 - 24, x, y0 - 32);
        ctx.stroke();
      }
    }
    const minimo = Math.min(m.comida, m.limpieza, m.carino, m.felicidad);
    if (minimo >= 35) return;
    let icono = 'ovillo';
    let color = '#b9a4ff';
    if (minimo === m.comida) { icono = 'pescado'; color = '#fbbf24'; } else if (minimo === m.limpieza) { icono = 'burbujas'; color = '#38bdf8'; } else if (minimo === m.carino) { icono = 'corazon'; color = '#f472b6'; }
    const pulso = 1 + Math.sin(this.t * 4) * 0.05;
    ctx.fillStyle = '#201a3a';
    ctx.strokeStyle = color;
    ctx.lineWidth = 1.6;
    Gato.elipse(ctx, 178 - 17 * pulso, 28 - 17 * pulso, 34 * pulso, 34 * pulso); ctx.fill(); ctx.stroke();
    Gato.elipse(ctx, 163, 49, 8, 8); ctx.fill(); ctx.stroke();
    Gato.elipse(ctx, 157, 60, 5, 5); ctx.fill();
    GatoAnimado.iconoEn(ctx, icono, 168, 18, 20, color);
  }

  /** Dibuja un ícono sencillo dentro del globo de necesidades. */
  static iconoEn(ctx, nombre, x, y, tam, color) {
    ctx.save();
    ctx.translate(x, y);
    ctx.scale(tam / 24, tam / 24);
    ctx.strokeStyle = color;
    ctx.fillStyle = color;
    ctx.lineWidth = 2;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    const path = (d) => new Path2D(d);
    if (nombre === 'pescado') {
      ctx.stroke(path('M2.5 12C5.5 7 12.5 6.5 16.5 12 12.5 17.5 5.5 17 2.5 12Z'));
      ctx.stroke(path('M16.5 12 21.5 8v8Z'));
    } else if (nombre === 'burbujas') {
      [[9, 14.5, 5.5], [17.2, 7.5, 3.4], [18, 17.5, 2.3]].forEach(([cx, cy, r]) => { ctx.beginPath(); ctx.arc(cx, cy, r, 0, Math.PI * 2); ctx.stroke(); });
    } else if (nombre === 'corazon') {
      Gato.corazon(ctx, 12, 12.5, 19); ctx.fill();
    } else {
      ctx.beginPath(); ctx.arc(12, 12, 8.5, 0, Math.PI * 2); ctx.stroke();
      ctx.stroke(path('M4.6 9.5c5.4-.5 10.4 3.5 11.9 10.1'));
      ctx.stroke(path('M7.5 4.8c5 2.2 10 4.7 12.9 8.7'));
    }
    ctx.restore();
  }
}

/** Pequeños efectos: corazones, estrellas, burbujas, confeti, zzz, gotas... */
GatoAnimado.Particula = class {
  constructor(o) {
    Object.assign(this, { x: 0, y: 0, vx: 0, vy: 0, g: 0, vida: 0, dur: 1, rot: 0, vrot: 0, tam: 8, color: '#fff' }, o);
  }

  static corazon(x, y) {
    return new this({ tipo: 'corazon', x, y, vx: (Math.random() - 0.5) * 20, vy: -35 - Math.random() * 25,
      dur: 1.3 + Math.random() * 0.6, tam: 10 + Math.random() * 8, color: Math.random() < 0.5 ? '#ff6b9a' : '#ff8fb8' });
  }
  static estrella(x, y) {
    return new this({ tipo: 'estrella', x, y, vy: -8, dur: 0.8 + Math.random() * 0.6, tam: 5 + Math.random() * 6,
      color: Math.random() < 0.5 ? '#fbbf24' : '#ffffff' });
  }
  static burbuja(x, y) {
    return new this({ tipo: 'burbuja', x, y, vx: (Math.random() - 0.5) * 16, vy: -18 - Math.random() * 22,
      dur: 1.2 + Math.random(), tam: 4 + Math.random() * 7 });
  }
  static confeti(x, y) {
    const colores = ['#8b5cf6', '#4f7bff', '#34d399', '#fbbf24', '#f472b6', '#38bdf8'];
    return new this({ tipo: 'confeti', x, y, vx: (Math.random() - 0.5) * 200, vy: -120 - Math.random() * 110, g: 230,
      dur: 1.6 + Math.random() * 0.8, rot: Math.random() * Math.PI, vrot: (Math.random() - 0.5) * 14,
      tam: 5 + Math.random() * 4, color: colores[Math.floor(Math.random() * colores.length)] });
  }
  static zzz(x, y) { return new this({ tipo: 'zzz', x, y, vx: 10 + Math.random() * 6, vy: -16, dur: 2.2, tam: 10 }); }
  static gota(x, y) { return new this({ tipo: 'gota', x, y, vy: 120 + Math.random() * 60, g: 120, dur: 1.2, tam: 4 + Math.random() * 2 }); }
  static migaja(x, y) { return new this({ tipo: 'migaja', x, y, vx: (Math.random() - 0.5) * 50, vy: -20, g: 260, dur: 0.6, tam: 3.5 }); }
  static sudor(x, y) { return new this({ tipo: 'gota', x, y, vy: 8, dur: 1.8, tam: 7 }); }

  actualizar(dt) {
    this.vida += dt;
    this.vy += this.g * dt;
    this.x += this.vx * dt;
    this.y += this.vy * dt;
    this.rot += this.vrot * dt;
    if (this.tipo === 'corazon' || this.tipo === 'burbuja') this.x += Math.sin(this.vida * 5) * 0.35;
  }

  muerta() { return this.vida >= this.dur || (this.tipo === 'gota' && this.y > 200); }

  dibujar(ctx) {
    const f = this.vida / this.dur;
    const a = f > 0.6 ? Math.max(0, (1 - f) / 0.4) : 1;
    ctx.save();
    ctx.globalAlpha = a;
    switch (this.tipo) {
      case 'corazon':
        ctx.fillStyle = this.color; Gato.corazon(ctx, this.x, this.y, this.tam * Math.min(1, this.vida * 5)); ctx.fill(); break;
      case 'estrella':
        ctx.fillStyle = this.color; Gato.destello(ctx, this.x, this.y, Math.max(0.1, this.tam * Math.sin(Math.min(1, f) * Math.PI))); ctx.fill(); break;
      case 'burbuja':
        Gato.elipse(ctx, this.x - this.tam, this.y - this.tam, this.tam * 2, this.tam * 2);
        ctx.fillStyle = 'rgba(160,210,255,.25)'; ctx.fill();
        ctx.strokeStyle = 'rgba(235,245,255,.75)'; ctx.lineWidth = 1.3; ctx.stroke();
        ctx.fillStyle = '#fff'; Gato.elipse(ctx, this.x - this.tam * 0.5, this.y - this.tam * 0.6, this.tam * 0.5, this.tam * 0.4); ctx.fill();
        break;
      case 'confeti':
        ctx.translate(this.x, this.y); ctx.rotate(this.rot); ctx.fillStyle = this.color;
        ctx.fillRect(-this.tam / 2, -this.tam / 4, this.tam, this.tam / 2); break;
      case 'zzz':
        ctx.fillStyle = '#b9a4ff'; ctx.font = `bold ${this.tam + f * 8}px "Segoe UI", sans-serif`; ctx.fillText('z', this.x, this.y); break;
      case 'gota':
        ctx.beginPath(); ctx.moveTo(this.x, this.y - this.tam);
        ctx.quadraticCurveTo(this.x + this.tam * 0.75, this.y + this.tam * 0.2, this.x, this.y + this.tam * 0.7);
        ctx.quadraticCurveTo(this.x - this.tam * 0.75, this.y + this.tam * 0.2, this.x, this.y - this.tam);
        ctx.fillStyle = 'rgba(124,196,255,.86)'; ctx.fill(); break;
      case 'migaja':
        ctx.fillStyle = '#a0663a'; Gato.elipse(ctx, this.x - this.tam / 2, this.y - this.tam / 2, this.tam, this.tam); ctx.fill(); break;
      default:
    }
    ctx.restore();
  }
};
