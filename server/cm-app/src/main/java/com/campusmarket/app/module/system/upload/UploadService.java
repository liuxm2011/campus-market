package com.campusmarket.app.module.system.upload;

import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.support.image.ImageProcessor;
import com.campusmarket.app.support.ratelimit.RateLimiter;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

@Service
public class UploadService {

    private static final Logger log = LoggerFactory.getLogger(UploadService.class);
    private static final int DAILY_UPLOAD_LIMIT = 100;
    private static final DateTimeFormatter YEAR = DateTimeFormatter.ofPattern("yyyy");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd");

    private final ImageProcessor imageProcessor;
    private final RateLimiter rateLimiter;
    private final ConfigService configService;
    private final String baseDir;
    private final String urlPrefix;

    public UploadService(ImageProcessor imageProcessor,
                         RateLimiter rateLimiter,
                         ConfigService configService,
                         @Value("${cm.upload.base-dir:/data/mk/upload}") String baseDir,
                         @Value("${cm.upload.url-prefix:/mk/upload/}") String urlPrefix) {
        this.imageProcessor = imageProcessor;
        this.rateLimiter = rateLimiter;
        this.configService = configService;
        this.baseDir = baseDir;
        this.urlPrefix = urlPrefix.endsWith("/") ? urlPrefix : urlPrefix + "/";
    }

    public UploadVO upload(Long uid, byte[] content) {
        if (content == null || content.length == 0) {
            throw BizException.paramInvalid("请选择要上传的图片");
        }
        int maxMb = configService.getInt("mk.product.image.max.mb", 5);
        long maxBytes = (long) maxMb * 1024L * 1024L;
        if (content.length > maxBytes) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, "图片不能超过 " + maxMb + "MB");
        }
        if (ImageProcessor.detect(content) == null) {
            throw new BizException(ErrorCode.FILE_TYPE_UNSUPPORTED);
        }
        if (!rateLimiter.tryAcquire(uid, RateLimiter.SCENE_UPLOAD, DAILY_UPLOAD_LIMIT)) {
            throw BizException.withPayload(ErrorCode.RATE_LIMITED, "今日上传已达 100 张上限，明天再来", null);
        }

        ImageProcessor.Processed processed = imageProcessor.process(content);

        LocalDate today = LocalDate.now();
        String year = today.format(YEAR);
        String month = today.format(MONTH);
        String day = today.format(DAY);
        String name = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String mainName = name + ".jpg";
        String thumbName = name + "_s.jpg";

        Path dir = Paths.get(baseDir, year, month, day);
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(mainName), processed.main());
            Files.write(dir.resolve(thumbName), processed.thumb());
        } catch (IOException e) {
            log.error("图片写入磁盘失败 dir={}", dir, e);
            throw new BizException(ErrorCode.UPLOAD_FAILED, "图片保存失败，请重试", e);
        }

        String relativeDir = year + "/" + month + "/" + day + "/";
        String url = urlPrefix + relativeDir + mainName;
        String thumbUrl = urlPrefix + relativeDir + thumbName;

        log.info("图片上传成功 uid={} url={} size={} {}x{}",
                uid, url, processed.main().length, processed.width(), processed.height());
        return new UploadVO(url, thumbUrl, processed.width(), processed.height(), processed.main().length);
    }

    public record UploadVO(String url, String thumbUrl, int width, int height, int size) {
        public static String extOf(String url) {
            int dot = url == null ? -1 : url.lastIndexOf('.');
            return dot < 0 ? "" : url.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
    }
}
