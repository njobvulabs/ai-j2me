import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.util.Vector;
import javax.microedition.io.Connector;
import javax.microedition.io.HttpConnection;

public class HttpChatClient implements Runnable {
    public interface Listener {
        void onSuccess(String reply);
        void onError(String message);
    }

    private final String userText;
    private final Vector history;
    private final SettingsStore settings;
    private final Listener listener;
    private volatile boolean cancelled;
    private volatile HttpConnection conn;
    private volatile InputStream is;
    private volatile OutputStream os;

    public HttpChatClient(String userText, Vector history, SettingsStore settings, Listener listener) {
        this.userText = userText;
        this.history = history;
        this.settings = settings;
        this.listener = listener;
        this.cancelled = false;
    }

    public void cancel() {
        cancelled = true;
        closeAll();
    }

    public void start() {
        Thread t = new Thread(this);
        t.start();
    }

    public void run() {
        int attempts = 0;
        int maxAttempts = AppConfig.MAX_RETRIES + 1;
        while (attempts < maxAttempts && !cancelled) {
            attempts++;
            try {
                String result = doRequestOnce();
                if (cancelled) return;
                if (result == null) {
                    // should not happen
                    fail("Empty response.");
                    return;
                }
                if (result.startsWith("OK:")) {
                    String reply = result.substring(3).trim();
                    if (reply.length() == 0) {
                        fail("No reply from server.");
                        return;
                    }
                    if (reply.length() > AppConfig.MAX_REPLY_CHARS) {
                        reply = reply.substring(0, AppConfig.MAX_REPLY_CHARS) + "...";
                    }
                    if (!cancelled && listener != null) listener.onSuccess(reply);
                    return;
                } else if (result.startsWith("ERR:")) {
                    String msg = result.substring(4);
                    // retry on transient markers
                    if (attempts < maxAttempts && isTransient(msg)) {
                        sleepQuiet(1200);
                        continue;
                    }
                    fail(mapErrorMessage(msg));
                    return;
                } else {
                    fail("Unexpected response.");
                    return;
                }
            } catch (SecurityException se) {
                fail("Network not allowed by phone.");
                return;
            } catch (IOException ioe) {
                if (cancelled) return;
                if (attempts < maxAttempts) {
                    sleepQuiet(1200);
                    continue;
                }
                fail(mapIOException(ioe));
                return;
            } catch (Throwable t) {
                if (cancelled) return;
                fail("Error: " + t.getClass().getName());
                return;
            } finally {
                closeAll();
            }
        }
        if (!cancelled) fail("Network error. Please try again.");
    }

