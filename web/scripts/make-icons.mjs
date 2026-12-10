import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { deflateSync } from "node:zlib";

const [, , svgPath, outDir] = process.argv;
const svg = readFileSync(svgPath, "utf8");
const d = svg.match(/<path fill="#863bff" d="([^"]+)"/)[1];

function flatten(d) {
  const toks = d.match(/[a-zA-Z]|-?(?:\d*\.\d+|\d+\.?)(?:e-?\d+)?/g);
  let i = 0, cmd = "", x = 0, y = 0, sx = 0, sy = 0;
  const pts = [];
  const num = () => parseFloat(toks[i++]);
  const isNum = () => i < toks.length && !/[a-zA-Z]/.test(toks[i]);
  while (i < toks.length) {
    if (!isNum()) cmd = toks[i++];
    const rel = cmd === cmd.toLowerCase();
    const C = cmd.toUpperCase();
    const ox = rel ? x : 0, oy = rel ? y : 0;
    if (C === "Z") { x = sx; y = sy; continue; }
    if (C === "M") { x = ox + num(); y = oy + num(); sx = x; sy = y; pts.push([x, y]); cmd = rel ? "l" : "L"; }
    else if (C === "L") { x = ox + num(); y = oy + num(); pts.push([x, y]); }
    else if (C === "H") { x = ox + num(); pts.push([x, y]); }
    else if (C === "V") { y = oy + num(); pts.push([x, y]); }
    else if (C === "C") {
      const x1 = ox + num(), y1 = oy + num(), x2 = ox + num(), y2 = oy + num(), ex = ox + num(), ey = oy + num();
      for (let k = 1; k <= 16; k++) {
        const t = k / 16, u = 1 - t;
        pts.push([u * u * u * x + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * ex,
                  u * u * u * y + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * ey]);
      }
      x = ex; y = ey;
    } else if (C === "A") {
      let rx = Math.abs(num()), ry = Math.abs(num());
      const phi = (num() * Math.PI) / 180, fa = num(), fs = num(), ex = ox + num(), ey = oy + num();
      const cp = Math.cos(phi), sp = Math.sin(phi);
      const dx = (x - ex) / 2, dy = (y - ey) / 2;
      const x1 = cp * dx + sp * dy, y1 = -sp * dx + cp * dy;
      const lam = (x1 * x1) / (rx * rx) + (y1 * y1) / (ry * ry);
      if (lam > 1) { rx *= Math.sqrt(lam); ry *= Math.sqrt(lam); }
      const num2 = rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1;
      let co = Math.sqrt(Math.max(0, num2 / (rx * rx * y1 * y1 + ry * ry * x1 * x1)));
      if (fa === fs) co = -co;
      const cxp = (co * rx * y1) / ry, cyp = (-co * ry * x1) / rx;
      const cx = cp * cxp - sp * cyp + (x + ex) / 2, cy = sp * cxp + cp * cyp + (y + ey) / 2;
      const ang = (ux, uy, vx, vy) => Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
      const t1 = ang(1, 0, (x1 - cxp) / rx, (y1 - cyp) / ry);
      let dt = ang((x1 - cxp) / rx, (y1 - cyp) / ry, (-x1 - cxp) / rx, (-y1 - cyp) / ry);
      if (!fs && dt > 0) dt -= 2 * Math.PI;
      if (fs && dt < 0) dt += 2 * Math.PI;
      for (let k = 1; k <= 16; k++) {
        const t = t1 + (dt * k) / 16;
        pts.push([cx + rx * Math.cos(t) * cp - ry * Math.sin(t) * sp, cy + rx * Math.cos(t) * sp + ry * Math.sin(t) * cp]);
      }
      x = ex; y = ey;
    } else throw new Error("unsupported path command: " + cmd);
  }
  return pts;
}

