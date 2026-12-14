'use client';
import {ConfigProvider, App} from 'antd';
import {AuthProvider} from './auth-provider';
import viVN from 'antd/locale/vi_VN';
import {QueryClient,QueryClientProvider} from '@tanstack/react-query';
import {useState,type ReactNode} from 'react';
export default function Providers({children}:{children:ReactNode}){const [client]=useState(()=>new QueryClient({defaultOptions:{queries:{retry:1,staleTime:30000,refetchOnWindowFocus:false}}}));return <QueryClientProvider client={client}><ConfigProvider locale={viVN} theme={{token:{colorPrimary:'#2563eb',borderRadius:8,fontFamily:'Inter, Arial, sans-serif',colorText:'#0f172a'}}}><App><AuthProvider>{children}</AuthProvider></App></ConfigProvider></QueryClientProvider>}
