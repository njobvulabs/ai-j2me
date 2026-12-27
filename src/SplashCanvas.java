import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;

public class SplashCanvas extends Canvas implements Runnable {
    private final AiChatMidlet app;
    private volatile boolean dismissed;

    public SplashCanvas(AiChatMidlet app) {
        this.app = app;
        setFullScreenMode(true);
    }

    public void start() {
        Thread t = new Thread(this);
        t.start();
    }

    public void run() {
        try { Thread.sleep(1200); } catch (Exception ignored) {}
        dismiss();
    }

    private void dismiss() {
        if (dismissed) return;
        dismissed = true;
        app.callSeriallyShowChat();
    }

    protected void keyPressed(int keyCode) {
        dismiss();
    }

    protected void paint(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        Theme t = Theme.forId(Theme.NIGHT);
        g.setColor(t.bg);
        g.fillRect(0, 0, w, h);

        int cx = w / 2;
        int cy = h / 2 - 18;
        g.setColor(t.accent);
        g.fillArc(cx - 22, cy - 22, 44, 44, 0, 360);
        g.setColor(0x8FC3FF);
        g.drawArc(cx - 22, cy - 22, 44, 44, 0, 360);

        g.setColor(0xFFFFFF);
        g.fillRoundRect(cx - 12, cy - 10, 24, 16, 8, 8);
        g.fillTriangle(cx - 6, cy + 6, cx, cy + 6, cx - 6, cy + 12);
        g.setColor(t.accent);
        g.fillRect(cx - 6, cy - 4, 3, 3);
        g.fillRect(cx - 1, cy - 4, 3, 3);
        g.fillRect(cx + 4, cy - 4, 3, 3);

        Font title = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_MEDIUM);
        Font sub = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        g.setFont(title);
        g.setColor(t.text);
        g.drawString("Njobvu AI", cx, cy + 32, Graphics.TOP | Graphics.HCENTER);
        g.setFont(sub);
        g.setColor(t.textMuted);
        g.drawString("Smart chat for your phone", cx, cy + 50, Graphics.TOP | Graphics.HCENTER);

        g.setColor(t.accent);
        g.drawString("Loading...", cx, h - 18, Graphics.TOP | Graphics.HCENTER);
    }
}
