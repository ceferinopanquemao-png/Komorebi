import { defineConfig } from "vite";
import path from "node:path";
const modules = path.resolve("node_modules");
export default defineConfig({
  base: "./",
  resolve: {
    dedupe: [
      "@tiptap/core",
      "@tiptap/pm",
      "@tiptap/starter-kit",
      "@tiptap/extension-placeholder",
    ],
    alias: Object.fromEntries(
      [
        "@tiptap/core",
        "@tiptap/starter-kit",
        "@tiptap/extension-placeholder",
        "marked",
        "turndown",
        "lucide",
        "dompurify",
        "aws4fetch",
        "@noble/hashes",
      ].map((name) => [name, path.join(modules, name)]),
    ),
  },
  build: { target: "chrome110", minify: false },
  server: { fs: { allow: [path.resolve("../..")] } },
});
