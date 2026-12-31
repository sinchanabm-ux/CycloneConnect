"""Volunteer, assistance and assignment API (place in backend/)."""
import os, sqlite3, time
from contextlib import closing
from pathlib import Path
from typing import Literal, Optional

from fastapi import APIRouter, Depends, Header, HTTPException
from google.auth.transport import requests as g_requests
from google.oauth2 import id_token
from pydantic import BaseModel, Field

DB_PATH = Path(os.environ.get("CYCLONECONNECT_SOS_DB",
               str(Path(__file__).resolve().parent / "data" / "sos_requests.db")))
router = APIRouter(prefix="/api/v1")
Status = Literal["Pending", "Reviewed", "Assigned", "Accepted", "In progress", "Completed"]

SCHEMA = """
CREATE TABLE IF NOT EXISTS volunteers(id INTEGER PRIMARY KEY, owner_uid TEXT NOT NULL,
 client_id TEXT NOT NULL, name TEXT, phone TEXT, email TEXT, location TEXT, skills TEXT,
 availability TEXT, status TEXT DEFAULT 'Pending', created_at INTEGER, updated_at INTEGER,
 UNIQUE(owner_uid, client_id));
CREATE TABLE IF NOT EXISTS assistance(id INTEGER PRIMARY KEY, owner_uid TEXT NOT NULL,
 client_id TEXT NOT NULL, name TEXT, phone TEXT, location TEXT, category TEXT, priority TEXT,
 description TEXT, status TEXT DEFAULT 'Pending', created_at INTEGER, updated_at INTEGER,
 UNIQUE(owner_uid, client_id));
CREATE TABLE IF NOT EXISTS assignments(id INTEGER PRIMARY KEY,
 request_id INTEGER NOT NULL REFERENCES assistance(id),
 volunteer_id INTEGER NOT NULL REFERENCES volunteers(id), admin_uid TEXT,
 status TEXT DEFAULT 'Assigned', created_at INTEGER, updated_at INTEGER,
 UNIQUE(request_id, volunteer_id));
CREATE TABLE IF NOT EXISTS admin_log(at INTEGER, admin_uid TEXT, action TEXT);
"""

def now() -> int:
    return int(time.time() * 1000)

def db():
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    c = sqlite3.connect(DB_PATH, timeout=10)
    c.row_factory = sqlite3.Row
    c.executescript(SCHEMA)
    return c

def user(authorization: str = Header("")) -> str:
    project = os.environ.get("FIREBASE_PROJECT_ID")
    if not project:
        raise HTTPException(503, "FIREBASE_PROJECT_ID is not set")
    try:
        claims = id_token.verify_firebase_token(
            authorization.removeprefix("Bearer "), g_requests.Request(), audience=project)
        if claims["iss"] != f"https://securetoken.google.com/{project}":
            raise ValueError("issuer")
        return claims["sub"]
    except Exception:
        raise HTTPException(401, "Invalid or missing token")

def admin(uid: str = Depends(user)) -> str:
    if uid not in os.environ.get("ADMIN_UIDS", "").split(","):
        raise HTTPException(403, "Admin only")
    return uid

class Volunteer(BaseModel):
    client_id: str = Field(min_length=1, max_length=100)
    name: str = Field(min_length=1, max_length=100)
    phone: str = Field(min_length=5, max_length=20)
    email: str = ""
    location: str = ""
    skills: str = ""
    availability: str = ""

class Assistance(BaseModel):
    client_id: str = Field(min_length=1, max_length=100)
    name: str = Field(min_length=1, max_length=100)
    phone: str = Field(min_length=5, max_length=20)
    location: str = Field(min_length=1, max_length=300)
    category: str
    priority: str
    description: str = Field("", max_length=5000)

class StatusIn(BaseModel):
    status: Status

class VolunteerStatus(BaseModel):
    status: Literal["Pending", "Approved", "Deactivated"]

class AssignIn(BaseModel):
    volunteer_ids: list[int] = Field(min_length=1)

