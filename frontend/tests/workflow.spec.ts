import {test,expect,request,type APIRequestContext} from '@playwright/test';
import {randomUUID} from 'node:crypto';
const base=process.env.E2E_API_URL||'http://localhost:8080/api/v1';
async function call(ctx:APIRequestContext,method:string,path:string,body?:unknown,headers?:Record<string,string>,expected=200){
 const res=await ctx.fetch(base+path,{method,data:body,headers});
 expect(res.status(),`${method} ${path}`).toBe(expected);return (await res.json()).data;
}
async function session(role:string){const ctx=await request.newContext();try{const csrf=await call(ctx,'GET','/auth/csrf');const auth=await call(ctx,'POST','/auth/login',{email:role+'@smartdesk.example',password:process.env[`E2E_${role.toUpperCase()}_PASSWORD`]||process.env.E2E_PASSWORD},{[csrf.headerName]:csrf.token});return {ctx,headers:{Authorization:`Bearer ${auth.accessToken}`}};}catch(e){await ctx.dispose();throw e;}}
test('API: tạo, phân công, xử lý, đóng, đánh giá và kiểm tra quyền',async()=>{
 test.skip(process.env.E2E_ALLOW_WRITE!=='true','Chỉ chạy trên DB test; đặt E2E_ALLOW_WRITE=true.');
 test.skip(!['employee','manager','agent'].every(r=>process.env[`E2E_${r.toUpperCase()}_PASSWORD`]||process.env.E2E_PASSWORD),'Thiếu mật khẩu test.');
 const sessions:Awaited<ReturnType<typeof session>>[]=[];
 try{for(const role of ['employee','manager','agent'])sessions.push(await session(role));
 const [e,m,a]=sessions;const run=(s:typeof e,method:string,path:string,body?:unknown,status=200,extra?:Record<string,string>)=>call(s.ctx,method,path,body,{...s.headers,...extra},status);
 const input={departmentId:1,categoryId:3,requestTypeId:5,title:'E2E '+randomUUID(),description:'Kiểm thử tự động SmartDesk',requestedPriority:'MEDIUM'};const key=randomUUID();
 const t=await run(e,'POST','/tickets',input,201,{'Idempotency-Key':key});const p=`/tickets/${t.id}`;
 const replay=await run(e,'POST','/tickets',input,200,{'Idempotency-Key':key});expect(replay.id).toBe(t.id);
 const candidates=await run(m,'GET','/tickets/assignment-candidates?departmentId=1');expect(candidates.some((x:{userId:number})=>x.userId===2)).toBeTruthy();
 await run(m,'POST',p+'/assign',{assigneeId:2,version:t.version});
 const detail=()=>run(e,'GET',p);let d=await detail();expect(d.status).toBe('ASSIGNED');
 await run(a,'POST',p+'/accept',{version:d.version});d=await detail();expect(d.status).toBe('IN_PROGRESS');
 await run(a,'POST',p+'/comments',{kind:'INTERNAL',content:'Ghi chú kiểm thử riêng tư'},201);
 const comments=await run(e,'GET',p+'/comments');expect(comments.some((x:{kind:string})=>x.kind==='INTERNAL')).toBeFalsy();
 d=await detail();await run(a,'POST',p+'/request-info',{version:d.version,content:'Bổ sung thông tin'});d=await detail();expect(d.status).toBe('WAITING_FOR_INFO');
 await run(e,'POST',p+'/provide-info',{version:d.version,content:'Đã bổ sung thông tin'});d=await detail();expect(d.status).toBe('IN_PROGRESS');
 await run(a,'POST',p+'/resolve',{version:d.version,resolution:'Đã khắc phục'});d=await detail();expect(d.status).toBe('RESOLVED');
 await run(e,'POST',p+'/close',{version:d.version});d=await detail();expect(d.status).toBe('CLOSED');
 await run(e,'POST',p+'/rating',{score:5,comment:'E2E'},201);await run(e,'POST',p+'/rating',{score:5},409);
 await run(e,'GET','/reports/overview',undefined,403);
 }finally{await Promise.all(sessions.map(s=>s.ctx.dispose()));}
});
