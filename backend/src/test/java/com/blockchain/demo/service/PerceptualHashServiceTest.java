package com.blockchain.demo.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

class PerceptualHashServiceTest {

    private final PerceptualHashService service = new PerceptualHashService();

    @Test
    void resizedImageShouldKeepSimilarVisualHash() throws Exception {
        byte[] original = encode(createGradient(128, 128, true));
        byte[] scaled = encode(resize(original, 64, 64));

        String originalHash = service.dhash(original);
        String scaledHash = service.dhash(scaled);

        assertThat(originalHash).isNotNull().hasSize(16);
        assertThat(service.distance(originalHash, scaledHash))
                .isLessThanOrEqualTo(PerceptualHashService.VISUAL_THRESHOLD);
        assertThat(service.similarity(originalHash, scaledHash)).isGreaterThanOrEqualTo(87);
    }

    @Test
    void differentPicturesShouldExceedVisualThreshold() throws Exception {
        byte[] verticalGradient = encode(createGradient(128, 128, true));
        byte[] horizontalGradient = encode(createGradient(128, 128, false));

        int distance = service.distance(service.dhash(verticalGradient), service.dhash(horizontalGradient));

        assertThat(distance).isGreaterThan(PerceptualHashService.VISUAL_THRESHOLD);
    }

    private BufferedImage createGradient(int width, int height, boolean vertical) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int value = vertical ? x * 255 / (width - 1) : y * 255 / (height - 1);
                int rgb = (value << 16) | (value << 8) | value;
                image.setRGB(x, y, rgb);
            }
        }
        return image;
    }

    private byte[] encode(BufferedImage image) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private BufferedImage resize(byte[] bytes, int width, int height) throws Exception {
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(bytes));
        BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(source, 0, 0, width, height, null);
        graphics.dispose();
        return target;
    }
}
