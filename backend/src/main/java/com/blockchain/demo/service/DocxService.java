package com.blockchain.demo.service;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Service;

/** 解析确权文档：按“作品信息段落 + 图片段落”顺序提取作品与图片 */
@Service
public class DocxService {

    private static final DateTimeFormatter OUTPUT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final List<DateTimeFormatter> INPUT_DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("yyyy.MM.dd"),
            DateTimeFormatter.ofPattern("yyyy年M月d日"));

    private final HashService hashService;

    public DocxService(HashService hashService) {
        this.hashService = hashService;
    }

    public List<ParsedWork> parse(InputStream inputStream, String fileName) throws IOException {
        if (fileName == null || !fileName.toLowerCase().endsWith(".docx")) {
            throw new IllegalArgumentException("仅支持 .docx 格式文档");
        }
        List<ParsedWork> works = new ArrayList<>();
        List<String> pendingLines = new ArrayList<>();

        try (XWPFDocument document = new XWPFDocument(inputStream)) {
            for (IBodyElement element : document.getBodyElements()) {
                if (!(element instanceof XWPFParagraph paragraph)) {
                    continue;
                }
                String text = paragraph.getText() == null ? "" : paragraph.getText().trim();
                List<byte[]> images = extractImages(paragraph);

                if (images.isEmpty()) {
                    if (!text.isEmpty()) {
                        pendingLines.add(text);
                    }
                    continue;
                }

                if (!text.isEmpty()) {
                    pendingLines.add(text);
                }
                for (byte[] image : images) {
                    works.add(buildWork(pendingLines, image, works.size() + 1));
                }
                pendingLines.clear();
            }
        }

        if (works.isEmpty()) {
            throw new IllegalArgumentException("文档中未找到任何图片，请检查文档内容");
        }
        return works;
    }

    private List<byte[]> extractImages(XWPFParagraph paragraph) {
        List<byte[]> images = new ArrayList<>();
        for (XWPFRun run : paragraph.getRuns()) {
            for (XWPFPicture picture : run.getEmbeddedPictures()) {
                byte[] data = picture.getPictureData().getData();
                if (data != null && data.length > 0) {
                    images.add(data);
                }
            }
        }
        return images;
    }

    private ParsedWork buildWork(List<String> lines, byte[] image, int index) {
        String code = "作品" + index;
        String creator = "";
        String title = "";
        String dimension = "";
        String material = "";
        String createdDate = "";

        for (String line : lines) {
            if (line.startsWith("作品") && !line.contains("名称") && line.length() <= 12) {
                code = line;
            } else if (line.contains("创作者")) {
                creator = valueAfterColon(line);
            } else if (line.contains("作品名称")) {
                title = valueAfterColon(line).replace("《", "").replace("》", "");
            } else if (line.contains("尺寸")) {
                dimension = valueAfterColon(line);
            } else if (line.contains("材质")) {
                material = valueAfterColon(line);
            } else if (line.contains("创作时间")) {
                createdDate = normalizeDate(valueAfterColon(line));
            }
        }

        String canonical = String.join("|", code, creator, title, dimension, material, createdDate);
        String fileHash = hashService.sha256Hex(image);
        String assetId = hashService.assetId(canonical);
        String metaHash = hashService.metaHash(canonical);

        return new ParsedWork(code, creator, title, dimension, material, createdDate,
                image, fileHash, assetId, metaHash);
    }

    private String valueAfterColon(String line) {
        String normalized = line.replace('：', ':');
        int idx = normalized.indexOf(':');
        return (idx >= 0 ? normalized.substring(idx + 1) : normalized).trim();
    }

    private String normalizeDate(String raw) {
        String value = raw.trim();
        for (DateTimeFormatter formatter : INPUT_DATE_FORMATS) {
            try {
                return LocalDate.parse(value, formatter).format(OUTPUT_DATE);
            } catch (DateTimeParseException ignored) {
                // 尝试下一种格式
            }
        }
        return value;
    }

    public record ParsedWork(
            String code,
            String creator,
            String title,
            String dimension,
            String material,
            String createdDate,
            byte[] imageBytes,
            String fileHash,
            String assetId,
            String metaHash) {
    }
}
