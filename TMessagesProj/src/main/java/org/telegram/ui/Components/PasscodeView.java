package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.util.TypedValue;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BotWebViewVibrationEffect;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.FingerprintController;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.support.fingerprint.FingerprintManagerCompat;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.entry.PasscodeBackground;
import org.telegram.ui.maktub.entry.EntryStyle;
import org.telegram.ui.maktub.entry.PasscodeDotsView;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.Stories.recorder.KeyboardNotifier;

import java.util.ArrayList;
import java.util.concurrent.Executor;


public class PasscodeView extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.didGenerateFingerprintKeyPair) {
            checkFingerprintButton();
            if ((boolean) args[0] && SharedConfig.appLocked) {
                checkFingerprint();
            }
        } else if (id == NotificationCenter.passcodeDismissed && isAppLock()) {
            if (args[0] != this) {
                setVisibility(GONE);
                onHidden();
            }
        }
    }

    public interface PasscodeViewDelegate {
        void didAcceptedPassword(PasscodeView view);
    }

    /** Size of a key and of the lock over the title, dp; keys shrink on short screens. */
    private static int keySize() { return EntryStyle.pick(72, 76, 78); }
    private static int keyMargin() { return EntryStyle.pick(24, 32, 28); }
    private static int lockSize() { return EntryStyle.pick(72, 72, 44); }
    private static final int KEY_MARGIN_Y = 16;

    private FrameLayout numbersTitleContainer;
    private TextView titleView;
    private TextView subtitleView;
    private FrameLayout numbersContainer;
    public FrameLayout numbersFrameLayout;
    private ArrayList<TextView> numberTextViews;
    private ArrayList<TextView> lettersTextViews;
    private ArrayList<FrameLayout> numberFrameLayouts;
    private FrameLayout passwordFrameLayout;
    private ImageView eraseView;
    private PasscodeButton fingerprintView;
    private EditTextBoldCursor passwordEditText;
    private PasscodeDotsView passwordEditText2;
    private FrameLayout backgroundFrameLayout;
    private TextView retryTextView;
    private ImageView checkImage;
    private ImageView fingerprintImage;

    private boolean selfCancelled;

    private int imageY;

    private RLottieImageView imageView;


    private PasscodeViewDelegate delegate;
    private final String title;
    private final String subtitle;
    private boolean dismissing;
    private AnimatorSet showAnimator;
    private AnimatorSet imageAnimator;
    private ValueAnimator hideAnimator;

    private final static int id_fingerprint_textview = 1000;
    private final static int id_fingerprint_imageview = 1001;

    private static class InnerAnimator {
        private AnimatorSet animatorSet;
        private float startRadius;
    }

    private ArrayList<InnerAnimator> innerAnimators = new ArrayList<>();

    private static final @IdRes
    int[] ids = {
            R.id.passcode_btn_0,
            R.id.passcode_btn_1,
            R.id.passcode_btn_2,
            R.id.passcode_btn_3,
            R.id.passcode_btn_4,
            R.id.passcode_btn_5,
            R.id.passcode_btn_6,
            R.id.passcode_btn_7,
            R.id.passcode_btn_8,
            R.id.passcode_btn_9,
            R.id.passcode_btn_backspace,
            R.id.passcode_btn_fingerprint
    };

    public PasscodeView(final Context context) {
        this(context, LocaleController.getString(R.string.UnlockToUse), null);
    }

    public PasscodeView(final Context context, String title, String subtitle) {
        super(context);
        this.title = title;
        this.subtitle = subtitle;

        setWillNotDraw(false);
        setVisibility(GONE);

        backgroundFrameLayout = new FrameLayout(context);
        backgroundFrameLayout.setBackground(new PasscodeBackground());
        backgroundFrameLayout.setWillNotDraw(false);
        addView(backgroundFrameLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        imageView = new RLottieImageView(context);
        imageView.setAnimation(R.raw.passcode_lock, 58, 58);
        imageView.setAutoRepeat(false);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (!MaktubSkin.isHyperOs()) {
            imageView.setPadding(dp(13), dp(13), dp(13), dp(13));
            imageView.setBackground(new EntryStyle.Fill(MaktubTokens.PRIMARY_CONTAINER, EntryStyle.pick(36, 27, 0)));
        }
        addView(imageView, LayoutHelper.createFrame(lockSize(), lockSize(), Gravity.LEFT | Gravity.TOP));

        passwordFrameLayout = new FrameLayout(context);
        backgroundFrameLayout.addView(passwordFrameLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        numbersTitleContainer = new FrameLayout(context);
        passwordFrameLayout.addView(numbersTitleContainer, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        titleView = new TextView(context);
        EntryStyle.text(titleView, EntryStyle.pick(22, 28, 22), titleHeight(), EntryStyle.pick(600, 700, 400), EntryStyle.pick(0f, -.4f, 0f));
        titleView.setGravity(Gravity.CENTER_HORIZONTAL);
        titleView.setSingleLine();
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        numbersTitleContainer.addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 0, 24, 0));

        subtitleView = new TextView(context);
        EntryStyle.text(subtitleView, 14, 20, 400, 0);
        subtitleView.setGravity(Gravity.CENTER_HORIZONTAL);
        subtitleView.setMaxLines(2);
        numbersTitleContainer.addView(subtitleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM, 32, 0, 32, 0));

        retryTextView = new TextView(context);
        retryTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        retryTextView.setGravity(Gravity.CENTER_HORIZONTAL);
        retryTextView.setVisibility(INVISIBLE);
        backgroundFrameLayout.addView(retryTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 32, 0, 32, 0));

        passwordEditText2 = new PasscodeDotsView(context);
        passwordFrameLayout.addView(passwordEditText2, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, PasscodeDotsView.heightDp(), Gravity.TOP, 0, titleHeight() + dotsMargin() - (PasscodeDotsView.heightDp() - 14) / 2f, 0, 0));

        passwordEditText = new EditTextBoldCursor(context);
        passwordEditText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        passwordEditText.setMaxLines(1);
        passwordEditText.setLines(1);
        passwordEditText.setGravity(Gravity.CENTER);
        passwordEditText.setSingleLine(true);
        passwordEditText.setImeOptions(EditorInfo.IME_ACTION_DONE);
        passwordEditText.setTypeface(MaktubFonts.weight(500));
        passwordEditText.setPadding(dp(56), 0, dp(56), 0);
        passwordEditText.setBackground(new EntryStyle.Fill(EntryStyle.pick(MaktubTokens.FIELD, MaktubTokens.SHEET, MaktubTokens.NAV), EntryStyle.fieldRadius()));
        passwordEditText.setCursorSize(dp(24));
        passwordFrameLayout.addView(passwordEditText, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, EntryStyle.fieldHeight(), Gravity.TOP, 24, titleHeight() + dotsMargin(), 24, 0));
        passwordEditText.setOnEditorActionListener((textView, i, keyEvent) -> {
            if (i == EditorInfo.IME_ACTION_DONE) {
                processDone(false);
                return true;
            }
            return false;
        });
        passwordEditText.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {

            }

            @Override
            public void afterTextChanged(Editable s) {
                if (passwordEditText.length() == 4 && SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PIN) {
                    processDone(false);
                }
            }
        });
        passwordEditText.setCustomSelectionActionModeCallback(new ActionMode.Callback() {
            public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
                return false;
            }

            public void onDestroyActionMode(ActionMode mode) {
            }

            public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                return false;
            }

            public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                return false;
            }
        });

        checkImage = new ImageView(context);
        checkImage.setImageResource(R.drawable.passcode_check);
        checkImage.setScaleType(ImageView.ScaleType.CENTER);
        checkImage.setBackground(EntryStyle.ripple(MaktubTokens.ON_SURFACE, 24));
        passwordFrameLayout.addView(checkImage, LayoutHelper.createFrame(48, EntryStyle.fieldHeight(), Gravity.TOP | Gravity.RIGHT, 30, titleHeight() + dotsMargin(), 30, 0));
        checkImage.setContentDescription(LocaleController.getString(R.string.Done));
        checkImage.setOnClickListener(v -> processDone(false));

        fingerprintImage = new ImageView(context);
        fingerprintImage.setImageResource(R.drawable.fingerprint);
        fingerprintImage.setScaleType(ImageView.ScaleType.CENTER);
        fingerprintImage.setBackground(EntryStyle.ripple(MaktubTokens.ON_SURFACE, 24));
        passwordFrameLayout.addView(fingerprintImage, LayoutHelper.createFrame(48, EntryStyle.fieldHeight(), Gravity.TOP | Gravity.LEFT, 30, titleHeight() + dotsMargin(), 30, 0));
        fingerprintImage.setContentDescription(LocaleController.getString(R.string.AccDescrFingerprint));
        fingerprintImage.setOnClickListener(v -> checkFingerprint());

        numbersContainer = new FrameLayout(context);
        numbersContainer.setClipChildren(false); // the outer keys' rims reach past the keypad's own bounds
        backgroundFrameLayout.addView(numbersContainer, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP | Gravity.LEFT));

        numbersFrameLayout = new FrameLayout(context);
        // the rim of the glass goes beyond the buttons
        numbersFrameLayout.setClipChildren(false);
        numbersContainer.addView(numbersFrameLayout, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));

        numberFrameLayouts = new ArrayList<>(10);
        for (int a = 0; a < 12; a++) {
            PasscodeButton frameLayout = new PasscodeButton(context);
            ScaleStateListAnimator.apply(frameLayout, .15f, 1.5f);
            frameLayout.setTag(a);
            if (a == 11) {
                frameLayout.setForeground(EntryStyle.ripple(MaktubTokens.ON_SURFACE, 40));
                frameLayout.setImage(MaktubIcons.create(BACKSPACE, 26, 1.8f, 0xFFFFFFFF));
                frameLayout.setOnLongClickListener(v -> {
                    passwordEditText.setText("");
                    passwordEditText2.eraseAllCharacters(true);
                    return true;
                });
                frameLayout.setContentDescription(LocaleController.getString(R.string.AccDescrBackspace));
                setNextFocus(frameLayout, R.id.passcode_btn_0);
            } else if (a == 10) {
                fingerprintView = frameLayout;
                frameLayout.setForeground(EntryStyle.ripple(MaktubTokens.ON_SURFACE, 40));
                frameLayout.setContentDescription(LocaleController.getString(R.string.AccDescrFingerprint));
                frameLayout.setImage(MaktubIcons.create(FINGERPRINT, 28, 1.6f, 0xFFFFFFFF));
                setNextFocus(frameLayout, R.id.passcode_btn_1);
            } else {
                frameLayout.setBackground(keyBackground());
                frameLayout.setForeground(EntryStyle.ripple(MaktubTokens.ON_SURFACE, 40));
                frameLayout.setContentDescription(a + "");
                frameLayout.setNum(a);
                if (a == 0) {
                    setNextFocus(frameLayout, R.id.passcode_btn_backspace);
                } else if (a == 9) {
                    if (hasFingerprint()) {
                        setNextFocus(frameLayout, R.id.passcode_btn_fingerprint);
                    } else {
                        setNextFocus(frameLayout, R.id.passcode_btn_0);
                    }
                } else {
                    setNextFocus(frameLayout, ids[a + 1]);
                }
            }
            frameLayout.setId(ids[a]);
            frameLayout.setOnClickListener(v -> {
                if (!pinShown || dismissing)
                    return;
                int tag = (Integer) v.getTag();
                switch (tag) {
                    case 0:
                        passwordEditText2.appendCharacter("0");
                        break;
                    case 1:
                        passwordEditText2.appendCharacter("1");
                        break;
                    case 2:
                        passwordEditText2.appendCharacter("2");
                        break;
                    case 3:
                        passwordEditText2.appendCharacter("3");
                        break;
                    case 4:
                        passwordEditText2.appendCharacter("4");
                        break;
                    case 5:
                        passwordEditText2.appendCharacter("5");
                        break;
                    case 6:
                        passwordEditText2.appendCharacter("6");
                        break;
                    case 7:
                        passwordEditText2.appendCharacter("7");
                        break;
                    case 8:
                        passwordEditText2.appendCharacter("8");
                        break;
                    case 9:
                        passwordEditText2.appendCharacter("9");
                        break;
                    case 10:
                        checkFingerprint();
                        break;
                    case 11:
                        passwordEditText2.eraseLastCharacter();
                        break;
                }
                // after the background step of the last digit, so a wrong code can turn the background back smoothly
                if (passwordEditText2.length() == 4) {
                    processDone(false);
                }
            });
            numberFrameLayouts.add(frameLayout);
        }
        for (int a = 11; a >= 0; a--) {
            FrameLayout frameLayout = numberFrameLayouts.get(a);
            numbersFrameLayout.addView(frameLayout, LayoutHelper.createFrame(keySize(), keySize(), Gravity.TOP | Gravity.LEFT));
        }
        updateColors();
        checkFingerprintButton();
    }

    private static int titleHeight() { return EntryStyle.pick(28, 36, 30); }
    private static int dotsMargin() { return EntryStyle.pick(20, 20, 26); }

    /** The page follows the theme of the app: called again each time the screen is shown. */
    private void updateColors() {
        final int text = MaktubTokens.color(MaktubTokens.ON_SURFACE), secondary = MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT);
        titleView.setTextColor(text);
        subtitleView.setTextColor(secondary);
        retryTextView.setTextColor(MaktubTokens.color(MaktubTokens.ERROR));
        passwordEditText.setTextColor(text);
        passwordEditText.setCursorColor(MaktubTokens.color(MaktubTokens.PRIMARY));
        checkImage.setColorFilter(MaktubTokens.color(MaktubTokens.PRIMARY));
        fingerprintImage.setColorFilter(secondary);
        imageView.setColorFilter(new android.graphics.PorterDuffColorFilter(MaktubSkin.isHyperOs() ? text : MaktubTokens.color(MaktubTokens.ON_PRIMARY_CONTAINER), android.graphics.PorterDuff.Mode.SRC_IN));
        for (int a = 0; a < numberFrameLayouts.size(); a++) {
            ((PasscodeButton) numberFrameLayouts.get(a)).updateColors();
        }
        backgroundFrameLayout.invalidate();
    }

    private static final String BACKSPACE = "M8.500 5.500H20a1.500 1.500 0 0 1 1.500 1.500v10A1.500 1.500 0 0 1 20 18.500H8.500L2.500 12zM11 9.500l5 5M16 9.500l-5 5";
    private static final String FINGERPRINT = "M7 19.500c-.5-1.500-.8-3-.8-4.800a5.800 5.800 0 0 1 11.600 0c0 1.200-.1 2.300-.3 3.300M10 20.500c-.4-1.800-.6-3.700-.6-5.800a2.600 2.600 0 0 1 5.200 0c0 2.100-.2 4-.6 5.800M4.500 10A8.500 8.500 0 0 1 19.500 10M12 14.700v2.800";

    private static Drawable keyBackground() {
        return MaktubSkin.isHyperOs() ? new GlassKey() : new EntryStyle.Fill(EntryStyle.pick(MaktubTokens.FIELD, MaktubTokens.SHEET, MaktubTokens.NAV), 40);
    }

    /** HyperOS: a half transparent circle with a light rim over the gradient. */
    private static class GlassKey extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        public void draw(@NonNull Canvas canvas) {
            final Rect b = getBounds();
            final float radius = Math.min(b.width(), b.height()) / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(MaktubTokens.color(MaktubTokens.NAV));
            canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), radius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(MaktubTokens.color(MaktubTokens.RIM));
            canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), radius - dp(1) / 2f, paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private void setNextFocus(View view, @IdRes int nextId) {
        view.setNextFocusForwardId(nextId);
        if (Build.VERSION.SDK_INT >= 22) {
            view.setAccessibilityTraversalBefore(nextId);
        }
    }

    public void setDelegate(PasscodeViewDelegate delegate) {
        this.delegate = delegate;
    }

    protected boolean isAppLock() {
        return true;
    }

    protected void processDone(boolean fingerprint) {
        if (dismissing || getVisibility() != VISIBLE) return;
        if (!fingerprint) {
            if (SharedConfig.passcodeRetryInMs > 0) {
                return;
            }
            String password = "";
            if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PIN) {
                password = passwordEditText2.getString();
            } else if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD) {
                password = passwordEditText.getText().toString();
            }
            if (password.length() == 0) {
                onPasscodeError();
                return;
            }
            if (!SharedConfig.checkPasscode(password)) {
                SharedConfig.increaseBadPasscodeTries();
                if (SharedConfig.passcodeRetryInMs > 0) {
                    checkRetryTextView();
                }
                passwordEditText.setText("");
                passwordEditText2.eraseAllCharacters(true);
                onPasscodeError();
                return;
            }
        }
        dismissing = true;
        onPause();
        SharedConfig.badPasscodeTries = 0;
        passwordEditText.clearFocus();
        AndroidUtilities.hideKeyboard(passwordEditText);

        if (isAppLock() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && FingerprintController.isKeyReady() && FingerprintController.checkDeviceFingerprintsChanged()) {
            FingerprintController.deleteInvalidKey();
        }

        if (isAppLock()) {
            SharedConfig.appLocked = false;
        }
        SharedConfig.saveConfig();
        if (isAppLock()) {
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.didSetPasscode);
        }
        setOnTouchListener(null);
        if (delegate != null) {
            delegate.didAcceptedPassword(this);
        }

        hide(true);
    }

    /** Cancels a confirmation view without accepting the passcode or unlocking the app. */
    public void dismiss() {
        if (isAppLock() || dismissing) return;
        dismissing = true;
        onPause();
        passwordEditText.clearFocus();
        AndroidUtilities.hideKeyboard(passwordEditText);
        hide(false);
    }

    private void hide(boolean accepted) {
        if (showAnimator != null) {
            showAnimator.cancel();
            showAnimator = null;
        }
        if (imageAnimator != null) {
            imageAnimator.cancel();
            imageAnimator = null;
        }
        if (accepted) {
            imageView.getAnimatedDrawable().setCustomEndFrame(71);
            imageView.getAnimatedDrawable().setCurrentFrame(37, false);
            imageView.playAnimation();
        } else {
            imageView.stopAnimation();
        }

        AndroidUtilities.runOnUIThread(() -> {
            ValueAnimator va = hideAnimator = ValueAnimator.ofFloat(shownT, 0);
            va.addUpdateListener(anm -> {
                shownT = (float) anm.getAnimatedValue();
                onAnimationUpdate(shownT);
                setAlpha(shownT);
            });
            va.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    hideAnimator = null;
                    passwordEditText.setText("");
                    passwordEditText2.eraseAllCharacters(false);
                    setVisibility(View.GONE);
                    onAnimationUpdate(shownT = 0f);
                    setAlpha(0f);
                    onHidden();
                }
            });
            va.setDuration(420);
            va.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            va.start();
        });
    }

    private float shownT;
    protected void onAnimationUpdate(float open) {

    }

    protected void onHidden() {

    }

    private int shiftDp = -12;
    private void shakeTextView(final float x, final int num) {
        if (num == 6) {
            return;
        }
        shiftDp = -shiftDp;
        AndroidUtilities.shakeViewSpring(SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD ? passwordEditText : passwordEditText2, shiftDp);
    }

    private Runnable checkRunnable = new Runnable() {
        @Override
        public void run() {
            checkRetryTextView();
        }
    };
    private int lastValue;

    private void checkRetryTextView() {
        long currentTime = SystemClock.elapsedRealtime();
        if (currentTime > SharedConfig.lastUptimeMillis) {
            SharedConfig.passcodeRetryInMs -= (currentTime - SharedConfig.lastUptimeMillis);
            if (SharedConfig.passcodeRetryInMs < 0) {
                SharedConfig.passcodeRetryInMs = 0;
            }
        }
        SharedConfig.lastUptimeMillis = currentTime;
        SharedConfig.saveConfig();
        if (SharedConfig.passcodeRetryInMs > 0) {
            int value = Math.max(1, (int) Math.ceil(SharedConfig.passcodeRetryInMs / 1000.0));
            if (value != lastValue) {
                retryTextView.setText(LocaleController.formatString(R.string.TooManyTries, LocaleController.formatPluralString("Seconds", value)));
                lastValue = value;
            }
            if (retryTextView.getVisibility() != VISIBLE) {
                retryTextView.setVisibility(VISIBLE);
                passwordFrameLayout.setVisibility(INVISIBLE);
                showPin(false);
                AndroidUtilities.hideKeyboard(passwordEditText);
            }
            AndroidUtilities.cancelRunOnUIThread(checkRunnable);
            AndroidUtilities.runOnUIThread(checkRunnable, 100);
        } else {
            AndroidUtilities.cancelRunOnUIThread(checkRunnable);
            if (retryTextView.getVisibility() == VISIBLE) {
                retryTextView.setVisibility(INVISIBLE);
                passwordFrameLayout.setVisibility(VISIBLE);
                showPin(true);
                if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD) {
                    AndroidUtilities.showKeyboard(passwordEditText);
                }
            }
        }
    }

    private void onPasscodeError() {
        BotWebViewVibrationEffect.NOTIFICATION_ERROR.vibrate();
        shakeTextView(2, 0);
    }

    int resumeCount = 0;
    public void onResume() {
        if (dismissing) return;
        checkRetryTextView();
        if (retryTextView.getVisibility() != VISIBLE) {
            if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD) {
                if (passwordEditText != null) {
                    passwordEditText.requestFocus();
                    AndroidUtilities.showKeyboard(passwordEditText);
                }
                AndroidUtilities.runOnUIThread(() -> {
                    if (!dismissing && isAttachedToWindow() && retryTextView.getVisibility() != VISIBLE && passwordEditText != null) {
                        passwordEditText.requestFocus();
                        AndroidUtilities.showKeyboard(passwordEditText);
                    }
                }, 200);
            }
            checkFingerprint();
        }
    }

    public boolean onBackPressed() {
        if (keyboardNotifier != null && keyboardNotifier.keyboardVisible()) {
            AndroidUtilities.hideKeyboard(passwordEditText);
            return false;
        }
        return true;
    }

    public void onPause() {
        AndroidUtilities.cancelRunOnUIThread(checkRunnable);
    }

    private KeyboardNotifier keyboardNotifier;
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();

        if (isAppLock()) {
            NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.didGenerateFingerprintKeyPair);
            NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.passcodeDismissed);
        }

        if (keyboardNotifier == null && getParent() instanceof View) {
            keyboardNotifier = new KeyboardNotifier((View) getParent(), keyboardHeight -> {
                if (getContext() == null) return;
                final boolean landscape = getContext().getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
                keyboardHeight -= AndroidUtilities.navigationBarHeight;
                if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD) {
                    passwordFrameLayout.animate().translationY(keyboardHeight <= dp(20) ? 0 : (getHeight() - keyboardHeight) / 2f - passwordFrameLayout.getHeight() / (landscape ? 1f : 2f) - passwordFrameLayout.getTop()).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).start();
                    imageView.animate().alpha(keyboardHeight <= dp(20) ? 1f : 0f).setDuration(320).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                }
            });
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        onPause();
        dismissing = true;
        if (showAnimator != null) showAnimator.cancel();
        if (imageAnimator != null) imageAnimator.cancel();
        if (hideAnimator != null) {
            hideAnimator.removeAllListeners();
            hideAnimator.cancel();
            hideAnimator = null;
        }

        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.didGenerateFingerprintKeyPair);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.passcodeDismissed);
    }

    private boolean pinShown = true;
    private ValueAnimator pinAnimator;
    private void showPin(boolean show) {
        if (pinAnimator != null) {
            pinAnimator.cancel();
        }
        pinShown = show;
        pinAnimator = ValueAnimator.ofFloat(numbersFrameLayout.getAlpha(), show ? 1f : 0f);
        pinAnimator.addUpdateListener(anm -> {
            final float t = (float) anm.getAnimatedValue();
            numbersFrameLayout.setScaleX(AndroidUtilities.lerp(.8f, 1f, t));
            numbersFrameLayout.setScaleY(AndroidUtilities.lerp(.8f, 1f, t));
            numbersFrameLayout.setAlpha(AndroidUtilities.lerp(0f, 1f, t));


            passwordEditText2.setAlpha(AndroidUtilities.lerp(0f, 1f, t));
        });
        pinAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                final float t = show ? 1f : 0f;
                numbersFrameLayout.setScaleX(AndroidUtilities.lerp(.8f, 1f, t));
                numbersFrameLayout.setScaleY(AndroidUtilities.lerp(.8f, 1f, t));
                numbersFrameLayout.setAlpha(AndroidUtilities.lerp(0f, 1f, t));


                passwordEditText2.setAlpha(AndroidUtilities.lerp(0f, 1f, t));
            }
        });
        pinAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        pinAnimator.setDuration(320);
        pinAnimator.start();
    }

    protected void checkFingerprint() {
        if (dismissing) return;
        if (Build.VERSION.SDK_INT < 23) {
            return;
        }
        Activity parentActivity = AndroidUtilities.findActivity(getContext());
        if (parentActivity != null && fingerprintView.getVisibility() == VISIBLE && !ApplicationLoader.mainInterfacePaused && (!(parentActivity instanceof LaunchActivity) || ((LaunchActivity) parentActivity).allowShowFingerprintDialog(this))) {
            try {
                if (BiometricManager.from(getContext()).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS && FingerprintController.isKeyReady() && !FingerprintController.checkDeviceFingerprintsChanged()) {
                    final Executor executor = ContextCompat.getMainExecutor(getContext());
                    BiometricPrompt prompt = new BiometricPrompt(LaunchActivity.instance, executor, new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationError(int errMsgId, @NonNull CharSequence errString) {
                            FileLog.d("PasscodeView onAuthenticationError " + errMsgId + " \"" + errString + "\"");
                            showPin(true);
                        }

                        @Override
                        public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                            FileLog.d("PasscodeView onAuthenticationSucceeded");
                            processDone(true);
                        }

                        @Override
                        public void onAuthenticationFailed() {
                            FileLog.d("PasscodeView onAuthenticationFailed");
                            showPin(true);
                        }
                    });
                    final BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                            .setTitle(LocaleController.getString(R.string.UnlockToUse))
                            .setNegativeButtonText(LocaleController.getString(R.string.UsePIN))
                            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                            .build();
                    prompt.authenticate(promptInfo);
                    showPin(false);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }

    public void onShow(boolean fingerprint, boolean animated) {
        onShow(fingerprint, animated, -1, -1, null, null);
    }

    protected boolean hasFingerprint() {
        Activity parentActivity = AndroidUtilities.findActivity(getContext());
        if (Build.VERSION.SDK_INT >= 23 && parentActivity != null && SharedConfig.useFingerprintLock) {
            try {
                FingerprintManagerCompat fingerprintManager = FingerprintManagerCompat.from(ApplicationLoader.applicationContext);
                return fingerprintManager.isHardwareDetected() && fingerprintManager.hasEnrolledFingerprints() && FingerprintController.isKeyReady() && !FingerprintController.checkDeviceFingerprintsChanged();
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
        return false;
    }

    private void checkFingerprintButton() {
        boolean hasFingerprint = hasFingerprint();
        fingerprintView.setVisibility(hasFingerprint ? VISIBLE : GONE);
        if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD) {
            fingerprintImage.setVisibility(fingerprintView.getVisibility());
        }
        titleView.setText(subtitle != null ? subtitle : LocaleController.getString(SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD ? R.string.EnterPassword : R.string.EnterPIN));
        subtitleView.setText(title);
    }

    public void onShow(boolean fingerprint, boolean animated, int x, int y, Runnable onShow, Runnable onStart) {
        if (getVisibility() != VISIBLE) dismissing = false;
        checkFingerprintButton();
        checkRetryTextView();
        Activity parentActivity = AndroidUtilities.findActivity(getContext());
        if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD) {
            if (!animated && retryTextView.getVisibility() != VISIBLE && passwordEditText != null) {
                passwordEditText.requestFocus();
                AndroidUtilities.showKeyboard(passwordEditText);
            }
        } else {
            if (parentActivity != null) {
                View currentFocus = parentActivity.getCurrentFocus();
                if (currentFocus != null) {
                    currentFocus.clearFocus();
                    AndroidUtilities.hideKeyboard(parentActivity.getCurrentFocus());
                }
            }
        }
        if (getVisibility() == View.VISIBLE) {
            return;
        }
        setTranslationY(0);
        updateColors();


        if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PIN) {
            if (retryTextView.getVisibility() != VISIBLE) {
                numbersFrameLayout.setVisibility(VISIBLE);
            }
            passwordEditText.setVisibility(GONE);
            passwordEditText2.setVisibility(VISIBLE);
            checkImage.setVisibility(GONE);
            fingerprintImage.setVisibility(GONE);
        } else if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD) {
            passwordEditText.setFilters(new InputFilter[0]);
            passwordEditText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            numbersFrameLayout.setVisibility(GONE);
            passwordEditText.setFocusable(true);
            passwordEditText.setFocusableInTouchMode(true);
            passwordEditText.setVisibility(VISIBLE);
            passwordEditText2.setVisibility(GONE);
            checkImage.setVisibility(VISIBLE);
            fingerprintImage.setVisibility(fingerprintView.getVisibility());
        }
        setVisibility(VISIBLE);
        passwordEditText.setTransformationMethod(PasswordTransformationMethod.getInstance());
        passwordEditText.setText("");
        passwordEditText2.eraseAllCharacters(false);
        if (animated) {
            setAlpha(0.0f);
            getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    if (dismissing || !isAttachedToWindow()) return;
                    setAlpha(1.0f);
                    imageView.getAnimatedDrawable().setCurrentFrame(0, false);
                    imageView.getAnimatedDrawable().setCustomEndFrame(37);
                    imageView.playAnimation();
                    showPin(true);
                    AndroidUtilities.runOnUIThread(() -> {
                        try {
                            imageView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                        } catch (Exception ignore) {}
                    }, 350);
                    AnimatorSet animatorSet = showAnimator = new AnimatorSet();
                    ArrayList<Animator> animators = new ArrayList<>();
                    int w = isAppLock() ? AndroidUtilities.displaySize.x : getMeasuredWidth();
                    int h = isAppLock() ? AndroidUtilities.displaySize.y + (Build.VERSION.SDK_INT >= 21 ? AndroidUtilities.statusBarHeight : 0) : getMeasuredHeight();
                    if (Build.VERSION.SDK_INT >= 21) {
                        double d1 = Math.sqrt((w - x) * (w - x) + (h - y) * (h - y));
                        double d2 = Math.sqrt(x * x + (h - y) * (h - y));
                        double d3 = Math.sqrt(x * x + y * y);
                        double d4 = Math.sqrt((w - x) * (w - x) + y * y);
                        double finalRadius = Math.max(Math.max(Math.max(d1, d2), d3), d4);

                        innerAnimators.clear();

                        for (int a = 0, N = numbersFrameLayout.getChildCount(); a < N; a++) {
                            View child = numbersFrameLayout.getChildAt(a);
//                            if (!(child instanceof TextView || child instanceof ImageView)) {
//                                continue;
//                            }
                            child.setScaleX(0.7f);
                            child.setScaleY(0.7f);
                            child.setAlpha(0.0f);
                            InnerAnimator innerAnimator = new InnerAnimator();
                            child.getLocationInWindow(pos);
                            int buttonX = pos[0] + child.getMeasuredWidth() / 2;
                            int buttonY = pos[1] + child.getMeasuredHeight() / 2;
                            innerAnimator.startRadius = (float) Math.sqrt((x - buttonX) * (x - buttonX) + (y - buttonY) * (y - buttonY)) - AndroidUtilities.dp(40);

                            AnimatorSet animatorSetInner;
                            if (a != -1) {
                                animatorSetInner = new AnimatorSet();
                                animatorSetInner.playTogether(
                                        ObjectAnimator.ofFloat(child, View.SCALE_X, 1.0f),
                                        ObjectAnimator.ofFloat(child, View.SCALE_Y, 1.0f));
                                animatorSetInner.setDuration(140);
                                animatorSetInner.setInterpolator(new DecelerateInterpolator());
                            } else {
                                animatorSetInner = null;
                            }

                            innerAnimator.animatorSet = new AnimatorSet();
                            innerAnimator.animatorSet.playTogether(
                                ObjectAnimator.ofFloat(child, View.SCALE_X, a == -1 ? 0.9f : 0.6f, a == -1 ? 1.0f : 1.04f),
                                ObjectAnimator.ofFloat(child, View.SCALE_Y, a == -1 ? 0.9f : 0.6f, a == -1 ? 1.0f : 1.04f),
                                ObjectAnimator.ofFloat(child, View.ALPHA, 0.0f, 1.0f)
                            );
                            innerAnimator.animatorSet.addListener(new AnimatorListenerAdapter() {
                                @Override
                                public void onAnimationEnd(Animator animation) {
                                    if (animatorSetInner != null) {
                                        animatorSetInner.start();
                                    }
                                }
                            });
                            innerAnimator.animatorSet.setDuration(a == -1 ? 232 : 200);
                            innerAnimator.animatorSet.setInterpolator(new DecelerateInterpolator());
                            innerAnimators.add(innerAnimator);
                        }

//                        animators.add(ViewAnimationUtils.createCircularReveal(backgroundFrameLayout, x, y, 0, (float) finalRadius));
                        animators.add(ObjectAnimator.ofFloat(backgroundFrameLayout, View.ALPHA, 0.0f, 1.0f));
                        ValueAnimator animator = ValueAnimator.ofFloat(0, 1f);
                        animators.add(animator);
                        animator.addUpdateListener(animation -> {
                            float fraction = animation.getAnimatedFraction();
                            double rad = finalRadius * fraction;

                            for (int a = 0; a < innerAnimators.size(); a++) {
                                InnerAnimator innerAnimator = innerAnimators.get(a);
                                if (innerAnimator.startRadius > rad) {
                                    continue;
                                }
                                innerAnimator.animatorSet.start();
                                innerAnimators.remove(a);
                                a--;
                            }
                        });
                        animatorSet.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                        animatorSet.setDuration(500);
                    } else {
                        animatorSet.setDuration(350);
                    }
                    ValueAnimator va = ValueAnimator.ofFloat(shownT, 1);
                    va.addUpdateListener(anm -> onAnimationUpdate(shownT = (float) anm.getAnimatedValue()));
                    va.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            if (!dismissing) onAnimationUpdate(shownT = 1f);
                        }
                    });
                    va.setDuration(420);
                    va.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
                    animators.add(va);

                    animatorSet.playTogether(animators);
                    animatorSet.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            if (dismissing) return;
                            if (onShow != null) {
                                onShow.run();
                            }
                            if (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PASSWORD && retryTextView.getVisibility() != VISIBLE && passwordEditText != null) {
                                passwordEditText.requestFocus();
                                AndroidUtilities.showKeyboard(passwordEditText);
                            }
                        }
                    });
                    animatorSet.start();

                    AnimatorSet animatorSet2 = imageAnimator = new AnimatorSet();
                    animatorSet2.setDuration(332);

                    float ix;
                    if (!AndroidUtilities.isTablet() && getContext().getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) {
                        ix = (SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PIN ? w / 2f : w) / 2 - dp(lockSize()) / 2f;
                    } else {
                        ix = w / 2f - dp(lockSize()) / 2f;
                    }

                    animatorSet2.playTogether(
                        ObjectAnimator.ofFloat(imageView, View.TRANSLATION_X, x - dp(lockSize()) / 2f, ix),
                        ObjectAnimator.ofFloat(imageView, View.TRANSLATION_Y, y - dp(lockSize()) / 2f, imageY),
                        ObjectAnimator.ofFloat(imageView, View.SCALE_X, 0.5f, 1.0f),
                        ObjectAnimator.ofFloat(imageView, View.SCALE_Y, 0.5f, 1.0f)
                    );
                    animatorSet2.setInterpolator(CubicBezierInterpolator.EASE_OUT);
                    animatorSet2.start();
                }
            });
            requestLayout();
        } else {
            setAlpha(1.0f);
            onAnimationUpdate(shownT = 1f);
            imageView.setScaleX(1.0f);
            imageView.setScaleY(1.0f);
            imageView.stopAnimation();
            imageView.getAnimatedDrawable().setCurrentFrame(38, false);
            if (onShow != null) {
                onShow.run();
            }
        }

        setOnTouchListener((v, event) -> true);
    }

    private void showFingerprintError(CharSequence error) {
        BotWebViewVibrationEffect.NOTIFICATION_ERROR.vibrate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec), height = MeasureSpec.getSize(heightMeasureSpec);
        final boolean pin = SharedConfig.passcodeType == SharedConfig.PASSCODE_TYPE_PIN;
        final boolean landscape = !AndroidUtilities.isTablet() && width > height;
        final int top = isAppLock() || height >= AndroidUtilities.displaySize.y ? AndroidUtilities.statusBarHeight : 0;
        final int bottom = Math.max(AndroidUtilities.navigationBarHeight, dp(12));
        final int available = Math.max(0, height - top - bottom);

        final int lock = dp(lockSize() + 16);
        final int header = dp(titleHeight() + dotsMargin()) + (pin ? dp(14 + 12 + 40) : dp(EntryStyle.fieldHeight() + 12 + 40));
        final int headerWidth = landscape && pin ? width / 2 : width;
        final int gapY = dp(KEY_MARGIN_Y), belowHeader = dp(12);
        final int keysSpace = landscape ? available - dp(16) : available - lock - header - belowHeader;
        final int key = Math.max(dp(36), Math.min(dp(keySize()), (keysSpace - 3 * gapY) / 4));
        final int gapX = dp(keyMargin()) + (dp(keySize()) - key) / 2;
        final int padHeight = 4 * key + 3 * gapY, padWidth = 3 * key + 2 * gapX;

        final int headerTop, padTop;
        if (!pin || landscape) {
            headerTop = top + Math.max(0, (available - lock - header) / 2);
            padTop = top + Math.max(0, (available - padHeight) / 2);
        } else if (MaktubSkin.current() == MaktubSkin.DEFAULT || AndroidUtilities.isTablet()) {
            headerTop = top + Math.max(0, (available - lock - header - belowHeader - padHeight) / 2);
            padTop = headerTop + lock + header + belowHeader;
        } else {
            // the keypad within reach of the thumb, the title in the middle of the rest
            final int free = Math.max(0, available - lock - header - padHeight);
            final int under = Math.min(dp(EntryStyle.pick(0, 36, 44)), free / 4);
            padTop = top + available - under - padHeight;
            headerTop = top + (padTop - top - lock - header) / 2;
        }
        imageY = headerTop;
        if (imageAnimator == null || !imageAnimator.isRunning()) {
            imageView.setTranslationX((headerWidth - dp(lockSize())) / 2f);
            imageView.setTranslationY(imageY);
        }

        LayoutParams lp = (LayoutParams) passwordFrameLayout.getLayoutParams();
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.width = headerWidth;
        lp.height = header;
        lp.topMargin = headerTop + lock;

        lp = (LayoutParams) numbersFrameLayout.getLayoutParams();
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.width = padWidth;
        lp.height = padHeight;
        lp.topMargin = padTop;
        lp.leftMargin = landscape ? width / 2 + (width / 2 - padWidth) / 2 : (width - padWidth) / 2;

        for (int a = 0; a < 12; a++) {
            final int num = a == 0 ? 10 : a == 10 ? 9 : a == 11 ? 11 : a - 1; // fingerprint, 0, backspace
            lp = (LayoutParams) numberFrameLayouts.get(a).getLayoutParams();
            lp.width = lp.height = key;
            lp.topMargin = (key + gapY) * (num / 3);
            lp.leftMargin = (key + gapX) * (num % 3);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private int[] pos = new int[2];


    public static class PasscodeButton extends FrameLayout {

        private final ImageView imageView;
        private final TextView textView1;

        public PasscodeButton(@NonNull Context context) {
            super(context);

            imageView = new ImageView(context);
            imageView.setScaleType(ImageView.ScaleType.CENTER);
            imageView.setImageResource(R.drawable.fingerprint);
            addView(imageView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));

            textView1 = new TextView(context);
            textView1.setTypeface(MaktubFonts.weight(EntryStyle.pick(500, 500, 400)));
            textView1.setTextSize(TypedValue.COMPLEX_UNIT_DIP, EntryStyle.pick(26, 28, 32));
            textView1.setGravity(Gravity.CENTER);
            addView(textView1, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));
            updateColors();
        }

        public void setImage(Drawable icon) {
            imageView.setVisibility(View.VISIBLE);
            textView1.setVisibility(View.GONE);
            imageView.setImageDrawable(icon);
        }

        public void setNum(int num) {
            imageView.setVisibility(View.GONE);
            textView1.setVisibility(View.VISIBLE);
            textView1.setText("" + num);
        }

        public void updateColors() {
            final int color = MaktubTokens.color(MaktubTokens.ON_SURFACE);
            textView1.setTextColor(color);
            imageView.setColorFilter(color);
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.Button");
        }
    }
}
