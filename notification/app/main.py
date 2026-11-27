"""Notification microservice - entry point.

Run:  uvicorn app.main:app --reload --port 8084
  or: python -m app.main
Several instances: set PORT, e.g. (PowerShell)  $env:PORT=8094; python -m app.main
"""
import os
from contextlib import asynccontextmanager

import py_eureka_client.eureka_client as eureka_client
from fastapi import FastAPI

from app.routers import health, notification

PORT = int(os.getenv("PORT", "8084"))
HOST = os.getenv("INSTANCE_HOST", "localhost")
EUREKA_SERVER = os.getenv("EUREKA_SERVER", "http://localhost:8761/eureka")
# Set EUREKA_ENABLED=false to run without a Eureka server (the tests do not start the lifespan anyway)
EUREKA_ENABLED = os.getenv("EUREKA_ENABLED", "true").lower() == "true"
BASE_URL = f"http://{HOST}:{PORT}"
GATEWAY_URL = os.getenv("GATEWAY_URL", "http://localhost:8888")


@asynccontextmanager
async def lifespan(app: FastAPI):
    # --- Startup: register this instance in Eureka under the name NOTIFICATION ---
    if EUREKA_ENABLED:
        await eureka_client.init_async(
            eureka_server=EUREKA_SERVER,
            app_name="NOTIFICATION",
            instance_id=f"notification:{PORT}",   # unique id per instance (port)
            instance_host=HOST,
            instance_port=PORT,
            home_page_url=f"{BASE_URL}/swagger-ui",
            status_page_url=f"{BASE_URL}/info",      # link of the instance in the Eureka dashboard
            health_check_url=f"{BASE_URL}/health",
        )
    yield
    # --- Shutdown: unregister from Eureka (DELETE /eureka/apps/NOTIFICATION/{id}) ---
    if EUREKA_ENABLED:
        await eureka_client.stop_async()


app = FastAPI(
    title="Notification Microservice API",
    version="1.0.0",
    description=(
        "Notification microservice (Python / FastAPI, no database). "
        "Only the hello endpoint is implemented; the notification logic is to be developed by students."
    ),
    contact={"name": "Badia Abouhdid"},
    servers=[
        {"url": f"{GATEWAY_URL}/notification", "description": "Via the API Gateway"},
        {"url": f"http://localhost:{PORT}", "description": "Direct (this instance)"},
    ],
    # Same URLs as the other microservices of the project
    docs_url="/swagger-ui",       # Swagger UI
    openapi_url="/v3/api-docs",   # OpenAPI JSON
    redoc_url="/redoc",           # alternative documentation
    lifespan=lifespan,
)

app.include_router(notification.router)
app.include_router(health.router)

# TODO (students): if you add other routers, include them here.


if __name__ == "__main__":
    import uvicorn

    uvicorn.run("app.main:app", host="0.0.0.0", port=PORT, reload=True)
