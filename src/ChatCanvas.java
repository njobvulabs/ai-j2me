import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import java.util.Vector;
import java.util.Calendar;
import java.util.Date;

public class ChatCanvas extends Canvas {

    private final AiChatMidlet app;
    private Vector messages;
    private String status;

    private int scrollY;
    private int totalContentH;
    private boolean followEnd;

    private boolean menuOpen;
    private int menuIndex;
    private String[] menuItems;

    private Font fontBody;
    private Font fontSmall;
    private Font fontBold;

    private int lastScrollKey = 0;
    private int scrollRepeatCount = 0;
    private long lastScrollAt = 0;

    public ChatCanvas(AiChatMidlet app) {
        this.app = app;
        setFullScreenMode(true);
        this.messages = new Vector();
        this.status = "Ready";
        this.scrollY = 0;
        this.totalContentH = 0;
        this.followEnd = true;
        this.menuOpen = false;
        this.menuIndex = 0;
        this.menuItems = new String[] { "Send message", "New chat", "Settings", "Clear chat", "About / Help", "Exit" };
        syncFromSettings();
    }

    public void syncFromSettings() {
        fontBody = app.getBodyFont();
        fontSmall = app.getSmallFont();
        fontBold = app.getBoldFont();
    }

    public void setMessages(Vector messages) {
        this.messages = messages == null ? new Vector() : messages;
    }

    public void setStatus(String status) {
        this.status = status == null ? "" : status;
    }

    public void scrollToEnd() {
        followEnd = true;
    }

    protected void paint(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        Theme t = app.getTheme();

        g.setColor(t.bg);
        g.fillRect(0, 0, w, h);
        g.setColor(t.bg2);
        g.fillRect(0, 0, w, 28);

        int headerH = drawHeader(g, w, t);
        int footerH = drawFooter(g, w, h, t);
        int contentTop = headerH + 2;
        int contentH = h - contentTop - footerH - 2;
        if (contentH < 10) contentH = 10;

        // measure
        g.setClip(0, 0, w, h);
        totalContentH = drawMessages(g, w, contentTop, contentH, false, t);

        int maxScroll = totalContentH - contentH;
        if (maxScroll < 0) maxScroll = 0;
        if (followEnd) {
            scrollY = maxScroll;
            followEnd = false;
        }
        if (scrollY < 0) scrollY = 0;
        if (scrollY > maxScroll) scrollY = maxScroll;

        g.setColor(t.bg);
        g.fillRect(0, contentTop, w, contentH);
        g.setClip(0, contentTop, w, contentH);
        drawMessages(g, w, contentTop - scrollY, contentH + scrollY, true, t);
        g.setClip(0, 0, w, h);

        if (totalContentH > contentH) {
            drawScrollbar(g, w, contentTop, contentH, maxScroll, t);
        }

        // jump to latest hint
        if (maxScroll > 0 && scrollY < maxScroll - 8) {
            drawJumpHint(g, w, contentTop + contentH - 18, t);
        }

        if (menuOpen) {
            drawMenu(g, w, h, headerH, footerH, t);
        }
    }

    private int drawHeader(Graphics g, int w, Theme t) {
        int hh = 30;
        g.setColor(t.headerBg);
        g.fillRect(0, 0, w, hh);
        g.setColor(t.border);
        g.drawLine(0, hh - 1, w, hh - 1);

        g.setColor(app.isSending() ? t.statusWarn : t.accent);
        g.fillArc(6, 8, 8, 8, 0, 360);
        g.setColor(t.border);
        g.drawArc(6, 8, 8, 8, 0, 360);

        g.setFont(fontBold);
        g.setColor(t.headerText);
        g.drawString("Njobvu AI", 18, 4, Graphics.TOP | Graphics.LEFT);

        g.setFont(fontSmall);
        g.setColor(t.textMuted);
        String st = status;
        if (app.isSending()) {
            st = "Thinking" + dots();
        }
        st = fitText(st, fontSmall, w - 92);
        g.drawString(st, 18, 17, Graphics.TOP | Graphics.LEFT);

        String badge = fitText(app.getSettings().model, fontSmall, 64);
        int bw = fontSmall.stringWidth(badge) + 8;
        int bx = w - bw - 4;
        int by = 6;
        g.setColor(t.surfaceAlt);
        g.fillRoundRect(bx, by, bw, 14, 8, 8);
        g.setColor(t.border);
        g.drawRoundRect(bx, by, bw, 14, 8, 8);
        g.setColor(t.accent);
        g.drawString(badge, bx + 4, by + 2, Graphics.TOP | Graphics.LEFT);
        return hh;
    }

