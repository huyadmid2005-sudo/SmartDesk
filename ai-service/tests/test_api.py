import pytest
from fastapi.testclient import TestClient
from app.main import create_app

TOKEN = 'test-only-token-' + 'x' * 32

@pytest.fixture
def client(monkeypatch):
    monkeypatch.setenv('AI_SERVICE_TOKEN', TOKEN)
    with TestClient(create_app()) as c:
        yield c

def test_health(client):
    assert client.get('/health').json() == {'status':'ok','service':'smartdesk-ai'}

def test_missing_token(client):
    assert client.get('/api/v1/capabilities').status_code == 401

def test_wrong_token(client):
    assert client.get('/api/v1/capabilities', headers={'X-Service-Token':'wrong'}).status_code == 401

def test_capabilities(client):
    r = client.get('/api/v1/capabilities', headers={'X-Service-Token':TOKEN})
    assert r.status_code == 200
    assert r.json() == {'mode':'insights','classification':True,'priority':True,'recommendation':True,'rag':True,'summary':True,'knowledge':True,'analytics':True}

def test_no_secret(monkeypatch):
    monkeypatch.delenv('AI_SERVICE_TOKEN', raising=False)
    with pytest.raises(RuntimeError):
        with TestClient(create_app()):
            pass

def test_short_secret(monkeypatch):
    monkeypatch.setenv('AI_SERVICE_TOKEN','short')
    with pytest.raises(RuntimeError):
        with TestClient(create_app()):
            pass

HEADERS={'X-Service-Token':TOKEN}
@pytest.mark.parametrize('title,expected',[('wifi mất mạng',5),('quên mật khẩu',7),('cấp giấy in A4',13)])
def test_classification(client,title,expected):
    r=client.post('/api/v1/classify',headers=HEADERS,json={'title':title,'description':'Xin hỗ trợ.'})
    assert r.status_code==200
    assert r.json()['accepted']
    assert r.json()['suggestion']['requestTypeId']==expected

def test_classify_unauthorized(client):
    assert client.post('/api/v1/classify',json={'title':'wifi','description':'mất mạng'}).status_code==401

@pytest.mark.parametrize('title,description',[('   ','abc'),('x'*256,'abc'),('abc',''),('abc','x'*5001)])
def test_classify_invalid(client,title,description):
    assert client.post('/api/v1/classify',headers=HEADERS,json={'title':title,'description':description}).status_code==422

def test_uncertain(client):
    r=client.post('/api/v1/classify',headers=HEADERS,json={'title':'zzzzzz','description':'qqqqqq'})
    assert r.status_code==200 and r.json()['suggestion'] is None
