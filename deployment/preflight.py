from pathlib import Path
import base64, sys
root=Path(__file__).resolve().parents[1]
errors=[]
for name in ('backend/pom.xml','backend/src/main/resources/application.properties','frontend/package.json','ai-service/models/classification.joblib','.env'):
 if not (root/name).is_file(): errors.append('Missing '+name)
if (root/'.env').is_file():
 values=dict(line.split('=',1) for line in (root/'.env').read_text(encoding='utf-8-sig').splitlines() if '=' in line and not line.lstrip().startswith('#'))
 for key in ('MYSQL_ROOT_PASSWORD','DB_PASSWORD','JWT_SECRET','AI_SERVICE_TOKEN'):
    if not values.get(key,'').strip(): errors.append('Missing secret '+key)
 if len(values.get('AI_SERVICE_TOKEN',''))<32: errors.append('AI_SERVICE_TOKEN must have >=32 characters')
 try:
    if len(base64.b64decode(values.get('JWT_SECRET',''),validate=True))<32: raise ValueError()
 except Exception: errors.append('JWT_SECRET must be base64 of >=32 bytes')
 if values.get('DEV_INIT_ACCOUNTS')=='true' and len(values.get('DEV_PASSWORD',''))<12: errors.append('DEV_PASSWORD must have >=12 characters')
if errors:
 print('\n'.join(errors)); sys.exit(1)
print('Basic preflight OK; compile and integration still required.')
