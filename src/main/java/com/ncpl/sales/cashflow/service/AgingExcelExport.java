package com.ncpl.sales.cashflow.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.math.BigDecimal;
import java.util.List;

/** One snapshot, normal aging and separately identifiable retention, with a tile reconciliation. */
final class AgingExcelExport {
    private CellStyle bodyStyle;
    byte[] export(AgingAnalysisService.AgingAnalysisDTO data,boolean vendors)throws IOException {
        if(data==null)return new byte[0];
        try(Workbook book=new XSSFWorkbook();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            bodyStyle=book.createCellStyle();bodyStyle.setWrapText(true);bodyStyle.setVerticalAlignment(CellStyle.VERTICAL_TOP);
            CellStyle heading=book.createCellStyle();heading.cloneStyleFrom(bodyStyle);Font bold=book.createFont();bold.setBold(true);heading.setFont(bold);heading.setFillForegroundColor(IndexedColors.LIGHT_CORNFLOWER_BLUE.getIndex());heading.setFillPattern(CellStyle.SOLID_FOREGROUND);
            CellStyle money=book.createCellStyle();money.setDataFormat(book.createDataFormat().getFormat("#,##0.00"));
            CellStyle date=book.createCellStyle();date.setDataFormat(book.createDataFormat().getFormat("dd-mmm-yyyy"));
            AgingAnalysisService.AgingReconciliation r=vendors?data.getPayableReconciliation():data.getReceivableReconciliation();
            Sheet summary=book.createSheet("Tile Reconciliation");
            text(summary,0,0,(vendors?"Payables":"Receivables")+" aging and main tile",heading);
            text(summary,1,0,"As of "+data.getAsOfDate()+". All amounts are INR. Retention is shown separately.",null);
            text(summary,3,0,"Component",heading);text(summary,3,1,"Amount (INR)",heading);
            String[] labels={"0-30 Days (including not-yet-due bills)","31+ Days","Undated normal balances","Normal outstanding subtotal","Retention (separate)","Selected view total","Outside selected due-date filters","Reconciled main tile total","Main tile from the same snapshot","Difference (should be zero)"};
            for(int i=0;i<labels.length;i++)text(summary,i+4,0,labels[i],i==7?heading:null);
            amount(summary,4,1,r.getDays030(),money);amount(summary,5,1,r.getOlderThan30(),money);amount(summary,6,1,r.getUndated(),money);
            formula(summary,7,"SUM(B5:B7)",money);amount(summary,8,1,r.getRetention(),money);formula(summary,9,"SUM(B8:B9)",money);
            amount(summary,10,1,r.getExcludedByFilter(),money);formula(summary,11,"SUM(B10:B11)",money);amount(summary,12,1,r.getMainTileTotal(),money);formula(summary,13,"ROUND(B12-B13,2)",money);
            text(summary,15,0,"Clear due-date filters for the selected view total to equal the main tile. Undated balances are never assigned an invented date.",null);
            summary.setColumnWidth(0,18000);summary.setColumnWidth(1,6500);summary.createFreezePane(0,4);summary.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(1,1,0,1));summary.getRow(1).setHeightInPoints(32);summary.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(15,15,0,1));summary.getRow(15).setHeightInPoints(42);
            List<AgingAnalysisService.AgingDetail> normal=vendors?data.getPayableDetails():data.getDetails();
            Sheet sheet=book.createSheet(vendors?"Aging Payable Report":"Aging Receivable Report");
            text(sheet,0,0,(vendors?"Vendor payables":"Customer receivables")+" aging - excluding retention",heading);
            java.util.List<String> names=new java.util.ArrayList<>(java.util.Arrays.asList(vendors?"Name of Vendor":"Name of Customer","GST Number","Invoice No","Invoice Date","Outstanding Amount","Due Date","Days Overdue"));
            names.addAll(AgingAnalysisService.agingRangeLabels());names.add("Undated");names.add("GST Status");names.add("Total");
            String[] headers=names.toArray(new String[0]);int totalColumn=headers.length-1,undatedColumn=headers.length-3;
            for(int i=0;i<headers.length;i++)text(sheet,2,i,headers[i],heading);
            text(sheet,1,0,"0-30 includes not-yet-due bills. GST is from the current Tally party ledger; see GST Status for missing or cached values.",null);
            sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(1,1,0,headers.length-1));sheet.getRow(1).setHeightInPoints(30);
            int row=3;
            for(AgingAnalysisService.AgingDetail d:normal){
                text(sheet,row,0,d.getName(),null);text(sheet,row,1,d.getGstNumber(),null);text(sheet,row,headers.length-2,d.getGstStatus(),null);text(sheet,row,2,d.getInvoice(),null);setDate(sheet,row,3,d.getInvoiceDate(),date);amount(sheet,row,4,d.getAmount(),money);setDate(sheet,row,5,d.getDueDate(),date);
                if(d.getDueDate()!=null)sheet.getRow(row).createCell(6).setCellValue(Math.max(0,d.getDaysOverdue()));
                int bucket=d.getDueDate()==null?undatedColumn:7+AgingAnalysisService.agingRangeIndex(Math.max(0,d.getDaysOverdue()));
                amount(sheet,row,bucket,d.getAmount(),money);amount(sheet,row,totalColumn,d.getAmount(),money);row++;
            }
            text(sheet,row,0,"Normal outstanding subtotal (retention excluded)",heading);
            for(int col=7;col<=totalColumn;col++){if(col==headers.length-2)continue;Cell c=getRow(sheet,row).createCell(col);c.setCellStyle(money);if(row==3)c.setCellValue(0);else c.setCellFormula("SUM("+org.apache.poi.ss.util.CellReference.convertNumToColString(col)+"4:"+org.apache.poi.ss.util.CellReference.convertNumToColString(col)+row+")");}
            sheet.createFreezePane(3,3);sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(2,Math.max(2,row-1),0,totalColumn));fit(sheet,headers.length);sheet.getRow(2).setHeightInPoints(32);for(Row line:sheet)if(line.getRowNum()>=3)line.setHeightInPoints(36);
            Sheet retained=book.createSheet("Retention Details");
            String[] retHeaders={"Party","Bill reference","Invoice date","Due date","Retention amount","Classification"};
            for(int i=0;i<retHeaders.length;i++)text(retained,0,i,retHeaders[i],heading);
            int ri=1;
            for(AgingAnalysisService.AgingDetail d:vendors?data.getPayableRetentionDetails():data.getReceivableRetentionDetails()){
                text(retained,ri,0,d.getName(),null);text(retained,ri,1,d.getInvoice(),null);setDate(retained,ri,2,d.getInvoiceDate(),date);setDate(retained,ri,3,d.getDueDate(),date);amount(retained,ri,4,d.getAmount(),money);text(retained,ri,5,d.getDueDate()==null?"Retention - no collection/payment due date":"Retention",null);ri++;
            }
            text(retained,ri,0,"Retention subtotal",heading);Cell total=getRow(retained,ri).createCell(4);total.setCellStyle(money);if(ri==1)total.setCellValue(0);else total.setCellFormula("SUM(E2:E"+ri+")");retained.createFreezePane(0,1);fit(retained,6);
            book.getCreationHelper().createFormulaEvaluator().evaluateAll();book.write(out);return out.toByteArray();
        }
    }
    private Row getRow(Sheet s,int r){return s.getRow(r)==null?s.createRow(r):s.getRow(r);}
    private void text(Sheet s,int r,int c,String value,CellStyle style){Cell cell=getRow(s,r).createCell(c);cell.setCellValue(value==null?"":value);cell.setCellStyle(style==null?bodyStyle:style);}
    private void amount(Sheet s,int r,int c,BigDecimal value,CellStyle style){Cell cell=getRow(s,r).createCell(c);cell.setCellValue(value.doubleValue());cell.setCellStyle(style);}
    private void formula(Sheet s,int r,String formula,CellStyle style){Cell cell=getRow(s,r).createCell(1);cell.setCellFormula(formula);cell.setCellStyle(style);}
    private void setDate(Sheet s,int r,int c,java.time.LocalDate value,CellStyle style){if(value!=null){Cell cell=getRow(s,r).createCell(c);cell.setCellValue(java.sql.Date.valueOf(value));cell.setCellStyle(style);}}
    private void fit(Sheet s,int cols){for(int c=0;c<cols;c++){s.autoSizeColumn(c);s.setColumnWidth(c,Math.max(4000,Math.min(14000,s.getColumnWidth(c))));}}
}
