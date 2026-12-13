// The published folder must contain only what the page uses, and everything it uses must be local.
import { expect, test } from "@playwright/test";
import { readdirSync, readFileSync, statSync } from "node:fs";
import { dirname, join, relative } from "node:path";
import { fileURLToPath } from "node:url";

const dist = join(dirname(fileURLToPath(import.meta.url)), "../dist");

function listFiles(folder) {
  return readdirSync(folder).flatMap((name) => {
    const path = join(folder, name);
    return statSync(path).isDirectory() ? listFiles(path) : [path];
  });
}

const files = listFiles(dist).map((path) => relative(dist, path));
const read = (name) => readFileSync(join(dist, name), "utf8");

// Files that the math plugin loads by itself, so no link in the page points to them
const loadedByMathPlugin = [
  "vendor/katex/dist/katex.min.js",
  "vendor/katex/dist/katex.min.css",
  "vendor/katex/dist/contrib/auto-render.min.js",
  "vendor/katex/dist/contrib/mhchem.min.js",
];

test("dist has no source maps, type files, other font formats or documentation", () => {
  const unwanted = files.filter((name) => /\.(map|ts|mjs|md|json|ttf|woff|eot|otf)$/.test(name));
  expect(unwanted).toEqual([]);
});

test("every file in dist is referenced", () => {
  const references = [read("index.html"), read("theme.css"), read("vendor/katex/dist/katex.min.css")].join("\n");
  const unused = files.filter((name) => {
    if (name === "index.html" || /(^|\/)LICENSE/.test(name) || loadedByMathPlugin.includes(name)) return false;
    return !references.includes(name) && !references.includes(name.split("/").pop());
  });
  expect(unused).toEqual([]);
});

test("every dependency has its license file", () => {
  for (const name of ["vendor/reveal/LICENSE", "vendor/katex/LICENSE", "vendor/fonts/LICENSE-arimo"]) {
    expect(files).toContain(name);
  }
});

test("dist stays small", () => {
  const bytes = files.reduce((sum, name) => sum + statSync(join(dist, name)).size, 0);
  expect(bytes).toBeLessThan(1_200_000);
});

test("no page or style sheet points to another host", () => {
  const text = files.filter((name) => /\.(html|css)$/.test(name)).map(read).join("\n");
  expect(text.match(/(?:src|href)=["']https?:\/\/|url\(\s*["']?https?:\/\//g) ?? []).toEqual([]);
});
