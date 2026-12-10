package com.ncpl.sales.cashflow.service;
import com.ncpl.sales.cashflow.model.Invoice;
import org.junit.jupiter.api.Test;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import static org.junit.jupiter.api.Assertions.*;
class PayableProjectLookupTest {
    Invoice bill(){return new Invoice("Vendor","REF-1",LocalDate.of(2026,11,1),LocalDate.of(2026,12,1),500,Invoice.InvoiceType.OUTFLOW);}
    String voucher(String id,String vendor,String centres){return "<VOUCHER><MASTERID>"+id+"</MASTERID><DATE>20261101</DATE><VOUCHERTYPENAME>Purchase</VOUCHERTYPENAME><VOUCHERNUMBER>PV-"+id+"</VOUCHERNUMBER><REFERENCE>REF-1</REFERENCE><PARTYLEDGERNAME>"+vendor+"</PARTYLEDGERNAME>"+centres+"</VOUCHER>";}
    void apply(String vouchers,Invoice bill)throws Exception{new TallyLiveService().applyPayableProjects(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(("<ENVELOPE>"+vouchers+"</ENVELOPE>").getBytes(StandardCharsets.UTF_8))),Collections.singletonList(bill));}
    @Test void projectNamesComeFromMatchedPartyAndReferenceAndAmountsAppearOnce()throws Exception{
        Invoice bill=bill();String centres="<COSTCENTREALLOCATIONS.LIST><NAME>Project Alpha</NAME></COSTCENTREALLOCATIONS.LIST><COSTCENTREALLOCATIONS.LIST><NAME>Project Beta</NAME></COSTCENTREALLOCATIONS.LIST>";
        apply(voucher("1","Other Vendor",centres)+voucher("2","Vendor",centres),bill);assertEquals("Project Alpha; Project Beta",bill.getProjectName());assertEquals(500,bill.getInvoiceValue());
        try(Workbook book=new XSSFWorkbook(new ByteArrayInputStream(new ExcelExportService().exportOutstandingInvoices(Collections.singletonList(bill),"Outstanding Payables")))){Sheet sheet=book.getSheetAt(0);assertEquals("Project Name",sheet.getRow(2).getCell(9).getStringCellValue());assertEquals("Project Alpha; Project Beta",sheet.getRow(3).getCell(9).getStringCellValue());assertEquals(500,sheet.getRow(3).getCell(4).getNumericCellValue());}
    }
    @Test void duplicateVoucherIdentityRequiresReviewInsteadOfPickingAProject()throws Exception{Invoice b=bill();String c="<COSTCENTREALLOCATIONS.LIST><NAME>Project</NAME></COSTCENTREALLOCATIONS.LIST>";apply(voucher("1","Vendor",c)+voucher("2","Vendor",c),b);assertNull(b.getProjectName());assertEquals("Multiple originating vouchers - review",b.getProjectStatus());}
    @Test void missingAllocationIsExplicit()throws Exception{Invoice b=bill();apply(voucher("1","Vendor",""),b);assertEquals("No cost-centre allocation returned for matched voucher",b.getProjectStatus());}
    @Test void exactGstJournalHeaderCanIdentifyAnInvoiceWithoutBillAllocation()throws Exception{
        String journal=voucher("31","Vendor","<COSTCENTREALLOCATIONS.LIST><NAME>Natural BIO Site Expenses</NAME></COSTCENTREALLOCATIONS.LIST>").replace("<VOUCHERTYPENAME>Purchase</VOUCHERTYPENAME>","<VOUCHERTYPENAME>GST Journal</VOUCHERTYPENAME>");
        Invoice b=bill();apply(journal,b);assertEquals("Natural BIO Site Expenses",b.getProjectName());assertEquals(500,b.getInvoiceValue());
        Invoice wrongParty=bill();wrongParty.setCustomerName("Other Vendor");apply(journal,wrongParty);assertNull(wrongParty.getProjectName());
        Invoice wrongDate=bill();apply(journal.replace("20261101","20261105"),wrongDate);assertNull(wrongDate.getProjectName());
    }
    @Test void journalHeaderCannotUseASettlementAllocationAsTheOriginatingBill()throws Exception{
        String refs="<ALLLEDGERENTRIES.LIST><LEDGERNAME>Vendor</LEDGERNAME><BILLALLOCATIONS.LIST><NAME>REF-1</NAME><BILLTYPE>Agst Ref</BILLTYPE></BILLALLOCATIONS.LIST></ALLLEDGERENTRIES.LIST><COSTCENTREALLOCATIONS.LIST><NAME>Settlement project</NAME></COSTCENTREALLOCATIONS.LIST>";
        Invoice b=bill();apply(voucher("32","Vendor",refs).replace("<VOUCHERTYPENAME>Purchase</VOUCHERTYPENAME>","<VOUCHERTYPENAME>GST Journal</VOUCHERTYPENAME>"),b);assertNull(b.getProjectName());
    }
    @Test void paymentHeaderAloneDoesNotIdentifyTheInvoiceProject()throws Exception{
        Invoice b=bill();apply(voucher("33","Vendor","<COSTCENTREALLOCATIONS.LIST><NAME>Payment project</NAME></COSTCENTREALLOCATIONS.LIST>").replace("<VOUCHERTYPENAME>Purchase</VOUCHERTYPENAME>","<VOUCHERTYPENAME>B-Payment</VOUCHERTYPENAME>"),b);assertNull(b.getProjectName());
    }
    @Test void requestUsesCostCentreSourceWithNoInventoryOrLedgerWildcards(){String request=new TallyLiveService().buildPayableProjectsRequest(Collections.singletonList(bill()),bill().getInvoiceDate());assertTrue(request.contains("<TALLYREQUEST>Export</TALLYREQUEST>"));assertFalse(request.contains("Entries.*"));assertTrue(request.contains("AllLedgerEntries.CategoryAllocations.*"));assertTrue(request.contains("AllInventoryEntries.AccountingAllocations.CategoryAllocations.*"));assertTrue(request.contains("CashflowPayableProjectsFilter"));assertFalse(request.contains("$PartyLedgerName"));assertThrows(IllegalArgumentException.class,()->new TallyLiveService().buildPayableProjectsRequest(Collections.nCopies(21,bill()),bill().getInvoiceDate()));assertThrows(IllegalArgumentException.class,()->new TallyLiveService().buildPayableCostCentreRequest(LocalDate.of(2026,1,1),LocalDate.of(2026,3,1)));}
    @Test void aBatchCannotSpanMultipleMonths(){Invoice first=bill(),other=bill();other.setInvoiceDate(LocalDate.of(2026,12,1));assertThrows(IllegalArgumentException.class,()->new TallyLiveService().buildPayableProjectsRequest(Arrays.asList(first,other),first.getInvoiceDate()));}
    @Test void oneFailedBatchDoesNotPreventLaterMonthsFromBeingMapped()throws Exception{
        java.util.concurrent.atomic.AtomicInteger calls=new java.util.concurrent.atomic.AtomicInteger();
        com.sun.net.httpserver.HttpServer server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{
            String request=new String(read(exchange.getRequestBody()),StandardCharsets.UTF_8);
            if(request.contains("<ID>CashflowCostCentres</ID>")){byte[] hierarchy="<ENVELOPE/>".getBytes(StandardCharsets.UTF_8);exchange.sendResponseHeaders(200,hierarchy.length);try(java.io.OutputStream out=exchange.getResponseBody()){out.write(hierarchy);}return;}
            byte[] body=(calls.incrementAndGet()==1?"Unavailable":"<ENVELOPE>"+voucher("2","Vendor","<COSTCENTREALLOCATIONS.LIST><NAME>December Project</NAME></COSTCENTREALLOCATIONS.LIST>").replace("20261101","20261201")+"</ENVELOPE>").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(calls.get()==1?503:200,body.length);try(java.io.OutputStream out=exchange.getResponseBody()){out.write(body);}
        });server.start();
        try{
            TallyLiveService service=new TallyLiveService();org.springframework.test.util.ReflectionTestUtils.setField(service,"serverUrl","http://127.0.0.1:"+server.getAddress().getPort());
            Invoice first=bill(),second=bill();second.setInvoiceDate(LocalDate.of(2026,12,1));
            service.populatePayableProjects(Arrays.asList(first,second));assertEquals(2,calls.get());assertTrue(first.getProjectStatus().contains("this month"));assertEquals("December Project",second.getProjectName());
        }finally{server.stop(0);}
    }
    byte[] read(java.io.InputStream in)throws java.io.IOException{java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] b=new byte[4096];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);return out.toByteArray();}
    @Test void journalBillUsesNewReferenceOnTheExactVendorLedger()throws Exception{
        String refs="<ALLLEDGERENTRIES.LIST><LEDGERNAME>Vendor</LEDGERNAME><BILLALLOCATIONS.LIST><NAME>REF-1</NAME><BILLTYPE>New Ref</BILLTYPE></BILLALLOCATIONS.LIST></ALLLEDGERENTRIES.LIST><ALLINVENTORYENTRIES.LIST><ACCOUNTINGALLOCATIONS.LIST><CATEGORYALLOCATIONS.LIST><COSTCENTREALLOCATIONS.LIST><NAME>Site A Billable</NAME></COSTCENTREALLOCATIONS.LIST></CATEGORYALLOCATIONS.LIST></ACCOUNTINGALLOCATIONS.LIST></ALLINVENTORYENTRIES.LIST>";
        String journal=voucher("21","",refs).replace("<VOUCHERTYPENAME>Purchase</VOUCHERTYPENAME>","<VOUCHERTYPENAME>Journal</VOUCHERTYPENAME>").replace("20261101","20261115");Invoice b=bill();apply(journal,b);assertEquals("Site A Billable",b.getProjectName());assertTrue(b.getProjectVoucher().startsWith("Journal /"));
        Invoice other=bill();other.setCustomerName("Different vendor");apply(journal,other);assertNull(other.getProjectName());
        Invoice settlement=bill();apply(journal.replace("<BILLTYPE>New Ref</BILLTYPE>","<BILLTYPE>Agst Ref</BILLTYPE>"),settlement);assertNull(settlement.getProjectName());
    }
    @Test void hierarchyCombinesTwoAllocationLeavesIntoOneProjectWithoutRepeatingAmount()throws Exception{
        Invoice b=bill();apply(voucher("1","Vendor","<COSTCENTREALLOCATIONS.LIST><NAME>Site A Billable</NAME></COSTCENTREALLOCATIONS.LIST><COSTCENTREALLOCATIONS.LIST><NAME>Site A Freight</NAME></COSTCENTREALLOCATIONS.LIST>"),b);
        TallyLiveService.CostCentreSnapshot hierarchy=new TallyLiveService.CostCentreSnapshot(Collections.singletonList(new TallyLiveService.CostCentreSite("Site A",Arrays.asList(new TallyLiveService.CostCentreNode("Site A Billable","Site A","Project","BILLABLE"),new TallyLiveService.CostCentreNode("Site A Freight","Site A","Project","TRANSPORTATION")))),1,2);
        new TallyLiveService().applyProjectHierarchy(Collections.singletonList(b),hierarchy);assertEquals("Site A",b.getProjectName());assertEquals(500,b.getInvoiceValue());assertEquals("Site A Billable; Site A Freight",b.getCostCentreNames());
    }
    @Test void allocationDirectlyToAnExistingSiteIsAValidProject()throws Exception{
        Invoice b=bill();apply(voucher("1","Vendor","<COSTCENTREALLOCATIONS.LIST><NAME>Site A</NAME></COSTCENTREALLOCATIONS.LIST>"),b);
        TallyLiveService.CostCentreSnapshot hierarchy=new TallyLiveService.CostCentreSnapshot(Collections.singletonList(new TallyLiveService.CostCentreSite("Site A",Collections.singletonList(new TallyLiveService.CostCentreNode("Billable","Site A","Project","BILLABLE")))),1,1);
        new TallyLiveService().applyProjectHierarchy(Collections.singletonList(b),hierarchy);assertEquals("Site A",b.getProjectName());assertEquals("Matched via Cost Centres hierarchy",b.getProjectStatus());
    }
}
