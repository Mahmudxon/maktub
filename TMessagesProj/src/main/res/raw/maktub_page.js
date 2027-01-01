// Is this page a copy of Telegram's web client, or does it ask for a phone number in Telegram's name? See CopyGuard.
// Runs before the page's own scripts, in every frame, and keeps the functions it needs: the page may replace them later.
// So no method is called on a value here, no regular expression and no array method is used. Answers are single characters.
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
    var lower = String.prototype.toLowerCase, find = String.prototype.indexOf, cut = String.prototype.substring, charAt = String.prototype.charCodeAt;

    var found = 0, FIELD = 1, LIKELY = 2, CERTAIN = 4, weakBase = false;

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

    var STORED = ['dc2_auth_key', 'dc2_server_salt', 'dc1_auth_key', 'dc4_auth_key', 'dc5_auth_key', 'auth_key_fingerprint', 'k_build'];
    var IDS = ['auth-flow-root', 'auth-pages', 'auth-qr-form', 'auth-phone-number-form'];

    function isCopy() {
        var i, count = 0, weak = weakBase;
        try {
            var store = get(storage, w);
            if (store) {
                for (i = 0; i < STORED.length; i++) {
                    if (apply(getItem, store, [STORED[i]]) !== null) return true;
                }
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
            if (same(n, SKIP) || apply(attribute, node, ['role']) === 'button') {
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

    function check() {
        var answer = isCopy() ? CERTAIN : 0, fields = apply(select, doc, ['input,[contenteditable="true"]']);
        var heading = low(get(title, doc), 150), size = get(listLength, fields), seen = 0;
        var named;
        named = same(heading, TITLES) || eachLine(heading, function (line) { return speaksForTelegram(line, false); });
        for (var i = 0; i < size && i < 300 && seen < 4; i++) {
            var field = apply(item, fields, [i]), hint = asks(field);
            if (hint === null || !(get(width, field) > 0)) continue;
            seen++;
            answer |= FIELD;
            if (named) return answer | LIKELY;
            var near = around(field), entering = has(near, VOTE) || has(heading, VOTE) || has(heading, SIGN_IN);
            if (eachLine(hint + near, function (line) { return speaksForTelegram(line, entering); })) return answer | LIKELY;
        }
        return answer;
    }

    if (!port) {
        try { return check(); } catch (e) { return 0; }
    }
    var sent = -1;
    function tell(answer) {
        found |= answer;
        if (found !== sent) {
            sent = found;
            port.postMessage('' + found);
        }
    }
    port.onmessage = function () { // the app asks; a timer of ours could be stopped by the page
        if (found & CERTAIN) return;
        askDatabases(function () { tell(CERTAIN); });
        try { tell(check()); } catch (e) { }
    };
    port.postMessage('h');
})();
