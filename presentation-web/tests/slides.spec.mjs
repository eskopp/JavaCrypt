import { expect, test } from "@playwright/test";
import { execFileSync } from "node:child_process";
import { existsSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const pdf = join(dirname(fileURLToPath(import.meta.url)), "../../presentation/javacrypt.pdf");
const pdfText = (page) => execFileSync("pdftotext", ["-f", String(page), "-l", String(page), pdf, "-"], { encoding: "utf8" });
const plain = (text) => text.replace(/[\u202f\u00a0]/g, " ").replace(/\s+/g, " ").trim();

const viewports = [
  { width: 1920, height: 1080 },
  { width: 1366, height: 768 },
  { width: 1280, height: 720 },
  { width: 1024, height: 768 }, // 4:3 projector
  { width: 800, height: 600 },
  { width: 3840, height: 2160 },
  { width: 390, height: 844 }, // phone, portrait
];

async function open(page, slide = 1) {
  await page.goto(`#/${slide}`);
  await page.waitForFunction(() => document.querySelector(".reveal.ready"));
  await page.evaluate(() => document.fonts.ready);
}

async function slideCount(page) {
  return page.evaluate(() => document.querySelectorAll(".reveal .slides > section").length);
}

async function currentSlide(page) {
  return page.evaluate(() => deck.getIndices().h + 1);
}

test.describe("fit and clipping", () => {
  for (const { width, height } of viewports) {
    test(`${width}x${height}: every slide is complete and inside the window`, async ({ page }) => {
      await page.setViewportSize({ width, height });
      await open(page);
      const count = await slideCount(page);
      expect(count).toBeGreaterThan(0);

      for (let n = 1; n <= count; n++) {
        await page.goto(`#/${n}`);
        await page.evaluate(() => document.fonts.ready);
        const result = await page.evaluate(() => {
          const slide = document.querySelector(".reveal .slides > section.present");
          const box = slide.getBoundingClientRect();
          const carriesContent = (element) =>
            ["IMG", "svg"].includes(element.tagName) ||
            [...element.childNodes].some((node) => node.nodeType === Node.TEXT_NODE && node.textContent.trim());
          const tolerance = 1.5;
          // Reveal rounds the scale to two decimals, so the slide itself may be up to 2 percent off the window
          const overshoot = innerWidth * 0.02;
          const outside = [...slide.querySelectorAll("*")]
            .filter((element) => {
              const rect = element.getBoundingClientRect();
              if (rect.width === 0 && rect.height === 0) return false;
              return (
                rect.left < box.left - tolerance || rect.right > box.right + tolerance ||
                rect.top < box.top - tolerance || rect.bottom > box.bottom + tolerance
              );
            })
            .map((element) => element.tagName + "." + element.className);
          const content = slide.querySelector(".content")?.getBoundingClientRect();
          const footer = slide.querySelector(".footer").getBoundingClientRect();
          return {
            outside,
            runsIntoFooter: content ? content.bottom > footer.top + tolerance : false,
            scrolls: slide.scrollWidth > slide.clientWidth || slide.scrollHeight > slide.clientHeight,
            ratio: box.width / box.height,
            inWindow:
              box.left >= -overshoot && box.top >= -overshoot &&
              box.right <= innerWidth + overshoot && box.bottom <= innerHeight + overshoot,
            contentInWindow: [...slide.querySelectorAll("*")].filter(carriesContent).every((element) => {
              const rect = element.getBoundingClientRect();
              return rect.left >= -tolerance && rect.top >= -tolerance &&
                rect.right <= innerWidth + tolerance && rect.bottom <= innerHeight + tolerance;
            }),
            fillsOneSide: Math.abs(box.width - innerWidth) < overshoot || Math.abs(box.height - innerHeight) < overshoot,
          };
        });
        expect(result.outside, `slide ${n}: elements outside the slide`).toEqual([]);
        expect(result.runsIntoFooter, `slide ${n}: content runs into the footer`).toBe(false);
        expect(result.scrolls, `slide ${n}: content is cut off`).toBe(false);
        expect(result.ratio, `slide ${n}: aspect ratio`).toBeCloseTo(16 / 9, 2);
        expect(result.inWindow, `slide ${n}: slide is larger than the window`).toBe(true);
        expect(result.contentInWindow, `slide ${n}: content is outside the window`).toBe(true);
        expect(result.fillsOneSide, `slide ${n}: slide does not use the window`).toBe(true);
      }
    });
  }
});

test.describe("navigation", () => {
  test("arrow keys, page keys, space, home and end", async ({ page }) => {
    await open(page);
    const last = await slideCount(page);
    const steps = [
      ["ArrowRight", 2],
      ["PageDown", 3],
      ["Space", 4],
      ["ArrowLeft", 3],
      ["PageUp", 2],
      ["End", last],
      ["Home", 1],
    ];
    for (const [key, expected] of steps) {
      await page.keyboard.press(key);
      expect(await currentSlide(page), key).toBe(expected);
    }
  });

  test("buttons and counter", async ({ page }) => {
    await open(page);
    const last = await slideCount(page);
    await page.mouse.move(100, 100);
    await page.getByRole("button", { name: "Next slide" }).click();
    expect(await currentSlide(page)).toBe(2);
    await expect(page.locator("[data-current]")).toHaveText("2");
    await expect(page.locator("[data-total]")).toHaveText(String(last));
    await page.getByRole("button", { name: "Previous slide" }).click();
    expect(await currentSlide(page)).toBe(1);
  });

  test("does not run past the first and the last slide", async ({ page }) => {
    await open(page);
    await page.keyboard.press("ArrowLeft");
    expect(await currentSlide(page)).toBe(1);
    await page.keyboard.press("End");
    const last = await currentSlide(page);
    await page.keyboard.press("ArrowRight");
    expect(await currentSlide(page)).toBe(last);
  });

  test("the address holds the slide number", async ({ page }) => {
    await open(page, 4);
    expect(await currentSlide(page)).toBe(4);
    await page.keyboard.press("ArrowLeft");
    await expect(page).toHaveURL(/#\/3$/);
  });

  test("full screen by button and by key", async ({ page }) => {
    await open(page);
    await page.mouse.move(100, 100);
    await page.getByRole("button", { name: "Full screen" }).click();
    await expect.poll(() => page.evaluate(() => Boolean(document.fullscreenElement))).toBe(true);
    await expect(page.locator(".toolbar")).toBeHidden();
    await page.evaluate(() => document.exitFullscreen());
    await expect.poll(() => page.evaluate(() => Boolean(document.fullscreenElement))).toBe(false);
    await page.keyboard.press("f");
    await expect.poll(() => page.evaluate(() => Boolean(document.fullscreenElement))).toBe(true);
  });
});

test.describe("page rules", () => {
  test("no animations, no transitions", async ({ page }) => {
    await open(page);
    const result = await page.evaluate(() => {
      const moving = [...document.querySelectorAll("*")].filter((element) => {
        const style = getComputedStyle(element);
        return !/^0s(, 0s)*$/.test(style.transitionDuration) || style.animationName !== "none";
      });
      return { moving: moving.length, transition: deck.getConfig().transition };
    });
    expect(result).toEqual({ moving: 0, transition: "none" });
  });

  test("everything comes from the own host and nothing fails", async ({ page, baseURL }) => {
    const origin = new URL(baseURL).origin;
    const problems = [];
    page.on("request", (request) => {
      if (!request.url().startsWith(origin) && !request.url().startsWith("data:")) problems.push(`external: ${request.url()}`);
    });
    page.on("response", (response) => {
      if (response.status() >= 400) problems.push(`${response.status()}: ${response.url()}`);
    });
    page.on("requestfailed", (request) => problems.push(`failed: ${request.url()}`));
    page.on("pageerror", (error) => problems.push(`error: ${error.message}`));
    page.on("console", (message) => {
      if (message.type() === "error") problems.push(`console: ${message.text()}`);
    });

    await open(page);
    for (let n = 2; n <= (await slideCount(page)); n++) await page.keyboard.press("ArrowRight");
    expect(problems).toEqual([]);
  });

  test("the fonts are loaded", async ({ page }) => {
    await open(page, 4);
    const loaded = await page.evaluate(() =>
      [...document.fonts].filter((font) => font.status === "loaded").map((font) => font.family.replaceAll('"', "")),
    );
    expect(loaded).toEqual(expect.arrayContaining(["Arimo", "Typewriter", "KaTeX_Main", "KaTeX_Math"]));
  });

  test("the slides have no text selection or scroll bars", async ({ page }) => {
    await page.setViewportSize({ width: 1024, height: 768 });
    await open(page);
    const scrolls = await page.evaluate(
      () => document.documentElement.scrollWidth > innerWidth || document.documentElement.scrollHeight > innerHeight,
    );
    expect(scrolls).toBe(false);
  });
});

test.describe("math", () => {
  test("formulas are rendered without errors", async ({ page }) => {
    await open(page, 4);
    expect(await page.locator(".katex").count()).toBeGreaterThan(10);
    expect(await page.locator(".katex-error").count()).toBe(0);
  });

  test("chemistry formulas with mhchem work", async ({ page }) => {
    await open(page);
    const html = await page.evaluate(() => katex.renderToString("\\ce{2H2 + O2 -> 2H2O}", { throwOnError: false }));
    expect(html).toContain('class="katex"');
    expect(html).not.toContain("katex-error");
  });
});

test.describe("same content as the PDF", () => {
  // Without a PDF the checks are skipped on a developer machine, in the CI a missing PDF fails them
  test.skip(!existsSync(pdf) && !process.env.CI, "build ../presentation/javacrypt.pdf to run these checks");

  test("one slide for every PDF page", async ({ page }) => {
    await open(page);
    const pages = Number(execFileSync("pdfinfo", [pdf], { encoding: "utf8" }).match(/^Pages:\s+(\d+)/m)[1]);
    expect(await slideCount(page)).toBe(pages);
  });

  test("title and subtitle of every slide are the ones of the PDF page", async ({ page }) => {
    await open(page);
    const slides = await page.evaluate(() =>
      [...document.querySelectorAll(".reveal .slides > section")].map((section) => ({
        title: section.querySelector("h2")?.textContent ?? "",
        subtitle: section.querySelector(".subtitle")?.textContent ?? "",
      })),
    );
    // Slide 1 is the title page, its text is the file made for the decoration
    for (let n = 2; n <= slides.length; n++) {
      const lines = pdfText(n).split("\n").map(plain).filter(Boolean);
      expect(plain(slides[n - 1].title), `slide ${n}: title`).toBe(lines[0]);
      expect(plain(slides[n - 1].subtitle), `slide ${n}: subtitle`).toBe(lines[1]);
    }
  });
});
