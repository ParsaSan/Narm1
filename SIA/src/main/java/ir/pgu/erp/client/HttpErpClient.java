package ir.pgu.erp.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * زنجیره‌ی ورود و دریافت کارنامه، بر اساس اسکریپت اثبات‌شده‌ی v11.
 * هر فراخوانی fetchWorkbook یک نشست تازه (CookieManager جدید) می‌سازد.
 * هیچ رمز، توکن یا HTML لاگ نمی‌شود.
 */
import org.springframework.stereotype.Component;

@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        name = "erp.mode",
        havingValue = "http",
        matchIfMissing = true
)
public class HttpErpClient implements ErpClient {

    private static final String BASE = "https://erp.pgu.ac.ir";
    private static final String UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.0.0 Safari/537.36";
    private static final String LOGIN_REFERER = BASE + "/Hermes_Web/Dashboard/singin";
    private static final String PROFILE_REFERER = BASE + "/Hermes_Web/Dashboard/Profile-Std";

    // هگز endpointها (از کد Angular و درخواست‌های Network)
    private static final String EP_TOKEN_INITIAL = "22B16FB3D6B3ADD5E21B81772A458668EF4F6E7735F459D6DEEDC1FCFB8164C0";
    private static final String EP_CHECKIS = "8CC18595C148AC4C69606B314969426EB882D3865FE0371DC5830DD44F4A35DF";
    private static final String EP_SIGN_CHECKIS = "476583E36FDBE4072C0BD74BD43FBAA2C30F95B223DA0A8360B56445A0EC72E7";
    private static final String EP_SIGN_IN = "DDDC73C7DDE2953A0AF0BA9914DE2FD90B4EE64E3C2A0230D142A717D3798B38";
    private static final String EP_PROFILE_INFO = "37681332E1D1E819DD4F6CD00F27C592032069F055FE6310E5C18E93DE85F66A";
    private static final String EP_MENU_LIST = "40FFCAD5430690822C6D59551A5B24FCA4650093130DB5EADCDB489DAD569E41";
    private static final String EP_MENU_RUN = "8FE2B4529C5F71C194E477FF511088EB";
    private static final String KARNAME_CODE = "020205";

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public ErpWorkbook fetchWorkbook(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new ErpAuthException("نام کاربری و رمز الزامی است.");
        }

        CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient http = HttpClient.newBuilder()
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(TIMEOUT)
                .build();

