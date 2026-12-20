/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */


package org.apache.poi.hemf.usermodel;

import static org.apache.poi.POITestCase.assertContains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.imageio.ImageIO;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.POIDataSamples;
import org.apache.poi.hemf.record.emf.HemfComment;
import org.apache.poi.hemf.record.emf.HemfComment.EmfComment;
import org.apache.poi.hemf.record.emf.HemfComment.EmfCommentDataFormat;
import org.apache.poi.hemf.record.emf.HemfComment.EmfCommentDataMultiformats;
import org.apache.poi.hemf.record.emf.HemfDraw;
import org.apache.poi.hemf.record.emf.HemfHeader;
import org.apache.poi.hemf.record.emf.HemfRecord;
import org.apache.poi.hemf.record.emf.HemfRecordType;
import org.apache.poi.hemf.record.emf.HemfText;
import org.apache.poi.hemf.record.emfplus.HemfPlusBrush.EmfPlusBrushType;
import org.apache.poi.hemf.record.emfplus.HemfPlusDraw.EmfPlusUnitType;
import org.apache.poi.hemf.record.emfplus.HemfPlusImage.EmfPlusBitmapDataType;
import org.apache.poi.hemf.record.emfplus.HemfPlusImage.EmfPlusImageDataType;
import org.apache.poi.hemf.record.emfplus.HemfPlusImage.EmfPlusMetafileDataType;
import org.apache.poi.hemf.record.emfplus.HemfPlusImage.EmfPlusWrapMode;
import org.apache.poi.hemf.record.emfplus.HemfPlusRecordType;
import org.apache.poi.hwmf.draw.HwmfRenderNesting;
import org.apache.poi.hwmf.record.HwmfRecord;
import org.apache.poi.hwmf.record.HwmfText;
import org.apache.poi.hwmf.usermodel.HwmfEmbedded;
import org.apache.poi.hwmf.usermodel.HwmfEmbeddedType;
import org.apache.poi.hwmf.usermodel.HwmfPicture;
import org.apache.poi.util.IOUtils;
import org.apache.poi.util.LittleEndian;
import org.apache.poi.util.LittleEndianInputStream;
import org.apache.poi.util.LittleEndianOutputStream;
import org.apache.poi.util.RecordFormatException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class TestHemfPicture {

    private static final POIDataSamples ss_samples = POIDataSamples.getSpreadSheetInstance();
    private static final POIDataSamples sl_samples = POIDataSamples.getSlideShowInstance();

    @Test
    void testBasicWindows() throws Exception {
        try (InputStream is = ss_samples.openResourceAsStream("SimpleEMF_windows.emf")) {
            HemfPicture pic = new HemfPicture(is);
            HemfHeader header = pic.getHeader();
            assertEquals(27864, header.getBytes());
            assertEquals(31, header.getRecords());
            assertEquals(3, header.getHandles());
            assertEquals(346000, header.getMicroDimension().getWidth(), 0);
            assertEquals(194000, header.getMicroDimension().getHeight(), 0);

            List<HemfRecord> records = pic.getRecords();

            assertEquals(31, records.size());
        }
    }

    @Test
    void testBasicMac() throws Exception {
        try (InputStream is = ss_samples.openResourceAsStream("SimpleEMF_mac.emf")) {
            HemfPicture pic = new HemfPicture(is);
            HemfHeader header = pic.getHeader();

            int records = 0;
            boolean extractedData = false;
            for (HemfRecord record : pic) {
                if (record.getEmfRecordType() == HemfRecordType.comment) {
                    HemfComment.EmfCommentData comment = ((EmfComment) record).getCommentData();
                    if (comment instanceof EmfCommentDataMultiformats) {
                        for (EmfCommentDataFormat d : ((EmfCommentDataMultiformats) comment).getFormats()) {
                            byte[] data = d.getRawData();
                            //make sure header starts at 0
                            assertEquals('%', data[0]);
                            assertEquals('P', data[1]);
                            assertEquals('D', data[2]);
                            assertEquals('F', data[3]);

                            //make sure byte array ends at EOF\n
                            assertEquals('E', data[data.length - 4]);
                            assertEquals('O', data[data.length - 3]);
                            assertEquals('F', data[data.length - 2]);
                            assertEquals('\n', data[data.length - 1]);
                            extractedData = true;
                        }
                    }
                }
                records++;
            }
            assertTrue(extractedData);
            assertEquals(header.getRecords(), records);
        }
    }

    @Test
    void testMacText() throws Exception {
        try (InputStream is = ss_samples.openResourceAsStream("SimpleEMF_mac.emf")) {
            HemfPicture pic = new HemfPicture(is);

            double lastY = -1;
            double lastX = -1;
            //derive this from the font information!
            long fudgeFactorX = 1000;
            StringBuilder sb = new StringBuilder();
            for (HemfRecord record : pic) {
                if (record.getEmfRecordType().equals(HemfRecordType.extTextOutW)) {
                    HemfText.EmfExtTextOutW extTextOutW = (HemfText.EmfExtTextOutW) record;
                    Point2D reference = extTextOutW.getReference();
                    if (lastY > -1 && lastY != reference.getY()) {
                        sb.append("\n");
                        lastX = -1;
                    }
                    if (lastX > -1 && reference.getX() - lastX > fudgeFactorX) {
                        sb.append(' ');
                    }
                    sb.append(extTextOutW.getText());
                    lastY = reference.getY();
                    lastX = reference.getX();
                }
            }
            String txt = sb.toString();
            assertContains(txt, "Tika http://incubator.apache.org");
            assertContains(txt, "Latest News\n");
        }
    }

    @Test
    void testWMFInsideEMF() throws Exception {

        byte[] wmfData = null;
        try (InputStream is = ss_samples.openResourceAsStream("63327.emf")) {
            HemfPicture pic = new HemfPicture(is);
            for (HemfRecord record : pic) {
                if (record.getEmfRecordType() == HemfRecordType.comment) {
                    HemfComment.EmfComment commentRecord = (HemfComment.EmfComment) record;
                    HemfComment.EmfCommentData emfCommentData = commentRecord.getCommentData();
                    if (emfCommentData instanceof HemfComment.EmfCommentDataWMF) {
                        wmfData = ((HemfComment.EmfCommentDataWMF) emfCommentData).getWMFData();
                    }
                }
            }
        }
        assertNotNull(wmfData);
        assertEquals(230, wmfData.length);
        HwmfPicture pict = new HwmfPicture(new ByteArrayInputStream(wmfData));
        String embedded = null;
        for (HwmfRecord r : pict.getRecords()) {
            if (r instanceof HwmfText.WmfTextOut) {
                embedded = ((HwmfText.WmfTextOut) r).getText(StandardCharsets.US_ASCII);
            }
        }
        assertNotNull(embedded);
        assertEquals("Hw.txt", embedded);
    }

    @Test
    void testWindowsText() throws Exception {
        try (InputStream is = ss_samples.openResourceAsStream("SimpleEMF_windows.emf")) {
            HemfPicture pic = new HemfPicture(is);
            double lastY = -1;
            double lastX = -1;
            long fudgeFactorX = 1000;//derive this from the font or frame/bounds information
            StringBuilder sb = new StringBuilder();
            Set<String> expectedParts = new HashSet<>();
            expectedParts.add("C:\\Users\\tallison\\");
            expectedParts.add("testPDF.pdf");
            int foundExpected = 0;
            for (HemfRecord record : pic) {
                if (record.getEmfRecordType().equals(HemfRecordType.extTextOutW)) {
                    HemfText.EmfExtTextOutW extTextOutW = (HemfText.EmfExtTextOutW) record;
                    Point2D reference = extTextOutW.getReference();
                    if (lastY > -1 && lastY != reference.getY()) {
                        sb.append("\n");
                        lastX = -1;
                    }
                    if (lastX > -1 && reference.getX() - lastX > fudgeFactorX) {
                        sb.append(' ');
                    }
                    String txt = extTextOutW.getText();
                    if (expectedParts.contains(txt)) {
                        foundExpected++;
                    }
                    sb.append(txt);
                    lastY = reference.getY();
                    lastX = reference.getX();
                }
            }
            String txt = sb.toString();
            assertContains(txt, "C:\\Users\\tallison\\\n");
            assertContains(txt, "asf2-git-1.x\\tika-\n");
            assertEquals(expectedParts.size(), foundExpected);
        }
    }

    @Test
    void testInfiniteLoopOnFile() throws Exception {
        try (InputStream is = ss_samples.openResourceAsStream("61294.emf")) {
            HemfPicture pic = new HemfPicture(is);
            assertThrows(RecordFormatException.class, () -> pic.forEach(r -> {}));
        }
    }

    @Test
    void testInfiniteLoopOnByteArray() throws Exception {
        try (InputStream is = ss_samples.openResourceAsStream("61294.emf")) {
            UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
            IOUtils.copy(is, bos);

            HemfPicture pic = new HemfPicture(bos.toInputStream());
            assertThrows(RecordFormatException.class, () -> pic.forEach(r -> {}));
        }
    }

    @Test
    void testAssertion() throws Exception {
        try (InputStream is = ss_samples.openResourceAsStream("clusterfuzz-testcase-minimized-POIFileHandlerFuzzer-5318384433823744.emf")) {
            UnsynchronizedByteArrayOutputStream bos = UnsynchronizedByteArrayOutputStream.builder().get();
            IOUtils.copy(is, bos);

            HemfPicture pic = new HemfPicture(bos.toInputStream());
            assertThrows(RecordFormatException.class, () -> pic.forEach(r -> {}));
        }
    }

    @Test
    void testHeaderDescriptionBoundsAreValidated() throws Exception {
        HemfHeader header = new HemfHeader();
        byte[] data = createHeaderRecordData(0x40000001L, 88);

        try (LittleEndianInputStream leis = new LittleEndianInputStream(new ByteArrayInputStream(data))) {
            assertThrows(RecordFormatException.class,
                    () -> header.init(leis, data.length, HemfRecordType.header.id));
        }
    }

    @Test
    void testHeaderDescriptionParsesValidUtf16lePayload() throws Exception {
        HemfHeader header = new HemfHeader();
        byte[] data = createHeaderRecordDataWithDescription("POI");

        try (LittleEndianInputStream leis = new LittleEndianInputStream(new ByteArrayInputStream(data))) {
            header.init(leis, data.length, HemfRecordType.header.id);
            assertEquals("POI", header.getDescription());
        }
    }

    @Test
    void testEmfPolyDrawInvalidCount() throws Exception {
        HemfDraw.EmfPolyDraw record = new HemfDraw.EmfPolyDraw();
        byte[] data = new byte[20];
        org.apache.poi.util.LittleEndian.putInt(data, 16, Integer.MAX_VALUE);
        try (LittleEndianInputStream leis = new LittleEndianInputStream(new ByteArrayInputStream(data))) {
            assertThrows(RecordFormatException.class,
                () -> record.init(leis, data.length, HemfRecordType.polyDraw.id));
        }
    }

    /**
     * A Count field is an unsigned 32-bit value, so it has to be bounds checked while it is
     * still a long. Narrowing it first made the conversion fail before the check could run.
     */
    @Test
    void testEmfPolyDrawCountAboveIntMax() throws Exception {
        HemfDraw.EmfPolyDraw record = new HemfDraw.EmfPolyDraw();
        byte[] data = new byte[20];
        LittleEndian.putUInt(data, 16, 0xFFFFFFFFL);
        try (LittleEndianInputStream leis = new LittleEndianInputStream(new ByteArrayInputStream(data))) {
            assertThrows(RecordFormatException.class,
                () -> record.init(leis, data.length, HemfRecordType.polyDraw.id));
        }
    }

    /**
     * EMR_POLYGON and EMR_POLYBEZIER cap the point count at 16K and ignore the remainder, so a
     * count above Integer.MAX_VALUE has to be clamped rather than rejected.
     */
    @Test
    void testEmfPolygonCountAboveIntMaxIsClamped() throws Exception {
        assertPointCountClamped(new HemfDraw.EmfPolygon(), HemfRecordType.polygon.id);
        assertPointCountClamped(new HemfDraw.EmfPolyBezier(), HemfRecordType.polyBezier.id);
    }

    private static void assertPointCountClamped(HemfRecord record, long recordId) throws Exception {
        // 16 bytes of bounds, a 4 byte count, then room for the 16K points the cap allows
        byte[] data = new byte[16 + 4 + 16384 * 8];
        LittleEndian.putUInt(data, 16, 0xFFFFFFFFL);
        try (LittleEndianInputStream leis = new LittleEndianInputStream(new ByteArrayInputStream(data))) {
            long size = record.init(leis, data.length, recordId);
            assertTrue(size <= data.length, "read " + size + " bytes of a " + data.length + " byte record");
        }
    }

    @Test
    void testEmfCommentWmfSizeAboveIntMax() throws Exception {
        HemfComment.EmfCommentDataWMF record = new HemfComment.EmfCommentDataWMF();
        byte[] data = new byte[20];
        LittleEndian.putUInt(data, 0, HemfComment.HemfCommentRecordType.emfWMF.id & 0xFFFFFFFFL);
        LittleEndian.putUInt(data, 16, 0xFFFFFFFFL);
        try (LittleEndianInputStream leis = new LittleEndianInputStream(new ByteArrayInputStream(data))) {
            assertThrows(RecordFormatException.class, () -> record.init(leis, data.length));
        }
    }

    @Test
    void testEmfCommentBeginGroupDescriptionAboveIntMax() throws Exception {
        HemfComment.EmfCommentDataBeginGroup record = new HemfComment.EmfCommentDataBeginGroup();
        byte[] data = new byte[24];
        LittleEndian.putUInt(data, 0, HemfComment.HemfCommentRecordType.emfBeginGroup.id & 0xFFFFFFFFL);
        LittleEndian.putUInt(data, 20, 0xFFFFFFFFL);
        try (LittleEndianInputStream leis = new LittleEndianInputStream(new ByteArrayInputStream(data))) {
            assertThrows(RecordFormatException.class, () -> record.init(leis, data.length));
        }
    }

    @Test
    void nestedWmfEmf() throws Exception {
        try (InputStream is = sl_samples.openResourceAsStream("nested_wmf.emf")) {
            HemfPicture emf1 = new HemfPicture(is);
            List<HwmfEmbedded> embeds = new ArrayList<>();
            emf1.getEmbeddings().forEach(embeds::add);
            assertEquals(1, embeds.size());
            assertEquals(HwmfEmbeddedType.WMF, embeds.get(0).getEmbeddedType());

            HwmfPicture wmf = new HwmfPicture(new ByteArrayInputStream(embeds.get(0).getRawData()));
            embeds.clear();
            wmf.getEmbeddings().forEach(embeds::add);
            assertEquals(3, embeds.size());
            assertEquals(HwmfEmbeddedType.EMF, embeds.get(0).getEmbeddedType());

            HemfPicture emf2 = new HemfPicture(new ByteArrayInputStream(embeds.get(0).getRawData()));
            embeds.clear();
            emf2.getEmbeddings().forEach(embeds::add);
            assertTrue(embeds.isEmpty());
        }
    }


    /* govdocs1 064213.doc-0.emf contains an example of extextouta */

    private static byte[] createHeaderRecordData(long nDescription, long offDescription) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        LittleEndianOutputStream leos = new LittleEndianOutputStream(bos);

        for (int i = 0; i < 8; i++) {
            leos.writeInt(0);
        }
        leos.writeInt(0x464D4520);
        leos.writeInt(0x00010000);
        leos.writeUInt(0);
        leos.writeUInt(1);
        leos.writeShort(1);
        leos.writeShort(0);
        leos.writeUInt(nDescription);
        leos.writeUInt(offDescription);
        leos.writeUInt(0);
        for (int i = 0; i < 4; i++) {
            leos.writeInt(0);
        }

        return bos.toByteArray();
    }

    private static byte[] createHeaderRecordDataWithDescription(String description) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        LittleEndianOutputStream leos = new LittleEndianOutputStream(bos);

        byte[] descriptionBytes = description.getBytes(StandardCharsets.UTF_16LE);
        long nDescription = description.length() + 1L;
        long offDescription = 88L;

        for (int i = 0; i < 8; i++) {
            leos.writeInt(0);
        }
        leos.writeInt(0x464D4520);
        leos.writeInt(0x00010000);
        leos.writeUInt(0);
        leos.writeUInt(1);
        leos.writeShort(1);
        leos.writeShort(0);
        leos.writeUInt(nDescription);
        leos.writeUInt(offDescription);
        leos.writeUInt(0);
        for (int i = 0; i < 4; i++) {
            leos.writeInt(0);
        }

        leos.write(descriptionBytes);
        leos.writeShort(0);
        return bos.toByteArray();
    }

    @ParameterizedTest
    @CsvSource({ "2, 24", "3, 12", "4, 12" })
    void nestedMetafileImages(int drawsPerLevel, int levels) {
        // an EMF+ image object whose embedded metafile contains the same construct again - each
        // level multiplies the number of image draws below it, so the files built here expand to
        // drawsPerLevel^levels draws when the nesting isn't bounded
        byte[] emf = emfFile(new byte[0]);
        for (int i = 0; i < levels; i++) {
            emf = emfFile(emfPlusImageRecords(emf, drawsPerLevel));
        }
        assertNestedRenderReturns(emf);
    }

    @ParameterizedTest
    @CsvSource({ "2, 20", "3, 12", "4, 10" })
    void nestedMetafileTextureBrushes(int fillsPerLevel, int levels) {
        // the same nesting through texture brushes - the brush image is rendered into a buffered
        // image with a graphics context of its own, so the embedded metafile doesn't inherit the
        // graphics context it is drawn into
        byte[] emf = emfFile(new byte[0]);
        for (int i = 0; i < levels; i++) {
            emf = emfFile(emfPlusTextureBrushRecords(emf, fillsPerLevel));
        }
        assertNestedRenderReturns(emf);
    }

    @ParameterizedTest
    @CsvSource({ "false, 200", "true, 200" })
    void nestedMetafilesDrawnManyTimes(boolean brush, int topLevelRecords) {
        // the limit on the embedded metafiles applies to the whole render of the outermost metafile
        // and doesn't start anew for each of its records - otherwise each of the records can use
        // up the whole limit and the work grows with the number of records
        byte[] inner = emfFile(new byte[0]);
        for (int i = 0; i < 10; i++) {
            inner = emfFile(brush ? emfPlusTextureBrushRecords(inner, 4) : emfPlusImageRecords(inner, 4));
        }
        byte[] emf = emfFile(brush
            ? emfPlusTextureBrushRecords(inner, topLevelRecords)
            : emfPlusImageRecords(inner, topLevelRecords));
        assertNestedRenderReturns(emf);
    }

    @Test
    void bitmapsInNestedMetafile() throws Exception {
        // only metafiles count against the limit on embedded images - a metafile with more bitmaps
        // than that limit is rendered completely, also if it is embedded in another metafile
        int bitmaps = HwmfRenderNesting.DEFAULT_MAX_NESTED_RENDERS + 500;
        int direct = countPaintedPixels(emfFile(bitmapRecords(bitmaps)));
        assertEquals(bitmaps * 4, direct);
        assertEquals(direct, countPaintedPixels(nestedBitmaps(bitmaps)));
    }

    @Test
    void nestedMetafileLimits() throws Exception {
        final int bitmapPixels = 5 * 4;
        // the bitmaps are 3 levels below the outermost metafile
        byte[] emf = emfFile(emfPlusImageRecords(emfFile(emfPlusImageRecords(nestedBitmaps(5), 1)), 1));
        assertEquals(bitmapPixels, countPaintedPixels(emf));

        final int maxDepth = HwmfRenderNesting.getMaxNestingDepth();
        final int maxRenders = HwmfRenderNesting.getMaxNestedRenders();
        assertEquals(HwmfRenderNesting.DEFAULT_MAX_NESTING_DEPTH, maxDepth);
        assertEquals(HwmfRenderNesting.DEFAULT_MAX_NESTED_RENDERS, maxRenders);
        try {
            HwmfRenderNesting.setMaxNestingDepth(2);
            assertEquals(0, countPaintedPixels(emf));
            HwmfRenderNesting.setMaxNestingDepth(3);
            assertEquals(bitmapPixels, countPaintedPixels(emf));

            HwmfRenderNesting.setMaxNestedRenders(2);
            assertEquals(0, countPaintedPixels(emf));
            HwmfRenderNesting.setMaxNestedRenders(3);
            assertEquals(bitmapPixels, countPaintedPixels(emf));
            // and the same again, as the count starts anew with each outermost metafile
            assertEquals(bitmapPixels, countPaintedPixels(emf));
        } finally {
            HwmfRenderNesting.setMaxNestingDepth(maxDepth);
            HwmfRenderNesting.setMaxNestedRenders(maxRenders);
        }
    }

    /** an EMF file with an embedded EMF, which draws the given number of bitmaps */
    private static byte[] nestedBitmaps(int bitmaps) throws IOException {
        return emfFile(emfPlusImageRecords(emfFile(bitmapRecords(bitmaps)), 1));
    }

    private static int countPaintedPixels(byte[] emf) throws IOException {
        BufferedImage bi = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            new HemfPicture(new ByteArrayInputStream(emf)).draw(g, new Rectangle2D.Double(0, 0, 100, 100));
        } finally {
            g.dispose();
        }
        int painted = 0;
        for (int y = 0; y < bi.getHeight(); y++) {
            for (int x = 0; x < bi.getWidth(); x++) {
                if ((bi.getRGB(x, y) >>> 24) != 0) {
                    painted++;
                }
            }
        }
        return painted;
    }

    /** EMF+ records which draw a 2x2 pixel bitmap {@code drawCount} times, each time to a place of its own */
    private static byte[] bitmapRecords(int drawCount) throws IOException {
        BufferedImage img = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 4; i++) {
            img.setRGB(i % 2, i / 2, 0xFFFF0000);
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(img, "png", png);

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        LittleEndianOutputStream leos = new LittleEndianOutputStream(bos);

        // EmfPlusObject - object 1 is an image holding a compressed bitmap
        leos.writeShort((int) HemfPlusRecordType.object.id);
        leos.writeShort(0x0500 | 1);
        leos.writeUInt(40 + png.size());
        leos.writeUInt(28 + png.size());
        leos.writeInt(0xDBC01001);
        leos.writeInt(EmfPlusImageDataType.BITMAP.id);
        // width, height, stride and pixel format
        leos.writeInt(2);
        leos.writeInt(2);
        leos.writeInt(8);
        leos.writeInt(0);
        leos.writeInt(EmfPlusBitmapDataType.COMPRESSED.id);
        leos.write(png.toByteArray());

        // EmfPlusDrawImage - draw object 1
        for (int d = 0; d < drawCount; d++) {
            leos.writeShort((int) HemfPlusRecordType.drawImage.id);
            leos.writeShort(1);
            leos.writeUInt(52);
            leos.writeUInt(40);
            // the image attributes point to a stock object
            leos.writeInt(0x80000000);
            leos.writeInt(EmfPlusUnitType.Pixel.id);
            // source rectangle
            leos.writeInt(Float.floatToIntBits(0));
            leos.writeInt(Float.floatToIntBits(0));
            leos.writeInt(Float.floatToIntBits(2));
            leos.writeInt(Float.floatToIntBits(2));
            // destination rectangle
            leos.writeInt(Float.floatToIntBits((d % 50) * 2));
            leos.writeInt(Float.floatToIntBits((d / 50) * 2));
            leos.writeInt(Float.floatToIntBits(2));
            leos.writeInt(Float.floatToIntBits(2));
        }

        return bos.toByteArray();
    }

    private static void assertNestedRenderReturns(byte[] emf) {
        assertTrue(emf.length < 20_000, "unexpected size of the nested emf: " + emf.length);

        BufferedImage bi = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            HemfPicture pic = new HemfPicture(new ByteArrayInputStream(emf));
            assertTimeoutPreemptively(Duration.ofSeconds(30),
                () -> pic.draw(g, new Rectangle2D.Double(0, 0, 100, 100)));
        } finally {
            g.dispose();
        }
    }

    /** an EMF file which carries {@code emfPlus} in an EMF+ comment record */
    private static byte[] emfFile(byte[] emfPlus) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        LittleEndianOutputStream leos = new LittleEndianOutputStream(bos);

        // EMR_HEADER
        leos.writeUInt(HemfRecordType.header.id);
        leos.writeUInt(88);
        for (int i = 0; i < 2; i++) {
            // bounds and frame rectangle
            leos.writeInt(0);
            leos.writeInt(0);
            leos.writeInt(100);
            leos.writeInt(100);
        }
        leos.writeInt(0x464D4520);
        leos.writeInt(0x00010000);
        leos.writeUInt(88 + (emfPlus.length == 0 ? 0 : 16 + emfPlus.length));
        leos.writeUInt(emfPlus.length == 0 ? 1 : 2);
        leos.writeShort(1);
        leos.writeShort(0);
        // no description and no palette entries
        leos.writeUInt(0);
        leos.writeUInt(0);
        leos.writeUInt(0);
        for (int i = 0; i < 4; i++) {
            // device and milli dimension
            leos.writeInt(100);
        }

        if (emfPlus.length > 0) {
            // EMR_COMMENT carrying the EMF+ records
            leos.writeUInt(HemfRecordType.comment.id);
            leos.writeUInt(16 + emfPlus.length);
            leos.writeUInt(4 + emfPlus.length);
            leos.writeUInt(HemfComment.HemfCommentRecordType.emfPlus.id);
            leos.write(emfPlus);
        }

        return bos.toByteArray();
    }

    private static byte[] emfPlusImageRecords(byte[] image, int drawCount) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        LittleEndianOutputStream leos = new LittleEndianOutputStream(bos);

        // EmfPlusObject - object 1 is an image holding an embedded EMF
        leos.writeShort((int) HemfPlusRecordType.object.id);
        leos.writeShort(0x0500 | 1);
        leos.writeUInt(28 + image.length);
        leos.writeUInt(16 + image.length);
        leos.writeInt(0xDBC01001);
        leos.writeInt(EmfPlusImageDataType.METAFILE.id);
        leos.writeInt(EmfPlusMetafileDataType.Emf.id);
        leos.writeInt(image.length);
        leos.write(image);

        // EmfPlusDrawImage - draw object 1
        for (int d = 0; d < drawCount; d++) {
            leos.writeShort((int) HemfPlusRecordType.drawImage.id);
            leos.writeShort(1);
            leos.writeUInt(52);
            leos.writeUInt(40);
            // the image attributes point to a stock object
            leos.writeInt(0x80000000);
            leos.writeInt(EmfPlusUnitType.Pixel.id);
            for (int i = 0; i < 2; i++) {
                // source and destination rectangle
                leos.writeInt(Float.floatToIntBits(0));
                leos.writeInt(Float.floatToIntBits(0));
                leos.writeInt(Float.floatToIntBits(100));
                leos.writeInt(Float.floatToIntBits(100));
            }
        }

        return bos.toByteArray();
    }

    private static byte[] emfPlusTextureBrushRecords(byte[] image, int fillCount) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        LittleEndianOutputStream leos = new LittleEndianOutputStream(bos);

        // EmfPlusObject - object 1 is a texture brush whose image holds an embedded EMF
        leos.writeShort((int) HemfPlusRecordType.object.id);
        leos.writeShort(0x0100 | 1);
        leos.writeUInt(44 + image.length);
        leos.writeUInt(32 + image.length);
        leos.writeInt(0xDBC01001);
        leos.writeInt(EmfPlusBrushType.TEXTURE_FILL.id);
        // brush data flags - no transform follows - and the wrap mode
        leos.writeInt(0);
        leos.writeInt(EmfPlusWrapMode.WRAP_MODE_TILE.id);
        leos.writeInt(0xDBC01001);
        leos.writeInt(EmfPlusImageDataType.METAFILE.id);
        leos.writeInt(EmfPlusMetafileDataType.Emf.id);
        leos.writeInt(image.length);
        leos.write(image);

        // EmfPlusFillRects - fill with brush 1
        for (int f = 0; f < fillCount; f++) {
            leos.writeShort((int) HemfPlusRecordType.fillRects.id);
            leos.writeShort(0);
            leos.writeUInt(36);
            leos.writeUInt(24);
            leos.writeInt(1);
            leos.writeInt(1);
            leos.writeInt(Float.floatToIntBits(0));
            leos.writeInt(Float.floatToIntBits(0));
            leos.writeInt(Float.floatToIntBits(100));
            leos.writeInt(Float.floatToIntBits(100));
        }

        return bos.toByteArray();
    }
}
