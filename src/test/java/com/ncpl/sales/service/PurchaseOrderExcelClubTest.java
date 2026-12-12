package com.ncpl.sales.service;

import com.ncpl.sales.model.PurchaseItem;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class PurchaseOrderExcelClubTest {
    @Test void repeatedItemsAreClubbedAndDifferentGstStaysSeparate() {
        PurchaseItem first = item(1, 2, "18");
        List<PurchaseItem> rows = purchaseOrderExcel.clubRepeatedItems(
                Arrays.asList(item(3, 4, "18.00"), first, item(2, 3, "18"), item(4, 5, "5")));

        assertThat(rows).extracting(PurchaseItem::getQuantity).containsExactly(9f, 5f);
        assertThat(rows).extracting(PurchaseItem::getAmount).containsExactly(900f, 500f);
        assertThat(first.getQuantity()).isEqualTo(2f);
    }

    private PurchaseItem item(int id, float quantity, String gst) {
        PurchaseItem item = new PurchaseItem();
        item.setPurchase_item_id(id);
        item.setModelNo("MODEL");
        item.setPoDescription("Test item");
        item.setHsnCode("8536");
        item.setUnitPrice(100);
        item.setQuantity(quantity);
        item.setAmount(quantity * 100);
        item.setGstRate(new BigDecimal(gst));
        return item;
    }
}
