public class AppConfig {
    public static final String APP_NAME = "Njobvu AI";
    public static final String DEFAULT_API_URL = "http://api.apiaifree.com/v1/chat/completions";
    public static final String DEFAULT_API_KEY = "";
    public static final String DEFAULT_MODEL = "free-ai";
    public static final String DEFAULT_SYSTEM_PROMPT = "You are a helpful, friendly assistant. Keep replies short and clear for a small phone screen.";

    public static final int MAX_HISTORY = 10;
    public static final int MAX_INPUT_CHARS = 500;
    public static final int MAX_REPLY_CHARS = 1200;
    public static final int MAX_PROMPT_CHARS = 400;
    public static final int MAX_URL_CHARS = 200;
    public static final int MAX_MODEL_CHARS = 60;
    public static final int MAX_TOTAL_CHARS = 6000;

    public static final int CONNECT_TIMEOUT_MS = 15000;
    public static final int READ_TIMEOUT_MS = 20000;
    public static final int MAX_RETRIES = 1;
}
