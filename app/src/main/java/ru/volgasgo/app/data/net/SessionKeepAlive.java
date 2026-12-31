package ru.volgasgo.app.data.net;

import android.content.Context;

import androidx.annotation.NonNull;

import ru.volgasgo.app.data.security.SgoCookieVault;

public final class SessionKeepAlive {

    private SessionKeepAlive() {}

    public static boolean refreshSession(@NonNull Context context) {
        SgoCookieVault vault = new SgoCookieVault(context);
        if (!vault.hasSession()) {
            return false;
        }
        vault.syncFromWebView();
        SgoApiClient client = new SgoApiClient(vault);
        boolean alive = client.pingSession();
        if (alive) {
            vault.restoreIntoWebView();
        }
        return alive;
    }
}
