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

package org.apache.poi.hmef.attribute;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.apache.poi.POIDataSamples;
import org.apache.poi.hmef.HMEFMessage;
import org.apache.poi.hsmf.datatypes.MAPIProperty;
import org.apache.poi.util.LittleEndian;
import org.apache.poi.util.LocaleUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public final class TestMAPIAttributes {
    private static final POIDataSamples _samples = POIDataSamples.getHMEFInstance();
    private HMEFMessage quick;

    @BeforeEach
    void setUp() throws Exception {
        try (InputStream stream = _samples.openResourceAsStream("quick-winmail.dat")) {
            quick = new HMEFMessage(stream);
        }
    }

    /**
     * Test counts
     */
    @Test
    void testCounts() throws Exception {
        // Message should have 54
        assertEquals(54, quick.getMessageMAPIAttributes().size());

        // First attachment should have 22
        assertEquals(22, quick.getAttachments().get(0).getMAPIAttributes().size());
    }

    /**
     * Test various general ones
     */
    @Test
    void testBasics() throws Exception {
        // Try constructing two attributes
        byte[] data = new byte[]{
                // Level one, id 36867, type 6
                0x01, 0x03, (byte) 0x90, 0x06, 0x00,
                // Length 24
                0x24, 0x00, 0x00, 0x00,

                // Three attributes
                0x03, 0x00, 0x00, 0x00,
                // AlternateRecipientAllowed = 01 00
                0x0B, 0x00, 0x02, 0x00,
                0x01, 0x00, 0x00, 0x00,
                // Priority = 00 00 00 00
                0x03, 0x00, 0x26, 0x00,
                0x00, 0x00, 0x00, 0x00,
                // ConversationTopic = Test
                0x1E, 0x00, 0x70, 0x00,
                0x01, 0x00, 0x00, 0x00,
                0x04, 0x00, 0x00, 0x00,
                (byte) 'T', (byte) 'e',
                (byte) 's', (byte) 't',
                // Checksum (may be wrong...)
                0x01, 0x00
        };
        ByteArrayInputStream bais = new ByteArrayInputStream(data);

        // Create it
        int level = bais.read();
        assertEquals(1, level);
        TNEFAttribute attr = TNEFAttribute.create(bais);

        // Check it
        assertNotNull(attr);
        assertEquals(TNEFMAPIAttribute.class, attr.getClass());

        TNEFMAPIAttribute mapi = (TNEFMAPIAttribute) attr;
        assertEquals(3, mapi.getMAPIAttributes().size());

        assertEquals(
                MAPIProperty.ALTERNATE_RECIPIENT_ALLOWED,
                mapi.getMAPIAttributes().get(0).getProperty()
        );
        assertEquals(1, LittleEndian.getUShort(
                mapi.getMAPIAttributes().get(0).getData()
        ));

        assertEquals(
                MAPIProperty.PRIORITY,
                mapi.getMAPIAttributes().get(1).getProperty()
        );
        assertEquals(0, LittleEndian.getUShort(
                mapi.getMAPIAttributes().get(1).getData()
        ));

        assertEquals(
                MAPIProperty.CONVERSATION_TOPIC,
                mapi.getMAPIAttributes().get(2).getProperty()
        );
        assertEquals(
                "Test",
                ((MAPIStringAttribute) mapi.getMAPIAttributes().get(2)).getDataString()
        );
    }

    /**
     * Test String, Date and RTF ones
     */
    @Test
    void testTyped() throws Exception {
        MAPIAttribute attr;

        // String
        //  ConversationTopic -> This is a test message
        attr = quick.getMessageMAPIAttribute(MAPIProperty.CONVERSATION_TOPIC);
        assertNotNull(attr);
        assertEquals(MAPIStringAttribute.class, attr.getClass());

        MAPIStringAttribute str = (MAPIStringAttribute) attr;
        assertEquals("This is a test message", str.getDataString());

        // Date
        //  (Unknown/Custom) 32955 -> Wed Dec 15 2010 @ 14:46:31 UTC
        attr = null;
        for (MAPIAttribute a : quick.getMessageMAPIAttributes()) {
            if (a.getProperty().id == 32955) {
                attr = a;
                break;
            }
        }
        assertNotNull(attr);
        assertEquals(MAPIDateAttribute.class, attr.getClass());

        MAPIDateAttribute date = (MAPIDateAttribute) attr;
        DateFormat fmt = new SimpleDateFormat("dd-MMM-yyyy HH:mm:ss", Locale.UK);
        fmt.setTimeZone(LocaleUtil.TIMEZONE_UTC);
        assertEquals("15-Dec-2010 14:46:31", fmt.format(date.getDate()));

        // RTF
        //   RtfCompressed -> {\rtf1...
        attr = quick.getMessageMAPIAttribute(MAPIProperty.RTF_COMPRESSED);
        assertNotNull(attr);
        assertEquals(MAPIRtfAttribute.class, attr.getClass());

        MAPIRtfAttribute rtf = (MAPIRtfAttribute) attr;
        assertEquals("{\\rtf1", rtf.getDataString().substring(0, 6));
    }

    /**
     * Check common ones via helper accessors
     */
    @Test
    void testCommon() throws Exception {
        assertEquals("This is a test message", quick.getSubject());

        assertEquals("quick.doc", quick.getAttachments().get(0).getLongFilename());
        assertEquals(".doc", quick.getAttachments().get(0).getExtension());
    }

    /**
     * A named property whose custom name length is too short to hold
     *  the UTF-16 null terminator is rejected (GitHub #1546)
     */
    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1})
    void testNamedPropertyNameTooShort(int mplen) {
        // One Boolean named property with a custom name of the given length
        byte[] mapiData = new byte[]{
                // One attribute
                0x01, 0x00, 0x00, 0x00,
                // Boolean, id 0x8000
                0x0B, 0x00, 0x00, (byte) 0x80,
                // GUID
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                // Custom name
                0x01, 0x00, 0x00, 0x00,
                // Name length
                (byte) mplen, (byte) (mplen >> 8), (byte) (mplen >> 16), (byte) (mplen >> 24),
                // Name data, padding and value
                0x41, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00
        };
        byte[] data = new byte[8 + mapiData.length + 2];
        // Id 36867 (MAPI properties), type 6
        LittleEndian.putUShort(data, 0, 0x9003);
        LittleEndian.putUShort(data, 2, 0x0006);
        LittleEndian.putInt(data, 4, mapiData.length);
        System.arraycopy(mapiData, 0, data, 8, mapiData.length);

        assertThrows(IOException.class, () -> TNEFAttribute.create(new ByteArrayInputStream(data)));
    }

    /**
     * A value that declares more bytes than its attribute holds is rejected,
     *  rather than kept, zero filled, at its declared length
     */
    @ParameterizedTest
    @ValueSource(ints = {5, 8, 1000, 1_000_000})
    void testTruncatedBinaryValue(int declaredLength) {
        byte[] data = mapiPropertiesAttribute(binaryProperty(declaredLength, new byte[]{1, 2, 3, 4}));

        IOException e = assertThrows(IOException.class,
                () -> TNEFAttribute.create(new ByteArrayInputStream(data)));
        assertTrue(e.getMessage().contains(declaredLength + " bytes"), e.getMessage());
    }

    /**
     * A value which is the last thing in its attribute, and is all there, is read
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 4})
    void testBinaryValueAtEndOfAttribute(int length) throws IOException {
        byte[] value = new byte[length];
        Arrays.fill(value, (byte) 0x42);
        byte[] data = mapiPropertiesAttribute(binaryProperty(length, value));

        TNEFAttribute attr = TNEFAttribute.create(new ByteArrayInputStream(data));
        List<MAPIAttribute> mapi = assertInstanceOf(TNEFMAPIAttribute.class, attr).getMAPIAttributes();
        assertEquals(1, mapi.size());
        assertEquals(MAPIProperty.ATTACH_DATA, mapi.get(0).getProperty());
        assertArrayEquals(value, mapi.get(0).getData());
    }

    /**
     * A named property whose guid or custom name is cut short is rejected
     */
    @ParameterizedTest
    @ValueSource(ints = {10, 16 + 4 + 4 + 2})
    void testTruncatedNamedProperty(int bytesKept) {
        byte[] full = new byte[]{
                // One attribute
                0x01, 0x00, 0x00, 0x00,
                // Boolean, id 0x8000
                0x0B, 0x00, 0x00, (byte) 0x80,
                // GUID
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                // Custom name
                0x01, 0x00, 0x00, 0x00,
                // Name length: 8 bytes, of which fewer follow
                0x08, 0x00, 0x00, 0x00,
                0x41, 0x00, 0x42, 0x00, 0x43, 0x00, 0x00, 0x00
        };
        byte[] data = mapiPropertiesAttribute(Arrays.copyOf(full, 8 + bytesKept));

        assertThrows(IOException.class, () -> TNEFAttribute.create(new ByteArrayInputStream(data)));
    }

    /**
     * @return the MAPI properties data for a single binary property, {@link MAPIProperty#ATTACH_DATA},
     *  which declares the given length and is followed by the given bytes
     */
    private static byte[] binaryProperty(int declaredLength, byte[] value) {
        byte[] mapiData = new byte[16 + value.length];
        // One attribute
        LittleEndian.putInt(mapiData, 0, 1);
        // Binary, id 0x3701
        LittleEndian.putUShort(mapiData, 4, 0x0102);
        LittleEndian.putUShort(mapiData, 6, 0x3701);
        // One value
        LittleEndian.putInt(mapiData, 8, 1);
        LittleEndian.putInt(mapiData, 12, declaredLength);
        System.arraycopy(value, 0, mapiData, 16, value.length);
        return mapiData;
    }

    /**
     * @return a complete MAPI properties TNEF attribute, with the given data
     */
    private static byte[] mapiPropertiesAttribute(byte[] mapiData) {
        byte[] data = new byte[8 + mapiData.length + 2];
        // Id 36867 (MAPI properties), type 6
        LittleEndian.putUShort(data, 0, 0x9003);
        LittleEndian.putUShort(data, 2, 0x0006);
        LittleEndian.putInt(data, 4, mapiData.length);
        System.arraycopy(mapiData, 0, data, 8, mapiData.length);
        return data;
    }
}
