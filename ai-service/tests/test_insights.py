import json
import httpx
import pytest
from fastapi.testclient import TestClient
from app.main import create_app
from app.insights import SummaryService, SummaryInput
TOKEN='insights-test-'+'x'*32
H={'X-Service-Token':TOKEN}
S={'ticketId':1,'title':'Lỗi mạng','description':'Không vào mạng','status':'IN_PROGRESS','comments':[{'id':1,'kind':'PUBLIC','content':'Đã thử wifi'},{'id':2,'kind':'INTERNAL','content':'Ghi chú riêng'}]}
def period(start,end,total,closed):
    return dict(fromDate=start,toDate=end,totalCreated=total,cohortClosed=closed,byRequestType=[dict(requestTypeId=5,name='Mạng',count=total)])
A={'current':period('2026-12-01','2026-12-07',20,10),'previous':period('2026-11-24','2026-11-30',10,8)}
@pytest.fixture
def client(monkeypatch):
    for k,v in {'AI_SERVICE_TOKEN':TOKEN,'AI_EMBEDDING':'hash','AI_VECTOR_BACKEND':'local','AI_CHAT_MODE':'extractive','AI_SUMMARY_MODE':'extractive'}.items(): monkeypatch.setenv(k,v)
    with TestClient(create_app()) as c: yield c
@pytest.mark.parametrize('path,body',[('summarize',S),('analytics',A)])
def test_auth(client,path,body): assert client.post('/api/v1/'+path,json=body).status_code==401

def test_public(client):
    r=client.post('/api/v1/summarize',headers=H,json=S).json()
    assert 'Ghi chú riêng' not in json.dumps(r,ensure_ascii=False) and r['ticketStatus']=='IN_PROGRESS'
def test_internal(client):
    r=client.post('/api/v1/summarize',headers=H,json={**S,'includeInternal':True}).json()
    assert 'Ghi chú riêng' in r['summary']
def test_truncated(client):
    r=client.post('/api/v1/summarize',headers=H,json={**S,'description':'x'*2000}).json()
    assert r['truncated']
@pytest.mark.parametrize('patch',[{'title':''},{'status':'BAD'},{'comments':[S['comments'][0]]*2},{'resolutions':[' ']}])
def test_invalid_summary(client,patch): assert client.post('/api/v1/summarize',headers=H,json={**S,**patch}).status_code==422

def test_analytics(client):
    r=client.post('/api/v1/analytics',headers=H,json=A).json()
    assert r['completionRate']==50 and r['volumeChangePercent']==100 and len(r['insights'])==3

def test_empty(client):
    r=client.post('/api/v1/analytics',headers=H,json={'current':period('2026-12-01','2026-12-07',0,0),'previous':period('2026-11-24','2026-11-30',0,0)}).json()
    assert r['completionRate'] is None and r['volumeChangePercent'] is None and not r['insights']
@pytest.mark.parametrize('patch',[{'cohortClosed':21},{'byRequestType':[]},{'toDate':'2026-11-01'}])
def test_invalid_analytics(client,patch): assert client.post('/api/v1/analytics',headers=H,json={**A,'current':{**A['current'],**patch}}).status_code==422

def test_unequal_period(client): assert client.post('/api/v1/analytics',headers=H,json={**A,'previous':{**A['previous'],'fromDate':'2026-11-25'}}).status_code==422
@pytest.mark.parametrize('ids,status',[(['description'],'generated'),(['wrong'],'invalid_citation')])
def test_mock_summary(ids,status):
    def handler(req):
        assert 'Ghi chú riêng' not in json.loads(req.content)['messages'][1]['content']
        return httpx.Response(200,json={'message':{'content':json.dumps({'summary':'Lỗi mạng','sourceIds':ids})}})
    r=SummaryService('ollama',transport=httpx.MockTransport(handler)).summarize(SummaryInput(**S))
    assert r['status']==status

def test_mock_offline():
    def handler(req): raise httpx.ConnectError('offline',request=req)
    assert SummaryService('ollama',transport=httpx.MockTransport(handler)).summarize(SummaryInput(**S))['status']=='llm_unavailable'
