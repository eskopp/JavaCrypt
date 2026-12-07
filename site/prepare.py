#!/usr/bin/env python3
"""Prepare the Hugo site: copy the Markdown documents of the repository into the site and render the slides.

The documents stay where they are, this script only copies them, adds the front matter and rewrites links.
Run from the repository root or from site/. Needs pdftoppm and pdftotext (poppler) for the slides.
Usage: python3 site/prepare.py [--pdf-dir DIR] [--docs-only]
"""
import argparse
import posixpath
import re
import shutil
import subprocess
import sys
from pathlib import Path

SITE = Path(__file__).resolve().parent
ROOT = SITE.parent
REPO_URL = "https://github.com/eskopp/JavaCrypt"

# Pages in sidebar order: (source file, URL name, title or None to use the first heading)
DOCS = [
    ("Readme.md", "usage", "Installation and usage"),
    ("docs/FORMAT.md", "format", None),
    ("docs/ARCHITECTURE.md", "architecture", None),
    ("SECURITY.md", "security", None),
    ("CHANGELOG.md", "changelog", None),
]

# The presentation: (name of the folder under static/slides, PDF built from presentation/)
PRESENTATIONS = [("javacrypt", "presentation/javacrypt.pdf")]
# PDFs offered for download: (file name, where the build leaves it)
PDFS = [("javacrypt.pdf", "presentation/javacrypt.pdf")]
SLIDE_WIDTH = 1600

LINK = re.compile(r"(?<!!)\[([^\]]*)\]\(([^)\s]+)\)")
ALERT = re.compile(r"^> \[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\]\n((?:>.*\n?)*)", re.MULTILINE)
ALERT_TYPES = {"NOTE": "info", "TIP": "info", "IMPORTANT": "important", "WARNING": "warning", "CAUTION": "error"}


def route(source: str, target: str) -> str:
    """Rewrite a link of a document so that it works on the site."""
    if re.match(r"^[a-z][a-z0-9+.-]*:", target) or target.startswith("#"):
        return target
    path, _, anchor = target.partition("#")
    resolved = posixpath.normpath(posixpath.join(posixpath.dirname(source), path))
    for src, name, _ in DOCS:
        if resolved == src:
            return f"/docs/{name}/" + (f"#{anchor}" if anchor else "")
    if resolved in (".", ""):
        return "/"
    kind = "tree" if (ROOT / resolved).is_dir() else "blob"
    return f"{REPO_URL}/{kind}/main/{resolved}"


def callouts(body: str) -> str:
    """GitHub alerts (> [!NOTE]) become callouts of the theme."""
    def convert(match: re.Match) -> str:
        text = "\n".join(line[1:].lstrip() if line.startswith(">") else line for line in match.group(2).splitlines())
        return f'{{{{< callout type="{ALERT_TYPES[match.group(1)]}" >}}}}\n{text.strip()}\n{{{{< /callout >}}}}\n'
    return ALERT.sub(convert, body)


def sync_docs() -> None:
    target_dir = SITE / "content" / "docs"
    for old in target_dir.glob("*.md"):
        if old.name != "_index.md":
            old.unlink()
    for weight, (source, name, title) in enumerate(DOCS, start=1):
        text = (ROOT / source).read_text(encoding="utf-8")
        match = re.match(r"#\s+(.+?)\s*\n", text)
        if not match:
            sys.exit(f"{source}: no title on the first line")
        page_title = (title or match.group(1)).replace('"', '\\"')
        body = LINK.sub(lambda m: f"[{m.group(1)}]({route(source, m.group(2))})", text[match.end():])
        body = callouts(body)
        front = f'---\ntitle: "{page_title}"\nweight: {weight}\n---\n'
        (target_dir / f"{name}.md").write_text(front + body.lstrip("\n"), encoding="utf-8")
    print(f"docs: {len(DOCS)} pages")


def find(relative: str, pdf_dir: Path | None) -> Path | None:
    candidates = [ROOT / relative]
    if pdf_dir:
        candidates.insert(0, pdf_dir / Path(relative).name)
    return next((c for c in candidates if c.is_file()), None)


def render_slides(pdf_dir: Path | None) -> None:
    for name, relative in PRESENTATIONS:
        pdf = find(relative, pdf_dir)
        out = SITE / "static" / "slides" / name
        shutil.rmtree(out, ignore_errors=True)
        out.mkdir(parents=True)
        if not pdf:
            sys.exit(f"slides: {relative} not found, build the presentation first")
        subprocess.run(["pdftoppm", "-png", "-scale-to-x", str(SLIDE_WIDTH), "-scale-to-y", "-1",
                        str(pdf), str(out / "slide")], check=True)
        pages = sorted(out.glob("slide-*.png"))
        for index, image in enumerate(pages, start=1):
            number = f"{index:02d}"
            image.rename(out / f"slide-{number}.png")
            subprocess.run(["pdftotext", "-f", str(index), "-l", str(index), "-layout", str(pdf),
                            str(out / f"slide-{number}.txt")], check=True)
        print(f"slides: {name}, {len(pages)} slides")


def copy_pdfs(pdf_dir: Path | None) -> None:
    out = SITE / "static" / "pdf"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    for name, relative in PDFS:
        pdf = find(relative, pdf_dir)
        if not pdf:
            sys.exit(f"pdf: {relative} not found, build the presentation first")
        shutil.copy2(pdf, out / name)
    print(f"pdf: {len(PDFS)} file")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pdf-dir", type=Path, help="folder with the built PDF (default: where the build leaves it)")
    parser.add_argument("--docs-only", action="store_true", help="only sync the documents, skip slides and PDF")
    args = parser.parse_args()
    sync_docs()
    if not args.docs_only:
        render_slides(args.pdf_dir)
        copy_pdfs(args.pdf_dir)


if __name__ == "__main__":
    main()
