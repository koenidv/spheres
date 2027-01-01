// The people on the radar of the home page, drawn like PixelAvatar.kt draws them in the app.
const SKINS = ["#FFDFC4", "#F7CFA9", "#E6B48A", "#C98F66", "#9A6544", "#6B4430"];
const HAIRS = ["#241812", "#4A2F20", "#7A4A24", "#D9A94E", "#C0482B", "#9A9A9A", "#111111", "#F06FB0", "#4F8DF0"];
const EYE = "#1A1A1A", MOUTH = "#8A3A3A", GLASS = "#1F1F1F", CHEEK = "#F4A3A3";

export function face({ skin, hair, color, glasses }, shirt, size) {
  const g = Array.from({ length: 12 }, () => Array(12).fill(null));
  const fill = (y, x0, x1, c) => { for (let x = x0; x <= x1; x++) g[y][x] = c; };
  const px = (y, xs, c) => xs.forEach((x) => (g[y][x] = c));
  const s = SKINS[skin], h = HAIRS[color];

  if (hair === "long") for (let y = 2; y <= 9; y++) fill(y, 1, 10, h);
  if (hair === "curly") { fill(0, 4, 7, h); fill(1, 2, 9, h); for (let y = 2; y <= 6; y++) fill(y, 1, 10, h); }

  fill(9, 2, 9, shirt); fill(10, 1, 10, shirt); fill(11, 0, 11, shirt); px(9, [5, 6], s);
  fill(2, 3, 8, s); for (let y = 3; y <= 6; y++) fill(y, 2, 9, s); fill(7, 3, 8, s); fill(8, 4, 7, s);
  px(6, [3, 8], CHEEK); px(5, [4, 7], EYE); px(7, [5, 6], MOUTH);

  if (hair === "bun") fill(0, 4, 7, h);
  if (hair === "spiky") px(0, [3, 5, 6, 8], h);
  if (["short", "long", "bun", "side"].includes(hair)) fill(1, 3, 8, h);
  if (hair === "spiky") fill(1, 2, 9, h);
  if (hair !== "bald") { fill(2, 2, 9, h); px(3, [2, 3, 8, 9], h); }
  if (hair === "side") { fill(3, 2, 6, h); px(4, [2, 9], h); }
  if (glasses === "shades") { fill(5, 3, 8, GLASS); fill(4, 3, 8, GLASS); }

  let paths = "";
  for (let y = 0; y < 12; y++) for (let x = 0; x < 12;) {
    const c = g[y][x];
    if (!c) { x++; continue; }
    let w = 1;
    while (x + w < 12 && g[y][x + w] === c) w++;
    paths += `<path fill="${c}" d="M${x} ${y}h${w}v1h-${w}z"/>`;
    x += w;
  }
  return `<svg viewBox="0 0 12 12" width="${size}" height="${size}" shape-rendering="crispEdges" aria-hidden="true">${paths}</svg>`;
}

/** The stepped edge every ring has in the app. */
export function edge(fill, line) {
  const cols = 24, levels = 9, rows = [];
  for (let i = 0; i < cols; i++) {
    const t = ((i + 0.5) / cols) * 2 - 1;
    rows.push(Math.round(t * t * levels) + 0.5);
  }
  const w = 100 / cols;
  let d = `M0 ${rows[0]}`;
  rows.forEach((y, i) => (d += `V${y}H${+((i + 1) * w).toFixed(3)}`));
  return `<svg class="edge" viewBox="0 0 100 10" preserveAspectRatio="none" aria-hidden="true">` +
    `<path d="${d}V10H0z" fill="${fill}"/><path d="${d}" fill="none" stroke="${line}" stroke-width="2" vector-effect="non-scaling-stroke"/></svg>`;
}

const P = (skin, hair, color, glasses) => ({ skin, hair, color, glasses });
const RINGS = [
  { en: "Weekly", de: "Wöchentlich", fill: "#FBE3EF", line: "#EB78B0", ink: "#A81C63", people: [
    { en: ["Mum", "called 2 days ago"], de: ["Mama", "vor 2 Tagen telefoniert"], look: P(0, "bun", 5) },
    { en: ["Jonas", "1 day late"], de: ["Jonas", "1 Tag drüber"], look: P(1, "curly", 2), late: true },
  ] },
  { en: "Every 2 weeks", de: "Alle 2 Wochen", fill: "#FAE5DB", line: "#EC7B4A", ink: "#9A3B10", people: [
    { en: ["Aylin", "met 3 days ago"], de: ["Aylin", "vor 3 Tagen getroffen"], look: P(2, "long", 0) },
    { en: ["Grandpa", "turns 83 soon"], de: ["Opa", "wird bald 83"], look: P(0, "short", 5) },
    { en: ["Felix", "met 6 days ago"], de: ["Felix", "vor 6 Tagen getroffen"], look: P(1, "spiky", 4) },
  ] },
  { en: "Monthly", de: "Monatlich", fill: "#EAE4F9", line: "#9D7CE7", ink: "#6238B8", people: [
    { en: ["Priya", "met 12 days ago"], de: ["Priya", "vor 12 Tagen getroffen"], look: P(3, "bun", 6) },
    { en: ["Tom", "3 days late"], de: ["Tom", "3 Tage drüber"], look: P(0, "side", 3), late: true },
    { en: ["Lena", "due in 6 days"], de: ["Lena", "in 6 Tagen dran"], look: P(1, "long", 4) },
    { en: ["Mia", "called 4 days ago"], de: ["Mia", "vor 4 Tagen telefoniert"], look: P(2, "long", 2) },
  ] },
  { en: "Every 3 months", de: "Alle 3 Monate", fill: "#DDEBFC", line: "#5B9CF0", ink: "#1656AE", people: [
    { en: ["Mateo", "birthday tomorrow"], de: ["Mateo", "hat morgen Geburtstag"], look: P(2, "short", 0, "shades") },
    { en: ["Aunt Rosa", "due in 8 days"], de: ["Tante Rosa", "in 8 Tagen dran"], look: P(1, "curly", 5) },
    { en: ["Zoe", "due in 3 weeks"], de: ["Zoe", "in 3 Wochen dran"], look: P(4, "curly", 6) },
    { en: ["Noah", "met 20 days ago"], de: ["Noah", "vor 20 Tagen getroffen"], look: P(0, "short", 3) },
  ] },
];

