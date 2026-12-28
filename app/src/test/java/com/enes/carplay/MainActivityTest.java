package com.enes.carplay;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowSigningInfo;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {29, 31, 36}, qualifiers = "tr-w873dp-h393dp-land")
public class MainActivityTest {

    @Test public void opensWithoutDiPlayAndOffersOfficialDownload() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Button start = find(activity.getWindow().getDecorView(), Button.class, "Önce DiPlay'i kur");
        assertNotNull(start);
        start.performClick();
        assertEquals(DiPlay.RELEASES, shadowOf(activity).getNextStartedActivity().getDataString());
    }

    @Test public void neverLaunchesAnImpostor() {
        installDiPlay("0.2.23", new Signature("00ff"));
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        View decor = activity.getWindow().getDecorView();
        assertNull(find(decor, Button.class, "CarPlay'i başlat"));
        assertNotNull(find(decor, TextView.class, "İmza resmi DiPlay ile eşleşmiyor. Kaldırıp resmi sürümü kur"));
        find(decor, Button.class, "Önce DiPlay'i kur").performClick();
        assertEquals(Intent.ACTION_VIEW, shadowOf(activity).getNextStartedActivity().getAction());
    }

    @Test public void guideAndAboutOpen() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        View decor = activity.getWindow().getDecorView();
        assertTrue(find(decor, TextView.class, "Kurulum adımları").performClick());
        assertTrue(find(decor, TextView.class, "Hakkında").performClick());
    }

    private static void installDiPlay(String version, Signature signer) {
        PackageInfo info = new PackageInfo();
        info.packageName = DiPlay.PACKAGE;
        info.versionName = version;
        info.signingInfo = Shadow.newInstanceOf(SigningInfo.class);
        ((ShadowSigningInfo) Shadow.extract(info.signingInfo)).setSignatures(new Signature[] {signer});
        var packages = shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
        packages.installPackage(info);
        ComponentName home = new ComponentName(DiPlay.PACKAGE, "Home");
        packages.addActivityIfNotPresent(home);
        IntentFilter filter = new IntentFilter(Intent.ACTION_MAIN);
        filter.addCategory(Intent.CATEGORY_LAUNCHER);
        packages.addIntentFilterForActivity(home, filter);
    }

    private static <T extends TextView> T find(View view, Class<T> type, String text) {
        if (type.isInstance(view) && text.contentEquals(((TextView) view).getText())) return type.cast(view);
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                T found = find(((ViewGroup) view).getChildAt(i), type, text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
