"""Tạo tệp thật bằng đúng thư viện Pi hay dùng, cho test xem tệp."""
import sys,datetime,zipfile,pathlib
import openpyxl,xlsxwriter,docx,pptx
from PIL import Image
o=pathlib.Path(sys.argv[1])
b=openpyxl.Workbook();s=b.active;s.title='Doanh thu'
s.append(['Tháng','Số tiền','Tỉ lệ','Ngày','Ghi chú'])
for i,(a,c) in enumerate([(3500000,.125),(4600000.5,.5)],2):
 s.append([f'Tháng {i-1}',a,c,datetime.datetime(2026,12,30+i-2,8,30),'<b>x</b> & "y"'])
 s.cell(i,2).number_format='#,##0" đ"';s.cell(i,3).number_format='0.0%'
s['B4']='=SUM(B2:B3)';s['A6']=2026;s['B6']=1/3;s['C6']=True
b.create_sheet('Trống');n=b.create_sheet('Dài')
for i in range(600):n.append([i])
b.save(o/'openpyxl.xlsx')
b=xlsxwriter.Workbook(o/'writer.xlsx');s=b.add_worksheet('A');s.write_row(0,0,['a',2,'']);s.write_formula(1,0,'=B1*2');s.write_rich_string(2,0,'đậm ',b.add_format({'bold':1}),'nhạt');b.close()
d=docx.Document();d.add_heading('Hợp đồng',0);d.add_heading('Điều 1',1);d.add_paragraph('Xin chào anh');p=d.add_paragraph('Dòng 1');p.add_run().add_break();p.add_run('dòng 2\tcó tab')
d.add_paragraph('mục một',style='List Bullet');d.add_paragraph('mục hai',style='List Number');t=d.add_table(2,2)
for i,x in enumerate(['A','B','1','2']):t.cell(i//2,i%2).text=x
d.save(o/'a.docx')
p=pptx.Presentation();s=p.slides.add_slide(p.slide_layouts[1]);s.shapes.title.text='Mở đầu';s.placeholders[1].text='ý một\ný hai';s=p.slides.add_slide(p.slide_layouts[5]);s.shapes.title.text='Kết';p.save(o/'a.pptx')
Image.new('RGB',(3000,1500),(200,30,30)).save(o/'to.png');Image.new('RGBA',(10,20),(0,0,255,0)).save(o/'nho.webp')
with zipfile.ZipFile(o/'a.zip','w') as z:z.writestr('thư mục/a.txt','abc');z.writestr('b.txt','')
with zipfile.ZipFile(o/'bom.xlsx','w',zipfile.ZIP_DEFLATED) as z:z.writestr('xl/workbook.xml','<workbook/>');z.writestr('xl/sharedStrings.xml',b'<sst>'+b' '*90_000_000+b'</sst>')
(o/'hong.docx').write_bytes(b'PK khong phai zip');(o/'gia.xlsx').write_text('không phải excel')
(o/'xxe.svg').write_text('<svg xmlns="http://www.w3.org/2000/svg"/>')
