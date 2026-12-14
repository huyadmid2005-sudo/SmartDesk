import axios from 'axios';
import type {ApiResponse} from '@/types/api';
import type {LoginResponse} from '@/types/auth';
const settings={baseURL:process.env.NEXT_PUBLIC_API_URL || 'http://localhost:8080/api/v1',withCredentials:true,timeout:15000};
export const api=axios.create(settings);
const authApi=axios.create(settings);
let accessToken:string|null=null;
let generation=0;
let refreshFlight:Promise<LoginResponse>|null=null;
let onSession:(session:LoginResponse|null)=>void=()=>{};
export function subscribeSession(fn:typeof onSession){onSession=fn;return ()=>{if(onSession===fn)onSession=()=>{}};}
export function setAccessToken(token:string|null){accessToken=token;}
function apply(session:LoginResponse|null){setAccessToken(session?.accessToken??null);onSession(session);}
async function csrf(){const {data}=await authApi.get<ApiResponse<{headerName:string;token:string}>>('/auth/csrf');return {[data.data.headerName]:data.data.token};}
async function authPost<T>(url:string,body?:unknown){const headers=await csrf();const {data}=await authApi.post<ApiResponse<T>>(url,body,{headers});return data.data;}
export function refreshSession(){if(refreshFlight)return refreshFlight;const epoch=generation;const task=authPost<LoginResponse>('/auth/refresh').then(session=>{if(epoch!==generation)throw new Error('Phiên đã thay đổi.');apply(session);return session;}).catch(error=>{if(epoch===generation)apply(null);throw error;});refreshFlight=task;void task.finally(()=>{if(refreshFlight===task)refreshFlight=null;}).catch(()=>{});return task;}
export async function login(email:string,password:string){if(refreshFlight)await refreshFlight.catch(()=>{});generation++;const session=await authPost<LoginResponse>('/auth/login',{email,password});apply(session);return session;}
export async function logout(){if(refreshFlight)await refreshFlight.catch(()=>{});generation++;await authPost<void>('/auth/logout');apply(null);}
api.interceptors.request.use(config=>{(config as typeof config & {_epoch?:number})._epoch=generation;if(accessToken)config.headers.set('Authorization',`Bearer ${accessToken}`);return config;});
api.interceptors.response.use(r=>{if((r.config as typeof r.config & {_epoch?:number})._epoch!==generation)throw new Error("Phiên đã thay đổi.");return r;},async error=>{const config=error.config as (typeof error.config & {_retry?:boolean;_epoch?:number})|undefined;if(error.response?.status!==401||!config||config._retry||config._epoch!==generation||!accessToken)return Promise.reject(error);config._retry=true;const sent=config.headers?.get?.('Authorization')??config.headers?.Authorization;if(sent===`Bearer ${accessToken}`)await refreshSession();if(!accessToken||config._epoch!==generation)return Promise.reject(error);config.headers.set('Authorization',`Bearer ${accessToken}`);return api.request(config);});
export function errorMessage(error:unknown){if(axios.isAxiosError(error))return error.response?.data?.message||(error.code==='ERR_NETWORK'?'Không kết nối được Backend.':error.message);return error instanceof Error?error.message:'Có lỗi xảy ra.';}
// Public recovery calls do not attach an access token or trigger refresh.
const recoveryApi=axios.create({...settings,withCredentials:false});
export async function publicPasswordRequest(path:string,body:unknown){const {data}=await recoveryApi.post<ApiResponse<unknown>>(path,body);return data;}
export function clearSession(){generation++;apply(null);}
