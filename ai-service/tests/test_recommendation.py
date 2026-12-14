import pytest
from test_api import client, HEADERS
from app.recommendation import MATRIX

@pytest.mark.parametrize('impact,urgency,expected',[(i,u,p) for i,row in MATRIX.items() for u,p in row.items()])
def test_matrix(client,impact,urgency,expected):
    r=client.post('/api/v1/priority',headers=HEADERS,json={'title':'Hỗ trợ','description':'Yêu cầu mới','impact':impact,'urgency':urgency})
    assert r.status_code==200 and r.json()['priority']==expected

@pytest.mark.parametrize('text,expected',[('Toàn công ty không thể làm việc','CRITICAL'),('Chỉ mình tôi, không gấp','LOW'),('Cần hỗ trợ',None),('Toàn công ty nhưng chỉ mình tôi, cần xử lý ngay',None),('Không phải toàn công ty, cần xử lý ngay',None)])
def test_hints(client,text,expected):
    r=client.post('/api/v1/priority',headers=HEADERS,json={'title':'Yêu cầu','description':text})
    assert r.status_code==200 and r.json()['priority']==expected

def agent(id,**kwargs):
    return dict(agentId=id,active=True,eligible=True,skillScore=80,openTickets=2,capacity=10,resolvedCount=20,ratingCount=10,averageRating=5,**{}) | kwargs

def call(client, candidates, **kwargs):
    return client.post('/api/v1/recommend-agent',headers=HEADERS,json=dict(departmentId=1,requestTypeId=5,candidates=candidates)|kwargs)

def test_ranking(client):
    r=call(client,[agent(2),agent(3,openTickets=0),agent(4,active=False),agent(5,eligible=False)])
    assert r.status_code==200 and r.json()['recommendedAgentId']==3 and r.json()['excludedCount']==2
    assert r.json()['candidates'][0]['score']==85

def test_capacity(client):
    r=call(client,[agent(2,openTickets=10),agent(3,openTickets=11)])
    assert r.json()['recommendedAgentId'] is None

def test_empty(client):
    assert call(client,[]).json()['recommendedAgentId'] is None

def test_new_agent(client):
    r=call(client,[agent(2,skillScore=None,resolvedCount=0,ratingCount=0,averageRating=None)])
    assert r.json()['candidates'][0]['performanceScore']==50
    assert r.json()['candidates'][0]['skillScore']==50

def test_tie(client):
    assert call(client,[agent(5),agent(2)]).json()['recommendedAgentId']==2

@pytest.mark.parametrize('candidates',[[agent(2),agent(2)],[agent(2,capacity=0)],[agent(2,openTickets=-1)],[agent(2,averageRating=6)],[agent(2,ratingCount=21)],[agent(2,ratingCount=0)],[agent(2,skillScore=101)]])
def test_invalid(client,candidates):
    assert call(client,candidates).status_code==422

@pytest.mark.parametrize('path,payload',[('/api/v1/priority',{'title':'x','description':'y'}),('/api/v1/recommend-agent',{'departmentId':1,'requestTypeId':5,'candidates':[]})])
def test_auth(client,path,payload):
    assert client.post(path,json=payload).status_code==401
