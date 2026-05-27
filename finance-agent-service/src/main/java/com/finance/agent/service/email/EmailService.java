package com.finance.agent.service.email;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.File;
import java.util.List;

/**
 * 邮件发送服务
 *
 * 支持发送HTML格式邮件、附件等
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.from:${spring.mail.username:}}")
    private String fromAddress;

    /**
     * 发送简单HTML邮件
     *
     * @param to      收件人
     * @param subject 主题
     * @param content HTML内容
     * @return 是否成功
     */
    public boolean sendHtmlEmail(String to, String subject, String content) {
        return sendHtmlEmail(to, subject, content, null);
    }

    /**
     * 发送带附件的HTML邮件
     *
     * @param to          收件人
     * @param subject     主题
     * @param content     HTML内容
     * @param attachments 附件列表
     * @return 是否成功
     */
    public boolean sendHtmlEmail(String to, String subject, String content, List<File> attachments) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            // 设置发件人
            if (fromAddress != null && !fromAddress.isEmpty()) {
                helper.setFrom(fromAddress);
            }

            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(content, true); // true表示HTML格式

            // 添加附件
            if (attachments != null && !attachments.isEmpty()) {
                for (File file : attachments) {
                    if (file != null && file.exists()) {
                        helper.addAttachment(file.getName(), file);
                    }
                }
            }

            mailSender.send(message);
            log.info("邮件发送成功: from={}, to={}, subject={}", fromAddress, to, subject);
            return true;

        } catch (MessagingException e) {
            log.error("邮件发送失败: to={}, subject={}, error={}", to, subject, e.getMessage(), e);
            return false;
        } catch (Exception e) {
            log.error("邮件发送异常: to={}, subject={}, error={}", to, subject, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 异步发送HTML邮件
     *
     * @param to      收件人
     * @param subject 主题
     * @param content HTML内容
     */
    @Async
    public void sendHtmlEmailAsync(String to, String subject, String content) {
        sendHtmlEmail(to, subject, content);
    }

    /**
     * 异步发送带附件的HTML邮件
     *
     * @param to          收件人
     * @param subject     主题
     * @param content     HTML内容
     * @param attachments 附件列表
     */
    @Async
    public void sendHtmlEmailAsync(String to, String subject, String content, List<File> attachments) {
        sendHtmlEmail(to, subject, content, attachments);
    }

    /**
     * 批量发送邮件
     *
     * @param recipients 收件人列表
     * @param subject    主题
     * @param content    HTML内容
     * @return 成功发送数量
     */
    public int sendBatchEmail(List<String> recipients, String subject, String content) {
        int successCount = 0;
        for (String to : recipients) {
            if (sendHtmlEmail(to, subject, content)) {
                successCount++;
            }
        }
        log.info("批量邮件发送完成: 总数={}, 成功={}", recipients.size(), successCount);
        return successCount;
    }
}
