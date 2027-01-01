package org.telegram.ui.maktub.guard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LoginCodeTest {

    private static void code(String expected, String text) {
        final int[] found = LoginCode.find(text, null, false);
        assertNotNull(text, found);
        assertEquals(expected, text.substring(found[0], found[1]));
    }

    private static void none(String text) {
        assertNull(text, LoginCode.find(text, null, false));
    }

    @Test
    public void codesInManyLanguages() {
        code("12345", "Login code: 12345. Do not give this code to anyone, even if they say they are from Telegram!\n\n❗️This code can be used to log in to your Telegram account. We never ask it for anything else.\n\nIf you didn't request this code by trying to log in on another device, simply ignore this message.");
        code("54321", "Код для входа в Telegram: 54321. Не давайте код никому, даже если его требуют от имени Telegram!\n\n❗️Этот код используется для входа в Ваш аккаунт в Telegram.");
        code("40718", "Kirish kodi: 40718. Bu kodni hech kimga bermang, hatto o‘zini Telegram xodimi desa ham!");
        code("40718", "Кириш коди: 40718. Бу кодни ҳеч кимга берманг!");
        code("91827", "Giriş kodu: 91827. Bu kodu kimseyle paylaşmayın!");
        code("11223", "Code de connexion : 11223. Ne donnez ce code à personne !");
        code("33445", "登录代码：33445。请勿将此代码告诉任何人");
        code("33445", "登录代码33445。请勿将此代码告诉任何人");
        code("33445", "ログインコード: 33445。このコードを誰にも教えないでください");
        code("67890", "로그인 코드: 67890. 누구에게도 이 코드를 알려주지 마세요!");
        code("۱۲۳۴۵", "کد ورود: ۱۲۳۴۵. این کد را به هیچ‌کس ندهید!");
        code("12345", "رمز تسجيل الدخول: \u200e12345\u200f. لا تعطِ هذا الرمز لأي شخص");
        code("12345", "קוד כניסה: 12345. אל תיתנו את הקוד לאף אחד");
    }

    /** As it came to a phone, with other digits. */
    @Test
    public void realMessageWithSixDigits() {
        code("480516", "Login code: 480516. Do not give this code to anyone, even if they say they are from Telegram!\n\n❗️This code can be used to log in to your Telegram account. We never ask it for anything else.\n\nIf you didn't request this code by trying to log in on another device, simply ignore this message.");
    }

    @Test
    public void otherShapesOfACode() {
        code("123-45", "Login code: 123-45. Do not give this code to anyone");
        code("123456", "Login code: 123456");
        code("12345", "Login code:12345");
        code("12345", "12345\nis your login code");
        code("12345", "Your login code:\n\n12345\n\nDo not share it.");
        code("12345", "Dear Ali, your login code is 12345. Do not give it to anyone.");
        code("12345", "Login code: “12345”. Do not give it to anyone.");
        final String marked = "Hello. Here it is, the one 12345, as asked.";
        final int at = marked.indexOf("12345");
        assertNull(LoginCode.find(marked, null, false));
        assertNotNull(LoginCode.find(marked, new int[]{0, 5, at, at + 5}, true));
        assertNull(LoginCode.find(marked, new int[]{0, marked.length()}, true));
    }

    @Test
    public void codeOfMyTelegramOrg() {
        code("qs2DkuAVgtA", "Web login code. Dear Ali, we received a request from your account to log in on my.telegram.org. This is your login code:\nqs2DkuAVgtA\n\nDo not give this code to anyone, even if they say they're from Telegram!");
        code("Xk_8-dQwPz1", "Код для входа на сайт. Вот Ваш код:\n\n Xk_8-dQwPz1 \n\nНикому его не давайте.");
        none("Our new site:\nTelegram\nis open");
        none("Read more here:\nhttps://telegram.org/blog");
    }

    @Test
    public void loginNoticesAreNoCodes() {
        none("New login. Dear Ali, we detected a login into your account from a new device on 31/12/2026 at 12:34:56 UTC.\n\nDevice: Telegram Android 13.4.6 (63245), Pixel 7\nLocation: Tashkent, Uzbekistan (IP = 91.203.44.12)\n\nIf this wasn't you, you can terminate that session in Settings > Devices.");
        none("Новый вход. Мы обнаружили вход в Ваш аккаунт с нового устройства 31.12.2026 в 12:34.\n\nУстройство: Web K\nМестоположение: Ташкент");
        none("Yangi kirish.\n\nQurilma: 12345\nManzil: Toshkent (IP = 91.203.44.12)");
        none("Incomplete login attempt. Someone entered a correct code on 31/12/2026 at 12:34:56 UTC but did not enter the password.");
        none("New login\n\nDevice: Telegram Desktop build 52310, Windows 11\nLocation: Tashkent, Uzbekistan");
    }

    @Test
    public void newsAndPaymentsAreNoCodes() {
        none("Telegram now has 95000 new stickers. Update the app to see them.");
        none("You received 10000 Stars. Thank you!");
        none("Refund: 50000 UZS was sent to your card.");
        none("Your balance is $12345.");
        none("Your balance is 50000.");
        none("Price: 12345.67");
        none("Call us: +99890 123-45-67");
        none("Join t.me/vote/12345. It is open to all.");
        none("Update 13.4.6 (63245) is out.");
        none("Happy New Year 2027!");
        none("Date: 31-12-26.");
        none("Order: 1234567.");
        none("Order: 1234.");
        none("");
        none(null);
        assertNull(LoginCode.find("The contest has number 12345.", null, true));
    }

    @Test
    public void partOfTheMessage() {
        final String text = "Login code: 12345. Do not give this code to anyone";
        final int[] code = LoginCode.find(text, null, false);
        assertTrue(LoginCode.isGivenAway(text, code, text));
        assertTrue(LoginCode.isGivenAway(text, code, "12345"));
        assertTrue(LoginCode.isGivenAway(text, code, "code: 1234 5"));
        assertTrue(LoginCode.isGivenAway(text, code, "2345"));
        assertFalse(LoginCode.isGivenAway(text, code, "12"));
        assertFalse(LoginCode.isGivenAway(text, code, "Do not give this code"));
        assertFalse(LoginCode.isGivenAway(text, code, ""));
        assertFalse(LoginCode.isGivenAway(text, null, "12345"));
    }
}
