# SmartDesk AI 9.1–9.2
Foundation only. No trained model, no external AI provider, no database access.

Windows PowerShell (Python 3.13 recommended, tested with 3.13.5):

```powershell
py -3.13 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements-dev.txt
$env:AI_SERVICE_TOKEN = ( .\.venv\Scripts\python.exe -c "import secrets; print(secrets.token_urlsafe(32))" )
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --reload
```

Swagger http://127.0.0.1:8000/docs. GET /health is public and only reports process health. GET /api/v1/capabilities requires X-Service-Token. In another terminal provide the same secret securely, or use Swagger Authorize. Never send this secret to Next.js. Use a securely generated secret, private network and TLS in production; disable public access to docs. No CORS enabled intentionally.

Run tests: `.\.venv\Scripts\python.exe -m pytest -q`.
Six tests passed in the authoring environment using installed dependencies. Fresh dependency installation and Spring Boot integration not tested. Classification, priority, RAG, recommendation and summary intentionally report false until implemented. No API key for an external AI provider required.

## 9.3–9.4 Classification
Python 3.13, install requirements-dev.txt. Run `python scripts/train.py` to regenerate the synthetic CSV and trusted local model; `python -m pytest -q` runs 15 tests. Set AI_SERVICE_TOKEN (at least 32 chars) before `python -m uvicorn app.main:app --host 127.0.0.1 --port 8000`.
POST /api/v1/classify with X-Service-Token and JSON {"title":"wifi mất mạng","description":"Xin hỗ trợ."}. Returns suggestion (nullable), confidence, accepted, modelVersion, algorithm. Threshold .55 is heuristic, not calibrated. Spring Boot must validate IDs against current active catalog before presenting or applying suggestions. Never load untrusted joblib files. Dataset uses 150 scenario families with ten generic descriptions each, split 70/10/20 by scenario. Metrics on synthetic data do not establish real-world accuracy. No external AI calls. Existing foundation API capabilities now reports classification=true.

## 9.5–9.6 Priority and agent recommendations
POST /api/v1/priority: title, description, optional impact and urgency (LOW/MEDIUM/HIGH). Rules return nullable priority and needsClarification; always confirm suggested values with a human. Keyword matching is heuristic, not robust negation or semantic analysis.
POST /api/v1/recommend-agent: departmentId, requestTypeId, candidates, optional limit (1–20). Candidate fields: agentId, active, eligible, skillScore (nullable 0–100), openTickets, capacity (positive), resolvedCount, ratingCount, averageRating (nullable 1–5). All counts must describe consistent periods and populations. Spring Boot must construct eligible candidates from trusted current database data, not browser input, and revalidate before assignment. No direct MySQL access. No skill or capacity columns currently exist: use neutral skill when unknown and configurable capacity until a governed profile is implemented. Rating score uses neutral prior of 10 ratings; never use score for HR evaluation. At-capacity candidates can be shown but are not automatically recommended. No assignment or priority changes are performed. Weights 50/30/20 are heuristic; review with managers. No external provider. Existing model remains unchanged. 43 pytest tests passed locally, Windows and cross-service integration not tested.

