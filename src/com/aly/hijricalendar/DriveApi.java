package com.aly.hijricalendar;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * The four Drive calls the backup needs, over plain HTTPS, in the app's own hidden folder.
 *
 * appDataFolder is the one place a third-party app may keep files in a user's Drive: it is hidden
 * from the Drive UI and from other apps, it cannot be shared, and files in it cannot be trashed, so
 * there is no delete path here on purpose. Google's own words for the scope: "only accessible by
 * your app and its contents are hidden from the user and from other Google Drive apps".
 *
 * Every call returns the reason it failed, because a backup that fails quietly is the thing this
 * whole change exists to stop.
 */
public final class DriveApi {

    private static final String FILES = "https://www.googleapis.com/drive/v3/files";
    private static final String UPLOAD = "https://www.googleapis.com/upload/drive/v3/files";

    private DriveApi() {}

    /** A reply that carries Google's own message on failure. */
    public static final class Result {
        public final boolean ok;
        public final String text;
        public final String error;

        Result(boolean ok, String text, String error) {
            this.ok = ok;
            this.text = text == null ? "" : text;
            this.error = error == null ? "" : error;
        }
    }

    /** The backup file's id, or "" when there is no file yet. */
    public static Result find(Context context, String token) {
        String query;
        try {
            query = URLEncoder.encode("name='" + CloudConfig.FILE_NAME + "'", "UTF-8");
        } catch (Throwable error) {
            query = "name%3D%27" + CloudConfig.FILE_NAME + "%27";
        }
        String url = FILES + "?spaces=appDataFolder&fields=files(id,name,modifiedTime)&q=" + query;
        return request("GET", url, token, null, null);
    }

    /** Reads the id out of a find() reply, or "" when the folder is empty. */
    public static String fileId(Result found) {
        if (found == null || !found.ok) return "";
        try {
            org.json.JSONObject json = new org.json.JSONObject(found.text);
            org.json.JSONArray files = json.optJSONArray("files");
            if (files == null || files.length() == 0) return "";
            return files.getJSONObject(0).optString("id", "");
        } catch (Throwable error) {
            return "";
        }
    }

    /** The id in a create reply, which returns a bare object rather than a list. */
    public static String createdId(Result reply) {
        if (reply == null || !reply.ok) return "";
        try {
            return new org.json.JSONObject(reply.text).optString("id", "");
        } catch (Throwable error) {
            return "";
        }
    }

    /** Creates the file in the hidden folder. */
    public static Result create(Context context, String token, byte[] bytes) {
        String boundary = "hijriboundary" + System.currentTimeMillis();
        try {
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            body.write(("--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n").getBytes("UTF-8"));
            body.write(("{\"name\":\"" + CloudConfig.FILE_NAME + "\",\"parents\":[\"appDataFolder\"]}").getBytes("UTF-8"));
            body.write(("\r\n--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n").getBytes("UTF-8"));
            body.write(bytes);
            body.write(("\r\n--" + boundary + "--\r\n").getBytes("UTF-8"));
            String url = UPLOAD + "?uploadType=multipart&fields=id";
            return request("POST", url, token, "multipart/related; boundary=" + boundary, body.toByteArray());
        } catch (Throwable error) {
            return new Result(false, "", CloudAuth.trim(String.valueOf(error.getMessage())));
        }
    }

    /**
     * Overwrites the file's content.
     *
     * Drive's update method is PATCH, and Android's HttpURLConnection refuses PATCH outright, so
     * the call goes as a POST carrying the method-override header Google's own client libraries
     * use for exactly this reason. If Google ever stops honouring the header, this is the call
     * that fails, and it fails with a message rather than silently.
     */
    public static Result update(Context context, String token, String fileId, byte[] bytes) {
        if (fileId == null || fileId.length() == 0) return new Result(false, "", "مفيش ملف أكتب فيه");
        String url = UPLOAD + "/" + fileId + "?uploadType=media";
        return request("POST", url, token, "application/json; charset=UTF-8", bytes, "PATCH");
    }

    /** Reads the file back. */
    public static Result download(Context context, String token, String fileId) {
        if (fileId == null || fileId.length() == 0) return new Result(false, "", "مفيش ملف أقراه");
        return request("GET", FILES + "/" + fileId + "?alt=media", token, null, null);
    }

    private static Result request(String method, String endpoint, String token, String contentType, byte[] body) {
        return request(method, endpoint, token, contentType, body, null);
    }

    private static Result request(String method, String endpoint, String token, String contentType, byte[] body,
                                  String override) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(30000);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            if (override != null) connection.setRequestProperty("X-HTTP-Method-Override", override);
            if (body != null) {
                connection.setDoOutput(true);
                if (contentType != null) connection.setRequestProperty("Content-Type", contentType);
                connection.setFixedLengthStreamingMode(body.length);
                OutputStream out = connection.getOutputStream();
                out.write(body);
                out.flush();
                out.close();
            }
            int status = connection.getResponseCode();
            String text = CloudAuth.read(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
            if (status >= 200 && status < 300) return new Result(true, text, "");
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
            return new Result(false, text, "HTTP " + status + ": " + CloudAuth.trim(reason));
        } catch (Throwable error) {
            return new Result(false, "", CloudAuth.trim(String.valueOf(error.getMessage())));
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** Reads a stream to a string, for the one place that needs it. */
    static String read(InputStream in) {
        return CloudAuth.read(in);
    }
}
