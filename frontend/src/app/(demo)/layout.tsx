'use client';
import Shell from '@/components/shell';
import {useAuth} from '@/providers/auth-provider';
import {canAccess,homeFor} from '@/lib/access';
import {usePathname,useRouter} from 'next/navigation';
import {useEffect,type ReactNode} from 'react';
import {Spin,Result,Button} from 'antd';
export default function ProtectedLayout({children}:{children:ReactNode}){const {user,loading}=useAuth();const router=useRouter();const path=usePathname();useEffect(()=>{if(!loading&&!user)router.replace('/login')},[user,loading,router]);if(loading||!user)return <div className="auth-center"><Spin size="large"/></div>;return <Shell>{canAccess(user,path)?children:<Result status="403" title="Không có quyền truy cập" subTitle="Tài khoản không được phép sử dụng chức năng này." extra={<Button type="primary" onClick={()=>router.replace(homeFor(user))}>Về trang chủ</Button>}/>}</Shell>}
