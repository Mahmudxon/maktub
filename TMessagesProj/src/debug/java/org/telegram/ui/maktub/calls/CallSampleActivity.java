package org.telegram.ui.maktub.calls;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.voip.Instance;
import org.telegram.messenger.voip.VoIPService;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_phone;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionIntroActivity;
import org.telegram.ui.CallLogActivity;
import org.telegram.ui.CameraScanActivity;
import org.telegram.ui.Components.voip.VoIPTextureView;
import org.telegram.ui.ContactsActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.TwoStepVerificationSetupActivity;
import org.telegram.ui.VoIPFragment;
import org.telegram.ui.maktub.MaktubPreview;
import org.webrtc.JavaI420Buffer;
import org.webrtc.VideoFrame;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;

/**
 * Debug builds only: opens contacts, calls, the lock, two-step and QR pages, and the call screen in made-up states. No
 * call is made: the call service is an object that was never started, holding only what the screen reads. Needs the
 * account-less preview (maktub_preview) and airplane mode. See .maktub/ENTRY.md.
 * adb shell am start -n PACKAGE/org.telegram.ui.maktub.calls.CallSampleActivity --es screen NAME [--es theme day|night]
 */
public class CallSampleActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final String screen = getIntent().getStringExtra("screen");
        final String theme = getIntent().getStringExtra("theme");
        finish();
        overridePendingTransition(0, 0);
        if (!MaktubPreview.active || LaunchActivity.instance == null || screen == null) {
            FileLog.e("maktub sample: the preview is not running");
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            if (VoIPFragment.getInstance() != null) {
                VoIPFragment.getInstance().finish();
            }
            service(null);
            if (!TextUtils.isEmpty(theme)) {
                Theme.setThemeMode("night".equals(theme) ? Theme.THEME_MODE_NIGHT : Theme.THEME_MODE_DAY, null);
            }
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    open(UserConfig.selectedAccount, screen);
                } catch (Exception e) {
                    FileLog.e(e);
                }
            }, 500);
        }, 300);
    }

    /** The people of the preview as contacts, by first letter. */
    private static void seedContacts(int account) {
        final ContactsController contacts = ContactsController.getInstance(account);
        final HashMap<String, ArrayList<TLRPC.TL_contact>> sections = new HashMap<>();
        contacts.contacts.clear();
        for (long id : CallSampleConnections.users(account)) {
            final TLRPC.TL_contact contact = new TLRPC.TL_contact();
            contact.user_id = id;
            contacts.contacts.add(contact);
            contacts.contactsDict.put(id, contact);
            final String letter = MessagesController.getInstance(account).getUser(id).first_name.substring(0, 1);
            if (!sections.containsKey(letter)) {
                sections.put(letter, new ArrayList<>());
            }
            sections.get(letter).add(contact);
        }
        contacts.contactsLoaded = true;
        contacts.usersSectionsDict = sections;
        contacts.sortedUsersSectionsArray = new ArrayList<>(sections.keySet());
        Collections.sort(contacts.sortedUsersSectionsArray);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.contactsDidLoad);
    }

    private static void open(int account, String screen) throws Exception {
        final INavigationLayout layout = LaunchActivity.instance.getActionBarLayout();
        while (layout.getFragmentStack().size() > 2) {
            layout.removeFragmentFromStack(layout.getFragmentStack().size() - 2);
        }
        if (layout.getFragmentStack().size() > 1) {
            layout.closeLastFragment(false, true);
        }
        final BaseFragment fragment;
        switch (screen) {
            case "contacts":
                seedContacts(account);
                fragment = new ContactsActivity(null);
                break;
            case "picker": case "pickersecret": {
                seedContacts(account);
                final Bundle args = new Bundle();
                args.putBoolean("onlyUsers", screen.endsWith("secret")); // a new chat passes only destroyAfterSelect
                args.putBoolean("destroyAfterSelect", true);
                args.putBoolean("createSecretChat", screen.endsWith("secret"));
                args.putBoolean("allowBots", false);
                args.putBoolean("allowSelf", false);
                fragment = new ContactsActivity(args);
                break;
            }
            case "calls":
                CallSampleConnections.install(account);
                fragment = new CallLogActivity();
                break;
            case "qrlogin":
                fragment = new ActionIntroActivity(ActionIntroActivity.ACTION_TYPE_QR_LOGIN);
                break;
            case "passcodeintro":
                fragment = new ActionIntroActivity(ActionIntroActivity.ACTION_TYPE_SET_PASSCODE);
                break;
            case "qrscan":
                CameraScanActivity.showAsSheet(LaunchActivity.instance, false, CameraScanActivity.TYPE_QR_LOGIN, new CameraScanActivity.CameraScanActivityDelegate() {});
                return;
            case "qrlink":
                CameraScanActivity.showAsSheet(LaunchActivity.instance, true, CameraScanActivity.TYPE_QR, new CameraScanActivity.CameraScanActivityDelegate() {});
                return;
            case "lock":
                SharedConfig.passcodeHash = "sample";
                SharedConfig.passcodeType = SharedConfig.PASSCODE_TYPE_PIN;
                LaunchActivity.instance.showPasscodeActivity(false, false, -1, -1, null, null);
                // the page stays open, but the made-up code must not lock the next start
                org.telegram.messenger.AndroidUtilities.runOnUIThread(() -> {
                    SharedConfig.passcodeHash = "";
                    SharedConfig.appLocked = false;
                    SharedConfig.saveConfig();
                }, 700);
                return;
            case "passwordon": case "passwordoff": {
                final TL_account.TL_password password = new TL_account.TL_password();
                password.has_password = screen.endsWith("on");
                password.has_recovery = password.has_password;
                password.current_algo = new TLRPC.TL_passwordKdfAlgoUnknown();
                password.new_algo = new TLRPC.TL_passwordKdfAlgoUnknown();
                password.new_secure_algo = new TLRPC.TL_securePasswordKdfAlgoUnknown();
                password.secure_random = new byte[0];
                final org.telegram.ui.TwoStepVerificationActivity settings = new org.telegram.ui.TwoStepVerificationActivity(account);
                settings.setCurrentPasswordParams(password, new byte[]{1}, 0, new byte[0]);
                fragment = settings;
                break;
            }
            case "step0": case "step1": case "step2": case "step3": case "step4": case "step5": case "step6": case "step7": case "step8": case "step9": {
                final TL_account.TL_password password = new TL_account.TL_password();
                password.has_password = true;
                password.has_recovery = true;
                password.hint = "";
                password.email_unconfirmed_pattern = "d***a@mail.uz";
                password.new_algo = new TLRPC.TL_passwordKdfAlgoUnknown();
                password.new_secure_algo = new TLRPC.TL_securePasswordKdfAlgoUnknown();
                password.secure_random = new byte[0];
                fragment = new TwoStepVerificationSetupActivity(screen.charAt(4) - '0', password);
                break;
            }
            default:
                call(account, screen);
                return;
        }
        layout.presentFragment(new INavigationLayout.NavigationParams(fragment).setNoAnimation(true));
    }

    private static void call(int account, String screen) throws Exception {
        final boolean video = screen.contains("video"), incoming = screen.startsWith("incoming");
        final VoIPService service = new VoIPService();
        final TL_phone.TL_phoneCall call = new TL_phone.TL_phoneCall();
        call.video = video;
        call.conference_supported = true;
        service.privateCall = call;
        set(service, "currentAccount", account);
        set(service, "user", MessagesController.getInstance(account).getUser(CallSampleConnections.users(account)[0]));
        set(service, "isOutgoing", !incoming);
        set(service, "isVideoAvailable", true);
        set(service, "micMute", screen.contains("muted"));
        final int state;
        switch (screen) {
            case "incoming": case "incomingvideo": state = VoIPService.STATE_WAITING_INCOMING; break;
            case "outgoing": case "outgoingvideo": state = VoIPService.STATE_RINGING; break;
            case "busy": state = VoIPService.STATE_BUSY; break;
            default: state = VoIPService.STATE_ESTABLISHED; break;
        }
        set(service, "currentState", state);
        if (state == VoIPService.STATE_ESTABLISHED) {
            set(service, "callStartTime", SystemClock.elapsedRealtime() - 134_000);
            set(service, "authKey", new byte[256]);
            set(service, "g_a", new byte[256]);
            set(service, "signalBarCount", screen.contains("weak") ? 1 : 4);
        }
        if (video) {
            ((int[]) get(service, "videoState"))[0] = Instance.VIDEO_STATE_ACTIVE;
            if (state == VoIPService.STATE_ESTABLISHED) {
                set(service, "remoteVideoState", Instance.VIDEO_STATE_ACTIVE);
            }
        }
        service(service);
        VoIPFragment.show(LaunchActivity.instance, account);
        final VoIPFragment fragment = VoIPFragment.getInstance();
        if (video) {
            for (int i = 0; i < 12; i++) {
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        ((VoIPTextureView) get(fragment, "currentUserTextureView")).renderer.onFrame(frame(true));
                        ((VoIPTextureView) get(fragment, "callingUserTextureView")).renderer.onFrame(frame(false));
                    } catch (Exception e) {
                        FileLog.e(e);
                    }
                }, 300 + 250 * i);
            }
        }
        if (screen.equals("ended")) {
            set(service, "needRateCall", true);
            AndroidUtilities.runOnUIThread(() -> fragment.onStateChanged(VoIPService.STATE_ENDED), 1500);
        }
    }

    /** A soft two-tone picture in place of a camera. */
    private static VideoFrame frame(boolean mine) {
        final int w = 360, h = 780;
        final JavaI420Buffer buffer = JavaI420Buffer.allocate(w, h);
        final ByteBuffer y = buffer.getDataY(), u = buffer.getDataU(), v = buffer.getDataV();
        for (int i = 0; i < h; i++) {
            for (int j = 0; j < w; j++) {
                final double d = Math.hypot(j - w / 2., (i - h * .45) * .8);
                y.put(i * buffer.getStrideY() + j, (byte) (d < 110 ? 170 : 70 + 60 * i / h));
            }
        }
        for (int i = 0; i < h / 2; i++) {
            for (int j = 0; j < w / 2; j++) {
                u.put(i * buffer.getStrideU() + j, (byte) (mine ? 118 : 140));
                v.put(i * buffer.getStrideV() + j, (byte) (mine ? 146 : 116));
            }
        }
        return new VideoFrame(buffer, 0, System.nanoTime());
    }

    private static void service(VoIPService service) {
        try {
            final Field field = VoIPService.class.getDeclaredField("sharedInstance");
            field.setAccessible(true);
            field.set(null, service);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static Object get(Object object, String name) throws Exception {
        final Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static void set(Object object, String name, Object value) throws Exception {
        final Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }
}
