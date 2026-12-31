package org.telegram.ui.maktub.feed;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.ui.ActionBar.BaseFragment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;

/** Debug builds only: the design's sample posts, one page of every kind, without an account or the network. */
final class SampleFeedSource extends FeedSource {

    private static final int BLUE = 0, TEAL = 1, GREEN = 2, AMBER = 3, ORANGE = 4, PINK = 5, VIOLET = 6;

    /** ready, loading, empty, offline, error, chip (offline with pages), fresh (new posts wait). */
    private final String mode;
    private final ArrayList<FeedItem> all = new ArrayList<>();
    private int number;

    SampleFeedSource(String mode) {
        this.mode = mode == null ? "ready" : mode;
        build();
    }

    // MARK: the source

    @Override
    void start() {
        switch (mode) {
            case "loading": state = LOADING; break;
            case "empty": state = EMPTY; break;
            case "offline": state = OFFLINE; break;
            case "error": state = ERROR; break;
            default:
                state = READY;
                offline = "chip".equals(mode);
                items.addAll(all);
        }
        changed();
        if ("fresh".equals(mode) && listener != null) listener.onNewPosts(7);
    }

    @Override
    void destroy() {
    }

    @Override
    void loadMore() {
    }

    @Override
    void refresh() {
        refreshing = true;
        items.clear();
        state = LOADING;
        changed();
        AndroidUtilities.runOnUIThread(() -> {
            refreshing = false;
            state = READY;
            items.addAll(all);
            changed();
        }, 900);
    }

    @Override
    void showSeen() {
        refresh();
    }

    @Override
    void onSettled(FeedItem item) {
        FileLog.d("maktub feed sample: settled " + item.key);
        // Late on purpose, with the page on screen: nothing on it may move.
        if (item.reply == null || item.reply.state != FeedReply.WAITING) return;
        AndroidUtilities.runOnUIThread(() -> {
            item.reply.state = item.reply.text.isEmpty() ? FeedReply.GONE : FeedReply.READY;
            updated(item);
        }, 2500);
    }

    @Override
    void react(BaseFragment fragment, FeedItem item, String emoji) {
        TelegramFeedSource.applyReaction(item, FeedStyle.sameEmoji(item.myReaction, emoji) ? null : emoji);
        updated(item);
    }

    @Override
    void join(BaseFragment fragment, FeedItem item) {
        item.joined = !item.joined;
        updated(item);
    }

    @Override
    void save(FeedItem item) {
        item.saved = !item.saved;
        updated(item);
    }

    @Override
    ArrayList<String> allowedReactions(FeedItem item) {
        final ArrayList<String> result = new ArrayList<>();
        for (String[] quick : FeedStyle.QUICK) result.add(quick[0]);
        return result;
    }

    @Override
    boolean isSample() {
        return true;
    }

    // MARK: the posts

