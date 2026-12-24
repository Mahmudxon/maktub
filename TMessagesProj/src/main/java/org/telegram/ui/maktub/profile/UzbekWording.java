package org.telegram.ui.maktub.profile;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Corrections of Telegram's Uzbek cloud language pack, which wins over strings.xml: one word for a call through the whole app
 * and a few slips. Every correction needs the wrong text to be there, so other languages and a corrected pack stay as they are.
 */
public final class UzbekWording {

    private static final Pattern CALL = Pattern.compile("(Ch|ch|CH)(?:aqiruv|AQIRUV)((?:ga|GA)(?!\\p{L})|(?=i))?");

    /** key, wrong, right */
    private static final String[][] SLIPS = {
        {"UserRestrictionsSendText", "Matni xabarlar", "Matnli xabarlar"},
        {"GroupNotRestrictBoostersInfo", "uchun uchun", "uchun"},
        {"BroadcastGroupConvertInfo", "200 00 dan", "200 000 dan"},
        {"ChannelAdminsInfo", "ustiga borib turing", "ustiga bosib turing"},
        {"EditAdminDeleteMessages", "Boshqalarni xabarini", "Boshqalarning xabarini"},
        {"EnableSomeReactionsInfo", "tasdiqlagan emojilardan", "tasdiqlangan emojilardan"},
        {"MegaPrivateInfo", "Shaxsiy guruhlarga", "Maxfiy guruhlarga"},
        {"PrivacyBirthdayTooOftenMessage", "tugʻilgan kuningiz juda", "tugʻilgan kuningizni juda"},
        {"QRCodeLinkHelpChannelDirect", "istlalgan", "istalgan"},
        {"QRCodeLinkHelpGroup", "Telegramda har kim", "Telegramdagi har kim"},
    };

    private UzbekWording() {}

    public static void apply(HashMap<String, String> strings) {
        if (strings == null) {
            return;
        }
        for (String[] slip : SLIPS) {
            final String value = strings.get(slip[0]);
            if (value != null && value.contains(slip[1])) {
                strings.put(slip[0], value.replace(slip[1], slip[2]));
            }
        }
        for (Map.Entry<String, String> entry : strings.entrySet()) {
            final String value = entry.getValue();
            // the call of a smart contract is not a phone call
            if (value != null && !"WalletContractCall".equals(entry.getKey()) && (value.contains("haqiruv") || value.contains("HAQIRUV"))) {
                entry.setValue(call(value));
            }
        }
    }

    /** "chaqiruv" to "qoʻngʻiroq" with its endings: -ga becomes -qa, and q softens before a vowel */
    static String call(String text) {
        final Matcher matcher = CALL.matcher(text);
        final StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            final String ending = matcher.group(2);
            String word = "qoʻngʻiro" + (ending == null ? "q" : ending.isEmpty() ? "gʻ" : "qqa");
            if ("CH".equals(matcher.group(1))) {
                word = word.toUpperCase(java.util.Locale.ROOT);
            } else if ("Ch".equals(matcher.group(1))) {
                word = "Q" + word.substring(1);
            }
            matcher.appendReplacement(result, word);
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