## 9.7–9.8 Knowledge search
- Default: local in-memory character hashing (2048 dimensions), cosine search, no extra model download. This is lexical vector search, not learned semantic search.
- Sample manifest `data/knowledge/manifest.json` contains 8 synthetic articles. Update manifest and documents then restart to rebuild; no runtime CRUD or persistent index. Documents must be trusted, <=10 MiB, extracted text <=100000 characters. PDF text only, no OCR; DOCX paragraphs and tables.
- `POST /api/v1/knowledge/search` with `X-Service-Token`, body `{"query":"lỗi kết nối wifi internet","departmentIds":[],"supportDepartmentIds":[],"topK":5}`. Only trusted Spring Boot may supply authorized department IDs. COMPANY means available to authenticated enterprise users, not public internet. Service token is not end-user authorization. Never expose this API directly to browsers. Scope filtering precedes ranking. No document text logging. Source citations are articleId/title/chunkIndex, not PDF page numbers.
- Optional semantic/Qdrant mode (NOT tested in delivery environment): `python -m pip install -r requirements-semantic.txt`; set `AI_EMBEDDING=semantic` and `AI_VECTOR_BACKEND=qdrant` before starting. Downloads multilingual-e5-small from Hugging Face on first use; Qdrant embedded in-memory, no server needed. Use compatible PyTorch/Python wheels; Python 3.12 environment may be needed. Thresholds .20 (hash) and .78 (E5) are provisional, not calibrated. No fallback if optional dependencies fail; revert environment settings to local/hash. Keep single process for demo, restart after edits. Production needs persistent versioned index, ingestion sandbox, approval/revocation workflow and server-side access tests.
- Test: `python -m pytest -q` (60 tests passed in delivery environment; optional backend not executed).

## 9.9–9.10: RAG & AI Support Assistant

- `POST /api/v1/chat`, X-Service-Token, body `{"query":"lỗi kết nối wifi internet","topK":3,"departmentIds":[],"supportDepartmentIds":[],"previousQuestions":[]}`.
- Default `AI_CHAT_MODE=extractive`: returns a verbatim chunk (not a generated answer). `AI_CHAT_MODE=ollama` calls local `http://127.0.0.1:11434/api/chat` with a structured JSON schema. Default `AI_OLLAMA_MODEL=qwen2.5:3b`. Install Ollama from https://ollama.com/download, run `ollama pull qwen2.5:3b`, ensure Ollama is running, then restart FastAPI with mode ollama. No cloud API key required. Do not expose either service to the public internet.
- `status`: retrieved, generated, insufficient, invalid_citation, llm_unavailable. `sources`: retrieved chunks actually cited, with sourceId and metadata. `suggestTicket` is advisory, never creates a ticket. Citation IDs are validated; factual grounding is not guaranteed. Extractive fallback may be irrelevant; review source. No real LLM execution in this environment; tests mock the HTTP endpoint.
- Previous questions (up to 3) provide limited conversational context; no persistent session. Spring Boot must derive scopes and validate history ownership, never trust browser-provided IDs. The current question and the last previous question may be combined for retrieval. Avoid sending credentials or sensitive data. Prompt injection mitigation is partial; no tools or DB access for LLM. Render answers as plain text, not raw HTML.
- `python -m pytest -q`: 72 passed, including 12 new RAG tests. Qdrant and semantic embedding remain untested. No Spring Boot/Frontend integration yet.

## 9.11–9.12: Summary & Analytics

- `POST /api/v1/summarize`: ticketId, title, description, status, comments [{id,kind,content}], resolutions [string], includeInternal (default false). Caller must authorize and order records chronologically; never expose includeInternal to browser control. Extractive mode includes description and latest 8 visible comments / 3 resolutions, truncated flag indicates omissions. Set AI_SUMMARY_MODE=ollama for optional local generation; AI_OLLAMA_MODEL defaults to qwen2.5:3b. Source ID validation does not prove factual entailment. No root cause is inferred by deterministic mode.
- `POST /api/v1/analytics`: current and optional previous period, each with fromDate/toDate (inclusive), totalCreated, cohortClosed, byRequestType [{requestTypeId,name,count}]. Period counts must sum to total; previous period must be non-overlapping and equal length. Rates are percentages; null for zero denominator. Thresholds 20% growth AND 5 extra tickets, completion below 70% with >=10 tickets are heuristic, not statistical anomaly detection. Current status of cohort is not historical snapshot. Spring Boot must enforce identical authorization scope and supply aggregated counts by request type (new query needed). No database changes in this release.
- Both endpoints require X-Service-Token. Do not forward credentials or sensitive data unnecessarily. Extractive output is raw text; render as text, not HTML. Ollama integration was tested using mock HTTP, not a live model. Local tests: 90 passed. Existing semantic/Qdrant modes remain untested. No Spring Boot integration yet.