        try {
            // 0) کوکی نشست
            send(http, HttpRequest.newBuilder(URI.create(BASE + "/SubSystem/Angular_Tran.aspx"))
                    .header("User-Agent", UA).GET());

            // 1..3) توکن‌های پیش از ورود
            String hash1 = jsonStep(http, "/api/" + EP_TOKEN_INITIAL,
                    Map.of("language", BASE + "/Dashboard", "param", "null", "params", "", "device", false),
                    headers(), BASE + "/Dashboard", true).path("outInfoJson").asText(null);
            require(hash1, "Token_Initial");

            String access1 = retryable(() -> jsonStep(http, "/api/" + EP_CHECKIS,
                    Map.of("url", BASE + "/Dashboard", "param", "null", "params", "", "device", false),
                    headers("Authentication", bearer(hash1), "mainHafmancode2", ""),
                    BASE + "/Dashboard", true).path("accessToken").asText(null));
            require(access1, "Dashboard_CheckIs");

            String access2 = retryable(() -> jsonStep(http, "/api/" + EP_SIGN_CHECKIS,
                    bodyOf("hash", null, "device", false),
                    headers("Authentication", bearer(hash1), "Authorization", bearer(access1), "mainHafmancode2", ""),
                    LOGIN_REFERER, true).path("accessToken").asText(null));
            require(access2, "Singin_CheckIs");

            // 4) ورود: فقط یک تلاش، بدون تلاش مجدد
            Map<String, Object> loginBody = new LinkedHashMap<>();
            loginBody.put("userName", username);
            loginBody.put("cipher", toHex(password));
            loginBody.put("Rememberme", false);
            loginBody.put("device", false);
            loginBody.put("hash", null);
            JsonNode login = jsonStep(http, "/api/" + EP_SIGN_IN, loginBody,
                    headers("Authentication", bearer(hash1), "Authorization", bearer(access2), "mainHafmancode2", ""),
                    LOGIN_REFERER, false);
            if (login.hasNonNull("securityCode")) {
                throw new ErpTwoStepException();
            }
            if (login.path("outNumber").asInt(-1) != 0) {
                // پیام سرور برای «رمز اشتباه» با «دسترسی مجاز نیست» (توکن نامعتبر) فرق می‌کند؛
                // خودِ پیام را لاگ نمی‌کنیم، فقط دسته‌بندی ساده.
                throw new ErpAuthException("ورود به ERP ناموفق بود. نام کاربری یا رمز را بررسی کنید.");
            }
            String hashLogged = login.path("outInfoJson").asText(null);
            require(hashLogged, "Sign_In");

            // 4b..7) رفرش نشست، منو، لینک کارنامه
            String hashFinal = retryable(() -> jsonStep(http, "/api/" + EP_TOKEN_INITIAL,
                    Map.of("language", BASE + "/Dashboard", "param", "null", "params", "", "device", false),
                    headers("Authentication", bearer(hashLogged), "mainHafmancode2", ""),
                    BASE + "/Dashboard", true).path("outInfoJson").asText(null));
            require(hashFinal, "Token_Initial(after login)");

            String access3 = retryable(() -> jsonStep(http, "/api/" + EP_CHECKIS,
                    Map.of("url", BASE + "/Dashboard", "param", "null", "params", "", "device", false),
                    headers("Authentication", bearer(hashFinal), "mainHafmancode2", ""),
                    BASE + "/Dashboard", true).path("accessToken").asText(null));
            require(access3, "Dashboard_CheckIs(after login)");

            // مرحله‌ای که در اسکریپت نشست .aspx را ظاهراً فعال می‌کند
            retryable(() -> jsonStep(http, "/SubSystem/Angular_Tran.aspx",
                    bodyOf("inMethode_Name", "/api/Core_Menu_Run", "caption", "exit"),
                    headers("Authentication", bearer(hashFinal), "Authorization", bearer(access3), "mainHafmancode2", ""),
                    BASE + "/Dashboard", true));

            String access4 = retryable(() -> jsonStep(http, "/api/" + EP_PROFILE_INFO,
                    Map.of("device", false),
                    headers("Authentication", bearer(hashFinal), "Authorization", bearer(access3), "mainHafmancode2", ""),
                    PROFILE_REFERER, true).path("accessToken").asText(null));
            require(access4, "Profile info");

            JsonNode menu = retryable(() -> jsonStep(http, "/api/" + EP_MENU_LIST,
                    Map.of("device", false),
                    headers("Authentication", bearer(hashFinal), "Authorization", bearer(access4), "mainHafmancode2", ""),
                    PROFILE_REFERER, true));
            JsonNode karname = findMenu(menu, KARNAME_CODE);
            if (karname == null) {
                throw new ErpUnavailableException("آیتم منوی کارنامه در ERP پیدا نشد (احتمالاً تغییر ساختار).");
            }
            String kHafman2 = karname.path("hafmanCode2").asText(null);
            require(kHafman2, "menu hafmanCode2");

            // در اسکریپت یک Angular_Tran با caption خالی هم بود؛ نتیجه‌اش استفاده نمی‌شد
            retryable(() -> jsonStep(http, "/SubSystem/Angular_Tran.aspx",
                    bodyOf("inMethode_Name", "/api/Core_Menu_Run", "caption", ""),
                    headers("Authentication", bearer(hashFinal), "Authorization", "Bearer undefined", "mainHafmancode2", ""),
                    BASE + "/Dashboard", true));

            JsonNode run = retryable(() -> jsonStep(http, "/api/" + EP_MENU_RUN,
                    bodyOf("hafmanCode2", kHafman2, "device", false),
                    headers("Authentication", bearer(hashFinal), "Authorization", bearer(access4), "mainHafmancode2", kHafman2),
                    PROFILE_REFERER, true));
            if (run.path("outNumber").asInt(-1) != 0) {
                throw new ErpUnavailableException("ERP آدرس کارنامه را نداد.");
            }
            String path = run.path("outInfoJson").asText(null);
            if (path == null || !path.contains("StdWorkBook_Index.aspx")) {
                throw new ErpUnavailableException("پاسخ منوی کارنامه غیرمنتظره بود.");
            }

            // 8) GET صفحه‌ی کارنامه
            String wbUrl = BASE + path + "&r=" + ThreadLocalRandom.current().nextInt(100, 1000);
            String page = retryable(() -> sendText(http, HttpRequest.newBuilder(URI.create(wbUrl))
                    .header("User-Agent", UA)
                    .header("Referer", BASE + "/Dashboard")
                    .GET()));
            String vsg = extract(page, "id=\"__VIEWSTATEGENERATOR\"[^>]*value=\"([^\"]*)\"", "736DB77B");
            String uerInfo = stripTags(extract(page, "id=\"UerInfo_Lbl\"[^>]*>([\\s\\S]*?)</span>", ""));

            // 9) تب‌ها
            String lecture = postTab(http, wbUrl, vsg, uerInfo, "Lecture");
            String vahed = postTab(http, wbUrl, vsg, uerInfo, "Vahed");
            String stdTerm = postTab(http, wbUrl, vsg, uerInfo, "StdTerm");

            // اگر هنوز پوسته‌ی داشبورد آمده باشد، جدولی در کار نیست
            for (String html : new String[]{lecture, vahed, stdTerm}) {
                if (!html.contains("mxgrid")) {
                    throw new ErpUnavailableException("ERP جدول کارنامه را برنگرداند (احتمالاً تغییر قالب یا نشست نامعتبر).");
                }
            }
            return new ErpWorkbook(lecture, vahed, stdTerm);

        } catch (ErpException e) {
            throw e;
        } catch (IOException e) {
            throw new ErpUnavailableException("ارتباط با ERP برقرار نشد.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErpUnavailableException("ارتباط با ERP قطع شد.", e);
        }
    }