    private int drawFooter(Graphics g, int w, int h, Theme t) {
        int fh = 18;
        int y = h - fh;
        g.setColor(t.headerBg);
        g.fillRect(0, y, w, fh);
        g.setColor(t.border);
        g.drawLine(0, y, w, y);

        g.setFont(fontSmall);
        g.setColor(t.textMuted);
        String left = menuOpen ? "Select" : "Menu";
        String right = menuOpen ? "Close" : "Exit";
        g.drawString(left, 4, y + 3, Graphics.TOP | Graphics.LEFT);

        String center = app.isSending() ? "Waiting..." : "2/8 page";
        int cw = fontSmall.stringWidth(center);
        g.setColor(app.isSending() ? t.statusWarn : t.textMuted);
        g.drawString(center, (w - cw) / 2, y + 3, Graphics.TOP | Graphics.LEFT);

        g.setColor(t.textMuted);
        g.drawString(right, w - 4, y + 3, Graphics.TOP | Graphics.RIGHT);
        return fh;
    }

    private int drawMessages(Graphics g, int w, int topY, int contentH, boolean doDraw, Theme t) {
        int y = topY + 6;
        int margin = 6;
        int maxBubbleW = w - 24;
        if (maxBubbleW < 80) maxBubbleW = w - 12;

        for (int i = 0; i < messages.size(); i++) {
            Object o = messages.elementAt(i);
            if (!(o instanceof ChatMessage)) continue;
            ChatMessage m = (ChatMessage) o;
            boolean isUser = m.isUser();

            String label = isUser ? "You" : "AI";
            String text = m.text == null ? "" : m.text;
            Vector lines = wrapText(text, fontBody, maxBubbleW - 14);
            int lineH = fontBody.getHeight();
            int textH = lines.size() * lineH;
            if (textH < lineH) textH = lineH;

            String meta = formatTime(m.time);
            if (isUser) {
                if (m.status == ChatMessage.STATUS_SENDING) meta = meta + "  Sending";
                else if (m.status == ChatMessage.STATUS_SENT) meta = meta + "  Sent";
                else if (m.status == ChatMessage.STATUS_FAILED) meta = meta + "  Failed";
            }
            int metaH = fontSmall.getHeight();
            int bubbleH = textH + 16 + metaH;

            int longest = fontSmall.stringWidth(label);
            int metaW = fontSmall.stringWidth(meta);
            if (metaW > longest) longest = metaW;
            for (int li = 0; li < lines.size(); li++) {
                String ln = (String) lines.elementAt(li);
                int lw = fontBody.stringWidth(ln);
                if (lw > longest) longest = lw;
            }
            int bubbleW = longest + 16;
            if (bubbleW < 64) bubbleW = 64;
            if (bubbleW > maxBubbleW) bubbleW = maxBubbleW;

            int bx = isUser ? (w - margin - bubbleW) : margin;
            int by = y;

            if (doDraw) {
                int bubbleColor = isUser ? t.userBubble : t.botBubble;
                int borderColor = isUser ? t.userBubbleBorder : t.botBubbleBorder;
                int textColor = isUser ? t.userText : t.botText;

                g.setColor(0x0A0A0A);
                // shadow only subtle on dark themes; cheap 1px offset
                g.fillRoundRect(bx + 1, by + 1, bubbleW, bubbleH, 10, 10);

                g.setColor(bubbleColor);
                g.fillRoundRect(bx, by, bubbleW, bubbleH, 10, 10);
                g.setColor(borderColor);
                g.drawRoundRect(bx, by, bubbleW, bubbleH, 10, 10);

                g.setFont(fontSmall);
                g.setColor(isUser ? t.accent : t.accent);
                g.drawString(label, bx + 7, by + 3, Graphics.TOP | Graphics.LEFT);

                g.setFont(fontBody);
                g.setColor(textColor);
                int ty = by + 14;
                for (int li = 0; li < lines.size(); li++) {
                    String ln = (String) lines.elementAt(li);
                    g.drawString(ln, bx + 7, ty, Graphics.TOP | Graphics.LEFT);
                    ty += lineH;
                }

                g.setFont(fontSmall);
                int metaColor = t.textMuted;
                if (isUser && m.status == ChatMessage.STATUS_FAILED) metaColor = t.danger;
                else if (isUser && m.status == ChatMessage.STATUS_SENDING) metaColor = t.statusWarn;
                g.setColor(metaColor);
                g.drawString(meta, bx + 7, by + bubbleH - metaH - 3, Graphics.TOP | Graphics.LEFT);
            }

            y += bubbleH + 6;
        }

        if (app.isSending()) {
            int bw = 56;
            int bh = 24;
            int bx = margin;
            int by = y;
            if (doDraw) {
                g.setColor(t.botBubble);
                g.fillRoundRect(bx, by, bw, bh, 10, 10);
                g.setColor(t.botBubbleBorder);
                g.drawRoundRect(bx, by, bw, bh, 10, 10);
                g.setFont(fontSmall);
                g.setColor(t.textMuted);
                g.drawString("AI " + dots(), bx + 8, by + 6, Graphics.TOP | Graphics.LEFT);
            }
            y += bh + 6;
        }

        if (messages.size() == 0 && !app.isSending() && doDraw) {
            g.setFont(fontBody);
            g.setColor(t.textMuted);
            g.drawString("No messages yet.", 10, topY + 10, Graphics.TOP | Graphics.LEFT);
            g.drawString("Press Menu > Send.", 10, topY + 10 + fontBody.getHeight() + 2, Graphics.TOP | Graphics.LEFT);
        }

        int total = y - (topY + 6) + 6;
        if (total < 0) total = 0;
        return total;
    }

