package com.ncpl.sales.cashflow.service;
import com.ncpl.sales.cashflow.model.Invoice;
import org.junit.jupiter.api.Test;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AgingReconciliationTest {
    Invoice bill(String ref,double value,LocalDate due,boolean retention,Invoice.InvoiceType type){Invoice i=new Invoice(retention?"Retention party":"Normal party",ref,LocalDate.now().minusDays(40),due,value,type);i.setRetention(retention);return i;}
    List<Invoice> source(){List<Invoice> all=new ArrayList<>();for(Invoice.InvoiceType type:Invoice.InvoiceType.values()){
        all.add(bill("Future",100.11,LocalDate.now().plusDays(4),false,type));all.add(bill("Today",200.22,LocalDate.now(),false,type));all.add(bill("Overdue",300.33,LocalDate.now().minusDays(1),false,type));all.add(bill("Undated",40.44,null,false,type));all.add(bill("Retention bill",50.55,LocalDate.now().plusDays(2),true,type));all.add(bill("Unallocated retention",60.66,null,true,type));
    }return all;}
    void amount(String expected,BigDecimal actual){assertEquals(0,new BigDecimal(expected).compareTo(actual));}
    @Test void bothDirectionsReconcileIncludingCurrentUndatedAndSeparateRetention(){
        AgingAnalysisService.AgingAnalysisDTO data=new AgingAnalysisService().analyzeAging(source());
        for(AgingAnalysisService.AgingReconciliation r:Arrays.asList(data.getReceivableReconciliation(),data.getPayableReconciliation())){
            amount("300.33",r.getCurrent());amount("300.33",r.getOverdue());amount("40.44",r.getUndated());amount("111.21",r.getRetention());amount("752.31",r.getMainTileTotal());amount("752.31",r.getSelectedTotal());amount("0",r.getExcludedByFilter());
        }
        assertEquals(4,data.getDetails().size());assertEquals(4,data.getPayableDetails().size());assertEquals(2,data.getReceivableRetentionDetails().size());assertEquals(2,data.getPayableRetentionDetails().size());
        assertTrue(data.getDetails().stream().anyMatch(d->"Undated".equals(d.getBucket())&&d.getDueDate()==null));
        assertTrue(data.getReceivableRetentionDetails().stream().allMatch(d->"Retention".equals(d.getBucket())));
    }
    @Test void todayMatchesOutstandingCurrentAndExtendedBucketsContainOnlyPastDue(){
        AgingAnalysisService.AgingAnalysisDTO data=new AgingAnalysisService().analyzeAging(source());
        amount("0",data.getReceivables().getCurrent());assertEquals(0,data.getReceivables().getCurrentCount());amount("600.66",data.getReceivables().getDays030());
        assertEquals("0-30 Days",data.getDetails().stream().filter(d->"Today".equals(d.getInvoice())).findFirst().get().getBucket());
        amount("600.66",data.getReceivableRanges().stream().map(AgingAnalysisService.AgingBucketRange::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add));
    }
    @Test void filtersExposeExcludedAmountsInsteadOfClaimingFilteredTotalsMatchTheTile(){
        List<Invoice> all=source(),filtered=new ArrayList<>();for(Invoice i:all)if(i.getDueDate()!=null&&i.getDueDate().equals(LocalDate.now().minusDays(1)))filtered.add(i);
        AgingAnalysisService.AgingAnalysisDTO data=new AgingAnalysisService().analyzeAging(filtered,all);
        amount("300.33",data.getReceivableReconciliation().getSelectedTotal());amount("451.98",data.getReceivableReconciliation().getExcludedByFilter());amount("752.31",data.getReceivableReconciliation().getMainTileTotal());
    }
    @Test void excelBothDirectionsShowsExactReconciliationAndKeepsRetentionInItsOwnSheet()throws Exception{
        AgingAnalysisService service=new AgingAnalysisService();AgingAnalysisService.AgingAnalysisDTO data=service.analyzeAging(source());
        for(boolean vendors:new boolean[]{false,true})try(Workbook book=new XSSFWorkbook(new ByteArrayInputStream(service.generateDetailedReport(data,vendors)))){
            assertEquals("Tile Reconciliation",book.getSheetAt(0).getSheetName());Sheet r=book.getSheetAt(0);FormulaEvaluator eval=book.getCreationHelper().createFormulaEvaluator();
            assertEquals(752.31,eval.evaluate(r.getRow(11).getCell(1)).getNumberValue(),0.000001);assertEquals(0,eval.evaluate(r.getRow(13).getCell(1)).getNumberValue(),0.000001);
            Sheet normal=book.getSheet(vendors?"Aging Payable Report":"Aging Receivable Report");assertEquals(7,normal.getLastRowNum());
            assertEquals(641.10,eval.evaluate(normal.getRow(7).getCell(19)).getNumberValue(),0.000001);
            Sheet retained=book.getSheet("Retention Details");assertEquals(111.21,eval.evaluate(retained.getRow(3).getCell(4)).getNumberValue(),0.000001);
            assertTrue(java.util.stream.IntStream.range(3,7).anyMatch(row->normal.getRow(row).getCell(5)==null&&normal.getRow(row).getCell(17)!=null));
            java.nio.file.Path folder=java.nio.file.Paths.get("target/aging-reconciliation-samples");java.nio.file.Files.createDirectories(folder);try(OutputStream out=java.nio.file.Files.newOutputStream(folder.resolve(vendors?"Vendor-Aging.xlsx":"Customer-Aging.xlsx"))){book.write(out);}
        }
    }
    @Test void emptyPopulationExportsAValidZeroTotalAndNoInventedRows()throws Exception{
        AgingAnalysisService service=new AgingAnalysisService();AgingAnalysisService.AgingAnalysisDTO data=service.analyzeAging(Collections.emptyList());amount("0",data.getReceivableReconciliation().getMainTileTotal());
        try(Workbook book=new XSSFWorkbook(new ByteArrayInputStream(service.generateDetailedReport(data)))){assertEquals(0,book.getCreationHelper().createFormulaEvaluator().evaluate(book.getSheetAt(0).getRow(11).getCell(1)).getNumberValue());assertEquals(3,book.getSheet("Aging Receivable Report").getLastRowNum());}
    }
    @Test void analysisNeverChangesValuesOrInventsDates(){List<Invoice> all=source();double before=all.stream().mapToDouble(Invoice::getInvoiceValue).sum();long undated=all.stream().filter(i->i.getDueDate()==null).count();new AgingAnalysisService().analyzeAging(all);assertEquals(before,all.stream().mapToDouble(Invoice::getInvoiceValue).sum());assertEquals(undated,all.stream().filter(i->i.getDueDate()==null).count());}
}
