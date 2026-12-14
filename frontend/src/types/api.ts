export interface ApiResponse<T> { success: boolean; code: string; message: string; data: T; errors?: {field:string;message:string}[] }
export interface PageResponse<T> {content:T[];page:number;size:number;totalElements:number;totalPages:number;first?:boolean;last?:boolean}
export type TicketStatus = 'NEW'|'ASSIGNED'|'IN_PROGRESS'|'WAITING_FOR_INFO'|'RESOLVED'|'CLOSED'|'CANCELLED';
export type Priority = 'LOW'|'MEDIUM'|'HIGH'|'CRITICAL';
