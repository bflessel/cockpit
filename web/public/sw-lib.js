function chooseStrategy(method, url, mode, origin) {
  if (method !== "GET") return "bypass";
  const target = new URL(url);
  if (target.origin !== origin) return "bypass";
  if (target.pathname === "/api" || target.pathname.startsWith("/api/")) return "bypass";
  if (mode === "navigate") return "page";
  if (target.pathname.startsWith("/assets/")) return "asset";
  return "network";
}

function assetsReferencedBy(html) {
  return [...new Set(html.match(/\/assets\/[^"'\s)?#]+/g) ?? [])];
}

function staleCacheNames(names, currentName) {
  return names.filter((name) => name.startsWith("cockpit-") && name !== currentName);
}

function parsePushPayload(text) {
  const fallback = { title: "Cockpit", body: "", url: "/" };
  if (!text) return fallback;
  let data;
  try {
    data = JSON.parse(text);
  } catch {
    return { ...fallback, body: text };
  }
  if (!data || typeof data !== "object") return fallback;
  return {
    title: typeof data.title === "string" && data.title ? data.title : fallback.title,
    body: typeof data.body === "string" ? data.body : fallback.body,
    url: typeof data.url === "string" && data.url ? data.url : fallback.url,
  };
}

function sameOriginUrl(url, origin) {
  try {
    const target = new URL(url || "/", origin);
    return target.origin === origin ? target.href : origin + "/";
  } catch {
    return origin + "/";
  }
}
