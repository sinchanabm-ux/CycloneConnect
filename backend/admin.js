// Web API key: Firebase console > Project settings > General
const API_KEY = "AIzaSyB6ZilxaQkPj5g8g3UqqrwhIK6chwcE2OY";
const STATUSES = {
  assistance: ["Pending", "Reviewed", "Assigned", "Accepted", "In progress", "Completed"],
  volunteers: ["Pending", "Approved", "Deactivated"],
};
const HIDDEN = ["owner_uid", "client_id", "admin_uid"];
const $ = (id) => document.getElementById(id);
let token = "", tab = "assistance";
let data = { assistance: [], volunteers: [], assignments: [] };

function el(tag, text, onclick) {
  const node = document.createElement(tag);
  if (text !== undefined) node.textContent = text;
  if (onclick) node.onclick = () => run(onclick);
  return node;
}

async function run(task) {
  try { $("msg").textContent = ""; await task(); }
  catch (e) { $("msg").textContent = e.message; }
}

async function api(path, method = "GET", body) {
  const res = await fetch("/api/v1/admin/" + path, {
    method,
    headers: { Authorization: "Bearer " + token, "Content-Type": "application/json" },
    body: body && JSON.stringify(body),
  });
  if (res.status === 401) { $("login").hidden = false; $("app").hidden = true; }
  if (!res.ok) throw new Error((await res.json().catch(() => ({}))).detail || "HTTP " + res.status);
  return res.json();
}

async function load() {
  const names = Object.keys(data);
  const results = await Promise.all(names.map((n) => api(n)));
  names.forEach((n, i) => (data[n] = results[i]));
  const open = data.assistance.filter((r) => r.status !== "Completed").length;
  $("counts").textContent =
    `Active requests: ${open} · Completed: ${data.assistance.length - open} · ` +
    `Volunteers: ${data.volunteers.length} · ` +
    `Awaiting confirmation: ${data.assignments.filter((a) => a.status === "Assigned").length}`;
  render();
}

function statusSelect(row) {
  const select = el("select");
  STATUSES[tab].forEach((s) => select.add(new Option(s, s, false, s === row.status)));
  const name = tab;
  select.onchange = () => run(async () => {
    await api(`${name}/${row.id}`, "PATCH", { status: select.value });
    await load();
  });
  return select;
}

async function showSuggestions(request) {
  const list = await api(`assistance/${request.id}/suggestions`);
  const box = $("suggest");
  box.replaceChildren(el("h3", `Volunteers for request ${request.id} (${request.category}, ${request.location})`));
  if (!list.length) box.append(el("p", "No approved volunteers yet."));
  list.forEach((v) => {
    const label = el("label", ` ${v.name} · ${v.location} · ${v.skills} · ${v.availability || "no dates"}`);
    const check = el("input");
    check.type = "checkbox";
    check.value = v.id;
    label.prepend(check);
    box.append(label, el("br"));
  });
  box.append(el("button", "Confirm assignment", async () => {
    const ids = [...box.querySelectorAll("input:checked")].map((c) => Number(c.value));
    if (!ids.length) throw new Error("Select at least one volunteer");
    await api(`assistance/${request.id}/assign`, "POST", { volunteer_ids: ids });
    box.replaceChildren();
    await load();
  }), el("button", "Cancel", () => box.replaceChildren()));
}

function render() {
  const query = $("search").value.toLowerCase();
  const rows = data[tab].filter((r) => Object.values(r).join(" ").toLowerCase().includes(query));
  const table = $("table");
  table.replaceChildren();
  if (!rows.length) return table.append(el("caption", "Nothing to show"));
  const keys = Object.keys(rows[0]).filter((k) => !HIDDEN.includes(k));
  const head = table.insertRow();
  keys.forEach((k) => head.append(el("th", k.replace("_", " "))));
  rows.forEach((row) => {
    const tr = table.insertRow();
    keys.forEach((k) => {
      const cell = tr.insertCell();
      if (k === "status" && STATUSES[tab]) cell.append(statusSelect(row));
      else cell.textContent = k.endsWith("_at") ? new Date(row[k]).toLocaleString() : row[k];
    });
    if (tab === "assistance") tr.insertCell().append(el("button", "Assign", () => showSuggestions(row)));
  });
}

$("login").onsubmit = (event) => {
  event.preventDefault();
  run(async () => {
    const res = await fetch(
      "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=" + API_KEY,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: $("email").value, password: $("password").value, returnSecureToken: true }),
      });
    const body = await res.json();
    if (!res.ok) throw new Error(body.error?.message || "Sign-in failed");
    token = body.idToken;
    $("password").value = "";
    await load();
    $("login").hidden = true;
    $("app").hidden = false;
  });
};

document.querySelectorAll("[data-tab]").forEach((button) => (button.onclick = () => {
  document.querySelectorAll("[data-tab]").forEach((b) => b.classList.toggle("active", b === button));
  tab = button.dataset.tab;
  $("suggest").replaceChildren();
  render();
}));
$("search").oninput = render;
$("refresh").onclick = () => run(load);
