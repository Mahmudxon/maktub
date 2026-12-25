package org.telegram.ui.maktub;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ApkGuardTest {

    @Test
    public void installationFilesAreRecognised() {
        assertTrue(ApkGuard.isApk("rasmlar.apk", null));
        assertTrue(ApkGuard.isApk("RASMLAR.APK ", "application/octet-stream"));
        assertTrue(ApkGuard.isApk("photo.jpg.apk", "image/jpeg"));
        assertTrue(ApkGuard.isApk("bundle.xapk", null));
        assertTrue(ApkGuard.isApk("photo.jpg", "application/vnd.android.package-archive"));
        assertTrue(ApkGuard.isApk(null, "Application/VND.android.package-archive"));
    }

    @Test
    public void otherFilesAreLeftAlone() {
        assertFalse(ApkGuard.isApk("shartnoma.pdf", "application/pdf"));
        assertFalse(ApkGuard.isApk("apk.txt", "text/plain"));
        assertFalse(ApkGuard.isApk("apk", null));
        assertFalse(ApkGuard.isApk("", ""));
        assertFalse(ApkGuard.isApk(null, null));
    }
}
