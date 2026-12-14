import json
import httpx
import pytest
from fastapi.testclient import TestClient
from app.main import create_app
from app.rag import RagService, ChatInput
from app.knowledge import Article, KnowledgeIndex

TOKEN='rag-test-token-'+'x'*32
HEADERS={'X-Service-Token':TOKEN}
@pytest.fixture
def client(monkeypatch):
    monkeypatch.setenv('AI_SERVICE_TOKEN',TOKEN)
    monkeypatch.setenv('AI_CHAT_MODE','extractive')
    monkeypatch.setenv('AI_EMBEDDING','hash')
    monkeypatch.setenv('AI_VECTOR_BACKEND','local')
    with TestClient(create_app()) as c: yield c

def test_chat_auth(client):
    assert client.post('/api/v1/chat',json={'query':'wifi'}).status_code==401

def test_chat_retrieve(client):
    r=client.post('/api/v1/chat',headers=HEADERS,json={'query':'lỗi kết nối wifi internet'}).json()
    assert r['mode']=='extractive' and r['sources'][0]['articleId']=='wifi'

def test_chat_unknown(client):
    r=client.post('/api/v1/chat',headers=HEADERS,json={'query':'zzzzzz qqqqqq'}).json()
    assert r['status']=='insufficient' and not r['sources'] and r['suggestTicket']

@pytest.mark.parametrize('body',[{'query':' '},{'query':'wifi','topK':6},{'query':'wifi','departmentIds':[-1]},{'query':'wifi','previousQuestions':['a']*4}])
def test_chat_invalid(client,body):
    assert client.post('/api/v1/chat',headers=HEADERS,json=body).status_code==422

@pytest.fixture
def index():
    return KnowledgeIndex([Article(articleId='wifi',title='wifi internet',text='wifi internet kiểm tra kết nối mạng',scope='COMPANY'),Article(articleId='private',title='wifi internet',text='wifi internet cấu hình nội bộ',scope='SUPPORT',departmentId=1)])

def test_scope(index):
    r=RagService(index).answer(ChatInput(query='wifi internet'))
    assert all(s['articleId']!='private' for s in r['sources'])

def test_ollama_mock(index):
    def handler(req):
        body=json.loads(req.content)
        context=json.loads(body['messages'][1]['content'])
        assert all('nội bộ' not in s['text'] for s in context['sources'])
        return httpx.Response(200,json={'message':{'content':json.dumps({'answer':'Kiểm tra kết nối mạng.','sourceIds':[1],'insufficient':False})}})
    r=RagService(index,'ollama',transport=httpx.MockTransport(handler)).answer(ChatInput(query='wifi internet'))
    assert r['status']=='generated' and r['sources'][0]['articleId']=='wifi'

def test_invalid_citation(index):
    def handler(req):
        return httpx.Response(200,json={'message':{'content':'{"answer":"abc","sourceIds":[99],"insufficient":false}'}})
    r=RagService(index,'ollama',transport=httpx.MockTransport(handler)).answer(ChatInput(query='wifi internet'))
    assert r['status']=='invalid_citation' and r['mode']=='extractive'

def test_llm_failure(index):
    def handler(req): raise httpx.ConnectError('offline',request=req)
    r=RagService(index,'ollama',transport=httpx.MockTransport(handler)).answer(ChatInput(query='wifi internet'))
    assert r['status']=='llm_unavailable' and r['mode']=='extractive'

def test_llm_insufficient(index):
    def handler(req): return httpx.Response(200,json={'message':{'content':'{"answer":"abc","sourceIds":[],"insufficient":true}'}})
    r=RagService(index,'ollama',transport=httpx.MockTransport(handler)).answer(ChatInput(query='wifi internet'))
    assert r['status']=='insufficient' and r['sources']==[]
