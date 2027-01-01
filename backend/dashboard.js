const config = {
  apiKey: "AIzaSyB6ZilxaQkPj5g8g3UqqrwhIK6chwcE2OY",
  authDomain: "cycloneconnect-10b07.firebaseapp.com",
  projectId: "cycloneconnect-10b07",
};
const SDK = "https://www.gstatic.com/firebasejs/11.0.0/firebase-";
const signIn = document.createElement("form");
signIn.innerHTML = '<input type="email" placeholder="Admin email" required> <input type="password" placeholder="Password" required> <button>Sign in</button> <span></span>';
document.body.prepend(signIn);
const session = (async () => {
  const [app, sdk] = await Promise.all(["app", "auth"].map((n) => import(SDK + n + ".js")));
  const auth = sdk.getAuth(app.initializeApp(config));
  sdk.onAuthStateChanged(auth, (user) => { signIn.hidden = !!user; if (user) fetchSos(); });
  signIn.onsubmit = async (event) => {
    event.preventDefault();
    const [email, password] = signIn.querySelectorAll("input");
    try { await sdk.signInWithEmailAndPassword(auth, email.value, password.value); password.value = ""; }
    catch (err) { signIn.querySelector("span").textContent = "Sign-in failed"; }
  };
  await auth.authStateReady();
  return auth;
})();
async function authFetch(url, options = {}) {
  const user = (await session).currentUser;
  if (!user) throw new Error("Sign in required");
  return fetch(url, { ...options, headers: { Authorization: `Bearer ${await user.getIdToken()}` } });
}
const API_URL = "/api/v1/sos";
const REFRESH_INTERVAL_MS = 30000;

let allRequests = [];
let activePriority = "ALL";
let countdown = REFRESH_INTERVAL_MS / 1000;

const container = document.getElementById("cardsContainer");
const statusText = document.getElementById("statusText");
const searchInput = document.getElementById("searchInput");
const refreshBtn = document.getElementById("refreshBtn");

function normalizePriority(item) {
  const raw = String(item.priority ?? item.priority_label ?? item.level ?? "").toUpperCase();
  if (raw.includes("CRIT")) return "CRITICAL";
  if (raw.includes("HIGH")) return "HIGH";
  if (raw.includes("MED")) return "MEDIUM";
  if (raw.includes("LOW")) return "LOW";
  // Unclassified or missing: treated as High, like in the app, so it is never overlooked.
  return "HIGH";
}

function priorityLabel(item) {
  const raw = String(item.priority ?? item.priority_label ?? item.level ?? "").toUpperCase();
  return /CRIT|HIGH|MED|LOW/.test(raw) ? normalizePriority(item) : "UNCLASSIFIED — HIGH";
}

function getCoords(item) {
  const lat = item.latitude ?? item.lat ?? item.location?.lat ?? item.location?.latitude;
  const lon = item.longitude ?? item.lon ?? item.lng ?? item.location?.lon ?? item.location?.lng ?? item.location?.longitude;
  if (lat !== undefined && lon !== undefined && lat !== null && lon !== null && lat !== "" && lon !== "") {
    return { lat: Number(lat), lon: Number(lon) };
  }
  return null;
}

function getRequestId(item) {
  return item.request_id ?? item.id ?? item.sender_id ?? item.sender ?? item.device_id ?? "";
}

function formatTime(item) {
  const ts = item.timestamp ?? item.created_at ?? item.sent_at ?? item.received_at;
  if (ts === undefined || ts === null || ts === "") return "Unknown time";
  const numeric = typeof ts === "number" ? ts : Number(ts);
  const ms = !Number.isNaN(numeric) && numeric > 0 && numeric < 1e12 ? numeric * 1000 : ts;
  const d = new Date(ms);
  return Number.isNaN(d.getTime()) ? String(ts) : d.toLocaleString();
}

