"""Local demonstration backend for CycloneConnect SOS requests.

This prototype acknowledges receipt by this server only. It does not contact
emergency services, volunteers, or any third party.
"""
from __future__ import annotations

import os
import sqlite3
import uuid
from contextlib import closing
from pathlib import Path
from typing import Optional

from fastapi import Depends, FastAPI, HTTPException
from pydantic import BaseModel, Field

BASE_DIR = Path(__file__).resolve().parent
DB_PATH = Path(os.environ.get("CYCLONECONNECT_SOS_DB", str(BASE_DIR / "data" / "sos_requests.db")))
app = FastAPI(title="CycloneConnect SOS Demo API", version="1.0.0")

from pathlib import Path
from fastapi.responses import FileResponse
from rescue import router as rescue_router, admin

DASHBOARD_FILE = Path(__file__).parent / "dashboard.html"

@app.get("/dashboard", include_in_schema=False)
async def serve_dashboard():
    return FileResponse(DASHBOARD_FILE)

DASHBOARD_CSS = Path(__file__).parent / "dashboard.css"
DASHBOARD_JS = Path(__file__).parent / "dashboard.js"

@app.get("/dashboard.css", include_in_schema=False)
async def serve_dashboard_css():
    return FileResponse(DASHBOARD_CSS)

@app.get("/dashboard.js", include_in_schema=False)
async def serve_dashboard_js():
    return FileResponse(DASHBOARD_JS)

class SosSubmission(BaseModel):
    request_id: str = Field(min_length=1, max_length=100)
    message: str = Field(min_length=1, max_length=5000)
    priority: str = Field(default="Unclassified", max_length=40)
    latitude: Optional[float] = None
    longitude: Optional[float] = None
    created_at: int


class SosReceipt(BaseModel):
    request_id: str
    receipt_id: str
    status: str
    received_at: int
    duplicate: bool = False


def connect_db() -> sqlite3.Connection:
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    connection = sqlite3.connect(DB_PATH, timeout=10)
    connection.row_factory = sqlite3.Row
    return connection


def initialise_db() -> None:
    with closing(connect_db()) as connection:
        connection.execute(
            """
            CREATE TABLE IF NOT EXISTS sos_requests (
                request_id TEXT PRIMARY KEY,
                receipt_id TEXT NOT NULL UNIQUE,
                message TEXT NOT NULL,
                priority TEXT NOT NULL,
                latitude REAL,
                longitude REAL,
                created_at INTEGER NOT NULL,
                received_at INTEGER NOT NULL
            )
            """
        )
        connection.commit()


app.include_router(rescue_router)


@app.get("/admin", include_in_schema=False)
async def serve_admin():
    return FileResponse(Path(__file__).parent / "admin.html")


@app.get("/admin.js", include_in_schema=False)
async def serve_admin_js():
    return FileResponse(Path(__file__).parent / "admin.js")


@app.get("/logo.png", include_in_schema=False)
async def serve_logo():
    return FileResponse(Path(__file__).parent / "logo.png")

@app.get("/volunteer", include_in_schema=False)
async def serve_volunteer():
    return FileResponse(Path(__file__).parent / "volunteer.html")

@app.get("/volunteer.js", include_in_schema=False)
async def serve_volunteer_js():
    return FileResponse(Path(__file__).parent / "volunteer.js")

@app.get("/volunteer.css", include_in_schema=False)
async def serve_volunteer_css():
    return FileResponse(Path(__file__).parent / "volunteer.css")


@app.on_event("startup")
def on_startup() -> None:
    initialise_db()


@app.get("/health")
def health() -> dict[str, str]:
    initialise_db()
    return {"status": "ok", "service": "CycloneConnect SOS demo backend"}


