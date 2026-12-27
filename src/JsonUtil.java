public class JsonUtil {

    public static String escape(String s) {
        if (s == null) return "";
        StringBuffer sb = new StringBuffer();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') sb.append("\\\\");
            else if (c == '"') sb.append("\\\"");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else if (c < 32) sb.append(' ');
            else sb.append(c);
        }
        return sb.toString();
    }

    public static String unescape(String s) {
        if (s == null) return "";
        StringBuffer sb = new StringBuffer();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(i + 1);
                if (n == 'n') { sb.append('\n'); i++; }
                else if (n == 'r') { sb.append('\r'); i++; }
                else if (n == 't') { sb.append('\t'); i++; }
                else if (n == '"') { sb.append('"'); i++; }
                else if (n == '\\') { sb.append('\\'); i++; }
                else if (n == '/') { sb.append('/'); i++; }
                else if (n == 'u' && i + 5 < s.length()) {
                    int v = hex4(s, i + 2);
                    if (v >= 0) { sb.append((char) v); i += 5; }
                    else { sb.append(n); i++; }
                } else {
                    sb.append(n);
                    i++;
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static int hex4(String s, int pos) {
        int v = 0;
        for (int i = 0; i < 4; i++) {
            char c = s.charAt(pos + i);
            int d;
            if (c >= '0' && c <= '9') d = c - '0';
            else if (c >= 'a' && c <= 'f') d = 10 + (c - 'a');
            else if (c >= 'A' && c <= 'F') d = 10 + (c - 'A');
            else return -1;
            v = (v << 4) | d;
        }
        return v;
    }

    public static String extractStringField(String json, String field) {
        if (json == null || field == null) return null;
        String needle = "\"" + field + "\"";
        int pos = 0;
        while (pos < json.length()) {
            int idx = json.indexOf(needle, pos);
            if (idx < 0) return null;
            int colon = json.indexOf(':', idx + needle.length());
            if (colon < 0) return null;
            int i = colon + 1;
            while (i < json.length()) {
                char c = json.charAt(i);
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') { i++; continue; }
                break;
            }
            if (i >= json.length()) return null;
            if (json.charAt(i) == '"') {
                return readJsonString(json, i);
            }
            if (json.charAt(i) == 'n') {
                // null
                if (json.startsWith("null", i)) return null;
            }
            // skip non-string value and keep searching (e.g. nested object "message")
            pos = idx + needle.length();
        }
        return null;
    }

    public static String extractAssistantContent(String json) {
        if (json == null) return null;
        // Prefer the content inside choices[0].message.content
        String marker = "\"message\"";
        int m = json.indexOf(marker);
        int start = 0;
        if (m >= 0) start = m;
        String needle = "\"content\"";
        int idx = json.indexOf(needle, start);
        if (idx < 0) idx = json.indexOf(needle, 0);
        if (idx < 0) return null;
        int colon = json.indexOf(':', idx + needle.length());
        if (colon < 0) return null;
        int i = colon + 1;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') { i++; continue; }
            break;
        }
        if (i >= json.length()) return null;
        if (json.charAt(i) == '"') {
            return readJsonString(json, i);
        }
        return null;
    }

    private static String readJsonString(String json, int quotePos) {
        StringBuffer sb = new StringBuffer();
        int i = quotePos + 1;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '"') {
                return unescape(sb.toString());
            }
            if (c == '\\' && i + 1 < json.length()) {
                char n = json.charAt(i + 1);
                // keep escapes for unescape()
                sb.append(c);
                sb.append(n);
                if (n == 'u' && i + 5 < json.length()) {
                    sb.append(json.charAt(i + 2));
                    sb.append(json.charAt(i + 3));
                    sb.append(json.charAt(i + 4));
                    sb.append(json.charAt(i + 5));
                    i += 6;
                    continue;
                }
                i += 2;
                continue;
            }
            sb.append(c);
            i++;
        }
        return unescape(sb.toString());
    }

    public static String extractErrorMessage(String json) {
        if (json == null) return null;
        // try "error": { "message": "..." } or "error":"..."
        int e = json.indexOf("\"error\"");
        if (e < 0) return null;
        int colon = json.indexOf(':', e);
        if (colon < 0) return null;
        int i = colon + 1;
        while (i < json.length() && (json.charAt(i) == ' ' || json.charAt(i) == '\n' || json.charAt(i) == '\r' || json.charAt(i) == '\t')) i++;
        if (i >= json.length()) return null;
        if (json.charAt(i) == '"') {
            return readJsonString(json, i);
        }
        if (json.charAt(i) == '{') {
            String msg = extractStringField(json.substring(e), "message");
            if (msg != null && msg.length() > 0) return msg;
        }
        return null;
    }
}