    private void build() {
        FeedItem item = post("Yangiliklar", AMBER, 2 * 60, "Poytaxtga qor keldi\n\nPoytaxtda kechasi mavsumning birinchi qalin qori yog'di. Sinoptiklar yog'ingarchilik ertaga tushgacha davom etishini, havo esa kechqurun sovishini aytmoqda.\n\nYo'l xizmatlari asosiy ko'chalarni tunda tozalay boshladi. Haydovchilarga masofani saqlash, piyodalarga esa sirpanchiq zinapoyalarda ehtiyot bo'lish tavsiya etiladi.\n\nBugun olgan suratlaringizni izohlarda yuboring, eng yaxshilarini kanalda e'lon qilamiz.");
        photo(item, "qor.webp", 824, 1784);
        numbers(item, 1240, 84, 312, 18000);

        item = post("Texno kun", TEAL, 3 * 60, "Batareya kechgacha yetmayaptimi? Uchta sozlamani tekshiring\n\nBirinchisi ekran yorqinligi. Quvvatning katta qismini ekran sarflaydi.");
        recommend(item, "Maktub yangiliklari");
        numbers(item, 534, 62, 41, 6100);

        item = story("Kamola Rahimova", GREEN, 40, "Ertalabki qahva va sokin shahar", 3, 1);
        photo(item, "qahva.webp", 824, 1784);

        item = post("Tog' yo'llari va ko'llar | Rasmiy sayohat kanali", GREEN, 5 * 60, "Ko'l bo'yida tong\n\nTongni ko'l bo'yida kutib olish uchun yo'lga kechasi soat uchda chiqdik. Yo'l besh soat, o'rtada ikki marta to'xtash mumkin.\n\nEng yaxshi ko'rinish sharqiy qirg'oqdagi qarag'aylar orasidan ochiladi: quyosh cho'qqilar ortidan chiqib, suvga tushadi.\n\nIssiq kiyim, termos va zaxira batareya oling. Tongda suv bo'yi shahardagidan ancha sovuq.");
        photo(item, "tog.webp", 824, 1784);
        recommend(item, "Sayohat");
        item.contactName = "Nazira Karimova";
        numbers(item, 862, 41, 77, 9400);

        item = post("Sayohat", ORANGE, 26 * 60, "Registon kechki chiroqda\n\nRegistonga quyosh botishidan yarim soat oldin keling: osmon hali yorug', chiroqlar esa endi yonadi.\n\nShu paytda koshinlardagi ko'k va oltin ranglar eng to'yingan ko'rinadi.\n\nVideoni maydonning janubiy tomonidan, telefonni qo'lda ushlab oldik.");
        video(item, "registon.mp4", "registon.webp", 720, 1558);
        numbers(item, 3120, 97, 540, 52000);

        final String essay = "Diqqat nega tez charchaydi\n\nKun bo'yi ekranga qarab, kechqurun hech narsa qilmagandek his qilasizmi? Sabab ish hajmida emas, almashinishlarda.\n\nHar bir bildirishnoma miyani yangi vazifaga o'tkazadi va qaytish vaqt oladi.\n\nBitta ishni tugatmasdan ikkinchisini boshlamang: shu bitta odat kuningizni o'zgartiradi.\n\nSinab ko'ring: ertalab 50 daqiqa telefonsiz ishlang. Batafsil: maktub.example/diqqat 🙂";
        item = post("Ongli hayot", VIOLET, 7 * 60, essay);
        entity(item, new TLRPC.TL_messageEntityBold(), "almashinishlarda");
        entity(item, new TLRPC.TL_messageEntityItalic(), "yangi vazifaga");
        entity(item, new TLRPC.TL_messageEntityBlockquote(), "Bitta ishni tugatmasdan ikkinchisini boshlamang: shu bitta odat kuningizni o'zgartiradi.");
        entity(item, new TLRPC.TL_messageEntityUrl(), "maktub.example/diqqat");
        numbers(item, 415, 0, 22, 3800);

        item = post("Maktub yangiliklari", BLUE, 28 * 60, "Katlanma telefonlar uchun yangi ko'rinish\n\nKatlanma telefonni ochsangiz, Maktub endi ikki ustunga bo'linadi: chapda chatlar, o'ngda ochiq suhbat.\n\nBo'limlar yon panelga ko'chadi, yozayotgan xabaringiz esa ekran yopilganda ham saqlanib qoladi.\n\nYangi ko'rinish qanday chiqqanini izohlarda yozing.");
        photo(item, "fold.webp", 824, 1784);
        photo(item, "kol_keng.webp", 824, 464);
        photo(item, "registon.webp", 824, 1784);
        numbers(item, 2310, 156, 480, 41000);

        item = post("Tog' yo'llari va ko'llar | Rasmiy sayohat kanali", GREEN, 30 * 60, "Keng manzara");
        photo(item, "kol_keng.webp", 824, 464);
        numbers(item, 98, 0, 4, 2100);
        item.canComment = false;

        item = post("Kitob javoni", PINK, 9 * 60, "Yangi yilgacha o'qib ulgurish mumkin bo'lgan beshta yupqa kitob");
        item.linkSite = "Kitob javoni";
        item.linkTitle = "Beshta yupqa kitob: ro'yxat va qisqa sharhlar";
        item.linkDescription = "Har biri 150 betdan kam, bir oqshomda tugaydi.";
        item.linkUrl = "https://example.com/kitoblar";
        numbers(item, 209, 18, 35, 4400);

        item = post("Yopiq klub", BLUE, 12 * 60, "Faqat a'zolar uchun\n\nBu kanal postlarini saqlash va ulashish yopilgan.");
        photo(item, "qahva.webp", 824, 1784);
        item.noforwards = true;
        numbers(item, 77, 5, 0, 900);

        item = post("Kino kechasi", ORANGE, 15 * 60, "Final sahnasi\n\nHali ko'rmaganlar uchun rasm yopilgan.");
        photo(item, "registon.webp", 824, 1784);
        for (FeedItem.Media media : item.media) media.spoiler = true;
        numbers(item, 640, 33, 12, 7000);

        item = post("Shahar ovozi", TEAL, 16 * 60, "");
        item.fallbackLabel = "📊 Yangi yilni qayerda kutib olasiz?";
        numbers(item, 45, 210, 3, 5200);

        item = story("Aziz Karimov", TEAL, 90, "", 1, 0);
        video(item, "registon.mp4", "registon.webp", 720, 1558);

        // Text posts of every length.
        item = post("Aziz Karimov blogi", BLUE, 20, "Xayrli tong!");
        numbers(item, 88, 12, 3, 700);

        item = post("Kayfiyat", PINK, 25, "🎉🎂🥳");
        numbers(item, 310, 44, 9, 2600);

        item = post("Oshxona", ORANGE, 50, "Oshni buzadigan beshta xato\n\n1. Guruchni oldindan ivitmaslik. Kamida bir soat iliq, tuzli suvda tursin.\n2. Yog'ni yetarli qizdirmaslik\n3. Sabzini mayda to'g'rash: u eriydi va osh shirin bo'lib ketadi\n4. Zirvakni shoshirish\n5. Qopqoqni tez-tez ochish\n\nSizda qaysi biri ko'p uchraydi? 😅");
        numbers(item, 1890, 233, 610, 27000);

        item = post("Shahar ma'muriyati", GREEN, 70, "Bugun poytaxtda:\n\n✅ Metroning yangi bekati soat 9:00 da ochiladi, birinchi kuni yo'l bepul\n🚧 Bog'ishamol ko'chasi kechgacha yopiq, aylanma yo'l belgilangan\n🌧 Tushdan keyin yomg'ir, shamol sekundiga 12 metrgacha\n🎭 Kechqurun markaziy bog'da ochiq konsert\n\nBatafsil: @shahar_yangiliklari, savollar uchun +998 71 200 00 00\n\n#poytaxt #yangiliklar");
        entity(item, new TLRPC.TL_messageEntityMention(), "@shahar_yangiliklari");
        entity(item, new TLRPC.TL_messageEntityPhone(), "+998 71 200 00 00");
        entity(item, new TLRPC.TL_messageEntityHashtag(), "#poytaxt");
        entity(item, new TLRPC.TL_messageEntityHashtag(), "#yangiliklar");
        numbers(item, 420, 31, 150, 19000);

        item = post("Uzun hikoyalar", VIOLET, 90, "Bobom har kuni ertalab soat beshda uyg'onar, hovliga suv separ va eski radiosini yoqar edi. Biz, nevaralar, o'sha radioning xirillashidan uyg'onardik, lekin hech birimiz norozi bo'lmasdik, chunki undan keyin albatta issiq non hidi kelardi. Yillar o'tib tushundim: u bizni uyg'otish uchun emas, uy hech qachon jim qolmasligi uchun shunday qilar ekan. Endi o'zim ham ertalab radio yoqaman. Bolalarim esa telefonlaridan boshini ko'tarib, nega shovqin qilyapsiz, deb so'rashadi. Men kulaman va non yopaman. Balki yigirma yildan keyin ular ham buni eslashar, balki yo'q. Lekin uyimiz jim emas, va bu menga yetadi. Kecha kenja o'g'lim birinchi marta o'zi turib, radioni mendan oldin yoqib qo'yibdi. Hech narsa demadim, faqat choy damladim.");
        numbers(item, 5400, 380, 1200, 88000);

        item = post("Техника кундалиги", TEAL, 100, "Электромобиллар инфратузилмасини ривожлантириш\n\nШаҳарда яна 40 та тез қувватлаш станцияси ўрнатилди. Энди марказдан исталган йўналишда 5 километр ичида камида битта станция бор.\n\n— Нархи: киловатт-соат учун 900 сўм\n— Тўлов: илова орқали\n— Вақти: кеча-кундуз\n\nХарита: maktub.example/xarita");
        entity(item, new TLRPC.TL_messageEntityUrl(), "maktub.example/xarita");
        numbers(item, 640, 52, 88, 12000);

        final StringBuilder essayLong = new StringBuilder("Nega biz kitobni oxirigacha o'qimaymiz\n\n");
        for (int i = 0; i < 6; i++) essayLong.append("Ko'pchilik kitobni uchdan birida tashlab qo'yadi va o'zini ayblaydi. Aslida bu dangasalik emas: miya yangi narsani va'da qilgan muqovadan zavq oladi, keyingi boblar esa sabr so'raydi.\n\nYechim oddiy: kuniga o'n sahifa, har kuni bir vaqtda, telefon boshqa xonada. Ikki haftadan keyin bu odatga aylanadi va siz uni sezmay qolasiz.\n\n");
        item = post("Kitob javoni", PINK, 110, essayLong.toString().trim());
        numbers(item, 720, 64, 95, 15000);

        // Music, several files, a voice message, and an album of photos and videos.
        item = post("Tungi radio", VIOLET, 130, "Kuz kechasi\n\nBugungi yangi yozuv: pianino va yomg'ir. Naushnikda tinglang.");
        audio(item, "kuz.m4a", "Kuz kechasi", "Tungi radio", 42, "tog.webp");
        numbers(item, 930, 48, 210, 16000);

        item = post("Yo'l qo'shiqlari", ORANGE, 140, "Uzoq yo'l uchun uchta kuy");
        audio(item, "tong.m4a", "Tongda yo'lga", "Sardor Qodirov", 14, null);
        audio(item, "yol.m4a", "Dovon oshib, tog' etagidan o'tib, uyga qaytish haqida uzun nomli kuy", "Sardor Qodirov va do'stlari", 30, "registon.webp");
        audio(item, "kuz.m4a", "Kechki shahar", "", 42, null);
        numbers(item, 411, 22, 64, 7200);

        item = post("Shahar ovozi", TEAL, 150, "");
        audio(item, "ovoz.m4a", null, null, 9, null);
        numbers(item, 58, 3, 2, 1900);

        item = post("Sayohat", GREEN, 160, "Uch kun, to'rt kadr\n\nYo'lda olingan rasm va videolar: tongdan kechgacha.");
        photo(item, "tog.webp", 824, 1784);
        video(item, "registon.mp4", "registon.webp", 720, 1558);
        photo(item, "kol_keng.webp", 824, 464);
        photo(item, "qahva.webp", 824, 1784);
        numbers(item, 1502, 71, 130, 24000);

        // Replies: to a text, to a photo, to a deleted post, a long one, and one on a photo whose original comes late.
        item = post("Yangiliklar", AMBER, 170, "Tuzatish: metro ertaga soat 6:00 da ochiladi, 5:00 da emas.");
        reply(item, "Yangiliklar", "Ertaga metro soat 5:00 da ochiladi. Birinchi poyezdlar har o'n daqiqada qatnaydi, bekatlar ro'yxati va yangi jadval quyidagi izohda berilgan.", FeedReply.TEXT, null);
        numbers(item, 340, 25, 90, 14000);

        item = post("Maktub yangiliklari", BLUE, 180, "Ko'pchilik so'radi: ha, bu joyga qishda ham borsa bo'ladi.");
        reply(item, "Tog' yo'llari", "Ko'l bo'yida tong", FeedReply.PHOTO, "tog.webp");
        item.reply.quote = true;
        numbers(item, 120, 9, 14, 5100);

        item = post("Yangiliklar", TEAL, 190, "Yuqoridagi post o'chirildi, chunki undagi ma'lumot tasdiqlanmadi.");
        reply(item, "Yangiliklar", "", FeedReply.TEXT, null);
        item.reply.state = FeedReply.WAITING;
        numbers(item, 61, 14, 2, 3300);

        item = post("Ongli hayot", VIOLET, 200, essay + "\n\n" + essay);
        reply(item, "Kitob javoni", "Nega biz kitobni oxirigacha o'qimaymiz: miya yangi narsani va'da qilgan muqovadan zavq oladi, keyingi boblar esa sabr so'raydi. Yechim oddiy, kuniga o'n sahifa.", FeedReply.VIDEO, "registon.webp");
        numbers(item, 415, 8, 22, 3800);

        item = post("Tog' yo'llari va ko'llar | Rasmiy sayohat kanali", GREEN, 210, "Javob: yo'l ochiq\n\nKecha so'raganlar uchun bugungi surat. Dovondan o'tsa bo'ladi.");
        photo(item, "tog.webp", 824, 1784);
        reply(item, "Tungi radio", "Kuz kechasi \u2013 Tungi radio", FeedReply.MUSIC, null);
        item.reply.state = FeedReply.WAITING;
        numbers(item, 700, 31, 40, 8800);

        item = post("Tungi radio", VIOLET, 220, "Mana davomi");
        audio(item, "kuz.m4a", "Kuz kechasi, 2-qism", "Tungi radio", 42, "tog.webp");
        reply(item, "Tungi radio", "Ovozli xabar", FeedReply.VOICE, null);
        numbers(item, 150, 6, 11, 2700);

        // A rich message with a slideshow, a rich message as an original, and captions over pictures full of words.
        item = post("Moliya kundaligi", GREEN, 230, "");
        rich(item, "tog.webp", "kol_keng.webp", "registon.webp");
        numbers(item, 510, 27, 66, 9900);

        item = post("Moliya kundaligi", GREEN, 240, "Savollarga javob: ha, karta o'smirlarga ham ochiladi.");
        final FeedItem original = new FeedItem(FeedItem.POST, "original");
        rich(original);
        reply(item, "Moliya kundaligi", original.text, FeedReply.PHOTO, "tog.webp");
        item.reply.entities = original.entities;
        numbers(item, 66, 4, 5, 2400);

        item = post("Avto bozor", ORANGE, 250, "Yangi model narxi e'lon qilindi: to'liq jihozlangani qancha turadi\n\nBatafsil shartlar, muddatli to'lov va sinov haydovi haqida postda yozdik.");
        words(item, true);
        numbers(item, 230, 40, 31, 12000);

        item = post("Avto bozor", ORANGE, 260, "Qisqa izoh");
        words(item, false);
        numbers(item, 90, 2, 4, 6000);

        // An album of videos only. In the second the sound is longer than the picture; the third is trimmed off a key frame
        // and its sound is shorter: the player's own repeat froze the picture of such a clip.
        item = post("Sayohat", GREEN, 270, "Uchta video");
        video(item, "klip1.mp4", "tog.webp", 360, 640);
        video(item, "klip2.mp4", "kol_keng.webp", 640, 360);
        video(item, "klip3.mp4", "qahva.webp", 360, 640);
        numbers(item, 75, 3, 6, 2100);

        all.add(new FeedItem(FeedItem.END, "end"));
    }

