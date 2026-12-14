import json, os, re, unicodedata, uuid
from pathlib import Path
from typing import Literal
import numpy as np
from pydantic import BaseModel, Field, ConfigDict, model_validator
from sklearn.feature_extraction.text import HashingVectorizer

ROOT = Path(__file__).resolve().parents[1]
Scope = Literal['COMPANY','DEPARTMENT','SUPPORT']

class Article(BaseModel):
    model_config = ConfigDict(extra='forbid', str_strip_whitespace=True)
    articleId: str = Field(pattern=r'^[a-zA-Z0-9_-]{1,80}$')
    title: str = Field(min_length=1,max_length=255)
    text: str = Field(min_length=1,max_length=100000)
    scope: Scope
    departmentId: int | None = Field(default=None,gt=0)
    @model_validator(mode='after')
    def valid_scope(self):
        if (self.scope == 'COMPANY') != (self.departmentId is None):
            raise ValueError('Invalid scope/department combination')
        return self

class SearchInput(BaseModel):
    model_config = ConfigDict(extra='forbid', str_strip_whitespace=True)
    query: str = Field(min_length=2,max_length=2000)
    departmentIds: list[int] = Field(default_factory=list,max_length=100)
    supportDepartmentIds: list[int] = Field(default_factory=list,max_length=100)
    topK: int = Field(default=5,ge=1,le=20)
    @model_validator(mode='after')
    def valid_ids(self):
        if any(i <= 0 for i in self.departmentIds+self.supportDepartmentIds):
            raise ValueError('Department IDs must be positive')
        return self

def clean(text):
    return re.sub(r'\s+', ' ', unicodedata.normalize('NFC',text)).strip()

def chunks(text, size=120, overlap=25):
    words=clean(text).split()
    if not 0 <= overlap < size: raise ValueError('Invalid chunk size')
    result=[]
    for start in range(0,len(words),size-overlap):
        result.append(' '.join(words[start:start+size]))
        if start+size >= len(words): break
    return result

def extract(path: Path):
    if path.stat().st_size > 10*1024*1024: raise ValueError('File too large')
    ext=path.suffix.lower()
    if ext in ('.txt','.md'): text=path.read_text(encoding='utf-8-sig')
    elif ext=='.pdf':
        from pypdf import PdfReader
        reader=PdfReader(path)
        if reader.is_encrypted or len(reader.pages)>200: raise ValueError('Unsupported PDF')
        text='\n'.join(p.extract_text() or '' for p in reader.pages)
    elif ext=='.docx':
        from docx import Document
        import zipfile
        with zipfile.ZipFile(path) as z:
            if sum(i.file_size for i in z.infolist())>50*1024*1024: raise ValueError('DOCX expanded size too large')
        d=Document(path)
        text='\n'.join([p.text for p in d.paragraphs]+[' | '.join(c.text for c in r.cells) for t in d.tables for r in t.rows])
    else: raise ValueError('Unsupported document type')
    text=clean(text)
    if not text or len(text)>100000: raise ValueError('Empty or oversized extracted text')
    return text

class HashEmbedding:
    name='hash-char-v1'
    dimension=2048
    def __init__(self):
        self.vectorizer=HashingVectorizer(analyzer='char',ngram_range=(2,4),n_features=self.dimension,alternate_sign=False,norm='l2')
    def encode(self, texts, query=False):
        return self.vectorizer.transform(texts).toarray().astype(np.float32)

class SemanticEmbedding:
    name='intfloat/multilingual-e5-small'
    dimension=384
    def __init__(self):
        from sentence_transformers import SentenceTransformer
        self.model=SentenceTransformer(self.name, trust_remote_code=False)
    def encode(self,texts,query=False):
        return np.asarray(self.model.encode([('query: ' if query else 'passage: ')+x for x in texts],normalize_embeddings=True),dtype=np.float32)

def allowed(row, q):
    return row['scope']=='COMPANY' or (row['scope']=='DEPARTMENT' and row['departmentId'] in q.departmentIds) or (row['scope']=='SUPPORT' and row['departmentId'] in q.supportDepartmentIds)

