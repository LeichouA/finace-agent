package com.finance.agent.core.auth.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.auth.model.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 审计日志服务
 *
 * 记录所有敏感操作的审计日志
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditLogService {

    private final ObjectMapper objectMapper;

    /**
     * 日志缓冲队列（异步写入）
     */
    private final ConcurrentLinkedQueue<AuditLog> logQueue = new ConcurrentLinkedQueue<>();

    /**
     * 审计敏感操作
     */
    @Around("@annotation(auditable)")
    public Object auditOperation(ProceedingJoinPoint joinPoint, Auditable auditable) throws Throwable {
        // 构建审计日志
        AuditLog.AuditLogBuilder logBuilder = AuditLog.builder()
                .logId(UUID.randomUUID().toString())
                .operationType(auditable.value())
                .operationTime(LocalDateTime.now());



        // 记录请求参数
        try {
            logBuilder.requestParams(objectMapper.writeValueAsString(joinPoint.getArgs()));
        } catch (Exception e) {
            logBuilder.requestParams("无法序列化参数");
        }

        // 记录目标信息
        logBuilder.targetType(joinPoint.getTarget().getClass().getSimpleName());
        logBuilder.description(auditable.description());

        long startTime = System.currentTimeMillis();

        try {
            // 执行方法
            Object result = joinPoint.proceed();

            // 记录成功
            logBuilder.status(AuditLog.OperationStatus.SUCCESS);
            logBuilder.durationMs(System.currentTimeMillis() - startTime);

            // 记录响应结果
            try {
                logBuilder.responseResult(objectMapper.writeValueAsString(result));
            } catch (Exception e) {
                logBuilder.responseResult("无法序列化结果");
            }

            // 提取金额（如果有）
            extractAmount(logBuilder, joinPoint.getArgs(), result);

            return result;

        } catch (Throwable e) {
            // 记录失败
            logBuilder.status(AuditLog.OperationStatus.FAILURE);
            logBuilder.durationMs(System.currentTimeMillis() - startTime);
            logBuilder.errorMessage(e.getMessage());

            throw e;

        } finally {
            // 异步保存日志
            saveLogAsync(logBuilder.build());
        }
    }

    /**
     * 手动记录审计日志
     */
    public void log(AuditLog.OperationType operationType, String description,
                    String targetType, String targetId, Object params, Object result) {
        AuditLog.AuditLogBuilder logBuilder = AuditLog.builder()
                .logId(UUID.randomUUID().toString())
                .operationType(operationType)
                .description(description)
                .targetType(targetType)
                .targetId(targetId)
                .operationTime(LocalDateTime.now())
                .status(AuditLog.OperationStatus.SUCCESS);



        try {
            logBuilder.requestParams(objectMapper.writeValueAsString(params));
            logBuilder.responseResult(objectMapper.writeValueAsString(result));
        } catch (Exception e) {
            log.warn("序列化审计日志失败", e);
        }

        saveLogAsync(logBuilder.build());
    }

    /**
     * 记录敏感数据访问
     */
    public void logDataAccess(String userId, String dataType, String dataId, String action) {
        AuditLog auditLog = AuditLog.builder()
                .logId(UUID.randomUUID().toString())
                .userId(userId)
                .operationType(AuditLog.OperationType.DATA_QUERY)
                .targetType(dataType)
                .targetId(dataId)
                .description(String.format("访问%s数据: %s", dataType, action))
                .operationTime(LocalDateTime.now())
                .status(AuditLog.OperationStatus.SUCCESS)
                .build();

        saveLogAsync(auditLog);
    }

    /**
     * 记录金额操作
     */
    public void logAmountOperation(String userId, AuditLog.OperationType operationType,
                                   java.math.BigDecimal amount, String description) {
        AuditLog auditLog = AuditLog.builder()
                .logId(UUID.randomUUID().toString())
                .userId(userId)
                .operationType(operationType)
                .amount(amount)
                .description(description)
                .operationTime(LocalDateTime.now())
                .status(AuditLog.OperationStatus.SUCCESS)
                .build();

        saveLogAsync(auditLog);
    }

    /**
     * 异步保存日志
     */
    @Async
    public void saveLogAsync(AuditLog auditLog) {
        // 添加到队列
        logQueue.offer(auditLog);

        // 实际应写入数据库或日志文件
        log.info("[AuditLog] {} | {} | {} | {} | {}ms",
                auditLog.getUserId(),
                auditLog.getOperationType().getLabel(),
                auditLog.getDescription(),
                auditLog.getStatus().getLabel(),
                auditLog.getDurationMs() != null ? auditLog.getDurationMs() : 0);

        // TODO: 批量写入数据库
        // auditLogRepository.save(auditLog);
    }

    /**
     * 获取待处理的日志数量
     */
    public int getPendingLogCount() {
        return logQueue.size();
    }

    /**
     * 批量获取并清空日志队列
     */
    public java.util.List<AuditLog> drainLogs() {
        java.util.List<AuditLog> logs = new java.util.ArrayList<>();
        AuditLog log;
        while ((log = logQueue.poll()) != null) {
            logs.add(log);
        }
        return logs;
    }

    /**
     * 提取金额
     */
    private void extractAmount(AuditLog.AuditLogBuilder logBuilder, Object[] args, Object result) {
        // 从结果中提取金额
        if (result instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> resultMap = (Map<String, Object>) result;
            Object amount = resultMap.get("amount");
            if (amount == null) {
                amount = resultMap.get("debitTotal");
            }
            if (amount == null) {
                amount = resultMap.get("totalAmount");
            }
            if (amount instanceof java.math.BigDecimal) {
                logBuilder.amount((java.math.BigDecimal) amount);
            } else if (amount instanceof Number) {
                logBuilder.amount(new java.math.BigDecimal(amount.toString()));
            }
        }
    }
}
