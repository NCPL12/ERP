package com.ncpl.sales.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Month;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TimeZone;

import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import javax.persistence.TypedQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.servlet.http.HttpSession;

import javax.persistence.criteria.CriteriaQuery;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.query.AuditEntity;
import org.hibernate.envers.query.AuditQuery;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.ncpl.common.Constants;
import com.ncpl.sales.generator.FileNameGenerator;
import com.ncpl.sales.model.DeliveryChallan;
import com.ncpl.sales.model.DeliveryChallanItems;
import com.ncpl.sales.model.DesignItems;
import com.ncpl.sales.model.FileEntity;
import com.ncpl.sales.model.Grn;
import com.ncpl.sales.model.GrnItems;
import com.ncpl.sales.model.Invoice;
import com.ncpl.sales.model.ItemMaster;
import com.ncpl.sales.model.ItemsWithMinQty;
import com.ncpl.sales.model.Party;
import com.ncpl.sales.model.PurchaseItem;
import com.ncpl.sales.model.PurchaseOrder;
import com.ncpl.sales.model.SalesItem;
import com.ncpl.sales.model.Role;
import com.ncpl.sales.model.SalesOrder;
import com.ncpl.sales.model.SalesOrderDesign;
import com.ncpl.sales.model.Stages;
import com.ncpl.sales.model.Stock;
import com.ncpl.sales.model.Supplier;
import com.ncpl.sales.model.Units;
import com.ncpl.sales.security.User;
import com.ncpl.sales.security.UserService;
import com.ncpl.sales.repository.DeliveryChallanItemsRepo;
import com.ncpl.sales.repository.DeliveryChallanRepo;
import com.ncpl.sales.repository.FileRepo;
import com.ncpl.sales.repository.GrnItemRepo;
import com.ncpl.sales.repository.ItemsWithMinQtyRepo;
import com.ncpl.sales.repository.PurchaseItemRepo;
import com.ncpl.sales.repository.PurchaseRepo;
import com.ncpl.sales.repository.SalesItemRepo;
import com.ncpl.sales.repository.SalesOrderDesignItemsRepo;
import com.ncpl.sales.repository.SalesRepo;
import com.ncpl.sales.util.DateConverterUtil;
import java.util.stream.Collectors;

@SuppressWarnings({ "rawtypes", "unchecked", "unused" })
@Service
public class SalesService {

	private static final Logger log = LoggerFactory.getLogger(SalesService.class);

	@Autowired
	private SalesRepo salesrepo;

	@Autowired
	private SalesItemRepo salesItemrepo;

	@PersistenceContext
	private EntityManager em;

	@Autowired
	CityService cityservice;
	@Autowired
	PartyService partyService;
	@Autowired
	PurchaseItemService purchaseItemService;
	@Autowired
	DeliveryChallanService dcService;
	@Autowired
	ItemMasterService itemService;
	@Autowired
	GrnService grnService;
	@Autowired
	StockService stockService;
	@Autowired
	DateConverterUtil convertDate;
	@Autowired
	GrnItemRepo grnItemRepo;
	@Autowired
	SalesOrderDesignService soDesignService;
	@Autowired
	PurchaseRepo purchaseRepo;
	@Autowired
	EmailService emailService;

	@Autowired
	com.ncpl.sales.repository.SalesOrderPaymentTermRepo paymentTermRepo;

	private static final java.util.List<Integer> PAYMENT_PERIODS = java.util.Arrays.asList(15, 30, 45, 60, 90, 100);

