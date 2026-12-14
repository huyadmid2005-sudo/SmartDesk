import secrets
from fastapi import APIRouter, Depends, HTTPException, Request, Security
from fastapi.security import APIKeyHeader
from pydantic import BaseModel
from app.classification import ClassificationInput

router = APIRouter()
header = APIKeyHeader(name='X-Service-Token', auto_error=False)

def require_service(request: Request, token: str | None = Security(header)):
    expected = request.app.state.settings.service_token
    if not token or not secrets.compare_digest(token.encode(), expected.encode()):
        raise HTTPException(status_code=401, detail='Invalid service credentials')
    if not request.app.state.limiter.admit():
        raise HTTPException(status_code=429, detail='AI request limit reached', headers={'Retry-After':'60'})

class Health(BaseModel):
    status: str
    service: str

class Capabilities(BaseModel):
    mode: str
    classification: bool
    priority: bool
    recommendation: bool
    rag: bool
    summary: bool
    knowledge: bool
    analytics: bool

@router.get('/health', response_model=Health)
def health():
    return Health(status='ok', service='smartdesk-ai')

@router.get('/api/v1/capabilities', response_model=Capabilities, dependencies=[Depends(require_service)])
def capabilities():
    return Capabilities(mode='insights', classification=True, priority=True, recommendation=True, rag=True, summary=True, knowledge=True, analytics=True)

@router.post("/api/v1/classify", dependencies=[Depends(require_service)])
def classify(payload: ClassificationInput, request: Request):
    return request.app.state.classifier.predict(payload)

from app.recommendation import PriorityInput, AgentInput, priority, recommend

@router.post('/api/v1/priority', dependencies=[Depends(require_service)])
def recommend_priority(payload: PriorityInput):
    return priority(payload)

@router.post('/api/v1/recommend-agent', dependencies=[Depends(require_service)])
def recommend_agent(payload: AgentInput):
    return recommend(payload)

from app.knowledge import SearchInput

@router.post("/api/v1/knowledge/search", dependencies=[Depends(require_service)])
def knowledge_search(payload: SearchInput, request: Request):
    return request.app.state.knowledge.search(payload)

from app.rag import ChatInput

@router.post("/api/v1/chat", dependencies=[Depends(require_service)])
def chat(payload: ChatInput, request: Request):
    return request.app.state.rag.answer(payload)

from app.insights import SummaryInput, AnalyticsInput, analytics

@router.post('/api/v1/summarize', dependencies=[Depends(require_service)])
def summarize(payload: SummaryInput, request: Request):
    return request.app.state.summary.summarize(payload)

@router.post('/api/v1/analytics', dependencies=[Depends(require_service)])
def analyze(payload: AnalyticsInput):
    return analytics(payload)
