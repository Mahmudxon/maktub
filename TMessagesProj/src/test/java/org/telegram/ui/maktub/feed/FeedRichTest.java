package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;

import java.util.Arrays;

public class FeedRichTest {

    private static TL_iv.RichText plain(String text) {
        final TL_iv.textPlain plain = new TL_iv.textPlain();
        plain.text = text;
        return plain;
    }

    private static TL_iv.RichText concat(TL_iv.RichText... parts) {
        final TL_iv.textConcat concat = new TL_iv.textConcat();
        concat.texts.addAll(Arrays.asList(parts));
        return concat;
    }

    private static <T extends TL_iv.RichText> T with(T style, TL_iv.RichText text) {
        style.text = text;
        return style;
    }

    private static <T extends TL_iv.PageBlock> T block(T block, String text) {
        block.text = plain(text);
        return block;
    }

    private static TL_iv.pageBlockPhoto photo(long id) {
        final TL_iv.pageBlockPhoto photo = new TL_iv.pageBlockPhoto();
        photo.photo_id = id;
        return photo;
    }

    private static FeedRich rich(TL_iv.PageBlock... blocks) {
        final TL_iv.RichMessage message = new TL_iv.RichMessage();
        message.blocks.addAll(Arrays.asList(blocks));
        return FeedRich.of(message);
    }

    private static String covered(FeedRich rich, TLRPC.MessageEntity entity) {
        return rich.text().substring(entity.offset, entity.offset + entity.length);
    }

    @Test
    public void slideshowBecomesPicturesAndLeavesNoWord() {
        final TL_iv.pageBlockSlideshow slideshow = new TL_iv.pageBlockSlideshow();
        slideshow.items.add(photo(11));
        final TL_iv.pageBlockVideo video = new TL_iv.pageBlockVideo();
        video.video_id = 12;
        video.spoiler = true;
        slideshow.items.add(video);
        final FeedRich rich = rich(slideshow, block(new TL_iv.pageBlockHeading1(), "Sarlavha"), block(new TL_iv.pageBlockParagraph(), "Matn"));
        assertEquals("Sarlavha\n\nMatn", rich.text());
        assertEquals(2, rich.pictures.size());
        assertEquals(11, rich.pictures.get(0).id);
        assertFalse(rich.pictures.get(0).video);
        assertTrue(rich.pictures.get(1).video && rich.pictures.get(1).spoiler);
    }

    @Test
    public void picturesInsideGroupsAndCollagesKeepTheirOrder() {
        final TL_iv.pageBlockCollage collage = new TL_iv.pageBlockCollage();
        collage.items.add(photo(2));
        collage.items.add(photo(3));
        final TL_iv.pageBlockGroup group = new TL_iv.pageBlockGroup();
        group.blocks.add(photo(1));
        group.blocks.add(collage);
        final FeedRich rich = rich(group, photo(4));
        for (int i = 0; i < 4; i++) assertEquals(i + 1, rich.pictures.get(i).id);
        assertEquals("", rich.text());
    }

    @Test
    public void everyPictureOfASlideshowReachesThePage() {
        final TL_iv.pageBlockSlideshow slideshow = new TL_iv.pageBlockSlideshow();
        final TL_iv.pageBlockGroup group = new TL_iv.pageBlockGroup();
        for (int i = 0; i < 10; i++) {
            if (i == 4) slideshow.items.add(group);
            if (i == 4 || i == 5) group.blocks.add(photo(i));
            else slideshow.items.add(photo(i));
        }
        final FeedRich rich = rich(slideshow, block(new TL_iv.pageBlockHeading1(), "Sarlavha"));
        assertEquals(10, rich.pictures.size());
        for (int i = 0; i < 10; i++) assertEquals(i, rich.pictures.get(i).id);
    }

    @Test
    public void aCutMessageIsNoticed() {
        final TL_iv.RichMessage message = new TL_iv.RichMessage();
        message.blocks.add(photo(1));
        message.blocks.add(photo(2));
        for (int i = 1; i <= 2; i++) {
            assertTrue("a picture is only named", FeedRich.isCut(message));
            final TLRPC.TL_photo photo = new TLRPC.TL_photo();
            photo.id = i;
            message.photos.add(photo);
        }
        assertFalse(FeedRich.isCut(message));
        message.part = true;
        assertTrue(FeedRich.isCut(message));
    }

    @Test
    public void headingIsBoldAndExactlyCovered() {
        final FeedRich rich = rich(block(new TL_iv.pageBlockParagraph(), "Bir"), block(new TL_iv.pageBlockHeading2(), "  Ikki  "));
        assertEquals("Bir\n\nIkki", rich.text());
        assertEquals(1, rich.entities.size());
        assertTrue(rich.entities.get(0) instanceof TLRPC.TL_messageEntityBold);
        assertEquals("Ikki", covered(rich, rich.entities.get(0)));
    }

