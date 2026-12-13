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

package org.apache.poi.ddf;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.apache.poi.util.LittleEndian;
import org.apache.poi.util.RecordFormatException;
import org.junit.jupiter.api.Test;

class TestEscherBSERecordMalformedInput {

    @Test
    void truncatedBSEPayloadDoesNotProduceNegativeRemainingLength() {
        byte[] data = new byte[44];

        LittleEndian.putShort(data, 2, EscherBSERecord.RECORD_ID);
        // A BSE record has 36 bytes of fixed fields after its 8-byte header.
        // This malformed record declares only 35 bytes of payload.
        LittleEndian.putInt(data, 4, 35);
        EscherBSERecord record = new EscherBSERecord();
        DefaultEscherRecordFactory factory = new DefaultEscherRecordFactory();
        RecordFormatException e = assertThrows(RecordFormatException.class,
                () -> record.fillFields(data, 0, factory));
        assertTrue(e.getMessage().contains("needs at least 36"), e.getMessage());
        assertEquals(0, record.getRemainingData().length);
    }

    /**
     * Some third-party writers store a BSE length exactly 0x10000 smaller than the blip it
     * holds, as if a carry into the upper 16 bits was lost. Excel opens such files, so POI
     * keeps the blip and steps over it by the blip's length, which keeps the next record
     * in the BStoreContainer aligned.
     */
    @Test
    void blipOverrunningItsBSEIsKeptAndNextSiblingStaysAligned() {
        final int pictureLen = 0x10000 + 100;
        final int blipLen = 8 + 17 + pictureLen;
        final int firstBseLen = 8 + 36 + blipLen;
        final int secondBseLen = 8 + 36;

        byte[] data = new byte[8 + firstBseLen + secondBseLen];
        putHeader(data, 0, 0x000F, EscherRecordTypes.BSTORE_CONTAINER.typeID, firstBseLen + secondBseLen);
        int pos = putBSE(data, 8, 36 + blipLen - 0x10000, (byte) 1);
        putHeader(data, pos, 0x6E00, EscherRecordTypes.BLIP_PNG.typeID, blipLen - 8);
        pos += blipLen;
        putBSE(data, pos, 36, (byte) 2);

        EscherContainerRecord container = new EscherContainerRecord();
        int consumed = container.fillFields(data, 0, new DefaultEscherRecordFactory());

        assertEquals(data.length, consumed);
        assertEquals(2, container.getChildCount());
        EscherBSERecord first = container.getChildById(EscherBSERecord.RECORD_ID);
        assertNotNull(first);
        assertEquals(pictureLen, first.getBlipRecord().getPicturedata().length);
        assertEquals(0, first.getRemainingData().length);
        EscherBSERecord second = (EscherBSERecord) container.getChild(1);
        assertEquals((byte) 2, second.getBlipTypeWin32());
        assertNull(second.getBlipRecord());
    }

    @Test
    void metafileBlipLengthPastTheDataIsReadWithinTheBSE() {
        // A WMF blip with no picture bytes, whose declared length runs 0x10000 past the data.
        // The BSE's own length ends with the data, so the blip is read within it.
        byte[] data = new byte[8 + 36 + 8 + 50];
        int pos = putBSE(data, 0, data.length - 8, (byte) 3);
        putHeader(data, pos, 0x2160, EscherRecordTypes.BLIP_WMF.typeID, 50 + 0x10000);

        EscherBSERecord record = new EscherBSERecord();
        assertEquals(data.length, record.fillFields(data, 0, new DefaultEscherRecordFactory()));
        assertInstanceOf(EscherMetafileBlip.class, record.getBlipRecord());
        assertEquals(0, record.getRemainingData().length);
    }

    @Test
    void blipOverrunThatIsNotALostCarryIsStillRejected() {
        final int blipLen = 8 + 17 + 100;
        byte[] data = new byte[8 + 36 + blipLen + 8 + 36];
        int pos = putBSE(data, 0, 36 + blipLen - 50, (byte) 6);
        putHeader(data, pos, 0x6E00, EscherRecordTypes.BLIP_PNG.typeID, blipLen - 8);

        assertRejected(data);
    }