async function deleteRequest(requestId, buttonEl) {
  if (!requestId) return;
  if (!window.confirm(`Delete SOS request "${requestId}"?`)) return;

  buttonEl.disabled = true;
  buttonEl.textContent = "Deleting...";

  try {
    const res = await authFetch(`${API_URL}/${encodeURIComponent(requestId)}`, {
      method: "DELETE"
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);

    allRequests = allRequests.filter((item) => String(getRequestId(item)) !== String(requestId));
    updateCounts();
    render();
    statusText.textContent = `Deleted ${requestId} · ${new Date().toLocaleTimeString()}`;
  } catch (err) {
    buttonEl.disabled = false;
    buttonEl.textContent = "Delete";
    alert(`Could not delete ${requestId}: ${err.message}`);
  }
}

function updateCounts() {
  const counts = { ALL: allRequests.length, CRITICAL: 0, HIGH: 0, MEDIUM: 0, LOW: 0 };
  for (const req of allRequests) {
    counts[normalizePriority(req)]++;
  }
  document.getElementById("count-all").textContent = counts.ALL;
  document.getElementById("count-critical").textContent = counts.CRITICAL;
  document.getElementById("count-high").textContent = counts.HIGH;
  document.getElementById("count-medium").textContent = counts.MEDIUM;
  document.getElementById("count-low").textContent = counts.LOW;
}

function escapeHtml(str) {
  return String(str)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function render() {
  const query = searchInput.value.trim().toLowerCase();
  const filtered = allRequests.filter((item) => {
    const p = normalizePriority(item);
    if (activePriority !== "ALL" && p !== activePriority) return false;
    if (!query) return true;
    return JSON.stringify(item).toLowerCase().includes(query);
  });

  if (filtered.length === 0) {
    container.innerHTML = `<div class="empty">No matching emergency requests found.</div>`;
    return;
  }

  container.innerHTML = filtered.map((item) => {
    const priority = normalizePriority(item);
    const message = escapeHtml(item.message ?? item.text ?? item.body ?? "(No message provided)");
    const rawId = getRequestId(item);
    const sender = escapeHtml(rawId || "Unknown");
    const timeStr = escapeHtml(formatTime(item));
    const coords = getCoords(item);

    const deleteBtnHtml = rawId
      ? `<button class="btn-delete" type="button" data-delete-id="${escapeHtml(rawId)}">Delete</button>`
      : "";

    const mapsHtml = coords
      ? `<a class="map-link" href="https://www.google.com/maps?q=${coords.lat},${coords.lon}" target="_blank" rel="noopener noreferrer">
           Open Map (${coords.lat.toFixed(4)}, ${coords.lon.toFixed(4)}) &nearr;
         </a>`
      : `<span>No GPS coordinates</span>`;

    return `
      <article class="card">
        <div class="card-header">
          <span class="badge ${priority.toLowerCase()}">${priorityLabel(item)}</span>
          <div class="card-actions">
            <span class="timestamp">${timeStr}</span>
            ${deleteBtnHtml}
          </div>
        </div>
        <div class="message">${message}</div>
        <div class="meta">
          <span>ID / Sender: <strong>${sender}</strong></span>
          ${mapsHtml}
        </div>
      </article>
    `;
  }).join("");
}

async function fetchSos() {
  try {
    statusText.textContent = "Syncing...";
    const res = await authFetch(API_URL, { cache: "no-store" });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    allRequests = Array.isArray(data)
      ? data
      : (data.items ?? data.requests ?? data.data ?? data.sos_requests ?? []);
    updateCounts();
    render();
    countdown = REFRESH_INTERVAL_MS / 1000;
    statusText.textContent = `Updated ${new Date().toLocaleTimeString()} · Next in ${countdown}s`;
  } catch (err) {
    container.innerHTML = `<div class="error">Failed to load data from <code>${API_URL}</code> (${escapeHtml(err.message)}).</div>`;
    statusText.textContent = "Sync failed · Retrying in 30s";
  }
}

document.getElementById("filterGroup").addEventListener("click", (e) => {
  const btn = e.target.closest(".filter-btn");
  if (!btn) return;
  document.querySelectorAll(".filter-btn").forEach((b) => b.classList.remove("active"));
  btn.classList.add("active");
  activePriority = btn.dataset.priority;
  render();
});

container.addEventListener("click", (e) => {
  const btn = e.target.closest(".btn-delete");
  if (!btn) return;
  deleteRequest(btn.dataset.deleteId, btn);
});

searchInput.addEventListener("input", render);
refreshBtn.addEventListener("click", fetchSos);

fetchSos();
setInterval(fetchSos, REFRESH_INTERVAL_MS);
setInterval(() => {
  if (countdown > 0) countdown--;
  if (statusText.textContent.includes("Next in")) {
    statusText.textContent = statusText.textContent.replace(/Next in \d+s/, `Next in ${countdown}s`);
  }
}, 1000);