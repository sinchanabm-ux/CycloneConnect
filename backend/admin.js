// Admin page backed by Cloud Firestore
const config = {
  apiKey: "AIzaSyB6ZilxaQkPj5g8g3UqqrwhIK6chwcE2OY",
  authDomain: "cycloneconnect-10b07.firebaseapp.com",
  projectId: "cycloneconnect-10b07",
};
const SDK = "https://www.gstatic.com/firebasejs/11.0.0/firebase-";
const STATUSES = {
  assistance: ["Pending", "Reviewed", "Assigned", "Accepted", "In progress", "Completed"],
  volunteers: ["Pending", "Approved", "Deactivated"],
  assignments: ["Assigned", "Accepted", "In progress", "Completed", "Declined"],
};
const COLUMNS = {
  assistance: ["name", "phone", "location", "category", "priority", "description", "status", "createdAt"],
  volunteers: ["name", "phone", "location", "skills", "availability", "status", "createdAt"],
  assignments: ["requestName", "volunteerName", "status", "createdAt"],
};
const $ = (id) => document.getElementById(id);
let tab = "assistance", fs, db, auth, fa, stop = [];
const data = { assistance: [], volunteers: [], assignments: [] };

$("login").onsubmit = (event) => event.preventDefault();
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

function update() {
  const open = data.assistance.filter((r) => r.status !== "Completed").length;
  const icons = ["M12 3 2 21h20L12 3zm0 7v5", "M4 12l5 5L20 6",
    "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM2 21c0-8 14-8 14 0", "M12 7v5l3 3M12 3a9 9 0 1 0 .1 0"];
  const stats = [["Active requests", open], ["Completed", data.assistance.length - open],
    ["Volunteers", data.volunteers.length],
    ["Awaiting confirmation", data.assignments.filter((a) => a.status === "Assigned").length]];
  $("counts").replaceChildren(...stats.map(([name, value], i) => {
    const card = el("div");
    card.className = "stat";
    card.innerHTML = `<svg class="icon" viewBox="0 0 24 24"><path d="${icons[i]}"/></svg>`;
    card.append(el("b", value), el("span", name));
    return card;
  }));
  render();
}

function statusSelect(row) {
  const select = el("select");
  STATUSES[tab].forEach((s) => select.add(new Option(s, s, false, s === row.status)));
  const name = tab;
  select.onchange = () => run(async () => {
    await fs.updateDoc(fs.doc(db, name, row.id), { status: select.value });
  });
  return select;
}

async function showSuggestions(request) {
  const place = request.location.toLowerCase(), need = request.category.toLowerCase().split(" ");
  const score = (v) => 2 * place.includes(v.location.split(",")[0].trim().toLowerCase()) +
    need.some((w) => v.skills.toLowerCase().includes(w));
  const list = data.volunteers.filter((v) => v.status === "Approved").sort((a, b) => score(b) - score(a));
  const box = $("suggest");
  box.replaceChildren(el("h3", `Volunteers for ${request.name} (${request.category}, ${request.location})`));
  if (!list.length) box.append(el("p", "No approved volunteers yet."));
  list.forEach((v) => {
    const label = el("label", ` ${v.name} · ${v.location} · ${v.skills} · ${v.availability || "no dates"}`);
    const check = el("input");
    check.type = "checkbox";
    check.value = v.id;
    check.dataset.name = v.name;
    check.dataset.uid = v.ownerUid;
    label.prepend(check);
    box.append(label, el("br"));
  });
  box.append(el("button", "Confirm assignment", async () => {
    const picked = [...box.querySelectorAll("input:checked")];
    if (!picked.length) throw new Error("Select at least one volunteer");
    const batch = fs.writeBatch(db);
    picked.forEach((c) => batch.set(fs.doc(db, "assignments", `${request.id}_${c.value}`), {
      requestId: request.id, volunteerId: c.value, requestName: request.name,
      volunteerName: c.dataset.name, volunteerUid: c.dataset.uid, status: "Assigned",
      phone: request.phone, location: request.location, category: request.category,
      description: request.description || "", createdAt: Date.now(),
    }));
    batch.update(fs.doc(db, "assistance", request.id),
      { status: "Assigned", volunteerUids: fs.arrayUnion(...picked.map((c) => c.dataset.uid)) });
    await batch.commit();
    box.replaceChildren();
  }), el("button", "Cancel", () => box.replaceChildren()));
}

