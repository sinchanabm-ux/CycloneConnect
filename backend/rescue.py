"""Authenticated volunteer, assistance and SOS assignment API."""
import os, sqlite3, time
from contextlib import closing
from pathlib import Path
from typing import Literal
from datetime import datetime, timezone
from fastapi import APIRouter, Depends, Header, HTTPException
from google.auth.transport import requests as g_requests
from google.oauth2 import id_token
from pydantic import BaseModel, Field

DB_PATH = Path(os.environ.get("CYCLONECONNECT_SOS_DB", str(Path(__file__).resolve().parent / "data" / "sos_requests.db")))
router = APIRouter(prefix="/api/v1")
Status = Literal["Pending", "Reviewed", "Assigned", "Accepted", "In progress", "Completed"]
SCHEMA = """
CREATE TABLE IF NOT EXISTS volunteers(id INTEGER PRIMARY KEY, owner_uid TEXT NOT NULL, client_id TEXT NOT NULL, name TEXT, phone TEXT, email TEXT, location TEXT, skills TEXT, availability TEXT, status TEXT DEFAULT 'Pending', created_at INTEGER, updated_at INTEGER, UNIQUE(owner_uid, client_id));
CREATE TABLE IF NOT EXISTS assistance(id INTEGER PRIMARY KEY, owner_uid TEXT NOT NULL, client_id TEXT NOT NULL, name TEXT, phone TEXT, location TEXT, category TEXT, priority TEXT, description TEXT, status TEXT DEFAULT 'Pending', created_at INTEGER, updated_at INTEGER, UNIQUE(owner_uid, client_id));
CREATE TABLE IF NOT EXISTS assignments(id INTEGER PRIMARY KEY, request_id INTEGER NOT NULL REFERENCES assistance(id), volunteer_id INTEGER NOT NULL REFERENCES volunteers(id), admin_uid TEXT, status TEXT DEFAULT 'Assigned', created_at INTEGER, updated_at INTEGER, UNIQUE(request_id, volunteer_id));
CREATE TABLE IF NOT EXISTS sos_assignments(id INTEGER PRIMARY KEY, request_id TEXT NOT NULL REFERENCES sos_requests(request_id) ON DELETE CASCADE, volunteer_id INTEGER NOT NULL REFERENCES volunteers(id), admin_uid TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'Assigned', response_note TEXT DEFAULT '', created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, UNIQUE(request_id, volunteer_id));
CREATE TABLE IF NOT EXISTS admin_log(at INTEGER, admin_uid TEXT, action TEXT);
-- Room-shaped reference tables for mobile database inspection. These are not
-- automatically populated from a handset; only server-synced records are live.
CREATE TABLE IF NOT EXISTS contacts(contactId TEXT PRIMARY KEY, ownerUid TEXT NOT NULL, name TEXT NOT NULL, phoneNumber TEXT NOT NULL, relationship TEXT NOT NULL DEFAULT '', createdAtMillis INTEGER NOT NULL, updatedAtMillis INTEGER NOT NULL, syncStatus TEXT NOT NULL DEFAULT 'PENDING', isDeleted INTEGER NOT NULL DEFAULT 0);
CREATE TABLE IF NOT EXISTS mobile_assistance_requests(id INTEGER PRIMARY KEY, fullName TEXT NOT NULL, phoneNumber TEXT NOT NULL, location TEXT NOT NULL, assistanceType TEXT NOT NULL, priority TEXT NOT NULL, additionalDetails TEXT NOT NULL, preferredDate TEXT NOT NULL, preferredTime TEXT NOT NULL, canBeContacted INTEGER NOT NULL, createdAt INTEGER NOT NULL, status TEXT NOT NULL, ownerUid TEXT);
CREATE TABLE IF NOT EXISTS mobile_volunteer_registrations(id INTEGER PRIMARY KEY, fullName TEXT NOT NULL, phoneNumber TEXT NOT NULL, cityDistrict TEXT NOT NULL, interests TEXT NOT NULL, preferredDate TEXT NOT NULL DEFAULT '', preferredTime TEXT NOT NULL DEFAULT '', emailAddress TEXT NOT NULL DEFAULT '', state TEXT NOT NULL DEFAULT '', pinCode TEXT NOT NULL DEFAULT '', availabilityDuration TEXT NOT NULL DEFAULT '', previousExperience TEXT NOT NULL DEFAULT '', additionalSkills TEXT NOT NULL DEFAULT '', consentToContact INTEGER NOT NULL DEFAULT 0, createdAtMillis INTEGER NOT NULL, status TEXT NOT NULL, ownerUid TEXT);
CREATE TABLE IF NOT EXISTS mobile_sos_requests(id INTEGER PRIMARY KEY, message TEXT NOT NULL, predictedPriority TEXT, latitude REAL, longitude REAL, createdAt INTEGER NOT NULL, status TEXT NOT NULL, requestUuid TEXT NOT NULL, serverReceiptId TEXT, serverReceivedAt INTEGER);
"""
def now(): return int(time.time()*1000)
def db():
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    c=sqlite3.connect(DB_PATH, timeout=10); c.row_factory=sqlite3.Row; c.execute("PRAGMA foreign_keys=ON"); c.executescript(SCHEMA); return c
def user(authorization: str = Header("")) -> str:
    project=os.environ.get("FIREBASE_PROJECT_ID")
    if not project: raise HTTPException(503,"FIREBASE_PROJECT_ID is not set")
    try:
        claims=id_token.verify_firebase_token(authorization.removeprefix("Bearer "),g_requests.Request(),audience=project)
        if claims["iss"] != f"https://securetoken.google.com/{project}": raise ValueError("issuer")
        return claims["sub"]
    except Exception: raise HTTPException(401,"Invalid or missing token")
