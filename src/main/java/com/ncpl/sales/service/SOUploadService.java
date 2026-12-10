package com.ncpl.sales.service;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Date;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.ncpl.sales.model.Party;
import com.ncpl.sales.model.SalesItem;
import com.ncpl.sales.model.SalesOrder;
import com.ncpl.sales.model.Units;
import com.ncpl.sales.repository.PartyRepo;
import com.ncpl.sales.repository.SalesItemRepo;
import com.ncpl.sales.repository.SalesRepo;
import com.ncpl.sales.service.SalesOrderAuditService;

@Service
public class SOUploadService {
	 @Autowired
	    private SalesRepo salesOrderRepository;
	 @Autowired
	 	private PartyService partyService;
	 @Autowired
	 	private SalesItemRepo salesItemRepository;
	 @Autowired
	 	PartyRepo partyrepo;
	 @Autowired
	 	SalesService salesService;
	 @Autowired
	 	ItemMasterService itemService;
	@Autowired
	 	SalesOrderAuditService auditService;

	  @SuppressWarnings("resource")
	public List<String> parseExcelFile(MultipartFile file) throws Exception {
		  return parse(file, null, false);
	  }

	/**
	 * Client PO number, party name and amount (sub-total or grand total) from the Excel must all appear
	 * in the PDF text (text layer first, OCR for scanned PDFs).
	 */
	public static List<String> verifyAgainstPdf(MultipartFile pdf, String poNumber, String partyName, double total, double grandTotal) {
		return verifyAgainstPdf(pdf, poNumber, partyName, total, grandTotal, null);
	}

	/** Set by the overload below when ONLY the amount differs and the PDF's own amount could be read. */
	public static final class PdfCheck {
		public boolean amountMismatch;
		public double pdfAmount;
	}

	public static String amountMessage(double total, double grandTotal) {
		return "Amount does not match the PDF (Excel total " + String.format("%.2f", total)
				+ ", with GST " + String.format("%.2f", grandTotal) + ").";
	}

	/**
	 * With a non-null {@code out}, an amount mismatch is NOT added to the errors when the PDF's amount is known:
	 * it is reported in {@code out} so the caller can show both values and let the user proceed.
	 */
	public static List<String> verifyAgainstPdf(MultipartFile pdf, String poNumber, String partyName, double total,
			double grandTotal, PdfCheck out) {
		List<String> errors = new ArrayList<>();
		String text;
		try {
			StringBuilder sb = new StringBuilder();
			com.itextpdf.text.pdf.PdfReader reader = new com.itextpdf.text.pdf.PdfReader(pdf.getBytes());
			try {
				for (int p = 1; p <= reader.getNumberOfPages(); p++) {
					sb.append(com.itextpdf.text.pdf.parser.PdfTextExtractor.getTextFromPage(reader, p)).append(' ');
				}
			} finally {
				reader.close();
			}
			text = sb.toString();
		} catch (Exception e) {
			errors.add("Could not read the Client PO PDF: " + e.getMessage());
			return errors;
		}
		boolean ocr = false;
		if (text.trim().isEmpty()) {
			// scanned image PDF: no text layer, so read the page images with OCR
			try {
				text = ocrPdf(pdf.getBytes());
				ocr = true;
			} catch (Throwable e) {
				errors.add("Client PO PDF is a scanned image and OCR failed: " + e.getMessage());
				return errors;
			}
			if (text.trim().isEmpty()) {
				errors.add("Could not read any text from the Client PO PDF (even with OCR). Please upload a clearer PDF.");
				return errors;
			}
		}
		String alnum = normAlnum(text, ocr);
		if (!found(alnum, normAlnum(String.valueOf(poNumber), ocr), ocr)) {
			errors.add("Client PO Number '" + poNumber + "' does not match the PDF.");
		}
		if (!found(alnum, normAlnum(String.valueOf(partyName), ocr), ocr)) {
			errors.add("Party name '" + partyName + "' does not match the PDF.");
		}
		if (total <= 0 && grandTotal <= 0) {
			errors.add("Total amount is 0, so it cannot be checked against the PDF. Enter the items and prices first.");
		} else if (!amountInText(text, total) && !amountInText(text, grandTotal)) {
			Double pdfAmt = out == null ? null : largestRupeeAmount(text);
			if (pdfAmt != null) {
				out.amountMismatch = true;
				out.pdfAmount = pdfAmt;
			} else {
				errors.add(amountMessage(total, grandTotal));
			}
		}
		return errors;
	}

