package com.example.campustradebackend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
public class UploadController implements WebMvcConfigurer {

    // 固定上传目录：与后端启动目录无关，避免从 IDEA / 命令行不同位置启动时图片全部 404
    private static final String UPLOAD_DIR =
            System.getProperty("user.home") + File.separator + "mangyu-uploads" + File.separator;

    // 云端部署时前端与后端不同域，图片需返回可跨域访问的完整 URL；本地留空则走相对路径
    @Value("${app.public-base-url:}")
    private String publicBaseUrl;

    @PostMapping("/api/upload")
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file) {
        Map<String, Object> res = new HashMap<>();
        if (file.isEmpty()) {
            res.put("code", 400);
            res.put("message", "文件不能为空");
            return res;
        }
        try {
            File dir = new File(UPLOAD_DIR);
            if (!dir.exists()) dir.mkdirs();

            String original = file.getOriginalFilename();
            String ext = original != null && original.contains(".")
                    ? original.substring(original.lastIndexOf(".")) : ".png";
            String filename = UUID.randomUUID().toString().replace("-", "") + ext;

            // 关键：转成绝对路径再保存
            File dest = new File(dir, filename).getAbsoluteFile();
            file.transferTo(dest);

            res.put("code", 200);
            res.put("message", "上传成功");
            String url = publicBaseUrl != null && !publicBaseUrl.trim().isEmpty()
                    ? publicBaseUrl.replaceAll("/$", "") + "/api/uploads/" + filename
                    : "/api/uploads/" + filename;
            res.put("url", url);
        } catch (Exception e) {
            e.printStackTrace();
            res.put("code", 500);
            res.put("message", "上传失败：" + e.getMessage());
        }
        return res;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = new File(UPLOAD_DIR).getAbsolutePath().replace("\\", "/") + "/";
        registry.addResourceHandler("/api/uploads/**")
                .addResourceLocations("file:" + location);
    }
}
