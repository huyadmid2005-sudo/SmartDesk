import {TicketForm} from '@/components/employee-portal';
export default async function Page({searchParams}:{searchParams:Promise<{departmentId?:string}>}){const q=await searchParams;const id=Number(q.departmentId);return <TicketForm initialDepartment={Number.isSafeInteger(id)&&id>0?id:undefined}/>;}