	/**
	 * shortcut: the PDF's own amount is the largest "Rs. 92, 00, 263/-" style figure in the text (the contract sum
	 * beats AMC/other lines); upgrade if POs state amounts another way. Null when none found.
	 */
	private static Double largestRupeeAmount(String text) {
		java.util.regex.Matcher m = java.util.regex.Pattern
				.compile("(?i)(?:rs\\.?|inr|₹)\\s*(\\d[\\d,\\s]*\\d)(\\.\\d+)?\\s*/-").matcher(text);
		Double best = null;
		while (m.find()) {
			try {
				double v = Double.parseDouble(m.group(1).replaceAll("[^\\d]", "") + (m.group(2) == null ? "" : m.group(2)));
				if (best == null || v > best) best = v;
			} catch (NumberFormatException ignore) { /* not a number */ }
		}
		return best;
	}

	/** Lower-case letters/digits only; for OCR text also fold look-alikes (o->0, i/l->1) on both sides. */
	private static String normAlnum(String s, boolean ocr) {
		String r = s.toLowerCase().replaceAll("[^a-z0-9]", "");
		return ocr ? r.replace('o', '0').replace('i', '1').replace('l', '1') : r;
	}

	/**
	 * Exact containment for text PDFs. For OCR text allow one misread character (e.g. "/" read as "A")
	 * in needles of 8+ chars, but every digit of the needle must still appear exactly in the page text.
	 */
	private static boolean found(String hay, String needle, boolean ocr) {
		if (hay.contains(needle)) return true;
		if (!ocr || needle.length() < 8) return false;
		String digits = needle.replaceAll("\\D", "");
		if (!hay.replaceAll("\\D", "").contains(digits)) return false;
		// Sellers approximate substring search, max 1 edit
		int m = needle.length();
		int[] prev = new int[m + 1], cur = new int[m + 1];
		for (int i = 0; i <= m; i++) prev[i] = i;
		for (int j = 1; j <= hay.length(); j++) {
			cur[0] = 0;
			for (int i = 1; i <= m; i++) {
				int sub = prev[i - 1] + (needle.charAt(i - 1) == hay.charAt(j - 1) ? 0 : 1);
				cur[i] = Math.min(sub, Math.min(prev[i] + 1, cur[i - 1] + 1));
			}
			if (cur[m] <= 1) return true;
			int[] t = prev; prev = cur; cur = t;
		}
		return false;
	}

	/** shortcut: first 10 pages at 300 DPI, English only; tessdata dir from -Docr.tessdata.path (default ./tessdata). */
	private static String ocrPdf(byte[] pdfBytes) throws Exception {
		net.sourceforge.tess4j.Tesseract t = new net.sourceforge.tess4j.Tesseract();
		t.setDatapath(System.getProperty("ocr.tessdata.path", "tessdata"));
		t.setLanguage("eng");
		StringBuilder sb = new StringBuilder();
		try (org.apache.pdfbox.pdmodel.PDDocument doc = org.apache.pdfbox.pdmodel.PDDocument.load(pdfBytes)) {
			org.apache.pdfbox.rendering.PDFRenderer renderer = new org.apache.pdfbox.rendering.PDFRenderer(doc);
			for (int p = 0; p < Math.min(doc.getNumberOfPages(), 10); p++) {
				sb.append(t.doOCR(renderer.renderImageWithDPI(p, 300))).append(' ');
			}
		}
		return sb.toString();
	}

	/** True if some whole number token in the text (commas ignored, 2-decimal rounding) equals the amount. */
	private static boolean amountInText(String text, double amount) {
		if (amount <= 0) return false;
		BigDecimal want = BigDecimal.valueOf(amount).setScale(2, java.math.RoundingMode.HALF_UP);
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?").matcher(text);
		while (m.find()) {
			try {
				if (new BigDecimal(m.group().replace(",", "")).setScale(2, java.math.RoundingMode.HALF_UP).compareTo(want) == 0) {
					return true;
				}
			} catch (NumberFormatException ignore) { /* not a number */ }
		}
		return false;
	}

