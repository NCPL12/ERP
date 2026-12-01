package com.ncpl.sales.cashflow.service;
import com.ncpl.sales.cashflow.model.Invoice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.io.ByteArrayInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PartyGstServiceTest {
    @TempDir Path folder;
    TallyLiveService tally(){TallyLiveService t=mock(TallyLiveService.class);when(t.partyGstScope()).thenReturn("server-A\ncompany-A");return t;}
    @Test void exactPartyMasterGstIsMappedAndDuplicateRegistrationsNeedReview()throws Exception{
        String xml="<ENVELOPE><LEDGER>10</LEDGER><LEDGER NAME='Vendor'><PARTYGSTIN>29AAJFN4830G1Z4</PARTYGSTIN></LEDGER><LEDGER NAME='Unregistered'/><LEDGER NAME='Ambiguous'><GSTIN>29AAJFN4830G1Z4</GSTIN><GSTIN>29AADCN5925D1ZG</GSTIN></LEDGER></ENVELOPE>";
        Map<String,String> rows=new TallyLiveService().parsePartyGstRecords(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes("UTF-8"))));
        assertEquals("29AAJFN4830G1Z4",rows.get("VENDOR"));assertEquals("",rows.get("UNREGISTERED"));assertEquals("!AMBIGUOUS",rows.get("AMBIGUOUS"));assertEquals(3,rows.size());assertTrue(PartyGstService.valid(rows.get("VENDOR")));
    }
    @Test void reportGstUsesExactLedgerAndFlagsMissingRegistrationsWithoutChangingAmounts()throws Exception{
        TallyLiveService t=tally();when(t.fetchPartyGstRecords()).thenReturn(new HashMap<String,String>(){{put("VENDOR","29AAJFN4830G1Z4");put("UNREGISTERED","");}});
        AgingAnalysisService service=new AgingAnalysisService();ReflectionTestUtils.setField(service,"partyGstService",new PartyGstService(t));
        Invoice v=new Invoice("Vendor","V",LocalDate.now(),LocalDate.now(),100.25,Invoice.InvoiceType.OUTFLOW),u=new Invoice("Unregistered","U",LocalDate.now(),LocalDate.now(),20,Invoice.InvoiceType.OUTFLOW);
        AgingAnalysisService.AgingAnalysisDTO d=service.analyzeAging(Arrays.asList(v,u));service.populateTallyGst(d);
        assertEquals("29AAJFN4830G1Z4",d.getPayableDetails().get(0).getGstNumber());assertEquals("GST not set in Tally",d.getPayableDetails().get(1).getGstStatus());assertEquals(120.25,d.getPayableReconciliation().getMainTileTotal().doubleValue());
        try(org.apache.poi.ss.usermodel.Workbook book=new org.apache.poi.xssf.usermodel.XSSFWorkbook(new ByteArrayInputStream(service.generateDetailedReport(d,true)))){assertEquals("29AAJFN4830G1Z4",book.getSheet("Aging Payable Report").getRow(3).getCell(1).getStringCellValue());assertEquals("GST not set in Tally",book.getSheet("Aging Payable Report").getRow(4).getCell(18).getStringCellValue());}
    }
    @Test void persistedCacheCannotCrossCompanyAndUnavailableTallyDoesNotBlockExport()throws Exception{
        TallyLiveService t=tally();when(t.fetchPartyGstRecords()).thenReturn(Collections.singletonMap("VENDOR","29AAJFN4830G1Z4"));PartyGstService service=new PartyGstService(t);Path file=folder.resolve("party-gst.json");ReflectionTestUtils.setField(service,"cacheFile",file.toString());assertEquals("29AAJFN4830G1Z4",service.lookup().registrations.get("VENDOR"));assertTrue(Files.exists(file));
        when(t.partyGstScope()).thenReturn("server-A\ncompany-B");when(t.fetchPartyGstRecords()).thenThrow(new java.io.IOException("offline"));assertTrue(service.lookup().registrations.isEmpty());
    }
    @Test void expiredSavedGstIsClearlyMarkedWhenReadFails()throws Exception{
        Path file=folder.resolve("party-gst.json");Files.write(file,("{\"scope\":\"server-A\\ncompany-A\",\"checkedAt\":1,\"registrations\":{\"VENDOR\":\"29AAJFN4830G1Z4\"}}").getBytes("UTF-8"));TallyLiveService t=tally();when(t.fetchPartyGstRecords()).thenThrow(new java.io.IOException("offline"));PartyGstService service=new PartyGstService(t);ReflectionTestUtils.setField(service,"cacheFile",file.toString());PartyGstService.Lookup r=service.lookup();assertTrue(r.cached);assertEquals("29AAJFN4830G1Z4",r.registrations.get("VENDOR"));assertTrue(r.status.contains("Cached"));
    }
}
