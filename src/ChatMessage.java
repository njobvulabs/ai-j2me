public class ChatMessage {
    public static final int ROLE_USER = 0;
    public static final int ROLE_ASSISTANT = 1;
    public static final int ROLE_SYSTEM = 2;

    public static final int STATUS_NONE = 0;
    public static final int STATUS_SENDING = 1;
    public static final int STATUS_SENT = 2;
    public static final int STATUS_FAILED = 3;

    public int role;
    public String text;
    public long time;
    public int status;

    public ChatMessage() {
        role = ROLE_USER;
        text = "";
        time = 0;
        status = STATUS_NONE;
    }

    public ChatMessage(int role, String text, long time) {
        this.role = role;
        this.text = text == null ? "" : text;
        this.time = time;
        this.status = STATUS_NONE;
    }

    public ChatMessage(int role, String text, long time, int status) {
        this.role = role;
        this.text = text == null ? "" : text;
        this.time = time;
        this.status = status;
    }

    public String roleName() {
        if (role == ROLE_ASSISTANT) return "assistant";
        if (role == ROLE_SYSTEM) return "system";
        return "user";
    }

    public static int roleFromName(String name) {
        if ("assistant".equals(name)) return ROLE_ASSISTANT;
        if ("system".equals(name)) return ROLE_SYSTEM;
        return ROLE_USER;
    }

    public boolean isUser() {
        return role == ROLE_USER;
    }
}
