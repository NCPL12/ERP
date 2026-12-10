package com.ncpl.sales.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.ncpl.sales.model.SalesOrder;
import com.ncpl.sales.repository.SalesRepo;

class DuplicateClientPoTest {

    @Test void oneClientPoNumberBelongsToOneSalesOrder() {
        SalesService service = new SalesService();
        SalesRepo orders = mock(SalesRepo.class);
        ReflectionTestUtils.setField(service, "salesrepo", orders);
        when(orders.existsByClientPoNumberIgnoreCase("ABC123")).thenReturn(true);
        SalesOrder mine = new SalesOrder();
        mine.setClientPoNumber("ABC123 ");
        when(orders.findById("SO1")).thenReturn(Optional.of(mine));
        SalesOrder other = new SalesOrder();
        other.setClientPoNumber("OLD1");
        when(orders.findById("SO2")).thenReturn(Optional.of(other));

        assertThat(service.duplicateClientPoError(" ABC123", null)).contains("already exists");
        assertThat(service.duplicateClientPoError("ABC123", "")).isNotNull();
        // editing: keeping its own number is fine, taking another order's number is not
        assertThat(service.duplicateClientPoError("abc123", "SO1")).isNull();
        assertThat(service.duplicateClientPoError("ABC123", "SO2")).isNotNull();
        assertThat(service.duplicateClientPoError("NEW9", null)).isNull();
        when(orders.existsByClientPoNumberIgnoreCase("Non Billable")).thenReturn(true);
        assertThat(service.duplicateClientPoError("Non Billable", null)).isNull();
    }
}