    private void drawJumpHint(Graphics g, int w, int y, Theme t) {
        String s = "v Latest";
        int sw = fontSmall.stringWidth(s) + 10;
        int x = w - sw - 8;
        g.setColor(t.surfaceAlt);
        g.fillRoundRect(x, y, sw, 14, 8, 8);
        g.setColor(t.accent);
        g.drawRoundRect(x, y, sw, 14, 8, 8);
        g.setFont(fontSmall);
        g.setColor(t.text);
        g.drawString(s, x + 5, y + 2, Graphics.TOP | Graphics.LEFT);
    }

    private void drawScrollbar(Graphics g, int w, int topY, int contentH, int maxScroll, Theme t) {
        int trackX = w - 3;
        int trackY = topY + 2;
        int trackH = contentH - 4;
        if (trackH < 10) return;
        g.setColor(t.border);
        g.fillRect(trackX, trackY, 2, trackH);
        int thumbH = trackH * contentH / (contentH + maxScroll);
        if (thumbH < 10) thumbH = 10;
        if (thumbH > trackH) thumbH = trackH;
        int denom = maxScroll == 0 ? 1 : maxScroll;
        int thumbY = trackY + (trackH - thumbH) * scrollY / denom;
        g.setColor(t.accent);
        g.fillRect(trackX, thumbY, 2, thumbH);
    }