    private FeedItem item(int type, String author, int tone, int minutesAgo, String text) {
        final FeedItem item = new FeedItem(type, "sample_" + number);
        item.id = ++number;
        item.date = (int) (System.currentTimeMillis() / 1000) - minutesAgo * 60;
        item.author = author;
        item.tone = tone;
        item.text = text;
        item.entities = new ArrayList<>();
        item.joined = true;
        all.add(item);
        return item;
    }

    private FeedItem post(String author, int tone, int minutesAgo, String text) {
        final FeedItem item = item(FeedItem.POST, author, tone, minutesAgo, text);
        item.canComment = true;
        // Two of the made-up chats, for a tap to open; the other channels are "gone".
        item.dialogId = "Yangiliklar".equals(author) ? -8000004L : "Maktub yangiliklari".equals(author) ? -8000008L : -1L;
        return item;
    }

    private FeedItem story(String author, int tone, int minutesAgo, String text, int segments, int segment) {
        final FeedItem item = item(FeedItem.STORY, author, tone, minutesAgo, text);
        item.segments = segments;
        item.segment = segment;
        return item;
    }

    private static void reply(FeedItem item, String name, String text, int kind, String picture) {
        final FeedReply reply = item.reply = new FeedReply();
        reply.state = FeedReply.READY;
        reply.dialogId = -8000004L;
        reply.id = 1;
        reply.name = name;
        reply.text = text;
        reply.kind = kind;
        if (picture != null) reply.thumb = ImageLocation.getForPath(file(picture).getAbsolutePath());
    }

