package com.gitgud.app;

import android.content.Intent;
import android.net.Uri;
import android.content.pm.ApplicationInfo;
import android.webkit.CookieManager;
import android.content.MutableContextWrapper;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@CapacitorPlugin(name = "GitGudApi")
public class GitGudApi extends Plugin {
    @PluginMethod
    public void openGoogleSignIn(PluginCall call) {
        String challenge = call.getString("challenge", "");
        URI origin = URI.create(getConfig().getString("origin", ""));
        if (!challenge.matches("[A-Za-z0-9_-]{43}") || !"https".equals(origin.getScheme()) || origin.getHost() == null) {
            call.reject("Invalid sign-in request");
            return;
        }
        getActivity().runOnUiThread(() -> {
            try {
                Uri url = Uri.parse(origin.resolve("/mobile-auth?challenge=" + challenge).toString());
                getActivity().startActivity(new Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE));
                call.resolve();
            } catch (RuntimeException error) {
                call.reject("Could not open a browser for Google sign-in");
            }
        });
    }

    // Explicit native sign-in button. Browser fallback remains a separate user action.
    @PluginMethod
    public void nativeGoogleSignIn(PluginCall call) {
        String clientId = call.getString("serverClientId", "");
        String nonce = call.getString("nonce", "");
        if (!clientId.matches("[0-9]+-[A-Za-z0-9_-]+\\.apps\\.googleusercontent\\.com") ||
            !nonce.matches("[A-Za-z0-9_-]{43}")) {
            call.reject("Invalid Google sign-in configuration");
            return;
        }
        getActivity().runOnUiThread(() -> {
            try {
                GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(clientId)
                    .setNonce(nonce).build();
                GetCredentialRequest request = new GetCredentialRequest.Builder().addCredentialOption(option).build();
                CredentialManager.create(getActivity()).getCredentialAsync(
                    new MutableContextWrapper(getActivity()), request, null, getActivity()::runOnUiThread,
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override public void onResult(GetCredentialResponse result) {
                            try {
                                Credential credential = result.getCredential();
                                if (!(credential instanceof CustomCredential) ||
                                    !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                                    call.reject("Google did not return an identity credential");
                                    return;
                                }
                                GoogleIdTokenCredential google = GoogleIdTokenCredential.createFrom(credential.getData());
                                JSObject response = new JSObject();
                                response.put("idToken", google.getIdToken());
                                call.resolve(response);
                            } catch (Exception error) { call.reject("Google identity credential could not be read"); }
                        }
                        @Override public void onError(GetCredentialException error) {
                            call.reject(error instanceof GetCredentialCancellationException ? "Google sign-in cancelled" :
                                "Native Google sign-in unavailable. Retry or use the browser fallback.");
                        }
                    });
            } catch (Exception error) { call.reject("Native Google sign-in unavailable"); }
        });
    }

    @PluginMethod
    public void clearSession(PluginCall call) {
        GitGudWakeService.disable(getContext());
        getActivity().runOnUiThread(() -> CookieManager.getInstance().removeAllCookies(removed -> {
            CookieManager.getInstance().flush();
            call.resolve();
        }));
    }

    @PluginMethod
    public void request(PluginCall call) {
        HttpURLConnection connection = null;
        try {
            URI origin = URI.create(getConfig().getString("origin", ""));
            String path = call.getString("path", "");
            URI target = origin.resolve(path).normalize();
            boolean debuggable = (getContext().getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
            if (!GitGudApiOriginPolicy.isAllowed(origin, debuggable) ||
                !origin.getAuthority().equals(target.getAuthority()) || !path.startsWith("/api/") ||
                !target.getPath().startsWith("/api/") || !origin.getScheme().equals(target.getScheme())) {
                call.reject("Invalid GitGud API destination");
                return;
            }
            connection = (HttpURLConnection) target.toURL().openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(45000);
            connection.setRequestMethod(call.getString("method", "GET"));
            CookieManager cookies = CookieManager.getInstance();
            String cookie = cookies.getCookie(target.toString());
            if (cookie != null) connection.setRequestProperty("Cookie", cookie);
            connection.setRequestProperty("Content-Type", "application/json");
            String account = call.getString("account");
            if (account != null) connection.setRequestProperty("X-GitGud-Account", account);
            if (call.getBoolean("approval", false)) connection.setRequestProperty("X-GitGud-Approval", "user");
            String body = call.getString("body");
            if (body != null) {
                connection.setDoOutput(true);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = connection.getResponseCode();
            for (Map.Entry<String, List<String>> header : connection.getHeaderFields().entrySet()) {
                if ("Set-Cookie".equalsIgnoreCase(header.getKey())) {
                    for (String value : header.getValue()) cookies.setCookie(target.toString(), value);
                    cookies.flush();
                }
            }
            try (InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                if (input != null) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                JSObject response = new JSObject();
                response.put("status", status);
                response.put("body", output.toString("UTF-8"));
                call.resolve(response);
            }
        } catch (Exception error) {
            if (error instanceof java.io.IOException) {
                // Preserve a safe transport category for sync diagnostics. Never send
                // exception text, request URLs, cookies, or response bodies to JS.
                call.reject("GitGud network request failed");
            } else {
                call.reject("GitGud API request failed");
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
