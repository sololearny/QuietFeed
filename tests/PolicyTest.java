package org.microg.gms.auth;

public class PolicyTest {
    private static final String APP = "app.morphe.android.youtube";
    private static final String SCOPE = "https://www.googleapis.com/auth/youtube";

    static void expect(boolean expected, String caller, String service) {
        if (YouTubePolicy.allows(caller, service) != expected) throw new AssertionError(service);
    }

    public static void main(String[] args) {
        String video = "oauth2:" + SCOPE;
        expect(true, APP, "^^_account_id_^^");
        expect(true, APP, video);
        expect(true, APP, video + ".force-ssl " + SCOPE + ".readonly");
        expect(false, null, video);
        expect(false, APP + ".test", video);
        for (String s : new String[]{null, "", "oauth2:", video + ".extra", "weblogin:token",
                video + " ", video + "\n", video + "\t" + SCOPE, "oauth2:https://mail.google.com/",
                video + " https://www.googleapis.com/auth/drive", video + " email",
                "oauth2:https://www.googleapis.com/auth/photoslibrary.readonly"}) {
            expect(false, APP, s);
        }
    }
}