function coverage(poly, size) {
  const S = 4, cov = new Float32Array(size * size);
  for (let sy = 0; sy < size * S; sy++) {
    const py = (sy + 0.5) / S;
    const xs = [];
    for (let k = 0; k < poly.length; k++) {
      const [ax, ay] = poly[k], [bx, by] = poly[(k + 1) % poly.length];
      if ((ay <= py && by > py) || (by <= py && ay > py)) xs.push([ax + ((py - ay) / (by - ay)) * (bx - ax), by > ay ? 1 : -1]);
    }
    xs.sort((a, b) => a[0] - b[0]);
    let w = 0;
    for (let k = 0; k < xs.length - 1; k++) {
      w += xs[k][1];
      if (w === 0) continue;
      const from = Math.max(0, Math.ceil(xs[k][0] * S - 0.5)), to = Math.min(size * S - 1, Math.floor(xs[k + 1][0] * S - 0.5));
      for (let sx = from; sx <= to; sx++) cov[Math.floor(sy / S) * size + Math.floor(sx / S)] += 1 / (S * S);
    }
  }
  return cov;
}

function roundedRect(size, r) {
  const cov = new Float32Array(size * size), S = 4;
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    let n = 0;
    for (let j = 0; j < S; j++) for (let i = 0; i < S; i++) {
      const px = x + (i + 0.5) / S, py = y + (j + 0.5) / S;
      const qx = Math.max(r - px, px - (size - r), 0), qy = Math.max(r - py, py - (size - r), 0);
      if (qx * qx + qy * qy <= r * r) n++;
    }
    cov[y * size + x] = n / (S * S);
  }
  return cov;
}

const crcTable = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = (buf) => { let c = 0xffffffff; for (const b of buf) c = crcTable[(c ^ b) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const c = Buffer.alloc(4); c.writeUInt32BE(crc(td));
  return Buffer.concat([len, td, c]);
}
function png(size, rgba) {
  const raw = Buffer.alloc(size * (size * 4 + 1));
  for (let y = 0; y < size; y++) { raw[y * (size * 4 + 1)] = 0; rgba.copy(raw, y * (size * 4 + 1) + 1, y * size * 4, (y + 1) * size * 4); }
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(size, 0); ihdr.writeUInt32BE(size, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", ihdr), chunk("IDAT", deflateSync(raw, { level: 9 })), chunk("IEND", Buffer.alloc(0))]);
}

const hex = (h) => [1, 3, 5].map((k) => parseInt(h.slice(k, k + 2), 16));
const BOLT = hex("#863bff"), BG = hex("#f6f5f1");
const boltPolygon = flatten(d);

function render(size, bg, scale) {
  const k = (size * scale) / 48, ox = (size - 48 * k) / 2, oy = (size - 46 * k) / 2;
  const bolt = coverage(boltPolygon.map(([x, y]) => [ox + x * k, oy + y * k]), size);
  const back = bg === "full" ? new Float32Array(size * size).fill(1) : roundedRect(size, size * 0.22);
  const out = Buffer.alloc(size * size * 4);
  for (let p = 0; p < size * size; p++) {
    const b = Math.min(1, bolt[p]), a = back[p];
    const rgb = [0, 1, 2].map((c) => BOLT[c] * b + BG[c] * (1 - b));
    const alpha = Math.max(a, b);
    out[p * 4] = Math.round(rgb[0]); out[p * 4 + 1] = Math.round(rgb[1]); out[p * 4 + 2] = Math.round(rgb[2]);
    out[p * 4 + 3] = Math.round(alpha * 255);
  }
  return png(size, out);
}

mkdirSync(outDir, { recursive: true });
writeFileSync(`${outDir}/icon-192.png`, render(192, "rounded", 0.62));
writeFileSync(`${outDir}/icon-512.png`, render(512, "rounded", 0.62));
writeFileSync(`${outDir}/icon-maskable-512.png`, render(512, "full", 0.5));
writeFileSync(`${outDir}/apple-touch-icon.png`, render(180, "full", 0.6));
console.log("icons written");
