package com.ncpl.sales.service;

import com.ncpl.sales.model.*;
import com.ncpl.sales.repository.AppConfigRepo;
import com.ncpl.sales.security.User;
import java.io.File;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class PurchasePdfFolderTest {
    @Test void pdfIsWrittenWhenTheOutputFolderDoesNotExistYet(@TempDir Path home) throws Exception {
        AppConfig image = mock(AppConfig.class);
        when(image.getConfigValue()).thenReturn(new File("src/main/resources/static/dist/img/ncpl_logo_pdf.png").getAbsolutePath());
        AppConfigRepo config = mock(AppConfigRepo.class);
        when(config.findByConfigKey(anyString())).thenReturn(image);

        PurchaseOrder po = mock(PurchaseOrder.class);
        when(po.getPoNumber()).thenReturn("PO1");
        when(po.getCreated()).thenReturn(java.sql.Timestamp.valueOf("2026-12-11 10:00:00"));

        Map<String, String> terms = new HashMap<>();
        for (String key : new String[] {"shippingAddressId", "billingAddressId", "gstRegion", "quoteRefNo",
                "quoteDate", "delivery", "warranty", "modeOfPayment", "freight", "jurisdiction"}) terms.put(key, "State");
        PurchaseOrderCustomProperty property = mock(PurchaseOrderCustomProperty.class);
        when(property.getBillingAddress()).thenReturn("");
        when(property.getShippingAddress()).thenReturn("");
        User user = mock(User.class);
        when(user.getUsername()).thenReturn("tester");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("termsAndConditions", terms);
        request.setAttribute("customProperty", property);
        request.setAttribute("modelMaps", new HashMap<String, String>());
        request.setAttribute("party", mock(Party.class, RETURNS_DEEP_STUBS));
        request.setAttribute("user", user);

        String realHome = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
        try {
            assertThat(new File(new PurchasePdf().purchaseFunction(po, request, config))).exists();
        } finally {
            System.setProperty("user.home", realHome);
        }
    }
}
