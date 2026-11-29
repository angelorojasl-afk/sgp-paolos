package com.paolos.sgp.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Utilidad de exportación nativa sin dependencias pesadas (DAS 6.1 y CUS-09):
 * genera archivos Excel (.xlsx OpenXML) y PDF (1.4 tabular).
 */
public final class ExportUtil {
    private ExportUtil() {}

    /** Genera un archivo .xlsx válido compatible con Microsoft Excel y LibreOffice Calc. */
    public static byte[] aExcelXlsx(String hoja, List<String> cabeceras, List<List<String>> filas) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {

            writeEntry(zos, "[Content_Types].xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                      <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                    </Types>""");

            writeEntry(zos, "_rels/.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>""");

            writeEntry(zos, "xl/_rels/workbook.xml.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                    </Relationships>""");

            String nombreHoja = escXml(hoja == null || hoja.isBlank() ? "Reporte" : hoja.substring(0, Math.min(31, hoja.length())));
            writeEntry(zos, "xl/workbook.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="%s" sheetId="1" r:id="rId1"/></sheets>
                    </workbook>""".formatted(nombreHoja));

            writeEntry(zos, "xl/styles.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <fonts count="2">
                        <font><sz val="11"/><name val="Calibri"/></font>
                        <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
                      </fonts>
                      <fills count="3">
                        <fill><patternFill patternType="none"/></fill>
                        <fill><patternFill patternType="gray125"/></fill>
                        <fill><patternFill patternType="solid"><fgColor rgb="FFB71C1C"/></patternFill></fill>
                      </fills>
                      <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
                      <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                      <cellXfs count="2">
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                        <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
                      </cellXfs>
                    </styleSheet>""");

            StringBuilder sheet = new StringBuilder();
            sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n");
            sheet.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
            int rowNum = 1;
            sheet.append(filaXml(rowNum++, cabeceras, true));
            for (List<String> f : filas) {
                sheet.append(filaXml(rowNum++, f, false));
            }
            sheet.append("</sheetData></worksheet>");
            writeEntry(zos, "xl/worksheets/sheet1.xml", sheet.toString());
            zos.finish();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el Excel", e);
        }
    }

    private static String filaXml(int rowNum, List<String> cols, boolean header) {
        StringBuilder sb = new StringBuilder("<row r=\"").append(rowNum).append("\">");
        for (int c = 0; c < cols.size(); c++) {
            String ref = colRef(c) + rowNum;
            String val = cols.get(c) == null ? "" : cols.get(c);
            if (!header && esNumero(val)) {
                sb.append("<c r=\"").append(ref).append("\" s=\"0\"><v>").append(val).append("</v></c>");
            } else {
                sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\" s=\"").append(header ? "1" : "0")
                  .append("\"><is><t>").append(escXml(val)).append("</t></is></c>");
            }
        }
        return sb.append("</row>").toString();
    }

    private static boolean esNumero(String v) {
        return v.matches("-?\\d+(\\.\\d+)?");
    }

    private static String colRef(int idx) {
        StringBuilder s = new StringBuilder();
        int n = idx;
        while (n >= 0) {
            s.insert(0, (char) ('A' + (n % 26)));
            n = (n / 26) - 1;
        }
        return s.toString();
    }

    private static void writeEntry(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String escXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    /** Genera un reporte PDF 1.4 multipágina en formato A4 horizontal para tablas amplias. */
    public static byte[] aPdf(String titulo, String subtitulo, List<String> cabeceras, List<List<String>> filas) {
        List<String> lineas = new ArrayList<>();
        StringBuilder head = new StringBuilder();
        for (int i = 0; i < cabeceras.size(); i++) {
            if (i > 0) head.append(" | ");
            head.append(acortar(cabeceras.get(i), 18));
        }
        lineas.add(head.toString());
        lineas.add("-".repeat(Math.min(130, Math.max(40, head.length()))));
        for (List<String> f : filas) {
            StringBuilder row = new StringBuilder();
            for (int i = 0; i < f.size(); i++) {
                if (i > 0) row.append(" | ");
                row.append(acortar(f.get(i), 18));
            }
            lineas.add(row.toString());
        }

        int porPagina = 34;
        List<List<String>> paginas = new ArrayList<>();
        for (int i = 0; i < lineas.size(); i += porPagina) {
            paginas.add(lineas.subList(i, Math.min(lineas.size(), i + porPagina)));
        }
        if (paginas.isEmpty()) paginas.add(List.of("Sin datos"));

        List<String> objetos = new ArrayList<>();
        objetos.add("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n");
        StringBuilder kids = new StringBuilder();
        int fontObj = 3;
        int firstPageObj = 4;
        for (int p = 0; p < paginas.size(); p++) {
            kids.append(firstPageObj + p * 2).append(" 0 R ");
        }
        objetos.add("2 0 obj << /Type /Pages /Kids [" + kids + "] /Count " + paginas.size() + " >> endobj\n");
        objetos.add("3 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >> endobj\n");

        for (int p = 0; p < paginas.size(); p++) {
            int pageObj = firstPageObj + p * 2;
            int contObj = pageObj + 1;
            objetos.add(pageObj + " 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 842 595] "
                    + "/Resources << /Font << /F1 " + fontObj + " 0 R >> >> /Contents " + contObj + " 0 R >> endobj\n");
            StringBuilder stream = new StringBuilder();
            stream.append("BT /F1 12 Tf 32 555 Td (").append(escPdf("Pizzeria Paolo's SGP - " + titulo)).append(") Tj ET\n");
            stream.append("BT /F1 9 Tf 32 538 Td (").append(escPdf(subtitulo + "   (Pag. " + (p + 1) + "/" + paginas.size() + ")")).append(") Tj ET\n");
            int y = 515;
            for (String ln : paginas.get(p)) {
                stream.append("BT /F1 8 Tf 32 ").append(y).append(" Td (").append(escPdf(ln)).append(") Tj ET\n");
                y -= 13;
            }
            byte[] sb = stream.toString().getBytes(StandardCharsets.ISO_8859_1);
            objetos.add(contObj + " 0 obj << /Length " + sb.length + " >> stream\n"
                    + new String(sb, StandardCharsets.ISO_8859_1) + "endstream endobj\n");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            out.write("%PDF-1.4\n".getBytes(StandardCharsets.ISO_8859_1));
            List<Integer> offsets = new ArrayList<>();
            for (String obj : objetos) {
                offsets.add(out.size());
                out.write(obj.getBytes(StandardCharsets.ISO_8859_1));
            }
            int xrefPos = out.size();
            StringBuilder xref = new StringBuilder();
            xref.append("xref\n0 ").append(objetos.size() + 1).append("\n");
            xref.append("0000000000 65535 f \n");
            for (int off : offsets) {
                xref.append(String.format("%010d 00000 n \n", off));
            }
            xref.append("trailer << /Size ").append(objetos.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xrefPos).append("\n%%EOF");
            out.write(xref.toString().getBytes(StandardCharsets.ISO_8859_1));
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el PDF", e);
        }
    }

    private static String acortar(String s, int max) {
        String v = s == null ? "" : s.replace('\n', ' ').replace('\r', ' ');
        return v.length() > max ? v.substring(0, max - 1) + "." : v;
    }

    private static String escPdf(String s) {
        String limpio = s == null ? "" : s.replace("—", "-").replace("·", "-");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < limpio.length(); i++) {
            char c = limpio.charAt(i);
            if (c == '\\' || c == '(' || c == ')') sb.append('\\').append(c);
            else if (c <= 255) sb.append(c);
            else sb.append('?');
        }
        return sb.toString();
    }
}
