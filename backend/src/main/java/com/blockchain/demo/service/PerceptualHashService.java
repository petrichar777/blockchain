package com.blockchain.demo.service;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Service;

/**
 * 感知哈希（dHash）：把图片缩放到 9×8 灰度图，比较相邻像素亮度得到 64 位指纹。
 * 对缩放、重新压缩不敏感，用于判断“是否同一幅画面”。
 */
@Service
public class PerceptualHashService {

    /** 视觉匹配阈值：64 位中允许不同的位数，越小越严格 */
    public static final int VISUAL_THRESHOLD = 8;

    /**
     * @return 16 位十六进制 dHash；图片无法解析时返回 null
     */
    public String dhash(byte[] imageBytes) {
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (source == null) {
                return null;
            }
            BufferedImage image = new BufferedImage(9, 8, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(source, 0, 0, 9, 8, null);
            graphics.dispose();

            long hash = 0L;
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    boolean bit = gray(image.getRGB(x, y)) < gray(image.getRGB(x + 1, y));
                    if (bit) {
                        hash |= 1L << (y * 8 + x);
                    }
                }
            }
            return String.format("%016x", hash);
        } catch (Exception e) {
            return null;
        }
    }

    /** 两个 dHash 之间的汉明距离（0-64） */
    public int distance(String hashA, String hashB) {
        if (hashA == null || hashB == null) {
            return 64;
        }
        long a = Long.parseUnsignedLong(hashA, 16);
        long b = Long.parseUnsignedLong(hashB, 16);
        return Long.bitCount(a ^ b);
    }

    public int similarity(String hashA, String hashB) {
        return Math.round((64 - distance(hashA, hashB)) * 100f / 64f);
    }

    private double gray(int rgb) {
        int r = (rgb >> 16) & 0xff;
        int g = (rgb >> 8) & 0xff;
        int b = rgb & 0xff;
        return 0.299 * r + 0.587 * g + 0.114 * b;
    }
}
