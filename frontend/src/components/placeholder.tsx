import Link from 'next/link';
export default function Placeholder({title}:{title:string}){return <section className="panel"><h1 className="page-title">{title}</h1><p className="muted">Đã tạo đường dẫn và bố cục. Chức năng nghiệp vụ sẽ được tích hợp ở giai đoạn tương ứng.</p><Link href="/portal" style={{color:'#2563eb'}}>Về trang chủ</Link></section>}
