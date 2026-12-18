import asyncio
import datetime as dt
import logging
import os
import time
from typing import Any, Dict, List, Optional

import firebase_admin
from firebase_admin import auth as fb_auth
from fastapi import Depends, FastAPI, Header, HTTPException, Query
import httpx
from pydantic import BaseModel

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("kaunasgo-proxy")

OTP_BASE_URL = os.getenv("OTP_BASE_URL", "http://otp2:8080/otp/gtfs/v1")
DAILY_BUDGET_CAP = int(os.getenv("DAILY_BUDGET_CAP", "3000"))
REQUIRE_AUTH = os.getenv("REQUIRE_AUTH", "true").lower() == "true"
FIREBASE_PROJECT_ID = os.getenv("FIREBASE_PROJECT_ID", "gen-lang-client-0907441769")

VEHICLES_URL = "https://www.visimarsrutai.lt/gtfs-realtime/vehicle_positions.json"
TRIP_UPDATES_URL = "https://www.visimarsrutai.lt/gtfs-realtime/trip_updates_stoptimeupdates.json"
EISMO_WEATHER_URL = "https://eismoinfo.lt/weather-conditions-service"
EISMO_RESTRICTIONS_URL = "https://restrictions.eismoinfo.lt"
METEO_KAUNAS_URL = "https://api.meteo.lt/v1/places/kaunas/forecasts/long-term"

if not firebase_admin._apps:
    firebase_admin.initialize_app(options={"projectId": FIREBASE_PROJECT_ID})

app = FastAPI(title="KaunasGo Transit & EismoInfo Proxy", version="1.0.0")


class FeedCacheEntry:
    def __init__(self, name: str, base_ttl_sec: int):
        self.name = name
        self.base_ttl_sec = base_ttl_sec
        self.data: Any = []
        self.etag: Optional[str] = None
        self.last_modified: Optional[str] = None
        self.fetched_at: float = 0.0
        self.consecutive_failures: int = 0
        self.circuit_open_until: float = 0.0
        self.lock = asyncio.Lock()


class BudgetState:
    def __init__(self, cap: int):
        self.cap = cap
        self.day_key = dt.date.today().isoformat()
        self.count = 0

    def _roll_day(self):
        today = dt.date.today().isoformat()
        if today != self.day_key:
            self.day_key = today
            self.count = 0

    def ratio(self) -> float:
        self._roll_day()
        return self.count / max(1, self.cap)

    def can_poll(self) -> bool:
        self._roll_day()
        return self.count < self.cap

    def record(self):
        self._roll_day()
        self.count += 1

    def effective_ttl(self, base_ttl: int) -> int:
        r = self.ratio()
        if r >= 0.95:
            return base_ttl * 4
        if r >= 0.80:
            return base_ttl * 2
        return base_ttl


budget = BudgetState(DAILY_BUDGET_CAP)
feeds: Dict[str, FeedCacheEntry] = {
    "vehicles": FeedCacheEntry("vehicles", 60),
    "trip_updates": FeedCacheEntry("trip_updates", 120),
    "weather": FeedCacheEntry("weather", 300),
    "restrictions": FeedCacheEntry("restrictions", 300),
    "meteo": FeedCacheEntry("meteo", 900),
}
URLS = {
    "vehicles": VEHICLES_URL,
    "trip_updates": TRIP_UPDATES_URL,
    "weather": EISMO_WEATHER_URL,
    "restrictions": EISMO_RESTRICTIONS_URL,
    "meteo": METEO_KAUNAS_URL,
}


def verify_firebase_token(authorization: Optional[str] = Header(default=None)) -> Dict[str, Any]:
    if not REQUIRE_AUTH:
        return {"uid": "dev-bypass"}
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Missing Firebase Bearer token")
    token = authorization.split(" ", 1)[1].strip()
    try:
        return fb_auth.verify_id_token(token)
    except Exception as exc:
        raise HTTPException(status_code=401, detail=f"Invalid Firebase ID token: {exc}")


