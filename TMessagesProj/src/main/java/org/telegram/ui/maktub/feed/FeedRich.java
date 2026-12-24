package org.telegram.ui.maktub.feed;

import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;

import java.util.ArrayList;
import java.util.List;

/**
 * A rich message as the Feed shows it: its pictures and videos apart, and one text with entities, like any other post's.
 * A block that has no words of its own, a map or a divider, adds nothing: no names of blocks. Works without Android.
 */
final class FeedRich {

    static final class Picture {
        final long id;
        final boolean video, spoiler;

        Picture(long id, boolean video, boolean spoiler) {
            this.id = id;
            this.video = video;
            this.spoiler = spoiler;
        }
    }

    final ArrayList<Picture> pictures = new ArrayList<>();
    final ArrayList<TLRPC.MessageEntity> entities = new ArrayList<>();
    private final StringBuilder out = new StringBuilder();
    private final List<TLRPC.Document> documents;

    private FeedRich(List<TLRPC.Document> documents) {
        this.documents = documents;
    }

    static FeedRich of(TL_iv.RichMessage message) {
        final FeedRich rich = new FeedRich(message.documents);
        rich.blocks(message.blocks, "\n\n");
        return rich;
    }

    /** The server may send only the beginning of a long message, or name pictures without sending them. */
    static boolean isCut(TL_iv.RichMessage message) {
        if (message.part) return true;
        for (Picture picture : of(message).pictures) {
            boolean found = false;
            if (picture.video) {
                for (TLRPC.Document document : message.documents) found |= document != null && document.id == picture.id;
            } else {
                for (TLRPC.Photo photo : message.photos) found |= photo != null && photo.id == picture.id;
            }
            if (!found) return true;
        }
        return false;
    }

    /** The quoted part of a rich message. */
    static FeedRich ofTexts(List<TL_iv.RichText> texts) {
        final FeedRich rich = new FeedRich(null);
        for (TL_iv.RichText text : texts) rich.paragraph(text, "\n", null);
        return rich;
    }

    String text() {
        return out.toString();
    }

    // MARK: blocks

    private void blocks(List<TL_iv.PageBlock> blocks, String gap) {
        if (blocks == null) return;
        for (TL_iv.PageBlock block : blocks) block(block, gap);
    }

    private void block(TL_iv.PageBlock block, String gap) {
        if (block == null) return;
        if (block instanceof TL_iv.pageBlockGroup) {
            blocks(((TL_iv.pageBlockGroup) block).blocks, gap);
        } else if (block instanceof TL_iv.pageBlockCover) {
            block(((TL_iv.pageBlockCover) block).cover, gap);
        } else if (block instanceof TL_iv.pageBlockSlideshow) {
            blocks(((TL_iv.pageBlockSlideshow) block).items, gap);
            caption(block, gap);
        } else if (block instanceof TL_iv.pageBlockCollage) {
            blocks(((TL_iv.pageBlockCollage) block).items, gap);
            caption(block, gap);
        } else if (block instanceof TL_iv.pageBlockPhoto) {
            final TL_iv.pageBlockPhoto photo = (TL_iv.pageBlockPhoto) block;
            pictures.add(new Picture(photo.photo_id, false, photo.spoiler));
            caption(block, gap);
        } else if (block instanceof TL_iv.pageBlockVideo) {
            final TL_iv.pageBlockVideo video = (TL_iv.pageBlockVideo) block;
            pictures.add(new Picture(video.video_id, true, video.spoiler));
            caption(block, gap);
        } else if (isHeading(block)) {
            paragraph(block.text, gap, new TLRPC.TL_messageEntityBold());
        } else if (block instanceof TL_iv.pageBlockParagraph || block instanceof TL_iv.pageBlockFooter || block instanceof TL_iv.pageBlockKicker) {
            paragraph(block.text, gap, null);
        } else if (block instanceof TL_iv.pageBlockPreformatted) {
            paragraph(block.text, gap, new TLRPC.TL_messageEntityPre());
        } else if (block instanceof TL_iv.pageBlockBlockquote) {
            paragraph(block.text, gap, new TLRPC.TL_messageEntityBlockquote());
            paragraph(((TL_iv.pageBlockBlockquote) block).caption, "\n", null);
        } else if (block instanceof TL_iv.pageBlockPullquote) {
            paragraph(block.text, gap, new TLRPC.TL_messageEntityBlockquote());
            paragraph(((TL_iv.pageBlockPullquote) block).caption, "\n", null);
        } else if (block instanceof TL_iv.pageBlockBlockquoteBlocks) {
            final TL_iv.pageBlockBlockquoteBlocks quote = (TL_iv.pageBlockBlockquoteBlocks) block;
            final int from = out.length();
            blocks(quote.blocks, gap);
            cover(new TLRPC.TL_messageEntityBlockquote(), afterGap(from), out.length());
            paragraph(quote.caption, "\n", null);
        } else if (block instanceof TL_iv.pageBlockAuthorDate) {
            paragraph(((TL_iv.pageBlockAuthorDate) block).author, gap, null);
        } else if (block instanceof TL_iv.pageBlockDetails) {
            // Folded in the channel: here too only its title.
            final TL_iv.pageBlockDetails details = (TL_iv.pageBlockDetails) block;
            paragraph(details.title, gap, new TLRPC.TL_messageEntityBold());
            if (details.open) blocks(details.blocks, gap);
        } else if (block instanceof TL_iv.pageBlockList) {
            list((TL_iv.pageBlockList) block, gap);
        } else if (block instanceof TL_iv.pageBlockOrderedList) {
            list((TL_iv.pageBlockOrderedList) block, gap);
        } else if (block instanceof TL_iv.pageBlockTable) {
            table((TL_iv.pageBlockTable) block, gap);
        } else if (block instanceof TL_iv.pageBlockAudio) {
            line(nameOf(((TL_iv.pageBlockAudio) block).audio_id), gap);
            caption(block, gap);
        } else if (block instanceof TL_iv.pageBlockDocument) {
            line(nameOf(((TL_iv.pageBlockDocument) block).document_id), gap);
            caption(block, gap);
        } else if (block instanceof TL_iv.pageBlockMath) {
            line(((TL_iv.pageBlockMath) block).source, gap);
        } else {
            caption(block, gap);
        }
    }

