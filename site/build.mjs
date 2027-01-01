// Builds everything Firebase Hosting serves into site/dist: the pages from site/content and the web app under /app/.
//   ./gradlew :composeApp:wasmJsBrowserDistribution && node site/build.mjs
import { cpSync, existsSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { radar, rings } from "./radar.mjs";

const HERE = dirname(fileURLToPath(import.meta.url));
const OUT = join(HERE, "dist");
const APP = join(HERE, "../composeApp/build/dist/wasmJs/productionExecutable");
const ORIGIN = "https://spheres.koeni.dev";
const LANGS = ["en", "de"];
/** In the order they are listed. Each one is a file in content/en and content/de. */
const GUIDES = ["how-often", "reach-out", "friendships", "remember-people", "birthdays", "personal-crm", "assistant"];

const T = {
  en: {
    locale: "en_US", other: "Deutsch", guides: "Guides", get: "Get the app", ios: "Get it for iPhone", android: "Get it for Android", login: "Web version", appleBadge: "Download on the App Store", playBadge: "Get it on Google Play",
    getTitle: "Spheres lives on your phone", getText: "Point your camera at the code.", getWeb: `Already have an account? <a href="/app/">Open the web version</a>`,
    apple: "https://apps.apple.com/app/id6835942564", play: "https://play.google.com/store/apps/details?id=dev.koeni.spheres&hl=en",
    ctaTitle: "Let Spheres keep count", ctaFine: "Free for up to 25 people. No subscription.", more: "More guides", app: "The app",
    by: "By Florian König, who makes Spheres", updated: "Updated", privacy: "Privacy", contact: "Say hi", web: "Spheres on the web",
    tagline: "A small app for staying close to your people.",
  },
  de: {
    locale: "de_DE", other: "English", guides: "Ratgeber", get: "App holen", ios: "Für iPhone laden", android: "Für Android laden", login: "Webversion", appleBadge: "Laden im App Store", playBadge: "Jetzt bei Google Play",
    getTitle: "Spheres wohnt auf deinem Handy", getText: "Halt die Kamera auf den Code.", getWeb: `Du hast schon ein Konto? <a href="/app/">Zur Webversion</a>`,
    apple: "https://apps.apple.com/de/app/id6835942564", play: "https://play.google.com/store/apps/details?id=dev.koeni.spheres&hl=de",
    ctaTitle: "Lass Spheres mitzählen", ctaFine: "Kostenlos für bis zu 25 Leute. Kein Abo.", more: "Mehr Ratgeber", app: "Die App",
    by: "Von Florian König, von dem auch Spheres ist", updated: "Stand", privacy: "Datenschutz", contact: "Schreib mir", web: "Spheres im Browser",
    tagline: "Eine kleine App für den Draht zu deinen Leuten.",
  },
};

/** Shows up in the Play Console as where an install came from. */
const REFERRER = "&referrer=utm_source%3Dspheres.koeni.dev%26utm_medium%3Dwebsite";
/** Phones only see the store they can use. */
const DEVICE = `<script>(function(u){var d=/iPhone|iPad|iPod/.test(u)?"ios":/Android/.test(u)?"android":"";if(d)document.documentElement.className=d})(navigator.userAgent)</script>`;

const attr = (s) => s.replace(/&/g, "&amp;").replace(/"/g, "&quot;").replace(/</g, "&lt;");
const css = readFileSync(join(HERE, "style.css"), "utf8").replace(/\n/g, "");

function load(lang, id) {
  const raw = readFileSync(join(HERE, "content", lang, id + ".html"), "utf8");
  const [, head, body] = raw.match(/^---\n([\s\S]*?)\n---\n([\s\S]*)$/) ?? (() => { throw new Error(`${lang}/${id}: no header`); })();
  const page = Object.fromEntries(head.split("\n").map((l) => [l.slice(0, l.indexOf(":")), l.slice(l.indexOf(":") + 1).trim()]));
  for (const k of ["title", "description", "updated", ...(id === "home" ? [] : ["slug", "name", "teaser", "cta"])])
    if (!page[k]) throw new Error(`${lang}/${id}: ${k} is missing`);
  if (page.title.length > 62) console.warn(`${lang}/${id}: title has ${page.title.length} characters, Google cuts it off`);
  if (page.description.length > 160) console.warn(`${lang}/${id}: description has ${page.description.length} characters, Google cuts it off`);
  return { ...page, id, lang, body, path: (lang === "en" ? "/" : `/${lang}/`) + (id === "home" ? "" : page.slug + "/") };
}

const pages = Object.fromEntries(LANGS.map((l) => [l, Object.fromEntries(["home", ...GUIDES].map((id) => [id, load(l, id)]))]));

const buttons = (t, more = "") => `<div class="cta"><a class="btn for-ios" href="${t.apple}">${t.ios}</a><a class="btn for-android" href="${attr(t.play + REFERRER)}">${t.android}</a></div>${more}`;
/** The stores' own badges, for the end of a page. From tools.applemediaservices.com and play.google.com/intl/en_us/badges, without the empty margin. */
const badges = (lang, more = "") => {
  const t = T[lang], img = (file, w, alt) => `<img src="/img/${file}" width="${w}" height="52" alt="${alt}" loading="lazy" decoding="async">`;
  return `<div class="cta badges"><a class="for-ios" href="${t.apple}">${img(`apple-${lang}.svg`, 156, t.appleBadge)}</a>` +
    `<a class="for-android" href="${attr(t.play + REFERRER)}">${img(`play-${lang}.png`, 175, t.playBadge)}</a></div>${more}`;
};
const guideList = (lang, skip) => `<ul class="guides">` + GUIDES.filter((g) => g !== skip).map((g) => {
  const p = pages[lang][g];
  return `<li><a href="${p.path}"><b>${p.name}</b><span>${p.teaser}</span></a></li>`;
}).join("") + `</ul>`;

/** {{link:how-often}} is the address of that page in the same language, {{shot:radar|alt}} a picture of the app. */
function expand(p) {
  const t = T[p.lang];
  return p.body
    .replace(/{{link:([\w-]+)}}/g, (_, id) => pages[p.lang][id]?.path ?? (() => { throw new Error(`${p.path}: no page ${id}`); })())
    .replace(/{{shot:([\w-]+)\|([^}]+)}}/g, (_, name, alt) => {
      const file = `img/${name}-${p.lang}.webp`, { w, h } = webpSize(join(HERE, "static", file));
      return `<img src="/${file}" width="${w}" height="${h}" alt="${attr(alt)}" loading="lazy" decoding="async">`;
    })
    .replace("{{radar}}", () => radar(p.lang))
    .replace("{{rings}}", () => rings(p.lang))
    .replace("{{buttons}}", buttons(t))
    .replace("{{badges}}", () => badges(p.lang))
    .replace("{{guides}}", () => guideList(p.lang))
    .replace("{{cta}}", () => `<aside class="box pink"><h2>${t.ctaTitle}</h2><p>${p.cta}</p>${badges(p.lang, `<p class="fine">${t.ctaFine}</p>`)}</aside>`);
}

function webpSize(file) {
  const b = readFileSync(file), kind = b.toString("ascii", 12, 16);
  if (kind === "VP8 ") return { w: b.readUInt16LE(26) & 0x3fff, h: b.readUInt16LE(28) & 0x3fff };
  if (kind === "VP8L") { const n = b.readUInt32LE(21); return { w: (n & 0x3fff) + 1, h: ((n >> 14) & 0x3fff) + 1 }; }
  return { w: b.readUIntLE(24, 3) + 1, h: b.readUIntLE(27, 3) + 1 };
}

const AUTHOR = { "@type": "Person", name: "Florian König", url: "https://koeni.dev" };
function data(p) {
  const url = ORIGIN + p.path, t = T[p.lang], app = { "@id": ORIGIN + "/#app" };
  if (p.id === "home") return [
    { "@type": "WebSite", "@id": ORIGIN + "/#site", name: "Spheres", url: ORIGIN + "/", inLanguage: LANGS },
    { "@type": "SoftwareApplication", ...app, name: "Spheres", url, description: p.description, inLanguage: LANGS, author: AUTHOR,
      applicationCategory: "LifestyleApplication", operatingSystem: "iOS, Android, Web", image: ORIGIN + "/icon-512.png",
      offers: { "@type": "Offer", price: "0", priceCurrency: "EUR" }, sameAs: [T.en.apple, T.en.play.replace("&hl=en", ""), "https://koeni.dev/projects/spheres/"] },
  ];
  return [
    { "@type": "Article", headline: p.name, description: p.description, inLanguage: p.lang, mainEntityOfPage: url, author: AUTHOR, publisher: AUTHOR,
      datePublished: p.published ?? p.updated, dateModified: p.updated, image: `${ORIGIN}/og/${p.lang}-${p.id}.jpg` },
    { "@type": "BreadcrumbList", itemListElement: [
      { "@type": "ListItem", position: 1, name: "Spheres", item: ORIGIN + pages[p.lang].home.path },
      { "@type": "ListItem", position: 2, name: p.name, item: url }] },
  ];
}

function html(p) {
  const t = T[p.lang], home = pages[p.lang].home.path, other = LANGS.find((l) => l !== p.lang), url = ORIGIN + p.path;
  const og = `${ORIGIN}/og/${p.lang}-${p.id}.jpg`;
  const date = new Intl.DateTimeFormat(p.lang === "de" ? "de-DE" : "en-GB", { dateStyle: "long", timeZone: "UTC" }).format(new Date(p.updated));
  const body = p.id === "home" ? `<main>${expand(p)}</main>` :
    `<main><article><p class="crumb"><a href="${home}">Spheres</a> / <a href="${home}#guides">${t.guides}</a></p>${expand(p)}` +
    `<p class="meta">${t.by}. ${t.updated}: <time datetime="${p.updated}">${date}</time></p><div class="more"><h2>${t.more}</h2>${guideList(p.lang, p.id)}</div></article></main>`;
  return `<!DOCTYPE html>
<html lang="${p.lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
${p.path === "/" ? `<script>try{if(localStorage.getItem("auth_user"))location.replace("/app/")}catch(e){}</script>\n` : ""}<title>${attr(p.title)}</title>
<meta name="description" content="${attr(p.description)}">
<link rel="canonical" href="${url}">
${LANGS.map((l) => `<link rel="alternate" hreflang="${l}" href="${ORIGIN + pages[l][p.id].path}">`).join("\n")}
<link rel="alternate" hreflang="x-default" href="${ORIGIN + pages.en[p.id].path}">
<meta property="og:type" content="${p.id === "home" ? "website" : "article"}">
<meta property="og:site_name" content="Spheres">
<meta property="og:locale" content="${t.locale}">
<meta property="og:locale:alternate" content="${T[other].locale}">
<meta property="og:title" content="${attr(p.name ?? p.title)}">
<meta property="og:description" content="${attr(p.description)}">
<meta property="og:url" content="${url}">
<meta property="og:image" content="${og}">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta name="twitter:card" content="summary_large_image">
<meta name="apple-itunes-app" content="app-id=6835942564">
<meta name="theme-color" content="#ffffff">
<link rel="icon" href="/favicon.ico" sizes="any">
<link rel="icon" type="image/png" sizes="32x32" href="/favicon-32.png">
<link rel="apple-touch-icon" href="/apple-touch-icon.png">
<link rel="preload" href="/fonts/pixelify_sans_semibold.woff2" as="font" type="font/woff2" crossorigin>
<link rel="preload" href="/fonts/inter_regular.woff2" as="font" type="font/woff2" crossorigin>
<style>${css}</style>
${DEVICE}
<script type="application/ld+json">${JSON.stringify({ "@context": "https://schema.org", "@graph": data(p) }).replace(/</g, "\\u003c")}</script>
</head>
<body${p.id === "home" ? ` class="home"` : ""}>
<header class="top"><div class="wrap"><a class="logo" href="${home}">SPHERES</a><a class="hide" href="${home}#guides">${t.guides}</a><a href="${pages[other][p.id].path}" hreflang="${other}" lang="${other}">${t.other}</a><a class="hide" href="/app/">${t.login}</a><a class="btn small" href="${getPath(p.lang)}">${t.get}</a></div></header>
${body}
<footer><div class="wrap grid"><div><p class="logo">SPHERES</p><p>${t.tagline}</p></div>
<div><h3>${t.app}</h3><ul><li><a href="${t.apple}">iPhone &amp; iPad</a></li><li><a href="${attr(t.play + REFERRER)}">Android</a></li><li><a href="/app/">${t.web}</a></li></ul></div>
<div><h3>${t.guides}</h3><ul>${GUIDES.map((g) => `<li><a href="${pages[p.lang][g].path}">${pages[p.lang][g].name}</a></li>`).join("")}</ul></div>
<div><h3>Florian König</h3><ul><li><a href="https://koeni.dev/#contact">${t.contact}</a></li><li><a href="https://koeni.dev/apps/privacy">${t.privacy}</a></li></ul></div></div></footer>
</body>
</html>
`;
}

const getPath = (lang) => (lang === "en" ? "/get/" : `/${lang}/get/`);
/** Where "Get the app" and the QR code lead. Phones go on to their store, computers see the code. site/static/img/get.svg holds the address. */
function getPage(lang) {
  const t = T[lang], other = LANGS.find((l) => l !== lang);
  return `<!DOCTYPE html>
<html lang="${lang}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="robots" content="noindex"><title>${t.get} · Spheres</title>
${DEVICE}
<script>var to={ios:${JSON.stringify(t.apple)},android:${JSON.stringify(t.play + REFERRER)}}[document.documentElement.className];if(to)location.replace(to)</script>
<link rel="icon" href="/favicon.ico" sizes="any"><style>${css}</style></head>
<body><header class="top"><div class="wrap"><a class="logo" href="${pages[lang].home.path}">SPHERES</a><a href="${getPath(other)}" lang="${other}">${T[other].other === "English" ? "Deutsch" : "English"}</a></div></header>
<main class="wrap get"><h1>${t.getTitle}</h1><p class="lead">${t.getText}</p><img src="/img/get.svg" width="232" height="232" alt="QR code: spheres.koeni.dev/get">${buttons(t)}<p class="fine">${t.getWeb}</p></main></body></html>
`;
}

const write = (path, text) => { mkdirSync(dirname(join(OUT, path)), { recursive: true }); writeFileSync(join(OUT, path), text); };

rmSync(OUT, { recursive: true, force: true });
cpSync(join(HERE, "static"), OUT, { recursive: true });
const all = LANGS.flatMap((l) => Object.values(pages[l]));
for (const p of all) {
  if (!existsSync(join(HERE, "static/og", `${p.lang}-${p.id}.jpg`))) console.warn(`${p.path}: no preview picture, run node site/og.mjs`);
  write(p.path + "index.html", html(p));
}

for (const l of LANGS) write(getPath(l) + "index.html", getPage(l));

write("sitemap.xml", `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">\n` +
  all.map((p) => `<url><loc>${ORIGIN + p.path}</loc><lastmod>${p.updated}</lastmod>` +
    LANGS.map((l) => `<xhtml:link rel="alternate" hreflang="${l}" href="${ORIGIN + pages[l][p.id].path}"/>`).join("") +
    `<xhtml:link rel="alternate" hreflang="x-default" href="${ORIGIN + pages.en[p.id].path}"/></url>`).join("\n") + `\n</urlset>\n`);
// The app stays crawlable on purpose: its page says noindex, and nobody reads that on a page they may not open
write("robots.txt", `User-agent: *\nAllow: /\n\nSitemap: ${ORIGIN}/sitemap.xml\n`);
write("404.html", `<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="robots" content="noindex"><title>Nobody here · Spheres</title><style>${css}</style></head>` +
  `<body><main class="wrap hero"><h1>Nobody here</h1><p class="lead">This page moved away without leaving a number.<br><span lang="de">Hier wohnt niemand mehr.</span></p><div class="cta"><a class="btn" href="/">Home</a><a class="btn soft" href="/de/" lang="de">Startseite</a><a class="btn soft" href="/app/">Spheres</a></div></main></body></html>`);

// The app used to live at /. Browsers that still have that page ask for its script and end up at the new address.
write("spheres.js", `location.replace("/app/");\n`);
if (!existsSync(join(APP, "spheres.js"))) throw new Error("No web app yet, run ./gradlew :composeApp:wasmJsBrowserDistribution");
cpSync(APP, join(OUT, "app"), { recursive: true, filter: (f) => !f.endsWith(".map") });
if (!readFileSync(join(OUT, "app/index.html"), "utf8").includes('content="noindex"')) throw new Error("The web app is out of date, build it again");
console.log(`${all.length} pages and the app in site/dist`);
