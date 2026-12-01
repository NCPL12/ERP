package com.ncpl.sales.cashflow.service;

import com.ncpl.sales.cashflow.entity.*;
import com.ncpl.sales.cashflow.repository.*;
import org.junit.jupiter.api.Test;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

class FinanceReportDetailsTest {
    InvoiceEntity bill(String party,String number,String value,InvoiceEntity.InvoiceType type,LocalDate due){
        InvoiceEntity b=new InvoiceEntity(party,number,LocalDate.now().minusDays(30),due,new BigDecimal(value),type,"TALLY");b.setRetention(false);return b;
    }
    FinanceCashPlanService service(List<InvoiceEntity> bills,List<FinanceCashPlanEntryEntity> entries,CashPlanPaymentTerms terms){
        InvoiceRepository invoices=mock(InvoiceRepository.class);when(invoices.findBySource("TALLY")).thenReturn(bills);
        FinanceCashPlanEntryRepository manual=mock(FinanceCashPlanEntryRepository.class);when(manual.findByActiveTrueAndPlannedDateBetweenOrderByPlannedDateAsc(any(),any())).thenReturn(entries);
        return new FinanceCashPlanService(invoices,manual,null,null,terms);
    }
    CashPlanPaymentTerms noTerms(){CashPlanPaymentTerms t=mock(CashPlanPaymentTerms.class);when(t.resolve(anyList())).thenReturn(new LiveCashPlanTerms.Result(Collections.emptyList(),"TALLY",null,null,0));when(t.allocation(any(),anyList(),anyList())).thenAnswer(a->{InvoiceEntity b=a.getArgument(0);return new CashPlanPaymentTerms.Allocation(false,false,b.getInvoiceValue(),BigDecimal.ZERO,null);});return t;}
    @SuppressWarnings("unchecked") List<Map<String,Object>> details(Map<String,Object> plan){return (List<Map<String,Object>>)plan.get("detailRows");}
    BigDecimal included(Map<String,Object> plan,String direction){return details(plan).stream().filter(r->Boolean.TRUE.equals(r.get("included"))&&direction.equals(r.get("direction"))).map(r->(BigDecimal)r.get("amount")).reduce(BigDecimal.ZERO,BigDecimal::add);}
    @Test void detailedRowsReconcileAndRetainPartyNamesDatesAndManualValues()throws Exception {
        LocalDate due=YearMonth.now().atEndOfMonth();
        InvoiceEntity customer=bill("Customer A","REC-1","100.15",InvoiceEntity.InvoiceType.INFLOW,due);
        InvoiceEntity vendor=bill("Vendor B","PAY-1","70.12",InvoiceEntity.InvoiceType.OUTFLOW,due);
        InvoiceEntity undated=bill("Awaiting customer","REC-2","20.00",InvoiceEntity.InvoiceType.INFLOW,null);
        InvoiceEntity retained=bill("Retention customer","RET-1","250",InvoiceEntity.InvoiceType.INFLOW,due);retained.setRetention(true);
        FinanceCashPlanEntryEntity manual=new FinanceCashPlanEntryEntity();manual.setEntryType(FinanceCashPlanService.MANUAL_CASH_IN);manual.setPartyName("Adjustment party");manual.setDescription("Finance adjustment");manual.setAmount(new BigDecimal("10.00"));manual.setPlannedDate(due);
        Map<String,Object> plan=service(Arrays.asList(customer,vendor,undated,retained),Collections.singletonList(manual),noTerms()).buildPlan(YearMonth.now(),1,false);
        assertEquals(new BigDecimal("110.15"),included(plan,"INFLOW"));assertEquals(new BigDecimal("70.12"),included(plan,"OUTFLOW"));
        assertEquals(4,details(plan).size());assertTrue(details(plan).stream().anyMatch(r->"Awaiting customer".equals(r.get("party"))&&!Boolean.TRUE.equals(r.get("included"))));
        try(Workbook book=new XSSFWorkbook(new ByteArrayInputStream(new CashPlanExcelExport().export(plan)))){
            assertEquals(4,book.getNumberOfSheets());Sheet cash=book.getSheet("Cash in detail");
            assertEquals("Customer A",cash.getRow(1).getCell(1).getStringCellValue());assertEquals(100.15,cash.getRow(1).getCell(8).getNumericCellValue(),0.00001);
            assertTrue(DateUtil.isCellDateFormatted(cash.getRow(1).getCell(3)));assertEquals(110.15,cash.getRow(3).getCell(8).getNumericCellValue(),0.00001);
            assertEquals("Awaiting customer",book.getSheet("Not in monthly totals").getRow(1).getCell(1).getStringCellValue());
            java.nio.file.Path output=java.nio.file.Paths.get("target/finance-report-samples");java.nio.file.Files.createDirectories(output);try(OutputStream out=java.nio.file.Files.newOutputStream(output.resolve("Detailed-Cash-Plan.xlsx"))){book.write(out);}
        }
    }
    @Test void deferredAmountsAreSeparatedWithoutDuplicatingOriginalInvoiceValue(){
        InvoiceEntity invoice=bill("Customer","INV-85","1180.00",InvoiceEntity.InvoiceType.INFLOW,YearMonth.now().atEndOfMonth());
        CashPlanPaymentTerms terms=noTerms();doReturn(new CashPlanPaymentTerms.Allocation(true,false,new BigDecimal("1030.00"),new BigDecimal("150.00"),null)).when(terms).allocation(any(),anyList(),anyList());
        Map<String,Object> plan=service(Collections.singletonList(invoice),Collections.emptyList(),terms).buildPlan(YearMonth.now(),3,false);
        assertEquals(new BigDecimal("1030.00"),included(plan,"INFLOW"));assertEquals(new BigDecimal("150.00"),details(plan).stream().filter(r->!Boolean.TRUE.equals(r.get("included"))).map(r->(BigDecimal)r.get("amount")).reduce(BigDecimal.ZERO,BigDecimal::add));
        assertEquals(new BigDecimal("1180.00"),invoice.getInvoiceValue());
    }
    @Test void vendorsHaveTheirOwnAgingDetailsAndExcelReport()throws Exception{
        AgingAnalysisService aging=new AgingAnalysisService();LocalDate due=LocalDate.now().minusDays(40);
        com.ncpl.sales.cashflow.model.Invoice rec=new com.ncpl.sales.cashflow.model.Invoice("Customer","R",due.minusDays(1),due,100,com.ncpl.sales.cashflow.model.Invoice.InvoiceType.INFLOW);
        com.ncpl.sales.cashflow.model.Invoice pay=new com.ncpl.sales.cashflow.model.Invoice("Vendor","P",due.minusDays(1),due,200,com.ncpl.sales.cashflow.model.Invoice.InvoiceType.OUTFLOW);
        AgingAnalysisService.AgingAnalysisDTO result=aging.analyzeAging(Arrays.asList(rec,pay));assertEquals("Customer",result.getDetails().get(0).getName());assertEquals("Vendor",result.getPayableDetails().get(0).getName());
        try(Workbook book=new XSSFWorkbook(new ByteArrayInputStream(aging.generateDetailedReport(result,true)))){
            Sheet sheet=book.getSheet("Aging Payable Report");assertNotNull(sheet);assertEquals("Name of Vendor",sheet.getRow(2).getCell(0).getStringCellValue());assertEquals("Vendor",sheet.getRow(3).getCell(0).getStringCellValue());assertEquals(200,sheet.getRow(3).getCell(4).getNumericCellValue(),0.00001);
        }
    }
}