    /**
     * A blip that overruns by exactly 0x10000 but whose BSE ends where a sibling record starts:
     * here the blip length is the one that's wrong, and trusting it would swallow the sibling.
     */
    @Test
    void blipOverrunThatWouldSwallowASiblingIsStillRejected() {
        final int blipLen = 8 + 17 + 100;
        byte[] data = new byte[8 + 36 + blipLen + 0x10000 + 8 + 36];
        int pos = putBSE(data, 0, 36 + blipLen, (byte) 6);
        putHeader(data, pos, 0x6E00, EscherRecordTypes.BLIP_PNG.typeID, blipLen - 8 + 0x10000);
        putBSE(data, pos + blipLen, 0x10000 - 8, (byte) 6);
        putBSE(data, pos + blipLen + 0x10000, 36, (byte) 6);

        assertRejected(data);
    }

    @Test
    void blipLengthNearIntMaxIsRejectedWithoutOverflow() {
        byte[] data = new byte[8 + 36 + 8 + 50];
        int pos = putBSE(data, 0, data.length - 8, (byte) 3);
        putHeader(data, pos, 0x2160, EscherRecordTypes.BLIP_WMF.typeID, 0x7FFFFFF0);

        assertRejected(data);
    }

    @Test
    void lostCarryBlipEndingTheDataIsKept() {
        final int pictureLen = 0x10000 + 100;
        final int blipLen = 8 + 17 + pictureLen;
        byte[] data = new byte[8 + 36 + blipLen];
        int pos = putBSE(data, 0, 36 + blipLen - 0x10000, (byte) 6);
        putHeader(data, pos, 0x6E00, EscherRecordTypes.BLIP_PNG.typeID, blipLen - 8);

        EscherBSERecord record = new EscherBSERecord();
        assertEquals(data.length, record.fillFields(data, 0, new DefaultEscherRecordFactory()));
        assertEquals(pictureLen, record.getBlipRecord().getPicturedata().length);
    }

    private static void assertRejected(byte[] data) {
        EscherBSERecord record = new EscherBSERecord();
        DefaultEscherRecordFactory factory = new DefaultEscherRecordFactory();
        RecordFormatException e = assertThrows(RecordFormatException.class,
                () -> record.fillFields(data, 0, factory));
        assertTrue(e.getMessage().contains("were declared"), e.getMessage());
    }

    private static int putBSE(byte[] data, int pos, int declaredLen, byte blipType) {
        putHeader(data, pos, 0x0002 | (blipType << 4), EscherBSERecord.RECORD_ID, declaredLen);
        data[pos + 8] = blipType;
        data[pos + 9] = blipType;
        return pos + 8 + 36;
    }

    private static void putHeader(byte[] data, int pos, int options, int recordId, int len) {
        LittleEndian.putShort(data, pos, (short) options);
        LittleEndian.putShort(data, pos + 2, (short) recordId);
        LittleEndian.putInt(data, pos + 4, len);
    }

    // BStoreContainer header (8), then per BSE: header (8), fixed fields (36), blip header (8)
    private static final int FIRST_BLIP_LENGTH = 8 + 8 + 36 + 4;

    @Test
    void negativeBlipLengthIsReadWithinTheBSE() {
        byte[] first = {1, 2, 3, 4, 5};
        byte[] second = {6, 7, 8};
        byte[] data = bstore(bse(first), bse(second));
        LittleEndian.putInt(data, FIRST_BLIP_LENGTH, -65536);

        List<EscherRecord> bses = read(data).getChildRecords();
        assertEquals(2, bses.size());
        EscherBSERecord bad = (EscherBSERecord) bses.get(0);
        assertArrayEquals(first, bad.getBlipRecord().getPicturedata());
        EscherBSERecord good = (EscherBSERecord) bses.get(1);
        assertArrayEquals(second, good.getBlipRecord().getPicturedata());
    }

