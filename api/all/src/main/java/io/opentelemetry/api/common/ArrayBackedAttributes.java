/*
 * Copyright The OpenTelemetry Authors
 * SPDX-License-Identifier: Apache-2.0
 */

package io.opentelemetry.api.common;

import io.opentelemetry.api.internal.ImmutableKeyValuePairs;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

@Immutable
final class ArrayBackedAttributes extends ImmutableKeyValuePairs<AttributeKey<?>, Object>
    implements Attributes {

  // Preserve the small-set and early-key fast path before using binary search for larger sets.
  private static final int LINEAR_SEARCH_PREFIX_SIZE = 4;

  // We only compare the key name, not type, when constructing, to allow deduping keys with the
  // same name but different type.
  private static final Comparator<AttributeKey<?>> KEY_COMPARATOR_FOR_CONSTRUCTION =
      Comparator.comparing(AttributeKey::getKey);

  static final Attributes EMPTY = Attributes.builder().build();

  private ArrayBackedAttributes(Object[] data, Comparator<AttributeKey<?>> keyComparator) {
    super(data, keyComparator);
  }

  /**
   * Only use this constructor if you can guarantee that the data has been de-duped, sorted by key
   * and contains no null values or null/empty keys.
   *
   * @param data the raw data
   */
  ArrayBackedAttributes(Object[] data) {
    super(data);
  }

  @Override
  public AttributesBuilder toBuilder() {
    return new ArrayBackedAttributesBuilder(new ArrayList<>(data()));
  }

  @SuppressWarnings("unchecked") // safe cast: values are stored internally keyed by AttributeKey<T>
  @Override
  @Nullable
  public <T> T get(AttributeKey<T> key) {
    if (key == null) {
      return null;
    }
    Object[] data = getData();
    int size = data.length / 2;
    int prefixSize = Math.min(size, LINEAR_SEARCH_PREFIX_SIZE);
    if (key.getType() != AttributeType.VALUE) {
      for (int i = 0; i < prefixSize; i++) {
        int keyIndex = i * 2;
        if (key.equals(data[keyIndex])) {
          return (T) data[keyIndex + 1];
        }
      }
      if (size <= LINEAR_SEARCH_PREFIX_SIZE && !isArrayType(key.getType())) {
        return null;
      }
    }
    int keyIndex = findKeyIndex(key.getKey(), data, prefixSize);
    if (keyIndex < 0) {
      return null;
    }
    AttributeKey<?> storedKey = (AttributeKey<?>) data[keyIndex];
    Object storedValue = data[keyIndex + 1];
    if (key.getType() == AttributeType.VALUE) {
      return (T) asValue(storedKey.getType(), storedValue);
    }
    if (key.equals(storedKey)) {
      return (T) storedValue;
    }
    // Check if we're looking for an array type but have a VALUE with empty array
    if (isArrayType(key.getType())
        && storedKey.getType() == AttributeType.VALUE
        && isEmptyArray((Value<?>) storedValue)) {
      return (T) Collections.emptyList();
    }
    return null;
  }

  private static boolean isArrayType(AttributeType type) {
    return type == AttributeType.STRING_ARRAY
        || type == AttributeType.LONG_ARRAY
        || type == AttributeType.DOUBLE_ARRAY
        || type == AttributeType.BOOLEAN_ARRAY;
  }

  private static boolean isEmptyArray(Value<?> value) {
    if (value.getType() != ValueType.ARRAY) {
      return false;
    }
    @SuppressWarnings("unchecked")
    List<Value<?>> arrayValues = (List<Value<?>>) value.getValue();
    return arrayValues.isEmpty();
  }

  private static int findKeyIndex(String keyName, Object[] data, int prefixSize) {
    for (int i = 0; i < prefixSize; i++) {
      int keyIndex = i * 2;
      if (keyName.equals(((AttributeKey<?>) data[keyIndex]).getKey())) {
        return keyIndex;
      }
    }

    int low = prefixSize;
    int high = data.length / 2 - 1;
    while (low <= high) {
      int middle = (low + high) >>> 1;
      int keyIndex = middle * 2;
      int comparison = keyName.compareTo(((AttributeKey<?>) data[keyIndex]).getKey());
      if (comparison < 0) {
        high = middle - 1;
      } else if (comparison > 0) {
        low = middle + 1;
      } else {
        return keyIndex;
      }
    }
    return -1;
  }

  @SuppressWarnings("unchecked")
  @Nullable
  private static Value<?> asValue(AttributeType type, Object value) {
    switch (type) {
      case STRING:
        return Value.of((String) value);
      case LONG:
        return Value.of((Long) value);
      case DOUBLE:
        return Value.of((Double) value);
      case BOOLEAN:
        return Value.of((Boolean) value);
      case STRING_ARRAY:
        List<String> stringList = (List<String>) value;
        Value<?>[] stringValues = new Value<?>[stringList.size()];
        for (int i = 0; i < stringList.size(); i++) {
          stringValues[i] = Value.of(stringList.get(i));
        }
        return Value.of(stringValues);
      case LONG_ARRAY:
        List<Long> longList = (List<Long>) value;
        Value<?>[] longValues = new Value<?>[longList.size()];
        for (int i = 0; i < longList.size(); i++) {
          longValues[i] = Value.of(longList.get(i));
        }
        return Value.of(longValues);
      case DOUBLE_ARRAY:
        List<Double> doubleList = (List<Double>) value;
        Value<?>[] doubleValues = new Value<?>[doubleList.size()];
        for (int i = 0; i < doubleList.size(); i++) {
          doubleValues[i] = Value.of(doubleList.get(i));
        }
        return Value.of(doubleValues);
      case BOOLEAN_ARRAY:
        List<Boolean> booleanList = (List<Boolean>) value;
        Value<?>[] booleanValues = new Value<?>[booleanList.size()];
        for (int i = 0; i < booleanList.size(); i++) {
          booleanValues[i] = Value.of(booleanList.get(i));
        }
        return Value.of(booleanValues);
      case VALUE:
        // Already a Value
        return (Value<?>) value;
    }
    // Should not reach here
    return null;
  }

  static Attributes sortAndFilterToAttributes(Object... data) {
    // null out any empty keys or keys with null values
    // so they will then be removed by the sortAndFilter method.
    for (int i = 0; i < data.length; i += 2) {
      AttributeKey<?> key = (AttributeKey<?>) data[i];
      if (key != null && key.getKey().isEmpty()) {
        data[i] = null;
      }
    }
    return new ArrayBackedAttributes(data, KEY_COMPARATOR_FOR_CONSTRUCTION);
  }
}
