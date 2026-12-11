import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.apache.poi.ss.usermodel.*;

/** Reads two-column student rosters from UTF-8 CSV and Excel .xlsx files. */
public final class SpreadsheetImporter {
    private SpreadsheetImporter() {}

    public static List<String[]> readCsv(Path file) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("\uFEFF")) line = line.substring(1);
                List<String> cells = parseCsvLine(line);
                rows.add(cells.toArray(new String[0]));
            }
        }
        return rows;
    }

    // Handles quoted commas and escaped double-quotes; each physical line is one roster row.
    private static List<String> parseCsvLine(String line) throws IOException {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { cell.append('"'); i++; }
                else quoted = !quoted;
            } else if (c == ',' && !quoted) {
                cells.add(cell.toString()); cell.setLength(0);
            } else cell.append(c);
        }
        if (quoted) throw new IOException("CSV row contains an unclosed quote.");
        cells.add(cell.toString());
        return cells;
    }

    public static List<String[]> readXlsx(Path file) throws IOException {
        List<String[]> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        try (InputStream in = Files.newInputStream(file); Workbook workbook = WorkbookFactory.create(in)) {
            if (workbook.getNumberOfSheets() == 0) throw new IOException("Workbook has no worksheets.");
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                String id = cell(row.getCell(0), formatter);
                String name = cell(row.getCell(1), formatter);
                rows.add(new String[]{id, name});
            }
        } catch (org.apache.poi.EncryptedDocumentException e) {
            throw new IOException("The Excel workbook is password-protected.", e);
        }
        return rows;
    }

    private static String cell(Cell cell, DataFormatter formatter) {
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }
}
