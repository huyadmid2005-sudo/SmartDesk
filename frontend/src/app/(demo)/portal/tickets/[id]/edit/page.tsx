import {TicketDetail} from '@/components/employee-portal';
import {notFound} from 'next/navigation';
export default async function Page({params}:{params:Promise<{id:string}>}){const id=Number((await params).id);if(!Number.isSafeInteger(id)||id<=0)notFound();return <TicketDetail id={id} edit/>;}