    private static boolean isHeading(TL_iv.PageBlock block) {
        return block instanceof TL_iv.pageBlockTitle || block instanceof TL_iv.pageBlockSubtitle
            || block instanceof TL_iv.pageBlockHeader || block instanceof TL_iv.pageBlockSubheader
            || block instanceof TL_iv.pageBlockHeading1 || block instanceof TL_iv.pageBlockHeading2 || block instanceof TL_iv.pageBlockHeading3
            || block instanceof TL_iv.pageBlockHeading4 || block instanceof TL_iv.pageBlockHeading5 || block instanceof TL_iv.pageBlockHeading6;
    }

    private void list(TL_iv.pageBlockList list, String gap) {
        String before = gap;
        for (TL_iv.PageListItem item : list.items) {
            final String mark = item.checkbox ? item.checked ? "☑ " : "▫ " : "• ";
            if (item instanceof TL_iv.TL_pageListItemText) item(mark, ((TL_iv.TL_pageListItemText) item).text, null, before);
            else if (item instanceof TL_iv.TL_pageListItemBlocks) item(mark, null, ((TL_iv.TL_pageListItemBlocks) item).blocks, before);
            before = "\n";
        }
    }

    private void list(TL_iv.pageBlockOrderedList list, String gap) {
        String before = gap;
        int number = list.start > 0 ? list.start : 1;
        for (TL_iv.PageListOrderedItem item : list.items) {
            final String mark = (isBlank(item.num) ? String.valueOf(number) : item.num) + ". " + (item.checkbox ? item.checked ? "☑ " : "▫ " : "");
            number++;
            if (item instanceof TL_iv.TL_pageListOrderedItemText) item(mark, ((TL_iv.TL_pageListOrderedItemText) item).text, null, before);
            else if (item instanceof TL_iv.TL_pageListOrderedItemBlocks) item(mark, null, ((TL_iv.TL_pageListOrderedItemBlocks) item).blocks, before);
            before = "\n";
        }
    }

    /** One item: its mark, then its words on the same line. An item without words leaves no mark behind. */
    private void item(String mark, TL_iv.RichText text, List<TL_iv.PageBlock> blocks, String gap) {
        final int before = out.length();
        if (before > 0) out.append(gap);
        out.append(mark);
        final int start = out.length();
        if (text != null) {
            rich(text);
            trim(start);
        }
        if (blocks != null) {
            for (TL_iv.PageBlock block : blocks) block(block, out.length() == start ? "" : "\n");
        }
        if (out.length() == start) out.setLength(before);
    }

    private void table(TL_iv.pageBlockTable table, String gap) {
        paragraph(table.title, gap, new TLRPC.TL_messageEntityBold());
        String before = gap;
        for (TL_iv.pageTableRow row : table.rows) {
            String between = before;
            for (TL_iv.pageTableCell cell : row.cells) {
                final int length = out.length();
                paragraph(cell.text, between, null);
                if (out.length() > length) between = " · ";
            }
            if (between.equals(" · ")) before = "\n";
        }
    }

    private void caption(TL_iv.PageBlock block, String gap) {
        if (block.caption != null) paragraph(block.caption.text, gap, null);
    }

    /** A song's performer and title, or a file's name. */
    private String nameOf(long id) {
        if (documents == null) return null;
        for (TLRPC.Document document : documents) {
            if (document == null || document.id != id) continue;
            String file = null;
            for (TLRPC.DocumentAttribute attribute : document.attributes) {
                if (attribute instanceof TLRPC.TL_documentAttributeAudio && !isBlank(attribute.title)) {
                    return isBlank(attribute.performer) ? attribute.title : attribute.performer + " – " + attribute.title;
                }
                if (attribute instanceof TLRPC.TL_documentAttributeFilename) file = attribute.file_name;
            }
            return file;
        }
        return null;
    }

