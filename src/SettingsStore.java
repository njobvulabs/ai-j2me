import javax.microedition.rms.RecordStore;
import javax.microedition.rms.RecordEnumeration;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;

public class SettingsStore {
    public static final int THEME_NIGHT = 1;

    public static final int FONT_SMALL = 0;
    public static final int FONT_MEDIUM = 1;

    private static final String RS = "aichat_cfg";
    private static final int VERSION = 2;

    public int theme = THEME_NIGHT;
    public int fontSize = FONT_SMALL;
    public String apiUrl = AppConfig.DEFAULT_API_URL;
    public String apiKey = AppConfig.DEFAULT_API_KEY;
    public String model = AppConfig.DEFAULT_MODEL;
    public String systemPrompt = AppConfig.DEFAULT_SYSTEM_PROMPT;

    public void load() {
        RecordStore rs = null;
        RecordEnumeration en = null;
        try {
            rs = RecordStore.openRecordStore(RS, true);
            if (rs.getNumRecords() == 0) {
                save();
                return;
            }
            en = rs.enumerateRecords(null, null, false);
            if (en.hasNextElement()) {
                int id = en.nextRecordId();
                byte[] data = rs.getRecord(id);
                DataInputStream dis = new DataInputStream(new ByteArrayInputStream(data));
                try {
                    int ver = dis.readInt();
                    if (ver != VERSION) {
                        // unknown version: keep defaults but do not crash
                        safeClose(dis);
                    } else {
                        theme = clamp(dis.readInt(), 0, 2);
                        fontSize = clamp(dis.readInt(), 0, 1);
                        apiUrl = sanitize(dis.readUTF(), AppConfig.DEFAULT_API_URL, AppConfig.MAX_URL_CHARS);
                        apiKey = sanitize(dis.readUTF(), AppConfig.DEFAULT_API_KEY, 200);
                        model = sanitize(dis.readUTF(), AppConfig.DEFAULT_MODEL, AppConfig.MAX_MODEL_CHARS);
                        systemPrompt = sanitize(dis.readUTF(), AppConfig.DEFAULT_SYSTEM_PROMPT, AppConfig.MAX_PROMPT_CHARS);
                        safeClose(dis);
                    }
                } catch (Exception e) {
                    safeClose(dis);
                    // keep defaults
                }
            }
        } catch (Exception e) {
            // keep defaults
        } finally {
            if (en != null) try { en.destroy(); } catch (Exception ignored) {}
            if (rs != null) try { rs.closeRecordStore(); } catch (Exception ignored) {}
        }
        normalize();
    }

    public void save() {
        normalize();
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(RS, true);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream dos = new DataOutputStream(baos);
            dos.writeInt(VERSION);
            dos.writeInt(theme);
            dos.writeInt(fontSize);
            dos.writeUTF(apiUrl);
            dos.writeUTF(apiKey);
            dos.writeUTF(model);
            dos.writeUTF(systemPrompt);
            dos.flush();
            byte[] data = baos.toByteArray();
            try { dos.close(); } catch (Exception ignored) {}
            try { baos.close(); } catch (Exception ignored) {}

            RecordEnumeration en = rs.enumerateRecords(null, null, false);
            if (en.hasNextElement()) {
                int id = en.nextRecordId();
                rs.setRecord(id, data, 0, data.length);
                while (en.hasNextElement()) {
                    int extra = en.nextRecordId();
                    try { rs.deleteRecord(extra); } catch (Exception ignored) {}
                }
            } else {
                rs.addRecord(data, 0, data.length);
            }
            try { en.destroy(); } catch (Exception ignored) {}
        } catch (Exception e) {
            // ignore
        } finally {
            if (rs != null) try { rs.closeRecordStore(); } catch (Exception ignored) {}
        }
    }

    public void resetDefaults() {
        theme = THEME_NIGHT;
        fontSize = FONT_SMALL;
        apiUrl = AppConfig.DEFAULT_API_URL;
        apiKey = AppConfig.DEFAULT_API_KEY;
        model = AppConfig.DEFAULT_MODEL;
        systemPrompt = AppConfig.DEFAULT_SYSTEM_PROMPT;
        save();
    }

    private void normalize() {
        theme = THEME_NIGHT;
        fontSize = clamp(fontSize, 0, 1);
        apiUrl = sanitize(apiUrl, AppConfig.DEFAULT_API_URL, AppConfig.MAX_URL_CHARS);
        apiKey = sanitize(apiKey, AppConfig.DEFAULT_API_KEY, 200);
        model = sanitize(model, AppConfig.DEFAULT_MODEL, AppConfig.MAX_MODEL_CHARS);
        systemPrompt = sanitize(systemPrompt, AppConfig.DEFAULT_SYSTEM_PROMPT, AppConfig.MAX_PROMPT_CHARS);
        if (apiUrl.length() == 0) apiUrl = AppConfig.DEFAULT_API_URL;
        if (model.length() == 0) model = AppConfig.DEFAULT_MODEL;
    }

    private static String sanitize(String s, String def, int max) {
        if (s == null) s = def == null ? "" : def;
        s = s.trim();
        if (s.length() > max) s = s.substring(0, max);
        return s;
    }

    private static int clamp(int v, int min, int max) {
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }

    private static void safeClose(DataInputStream dis) {
        try { dis.close(); } catch (Exception ignored) {}
    }
}