    private void drawMenu(Graphics g, int w, int h, int headerH, int footerH, Theme t) {
        int boxW = w - 20;
        if (boxW > 180) boxW = 180;
        if (boxW < 140) boxW = Math.min(w - 10, 160);
        int lineH = fontBody.getHeight() + 8;
        int titleH = fontBold.getHeight() + 10;
        int boxH = titleH + (menuItems.length * lineH) + 8;
        int boxX = (w - boxW) / 2;
        int boxY = headerH + ((h - headerH - footerH - boxH) / 2);
        if (boxY < headerH + 4) boxY = headerH + 4;

        g.setColor(0x101010);
        g.fillRoundRect(boxX + 2, boxY + 2, boxW, boxH, 12, 12);
        g.setColor(t.surface);
        g.fillRoundRect(boxX, boxY, boxW, boxH, 12, 12);
        g.setColor(t.border);
        g.drawRoundRect(boxX, boxY, boxW, boxH, 12, 12);

        g.setColor(t.headerBg);
        g.fillRoundRect(boxX + 1, boxY + 1, boxW - 2, titleH, 12, 12);
        g.fillRect(boxX + 1, boxY + titleH - 5, boxW - 2, 5);
        g.setColor(t.border);
        g.drawLine(boxX + 4, boxY + titleH, boxX + boxW - 4, boxY + titleH);
        g.setFont(fontBold);
        g.setColor(t.headerText);
        g.drawString("Menu", boxX + 10, boxY + 5, Graphics.TOP | Graphics.LEFT);

        int iy = boxY + titleH + 4;
        for (int i = 0; i < menuItems.length; i++) {
            boolean sel = (i == menuIndex);
            if (sel) {
                g.setColor(t.highlight);
                g.fillRoundRect(boxX + 5, iy, boxW - 10, lineH - 2, 8, 8);
                g.setColor(t.accent);
                g.drawRoundRect(boxX + 5, iy, boxW - 10, lineH - 2, 8, 8);
            }
            g.setFont(fontBody);
            g.setColor(sel ? t.highlightText : t.text);
            g.drawString(menuItems[i], boxX + 12, iy + 3, Graphics.TOP | Graphics.LEFT);
            iy += lineH;
        }
    }

    private String dots() {
        int p = (int) ((System.currentTimeMillis() / 350) % 4);
        if (p == 0) return "";
        if (p == 1) return ".";
        if (p == 2) return "..";
        return "...";
    }

    private String formatTime(long ts) {
        if (ts <= 0) return "";
        try {
            Calendar c = Calendar.getInstance();
            c.setTime(new Date(ts));
            int hh = c.get(Calendar.HOUR_OF_DAY);
            int mm = c.get(Calendar.MINUTE);
            return two(hh) + ":" + two(mm);
        } catch (Exception e) {
            return "";
        }
    }

    private String two(int n) {
        if (n < 10) return "0" + n;
        return String.valueOf(n);
    }

    private Vector wrapText(String text, Font font, int maxW) {
        Vector lines = new Vector();
        if (text == null) {
            lines.addElement("");
            return lines;
        }
        int len = text.length();
        int start = 0;
        while (start <= len) {
            int nl = text.indexOf('\n', start);
            String para;
            if (nl == -1) {
                para = text.substring(start);
                start = len + 1;
            } else {
                para = text.substring(start, nl);
                start = nl + 1;
            }
            if (para.length() == 0) {
                lines.addElement("");
            } else {
                wrapParagraph(para, font, maxW, lines);
            }
            if (start > len) break;
        }
        if (lines.size() == 0) lines.addElement("");
        return lines;
    }

