"""Health and info routes (atelier Observabilite), declared in Eureka at registration."""
from fastapi import APIRouter, Request

router = APIRouter(tags=["Monitoring"])


@router.get("/health", summary="Health of the service", description="Returns UP while the service is running.")
def health() -> dict:
    return {"status": "UP"}


@router.get("/info", summary="Service information", description="Name and version of the service.")
def info(request: Request) -> dict:
    return {"app": {"name": "notification", "version": request.app.version,
                    "description": "Microservice de gestion des notifications"}}
