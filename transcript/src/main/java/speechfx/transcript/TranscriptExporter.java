package speechfx.transcript;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

// TXT / XLSX / SRT export, a stable layout, generic
// over ExportableSegment and non-interactive (overwrite is the caller's policy).
public final class TranscriptExporter {
    private TranscriptExporter(){}

    public static void exportXlsx(List<? extends ExportableSegment> segments, Path out, ExportOptions o) throws IOException {
        try (var wb = new XSSFWorkbook()){
            var sheet = wb.createSheet("Transcript");
            var header = sheet.createRow(0);
            var col = 0;
            if (o.includeStartTime)   header.createCell(col++).setCellValue("Start Time");
            if (o.includeEndTime)     header.createCell(col++).setCellValue("End Time");
            if (o.includeTranscript)  header.createCell(col++).setCellValue("Transcript");
            if (o.includeTranslation) header.createCell(col++).setCellValue("Translation");

            var style = wb.createCellStyle();
            var font = wb.createFont(); font.setBold(true); style.setFont(font);
            for (var i = 0; i < col; i++) header.getCell(i).setCellStyle(style);
            sheet.createFreezePane(0, 1);

            var r = 1;
            for (var seg : segments){
                var row = sheet.createRow(r++);
                var c = 0;
                if (o.includeStartTime){ if (seg.starttime() != null) row.createCell(c).setCellValue(Timestamps.normalize(seg.starttime())); c++; }
                if (o.includeEndTime){   if (seg.endtime()   != null) row.createCell(c).setCellValue(Timestamps.normalize(seg.endtime()));   c++; }
                if (o.includeTranscript)  row.createCell(c++).setCellValue(seg.text() != null ? seg.text() : "");
                if (o.includeTranslation) row.createCell(c++).setCellValue(txText(seg));
            }
            for (var i = 0; i < col; i++) sheet.autoSizeColumn(i);
            try (var fo = new FileOutputStream(out.toFile())){ wb.write(fo); }
        }
    }

    public static void exportTxt(List<? extends ExportableSegment> segments, Path out, ExportOptions o) throws IOException {
        var sb = new StringBuilder();
        for (var seg : segments){
            if (o.plainTextMode){
                if (o.includeTranscript && notBlank(seg.text()))    sb.append(seg.text().trim()).append("\n");
                if (o.includeTranslation && notBlank(txText(seg)))  sb.append(txText(seg).trim()).append("\n");
            } else {
                if (o.includeStartTime || o.includeEndTime){
                    sb.append("[");
                    if (o.includeStartTime && seg.starttime() != null) sb.append(Timestamps.normalize(seg.starttime()));
                    if (o.includeStartTime && o.includeEndTime)        sb.append("-");
                    if (o.includeEndTime && seg.endtime() != null)     sb.append(Timestamps.normalize(seg.endtime()));
                    sb.append("]\n");
                }
                if (o.includeTranscript && notBlank(seg.text()))   sb.append(seg.text().trim()).append("\n");
                if (o.includeTranslation && notBlank(txText(seg))) sb.append(txText(seg).trim()).append("\n");
                sb.append("\n");
            }
        }
        Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
    }

    public static void exportSrt(List<? extends ExportableSegment> segments, Path out, ExportOptions o) throws IOException {
        var sb = new StringBuilder();
        var n = 1;
        for (var seg : segments){
            var hasTx = o.includeTranscript && notBlank(seg.text());
            var hasTl = o.includeTranslation && notBlank(txText(seg));
            if (!hasTx && !hasTl) continue;
            sb.append(n++).append("\n");
            if (seg.starttime() != null && seg.endtime() != null)
                sb.append(Timestamps.normalizeSrt(seg.starttime())).append(" --> ").append(Timestamps.normalizeSrt(seg.endtime())).append("\n");
            else
                sb.append("00:00:00,000 --> 00:00:00,000\n");
            if (hasTx) sb.append(seg.text().trim()).append("\n");
            if (hasTl) sb.append(txText(seg).trim()).append("\n");
            sb.append("\n");
        }
        Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
    }

    static String txText(ExportableSegment seg){
        var t = seg.translation();
        return t != null && t.text() != null ? t.text() : "";
    }
    static boolean notBlank(String s){ return s != null && !s.trim().isEmpty(); }
}
