package com.nl2sql.export;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.nl2sql.dto.Dto.ChartSpec;
import com.nl2sql.dto.Dto.QueryResult;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.imageio.ImageIO;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/** Builds CSV / Excel / PDF reports from the REAL query result. */
@Component
public class ReportExporter {

    public record ReportData(String question, String sql, QueryResult result, LocalDateTime generatedAt) {
        public static ReportData of(String question, String sql, QueryResult result) {
            return new ReportData(question, sql, result, LocalDateTime.now(ZoneId.systemDefault()));
        }
    }

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss");
    private static final int PDF_MAX_ROWS = 300;

    // ---------------- CSV ----------------
    public byte[] csv(ReportData r) {
        StringBuilder sb = new StringBuilder("﻿"); // BOM so Excel opens UTF-8 correctly
        sb.append(csvLine(r.result().columns().stream().map(c -> (Object) c).toList()));
        for (List<Object> row : r.result().rows()) {
            sb.append(csvLine(row));
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String csvLine(List<Object> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(csvCell(values.get(i)));
        }
        return sb.append("\r\n").toString();
    }

    private static String csvCell(Object v) {
        if (v == null) return "";
        String s = v.toString();
        // guard against spreadsheet formula injection from text cells
        if (v instanceof String && !s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    // ---------------- Excel ----------------
    public byte[] excel(ReportData r) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle bold = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font f = wb.createFont();
            f.setBold(true);
            bold.setFont(f);

            Sheet info = wb.createSheet("Report");
            String[][] meta = {
                    {"Question", r.question()},
                    {"Generated SQL", r.sql()},
                    {"Report date", r.generatedAt().format(DATE_FMT)},
                    {"Rows returned", String.valueOf(r.result().rowCount())},
                    {"Execution time (ms)", String.valueOf(r.result().executionMs())},
                    {"Summary", r.result().summary()}};
            for (int i = 0; i < meta.length; i++) {
                Row row = info.createRow(i);
                Cell k = row.createCell(0);
                k.setCellValue(meta[i][0]);
                k.setCellStyle(bold);
                row.createCell(1).setCellValue(meta[i][1]);
            }
            info.setColumnWidth(0, 24 * 256);
            info.setColumnWidth(1, 100 * 256);

            Sheet data = wb.createSheet("Results");
            Row head = data.createRow(0);
            List<String> cols = r.result().columns();
            for (int c = 0; c < cols.size(); c++) {
                Cell cell = head.createCell(c);
                cell.setCellValue(cols.get(c));
                cell.setCellStyle(bold);
                data.setColumnWidth(c, Math.min(60, Math.max(14, cols.get(c).length() + 4)) * 256);
            }
            int rowIdx = 1;
            for (List<Object> values : r.result().rows()) {
                Row row = data.createRow(rowIdx++);
                for (int c = 0; c < values.size(); c++) {
                    Object v = values.get(c);
                    if (v == null) continue;
                    Cell cell = row.createCell(c);
                    if (v instanceof Number n) cell.setCellValue(n.doubleValue());
                    else if (v instanceof Boolean b) cell.setCellValue(b);
                    else cell.setCellValue(v.toString());
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not create Excel report: " + e.getMessage(), e);
        }
    }

    // ---------------- PDF ----------------
    public byte[] pdf(ReportData r) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Font h2 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 10);
            Font mono = FontFactory.getFont(FontFactory.COURIER, 9);

            doc.add(new Paragraph("SQL PILOT - Query Report", title));
            doc.add(new Paragraph("Report date: " + r.generatedAt().format(DATE_FMT), body));
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("Question", h2));
            doc.add(new Paragraph(r.question(), body));
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Generated SQL", h2));
            doc.add(new Paragraph(r.sql(), mono));
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("Execution details", h2));
            doc.add(new Paragraph("Rows returned: " + r.result().rowCount()
                    + (r.result().truncated() ? " (limited)" : "")
                    + "   |   Execution time: " + r.result().executionMs() + " ms", body));
            doc.add(new Paragraph(r.result().summary(), body));
            doc.add(new Paragraph(" "));

