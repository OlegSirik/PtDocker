package ru.pt.files.service;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Альбомный PDF «Список застрахованных»: ФИО, документ и адрес с isPrimary, контакты и пакет.
 */
@Component
public class InsuredListPdfBuilder2 {

    public static final String FILE_CODE = "insuredlist2";

    private static final String TITLE = "Список застрахованных";
    private static final String FONT_CLASSPATH = "fonts/calibri.ttf";
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static final String[] HEADERS = {
            "№",
            "ФИО",
            "Дата рождения",
            "Тип документа",
            "Серия и номер",
            "Адрес",
            "Телефон",
            "Email",
            "Пакет",
            "Страховая сумма",
            "Премия"
    };

    private static final float[] COLUMN_WIDTHS = {
            22f, 118f, 62f, 58f, 78f, 149f, 68f, 92f, 40f, 62f, 52f
    };

    private static final float MARGIN = 20f;
    private static final float PAGE_NUMBER_BAND = 14f;
    private static final float TITLE_SIZE = 14f;
    private static final float HEADER_SIZE = 7f;
    private static final float BODY_SIZE = 7f;
    private static final float ROW_HEIGHT = 16f;
    private static final float HEADER_HEIGHT = 22f;
    private static final float CELL_PAD = 2f;

    public byte[] build(String policyJson) {
        List<String[]> rows = readRows(policyJson);
        try (PDDocument doc = new PDDocument()) {
            PDFont font = loadFont(doc);
            if (font == null) {
                throw new IllegalStateException("Cyrillic font is not available for insured list");
            }
            writePages(doc, font, rows);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot build insured list PDF", ex);
        }
    }

