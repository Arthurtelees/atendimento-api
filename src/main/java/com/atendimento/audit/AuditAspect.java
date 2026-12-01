package com.atendimento.audit;

import java.lang.reflect.Method;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.Ordered;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

import com.atendimento.domain.AuditLog;
import com.atendimento.exception.ApiException;
import com.atendimento.security.CurrentUser;
import com.atendimento.security.CurrentUserProvider;
import com.atendimento.service.AuditLogService;

/**
 * Executa por fora da transação: SUCCESS só é gravado após o commit e falhas no commit
 * (ex.: lock otimista) são registradas como FAILURE.
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

    private final AuditLogService auditLogs;
    private final CurrentUserProvider currentUser;
    private final Clock clock;
    private final ExpressionParser parser = new SpelExpressionParser();
    private final ParameterNameDiscoverer parameterNames = new DefaultParameterNameDiscoverer();
    private final Map<String, Expression> expressionCache = new ConcurrentHashMap<>();

    public AuditAspect(AuditLogService auditLogs, CurrentUserProvider currentUser, Clock clock) {
        this.auditLogs = auditLogs;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Around("@annotation(audit)")
    public Object around(ProceedingJoinPoint pjp, Audit audit) throws Throwable {
        try {
            Object result = pjp.proceed();
            record(pjp, audit, result, AuditLog.Outcome.SUCCESS, null);
            return result;
        } catch (Throwable ex) {
            record(pjp, audit, null, AuditLog.Outcome.FAILURE, errorCode(ex));
            throw ex;
        }
    }

    private void record(ProceedingJoinPoint pjp, Audit audit, Object result, AuditLog.Outcome outcome,
            String errorCode) {
        try {
            CurrentUser actor = currentUser.current().orElse(null);
            SimpleEvaluationContext ctx = context(pjp, result);
            AuditLog entry = new AuditLog(clock.instant(),
                    actor == null ? null : actor.id(),
                    actor == null ? null : actor.role(),
                    audit.action(),
                    evaluate(audit.resourceId(), ctx),
                    outcome,
                    errorCode,
                    evaluate(audit.details(), ctx));
            auditLogs.record(entry);
        } catch (RuntimeException e) {
            // a auditoria nunca altera o resultado nem mascara a exceção original
            log.error("Falha ao registrar auditoria de {} ({}): {}", audit.action(), outcome, e.toString());
        }
    }

    private SimpleEvaluationContext context(ProceedingJoinPoint pjp, Object result) {
        SimpleEvaluationContext ctx = SimpleEvaluationContext.forReadOnlyDataBinding().withInstanceMethods().build();
        Method method = ((MethodSignature) pjp.getSignature()).getMethod();
        String[] names = parameterNames.getParameterNames(method);
        Object[] args = pjp.getArgs();
        if (names != null) {
            for (int i = 0; i < names.length; i++) {
                ctx.setVariable(names[i], args[i]);
            }
        }
        ctx.setVariable("result", result);
        return ctx;
    }

    private String evaluate(String expression, SimpleEvaluationContext ctx) {
        if (expression.isBlank()) {
            return null;
        }
        try {
            Object value = expressionCache.computeIfAbsent(expression, parser::parseExpression).getValue(ctx);
            return value == null ? null : String.valueOf(value);
        } catch (RuntimeException e) {
            log.warn("Expressão de auditoria inválida '{}': {}", expression, e.getMessage());
            return null;
        }
    }

    private static String errorCode(Throwable ex) {
        if (ex instanceof ApiException api) {
            return api.getCode();
        }
        if (ex instanceof AuthenticationException) {
            return "UNAUTHORIZED";
        }
        if (ex instanceof OptimisticLockingFailureException) {
            return "CONCURRENT_MODIFICATION";
        }
        return ex.getClass().getSimpleName();
    }
}
