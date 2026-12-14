import {test,expect,type Page} from '@playwright/test';
const users = [
 ['employee','/portal'], ['agent','/workspace/my-work'], ['manager','/workspace/dashboard'], ['director','/reports'], ['admin','/admin/users']
] as const;
async function login(page:Page, role:string){
 const password=process.env[`E2E_${role.toUpperCase()}_PASSWORD`] || process.env.E2E_PASSWORD;
 test.skip(!password, 'Cần mật khẩu tài khoản test trong biến môi trường.');
 await page.goto('/login');
 await page.getByRole('textbox',{name:'Email',exact:true}).fill(`${role}@smartdesk.example`);
 await page.getByPlaceholder('Nhập mật khẩu',{exact:true}).fill(password!);
 await page.getByRole('button',{name:'Đăng nhập',exact:true}).click();
}
test('chưa xác thực không vào được trang quản trị',async({page})=>{
 await page.goto('/admin/users'); await expect(page).toHaveURL(/\/login$/);
});
test('login bắt buộc email và mật khẩu',async({page})=>{
 await page.goto('/login'); await page.getByRole('button',{name:'Đăng nhập',exact:true}).click();
 await expect(page.getByText('Vui lòng nhập email.')).toBeVisible();
 await expect(page.getByText('Vui lòng nhập mật khẩu.')).toBeVisible();
});
for(const [role,path] of users){test(`${role}: đăng nhập và khôi phục phiên`,async({page})=>{
 await login(page,role); await expect(page).toHaveURL(new RegExp(path+'$')); await page.reload();
 await expect(page.locator('header.header')).toBeVisible(); await expect(page).toHaveURL(new RegExp(path+'$'));
});}
test('employee không vào quản trị',async({page})=>{await login(page,'employee');await expect(page).toHaveURL(/\/portal$/);await page.goto('/admin/users');await expect(page.getByText('Không có quyền truy cập',{exact:true})).toBeVisible();});
test('mobile: drawer và kiểm tra tràn ngang',async({page})=>{
 await page.setViewportSize({width:390,height:844});await login(page,'employee');await expect(page).toHaveURL(/\/portal$/);
 await page.getByRole('button',{name:'Mở menu'}).click();await expect(page.getByRole('dialog')).toBeVisible();
 await page.getByRole('dialog').getByRole('link',{name:'Yêu cầu của tôi',exact:true}).click();await expect(page).toHaveURL(/\/portal\/tickets$/);
 await expect.poll(()=>page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1)).toBe(true);
});
