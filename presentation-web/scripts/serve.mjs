// Serves dist/ at /presentation/ and the PDF at /pdf/javacrypt.pdf, the same addresses as on the project page.
import { createReadStream, existsSync, statSync } from "node:fs";
import { createServer } from "node:http";
import { dirname, extname, join, normalize } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const dist = join(root, "dist");
const pdf = join(root, "../presentation/javacrypt.pdf");
const port = Number(process.env.PORT ?? 8080);

const types = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".svg": "image/svg+xml",
  ".woff2": "font/woff2",
  ".pdf": "application/pdf",
};

function send(response, file) {
  response.writeHead(200, { "Content-Type": types[extname(file)] ?? "application/octet-stream" });
  createReadStream(file).pipe(response);
}

createServer((request, response) => {
  const path = decodeURIComponent(new URL(request.url, "http://localhost").pathname);
  if (path === "/") {
    response.writeHead(302, { Location: "/presentation/" }).end();
    return;
  }
  if (path === "/pdf/javacrypt.pdf" && existsSync(pdf)) {
    send(response, pdf);
    return;
  }
  if (path.startsWith("/presentation/")) {
    let file = normalize(join(dist, path.slice("/presentation/".length)));
    if (file.startsWith(dist) && existsSync(file) && statSync(file).isDirectory()) {
      file = join(file, "index.html");
    }
    if (file.startsWith(dist) && existsSync(file)) {
      send(response, file);
      return;
    }
  }
  response.writeHead(404, { "Content-Type": "text/plain" }).end("Not found");
}).listen(port, "127.0.0.1", () => {
  console.log(`http://127.0.0.1:${port}/presentation/`);
});
