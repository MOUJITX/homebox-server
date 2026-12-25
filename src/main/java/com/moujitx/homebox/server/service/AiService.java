package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.response.InvoiceParseResponse;
import com.moujitx.homebox.server.dto.response.TestConnectionResponse;
import com.moujitx.homebox.server.dto.response.TripParseResponse;
import com.moujitx.homebox.server.dto.response.VisitRecordParseResponse;
import com.moujitx.homebox.server.exception.AiRecognitionException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@Slf4j
public class AiService {

    private static final Logger aiLog = LoggerFactory.getLogger("com.moujitx.homebox.server.ai");

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final SystemConfigService systemConfigService;

    private volatile String cachedVisionProbeDataUri;

    public AiService(@Qualifier("aiRestTemplate") RestTemplate restTemplate,
                     ObjectMapper objectMapper,
                     SystemConfigService systemConfigService) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.systemConfigService = systemConfigService;
    }

    private static final String SYSTEM_PROMPT = """
            你是一个发票信息提取助手。请从给定的发票文本中提取以下信息，并以JSON格式返回。

            字段说明：
            - invoiceNumber: 发票号码
            - invoiceDate: 开票日期，格式为 yyyy-MM-dd
            - invoiceType: 发票类型，取值为以下之一：
            DIGITAL_INVOICE, RAILWAY_ELECTRONIC, VAT_INVOICE, AIR_ELECTRONIC, GENERAL_MACHINE_PRINTED, QUOTA_INVOICE,
            NON_TAX_INCOME_GENERAL, NON_TAX_INCOME_UNIFIED, FUND_SETTLEMENT, MEDICAL_OUTPATIENT, MEDICAL_INPATIENT,OTHER
            - invoiceStatus: 发票状态，取值为以下之一：NORMAL, VOIDED, RED_FLUSHED
            - sellerName: 销售方名称
            - sellerTaxId: 销售方纳税人识别号
            - buyerName: 购买方名称
            - buyerTaxId: 购买方纳税人识别号
            - amount: 不含税金额
            - taxAmount: 税额
            - totalAmount: 价税合计
            - remark: 备注

            要求：
            1. 仅返回JSON对象，不要包含其他文字说明或markdown代码块标记
            2. 如果某个字段无法从文本中提取，设为null
            3. 金额字段使用数字格式，不包含货币符号和千分位分隔符
            4. 日期格式必须为 yyyy-MM-dd
            """;

    private static final String VISIT_RECORD_PROMPT = """
            你是一个就诊记录信息提取助手。请从给定的文本中提取以下信息，并以JSON格式返回。

            字段说明：
            - patientName: 就诊人姓名
            - patientAge: 年龄（数字）
            - patientGender: 性别，取值为 MALE 或 FEMALE
            - visitType: 就诊类型，取值为 OUTPATIENT 或 INPATIENT。如果文本提到住院、入院、出院等，则为 INPATIENT；如果提到门诊、挂号等，则为 OUTPATIENT
            - visitDate: 就诊日期（门诊）或入院日期（住院），格式为 yyyy-MM-dd
            - medicalContent: 病历内容摘要
            - diagnosis: 诊断结果或诊断结论
            - doctor: 医生姓名
            - department: 就诊科室（门诊）或入院科室（住院）
            - dischargeDate: 出院时间（仅住院），格式为 yyyy-MM-dd
            - dischargeDept: 出院科室（仅住院）

            要求：
            1. 仅返回JSON对象，不要包含其他文字说明或markdown代码块标记
            2. 如果某个字段无法从文本中提取，设为null
            3. 日期格式必须为 yyyy-MM-dd
            4. 年龄必须是整数数字或null
            """;

    private static final String TRIP_RECORD_PROMPT = """
            你是一个行程车票/登机牌信息提取助手。请从给定的文本中提取出行行程信息，并以JSON格式返回。

            字段说明：
            - tripType: 行程类型，取值为 TRAIN（火车/高铁/动车）、FLIGHT（飞机/航班）、OTHER（其他）
            - departurePlace: 出发站或出发城市/机场名称（铁路不要带末尾的“站”字）
            - departureCode: 出发地拼音或机场三字码（如 Wenling、PEK、HGH），未知则 null
            - arrivalPlace: 到达站或到达城市/机场名称（铁路不要带末尾的“站”字）
            - arrivalCode: 到达地拼音或机场三字码，未知则 null
            - departureTime: 出发时间，ISO 格式 yyyy-MM-ddTHH:mm:ss（例如 2026-10-07T21:04:00）
            - arrivalTime: 到达时间，ISO 格式 yyyy-MM-ddTHH:mm:ss，未知则 null
            - carrierNumber: 车次或航班号（如 G9314、MF8258）
            - carrierName: 承运人/航空公司名称（如 厦门航空、中国铁路）
            - seatClass: 席别或舱位（如 二等座、经济舱）
            - seatNumber: 车厢与座位号（如 02车16F号、12A）
            - passengerName: 乘车人或旅客姓名
            - passengerIdNo: 身份证或证件号码
            - price: 票价（数字，不含货币符号）
            - ticketNumber: 电子客票号或票号
            - remark: 备注（如签注、退改签说明等）
            - extraData: 扩展信息JSON对象（可选），铁路可含 checking（检票口）、carNumber（车厢号如02）、seatNo（座号如16F）、seatBed（上铺/中铺/下铺）、ticketRedNumber（票面红码）、ticketBlackNumber（票面黑码）；航空可含 terminal（航站楼）、boardingGate（登机口）、boardingTime（登机时间）、boardingSeq（登机序号）

            要求：
            1. 仅返回JSON对象，不要包含其他文字说明或markdown代码块标记
            2. 无法提取的字段设为 null
            """;

    @SuppressWarnings("unchecked")
    private Map<String, String> resolveActiveModel() {
        String modelsJson = systemConfigService.get("ai.models");
        String activeModelId = systemConfigService.get("ai.active-model");

        if (modelsJson != null && !modelsJson.isBlank() && activeModelId != null && !activeModelId.isBlank()) {
            try {
                List<Map<String, Object>> models = objectMapper.readValue(modelsJson, List.class);
                for (Map<String, Object> m : models) {
                    if (activeModelId.equals(m.get("id"))) {
                        return Map.of(
                                "apiUrl", m.get("apiUrl") != null ? String.valueOf(m.get("apiUrl")) : "",
                                "apiKey", m.get("apiKey") != null ? String.valueOf(m.get("apiKey")) : "",
                                "model", m.get("model") != null ? String.valueOf(m.get("model")) : "");
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to parse ai.models JSON", e);
            }
        }

        return null;
    }

    private String resolvePrompt(String configKey, String defaultPrompt) {
        String prompt = systemConfigService.get(configKey);
        return (prompt == null || prompt.isBlank()) ? defaultPrompt : prompt;
    }

    private String resolveEndpoint(String apiUrl) {
        if (!apiUrl.endsWith("/chat/completions")) {
            return apiUrl.replaceAll("/+$", "") + "/chat/completions";
        }
        return apiUrl;
    }

    private List<Map<String, Object>> buildImageUserContent(String instruction, List<String> imageDataUris) {
        List<Map<String, Object>> parts = new ArrayList<>(imageDataUris.size() + 1);
        parts.add(Map.of("type", "text", "text", instruction));
        for (String dataUri : imageDataUris) {
            parts.add(Map.of(
                    "type", "image_url",
                    "image_url", Map.of("url", dataUri)));
        }
        return parts;
    }

    private String callChatCompletion(String systemPrompt, Object userContent, boolean isVision) {
        Map<String, String> activeModel = resolveActiveModel();
        if (activeModel == null) {
            throw new AiRecognitionException("未配置可用的 AI 模型，请先在系统设置中配置并启用 AI 模型");
        }

        String apiUrl = activeModel.get("apiUrl");
        String apiKey = activeModel.get("apiKey");
        String model = activeModel.get("model");

        if (apiUrl == null || apiUrl.isBlank()) {
            throw new AiRecognitionException("AI 接口地址未配置");
        }

        String endpoint = resolveEndpoint(apiUrl);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (apiKey != null && !apiKey.isBlank()) {
            headers.setBearerAuth(apiKey);
        }

        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userContent)),
                "temperature", 0.1);

        if (isVision) {
            aiLog.info("AI vision request to {} with model={}. System prompt: {}", apiUrl, model, systemPrompt);
        } else {
            aiLog.info("AI request to {} with model={}. System prompt: {}. User content: {}",
                    apiUrl, model, systemPrompt, userContent);
        }

        try {
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(endpoint, request, Map.class);

            if (response == null || !response.containsKey("choices")) {
                log.warn("Unexpected AI API response: {}", response);
                throw new AiRecognitionException("AI 接口返回格式异常，未包含有效结果");
            }

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
            if (choices == null || choices.isEmpty()) {
                throw new AiRecognitionException("AI 未返回任何识别结果");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            String content = message != null ? (String) message.get("content") : null;
            if (content == null || content.isBlank()) {
                throw new AiRecognitionException("AI 返回内容为空");
            }

            return stripMarkdownFence(content);
        } catch (AiRecognitionException e) {
            throw e;
        } catch (HttpStatusCodeException e) {
            String detail = extractUpstreamErrorMessage(e.getResponseBodyAsString());
            int code = e.getStatusCode().value();
            log.error("AI HTTP error {}: {}", code, detail, e);
            if (isVision && isVisionUnsupportedError(code, detail)) {
                throw new AiRecognitionException("当前 AI 模型不支持图片识别，请在系统设置中切换支持视觉的模型" + formatDetail(detail), e);
            }
            if (code == 401 || code == 403) {
                throw new AiRecognitionException("AI 接口鉴权失败（HTTP " + code + "），请检查 API Key" + formatDetail(detail), e);
            }
            if (code == 429) {
                throw new AiRecognitionException("AI 接口请求频率受限或额度不足（HTTP 429）" + formatDetail(detail), e);
            }
            throw new AiRecognitionException("AI 接口调用失败（HTTP " + code + "）" + formatDetail(detail), e);
        } catch (ResourceAccessException e) {
            log.error("AI connection error", e);
            String msg = e.getMostSpecificCause() != null ? e.getMostSpecificCause().getMessage() : e.getMessage();
            throw new AiRecognitionException("AI 接口连接超时或网络异常" + formatDetail(msg), e);
        } catch (Exception e) {
            log.error("AI extraction failed", e);
            throw new AiRecognitionException("AI 识别失败" + formatDetail(e.getMessage()), e);
        }
    }

    private String stripMarkdownFence(String content) {
        String stripped = content.strip();
        if (stripped.startsWith("```")) {
            stripped = stripped.replaceFirst("```(?:json)?\\s*", "");
            stripped = stripped.replaceFirst("\\s*```$", "");
        }
        return stripped.strip();
    }

    public InvoiceParseResponse extractInvoiceInfo(String text) {
        String systemPrompt = resolvePrompt("ai.system-prompt", SYSTEM_PROMPT);
        String content = callChatCompletion(systemPrompt, text, false);
        return parseInvoiceJson(content);
    }

    public InvoiceParseResponse extractInvoiceInfoFromImages(List<String> imageDataUris) {
        if (imageDataUris == null || imageDataUris.isEmpty()) {
            throw new AiRecognitionException("未生成可供识别的图片");
        }
        String systemPrompt = resolvePrompt("ai.system-prompt", SYSTEM_PROMPT);
        Object userContent = buildImageUserContent("请仔细识别图片中的发票信息，并严格按照要求以 JSON 格式返回。", imageDataUris);
        String content = callChatCompletion(systemPrompt, userContent, true);
        return parseInvoiceJson(content);
    }

    private InvoiceParseResponse parseInvoiceJson(String content) {
        try {
            return objectMapper.readValue(content, InvoiceParseResponse.class);
        } catch (Exception e) {
            log.error("Failed to parse AI invoice JSON: {}", content, e);
            throw new AiRecognitionException("AI 返回的发票数据格式无法解析，请重试或检查提示词配置", e);
        }
    }

    public VisitRecordParseResponse extractVisitRecordInfo(String text) {
        String systemPrompt = resolvePrompt("ai.visit-record-prompt", VISIT_RECORD_PROMPT);
        String content = callChatCompletion(systemPrompt, text, false);
        return parseVisitRecordJson(content);
    }

    public VisitRecordParseResponse extractVisitRecordInfoFromImages(List<String> imageDataUris) {
        if (imageDataUris == null || imageDataUris.isEmpty()) {
            throw new AiRecognitionException("未提供可供识别的病历图片");
        }
        String systemPrompt = resolvePrompt("ai.visit-record-prompt", VISIT_RECORD_PROMPT);
        String instruction = imageDataUris.size() > 1
                ? "请综合识别这 " + imageDataUris.size() + " 张病历图片中的就诊记录信息，并严格按照要求以 JSON 格式返回。"
                : "请仔细识别图片中的病历单/就诊记录信息，并严格按照要求以 JSON 格式返回。";
        Object userContent = buildImageUserContent(instruction, imageDataUris);
        String content = callChatCompletion(systemPrompt, userContent, true);
        return parseVisitRecordJson(content);
    }

    private VisitRecordParseResponse parseVisitRecordJson(String content) {
        try {
            return objectMapper.readValue(content, VisitRecordParseResponse.class);
        } catch (Exception e) {
            log.error("Failed to parse AI visit record JSON: {}", content, e);
            throw new AiRecognitionException("AI 返回的病历数据格式无法解析，请重试或检查提示词配置", e);
        }
    }

    public TripParseResponse extractTripInfo(String text) {
        String systemPrompt = resolvePrompt("ai.trip-record-prompt", TRIP_RECORD_PROMPT);
        String content = callChatCompletion(systemPrompt, text, false);
        return parseTripJson(content);
    }

    public TripParseResponse extractTripInfoFromImages(List<String> imageDataUris) {
        if (imageDataUris == null || imageDataUris.isEmpty()) {
            throw new AiRecognitionException("未生成可供识别的行程图片");
        }
        String systemPrompt = resolvePrompt("ai.trip-record-prompt", TRIP_RECORD_PROMPT);
        Object userContent = buildImageUserContent("请仔细识别图片中的车票、登机牌或行程单信息，并严格按照要求以 JSON 格式返回。", imageDataUris);
        String content = callChatCompletion(systemPrompt, userContent, true);
        return parseTripJson(content);
    }

    private TripParseResponse parseTripJson(String content) {
        try {
            JsonNode root = objectMapper.readTree(content);
            if (root.isObject() && root.has("extraData") && root.get("extraData").isObject()) {
                ((ObjectNode) root).put("extraData", objectMapper.writeValueAsString(root.get("extraData")));
            }
            return objectMapper.treeToValue(root, TripParseResponse.class);
        } catch (Exception e) {
            log.error("Failed to parse AI trip JSON: {}", content, e);
            throw new AiRecognitionException("AI 返回的行程数据格式无法解析，请重试或检查提示词配置", e);
        }
    }

    public TestConnectionResponse testConnection() {
        Map<String, String> activeModel = resolveActiveModel();
        if (activeModel == null) {
            return new TestConnectionResponse(false, "No active AI model configured", false, null);
        }

        String apiUrl = activeModel.get("apiUrl");
        String apiKey = activeModel.get("apiKey");
        String model = activeModel.get("model");

        if (apiUrl == null || apiUrl.isBlank()) {
            return new TestConnectionResponse(false, "AI API URL is not configured", false, null);
        }

        String endpoint = resolveEndpoint(apiUrl);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (apiKey != null && !apiKey.isBlank()) {
            headers.setBearerAuth(apiKey);
        }

        // Step 1: basic text connectivity test
        try {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "user", "content", "Say OK")),
                    "max_tokens", 5);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(endpoint, request, Map.class);

            if (response == null || !response.containsKey("choices")) {
                return new TestConnectionResponse(false, "Unexpected response from AI API", false, null);
            }
        } catch (HttpStatusCodeException e) {
            String detail = extractUpstreamErrorMessage(e.getResponseBodyAsString());
            log.error("AI connection test failed: HTTP {} {}", e.getStatusCode().value(), detail, e);
            return new TestConnectionResponse(false, "AI connection failed (HTTP " + e.getStatusCode().value() + ")" + formatDetail(detail), false, null);
        } catch (Exception e) {
            log.error("AI connection test failed", e);
            return new TestConnectionResponse(false, "AI connection failed: " + e.getMessage(), false, null);
        }

        // Step 2: vision capability probe with a tiny generated PNG
        try {
            String probeUri = getOrCreateVisionProbeDataUri();
            Map<String, Object> visionBody = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "user", "content", List.of(
                                    Map.of("type", "text", "text", "Reply with the word shown in this image."),
                                    Map.of("type", "image_url", "image_url", Map.of("url", probeUri))))),
                    "max_tokens", 10);

            HttpEntity<Map<String, Object>> visionRequest = new HttpEntity<>(visionBody, headers);
            @SuppressWarnings("unchecked")
            Map<String, Object> visionResp = restTemplate.postForObject(endpoint, visionRequest, Map.class);

            if (visionResp != null && visionResp.containsKey("choices")) {
                return new TestConnectionResponse(true, "AI connection successful", true, "Vision supported");
            }
            return new TestConnectionResponse(true, "AI connection successful", false, "Model did not return a valid vision response");
        } catch (HttpStatusCodeException e) {
            String detail = extractUpstreamErrorMessage(e.getResponseBodyAsString());
            log.info("AI vision probe rejected (HTTP {}): {}", e.getStatusCode().value(), detail);
            return new TestConnectionResponse(true, "AI connection successful", false,
                    detail != null && !detail.isBlank() ? detail : "HTTP " + e.getStatusCode().value());
        } catch (Exception e) {
            log.info("AI vision probe failed: {}", e.getMessage());
            return new TestConnectionResponse(true, "AI connection successful", false, e.getMessage());
        }
    }

    private String getOrCreateVisionProbeDataUri() {
        if (cachedVisionProbeDataUri != null) {
            return cachedVisionProbeDataUri;
        }
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 64, 64);
            g.setColor(Color.BLACK);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
            g.drawString("OK", 12, 40);
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", baos);
            cachedVisionProbeDataUri = "data:image/png;base64," + Base64.getEncoder().encodeToString(baos.toByteArray());
            return cachedVisionProbeDataUri;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate vision probe image", e);
        } finally {
            img.flush();
        }
    }

    private String extractUpstreamErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            if (root.has("error")) {
                JsonNode err = root.get("error");
                if (err.isObject() && err.has("message")) {
                    return truncate(err.get("message").asString());
                }
                if (err.isString()) {
                    return truncate(err.asString());
                }
            }
            if (root.has("message")) {
                return truncate(root.get("message").asString());
            }
        } catch (Exception ignored) {
        }
        return truncate(responseBody.strip());
    }

    private boolean isVisionUnsupportedError(int statusCode, String detail) {
        if (statusCode != 400 && statusCode != 422) {
            return false;
        }
        if (detail == null) {
            return false;
        }
        String lower = detail.toLowerCase(Locale.ROOT);
        return lower.contains("image_url")
                || lower.contains("vision")
                || lower.contains("multimodal")
                || lower.contains("image") && (lower.contains("not support") || lower.contains("unsupported") || lower.contains("does not support") || lower.contains("cannot"))
                || lower.contains("content") && lower.contains("string")
                || lower.contains("invalid_request_error") && lower.contains("image");
    }

    private String truncate(String text) {
        if (text == null) return null;
        return text.length() > 240 ? text.substring(0, 240) + "..." : text;
    }

    private String formatDetail(String detail) {
        if (detail == null || detail.isBlank()) {
            return "";
        }
        return "：" + detail;
    }
}
