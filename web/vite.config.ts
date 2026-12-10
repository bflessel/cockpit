import { createHash } from "node:crypto";
import { existsSync, readFileSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { defineConfig, type Plugin } from "vite";
import react from "@vitejs/plugin-react";

function stampServiceWorkerBuildId(): Plugin {
  let buildId = "";
  let outDir = "dist";
  return {
    name: "cockpit-sw-build-id",
    apply: "build",
    configResolved(config) {
      outDir = resolve(config.root, config.build.outDir);
    },
    generateBundle: {
      order: "post",
      handler(_options, bundle) {
        const hash = createHash("sha256");
        for (const fileName of Object.keys(bundle).sort()) {
          const output = bundle[fileName];
          hash.update(fileName);
          if (output.type === "asset" && fileName.endsWith(".html")) hash.update(output.source);
        }
        buildId = hash.digest("hex").slice(0, 12);
      },
    },
    closeBundle() {
      const serviceWorker = join(outDir, "sw.js");
      if (!existsSync(serviceWorker)) return;
      writeFileSync(serviceWorker, readFileSync(serviceWorker, "utf8").replace("__BUILD_ID__", buildId));
    },
  };
}

export default defineConfig({
  plugins: [react(), stampServiceWorkerBuildId()],
  server: { proxy: { "/api": "http://localhost:8080" } },
});
