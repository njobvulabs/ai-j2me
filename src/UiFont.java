import javax.microedition.lcdui.Font;

public class UiFont {
    public static Font get(int face, int style, int size) {
        return Font.getFont(face, style, size);
    }
}
