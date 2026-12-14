package com.aly.hijricalendar;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Signing in with a Google account, without a library.
 *
 * This is the OAuth 2.0 authorization-code flow with PKCE, run in the phone's own browser through
 * a plain ACTION_VIEW intent, with the answer coming back on the custom scheme registered for this
 * app. It is deliberately the route Google discourages: their October 2023 change turned the
 * custom-scheme redirect off by default for new Android clients and points at Google Identity
 * Services instead, which would mean adding Play-services and androidx libraries to a build that
 * has never had a dependency. The console opt-in is the one switch that keeps this build as it is,
 * and the thing that breaks it is Google tightening that switch again.
 *
 * The tokens live in their own preference file, which is not in the Auto Backup include rules:
 * a refresh token must never travel to a backup, and the other two preference files do.
 */
public final class CloudAuth {

    private static final String PREFS = "hijri_cloud";
    private static final String KEY_ACCESS = "access";
    private static final String KEY_ACCESS_AT = "access_at";
    private static final String KEY_REFRESH = "refresh";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_VERIFIER = "verifier";
    private static final String KEY_STATE = "state";
    private static final String KEY_NEEDS_SIGN_IN = "needs_sign_in";

    private static final String AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";

    private CloudAuth() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean signedIn(Context context) {
        return prefs(context).getString(KEY_REFRESH, "").length() > 0;
    }

    /** The account that signed in, as Google reports it, or "". */
    public static String account(Context context) {
        return prefs(context).getString(KEY_EMAIL, "");
    }

    public static void signOut(Context context) {
        prefs(context).edit().clear().apply();
    }

    /**
     * Whether the account needs signing in again.
     *
     * While the Cloud project sits in Testing, Google issues refresh tokens that expire after
     * seven days. When that happens the refresh fails with invalid_grant and the app cannot write
     * another copy until he signs in again. That is a state the app has to name, not a silence:
     * everything below exists so the failure is visible instead of the backup quietly stopping.
     */
    public static boolean needsSignIn(Context context) {
        return prefs(context).getBoolean(KEY_NEEDS_SIGN_IN, false);
    }

    private static void markNeedsSignIn(Context context) {
        prefs(context).edit().putBoolean(KEY_NEEDS_SIGN_IN, true).apply();
    }

    /** Opens the browser on Google's consent screen. Returns false when not set up yet. */
    public static boolean start(Activity activity, String hint) {
        if (!CloudConfig.configured()) return false;
        try {
            String verifier = random(64);
            String challenge = base64Url(sha256(verifier));
            String state = random(24);
            prefs(activity).edit().putString(KEY_VERIFIER, verifier).putString(KEY_STATE, state).apply();

            StringBuilder url = new StringBuilder(AUTH_ENDPOINT);
            url.append("?client_id=").append(encode(CloudConfig.CLIENT_ID));
            url.append("&redirect_uri=").append(encode(CloudConfig.redirectUri()));
            url.append("&response_type=code");
            url.append("&scope=").append(encode(CloudConfig.scope()));
            url.append("&code_challenge=").append(encode(challenge));
            url.append("&code_challenge_method=S256");
            url.append("&access_type=offline");
            url.append("&prompt=consent");
            url.append("&state=").append(encode(state));
            if (hint != null && hint.length() > 0) url.append("&login_hint=").append(encode(hint));

            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url.toString()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
            return true;
        } catch (Throwable error) {
            Diag.record(activity, "opening the Google sign-in page", error);
            return false;
        }
    }

    /** Takes the browser's answer and turns the code into tokens. Runs on a background thread. */
    public static boolean finish(Context context, Uri uri) {
        try {
            if (uri == null || !CloudConfig.configured()) return false;
            String error = uri.getQueryParameter("error");
            if (error != null) {
                Diag.note(context, "signing in to Google", "رفض جوجل الطلب: " + error);
                return false;
            }
            String state = uri.getQueryParameter("state");
            String expected = prefs(context).getString(KEY_STATE, "");
            if (state == null || expected.length() == 0 || !state.equals(expected)) {
                Diag.note(context, "signing in to Google", "الرد رجع بحالة مختلفة عن اللي طلبتها");
                return false;
            }
            String code = uri.getQueryParameter("code");
            String verifier = prefs(context).getString(KEY_VERIFIER, "");
            if (code == null || verifier.length() == 0) return false;

            String body = "grant_type=authorization_code"
                    + "&code=" + encode(code)
                    + "&client_id=" + encode(CloudConfig.CLIENT_ID)
                    + "&code_verifier=" + encode(verifier)
                    + "&redirect_uri=" + encode(CloudConfig.redirectUri());
            Reply reply = post(TOKEN_ENDPOINT, body);
            if (!reply.ok) {
                Diag.note(context, "signing in to Google", reply.error);
                return false;
            }
            org.json.JSONObject json = new org.json.JSONObject(reply.text);
            String access = json.optString("access_token", "");
            String refresh = json.optString("refresh_token", "");
            long expiresIn = json.optLong("expires_in", 3600L);
            if (access.length() == 0) return false;

            String email = email(json.optString("id_token", ""));
            SharedPreferences.Editor editor = prefs(context).edit();
            editor.putString(KEY_ACCESS, access);
            editor.putLong(KEY_ACCESS_AT, System.currentTimeMillis() + (expiresIn - 60) * 1000L);
            if (refresh.length() > 0) editor.putString(KEY_REFRESH, refresh);
            if (email.length() > 0) editor.putString(KEY_EMAIL, email);
            editor.remove(KEY_VERIFIER).remove(KEY_STATE).remove(KEY_NEEDS_SIGN_IN);
            editor.apply();
            return true;
        } catch (Throwable error) {
            Diag.record(context, "finishing the Google sign-in", error);
            return false;
        }
    }

