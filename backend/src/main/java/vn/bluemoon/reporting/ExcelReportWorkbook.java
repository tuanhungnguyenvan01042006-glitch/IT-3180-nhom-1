package vn.bluemoon.reporting;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

final class ExcelReportWorkbook {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ExcelReportWorkbook() {}

    static byte[] generate(String failureMessage, WorkbookRenderer renderer) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            renderer.render(workbook);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            workbook.write(output);
            return output.toByteArray();
        } catch (Exception exception) {
            throw new IllegalStateException(failureMessage, exception);
        }
    }

    static int writeHeaders(Workbook workbook, Sheet sheet, String[] headers) {
        Row title = sheet.createRow(0);
        title.createCell(0).setCellValue(headers.length > 0 ? sheet.getSheetName().replace('_', ' ') : "");
        CellStyle titleStyle = workbook.createCellStyle();
        Font titleFont = workbook.createFont();
        titleFont.setBold(true);
        titleFont.setFontHeightInPoints((short) 14);
        titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());
        titleStyle.setFont(titleFont);
        title.getCell(0).setCellStyle(titleStyle);

        Row header = sheet.createRow(1);
        CellStyle headerStyle = workbook.createCellStyle();
        headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setBorderBottom(BorderStyle.THIN);
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerFont.setColor(IndexedColors.DARK_BLUE.getIndex());
        headerStyle.setFont(headerFont);
        for (int index = 0; index < headers.length; index++) {
            Cell cell = header.createCell(index);
            cell.setCellValue(headers[index]);
            cell.setCellStyle(headerStyle);
        }
        sheet.createFreezePane(0, 2);
        return 2;
    }

    static void fitColumns(Sheet sheet, int columns) {
        for (int index = 0; index < columns; index++) {
            sheet.autoSizeColumn(index);
            sheet.setColumnWidth(index, Math.min(sheet.getColumnWidth(index) + 512, 12000));
        }
    }

    static void setText(Row row, int column, String value) {
        row.createCell(column).setCellValue(sanitizeText(value));
    }

    static void setDate(Row row, int column, LocalDate value) {
        if (value == null) {
            setText(row, column, "");
            return;
        }
        row.createCell(column).setCellValue(value.format(DATE_FORMAT));
    }

    static void setMoney(Row row, int column, java.math.BigDecimal value) {
        row.createCell(column).setCellValue(value == null ? "0.00" : value.toPlainString());
    }

    static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static String sanitizeText(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) trimmed = "'" + trimmed;
        return trimmed.replace("\r", " ").replace("\n", " ");
    }

    @FunctionalInterface
    interface WorkbookRenderer {
        void render(XSSFWorkbook workbook) throws Exception;
    }
}
