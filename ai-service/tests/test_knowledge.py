import pytest
from test_api import client, HEADERS
from app.knowledge import Article, SearchInput, KnowledgeIndex, chunks, extract

def test_wifi(client):
    r=client.post('/api/v1/knowledge/search',headers=HEADERS,json={'query':'lỗi kết nối wifi internet'})
    assert r.status_code==200 and r.json()['results'][0]['articleId']=='wifi'

def test_auth_search(client):
    assert client.post('/api/v1/knowledge/search',json={'query':'wifi'}).status_code==401

@pytest.mark.parametrize('scope,department_ids,support_ids,expected', [('DEPARTMENT',[],[],False),('DEPARTMENT',[2],[],True),('DEPARTMENT',[1],[2],False),('SUPPORT',[1],[],False),('SUPPORT',[],[2],False),('SUPPORT',[],[1],True)])
def test_access(scope,department_ids,support_ids,expected):
    dept=2 if scope=='DEPARTMENT' else 1
    index=KnowledgeIndex([Article(articleId='restricted',title='Tài liệu bí mật',text='quy trình tài liệu bí mật',scope=scope,departmentId=dept)])
    r=index.search(SearchInput(query='tài liệu bí mật',departmentIds=department_ids,supportDepartmentIds=support_ids))
    assert bool(r['results'])==expected

@pytest.mark.parametrize('payload',[{'query':' '},{'query':'wifi','topK':21},{'query':'wifi','departmentIds':[0]}])
def test_invalid_search(client,payload):
    assert client.post('/api/v1/knowledge/search',headers=HEADERS,json=payload).status_code==422

def test_unknown(client):
    assert client.post('/api/v1/knowledge/search',headers=HEADERS,json={'query':'zzzzzzqqqqqq'}).json()['results']==[]

def test_chunks():
    c=chunks(' '.join(str(i) for i in range(240)))
    assert len(c)==3 and c[0].split()[-25:]==c[1].split()[:25]

def test_txt(tmp_path):
    p=tmp_path/'x.txt'; p.write_text('Xin chào\n Việt Nam',encoding='utf-8'); assert extract(p)=='Xin chào Việt Nam'

def test_docx(tmp_path):
    from docx import Document
    p=tmp_path/'x.docx'; d=Document(); d.add_paragraph('Hướng dẫn nội bộ'); d.save(p); assert extract(p)=='Hướng dẫn nội bộ'

def test_pdf(tmp_path):
    from pypdf import PdfWriter
    p=tmp_path/'x.pdf'; w=PdfWriter(); w.add_blank_page(width=100,height=100); w.write(p)
    with pytest.raises(ValueError): extract(p)

def test_unsupported(tmp_path):
    p=tmp_path/'x.exe'; p.write_bytes(b'hello')
    with pytest.raises(ValueError): extract(p)
