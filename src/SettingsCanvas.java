import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;

public class SettingsCanvas extends Canvas {
    private final AiChatMidlet app;
    private int selected = 0;
    private final String[] labels = new String[] {
        "Font size",
        "API URL",
        "Model",
        "System prompt",
        "Reset defaults"
    };

    public SettingsCanvas(AiChatMidlet app) {
        this.app = app;
        setFullScreenMode(true);
    }

    public void refresh() {
        repaint();
    }

    protected void paint(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        Theme t = app.getTheme();
        g.setColor(t.bg);
        g.fillRect(0, 0, w, h);

        int headerH = drawHeader(g, w, t);
        int footerH = drawFooter(g, w, h, t);

        Font labelFont = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, app.getBodyFont().getSize());
        Font valueFont = app.getBodyFont();
        int rowH = labelFont.getHeight() + valueFont.getHeight() + 10;
        if (rowH < 28) rowH = 28;

        int y = headerH + 6;
        int x = 6;
        int rw = w - 12;
        for (int i = 0; i < labels.length; i++) {
            boolean sel = (i == selected);
            g.setColor(sel ? t.highlight : t.surface);
            g.fillRoundRect(x, y, rw, rowH, 10, 10);
            g.setColor(sel ? t.accent : t.border);
            g.drawRoundRect(x, y, rw, rowH, 10, 10);

            g.setFont(labelFont);
            g.setColor(sel ? t.highlightText : t.text);
            g.drawString(labels[i], x + 8, y + 4, Graphics.TOP | Graphics.LEFT);

            g.setFont(valueFont);
            g.setColor(sel ? t.highlightText : t.textMuted);
            String val = valueFor(i);
            val = fit(val, valueFont, rw - 20);
            g.drawString(val, x + 8, y + 4 + labelFont.getHeight() + 1, Graphics.TOP | Graphics.LEFT);

            if (i == 0) {
                g.setColor(sel ? t.highlightText : t.accent);
                String hint = "< >";
                g.drawString(hint, x + rw - 6, y + 4 + labelFont.getHeight() + 1, Graphics.TOP | Graphics.RIGHT);
            } else if (i >= 1 && i <= 3) {
                g.setColor(sel ? t.highlightText : t.accent);
                g.drawString("Edit", x + rw - 6, y + 4, Graphics.TOP | Graphics.RIGHT);
            }

            y += rowH + 4;
            if (y > h - footerH - rowH) break;
        }
    }

    private int drawHeader(Graphics g, int w, Theme t) {
        int hh = 30;
        g.setColor(t.headerBg);
        g.fillRect(0, 0, w, hh);
        g.setColor(t.border);
        g.drawLine(0, hh - 1, w, hh - 1);
        g.setFont(Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_SMALL));
        g.setColor(t.headerText);
        g.drawString("Settings", 8, 6, Graphics.TOP | Graphics.LEFT);
        g.setFont(app.getSmallFont());
        g.setColor(t.textMuted);
        g.drawString("Night theme (only)", 8, 18, Graphics.TOP | Graphics.LEFT);
        return hh;
    }

    private int drawFooter(Graphics g, int w, int h, Theme t) {
        int fh = 18;
        int y = h - fh;
        g.setColor(t.headerBg);
        g.fillRect(0, y, w, fh);
        g.setColor(t.border);
        g.drawLine(0, y, w, y);
        g.setFont(app.getSmallFont());
        g.setColor(t.textMuted);
        g.drawString("Select", 4, y + 3, Graphics.TOP | Graphics.LEFT);
        g.drawString("Back", w - 4, y + 3, Graphics.TOP | Graphics.RIGHT);
        return fh;
    }

    private String valueFor(int idx) {
        SettingsStore s = app.getSettings();
        switch (idx) {
            case 0: return s.fontSize == SettingsStore.FONT_SMALL ? "Small" : "Medium";
            case 1: return s.apiUrl;
            case 2: return s.model;
            case 3: return s.systemPrompt;
            case 4: return "Restore AppConfig defaults";
            default: return "";
        }
    }

    protected void keyPressed(int keyCode) {
        int action = getAction(keyCode);
        if (action == UP) {
            selected--;
            if (selected < 0) selected = labels.length - 1;
            repaint();
            return;
        }
        if (action == DOWN) {
            selected++;
            if (selected >= labels.length) selected = 0;
            repaint();
            return;
        }
        if (action == LEFT) {
            change(-1);
            return;
        }
        if (action == RIGHT) {
            change(1);
            return;
        }
        if (action == FIRE || isLeftSoft(keyCode)) {
            activate();
            return;
        }
        if (isRightSoft(keyCode)) {
            app.saveSettings();
            app.showChat();
        }
    }

    private void change(int dir) {
        SettingsStore s = app.getSettings();
        if (selected == 0) {
            s.fontSize += dir;
            if (s.fontSize < 0) s.fontSize = 1;
            if (s.fontSize > 1) s.fontSize = 0;
            app.applySettings();
            app.saveSettings();
            repaint();
        }
    }

    private void activate() {
        if (selected == 0) {
            change(1);
            return;
        }
        if (selected == 1) {
            app.editSettingText("API URL", app.getSettings().apiUrl, AppConfig.MAX_URL_CHARS, AiChatMidlet.EDIT_API_URL);
            return;
        }
        if (selected == 2) {
            app.editSettingText("Model", app.getSettings().model, AppConfig.MAX_MODEL_CHARS, AiChatMidlet.EDIT_MODEL);
            return;
        }
        if (selected == 3) {
            app.editSettingText("System prompt", app.getSettings().systemPrompt, AppConfig.MAX_PROMPT_CHARS, AiChatMidlet.EDIT_PROMPT);
            return;
        }
        if (selected == 4) {
            app.confirmResetSettings();
        }
    }

    private String fit(String s, Font f, int maxW) {
        if (s == null) return "";
        if (f.stringWidth(s) <= maxW) return s;
        String ell = "...";
        int i = s.length();
        while (i > 0 && f.stringWidth(s.substring(0, i)) + f.stringWidth(ell) > maxW) i--;
        if (i <= 0) return ell;
        return s.substring(0, i) + ell;
    }

    private int getAction(int keyCode) {
        try { return getGameAction(keyCode); } catch (Exception e) { return 0; }
    }

    private boolean isLeftSoft(int keyCode) {
        if (keyCode == -6 || keyCode == -21 || keyCode == 21 || keyCode == 105 || keyCode == -202) return true;
        return false;
    }

    private boolean isRightSoft(int keyCode) {
        if (keyCode == -7 || keyCode == -22 || keyCode == 22 || keyCode == 106 || keyCode == -203) return true;
        try {
            String n = getKeyName(keyCode);
            if (n == null) return false;
            n = n.toLowerCase();
            return n.indexOf("back") >= 0 || (n.indexOf("soft") >= 0 && (n.indexOf("2") >= 0 || n.indexOf("right") >= 0));
        } catch (Exception e) {
            return false;
        }
    }
}
