package com.ncpl.sales.service;

import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.springframework.web.servlet.view.document.AbstractXlsxView;

public class itemListExcel extends AbstractXlsxView {

	private static final String[] HEADERS = { "Id", "Model No", "Description", "HSN", "Units", "Location", "Make",
			"Stock", "Supplier", "Client Name", "Supply Price", "Stock Value" };
	private static final int[] WIDTHS = { 27, 54, 51, 20, 13, 51, 34, 7, 11, 54, 28, 11 };

	@SuppressWarnings("unchecked")
	@Override
	protected void buildExcelDocument(Map<String, Object> model, Workbook workbook, HttpServletRequest request,
			HttpServletResponse response) throws Exception {
		response.setHeader("Content-Disposition", "attachment; filename=\"Current Item Stock.xlsx\"");
		// each row holds the first 11 columns, in HEADERS order
		List<Object[]> rows = (List<Object[]>) model.get("itemsData");

		Font plain = font(workbook, false);
		Font bold = font(workbook, true);
		CellStyle title = workbook.createCellStyle();
		title.setFont(plain);
		title.setAlignment(CellStyle.ALIGN_CENTER);
		CellStyle header = bordered(workbook, bold);
		CellStyle text = bordered(workbook, plain);
		CellStyle number = bordered(workbook, plain);
		number.setDataFormat((short) 1); // "0"

		Sheet sheet = workbook.createSheet("Sheet1");
		for (int i = 0; i < WIDTHS.length; i++) {
			sheet.setColumnWidth(i, WIDTHS[i] * 256);
		}

		Cell heading = sheet.createRow(0).createCell(0);
		heading.setCellValue("Current Item Stock");
		heading.setCellStyle(title);
		sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 10));

		Row headerRow = sheet.createRow(1);
		for (int i = 0; i < HEADERS.length; i++) {
			Cell cell = headerRow.createCell(i);
			cell.setCellValue(HEADERS[i]);
			cell.setCellStyle(i == 11 ? text : header);
		}

		int rowNo = 2;
		for (Object[] values : rows) {
			Row row = sheet.createRow(rowNo++);
			for (int i = 0; i < values.length; i++) {
				write(row.createCell(i), values[i], text, number);
			}
			Cell value = row.createCell(11);
			value.setCellFormula("H" + rowNo + "*K" + rowNo);
			value.setCellStyle(text);
		}

		Row totalRow = sheet.createRow(rowNo);
		for (int i = 0; i < 11; i++) {
			totalRow.createCell(i).setCellStyle(text);
		}
		Cell total = totalRow.createCell(11);
		if (!rows.isEmpty()) {
			total.setCellFormula("SUM(L3:L" + rowNo + ")");
		}
		total.setCellStyle(header);
		workbook.setForceFormulaRecalculation(true);
	}

	// Numeric-looking text (e.g. HSN) becomes a number, as in the sample; leading zeros stay text.
	private void write(Cell cell, Object value, CellStyle text, CellStyle number) {
		String s = value == null ? "" : value.toString();
		if (value instanceof Number || s.matches("[1-9]\\d{0,14}")) {
			cell.setCellValue(Double.parseDouble(s));
			cell.setCellStyle(number);
		} else {
			cell.setCellValue(s);
			cell.setCellStyle(text);
		}
	}

	private Font font(Workbook workbook, boolean bold) {
		Font font = workbook.createFont();
		font.setFontName("Times New Roman");
		font.setFontHeightInPoints((short) 11);
		if (bold) {
			font.setBoldweight(Font.BOLDWEIGHT_BOLD);
		}
		return font;
	}

	private CellStyle bordered(Workbook workbook, Font font) {
		CellStyle style = workbook.createCellStyle();
		style.setFont(font);
		style.setBorderTop(CellStyle.BORDER_THIN);
		style.setBorderBottom(CellStyle.BORDER_THIN);
		style.setBorderLeft(CellStyle.BORDER_THIN);
		style.setBorderRight(CellStyle.BORDER_THIN);
		return style;
	}
}