async def get_feed(key: str) -> Dict[str, Any]:
    entry = feeds[key]
    now = time.time()
    eff_ttl = budget.effective_ttl(entry.base_ttl_sec)
    if entry.data and (now - entry.fetched_at) < eff_ttl:
        return {"data": entry.data, "cached": True, "ageSec": int(now - entry.fetched_at)}

    async with entry.lock:
        now = time.time()
        eff_ttl = budget.effective_ttl(entry.base_ttl_sec)
        if entry.data and (now - entry.fetched_at) < eff_ttl:
            return {"data": entry.data, "cached": True, "ageSec": int(now - entry.fetched_at)}
        if not budget.can_poll() or now < entry.circuit_open_until:
            return {
                "data": entry.data,
                "cached": True,
                "stale": True,
                "ageSec": int(now - entry.fetched_at) if entry.fetched_at else -1,
            }

        headers: Dict[str, str] = {"User-Agent": "KaunasGo-Proxy/1.0"}
        if entry.etag:
            headers["If-None-Match"] = entry.etag
        if entry.last_modified:
            headers["If-Modified-Since"] = entry.last_modified

        budget.record()
        try:
            async with httpx.AsyncClient(timeout=12.0) as client:
                resp = await client.get(URLS[key], headers=headers)
            if resp.status_code == 304 and entry.data:
                entry.fetched_at = now
                entry.consecutive_failures = 0
                return {"data": entry.data, "cached": True, "ageSec": 0}
            resp.raise_for_status()
            entry.data = resp.json()
            entry.etag = resp.headers.get("ETag")
            entry.last_modified = resp.headers.get("Last-Modified")
            entry.fetched_at = now
            entry.consecutive_failures = 0
            return {"data": entry.data, "cached": False, "ageSec": 0}
        except Exception as exc:
            entry.consecutive_failures += 1
            if entry.consecutive_failures >= 3:
                entry.circuit_open_until = now + min(900, 60 * (2 ** (entry.consecutive_failures - 3)))
            logger.warning("Upstream fetch failed for %s: %s", key, exc)
            return {
                "data": entry.data,
                "cached": True,
                "stale": True,
                "ageSec": int(now - entry.fetched_at) if entry.fetched_at else -1,
            }


class PlanRequest(BaseModel):
    fromLat: float
    fromLon: float
    toLat: float
    toLon: float
    arriveBy: bool = False
    dateTimeIso: Optional[str] = None


@app.get("/v1/health")
async def health():
    return {
        "status": "ok",
        "pollsToday": budget.count,
        "dailyCap": budget.cap,
        "budgetRatio": round(budget.ratio(), 4),
    }


@app.get("/v1/realtime/vehicles")
async def realtime_vehicles(
    mode: str = Query(default="ALL"),
    _user: Dict[str, Any] = Depends(verify_firebase_token),
):
    vehicles_res, updates_res = await asyncio.gather(
        get_feed("vehicles"),
        get_feed("trip_updates"),
    )
    raw = vehicles_res["data"] or []
    kaunas_vehicles = [
        v for v in raw
        if str(v.get("routeid", "")).startswith("62_")
        or (54.72 <= float(v.get("latitude", 0) or 0) <= 55.02 and 23.68 <= float(v.get("longitude", 0) or 0) <= 24.20)
    ]
    if mode.upper() == "TROLLEYBUS":
        kaunas_vehicles = [v for v in kaunas_vehicles if "troleibus" in str(v.get("label", "")).lower()]
    elif mode.upper() == "BUS":
        kaunas_vehicles = [v for v in kaunas_vehicles if "troleibus" not in str(v.get("label", "")).lower()]

    return {
        "vehicles": kaunas_vehicles,
        "stopTimeUpdatesCount": len(updates_res["data"] or []),
        "ageSec": vehicles_res.get("ageSec", 0),
        "stale": vehicles_res.get("stale", False),
        "pollsToday": budget.count,
        "dailyCap": budget.cap,
    }


@app.get("/v1/realtime/alerts")
async def realtime_alerts(_user: Dict[str, Any] = Depends(verify_firebase_token)):
    weather_res, restrictions_res, meteo_res = await asyncio.gather(
        get_feed("weather"),
        get_feed("restrictions"),
        get_feed("meteo"),
    )
    return {
        "weatherStations": weather_res["data"] or [],
        "restrictions": restrictions_res["data"] or [],
        "meteoFallback": meteo_res["data"] or {},
        "pollsToday": budget.count,
        "dailyCap": budget.cap,
    }


@app.post("/v1/plan")
async def plan_journey(req: PlanRequest, _user: Dict[str, Any] = Depends(verify_firebase_token)):
    query = """
    query Plan($fromLat: Float!, $fromLon: Float!, $toLat: Float!, $toLon: Float!, $arriveBy: Boolean!) {
      plan(
        from: {lat: $fromLat, lon: $fromLon}
        to: {lat: $toLat, lon: $toLon}
        arriveBy: $arriveBy
        numItineraries: 5
        transportModes: [{mode: WALK}, {mode: TRANSIT}]
      ) {
        itineraries {
          duration
          walkDistance
          startTime
          endTime
          legs {
            mode
            duration
            distance
            realTime
            startTime
            endTime
            from { name lat lon }
            to { name lat lon }
            route { shortName longName color }
            headsign
            intermediateStops { name }
            legGeometry { points }
          }
        }
      }
    }
    """
    payload = {
        "query": query,
        "variables": {
            "fromLat": req.fromLat,
            "fromLon": req.fromLon,
            "toLat": req.toLat,
            "toLon": req.toLon,
            "arriveBy": req.arriveBy,
        },
    }
    try:
        async with httpx.AsyncClient(timeout=15.0) as client:
            resp = await client.post(OTP_BASE_URL, json=payload)
        resp.raise_for_status()
        return resp.json()
    except Exception as exc:
        raise HTTPException(status_code=503, detail=f"OTP2 routing engine unavailable: {exc}")
