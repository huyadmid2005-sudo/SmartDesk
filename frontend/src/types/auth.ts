export interface UserInfo {id:number;fullName:string;email:string;departmentId:number;departmentName:string;roles:string[];permissions:string[]}
export interface LoginResponse {accessToken:string;tokenType:string;expiresIn:number;user:UserInfo}