	public List<String> parseExcelFile(MultipartFile file, MultipartFile clientPoPdf) throws Exception {
		  return parse(file, clientPoPdf, true);
	  }

	  @SuppressWarnings("resource")
	private List<String> parse(MultipartFile file, MultipartFile clientPoPdf, boolean requirePdf) throws Exception {
	        List<String> errors = new ArrayList<>();
	        
	        Workbook workbook;
	        SimpleDateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy");
	    	 try (InputStream inputStream = file.getInputStream()){
	    			 if (file.getOriginalFilename().endsWith(".xls")) {
	    	                workbook = new HSSFWorkbook(inputStream); // For older Excel files (.xls)
	    	            } else if (file.getOriginalFilename().endsWith(".xlsx")) {
	    	                workbook = new XSSFWorkbook(inputStream); // For newer Excel files (.xlsx)
	    	            } else {
	    	                throw new IllegalArgumentException("Invalid file format. Only .xls and .xlsx files are supported.");
	    	            }
	    			 Sheet sheet = workbook.getSheetAt(0);
	    	            int rowNum = 2; // Data starts from row 3

	    	           
	    	                Row row = sheet.getRow(rowNum);
					if (row == null) {
						errors.add("Sales order header row is missing.");
						return errors;
					}
	    	               // if (row == null) continue;

	    	                

	    	                SalesOrder salesOrder = null;
	    	                List<SalesItem> salesItems = new ArrayList<>();

	    	                //  Sales Order (Header) Validations
	    	                String clientPoNumber = getStringCellValue(row.getCell(0));
	    	                //Optional<SalesOrder> salesOrderObj = salesOrderRepository.getSalesOrderByClientPoNo(clientPoNumber);
	    	                if (clientPoNumber.isEmpty()) {
	    	                	errors.add("Client PO Number is mandatory.");
	    	                	workbook.close();
	    	                	return errors;
	    	                }
	    	                else if (requirePdf && (clientPoPdf == null || clientPoPdf.isEmpty()) && !clientPoNumber.toLowerCase().replaceAll("[\\s-]", "").contains("nonbillable")) {
	    	                	// same rule as the + (new SO) screen: Client PO PDF required unless Non Billable
	    	                	errors.add("Client PO PDF is mandatory (not required for Non Billable).");
	    	                	workbook.close();
	    	                	return errors;
	    	                }
	    	                else if (salesOrderRepository.existsByClientPoNumberIgnoreCase(clientPoNumber)) {
	    	                	errors.add("Duplicate Client PO Number: " + clientPoNumber + " is already uploaded. Duplicate upload is not allowed.");
	    	                	workbook.close();
	    	                	return errors;
	    	                	//salesOrder = salesOrderObj.get();
	    	                }else {
	    	                	salesOrder = new SalesOrder();
	    	                	salesOrder.setId("");
	    	                }
	    	                salesOrder.setClientPoNumber(clientPoNumber);
	    	                Date clientPoDate = getDateCellValue(row.getCell(1), errors, rowNum + 1, "Client PO Date");
	    	                salesOrder.setClientPoDate(clientPoDate);
	    	                
	    	                String partyName=getStringCellValue(row.getCell(2));
	     	                Party party=partyrepo.findByName(partyName);
	     	                
	     	               if (party == null) {
	     	            	  errors.add("Party is invalid or does not exist.");
	    	                } else {
	    	                	 salesOrder.setParty(party);
	    	                	 // SO upload sheet has no address columns: default billing and shipping to the party's main address (party id)
	    	                	 salesOrder.setBillingAddress(party.getId());
	    	                	 salesOrder.setShippingAddress(party.getId());
	    	                }
	     	               
	    	                salesOrder.setRegion(getStringCellValue(row.getCell(3)));
	    	                Integer gstRate = getIntCellValue(row.getCell(4), errors, rowNum + 1, "Tax Rate");

	    	                if (gstRate == null) {
	    	                    // Skip setting GST if it's null to avoid NullPointerException
	    	                	salesOrder.setGstRate(0);// Default to 0 or handle accordingly
	    	                } else if (gstRate < 0) {
	    	                    errors.add("Row " + (rowNum + 1) + ": Tax Rate cannot be negative.");
	    	                } else {
	    	                    salesOrder.setGstRate(gstRate);
	    	                }
	    	                
	    	               // Date projectClosureDate = getDateCellValue(row.getCell(5), errors, rowNum, dateFormat);
	    	                //if (projectClosureDate == null) salesOrder.setProjectClosureDate(null);
	    	              //  salesOrder.setProjectClosureDate(projectClosureDate);
                        int paymentColumn = findPaymentColumn(sheet, row);
                        if (paymentColumn < 0) {
                            errors.add("Unrecognised Payment through Other Terms layout (columns F-L).");
                            return errors;
                        }
                        salesOrder.setModeOfPayment(getStringCellValue(row.getCell(paymentColumn)));
                        salesOrder.setJurisdiction(getStringCellValue(row.getCell(paymentColumn + 1)));
                        salesOrder.setFreight(getStringCellValue(row.getCell(paymentColumn + 2)));
                        salesOrder.setDelivery(getStringCellValue(row.getCell(paymentColumn + 3)));
                        salesOrder.setWarranty(getStringCellValue(row.getCell(paymentColumn + 4)));
                        salesOrder.setOtherTermsAndConditions(getStringCellValue(row.getCell(paymentColumn + 5)));
	    	                rowNum=6;
	    	                float total=0;
	    	                float gst=0;
	    	                float grandTotal=0;
	                Map<String, Units> unitsByName = new HashMap<>();
	                for (Units unit : itemService.getUnitList()) {
	                    unitsByName.put(normalizeUnitName(unit.getName()), unit);
	                }
	    	                
	    	                Map<String, Units> unitCache = new HashMap<>();
	    	                while (rowNum <= sheet.getLastRowNum()) {
	    	                	 Row itemRow = sheet.getRow(rowNum);
	                    if (isBlankItemRow(itemRow)) {
	                        rowNum++;
	                        continue;
	                    }
	    	                	 
	    	                	 List<String> rowErrors = new ArrayList<>();
		    	                // ✅ Sales Items (Details) Validations
		    	                SalesItem salesItem = new SalesItem();
	
		    	                salesItem.setSlNo(getStringCellValue(itemRow.getCell(0)));
		    	                String description=getStringCellValue(itemRow.getCell(1));
		    	                if (description.isEmpty()) rowErrors.add("Description is mandatory.");
		    	                salesItem.setDescription(description);
		    	                salesItem.setModelNo(getStringCellValue(itemRow.getCell(5)));
	
		    	                salesItem.setHsnCode(getStringCellValue(itemRow.getCell(6)));
		    	                salesItem.setServicehsnCode(getStringCellValue(itemRow.getCell(7)));
	
		                String unitName = normalizeUnitName(getStringCellValue(itemRow.getCell(9)));
		                boolean heading = "heading".equals(unitName) || "heading.".equals(unitName);
		                Float qty = heading && isBlankCell(itemRow.getCell(8)) ? 0f
		                    : getFloatCellValue(itemRow.getCell(8), rowErrors, rowNum + 1, "Quantity");
		    	                if (qty == null) {
		    	                	qty=(float) 0.0;
		    	                	salesItem.setQuantity(0);
		    	                }
		    	                else if( qty < 0) {
		    	                	rowErrors.add("Row " + (rowNum + 1) + ": Quantity cannot be negative.");
		    	                }else {
		    	                	salesItem.setQuantity(qty);
		    	                }
		                Units unitObj=unitsByName.get(unitName);
		                if (unitObj == null && !unitName.isEmpty()) {
		                    unitObj = unitsByName.get(unitName.endsWith(".")
		                            ? unitName.substring(0, unitName.length() - 1) : unitName + ".");
		                }
		    	                
		    	                if (unitObj == null) {
		    	                    rowErrors.add("Unit is invalid or does not exist.");
		    	                } else {
		    	                	salesItem.setItem_units(unitObj);
		    	                	salesItem.setUnit(String.valueOf(unitObj.getId()));
		    	                }
	
		    	                
		                Float unitPrice = heading && isBlankCell(itemRow.getCell(10)) ? 0f
		                    : getFloatCellValue(itemRow.getCell(10), rowErrors, rowNum + 1, "Unit Price");
		    	                if (unitPrice == null) {
		    	                	unitPrice=(float) 0.0;
		    	                	salesItem.setUnitPrice(0);
		    	                }
		    	                else if( unitPrice < 0) {
		    	                	rowErrors.add("Row " + (rowNum + 1) + ": Unit Price cannot be negative.");
		    	                }else {
		    	                	salesItem.setUnitPrice(unitPrice);
		    	                }
		    	                
		                Float servicePrice = heading && isBlankCell(itemRow.getCell(11)) ? 0f
		                    : getFloatCellValue(itemRow.getCell(11), rowErrors, rowNum + 1, "Service Price");
		    	                if (servicePrice == null) {
		    	                	servicePrice=(float) 0.0;
		    	                	salesItem.setServicePrice(0);
		    	                }
		    	                else if( servicePrice < 0) {
		    	                	rowErrors.add("Row " + (rowNum + 1) + ": Service Price cannot be negative.");
		    	                }else {
		    	                	salesItem.setServicePrice(servicePrice);
		    	                }
		    	                Float amount=(qty*unitPrice)+(qty*servicePrice);
		    	                salesItem.setAmount(amount);
		    	                
		    	                // ✅ If errors found, add to error list and skip saving
		    	                if (!rowErrors.isEmpty()) {
		    	                    errors.add("Row " + (rowNum + 1) + ": " + String.join(" | ", rowErrors));
		    	                    rowNum++;
		    	                    continue;
		    	                }
	
		    	                // ✅ Save to Database
		    	                salesItem.setSalesOrder(salesOrder);
		    	                salesItems.add(salesItem);
		                total=total+amount;
		    	                
		    	                rowNum++;
	    	                }

                        if (errors.isEmpty() && salesOrder.getId() != null && !salesOrder.getId().isEmpty()) {
                            salesItems = newSalesItems(
                                    salesItemRepository.findSalesItemsBySalesOrderId(salesOrder.getId()), salesItems);
                            if (salesItems.isEmpty()) {
                                errors.add("This sales order file is already uploaded. No new items were found.");
                                return errors;
                            }
                            total = 0f;
                            for (SalesItem item : salesItems) total += item.getAmount();
                        }
	    	                
	    	                
	    	                
	    	                if (salesOrder.getId() == null || salesOrder.getId().isEmpty()) {
	    	                	salesOrder.setTotal(total);
	    	                	if(party!=null) {
			    	                if(party.getId()!="C1143"){
			    	                	//float gstRateValue=gstRate/100;
			    	      		      gst=gstRate*total/100;
			    	      		    gst =(float) ( Math.round(gst * 100.0) / 100.0);
			    	      		    }else{
			    	      		    	gst=0;
			    	      		    }
		    	                }else {
		    	                	gst=0;
		    	                }
		    	                salesOrder.setGst(gst);
	    	                	grandTotal=total+gst;
		    	                salesOrder.setGrandTotal(Math.round(grandTotal * 100.0) / 100.0);
	    	                	salesOrder.setItems(salesItems);
	    	                }else {
	    	                	total=(float) (total+salesOrder.getTotal());
	    	                	salesOrder.setTotal(total);
	    	                	if(party!=null) {
			    	                if(party.getId()!="C1143"){
			    	                	//float gstRateValue=gstRate/100;
			    	      		      gst=gstRate*total/100;
			    	      		    gst =(float) ( Math.round(gst * 100.0) / 100.0);
			    	      		    }else{
			    	      		    	gst=0;
			    	      		    }
		    	                }else {
		    	                	gst=0;
		    	                }
		    	                salesOrder.setGst(gst);
	    	                	grandTotal=total+gst;
		    	                salesOrder.setGrandTotal(Math.round(grandTotal * 100.0) / 100.0);
	    	                }
	    	                
	    	               
	    	                if (errors.isEmpty() && clientPoPdf != null && !clientPoPdf.isEmpty()) {
	    	                	errors.addAll(verifyAgainstPdf(clientPoPdf, clientPoNumber, party.getPartyName(),
	    	                			salesOrder.getTotal(), salesOrder.getGrandTotal()));
	    	                }

	    	                if (errors.isEmpty()) {
	    	                	// Use SalesService for proper audit logging instead of direct repository save
	    	                	if (salesOrder.getId() == null || salesOrder.getId().isEmpty()) {
	    	                		// New sales order - use savesales method which includes audit logging
	    	                		SalesOrder saved = salesService.savesales(salesOrder, party.getId());
	    	                		if (clientPoPdf != null && !clientPoPdf.isEmpty()) {
	    	                			salesService.storeFile(clientPoPdf, saved.getId());
	    	                		}
	    	                	} else {
	    	                		// Existing sales order - use update method which includes audit logging
                                salesItemRepository.saveAll(salesItems);
	    	                		salesOrderRepository.save(salesOrder);
	    	                		// Log audit for the update
	    	                		try {
	    	                			auditService.logSalesOrderUpdate(
	    	                				salesOrder, // Both old and new are the same for upload
	    	                				salesOrder, 
	    	                				"system", // Performed by system during upload
	    	                				null
	    	                			);
	    	                		} catch (Exception e) {
	    	                			System.err.println("Error logging audit for sales order upload: " + e.getMessage());
	    	                			e.printStackTrace();
	    	                		}
	    	                	}
	    	                }

	    	            } catch (IOException e) {
	    	                errors.add("Error reading Excel file: " + e.getMessage());
	    	            }
	         return errors;
	     }

