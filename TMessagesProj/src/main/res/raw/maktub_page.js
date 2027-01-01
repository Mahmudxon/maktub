// Is this page a copy of Telegram's web client, or does it ask for a phone number in Telegram's name? See CopyGuard.
// Runs before the page's own scripts, in every frame, and keeps the functions it needs: the page may replace them later.
// So no method is called on a value here, no regular expression and no array method is used. An answer is one letter, 'A' + the bits.
(function () {
    'use strict';
    var w = window, port = null, name = '$NAME$';
    if (name) {
        port = w[name];
        if (!port) return;
        delete w[name]; // the page never sees it
    }
    var apply = Reflect.apply, describe = Object.getOwnPropertyDescriptor, define = Object.defineProperty;
    function getter(type, key) {
        try { var d = describe(w[type].prototype, key); return d && d.get; } catch (e) { return null; }
    }
    function method(type, key) {
        try { return w[type].prototype[key]; } catch (e) { return null; }
    }
    function own(key) {
        try { var d = describe(w, key); return d && d.get; } catch (e) { return null; }
    }
    function get(g, o) { return g ? apply(g, o, []) : null; }
    var doc = document, PromiseType = w.Promise;
    var storage = own('localStorage'), getItem = method('Storage', 'getItem');
    var database = own('indexedDB'), databases = method('IDBFactory', 'databases');
    var byId = method('Document', 'getElementById'), select = method('Document', 'querySelectorAll'), title = getter('Document', 'title');
    var attribute = method('Element', 'getAttribute'), width = getter('HTMLElement', 'offsetWidth'), inputType = getter('HTMLInputElement', 'type');
    var listLength = getter('NodeList', 'length'), item = method('NodeList', 'item');
    var parent = getter('Node', 'parentNode'), first = getter('Node', 'firstChild'), next = getter('Node', 'nextSibling'), previous = getter('Node', 'previousSibling');
    var kind = getter('Node', 'nodeType'), nodeName = getter('Node', 'nodeName'), data = getter('CharacterData', 'data');
    var body = getter('Document', 'body'), computed = w.getComputedStyle, styleValue = method('CSSStyleDeclaration', 'getPropertyValue');
    var rectOf = method('Element', 'getBoundingClientRect'), visible = method('Element', 'checkVisibility'), atPoint = method('Document', 'elementFromPoint');
    var rectLeft = getter('DOMRectReadOnly', 'left'), rectTop = getter('DOMRectReadOnly', 'top'), rectWidth = getter('DOMRectReadOnly', 'width'), rectHeight = getter('DOMRectReadOnly', 'height');
    var viewWidth = own('innerWidth'), scrolled = own('scrollY'), normal = String.prototype.normalize;
    var lower = String.prototype.toLowerCase, find = String.prototype.indexOf, cut = String.prototype.substring, charAt = String.prototype.charCodeAt;

    var found = 0, FIELD = 1, LIKELY = 2, CERTAIN = 4, DISGUISE = 8, LETTERS = 'ABCDEFGHIJKLMNOP', weakBase = false;

    function has(text, words) {
        for (var i = 0; i < words.length; i++) {
            if (apply(find, text, [words[i]]) >= 0) return true;
        }
        return false;
    }
    function low(text, limit) {
        return text ? apply(lower, apply(cut, '' + text, [0, limit]), []) : '';
    }

    // 1. The marks of Telegram's own web clients

    var STORED = ['dc2_auth_key', 'dc2_server_salt', 'dc1_auth_key', 'dc4_auth_key', 'dc5_auth_key', 'auth_key_fingerprint', 'k_build', 'tweb-boot-snapshot-epoch'];
    var IDS = ['auth-flow-root', 'auth-pages', 'auth-qr-form', 'auth-phone-number-form'];

    function isCopy() {
        var i, count = 0, weak = weakBase; // one stored mark is enough, of the others it takes two
        try {
            var store = get(storage, w);
            if (store) {
                for (i = 0; i < STORED.length; i++) {
                    if (apply(getItem, store, [STORED[i]]) !== null) return true;
                }
                if (apply(getItem, store, ['app_id']) !== null && apply(getItem, store, ['app_hash']) !== null) count++; // other apps may have them too
                weak = weak || apply(getItem, store, ['tt-last-activity']) !== null;
            }
        } catch (e) { } // a page without storage
        for (i = 0; i < IDS.length; i++) {
            if (apply(byId, doc, [IDS[i]])) count++;
        }
        return count > 1 || count === 1 && weak;
    }

    function askDatabases(done) {
        try {
            var base = get(database, w);
            if (!base || !databases) return;
            var promise = apply(databases, base, []);
            define(promise, 'constructor', { value: PromiseType });
            (async function () {
                try {
                    var list = await promise;
                    for (var i = 0; i < list.length; i++) {
                        var n = '' + list[i].name;
                        if (n === 'tt-data' || n === 'tt-passcode' || n === 'tweb-common' || apply(find, n, ['tweb-account-']) === 0) {
                            done();
                            return;
                        }
                        if (n === 'tt-push') weakBase = true;
                    }
                } catch (e) { }
            })();
        } catch (e) { }
    }

    // 2. A phone number or a code is asked for in Telegram's name

    var PHONE = ['phone', 'telefon', 'телефон', 'raqam', 'mobile', 'msisdn', '+998', '+7'];
    var CODE = ['one-time-code', 'otp', 'sms', 'kod', 'код', 'code'];
    var OTHER_CODE = ['promo', 'промо', 'zip', 'post', 'pochta', 'почт', 'country', 'coupon', 'kupon', 'купон', 'qr', 'search', 'qidir', 'поиск', 'decode', 'encode', 'barcode'];
    var NAMES = ['telegram', 'телеграм'];
    var BOUND = ['telegramga', 'telegram ga', 'telegramingiz', 'telegram hisob', 'telegram akkaunt', 'telegram profil', 'telegram raqam', 'telegramdagi',
        'в telegram', 'в телеграм', 'аккаунт telegram', 'аккаунта telegram', 'аккаунт телеграм', 'аккаунта телеграм', 'telegram аккаунт', 'telegram-аккаунт', 'телеграм аккаунт', 'телеграм-аккаунт', 'номер telegram', 'номер телеграм',
        'to telegram', 'your telegram', 'telegram account', 'telegram number'];
    var SIGN_IN = ['kirish', 'kiring', 'tizimga', 'войти', 'войдите', 'вход', 'авториз', 'sign in', 'signin', 'log in', 'login', 'authoriz', 'avtoriz'];
    var CONFIRM = ['tasdiql', 'подтверд', 'verify', 'confirm'];
    var VOTE = ['ovoz ber', 'ovoz ver', 'голос', 'vote', 'voting'];
    // shops sign people in through Telegram or send their codes there, and everybody has a channel
    var THROUGH = ['orqali', 'через', 'via ', 'with ', 'using ', 'помощ'];
    var DELIVERY = ['kod', 'код', 'code', 'yubor', 'отправ', 'прид', 'пришл', 'получ', 'sent', 'send', 'receive'];
    var PLACES = ['kanal', 'канал', 'channel', ' bot', ' бот', '-бот', '-bot', 'guruh', 'групп', 'group'];
    var TITLES = ['telegram', 'telegram web', 'telegram messenger', 'телеграм', 'telegram login', 'telegram: log in', 'telegram - log in'];
    var SKIP = ['A', 'BUTTON', 'SCRIPT', 'STYLE', 'NOSCRIPT', 'TEMPLATE', 'FOOTER', 'NAV', 'SELECT', 'TEXTAREA', 'SVG', 'svg', 'IFRAME'];
    var INLINE = ['B', 'STRONG', 'SPAN', 'I', 'EM', 'FONT', 'U', 'SMALL', 'MARK'];

    function same(text, list) {
        for (var i = 0; i < list.length; i++) {
            if (list[i] === text) return true;
        }
        return false;
    }

    /** One sentence or line: does it ask to open, confirm or use a Telegram account? */
    function speaksForTelegram(line, around) {
        if (!has(line, NAMES) || has(line, PLACES)) return false;
        if (has(line, THROUGH) || !has(line, BOUND)) return false; // real polls are held through Telegram too
        if (has(line, VOTE)) return true;
        return !has(line, DELIVERY) && (has(line, SIGN_IN) || has(line, CONFIRM) || around);
    }

    /** Lines with white space put in order, cut at the ends of sentences. */
    function eachLine(text, use) {
        var line = '', space = false, size = text.length;
        for (var i = 0; i <= size; i++) {
            var c = i < size ? apply(charAt, text, [i]) : 1;
            if (c === 1 || c === 46 || c === 33 || c === 63) { // the end, . ! ?
                if (line && use(line)) return true;
                line = '';
                space = false;
            } else if (c <= 32 || c === 160) {
                space = line !== '';
            } else {
                line += (space ? ' ' : '') + text[i];
                space = false;
            }
        }
        return false;
    }

    function hidden(node) {
        try {
            return !(get(width, node) > 0) && apply(styleValue, apply(computed, w, [node]), ['display']) === 'none';
        } catch (e) {
            return false; // not of HTML
        }
    }

    var nodes, text;
    function read(node, depth) {
        for (; node && nodes > 0 && text.length < 3000; node = get(next, node)) {
            readOne(node, depth);
        }
    }
    function readOne(node, depth) {
        nodes--;
        var k = get(kind, node);
        if (k === 3) {
            text += apply(cut, get(data, node), [0, 400]);
        } else if (k === 1 && depth < 12) {
            var n = get(nodeName, node);
            if (same(n, SKIP) || apply(attribute, node, ['role']) === 'button' || hidden(node)) {
                text += '\x01';
                return;
            }
            var block = !same(n, INLINE);
            if (block) text += '\x01';
            read(get(first, node), depth + 1);
            if (block) text += '\x01';
        }
    }

    /** What is written near the field: its own line first, then wider, never the whole page. */
    function around(field) {
        text = '';
        for (var level = 0, from = field; level < 7; level++) {
            var side, i, up = get(parent, from);
            if (!up || get(kind, up) !== 1) break;
            for (side = get(previous, from), i = 0; side && i < 6; side = get(previous, side), i++) {
                nodes = 40;
                readOne(side, 0);
                text += '\x01';
            }
            for (side = get(next, from), i = 0; side && i < 3; side = get(next, side), i++) {
                nodes = 25;
                readOne(side, 0);
                text += '\x01';
            }
            if (get(nodeName, up) === 'BODY' || text.length >= 3000) break;
            from = up;
        }
        return low(text, 4000);
    }

    function asks(field) {
        var type = get(nodeName, field) === 'INPUT' ? get(inputType, field) : 'text';
        if (type !== 'tel' && type !== 'text' && type !== 'number') return null;
        var hint = '', keys = ['name', 'id', 'autocomplete', 'placeholder', 'aria-label', 'inputmode'];
        for (var i = 0; i < keys.length; i++) {
            hint += low(apply(attribute, field, [keys[i]]), 80) + '\x01';
        }
        return type === 'tel' || has(hint, PHONE) || has(hint, CODE) && !has(hint, OTHER_CODE) ? hint : null;
    }

    /** Traps for scanners are fields that nobody sees: without a size, beside the page, hidden or transparent. */
    function canSee(field) {
        var box = apply(rectOf, field, []), x = get(rectLeft, box), y = get(rectTop, box), wide = get(rectWidth, box), high = get(rectHeight, box);
        if (!(wide >= 20 && high >= 10) || x + wide <= 0 || x >= get(viewWidth, w) || y + high + get(scrolled, w) <= 0) return false;
        if (!visible) return true;
        if (!apply(visible, field, [{ __proto__: null, checkVisibilityCSS: true, visibilityProperty: true }])) return false;
        // a transparent field over a drawn one is typed into all the same
        return apply(visible, field, [{ __proto__: null, checkOpacity: true, opacityProperty: true }]) || apply(atPoint, doc, [x + wide / 2, y + high / 2]) === field;
    }

    // 3. The word Telegram written with letters of two alphabets. Both alphabets on one page are usual here, in the eight letters of
    // one word they are not: "Telegramда" and "Телеграм" are ordinary text.

    /** Letters that look like a Latin one, in pairs. */
    var LOOKS = 'аaеeоoрpсcуyхxіiјjѕsԁdһhӏlкkмmтtнhвbгrԛqԝwԍgҽeєeѵv' + 'αaοoεeιiκkνvρpτtυuχxηnγyβbμm' + 'ɡgɑaıiʟlɢgʀrᴀaᴇeᴛtᴍmᴋkᴏoɩiɛe℮eօoոnսuհhցgզq';
    var looks = { __proto__: null }, latin = { __proto__: null }, foreign = { __proto__: null };
    /** The places of a letter in the word, one bit each. */
    function places(table, letters, bits) {
        for (var i = 0; i < letters.length; i++) table[letters[i]] |= bits;
    }
    (function () {
        for (var i = 0; i < LOOKS.length; i += 2) looks[LOOKS[i]] = LOOKS[i + 1];
        places(latin, 't', 1); places(latin, 'e', 10); places(latin, 'l', 4); places(latin, 'g', 16); places(latin, 'rp', 32); places(latin, 'a', 64); places(latin, 'm', 128);
        // "p" stands for the Cyrillic r
        // by look and, for the Cyrillic spelling, by sound; "I" is for a capital i only
        places(foreign, 'тτᴛҭ', 1); places(foreign, 'еэєεҽҿɛ℮ᴇ', 10); places(foreign, 'лӏіιɩʟǀ1|I', 4); places(foreign, 'гɡցԍɢ', 16);
        places(foreign, 'грʀᴦ', 32); places(foreign, 'аαɑᴀ', 64); places(foreign, 'мμᴍ', 128);
    })();

    function plain(text) { // look-alikes put together by NFKD: wide, bold, with accents
        return normal ? apply(normal, text, ['NFKD']) : text;
    }
    function fold(text) {
        var out = '';
        text = apply(lower, plain(text), []);
        for (var i = 0; i < text.length; i++) {
            if (!unseen(apply(charAt, text, [i]))) out += looks[text[i]] || text[i];
        }
        return out;
    }

    /** White space, accents and everything that takes no place: the class Cf, joiners, variation selectors, fillers. */
    function unseen(c) {
        if (c < 0x300) return c <= 32 || c === 160 || c === 0xad;
        return c <= 0x36f || c >= 0x2000 && c <= 0x200f || c >= 0x2028 && c <= 0x202f || c >= 0x205f && c <= 0x206f || c === 0xfeff || c >= 0xfe00 && c <= 0xfe0f
            || c >= 0xdc00 && c <= 0xdfff || c === 0xdb40 || c === 0xd804 || c === 0xd80d || c === 0xd82f || c === 0xd834 // halves of the far ones
            || c >= 0xfff9 && c <= 0xfffb || c === 0x3000 || c === 0x115f || c === 0x1160 || c === 0x3164 || c === 0xffa0 || c === 0x17b4 || c === 0x17b5
            || c >= 0x180b && c <= 0x180f || c >= 0x600 && c <= 0x605 || c === 0x61c || c === 0x6dd || c === 0x70f || c === 0x890 || c === 0x891 || c === 0x8e2;
    }

    /** How far the word has come: in Latin letters alone, in foreign ones alone, in both. */
    var inLatin = 0, inForeign = 0, inBoth = 0;
    function forget() {
        inLatin = inForeign = inBoth = 0;
    }
    /** The word may go on in the next piece, as its letters can be elements of their own. */
    function disguised(piece) {
        piece = plain(piece);
        var small = apply(lower, piece, []);
        for (var i = 0; i < piece.length; i++) {
            if (unseen(apply(charAt, piece, [i]))) continue;
            var bits = latin[small[i]], other = piece[i] === 'I' ? foreign.I : foreign[small[i]];
            if (other) {
                inBoth = (inBoth | inLatin) << 1 & other;
                inForeign = (inForeign << 1 | 1) & other;
                inLatin = 0;
            } else if (bits) {
                inBoth = (inBoth | inForeign) << 1 & bits;
                inLatin = (inLatin << 1 | 1) & bits;
                inForeign = 0;
            } else {
                forget();
            }
            if (inBoth & 128) return true;
        }
        return false;
    }
    function isDisguised(text) {
        forget();
        return disguised(text);
    }

    var DEAD = ['SCRIPT', 'STYLE', 'NOSCRIPT', 'TEMPLATE', 'IFRAME'], CHUNK = 4000;
    var sweepAt = null, sweepFrom = 0, sweepLatin = 0, sweepForeign = 0, sweepBoth = 0;
    var Observer = w.MutationObserver, observe = method('MutationObserver', 'observe'), disconnect = method('MutationObserver', 'disconnect');
    var watcher = null, changed = true, readOnce = false, skipped = 0, IDLE = 12;
    /** Hears of the first change only, so a page that changes all the time costs nothing. */
    function watch() {
        try {
            if (!watcher) watcher = new Observer(function () {
                changed = true;
                apply(disconnect, watcher, []);
            });
            apply(observe, watcher, [doc, { __proto__: null, childList: true, characterData: true, attributes: true, subtree: true }]);
            changed = false;
        } catch (e) {
            changed = true;
        }
    }

    /**
     * The text of the page from its start, a part at a time: a very long one takes more looks, but hides nothing. Once read through, it is
     * read again only after a change, in smaller parts, and now and then without one: a style sheet may show what was hidden.
     */
    function sweep() {
        var root = get(body, doc), chars = readOnce ? 15000 : 60000, steps = readOnce ? 1500 : 6000, hit = false;
        if (!sweepAt) {
            if (readOnce && !changed && ++skipped < IDLE) return false;
            skipped = 0;
            if (port) watch();
            sweepAt = root;
            sweepFrom = sweepLatin = sweepForeign = sweepBoth = 0;
        }
        inLatin = sweepLatin; inForeign = sweepForeign; inBoth = sweepBoth;
        while (sweepAt && chars > 0 && steps-- > 0 && !hit) {
            var k = get(kind, sweepAt), into = null;
            if (k === 3) {
                var all = get(data, sweepAt), piece = apply(cut, all, [sweepFrom, sweepFrom + CHUNK]);
                chars -= piece.length;
                hit = disguised(piece);
                if (all.length > sweepFrom + CHUNK) {
                    sweepFrom += CHUNK;
                    continue;
                }
                sweepFrom = 0;
            } else if (k === 1 && !same(get(nodeName, sweepAt), DEAD) && !hidden(sweepAt)) {
                into = get(first, sweepAt);
            }
            while (!into && sweepAt && sweepAt !== root) {
                into = get(next, sweepAt);
                if (!into) sweepAt = get(parent, sweepAt);
            }
            sweepAt = into;
        }
        if (!sweepAt && root) readOnce = true;
        sweepLatin = inLatin; sweepForeign = inForeign; sweepBoth = inBoth;
        return hit;
    }

    var TYPED = ['tel', 'text', 'number'], SHORT = ['1', '4', '5', '6'], WANTED = null;
    /** Looser than asks(), for a page that hides its words: what the field takes, or what is written by it in any letters. */
    function mayAsk(field, near) {
        if (!same(get(nodeName, field) === 'INPUT' ? get(inputType, field) : 'text', TYPED)) return false;
        var mode = apply(attribute, field, ['inputmode']);
        if (mode === 'tel' || mode === 'numeric' || same(apply(attribute, field, ['maxlength']), SHORT)) return true;
        if (!WANTED) {
            var words = ['telefon', 'телефон', 'phone', 'mobil', 'мобил', 'raqam', 'рақам', 'номер', 'number', 'kod', 'код', 'code', '+998', '+7'];
            WANTED = [];
            for (var i = 0; i < words.length; i++) define(WANTED, i, { __proto__: null, value: fold(words[i]), enumerable: true });
        }
        return has(fold(apply(attribute, field, ['placeholder']) || ''), WANTED) || has(fold(near), WANTED);
    }

    var fieldsFrom = 0, MANY = 1000;
    function check() {
        var answer = isCopy() ? CERTAIN : 0, name = '' + get(title, doc), heading = low(name, 150);
        var fields = apply(select, doc, ['input,textarea,[contenteditable]:not([contenteditable="false"])']), size = get(listLength, fields), seen = 0;
        var named = same(heading, TITLES) || eachLine(heading, function (line) { return speaksForTelegram(line, false); });
        var known = (found & DISGUISE) !== 0 || isDisguised(apply(cut, name, [0, 1000]));
        if (fieldsFrom >= size) fieldsFrom = 0;
        for (var i = fieldsFrom, end = fieldsFrom + MANY; i < size && i < end && seen < 6; i++) {
            var field = apply(item, fields, [i]);
            if (!canSee(field)) continue;
            seen++;
            var hint = asks(field), near = around(field);
            if (hint !== null || mayAsk(field, near)) answer |= FIELD;
            known = known || isDisguised((hint || '') + near);
            if (hint === null || answer & LIKELY) continue;
            var entering = has(near, VOTE) || has(heading, VOTE) || has(heading, SIGN_IN);
            if (named || eachLine(hint + near, function (line) { return speaksForTelegram(line, entering); })) answer |= LIKELY;
        }
        fieldsFrom = i < size ? i : 0; // the rest with the next question
        return answer | (known || sweep() ? DISGUISE : 0);
    }

    if (!port) {
        try { return LETTERS[check()]; } catch (e) { return LETTERS[0]; }
    }
    var sent = -1;
    function tell(answer) {
        found |= answer;
        if (found !== sent) {
            sent = found;
            port.postMessage(LETTERS[found]);
        }
    }
    port.onmessage = function () { // the app asks; a timer of ours could be stopped by the page
        if (found & CERTAIN) return;
        askDatabases(function () { tell(CERTAIN); });
        try { tell(check()); } catch (e) { }
    };
    port.postMessage('h');
})();
