package com.harlamis.aop;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Slf4j
public class ExecutionTimeAspect {

    @Around("@annotation(com.harlamis.aop.LogExecutionTime)")
    public Object measure(ProceedingJoinPoint joinPoint) throws Throwable {
        var startingTime = System.nanoTime();
        try {
            return joinPoint.proceed();
        } finally {
            var endingTime = System.nanoTime();
            log.info("{}took {} ns", joinPoint.getSignature().toString(), endingTime - startingTime);
        }
    }
}