    private void wrapParagraph(String para, Font font, int maxW, Vector lines) {
        int i = 0;
        int n = para.length();
        while (i < n) {
            while (i < n && para.charAt(i) == ' ') i++;
            if (i >= n) break;
            int end = i;
            int lastSpace = -1;
            while (end < n) {
                char c = para.charAt(end);
                if (c == ' ') lastSpace = end;
                int w = font.stringWidth(para.substring(i, end + 1));
                if (w > maxW) break;
                end++;
            }
            if (end >= n) {
                lines.addElement(para.substring(i));
                break;
            }
            if (lastSpace > i) {
                lines.addElement(para.substring(i, lastSpace));
                i = lastSpace + 1;
            } else {
                if (end <= i) end = i + 1;
                lines.addElement(para.substring(i, end));
                i = end;
            }
        }
        if (lines.size() == 0) lines.addElement("");
    }

    private String fitText(String s, Font font, int maxW) {
        if (s == null) return "";
        if (font.stringWidth(s) <= maxW) return s;
        String ell = "...";
        int i = s.length();
        while (i > 0 && font.stringWidth(s.substring(0, i)) + font.stringWidth(ell) > maxW) i--;
        if (i <= 0) return "";
        return s.substring(0, i) + ell;
    }

    protected void keyPressed(int keyCode) {
        int action = getGameActionSafe(keyCode);
        if (menuOpen) {
            handleMenuKey(keyCode, action);
            return;
        }

        if (action == UP) {
            handleScrollKey(-1, false);
            return;
        }
        if (action == DOWN) {
            handleScrollKey(1, false);
            return;
        }
        if (action == LEFT) {
            pageScroll(-1);
            repaint();
            return;
        }
        if (action == RIGHT) {
            pageScroll(1);
            repaint();
            return;
        }
        if (action == FIRE) {
            openMenu();
            return;
        }
        if (isLeftSoft(keyCode)) {
            openMenu();
            return;
        }
        if (isRightSoft(keyCode)) {
            app.exitApp();
            return;
        }
        if (keyCode == KEY_NUM1) { app.openInput(); return; }
        if (keyCode == KEY_NUM2) { pageScroll(-1); repaint(); return; }
        if (keyCode == KEY_NUM8) { pageScroll(1); repaint(); return; }
        if (keyCode == KEY_NUM7) { jumpToLatest(); repaint(); return; }
        if (keyCode == KEY_NUM9) { app.retryLastIfFailed(); return; }
        if (keyCode == KEY_STAR) { scrollToTop(); repaint(); return; }
        if (keyCode == KEY_POUND) { jumpToLatest(); repaint(); return; }
        if (keyCode == KEY_NUM0) { app.cancelSending(); return; }
    }

    protected void keyRepeated(int keyCode) {
        int action = getGameActionSafe(keyCode);
        if (menuOpen) {
            if (action == UP) {
                menuIndex--;
                if (menuIndex < 0) menuIndex = menuItems.length - 1;
                repaint();
            } else if (action == DOWN) {
                menuIndex++;
                if (menuIndex >= menuItems.length) menuIndex = 0;
                repaint();
            }
            return;
        }
        if (action == UP) {
            handleScrollKey(-1, true);
        } else if (action == DOWN) {
            handleScrollKey(1, true);
        }
    }

    private void handleMenuKey(int keyCode, int action) {
        if (action == UP) {
            menuIndex--;
            if (menuIndex < 0) menuIndex = menuItems.length - 1;
            repaint();
            return;
        }
        if (action == DOWN) {
            menuIndex++;
            if (menuIndex >= menuItems.length) menuIndex = 0;
            repaint();
            return;
        }
        if (action == FIRE || isLeftSoft(keyCode)) {
            doMenuAction();
            return;
        }
        if (isRightSoft(keyCode)) {
            menuOpen = false;
            repaint();
            return;
        }
        if (keyCode == KEY_NUM1) { menuIndex = 0; doMenuAction(); return; }
        if (keyCode == KEY_NUM2) { menuIndex = 1; doMenuAction(); return; }
        if (keyCode == KEY_NUM3) { menuIndex = 2; doMenuAction(); return; }
        if (keyCode == KEY_NUM4) { menuIndex = 3; doMenuAction(); return; }
        if (keyCode == KEY_NUM5) { menuIndex = 4; doMenuAction(); return; }
        if (keyCode == KEY_NUM6) { menuIndex = 5; doMenuAction(); return; }
    }