	  static List<SalesItem> newSalesItems(List<SalesItem> existing, List<SalesItem> uploaded) {
	      Map<List<Object>, Integer> existingCounts = new HashMap<>();
	      for (SalesItem item : existing) {
	          List<Object> key = itemKey(item);
	          existingCounts.put(key, existingCounts.getOrDefault(key, 0) + 1);
	      }
	      List<SalesItem> newItems = new ArrayList<>();
	      for (SalesItem item : uploaded) {
	          List<Object> key = itemKey(item);
	          int count = existingCounts.getOrDefault(key, 0);
	          if (count > 0) {
	              existingCounts.put(key, count - 1);
	          } else {
	              newItems.add(item);
	          }
	      }
	      return newItems;
	  }

	  private static List<Object> itemKey(SalesItem item) {
	      return java.util.Arrays.asList(item.getSlNo(), item.getDescription(), item.getModelNo(),
	              item.getHsnCode(), item.getServicehsnCode(), item.getUnit(),
	              item.getQuantity(), item.getUnitPrice(), item.getServicePrice());
	  }
	  
	  private boolean isBlankCell(Cell cell) {
	      return cell == null || cell.getCellType() == Cell.CELL_TYPE_BLANK
	              || (cell.getCellType() == Cell.CELL_TYPE_STRING && cell.getStringCellValue().trim().isEmpty());
	  }

