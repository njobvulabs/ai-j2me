import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Command;
import javax.microedition.lcdui.CommandListener;
import javax.microedition.lcdui.TextBox;
import javax.microedition.lcdui.TextField;

import javax.microedition.lcdui.Alert;
import javax.microedition.lcdui.AlertType;
import javax.microedition.lcdui.Font;
import java.util.Vector;

public class AiChatMidlet extends MIDlet implements CommandListener, HttpChatClient.Listener, Runnable {

    public static final int EDIT_NONE = 0;
    public static final int EDIT_API_URL = 1;
    public static final int EDIT_MODEL = 2;
    public static final int EDIT_PROMPT = 3;

    private Display display;
    private ChatCanvas chatCanvas;
    private SettingsCanvas settingsCanvas;
    private AboutCanvas aboutCanvas;
    private SplashCanvas splashCanvas;

    private ChatStore store;
    private SettingsStore settings;
    private Vector messages;

    private HttpChatClient activeClient;
    private boolean sending;
    private String pendingUserText;
    private int pendingUserIndex = -1;
    private int activeRequestId = 0;

    private TextBox inputBox;
    private Command inputSendCmd;
    private Command inputClearCmd;
    private Command inputClearAllCmd;
    private Command inputCancelCmd;

    private TextBox settingsBox;
    private Command settingsOkCmd;
    private Command settingsClearCmd;
    private Command settingsClearAllCmd;
    private Command settingsCancelCmd;
    private int editMode = EDIT_NONE;

    private Alert confirmAlert;
    private Command confirmYesCmd;
    private Command confirmNoCmd;
    private int confirmMode = 0;
    private static final int CONFIRM_NEW_CHAT = 1;
    private static final int CONFIRM_CLEAR_CHAT = 2;
    private static final int CONFIRM_RESET_SETTINGS = 3;

    private final Object uiLock = new Object();
    private String uiSuccess;
    private String uiError;
    private boolean uiTick;

    public AiChatMidlet() {
        display = Display.getDisplay(this);
        store = new ChatStore();
        settings = new SettingsStore();
        messages = new Vector();
        sending = false;
    }

    protected void startApp() {
        if (chatCanvas == null) {
            settings.load();
            messages = store.loadMessages();
            sanitizeMessages();
            if (messages.size() == 0) {
                messages.addElement(new ChatMessage(ChatMessage.ROLE_ASSISTANT,
                        "Hi! I'm your AI assistant.\nPress Menu then Send to start chatting.", System.currentTimeMillis(), ChatMessage.STATUS_NONE));
            }
            chatCanvas = new ChatCanvas(this);
            chatCanvas.setMessages(messages);
            chatCanvas.setStatus("Ready");
            settingsCanvas = new SettingsCanvas(this);
            aboutCanvas = new AboutCanvas(this);
            splashCanvas = new SplashCanvas(this);
            display.setCurrent(splashCanvas);
            splashCanvas.start();
        } else {
            display.setCurrent(chatCanvas);
        }
    }

    protected void pauseApp() {
        saveAll();
    }

    protected void destroyApp(boolean unconditional) {
        saveAll();
    }

    public void showChatFromSplash() {
        showChat();
    }

    public void callSeriallyShowChat() {
        try {
            display.callSerially(new Runnable() {
                public void run() {
                    showChat();
                }
            });
        } catch (Exception e) {
            showChat();
        }
    }

    public void showChat() {
        chatCanvas.syncFromSettings();
        display.setCurrent(chatCanvas);
        chatCanvas.repaint();
    }

    public SettingsStore getSettings() {
        return settings;
    }

    public Theme getTheme() {
        return Theme.forId(Theme.NIGHT);
    }

