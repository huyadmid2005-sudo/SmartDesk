'use client';
import {useAuth} from '@/providers/auth-provider';
import Link from 'next/link';
import {Descriptions,Tag} from 'antd';
export default function Page(){const {user}=useAuth();if(!user)return null;return <section className="panel"><h1 className="page-title">Hồ sơ cá nhân</h1><Descriptions column={1} bordered><Descriptions.Item label="Họ và tên">{user.fullName}</Descriptions.Item><Descriptions.Item label="Email">{user.email}</Descriptions.Item><Descriptions.Item label="Phòng ban">{user.departmentName}</Descriptions.Item><Descriptions.Item label="Vai trò">{user.roles.map(role=><Tag key={role}>{role}</Tag>)}</Descriptions.Item></Descriptions><Link className="auth-link" href="/change-password">Đổi mật khẩu</Link></section>}
