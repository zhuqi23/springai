package com.myself.springai.controller.wx;

import com.myself.springai.bean.dto.StringDTO;
import com.myself.springai.bean.dto.WxSignatureDTO;
import com.myself.springai.common.bean.Result;
import com.myself.springai.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;

@Slf4j
@RestController
@RequestMapping("/wx")
@Tag(name = "微信监听接口", description = "微信公众号消息接入与 AI 自动回复")
public class ListenerController {
    
    private final ChatService chatService;

    @Value("${wx.token:}")
    private String token;

    @Value("${wx.pay.api-key:}")
    private String payApiKey;

    public ListenerController(ChatService chatService) {
        this.chatService = chatService;
    }

    @Operation(summary = "微信服务器校验", description = "接收微信服务器的签名校验请求，校验通过后原样返回 echostr。")
    @GetMapping("/listener")
    public String verify(@ModelAttribute WxSignatureDTO wxSignatureDTO) {
        log.info("收到微信服务器校验请求");

        if (checkSignature(wxSignatureDTO)) {
            log.info("微信服务器校验通过");
            return wxSignatureDTO.getEchostr();
        }

        log.warn("微信服务器校验失败");
        return "";
    }


    @Operation(summary = "接收微信支付消息", description = "接收微信支付 V2 异步通知，校验签名并返回微信要求的应答。")
    @PostMapping(value = "/payNotify", produces = "application/xml;charset=UTF-8")
    public String payNotify(@RequestBody(required = false) String body) {
        log.info("收到微信支付消息");

        if (body == null || body.isBlank()) {
            log.warn("微信支付消息内容为空");
            return buildPayReply("FAIL", "通知内容为空");
        }

        try {
            Document document = parseXml(body);

            String returnCode = textOf(document, "return_code");
            if (!"SUCCESS".equalsIgnoreCase(returnCode)) {
                log.warn("微信支付通知返回失败：return_code={}, return_msg={}",
                        returnCode, textOf(document, "return_msg"));
                return buildPayReply("FAIL", "支付失败通知");
            }

            if (!verifyPaySign(document, textOf(document, "sign"))) {
                log.warn("微信支付消息签名校验失败");
                return buildPayReply("FAIL", "签名失败");
            }

            String resultCode = textOf(document, "result_code");
            if (!"SUCCESS".equalsIgnoreCase(resultCode)) {
                log.warn("微信支付业务失败：err_code={}, err_code_des={}",
                        textOf(document, "err_code"), textOf(document, "err_code_des"));
                return buildPayReply("SUCCESS", "OK");
            }

            // 解析 XML 获取通知内容
            String outTradeNo = textOf(document, "out_trade_no");
            String transactionId = textOf(document, "transaction_id");
            String totalFee = textOf(document, "total_fee");
            String openid = textOf(document, "openid");
            String timeEnd = textOf(document, "time_end");

            log.info("微信支付成功：outTradeNo={}, transactionId={}, totalFee={}, openid={}, timeEnd={}",
                    outTradeNo, transactionId, totalFee, openid, timeEnd);

            // TODO 根据 outTradeNo 做幂等处理并更新本地订单状态，微信可能重复通知。
            // 示例业务：
            // if (!orderService.hasPaid(outTradeNo)) {
            //     orderService.markPaid(outTradeNo, transactionId, totalFee, timeEnd);
            // }

            return buildPayReply("SUCCESS", "OK");
        } catch (Exception e) {
            log.error("处理微信支付消息失败", e);
            return buildPayReply("FAIL", "处理失败");
        }
    }

    @Operation(summary = "接收微信消息", description = "接收公众号用户文本消息，调用 AI 生成回复并以 Result 包装 XML 应答返回。")
    @PostMapping(value = "/listener", produces = "application/json;charset=UTF-8")
    public Result<String> listener(@ModelAttribute WxSignatureDTO wxSignatureDTO,
                                  @RequestBody(required = false) String body) {
        log.info("收到微信消息");

        if (!checkSignature(wxSignatureDTO)) {
            log.warn("微信消息签名校验失败");
            return Result.success("success");
        }

        // 微信推送的是 XML 报文，无法直接反序列化为 DTO，这里按原文接收后解析
        if (body == null || body.isBlank()) {
            log.warn("微信消息内容为空");
            return Result.success("success");
        }

        try {
            Document document = parseXml(body);
            String toUserName = textOf(document, "ToUserName");     // 公众号原始 ID
            String fromUserName = textOf(document, "FromUserName"); // 用户 openid
            String msgType = textOf(document, "MsgType");
            String content = textOf(document, "Content");

            // 非文本消息（事件、图片等）暂不处理，直接应答成功避免微信重试
            if (!"text".equalsIgnoreCase(msgType)) {
                log.info("收到非文本消息，类型：{}，暂不处理", msgType);
                return Result.success("success");
            }

            if (content == null || content.isBlank()) {
                log.warn("微信消息内容为空");
                return Result.success("success");
            }

            log.info("收到用户 {} 的消息：{}", fromUserName, content);

            Result<String> aiResult = chatService.wxChat(new StringDTO(content));
            String answer = aiResult.isSuccess()
                    ? aiResult.getData()
                    : "抱歉，AI 服务暂时不可用，请稍后再试。";

            log.info("微信消息处理完成");
            return Result.success(buildTextReply(toUserName, fromUserName, answer));
        } catch (Exception e) {
            log.error("处理微信消息失败", e);
            return Result.success("success");
        }
    }