    /**
     * A usable access token, refreshed when it is close to expiring, or "" when it cannot be had.
     * An empty answer with needsSignIn() true means the account has to be connected again.
     */
    public static String accessToken(Context context) {
        String access = prefs(context).getString(KEY_ACCESS, "");
        long at = prefs(context).getLong(KEY_ACCESS_AT, 0L);
        if (access.length() > 0 && System.currentTimeMillis() < at) return access;
        String refresh = prefs(context).getString(KEY_REFRESH, "");
        if (refresh.length() == 0) return "";
        try {
            Reply reply = post(TOKEN_ENDPOINT, "grant_type=refresh_token"
                    + "&refresh_token=" + encode(refresh)
                    + "&client_id=" + encode(CloudConfig.CLIENT_ID));
            if (!reply.ok) {
                Diag.note(context, "refreshing the Google sign-in", reply.error);
                if (reply.text.contains("invalid_grant") || reply.text.contains("invalid_request")) {
                    markNeedsSignIn(context);
                }
                return "";
            }
            org.json.JSONObject json = new org.json.JSONObject(reply.text);
            String fresh = json.optString("access_token", "");
            long expiresIn = json.optLong("expires_in", 3600L);
            if (fresh.length() == 0) return "";
            prefs(context).edit().putString(KEY_ACCESS, fresh)
                    .putLong(KEY_ACCESS_AT, System.currentTimeMillis() + (expiresIn - 60) * 1000L).apply();
            return fresh;
        } catch (Throwable error) {
            Diag.record(context, "refreshing the Google sign-in", error);
            return "";
        }
    }

    // ---------- pieces

    /** A reply that keeps the reason, so a failure can be shown instead of guessed at. */
    static final class Reply {
        final boolean ok;
        final String text;
        final String error;

        Reply(boolean ok, String text, String error) {
            this.ok = ok;
            this.text = text == null ? "" : text;
            this.error = error == null ? "" : error;
        }
    }

    static Reply post(String endpoint, String body) {
        return call("POST", endpoint, body, null);
    }

    static Reply call(String method, String endpoint, String body, String token) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(endpoint);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(30000);
            if (token != null && token.length() > 0) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                OutputStream out = connection.getOutputStream();
                out.write(body.getBytes("UTF-8"));
                out.flush();
                out.close();
            }
            int status = connection.getResponseCode();
            String text = read(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
            if (status >= 200 && status < 300) return new Reply(true, text, "");
            String reason = text;
            try {
                org.json.JSONObject json = new org.json.JSONObject(text);
                org.json.JSONObject error = json.optJSONObject("error");
                if (error != null) {
                    String message = error.optString("message", "");
                    if (message.length() > 0) reason = message;
                }
            } catch (Throwable ignored) {
                // the raw body is the best reason available
            }
            return new Reply(false, text, "HTTP " + status + ": " + trim(reason));
        } catch (Throwable error) {
            return new Reply(false, "", trim(String.valueOf(error.getMessage())));
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    static String read(InputStream in) {
        if (in == null) return "";
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int read;
            while ((read = in.read(chunk)) > 0) buffer.write(chunk, 0, read);
            return new String(buffer.toByteArray(), "UTF-8");
        } catch (Throwable error) {
            return "";
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {
                // nothing left to close
            }
        }
    }

    static String trim(String value) {
        if (value == null) return "";
        String text = value.trim().replace('\n', ' ');
        return text.length() > 300 ? text.substring(0, 300) + "…" : text;
    }

    /** The signed-in address, read out of the id token's claims. Never verified here. */
    private static String email(String idToken) {
        try {
            String[] parts = idToken.split("\\.");
            if (parts.length < 2) return "";
            byte[] decoded = android.util.Base64.decode(parts[1], android.util.Base64.URL_SAFE | android.util.Base64.NO_PADDING | android.util.Base64.NO_WRAP);
            org.json.JSONObject claims = new org.json.JSONObject(new String(decoded, "UTF-8"));
            return claims.optString("email", "");
        } catch (Throwable error) {
            return "";
        }
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, "UTF-8");
        } catch (Throwable error) {
            return "";
        }
    }

    private static String random(int length) {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[length];
        random.nextBytes(bytes);
        return base64Url(bytes);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));
        } catch (Throwable error) {
            return new byte[0];
        }
    }

    private static String base64Url(byte[] bytes) {
        return android.util.Base64.encodeToString(bytes,
                android.util.Base64.URL_SAFE | android.util.Base64.NO_PADDING | android.util.Base64.NO_WRAP);
    }
}