    public Font getBodyFont() {
        int size = (settings.fontSize == SettingsStore.FONT_SMALL) ? Font.SIZE_SMALL : Font.SIZE_MEDIUM;
        return Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, size);
    }

    public Font getSmallFont() {
        return Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_SMALL);
    }

    public Font getBoldFont() {
        int size = (settings.fontSize == SettingsStore.FONT_SMALL) ? Font.SIZE_SMALL : Font.SIZE_MEDIUM;
        return Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, size);
    }

    public boolean isSending() {
        return sending;
    }

    private void sanitizeMessages() {
        if (messages == null) {
            messages = new Vector();
            return;
        }
        int total = 0;
        for (int i = 0; i < messages.size(); i++) {
            Object o = messages.elementAt(i);
            if (!(o instanceof ChatMessage)) {
                messages.removeElementAt(i);
                i--;
                continue;
            }
            ChatMessage m = (ChatMessage) o;
            if (m.text == null) m.text = "";
            if (m.text.length() > AppConfig.MAX_REPLY_CHARS) m.text = m.text.substring(0, AppConfig.MAX_REPLY_CHARS);
            if (m.status == ChatMessage.STATUS_SENDING && !sending) m.status = ChatMessage.STATUS_FAILED;
            total += m.text.length();
        }
        while (messages.size() > AppConfig.MAX_HISTORY * 2) messages.removeElementAt(0);
        while (total > AppConfig.MAX_TOTAL_CHARS && messages.size() > 1) {
            ChatMessage m = (ChatMessage) messages.elementAt(0);
            total -= (m.text == null ? 0 : m.text.length());
            messages.removeElementAt(0);
        }
    }

    public void saveAll() {
        sanitizeMessages();
        store.saveMessages(messages);
        settings.save();
    }

    public void saveSettings() {
        settings.save();
    }

    public void applySettings() {
        if (chatCanvas != null) chatCanvas.syncFromSettings();
        if (settingsCanvas != null) settingsCanvas.refresh();
    }

    public void openInput() {
        if (sending) {
            chatCanvas.setStatus("Please wait for reply...");
            chatCanvas.repaint();
            return;
        }
        inputBox = new TextBox("Message", "", AppConfig.MAX_INPUT_CHARS, TextField.ANY);
        inputSendCmd = new Command("Send", Command.OK, 1);
        inputClearCmd = new Command("Clear", Command.BACK, 2);
        inputClearAllCmd = new Command("Clear all", Command.SCREEN, 3);
        inputCancelCmd = new Command("Cancel", Command.EXIT, 4);
        inputBox.addCommand(inputSendCmd);
        inputBox.addCommand(inputClearCmd);
        inputBox.addCommand(inputClearAllCmd);
        inputBox.addCommand(inputCancelCmd);
        inputBox.setCommandListener(this);
        display.setCurrent(inputBox);
    }

    public void openSettings() {
        if (sending) {
            chatCanvas.setStatus("Wait for reply before settings.");
            chatCanvas.repaint();
            return;
        }
        settingsCanvas.refresh();
        display.setCurrent(settingsCanvas);
    }

    public void showAbout() {
        aboutCanvas.refresh();
        display.setCurrent(aboutCanvas);
    }

    public void confirmNewChat() {
        if (sending) return;
        showConfirm(CONFIRM_NEW_CHAT, "New chat", "Start a new chat? Current chat will be cleared from screen and storage.");
    }

    public void confirmClearChat() {
        if (sending) return;
        showConfirm(CONFIRM_CLEAR_CHAT, "Clear chat", "Clear all messages from this device?");
    }

    public void confirmResetSettings() {
        showConfirm(CONFIRM_RESET_SETTINGS, "Reset settings", "Restore default settings from AppConfig?");
    }

    private void showConfirm(int mode, String title, String msg) {
        confirmMode = mode;
        confirmAlert = new Alert(title, msg, null, AlertType.CONFIRMATION);
        confirmYesCmd = new Command("Yes", Command.OK, 1);
        confirmNoCmd = new Command("No", Command.CANCEL, 2);
        confirmAlert.addCommand(confirmYesCmd);
        confirmAlert.addCommand(confirmNoCmd);
        confirmAlert.setCommandListener(this);
        display.setCurrent(confirmAlert, chatCanvas);
    }

    private void doNewChat() {
        messages.removeAllElements();
        messages.addElement(new ChatMessage(ChatMessage.ROLE_ASSISTANT,
                "New chat started. What can I help with?", System.currentTimeMillis(), ChatMessage.STATUS_NONE));
        store.clear();
        saveAll();
        chatCanvas.setMessages(messages);
        chatCanvas.setStatus("New chat");
        chatCanvas.scrollToEnd();
        chatCanvas.repaint();
        showChat();
    }

    private void doClearChat() {
        messages.removeAllElements();
        store.clear();
        saveAll();
        messages.addElement(new ChatMessage(ChatMessage.ROLE_ASSISTANT,
                "Chat cleared. Send a message to begin.", System.currentTimeMillis(), ChatMessage.STATUS_NONE));
        saveAll();
        chatCanvas.setMessages(messages);
        chatCanvas.setStatus("Cleared");
        chatCanvas.scrollToEnd();
        chatCanvas.repaint();
        showChat();
    }

    private void doResetSettings() {
        settings.resetDefaults();
        applySettings();
        chatCanvas.setStatus("Settings reset");
        chatCanvas.repaint();
        showChat();
    }

    public void editSettingText(String title, String current, int max, int mode) {
        editMode = mode;
        settingsBox = new TextBox(title, current == null ? "" : current, max, TextField.ANY);
        settingsOkCmd = new Command("Save", Command.OK, 1);
        settingsClearCmd = new Command("Clear", Command.BACK, 2);
        settingsClearAllCmd = new Command("Clear all", Command.SCREEN, 3);
        settingsCancelCmd = new Command("Cancel", Command.EXIT, 4);
        settingsBox.addCommand(settingsOkCmd);
        settingsBox.addCommand(settingsClearCmd);
        settingsBox.addCommand(settingsClearAllCmd);
        settingsBox.addCommand(settingsCancelCmd);
        settingsBox.setCommandListener(this);
        display.setCurrent(settingsBox);
    }




    private void deleteOneChar(TextBox box) {
        if (box == null) return;
        String text = box.getString();
        if (text == null || text.length() == 0) return;
        try {
            int pos = box.getCaretPosition();
            if (pos > 0 && pos <= text.length()) {
                String newText = text.substring(0, pos - 1) + text.substring(pos);
                box.setString(newText);
                return;
            }
        } catch (Exception ignored) {}
        try {
            box.setString(text.substring(0, text.length() - 1));
        } catch (Exception ignored) {}
    }

    private void applyEditedSetting(String value) {
        if (value == null) value = "";
        value = value.trim();
        switch (editMode) {
            case EDIT_API_URL:
                settings.apiUrl = value.length() == 0 ? AppConfig.DEFAULT_API_URL : value;
                break;
            case EDIT_MODEL:
                settings.model = value.length() == 0 ? AppConfig.DEFAULT_MODEL : value;
                break;
            case EDIT_PROMPT:
                settings.systemPrompt = value;
                break;
        }
        settings.save();
        editMode = EDIT_NONE;
        settingsCanvas.refresh();
        display.setCurrent(settingsCanvas);
    }

    private void sendMessage(String text) {
        if (text == null) return;
        text = text.trim();
        if (text.length() == 0) return;
        if (sending) {
            chatCanvas.setStatus("Already sending...");
            chatCanvas.repaint();
            return;
        }

        ChatMessage userMsg = new ChatMessage(ChatMessage.ROLE_USER, text, System.currentTimeMillis(), ChatMessage.STATUS_SENT);
        messages.addElement(userMsg);
        pendingUserIndex = messages.size() - 1;
        pendingUserText = text;
        chatCanvas.setMessages(messages);
        chatCanvas.setStatus("Waiting for reply...");
        chatCanvas.scrollToEnd();
        chatCanvas.repaint();

        sending = true;
        activeRequestId++;
        final int reqId = activeRequestId;
        activeClient = new HttpChatClient(text, messages, settings, new HttpChatClient.Listener() {
            public void onSuccess(String reply) {
                handleClientSuccess(reqId, reply);
            }
            public void onError(String message) {
                handleClientError(reqId, message);
            }
        });
        activeClient.start();
        saveAll();
    }

    public void retryLastIfFailed() {
        if (sending) return;
        for (int i = messages.size() - 1; i >= 0; i--) {
            Object o = messages.elementAt(i);
            if (!(o instanceof ChatMessage)) continue;
            ChatMessage m = (ChatMessage) o;
            if (m.role == ChatMessage.ROLE_USER && (m.status == ChatMessage.STATUS_FAILED || m.status == ChatMessage.STATUS_SENDING)) {
                String text = m.text;
                messages.removeElementAt(i);
                saveAll();
                chatCanvas.setMessages(messages);
                chatCanvas.repaint();
                sendMessage(text);
                return;
            }
        }
        chatCanvas.setStatus("No failed message to retry.");
        chatCanvas.repaint();
    }

    public void cancelSending() {
        HttpChatClient c = activeClient;
        if (c != null) {
            c.cancel();
        }
    }

    public void exitApp() {
        cancelSending();
        saveAll();
        destroyApp(false);
        notifyDestroyed();
    }

    public void commandAction(Command c, Displayable d) {
        if (d == inputBox) {
            if (c == inputSendCmd) {
                String text = inputBox.getString();
                showChat();
                sendMessage(text);
            } else if (c == inputClearCmd) {
                deleteOneChar(inputBox);
                display.setCurrent(inputBox);
            } else if (c == inputClearAllCmd) {
                inputBox.setString("");
                display.setCurrent(inputBox);
            } else if (c == inputCancelCmd) {
                showChat();
                chatCanvas.setStatus("Ready");
                chatCanvas.repaint();
            }
            return;
        }

        if (d == settingsBox) {
            if (c == settingsOkCmd) {
                applyEditedSetting(settingsBox.getString());
            } else if (c == settingsClearCmd) {
                deleteOneChar(settingsBox);
                display.setCurrent(settingsBox);
            } else if (c == settingsClearAllCmd) {
                settingsBox.setString("");
                display.setCurrent(settingsBox);
            } else if (c == settingsCancelCmd) {
                editMode = EDIT_NONE;
                display.setCurrent(settingsCanvas);
            }
            return;
        }

        if (d == confirmAlert) {
            int mode = confirmMode;
            confirmMode = 0;
            if (c == confirmYesCmd) {
                if (mode == CONFIRM_NEW_CHAT) doNewChat();
                else if (mode == CONFIRM_CLEAR_CHAT) doClearChat();
                else if (mode == CONFIRM_RESET_SETTINGS) doResetSettings();
                else showChat();
            } else {
                if (mode == CONFIRM_RESET_SETTINGS) {
                    settingsCanvas.refresh();
                    display.setCurrent(settingsCanvas);
                } else {
                    showChat();
                }
            }
        }
    }

    private void handleClientSuccess(final int reqId, final String reply) {
        synchronized (uiLock) {
            if (reqId != activeRequestId || !sending || uiSuccess != null) return;
            // success wins over any queued transient error
            uiSuccess = reply;
            uiError = null;
        }
        callSeriallySafe();
    }

    private void handleClientError(final int reqId, final String message) {
        synchronized (uiLock) {
            if (reqId != activeRequestId || !sending || uiSuccess != null || uiError != null) return;
            uiError = message == null ? "Error" : message;
        }
        callSeriallySafe();
    }

    public void onSuccess(final String reply) {
        handleClientSuccess(activeRequestId, reply);
    }

    public void onError(final String message) {
        handleClientError(activeRequestId, message);
    }

    public void uiTick() {
        synchronized (uiLock) {
            uiTick = true;
        }
        callSeriallySafe();
    }

    private void callSeriallySafe() {
        try {
            display.callSerially(this);
        } catch (Exception e) {
            // fallback: run directly
            run();
        }
    }

    public void run() {
        String ok;
        String err;
        boolean tick;
        synchronized (uiLock) {
            ok = uiSuccess;
            err = uiError;
            tick = uiTick;
            uiSuccess = null;
            uiError = null;
            uiTick = false;
        }

        if (ok != null) {
            handleSuccessUi(ok);
        } else if (err != null) {
            handleErrorUi(err);
        } else if (tick) {
            if (chatCanvas != null) chatCanvas.repaint();
        }
    }

    private void handleSuccessUi(String reply) {
        if (!sending) return;
        sending = false;
        activeClient = null;
        if (pendingUserIndex >= 0 && pendingUserIndex < messages.size()) {
            Object o = messages.elementAt(pendingUserIndex);
            if (o instanceof ChatMessage) {
                ChatMessage um = (ChatMessage) o;
                if (um.role == ChatMessage.ROLE_USER) um.status = ChatMessage.STATUS_SENT;
            }
        }
        pendingUserIndex = -1;
        pendingUserText = null;
        messages.addElement(new ChatMessage(ChatMessage.ROLE_ASSISTANT, reply, System.currentTimeMillis(), ChatMessage.STATUS_NONE));
        saveAll();
        chatCanvas.setMessages(messages);
        chatCanvas.setStatus("Ready");
        chatCanvas.scrollToEnd();
        chatCanvas.repaint();
        showChat();
    }

    private void handleErrorUi(String message) {
        if (!sending) return;
        sending = false;
        activeClient = null;
        if (pendingUserIndex >= 0 && pendingUserIndex < messages.size()) {
            Object o = messages.elementAt(pendingUserIndex);
            if (o instanceof ChatMessage) {
                ChatMessage um = (ChatMessage) o;
                if (um.role == ChatMessage.ROLE_USER) um.status = ChatMessage.STATUS_FAILED;
            }
        }
        pendingUserIndex = -1;
        saveAll();
        chatCanvas.setMessages(messages);
        chatCanvas.setStatus(message);
        chatCanvas.repaint();
        Alert a = new Alert("Connection", message, null, AlertType.WARNING);
        a.setTimeout(2000);
        display.setCurrent(a, chatCanvas);
    }
}
