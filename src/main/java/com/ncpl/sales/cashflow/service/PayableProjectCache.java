package com.ncpl.sales.cashflow.service;

import com.ncpl.sales.cashflow.model.Invoice;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;

/** Last successful lookup only. Cached results always carry an explicit verification flag. */
final class PayableProjectCache {
    private final String file;
    private final ObjectMapper mapper=new ObjectMapper();
    PayableProjectCache(String file){this.file=file;}
    static String checkedNow(){return OffsetDateTime.now(ZoneId.of("Asia/Kolkata")).withNano(0).toString();}
    private String norm(String s){return s==null?"":s.trim().replaceAll("\\s+"," ").toUpperCase(Locale.ROOT);}
    private String key(Invoice bill){
        try{return mapper.writeValueAsString(Arrays.asList(norm(bill.getCustomerName()),norm(bill.getInvoiceNumber()),String.valueOf(bill.getInvoiceDate())));}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    private Cache read(String server,String company){
        Cache empty=new Cache();empty.server=server;empty.company=company;
        if(file==null||file.trim().isEmpty())return empty;
        try{
            Path path=Paths.get(file);if(!Files.exists(path))return empty;
            Cache c=mapper.readValue(path.toFile(),Cache.class);
            if(c==null||c.entries==null||!Objects.equals(c.server,server)||!Objects.equals(c.company,company))return empty;
            return c;
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger(PayableProjectCache.class).warn("Project mapping cache could not be read: {}",e.toString());return empty;}
    }
    synchronized void remember(String server,String company,List<Invoice> fresh){
        if(file==null||file.trim().isEmpty()||fresh.isEmpty())return;
        Path temp=null;
        try{
            Cache c=read(server,company);
            for(Invoice bill:fresh){Entry e=new Entry();e.project=bill.getProjectName();e.centres=bill.getCostCentreNames();e.voucher=bill.getProjectVoucher();e.status=bill.getProjectStatus();e.checkedAt=bill.getProjectCheckedAt();c.entries.remove(key(bill));c.entries.put(key(bill),e);}
            while(c.entries.size()>5000)c.entries.remove(c.entries.keySet().iterator().next());
            Path path=Paths.get(file).toAbsolutePath();Files.createDirectories(path.getParent());
            temp=Files.createTempFile(path.getParent(),"project-mapping-",".tmp");mapper.writeValue(temp.toFile(),c);
            try{Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger(PayableProjectCache.class).warn("Project mapping cache could not be saved: {}",e.toString());}
        finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(Exception ignored){}}
    }
    synchronized void apply(String server,String company,List<Invoice> bills,String reason){
        Cache cache=read(server,company);
        for(Invoice bill:bills){
            Entry entry=cache.entries.get(key(bill));
            if(entry!=null&&entry.checkedAt!=null){
                bill.setProjectName(entry.project);bill.setCostCentreNames(entry.centres);bill.setProjectVoucher(entry.voucher);bill.setProjectCheckedAt(entry.checkedAt);
                bill.setProjectReviewFlag("Cached - verify");
                bill.setProjectStatus("Cached lookup from "+entry.checkedAt+". "+reason+". Last result: "+entry.status);
            }else{
                bill.setProjectName(null);bill.setCostCentreNames(null);bill.setProjectVoucher(null);bill.setProjectCheckedAt(null);
                bill.setProjectReviewFlag("Lookup unavailable - verify");bill.setProjectStatus(reason+". No saved project mapping; verification pending.");
            }
        }
    }
    public static class Cache { public String server,company;public Map<String,Entry> entries=new LinkedHashMap<>(); }
    public static class Entry { public String project,centres,voucher,status,checkedAt; }
}
