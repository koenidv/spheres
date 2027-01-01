// Draws the picture each page shows when its link is shared, into site/static/og. Needs Chrome and a Mac.
//   node site/build.mjs && node site/og.mjs && node site/build.mjs
import { execFileSync } from "node:child_process";
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import { edge, face } from "./radar.mjs";

const HERE = dirname(fileURLToPath(import.meta.url));
const CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome";
const LOOKS = [["bun", 0, 5], ["curly", 1, 2], ["long", 2, 0], ["spiky", 1, 4], ["bun", 3, 6], ["side", 0, 3], ["long", 1, 4], ["curly", 4, 6]];
const COLORS = [["#FBE3EF", "#EB78B0"], ["#EAE4F9", "#9D7CE7"], ["#DDEBFC", "#5B9CF0"], ["#FAE5DB", "#EC7B4A"]];
const font = (name) => pathToFileURL(join(HERE, `static/fonts/${name}.woff2`));
const tmp = mkdtempSync(join(tmpdir(), "spheres-og-"));
mkdirSync(join(HERE, "static/og"), { recursive: true });

const urls = [...readFileSync(join(HERE, "dist/sitemap.xml"), "utf8").matchAll(/<loc>https:\/\/[^/]+(\/[^<]*)<\/loc>/g)].map((m) => m[1]);
urls.forEach((path, i) => {
  const page = readFileSync(join(HERE, "dist", path, "index.html"), "utf8");
  const name = page.match(/og:image" content="[^"]*\/([\w-]+)\.jpg"/)[1], title = page.match(/<h1>(.*?)<\/h1>/)[1];
  const [fill, line] = COLORS[(i % (urls.length / 2)) % COLORS.length];
  const faces = [0, 1, 2, 3, 4].map((n) => LOOKS[(i + n * 3) % LOOKS.length]).map(([hair, skin, color]) => face({ hair, skin, color }, line, 132)).join("");
  const html = join(tmp, name + ".html"), png = join(tmp, name + ".png");
  writeFileSync(html, `<meta charset="utf-8"><style>@font-face{font-family:P;src:url(${font("pixelify_sans_semibold")})}@font-face{font-family:I;src:url(${font("inter_semibold")})}*{box-sizing:border-box}body{margin:0;width:1200px;height:630px;overflow:hidden;background:#fff;font-family:P;font-variant-ligatures:none;position:relative}
h1{font:${name.endsWith("home") ? "80px/1.08 P" : "68px/1.14 I;letter-spacing:-.02em"};margin:0;position:absolute;left:70px;right:70px;top:118px;text-wrap:balance}p{position:absolute;left:70px;top:48px;margin:0;font-size:34px;letter-spacing:.06em}
.g{position:absolute;left:0;right:0;bottom:0;height:170px;background:${fill}}.edge{position:absolute;left:0;bottom:calc(100% - 1px);width:100%;height:70px}.f{position:absolute;left:0;right:0;bottom:46px;display:flex;justify-content:center;gap:76px}</style>
<p>SPHERES</p><h1>${title}</h1><div class="g">${edge(fill, line)}<div class="f">${faces}</div></div>`);
  execFileSync(CHROME, ["--headless=new", "--hide-scrollbars", "--allow-file-access-from-files", `--user-data-dir=${join(tmp, "profile")}`, "--window-size=1200,630", "--virtual-time-budget=2000", `--screenshot=${png}`, pathToFileURL(html).href], { stdio: "ignore" });
  execFileSync("sips", ["-s", "format", "jpeg", "-s", "formatOptions", "82", png, "--out", join(HERE, "static/og", name + ".jpg")], { stdio: "ignore" });
});
rmSync(tmp, { recursive: true, force: true });
console.log(`${urls.length} pictures`);
