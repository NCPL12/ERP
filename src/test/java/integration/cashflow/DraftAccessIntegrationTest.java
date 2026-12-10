package integration.cashflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** The real security rules, draft API and database together: each module needs its own permission. */
@ActiveProfiles("h2")
@SpringBootTest(classes = com.ncpl.sales.SalesApp.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:draftaccess;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=", "cashflow.tally.sync.enabled=false",
        "tallyUrl=http://127.0.0.1:1"})
@Import(CombinedErpContextTest.DisableScheduledJobs.class)
class DraftAccessIntegrationTest {

    @Autowired WebApplicationContext context;
    // permissions are reloaded from here on every request (UserStatusFilter)
    @org.springframework.boot.test.mock.mockito.MockBean com.ncpl.sales.security.UserService userService;
    @Autowired com.ncpl.sales.repository.PurchaseItemRepo poItems;

    private org.springframework.test.web.servlet.request.RequestPostProcessor drafter(String authority) {
        org.mockito.Mockito.when(userService.loadUserByUsername("drafter")).thenReturn(
                new org.springframework.security.core.userdetails.User("drafter", "x",
                        org.springframework.security.core.authority.AuthorityUtils.createAuthorityList(authority)));
        return user("drafter");
    }

    @Test void eachModuleNeedsItsOwnPermissionAndDraftsSurviveDelete() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        String[][] modules = {{"so", "SALES_ORDER_EDIT"}, {"po", "PURCHASE_EDIT"}, {"grn", "GRN_EDIT"},
                {"dc", "DELIVERY_CHALLAN_EDIT"}};
        for (String[] own : modules) {
            for (String[] other : modules) {
                mvc.perform(get("/ncpl-sales/api/draft/" + other[0]).contextPath("/ncpl-sales")
                        .with(drafter(own[1])))
                        .andExpect(own == other ? status().isOk() : status().isForbidden());
            }
        }
        // spellings that would slip past a module rule are refused
        for (String path : new String[] {"PO", "po.json", "x"}) {
            mvc.perform(get("/ncpl-sales/api/draft/" + path).contextPath("/ncpl-sales")
                    .with(drafter("SALES_ORDER_EDIT"))).andExpect(status().isForbidden());
        }

        String url = "/ncpl-sales/api/draft/po";
        String body = "{\"title\":\"t\",\"payload\":\"{}\",\"refId\":\"PO9\"}";
        mvc.perform(post(url).contextPath("/ncpl-sales").contentType("application/json").content(body)
                .with(drafter("PURCHASE_EDIT"))).andExpect(status().isForbidden()); // no CSRF token
        String saved = mvc.perform(post(url).contextPath("/ncpl-sales").contentType("application/json").content(body)
                .with(csrf()).with(drafter("PURCHASE_EDIT")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String id = saved.replaceAll(".*\"id\":(\\d+).*", "$1");

        for (String action : new String[] {"delete", "restore"}) {
            mvc.perform(post(url + "/" + id + "/" + action).contextPath("/ncpl-sales")
                    .with(csrf()).with(drafter("PURCHASE_EDIT"))).andExpect(status().isOk());
        }
        mvc.perform(get(url + "/" + id).contextPath("/ncpl-sales")
                .with(drafter("PURCHASE_EDIT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.refId").value("PO9"));

        // one call lists everything, but only for modules the user may edit
        String all = "/ncpl-sales/api/draft";
        mvc.perform(get(all).contextPath("/ncpl-sales").with(drafter("PURCHASE_EDIT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("PO"));
        mvc.perform(get(all).contextPath("/ncpl-sales").with(drafter("GRN_EDIT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(all).contextPath("/ncpl-sales").with(drafter("SALES_ORDER_VIEW")))
                .andExpect(status().isForbidden());

        // the query behind "cannot delete, it is on a Purchase Order" runs against a real schema
        assertThat(poItems.findBySalesItemId("none")).isEmpty();
    }
}