class KnowledgeIndex:
    def __init__(self, articles, embedding=None, qdrant_path=None):
        self.embedding=embedding or HashEmbedding()
        self.rows=[]
        seen=set()
        for article in articles:
            if article.articleId in seen: raise ValueError('Duplicate article ID')
            seen.add(article.articleId)
            for i,text in enumerate(chunks(article.text)):
                self.rows.append(dict(articleId=article.articleId,title=article.title,scope=article.scope,departmentId=article.departmentId,chunkIndex=i,text=text))
        if not self.rows: raise ValueError('Empty knowledge index')
        self.vectors=self.embedding.encode([r['title']+' '+r['text'] for r in self.rows])
        self.client=None
        if qdrant_path is not None:
            from qdrant_client import QdrantClient, models
            self.client=QdrantClient(":memory:") if qdrant_path == ":memory:" else QdrantClient(path=qdrant_path)
            self.collection='smartdesk_'+('semantic' if isinstance(self.embedding,SemanticEmbedding) else 'hash')
            # New in-memory collection for a complete snapshot. Persistent paths are not overwritten.
            if self.client.collection_exists(self.collection):
                self.client.close(); raise RuntimeError('Use a fresh Qdrant path for each snapshot')
            self.client.create_collection(self.collection,vectors_config=models.VectorParams(size=self.embedding.dimension,distance=models.Distance.COSINE))
            self.client.upsert(self.collection,points=[models.PointStruct(id=str(uuid.uuid5(uuid.NAMESPACE_URL,f"{r['articleId']}:{r['chunkIndex']}")),vector=v.tolist(),payload=r) for r,v in zip(self.rows,self.vectors)])
    @classmethod
    def from_env(cls):
        path=Path(os.getenv('AI_KNOWLEDGE_MANIFEST',str(ROOT/'data/knowledge/manifest.json')))
        articles=[]
        for row in json.loads(path.read_text(encoding='utf-8')):
            row=dict(row); file=(path.parent/row.pop('file')).resolve()
            if not file.is_relative_to(path.parent.resolve()): raise ValueError('Invalid document path')
            articles.append(Article(**row,text=extract(file)))
        mode=os.getenv('AI_EMBEDDING','hash')
        backend=os.getenv('AI_VECTOR_BACKEND','local')
        if mode not in ('hash','semantic') or backend not in ('local','qdrant'): raise ValueError('Invalid embedding/vector backend')
        return cls(articles,SemanticEmbedding() if mode=='semantic' else HashEmbedding(),':memory:' if backend=='qdrant' else None)
    def close(self):
        if self.client: self.client.close()
    def search(self,q):
        vector=self.embedding.encode([q.query],query=True)[0]
        threshold=.20 if isinstance(self.embedding,HashEmbedding) else .78
        if self.client:
            from qdrant_client import models
            conditions=[models.FieldCondition(key='scope',match=models.MatchValue(value='COMPANY'))]
            for scope,ids in [('DEPARTMENT',q.departmentIds),('SUPPORT',q.supportDepartmentIds)]:
                if ids: conditions.append(models.Filter(must=[models.FieldCondition(key='scope',match=models.MatchValue(value=scope)),models.FieldCondition(key='departmentId',match=models.MatchAny(any=ids))]))
            points=self.client.query_points(self.collection,query=vector.tolist(),query_filter=models.Filter(should=conditions),limit=q.topK,score_threshold=threshold,with_payload=True).points
            hits=[dict(p.payload,score=round(float(p.score),6)) for p in points if allowed(p.payload,q)]
        else:
            scores=self.vectors @ vector
            ranked=sorted((i for i,r in enumerate(self.rows) if allowed(r,q) and scores[i]>=threshold),key=lambda i:(-float(scores[i]),self.rows[i]['articleId'],self.rows[i]['chunkIndex']))[:q.topK]
            hits=[dict(self.rows[i],score=round(float(scores[i]),6)) for i in ranked]
        return {'results':hits,'embeddingModel':self.embedding.name,'vectorBackend':'qdrant' if self.client else 'local','scoreThreshold':threshold}
