package com.ncpl.sales.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.ncpl.sales.model.PurchaseItem;
import com.ncpl.sales.model.PurchaseOrder;
import com.ncpl.sales.repository.DeliveryChallanItemsRepo;
import com.ncpl.sales.repository.PurchaseItemRepo;
import com.ncpl.sales.repository.SalesItemRepo;

class SalesItemDeleteTest {

    @Test void itemOnAPurchaseOrderIsNotDeleted() {
        SalesService service = new SalesService();
        SalesItemRepo items = mock(SalesItemRepo.class);
        PurchaseItemRepo poItems = mock(PurchaseItemRepo.class);
        ReflectionTestUtils.setField(service, "salesItemrepo", items);
        service.poItemRepo = poItems;
        service.dcItemRepo = mock(DeliveryChallanItemsRepo.class);
        PurchaseOrder po = mock(PurchaseOrder.class);
        when(po.getPoNumber()).thenReturn("PO-77");
        PurchaseItem line = new PurchaseItem();
        line.setPurchaseOrder(po);
        when(poItems.findBySalesItemId("SI-1")).thenReturn(Collections.singletonList(line));

        assertThatThrownBy(() -> service.deleteSalesItemById("SI-1")).hasMessageContaining("PO-77");
        verify(items, never()).deleteById("SI-1");
    }
}
