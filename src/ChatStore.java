import javax.microedition.rms.RecordStore;
import javax.microedition.rms.RecordEnumeration;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.Vector;

public class ChatStore {
    private static final String RS = "aichat_db";
    private static final int VERSION = 3;
    private static final int MAGIC = 0x41494331; // AIC1

    public Vector loadMessages() {
        Vector msgs = new Vector();
        RecordStore rs = null;
        RecordEnumeration en = null;
        try {
            rs = RecordStore.openRecordStore(RS, true);
            if (rs.getNumRecords() == 0) {
                return msgs;
            }
            en = rs.enumerateRecords(null, null, false);
            if (en.hasNextElement()) {
                int recId = en.nextRecordId();
                byte[] data = rs.getRecord(recId);
                if (data == null || data.length == 0) return msgs;
                DataInputStream dis = new DataInputStream(new ByteArrayInputStream(data));
                try {
                    int a = dis.readInt();
                    if (a == MAGIC) {
                        int ver = dis.readInt();
                        if (ver == VERSION) {
                            readV3(dis, msgs);
                        } else {
                            // unknown version
                            msgs.removeAllElements();
                        }
                    } else if (a == 2) {
                        // v2: version was already read as a
                        readV2(dis, msgs);
                    } else {
                        // possibly v1 where first int was count
                        readV1(a, dis, msgs);
                    }
                } catch (Exception e) {
                    // keep what we parsed
                } finally {
                    try { dis.close(); } catch (Exception ignored) {}
                }
            }
        } catch (Exception e) {
            // return empty/corrupt-safe
        } finally {
            if (en != null) try { en.destroy(); } catch (Exception ignored) {}
            if (rs != null) try { rs.closeRecordStore(); } catch (Exception ignored) {}
        }
        trimToLimits(msgs);
        return msgs;
    }

    private void readV3(DataInputStream dis, Vector msgs) throws Exception {
        int count = dis.readInt();
        if (count < 0) count = 0;
        if (count > 200) count = 200;
        for (int i = 0; i < count; i++) {
            ChatMessage m = new ChatMessage();
            m.role = clamp(dis.readInt(), 0, 2);
            m.text = safeText(dis.readUTF());
            m.time = dis.readLong();
            m.status = clamp(dis.readInt(), 0, 3);
            if (m.status == ChatMessage.STATUS_SENDING) m.status = ChatMessage.STATUS_FAILED;
            if (m.text.length() > 0) msgs.addElement(m);
        }
    }

    private void readV2(DataInputStream dis, Vector msgs) throws Exception {
        int count = dis.readInt();
        if (count < 0) count = 0;
        if (count > 200) count = 200;
        for (int i = 0; i < count; i++) {
            ChatMessage m = new ChatMessage();
            m.role = clamp(dis.readInt(), 0, 2);
            m.text = safeText(dis.readUTF());
            m.time = dis.readLong();
            m.status = clamp(dis.readInt(), 0, 3);
            if (m.status == ChatMessage.STATUS_SENDING) m.status = ChatMessage.STATUS_FAILED;
            if (m.text.length() > 0) msgs.addElement(m);
        }
    }

    private void readV1(int count, DataInputStream dis, Vector msgs) throws Exception {
        if (count < 0 || count > 200) {
            msgs.removeAllElements();
            return;
        }
        for (int i = 0; i < count; i++) {
            ChatMessage m = new ChatMessage();
            m.role = clamp(dis.readInt(), 0, 2);
            m.text = safeText(dis.readUTF());
            m.time = dis.readLong();
            m.status = ChatMessage.STATUS_NONE;
            if (m.text.length() > 0) msgs.addElement(m);
        }
    }

    public void saveMessages(Vector msgs) {
        RecordStore rs = null;
        try {
            trimToLimits(msgs);
            rs = RecordStore.openRecordStore(RS, true);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DataOutputStream dos = new DataOutputStream(baos);
            int count = msgs == null ? 0 : msgs.size();
            dos.writeInt(MAGIC);
            dos.writeInt(VERSION);
            dos.writeInt(count);
            for (int i = 0; i < count; i++) {
                ChatMessage m = (ChatMessage) msgs.elementAt(i);
                dos.writeInt(clamp(m.role, 0, 2));
                dos.writeUTF(safeText(m.text));
                dos.writeLong(m.time);
                int st = m.status;
                if (st == ChatMessage.STATUS_SENDING) st = ChatMessage.STATUS_FAILED;
                dos.writeInt(clamp(st, 0, 3));
            }
            dos.flush();
            byte[] data = baos.toByteArray();
            try { dos.close(); } catch (Exception ignored) {}
            try { baos.close(); } catch (Exception ignored) {}

            RecordEnumeration en = rs.enumerateRecords(null, null, false);
            if (en.hasNextElement()) {
                int recId = en.nextRecordId();
                rs.setRecord(recId, data, 0, data.length);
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

    public void clear() {
        try {
            RecordStore.deleteRecordStore(RS);
        } catch (Exception e) {
            // ignore
        }
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(RS, true);
        } catch (Exception e) {
        } finally {
            if (rs != null) try { rs.closeRecordStore(); } catch (Exception ignored) {}
        }
    }

    private static void trimToLimits(Vector msgs) {
        if (msgs == null) return;
        int maxMsgs = AppConfig.MAX_HISTORY * 2;
        while (msgs.size() > maxMsgs) {
            msgs.removeElementAt(0);
        }
        int total = 0;
        for (int i = 0; i < msgs.size(); i++) {
            ChatMessage m = (ChatMessage) msgs.elementAt(i);
            if (m == null) { msgs.removeElementAt(i); i--; continue; }
            if (m.text == null) m.text = "";
            if (m.text.length() > AppConfig.MAX_REPLY_CHARS) {
                m.text = m.text.substring(0, AppConfig.MAX_REPLY_CHARS);
            }
            total += m.text.length();
        }
        while (total > AppConfig.MAX_TOTAL_CHARS && msgs.size() > 1) {
            ChatMessage m = (ChatMessage) msgs.elementAt(0);
            total -= (m.text == null ? 0 : m.text.length());
            msgs.removeElementAt(0);
        }
    }

    private static String safeText(String s) {
        if (s == null) return "";
        if (s.length() > AppConfig.MAX_REPLY_CHARS) {
            return s.substring(0, AppConfig.MAX_REPLY_CHARS);
        }
        return s;
    }

    private static int clamp(int v, int min, int max) {
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }
}