def insert(table: str, uid: str, data: dict):
    data = {**data, "owner_uid": uid, "created_at": now(), "updated_at": now()}
    with closing(db()) as c, c:
        c.execute(f"INSERT OR IGNORE INTO {table} ({','.join(data)}) "
                  f"VALUES ({','.join('?' * len(data))})", list(data.values()))
        return dict(c.execute(f"SELECT * FROM {table} WHERE owner_uid=? AND client_id=?",
                              (uid, data["client_id"])).fetchone())

def rows(sql: str, args=()):
    with closing(db()) as c:
        return [dict(r) for r in c.execute(sql, args)]

def change(sql: str, args, who: str, action: str):
    with closing(db()) as c, c:
        if c.execute(sql, args).rowcount == 0:
            raise HTTPException(404, "Not found")
        c.execute("INSERT INTO admin_log VALUES (?,?,?)", (now(), who, action))
    return {"ok": True}

@router.post("/volunteers")
def add_volunteer(v: Volunteer, uid: str = Depends(user)):
    return insert("volunteers", uid, v.model_dump())

@router.post("/assistance")
def add_assistance(a: Assistance, uid: str = Depends(user)):
    return insert("assistance", uid, a.model_dump())

@router.get("/me/{table}")
def mine(table: Literal["volunteers", "assistance"], uid: str = Depends(user)):
    return rows(f"SELECT * FROM {table} WHERE owner_uid=?", (uid,))

@router.get("/admin/{table}")
def list_all(table: Literal["volunteers", "assistance", "assignments"], _: str = Depends(admin)):
    return rows(f"SELECT * FROM {table} ORDER BY created_at DESC")

@router.patch("/admin/assistance/{item}")
def set_request(item: int, s: StatusIn, who: str = Depends(admin)):
    return change("UPDATE assistance SET status=?, updated_at=? WHERE id=?",
                  (s.status, now(), item), who, f"request {item} -> {s.status}")

@router.patch("/admin/volunteers/{item}")
def set_volunteer(item: int, s: VolunteerStatus, who: str = Depends(admin)):
    return change("UPDATE volunteers SET status=?, updated_at=? WHERE id=?",
                  (s.status, now(), item), who, f"volunteer {item} -> {s.status}")

@router.get("/admin/assistance/{item}/suggestions")
def suggest(item: int, _: str = Depends(admin)):
    req = rows("SELECT * FROM assistance WHERE id=?", (item,))
    if not req:
        raise HTTPException(404, "Not found")
    place, need = req[0]["location"].lower(), req[0]["category"].lower().split()
    def score(v):
        city = v["location"].split(",")[0].strip().lower()
        return 2 * bool(city and city in place) + any(w in v["skills"].lower() for w in need)
    found = rows("SELECT * FROM volunteers WHERE status='Approved'")
    return sorted(found, key=score, reverse=True)[:10]

@router.post("/admin/assistance/{item}/assign")
def assign(item: int, body: AssignIn, who: str = Depends(admin)):
    with closing(db()) as c, c:
        if not c.execute("SELECT 1 FROM assistance WHERE id=?", (item,)).fetchone():
            raise HTTPException(404, "Request not found")
        for vid in body.volunteer_ids:
            if not c.execute("SELECT 1 FROM volunteers WHERE id=? AND status='Approved'", (vid,)).fetchone():
                raise HTTPException(422, f"Volunteer {vid} is not approved")
            c.execute("INSERT OR IGNORE INTO assignments(request_id,volunteer_id,admin_uid,created_at,updated_at) "
                      "VALUES (?,?,?,?,?)", (item, vid, who, now(), now()))
        c.execute("UPDATE assistance SET status='Assigned', updated_at=? WHERE id=?", (now(), item))
        c.execute("INSERT INTO admin_log VALUES (?,?,?)", (now(), who, f"assigned {body.volunteer_ids} to {item}"))
    return {"ok": True}
