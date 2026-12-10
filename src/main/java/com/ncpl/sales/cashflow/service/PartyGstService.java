package com.ncpl.sales.cashflow.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import java.time.*;

/** Exact party-ledger GST mapping; unavailable lookups never prevent an Excel download. */
@Service
public class PartyGstService {
    private final TallyLiveService tally;
    @Value("${cashflow.tally.party-gst-cache-file:./data/party-gst-cache.json}")
    private String cacheFile;
    private Cache last;
    public PartyGstService(TallyLiveService tally){this.tally=tally;}
    static String key(String s){return s==null?"":s.trim().replaceAll("\\s+"," ").toUpperCase(Locale.ROOT);}
    static boolean valid(String gst){return gst!=null&&gst.matches("[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]");}
    public synchronized Lookup lookup(){
        String scope=tally.partyGstScope();long now=System.currentTimeMillis();
        if(last==null||!Objects.equals(scope,last.scope))last=read(scope);
        if(last!=null&&now-last.checkedAt<600000)return view(last,false,"GST from Tally party ledgers, checked ");
        boolean acquired=false;
        try{
            acquired=com.ncpl.sales.service.TallySyncCoordinator.tryAcquire(3000);
            if(!acquired)return fallback("Tally busy; GST lookup did not complete");
            Map<String,String> values=tally.fetchPartyGstRecords();
            if(values.isEmpty())throw new IllegalStateException("Tally returned no party ledger records");
            Cache next=new Cache();next.scope=scope;next.checkedAt=now;next.registrations=values;last=next;save(next);
            return view(next,false,"GST from Tally party ledgers, checked ");
        }catch(InterruptedException e){Thread.currentThread().interrupt();return fallback("GST lookup interrupted");}
        catch(Exception e){org.slf4j.LoggerFactory.getLogger(PartyGstService.class).warn("Party GST lookup unavailable: {}",e.toString());return fallback("Tally unavailable; current GST lookup did not complete");}
        finally{if(acquired)com.ncpl.sales.service.TallySyncCoordinator.release();}
    }
    private Lookup fallback(String reason){return last==null?new Lookup(Collections.emptyMap(),reason+". GST values are unavailable.",null,false):view(last,true,reason+". Cached GST values - verify; last checked ");}
    private Lookup view(Cache c,boolean cached,String status){String at=Instant.ofEpochMilli(c.checkedAt).atZone(ZoneId.of("Asia/Kolkata")).withNano(0).toString();return new Lookup(c.registrations,status+at,at,cached);}
    private Cache read(String scope){
        if(cacheFile==null)return null;
        try{Path p=Paths.get(cacheFile);if(!Files.exists(p))return null;Cache c=new ObjectMapper().readValue(p.toFile(),Cache.class);return c.registrations!=null&&Objects.equals(scope,c.scope)?c:null;}catch(Exception e){return null;}
    }
    private void save(Cache c){
        if(cacheFile==null)return;Path temp=null;
        try{Path p=Paths.get(cacheFile).toAbsolutePath();Files.createDirectories(p.getParent());temp=Files.createTempFile(p.getParent(),"party-gst-",".tmp");new ObjectMapper().writeValue(temp.toFile(),c);try{Files.move(temp,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING);}}
        catch(Exception e){org.slf4j.LoggerFactory.getLogger(PartyGstService.class).warn("Party GST cache could not be saved: {}",e.toString());}
        finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(Exception ignored){}}
    }
    public static class Cache {public String scope;public long checkedAt;public Map<String,String> registrations=new LinkedHashMap<>();}
    public static class Lookup {
        public final Map<String,String> registrations;public final String status,checkedAt;public final boolean cached;
        public Lookup(Map<String,String> registrations,String status,String checkedAt,boolean cached){this.registrations=registrations;this.status=status;this.checkedAt=checkedAt;this.cached=cached;}
    }
}