	  private boolean isBlankItemRow(Row row) {
	      if (row == null) return true;
	      for (int column = 0; column <= 11; column++) {
	          if (!isBlankCell(row.getCell(column))) return false;
	      }
	      return true;
	  }

	  private String normalizeUnitName(String name) {
	      return name.replace('\u00a0', ' ').trim().replaceAll("\\s+", " ")
	              .toLowerCase(Locale.ROOT);
	  }

	  private static final String[] TERM_HEADERS = {
	          "payment", "jurisdiction", "freight", "delivery", "warranty", "other"
	  };

	  private int findPaymentColumn(Sheet sheet, Row dataRow) {
	      for (int rowIndex = 0; rowIndex <= 1; rowIndex++) {
	          Row header = sheet.getRow(rowIndex);
	          if (header == null) continue;
	          for (int start : new int[] {5, 6}) {
	              boolean matches = true;
	              for (int offset = 0; offset < TERM_HEADERS.length; offset++) {
	                  if (!getStringCellValue(header.getCell(start + offset))
	                          .toLowerCase(Locale.ROOT).contains(TERM_HEADERS[offset])) {
	                      matches = false;
	                      break;
	                  }
	              }
	              if (matches) return start;
	          }
	      }
	      boolean fFilled = !getStringCellValue(dataRow.getCell(5)).isEmpty();
	      boolean lFilled = !getStringCellValue(dataRow.getCell(11)).isEmpty();
	      if (lFilled && !fFilled) return 6;
	      if (!lFilled) return 5;
	      return -1;
	  }

