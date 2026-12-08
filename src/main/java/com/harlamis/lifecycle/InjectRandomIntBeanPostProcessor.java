package com.harlamis.lifecycle;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class InjectRandomIntBeanPostProcessor implements BeanPostProcessor {
    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        Class<?> type = bean.getClass();
        for (Field field : type.getDeclaredFields()) {
            InjectRandomInt a = field.getAnnotation(InjectRandomInt.class);
            if (a != null) {
                try {
                    field.setAccessible(true);
                    field.set(bean, ThreadLocalRandom.current().nextInt(a.min(), a.max() + 1) + 1);
                } catch (IllegalAccessException e) {
                    throw new RuntimeException(e);
                }
            }
        }
        return bean;
    }
}