    @Test
    void unreadableBlipKeepsItsBytesAndTheRecordsAfterIt() {
        // 12 bytes: a blip header and too little after it for a bitmap blip's uid
        EscherBSERecord stub = new EscherBSERecord();
        byte[] blipBytes = new byte[12];
        LittleEndian.putShort(blipBytes, 2, EscherBitmapBlip.RECORD_ID_PNG);
        LittleEndian.putInt(blipBytes, 4, -1);
        blipBytes[8] = 42;
        stub.setRemainingData(blipBytes);
        byte[] second = {6, 7, 8};
        byte[] data = bstore(stub, bse(second));

        EscherContainerRecord bstore = read(data);
        List<EscherRecord> bses = bstore.getChildRecords();
        assertEquals(2, bses.size());
        EscherBSERecord bad = (EscherBSERecord) bses.get(0);
        assertNull(bad.getBlipRecord());
        assertArrayEquals(blipBytes, bad.getRemainingData());
        assertArrayEquals(second, ((EscherBSERecord) bses.get(1)).getBlipRecord().getPicturedata());

        assertArrayEquals(data, bstore.serialize());
        EscherBSERecord copy = bad.copy();
        assertNull(copy.getBlipRecord());
    }

    @Test
    void blipThatFailsWithinItsLengthKeepsItsBytes() {
        // a bitmap blip that declares 4 bytes, fewer than its uid and marker need
        EscherBSERecord stub = new EscherBSERecord();
        byte[] blipBytes = new byte[12];
        LittleEndian.putShort(blipBytes, 2, EscherBitmapBlip.RECORD_ID_PNG);
        LittleEndian.putInt(blipBytes, 4, 4);
        stub.setRemainingData(blipBytes);
        byte[] second = {6, 7, 8};
        byte[] data = bstore(stub, bse(second));

        List<EscherRecord> bses = read(data).getChildRecords();
        assertEquals(2, bses.size());
        EscherBSERecord bad = (EscherBSERecord) bses.get(0);
        assertNull(bad.getBlipRecord());
        assertArrayEquals(blipBytes, bad.getRemainingData());
        assertArrayEquals(second, ((EscherBSERecord) bses.get(1)).getBlipRecord().getPicturedata());
    }

    @Test
    void blipLengthPastTheDataIsReadWithinTheBSE() {
        byte[] first = {1, 2, 3, 4, 5};
        byte[] second = {6, 7, 8};
        byte[] data = bstore(bse(first), bse(second));
        LittleEndian.putInt(data, FIRST_BLIP_LENGTH, 17 + first.length + 0x10000);

        List<EscherRecord> bses = read(data).getChildRecords();
        assertEquals(2, bses.size());
        EscherBSERecord bad = (EscherBSERecord) bses.get(0);
        assertArrayEquals(first, bad.getBlipRecord().getPicturedata());
        assertArrayEquals(second, ((EscherBSERecord) bses.get(1)).getBlipRecord().getPicturedata());
    }

    @Test
    void plainBlipLengthPastTheDataIsReadWithinTheBSE() {
        // a blip type with no class of its own, which reads whatever bytes there are
        byte[] first = {1, 2, 3, 4, 5};
        EscherBSERecord stub = new EscherBSERecord();
        byte[] blipBytes = new byte[8 + first.length];
        LittleEndian.putShort(blipBytes, 2, (short) 0xF020);
        LittleEndian.putInt(blipBytes, 4, first.length + 0x10000);
        System.arraycopy(first, 0, blipBytes, 8, first.length);
        stub.setRemainingData(blipBytes);
        byte[] second = {6, 7, 8};
        byte[] data = bstore(stub, bse(second));

        List<EscherRecord> bses = read(data).getChildRecords();
        assertEquals(2, bses.size());
        EscherBSERecord bad = (EscherBSERecord) bses.get(0);
        assertArrayEquals(first, bad.getBlipRecord().getPicturedata());
        assertEquals(0, bad.getRemainingData().length);
        assertArrayEquals(second, ((EscherBSERecord) bses.get(1)).getBlipRecord().getPicturedata());
    }

