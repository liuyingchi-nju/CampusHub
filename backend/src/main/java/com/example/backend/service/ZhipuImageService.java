package com.example.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.example.backend.dto.demand.DemandRequest;
import com.example.backend.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 使用智谱 CogView 模型为需求生成配套图片。
 */
@Service
public class ZhipuImageService {

    private static final Logger log = LoggerFactory.getLogger(ZhipuImageService.class);
    private static final int MAX_GENERATED_IMAGE_BYTES = 20 * 1024 * 1024;
    private static final List<String> CAMPUS_REGIONS = List.of("东区", "西区", "南区", "北区");
    private static final List<String> CAMPUS_LOCATIONS = List.of(
            "学生活动中心",
            "中心广场",
            "图书馆",
            "教学楼",
            "实验楼",
            "食堂",
            "宿舍",
            "操场",
            "体育场",
            "篮球场",
            "羽毛球场",
            "老校门",
            "校门",
            "校园主干道",
            "林荫道");

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final String size;
    private final Duration timeout;
    private final FileUploadService fileUploadService;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 创建 AI 图片生成服务。
     *
     * @param baseUrl 智谱开放平台 API 根地址
     * @param apiKey 智谱 API Key
     * @param model 图片生成模型
     * @param size 生成图片尺寸
     * @param timeoutSeconds 单次请求超时时间
     * @param fileUploadService 本地图片转存服务
     */
    public ZhipuImageService(
            @Value("${app.ai.zhipu.base-url:https://open.bigmodel.cn/api/paas/v4}") String baseUrl,
            @Value("${app.ai.zhipu.api-key:}") String apiKey,
            @Value("${app.ai.zhipu.model:cogview-3-flash}") String model,
            @Value("${app.ai.zhipu.size:1344x768}") String size,
            @Value("${app.ai.zhipu.timeout-seconds:60}") long timeoutSeconds,
            FileUploadService fileUploadService) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.size = size;
        this.timeout = Duration.ofSeconds(Math.max(5, timeoutSeconds));
        this.fileUploadService = fileUploadService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
    }

    /**
     * 根据需求标题、分类和正文生成一张图片，并转存到本地。
     *
     * @param request 需求内容
     * @return 本地图片访问地址
     */
    public String generate(DemandRequest request) {
        if (!StringUtils.hasText(apiKey)) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI 图片生成服务尚未配置");
        }

        try {
            String requestBody = objectMapper.writeValueAsString(buildRequestBody(request));
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/images/generations"))
                    .timeout(timeout)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(
                    httpRequest,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw providerFailure(response.statusCode(), response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode data = root.path("data");
            if (!data.isArray() || data.isEmpty() || !StringUtils.hasText(data.get(0).path("url").asText())) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 图片生成服务未返回图片地址");
            }
            return downloadAndStore(data.get(0).path("url").asText());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 图片生成被中断，请稍后重试");
        } catch (IOException exception) {
            log.warn("调用智谱图片生成接口失败: {}", exception.getClass().getSimpleName());
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 图片生成服务暂时不可用，请稍后重试");
        }
    }

    /**
     * 构造符合 CogView 图像生成接口要求的请求体。
     */
    private Map<String, Object> buildRequestBody(DemandRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("prompt", buildPrompt(request));
        body.put("size", size);
        body.put("watermark_enabled", true);
        body.put("user_id", "campushub-demand");
        return body;
    }

    /**
     * 把需求先翻译成一个明确的视觉主体、动作和场景，再生成简短提示词。
     */
    String buildPrompt(DemandRequest request) {
        String signal = normalizeText(request.title() + " " + request.content() + " " + request.category());
        String subject = selectVisualSubject(signal, request.category());
        String location = sanitizeLocation(request.location());
        String scene = StringUtils.hasText(location) ? "场景补充：" + location + "。" : "";
        return """
                写实校园摄影，%s。%s明亮自然光，蓝白色调，浅景深，横向构图。
                画面中不出现任何文字或标识。
                """
                .formatted(subject, scene)
                .strip();
    }

    /**
     * 按关键词优先、分类兜底的顺序，为一个需求选择唯一的主要画面。
     */
    private String selectVisualSubject(String signal, String category) {
        if (containsAny(signal, "快递", "取件", "驿站", "包裹")) {
            return "一个封好的棕色纸箱被递到大学生手中，背景是整齐的校园快递货架，两三件小包裹放在货架旁";
        }
        if (containsAny(signal, "失物", "丢失", "捡到", "遗失", "钥匙", "钱包", "证件", "校园卡", "学生卡")) {
            return "一串钥匙和一本合上的笔记本放在校园长椅坐垫上，一只伸来的手正准备拿起钥匙";
        }
        if (containsAny(signal, "打印", "复印", "装订", "讲义")) {
            return "一叠刚打印好的纸张从桌面打印机输出，一位大学生站在旁边整理课程讲义";
        }
        if (containsAny(signal, "食堂", "带饭", "代买", "买饭", "外卖", "餐盒", "简餐")) {
            return "一份装在透明餐盒里的简餐和一瓶矿泉水放在食堂木桌上，一只手正准备提起打包袋";
        }
        if (containsAny(signal, "海报", "传单", "设计", "封面", "配色", "画稿")) {
            return "一张空白画纸铺在木质设计桌上，旁边摆着彩色铅笔、尺子和色卡，一只手正在绘制草图";
        }
        if (containsAny(signal, "摄影", "拍摄", "跟拍", "相机", "照片")) {
            return "一位大学生举着相机拍摄阳光下的校园林荫道，另一位同学站在镜头前微笑";
        }
        if (containsAny(signal, "视频", "剪辑", "字幕", "短视频")) {
            return "一台打开的笔记本电脑放在校园草地旁的木桌上，屏幕上显示一段校园画面的剪辑时间线，旁边放着耳机";
        }
        if (containsAny(signal, "篮球", "足球", "羽毛球", "乒乓球", "运动", "球鞋", "球场")) {
            return "一个橙色篮球放在室外篮球场边线旁，几位穿运动鞋的大学生站在午后阳光下的球场上";
        }
        if (containsAny(signal, "徒步", "登山", "露营", "骑行", "拼车", "出行", "春游")) {
            return "几位背着轻便背包的大学生走在林间步道上，前方一辆白色自行车停在树荫旁";
        }
        if (containsAny(signal, "电脑", "网络", "软件", "代码", "编程", "系统", "安装", "维修", "路由器", "设备", "实验仪器")) {
            return "一台打开的笔记本电脑放在书桌上，旁边摆着路由器、螺丝刀和几根网线，一位大学生正在检查电脑";
        }
        if (containsAny(signal, "搬运", "搬家", "行李", "整理", "仓库", "物资", "纸箱")) {
            return "几只装满书本的纸箱叠放在宿舍走廊旁，一位大学生弯腰搬起其中一个纸箱";
        }
        if (containsAny(signal, "辅导", "学习", "课程", "教材", "复习", "作业", "论文", "英语", "数学", "批改", "笔记", "自习")) {
            return "一本翻开的教材摊在图书馆木桌上，一只手握着铅笔在笔记本上做标记，旁边放着几本参考书";
        }
        if (containsAny(signal, "社团", "招新", "晚会", "讲座", "活动", "组队", "志愿", "布置")) {
            return "几张长桌和折叠椅整齐摆放在学生活动中心门口，两位大学生正在布置校园活动场地";
        }
        if (containsAny(signal, "借用", "二手", "物品", "文具", "台灯", "书本", "充电宝")) {
            return "两本合上的教材、一盏台灯和一个小纸箱整齐摆在桌面，一只手把纸箱递给另一只手";
        }
        if (containsAny(signal, "跑腿", "代办", "送达", "送到", "帮送", "帮取")) {
            return "一位大学生手里拿着一件打包好的小物品，沿着校园步道准备送往教学楼";
        }

        String normalizedCategory = category == null ? "" : category.trim();
        return switch (normalizedCategory) {
            case "学习互助" -> "一本翻开的教材摊在图书馆木桌上，一只手握着铅笔在笔记本上做标记，旁边放着几本参考书";
            case "活动组队" -> "几张长桌和折叠椅整齐摆放在学生活动中心门口，两位大学生正在布置校园活动场地";
            case "物品借用" -> "两本合上的教材、一盏台灯和一个小纸箱整齐摆在桌面，一只手把纸箱递给另一只手";
            case "设计创意" -> "一张空白画纸铺在木质设计桌上，旁边摆着彩色铅笔、尺子和色卡，一只手正在绘制草图";
            case "专业技术" -> "一台打开的笔记本电脑放在书桌上，旁边摆着路由器、螺丝刀和几根网线，一位大学生正在检查电脑";
            case "生活服务" -> "一位大学生手里拿着一件打包好的小物品，沿着校园步道准备送往教学楼";
            default -> "两位大学生在校园步道上交谈，其中一人手里拿着一本笔记本，背景是树木和教学楼";
        };
    }

    /**
     * 提取地点中的有效校园场景，去掉电话、门牌、平台名等会干扰生图的噪声。
     */
    private String sanitizeLocation(String location) {
        if (!StringUtils.hasText(location)) {
            return "";
        }
        String source = location.trim();
        if (containsAny(source, "线上", "远程", "群聊")) {
            return "";
        }
        String region = CAMPUS_REGIONS.stream().filter(source::contains).findFirst().orElse("");
        String knownLocation = CAMPUS_LOCATIONS.stream().filter(source::contains).findFirst().orElse("");
        if (StringUtils.hasText(knownLocation)) {
            return knownLocation.contains(region) ? knownLocation : region + knownLocation;
        }
        String cleaned = source
                .replaceAll("1[3-9]\\d{9}", "")
                .replaceAll("(?i)https?://\\S+|www\\.\\S+", "")
                .replaceAll("菜鸟|驿站|微信|电话|QQ|联系|同号|扫码|二维码|号楼|号|栋|室|层|楼|座", "")
                .replaceAll("[^\\p{IsHan}A-Za-z\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (!StringUtils.hasText(cleaned)) {
            return "";
        }
        return cleaned.length() <= 16 ? cleaned : cleaned.substring(0, 16) + "…";
    }

    /**
     * 合并斜杠、大小写差异并压缩空白，便于做稳定关键词匹配。
     */
    private String normalizeText(String value) {
        return value == null
                ? ""
                : value.toLowerCase()
                        .replaceAll("[/\\\\|，,。；;：:、()（）\\[\\]【】]", " ")
                        .replaceAll("\\s+", " ")
                        .trim();
    }

    /**
     * 判断文本中是否出现任意一个关键词。
     */
    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 下载临时图片地址并保存到平台上传目录。
     */
    private String downloadAndStore(String imageUrl) throws IOException, InterruptedException {
        URI uri = URI.create(imageUrl);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !StringUtils.hasText(uri.getHost())) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 图片生成服务返回了不安全的图片地址");
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(timeout)
                .GET()
                .build();
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            try (InputStream ignored = response.body()) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 生成图片下载失败，请稍后重试");
            }
        }
        byte[] imageBytes;
        try (InputStream input = response.body()) {
            imageBytes = input.readNBytes(MAX_GENERATED_IMAGE_BYTES + 1);
        }
        if (imageBytes.length > MAX_GENERATED_IMAGE_BYTES) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI 生成的图片文件过大");
        }
        String contentType = response.headers().firstValue("Content-Type").orElse("image/png");
        return fileUploadService.uploadGeneratedImage(imageBytes, contentType);
    }

    /**
     * 将上游错误转换为便于前端展示的业务异常。
     */
    private BusinessException providerFailure(int statusCode, String responseBody) {
        if (statusCode == 401 || statusCode == 403) {
            return new BusinessException(HttpStatus.BAD_GATEWAY, "AI 图片生成服务鉴权失败，请检查后端配置");
        }
        if (statusCode == 429) {
            return new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "AI 图片生成请求过于频繁，请稍后重试");
        }
        String message = "";
        try {
            JsonNode error = objectMapper.readTree(responseBody).path("error");
            message = abbreviate(error.path("message").asText(""), 120);
        } catch (IOException ignored) {
            // 上游未返回标准 JSON 时使用统一提示。
        }
        String detail = StringUtils.hasText(message) ? "：" + message : "";
        log.warn("智谱图片生成接口返回异常状态 {}: {}", statusCode, detail);
        return new BusinessException(HttpStatus.BAD_GATEWAY, "AI 图片生成失败" + detail);
    }

    /**
     * 清理并截断提示词字段。
     */
    private String abbreviate(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return "未填写";
        }
        String normalized = value.replaceAll("\\s+", " ").trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength) + "…";
    }
}
