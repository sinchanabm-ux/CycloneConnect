const SDK = "https://www.gstatic.com/firebasejs/11.0.0/firebase-";
const config = {
  apiKey: "AIzaSyB6ZilxaQkPj5g8g3UqqrwhIK6chwcE2OY",
  authDomain: "cycloneconnect-10b07.firebaseapp.com",
  projectId: "cycloneconnect-10b07",
};
// Current status -> statuses the volunteer can move to
const NEXT = { Assigned: ["Accepted", "Declined"], Accepted: ["In progress"], "In progress": ["Completed"] };
const $ = (id) => document.getElementById(id);
$("login").onsubmit = (e) => e.preventDefault();

const [app, fa, fs] = await Promise.all(["app", "auth", "firestore"].map((n) => import(SDK + n + ".js")));
const firebase = app.initializeApp(config, "volunteer"); // separate login from the admin page
const auth = fa.getAuth(firebase), db = fs.getFirestore(firebase);
let stop = () => {};
const fail = (e) => ($("msg").textContent = e.message);

function el(tag, text) {
  const node = document.createElement(tag);
  node.textContent = text ?? "";
  return node;
}

async function move(a, status) {
  const batch = fs.writeBatch(db);
  batch.update(fs.doc(db, "assignments", a.id), { status });
  if (status !== "Declined") batch.update(fs.doc(db, "assistance", a.requestId), { status });
  await batch.commit();
}

function card(a) {
  const box = el("article");
  box.className = "card";
  const head = el("div");
  head.className = "card-header";
  const badge = el("span", a.status);
  badge.className = "badge";
  head.append(el("strong", a.category), badge);
  const phone = el("a", a.phone);
  phone.href = "tel:" + a.phone;
  box.append(head, el("p", a.requestName), el("p", a.location), el("p", a.description), phone, el("p"));
  (NEXT[a.status] || []).forEach((status) => {
    const button = el("button", status);
    button.onclick = () => move(a, status).catch(fail);
    box.lastChild.append(button, " ");
  });
  return box;
}

$("login").onsubmit = (e) => {
  e.preventDefault();
  $("msg").textContent = "";
  fa.signInWithEmailAndPassword(auth, $("email").value, $("password").value)
    .then(() => ($("password").value = "")).catch(fail);
};
$("google").onclick = () => {
  $("msg").textContent = "";
  const provider = new fa.GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  fa.signInWithPopup(auth, provider).catch(fail);
};
$("signout").onclick = () => fa.signOut(auth);

fa.onAuthStateChanged(auth, (user) => {
  stop();
  $("login").hidden = !!user;
  $("cards").hidden = $("signout").hidden = !user;
  $("cards").replaceChildren();
  if (!user) return;
  stop = fs.onSnapshot(
    fs.query(fs.collection(db, "assignments"), fs.where("volunteerUid", "==", user.uid)),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() })).sort((x, y) => y.createdAt - x.createdAt);
      $("cards").replaceChildren(...(list.length ? list.map(card) : [el("p", "Nothing assigned to you yet.")]));
    }, fail);
});