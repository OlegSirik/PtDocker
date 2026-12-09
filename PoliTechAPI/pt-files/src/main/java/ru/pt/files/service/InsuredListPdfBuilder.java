package ru.pt.files.service;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Отдельный PDF «Список застрахованных»: номер, ФИО и дата рождения по insuredObjects.
 */
@Component
public class InsuredListPdfBuilder {

    public static final String FILE_CODE = "insuredlist1";

    private static final String TITLE = "Список застрахованных";
    private static final String FONT_CLASSPATH = "fonts/calibri.ttf";
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static final float MARGIN = 40f;
    private static final float PAGE_NUMBER_BAND = 16f;
    private static final float TITLE_SIZE = 16f;
    private static final float HEADER_SIZE = 11f;
    private static final float BODY_SIZE = 10f;
    private static final float ROW_HEIGHT = 18f;
    private static final float HEADER_HEIGHT = 20f;
    private static final float COL_NO = 36f;
    private static final float COL_DATE = 100f;
    private static final float CELL_PAD = 4f;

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
        float pageWidth = PDRectangle.A4.getWidth();
        float pageHeight = PDRectangle.A4.getHeight();
        float contentBottom = MARGIN + PAGE_NUMBER_BAND;
        float tableWidth = pageWidth - 2 * MARGIN;
        float colFio = tableWidth - COL_NO - COL_DATE;

        int index = 0;
        int pageNo = 1;
        boolean firstPage = true;
        while (true) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            int drawn = 0;
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                float y = pageHeight - MARGIN;
                if (firstPage) {
                    drawText(cs, font, TITLE_SIZE, MARGIN, y - TITLE_SIZE, TITLE);
                    y -= TITLE_SIZE + 16f;
                    firstPage = false;
                }
                drawHeader(cs, font, y, tableWidth, colFio);
                y -= HEADER_HEIGHT;
                while (index < rows.size() && y - ROW_HEIGHT >= contentBottom) {
                    drawRow(cs, font, y, tableWidth, colFio, rows.get(index));
                    y -= ROW_HEIGHT;
                    index++;
                    drawn++;
                }
                String pageLabel = String.valueOf(pageNo);
                float labelWidth = textWidth(font, 9f, pageLabel);
                drawText(cs, font, 9f, pageWidth - MARGIN - labelWidth, MARGIN, pageLabel);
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

    private void drawHeader(PDPageContentStream cs, PDFont font, float top, float tableWidth, float colFio)
            throws IOException {
        float baseline = top - HEADER_HEIGHT + 6f;
        strokeRow(cs, top, MARGIN, tableWidth, HEADER_HEIGHT, colFio);
        drawText(cs, font, HEADER_SIZE, MARGIN + CELL_PAD, baseline, "№");
        drawText(cs, font, HEADER_SIZE, MARGIN + COL_NO + CELL_PAD, baseline, "ФИО");
        drawText(cs, font, HEADER_SIZE, MARGIN + COL_NO + colFio + CELL_PAD, baseline, "Дата рождения");
    }

    private void drawRow(PDPageContentStream cs, PDFont font, float top, float tableWidth, float colFio, String[] row)
            throws IOException {
        float baseline = top - ROW_HEIGHT + 5f;
        strokeRow(cs, top, MARGIN, tableWidth, ROW_HEIGHT, colFio);
        drawText(cs, font, BODY_SIZE, MARGIN + CELL_PAD, baseline, fit(font, BODY_SIZE, row[0], COL_NO - 2 * CELL_PAD));
        drawText(cs, font, BODY_SIZE, MARGIN + COL_NO + CELL_PAD, baseline, fit(font, BODY_SIZE, row[1], colFio - 2 * CELL_PAD));
        drawText(cs, font, BODY_SIZE, MARGIN + COL_NO + colFio + CELL_PAD, baseline,
                fit(font, BODY_SIZE, row[2], COL_DATE - 2 * CELL_PAD));
    }

    private void strokeRow(PDPageContentStream cs, float top, float left, float tableWidth, float height, float colFio)
            throws IOException {
        float bottom = top - height;
        float right = left + tableWidth;
        cs.setLineWidth(0.4f);
        cs.moveTo(left, top);
        cs.lineTo(right, top);
        cs.moveTo(left, bottom);
        cs.lineTo(right, bottom);
        cs.moveTo(left, top);
        cs.lineTo(left, bottom);
        cs.moveTo(left + COL_NO, top);
        cs.lineTo(left + COL_NO, bottom);
        cs.moveTo(left + COL_NO + colFio, top);
        cs.lineTo(left + COL_NO + colFio, bottom);
        cs.moveTo(right, top);
        cs.lineTo(right, bottom);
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
        if (textWidth(font, size, value) <= maxWidth) {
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
        } catch (PathNotFoundException ex) {
            return rows;
        } catch (RuntimeException ex) {
            return rows;
        }
        if (objects == null) {
            return rows;
        }
        int number = 1;
        for (Object object : objects) {
            String fio = "";
            String birthDate = "";
            if (object instanceof Map<?, ?> insured) {
                Object person = insured.get("person");
                if (person instanceof Map<?, ?> personMap) {
                    fio = joinName(
                            text(personMap.get("firstName")),
                            text(personMap.get("lastName")),
                            text(personMap.get("middleName")));
                    birthDate = formatBirthDate(personMap.get("birthDate"));
                }
            }
            rows.add(new String[] { String.valueOf(number), fio, birthDate });
            number++;
        }
        return rows;
    }

    private static String joinName(String firstName, String lastName, String middleName) {
        StringBuilder name = new StringBuilder();
        appendPart(name, firstName);
        appendPart(name, lastName);
        appendPart(name, middleName);
        return name.toString();
    }

    private static void appendPart(StringBuilder name, String part) {
        if (part == null || part.isBlank()) {
            return;
        }
        if (!name.isEmpty()) {
            name.append(' ');
        }
        name.append(part.trim());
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
