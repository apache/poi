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

package org.apache.poi.hdgf.streams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.apache.poi.hdgf.HDGFDiagram;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.util.LittleEndian;
import org.apache.poi.util.LocaleUtil;
import org.junit.jupiter.api.Test;

class TestPointerContainingStream {
    /** where the first of the generated streams starts in the VisioDocument stream */
    private static final int BASE = 0x40;
    /** 12 bytes of stream header and room for two v6 pointers of 18 bytes each */
    private static final int STREAM_LEN = 48;

    @Test
    void streamsSharedBySeveralPointersAreRead() throws IOException {
        // 10 levels, each pointed to twice: about a thousand streams, within the limit
        byte[] file = visioFile(10, 2);
        try (HDGFDiagram diagram = new HDGFDiagram(new POIFSFileSystem(new ByteArrayInputStream(file)))) {
            assertEquals(2, diagram.getTopLevelStreams().length);
        }
    }

    @Test
    void streamsBelowATopLevelStreamAreLimited() throws IOException {
        // 20 levels, each pointed to twice: about a million streams from a 4 kB file, none of
        // them nested deeper than the nesting limit of 500
        byte[] file = visioFile(20, 2);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new HDGFDiagram(new POIFSFileSystem(new ByteArrayInputStream(file))).close());
        assertTrue(e.getMessage().contains("too many streams"), e.getMessage());
    }

    /** Wraps {@link #visioDocument} in the OLE2 container a Visio file is read from */
    private static byte[] visioFile(int levels, int pointers) throws IOException {
        try (POIFSFileSystem fs = new POIFSFileSystem();
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            fs.createDocument(new ByteArrayInputStream(visioDocument(levels, pointers)), "VisioDocument");
            fs.writeFilesystem(bos);
            return bos.toByteArray();
        }
    }

    /**
     * Builds the VisioDocument stream of a v6 document whose trailer is the first of a chain of
     * {@code levels} streams, each of which points at the next one {@code pointers} times.
     */
    private static byte[] visioDocument(int levels, int pointers) {
        byte[] document = new byte[BASE + levels * STREAM_LEN];
        byte[] header = "Visio (TM) Drawing\r\n".getBytes(LocaleUtil.CHARSET_1252);
        System.arraycopy(header, 0, document, 0, header.length);
        LittleEndian.putShort(document, 0x1a, (short) 6);
        LittleEndian.putInt(document, 0x1c, document.length);

        // the pointer to the trailer stream, which is the first of the generated streams
        putPointer(document, 0x24, 20, BASE, (short) 0);

        for (int level = 0; level < levels; level++) {
            int stream = BASE + level * STREAM_LEN;
            LittleEndian.putInt(document, stream, 4);
            LittleEndian.putInt(document, stream + 4, level == levels - 1 ? 0 : pointers);
            LittleEndian.putInt(document, stream + 8, 0);
            for (int pointer = 0; pointer < pointers; pointer++) {
                // format 0x50 marks the stream a pointer addresses as holding pointers itself
                putPointer(document, stream + 12 + pointer * 18, 0, stream + STREAM_LEN, (short) 0x50);
            }
        }
        return document;
    }

    private static void putPointer(byte[] document, int offset, int type, int target, short format) {
        LittleEndian.putInt(document, offset, type);
        LittleEndian.putInt(document, offset + 4, 0);
        LittleEndian.putInt(document, offset + 8, target);
        LittleEndian.putInt(document, offset + 12, STREAM_LEN);
        LittleEndian.putShort(document, offset + 16, format);
    }
}
