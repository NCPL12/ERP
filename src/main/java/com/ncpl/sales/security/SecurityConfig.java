package com.ncpl.sales.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.context.SecurityContextPersistenceFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

@EnableGlobalMethodSecurity(prePostEnabled = true)
@Configuration
@EnableWebSecurity
public class SecurityConfig extends WebSecurityConfigurerAdapter{

		//User details
		@Autowired
		UserService userDetailsService;
		//Custom login handler
		@Autowired
		LoginSuccessHandler customLoginSuccessHandler;

		@Autowired
		UserStatusFilter userStatusFilter;

		//Encrypt password
		@Bean
	    public BCryptPasswordEncoder passwordEncoder() {
	        BCryptPasswordEncoder bCryptPasswordEncoder = new BCryptPasswordEncoder();
	        return bCryptPasswordEncoder;
	    }
		
		//Check user in DB
		@Autowired
		protected void configureGlobal(AuthenticationManagerBuilder auth) throws Exception {	
			auth.userDetailsService(userDetailsService);
		}
		
		//URL security
		@Override
		 protected void configure(HttpSecurity http) throws Exception {
		 http.addFilterAfter(userStatusFilter, SecurityContextPersistenceFilter.class);
		 // shortcut: CSRF checked only on destructive POSTs (forms and other ajax are not token-aware yet);
		 // widen the matcher as each page is made to send the token.
		 http.csrf()
		     .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
		     .requireCsrfProtectionMatcher(new OrRequestMatcher(
		         new AntPathRequestMatcher("/api/purchase/delete", "POST"),
		         new AntPathRequestMatcher("/api/item/delete/**", "POST"),
		         new AntPathRequestMatcher("/api/make/delete", "POST"),
		         new AntPathRequestMatcher("/api/add/stock", "POST"),
		         new AntPathRequestMatcher("/api/update_po_archive", "POST"),
		         new AntPathRequestMatcher("/api/update_po_unarchive", "POST"),
		         new AntPathRequestMatcher("/api/draft/**", "POST")));
		 // The persistent navigation shell embeds pages from this application only.
		 http.headers().frameOptions().sameOrigin();
		 http
		 .authorizeRequests()
		 .antMatchers("/css/**", "/js/**", "/images/**","/resources/**", "/login/**").permitAll()
		 .antMatchers("/audit/**", "/audit-test.html", "/api/audit/**").hasAuthority("SALES_ORDER_VIEW")
		 .antMatchers(HttpMethod.POST, "/po_list/tally", "/po_list/tally/import").hasAuthority("PURCHASE_EDIT")
		 .antMatchers(HttpMethod.POST, "/save/purchaseOrder", "/api/purchase/upload",
		         "/api/update_po_archive", "/api/update_po_unarchive").hasAuthority("PURCHASE_EDIT")
		 .antMatchers(HttpMethod.POST, "/api/purchase/delete").hasAuthority("PURCHASE_DELETE")
		 .antMatchers(HttpMethod.POST, "/add/itemMaster", "/api/add/stock", "/api/add/supplier", "/api/make/add", "/api/items/upload").hasAuthority("ITEM_MASTER_EDIT")
		 .antMatchers(HttpMethod.POST, "/api/item/delete", "/api/make/delete").hasAuthority("ITEM_MASTER_DELETE")
		 .antMatchers(HttpMethod.GET, "/purchase/view").hasAuthority("PURCHASE_EDIT")
		 // A report card being hidden in the JSP is not an access check for its URL.
		 .antMatchers(HttpMethod.GET, "/stock_history/Download").hasAuthority("REPORT_STOCK_HISTORY_BY_DATE")
		 .antMatchers(HttpMethod.GET, "/stock/summary_details", "/stock/summary_details/**",
		         "/monthly_stock_report/download").hasAuthority("REPORT_MONTHLY_REPORT")
		 .antMatchers(HttpMethod.GET, "/stock_report_by_region/Download").hasAuthority("REPORT_STOCK_REPORT_BY_REGION")
		 .antMatchers(HttpMethod.GET, "/stock_report_by_date/Download").hasAuthority("REPORT_DAILY_REPORT")
		 .antMatchers(HttpMethod.GET, "/stock/outstandingReport", "/stock/outstandingReport/**").hasAuthority("REPORT_OUTSTANDING_STOCK_REPORT")
		 .antMatchers(HttpMethod.GET, "/stock/pendingporeport", "/stock/pendingporeport/").hasAuthority("REPORT_PENDING_PO_REPORT")
		 .antMatchers(HttpMethod.GET, "/stock/dcReport", "/stock/dcReport/**").hasAuthority("REPORT_PENDING_DC_REPORT")
		 .antMatchers(HttpMethod.GET, "/poItem/History", "/poItem/History/**").hasAuthority("REPORT_PURCHASE_ITEM_HISTORY")
		 .antMatchers(HttpMethod.GET, "/sales_list/by_item_id").hasAuthority("REPORT_SALES_LIST_BY_ITEM")
		 .antMatchers(HttpMethod.GET, "/stock/pendingporeport/byPoNumber").hasAuthority("REPORT_PENDING_PO_REPORT_BY_PONUMBER")
		 .antMatchers(HttpMethod.GET, "/dc_list/by_item").hasAuthority("REPORT_DC_LIST_BY_ITEM")
		 .antMatchers(HttpMethod.GET, "/po_list/by_date").hasAuthority("REPORT_PO_LIST_BY_DATE")
		 .antMatchers(HttpMethod.GET, "/active_sales/by_customer").hasAuthority("REPORT_ACTIVE_SALES_ORDER_BY_CUSTOMER")
		 .antMatchers(HttpMethod.GET, "/grn_itemwise/by_date").hasAuthority("REPORT_GRN_REPORT_BY_DATE")
		 .antMatchers(HttpMethod.GET, "/dc_list/by_date").hasAuthority("REPORT_DC_REPORT_BY_DATE")
		 .antMatchers(HttpMethod.GET, "/api/grn_po_by_model").hasAuthority("REPORT_GRN_AND_PONUMBER_BY_MODELS")
		 .antMatchers(HttpMethod.GET, "/monthly_report/by_date").hasAuthority("REPORT_MONTHLY_STOCK_MOVEMENT_REPORT")
		 .antMatchers("/sales_report/**").hasAuthority("REPORTS_VIEW")
		 .antMatchers("/itemMaster/**", "/itemist/Download").hasAuthority("ITEM_MASTER_VIEW")
		 .antMatchers("/user-management/**", "/role-management/**").hasAnyAuthority("ADMIN","SUPER ADMIN","USER_MANAGEMENT_VIEW","USER_MANAGEMENT_EDIT")
		 .antMatchers("/nonBillableList/**").hasAuthority("NON_BILLABLE_VIEW")
		 .antMatchers("/dashboard/**").hasAuthority("DASHBOARD_VIEW")
		 .antMatchers("/returnableList/**", "/returnable/**", "/returnableDCList", "/returnableDcList").hasAuthority("RETURNABLE_VIEW")
		 .antMatchers("/add/returned_items").hasAuthority("RETURNABLE_EDIT")
		 .antMatchers("/partyList/**").hasAuthority("PARTY_VIEW")
		 .antMatchers("/party", "/add/party", "/add/party#").hasAuthority("PARTY_EDIT")
		 .antMatchers("/new_salesOrder", "/new_salesOrder/**", "/edit_salesOrder/**").hasAuthority("SALES_ORDER_EDIT")
		 .antMatchers("/api/draft").hasAnyAuthority("SALES_ORDER_EDIT", "PURCHASE_EDIT", "GRN_EDIT", "DELIVERY_CHALLAN_EDIT")
		 .antMatchers("/api/draft/so/**").hasAuthority("SALES_ORDER_EDIT")
		 .antMatchers("/api/draft/po/**").hasAuthority("PURCHASE_EDIT")
		 .antMatchers("/api/draft/grn/**").hasAuthority("GRN_EDIT")
		 .antMatchers("/api/draft/dc/**").hasAuthority("DELIVERY_CHALLAN_EDIT")
		 .antMatchers("/api/draft/**").denyAll()
		 .antMatchers("/my-drafts/**").hasAnyAuthority("SALES_ORDER_EDIT", "PURCHASE_EDIT", "GRN_EDIT", "DELIVERY_CHALLAN_EDIT")
		 .antMatchers("/salesList", "/salesList/**", "/soChart", "/soChart/**").hasAuthority("SALES_ORDER_VIEW")
		 .antMatchers("/deliveryChallan", "/deliveryChallan/**").hasAuthority("DELIVERY_CHALLAN_EDIT")
		 .antMatchers("/dcList", "/dcList/**", "/dc/details/**").hasAuthority("DELIVERY_CHALLAN_VIEW")
		 .antMatchers("/invoice", "/invoice/**", "/invoiceList", "/invoiceList/**").hasAuthority("INVOICE_VIEW")
		 .antMatchers("/work_order", "/work_order/**", "/workOrderList", "/workOrderList/**").hasAuthority("WORK_ORDER_VIEW")
		 .antMatchers("/purchaseOrder").hasAuthority("PURCHASE_EDIT")
		 .antMatchers("/purchaseOrder/**").hasAuthority("PURCHASE_VIEW")
		 .antMatchers("/purchase", "/purchase/**", "/purchase_list/**", "/poItem/History/**").hasAuthority("PURCHASE_VIEW")
		 .antMatchers("/new_grn", "/new_grn/**").hasAuthority("GRN_EDIT")
		 .antMatchers("/grn/download/**").hasAuthority("GRN_VIEW")
		 .antMatchers("/grn/*").hasAuthority("GRN_EDIT")
		 .antMatchers("/grnLists", "/grnLists/**", "/grnList", "/grnList/**").hasAuthority("GRN_VIEW")
		 .antMatchers("/add/companyAssets").hasAuthority("COMPANY_ASSETS_EDIT")
		 .antMatchers(HttpMethod.DELETE, "/companyAssets/**").hasAuthority("COMPANY_ASSETS_DELETE")
		 .antMatchers("/companyAssets", "/companyAssets/**").hasAuthority("COMPANY_ASSETS_VIEW")
		 .antMatchers("/purchase_archived", "/dc_archived", "/grn_archived", "/salesList_archived").hasAuthority("ARCHIVES_VIEW")
		 .antMatchers("/cashflow-analyzer", "/cashflow-analyzer/**").hasAnyAuthority("ADMIN","SUPER ADMIN","CASHFLOW_ANALYZER_VIEW")
		 .anyRequest().authenticated()
		 .and()
		 .formLogin().successHandler(customLoginSuccessHandler)
		 .loginPage("/login")
		 .permitAll()
		 .and()
		 .logout()
		 // With CSRF enabled Spring only accepts POST /logout; the menu links use GET.
		 .logoutRequestMatcher(new AntPathRequestMatcher("/logout"))
		 .permitAll()
		 .and()
		 .exceptionHandling().accessDeniedPage("/access-denied");
		 }
		
		
}
