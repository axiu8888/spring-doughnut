package com.benefitj.spring.influxdb;

import com.benefitj.core.CatchUtils;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/**
 * Utils for time related methods.
 *
 * <p>存储：写入 precision 用 {@link #toTimePrecision(TimeUnit)}（纳秒为 {@code n}）。
 * 查询：HTTP {@code epoch} 用 {@link #toQueryEpoch(TimeUnit)}（纳秒为 {@code ns}）。
 *
 * @author stefan.majer [at] gmail.com
 */
public enum InfluxTimeUtil {
  INSTANCE;

  private static final long NANOS_PER_SECOND = 1_000_000_000L;
  private static final long NANOS_PER_MILLI = 1_000_000L;

  private static final ThreadLocal<SimpleDateFormat> FORMATTER_MILLIS = new ThreadLocal<SimpleDateFormat>() {
    @Override
    protected SimpleDateFormat initialValue() {
      SimpleDateFormat dateDF = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
      dateDF.setTimeZone(TimeZone.getTimeZone("UTC"));
      return dateDF;
    }
  };

  private static final EnumSet<TimeUnit> ALLOWED_TIMEUNITS = EnumSet.of(
      TimeUnit.HOURS,
      TimeUnit.MINUTES,
      TimeUnit.SECONDS,
      TimeUnit.MILLISECONDS,
      TimeUnit.MICROSECONDS,
      TimeUnit.NANOSECONDS);

  /** @deprecated 仅保留兼容；解析已改用 {@link Instant#parse(CharSequence)} */
  @Deprecated
  public static final int TIME_IN_SECOND_LENGTH = 20;

  /**
   * Convert from a TimeUnit to a influxDB <b>write</b> precision String.
   *
   * @param t the TimeUnit
   * @return the String representation (n / u / ms / s / m / h).
   */
  public static String toTimePrecision(final TimeUnit t) {
    switch (t) {
      case HOURS:
        return "h";
      case MINUTES:
        return "m";
      case SECONDS:
        return "s";
      case MILLISECONDS:
        return "ms";
      case MICROSECONDS:
        return "u";
      case NANOSECONDS:
        return "n";
      default:
        throw new IllegalArgumentException("time precision must be one of:" + ALLOWED_TIMEUNITS);
    }
  }

  /**
   * Convert from a TimeUnit to InfluxDB <b>query</b> {@code epoch} parameter.
   * 注意：查询纳秒是 {@code ns}，与写入 precision 的 {@code n} 不同。
   */
  public static String toQueryEpoch(final TimeUnit t) {
    switch (t) {
      case HOURS:
        return "h";
      case MINUTES:
        return "m";
      case SECONDS:
        return "s";
      case MILLISECONDS:
        return "ms";
      case MICROSECONDS:
        return "u";
      case NANOSECONDS:
        return "ns";
      default:
        throw new IllegalArgumentException("query epoch must be one of:" + ALLOWED_TIMEUNITS);
    }
  }

  /**
   * convert a unix epoch time to timestamp used by influxdb.
   *
   * @param time timestamp to use, in unix epoch <b>milliseconds</b>
   * @return influxdb compatible date-tome string
   */
  public static String toInfluxDBTimeFormat(final long time) {
    return FORMATTER_MILLIS.get().format(time);
  }

  /**
   * 毫秒 epoch → Influx UTC 字符串。
   */
  public static String toInfluxDBTimeFormatMillis(final long epochMillis) {
    return toInfluxDBTimeFormat(epochMillis);
  }

  /**
   * 纳秒 epoch → Influx UTC 字符串（按毫秒格式化，亚毫秒在字符串里不可见，仅便于拼 WHERE）。
   */
  public static String toInfluxDBTimeFormatNanos(final long epochNanos) {
    return toInfluxDBTimeFormat(nanosToMillis(epochNanos));
  }

  /**
   * convert an influxdb timestamp to unix epoch milliseconds.
   * <p>也兼容纯数字：视为 Influx <b>纳秒</b> epoch，再转毫秒。
   */
  public static long fromInfluxDBTimeFormat(final String time) {
    return fromInfluxDBTime(time, TimeUnit.MILLISECONDS);
  }

  /**
   * 将 Influx 返回的 time 解析为 epoch <b>纳秒</b>。
   * 要完整纳秒请查询时使用 {@code epoch=ns}。
   */
  public static long fromInfluxDBTimeFormatNanos(final String time) {
    return fromInfluxDBTime(time, TimeUnit.NANOSECONDS);
  }

  /**
   * Instant → epoch 纳秒。
   */
  public static long toEpochNanos(final Instant instant) {
    return Math.addExact(
        Math.multiplyExact(instant.getEpochSecond(), NANOS_PER_SECOND),
        instant.getNano());
  }

  /**
   * epoch 纳秒 → 毫秒（向 0 截断，与历史 {@code / 1_000_000} 一致）。
   */
  public static long nanosToMillis(final long epochNanos) {
    return epochNanos / NANOS_PER_MILLI;
  }

  /**
   * epoch 毫秒 → 纳秒。
   */
  public static long millisToNanos(final long epochMillis) {
    return Math.multiplyExact(epochMillis, NANOS_PER_MILLI);
  }

  /**
   * 将 Influx JSON 中的 time 字段（Number 或 String）转为 epoch 纳秒。
   * Number 一律视为 <b>纳秒</b>（与 {@code epoch=ns} / 库内精度一致）。
   */
  public static long toEpochNanos(final Object raw) {
    if (raw == null) {
      throw new IllegalArgumentException("time is null");
    }
    if (raw instanceof Number) {
      return ((Number) raw).longValue();
    }
    return parseToEpochNanos(String.valueOf(raw));
  }

  /**
   * 按目标 {@link TimeUnit}，把 Influx 原始 time 转成该单位的 epoch。
   * Number 视为纳秒；字符串按 RFC3339 或纳秒数字串解析。
   */
  public static long fromInfluxDBTime(final Object raw, final TimeUnit unit) {
    if (unit == null) {
      throw new IllegalArgumentException("unit is null");
    }
    long nanos = toEpochNanos(raw);
    if (unit == TimeUnit.NANOSECONDS) {
      return nanos;
    }
    return unit.convert(nanos, TimeUnit.NANOSECONDS);
  }

  private static long parseToEpochNanos(final String time) {
    if (time == null || time.isEmpty()) {
      throw new IllegalArgumentException("time is empty");
    }
    // 纯数字：历史语义为纳秒
    if (time.indexOf('-') < 0 && time.indexOf(':') < 0) {
      Long parsed = CatchUtils.ignore(() -> Long.parseLong(time));
      if (parsed != null) {
        return parsed;
      }
      return new BigDecimal(time).longValue();
    }
    try {
      return toEpochNanos(Instant.parse(time));
    } catch (DateTimeParseException e) {
      try {
        return toEpochNanos(OffsetDateTime.parse(time).toInstant());
      } catch (DateTimeParseException e2) {
        throw new RuntimeException("unexpected date format: " + time, e);
      }
    }
  }

}