    // MARK: words

    private void line(String words, String gap) {
        if (isBlank(words)) return;
        if (out.length() > 0) out.append(gap);
        out.append(words.trim());
    }

    /** Adds the words after a gap, or nothing at all when there are none. {@code whole}: an entity over all of them. */
    private void paragraph(TL_iv.RichText text, String gap, TLRPC.MessageEntity whole) {
        if (text == null) return;
        final int before = out.length();
        if (before > 0) out.append(gap);
        final int start = out.length();
        rich(text);
        trim(start);
        if (out.length() == start) out.setLength(before);
        else if (whole != null) cover(whole, start, out.length());
    }

    private void rich(TL_iv.RichText text) {
        if (text == null) return;
        final int start = out.length();
        if (text instanceof TL_iv.textPlain) {
            final String plain = ((TL_iv.textPlain) text).text;
            if (plain != null) out.append(plain);
            return;
        }
        if (text instanceof TL_iv.textConcat) {
            for (TL_iv.RichText part : text.texts) rich(part);
            return;
        }
        if (text instanceof TL_iv.textCustomEmoji) {
            final TL_iv.textCustomEmoji emoji = (TL_iv.textCustomEmoji) text;
            out.append(isBlank(emoji.alt) ? "🙂" : emoji.alt);
            final TLRPC.TL_messageEntityCustomEmoji entity = new TLRPC.TL_messageEntityCustomEmoji();
            entity.document_id = emoji.document_id;
            cover(entity, start, out.length());
            return;
        }
        if (text instanceof TL_iv.textMath) {
            final String source = ((TL_iv.textMath) text).source;
            if (source != null) out.append(source);
            return;
        }
        if (text instanceof TL_iv.textDiff) {
            // A subclass has a text of its own that hides the inherited one.
            final TL_iv.textDiff diff = (TL_iv.textDiff) text;
            rich(diff.text);
            if (out.length() == start) rich(diff.old_text);
            return;
        }
        rich(text.text);
        cover(entityOf(text), start, out.length());
    }

    private static TLRPC.MessageEntity entityOf(TL_iv.RichText text) {
        if (text instanceof TL_iv.textBold) return new TLRPC.TL_messageEntityBold();
        if (text instanceof TL_iv.textItalic) return new TLRPC.TL_messageEntityItalic();
        if (text instanceof TL_iv.textUnderline) return new TLRPC.TL_messageEntityUnderline();
        if (text instanceof TL_iv.textStrike) return new TLRPC.TL_messageEntityStrike();
        if (text instanceof TL_iv.textFixed) return new TLRPC.TL_messageEntityCode();
        if (text instanceof TL_iv.textSpoiler) return new TLRPC.TL_messageEntitySpoiler();
        if (text instanceof TL_iv.textUrl) {
            final TLRPC.TL_messageEntityTextUrl link = new TLRPC.TL_messageEntityTextUrl();
            link.url = text.url;
            return link;
        }
        if (text instanceof TL_iv.textAutoUrl) return new TLRPC.TL_messageEntityUrl();
        if (text instanceof TL_iv.textEmail || text instanceof TL_iv.textAutoEmail) return new TLRPC.TL_messageEntityEmail();
        if (text instanceof TL_iv.textPhone || text instanceof TL_iv.textAutoPhone) return new TLRPC.TL_messageEntityPhone();
        if (text instanceof TL_iv.textMention || text instanceof TL_iv.textMentionName) return new TLRPC.TL_messageEntityMention();
        if (text instanceof TL_iv.textHashtag) return new TLRPC.TL_messageEntityHashtag();
        if (text instanceof TL_iv.textCashtag) return new TLRPC.TL_messageEntityCashtag();
        if (text instanceof TL_iv.textBotCommand) return new TLRPC.TL_messageEntityBotCommand();
        return null;
    }

    private void cover(TLRPC.MessageEntity entity, int from, int to) {
        if (entity == null || to <= from) return;
        entity.offset = from;
        entity.length = to - from;
        entities.add(entity);
    }

    /** Where the words begin that were added at {@code from} after a gap. */
    private int afterGap(int from) {
        while (from < out.length() && isSpace(out.charAt(from))) from++;
        return from;
    }

    /** Drops the space around the words from {@code start} on, and moves their entities along. */
    private void trim(int start) {
        int end = out.length();
        while (end > start && isSpace(out.charAt(end - 1))) end--;
        out.setLength(end);
        final int lead = afterGap(start) - start;
        out.delete(start, start + lead);
        end -= lead;
        for (int i = entities.size() - 1; i >= 0; i--) {
            final TLRPC.MessageEntity entity = entities.get(i);
            if (entity.offset < start) continue;
            final int to = Math.min(end, entity.offset + entity.length - lead);
            entity.offset = Math.max(start, entity.offset - lead);
            entity.length = to - entity.offset;
            if (entity.length <= 0) entities.remove(i);
        }
    }

    private static boolean isSpace(char c) {
        return Character.isWhitespace(c) || c == '\u00A0' || c == '\u200B';
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
