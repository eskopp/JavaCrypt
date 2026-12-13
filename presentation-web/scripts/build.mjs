// Builds dist/: the files of src/ plus the few files of the dependencies that the page really uses.
import { cpSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const dist = join(root, "dist");
const modules = join(root, "node_modules");

function copy(from, to) {
  mkdirSync(dirname(join(dist, to)), { recursive: true });
  cpSync(join(modules, from), join(dist, to));
}

rmSync(dist, { recursive: true, force: true });
cpSync(join(root, "src"), dist, { recursive: true });

copy("reveal.js/LICENSE", "vendor/reveal/LICENSE");
copy("reveal.js/dist/reset.css", "vendor/reveal/reset.css");
copy("reveal.js/dist/reveal.css", "vendor/reveal/reveal.css");
copy("reveal.js/dist/reveal.js", "vendor/reveal/reveal.js");
copy("reveal.js/dist/plugin/math.js", "vendor/reveal/plugin/math.js");

// The math plugin looks for <local>/dist/..., so the folder keeps the name dist
copy("katex/LICENSE", "vendor/katex/LICENSE");
copy("katex/dist/katex.min.js", "vendor/katex/dist/katex.min.js");
copy("katex/dist/contrib/auto-render.min.js", "vendor/katex/dist/contrib/auto-render.min.js");
copy("katex/dist/contrib/mhchem.min.js", "vendor/katex/dist/contrib/mhchem.min.js");
const katexFonts = join(modules, "katex/dist/fonts");
for (const name of readdirSync(katexFonts).filter((file) => file.endsWith(".woff2"))) {
  copy(`katex/dist/fonts/${name}`, `vendor/katex/dist/fonts/${name}`);
}

// Every current browser reads woff2, so the woff and ttf fallbacks are not shipped
const katexCss = readFileSync(join(modules, "katex/dist/katex.min.css"), "utf8");
const fallbacks = /,url\(fonts\/[^)]+\.(?:woff|ttf)\) format\("(?:woff|truetype)"\)/g;
const slimCss = katexCss.replace(fallbacks, "");
if (/\.woff[)"']|\.ttf/.test(slimCss) || slimCss === katexCss) {
  throw new Error("katex.min.css has changed, adjust the font fallback removal in scripts/build.mjs");
}
writeFileSync(join(dist, "vendor/katex/dist/katex.min.css"), slimCss);

copy("@fontsource/arimo/LICENSE", "vendor/fonts/LICENSE-arimo");
for (const style of ["400-normal", "400-italic", "700-normal", "700-italic"]) {
  copy(`@fontsource/arimo/files/arimo-latin-${style}.woff2`, `vendor/fonts/arimo-latin-${style}.woff2`);
}

console.log("dist/ is ready");
