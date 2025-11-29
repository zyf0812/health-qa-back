package com.health.util;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Component
public class AiApiClient {
    private static final int MIN_LENGTH = 100;
    private static final int MAX_LENGTH = 500;
    private static final String NON_HEALTH_PROMPT = "该问题不属于健康咨询范围，请更换问题";
    // 保留原有健康关键词
    private static final List<String> HEALTH_KEYWORDS = Arrays.asList(
            "健康", "养生", "饮食", "作息", "运动", "锻炼",
            "疾病", "不适", "体检", "营养",
            "睡眠", "减肥", "增肌", "食疗", "保健", "康复",
            "老人", "儿童", "饮食禁忌", "运动建议", "作息调整", "营养搭配", "健康管理"
    );
    // 非健康关键词（用于严格排除无关问题）
    private static final List<String> NON_HEALTH_KEYWORDS = Arrays.asList(
            "游戏", "电影", "音乐", "旅游", "购物", "理财", "股票", "基金",
            "编程", "代码", "软件", "硬件", "手机", "电脑", "网络", "电商",
            "学习", "考试", "工作", "求职", "面试", "薪资", "职场", "教育",
            "恋爱", "婚姻", "家庭", "育儿", "情感", "社交", "娱乐", "明星",
            "美食", "烹饪", "菜谱", "旅行", "酒店", "机票", "出行", "交通",
            "装修", "房产", "汽车", "驾照", "违章", "保险", "法律", "维权"
    );
    // 匹配分条特征的正则：序号（1.、①）、项目符号（-、●、■）、换行分隔
    private static final Pattern BULLET_POINT_PATTERN = Pattern.compile("^\\s*[1-9]\\.|^\\s*[①-⑳]|^\\s*[-●■•◆]|\\n\\s*[1-9]\\.|\\n\\s*[①-⑳]|\\n\\s*[-●■•◆]");
    private final OkHttpClient okHttpClient = createUnsafeOkHttpClient();
    @Value("${spark.ai.endpoint}")
    private String endpoint;
    @Value("${spark.ai.model}")
    private String model;
    @Value("${spark.ai.api-password}")
    private String apiPassword;
    @Value("${spark.ai.temperature}")
    private float temperature;
    @Value("${spark.ai.max-tokens}")
    private int maxTokens;

    // 创建一个 OkHttpClient
    private OkHttpClient createUnsafeOkHttpClient() {
        try {
            TrustManager[] trustAllCerts = new TrustManager[]{
                    new X509TrustManager() {
                        @Override
                        public void checkClientTrusted(X509Certificate[] chain, String authType) {
                        }

                        @Override
                        public void checkServerTrusted(X509Certificate[] chain, String authType) {
                        }

                        @Override
                        public X509Certificate[] getAcceptedIssuers() {
                            return new X509Certificate[0];
                        }
                    }
            };

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, trustAllCerts, new java.security.SecureRandom());
            SSLSocketFactory sslSocketFactory = sslContext.getSocketFactory();

            return new OkHttpClient.Builder()
                    .connectTimeout(60, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .writeTimeout(60, TimeUnit.SECONDS)
                    .sslSocketFactory(sslSocketFactory, (X509TrustManager) trustAllCerts[0])
                    .hostnameVerifier((hostname, session) -> true)
                    .build();
        } catch (Exception e) {
            throw new RuntimeException("创建 OkHttpClient 失败", e);
        }
    }

    public String getAiAnswer(String question) {
        if (!StringUtils.hasText(question)) {
            System.err.println("AI调用失败：问题为空");
            return getDefaultAnswer();
        }

        // 严格排除包含非健康关键词的问题
        if (containsNonHealthKeyword(question)) {
            return NON_HEALTH_PROMPT;
        }

        // 调用AI进行语义判断
        if (!isHealthRelatedByAi(question)) {
            return NON_HEALTH_PROMPT;
        }

        String prompt = buildPrompt(question);
        JSONObject requestBody = buildRequestBody(prompt);
        return sendRequest(requestBody);
    }

    /**
     * 检测是否包含非健康关键词（严格排除）
     */
    private boolean containsNonHealthKeyword(String question) {
        String lowerQuestion = question.toLowerCase().trim();
        return NON_HEALTH_KEYWORDS.stream()
                .anyMatch(keyword -> lowerQuestion.contains(keyword.toLowerCase()));
    }