def admin(uid: str=Depends(user)) -> str:
    if uid not in [x.strip() for x in os.environ.get("ADMIN_UIDS","").split(",") if x.strip()]: raise HTTPException(403,"Admin only")
    return uid
class Volunteer(BaseModel):
    client_id:str=Field(min_length=1,max_length=100); name:str=Field(min_length=1,max_length=100); phone:str=Field(min_length=5,max_length=20)
    email:str=""; location:str=""; skills:str=""; availability:str=""
class Assistance(BaseModel):
    client_id:str=Field(min_length=1,max_length=100); name:str=Field(min_length=1,max_length=100); phone:str=Field(min_length=5,max_length=20)
    location:str=Field(min_length=1,max_length=300); category:str; priority:str; description:str=Field("",max_length=5000)
class StatusIn(BaseModel): status:Status
class VolunteerStatus(BaseModel): status:Literal["Pending","Approved","Deactivated"]
class AssignIn(BaseModel): volunteer_ids:list[int]=Field(min_length=1)
class DecisionIn(BaseModel): status:Literal["Accepted","Rejected"]; response_note:str=Field("",max_length=500)
def rows(sql,args=()):
    with closing(db()) as c: return [dict(r) for r in c.execute(sql,args)]
def insert(table,uid,data):
    data={**data,"owner_uid":uid,"created_at":now(),"updated_at":now()}
    with closing(db()) as c,c:
        c.execute(f"INSERT OR IGNORE INTO {table} ({','.join(data)}) VALUES ({','.join('?'*len(data))})",list(data.values()))
        return dict(c.execute(f"SELECT * FROM {table} WHERE owner_uid=? AND client_id=?",(uid,data["client_id"])).fetchone())
@router.post("/volunteers")
def add_volunteer(v:Volunteer,uid:str=Depends(user)): return insert("volunteers",uid,v.model_dump())
@router.post("/assistance")
def add_assistance(a:Assistance,uid:str=Depends(user)): return insert("assistance",uid,a.model_dump())
@router.get("/me/{table}")
def mine(table:Literal["volunteers","assistance"],uid:str=Depends(user)): return rows(f"SELECT * FROM {table} WHERE owner_uid=?",(uid,))
@router.get("/me/assignments")
def my_assignments(uid:str=Depends(user)):
    return rows("""SELECT sa.id,sa.request_id,sa.status AS assignment_status,sa.response_note,sa.created_at,sa.updated_at,
      s.message,s.priority,s.latitude,s.longitude,s.created_at AS request_created_at,s.received_at
      FROM sos_assignments sa JOIN volunteers v ON v.id=sa.volunteer_id JOIN sos_requests s ON s.request_id=sa.request_id
      WHERE v.owner_uid=? ORDER BY sa.created_at DESC""",(uid,))
@router.patch("/me/assignments/{assignment_id}")
def decide_assignment(assignment_id:int,body:DecisionIn,uid:str=Depends(user)):
    with closing(db()) as c,c:
        cur=c.execute("""UPDATE sos_assignments SET status=?,response_note=?,updated_at=? WHERE id=? AND volunteer_id IN (SELECT id FROM volunteers WHERE owner_uid=?) AND status='Assigned'""",(body.status,body.response_note,now(),assignment_id,uid))
        if not cur.rowcount: raise HTTPException(404,"Assignment not found or already answered")
    return {"ok":True,"status":body.status}
@router.get("/admin/sos-assignments")
def list_sos_assignments(_:str=Depends(admin)):
    return rows("""SELECT sa.*,s.message,s.priority,s.latitude,s.longitude,v.name AS volunteer_name,v.phone AS volunteer_phone,v.location AS volunteer_location
      FROM sos_assignments sa JOIN sos_requests s ON s.request_id=sa.request_id JOIN volunteers v ON v.id=sa.volunteer_id ORDER BY sa.created_at DESC""")