    /** Real blocks through the real conversion; only the files are local. */
    private static void rich(FeedItem item, String... pictures) {
        final TL_iv.RichMessage message = new TL_iv.RichMessage();
        final TL_iv.pageBlockSlideshow slideshow = new TL_iv.pageBlockSlideshow();
        for (int i = 0; i < pictures.length; i++) {
            final TL_iv.pageBlockPhoto photo = new TL_iv.pageBlockPhoto();
            photo.photo_id = i;
            slideshow.items.add(photo);
        }
        message.blocks.add(slideshow);
        final TL_iv.pageBlockHeading2 heading = new TL_iv.pageBlockHeading2();
        heading.text = plain("Kartalar orasida o'tkazma \u2014 doim bepul");
        message.blocks.add(heading);
        message.blocks.add(paragraph(plain("Oila a'zolaringiz va do'stlaringizga pul yuboring: komissiya yo'q, chegara ham yo'q.   ")));
        final TL_iv.textUrl link = new TL_iv.textUrl();
        link.text = plain("ilovada");
        link.url = "https://example.com";
        final TL_iv.textConcat mixed = new TL_iv.textConcat();
        mixed.texts.add(plain("Karta ochish uchun "));
        mixed.texts.add(link);
        mixed.texts.add(plain(" uchta qadam yetarli:"));
        message.blocks.add(paragraph(mixed));
        final TL_iv.pageBlockList list = new TL_iv.pageBlockList();
        for (String step : new String[] {"Ro'yxatdan o'ting", "Pasportni suratga oling", "Kartani tanlang"}) {
            final TL_iv.TL_pageListItemText entry = new TL_iv.TL_pageListItemText();
            entry.text = plain(step);
            list.items.add(entry);
        }
        message.blocks.add(list);
        final FeedRich rich = FeedRich.of(message);
        item.text = rich.text();
        item.entities = rich.entities;
        for (FeedRich.Picture picture : rich.pictures) photo(item, pictures[(int) picture.id], 824, picture.id == 1 ? 464 : 1784);
    }

