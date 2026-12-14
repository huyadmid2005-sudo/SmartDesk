import json, os, sys, time
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from app.knowledge import KnowledgeIndex, SearchInput
root=Path(__file__).resolve().parents[1]
cases=[('wifi internet','wifi'),('laptop không truy cập mạng','wifi'),('quên mật khẩu','password'),('khôi phục tài khoản','password'),('máy in kẹt giấy','printer'),('printer không in','printer'),('xin nghỉ phép','leave'),('nghỉ việc riêng một ngày','leave'),('thanh toán chi phí','expense'),('hoàn ứng khoản chi','expense'),('đặt phòng họp','meeting'),('đăng ký địa điểm cuộc họp','meeting')]
index=KnowledgeIndex.from_env(); rows=[]
try:
 for query,expected in cases:
    start=time.perf_counter(); result=index.search(SearchInput(query=query,topK=3)); elapsed=(time.perf_counter()-start)*1000
    ids=list(dict.fromkeys(r['articleId'] for r in result['results']))
    rank=ids.index(expected)+1 if expected in ids else 0
    rows.append(dict(query=query,expected=expected,retrieved=ids,rank=rank,precisionAt3=int(rank>0)/3,recallAt3=int(rank>0),reciprocalRank=1/rank if rank else 0,latencyMs=round(elapsed,3)))
finally: index.close()
summary={k:sum(r[k] for r in rows)/len(rows) for k in ['precisionAt3','recallAt3','reciprocalRank','latencyMs']}
output={'note':'Synthetic benchmark, one relevant article per query; fixed denominator 3; not a production quality measure','cases':rows,'summary':summary}
(root/'evaluation/retrieval.json').write_text(json.dumps(output,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps(summary,indent=2))
