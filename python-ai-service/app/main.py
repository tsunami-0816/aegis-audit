import logging

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

logging.basicConfig(level=logging.INFO, format="%(levelname)s:%(name)s:%(message)s")

from app.config.settings import settings
from app.api.health import router as health_router
from app.api.ai import router as ai_router

app = FastAPI(
    title="AegisAudit AI Service",
    description="AegisAudit AI 能力服务",
    version="1.0.0",
    docs_url="/docs" if settings.DEBUG else None,
    redoc_url="/redoc" if settings.DEBUG else None,
    openapi_url="/openapi.json" if settings.DEBUG else None
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.CORS_ORIGINS,
    allow_credentials=False,
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["Content-Type", "Authorization", "X-Request-Id"],
)

app.include_router(health_router, tags=["健康检查"])
app.include_router(ai_router)

@app.get("/", summary="服务首页")
async def root():
    return {
        "code": 200,
        "message": "AegisAudit AI Service is running",
        "data": None
    }

@app.get("/api", summary="API根路径")
async def api_root():
    return {
        "code": 200,
        "message": "AegisAudit AI Service API",
        "data": {
            "endpoints": [
                "/api/health",
                "/api/ai/text-audit",
                "/api/ai/summary"
            ],
            "docs": "/docs" if settings.DEBUG else None
        }
    }