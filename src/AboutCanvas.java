import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Font;

public class AboutCanvas extends Canvas {
    private final AiChatMidlet app;
    private int scrollY = 0;
    private int totalHeight = 0;

    public AboutCanvas(AiChatMidlet app) {
        this.app = app;
        setFullScreenMode(true);
    }

    public void refresh() {
        scrollY = 0;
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
        int top = headerH + 6;
        int bottom = h - footerH - 6;
        int x = 8;
        int ww = w - 16;

        Font bf = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_SMALL);
        Font f = app.getBodyFont();
        Font sf = app.getSmallFont();

        int y = top - scrollY;
        y = drawBlock(g, "Njobvu AI", bf, t.text, x, y, ww, top, bottom);
        y = drawBlock(g, "A modern AI chat app for Tecno T455.", f, t.textMuted, x, y, ww, top, bottom);
        y += 4;
        y = drawBlock(g, "Developed by Alfred Njobvu", bf, t.accent, x, y, ww, top, bottom);
        y += 8;

        y = drawBlock(g, "Keys", bf, t.text, x, y, ww, top, bottom);
        y = drawBlock(g, "Up/Down: Scroll chat", f, t.textMuted, x, y, ww, top, bottom);
        y = drawBlock(g, "Fire / Left: Open menu", f, t.textMuted, x, y, ww, top, bottom);
        y = drawBlock(g, "Right: Back / Exit", f, t.textMuted, x, y, ww, top, bottom);
        y = drawBlock(g, "1: Send (in menu)", f, t.textMuted, x, y, ww, top, bottom);
        y = drawBlock(g, "2: New chat (in menu)", f, t.textMuted, x, y, ww, top, bottom);
        y += 8;

        y = drawBlock(g, "Features", bf, t.text, x, y, ww, top, bottom);
        y = drawBlock(g, "- HTTP AI chat (apiaifree default)", f, t.textMuted, x, y, ww, top, bottom);
        y = drawBlock(g, "- Local chat history (RMS)", f, t.textMuted, x, y, ww, top, bottom);
        y = drawBlock(g, "- Night theme, font and API settings", f, t.textMuted, x, y, ww, top, bottom);
        y = drawBlock(g, "- Auto retry and safer networking", f, t.textMuted, x, y, ww, top, bottom);

        totalHeight = (y - (top - scrollY)) + 8;
        drawScrollbar(g, w, top, bottom - top, t);
    }

    private int drawHeader(Graphics g, int w, Theme t) {
        int hh = 28;
        g.setColor(t.headerBg);
        g.fillRect(0, 0, w, hh);
        g.setColor(t.border);
        g.drawLine(0, hh - 1, w, hh - 1);
        g.setFont(Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_SMALL));
        g.setColor(t.headerText);
        g.drawString("About / Help", 8, 7, Graphics.TOP | Graphics.LEFT);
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
        g.drawString("Back", w - 4, y + 3, Graphics.TOP | Graphics.RIGHT);
        g.drawString("Scroll", 4, y + 3, Graphics.TOP | Graphics.LEFT);
        return fh;
    }

    private int drawBlock(Graphics g, String text, Font font, int color, int x, int y, int w, int top, int bottom) {
        g.setFont(font);
        g.setColor(color);
        int lineH = font.getHeight();
        if (text == null) return y + lineH;
        int start = 0;
        int len = text.length();
        if (len == 0) return y + lineH;
        while (start < len) {
            int end = len;
            while (end > start && font.stringWidth(text.substring(start, end)) > w) {
                int space = text.lastIndexOf(' ', end - 1);
                if (space > start) end = space;
                else end--;
            }
            if (end <= start) end = Math.min(start + 1, len);
            String part = text.substring(start, end).trim();
            if (y + lineH >= top && y <= bottom) {
                g.drawString(part, x, y, Graphics.TOP | Graphics.LEFT);
            }
            y += lineH;
            start = end;
            while (start < len && text.charAt(start) == ' ') start++;
        }
        return y;
    }

    private void drawScrollbar(Graphics g, int w, int top, int areaH, Theme t) {
        if (totalHeight <= areaH || areaH <= 10) return;
        int trackX = w - 3;
        int thumbH = Math.max(8, areaH * areaH / totalHeight);
        int maxScroll = Math.max(1, totalHeight - areaH);
        if (scrollY > maxScroll) scrollY = maxScroll;
        int thumbY = top + (areaH - thumbH) * scrollY / maxScroll;
        g.setColor(t.border);
        g.fillRect(trackX, top, 2, areaH);
        g.setColor(t.accent);
        g.fillRect(trackX, thumbY, 2, thumbH);
    }

    protected void keyPressed(int keyCode) {
        int action = getAction(keyCode);
        int step = Math.max(10, app.getBodyFont().getHeight());
        if (action == UP) {
            scrollY -= step;
        } else if (action == DOWN) {
            scrollY += step;
        } else if (isRightSoft(keyCode) || isLeftSoft(keyCode) || action == FIRE) {
            app.showChat();
            return;
        }
        int areaH = getHeight() - 28 - 18 - 12;
        int maxScroll = Math.max(0, totalHeight - areaH);
        if (scrollY < 0) scrollY = 0;
        if (scrollY > maxScroll) scrollY = maxScroll;
        repaint();
    }

    protected void keyRepeated(int keyCode) {
        keyPressed(keyCode);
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
