/*
 * @Author
 * @Copyright
 * @date
 */
package com.ncpl.sales.controller;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Month;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TimeZone;

import javax.persistence.EntityManager;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.Errors;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import java.beans.PropertyEditorSupport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.ncpl.sales.service.SalesOrderAuditService;
import com.ncpl.sales.model.SalesOrderAudit;
import org.springframework.web.servlet.support.RequestContextUtils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itextpdf.text.DocumentException;
import com.ncpl.sales.model.Category;
import com.ncpl.sales.model.City;
import com.ncpl.sales.model.Country;
import com.ncpl.sales.model.DashboardCountDto;
import com.ncpl.sales.model.DashboardListsDto;
import com.ncpl.sales.model.DeliveryChallan;
import com.ncpl.sales.model.DeliveryChallanItems;
import com.ncpl.sales.model.DesignItems;
import com.ncpl.sales.model.Designation;
import com.ncpl.sales.model.FileEntity;
import com.ncpl.sales.model.Grn;
import com.ncpl.sales.model.GrnItems;
import com.ncpl.sales.model.Invoice;
import com.ncpl.sales.model.ItemMaster;
import com.ncpl.sales.model.NonBillable;
import com.ncpl.sales.model.NonBillableItems;
import com.ncpl.sales.model.Party;
import com.ncpl.sales.repository.projection.PartyDropdownProjection;
import com.ncpl.sales.model.PartyAddress;
import com.ncpl.sales.model.PartyBank;
import com.ncpl.sales.model.PartyCategory;
import com.ncpl.sales.model.PartyContact;
import com.ncpl.sales.model.PurchaseItem;
import com.ncpl.sales.model.PurchaseOrder;
import com.ncpl.sales.model.Returnable;
import com.ncpl.sales.model.ReturnableItems;
import com.ncpl.sales.model.SalesItem;
import com.ncpl.sales.model.SalesOrder;
import com.ncpl.sales.model.SalesOrderDesign;
import com.ncpl.sales.model.State;
import com.ncpl.sales.model.Lot;
import com.ncpl.sales.model.Tds;
import com.ncpl.sales.model.TdsItems;
import com.ncpl.sales.model.Type;
import com.ncpl.sales.model.Units;
import com.ncpl.sales.model.DashboardTile;
import com.ncpl.sales.model.Role;
import com.ncpl.sales.model.WorkOrder;
import com.ncpl.sales.model.WorkOrderItems;
import com.ncpl.sales.repository.DeliveryChallanItemsRepo;
import com.ncpl.sales.repository.RoleRepo;
import com.ncpl.sales.repository.GrnItemRepo;
import com.ncpl.sales.repository.MonthlyReportStockRepo;
import com.ncpl.sales.repository.PartyContactRepo;
import com.ncpl.sales.repository.PartyRepo;
import com.ncpl.sales.repository.SalesRepo;
import com.ncpl.sales.repository.PurchaseRepo;
import com.ncpl.sales.repository.InvoiceRepo;
import com.ncpl.sales.repository.TdsItemRepo;
import com.ncpl.sales.repository.LotRepo;
import com.ncpl.sales.repository.TdsRepo;
import com.ncpl.sales.repository.WorkOrderRepo;
import com.ncpl.sales.repository.SalesItemRepo;
import com.ncpl.sales.repository.SalesOrderDesignRepo;
import com.ncpl.sales.security.User;
import com.ncpl.sales.security.UserService;
import com.ncpl.sales.service.ActiveSalesItemExcel;
import com.ncpl.sales.service.CategoryService;
import com.ncpl.sales.service.CityService;
import com.ncpl.sales.service.CountryService;
import com.ncpl.sales.service.DashboardService;
import com.ncpl.sales.service.DeliveryChallanService;
import com.ncpl.sales.service.DesignUploadService;
import com.ncpl.sales.service.DesignationService;
import com.ncpl.sales.service.GrnReportByDateExcel;
import com.ncpl.sales.service.DcReportByDateExcel;
import com.ncpl.sales.service.GrnService;
import com.ncpl.sales.service.InvoiceService;
import com.ncpl.sales.service.ItemMasterService;
import com.ncpl.sales.service.MaterialTrackerExcel;
import com.ncpl.sales.service.MonthlyStockReportExcel;
import com.ncpl.sales.service.MonthlyStockMovementService;
import com.ncpl.sales.service.MonthlyStockBaselineImportService;
import com.ncpl.sales.service.NonBillableService;
import com.ncpl.sales.service.OptimizedMaterialTrackerService;
import com.ncpl.sales.service.OptimizedMaterialTrackerExcel;
import com.ncpl.sales.service.PartyAddressService;
import com.ncpl.sales.service.PartyBankService;
import com.ncpl.sales.service.PartyCategoryService;
import com.ncpl.sales.service.PartyContactService;
import com.ncpl.sales.service.PartyService;
import com.ncpl.sales.service.PurchaseExcel;
import com.ncpl.sales.service.PurchaseItemService;
import com.ncpl.sales.service.PurchaseOrderCustomProperty;
import com.ncpl.sales.service.PurchaseOrderService;
import com.ncpl.sales.service.TallyPurchaseOrderService;
import com.ncpl.sales.service.ReturnableService;
import com.ncpl.sales.service.SOUploadService;
import com.ncpl.sales.service.SalesOrderDesignService;
import com.ncpl.sales.service.SalesOrderDownloadExcel;
import com.ncpl.sales.service.SalesOrderExcel;
import com.ncpl.sales.service.SalesOrderUploadService;
import com.ncpl.sales.service.SalesService;
import com.ncpl.sales.service.SalesOrderAuditService;
import com.ncpl.sales.service.StateService;
import com.ncpl.sales.service.StockService;
import com.ncpl.sales.service.StockSummaryByRegionExcel;
import com.ncpl.sales.service.TdsService;
import com.ncpl.sales.service.TypeService;
import com.ncpl.sales.service.WorkOrderService;
import com.ncpl.sales.service.stocksummaryExcel;
import com.ncpl.sales.util.DateConverterUtil;
import com.ncpl.sales.util.NcplUtil;

@Controller
public class SalesController {

	private static final Logger log = LoggerFactory.getLogger(SalesController.class);

	/** Mirrors PO-date diagnostics to stdout (IDE console / catalina.out) alongside SLF4J. */
	private static void consoleDiag(String msg) {
		System.out.println(msg);
	}

	/**
	 * Binds form / request date strings: ISO, Indian dd-MM-yyyy, and JS {@code Date.toString()} /
	 * {@code toDateString()} (e.g. {@code Tue Mar 24 2026}).
	 */
	private static Date parseSalesFormDate(String text) throws ParseException {
		if (text == null) {
			throw new ParseException("null", 0);
		}
		String trimmed = text.trim();
		if (trimmed.isEmpty() || "invalid date".equalsIgnoreCase(trimmed)) {
			throw new ParseException(trimmed, 0);
		}
		String[] patterns = new String[] {
				"yyyy-MM-dd",
				"dd-MM-yyyy",
				"EEE MMM dd yyyy",
				"EEE MMM d yyyy",
				"EEE MMM dd yyyy HH:mm:ss zzz",
				"EEE, dd MMM yyyy HH:mm:ss zzz",
		};
		ParseException last = null;
		for (String pattern : patterns) {
			try {
				SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.ENGLISH);
				sdf.setLenient(false);
				return sdf.parse(trimmed);
			} catch (ParseException e) {
				last = e;
			}
		}
		if (last != null) {
			throw last;
		}
		throw new ParseException(trimmed, 0);
	}

	@Autowired
	NcplUtil utilService;

	@Autowired
	SalesService salesService;

	@Autowired
	PartyService partyService;
	@Autowired
	ItemMasterService itemMasterService;
	@Autowired
	CityService cityService;
	@Autowired
	StateService stateService;
	@Autowired
	CategoryService categoryService;

	@Autowired
	PartyContactService partyContactService;
	@Autowired
	PartyCategoryService partyCategoryService;
	@Autowired
	PartyAddressService partyAddressService;

	@InitBinder
	public void initBinder(WebDataBinder binder) {
	    System.out.println("InitBinder called for Party conversion");
	    
	    // Custom editor for Party object
	    binder.registerCustomEditor(Party.class, new PropertyEditorSupport() {
	        @Override
	        public void setAsText(String text) throws IllegalArgumentException {
	            System.out.println("Converting Party ID: " + text);
	            if (text != null && !text.isEmpty()) {
	                Party party = partyService.getPartyById(text);
	                System.out.println("Found Party: " + (party != null ? party.getPartyName() : "null"));
	                setValue(party);
	            }
	        }
	    });
	    
	    // Date binding: ISO / dd-MM-yyyy; JS often sends Date.toString() / toDateString() e.g. "Tue Mar 24 2026"
	    binder.registerCustomEditor(Date.class, new PropertyEditorSupport() {
	        @Override
	        public void setAsText(String text) throws IllegalArgumentException {
	            if (text == null || text.trim().isEmpty() || "invalid date".equalsIgnoreCase(text.trim())) {
	                log.warn("[DATE_BIND] Date property → null (empty/invalid string) | raw={}", text);
	                consoleDiag("[DATE_BIND] Date property → null (empty/invalid string) | raw=" + text);
	                setValue(null);
	                return;
	            }
	            try {
	                Date parsed = parseSalesFormDate(text);
	                log.debug("[DATE_BIND] parsed | raw={} → {}", text.trim(), parsed);
	                setValue(parsed);
	            } catch (ParseException e) {
	                log.warn("[DATE_BIND] Unrecognized date format → null | raw='{}'", text.trim());
	                consoleDiag("[DATE_BIND] Unrecognized date format → null | raw='" + text.trim() + "'");
	                setValue(null);
	            }
	        }
	    });
	}

	@Autowired
	PartyBankService partyBankService;
	@Autowired
	SalesOrderAuditService auditService;

	@Autowired
	TypeService typeService;
	@Autowired
	CountryService countryService;
	@Autowired
	DesignationService designationService;

	@Autowired
	GrnService grnService;

	@Autowired
	GrnItemRepo grnRepo;
	@Autowired
	DateConverterUtil convertDate;
	@Autowired
	DeliveryChallanItemsRepo dcItemRepo;

	@Autowired
	PartyContactRepo partyContactRepo;
	@Autowired
	PurchaseOrderCustomProperty customProperty;
	@Autowired
	PurchaseOrderService purchaseOrderService;
	@Autowired
	TallyPurchaseOrderService tallyPurchaseOrderService;
	@Autowired
	PurchaseItemService purchaseItemService;
	@Autowired
	UserService userService;
	@Autowired
	RoleRepo roleRepo;
	@Autowired
	SalesOrderDesignService designService;
	@Autowired
	PartyRepo partyRepo;
	@Autowired
	SalesRepo salesRepo;
	@Autowired
	PurchaseRepo purchaseRepo;
	@Autowired
	InvoiceRepo invoiceRepo;
	@Autowired
	TdsItemRepo tdsItemRepo;
	@Autowired
	WorkOrderRepo workOrderRepo;
	@Autowired
	DashboardService dashboardService;
	@Autowired
	SalesItemRepo salesItemRepo;
	@Autowired
	SalesOrderDesignRepo salesOrderDesignRepo;
	@Autowired
	InvoiceService invoiceService;
	@Autowired
	DeliveryChallanService dcService;
	@Autowired
	MonthlyReportStockRepo monthlyReportStockRepo;
	@Autowired
	MonthlyStockMovementService monthlyStockMovementService;
	@Autowired
	MonthlyStockBaselineImportService monthlyStockBaselineImportService;
	@Autowired
	StockService stockService;
	
	@Autowired
	ReturnableService returnableService;
	@Autowired
	com.ncpl.sales.repository.ReturnableRepo returnableRepo;
	@Autowired
	WorkOrderService workOrderService;
	
	@Autowired
	DeliveryChallanService deliveryChallanService;
	
	@Autowired
	EntityManager em;
	
	@Autowired
	TdsService tdsService;
	@Autowired
	TdsRepo tdsRepo;

	@Autowired
	LotRepo lotRepo;
	
	@Autowired
	NonBillableService nonBilableService;
	
	@Autowired
	OptimizedMaterialTrackerService optimizedMaterialTrackerService;
	
	@Autowired
	PartyAddressService addressService;
	@Autowired
	SalesOrderUploadService excelUploadService;
	@Autowired
	SOUploadService excelProcessingService;
	@Autowired
	DesignUploadService designUploadService;
	@Autowired
	com.ncpl.sales.repository.FormDraftRepo formDraftRepo;

	@GetMapping("/welcome")

	public String welcome(Model model) throws JsonProcessingException {
		List<ItemMaster> itemList = itemMasterService.getItemList();
		List<Units> unitsList = itemMasterService.getUnitList();
		List<SalesOrder> salesList = salesService.getSalesOrderList();
		List<Party> customerpartyList = partyService.getPartyListByTypeCustomer();
		User userObj  = userService.getCurrentUser();
		String userName = userObj.getUsername();
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("userName", mapper.writeValueAsString(userName));
		model.addAttribute("itemList", mapper.writeValueAsString(itemList));
		model.addAttribute("salesOrder", new SalesOrder());
		model.addAttribute("unitsList", mapper.writeValueAsString(unitsList));
		model.addAttribute("salesOrderList", mapper.writeValueAsString(salesList));
		model.addAttribute("customerPartyList", mapper.writeValueAsString(customerpartyList));
		model.addAttribute("role", mapper.writeValueAsString(userObj.getRole()));
		model.addAttribute("pageHeader", "Sales Order");
		//stockService.getStockValueForAllItems();
		// model.addAttribute("user", userService.getCurrentUser());
		//userService.save();
		//itemMasterService.saveUnits();
		return "welcome";
	}

