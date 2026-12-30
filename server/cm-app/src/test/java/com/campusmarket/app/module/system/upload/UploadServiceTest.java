package com.campusmarket.app.module.system.upload;

import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.support.image.ImageProcessor;
import com.campusmarket.app.support.ratelimit.RateLimiter;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UploadServiceTest {

    @TempDir
    Path tempDir;

    private static byte[] samplePng(int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.ORANGE);
        g.fillRect(0, 0, w, h);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private UploadService newService(boolean allowRate) {
        ConfigService configService = new ConfigService(null) {
            @Override
            public int getInt(String key, int defaultVal) {
                return defaultVal;
            }
        };
        RateLimiter rateLimiter = new RateLimiter(null) {
            @Override
            public boolean tryAcquire(Long uid, String scene, int limit) {
                return allowRate;
            }
        };
        return new UploadService(new ImageProcessor(), rateLimiter, configService, tempDir.toString(), "/mk/upload");
    }

    @Test
    void uploadValidPngWritesMainAndThumbAndReturnsRelativeUrls() throws Exception {
        UploadService service = newService(true);
        UploadService.UploadVO vo = service.upload(1001L, samplePng(1200, 900));

        assertTrue(vo.url().startsWith("/mk/upload/"));
        assertTrue(vo.url().endsWith(".jpg"));
        assertTrue(vo.thumbUrl().endsWith("_s.jpg"));
        assertEquals(1080, vo.width());
        assertEquals(810, vo.height());
        assertTrue(vo.size() > 0);

        String relMain = vo.url().substring("/mk/upload/".length());
        String relThumb = vo.thumbUrl().substring("/mk/upload/".length());
        assertTrue(Files.exists(tempDir.resolve(relMain)));
        assertTrue(Files.exists(tempDir.resolve(relThumb)));
    }

    @Test
    void uploadRejectsUnsupportedFormatAndRateLimit() throws Exception {
        UploadService service = newService(true);
        BizException badType = assertThrows(BizException.class,
                () -> service.upload(1001L, "not-an-image".getBytes()));
        assertEquals(ErrorCode.FILE_TYPE_UNSUPPORTED, badType.getErrorCode());

        UploadService limited = newService(false);
        byte[] png = samplePng(200, 200);
        BizException rateErr = assertThrows(BizException.class, () -> limited.upload(1001L, png));
        assertEquals(ErrorCode.RATE_LIMITED, rateErr.getErrorCode());
    }
}
