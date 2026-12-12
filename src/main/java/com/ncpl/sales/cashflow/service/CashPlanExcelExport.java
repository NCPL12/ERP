package com.ncpl.sales.cashflow.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;

/** Exports the same calculated snapshot as the cash-plan screen, including its contributing rows. */
public class CashPlanExcelExport {
    public byte[] export(Map<String,Object> plan) throws IOException {
        try(Workbook book=new XSSFWorkbook(); ByteArrayOutputStream bytes=new ByteArrayOutputStream()) {
            CellStyle header=book.createCellStyle(); Font font=book.createFont();font.setBold(true);font.setColor(IndexedColors.WHITE.getIndex());
            header.setFont(font);header.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());header.setFillPattern(CellStyle.SOLID_FOREGROUND);header.setWrapText(true);
            CellStyle number=book.createCellStyle();number.setDataFormat(book.createDataFormat().getFormat("#,##0.00;[Red](#,##0.00)"));
            CellStyle date=book.createCellStyle();date.setDataFormat(book.createDataFormat().getFormat("dd-mmm-yyyy"));
            Sheet summary=book.createSheet("Monthly summary");
            summary.createRow(0).createCell(0).setCellValue(Boolean.TRUE.equals(plan.get("retentionOnly"))?"Retention cash plan":"Cash plan excluding retention");
            summary.createRow(1).createCell(0).setCellValue(plan.get("from")+" to "+plan.get("to"));
            List<Map<String,Object>> periods=rows(plan.get("periods"));
            Row headings=summary.createRow(3);headings.createCell(0).setCellValue("Particulars");
            for(int i=0;i<periods.size();i++)headings.createCell(i+1).setCellValue(text(periods.get(i).get("label")));
            headings.createCell(periods.size()+1).setCellValue("Total");style(headings,header);
            String[][] fields={{"Cash in - Tally","tallyCashIn"},{"Testing / commissioning collections due","commissioningCashIn"},{"Manual cash in","manualCashIn"},{"Total cash in","totalCashIn"},{"Cash out - Tally","tallyCashOut"},{"Manual cash out","manualCashOut"},{"Total cash out","totalCashOut"},{"Net flow","netFlow"}};
            for(int r=0;r<fields.length;r++){
                Row row=summary.createRow(r+4);row.createCell(0).setCellValue(fields[r][0]);BigDecimal total=BigDecimal.ZERO;
                for(int c=0;c<periods.size();c++){BigDecimal value=amount(periods.get(c).get(fields[r][1]));total=total.add(value);numeric(row,c+1,value,number);}
                numeric(row,periods.size()+1,total,number);
            }
            int note=14;
            for(String[] item:new String[][]{{"Deferred collections awaiting date","commissioningAwaitingDate"},{"Payment terms needing review","paymentTermsReviewBalance"},{"Retention receivables (separate balance)","retentionReceivablesBalance"},{"Retention payables (separate balance)","retentionPayablesBalance"}}){
                Row row=summary.createRow(note++);row.createCell(0).setCellValue(item[0]);numeric(row,1,amount(plan.get(item[1])),number);
            }
            summary.createRow(note++).createCell(0).setCellValue("Payment terms source: "+text(plan.get("paymentTermsSource")));
            CellStyle wrapped=book.createCellStyle();wrapped.setWrapText(true);wrapped.setVerticalAlignment(CellStyle.VERTICAL_TOP);
            if(plan.get("paymentTermsWarning")!=null){Row warning=summary.createRow(note++);Cell c=warning.createCell(0);c.setCellValue(text(plan.get("paymentTermsWarning")));c.setCellStyle(wrapped);warning.setHeightInPoints(90);}
            Row explanation=summary.createRow(note);Cell explanationCell=explanation.createCell(0);explanationCell.setCellValue("Cash in / cash out detail reconciles to monthly totals. Items excluded from totals are listed separately. Original outstanding is a reference value, not an additional collection.");explanationCell.setCellStyle(wrapped);explanation.setHeightInPoints(60);
            summary.setColumnWidth(0,12500);for(int c=1;c<=periods.size()+1;c++)summary.setColumnWidth(c,5200);
            List<Map<String,Object>> details=rows(plan.get("detailRows"));
            detailSheet(book,"Cash in detail",details,"INFLOW",true,header,number,date);
            detailSheet(book,"Cash out detail",details,"OUTFLOW",true,header,number,date);
            detailSheet(book,"Not in monthly totals",details,null,false,header,number,date);
            for(int i=0;i<book.getNumberOfSheets();i++){Sheet s=book.getSheetAt(i);s.setDisplayGridlines(false);s.setFitToPage(true);s.getPrintSetup().setLandscape(true);s.getPrintSetup().setFitWidth((short)1);s.getPrintSetup().setFitHeight((short)0);}
            book.write(bytes);return bytes.toByteArray();
        }
    }
    private void detailSheet(Workbook book,String name,List<Map<String,Object>> details,String direction,boolean included,CellStyle header,CellStyle number,CellStyle date){
        Sheet sheet=book.createSheet(name);
        String[] titles={"Month","Customer / vendor","Bill number","Bill date","Due date","Expected cash date","Cash date used","Component","Amount in this component","Original bill outstanding (reference)","Source","Remarks"};
        Row headings=sheet.createRow(0);for(int i=0;i<titles.length;i++)headings.createCell(i).setCellValue(titles[i]);style(headings,header);headings.setHeightInPoints(48);
        CellStyle wrapped=book.createCellStyle();wrapped.setWrapText(true);wrapped.setVerticalAlignment(CellStyle.VERTICAL_TOP);
        int index=1;BigDecimal total=BigDecimal.ZERO;
        for(Map<String,Object> item:details){
            if(Boolean.TRUE.equals(item.get("included"))!=included || direction!=null&&!direction.equals(item.get("direction")))continue;
            Row row=sheet.createRow(index++);row.setHeightInPoints(45);String[] keys={"month","party","billNumber","invoiceDate","dueDate","expectedCashDate","cashDate","component","amount","originalOutstanding","source","remarks"};
            for(int c=0;c<keys.length;c++){
                Object value=item.get(keys[c]);Cell cell=row.createCell(c);
                if(c==8||c==9){if(value!=null){cell.setCellValue(amount(value).doubleValue());cell.setCellStyle(number);}}
                else if(c>=3&&c<=6){if(value!=null){cell.setCellValue(java.sql.Date.valueOf(value instanceof LocalDate?(LocalDate)value:LocalDate.parse(value.toString())));cell.setCellStyle(date);}}
                else {cell.setCellValue(text(value));if(c==1||c==7||c==11)cell.setCellStyle(wrapped);}
            }
            total=total.add(amount(item.get("amount")));
        }
        Row footer=sheet.createRow(index);footer.createCell(0).setCellValue(included?"Total included":"Total excluded components");numeric(footer,8,total,number);
        for(int c=0;c<titles.length;c++)sheet.setColumnWidth(c,c==1||c==7||c==11?10000:c>=3&&c<=6?4200:6500);
        sheet.createFreezePane(0,1);if(index>1)sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0,index-1,0,titles.length-1));
    }
    @SuppressWarnings("unchecked") private List<Map<String,Object>> rows(Object value){return value==null?Collections.emptyList():(List<Map<String,Object>>)value;}
    private void numeric(Row row,int column,BigDecimal value,CellStyle style){Cell cell=row.createCell(column);cell.setCellValue(value.doubleValue());cell.setCellStyle(style);}
    private BigDecimal amount(Object value){return value==null?BigDecimal.ZERO:new BigDecimal(value.toString());}
    private String text(Object value){return value==null?"":value.toString();}
    private void style(Row row,CellStyle style){for(Cell c:row)c.setCellStyle(style);}
}