    private void writePages(PDDocument doc, PDFont font, List<String[]> rows) throws IOException {
        PDRectangle landscape = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
        float pageWidth = landscape.getWidth();
        float pageHeight = landscape.getHeight();
        float contentBottom = MARGIN + PAGE_NUMBER_BAND;

        int index = 0;
        int pageNo = 1;
        boolean firstPage = true;
        while (true) {
            PDPage page = new PDPage(landscape);
            doc.addPage(page);
            int drawn = 0;
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                float y = pageHeight - MARGIN;
                if (firstPage) {
                    drawText(cs, font, TITLE_SIZE, MARGIN, y - TITLE_SIZE, TITLE);
                    y -= TITLE_SIZE + 12f;
                    firstPage = false;
                }
                drawHeader(cs, font, y);
                y -= HEADER_HEIGHT;
                while (index < rows.size() && y - ROW_HEIGHT >= contentBottom) {
                    drawRow(cs, font, y, rows.get(index));
                    y -= ROW_HEIGHT;
                    index++;
                    drawn++;
                }
                String pageLabel = String.valueOf(pageNo);
                float labelWidth = textWidth(font, 8f, pageLabel);
                drawText(cs, font, 8f, pageWidth - MARGIN - labelWidth, MARGIN, pageLabel);
            }
            if (index >= rows.size()) {
                return;
            }
            if (drawn == 0) {
                throw new IllegalStateException("Insured list row does not fit on a page");
            }
            pageNo++;
        }
    }

    private void drawHeader(PDPageContentStream cs, PDFont font, float top) throws IOException {
        float baseline = top - HEADER_HEIGHT + 6f;
        strokeRow(cs, top, HEADER_HEIGHT);
        float x = MARGIN;
        for (int i = 0; i < HEADERS.length; i++) {
            drawText(cs, font, HEADER_SIZE, x + CELL_PAD, baseline, fit(font, HEADER_SIZE, HEADERS[i], COLUMN_WIDTHS[i] - 2 * CELL_PAD));
            x += COLUMN_WIDTHS[i];
        }
    }

    private void drawRow(PDPageContentStream cs, PDFont font, float top, String[] row) throws IOException {
        float baseline = top - ROW_HEIGHT + 5f;
        strokeRow(cs, top, ROW_HEIGHT);
        float x = MARGIN;
        for (int i = 0; i < COLUMN_WIDTHS.length; i++) {
            String value = i < row.length ? row[i] : "";
            drawText(cs, font, BODY_SIZE, x + CELL_PAD, baseline, fit(font, BODY_SIZE, value, COLUMN_WIDTHS[i] - 2 * CELL_PAD));
            x += COLUMN_WIDTHS[i];
        }
    }

    private void strokeRow(PDPageContentStream cs, float top, float height) throws IOException {
        float bottom = top - height;
        float left = MARGIN;
        float right = MARGIN;
        for (float width : COLUMN_WIDTHS) {
            right += width;
        }
        cs.setLineWidth(0.4f);
        cs.moveTo(left, top);
        cs.lineTo(right, top);
        cs.moveTo(left, bottom);
        cs.lineTo(right, bottom);
        float x = left;
        for (int i = 0; i <= COLUMN_WIDTHS.length; i++) {
            cs.moveTo(x, top);
            cs.lineTo(x, bottom);
            if (i < COLUMN_WIDTHS.length) {
                x += COLUMN_WIDTHS[i];
            }
        }
        cs.stroke();
    }

    private void drawText(PDPageContentStream cs, PDFont font, float size, float x, float y, String text) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(text == null ? "" : text);
        cs.endText();
    }

    private String fit(PDFont font, float size, String text, float maxWidth) throws IOException {
        String value = text == null ? "" : text;
        if (maxWidth <= 0 || textWidth(font, size, value) <= maxWidth) {
            return value;
        }
        String ellipsis = "...";
        int end = value.length();
        while (end > 0 && textWidth(font, size, value.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return end == 0 ? "" : value.substring(0, end) + ellipsis;
    }

    private float textWidth(PDFont font, float size, String text) throws IOException {
        if (text == null || text.isEmpty()) {
            return 0f;
        }
        return font.getStringWidth(text) / 1000f * size;
    }

    private List<String[]> readRows(String policyJson) {
        List<String[]> rows = new ArrayList<>();
        if (policyJson == null || policyJson.isBlank()) {
            return rows;
        }
        DocumentContext document;
        try {
            document = JsonPath.parse(policyJson);
        } catch (Exception ex) {
            return rows;
        }
        List<?> objects;
        try {
            objects = document.read("$.insuredObjects", List.class);
        } catch (RuntimeException ex) {
            return rows;
        }
        if (objects == null) {
            return rows;
        }
        int number = 1;
        for (Object object : objects) {
            String[] row = new String[HEADERS.length];
            row[0] = String.valueOf(number);
            if (object instanceof Map<?, ?> insured) {
                fillPerson(row, insured.get("person"));
                fillDocument(row, insured.get("identifiers"));
                row[5] = addressLine(insured.get("addresses"));
                fillContacts(row, insured.get("contacts"));
                row[8] = text(insured.get("packageCode"));
                row[9] = amount(insured.get("sumInsured"));
                row[10] = amount(insured.get("premium"));
            }
            rows.add(row);
            number++;
        }
        return rows;
    }

    private static void fillPerson(String[] row, Object person) {
        if (!(person instanceof Map<?, ?> personMap)) {
            return;
        }
        row[1] = joinParts(
                text(personMap.get("firstName")),
                text(personMap.get("lastName")),
                text(personMap.get("middleName")));
        row[2] = formatBirthDate(personMap.get("birthDate"));
    }

    private static void fillDocument(String[] row, Object identifiers) {
        Map<?, ?> document = primary(identifiers);
        if (document == null) {
            return;
        }
        row[3] = text(document.get("typeCode"));
        row[4] = joinParts(text(document.get("serial")), text(document.get("number")));
    }

    private static String addressLine(Object addresses) {
        Map<?, ?> address = primary(addresses);
        if (address == null) {
            return "";
        }
        String line = text(address.get("addressStr"));
        if (!line.isBlank()) {
            return line;
        }
        return joinParts(
                text(address.get("zipCode")),
                text(address.get("region")),
                text(address.get("city")),
                text(address.get("street")),
                text(address.get("house")),
                text(address.get("building")),
                text(address.get("flat")));
    }

    private static void fillContacts(String[] row, Object contacts) {
        if (!(contacts instanceof Map<?, ?> contactMap)) {
            return;
        }
        row[6] = contactValue(contactMap.get("phone"));
        row[7] = contactValue(contactMap.get("email"));
    }

    private static String contactValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            String phoneNumber = text(map.get("phoneNumber"));
            if (!phoneNumber.isBlank()) {
                return phoneNumber;
            }
            return text(map.get("value"));
        }
        return text(value);
    }

    private static Map<?, ?> primary(Object items) {
        if (!(items instanceof List<?> list)) {
            return null;
        }
        for (Object item : list) {
            if (item instanceof Map<?, ?> map && isPrimary(map.get("isPrimary"))) {
                return map;
            }
        }
        return null;
    }

    private static boolean isPrimary(Object flag) {
        if (flag instanceof Boolean value) {
            return value;
        }
        return flag != null && "true".equalsIgnoreCase(String.valueOf(flag).trim());
    }

    private static String amount(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString()).stripTrailingZeros().toPlainString();
        }
        return text(value);
    }

    private static String joinParts(String... parts) {
        StringBuilder line = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.isBlank()) {
                continue;
            }
            if (!line.isEmpty()) {
                line.append(' ');
            }
            line.append(part.trim());
        }
        return line.toString();
    }

    private static String formatBirthDate(Object value) {
        String raw = text(value);
        if (raw.length() >= 10 && raw.charAt(4) == '-' && raw.charAt(7) == '-') {
            try {
                return LocalDate.parse(raw.substring(0, 10), ISO_DATE).format(DISPLAY_DATE);
            } catch (DateTimeParseException ignored) {
                return raw;
            }
        }
        return raw;
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private PDFont loadFont(PDDocument doc) {
        try (InputStream fontStream = getClass().getClassLoader().getResourceAsStream(FONT_CLASSPATH)) {
            if (fontStream != null) {
                return PDType0Font.load(doc, fontStream, false);
            }
        } catch (IOException ignored) {
            // пробуем файловые шрифты
        }
        try (InputStream fontStream = getClass().getResourceAsStream("/" + FONT_CLASSPATH)) {
            if (fontStream != null) {
                return PDType0Font.load(doc, fontStream, false);
            }
        } catch (IOException ignored) {
            // пробуем файловые шрифты
        }
        String[] paths = {
                "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
                "/usr/share/fonts/liberation-sans/LiberationSans-Regular.ttf",
                "/usr/share/fonts/liberation/LiberationSans-Regular.ttf",
                "C:\\Windows\\Fonts\\calibri.ttf",
                "C:\\Windows\\Fonts\\arial.ttf"
        };
        for (String path : paths) {
            File file = new File(path);
            if (!file.isFile() || !file.canRead()) {
                continue;
            }
            try (FileInputStream input = new FileInputStream(file)) {
                return PDType0Font.load(doc, input, false);
            } catch (IOException ignored) {
                // следующий путь
            }
        }
        return null;
    }
}