    @Operation(summary = "接收微信消息并交给 Chat", description = "接收文本或微信 XML 消息内容，交给大模型理解和执行，统一返回 Result<String> 结构。")
    @PostMapping(value = "/chat", produces = "application/json;charset=UTF-8")
    public Result<String> receiveWxMessageAndChat(@ModelAttribute WxSignatureDTO wxSignatureDTO,
                                                  @RequestBody(required = false) StringDTO stringDTO) {
        // signature / timestamp / nonce 由微信以 URL 查询参数下发，统一封装为 WxSignatureDTO 传参
        if (wxSignatureDTO.getSignature() != null && !wxSignatureDTO.getSignature().isBlank()
                && !checkSignature(wxSignatureDTO)) {
            log.warn("微信聊天消息签名校验失败");
            return Result.fail("微信消息签名校验失败");
        }

        String input = stringDTO == null ? null : stringDTO.getValue();
        if (input == null || input.isBlank()) {
            log.warn("微信聊天消息内容为空");
            return Result.fail(Result.PARAM_ERROR_MESSAGE);
        }

        String userMessage = input;
        if (input.trim().startsWith("<")) {
            try {
                userMessage = textOf(parseXml(input), "Content");
            } catch (Exception e) {
                log.warn("微信聊天消息不是有效 XML，按普通文本处理");
            }
        }

        if (userMessage == null || userMessage.isBlank()) {
            log.warn("微信聊天消息未解析到用户文本");
            return Result.fail(Result.PARAM_ERROR_MESSAGE);
        }

        return chatService.wxChat(new StringDTO(userMessage));
    }

    /**
     * 校验微信支付 V2 通知签名。
     */
    private boolean verifyPaySign(Document document, String sign) {
        if (payApiKey == null || payApiKey.isBlank()) {
            log.warn("未配置 wx.pay.api-key，跳过微信支付签名校验");
            return true;
        }
        if (sign == null || sign.isBlank()) {
            return false;
        }

        java.util.Map<String, String> params = new java.util.TreeMap<>();
        org.w3c.dom.NodeList childNodes = document.getDocumentElement().getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            org.w3c.dom.Node node = childNodes.item(i);
            if (node.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE
                    && !"sign".equals(node.getNodeName())) {
                String value = node.getTextContent();
                if (value != null && !value.isBlank()) {
                    params.put(node.getNodeName(), value);
                }
            }
        }

        StringBuilder signSource = new StringBuilder();
        for (java.util.Map.Entry<String, String> entry : params.entrySet()) {
            signSource.append(entry.getKey()).append('=').append(entry.getValue()).append('&');
        }
        signSource.append("key=").append(payApiKey);

        String signType = params.getOrDefault("sign_type", "MD5");
        try {
            String calculated;
            if ("HMAC-SHA256".equalsIgnoreCase(signType)) {
                javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
                mac.init(new javax.crypto.spec.SecretKeySpec(
                        payApiKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
                calculated = HexFormat.of().formatHex(
                        mac.doFinal(signSource.toString().getBytes(StandardCharsets.UTF_8)));
            } else {
                MessageDigest digest = MessageDigest.getInstance("MD5");
                calculated = HexFormat.of().formatHex(
                        digest.digest(signSource.toString().getBytes(StandardCharsets.UTF_8)));
            }
            return calculated.equalsIgnoreCase(sign);
        } catch (Exception e) {
            log.error("计算微信支付签名失败", e);
            return false;
        }
    }

    /**
     * 构造微信支付通知应答 XML。
     */
    private String buildPayReply(String returnCode, String returnMsg) {
        return """
                <xml>
                  <return_code><![CDATA[%s]]></return_code>
                  <return_msg><![CDATA[%s]]></return_msg>
                </xml>""".formatted(returnCode, returnMsg);
    }

    /**
     * 校验微信签名：将 token、timestamp、nonce 字典序排序后拼接做 SHA-1。
     */
    private boolean checkSignature(WxSignatureDTO wxSignatureDTO) {
        if (token == null || token.isBlank()) {
            log.warn("未配置 wx.token，跳过签名校验");
            return true;
        }

        String signature = wxSignatureDTO == null ? null : wxSignatureDTO.getSignature();
        String timestamp = wxSignatureDTO == null ? null : wxSignatureDTO.getTimestamp();
        String nonce = wxSignatureDTO == null ? null : wxSignatureDTO.getNonce();
        if (signature == null || timestamp == null || nonce == null) {
            return false;
        }

        String[] parts = {token, timestamp, nonce};
        Arrays.sort(parts);

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(String.join("", parts).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).equalsIgnoreCase(signature);
        } catch (Exception e) {
            log.error("计算微信签名失败", e);
            return false;
        }
    }

    /**
     * 解析微信推送的 XML 消息，禁用外部实体防止 XXE。
     */
    private Document parseXml(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private String textOf(Document document, String tagName) {
        NodeList nodes = document.getElementsByTagName(tagName);
        return nodes.getLength() > 0 ? nodes.item(0).getTextContent() : "";
    }

    /**
     * 构造文本回复 XML，收发方互换。
     */
    private String buildTextReply(String toUser, String fromUser, String content) {
        return """
                <xml>
                  <ToUserName><![CDATA[%s]]></ToUserName>
                  <FromUserName><![CDATA[%s]]></FromUserName>
                  <CreateTime>%d</CreateTime>
                  <MsgType><![CDATA[text]]></MsgType>
                  <Content><![CDATA[%s]]></Content>
                </xml>""".formatted(toUser, fromUser, System.currentTimeMillis() / 1000, content);
    }
}