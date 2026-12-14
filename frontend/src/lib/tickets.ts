import {api} from './api';
import type {ApiResponse,PageResponse,Priority,TicketStatus} from '@/types/api';
export interface Option {id:number;name:string;active?:boolean;code?:string}
export interface TicketInput {departmentId:number;categoryId:number;requestTypeId:number;title:string;description:string;requestedPriority:Priority}
export interface Ticket extends TicketInput {id:number;ticketCode:string;requesterId:number;assigneeId:number|null;departmentName:string;categoryName:string;requestTypeName:string;priority:Priority;status:TicketStatus;version:number;createdAt:string}
export interface Attachment {id:number;originalName:string;sizeBytes:number;scanStatus:string;uploaderId:number;commentId:number|null;resolutionId:number|null}
export interface Overview {totalCreated:number;cohortClosed:number;closedInPeriod:number;currentStatus:{status:TicketStatus;total:number}[];fromDate:string;toDate:string}
export const statuses:Record<TicketStatus,string>={NEW:'Chờ tiếp nhận',ASSIGNED:'Đã phân công',IN_PROGRESS:'Đang xử lý',WAITING_FOR_INFO:'Chờ bổ sung',RESOLVED:'Đã giải quyết',CLOSED:'Đã đóng',CANCELLED:'Đã hủy'};
export const priorities:Record<Priority,string>={LOW:'Thấp',MEDIUM:'Trung bình',HIGH:'Cao',CRITICAL:'Khẩn cấp'};
export async function getData<T>(url:string,params?:object){return (await api.get<ApiResponse<T>>(url,{params})).data.data;}
export const departments=()=>getData<Option[]>('/departments/support');
export const categories=(departmentId:number)=>getData<Option[]>('/categories',{departmentId}).then(v=>v.filter(x=>x.active!==false));
export const types=(categoryId:number)=>getData<Option[]>('/request-types',{categoryId}).then(v=>v.filter(x=>x.active!==false));
export const listTickets=(params:object)=>getData<PageResponse<Ticket>>('/tickets/my',params);
export const getTicket=(id:number)=>getData<Ticket>(`/tickets/${id}`);
export const createTicket=async(input:TicketInput,key:string)=>(await api.post<ApiResponse<Ticket>>('/tickets',input,{headers:{'Idempotency-Key':key}})).data.data;
export const editTicket=async(id:number,version:number,ticket:TicketInput)=>(await api.put<ApiResponse<Ticket>>(`/tickets/${id}`,{version,ticket})).data.data;
export const cancelTicket=async(id:number,version:number,reason:string)=>(await api.post<ApiResponse<Ticket>>(`/tickets/${id}/cancel`,{version,reason})).data.data;
export async function uploadFile(id:number,file:File){const body=new FormData();body.append('file',file);return (await api.post<ApiResponse<Attachment>>(`/tickets/${id}/attachments`,body)).data.data;}
