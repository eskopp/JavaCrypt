#!/usr/bin/env python3
"""Prepare the Hugo site: copy the Markdown documents of the repository into the site.

The documents stay where they are, this script only copies them, adds the front matter and rewrites links.
Run from the repository root or from site/. Usage: python3 site/prepare.py
"""
import posixpath
import re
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


if __name__ == "__main__":
    sync_docs()
