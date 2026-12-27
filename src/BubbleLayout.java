import java.util.Vector;

public class BubbleLayout {
    public ChatMessage msg;
    public String text;
    public int role;
    public int status;
    public long time;
    public int maxTextW;
    public int fontBodyHeight;
    public int fontSmallHeight;
    public int width;
    public int height;
    public int textHeight;
    public Vector lines;
    public String meta;
    public String label;

    public boolean matches(ChatMessage m, int maxTextW, int fontBodyHeight, int fontSmallHeight) {
        if (msg != m) return false;
        if (m == null) return false;
        if (this.maxTextW != maxTextW) return false;
        if (this.fontBodyHeight != fontBodyHeight) return false;
        if (this.fontSmallHeight != fontSmallHeight) return false;
        if (role != m.role) return false;
        if (status != m.status) return false;
        if (time != m.time) return false;
        String t = m.text == null ? "" : m.text;
        if (text == null) text = "";
        if (!text.equals(t)) return false;
        return true;
    }
}