            ChartSpec chart = r.result().chart();
            if (chart != null) {
                doc.add(new Paragraph("Chart: " + chart.valueColumn() + " by " + chart.labelColumn(), h2));
                Image img = Image.getInstance(chartPng(chart));
                img.scaleToFit(620, 280);
                img.setAlignment(Element.ALIGN_LEFT);
                doc.add(img);
                doc.add(new Paragraph(" "));
            }

            doc.add(new Paragraph("Result data", h2));
            doc.add(resultTable(r.result(), body));
            if (r.result().rowCount() > PDF_MAX_ROWS) {
                doc.add(new Paragraph("Only the first " + PDF_MAX_ROWS + " of " + r.result().rowCount()
                        + " rows are shown in the PDF. Use CSV/Excel for the full data.", body));
            }
            doc.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("Could not create PDF report: " + e.getMessage(), e);
        }
    }

    private static PdfPTable resultTable(QueryResult res, Font base) {
        int n = Math.max(1, res.columns().size());
        PdfPTable t = new PdfPTable(n);
        t.setWidthPercentage(100);
        t.setHeaderRows(1);
        float size = n > 8 ? 7f : 9f;
        Font hf = FontFactory.getFont(FontFactory.HELVETICA_BOLD, size, Color.WHITE);
        Font cf = FontFactory.getFont(FontFactory.HELVETICA, size);
        for (String c : res.columns()) {
            PdfPCell cell = new PdfPCell(new Phrase(c, hf));
            cell.setBackgroundColor(new Color(31, 78, 121));
            cell.setPadding(4);
            t.addCell(cell);
        }
        int shown = 0;
        for (List<Object> row : res.rows()) {
            if (shown++ >= PDF_MAX_ROWS) break;
            for (Object v : row) {
                PdfPCell cell = new PdfPCell(new Phrase(v == null ? "" : v.toString(), cf));
                cell.setPadding(3);
                if (v instanceof Number) cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                t.addCell(cell);
            }
        }
        return t;
    }

    /** Draws the bar chart from the real result data. */
    static byte[] chartPng(ChartSpec chart) throws IOException {
        int w = 1000, h = 400, left = 70, bottom = 110, top = 20, right = 20;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);

        List<Double> values = chart.values();
        double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(1);
        if (max <= 0) max = 1;
        int plotW = w - left - right, plotH = h - top - bottom;

        g.setColor(new Color(220, 220, 220));
        g.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 11));
        for (int i = 0; i <= 4; i++) {
            int y = top + plotH - (int) (plotH * i / 4.0);
            g.drawLine(left, y, w - right, y);
            g.setColor(Color.DARK_GRAY);
            g.drawString(String.format("%.0f", max * i / 4.0), 8, y + 4);
            g.setColor(new Color(220, 220, 220));
        }
        g.setColor(Color.DARK_GRAY);
        g.setStroke(new BasicStroke(1.5f));
        g.drawLine(left, top, left, top + plotH);
        g.drawLine(left, top + plotH, w - right, top + plotH);

        int n = values.size();
        double slot = (double) plotW / n;
        int barW = (int) Math.max(4, slot * 0.6);
        for (int i = 0; i < n; i++) {
            int barH = (int) (plotH * (values.get(i) / max));
            int x = left + (int) (slot * i + (slot - barW) / 2);
            int y = top + plotH - barH;
            g.setColor(new Color(46, 117, 182));
            g.fillRect(x, y, barW, barH);
            g.setColor(Color.DARK_GRAY);
            String label = chart.labels().get(i);
            if (label.length() > 16) label = label.substring(0, 15) + "…";
            var old = g.getTransform();
            g.rotate(-Math.PI / 4, x + barW / 2.0, top + plotH + 12);
            g.drawString(label, x + barW / 2, top + plotH + 12);
            g.setTransform(old);
            if (n <= 15) {
                g.drawString(String.format("%.1f", values.get(i)), x, Math.max(12, y - 4));
            }
        }
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