    private void openMenu() {
        menuOpen = true;
        menuIndex = 0;
        repaint();
    }

    private void doMenuAction() {
        menuOpen = false;
        repaint();
        switch (menuIndex) {
            case 0: app.openInput(); break;
            case 1: app.confirmNewChat(); break;
            case 2: app.openSettings(); break;
            case 3: app.confirmClearChat(); break;
            case 4: app.showAbout(); break;
            case 5: app.exitApp(); break;
        }
    }

    private void handleScrollKey(int dir, boolean repeated) {
        long now = System.currentTimeMillis();
        if (!repeated || lastScrollKey != dir || (now - lastScrollAt) > 300) {
            scrollRepeatCount = 0;
        }
        lastScrollKey = dir;
        lastScrollAt = now;
        if (repeated) scrollRepeatCount++;

        int step = lineStep();
        if (repeated) {
            if (scrollRepeatCount > 8) step = lineStep() * 6;
            else if (scrollRepeatCount > 3) step = lineStep() * 3;
            else step = lineStep() * 2;
        }
        scrollBy(dir * step);
        repaint();
    }

    private int lineStep() {
        return fontBody.getHeight() + 4;
    }

    private void scrollBy(int delta) {
        scrollY += delta;
        if (scrollY < 0) scrollY = 0;
        int contentH = getHeight() - 30 - 18 - 4;
        int maxScroll = totalContentH - contentH;
        if (maxScroll < 0) maxScroll = 0;
        if (scrollY > maxScroll) scrollY = maxScroll;
        followEnd = (scrollY >= maxScroll - 2);
    }

    private void pageScroll(int dir) {
        int contentH = getHeight() - 30 - 18 - 4;
        if (contentH < 20) contentH = 20;
        int step = contentH - lineStep();
        if (step < lineStep()) step = lineStep();
        scrollBy(dir * step);
    }

    private void jumpToLatest() {
        followEnd = true;
        int contentH = getHeight() - 30 - 18 - 4;
        int maxScroll = totalContentH - contentH;
        if (maxScroll < 0) maxScroll = 0;
        scrollY = maxScroll;
    }

    private void scrollToTop() {
        followEnd = false;
        scrollY = 0;
    }

    private int getGameActionSafe(int keyCode) {
        try {
            return getGameAction(keyCode);
        } catch (Exception e) {
            return 0;
        }
    }

    private boolean isLeftSoft(int keyCode) {
        if (keyCode == -6 || keyCode == -21 || keyCode == 21 || keyCode == 105 || keyCode == -202) return true;
        String name = keyName(keyCode);
        if (name != null) {
            if (name.indexOf("soft") >= 0 && name.indexOf("1") >= 0) return true;
            if (name.indexOf("left") >= 0 && name.indexOf("soft") >= 0) return true;
        }
        return false;
    }

    private boolean isRightSoft(int keyCode) {
        if (keyCode == -7 || keyCode == -22 || keyCode == 22 || keyCode == 106 || keyCode == -203) return true;
        String name = keyName(keyCode);
        if (name != null) {
            if (name.indexOf("soft") >= 0 && (name.indexOf("2") >= 0 || name.indexOf("4") >= 0 || name.indexOf("right") >= 0)) return true;
            if (name.indexOf("back") >= 0) return true;
        }
        return false;
    }

    private String keyName(int keyCode) {
        try {
            String n = getKeyName(keyCode);
            return n == null ? null : n.toLowerCase();
        } catch (Exception e) {
            return null;
        }
    }
}