const PX = 4;

/** A circle of big pixels, like drawPixelCircle() in the app. */
function circle(r, fill, line) {
  const n = Math.round(r / PX), half = (row) => Math.round(Math.sqrt(Math.max(0, n * n - (row + 0.5) ** 2)));
  const right = [];
  for (let row = -n; row < n; row++) right.push([row, half(row < 0 ? -row - 1 : row)]);
  let d = `M${-right[0][1] * PX} ${-n * PX}`;
  for (const [row, w] of right) d += `H${w * PX}V${(row + 1) * PX}`;
  for (const [row, w] of right.reverse()) d += `H${-w * PX}V${row * PX}`;
  return `<path d="${d}z" fill="${fill}" stroke="${line}"/>`;
}

/** Ring edges and where everyone sits, in px from you. Same order as RINGS. The last ring goes on to the edges. */
const PLACES = [
  { r: 160, tag: [0, -144], at: [[-104, 6], [104, 6]] },
  { r: 320, tag: [0, -304], at: [[-214, -112], [214, -112], [0, -228]] },
  { r: 760, tag: [-300, -236], at: [[-424, -140], [428, -160], [524, -372], [-520, -360]] },
  { tag: [580, -634], at: [[-594, -560], [596, -544], [-810, -250], [806, -210]] },
];

/** The radar on a big screen: real rings around yourself, behind the headline. */
export function rings(lang) {
  const label = lang === "de" ? "So sieht dein Radar aus: Beispiel mit erfundenen Leuten" : "What your radar looks like: an example with made-up people";
  const spot = (x, y) => `style="--x:${x}px;--y:${y}px`;
  // Whole faces or none at the edges of the window
  const far = (x) => Math.abs(x) > 700 ? " far3" : Math.abs(x) > 560 ? " far2" : Math.abs(x) > 450 ? " far1" : "";
  let n = 0;
  const people = RINGS.map((r, i) => `<p class="tag${far(PLACES[i].tag[0])}" ${spot(...PLACES[i].tag)};color:${r.ink}">${r[lang]}</p>` + r.people.map((p, k) => {
    const filled = p.late ? 3 : 5 + (k % 2);
    return `<div class="peek${far(PLACES[i].at[k][0])}" ${spot(...PLACES[i].at[k])};--n:${n++}">${face(p.look, r.line, 76)}${p.late ? `<i class="badge">!</i>` : ""}` +
      `<span class="bar${p.late ? " low" : ""}">${[0, 1, 2, 3, 4, 5].map((b) => b < filled ? "<i></i>" : "<s></s>").join("")}</span><b>${p[lang][0]}</b></div>`;
  }).join("")).join("");
  const size = PLACES.at(-2).r + 8;
  return `<div class="rings" role="img" aria-label="${label}"><div class="middle"><svg width="${size * 2}" height="${size * 2}" viewBox="${-size} ${-size} ${size * 2} ${size * 2}" aria-hidden="true">` +
    RINGS.slice(0, -1).map((r, i) => circle(PLACES[i].r, r.fill, r.line)).reverse().join("") + `</svg>${people}` +
    `<div class="peek me" ${spot(0, 0)};--n:0">${face(P(4, "spiky", 4), "#9D7CE7", 96)}</div></div></div>`;
}

export function radar(lang) {
  const label = lang === "de" ? "So sieht dein Radar aus: Beispiel mit erfundenen Leuten" : "What your radar looks like: an example with made-up people";
  return `<section class="radar" aria-label="${label}">` + RINGS.map((r, i) =>
    `<div class="ring" style="--fill:${r.fill};--ink:${r.ink};--above:${RINGS[i - 1]?.fill ?? "#fff"}">${edge(r.fill, r.line)}<div class="ring-in"><p class="ring-name">${r[lang]}</p><ul>` +
    r.people.map((p) => `<li${p.late ? ' class="late"' : ""}>${face(p.look, r.line, 72)}<b>${p[lang][0]}</b><span>${p[lang][1]}</span></li>`).join("") +
    `</ul></div></div>`).join("") + `</section>`;
}
