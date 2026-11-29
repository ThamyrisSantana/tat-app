// Converts the simple brand SVGs (path, circle, g with rotate/translate/scale) to
// Android VectorDrawable XML. Usage: node svg2vd.mjs in.svg out.xml heightDp
import { readFileSync, writeFileSync } from 'node:fs';

const [, , input, output, heightDp] = process.argv;
const svg = readFileSync(input, 'utf8');
const attrs = (tag) => Object.fromEntries([...tag.matchAll(/([\w-]+)="([^"]*)"/g)].map((m) => [m[1], m[2]]));

const root = attrs(svg.match(/<svg[^>]*>/)[0]);
const [vx, vy, vw, vh] = root.viewBox.trim().split(/[\s,]+/).map(Number);
const h = Number(heightDp);
const w = Math.round((h * vw / vh) * 100) / 100;

function groupAttrs(transform) {
  const out = [];
  for (const m of (transform ?? '').matchAll(/(\w+)\(([^)]*)\)/g)) {
    const n = m[2].trim().split(/[\s,]+/).map(Number);
    if (m[1] === 'rotate') out.push(`android:rotation="${n[0]}"`, `android:pivotX="${n[1] ?? 0}"`, `android:pivotY="${n[2] ?? 0}"`);
    else if (m[1] === 'translate') out.push(`android:translateX="${n[0]}"`, `android:translateY="${n[1] ?? 0}"`);
    else if (m[1] === 'scale') out.push(`android:scaleX="${n[0]}"`, `android:scaleY="${n[1] ?? n[0]}"`);
    else throw new Error('Unsupported transform ' + m[1]);
  }
  return out.join(' ');
}

function pathXml(a, d) {
  const p = [`android:pathData="${d.replace(/\s+/g, ' ').trim()}"`];
  if (a.fill && a.fill !== 'none') p.push(`android:fillColor="${a.fill}"`);
  if (a['fill-rule'] === 'evenodd') p.push('android:fillType="evenOdd"');
  if (a.stroke && a.stroke !== 'none') {
    p.push(`android:strokeColor="${a.stroke}"`, `android:strokeWidth="${a['stroke-width'] ?? 1}"`);
    if (a['stroke-linecap']) p.push(`android:strokeLineCap="${a['stroke-linecap']}"`);
  }
  const path = `<path ${p.join(' ')} />`;
  return a.transform ? `<group ${groupAttrs(a.transform)}>${path}</group>` : path;
}

let body = '';
for (const m of svg.matchAll(/<(\/?)(g|path|circle)\b([^>]*?)(\/?)>/g)) {
  const [, closing, tag, rest] = m;
  if (closing) { if (tag === 'g') body += '</group>\n'; continue; }
  const a = attrs(rest);
  if (tag === 'g') body += `<group ${groupAttrs(a.transform)}>\n`;
  else if (tag === 'path') body += pathXml(a, a.d) + '\n';
  else {
    const cx = +a.cx, cy = +a.cy, r = +a.r;
    body += pathXml(a, `M${cx - r},${cy} a${r},${r} 0 1,0 ${2 * r},0 a${r},${r} 0 1,0 ${-2 * r},0 Z`) + '\n';
  }
}

writeFileSync(output, `<?xml version="1.0" encoding="utf-8"?>
<!-- Generated from the brand SVG by design/svg2vd.mjs; edit the SVG, not this file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="${w}dp" android:height="${h}dp"
    android:viewportWidth="${vw}" android:viewportHeight="${vh}">
<group android:translateX="${-vx}" android:translateY="${-vy}">
${body}</group>
</vector>
`);
console.log(output, `${w}x${h}dp`);
