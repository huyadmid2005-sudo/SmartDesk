import type {Metadata} from 'next';
import {AntdRegistry} from '@ant-design/nextjs-registry';
import Providers from '@/providers/providers';
import './globals.css';
export const metadata:Metadata={title:'SmartDesk | Hỗ trợ nội bộ',description:'Hệ thống quản lý yêu cầu hỗ trợ nội bộ'};
export default function RootLayout({children}:{children:React.ReactNode}){return <html lang="vi"><body><AntdRegistry><Providers>{children}</Providers></AntdRegistry></body></html>}
