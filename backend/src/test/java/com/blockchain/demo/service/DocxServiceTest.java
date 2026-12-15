package com.blockchain.demo.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.Document;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.Test;

class DocxServiceTest {

    private final HashService hashService = new HashService();
    private final DocxService docxService = new DocxService(hashService);

    @Test
    void shouldParseWorkInfoAndImageInDocumentOrder() throws Exception {
        byte[] png = createPng();
        byte[] docx = createDocx(png);

        var works = docxService.parse(new ByteArrayInputStream(docx), "确权信息.docx");

        assertThat(works).hasSize(1);
        DocxService.ParsedWork work = works.get(0);
        assertThat(work.code()).isEqualTo("作品一");
        assertThat(work.creator()).isEqualTo("魏心田");
        assertThat(work.title()).isEqualTo("大家庭·祥容");
        assertThat(work.dimension()).isEqualTo("80cm×80cm");
        assertThat(work.material()).isEqualTo("布面油彩");
        assertThat(work.createdDate()).isEqualTo("2023-04-01");
        assertThat(work.fileHash()).isEqualTo(hashService.sha256Hex(png));
        assertThat(work.assetId()).startsWith("0x").hasSize(66);
    }

    @Test
    void shouldRejectDocxWithoutImages() throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("作品一");
            document.write(out);
            byte[] docx = out.toByteArray();

            org.assertj.core.api.Assertions
                    .assertThatThrownBy(() -> docxService.parse(new ByteArrayInputStream(docx), "empty.docx"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("未找到任何图片");
        }
    }

    private byte[] createDocx(byte[] imageBytes) throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            addParagraph(document, "作品一");
            addParagraph(document, "创作者:魏心田");
            addParagraph(document, "作品名称:《大家庭·祥容》");
            addParagraph(document, "尺寸：80cm×80cm");
            addParagraph(document, "材质：布面油彩");
            addParagraph(document, "创作时间：2023/04/01");

            XWPFParagraph imageParagraph = document.createParagraph();
            XWPFRun run = imageParagraph.createRun();
            run.addPicture(new ByteArrayInputStream(imageBytes), Document.PICTURE_TYPE_PNG,
                    "work.png", Units.toEMU(120), Units.toEMU(120));

            document.write(out);
            return out.toByteArray();
        }
    }

    private void addParagraph(XWPFDocument document, String text) {
        document.createParagraph().createRun().setText(text);
    }

    private byte[] createPng() throws Exception {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.ORANGE);
        graphics.fillRect(0, 0, 16, 16);
        graphics.dispose();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
