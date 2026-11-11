package com.benefitj.spring.influxdb.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.TimeUnit;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface TimeColumn {
    /**
     * 该时间字段单位；覆盖 {@link Measurement#timeUnit()}。
     * 纳秒存储/映射使用 {@link TimeUnit#NANOSECONDS}。
     */
    TimeUnit timeUnit() default TimeUnit.MILLISECONDS;
}
