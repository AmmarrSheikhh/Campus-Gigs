export async function api(path, options = {}) {
  const response = await fetch(path, {
    ...options,
    headers: { "Content-Type": "application/json", ...(options.headers || {}) }
  });
  if (!response.ok) {
    const isLocalHost = location.hostname === "localhost" || location.hostname === "127.0.0.1";
    if (path.startsWith("/api/") && isLocalHost && location.port !== "7070"
        && (response.status === 404 || response.status === 501)) {
      throw new Error("The Java API is not running on this preview server. Start Campus Gigs and open http://localhost:7070.");
    }
    const body = await response.json().catch(() => ({ error: "Request failed" }));
    throw new Error(body.error || `Request failed (${response.status})`);
  }
  return response.status === 204 ? null : response.json();
}
