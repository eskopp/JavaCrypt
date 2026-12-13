// Takes a picture of every slide in two sizes (16:9 and a 4:3 projector) into screenshots/ for a look by eye.
import { chromium } from "@playwright/test";
import { mkdirSync } from "node:fs";

process.env.PORT = "4174";
await import("./serve.mjs");

const sizes = [
  { name: "1280x720", width: 1280, height: 720 },
  { name: "1024x768", width: 1024, height: 768 },
];

const browser = await chromium.launch();
mkdirSync("screenshots", { recursive: true });
for (const { name, width, height } of sizes) {
  const page = await browser.newPage({ viewport: { width, height } });
  await page.goto("http://127.0.0.1:4174/presentation/");
  await page.waitForFunction(() => document.querySelector(".reveal.ready"));
  const count = await page.evaluate(() => deck.getTotalSlides());
  for (let n = 1; n <= count; n++) {
    await page.goto(`http://127.0.0.1:4174/presentation/#/${n}`);
    await page.evaluate(() => document.fonts.ready);
    await page.addStyleTag({ content: ".toolbar { display: none !important; }" });
    await page.screenshot({ path: `screenshots/${name}-${String(n).padStart(2, "0")}.png` });
  }
  await page.close();
}
await browser.close();
console.log("screenshots/ is ready");
process.exit(0);