    /**
     * AI判定问题是否为健康相关（解决"无健康词但实际是健康问题"的场景）
     * 仅发送判断请求，不生成详细回答，效率高
     */
    private boolean isHealthRelatedByAi(String question) {
        String judgePrompt = String.format(
                "请严格判断以下问题是否属于健康咨询范围（包括但不限于症状咨询、身体调理、疾病预防、生活习惯建议等与人体健康直接相关的内容）：%s\n" +
                        "判断规则：1. 与人体健康、疾病、症状、养生、调理、体检、康复等直接相关 → 是；2. 与健康无关（如娱乐、学习、工作、理财等）→ 否；3. 有错别字但能明确识别是健康问题 → 是；4. 模糊不清、无法判断 → 否。\n" +
                        "仅返回「是」或「否」，不要任何额外内容！",
                question
        );

        JSONObject requestBody = new JSONObject();
        requestBody.put("model", model);
        requestBody.put("temperature", 0.1f); // 降低随机性，保证判断准确
        requestBody.put("max_tokens", 10); // 仅需返回"是"或"否"，限制字数
        requestBody.put("stream", false);

        JSONArray messages = new JSONArray();
        JSONObject userMsg = new JSONObject();
        userMsg.put("role", "user");
        userMsg.put("content", judgePrompt);
        messages.add(userMsg);
        requestBody.put("messages", messages);

        try {
            Request request = new Request.Builder()
                    .url(endpoint)
                    .addHeader("Content-Type", "application/json;charset=UTF-8")
                    .addHeader("Authorization", "Bearer " + apiPassword)
                    .post(RequestBody.create(
                            requestBody.toJSONString(),
                            MediaType.parse("application/json;charset=UTF-8")
                    ))
                    .build();

            Response response = okHttpClient.newCall(request).execute();
            if (response.isSuccessful() && response.body() != null) {
                String responseBody = response.body().string();
                JSONObject result = JSONObject.parseObject(responseBody);
                if (result.getInteger("code") == 0) {
                    JSONArray choices = result.getJSONArray("choices");
                    if (choices != null && !choices.isEmpty()) {
                        String aiJudge = choices.getJSONObject(0).getJSONObject("message").getString("content").trim();
                        return "是".equals(aiJudge); // 返回结果为"是"则判定为健康问题
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("健康问题AI判定异常：" + e.getMessage());
        }

        // 异常情况下默认判定为非健康问题
        return false;
    }

    // 生成提示语
    private String buildPrompt(String question) {
        return String.format(
                "你是专业健康顾问，针对问题【%s】提供健康建议，严格遵守以下要求：1. 必须用连贯段落输出，绝对禁止分条、序号、项目符号；2. 先简要说明症状常见原因，再给出具体可操作的缓解方法（含饮食、生活习惯，可补充1-2个即时缓解技巧）；3. 语言通俗，避免专业术语，建议具体不笼统；4. 明确说明需就医的具体场景（如伴随症状、持续时间）；5. 字数控制在180-220字，结尾自然衔接就医提示，不仓促截断。",
                question
        );
    }

    // 构建请求体
    private JSONObject buildRequestBody(String prompt) {
        JSONObject requestBody = new JSONObject();
        requestBody.put("model", model);
        requestBody.put("temperature", temperature);
        requestBody.put("max_tokens", maxTokens);
        requestBody.put("stream", false);

        JSONArray messages = new JSONArray();
        JSONObject userMsg = new JSONObject();
        userMsg.put("role", "user");
        userMsg.put("content", prompt);
        messages.add(userMsg);
        requestBody.put("messages", messages);

        System.out.println("讯飞星火 API 请求体：" + requestBody.toJSONString());
        return requestBody;
    }

    // 发送请求
    private String sendRequest(JSONObject requestBody) {
        try {
            Request request = new Request.Builder()
                    .url(endpoint)
                    .addHeader("Content-Type", "application/json;charset=UTF-8")
                    .addHeader("Authorization", "Bearer " + apiPassword)
                    .post(RequestBody.create(
                            requestBody.toJSONString(),
                            MediaType.parse("application/json;charset=UTF-8")
                    ))
                    .build();

            Response response = okHttpClient.newCall(request).execute();
            return handleResponse(response, requestBody);
        } catch (Exception e) {
            System.err.println("讯飞星火 API 调用异常：" + e.getMessage());
            e.printStackTrace();
            return getDefaultAnswer();
        }
    }

    // 解析响应
    private String handleResponse(Response response, JSONObject requestBody) {
        try {
            String responseBody = response.body() != null ? response.body().string() : "";
            System.out.println("=== 讯飞星火 API 响应 ===");
            System.out.println("状态码：" + response.code());
            System.out.println("响应体：" + responseBody);

            if (response.isSuccessful()) {
                String parsedAnswer = parseResponse(responseBody);
                String finalAnswer = removeBulletPoints(parsedAnswer);
                return isEffectiveAnswer(finalAnswer) ? finalAnswer : getDefaultAnswer();
            } else {
                System.err.println("调用失败：状态码=" + response.code() + "，响应体=" + responseBody);
                return getDefaultAnswer();
            }
        } catch (Exception e) {
            System.err.println("响应处理异常：" + e.getMessage());
            return getDefaultAnswer();
        }
    }

    // 去除列表项符号
    private String parseResponse(String responseBody) {
        try {
            JSONObject result = JSONObject.parseObject(responseBody);
            if (result.getInteger("code") != 0) {
                System.err.println("星火响应错误：code=" + result.getString("code") + "，msg=" + result.getString("message"));
                return null;
            }

            JSONArray choices = result.getJSONArray("choices");
            if (choices == null || choices.isEmpty()) {
                System.err.println("响应无回答内容");
                return null;
            }

            JSONObject choice = choices.getJSONObject(0);
            JSONObject message = choice.getJSONObject("message");
            String aiAnswer = message.getString("content");

            return trimAnswer(aiAnswer);
        } catch (Exception e) {
            System.err.println("响应解析异常：" + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    // 去除列表项符号
    private String trimAnswer(String answer) {
        if (!StringUtils.hasText(answer)) {
            return null;
        }

        String cleaned = removeBulletPoints(answer);
        cleaned = cleaned.replaceAll("\\s+", " ").trim()
                .replaceAll("[\\n\\r\\t]", "");
        int length = cleaned.length();

        if (length < MIN_LENGTH) {
            return cleaned + " 温馨提示：以上为健康建议，不替代专业医疗诊断，如有不适请及时就医。";
        } else if (length > MAX_LENGTH) {
            String trimmed = cleaned.substring(0, MAX_LENGTH);
            int lastPunctuation = findLastPunctuation(trimmed);
            if (lastPunctuation != -1 && lastPunctuation > MAX_LENGTH - 20) {
                trimmed = trimmed.substring(0, lastPunctuation + 1);
            }
            return trimmed + "… 建议咨询专业医生获取详细指导。";
        } else {
            return cleaned;
        }
    }

    // 去除列表项符号
    private String removeBulletPoints(String answer) {
        if (!StringUtils.hasText(answer)) {
            return answer;
        }

        String noBullet = BULLET_POINT_PATTERN.matcher(answer)
                .replaceAll(match -> match.start() == 0 ? "" : "，");

        noBullet = noBullet.replaceAll("，+", "，")
                .replaceAll("，\\s+", "")
                .replaceAll("^，", "")
                .replaceAll("\\*", "")
                .trim();

        return noBullet;
    }

    // 寻找最后一个标点符号
    private int findLastPunctuation(String str) {
        char[] punctuations = {'.', '。', '!', '！', '?', '？', ';', '；', '，', ','};
        int lastIndex = -1;
        for (char p : punctuations) {
            int index = str.lastIndexOf(p);
            if (index > lastIndex) {
                lastIndex = index;
            }
        }
        return lastIndex;
    }

    // 获取默认答案
    private String getDefaultAnswer() {
        return "当前暂时无法获取健康建议，请稍后再试～ 若问题紧急，建议直接咨询专业医生。";
    }

    private boolean isEffectiveAnswer(String answer) {
        return StringUtils.hasText(answer)
                && !answer.equals(getDefaultAnswer())
                && answer.length() >= MIN_LENGTH;
    }
}