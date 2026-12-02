package vassaldeck;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON minimal, sans dépendance (Vassal n'embarque pas de bibliothèque JSON utilisable depuis une extension).
 * Objets → LinkedHashMap, tableaux → ArrayList, nombres → Double, le reste tel quel.
 */
final class Json {
  private Json() {
  }

  /* ------------------------------------------------------------------ */
  /*  Lecture                                                            */
  /* ------------------------------------------------------------------ */
  static Object parse(String s) {
    final Parser p = new Parser(s);
    p.ws();
    final Object v = p.value(0);
    p.ws();
    if (p.i != s.length()) throw new IllegalArgumentException("JSON : caractères en trop");
    return v;
  }

  private static final class Parser {
    final String s;
    int i;

    Parser(String s) {
      this.s = s;
    }

    void ws() {
      while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    Object value(int depth) {
      if (depth > 64) throw new IllegalArgumentException("JSON trop profond");
      ws();
      if (i >= s.length()) throw new IllegalArgumentException("JSON incomplet");
      final char c = s.charAt(i);
      switch (c) {
        case '{': return object(depth);
        case '[': return array(depth);
        case '"': return string();
        case 't': expect("true"); return Boolean.TRUE;
        case 'f': expect("false"); return Boolean.FALSE;
        case 'n': expect("null"); return null;
        default: return number();
      }
    }

    void expect(String w) {
      if (!s.startsWith(w, i)) throw new IllegalArgumentException("JSON invalide à " + i);
      i += w.length();
    }

    Map<String, Object> object(int depth) {
      final Map<String, Object> m = new LinkedHashMap<>();
      i++;
      ws();
      if (i < s.length() && s.charAt(i) == '}') {
        i++;
        return m;
      }
      while (true) {
        ws();
        final String k = string();
        ws();
        if (i >= s.length() || s.charAt(i) != ':') throw new IllegalArgumentException("JSON : « : » attendu");
        i++;
        m.put(k, value(depth + 1));
        ws();
        if (i >= s.length()) throw new IllegalArgumentException("JSON incomplet");
        final char c = s.charAt(i++);
        if (c == '}') return m;
        if (c != ',') throw new IllegalArgumentException("JSON : « , » attendu");
      }
    }

    List<Object> array(int depth) {
      final List<Object> l = new ArrayList<>();
      i++;
      ws();
      if (i < s.length() && s.charAt(i) == ']') {
        i++;
        return l;
      }
      while (true) {
        l.add(value(depth + 1));
        ws();
        if (i >= s.length()) throw new IllegalArgumentException("JSON incomplet");
        final char c = s.charAt(i++);
        if (c == ']') return l;
        if (c != ',') throw new IllegalArgumentException("JSON : « , » attendu");
      }
    }

    String string() {
      if (i >= s.length() || s.charAt(i) != '"') throw new IllegalArgumentException("JSON : chaîne attendue");
      i++;
      final StringBuilder b = new StringBuilder();
      while (i < s.length()) {
        final char c = s.charAt(i++);
        if (c == '"') return b.toString();
        if (c == '\\') {
          if (i >= s.length()) break;
          final char e = s.charAt(i++);
          switch (e) {
            case 'n': b.append('\n'); break;
            case 't': b.append('\t'); break;
            case 'r': b.append('\r'); break;
            case 'b': b.append('\b'); break;
            case 'f': b.append('\f'); break;
            case 'u':
              if (i + 4 > s.length()) throw new IllegalArgumentException("JSON : \\u incomplet");
              b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
              i += 4;
              break;
            default: b.append(e);
          }
        }
        else b.append(c);
      }
      throw new IllegalArgumentException("JSON : chaîne non terminée");
    }

    Double number() {
      final int start = i;
      while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
      if (start == i) throw new IllegalArgumentException("JSON invalide à " + i);
      return Double.valueOf(s.substring(start, i));
    }
  }

  /* ------------------------------------------------------------------ */
  /*  Écriture                                                           */
  /* ------------------------------------------------------------------ */
  static String write(Object v) {
    final StringBuilder b = new StringBuilder();
    write(b, v);
    return b.toString();
  }

  @SuppressWarnings("unchecked")
  private static void write(StringBuilder b, Object v) {
    if (v == null) b.append("null");
    else if (v instanceof String) quote(b, (String) v);
    else if (v instanceof Boolean) b.append(v);
    else if (v instanceof Double || v instanceof Float) {
      final double d = ((Number) v).doubleValue();
      if (Double.isNaN(d) || Double.isInfinite(d)) b.append("null");
      else if (d == Math.rint(d) && Math.abs(d) < 1e15) b.append((long) d);
      else b.append(d);
    }
    else if (v instanceof Number) b.append(v);
    else if (v instanceof Map) {
      b.append('{');
      boolean first = true;
      for (final Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) {
        if (!first) b.append(',');
        first = false;
        quote(b, e.getKey());
        b.append(':');
        write(b, e.getValue());
      }
      b.append('}');
    }
    else if (v instanceof Iterable) {
      b.append('[');
      boolean first = true;
      for (final Object o : (Iterable<Object>) v) {
        if (!first) b.append(',');
        first = false;
        write(b, o);
      }
      b.append(']');
    }
    else quote(b, String.valueOf(v));
  }

  private static void quote(StringBuilder b, String s) {
    b.append('"');
    for (int k = 0; k < s.length(); k++) {
      final char c = s.charAt(k);
      switch (c) {
        case '"': b.append("\\\""); break;
        case '\\': b.append("\\\\"); break;
        case '\n': b.append("\\n"); break;
        case '\r': b.append("\\r"); break;
        case '\t': b.append("\\t"); break;
        default:
          if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
          else b.append(c);
      }
    }
    b.append('"');
  }

  /* ------------------------------------------------------------------ */
  /*  Aides de lecture                                                   */
  /* ------------------------------------------------------------------ */
  static Map<String, Object> obj(Object... kv) {
    final Map<String, Object> m = new LinkedHashMap<>();
    for (int k = 0; k + 1 < kv.length; k += 2) m.put((String) kv[k], kv[k + 1]);
    return m;
  }

  @SuppressWarnings("unchecked")
  static Map<String, Object> map(Object o) {
    return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
  }

  @SuppressWarnings("unchecked")
  static List<Object> list(Object o) {
    return o instanceof List ? (List<Object>) o : new ArrayList<>();
  }

  static String str(Map<String, Object> m, String k, String def) {
    final Object o = m.get(k);
    if (o == null) return def;
    if (o instanceof Double) {
      final double d = (Double) o;
      return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
    final String s = String.valueOf(o);
    return s.isEmpty() ? def : s;
  }

  static double num(Map<String, Object> m, String k, double def) {
    final Object o = m.get(k);
    if (o instanceof Number) return ((Number) o).doubleValue();
    if (o instanceof String) {
      try {
        return Double.parseDouble(((String) o).trim().replace(',', '.'));
      }
      catch (NumberFormatException e) {
        return def;
      }
    }
    return def;
  }

  static boolean bool(Map<String, Object> m, String k, boolean def) {
    final Object o = m.get(k);
    return o instanceof Boolean ? (Boolean) o : def;
  }
}