    // ---------- کمکی‌ها ----------

    private interface Step<T> { T run() throws IOException, InterruptedException; }

    /** یک بار تلاش مجدد (برای مراحلی که در یکی از اجراها یک‌بار رد شدند). هرگز برای Sign_In. */
    private <T> T retryable(Step<T> step) throws IOException, InterruptedException {
        try {
            return step.run();
        } catch (IOException | ErpUnavailableException first) {
            Thread.sleep(800);
            return step.run();
        }
    }

    private JsonNode jsonStep(HttpClient http, String path, Map<String, Object> body,
                              Map<String, String> hdr, String referer, boolean failOnDenied)
            throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(TIMEOUT)
                .header("User-Agent", UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Content-Type", "application/json")
                .header("Origin", BASE)
                .header("Referer", referer);
        hdr.forEach(b::header);
        b.POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body), StandardCharsets.UTF_8));

        String text = sendText(http, b);
        JsonNode node;
        try {
            node = mapper.readTree(text);
        } catch (IOException e) {
            throw new ErpUnavailableException("پاسخ ERP قابل خواندن نبود.");
        }
        // «دسترسی مجاز نیست» (outNumber=-1) در مراحل میانی یعنی زنجیره‌ی توکن جور نیست
        if (failOnDenied && node.isObject() && node.path("outNumber").asInt(0) == -1) {
            throw new ErpUnavailableException("ERP درخواست را نپذیرفت (توکن یا نشست نامعتبر).");
        }
        return node;
    }

    private String postTab(HttpClient http, String wbUrl, String vsg, String uerInfo, String tab)
            throws IOException, InterruptedException {
        String form = "__VIEWSTATEGENERATOR=" + vsg
                + "&SubIs_Chk=false&Command=Log:" + tab + "&Hitab=" + tab
                + "&mx_grid_info=0;1;1;1;;;onGridLoad;1;;&TypeCard_Drp=rpGrade_Karname_2"
                + "&UerInfo_Lbl=" + URLEncoder.encode(uerInfo, StandardCharsets.UTF_8);
        return retryable(() -> sendText(http, HttpRequest.newBuilder(URI.create(wbUrl))
                .timeout(TIMEOUT)
                .header("User-Agent", UA)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Origin", BASE)
                .header("Referer", wbUrl)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))));
    }

    private HttpResponse<byte[]> send(HttpClient http, HttpRequest.Builder b)
            throws IOException, InterruptedException {
        return http.send(b.timeout(TIMEOUT).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private String sendText(HttpClient http, HttpRequest.Builder b) throws IOException, InterruptedException {
        HttpResponse<byte[]> r = send(http, b);
        if (r.statusCode() >= 500) {
            throw new ErpUnavailableException("ERP خطای سرور داد (" + r.statusCode() + ").");
        }
        return new String(r.body(), StandardCharsets.UTF_8);
    }

    private static Map<String, String> headers(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    /** نسخه‌ای که مقدار null هم می‌پذیرد (Map.of اجازه نمی‌دهد). */
    private static Map<String, Object> bodyOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    private static String bearer(String token) { return "Bearer " + token; }

    private static void require(String value, String step) {
        if (value == null || value.isBlank() || value.equals("null")) {
            throw new ErpUnavailableException("مرحله‌ی «" + step + "» در ERP پاسخ معتبر نداد.");
        }
    }

    private static String toHex(String s) {
        StringBuilder sb = new StringBuilder();
        for (byte b : s.getBytes(StandardCharsets.UTF_8)) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static JsonNode findMenu(JsonNode items, String code) {
        if (items == null || !items.isArray()) return null;
        List<JsonNode> stack = new ArrayList<>();
        items.forEach(stack::add);
        while (!stack.isEmpty()) {
            JsonNode it = stack.remove(stack.size() - 1);
            if (code.equals(it.path("hafmanCode").asText())) return it;
            JsonNode childs = it.path("childs");
            if (childs.isArray()) childs.forEach(stack::add);
        }
        return null;
    }

    private static String extract(String html, String regex, String fallback) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(html);
        return m.find() ? m.group(1) : fallback;
    }

    private static String stripTags(String s) {
        return s.replaceAll("<[^>]+>", "").trim();
    }
}