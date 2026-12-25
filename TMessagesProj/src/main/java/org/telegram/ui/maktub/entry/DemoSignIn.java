package org.telegram.ui.maktub.entry;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Demo account for app reviewers, who cannot receive Telegram's code. Our server checks the code of one made-up number
 * and answers with the token of a demo bot. It is switched on there only while a version is in review, see .maktub/demo.
 * No other number is ever sent to it.
 */
public final class DemoSignIn {

    /** From the range reserved for fiction (555-01xx): it can belong to nobody. */
    public static final String PHONE = "12025550147";
    private static final String URL = "https://maktub.nanosoft.uz/demo/";

    private DemoSignIn() {
    }

    public static void checkEnabled(Utilities.Callback<Boolean> done) {
        post("start", null, (status, response) -> done.run(status == 200));
    }

    /** Gives the token, or null and whether the code was wrong. */
    public static void requestToken(String code, Utilities.Callback2<String, Boolean> done) {
        post("code", code, (status, response) -> {
            final String token = status == 200 && response != null ? response.optString("token", null) : null;
            done.run(token, status == 403);
        });
    }

    private static void post(String method, String code, Utilities.Callback2<Integer, JSONObject> done) {
        new Thread(() -> {
            int status = 0;
            JSONObject response = null;
            HttpURLConnection connection = null;
            try {
                final JSONObject body = new JSONObject().put("phone", PHONE);
                if (code != null) body.put("code", code);
                connection = (HttpURLConnection) new URL(URL + method).openConnection();
                connection.setConnectTimeout(10_000);
                connection.setReadTimeout(10_000);
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setDoOutput(true);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                status = connection.getResponseCode();
                if (status == 200) {
                    final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    try (InputStream in = connection.getInputStream()) {
                        final byte[] buffer = new byte[1024];
                        for (int n; (n = in.read(buffer)) > 0; ) bytes.write(buffer, 0, n);
                    }
                    response = new JSONObject(bytes.toString("UTF-8"));
                }
            } catch (Exception e) {
                FileLog.e(e);
                status = 0;
            } finally {
                if (connection != null) connection.disconnect();
            }
            final int finalStatus = status;
            final JSONObject finalResponse = response;
            AndroidUtilities.runOnUIThread(() -> done.run(finalStatus, finalResponse));
        }, "demoSignIn").start();
    }
}
