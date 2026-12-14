'use client';
import {createContext,useContext,useEffect,useState,useCallback,type ReactNode} from 'react';
import {useQueryClient} from '@tanstack/react-query';
import {login,logout,refreshSession,subscribeSession} from '@/lib/api';
import type {UserInfo} from '@/types/auth';
interface AuthContextValue {user:UserInfo|null;loading:boolean;signIn:(email:string,password:string)=>Promise<UserInfo>;signOut:()=>Promise<void>}
const Context=createContext<AuthContextValue|null>(null);
export function AuthProvider({children}:{children:ReactNode}){const [user,setUser]=useState<UserInfo|null>(null);const [loading,setLoading]=useState(true);const client=useQueryClient();useEffect(()=>{let active=true;const unsubscribe=subscribeSession(session=>{if(active){client.clear();setUser(session?.user??null);}});refreshSession().catch(()=>{}).finally(()=>{if(active)setLoading(false)});return ()=>{active=false;unsubscribe();};},[client]);const signIn=useCallback(async(email:string,password:string)=>{const result=await login(email,password);client.clear();setUser(result.user);return result.user;},[client]);const signOut=useCallback(async()=>{await logout();client.clear();setUser(null);},[client]);return <Context.Provider value={{user,loading,signIn,signOut}}>{children}</Context.Provider>}
export function useAuth(){const auth=useContext(Context);if(!auth)throw new Error('AuthProvider missing');return auth;}