	  private String getStringCellValue(Cell cell) {
	        if (cell == null) return "";
	        
	        switch (cell.getCellType()) {
	            case Cell.CELL_TYPE_STRING:
	                return cell.getStringCellValue().trim();
	            case Cell.CELL_TYPE_NUMERIC:
	                if (DateUtil.isCellDateFormatted(cell)) {
	                    // Convert date cells to string format (optional)
	                    SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
	                    return dateFormat.format(cell.getDateCellValue());
	                } else {
	                    return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
	                }
	            case Cell.CELL_TYPE_BOOLEAN:
	                return String.valueOf(cell.getBooleanCellValue());
	            case Cell.CELL_TYPE_FORMULA:
	                return cell.getCellFormula(); // Return formula as a string
	            default:
	                return "";
	        }
	    }




	     private Integer getIntCellValue(Cell cell, List<String> errors, int rowNum, String columnName) {
	    	    if (cell == null) {
	    	        errors.add("Row " + rowNum + ": " + columnName + " is mandatory.");
	    	        return null;
	    	    }

	    	    if (cell.getCellType() == Cell.CELL_TYPE_NUMERIC) {
	    	        return (int) cell.getNumericCellValue(); // Convert to Integer
	    	    } else {
	    	        errors.add("Row " + rowNum + ": " + columnName + " must be a numeric value.");
	    	        return null;
	    	    }
	    	}