    private String doRequestOnce() throws IOException {
        String url = settings != null ? settings.apiUrl : AppConfig.DEFAULT_API_URL;
        if (url == null || url.trim().length() == 0) url = AppConfig.DEFAULT_API_URL;
        url = url.trim();

        Watchdog wd = new Watchdog(AppConfig.READ_TIMEOUT_MS);
        wd.start();

        try {
            String payload = buildPayload();
            conn = (HttpConnection) Connector.open(url);
            conn.setRequestMethod(HttpConnection.POST);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "NjobvuAI-J2ME/1.0");
            conn.setRequestProperty("Connection", "close");
            String key = settings != null ? settings.apiKey : AppConfig.DEFAULT_API_KEY;
            if (key != null && key.trim().length() > 0) {
                conn.setRequestProperty("Authorization", "Bearer " + key.trim());
            }
            byte[] bytes = payload.getBytes("UTF-8");
            conn.setRequestProperty("Content-Length", String.valueOf(bytes.length));

            os = conn.openOutputStream();
            os.write(bytes);
            os.flush();

            int code = conn.getResponseCode();
            try {
                is = conn.openInputStream();
            } catch (IOException ioe) {
                is = null;
            }
            String body = readAll(is);
            if (cancelled) return "ERR:Cancelled";

            if (code < 200 || code >= 300) {
                String err = JsonUtil.extractErrorMessage(body);
                if (err == null || err.length() == 0) err = "HTTP " + code;
                else err = "HTTP " + code + ": " + err;
                // attach code for retry logic
                if (code == 429) return "ERR:RATE:" + err;
                if (code >= 500) return "ERR:SERVER:" + err;
                if (code == 401 || code == 403) return "ERR:AUTH:" + err;
                if (code == 400) return "ERR:BAD:" + err;
                return "ERR:" + err;
            }

            if (body == null || body.trim().length() == 0) {
                return "ERR:EMPTY:Empty server response.";
            }
            String reply = JsonUtil.extractAssistantContent(body);
            if (reply == null || reply.trim().length() == 0) {
                String err = JsonUtil.extractErrorMessage(body);
                if (err != null && err.length() > 0) {
                    return "ERR:" + err;
                }
                // non-json or unexpected
                if (body.indexOf('{') < 0 && body.indexOf('[') < 0) {
                    return "ERR:BAD:Server returned non-JSON response.";
                }
                return "ERR:No reply from server.";
            }
            return "OK:" + reply;
        } finally {
            wd.cancel();
        }
    }

    private boolean isTransient(String msg) {
        if (msg == null) return false;
        return msg.startsWith("RATE:") || msg.startsWith("SERVER:") || msg.startsWith("EMPTY:");
    }

    private String mapErrorMessage(String msg) {
        if (msg == null || msg.length() == 0) return "Network error.";
        if (msg.startsWith("Cancelled")) return "Cancelled.";
        if (msg.startsWith("RATE:")) return "Server busy (rate limit). Try again.";
        if (msg.startsWith("SERVER:")) return "Server error. Try again later.";
        if (msg.startsWith("AUTH:")) return "API auth error. Check settings.";
        if (msg.startsWith("BAD:")) {
            String m = msg.substring(4);
            if (m.indexOf("non-JSON") >= 0) return "Server returned invalid response.";
            return "Request error. Check API URL/model.";
        }
        if (msg.startsWith("HTTP ")) return msg;
        return msg;
    }

    private String mapIOException(IOException ioe) {
        String msg = ioe.getMessage();
        if (msg == null) msg = "";
        String lower = msg.toLowerCase();
        if (lower.indexOf("certificate") >= 0 || lower.indexOf("security") >= 0 || lower.indexOf("ssl") >= 0 || lower.indexOf("tls") >= 0) {
            return "HTTPS/TLS not supported on this phone. Use an HTTP API URL.";
        }
        if (lower.indexOf("timed out") >= 0 || lower.indexOf("timeout") >= 0) {
            return "Connection timed out. Check signal/APN.";
        }
        if (lower.indexOf("unresolved") >= 0 || lower.indexOf("dns") >= 0 || lower.indexOf("host") >= 0) {
            return "Cannot reach server. Check APN or URL.";
        }
        if (lower.indexOf("refused") >= 0) {
            return "Connection refused. Check API URL.";
        }
        return "Network error. Check signal or APN.";
    }

    private void fail(String msg) {
        if (!cancelled && listener != null) listener.onError(msg);
    }

    private void sleepQuiet(long ms) {
        try { Thread.sleep(ms); } catch (Exception ignored) {}
    }

    private synchronized void closeAll() {
        try { if (is != null) is.close(); } catch (Exception ignored) {}
        try { if (os != null) os.close(); } catch (Exception ignored) {}
        try { if (conn != null) conn.close(); } catch (Exception ignored) {}
        is = null;
        os = null;
        conn = null;
    }

    private String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        StringBuffer sb = new StringBuffer();
        byte[] buf = new byte[512];
        int n;
        int total = 0;
        int max = 16384;
        while ((n = in.read(buf)) != -1) {
            if (n > 0) {
                for (int i = 0; i < n && total < max; i++) {
                    sb.append((char) (buf[i] & 0xFF));
                    total++;
                }
                if (total >= max) break;
            }
        }
        return decodeUtf8(sb);
    }

    private String decodeUtf8(StringBuffer latinBuf) {
        byte[] bytes = new byte[latinBuf.length()];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) latinBuf.charAt(i);
        }
        try {
            return new String(bytes, "UTF-8");
        } catch (Exception e) {
            return new String(bytes);
        }
    }

    private String buildPayload() {
        String model = settings != null ? settings.model : AppConfig.DEFAULT_MODEL;
        String systemPrompt = settings != null ? settings.systemPrompt : AppConfig.DEFAULT_SYSTEM_PROMPT;
        if (model == null || model.trim().length() == 0) model = AppConfig.DEFAULT_MODEL;
        if (systemPrompt == null) systemPrompt = "";

        StringBuffer sb = new StringBuffer();
        sb.append('{');
        sb.append("\"model\":\"").append(JsonUtil.escape(trimTo(model, AppConfig.MAX_MODEL_CHARS))).append("\",");
        sb.append("\"messages\":[");
        boolean first = true;

        if (systemPrompt.trim().length() > 0) {
            sb.append('{');
            sb.append("\"role\":\"system\",");
            sb.append("\"content\":\"").append(JsonUtil.escape(trimTo(systemPrompt, AppConfig.MAX_PROMPT_CHARS))).append("\"");
            sb.append('}');
            first = false;
        }

        int start = 0;
        if (history != null && history.size() > AppConfig.MAX_HISTORY) {
            start = history.size() - AppConfig.MAX_HISTORY;
        }
        if (history != null) {
            for (int i = start; i < history.size(); i++) {
                Object o = history.elementAt(i);
                if (!(o instanceof ChatMessage)) continue;
                ChatMessage m = (ChatMessage) o;
                if (m.text == null || m.text.trim().length() == 0) continue;
                if (m.status == ChatMessage.STATUS_SENDING || m.status == ChatMessage.STATUS_FAILED) continue;
                if (!first) sb.append(',');
                sb.append('{');
                sb.append("\"role\":\"").append(m.roleName()).append("\",");
                sb.append("\"content\":\"").append(JsonUtil.escape(trimTo(m.text, AppConfig.MAX_REPLY_CHARS))).append("\"");
                sb.append('}');
                first = false;
            }
        }

        if (!first) sb.append(',');
        sb.append('{');
        sb.append("\"role\":\"user\",");
        sb.append("\"content\":\"").append(JsonUtil.escape(trimTo(userText, AppConfig.MAX_INPUT_CHARS))).append("\"");
        sb.append('}');

        sb.append("],");
        sb.append("\"temperature\":0.7");
        sb.append('}');
        return sb.toString();
    }

    private static String trimTo(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return s.substring(0, max);
    }

    private class Watchdog implements Runnable {
        private final long timeoutMs;
        private boolean done;

        Watchdog(long timeoutMs) {
            this.timeoutMs = timeoutMs;
            this.done = false;
        }

        public void start() {
            Thread t = new Thread(this);
            t.start();
        }

        public synchronized void cancel() {
            done = true;
        }

        public void run() {
            try {
                Thread.sleep(timeoutMs);
            } catch (Exception ignored) {}
            boolean shouldCancel;
            synchronized (this) {
                shouldCancel = !done && !cancelled;
            }
            if (shouldCancel) {
                // do not call listener directly here; main run will handle IOException from close
                closeAll();
            }
        }
    }
}
