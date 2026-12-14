import csv,json,unicodedata
from pathlib import Path
import joblib
from sklearn.pipeline import Pipeline
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.naive_bayes import MultinomialNB
from sklearn.metrics import accuracy_score,classification_report,confusion_matrix
ROOT=Path(__file__).resolve().parents[1]
# Ten distinct scenario families per class; split by family, not random rows.
SCENARIOS=[
(1,1,'Máy tính bị lỗi','máy tính không khởi động|laptop màn hình đen|PC tự tắt nguồn|máy tính treo cứng|laptop nóng bất thường|máy tính báo lỗi ổ cứng|máy tính không nhận bàn phím|máy tính màn hình xanh|máy tính chạy rất chậm|laptop không lên nguồn'),
(1,1,'Máy in bị lỗi','máy in kẹt giấy|máy in không ra mực|máy in báo offline|bản in bị sọc|máy in kéo nhiều tờ|máy in không nhận lệnh|máy in báo hết toner|máy in in trắng|máy in nhòe chữ|máy in không kết nối'),
(1,2,'Cài đặt phần mềm','cài đặt Excel|cài phần mềm kế toán|cài trình duyệt Chrome|cài ứng dụng họp trực tuyến|cài bộ Office|cài chương trình diệt virus|cài công cụ lập trình|cài đặt ứng dụng quản lý|cài phần mềm đọc PDF|cài thêm phần mềm thiết kế'),
(1,2,'Lỗi phần mềm','phần mềm kế toán bị treo|ứng dụng báo lỗi khi lưu|Excel đóng đột ngột|phần mềm không xuất báo cáo|ứng dụng lỗi cập nhật|chương trình báo exception|phần mềm không mở được|ứng dụng sai dữ liệu hiển thị|phần mềm bị crash|chương trình lỗi khi thao tác'),
(1,3,'Không kết nối Internet','không kết nối Internet|wifi mất mạng|không truy cập website|mạng LAN mất kết nối|Internet chập chờn|wifi không có Internet|mạng nội bộ không truy cập|kết nối mạng bị ngắt|không vào được mạng|đường truyền Internet lỗi'),
(1,4,'Cấp mới tài khoản','cấp tài khoản nhân viên mới|tạo tài khoản email công ty|đăng ký tài khoản nội bộ|cấp user cho nhân sự mới|tạo tài khoản phần mềm|mở tài khoản hệ thống|cấp quyền tài khoản mới|tạo email doanh nghiệp|khởi tạo tài khoản đăng nhập|đề nghị cấp mới user'),
(1,4,'Đặt lại mật khẩu','quên mật khẩu|đặt lại password|không nhớ mật khẩu đăng nhập|reset mật khẩu email|khôi phục mật khẩu|mật khẩu hết hạn|yêu cầu đổi mật khẩu đã quên|không nhớ password|xin cấp lại mật khẩu|reset password tài khoản'),
(2,5,'Thắc mắc bảng lương','bảng lương sai số ngày công|lương tháng này thiếu|hỏi khoản phụ cấp lương|không nhận phiếu lương|lương làm thêm chưa tính|hỏi khấu trừ lương|sai mức lương thực nhận|thắc mắc tiền lương|kiểm tra bảng lương|lương chuyển khoản không đúng'),
(2,6,'Tra cứu thông tin bảo hiểm','tra cứu bảo hiểm xã hội|kiểm tra mã BHXH|hỏi thời gian đóng bảo hiểm|thẻ bảo hiểm y tế|bảo hiểm thất nghiệp|kiểm tra mức đóng BHYT|hỏi quyền lợi bảo hiểm|tra cứu sổ BHXH|thông tin tham gia bảo hiểm|kiểm tra quá trình đóng BHXH'),
(2,7,'Hỏi đáp chính sách nghỉ phép','hỏi số ngày nghỉ phép|chính sách nghỉ năm|điều kiện nghỉ không lương|hỏi phép tồn cuối năm|quy định nghỉ việc riêng|thủ tục xin nghỉ phép|hỏi chế độ nghỉ lễ|tra cứu ngày phép còn lại|quy định nghỉ phép năm|hỏi cách tính phép'),
(3,8,'Hỗ trợ thanh toán chi phí','thanh toán hóa đơn mua hàng|đề nghị chi trả nhà cung cấp|hỏi thủ tục thanh toán|thanh toán tiền dịch vụ|kiểm tra chứng từ chi phí|đề nghị thanh toán hóa đơn|hỏi hồ sơ chi trả|thanh toán chi phí văn phòng|kiểm tra tiến độ thanh toán|yêu cầu chi trả chi phí'),
(3,9,'Hỗ trợ quyết toán','quyết toán công tác phí|hoàn ứng chuyến công tác|quyết toán tiền tạm ứng|hỏi hồ sơ quyết toán|đối chiếu chi phí công tác|nộp chứng từ hoàn ứng|quyết toán chi phí đi lại|hỏi hạn quyết toán|hoàn tất quyết toán chuyến đi|quyết toán khoản ứng trước'),
(4,10,'Cấp văn phòng phẩm','cấp giấy in A4|xin bút bi|cấp thêm sổ tay|đề nghị cấp kẹp giấy|xin bìa hồ sơ|cấp văn phòng phẩm|bổ sung phong bì|xin ghim giấy|cấp giấy ghi chú|bổ sung dụng cụ văn phòng'),
(4,11,'Sửa chữa thiết bị','điều hòa không lạnh|đèn phòng bị hỏng|ghế văn phòng gãy|cửa phòng bị kẹt|quạt trần không chạy|vòi nước bị rò|bàn làm việc hỏng|ổ điện bị lỏng|sửa điều hòa văn phòng|khóa cửa bị hỏng'),
(4,12,'Hỗ trợ đặt phòng họp','đặt phòng họp sáng mai|đăng ký phòng họp tầng hai|xin phòng họp cho nhóm|đặt lịch sử dụng phòng họp|kiểm tra phòng họp trống|đổi lịch đặt phòng họp|đăng ký phòng hội nghị|đặt phòng họp khách hàng|hỏi lịch phòng họp|đặt chỗ họp nội bộ')]
CONTEXT=['Nhờ hỗ trợ tại phòng kinh doanh.','Vấn đề phát sinh hôm nay.','Xin hướng dẫn giúp tôi.','Cần hỗ trợ trong giờ làm việc.','Nhờ bộ phận phụ trách kiểm tra.','Tôi gửi yêu cầu qua hệ thống.','Mong nhận được hướng dẫn.','Vui lòng hỗ trợ khi có thể.','Nhân viên cần được hỗ trợ.','Xin kiểm tra và phản hồi.']
def text(t,d): return unicodedata.normalize('NFC',t+' '+d).casefold()
def main():
 rows=[]; labels={}
 for id,(dep,cat,name,scenarios) in enumerate(SCENARIOS,1):
  labels[str(id)]={'departmentId':dep,'categoryId':cat,'requestTypeId':id,'name':name}
  for g,s in enumerate(scenarios.split('|')):
   for j,c in enumerate(CONTEXT): rows.append(dict(title=s,description=c,requestTypeId=id,group=f'{id}-{g}',split='train' if g<7 else 'validation' if g==7 else 'test'))
 with (ROOT/'data/tickets.csv').open('w',encoding='utf-8',newline='') as f:
  w=csv.DictWriter(f,fieldnames=rows[0]);w.writeheader();w.writerows(rows)
 def subset(split):
  r=[r for r in rows if r['split']==split];return [text(x['title'],x['description']) for x in r],[x['requestTypeId'] for x in r]
 X,y=subset('train'); V,vy=subset('validation'); T,ty=subset('test')
 models={}; metrics={}
 for name,est in [('logistic',LogisticRegression(max_iter=1000,C=5,random_state=42)),('naive_bayes',MultinomialNB(alpha=.3))]:
  p=Pipeline([('tfidf',TfidfVectorizer(analyzer='char',ngram_range=(2,5),sublinear_tf=True)),('classifier',est)])
  p.fit(X,y);models[name]=p; metrics[name]={'validation':classification_report(vy,p.predict(V),output_dict=True,zero_division=0)}
 chosen=max(models,key=lambda n:metrics[n]['validation']['macro avg']['f1-score']); p=models[chosen]
 for n,m in models.items(): metrics[n]['test']=classification_report(ty,m.predict(T),output_dict=True,zero_division=0)
 # Conservative heuristic, not calibrated probability.
 threshold=.55
 joblib.dump({'pipeline':p,'labels':labels,'threshold':threshold,'version':'classification-v1','algorithm':chosen},ROOT/'models/classification.joblib',compress=3)
 pred=p.predict(T); scores=p.predict_proba(T).max(axis=1); mask=scores>=threshold
 result={'selected':chosen,'counts':{s:len(subset(s)[1]) for s in ('train','validation','test')},'metrics':metrics,'confusion_matrix':confusion_matrix(ty,pred,labels=list(range(1,16))).tolist(),'threshold':threshold,'coverage':float(mask.mean()),'accepted_accuracy':float((pred[mask]==__import__('numpy').array(ty)[mask]).mean()) if mask.any() else None}
 (ROOT/'models/metrics.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8');print(chosen,[(n,m['test']['accuracy'],m['test']['macro avg']['f1-score']) for n,m in metrics.items()],result['coverage'],result['accepted_accuracy'])
if __name__=='__main__': main()
