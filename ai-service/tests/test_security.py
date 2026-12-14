import logging
from fastapi.testclient import TestClient
from app.main import create_app
from app.core.security import ServiceLimiter

TOKEN='s'*40

def test_window():
    now=[0]
    limiter=ServiceLimiter(2,60,lambda:now[0])
    assert limiter.admit() and limiter.admit() and not limiter.admit()
    now[0]=60
    assert limiter.admit()

def test_authenticated_limit(monkeypatch,caplog):
    monkeypatch.setenv('AI_SERVICE_TOKEN',TOKEN)
    monkeypatch.setenv('AI_REQUESTS_PER_MINUTE','2')
    monkeypatch.setenv('AI_EMBEDDING','hash')
    monkeypatch.setenv('AI_VECTOR_BACKEND','local')
    caplog.set_level(logging.INFO,logger='smartdesk.ai.audit')
    with TestClient(create_app()) as c:
        url='/api/v1/capabilities'; h={'X-Service-Token':TOKEN}
        assert c.get(url).status_code==401
        assert c.get(url,headers=h).status_code==200
        assert c.get(url,headers=h).status_code==200
        r=c.get(url,headers=h)
        assert r.status_code==429 and r.headers['Retry-After']=='60'
        assert c.get('/health').status_code==200
    assert 'status=429' in caplog.text and TOKEN not in caplog.text

def test_payload_not_audited(monkeypatch,caplog):
    monkeypatch.setenv('AI_SERVICE_TOKEN',TOKEN)
    caplog.set_level(logging.INFO,logger='smartdesk.ai.audit')
    with TestClient(create_app()) as c:
        r=c.post('/api/v1/classify',headers={'X-Service-Token':TOKEN},json={'title':'private-canary-2026','description':'wifi'})
        assert r.status_code==200
    assert 'route=/api/v1/classify' in caplog.text
    assert 'private-canary-2026' not in caplog.text