	     private Long getLongCellValue(Cell cell) {
	         return (cell == null) ? null : (long) cell.getNumericCellValue();
	     }

	     private Double getDoubleCellValue(Cell cell) {
	    	 if (cell == null) return null;

	    	    switch (cell.getCellType()) {
	    	        case Cell.CELL_TYPE_NUMERIC:
	    	            return  cell.getNumericCellValue(); // Direct numeric value

	    	        case Cell.CELL_TYPE_STRING:
	    	            try {
	    	                return Double.parseDouble(cell.getStringCellValue().trim()); // Convert text to number
	    	            } catch (NumberFormatException e) {
	    	                return null; // Invalid number format
	    	            }

	    	        default:
	    	            return null;
	    	    }
	    	}
	     private Float getFloatCellValue(Cell cell, List<String> errors, int rowNum, String columnName) {
	    	    if (cell == null) {
	    	        errors.add("Row " + rowNum + ": " + columnName + " is mandatory.");
	    	        return null;
	    	    }

	    	    if (cell.getCellType() == Cell.CELL_TYPE_NUMERIC) {
	    	        return (float) cell.getNumericCellValue(); // Convert to Float
		    } else if (cell.getCellType() == Cell.CELL_TYPE_STRING) {
		        try {
		            return Float.parseFloat(cell.getStringCellValue().trim());
		        } catch (NumberFormatException e) {
		            errors.add("Row " + rowNum + ": " + columnName + " must be a numeric value.");
		            return null;
		        }
	    	    } else {
	    	        errors.add("Row " + rowNum + ": " + columnName + " must be a numeric value.");
	    	        return null;
	    	    }
	    	}
	     private Date getDateCellValue(Cell cell, List<String> errors, int rowNum, String columnName) {
	    	    if (cell == null) {
	    	        errors.add("Row " + rowNum + ": " + columnName + " is mandatory.");
	    	        return null;
	    	    }

	    	    if (cell.getCellType() == Cell.CELL_TYPE_NUMERIC && DateUtil.isCellDateFormatted(cell)) {
	    	        return new Date(cell.getDateCellValue().getTime()); // Convert java.util.Date to java.sql.Date
	    	    } else {
	    	        errors.add("Row " + rowNum + ": " + columnName + " must be a valid date (MM/DD/YYYY).");
	    	        return null;
	    	    }
	    	}

	 }