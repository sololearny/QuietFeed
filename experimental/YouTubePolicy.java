// SPDX-License-Identifier: MIT
package org.microg.gms.auth;

/** Experimental local policy, independent of Android. Does not bind Google's master token. */
public final class YouTubePolicy {
    private static final String APP = "app.morphe.android.youtube";
    private static final String PREFIX = "https://www.googleapis.com/auth/youtube";

    private YouTubePolicy() {}

    public static boolean allows(String caller, String service) {
        if (!APP.equals(caller) || service == null) return false;
        if ("^^_account_id_^^".equals(service)) return true;
        if (!service.startsWith("oauth2:") || service.length() > 512) return false;
        for (String scope : service.substring(7).split(" ", -1)) {
            if (!PREFIX.equals(scope) && !(PREFIX + ".readonly").equals(scope)
                    && !(PREFIX + ".force-ssl").equals(scope)) return false;
        }
        return true;
    }
}
