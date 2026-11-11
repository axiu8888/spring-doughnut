package com.benefitj.spring.influxdb;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

public class InfluxTimeUtilTest {

  private static final long EXPECT_MS = 1794300376590L;
  private static final long EXPECT_NS = 1794300376590000000L;

  @Test
  public void fromMillis_truncatesTrailingZeroInFraction() {
    Assertions.assertEquals(EXPECT_MS, InfluxTimeUtil.fromInfluxDBTimeFormat("2026-11-10T08:46:16.590Z"));
    Assertions.assertEquals(EXPECT_MS, InfluxTimeUtil.fromInfluxDBTimeFormat("2026-11-10T08:46:16.59Z"));
    Assertions.assertEquals(EXPECT_MS, InfluxTimeUtil.fromInfluxDBTimeFormat("1794300376590000000"));
  }

  @Test
  public void fromNanos_stringAndDigits() {
    Assertions.assertEquals(EXPECT_NS, InfluxTimeUtil.fromInfluxDBTimeFormatNanos("2026-11-10T08:46:16.590Z"));
    Assertions.assertEquals(EXPECT_NS, InfluxTimeUtil.fromInfluxDBTimeFormatNanos("2026-11-10T08:46:16.59Z"));
    Assertions.assertEquals(EXPECT_NS, InfluxTimeUtil.fromInfluxDBTimeFormatNanos("1794300376590000000"));
  }

  @Test
  public void fromInfluxDBTime_respectsUnit() {
    Assertions.assertEquals(EXPECT_MS,
        InfluxTimeUtil.fromInfluxDBTime("2026-11-10T08:46:16.59Z", TimeUnit.MILLISECONDS));
    Assertions.assertEquals(EXPECT_NS,
        InfluxTimeUtil.fromInfluxDBTime("2026-11-10T08:46:16.59Z", TimeUnit.NANOSECONDS));
    Assertions.assertEquals(EXPECT_NS,
        InfluxTimeUtil.fromInfluxDBTime(EXPECT_NS, TimeUnit.NANOSECONDS));
    Assertions.assertEquals(EXPECT_MS,
        InfluxTimeUtil.fromInfluxDBTime(EXPECT_NS, TimeUnit.MILLISECONDS));
  }

  @Test
  public void toQueryEpoch_nsDiffersFromWritePrecision() {
    Assertions.assertEquals("n", InfluxTimeUtil.toTimePrecision(TimeUnit.NANOSECONDS));
    Assertions.assertEquals("ns", InfluxTimeUtil.toQueryEpoch(TimeUnit.NANOSECONDS));
    Assertions.assertEquals("ms", InfluxTimeUtil.toQueryEpoch(TimeUnit.MILLISECONDS));
  }
}