    private static TL_iv.pageBlockParagraph paragraph(TL_iv.RichText text) {
        final TL_iv.pageBlockParagraph paragraph = new TL_iv.pageBlockParagraph();
        paragraph.text = text;
        return paragraph;
    }

    private static TL_iv.textPlain plain(String text) {
        final TL_iv.textPlain plain = new TL_iv.textPlain();
        plain.text = text;
        return plain;
    }

    /** A poster covered with small print, dark on white or light on red: the worst ground for a caption. */
    private static void words(FeedItem item, boolean white) {
        final File file = new File(ApplicationLoader.applicationContext.getCacheDir(), "maktub_sample2_words_" + white + ".png");
        if (file.length() == 0) {
            final Bitmap bitmap = Bitmap.createBitmap(824, 1784, Bitmap.Config.ARGB_8888);
            final Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(white ? 0xFFFFFFFF : 0xFFD8322A);
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(white ? 0xFF101010 : 0xFFFFFFFF);
            for (int y = 60, i = 0; y < 1784; i++) {
                paint.setTextSize(i % 6 == 0 ? 64 : 32);
                paint.setFakeBoldText(i % 6 == 0);
                canvas.drawText(i % 6 == 0 ? "MAXSUS TAKLIF 2027" : "Muddatli to'lov 36 oygacha, kafolat 5 yil, sinov haydovi bepul", 40, y, paint);
                y += i % 6 == 5 ? 90 : 48;
            }
            try (FileOutputStream out = new FileOutputStream(file)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        photo(item, file.getName().substring("maktub_sample2_".length()), 824, 1784);
    }

    private static void recommend(FeedItem item, String similarTo) {
        item.recommended = true;
        item.joined = false;
        item.similarTo = similarTo;
    }

    private static void numbers(FeedItem item, int reactions, int comments, int shares, int views) {
        final float[] parts = {0.62f, 0.21f, 0.09f, 0.05f, 0.03f};
        for (int i = 0; i < parts.length; i++) {
            final TLRPC.TL_reactionCount count = new TLRPC.TL_reactionCount();
            final TLRPC.TL_reactionEmoji emoji = new TLRPC.TL_reactionEmoji();
            emoji.emoticon = FeedStyle.QUICK[i][0];
            count.reaction = emoji;
            count.count = Math.round(reactions * parts[i]);
            item.reactionCounts.add(count);
        }
        item.reactions = reactions;
        item.comments = comments;
        item.shares = shares;
        item.views = views;
    }

    private static void entity(FeedItem item, TLRPC.MessageEntity entity, String part) {
        entity.offset = item.text.indexOf(part);
        entity.length = part.length();
        item.entities.add(entity);
    }

    private static void photo(FeedItem item, String name, int width, int height) {
        final FeedItem.Media media = new FeedItem.Media();
        media.image = ImageLocation.getForPath(file(name).getAbsolutePath());
        media.blur = ImageLocation.getForPath(file(name).getAbsolutePath());
        media.width = width;
        media.height = height;
        item.media.add(media);
    }

    private static void video(FeedItem item, String name, String cover, int width, int height) {
        photo(item, cover, width, height);
        item.media.get(item.media.size() - 1).localVideo = Uri.fromFile(file(name));
    }

    /** A real message with its file already on the device, so that the app's own player plays it. No title: a voice message. */
    private static void audio(FeedItem item, String name, String title, String performer, int seconds, String cover) {
        final TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = item.id * 100 + item.audio.size();
        message.date = item.date;
        message.message = "";
        message.peer_id = new TLRPC.TL_peerChannel();
        message.peer_id.channel_id = 990000 + item.id;
        message.attachPath = file(name).getAbsolutePath();
        final TLRPC.TL_document document = new TLRPC.TL_document();
        document.id = message.id;
        document.file_reference = new byte[0];
        document.mime_type = "audio/mp4";
        document.size = file(name).length();
        final TLRPC.TL_documentAttributeAudio attribute = new TLRPC.TL_documentAttributeAudio();
        attribute.voice = title == null;
        attribute.duration = seconds;
        attribute.title = title;
        attribute.performer = performer;
        document.attributes.add(attribute);
        final TLRPC.TL_messageMediaDocument media = new TLRPC.TL_messageMediaDocument();
        media.flags |= 1;
        media.document = document;
        message.media = media;
        final FeedAudio audio = new FeedAudio(new MessageObject(UserConfig.selectedAccount, message, false, true));
        if (cover != null) audio.cover = ImageLocation.getForPath(file(cover).getAbsolutePath());
        item.audio.add(audio);
    }

    private static File file(String name) {
        final Context context = ApplicationLoader.applicationContext;
        final File file = new File(context.getCacheDir(), "maktub_sample2_" + name);
        if (file.length() > 0) return file;
        try (InputStream in = context.getAssets().open("maktub_feed_sample/" + name); FileOutputStream out = new FileOutputStream(file)) {
            final byte[] buffer = new byte[16384];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        } catch (Exception e) {
            FileLog.e(e);
        }
        return file;
    }
}
