from contextlib import asynccontextmanager
import os
import time
from app.core.security import ServiceLimiter, log
from fastapi import FastAPI
from app.api.routes import router
from app.core.config import Settings
from app.classification import Classifier
from app.knowledge import KnowledgeIndex
from app.rag import RagService
from app.insights import SummaryService

@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.settings = Settings.from_env()
    app.state.limiter = ServiceLimiter(int(os.getenv("AI_REQUESTS_PER_MINUTE", "120")))
    app.state.classifier = Classifier()
    app.state.knowledge = KnowledgeIndex.from_env()
    try:
        app.state.rag = RagService.from_env(app.state.knowledge)
        app.state.summary = SummaryService.from_env()
        yield
    finally:
        app.state.knowledge.close()

def create_app() -> FastAPI:
    app = FastAPI(title='SmartDesk AI Service', version='0.7.0', lifespan=lifespan)
    @app.middleware('http')
    async def audit(request, call_next):
        start = time.monotonic()
        status = 500
        try:
            response = await call_next(request)
            status = response.status_code
            return response
        finally:
            route = request.scope.get('route')
            path = getattr(route, 'path', 'unmatched')
            if path.startswith('/api/v1/'):
                log.info('ai_request route=%s status=%d duration_ms=%d', path, status, int((time.monotonic()-start)*1000))
    app.include_router(router)
    return app

app = create_app()
