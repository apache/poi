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

package org.apache.poi.hssf.record;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;

import org.apache.poi.util.LittleEndian;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The strings of {@link OldStringRecord}, {@link OldLabelRecord} and {@link OldSheetRecord},
 *  including those of records which are cut short
 */
final class TestOldStringRecords {
    private static final byte[] TEXT = "abc".getBytes(StandardCharsets.US_ASCII);

    /**
     * A string that declares more bytes than its record holds is only as long as the bytes that are there
     */
    @ParameterizedTest
    @ValueSource(ints = {3, 4, 1000, Short.MAX_VALUE})
    void stringRecord(int declaredLength) {
        byte[] data = new byte[2 + TEXT.length];
        LittleEndian.putUShort(data, 0, declaredLength);
        System.arraycopy(TEXT, 0, data, 2, TEXT.length);

        OldStringRecord record = new OldStringRecord(
                TestcaseRecordInputStream.create(OldStringRecord.biff345_sid, data));
        assertEquals("abc", record.getString());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 255})
    void biff2StringRecord(int declaredLength) {
        byte[] data = new byte[1 + TEXT.length];
        data[0] = (byte) declaredLength;
        System.arraycopy(TEXT, 0, data, 1, TEXT.length);

        OldStringRecord record = new OldStringRecord(
                TestcaseRecordInputStream.create(OldStringRecord.biff2_sid, data));
        assertEquals("abc", record.getString());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 1000, Short.MAX_VALUE})
    void labelRecord(int declaredLength) {
        // row, column, xf index, length
        byte[] data = new byte[8 + TEXT.length];
        LittleEndian.putUShort(data, 0, 1);
        LittleEndian.putUShort(data, 2, 2);
        LittleEndian.putUShort(data, 6, declaredLength);
        System.arraycopy(TEXT, 0, data, 8, TEXT.length);

        OldLabelRecord record = new OldLabelRecord(
                TestcaseRecordInputStream.create(OldLabelRecord.biff345_sid, data));
        assertEquals(1, record.getRow());
        assertEquals(2, record.getColumn());
        assertEquals("abc", record.getValue());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 255})
    void sheetRecord(int declaredLength) {
        // position of BOF, visibility, type, length
        byte[] data = new byte[7 + TEXT.length];
        LittleEndian.putInt(data, 0, 0x1234);
        data[6] = (byte) declaredLength;
        System.arraycopy(TEXT, 0, data, 7, TEXT.length);

        OldSheetRecord record = new OldSheetRecord(TestcaseRecordInputStream.create(OldSheetRecord.sid, data));
        assertEquals(0x1234, record.getPositionOfBof());
        assertEquals("abc", record.getSheetname());
    }

    @Test
    void emptyStrings() {
        assertEquals("", new OldStringRecord(
                TestcaseRecordInputStream.create(OldStringRecord.biff345_sid, new byte[2])).getString());
        assertEquals("", new OldLabelRecord(
                TestcaseRecordInputStream.create(OldLabelRecord.biff345_sid, new byte[8])).getValue());
        assertEquals("", new OldSheetRecord(
                TestcaseRecordInputStream.create(OldSheetRecord.sid, new byte[7])).getSheetname());
    }
}