    @Test
    void dataEndingInsideTheBlipHeaderKeepsItsBytes() {
        byte[] data = new byte[8 + 36 + 5];
        int pos = putBSE(data, 0, 36 + 5, (byte) 6);
        LittleEndian.putShort(data, pos + 2, EscherBitmapBlip.RECORD_ID_PNG);
        data[pos + 4] = 42;

        EscherBSERecord record = new EscherBSERecord();
        assertEquals(data.length, record.fillFields(data, 0, new DefaultEscherRecordFactory()));
        assertNull(record.getBlipRecord());
        assertArrayEquals(Arrays.copyOfRange(data, pos, data.length), record.getRemainingData());
    }

    @Test
    void blipOverItsSizeLimitStillThrows() {
        // a WMF blip whose length is right, holding 20 bytes of picture data
        byte[] data = new byte[8 + 36 + 8 + 50 + 20];
        int pos = putBSE(data, 0, data.length - 8, (byte) 3);
        putHeader(data, pos, 0x2160, EscherRecordTypes.BLIP_WMF.typeID, 50 + 20);
        // uid (16), cb (4), bounds (16), size (8), then cbSave
        LittleEndian.putInt(data, pos + 8 + 44, 20);
        data[pos + 8 + 48] = (byte) 0xFE; // not compressed

        int max = EscherMetafileBlip.getMaxRecordLength();
        EscherMetafileBlip.setMaxRecordLength(10);
        try {
            EscherBSERecord record = new EscherBSERecord();
            DefaultEscherRecordFactory factory = new DefaultEscherRecordFactory();
            RecordFormatException e = assertThrows(RecordFormatException.class,
                    () -> record.fillFields(data, 0, factory));
            assertTrue(e.getMessage().contains("setMaxRecordLength"), e.getMessage());
        } finally {
            EscherMetafileBlip.setMaxRecordLength(max);
        }
    }

    @Test
    void readableBlipThatOverrunsItsBSEStillThrows() {
        byte[] data = bstore(bse(new byte[]{1, 2, 3, 4, 5}), bse(new byte[]{6, 7, 8}));
        // the BSE declares 4 bytes fewer than its blip uses, and the blip's bytes are all there
        int bseLength = 8 + 4;
        LittleEndian.putInt(data, bseLength, LittleEndian.getInt(data, bseLength) - 4);
        DefaultEscherRecordFactory factory = new DefaultEscherRecordFactory();
        EscherRecord bstore = factory.createRecord(data, 0);
        RecordFormatException e = assertThrows(RecordFormatException.class,
                () -> bstore.fillFields(data, 0, factory));
        assertTrue(e.getMessage().contains("consumed"), e.getMessage());
    }

    private static EscherBSERecord bse(byte[] pictureData) {
        EscherBitmapBlip blip = new EscherBitmapBlip();
        blip.setRecordId(EscherBitmapBlip.RECORD_ID_PNG);
        blip.setPictureData(pictureData);
        EscherBSERecord bse = new EscherBSERecord();
        bse.setBlipRecord(blip);
        return bse;
    }

    private static byte[] bstore(EscherBSERecord... bses) {
        EscherContainerRecord bstore = new EscherContainerRecord();
        bstore.setRecordId(EscherContainerRecord.BSTORE_CONTAINER);
        bstore.setOptions((short) 0x000F);
        for (EscherBSERecord bse : bses) {
            bstore.addChildRecord(bse);
        }
        return bstore.serialize();
    }

    private static EscherContainerRecord read(byte[] data) {
        DefaultEscherRecordFactory factory = new DefaultEscherRecordFactory();
        EscherContainerRecord bstore = (EscherContainerRecord) factory.createRecord(data, 0);
        assertEquals(data.length, bstore.fillFields(data, 0, factory));
        return bstore;
    }
}
