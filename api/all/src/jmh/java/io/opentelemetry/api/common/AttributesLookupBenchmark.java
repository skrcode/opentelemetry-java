/*
 * Copyright The OpenTelemetry Authors
 * SPDX-License-Identifier: Apache-2.0
 */

package io.opentelemetry.api.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

/** Measures lookups in the largest default span attribute set. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 200, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 10, time = 200, timeUnit = TimeUnit.MILLISECONDS)
@Fork(2)
@State(Scope.Thread)
public class AttributesLookupBenchmark {

  private static final int ATTRIBUTE_COUNT = 128;

  private final List<AttributeKey<String>> keys = new ArrayList<>(ATTRIBUTE_COUNT);
  private final Attributes attributes;
  private final AttributeKey<String> missingKey = AttributeKey.stringKey("attribute-missing");
  private final AttributeKey<Value<?>> lastValueKey;

  public AttributesLookupBenchmark() {
    AttributesBuilder builder = Attributes.builder();
    for (int i = 0; i < ATTRIBUTE_COUNT; i++) {
      AttributeKey<String> key =
          AttributeKey.stringKey(String.format(Locale.ROOT, "attribute-%03d", i));
      keys.add(key);
      builder.put(key, "value-" + i);
    }
    attributes = builder.build();
    lastValueKey = AttributeKey.valueKey(keys.get(ATTRIBUTE_COUNT - 1).getKey());
  }

  @Benchmark
  public String getFirst() {
    return attributes.get(keys.get(0));
  }

  @Benchmark
  public String getMiddle() {
    return attributes.get(keys.get(ATTRIBUTE_COUNT / 2));
  }

  @Benchmark
  public String getLast() {
    return attributes.get(keys.get(ATTRIBUTE_COUNT - 1));
  }

  @Benchmark
  public String getMissing() {
    return attributes.get(missingKey);
  }

  @Benchmark
  public Value<?> getLastAsValue() {
    return attributes.get(lastValueKey);
  }
}
