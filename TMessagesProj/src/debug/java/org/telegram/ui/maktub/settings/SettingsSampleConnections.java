package org.telegram.ui.maktub.settings;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.QuickAckDelegate;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.RequestDelegateTimestamp;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.WriteToSocketDelegate;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Debug builds only: answers the requests of the settings screens with made-up data ({@link SettingsSampleData}), so the
 * screens load the way they do with an account. Everything it does not know goes to the real manager, which is offline.
 */
class SettingsSampleConnections extends ConnectionsManager {

    /** Never called: the instance is made from the live one, see {@link #install}. */
    private SettingsSampleConnections() {
        super(0);
    }

    /** Puts the answering manager in place of the account's own; the native side is not started twice. */
    static void install(int account) throws Exception {
        final ConnectionsManager live = ConnectionsManager.getInstance(account);
        if (live instanceof SettingsSampleConnections) {
            return;
        }
        final Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        final Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        final Object unsafe = unsafeField.get(null);
        final SettingsSampleConnections sample = (SettingsSampleConnections) unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafe, SettingsSampleConnections.class);
        for (Class<?> type = ConnectionsManager.class; type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    field.set(sample, field.get(live));
                }
            }
        }
        final Field instances = ConnectionsManager.class.getDeclaredField("Instance");
        instances.setAccessible(true);
        ((ConnectionsManager[]) instances.get(null))[account] = sample;
    }

    @Override
    public int sendRequest(TLObject object, RequestDelegate onComplete, RequestDelegateTimestamp onCompleteTimestamp, QuickAckDelegate onQuickAck, WriteToSocketDelegate onWriteToSocket, int flags, int datacenterId, int connectionType, boolean immediate) {
        TLObject answer = null;
        try {
            answer = SettingsSampleData.answer(object);
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (answer == null) {
            return super.sendRequest(object, onComplete, onCompleteTimestamp, onQuickAck, onWriteToSocket, flags, datacenterId, connectionType, immediate);
        }
        final TLObject response = answer;
        Utilities.stageQueue.postRunnable(() -> {
            if (onComplete != null) {
                onComplete.run(response, null);
            } else if (onCompleteTimestamp != null) {
                onCompleteTimestamp.run(response, null, System.currentTimeMillis());
            }
        });
        return 0;
    }
}
