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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void blipRunningPastTheDataIsStillRejected() {
        // A WMF blip with no picture bytes, whose declared length runs 0x10000 past the data
        byte[] data = new byte[8 + 36 + 8 + 50];
        int pos = putBSE(data, 0, data.length - 8, (byte) 3);
        putHeader(data, pos, 0x2160, EscherRecordTypes.BLIP_WMF.typeID, 50 + 0x10000);

        EscherBSERecord record = new EscherBSERecord();
        DefaultEscherRecordFactory factory = new DefaultEscherRecordFactory();
        RecordFormatException e = assertThrows(RecordFormatException.class,
                () -> record.fillFields(data, 0, factory));
        assertTrue(e.getMessage().contains("were declared"), e.getMessage());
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
}
