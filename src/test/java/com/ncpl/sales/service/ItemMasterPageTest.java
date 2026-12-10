package com.ncpl.sales.service;

import com.ncpl.sales.model.ItemMaster;
import com.ncpl.sales.repository.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ItemMasterPageTest {
    @Test void summarisesOnePageAndCountsOnlyOnce() {
        ItemMasterService service = new ItemMasterService();
        service.itemMasterRepo = mock(ItemMasterRepo.class);
        service.stockRepo = mock(StockRepo.class);
        service.supplierRepo = mock(SupplierRepo.class);
        ItemMaster item = new ItemMaster();
        item.setId("I1");
        when(service.itemMasterRepo.findByToolTrackerFalseAndCompanyAssetsFalse(any()))
                .thenReturn(new PageImpl<>(Collections.singletonList(item), PageRequest.of(0, 1), 42));
        when(service.stockRepo.findStockSummaryRows(any())).thenReturn(Arrays.asList(
                new Object[]{"I1", 2f, "Acme"}, new Object[]{"I1", 0f, "Zero Co"}, new Object[]{"I1", null, null}));
        when(service.supplierRepo.findSupplierSummaryRows(any())).thenReturn(Arrays.asList(
                new Object[]{"I1", "No", 10d}, new Object[]{"I1", "Yes", 12d}, new Object[]{"I1", "No", 9d}));

        Map<String, Object> page = service.getItemMasterPage(0, 1, "", false);

        assertThat(page.get("totalItems")).isEqualTo(42L);
        assertThat(page.get("stockSummaryMap")).isEqualTo(Collections.singletonMap("I1", 2d));
        assertThat(page.get("customerSummaryMap")).isEqualTo(Collections.singletonMap("I1", Collections.singletonList("Acme")));
        assertThat(page.get("supplierSummaryMap")).isEqualTo(Collections.singletonMap("I1", 3));
        assertThat(page.get("costPriceSummaryMap")).isEqualTo(Collections.singletonMap("I1", 12d));
        verify(service.itemMasterRepo, never()).countByToolTrackerFalseAndCompanyAssetsFalse();
    }
}
