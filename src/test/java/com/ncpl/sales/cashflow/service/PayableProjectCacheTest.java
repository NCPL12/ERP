package com.ncpl.sales.cashflow.service;

import com.ncpl.sales.cashflow.model.Invoice;
import com.ncpl.sales.service.TallySyncCoordinator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import static org.junit.jupiter.api.Assertions.*;

class PayableProjectCacheTest {
    @TempDir Path folder;
    Invoice bill(String vendor){return new Invoice(vendor,"BILL-1",LocalDate.of(2026,11,1),LocalDate.of(2026,12,1),500.75,Invoice.InvoiceType.OUTFLOW);}
    Invoice verified(){Invoice i=bill("Vendor A");i.setProjectName("Site A");i.setCostCentreNames("Site A Billable");i.setProjectVoucher("Purchase / PV-1 / 20261101");i.setProjectStatus("Matched via Cost Centres hierarchy");i.setProjectReviewFlag("Matched");i.setProjectCheckedAt("2026-11-17T15:40:08+05:30");return i;}
    @Test void savedNamesSurviveRestartAndChangedOutstandingButRemainExplicitlyCached(){
        String file=folder.resolve("cache.json").toString();new PayableProjectCache(file).remember("server","Company",Collections.singletonList(verified()));
        Invoice current=bill("vendor a");current.setInvoiceValue(123.45);new PayableProjectCache(file).apply("server","Company",Collections.singletonList(current),"Tally busy");
        assertEquals("Site A",current.getProjectName());assertEquals("Cached - verify",current.getProjectReviewFlag());assertEquals("2026-11-17T15:40:08+05:30",current.getProjectCheckedAt());assertEquals(123.45,current.getInvoiceValue());assertTrue(current.getProjectStatus().contains("Tally busy"));
    }
    @Test void cachedMappingCannotCrossVendorDateServerOrCompany(){
        PayableProjectCache cache=new PayableProjectCache(folder.resolve("cache.json").toString());cache.remember("server","Company",Collections.singletonList(verified()));
        Invoice differentVendor=bill("Other"),differentDate=bill("Vendor A");differentDate.setInvoiceDate(LocalDate.of(2026,11,2));
        cache.apply("server","Company",Arrays.asList(differentVendor,differentDate),"Busy");assertNull(differentVendor.getProjectName());assertNull(differentDate.getProjectName());
        Invoice otherServer=bill("Vendor A"),otherCompany=bill("Vendor A");cache.apply("other","Company",Collections.singletonList(otherServer),"Busy");cache.apply("server","Other company",Collections.singletonList(otherCompany),"Busy");assertNull(otherServer.getProjectName());assertNull(otherCompany.getProjectName());
    }
    @Test void successfulRemovalOfAnAllocationInvalidatesTheOldProjectName(){
        PayableProjectCache cache=new PayableProjectCache(folder.resolve("cache.json").toString());cache.remember("server","Company",Collections.singletonList(verified()));
        Invoice removed=bill("Vendor A");removed.setProjectStatus("No cost-centre allocation returned for matched voucher");removed.setProjectCheckedAt("2026-11-17T18:00:00+05:30");cache.remember("server","Company",Collections.singletonList(removed));
        Invoice current=bill("Vendor A");cache.apply("server","Company",Collections.singletonList(current),"Busy");assertNull(current.getProjectName());assertTrue(current.getProjectStatus().contains("No cost-centre allocation"));
    }
    @Test void unreadableCacheStillAllowsAnExplicitlyFlaggedExcel()throws Exception{
        Path file=folder.resolve("cache.json");Files.write(file,"broken".getBytes(StandardCharsets.UTF_8));Invoice current=bill("Vendor A");new PayableProjectCache(file.toString()).apply("server","Company",Collections.singletonList(current),"Tally busy");
        try(Workbook book=new XSSFWorkbook(new ByteArrayInputStream(new ExcelExportService().exportOutstandingInvoices(Collections.singletonList(current),"Outstanding Payables")))){
            Sheet sheet=book.getSheetAt(0);assertEquals(500.75,sheet.getRow(3).getCell(4).getNumericCellValue());assertEquals("Lookup unavailable - verify",sheet.getRow(3).getCell(13).getStringCellValue());assertEquals(IndexedColors.LIGHT_YELLOW.getIndex(),sheet.getRow(3).getCell(13).getCellStyle().getFillForegroundColor());assertEquals("Project Review Flag",sheet.getRow(2).getCell(13).getStringCellValue());
        }
    }
    TallyLiveService service(String server,long wait,String file){TallyLiveService s=new TallyLiveService();ReflectionTestUtils.setField(s,"serverUrl",server);ReflectionTestUtils.setField(s,"companyName","Company");ReflectionTestUtils.setField(s,"projectExportWaitMs",wait);ReflectionTestUtils.setField(s,"projectCacheFile",file);return s;}
    @Test void exportWaitsForAnotherTallyReadThenFetchesProjectNormally()throws Exception{
        java.util.concurrent.atomic.AtomicBoolean fail=new java.util.concurrent.atomic.AtomicBoolean(false);
        com.sun.net.httpserver.HttpServer server=startServer(fail);
        ExecutorService holder=Executors.newSingleThreadExecutor();ScheduledExecutorService releaseTimer=Executors.newSingleThreadScheduledExecutor();CountDownLatch locked=new CountDownLatch(1),release=new CountDownLatch(1);
        Future<?> holding=holder.submit(()->{assertTrue(TallySyncCoordinator.tryAcquire());locked.countDown();try{release.await(3,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{TallySyncCoordinator.release();}});
        try{
            assertTrue(locked.await(1,TimeUnit.SECONDS));releaseTimer.schedule(release::countDown,150,TimeUnit.MILLISECONDS);
            Invoice current=bill("Vendor A");long start=System.nanoTime();service("http://127.0.0.1:"+server.getAddress().getPort(),1500,folder.resolve("cache.json").toString()).populatePayableProjects(Collections.singletonList(current));
            assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)>=100);assertEquals("Site A",current.getProjectName());assertEquals("Matched",current.getProjectReviewFlag());holding.get(3,TimeUnit.SECONDS);
        }finally{release.countDown();holder.shutdownNow();releaseTimer.shutdownNow();server.stop(0);}
    }
    @Test void timeoutRetainsTheKnownNameAndFlagsItInsteadOfReturningAnEmptyColumn()throws Exception{
        String file=folder.resolve("cache.json").toString();new PayableProjectCache(file).remember("offline","Company",Collections.singletonList(verified()));
        CountDownLatch locked=new CountDownLatch(1),release=new CountDownLatch(1);ExecutorService holder=Executors.newSingleThreadExecutor();
        Future<?> holding=holder.submit(()->{assertTrue(TallySyncCoordinator.tryAcquire());locked.countDown();try{release.await(3,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{TallySyncCoordinator.release();}});
        try{assertTrue(locked.await(1,TimeUnit.SECONDS));Invoice current=bill("Vendor A");service("offline",20,file).populatePayableProjects(Collections.singletonList(current));assertEquals("Site A",current.getProjectName());assertEquals("Cached - verify",current.getProjectReviewFlag());assertTrue(current.getProjectStatus().contains("busy"));}
        finally{release.countDown();holding.get(3,TimeUnit.SECONDS);holder.shutdownNow();}
    }
    @Test void transientReadFailureRetainsLastSuccessfulMappingWithItsOriginalTimestamp()throws Exception{
        java.util.concurrent.atomic.AtomicBoolean fail=new java.util.concurrent.atomic.AtomicBoolean(false);com.sun.net.httpserver.HttpServer server=startServer(fail);
        try{TallyLiveService s=service("http://127.0.0.1:"+server.getAddress().getPort(),1000,folder.resolve("cache.json").toString());Invoice first=bill("Vendor A");s.populatePayableProjects(Collections.singletonList(first));assertEquals("Site A",first.getProjectName());String checked=first.getProjectCheckedAt();
            fail.set(true);Invoice current=bill("Vendor A");s.populatePayableProjects(Collections.singletonList(current));assertEquals("Site A",current.getProjectName());assertEquals("Cached - verify",current.getProjectReviewFlag());assertEquals(checked,current.getProjectCheckedAt());
        }finally{server.stop(0);}
    }
    com.sun.net.httpserver.HttpServer startServer(java.util.concurrent.atomic.AtomicBoolean fail)throws IOException{
        com.sun.net.httpserver.HttpServer server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{ByteArrayOutputStream request=new ByteArrayOutputStream();byte[] b=new byte[4096];for(int n;(n=exchange.getRequestBody().read(b))!=-1;)request.write(b,0,n);String xml=new String(request.toByteArray(),StandardCharsets.UTF_8);
            String body=xml.contains("<ID>CashflowCostCentres</ID>")?"<ENVELOPE><COSTCENTRE NAME=\"Site A Billable\"><PARENT>Site A</PARENT></COSTCENTRE></ENVELOPE>":"<ENVELOPE><VOUCHER><MASTERID>1</MASTERID><DATE>20261101</DATE><VOUCHERTYPENAME>Purchase</VOUCHERTYPENAME><VOUCHERNUMBER>PV-1</VOUCHERNUMBER><REFERENCE>BILL-1</REFERENCE><PARTYLEDGERNAME>Vendor A</PARTYLEDGERNAME><ALLLEDGERENTRIES.LIST><LEDGERNAME>Vendor A</LEDGERNAME><CATEGORYALLOCATIONS.LIST><COSTCENTREALLOCATIONS.LIST><NAME>Site A Billable</NAME></COSTCENTREALLOCATIONS.LIST></CATEGORYALLOCATIONS.LIST></ALLLEDGERENTRIES.LIST></VOUCHER></ENVELOPE>";
            byte[] result=(fail.get()?"Unavailable":body).getBytes(StandardCharsets.UTF_8);exchange.sendResponseHeaders(fail.get()?503:200,result.length);try(OutputStream out=exchange.getResponseBody()){out.write(result);}
        });server.start();return server;
    }
}
