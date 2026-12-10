package com.ncpl.sales.cashflow.service;
import com.ncpl.sales.cashflow.model.Invoice;
import java.time.LocalDate;
import java.util.*;
import java.io.ByteArrayInputStream;
import org.junit.jupiter.api.Test;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import static org.junit.jupiter.api.Assertions.*;

class AgingRangeBoundariesTest {
    final int[] days={1,30,31,60,61,90,91,120,121,150,151,180,181,360,361,720,721,1200,1201,2500};
    final String[] labels={"0-30 Days","31-60 Days","61-90 Days","91-120 Days","121-150 Days","151-180 Days","181-360 Days","361-720 Days","721-1200 Days",">1200 Days"};
    List<Invoice> bills(){List<Invoice> rows=new ArrayList<>();for(int d:days){Invoice i=new Invoice("Vendor","D"+d,LocalDate.now().minusDays(d),LocalDate.now().minusDays(d),1.25,Invoice.InvoiceType.OUTFLOW);i.setRetention(false);rows.add(i);}return rows;}
    @Test void everyBoundaryIsInExactlyOneRequestedRangeIncludingOlderBalances(){
        AgingAnalysisService.AgingAnalysisDTO data=new AgingAnalysisService().analyzeAging(bills());
        assertArrayEquals(labels,data.getPayableRanges().stream().map(AgingAnalysisService.AgingBucketRange::getLabel).toArray(String[]::new));
        for(int i=0;i<labels.length;i++){
            assertEquals(2,data.getPayableRanges().get(i).getCount());
            assertEquals(2.50,data.getPayableRanges().get(i).getAmount().doubleValue(),0.000001);
            final String label=labels[i];assertEquals(2,data.getPayableDetails().stream().filter(d->label.equals(d.getBucket())).count());
        }
        assertEquals(25,data.getPayableReconciliation().getMainTileTotal().doubleValue());
    }
    @Test void excelUsesTheSameRangesAndPutsEachBoundaryInItsOwnColumn()throws Exception{
        AgingAnalysisService service=new AgingAnalysisService();byte[] bytes=service.generateDetailedReport(service.analyzeAging(bills()),true);
        try(Workbook book=new XSSFWorkbook(new ByteArrayInputStream(bytes))){Sheet s=book.getSheet("Aging Payable Report");
            for(int i=0;i<labels.length;i++)assertEquals(labels[i],s.getRow(2).getCell(7+i).getStringCellValue());
            for(int row=3;row<23;row++){
                String number=s.getRow(row).getCell(2).getStringCellValue();int day=Integer.parseInt(number.substring(1));int expected=0;while(day>new int[]{30,60,90,120,150,180,360,720,1200,Integer.MAX_VALUE}[expected])expected++;
                for(int b=0;b<10;b++){Cell c=s.getRow(row).getCell(7+b);if(b==expected){assertNotNull(c);assertEquals(1.25,c.getNumericCellValue());}else assertNull(c);}
            }
            FormulaEvaluator evaluator=book.getCreationHelper().createFormulaEvaluator();assertEquals(25,evaluator.evaluate(s.getRow(23).getCell(19)).getNumberValue());assertEquals(0,evaluator.evaluate(book.getSheetAt(0).getRow(13).getCell(1)).getNumberValue());
        }
    }
}