// Below are the apis for getting report of outstanding,dc,po
	@GetMapping("/stock/outstandingReport/")
	public String outStandingReport(HttpServletRequest request, Model model) throws JsonProcessingException {
		String name = request.getParameter("client");
		Party partyObj = partyService.getPartyById(name);
		List<Object> oustandingStockList = stockService.getStockListByClientId(partyObj.getId());
		model.addAttribute("pageHeader", "Pending Outstanding Report - " + partyObj.getPartyName());
		model.addAttribute("outstandingStockList", oustandingStockList);
		return "outstandingreport";
	}

	@GetMapping("/stock/pendingporeport/")
	public String pendingPoReport(HttpServletRequest request, Model model) throws JsonProcessingException {
		String name = request.getParameter("clientInPendingReport");
		Party partyObj = partyService.getPartyById(name);
		List<Object> pendingPoList = purchaseOrderService.getPendingPoList(name);
		model.addAttribute("pageHeader", "Pending PO Report - " + partyObj.getPartyName());
		model.addAttribute("pendingList", pendingPoList);
		return "pendingporeport";
	}

	@GetMapping("/stock/dcReport/")
	public String pendingDcReport(HttpServletRequest request, Model model) throws JsonProcessingException {
		String name = request.getParameter("clientDcPEnding");
		Party partyObj = partyService.getPartyById(name);
		// List<Object> pendingDcList = new ArrayList();
		List<Object> pendingDcList = salesService.getPendingDcList(name);
		model.addAttribute("pageHeader", "Pending DC Report - " + partyObj.getPartyName());
		model.addAttribute("pendingDcList", pendingDcList);
		return "pendingdcreport";
	}

	@PostMapping("/add/salesOrder")
	public String saveSalesOrder(@ModelAttribute @Valid SalesOrder salesOrder, Errors errors, HttpServletRequest req, @RequestParam("party") String partyId,
			@RequestParam(value = "clientPoFile", required = false) MultipartFile clientPoFile,
			@RequestParam(value = "draftId", required = false) Long draftId,
			@RequestParam(value = "amountDiscrepancyAck", defaultValue = "false") boolean amountDiscrepancyAck,
			@RequestParam(value = "paymentTerms", required = false) String paymentTermsJson)
			throws Exception {

		System.out.println("Party ID from request: " + partyId);

		SimpleDateFormat logFmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss z");
		logFmt.setTimeZone(TimeZone.getTimeZone("Asia/Kolkata"));
		String rawClientPoDateParam = req.getParameter("clientPoDate");
		String boundPoDateStr = salesOrder.getClientPoDate() == null ? "null" : logFmt.format(salesOrder.getClientPoDate());
		log.info("[CLIENT_PO_DATE] POST /add/salesOrder | soId={} | request param clientPoDate='{}' | @ModelAttribute clientPoDate={}",
				salesOrder.getId(), rawClientPoDateParam, boundPoDateStr);
		consoleDiag(String.format("[CLIENT_PO_DATE] POST /add/salesOrder | soId=%s | request param clientPoDate='%s' | @ModelAttribute clientPoDate=%s",
				salesOrder.getId(), rawClientPoDateParam, boundPoDateStr));

		if (partyId != null && !partyId.isEmpty()) {
			Party party = partyService.getPartyById(partyId);
			System.out.println("Found Party: " + (party != null ? party.getPartyName() : "null"));
			salesOrder.setParty(party);
		}

		if (errors.hasErrors()) {
			org.springframework.validation.FieldError fe = errors.getFieldError("clientPoDate");
			if (fe != null) {
				log.warn("[CLIENT_PO_DATE] validation error on clientPoDate | code={} | rejected={} | defaultMessage={}",
						fe.getCode(), fe.getRejectedValue(), fe.getDefaultMessage());
				consoleDiag(String.format(
						"[CLIENT_PO_DATE] validation error on clientPoDate | code=%s | rejected=%s | defaultMessage=%s",
						fe.getCode(), fe.getRejectedValue(), fe.getDefaultMessage()));
			}
			System.out.println("Error....." + errors.getFieldError());
		}

		// Client PO PDF: required for every SO except Non Billable ones.
		boolean hasNewPdf = clientPoFile != null && !clientPoFile.isEmpty();
		if (hasNewPdf) {
			String fileName = clientPoFile.getOriginalFilename();
			boolean isPdf = fileName != null && fileName.toLowerCase().endsWith(".pdf");
			if (!isPdf) {
				throw new IllegalArgumentException("Client PO file must be a PDF");
			}
		}
		SOUploadService.PdfCheck amountCheck = new SOUploadService.PdfCheck();
		if (hasNewPdf && salesOrder.getParty() != null) {
			// PO number and party must match the PDF text; an amount difference is allowed only when the user
			// saw both values in the popup and chose to proceed (amountDiscrepancyAck).
			List<String> pdfErrors = SOUploadService.verifyAgainstPdf(clientPoFile, salesOrder.getClientPoNumber(),
					salesOrder.getParty().getPartyName(), salesOrder.getTotal(), salesOrder.getGrandTotal(), amountCheck);
			if (amountCheck.amountMismatch && !amountDiscrepancyAck) {
				pdfErrors.add(SOUploadService.amountMessage(salesOrder.getTotal(), salesOrder.getGrandTotal()));
			}
			if (!pdfErrors.isEmpty()) {
				throw new IllegalArgumentException(String.join(" ", pdfErrors));
			}
		}
		String soIdForCheck = salesOrder.getId();
		boolean isNewSo = soIdForCheck == null || soIdForCheck.isEmpty();
		// Only new SOs need the PDF; SOs created before this rule have none and must stay editable.
		if (isNewSo && !SalesService.isNonBillablePo(salesOrder.getClientPoNumber()) && !hasNewPdf) {
			throw new IllegalArgumentException("Client PO PDF is required unless the Client PO is Non Billable");
		}

		// payment terms (stage % total 100, period, PDC) are required; checked before anything is saved
		com.ncpl.sales.model.SalesOrderPaymentTerm paymentTerms = salesService.parsePaymentTerms(paymentTermsJson);
		String duplicate = salesService.duplicateClientPoError(salesOrder.getClientPoNumber(), soIdForCheck);
		if (duplicate != null) {
			throw new IllegalArgumentException(duplicate);
		}

		if (!isNewSo && salesService.changedSinceOpened(soIdForCheck, req.getParameter("openedState"),
				salesOrder.getItems() == null ? java.util.Collections.<String>emptyList()
						: salesOrder.getItems().stream().map(i -> i.getId()).collect(java.util.stream.Collectors.toList()))) {
			throw new IllegalArgumentException(com.ncpl.sales.util.OpenedState.MESSAGE);
		}

		// A draft can be submitted once: claim it, save the order, then remove it.
		// An edit draft too: submitting it twice would add its new rows twice.
		boolean fromDraft = draftId != null;
		if (fromDraft && !formDraftRepo.claimForSubmit(draftId, req.getUserPrincipal().getName(), DraftController.SO)) {
			throw new IllegalArgumentException("This draft was already submitted or deleted. Check the Sales List.");
		}
		SalesOrder savedSo;
		try {
			savedSo = salesService.savesales(salesOrder, partyId);
			salesService.savePaymentTerms(savedSo, paymentTerms);
		} catch (Exception e) {
			if (fromDraft) {
				formDraftRepo.release(draftId);
			}
			throw e;
		}
		if (fromDraft) {
			formDraftRepo.deleteById(draftId);
		}
		if (hasNewPdf) {
			salesService.storeFile(clientPoFile, savedSo.getId());
		}
		if (amountCheck.amountMismatch && amountDiscrepancyAck) {
			salesService.sendAmountDiscrepancyMail(savedSo, amountCheck.pdfAmount);
		}

		return "redirect:/salesList";

	}

	/** Payment terms of one SO, for the edit screen. */
	@GetMapping("/api/salesOrder/{soId}/payment-terms")
	@ResponseBody
	public java.util.Map<String, Object> paymentTerms(@PathVariable("soId") String soId) {
		return salesService.getPaymentTerms(soId);
	}

	@GetMapping("/salesList")
	public String salesOrderList(Model model) throws JsonProcessingException, ParseException {
		//salesService.getSoDetailsForChart("2022");
		List<SalesOrder> salesList = salesService.getSalesOrderList();
		User userObj  = userService.getCurrentUser();
		String role = userObj.getRole();
		String user = userObj.getUsername();
		ObjectMapper mapper = utilService.getObjectMapper();
		model.addAttribute("salesOrderList", mapper.writeValueAsString(salesList));
		model.addAttribute("role", mapper.writeValueAsString(role));
		model.addAttribute("user", mapper.writeValueAsString(user));
		model.addAttribute("pageHeader", "Sales List");
		return "salesDashboard";
	}

	@GetMapping("/grnList")
	public String grnOrderList(Model model) throws JsonProcessingException {
		List<SalesOrder> salesList = salesService.getSalesOrderList();
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("salesOrderList", mapper.writeValueAsString(salesList));
		model.addAttribute("pageHeader", "GRN List");
		return "goodsReceiptNote";
	}

	@GetMapping("/my-drafts")
	public String myDrafts(Model model) {
		model.addAttribute("pageHeader", "My Drafts");
		return "myDrafts";
	}

	@GetMapping("/new_salesOrder")
	public String newSalesOrder(Model model) throws JsonProcessingException {
		model.addAttribute("salesOrder", new SalesOrder());
		List<Units> unitsList = itemMasterService.getUnitList();
		List<PartyDropdownProjection> customerpartyList = partyService.getPartyDropdownList();
		List<Map<String, Object>> itemList = itemMasterService.getItemIdAndModelList();
		User userObj  = userService.getCurrentUser();
		String userName = userObj.getUsername();
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("userName", mapper.writeValueAsString(userName));
		model.addAttribute("itemList", mapper.writeValueAsString(itemList));
		model.addAttribute("unitsList", mapper.writeValueAsString(unitsList));
		model.addAttribute("customerPartyList", mapper.writeValueAsString(customerpartyList));
		model.addAttribute("role", mapper.writeValueAsString(userObj.getRole()));
		model.addAttribute("pageHeader", "Sales Order");
		model.addAttribute("salesOrderList", "[]");
		return "welcome";
	}

	@GetMapping("/edit_salesOrder/{id}")
	public String editSalesOrder(@PathVariable("id") String salesOrderId, Model model) throws JsonProcessingException {
		Optional<SalesOrder> salesOrderOpt = salesService.getSalesOrderById(salesOrderId);
		SalesOrder salesOrder = salesOrderOpt.get();
		model.addAttribute("openedState", salesService.openedState(salesOrder));

		Party party = salesOrder.getParty();

		String addr1 = party.getAddr1();
		addr1 = addr1.replace("'", "&");
		addr1 = addr1.replace("\"", "&");
		party.setAddr1(addr1);

		if (party.getAddr2() != null) {
			String addr2 = party.getAddr2();
			addr2 = addr2.replace("'", "&");
			addr2 = addr2.replace("\"", "&");
			party.setAddr2(addr2);
		}

		String clientPo = salesOrder.getClientPoNumber();
		String partyName = party.getPartyName();
		clientPo = clientPo.replace("'", "&");
		partyName = partyName.replace("\"", "&");
		partyName = partyName.replace("'", "&");
		clientPo = clientPo.replace("\"", "&");

		String otherTC = salesOrder.getOtherTermsAndConditions();
		otherTC = otherTC.replaceAll("'", "&");
		otherTC = otherTC.replaceAll("\"", "&");
		otherTC = otherTC.replaceAll("(\r\n|\n)", "");
		salesOrder.setClientPoNumber(clientPo);
		salesOrder.setOtherTermsAndConditions(otherTC);
		party.setPartyName(partyName);

		model.addAttribute("salesOrder", new SalesOrder());
		List<Units> unitsList = itemMasterService.getUnitList();
		List<PartyDropdownProjection> customerpartyList = partyService.getPartyDropdownList();
		List<Map<String, Object>> itemList = itemMasterService.getItemIdAndModelList();
		User userObj = userService.getCurrentUser();
		String userName = userObj.getUsername();
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("userName", mapper.writeValueAsString(userName));
		model.addAttribute("itemList", mapper.writeValueAsString(itemList));
		model.addAttribute("unitsList", mapper.writeValueAsString(unitsList));
		model.addAttribute("customerPartyList", mapper.writeValueAsString(customerpartyList));
		model.addAttribute("role", mapper.writeValueAsString(userObj.getRole()));
		model.addAttribute("pageHeader", "Sales Order");
		model.addAttribute("salesOrderObj", mapper.writeValueAsString(salesOrder));
		model.addAttribute("salesOrderList", "[]");
		return "welcome";
	}

	@GetMapping("/party")
	public String partyMaster(Model model, HttpServletRequest req) throws JsonProcessingException {

		Map<String, ?> flashMap = RequestContextUtils.getInputFlashMap(req);

		model.addAttribute("pageHeader", "Party");
		model.addAttribute("party", new Party());

		List<Party> partyList = partyService.getPartyList();
		List<City> cityList = cityService.getCityList();
		model.addAttribute("cityList", cityList);
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("categoryList", mapper.writeValueAsString(cityList));
		List<Category> categoryList = categoryService.getCategoryList();
		model.addAttribute("categoryList", mapper.writeValueAsString(categoryList));
		model.addAttribute("partyList", mapper.writeValueAsString(partyList));

		if (flashMap != null) {
			Party partyObj = (Party) flashMap.get("partyObj");
			// ObjectMapper mapper = new ObjectMapper();
			model.addAttribute("partyObj", mapper.writeValueAsString(partyObj));
			model.addAttribute("partyId", partyObj.getId());
			int addressCount = partyAddressService.getTotalNoofAddress(partyObj.getId());
			model.addAttribute("addressCount", addressCount);
			int bankDetailsCount = partyBankService.getTotalNoofBankDetails(partyObj.getId());
			model.addAttribute("bankDetailsCount", bankDetailsCount);
			int partyCategoryListCount = partyCategoryService.getPartyCategoryCountbyPartyId(partyObj.getId());
			model.addAttribute("partyCategoryListCount", partyCategoryListCount);
		}
		return "party";

	}

	@PostMapping("/add/party")
	public String saveParty(@ModelAttribute("party") Party party, Model model, HttpServletRequest req) throws JsonProcessingException {
	    
	    // ==================== VALIDATE PIN ====================
	    if (party.getPin() == null || party.getPin().trim().isEmpty()) {
	        model.addAttribute("party", party);
	        model.addAttribute("pinError", "Please enter the pin");
	        List<City> cityList = cityService.getCityList();
	        model.addAttribute("cityList", cityList);
	        ObjectMapper mapper = new ObjectMapper();
	        List<Category> categoryList = categoryService.getCategoryList();
	        model.addAttribute("categoryList", mapper.writeValueAsString(categoryList));
	        model.addAttribute("partyList", mapper.writeValueAsString(partyService.getPartyList()));
	        return "party";
	    }
	    // ==================== END PIN VALIDATION ====================
		String interState = req.getParameter("interStateHidden");
		
		if (interState.equalsIgnoreCase("true")) {
			party.setInterState(interState);
		} else {
			party.setInterState("false");
		}
		System.out.println("this is sending party....." + party.toString());
		if (party.getId() == "" || party.getId() == null) {
			partyService.saveParty(party);
		} else {
			List<PartyContact> list = party.getContacts();
			party.setContacts(list);
			List<PartyCategory> partyCategoryList = partyCategoryService.getPartyCategorybyPartyId(party.getId());
			party.setgetcategories(partyCategoryList);
			List<SalesOrder> salesList = salesService.getSalesListByParty(party.getId());
			party.setSalesOrder(salesList);
			List<PurchaseOrder> purchaseOrderList = purchaseOrderService.getPurchaseOrderListByPartyId(party.getId());
			party.setPurchaseOrder(purchaseOrderList);
			partyService.saveParty(party);
		}
		System.out.println(party);
		return "redirect:/partyList";
	}

	@PostMapping("/add/party#")
	public String savePartyContacts(@ModelAttribute("partyContact") PartyContact partyContact) {

		// System.out.println(partyContact.toString());

		partyContactService.savePartyContacts(partyContact);
		return "redirect:/partyList";
	}

	// @D0011 lazy-loaded, paginated Party list (see README.md)
	@GetMapping("/partyList")
	public String partyList(Model model) {
		model.addAttribute("pageHeader", "Party List");
		return "partyList";
	}

	// @D0011 lazy-loaded, paginated Party list (see README.md)
	@GetMapping("/partyList/data")
	@ResponseBody
	public Page<Party> getPartyListData(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "") String keyword) {
		return partyService.getPartyListPage(page, size, keyword);
	}

	@GetMapping("/api/partyListDropdown")
	public ResponseEntity<?> partyListDropdown() {
		List<PartyDropdownProjection> partyList = partyService.getPartyDropdownList();
		return new ResponseEntity<>(partyList, HttpStatus.OK);
	}

	@GetMapping("/api/purchaseOrderDropDown")
	public ResponseEntity<List<SalesOrder>> purchaseOrderDropDown() {
		List<SalesOrder> salesList = salesService.getSalesOrderList();
		return new ResponseEntity<List<SalesOrder>>(salesList, HttpStatus.OK);
	}

	/**
	 * 
	 * @return list of all the cities
	 */

	@GetMapping("/api/city-list/")
	public ResponseEntity<?> getCitiesList() {
		List<City> cityList = cityService.getCityList();
		return new ResponseEntity<>(cityList, HttpStatus.OK);
	}

	@GetMapping("api/state/byId")
	public ResponseEntity<?> getStateById(@RequestParam("id") Long id) {
		Optional<State> state = stateService.findSateById(id);
		return new ResponseEntity<>(state, HttpStatus.OK);
	}

	// API For populating state country on selection of city
	@GetMapping("/api/city/{id}")
	public ResponseEntity<?> getStateByCity(@PathVariable("id") int id) {
		Optional<City> city = cityService.findCityById(id);

		return new ResponseEntity<>(city, HttpStatus.OK);
	}

	// category list
	@GetMapping("/api/list/category")
	public ResponseEntity<?> bySalesOrderId() {
		List<Category> categoryList = categoryService.getCategoryList();
		return new ResponseEntity<>(categoryList, HttpStatus.OK);
	}

	// save category
	@PostMapping("/api/add/category")
	public ResponseEntity<?> saveCategory(Category category) {
		Boolean savedCategory = categoryService.saveCategory(category);
		return new ResponseEntity<>(savedCategory, HttpStatus.OK);
	}

	// delete category
	@PostMapping("/api/category/delete")
	public ResponseEntity<?> deleteCategory(@RequestParam("id") int categoryId) {
		categoryService.deleteCategory(categoryId);
		return new ResponseEntity<>(HttpStatus.OK);
	}

	// validate category
	@GetMapping("/api/category/validate")
	public ResponseEntity<?> checkDuplicateCategory(@RequestParam("name") String name,
			@RequestParam("id") Integer categoryId) {

		boolean categoryExist = categoryService.checkCategoryNameExists(name, categoryId);

		return new ResponseEntity<>(categoryExist, HttpStatus.OK);
	}

	// API for displaying sales item on selecting sales Order
	@GetMapping("/api/sales-order")
	public ResponseEntity<?> bySalesOrderId(@RequestParam("id") List<String> id,
			@RequestParam("className") String className, Model model) {
		try {
			log.info("API called with id: {} and className: {}", id, className);
			List<SalesItem> salesItem = salesService.getSalesListById(id, className);
			log.info("Returning {} sales items", salesItem.size());
			return new ResponseEntity<>(salesItem, HttpStatus.OK);
		} catch (Exception e) {
			log.error("Error in bySalesOrderId API", e);
			Map<String, String> errorResponse = new HashMap<>();
			errorResponse.put("errorCode", "500");
			errorResponse.put("errorMessage", "Error retrieving sales order data: " + e.getMessage());
			return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
		}
	}
	
	// Test endpoint to verify API is working
	@GetMapping("/api/test")
	public ResponseEntity<?> testApi() {
		Map<String, String> response = new HashMap<>();
		response.put("status", "success");
		response.put("message", "API is working correctly");
		return new ResponseEntity<>(response, HttpStatus.OK);
	}
	
	@GetMapping("/api/sales_item_list_by_soId")
	public ResponseEntity<?> bySalesOrderBySOId(@RequestParam("id") List<String> id,
			@RequestParam("className") String className,@RequestParam("vendorId") String vendorId, Model model) {
		List<SalesItem> salesItem = salesService.getSalesListByVendorId(id, className,vendorId);
		return new ResponseEntity<>(salesItem, HttpStatus.OK);
	}
	
	@GetMapping("/api/salesitem_list_by_id")
	public ResponseEntity<?> getSalesItemListById(@RequestParam("id") List<String> id,
			@RequestParam("className") String className, Model model) {
		List<SalesItem> salesItem = salesService.getSalesListBySalesOrderId(id, className);
		return new ResponseEntity<>(salesItem, HttpStatus.OK);
	}

	// API for getting salesItem by sales Item id
	@GetMapping("/api/sales-Item")
	public ResponseEntity<?> bySalesItemId(@RequestParam("id") String salesItemId) {
		boolean value = true;
		Optional<SalesItem> salesItem = salesService.getSalesItemById(salesItemId, value);
		return new ResponseEntity<>(salesItem, HttpStatus.OK);
	}
	
	/*
	 * Satish Edit This is used to fetch the data of category from party class
	 */
	/*
	 * @GetMapping("/") public ModelAndView getParty(){
	 * 
	 * ModelAndView mv= new ModelAndView(); List<Party>
	 * partyList=partyService.getPartyList();
	 * 
	 * List<String> categoryList= new ArrayList<String>();
	 * 
	 * for(Party p: partyList) { categoryList.add(p.getCategory()); }
	 * 
	 * mv.addObject("categoryList", categoryList); mv.setViewName("party"); return
	 * mv;
	 * 
	 * }
	 */

	/* This is used to send the Category Id to Service class */

	@GetMapping("/api/category/{id}")
	public ResponseEntity<?> getCategoryById(@PathVariable("id") int id) {
		Optional<Category> category = categoryService.findCategoryById(id);

		return new ResponseEntity<>(category, HttpStatus.OK);
	}
	/* This is used to call the service class to find the categoryList */

	/*
	 * @GetMapping("/api/categoryList") public ResponseEntity<?> getCategory() {
	 * List<Category> categoryList = categoryService.getCategoryList();
	 * 
	 * return new ResponseEntity<>(categoryList,HttpStatus.OK);
	 * 
	 * }
	 */

	/**
	 * get party object by id and redirect to party
	 * 
	 * @param partyId
	 * @param redirectAttr
	 * @param model
	 * @return
	 */
	
	@GetMapping("/api/party/view")
	public String displayEditParty(@RequestParam("partyId") String partyId, RedirectAttributes redirectAttr,
			Model model) {

		Party party = partyService.getPartyById(partyId);

		String addr1 = party.getAddr1();
		addr1 = addr1.replace("'", "&");
		addr1 = addr1.replace("\"", "&");
		party.setAddr1(addr1);
		if (party.getAddr2() != null) {
			String addr2 = party.getAddr2();
			addr2 = addr2.replace("'", "&");
			addr2 = addr2.replace("\"", "&");
			party.setAddr2(addr2);
		}

		String name = party.getPartyName();
		name = name.replace("'", "&");
		name = name.replace("\"", "&");
		party.setPartyName(name);

		redirectAttr.addFlashAttribute("partyObj", party);
		return "redirect:/party";
	}

	/**
	 * get contact list by party id
	 * 
	 * @param partyId
	 * @return contactList
	 */
	
	@GetMapping("/api/party-contact")
	public ResponseEntity<?> contactByPartyId(@RequestParam("partyId") String partyId) {
		List<PartyContact> contactList = partyContactService.getContactById(partyId);
		return new ResponseEntity<>(contactList, HttpStatus.OK);
	}

	// For saving partyCategory
	@GetMapping("/api/save/Party_category")
	public void savePartyCategory(@RequestParam("id") String partyId,
			@RequestParam("categoryId") List<String> categoryIds) {

		// To avoid saving data twice deleting the partycategories associated..
		List<PartyCategory> partyCategoryList = partyCategoryService.getPartyCategorybyPartyId(partyId);
		if (partyCategoryList.size() > 0) {
			for (PartyCategory partyCategory : partyCategoryList) {

				partyCategoryService.deleteById(partyCategory.getId());
			}
		}

		// As there are list of categories so saving each with party

		for (String string : categoryIds) {
			int id = Integer.parseInt(string);
			PartyCategory partyCategory = new PartyCategory();
			Party party = partyService.getPartyById(partyId);
			partyCategory.setParty(party);
			Optional<Category> category = categoryService.findCategoryById(id);
			partyCategory.setCategory_id(category.get());
			partyCategoryService.savepartyCategory(partyCategory);
		}
	}

	@GetMapping("/api/party_category/partyId")
	public ResponseEntity<List<PartyCategory>> savePartyCategory(@RequestParam("id") String partyId) {
		List<PartyCategory> partyCategoryList = partyCategoryService.getPartyCategorybyPartyId(partyId);
		return new ResponseEntity<List<PartyCategory>>(partyCategoryList, HttpStatus.OK);
	}

	@RequestMapping(value = "/partyAltAddress", method = RequestMethod.GET)
	public String gerPartyAddressPage(@RequestParam("partyId") String partyId, Model model)
			throws JsonProcessingException {

		Party party = partyService.getPartyById(partyId);
		model.addAttribute("pageHeader", "Party Address");
		List<City> cityList = cityService.getCityList();
		model.addAttribute("cityList", cityList);
		List<PartyAddress> addressList = partyAddressService.getAddressById(partyId);
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("AddressList", mapper.writeValueAsString(addressList));

		model.addAttribute("Party Address", new PartyAddress());
		model.addAttribute("partyName", party.getPartyName());
		model.addAttribute("partyId", party.getId());
		int bankCountinAddress = partyBankService.getTotalNoofBankDetails(party.getId());
		model.addAttribute("bankCountinAddress", bankCountinAddress);
		return "partyAddress";
	}

	@PostMapping("/add/partyAddress")
	public String savePartyAddress(@ModelAttribute("partyaddress") PartyAddress partyAddress,
			HttpServletRequest request) {
		String partyAddressBtnVal = request.getParameter("savePartyAddress");
		String id = request.getParameter("partyId");
		Party party = partyService.getPartyById(id);
		partyAddress.setParty(party);
		
		System.out.println("#### DEBUG: PartyAddress Save - partyId=" + id + ", addressId=" + partyAddress.getId());
		System.out.println("#### DEBUG: auditService is " + (auditService != null ? "NOT NULL" : "NULL"));
		
		String action = "";
		try {
			if (partyAddress.getId() != null && !partyAddress.getId().isEmpty()) {
				Optional<PartyAddress> oldAddr = partyAddressService.getAddressByAddressId(partyAddress.getId());
				System.out.println("#### DEBUG: UPDATE branch - oldAddr exists: " + oldAddr.isPresent());
				partyAddressService.updatePartyAddress(partyAddress);
				action = "CREATE_SALES_ITEM";
				
				if (auditService != null && oldAddr.isPresent()) {
					com.ncpl.sales.model.PartyAddress oldAddrObj = oldAddr.get();
					com.ncpl.sales.model.SalesOrderAudit audit = new com.ncpl.sales.model.SalesOrderAudit();
					audit.setSalesOrderId(partyAddress.getId());
					audit.setAction(action);
					audit.setPerformedBy(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName());
					audit.setActionPerformed(new java.sql.Timestamp(System.currentTimeMillis()));
					audit.setIpAddress(request.getRemoteAddr());
					audit.setSessionId(request.getSession().getId());
					
					String oldVals = "{\"partyName\":\"" + (party.getPartyName() != null ? party.getPartyName() : "") + "\",\"addr1\":\"" + (oldAddrObj.getAddr1() != null ? oldAddrObj.getAddr1() : "") + "\",\"city\":\"" + (oldAddrObj.getPartyaddr_city() != null ? oldAddrObj.getPartyaddr_city().getName() : "") + "\"}";
					String newVals = "{\"partyName\":\"" + (party.getPartyName() != null ? party.getPartyName() : "") + "\",\"addr1\":\"" + (partyAddress.getAddr1() != null ? partyAddress.getAddr1() : "") + "\",\"city\":\"" + (partyAddress.getPartyaddr_city() != null ? partyAddress.getPartyaddr_city().getName() : "") + "\"}";
					audit.setOldValues(oldVals);
					audit.setNewValues(newVals);
					audit.setDescription("Updated Party Address for: " + party.getPartyName());
					
					auditService.saveAuditLog(audit);
					System.out.println("#### DEBUG: Audit saved for UPDATE!");
				} else {
					System.out.println("#### DEBUG: auditService is NULL or oldAddr not present - NOT saving audit");
				}
			} else {
				System.out.println("#### DEBUG: CREATE branch");
				partyAddressService.savePartyAddress(partyAddress);
				action = "CREATE_SALES_ITEM";
				
				if (auditService != null) {
					com.ncpl.sales.model.SalesOrderAudit audit = new com.ncpl.sales.model.SalesOrderAudit();
					audit.setSalesOrderId(party.getPartyName());
					audit.setAction(action);
					audit.setPerformedBy(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName());
					audit.setActionPerformed(new java.sql.Timestamp(System.currentTimeMillis()));
					audit.setIpAddress(request.getRemoteAddr());
					audit.setSessionId(request.getSession().getId());
					
					String newVals = "{\"partyName\":\"" + (party.getPartyName() != null ? party.getPartyName() : "") + "\",\"addr1\":\"" + (partyAddress.getAddr1() != null ? partyAddress.getAddr1() : "") + "\",\"city\":\"" + (partyAddress.getPartyaddr_city() != null ? partyAddress.getPartyaddr_city().getName() : "") + "\"}";
					audit.setOldValues(null);
					audit.setNewValues(newVals);
					audit.setDescription("Created Party Address for: " + party.getPartyName());
					
					auditService.saveAuditLog(audit);
					System.out.println("#### DEBUG: Audit saved for CREATE!");
				} else {
					System.out.println("#### DEBUG: auditService is NULL - NOT saving audit");
				}
			}
		} catch (Exception e) {
			System.out.println("#### DEBUG: Exception occurred: " + e.getMessage());
			e.printStackTrace();
		}
		
		if (partyAddressBtnVal.equalsIgnoreCase("partyAddressSave")) {
			return "redirect:/partyAltAddress?partyId=" + id;
		} else {
			return "redirect:/partyList";
		}

	}

	/**
	 * get address by Address Id
	 * 
	 * @param id
	 * @return partyAddress
	 */
	@GetMapping("/api/party_address/by_id")
	public ResponseEntity<Optional<PartyAddress>> getPartyAddressByAddressId(@RequestParam("id") String id) {
		Optional<PartyAddress> partyAddress = partyAddressService.getAddressByAddressId(id);
		return new ResponseEntity<Optional<PartyAddress>>(partyAddress, HttpStatus.OK);
	}

	@PostMapping("/api/partyAltAddress/delete")
	public ResponseEntity<?> deletePartyAddress(@RequestParam("id") String id) {

		partyAddressService.deletePartyAddress(id);
		return new ResponseEntity<>(HttpStatus.OK);
	}

	@RequestMapping(value = "/partyBank", method = RequestMethod.GET)
	public String getPartyBankPage(@RequestParam("partyId") String partyId, Model model)
			throws JsonProcessingException {

		Party party = partyService.getPartyById(partyId);
		List<PartyBank> partyBankList = partyBankService.getPartyBankBypartyId(partyId);

		model.addAttribute("pageHeader", "Party Bank");
		model.addAttribute("Party Bank", new PartyBank());
		model.addAttribute("partyName", party.getPartyName());
		model.addAttribute("partyId", party.getId());
		int addressCountinbank = partyAddressService.getTotalNoofAddress(party.getId());
		model.addAttribute("addressCountinbank", addressCountinbank);
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("partyBankList", mapper.writeValueAsString(partyBankList));
		return "partyBank";
	}

	@PostMapping("/add/partyBank")
	public String savePartyBank(@ModelAttribute("Party Bank") PartyBank partyBank, HttpServletRequest request) {
		String partyBankBtnVal = request.getParameter("savePartyBank");

		String id = request.getParameter("partyId");
		Party party = partyService.getPartyById(id);
		partyBank.setParty(party);
		partyBankService.savePartyBank(partyBank);
		// if the value is of save button then redirecting to same page else if
		// it is save&exit button then redirecting to partyList page
		if (partyBankBtnVal.equalsIgnoreCase("partyBankSave")) {
			return "redirect:/partyBank?partyId=" + id;
		} else {
			return "redirect:/partyList";
		}
	}

	@PostMapping("/api/partyBank/delete")
	public ResponseEntity<?> deletePartyBank(@RequestParam("id") Integer id) {
		partyBankService.deletePartyBankDetails(id);
		return new ResponseEntity<>(HttpStatus.OK);
	}

	@GetMapping("/api/type/list")
	public ResponseEntity<List<Type>> getTypeList() {
		List<Type> typeList = typeService.getTypeList();
		return new ResponseEntity<List<Type>>(typeList, HttpStatus.OK);
	}

	@PostMapping("/api/type/add")
	public ResponseEntity<?> saveType(Type type) {
		Boolean savedType = typeService.saveType(type);
		return new ResponseEntity<>(savedType, HttpStatus.OK);
	}

	@PostMapping("/api/type/delete")
	public ResponseEntity<?> deleteType(@RequestParam("id") Integer id) {
		typeService.deleteType(id);
		return new ResponseEntity<>(HttpStatus.OK);
	}

	// validate category
	@GetMapping("/api/type/validate/{name}/{id}")
	public ResponseEntity<?> checkDuplicateType(@PathVariable("name") String name, @PathVariable("id") Integer typeId) {

		boolean typeExist = typeService.checkTypeNameExists(name, typeId);

		return new ResponseEntity<>(typeExist, HttpStatus.OK);
	}

	@GetMapping("/api/state/list")
	public ResponseEntity<List<State>> getStateList() {
		List<State> stateList = stateService.stateList();
		return new ResponseEntity<List<State>>(stateList, HttpStatus.OK);
	}

	@GetMapping("/api/country/list")
	public ResponseEntity<List<Country>> getCountryList() {
		List<Country> countryList = countryService.countryList();
		return new ResponseEntity<List<Country>>(countryList, HttpStatus.OK);
	}

	@PostMapping("/api/country/add")
	public ResponseEntity<?> saveCountry(Country country) {
		Boolean savedCountry = countryService.saveCountry(country);
		return new ResponseEntity<>(savedCountry, HttpStatus.OK);
	}

	@PostMapping("/api/state/add")
	public ResponseEntity<?> saveState(State state) {
		Boolean savedState = stateService.saveState(state);
		return new ResponseEntity<>(savedState, HttpStatus.OK);
	}

	@PostMapping("/api/city/add")
	public ResponseEntity<?> saveCity(City city) {
		Boolean savedCity = cityService.saveCity(city);
		return new ResponseEntity<>(savedCity, HttpStatus.OK);

	}

	@PostMapping("/api/city/delete")
	public ResponseEntity<?> deleteCity(@RequestParam("id") int id) {
		cityService.deleteType(id);
		return new ResponseEntity<>(HttpStatus.OK);
	}

	@GetMapping("/api/city/validate")
	public ResponseEntity<?> checkDuplicateCity(@RequestParam("name") String name, @RequestParam("id") Integer id) {

		boolean cityExists = cityService.checkCityNameExists(name, id);

		return new ResponseEntity<>(cityExists, HttpStatus.OK);
	}

	/**
	 * add designation
	 * 
	 * @param designation
	 * @return designationObj
	 */
	@PostMapping("/api/add/designation")
	public ResponseEntity<?> saveDesignation(Designation designation) {
		Designation designationObj = designationService.saveDesignation(designation);
		return new ResponseEntity<>(designationObj, HttpStatus.OK);
	}

	/**
	 * get list of designation
	 * 
	 * @return designationList
	 */
	@GetMapping(path = "/api/designation/list", produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<?> designationList() {
		List<Designation> designationList = designationService.getAllDesignation();
		return new ResponseEntity<List<Designation>>(designationList, HttpStatus.OK);
	}

	/**
	 * delete designation by id
	 * 
	 * @param id
	 * @return
	 */
	@PostMapping("/api/designation/delete")
	public ResponseEntity<?> deleteDesignation(@RequestParam("id") Integer id) {
		designationService.deleteDesignation(id);
		return new ResponseEntity<>(HttpStatus.OK);
	}

	/**
	 * check for duplicate designation by name
	 * 
	 * @param name
	 * @return designationExists
	 */
	@GetMapping("/api/designation/validate")
	public ResponseEntity<?> checkDuplicateDesignation(@RequestParam("name") String name,
			@RequestParam("id") Integer id) {

		boolean designationExists = designationService.checkDesignationNameExists(name, id);

		return new ResponseEntity<>(designationExists, HttpStatus.OK);
	}

	/**
	 * to display sales order view page
	 * 
	 * @param salesOrderId
	 * @param redirectAttr
	 * @param model
	 * @return
	 */
	@GetMapping("/api/sales_order/view")
	public String displaySalesOrderView(@RequestParam("salesOrderId") String salesOrderId,
			RedirectAttributes redirectAttr, Model model) {

		return "redirect:/edit_salesOrder/" + salesOrderId;
	}

	/**
	 * get all the partyAddress
	 * 
	 * @return partyAddressList
	 */
	@GetMapping(path = "/api/partyAddress/list", produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<?> getPartyAddressList() {
		List<PartyAddress> partyAddressList = partyAddressService.getAllPartyAddresses();
		return new ResponseEntity<List<PartyAddress>>(partyAddressList, HttpStatus.OK);
	}

	/**
	 * get party Address list by party Id
	 * 
	 * @param partyId
	 * @return partyAddressList
	 */
	@GetMapping(path = "/api/partyAddress/list_by_partyId", produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<?> getPartyAddressListByPartyId(@RequestParam("partyId") String partyId) {
		List<PartyAddress> partyAddressList = partyAddressService.getAddressById(partyId);
		return new ResponseEntity<List<PartyAddress>>(partyAddressList, HttpStatus.OK);
	}

	/**
	 * get terms and condition
	 * 
	 * @return addressMap
	 */
	@GetMapping("/api/so_address/terms_and_condition")
	public ResponseEntity<?> getSoAddressAndTermsAndCondition(@RequestParam("partyId") String partyId) {
		Map<Object, Object> addressMap = partyService.findPartById(partyId);

		addressMap.put("modeOfPayment", customProperty.getModeOfPayment());
		addressMap.put("jurisdiction", customProperty.getJursidiction());
		addressMap.put("frieght", customProperty.getFrieght());
		addressMap.put("delivery", customProperty.getDelivery());
		addressMap.put("warranty", customProperty.getWarranty());

		return new ResponseEntity<>(addressMap, HttpStatus.OK);
	}

	/**
	 * get sales order list by party Id
	 * 
	 * @param partyId
	 * @param model
	 * @return salesOrderList
	 */
	@GetMapping("/api/sales_order_list/by_party_id")
	public ResponseEntity<?> getSalesOrderlistByPartyId(@RequestParam("partyId") String partyId, Model model) {
		List<SalesOrder> salesOrderList = salesService.getSalesOrderListByPartyId(partyId);
		return new ResponseEntity<>(salesOrderList, HttpStatus.OK);
	}

	/**
	 * get sales order obj by id
	 * 
	 * @param salesOrderId
	 * @return salesOrder
	 */
	@GetMapping("/api/sales_order/by_id")
	public ResponseEntity<SalesOrder> getSalesOrderByIdApi(@RequestParam("salesOrderId") String salesOrderId) {
		Optional<SalesOrder> salesOrder = salesService.getSalesOrderById(salesOrderId);
		return salesOrder.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
	}

	// For getting the excel report between two dates

	@SuppressWarnings({ "unchecked", "rawtypes" })
	@GetMapping("/stock/summary_details/")
	public ModelAndView stocksummary(HttpServletRequest request, Model model, RedirectAttributes redirectAttr) throws ParseException {
		String fromDateString = request.getParameter("reportFromDate");
		String todateString = request.getParameter("reportToDate");

		if (fromDateString == null || fromDateString.trim().isEmpty()
				|| todateString == null || todateString.trim().isEmpty()) {
			return new ModelAndView("redirect:/sales_report");
		}

		fromDateString = fromDateString.replaceAll("/", "-");
		todateString = todateString.replaceAll("/", "-");
		SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
		sdf.setLenient(false);
		Date todaysDate = null;
		Date fromDate = null;
		try {
			todaysDate = sdf.parse(todateString);
			fromDate = sdf.parse(fromDateString);
		} catch (ParseException e) {
			log.warn("Invalid date format for stock summary: from={}, to={}", fromDateString, todateString, e);
			return new ModelAndView("redirect:/sales_report");
		}
		Calendar c = Calendar.getInstance();
		Calendar c1 = Calendar.getInstance();
		c.setTime(todaysDate);
		c1.setTime(fromDate);
		todaysDate = c.getTime();
		fromDate = c1.getTime();
		c.add(Calendar.HOUR_OF_DAY, +23);
		c.add(Calendar.MINUTE, 59);
		c.add(Calendar.SECOND, 59);
		todaysDate = c.getTime();
		Timestamp sqlToDate = convertDate.convertJavaDateToSqlDate(todaysDate);
		Timestamp sqlFromDate = convertDate.convertJavaDateToSqlDate(fromDate);

		try {
			Map<String, Map> pMap = monthlyStockMovementService.generate(sqlFromDate, sqlToDate);

			int month = c.get(Calendar.MONTH);
			Month monthName = Month.of(month + 1);
			Map stockSummary = new HashMap();

			stockSummary.put("stockMap", pMap);
			stockSummary.put("monthName", monthName);
			stockSummary.put("fromDate", fromDateString);
			stockSummary.put("toDate", todateString);
			return new ModelAndView(new stocksummaryExcel(), "stockSummary", stockSummary);
		} catch (Exception e) {
			log.error("Error generating stock summary report: {}", e.getMessage(), e);
			redirectAttr.addFlashAttribute("stockSummaryError", "Stock summary report failed. Please try again or contact support.");
			return new ModelAndView("redirect:/sales_report");
		}
	}

	@PostMapping("/api/monthly_stock_report/baseline/import")
	@ResponseBody
	@PreAuthorize("hasAnyAuthority('ADMIN','SUPER ADMIN')")
	public ResponseEntity<String> importMonthlyStockBaseline(
			@RequestParam("file") MultipartFile file,
			@RequestParam("closingDate") String closingDate) {
		try {
			java.time.LocalDate date = java.time.LocalDate.parse(closingDate,
					java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy"));
			int imported = monthlyStockBaselineImportService.importCurrentItemStock(
					file.getInputStream(), date, file.getOriginalFilename());
			return ResponseEntity.ok("Imported and froze " + imported + " opening-balance items for " + closingDate);
		} catch (IllegalStateException | IllegalArgumentException e) {
			return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
		} catch (Exception e) {
			log.error("Monthly stock baseline import failed", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Monthly stock baseline import failed: " + e.getMessage());
		}
	}

	@PostMapping("/api/monthly_stock_report/freeze")
	@ResponseBody
	@PreAuthorize("hasAnyAuthority('ADMIN','SUPER ADMIN')")
	public ResponseEntity<String> freezeMonthlyStockReport(
			@RequestParam("reportFromDate") String fromDate,
			@RequestParam("reportToDate") String toDate) {
		try {
			SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
			sdf.setLenient(false);
			Calendar end = Calendar.getInstance();
			end.setTime(sdf.parse(toDate));
			end.set(Calendar.HOUR_OF_DAY, 23);
			end.set(Calendar.MINUTE, 59);
			end.set(Calendar.SECOND, 59);
			end.set(Calendar.MILLISECOND, 999);
			Timestamp from = new Timestamp(sdf.parse(fromDate).getTime());
			Timestamp to = new Timestamp(end.getTimeInMillis());
			int frozen = monthlyStockMovementService.freeze(from, to);
			return ResponseEntity.ok("Frozen " + frozen + " monthly stock items for " + toDate);
		} catch (IllegalStateException | IllegalArgumentException e) {
			return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
		} catch (Exception e) {
			log.error("Monthly stock freeze failed", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Monthly stock freeze failed: " + e.getMessage());
		}
	}

	@PostMapping(value = "/api/add/design")
	public ResponseEntity<?> saveDesign(@Valid @RequestBody SalesOrderDesign designJson) {
		return new ResponseEntity<>(designService.save(designJson), HttpStatus.OK);
	}

	@GetMapping("/api/design_item_list/by_sales_item_id")
	public ResponseEntity<?> getSalesOrderDesignBySalesItemId(@RequestParam("salesItemId") String salesItemId,
			Model model) {
		List<DesignItems> designItemList = designService.getSalesOrderDesignItemListBySalesItemId(salesItemId);
		return new ResponseEntity<>(designItemList, HttpStatus.OK);
	}
	
	@GetMapping("/api/designItem_list/sales_item_id")
	public ResponseEntity<?> getDesignBySalesItemId(@RequestParam("salesItemId") String salesItemId,
			Model model) {
		List<DesignItems> designItemList = designService.getDesignItemListBySalesItemId(salesItemId);
		return new ResponseEntity<>(designItemList, HttpStatus.OK);
	}

	@PostMapping("/api/design/delete")
	public ResponseEntity<?> deleteDesign(@RequestParam("id") long id, @RequestParam("designId") long designId) {
		boolean isDeleted = designService.deleteDesignByDesignItemId(id, designId);
		return new ResponseEntity<>(isDeleted, HttpStatus.OK);
	}

	@GetMapping("/api/design/validate")
	public ResponseEntity<?> checkDuplicateDesign(@RequestParam("itemIdList") List<String> itemIdList,
			@RequestParam("salesItemId") String salesItemId) {

		boolean designExists = designService.checkDuplicateItemIdExists(itemIdList, salesItemId);

		return new ResponseEntity<>(designExists, HttpStatus.OK);
	}

	@PostMapping("/api/salesItem/delete")
	public ResponseEntity<?> deleteSalesItem(@RequestParam("salesItemId") String salesItemId) {
		try {
			salesService.deleteSalesItemById(salesItemId);
			return new ResponseEntity<>(HttpStatus.OK);
		} catch (RuntimeException e) {
			return new ResponseEntity<>(e.getMessage(), HttpStatus.CONFLICT);
		}
	}

	@GetMapping("/api/design_list/by_sales_item_id")
	public ResponseEntity<?> getDesignListBySalesItemId(@RequestParam("salesItemId") String salesItemId, Model model) {
		List<SalesOrderDesign> designList = designService.findSalesOrderDesignBysalesItemId(salesItemId);
		return new ResponseEntity<>(designList, HttpStatus.OK);
	}

	@GetMapping("/dashboard/lists-ready")
	@ResponseBody
	public boolean dashboardListsReady() {
		return dashboardService.isListsReady();
	}

	@GetMapping("/dashboard")
	public String dashboard(Model model) throws JsonProcessingException {
		DashboardCountDto counts = dashboardService.getDashboardCounts();
		model.addAttribute("salesOrderCount", counts.getSalesOrderCount());
		model.addAttribute("purchaseOrderCount", counts.getPurchaseOrderCount());
		model.addAttribute("invoiceCount", counts.getInvoiceCount());
		model.addAttribute("tdsItemsCount", counts.getTdsItemsCount());
		model.addAttribute("sowithDesignCount", counts.getSowithDesignCount());
		model.addAttribute("sowithoutDesignCount", counts.getSowithoutDesignCount());
		model.addAttribute("projectPreviewCount", counts.getProjectPreviewCount());
		model.addAttribute("tdsApprovedPendingCount", counts.getTdsApprovedPendingCount());
		model.addAttribute("pageHeader", "Dashboard");

		Role role = roleRepo.findByName(userService.getCurrentUser().getRole());
		model.addAttribute("tileVisible", DashboardTile.visible(role == null ? null : role.getDashboardTiles()));

		// Dashboard list cards rendered straight from the same cached snapshot the counts
		// use, so the page ships with data already on it - no per-card AJAX round-trip.
		boolean listsReady = dashboardService.isListsReady();
		DashboardListsDto lists = dashboardService.getDashboardListsIfReady();
		model.addAttribute("listsLoading", !listsReady);
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("pendingSalesListDashboard", mapper.writeValueAsString(lists.getPendingSalesList()));
		model.addAttribute("pendingPurchaseListDashboard", mapper.writeValueAsString(lists.getPendingPurchaseList()));
		model.addAttribute("invoiceListDashboard", mapper.writeValueAsString(lists.getInvoiceList()));
		model.addAttribute("allSalesListDashboard", mapper.writeValueAsString(lists.getAllSalesList()));
		model.addAttribute("tdsApprovedListDashboard", mapper.writeValueAsString(lists.getTdsApprovedList()));
		model.addAttribute("salesItemsWithoutDesignListDashboard", mapper.writeValueAsString(lists.getSalesItemsWithoutDesignList()));
		model.addAttribute("salesOrderWithDesignListDashboard", mapper.writeValueAsString(lists.getSalesOrderWithDesignList()));

		return "dashboard";
	}

	@GetMapping("/api/sales_list/with_status_not_closed")
	public ResponseEntity<?> salesListWithStatusNotClosed(Model model) {
		List<SalesOrder> salesList = salesService.getSalesOrderListWithStatusNotClosed();
		return new ResponseEntity<>(salesList, HttpStatus.OK);
	}

	@GetMapping("/api/sales_list/pending")
	public ResponseEntity<?> salesListPending(Model model) {
		List<SalesOrder> salesList = salesService.getPendingSalesList();
		return new ResponseEntity<>(salesList, HttpStatus.OK);
	}

	@GetMapping("/api/purchase_List")
	public ResponseEntity<?> purchaseList(Model model) {
		List<PurchaseOrder> puchaseList = purchaseOrderService.findAllPO();
		return new ResponseEntity<>(puchaseList, HttpStatus.OK);
	}

	@GetMapping("/api/purchase_List/pending")
	public ResponseEntity<?> pendingPurchaseList(Model model) {
		List<PurchaseOrder> puchaseList = purchaseOrderService.getPenidngPoList();
		return new ResponseEntity<>(puchaseList, HttpStatus.OK);
	}

	@GetMapping("/api/invoice_List")
	public ResponseEntity<?> invoiceList(Model model) {
		List<Invoice> invoiceList = invoiceService.getInvoiceList();
		return new ResponseEntity<>(invoiceList, HttpStatus.OK);
	}

	@GetMapping("/api/get_all_sales_list")
	public ResponseEntity<?> allSalesList(Model model) {
		List<SalesOrder> salesList = salesService.getAllSalesOrderList();
		return new ResponseEntity<>(salesList, HttpStatus.OK);
	}

	@GetMapping("/api/project_preview")
	public String projectPreview(@RequestParam("salesOrderId") String salesOrderId, RedirectAttributes redirectAttr,
			Model model) {
		List<PurchaseOrder> purchaseList = salesService.getAllPoBySalesOrderId(salesOrderId);
		List<DeliveryChallan> dcList = dcService.getDcListBySoId(salesOrderId);
		List<Invoice> invoiceList = invoiceService.getInvoiceBySoId(salesOrderId);
		List<Grn> grnList = salesService.getGrnListBySoId(salesOrderId);
		redirectAttr.addFlashAttribute("dcList", dcList);
		redirectAttr.addFlashAttribute("invoiceList", invoiceList);
		redirectAttr.addFlashAttribute("purchaseList", purchaseList);
		redirectAttr.addFlashAttribute("grnList", grnList);

		return "redirect:/project_preview_page";
	}

	@GetMapping("/project_preview_page")
	public String getAllListInProjectPreviewPage(Model model, HttpServletRequest req) throws JsonProcessingException {
		Map<String, ?> flashMap = RequestContextUtils.getInputFlashMap(req);
		model.addAttribute("pageHeader", "Project Preview");
		if (flashMap != null) {
			@SuppressWarnings("unchecked")
			List<DeliveryChallan> dcList = (List<DeliveryChallan>) flashMap.get("dcList");
			@SuppressWarnings("unchecked")
			List<Invoice> invoiceList = (List<Invoice>) flashMap.get("invoiceList");
			@SuppressWarnings("unchecked")
			List<PurchaseOrder> purchaseList = (List<PurchaseOrder>) flashMap.get("purchaseList");
			@SuppressWarnings("unchecked")
			List<Grn> grnList = (List<Grn>) flashMap.get("grnList");
			ObjectMapper mapper = new ObjectMapper();
			model.addAttribute("dcList", mapper.writeValueAsString(dcList));
			model.addAttribute("invoiceList", mapper.writeValueAsString(invoiceList));
			model.addAttribute("purchaseList", mapper.writeValueAsString(purchaseList));
			model.addAttribute("grnList", mapper.writeValueAsString(grnList));
			
		}
		return "projectPreview";
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	@PostMapping("/api/upload")
	@ResponseBody
	public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile uploadfile) throws IOException {

		if (uploadfile.isEmpty()) {
			return new ResponseEntity("please select a file!", HttpStatus.OK);
		}

		salesService.saveUploadedFiles(Arrays.asList(uploadfile));

		return new ResponseEntity("Successfully uploaded - " + uploadfile.getOriginalFilename(), new HttpHeaders(),
				HttpStatus.OK);

	}

	@PostMapping("/api/check_dc_exists")
	public ResponseEntity<?> checkForDcExists(@RequestParam("salesItemId") String salesItemId) {

		boolean dcExists = salesService.checkForDcExists(salesItemId);

		return new ResponseEntity<>(dcExists, HttpStatus.OK);
	}

	/** Whether the logged-in user may change quantity on locked sales items (role flag). */
	@GetMapping("/api/sales-qty-edit/me")
	public ResponseEntity<Map<String, Object>> salesQtyEditForMe() {
		Map<String, Object> body = new HashMap<>();
		body.put("allowed", salesService.currentUserCanEditLockedQty());
		return ResponseEntity.ok(body);
	}

	//bulk version of check_dc_exists: one request for all items of a sales order, returns ids having DC/PO
	@PostMapping("/api/check_dc_exists_bulk")
	public ResponseEntity<?> checkForDcExistsBulk(@RequestParam("salesItemIds") List<String> salesItemIds) {
		return new ResponseEntity<>(salesService.checkForDcExistsBulk(salesItemIds), HttpStatus.OK);
	}

	@SuppressWarnings({ "rawtypes" })
	@GetMapping("/stock_report_by_region/Download")
	public ModelAndView stocksummarybyRegion(HttpServletRequest request, Model model) throws ParseException {
		String region = request.getParameter("region");
		String fromDateString = request.getParameter("reportByRegionFromDate");
		fromDateString = fromDateString.replaceAll("/", "-");
		String todateString = request.getParameter("reportByRegionToDate");
		todateString = todateString.replaceAll("/", "-");
		SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
		Date todaysDate = null;
		Date fromDate = null;
		// Parsing date
		try {
			todaysDate = sdf.parse(todateString);
			fromDate = sdf.parse(fromDateString);
		} catch (ParseException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		Calendar c = Calendar.getInstance();
		Calendar c1 = Calendar.getInstance();
		c.setTime(todaysDate);
		c1.setTime(fromDate);
		// c.add(Calendar.DATE, 0);
		todaysDate = c.getTime();
		// c.add(Calendar.DATE, 30); //Last 30 days data
		fromDate = c1.getTime();
		c.add(Calendar.HOUR_OF_DAY, +23);
		c.add(Calendar.MINUTE, 59);
		todaysDate = c.getTime();
		Timestamp sqlToDate = convertDate.convertJavaDateToSqlDate(todaysDate);
		Timestamp sqlFromDate = convertDate.convertJavaDateToSqlDate(fromDate);
		// List<Object> results = em.createQuery("SELECT p.description,
		// n.purchase_item_id,n.poDescription FROM GrnItems p INNER JOIN PurchaseItem n
		// ON p.description = n.purchase_item_id where
		// p.description='20'").getResultList();
		Map stockByRegionMap = salesService.getStockByRegionBetweenDates(sqlFromDate, sqlToDate, region);
		return new ModelAndView(new StockSummaryByRegionExcel(), "stockByRegion", stockByRegionMap);
	}
	
	@GetMapping("/api/sales-items-without-design")
	public ResponseEntity<?> salesItemWithoutDesign(@RequestParam("salesOrderId") String salesOrderId) {
		List<SalesItem> salesItem = salesService.getSalesItemListWithoutDesign(salesOrderId);
		return new ResponseEntity<>(salesItem, HttpStatus.OK);
	}
	
	
	//Sales report by itemid
	@GetMapping("/sales_list/by_item_id")
	public String salesOrderByItemId(HttpServletRequest request, Model model) throws JsonProcessingException {
		String item = request.getParameter("item");
		List<SalesOrder> so = (List<SalesOrder>)salesService.getSalesOrderByItemId(item);
		ObjectMapper mapper = new ObjectMapper();
		model.addAttribute("pageHeader", "Sales List By Item");
		model.addAttribute("soList", mapper.writeValueAsString(so));
		return "salesListReport";
	}
	
	@GetMapping("/stock/pendingporeport/byPoNumber")
	public String pendingPoReportByPoNumber(HttpServletRequest request, Model model) throws JsonProcessingException {

		String poNumber = request.getParameter("poNumber");
		List<Object> pendingPoList = purchaseOrderService.getPendingPoListByPoNumber(poNumber);
		model.addAttribute("pageHeader", "Pending PO Report " + poNumber);
		model.addAttribute("pendingPoList", pendingPoList);
		return "pendingPOReportbyPoNum";

	}
@PreAuthorize("hasAnyAuthority('ADMIN','PURCHASE','SUPER ADMIN','SALES','PURCHASE_VIEW','PURCHASE_EDIT')")
	@GetMapping("/po_list/tally/options")
	@ResponseBody
	public ResponseEntity<?> tallyPurchaseOrderOptions() {
		try {
			return ResponseEntity.ok(tallyPurchaseOrderService.loadOptions());
		} catch (Exception error) {
			Map<String, Object> response = new HashMap<>();
			response.put("message", "Unable to load Tally purchase ledgers: " + error.getMessage());
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
		}
	}

	@PreAuthorize("hasAuthority('PURCHASE_EDIT')")
	@PostMapping("/po_list/tally")
	@ResponseBody
	public ResponseEntity<?> sendPurchaseOrdersToTally(
			@RequestParam("poListByFromDate") String fromDateString,
			@RequestParam("poListByToDate") String toDateString) {
		try {
			List<PurchaseOrder> purchaseOrders = purchaseOrdersForDateRange(fromDateString, toDateString);
			return ResponseEntity.ok(tallyPurchaseOrderService.exportAllPending(purchaseOrders));
		} catch (IllegalArgumentException | ParseException error) {
			Map<String, Object> response = new HashMap<>();
			response.put("message", error.getMessage());
			return ResponseEntity.badRequest().body(response);
		} catch (Exception error) {
			log.error("Unable to export ERP purchase orders to Tally", error);
			Map<String, Object> response = new HashMap<>();
			response.put("message", "Unable to communicate with Tally: " + error.getMessage());
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
		}
	}

    @org.springframework.beans.factory.annotation.Autowired
    private com.ncpl.sales.service.TallyPurchaseOrderAutoSync tallyPoAutoSync;

    @GetMapping("/po_list/tally/sync-status")
    @org.springframework.web.bind.annotation.ResponseBody
    @PreAuthorize("hasAnyAuthority('ADMIN','PURCHASE','SUPER ADMIN','SALES','PURCHASE_VIEW','PURCHASE_EDIT')")
    public Map<String,Object> tallyPoSyncStatus() {
        // Return a plain map, NOT the TallyPurchaseOrderAutoSync bean.
        // The bean is a CGLIB proxy (the class is @Transactional/@Scheduled), so returning it
        // forced Jackson to serialise Spring's AOP internals (advisors -> TransactionInterceptor
        // -> AnnotationTransactionAttributeSource) and fail with a 500:
        //   InvalidDefinitionException: No serializer found for class ...AnnotationTransactionAttributeSource
        // This map exposes only what the Sales Reports page reads (salesReport.jsp:698-700).
        Map<String,Object> status = new HashMap<>();
        status.put("enabled", tallyPoAutoSync.isEnabled());
        status.put("configured", tallyPoAutoSync.isConfigured());
        status.put("configurationError", tallyPoAutoSync.getConfigurationError());
        status.put("scheduleDescription", tallyPoAutoSync.getScheduleDescription());
        status.put("running", tallyPoAutoSync.isRunning());
        status.put("lastCompleted", tallyPoAutoSync.getLastCompleted());
        status.put("lastError", tallyPoAutoSync.getLastError());
        status.put("lastResult", tallyPoAutoSync.getLastResult());
        status.put("records", tallyPoAutoSync.getRecords());
        return status;
    }

	@PreAuthorize("hasAnyAuthority('ADMIN','PURCHASE','SUPER ADMIN','SALES','PURCHASE_VIEW','PURCHASE_EDIT')")
	@GetMapping("/po_list/tally/progress")
    @org.springframework.web.bind.annotation.ResponseBody
    public java.util.Map<String,Object> tallyPoProgress() { return tallyPurchaseOrderService.getProgress(); }

    @PreAuthorize("hasAuthority('PURCHASE_EDIT')")
    @PostMapping("/po_list/tally/import")
	public String importPurchaseOrdersToTally(
			@RequestParam("poListByFromDate") String fromDateString,
			@RequestParam("poListByToDate") String toDateString,
			RedirectAttributes redirectAttributes) {
		try {
			redirectAttributes.addFlashAttribute("tallyPoImportResult",
					tallyPurchaseOrderService.exportAllPending(
							purchaseOrdersForDateRange(fromDateString, toDateString)));
		} catch (Exception error) {
			log.error("Unable to export ERP purchase orders to Tally", error);
			redirectAttributes.addFlashAttribute("tallyPoImportError", error.getMessage());
		}
		return "redirect:/sales_report";
	}

	/** Force-send only the typed PO numbers (comma/space separated): the ERP version overwrites Tally. */
	@PreAuthorize("hasAuthority('PURCHASE_EDIT')")
	@PostMapping("/po_list/tally/import-by-number")
	public String importPurchaseOrdersToTallyByNumber(@RequestParam("poNumbers") String poNumbers,
			RedirectAttributes redirectAttributes) {
		try {
			List<PurchaseOrder> orders = new ArrayList<>();
			List<String> missing = new ArrayList<>();
			for (String number : poNumbers.trim().split("[\\s,;]+")) {
				if (number.isEmpty()) continue;
				Optional<PurchaseOrder> po = purchaseRepo.findById(number);
				if (po.isPresent()) orders.add(po.get()); else missing.add(number);
			}
			if (!missing.isEmpty()) throw new IllegalArgumentException("PO not found in ERP: " + String.join(", ", missing) + ". Nothing was sent.");
			if (orders.isEmpty()) throw new IllegalArgumentException("Enter at least one PO number.");
			redirectAttributes.addFlashAttribute("tallyPoImportResult", tallyPurchaseOrderService.forceExport(orders));
		} catch (Exception error) {
			log.error("Unable to export ERP purchase orders to Tally", error);
			redirectAttributes.addFlashAttribute("tallyPoImportError", error.getMessage());
		}
		return "redirect:/sales_report";
	}

    @PreAuthorize("hasAuthority('PURCHASE_EDIT')")
    @PostMapping("/po_list/tally/review/accept")
    public String acceptTallyPurchaseOrderVersion(@RequestParam("poNumber") String poNumber, RedirectAttributes redirectAttributes) {
        try {
            PurchaseOrder order=purchaseRepo.findById(poNumber).orElseThrow(() -> new IllegalArgumentException("ERP PO was not found: "+poNumber));
            tallyPurchaseOrderService.acceptTallyVersion(order);
            redirectAttributes.addFlashAttribute("tallyPoReviewMessage","Accepted Tally's version for "+poNumber+" as the sync baseline.");
        } catch (Exception error) {
            redirectAttributes.addFlashAttribute("tallyPoReviewError",error.getMessage());
        }
        return "redirect:/sales_report";
    }

    @PreAuthorize("hasAuthority('PURCHASE_EDIT')")
    @PostMapping("/po_list/tally/review/force-erp")
    public String forceErpPurchaseOrderVersion(@RequestParam("poNumber") String poNumber,
            @RequestParam("confirmation") String confirmation, RedirectAttributes redirectAttributes) {
        try {
            if (!"FORCE ERP VERSION".equals(confirmation)) throw new IllegalArgumentException("Confirmation did not match. No Tally voucher was changed.");
            PurchaseOrder order=purchaseRepo.findById(poNumber).orElseThrow(() -> new IllegalArgumentException("ERP PO was not found: "+poNumber));
            TallyPurchaseOrderService.ExportResult result=tallyPurchaseOrderService.forceErpVersion(order);
            redirectAttributes.addFlashAttribute("tallyPoImportResult",result);
            redirectAttributes.addFlashAttribute("tallyPoReviewMessage","One-time ERP version export completed for "+poNumber+". Verify the result below.");
        } catch (Exception error) {
            redirectAttributes.addFlashAttribute("tallyPoReviewError",error.getMessage());
        }
        return "redirect:/sales_report";
    }

	private List<PurchaseOrder> purchaseOrdersForDateRange(String fromDateString, String toDateString)
			throws ParseException {
		SimpleDateFormat format = new SimpleDateFormat("dd-MM-yyyy");
		format.setLenient(false);
        format.setTimeZone(tallyPurchaseOrderService.getBusinessTimeZone());
		Date fromDate = format.parse(fromDateString.replace('/', '-'));
		Date toDate = format.parse(toDateString.replace('/', '-'));
		if (fromDate.after(toDate)) {
			throw new IllegalArgumentException("From date cannot be after To date.");
		}
		Calendar end = Calendar.getInstance(tallyPurchaseOrderService.getBusinessTimeZone());
		end.setTime(toDate);
		end.set(Calendar.HOUR_OF_DAY, 23);
		end.set(Calendar.MINUTE, 59);
		end.set(Calendar.SECOND, 59);
        end.set(Calendar.MILLISECOND, 999);
		return purchaseOrderService.getPurchaseOrderListByDate(
				convertDate.convertJavaDateToSqlDate(fromDate),
				convertDate.convertJavaDateToSqlDate(end.getTime()));
	}


	 @SuppressWarnings({ "unused", "unchecked", "rawtypes" })
		@GetMapping("/sales/details/{salesOrderNo}")
		 public ModelAndView salesDetails(HttpServletRequest request,Model model
				 ,@PathVariable("salesOrderNo") String salesOrderNo) throws DocumentException, IOException{
			
			 Map<String, Object> salesData = new HashMap<String, Object>();
			 Optional<SalesOrder> salesOrder =salesService.getSalesOrderById(salesOrderNo);
			 String shippingPartyId=salesOrder.get().getShippingAddress();
			 Party party=partyRepo.findById(shippingPartyId);
			
			 if(party==null) {
					Optional<PartyAddress> partyaddr=addressService.getAddressByAddressId(shippingPartyId);
					//shippingPartyId=partyaddr.get().getParty().getId();
					//party= partyRepo.findById(shippingPartyId);
					request.setAttribute("shippingParty", partyaddr.get().getPartyName());
					request.setAttribute("shippingPartyAddr", partyaddr.get().getAddr1());
				 }else {
					 request.setAttribute("shippingParty", party.getPartyName());
					 request.setAttribute("shippingPartyAddr", party.getAddr1());
				 }
			 List<SalesItem> salesItemList = salesOrder.get().getItems();
			 Map<String,String> map = new HashMap();
			 for (SalesItem salesItem : salesItemList) {
				 float deliveredQty=0;
				 float purchaseQty=0;
				 float noOrderQty=0;
				 float grnQty=0;
				 float designQty=0;
				 ArrayList grnItemsList = new ArrayList();
				 List<DeliveryChallanItems> dcItemList =dcItemRepo.getDcItemListBySalesItemId(salesItem.getId());
				 List<PurchaseItem> purchaseItemList = purchaseItemService.getPurchaseItemsBySalesItemId(salesItem.getId());
				 List<DesignItems> designItemsList = designService.getAllDesignItemListBySOItemId(salesItem.getId());
				 for (DesignItems designItem : designItemsList) {
					 designQty=designQty+designItem.getQuantity();
				}
				 	if(dcItemList.size()>0) {
						for (DeliveryChallanItems dcItem : dcItemList) {
							deliveredQty=(int) (deliveredQty+dcItem.getTodaysQty());
						}
					}else {
						deliveredQty=0;
					}
					if(purchaseItemList.size()>0) {
						for (PurchaseItem purchaseItem : purchaseItemList) {
							purchaseQty=purchaseQty+purchaseItem.getQuantity();
							
							List<GrnItems> grnItems = grnService.getGrnItemObjByPoItemId(Integer.toString(purchaseItem.getPurchase_item_id()));
							if(grnItems.size()>0) {
								for (GrnItems grnItem : grnItems) {
									grnQty=grnQty+grnItem.getReceivedQuantity();
								}
							}else {
								grnQty=0;
							}
						}
					}else {
						purchaseQty=0;
					}
					noOrderQty=designQty-purchaseQty;
					/*if(grnQty>0) {
						purchaseQty=purchaseQty-grnQty;
					}*/
					
					if(deliveredQty>0) {
						grnQty=grnQty-deliveredQty;
					}
					
				 map.put(salesItem.getId(), deliveredQty+"$"+purchaseQty+"&"+noOrderQty+"%"+grnQty);
			}
			 request.setAttribute("map", map);
			 request.setAttribute("designService",designService);
			 request.setAttribute("itemMasterService",itemMasterService);
			 salesData.put("salesObj", salesOrder.get());
			 return new ModelAndView(new SalesOrderExcel(), "salesData", salesData);
			
		 }
	 
	 @GetMapping("/returnable/create")
		public String returnableCreate(Model model, @RequestParam(value="dcId", required=false) Integer preselectedDcId) throws JsonProcessingException {
			ObjectMapper mapper = utilService.getObjectMapper();
			// was getDeliveryChallanLists() — N+1 over dc+so+party+items = 2.2min; picker map is one SQL = ms
			List<java.util.Map<String, Object>> dcLists = dcService.getDcPickerList();
			model.addAttribute("pageHeader", "Create Returnable");
			model.addAttribute("dcListJson", mapper.writeValueAsString(dcLists));
			model.addAttribute("preselectedDcIdJson", preselectedDcId == null ? "null" : String.valueOf(preselectedDcId));
			return "returnableCreate";
		}

	 @GetMapping("/returnable/{dcId}")
		public String returnableItems(Model model, @PathVariable("dcId") int dcId) throws JsonProcessingException {
			ObjectMapper mapper = utilService.getObjectMapper();
			List<DeliveryChallanItems> dcItemList = dcService.getDcItemList(dcId);
			model.addAttribute("pageHeader", "Returnable Items");
			model.addAttribute("dcItemList", mapper.writeValueAsString(dcItemList));
			return "returnable";
		}
	 @PostMapping("/add/returned_items")
		public String saveReturnableDc( Model model,Returnable returnable,HttpServletRequest req) {
			String partyId = req.getParameter("partyId");
			returnableService.saveReturnableDc(returnable,partyId);
			return "redirect:/returnableList";
		}
	 
	 // @D0010 lazy-loaded, paginated Returnables list (see README.md)
	 @GetMapping("/returnableList")
		public String retunableItemsList(Model model) {
			model.addAttribute("pageHeader", "Returnable Items List");
			return "returnableList";
		}

	 // @D0010 lazy-loaded, paginated Returnables list (see README.md)
	 @GetMapping("/returnableList/data")
		@ResponseBody
		public Page<ReturnableItems> getReturnableItemsListData(
				@RequestParam(defaultValue = "0") int page,
				@RequestParam(defaultValue = "10") int size,
				@RequestParam(defaultValue = "") String keyword) {
			return returnableService.getReturnableItemsListPage(page, size, keyword);
		}

	 @GetMapping("/api/returnable/items")
		@ResponseBody
		public List<ReturnableItems> getReturnableItemsByReturnableId(@RequestParam("returnableId") int returnableId) {
			return returnableService.getReturnableItemsByReturnableId(returnableId);
		}

	 // View like /api/dc/view -> /deliveryChallan (flash): double-click on Returnables navigates here
	 @GetMapping("/api/returnable/view")
		public String displayReturnableView(@RequestParam("returnableId") int returnableId, org.springframework.web.servlet.mvc.support.RedirectAttributes redirectAttr){
			Optional<Returnable> rb = returnableRepo.findById(returnableId);
			if(rb.isPresent()){
				List<ReturnableItems> items = returnableService.getReturnableItemsByReturnableId(returnableId);
				redirectAttr.addFlashAttribute("returnableObj", rb.get());
				redirectAttr.addFlashAttribute("returnableItems", items);
				return "redirect:/returnable/view";
			}
			return "redirect:/returnableList";
		}

	 @GetMapping("/returnable/view")
		public String returnableViewPage(Model model, HttpServletRequest req) throws JsonProcessingException {
			Map<String, ?> flashMap = org.springframework.web.servlet.support.RequestContextUtils.getInputFlashMap(req);
			ObjectMapper mapper = utilService.getObjectMapper();
			if(flashMap != null && flashMap.get("returnableObj") != null){
				Returnable rb = (Returnable) flashMap.get("returnableObj");
				Object items = flashMap.get("returnableItems");
				model.addAttribute("returnableObjJson", mapper.writeValueAsString(rb));
				model.addAttribute("returnableItemsJson", mapper.writeValueAsString(items));
			} else {
				model.addAttribute("returnableObjJson", "null");
				model.addAttribute("returnableItemsJson", "[]");
			}
			model.addAttribute("pageHeader", "Returnable View");
			return "returnableView";
		}
	 
	 @GetMapping("/work_order")
		public String workOrder(Model model, HttpServletRequest req) throws JsonProcessingException {
		 Map<String, ?> flashMap = RequestContextUtils.getInputFlashMap(req);
		 List<SalesOrder> salesList = salesService.getSalesOrderList();
		 List<Party> contractorPartyList = partyService.getPartyListByTypeContractor();
		 ObjectMapper mapper = utilService.getObjectMapper();
		 model.addAttribute("salesOrderList",mapper.writeValueAsString(salesList));
		 model.addAttribute("contractorPartyList", mapper.writeValueAsString(contractorPartyList));
		 model.addAttribute("pageHeader", "Work Order");
		 if (flashMap != null) {
				WorkOrder workOrder = (WorkOrder) flashMap.get("workOrderObj");

				model.addAttribute("workOrderObj", mapper.writeValueAsString(workOrder));

			}
		 userService.save();
		 
		 return "workOrder";
		}
	 
	 @GetMapping("/api/sales-Item_by_id")
		public ResponseEntity<?> SalesItemById(@RequestParam("id") String salesItemId) {
			Optional<SalesItem> salesItem = salesService.getSalesItemObjById(salesItemId);
			return new ResponseEntity<>(salesItem, HttpStatus.OK);
		}
	 
	 @PostMapping("/add/work_order")
		public String saveWorkOrder( Model model,WorkOrder workOrder,HttpServletRequest req) {
			String partyId = req.getParameter("partyByType");
			workOrderService.saveWorkOrder(workOrder,partyId);
			return "redirect:/workOrderList";
		}
	 @GetMapping("/workOrderList")
		public String workOrderList(Model model) throws JsonProcessingException {
			List<WorkOrder> workOrderList = workOrderService.getWorkOrderList();
			ObjectMapper mapper = utilService.getObjectMapper();
			model.addAttribute("workOrderList", mapper.writeValueAsString(workOrderList));
			model.addAttribute("pageHeader", "Work Order List");
			return "workOrderList";
		}
	 
	 @GetMapping("/api/work_order/view")
		public String displayWorkOrderView(@RequestParam("workOrderId") String workOrderId,
				RedirectAttributes redirectAttr, Model model) {

			Optional<WorkOrder> workOrder = workOrderService.getWorkOrderById(workOrderId);
			// This code is to overcome the pblm of single quote issue with client po and
			// addresses
			Party party = workOrder.get().getParty();

			String addr1 = party.getAddr1();
			addr1 = addr1.replace("'", "&");
			addr1 = addr1.replace("\"", "&");
			party.setAddr1(addr1);

			if (party.getAddr2() != null) {
				String addr2 = party.getAddr2();
				addr2 = addr2.replace("'", "&");
				addr2 = addr2.replace("\"", "&");
				party.setAddr2(addr2);
			}

			String clientPo = workOrder.get().getSalesOrder().getClientPoNumber();
			String partyName = party.getPartyName();
			clientPo = clientPo.replace("'", "&");
			partyName = partyName.replace("\"", "&");
			partyName = partyName.replace("'", "&");
			clientPo = clientPo.replace("\"", "&");

			workOrder.get().getSalesOrder().setClientPoNumber(clientPo);
			party.setPartyName(partyName);
			
			
			Party salesOrderParty = workOrder.get().getSalesOrder().getParty();
			String soPartyAddr1 = party.getAddr1();
			soPartyAddr1 = soPartyAddr1.replace("'", "&");
			soPartyAddr1 = soPartyAddr1.replace("\"", "&");
			salesOrderParty.setAddr1(soPartyAddr1);

			if (party.getAddr2() != null) {
				String soPartyAddr2 = party.getAddr2();
				soPartyAddr2 = soPartyAddr2.replace("'", "&");
				soPartyAddr2 = soPartyAddr2.replace("\"", "&");
				salesOrderParty.setAddr2(soPartyAddr2);
			}
			String soPartyName = salesOrderParty.getPartyName();
			soPartyName = soPartyName.replace("\"", "&");
			soPartyName = soPartyName.replace("'", "&");
			salesOrderParty.setPartyName(soPartyName);
			
			redirectAttr.addFlashAttribute("workOrderObj", workOrder.get());
			return "redirect:/work_order";
		}
	 
	 @GetMapping("/api/workOrderItemList/by_wo_id")
		public ResponseEntity<?> getInvoiceItemListByInvoiceId(@RequestParam("woId") String woId, Model model) {
			List<WorkOrderItems> workOrderItemsList= workOrderService.getWorkOrderItemList(woId);
		    return new ResponseEntity<>(workOrderItemsList,HttpStatus.OK) ;
	 }
	 
	 @GetMapping("/dc_list/by_item")
		public String dcListByItem(HttpServletRequest request, Model model) throws JsonProcessingException {
			String item = request.getParameter("designItemId");
			List<DeliveryChallan> dcList = (List<DeliveryChallan>) dcService.getDcListBysalesItemId(item);
			ObjectMapper mapper = new ObjectMapper();
			model.addAttribute("pageHeader", "DC List By Item");
			model.addAttribute("dcList", mapper.writeValueAsString(dcList));
			return "dcListByItemReport";
		}
	 @SuppressWarnings({ "rawtypes" })
	 @GetMapping("/dc_list/by_date")
		public ModelAndView dcListByDate(HttpServletRequest request, Model model) throws ParseException {
			String fromDateString = request.getParameter("fromDate");
			String toDateString = request.getParameter("toDate");
			fromDateString = fromDateString.replaceAll("/", "-");
			toDateString = toDateString.replaceAll("/", "-");
			SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
			Date fromDate = sdf.parse(fromDateString);
			Date toDateParsed = sdf.parse(toDateString);
			Calendar c = Calendar.getInstance();
			Calendar c1 = Calendar.getInstance();
			c.setTime(toDateParsed);
			c1.setTime(fromDate);
			c.add(Calendar.HOUR_OF_DAY, 23);
			c.add(Calendar.MINUTE, 59);
			toDateParsed = c.getTime();
			Timestamp sqlToDate = convertDate.convertJavaDateToSqlDate(toDateParsed);
			Timestamp sqlFromDate = convertDate.convertJavaDateToSqlDate(fromDate);
			List<DeliveryChallanItems> dcItemList = deliveryChallanService.getDcItemListByDate(sqlFromDate, sqlToDate);
			return new ModelAndView(new DcReportByDateExcel(), "dcItemList", dcItemList);
		}

	 @GetMapping("/api/dc_list")
		public ResponseEntity<?> dcList(HttpServletRequest request, Model model) throws JsonProcessingException {
		 List<DeliveryChallan> dcLists = deliveryChallanService.getDeliveryChallanLists();
		 return new ResponseEntity<>(dcLists,HttpStatus.OK) ;
		}
	 
	 @SuppressWarnings({ "unchecked", "rawtypes" })
	@GetMapping("/po_list/by_date")
		public ModelAndView poListByDate(HttpServletRequest request, Model model) throws ParseException {
			String fromDateString = request.getParameter("poListByFromDate");
			fromDateString = fromDateString.replaceAll("/", "-");
			String todateString = request.getParameter("poListByToDate");
			todateString = todateString.replaceAll("/", "-");
			SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
            sdf.setLenient(false);
            sdf.setTimeZone(tallyPurchaseOrderService.getBusinessTimeZone());
			Date todaysDate = null;
			Date fromDate = null;
			// Parsing date
			try {
				todaysDate = sdf.parse(todateString);
				fromDate = sdf.parse(fromDateString);
			} catch (ParseException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
			Calendar c = Calendar.getInstance(tallyPurchaseOrderService.getBusinessTimeZone());
			Calendar c1 = Calendar.getInstance(tallyPurchaseOrderService.getBusinessTimeZone());
			c.setTime(todaysDate);
			c1.setTime(fromDate);
			// c.add(Calendar.DATE, 0);
			todaysDate = c.getTime();
			// c.add(Calendar.DATE, 30); //Last 30 days data
			fromDate = c1.getTime();
			c.add(Calendar.HOUR_OF_DAY, +23);
			c.add(Calendar.MINUTE, 59);
            c.set(Calendar.SECOND, 59);
            c.set(Calendar.MILLISECOND, 999);
			todaysDate = c.getTime();
			Timestamp sqlToDate = convertDate.convertJavaDateToSqlDate(todaysDate);
			Timestamp sqlFromDate = convertDate.convertJavaDateToSqlDate(fromDate);
			Map<String,String> modelMap = new HashMap();
			List<PurchaseOrder> poList = purchaseOrderService.getPurchaseOrderListByDate(sqlFromDate, sqlToDate);
			
			int month = c.get(Calendar.MONTH);
			Month monthName = Month.of(month + 1);
			Map poMap = new HashMap();

			request.setAttribute("poList", poList);
			request.setAttribute("modelMaps", modelMap);
			request.setAttribute("itemMasterService", itemMasterService);
			request.setAttribute("salesService", salesService);
			poMap.put("monthName", monthName);
			
			return new ModelAndView(new PurchaseExcel(), "poMap", poMap);
		}
	 
	 @SuppressWarnings({ "unused", "unchecked", "rawtypes" })
		@GetMapping("/material/tracker/{salesOrderNo}")
		 public ModelAndView materialTracker(HttpServletRequest request,Model model
				 ,@PathVariable("salesOrderNo") String salesOrderNo) throws DocumentException, IOException{
			
			 Map<String, Object> salesData = new HashMap<String, Object>();
			 Optional<SalesOrder> salesOrder = salesService.getSalesOrderById(salesOrderNo);
			 String shippingPartyId = salesOrder.get().getShippingAddress();
			 Party party = partyRepo.findById(shippingPartyId);
			 
			 if (party == null) {
				 Optional<PartyAddress> partyaddr = addressService.getAddressByAddressId(shippingPartyId);
				 request.setAttribute("shippingParty", partyaddr.get().getPartyName());
				 request.setAttribute("shippingPartyAddr", partyaddr.get().getAddr1());
			 } else {
				 request.setAttribute("shippingParty", party.getPartyName());
				 request.setAttribute("shippingPartyAddr", party.getAddr1());
			 }
			 
			 Map<String, String> map = optimizedMaterialTrackerService.getOptimizedMaterialTrackerData(salesOrder.get());
			 Map<String, Object> optimizedData = optimizedMaterialTrackerService.getOptimizedExcelData(salesOrder.get());
			 
			 request.setAttribute("map", map);
			 request.setAttribute("optimizedData", optimizedData);
			 request.setAttribute("fileName", salesOrder.get().getClientPoNumber() + "_SALES.xlsx");
			 request.setAttribute("dcService", deliveryChallanService);
			 request.setAttribute("grnSrvce", grnService);
			 request.setAttribute("poItemService", purchaseItemService);
			 request.setAttribute("designService", designService);
			 request.setAttribute("poService", purchaseOrderService);
			 request.setAttribute("itemMasterService", itemMasterService);
			 
			 salesData.put("salesObj", salesOrder.get());
			 return new ModelAndView(new MaterialTrackerExcel(), "salesData", salesData);
			
		 }
		 
		 /**
		  * Optimized Material Tracker endpoint with batch queries and caching
		  * Significantly faster for large GrandTotal values
		  */
		 @SuppressWarnings({ "unused", "unchecked", "rawtypes" })
		 @GetMapping("/material/tracker/optimized/{salesOrderNo}")
		 public ModelAndView materialTrackerOptimized(HttpServletRequest request, Model model
				 , @PathVariable("salesOrderNo") String salesOrderNo) throws DocumentException, IOException {
			 
			 Map<String, Object> salesData = new HashMap<String, Object>();
			 Optional<SalesOrder> salesOrder = salesService.getSalesOrderById(salesOrderNo);
			 String shippingPartyId = salesOrder.get().getShippingAddress();
			 Party party = partyRepo.findById(shippingPartyId);
			 
			 if (party == null) {
				 Optional<PartyAddress> partyaddr = addressService.getAddressByAddressId(shippingPartyId);
				 request.setAttribute("shippingParty", partyaddr.get().getPartyName());
				 request.setAttribute("shippingPartyAddr", partyaddr.get().getAddr1());
			 } else {
				 request.setAttribute("shippingParty", party.getPartyName());
				 request.setAttribute("shippingPartyAddr", party.getAddr1());
			 }
			 
			 // Use optimized service for batch queries
			 Map<String, String> map = optimizedMaterialTrackerService.getOptimizedMaterialTrackerData(salesOrder.get());
			 Map<String, Object> optimizedData = optimizedMaterialTrackerService.getOptimizedExcelData(salesOrder.get());
			 
			 request.setAttribute("map", map);
			 request.setAttribute("optimizedData", optimizedData);
			 request.setAttribute("fileName", salesOrder.get().getClientPoNumber() + "_SALES.xlsx");
			 request.setAttribute("dcService", deliveryChallanService);
			 request.setAttribute("grnSrvce", grnService);
			 request.setAttribute("poItemService", purchaseItemService);
			 request.setAttribute("designService", designService);
			 request.setAttribute("poService", purchaseOrderService);
			 request.setAttribute("itemMasterService", itemMasterService);
			 
			 salesData.put("salesObj", salesOrder.get());
			 return new ModelAndView(new OptimizedMaterialTrackerExcel(), "salesData", salesData);
		 }
		 
		 /**
		  * Paginated Material Tracker for very large datasets
		  * Processes data in chunks to prevent memory issues
		  */
		 @SuppressWarnings({ "unused", "unchecked", "rawtypes" })
		 @GetMapping("/material/tracker/paginated/{salesOrderNo}")
		 public ModelAndView materialTrackerPaginated(HttpServletRequest request, Model model
				 , @PathVariable("salesOrderNo") String salesOrderNo,
				 @RequestParam(value = "page", defaultValue = "0") int page,
				 @RequestParam(value = "size", defaultValue = "50") int size) throws DocumentException, IOException {
			 
			 Map<String, Object> salesData = new HashMap<String, Object>();
			 Optional<SalesOrder> salesOrder = salesService.getSalesOrderById(salesOrderNo);
			 String shippingPartyId = salesOrder.get().getShippingAddress();
			 Party party = partyRepo.findById(shippingPartyId);
			 
			 if (party == null) {
				 Optional<PartyAddress> partyaddr = addressService.getAddressByAddressId(shippingPartyId);
				 request.setAttribute("shippingParty", partyaddr.get().getPartyName());
				 request.setAttribute("shippingPartyAddr", partyaddr.get().getAddr1());
			 } else {
				 request.setAttribute("shippingParty", party.getPartyName());
				 request.setAttribute("shippingPartyAddr", party.getAddr1());
			 }
			 
			 // Get paginated sales items
			 List<SalesItem> allItems = salesOrder.get().getItems();
			 int startIndex = page * size;
			 int endIndex = Math.min(startIndex + size, allItems.size());
			 List<SalesItem> paginatedItems = allItems.subList(startIndex, endIndex);
			 
			 // Create a temporary sales order with paginated items
			 SalesOrder paginatedSalesOrder = new SalesOrder();
			 paginatedSalesOrder.setId(salesOrder.get().getId());
			 paginatedSalesOrder.setClientPoNumber(salesOrder.get().getClientPoNumber());
			 paginatedSalesOrder.setClientPoDate(salesOrder.get().getClientPoDate());
			 paginatedSalesOrder.setShippingAddress(salesOrder.get().getShippingAddress());
			 paginatedSalesOrder.setBillingAddress(salesOrder.get().getBillingAddress());
			 paginatedSalesOrder.setItems(paginatedItems);
			 
			 // Use optimized service for batch queries
			 Map<String, String> map = optimizedMaterialTrackerService.getOptimizedMaterialTrackerData(paginatedSalesOrder);
			 Map<String, Object> optimizedData = optimizedMaterialTrackerService.getOptimizedExcelData(paginatedSalesOrder);
			 
			 request.setAttribute("map", map);
			 request.setAttribute("optimizedData", optimizedData);
			 request.setAttribute("fileName", salesOrder.get().getClientPoNumber() + "_SALES.xlsx");
			 request.setAttribute("dcService", deliveryChallanService);
			 request.setAttribute("grnSrvce", grnService);
			 request.setAttribute("poItemService", purchaseItemService);
			 request.setAttribute("designService", designService);
			 request.setAttribute("poService", purchaseOrderService);
			 request.setAttribute("itemMasterService", itemMasterService);
			 request.setAttribute("currentPage", page);
			 request.setAttribute("totalPages", (int) Math.ceil((double) allItems.size() / size));
			 request.setAttribute("totalItems", allItems.size());
			 
			 salesData.put("salesObj", paginatedSalesOrder);
			 return new ModelAndView(new OptimizedMaterialTrackerExcel(), "salesData", salesData);
		 }
	 
	 
	 @GetMapping("/tds")
		public String tds(Model model, HttpServletRequest req) throws JsonProcessingException {
			Map<String, ?> flashMap = RequestContextUtils.getInputFlashMap(req);
			model.addAttribute("salesOrder", new SalesOrder());
			List<Units> unitsList = itemMasterService.getUnitList();
			List<SalesOrder> salesList = salesService.getSalesOrderList();
			List<Party> customerpartyList = partyService.getPartyListByTypeCustomer();
			List<ItemMaster> itemList = itemMasterService.getItemList();
			User userObj  = userService.getCurrentUser();
			String userName = userObj.getUsername();
			ObjectMapper mapper = new ObjectMapper();
			model.addAttribute("userName", mapper.writeValueAsString(userName));
			model.addAttribute("itemList", mapper.writeValueAsString(itemList));
			model.addAttribute("unitsList", mapper.writeValueAsString(unitsList));
			model.addAttribute("customerPartyList", mapper.writeValueAsString(customerpartyList));
			model.addAttribute("salesOrderList", mapper.writeValueAsString(salesList));
			model.addAttribute("pageHeader", "Sales Order");
			model.addAttribute("tds", new com.ncpl.sales.model.Tds());
			if (flashMap != null) {
				SalesOrder salesOrder = (SalesOrder) flashMap.get("salesOrderObj");
				if (salesOrder != null) {
					model.addAttribute("salesOrderObj", mapper.writeValueAsString(salesOrder));
				}
				String errorMessage = (String) flashMap.get("errorMessage");
				if (errorMessage != null) {
					model.addAttribute("errorMessage", errorMessage);
				}
			}
			return "tds";
		}
	 
	 @GetMapping("/api/salesOrder_tds/view")
		public String displayTdsView(@RequestParam("salesOrderId") String salesOrderId,
				RedirectAttributes redirectAttr, Model model) {

		 Optional<SalesOrder> salesOrder = salesService.getSalesOrderById(salesOrderId);
			// This code is to overcome the pblm of single quote issue with client po and
			// addresses
			Party party = salesOrder.get().getParty();

			String addr1 = party.getAddr1();
			addr1 = addr1.replace("'", "&");
			addr1 = addr1.replace("\"", "&");
			party.setAddr1(addr1);

			if (party.getAddr2() != null) {
				String addr2 = party.getAddr2();
				addr2 = addr2.replace("'", "&");
				addr2 = addr2.replace("\"", "&");
				party.setAddr2(addr2);
			}

			String clientPo = salesOrder.get().getClientPoNumber();
			String partyName = party.getPartyName();
			clientPo = clientPo.replace("'", "&");
			partyName = partyName.replace("\"", "&");
			partyName = partyName.replace("'", "&");
			clientPo = clientPo.replace("\"", "&");

			salesOrder.get().setClientPoNumber(clientPo);
			party.setPartyName(partyName);

			redirectAttr.addFlashAttribute("salesOrderObj", salesOrder.get());
			return "redirect:/tds";
		}
	 
	 @PostMapping("/add/tds")
		public String saveTdsSalesOrder(@ModelAttribute("tds") Tds tds, HttpServletRequest req,
				RedirectAttributes redirectAttr) {
		 	try {
			 	String tdsApproved = req.getParameter("tdsApproved");
				tdsService.saveTds(tds,req);
				return "redirect:/salesList";
		 	} catch (Exception e) {
		 		redirectAttr.addFlashAttribute("errorMessage", e.getMessage());
		 		return "redirect:/tds";
		 	}
		}
	 
	 @GetMapping("/api/tds_approved_list")
		public ResponseEntity<?> tdsApprovedList(Model model) {
			List<TdsItems> tdsItemList = tdsService.getTdsItemsListWhereTdsApprovedAndPoNotDone();
			return new ResponseEntity<>(tdsItemList, HttpStatus.OK);
		}

	 @GetMapping("/api/tds_approved_pending_list")
		public ResponseEntity<?> tdsApprovedPendingList() {
			List<Map<String, Object>> items = salesService.getTdsApprovedPendingListForDashboard();
			return new ResponseEntity<>(items, HttpStatus.OK);
		}

	 @GetMapping("/api/tds/lots")
		public ResponseEntity<?> getTdsLots(@RequestParam("soNumber") String soNumber,
				@RequestParam("salesItemId") String salesItemId,
				@RequestParam(value = "itemMasterId", required = false) String itemMasterId) {
			log.info("getTdsLots: soNumber={}, salesItemId={}, itemMasterId={}", soNumber, salesItemId, itemMasterId);
			List<Lot> lots = lotRepo.findLotsBySoNumberAndDescription(soNumber, salesItemId,
					itemMasterId != null ? itemMasterId : "");
			log.info("getTdsLots: found {} lots", lots != null ? lots.size() : 0);
			return new ResponseEntity<>(lots != null ? lots : new ArrayList<>(), HttpStatus.OK);
		}

	 @GetMapping("/api/tds/all-lots")
		public ResponseEntity<?> getAllTdsLotsBySoNumber(@RequestParam("soNumber") String soNumber) {
			List<Object[]> rows = lotRepo.findAllLotsBySoNumber(soNumber);
			List<Map<String, Object>> result = new ArrayList<>();
			if (rows != null) {
				for (Object[] row : rows) {
					Map<String, Object> m = new HashMap<>();
					m.put("lotNumber", row[0]);
					m.put("quantity", row[1]);
					m.put("description", row[2]);
					m.put("modelNumber", row[3]);
					result.add(m);
				}
			}
			return new ResponseEntity<>(result, HttpStatus.OK);
		}

	 @GetMapping("/api/tds/items")
		public ResponseEntity<?> getTdsItemsBySoNumber(@RequestParam("soNumber") String soNumber) {
			List<Object[]> rows = tdsRepo.getTdsApprovedItemsBySoNumber(soNumber);
			List<Map<String, Object>> result = new ArrayList<>();
			for (Object[] row : rows) {
				Map<String, Object> item = new HashMap<>();
				item.put("salesItemId", row[0]);
				item.put("modelNumber", row[2]);
				item.put("tdsApproved", row[1]);
				result.add(item);
			}
			return new ResponseEntity<>(result, HttpStatus.OK);
		}
	 
	 @GetMapping("/api/salesItems_without_design_list")
		public ResponseEntity<?> salesItemsWithoutDesign(Model model) {
			List<Map<String, Object>> soList = salesService.getSoWithoutDesignSummaryForDashboard();
			return new ResponseEntity<>(soList, HttpStatus.OK);
		}
	 
	 @GetMapping("/api/salesOrder_with_design_withou_po_list")
		public ResponseEntity<?> salesOrderWithDesign(Model model) {
			List<SalesOrder> soList = salesService.getAllSalesOrderQithDesignAndPoNotDoneForDashboard();
			return new ResponseEntity<>(soList, HttpStatus.OK);
		}
	 
	 @GetMapping("/nonBillableList")
		public String nonBillableList(Model model) throws JsonProcessingException {
		 	List<NonBillable> nonBillableList = nonBilableService.getNonBillableList();
		 	ObjectMapper mapper = new ObjectMapper();
			model.addAttribute("pageHeader", "Non Billable");
			model.addAttribute("nonBillableList", mapper.writeValueAsString(nonBillableList));
			return "nonbillable";
		}
	 
	 @GetMapping("/api/non_billable_items_by_id")
		public ResponseEntity<?> nonBillableItemsById(@RequestParam("id") int id) {
			List<NonBillableItems> nonBillableItemsList = nonBilableService.getNonBillableItemsByNonBillableId(id);
			return new ResponseEntity<>(nonBillableItemsList, HttpStatus.OK);
		}
	 @GetMapping("/api/sales_list/pending_partial")
		public ResponseEntity<?> salesListPendingPartial(Model model) {
			List<SalesOrder> salesList = salesService.getPendingSalesListPartial();
			return new ResponseEntity<>(salesList, HttpStatus.OK);
		}
	 @GetMapping("/api/purchase_List/pending_partial")
		public ResponseEntity<?> pendingPurchaseListPartial(Model model) {
			List<PurchaseOrder> puchaseList = purchaseOrderService.getPenidngPoListPartial();
			return new ResponseEntity<>(puchaseList, HttpStatus.OK);
		}
	 @GetMapping("/api/invoice_List_partial")
		public ResponseEntity<?> invoiceListPartial(Model model) {
			List<Invoice> invoiceList = invoiceService.getInvoiceListPartial();
			return new ResponseEntity<>(invoiceList, HttpStatus.OK);
		}
	 @GetMapping("/api/get_all_sales_list_partial")
		public ResponseEntity<?> allSalesListPartial(Model model) {
			List<SalesOrder> salesList = salesService.getAllSalesOrderListPartial();
			return new ResponseEntity<>(salesList, HttpStatus.OK);
		}
	 @GetMapping("/api/tds_approved_list_partial")
		public ResponseEntity<?> tdsApprovedListPartial(Model model) {
			List<TdsItems> tdsItemList = tdsService.getTdsItemsListWhereTdsApprovedAndPoNotDonePartial();
			return new ResponseEntity<>(tdsItemList, HttpStatus.OK);
		}
	 @GetMapping("/api/salesItems_without_design_list_partial")
		public ResponseEntity<?> salesItemsWithoutDesignPartial(Model model) {
			List<Map<String, Object>> soList = salesService.getSoWithoutDesignSummaryForDashboardPartial();
			return new ResponseEntity<>(soList, HttpStatus.OK);
		}
	 @GetMapping("/api/salesItems_with_design_list_partial")
		public ResponseEntity<?> salesItemsWithDesignPartial(Model model) {
			List<SalesOrder> soList = salesService.getAllSalesItemListWithDesignForDashboardPartial();
			return new ResponseEntity<>(soList, HttpStatus.OK);
		}
	
	 @SuppressWarnings({ "unchecked", "rawtypes" })
	@GetMapping("/active_sales/by_customer")
	 	public ModelAndView activeSOByCustomer(HttpServletRequest request, Model model) throws ParseException {
			 String partyId = request.getParameter("clientName");
			 List<SalesItem> salesItemList = salesService.getActiveSalesItemListByCustomer(partyId);
			 request.setAttribute("salesItemList", salesItemList);
			 Map map = new HashMap();
			 map.put("partyId", partyId);
			 return new ModelAndView(new ActiveSalesItemExcel(), "map", map);
	 	}
	 @GetMapping("/salesList_archived")
		public String archivedSalesOrderList(Model model) throws JsonProcessingException {
			List<SalesOrder> salesList = salesService.getArchivedSalesOrderList();
			User userObj  = userService.getCurrentUser();
			String role = userObj.getRole();
			ObjectMapper mapper = utilService.getObjectMapper();
			model.addAttribute("salesOrderList", mapper.writeValueAsString(salesList));
			model.addAttribute("role", mapper.writeValueAsString(role));
			model.addAttribute("user", mapper.writeValueAsString(userObj.getUsername()));
			model.addAttribute("pageHeader", "Archived Sales List");
			return "archivedSalesDashboard";
		}
	 @PostMapping("/api/update_so_archive")
		public ResponseEntity<?> updateSoArchive(@RequestParam("soId") String soId) {
			salesService.archiveSO(soId);
			return new ResponseEntity<>(HttpStatus.OK);
		}
	 
	 @PostMapping("/api/update_so_unarchive")
		public ResponseEntity<?> updateSoUnArchive(@RequestParam("soId") String soId) {
			salesService.unArchiveSO(soId);
			return new ResponseEntity<>(HttpStatus.OK);
		}
	 
	 @GetMapping("/soChart")
		public String soChart(Model model) throws JsonProcessingException {
			model.addAttribute("pageHeader", "Sales Order Monthly Chart");
			return "soChart";
		}
	 
	 @SuppressWarnings("rawtypes")
	@GetMapping("/api/so_monthly_chart")
		public ResponseEntity<?> getReadingForTotalConsumption(HttpServletRequest req,
	      @RequestParam("year") String year) throws ParseException {
	       
		 Map<String, Map> chartMap = (Map<String, Map>) salesService.getSoDetailsForChart(year);
		 return new ResponseEntity<>(chartMap, HttpStatus.OK);

		}
	 
	 @GetMapping("/api/partial_dc_items")
		public ResponseEntity<?> getDcItemListPartial(@RequestParam("id") int dcId, Model model) {
			List<DeliveryChallanItems> dcItemList= deliveryChallanService.getItemsNotDelivered(dcId);
		    return new ResponseEntity<>(dcItemList,HttpStatus.OK) ;
	 }
	 
	 @SuppressWarnings({ "rawtypes" })
		@GetMapping("/grn_itemwise/by_date")
		public ModelAndView grnReportbyRegionandDate(HttpServletRequest request, Model model) throws ParseException {
		//	String region = request.getParameter("grnregion");
			String fromDateString = request.getParameter("grnreportByRegionFromDate");
			fromDateString = fromDateString.replaceAll("/", "-");
			String todateString = request.getParameter("grnreportByRegionToDate");
			todateString = todateString.replaceAll("/", "-");
			SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
			Date todaysDate = null;
			Date fromDate = null;
			// Parsing date
			try {
				todaysDate = sdf.parse(todateString);
				fromDate = sdf.parse(fromDateString);
			} catch (ParseException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
			Calendar c = Calendar.getInstance();
			Calendar c1 = Calendar.getInstance();
			c.setTime(todaysDate);
			c1.setTime(fromDate);
			// c.add(Calendar.DATE, 0);
			todaysDate = c.getTime();
			// c.add(Calendar.DATE, 30); //Last 30 days data
			fromDate = c1.getTime();
			c.add(Calendar.HOUR_OF_DAY, +23);
			c.add(Calendar.MINUTE, 59);
			todaysDate = c.getTime();
			Timestamp sqlToDate = convertDate.convertJavaDateToSqlDate(todaysDate);
			Timestamp sqlFromDate = convertDate.convertJavaDateToSqlDate(fromDate);
			List<GrnItems> grnRegionMap = grnService.findgrnListByDateandRegion(sqlFromDate, sqlToDate);
			request.setAttribute("purchaseItemService",purchaseItemService);
			request.setAttribute("itemMasterService",itemMasterService);
			request.setAttribute("salesService",salesService);
			request.setAttribute("grnService",grnService);
			 
			return new ModelAndView(new GrnReportByDateExcel(), "grnByRegion", grnRegionMap);
		}


		@GetMapping("/api/monthly_stock_report/dates")
		@ResponseBody
		public List<String> getMonthlyStockReportDates() {
			List<java.time.LocalDate> dates = monthlyReportStockRepo.findDistinctReportDates();
			java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy");
			return dates.stream().map(d -> d.format(formatter)).collect(java.util.stream.Collectors.toList());
		}

		@SuppressWarnings({ "rawtypes" })
		@GetMapping("/monthly_stock_report/download")
		public ModelAndView downloadMonthlyStockReport(HttpServletRequest request) {
			String dateString = request.getParameter("reportDate");
			java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy");
			java.time.LocalDate reportDate = java.time.LocalDate.parse(dateString, formatter);

			List<com.ncpl.sales.model.MonthlyReportStock> stockList = monthlyReportStockRepo.findByReportDate(reportDate);
			request.setAttribute("itemMasterService", itemMasterService);
			request.setAttribute("reportDate", reportDate);
			return new ModelAndView(new MonthlyStockReportExcel(), "monthlyStockReport", stockList);
		}

		@SuppressWarnings({ "rawtypes" })
		@GetMapping("/monthly_report/by_date")
		public ModelAndView monthlyStockMovementReport(HttpServletRequest request) throws ParseException {
			String fromDateString = request.getParameter("fromDate");
			String toDateString = request.getParameter("toDate");
			fromDateString = fromDateString.replaceAll("/", "-");
			toDateString = toDateString.replaceAll("/", "-");
			SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
			Date fromDateParsed = sdf.parse(fromDateString);
			Date toDateParsed = sdf.parse(toDateString);
			Calendar cal = Calendar.getInstance();
			cal.setTime(toDateParsed);
			cal.add(Calendar.HOUR_OF_DAY, 23);
			cal.add(Calendar.MINUTE, 59);
			toDateParsed = cal.getTime();
			Timestamp sqlFromDate = convertDate.convertJavaDateToSqlDate(fromDateParsed);
			Timestamp sqlToDate = convertDate.convertJavaDateToSqlDate(toDateParsed);
			List<Map<String, Object>> records = grnService.getMonthlyStockMovementReport(sqlFromDate, sqlToDate);
			Map<String, Object> model = new HashMap<>();
			model.put("monthlyReport", records);
			model.put("fromDate", fromDateString);
			model.put("toDate", toDateString);
			return new ModelAndView(new com.ncpl.sales.service.MonthlyStockMovementExcel(), model);
		}


	    @PostMapping("api/clientPo/upload/{salesOrderId}")
	    public ResponseEntity<String> uploadClientPoFile(@RequestParam("file") MultipartFile file, @PathVariable("salesOrderId") String salesOrderId) throws IOException {
	        
	            FileEntity storedFile = salesService.storeFile(file,salesOrderId);
	            return ResponseEntity.ok("File uploaded successfully: " + storedFile.getFileName());
	        
	    }
	    
	    @GetMapping("api/clientPo/exists/{salesOrderId}")
	    public ResponseEntity<Map<String, Object>> clientPoFileExists(@PathVariable("salesOrderId") String salesOrderId) {
	        Map<String, Object> body = new HashMap<>();
	        body.put("exists", salesService.hasClientPoFile(salesOrderId));
	        return ResponseEntity.ok(body);
	    }

	    @GetMapping("api/clientPo/download/{salesOrderId}")
	    public ResponseEntity<byte[]> downloadPdfFileById(@PathVariable("salesOrderId") String salesOrderId) {
	        try {
	        	FileEntity pdfEntity = salesService.getPdfFileBySalesId(salesOrderId);

	            return ResponseEntity.ok()
	                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + pdfEntity.getFileName() + "\"")
	                    .contentType(MediaType.APPLICATION_PDF)
	                    .body(pdfEntity.getData());
	        } catch (Exception e) {
	            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
	        }
	    }
	    
	    @GetMapping("/api/get_solist_byclient")
		public ResponseEntity<?> getSalesListByClient(@RequestParam("partyId") String partyId,
				Model model) {
			List<SalesOrder> salesList = salesService.getSalesListByParty(partyId);
			return new ResponseEntity<>(salesList, HttpStatus.OK);
		}

	    @SuppressWarnings({ "unused", "unchecked", "rawtypes" })
		@GetMapping("/sales/downlaod/{salesOrderNo}")
		 public ModelAndView salesOrderDownload(HttpServletRequest request,Model model
				 ,@PathVariable("salesOrderNo") String salesOrderNo) throws DocumentException, IOException{
			
			 Map<String, Object> salesData = new HashMap<String, Object>();
			 Optional<SalesOrder> salesOrder =salesService.getSalesOrderById(salesOrderNo);
			 String shippingPartyId=salesOrder.get().getShippingAddress();
			 String billingPartyId=salesOrder.get().getBillingAddress();
			 Party party=partyRepo.findById(shippingPartyId);
			
			 if(party==null) {
					Optional<PartyAddress> partyaddr=addressService.getAddressByAddressId(shippingPartyId);
					//shippingPartyId=partyaddr.get().getParty().getId();
					//party= partyRepo.findById(shippingPartyId);
					request.setAttribute("shippingParty", partyaddr.get().getPartyName());
					request.setAttribute("shippingPartyAddr", partyaddr.get().getAddr1());
				 }else {
					 request.setAttribute("shippingParty", party.getPartyName());
					 request.setAttribute("shippingPartyAddr", party.getAddr1());
				 }
			 Party billingParty=partyRepo.findById(billingPartyId);
				
			 if(billingParty==null) {
					List<PartyAddress> partyaddr=addressService.getAddressById(billingPartyId);
					
					//shippingPartyId=partyaddr.get().getParty().getId();
					//party= partyRepo.findById(shippingPartyId);
					request.setAttribute("billingParty", partyaddr.get(0).getPartyName());
					request.setAttribute("billingPartyAddr", partyaddr.get(0).getAddr1());
				 }else {
					 request.setAttribute("billingParty", billingParty.getPartyName());
					 request.setAttribute("billingPartyAddr", billingParty.getAddr1());
				 } 
			 List<SalesItem> salesItemList = salesOrder.get().getItems();
			 Map<String,String> map = new HashMap();
			 for (SalesItem salesItem : salesItemList) {
				 float deliveredQty=0;
				 float purchaseQty=0;
				 float noOrderQty=0;
				 float grnQty=0;
				 float designQty=0;
				 ArrayList grnItemsList = new ArrayList();
				 List<DeliveryChallanItems> dcItemList =dcItemRepo.getDcItemListBySalesItemId(salesItem.getId());
				 List<PurchaseItem> purchaseItemList = purchaseItemService.getPurchaseItemsBySalesItemId(salesItem.getId());
				 List<DesignItems> designItemsList = designService.getAllDesignItemListBySOItemId(salesItem.getId());
				 for (DesignItems designItem : designItemsList) {
					 designQty=designQty+designItem.getQuantity();
				}
				 	if(dcItemList.size()>0) {
						for (DeliveryChallanItems dcItem : dcItemList) {
							deliveredQty=(int) (deliveredQty+dcItem.getTodaysQty());
						}
					}else {
						deliveredQty=0;
					}
					if(purchaseItemList.size()>0) {
						for (PurchaseItem purchaseItem : purchaseItemList) {
							purchaseQty=purchaseQty+purchaseItem.getQuantity();
							
							List<GrnItems> grnItems = grnService.getGrnItemObjByPoItemId(Integer.toString(purchaseItem.getPurchase_item_id()));
							if(grnItems.size()>0) {
								for (GrnItems grnItem : grnItems) {
									grnQty=grnQty+grnItem.getReceivedQuantity();
								}
							}else {
								grnQty=0;
							}
						}
					}else {
						purchaseQty=0;
					}
					noOrderQty=designQty-purchaseQty;
					/*if(grnQty>0) {
						purchaseQty=purchaseQty-grnQty;
					}*/
					
					if(deliveredQty>0) {
						grnQty=grnQty-deliveredQty;
					}
					
				 map.put(salesItem.getId(), deliveredQty+"$"+purchaseQty+"&"+noOrderQty+"%"+grnQty);
			}
			 request.setAttribute("map", map);
			 request.setAttribute("designService",designService);
			 request.setAttribute("itemMasterService",itemMasterService);
			 salesData.put("salesObj", salesOrder.get());
			 return new ModelAndView(new SalesOrderDownloadExcel(), "salesData", salesData);
			
		 }
	    /** Pre-save check used by the SO screen: PO number, party and amount must match the PDF text. */
	    @PostMapping("/api/clientPo/verify")
	    public ResponseEntity<java.util.Map<String, Object>> verifyClientPoPdf(@RequestParam("file") MultipartFile file,
	    		@RequestParam("poNumber") String poNumber, @RequestParam("partyId") String partyId,
	    		@RequestParam("total") double total, @RequestParam("grandTotal") double grandTotal,
	    		@RequestParam(value = "soId", required = false) String soId) {
	    	java.util.Map<String, Object> body = new java.util.HashMap<>();
	    	Party party = partyService.getPartyById(partyId);
	    	if (party == null) {
	    		body.put("errors", Arrays.asList("Party is invalid."));
	    		return ResponseEntity.badRequest().body(body);
	    	}
	    	// reported here too, so the screen keeps what was typed
	    	String duplicate = salesService.duplicateClientPoError(poNumber, soId);
	    	if (duplicate != null) {
	    		body.put("errors", Arrays.asList(duplicate));
	    		return ResponseEntity.ok(body);
	    	}
	    	// errors = anything that blocks; discrepancy = only the amount differs, user may choose to proceed
	    	SOUploadService.PdfCheck check = new SOUploadService.PdfCheck();
	    	body.put("errors", SOUploadService.verifyAgainstPdf(file, poNumber, party.getPartyName(), total, grandTotal, check));
	    	if (check.amountMismatch) {
	    		java.util.Map<String, Object> d = new java.util.HashMap<>();
	    		d.put("pdfAmount", check.pdfAmount);
	    		d.put("soTotal", total);
	    		d.put("soGrandTotal", grandTotal);
	    		body.put("discrepancy", d);
	    	}
	    	return ResponseEntity.ok(body);
	    }

	/** Asked by the edit screen before it submits, so a refusal does not lose what was typed. */
	@PostMapping("/api/salesOrder/changed")
	public ResponseEntity<List<String>> salesOrderChanged(@RequestParam("id") String soId,
			@RequestParam("openedState") String opened, @RequestParam(value = "itemIds", defaultValue = "") String itemIds) {
		return ResponseEntity.ok(salesService.changedSinceOpened(soId, opened, Arrays.asList(itemIds.split(",")))
				? Arrays.asList(com.ncpl.sales.util.OpenedState.MESSAGE) : Arrays.<String>asList());
	}

	    @PostMapping("/api/sales/upload")
	    public ResponseEntity<?> uploadExcel(@RequestParam("file") MultipartFile file,
	    		@RequestParam(value = "clientPoPdf", required = false) MultipartFile clientPoPdf) throws Exception {
	    	 if (file.isEmpty()) {
	             return ResponseEntity.badRequest().body("Please upload a file.");
	         }

	         List<String> errors = excelProcessingService.parseExcelFile(file, clientPoPdf);

	         if (!errors.isEmpty()) {
	             return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errors);
	         }

	         return ResponseEntity.ok("File uploaded and processed successfully.");
	    }
	    
	    @GetMapping("/api/get_user_list")
		public ResponseEntity<?> getUserList(Model model) {
			List<User> userList = userService.getAllUsers();
			return new ResponseEntity<>(userList, HttpStatus.OK);
		}
	    
	    @PostMapping("/api/design/upload")
	    public ResponseEntity<?> designUpload(@RequestParam("file") MultipartFile file, @RequestParam("clientPONum") String clientPONum) throws Exception {
	    	 if (file.isEmpty()) {
	             return ResponseEntity.badRequest().body("Please upload a file.");
	         }

	         List<String> errors = designUploadService.processExcelFile(file,clientPONum);

	         if (!errors.isEmpty()) {
	             return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errors);
	         }

	         return ResponseEntity.ok("File uploaded and processed successfully.");
	    }
	    
	    
	    // ==================== AUDIT LOG ENDPOINTS ====================
	    
	    @GetMapping("/audit/sales-order")
	    public String salesOrderAuditPage(Model model) {
	        List<SalesOrderAudit> recentAudits = auditService.getAllAuditLogs();
	        model.addAttribute("audits", recentAudits);
	        model.addAttribute("actions", getAuditActions());
	        return "sales-order-audit";
	    }
	    
	    @GetMapping("/api/audit/sales-order/all")
	    public ResponseEntity<List<SalesOrderAudit>> getAllAuditLogs() {
	        List<SalesOrderAudit> audits = auditService.getAllAuditLogs();
	        return new ResponseEntity<>(audits, HttpStatus.OK);
	    }
	    
	    @GetMapping("/api/audit/sales-order/by-so-id")
	    public ResponseEntity<List<SalesOrderAudit>> getAuditBySalesOrderId(@RequestParam("salesOrderId") String salesOrderId) {
	        List<SalesOrderAudit> audits = auditService.getAuditBySalesOrderId(salesOrderId);
	        return new ResponseEntity<>(audits, HttpStatus.OK);
	    }
	    
	    @GetMapping("/api/audit/sales-order/by-user")
	    public ResponseEntity<List<SalesOrderAudit>> getAuditByUser(@RequestParam("performedBy") String performedBy) {
	        List<SalesOrderAudit> audits = auditService.getAuditByPerformedBy(performedBy);
	        return new ResponseEntity<>(audits, HttpStatus.OK);
	    }
	    
	    @GetMapping("/api/audit/sales-order/by-action")
	    public ResponseEntity<List<SalesOrderAudit>> getAuditByAction(@RequestParam("action") String action) {
	        List<SalesOrderAudit> audits = auditService.getAuditByAction(action);
	        return new ResponseEntity<>(audits, HttpStatus.OK);
	    }
	    
	    @GetMapping("/api/audit/sales-order/search")
	    public ResponseEntity<List<SalesOrderAudit>> searchAuditLogs(
	            @RequestParam(value = "salesOrderId", required = false) String salesOrderId,
	            @RequestParam(value = "performedBy", required = false) String performedBy,
	            @RequestParam(value = "action", required = false) String action,
	            @RequestParam(value = "startDate", required = false) String startDate,
	            @RequestParam(value = "endDate", required = false) String endDate) {
	        
	        try {
	            java.sql.Timestamp startTimestamp = null;
	            java.sql.Timestamp endTimestamp = null;
	            
	            if (startDate != null && !startDate.isEmpty()) {
	                startTimestamp = java.sql.Timestamp.valueOf(startDate + " 00:00:00");
	            }
	            if (endDate != null && !endDate.isEmpty()) {
	                endTimestamp = java.sql.Timestamp.valueOf(endDate + " 23:59:59");
	            }
	            
	            List<SalesOrderAudit> audits = auditService.getAuditByMultipleCriteria(
	                salesOrderId, performedBy, action, startTimestamp, endTimestamp);
	            
	            return new ResponseEntity<>(audits, HttpStatus.OK);
	        } catch (Exception e) {
	            log.error("Error searching audit logs", e);
	            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
	        }
	    }	    
	    private List<String> getAuditActions() {
	        List<String> actions = new ArrayList<>();
	        actions.add("CREATE");
	        actions.add("UPDATE");
	        actions.add("ADDRESS_UPDATED");
	        actions.add("CREATE_SALES_ITEM");
	        actions.add("UPDATE_SALES_ITEM");
	        actions.add("DELETE_SALES_ITEM");
	        actions.add("CREATE_DESIGN");
	        actions.add("DELETE_ITEM");
	        return actions;
	    }   
}
