package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.backend.dto.demand.DemandRequest;

/**
 * 验证需求到画面主体的提炼规则，防止原始长文本和联系方式进入提示词。
 */
class ZhipuImageServicePromptTest {

    private ZhipuImageService service;

    @BeforeEach
    void setUp() {
        service = new ZhipuImageService(
                "https://open.bigmodel.cn/api/paas/v4",
                "test-key",
                "cogview-3-flash",
                "1344x768",
                60,
                new FileUploadService("target/test-uploads"));
    }

    @Test
    void buildsConcreteDeliverySceneAndRemovesContactNoise() {
        String prompt = service.buildPrompt(request(
                "菜鸟驿站代取小件快递",
                "生活服务",
                "东门菜鸟驿站",
                "快递很轻，请送到 7 号楼 302 室，微信同号 13812345678，明天下午前送到。"));

        assertTrue(prompt.contains("棕色纸箱"));
        assertTrue(prompt.contains("校园快递货架"));
        assertTrue(prompt.contains("场景补充：东门"));
        assertFalse(prompt.contains("13812345678"));
        assertFalse(prompt.contains("302"));
        assertFalse(prompt.contains("菜鸟"));
        assertFalse(prompt.contains("微信"));
        assertFalse(prompt.contains("%s"));
    }

    @Test
    void selectsDifferentVisualSubjectsForDifferentNeeds() {
        String study = service.buildPrompt(request(
                "英语作文批改与润色", "学习互助", "线上协作",
                "希望批改语法、句式和逻辑衔接，并提供修改建议。"));
        String sport = service.buildPrompt(request(
                "篮球半场四缺一", "活动组队", "灯光篮球场",
                "周六下午三点打半场，还差一位球友。"));
        String repair = service.buildPrompt(request(
                "宿舍网络故障排查", "专业技术", "北区宿舍",
                "Wi-Fi 频繁掉线，希望带笔记本电脑排查路由器和网口。"));

        assertTrue(study.contains("翻开的教材"));
        assertTrue(sport.contains("橙色篮球"));
        assertTrue(repair.contains("笔记本电脑"));
        assertTrue(repair.contains("路由器"));
        assertTrue(repair.contains("场景补充：北区宿舍"));
        assertFalse(study.contains("线上协作"));
        assertFalse(study.contains("语法、句式"));
        assertTrue(study.length() < 160);
    }

    private DemandRequest request(String title, String category, String location, String content) {
        return new DemandRequest(
                title,
                content,
                List.of(),
                null,
                1L,
                category,
                location,
                null,
                1,
                null,
                true);
    }
}