@router.get("/admin/{table}")
def list_all(table:Literal["volunteers","assistance","assignments"],_:str=Depends(admin)):
    if table=="assignments": return rows("SELECT * FROM assignments ORDER BY created_at DESC")
    return rows(f"SELECT * FROM {table} ORDER BY created_at DESC")
@router.patch("/admin/assistance/{item}")
def set_request(item:int,s:StatusIn,who:str=Depends(admin)):
    with closing(db()) as c,c:
        if not c.execute("UPDATE assistance SET status=?,updated_at=? WHERE id=?",(s.status,now(),item)).rowcount: raise HTTPException(404,"Not found")
        c.execute("INSERT INTO admin_log VALUES (?,?,?)",(now(),who,f"assistance {item} -> {s.status}"))
    return {"ok":True}
@router.patch("/admin/volunteers/{item}")
def set_volunteer(item:int,s:VolunteerStatus,who:str=Depends(admin)):
    with closing(db()) as c,c:
        if not c.execute("UPDATE volunteers SET status=?,updated_at=? WHERE id=?",(s.status,now(),item)).rowcount: raise HTTPException(404,"Not found")
        c.execute("INSERT INTO admin_log VALUES (?,?,?)",(now(),who,f"volunteer {item} -> {s.status}"))
    return {"ok":True}
def eligible_volunteers(request):
    created=int(request["created_at"]); day=datetime.fromtimestamp(created/1000,timezone.utc).date().isoformat()
    found=rows("SELECT * FROM volunteers WHERE status='Approved'")
    result=[]
    for v in found:
        availability=(v.get("availability") or "").strip().lower()
        # Availability is a preferred date string supplied by the mobile registration form.
        available=bool(availability) and (day in availability or availability in {"all","everyday","any day","flexible"})
        if not available: continue
        words=[w for w in (request.get("priority","")+" "+request.get("message","")).lower().split() if len(w)>3]
        skills=(v.get("skills") or "").lower(); loc=(v.get("location") or "").lower()
        v["match_score"]=int(any(w in skills for w in words))*2+int(bool(loc and loc in (request.get("message","").lower())))
        v["availability_match"]=day; result.append(v)
    return sorted(result,key=lambda x:x["match_score"],reverse=True)
@router.get("/admin/sos/{request_id}/suggestions")
def sos_suggestions(request_id:str,_:str=Depends(admin)):
    req=rows("SELECT * FROM sos_requests WHERE request_id=?",(request_id,))
    if not req: raise HTTPException(404,"SOS request not found")
    return eligible_volunteers(req[0])
@router.post("/admin/sos/{request_id}/assign")
def assign_sos(request_id:str,body:AssignIn,who:str=Depends(admin)):
    with closing(db()) as c,c:
        req=c.execute("SELECT * FROM sos_requests WHERE request_id=?",(request_id,)).fetchone()
        if not req: raise HTTPException(404,"SOS request not found")
        eligible={v["id"] for v in eligible_volunteers(dict(req))}
        for vid in body.volunteer_ids:
            if vid not in eligible: raise HTTPException(422,f"Volunteer {vid} is not approved and available for the request date")
            c.execute("INSERT OR IGNORE INTO sos_assignments(request_id,volunteer_id,admin_uid,status,created_at,updated_at) VALUES (?,?,?,'Assigned',?,?)",(request_id,vid,who,now(),now()))
        c.execute("INSERT INTO admin_log VALUES (?,?,?)",(now(),who,f"SOS {request_id} assigned to {body.volunteer_ids}"))
    return {"ok":True,"assigned":len(body.volunteer_ids)}
@router.get("/admin/database/tables")
def database_tables(_:str=Depends(admin)):
    with closing(db()) as c:
        names=[r[0] for r in c.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name")]
        result=[]
        for name in names:
            cols=[dict(r) for r in c.execute(f'PRAGMA table_info("{name}")')]
            count=c.execute(f'SELECT COUNT(*) FROM "{name}"').fetchone()[0]
            result.append({"name":name,"columns":cols,"count":count})
    return result
@router.get("/admin/database/{table}")
def database_table_rows(table:str,limit:int=100,_:str=Depends(admin)):
    with closing(db()) as c:
        exists=c.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",(table,)).fetchone()
        if not exists or table.startswith("sqlite_"): raise HTTPException(404,"Table not found")
        limit=max(1,min(limit,500)); cols=[r[1] for r in c.execute(f'PRAGMA table_info("{table}")')]
        data=[dict(r) for r in c.execute(f'SELECT * FROM "{table}" LIMIT ?',(limit,))]
    return {"table":table,"columns":cols,"rows":data,"count":len(data)}
