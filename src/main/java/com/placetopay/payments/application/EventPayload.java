package com.placetopay.payments.application;

/**
 * Utility for building JSON event payloads safely.
 *
 * <p>Ensures proper escaping of string values to prevent malformed JSON
 * when event data contains special characters (newlines, quotes, tabs, etc.).
 * Used by all use cases that publish {@link com.placetopay.payments.domain.model.DomainEvent}s.
 */
final class EventPayload {

  private EventPayload() {}

  /**
   * Builds a JSON object string from alternating key-value pairs.
   *
   * <p>String values are quoted and escaped; numeric and boolean values are inserted as-is.
   *
   * @param keyValues alternating key (String) and value (String/Number/Boolean) pairs
   * @return a properly escaped JSON object string
   * @throws IllegalArgumentException if the number of arguments is odd
   */
  static String of(Object... keyValues) {
    if (keyValues.length % 2 != 0) {
      throw new IllegalArgumentException("keyValues must be pairs of key, value");
    }
    StringBuilder sb = new StringBuilder("{");
    for (int i = 0; i < keyValues.length; i += 2) {
      if (i > 0) {
        sb.append(',');
      }
      sb.append('"').append(escape((String) keyValues[i])).append("\":");
      Object value = keyValues[i + 1];
      if (value instanceof Number || value instanceof Boolean) {
        sb.append(value);
      } else {
        sb.append('"').append(escape(String.valueOf(value))).append('"');
      }
    }
    sb.append('}');
    return sb.toString();
  }

  private static String escape(String value) {
    if (value == null) {
      return "";
    }
    return value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t");
  }
}