	/** Parses and validates the payment-terms JSON posted by the SO screen: seven stage % that total 100, a period, PDC. */
	public com.ncpl.sales.model.SalesOrderPaymentTerm parsePaymentTerms(String json) {
		if (json == null || json.trim().isEmpty()) {
			throw new IllegalArgumentException("Payment terms are required.");
		}
		java.util.Map<?, ?> m;
		try {
			m = new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, java.util.Map.class);
		} catch (Exception e) {
			throw new IllegalArgumentException("Payment terms are invalid.");
		}
		com.ncpl.sales.model.SalesOrderPaymentTerm t = new com.ncpl.sales.model.SalesOrderPaymentTerm();
		t.setAdvance(pct(m.get("adv")));
		t.setTdsDrawing(pct(m.get("tds")));
		t.setAgainstSupply(pct(m.get("sup")));
		t.setAgainstInstallation(pct(m.get("ins")));
		t.setAgainstTesting(pct(m.get("tst")));
		t.setHandover(pct(m.get("hov")));
		t.setRetention(pct(m.get("ret")));
		java.math.BigDecimal total = t.getAdvance().add(t.getTdsDrawing()).add(t.getAgainstSupply())
				.add(t.getAgainstInstallation()).add(t.getAgainstTesting()).add(t.getHandover()).add(t.getRetention());
		if (total.compareTo(new java.math.BigDecimal("100")) != 0) {
			throw new IllegalArgumentException("Payment terms must total 100% (now " + total.stripTrailingZeros().toPlainString() + "%).");
		}
		int days = m.get("days") instanceof Number ? ((Number) m.get("days")).intValue() : 0;
		if (!PAYMENT_PERIODS.contains(days)) {
			throw new IllegalArgumentException("Select a payment period (15/30/45/60/90/100 days).");
		}
		t.setPaymentPeriodDays(days);
		t.setPdc(Boolean.TRUE.equals(m.get("pdc")));
		return t;
	}

	private static java.math.BigDecimal pct(Object v) {
		java.math.BigDecimal b = v instanceof Number ? new java.math.BigDecimal(v.toString()) : java.math.BigDecimal.ZERO;
		if (b.signum() < 0 || b.compareTo(new java.math.BigDecimal("100")) > 0) {
			throw new IllegalArgumentException("Each payment term must be between 0 and 100%.");
		}
		return b.setScale(2, java.math.RoundingMode.HALF_UP);
	}

	/** Insert, or update when the SO already has terms. */
	public void savePaymentTerms(SalesOrder so, com.ncpl.sales.model.SalesOrderPaymentTerm t) {
		com.ncpl.sales.model.SalesOrderPaymentTerm row = paymentTermRepo.findBySalesOrder_Id(so.getId())
				.orElseGet(com.ncpl.sales.model.SalesOrderPaymentTerm::new);
		row.setSalesOrder(so);
		row.setAdvance(t.getAdvance());
		row.setTdsDrawing(t.getTdsDrawing());
		row.setAgainstSupply(t.getAgainstSupply());
		row.setAgainstInstallation(t.getAgainstInstallation());
		row.setAgainstTesting(t.getAgainstTesting());
		row.setHandover(t.getHandover());
		row.setRetention(t.getRetention());
		row.setPaymentPeriodDays(t.getPaymentPeriodDays());
		row.setPdc(t.isPdc());
		paymentTermRepo.save(row);
	}

	/** Same keys the SO screen posts (adv, tds, sup, ins, tst, hov, ret, days, pdc); empty map when none saved. */
	public java.util.Map<String, Object> getPaymentTerms(String soId) {
		java.util.Map<String, Object> out = new java.util.HashMap<>();
		paymentTermRepo.findBySalesOrder_Id(soId).ifPresent(t -> {
			out.put("adv", t.getAdvance());
			out.put("tds", t.getTdsDrawing());
			out.put("sup", t.getAgainstSupply());
			out.put("ins", t.getAgainstInstallation());
			out.put("tst", t.getAgainstTesting());
			out.put("hov", t.getHandover());
			out.put("ret", t.getRetention());
			out.put("days", t.getPaymentPeriodDays());
			out.put("pdc", t.isPdc());
		});
		return out;
	}
	@Autowired
	PurchaseItemRepo poItemRepo;
	@Autowired
	DeliveryChallanItemsRepo dcItemRepo;
	@Autowired
	SalesOrderDesignItemsRepo designItemRepo;
	@Autowired
	DeliveryChallanRepo dcRepo;
	@Autowired
	ItemsWithMinQtyRepo itemsWithMinQtyRepo;
	@Autowired
	FileRepo fileRepository;
	@Autowired
	SalesOrderAuditService auditService;
	@Autowired
	UserService userService;
	@Autowired
	com.ncpl.sales.repository.RoleRepo roleRepo;
	@Autowired
	com.ncpl.sales.security.UserRepo userRepo;
	@org.springframework.beans.factory.annotation.Value("${app.base-url:http://localhost:8080/ncpl-sales}")
	String appBaseUrl;

	FileNameGenerator fileNameGenerator = new FileNameGenerator();
	String fileName = fileNameGenerator.generateFileNameAsDate() + "sales_list_.xlsx";
	String filePath = Constants.FILE_LOCATION + File.separator + fileName;

	private static String fmtPoDateForLog(Date d) {
		if (d == null) {
			return "null";
		}
		SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss z");
		f.setTimeZone(TimeZone.getTimeZone("Asia/Kolkata"));
		return f.format(d);
	}

	private static void consoleDiag(String msg) {
		System.out.println(msg);
	}

	public List<SalesOrder> getSalesOrderList() {
		boolean archive;
		List<SalesOrder> salesOrderList = salesrepo.findAllSalesOrder();
		return salesOrderList;

	}

	public List<SalesOrder> findAllSalesOrderList() {
		boolean archive;
		List<SalesOrder> salesOrderList = salesrepo.findAll();
		return salesOrderList;

	}

	public List<SalesOrder> getSalesListByPartyId(String partyId) {
		List<SalesOrder> salesOrderList = salesrepo.getSalesListByPartyId(partyId);
		return salesOrderList;
	}

	public List<SalesOrder> getSalesListByParty(String partyId) {
		List<SalesOrder> salesOrderList = salesrepo.getSalesListByParty(partyId);
		return salesOrderList;
	}

	public List<Object[]> getDcClientPoOptions() {
		return salesrepo.findDcClientPoOptions();
	}

	// Saving SalesOrder to a repository
	private java.util.Map<String, String> openedRows(SalesOrder order) {
		java.util.Map<String, String> rows = new java.util.LinkedHashMap<>();
		rows.put("", com.ncpl.sales.util.OpenedState.row(order.getClientPoNumber(), order.getGrandTotal()));
		if (order.getItems() != null) {
			for (SalesItem i : order.getItems()) {
				rows.put(i.getId(), com.ncpl.sales.util.OpenedState.row(i.getSlNo(), i.getDescription(), i.getModelNo(),
						i.getHsnCode(), i.getServicehsnCode(), i.getQuantity(), i.getAmendedQuantity(),
						i.getItem_units() == null ? null : i.getItem_units().getId(), i.getUnitPrice(),
						i.getServicePrice(), i.getAmount()));
			}
		}
		return rows;
	}

	/** Goes into the edit screen, to be compared when it is submitted. */
	public String openedState(SalesOrder order) {
		return com.ncpl.sales.util.OpenedState.encode(openedRows(order));
	}

	public boolean changedSinceOpened(String soId, String opened, java.util.Collection<String> submittedIds) {
		if (soId == null || soId.isEmpty()) {
			return false;
		}
		Optional<SalesOrder> order = salesrepo.findById(soId);
		return order.isPresent() && com.ncpl.sales.util.OpenedState.changed(opened, openedRows(order.get()), submittedIds);
	}

	/**
	 * Why this Client PO number may not be saved, or null if it may. One number belongs to one Sales Order;
	 * Non Billable repeats, and an order keeping its own number is never blocked.
	 */
	// shortcut: checked before saving, not by a database constraint, so two saves in the same instant can both pass
	public String duplicateClientPoError(String clientPoNumber, String soId) {
		String po = clientPoNumber == null ? "" : clientPoNumber.trim();
		if (po.isEmpty() || isNonBillablePo(po)) {
			return null;
		}
		if (soId != null && !soId.isEmpty()) {
			Optional<SalesOrder> current = salesrepo.findById(soId);
			if (current.isPresent() && current.get().getClientPoNumber() != null
					&& po.equalsIgnoreCase(current.get().getClientPoNumber().trim())) {
				return null;
			}
		}
		return salesrepo.existsByClientPoNumberIgnoreCase(po)
				? "Client PO Number " + po + " already exists. The Sales Order was not saved." : null;
	}

	public SalesOrder savesales(SalesOrder salesorder, String partyId) throws Exception {
		SalesOrder soObj;
		// Setting the total Items or quantity Size
		Party party = partyService.getPartyById(partyId);
		salesorder.setParty(party);
		salesorder.setClientPoNumber(salesorder.getClientPoNumber().trim());
		salesorder.setOtherTermsAndConditions(salesorder.getOtherTermsAndConditions().trim());
		log.info("[CLIENT_PO_DATE] savesales start | soId={} (empty=new) | incoming clientPoDate={}",
				salesorder.getId(), fmtPoDateForLog(salesorder.getClientPoDate()));
		consoleDiag(String.format("[CLIENT_PO_DATE] savesales start | soId=%s (empty=new) | incoming clientPoDate=%s",
				salesorder.getId(), fmtPoDateForLog(salesorder.getClientPoDate())));
		ArrayList<SalesItem> itemList= new ArrayList<SalesItem>();
		if(salesorder.getItems()!=null) {
			salesorder.setTotalItems(salesorder.getItems().size());
			
			
			
			List<SalesItem> salesItemList = salesorder.getItems();
			for (SalesItem salesItem : salesItemList) {
				Long unitId = Long.parseLong(salesItem.getUnit());
				Optional<Units> unitObj = itemService.getUnitsById(unitId);
			    salesItem.setItem_units(unitObj.get());
				salesItem.setSalesOrder(salesorder);
				
				// ❌ REMOVED: Manual save - JPA cascade will save via SalesOrder
				// salesItemrepo.save(salesItem);
			}
			
			
			itemList.addAll(salesItemList);
			
			salesorder.setItems(salesItemList);
		}else {
			salesorder.setItems(itemList);
		}

		if(salesorder.getId().isEmpty()) {
			soObj=salesrepo.save(salesorder);
			// Log audit for new sales order creation
			try {
				auditService.logSalesOrderCreation(soObj, getCurrentUser(), null);
				auditService.logCreatedSalesItemsAfterSave(soObj, getCurrentUser(), null);
			} catch (Exception e) {
				System.err.println("Error logging audit for sales order creation: " + e.getMessage());
			}

			//Map<String, Object> emailContents = null;
			//SalesOrder salesOrderObj = salesrepo.getSalesOrderByClientPoNumber(salesorder.getClientPoNumber());
			//emailContents = salesorderDetails(salesorder.getClientPoNumber(), salesorder.getClientPoDate(),salesOrderObj.getGrandTotal(), party.getPartyName(),salesOrderObj.getGst());
			//emailService.sendSalesOrderEmailToServer(emailContents);
		} else {
			// Capture old state IMMEDIATELY before any modifications
			Optional<SalesOrder> existingOrder = getSalesOrderById(salesorder.getId());
			SalesOrder oldOrder = existingOrder.get();

			// Sales line snapshots (@Where archive=0 — same as persisted collection visibility)
			java.util.Map<String, java.util.Map<String, Object>> oldItemSnapshots = java.util.Collections.emptyMap();
			try {
				if (oldOrder.getItems() != null) {
					oldOrder.getItems().size();
					oldItemSnapshots = auditService.buildSalesItemSnapshotMap(oldOrder.getItems());
				}
			} catch (Exception e) {
				log.warn("Could not snapshot sales items before save: {}", e.getMessage());
			}

			// Quantity of a locked item (PO/DC already created) may change only for a role with the flag.
			preserveAmendmentForNonPermittedUser(oldOrder, salesorder);
			enforceLockedQtyRule(oldOrder, salesorder);
			
			// Create a defensive copy of old values to ensure they don't get modified
			SalesOrder oldOrderCopy = createSalesOrderCopy(oldOrder);
			
			Date createdDate = oldOrder.getCreated();
			salesorder.setCreated(createdDate);
			// Preserve the original creator — frontend payload does not send createdBy,
			// so without this @PreUpdate sees null and overwrites it with the current user.
			if (oldOrder.getCreatedBy() != null) {
				salesorder.setCreatedBy(oldOrder.getCreatedBy());
			}

			// Preserve createdBy for existing sales items (same reason as above)
			if (oldOrder.getItems() != null && salesorder.getItems() != null) {
				java.util.Map<String, String> existingItemCreatedBy = new java.util.HashMap<>();
				for (SalesItem oldItem : oldOrder.getItems()) {
					if (oldItem.getId() != null && oldItem.getCreatedBy() != null) {
						existingItemCreatedBy.put(oldItem.getId(), oldItem.getCreatedBy());
					}
				}
				for (SalesItem item : salesorder.getItems()) {
					if (item.getId() != null && existingItemCreatedBy.containsKey(item.getId())) {
						item.setCreatedBy(existingItemCreatedBy.get(item.getId()));
					}
				}
			}

			if (salesorder.getClientPoDate() == null && oldOrder.getClientPoDate() != null) {
				salesorder.setClientPoDate(oldOrder.getClientPoDate());
				log.info("[CLIENT_PO_DATE] savesales update | request had null clientPoDate; kept DB value {}",
						fmtPoDateForLog(oldOrder.getClientPoDate()));
				consoleDiag("[CLIENT_PO_DATE] savesales update | request had null clientPoDate; kept DB value "
						+ fmtPoDateForLog(oldOrder.getClientPoDate()));
			} else if (salesorder.getClientPoDate() == null && oldOrder.getClientPoDate() == null) {
				log.warn("[CLIENT_PO_DATE] savesales update | clientPoDate still null (request and DB both null)");
				consoleDiag("[CLIENT_PO_DATE] savesales update | clientPoDate still null (request and DB both null)");
			}

			// Prevent stale/partial submissions from silently unlinking items that exist
			// in the DB but weren't included in this request (e.g. added by another tab
			// after this form was loaded). Deletion goes through the dedicated, guarded
			// /api/salesItem/delete endpoint, not through omission here.
			if (oldOrder.getItems() != null) {
				List<SalesItem> mergedItems = new ArrayList<SalesItem>();
				java.util.Set<String> submittedIds = new java.util.HashSet<>();
				if (salesorder.getItems() != null) {
					mergedItems.addAll(salesorder.getItems());
					for (SalesItem item : salesorder.getItems()) {
						if (item.getId() != null) {
							submittedIds.add(item.getId());
						}
					}
				}
				for (SalesItem oldItem : oldOrder.getItems()) {
					if (oldItem.getId() != null && !submittedIds.contains(oldItem.getId())) {
						oldItem.setSalesOrder(salesorder);
						mergedItems.add(oldItem);
					}
				}
				salesorder.setItems(mergedItems);
			}

			soObj = salesrepo.save(salesorder);
			
			// Log audit for sales order update + line-item diffs
			try {
				auditService.logSalesOrderUpdate(oldOrderCopy, soObj, getCurrentUser(), null);
				if (soObj.getItems() != null) {
					soObj.getItems().size();
				}
				java.util.Map<String, java.util.Map<String, Object>> newItemSnapshots = auditService
						.buildSalesItemSnapshotMap(soObj.getItems());
				auditService.diffAndLogSalesItemChanges(soObj.getId(), oldItemSnapshots, newItemSnapshots,
						getCurrentUser(), null);
				notifyAmendmentMail(oldItemSnapshots, soObj);
			} catch (Exception e) {
				System.err.println("Error logging audit for sales order update: " + e.getMessage());
				e.printStackTrace();
			}
			//SalesExcel.buildExcelDocument(soObj,filePath);
			//Map<String, Object> emailContents = null;
			//SalesOrder salesOrderObj = salesrepo.getSalesOrderByClientPoNumber(salesorder.getClientPoNumber());
			//emailContents = salesorderupdatedDetails(salesorder.getClientPoNumber(), salesorder.getClientPoDate(),salesOrderObj.getGrandTotal(), party.getPartyName(),salesOrderObj.getGst());
			//emailService.sendSOEmailToServer(emailContents);
		}

		Stages status = Stages.DESIGN;
		updateSoStatus(status, soObj.getId(), false);

		log.info("[CLIENT_PO_DATE] savesales done | soId={} | persisted clientPoDate={}",
				soObj.getId(), fmtPoDateForLog(soObj.getClientPoDate()));
		consoleDiag(String.format("[CLIENT_PO_DATE] savesales done | soId=%s | persisted clientPoDate=%s",
				soObj.getId(), fmtPoDateForLog(soObj.getClientPoDate())));

		return soObj;

	}

	/** True when the logged-in user's role has "edit SO quantity on locked items" enabled. */
	public boolean currentUserCanEditLockedQty() {
		try {
			User user = userService.getCurrentUser();
			if (user == null || user.getRole() == null) {
				return false;
			}
			Role role = roleRepo.findByName(user.getRole());
			return role != null && role.isSalesQtyEditOnLocked();
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * After an SO save: if any AMDQTY changed, mail the recipient chosen on the actor's role
	 * (Roles & Access) the changed items and a link to the amendment view. Never fails the save.
	 */
	private void notifyAmendmentMail(Map<String, Map<String, Object>> oldSnap, SalesOrder so) {
		try {
			if (oldSnap == null || so.getItems() == null) {
				return;
			}
			List<String> lines = new ArrayList<>();
			for (SalesItem it : so.getItems()) {
				Map<String, Object> o = it.getId() == null ? null : oldSnap.get(it.getId());
				if (o == null || o.get("amendedQuantity") == null) {
					continue;
				}
				float oldAmd = ((Number) o.get("amendedQuantity")).floatValue();
				if (Float.compare(oldAmd, it.getAmendedQuantity()) == 0) {
					continue;
				}
				lines.add(String.format("%s : AMDQTY %s -> %s, Total %s -> %s", it.getDescription(),
						oldAmd, it.getAmendedQuantity(), o.get("quantity"), it.getQuantity()));
			}
			if (lines.isEmpty()) {
				return;
			}
			User actor = userService.getCurrentUser();
			if (actor == null || actor.getRole() == null) {
				return;
			}
			Role role = roleRepo.findByName(actor.getRole());
			if (role == null || role.getAmendmentMailUsername() == null) {
				return;
			}
			User recipient = userRepo.findUserByUserName(role.getAmendmentMailUsername());
			if (recipient == null || recipient.getEmailId() == null || recipient.getEmailId().trim().isEmpty()) {
				return;
			}
			String link = appBaseUrl + "/amendment/" + so.getId();
			String subject = "Amended quantity - SO " + so.getId() + " (Client PO " + so.getClientPoNumber() + ")";
			String body = "Amended quantities were added by " + actor.getUsername() + ":\n\n"
					+ String.join("\n", lines) + "\n\nView and add design: " + link + "\n";
			// Send in the background so a slow or unreachable SMTP server never delays the SO save.
			final String to = recipient.getEmailId().trim();
			java.util.concurrent.CompletableFuture.runAsync(() -> {
				try {
					emailService.sendErrorAlert(to, subject, body);
				} catch (Exception ex) {
					log.warn("Amendment mail not sent to {}: {}", to, ex.getMessage());
				}
			});
		} catch (Exception e) {
			log.warn("Amendment mail not sent: {}", e.getMessage());
		}
	}

	/**
	 * The user saw the PDF amount and the SO amount in the popup and chose to proceed: mail the people configured
	 * (role-management > Configure) for the saving user's role. Does nothing when not configured; never fails the save.
	 */
	public void sendAmountDiscrepancyMail(SalesOrder so, double pdfAmount) {
		try {
			User actor = userService.getCurrentUser();
			if (actor == null || actor.getRole() == null) {
				return;
			}
			Role role = roleRepo.findByName(actor.getRole());
			if (role == null || !role.isDiscrepancyMailEnabled() || role.getDiscrepancyMailUsernames() == null) {
				return;
			}
			List<String> emails = new ArrayList<>();
			for (String username : role.getDiscrepancyMailUsernames().split(",")) {
				User u = userRepo.findUserByUserName(username.trim());
				if (u != null && u.getEmailId() != null && !u.getEmailId().trim().isEmpty()) {
					emails.add(u.getEmailId().trim());
				}
			}
			if (emails.isEmpty()) {
				return;
			}
			String party = so.getParty() == null ? "" : so.getParty().getPartyName();
			String subject = "Amount discrepancy - SO " + so.getId() + " (Client PO " + so.getClientPoNumber() + ")";
			String body = "The Sales Order amount does not match the Client PO PDF. " + actor.getUsername()
					+ " reviewed both values and chose to proceed.\n\n"
					+ "Sales Order : " + so.getId() + "\n"
					+ "Client PO   : " + so.getClientPoNumber() + "\n"
					+ "Party       : " + party + "\n\n"
					+ "Amount in PDF          : " + String.format("%,.2f", pdfAmount) + "\n"
					+ "SO total (excl. GST)   : " + String.format("%,.2f", so.getTotal()) + "\n"
					+ "SO grand total (+ GST) : " + String.format("%,.2f", so.getGrandTotal()) + "\n";
			final String to = String.join(",", emails);
			java.util.concurrent.CompletableFuture.runAsync(() -> {
				try {
					emailService.sendErrorAlert(to, subject, body);
				} catch (Exception ex) {
					log.warn("Amount discrepancy mail not sent to {}: {}", to, ex.getMessage());
				}
			});
		} catch (Exception e) {
			log.warn("Amount discrepancy mail not sent: {}", e.getMessage());
		}
	}

	/** AMDQTY (amendment) may be changed only by a role with the permission; others keep the stored value. */
	private void preserveAmendmentForNonPermittedUser(SalesOrder oldOrder, SalesOrder newOrder) {
		if (oldOrder.getItems() == null || newOrder.getItems() == null || currentUserCanEditLockedQty()) {
			return;
		}
		Map<String, Float> oldAmd = new HashMap<>();
		for (SalesItem it : oldOrder.getItems()) {
			if (it.getId() != null) {
				oldAmd.put(it.getId(), it.getAmendedQuantity());
			}
		}
		for (SalesItem it : newOrder.getItems()) {
			if (it.getId() != null && oldAmd.containsKey(it.getId())) {
				it.setAmendedQuantity(oldAmd.get(it.getId()));
			}
		}
	}

	/** Rejects a quantity change on a locked sales item unless the current user's role allows it. */
	private void enforceLockedQtyRule(SalesOrder oldOrder, SalesOrder newOrder) {
		if (oldOrder.getItems() == null || newOrder.getItems() == null) {
			return;
		}
		Map<String, Float> oldQty = new HashMap<>();
		for (SalesItem it : oldOrder.getItems()) {
			if (it.getId() != null) {
				oldQty.put(it.getId(), it.getQuantity());
			}
		}
		List<String> changedIds = new ArrayList<>();
		for (SalesItem it : newOrder.getItems()) {
			if (it.getId() != null && oldQty.containsKey(it.getId())
					&& Float.compare(oldQty.get(it.getId()), it.getQuantity()) != 0) {
				changedIds.add(it.getId());
			}
		}
		if (changedIds.isEmpty()) {
			return;
		}
		Set<String> locked = checkForDcExistsBulk(changedIds);
		boolean changesLockedItem = changedIds.stream().anyMatch(locked::contains);
		if (changesLockedItem && !currentUserCanEditLockedQty()) {
			throw new IllegalArgumentException(
					"Quantity of a sales item with a PO/DC already created can only be changed by a role that has permission");
		}
	}

	private String getCurrentUser() {
		try {
			User user = userService.getCurrentUser();
			return user != null ? user.getUsername() : "system";
		} catch (Exception e) {
			return "system";
		}
	}

	private Map<String, Object> salesorderupdatedDetails(String clientPoNo, Date clientPoDate, double clientPoValue,
			String partyName, float gst) {
		String s = formatLakh(clientPoValue);
		DecimalFormat df = new DecimalFormat("#,###.00");
		Locale indiaLocale = new Locale("en", "IN");
		NumberFormat india = NumberFormat.getCurrencyInstance(indiaLocale);
		String dateFormatting = new SimpleDateFormat("dd-MM-yyyy").format(clientPoDate);
		Map<String, Object> emailContents = new HashMap<String, Object>();
		emailContents.put("subject", "SO Updated with " + clientPoNo);
		emailContents.put("template", "salesorder-created.html");
		emailContents.put("content", "Sales order Updated");
		emailContents.put("to1", "anitha@tek-nika.com");
		emailContents.put("to2", "anitha@tek-nika.com");
		emailContents.put("to3", "anitha@tek-nika.com");
		emailContents.put("to4", "anitha@tek-nika.com");
		emailContents.put("to5", "anitha@tek-nika.com");
//		emailContents.put("to1", "sunil@tek-nika.com");
//		emailContents.put("to2", "sunil@tek-nika.com");
//		emailContents.put("to3", "sunil@tek-nika.com");
		String gstAmount = formatLakh(gst);
		String total=formatLakh(clientPoValue-gst);
		emailContents.put("month", Constants.currentDate());
		emailContents.put("clientPo", clientPoNo);
		emailContents.put("clientPoDate", dateFormatting);
		emailContents.put("clientPoTotal", s);
		emailContents.put("gstAmount", gstAmount);
		emailContents.put("clientPoValueWithoutGst", total);
		// emailContents.put("clientPoValue", df.format(clientPoValue));
		emailContents.put("partyName", partyName);
		emailContents.put("attachment", filePath); 
		return emailContents;
	}

	private Map<String, Object> salesorderDetails(String clientPoNo, Date clientPoDate, double clientPoValue,
			String partyName, float gst) {
		String s = formatLakh(clientPoValue);
		DecimalFormat df = new DecimalFormat("#,###.00");
		Locale indiaLocale = new Locale("en", "IN");
		NumberFormat india = NumberFormat.getCurrencyInstance(indiaLocale);
		String dateFormatting = new SimpleDateFormat("dd-MM-yyyy").format(clientPoDate);
		Map<String, Object> emailContents = new HashMap<String, Object>();
		emailContents.put("subject", "SO Created with " + clientPoNo);
		emailContents.put("template", "salesorder-created.html");
		emailContents.put("content", "Sales order Created");
		emailContents.put("to1", "anitha@tek-nika.com");
		emailContents.put("to2", "anitha@tek-nika.com");
		emailContents.put("to3", "anitha@tek-nika.com");
		emailContents.put("to4", "anitha@tek-nika.com");
		emailContents.put("to5", "anitha@tek-nika.com");
//		emailContents.put("to1", "sunil@tek-nika.com");
//		emailContents.put("to2", "sunil@tek-nika.com");
//		emailContents.put("to3", "sunil@tek-nika.com");
		String gstAmount = formatLakh(gst);
		String total=formatLakh(clientPoValue-gst);
		emailContents.put("month", Constants.currentDate());
		emailContents.put("clientPo", clientPoNo);
		emailContents.put("clientPoDate", dateFormatting);
		emailContents.put("clientPoTotal", s);
		emailContents.put("gstAmount", gstAmount);
		emailContents.put("clientPoValueWithoutGst", total);
		// emailContents.put("clientPoValue", df.format(clientPoValue));
		emailContents.put("partyName", partyName);
		return emailContents;
	}

	private void updateSoStatus(Stages status, String soId) {
		updateSoStatus(status, soId, true);
	}
	
	private void updateSoStatus(Stages status, String soId, boolean logAudit) {
		Optional<SalesOrder> existingOrder = getSalesOrderById(soId);
		SalesOrder oldOrder = existingOrder.get(); // Capture old state before any changes
		
		// Create a new object for the update to avoid reference issues
		SalesOrder orderToUpdate = existingOrder.get();
		orderToUpdate.setStatus(status.name());
		SalesOrder newOrder = salesrepo.save(orderToUpdate);
		
		// Log audit for status update only if requested
		if (logAudit) {
			try {
				auditService.logSalesOrderUpdate(oldOrder, newOrder, getCurrentUser(), null);
			} catch (Exception e) {
				System.err.println("Error logging audit for status update: " + e.getMessage());
			}
		}
	}

	/**
	 * get list of salesItems
	 * 
	 * @param id
	 * @param className
	 * @return salesItemList
	 */
	public List<SalesItem> getSalesListById(List<String> id, String className) {
		if ("dc".equalsIgnoreCase(className)) {
			return getDcSalesItems(id);
		}
		// get list of sales order for all sales id
		List<SalesOrder> salesOrderListbyId = salesrepo.findSalesOrderById(id);
		ArrayList<SalesItem> itemList = new ArrayList<SalesItem>();
		// get list of items for each sales order
		List<SalesItem> salesItemList = null;
		for (SalesOrder salesOrder : salesOrderListbyId) {
				salesItemList = salesOrder.getItems();

				// Fetch design items for every sales item in one batched call (instead of one
				// call per sales item, each of which used to issue its own per-item queries),
				// and collect the set of item master ids referenced across all of them.
				List<String> salesItemIdList = new ArrayList<>();
				for (SalesItem salesItem : salesItemList) {
					salesItemIdList.add(salesItem.getId());
				}
				Map<String, List<DesignItems>> designItemsBySalesItemId = soDesignService.getSalesOrderDesignItemListBySalesItemIds(salesItemIdList);
				HashSet<String> itemMasterIds = new HashSet<>();
				for (List<DesignItems> designItemList : designItemsBySalesItemId.values()) {
					for (DesignItems designItems : designItemList) {
						itemMasterIds.add((String) designItems.get("itemMasterId"));
					}
				}

				// Batch-fetch item masters and matching suppliers once instead of per design item.
				Map<String, ItemMaster> itemMastersById = itemService.getItemsByIds(new ArrayList<>(itemMasterIds));
				Map<String, List<Supplier>> suppliersByItemId = itemService.findItemsForSelectedVendorByIds(new ArrayList<>(itemMasterIds), className);

				for (SalesItem salesItem : salesItemList) {
					salesItem.set("unitName",salesItem.getItem_units().getName());
					List<DesignItems> designItemList = designItemsBySalesItemId.get(salesItem.getId());
					ArrayList<DesignItems> vendoritemsList = new ArrayList<DesignItems>();
					for (DesignItems designItems : designItemList) {
						String designItemId=(String) designItems.get("itemMasterId");
						ItemMaster itemObj = itemMastersById.get(designItemId);
						designItems.set("tax",itemObj.getGst());
						designItems.set("itemName",itemObj.getItemName());
						designItems.set("unit",itemObj.getItem_units().getName());
						designItems.set("hsnCode",itemObj.getHsnCode());
						designItems.set("model",itemObj.getModel());
						List<Supplier> supplierList = suppliersByItemId.getOrDefault(designItemId, Collections.emptyList());
						if(supplierList.size()>0) {
							vendoritemsList.add(designItems);
						}
					}
					salesItem.set("designItems", designItemList);
					salesItem.set("soNum",salesItem.getSalesOrder().getId());
					salesItem.set("clientPo",salesItem.getSalesOrder().getClientPoNumber());
					salesItem.set("client",salesItem.getSalesOrder().getParty().getPartyName());
					salesItem.set("vendoritemsList", vendoritemsList);
				}
				itemList.addAll(salesItemList);
		}
		// this function is used in other places.so className is used to
		// differentiate.
		/*
		 * if (className.equalsIgnoreCase("dc")) {
		 * 
		 * for (SalesItem salesItem : salesItemList) { // get the list of dc items by
		 * salesItemId and check if the // total delivered qty is same as total sales
		 * item quantity List<DesignItems> designList=new ArrayList<>();
		 * SalesOrderDesign designObj =
		 * soDesignService.findSalesOrderDesignObjBysalesItemId(salesItem.getId());
		 * if(designObj!=null) { designList =designObj.getItems(); }
		 * List<DeliveryChallanItems> dcItemList =
		 * dcService.getDcItemListBySoItemId(salesItem.getId()); float todayQty = 0; for
		 * (DeliveryChallanItems dcItem : dcItemList) { todayQty = todayQty +
		 * dcItem.getTodaysQty();
		 * 
		 * }
		 * 
		 * // if the total quantity is equal to delivered quantity then // remove item
		 * from list if (todayQty == salesItem.getQuantity() && designList.size()==1) {
		 * itemList.remove(salesItem); } } }
		 */

		Collections.sort(itemList);
		return itemList;
	}
	
	public List<SalesItem> getSalesListBySalesOrderId(List<String> id, String className) {
		// get list of sales order for all sales id
		List<SalesOrder> salesOrderListbyId = salesrepo.findSalesOrderById(id);
		ArrayList<SalesItem> itemList = new ArrayList<SalesItem>();

		// fetch the sales items of every sales order in one batched query (with
		// salesOrder/party join-fetched so the rows below issue no extra queries)
		// instead of one query per sales order plus one extra query per item.
		Map<String, List<SalesItem>> salesItemsBySoId = new HashMap<String, List<SalesItem>>();
		HashSet<String> salesItemIds = new HashSet<String>();
		for (SalesOrder salesOrder : salesOrderListbyId) {
			salesItemsBySoId.put(salesOrder.getId(), new ArrayList<SalesItem>());
		}
		if (!salesItemsBySoId.isEmpty()) {
			for (SalesItem salesItem : salesItemrepo.findSalesItemsBySalesOrderIds(new ArrayList<String>(salesItemsBySoId.keySet()))) {
				List<SalesItem> soItems = salesItemsBySoId.get(salesItem.getSalesOrder().getId());
				if (soItems != null) {
					soItems.add(salesItem);
					salesItemIds.add(salesItem.getId());
				}
			}
		}

		// batch-fetch dc items, design items, item masters and matching suppliers
		// for all the sales items in a handful of queries instead of one query per
		// item (N+1).
		Map<String, List<DeliveryChallanItems>> dcItemsBySalesItemId = dcService.getDcItemListBySalesItemIds(new ArrayList<String>(salesItemIds));
		Map<String, List<DesignItems>> designItemsBySalesItemId = soDesignService.getSalesOrderDesignItemListBySalesItemIds(new ArrayList<String>(salesItemIds));
		HashSet<String> itemMasterIds = new HashSet<String>();
		for (List<DesignItems> designItemList : designItemsBySalesItemId.values()) {
			for (DesignItems designItems : designItemList) {
				itemMasterIds.add((String) designItems.get("itemMasterId"));
			}
		}
		Map<String, ItemMaster> itemMastersById = itemService.getItemsByIds(new ArrayList<String>(itemMasterIds));
		Map<String, List<Supplier>> suppliersByItemId = itemService.findItemsForSelectedVendorByIds(new ArrayList<String>(itemMasterIds), className);

		for (SalesOrder salesOrder : salesOrderListbyId) {
			List<SalesItem> salesItemList = salesItemsBySoId.get(salesOrder.getId());

			if (className.equalsIgnoreCase("dc")) {
				// dc branch only considers supply-price>0, non-archived items.
				for (SalesItem salesItem : salesItemList) {
					if (!(salesItem.getUnitPrice() > 0) || salesItem.isArchive()) {
						continue;
					}
					salesItem.set("unitName",salesItem.getItem_units().getName());
					List<DesignItems> designItemList = designItemsBySalesItemId.get(salesItem.getId());
					if(!designItemList.isEmpty()) {
						itemList.add(salesItem);
					}
					List<DeliveryChallanItems> dcItemList = dcItemsBySalesItemId.get(salesItem.getId());
					float todaysQty = 0;
					// if for dc item list is empty for the selected salesItemId then set
					// delivered qty to 0.
					if (dcItemList == null || dcItemList.isEmpty()) {
						todaysQty = 0;
						salesItem.set("todaysQty", todaysQty);
						salesItem.set("deliveredQty", todaysQty);
					} else {
						for (DeliveryChallanItems dcItem : dcItemList) {
							todaysQty = todaysQty + dcItem.getTodaysQty();

						}
						 if (todaysQty == salesItem.getQuantity()) {
							 itemList.remove(salesItem);
						 }
						salesItem.set("todaysQty", salesItem.getQuantity() - todaysQty);
						salesItem.set("deliveredQty", todaysQty);
					}
				}
			} else {
				for (SalesItem salesItem : salesItemList) {
					salesItem.set("unitName",salesItem.getItem_units().getName());

					// keep the same todaysQty/deliveredQty values that the single-item
					// lookup used to compute for every item.
					List<DeliveryChallanItems> dcItemList = dcItemsBySalesItemId.get(salesItem.getId());
					float todaysQty = 0;
					if (dcItemList == null || dcItemList.isEmpty()) {
						salesItem.set("todaysQty", 0);
						salesItem.set("deliveredQty", 0);
					} else {
						for (DeliveryChallanItems dcItem : dcItemList) {
							todaysQty = todaysQty + dcItem.getTodaysQty();
						}
						salesItem.set("todaysQty", salesItem.getQuantity() - todaysQty);
						salesItem.set("deliveredQty", todaysQty);
					}

					List<DesignItems> designItemList = designItemsBySalesItemId.get(salesItem.getId());
					ArrayList<DesignItems> vendoritemsList = new ArrayList<DesignItems>();
					for (DesignItems designItems : designItemList) {
						String designItemId=(String) designItems.get("itemMasterId");
						ItemMaster itemObj = itemMastersById.get(designItemId);
						designItems.set("tax",itemObj.getGst());
						designItems.set("itemName",itemObj.getItemName());
						designItems.set("unit",itemObj.getItem_units().getName());
						designItems.set("hsnCode",itemObj.getHsnCode());
						designItems.set("model",itemObj.getModel());
						List<Supplier> supplierList = suppliersByItemId.getOrDefault(designItemId, Collections.emptyList());
						if(supplierList.size()>0) {
							vendoritemsList.add(designItems);
						}
					}
					salesItem.set("designItems", designItemList);
					salesItem.set("soNum",salesItem.getSalesOrder().getId());
					salesItem.set("clientPo",salesItem.getSalesOrder().getClientPoNumber());
					salesItem.set("client",salesItem.getSalesOrder().getParty().getPartyName());
					salesItem.set("vendoritemsList", vendoritemsList);
				}
				itemList.addAll(salesItemList);
			}
		}
		// this function is used in other places.so className is used to
		// differentiate.
		/*
		 * if (className.equalsIgnoreCase("dc")) {
		 * 
		 * for (SalesItem salesItem : salesItemList) { // get the list of dc items by
		 * salesItemId and check if the // total delivered qty is same as total sales
		 * item quantity List<DesignItems> designList=new ArrayList<>();
		 * SalesOrderDesign designObj =
		 * soDesignService.findSalesOrderDesignObjBysalesItemId(salesItem.getId());
		 * if(designObj!=null) { designList =designObj.getItems(); }
		 * List<DeliveryChallanItems> dcItemList =
		 * dcService.getDcItemListBySoItemId(salesItem.getId()); float todayQty = 0; for
		 * (DeliveryChallanItems dcItem : dcItemList) { todayQty = todayQty +
		 * dcItem.getTodaysQty();
		 * 
		 * }
		 * 
		 * // if the total quantity is equal to delivered quantity then // remove item
		 * from list if (todayQty == salesItem.getQuantity() && designList.size()==1) {
		 * itemList.remove(salesItem); } } }
		 */

		Collections.sort(itemList);
		return itemList;
	}

	private List<SalesItem> getDcSalesItems(List<String> salesOrderIds) {
		if (salesOrderIds == null || salesOrderIds.isEmpty()) {
			return Collections.emptyList();
		}
		List<SalesItem> candidates = salesItemrepo.findDcSalesItems(salesOrderIds);
		if (candidates.isEmpty()) {
			return Collections.emptyList();
		}
		List<String> salesItemIds = candidates.stream().map(SalesItem::getId).collect(java.util.stream.Collectors.toList());
		Map<String, Float> deliveredByItem = new HashMap<>();
		for (Object[] row : dcItemRepo.findDeliveredQuantities(salesItemIds)) {
			deliveredByItem.put((String) row[0], ((Number) row[1]).floatValue());
		}
		List<SalesItem> result = new ArrayList<>();
		for (SalesItem item : candidates) {
			Float delivered = deliveredByItem.get(item.getId());
			if (delivered != null && delivered == item.getQuantity()) {
				continue;
			}
			item.set("unitName", item.getItem_units() == null ? "" : item.getItem_units().getName());
			item.set("deliveredQty", delivered == null ? 0f : delivered);
			// Preserve the existing no-delivery-history response (todaysQty = 0).
			item.set("todaysQty", delivered == null ? 0f : item.getQuantity() - delivered);
			result.add(item);
		}
		Collections.sort(result);
		return result;
	}

	public Optional<SalesOrder> getSalesOrderById(String salesOrderId) {
		Optional<SalesOrder> salesOrder = salesrepo.findById(salesOrderId);
		return salesOrder;
	}
	
	public Optional<SalesItem> getSalesItemObjById(String salesItemId) {
		Optional<SalesItem> salesItem = salesItemrepo.findById(salesItemId);
		return salesItem;
	}

	public Optional<SalesItem> getSalesItemById(String salesItemid, boolean value) {
		Optional<SalesItem> salesItem = salesItemrepo.findById(salesItemid);
		if (!salesItem.isPresent()) {
			return Optional.empty();
		}
		
		String clientId = salesItem.get().getSalesOrder().getParty().getId();
		// check for stock list while changing description in dc
		if (value) {
			Map<String, Object> map = dcService.checkForStockAvailable(salesItemid, clientId);

			if (map == null || map.isEmpty()) {
				return null;
			} else if (map.get("stockError") == "stockError") {

				salesItem.get().set("stockError", map.get("stockError"));
			} else if (map.get("mapDesign") == "mapDesign") {
				salesItem.get().set("mapDesign", map.get("mapDesign"));
			}
		}

		// get the list of delivery challan items by salesItem id
		List<DeliveryChallanItems> dcItemList = dcService.getDcItemListBySoItemId(salesItemid);
		float todaysQty = 0;
		// if for dc item list is empty for the selected salesItemId then set
		// delivered qty to 0.
		if (dcItemList.isEmpty()) {
			todaysQty = 0;
			salesItem.get().set("todaysQty", todaysQty);
			salesItem.get().set("deliveredQty", todaysQty);
		} else {
			for (DeliveryChallanItems dcItem : dcItemList) {
				todaysQty = todaysQty + dcItem.getTodaysQty();

			}
			salesItem.get().set("todaysQty", salesItem.get().getQuantity() - todaysQty);
			salesItem.get().set("deliveredQty", todaysQty);
		}

		return salesItem;
	}

	// For getting list of salesItems
	public List<SalesItem> getAllSalesItemList() {

		List<SalesItem> salesItemList = salesItemrepo.findAll();
		return salesItemList;
	}

	/**
	 * get Sales order list by party id
	 * 
	 * @param partyId
	 * @return salesOrderList
	 */
	public List<SalesOrder> getSalesOrderListByPartyId(String partyId) {
		List<SalesOrder> salesOrderList = salesrepo.getSalesOrdersByPartyId(partyId);
		return salesOrderList;
	}

	public List<SalesItem> getItemsWhereSupplyPriceIsGreaterThanZero(String salesOrderId) {
		// TODO Auto-generated method stub
		List<SalesItem> salesItemList = salesItemrepo.getSalesItemsBySalesOrderId(salesOrderId);
		return salesItemList;
	}

	public void deleteSalesItemById(String salesItemId) {
		// Block deletion if any DC items still reference this sales item
		List<DeliveryChallanItems> referencingDcItems = dcItemRepo.getDcItemListBySalesItemId(salesItemId);
		if (!referencingDcItems.isEmpty()) {
			String dcIds = referencingDcItems.stream()
					.filter(d -> d.getDeliveryChallan() != null)
					.map(d -> String.valueOf(d.getDeliveryChallan().getDcId()))
					.distinct()
					.collect(Collectors.joining(", "));
			throw new RuntimeException(
					"Cannot delete Sales Item " + salesItemId +
					" — it is referenced by " + referencingDcItems.size() + " DC item(s). DC IDs: " + dcIds);
		}

		// PO lines point at the sales item by id only, so nothing else would stop them being orphaned
		List<PurchaseItem> poItems = poItemRepo.findBySalesItemId(salesItemId);
		if (!poItems.isEmpty()) {
			String poNumbers = poItems.stream()
					.filter(p -> p.getPurchaseOrder() != null)
					.map(p -> p.getPurchaseOrder().getPoNumber())
					.distinct()
					.collect(Collectors.joining(", "));
			throw new RuntimeException("Cannot delete this item. It is on Purchase Order: " + poNumbers);
		}

		Optional<SalesItem> salesItem = salesItemrepo.findById(salesItemId);
		String salesOrderId = "UNKNOWN_SO";
		java.util.Map<String, Object> oldSnapshot = null;
		if (salesItem.isPresent()) {
			SalesItem si = salesItem.get();
			salesOrderId = si.getSalesOrder() != null ? si.getSalesOrder().getId() : "UNKNOWN_SO";
			oldSnapshot = auditService.toAuditMap(si);
		}
		salesItemrepo.deleteById(salesItemId);
		if (oldSnapshot != null) {
			try {
				java.util.Map<String, Object> removed = new java.util.HashMap<>();
				removed.put("removed", true);
				auditService.logSalesItemChange(salesOrderId, salesItemId,
						SalesOrderAuditService.ACTION_DELETE_SALES_ITEM, getCurrentUser(), oldSnapshot, removed,
						"Sales line deleted: " + salesItemId, null);
			} catch (Exception e) {
				log.warn("Audit log for delete sales item failed: {}", e.getMessage());
			}
		}
	}

	public List<SalesOrder> getSalesOrderListWithStatusNotClosed() {
		List<SalesOrder> salesList = getSalesOrderList();
		for (SalesOrder salesOrder : salesList) {
			updateSoStatusToWorkInProgress(salesOrder.getId());
		}

		/*
		 * CriteriaBuilder criteriaBuilder = em.getCriteriaBuilder();
		 * CriteriaQuery<Object[]> query = criteriaBuilder.createQuery(Object[].class);
		 * ArrayList<Object[]> salesOrderList = new ArrayList<Object[]>(); for
		 * (SalesOrder salesOrder : salesList) { String soNumber=salesOrder.getId();
		 * Root<SalesItem> salesItem = query.from(SalesItem.class); Expression<Float>
		 * totalQty = criteriaBuilder.sum(salesItem.get("quantity")).as(Float.class);
		 * List<DeliveryChallan> dc= dcService.getDcListBySoId(salesOrder.getId());
		 * if(!dc.isEmpty()) { Root<DeliveryChallanItems> dcItem =
		 * query.from(DeliveryChallanItems.class); Expression<Float> totalDeliverdQty =
		 * criteriaBuilder.sum(dcItem.get("deliveredQuantity")).as(Float.class);
		 * Predicate onStart = criteriaBuilder.notEqual(totalQty, totalDeliverdQty);
		 * query.multiselect(salesItem,totalQty).where(onStart);
		 * 
		 * TypedQuery<Object[]> typedQuery = em.createQuery(query); List<Object[]> list
		 * = typedQuery.getResultList(); salesOrderList.addAll(list); } }
		 */

		return salesList;
	}

	public void updateSoStatusToWorkInProgress(String soId) {
		Stages status = Stages.WORK_IN_PROGRESS;
		Optional<SalesOrder> salesOrder = getSalesOrderById(soId);
		List<SalesItem> items = salesOrder.get().getItems();
		ArrayList<SalesItem> soItems = new ArrayList<SalesItem>();
		for (SalesItem salesItem : items) {
			List<SalesOrderDesign> soDesignList = soDesignService.findSalesOrderDesignBysalesItemId(salesItem.getId());
			if (soDesignList.size() > 0) {
				soItems.add(salesItem);
			}
		}
		if (soItems.size() == items.size()) {
			SalesOrder oldOrder = salesOrder.get(); // Capture old state before any changes
			
			// Create a new object for the update to avoid reference issues
			SalesOrder orderToUpdate = salesOrder.get();
			orderToUpdate.setStatus(status.name());
			SalesOrder newOrder = salesrepo.save(orderToUpdate);
			
			// Log audit for status update to work in progress
			try {
				auditService.logSalesOrderUpdate(oldOrder, newOrder, getCurrentUser(), null);
			} catch (Exception e) {
				System.err.println("Error logging audit for work in progress status update: " + e.getMessage());
			}
		}

	}

	public List<SalesOrder> getAllSalesOrderList() {
		List<SalesOrder> salesList = getSalesOrderList();
		return salesList;
	}

	public List<PurchaseOrder> getAllPoBySalesOrderId(String salesOrderId) {
		Optional<SalesOrder> soObj = salesrepo.findById(salesOrderId);
		List<SalesItem> salesItemList = soObj.get().getItems();
		Set set = new HashSet();
		for (SalesItem salesItem : salesItemList) {
			List<PurchaseItem> purchaseItemList = purchaseItemService.getPurchaseItemsBySalesItemId(salesItem.getId());
			for (PurchaseItem poItem : purchaseItemList) {
				Optional<PurchaseOrder> po = purchaseRepo.findById(poItem.getPurchaseOrder().getPoNumber());
				set.add(po.get());
			}

		}
		ArrayList<PurchaseOrder> poList = new ArrayList<PurchaseOrder>(set);
		for (PurchaseOrder purchaseOrder : poList) {
			Party party = purchaseOrder.getParty();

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
			String partyName = party.getPartyName();
			partyName = partyName.replace("\"", "&");
			partyName = partyName.replace("'", "&");
			party.setPartyName(partyName);
		}

		return poList;
	}

	public List<Grn> getGrnListBySoId(String salesOrderId) {
		Optional<SalesOrder> soObj = salesrepo.findById(salesOrderId);
		List<SalesItem> salesItemList = soObj.get().getItems();
		Set set = new HashSet();
		ArrayList<Grn> grnList = new ArrayList<Grn>();
		for (SalesItem salesItem : salesItemList) {
			List<PurchaseItem> purchaseItemList = purchaseItemService.getPurchaseItemsBySalesItemId(salesItem.getId());
			for (PurchaseItem poItem : purchaseItemList) {
				Optional<PurchaseOrder> po = purchaseRepo.findById(poItem.getPurchaseOrder().getPoNumber());
				set.add(po.get());
			}
		}
		ArrayList<PurchaseOrder> poList = new ArrayList<PurchaseOrder>(set);
		for (PurchaseOrder purchaseOrder : poList) {
			List<Grn> list = grnService.findGrnByPoNumber(purchaseOrder.getPoNumber());
			grnList.addAll(list);
		}
		return grnList;
	}

	public void saveUploadedFiles(List<MultipartFile> files) throws IOException {
		for (MultipartFile file : files) {

			if (file.isEmpty()) {
				continue;
			}

			byte[] bytes = file.getBytes();
			Path path = Paths.get(Constants.FILE_LOCATION + File.separator + file.getOriginalFilename());
			Files.write(path, bytes);

		}

	}

	public List<Object> getPendingDcList(String name) {
		// TODO Auto-generated method stub
		List<Object> pendingDcList = new ArrayList();
		List<SalesOrder> salesOrderList = getSalesListByPartyId(name);
		// for (SalesOrder salesOrder : salesOrderList) {
		for (int j = 0; j < salesOrderList.size(); j++) {

			List<DeliveryChallan> dcList = dcService.getDcListBySoId(salesOrderList.get(j).getId());
			List<SalesItem> soItemList = salesOrderList.get(j).getItems();
			if (dcList.isEmpty()) {
				// List<SalesItem> soItemList = salesOrderList.get(j).getItems();
				for (SalesItem salesItem : soItemList) {

					JSONObject object = new JSONObject();

					object.put("Description", salesItem.getDescription());
					object.put("hsnCode", salesItem.getHsnCode());
					object.put("units", salesItem.getItem_units().getName());
					object.put("unitprice", salesItem.getUnitPrice());
					object.put("amount", salesItem.getAmount());
					object.put("Date", salesOrderList.get(j).getCreated());
					object.put("Qty", salesItem.getQuantity());
				
					pendingDcList.add(object);
				}
			} else {
				Map<String,Object> m = new HashMap();
				for (SalesItem salesItem : soItemList) {
					float todayQty = 0;
					List<DeliveryChallanItems> dcitemList = dcService.getDcItemListBySoItemId(salesItem.getId());
					if (dcitemList.size() > 0) {
						for (DeliveryChallanItems dcItems : dcitemList) {
							 todayQty = todayQty +dcItems.getTodaysQty();
							float salesQty = dcItems.getTotalQuantity();
							float remQty = salesQty - todayQty;
							if (remQty > 0) {
								JSONObject object = new JSONObject();

								object.put("Description", salesItem.getDescription());
								object.put("hsnCode", salesItem.getHsnCode());
								object.put("units", salesItem.getItem_units().getName());
								object.put("unitprice", salesItem.getUnitPrice());
								object.put("amount", salesItem.getAmount());
								object.put("Date", salesOrderList.get(j).getCreated());
								object.put("Qty", remQty);
								if(m.containsKey(salesItem.getDescription())) {
									m.put(salesItem.getDescription(), object);
								}else {
								m.put(salesItem.getDescription(), object);
								}
							//	pendingDcList.add(object);
							}
						}
					} else {
						JSONObject object = new JSONObject();

						object.put("Description", salesItem.getDescription());
						object.put("hsnCode", salesItem.getHsnCode());
						object.put("units", salesItem.getItem_units().getName());
						object.put("unitprice", salesItem.getUnitPrice());
						object.put("amount", salesItem.getAmount());
						object.put("Date", salesOrderList.get(j).getCreated());
						object.put("Qty", salesItem.getQuantity());
						m.put(salesItem.getDescription(), object);
						//pendingDcList.add(object);

					}
					/*
					 * for (DeliveryChallan deliveryChallan : dcList) { List<DeliveryChallanItems>
					 * dcItems = deliveryChallan.getItems(); for (DeliveryChallanItems dcItem :
					 * dcItems) { float deliveredQty = dcItem.getDeliveredQuantity(); String
					 * salesItem = salesItemrepo.findById(id);
					 * 
					 * JSONObject object = new JSONObject();
					 * 
					 * object.put("Description", salesItem.getDescription()); object.put("hsnCode",
					 * salesItem.getHsnCode()); object.put("units",
					 * salesItem.getItem_units().getName()); object.put("unitprice",
					 * salesItem.getUnitPrice()); object.put("amount", salesItem.getAmount());
					 * object.put("Date", salesOrderList.get(j).getCreated()); object.put("Qty",
					 * salesItem.getQuantity()); } }
					 */
				}
				
				/*
				 * This is to add the objects to a list..because if there is a dc twice
				 * then it will create a problem so to overcome that using this..
				 */
				for (String  key : m.keySet()) {
					Object obj = m.get(key);
					pendingDcList.add(obj);
				}
			}
		}

		return pendingDcList;
	}

	/*public List<SalesOrder> getPendingSalesList() {
		long startTime = System.currentTimeMillis();
		List<SalesOrder> pendingSoList = new ArrayList();
		List<SalesOrder> soList = getAllSalesOrderList();
		for (SalesOrder salesOrder : soList) {
			List<DeliveryChallan> dcList = dcRepo.getAllDcBySoId(salesOrder.getId());
			if (dcList.size() == 0) {
				pendingSoList.add(salesOrder);
			} else {
				List<SalesItem> salesItemsList = salesOrder.getItems();
				for (SalesItem item : salesItemsList) {
					float dcQty = 0;
					List<DeliveryChallanItems> dcItemsList = dcService.getDcItemListBySoItemId(item.getId());
					for (DeliveryChallanItems dcItem : dcItemsList) {
						//if (dcItem.getTodaysQty() >= dcItem.getDeliveredQuantity()) {
							dcQty = dcQty + dcItem.getTodaysQty();
						//} else {
						//	dcQty = dcQty + dcItem.getDeliveredQuantity();
						//}
					}
				    
					if (dcQty != item.getQuantity()) {
						pendingSoList.add(salesOrder);
						break;
					}
				}
			}

		}
		long stopTime = System.currentTimeMillis();
	    long elapsedTime = stopTime - startTime;
	    System.out.println(elapsedTime);
	    System.out.println("time to loop each item of Sales list"+startTime+"&"+ stopTime);
		return pendingSoList;
	}*/

	public List<SalesOrder> getPendingSalesList() {
    long start = System.currentTimeMillis();
    List<SalesOrder> pendingSoList = salesrepo.getPendingSoListOptimized();
    log.info("getPendingSalesList: {} orders in {} ms",
             pendingSoList.size(), System.currentTimeMillis() - start);
    return pendingSoList;
}
	
	public boolean checkForDcExists(String salesItemId) {
		boolean dcExists = false;
		List<DeliveryChallanItems> dcList = dcService.getDcItemListBySoItemIdWhereDcQtyNotZero(salesItemId);
		//List<SalesOrderDesign> designList = soDesignService.findSalesOrderDesignBysalesItemId(salesItemId);
		List<PurchaseItem> purchaseItemList = purchaseItemService.getPurchaseItemsBySalesItemId(salesItemId);
		if (dcList.size() > 0 ||purchaseItemList.size()>0) {
			dcExists = true;
		} else {
			dcExists = false;
		}
		return dcExists;
	}

	//bulk variant of checkForDcExists: returns the subset of ids that have a DC or PO item (2 queries total instead of 2 per item)
	public Set<String> checkForDcExistsBulk(List<String> salesItemIds) {
		Set<String> idsWithDcOrPo = new HashSet<String>();
		if (salesItemIds == null || salesItemIds.isEmpty()) {
			return idsWithDcOrPo;
		}
		idsWithDcOrPo.addAll(dcService.getSoItemIdsWithDcQtyNotZero(salesItemIds));
		idsWithDcOrPo.addAll(purchaseItemService.getSalesItemIdsWithPoItems(salesItemIds));
		return idsWithDcOrPo;
	}

	private static String formatLakh(double d) {
		String s = String.format(Locale.UK, "%1.2f", Math.abs(d));
		s = s.replaceAll("(.+)(...\\...)", "$1,$2");
		while (s.matches("\\d{3,},.+")) {
			s = s.replaceAll("(\\d+)(\\d{2},.+)", "$1,$2");
		}
		return d < 0 ? ("-" + s) : s;
	}

	// ===================== OLD VERSION (commented out - slow, kept for reference) =====================
	/*
	public Map getStockByRegionBetweenDates(Timestamp sqlFromDate, Timestamp sqlToDate, String region) {
		// TODO Auto-generated method stub
		List<SalesOrder> salesOrderList = salesrepo.findByRegion(region, sqlFromDate, sqlToDate);
		// Map stockMap = new HashMap();
		Map<String, Map> stockMap = new HashMap<String, Map>();
		String itemId = "";
		String itemName = "";
		float currQty = 0;
		float grnQty = 0;
		float dcQty = 0;
		for (SalesOrder salesOrder : salesOrderList) {
			List<SalesItem> soItemList = salesOrder.getItems();

			for (SalesItem salesItem : soItemList) {
				currQty = 0;
				grnQty = 0;
				dcQty = 0;
				String salesItemId = salesItem.getId();
				List<DeliveryChallanItems> dcItemList = dcItemRepo.findByBetweenDateAndSoItem(sqlFromDate, sqlToDate,
						salesItemId);

				List<PurchaseItem> poItemList = poItemRepo.findBySalesItemId(salesItemId);
				for (PurchaseItem poItem : poItemList) {
					System.out.println("Item idd" + poItem.getModelNo());
					String poModelNo = poItem.getModelNo();
					if (poItem.getModelNo().equalsIgnoreCase("ITEM-3143")) {
						System.out.println("item" + poModelNo);
					}
					if (poItem.getModelNo() != null && !poItem.getModelNo().equalsIgnoreCase("")
							&& poItem.getModelNo().isEmpty() == false) {
						Optional<ItemMaster> item = itemService.getItemById(poItem.getModelNo());
						itemId = item.get().getId();
						itemName = item.get().getItemName();
					}

					List<GrnItems> grnItems = grnItemRepo
							.findByPoItemId(Integer.toString(poItem.getPurchase_item_id()));
					for (GrnItems grnItem : grnItems) {
						grnQty = grnQty + grnItem.getReceivedQuantity();
					}
				} // Purchase Item list loop..

				for (DeliveryChallanItems dcItem : dcItemList) {
					SalesOrderDesign designObj = soDesignService
							.findSalesOrderDesignObjBysalesItemId(dcItem.getDescription());

					if (designObj != null) {
						System.out.println("designObject " + designObj);
						System.out.println("design obj" + designObj);
						DesignItems designItemsList = designItemRepo.findDesignItemListByItemIdAndDesignId(itemId,
								designObj.getId()).stream().findFirst().orElse(null);

						if (designItemsList != null) {
							if (itemId.equalsIgnoreCase(designItemsList.getItemId())
									&& designItemsList.getDeliveredQty() > 0) {
								dcQty = dcQty + designItemsList.getDeliveredQty();
							} else {
								if (dcItem.getTodaysQty() > dcItem.getDeliveredQuantity()) {
									dcQty = dcQty + dcItem.getTodaysQty();
								} else {
									dcQty = dcQty + dcItem.getDeliveredQuantity();
								}

							}

						}// design item not equal to null..
					}// Design object not equal to null
				} // For each of delivery items list..

			}
			currQty = grnQty - dcQty;
			Map<String, Object> itemMap = new HashMap();
			itemMap.put("itemId", itemName + "/" + itemId);
			itemMap.put("qty", currQty);
			if (currQty > 0 && (itemId != null || itemId != "")) {
				stockMap.put(itemName + "/" + itemId, itemMap);
			}
		}
		return stockMap;
	}
	*/
	// ===================== END OLD VERSION =====================

	// ===================== NEW VERSION (same results, far fewer DB calls, no console prints) =====================
	public Map getStockByRegionBetweenDates(Timestamp sqlFromDate, Timestamp sqlToDate, String region) {
		long t0 = System.currentTimeMillis();
		List<SalesOrder> salesOrderList = salesrepo.findByRegion(region, sqlFromDate, sqlToDate);
		log.info("Region report: findByRegion returned {} orders in {} ms",
				salesOrderList.size(), System.currentTimeMillis() - t0);

		Map<String, Map> stockMap = new HashMap<String, Map>();
		// Caches so repeated lookups of the same thing hit the database only once
		Map<String, ItemMaster> itemCache = new HashMap<>();
		Map<String, SalesOrderDesign> designCache = new HashMap<>();
		Map<String, DesignItems> designItemCache = new HashMap<>();
		int queryRounds = 0;

		String itemId = "";
		String itemName = "";
		float currQty = 0;
		float grnQty = 0;
		float dcQty = 0;
		for (SalesOrder salesOrder : salesOrderList) {
			List<SalesItem> soItemList = salesOrder.getItems();

			for (SalesItem salesItem : soItemList) {
				currQty = 0;
				grnQty = 0;
				dcQty = 0;
				String salesItemId = salesItem.getId();
				List<DeliveryChallanItems> dcItemList = dcItemRepo.findByBetweenDateAndSoItem(sqlFromDate, sqlToDate,
						salesItemId);

				List<PurchaseItem> poItemList = poItemRepo.findBySalesItemId(salesItemId);
				queryRounds += 2;
				for (PurchaseItem poItem : poItemList) {
					String poModelNo = poItem.getModelNo();
					if (poModelNo != null && !poModelNo.equalsIgnoreCase("")
							&& poModelNo.isEmpty() == false) {
						ItemMaster item = itemCache.get(poModelNo);
						if (item == null) {
							item = itemService.getItemById(poModelNo).get();
							itemCache.put(poModelNo, item);
							queryRounds++;
						}
						itemId = item.getId();
						itemName = item.getItemName();
					}

					List<GrnItems> grnItems = grnItemRepo
							.findByPoItemId(Integer.toString(poItem.getPurchase_item_id()));
					queryRounds++;
					for (GrnItems grnItem : grnItems) {
						grnQty = grnQty + grnItem.getReceivedQuantity();
					}
				} // Purchase Item list loop..

				for (DeliveryChallanItems dcItem : dcItemList) {
					String descKey = dcItem.getDescription();
					SalesOrderDesign designObj;
					if (designCache.containsKey(descKey)) {
						designObj = designCache.get(descKey);
					} else {
						designObj = soDesignService.findSalesOrderDesignObjBysalesItemId(descKey);
						designCache.put(descKey, designObj);
						queryRounds++;
					}

					if (designObj != null) {
						String diKey = itemId + "|" + designObj.getId();
						DesignItems designItemsList;
						if (designItemCache.containsKey(diKey)) {
							designItemsList = designItemCache.get(diKey);
						} else {
							designItemsList = designItemRepo.findDesignItemListByItemIdAndDesignId(itemId,
									designObj.getId()).stream().findFirst().orElse(null);
							designItemCache.put(diKey, designItemsList);
							queryRounds++;
						}

						if (designItemsList != null) {
							if (itemId.equalsIgnoreCase(designItemsList.getItemId())
									&& designItemsList.getDeliveredQty() > 0) {
								dcQty = dcQty + designItemsList.getDeliveredQty();
							} else {
								if (dcItem.getTodaysQty() > dcItem.getDeliveredQuantity()) {
									dcQty = dcQty + dcItem.getTodaysQty();
								} else {
									dcQty = dcQty + dcItem.getDeliveredQuantity();
								}

							}

						}// design item not equal to null..
					}// Design object not equal to null
				} // For each of delivery items list..

			}
			currQty = grnQty - dcQty;
			Map<String, Object> itemMap = new HashMap();
			itemMap.put("itemId", itemName + "/" + itemId);
			itemMap.put("qty", currQty);
			if (currQty > 0 && (itemId != null || itemId != "")) {
				stockMap.put(itemName + "/" + itemId, itemMap);
			}
		}
		log.info("Region report: total {} ms, ~{} DB calls, {} result rows",
				System.currentTimeMillis() - t0, queryRounds, stockMap.size());
		return stockMap;
	}
	// ===================== END NEW VERSION =====================

	public List<SalesItem> getSalesItemListWithoutDesign(String salesOrderId) {
		Optional<SalesOrder> salesObj = getSalesOrderById(salesOrderId);
		List<SalesItem> itemList=salesObj.get().getItems();
		ArrayList<SalesItem> salesItemList = new ArrayList<SalesItem>();
		for (SalesItem salesItem : itemList) {
			if("Heading".equals(salesItem.getItem_units().getName())) {
				continue;
			}
			List<DesignItems> designItemList = soDesignService.getSalesOrderDesignItemListBySalesItemId(salesItem.getId());
			if(designItemList.isEmpty()) {
				salesItemList.add(salesItem);
			}
		}
		
		return salesItemList;
	}

	public List<SalesOrder> getSalesOrderByItemId(String itemId) {
		long tSlStart = System.currentTimeMillis();
		long tSlStep = tSlStart;
		List<DesignItems> designItemList = soDesignService.getDesignItemListByItemId(itemId);
		log.info("Sales list by item: design items for item {} = {} rows in {} ms", itemId, designItemList.size(), System.currentTimeMillis() - tSlStep);
		tSlStep = System.currentTimeMillis();
		ArrayList<SalesOrderDesign> designList = new ArrayList<SalesOrderDesign>();
		for (DesignItems designItem : designItemList) {
			long designId = designItem.getSalesOrderDesign().getId();
			Optional<SalesOrderDesign> soDesign = soDesignService.findSalesOrderDesignById(designId);
			designList.add(soDesign.get());
		}
		log.info("Sales list by item: loaded {} designs (one query each) in {} ms", designList.size(), System.currentTimeMillis() - tSlStep);
		tSlStep = System.currentTimeMillis();
		Set set = new HashSet();
		for (SalesOrderDesign salesOrderDesign : designList) {
			String salesItemId = salesOrderDesign.getSalesItemId();
			boolean value = false;
			Optional<SalesItem> soItem =getSalesItemById(salesItemId, value);
			String soNumber = soItem.get().getSalesOrder().getId();
			Optional<SalesOrder> salesOrder =salesrepo.findById(soNumber);
			set.add(salesOrder.get());
		}
		log.info("Sales list by item: resolved sales items + sales orders in {} ms ({} distinct sales orders)", System.currentTimeMillis() - tSlStep, set.size());
		ArrayList<SalesOrder> soList = new ArrayList<SalesOrder>(set);
		log.info("Sales list by item: TOTAL service time {} ms", System.currentTimeMillis() - tSlStart);
		return soList;
	}
	
	public List<SalesItem> getSalesItemsBySalesOrderId(String salesOrderId) {
		// TODO Auto-generated method stub
		List<SalesItem> salesItemList = salesItemrepo.findSalesItemsBySalesOrderId(salesOrderId);
		return salesItemList;
	}
	
	
	public List<SalesItem> getAllSalesItemListWithoutDesign() {
		List<SalesOrder> salesOrderList = getSalesOrderList();
		Collections.sort(salesOrderList);
		ArrayList<SalesItem> salesItemList = new ArrayList<SalesItem>();
		for (SalesOrder salesOrder : salesOrderList) {
			List<SalesItem> itemList=getSalesItemsBySalesOrderId(salesOrder.getId());
			for (SalesItem salesItem : itemList) {
				List<DesignItems> designItemList = soDesignService.getAllDesignItemListBySOItemId(salesItem.getId());
				if(!salesItem.getItem_units().getName().equals("Heading")) {
					if(designItemList.isEmpty()) {
						salesItemList.add(salesItem);
					}
				}
			}
		}
		
		System.out.println(salesItemList.size());
		return salesItemList;
	}
	
	/*public List<SalesOrder> getAllSalesItemListWithoutDesignForDashboard() {
		long startTime = System.currentTimeMillis();
		List<SalesOrder> salesOrderList = getSalesOrderList();
		
		Set set = new HashSet();
		for (SalesOrder salesOrder : salesOrderList) {
			List<SalesItem> itemList=getSalesItemsBySalesOrderId(salesOrder.getId());
			for (SalesItem salesItem : itemList) {
				List<DesignItems> designItemList = soDesignService.getAllDesignItemListBySOItemId(salesItem.getId());
				if(designItemList.isEmpty()) {
					set.add(salesOrder);
				}
			}
		}
		ArrayList<SalesOrder> soList = new ArrayList<SalesOrder>(set);
		Collections.sort(soList);
		System.out.println(soList.size());
		long stopTime = System.currentTimeMillis();
	    long elapsedTime = stopTime - startTime;
	    System.out.println(elapsedTime);
	    System.out.println("time to loop each item of so without design list"+startTime+"&"+ stopTime);
		return soList;
	}*/
	
	public List<SalesOrder> getAllSalesItemListWithoutDesignForDashboard(){
		List<SalesOrder> salesOrderList = salesrepo.getSalesOrderWithoutDesign();
		return salesOrderList;
	}

	public List<Map<String, Object>> getSoWithoutDesignSummaryForDashboard(){
		List<Object[]> rows = salesrepo.getSoWithoutDesignSummaryForDashboard();
		ArrayList<Map<String, Object>> result = new ArrayList<>();
		for (Object[] row : rows) {
			Map<String, Object> summary = new HashMap<>();
			summary.put("id", row[0] == null ? null : row[0].toString());
			summary.put("clientPoNumber", row[1] == null ? null : row[1].toString());
			summary.put("partyName", row[2] == null ? null : row[2].toString());
			summary.put("created", row[3]);
			summary.put("totalItems", row[4] == null ? 0L : ((Number) row[4]).longValue());
			summary.put("itemsWithDesign", row[5] == null ? 0L : ((Number) row[5]).longValue());
			summary.put("pendingDesigns", row[6] == null ? 0L : ((Number) row[6]).longValue());
			result.add(summary);
		}
		return result;
	}

	public List<Map<String, Object>> getTdsApprovedPendingListForDashboard(){
		List<Object[]> rows = salesrepo.getTdsApprovedPendingListForDashboard();
		ArrayList<Map<String, Object>> result = new ArrayList<>();
		for (Object[] row : rows) {
			Map<String, Object> m = new HashMap<>();
			m.put("soId", row[0] == null ? null : row[0].toString());
			m.put("clientPoNumber", row[1] == null ? null : row[1].toString());
			m.put("partyName", row[2] == null ? null : row[2].toString());
			m.put("modelNo", row[3] == null ? null : row[3].toString());
			m.put("siteQuantity", row[4]);
			result.add(m);
		}
		return result;
	}
	
	public List<SalesOrder> getAllSalesOrderQithDesignAndPoNotDoneForDashboard(){
		List<SalesOrder> salesOrderList = salesrepo.getSalesOrderWithDesign();
		log.debug("so with design and PO not done : {}", salesOrderList.size());
		return salesOrderList;
	}
	
	public List<SalesItem> getAllSalesItemListWithouPOBySoId(String soId) {
		Optional<SalesOrder> soObj = getSalesOrderById(soId);
		ArrayList<SalesItem> itemList = new ArrayList<SalesItem>();
		List<SalesItem> salesItemList = soObj.get().getItems();
		
		for (SalesItem salesItem : salesItemList) {
			
			salesItem.set("soNum",salesItem.getSalesOrder().getId());
			salesItem.set("clientPo",salesItem.getSalesOrder().getClientPoNumber());
			salesItem.set("client",salesItem.getSalesOrder().getParty().getPartyName());
			boolean value = false;
			Optional<SalesItem> item=getSalesItemById(salesItem.getId(),value);
			salesItem.set("unitName",item.get().getItem_units().getName());
			List<DesignItems> designItemList=soDesignService.getSalesOrderDesignItemListBySalesItemId(salesItem.getId());
			if(!designItemList.isEmpty()) {
				for (DesignItems designItems : designItemList) {
					String designItemId=(String) designItems.get("itemMasterId");
					String itemId=designItemId;
					Optional<ItemMaster> itemObj = itemService.getItemById(itemId);
					designItems.set("tax",itemObj.get().getGst());
					designItems.set("itemName",itemObj.get().getItemName());
					designItems.set("unit",itemObj.get().getItem_units().getName());
					designItems.set("hsnCode",itemObj.get().getHsnCode());
					designItems.set("model",itemObj.get().getModel());
					List<PurchaseItem> purchaseItemList = purchaseItemService.getPurchaseItemListBySalesItemIdAndItemId(salesItem.getId(), designItems.getItemId());
					List<DeliveryChallanItems> dcItemList = dcService.getDcItemListBySoItemIdWhereDcQtyNotZero(salesItem.getId());
					if(dcItemList.isEmpty()) {
						
						if(purchaseItemList.isEmpty()) {
						
							itemList.add(salesItem);
						}
					}
					
					
				}
			}
			salesItem.set("designItems", designItemList);
		}
		//itemList.addAll(salesItemList);
		System.out.println("itemListSie"+itemList.size());
		return itemList;
		
	}
	
	public List<SalesItem> getAllSalesItemListWithouPO() {
		List<SalesOrder> salesOrderList = getSalesOrderList();
		Collections.sort(salesOrderList);
		ArrayList<SalesItem> salesItemList = new ArrayList<SalesItem>();
		for (SalesOrder salesOrder : salesOrderList) {
			List<SalesItem> itemList=getSalesItemsBySalesOrderId(salesOrder.getId());
			for (SalesItem salesItem : itemList) {
				List<DesignItems> designItemList = soDesignService.getAllDesignItemListBySOItemId(salesItem.getId());
				if(!designItemList.isEmpty()) {
					for (DesignItems designItem : designItemList) {
						List<PurchaseItem> purchaseItemList = purchaseItemService.getPurchaseItemListBySalesItemIdAndItemId(salesItem.getId(), designItem.getItemId());
						List<DeliveryChallanItems> dcItemList = dcService.getDcItemListBySoItemIdWhereDcQtyNotZero(salesItem.getId());
						if(dcItemList.isEmpty()) {
							
							if(purchaseItemList.isEmpty()) {
							
								salesItemList.add(salesItem);
							}
						}
					}
				
				}
			}
		}
		
		System.out.println(salesItemList.size());
		return salesItemList;
	}

	@Transactional(readOnly = true)
	public List<SalesOrder> getPendingSalesListPartial() {
		long startTime = System.currentTimeMillis();
		List<SalesOrder> pendingSoList = new ArrayList();
		List<SalesOrder> soList = getAllSalesOrderList();
		Collections.sort(soList);
		
		
			
		int count=0;
		
		for (int i = soList.size()-1; i > 0; i--) {
			if(count<10) {
			System.out.println(soList.size()-1);
			List<DeliveryChallan> dcList = dcRepo.getAllDcBySoId(soList.get(i).getId());
			if (dcList.size() == 0) {
				pendingSoList.add(soList.get(i));
				count++;
			} else {
				List<SalesItem> salesItemsList = soList.get(i).getItems();
				for (SalesItem item : salesItemsList) {
					float dcQty = 0;
					List<DeliveryChallanItems> dcItemsList = dcService.getDcItemListBySoItemId(item.getId());
					for (DeliveryChallanItems dcItem : dcItemsList) {
						if (dcItem.getTodaysQty() >= dcItem.getDeliveredQuantity()) {
							dcQty = dcQty + dcItem.getTodaysQty();
						} else {
							dcQty = dcQty + dcItem.getDeliveredQuantity();
						}
					}
				    
					if (dcQty != item.getQuantity()) {
						pendingSoList.add(soList.get(i));
						count++;
						break;
					}
				}
			}
			
			
		}
		
			
		}
		
		
		long stopTime = System.currentTimeMillis();
	    long elapsedTime = stopTime - startTime;
	    System.out.println(elapsedTime);
	    System.out.println("time to loop each item of Sales list"+startTime+"&"+ stopTime);
		return pendingSoList;
	}

	public List<SalesOrder> getAllSalesOrderListPartial() {
		List<SalesOrder> salesList = getSalesOrderList();
		Collections.sort(salesList);
		ArrayList<SalesOrder> list=new ArrayList<SalesOrder>();
		if(salesList.size()>11) {
			for (int i = salesList.size()-1; i > salesList.size()-11; i--) {
				list.add(salesList.get(i));
			}
		}else {
			list.addAll(salesList);
		}
		return list;
	}

	/*public List<SalesOrder> getAllSalesItemListWithoutDesignForDashboardPartial() {
		List<SalesOrder> salesOrderList = getSalesOrderList();
		Collections.sort(salesOrderList);
		Set set = new HashSet();
		for (int i = salesOrderList.size()-1; i > 0; i--) {
			if(set.size()<10) {
				List<SalesItem> itemList=getSalesItemsBySalesOrderId(salesOrderList.get(i).getId());
				for (SalesItem salesItem : itemList) {
					List<DesignItems> designItemList = soDesignService.getAllDesignItemListBySOItemId(salesItem.getId());
					if(designItemList.isEmpty()) {
						set.add(salesOrderList.get(i));
						System.out.println(set.size()+"set size in loop");
					}
				}
			}
		}
		System.out.println(set.size()+"set size");
		ArrayList<SalesOrder> soList = new ArrayList<SalesOrder>(set);
		
		return soList;
	}*/
	
	public List<SalesOrder> getAllSalesItemListWithoutDesignForDashboardPartial() {
		List<SalesOrder> salesOrderList = salesrepo.getSalesOrderWithoutDesign();
		Collections.sort(salesOrderList);
		ArrayList<SalesOrder> list=new ArrayList<SalesOrder>();
		if(salesOrderList.size()>11) {
			for (int i = salesOrderList.size()-1; i > salesOrderList.size()-11; i--) {
				list.add(salesOrderList.get(i));
			}
		}else {
			list.addAll(salesOrderList);
		}
		
		return list;
	}

	public List<Map<String, Object>> getSoWithoutDesignSummaryForDashboardPartial() {
		List<Object[]> rows = salesrepo.getSoWithoutDesignSummaryForDashboardPartial();
		ArrayList<Map<String, Object>> result = new ArrayList<>();
		for (Object[] row : rows) {
			Map<String, Object> summary = new HashMap<>();
			summary.put("id", row[0] == null ? null : row[0].toString());
			summary.put("clientPoNumber", row[1] == null ? null : row[1].toString());
			summary.put("partyName", row[2] == null ? null : row[2].toString());
			summary.put("created", row[3]);
			summary.put("totalItems", row[4] == null ? 0L : ((Number) row[4]).longValue());
			summary.put("itemsWithDesign", row[5] == null ? 0L : ((Number) row[5]).longValue());
			summary.put("pendingDesigns", row[6] == null ? 0L : ((Number) row[6]).longValue());
			result.add(summary);
		}
		return result;
	}
	
	public List<SalesItem> getPendingItemsToBeDeliveredInSo(){
		List<SalesItem> pendingSoItemList = new ArrayList();
		List<SalesOrder> soList = getAllSalesOrderList();
		Collections.sort(soList);
		for (SalesOrder salesOrder : soList) {
				List<SalesItem> salesItemsList = getSalesItemsBySalesOrderId(salesOrder.getId());
				for (SalesItem item : salesItemsList) {
					if(item.getQuantity()>0 || item.getUnitPrice()>0) {
					//if(!item.getItem_units().getName().equals("Heading")) {
					
					List<DeliveryChallanItems> dcItemsList = dcService.getDcItemListBySoItemId(item.getId());
					if(dcItemsList.size()==0) {
						item.set("notDeliveredQty",item.getQuantity());
						pendingSoItemList.add(item);	
					}else {
						float dcQty = 0;
						for (DeliveryChallanItems dcItem : dcItemsList) {
							//if (dcItem.getTodaysQty() >= dcItem.getDeliveredQuantity()) {
								dcQty = dcQty + dcItem.getTodaysQty();
							//} else {
								//dcQty = dcQty + dcItem.getDeliveredQuantity();
							//}
						}
					    
						if (dcQty != item.getQuantity()) {
							float notDeliveredQty= item.getQuantity()-dcQty;
							System.out.println(notDeliveredQty);
							item.set("notDeliveredQty",notDeliveredQty);
							pendingSoItemList.add(item);
							break;
						}
					}
					}
				}

		}
		return pendingSoItemList;
		
	}
	
	public List<SalesOrder> activeSalesList() {
		List<SalesOrder> pendingSoList = new ArrayList();
		List<SalesOrder> soList = getAllSalesOrderList();
		Collections.sort(soList);
		for (SalesOrder salesOrder : soList) {

	
			List<DeliveryChallan> dcList = dcRepo.getAllDcBySoId(salesOrder.getId());
			if (dcList.size() == 0) {
				pendingSoList.add(salesOrder);
			} else {
				List<SalesItem> salesItemsList = getSalesItemsBySalesOrderId(salesOrder.getId());
				for (SalesItem item : salesItemsList) {
					float dcQty = 0;
					List<DeliveryChallanItems> dcItemsList = dcService.getDcItemListBySoItemId(item.getId());
					for (DeliveryChallanItems dcItem : dcItemsList) {
							dcQty = dcQty + dcItem.getTodaysQty();
						
					}
				    
					if (dcQty != item.getQuantity()) {
						pendingSoList.add(salesOrder);
						break;
					}
				}
			}

		}
		return pendingSoList;
	}
	
	
	public List<Party> getActiveSalesOrderWithoutPO() {
		List<Party> partyList =partyService.getPartyListByTypeCustomerWhereSoExist();
		Set set = new HashSet();
		
		Collections.sort(partyList);
		for (Party party : partyList) {
			List<SalesOrder> salesOrderList = getSalesListByPartyId(party.getId());
			ArrayList<SalesItem> salesItemList = new ArrayList<SalesItem>();
			for (SalesOrder salesOrder : salesOrderList) {
				List<SalesItem> itemList=getSalesItemsBySalesOrderId(salesOrder.getId());
				for (SalesItem salesItem : itemList) {
					if(!salesItem.getItem_units().getName().equals("Heading")) {
					List<PurchaseItem> poItemList = purchaseItemService.getPurchaseItemsBySalesItemId(salesItem.getId());
					
							if(poItemList.isEmpty()) {
								set.add(party);
							}
						}
				}
					
			}
		}
		ArrayList<Party> list = new ArrayList<Party>(set);
		Collections.sort(list);
		System.out.println(list.size());
		
		return list;
	}
	
	public List<SalesItem> getActiveSalesItemListByCustomer(String partyId){
		List<SalesOrder> salesOrderList = getSalesListByPartyId(partyId);
		Collections.sort(salesOrderList);
		ArrayList<SalesItem> salesItemList = new ArrayList<SalesItem>();
			for (SalesOrder so : salesOrderList) {
				
				List<SalesItem> salesList=getSalesItemsBySalesOrderId(so.getId());
				
				for (SalesItem soItem : salesList) {
					if(soItem.getItem_units().getName()!="Heading") {
						List<PurchaseItem> poItemList = purchaseItemService.getPurchaseItemsBySalesItemId(soItem.getId());
						
								if(poItemList.isEmpty()) {
									salesItemList.add(soItem);
								}
							}	
				}
			}
			return salesItemList;
	}

	public List<SalesOrder> getArchivedSalesOrderList() {
		List<SalesOrder> salesList = salesrepo.findArchivedSalesList();
		return salesList;
	}

	public void archiveSO(String soId) {
		Optional<SalesOrder> so = salesrepo.findById(soId);
		SalesOrder oldOrder = so.get();
		so.get().setArchive(true);
		SalesOrder newOrder = so.get();
		salesrepo.save(so.get());
		
		// Log audit for archiving
		try {
			auditService.logSalesOrderArchive(soId, getCurrentUser(), null);
		} catch (Exception e) {
			System.err.println("Error logging audit for archive: " + e.getMessage());
		}
	}
	
	public void unArchiveSO(String soId) {
		Optional<SalesOrder> so = salesrepo.findById(soId);
		SalesOrder oldOrder = so.get();
		so.get().setArchive(false);
		SalesOrder newOrder = so.get();
		salesrepo.save(so.get());
		
		// Log audit for unarchiving
		try {
			auditService.logSalesOrderUnarchive(soId, getCurrentUser(), null);
		} catch (Exception e) {
			System.err.println("Error logging audit for unarchive: " + e.getMessage());
		}
	}
	
	public List<SalesOrder> getSalesOrderWithoutDesignByPartyIdBan(String partyId){
		List<SalesOrder> salesOrderList = salesrepo.findSalesOrderWithoutDesignByPartyIdBan(partyId);
		return salesOrderList;
	}
	
	public List<SalesOrder> getSalesOrderWithoutDesignByPartyIdMan(String partyId){
		List<SalesOrder> salesOrderList = salesrepo.findSalesOrderWithoutDesignByPartyIdMan(partyId);
		return salesOrderList;
	}
	
	public List<Party> getAllSalesOrderWithoutDesignForEmailBan(){
		List<Party> partyList =partyService.getPartyListByTypeCustomerWhereSoExist();
		Set set = new HashSet();
		Collections.sort(partyList);
		for (Party party : partyList) {
			List<SalesOrder> salesOrderList = getSalesOrderWithoutDesignByPartyIdBan(party.getId());
			if(!salesOrderList.isEmpty()) {
				set.add(party);
			}
		}
		ArrayList<Party> list = new ArrayList<Party>(set);
		Collections.sort(list);
		return list;
	}
	
	public List<Party> getAllSalesOrderWithoutDesignForEmailMan(){
		List<Party> partyList =partyService.getPartyListByTypeCustomerWhereSoExist();
		Set set = new HashSet();
		Collections.sort(partyList);
		for (Party party : partyList) {
			List<SalesOrder> salesOrderList = getSalesOrderWithoutDesignByPartyIdMan(party.getId());
			if(!salesOrderList.isEmpty()) {
				set.add(party);
			}
		}
		ArrayList<Party> list = new ArrayList<Party>(set);
		Collections.sort(list);
		return list;
	}

	public List<SalesOrder> getAllSoCreatedToday(String todaysDateInStr) {
		List<SalesOrder> salesList = null;
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");        
		sdf.setTimeZone(TimeZone.getTimeZone("IST"));
        Date todaysDate = null;
        Date fromDate = null;
		try {
			todaysDate = sdf.parse(todaysDateInStr);
			Calendar c = Calendar.getInstance(); 
			c.setTime(todaysDate); 
			c.add(Calendar.DATE, -1);
			fromDate = c.getTime();
			
			Timestamp sqlFromDate = convertDate.convertJavaDateToSqlDate(fromDate);
			Timestamp sqlToDate = convertDate.convertJavaDateToSqlDate(todaysDate);
			
			
			salesList = salesrepo.findSalesListByDate(sqlFromDate, sqlToDate);
		} catch (ParseException e) {
			
			e.printStackTrace();
		}
		return salesList;
	}
	
	public Map<String, Map> getSoDetailsForChart(String year) throws ParseException{
		String from = "";
		String to = "";
		String yearConst=year;
		Map<String, Map> chartMap = new HashMap();
		Map map = new HashMap();
		for (int i = 0; i <= 11; i++) {
			int month=i+1;
			String monthStr = String.format("%02d", month);
			if(month==1 || month==2 || month==3) {
				int yearInt=Integer.parseInt(yearConst);
				year=String.valueOf(yearInt+1);
			}else {
				year=yearConst;
			}
			int yearInInt=Integer.parseInt(year);
			Month m = Month.of(month);
			boolean leapYear = ((yearInInt % 4 == 0) && (yearInInt % 100 != 0)) || (yearInInt % 400 == 0);
			int monthLen = m.length(leapYear);
			if (monthLen > 30) {
				from = year + "-" + monthStr + "-01";
				to = year + "-" + monthStr + "-31";
			} else if (monthLen < 30) {
				from = year + "-" + monthStr + "-01";
				to = year + "-" + monthStr + "-" + String.format("%02d", monthLen);
			} else {
				from = year + "-" + monthStr + "-01";
				to = year + "-" + monthStr + "-30";
			}
			
			
			Date dateFrom = new SimpleDateFormat("yyyy-MM-dd").parse(from);
			Date dateTo = new SimpleDateFormat("yyyy-MM-dd").parse(to);
			
			Calendar c = Calendar.getInstance();
			Calendar c1 = Calendar.getInstance();
			c.setTime(dateTo);
			c1.setTime(dateFrom);
			// c.add(Calendar.DATE, 0);
			dateTo = c.getTime();
			// c.add(Calendar.DATE, 30); //Last 30 days data
			dateFrom = c1.getTime();
			c.add(Calendar.HOUR_OF_DAY, +23);
			c.add(Calendar.MINUTE, 59);
			dateTo = c.getTime();
			
			Timestamp sqlFromDate = convertDate.convertJavaDateToSqlDate(dateFrom);
			Timestamp sqlToDate = convertDate.convertJavaDateToSqlDate(dateTo);
			System.out.println(sqlFromDate+"&"+sqlToDate);
			
			List<SalesOrder> salesList= salesrepo.findSalesListByDate(sqlFromDate, sqlToDate);
			System.out.println(salesList.size());
			double totalValue=0.0;
			for (SalesOrder salesOrder : salesList) {
				totalValue=totalValue+salesOrder.getTotal();
			}
			map.put(m, Math.round(totalValue * 100.0) / 100.0);
		}
		
		chartMap.put("value", map);
		System.out.println(chartMap);
		return chartMap;
		
	}
	
	public List<SalesOrder> getSoListForTest(){
		List<SalesOrder> salesList = salesrepo.findAll();
		ArrayList<SalesOrder> soList = new ArrayList<>();
		for (SalesOrder salesOrder : salesList) {
			List<SalesItem> soItems=salesOrder.getItems();
			if(soItems.size()>89) {
				soList.add(salesOrder);
			}
		}
		
		return soList;
		
	}

	public List<SalesOrder> findSalesListByClientId(String partyId) {
		List<SalesOrder> salesOrderList = salesrepo.getSalesListByClientId(partyId);
		return null;
	}
	
	public List<ItemMaster> getItemsWithMinQty(){
		List<ItemsWithMinQty> itemsList = itemsWithMinQtyRepo.findAll();
		ArrayList<ItemMaster> items=new ArrayList<ItemMaster>();
		
		for (ItemsWithMinQty itemsWithMinQty : itemsList) {
			float minQty=itemsWithMinQty.getQuantity();
			String itemId=itemsWithMinQty.getItemId();
			Optional<ItemMaster> itemObj = itemService.getItemById(itemId);
			List<Stock> stockList = stockService.getStockList(itemObj.get().getId());
			float stockQty=0;
			for (Stock stock : stockList) {
				stockQty=stockQty+stock.getQuantity();
			}
			if(stockQty<=minQty) {
				items.add(itemObj.get());
			}
		}
		return items;
	}

	/**
	 * A client PO is "Non Billable" when its number contains "non billable" in any
	 * spelling (Non Billable / Nonbillable / Non-Billable, any case). Such POs do not
	 * need the client PO PDF attached.
	 */
	public static boolean isNonBillablePo(String clientPoNumber) {
		if (clientPoNumber == null) {
			return false;
		}
		return clientPoNumber.toLowerCase().replaceAll("[\\s-]", "").contains("nonbillable");
	}

	public boolean hasClientPoFile(String salesOrderId) {
		return salesOrderId != null && !salesOrderId.isEmpty()
				&& fileRepository.findBySalesOrderId(salesOrderId).isPresent();
	}

	public FileEntity storeFile(MultipartFile file,String salesOrderId) throws IOException {
		Optional<FileEntity> fileEntitylist = fileRepository.findBySalesOrderId(salesOrderId);
		
		FileEntity fileEntity;
		 if (fileEntitylist.isPresent()) {
			fileEntity = fileEntitylist.get();
			fileEntity.setFileName(file.getOriginalFilename());
	        fileEntity.setFileType(file.getContentType());
	        fileEntity.setFileSize(file.getSize());
	        fileEntity.setData(file.getBytes());
	        fileEntity.setUploadTime(new Date());
	        fileEntity.setSalesOrderId(salesOrderId);
		 }else {
			fileEntity = new FileEntity();
	        fileEntity.setFileName(file.getOriginalFilename());
	        fileEntity.setFileType(file.getContentType());
	        fileEntity.setFileSize(file.getSize());
	        fileEntity.setData(file.getBytes());
	        fileEntity.setUploadTime(new Date());
	        fileEntity.setSalesOrderId(salesOrderId);
		 }
		
        
        return fileRepository.save(fileEntity);
	}

	public FileEntity getPdfFileBySalesId(String salesOrderId) {
		  Optional<FileEntity> entity= fileRepository.findBySalesOrderId(salesOrderId);
		  return entity.orElseThrow(() -> new RuntimeException("File not found with ID: " + salesOrderId));
	    }
	
	public List<SalesItem> getSalesListByVendorId(List<String> id, String className,String vendorId) {
		// get list of sales order for all sales id
		List<SalesOrder> salesOrderListbyId = salesrepo.findSalesOrderById(id);
		ArrayList<SalesItem> itemList = new ArrayList<SalesItem>();
		// get list of items for each sales order
		List<SalesItem> salesItemList = null;
		for (SalesOrder salesOrder : salesOrderListbyId) {

			if (className.equalsIgnoreCase("dc")) {
				salesItemList = getItemsWhereSupplyPriceIsGreaterThanZero(salesOrder.getId());
				for (SalesItem salesItem : salesItemList) {
					boolean value = false;
					Optional<SalesItem> item=getSalesItemById(salesItem.getId(),value);
					salesItem.set("unitName",item.get().getItem_units().getName());
					List<DesignItems> designItemList = soDesignService.getSalesOrderDesignItemListBySalesItemId(salesItem.getId());
					if(!designItemList.isEmpty()) {
						itemList.add(salesItem);
					}
					List<DeliveryChallanItems> dcItemList = dcService.getDcItemListBySoItemId(salesItem.getId());
					float todaysQty = 0;
					// if for dc item list is empty for the selected salesItemId then set
					// delivered qty to 0.
					if (dcItemList.isEmpty()) {
						todaysQty = 0;
						salesItem.set("todaysQty", todaysQty);
						salesItem.set("deliveredQty", todaysQty);
					} else {
						for (DeliveryChallanItems dcItem : dcItemList) {
							todaysQty = todaysQty + dcItem.getTodaysQty();

						}
						 if (todaysQty == salesItem.getQuantity()) {
							 itemList.remove(salesItem);
						 }
						salesItem.set("todaysQty", salesItem.getQuantity() - todaysQty);
						salesItem.set("deliveredQty", todaysQty);
					}
					
					
				}
				//itemList.addAll(salesItemList);
			} else {
				salesItemList = getSalesItemListByVendorId(salesOrder,vendorId);
				
				for (SalesItem salesItem : salesItemList) {
					boolean value = false;
					Optional<SalesItem> item=getSalesItemById(salesItem.getId(),value);
					salesItem.set("unitName",item.get().getItem_units().getName());
					List<DesignItems> designItemList=soDesignService.getSalesOrderDesignItemListBySalesItemId(salesItem.getId());
					ArrayList<DesignItems> vendoritemsList = new ArrayList<DesignItems>();
					for (DesignItems designItems : designItemList) {
						String designItemId=(String) designItems.get("itemMasterId");
						String itemId=designItemId;
						Optional<ItemMaster> itemObj = itemService.getItemById(itemId);
						designItems.set("tax",itemObj.get().getGst());
						designItems.set("itemName",itemObj.get().getItemName());
						designItems.set("unit",itemObj.get().getItem_units().getName());
						designItems.set("hsnCode",itemObj.get().getHsnCode());
						designItems.set("model",itemObj.get().getModel());
						List<Supplier> supplierList=itemService.findItemsForSelectedVendor(designItemId,className);
						if(supplierList.size()>0) {
							vendoritemsList.add(designItems);
						}
					}
					salesItem.set("designItems", designItemList);
					salesItem.set("soNum",salesItem.getSalesOrder().getId());
					salesItem.set("clientPo",salesItem.getSalesOrder().getClientPoNumber());
					salesItem.set("client",salesItem.getSalesOrder().getParty().getPartyName());
					salesItem.set("vendoritemsList", vendoritemsList);
				}
				itemList.addAll(salesItemList);
			}
		}
		
		Collections.sort(itemList);
		return itemList;
	}

	private List<SalesItem> getSalesItemListByVendorId(SalesOrder salesOrder, String vendorId) {
		List<SalesItem> salesItemList=salesOrder.getItems();
		List<SalesItem> itemList=new ArrayList<SalesItem>();
		for (SalesItem salesItem : salesItemList) {
			List<DesignItems> designItemList=soDesignService.getAllDesignItemListBySOItemId(salesItem.getId());
			List<Supplier> supplierList=new ArrayList<Supplier>();
			for (DesignItems designItem : designItemList) {
				 supplierList=itemService.findItemsForSelectedVendor(designItem.getItemId(), vendorId);
			}
			if(!supplierList.isEmpty()) {
				itemList.add(salesItem);
			}
		}
		return itemList;
	}
	
	public SalesItem getSalesItemByName(String description,String clientPoNum) {
		SalesOrder salesOrder=salesrepo.getSalesOrderByClientPoNumber(clientPoNum);
		SalesItem salesItemObj = null;
		if(salesOrder!=null) {
		List<SalesItem> salesItemList= getSalesItemsBySalesOrderId(salesOrder.getId());
		
		for (SalesItem salesItem : salesItemList) {
			if(salesItem.getDescription().equalsIgnoreCase(description)){
				salesItemObj=salesItemrepo.findSalesItemByDescription(description);
			}
		}
		}
		return salesItemObj;
	}
	
	public SalesItem getSalesItemByName(String description, String clientPoNum, String itemId) {
		if (clientPoNum == null || description == null || itemId == null) {
			return null;
		}
		SalesOrder salesOrder = salesrepo.getSalesOrderByClientPoNumber(clientPoNum);
		if (salesOrder == null) {
			return null;
		}
		List<SalesItem> salesItems = salesItemrepo.findSalesItemsBySalesOrderId(salesOrder.getId());
		String normalizedInputDesc = normalizeText(description);
		SalesItem bestByDesc = null;
		for (SalesItem salesItem : salesItems) {
			String normalizedSalesDesc = normalizeText(salesItem.getDescription());
			boolean descMatch = normalizedSalesDesc.equalsIgnoreCase(normalizedInputDesc)
					|| normalizedSalesDesc.contains(normalizedInputDesc)
					|| normalizedInputDesc.contains(normalizedSalesDesc);
			if (!descMatch) {
				continue;
			}
			List<DesignItems> designItemList = soDesignService.getAllDesignItemListBySOItemId(salesItem.getId());
			for (DesignItems designItem : designItemList) {
				if (itemId.equals(designItem.getItemId())) {
					bestByDesc = salesItem;
					break;
				}
			}
			if (bestByDesc != null) {
				break;
			}
		}
		if (bestByDesc != null) {
			return bestByDesc;
		}

		// Fallback: match by itemId present in design list, then pick the closest description.
		SalesItem best = null;
		int bestScore = -1;
		for (SalesItem salesItem : salesItems) {
			List<DesignItems> designItemList = soDesignService.getAllDesignItemListBySOItemId(salesItem.getId());
			boolean hasItem = false;
			for (DesignItems designItem : designItemList) {
				if (itemId.equals(designItem.getItemId())) {
					hasItem = true;
					break;
				}
			}
			if (!hasItem) {
				continue;
			}
			String normalizedSalesDesc = normalizeText(salesItem.getDescription());
			int score = tokenOverlapScore(normalizedInputDesc, normalizedSalesDesc);
			if (score > bestScore) {
				bestScore = score;
				best = salesItem;
			}
		}
		return best;
	}

	private int tokenOverlapScore(String a, String b) {
		if (a == null || b == null) {
			return 0;
		}
		String[] aTokens = a.split("\\s+");
		String[] bTokens = b.split("\\s+");
		java.util.HashSet<String> aSet = new java.util.HashSet<>();
		for (String t : aTokens) {
			if (t != null && !t.trim().isEmpty()) {
				aSet.add(t);
			}
		}
		int score = 0;
		for (String t : bTokens) {
			if (t != null && !t.trim().isEmpty() && aSet.contains(t)) {
				score++;
			}
		}
		return score;
	}

	private String normalizeText(String input) {
		if (input == null) {
			return "";
		}
		String normalized = input.toLowerCase().trim();
		normalized = normalized.replaceAll("[^a-z0-9]+", " ");
		return normalized.trim().replaceAll("\\s+", " ");
	}
	
	 public int archiveSalesList(List<String> ids) {
	       for (String soId : ids) {
	    	   archiveSO(soId);
	       }
		return ids.size();
	   }

	    public List<String> readIdsFromExcel(MultipartFile file) throws IOException {
	        List<String> ids = new ArrayList<>();
	        Workbook workbook = new XSSFWorkbook(file.getInputStream());
	        Sheet sheet = workbook.getSheetAt(0);

	        for (Row row : sheet) {
	            if (row.getRowNum() == 0) continue; // Skip header row
	            Cell cell = row.getCell(0); // Assuming 'id' is in the first column
	            if (cell != null) {
	                ids.add(cell.getStringCellValue());
	            }
	        }

	        workbook.close();
	        return ids;
	    }

		
		public List<SalesOrder> getAllSalesItemListWithDesignForDashboardPartial() {
			List<SalesOrder> salesOrderList = salesrepo.getSalesOrderWithDesign();
			Collections.sort(salesOrderList);
			ArrayList<SalesOrder> list=new ArrayList<SalesOrder>();
			if(salesOrderList.size()>11) {
				for (int i = salesOrderList.size()-1; i > salesOrderList.size()-11; i--) {
					list.add(salesOrderList.get(i));
				}
			}else {
				list.addAll(salesOrderList);
			}
			
			return list;
		}
	
	/**
	 * Create a defensive copy of SalesOrder to preserve old values
	 */
	private SalesOrder createSalesOrderCopy(SalesOrder original) {
		if (original == null) {
			return null;
		}
		
		SalesOrder copy = new SalesOrder();
		copy.setId(original.getId());
		copy.setCity(original.getCity());
		copy.setTotal(original.getTotal());
		copy.setTotalItems(original.getTotalItems());
		copy.setGst(original.getGst());
		copy.setGrandTotal(original.getGrandTotal());
		copy.setShippingAddress(original.getShippingAddress());
		copy.setBillingAddress(original.getBillingAddress());
		copy.setClientPoNumber(original.getClientPoNumber());
		copy.setClientPoDate(original.getClientPoDate());
		copy.setOtherTermsAndConditions(original.getOtherTermsAndConditions());
		copy.setModeOfPayment(original.getModeOfPayment());
		copy.setJurisdiction(original.getJurisdiction());
		copy.setFreight(original.getFreight());
		copy.setDelivery(original.getDelivery());
		copy.setCreated(original.getCreated());
		copy.setUpdated(original.getUpdated());
		copy.setCreatedBy(original.getCreatedBy());
		copy.setLastModifiedBy(original.getLastModifiedBy());
		// Note: Items list is not copied to avoid deep copy issues
		
		return copy;
	}

}
