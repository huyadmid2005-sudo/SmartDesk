"""Advisory rules only; caller must authorize and validate current data."""
import unicodedata
from typing import Literal
from pydantic import BaseModel, Field, ConfigDict, model_validator
from app.classification import ClassificationInput

Level = Literal['LOW', 'MEDIUM', 'HIGH']
MATRIX = {
    'LOW': {'LOW':'LOW','MEDIUM':'LOW','HIGH':'MEDIUM'},
    'MEDIUM': {'LOW':'LOW','MEDIUM':'MEDIUM','HIGH':'HIGH'},
    'HIGH': {'LOW':'MEDIUM','MEDIUM':'HIGH','HIGH':'CRITICAL'},
}
# High precision hints, not semantic understanding. No inference from mere absence.
IMPACT = {'HIGH': ('toàn công ty','toàn doanh nghiệp','mọi phòng ban','nhiều bộ phận'),
          'MEDIUM': ('cả phòng','cả nhóm','toàn bộ phòng'),
          'LOW': ('chỉ mình tôi','chỉ máy của tôi','một cá nhân')}
URGENCY = {'HIGH': ('không thể làm việc','ngừng hoạt động hoàn toàn','cần xử lý ngay','không thể tiếp tục'),
           'MEDIUM': ('cần xử lý sớm','trong hôm nay'),
           'LOW': ('không gấp','có thể chờ','không khẩn cấp')}

class PriorityInput(ClassificationInput):
    impact: Level | None = None
    urgency: Level | None = None

def hint(text, rules):
    hits = {level: [phrase for phrase in phrases if phrase in text] for level, phrases in rules.items()}
    matches = [level for level, phrases in hits.items() if phrases]
    # Conflicting evidence and common negation contexts require confirmation.
    if len(matches) != 1 or any(x in text for x in ('không phải','chưa chắc','không ảnh hưởng','không cần xử lý ngay','không phải là')):
        return None, []
    level = matches[0]
    return level, hits[level]

def priority(payload: PriorityInput):
    text = unicodedata.normalize('NFC', payload.title+' '+payload.description).casefold()
    i, ie = hint(text, IMPACT)
    u, ue = hint(text, URGENCY)
    impact, urgency = payload.impact or i, payload.urgency or u
    missing = [name for name, value in [('impact',impact),('urgency',urgency)] if value is None]
    return {'impact':impact,'urgency':urgency,'priority':None if missing else MATRIX[impact][urgency],
            'needsClarification':missing,'requiresConfirmation':True,
            'sources':{'impact':'provided' if payload.impact else 'keyword' if i else 'unknown',
                       'urgency':'provided' if payload.urgency else 'keyword' if u else 'unknown'},
            'evidence':{'impact':[] if payload.impact else ie,'urgency':[] if payload.urgency else ue},
            'modelVersion':'priority-rules-v1'}

class Candidate(BaseModel):
    model_config = ConfigDict(extra='forbid')
    agentId: int = Field(gt=0, strict=True)
    active: bool = Field(strict=True)
    eligible: bool = Field(strict=True)
    skillScore: float | None = Field(default=None,ge=0,le=100,allow_inf_nan=False)
    openTickets: int = Field(ge=0,strict=True)
    capacity: int = Field(gt=0,le=1000,strict=True)
    resolvedCount: int = Field(ge=0,strict=True)
    ratingCount: int = Field(ge=0,strict=True)
    averageRating: float | None = Field(default=None,ge=1,le=5,allow_inf_nan=False)
    @model_validator(mode='after')
    def validate_counts(self):
        if self.ratingCount > self.resolvedCount or (self.ratingCount == 0) != (self.averageRating is None):
            raise ValueError('Rating count and average inconsistent with resolved count')
        return self

class AgentInput(BaseModel):
    model_config = ConfigDict(extra='forbid')
    departmentId: int = Field(gt=0,strict=True)
    requestTypeId: int = Field(gt=0,strict=True)
    candidates: list[Candidate] = Field(max_length=500)
    limit: int = Field(default=5,ge=1,le=20,strict=True)
    @model_validator(mode='after')
    def unique(self):
        if len({c.agentId for c in self.candidates}) != len(self.candidates):
            raise ValueError('Duplicate agentId')
        return self

def recommend(payload: AgentInput):
    rows=[]; excluded=0
    for c in payload.candidates:
        if not c.active or not c.eligible:
            excluded+=1; continue
        # Neutral priors for missing skills and sparse ratings; do not penalize new staff.
        skill = c.skillScore if c.skillScore is not None else 50.0
        availability = 100*max(0,1-c.openTickets/c.capacity)
        performance = (50*10 + (c.averageRating-1)*25*c.ratingCount)/(10+c.ratingCount) if c.ratingCount else 50.0
        score = .5*skill+.3*availability+.2*performance
        rows.append({'agentId':c.agentId,'score':round(score,4),'skillScore':round(skill,4),
                     'availabilityScore':round(availability,4),'performanceScore':round(performance,4),
                     'openTickets':c.openTickets,'capacity':c.capacity,'atCapacity':c.openTickets>=c.capacity,
                     'skillKnown':c.skillScore is not None,'ratingCount':c.ratingCount})
    # At capacity is not a legal eligibility condition; show separately and don't recommend automatically.
    rows.sort(key=lambda r:(r['atCapacity'],-r['score'],r['openTickets'],r['agentId']))
    available=[r for r in rows if not r['atCapacity']]
    return {'departmentId':payload.departmentId,'requestTypeId':payload.requestTypeId,
            'recommendedAgentId':available[0]['agentId'] if available else None,
            'candidates':rows[:payload.limit],'excludedCount':excluded,'eligibleCount':len(rows),
            'weights':{'skill':.5,'availability':.3,'performance':.2},'modelVersion':'agent-scoring-v1'}