// Create and update share one form
function editRecord(row) {
  const name = tab, box = $("suggest"), inputs = {};
  box.replaceChildren(el("h3", (row ? "Edit " : "Add ") + (name === "volunteers" ? "volunteer" : "request")));
  COLUMNS[name].filter((k) => k !== "status" && k !== "createdAt").forEach((k) => {
    inputs[k] = el("input");
    inputs[k].placeholder = k;
    inputs[k].value = row?.[k] ?? "";
    box.append(inputs[k], " ");
  });
  box.append(el("br"), el("button", "Save", async () => {
    const values = Object.fromEntries(Object.entries(inputs).map(([k, i]) => [k, i.value.trim()]));
    if (!values.name || !values.phone || !values.location) throw new Error("Name, phone and location are required");
    if (row) await fs.updateDoc(fs.doc(db, name, row.id), values);
    else await fs.addDoc(fs.collection(db, name),
      { ...values, ownerUid: auth.currentUser.uid, status: "Pending", createdAt: Date.now() });
    box.replaceChildren();
  }), el("button", "Cancel", () => box.replaceChildren()));
}

// Deleting also removes linked assignments
async function removeRecord(row) {
  if (!confirm(`Delete this record (${row.name || row.volunteerName})?`)) return;
  const name = tab, batch = fs.writeBatch(db);
  const gone = data.assignments.filter((a) =>
    name === "assignments" ? a.id === row.id : a.requestId === row.id || a.volunteerId === row.id);
  gone.forEach((a) => batch.delete(fs.doc(db, "assignments", a.id)));
  if (name !== "assignments") batch.delete(fs.doc(db, name, row.id));
  data.assistance
    .filter((r) => r.status === "Assigned" && !(name === "assistance" && r.id === row.id))
    .filter((r) => gone.some((a) => a.requestId === r.id))
    .filter((r) => !data.assignments.some((a) => a.requestId === r.id && !gone.includes(a)))
    .forEach((r) => batch.update(fs.doc(db, "assistance", r.id), { status: "Reviewed" }));
  gone.filter((a) => a.volunteerUid && !(name === "assistance" && a.requestId === row.id))
    .filter((a) => data.assistance.some((r) => r.id === a.requestId))
    .forEach((a) => batch.update(fs.doc(db, "assistance", a.requestId),
      { volunteerUids: fs.arrayRemove(a.volunteerUid) }));
  await batch.commit();
}

const addButton = el("button", "+ Add new", () => editRecord());
document.querySelector(".filters").append(addButton);

function render() {
  addButton.hidden = tab === "assignments";
  const query = $("search").value.toLowerCase();
  const rows = data[tab].filter((r) => Object.values(r).join(" ").toLowerCase().includes(query));
  const table = $("table");
  table.replaceChildren();
  if (!rows.length) return table.append(el("caption", "Nothing to show"));
  const keys = COLUMNS[tab];
  const head = table.insertRow();
  keys.forEach((k) => head.append(el("th", k.replace(/[A-Z]/g, " $&"))));
  rows.forEach((row) => {
    const tr = table.insertRow();
    keys.forEach((k) => {
      const cell = tr.insertCell();
      if (k === "status" && STATUSES[tab]) cell.append(statusSelect(row));
      else cell.textContent = k === "createdAt" ? new Date(row[k]).toLocaleString() : row[k];
    });
    const actions = tr.insertCell();
    if (tab === "assistance") actions.append(el("button", "Assign", () => showSuggestions(row)), " ");
    if (tab !== "assignments") actions.append(el("button", "Edit", () => editRecord(row)), " ");
    const remove = el("button", "Delete", () => removeRecord(row));
    remove.className = "btn-delete";
    actions.append(remove);
  });
}

document.querySelectorAll("[data-tab]").forEach((button) => (button.onclick = () => {
  document.querySelectorAll("[data-tab]").forEach((b) => b.classList.toggle("active", b === button));
  tab = button.dataset.tab;
  $("suggest").replaceChildren();
  render();
}));
$("search").oninput = render;
$("refresh").onclick = () => run(async () => render());

function listen() {
  stop = Object.keys(data).map((name) => fs.onSnapshot(
    fs.query(fs.collection(db, name), fs.orderBy("createdAt", "desc")),
    (snap) => { data[name] = snap.docs.map((d) => ({ id: d.id, ...d.data() })); update(); },
    (error) => ($("msg").textContent = error.message)));
}

run(async () => {
  const [app, authSdk, store] = await Promise.all(
    ["app", "auth", "firestore"].map((n) => import(SDK + n + ".js")));
  const firebase = app.initializeApp(config);
  fa = authSdk; fs = store;
  auth = fa.getAuth(firebase);
  db = fs.getFirestore(firebase);
  $("login").onsubmit = (event) => {
    event.preventDefault();
    run(async () => {
      await fa.signInWithEmailAndPassword(auth, $("email").value, $("password").value);
      $("password").value = "";
    });
  };
  fa.onAuthStateChanged(auth, (user) => {
    stop.forEach((s) => s());
    $("login").hidden = !!user;
    $("app").hidden = !user;
    if (user) listen();
  });
});