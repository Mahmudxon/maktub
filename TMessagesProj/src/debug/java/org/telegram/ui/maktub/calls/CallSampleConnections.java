package org.telegram.ui.maktub.calls;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.QuickAckDelegate;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.RequestDelegateTimestamp;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.WriteToSocketDelegate;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** Debug builds only: answers the request for the list of calls with made-up ones; the rest goes to the offline manager. */
class CallSampleConnections extends ConnectionsManager {

    /** Never called: the instance is made from the live one, see {@link #install}. */
    private CallSampleConnections() {
        super(0);
    }

    static void install(int account) throws Exception {
        final ConnectionsManager live = ConnectionsManager.getInstance(account);
        if (live instanceof CallSampleConnections) {
            return;
        }
        final Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        final Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        final CallSampleConnections sample = (CallSampleConnections) unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafeField.get(null), CallSampleConnections.class);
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
        sample.sampleAccount = account;
    }

    private int sampleAccount;

    /** The people of the preview, without the account itself. */
    static long[] users(int account) {
        final long self = UserConfig.getInstance(account).getClientUserId();
        final java.util.ArrayList<Long> ids = new java.util.ArrayList<>();
        for (long id = self + 1; id < self + 30; id++) {
            final TLRPC.User user = MessagesController.getInstance(account).getUser(id);
            if (user != null && !user.bot && !user.support) {
                ids.add(id);
            }
        }
        final long[] result = new long[ids.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = ids.get(i);
        }
        return result;
    }

    private static TLRPC.TL_messages_messages calls(int account, boolean first) {
        final TLRPC.TL_messages_messages result = new TLRPC.TL_messages_messages();
        if (!first) {
            return result;
        }
        final long[] users = users(account);
        final long self = UserConfig.getInstance(account).getClientUserId();
        // person, 0 incoming 1 outgoing 2 missed 3 cancelled, video, minutes ago
        final int[][] rows = {{0, 0, 0, 25}, {1, 2, 0, 90}, {1, 2, 0, 95}, {2, 1, 1, 190}, {3, 3, 0, 1500}, {4, 0, 1, 1700}, {0, 1, 0, 1900}, {5, 2, 1, 5200}, {2, 0, 0, 8800}, {3, 1, 0, 12000}};
        int id = 1000;
        for (int[] row : rows) {
            final long user = users[row[0] % users.length];
            final boolean out = row[1] == 1 || row[1] == 3;
            final TLRPC.TL_message message = new TLRPC.TL_message();
            message.id = id--;
            message.out = out;
            message.date = (int) (System.currentTimeMillis() / 1000) - row[3] * 60;
            message.from_id = new TLRPC.TL_peerUser();
            message.from_id.user_id = out ? self : user;
            message.peer_id = new TLRPC.TL_peerUser();
            message.peer_id.user_id = user;
            final TLRPC.TL_messageActionPhoneCall action = new TLRPC.TL_messageActionPhoneCall();
            action.video = row[2] == 1;
            if (row[1] >= 2) {
                action.reason = new TLRPC.TL_phoneCallDiscardReasonMissed();
            } else {
                action.reason = new TLRPC.TL_phoneCallDiscardReasonHangup();
                action.duration = 60 + row[3];
            }
            message.action = action;
            result.messages.add(message);
        }
        return result;
    }

    @Override
    public int sendRequest(TLObject object, RequestDelegate onComplete, RequestDelegateTimestamp onCompleteTimestamp, QuickAckDelegate onQuickAck, WriteToSocketDelegate onWriteToSocket, int flags, int datacenterId, int connectionType, boolean immediate) {
        if (onComplete != null && object instanceof TLRPC.TL_messages_search && ((TLRPC.TL_messages_search) object).filter instanceof TLRPC.TL_inputMessagesFilterPhoneCalls) {
            final TLObject response = calls(sampleAccount, ((TLRPC.TL_messages_search) object).offset_id == 0);
            Utilities.stageQueue.postRunnable(() -> onComplete.run(response, null));
            return 0;
        }
        return super.sendRequest(object, onComplete, onCompleteTimestamp, onQuickAck, onWriteToSocket, flags, datacenterId, connectionType, immediate);
    }
}
