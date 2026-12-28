// SPDX-License-Identifier: GPL-3.0-only
package com.enes.carplay;

/** Facts about the separately installed DiPlay app, and the rules for trusting it. */
final class DiPlay {
    static final String PACKAGE = "com.shihab.diplay";
    static final String RELEASES = "https://github.com/shihabal3amri/DiPlay/releases/tag/v0.2.23";
    /** SHA-256 of the signing certificate in the official DiPlay 0.2.23 APK. */
    static final String CERT_SHA256 = "87b38b12788dcb202a961215f2572e30ec2dc9d8ef4bc070d05f77e49291a363";
    /** First release that asks for the legacy Bluetooth permission MIUI 13 still checks. */
    static final String MIN_VERSION = "0.2.19";

    enum State { MISSING, FOREIGN, OLD, OK }

    private DiPlay() {}

    static State state(boolean installed, String certSha256, String version) {
        if (!installed) return State.MISSING;
        if (!CERT_SHA256.equalsIgnoreCase(certSha256)) return State.FOREIGN;
        return compareVersions(version, MIN_VERSION) < 0 ? State.OLD : State.OK;
    }

    static int compareVersions(String a, String b) {
        String[] x = parts(a), y = parts(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int diff = Integer.compare(number(x, i), number(y, i));
            if (diff != 0) return diff;
        }
        return 0;
    }

    private static String[] parts(String v) {
        return (v == null ? "" : v).split("-", 2)[0].split("\\.");
    }

    private static int number(String[] parts, int i) {
        if (i >= parts.length) return 0;
        try { return Integer.parseInt(parts[i].trim()); } catch (NumberFormatException e) { return 0; }
    }
}
