const body = document.body;
const sections = document.querySelectorAll(".reveal .slides > section");

sections.forEach((section, index) => {
  const footer = document.createElement("footer");
  footer.className = "footer";
  footer.innerHTML = `<span class="page"></span><span class="text"></span>`;
  footer.querySelector(".page").textContent = index + 1;
  footer.querySelector(".text").textContent = `${section.dataset.section} | ${body.dataset.footer}`;
  section.append(footer);
});

const deck = new Reveal({
  width: 1280,
  height: 720,
  margin: 0,
  minScale: 0.1,
  maxScale: 4,
  center: false,
  controls: false,
  progress: false,
  slideNumber: false,
  hash: true,
  hashOneBasedIndex: true,
  transition: "none",
  backgroundTransition: "none",
  fragments: false,
  autoAnimate: false,
  overview: false,
  help: false,
  previewLinks: false,
  mouseWheel: false,
  scrollActivationWidth: null,
  plugins: [RevealMath.KaTeX],
  katex: {
    local: "vendor/katex",
    extensions: ["mhchem"],
    throwOnError: false,
    delimiters: [
      { left: "$$", right: "$$", display: true },
      { left: "\\[", right: "\\]", display: true },
      { left: "$", right: "$", display: false },
      { left: "\\(", right: "\\)", display: false },
    ],
  },
});

const toolbar = document.querySelector(".toolbar");
const current = toolbar.querySelector("[data-current]");
toolbar.querySelector("[data-total]").textContent = sections.length;

function updateCounter() {
  current.textContent = deck.getIndices().h + 1;
}

function toggleFullscreen() {
  if (document.fullscreenElement) {
    document.exitFullscreen();
  } else {
    document.documentElement.requestFullscreen();
  }
}

toolbar.addEventListener("click", (event) => {
  const action = event.target.closest("[data-action]")?.dataset.action;
  if (action === "prev") deck.prev();
  if (action === "next") deck.next();
  if (action === "fullscreen") toggleFullscreen();
});

let hideTimer;
function showToolbar() {
  toolbar.classList.remove("idle");
  clearTimeout(hideTimer);
  hideTimer = setTimeout(() => {
    if (!toolbar.contains(document.activeElement)) toolbar.classList.add("idle");
  }, 3000);
}
["mousemove", "touchstart", "focusin"].forEach((name) => document.addEventListener(name, showToolbar));

deck.on("slidechanged", updateCounter);
deck.on("ready", () => {
  updateCounter();
  showToolbar();
});
deck.initialize();
