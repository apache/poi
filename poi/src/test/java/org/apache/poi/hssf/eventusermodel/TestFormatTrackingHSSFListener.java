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

package org.apache.poi.hssf.eventusermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.hssf.record.CellValueRecordInterface;
import org.apache.poi.hssf.record.FormatRecord;
import org.apache.poi.hssf.record.FormulaRecord;
import org.apache.poi.hssf.record.NumberRecord;
import org.apache.poi.hssf.usermodel.HSSFDataFormat;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.junit.jupiter.api.Test;

/**
 * Tests for FormatTrackingHSSFListener
 */
final class TestFormatTrackingHSSFListener {
    private FormatTrackingHSSFListener listener;
    private MockHSSFListener mockListen;

    private void processFile(String filename) throws Exception {
        HSSFRequest req = new HSSFRequest();
        mockListen = new MockHSSFListener();
        listener = new FormatTrackingHSSFListener(mockListen);
        req.addListenerForAllRecords(listener);

        File file = HSSFTestDataSamples.getSampleFile(filename);
        HSSFEventFactory factory = new HSSFEventFactory();
        POIFSFileSystem fs = new POIFSFileSystem(file);
        factory.processWorkbookEvents(req, fs);
        fs.close();
    }

    @Test
    void testFormats() throws Exception {
        processFile("MissingBits.xls");

        assertEquals("_(* #,##0_);_(* (#,##0);_(* \"-\"_);_(@_)", listener.getFormatString(41));
        assertEquals("_(\"$\"* #,##0_);_(\"$\"* (#,##0);_(\"$\"* \"-\"_);_(@_)", listener.getFormatString(42));
        assertEquals("_(* #,##0.00_);_(* (#,##0.00);_(* \"-\"??_);_(@_)", listener.getFormatString(43));
        assertEquals("_(\"$\"* #,##0.00_);_(\"$\"* (#,##0.00);_(\"$\"* \"-\"??_);_(@_)", listener.getFormatString(44));
    }

    @Test
    void testFileFormatsForBuiltinIndexes() {
        listener = new FormatTrackingHSSFListener(new MockHSSFListener());
        String yuan = "\"\uFFE5\"#,##0.00;\\-\"\uFFE5\"#,##0.00";
        listener.processRecord(new FormatRecord(7, yuan));
        listener.processRecord(new FormatRecord(23, "0.0%"));

        assertFalse(listener.isUseFileFormatsForBuiltinIndexes());
        assertEquals(HSSFDataFormat.getBuiltinFormat((short) 7), listener.getFormatString(7));
        assertEquals(HSSFDataFormat.getBuiltinFormat((short) 23), listener.getFormatString(23));

        listener.setUseFileFormatsForBuiltinIndexes(true);
        assertTrue(listener.isUseFileFormatsForBuiltinIndexes());
        assertEquals(yuan, listener.getFormatString(7));
        assertEquals("0.0%", listener.getFormatString(23));
        // no FORMAT record in the file, so the built-in format is used
        assertEquals(HSSFDataFormat.getBuiltinFormat((short) 14), listener.getFormatString(14));
    }

    @Test
    void testDate1904() throws Exception {
        // A1 holds 2000-01-01 in both workbooks, with a different serial number
        processFile("1900DateWindowing.xls");
        assertFalse(listener.isDate1904());
        NumberRecord date1900 = firstNumber();
        assertEquals(36526, date1900.getValue());
        String formatted = listener.formatNumberDateCell(date1900);
        assertEquals("1/1/00", formatted);

        processFile("1904DateWindowing.xls");
        assertTrue(listener.isDate1904());
        NumberRecord date1904 = firstNumber();
        assertEquals(35064, date1904.getValue());
        assertEquals(formatted, listener.formatNumberDateCell(date1904));
    }

    private NumberRecord firstNumber() {
        for (org.apache.poi.hssf.record.Record r : mockListen._records) {
            if (r instanceof NumberRecord nr) {
                return nr;
            }
        }
        throw new IllegalStateException("no number record");
    }

    /**
     * Ensure that all number and formula records can be
     *  turned into strings without problems.
     * For now, we're just looking to get text back, no
     *  exceptions thrown, but in future we might also
     *  want to check the exact strings!
     */
    @Test
    void testTurnToString() throws Exception {
        String[] files = new String[] {
                "45365.xls", "45365-2.xls", "MissingBits.xls"
        };
        for (String file : files) {
            processFile(file);

            // Check we found our formats
            assertTrue(listener.getNumberOfCustomFormats() > 5);
            assertTrue(listener.getNumberOfExtendedFormats() > 5);

            // Now check we can turn all the numeric
            //  cells into strings without error
            for(org.apache.poi.hssf.record.Record r : mockListen._records) {
                CellValueRecordInterface cvr = null;

                if(r instanceof NumberRecord) {
                    cvr = (CellValueRecordInterface)r;
                }
                if(r instanceof FormulaRecord) {
                    cvr = (CellValueRecordInterface)r;
                }

                if(cvr != null) {
                    // Should always give us a string
                    String s = listener.formatNumberDateCell(cvr);
                    assertNotNull(s);
                    assertNotEquals(0, s.length());
                }
            }

            // TODO - test some specific format strings
        }
    }

    private static final class MockHSSFListener implements HSSFListener {
        public MockHSSFListener() {}
        private final List<org.apache.poi.hssf.record.Record> _records = new ArrayList<>();

        @Override
        public void processRecord(org.apache.poi.hssf.record.Record record) {
            _records.add(record);
        }
    }
}