    @Test
    public void linkKeepsItsAddressAndPlace() {
        final TL_iv.textUrl link = with(new TL_iv.textUrl(), with(new TL_iv.textBold(), plain("havola")));
        link.url = "https://example.com";
        final TL_iv.pageBlockParagraph paragraph = new TL_iv.pageBlockParagraph();
        paragraph.text = concat(plain(" Mana "), link, plain(" va davomi "));
        final FeedRich rich = rich(paragraph);
        assertEquals("Mana havola va davomi", rich.text());
        assertEquals(2, rich.entities.size());
        for (TLRPC.MessageEntity entity : rich.entities) assertEquals("havola", covered(rich, entity));
        assertEquals("https://example.com", rich.entities.get(1).url);
    }

    @Test
    public void listsGetMarksOnTheirOwnLines() {
        final TL_iv.pageBlockList list = new TL_iv.pageBlockList();
        for (String text : new String[] {"olma", "", "nok"}) {
            final TL_iv.TL_pageListItemText item = new TL_iv.TL_pageListItemText();
            item.text = plain(text);
            list.items.add(item);
        }
        final TL_iv.pageBlockOrderedList ordered = new TL_iv.pageBlockOrderedList();
        final TL_iv.TL_pageListOrderedItemBlocks first = new TL_iv.TL_pageListOrderedItemBlocks();
        first.blocks.add(block(new TL_iv.pageBlockParagraph(), "bir"));
        first.blocks.add(block(new TL_iv.pageBlockParagraph(), "davomi"));
        ordered.items.add(first);
        assertEquals("Ro'yxat\n\n• olma\n• nok\n\n1. bir\ndavomi", rich(block(new TL_iv.pageBlockParagraph(), "Ro'yxat"), list, ordered).text());
    }

    @Test
    public void quoteOfBlocksIsCoveredWithoutTheGapBeforeIt() {
        final TL_iv.pageBlockBlockquoteBlocks quote = new TL_iv.pageBlockBlockquoteBlocks();
        quote.blocks.add(block(new TL_iv.pageBlockParagraph(), "iqtibos"));
        final FeedRich rich = rich(block(new TL_iv.pageBlockParagraph(), "Bir"), quote);
        assertEquals("iqtibos", covered(rich, rich.entities.get(0)));
    }

    @Test
    public void tableIsReadByRows() {
        final TL_iv.pageBlockTable table = new TL_iv.pageBlockTable();
        for (String[] row : new String[][] {{"Shahar", "Narx"}, {"", ""}, {"Buxoro", "5"}}) {
            final TL_iv.pageTableRow line = new TL_iv.pageTableRow();
            for (String text : row) {
                final TL_iv.pageTableCell cell = new TL_iv.pageTableCell();
                cell.text = plain(text);
                line.cells.add(cell);
            }
            table.rows.add(line);
        }
        assertEquals("Shahar · Narx\nBuxoro · 5", rich(table).text());
    }

    @Test
    public void blocksWithoutWordsAddNothing() {
        final TL_iv.pageBlockDetails details = new TL_iv.pageBlockDetails();
        details.title = plain("Batafsil");
        details.blocks.add(block(new TL_iv.pageBlockParagraph(), "yopiq"));
        assertEquals("Matn\n\nBatafsil", rich(new TL_iv.pageBlockDivider(), new TL_iv.pageBlockUnsupported(), new TL_iv.pageBlockMap(),
            block(new TL_iv.pageBlockParagraph(), "Matn"), block(new TL_iv.pageBlockParagraph(), " \u00A0 "), details).text());
    }

    @Test
    public void shadeIsStrongBehindTheWordsAndEndsSoftly() {
        final FeedShade shade = new FeedShade(1000, 300, 200);
        assertEquals(0.3f, shade.at[1], 0.001f);
        assertEquals(FeedShade.WORDS, shade.alpha[1], 0.001f);
        for (int i = 1; i < shade.at.length; i++) {
            assertTrue(shade.at[i] >= shade.at[i - 1]);
            assertTrue(shade.alpha[i] <= shade.alpha[i - 1]);
            assertTrue(i == 1 || shade.alpha[i - 1] - shade.alpha[i] < 0.16f);
        }
        assertEquals(0.5f, shade.at[shade.at.length - 2], 0.001f);
        assertEquals(0f, shade.alpha[shade.alpha.length - 2], 0.001f);
    }
}