@app.post("/api/v1/sos", response_model=SosReceipt)
def receive_sos(payload: SosSubmission) -> SosReceipt:
    initialise_db()
    if not payload.message.strip():
        raise HTTPException(status_code=422, detail="Message cannot be blank")
    if (payload.latitude is None) != (payload.longitude is None):
        raise HTTPException(status_code=422, detail="Latitude and longitude must both be present or both be absent")
    if payload.latitude is not None and not -90 <= payload.latitude <= 90:
        raise HTTPException(status_code=422, detail="Latitude is out of range")
    if payload.longitude is not None and not -180 <= payload.longitude <= 180:
        raise HTTPException(status_code=422, detail="Longitude is out of range")

    with closing(connect_db()) as connection:
        existing = connection.execute(
            "SELECT request_id, receipt_id, received_at FROM sos_requests WHERE request_id = ?",
            (payload.request_id,),
        ).fetchone()
        if existing:
            return SosReceipt(
                request_id=existing["request_id"],
                receipt_id=existing["receipt_id"],
                status="RECEIVED",
                received_at=existing["received_at"],
                duplicate=True,
            )

        receipt_id = str(uuid.uuid4())
        received_at = __import__("time").time_ns() // 1_000_000
        try:
            connection.execute(
                """INSERT INTO sos_requests
                   (request_id, receipt_id, message, priority, latitude, longitude, created_at, received_at)
                   VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                (
                    payload.request_id,
                    receipt_id,
                    payload.message.strip(),
                    payload.priority,
                    payload.latitude,
                    payload.longitude,
                    payload.created_at,
                    received_at,
                ),
            )
            connection.commit()
        except sqlite3.IntegrityError:
            # Protect against two retries arriving at almost the same time.
            existing = connection.execute(
                "SELECT request_id, receipt_id, received_at FROM sos_requests WHERE request_id = ?",
                (payload.request_id,),
            ).fetchone()
            if not existing:
                raise
            return SosReceipt(
                request_id=existing["request_id"],
                receipt_id=existing["receipt_id"],
                status="RECEIVED",
                received_at=existing["received_at"],
                duplicate=True,
            )

    return SosReceipt(
        request_id=payload.request_id,
        receipt_id=receipt_id,
        status="RECEIVED",
        received_at=received_at,
        duplicate=False,
    )


@app.get("/api/v1/sos", dependencies=[Depends(admin)])
def list_received_sos(limit: int = 100) -> dict[str, object]:
    """Demo endpoint to view requests received by the local server."""
    initialise_db()
    limit = max(1, min(limit, 500))
    with closing(connect_db()) as connection:
        rows = connection.execute(
            """SELECT request_id, receipt_id, message, priority, latitude, longitude,
                      created_at, received_at
               FROM sos_requests ORDER BY received_at DESC LIMIT ?""",
            (limit,),
        ).fetchall()
    return {"count": len(rows), "requests": [dict(row) for row in rows]}


@app.get("/api/v1/sos/{request_id}", dependencies=[Depends(admin)])
def get_received_sos(request_id: str) -> dict[str, object]:
    initialise_db()
    with closing(connect_db()) as connection:
        row = connection.execute(
            """SELECT request_id, receipt_id, message, priority, latitude, longitude,
                      created_at, received_at
               FROM sos_requests WHERE request_id = ?""",
            (request_id,),
        ).fetchone()
    if not row:
        raise HTTPException(status_code=404, detail="SOS request not found")
    return dict(row)

@app.delete("/api/v1/sos/{request_id}", dependencies=[Depends(admin)])
def delete_received_sos(request_id: str) -> dict[str, object]:
    initialise_db()
    with closing(connect_db()) as connection:
        cursor = connection.execute(
            "DELETE FROM sos_requests WHERE request_id = ?",
            (request_id,),
        )
        connection.commit()
    if cursor.rowcount == 0:
        raise HTTPException(status_code=404, detail="SOS request not found")
    return {"deleted": True, "request_id": request_id}


# CNN-TCN forecast demonstration endpoint.
# These are saved held-out test-set predictions, not live inference.
import csv
from datetime import datetime

FORECAST_DATA_DIR = BASE_DIR / "forecast_data"
FORECAST_FILES = {
    3: FORECAST_DATA_DIR / "cnn_tcn_3h_test_predictions.csv",
    6: FORECAST_DATA_DIR / "cnn_tcn_6h_test_predictions.csv",
    9: FORECAST_DATA_DIR / "cnn_tcn_9h_test_predictions.csv",
}


def _read_prediction_rows(path: Path) -> dict[tuple[str, str], dict[str, str]]:
    if not path.exists():
        raise HTTPException(
            status_code=503,
            detail=f"Forecast prediction file is missing: {path.name}",
        )
    with path.open("r", newline="", encoding="utf-8") as handle:
        reader = csv.DictReader(handle)
        required = {"SID", "timestamp", "actual_wind_knots", "predicted_wind_knots"}
        if not required.issubset(set(reader.fieldnames or [])):
            raise HTTPException(status_code=500, detail=f"Invalid columns in {path.name}")
        return {
            (row["SID"], row["timestamp"]): row
            for row in reader
        }


@app.get("/api/v1/forecast/wind")
def get_cnn_tcn_wind_forecast() -> dict[str, object]:
    """Return aligned saved CNN-TCN test predictions for 3h, 6h and 9h."""
    rows_by_horizon = {
        horizon: _read_prediction_rows(path)
        for horizon, path in FORECAST_FILES.items()
    }
    common_keys = set.intersection(
        *(set(rows.keys()) for rows in rows_by_horizon.values())
    )
    if not common_keys:
        raise HTTPException(
            status_code=404,
            detail="No matching SID/timestamp exists across all three horizon files",
        )

    # Choose the newest common held-out test sample available in all files.
    sid, timestamp = max(
        common_keys,
        key=lambda item: datetime.fromisoformat(item[1].replace("Z", "+00:00")),
    )
    predictions = {
        f"h{horizon}": float(rows_by_horizon[horizon][(sid, timestamp)]["predicted_wind_knots"])
        for horizon in (3, 6, 9)
    }
    actual = {
        f"h{horizon}": float(rows_by_horizon[horizon][(sid, timestamp)]["actual_wind_knots"])
        for horizon in (3, 6, 9)
    }
    return {
        "model": "CNN-TCN",
        "source": "saved_test_set_predictions",
        "sid": sid,
        "timestamp": timestamp,
        **predictions,
        "actual_wind_knots": actual,
        "unit": "knots",
        "note": "These are saved held-out test predictions, not live forecasts.",
    }