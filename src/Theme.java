public class Theme {
    public static final int NIGHT = 1;

    public int id;
    public int bg;
    public int bg2;
    public int surface;
    public int surfaceAlt;
    public int text;
    public int textMuted;
    public int accent;
    public int accentText;
    public int headerBg;
    public int headerText;
    public int border;
    public int highlight;
    public int highlightText;
    public int danger;
    public int userBubble;
    public int userBubbleBorder;
    public int botBubble;
    public int botBubbleBorder;
    public int userText;
    public int botText;
    public int statusWarn;

    public static Theme forId(int id) {
        Theme t = new Theme();
        t.id = NIGHT;
        t.bg = 0x111111;
        t.bg2 = 0x171717;
        t.surface = 0x1B1B1B;
        t.surfaceAlt = 0x242424;
        t.text = 0xF0F0F0;
        t.textMuted = 0xB8B8B8;
        t.accent = 0x6FA8DC;
        t.accentText = 0x111111;
        t.headerBg = 0x2A2A2A;
        t.headerText = 0xFFFFFF;
        t.border = 0x333333;
        t.highlight = 0x3A6EA5;
        t.highlightText = 0xFFFFFF;
        t.danger = 0xFF7A7A;
        t.userBubble = 0x2F5F86;
        t.userBubbleBorder = 0x4A86B5;
        t.botBubble = 0x1E1E1E;
        t.botBubbleBorder = 0x3A3A3A;
        t.userText = 0xFFFFFF;
        t.botText = 0xF0F0F0;
        t.statusWarn = 0xF0B35A;
        return t;
    }

    public static String nameForId(int id) {
        return "Night";
    }
}
